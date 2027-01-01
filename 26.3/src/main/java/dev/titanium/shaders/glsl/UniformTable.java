package dev.titanium.shaders.glsl;

import java.util.LinkedHashMap;
import java.util.Map;

public final class UniformTable {
   public static final String BLOCK = "TitaniumPack";
   private static final Map<String, Integer> COMPONENTS = Map.ofEntries(
      Map.entry("float", 1), Map.entry("int", 1), Map.entry("uint", 1), Map.entry("bool", 1), Map.entry("vec2", 2), Map.entry("ivec2", 2),
      Map.entry("bvec2", 2), Map.entry("uvec2", 2), Map.entry("vec3", 3), Map.entry("ivec3", 3), Map.entry("bvec3", 3), Map.entry("uvec3", 3),
      Map.entry("vec4", 4), Map.entry("ivec4", 4), Map.entry("bvec4", 4), Map.entry("uvec4", 4)
   );
   private final Map<String, Entry> entries = new LinkedHashMap<>();
   private int size;

   public int add(String name, String type) {
      Entry known = this.entries.get(name);
      if (known != null) {
         return known.offset;
      }
      int offset = align(this.size, alignment(type));
      this.entries.put(name, new Entry(type, offset));
      this.size = offset + bytes(type);
      return offset;
   }

   private static int alignment(String type) {
      Integer components = COMPONENTS.get(type);
      return components == null ? 16 : components == 1 ? 4 : components == 2 ? 8 : 16;
   }

   private static int bytes(String type) {
      return switch (type) {
         case "mat3" -> 48;
         case "mat4" -> 64;
         default -> COMPONENTS.get(type) * 4;
      };
   }

   private static int align(int value, int alignment) {
      return value + alignment - 1 & -alignment;
   }

   public int offset(String name) {
      return this.entries.get(name).offset;
   }

   public String type(String name) {
      Entry entry = this.entries.get(name);
      return entry == null ? null : entry.type;
   }

   public int size() {
      return align(this.size, 16);
   }

   String declare(Map<String, String> wanted) {
      StringBuilder block = new StringBuilder("layout(std140) uniform ").append(BLOCK).append(" {\n");
      StringBuilder extra = new StringBuilder();
      this.entries.forEach((name, entry) -> {
         String type = wanted.get(name);
         boolean same = entry.type.equals(type) || type == null && name.startsWith("titanium_");
         block.append(entry.type.startsWith("b") ? entry.type.replace("bvec", "ivec").replace("bool", "int") : entry.type).append(' ')
            .append(same && !entry.type.startsWith("b") ? name : "titanium_u_" + name).append(";\n");
         if (type != null && (!same || entry.type.startsWith("b"))) {
            extra.append(convert(name, entry.type, type));
         }
      });
      wanted.forEach((name, type) -> {
         if (!this.entries.containsKey(name)) {
            extra.append(new Variable(name, type.replaceAll("\\[.*", ""), type.replaceAll("^\\w+", ""), "", -1).global());
         }
      });
      return block.append("};\n").append(extra).toString();
   }

   private static String convert(String name, String from, String to) {
      Integer have = COMPONENTS.get(from), want = COMPONENTS.get(to);
      if (have == null || want == null) {
         return new Variable(name, to.replaceAll("\\[.*", ""), to.replaceAll("^\\w+", ""), "", -1).global();
      }
      StringBuilder value = new StringBuilder(to).append("(titanium_u_").append(name);
      for (int i = have; i < want && have > 1; i++) {
         value.append(", 0");
      }
      return to + " " + name + " = " + value + ");\n";
   }

   private record Entry(String type, int offset) {
   }
}
