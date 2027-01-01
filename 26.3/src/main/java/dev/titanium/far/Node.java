package dev.titanium.far;

final class Node {
   final int x;
   final int z;
   final int size;
   final int level;
   final boolean floor;
   int version;
   int requested = -1;
   int built = -1;
   boolean covered;
   boolean afloat;
   boolean edge;

   int offset = -1;
   int quads;
   int[] ends;
   int bottom;
   int top;
   long changedAt;
   int mark;
   boolean dropped;

   Node(int x, int z, int size, int level, boolean floor) {
      this.x = x;
      this.z = z;
      this.size = size;
      this.level = level;
      this.floor = floor;
   }

   static long key(int x, int z, int size, int level, boolean floor) {
      return (long) (x & 0x3FFFFFF) << 32 | (z & 0x3FFFFFFL) << 5 | (floor ? 16 : 0) | size << 2 | level;
   }

   boolean isBuilt() {
      return this.built >= 0;
   }

   boolean isSettled() {
      return this.isBuilt() || this.covered;
   }
}
