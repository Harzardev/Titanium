package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.StagingBuffer;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionRenderDispatcher.class)
abstract class SectionRenderDispatcherMixin {
   @Unique
   private static final int TITANIUM$CORNERS = 4;

   @WrapOperation(
      method = "lambda$new$0",
      at = @At(
         value = "NEW", target = "(Ljava/lang/String;IIILcom/mojang/blaze3d/vertex/StagingBuffer;)Lcom/mojang/blaze3d/vertex/UberGpuBuffer;", ordinal = 0
      )
   )
   private UberGpuBuffer<SectionMesh> titanium$readable(
      String name, int usage, int size, int alignment, StagingBuffer staging, Operation<UberGpuBuffer<SectionMesh>> original
   ) {
      return original.call(name, usage | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER, size, alignment * TITANIUM$CORNERS, staging);
   }
}
