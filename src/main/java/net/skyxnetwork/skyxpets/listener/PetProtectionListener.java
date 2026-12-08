package net.skyxnetwork.skyxpets.listener;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import net.skyxnetwork.skyxpets.menu.MenuService;
import net.skyxnetwork.skyxpets.pet.CombatService;
import net.skyxnetwork.skyxpets.pet.PetManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class PetProtectionListener implements Listener {
   private final PetManager petManager;
   private final MenuService menuService;
   private final CombatService combatService;

   public PetProtectionListener(PetManager petManager, MenuService menuService, CombatService combatService) {
      this.petManager = petManager;
      this.menuService = menuService;
      this.combatService = combatService;
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onCreatureSpawn(CreatureSpawnEvent event) {
      if (event.isCancelled() && this.petManager.isPetSpawnInProgress(event.getEntityType())) {
         event.setCancelled(false);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onInteract(PlayerInteractEntityEvent event) {
      Entity clicked = event.getRightClicked();
      if (this.petManager.isPet(clicked)) {
         event.setCancelled(true);
         if (event.getHand() == EquipmentSlot.HAND) {
            Player player = event.getPlayer();
            if (this.petManager.isOwnedBy(clicked, player)) {
               if (player.isSneaking()) {
                  String petId = this.petManager.petId(clicked);
                  if (petId != null) {
                     this.menuService.openDetails(player, petId);
                  }
               }
            }
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onInteractAt(PlayerInteractAtEntityEvent event) {
      if (this.petManager.isPet(event.getRightClicked())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onDamage(EntityDamageEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onDamageByEntity(EntityDamageByEntityEvent event) {
      if (!this.petManager.isPet(event.getEntity()) && !this.petManager.isPet(event.getDamager())) {
         Player attacker = this.playerFrom(event.getDamager());
         if (attacker != null) {
            this.combatService.mark(attacker);
         }

         if (event.getEntity() instanceof Player victim) {
            this.combatService.mark(victim);
         }
      } else {
         event.setCancelled(true);
      }
   }

   private Player playerFrom(Entity entity) {
      if (entity instanceof Player player) {
         return player;
      } else {
         return entity instanceof Projectile projectile && projectile.getShooter() instanceof Player player ? player : null;
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onTarget(EntityTargetEvent event) {
      if (event.getTarget() != null && this.petManager.isPet(event.getTarget())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onTargetLiving(EntityTargetLivingEntityEvent event) {
      if (event.getTarget() != null && this.petManager.isPet(event.getTarget())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onLeash(PlayerLeashEntityEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onTame(EntityTameEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onBreed(EntityBreedEvent event) {
      if (this.petManager.isPet(event.getEntity()) || this.petManager.isPet(event.getMother()) || this.petManager.isPet(event.getFather())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onMount(EntityMountEvent event) {
      if (this.petManager.isPet(event.getEntity()) || this.petManager.isPet(event.getMount())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onPortal(EntityPortalEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onTransform(EntityTransformEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onCombust(EntityCombustEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onPickup(EntityPickupItemEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onDrop(EntityDropItemEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onDeath(EntityDeathEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
         event.getDrops().clear();
         event.setDroppedExp(0);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onGameEvent(BlockReceiveGameEvent event) {
      if (event.getEntity() != null && this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onKnockback(EntityKnockbackEvent event) {
      if (this.petManager.isPet(event.getEntity())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onProjectileHit(ProjectileHitEvent event) {
      if (event.getHitEntity() != null && this.petManager.isPet(event.getHitEntity())) {
         event.setCancelled(true);
      }
   }
}
