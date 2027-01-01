package dev.titanium.far;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.BaseCoralPlantTypeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.KelpPlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

final class Kinds {
   static final byte SKIP = 0;
   static final byte SOLID = 1;
   static final byte LEAVES = 2;
   static final byte WATER = 3;
   static final byte COVER = 4;
   static final byte SEA_PLANT = 5;
   static final byte LAND_PLANT = 6;
   static final byte CURTAIN = 7;
   private static final byte UNKNOWN = -1;
   private static final double SMALLEST_AREA = 0.6;
   private static final double SMALLEST_HEIGHT = 0.4;
   private static final byte[] KNOWN = new byte[Block.BLOCK_STATE_REGISTRY.size()];

   static {
      Arrays.fill(KNOWN, UNKNOWN);
   }

   private Kinds() {
   }

   static byte of(BlockState state) {
      int id = Block.BLOCK_STATE_REGISTRY.getId(state);
      if (id < 0 || id >= KNOWN.length) {
         return find(state);
      }
      byte kind = KNOWN[id];
      if (kind == UNKNOWN) {
         kind = find(state);
         KNOWN[id] = kind;
      }
      return kind;
   }

   private static byte find(BlockState state) {
      if (state.isAir()) {
         return SKIP;
      }
      Block block = state.getBlock();
      if (block == Blocks.GLASS) {
         return SKIP;
      }
      if (block instanceof LeavesBlock) {
         return LEAVES;
      }
      if (block instanceof CarpetBlock || block instanceof SnowLayerBlock && state.getValue(SnowLayerBlock.LAYERS) < SnowLayerBlock.MAX_HEIGHT) {
         return COVER;
      }
      if (state.isSolidRender()) {
         return SOLID;
      }
      FluidState fluid = state.getFluidState();
      if (block instanceof KelpBlock || block instanceof KelpPlantBlock || block instanceof SeagrassBlock || block instanceof TallSeagrassBlock
         || block instanceof BaseCoralPlantTypeBlock) {
         return fluid.is(FluidTags.WATER) ? SEA_PLANT : SKIP;
      }
      if (!fluid.isEmpty()) {
         return fluid.is(FluidTags.WATER) ? WATER : SOLID;
      }
      try {
         VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
         if (shape.isEmpty()) {
            return block instanceof VegetationBlock ? LAND_PLANT : SKIP;
         }
         AABB box = shape.bounds();
         return box.getXsize() * box.getZsize() >= SMALLEST_AREA && box.getYsize() >= SMALLEST_HEIGHT ? SOLID : SKIP;
      } catch (RuntimeException e) {
         return SKIP;
      }
   }
}
