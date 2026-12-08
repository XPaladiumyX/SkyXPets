package net.skyxnetwork.skyxpets.integration;

import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import uk.antiperson.stackmob.entity.StackEntity;
import uk.antiperson.stackmob.events.StackMergeEvent;
import uk.antiperson.stackmob.events.StackSpawnEvent;

/**
 * Prevents StackMob from touching SkyXPets pets.
 *
 * <p>This class is loaded only when StackMob is installed so the plugin still
 * works on servers without StackMob.</p>
 */
public final class StackMobHook implements Listener {

    private final NamespacedKey petKey;

    public StackMobHook(SkyXPetsPlugin plugin) {
        this.petKey = new NamespacedKey(plugin, "pet");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onStackSpawn(StackSpawnEvent event) {
        if (this.isPet(event.getLivingEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onStackMerge(StackMergeEvent event) {
        if (this.isPet(event.getStackEntity()) || this.isPet(event.getNearbyStackEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            this.cleanup(entity);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChunkLoad(ChunkLoadEvent event) {
        for (Entity entity : event.getChunk().getEntities()) {
            this.cleanup(entity);
        }
    }

    private void cleanup(Entity entity) {
        if (this.isPet(entity) && this.hasStackMobData(entity)) {
            // A pet that was already stacked cannot be safely split because one
            // physical entity represents several pets. Remove it; PetTicker
            // respawns the active pet from its owner data.
            entity.remove();
        }
    }

    private boolean isPet(StackEntity stack) {
        return stack != null && this.isPet(stack.getEntity());
    }

    private boolean isPet(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(this.petKey, PersistentDataType.BYTE);
    }

    private boolean hasStackMobData(Entity entity) {
        for (NamespacedKey key : entity.getPersistentDataContainer().getKeys()) {
            if (key.getNamespace().equalsIgnoreCase("stackmob")) {
                return true;
            }
        }
        return false;
    }
}
