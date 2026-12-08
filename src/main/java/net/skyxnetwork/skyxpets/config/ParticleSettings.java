package net.skyxnetwork.skyxpets.config;

import org.bukkit.Particle;

public record ParticleSettings(
   boolean enabled,
   int intervalTicks,
   double viewDistance,
   Particle bedrockFallback,
   ParticleSpec trail,
   ParticleSpec bonusTrail,
   ParticleSpec aura,
   ParticleSpec mythic,
   ParticleSpec levelUp
) {
}
