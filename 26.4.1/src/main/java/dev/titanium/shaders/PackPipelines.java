package dev.titanium.shaders;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PolygonMode;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import dev.titanium.core.TitaniumCore;
import dev.titanium.far.FarPipelines;
import dev.titanium.shaders.glsl.Program;
import dev.titanium.shaders.glsl.Samplers;
import dev.titanium.shaders.glsl.UniformTable;
import dev.titanium.shaders.glsl.VertexFeed;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;

public final class PackPipelines implements ShaderSource {
   private static final ColorTargetState NOTHING = new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_NONE);
   private static final ShaderDefines NO_DEFINES = new ShaderDefines(Map.of(), Set.of());
   private static final String ORIGINAL_MAIN = "void\\s+main\\s*\\(\\s*\\)";
   private final ShaderPack pack;
   private final Map<Identifier, String> texts = new HashMap<>();
   private final PipelineCache cache;
   private final EnumMap<Phase, Map<RenderPipeline, CompiledRenderPipeline>> twins = new EnumMap<>(Phase.class);
   private final EnumMap<Phase, Layout> layouts = new EnumMap<>(Phase.class);
   private int count;

   public PackPipelines(ShaderPack pack, Layout world, Layout shadow) {
      this.pack = pack;
      this.cache = new PipelineCache(RenderSystem.getPipelineBuilder(), this);
      for (Phase phase : Phase.values()) {
         this.twins.put(phase, new IdentityHashMap<>());
      }
      this.layouts.put(Phase.WORLD, world);
      this.layouts.put(Phase.HAND, world);
      this.layouts.put(Phase.SHADOW, shadow);
   }

   @Override
   public String getShader(Identifier id, ShaderType type) {
      return this.texts.get(id);
   }

   @Override
   public CachedIncludeSource getInclude(Identifier id) {
      return RenderSystem.currentPipelineCache.shaderSource.getInclude(id);
   }

   @Override
   public void close() {
      this.cache.clear();
      this.texts.clear();
      this.twins.values().forEach(Map::clear);
   }

   public CompiledRenderPipeline world(RenderPipeline pipeline, Phase phase) {
      Map<RenderPipeline, CompiledRenderPipeline> known = this.twins.get(phase);
      CompiledRenderPipeline result = known.get(pipeline);
      if (result == null) {
         result = this.create(pipeline, phase);
         known.put(pipeline, result);
      }
      return result;
   }

   private CompiledRenderPipeline create(RenderPipeline pipeline, Phase phase) {
      Layout layout = this.layouts.get(phase);
      Role role = Role.find(pipeline, phase, this.pack.find("shadow") == null, this.pack.find("gbuffers_skybasic") != null);
      Program program = role.program() == null ? null : this.pack.find(role.program());
      if (role.stage() == RenderStage.SUN && !this.pack.properties.flag("sun", true)) {
         return this.original(pipeline, layout, true, phase);
      }
      if (program != null && !role.hidden()) {
         try {
            CompiledRenderPipeline result = this.twin(pipeline, program, role, phase, layout);
            if (result != null) {
               return result;
            }
         } catch (RuntimeException e) {
            TitaniumCore.LOGGER.warn("Shader pack {}: {} failed for {}", this.pack.name, program.name, pipeline.getLocation(), e);
         }
         this.pack.problems.add(program.name + " does not work for " + pipeline.getLocation().getPath());
      }
      return this.original(pipeline, layout, role.hidden() || phase == Phase.SHADOW, phase);
   }

   private CompiledRenderPipeline twin(RenderPipeline pipeline, Program program, Role role, Phase phase, Layout layout) {
      VertexFeed feed = this.feed(pipeline, phase);
      UniformTable table = this.pack.uniforms.table;
      int stage = role.stage().ordinal();
      Identifier vertex = this.add(program.vertexText(table, feed, stage));
      boolean depthOnly = phase == Phase.SHADOW && layout.colors == 0 && role.stage() == RenderStage.TERRAIN_SOLID
         && !pipeline.getShaderDefines().values().containsKey("ALPHA_CUTOUT");
      Identifier fragment = this.add(depthOnly ? Program.NO_FRAGMENT : program.fragmentText(table, feed, layout.slots, this.cutoff(pipeline, role), stage));
      ColorTargetState[] targets = this.targets(program, layout, blend(this.pack, role.program(), program.name, pipeline));
      return this.compile(pipeline, vertex, fragment, NO_DEFINES, this.bindings(pipeline, program), targets, flipped(pipeline.getDepthStencilState()), pipeline.isCull(), layout);
   }

   private float cutoff(RenderPipeline pipeline, Role role) {
      String override = this.pack.properties.get("alphaTest." + role.program());
      if (override != null) {
         String[] words = override.split("\\s+");
         if (words.length < 2) {
            return 0.0F;
         }
         return Float.parseFloat(words[1]);
      }
      String value = pipeline.getShaderDefines().values().get("ALPHA_CUTOUT");
      return value == null ? pipeline.getShaders().get(ShaderType.VERTEX).getPath().equals("core/particle") ? 0.1F : 0.0F : Float.parseFloat(value);
   }

   private VertexFeed feed(RenderPipeline pipeline, Phase phase) {
      boolean shadow = phase == Phase.SHADOW;
      ShaderDefines defines = pipeline.getShaderDefines();
      String shader = pipeline.getShaders().get(ShaderType.VERTEX).getPath();
      if (shader.equals("core/terrain")) {
         return VertexFeed.terrain(
            Integer.parseInt(defines.values().get("PER_FACE_INCREMENT")), Integer.parseInt(defines.values().get("PER_BAKED_FACE_INCREMENT")),
            Integer.parseInt(defines.values().get("PER_BAKED_FACE_VERTEX_INCREMENT")), shadow, this.pack.properties.flag("oldLighting", true),
            this.pack.properties.flag("separateAo", false), defines.flags().contains("CHECK_WATER_MASK") && !shadow
         );
      }
      if (shader.equals(FarPipelines.SHADER)) {
         return VertexFeed.far(this.pack.properties.flag("oldLighting", true), this.pack.properties.flag("separateAo", false));
      }
      if (shader.equals("core/clouds")) {
         return VertexFeed.clouds(shadow);
      }
      List<String> elements = new ArrayList<>();
      for (VertexFormat format : pipeline.getVertexFormatBindings()) {
         if (format != null) {
            format.getElements().stream().map(VertexFormatElement::name).filter(name -> !elements.contains(name)).forEach(elements::add);
         }
      }
      if (BindGroupLayout.flattenUniforms(pipeline.getBindGroupLayouts()).stream().noneMatch(uniform -> uniform.name().equals(Samplers.ALBEDO))) {
         elements.remove("UV0");
      }
      boolean textureMatrix = defines.flags().contains("APPLY_TEXTURE_MATRIX") || shader.equals("core/world_border");
      return VertexFeed.format(
         elements,
         new VertexFeed.Traits(
            shadow, phase == Phase.HAND, textureMatrix, defines.flags().contains("EMISSIVE"), !defines.flags().contains("NO_OVERLAY"),
            defines.flags().contains("GLINT") && !shadow
         )
      );
   }

   private static BlendFunction blend(ShaderPack pack, String role, String program, RenderPipeline pipeline) {
      String text = pack.properties.get("blend." + role, pack.properties.get("blend." + program));
      if (text == null) {
         ColorTargetState state = pipeline == null || pipeline.getColorTargetStates().isEmpty() ? null : pipeline.getColorTargetStates().getFirst();
         return state == null ? null : state.blendFunction().orElse(null);
      }
      String[] words = text.toUpperCase(Locale.ROOT).split("\\s+");
      if (words.length < 4) {
         return null;
      }
      try {
         return new BlendFunction(BlendFactor.valueOf(words[0]), BlendFactor.valueOf(words[1]), BlendFactor.valueOf(words[2]), BlendFactor.valueOf(words[3]));
      } catch (IllegalArgumentException e) {
         return BlendFunction.TRANSLUCENT;
      }
   }

   private ColorTargetState[] targets(Program program, Layout layout, BlendFunction blend) {
      ColorTargetState[] result = new ColorTargetState[layout.colors];
      Arrays.fill(result, NOTHING);
      for (int target : program.targets()) {
         Integer slot = layout.slots.get(target);
         if (slot != null) {
            boolean blended = blend != null && !layout.formats.get(slot).name().endsWith("INT");
            result[slot] = new ColorTargetState(blended ? Optional.of(blend) : Optional.empty(), ColorTargetState.WRITE_ALL);
         }
      }
      return result;
   }

   private CompiledRenderPipeline original(RenderPipeline pipeline, Layout layout, boolean hidden, Phase phase) {
      ShaderSource source = RenderSystem.currentPipelineCache.shaderSource;
      String vertexText = source.getShader(pipeline.getShaders().get(ShaderType.VERTEX), ShaderType.VERTEX);
      String fragmentText = source.getShader(pipeline.getShaders().get(ShaderType.FRAGMENT), ShaderType.FRAGMENT);
      String wrapped = vertexText.replaceFirst(ORIGINAL_MAIN, "void titanium_main()") + "\n" + Program.originalFinish(this.pack.uniforms.table, phase == Phase.SHADOW);
      ColorTargetState[] targets = new ColorTargetState[layout.colors];
      Arrays.fill(targets, NOTHING);
      if (!hidden && layout.colors > 0) {
         targets[0] = pipeline.getColorTargetStates().getFirst();
      }
      DepthStencilState depth = flipped(pipeline.getDepthStencilState());
      if (hidden && depth != null) {
         depth = new DepthStencilState(CompareOp.NEVER_PASS, false);
      }
      CompiledRenderPipeline result = this.compile(
         pipeline, this.add(wrapped), this.add(fragmentText), pipeline.getShaderDefines(), this.bindings(pipeline, null), targets, depth, pipeline.isCull(), layout
      );
      return result != null ? result : this.nothing(pipeline, layout);
   }

   private CompiledRenderPipeline nothing(RenderPipeline pipeline, Layout layout) {
      ColorTargetState[] targets = new ColorTargetState[layout.colors];
      Arrays.fill(targets, NOTHING);
      DepthStencilState depth = pipeline.getDepthStencilState() == null ? null : new DepthStencilState(CompareOp.NEVER_PASS, false);
      return this.compile(pipeline, this.add(Program.NO_VERTEX), this.add(Program.NO_FRAGMENT), NO_DEFINES, List.of(), targets, depth, false, layout);
   }

   public CompiledRenderPipeline screen(Program program, Layout layout, boolean opaque) {
      UniformTable table = this.pack.uniforms.table;
      VertexFeed feed = VertexFeed.screen();
      Identifier vertex = this.add(program.vertexText(table, feed, 0));
      Identifier fragment = this.add(program.fragmentText(table, feed, layout.slots, opaque ? -1.0F : 0.0F, 0));
      return this.compile(null, vertex, fragment, NO_DEFINES, this.bindings(null, program), this.targets(program, layout, blend(this.pack, program.name, program.name, null)), null, false, layout);
   }

   public CompiledRenderPipeline horizon(Program program, Layout layout) {
      UniformTable table = this.pack.uniforms.table;
      VertexFeed feed = VertexFeed.box();
      int stage = RenderStage.SKY.ordinal();
      Identifier vertex = this.add(program.vertexText(table, feed, stage));
      Identifier fragment = this.add(program.fragmentText(table, feed, layout.slots, 0.0F, stage));
      RenderPipeline pipeline = new RenderPipeline(
         this.next(), Map.of(ShaderType.VERTEX, vertex, ShaderType.FRAGMENT, fragment), NO_DEFINES, this.bindings(null, program), this.targets(program, layout, null), null,
         PolygonMode.FILL, false, new VertexFormat[0], PrimitiveTopology.TRIANGLE_STRIP, 0
      );
      return this.cache.get(pipeline, layout.pass.subpass(0));
   }

   public CompiledRenderPipeline plain(String fragmentText, Layout layout, String... samplers) {
      Identifier vertex = this.add(Program.PLAIN_VERTEX), fragment = this.add(fragmentText);
      BindGroupLayout.Builder bindings = BindGroupLayout.builder().withUniform(UniformTable.BLOCK, UniformType.UNIFORM_BUFFER);
      for (String sampler : samplers) {
         bindings.withUniform(sampler, UniformType.COMBINED_IMAGE_SAMPLER);
      }
      ColorTargetState[] targets = new ColorTargetState[layout.colors];
      Arrays.fill(targets, ColorTargetState.DEFAULT);
      return this.compile(null, vertex, fragment, NO_DEFINES, List.of(bindings.build()), targets, null, false, layout);
   }

   private Identifier next() {
      return Identifier.fromNamespaceAndPath("titanium", "pack/" + this.count++);
   }

   private Identifier add(String text) {
      Identifier id = this.next();
      this.texts.put(id, text);
      return id;
   }

   private List<BindGroupLayout> bindings(RenderPipeline pipeline, Program program) {
      Map<String, BindGroupLayout.UniformDescription> all = new LinkedHashMap<>();
      if (pipeline != null) {
         BindGroupLayout.flattenUniforms(pipeline.getBindGroupLayouts()).forEach(uniform -> all.put(uniform.name(), uniform));
      }
      for (String block : new String[]{UniformTable.BLOCK, "Globals", "DynamicTransforms"}) {
         all.putIfAbsent(block, new BindGroupLayout.UniformDescription(block, UniformType.UNIFORM_BUFFER));
      }
      List<String> samplers = new ArrayList<>(List.of("titanium_White", "titanium_CenterDepth", "titanium_BlockIds", "GlintSampler", "Sampler1", Samplers.ALBEDO, Samplers.LIGHTMAP));
      if (program != null) {
         samplers.addAll(program.vertex.samplers.keySet());
         samplers.addAll(program.fragment.samplers.keySet());
      }
      for (String sampler : samplers) {
         all.putIfAbsent(sampler, new BindGroupLayout.UniformDescription(sampler, UniformType.COMBINED_IMAGE_SAMPLER));
      }
      return List.of(new BindGroupLayout(List.copyOf(all.values())));
   }

   private CompiledRenderPipeline compile(
      RenderPipeline base, Identifier vertex, Identifier fragment, ShaderDefines defines, List<BindGroupLayout> bindings, ColorTargetState[] targets,
      DepthStencilState depth, boolean cull, Layout layout
   ) {
      RenderPipeline pipeline = new RenderPipeline(
         this.next(), Map.of(ShaderType.VERTEX, vertex, ShaderType.FRAGMENT, fragment), defines, bindings, targets, depth,
         base == null ? PolygonMode.FILL : base.getPolygonMode(), cull, base == null ? new VertexFormat[0] : base.getVertexFormatBindings().toArray(VertexFormat[]::new),
         base == null ? PrimitiveTopology.TRIANGLES : base.getPrimitiveTopology(), base == null ? 0 : base.pushConstantSize()
      );
      CompiledRenderPipeline result = this.cache.get(pipeline, layout.pass.subpass(0));
      if (result == null) {
         TitaniumCore.LOGGER.warn("A shader of the pack {} did not compile{}", this.pack.name, base == null ? "" : " for " + base.getLocation());
      }
      return result;
   }

   private static DepthStencilState flipped(DepthStencilState state) {
      if (state == null) {
         return null;
      }
      CompareOp test = switch (state.depthTest()) {
         case GREATER_THAN_OR_EQUAL -> CompareOp.LESS_THAN_OR_EQUAL;
         case GREATER_THAN -> CompareOp.LESS_THAN;
         case LESS_THAN_OR_EQUAL -> CompareOp.GREATER_THAN_OR_EQUAL;
         case LESS_THAN -> CompareOp.GREATER_THAN;
         default -> state.depthTest();
      };
      return new DepthStencilState(test, state.writeDepth(), -state.depthBiasScaleFactor(), -state.depthBiasConstant());
   }

   public static final class Layout {
      public final RenderPassLayout pass;
      public final Map<Integer, Integer> slots = new HashMap<>();
      public final List<GpuFormat> formats;
      public final int colors;

      public Layout(String name, List<Integer> targets, List<GpuFormat> formats, GpuFormat depth) {
         this.formats = List.copyOf(formats);
         this.colors = formats.size();
         for (int i = 0; i < targets.size(); i++) {
            this.slots.put(targets.get(i), i);
         }
         RenderPassLayout.Builder builder = RenderPassLayout.builder(name);
         RenderPassLayout.Builder.Subpass subpass = builder.withSubpass(name);
         for (GpuFormat format : formats) {
            subpass.withColorAttachment(builder.withAttachment(format));
         }
         if (depth != null) {
            subpass.withDepthAttachment(builder.withAttachment(depth));
         }
         this.pass = builder.build();
      }
   }
}
