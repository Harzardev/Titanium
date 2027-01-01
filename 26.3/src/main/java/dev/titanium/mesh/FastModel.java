package dev.titanium.mesh;

import dev.titanium.mixin.render.mesh.WeightedVariantsAccessor;
import dev.titanium.textures.JoinedGrass;
import dev.titanium.textures.ThinLeaves;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.core.Direction;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;

public final class FastModel {
   static final FastModel NONE = new FastModel(null, null, null, null, List.of());
   private static final Direction[] SIDES = Direction.values();
   private static final Face[] NOTHING = new Face[0];
   private static final int[][] CORNERS = {{0, 1, 2, 3}, {2, 3, 0, 1}, {3, 0, 1, 2}, {0, 1, 2, 3}, {3, 0, 1, 2}, {1, 2, 3, 0}};
   private static final float EDGE = 1.0E-4F;
   private static final float FLAT = 1.0E-5F;
   final BlockStateModel wrapper;
   final List<BlockTintSource> tints;
   private final WeightedList<BlockStateModel> choices;
   private final BlockStateModel[] models;
   private final Face[][][] faces;

   record Face(BakedQuad quad, int tint, int first, int second, int third, int fourth) {
   }

   private FastModel(BlockStateModel wrapper, WeightedList<BlockStateModel> choices, BlockStateModel[] models, Face[][][] faces, List<BlockTintSource> tints) {
      this.wrapper = wrapper;
      this.choices = choices;
      this.models = models;
      this.faces = faces;
      this.tints = tints;
   }

   static FastModel of(BlockState state) {
      BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state), wrapper = null;
      if (state.getLightEmission() != 0 || state.hasOffsetFunction()) {
         return NONE;
      }
      if (model instanceof ThinLeaves || model instanceof JoinedGrass) {
         wrapper = model;
         model = ((BlockTraits.Enclosing) model).inner();
      }
      List<BlockTintSource> tints = Minecraft.getInstance().getBlockColors().getTintSources(state);
      WeightedList<BlockStateModel> choices = null;
      List<BlockStateModel> models = new ArrayList<>();
      if (model.getClass() == WeightedVariants.class) {
         choices = ((WeightedVariantsAccessor) model).titanium$list();
         for (Weighted<BlockStateModel> choice : choices.unwrap()) {
            models.add(choice.value());
         }
      } else {
         models.add(model);
      }
      Face[][][] faces = new Face[models.size()][][];
      for (int i = 0; i < faces.length; i++) {
         faces[i] = faces(models.get(i), tints.size());
         if (faces[i] == null) {
            return NONE;
         }
      }
      return new FastModel(wrapper, choices, models.toArray(BlockStateModel[]::new), faces, tints);
   }

   private static Face[][] faces(BlockStateModel model, int tints) {
      if (model.getClass() != SingleVariant.class) {
         return null;
      }
      List<BlockStateModelPart> parts = new ArrayList<>();
      model.collectParts(RandomSource.create(42L), parts);
      if (parts.size() != 1 || parts.getFirst().getClass() != SimpleModelWrapper.class || !parts.getFirst().useAmbientOcclusion()
         || !parts.getFirst().getQuads(null).isEmpty()) {
         return null;
      }
      Face[][] result = new Face[SIDES.length][];
      for (Direction side : SIDES) {
         List<BakedQuad> quads = parts.getFirst().getQuads(side);
         Face[] list = quads.isEmpty() ? NOTHING : new Face[quads.size()];
         for (int i = 0; i < list.length; i++) {
            BakedQuad quad = quads.get(i);
            int tint = quad.materialInfo().tintIndex();
            if (tint >= tints || quad.materialInfo().lightEmission() != 0 || quad.materialInfo().shadeDirectionOverride() != null || !covers(quad, side)) {
               return null;
            }
            int[] corners = CORNERS[side.get3DDataValue()];
            int first = first(quad.position(0), side);
            list[i] = new Face(quad, tint, corners[first], corners[first + 1 & 3], corners[first + 2 & 3], corners[first + 3 & 3]);
         }
         result[side.ordinal()] = list;
      }
      return result;
   }

   private static boolean covers(BakedQuad quad, Direction side) {
      if (quad.direction() != side) {
         return false;
      }
      int corners = 0;
      for (int i = 0; i < 4; i++) {
         Vector3fc position = quad.position(i);
         float depth = part(position, side.getAxis()), wanted = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F : 0.0F;
         float a = part(position, side.getAxis() == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X);
         float b = part(position, side.getAxis() == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z);
         if (Math.abs(depth - wanted) > FLAT || Math.min(Math.abs(a), Math.abs(a - 1.0F)) > FLAT || Math.min(Math.abs(b), Math.abs(b - 1.0F)) > FLAT) {
            return false;
         }
         corners |= 1 << (a > 0.5F ? 1 : 0) + (b > 0.5F ? 2 : 0);
      }
      return corners == 15;
   }

   private static float part(Vector3fc position, Direction.Axis axis) {
      return switch (axis) {
         case X -> position.x();
         case Y -> position.y();
         case Z -> position.z();
      };
   }

   private static int first(Vector3fc position, Direction side) {
      float x = position.x(), y = position.y(), z = position.z();
      boolean a = switch (side) {
         case EAST -> z < 1.0F - EDGE;
         case WEST -> z > EDGE;
         case NORTH -> x < 1.0F - EDGE;
         case UP, DOWN, SOUTH -> x > EDGE;
      };
      boolean b = switch (side) {
         case UP -> z > EDGE;
         case DOWN -> z < 1.0F - EDGE;
         case EAST, WEST, NORTH, SOUTH -> y < 1.0F - EDGE;
      };
      return (a ? 1 : 0) ^ (b ? 3 : 0);
   }

   Face[][] choose(RandomSource random, long seed) {
      if (this.choices == null) {
         return this.faces[0];
      }
      random.setSeed(seed);
      BlockStateModel chosen = this.choices.getRandomOrThrow(random);
      for (int i = 0; i < this.models.length; i++) {
         if (this.models[i] == chosen) {
            return this.faces[i];
         }
      }
      throw new IllegalStateException();
   }
}
