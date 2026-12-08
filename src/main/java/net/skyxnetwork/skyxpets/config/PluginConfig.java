package net.skyxnetwork.skyxpets.config;

public record PluginConfig(
   DatabaseSettings database,
   NetworkSettings network,
   BehaviorSettings behavior,
   LevelSettings leveling,
   NamingSettings naming,
   StoreSettings store,
   ColorsSettings colors,
   ParticleSettings particles,
   SoundSettings sounds,
   IntegrationSettings integrations
) {
}
