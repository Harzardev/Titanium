package dev.titanium.qol.skin;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.BitSet;

public final class SkinMask {
   private static final int USUAL_SIZE = 64;
   private static final int LARGEST_SIZE = 128;
   private static final int LOWEST_ALPHA = 26;
   final int size;
   private final BitSet solid;

   private SkinMask(int size, BitSet solid) {
      this.size = size;
      this.solid = solid;
   }

   static SkinMask of(NativeImage image) {
      int size = image.getWidth();
      if (size != image.getHeight() || size % USUAL_SIZE != 0 || size > LARGEST_SIZE) {
         return null;
      }
      BitSet solid = new BitSet(size * size);
      for (int y = 0; y < size; y++) {
         for (int x = 0; x < size; x++) {
            solid.set(y * size + x, image.getPixel(x, y) >>> 24 >= LOWEST_ALPHA);
         }
      }
      return new SkinMask(size, solid);
   }

   boolean isSolid(int x, int y) {
      return this.solid.get(y * this.size + x);
   }
}
