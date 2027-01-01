package dev.titanium.mixin.details;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyDetailsMixin {
   @ModifyExpressionValue(
      method = "render",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SkyRenderer;renderTarget:Lcom/mojang/blaze3d/pipeline/RenderTarget;", opcode = Opcodes.GETFIELD)
   )
   private RenderTarget titanium$current(RenderTarget target) {
      return Minecraft.getInstance().gameRenderer.mainRenderTarget();
   }

   @Inject(method = {"renderSun", "renderMoon"}, at = @At("HEAD"), cancellable = true)
   private void titanium$bodies(CallbackInfo ci) {
      if (!QualityOfLife.SUN_AND_MOON.on()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
   private void titanium$stars(CallbackInfo ci) {
      if (!QualityOfLife.STARS.on()) {
         ci.cancel();
      }
   }
}
