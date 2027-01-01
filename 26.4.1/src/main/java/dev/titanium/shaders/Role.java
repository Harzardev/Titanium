package dev.titanium.shaders;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.titanium.far.FarPipelines;
import java.util.Set;

public record Role(String program, RenderStage stage, boolean hidden) {
   private static final Role NOTHING = new Role(null, RenderStage.NONE, true);
   private static final Role ORIGINAL = new Role(null, RenderStage.NONE, false);

   private static Role of(String program, RenderStage stage) {
      return new Role(program, stage, false);
   }

   public static boolean isBlended(RenderPipeline pipeline) {
      ColorTargetState state = pipeline.getColorTargetStates().isEmpty() ? null : pipeline.getColorTargetStates().getFirst();
      return state != null && state.blendFunction().isPresent();
   }

   public static Role find(RenderPipeline pipeline, Phase phase, boolean blobShadows, boolean packSky) {
      String shader = pipeline.getShaders().get(ShaderType.VERTEX).getPath();
      String location = pipeline.getLocation().getPath();
      Set<String> flags = pipeline.getShaderDefines().flags();
      boolean blended = isBlended(pipeline);
      if (phase == Phase.SHADOW) {
         return switch (shader) {
            case "core/terrain" -> of(blended ? "shadow_water" : "shadow_solid", blended ? RenderStage.TERRAIN_TRANSLUCENT : RenderStage.TERRAIN_SOLID);
            case "core/entity", "core/item" -> of("shadow_entities", RenderStage.ENTITIES);
            case "core/block" -> of("shadow_block", RenderStage.BLOCK_ENTITIES);
            default -> NOTHING;
         };
      }
      if (phase == Phase.HAND) {
         return switch (shader) {
            case "core/entity", "core/item", "core/block" -> of(blended ? "gbuffers_hand_water" : "gbuffers_hand", blended ? RenderStage.HAND_TRANSLUCENT : RenderStage.HAND_SOLID);
            case "core/glint" -> of("gbuffers_armor_glint", RenderStage.HAND_SOLID);
            default -> ORIGINAL;
         };
      }
      return switch (shader) {
         case "core/terrain" -> blended ? of("gbuffers_water", RenderStage.TERRAIN_TRANSLUCENT)
            : pipeline.getShaderDefines().values().containsKey("ALPHA_CUTOUT") ? of("gbuffers_terrain_cutout", RenderStage.TERRAIN_CUTOUT)
            : of("gbuffers_terrain_solid", RenderStage.TERRAIN_SOLID);
         case FarPipelines.SHADER -> blended ? of("gbuffers_water", RenderStage.TERRAIN_TRANSLUCENT) : of("gbuffers_terrain_solid", RenderStage.TERRAIN_SOLID);
         case "core/entity" -> flags.contains("EMISSIVE") ? of("gbuffers_spidereyes", RenderStage.ENTITIES)
            : of(blended ? "gbuffers_entities_translucent" : "gbuffers_entities", RenderStage.ENTITIES);
         case "core/item" -> of(blended ? "gbuffers_entities_translucent" : "gbuffers_entities", RenderStage.ENTITIES);
         case "core/block" -> of("gbuffers_block", RenderStage.BLOCK_ENTITIES);
         case "core/particle" -> location.contains("weather") ? of("gbuffers_weather", RenderStage.RAIN_SNOW)
            : of(blended ? "gbuffers_particles_translucent" : "gbuffers_particles", RenderStage.PARTICLES);
         case "core/rendertype_lines" -> of("gbuffers_line", RenderStage.OUTLINE);
         case "core/clouds" -> of("gbuffers_clouds", RenderStage.CLOUDS);
         case "core/sky" -> of("gbuffers_skybasic", RenderStage.SKY);
         case "core/sky_occluder" -> packSky ? NOTHING : ORIGINAL;
         case "core/stars" -> of("gbuffers_skybasic", RenderStage.STARS);
         case "core/rendertype_crumbling" -> of("gbuffers_damagedblock", RenderStage.DESTROY);
         case "core/rendertype_beacon_beam" -> of("gbuffers_beaconbeam", RenderStage.BLOCK_ENTITIES);
         case "core/rendertype_lightning" -> of("gbuffers_lightning", RenderStage.ENTITIES);
         case "core/rendertype_leash" -> of("gbuffers_basic", RenderStage.ENTITIES);
         case "core/world_border" -> of("gbuffers_textured", RenderStage.WORLD_BORDER);
         case "core/glint" -> of("gbuffers_armor_glint", RenderStage.ENTITIES);
         case "core/text" -> flags.contains("IS_GRAYSCALE") ? ORIGINAL : of("gbuffers_textured_lit", RenderStage.ENTITIES);
         case "core/rendertype_entity_shadow" -> blobShadows ? ORIGINAL : NOTHING;
         default -> location.contains("sunrise") ? of("gbuffers_skybasic", RenderStage.SUNSET) : location.contains("celestial") ? of("gbuffers_skytextured", RenderStage.SUN)
            : location.contains("end_sky") ? of("gbuffers_skytextured", RenderStage.CUSTOM_SKY)
            : shader.equals("core/position_color") || shader.equals("core/debug_point") ? of("gbuffers_basic", RenderStage.DEBUG) : ORIGINAL;
      };
   }
}
