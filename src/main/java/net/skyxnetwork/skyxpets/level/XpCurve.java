package net.skyxnetwork.skyxpets.level;

import java.util.Locale;
import net.skyxnetwork.skyxpets.util.ConfigException;

public final class XpCurve {
   private final int maxLevel;
   private final String formula;
   private final int[] requirements;

   public XpCurve(String formula, int maxLevel) {
      if (maxLevel < 2) {
         throw new ConfigException("leveling.max-level must be at least 2");
      }

      this.maxLevel = maxLevel;
      this.formula = formula;
      XpCurve.Expression expression = new XpCurve.Parser(formula).parse();
      this.requirements = new int[maxLevel];

      for (int level = 1; level < maxLevel; level++) {
         double value = expression.evaluate(level);
         if (!Double.isFinite(value) || value < 1.0 || value > 1.0E7) {
            throw new ConfigException("XP formula produced an invalid value for level " + level + ": " + value);
         }

         this.requirements[level] = (int)Math.ceil(value);
      }
   }

   public int maxLevel() {
      return this.maxLevel;
   }

   public String formula() {
      return this.formula;
   }

   public int requiredFor(int level) {
      return level >= this.maxLevel ? 0 : this.requirements[Math.max(1, level)];
   }

   private interface Expression {
      double evaluate(double var1);
   }

   private static final class Parser {
      private final String input;
      private int index;

      private Parser(String input) {
         if (input != null && !input.isBlank()) {
            this.input = input.toLowerCase(Locale.ROOT);
         } else {
            throw new ConfigException("leveling.formula is empty");
         }
      }

      private XpCurve.Expression parse() {
         XpCurve.Expression expression = this.expression();
         this.skipWhitespace();
         if (this.index != this.input.length()) {
            throw new ConfigException("Unexpected character in XP formula at position " + this.index);
         } else {
            return expression;
         }
      }

      private XpCurve.Expression expression() {
         XpCurve.Expression left = this.term();

         while (true) {
            this.skipWhitespace();
            if (this.take('+')) {
               XpCurve.Expression a = left;
               XpCurve.Expression b = this.term();
               left = level -> a.evaluate(level) + b.evaluate(level);
            } else {
               if (!this.take('-')) {
                  return left;
               }

               XpCurve.Expression a = left;
               XpCurve.Expression b = this.term();
               left = level -> a.evaluate(level) - b.evaluate(level);
            }
         }
      }

      private XpCurve.Expression term() {
         XpCurve.Expression left = this.factor();

         while (true) {
            this.skipWhitespace();
            if (this.take('*')) {
               XpCurve.Expression a = left;
               XpCurve.Expression b = this.factor();
               left = level -> a.evaluate(level) * b.evaluate(level);
            } else {
               if (!this.take('/')) {
                  return left;
               }

               XpCurve.Expression a = left;
               XpCurve.Expression b = this.factor();
               left = level -> a.evaluate(level) / b.evaluate(level);
            }
         }
      }

      private XpCurve.Expression factor() {
         this.skipWhitespace();
         if (this.take('(')) {
            XpCurve.Expression inner = this.expression();
            this.skipWhitespace();
            if (!this.take(')')) {
               throw new ConfigException("Missing closing parenthesis in XP formula");
            } else {
               return inner;
            }
         } else if (this.index < this.input.length() && Character.isDigit(this.input.charAt(this.index))) {
            int start = this.index;

            while (this.index < this.input.length() && (Character.isDigit(this.input.charAt(this.index)) || this.input.charAt(this.index) == '.')) {
               this.index++;
            }

            double value;
            try {
               value = Double.parseDouble(this.input.substring(start, this.index));
            } catch (NumberFormatException exception) {
               throw new ConfigException("Invalid number in XP formula", exception);
            }

            return level -> value;
         } else if (this.input.startsWith("level", this.index)) {
            this.index += 5;
            return level -> level;
         } else {
            throw new ConfigException("Invalid XP formula near position " + this.index);
         }
      }

      private boolean take(char expected) {
         if (this.index < this.input.length() && this.input.charAt(this.index) == expected) {
            this.index++;
            return true;
         } else {
            return false;
         }
      }

      private void skipWhitespace() {
         while (this.index < this.input.length() && Character.isWhitespace(this.input.charAt(this.index))) {
            this.index++;
         }
      }
   }
}
