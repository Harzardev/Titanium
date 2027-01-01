package dev.titanium.mixin.qol;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.titanium.qol.Crosshair;
import dev.titanium.qol.Zoom;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Shadow
   private void extractSpyglassOverlay(GuiGraphicsExtractor graphics, float scale) {
      throw new AssertionError();
   }

   @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
   private void titanium$hide(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
      if (Zoom.hidesHud() && this.minecraft.gui.screen() == null) {
         this.minecraft.gameRenderer.gameRenderState().guiRenderState.isHudHidden = true;
         ci.cancel();
      }
   }

   @Inject(method = "extractCameraOverlays", at = @At("RETURN"))
   private void titanium$spyglass(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
      if (Zoom.showsSpyglass()) {
         this.extractSpyglassOverlay(graphics, 1.125F);
      }
   }

   @WrapOperation(
      method = "extractCrosshair",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
         ordinal = 0
      )
   )
   private void titanium$crosshair(
      GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original
   ) {
      if (Crosshair.isReplaced()) {
         Crosshair.extract(graphics, x + width / 2, y + height / 2);
      } else {
         original.call(graphics, pipeline, sprite, x, y, width, height);
      }
   }
}
