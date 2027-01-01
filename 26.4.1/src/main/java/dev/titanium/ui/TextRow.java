package dev.titanium.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

final class TextRow extends SettingRow {
   private final Supplier<String> getter;
   private final Consumer<String> setter;
   private final int longest;
   private final boolean secret;
   private String text;

   TextRow(Component name, Component description, int longest, boolean secret, Supplier<String> getter, Consumer<String> setter) {
      super(name, description, Impact.NONE, false);
      this.getter = getter;
      this.setter = setter;
      this.longest = longest;
      this.secret = secret;
      this.text = getter.get();
   }

   @Override
   protected void extractControl(GuiGraphicsExtractor graphics, float elapsed) {
      int left = this.controlLeft(), right = this.controlRight(), top = this.getY() + 3, bottom = this.getBottom() - 3;
      Theme.rounded(graphics, left, top, right, bottom, this.isFocused() ? Theme.accent(0.2F) : Theme.TRACK);
      Theme.rounded(graphics, left + 1, top + 1, right - 1, bottom - 1, Theme.SIDEBAR);
      String shown = this.secret ? "*".repeat(this.text.length()) : this.text;
      while (this.font.width(shown) > right - left - 10 && !shown.isEmpty()) {
         shown = shown.substring(1);
      }
      if (shown.isEmpty() && !this.isFocused()) {
         graphics.text(this.font, "-", left + 5, top + 3, Theme.FAINT, false);
      }
      graphics.text(this.font, shown, left + 5, top + 3, this.active ? Theme.TEXT : Theme.FAINT, false);
      if (this.isFocused() && Util.getMillis() / 400L % 2L == 0L) {
         int x = left + 5 + this.font.width(shown);
         graphics.fill(x, top + 2, x + 1, bottom - 2, Theme.TEXT);
      }
   }

   private void change(String value) {
      this.text = value.length() > this.longest ? value.substring(0, this.longest) : value;
      this.setter.accept(this.text);
   }

   @Override
   public void setFocused(boolean focused) {
      super.setFocused(focused);
      if (!focused) {
         this.text = this.getter.get();
      }
      Minecraft.getInstance().onTextInputFocusChange(this, focused);
   }

   @Override
   protected boolean press(double mouseX) {
      return true;
   }

   @Override
   protected boolean adjust(int direction) {
      return true;
   }

   @Override
   protected Component value() {
      return this.secret ? Component.empty() : Component.literal(this.getter.get());
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (event.isPaste()) {
         this.change(this.text + Minecraft.getInstance().keyboardHandler.getClipboard().strip().replaceAll("[\\r\\n]", ""));
         return true;
      }
      if (event.key() == InputConstants.KEY_BACKSPACE) {
         this.change(event.hasControlDown() || this.text.isEmpty() ? "" : this.text.substring(0, this.text.offsetByCodePoints(this.text.length(), -1)));
         return true;
      }
      return false;
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      if (event.isAllowedChatCharacter()) {
         this.change(this.text + event.codepointAsString());
         return true;
      }
      return false;
   }
}
