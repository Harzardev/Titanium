package dev.titanium.textures;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import dev.titanium.mixin.far.SpriteContentsAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.DyeColor;

public final class GlassTiles implements SpriteSource {
   static final int LEFT = 1;
   static final int RIGHT = 2;
   static final int TOP = 4;
   static final int BOTTOM = 8;
   private static final int COUNT = 16;
   private static final String FOLDER = "connected/";
   private static final GlassTiles INSTANCE = new GlassTiles();
   public static final MapCodec<GlassTiles> CODEC = MapCodec.unit(INSTANCE);

   private GlassTiles() {
   }

   private static List<Identifier> textures() {
      List<Identifier> result = new ArrayList<>();
      result.add(Identifier.withDefaultNamespace("block/glass"));
      result.add(Identifier.withDefaultNamespace("block/tinted_glass"));
      for (DyeColor color : DyeColor.values()) {
         result.add(Identifier.withDefaultNamespace("block/" + color.getSerializedName() + "_stained_glass"));
      }
      return result;
   }

   private static Identifier id(Identifier texture, int tile) {
      return Identifier.fromNamespaceAndPath("titanium", FOLDER + texture.getNamespace() + "/" + texture.getPath() + "/" + tile);
   }

   static TextureAtlasSprite[] find(TextureAtlasSprite plain) {
      TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
      TextureAtlasSprite[] tiles = new TextureAtlasSprite[COUNT];
      tiles[0] = plain;
      for (int tile = 1; tile < COUNT; tile++) {
         Identifier id = id(plain.contents().name(), tile);
         TextureAtlasSprite sprite = atlas.getSprite(id);
         if (!sprite.contents().name().equals(id)) {
            return null;
         }
         tiles[tile] = sprite;
      }
      return tiles;
   }

   @Override
   public void run(ResourceManager resources, Output output) {
      for (Identifier texture : textures()) {
         Optional<Resource> resource = resources.getResource(TEXTURE_ID_CONVERTER.idToFile(texture));
         if (resource.isEmpty()) {
            continue;
         }
         for (int tile = 1; tile < COUNT; tile++) {
            Identifier id = id(texture, tile);
            int sides = tile;
            output.add(id, loader -> load(loader, id, resource.get(), sides));
         }
      }
   }

   private static SpriteContents load(SpriteResourceLoader loader, Identifier id, Resource resource, int sides) {
      SpriteContents contents = loader.loadSprite(id, resource);
      if (contents == null) {
         return null;
      }
      NativeImage image = ((SpriteContentsAccessor) contents).titanium$image();
      if (contents.isAnimated() || image.getWidth() != image.getHeight()) {
         contents.close();
         return null;
      }
      open(image, sides);
      return contents;
   }

   private static void open(NativeImage image, int sides) {
      int size = image.getWidth(), border = Math.max(1, size / 16);
      for (int i = 0; i < border; i++) {
         int source = border * 2 - 1 - i;
         for (int y = 0; y < size; y++) {
            if ((sides & LEFT) != 0) {
               image.setPixel(i, y, image.getPixel(source, y));
            }
            if ((sides & RIGHT) != 0) {
               image.setPixel(size - 1 - i, y, image.getPixel(size - 1 - source, y));
            }
         }
      }
      for (int i = 0; i < border; i++) {
         int source = border * 2 - 1 - i;
         for (int x = 0; x < size; x++) {
            if ((sides & TOP) != 0) {
               image.setPixel(x, i, image.getPixel(x, source));
            }
            if ((sides & BOTTOM) != 0) {
               image.setPixel(x, size - 1 - i, image.getPixel(x, size - 1 - source));
            }
         }
      }
   }

   @Override
   public MapCodec<GlassTiles> codec() {
      return CODEC;
   }
}
