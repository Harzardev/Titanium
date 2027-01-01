package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import dev.titanium.core.TitaniumCore;
import dev.titanium.vulkan.DirectDraws;
import dev.titanium.vulkan.FramebufferCache;
import dev.titanium.vulkan.FramebufferCacheHolder;
import dev.titanium.vulkan.TitaniumVulkan;
import org.lwjgl.vulkan.VkDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanDevice.class)
abstract class VulkanDeviceMixin implements FramebufferCacheHolder {
   @Unique
   private final FramebufferCache titanium$framebuffers = new FramebufferCache();

   @Inject(method = "<init>", at = @At("RETURN"))
   private void titanium$init(CallbackInfo ci, @Local(argsOnly = true) FeatureSet features, @Local(argsOnly = true) VkDevice device) {
      boolean push = features.contains(TitaniumVulkan.PUSH_DESCRIPTOR_FEATURESET) && device.getCapabilities().vkCmdPushDescriptorSetKHR != 0L;
      TitaniumVulkan.setPushDescriptors(push);
      TitaniumVulkan.setShaderPacks(features.contains(TitaniumVulkan.SHADER_PACK_FEATURESET));
      TitaniumVulkan.setSectionTests(push && features.contains(TitaniumVulkan.SECTION_TEST_FEATURESET));
      DirectDraws.setPreferred(((VulkanDevice) (Object) this).getDeviceInfo().vendorName().equals("INTEL"));
      TitaniumCore.LOGGER.info("Vulkan push descriptors {}", push ? "enabled" : "unavailable");
   }

   @Override
   public FramebufferCache titanium$framebuffers() {
      return this.titanium$framebuffers;
   }
}
