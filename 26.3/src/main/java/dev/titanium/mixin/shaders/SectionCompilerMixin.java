package dev.titanium.mixin.shaders;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.titanium.shaders.ColorSplit;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
   @WrapMethod(method = "compile")
   private SectionCompiler.Results titanium$split(
      SectionPos position, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack buffers, Operation<SectionCompiler.Results> original
   ) {
      ColorSplit.begin();
      try {
         return original.call(position, region, sorting, buffers);
      } finally {
         ColorSplit.end();
      }
   }
}
