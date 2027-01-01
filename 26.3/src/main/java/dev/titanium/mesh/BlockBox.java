package dev.titanium.mesh;

import java.util.Arrays;
import java.util.Iterator;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

public final class BlockBox {
   private static final int MARGIN = 1;
   private static final int SECTION = 16;
   private static final int SIDE = SECTION + MARGIN * 2;
   static final int EAST = 1;
   static final int WEST = -1;
   static final int SOUTH = SIDE;
   static final int NORTH = -SIDE;
   static final int UP = SIDE * SIDE;
   static final int DOWN = -SIDE * SIDE;
   private static final int SIZE = SIDE * SIDE * SIDE;
   private static final int UNKNOWN = Integer.MAX_VALUE;
   private static final ThreadLocal<BlockBox> OWN = ThreadLocal.withInitial(BlockBox::new);
   final BlockState[] states = new BlockState[SIZE];
   private final int[] light = new int[SIZE];
   private final float[] shade = new float[SIZE];
   private final int[] ids = new int[SECTION * SECTION * SECTION];
   private final LightCoordsUtil.BrightnessGetter brightness = (level, pos) -> {
      int index = this.index(pos.getX(), pos.getY(), pos.getZ());
      if (index < 0) {
         return LightCoordsUtil.BrightnessGetter.DEFAULT.packedBrightness(level, pos);
      }
      int known = this.light[index];
      if (known == UNKNOWN) {
         known = LightCoordsUtil.BrightnessGetter.DEFAULT.packedBrightness(level, pos);
         this.light[index] = known;
      }
      return known;
   };
   private final BlockPos.MutableBlockPos scratch = new BlockPos.MutableBlockPos();
   private final FastBlocks fast = new FastBlocks(this);
   private int baseX;
   private int baseY;
   private int baseZ;

   private BlockBox() {
   }

