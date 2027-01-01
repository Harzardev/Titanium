package dev.titanium.menus;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.Screen;

final class Containers {
   private static AbstractContainerScreen<?> moved;
   private static int baseX;
   private static int baseY;
   private static int setX;
   private static int setY;

   private Containers() {
   }

   static boolean is(Screen screen) {
      return screen instanceof AbstractContainerScreen<?>;
   }

   static void place(Screen screen, Item item, Style.Spot spot) {
      AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;
      if (moved != container || container.leftPos != setX) {
         baseX = container.leftPos;
      }
      if (moved != container || container.topPos != setY) {
         baseY = container.topPos;
      }
      moved = container;
      item.baseX = baseX;
      item.baseY = baseY;
      item.baseWidth = container.imageWidth;
      item.baseHeight = container.imageHeight;
      item.place(spot, 0, 0, screen.width, screen.height, true);
      set(container, item.x, item.y);
   }

   static void restore() {
      if (moved != null) {
         if (moved.leftPos == setX && moved.topPos == setY) {
            set(moved, baseX, baseY);
         }
         moved = null;
      }
   }

   private static void set(AbstractContainerScreen<?> container, int x, int y) {
      if (container.leftPos != x || container.topPos != y) {
         container.leftPos = x;
         container.topPos = y;
         container.updateSlotWidgets();
      }
      setX = x;
      setY = y;
   }
}
