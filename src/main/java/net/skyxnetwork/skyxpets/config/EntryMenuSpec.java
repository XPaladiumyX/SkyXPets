package net.skyxnetwork.skyxpets.config;

import java.util.List;
import org.bukkit.Material;

public record EntryMenuSpec(
   String title,
   int size,
   Material filler,
   List<Integer> entrySlots,
   String entryName,
   List<String> entryLore,
   List<String> selectedLore,
   List<String> lockedLore,
   ButtonSpec back
) {
}
