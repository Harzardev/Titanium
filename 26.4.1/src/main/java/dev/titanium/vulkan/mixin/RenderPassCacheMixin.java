package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.RenderPassCache;
import dev.titanium.core.config.Option;
import java.nio.LongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkRenderPassCreateInfo2;
import org.lwjgl.vulkan.VkSubpassDependency2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderPassCache.class)
abstract class RenderPassCacheMixin {
   @Unique
   private static final int TITANIUM$STAGES = VK10.VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT
      | VK10.VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT | VK10.VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT;
   @Unique
   private static final int TITANIUM$ACCESS = VK10.VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT | VK10.VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT;

   @WrapOperation(
      method = "getRenderPass(Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout;Lcom/mojang/renderpearl/backend/vulkan/RenderPassCache$PermutationKey;)J",
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/vulkan/VK12;vkCreateRenderPass2(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkRenderPassCreateInfo2;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"
      )
   )
   private int titanium$create(VkDevice device, VkRenderPassCreateInfo2 info, VkAllocationCallbacks callbacks, LongBuffer pointer, Operation<Integer> original) {
      if (!Option.BARRIER_COALESCING.on()) {
         return original.call(device, info, callbacks, pointer);
      }
      try (MemoryStack stack = MemoryStack.stackPush()) {
         VkSubpassDependency2.Buffer existing = info.pDependencies();
         int inner = existing == null ? 0 : existing.remaining();
         int subpasses = info.subpassCount();
         VkSubpassDependency2.Buffer all = VkSubpassDependency2.calloc(inner + subpasses * 2, stack);
         for (int i = 0; i < inner; i++) {
            all.get(i).set(existing.get(i));
         }
         for (int i = 0; i < subpasses; i++) {
            all.get(inner + i * 2)
               .sType$Default()
               .srcSubpass(VK10.VK_SUBPASS_EXTERNAL)
               .dstSubpass(i)
               .srcStageMask(TITANIUM$STAGES)
               .dstStageMask(TITANIUM$STAGES)
               .dstAccessMask(TITANIUM$ACCESS);
            all.get(inner + i * 2 + 1)
               .sType$Default()
               .srcSubpass(i)
               .dstSubpass(VK10.VK_SUBPASS_EXTERNAL)
               .srcStageMask(TITANIUM$STAGES)
               .dstStageMask(TITANIUM$STAGES);
         }
         info.pDependencies(all);
         return original.call(device, info, callbacks, pointer);
      }
   }
}
