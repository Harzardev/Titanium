package dev.titanium.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.lwjgl.vulkan.VkCommandBuffer;

public interface PassState {
   VulkanDevice titanium$device();

   VkCommandBuffer titanium$commands();

   void titanium$invalidate();

   void titanium$depthRange(float nearest, float farthest);
}
