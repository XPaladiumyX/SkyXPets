package net.skyxnetwork.skyxpets.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

public record PetDefinition(
   String id,
   String displayName,
   EntityType entityType,
   String defaultVariant,
   double scale,
   Movement movement,
   Material menuIcon,
   List<String> description,
   Map<Material, Integer> foods,
   Map<String, VariantOption> variants,
   Map<String, AccessoryOption> accessories,
   int order
) {
   public PetDefinition {
      foods = Collections.unmodifiableMap(new LinkedHashMap<>(foods));
      variants = Collections.unmodifiableMap(new LinkedHashMap<>(variants));
      accessories = Collections.unmodifiableMap(new LinkedHashMap<>(accessories));
   }

   public VariantOption defaultVariantOption() {
      return this.defaultVariant == null ? null : this.variants.get(this.defaultVariant);
   }

   public boolean hasVariants() {
      return this.variants.size() > 1;
   }

   public boolean hasAccessories() {
      return !this.accessories.isEmpty();
   }
}
