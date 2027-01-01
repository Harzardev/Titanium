package dev.titanium.shaders.glsl;

import dev.titanium.render.CompactCorners;
import java.util.Collection;
import java.util.Map;

public record VertexFeed(String key, String declarations, String fetch, String finish, boolean textured, boolean overlay, boolean glint, boolean masked) {
   private static final Map<String, String> ATTRIBUTES = Map.of(
      "Position", "vec3", "Color", "vec4", "UV0", "vec2", "UV1", "ivec2", "UV2", "ivec2", "UV3", "vec2", "Normal", "vec3", "LineWidth", "float"
   );
   private static final String DRAW_BLOCK = """
      layout(std140) uniform DynamicTransforms { mat4 titanium_DrawModelView; mat4 titanium_DrawTexture; vec4 titanium_DrawColor; vec3 titanium_DrawOffset; };
      """;
   private static final String DEFAULTS = """
         titanium_ModelView = titanium_CameraModelView;
         titanium_Projection = titanium_GlProjection;
         titanium_Normal = vec3(0.0, 1.0, 0.0);
         titanium_VertexColor = vec4(1.0);
         titanium_Coord0 = vec4(0.0, 0.0, 0.0, 1.0);
         titanium_Coord1 = vec4(240.0, 240.0, 0.0, 1.0);
         titanium_Tangent = vec4(1.0, 0.0, 0.0, 1.0);
         titanium_Middle = vec4(0.0, 0.0, 0.0, 1.0);
         titanium_Entity = vec4(-1.0, -1.0, -1.0, 1.0);
         titanium_BlockMiddle = vec4(0.0);
         titanium_OverlayCoord = vec4(0.0, 10.0, 0.0, 1.0);
      """;
   private static final String TERRAIN = """
      layout(location = 0) in ivec3 ChunkPosition;
      layout(location = 1) in float ChunkVisibility;
      layout(location = 2) in ivec2 BufferStartOffsets;
      uniform usamplerBuffer TerrainVertexBuffer;
      uniform isampler2D titanium_BlockIds;
      layout(std140) uniform Globals { ivec3 titanium_CameraBlock; float titanium_GlintAmount; vec3 titanium_CameraOffset; float titanium_Time; };
      """;
   private static final String TERRAIN_FETCH = """
         int titanium_corner = gl_VertexIndex & 3;
         int titanium_start = BufferStartOffsets.x + (gl_VertexIndex >> 2) * FACE_STEP;
         uvec4 titanium_face = texelFetch(TerrainVertexBuffer, titanium_start);
         uvec4 titanium_rest = texelFetch(TerrainVertexBuffer, titanium_start + 1);
         int titanium_quad = BufferStartOffsets.y + int(titanium_rest.y) * QUAD_STEP;
         vec4 titanium_a = uintBitsToFloat(texelFetch(TerrainVertexBuffer, titanium_quad + titanium_corner * CORNER_STEP));
         vec4 titanium_b = uintBitsToFloat(texelFetch(TerrainVertexBuffer, titanium_quad + (titanium_corner + 1 & 3) * CORNER_STEP));
         vec4 titanium_c = uintBitsToFloat(texelFetch(TerrainVertexBuffer, titanium_quad + (titanium_corner + 2 & 3) * CORNER_STEP));
         vec4 titanium_d = uintBitsToFloat(texelFetch(TerrainVertexBuffer, titanium_quad + (titanium_corner + 3 & 3) * CORNER_STEP));
         vec2 titanium_uva = vec2(titanium_a.w, uintBitsToFloat(texelFetch(TerrainVertexBuffer, titanium_quad + titanium_corner * CORNER_STEP + 1).r));
         vec2 titanium_uvb = vec2(titanium_b.w, uintBitsToFloat(texelFetch(TerrainVertexBuffer, titanium_quad + (titanium_corner + 1 & 3) * CORNER_STEP + 1).r));
         vec2 titanium_uvc = vec2(titanium_c.w, uintBitsToFloat(texelFetch(TerrainVertexBuffer, titanium_quad + (titanium_corner + 2 & 3) * CORNER_STEP + 1).r));
         vec3 titanium_block = vec3(ivec3(titanium_face.x, titanium_face.x >> 8, titanium_face.x >> 16) & 255) / 15.0 - 7.0 / 15.0;
         vec3 titanium_local = titanium_block + titanium_a.xyz;
         vec3 titanium_center = titanium_block + 0.5 * (titanium_a.xyz + titanium_c.xyz);
         titanium_Vertex = vec4(titanium_local + vec3(ChunkPosition - titanium_CameraBlock) + titanium_CameraOffset, 1.0);
         titanium_Normal = normalize(cross(titanium_c.xyz - titanium_a.xyz, titanium_d.xyz - titanium_b.xyz));
         vec3 titanium_edge1 = titanium_b.xyz - titanium_a.xyz;
         vec3 titanium_edge2 = titanium_c.xyz - titanium_a.xyz;
         vec2 titanium_step1 = titanium_uvb - titanium_uva;
         vec2 titanium_step2 = titanium_uvc - titanium_uva;
         float titanium_side = titanium_step1.x * titanium_step2.y - titanium_step2.x * titanium_step1.y < 0.0 ? -1.0 : 1.0;
         vec3 titanium_along = titanium_side * (titanium_step2.y * titanium_edge1 - titanium_step1.y * titanium_edge2);
         vec3 titanium_up = titanium_side * (titanium_step1.x * titanium_edge2 - titanium_step2.x * titanium_edge1);
         titanium_along /= max(length(titanium_along), 1.0e-20);
         titanium_Tangent = vec4(titanium_along, dot(titanium_up, cross(titanium_along, titanium_Normal)) < 0.0 ? -1.0 : 1.0);
         titanium_Coord0 = vec4(titanium_uva, 0.0, 1.0);
         titanium_Middle = vec4(0.5 * (titanium_uva + titanium_uvc), 0.0, 1.0);
         titanium_Entity = vec4(float(texelFetch(titanium_BlockIds, ivec2(titanium_Middle.xy * vec2(textureSize(titanium_BlockIds, 0))), 0).r), 0.0, 0.0, 1.0);
         titanium_BlockMiddle = vec4((floor(titanium_center - titanium_Normal * 0.01) + 0.5 - titanium_local) * 64.0, 0.0);
         uint titanium_light = (titanium_corner >> 1) == 1 ? titanium_rest.x : titanium_face.w;
         titanium_light = (titanium_light >> (16u * uint(titanium_corner & 1))) & 65535u;
         titanium_Coord1 = vec4(float(titanium_light & 255u), float(titanium_light >> 8), 0.0, 1.0);
         float titanium_bright = float((titanium_face.z >> (8u * uint(titanium_corner))) & 255u) / 255.0;
         vec3 titanium_tint = vec3(uvec3(titanium_face.y >> 8, titanium_face.y >> 16, titanium_face.y >> 24) & 255u) / 255.0;
      """;
   private static final String COMPACT_FETCH = """
         int titanium_corner = gl_VertexIndex & 3;
         int titanium_start = BufferStartOffsets.x + (gl_VertexIndex & ~3);
         uvec4 titanium_first = texelFetch(TerrainVertexBuffer, titanium_start + titanium_corner);
         uvec4 titanium_second = texelFetch(TerrainVertexBuffer, titanium_start + (titanium_corner + 1 & 3));
         uvec4 titanium_third = texelFetch(TerrainVertexBuffer, titanium_start + (titanium_corner + 2 & 3));
         uvec4 titanium_fourth = texelFetch(TerrainVertexBuffer, titanium_start + (titanium_corner + 3 & 3));
         vec3 titanium_block = vec3(-8.0);
         vec3 titanium_a_xyz = vec3(titanium_first.x & 65535u, titanium_first.x >> 16, titanium_first.y & 65535u) / 2048.0;
         vec3 titanium_b_xyz = vec3(titanium_second.x & 65535u, titanium_second.x >> 16, titanium_second.y & 65535u) / 2048.0;
         vec3 titanium_c_xyz = vec3(titanium_third.x & 65535u, titanium_third.x >> 16, titanium_third.y & 65535u) / 2048.0;
         vec3 titanium_d_xyz = vec3(titanium_fourth.x & 65535u, titanium_fourth.x >> 16, titanium_fourth.y & 65535u) / 2048.0;
         vec2 titanium_uva = vec2(titanium_first.w & 65535u, titanium_first.w >> 16) / 65536.0;
         vec2 titanium_uvb = vec2(titanium_second.w & 65535u, titanium_second.w >> 16) / 65536.0;
         vec2 titanium_uvc = vec2(titanium_third.w & 65535u, titanium_third.w >> 16) / 65536.0;
      """ + between(TERRAIN_FETCH, "   vec3 titanium_local", "   uint titanium_light").replace("titanium_a.xyz", "titanium_a_xyz")
      .replace("titanium_b.xyz", "titanium_b_xyz").replace("titanium_c.xyz", "titanium_c_xyz").replace("titanium_d.xyz", "titanium_d_xyz") + """
         uint titanium_light = titanium_first.y >> 16;
         titanium_Coord1 = vec4(float(titanium_light & 255u), float(titanium_light >> 8), 0.0, 1.0);
         float titanium_bright = float(titanium_first.z & 255u) / 255.0;
         vec3 titanium_tint = vec3(uvec3(titanium_first.z >> 8, titanium_first.z >> 16, titanium_first.z >> 24) & 255u) / 255.0;
      """;
   private static final String FAR = """
      layout(location = 0) in vec3 TileOffset;
      uniform usamplerBuffer FarQuads;
      uniform isampler2D titanium_BlockIds;
      """;
   private static final String FAR_FETCH = """
         uvec4 titanium_quad = texelFetch(FarQuads, gl_VertexIndex >> 2);
         int titanium_corner = gl_VertexIndex & 3;
         int titanium_face = int(titanium_quad.x >> 29);
         bool titanium_second = (titanium_corner >> 1) == 1;
         bool titanium_raised = ((titanium_corner + 1 >> 1) & 1) == 0;
         vec3 titanium_local = vec3(float(titanium_quad.x & 255u), float((titanium_quad.x >> 16) & 8191u), float((titanium_quad.x >> 8) & 255u));
         float titanium_width = float((titanium_quad.y & 127u) + 1u);
         float titanium_height = float((titanium_quad.y >> 7) & 8191u);
         uint titanium_kind = (titanium_quad.y >> 24) & 7u;
         titanium_Tangent = vec4(1.0, 0.0, 0.0, 1.0);
         if (titanium_face == 2 || titanium_face == 5) {
            titanium_local.x += titanium_second ? titanium_width : 0.0;
            titanium_local.z += (titanium_face == 2) != titanium_raised ? titanium_height : 0.0;
            titanium_Normal = vec3(0.0, titanium_face == 2 ? 1.0 : -1.0, 0.0);
         } else if (titanium_face == 1 || titanium_face == 3) {
            titanium_local.x += (titanium_face == 3) == titanium_second ? titanium_width : 0.0;
            titanium_local.y += titanium_raised ? titanium_height : 0.0;
            titanium_Normal = vec3(0.0, 0.0, titanium_face == 3 ? 1.0 : -1.0);
            titanium_Tangent.x = titanium_Normal.z;
         } else {
            titanium_local.z += (titanium_face == 0) == titanium_second ? titanium_width : 0.0;
            titanium_local.y += titanium_raised ? titanium_height : 0.0;
            titanium_Normal = vec3(titanium_face == 4 ? 1.0 : -1.0, 0.0, 0.0);
            titanium_Tangent = vec4(0.0, 0.0, -titanium_Normal.x, 1.0);
         }
         titanium_local.y -= titanium_kind == 3u ? 0.12 : 0.08;
         titanium_Vertex = vec4((titanium_local + TileOffset) * 1.0005, 1.0);
         titanium_Coord0 = vec4(vec2(uvec2(titanium_quad.w, titanium_quad.w >> 16) & 65535u) / 65535.0, 0.0, 1.0);
         titanium_Middle = titanium_Coord0;
         titanium_Entity = vec4(float(texelFetch(titanium_BlockIds, ivec2(titanium_Coord0.xy * vec2(textureSize(titanium_BlockIds, 0))), 0).r), 0.0, 0.0, 1.0);
         titanium_Coord1 = vec4(float((titanium_quad.y >> 20) & 15u) * 16.0, 240.0 - float((titanium_quad.y >> 27) & 15u) * 16.0, 0.0, 1.0);
         vec3 titanium_tint = vec3(uvec3(titanium_quad.z >> 16, titanium_quad.z >> 8, titanium_quad.z) & 255u) / 255.0 * (titanium_kind == 2u ? 0.86 : 1.0);
         float titanium_bright = titanium_face == 2 ? 1.0 : titanium_face == 5 ? 0.5 : titanium_face == 1 || titanium_face == 3 ? 0.8 : 0.6;
         float titanium_cover = titanium_kind == 3u ? 0.7 : 1.0;
      """;
   private static final String FLAT_LIGHT = """
         vec3 titanium_facing = abs(titanium_Normal);
         float titanium_shade = titanium_facing.y > 0.99 ? (titanium_Normal.y > 0.0 ? 1.0 : 0.5) : titanium_facing.z > 0.99 ? 0.8 : titanium_facing.x > 0.99 ? 0.6 : 1.0;
         titanium_bright = min(1.0, titanium_bright / titanium_shade);
      """;
   private static final String CLOUDS = """
      layout(std140) uniform CloudInfo { vec4 titanium_CloudColor; vec3 titanium_CloudOffset; vec3 titanium_CellSize; };
      uniform isamplerBuffer CloudFaces;
      """;
   private static final String CLOUDS_FETCH = """
         int titanium_corner = gl_VertexIndex % 4;
         int titanium_face = (gl_VertexIndex / 4) * 3;
         int titanium_flags = texelFetch(CloudFaces, titanium_face + 2).r;
         int titanium_side = titanium_flags & 7;
         ivec2 titanium_cell = ivec2(texelFetch(CloudFaces, titanium_face).r << 1 | (titanium_flags >> 7 & 1), texelFetch(CloudFaces, titanium_face + 1).r << 1 | (titanium_flags >> 6 & 1));
         int titanium_index = titanium_side * 4 + ((titanium_flags & 16) != 0 ? 3 - titanium_corner : titanium_corner);
         vec3 titanium_point = vec3(ivec3(0xF03CC3, 0x6666F0, 0xC3F066) >> titanium_index & 1);
         titanium_Vertex = vec4((titanium_point + vec3(titanium_cell.x, 0, titanium_cell.y)) * titanium_CellSize + titanium_CloudOffset, 1.0);
         titanium_Normal = titanium_side < 2 ? vec3(0.0, titanium_side * 2 - 1, 0.0) : titanium_side < 4 ? vec3(0.0, 0.0, titanium_side * 2 - 5) : vec3(titanium_side * 2 - 9, 0.0, 0.0);
         titanium_VertexColor = titanium_CloudColor;
         titanium_VertexColor.rgb *= (titanium_flags & 32) != 0 || titanium_side == 1 ? 1.0 : titanium_side == 0 ? 0.7 : titanium_side < 4 ? 0.8 : 0.9;
      """;
   private static final String LINE_FINISH = """
         mat4 titanium_whole = titanium_Projection * mat4(mat3(titanium_ModelView) * 0.99609375);
         vec4 titanium_from = titanium_whole * vec4(titanium_Vertex.xyz, 1.0);
         vec4 titanium_to = titanium_whole * vec4(titanium_Vertex.xyz + Normal, 1.0);
         vec2 titanium_view = vec2(viewWidthHeight);
         vec2 titanium_direction = normalize((titanium_to.xy / titanium_to.w - titanium_from.xy / titanium_from.w) * titanium_view);
         vec2 titanium_shift = vec2(-titanium_direction.y, titanium_direction.x) * LineWidth / titanium_view;
         titanium_shift *= titanium_shift.x < 0.0 ? -1.0 : 1.0;
         gl_Position = titanium_from;
         gl_Position.xy += (gl_VertexIndex % 2 == 0 ? titanium_shift : -titanium_shift) * titanium_from.w;
      """.replace("vec2(viewWidthHeight)", "titanium_ViewSize");
   private static final String BOX = """
         ivec3 titanium_bits = ivec3(0x287A, 0x02AF, 0x31E3) >> gl_VertexIndex & 1;
         titanium_Vertex = vec4((vec3(titanium_bits) * 2.0 - 1.0) * BOX_SIZE, 1.0);
         titanium_VertexColor = vec4(titanium_FogColor, 1.0);
      """;
   private static final float BOX_SIZE = 96.0F;

