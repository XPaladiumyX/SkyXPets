package net.skyxnetwork.skyxpets.config;

import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;

public record AccessoryOption(String id, String displayName, Material material, EquipmentSlot slot, int unlockLevel) {
}
