package dev.titanium.shaders.glsl;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class Lexer {
   private static final Set<String> PAIRS = Set.of("==", "!=", "<=", ">=", "&&", "||", "++", "--", "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<", ">>", "^^");

   private Lexer() {
   }

   static List<String> split(String text) {
      List<String> tokens = new ArrayList<>(text.length() / 3);
      int length = text.length();
      int i = 0;
      boolean lineStart = true;
      while (i < length) {
         char c = text.charAt(i);
         if (c == '\n') {
            lineStart = true;
            i++;
            continue;
         }
         if (c <= ' ') {
            i++;
            continue;
         }
         if (c == '#' && lineStart) {
            while (i < length && text.charAt(i) != '\n') {
               i++;
            }
            continue;
         }
         lineStart = false;
         int start = i;
         if (isWordStart(c)) {
            while (i < length && isWord(text.charAt(i))) {
               i++;
            }
         } else if (Character.isDigit(c) || c == '.' && i + 1 < length && Character.isDigit(text.charAt(i + 1))) {
            i = number(text, i);
         } else if (i + 1 < length && PAIRS.contains(text.substring(i, i + 2))) {
            i += 2;
            if (i < length && text.charAt(i) == '=' && (text.startsWith("<<", start) || text.startsWith(">>", start))) {
               i++;
            }
         } else {
            i++;
         }
         tokens.add(text.substring(start, i));
      }
      return tokens;
   }

   private static int number(String text, int start) {
      int length = text.length();
      int i = start;
      if (text.charAt(i) == '0' && i + 1 < length && (text.charAt(i + 1) == 'x' || text.charAt(i + 1) == 'X')) {
         i += 2;
         while (i < length && isWord(text.charAt(i))) {
            i++;
         }
         return i;
      }
      while (i < length) {
         char c = text.charAt(i);
         boolean exponent = (c == '+' || c == '-') && (text.charAt(i - 1) == 'e' || text.charAt(i - 1) == 'E');
         if (!Character.isDigit(c) && c != '.' && !exponent && "eEfFuUlL".indexOf(c) < 0) {
            break;
         }
         i++;
      }
      return i;
   }

   static boolean isWordStart(char c) {
      return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
   }

   private static boolean isWord(char c) {
      return isWordStart(c) || c >= '0' && c <= '9';
   }

   static boolean isName(String token) {
      return isWordStart(token.charAt(0));
   }

   static String join(List<String> tokens) {
      StringBuilder out = new StringBuilder(tokens.size() * 5);
      int column = 0;
      for (int i = 0; i < tokens.size(); i++) {
         String token = tokens.get(i);
         out.append(token);
         column += token.length() + 1;
         boolean end = token.equals("{") || token.equals("}") || token.equals(";");
         if (end || column > 160) {
            out.append('\n');
            column = 0;
         } else {
            out.append(' ');
         }
      }
      return out.append('\n').toString();
   }
}
