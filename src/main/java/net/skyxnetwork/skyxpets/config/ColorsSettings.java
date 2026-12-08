package net.skyxnetwork.skyxpets.config;

import java.util.Map;

public record ColorsSettings(String defaultColorId, Map<String, ColorOption> options) {
   public ColorOption defaultColor() {
      return this.options.get(this.defaultColorId);
   }
}
