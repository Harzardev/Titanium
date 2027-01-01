package dev.titanium.mixin.render.mesh;

import dev.titanium.mesh.BlockBox;
import dev.titanium.mesh.BoxedRegion;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(RenderSectionRegion.class)
abstract class RenderSectionRegionMixin implements BoxedRegion {
   @Shadow
   @Final
   private SectionCopy[] sections;
   @Shadow
   @Final
   private ClientLevel level;
   @Unique
   private BlockBox titanium$box;

   @Shadow
   private SectionCopy getSection(int sectionX, int sectionY, int sectionZ) {
      throw new AssertionError();
   }

   @Override
   public BlockBox titanium$box() {
      return this.titanium$box;
   }

   @Override
   public void titanium$open(SectionPos section) {
      this.titanium$box = this.level.isDebug() ? null : BlockBox.of(this.sections, section);
   }

   @Override
   public void titanium$close() {
      this.titanium$box = null;
   }

   @Overwrite
   public BlockState getBlockState(BlockPos pos) {
      BlockBox box = this.titanium$box;
      BlockState state = box == null ? null : box.state(pos);
      if (state != null) {
         return state;
      }
      return this.getSection(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()))
         .getBlockState(pos);
   }

   @Overwrite
   public FluidState getFluidState(BlockPos pos) {
      return this.getBlockState(pos).getFluidState();
   }
}
