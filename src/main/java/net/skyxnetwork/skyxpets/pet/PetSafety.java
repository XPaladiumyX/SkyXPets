package net.skyxnetwork.skyxpets.pet;

import net.skyxnetwork.skyxpets.config.Movement;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public final class PetSafety {
   private static final double[] GROUND_OFFSETS = new double[]{0.0, 1.0, -1.0, 2.0, -2.0};
   private static final double[] FLYING_OFFSETS = new double[]{0.0, 1.0, -1.0, 2.0, -2.0};

   public Location followTarget(Player owner, PetDefinition definition, double behind, double side) {
      return this.followTarget(owner, definition, behind, side, definition.movement() == Movement.FLYING ? 2.0 : 0.0, null);
   }

   public Location followTarget(Player owner, PetDefinition definition, double behind, double side, double verticalOffset, Vector preferredDirection) {
      Location base = owner.getLocation();
      Vector direction = preferredDirection == null ? null : preferredDirection.clone();
      if (direction == null || direction.lengthSquared() < 1.0E-4) {
         direction = base.getDirection();
      }

      direction.setY(0);
      if (direction.lengthSquared() < 1.0E-4) {
         double yaw = Math.toRadians(base.getYaw());
         direction = new Vector(-Math.sin(yaw), 0.0, Math.cos(yaw));
      }

      direction.normalize();
      Vector right = new Vector(-direction.getZ(), 0.0, direction.getX());

      for (int sign : new int[]{1, -1}) {
         Location candidate = base.clone().subtract(direction.clone().multiply(behind)).add(right.clone().multiply(side * sign));
         candidate.add(0.0, verticalOffset, 0.0);
         Location safe = this.safeNear(candidate, definition.movement());
         if (safe != null) {
            return safe;
         }
      }

      Location fallback = base.clone().subtract(direction.clone().multiply(behind));
      fallback.add(0.0, verticalOffset, 0.0);
      return fallback;
   }

   public Location safeNear(Location base, Movement movement) {
      double[] offsets = movement == Movement.GROUND ? GROUND_OFFSETS : FLYING_OFFSETS;

      for (double offset : offsets) {
         Location candidate = base.clone().add(0.0, offset, 0.0);
         if (this.safe(candidate, movement)) {
            return candidate;
         }
      }

      return null;
   }

   public boolean safe(Location location, Movement movement) {
      World world = location.getWorld();
      if (world == null) {
         return false;
      } else {
         Block feet = location.getBlock();
         Block head = feet.getRelative(0, 1, 0);
         Block floor = feet.getRelative(0, -1, 0);
         if (!feet.isPassable() || !head.isPassable()) {
            return false;
         } else if (feet.isLiquid() || head.isLiquid()) {
            return false;
         } else {
            return this.isTrigger(feet.getType()) || this.isTrigger(floor.getType()) ? false : movement != Movement.GROUND || floor.getType().isSolid();
         }
      }
   }

   public boolean unsafeCurrent(Location location, Movement movement) {
      Block feet = location.getBlock();
      Block head = feet.getRelative(0, 1, 0);
      if (feet.getType() == Material.LAVA || head.getType() == Material.LAVA
         || feet.getType() == Material.FIRE || head.getType() == Material.FIRE) {
         return true;
      }

      // Slabs, stairs and short falls are valid movement. Only teleport when
      // the pet is actually trapped in a two-block solid area.
      return !feet.isPassable() && !head.isPassable();
   }

   public boolean isTrigger(Material material) {
      String name = material.name();
      return name.contains("PRESSURE_PLATE")
         || name.equals("TRIPWIRE")
         || name.equals("TRIPWIRE_HOOK")
         || name.equals("SCULK_SENSOR")
         || name.equals("CALIBRATED_SCULK_SENSOR");
   }
}
