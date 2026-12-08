package net.skyxnetwork.skyxpets.naming;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class NameValidator {
   private static final Pattern LEGACY_FORMATTING = Pattern.compile("[&§][0-9A-Fa-fK-Ok-oRrXx]");
   private static final Pattern HEX_FORMATTING = Pattern.compile("&#[0-9A-Fa-f]{6}");
   private final int minLength;
   private final int maxLength;
   private final List<String> blockedWords;

   public NameValidator(int minLength, int maxLength, List<String> blockedWords) {
      this.minLength = minLength;
      this.maxLength = maxLength;
      this.blockedWords = blockedWords.stream().map(word -> word.toLowerCase(Locale.ROOT).trim()).filter(word -> !word.isEmpty()).toList();
   }

   public NameValidator.Result validate(String input) {
      String normalized = this.normalize(input);
      if (normalized.length() >= this.minLength && normalized.length() <= this.maxLength) {
         for (int i = 0; i < normalized.length(); i++) {
            char character = normalized.charAt(i);
            if (!Character.isLetterOrDigit(character) && character != ' ') {
               return new NameValidator.Result(NameValidator.Reason.CHARACTERS, normalized);
            }
         }

         String lower = normalized.toLowerCase(Locale.ROOT);

         for (String blocked : this.blockedWords) {
            if (lower.contains(blocked)) {
               return new NameValidator.Result(NameValidator.Reason.BLOCKED, normalized);
            }
         }

         return new NameValidator.Result(NameValidator.Reason.VALID, normalized);
      } else {
         return new NameValidator.Result(NameValidator.Reason.LENGTH, normalized);
      }
   }

   public String normalize(String input) {
      if (input == null) {
         return "";
      }

      String stripped;
      try {
         stripped = MiniMessage.miniMessage().stripTags(input);
      } catch (RuntimeException exception) {
         stripped = input;
      }

      stripped = HEX_FORMATTING.matcher(stripped).replaceAll("");
      stripped = LEGACY_FORMATTING.matcher(stripped).replaceAll("");
      stripped = stripped.replace('§', ' ').replace('&', ' ');
      StringBuilder builder = new StringBuilder(stripped.length());
      boolean previousSpace = false;

      for (int i = 0; i < stripped.length(); i++) {
         char character = stripped.charAt(i);
         if (!Character.isISOControl(character)) {
            if (character == ' ') {
               if (!previousSpace && !builder.isEmpty()) {
                  builder.append(' ');
               }

               previousSpace = true;
            } else {
               builder.append(character);
               previousSpace = false;
            }
         }
      }

      while (!builder.isEmpty() && builder.charAt(builder.length() - 1) == ' ') {
         builder.setLength(builder.length() - 1);
      }

      return builder.toString();
   }

   public enum Reason {
      VALID,
      LENGTH,
      CHARACTERS,
      BLOCKED;
   }

   public record Result(NameValidator.Reason reason, String normalized) {
      public boolean valid() {
         return this.reason == NameValidator.Reason.VALID;
      }
   }
}
