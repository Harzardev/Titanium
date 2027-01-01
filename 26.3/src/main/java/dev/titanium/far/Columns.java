package dev.titanium.far;

import java.util.Arrays;

final class Columns {
   static final int SIZE = 16;
   static final int COUNT = SIZE * SIZE;
   static final int SAME = 0;
   static final int NOTHING = 0x40;
   static final int DEEP = 0x80;
   static final int MOST_RUNS = 8;
   private static final int HEIGHT_BITS = 13;
   private static final int HEIGHT_MASK = (1 << HEIGHT_BITS) - 1;
   private static final int MATERIAL_BITS = 24;
   private static final int MATERIAL_MASK = (1 << MATERIAL_BITS) - 1;
   final short[] starts = new short[COUNT + 1];
   long[] runs = new long[COUNT * 2];
   private byte[] data;
   private int position;

   static long run(int bottom, int top, int material, int light, boolean deep) {
      return (long) bottom | (long) top << HEIGHT_BITS | (long) material << HEIGHT_BITS * 2 | (long) light << 50 | (deep ? 1L << 54 : 0L);
   }

   static int bottom(long run) {
      return (int) run & HEIGHT_MASK;
   }

   static int top(long run) {
      return (int) (run >>> HEIGHT_BITS) & HEIGHT_MASK;
   }

   static int material(long run) {
      return (int) (run >>> HEIGHT_BITS * 2) & MATERIAL_MASK;
   }

   static int light(long run) {
      return (int) (run >>> 50) & 15;
   }

   static boolean isDeep(long run) {
      return (run >>> 54 & 1L) != 0L;
   }

   private int number() {
      int result = 0, shift = 0;
      while (true) {
         int next = this.data[this.position++];
         result |= (next & 127) << shift;
         if (next >= 0) {
            return result;
         }
         shift += 7;
      }
   }

   Columns read(byte[] source) {
      this.data = source;
      this.position = 0;
      int count = 0, last = 0;
      for (int column = 0; column < COUNT; column++) {
         this.starts[column] = (short) count;
         if (this.runs.length < count + MOST_RUNS) {
            this.runs = Arrays.copyOf(this.runs, this.runs.length * 2);
         }
         int head = this.data[this.position++] & 255;
         if (head == SAME) {
            int from = column == 0 ? 0 : this.starts[column - 1], length = count - from;
            for (int i = 0; i < length; i++) {
               this.runs[count + i] = this.runs[from + i];
            }
            count += length;
            continue;
         }
         int amount = head & 15, below = last;
         for (int i = 0; i < amount; i++) {
            int material = this.number(), step = this.number(), thickness = this.number();
            int light = (material & 1) != 0 ? this.data[this.position++] : 0;
            int top = i == 0 ? last + (step >>> 1 ^ -(step & 1)) : below - step;
            if (i == 0) {
               last = top;
            }
            below = top - thickness;
            this.runs[count++] = run(below, top, material >>> 1, light, i == amount - 1 && (head & DEEP) != 0);
         }
      }
      this.starts[COUNT] = (short) count;
      this.data = null;
      return this;
   }
}
