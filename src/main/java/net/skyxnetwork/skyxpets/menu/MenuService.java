package net.skyxnetwork.skyxpets.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.config.AccessoryOption;
import net.skyxnetwork.skyxpets.config.ButtonSpec;
import net.skyxnetwork.skyxpets.config.ColorOption;
import net.skyxnetwork.skyxpets.config.EntryMenuSpec;
import net.skyxnetwork.skyxpets.config.MenuSpec;
import net.skyxnetwork.skyxpets.config.MenusConfig;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.config.ProgressBarSettings;
import net.skyxnetwork.skyxpets.config.VariantOption;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import net.skyxnetwork.skyxpets.data.PlayerData;
import net.skyxnetwork.skyxpets.naming.RenameService;
import net.skyxnetwork.skyxpets.pet.FeedingService;
import net.skyxnetwork.skyxpets.pet.PetManager;
import net.skyxnetwork.skyxpets.pet.SoundService;
import net.skyxnetwork.skyxpets.util.ItemUtil;
import net.skyxnetwork.skyxpets.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class MenuService implements Listener {
   private final SkyXPetsPlugin plugin;
   private final Supplier<PluginConfig> config;
   private final Supplier<PetRegistry> pets;
   private final Supplier<MenusConfig> menus;
   private final Supplier<Messages> messages;
   private final DataService dataService;
   private final PetManager petManager;
   private final FeedingService feedingService;
   private final SoundService soundService;
   private final Map<UUID, MenuSession> sessions = new ConcurrentHashMap<>();
   private final AtomicLong sessionCounter = new AtomicLong();
   private RenameService renameService;
   private BedrockMenuService bedrockMenu;

   public MenuService(
      SkyXPetsPlugin plugin,
      Supplier<PluginConfig> config,
      Supplier<PetRegistry> pets,
      Supplier<MenusConfig> menus,
      Supplier<Messages> messages,
      DataService dataService,
      PetManager petManager,
      FeedingService feedingService,
      SoundService soundService
   ) {
      this.plugin = plugin;
      this.config = config;
      this.pets = pets;
      this.menus = menus;
      this.messages = messages;
      this.dataService = dataService;
      this.petManager = petManager;
      this.feedingService = feedingService;
      this.soundService = soundService;
   }

   public void setRenameService(RenameService renameService) {
      this.renameService = renameService;
   }

   public void setBedrockMenu(BedrockMenuService bedrockMenu) {
      this.bedrockMenu = bedrockMenu;
   }

   public void openMain(Player player) {
      if (this.bedrockMenu != null && this.bedrockMenu.openMain(player)) {
         return;
      }

      this.openMain(player, 0);
   }

   private void openMain(Player player, int requestedPage) {
      PlayerData data = this.readyData(player);
      if (data != null) {
         MenusConfig menuConfig = this.menus.get();
         MenuSpec spec = menuConfig.main();
         List<PetDefinition> definitions = this.pets.get().ordered();
         int pageSize = spec.petSlots().size();
         int pages = Math.max(1, (definitions.size() + pageSize - 1) / pageSize);
         int page = Math.max(0, Math.min(requestedPage, pages - 1));
         MenuSession session = this.create(player, MenuSession.Type.MAIN, spec, page, null, Map.of());
         int start = page * pageSize;

         for (int index = 0; index < pageSize && start + index < definitions.size(); index++) {
            PetDefinition definition = definitions.get(start + index);
            int slot = spec.petSlots().get(index);
            OwnedPet pet = data.ownedPet(definition.id());
            if (pet != null && !pet.revoked()) {
               Map<String, String> placeholders = this.petPlaceholders(definition, pet);
               ItemStack item = ItemUtil.item(
                  definition.menuIcon(),
                  Text.render(menuConfig.petEntry().ownedName(), placeholders),
                  this.petLore(menuConfig.petEntry().ownedLore(), definition, placeholders)
               );
               this.place(session, slot, item, new MenuAction(MenuAction.Action.OPEN_PET, definition.id()));
            } else {
               Map<String, String> placeholders = this.petPlaceholders(definition, null);
               ItemStack item = ItemUtil.item(
                  definition.menuIcon(),
                  Text.render(menuConfig.petEntry().lockedName(), placeholders),
                  this.petLore(menuConfig.petEntry().lockedLore(), definition, placeholders)
               );
               this.place(session, slot, item, MenuAction.of(MenuAction.Action.STORE));
            }
         }

         if (pages > 1) {
            if (page > 0) {
               this.placeButton(session, spec.button("previous"), new MenuAction(MenuAction.Action.PREVIOUS, Integer.toString(page - 1)), Map.of());
            }

            if (page < pages - 1) {
               this.placeButton(session, spec.button("next"), new MenuAction(MenuAction.Action.NEXT, Integer.toString(page + 1)), Map.of());
            }
         }

         this.placeButton(session, spec.button("settings"), MenuAction.of(MenuAction.Action.SETTINGS), Map.of());
         this.finishOpen(player, session);
      }
   }

   public void openDetails(Player player, String petId) {
      PlayerData data = this.readyData(player);
      if (data != null) {
         PetDefinition definition = this.pets.get().get(petId);
         OwnedPet pet = data.ownedPet(petId);
         if (definition != null && pet != null && !pet.revoked()) {
            MenusConfig menuConfig = this.menus.get();
            MenuSpec spec = menuConfig.details();
            Map<String, String> titlePlaceholders = Map.of("pet", pet.effectiveName(definition));
            MenuSession session = this.create(player, MenuSession.Type.DETAILS, spec, 0, petId, titlePlaceholders);
            ProgressBarSettings bar = this.config.get().leveling().progressBar();
            int required = this.config.get().leveling().curve().requiredFor(pet.level());
            boolean max = pet.level() >= this.config.get().leveling().maxLevel();
            int percent = max ? 100 : (required <= 0 ? 100 : Math.min(100, (int)Math.round(pet.xp() * 100.0 / required)));
            String barText = this.bar(bar, percent);
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("pet", pet.effectiveName(definition));
            placeholders.put("level", Integer.toString(pet.level()));
            placeholders.put("xp", Integer.toString(pet.xp()));
            placeholders.put("required", max ? bar.maxLabel() : Integer.toString(required));
            placeholders.put("percent", Integer.toString(percent));
            placeholders.put("bar", barText);
            placeholders.put("description", definition.description().isEmpty() ? "" : definition.description().getFirst());
            ButtonSpec xpSpec = spec.button("xp");
            this.placeItem(
               session, xpSpec.slot(), ItemUtil.item(xpSpec.material(), Text.render(xpSpec.name(), placeholders), Text.renderList(xpSpec.lore(), placeholders))
            );
            if (data.settings().activePetId() != null && data.settings().activePetId().equals(petId)) {
               this.placeButton(session, spec.button("away"), MenuAction.of(MenuAction.Action.AWAY), placeholders);
            } else {
               this.placeButton(session, spec.button("summon"), MenuAction.of(MenuAction.Action.SUMMON), placeholders);
            }

            this.placeButton(session, spec.button("feed-one"), MenuAction.of(MenuAction.Action.FEED_ONE), placeholders);
            this.placeButton(session, spec.button("feed-stack"), MenuAction.of(MenuAction.Action.FEED_STACK), placeholders);
            this.placeButton(session, spec.button("feed-all"), MenuAction.of(MenuAction.Action.FEED_ALL), placeholders);
            ButtonSpec foodsSpec = spec.buttons().get("foods");
            if (foodsSpec != null) {
               List<String> foodsLore = new ArrayList<>(foodsSpec.lore());
               for (Map.Entry<Material, Integer> entry : definition.foods().entrySet()) {
                  foodsLore.add("<gray>• <white>" + this.prettyMaterial(entry.getKey()) + "</white> <dark_gray>(+" + entry.getValue() + " XP)</dark_gray>");
               }

               this.placeItem(
                  session,
                  foodsSpec.slot(),
                  ItemUtil.item(foodsSpec.material(), Text.render(foodsSpec.name(), placeholders), Text.renderList(foodsLore, placeholders))
               );
            }

            this.placeButton(session, spec.button("customize"), MenuAction.of(MenuAction.Action.CUSTOMIZE), placeholders);
            this.placeButton(session, spec.button("back"), MenuAction.of(MenuAction.Action.BACK), placeholders);
            this.finishOpen(player, session);
         } else {
            this.messages.get().send(player, "not_owned");
            this.openMain(player);
         }
      }
   }

   public void openCustomize(Player player, String petId) {
      PetDefinition definition = this.pets.get().get(petId);
      PlayerData data = this.readyData(player);
      if (definition != null && data != null && data.ownedPet(petId) != null) {
         MenuSpec spec = this.menus.get().customize();
         MenuSession session = this.create(player, MenuSession.Type.CUSTOMIZE, spec, 0, petId, Map.of("pet", data.ownedPet(petId).effectiveName(definition)));
         this.placeButton(session, spec.button("rename"), MenuAction.of(MenuAction.Action.RENAME), Map.of());
         this.placeButton(session, spec.button("colors"), MenuAction.of(MenuAction.Action.COLORS), Map.of());
         this.placeButton(session, spec.button("variants"), MenuAction.of(MenuAction.Action.VARIANTS), Map.of());
         this.placeButton(session, spec.button("accessories"), MenuAction.of(MenuAction.Action.ACCESSORIES), Map.of());
         this.placeButton(session, spec.button("back"), MenuAction.of(MenuAction.Action.BACK), Map.of());
         this.finishOpen(player, session);
      } else {
         this.openMain(player);
      }
   }

   public void openSettings(Player player) {
      PlayerData data = this.readyData(player);
      if (data != null) {
         MenuSpec spec = this.menus.get().settings();
         MenuSession session = this.create(player, MenuSession.Type.SETTINGS, spec, 0, null, Map.of());
         if (data.settings().hidden()) {
            this.placeButton(session, spec.button("show"), MenuAction.of(MenuAction.Action.SHOW), Map.of());
         } else {
            this.placeButton(session, spec.button("hide"), MenuAction.of(MenuAction.Action.HIDE), Map.of());
         }

         Map<String, String> sounds = Map.of("state", this.plainMessage(data.settings().soundsEnabled() ? "state_on" : "state_off"));
         Map<String, String> particles = Map.of("state", this.plainMessage(data.settings().particlesEnabled() ? "state_on" : "state_off"));
         this.placeButton(session, spec.button("sounds"), MenuAction.of(MenuAction.Action.SOUNDS), sounds);
         this.placeButton(session, spec.button("particles"), MenuAction.of(MenuAction.Action.PARTICLES), particles);
         this.placeButton(session, spec.button("back"), MenuAction.of(MenuAction.Action.BACK), Map.of());
         this.finishOpen(player, session);
      }
   }

   public void openColors(Player player, String petId) {
      PlayerData data = this.readyData(player);
      PetDefinition definition = this.pets.get().get(petId);
      OwnedPet pet = data == null ? null : data.ownedPet(petId);
      if (data != null && definition != null && pet != null) {
         EntryMenuSpec spec = this.menus.get().colors();
         MenuSession session = this.create(player, MenuSession.Type.COLORS, spec, 0, petId, Map.of());
         List<ColorOption> options = List.copyOf(this.config.get().colors().options().values());
         String selected = pet.colorId() == null ? this.config.get().colors().defaultColorId() : pet.colorId();

         for (int i = 0; i < options.size() && i < spec.entrySlots().size(); i++) {
            ColorOption option = options.get(i);
            int unlock = this.colorUnlock(option);
            Map<String, String> placeholders = Map.of(
               "color",
               option.displayName(),
               "level",
               Integer.toString(unlock),
               "state",
               option.id().equals(selected) ? this.plainMessage("state_on") : this.plainMessage("state_off")
            );
            List<String> lore = new ArrayList<>(spec.entryLore());
            if (option.id().equals(selected)) {
               lore.addAll(spec.selectedLore());
            }

            if (pet.level() < unlock) {
               lore.addAll(spec.lockedLore());
            }

            ItemStack item = ItemUtil.item(option.icon(), Text.render(spec.entryName(), placeholders), Text.renderList(lore, placeholders));
            this.place(session, spec.entrySlots().get(i), item, new MenuAction(MenuAction.Action.COLOR, option.id()));
         }

         this.placeButton(session, spec.back(), MenuAction.of(MenuAction.Action.BACK), Map.of());
         this.finishOpen(player, session);
      } else {
         this.openMain(player);
      }
   }

   public void openVariants(Player player, String petId) {
      PlayerData data = this.readyData(player);
      PetDefinition definition = this.pets.get().get(petId);
      OwnedPet pet = data == null ? null : data.ownedPet(petId);
      if (data == null || definition == null || pet == null) {
         this.openMain(player);
      } else if (!definition.hasVariants()) {
         this.messages.get().send(player, "no_variants");
         this.openCustomize(player, petId);
      } else {
         EntryMenuSpec spec = this.menus.get().variants();
         MenuSession session = this.create(player, MenuSession.Type.VARIANTS, spec, 0, petId, Map.of());
         String selected = pet.variantId() == null ? definition.defaultVariant() : pet.variantId();
         int index = 0;

         for (VariantOption option : definition.variants().values()) {
            if (index >= spec.entrySlots().size()) {
               break;
            }

            Map<String, String> placeholders = Map.of("variant", option.displayName(), "level", Integer.toString(option.unlockLevel()));
            List<String> lore = new ArrayList<>(spec.entryLore());
            if (option.id().equals(selected)) {
               lore.addAll(spec.selectedLore());
            }

            if (pet.level() < option.unlockLevel()) {
               lore.addAll(spec.lockedLore());
            }

            ItemStack item = ItemUtil.item(definition.menuIcon(), Text.render(spec.entryName(), placeholders), Text.renderList(lore, placeholders));
            this.place(session, spec.entrySlots().get(index++), item, new MenuAction(MenuAction.Action.VARIANT, option.id()));
         }

         this.placeButton(session, spec.back(), MenuAction.of(MenuAction.Action.BACK), Map.of());
         this.finishOpen(player, session);
      }
   }

   public void openAccessories(Player player, String petId) {
      PlayerData data = this.readyData(player);
      PetDefinition definition = this.pets.get().get(petId);
      OwnedPet pet = data == null ? null : data.ownedPet(petId);
      if (data == null || definition == null || pet == null) {
         this.openMain(player);
      } else if (!definition.hasAccessories()) {
         this.messages.get().send(player, "no_accessories");
         this.openCustomize(player, petId);
      } else {
         EntryMenuSpec spec = this.menus.get().accessories();
         MenuSession session = this.create(player, MenuSession.Type.ACCESSORIES, spec, 0, petId, Map.of());
         int index = 0;

         for (AccessoryOption option : definition.accessories().values()) {
            if (index >= spec.entrySlots().size()) {
               break;
            }

            int unlock = this.accessoryUnlock(option);
            Map<String, String> placeholders = Map.of("accessory", option.displayName(), "level", Integer.toString(unlock));
            List<String> lore = new ArrayList<>(spec.entryLore());
            if (option.id().equals(pet.accessoryId())) {
               lore.addAll(spec.selectedLore());
            }

            if (pet.level() < unlock) {
               lore.addAll(spec.lockedLore());
            }

            ItemStack item = ItemUtil.item(option.material(), Text.render(spec.entryName(), placeholders), Text.renderList(lore, placeholders));
            this.place(session, spec.entrySlots().get(index++), item, new MenuAction(MenuAction.Action.ACCESSORY, option.id()));
         }

         this.placeButton(session, spec.back(), MenuAction.of(MenuAction.Action.BACK), Map.of());
         this.finishOpen(player, session);
      }
   }

   private void finishOpen(Player player, MenuSession session) {
      player.openInventory(session.inventory());
      this.soundService.playOpen(player);
   }

   private MenuSession create(Player player, MenuSession.Type type, MenuSpec spec, int page, String petId, Map<String, String> titlePlaceholders) {
      MenuSession previous = this.sessions.remove(player.getUniqueId());
      if (previous != null) {
         player.closeInventory();
      }

      PetMenuHolder holder = new PetMenuHolder(player.getUniqueId(), this.sessionCounter.incrementAndGet());
      Component title = Text.render(spec.title(), titlePlaceholders);
      Inventory inventory = Bukkit.createInventory(holder, spec.size(), title);
      holder.inventory(inventory);
      MenuSession session = new MenuSession(player.getUniqueId(), type, holder, inventory, page, petId);
      this.sessions.put(player.getUniqueId(), session);
      this.fill(inventory, spec.filler());
      return session;
   }

   private MenuSession create(Player player, MenuSession.Type type, EntryMenuSpec spec, int page, String petId, Map<String, String> titlePlaceholders) {
      MenuSession previous = this.sessions.remove(player.getUniqueId());
      if (previous != null) {
         player.closeInventory();
      }

      PetMenuHolder holder = new PetMenuHolder(player.getUniqueId(), this.sessionCounter.incrementAndGet());
      Inventory inventory = Bukkit.createInventory(holder, spec.size(), Text.render(spec.title(), titlePlaceholders));
      holder.inventory(inventory);
      MenuSession session = new MenuSession(player.getUniqueId(), type, holder, inventory, page, petId);
      this.sessions.put(player.getUniqueId(), session);
      this.fill(inventory, spec.filler());
      return session;
   }

   private void fill(Inventory inventory, Material material) {
      ItemStack filler = ItemUtil.filler(material);

      for (int slot = 0; slot < inventory.getSize(); slot++) {
         inventory.setItem(slot, filler);
      }
   }

   private void placeButton(MenuSession session, ButtonSpec spec, MenuAction action, Map<String, String> placeholders) {
      ItemStack item = ItemUtil.item(spec.material(), Text.render(spec.name(), placeholders), Text.renderList(spec.lore(), placeholders));
      this.place(session, spec.slot(), item, action);
   }

   private void place(MenuSession session, int slot, ItemStack item, MenuAction action) {
      session.inventory().setItem(slot, item);
      if (action != null) {
         session.actions().put(slot, action);
      }
   }

   private void placeItem(MenuSession session, int slot, ItemStack item) {
      session.inventory().setItem(slot, item);
      session.actions().remove(slot);
   }

   private Map<String, String> petPlaceholders(PetDefinition definition, OwnedPet pet) {
      Map<String, String> placeholders = new HashMap<>();
      placeholders.put("pet", pet == null ? definition.displayName() : pet.effectiveName(definition));
      placeholders.put("level", pet == null ? "1" : Integer.toString(pet.level()));
      placeholders.put("store", this.config.get().store().link());
      placeholders.put("description", definition.description().isEmpty() ? "" : definition.description().getFirst());
      return placeholders;
   }

   private List<Component> petLore(List<String> templates, PetDefinition definition, Map<String, String> placeholders) {
      List<Component> lore = new ArrayList<>();

      for (String template : templates) {
         if (template.trim().equals("%description%")) {
            for (String line : definition.description()) {
               lore.add(Text.render(line, placeholders));
            }
         } else if (!template.contains("%store%") || !this.config.get().store().link().isBlank()) {
            lore.add(Text.render(template, placeholders));
         }
      }

      return lore;
   }

   private String prettyMaterial(Material material) {
      String[] parts = material.name().toLowerCase(Locale.ROOT).split("_");
      StringBuilder builder = new StringBuilder();
      for (String part : parts) {
         if (part.isEmpty()) {
            continue;
         }

         if (builder.length() > 0) {
            builder.append(' ');
         }

         builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
      }

      return builder.toString();
   }

   private String bar(ProgressBarSettings settings, int percent) {
      int filled = Math.max(0, Math.min(settings.length(), (int)Math.round(settings.length() * percent / 100.0)));
      int empty = settings.length() - filled;
      return "<"
         + settings.filledColor()
         + ">"
         + settings.filled().repeat(filled)
         + "</"
         + settings.filledColor()
         + "><"
         + settings.emptyColor()
         + ">"
         + settings.empty().repeat(empty)
         + "</"
         + settings.emptyColor()
         + ">";
   }

   private PlayerData readyData(Player player) {
      PlayerData data = this.dataService.readyData(player);
      if (data != null && this.dataService.databaseReady()) {
         return data;
      }

      this.messages.get().send(player, this.databaseReady() ? "loading" : "data_unavailable");
      return null;
   }

   private boolean databaseReady() {
      return this.dataService.databaseReady();
   }

   private String plainMessage(String key) {
      return Text.plain(this.messages.get().raw(key));
   }

   private int colorUnlock(ColorOption option) {
      return Math.max(option.unlockLevel(), option.hasGradient() ? this.config.get().leveling().rewards().gradientNames() : 1);
   }

   private int accessoryUnlock(AccessoryOption option) {
      return Math.max(option.unlockLevel(), this.config.get().leveling().rewards().accessories());
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getView().getTopInventory().getHolder() instanceof PetMenuHolder holder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player && player.getUniqueId().equals(holder.playerId())) {
            MenuSession session = this.sessions.get(holder.playerId());
            if (session != null && session.holder() == holder) {
               if (event.getRawSlot() >= 0 && event.getRawSlot() < session.inventory().getSize()) {
                  MenuAction action = session.actions().get(event.getRawSlot());
                  if (action != null) {
                     this.soundService.playMenuClick(player);
                     this.execute(player, session, action);
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent event) {
      if (event.getView().getTopInventory().getHolder() instanceof PetMenuHolder) {
         event.setCancelled(true);
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent event) {
      if (event.getView().getTopInventory().getHolder() instanceof PetMenuHolder holder) {
         MenuSession session = this.sessions.get(holder.playerId());
         if (session != null && session.holder() == holder) {
            this.sessions.remove(holder.playerId(), session);
         }
      }
   }

   public void close(UUID playerId) {
      this.sessions.remove(playerId);
   }

   public void closeAll() {
      for (MenuSession session : this.sessions.values()) {
         Player player = Bukkit.getPlayer(session.playerId());
         if (player != null && player.getOpenInventory().getTopInventory().getHolder() == session.holder()) {
            player.closeInventory();
         }
      }

      this.sessions.clear();
   }

   private void execute(Player player, MenuSession session, MenuAction action) {
      switch (action.action()) {
         case OPEN_PET:
            this.openDetails(player, action.value());
            break;
         case STORE:
            this.sendStore(player);
            break;
         case SUMMON:
            if (this.setActive(player, session, action.value())) {
               this.openDetails(player, action.value());
            }
            break;
         case AWAY:
            PlayerData data = this.readyData(player);
            if (data != null) {
               data.settings(data.settings().withActivePet(null));
               this.dataService.markDirty(this.dataService.session(player));
               this.petManager.remove(player);
               this.messages.get().send(player, "away");
               this.openDetails(player, session.petId());
            }
            break;
         case FEED_ONE:
            this.feed(player, session, FeedingService.Mode.ONE);
            break;
         case FEED_STACK:
            this.feed(player, session, FeedingService.Mode.STACK);
            break;
         case FEED_ALL:
            this.feed(player, session, FeedingService.Mode.ALL);
            break;
         case CUSTOMIZE:
            this.openCustomize(player, session.petId());
            break;
         case SETTINGS:
            this.openSettings(player);
            break;
         case HIDE:
            this.setHidden(player, true);
            break;
         case SHOW:
            this.setHidden(player, false);
            break;
         case SOUNDS:
            this.toggleSounds(player);
            break;
         case PARTICLES:
            this.toggleParticles(player);
            break;
         case RENAME:
            if (this.renameService != null) {
               this.renameService.start(player, session.petId());
            }
            break;
         case COLORS:
            this.openColors(player, session.petId());
            break;
         case VARIANTS:
            this.openVariants(player, session.petId());
            break;
         case ACCESSORIES:
            this.openAccessories(player, session.petId());
            break;
         case COLOR:
            this.selectColor(player, session, action.value());
            break;
         case VARIANT:
            this.selectVariant(player, session, action.value());
            break;
         case ACCESSORY:
            this.selectAccessory(player, session, action.value());
            break;
         case BACK:
            this.back(player, session);
            break;
         case PREVIOUS:
            this.openMain(player, Integer.parseInt(action.value()));
            break;
         case NEXT:
            this.openMain(player, Integer.parseInt(action.value()));
      }
   }

   private void feed(Player player, MenuSession session, FeedingService.Mode mode) {
      this.feedingService.feed(player, session.petId(), mode);
      this.openDetails(player, session.petId());
   }

   private boolean setActive(Player player, MenuSession session, String petId) {
      PlayerData data = this.readyData(player);
      PetDefinition definition = this.pets.get().get(petId);
      if (data == null || definition == null || !data.owns(petId)) {
         this.messages.get().send(player, "not_owned");
         return false;
      }

      if (!this.petManager.canSpawn(player)) {
         this.messages.get().send(player, "world_disabled");
         return false;
      }

      if (petId.equals(data.settings().activePetId())) {
         this.messages.get().send(player, "already_active");
         return false;
      }

      data.settings(data.settings().withActivePet(petId));
      this.dataService.markDirty(this.dataService.session(player));
      if (!this.petManager.spawnActive(player)) {
         return false;
      }

      this.messages.get().send(player, "summoned", Map.of("pet", definition.displayName()));
      return true;
   }

   private void selectColor(Player player, MenuSession session, String colorId) {
      PlayerData data = this.readyData(player);
      ColorOption option = this.config.get().colors().options().get(colorId);
      OwnedPet pet = data == null ? null : data.ownedPet(session.petId());
      if (data != null && option != null && pet != null) {
         int unlock = this.colorUnlock(option);
         if (pet.level() < unlock) {
            this.messages.get().send(player, "color_locked", Map.of("level", Integer.toString(unlock)));
            this.soundService.playError(player);
         } else {
            pet.colorId(option.id());
            this.dataService.markDirty(this.dataService.session(player));
            this.petManager.refresh(player);
            this.messages.get().send(player, "color_set", Map.of("color", option.displayName()));
            this.openColors(player, session.petId());
         }
      }
   }

   private void selectVariant(Player player, MenuSession session, String variantId) {
      PlayerData data = this.readyData(player);
      PetDefinition definition = this.pets.get().get(session.petId());
      OwnedPet pet = data == null ? null : data.ownedPet(session.petId());
      if (data != null && definition != null && pet != null) {
         VariantOption option = definition.variants().get(variantId);
         if (option == null) {
            this.messages.get().send(player, "no_variants");
         } else if (pet.level() < option.unlockLevel()) {
            this.messages.get().send(player, "variant_locked", Map.of("level", Integer.toString(option.unlockLevel())));
            this.soundService.playError(player);
         } else {
            pet.variantId(option.id());
            this.dataService.markDirty(this.dataService.session(player));
            this.petManager.refresh(player);
            this.messages.get().send(player, "variant_set", Map.of("variant", option.displayName()));
            this.openVariants(player, session.petId());
         }
      }
   }

   private void selectAccessory(Player player, MenuSession session, String accessoryId) {
      PlayerData data = this.readyData(player);
      PetDefinition definition = this.pets.get().get(session.petId());
      OwnedPet pet = data == null ? null : data.ownedPet(session.petId());
      if (data != null && definition != null && pet != null) {
         AccessoryOption option = definition.accessories().get(accessoryId);
         if (option == null) {
            this.messages.get().send(player, "no_accessories");
         } else {
            int unlock = this.accessoryUnlock(option);
            if (pet.level() < unlock) {
               this.messages.get().send(player, "accessory_locked", Map.of("level", Integer.toString(unlock)));
               this.soundService.playError(player);
            } else {
               if (option.id().equals(pet.accessoryId())) {
                  pet.accessoryId(null);
                  this.messages.get().send(player, "accessory_none");
               } else {
                  pet.accessoryId(option.id());
                  this.messages.get().send(player, "accessory_set", Map.of("accessory", option.displayName()));
               }

               this.dataService.markDirty(this.dataService.session(player));
               this.petManager.refresh(player);
               this.openAccessories(player, session.petId());
            }
         }
      }
   }

   private void setHidden(Player player, boolean hidden) {
      PlayerData data = this.readyData(player);
      if (data != null) {
         data.settings(data.settings().withHidden(hidden));
         this.dataService.markDirty(this.dataService.session(player));
         this.petManager.refresh(player);
         this.messages.get().send(player, hidden ? "hidden_on" : "hidden_off");
         this.openSettings(player);
      }
   }

   private void toggleSounds(Player player) {
      PlayerData data = this.readyData(player);
      if (data != null) {
         boolean enabled = !data.settings().soundsEnabled();
         data.settings(data.settings().withSounds(enabled));
         this.dataService.markDirty(this.dataService.session(player));
         this.messages.get().send(player, enabled ? "setting_sounds_on" : "setting_sounds_off");
         this.openSettings(player);
      }
   }

   private void toggleParticles(Player player) {
      PlayerData data = this.readyData(player);
      if (data != null) {
         boolean enabled = !data.settings().particlesEnabled();
         data.settings(data.settings().withParticles(enabled));
         this.dataService.markDirty(this.dataService.session(player));
         this.messages.get().send(player, enabled ? "setting_particles_on" : "setting_particles_off");
         this.openSettings(player);
      }
   }

   private void back(Player player, MenuSession session) {
      switch (session.type()) {
         case MAIN:
         case DETAILS:
            this.openMain(player);
            break;
         case CUSTOMIZE:
            this.openDetails(player, session.petId());
            break;
         case COLORS:
         case VARIANTS:
         case ACCESSORIES:
            this.openCustomize(player, session.petId());
            break;
         case SETTINGS:
            this.openMain(player);
      }
   }

   private void sendStore(Player player) {
      String link = this.config.get().store().link();
      if (link != null && !link.isBlank()) {
         this.messages.get().send(player, "store_line", Map.of("link", link));
      } else {
         this.messages.get().send(player, "store_missing");
      }
   }
}
