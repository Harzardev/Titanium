package dev.titanium.vulkan;

import dev.titanium.core.gpu.BarrierPlanner;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK13;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkMemoryBarrier2;

public final class Barriers {
   private Barriers() {
   }

   public static void emit(VkCommandBuffer commands, BarrierPlanner plan) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         emit(stack, commands, plan.sourceStage, plan.sourceAccess, plan.targetStage, plan.targetAccess);
      }
   }

   public static void hostRead(VkCommandBuffer commands) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         emit(
            stack, commands, VK13.VK_PIPELINE_STAGE_2_FRAGMENT_SHADER_BIT, VK13.VK_ACCESS_2_SHADER_STORAGE_WRITE_BIT,
            VK13.VK_PIPELINE_STAGE_2_HOST_BIT | VK13.VK_PIPELINE_STAGE_2_FRAGMENT_SHADER_BIT,
            VK13.VK_ACCESS_2_HOST_READ_BIT | VK13.VK_ACCESS_2_SHADER_STORAGE_WRITE_BIT
         );
      }
   }

   static void emit(MemoryStack stack, VkCommandBuffer commands, long sourceStage, long sourceAccess, long targetStage, long targetAccess) {
      VkMemoryBarrier2.Buffer memory = VkMemoryBarrier2.calloc(1, stack)
         .sType$Default()
         .srcStageMask(sourceStage)
         .srcAccessMask(sourceAccess)
         .dstStageMask(targetStage)
         .dstAccessMask(targetAccess);
      KHRSynchronization2.vkCmdPipelineBarrier2KHR(commands, VkDependencyInfo.calloc(stack).sType$Default().pMemoryBarriers(memory));
   }
}
