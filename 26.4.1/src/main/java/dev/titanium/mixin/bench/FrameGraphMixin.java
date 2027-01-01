package dev.titanium.mixin.bench;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import dev.titanium.bench.Benchmark;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LevelRenderer.class)
abstract class FrameGraphMixin {
   @ModifyArg(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;execute(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder$Inspector;)V"
      ),
      require = 0
   )
   private FrameGraphBuilder.Inspector titanium$inspect(FrameGraphBuilder.Inspector inspector) {
      return Benchmark.inspect(inspector);
   }
}
