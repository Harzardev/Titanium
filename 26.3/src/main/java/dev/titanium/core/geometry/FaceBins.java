package dev.titanium.core.geometry;

import org.lwjgl.system.MemoryUtil;

public final class FaceBins {
   public static final int DOWN = 0;
   public static final int WEST = 1;
   public static final int NORTH = 2;
   public static final int EAST = 3;
   public static final int SOUTH = 4;
   public static final int UP = 5;
   public static final int UNASSIGNED = 6;
   public static final int DIAGONAL_0 = 7;
   public static final int DIAGONAL_1 = 8;
   public static final int DIAGONAL_2 = 9;
   public static final int DIAGONAL_3 = 10;
   public static final int COUNT = 11;
   public static final int BYTES_PER_FACE = 12;
   public static final int MAX_INDEXED_FACES = 16383;
   public static final int PIECES = 8;
   public static final int ALL_PIECES = 255;
   static final int PIECE_SHIFT = 4;
   static final int BIN_BITS = 15;
   static final float DIAGONAL = 0.70710677F;

   public final int faces;
   public final int present;
   public final float minX;
   public final float minY;
   public final float minZ;
   public final float maxX;
   public final float maxY;
   public final float maxZ;
   private final int[] counts;
   private final byte[] bins;
   private final float[] plane;
   public final int pieces;
   private float[] pieceBounds;

   FaceBins(int faces, int present, int pieces, float[] pieceBounds, int[] counts, byte[] bins, float[] plane, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
      this.faces = faces;
      this.present = present;
      this.counts = counts;
      this.bins = bins;
      this.plane = plane;
      this.pieces = pieces;
      this.pieceBounds = pieceBounds;
      this.minX = minX;
      this.minY = minY;
      this.minZ = minZ;
      this.maxX = maxX;
      this.maxY = maxY;
      this.maxZ = maxZ;
   }

   public int bin(int face) {
      return this.bins == null ? Integer.numberOfTrailingZeros(this.present) : this.bins[face] & BIN_BITS;
   }

   public float[] takePieceBounds() {
      float[] bounds = this.pieceBounds;
      this.pieceBounds = null;
      return bounds;
   }

   public int visibleMask(float x, float y, float z, float margin) {
      float[] p = this.plane;
      int mask = 1 << UNASSIGNED;
      if (-y > p[DOWN] - margin) {
         mask |= 1 << DOWN;
      }
      if (-x > p[WEST] - margin) {
         mask |= 1 << WEST;
      }
      if (-z > p[NORTH] - margin) {
         mask |= 1 << NORTH;
      }
      if (x > p[EAST] - margin) {
         mask |= 1 << EAST;
      }
      if (z > p[SOUTH] - margin) {
         mask |= 1 << SOUTH;
      }
      if (y > p[UP] - margin) {
         mask |= 1 << UP;
      }
      if ((this.present & 0x780) != 0) {
         float a = (x + z) * DIAGONAL;
         float b = (x - z) * DIAGONAL;
         if (-a > p[DIAGONAL_0] - margin) {
            mask |= 1 << DIAGONAL_0;
         }
         if (b > p[DIAGONAL_1] - margin) {
            mask |= 1 << DIAGONAL_1;
         }
         if (a > p[DIAGONAL_2] - margin) {
            mask |= 1 << DIAGONAL_2;
         }
         if (-b > p[DIAGONAL_3] - margin) {
            mask |= 1 << DIAGONAL_3;
         }
      }
      return mask & this.present;
   }

   public int count(int mask, int pieces) {
      int total = 0;
      for (int remaining = mask & this.present; remaining != 0; remaining &= remaining - 1) {
         int bin = Integer.numberOfTrailingZeros(remaining) * PIECES;
         for (int some = pieces & this.pieces; some != 0; some &= some - 1) {
            total += this.counts[bin + Integer.numberOfTrailingZeros(some)];
         }
      }
      return total;
   }

   public void writeIndices(long address, int mask, int pieces) {
      byte[] bins = this.bins;
      if (bins == null) {
         if ((mask & this.present) != 0 && (pieces & this.pieces) != 0) {
            writeSequential(address, this.faces);
         }
         return;
      }
      long p = address;
      for (int face = 0; face < bins.length; face++) {
         int place = bins[face];
         if ((mask >>> (place & BIN_BITS) & pieces >>> (place >> PIECE_SHIFT & 7) & 1) != 0) {
            writeFace(p, face);
            p += BYTES_PER_FACE;
         }
      }
   }

   public static void writeSequential(long address, int faces) {
      for (int face = 0; face < faces; face++) {
         writeFace(address + (long) face * BYTES_PER_FACE, face);
      }
   }

   private static void writeFace(long address, int face) {
      long v = (long) face << 2;
      MemoryUtil.memPutLong(address, v | v + 1L << 16 | v + 2L << 32 | v + 2L << 48);
      MemoryUtil.memPutInt(address + 8L, (int) (v + 3L | v << 16));
   }
}
