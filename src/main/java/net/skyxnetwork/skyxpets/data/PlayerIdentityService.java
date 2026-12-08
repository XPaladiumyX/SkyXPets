package net.skyxnetwork.skyxpets.data;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.integration.FloodgateIdentityResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class PlayerIdentityService {
   private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F]{32})\"");
   private static final Pattern NAME_PATTERN = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"");
   private final SkyXPetsPlugin plugin;
   private final PlayerRepository playerRepository;
   private final DataService dataService;
   private final FloodgateIdentityResolver floodgate;
   private final HttpClient httpClient;
   private final Map<String, ResolvedPlayer> cache = new ConcurrentHashMap<>();

   public PlayerIdentityService(SkyXPetsPlugin plugin, DataService dataService) {
      this.plugin = plugin;
      this.dataService = dataService;
      this.playerRepository = dataService.playerRepository();
      this.floodgate = new FloodgateIdentityResolver(plugin.getLogger());
      this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3L)).build();
   }

   public CompletableFuture<ResolvedPlayer> resolve(String input) {
      String trimmed = input.trim();

      try {
         UUID uuid = UUID.fromString(trimmed);
         Player online = Bukkit.getPlayer(uuid);
         return online != null ? CompletableFuture.completedFuture(new ResolvedPlayer(uuid, online.getName())) : CompletableFuture.supplyAsync(() -> {
            try {
               String name = this.playerRepository.findName(uuid).orElse(uuid.toString());
               return new ResolvedPlayer(uuid, name);
            } catch (Exception exception) {
               throw new CompletionException(exception);
            }
         }, this.dataService.executor());
      } catch (IllegalArgumentException var5) {
         Player online = Bukkit.getPlayerExact(trimmed);
         if (online != null) {
            return CompletableFuture.completedFuture(new ResolvedPlayer(online.getUniqueId(), online.getName()));
         }

         ResolvedPlayer cached = this.cache.get(trimmed.toLowerCase());
         return cached != null ? CompletableFuture.completedFuture(cached) : CompletableFuture.supplyAsync(() -> {
            try {
               Optional<ResolvedPlayer> stored = this.playerRepository.findByName(trimmed);
               if (stored.isPresent()) {
                  this.cache.put(trimmed.toLowerCase(), stored.get());
                  return stored.get();
               }

               try {
                  ResolvedPlayer mojang = this.lookupMojang(trimmed);
                  this.cache.put(trimmed.toLowerCase(), mojang);
                  return mojang;
               } catch (PlayerIdentityService.UnknownPlayerException mojangFailure) {
                  Optional<ResolvedPlayer> bedrock = this.floodgate.resolve(trimmed);
                  if (bedrock.isPresent()) {
                     this.cache.put(trimmed.toLowerCase(), bedrock.get());
                     return bedrock.get();
                  } else {
                     throw mojangFailure;
                  }
               }
            } catch (Exception exception) {
               throw new CompletionException(exception);
            }
         }, this.dataService.executor());
      }
   }

   private ResolvedPlayer lookupMojang(String name) throws PlayerIdentityService.UnknownPlayerException {
      try {
         String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8);
         HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + encoded))
            .timeout(Duration.ofSeconds(5L))
            .header("User-Agent", "SkyXPets/1.0.0")
            .GET()
            .build();
         HttpResponse<String> response = this.httpClient.send(request, BodyHandlers.ofString());
         if (response.statusCode() == 404 || response.statusCode() == 204 || response.body() == null) {
            throw new PlayerIdentityService.UnknownPlayerException("Unknown player " + name);
         } else if (response.statusCode() != 200) {
            throw new PlayerIdentityService.UnknownPlayerException("Mojang lookup failed with status " + response.statusCode());
         } else {
            Matcher idMatcher = ID_PATTERN.matcher(response.body());
            Matcher nameMatcher = NAME_PATTERN.matcher(response.body());
            if (idMatcher.find() && nameMatcher.find()) {
               String dashed = idMatcher.group(1).replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
               return new ResolvedPlayer(UUID.fromString(dashed), nameMatcher.group(1));
            } else {
               throw new PlayerIdentityService.UnknownPlayerException("Mojang returned an invalid profile for " + name);
            }
         }
      } catch (PlayerIdentityService.UnknownPlayerException exception) {
         throw exception;
      } catch (InterruptedException exception) {
         Thread.currentThread().interrupt();
         throw new PlayerIdentityService.UnknownPlayerException("Player lookup was interrupted");
      } catch (Exception exception) {
         throw new PlayerIdentityService.UnknownPlayerException("Could not look up player " + name);
      }
   }

   public void clear() {
      this.cache.clear();
   }

   public static final class UnknownPlayerException extends Exception {
      public UnknownPlayerException(String message) {
         super(message);
      }
   }
}
