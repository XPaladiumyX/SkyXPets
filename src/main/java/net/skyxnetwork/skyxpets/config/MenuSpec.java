package net.skyxnetwork.skyxpets.config;

import java.util.List;
import java.util.Map;
import net.skyxnetwork.skyxpets.util.ConfigException;
import org.bukkit.Material;

public record MenuSpec(String title, int size, Material filler, List<Integer> petSlots, Map<String, ButtonSpec> buttons) {
   public ButtonSpec button(String key) {
      ButtonSpec button = this.buttons.get(key);
      if (button == null) {
         throw new ConfigException("Missing menu button: " + key);
      } else {
         return button;
      }
   }
}
