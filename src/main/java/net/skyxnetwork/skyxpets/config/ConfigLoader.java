package net.skyxnetwork.skyxpets.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.skyxnetwork.skyxpets.level.XpCurve;
import net.skyxnetwork.skyxpets.pet.VariantService;
import net.skyxnetwork.skyxpets.util.ConfigException;
import net.skyxnetwork.skyxpets.util.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigLoader {
   private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_]+");
   private final JavaPlugin plugin;
   private final Path dataFolder;

   public ConfigLoader(JavaPlugin plugin) {
      this.plugin = plugin;
      this.dataFolder = plugin.getDataFolder().toPath();
   }

   public LoadedConfig load() {
      try {
         Files.createDirectories(this.dataFolder);
         this.copyDefault("config.yml");
         this.copyDefault("pets.yml");
         this.copyDefault("messages.yml");
         this.copyDefault("menus.yml");
         YamlConfiguration configYaml = this.loadYaml("config.yml");
         YamlConfiguration petsYaml = this.loadYaml("pets.yml");
         YamlConfiguration messagesYaml = this.loadYaml("messages.yml");
         YamlConfiguration menusYaml = this.loadYaml("menus.yml");
         Messages messages = Messages.from(messagesYaml);
         PluginConfig config = this.parseConfig(configYaml);
         PetRegistry pets = this.parsePets(petsYaml, config);
         MenusConfig menus = this.parseMenus(menusYaml);
         return new LoadedConfig(config, pets, messages, menus);
      } catch (IOException exception) {
         throw new ConfigException("Could not prepare configuration files", exception);
      }
   }

   private void copyDefault(String name) throws IOException {
      Path target = this.dataFolder.resolve(name);
      if (!Files.exists(target) || Files.size(target) <= 0L) {
         Path temporary = this.dataFolder.resolve(name + ".tmp");

         try (InputStream stream = this.plugin.getResource(name)) {
            if (stream == null) {
               throw new IOException("Missing bundled resource " + name);
            }

            Files.copy(stream, temporary, StandardCopyOption.REPLACE_EXISTING);
         }

         if (Files.exists(temporary) && Files.size(temporary) != 0L) {
            try {
               Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicMoveFailure) {
               Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }

            if (!Files.exists(target) || Files.size(target) == 0L) {
               throw new IOException("Bundled resource was empty or could not be written: " + name);
            }
         } else {
            Files.deleteIfExists(temporary);
            throw new IOException("Bundled resource was empty or could not be written: " + name);
         }
      }
   }

   private YamlConfiguration loadYaml(String name) {
      try {
         Path target = this.dataFolder.resolve(name);
         YamlConfiguration yaml = new YamlConfiguration();
         yaml.load(target.toFile());
         YamlConfiguration defaults = this.loadBundled(name);
         if (ConfigMerger.mergeMissing(yaml, defaults)) {
            yaml.save(target.toFile());
            this.plugin.getLogger().info("Restored missing configuration keys in " + name);
         }

         return yaml;
      } catch (Exception exception) {
         throw new ConfigException("Could not read " + name + ": " + exception.getMessage(), exception);
      }
   }

   private YamlConfiguration loadBundled(String name) {
      try (InputStream stream = this.plugin.getResource(name)) {
         if (stream == null) {
            throw new ConfigException("Missing bundled resource " + name);
         } else {
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
         }
      } catch (IOException exception) {
         throw new ConfigException("Could not read bundled resource " + name, exception);
      }
   }

   private PluginConfig parseConfig(YamlConfiguration yaml) {
      ConfigurationSection database = this.section(yaml, "database");
      DatabaseSettings databaseSettings = new DatabaseSettings(
         this.string(database, "host"),
         this.integer(database, "port", 1, 65535),
         this.string(database, "name"),
         this.string(database, "username"),
         this.string(database, "password", true),
         this.integer(database, "pool-size", 1, 20),
         this.integer(database, "connection-timeout-ms", 1000, 30000),
         this.bool(database, "use-ssl")
      );
      ConfigurationSection network = this.section(yaml, "network");
      NetworkSettings networkSettings = new NetworkSettings(
         this.string(network, "server-id"),
         this.integer(network, "lock-wait-ms", 1000, 60000),
         this.integer(network, "lock-lease-seconds", 5, 300),
         this.integer(network, "lock-heartbeat-seconds", 2, 120),
         this.integer(network, "sync-poll-seconds", 1, 60),
         this.integer(network, "sync-event-retention-days", 1, 365)
      );
      if (networkSettings.serverId().length() > 64) {
         throw new ConfigException("network.server-id must be 64 characters or less");
      }

      if (networkSettings.lockHeartbeatSeconds() >= networkSettings.lockLeaseSeconds()) {
         throw new ConfigException("network.lock-heartbeat-seconds must be less than lock-lease-seconds");
      }

      ConfigurationSection behavior = this.section(yaml, "behavior");
      BehaviorSettings behaviorSettings = new BehaviorSettings(
         this.integer(behavior, "task-ticks", 1, 20),
         this.integer(behavior, "path-refresh-ticks", 1, 40),
         this.decimal(behavior, "teleport-distance", 2.0, 64.0),
         this.decimal(behavior, "follow-behind", 0.0, 6.0),
         this.decimal(behavior, "follow-side", 0.0, 4.0),
         this.decimal(behavior, "flying-follow-behind", 0.0, 6.0),
         this.decimal(behavior, "flying-follow-side", 0.0, 4.0),
         this.decimal(behavior, "flying-hover-height", 0.5, 6.0),
         this.decimal(behavior, "flying-anchor-distance", 0.1, 3.0),
         this.decimal(behavior, "stop-distance", 0.25, 3.0),
         this.decimal(behavior, "resume-distance", 0.3, 3.5),
         this.decimal(behavior, "ground-speed", 0.05, 2.0),
         this.decimal(behavior, "flying-speed", 0.05, 2.0),
         this.integer(behavior, "stuck-seconds", 1, 30),
         this.bool(behavior, "combat-hide-enabled"),
         this.integer(behavior, "combat-hide-seconds", 1, 60),
         this.bool(behavior, "wander-enabled"),
         this.decimal(behavior, "wander-radius", 1.0, 8.0),
         this.decimal(behavior, "wander-min-distance", 0.5, 4.0),
         this.integer(behavior, "wander-interval-seconds", 1, 30),
         behavior.getStringList("disabled-worlds")
      );
      if (behaviorSettings.resumeDistance() <= behaviorSettings.stopDistance()) {
         throw new ConfigException("behavior.resume-distance must be greater than behavior.stop-distance");
      }
      if (behaviorSettings.wanderEnabled() && behaviorSettings.wanderMinDistance() >= behaviorSettings.wanderRadius()) {
         throw new ConfigException("behavior.wander-min-distance must be less than behavior.wander-radius");
      }

      ConfigurationSection leveling = this.section(yaml, "leveling");
      int maxLevel = this.integer(leveling, "max-level", 2, 200);
      String formula = this.string(leveling, "formula");
      XpCurve curve = new XpCurve(formula, maxLevel);
      ConfigurationSection rewards = this.section(leveling, "rewards");
      ConfigurationSection progress = this.subsection(leveling, "progress-bar");
      String filledColor = this.string(progress, "filled-color");
      String emptyColor = this.string(progress, "empty-color");
      if (filledColor.matches("#[0-9A-Fa-f]{6}") && emptyColor.matches("#[0-9A-Fa-f]{6}")) {
         LevelSettings levelSettings = new LevelSettings(
            maxLevel,
            formula,
            curve,
            new LevelRewards(
               this.integer(rewards, "naming", 1, maxLevel),
               this.integer(rewards, "particle-trail", 1, maxLevel),
               this.integer(rewards, "gradient-names", 1, maxLevel),
               this.integer(rewards, "accessories", 1, maxLevel),
               this.integer(rewards, "aura", 1, maxLevel),
               this.integer(rewards, "mythic", 1, maxLevel)
            ),
            new ProgressBarSettings(
               this.integer(progress, "length", 5, 40),
               this.string(progress, "filled"),
               this.string(progress, "empty"),
               filledColor,
               emptyColor,
               this.string(progress, "max-label")
            )
         );
         ConfigurationSection naming = this.section(yaml, "naming");
         NamingSettings namingSettings = new NamingSettings(
            this.integer(naming, "min-length", 1, 32),
            this.integer(naming, "max-length", 1, 32),
            this.integer(naming, "timeout-seconds", 10, 600),
            this.string(naming, "cancel-keyword"),
            naming.getStringList("blocked-words"),
            this.string(naming, "name-tag-format")
         );
         if (namingSettings.minLength() > namingSettings.maxLength()) {
            throw new ConfigException("naming.min-length cannot be greater than naming.max-length");
         } else if (namingSettings.nameTagFormat().contains("%name%") && namingSettings.nameTagFormat().contains("%level%")) {
            this.validateText(namingSettings.nameTagFormat().replace("%name%", "Name").replace("%level%", "1"), "naming.name-tag-format");
            ConfigurationSection store = this.section(yaml, "store");
            StoreSettings storeSettings = new StoreSettings(store.getString("link", ""));
            ColorsSettings colors = this.parseColors(this.section(yaml, "colors"), maxLevel);
            ParticleSettings particles = this.parseParticles(this.section(yaml, "particles"));
            SoundSettings sounds = this.parseSounds(this.section(yaml, "sounds"));
            ConfigurationSection integrations = this.section(yaml, "integrations");
            ConfigurationSection bedrock = this.section(integrations, "bedrock");
            ConfigurationSection vanish = this.section(integrations, "vanish");
            IntegrationSettings integrationSettings = new IntegrationSettings(
               this.bool(bedrock, "enabled"), this.bool(bedrock, "force-solid-names"), vanish.getStringList("metadata-keys")
            );
            return new PluginConfig(
               databaseSettings,
               networkSettings,
               behaviorSettings,
               levelSettings,
               namingSettings,
               storeSettings,
               colors,
               particles,
               sounds,
               integrationSettings
            );
         } else {
            throw new ConfigException("naming.name-tag-format must contain %name% and %level%");
         }
      } else {
         throw new ConfigException("Progress bar colors must use #RRGGBB values");
      }
   }

   private ColorsSettings parseColors(ConfigurationSection section, int maxLevel) {
      String defaultColor = this.string(section, "default-color");
      ConfigurationSection options = this.subsection(section, "options");
      Map<String, ColorOption> colors = new LinkedHashMap<>();

      for (String id : options.getKeys(false)) {
         ConfigurationSection option = this.subsection(options, id);
         String displayName = this.string(option, "display-name");
         this.validateText(displayName, "color " + id);
         String solid = option.isSet("color") ? this.string(option, "color") : null;
         List<String> gradient = option.getStringList("gradient");
         if (solid == null && gradient.isEmpty()) {
            throw new ConfigException("Color " + id + " needs a color or gradient");
         }

         if (solid != null && !solid.matches("#[0-9A-Fa-f]{6}")) {
            throw new ConfigException("Color " + id + " must use a #RRGGBB value");
         }

         for (String color : gradient) {
            if (!color.matches("#[0-9A-Fa-f]{6}")) {
               throw new ConfigException("Gradient " + id + " contains an invalid #RRGGBB value");
            }
         }

         if (gradient.size() > 5) {
            throw new ConfigException("Gradient " + id + " has too many stops");
         }

         colors.put(
            id,
            new ColorOption(id, displayName, solid, List.copyOf(gradient), this.integer(option, "unlock-level", 1, maxLevel), this.material(option, "icon"))
         );
      }

      if (!colors.containsKey(defaultColor)) {
         throw new ConfigException("colors.default-color does not exist: " + defaultColor);
      } else {
         return new ColorsSettings(defaultColor, colors);
      }
   }

   private ParticleSettings parseParticles(ConfigurationSection section) {
      return new ParticleSettings(
         this.bool(section, "enabled"),
         this.integer(section, "interval-ticks", 1, 100),
         this.decimal(section, "view-distance", 4.0, 128.0),
         this.particle(section.getString("bedrock-fallback", "END_ROD")),
         this.particleSpec(this.subsection(section, "trail")),
         this.particleSpec(this.subsection(section, "bonus-trail")),
         this.particleSpec(this.subsection(section, "aura")),
         this.particleSpec(this.subsection(section, "mythic")),
         this.particleSpec(this.subsection(section, "level-up"))
      );
   }

   private ParticleSpec particleSpec(ConfigurationSection section) {
      return new ParticleSpec(
         this.particle(this.string(section, "particle")),
         this.integer(section, "count", 1, 100),
         this.decimal(section, "offset-x", 0.0, 8.0),
         this.decimal(section, "offset-y", 0.0, 8.0),
         this.decimal(section, "offset-z", 0.0, 8.0),
         this.decimal(section, "speed", 0.0, 2.0)
      );
   }

   private Particle particle(String name) {
      try {
         Particle particle = Particle.valueOf(name.toUpperCase(Locale.ROOT));
         if (particle.getDataType() != Void.class) {
            throw new ConfigException("Particle " + name + " requires extra data and is not supported");
         } else {
            return particle;
         }
      } catch (IllegalArgumentException exception) {
         throw new ConfigException("Unknown particle: " + name, exception);
      }
   }

   private SoundSettings parseSounds(ConfigurationSection section) {
      return new SoundSettings(
         this.bool(section, "enabled"),
         this.soundSpec(this.subsection(section, "menu-click")),
         this.soundSpec(this.subsection(section, "level-up")),
         this.soundSpec(this.subsection(section, "feed")),
         this.soundSpec(this.subsection(section, "error")),
         this.soundSpec(this.subsection(section, "open"))
      );
   }

   private SoundSpec soundSpec(ConfigurationSection section) {
      String name = this.string(section, "sound");
      NamespacedKey key = NamespacedKey.minecraft(name.toLowerCase(Locale.ROOT).replace('_', '.'));
      Sound sound = (Sound)Registry.SOUNDS.get(key);
      if (sound == null) {
         throw new ConfigException("Unknown sound: " + name);
      } else {
         return new SoundSpec(sound, (float)this.decimal(section, "volume", 0.0, 2.0), (float)this.decimal(section, "pitch", 0.5, 2.0));
      }
   }

   private PetRegistry parsePets(YamlConfiguration yaml, PluginConfig config) {
      ConfigurationSection petsSection = this.section(yaml, "pets");
      Map<String, PetDefinition> byId = new LinkedHashMap<>();
      List<PetDefinition> pets = new ArrayList<>();

      for (String id : petsSection.getKeys(false)) {
         if (!ID_PATTERN.matcher(id).matches()) {
            throw new ConfigException("Pet id must be lowercase letters, digits or underscores: " + id);
         }

         ConfigurationSection section = this.subsection(petsSection, id);
         String displayName = this.string(section, "display-name");
         this.validateText(displayName, "pet " + id + " display name");
         EntityType entityType = this.entityType(this.string(section, "entity-type"));
         String rawVariant = section.getString("variant");
         String defaultVariant = rawVariant == null ? null : rawVariant.toUpperCase(Locale.ROOT);
         double scale = this.decimal(section, "scale", 0.0625, 16.0);
         Movement movement = this.movement(this.string(section, "movement"));
         Material icon = this.material(section, "menu-icon");
         List<String> description = section.getStringList("description");
         this.validateTextList(description, "pet " + id + " description");
         ConfigurationSection foodsSection = this.section(section, "foods");
         Map<Material, Integer> foods = new LinkedHashMap<>();

         for (String foodName : foodsSection.getKeys(false)) {
            Material material = this.material(foodName);
            int xp = foodsSection.getInt(foodName);
            if (xp <= 0 || xp > 1000000) {
               throw new ConfigException("Food XP for " + id + "/" + foodName + " must be between 1 and 1000000");
            }

            foods.put(material, xp);
         }

         if (foods.isEmpty()) {
            throw new ConfigException("Pet " + id + " has no foods");
         }

         Map<String, VariantOption> variants = new LinkedHashMap<>();
         ConfigurationSection variantsSection = section.getConfigurationSection("variants");
         if (variantsSection != null) {
            for (String variantKey : variantsSection.getKeys(false)) {
               ConfigurationSection variantSection = this.subsection(variantsSection, variantKey);
               String variantId = variantKey.toUpperCase(Locale.ROOT);
               if (!VariantService.isValid(entityType, variantId)) {
                  throw new ConfigException("Variant " + variantKey + " is not valid for pet " + id);
               }

               String variantDisplay = this.string(variantSection, "display-name");
               this.validateText(variantDisplay, "pet " + id + " variant " + variantId);
               variants.put(
                  variantId, new VariantOption(variantId, variantDisplay, this.integer(variantSection, "unlock-level", 1, config.leveling().maxLevel()))
               );
            }
         }

         if (defaultVariant != null && !variants.containsKey(defaultVariant)) {
            if (!variants.isEmpty() || !VariantService.isValid(entityType, defaultVariant)) {
               throw new ConfigException("Default variant " + defaultVariant + " is not configured for pet " + id);
            }

            variants.put(defaultVariant, new VariantOption(defaultVariant, defaultVariant, 1));
         }

         if (defaultVariant == null && !variants.isEmpty()) {
            throw new ConfigException("Pet " + id + " has variants but no default variant");
         }

         Map<String, AccessoryOption> accessories = new LinkedHashMap<>();
         ConfigurationSection accessoriesSection = section.getConfigurationSection("accessories");
         if (accessoriesSection != null) {
            for (String accessoryKey : accessoriesSection.getKeys(false)) {
               ConfigurationSection accessorySection = this.subsection(accessoriesSection, accessoryKey);

               EquipmentSlot slot;
               try {
                  slot = EquipmentSlot.valueOf(this.string(accessorySection, "slot").toUpperCase(Locale.ROOT));
               } catch (IllegalArgumentException exception) {
                  throw new ConfigException("Unknown equipment slot for pet " + id, exception);
               }

               if (slot == EquipmentSlot.HAND || slot == EquipmentSlot.OFF_HAND) {
                  throw new ConfigException("Accessory slots must be armor or body slots for pet " + id);
               }

               String accessoryDisplay = this.string(accessorySection, "display-name");
               this.validateText(accessoryDisplay, "pet " + id + " accessory " + accessoryKey);
               accessories.put(
                  accessoryKey,
                  new AccessoryOption(
                     accessoryKey,
                     accessoryDisplay,
                     this.material(accessorySection, "material"),
                     slot,
                     this.integer(accessorySection, "unlock-level", 1, config.leveling().maxLevel())
                  )
               );
            }
         }

         PetDefinition definition = new PetDefinition(
            id,
            displayName,
            entityType,
            defaultVariant,
            scale,
            movement,
            icon,
            List.copyOf(description),
            foods,
            variants,
            accessories,
            this.integer(section, "order", 1, 100000)
         );
         byId.put(id, definition);
         pets.add(definition);
      }

      if (pets.isEmpty()) {
         throw new ConfigException("pets.yml has no pets");
      }

      pets.sort(Comparator.comparingInt(PetDefinition::order).thenComparing(PetDefinition::id));
      return new PetRegistry(byId, pets);
   }

   private MenusConfig parseMenus(YamlConfiguration yaml) {
      MenuSpec main = this.parseMenu(this.section(yaml, "main"), true);
      MenuSpec details = this.parseMenu(this.section(yaml, "details"), false);
      MenuSpec customize = this.parseMenu(this.section(yaml, "customize"), false);
      MenuSpec settings = this.parseMenu(this.section(yaml, "settings"), false);
      EntryMenuSpec colors = this.parseEntryMenu(this.section(yaml, "colors"));
      EntryMenuSpec variants = this.parseEntryMenu(this.section(yaml, "variants"));
      EntryMenuSpec accessories = this.parseEntryMenu(this.section(yaml, "accessories"));
      ConfigurationSection entry = this.section(this.section(yaml, "main"), "pet-entry");
      String ownedName = this.string(entry, "owned-name");
      String lockedName = this.string(entry, "locked-name");
      List<String> ownedLore = entry.getStringList("owned-lore");
      List<String> lockedLore = entry.getStringList("locked-lore");
      this.validateText(ownedName, "main pet entry owned name");
      this.validateText(lockedName, "main pet entry locked name");
      this.validateTextList(ownedLore, "main pet entry owned lore");
      this.validateTextList(lockedLore, "main pet entry locked lore");
      PetEntryTemplates templates = new PetEntryTemplates(ownedName, ownedLore, lockedName, lockedLore);
      this.requireButtons(details, List.of("xp", "summon", "away", "feed-one", "feed-stack", "feed-all", "customize", "back"));
      this.requireButtons(customize, List.of("rename", "colors", "variants", "accessories", "back"));
      this.requireButtons(settings, List.of("hide", "show", "sounds", "particles", "back"));
      this.requireButtons(main, List.of("previous", "next", "settings"));
      return new MenusConfig(main, details, customize, settings, colors, variants, accessories, templates);
   }

   private void requireButtons(MenuSpec menu, List<String> keys) {
      for (String key : keys) {
         menu.button(key);
      }
   }

   private MenuSpec parseMenu(ConfigurationSection section, boolean main) {
      String title = this.string(section, "title");
      this.validateText(title, "menu title");
      int size = this.integer(section, "size", 9, 54);
      if (size % 9 != 0) {
         throw new ConfigException("Menu size must be a multiple of 9");
      }

      Material filler = this.material(section, "filler");
      List<Integer> petSlots = section.getIntegerList("pet-slots");
      if (main && petSlots.isEmpty()) {
         throw new ConfigException("main.pet-slots cannot be empty");
      }

      for (int slot : petSlots) {
         this.validateSlot(slot, size);
      }

      Map<String, ButtonSpec> buttons = new LinkedHashMap<>();
      ConfigurationSection buttonSection = section.getConfigurationSection("buttons");
      if (buttonSection != null) {
         for (String key : buttonSection.getKeys(false)) {
            ConfigurationSection button = this.subsection(buttonSection, key);
            int slot = this.integer(button, "slot", 0, size - 1);
            String buttonName = this.string(button, "name");
            List<String> buttonLore = button.getStringList("lore");
            this.validateText(buttonName, "menu button " + key);
            this.validateTextList(buttonLore, "menu button " + key);
            buttons.put(key, new ButtonSpec(slot, this.material(button, "material"), buttonName, buttonLore));
         }
      }

      if (main) {
         for (ButtonSpec button : buttons.values()) {
            if (petSlots.contains(button.slot())) {
               throw new ConfigException("main button slot " + button.slot() + " overlaps a pet slot");
            }
         }
      }

      return new MenuSpec(title, size, filler, List.copyOf(petSlots), Map.copyOf(buttons));
   }

   private EntryMenuSpec parseEntryMenu(ConfigurationSection section) {
      String title = this.string(section, "title");
      this.validateText(title, "entry menu title");
      int size = this.integer(section, "size", 9, 54);
      if (size % 9 != 0) {
         throw new ConfigException("Entry menu size must be a multiple of 9");
      }

      List<Integer> slots = section.getIntegerList("entry-slots");
      if (slots.isEmpty()) {
         throw new ConfigException("Entry menu has no entry-slots");
      }

      for (int slot : slots) {
         this.validateSlot(slot, size);
      }

      ConfigurationSection back = this.subsection(section, "back");
      int backSlot = this.integer(back, "slot", 0, size - 1);
      if (slots.contains(backSlot)) {
         throw new ConfigException("Entry menu back slot " + backSlot + " overlaps an entry slot");
      }

      String backName = this.string(back, "name");
      List<String> backLore = back.getStringList("lore");
      String entryName = this.string(section, "entry-name");
      List<String> entryLore = section.getStringList("entry-lore");
      List<String> selectedLore = section.getStringList("selected-lore");
      List<String> lockedLore = section.getStringList("locked-lore");
      this.validateText(backName, "entry menu back");
      this.validateTextList(backLore, "entry menu back");
      this.validateText(entryName, "entry menu entry name");
      this.validateTextList(entryLore, "entry menu entry lore");
      this.validateTextList(selectedLore, "entry menu selected lore");
      this.validateTextList(lockedLore, "entry menu locked lore");
      ButtonSpec backButton = new ButtonSpec(backSlot, this.material(back, "material"), backName, backLore);
      return new EntryMenuSpec(title, size, this.material(section, "filler"), List.copyOf(slots), entryName, entryLore, selectedLore, lockedLore, backButton);
   }

   private void validateSlot(int slot, int size) {
      if (slot < 0 || slot >= size) {
         throw new ConfigException("Menu slot " + slot + " is outside a menu of size " + size);
      }
   }

   private void validateText(String value, String context) {
      try {
         Text.mm(value);
      } catch (RuntimeException exception) {
         throw new ConfigException("Invalid MiniMessage in " + context, exception);
      }
   }

   private void validateTextList(List<String> values, String context) {
      for (String value : values) {
         this.validateText(value, context);
      }
   }

   private ConfigurationSection section(ConfigurationSection parent, String key) {
      ConfigurationSection section = parent.getConfigurationSection(key);
      if (section == null) {
         throw new ConfigException("Missing configuration section: " + key);
      } else {
         return section;
      }
   }

   private ConfigurationSection subsection(ConfigurationSection parent, String key) {
      return this.section(parent, key);
   }

   private String string(ConfigurationSection section, String key) {
      String value = section.getString(key);
      if (value != null && !value.isBlank()) {
         return value;
      } else {
         throw new ConfigException("Missing value: " + key);
      }
   }

   private String string(ConfigurationSection section, String key, boolean allowEmpty) {
      String value = section.getString(key);
      if (value != null && (allowEmpty || !value.isBlank())) {
         return value;
      } else {
         throw new ConfigException("Missing value: " + key);
      }
   }

   private int integer(ConfigurationSection section, String key, int min, int max) {
      int value = section.getInt(key, Integer.MIN_VALUE);
      if (value >= min && value <= max) {
         return value;
      } else {
         throw new ConfigException(key + " must be between " + min + " and " + max);
      }
   }

   private double decimal(ConfigurationSection section, String key, double min, double max) {
      double value = section.getDouble(key, Double.NaN);
      if (Double.isFinite(value) && !(value < min) && !(value > max)) {
         return value;
      } else {
         throw new ConfigException(key + " must be between " + min + " and " + max);
      }
   }

   private boolean bool(ConfigurationSection section, String key) {
      if (!section.isSet(key)) {
         throw new ConfigException("Missing boolean: " + key);
      } else {
         return section.getBoolean(key);
      }
   }

   private Material material(ConfigurationSection section, String key) {
      return this.material(this.string(section, key));
   }

   private Material material(String name) {
      Material material = Material.matchMaterial(name);
      if (material != null && material != Material.AIR) {
         return material;
      } else {
         throw new ConfigException("Unknown material: " + name);
      }
   }

   private EntityType entityType(String name) {
      try {
         EntityType type = EntityType.valueOf(name.toUpperCase(Locale.ROOT));
         Class<?> entityClass = type.getEntityClass();
         if (entityClass != null && Mob.class.isAssignableFrom(entityClass)) {
            return type;
         } else {
            throw new ConfigException("Entity type is not a living mob: " + name);
         }
      } catch (IllegalArgumentException exception) {
         throw new ConfigException("Unknown entity type: " + name, exception);
      }
   }

   private Movement movement(String name) {
      try {
         return Movement.valueOf(name.toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException exception) {
         throw new ConfigException("Movement must be GROUND or FLYING", exception);
      }
   }
}
