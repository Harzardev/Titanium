package dev.titanium.shaders;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Conditions {
   private static final Pattern DIRECTIVE = Pattern.compile("\\s*#\\s*(ifdef|ifndef|if|elif|else|endif|define|undef)\\b\\s*(.*)");
   private static final Pattern TOKEN = Pattern.compile("\\s*(\\d+(?:\\.\\d+)?|[A-Za-z_]\\w*|&&|\\|\\||==|!=|<=|>=|<<|>>|.)");
   private static final int DEEPEST_MACRO = 16;
   private final Map<String, String> macros;
   private String[] tokens;
   private int next;

   public Conditions(Map<String, String> macros) {
      this.macros = new HashMap<>(macros);
   }

   public String filter(String text) {
      StringBuilder out = new StringBuilder(text.length());
      Deque<boolean[]> stack = new ArrayDeque<>();
      for (String line : text.split("\n", -1)) {
         Matcher matcher = DIRECTIVE.matcher(line);
         boolean active = stack.isEmpty() || stack.peek()[0];
         if (!matcher.matches()) {
            if (active) {
               out.append(line);
            }
            out.append('\n');
            continue;
         }
         out.append('\n');
         String rest = matcher.group(2).trim();
         switch (matcher.group(1)) {
            case "ifdef" -> this.push(stack, active, this.macros.containsKey(word(rest)));
            case "ifndef" -> this.push(stack, active, !this.macros.containsKey(word(rest)));
            case "if" -> this.push(stack, active, active && this.test(rest));
            case "elif" -> {
               if (!stack.isEmpty()) {
                  boolean[] state = stack.peek();
                  state[0] = state[2] && !state[1] && this.test(rest);
                  state[1] |= state[0];
               }
            }
            case "else" -> {
               if (!stack.isEmpty()) {
                  boolean[] state = stack.peek();
                  state[0] = state[2] && !state[1];
                  state[1] = true;
               }
            }
            case "endif" -> stack.poll();
            case "define" -> {
               if (active) {
                  String name = word(rest);
                  this.macros.put(name, rest.substring(name.length()).trim());
               }
            }
            default -> {
               if (active) {
                  this.macros.remove(word(rest));
               }
            }
         }
      }
      return out.toString();
   }

   private void push(Deque<boolean[]> stack, boolean outer, boolean condition) {
      stack.push(new boolean[]{outer && condition, condition, outer});
   }

   private static String word(String text) {
      int end = 0;
      while (end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_')) {
         end++;
      }
      return text.substring(0, end);
   }

   public boolean test(String expression) {
      int comment = expression.indexOf("//");
      Matcher matcher = TOKEN.matcher(comment < 0 ? expression : expression.substring(0, comment));
      this.tokens = matcher.results().map(result -> result.group(1)).filter(token -> !token.isBlank()).toArray(String[]::new);
      this.next = 0;
      return this.or() != 0.0;
   }

   private String peek() {
      return this.next < this.tokens.length ? this.tokens[this.next] : "";
   }

   private boolean take(String token) {
      if (this.peek().equals(token)) {
         this.next++;
         return true;
      }
      return false;
   }

   private double or() {
      double value = this.and();
      while (this.take("||")) {
         double other = this.and();
         value = value != 0.0 || other != 0.0 ? 1.0 : 0.0;
      }
      return value;
   }

   private double and() {
      double value = this.compare();
      while (this.take("&&")) {
         double other = this.compare();
         value = value != 0.0 && other != 0.0 ? 1.0 : 0.0;
      }
      return value;
   }

   private double compare() {
      double value = this.sum();
      while (true) {
         boolean result;
         if (this.take("==")) {
            result = value == this.sum();
         } else if (this.take("!=")) {
            result = value != this.sum();
         } else if (this.take("<=")) {
            result = value <= this.sum();
         } else if (this.take(">=")) {
            result = value >= this.sum();
         } else if (this.take("<")) {
            result = value < this.sum();
         } else if (this.take(">")) {
            result = value > this.sum();
         } else {
            return value;
         }
         value = result ? 1.0 : 0.0;
      }
   }

   private double sum() {
      double value = this.product();
      while (true) {
         if (this.take("+")) {
            value += this.product();
         } else if (this.take("-")) {
            value -= this.product();
         } else {
            return value;
         }
      }
   }

   private double product() {
      double value = this.unary();
      while (true) {
         if (this.take("*")) {
            value *= this.unary();
         } else if (this.take("/")) {
            double divisor = this.unary();
            value = divisor == 0.0 ? 0.0 : value / divisor;
         } else if (this.take("%")) {
            double divisor = this.unary();
            value = divisor == 0.0 ? 0.0 : value % divisor;
         } else {
            return value;
         }
      }
   }

   private double unary() {
      if (this.take("!")) {
         return this.unary() == 0.0 ? 1.0 : 0.0;
      }
      if (this.take("-")) {
         return -this.unary();
      }
      if (this.take("+")) {
         return this.unary();
      }
      if (this.take("(")) {
         double value = this.or();
         this.take(")");
         return value;
      }
      String token = this.peek();
      this.next++;
      if (token.isEmpty()) {
         return 0.0;
      }
      if (token.equals("defined")) {
         boolean bracket = this.take("(");
         boolean known = this.macros.containsKey(this.peek());
         this.next++;
         if (bracket) {
            this.take(")");
         }
         return known ? 1.0 : 0.0;
      }
      return this.number(token, 0);
   }

   private double number(String token, int depth) {
      if (Character.isDigit(token.charAt(0)) || token.charAt(0) == '.' || token.charAt(0) == '-') {
         try {
            return Double.parseDouble(token);
         } catch (NumberFormatException e) {
            return 0.0;
         }
      }
      if (token.equals("true")) {
         return 1.0;
      }
      String value = this.macros.get(token);
      if (value == null || depth == DEEPEST_MACRO) {
         return 0.0;
      }
      return value.isBlank() ? 1.0 : this.number(value.trim(), depth + 1);
   }
}
