package net.skyxnetwork.skyxpets.config;

import java.util.List;

public record BehaviorSettings(
   int taskTicks,
   int pathRefreshTicks,
   double teleportDistance,
   double followBehind,
   double followSide,
   double flyingFollowBehind,
   double flyingFollowSide,
   double flyingHoverHeight,
   double flyingAnchorDistance,
   double stopDistance,
   double resumeDistance,
   double groundSpeed,
   double flyingSpeed,
   int stuckSeconds,
   boolean combatHideEnabled,
   int combatHideSeconds,
   boolean wanderEnabled,
   double wanderRadius,
   double wanderMinDistance,
   int wanderIntervalSeconds,
   List<String> disabledWorlds
) {
   public boolean worldEnabled(String worldName) {
      for (String disabled : this.disabledWorlds) {
         if (disabled.equalsIgnoreCase(worldName)) {
            return false;
         }
      }

      return true;
   }
}
