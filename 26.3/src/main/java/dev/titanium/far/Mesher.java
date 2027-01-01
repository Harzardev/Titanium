package dev.titanium.far;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.lwjgl.system.MemoryUtil;

final class Mesher {
   private static final int CHUNK = Columns.SIZE;
   private static final int UNKNOWN = -1;
   private static final int UNKNOWN_DEPTH = 24;
   private static final int FOREST_LEVEL = 2;
   private static final int MOST_SAMPLES = 16;
   private static final int DARKEST = 15;
   private static final int CURTAIN_STEP = 8;
   private static final long CURTAIN = 1L << 40;
   private static final int[] STEP_X = {-1, 0, 0, 0, 1};
   private static final int[] STEP_Z = {0, -1, 0, 1, 0};
   private final FarStore store;
   private final Columns columns = new Columns();
   private final int[][] quads = new int[Mesh.GROUPS][1024];
   private final int[] sizes = new int[Mesh.GROUPS];
   private final int[] samples = new int[MOST_SAMPLES];
   private int[] cellStart = new int[0];
   private byte[] cellCount = new byte[0];
   private long[] runs = new long[4096];
   private int runCount;
   private final long[] openKey = new long[128];
   private final int[] openStart = new int[128];
   private int open;
   private final long[] nextKey = new long[64];
   private final long[] openMore = new long[128];
   private final long[] nextMore = new long[64];
   private int next;
   private Long2IntOpenHashMap above = new Long2IntOpenHashMap();
   private Long2IntOpenHashMap current = new Long2IntOpenHashMap();
   private int side;
   private int cell;
   private boolean pack;
   private boolean floor;
   private boolean floating;
   private int bottom;
   private int top;

   Mesher(FarStore store) {
      this.store = store;
      this.above.defaultReturnValue(UNKNOWN);
      this.current.defaultReturnValue(UNKNOWN);
   }

   Mesh build(Node node, int version, boolean pack, boolean floating) {
      this.pack = pack;
      this.floor = node.floor;
      this.floating = floating;
      this.cell = 1 << node.level;
      this.side = CHUNK << node.size >> node.level;
      Arrays.fill(this.sizes, 0);
      this.bottom = Integer.MAX_VALUE;
      this.top = 0;
      boolean complete = this.gather(node);
      this.tops();
      for (int face = Mesh.WEST; face <= Mesh.EAST; face++) {
         if (face != Mesh.UP) {
            this.sides(face, node.level > 0);
         }
      }
      int total = 0;
      int[] ends = new int[Mesh.GROUPS];
      for (int i = 0; i < Mesh.GROUPS; i++) {
         total += this.sizes[i] / 4;
         ends[i] = total;
      }
      ByteBuffer data = null;
      if (total != 0) {
         data = MemoryUtil.memAlloc(total * Mesh.QUAD);
         for (int i = 0; i < Mesh.GROUPS; i++) {
            data.asIntBuffer().put(this.quads[i], 0, this.sizes[i]);
            data.position(data.position() + this.sizes[i] * 4);
         }
         data.flip();
      }
      return new Mesh(node, version, data, ends, this.bottom == Integer.MAX_VALUE ? 0 : this.bottom, this.top, complete);
   }

   private int index(int x, int z) {
      return (z + 1) * (this.side + 2) + x + 1;
   }

   private boolean gather(Node node) {
      int width = this.side + 2, chunks = 1 << node.size, perChunk = CHUNK >> node.level;
      if (this.cellStart.length < width * width) {
         this.cellStart = new int[width * width];
         this.cellCount = new byte[width * width];
      }
      Arrays.fill(this.cellCount, 0, width * width, (byte) UNKNOWN);
      this.runCount = 0;
      boolean complete = true;
      for (int cz = -1; cz <= chunks; cz++) {
         for (int cx = -1; cx <= chunks; cx++) {
            boolean outsideX = cx < 0 || cx == chunks, outsideZ = cz < 0 || cz == chunks;
            if (outsideX && outsideZ) {
               continue;
            }
            byte[] data = this.store.get(node.x + cx, node.z + cz);
            if (data == null) {
               complete = false;
               continue;
            }
            this.columns.read(data);
            int firstX = cx < 0 ? perChunk - 1 : 0, lastX = cx == chunks ? 0 : perChunk - 1;
            int firstZ = cz < 0 ? perChunk - 1 : 0, lastZ = cz == chunks ? 0 : perChunk - 1;
            for (int z = firstZ; z <= lastZ; z++) {
               for (int x = firstX; x <= lastX; x++) {
                  this.take(this.index(cx * perChunk + x, cz * perChunk + z), this.choose(x, z, node.level), node.level);
               }
            }
         }
      }
      return complete;
   }

