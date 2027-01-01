package dev.titanium.mixin.shaders;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.titanium.shaders.Shaders;
import dev.titanium.shaders.glsl.VertexFeed;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkSectionsToRender.DrawIndirect.class)
abstract class DrawIndirectMixin {
   @WrapOperation(
      method = "render",
      at = @At(
         value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;setVertexBuffer(ILcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V",
         ordinal = 1
      )
   )
   private void titanium$corners(RenderPass pass, int slot, GpuBufferSlice buffer, Operation<Void> original) {
      original.call(pass, slot, buffer);
      if (Shaders.isActive()) {
         pass.setUniform(VertexFeed.TERRAIN_BUFFER, buffer);
      }
   }
}
