package net.skyxnetwork.skyxpets.pet;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ItemIntegrity {
   private ItemIntegrity() {
   }

   public static boolean pristine(ItemStack item) {
      if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
         ItemMeta meta = item.getItemMeta();
         return meta == null
            ? true
            : !meta.hasDisplayName()
               && !meta.hasItemName()
               && !meta.hasLocalizedName()
               && !meta.hasLore()
               && !meta.hasEnchants()
               && !meta.hasCustomModelData()
               && !meta.hasCustomModelDataComponent()
               && !meta.hasItemModel()
               && !meta.hasAttributeModifiers()
               && !meta.hasEnchantable()
               && !meta.hasTooltipStyle()
               && !meta.hasJukeboxPlayable()
               && !meta.hasUseRemainder()
               && !meta.hasUseCooldown()
               && !meta.hasFood()
               && !meta.hasMaxStackSize()
               && !meta.hasRarity()
               && !meta.hasDamageResistant()
               && !meta.hasEquippable()
               && !meta.hasTool()
               && !meta.isUnbreakable()
               && !meta.hasEnchantmentGlintOverride()
               && !meta.isGlider()
               && !meta.isFireResistant()
               && !meta.isHideTooltip()
               && meta.getItemFlags().isEmpty()
               && !meta.hasPlaceableKeys()
               && !meta.hasDestroyableKeys()
               && meta.getPersistentDataContainer().getKeys().isEmpty();
      } else {
         return false;
      }
   }
}
