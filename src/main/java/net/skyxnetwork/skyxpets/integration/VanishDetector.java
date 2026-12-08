package net.skyxnetwork.skyxpets.integration;

import java.util.List;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

public final class VanishDetector {
   private final Supplier<List<String>> metadataKeys;

   public VanishDetector(Supplier<List<String>> metadataKeys) {
      this.metadataKeys = metadataKeys;
   }

   public boolean isVanished(Player player) {
      for (String key : this.metadataKeys.get()) {
         for (MetadataValue value : player.getMetadata(key)) {
            if (value.asBoolean()) {
               return true;
            }
         }
      }

      return false;
   }
}
