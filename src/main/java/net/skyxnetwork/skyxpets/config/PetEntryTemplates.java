package net.skyxnetwork.skyxpets.config;

import java.util.List;

public record PetEntryTemplates(String ownedName, List<String> ownedLore, String lockedName, List<String> lockedLore) {
}
