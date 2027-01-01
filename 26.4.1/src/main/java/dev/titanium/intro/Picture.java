package dev.titanium.intro;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;

public final class Picture {
   private static final int LARGEST = 8192;
   private static final Vector4f BLACK = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
   private static final RenderPipeline PIPELINE = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("titanium", "pipeline/resample"))
      .withVertexShader(Identifier.fromNamespaceAndPath("titanium", "core/upscale"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("titanium", "core/resample"))
      .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withColorTargetState(ColorTargetState.DEFAULT)
      .build();
   private static RenderTarget target;
   private static boolean active;
   private static boolean broken;
   private static float across = 1.0F;
   private static float down = 1.0F;

   private Picture() {
   }

   public static RenderTarget current() {
      return active ? target : null;
   }

   public static void begin(RenderTarget main) {
      Overlay overlay = Minecraft.getInstance().gui.overlay();
      Intro.cleanUp(overlay);
      int lines = QualityOfLife.INTRO_RESOLUTION.get().lines;
      if (broken || lines == 0 || lines == main.height || !(overlay instanceof Intro intro)) {
         release();
         return;
      }
      int width = Math.round((float) main.width * lines / main.height), height = lines;
      if (width > LARGEST) {
         height = Math.max(1, Math.round((float) height * LARGEST / width));
         width = LARGEST;
      }
      try {
         if (target == null) {
            target = new TextureTarget("Titanium intro", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
         } else if (target.width != width || target.height != height) {
            target.resize(width, height);
         }
         across = (float) width / main.width;
         down = (float) height / main.height;
         RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(), BLACK, target.getDepthTexture(), 0.0);
         if (intro.isLeaving()) {
            copy(main.getColorTextureView(), target.getColorTextureView());
         }
         active = true;
      } catch (RuntimeException e) {
         fail(e);
      }
   }

   public static void end(RenderTarget main) {
      if (!active) {
         return;
      }
      active = false;
      try {
         copy(target.getColorTextureView(), main.getColorTextureView());
      } catch (RuntimeException e) {
         fail(e);
      }
   }

   private static void fail(RuntimeException e) {
      broken = true;
      release();
      TitaniumCore.LOGGER.error("The intro resolution stopped working, the intro now uses the size of the window", e);
   }

   public static int across(int x) {
      return active ? Math.round(x * across) : x;
   }

   public static int down(int y) {
      return active ? Math.round(y * down) : y;
   }

   private static void copy(GpuTextureView from, GpuTextureView to) {
      try (RenderPass pass = RenderSystem.getDevice()
            .createCommandEncoder()
            .createRenderPass(() -> "Titanium intro picture", RenderPassLayouts.COLOR_ONLY, to)) {
         pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
         pass.setUniform("InSampler", from, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
         pass.draw(3, 1, 0, 0);
      }
   }

   private static void release() {
      if (target != null) {
         target.destroyBuffers();
         target = null;
      }
   }
}
