package dev.titanium.mixin.ui;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.titanium.intro.Picture;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
   @Shadow
   @Final
   private RenderTarget mainRenderTarget;

   @WrapOperation(
      method = "render()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"), require = 0
   )
   private void titanium$introPicture(GuiRenderer renderer, Operation<Void> original) {
      Picture.begin(this.mainRenderTarget);
      original.call(renderer);
      Picture.end(this.mainRenderTarget);
   }

   @ModifyExpressionValue(
      method = "processBlurEffect",
      at = @At(
         value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/renderer/GameRenderer;mainRenderTarget:Lcom/mojang/blaze3d/pipeline/RenderTarget;"
      ),
      require = 0
   )
   private RenderTarget titanium$blurIntroPicture(RenderTarget main) {
      return Picture.current() == null ? main : Picture.current();
   }
}
