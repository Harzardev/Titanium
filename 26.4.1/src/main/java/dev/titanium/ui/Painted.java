package dev.titanium.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.nio.ByteBuffer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.texture.TextureResources;

public final class Painted implements AutoCloseable {
   private final String name;
   private TextureResources texture;
   private int width;
   private int height;

   public Painted(String name) {
      this.name = name;
   }

   public boolean prepare(int width, int height) {
      if (this.texture != null && width == this.width && height == this.height) {
         return false;
      }
      try (NativeImage image = new NativeImage(width, height, true)) {
         this.paint(image);
      }
      return true;
   }

   public void paint(NativeImage image) {
      this.close();
      this.width = image.getWidth();
      this.height = image.getHeight();
      this.texture = TextureResources.from2dImage(() -> this.name, image, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
   }

   public void write(ByteBuffer pixels, int left, int top, int width, int height) {
      RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture.texture(), pixels, 0, 0, left, top, width, height);
   }

   public boolean isReady() {
      return this.texture != null;
   }

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   public TextureSetup setup() {
      return TextureSetup.singleTexture(this.texture.textureView(), this.texture.sampler());
   }

   @Override
   public void close() {
      if (this.texture != null) {
         this.texture.close();
         this.texture = null;
      }
   }
}
