package net.skyxnetwork.skyxpets.config;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class PetRegistry {
   private final Map<String, PetDefinition> byId;
   private final List<PetDefinition> ordered;

   public PetRegistry(Map<String, PetDefinition> byId, List<PetDefinition> ordered) {
      this.byId = Map.copyOf(byId);
      this.ordered = List.copyOf(ordered);
   }

   public PetDefinition get(String id) {
      return this.byId.get(id);
   }

   public Collection<PetDefinition> all() {
      return this.ordered;
   }

   public List<PetDefinition> ordered() {
      return this.ordered;
   }

   public Map<String, PetDefinition> byId() {
      return Collections.unmodifiableMap(this.byId);
   }

   public boolean contains(String id) {
      return this.byId.containsKey(id);
   }
}
