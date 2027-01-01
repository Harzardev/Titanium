package dev.titanium.mixin.ui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.titanium.intro.Picture;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
   @WrapOperation(
      method = "tryEnableScissor", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;enableScissor(IIII)V"), require = 0
   )
   private void titanium$introScissor(RenderPass pass, int x, int y, int width, int height, Operation<Void> original) {
      original.call(pass, Picture.across(x), Picture.down(y), Picture.across(width), Picture.down(height));
   }
}
