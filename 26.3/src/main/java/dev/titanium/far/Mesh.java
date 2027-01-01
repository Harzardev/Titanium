package dev.titanium.far;

import java.nio.ByteBuffer;

record Mesh(Node node, int version, ByteBuffer data, int[] ends, int bottom, int top, boolean complete) {
   static final int QUAD = 16;
   static final int WEST = 0;
   static final int NORTH = 1;
   static final int UP = 2;
   static final int SOUTH = 3;
   static final int EAST = 4;
   static final int DOWN = 5;
   static final int FLOOR = 6;
   static final int WATER = 7;
   static final int GROUPS = 8;

   int quads() {
      return this.ends[GROUPS - 1];
   }
}
