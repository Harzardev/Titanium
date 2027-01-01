package dev.titanium.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;

public final class ResolutionScale {
   private static final int FULL = 100;
   private static final int SMALLEST = 64;
   private static final float SOFTEST = 0.25F;
   private static final float SHARPEST = 1.25F;
   private static final Map<Integer, RenderPipeline> PIPELINES = new HashMap<>();
   private static RenderTarget small;
   private static boolean active;
   private static boolean broken;

   private ResolutionScale() {
   }

   public static RenderTarget current() {
      return active ? small : null;
   }

   public static void begin(RenderTarget main) {
      int percent = QualityOfLife.RESOLUTION.get();
      if (percent >= FULL || broken) {
         release();
         return;
      }
      int width = Math.max(SMALLEST, Math.round(main.width * percent / 100.0F)), height = Math.max(SMALLEST, Math.round(main.height * percent / 100.0F));
      if (small == null) {
         small = new TextureTarget("Titanium scaled world", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
      } else if (small.width != width || small.height != height) {
         small.resize(width, height);
      }
      active = true;
   }

   public static void end(RenderTarget main) {
      if (!active) {
         return;
      }
      active = false;
      try (RenderPass pass = RenderSystem.getDevice()
            .createCommandEncoder()
            .createRenderPass(() -> "Titanium upscale", RenderPassLayouts.COLOR_ONLY, main.getColorTextureView())) {
         pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline(), pass.activeSubpass()));
         pass.setUniform("InSampler", small.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
         pass.draw(3, 1, 0, 0);
      } catch (RuntimeException e) {
         broken = true;
         TitaniumCore.LOGGER.error("The resolution scale stopped working and is off until the next start", e);
      }
   }

   private static void release() {
      if (small != null) {
         small.destroyBuffers();
         small = null;
      }
   }

   private static RenderPipeline pipeline() {
      return PIPELINES.computeIfAbsent(QualityOfLife.SHARPNESS.get(), sharpness -> RenderPipeline.builder()
         .withLocation(Identifier.fromNamespaceAndPath("titanium", "pipeline/upscale_" + sharpness))
         .withVertexShader(Identifier.fromNamespaceAndPath("titanium", "core/upscale"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("titanium", "core/upscale"))
         .withShaderDefine("SHARPNESS", SOFTEST + (SHARPEST - SOFTEST) * sharpness / 100.0F)
         .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withColorTargetState(ColorTargetState.DEFAULT)
         .build());
   }
}
