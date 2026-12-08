package net.skyxnetwork.skyxpets.listener;

import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.integration.BedrockDetector;
import net.skyxnetwork.skyxpets.menu.MenuService;
import net.skyxnetwork.skyxpets.naming.RenameService;
import net.skyxnetwork.skyxpets.pet.CombatService;
import net.skyxnetwork.skyxpets.pet.PetManager;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class PlayerLifecycleListener implements Listener {
   private final SkyXPetsPlugin plugin;
   private final DataService dataService;
   private final PetManager petManager;
   private final MenuService menuService;
   private final RenameService renameService;
   private final CombatService combatService;
   private final BedrockDetector bedrockDetector;

   public PlayerLifecycleListener(
      SkyXPetsPlugin plugin,
      DataService dataService,
      PetManager petManager,
      MenuService menuService,
      RenameService renameService,
      CombatService combatService,
      BedrockDetector bedrockDetector
   ) {
      this.plugin = plugin;
      this.dataService = dataService;
      this.petManager = petManager;
      this.menuService = menuService;
      this.renameService = renameService;
      this.combatService = combatService;
      this.bedrockDetector = bedrockDetector;
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onJoin(PlayerJoinEvent event) {
      this.dataService.loadPlayer(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      Player player = event.getPlayer();
      this.menuService.close(player.getUniqueId());
      this.renameService.clear(player.getUniqueId());
      this.combatService.clear(player.getUniqueId());
      this.petManager.remove(player);
      this.dataService.unload(player);
      this.bedrockDetector.clear(player.getUniqueId());
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onDeath(PlayerDeathEvent event) {
      this.petManager.remove(event.getEntity());
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onRespawn(PlayerRespawnEvent event) {
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.petManager.spawnActive(event.getPlayer()));
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onWorldChange(PlayerChangedWorldEvent event) {
      this.petManager.remove(event.getPlayer());
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.petManager.spawnActive(event.getPlayer()));
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onGameMode(PlayerGameModeChangeEvent event) {
      if (event.getNewGameMode() == GameMode.SPECTATOR) {
         this.petManager.remove(event.getPlayer());
      } else {
         this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.petManager.spawnActive(event.getPlayer()));
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onTeleport(PlayerTeleportEvent event) {
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.petManager.refresh(event.getPlayer()));
   }
}
