package net.skyxnetwork.skyxpets.config;

import org.bukkit.configuration.ConfigurationSection;

public final class ConfigMerger {
   private ConfigMerger() {
   }

   public static boolean mergeMissing(ConfigurationSection target, ConfigurationSection defaults) {
      boolean changed = false;

      for (String key : defaults.getKeys(false)) {
         ConfigurationSection defaultSection = defaults.getConfigurationSection(key);
         if (target.isSet(key)) {
            ConfigurationSection targetSection = target.getConfigurationSection(key);
            if (defaultSection != null && targetSection != null) {
               changed |= mergeMissing(targetSection, defaultSection);
            }
         } else {
            if (defaultSection != null) {
               copySection(target.createSection(key), defaultSection);
            } else {
               target.set(key, defaults.get(key));
            }

            changed = true;
         }
      }

      return changed;
   }

   private static void copySection(ConfigurationSection target, ConfigurationSection source) {
      for (String key : source.getKeys(false)) {
         ConfigurationSection section = source.getConfigurationSection(key);
         if (section != null) {
            copySection(target.createSection(key), section);
         } else {
            target.set(key, source.get(key));
         }
      }
   }
}
