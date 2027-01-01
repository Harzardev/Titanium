package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import dev.titanium.vulkan.DescriptorTemplate;
import dev.titanium.vulkan.TemplateHolder;
import dev.titanium.vulkan.TitaniumVulkan;
import java.nio.LongBuffer;
import java.util.List;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanRenderPipeline.class)
abstract class VulkanRenderPipelineMixin implements TemplateHolder {
   @Shadow
   @Final
   private List<CompiledRenderPipeline.CreateInfo.Uniform> uniforms;
   @Unique
   private DescriptorTemplate titanium$template;

   @Inject(method = "<init>", at = @At("RETURN"))
   private void titanium$init(CallbackInfo ci) {
      if (TitaniumVulkan.pushDescriptors() && this.uniforms.size() <= TitaniumVulkan.MAX_PUSH_DESCRIPTORS) {
         this.titanium$template = new DescriptorTemplate(this.uniforms);
      }
   }

   @WrapOperation(
      method = "compile",
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/vulkan/VK12;vkCreateDescriptorSetLayout(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkDescriptorSetLayoutCreateInfo;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"
      )
   )
   private static int titanium$layout(VkDevice device, VkDescriptorSetLayoutCreateInfo info, VkAllocationCallbacks callbacks, LongBuffer pointer, Operation<Integer> original) {
      if (TitaniumVulkan.pushDescriptors() && info.bindingCount() <= TitaniumVulkan.MAX_PUSH_DESCRIPTORS) {
         info.flags(info.flags() | 1);
      }
      return original.call(device, info, callbacks, pointer);
   }

   @Inject(method = "destroy", at = @At("RETURN"))
   private void titanium$destroy(CallbackInfo ci) {
      if (this.titanium$template != null) {
         this.titanium$template.free();
         this.titanium$template = null;
      }
   }

   @Override
   public DescriptorTemplate titanium$template() {
      return this.titanium$template;
   }
}
