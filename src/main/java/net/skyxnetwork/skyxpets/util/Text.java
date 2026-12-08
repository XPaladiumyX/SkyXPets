package net.skyxnetwork.skyxpets.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class Text {
   private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

   private Text() {
   }

   public static Component mm(String input) {
      return MINI_MESSAGE.deserialize(input == null ? "" : input);
   }

   public static List<Component> mmList(List<String> input) {
      List<Component> output = new ArrayList<>(input.size());

      for (String line : input) {
         output.add(mm(line));
      }

      return output;
   }

   public static String plain(Component component) {
      return PlainTextComponentSerializer.plainText().serialize(component);
   }

   public static String apply(String template, Map<String, String> placeholders) {
      String result = template;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace("%" + entry.getKey() + "%", entry.getValue());
      }

      return result;
   }

   public static Component render(String template, Map<String, String> placeholders) {
      return mm(apply(template, placeholders));
   }

   public static List<Component> renderList(List<String> templates, Map<String, String> placeholders) {
      List<Component> output = new ArrayList<>(templates.size());

      for (String template : templates) {
         output.add(render(template, placeholders));
      }

      return output;
   }
}
