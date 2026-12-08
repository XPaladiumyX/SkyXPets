package net.skyxnetwork.skyxpets.pet;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.kyori.adventure.util.TriState;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.config.BehaviorSettings;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.Movement;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import net.skyxnetwork.skyxpets.data.PlayerData;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import net.skyxnetwork.skyxpets.integration.VanishDetector;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Allay;
import org.bukkit.entity.Axolotl;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Panda;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sittable;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.persistence.PersistentDataType;

public final class PetManager {
   private final SkyXPetsPlugin plugin;
   private final Supplier<PluginConfig> config;
   private final Supplier<PetRegistry> pets;
   private final Supplier<Messages> messages;
   private final DataService dataService;
   private final PetSafety safety;
   private final PetVisibility visibility;
   private final VanishDetector vanishDetector;
   private final NameTagService nameTagService;
   private final AccessoryService accessoryService;
   private final NamespacedKey petKey;
   private final NamespacedKey ownerKey;
   private final NamespacedKey petIdKey;
   private final Map<UUID, PetRuntime> byOwner = new HashMap<>();
   private final Map<UUID, PetRuntime> byEntity = new HashMap<>();
   private final ThreadLocal<EntityType> petSpawnType = new ThreadLocal<>();

   public PetManager(
      SkyXPetsPlugin plugin,
      Supplier<PluginConfig> config,
      Supplier<PetRegistry> pets,
      Supplier<Messages> messages,
      DataService dataService,
      PetSafety safety,
      PetVisibility visibility,
      VanishDetector vanishDetector,
      NameTagService nameTagService,
      AccessoryService accessoryService
   ) {
      this.plugin = plugin;
      this.config = config;
      this.pets = pets;
      this.messages = messages;
      this.dataService = dataService;
      this.safety = safety;
      this.visibility = visibility;
      this.vanishDetector = vanishDetector;
      this.nameTagService = nameTagService;
      this.accessoryService = accessoryService;
      this.petKey = new NamespacedKey(plugin, "pet");
      this.ownerKey = new NamespacedKey(plugin, "owner");
      this.petIdKey = new NamespacedKey(plugin, "pet_id");
   }

   public boolean spawnActive(Player player) {
      PlayerSession session = this.dataService.session(player);
      if (session != null && session.ready()) {
         PlayerData data = session.data();
         OwnedPet activePet = data.activePet(this.pets.get());
         PetDefinition definition = activePet == null ? null : this.pets.get().get(activePet.petId());
         if (definition == null) {
            this.remove(player);
            return false;
         }

         PetRuntime existing = this.byOwner.get(player.getUniqueId());
         if (existing != null && existing.entity().isValid() && existing.definition().id().equals(definition.id())) {
            existing.pet(activePet);
            this.applyAppearance(player, existing);
            this.updateVisibility(player, existing);
            return true;
         }

         this.remove(player);
         if (!this.canSpawn(player)) {
            return false;
         }

         this.spawn(player, activePet, definition);
         return this.byOwner.containsKey(player.getUniqueId());
      } else {
         return false;
      }
   }

   private void spawn(Player player, OwnedPet pet, PetDefinition definition) {
      if (pet != null && !pet.revoked()) {
         PluginConfig current = this.config.get();
         BehaviorSettings behavior = current.behavior();
         Location target = definition.movement() == Movement.FLYING
            ? this.safety.followTarget(player, definition, behavior.flyingFollowBehind(), behavior.flyingFollowSide(), behavior.flyingHoverHeight(), null)
            : this.safety.followTarget(player, definition, behavior.followBehind(), behavior.followSide());
         World world = player.getWorld();

         Entity spawned;
         this.petSpawnType.set(definition.entityType());
         try {
            spawned = world.spawnEntity(target, definition.entityType(), SpawnReason.CUSTOM);
         } catch (RuntimeException exception) {
            this.messages.get().send(player, "summon_failed");
            this.plugin
               .getLogger()
               .warning("Could not spawn pet " + definition.id() + " for " + player.getName() + ": " + exception.getClass().getSimpleName());
            return;
         } finally {
            this.petSpawnType.remove();
         }

         if (spawned == null) {
            this.plugin
               .getLogger()
               .warning("Pet spawn was cancelled for " + player.getName() + " (" + definition.id() + ") in " + world.getName());
            this.messages.get().send(player, "summon_failed");
         } else if (spawned instanceof Mob mob) {
            this.configure(mob, player, pet, definition);
            PetRuntime runtime = new PetRuntime(player.getUniqueId(), pet, definition, mob);
            this.byOwner.put(player.getUniqueId(), runtime);
            this.byEntity.put(mob.getUniqueId(), runtime);
            this.applyAppearance(player, runtime);
            this.updateVisibility(player, runtime);
         } else {
            spawned.remove();
            this.messages.get().send(player, "summon_failed");
         }
      }
   }

