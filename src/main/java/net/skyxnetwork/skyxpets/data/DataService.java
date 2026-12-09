package net.skyxnetwork.skyxpets.data;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class DataService {
   private final SkyXPetsPlugin plugin;
   private final Database database;
   private final PlayerRepository playerRepository;
   private final LockRepository lockRepository;
   private final AdminRepository adminRepository;
   private final SyncRepository syncRepository;
   private final ScheduledExecutorService executor;
   private final Supplier<PluginConfig> config;
   private final Supplier<Messages> messages;
   private final Logger logger;
   private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();
   private final Set<UUID> loadRetries = ConcurrentHashMap.newKeySet();
   private final Set<UUID> saveRetries = ConcurrentHashMap.newKeySet();
   private volatile boolean databaseReady;
   private volatile boolean shuttingDown;
   private volatile boolean initializing;
   private volatile boolean databaseRetryScheduled;
   private volatile long lastSyncEventId;
   private volatile long lastPruneAt;
   private volatile boolean syncStarted;
   private volatile boolean syncInitialized;
   private volatile Consumer<PlayerSession> readyCallback = session -> {};
   private volatile Consumer<PlayerSession> reloadCallback = session -> {};
   private volatile Consumer<PlayerSession> unloadCallback = session -> {};
   private volatile Consumer<PlayerSession> revokeCallback = session -> {};

   public DataService(SkyXPetsPlugin plugin, Database database, Supplier<PluginConfig> config, Supplier<Messages> messages) {
      this.plugin = plugin;
      this.database = database;
      this.playerRepository = new PlayerRepository(database);
      this.lockRepository = new LockRepository(database);
      this.adminRepository = new AdminRepository(database);
      this.syncRepository = new SyncRepository(database);
      this.config = config;
      this.messages = messages;
      this.logger = plugin.getLogger();
      AtomicInteger threadNumber = new AtomicInteger();
      this.executor = Executors.newScheduledThreadPool(6, runnable -> {
         Thread thread = new Thread(runnable, "SkyXPets-Data-" + threadNumber.incrementAndGet());
         thread.setDaemon(true);
         return thread;
      });
   }

   public void listeners(Consumer<PlayerSession> ready, Consumer<PlayerSession> reload, Consumer<PlayerSession> unload, Consumer<PlayerSession> revoke) {
      this.readyCallback = ready;
      this.reloadCallback = reload;
      this.unloadCallback = unload;
      this.revokeCallback = revoke;
   }

   public void start() {
      this.executor.execute(this::initializeDatabase);
      this.executor.scheduleWithFixedDelay(this::heartbeat, 5L, 5L, TimeUnit.SECONDS);
   }

   private void initializeDatabase() {
      if (!this.shuttingDown && !this.initializing) {
         this.initializing = true;

         try {
            int version = Migrations.run(this.database, this.logger);
            if (!this.syncInitialized) {
               this.lastSyncEventId = this.syncRepository.currentMaxEventId();
               this.syncInitialized = true;
            }

            this.databaseReady = true;
            this.logger.info("Database ready at schema version " + version);
            if (!this.syncStarted) {
               this.syncStarted = true;
               int poll = Math.max(1, this.config.get().network().syncPollSeconds());
               this.executor.scheduleWithFixedDelay(this::pollSync, poll, poll, TimeUnit.SECONDS);
            }

            this.main(() -> {
               for (Player player : Bukkit.getOnlinePlayers()) {
                  PlayerSession session = this.sessions.get(player.getUniqueId());
                  if (session != null && !session.closing()) {
                     if (session.data() != null && session.data().loaded() && session.dirty()) {
                        this.pumpSave(session);
                     } else if (!session.ready()) {
                        this.beginLoad(session, player.getUniqueId(), player.getName());
                     }
                  }
               }
            });
         } catch (Exception exception) {
            this.databaseReady = false;
            this.logDatabaseFailure("Database initialization failed", exception);
            this.scheduleDatabaseRetry();
         } finally {
            this.initializing = false;
         }
      }
   }

   private void scheduleDatabaseRetry() {
      if (!this.shuttingDown && !this.databaseRetryScheduled) {
         this.databaseRetryScheduled = true;
         this.executor.schedule(() -> {
            this.databaseRetryScheduled = false;
            this.initializeDatabase();
         }, 10L, TimeUnit.SECONDS);
      }
   }

   public void loadPlayer(Player player) {
      if (!this.shuttingDown) {
         UUID playerId = player.getUniqueId();
         PlayerSession existing = this.sessions.get(playerId);
         if (existing != null && !existing.closing()) {
            if (existing.ready()) {
               this.readyCallback.accept(existing);
            }
         } else {
            PlayerSession session = new PlayerSession(playerId, player.getName());
            this.sessions.put(playerId, session);
            this.beginLoad(session, playerId, player.getName());
         }
      }
   }

   private void beginLoad(PlayerSession session, UUID playerId, String name) {
      if (!this.shuttingDown && !session.closing() && !session.loadInFlight()) {
         if (!this.databaseReady) {
            session.state(PlayerSession.State.UNAVAILABLE);
            this.notifyLoading(session);
            this.scheduleLoadRetry(session, 5);
         } else {
            session.loadInFlight(true);
            session.state(PlayerSession.State.LOADING);
            long generation = session.nextGeneration();
            this.executor.execute(() -> {
               try {
                  SessionLock lock = session.lock();
                  if (lock != null) {
                     boolean alive = this.lockRepository.heartbeat(playerId, lock.token(), this.config.get().network().lockLeaseSeconds());
                     if (!alive) {
                        session.lock(null);
                        lock = null;
                     }
                  }

                  if (lock == null) {
                     lock = this.acquireLock(playerId);
                  }

                  if (lock != null) {
                     session.lock(lock);
                  }

                  if (lock == null) {
                     this.main(() -> {
                        session.loadInFlight(false);
                        if (!session.closing()) {
                           session.state(PlayerSession.State.UNAVAILABLE);
                           this.notifyLoading(session);
                           this.scheduleLoadRetry(session, 2);
                        }
                     });
                     return;
                  }

                  this.playerRepository.ensurePlayer(playerId, name);
                  PlayerData data = this.playerRepository.load(playerId);
                  SessionLock acquired = lock;
                  this.main(() -> {
                     session.loadInFlight(false);
                     session.lock(acquired);
                     if (!session.closing() && this.sessions.get(playerId) == session) {
                        session.lastName(name);
                        session.data(data);
                        session.dirty(false);
                        session.state(PlayerSession.State.READY);
                        session.loadNoticeSent(false);
                        this.readyCallback.accept(session);
                        if (session.reloadRequested()) {
                           session.reloadRequested(false);
                           this.reloadSession(session);
                        }
                     } else {
                        this.releaseLockAsync(session);
                     }
                  });
               } catch (Exception exception) {
                  this.logDatabaseFailure("Could not load pet data for " + name, exception);
                  this.databaseReady = false;
                  this.main(() -> {
                     session.loadInFlight(false);
                     if (!session.closing()) {
                        session.state(PlayerSession.State.UNAVAILABLE);
                        this.notifyLoading(session);
                        this.scheduleLoadRetry(session, 10);
                     }
                  });
                  this.scheduleDatabaseRetry();
               }
            });
         }
      }
   }

   private SessionLock acquireLock(UUID playerId) throws SQLException, InterruptedException {
      long deadline = System.nanoTime() + Duration.ofMillis(this.config.get().network().lockWaitMs()).toNanos();
      String serverId = this.config.get().network().serverId();
      int lease = this.config.get().network().lockLeaseSeconds();

      while (System.nanoTime() < deadline && !this.shuttingDown) {
         SessionLock lock = this.lockRepository.acquire(playerId, serverId, lease);
         if (lock != null) {
            return lock;
         }

         Thread.sleep(250L);
      }

      return null;
   }

   private void scheduleLoadRetry(PlayerSession session, int seconds) {
      UUID playerId = session.playerId();
      if (this.loadRetries.add(playerId) && !this.shuttingDown) {
         this.executor.schedule(() -> {
            this.loadRetries.remove(playerId);
            this.main(() -> {
               Player player = Bukkit.getPlayer(playerId);
               PlayerSession current = this.sessions.get(playerId);
               if (player != null && current != null && !current.closing() && !current.ready()) {
                  this.beginLoad(current, playerId, player.getName());
               }
            });
         }, seconds, TimeUnit.SECONDS);
      }
   }

   private void notifyLoading(PlayerSession session) {
      if (!session.loadNoticeSent()) {
         Player player = Bukkit.getPlayer(session.playerId());
         if (player != null && this.messages.get() != null) {
            session.loadNoticeSent(true);
            this.messages.get().send(player, this.databaseReady ? "loading" : "data_unavailable");
         }
      }
   }

   public void unload(Player player) {
      PlayerSession session = this.sessions.get(player.getUniqueId());
      if (session != null) {
         session.closing(true);
         session.state(PlayerSession.State.CLOSING);
         this.unloadCallback.accept(session);
         if (session.data() != null && session.data().loaded()) {
            session.dirty(true);
            this.pumpSave(session);
         } else {
            this.releaseAndRemove(session);
         }
      }
   }

   public void markDirty(PlayerSession session) {
      if (session != null && (!session.closing() || session.dirty())) {
         session.dirty(true);
         this.pumpSave(session);
      }
   }

   private void pumpSave(PlayerSession session) {
      if (!session.saveInFlight() && !this.shuttingDown) {
         boolean hasLoadedDirtyData = session.data() != null && session.data().loaded() && session.dirty();
         if (session.ready() || session.closing() || hasLoadedDirtyData) {
            if (!session.dirty()) {
               if (session.closing()) {
                  this.releaseAndRemove(session);
               } else if (session.reloadRequested()) {
                  this.reloadSession(session);
               }
            } else {
               PlayerData data = session.data();
               if (data != null && data.loaded()) {
                  session.saveInFlight(true);
                  session.dirty(false);
                  long generation = session.generation();
                  PlayerSettings settings = data.settings();
                  List<OwnedPet> pets = data.currentPets().stream().map(OwnedPet::copy).toList();
                  this.executor.execute(() -> {
                     try {
                        SaveResult result = this.playerRepository.saveProfile(session.playerId(), settings, pets);
                        this.main(() -> {
                           if (generation != session.generation()) {
                              session.saveInFlight(false);
                              if (session.closing()) {
                                 this.releaseAndRemove(session);
                              } else {
                                 this.reloadSession(session);
                              }
                           } else {
                              data.settings(data.settings().withVersion(result.settingsVersion()));

                              for (OwnedPet pet : data.currentPets()) {
                                 Long version = result.petVersions().get(pet.petId());
                                 if (version != null) {
                                    pet.version(version);
                                 }
                              }

                              session.saveInFlight(false);
                              if (session.state() == PlayerSession.State.UNAVAILABLE) {
                                 session.state(PlayerSession.State.READY);
                              }

                              if (session.dirty()) {
                                 this.pumpSave(session);
                              } else if (session.closing()) {
                                 this.releaseAndRemove(session);
                              } else if (session.reloadRequested()) {
                                 this.reloadSession(session);
                              }
                           }
                        });
                     } catch (StaleDataException exception) {
                        this.logger.warning("Pet data changed on another server for " + session.lastName() + ". Reloading.");
                        this.main(() -> {
                           session.saveInFlight(false);
                           session.dirty(false);
                           if (session.closing()) {
                              this.releaseAndRemove(session);
                           } else {
                              this.reloadSession(session);
                           }
                        });
                     } catch (SQLException exception) {
                        this.logDatabaseFailure("Could not save pet data for " + session.lastName(), exception);
                        this.databaseReady = false;
                        this.main(() -> {
                           session.saveInFlight(false);
                           session.dirty(true);
                           if (!session.closing()) {
                              session.state(PlayerSession.State.UNAVAILABLE);
                           }

                           this.scheduleSaveRetry(session);
                        });
                        this.scheduleDatabaseRetry();
                     } catch (RuntimeException exception) {
                        this.logger.log(Level.SEVERE, "Unexpected error while saving pet data for " + session.lastName(), exception);
                        this.main(() -> {
                           session.saveInFlight(false);
                           session.dirty(true);
                           session.state(PlayerSession.State.UNAVAILABLE);
                           this.scheduleSaveRetry(session);
                        });
                     }
                  });
               } else {
                  if (session.closing()) {
                     this.releaseAndRemove(session);
                  }
               }
            }
         }
      }
   }

   private void scheduleSaveRetry(PlayerSession session) {
      if (this.saveRetries.add(session.playerId()) && !this.shuttingDown) {
         this.executor.schedule(() -> {
            this.saveRetries.remove(session.playerId());
            this.main(() -> {
               if (this.sessions.get(session.playerId()) == session) {
                  if (session.closing()) {
                     session.dirty(true);
                  }

                  this.pumpSave(session);
               }
            });
         }, 10L, TimeUnit.SECONDS);
      }
   }

   private void releaseAndRemove(PlayerSession session) {
      this.releaseLockAsync(session, () -> this.sessions.remove(session.playerId(), session));
   }

   private void releaseLockAsync(PlayerSession session) {
      this.releaseLockAsync(session, () -> {});
   }

   private void releaseLockAsync(PlayerSession session, Runnable after) {
      SessionLock lock = session.lock();
      if (lock == null) {
         this.main(after);
      } else {
         this.executor.execute(() -> {
            try {
               this.lockRepository.release(session.playerId(), lock.token());
            } catch (SQLException exception) {
               this.logger.log(Level.WARNING, "Could not release session lock for " + session.lastName(), exception);
            }

            this.main(after);
         });
      }
   }

   public void requestReload(PlayerSession session, String reason) {
      if (session != null && !this.shuttingDown) {
         if ("REVOKE".equals(reason)) {
            this.revokeCallback.accept(session);
         }

         if (!session.saveInFlight() && !session.dirty()) {
            this.reloadSession(session);
         } else {
            session.reloadRequested(true);
            this.pumpSave(session);
         }
      }
   }

   public void requestReload(UUID playerId, String reason) {
      this.requestReload(this.sessions.get(playerId), reason);
   }

   private void reloadSession(PlayerSession session) {
      if (session != null && !this.shuttingDown && !session.closing()) {
         if (session.loadInFlight()) {
            session.reloadRequested(true);
         } else {
            session.reloadRequested(false);
            session.loadInFlight(true);
            session.state(PlayerSession.State.LOADING);
            long generation = session.nextGeneration();
            this.executor.execute(() -> {
               try {
                  PlayerData data = this.playerRepository.load(session.playerId());
                  this.main(() -> {
                     session.loadInFlight(false);
                     if (this.sessions.get(session.playerId()) == session && !session.closing()) {
                        session.data(data);
                        session.dirty(false);
                        session.state(PlayerSession.State.READY);
                        session.loadNoticeSent(false);
                        this.reloadCallback.accept(session);
                        if (session.reloadRequested()) {
                           session.reloadRequested(false);
                           this.reloadSession(session);
                        }
                     }
                  });
               } catch (Exception exception) {
                  this.logDatabaseFailure("Could not reload pet data for " + session.lastName(), exception);
                  this.main(() -> {
                     session.loadInFlight(false);
                     session.state(PlayerSession.State.UNAVAILABLE);
                     this.notifyLoading(session);
                     this.scheduleLoadRetry(session, 10);
                  });
               }
            });
         }
      }
   }

   private void heartbeat() {
      if (!this.shuttingDown && this.databaseReady) {
         for (PlayerSession session : this.sessions.values()) {
            if (session.ready() && !session.closing()) {
               SessionLock lock = session.lock();
               if (lock != null) {
                  this.executor.execute(() -> {
                     try {
                        boolean alive = this.lockRepository.heartbeat(session.playerId(), lock.token(), this.config.get().network().lockHeartbeatSeconds() * 2);
                        if (!alive) {
                           this.logger.warning("Lost the session lock for " + session.lastName());
                           this.main(() -> {
                              session.lock(null);
                              session.state(PlayerSession.State.UNAVAILABLE);
                              this.scheduleLoadRetry(session, 2);
                           });
                        }
                     } catch (SQLException exception) {
                        this.logDatabaseFailure("Could not refresh session lock for " + session.lastName(), exception);
                        this.databaseReady = false;
                        this.main(() -> session.state(PlayerSession.State.UNAVAILABLE));
                        this.scheduleDatabaseRetry();
                     }
                  });
               }
            }
         }
      }
   }

   private void pollSync() {
      if (!this.shuttingDown && this.databaseReady) {
         try {
            List<SyncEvent> events = this.syncRepository.poll(this.lastSyncEventId, 200);
            if (!events.isEmpty()) {
               this.lastSyncEventId = events.getLast().eventId();

               for (SyncEvent event : events) {
                  this.main(() -> {
                     Player player = Bukkit.getPlayer(event.playerId());
                     if (player != null) {
                        PlayerSession session = this.sessions.get(event.playerId());
                        if (session != null) {
                           this.requestReload(session, event.reason());
                        }
                     }
                  });
               }
            }

            long now = System.currentTimeMillis();
            if (now - this.lastPruneAt > TimeUnit.HOURS.toMillis(1L)) {
               this.lastPruneAt = now;
               this.syncRepository.prune(this.config.get().network().syncEventRetentionDays());
            }
         } catch (SQLException exception) {
            if (exception instanceof SQLTransientConnectionException || this.isConnectionFailure(exception)) {
               this.logger.log(Level.INFO, "Pet sync paused: database temporarily unavailable; retrying.");
            } else {
               this.logDatabaseFailure("Could not poll pet sync events", exception);
            }
            this.databaseReady = false;
            this.scheduleDatabaseRetry();
         }
      }
   }

   public PlayerSession session(Player player) {
      return this.sessions.get(player.getUniqueId());
   }

   public PlayerSession session(UUID playerId) {
      return this.sessions.get(playerId);
   }

   public PlayerData readyData(Player player) {
      PlayerSession session = this.session(player);
      return session != null && session.ready() ? session.data() : null;
   }

   public boolean isReady(Player player) {
      PlayerSession session = this.session(player);
      return session != null && session.ready() && this.databaseReady;
   }

   public boolean databaseReady() {
      return this.databaseReady;
   }

   public AdminRepository adminRepository() {
      return this.adminRepository;
   }

   public PlayerRepository playerRepository() {
      return this.playerRepository;
   }

   public ScheduledExecutorService executor() {
      return this.executor;
   }

   public Logger logger() {
      return this.logger;
   }

   public void shutdown() {
      if (!this.shuttingDown) {
         this.shuttingDown = true;
         List<CompletableFuture<Void>> saves = new ArrayList<>();
         Set<PlayerSession> saved = ConcurrentHashMap.newKeySet();
         List<PlayerSession> snapshot = new ArrayList<>(this.sessions.values());

         for (PlayerSession session : snapshot) {
            if (session.data() != null && session.data().loaded()) {
               PlayerSettings settings = session.data().settings();
               List<OwnedPet> pets = session.data().currentPets().stream().map(OwnedPet::copy).toList();
               CompletableFuture<Void> future = new CompletableFuture<>();
               saves.add(future);
               this.executor.execute(() -> {
                  try {
                     this.playerRepository.saveProfile(session.playerId(), settings, pets);
                     saved.add(session);
                     future.complete(null);
                  } catch (Exception exceptionx) {
                     this.logger.log(Level.WARNING, "Could not flush pet data for " + session.lastName(), exceptionx);
                     future.completeExceptionally(exceptionx);
                  }
               });
            }
         }

         try {
            CompletableFuture.allOf(saves.toArray(CompletableFuture[]::new)).get(8L, TimeUnit.SECONDS);
         } catch (Exception exception) {
            this.logger.warning("Pet data flush did not finish cleanly during shutdown");
         }

         List<CompletableFuture<Void>> releases = new ArrayList<>();

         for (PlayerSession session : snapshot) {
            if (session.lock() != null) {
               boolean safeToRelease = session.data() == null || !session.data().loaded() || saved.contains(session);
               if (!safeToRelease) {
                  this.logger.warning("Keeping session lock for " + session.lastName() + " because its final save did not succeed");
               } else {
                  CompletableFuture<Void> future = new CompletableFuture<>();
                  releases.add(future);
                  this.executor.execute(() -> {
                     try {
                        this.lockRepository.release(session.playerId(), session.lock().token());
                     } catch (SQLException exception) {
                        this.logger.log(Level.WARNING, "Could not release session lock during shutdown", exception);
                     } finally {
                        future.complete(null);
                     }
                  });
               }
            }
         }

         try {
            CompletableFuture.allOf(releases.toArray(CompletableFuture[]::new)).get(4L, TimeUnit.SECONDS);
         } catch (Exception exception) {
            this.logger.warning("Session lock release did not finish cleanly during shutdown");
         }

         this.sessions.clear();
         this.executor.shutdownNow();
      }
   }

   public Collection<PlayerSession> sessions() {
      return List.copyOf(this.sessions.values());
   }

   private void main(Runnable runnable) {
      if (!this.shuttingDown) {
         try {
            this.plugin.getServer().getScheduler().runTask(this.plugin, runnable);
         } catch (IllegalStateException exception) {
            this.logger.log(Level.FINE, "Skipping main thread task during shutdown", exception);
         }
      }
   }

   private boolean isConnectionFailure(SQLException exception) {
      String state = exception.getSQLState();
      return state != null && state.startsWith("08");
   }

   private void logDatabaseFailure(String message, Exception exception) {
      this.logger
         .log(
            Level.WARNING,
            message + ": " + exception.getClass().getSimpleName() + (exception.getMessage() == null ? "" : " (" + this.sanitize(exception.getMessage()) + ")")
         );
   }

   private String sanitize(String message) {
      return message.replaceAll("(?i)(password|user|username)=[^\\s,;]+", "$1=redacted");
   }
}
