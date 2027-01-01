package dev.titanium.far;

import dev.titanium.textures.Vivid;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.Arrays;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

final class Scanner {
   private static final int SIZE = Columns.SIZE;
   private static final int DEPTH = 6;
   private static final int EDGE_DEPTH = 14;
   private static final int DEEPEST = 72;
   private static final int WHITE = 0xFFFFFF;
   private static final int CACHE_LIMIT = 1 << 14;
   private final Palette palette;
   private final Long2IntOpenHashMap known = new Long2IntOpenHashMap();
   private final Tint tint = new Tint();
   private final int[] ground = new int[Columns.COUNT];
   private final int[] surface = new int[Columns.COUNT];
   private final long[] column = new long[Columns.MOST_RUNS];
   private final long[] previous = new long[Columns.MOST_RUNS];
   private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
   private byte[] out = new byte[4096];
   private int size;
   private Source source;

   Scanner(Palette palette) {
      this.palette = palette;
      this.known.defaultReturnValue(-1);
   }

   byte[] scan(Source source) {
      this.source = source;
      this.size = 0;
      if (this.known.size() > CACHE_LIMIT) {
         this.known.clear();
      }
      this.heights();
      int before = -1, last = 0;
      for (int z = 0; z < SIZE; z++) {
         for (int x = 0; x < SIZE; x++) {
            int count = this.column(x, z);
            if (count == before && Arrays.equals(this.column, 0, count, this.previous, 0, count)) {
               this.put(Columns.SAME);
               continue;
            }
            last = this.write(count, last);
            System.arraycopy(this.column, 0, this.previous, 0, count);
            before = count;
         }
      }
      this.source = null;
      return Arrays.copyOf(this.out, this.size);
   }

   private void heights() {
      LevelChunkSection[] sections = this.source.sections();
      Arrays.fill(this.ground, -1);
      Arrays.fill(this.surface, -1);
      int open = Columns.COUNT;
      for (int s = sections.length - 1; s >= 0 && open > 0; s--) {
         LevelChunkSection section = sections[s];
         if (section == null || section.hasOnlyAir()) {
            continue;
         }
         for (int column = 0; column < Columns.COUNT; column++) {
            if (this.ground[column] >= 0) {
               continue;
            }
            int x = column & 15, z = column >> 4;
            for (int y = 15; y >= 0; y--) {
               byte kind = Kinds.of(section.getBlockState(x, y, z));
               if (kind == Kinds.SKIP) {
                  continue;
               }
               if (this.surface[column] < 0) {
                  this.surface[column] = s << 4 | y;
               }
               if (kind == Kinds.SOLID) {
                  this.ground[column] = s << 4 | y;
                  open--;
                  break;
               }
            }
         }
      }
   }

   private int limit(int x, int z) {
      int own = this.ground[z << 4 | x];
      if (this.source.whole() || own < 0) {
         return -1;
      }
      boolean edge = x == 0 || z == 0 || x == SIZE - 1 || z == SIZE - 1;
      int lowest = own - (edge ? EDGE_DEPTH : DEPTH);
      if (x > 0) {
         lowest = Math.min(lowest, this.ground[z << 4 | x - 1]);
      }
      if (x < SIZE - 1) {
         lowest = Math.min(lowest, this.ground[z << 4 | x + 1]);
      }
      if (z > 0) {
         lowest = Math.min(lowest, this.ground[z - 1 << 4 | x]);
      }
      if (z < SIZE - 1) {
         lowest = Math.min(lowest, this.ground[z + 1 << 4 | x]);
      }
      return Math.max(0, Math.max(lowest, own - DEEPEST));
   }

   private int column(int x, int z) {
      int y = this.surface[z << 4 | x];
      if (y < 0) {
         return 0;
      }
      LevelChunkSection[] sections = this.source.sections();
      int limit = this.limit(x, z), count = 0, material = -1, cover = -1, top = 0, light = 0;
      BlockState plant = null;
      boolean sea = false;
      for (; y >= 0; y--) {
         LevelChunkSection section = sections[y >> 4];
         if (section == null || section.hasOnlyAir()) {
            if (material >= 0) {
               this.column[count++] = Columns.run(y + 1, top, material, light, false);
               material = -1;
               if (count == Columns.MOST_RUNS) {
                  return count;
               }
            }
            y &= ~15;
            sea = false;
            continue;
         }
         BlockState state = section.getBlockState(x, y & 15, z);
         byte kind = Kinds.of(state);
         if (kind == Kinds.SEA_PLANT && !sea) {
            kind = Kinds.WATER;
         }
         sea = kind == Kinds.WATER || kind == Kinds.SEA_PLANT;
         boolean open = kind == Kinds.SKIP || kind == Kinds.COVER || kind == Kinds.LAND_PLANT;
         int next = open ? -1 : cover >= 0 ? cover : this.material(state, kind, kind == Kinds.SOLID ? plant : null, x, y, z);
         cover = kind == Kinds.COVER ? this.material(state, kind, null, x, y, z) : -1;
         plant = kind == Kinds.LAND_PLANT ? state : null;
         if (next != material) {
            if (material >= 0) {
               this.column[count++] = Columns.run(y + 1, top, material, light, false);
               if (count == Columns.MOST_RUNS) {
                  return this.sealed(count);
               }
            }
            material = next;
            top = y + 1;
            light = next < 0 ? 0 : Math.max(this.source.light().at(x, y + 1, z), state.getLightEmission());
         }
         if (kind == Kinds.SOLID && y <= limit) {
            this.column[count++] = Columns.run(y, top, material, light, true);
            return count;
         }
      }
      if (material >= 0) {
         this.column[count++] = Columns.run(0, top, material, light, true);
      }
      return count;
   }

