package dev.titanium.mixin.render.mesh;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.titanium.core.config.Switches;
import dev.titanium.mesh.BlockBox;
import dev.titanium.mesh.BoxedRegion;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
   @Shadow
   @Final
   private boolean ambientOcclusion;
   @Shadow
   @Final
   private boolean cutoutLeaves;

   @Inject(method = "compile", at = @At("HEAD"))
   private void titanium$open(
      SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack builders, CallbackInfoReturnable<SectionCompiler.Results> cir
   ) {
      if (Switches.fastBlocks) {
         ((BoxedRegion) region).titanium$open(section);
      }
   }

   @Inject(method = "compile", at = @At("RETURN"))
   private void titanium$close(
      SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack builders, CallbackInfoReturnable<SectionCompiler.Results> cir
   ) {
      ((BoxedRegion) region).titanium$close();
   }

   @ModifyExpressionValue(
      method = "compile",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;betweenClosed(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/lang/Iterable;")
   )
   private Iterable<BlockPos> titanium$skipAir(Iterable<BlockPos> all, @Local(argsOnly = true) RenderSectionRegion region) {
      BlockBox box = ((BoxedRegion) region).titanium$box();
      return box == null ? all : box.blocks();
   }

   @ModifyExpressionValue(
      method = "compile",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;")
   )
   private RenderShape titanium$visible(
      RenderShape shape, @Local(argsOnly = true) RenderSectionRegion region, @Local(name = "pos") BlockPos pos, @Local(name = "blockState") BlockState state,
      @Local(name = "quadOutput") BlockQuadOutput output, @Local(name = "opaqueQuadOutput") BlockQuadOutput opaque
   ) {
      BlockBox box = shape == RenderShape.MODEL ? ((BoxedRegion) region).titanium$box() : null;
      if (box == null) {
         return shape;
      }
      boolean done = box.isBuried(pos, state)
         || this.ambientOcclusion && box.draw(region, pos, state, ModelBlockRenderer.forceOpaque(this.cutoutLeaves, state) ? opaque : output, opaque);
      return done ? RenderShape.INVISIBLE : shape;
   }

   @WrapWithCondition(
      method = "compile",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"
      )
   )
   private boolean titanium$hasSurface(
      FluidRenderer renderer, BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output, BlockState state, FluidState fluid
   ) {
      BlockBox box = level instanceof BoxedRegion region ? region.titanium$box() : null;
      return box == null || !box.isSurrounded(pos, fluid);
   }
}
