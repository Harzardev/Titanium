package dev.titanium.mixin.chunks;

import dev.titanium.chunks.Unpacked;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PalettedContainer.class)
abstract class PalettedContainerDataMixin<T> implements Unpacked.Adopting {
   @Shadow
   private volatile PalettedContainer.Data<T> data;

   @Override
   @SuppressWarnings("unchecked")
   public void titanium$adopt(Object fresh) {
      this.data = ((PalettedContainerDataMixin<T>) fresh).data;
   }
}
