package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import dev.titanium.vulkan.DescriptorTemplate;
import dev.titanium.vulkan.DirectDraws;
import dev.titanium.vulkan.PassState;
import dev.titanium.vulkan.TemplateHolder;
import it.unimi.dsi.fastutil.objects.ReferenceList;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkViewport;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanRenderPass.class)
abstract class VulkanRenderPassMixin implements PassState {
   @Shadow
   @Final
   private VulkanDevice device;
   @Shadow
   @Final
   private VkCommandBuffer commandBuffer;
   @Shadow
   protected VulkanRenderPipeline pipeline;
   @Shadow
   private boolean anyDescriptorDirty;
   @Shadow
   @Final
   protected ReferenceList<Object> uniforms;
   @Shadow
   @Final
   private int outputWidth;
   @Shadow
   @Final
   private int outputHeight;
   @Unique
   private VulkanRenderPipeline titanium$pushed;

   @Override
   public VulkanDevice titanium$device() {
      return this.device;
   }

   @Override
   public VkCommandBuffer titanium$commands() {
      return this.commandBuffer;
   }

   @Override
   public void titanium$invalidate() {
      this.pipeline = null;
      this.titanium$pushed = null;
      this.anyDescriptorDirty = true;
   }

   @Override
   public void titanium$depthRange(float nearest, float farthest) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         VkViewport.Buffer viewport = VkViewport.calloc(1, stack).width(this.outputWidth).height(this.outputHeight).minDepth(nearest).maxDepth(farthest);
         VK12.vkCmdSetViewport(this.commandBuffer, 0, viewport);
      }
   }

   @Shadow
   private void pushDescriptors() {
      throw new AssertionError();
   }

   @Inject(method = "drawIndexedIndirect", at = @At("HEAD"), cancellable = true)
   private void titanium$direct(GpuBufferSlice commands, int count, CallbackInfo ci) {
      if (DirectDraws.covers(commands)) {
         this.pushDescriptors();
         DirectDraws.draw(this.commandBuffer, commands, count);
         ci.cancel();
      }
   }

   @Inject(method = "pushDescriptors", at = @At("HEAD"), cancellable = true)
   private void titanium$push(CallbackInfo ci) {
      if (!this.anyDescriptorDirty) {
         ci.cancel();
         return;
      }
      VulkanRenderPipeline pipeline = this.pipeline;
      if (pipeline == null) {
         return;
      }
      DescriptorTemplate template = ((TemplateHolder) (Object) pipeline).titanium$template();
      if (template == null) {
         this.titanium$pushed = null;
         return;
      }
      boolean full = this.titanium$pushed != pipeline;
      int count = template.update(this.device, this.uniforms, full);
      if (count != 0) {
         KHRPushDescriptor.nvkCmdPushDescriptorSetKHR(this.commandBuffer, 0, pipeline.pipelineLayout(), 0, count, template.address(full));
      }
      this.titanium$pushed = pipeline;
      this.anyDescriptorDirty = false;
      ci.cancel();
   }
}
