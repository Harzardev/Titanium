package dev.titanium.far;

import com.mojang.blaze3d.platform.NativeImage;
import dev.titanium.mixin.far.SpriteContentsAccessor;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.textures.TexturePack;
import dev.titanium.textures.Vivid;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

record Material(byte kind, int top, int side, int topSprite, int sideSprite, float cover) {
   private static final float GAMMA = 2.2F;
   private static final int GRAY = 0x808080;
   private static final float LAND_PLANT_SHARE = 0.35F;
   private static final float SEA_PLANT_SHARE = 0.5F;
   private static final Map<SpriteContents, float[]> AVERAGES = new ConcurrentHashMap<>();

   static void forget() {
      AVERAGES.clear();
   }

   static Material of(BlockState state, int plain, BlockState plant) {
      byte kind = Kinds.of(state);
      int tint = kind == Kinds.WATER ? plain : Vivid.apply(plain);
      if (kind == Kinds.WATER) {
         FluidModel fluid = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(state.getFluidState());
         TextureAtlasSprite sprite = fluid.stillMaterial().sprite();
         float[] average = average(sprite.contents());
         int color = pack(average[0] * channel(tint, 16), average[1] * channel(tint, 8), average[2] * channel(tint, 0));
         return new Material(kind, color, color, center(sprite), center(sprite), average[3]);
      }
      List<BlockStateModelPart> parts = new ArrayList<>();
      Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(42L), parts);
      Mix top = new Mix(), side = new Mix(), any = new Mix();
      for (BlockStateModelPart part : parts) {
         for (int i = 0; i <= Direction.values().length; i++) {
            for (BakedQuad quad : part.getQuads(i == 0 ? null : Direction.values()[i - 1])) {
               if (quad.direction() == Direction.UP) {
                  top.add(quad, tint);
               } else if (quad.direction() == Direction.NORTH) {
                  side.add(quad, tint);
               }
               if (any.coverage == 0.0F) {
                  any.add(quad, tint);
               }
            }
         }
      }
      if (side.coverage == 0.0F) {
         side = top.coverage == 0.0F ? any : top;
      }
      if (top.coverage == 0.0F) {
         top = side;
      }
      if (TexturePack.isActive() && QualityOfLife.GRASS_SIDES.get() != QualityOfLife.GrassSides.ORIGINAL && isTurf(state)) {
         side = top;
      }
      int color = plant == null ? top.color() : mixed(top.color(), of(plant, plain, null).top, LAND_PLANT_SHARE);
      return new Material(kind, color, side.color(), top.sprite, side.sprite, 1.0F);
   }

   private static boolean isTurf(BlockState state) {
      return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM);
   }

   int under(Material plant) {
      return mixed(this.top, plant.top, SEA_PLANT_SHARE);
   }

   private static int mixed(int from, int to, float share) {
      return pack(
         channel(from, 16) + (channel(to, 16) - channel(from, 16)) * share, channel(from, 8) + (channel(to, 8) - channel(from, 8)) * share,
         channel(from, 0) + (channel(to, 0) - channel(from, 0)) * share
      );
   }

   private static float channel(int color, int shift) {
      return (color >> shift & 255) / 255.0F;
   }

   private static int pack(float r, float g, float b) {
      return Math.clamp(Math.round(r * 255.0F), 0, 255) << 16 | Math.clamp(Math.round(g * 255.0F), 0, 255) << 8 | Math.clamp(Math.round(b * 255.0F), 0, 255);
   }

   private static int center(TextureAtlasSprite sprite) {
      int u = Math.clamp(Math.round((sprite.getU0() + sprite.getU1()) * 0.5F * 65535.0F), 0, 65535);
      int v = Math.clamp(Math.round((sprite.getV0() + sprite.getV1()) * 0.5F * 65535.0F), 0, 65535);
      return u | v << 16;
   }

   private static float[] average(SpriteContents contents) {
      return AVERAGES.computeIfAbsent(contents, Material::measure);
   }

   private static float[] measure(SpriteContents contents) {
      NativeImage image = ((SpriteContentsAccessor) contents).titanium$image();
      int width = Math.min(contents.width(), image.getWidth()), height = Math.min(contents.height(), image.getHeight());
      double r = 0.0, g = 0.0, b = 0.0, weight = 0.0;
      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int pixel = image.getPixel(x, y);
            double alpha = (pixel >>> 24) / 255.0;
            r += alpha * Math.pow(channel(pixel, 16), GAMMA);
            g += alpha * Math.pow(channel(pixel, 8), GAMMA);
            b += alpha * Math.pow(channel(pixel, 0), GAMMA);
            weight += alpha;
         }
      }
      if (weight == 0.0) {
         return new float[4];
      }
      return new float[]{root(r / weight), root(g / weight), root(b / weight), (float) (weight / (width * height))};
   }

   private static float root(double value) {
      return (float) Math.pow(value, 1.0 / GAMMA);
   }

   private static final class Mix {
      private float r;
      private float g;
      private float b;
      private float coverage;
      private int sprite;

      private void add(BakedQuad quad, int tint) {
         TextureAtlasSprite texture = quad.materialInfo().sprite();
         float[] average = average(texture.contents());
         boolean tinted = quad.materialInfo().isTinted();
         float share = this.coverage == 0.0F ? 1.0F : average[3];
         this.r += (average[0] * (tinted ? channel(tint, 16) : 1.0F) - this.r) * share;
         this.g += (average[1] * (tinted ? channel(tint, 8) : 1.0F) - this.g) * share;
         this.b += (average[2] * (tinted ? channel(tint, 0) : 1.0F) - this.b) * share;
         if (this.coverage == 0.0F) {
            this.sprite = center(texture);
         }
         this.coverage = Math.max(this.coverage, average[3]);
      }

      private int color() {
         return this.coverage == 0.0F ? GRAY : pack(this.r, this.g, this.b);
      }
   }
}