   private static String between(String text, String from, String to) {
      return text.substring(text.indexOf(from), text.indexOf(to));
   }

   private static String depth(boolean hand) {
      return hand ? "   gl_Position.z = (gl_Position.z * 0.125 + gl_Position.w) * 0.5;\n" : "   gl_Position.z = (gl_Position.z + gl_Position.w) * 0.5;\n";
   }

   public static VertexFeed terrain(int faceStep, int quadStep, int cornerStep, boolean shadow, boolean blockShading, boolean separateOcclusion, boolean masked) {
      StringBuilder fetch = new StringBuilder(DEFAULTS);
      fetch.append(
         CompactCorners.isActive()
            ? COMPACT_FETCH
            : TERRAIN_FETCH.replace("FACE_STEP", Integer.toString(faceStep)).replace("QUAD_STEP", Integer.toString(quadStep)).replace("CORNER_STEP", Integer.toString(cornerStep))
      );
      fetch.append(blockShading ? "" : FLAT_LIGHT);
      fetch.append(separateOcclusion ? "   titanium_VertexColor = vec4(titanium_tint, titanium_bright);\n" : "   titanium_VertexColor = vec4(titanium_tint * titanium_bright, 1.0);\n");
      fetch.append(shadow ? "   titanium_ModelView = titanium_ShadowModelView;\n" : "");
      return new VertexFeed("terrain", TERRAIN, fetch.toString(), depth(false), true, false, false, masked);
   }