   public static BlockBox of(SectionCopy[] sections, SectionPos center) {
      BlockBox box = OWN.get();
      box.baseX = center.minBlockX() - MARGIN;
      box.baseY = center.minBlockY() - MARGIN;
      box.baseZ = center.minBlockZ() - MARGIN;
      Arrays.fill(box.light, UNKNOWN);
      Arrays.fill(box.shade, Float.NaN);
      int section = 0;
      for (int z = -1; z <= 1; z++) {
         for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
               box.take(((SectionBlocks) sections[section++]).titanium$blocks(), x, y, z);
            }
         }
      }
      return box;
   }

   private static int from(int side) {
      return side < 0 ? 0 : side == 0 ? MARGIN : MARGIN + SECTION;
   }

   private static int to(int side) {
      return side < 0 ? MARGIN : side == 0 ? MARGIN + SECTION : SIDE;
   }

   private void take(PalettedContainer<BlockState> blocks, int sideX, int sideY, int sideZ) {
      int fromX = from(sideX), toX = to(sideX), fromY = from(sideY), toY = to(sideY), fromZ = from(sideZ), toZ = to(sideZ);
      BlockState only = blocks == null ? Blocks.AIR.defaultBlockState() : ((Unpacking) blocks).titanium$only();
      if (only != null) {
         for (int y = fromY; y < toY; y++) {
            for (int z = fromZ; z < toZ; z++) {
               int row = y * UP + z * SOUTH;
               Arrays.fill(this.states, row + fromX, row + toX, only);
            }
         }
         return;
      }
      if (sideX == 0 && sideY == 0 && sideZ == 0) {
         BlockState[] palette = ((Unpacking) blocks).titanium$unpack(this.ids);
         int at = 0;
         for (int y = fromY; y < toY; y++) {
            for (int z = fromZ; z < toZ; z++) {
               int row = y * UP + z * SOUTH;
               for (int x = fromX; x < toX; x++) {
                  this.states[row + x] = palette[this.ids[at++]];
               }
            }
         }
         return;
      }
      for (int y = fromY; y < toY; y++) {
         for (int z = fromZ; z < toZ; z++) {
            int row = y * UP + z * SOUTH;
            for (int x = fromX; x < toX; x++) {
               this.states[row + x] = blocks.get(x - MARGIN & 15, y - MARGIN & 15, z - MARGIN & 15);
            }
         }
      }
   }

   private int index(int x, int y, int z) {
      x -= this.baseX;
      y -= this.baseY;
      z -= this.baseZ;
      return Integer.compareUnsigned(x, SIDE) < 0 && Integer.compareUnsigned(y, SIDE) < 0 && Integer.compareUnsigned(z, SIDE) < 0 ? y * UP + z * SOUTH + x : -1;
   }

   public BlockState state(BlockPos pos) {
      int index = this.index(pos.getX(), pos.getY(), pos.getZ());
      return index < 0 ? null : this.states[index];
   }

   public int light(BlockAndTintGetter level, BlockState state, BlockPos pos) {
      return LightCoordsUtil.getLightCoords(this.brightness, level, state, pos);
   }

   public float shade(BlockAndTintGetter level, BlockState state, BlockPos pos) {
      int index = this.index(pos.getX(), pos.getY(), pos.getZ());
      if (index < 0) {
         return state.getShadeBrightness(level, pos);
      }
      float known = this.shade[index];
      if (known != known) {
         known = state.getShadeBrightness(level, pos);
         this.shade[index] = known;
      }
      return known;
   }

   int inside(BlockPos pos) {
      return (pos.getY() - this.baseY) * UP + (pos.getZ() - this.baseZ) * SOUTH + pos.getX() - this.baseX;
   }

   private BlockPos at(int index) {
      return this.scratch.set(this.baseX + index % SIDE, this.baseY + index / UP, this.baseZ + index / SOUTH % SIDE);
   }

   int light(BlockAndTintGetter level, BlockState state, int index) {
      if (state.emissiveRendering()) {
         return LightCoordsUtil.FULL_BRIGHT;
      }
      int known = this.light[index];
      if (known == UNKNOWN) {
         known = LightCoordsUtil.BrightnessGetter.DEFAULT.packedBrightness(level, this.at(index));
         this.light[index] = known;
      }
      int emission = state.getLightEmission();
      return LightCoordsUtil.block(known) < emission ? LightCoordsUtil.withBlock(known, emission) : known;
   }

   float shade(BlockAndTintGetter level, BlockState state, int index) {
      float known = this.shade[index];
      if (known != known) {
         known = state.getShadeBrightness(level, this.at(index));
         this.shade[index] = known;
      }
      return known;
   }

   public boolean draw(BlockAndTintGetter level, BlockPos pos, BlockState state, BlockQuadOutput output, BlockQuadOutput opaque) {
      return this.fast.draw(level, pos, state, output, opaque);
   }

   public Iterable<BlockPos> blocks() {
      return () -> new Iterator<>() {
         private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
         private int next = this.find(0);

         private int find(int from) {
            BlockState[] states = BlockBox.this.states;
            while (from < SECTION * SECTION * SECTION && states[((from >> 4 & 15) + MARGIN) * UP + ((from >> 8) + MARGIN) * SOUTH + (from & 15) + MARGIN].isAir()) {
               from++;
            }
            return from;
         }

         @Override
         public boolean hasNext() {
            return this.next < SECTION * SECTION * SECTION;
         }

         @Override
         public BlockPos next() {
            int at = this.next;
            this.next = this.find(at + 1);
            return this.cursor.set(
               BlockBox.this.baseX + MARGIN + (at & 15), BlockBox.this.baseY + MARGIN + (at >> 4 & 15), BlockBox.this.baseZ + MARGIN + (at >> 8)
            );
         }
      };
   }

   public boolean isBuried(BlockPos pos, BlockState state) {
      if (!BlockTraits.isClosed(state)) {
         return false;
      }
      int index = this.index(pos.getX(), pos.getY(), pos.getZ());
      BlockState[] states = this.states;
      return BlockTraits.isSolid(states[index + UP]) && BlockTraits.isSolid(states[index - UP]) && BlockTraits.isSolid(states[index + EAST])
         && BlockTraits.isSolid(states[index - EAST]) && BlockTraits.isSolid(states[index + SOUTH]) && BlockTraits.isSolid(states[index - SOUTH]);
   }

   public boolean isSurrounded(BlockPos pos, FluidState fluid) {
      int index = this.index(pos.getX(), pos.getY(), pos.getZ());
      Fluid type = fluid.getType();
      return this.holds(index + UP, type) && this.holds(index - UP, type) && this.holds(index + EAST, type) && this.holds(index - EAST, type)
         && this.holds(index + SOUTH, type) && this.holds(index - SOUTH, type);
   }

   private boolean holds(int index, Fluid type) {
      return type.isSame(this.states[index].getFluidState().getType());
   }
}
