package dev.titanium.mixin.menus;

import dev.titanium.menus.Menus;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractWidget.class)
abstract class MenuTextMixin {
   @Inject(method = "extractRenderState", at = @At("HEAD"), require = 0)
   private void titanium$place(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      Menus.placeInRow((AbstractWidget) (Object) this);
   }

   @ModifyVariable(method = "extractScrollingStringOverContents", at = @At("HEAD"), argsOnly = true)
   private Component titanium$text(Component message) {
      return (Object) this instanceof AbstractButton || (Object) this instanceof AbstractSliderButton ? Menus.text((AbstractWidget) (Object) this, message) : message;
   }
}
