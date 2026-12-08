package net.skyxnetwork.skyxpets.pet;

import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.PlayerData;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

public final class PetVisibility {
   private final SkyXPetsPlugin plugin;
   private final DataService dataService;
   private final CombatService combatService;

   public PetVisibility(SkyXPetsPlugin plugin, DataService dataService, CombatService combatService) {
      this.plugin = plugin;
      this.dataService = dataService;
      this.combatService = combatService;
   }

   public boolean shouldHide(Player owner) {
      PlayerSession session = this.dataService.session(owner);
      if (session != null && session.data() != null) {
         PlayerData data = session.data();
         return data.settings().hidden() || this.combatService.isActive(owner);
      } else {
         return this.combatService.isActive(owner);
      }
   }

   public void apply(Player owner, Entity entity) {
      if (entity.isValid()) {
         if (this.shouldHide(owner)) {
            owner.hideEntity(this.plugin, entity);
         } else {
            owner.showEntity(this.plugin, entity);
         }
      }
   }

   public void show(Player owner, Entity entity) {
      if (entity.isValid()) {
         owner.showEntity(this.plugin, entity);
      }
   }
}
