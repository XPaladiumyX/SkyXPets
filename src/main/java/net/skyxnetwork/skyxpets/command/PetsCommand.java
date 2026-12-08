package net.skyxnetwork.skyxpets.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import net.skyxnetwork.skyxpets.data.PlayerData;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import net.skyxnetwork.skyxpets.menu.MenuService;
import net.skyxnetwork.skyxpets.naming.RenameService;
import net.skyxnetwork.skyxpets.pet.PetManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class PetsCommand implements CommandExecutor, TabCompleter {
   private final Supplier<PetRegistry> pets;
   private final Supplier<Messages> messages;
   private final DataService dataService;
   private final PetManager petManager;
   private final MenuService menuService;
   private final RenameService renameService;

   public PetsCommand(
      Supplier<PetRegistry> pets,
      Supplier<Messages> messages,
      DataService dataService,
      PetManager petManager,
      MenuService menuService,
      RenameService renameService
   ) {
      this.pets = pets;
      this.messages = messages;
      this.dataService = dataService;
      this.petManager = petManager;
      this.menuService = menuService;
      this.renameService = renameService;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("skyxpets.use")) {
         this.messages.get().send(sender, "no_permission");
         return true;
      }

      if (sender instanceof Player player) {
         PlayerSession session = this.dataService.session(player);
         if (session != null && session.ready() && this.dataService.databaseReady()) {
            PlayerData data = session.data();
            if (args.length == 0) {
               this.menuService.openMain(player);
               return true;
            }

            String sub = args[0].toLowerCase();
            switch (sub) {
               case "summon":
                  if (args.length != 2) {
                     this.messages.get().send(player, "command_usage");
                     return true;
                  }

                  PetDefinition definition = this.pets.get().get(args[1].toLowerCase());
                  if (definition == null) {
                     this.messages.get().send(player, "unknown_pet", Map.of("pet", args[1]));
                     return true;
                  }

                  if (!data.owns(definition.id())) {
                     this.messages.get().send(player, "not_owned");
                     return true;
                  }

                  if (definition.id().equals(data.settings().activePetId())) {
                     this.messages.get().send(player, "already_active");
                     return true;
                  }

                  if (!this.petManager.canSpawn(player)) {
                     this.messages.get().send(player, "world_disabled");
                     return true;
                  }

                  data.settings(data.settings().withActivePet(definition.id()));
                  this.dataService.markDirty(session);
                  if (this.petManager.spawnActive(player)) {
                     this.messages.get().send(player, "summoned", Map.of("pet", definition.displayName()));
                  }
                  break;
               case "away":
                  if (data.settings().activePetId() == null) {
                     this.messages.get().send(player, "no_active_pet");
                     return true;
                  }

                  data.settings(data.settings().withActivePet(null));
                  this.dataService.markDirty(session);
                  this.petManager.remove(player);
                  this.messages.get().send(player, "away");
                  break;
               case "hide":
               case "show":
                  boolean hide = sub.equals("hide");
                  data.settings(data.settings().withHidden(hide));
                  this.dataService.markDirty(session);
                  this.petManager.refresh(player);
                  this.messages.get().send(player, hide ? "hidden_on" : "hidden_off");
                  break;
               case "rename":
                  OwnedPet active = data.activePet(this.pets.get());
                  if (active == null) {
                     this.messages.get().send(player, "no_active_pet");
                     return true;
                  }

                  this.renameService.start(player, active.petId());
                  break;
               default:
                  this.messages.get().send(player, "command_usage");
            }

            return true;
         } else {
            this.messages.get().send(player, this.dataService.databaseReady() ? "loading" : "data_unavailable");
            return true;
         }
      } else {
         this.messages.get().send(sender, "players_only");
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (sender instanceof Player player) {
         if (args.length == 1) {
            return this.filter(List.of("summon", "away", "hide", "show", "rename"), args[0]);
         }

         if (args.length == 2 && args[0].equalsIgnoreCase("summon")) {
            PlayerSession session = this.dataService.session(player);
            if (session != null && session.ready()) {
               List<String> ids = new ArrayList<>();

               for (OwnedPet pet : session.data().currentPets()) {
                  ids.add(pet.petId());
               }

               return this.filter(ids, args[1]);
            } else {
               return List.of();
            }
         } else {
            return List.of();
         }
      } else {
         return List.of();
      }
   }

   private List<String> filter(List<String> values, String prefix) {
      String lower = prefix.toLowerCase();
      return values.stream().filter(value -> value.toLowerCase().startsWith(lower)).toList();
   }
}
