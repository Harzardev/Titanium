package dev.titanium.mesh;

import dev.titanium.mixin.render.mesh.WeightedVariantsAccessor;
import java.lang.invoke.VarHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.core.Direction;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

public interface BlockTraits {
   byte KNOWN = 1;
   byte SOLID = 2;
   byte CLOSED = 4;
   Direction[] SIDES = Direction.values();
   AtomicInteger RELOADS = new AtomicInteger();

   byte titanium$traits();

   void titanium$traits(byte traits);

   FastModel titanium$model();

   void titanium$model(FastModel model);

   static boolean isSolid(BlockState state) {
      return (of(state) & SOLID) != 0;
   }

   static boolean isClosed(BlockState state) {
      return (of(state) & CLOSED) != 0;
   }

   private static byte of(BlockState state) {
      byte traits = ((BlockTraits) state).titanium$traits();
      if (traits == 0) {
         int reloads = RELOADS.get();
         traits = (byte) (KNOWN | (covers(state) ? SOLID : 0) | (closed(Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state)) ? CLOSED : 0));
         ((BlockTraits) state).titanium$traits(traits);
         if (isOutdated(reloads)) {
            ((BlockTraits) state).titanium$traits((byte) 0);
         }
      }
      return traits;
   }

   static FastModel fast(BlockState state) {
      FastModel model = ((BlockTraits) state).titanium$model();
      if (model == null) {
         int reloads = RELOADS.get();
         model = FastModel.of(state);
         ((BlockTraits) state).titanium$model(model);
         if (isOutdated(reloads)) {
            ((BlockTraits) state).titanium$model(null);
         }
      }
      return model;
   }

   private static boolean isOutdated(int reloads) {
      VarHandle.fullFence();
      return RELOADS.get() != reloads;
   }

   static void forget() {
      RELOADS.incrementAndGet();
      Block.BLOCK_STATE_REGISTRY.forEach(state -> {
         ((BlockTraits) state).titanium$traits((byte) 0);
         ((BlockTraits) state).titanium$model(null);
      });
   }

   private static boolean covers(BlockState state) {
      for (Direction side : SIDES) {
         if (state.getFaceOcclusionShape(side) != Shapes.block()) {
            return false;
         }
      }
      return true;
   }

   private static boolean closed(BlockStateModel model) {
      if (model instanceof Enclosing enclosing) {
         return closed(enclosing.inner());
      }
      if (model.getClass() == WeightedVariants.class) {
         for (Weighted<BlockStateModel> variant : ((WeightedVariantsAccessor) model).titanium$list().unwrap()) {
            if (!closed(variant.value())) {
               return false;
            }
         }
         return true;
      }
      if (model.getClass() != SingleVariant.class) {
         return false;
      }
      List<BlockStateModelPart> parts = new ArrayList<>();
      model.collectParts(RandomSource.create(42L), parts);
      for (BlockStateModelPart part : parts) {
         if (part.getClass() != SimpleModelWrapper.class || !part.getQuads(null).isEmpty()) {
            return false;
         }
      }
      return true;
   }

   interface Enclosing {
      BlockStateModel inner();
   }
}
