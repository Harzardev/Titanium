package dev.titanium.textures;

import dev.titanium.mesh.BlockTraits;
import dev.titanium.qol.QualityOfLife;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class ThinLeaves extends WrapperBlockStateModel implements BlockTraits.Enclosing {
   private static final Direction[] FACES = Direction.values();

   ThinLeaves(BlockStateModel model) {
      super(model);
   }

   @Override
   public BlockStateModel inner() {
      return this.wrapped;
   }

   @Override
   public void emitQuads(
      QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> cullTest
   ) {
      int inner = 0, hidden = 0;
      if (QualityOfLife.SMART_LEAVES.on()) {
         for (Direction face : FACES) {
            if (!cullTest.test(face) && isLeaves(level.getBlockState(pos.relative(face)))) {
               BlockState next = level.getBlockState(pos.relative(face, 2));
               if (isLeaves(next) || next.isSolidRender()) {
                  hidden |= 1 << face.ordinal();
               } else {
                  inner |= 1 << face.ordinal();
               }
            }
         }
      }
      if ((inner | hidden) == 0) {
         super.emitQuads(emitter, level, pos, state, random, cullTest);
         return;
      }
      int solid = inner, skipped = hidden;
      emitter.pushTransform(quad -> {
         Direction face = quad.cullFace();
         if (face != null && (solid >> face.ordinal() & 1) != 0) {
            quad.chunkLayer(ChunkSectionLayer.SOLID);
         }
         return true;
      });
      super.emitQuads(emitter, level, pos, state, random, face -> face != null && (skipped >> face.ordinal() & 1) != 0 || cullTest.test(face));
      emitter.popTransform();
   }

   public static boolean isThin() {
      return QualityOfLife.SMART_LEAVES.on();
   }

   public static boolean isLeaves(BlockState state) {
      return state.getBlock() instanceof LeavesBlock;
   }
}
