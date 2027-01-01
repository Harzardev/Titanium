package dev.titanium.textures;

import dev.titanium.mesh.BlockTraits;
import dev.titanium.qol.QualityOfLife;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

final class ConnectedGlass extends WrapperBlockStateModel implements BlockTraits.Enclosing {
   private static final TextureAtlasSprite[] NONE = new TextureAtlasSprite[0];
   private static final float SMALLEST_SPAN = 1.0E-4F;
   private static final float MIDDLE = 0.05F;
   private final boolean pane;
   private volatile TextureAtlasSprite[] tiles;

   ConnectedGlass(BlockStateModel model, boolean pane) {
      super(model);
      this.pane = pane;
   }

   @Override
   public BlockStateModel inner() {
      return this.wrapped;
   }

   @Override
   public void emitQuads(
      QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> cullTest
   ) {
      TextureAtlasSprite[] tiles = TexturePack.isActive() && QualityOfLife.CONNECTED_GLASS.on() ? this.tiles() : NONE;
      if (tiles.length == 0) {
         super.emitQuads(emitter, level, pos, state, random, cullTest);
         return;
      }
      emitter.pushTransform(quad -> {
         if (this.pane && quad.lightFace().getAxis().isVertical()) {
            return !this.joins(level, pos, state, quad.lightFace(), arm(center(quad, 0), center(quad, 2)));
         }
         this.connect(quad, tiles, level, pos, state);
         return true;
      });
      super.emitQuads(emitter, level, pos, state, random, cullTest);
      emitter.popTransform();
   }

   private TextureAtlasSprite[] tiles() {
      TextureAtlasSprite[] found = this.tiles;
      if (found == null) {
         found = GlassTiles.find(this.wrapped.particleMaterial().sprite());
         found = found == null ? NONE : found;
         this.tiles = found;
      }
      return found;
   }

   private void connect(MutableQuadView quad, TextureAtlasSprite[] tiles, BlockAndTintGetter level, BlockPos pos, BlockState state) {
      TextureAtlasSprite plain = tiles[0];
      float width = plain.getU1() - plain.getU0(), height = plain.getV1() - plain.getV0(), edge = 0.01F;
      float middleU = 0.0F, middleV = 0.0F, x = 0.0F, y = 0.0F, z = 0.0F;
      for (int i = 0; i < 4; i++) {
         float u = (quad.u(i) - plain.getU0()) / width, v = (quad.v(i) - plain.getV0()) / height;
         if (u < -edge || u > 1.0F + edge || v < -edge || v > 1.0F + edge) {
            return;
         }
         middleU += u * 0.25F;
         middleV += v * 0.25F;
         x += quad.x(i) * 0.25F;
         y += quad.y(i) * 0.25F;
         z += quad.z(i) * 0.25F;
      }
      float ux = 0.0F, uy = 0.0F, uz = 0.0F, vx = 0.0F, vy = 0.0F, vz = 0.0F;
      for (int i = 0; i < 4; i++) {
         float u = (quad.u(i) - plain.getU0()) / width - middleU, v = (quad.v(i) - plain.getV0()) / height - middleV;
         ux += (quad.x(i) - x) * u;
         uy += (quad.y(i) - y) * u;
         uz += (quad.z(i) - z) * u;
         vx += (quad.x(i) - x) * v;
         vy += (quad.y(i) - y) * v;
         vz += (quad.z(i) - z) * v;
      }
      Direction right = direction(ux, uy, uz), bottom = direction(vx, vy, vz);
      if (right == null || bottom == null) {
         return;
      }
      boolean across = right.getAxis() == Direction.Axis.X || bottom.getAxis() == Direction.Axis.X;
      Direction arm = this.pane ? arm(across ? x : 0.5F, across ? 0.5F : z) : null;
      int tile = (this.joins(level, pos, state, right.getOpposite(), arm) ? GlassTiles.LEFT : 0) | (this.joins(level, pos, state, right, arm) ? GlassTiles.RIGHT : 0)
         | (this.joins(level, pos, state, bottom.getOpposite(), arm) ? GlassTiles.TOP : 0) | (this.joins(level, pos, state, bottom, arm) ? GlassTiles.BOTTOM : 0);
      if (tile == 0) {
         return;
      }
      TextureAtlasSprite sprite = tiles[tile];
      for (int i = 0; i < 4; i++) {
         float u = (quad.u(i) - plain.getU0()) / width, v = (quad.v(i) - plain.getV0()) / height;
         quad.uv(i, sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u, sprite.getV0() + (sprite.getV1() - sprite.getV0()) * v);
      }
   }

   private boolean joins(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction direction, Direction arm) {
      BlockState other = level.getBlockState(pos.relative(direction));
      if (other.getBlock() != state.getBlock()) {
         return false;
      }
      if (!this.pane || direction.getAxis().isHorizontal()) {
         return true;
      }
      if (arm != null) {
         return other.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(arm));
      }
      return true;
   }

   private static float center(MutableQuadView quad, int axis) {
      return (quad.posByIndex(0, axis) + quad.posByIndex(1, axis) + quad.posByIndex(2, axis) + quad.posByIndex(3, axis)) * 0.25F;
   }

   private static Direction arm(float x, float z) {
      float dx = x - 0.5F, dz = z - 0.5F;
      return Math.abs(dx) < MIDDLE && Math.abs(dz) < MIDDLE ? null : direction(dx, 0.0F, dz);
   }

   private static Direction direction(float x, float y, float z) {
      float ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z), most = Math.max(ax, Math.max(ay, az));
      if (most < SMALLEST_SPAN) {
         return null;
      }
      if (most == ay) {
         return y > 0.0F ? Direction.UP : Direction.DOWN;
      }
      if (most == ax) {
         return x > 0.0F ? Direction.EAST : Direction.WEST;
      }
      return z > 0.0F ? Direction.SOUTH : Direction.NORTH;
   }
}
