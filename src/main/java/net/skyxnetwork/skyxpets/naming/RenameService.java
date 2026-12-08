package net.skyxnetwork.skyxpets.naming;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.NamingSettings;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import net.skyxnetwork.skyxpets.menu.MenuService;
import net.skyxnetwork.skyxpets.menu.PetMenuHolder;
import net.skyxnetwork.skyxpets.pet.PetManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;

public final class RenameService implements Listener, Runnable {
   private final SkyXPetsPlugin plugin;
   private final Supplier<PluginConfig> config;
   private final Supplier<PetRegistry> pets;
   private final Supplier<Messages> messages;
   private final DataService dataService;
   private final PetManager petManager;
   private final Map<UUID, RenameService.RenameSession> sessions = new ConcurrentHashMap<>();
   private MenuService menuService;
   private BukkitTask task;

   public RenameService(
      SkyXPetsPlugin plugin,
      Supplier<PluginConfig> config,
      Supplier<PetRegistry> pets,
      Supplier<Messages> messages,
      DataService dataService,
      PetManager petManager
   ) {
      this.plugin = plugin;
      this.config = config;
      this.pets = pets;
      this.messages = messages;
      this.dataService = dataService;
      this.petManager = petManager;
   }

   public void setMenuService(MenuService menuService) {
      this.menuService = menuService;
   }

   public void start() {
      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this, 20L, 20L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      this.sessions.clear();
   }

   public boolean start(Player player, String petId) {
      PlayerSession session = this.dataService.session(player);
      if (session != null && session.ready() && this.dataService.databaseReady()) {
         PetDefinition definition = this.pets.get().get(petId);
         OwnedPet pet = session.data().ownedPet(petId);
         if (definition != null && pet != null && !pet.revoked()) {
            NamingSettings naming = this.config.get().naming();
            if (pet.level() < this.config.get().leveling().rewards().naming()) {
               this.messages.get().send(player, "rename_locked", Map.of("level", Integer.toString(this.config.get().leveling().rewards().naming())));
               return false;
            }

            if (player.getOpenInventory().getTopInventory().getHolder() instanceof PetMenuHolder) {
               player.closeInventory();
            }

            this.sessions.put(player.getUniqueId(), new RenameService.RenameSession(petId, System.currentTimeMillis() + naming.timeoutSeconds() * 1000L));
            this.messages.get().send(player, "rename_prompt");
            return true;
         } else {
            this.messages.get().send(player, "not_owned");
            return false;
         }
      } else {
         this.messages.get().send(player, "data_unavailable");
         return false;
      }
   }

   public void cancel(Player player) {
      if (this.sessions.remove(player.getUniqueId()) != null) {
         this.messages.get().send(player, "rename_cancel");
      }
   }

   public void clear(UUID playerId) {
      this.sessions.remove(playerId);
   }

   public void clearAll() {
      this.sessions.clear();
   }

   @Override
   public void run() {
      long now = System.currentTimeMillis();
      this.sessions.forEach((playerId, session) -> {
         if (session.expiresAt() <= now) {
            this.sessions.remove(playerId, session);
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
               this.messages.get().send(player, "rename_timeout");
            }
         }
      });
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onChat(AsyncChatEvent event) {
      Player player = event.getPlayer();
      RenameService.RenameSession session = this.sessions.get(player.getUniqueId());
      if (session != null) {
         event.setCancelled(true);
         String input = PlainTextComponentSerializer.plainText().serialize(event.message());
         NamingSettings settings = this.config.get().naming();
         if (input.trim().equalsIgnoreCase(settings.cancelKeyword())) {
            this.sessions.remove(player.getUniqueId(), session);
            this.main(() -> this.messages.get().send(player, "rename_cancel"));
         } else {
            NameValidator validator = new NameValidator(settings.minLength(), settings.maxLength(), settings.blockedWords());
            NameValidator.Result result = validator.validate(input);
            if (!result.valid()) {
               this.main(() -> {
                  if (result.reason() == NameValidator.Reason.BLOCKED) {
                     this.messages.get().send(player, "rename_blocked");
                  } else {
                     this.messages.get().send(player, "rename_invalid");
                  }
               });
            } else if (session.expiresAt() <= System.currentTimeMillis()) {
               this.sessions.remove(player.getUniqueId(), session);
               this.main(() -> this.messages.get().send(player, "rename_timeout"));
            } else {
               this.main(() -> this.applyRename(player, session, result.normalized()));
            }
         }
      }
   }

   private void applyRename(Player player, RenameService.RenameSession session, String name) {
      if (this.sessions.remove(player.getUniqueId(), session)) {
         PlayerSession playerSession = this.dataService.session(player);
         if (playerSession != null && playerSession.ready()) {
            OwnedPet pet = playerSession.data().ownedPet(session.petId());
            PetDefinition definition = this.pets.get().get(session.petId());
            if (pet != null && !pet.revoked() && definition != null) {
               pet.customName(name);
               this.dataService.markDirty(playerSession);
               this.petManager.refresh(player);
               this.messages.get().send(player, "rename_success", Map.of("name", name));
               if (this.menuService != null) {
                  this.menuService.openDetails(player, session.petId());
               }
            } else {
               this.messages.get().send(player, "not_owned");
            }
         } else {
            this.messages.get().send(player, "data_unavailable");
         }
      }
   }

   private void main(Runnable runnable) {
      Bukkit.getScheduler().runTask(this.plugin, runnable);
   }

   private record RenameSession(String petId, long expiresAt) {
   }
}
