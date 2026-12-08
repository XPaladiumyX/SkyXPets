package net.skyxnetwork.skyxpets.pet;

import java.util.function.Supplier;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.config.SoundSpec;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

public final class SoundService {
   private final Supplier<PluginConfig> config;
   private final DataService dataService;

   public SoundService(Supplier<PluginConfig> config, DataService dataService) {
      this.config = config;
      this.dataService = dataService;
   }

   public void playMenuClick(Player player) {
      this.play(player, this.config.get().sounds().menuClick(), false);
   }

   public void playOpen(Player player) {
      this.play(player, this.config.get().sounds().open(), false);
   }

   public void playError(Player player) {
      this.play(player, this.config.get().sounds().error(), false);
   }

   public void playFeed(Player player) {
      this.play(player, this.config.get().sounds().feed(), true);
   }

   public void playLevelUp(Player player) {
      this.play(player, this.config.get().sounds().levelUp(), true);
   }

   private void play(Player player, SoundSpec spec, boolean petSound) {
      PluginConfig current = this.config.get();
      if (current != null && current.sounds().enabled()) {
         if (petSound) {
            PlayerSession session = this.dataService.session(player);
            if (session != null && session.data() != null && (session.data().settings().hidden() || !session.data().settings().soundsEnabled())) {
               return;
            }
         }

         player.playSound(player.getLocation(), spec.sound(), SoundCategory.PLAYERS, spec.volume(), spec.pitch());
      }
   }
}
