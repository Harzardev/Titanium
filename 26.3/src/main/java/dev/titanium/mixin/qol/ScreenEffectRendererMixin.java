package dev.titanium.mixin.qol;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
   @Unique
   private static final float LOWEST_FIRE = 0.55F;

   @WrapOperation(
      method = "submit",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"
      )
   )
   private void titanium$fire(PoseStack pose, SubmitNodeCollector nodes, TextureAtlasSprite sprite, Operation<Void> original) {
      pose.pushPose();
      pose.translate(0.0F, (QualityOfLife.FIRE.fraction() - 1.0F) * LOWEST_FIRE, 0.0F);
      original.call(pose, nodes, sprite);
      pose.popPose();
   }

   @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
   private void titanium$totem(PoseStack pose, float x, float y, float z, Operation<Void> original) {
      float size = QualityOfLife.TOTEM.fraction();
      original.call(pose, x * size, y * size, z * size);
   }
}
