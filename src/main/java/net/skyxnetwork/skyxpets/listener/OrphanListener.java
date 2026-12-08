package net.skyxnetwork.skyxpets.listener;

import java.util.UUID;
import net.skyxnetwork.skyxpets.pet.PetManager;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;

public final class OrphanListener implements Listener {
   private final PetManager petManager;

   public OrphanListener(PetManager petManager) {
      this.petManager = petManager;
   }

   @EventHandler
   public void onEntitiesLoad(EntitiesLoadEvent event) {
      for (Entity entity : event.getEntities()) {
         this.cleanup(entity);
      }
   }

   @EventHandler
   public void onChunkLoad(ChunkLoadEvent event) {
      for (Entity entity : event.getChunk().getEntities()) {
         this.cleanup(entity);
      }
   }

   @EventHandler
   public void onEntitiesUnload(EntitiesUnloadEvent event) {
      for (Entity entity : event.getEntities()) {
         if (this.petManager.isPet(entity)) {
            UUID owner = this.petManager.ownerOf(entity);
            if (owner != null && this.petManager.runtime(entity) != null) {
               this.petManager.remove(owner);
            } else {
               this.petManager.forceRemoveOrphan(entity);
            }
         }
      }
   }

   public void scanLoadedWorlds() {
      for (World world : Bukkit.getWorlds()) {
         for (Chunk chunk : world.getLoadedChunks()) {
            for (Entity entity : chunk.getEntities()) {
               this.cleanup(entity);
            }
         }
      }
   }

   private void cleanup(Entity entity) {
      if (this.petManager.isPet(entity) && this.petManager.runtime(entity) == null) {
         this.petManager.forceRemoveOrphan(entity);
      }
   }
}
