package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.titanium.menus.Backdrop;
import dev.titanium.menus.MenuEditor;
import dev.titanium.menus.MenuPaint;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Screen.class)
abstract class MenuScreenMixin {
   @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
   private void titanium$menu(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) {
      Screen screen = (Screen) (Object) this;
      if (!MenuEditor.isOpen()) {
         Menus.before(screen);
         original.call(graphics, mouseX, mouseY, partialTick);
         return;
      }
      MenuEditor.follow(mouseX, mouseY);
      Menus.before(screen);
      original.call(graphics, -30000, -30000, partialTick);
      MenuEditor.extract(graphics, mouseX, mouseY);
   }

   @WrapMethod(method = "extractPanorama")
   private void titanium$panorama(GuiGraphicsExtractor graphics, float partialTick, Operation<Void> original) {
      Backdrop back = Menus.backdrop((Screen) (Object) this);
      if (!MenuPaint.covers(back)) {
         original.call(graphics, partialTick);
      }
      MenuPaint.panorama((Screen) (Object) this, back, graphics);
   }

   @WrapMethod(method = "extractBlurredBackground")
   private void titanium$blur(GuiGraphicsExtractor graphics, Operation<Void> original) {
      if (MenuPaint.blurs(Menus.backdrop((Screen) (Object) this))) {
         original.call(graphics);
      }
   }

   @WrapMethod(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V")
   private void titanium$menuBackground(GuiGraphicsExtractor graphics, Operation<Void> original) {
      if (!MenuPaint.over((Screen) (Object) this, graphics)) {
         original.call(graphics);
      }
   }

   @WrapMethod(method = "extractTransparentBackground")
   private void titanium$transparentBackground(GuiGraphicsExtractor graphics, Operation<Void> original) {
      if (!MenuPaint.over((Screen) (Object) this, graphics)) {
         original.call(graphics);
      }
   }

   @Inject(method = "init(II)V", at = @At("HEAD"))
   private void titanium$beforeInit(int width, int height, CallbackInfo ci) {
      Menus.beforeLayout((Screen) (Object) this);
   }

   @Inject(method = "rebuildWidgets", at = @At("HEAD"))
   private void titanium$beforeRebuild(CallbackInfo ci) {
      Menus.beforeLayout((Screen) (Object) this);
   }
}
