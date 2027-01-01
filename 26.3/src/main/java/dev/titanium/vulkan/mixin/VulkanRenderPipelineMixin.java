package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import dev.titanium.vulkan.DescriptorTemplate;
import dev.titanium.vulkan.TemplateHolder;
import dev.titanium.vulkan.TitaniumVulkan;
import java.util.List;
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
   private List<BindGroupLayout.UniformDescription> uniforms;
   @Unique
   private DescriptorTemplate titanium$template;

   @Inject(method = "<init>", at = @At("RETURN"))
   private void titanium$init(CallbackInfo ci) {
      if (TitaniumVulkan.pushDescriptors() && this.uniforms.size() <= TitaniumVulkan.MAX_PUSH_DESCRIPTORS) {
         this.titanium$template = new DescriptorTemplate(this.uniforms);
      }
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
