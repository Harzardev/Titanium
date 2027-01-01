package dev.titanium.textures;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ColorResolver;

public final class Vivid {
   private static final float MOST_SATURATION = 0.75F;
   private static final float MOST_LIGHT = 0.1F;
   private static volatile float strength;

   private Vivid() {
   }

   static void setStrength(float value) {
      strength = value;
   }

   public static boolean isPlant(ColorResolver resolver) {
      return resolver == BiomeColors.GRASS_COLOR_RESOLVER || resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER;
   }

   public static int apply(int color) {
      float amount = strength;
      if (amount <= 0.0F) {
         return color;
      }
      int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
      float gray = r * 0.299F + g * 0.587F + b * 0.114F, saturation = 1.0F + MOST_SATURATION * amount, light = 1.0F + MOST_LIGHT * amount;
      return color & 0xFF000000 | channel(r, gray, saturation, light) << 16 | channel(g, gray, saturation, light) << 8 | channel(b, gray, saturation, light);
   }

   private static int channel(int value, float gray, float saturation, float light) {
      return Math.clamp(Math.round((gray + (value - gray) * saturation) * light), 0, 255);
   }

   public record Tint(int plain) implements BlockTintSource {
      @Override
      public int color(BlockState state) {
         return apply(this.plain);
      }
   }
}
