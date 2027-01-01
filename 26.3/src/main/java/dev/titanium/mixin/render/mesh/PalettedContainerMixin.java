package dev.titanium.mixin.render.mesh;

import dev.titanium.mesh.Unpacking;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PalettedContainer.class)
abstract class PalettedContainerMixin<T> implements Unpacking {
   @Shadow
   private volatile PalettedContainer.Data<T> data;

   @Override
   public BlockState titanium$only() {
      Palette<T> palette = this.data.palette();
      return this.data.storage().getBits() == 0 ? (BlockState) palette.valueFor(0) : null;
   }

   @Override
   public BlockState[] titanium$unpack(int[] ids) {
      PalettedContainer.Data<T> data = this.data;
      Palette<T> palette = data.palette();
      data.storage().unpack(ids);
      if (data.storage().getBits() > 8) {
         BlockState[] all = new BlockState[ids.length];
         for (int i = 0; i < ids.length; i++) {
            all[i] = (BlockState) palette.valueFor(ids[i]);
            ids[i] = i;
         }
         return all;
      }
      BlockState[] result = new BlockState[palette.getSize()];
      for (int i = 0; i < result.length; i++) {
         result[i] = (BlockState) palette.valueFor(i);
      }
      return result;
   }
}