   public static VertexFeed far(boolean blockShading, boolean separateOcclusion) {
      StringBuilder fetch = new StringBuilder(DEFAULTS).append(FAR_FETCH).append(blockShading ? "" : "   titanium_bright = 1.0;\n");
      fetch.append(separateOcclusion ? "   titanium_VertexColor = vec4(titanium_tint, titanium_bright);\n" : "   titanium_VertexColor = vec4(titanium_tint * titanium_bright, titanium_cover);\n");
      return new VertexFeed("far", FAR, fetch.toString(), depth(false), true, false, false, false);
   }

   public static VertexFeed clouds(boolean shadow) {
      String fetch = DEFAULTS + CLOUDS_FETCH + (shadow ? "   titanium_ModelView = titanium_ShadowModelView;\n" : "");
      return new VertexFeed("clouds", CLOUDS, fetch, depth(false), false, false, false, false);
   }

   public static VertexFeed box() {
      return new VertexFeed("box", "", DEFAULTS + BOX.replace("BOX_SIZE", Float.toString(BOX_SIZE)), depth(false), false, false, false, false);
   }

   public static VertexFeed screen() {
      String fetch = DEFAULTS + """
            titanium_Vertex = vec4(float(gl_VertexIndex & 1) * 2.0, float(gl_VertexIndex >> 1) * 2.0, 0.0, 1.0);
            titanium_Coord0 = titanium_Vertex;
            titanium_Normal = vec3(0.0, 0.0, 1.0);
            titanium_ModelView = mat4(1.0);
            titanium_Projection = mat4(2.0, 0.0, 0.0, 0.0, 0.0, 2.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, -1.0, -1.0, 0.0, 1.0);
         """;
      return new VertexFeed("screen", "", fetch, depth(false), true, false, false, false);
   }

