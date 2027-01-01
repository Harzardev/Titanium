package dev.titanium.shaders.glsl;

import java.util.Map;

public final class Samplers {
   public static final String ALBEDO = "Sampler0";
   public static final String LIGHTMAP = "Sampler2";
   public static final String COMPARED = "_compared";
   private static final Map<String, String> ALIASES = Map.ofEntries(
      Map.entry("gcolor", "colortex0"), Map.entry("gdepth", "colortex1"), Map.entry("gnormal", "colortex2"), Map.entry("composite", "colortex3"),
      Map.entry("gaux1", "colortex4"), Map.entry("gaux2", "colortex5"), Map.entry("gaux3", "colortex6"), Map.entry("gaux4", "colortex7"),
      Map.entry("gdepthtex", "depthtex0"), Map.entry("watershadow", "shadowtex0"), Map.entry("shadowcolor", "shadowcolor0"),
      Map.entry("shadowtex0HW", "shadowtex0"), Map.entry("shadowtex1HW", "shadowtex1"), Map.entry("lightmap", LIGHTMAP)
   );

   private Samplers() {
   }

   public static String buffer(String name) {
      return ALIASES.getOrDefault(name, name);
   }

   static String canonical(String name, String type, boolean world, boolean waterShadow) {
      String result = switch (name) {
         case "tex", "texture", "gtexture" -> world ? ALBEDO : "colortex0";
         case "shadow" -> waterShadow ? "shadowtex1" : "shadowtex0";
         default -> ALIASES.getOrDefault(name, name);
      };
      return type.endsWith("Shadow") ? result + COMPARED : result;
   }
}
