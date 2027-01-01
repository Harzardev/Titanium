package dev.titanium.mixin.render;

import com.mojang.blaze3d.vertex.MeshData;
import dev.titanium.core.geometry.FaceBins;
import dev.titanium.render.BinnedMesh;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MeshData.class)
abstract class MeshDataMixin implements BinnedMesh {
   @Unique
   private FaceBins titanium$bins;

   @Unique
   private ByteBuffer titanium$corners;

   @Override
   public void titanium$setCorners(ByteBuffer corners) {
      this.titanium$corners = corners;
   }

   @Inject(method = "vertexBuffer", at = @At("HEAD"), cancellable = true)
   private void titanium$compact(CallbackInfoReturnable<ByteBuffer> cir) {
      if (this.titanium$corners != null) {
         cir.setReturnValue(this.titanium$corners);
      }
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void titanium$free(CallbackInfo ci) {
      MemoryUtil.memFree(this.titanium$corners);
      this.titanium$corners = null;
   }

   @Override
   public FaceBins titanium$bins() {
      return this.titanium$bins;
   }

   @Override
   public void titanium$setBins(FaceBins bins) {
      this.titanium$bins = bins;
   }
}
