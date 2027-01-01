package dev.titanium.vulkan;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkViewport;

public final class OpenPass {
   private static RenderPassDescriptor descriptor;

   private OpenPass() {
   }

   public static RenderPassDescriptor descriptor() {
      return descriptor;
   }

   public static void set(RenderPassDescriptor opened) {
      descriptor = opened;
   }

   public static void viewport(RenderPass pass, int x, int y, int width, int height) {
      PassState state = (PassState) ((FrontPass) pass).titanium$backend();
      try (MemoryStack stack = MemoryStack.stackPush()) {
         VK10.vkCmdSetViewport(state.titanium$commands(), 0, VkViewport.calloc(1, stack).x(x).y(y).width(width).height(height).minDepth(0.0F).maxDepth(1.0F));
      }
   }
}
