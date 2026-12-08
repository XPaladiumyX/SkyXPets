package net.skyxnetwork.skyxpets;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import net.skyxnetwork.skyxpets.config.ConfigLoader;
import net.skyxnetwork.skyxpets.config.LoadedConfig;
import net.skyxnetwork.skyxpets.util.ConfigException;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class SkyXPetsPlugin extends JavaPlugin {
   private final ExecutorService bootstrapExecutor = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "SkyXPets-Bootstrap");
      thread.setDaemon(true);
      return thread;
   });
   private volatile PluginRuntime runtime;
   private volatile boolean reloading;
   private volatile boolean shuttingDown;

   public void onEnable() {
      this.bootstrapExecutor.execute(() -> {
         try {
            LoadedConfig loaded = new ConfigLoader(this).load();
            this.getServer().getScheduler().runTask(this, () -> this.startRuntime(loaded));
         } catch (ConfigException exception) {
            this.getLogger().log(Level.SEVERE, "Configuration error: " + exception.getMessage(), exception);
            this.getServer().getScheduler().runTask(this, () -> this.getServer().getPluginManager().disablePlugin(this));
         } catch (Throwable throwable) {
            this.getLogger().log(Level.SEVERE, "SkyXPets failed to start", throwable);
            this.getServer().getScheduler().runTask(this, () -> this.getServer().getPluginManager().disablePlugin(this));
         }
      });
   }

   private void startRuntime(LoadedConfig loaded) {
      if (!this.shuttingDown && this.isEnabled()) {
         try {
            this.runtime = new PluginRuntime(this, loaded);
            this.runtime.start();
            PluginCommand pets = this.getCommand("pets");
            PluginCommand petadmin = this.getCommand("petadmin");
            if (pets != null) {
               pets.setExecutor(this.runtime.petsCommand());
               pets.setTabCompleter(this.runtime.petsCommand());
            }

            if (petadmin != null) {
               petadmin.setExecutor(this.runtime.adminCommand());
               petadmin.setTabCompleter(this.runtime.adminCommand());
            }

            this.getLogger().info("SkyXPets enabled with " + this.runtime.pets().ordered().size() + " pet definitions");
         } catch (Throwable throwable) {
            this.getLogger().log(Level.SEVERE, "SkyXPets runtime failed to start", throwable);
            this.getServer().getPluginManager().disablePlugin(this);
         }
      }
   }

   public void reloadAsync(CommandSender sender) {
      PluginRuntime current = this.runtime;
      if (current != null && !this.reloading) {
         this.reloading = true;
         this.bootstrapExecutor.execute(() -> {
            try {
               LoadedConfig loaded = new ConfigLoader(this).load();
               this.getServer().getScheduler().runTask(this, () -> {
                  try {
                     current.reload(loaded);
                     current.messages().send(sender, "admin_reload_success");
                  } catch (Throwable throwablex) {
                     this.getLogger().log(Level.SEVERE, "Reload failed", throwablex);
                     current.messages().send(sender, "admin_reload_failed");
                  } finally {
                     this.reloading = false;
                  }
               });
            } catch (Throwable throwable) {
               this.getLogger().log(Level.SEVERE, "Reload failed: " + throwable.getMessage(), throwable);
               this.getServer().getScheduler().runTask(this, () -> {
                  if (this.runtime != null) {
                     this.runtime.messages().send(sender, "admin_reload_failed");
                  }

                  this.reloading = false;
               });
            }
         });
      } else {
         if (current != null) {
            current.messages().send(sender, "loading");
         }
      }
   }

   public PluginRuntime runtime() {
      return this.runtime;
   }

   public void onDisable() {
      this.shuttingDown = true;
      PluginRuntime current = this.runtime;
      this.runtime = null;
      if (current != null) {
         current.shutdown();
      }

      this.bootstrapExecutor.shutdownNow();
   }
}
