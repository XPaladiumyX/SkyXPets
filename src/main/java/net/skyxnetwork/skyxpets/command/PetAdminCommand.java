package net.skyxnetwork.skyxpets.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.data.AdminService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class PetAdminCommand implements CommandExecutor, TabCompleter {
   private final SkyXPetsPlugin plugin;
   private final AdminService adminService;
   private final Supplier<PetRegistry> pets;
   private final Supplier<Messages> messages;
   private final Supplier<PluginConfig> config;

   public PetAdminCommand(
      SkyXPetsPlugin plugin, AdminService adminService, Supplier<PetRegistry> pets, Supplier<Messages> messages, Supplier<PluginConfig> config
   ) {
      this.plugin = plugin;
      this.adminService = adminService;
      this.pets = pets;
      this.messages = messages;
      this.config = config;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("skyxpets.admin")) {
         this.messages.get().send(sender, "no_permission");
         return true;
      }

      if (args.length == 0) {
         this.messages.get().send(sender, "admin_usage");
         return true;
      }

      String sub = args[0].toLowerCase();
      switch (sub) {
         case "give":
            if (args.length < 3 || args.length > 4) {
               this.messages.get().send(sender, "admin_usage");
               return true;
            }

            this.adminService.grant(sender, args[1], args[2].toLowerCase(), args.length == 4 ? args[3] : "");
            break;
         case "revoke":
            if (args.length < 3 || args.length > 4) {
               this.messages.get().send(sender, "admin_usage_revoke");
               return true;
            }

            this.adminService.revoke(sender, args[1], args[2].toLowerCase(), args.length == 4 ? args[3] : "");
            break;
         case "setlevel":
            if (args.length != 4) {
               this.messages.get().send(sender, "admin_usage_setlevel");
               return true;
            }

            int level;
            try {
               level = Integer.parseInt(args[3]);
            } catch (NumberFormatException exception) {
               this.messages.get().send(sender, "admin_invalid_level", Map.of("max", Integer.toString(this.config.get().leveling().maxLevel())));
               return true;
            }

            this.adminService.setLevel(sender, args[1], args[2].toLowerCase(), level);
            break;
         case "list":
            if (args.length != 2) {
               this.messages.get().send(sender, "admin_usage_list");
               return true;
            }

            this.adminService.list(sender, args[1]);
            break;
         case "reload":
            this.plugin.reloadAsync(sender);
            break;
         default:
            this.messages.get().send(sender, "admin_usage");
      }

      return true;
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return this.filter(List.of("give", "revoke", "setlevel", "list", "reload"), args[0]);
      }

      if (args.length == 2) {
         List<String> names = new ArrayList<>();

         for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
         }

         return this.filter(names, args[1]);
      } else if (args.length != 3 || !args[0].equalsIgnoreCase("give") && !args[0].equalsIgnoreCase("revoke") && !args[0].equalsIgnoreCase("setlevel")) {
         return args.length == 4 && args[0].equalsIgnoreCase("setlevel") ? this.filter(List.of("1", "5", "10", "20", "30", "40", "50"), args[3]) : List.of();
      } else {
         return this.filter(new ArrayList<>(this.pets.get().byId().keySet()), args[2]);
      }
   }

   private List<String> filter(List<String> values, String prefix) {
      String lower = prefix.toLowerCase();
      return values.stream().filter(value -> value.toLowerCase().startsWith(lower)).toList();
   }
}
