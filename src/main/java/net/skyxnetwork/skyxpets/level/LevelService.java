package net.skyxnetwork.skyxpets.level;

import net.skyxnetwork.skyxpets.config.LevelSettings;
import net.skyxnetwork.skyxpets.data.OwnedPet;

public final class LevelService {
   public LevelService.Result addXp(OwnedPet pet, int amount, LevelSettings settings) {
      int level = Math.max(1, pet.level());
      int xp = Math.max(0, pet.xp());
      if (level >= settings.maxLevel()) {
         pet.level(settings.maxLevel());
         pet.xp(0);
         return new LevelService.Result(0, settings.maxLevel(), 0, true);
      }

      xp += Math.max(0, amount);

      int gained;
      for (gained = 0; level < settings.maxLevel(); gained++) {
         int required = settings.curve().requiredFor(level);
         if (required <= 0 || xp < required) {
            break;
         }

         xp -= required;
         level++;
      }

      if (level >= settings.maxLevel()) {
         level = settings.maxLevel();
         xp = 0;
      }

      pet.level(level);
      pet.xp(xp);
      return new LevelService.Result(gained, level, xp, level >= settings.maxLevel());
   }

   public record Result(int levelsGained, int level, int xp, boolean maxLevel) {
   }
}
