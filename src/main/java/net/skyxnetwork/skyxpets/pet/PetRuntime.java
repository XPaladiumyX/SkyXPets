package net.skyxnetwork.skyxpets.pet;

import java.util.UUID;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import org.bukkit.Location;
import org.bukkit.entity.Mob;

public final class PetRuntime {
   private final UUID ownerId;
   private OwnedPet pet;
   private final PetDefinition definition;
   private final Mob entity;
   private boolean combatHidden;
   private boolean hidden;
   private boolean nearOwner;
   private Location wanderTarget;
   private long nextWanderAt;
   private long wanderSince;
   private Location lastTarget;
   private Location flyingAnchor;
   private Location flyingAnchorSource;
   private long lastPathTick;
   private long stuckSince;
   private long lastLookTick;
   private long lastProgressCheck;
   private Location lastPosition;
   private int particleTick;

   public PetRuntime(UUID ownerId, OwnedPet pet, PetDefinition definition, Mob entity) {
      this.ownerId = ownerId;
      this.pet = pet;
      this.definition = definition;
      this.entity = entity;
   }

   public UUID ownerId() {
      return this.ownerId;
   }

   public OwnedPet pet() {
      return this.pet;
   }

   public void pet(OwnedPet pet) {
      this.pet = pet;
   }

   public PetDefinition definition() {
      return this.definition;
   }

   public Mob entity() {
      return this.entity;
   }

   public boolean combatHidden() {
      return this.combatHidden;
   }

   public void combatHidden(boolean combatHidden) {
      this.combatHidden = combatHidden;
   }

   public boolean hidden() {
      return this.hidden;
   }

   public void hidden(boolean hidden) {
      this.hidden = hidden;
   }

   public boolean nearOwner() {
      return this.nearOwner;
   }

   public void nearOwner(boolean nearOwner) {
      this.nearOwner = nearOwner;
   }

   public Location wanderTarget() {
      return this.wanderTarget;
   }

   public void wanderTarget(Location wanderTarget) {
      this.wanderTarget = wanderTarget;
   }

   public long nextWanderAt() {
      return this.nextWanderAt;
   }

   public void nextWanderAt(long nextWanderAt) {
      this.nextWanderAt = nextWanderAt;
   }

   public long wanderSince() {
      return this.wanderSince;
   }

   public void wanderSince(long wanderSince) {
      this.wanderSince = wanderSince;
   }

   public Location flyingAnchor() {
      return this.flyingAnchor;
   }

   public void flyingAnchor(Location flyingAnchor) {
      this.flyingAnchor = flyingAnchor;
   }

   public Location flyingAnchorSource() {
      return this.flyingAnchorSource;
   }

   public void flyingAnchorSource(Location flyingAnchorSource) {
      this.flyingAnchorSource = flyingAnchorSource;
   }

   public Location lastTarget() {
      return this.lastTarget;
   }

   public void lastTarget(Location lastTarget) {
      this.lastTarget = lastTarget;
   }

   public long lastPathTick() {
      return this.lastPathTick;
   }

   public void lastPathTick(long lastPathTick) {
      this.lastPathTick = lastPathTick;
   }

   public long stuckSince() {
      return this.stuckSince;
   }

   public void stuckSince(long stuckSince) {
      this.stuckSince = stuckSince;
   }

   public long lastLookTick() {
      return this.lastLookTick;
   }

   public void lastLookTick(long lastLookTick) {
      this.lastLookTick = lastLookTick;
   }

   public long lastProgressCheck() {
      return this.lastProgressCheck;
   }

   public void lastProgressCheck(long lastProgressCheck) {
      this.lastProgressCheck = lastProgressCheck;
   }

   public Location lastPosition() {
      return this.lastPosition;
   }

   public void lastPosition(Location lastPosition) {
      this.lastPosition = lastPosition;
   }

   public int particleTick() {
      return this.particleTick;
   }

   public void particleTick(int particleTick) {
      this.particleTick = particleTick;
   }
}
