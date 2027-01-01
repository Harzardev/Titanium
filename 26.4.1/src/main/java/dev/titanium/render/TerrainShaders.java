package dev.titanium.render;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import java.util.Set;

public final class TerrainShaders {
   public static final String FLAG = "TITANIUM_FAST_TERRAIN";
   public static final String SUPERSAMPLED = "TITANIUM_SUPERSAMPLED";
   public static final String ANISOTROPIC = "TITANIUM_ANISOTROPIC";
   public static final String SOLID = "TITANIUM_SOLID";
   private static final int SAMPLING_HASH = -250692654;
   private static final String IMPROVED_FOG = "IMPROVED_FOG";
   private static final String PROJECT = "ProjMat * ModelViewMat * vec4(pos, 1.0)";
   private static final String PROJECT_ONCE = "ModelViewMat * vec4(pos, 1.0)";
   private static final String NEAREST = "sampleNearest(Sampler0, texCoord0, 1.0f / TextureSize)";
   private static final String FILTER = "(UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, 1.0f / TextureSize) : " + NEAREST + ")";
   private static final String FILTERED = "titaniumFilter(Sampler0, texCoord0, 1.0f / TextureSize)";
   private static final String SINGLE = "titaniumNearest(Sampler0, texCoord0, 1.0f / TextureSize)";
   private static final String BLEND = "smoothstep(ENVIRONMENTAL_BACKGROUND_BLEND_START, 1.0, environmentalValue)";
   private static final String BLEND_SIGN = "environmentalValue - ENVIRONMENTAL_BACKGROUND_BLEND_START";
   private static final String MAIN = "void main() {";
   private static final String COLOR = "fragColor = calculateFinalColor(color);";
   private static final String SOLID_COLOR = "fragColor = vec4(calculateFinalColor(color).rgb, 1.0);";
   private static final String NEAREST_FUNCTION = """
      vec4 titaniumNearest(sampler2D source, vec2 uv, vec2 texel, vec2 du, vec2 dv, vec2 footprint) {
          vec2 texels = uv / texel;
          vec2 center = round(texels) - 0.5;
          vec2 offset = clamp((texels - center - 0.5) * texel / footprint + 0.5, 0.0, 1.0);
          vec2 across = du / texel;
          vec2 along = dv / texel;
          float level = 0.5 * log2(max(max(dot(across, across), dot(along, along)), 1.0e-6));
          return textureLod(source, (center + offset) * texel, level);
      }

      vec4 titaniumNearest(sampler2D source, vec2 uv, vec2 texel) {
          vec2 du = dFdx(uv);
          vec2 dv = dFdy(uv);
          return titaniumNearest(source, uv, texel, du, dv, sqrt(du * du + dv * dv));
      }

      """;
   private static final String FILTER_FUNCTION = """
      vec4 titaniumFour(sampler2D source, vec2 uv, vec2 texel, float level) {
          vec4 sum = vec4(0.0);
          sum += textureLod(source, uv + vec2(0.125, 0.375) * texel, level);
          sum += textureLod(source, uv + vec2(-0.125, -0.375) * texel, level);
          sum += textureLod(source, uv + vec2(0.375, -0.125) * texel, level);
          sum += textureLod(source, uv + vec2(-0.375, 0.125) * texel, level);
          return sum * 0.25;
      }

      vec4 titaniumFilter(sampler2D source, vec2 uv, vec2 texel) {
          vec2 du = dFdx(uv);
          vec2 dv = dFdy(uv);
          vec2 footprint = sqrt(du * du + dv * dv);
          vec4 sharp = titaniumNearest(source, uv, texel, du, dv, footprint);
          float smallest = min(texel.x, texel.y);
          float weight = smoothstep(smallest * 1.0, smallest * 2.0, max(footprint.x, footprint.y));
          if (weight <= 0.0) {
              return sharp;
          }
          float across = length(du);
          float along = length(dv);
          float level = max(0.0, log2(sqrt(min(across, along) * max(across, along)) / smallest));
          float base = floor(level);
          vec4 smoothed = titaniumFour(source, uv, texel, base);
          if (level > base) {
              smoothed = mix(smoothed, titaniumFour(source, uv, texel, base + 1.0), fract(level));
          }
          return mix(sharp, smoothed, weight);
      }

      """;

   private TerrainShaders() {
   }

   public static boolean accepts(String vertex, String fragment) {
      return vertex != null && fragment != null && once(vertex, PROJECT) && once(fragment, FILTER) && once(fragment, BLEND) && once(fragment, COLOR) && once(fragment, MAIN);
   }

   public static boolean acceptsSampling(String include) {
      return include != null && include.replaceAll("\\s+", "").hashCode() == SAMPLING_HASH;
   }

   public static String rewrite(ShaderType type, Set<String> flags, String source) {
      if (type == ShaderType.VERTEX) {
         return source.replace(PROJECT, PROJECT_ONCE);
      }
      String result = flags.contains(IMPROVED_FOG) ? source : source.replace(BLEND, BLEND_SIGN);
      if (flags.contains(SOLID)) {
         result = result.replace(COLOR, SOLID_COLOR);
      }
      if (flags.contains(SUPERSAMPLED)) {
         return result.replace(FILTER, FILTERED).replace(MAIN, NEAREST_FUNCTION + FILTER_FUNCTION + MAIN);
      }
      if (flags.contains(ANISOTROPIC)) {
         return result.replace(FILTER, NEAREST);
      }
      return result.replace(FILTER, SINGLE).replace(MAIN, NEAREST_FUNCTION + MAIN);
   }

   private static boolean once(String text, String part) {
      int first = text.indexOf(part);
      return first >= 0 && text.indexOf(part, first + 1) < 0;
   }
}
