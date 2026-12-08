package net.skyxnetwork.skyxpets.data;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.util.Text;
import org.bukkit.command.CommandSender;

public final class AdminService {
   private final SkyXPetsPlugin plugin;
   private final DataService dataService;
   private final PlayerIdentityService identities;
   private final AdminRepository repository;
   private final Supplier<PetRegistry> pets;
   private final Supplier<Messages> messages;
   private final Supplier<PluginConfig> config;

   public AdminService(
      SkyXPetsPlugin plugin,
      DataService dataService,
      PlayerIdentityService identities,
      Supplier<PetRegistry> pets,
      Supplier<Messages> messages,
      Supplier<PluginConfig> config
   ) {
      this.plugin = plugin;
      this.dataService = dataService;
      this.identities = identities;
      this.repository = dataService.adminRepository();
      this.pets = pets;
      this.messages = messages;
      this.config = config;
   }

   public void grant(CommandSender sender, String target, String petId, String transaction) {
      PetDefinition definition = this.pets.get().get(petId);
      if (definition == null) {
         this.messages.get().send(sender, "unknown_pet", Map.of("pet", petId));
      } else {
         String transactionKey = this.transaction(transaction);
         String actor = this.actor(sender);
         this.identities
            .resolve(target)
            .thenAcceptAsync(
               resolved -> {
                  try {
                     AdminResult result = this.repository
                        .grant(resolved, petId, definition.defaultVariant(), transactionKey, actor, this.config.get().network().serverId());
                     this.main(() -> {
                        Map<String, String> placeholders = Map.of("player", resolved.name(), "pet", definition.displayName());
                        if (result.duplicate()) {
                           this.messages.get().send(sender, "admin_already_owned", placeholders);
                        } else if (result.changed()) {
                           this.messages.get().send(sender, "admin_granted", placeholders);
                        } else {
                           this.messages.get().send(sender, "admin_already_owned", placeholders);
                        }

                        if (result.changed()) {
                           this.dataService.requestReload(resolved.uuid(), "GRANT");
                        }
                     });
                     this.plugin.getLogger().info("Grant " + petId + " to " + resolved.name() + " actor " + actor + " transaction " + transactionKey);
                  } catch (Exception exception) {
                     this.failure(sender, exception);
                  }
               },
               this.dataService.executor()
            );
      }
   }

   public void revoke(CommandSender sender, String target, String petId, String transaction) {
      PetDefinition definition = this.pets.get().get(petId);
      if (definition == null) {
         this.messages.get().send(sender, "unknown_pet", Map.of("pet", petId));
      } else {
         String transactionKey = this.transaction(transaction);
         String actor = this.actor(sender);
         this.identities.resolve(target).thenAcceptAsync(resolved -> {
            try {
               AdminResult result = this.repository.revoke(resolved, petId, transactionKey, actor, this.config.get().network().serverId());
               this.main(() -> {
                  Map<String, String> placeholders = Map.of("player", resolved.name(), "pet", definition.displayName());
                  if (result.duplicate()) {
                     this.messages.get().send(sender, "admin_already_revoked", placeholders);
                  } else if (result.changed()) {
                     this.messages.get().send(sender, "admin_revoked", placeholders);
                  } else if (result.owned()) {
                     this.messages.get().send(sender, "admin_already_revoked", placeholders);
                  } else {
                     this.messages.get().send(sender, "admin_pet_not_owned", placeholders);
                  }

                  if (result.changed()) {
                     this.dataService.requestReload(resolved.uuid(), "REVOKE");
                  }
               });
               this.plugin.getLogger().info("Revoke " + petId + " from " + resolved.name() + " actor " + actor + " transaction " + transactionKey);
            } catch (Exception exception) {
               this.failure(sender, exception);
            }
         }, this.dataService.executor());
      }
   }

   public void setLevel(CommandSender sender, String target, String petId, int level) {
      PetDefinition definition = this.pets.get().get(petId);
      if (definition == null) {
         this.messages.get().send(sender, "unknown_pet", Map.of("pet", petId));
      } else {
         int max = this.config.get().leveling().maxLevel();
         if (level >= 1 && level <= max) {
            String actor = this.actor(sender);
            this.identities
               .resolve(target)
               .thenAcceptAsync(
                  resolved -> {
                     try {
                        AdminResult result = this.repository.setLevel(resolved, petId, level, actor, this.config.get().network().serverId());
                        this.main(
                           () -> {
                              if (result.changed()) {
                                 this.messages
                                    .get()
                                    .send(
                                       sender,
                                       "admin_level_set",
                                       Map.of("player", resolved.name(), "pet", definition.displayName(), "level", Integer.toString(level))
                                    );
                                 this.dataService.requestReload(resolved.uuid(), "SET_LEVEL");
                              } else {
                                 this.messages.get().send(sender, "admin_pet_not_owned", Map.of("player", resolved.name(), "pet", definition.displayName()));
                              }
                           }
                        );
                     } catch (Exception exception) {
                        this.failure(sender, exception);
                     }
                  },
                  this.dataService.executor()
               );
         } else {
            this.messages.get().send(sender, "admin_invalid_level", Map.of("max", Integer.toString(max)));
         }
      }
   }

   public void list(CommandSender sender, String target) {
      this.identities
         .resolve(target)
         .thenAcceptAsync(
            resolved -> {
               try {
                  List<OwnedPet> owned = this.repository.list(resolved);
                  this.main(
                     () -> {
                        this.messages.get().send(sender, "admin_list_header", Map.of("player", resolved.name()));
                        if (owned.isEmpty()) {
                           this.messages.get().send(sender, "admin_list_empty", Map.of("player", resolved.name()));
                        } else {
                           PlayerSession session = this.dataService.session(resolved.uuid());
                           String active = session != null && session.data() != null ? session.data().settings().activePetId() : null;

                           for (OwnedPet pet : owned) {
                              PetDefinition definition = this.pets.get().get(pet.petId());
                              String display = definition == null ? pet.petId() : definition.displayName();
                              String statusKey = pet.revoked() ? "status_revoked" : (pet.petId().equals(active) ? "status_active" : "status_owned");
                              this.messages
                                 .get()
                                 .send(
                                    sender,
                                    "admin_list_line",
                                    Map.of("pet", display, "level", Integer.toString(pet.level()), "status", Text.plain(this.messages.get().raw(statusKey)))
                                 );
                           }
                        }
                     }
                  );
               } catch (Exception exception) {
                  this.failure(sender, exception);
               }
            },
            this.dataService.executor()
         );
   }

   private void failure(CommandSender sender, Throwable throwable) {
      Throwable cause = throwable instanceof CompletionException completion && completion.getCause() != null ? completion.getCause() : throwable;
      this.main(() -> {
         if (cause instanceof PlayerIdentityService.UnknownPlayerException) {
            this.messages.get().send(sender, "admin_unknown_player");
         } else {
            this.messages.get().send(sender, "data_unavailable");
            this.plugin.getLogger().warning("Admin pet command failed: " + cause.getClass().getSimpleName());
         }
      });
   }

   private String transaction(String transaction) {
      String base = transaction != null && !transaction.isBlank() ? transaction.trim() : "manual-" + UUID.randomUUID();
      return base.length() > 128 ? base.substring(0, 128) : base;
   }

   private String actor(CommandSender sender) {
      return sender.getName().length() > 64 ? sender.getName().substring(0, 64) : sender.getName();
   }

   private void main(Runnable runnable) {
      this.plugin.getServer().getScheduler().runTask(this.plugin, runnable);
   }
}
