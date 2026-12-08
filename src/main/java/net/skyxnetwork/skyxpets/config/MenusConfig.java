package net.skyxnetwork.skyxpets.config;

public record MenusConfig(
   MenuSpec main,
   MenuSpec details,
   MenuSpec customize,
   MenuSpec settings,
   EntryMenuSpec colors,
   EntryMenuSpec variants,
   EntryMenuSpec accessories,
   PetEntryTemplates petEntry
) {
}
