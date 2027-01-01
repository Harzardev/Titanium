package dev.titanium.shaders;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleSupplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Expression {
   private static final Pattern TOKEN = Pattern.compile("\\s*(\\d*\\.\\d+(?:[eE][-+]?\\d+)?|\\d+\\.?|[A-Za-z_][\\w]*(?:\\.[A-Za-z0-9_]+)*|&&|\\|\\||==|!=|<=|>=|.)");
   private static final double[] ZERO = {0.0};
   private final List<String> tokens = new ArrayList<>();
   private final Function<String, double[]> lookup;
   private int next;

   private Expression(String text, Function<String, double[]> lookup) {
      this.lookup = lookup;
      Matcher matcher = TOKEN.matcher(text);
      while (matcher.find()) {
         if (!matcher.group(1).isBlank()) {
            this.tokens.add(matcher.group(1));
         }
      }
   }

   public static Node parse(String text, Function<String, double[]> lookup) {
      Expression parser = new Expression(text, lookup);
      Node node = parser.or();
      if (parser.next < parser.tokens.size()) {
         throw new IllegalArgumentException("Unexpected " + parser.peek() + " in " + text);
      }
      return node;
   }

   private String peek() {
      return this.next < this.tokens.size() ? this.tokens.get(this.next) : "";
   }

   private boolean take(String token) {
      if (this.peek().equals(token)) {
         this.next++;
         return true;
      }
      return false;
   }

   private Node or() {
      Node node = this.and();
      while (this.take("||")) {
         Node left = node, right = this.and();
         node = scalar(() -> left.number() != 0.0 || right.number() != 0.0 ? 1.0 : 0.0);
      }
      return node;
   }

   private Node and() {
      Node node = this.compare();
      while (this.take("&&")) {
         Node left = node, right = this.compare();
         node = scalar(() -> left.number() != 0.0 && right.number() != 0.0 ? 1.0 : 0.0);
      }
      return node;
   }

   private Node compare() {
      Node left = this.sum();
      String token = this.peek();
      if (!List.of("==", "!=", "<=", ">=", "<", ">").contains(token)) {
         return left;
      }
      this.next++;
      Node right = this.sum();
      return scalar(() -> {
         double a = left.number(), b = right.number();
         boolean result = switch (token) {
            case "==" -> a == b;
            case "!=" -> a != b;
            case "<=" -> a <= b;
            case ">=" -> a >= b;
            case "<" -> a < b;
            default -> a > b;
         };
         return result ? 1.0 : 0.0;
      });
   }

   private Node sum() {
      Node node = this.product();
      while (true) {
         Node left = node;
         if (this.take("+")) {
            Node right = this.product();
            node = () -> combine(left.value(), right.value(), Double::sum);
         } else if (this.take("-")) {
            Node right = this.product();
            node = () -> combine(left.value(), right.value(), (a, b) -> a - b);
         } else {
            return node;
         }
      }
   }

   private Node product() {
      Node node = this.unary();
      while (true) {
         Node left = node;
         if (this.take("*")) {
            Node right = this.unary();
            node = () -> combine(left.value(), right.value(), (a, b) -> a * b);
         } else if (this.take("/")) {
            Node right = this.unary();
            node = () -> combine(left.value(), right.value(), (a, b) -> b == 0.0 ? 0.0 : a / b);
         } else if (this.take("%")) {
            Node right = this.unary();
            node = () -> combine(left.value(), right.value(), (a, b) -> b == 0.0 ? 0.0 : a % b);
         } else {
            return node;
         }
      }
   }

   private Node unary() {
      if (this.take("-")) {
         Node node = this.unary();
         return () -> combine(ZERO, node.value(), (a, b) -> a - b);
      }
      if (this.take("+")) {
         return this.unary();
      }
      if (this.take("!")) {
         Node node = this.unary();
         return scalar(() -> node.number() == 0.0 ? 1.0 : 0.0);
      }
      if (this.take("(")) {
         Node node = this.or();
         this.expect(")");
         return node;
      }
      String token = this.peek();
      if (token.isEmpty()) {
         throw new IllegalArgumentException("The expression ends too early");
      }
      this.next++;
      if (Character.isDigit(token.charAt(0)) || token.charAt(0) == '.') {
         double[] value = {Double.parseDouble(token)};
         return () -> value;
      }
      if (this.take("(")) {
         List<Node> arguments = new ArrayList<>();
         if (!this.take(")")) {
            do {
               arguments.add(this.or());
            } while (this.take(","));
            this.expect(")");
         }
         return call(token, arguments);
      }
      return this.variable(token);
   }

   private void expect(String token) {
      if (!this.take(token)) {
         throw new IllegalArgumentException("Expected " + token + " before " + this.peek());
      }
   }

   private Node variable(String name) {
      switch (name) {
         case "true" -> {
            return scalar(() -> 1.0);
         }
         case "false" -> {
            return scalar(() -> 0.0);
         }
         case "pi" -> {
            return scalar(() -> Math.PI);
         }
         default -> {
         }
      }
      double[] whole = this.lookup.apply(name);
      if (whole != null) {
         return () -> whole;
      }
      int dot = name.lastIndexOf('.');
      if (dot > 0) {
         double[] vector = this.lookup.apply(name.substring(0, dot));
         int component = component(name.substring(dot + 1));
         if (vector != null && component >= 0) {
            return scalar(() -> component < vector.length ? vector[component] : 0.0);
         }
      }
      throw new IllegalArgumentException("Unknown value " + name);
   }

   private static int component(String name) {
      return switch (name) {
         case "x", "r", "0" -> 0;
         case "y", "g", "1" -> 1;
         case "z", "b", "2" -> 2;
         case "w", "a", "3" -> 3;
         default -> -1;
      };
   }

   private static double[] combine(double[] a, double[] b, DoubleBinaryOperator operator) {
      double[] result = new double[Math.max(a.length, b.length)];
      for (int i = 0; i < result.length; i++) {
         result[i] = operator.applyAsDouble(a.length == 1 ? a[0] : a[i], b.length == 1 ? b[0] : b[i]);
      }
      return result;
   }

   private static Node scalar(DoubleSupplier supplier) {
      return () -> new double[]{supplier.getAsDouble()};
   }

   private static Node each(Node node, DoubleUnaryOperator operator) {
      return () -> Arrays.stream(node.value()).map(operator).toArray();
   }

   private static Node call(String name, List<Node> a) {
      switch (name) {
         case "sin":
            return each(a.getFirst(), Math::sin);
         case "cos":
            return each(a.getFirst(), Math::cos);
         case "tan":
            return each(a.getFirst(), Math::tan);
         case "asin":
            return each(a.getFirst(), Math::asin);
         case "acos":
            return each(a.getFirst(), Math::acos);
         case "atan":
            return a.size() > 1 ? scalar(() -> Math.atan2(a.get(0).number(), a.get(1).number())) : each(a.getFirst(), Math::atan);
         case "atan2":
            return scalar(() -> Math.atan2(a.get(0).number(), a.get(1).number()));
         case "torad":
            return each(a.getFirst(), Math::toRadians);
         case "todeg":
            return each(a.getFirst(), Math::toDegrees);
         case "abs":
            return each(a.getFirst(), Math::abs);
         case "floor":
            return each(a.getFirst(), Math::floor);
         case "ceil":
            return each(a.getFirst(), Math::ceil);
         case "round":
            return each(a.getFirst(), Math::rint);
         case "frac", "fract":
            return each(a.getFirst(), x -> x - Math.floor(x));
         case "exp":
            return each(a.getFirst(), Math::exp);
         case "exp2":
            return each(a.getFirst(), x -> Math.pow(2.0, x));
         case "exp10":
            return each(a.getFirst(), x -> Math.pow(10.0, x));
         case "log":
            return a.size() > 1 ? scalar(() -> Math.log(a.get(1).number()) / Math.log(a.get(0).number())) : each(a.getFirst(), Math::log);
         case "log2":
            return each(a.getFirst(), x -> Math.log(x) / Math.log(2.0));
         case "log10":
            return each(a.getFirst(), Math::log10);
         case "sqrt":
            return each(a.getFirst(), x -> Math.sqrt(Math.max(0.0, x)));
         case "signum", "sign":
            return each(a.getFirst(), Math::signum);
         case "random":
            return scalar(Math::random);
         case "pow":
            return () -> combine(a.get(0).value(), a.get(1).value(), Math::pow);
         case "fmod":
            return () -> combine(a.get(0).value(), a.get(1).value(), (x, y) -> y == 0.0 ? 0.0 : x - y * Math.floor(x / y));
         case "min":
            return () -> a.stream().map(Node::value).reduce((x, y) -> combine(x, y, Math::min)).orElse(ZERO);
         case "max":
            return () -> a.stream().map(Node::value).reduce((x, y) -> combine(x, y, Math::max)).orElse(ZERO);
         case "clamp":
            return () -> combine(combine(a.get(0).value(), a.get(1).value(), Math::max), a.get(2).value(), Math::min);
         case "mix":
            return () -> {
               double t = a.get(2).number();
               return combine(a.get(0).value(), a.get(1).value(), (x, y) -> x + (y - x) * t);
            };
         case "between":
            return scalar(() -> a.get(0).number() >= a.get(1).number() && a.get(0).number() <= a.get(2).number() ? 1.0 : 0.0);
         case "equals":
            return scalar(() -> Math.abs(a.get(0).number() - a.get(1).number()) <= a.get(2).number() ? 1.0 : 0.0);
         case "in":
            return scalar(() -> a.stream().skip(1).anyMatch(node -> node.number() == a.getFirst().number()) ? 1.0 : 0.0);
         case "if":
            return () -> {
               for (int i = 0; i + 1 < a.size(); i += 2) {
                  if (a.get(i).number() != 0.0) {
                     return a.get(i + 1).value();
                  }
               }
               return a.getLast().value();
            };
         case "vec2", "vec3", "vec4":
            return () -> a.stream().flatMapToDouble(node -> Arrays.stream(node.value())).toArray();
         case "smooth":
            return smooth(a);
         default:
            throw new IllegalArgumentException("Unknown function " + name);
      }
   }

   private static Node smooth(List<Node> a) {
      int shift = a.size() == 2 || a.size() == 4 ? 1 : 0;
      Node target = a.get(shift);
      Node up = a.size() > shift + 1 ? a.get(shift + 1) : null, down = a.size() > shift + 2 ? a.get(shift + 2) : up;
      double[] state = {Double.NaN, 0.0};
      return scalar(() -> {
         double wanted = target.number();
         double now = System.nanoTime() * 1.0E-9;
         if (Double.isNaN(state[0])) {
            state[0] = wanted;
         } else {
            Node fade = wanted > state[0] ? up : down;
            double seconds = fade == null ? 1.0 : fade.number();
            state[0] = seconds <= 0.0 ? wanted : state[0] + (wanted - state[0]) * (1.0 - Math.exp(-4.0 * (now - state[1]) / seconds));
         }
         state[1] = now;
         return state[0];
      });
   }

   @FunctionalInterface
   public interface Node {
      double[] value();

      default double number() {
         return this.value()[0];
      }
   }
}
