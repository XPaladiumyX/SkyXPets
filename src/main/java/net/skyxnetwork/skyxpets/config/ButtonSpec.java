package net.skyxnetwork.skyxpets.config;

import java.util.List;
import org.bukkit.Material;

public record ButtonSpec(int slot, Material material, String name, List<String> lore) {
}
