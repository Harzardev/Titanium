package dev.titanium.vulkan;

import com.mojang.renderpearl.api.commands.RenderPassDescriptor;

public interface ActivePass {
   RenderPassDescriptor titanium$descriptor();

   long titanium$framebuffer();

   void titanium$requestHostRead();
}
