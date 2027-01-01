package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import dev.titanium.render.LateSky;
import dev.titanium.vulkan.FrontPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FrontendRenderPass.class)
abstract class FrontendRenderPassMixin implements FrontPass {
   @Shadow
   @Final
   private RenderPassBackend backend;
   @Shadow
   private FrontendRenderPipeline boundPipeline;

   @Override
   public RenderPassBackend titanium$backend() {
      return this.backend;
   }

   @Override
   public boolean titanium$isUsed() {
      return this.boundPipeline != null;
   }

   @Override
   public void titanium$forgetPipeline() {
      this.boundPipeline = null;
   }

   @Inject(method = "setPipeline", at = @At("HEAD"), cancellable = true)
   private void titanium$setPipeline(CompiledRenderPipeline pipeline, CallbackInfo ci) {
      if (LateSky.target() != null) {
         LateSky.check(this, pipeline);
      }
      if (pipeline != null && (Object) pipeline == this.boundPipeline) {
         ci.cancel();
      }
   }
}