   public static VertexFeed format(Collection<String> elements, Traits traits) {
      StringBuilder declarations = new StringBuilder(DRAW_BLOCK);
      StringBuilder fetch = new StringBuilder(DEFAULTS);
      int location = 0;
      for (String element : elements) {
         String type = ATTRIBUTES.get(element);
         if (type != null) {
            declarations.append("layout(location = ").append(location++).append(") in ").append(type).append(' ').append(element).append(";\n");
         }
      }
      fetch.append("   titanium_ModelView = titanium_DrawModelView;\n");
      if (traits.shadow) {
         fetch.append("   titanium_ModelView = titanium_ShadowModelView * titanium_CameraModelViewInverse * titanium_DrawModelView;\n");
      }
      fetch.append("   titanium_Vertex = vec4(Position + titanium_DrawOffset, 1.0);\n");
      fetch.append("   titanium_VertexColor = titanium_DrawColor").append(elements.contains("Color") ? " * Color;\n" : ";\n");
      boolean textured = elements.contains("UV0");
      if (textured) {
         fetch.append("   titanium_Coord0 = vec4(UV0, 0.0, 1.0);\n   titanium_Middle = titanium_Coord0;\n");
         fetch.append(traits.textureMatrix ? "   titanium_TextureMatrix[0] = titanium_DrawTexture;\n" : "");
      }
      if (elements.contains("UV2") && !traits.emissive) {
         fetch.append("   titanium_Coord1 = vec4(vec2(UV2), 0.0, 1.0);\n");
      }
      boolean lines = elements.contains("LineWidth");
      if (elements.contains("Normal") && !lines) {
         fetch.append("   titanium_Normal = Normal;\n");
         fetch.append("   titanium_Tangent = vec4(normalize(abs(Normal.y) < 0.9 ? vec3(Normal.z, 0.0, -Normal.x) : vec3(1.0, 0.0, 0.0)), 1.0);\n");
      }
      boolean overlay = elements.contains("UV1") && traits.overlay;
      if (overlay) {
         declarations.append("uniform sampler2D Sampler1;\n");
         fetch.append("   titanium_OverlayCoord = vec4(vec2(UV1), 0.0, 1.0);\n   titanium_Overlay = texelFetch(Sampler1, UV1, 0);\n");
      }
      boolean glint = traits.glint && textured;
      if (glint) {
         String source = elements.contains("UV3") ? "UV3" : "UV0";
         fetch.append("   titanium_GlintCoord = (titanium_DrawTexture * vec4(").append(source).append(", 0.0, 1.0)).xy;\n");
      }
      String finish = (lines ? LINE_FINISH : "") + depth(traits.hand);
      return new VertexFeed(String.join("-", elements) + traits, declarations.toString(), fetch.toString(), finish, textured, overlay, glint, false);
   }

   public record Traits(boolean shadow, boolean hand, boolean textureMatrix, boolean emissive, boolean overlay, boolean glint) {
   }
}