   private void configure(Mob mob, Player owner, OwnedPet pet, PetDefinition definition) {
      mob.setPersistent(false);
      mob.setRemoveWhenFarAway(false);
      mob.setInvulnerable(true);
      mob.setSilent(true);
      mob.setCollidable(false);
      mob.setCanPickupItems(false);
      mob.setVisualFire(false);
      mob.setGlowing(false);
      mob.setInvisible(false);
      mob.setGravity(definition.movement() != Movement.FLYING);
      mob.setPortalCooldown(Integer.MAX_VALUE);
      mob.setDespawnInPeacefulOverride(TriState.FALSE);
      mob.setAI(true);
      mob.setAware(true);
      Bukkit.getMobGoals().removeAllGoals(mob);
      mob.setTarget(null);
      mob.getPathfinder().setCanOpenDoors(false);
      mob.getPathfinder().setCanPassDoors(false);
      mob.getPathfinder().setCanFloat(definition.movement() != Movement.FLYING);
      if (mob instanceof Ageable ageable) {
         ageable.setAdult();
      }

      if (mob instanceof Tameable tameable) {
         tameable.setTamed(true);
         tameable.setOwner(owner);
      }

      if (mob instanceof Sittable sittable) {
         sittable.setSitting(false);
      }

      if (mob instanceof Bee bee) {
         bee.setHasNectar(false);
         bee.setHasStung(false);
      }

      if (mob instanceof Axolotl axolotl) {
         axolotl.setPlayingDead(false);
      }

      if (mob instanceof Panda panda) {
         panda.setSneezeTicks(0);
      }

      if (mob instanceof Allay allay) {
         allay.setCanDuplicate(false);
         allay.stopDancing();
      }

      AttributeInstance scale = mob.getAttribute(Attribute.SCALE);
      if (scale != null) {
         scale.setBaseValue(definition.scale());
      }

      AttributeInstance speed = mob.getAttribute(Attribute.MOVEMENT_SPEED);
      if (speed != null) {
         speed.setBaseValue(definition.movement() == Movement.FLYING ? this.config.get().behavior().flyingSpeed() : this.config.get().behavior().groundSpeed());
      }

      mob.getPersistentDataContainer().set(this.petKey, PersistentDataType.BYTE, (byte)1);
      mob.getPersistentDataContainer().set(this.ownerKey, PersistentDataType.STRING, owner.getUniqueId().toString());
      mob.getPersistentDataContainer().set(this.petIdKey, PersistentDataType.STRING, pet.petId());
      for (NamespacedKey key : List.copyOf(mob.getPersistentDataContainer().getKeys())) {
         if (key.getNamespace().equalsIgnoreCase("stackmob")) {
            mob.getPersistentDataContainer().remove(key);
         }
      }

      mob.setHealth(mob.getAttribute(Attribute.MAX_HEALTH) == null ? 20.0 : mob.getAttribute(Attribute.MAX_HEALTH).getValue());
   }

   public void applyAppearance(Player owner, PetRuntime runtime) {
      PluginConfig current = this.config.get();
      OwnedPet pet = runtime.pet();
      PetDefinition definition = runtime.definition();
      AttributeInstance scale = runtime.entity().getAttribute(Attribute.SCALE);
      if (scale != null) {
         scale.setBaseValue(definition.scale());
      }

      String variant = pet.variantId();
      if (variant == null || !definition.variants().containsKey(variant)) {
         variant = definition.defaultVariant();
      }

      VariantService.apply(runtime.entity(), variant);
      this.accessoryService.apply(runtime.entity(), pet, definition, current.leveling().rewards().accessories());
      runtime.entity().customName(this.nameTagService.build(owner, pet, definition, current));
      runtime.entity().setCustomNameVisible(true);
   }

   public void ensureNameTag(Player owner, PetRuntime runtime) {
      if (runtime.entity().customName() == null) {
         runtime.entity().customName(this.nameTagService.build(owner, runtime.pet(), runtime.definition(), this.config.get()));
      }
      if (!runtime.entity().isCustomNameVisible()) {
         runtime.entity().setCustomNameVisible(true);
      }
   }

   public void updateVisibility(Player owner, PetRuntime runtime) {
      boolean hidden = this.visibility.shouldHide(owner);
      if (runtime.hidden() != hidden) {
         runtime.hidden(hidden);
      }

      this.visibility.apply(owner, runtime.entity());
   }

