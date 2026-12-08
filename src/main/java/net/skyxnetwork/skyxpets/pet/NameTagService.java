package net.skyxnetwork.skyxpets.pet;

import net.kyori.adventure.text.Component;
import net.skyxnetwork.skyxpets.config.ColorOption;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import net.skyxnetwork.skyxpets.integration.BedrockDetector;
import net.skyxnetwork.skyxpets.util.Text;
import org.bukkit.entity.Player;

public final class NameTagService {
   private final BedrockDetector bedrockDetector;

   public NameTagService(BedrockDetector bedrockDetector) {
      this.bedrockDetector = bedrockDetector;
   }

   public Component build(Player owner, OwnedPet pet, PetDefinition definition, PluginConfig config) {
      ColorOption color = this.resolveColor(pet, config);
      boolean solid = config.integrations().forceSolidNames() || config.integrations().bedrockEnabled() && this.bedrockDetector.isBedrock(owner);
      String styledName = this.style(color, pet.effectiveName(definition), solid);
      String format = config.naming().nameTagFormat().replace("%name%", styledName).replace("%level%", Integer.toString(pet.level()));
      return Text.mm(format);
   }

   private ColorOption resolveColor(OwnedPet pet, PluginConfig config) {
      ColorOption configured = pet.colorId() == null ? null : config.colors().options().get(pet.colorId());
      if (configured == null || configured.unlockLevel() > pet.level()) {
         configured = config.colors().defaultColor();
      }

      if (configured != null && configured.hasGradient() && pet.level() < config.leveling().rewards().gradientNames()) {
         configured = config.colors().defaultColor();
      }

      return configured;
   }

   private String style(ColorOption color, String name, boolean solid) {
      if (color == null) {
         return name;
      }

      if (color.hasGradient() && !solid) {
         StringBuilder builder = new StringBuilder("<gradient");

         for (String stop : color.gradient()) {
            builder.append(':').append(stop);
         }

         return builder.append('>').append(name).append("</gradient>").toString();
      } else {
         return "<" + color.firstColor() + ">" + name + "</" + color.firstColor() + ">";
      }
   }
}
