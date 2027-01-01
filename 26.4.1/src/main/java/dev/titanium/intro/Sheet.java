package dev.titanium.intro;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.titanium.core.TitaniumCore;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

final class Sheet implements AutoCloseable {
   static final int WIDE = 1024;
   static final int HIGH = 256;
   private static final String[] TILES = {
      "deepslate_tiles", "cracked_deepslate_tiles", "polished_deepslate", "deepslate_bricks", "redstone_dust_dot", "redstone_dust_line0", "repeater", "repeater_on",
      "redstone_lamp", "redstone_lamp_on", "piston_top", "piston_side", "lever", "cobblestone", "chiseled_deepslate"
   };
   private final Map<String, Region> regions = new HashMap<>();
   private final TextureResources texture;
   private int left;
   private int top;
   private int row;

   record Region(int x, int y, int width, int height) {
      Region part(int x, int y, int width, int height) {
         return new Region(this.x + x, this.y + y, width, height);
      }
   }

   Sheet() {
      try (NativeImage image = new NativeImage(WIDE, HIGH, true)) {
         this.white(image);
         for (String tile : TILES) {
            this.add(image, tile, Identifier.withDefaultNamespace("textures/block/" + tile + ".png"), 16, 16);
         }
         for (String own : new String[] {"block_side", "block_top", "block_glow"}) {
            this.add(image, own, own(own), 48, 48);
         }
         this.add(image, "glow", own("glow"), 64, 64);
         this.add(image, "title", LogoRenderer.MINECRAFT_LOGO, 1024, 176);
         this.texture = TextureResources.from2dImage(() -> "Titanium intro", image, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
      }
   }

   private static Identifier own(String name) {
      return Identifier.fromNamespaceAndPath("titanium", "textures/intro/" + name + ".png");
   }

   private Region reserve(String name, int width, int height) {
      if (this.left + width > WIDE) {
         this.left = 0;
         this.top += this.row;
         this.row = 0;
      }
      Region region = new Region(this.left, this.top, width, height);
      this.left += width;
      this.row = Math.max(this.row, height);
      this.regions.put(name, region);
      return region;
   }

   private void white(NativeImage image) {
      Region region = this.reserve("white", 16, 16);
      for (int y = 0; y < region.height; y++) {
         for (int x = 0; x < region.width; x++) {
            image.setPixel(region.x + x, region.y + y, 0xFFFFFFFF);
         }
      }
   }

   private void add(NativeImage image, String name, Identifier location, int width, int height) {
      Region region = this.reserve(name, width, height);
      try (
         InputStream stream = Minecraft.getInstance().getResourceManager().getResourceOrThrow(location).open();
         NativeImage source = NativeImage.read(stream)
      ) {
         int high = width == height ? source.getWidth() : source.getHeight() * 11 / 16;
         for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
               image.setPixel(region.x + x, region.y + y, source.getPixel(x * source.getWidth() / width, Math.min(source.getHeight() - 1, y * high / height)));
            }
         }
      } catch (Exception e) {
         TitaniumCore.LOGGER.warn("The intro picture {} cannot be read", location, e);
      }
   }

   Region get(String name) {
      return this.regions.get(name);
   }

   TextureSetup setup() {
      return TextureSetup.singleTexture(this.texture.textureView(), this.texture.sampler());
   }

   @Override
   public void close() {
      this.texture.close();
   }
}
