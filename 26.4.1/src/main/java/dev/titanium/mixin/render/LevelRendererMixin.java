package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.core.config.Switches;
import dev.titanium.core.math.ViewPlanes;
import dev.titanium.far.FarTerrain;
import dev.titanium.render.EntityCuller;
import dev.titanium.render.FrameView;
import dev.titanium.render.LateSky;
import dev.titanium.render.TerrainDrawList;
import dev.titanium.render.TerrainPipelines;
import dev.titanium.shaders.Shaders;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.util.Util;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = LevelRenderer.class, priority = 100)
abstract class LevelRendererMixin {
   @Shadow
   @Final
   private TextureManager textureManager;
   @Shadow
   @Final
   private LevelRenderState levelRenderState;
   @Shadow
   @Final
   private OptionsRenderState optionsRenderState;
   @Shadow
   @Final
   private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
   @Shadow
   private SectionRenderDispatcher sectionRenderDispatcher;
   @Shadow
   @Final
   private GameRenderer gameRenderer;
   @Shadow
   private ViewArea viewArea;

   @WrapOperation(
      method = "executeSolid",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/textures/GpuSampler;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;ZZ)V"
      )
   )
   private void titanium$solid(
      ChunkSectionsToRender sections, ChunkSectionLayerGroup group, RenderPass pass, GpuSampler sampler, GpuTextureView atlas,
      ChunkSectionsToRender.ImprovedFogTextures fog, boolean wireframe, boolean waterMask, Operation<Void> original
   ) {
      LateSky.beforeTerrain(pass);
      original.call(sections, group, pass, sampler, atlas, fog, wireframe, waterMask);
      ChunkSectionsToRender rest = TerrainDrawList.get().afterOpaque(sections, pass);
      if (rest != null) {
         rest.renderGroup(group, pass, sampler, atlas, fog, wireframe, waterMask);
      }
      FarTerrain.draw(pass);
      EntityCuller.get().test(pass);
      LateSky.draw(pass);
   }

   @WrapOperation(
      method = "lambda$addMainPass$0",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/SkyRenderer;render(Lnet/minecraft/client/renderer/state/level/SkyRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;Lorg/joml/Vector4f;)V"
      )
   )
   private void titanium$sky(SkyRenderer sky, SkyRenderState state, RenderPass pass, Vector4f fogColor, Operation<Void> original) {
      if (!LateSky.postpone(later -> original.call(sky, state, later, fogColor))) {
         original.call(sky, state, pass, fogColor);
      }
   }

   @Inject(method = "prepareChunkRendersIndirect", at = @At("HEAD"), cancellable = true)
   private void titanium$prepare(Matrix4fc modelView, boolean ordered, CallbackInfoReturnable<ChunkSectionsToRender> cir) {
      LateSky.forget();
      if (!Switches.fastList) {
         return;
      }
      RenderTarget target = this.gameRenderer.mainRenderTarget();
      GpuTextureView atlas = this.textureManager.getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
      int atlasWidth = atlas.getWidth(0), atlasHeight = atlas.getHeight(0);
      GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTerrainTransform(modelView, atlasWidth, atlasHeight);
      ViewPlanes planes = FrameView.consume(modelView, target.width, target.height);
      GpuBufferSlice fast = null;
      if (Switches.shaders && !Shaders.isActive() && planes.isValid() && TerrainPipelines.usable()) {
         fast = RenderSystem.getDynamicUniforms().writeTerrainTransform(FrameView.product(modelView), atlasWidth, atlasHeight);
      }
      cir.setReturnValue(
         TerrainDrawList.get()
            .build(
               this.sectionRenderDispatcher, this.visibleSections, this.levelRenderState.cameraRenderState.pos, planes, transform, fast,
               this.optionsRenderState.textureFiltering == TextureFilteringMethod.RGSS,
               Util.getMillis(), FarTerrain.isActive() ? 0L : Util.toMillis(this.optionsRenderState.chunkSectionFadeInTime), ordered
            )
      );
      FarTerrain.prepare(this.viewArea, this.levelRenderState.cameraRenderState.pos, planes, transform);
   }
}
