package dev.titanium.menus;

import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

final class Item {
   static final int AWAY = -30000;
   static final int SMALLEST = 8;
   final String id;
   final Component title;
   final AbstractWidget widget;
   AbstractSelectionList<?> list;
   GuiEventListener row;
   int drawn;
   int baseX;
   int baseY;
   int baseWidth;
   int baseHeight;
   int x;
   int y;
   int width;
   int height;
   private int setX;
   private int setY;
   private int setWidth;
   private int setHeight;

   Item(String id, Component title, AbstractWidget widget) {
      this.id = id;
      this.title = title;
      this.widget = widget;
      if (widget != null) {
         this.baseX = this.setX = widget.getX();
         this.baseY = this.setY = widget.getY();
         this.baseWidth = this.setWidth = widget.getWidth();
         this.baseHeight = this.setHeight = widget.getHeight();
      }
   }

   static Item drawn(String id, Component title, int x, int y, int width, int height) {
      Item item = new Item(id, title, null);
      item.baseX = x;
      item.baseY = y;
      item.baseWidth = width;
      item.baseHeight = height;
      return item;
   }

   boolean canColor() {
      return this.widget instanceof AbstractButton || this.widget instanceof AbstractSliderButton || this.isWindow();
   }

   boolean canWrite() {
      return this.widget != null || this.isWindow();
   }

   boolean canStretch() {
      return this.widget instanceof AbstractButton || this.widget instanceof AbstractSliderButton || this.widget instanceof EditBox || this.id.equals(Menus.LOGO);
   }

   boolean canHide() {
      return !this.isWindow();
   }

   boolean isWindow() {
      return this.id.equals(Menus.WINDOW);
   }

   private void measure() {
      if (this.widget.getX() != this.setX) {
         this.baseX = this.widget.getX();
      }
      if (this.widget.getY() != this.setY) {
         this.baseY = this.widget.getY();
      }
      if (this.widget.getWidth() != this.setWidth) {
         this.baseWidth = this.widget.getWidth();
      }
      if (this.widget.getHeight() != this.setHeight) {
         this.baseHeight = this.widget.getHeight();
      }
   }

   void place(Style.Spot spot, int shiftX, int shiftY, int screenWidth, int screenHeight, boolean showHidden) {
      if (this.widget != null) {
         this.measure();
      }
      this.width = spot != null && spot.width > 0 && this.canStretch() ? spot.width : this.baseWidth;
      this.height = spot != null && spot.height > 0 && this.canStretch() ? spot.height : this.baseHeight;
      if (this.id.equals(Menus.LOGO)) {
         this.height = Math.round(this.baseHeight * this.width / (float) this.baseWidth);
      }
      this.x = this.baseX + shiftX;
      this.y = this.baseY + shiftY;
      if (spot != null) {
         this.x += spot.x;
         this.y += spot.y;
         if (spot.x != 0) {
            this.x = Math.clamp(this.x, 0, Math.max(0, screenWidth - this.width));
         }
         if (spot.y != 0) {
            this.y = Math.clamp(this.y, 0, Math.max(0, screenHeight - this.height));
         }
      }
      if (this.widget != null) {
         this.write(spot != null && spot.hidden && !showHidden ? AWAY : this.x, this.y, this.width, this.height);
      }
   }

   void loosen() {
      this.write(this.baseX, this.baseY, this.baseWidth, this.baseHeight);
   }

   void placeInRow(Style.Spot spot, boolean showHidden, int frame) {
      this.baseX = this.widget.getX();
      this.baseY = this.widget.getY();
      this.baseWidth = this.widget.getWidth();
      this.baseHeight = this.widget.getHeight();
      this.width = spot != null && spot.width > 0 && this.canStretch() ? spot.width : this.baseWidth;
      this.height = spot != null && spot.height > 0 && this.canStretch() ? spot.height : this.baseHeight;
      this.x = spot == null ? this.baseX : this.baseX + spot.x;
      this.y = spot == null ? this.baseY : this.baseY + spot.y;
      this.drawn = frame;
      this.write(spot != null && spot.hidden && !showHidden ? AWAY : this.x, this.y, this.width, this.height);
   }

   private void write(int x, int y, int width, int height) {
      if (this.widget.getWidth() != width) {
         this.widget.setWidth(width);
      }
      if (this.widget.getHeight() != height) {
         this.widget.setHeight(height);
      }
      if (this.widget.getX() != x) {
         this.widget.setX(x);
      }
      if (this.widget.getY() != y) {
         this.widget.setY(y);
      }
      this.setX = this.widget.getX();
      this.setY = this.widget.getY();
      this.setWidth = this.widget.getWidth();
      this.setHeight = this.widget.getHeight();
   }

   void restore() {
      if (this.row != null) {
         this.loosen();
      } else if (this.widget != null) {
         this.measure();
         this.write(this.baseX, this.baseY, this.baseWidth, this.baseHeight);
      }
   }

   boolean contains(double x, double y) {
      return x >= this.x && y >= this.y && x < this.x + this.width && y < this.y + this.height;
   }
}
