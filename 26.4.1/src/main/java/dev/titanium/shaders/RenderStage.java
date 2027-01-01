package dev.titanium.shaders;

import java.util.Map;

public enum RenderStage {
   NONE,
   SKY,
   SUNSET,
   CUSTOM_SKY,
   SUN,
   MOON,
   STARS,
   VOID,
   TERRAIN_SOLID,
   TERRAIN_CUTOUT_MIPPED,
   TERRAIN_CUTOUT,
   ENTITIES,
   BLOCK_ENTITIES,
   DESTROY,
   OUTLINE,
   DEBUG,
   HAND_SOLID,
   TERRAIN_TRANSLUCENT,
   TRIPWIRE,
   PARTICLES,
   CLOUDS,
   RAIN_SNOW,
   WORLD_BORDER,
   HAND_TRANSLUCENT;

   public static void define(Map<String, String> macros) {
      for (RenderStage stage : values()) {
         macros.put("MC_RENDER_STAGE_" + stage.name(), Integer.toString(stage.ordinal()));
      }
   }
}