   private int choose(int x, int z, int level) {
      if (level == 0) {
         return z << 4 | x;
      }
      int step = level == 3 ? 2 : 1, count = 0;
      for (int dz = 0; dz < this.cell; dz += step) {
         for (int dx = 0; dx < this.cell; dx += step) {
            int column = (z << level) + dz << 4 | (x << level) + dx;
            int from = this.columns.starts[column], height = from == this.columns.starts[column + 1] ? 0 : Columns.top(this.columns.runs[from]);
            int value = height << 8 | column, at = count++;
            while (at > 0 && this.samples[at - 1] < value) {
               this.samples[at] = this.samples[at - 1];
               at--;
            }
            this.samples[at] = value;
         }
      }
      return this.samples[count * 2 / 5] & 255;
   }

   private void take(int index, int column, int level) {
      int from = this.columns.starts[column], count = this.columns.starts[column + 1] - from;
      if (this.runs.length < this.runCount + count) {
         this.runs = Arrays.copyOf(this.runs, this.runs.length * 2);
      }
      if (level >= FOREST_LEVEL && count > 1) {
         long first = this.columns.runs[from];
         if (this.store.palette.get(Columns.material(first)).kind() == Kinds.LEAVES && Columns.isDeep(this.columns.runs[from + count - 1])) {
            this.runs[this.runCount] = Columns.run(Columns.bottom(this.columns.runs[from + count - 1]), Columns.top(first), Columns.material(first), Columns.light(first), true);
            this.cellStart[index] = this.runCount++;
            this.cellCount[index] = 1;
            return;
         }
      }
      System.arraycopy(this.columns.runs, from, this.runs, this.runCount, count);
      this.cellStart[index] = this.runCount;
      this.cellCount[index] = (byte) count;
      this.runCount += count;
   }

   private Material material(long run) {
      return this.store.palette.get(Columns.material(run));
   }

   private void tops() {
      this.above.clear();
      for (int z = 0; z < this.side; z++) {
         this.current.clear();
         this.open = 0;
         for (int x = 0; x <= this.side; x++) {
            this.next = 0;
            if (x < this.side) {
               this.exposedTops(this.index(x, z));
            }
            this.advance(x, z, Mesh.UP);
         }
         Long2IntOpenHashMap swap = this.above;
         this.above = this.current;
         this.current = swap;
      }
   }

   private boolean isSea(long run) {
      byte kind = this.material(run).kind();
      return kind == Kinds.WATER || kind == Kinds.SEA_PLANT;
   }

   private void exposedTops(int index) {
      int count = this.cellCount[index], from = this.cellStart[index];
      for (int i = 0; i < count; i++) {
         long run = this.runs[from + i];
         int top = Columns.top(run), bottom = Columns.bottom(run);
         this.top = Math.max(this.top, top);
         this.bottom = Math.min(this.bottom, bottom);
         Material material = this.material(run);
         if (material.kind() == Kinds.SEA_PLANT) {
            continue;
         }
         if (this.floating && !Columns.isDeep(run) && (i + 1 == count || Columns.top(this.runs[from + i + 1]) < bottom)) {
            this.offer(key(run, bottom, Mesh.DOWN), 0L);
         }
         if (i > 0 && Columns.bottom(this.runs[from + i - 1]) == top) {
            if (this.floor && this.isSea(this.runs[from + i - 1])) {
               this.offer(key(run, top, Mesh.FLOOR), this.sunken(material, from, i, top));
            }
         } else if (material.kind() == Kinds.WATER) {
            this.offer(key(run, top, Mesh.WATER), this.pack ? 0L : this.seabed(material, from + i, from + count));
         } else {
            this.offer(key(run, top, Mesh.UP), 0L);
         }
      }
   }

   private long sunken(Material material, int from, int i, int top) {
      Material above = this.material(this.runs[from + i - 1]);
      int first = i - 1;
      while (first > 0 && this.isSea(this.runs[from + first - 1])) {
         first--;
      }
      int color = above.kind() == Kinds.SEA_PLANT ? material.under(above) : material.top();
      return color | (long) Math.min(DARKEST, Columns.top(this.runs[from + first]) - top) << 24;
   }

