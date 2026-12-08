package net.skyxnetwork.skyxpets.data;

public record PlayerSettings(String lastName, String activePetId, boolean hidden, boolean soundsEnabled, boolean particlesEnabled, long version) {
   public PlayerSettings withActivePet(String activePetId) {
      return new PlayerSettings(this.lastName, activePetId, this.hidden, this.soundsEnabled, this.particlesEnabled, this.version);
   }

   public PlayerSettings withHidden(boolean hidden) {
      return new PlayerSettings(this.lastName, this.activePetId, hidden, this.soundsEnabled, this.particlesEnabled, this.version);
   }

   public PlayerSettings withSounds(boolean soundsEnabled) {
      return new PlayerSettings(this.lastName, this.activePetId, this.hidden, soundsEnabled, this.particlesEnabled, this.version);
   }

   public PlayerSettings withParticles(boolean particlesEnabled) {
      return new PlayerSettings(this.lastName, this.activePetId, this.hidden, this.soundsEnabled, particlesEnabled, this.version);
   }

   public PlayerSettings withName(String lastName) {
      return new PlayerSettings(lastName, this.activePetId, this.hidden, this.soundsEnabled, this.particlesEnabled, this.version);
   }

   public PlayerSettings withVersion(long version) {
      return new PlayerSettings(this.lastName, this.activePetId, this.hidden, this.soundsEnabled, this.particlesEnabled, version);
   }
}
