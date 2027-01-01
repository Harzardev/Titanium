package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import dev.titanium.render.SectionFaces;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
   @WrapOperation(
      method = "compile",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/SectionBufferBuilder;build()Lcom/mojang/blaze3d/vertex/MeshData;")
   )
   private MeshData titanium$build(SectionBufferBuilder builder, Operation<MeshData> original, @Local ChunkSectionLayer layer) {
      MeshData mesh = original.call(builder);
      if (mesh != null) {
         SectionFaces.process(mesh, layer);
      }
      return mesh;
   }
}
