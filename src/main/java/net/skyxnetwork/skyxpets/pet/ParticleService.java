package net.skyxnetwork.skyxpets.pet;

import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.config.ParticleSettings;
import net.skyxnetwork.skyxpets.config.ParticleSpec;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import net.skyxnetwork.skyxpets.integration.BedrockDetector;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

public final class ParticleService {
   private final Supplier<PluginConfig> config;
   private final DataService dataService;
   private final CombatService combatService;
   private final BedrockDetector bedrockDetector;

   public ParticleService(Supplier<PluginConfig> config, DataService dataService, CombatService combatService, BedrockDetector bedrockDetector) {
      this.config = config;
      this.dataService = dataService;
      this.combatService = combatService;
      this.bedrockDetector = bedrockDetector;
   }

   public void tick(PetRuntime runtime) {
      PluginConfig current = this.config.get();
      if (current != null && current.particles().enabled()) {
         Player owner = Bukkit.getPlayer(runtime.ownerId());
         if (owner != null && owner.isOnline()) {
            PlayerSession session = this.dataService.session(owner);
            boolean ownerParticles = session == null || session.data() == null || session.data().settings().particlesEnabled();
            boolean ownerHidden = session != null && session.data() != null && session.data().settings().hidden();
            boolean combatHidden = this.combatService.isActive(owner);
            Location location = runtime.entity().getLocation();
            int level = runtime.pet().level();
            int trailLevel = current.leveling().rewards().particleTrail();
            int bonusLevel = current.leveling().rewards().accessories();
            int auraLevel = current.leveling().rewards().aura();
            int mythicLevel = current.leveling().rewards().mythic();
            ParticleSettings particles = current.particles();
            if (level >= trailLevel) {
               this.emit(runtime, particles.trail(), location.clone().add(0.0, 0.3, 0.0), owner, ownerParticles, ownerHidden, combatHidden);
            }

            if (level >= bonusLevel && !runtime.definition().hasAccessories()) {
               this.emit(runtime, particles.bonusTrail(), location.clone().add(0.0, 0.6, 0.0), owner, ownerParticles, ownerHidden, combatHidden);
            }

            if (level >= auraLevel) {
               this.emit(runtime, particles.aura(), location.clone().add(0.0, 0.5, 0.0), owner, ownerParticles, ownerHidden, combatHidden);
            }

            if (level >= mythicLevel) {
               this.emit(runtime, particles.mythic(), location.clone().add(0.0, 0.9, 0.0), owner, ownerParticles, ownerHidden, combatHidden);
            }
         }
      }
   }

   private void emit(PetRuntime runtime, ParticleSpec spec, Location location, Player owner, boolean ownerParticles, boolean ownerHidden, boolean combatHidden) {
      PluginConfig current = this.config.get();
      double viewDistanceSquared = current.particles().viewDistance() * current.particles().viewDistance();

      for (Player viewer : location.getWorld().getPlayers()) {
         if (!(viewer.getLocation().distanceSquared(location) > viewDistanceSquared)
            && (!viewer.getUniqueId().equals(owner.getUniqueId()) || ownerParticles && !ownerHidden && !combatHidden)) {
            Particle particle = current.particles().bedrockFallback();
            if (!this.bedrockDetector.isBedrock(viewer)) {
               particle = spec.particle();
            }

            viewer.spawnParticle(particle, location, spec.count(), spec.offsetX(), spec.offsetY(), spec.offsetZ(), spec.speed());
         }
      }
   }
}
