package net.skyxnetwork.skyxpets.pet;

import java.util.HashSet;
import java.util.Set;
import net.skyxnetwork.skyxpets.config.AccessoryOption;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class AccessoryService {
   public void apply(Mob mob, OwnedPet pet, PetDefinition definition, int minimumUnlockLevel) {
      if (mob.getEquipment() != null) {
         Set<EquipmentSlot> slots = new HashSet<>();

         for (AccessoryOption option : definition.accessories().values()) {
            slots.add(option.slot());
         }

         for (EquipmentSlot slot : slots) {
            mob.getEquipment().setItem(slot, null);
         }

         this.clearDropChances(mob, slots);
         AccessoryOption selected = pet.accessoryId() == null ? null : definition.accessories().get(pet.accessoryId());
         if (selected != null && Math.max(selected.unlockLevel(), minimumUnlockLevel) <= pet.level()) {
            if (mob.canUseEquipmentSlot(selected.slot())) {
               Material material = selected.material();
               if (material != null) {
                  mob.getEquipment().setItem(selected.slot(), new ItemStack(material));
                  this.setDropChance(mob, selected.slot());
               }
            }
         }
      }
   }

   private void clearDropChances(LivingEntity entity, Set<EquipmentSlot> slots) {
      for (EquipmentSlot slot : slots) {
         this.setDropChance(entity, slot);
      }
   }

   private void setDropChance(LivingEntity entity, EquipmentSlot slot) {
      switch (slot) {
         case HEAD:
            entity.getEquipment().setHelmetDropChance(0.0F);
            break;
         case CHEST:
            entity.getEquipment().setChestplateDropChance(0.0F);
            break;
         case LEGS:
            entity.getEquipment().setLeggingsDropChance(0.0F);
            break;
         case FEET:
            entity.getEquipment().setBootsDropChance(0.0F);
            break;
         case HAND:
            entity.getEquipment().setItemInMainHandDropChance(0.0F);
            break;
         case OFF_HAND:
            entity.getEquipment().setItemInOffHandDropChance(0.0F);
      }
   }
}
