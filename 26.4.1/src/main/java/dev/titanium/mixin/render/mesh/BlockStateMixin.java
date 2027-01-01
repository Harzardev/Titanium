package dev.titanium.mixin.render.mesh;

import dev.titanium.mesh.BlockTraits;
import dev.titanium.mesh.FastModel;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateMixin implements BlockTraits {
   @Unique
   private byte titanium$traits;
   @Unique
   private FastModel titanium$model;

   @Override
   public byte titanium$traits() {
      return this.titanium$traits;
   }

   @Override
   public void titanium$traits(byte traits) {
      this.titanium$traits = traits;
   }

   @Override
   public FastModel titanium$model() {
      return this.titanium$model;
   }

   @Override
   public void titanium$model(FastModel model) {
      this.titanium$model = model;
   }
}
