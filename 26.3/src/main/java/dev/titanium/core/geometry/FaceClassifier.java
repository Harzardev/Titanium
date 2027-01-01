package dev.titanium.core.geometry;

import java.util.Arrays;
import org.lwjgl.system.MemoryUtil;

public final class FaceClassifier {
   private static final ThreadLocal<FaceClassifier> LOCAL = ThreadLocal.withInitial(FaceClassifier::new);
   private static final float AXIS_TOLERANCE = 1.0E-4F;
   private byte[] faceBin = new byte[4096];

   public static FaceClassifier get() {
      return LOCAL.get();
   }

   public FaceBins process(long address, int faces, int vertexSize, boolean classify, boolean split) {
      if (this.faceBin.length < faces) {
         this.faceBin = new byte[Math.max(faces, this.faceBin.length * 2)];
      }
      int[] counts = new int[FaceBins.COUNT * FaceBins.PIECES];
      float[] pieceBounds = split ? emptyBounds() : null;
      int pieces = 0;
      float[] plane = new float[FaceBins.COUNT];
      Arrays.fill(plane, Float.POSITIVE_INFINITY);
      float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
      float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
      byte[] faceBin = this.faceBin;
      long p = address;
      for (int i = 0; i < faces; i++) {
         float x0 = MemoryUtil.memGetFloat(p), y0 = MemoryUtil.memGetFloat(p + 4L), z0 = MemoryUtil.memGetFloat(p + 8L);
         p += vertexSize;
         float x1 = MemoryUtil.memGetFloat(p), y1 = MemoryUtil.memGetFloat(p + 4L), z1 = MemoryUtil.memGetFloat(p + 8L);
         p += vertexSize;
         float x2 = MemoryUtil.memGetFloat(p), y2 = MemoryUtil.memGetFloat(p + 4L), z2 = MemoryUtil.memGetFloat(p + 8L);
         p += vertexSize;
         float x3 = MemoryUtil.memGetFloat(p), y3 = MemoryUtil.memGetFloat(p + 4L), z3 = MemoryUtil.memGetFloat(p + 8L);
         p += vertexSize;
         int bin = classify ? classify(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3) : FaceBins.UNASSIGNED;
         float lowX = Math.min(Math.min(x0, x1), Math.min(x2, x3)), lowY = Math.min(Math.min(y0, y1), Math.min(y2, y3)), lowZ = Math.min(Math.min(z0, z1), Math.min(z2, z3));
         float highX = Math.max(Math.max(x0, x1), Math.max(x2, x3)), highY = Math.max(Math.max(y0, y1), Math.max(y2, y3)), highZ = Math.max(Math.max(z0, z1), Math.max(z2, z3));
         int piece = split ? (lowX + highX > 15.99F ? 1 : 0) | (lowY + highY > 15.99F ? 2 : 0) | (lowZ + highZ > 15.99F ? 4 : 0) : 0;
         faceBin[i] = (byte) (bin | piece << FaceBins.PIECE_SHIFT);
         counts[bin * FaceBins.PIECES + piece]++;
         pieces |= 1 << piece;
         if (bin != FaceBins.UNASSIGNED) {
            float d = Math.min(
               Math.min(offset(bin, x0, y0, z0), offset(bin, x1, y1, z1)), Math.min(offset(bin, x2, y2, z2), offset(bin, x3, y3, z3))
            );
            if (d < plane[bin]) {
               plane[bin] = d;
            }
         }
         minX = Math.min(minX, lowX);
         minY = Math.min(minY, lowY);
         minZ = Math.min(minZ, lowZ);
         maxX = Math.max(maxX, highX);
         maxY = Math.max(maxY, highY);
         maxZ = Math.max(maxZ, highZ);
         if (split) {
            extend(pieceBounds, piece, lowX, lowY, lowZ, highX, highY, highZ);
         }
      }
      int present = 0;
      for (int bin = 0; bin < FaceBins.COUNT; bin++) {
         for (int piece = 0; piece < FaceBins.PIECES; piece++) {
            if (counts[bin * FaceBins.PIECES + piece] != 0) {
               present |= 1 << bin;
            }
         }
      }
      byte[] bins = (present & present - 1) == 0 && (pieces & pieces - 1) == 0 ? null : Arrays.copyOf(faceBin, faces);
      return new FaceBins(faces, present, pieces, pieceBounds, counts, bins, plane, minX, minY, minZ, maxX, maxY, maxZ);
   }