   public void refresh(Player player) {
      PetRuntime runtime = this.byOwner.get(player.getUniqueId());
      if (runtime == null) {
         this.spawnActive(player);
      } else {
         PlayerSession session = this.dataService.session(player);
         if (session != null && session.ready()) {
            OwnedPet pet = session.data().activePet(this.pets.get());
            if (pet != null && runtime.definition().id().equals(pet.petId())) {
               runtime.pet(pet);
               this.applyAppearance(player, runtime);
               this.updateVisibility(player, runtime);
            } else {
               this.remove(player);
               this.spawnActive(player);
            }
         } else {
            this.remove(player);
         }
      }
   }

   public void remove(Player player) {
      PetRuntime runtime = this.byOwner.remove(player.getUniqueId());
      if (runtime != null) {
         this.byEntity.remove(runtime.entity().getUniqueId());
         if (runtime.entity().isValid()) {
            runtime.entity().remove();
         }
      }
   }

   public void remove(UUID playerId) {
      Player player = Bukkit.getPlayer(playerId);
      if (player != null) {
         this.remove(player);
      } else {
         PetRuntime runtime = this.byOwner.remove(playerId);
         if (runtime != null) {
            this.byEntity.remove(runtime.entity().getUniqueId());
            if (runtime.entity().isValid()) {
               runtime.entity().remove();
            }
         }
      }
   }

   public void removeAll() {
      for (PetRuntime runtime : this.byOwner.values()) {
         if (runtime.entity().isValid()) {
            runtime.entity().remove();
         }
      }

      this.byOwner.clear();
      this.byEntity.clear();
   }

   public void tickOwners() {
      for (Player player : Bukkit.getOnlinePlayers()) {
         PlayerSession session = this.dataService.session(player);
         if (session != null && session.ready()) {
            PetRuntime runtime = this.byOwner.get(player.getUniqueId());
            if (!this.canSpawn(player)) {
               if (runtime != null) {
                  this.remove(player);
               }
            } else {
               OwnedPet active = session.data().activePet(this.pets.get());
               if (active == null) {
                  if (runtime != null) {
                     this.remove(player);
                  }
               } else if (runtime == null
                  || !runtime.entity().isValid()
                  || runtime.entity().isDead()
                  || runtime.entity().getWorld() != player.getWorld()
                  || !runtime.definition().id().equals(active.petId())) {
                  this.spawnActive(player);
               }
            }
         }
      }
   }

   public boolean canSpawn(Player player) {
      if (!player.isOnline() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
         return false;
      } else {
         return !this.config.get().behavior().worldEnabled(player.getWorld().getName()) ? false : !this.vanishDetector.isVanished(player);
      }
   }

   public boolean isPet(Entity entity) {
      if (entity == null) {
         return false;
      } else {
         return this.byEntity.containsKey(entity.getUniqueId()) ? true : entity.getPersistentDataContainer().has(this.petKey, PersistentDataType.BYTE);
      }
   }

   public boolean isPetSpawnInProgress(EntityType type) {
      return this.petSpawnType.get() == type;
   }

   public boolean isOwnedBy(Entity entity, Player player) {
      if (!this.isPet(entity)) {
         return false;
      }

      String owner = (String)entity.getPersistentDataContainer().get(this.ownerKey, PersistentDataType.STRING);
      return player.getUniqueId().toString().equals(owner);
   }

   public UUID ownerOf(Entity entity) {
      String owner = (String)entity.getPersistentDataContainer().get(this.ownerKey, PersistentDataType.STRING);
      if (owner == null) {
         return null;
      }

      try {
         return UUID.fromString(owner);
      } catch (IllegalArgumentException exception) {
         return null;
      }
   }

   public PetRuntime runtime(Entity entity) {
      return this.byEntity.get(entity.getUniqueId());
   }

   public String petId(Entity entity) {
      PetRuntime runtime = this.runtime(entity);
      return runtime != null ? runtime.pet().petId() : (String)entity.getPersistentDataContainer().get(this.petIdKey, PersistentDataType.STRING);
   }

   public PetRuntime runtime(Player player) {
      return this.byOwner.get(player.getUniqueId());
   }

   public boolean hasRuntime(Player player) {
      return this.byOwner.containsKey(player.getUniqueId());
   }

   public void forceRemoveOrphan(Entity entity) {
      if (this.isPet(entity)) {
         this.byEntity.remove(entity.getUniqueId());
         this.byOwner.remove(this.ownerOf(entity));
         if (entity.isValid()) {
            entity.remove();
         }
      }
   }

   public int activeCount() {
      return this.byOwner.size();
   }

   public Collection<PetRuntime> runtimes() {
      return List.copyOf(this.byOwner.values());
   }
}
