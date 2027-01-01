package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(StringWidget.class)
abstract class MenuTitleMixin {
   @ModifyExpressionValue(method = "visitLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/StringWidget;getMessage()Lnet/minecraft/network/chat/Component;"))
   private Component titanium$text(Component message) {
      return Menus.text((AbstractWidget) (Object) this, message);
   }
}
