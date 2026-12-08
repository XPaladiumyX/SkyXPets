package net.skyxnetwork.skyxpets.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;

public final class PlayerData {
   private final UUID playerId;
   private PlayerSettings settings;
   private final Map<String, OwnedPet> ownedPets = new LinkedHashMap<>();
   private boolean loaded;

   public PlayerData(UUID playerId, PlayerSettings settings) {
      this.playerId = playerId;
      this.settings = settings;
   }

   public UUID playerId() {
      return this.playerId;
   }

   public PlayerSettings settings() {
      return this.settings;
   }

   public void settings(PlayerSettings settings) {
      this.settings = settings;
   }

   public Map<String, OwnedPet> ownedPets() {
      return this.ownedPets;
   }

   public OwnedPet ownedPet(String petId) {
      return this.ownedPets.get(petId);
   }

   public boolean owns(String petId) {
      OwnedPet pet = this.ownedPets.get(petId);
      return pet != null && !pet.revoked();
   }

   public List<OwnedPet> currentPets() {
      List<OwnedPet> result = new ArrayList<>();

      for (OwnedPet pet : this.ownedPets.values()) {
         if (!pet.revoked()) {
            result.add(pet);
         }
      }

      return result;
   }

   public OwnedPet activePet(PetRegistry registry) {
      String active = this.settings.activePetId();
      if (active == null) {
         return null;
      }

      OwnedPet pet = this.ownedPets.get(active);
      return pet != null && !pet.revoked() && registry.get(active) != null ? pet : null;
   }

   public void put(OwnedPet pet) {
      this.ownedPets.put(pet.petId(), pet);
   }

   public boolean loaded() {
      return this.loaded;
   }

   public void loaded(boolean loaded) {
      this.loaded = loaded;
   }

   public PetDefinition definition(PetRegistry registry, OwnedPet pet) {
      return registry.get(pet.petId());
   }
}
