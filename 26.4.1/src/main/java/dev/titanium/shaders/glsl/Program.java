package dev.titanium.shaders.glsl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class Program {
   private static final String FINITE = """
      vec4 titanium_finite(vec4 value) {
         return mix(value, vec4(0.0), equal(floatBitsToUint(value) & 0x7F800000u, uvec4(0x7F800000u)));
      }
      """;
   private static final String HEADER = "#version 460 core\n";
   private static final String COLOR = "titanium_Color";
   private static final String COORDS = "titanium_TexCoord";
   private static final String FOG = "titanium_FogCoord";
   private static final String OVERLAY = "titanium_Overlay";
   private static final String GLINT = "titanium_GlintCoord";
   private static final int COORD_COUNT = 4;
   private static final Map<String, String> MODERN = Map.of(
      "modelViewMatrix", "titanium_ModelView", "projectionMatrix", "titanium_Projection", "normalMatrix", "mat3(titanium_ModelView)",
      "textureMatrix", "titanium_TextureMatrix[0]", "modelViewMatrixInverse", "inverse(titanium_ModelView)",
      "projectionMatrixInverse", "inverse(titanium_Projection)"
   );
   private static final String SHARED = """
      const vec4 titanium_Zero = vec4(0.0);
      mat4 titanium_ModelView;
      mat4 titanium_Projection;
      mat4 titanium_TextureMatrix[3];
      vec4 titanium_BackColor;
      struct titanium_FogParameters { vec4 color; float density; float start; float end; float scale; };
      titanium_FogParameters titanium_Fog;
      vec4 titanium_shadow2D(sampler2DShadow map, vec3 at) { return vec4(texture(map, at)); }
      vec4 titanium_shadow2D(sampler2DShadow map, vec3 at, float bias) { return vec4(texture(map, at)); }
      vec4 titanium_shadow2DLod(sampler2DShadow map, vec3 at, float level) { return vec4(textureLod(map, at, level)); }
      vec4 titanium_shadow2DProj(sampler2DShadow map, vec4 at) { return vec4(textureProj(map, at)); }
      vec4 titanium_shadow2DGrad(sampler2DShadow map, vec3 at, vec2 dx, vec2 dy) { return vec4(textureGrad(map, at, dx, dy)); }
      """;
   private static final String SETUP = """
         titanium_TextureMatrix[0] = mat4(1.0);
         titanium_TextureMatrix[1] = mat4(0.00390625, 0.0, 0.0, 0.0, 0.0, 0.00390625, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.03125, 0.03125, 0.0, 1.0);
         titanium_TextureMatrix[2] = titanium_TextureMatrix[1];
         titanium_BackColor = vec4(0.0);
         titanium_Fog = titanium_FogParameters(vec4(titanium_FogColor, 1.0), titanium_FogRange.z, titanium_FogRange.x, titanium_FogRange.y, 1.0 / max(0.001, titanium_FogRange.y - titanium_FogRange.x));
      """;
   public static final String PLAIN_VERTEX = HEADER + """
      layout(location = 0) out vec2 coord;
      void main() {
         coord = vec2(float(gl_VertexIndex & 1) * 2.0, float(gl_VertexIndex >> 1) * 2.0);
         gl_Position = vec4(coord * 2.0 - 1.0, 0.0, 1.0);
      }
      """;
   public static final String NO_VERTEX = HEADER + "void main() { gl_Position = vec4(2.0, 2.0, 2.0, 1.0); }\n";
   public static final String NO_FRAGMENT = HEADER + "void main() {}\n";
   public final String name;
   public final Stage vertex;
   public final Stage fragment;
   public final Map<Integer, String> outputs = new TreeMap<>();
   private final Map<String, Integer> links = new LinkedHashMap<>();
   private final Map<String, Variable> outputVariables = new LinkedHashMap<>();
   private int locations;

   public Program(String name, Stage vertex, Stage fragment) throws GlslException {
      this.name = name;
      this.vertex = vertex;
      this.fragment = fragment;
      check(vertex);
      check(fragment);
      for (Variable input : fragment.inputs.values()) {
         if (vertex.outputs.containsKey(input.name())) {
            this.links.put(input.name(), this.locations);
            this.locations += input.locations();
         }
      }
      this.linkShared(COLOR, 1);
      this.linkShared(COORDS, COORD_COUNT);
      this.linkShared(FOG, 1);
      int next = 0;
      for (int i = 0; i < fragment.legacyOutputs; i++) {
         this.outputs.put(i, null);
      }
      for (Variable output : fragment.outputs.values()) {
         int index = output.location() < 0 ? next : output.location();
         next = index + 1;
         this.outputs.put(index, output.name());
         this.outputVariables.put(output.name(), output);
      }
   }

   public static String withUniforms(UniformTable table, String text) {
      return HEADER + table.declare(Map.of()) + text;
   }

   public static String originalFinish(UniformTable table, boolean away) {
      String finish = away ? "gl_Position = vec4(2.0, 2.0, 2.0, 1.0);" : "gl_Position.z = gl_Position.z * titanium_DepthFix.x + gl_Position.w * titanium_DepthFix.y;";
      return table.declare(Map.of()) + "void main() {\n   titanium_main();\n   " + finish + "\n}\n";
   }

   private static void check(Stage stage) throws GlslException {
      for (String type : stage.samplers.values()) {
         if (!type.contains("2D") && !type.contains("3D") || type.contains("Array") || type.contains("Rect") || type.contains("MS")) {
            throw new GlslException(stage.path + " needs a " + type);
         }
      }
   }

   private void linkShared(String name, int size) {
      if (this.fragment.body().contains(name)) {
         this.links.put(name, this.locations);
         this.locations += size;
      }
   }

   public int target(int output) {
      int[] targets = this.fragment.targets;
      return targets == null ? output : output < targets.length ? targets[output] : -1;
   }

   public List<Integer> targets() {
      List<Integer> result = new ArrayList<>();
      for (int output : this.outputs.keySet()) {
         int target = this.target(output);
         if (target >= 0 && !result.contains(target)) {
            result.add(target);
         }
      }
      return result;
   }

   public Set<String> volumes() {
      Set<String> result = new HashSet<>();
      for (Stage stage : List.of(this.vertex, this.fragment)) {
         stage.samplers.forEach((name, type) -> {
            if (type.contains("3D")) {
               result.add(name);
            }
         });
      }
      return result;
   }

   public boolean samples(String sampler) {
      return this.vertex.samplers.containsKey(sampler) || this.fragment.samplers.containsKey(sampler)
         || this.vertex.samplers.containsKey(sampler + Samplers.COMPARED) || this.fragment.samplers.containsKey(sampler + Samplers.COMPARED);
   }

   private static void samplers(StringBuilder out, Stage stage) {
      stage.samplers.forEach((name, type) -> out.append("uniform ").append(type).append(' ').append(name).append(";\n"));
   }

   private String shared(String storage, String name, String type, String array) {
      Integer at = this.links.get(name);
      return at == null ? "" : "layout(location = " + at + ") " + storage + " " + type + " " + name + array + ";\n";
   }

   private static String uniforms(UniformTable table, Stage stage, int renderStage, boolean tinted) {
      Map<String, String> wanted = new LinkedHashMap<>(stage.uniforms);
      wanted.remove("centerDepthSmooth");
      if (tinted) {
         wanted.remove("entityColor");
      }
      StringBuilder known = new StringBuilder(wanted.remove("renderStage") == null ? "" : "const int renderStage = " + renderStage + ";\n");
      MODERN.forEach((name, value) -> {
         if (wanted.remove(name) != null) {
            known.append("#define ").append(name).append(' ').append(value).append('\n');
         }
      });
      return table.declare(wanted) + known;
   }

   public String vertexText(UniformTable table, VertexFeed feed, int renderStage) {
      StringBuilder out = new StringBuilder(HEADER);
      out.append(uniforms(table, this.vertex, renderStage, false)).append(SHARED);
      if (!feed.textured()) {
         out.append("#define ").append(Samplers.ALBEDO).append(" titanium_White\n");
      }
      samplers(out, this.vertex);
      out.append(centerDepth(this.vertex));
      out.append("vec4 titanium_Vertex; vec3 titanium_Normal; vec4 titanium_VertexColor; vec4 titanium_Coord0; vec4 titanium_Coord1;\n");
      out.append("vec4 titanium_Tangent; vec4 titanium_Middle; vec4 titanium_Entity; vec4 titanium_BlockMiddle; vec4 titanium_OverlayCoord;\n");
      out.append(this.links.containsKey(COLOR) ? this.shared("out", COLOR, "vec4", "") : "vec4 " + COLOR + ";\n");
      out.append(this.links.containsKey(COORDS) ? this.shared("out", COORDS, "vec4", "[" + COORD_COUNT + "]") : "vec4 " + COORDS + "[" + COORD_COUNT + "];\n");
      out.append(this.links.containsKey(FOG) ? this.shared("out", FOG, "float", "") : "float " + FOG + ";\n");
      if (feed.overlay()) {
         out.append("layout(location = ").append(this.locations).append(") out vec4 ").append(OVERLAY).append(";\n");
      }
      if (feed.glint()) {
         out.append("layout(location = ").append(this.locations + 1).append(") out vec2 ").append(GLINT).append(";\n");
      }
      out.append(feed.declarations());
      StringBuilder assign = new StringBuilder();
      for (Variable attribute : this.vertex.attributes.values()) {
         out.append(attribute.type()).append(' ').append(attribute.name()).append(";\n");
         assign.append("   ").append(attribute.name()).append(" = ").append(attributeValue(attribute)).append(";\n");
      }
      for (Variable output : this.vertex.outputs.values()) {
         Integer at = this.links.get(output.name());
         if (at != null) {
            Variable input = this.fragment.inputs.get(output.name());
            out.append(new Variable(output.name(), output.type(), output.array(), input.qualifier(), -1).declare("out", at));
         } else {
            out.append(output.global());
         }
      }
      out.append("vec4 titanium_transform() { return titanium_Projection * titanium_ModelView * titanium_Vertex; }\n");
      out.append(this.vertex.body());
      out.append("void main() {\n").append(SETUP).append(feed.fetch()).append(assign);
      out.append("   titanium_main();\n").append(feed.finish());
      return out.append("}\n").toString();
   }

   private static String attributeValue(Variable attribute) {
      String source = switch (attribute.name()) {
         case "mc_Entity", "blockEntityId" -> "titanium_Entity";
         case "mc_midTexCoord" -> "titanium_Middle";
         case "at_tangent" -> "titanium_Tangent";
         case "at_midBlock" -> "titanium_BlockMiddle";
         case "vaPosition" -> "titanium_Vertex";
         case "vaColor" -> "titanium_VertexColor";
         case "vaUV0" -> "titanium_Coord0";
         case "vaUV1" -> "titanium_OverlayCoord";
         case "vaUV2" -> "titanium_Coord1";
         case "vaNormal" -> "vec4(titanium_Normal, 0.0)";
         default -> "titanium_Zero";
      };
      return attribute.type() + "(" + source + ")";
   }

   private static String centerDepth(Stage stage) {
      if (!stage.uniforms.containsKey("centerDepthSmooth")) {
         return "";
      }
      return "uniform sampler2D titanium_CenterDepth;\nfloat centerDepthSmooth = texelFetch(titanium_CenterDepth, ivec2(0), 0).r;\n";
   }

   public String fragmentText(UniformTable table, VertexFeed feed, Map<Integer, Integer> slots, float cutoff, int renderStage) {
      StringBuilder out = new StringBuilder(HEADER);
      boolean tinted = feed.overlay() && this.fragment.uniforms.containsKey("entityColor");
      out.append(uniforms(table, this.fragment, renderStage, tinted)).append(SHARED);
      if (!feed.textured()) {
         out.append("#define ").append(Samplers.ALBEDO).append(" titanium_White\n");
      }
      samplers(out, this.fragment);
      out.append(centerDepth(this.fragment));
      out.append(this.shared("in", COLOR, "vec4", "")).append(this.shared("in", COORDS, "vec4", "[" + COORD_COUNT + "]")).append(this.shared("in", FOG, "float", ""));
      if (feed.overlay()) {
         out.append("layout(location = ").append(this.locations).append(") in vec4 ").append(OVERLAY).append(";\n");
         out.append(tinted ? "vec4 entityColor;\n" : "");
      }
      if (feed.glint()) {
         out.append("layout(location = ").append(this.locations + 1).append(") in vec2 ").append(GLINT).append(";\nuniform sampler2D GlintSampler;\n");
      }
      if (feed.masked()) {
         out.append("uniform sampler2D WaterMaskSampler;\n");
      }
      for (Variable input : this.fragment.inputs.values()) {
         Integer at = this.links.get(input.name());
         out.append(at == null ? input.global() : input.declare("in", at));
      }
      StringBuilder finish = new StringBuilder();
      String first = null;
      if (this.fragment.legacyOutputs > 0) {
         out.append("vec4 titanium_Data[").append(this.fragment.legacyOutputs).append("];\n");
         first = "titanium_Data[0]";
      }
      for (Map.Entry<Integer, String> output : this.outputs.entrySet()) {
         Integer slot = slots.get(this.target(output.getKey()));
         String variable = output.getValue();
         if (variable != null) {
            Variable declared = this.outputVariables.get(variable);
            out.append(slot == null ? declared.global() : "layout(location = " + slot + ") out " + declared.type() + " " + variable + ";\n");
            if (slot != null && declared.type().equals("vec4")) {
               finish.append("   ").append(variable).append(" = titanium_finite(").append(variable).append(");\n");
            }
            if (first == null && output.getKey() == 0 && declared.type().equals("vec4")) {
               first = variable;
            }
         } else if (slot != null) {
            out.append("layout(location = ").append(slot).append(") out vec4 titanium_out").append(output.getKey()).append(";\n");
            finish.append("   titanium_out").append(output.getKey()).append(" = titanium_finite(titanium_Data[").append(output.getKey()).append("]);\n");
         }
      }
      out.append(FINITE).append(this.fragment.body()).append("void main() {\n").append(SETUP);
      if (feed.masked()) {
         out.append("   if (gl_FragCoord.z >= texelFetch(WaterMaskSampler, ivec2(gl_FragCoord.xy), 0).r * titanium_DepthFix.x + titanium_DepthFix.y) discard;\n");
      }
      out.append("   titanium_ModelView = titanium_CameraModelView;\n   titanium_Projection = titanium_GlProjection;\n");
      for (int i = 0; i < this.fragment.legacyOutputs; i++) {
         out.append("   titanium_Data[").append(i).append("] = vec4(0.0);\n");
      }
      if (tinted) {
         out.append("   entityColor = vec4(").append(OVERLAY).append(".rgb, 1.0 - ").append(OVERLAY).append(".a);\n");
      }
      out.append("   titanium_main();\n");
      if (first != null && cutoff > 0.0F) {
         out.append("   if (").append(first).append(".a <= ").append(cutoff).append(") discard;\n");
      }
      if (first != null && cutoff < 0.0F) {
         out.append("   ").append(first).append(".a = 1.0;\n");
      }
      if (first != null && feed.glint()) {
         out.append("   vec3 titanium_glint = titanium_FogRange.w * texture(GlintSampler, ").append(GLINT).append(").rgb;\n");
         out.append("   ").append(first).append(".rgb += titanium_glint * titanium_glint;\n");
      }
      return out.append(finish).append("}\n").toString();
   }
}
