package dev.titanium.render;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;

public interface FastTerrain {
   void titanium$fastTransform(GpuBufferSlice transform, boolean supersampled);
}
