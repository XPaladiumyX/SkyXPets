package net.skyxnetwork.skyxpets;

import java.lang.reflect.Constructor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import net.skyxnetwork.skyxpets.bedrock.BedrockForms;
import net.skyxnetwork.skyxpets.command.PetAdminCommand;
import net.skyxnetwork.skyxpets.command.PetsCommand;
import net.skyxnetwork.skyxpets.config.LoadedConfig;
import net.skyxnetwork.skyxpets.config.MenusConfig;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.AdminService;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.Database;
import net.skyxnetwork.skyxpets.data.PlayerIdentityService;
import net.skyxnetwork.skyxpets.integration.BedrockDetector;
import net.skyxnetwork.skyxpets.integration.VanishDetector;
import net.skyxnetwork.skyxpets.level.LevelService;
import net.skyxnetwork.skyxpets.listener.OrphanListener;
import net.skyxnetwork.skyxpets.listener.PetProtectionListener;
import net.skyxnetwork.skyxpets.listener.PlayerLifecycleListener;
import net.skyxnetwork.skyxpets.menu.BedrockMenuService;
import net.skyxnetwork.skyxpets.menu.MenuService;
import net.skyxnetwork.skyxpets.naming.RenameService;
import net.skyxnetwork.skyxpets.pet.AccessoryService;
import net.skyxnetwork.skyxpets.pet.CombatService;
import net.skyxnetwork.skyxpets.pet.FeedingService;
import net.skyxnetwork.skyxpets.pet.NameTagService;
import net.skyxnetwork.skyxpets.pet.ParticleService;
import net.skyxnetwork.skyxpets.pet.PetManager;
import net.skyxnetwork.skyxpets.pet.PetSafety;
import net.skyxnetwork.skyxpets.pet.PetTicker;
import net.skyxnetwork.skyxpets.pet.PetVisibility;
import net.skyxnetwork.skyxpets.pet.SoundService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

public final class PluginRuntime {
   private final SkyXPetsPlugin plugin;
   private final AtomicReference<LoadedConfig> loaded;
   private final Database database;
   private final DataService dataService;
   private final CombatService combatService;
   private final PetSafety safety;
   private final BedrockDetector bedrockDetector;
   private final VanishDetector vanishDetector;
   private final PetVisibility petVisibility;
   private final NameTagService nameTagService;
   private final AccessoryService accessoryService;
   private final LevelService levelService;
   private final SoundService soundService;
   private final ParticleService particleService;
   private final PetManager petManager;
   private final FeedingService feedingService;
   private final MenuService menuService;
   private final RenameService renameService;
   private final PlayerIdentityService identityService;
   private final AdminService adminService;
   private final PetTicker petTicker;
   private final PetsCommand petsCommand;
   private final PetAdminCommand adminCommand;
   private final OrphanListener orphanListener;

