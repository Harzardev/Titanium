package dev.titanium.shaders.glsl;

import java.util.Set;

public record Variable(String name, String type, String array, String qualifier, int location) {
   private static final Set<String> INTEGERS = Set.of("int", "uint", "ivec2", "ivec3", "ivec4", "uvec2", "uvec3", "uvec4");
   private static final int UNKNOWN_LENGTH = 4;

   public int locations() {
      int size = switch (this.type) {
         case "mat2", "mat2x3", "mat2x4" -> 2;
         case "mat3", "mat3x2", "mat3x4" -> 3;
         case "mat4", "mat4x2", "mat4x3" -> 4;
         default -> 1;
      };
      return size * this.length();
   }

   private int length() {
      if (this.array.isEmpty()) {
         return 1;
      }
      try {
         return Integer.parseInt(this.array.replaceAll("\\D", ""));
      } catch (NumberFormatException e) {
         return UNKNOWN_LENGTH;
      }
   }

   String declare(String storage, int at) {
      String mode = this.qualifier.isEmpty() && INTEGERS.contains(this.type) ? "flat" : this.qualifier;
      return "layout(location = " + at + ") " + (mode.isEmpty() ? "" : mode + " ") + storage + " " + this.type + " " + this.name + this.array + ";\n";
   }

   String global() {
      return this.array.isEmpty() ? this.type + " " + this.name + " = " + this.type + "(0);\n" : this.type + " " + this.name + this.array + ";\n";
   }
}
