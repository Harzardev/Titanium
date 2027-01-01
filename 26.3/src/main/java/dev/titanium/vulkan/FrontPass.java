package dev.titanium.vulkan;

import com.mojang.renderpearl.backend.api.RenderPassBackend;

public interface FrontPass {
   RenderPassBackend titanium$backend();

   void titanium$forgetPipeline();

   boolean titanium$isUsed();
}
