package dev.titanium.ui;

import dev.titanium.apps.web.Web;
import dev.titanium.computer.Computer;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.setup.SetupScreen;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class Draw {
   static Path out;
   static int wrong;

   public static void main(String[] args) throws Exception {
      try (ZipFile game = new ZipFile(args[0]); var stream = game.getInputStream(game.getEntry("assets/minecraft/textures/font/ascii.png"))) {
         BufferedImage read = ImageIO.read(stream);
         Font.letters = new BufferedImage(read.getWidth(), read.getHeight(), BufferedImage.TYPE_INT_ARGB);
         Font.letters.createGraphics().drawImage(read, 0, 0, null);
      }
      for (int letter = 0; letter < 256; letter++) {
         int cell = Font.letters.getWidth() / 16, widest = 0;
         for (int i = 0; i < cell * cell; i++) {
            if (Font.letters.getRGB(letter % 16 * cell + i % cell, letter / 16 * cell + i / cell) >>> 24 > 127) {
               widest = Math.max(widest, i % cell + 1);
            }
         }
         Font.widths[letter] = letter == ' ' ? 4 : widest + 1;
      }
      Matcher texts = Pattern.compile("\"([a-z_.]+)\": \"((?:[^\"\\\\]|\\\\.)*)\"").matcher(Files.readString(Path.of(args[1])));
      while (texts.find()) {
         Component.TEXTS.put(texts.group(1), texts.group(2));
      }
      out = Path.of(args[2]);
      Files.createDirectories(out);
      for (int[] size : new int[][] {{640, 400}, {320, 240}}) {
         Screen.wide = size[0];
         Screen.high = size[1];
         run(size[0] + "x" + size[1]);
      }
      Web.packed = false;
      run("without");
      for (Component text : List.of(Web.text("titanium.benchmark.about"), Web.text("titanium.keys.apps.about"), Web.text("titanium.computer.row.about"))) {
         check("no Discord in: " + text.getString(), !text.getString().matches(".*(Discord|YouTube).*"));
      }
      Web.packed = true;
      rows();
      check("no text is missing " + Component.MISSING, Component.MISSING.isEmpty());
      System.out.println(wrong == 0 ? "ALL OK" : wrong + " WRONG");
   }

   static void run(String name) throws Exception {
      Computer.chosen = null;
      QualityOfLife.EXTRAS.set(true);
      Minecraft minecraft = Minecraft.getInstance();
      TitleScreen title = new TitleScreen();
      minecraft.gui.setScreen(title);
      SetupScreen.ask(minecraft);
      Screen setup = minecraft.gui.screen();
      check("the wizard opens by itself", setup instanceof SetupScreen);
      check("Esc does not skip it", !setup.shouldCloseOnEsc());
      save(name + "-1-start", setup);
      click("Next");
      check("no way on without a system", labels(setup).contains("macOS"));
      click("macOS");
      save(name + "-1-macos", setup);
      click("Linux");
      save(name + "-1-linux", setup);
      click("Windows");
      save(name + "-1-windows", setup);
      click("Next");
      check("nothing is stored before the end", Computer.chosen == null);
      save(name + "-2-on", setup);
      click("Only performance");
      save(name + "-2-off", setup);
      click("Back");
      check("back to the first page", labels(setup).contains("macOS"));
      click("Next");
      click("Next");
      save(name + "-3-off", setup);
      check("still nothing is stored", Computer.chosen == null && QualityOfLife.EXTRAS.on());
      click("Start playing");
      check("stored at the end", Computer.chosen == Computer.WINDOWS && !QualityOfLife.EXTRAS.on());
      check("back in the title screen", minecraft.gui.screen() == title);
      SetupScreen.ask(minecraft);
      check("it does not come twice", minecraft.gui.screen() == title);
      SetupScreen again = new SetupScreen(title);
      minecraft.gui.setScreen(again);
      check("Esc works from the settings", again.shouldCloseOnEsc());
      click("Next");
      click("Keep them on");
      click("Next");
      save(name + "-3-again", again);
      click("Done");
      check("switched on again", QualityOfLife.EXTRAS.on());
   }

   static void rows() throws Exception {
      Component about = Component.literal("about");
      boolean[] clicked = new boolean[1];
      for (boolean on : new boolean[] {true, false}) {
         QualityOfLife.EXTRAS.set(on);
         List<SettingRow> rows = List.of(
            new ToggleRow(Component.translatable("titanium.qol.extras"), about, Impact.NONE, false, QualityOfLife.EXTRAS::on, QualityOfLife.EXTRAS::set),
            new ActionRow(Component.translatable("titanium.setup"), about, Impact.NONE, Component.translatable("titanium.setup.again"), () -> true, () -> {}),
            new ActionRow(Component.translatable("titanium.displays.move"), about, Impact.NONE, Component.translatable("titanium.shaders.open"), () -> true, () -> clicked[0] = true).asTool(),
            new ToggleRow(Component.translatable("titanium.qol.zoom"), about, Impact.NONE, false, QualityOfLife.EXTRAS::on, value -> clicked[0] = true).asTool()
         );
         GuiGraphicsExtractor graphics = new GuiGraphicsExtractor();
         graphics.image = new BufferedImage(320, 100, BufferedImage.TYPE_INT_RGB);
         int y = 6;
         for (SettingRow row : rows) {
            row.setRectangle(300, SettingRow.HEIGHT, 10, y);
            row.extractRenderState(graphics);
            y += SettingRow.HEIGHT + 2;
         }
         write("rows-" + (on ? "on" : "off"), graphics.image);
         check("the switch itself always works", rows.get(0).isActive() && rows.get(1).isActive());
         check("tools follow the switch", rows.get(2).isActive() == on && rows.get(3).isActive() == on);
      }
   }

   static List<String> labels(Screen screen) {
      return screen.widgets.stream().map(widget -> widget.getMessage().getString()).toList();
   }

   static void click(String label) {
      for (AbstractWidget widget : List.copyOf(Minecraft.getInstance().gui.screen().widgets)) {
         if (widget.getMessage().getString().equals(label)) {
            if (widget.isActive()) {
               widget.onClick(new MouseButtonEvent(widget.getX() + 2, widget.getY() + 2), false);
            }
            return;
         }
      }
      check("there is a button " + label, false);
   }

   static void save(String name, Screen screen) throws Exception {
      GuiGraphicsExtractor graphics = new GuiGraphicsExtractor();
      graphics.image = new BufferedImage(Screen.wide, Screen.high, BufferedImage.TYPE_INT_RGB);
      graphics.fill(0, 0, Screen.wide, Screen.high, 0xFF5B7F9C);
      screen.extractBackground(graphics);
      screen.extractRenderState(graphics);
      for (AbstractWidget widget : screen.widgets) {
         check(name + ": " + widget.getMessage().getString() + " is on the screen", widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= Screen.wide && widget.getBottom() <= Screen.high);
      }
      write(name, graphics.image);
   }

   static void write(String name, BufferedImage small) throws Exception {
      BufferedImage image = new BufferedImage(small.getWidth() * 2, small.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
      Graphics2D painter = image.createGraphics();
      painter.drawImage(small, 0, 0, image.getWidth(), image.getHeight(), null);
      ImageIO.write(image, "png", out.resolve(name + ".png").toFile());
   }

   static void check(String what, boolean good) {
      if (!good) {
         wrong++;
         System.out.println("WRONG " + what);
      }
   }
}
