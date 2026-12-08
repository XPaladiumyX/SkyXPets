package net.skyxnetwork.skyxpets.config;

import java.util.List;
import org.bukkit.Material;

public record ColorOption(String id, String displayName, String solidColor, List<String> gradient, int unlockLevel, Material icon) {
   public boolean hasGradient() {
      return this.gradient.size() > 1;
   }

   public String firstColor() {
      return this.gradient.isEmpty() ? this.solidColor : this.gradient.getFirst();
   }
}
