package dev.titanium.mixin.menus;

import dev.titanium.menus.Menus;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractSliderButton.class)
abstract class MenuSliderMixin extends AbstractWidget.WithInactiveMessage {
   @Shadow
   protected double value;

   private MenuSliderMixin(int x, int y, int width, int height, Component message) {
      super(x, y, width, height, message);
   }

   @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
   private void titanium$color(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      int color = Menus.color(this);
      if (color != 0) {
         Menus.slider(graphics, this, color, this.value, this.isHoveredOrFocused(), this.alpha);
         this.extractScrollingStringOverContents(graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE), this.getMessage(), 2);
         this.handleCursor(graphics);
         ci.cancel();
      }
   }
}
