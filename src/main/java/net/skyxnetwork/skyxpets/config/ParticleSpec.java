package net.skyxnetwork.skyxpets.config;

import org.bukkit.Particle;

public record ParticleSpec(Particle particle, int count, double offsetX, double offsetY, double offsetZ, double speed) {
}
