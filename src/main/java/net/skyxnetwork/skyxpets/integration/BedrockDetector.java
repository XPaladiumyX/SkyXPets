package net.skyxnetwork.skyxpets.integration;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class BedrockDetector {
   private final Logger logger;
   private final Map<UUID, Boolean> cache = new ConcurrentHashMap<>();
   private final Method isFloodgatePlayer;
   private final Object floodgateApi;

   public BedrockDetector(Logger logger) {
      this.logger = logger;
      Method method = null;
      Object api = null;
      Plugin floodgate = Bukkit.getPluginManager().getPlugin("floodgate");
      if (floodgate != null && floodgate.isEnabled()) {
         try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Method getInstance = apiClass.getMethod("getInstance");
            api = getInstance.invoke(null);
            method = apiClass.getMethod("isFloodgatePlayer", UUID.class);
         } catch (Throwable throwable) {
            logger.log(Level.FINE, "Floodgate API is not available for Bedrock detection", throwable);
         }
      }

      this.isFloodgatePlayer = method;
      this.floodgateApi = api;
   }

   public boolean isBedrock(Player player) {
      return this.isFloodgatePlayer != null && this.floodgateApi != null ? this.cache.computeIfAbsent(player.getUniqueId(), uuid -> {
         try {
            return this.isFloodgatePlayer.invoke(this.floodgateApi, uuid) instanceof Boolean value && value;
         } catch (Throwable throwable) {
            this.logger.log(Level.FINE, "Could not query Floodgate for " + player.getName(), throwable);
            return false;
         }
      }) : false;
   }

   public void clear(UUID playerId) {
      this.cache.remove(playerId);
   }
}
