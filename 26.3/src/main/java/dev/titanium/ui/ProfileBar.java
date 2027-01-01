package dev.titanium.ui;

import dev.titanium.profiles.Profiles;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

final class ProfileBar {
   private static final int SAVE_WIDTH = 40;
   private static final int WIDEST = 124;
   private static final int NARROWEST = 58;
   private static final int GAP = 4;
   private static final int TALL = 16;
   private static final int LINE = 17;
   private static final int MOST_LINES = 9;
   private static final int CROSS = 16;
   private static final int PROMPT_WIDTH = 190;
   private static final int PROMPT_HEIGHT = 74;
   private static final int SHADE = 0xA0000000;
   private static final int LIST = 0xFF141820;
   private static final long SURE_MILLIS = 2500L;
   private final Profiles profiles;
   private final Font font = Minecraft.getInstance().font;
   private final Runnable commit;
   private final Runnable changed;
   private final Consumer<Component> message;
   private final TabButton menu;
   private final TabButton save;
   private final TabButton confirm;
   private final TabButton cancel;
   private EditBox field;
   private boolean open;
   private boolean different;
   private int first;
   private String sure = "";
   private long sureSince;
   private int width;
   private int height;
   private int ticks;

   ProfileBar(Profiles profiles, Runnable commit, Runnable changed, Consumer<Component> message) {
      this.profiles = profiles;
      this.commit = commit;
      this.changed = changed;
      this.message = message;
      this.menu = new TabButton(Component.translatable("titanium.profiles.menu"), true, () -> false, this::toggle);
      this.save = new TabButton(Component.translatable("titanium.profiles.save"), true, () -> false, this::ask);
      this.confirm = new TabButton(Component.translatable("titanium.profiles.save"), true, () -> false, this::store);
      this.cancel = new TabButton(CommonComponents.GUI_CANCEL, true, () -> false, this::close);
   }

   static int least() {
      return NARROWEST + GAP + SAVE_WIDTH;
   }

   List<TabButton> buttons() {
      return List.of(this.menu, this.save);
   }

   void place(int left, int right, int top, int width, int height) {
      this.width = width;
      this.height = height;
      int space = Math.clamp(right - left - GAP - SAVE_WIDTH, NARROWEST, WIDEST);
      this.save.setRectangle(SAVE_WIDTH, TALL, right - SAVE_WIDTH, top);
      this.menu.setRectangle(space, TALL, right - SAVE_WIDTH - GAP - space, top);
      this.open = false;
      this.refresh();
      if (this.field != null) {
         this.ask(this.field.getValue());
      }
   }

   private void refresh() {
      this.different = this.profiles.isChanged();
      String selected = this.profiles.selected();
      Component name = selected.isEmpty() ? Component.translatable("titanium.profiles.none") : Component.literal(this.different ? selected + " *" : selected);
      this.menu.setMessage(name);
   }

   void tick() {
      if (++this.ticks % 10 == 0) {
         this.refresh();
      }
      if (!this.sure.isEmpty() && Util.getMillis() - this.sureSince > SURE_MILLIS) {
         this.sure = "";
      }
   }

   boolean isBusy() {
      return this.open || this.field != null;
   }

   private void toggle() {
      this.open = !this.open;
      this.sure = "";
      this.first = Math.max(0, this.profiles.names().indexOf(this.profiles.selected()) - MOST_LINES + 1);
   }

   private void ask() {
      this.open = false;
      String name = this.profiles.selected();
      for (int i = 1; name.isEmpty(); i++) {
         String next = Component.translatable("titanium.profiles.default", i).getString();
         name = this.profiles.exists(next) ? "" : next;
      }
      this.ask(name);
   }

   void close() {
      if (this.field != null) {
         this.field.setFocused(false);
         this.field = null;
      }
   }

   private void ask(String name) {
      this.close();
      this.field = new EditBox(this.font, this.promptLeft() + 14, this.promptTop() + 29, PROMPT_WIDTH - 28, 10, Component.translatable("titanium.profiles.title"));
      this.field.setBordered(false);
      this.field.setMaxLength(Profiles.LONGEST_NAME);
      this.field.setValue(name);
      this.field.setTextColor(Theme.TEXT);
      this.field.setFocused(true);
      this.field.setHighlightPos(0);
      this.confirm.setRectangle(76, TALL, this.promptLeft() + PROMPT_WIDTH - 10 - 76, this.promptTop() + PROMPT_HEIGHT - 24);
      this.cancel.setRectangle(76, TALL, this.promptLeft() + 10, this.promptTop() + PROMPT_HEIGHT - 24);
   }

