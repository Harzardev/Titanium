package dev.titanium.vulkan;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;

public interface VolumeTexture {
   boolean titanium$isVolume();

   static GpuTexture create(String label, GpuFormat format, int width, int height, int depth) {
      State.creating = true;
      try {
         return RenderSystem.getDevice().createTexture(label, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, format, width, height, depth, 1);
      } finally {
         State.creating = false;
      }
   }

   static boolean isCreating() {
      return State.creating;
   }

   final class State {
      private static boolean creating;

      private State() {
      }
   }
}
