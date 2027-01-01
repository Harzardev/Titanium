package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import dev.titanium.render.FastTerrain;
import dev.titanium.render.TerrainPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.oit.OitStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkSectionsToRender.DrawIndirect.class)
abstract class DrawIndirectMixin implements FastTerrain {
   @Unique
   private GpuBufferSlice titanium$transform;
   @Unique
   private boolean titanium$supersampled;

   @Override
   public void titanium$fastTransform(GpuBufferSlice transform, boolean supersampled) {
      this.titanium$transform = transform;
      this.titanium$supersampled = supersampled;
   }

   @WrapOperation(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"
      )
   )
   private CompiledRenderPipeline titanium$pipeline(
      RenderPipeline pipeline, RenderPassLayout.Subpass subpass, Operation<CompiledRenderPipeline> original, @Local(argsOnly = true) RenderPass pass,
      @Local(argsOnly = true) OitStage stage
   ) {
      if (this.titanium$transform == null) {
         return original.call(pipeline, subpass);
      }
      CompiledRenderPipeline fast = stage != null ? null : TerrainPipelines.find(pipeline, subpass, this.titanium$supersampled);
      pass.setUniform("TerrainUniform", fast != null ? this.titanium$transform : ((ChunkSectionsToRender) (Object) this).terrainTransformUBO);
      return fast != null ? fast : original.call(pipeline, subpass);
   }
}
