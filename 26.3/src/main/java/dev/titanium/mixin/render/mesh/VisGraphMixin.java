package dev.titanium.mixin.render.mesh;

import dev.titanium.mesh.OpenCells;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(VisGraph.class)
abstract class VisGraphMixin {
   @Unique
   private final OpenCells titanium$cells = new OpenCells();

   @Overwrite
   public void setOpaque(BlockPos pos) {
      this.titanium$cells.close(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
   }

   @Overwrite
   public VisibilitySet resolve() {
      return this.titanium$cells.connect();
   }
}
