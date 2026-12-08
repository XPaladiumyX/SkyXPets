package net.skyxnetwork.skyxpets.pet;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import net.skyxnetwork.skyxpets.integration.BedrockDetector;
import net.skyxnetwork.skyxpets.level.LevelService;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class FeedingService {
   private final Supplier<PluginConfig> config;
   private final Supplier<PetRegistry> pets;
   private final Supplier<Messages> messages;
   private final DataService dataService;
   private final LevelService levelService;
   private final PetManager petManager;
   private final SoundService soundService;
   private final BedrockDetector bedrockDetector;
   private final CombatService combatService;

   public FeedingService(
      Supplier<PluginConfig> config,
      Supplier<PetRegistry> pets,
      Supplier<Messages> messages,
      DataService dataService,
      LevelService levelService,
      PetManager petManager,
      SoundService soundService,
      BedrockDetector bedrockDetector,
      CombatService combatService
   ) {
      this.config = config;
      this.pets = pets;
      this.messages = messages;
      this.dataService = dataService;
      this.levelService = levelService;
      this.petManager = petManager;
      this.soundService = soundService;
      this.bedrockDetector = bedrockDetector;
      this.combatService = combatService;
   }

   public FeedingService.Result feed(Player player, String petId, FeedingService.Mode mode) {
      PlayerSession session = this.dataService.session(player);
      if (session != null && session.ready() && this.dataService.databaseReady()) {
         PetDefinition definition = this.pets.get().get(petId);
         OwnedPet pet = session.data().ownedPet(petId);
         if (definition != null && pet != null && !pet.revoked()) {
            PluginConfig current = this.config.get();
            if (pet.level() >= current.leveling().maxLevel()) {
               this.messages.get().send(player, "feed_max");
               return new FeedingService.Result(0, 0, 0, false, true);
            }

            PlayerInventory inventory = player.getInventory();
            int consumed = 0;
            int xpGained = 0;
            int levelsGained = 0;
            boolean skippedCustom = false;
            boolean reachedMax = false;
            int oldLevel = pet.level();

            label116:
            for (int slot = 0; slot < inventory.getSize(); slot++) {
               ItemStack stack = inventory.getItem(slot);
               if (stack != null && !stack.getType().isAir()) {
                  Integer foodXp = definition.foods().get(stack.getType());
                  if (foodXp != null) {
                     if (!ItemIntegrity.pristine(stack)) {
                        skippedCustom = true;
                     } else {
                        if (mode != FeedingService.Mode.ALL && consumed > 0) {
                           break;
                        }

                        int available = stack.getAmount();
                        int take = mode == FeedingService.Mode.ONE ? 1 : available;
                        int i = 0;

                        while (true) {
                           if (i < take) {
                              if (pet.level() >= current.leveling().maxLevel()) {
                                 reachedMax = true;
                                 break label116;
                              }

                              LevelService.Result result = this.levelService.addXp(pet, foodXp, current.leveling());
                              consumed++;
                              xpGained += foodXp;
                              levelsGained += result.levelsGained();
                              if (result.maxLevel()) {
                                 reachedMax = true;
                              }

                              ItemStack currentStack = inventory.getItem(slot);
                              if (currentStack != null) {
                                 int newAmount = currentStack.getAmount() - 1;
                                 if (newAmount <= 0) {
                                    inventory.setItem(slot, null);
                                 } else {
                                    currentStack.setAmount(newAmount);
                                    inventory.setItem(slot, currentStack);
                                 }

                                 if (reachedMax) {
                                    break label116;
                                 }

                                 i++;
                                 continue;
                              }
                           }

                           if (mode != FeedingService.Mode.ALL) {
                              break label116;
                           }
                           break;
                        }
                     }
                  }
               }
            }

            if (consumed == 0) {
               if (skippedCustom) {
                  this.messages.get().send(player, "feed_custom_skipped");
               }

               this.messages.get().send(player, "feed_no_food");
               this.soundService.playError(player);
               return new FeedingService.Result(0, 0, 0, skippedCustom, false);
            } else {
               Map<String, String> placeholders = new HashMap<>();
               placeholders.put("amount", Integer.toString(consumed));
               placeholders.put("xp", Integer.toString(xpGained));
               this.messages.get().send(player, "feed_result", placeholders);
               if (skippedCustom) {
                  this.messages.get().send(player, "feed_custom_skipped");
               }

               this.soundService.playFeed(player);
               if (levelsGained > 0) {
                  placeholders.put("pet", pet.effectiveName(definition));
                  placeholders.put("level", Integer.toString(pet.level()));
                  this.messages.get().send(player, "level_up", placeholders);
                  this.soundService.playLevelUp(player);
                  this.spawnLevelUpParticles(player, current, session.data().settings().hidden() || this.combatService.isActive(player));
                  if (!definition.hasAccessories()
                     && oldLevel < current.leveling().rewards().accessories()
                     && pet.level() >= current.leveling().rewards().accessories()) {
                     this.messages.get().send(player, "bonus_trail");
                  }
               }

               this.dataService.markDirty(session);
               this.petManager.refresh(player);
               return new FeedingService.Result(consumed, xpGained, levelsGained, skippedCustom, reachedMax);
            }
         } else {
            this.messages.get().send(player, "not_owned");
            return new FeedingService.Result(0, 0, 0, false, false);
         }
      } else {
         this.messages.get().send(player, "data_unavailable");
         return new FeedingService.Result(0, 0, 0, false, false);
      }
   }

   private void spawnLevelUpParticles(Player player, PluginConfig config, boolean hidden) {
      if (config.particles().enabled() && !hidden) {
         PetRuntime runtime = this.petManager.runtime(player);
         Location location = runtime == null ? player.getLocation().add(0.0, 1.0, 0.0) : runtime.entity().getLocation().add(0.0, 0.5, 0.0);
         Particle particle = this.bedrockDetector.isBedrock(player) ? config.particles().bedrockFallback() : config.particles().levelUp().particle();
         player.spawnParticle(
            particle,
            location,
            config.particles().levelUp().count(),
            config.particles().levelUp().offsetX(),
            config.particles().levelUp().offsetY(),
            config.particles().levelUp().offsetZ(),
            config.particles().levelUp().speed()
         );
      }
   }

   public enum Mode {
      ONE,
      STACK,
      ALL;
   }

   public record Result(int consumed, int xp, int levelsGained, boolean skippedCustom, boolean maxLevel) {
   }
}
