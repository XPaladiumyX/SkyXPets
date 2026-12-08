package net.skyxnetwork.skyxpets.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.skyxnetwork.skyxpets.util.ConfigException;
import net.skyxnetwork.skyxpets.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Messages {
   private static final Set<String> REQUIRED_KEYS = Set.of(
      "prefix",
      "loading",
      "no_permission",
      "players_only",
      "data_unavailable",
      "database_reconnecting",
      "unknown_pet",
      "not_owned",
      "already_active",
      "summoned",
      "away",
      "no_active_pet",
      "world_disabled",
      "hidden_on",
      "hidden_off",
      "hidden_preference",
      "rename_prompt",
      "rename_cancel",
      "rename_timeout",
      "rename_invalid",
      "rename_blocked",
      "rename_success",
      "rename_locked",
      "feed_no_food",
      "feed_custom_skipped",
      "feed_max",
      "feed_result",
      "level_up",
      "color_locked",
      "color_set",
      "variant_locked",
      "variant_set",
      "accessory_locked",
      "accessory_set",
      "accessory_none",
      "no_variants",
      "no_accessories",
      "bonus_trail",
      "setting_sounds_on",
      "setting_sounds_off",
      "setting_particles_on",
      "setting_particles_off",
      "store_line",
      "store_missing",
      "admin_usage",
      "admin_usage_revoke",
      "admin_usage_setlevel",
      "admin_usage_list",
      "admin_unknown_player",
      "admin_invalid_level",
      "admin_granted",
      "admin_already_owned",
      "admin_revoked",
      "admin_already_revoked",
      "admin_pet_not_owned",
      "admin_level_set",
      "admin_list_header",
      "admin_list_line",
      "admin_list_empty",
      "admin_reload_success",
      "admin_reload_failed",
      "command_usage",
      "state_on",
      "state_off",
      "status_active",
      "status_revoked",
      "status_owned",
      "revoked_notice",
      "menu_unavailable",
      "summon_failed"
   );
   private final Map<String, String> templates;
   private final String prefix;

   private Messages(Map<String, String> templates, String prefix) {
      this.templates = Map.copyOf(templates);
      this.prefix = prefix;
   }

   public static Messages from(YamlConfiguration yaml) {
      Map<String, String> templates = new LinkedHashMap<>();

      for (String key : yaml.getKeys(false)) {
         String value = yaml.getString(key);
         if (value != null) {
            templates.put(key, value);
         }
      }

      for (String required : REQUIRED_KEYS) {
         if (!templates.containsKey(required)) {
            throw new ConfigException("messages.yml is missing key: " + required);
         }
      }

      for (Entry<String, String> entry : templates.entrySet()) {
         try {
            Text.mm(entry.getValue());
         } catch (RuntimeException exception) {
            throw new ConfigException("Invalid MiniMessage in messages.yml key " + entry.getKey(), exception);
         }
      }

      return new Messages(templates, templates.get("prefix"));
   }

   public Component raw(String key, Map<String, String> placeholders) {
      String template = this.templates.get(key);
      if (template == null) {
         throw new ConfigException("Missing message: " + key);
      } else {
         return Text.render(template, placeholders);
      }
   }

   public Component raw(String key) {
      return this.raw(key, Map.of());
   }

   public Component prefixed(String key, Map<String, String> placeholders) {
      return Text.mm(this.prefix).append(this.raw(key, placeholders));
   }

   public Component prefixed(String key) {
      return this.prefixed(key, Map.of());
   }

   public void send(CommandSender sender, String key, Map<String, String> placeholders) {
      sender.sendMessage(this.prefixed(key, placeholders));
   }

   public void send(CommandSender sender, String key) {
      sender.sendMessage(this.prefixed(key));
   }

   public void sendRaw(CommandSender sender, String key, Map<String, String> placeholders) {
      sender.sendMessage(this.raw(key, placeholders));
   }

   public Component prefix() {
      return Text.mm(this.prefix);
   }

   public List<String> rawTemplates() {
      return List.copyOf(this.templates.values());
   }
}
