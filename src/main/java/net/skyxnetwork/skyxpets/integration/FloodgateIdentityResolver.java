package net.skyxnetwork.skyxpets.integration;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.skyxnetwork.skyxpets.data.ResolvedPlayer;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public final class FloodgateIdentityResolver {
   private final Logger logger;
   private final Object api;
   private final Method getUuidFor;
   private final Method getPlayerPrefix;

   public FloodgateIdentityResolver(Logger logger) {
      this.logger = logger;
      Object resolvedApi = null;
      Method resolvedGetUuidFor = null;
      Method resolvedPrefix = null;
      Plugin floodgate = Bukkit.getPluginManager().getPlugin("floodgate");
      if (floodgate != null && floodgate.isEnabled()) {
         try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            resolvedApi = apiClass.getMethod("getInstance").invoke(null);
            resolvedGetUuidFor = apiClass.getMethod("getUuidFor", String.class);
            resolvedPrefix = apiClass.getMethod("getPlayerPrefix");
         } catch (Throwable throwable) {
            logger.log(Level.FINE, "Floodgate identity lookup is not available", throwable);
         }
      }

      this.api = resolvedApi;
      this.getUuidFor = resolvedGetUuidFor;
      this.getPlayerPrefix = resolvedPrefix;
   }

   public boolean available() {
      return this.api != null && this.getUuidFor != null;
   }

   public Optional<ResolvedPlayer> resolve(String input) {
      if (!this.available()) {
         return Optional.empty();
      }

      String prefix = this.prefix();

      for (String candidate : new String[]{input, this.stripPrefix(input, prefix)}) {
         if (candidate != null && !candidate.isBlank()) {
            try {
               if (this.getUuidFor.invoke(this.api, candidate) instanceof CompletableFuture<?> future
                  && future.get(5L, TimeUnit.SECONDS) instanceof UUID resolved) {
                  return Optional.of(new ResolvedPlayer(resolved, candidate));
               }
            } catch (Throwable throwable) {
               this.logger.log(Level.FINE, "Floodgate gamertag lookup failed for " + candidate, throwable);
            }
         }
      }

      return Optional.empty();
   }

   private String prefix() {
      if (this.getPlayerPrefix == null) {
         return "";
      }

      try {
         return this.getPlayerPrefix.invoke(this.api) instanceof String string ? string : "";
      } catch (Throwable throwable) {
         return "";
      }
   }

   private String stripPrefix(String input, String prefix) {
      if (prefix != null && !prefix.isEmpty()) {
         return input.startsWith(prefix) ? input.substring(prefix.length()) : input;
      } else {
         return input;
      }
   }
}
