package net.skyxnetwork.skyxpets.menu;

import java.util.UUID;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class PetMenuHolder implements InventoryHolder {
   private final UUID playerId;
   private final long sessionId;
   private Inventory inventory;

   public PetMenuHolder(UUID playerId, long sessionId) {
      this.playerId = playerId;
      this.sessionId = sessionId;
   }

   public UUID playerId() {
      return this.playerId;
   }

   public long sessionId() {
      return this.sessionId;
   }

   public void inventory(Inventory inventory) {
      this.inventory = inventory;
   }

   public Inventory getInventory() {
      return this.inventory;
   }
}
