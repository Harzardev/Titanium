package dev.titanium.setup;

import dev.titanium.apps.web.Web;
import dev.titanium.computer.Computer;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.ui.Plain;
import dev.titanium.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class SetupScreen extends Plain {
   private static final int WIDTH = 304;
   private static final int HEIGHT = 216;
   private static final int PADDING = 14;
   private static final int SPACE = WIDTH - PADDING * 2;
   private static final int ABOUT = 30;
   private static final int LINE = 10;
   private static final int GAP = 8;
   private static final int CARD = 32;
   private static final int ROW = 20;
   private static final int BUTTON = 86;
   private final Screen parent;
   private final boolean first = Computer.chosen() == null;
   private final List<Card> cards = new ArrayList<>();
   private Computer computer = Computer.chosen();
   private boolean tools = QualityOfLife.EXTRAS.on();
   private Step step = Step.SYSTEM;
   private AbstractWidget next;

   private enum Step {
      SYSTEM,
      TOOLS,
      READY;

      Component text(String part) {
         return Component.translatable("titanium.setup." + this.name().toLowerCase(Locale.ROOT) + "." + part);
      }
   }

   private record Card(AbstractWidget button, BooleanSupplier chosen) {
   }

   public SetupScreen(Screen parent) {
      super(Component.translatable("titanium.setup"));
      this.parent = parent;
   }

   public static void ask(Minecraft minecraft) {
      if (Computer.chosen() == null && minecraft.gui.overlay() == null && minecraft.gui.screen() instanceof TitleScreen screen) {
         minecraft.gui.setScreen(new SetupScreen(screen));
      }
   }

   private int left() {
      return (this.width - WIDTH) / 2;
   }

   private int top() {
      return Math.max(4, (this.height - HEIGHT) / 2);
   }

   private int inside() {
      return this.left() + PADDING;
   }

   private Component about() {
      return this.step == Step.TOOLS ? Web.text("titanium.setup.tools.about") : this.step.text("about");
   }

   private int cardTop() {
      return this.top() + ABOUT + this.font.split(this.about(), SPACE).size() * LINE + GAP;
   }

   @Override
   protected void init() {
      this.cards.clear();
      if (this.step == Step.SYSTEM) {
         int width = (SPACE - GAP * 2) / 3;
         for (Computer choice : Computer.values()) {
            this.card(choice.title(), () -> this.computer == choice, choice.ordinal(), width, () -> {
               this.computer = choice;
               this.next.active = true;
            });
         }
      } else if (this.step == Step.TOOLS) {
         int width = (SPACE - GAP) / 2;
         this.card(this.step.text("on"), () -> this.tools, 0, width, () -> this.tools = true);
         this.card(this.step.text("off"), () -> !this.tools, 1, width, () -> this.tools = false);
      }
      int y = this.top() + HEIGHT - PADDING - 18;
      if (this.step != Step.SYSTEM) {
         this.addRenderableWidget(Theme.button(CommonComponents.GUI_BACK, () -> false, this.inside(), y, BUTTON, 18, () -> this.go(-1)));
      }
      boolean last = this.step == Step.READY;
      Component text = !last ? Component.translatable("titanium.setup.next") : this.first ? Component.translatable("titanium.setup.start") : CommonComponents.GUI_DONE;
      this.next = this.addRenderableWidget(
         Theme.button(text, () -> false, this.inside() + SPACE - BUTTON, y, BUTTON, 18, last ? this::finish : () -> this.go(1))
      );
      this.next.active = this.computer != null;
   }

   private void card(Component text, BooleanSupplier chosen, int place, int width, Runnable action) {
      AbstractWidget button = Theme.button(text, chosen, this.inside() + place * (width + GAP), this.cardTop(), width, CARD, action);
      this.cards.add(new Card(this.addRenderableWidget(button), chosen));
   }

   private void go(int direction) {
      Step[] all = Step.values();
      this.step = all[Math.clamp(this.step.ordinal() + direction, 0, all.length - 1)];
      this.rebuildWidgets();
   }

   private void finish() {
      this.computer.choose();
      QualityOfLife.EXTRAS.set(this.tools);
      QualityOfLife.save();
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   protected void paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.left(), top = this.top();
      Theme.panel(graphics, left, top, left + WIDTH, top + HEIGHT);
      graphics.text(this.font, this.step.text("title"), this.inside(), top + 13, Theme.TEXT, false);
      Component progress = Component.translatable("titanium.setup.step", this.step.ordinal() + 1, Step.values().length);
      graphics.text(this.font, progress, this.inside() + SPACE - this.font.width(progress), top + 13, Theme.FAINT, false);
      this.write(graphics, this.about(), top + ABOUT, Theme.MUTED);
      for (Card card : this.cards) {
         if (card.chosen.getAsBoolean()) {
            Theme.accentBar(graphics, card.button.getX() - 1, card.button.getY() - 1, card.button.getRight() + 1, card.button.getBottom() + 1, 0.0F, 1.0F);
         }
      }
      int y = this.cardTop() + CARD + GAP + 2;
      switch (this.step) {
         case SYSTEM -> {
            y = this.write(graphics, this.system(), y, Theme.TEXT);
            this.write(graphics, this.step.text("unsupported"), y, Theme.HEAVY);
         }
         case TOOLS -> {
            y = this.write(graphics, this.tools ? Web.text("titanium.setup.tools.on.about") : this.step.text("off.about"), y, Theme.TEXT);
            this.write(graphics, this.step.text("later"), y, Theme.MUTED);
         }
         case READY -> {
            y = this.row(graphics, Component.translatable("titanium.computer.row"), this.computer.title(), this.cardTop());
            y = this.row(graphics, Component.translatable("titanium.qol.extras"), this.tools ? CommonComponents.OPTION_ON : Step.TOOLS.text("off"), y);
            this.write(graphics, this.step.text("later"), y + GAP, Theme.MUTED);
         }
      }
   }

   private Component system() {
      if (this.computer == null) {
         return this.step.text("pick");
      }
      if (this.computer == Computer.MACOS) {
         return Component.translatable("titanium.setup.system.no_apps", this.computer.title());
      }
      return Web.isPossible(this.computer) ? Component.translatable("titanium.setup.system.apps", this.computer.title()) : Web.impossible(this.computer);
   }

   private int write(GuiGraphicsExtractor graphics, Component text, int y, int color) {
      for (FormattedCharSequence line : this.font.split(text, SPACE)) {
         graphics.text(this.font, line, this.inside(), y, color, false);
         y += LINE;
      }
      return y + GAP / 2;
   }

   private int row(GuiGraphicsExtractor graphics, Component name, Component value, int y) {
      int left = this.inside(), right = left + SPACE;
      Theme.rounded(graphics, left, y, right, y + ROW, Theme.ROW);
      graphics.text(this.font, name, left + 7, y + 6, Theme.MUTED, false);
      graphics.text(this.font, value, right - 7 - this.font.width(value), y + 6, Theme.TEXT, false);
      return y + ROW + 2;
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return !this.first;
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }
}
