package dev.titanium.mixin.render.mesh;

import dev.titanium.mesh.SectionBlocks;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SectionCopy.class)
abstract class SectionCopyMixin implements SectionBlocks {
   @Shadow
   @Final
   private PalettedContainer<BlockState> section;

   @Override
   public PalettedContainer<BlockState> titanium$blocks() {
      return this.section;
   }
}
