package dev.titanium.vulkan;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import java.util.OptionalDouble;

public final class CompareSampler {
   private static boolean creating;

   private CompareSampler() {
   }

   public static GpuSampler create(AddressMode mode, FilterMode filter) {
      creating = true;
      try {
         return RenderSystem.getDevice().createSampler(mode, mode, filter, filter, 1, OptionalDouble.of(0.0));
      } finally {
         creating = false;
      }
   }

   public static boolean isCreating() {
      return creating;
   }
}
