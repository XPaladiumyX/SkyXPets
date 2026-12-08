package net.skyxnetwork.skyxpets.pet;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import org.bukkit.entity.Player;

public final class CombatService {
   private final Supplier<PluginConfig> config;
   private final Map<UUID, Long> combatUntil = new ConcurrentHashMap<>();

   public CombatService(Supplier<PluginConfig> config) {
      this.config = config;
   }

   public void mark(Player player) {
      PluginConfig current = this.config.get();
      if (current != null && current.behavior().combatHideEnabled()) {
         this.combatUntil.put(player.getUniqueId(), System.currentTimeMillis() + current.behavior().combatHideSeconds() * 1000L);
      }
   }

   public boolean isActive(Player player) {
      Long until = this.combatUntil.get(player.getUniqueId());
      if (until == null) {
         return false;
      } else if (until <= System.currentTimeMillis()) {
         this.combatUntil.remove(player.getUniqueId());
         return false;
      } else {
         return true;
      }
   }

   public void clear(UUID playerId) {
      this.combatUntil.remove(playerId);
   }

   public void clearAll() {
      this.combatUntil.clear();
   }
}