   private int sealed(int count) {
      long last = this.column[count - 1];
      this.column[count - 1] = Columns.run(Columns.bottom(last), Columns.top(last), Columns.material(last), Columns.light(last), !this.source.whole());
      return count;
   }

   private int material(BlockState state, byte kind, BlockState plant, int x, int y, int z) {
      int id = Block.BLOCK_STATE_REGISTRY.getId(state), color = WHITE;
      if (kind == Kinds.WATER) {
         state = Blocks.WATER.defaultBlockState();
         color = this.source.biome(x, y, z).getWaterColor() & WHITE;
      } else if (kind == Kinds.SEA_PLANT) {
         state = state.is(Blocks.KELP) ? Blocks.KELP_PLANT.defaultBlockState() : state.is(Blocks.TALL_SEAGRASS) ? Blocks.SEAGRASS.defaultBlockState() : state;
         id = Block.BLOCK_STATE_REGISTRY.getId(state);
      } else {
         BlockTintSource tints = Minecraft.getInstance().getBlockColors().getTintSource(state, 0);
         if (tints != null) {
            this.tint.biome = this.source.biome(x, y, z);
            this.pos.set(this.source.blockX() + x, this.source.minY() + y, this.source.blockZ() + z);
            color = (tints instanceof Vivid.Tint vivid ? vivid.plain() : tints.colorInWorld(state, this.tint, this.pos)) & WHITE;
         }
      }
      int growing = plant == null ? 0 : Block.BLOCK_STATE_REGISTRY.getId(plant.getBlock().defaultBlockState()) + 1;
      long key = ((long) (kind == Kinds.WATER ? 0 : id + 1) << 20 | growing) << 24 | color;
      int result = this.known.get(key);
      if (result < 0) {
         result = this.palette.id(state, color, plant);
         this.known.put(key, result);
      }
      return result;
   }

   private int write(int count, int last) {
      if (count == 0) {
         this.put(Columns.NOTHING);
         return last;
      }
      this.put(count | (Columns.isDeep(this.column[count - 1]) ? Columns.DEEP : 0));
      int below = 0, result = last;
      for (int i = 0; i < count; i++) {
         long run = this.column[i];
         int top = Columns.top(run), light = Columns.light(run);
         this.number(Columns.material(run) << 1 | (light != 0 ? 1 : 0));
         if (i == 0) {
            int step = top - last;
            this.number(step << 1 ^ step >> 31);
            result = top;
         } else {
            this.number(below - top);
         }
         below = Columns.bottom(run);
         this.number(top - below);
         if (light != 0) {
            this.put(light);
         }
      }
      return result;
   }

   private void number(int value) {
      while ((value & ~127) != 0) {
         this.put(value & 127 | 128);
         value >>>= 7;
      }
      this.put(value);
   }

   private void put(int value) {
      if (this.size == this.out.length) {
         this.out = Arrays.copyOf(this.out, this.size * 2);
      }
      this.out[this.size++] = (byte) value;
   }

   private static final class Tint implements BlockAndTintGetter {
      private Biome biome;

      @Override
      public CardinalLighting cardinalLighting() {
         return CardinalLighting.DEFAULT;
      }

      @Override
      public int getBlockTint(BlockPos pos, ColorResolver resolver) {
         return resolver.getColor(this.biome, pos.getX(), pos.getZ());
      }

      @Override
      public LevelLightEngine getLightEngine() {
         return LevelLightEngine.EMPTY;
      }

      @Override
      public BlockEntity getBlockEntity(BlockPos pos) {
         return null;
      }

      @Override
      public BlockState getBlockState(BlockPos pos) {
         return Blocks.AIR.defaultBlockState();
      }

      @Override
      public FluidState getFluidState(BlockPos pos) {
         return Blocks.AIR.defaultBlockState().getFluidState();
      }

      @Override
      public int getHeight() {
         return 384;
      }

      @Override
      public int getMinY() {
         return -64;
      }
   }
}
