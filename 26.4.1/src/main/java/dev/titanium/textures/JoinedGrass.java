package dev.titanium.textures;

import dev.titanium.mesh.BlockTraits;
import dev.titanium.qol.QualityOfLife;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

public final class JoinedGrass extends WrapperBlockStateModel implements BlockTraits.Enclosing {
   private volatile BakedQuad.MaterialInfo top;
   private volatile boolean searched;

   JoinedGrass(BlockStateModel model) {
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
      int sides = TexturePack.isActive() ? this.sides(level, pos, state, cullTest) : 0;
      BakedQuad.MaterialInfo top = sides == 0 ? null : this.top();
      if (top == null) {
         super.emitQuads(emitter, level, pos, state, random, cullTest);
         return;
      }
      int[] left = {sides};
      emitter.pushTransform(quad -> {
         Direction face = quad.cullFace();
         if (face == null || (sides >> face.ordinal() & 1) == 0) {
            return true;
         }
         if ((left[0] >> face.ordinal() & 1) == 0) {
            return false;
         }
         left[0] &= ~(1 << face.ordinal());
         cover(quad, face, top);
         return true;
      });
      super.emitQuads(emitter, level, pos, state, random, cullTest);
      emitter.popTransform();
   }

   public boolean isJoined(BlockAndTintGetter level, BlockPos pos, BlockState state, int visible) {
      return TexturePack.isActive() && this.sides(level, pos, state, side -> side != null && (visible >> side.ordinal() & 1) == 0) != 0;
   }

   private int sides(BlockAndTintGetter level, BlockPos pos, BlockState state, Predicate<Direction> cullTest) {
      QualityOfLife.GrassSides mode = QualityOfLife.GRASS_SIDES.get();
      int sides = 0;
      if (mode != QualityOfLife.GrassSides.ORIGINAL) {
         for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!cullTest.test(side) && (mode == QualityOfLife.GrassSides.FULL || level.getBlockState(pos.relative(side).below()) == state)) {
               sides |= 1 << side.ordinal();
            }
         }
      }
      return sides;
   }

   private BakedQuad.MaterialInfo top() {
      if (!this.searched) {
         List<BlockStateModelPart> parts = new ArrayList<>();
         this.wrapped.collectParts(RandomSource.create(42L), parts);
         for (BlockStateModelPart part : parts) {
            List<BakedQuad> quads = part.getQuads(Direction.UP);
            if (!quads.isEmpty()) {
               this.top = quads.getFirst().materialInfo();
               break;
            }
         }
         this.searched = true;
      }
      return this.top;
   }

   private static void cover(MutableQuadView quad, Direction face, BakedQuad.MaterialInfo top) {
      TextureAtlasSprite sprite = top.sprite();
      for (int i = 0; i < 4; i++) {
         float across = switch (face) {
            case NORTH -> 1.0F - quad.x(i);
            case SOUTH -> quad.x(i);
            case WEST -> quad.z(i);
            default -> 1.0F - quad.z(i);
         };
         float down = 1.0F - quad.y(i);
         quad.uv(i, sprite.getU0() + (sprite.getU1() - sprite.getU0()) * across, sprite.getV0() + (sprite.getV1() - sprite.getV0()) * down);
      }
      quad.tintIndex(top.tintIndex());
      quad.chunkLayer(top.layer());
   }
}
