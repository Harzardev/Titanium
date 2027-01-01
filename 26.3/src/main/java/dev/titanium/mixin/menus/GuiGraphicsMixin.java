package dev.titanium.mixin.menus;

import dev.titanium.menus.MenuLook;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsMixin {
   @ModifyVariable(
      method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0
   )
   private int titanium$label(int color) {
      return MenuLook.label(Menus.label(color));
   }
}