   private long seabed(Material water, int at, int end) {
      int surface = Columns.top(this.runs[at]), low = Columns.bottom(this.runs[at]), grown = 0;
      Material plant = null;
      for (at++; at < end; at++) {
         long run = this.runs[at];
         Material material = this.material(run);
         if (Columns.top(run) != low) {
            break;
         }
         if (material.kind() == Kinds.SEA_PLANT) {
            plant = material;
            grown += Columns.top(run) - Columns.bottom(run);
         } else if (material.kind() != Kinds.WATER) {
            int color = plant == null ? material.top() : material.under(plant);
            return color | (long) Math.min(DARKEST, surface - low - grown / 2) << 24;
         }
         low = Columns.bottom(run);
      }
      return water.top() | (long) DARKEST << 24;
   }

   private void offer(long key, long more) {
      if (this.next < this.nextKey.length) {
         this.nextKey[this.next] = key;
         this.nextMore[this.next++] = more;
      }
   }

   private static long key(long run, int y, int group) {
      return Columns.material(run) | (long) y << 24 | (long) Columns.light(run) << 37 | (long) group << 41;
   }

   private void advance(int at, int line, int face) {
      int kept = 0;
      for (int i = 0; i < this.open; i++) {
         long key = this.openKey[i], more = this.openMore[i];
         int match = -1;
         for (int j = 0; j < this.next; j++) {
            if (this.nextKey[j] == key && this.nextMore[j] == more) {
               match = j;
               break;
            }
         }
         if (match >= 0) {
            this.nextKey[match] = this.nextKey[--this.next];
            this.nextMore[match] = this.nextMore[this.next];
            this.openKey[kept] = key;
            this.openMore[kept] = more;
            this.openStart[kept++] = this.openStart[i];
         } else if (face == Mesh.UP) {
            this.flat(key, more, this.openStart[i], at - this.openStart[i], line);
         } else {
            this.wall(key, more, this.openStart[i], at - this.openStart[i], line, face);
         }
      }
      this.open = kept;
      for (int j = 0; j < this.next; j++) {
         this.openKey[this.open] = this.nextKey[j];
         this.openMore[this.open] = this.nextMore[j];
         this.openStart[this.open++] = at;
      }
   }

   private void flat(long key, long more, int start, int length, int line) {
      Material material = this.store.palette.get((int) key & 0xFFFFFF);
      int y = (int) (key >>> 24) & 0x1FFF, light = (int) (key >>> 37) & 15, group = (int) (key >>> 41) & 7;
      int face = group == Mesh.DOWN ? Mesh.DOWN : Mesh.UP, x = start * this.cell, width = length * this.cell;
      int color = material.top(), last = material.topSprite(), dark = (int) (more >>> 24);
      if (group == Mesh.FLOOR) {
         color = (int) more & 0xFFFFFF;
      } else if (group == Mesh.WATER && !this.pack) {
         color |= Math.round(material.cover() * 255.0F) << 24;
         last = (int) more & 0xFFFFFF;
      }
      int extent = extent(width, this.cell, light, material.kind(), dark);
      long mark = ((key * 31L + more) * 31L + start) * 131L + length;
      int known = this.above.get(mark);
      int[] list = this.quads[group];
      if (known >= 0 && (list[known] & 0xFFFF00FF) == corner(x, 0, y, face) && ((list[known + 1] ^ extent) & ~(0x1FFF << 7)) == 0 && list[known + 2] == color
         && list[known + 3] == last && (list[known] >> 8 & 255) + (list[known + 1] >> 7 & 0x1FFF) == line * this.cell) {
         list[known + 1] += this.cell << 7;
         this.current.put(mark, known);
         return;
      }
      this.current.put(mark, this.sizes[group]);
      this.add(group, corner(x, line * this.cell, y, face), extent, color, last);
   }

   private void wall(long key, long more, int start, int length, int line, int face) {
      Material material = this.store.palette.get((int) key & 0xFFFFFF);
      int bottom = (int) (key >>> 24) & 0x1FFF, light = (int) (key >>> 37) & 15, top = (int) (key >>> 41) & 0x1FFF, dark = (int) (key >>> 54) & 15;
      boolean alongZ = face == Mesh.WEST || face == Mesh.EAST;
      int plane = (face == Mesh.EAST || face == Mesh.SOUTH ? line + 1 : line) * this.cell, first = start * this.cell;
      this.bottom = Math.min(this.bottom, bottom);
      if ((more & CURTAIN) != 0L) {
         this.add(
            Mesh.FLOOR, corner(alongZ ? plane : first, alongZ ? first : plane, bottom, face),
            extent(length * this.cell, top - bottom, light, Kinds.CURTAIN, (int) (more >>> 24) & 15), (int) more & 0xFFFFFF, 0
         );
         return;
      }
      int group = material.kind() == Kinds.WATER ? Mesh.WATER : face;
      this.add(
         group, corner(alongZ ? plane : first, alongZ ? first : plane, bottom, face), extent(length * this.cell, top - bottom, light, material.kind(), dark),
         material.side(), material.sideSprite()
      );
   }

