package dev.titanium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class WaterMaskMixin {
   @WrapOperation(
      method = "render",
      at = @At(
         value = "NEW",
         target = "(Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/GpuFormat;)Lcom/mojang/blaze3d/resource/RenderTargetDescriptor$TextureProperties;",
         ordinal = 0
      ),
      require = 0
   )
   private RenderTargetDescriptor.TextureProperties titanium$waterMask(
      Vector4fc clear, GpuFormat format, Operation<RenderTargetDescriptor.TextureProperties> original, @Local FeatureRenderDispatcher.PreparedFrame frame
   ) {
      return original.call(frame.hasAnyWaterMask() ? clear : null, format);
   }
}
