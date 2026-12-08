package net.skyxnetwork.skyxpets.menu;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.inventory.Inventory;

public final class MenuSession {
   private final UUID playerId;
   private final MenuSession.Type type;
   private final PetMenuHolder holder;
   private final Inventory inventory;
   private final Map<Integer, MenuAction> actions = new HashMap<>();
   private final int page;
   private final String petId;

   public MenuSession(UUID playerId, MenuSession.Type type, PetMenuHolder holder, Inventory inventory, int page, String petId) {
      this.playerId = playerId;
      this.type = type;
      this.holder = holder;
      this.inventory = inventory;
      this.page = page;
      this.petId = petId;
   }

   public UUID playerId() {
      return this.playerId;
   }

   public MenuSession.Type type() {
      return this.type;
   }

   public PetMenuHolder holder() {
      return this.holder;
   }

   public Inventory inventory() {
      return this.inventory;
   }

   public Map<Integer, MenuAction> actions() {
      return this.actions;
   }

   public int page() {
      return this.page;
   }

   public String petId() {
      return this.petId;
   }

   public enum Type {
      MAIN,
      DETAILS,
      CUSTOMIZE,
      SETTINGS,
      COLORS,
      VARIANTS,
      ACCESSORIES;
   }
}