   private static int corner(int x, int z, int y, int face) {
      return x | z << 8 | y << 16 | face << 29;
   }

   private static int extent(int width, int height, int light, int kind, int dark) {
      return width - 1 | height << 7 | light << 20 | kind << 24 | dark << 27;
   }

   private void add(int group, int corner, int extent, int color, int sprite) {
      int at = this.sizes[group];
      int[] list = this.quads[group];
      if (at + 4 > list.length) {
         list = Arrays.copyOf(list, list.length * 2);
         this.quads[group] = list;
      }
      list[at] = corner;
      list[at + 1] = extent;
      list[at + 2] = color;
      list[at + 3] = sprite;
      this.sizes[group] = at + 4;
   }

   private void sides(int face, boolean skirts) {
      boolean alongZ = face == Mesh.WEST || face == Mesh.EAST;
      int skirt = this.cell * 2;
      for (int line = 0; line < this.side; line++) {
         this.open = 0;
         boolean border = line == (face == Mesh.WEST || face == Mesh.NORTH ? 0 : this.side - 1);
         for (int at = 0; at <= this.side; at++) {
            this.next = 0;
            if (at < this.side) {
               int x = alongZ ? line : at, z = alongZ ? at : line;
               int own = this.index(x, z), neighbor = this.index(x + STEP_X[face], z + STEP_Z[face]);
               this.exposedSides(own, neighbor, skirts && border ? skirt : 0);
               if (border && !this.floor) {
                  this.curtain(own, neighbor);
               }
            }
            this.advance(at, line, face);
         }
      }
   }

   private void exposedSides(int own, int neighbor, int skirt) {
      int count = this.cellCount[own], from = this.cellStart[own], others = this.cellCount[neighbor], first = this.cellStart[neighbor];
      boolean ground = others > 0 && Columns.isDeep(this.runs[first + others - 1]);
      int surface = this.floor && others > 0 && this.isSea(this.runs[first]) ? Columns.top(this.runs[first]) : 0;
      for (int i = 0; i < count; i++) {
         long run = this.runs[from + i];
         if (this.material(run).kind() == Kinds.SEA_PLANT) {
            continue;
         }
         int low = Columns.bottom(run), high = Columns.top(run);
         boolean deep = Columns.isDeep(run), wet = this.floor && !this.isSea(run);
         if (others == UNKNOWN) {
            this.wallKey(run, deep ? Math.min(low, Math.max(0, high - UNKNOWN_DEPTH)) : low, high, 0);
            continue;
         }
         if (deep && ground) {
            low = 0;
         }
         int lowering = deep ? skirt : 0;
         for (int j = 0; j < others && high > low; j++) {
            long other = this.runs[first + j];
            if (wet && this.isSea(other)) {
               continue;
            }
            int top = Math.max(0, Math.min(Columns.top(other), high + (lowering == 0 ? 0 : 1)) - lowering), bottom = Columns.isDeep(other) ? 0 : Columns.bottom(other);
            if (top <= low) {
               break;
            }
            if (bottom >= high) {
               continue;
            }
            if (top < high) {
               this.wallKey(run, top, high, surface);
            }
            high = bottom;
         }
         if (high > low) {
            this.wallKey(run, low, high, surface);
         }
      }
   }

   private void curtain(int own, int neighbor) {
      int count = this.cellCount[own], from = this.cellStart[own];
      if (count <= 0 || this.cellCount[neighbor] <= 0 || !this.isSea(this.runs[from]) || !this.isSea(this.runs[this.cellStart[neighbor]])) {
         return;
      }
      long sea = this.runs[from];
      int low = Columns.bottom(sea);
      for (int i = from + 1; i < from + count && this.isSea(this.runs[i]) && Columns.top(this.runs[i]) == low; i++) {
         low = Columns.bottom(this.runs[i]);
      }
      long key = Columns.material(sea) | (long) (low & -CURTAIN_STEP) << 24 | (long) Columns.light(sea) << 37 | (long) Columns.top(sea) << 41;
      this.offer(key, this.seabed(this.material(sea), from, from + count) | CURTAIN);
   }

   private void wallKey(long run, int low, int high, int surface) {
      if (surface > low && surface < high) {
         this.wallKey(run, surface, high, 0);
         high = surface;
      }
      int dark = high > surface ? 0 : Math.min(DARKEST, surface - high / 2 - low / 2);
      this.offer(Columns.material(run) | (long) low << 24 | (long) Columns.light(run) << 37 | (long) high << 41 | (long) dark << 54, 0L);
   }
}
