package dev.titanium.mesh;

import java.util.Arrays;
import java.util.EnumSet;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.core.Direction;

public final class OpenCells {
   private static final int SIDE = 16;
   private static final int ROWS = SIDE * SIDE;
   private static final int FULL = 0xFFFF;
   private static final int LAST = SIDE - 1;
   private static final int ENDS = 1 | 1 << LAST;
   private static final int CLEARLY_OPEN = 256;
   private final int[] open = new int[ROWS];
   private final int[] waiting = new int[ROWS];
   private final int[] stack = new int[ROWS];
   private int closed;

   public OpenCells() {
      Arrays.fill(this.open, FULL);
   }

   public void close(int x, int y, int z) {
      this.open[y * SIDE + z] &= ~(1 << x);
      this.closed++;
   }

   public VisibilitySet connect() {
      VisibilitySet result = new VisibilitySet();
      if (this.closed < CLEARLY_OPEN) {
         result.setAll(true);
         return result;
      }
      if (this.closed == ROWS * SIDE) {
         return result;
      }
      for (int row = 0; row < ROWS; row++) {
         int y = row / SIDE, z = row % SIDE, starts = y == 0 || y == LAST || z == 0 || z == LAST ? FULL : ENDS;
         for (int left = this.open[row] & starts; left != 0; left = this.open[row] & starts) {
            this.flood(row, Integer.lowestOneBit(left), result);
         }
      }
      return result;
   }

   private void flood(int row, int cells, VisibilitySet result) {
      EnumSet<Direction> sides = EnumSet.noneOf(Direction.class);
      int count = 1;
      this.stack[0] = row;
      this.waiting[row] = cells;
      while (count > 0) {
         int at = this.stack[--count], free = this.open[at], reached = this.waiting[at] & free;
         this.waiting[at] = 0;
         if (reached == 0) {
            continue;
         }
         for (int before = 0; before != reached; ) {
            before = reached;
            reached |= (reached << 1 | reached >>> 1) & free;
         }
         this.open[at] = free & ~reached;
         int y = at / SIDE, z = at % SIDE;
         if ((reached & 1) != 0) {
            sides.add(Direction.WEST);
         }
         if ((reached >>> LAST & 1) != 0) {
            sides.add(Direction.EAST);
         }
         if (y == 0) {
            sides.add(Direction.DOWN);
         } else {
            count = this.enter(at - SIDE, reached, count);
         }
         if (y == LAST) {
            sides.add(Direction.UP);
         } else {
            count = this.enter(at + SIDE, reached, count);
         }
         if (z == 0) {
            sides.add(Direction.NORTH);
         } else {
            count = this.enter(at - 1, reached, count);
         }
         if (z == LAST) {
            sides.add(Direction.SOUTH);
         } else {
            count = this.enter(at + 1, reached, count);
         }
      }
      result.add(sides);
   }

   private int enter(int row, int from, int count) {
      int cells = from & this.open[row];
      if (cells == 0) {
         return count;
      }
      if (this.waiting[row] == 0) {
         this.stack[count++] = row;
      }
      this.waiting[row] |= cells;
      return count;
   }
}
