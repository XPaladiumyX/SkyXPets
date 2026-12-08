package net.skyxnetwork.skyxpets.data;

import java.time.Instant;
import java.util.UUID;
import net.skyxnetwork.skyxpets.config.PetDefinition;

public final class OwnedPet {
   private final UUID ownerId;
   private final String petId;
   private String customName;
   private String colorId;
   private int level;
   private int xp;
   private String variantId;
   private String accessoryId;
   private Instant grantedAt;
   private Instant revokedAt;
   private long version;

   public OwnedPet(
      UUID ownerId,
      String petId,
      String customName,
      String colorId,
      int level,
      int xp,
      String variantId,
      String accessoryId,
      Instant grantedAt,
      Instant revokedAt,
      long version
   ) {
      this.ownerId = ownerId;
      this.petId = petId;
      this.customName = customName;
      this.colorId = colorId;
      this.level = level;
      this.xp = xp;
      this.variantId = variantId;
      this.accessoryId = accessoryId;
      this.grantedAt = grantedAt;
      this.revokedAt = revokedAt;
      this.version = version;
   }

   public OwnedPet copy() {
      return new OwnedPet(
         this.ownerId,
         this.petId,
         this.customName,
         this.colorId,
         this.level,
         this.xp,
         this.variantId,
         this.accessoryId,
         this.grantedAt,
         this.revokedAt,
         this.version
      );
   }

   public String effectiveName(PetDefinition definition) {
      return this.customName != null && !this.customName.isBlank() ? this.customName : definition.displayName();
   }

   public boolean revoked() {
      return this.revokedAt != null;
   }

   public UUID ownerId() {
      return this.ownerId;
   }

   public String petId() {
      return this.petId;
   }

   public String customName() {
      return this.customName;
   }

   public void customName(String customName) {
      this.customName = customName;
   }

   public String colorId() {
      return this.colorId;
   }

   public void colorId(String colorId) {
      this.colorId = colorId;
   }

   public int level() {
      return this.level;
   }

   public void level(int level) {
      this.level = level;
   }

   public int xp() {
      return this.xp;
   }

   public void xp(int xp) {
      this.xp = xp;
   }

   public String variantId() {
      return this.variantId;
   }

   public void variantId(String variantId) {
      this.variantId = variantId;
   }

   public String accessoryId() {
      return this.accessoryId;
   }

   public void accessoryId(String accessoryId) {
      this.accessoryId = accessoryId;
   }

   public Instant grantedAt() {
      return this.grantedAt;
   }

   public void grantedAt(Instant grantedAt) {
      this.grantedAt = grantedAt;
   }

   public Instant revokedAt() {
      return this.revokedAt;
   }

   public void revokedAt(Instant revokedAt) {
      this.revokedAt = revokedAt;
   }

   public long version() {
      return this.version;
   }

   public void version(long version) {
      this.version = version;
   }
}
