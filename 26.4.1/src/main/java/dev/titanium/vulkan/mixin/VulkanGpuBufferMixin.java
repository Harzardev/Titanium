package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import dev.titanium.vulkan.ViewCache;
import dev.titanium.vulkan.ViewCacheHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanGpuBuffer.Direct.class)
abstract class VulkanGpuBufferMixin implements ViewCacheHolder {
   @Shadow
   @Final
   protected VulkanDevice device;
   @Unique
   private ViewCache titanium$views;

   @Override
   public ViewCache titanium$viewCache() {
      ViewCache views = this.titanium$views;
      if (views == null) {
         views = new ViewCache();
         this.titanium$views = views;
      }
      return views;
   }

   @Inject(method = "destroy", at = @At("HEAD"))
   private void titanium$destroy(CallbackInfo ci) {
      if (this.titanium$views != null) {
         this.titanium$views.destroy(this.device);
      }
   }
}
