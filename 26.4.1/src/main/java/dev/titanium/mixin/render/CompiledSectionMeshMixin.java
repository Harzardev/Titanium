package dev.titanium.mixin.render;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.TlsfAllocator;
import dev.titanium.core.geometry.FaceBins;
import dev.titanium.render.BinnedMesh;
import dev.titanium.render.FaceList;
import dev.titanium.render.FaceListArena;
import dev.titanium.render.Pieces;
import dev.titanium.render.TitaniumMesh;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CompiledSectionMesh.class)
abstract class CompiledSectionMeshMixin implements TitaniumMesh {
   @Unique
   private static final int TITANIUM$LAYERS = ChunkSectionLayer.values().length;
   @Unique
   private volatile SectionMesh.SectionDraw[] titanium$draws;
   @Unique
   private FaceList[] titanium$faces;
   @Unique
   private TlsfAllocator.Allocation[] titanium$allocations;
   @Unique
   private static final AtomicInteger TITANIUM$PHASES = new AtomicInteger();
   @Unique
   private final int titanium$phase = TITANIUM$PHASES.getAndIncrement() & 0xFFFF;
   @Unique
   private float[] titanium$bounds;
   @Unique
   private boolean titanium$hidden;
   @Unique
   private Pieces titanium$pieces;

   @Inject(method = "<init>", at = @At("RETURN"))
   private void titanium$init(TranslucencyPointOfView pointOfView, SectionCompiler.Results results, long startTime, CallbackInfo ci) {
      SectionMesh.SectionDraw[] draws = new SectionMesh.SectionDraw[TITANIUM$LAYERS];
      FaceList[] faces = new FaceList[TITANIUM$LAYERS];
      for (Map.Entry<ChunkSectionLayer, MeshData> entry : results.renderedLayers.entrySet()) {
         int layer = entry.getKey().ordinal();
         draws[layer] = ((SectionMesh) (Object) this).getSectionDraw(entry.getKey());
         FaceBins bins = ((BinnedMesh) entry.getValue()).titanium$bins();
         faces[layer] = bins == null ? null : new FaceList(bins);
         if (bins != null) {
            this.titanium$pieces = Pieces.with(this.titanium$pieces, bins);
         }
         if (bins != null && bins.faces != 0) {
            float[] bounds = this.titanium$bounds;
            if (bounds == null) {
               this.titanium$bounds = new float[]{bins.minX, bins.minY, bins.minZ, bins.maxX, bins.maxY, bins.maxZ};
            } else {
               bounds[0] = Math.min(bounds[0], bins.minX);
               bounds[1] = Math.min(bounds[1], bins.minY);
               bounds[2] = Math.min(bounds[2], bins.minZ);
               bounds[3] = Math.max(bounds[3], bins.maxX);
               bounds[4] = Math.max(bounds[4], bins.maxY);
               bounds[5] = Math.max(bounds[5], bins.maxZ);
            }
         }
      }
      this.titanium$faces = faces;
      this.titanium$allocations = new TlsfAllocator.Allocation[TITANIUM$LAYERS * 2];
      this.titanium$draws = draws;
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void titanium$close(CallbackInfo ci) {
      this.titanium$draws = new SectionMesh.SectionDraw[TITANIUM$LAYERS];
      for (FaceList faces : this.titanium$faces) {
         if (faces != null) {
            FaceListArena.release(faces);
         }
      }
   }

   @Override
   public SectionMesh.SectionDraw titanium$draw(int layer) {
      return this.titanium$draws[layer];
   }

   @Override
   public FaceList titanium$faces(int layer) {
      return this.titanium$faces[layer];
   }

   @Override
   public float[] titanium$bounds() {
      return this.titanium$bounds;
   }

   @Override
   public Pieces titanium$pieces() {
      return this.titanium$pieces;
   }

   @Override
   public int titanium$phase() {
      return this.titanium$phase;
   }

   @Override
   public boolean titanium$hidden() {
      return this.titanium$hidden;
   }

   @Override
   public void titanium$setHidden(boolean hidden) {
      this.titanium$hidden = hidden;
   }

   @Override
   public TlsfAllocator.Allocation titanium$allocation(int slot) {
      return this.titanium$allocations[slot];
   }

   @Override
   public void titanium$setAllocation(int slot, TlsfAllocator.Allocation allocation) {
      this.titanium$allocations[slot] = allocation;
   }
}
