package dev.titanium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.vulkan.VolumeTexture;
import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

public final class PackTexture implements AutoCloseable {
   private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
   private static final Set<PackTexture> OPEN = new HashSet<>();
   public final GpuTexture texture;
   public final GpuTextureView view;
   private final GpuTextureView[] levels;

   private PackTexture(GpuTexture texture) {
      this.texture = texture;
      this.view = RenderSystem.getDevice().createTextureView(texture);
      this.levels = new GpuTextureView[]{this.view};
      OPEN.add(this);
   }

   public static PackTexture filled(String label, GpuFormat format, int width, int height, byte[] texels) {
      PackTexture result = new PackTexture(label, format, width, height, 1);
      result.write(texels, width, height, 1);
      return result;
   }

   public static PackTexture volume(String label, GpuFormat format, int width, int height, int depth, byte[] texels) {
      PackTexture result = new PackTexture(VolumeTexture.create("Titanium " + label, format, width, height, depth));
      result.write(texels, width, height, depth);
      return result;
   }

   private void write(byte[] texels, int width, int height, int depth) {
      int slice = width * height * this.texture.getFormat().blockSize();
      ByteBuffer data = MemoryUtil.memAlloc(slice + 3 & -4);
      try {
         for (int z = 0; z < depth; z++) {
            data.put(0, texels, z * slice, slice);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, data, 0, z, 0, 0, width, height);
         }
      } finally {
         MemoryUtil.memFree(data);
      }
   }

   public PackTexture(String label, GpuFormat format, int width, int height, int mipLevels) {
      this.texture = RenderSystem.getDevice().createTexture("Titanium " + label, USAGE, format, width, height, 1, mipLevels);
      this.view = RenderSystem.getDevice().createTextureView(this.texture);
      this.levels = new GpuTextureView[mipLevels];
      OPEN.add(this);
      for (int i = 0; i < mipLevels; i++) {
         this.levels[i] = mipLevels == 1 ? this.view : RenderSystem.getDevice().createTextureView(this.texture, i, 1);
      }
      if (format.hasDepthAspect()) {
         RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(this.texture, 1.0);
      } else {
         RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.texture, new Vector4f());
      }
   }

   public GpuTextureView attachment() {
      return this.levels[0];
   }

   public GpuTextureView level(int level) {
      return this.levels[level];
   }

   public int mipLevels() {
      return this.levels.length;
   }

   public int width() {
      return this.texture.getWidth(0);
   }

   public int height() {
      return this.texture.getHeight(0);
   }

   public void copyFrom(PackTexture source) {
      this.copyLevel(source, 0);
   }

   public void copyLevel(PackTexture source, int level) {
      RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
         source.texture, this.texture, level, 0, 0, 0, 0, this.texture.getWidth(level), this.texture.getHeight(level)
      );
   }

   static void closeAll() {
      List.copyOf(OPEN).forEach(PackTexture::close);
   }

   @Override
   public void close() {
      OPEN.remove(this);
      if (this.levels.length > 1) {
         for (GpuTextureView level : this.levels) {
            if (level != null) {
               level.close();
            }
         }
      }
      this.view.close();
      this.texture.close();
   }
}
