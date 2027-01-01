package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import dev.titanium.vulkan.FrontDevice;
import dev.titanium.vulkan.VolumeTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(FrontendGpuDevice.class)
abstract class FrontendGpuDeviceMixin implements FrontDevice {
   @Shadow
   @Final
   private GpuDeviceBackend backend;

   @WrapMethod(method = "verifyTextureCreationArgs")
   private void titanium$verify(int usage, int width, int height, int depthOrLayers, int mipLevels, Operation<Void> original) {
      original.call(usage, width, height, VolumeTexture.isCreating() ? 1 : depthOrLayers, mipLevels);
   }

   @Override
   public GpuDeviceBackend titanium$backend() {
      return this.backend;
   }
}