   public PluginRuntime(SkyXPetsPlugin plugin, LoadedConfig loaded) {
      this.plugin = plugin;
      this.loaded = new AtomicReference<>(loaded);
      this.database = new Database(loaded.config().database(), plugin.getLogger());
      this.dataService = new DataService(plugin, this.database, this::config, this::messages);
      this.combatService = new CombatService(this::config);
      this.safety = new PetSafety();
      this.bedrockDetector = new BedrockDetector(plugin.getLogger());
      this.vanishDetector = new VanishDetector(() -> this.config().integrations().vanishMetadataKeys());
      this.petVisibility = new PetVisibility(plugin, this.dataService, this.combatService);
      this.nameTagService = new NameTagService(this.bedrockDetector);
      this.accessoryService = new AccessoryService();
      this.levelService = new LevelService();
      this.soundService = new SoundService(this::config, this.dataService);
      this.particleService = new ParticleService(this::config, this.dataService, this.combatService, this.bedrockDetector);
      this.petManager = new PetManager(
         plugin,
         this::config,
         this::pets,
         this::messages,
         this.dataService,
         this.safety,
         this.petVisibility,
         this.vanishDetector,
         this.nameTagService,
         this.accessoryService
      );
      this.feedingService = new FeedingService(
         this::config,
         this::pets,
         this::messages,
         this.dataService,
         this.levelService,
         this.petManager,
         this.soundService,
         this.bedrockDetector,
         this.combatService
      );
      this.menuService = new MenuService(
         plugin, this::config, this::pets, this::menus, this::messages, this.dataService, this.petManager, this.feedingService, this.soundService
      );
      this.renameService = new RenameService(plugin, this::config, this::pets, this::messages, this.dataService, this.petManager);
      this.renameService.setMenuService(this.menuService);
      this.menuService.setRenameService(this.renameService);
      BedrockForms bedrockForms = new BedrockForms(plugin);
      BedrockMenuService bedrockMenu = new BedrockMenuService(
         plugin,
         this::config,
         this::pets,
         this::messages,
         this.dataService,
         this.petManager,
         this.feedingService,
         this.soundService,
         bedrockForms
      );
      this.menuService.setBedrockMenu(bedrockMenu);
      if (Bukkit.getPluginManager().getPlugin("StackMob") != null) {
         try {
            Class<?> hookType = Class.forName("net.skyxnetwork.skyxpets.integration.StackMobHook");
            Constructor<?> constructor = hookType.getConstructor(SkyXPetsPlugin.class);
            Bukkit.getPluginManager().registerEvents((Listener) constructor.newInstance(plugin), plugin);
            plugin.getLogger().info("StackMob integration enabled: pets are excluded from stacking.");
         } catch (Throwable throwable) {
            plugin.getLogger().warning("Could not enable StackMob pet exclusion: " + throwable);
         }
      }

      this.identityService = new PlayerIdentityService(plugin, this.dataService);
      this.adminService = new AdminService(plugin, this.dataService, this.identityService, this::pets, this::messages, this::config);
      this.petTicker = new PetTicker(
         plugin, this::config, this.dataService, this.petManager, this.safety, this.petVisibility, this.combatService, this.particleService
      );
      this.petsCommand = new PetsCommand(this::pets, this::messages, this.dataService, this.petManager, this.menuService, this.renameService);
      this.adminCommand = new PetAdminCommand(plugin, this.adminService, this::pets, this::messages, this::config);
      this.orphanListener = new OrphanListener(this.petManager);
      this.dataService.listeners(session -> {
         Player player = Bukkit.getPlayer(session.playerId());
         if (player != null && player.isOnline()) {
            this.petManager.spawnActive(player);
         }
      }, session -> {
         Player player = Bukkit.getPlayer(session.playerId());
         if (player != null && player.isOnline()) {
            this.petManager.refresh(player);
         }
      }, session -> {
         Player player = Bukkit.getPlayer(session.playerId());
         if (player != null) {
            this.petManager.remove(player);
         }
      }, session -> {
         Player player = Bukkit.getPlayer(session.playerId());
         if (player != null) {
            this.petManager.remove(player);
            this.messages().send(player, "revoked_notice");
         }
      });
   }

   public void start() {
      this.plugin
         .getServer()
         .getPluginManager()
         .registerEvents(
            new PlayerLifecycleListener(
               this.plugin, this.dataService, this.petManager, this.menuService, this.renameService, this.combatService, this.bedrockDetector
            ),
            this.plugin
         );
      this.plugin.getServer().getPluginManager().registerEvents(new PetProtectionListener(this.petManager, this.menuService, this.combatService), this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.menuService, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.renameService, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.orphanListener, this.plugin);
      this.dataService.start();
      this.petTicker.start();
      this.renameService.start();

      for (Player player : Bukkit.getOnlinePlayers()) {
         this.dataService.loadPlayer(player);
      }

      Bukkit.getScheduler().runTaskLater(this.plugin, this.orphanListener::scanLoadedWorlds, 20L);
   }

   public void reload(LoadedConfig next) {
      LoadedConfig previous = this.loaded.getAndSet(next);
      if (!previous.config().database().equals(next.config().database())) {
         this.plugin.getLogger().warning("Database settings changed. Restart the server to apply them.");
      }

      this.menuService.closeAll();
      this.renameService.clearAll();
      this.petManager.removeAll();
      this.petTicker.stop();
      this.petTicker.start();

      for (Player player : Bukkit.getOnlinePlayers()) {
         this.petManager.spawnActive(player);
      }
   }

   public void shutdown() {
      try {
         this.petTicker.stop();
         this.renameService.stop();
         this.menuService.closeAll();
         this.dataService.shutdown();
         this.petManager.removeAll();
      } catch (Exception exception) {
         this.plugin.getLogger().log(Level.WARNING, "Error while shutting down pet services", exception);
      } finally {
         this.database.close();
      }
   }

   public PluginConfig config() {
      return this.loaded.get().config();
   }

   public PetRegistry pets() {
      return this.loaded.get().pets();
   }

   public Messages messages() {
      return this.loaded.get().messages();
   }

   public MenusConfig menus() {
      return this.loaded.get().menus();
   }

   public DataService dataService() {
      return this.dataService;
   }

   public PetManager petManager() {
      return this.petManager;
   }

   public PetsCommand petsCommand() {
      return this.petsCommand;
   }

   public PetAdminCommand adminCommand() {
      return this.adminCommand;
   }
}