   private static int classify(
      float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3
   ) {
      int first = bin(x1 - x0, y1 - y0, z1 - z0, x2 - x0, y2 - y0, z2 - z0);
      int second = bin(x2 - x0, y2 - y0, z2 - z0, x3 - x0, y3 - y0, z3 - z0);
      int bin = first == second ? first : first < 0 ? second : second < 0 ? first : FaceBins.UNASSIGNED;
      return bin < 0 ? FaceBins.UNASSIGNED : bin;
   }

   private static float[] emptyBounds() {
      float[] bounds = new float[FaceBins.PIECES * 6];
      for (int i = 0; i < bounds.length; i++) {
         bounds[i] = i % 6 < 3 ? Float.POSITIVE_INFINITY : Float.NEGATIVE_INFINITY;
      }
      return bounds;
   }

   private static void extend(float[] bounds, int piece, float x0, float y0, float z0, float x1, float y1, float z1) {
      int at = piece * 6;
      bounds[at] = Math.min(bounds[at], x0);
      bounds[at + 1] = Math.min(bounds[at + 1], y0);
      bounds[at + 2] = Math.min(bounds[at + 2], z0);
      bounds[at + 3] = Math.max(bounds[at + 3], x1);
      bounds[at + 4] = Math.max(bounds[at + 4], y1);
      bounds[at + 5] = Math.max(bounds[at + 5], z1);
   }

   static float offset(int bin, float x, float y, float z) {
      return switch (bin) {
         case FaceBins.DOWN -> -y;
         case FaceBins.WEST -> -x;
         case FaceBins.NORTH -> -z;
         case FaceBins.EAST -> x;
         case FaceBins.SOUTH -> z;
         case FaceBins.UP -> y;
         case FaceBins.DIAGONAL_0 -> -(x + z) * FaceBins.DIAGONAL;
         case FaceBins.DIAGONAL_1 -> (x - z) * FaceBins.DIAGONAL;
         case FaceBins.DIAGONAL_2 -> (x + z) * FaceBins.DIAGONAL;
         case FaceBins.DIAGONAL_3 -> (z - x) * FaceBins.DIAGONAL;
         default -> 0.0F;
      };
   }

   static int bin(float ax, float ay, float az, float bx, float by, float bz) {
      float nx = ay * bz - az * by;
      float ny = az * bx - ax * bz;
      float nz = ax * by - ay * bx;
      float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (!(length > 1.0E-9F)) {
         return -1;
      }
      nx /= length;
      ny /= length;
      nz /= length;
      float px = Math.abs(nx), py = Math.abs(ny), pz = Math.abs(nz);
      if (py < AXIS_TOLERANCE) {
         if (pz < AXIS_TOLERANCE) {
            return nx > 0.0F ? FaceBins.EAST : FaceBins.WEST;
         }
         if (px < AXIS_TOLERANCE) {
            return nz > 0.0F ? FaceBins.SOUTH : FaceBins.NORTH;
         }
         if (Math.abs(px - pz) < AXIS_TOLERANCE) {
            if (nx > 0.0F) {
               return nz > 0.0F ? FaceBins.DIAGONAL_2 : FaceBins.DIAGONAL_1;
            }
            return nz > 0.0F ? FaceBins.DIAGONAL_3 : FaceBins.DIAGONAL_0;
         }
      } else if (px < AXIS_TOLERANCE && pz < AXIS_TOLERANCE) {
         return ny > 0.0F ? FaceBins.UP : FaceBins.DOWN;
      }
      return FaceBins.UNASSIGNED;
   }
}
