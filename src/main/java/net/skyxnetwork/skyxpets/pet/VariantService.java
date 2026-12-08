package net.skyxnetwork.skyxpets.pet;

import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Axolotl;
import org.bukkit.entity.Cat;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Panda;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Rabbit;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Axolotl.Variant;
import org.bukkit.entity.Fox.Type;
import org.bukkit.entity.Panda.Gene;

public final class VariantService {
   private VariantService() {
   }

   public static boolean isValid(EntityType type, String variant) {
      if (variant != null && !variant.isBlank()) {
         String upper = variant.toUpperCase(Locale.ROOT);

         try {
            return switch (type) {
               case WOLF -> Registry.WOLF_VARIANT.get(key(variant)) != null;
               case CAT -> Registry.CAT_VARIANT.get(key(variant)) != null;
               case AXOLOTL -> {
                  Variant.valueOf(upper);
                  yield true;
               }
               case FOX -> {
                  Type.valueOf(upper);
                  yield true;
               }
               case PANDA -> {
                  Gene.valueOf(upper);
                  yield true;
               }
               case RABBIT -> {
                  org.bukkit.entity.Rabbit.Type.valueOf(upper);
                  yield true;
               }
               case PARROT -> {
                  org.bukkit.entity.Parrot.Variant.valueOf(upper);
                  yield true;
               }
               default -> false;
            };
         } catch (IllegalArgumentException exception) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean apply(Mob mob, String variant) {
      if (variant != null && !variant.isBlank()) {
         String upper = variant.toUpperCase(Locale.ROOT);

         try {
            switch (mob) {
               case Wolf wolf:
                  org.bukkit.entity.Wolf.Variant resolved = (org.bukkit.entity.Wolf.Variant)Registry.WOLF_VARIANT.get(key(variant));
                  if (resolved == null) {
                     return false;
                  }

                  wolf.setVariant(resolved);
                  break;
               case Cat cat:
                  org.bukkit.entity.Cat.Type catType = (org.bukkit.entity.Cat.Type)Registry.CAT_VARIANT.get(key(variant));
                  if (catType == null) {
                     return false;
                  }

                  cat.setCatType(catType);
                  break;
               case Axolotl axolotl:
                  axolotl.setVariant(Variant.valueOf(upper));
                  break;
               case Fox fox:
                  fox.setFoxType(Type.valueOf(upper));
                  break;
               case Panda panda:
                  Gene gene = Gene.valueOf(upper);
                  panda.setMainGene(gene);
                  panda.setHiddenGene(gene);
                  break;
               case Rabbit rabbit:
                  rabbit.setRabbitType(org.bukkit.entity.Rabbit.Type.valueOf(upper));
                  break;
               case Parrot parrot:
                  parrot.setVariant(org.bukkit.entity.Parrot.Variant.valueOf(upper));
                  break;
               default:
                  return false;
            }

            return true;
         } catch (IllegalArgumentException exception) {
            return false;
         }
      } else {
         return false;
      }
   }

   private static NamespacedKey key(String variant) {
      return NamespacedKey.minecraft(variant.toLowerCase(Locale.ROOT));
   }
}