   private int promptLeft() {
      return (this.width - PROMPT_WIDTH) / 2;
   }

   private int promptTop() {
      return Math.max(4, this.height / 2 - PROMPT_HEIGHT);
   }

   private void store() {
      String name = this.field.getValue().trim();
      if (name.isEmpty()) {
         return;
      }
      this.close();
      this.commit.run();
      boolean done = this.profiles.save(name);
      this.message.accept(done ? Component.translatable("titanium.profiles.saved", name) : Component.translatable("titanium.profiles.failed"));
      this.refresh();
   }

   private void load(String name) {
      this.open = false;
      this.commit.run();
      this.profiles.apply(name);
      this.message.accept(Component.translatable("titanium.profiles.loaded", name));
      this.refresh();
      this.changed.run();
   }

   private void remove(String name) {
      if (!name.equals(this.sure)) {
         this.sure = name;
         this.sureSince = Util.getMillis();
         return;
      }
      this.sure = "";
      this.profiles.delete(name);
      this.first = Math.clamp(this.first, 0, Math.max(0, this.profiles.names().size() - MOST_LINES));
      this.message.accept(Component.translatable("titanium.profiles.deleted", name));
      this.refresh();
   }

   private int listWidth() {
      return Math.max(this.menu.getWidth(), WIDEST + 20);
   }

   private int listLeft() {
      return Math.max(2, this.menu.getRight() - this.listWidth());
   }

   private int listTop() {
      return this.menu.getBottom() + 2;
   }

   private int lines() {
      return Math.min(MOST_LINES, this.profiles.names().size());
   }

   private int listBottom() {
      return this.listTop() + Math.max(1, this.lines()) * LINE + 4;
   }

   private static void click() {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
   }

   boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (this.field != null) {
         if (this.confirm.mouseClicked(event, doubleClick) || this.cancel.mouseClicked(event, doubleClick)) {
            return true;
         }
         this.field.mouseClicked(event, doubleClick);
         return true;
      }
      if (!this.open) {
         return false;
      }
      double x = event.x(), y = event.y();
      if (x < this.listLeft() || x >= this.listLeft() + this.listWidth() || y < this.listTop() || y >= this.listBottom()) {
         boolean onMenu = this.menu.isMouseOver(x, y);
         this.open = false;
         return onMenu;
      }
      List<String> names = this.profiles.names();
      int index = this.first + (int) ((y - this.listTop() - 2) / LINE);
      if (index >= 0 && index < names.size()) {
         click();
         if (x >= this.listLeft() + this.listWidth() - CROSS - 2 || names.get(index).equals(this.sure)) {
            this.remove(names.get(index));
         } else {
            this.load(names.get(index));
         }
      }
      return true;
   }

   boolean mouseScrolled(double amount) {
      if (this.open) {
         this.first = Math.clamp(this.first - (int) Math.signum(amount), 0, Math.max(0, this.profiles.names().size() - MOST_LINES));
      }
      return this.isBusy();
   }

   boolean keyPressed(KeyEvent event) {
      if (this.field != null) {
         if (event.isEscape()) {
            this.close();
         } else if (event.isConfirmation()) {
            this.store();
         } else {
            this.field.keyPressed(event);
         }
         return true;
      }
      if (this.open && event.isEscape()) {
         this.open = false;
         return true;
      }
      return false;
   }

   boolean charTyped(CharacterEvent event) {
      if (this.field != null) {
         this.field.charTyped(event);
         return true;
      }
      return false;
   }

   void extractArrow(GuiGraphicsExtractor graphics) {
      int x = this.menu.getRight() - 11, y = this.menu.getY() + TALL / 2 - 1;
      for (int i = 0; i < 3; i++) {
         int row = this.open ? 2 - i : i;
         graphics.fill(x + i, y + row, x + 5 - i, y + row + 1, Theme.TEXT);
      }
      if (this.different) {
         graphics.fill(this.menu.getX() + 1, this.menu.getBottom() - 1, this.menu.getRight() - 1, this.menu.getBottom(), Theme.accent(1.0F));
      }
   }

   void extractOver(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      if (this.open) {
         graphics.nextStratum();
         this.extractList(graphics, mouseX, mouseY);
      }
      if (this.field != null) {
         graphics.nextStratum();
         this.extractPrompt(graphics, mouseX, mouseY);
      }
   }

   private void extractList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.listLeft(), top = this.listTop(), right = left + this.listWidth(), bottom = this.listBottom();
      Theme.rounded(graphics, left - 1, top - 1, right + 1, bottom + 1, Theme.TRACK);
      Theme.rounded(graphics, left, top, right, bottom, LIST);
      Theme.accentBar(graphics, left + 1, top - 1, right - 1, top, 0.0F, 1.0F);
      List<String> names = this.profiles.names();
      if (names.isEmpty()) {
         Component empty = Component.translatable("titanium.profiles.empty");
         graphics.text(this.font, SettingRow.fit(this.font, empty, right - left - 12), left + 6, top + 6, Theme.MUTED, false);
         return;
      }
      String selected = this.profiles.selected();
      for (int i = 0; i < this.lines(); i++) {
         String name = names.get(this.first + i);
         int y = top + 2 + i * LINE;
         boolean over = mouseX >= left && mouseX < right && mouseY >= y && mouseY < y + LINE, cross = over && mouseX >= right - CROSS - 2;
         if (over) {
            Theme.rounded(graphics, left + 2, y, right - 2, y + LINE - 1, Theme.ROW_ACTIVE);
         }
         if (name.equals(selected)) {
            for (int line = 2; line < LINE - 3; line++) {
               graphics.fill(left + 2, y + line, left + 4, y + line + 1, Theme.accent(line / (float) LINE));
            }
         }
         if (name.equals(this.sure)) {
            Component question = Component.translatable("titanium.profiles.delete");
            graphics.text(this.font, question, right - 8 - this.font.width(question), y + 4, Theme.HEAVY, false);
            String text = SettingRow.fit(this.font, Component.literal(name), right - left - 24 - this.font.width(question));
            graphics.text(this.font, text, left + 9, y + 4, Theme.MUTED, false);
            continue;
         }
         graphics.text(
            this.font, SettingRow.fit(this.font, Component.literal(name), right - left - CROSS - 14), left + 9, y + 4, over || name.equals(selected) ? Theme.TEXT : Theme.MUTED,
            false
         );
         int color = cross ? Theme.HEAVY : over ? Theme.MUTED : Theme.FAINT, x = right - CROSS + 3;
         for (int step = 0; step < 5; step++) {
            graphics.fill(x + step, y + 5 + step, x + step + 1, y + 6 + step, color);
            graphics.fill(x + 4 - step, y + 5 + step, x + 5 - step, y + 6 + step, color);
         }
      }
      if (names.size() > MOST_LINES) {
         int space = bottom - top - 4, size = Math.max(8, space * MOST_LINES / names.size());
         int y = top + 2 + (space - size) * this.first / (names.size() - MOST_LINES);
         graphics.fill(right - 1, y, right, y + size, Theme.FAINT);
      }
   }

   private void extractPrompt(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.promptLeft(), top = this.promptTop(), right = left + PROMPT_WIDTH, bottom = top + PROMPT_HEIGHT;
      graphics.fill(0, 0, this.width, this.height, SHADE);
      Theme.rounded(graphics, left - 1, top - 1, right + 1, bottom + 1, Theme.TRACK);
      Theme.rounded(graphics, left, top, right, bottom, LIST);
      Theme.accentBar(graphics, left + 1, top - 1, right - 1, top, 0.0F, 1.0F);
      graphics.text(this.font, Component.translatable("titanium.profiles.title"), left + 10, top + 9, Theme.TEXT, false);
      Theme.rounded(graphics, left + 9, top + 23, right - 9, top + 43, Theme.TRACK);
      Theme.rounded(graphics, left + 10, top + 24, right - 10, top + 42, Theme.SIDEBAR);
      this.confirm.setMessage(Component.translatable(this.profiles.exists(this.field.getValue()) ? "titanium.profiles.replace" : "titanium.profiles.save"));
      this.confirm.active = !this.field.getValue().isBlank();
      this.field.extractRenderState(graphics, mouseX, mouseY, 0.0F);
      this.confirm.extractRenderState(graphics, mouseX, mouseY, 0.0F);
      this.cancel.extractRenderState(graphics, mouseX, mouseY, 0.0F);
   }
}
