package dev.titanium.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendEquation;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.BlendOp;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import dev.titanium.core.config.Switches;
import dev.titanium.shaders.Shaders;
import dev.titanium.vulkan.FrontPass;
import dev.titanium.vulkan.PassState;
import dev.titanium.vulkan.TitaniumVulkan;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;

public final class LateSky {
   private static final DepthStencilState BEHIND = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final BlendEquation KEEP = new BlendEquation(BlendFactor.ZERO, BlendFactor.ONE, BlendOp.ADD);
   private static final Map<RenderPipeline, RenderPipeline> TWINS = new IdentityHashMap<>();
   private static final Map<RenderPipeline, RenderPipeline> EARLY = new IdentityHashMap<>();
   private static Runnable pending;
   private static RenderPass target;
   private static CompiledRenderPipeline expected;

   private LateSky() {
   }

   public static boolean postpone(Runnable sky) {
      if (!Switches.lateSky || !Switches.fastList || Shaders.isActive() || !TitaniumVulkan.sectionTests() || ForeignSky.isPresent()) {
         return false;
      }
      pending = sky;
      return true;
   }

   public static void forget() {
      pending = null;
   }

   public static void beforeTerrain(RenderPass pass) {
      if (pending != null && ((FrontPass) pass).titanium$isUsed()) {
         ForeignSky.found("drawn before the terrain");
      }
   }

   public static void draw(RenderPass pass) {
      Runnable sky = pending;
      if (sky == null) {
         return;
      }
      pending = null;
      PassState state = (PassState) ((FrontPass) pass).titanium$backend();
      state.titanium$depthRange(0.0F, 0.0F);
      GpuBufferSlice fog = RenderSystem.getShaderFog();
      target = pass;
      try {
         sky.run();
      } finally {
         target = null;
         expected = null;
         RenderSystem.setShaderFog(fog);
         RenderSystem.bindDefaultUniforms(pass);
         state.titanium$depthRange(0.0F, 1.0F);
      }
   }

   public static CompiledRenderPipeline expect(CompiledRenderPipeline pipeline) {
      expected = pipeline;
      return pipeline;
   }

   public static void check(Object pass, CompiledRenderPipeline pipeline) {
      if (pass == target && pipeline != expected) {
         ForeignSky.found("unknown pipeline");
      }
   }

   public static RenderPass target() {
      return target;
   }

   public static RenderPipeline behind(RenderPipeline pipeline) {
      return target == null
         ? EARLY.computeIfAbsent(pipeline, original -> twin(original, "early/", original.getDepthStencilState()))
         : TWINS.computeIfAbsent(pipeline, original -> twin(original, "behind/", BEHIND));
   }

   private static ColorTargetState opaque(ColorTargetState state) {
      if (state == null || state.blendFunction().isEmpty()) {
         return state;
      }
      return new ColorTargetState(Optional.of(new BlendFunction(state.blendFunction().get().color(), KEEP)), state.format(), state.writeMask());
   }

   private static RenderPipeline twin(RenderPipeline pipeline, String folder, DepthStencilState depth) {
      return new RenderPipeline(
         Identifier.fromNamespaceAndPath("titanium", folder + pipeline.getLocation().getPath()), pipeline.getShaders(), pipeline.getShaderDefines(),
         pipeline.getBindGroupLayouts(), pipeline.getColorTargetStates().stream().map(LateSky::opaque).toArray(ColorTargetState[]::new), depth, pipeline.getPolygonMode(), pipeline.isCull(),
         pipeline.getVertexFormatBindings().toArray(VertexFormat[]::new), pipeline.getPrimitiveTopology(), pipeline.pushConstantSize(), pipeline.getSortKey()
      );
   }
}
