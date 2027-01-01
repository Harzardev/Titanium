package dev.titanium.worlds;

import dev.titanium.apps.Apps;
import dev.titanium.ui.Plain;
import dev.titanium.ui.Theme;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class BackupsScreen extends Plain {
   private static final DateTimeFormatter TIME = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT);
   private static final int WIDTH = 340;
   private static final int ROW = 24;
   private static final int BUTTON = 56;
   private final Screen parent;
   private List<Backups.Backup> backups = List.of();
   private Component message = Component.empty();
   private double scroll;

   public BackupsScreen(Screen parent) {
      super(Component.translatable("titanium.backups.title"));
      this.parent = parent;
   }

   private int left() {
      return Math.max(4, (this.width - WIDTH) / 2);
   }

   private int right() {
      return this.width - this.left();
   }

   private int listTop() {
      return 40;
   }

   private int listBottom() {
      return this.height - 38;
   }

   @Override
   protected void init() {
      this.backups = Backups.all();
      IntegratedServer server = this.minecraft.getSingleplayerServer();
      if (server != null) {
         this.addRenderableWidget(Theme.button(Component.translatable("titanium.backups.now"), () -> false, this.left() + 8, this.height - 30, 130, 20, () -> {
            if (!Backups.isWorking()) {
               this.message = Component.translatable("titanium.backups.working");
               Backups.now(server, Backups.Reason.MANUAL).thenAccept(done -> this.done(done, "titanium.backups.saved"));
            }
         }));
      }
      this.addRenderableWidget(Theme.button(CommonComponents.GUI_DONE, () -> false, this.right() - 98, this.height - 30, 90, 20, this::onClose));
   }

   private void done(boolean worked, String text) {
      this.minecraft.execute(() -> {
         this.message = Component.translatable(worked ? text : "titanium.backups.failed");
         this.backups = Backups.all();
      });
   }

   private int most() {
      return Math.max(0, this.backups.size() * ROW - (this.listBottom() - this.listTop()));
   }

   @Override
   protected void paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.left(), right = this.right(), top = this.listTop(), bottom = this.listBottom();
      Theme.panel(graphics, left, 8, right, this.height - 6);
      graphics.text(this.font, this.title, left + 10, 16, Theme.TEXT, false);
      Component line = Backups.isWorking() ? Component.translatable("titanium.backups.working")
         : this.message.getString().isEmpty() && this.minecraft.getSingleplayerServer() != null ? Component.translatable("titanium.backups.leave") : this.message;
      graphics.text(this.font, Theme.fit(this.font, line.getString(), right - left - 20), left + 10, 27, Theme.MUTED, false);
      this.scroll = Math.clamp(this.scroll, 0.0, this.most());
      if (this.backups.isEmpty()) {
         Component none = Component.translatable("titanium.backups.none");
         graphics.text(this.font, none, (this.width - this.font.width(none)) / 2, (top + bottom) / 2 - 4, Theme.MUTED, false);
      }
      graphics.enableScissor(left, top, right, bottom);
      for (int i = 0; i < this.backups.size(); i++) {
         int y = top + i * ROW - (int) this.scroll;
         if (y + ROW > top && y < bottom) {
            this.row(graphics, this.backups.get(i), y, mouseX, mouseY);
         }
      }
      graphics.disableScissor();
   }

   private void row(GuiGraphicsExtractor graphics, Backups.Backup backup, int y, int mouseX, int mouseY) {
      int left = this.left() + 6, right = this.right() - 6;
      boolean inside = mouseY >= y && mouseY < y + ROW - 2 && mouseY >= this.listTop() && mouseY < this.listBottom();
      Theme.rounded(graphics, left, y, right, y + ROW - 2, Theme.ROW);
      int text = right - left - BUTTON * 2 - 16;
      String reason = Backups.name(backup.reason()).getString(), name = Theme.fit(this.font, backup.world(), Math.max(40, text - this.font.width(reason) - 8));
      graphics.text(this.font, name, left + 6, y + 3, Theme.TEXT, false);
      graphics.text(this.font, reason, left + 14 + this.font.width(name), y + 3, Theme.accent(0.4F), false);
      String about = TIME.format(backup.time()) + "   " + String.format(Locale.ROOT, "%.1f MB", backup.size() / 1048576.0);
      graphics.text(this.font, Theme.fit(this.font, about, text), left + 6, y + 13, Theme.MUTED, false);
      boolean ready = this.canRestore();
      for (int i = 0; i < 2; i++) {
         int x = right - (i + 1) * (BUTTON + 3);
         boolean usable = i == 0 ? !Backups.isWorking() : ready, over = usable && inside && mouseX >= x && mouseX < x + BUTTON;
         Theme.rounded(graphics, x, y + 3, x + BUTTON, y + ROW - 5, Theme.TRACK);
         if (over) {
            Theme.accentBar(graphics, x + 1, y + 4, x + BUTTON - 1, y + ROW - 6, 0.0F, 0.7F);
         }
         String label = Theme.fit(this.font, Component.translatable(i == 0 ? "titanium.backups.delete" : "titanium.backups.restore").getString(), BUTTON - 4);
         graphics.text(this.font, label, x + (BUTTON - this.font.width(label)) / 2, y + 7, usable ? Theme.TEXT : Theme.FAINT, false);
      }
   }

   private boolean canRestore() {
      return this.minecraft.level == null && !Backups.isWorking();
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (super.mouseClicked(event, doubleClick)) {
         return true;
      }
      if (event.y() < this.listTop() || event.y() >= this.listBottom()) {
         return false;
      }
      int index = (int) Math.floor((event.y() - this.listTop() + this.scroll) / ROW);
      if (index < 0 || index >= this.backups.size()) {
         return false;
      }
      Backups.Backup backup = this.backups.get(index);
      int right = this.right() - 6;
      if (!Backups.isWorking() && event.x() >= right - BUTTON - 3 && event.x() < right - 3) {
         Apps.click();
         this.confirm(backup, "titanium.backups.delete", () -> Backups.delete(backup));
         return true;
      }
      if (this.canRestore() && event.x() >= right - (BUTTON + 3) * 2 && event.x() < right - BUTTON - 6) {
         Apps.click();
         this.confirm(backup, "titanium.backups.restore", () -> {
            this.message = Component.translatable("titanium.backups.working");
            Backups.restore(backup).thenAccept(done -> this.done(done, "titanium.backups.restored"));
         });
         return true;
      }
      return false;
   }

   private void confirm(Backups.Backup backup, String key, Runnable action) {
      this.minecraft.gui.setScreen(new ConfirmScreen(yes -> {
         if (yes) {
            action.run();
         }
         this.minecraft.gui.setScreen(this);
      }, Component.translatable(key + ".title", backup.world()), Component.translatable(key + ".about", TIME.format(backup.time()))));
   }

   @Override
   public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
      this.scroll -= Theme.notches(scrollY) * ROW * 1.5;
      return true;
   }

   @Override
   public void onClose() {
      if (!Backups.isRestoring()) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }
}
