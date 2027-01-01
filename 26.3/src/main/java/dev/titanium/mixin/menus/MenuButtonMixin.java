package dev.titanium.mixin.menus;

import dev.titanium.menus.Menus;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractButton.class)
abstract class MenuButtonMixin extends AbstractWidget.WithInactiveMessage {
   @Shadow
   private Supplier<Boolean> overrideRenderHighlightedSprite;

   private MenuButtonMixin(int x, int y, int width, int height, Component message) {
      super(x, y, width, height, message);
   }

   @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
   private void titanium$color(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      int color = Menus.color(this);
      if (color != 0) {
         boolean hot = this.overrideRenderHighlightedSprite != null ? this.overrideRenderHighlightedSprite.get() : this.isHoveredOrFocused();
         Menus.button(graphics, this, color, hot, this.alpha);
         ci.cancel();
      }
   }
}
