package dev.titanium.mixin.render;

import com.mojang.blaze3d.vertex.MeshData;
import dev.titanium.core.geometry.FaceBins;
import dev.titanium.render.BinnedMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MeshData.class)
abstract class MeshDataMixin implements BinnedMesh {
   @Unique
   private FaceBins titanium$bins;

   @Override
   public FaceBins titanium$bins() {
      return this.titanium$bins;
   }

   @Override
   public void titanium$setBins(FaceBins bins) {
      this.titanium$bins = bins;
   }
}
