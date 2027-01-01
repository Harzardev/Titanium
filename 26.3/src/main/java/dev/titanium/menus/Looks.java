package dev.titanium.menus;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum Looks {
   NIGHT(0xE62A3344, 0, 0xFF8E9BB3, 0xFF1A2233, 0xFF07090E),
   OCEAN(0xE61E6E9C, 0, 0xFF9CCBE0, 0xFF0E4A6B, 0xFF051B2C),
   FOREST(0xE63C7A4B, 0, 0xFFB4D6A8, 0xFF2F5E3A, 0xFF0C1C12),
   SUNSET(0xE6B34A5C, 0, 0xFFF0BFA6, 0xFF402049, 0xFFD9714A),
   CANDY(0xE6F08DB8, 0, 0xFFFFC9E0, 0xFFF3A9CB, 0xFF86BDEB),
   GLASS(0x48FFFFFF, 0, 0, 0, 0);

   final int buttons;
   final int text;
   final int window;
   final int top;
   final int bottom;

   Looks(int buttons, int text, int window, int top, int bottom) {
      this.buttons = buttons;
      this.text = text;
      this.window = window;
      this.top = top;
      this.bottom = bottom;
   }

   public Component title() {
      return Component.translatable("titanium.menus.look." + this.name().toLowerCase(Locale.ROOT));
   }

   int sample() {
      return this.top == 0 ? 0xFF7A8494 : Colors.mix(this.top, Colors.solid(this.buttons), 0.5F);
   }

   void use() {
      Style all = Menus.all();
      all.buttons = this.buttons;
      all.text = this.text;
      all.window = this.window;
      all.back = this.top == 0 ? null : Backdrop.fade(this.top, this.bottom);
   }

   public void apply() {
      this.use();
      Menus.save();
   }
}
