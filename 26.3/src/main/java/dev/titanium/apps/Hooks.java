package dev.titanium.apps;

import dev.titanium.apps.web.WebWindow;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

public final class Hooks {
   private Hooks() {
   }

   static void side(Screen screen) {
      ScreenEvents.afterExtract(screen).register((opened, graphics, mouseX, mouseY, partialTick) -> {
         WebWindow.extractSide(graphics, mouseX, mouseY);
         WebWindow.extractClosing(graphics);
      });
   }

   public static ItemStack pointed(AbstractContainerScreen<?> screen) {
      return screen.hoveredSlot == null ? ItemStack.EMPTY : screen.hoveredSlot.getItem();
   }
}
