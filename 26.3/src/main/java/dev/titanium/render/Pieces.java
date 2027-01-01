package dev.titanium.render;

import dev.titanium.core.geometry.FaceBins;

public final class Pieces {
   private static final int FEWEST_FACES = 96;
   final float[] bounds;
   int present;
   int faces;
   int hidden;

   private Pieces(float[] bounds) {
      this.bounds = bounds;
   }

   public static Pieces with(Pieces pieces, FaceBins bins) {
      float[] added = bins.takePieceBounds();
      if (added == null) {
         return pieces;
      }
      Pieces result = pieces;
      if (result == null) {
         result = new Pieces(added);
      } else {
         for (int i = 0; i < added.length; i++) {
            result.bounds[i] = i % 6 < 3 ? Math.min(result.bounds[i], added[i]) : Math.max(result.bounds[i], added[i]);
         }
      }
      result.present |= bins.pieces;
      result.faces += bins.faces;
      return result;
   }

   boolean isUseful() {
      return this.faces >= FEWEST_FACES && (this.present & this.present - 1) != 0;
   }
}
