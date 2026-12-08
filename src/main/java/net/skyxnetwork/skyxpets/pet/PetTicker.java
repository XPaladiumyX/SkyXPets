package net.skyxnetwork.skyxpets.pet;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.config.Movement;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class PetTicker implements Runnable {
   private final SkyXPetsPlugin plugin;
   private final Supplier<PluginConfig> config;
   private final DataService dataService;
   private final PetManager petManager;
   private final PetSafety safety;
   private final PetVisibility visibility;
   private final CombatService combatService;
   private final ParticleService particleService;
   private BukkitTask task;
   private long tick;

   public PetTicker(
      SkyXPetsPlugin plugin,
      Supplier<PluginConfig> config,
      DataService dataService,
      PetManager petManager,
      PetSafety safety,
      PetVisibility visibility,
      CombatService combatService,
      ParticleService particleService
   ) {
      this.plugin = plugin;
      this.config = config;
      this.dataService = dataService;
      this.petManager = petManager;
      this.safety = safety;
      this.visibility = visibility;
      this.combatService = combatService;
      this.particleService = particleService;
   }

   public void start() {
      PluginConfig current = this.config.get();
      int interval = current == null ? 2 : current.behavior().taskTicks();
      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this, interval, interval);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   @Override
   public void run() {
      this.tick++;
      PluginConfig current = this.config.get();
      if (current != null) {
         if (this.tick % 20L == 0L) {
            this.petManager.tickOwners();
         }

         for (PetRuntime runtime : this.petManager.runtimes()) {
            Player owner = Bukkit.getPlayer(runtime.ownerId());
            if (owner != null && owner.isOnline()) {
               PlayerSession session = this.dataService.session(owner);
               if (session == null || session.data() == null) {
                  this.petManager.remove(owner);
               } else if (!this.petManager.canSpawn(owner)) {
                  this.petManager.remove(owner);
               } else if (!runtime.entity().isValid()) {
                  this.petManager.remove(owner);
                  this.petManager.spawnActive(owner);
               } else if (runtime.entity().getWorld() != owner.getWorld()) {
                  this.petManager.remove(owner);
                  this.petManager.spawnActive(owner);
               } else {
                  double distanceToOwner = runtime.entity().getLocation().distance(owner.getLocation());
                  Vector ownerVelocity = owner.getVelocity();
                  boolean ownerMoving = ownerVelocity.getX() * ownerVelocity.getX() + ownerVelocity.getZ() * ownerVelocity.getZ() > 0.0025;
                  boolean combatHidden = this.combatService.isActive(owner);
                  if (runtime.combatHidden() != combatHidden) {
                     runtime.combatHidden(combatHidden);
                     this.visibility.apply(owner, runtime.entity());
                  }

                  boolean hidden = this.visibility.shouldHide(owner);
                  if (runtime.hidden() != hidden) {
                     runtime.hidden(hidden);
                     this.visibility.apply(owner, runtime.entity());
                  }

                  if (this.safety.unsafeCurrent(runtime.entity().getLocation(), runtime.definition().movement())) {
                     this.teleport(runtime, owner, current);
                  } else if (current.behavior().wanderEnabled() && !ownerMoving && distanceToOwner <= current.behavior().wanderRadius()) {
                     this.tickWander(runtime, owner, current);
                  } else if (runtime.definition().movement() == Movement.GROUND) {
                     runtime.wanderTarget(null);
                     this.tickGround(runtime, owner, current);
                  } else {
                     runtime.wanderTarget(null);
                     this.tickFlying(runtime, owner, current);
                  }

                  if (this.tick - runtime.lastProgressCheck() >= 20L) {
                     runtime.lastProgressCheck(this.tick);
                     this.petManager.ensureNameTag(owner, runtime);
                     Location previous = runtime.lastPosition();
                     Location petLocation = runtime.entity().getLocation();
                     boolean farFromOwner = petLocation.distanceSquared(owner.getLocation()) > 9.0;
                     if (previous == null || previous.getWorld() != petLocation.getWorld() || !(previous.distanceSquared(petLocation) < 0.04) || !farFromOwner) {
                        runtime.stuckSince(0L);
                     } else if (runtime.stuckSince() == 0L) {
                        runtime.stuckSince(System.currentTimeMillis());
                     }

                     runtime.lastPosition(petLocation.clone());
                  }

                  runtime.particleTick(runtime.particleTick() + current.behavior().taskTicks());
                  if (runtime.particleTick() >= current.particles().intervalTicks()) {
                     runtime.particleTick(0);
                     this.particleService.tick(runtime);
                  }
               }
            } else {
               this.petManager.remove(runtime.ownerId());
            }
         }
      }
   }

   private void stopNearOwner(PetRuntime runtime) {
      Mob entity = runtime.entity();
      entity.getPathfinder().stopPathfinding();
      entity.setVelocity(new Vector(0, 0, 0));
      runtime.lastTarget(null);
      runtime.lastPathTick(this.tick);
      runtime.stuckSince(0L);
   }

   private void tickWander(PetRuntime runtime, Player owner, PluginConfig config) {
      Mob entity = runtime.entity();
      long now = System.currentTimeMillis();
      Location target = runtime.wanderTarget();
      if (target != null) {
         double maxDistance = config.behavior().wanderRadius() + 1.0;
         if (!target.getWorld().equals(owner.getWorld()) || target.distanceSquared(owner.getLocation()) > maxDistance * maxDistance) {
            runtime.wanderTarget(null);
            target = null;
         } else if (now - runtime.wanderSince() > 10_000L) {
            this.finishWander(runtime, config);
            return;
         }
      }

      if (target == null) {
         if (now < runtime.nextWanderAt()) {
            this.stopNearOwner(runtime);
            return;
         }

         target = this.pickWanderTarget(runtime, owner, config);
         if (target == null) {
            runtime.nextWanderAt(now + Math.max(1, config.behavior().wanderIntervalSeconds()) * 1000L);
            this.stopNearOwner(runtime);
            return;
         }

         runtime.wanderTarget(target);
         runtime.wanderSince(now);
         runtime.lastTarget(target);
         runtime.lastPathTick(this.tick);
         runtime.stuckSince(0L);
      }

      if (runtime.definition().movement() == Movement.FLYING) {
         this.tickWanderFlying(runtime, target, config);
      } else {
         this.tickWanderGround(runtime, target, config);
      }
   }

   private Location pickWanderTarget(PetRuntime runtime, Player owner, PluginConfig config) {
      double min = Math.max(0.5, config.behavior().wanderMinDistance());
      double max = Math.max(min + 0.5, config.behavior().wanderRadius());
      Location ownerLocation = owner.getLocation();

      for (int attempt = 0; attempt < 16; attempt++) {
         double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2.0);
         double distance = min + ThreadLocalRandom.current().nextDouble(max - min);
         double x = ownerLocation.getX() + Math.cos(angle) * distance;
         double z = ownerLocation.getZ() + Math.sin(angle) * distance;
         if (runtime.definition().movement() == Movement.FLYING) {
            double y = ownerLocation.getY()
               + config.behavior().flyingHoverHeight()
               + ThreadLocalRandom.current().nextDouble(-1.0, 1.0);
            Location candidate = new Location(owner.getWorld(), x, y, z);
            if (this.safety.safe(candidate, Movement.FLYING)) {
               return candidate;
            }
         } else {
            Location candidate = new Location(owner.getWorld(), x, ownerLocation.getY(), z);
            Location safe = this.safety.safeNear(candidate, Movement.GROUND);
            if (safe != null) {
               return safe;
            }
         }
      }

      return null;
   }

   private void tickWanderGround(PetRuntime runtime, Location target, PluginConfig config) {
      Mob entity = runtime.entity();
      if (entity.getLocation().distanceSquared(target) < 0.75 * 0.75) {
         this.finishWander(runtime, config);
         return;
      }

      boolean needsPath = runtime.lastTarget() == null
         || this.tick - runtime.lastPathTick() >= config.behavior().pathRefreshTicks()
         || !entity.getPathfinder().hasPath()
         || runtime.lastTarget().distanceSquared(target) > 0.6;
      if (needsPath) {
         runtime.lastTarget(target);
         runtime.lastPathTick(this.tick);
         boolean moved = entity.getPathfinder().moveTo(target, config.behavior().groundSpeed());
         if (moved) {
            runtime.stuckSince(0L);
         } else if (runtime.stuckSince() == 0L) {
            runtime.stuckSince(System.currentTimeMillis());
         }
      }

      if (runtime.stuckSince() > 0L && System.currentTimeMillis() - runtime.stuckSince() > config.behavior().stuckSeconds() * 1000L) {
         this.finishWander(runtime, config);
      }
   }

   private void tickWanderFlying(PetRuntime runtime, Location target, PluginConfig config) {
      Mob entity = runtime.entity();
      if (entity.getLocation().distanceSquared(target) < 1.0) {
         this.finishWander(runtime, config);
         return;
      }

      Vector delta = target.toVector().subtract(entity.getLocation().toVector());
      if (delta.lengthSquared() > 0.01) {
         Vector velocity = delta.multiply(0.28);
         double max = Math.max(0.1, config.behavior().flyingSpeed());
         if (velocity.lengthSquared() > max * max) {
            velocity.normalize().multiply(max);
         }

         entity.setVelocity(velocity);
      } else {
         entity.setVelocity(new Vector(0, 0, 0));
      }
   }

   private void finishWander(PetRuntime runtime, PluginConfig config) {
      runtime.wanderTarget(null);
      runtime.wanderSince(0L);
      long interval = Math.max(1, config.behavior().wanderIntervalSeconds()) * 1000L;
      runtime.nextWanderAt(System.currentTimeMillis() + interval + ThreadLocalRandom.current().nextInt(2000));
      this.stopNearOwner(runtime);
   }

   private void tickGround(PetRuntime runtime, Player owner, PluginConfig config) {
      Mob entity = runtime.entity();
      Location target = this.followTarget(runtime, owner, config);
      double distance = entity.getLocation().distance(owner.getLocation());
      if (distance > config.behavior().teleportDistance()) {
         this.teleport(runtime, owner, config);
      } else {
         boolean needsPath = runtime.lastTarget() == null
            || this.tick - runtime.lastPathTick() >= config.behavior().pathRefreshTicks()
            || !entity.getPathfinder().hasPath()
            || runtime.lastTarget().distanceSquared(target) > 0.6;
         boolean idleNearTarget = owner.getVelocity().lengthSquared() < 0.001
            && runtime.lastTarget() != null
            && entity.getLocation().distanceSquared(target) < 4.0;
         if (idleNearTarget) {
            needsPath = false;
         }

         if (needsPath) {
            runtime.lastTarget(target);
            runtime.lastPathTick(this.tick);
            boolean moved = entity.getPathfinder().moveTo(target, config.behavior().groundSpeed());
            if (moved) {
               runtime.stuckSince(0L);
            } else if (runtime.stuckSince() == 0L) {
               runtime.stuckSince(System.currentTimeMillis());
            }
         }

         if (runtime.stuckSince() > 0L && System.currentTimeMillis() - runtime.stuckSince() > config.behavior().stuckSeconds() * 1000L) {
            this.teleport(runtime, owner, config);
         }
      }
   }

   private void tickFlying(PetRuntime runtime, Player owner, PluginConfig config) {
      Mob entity = runtime.entity();
      Location target = this.followTarget(runtime, owner, config);
      double distance = entity.getLocation().distance(owner.getLocation());
      if (distance > config.behavior().teleportDistance()) {
         this.teleport(runtime, owner, config);
      } else {
         Vector delta = target.toVector().subtract(entity.getLocation().toVector());
         if (delta.lengthSquared() > 0.01) {
            Vector velocity = delta.multiply(0.28);
            double max = Math.max(0.1, config.behavior().flyingSpeed());
            if (velocity.lengthSquared() > max * max) {
               velocity.normalize().multiply(max);
            }

            entity.setVelocity(velocity);
         } else {
            entity.setVelocity(new Vector(0, 0, 0));
         }

         if (runtime.stuckSince() > 0L && System.currentTimeMillis() - runtime.stuckSince() > config.behavior().stuckSeconds() * 1000L) {
            this.teleport(runtime, owner, config);
         }
      }
   }

   private void teleport(PetRuntime runtime, Player owner, PluginConfig config) {
      Location target = this.followTarget(runtime, owner, config);
      if (!target.getWorld().equals(runtime.entity().getWorld())) {
         this.petManager.remove(owner);
         this.petManager.spawnActive(owner);
      } else {
         runtime.entity().teleport(target);
         runtime.nearOwner(false);
         runtime.lastTarget(target);
         runtime.lastPathTick(this.tick);
         runtime.stuckSince(0L);
         runtime.flyingAnchor(null);
         runtime.flyingAnchorSource(null);
         runtime.entity().setVelocity(new Vector(0, 0, 0));
      }
   }

   private Location followTarget(PetRuntime runtime, Player owner, PluginConfig config) {
      if (runtime.definition().movement() != Movement.FLYING) {
         return this.safety.followTarget(owner, runtime.definition(), config.behavior().followBehind(), config.behavior().followSide());
      }

      Location ownerLocation = owner.getLocation();
      Vector movement = owner.getVelocity().clone();
      movement.setY(0);
      Vector preferredDirection = movement.lengthSquared() > 0.0025 ? movement : null;
      Location source = runtime.flyingAnchorSource();
      double anchorDistance = config.behavior().flyingAnchorDistance();
      boolean recompute = runtime.flyingAnchor() == null
         || source == null
         || source.getWorld() != ownerLocation.getWorld()
         || source.distanceSquared(ownerLocation) > anchorDistance * anchorDistance
         || !this.safety.safe(runtime.flyingAnchor(), Movement.FLYING);
      if (recompute) {
         Location target = this.safety
            .followTarget(
               owner,
               runtime.definition(),
               config.behavior().flyingFollowBehind(),
               config.behavior().flyingFollowSide(),
               config.behavior().flyingHoverHeight(),
               preferredDirection
            );
         runtime.flyingAnchor(target);
         runtime.flyingAnchorSource(ownerLocation.clone());
      }

      return runtime.flyingAnchor();
   }
}
