package dev.titanium.menus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.SharedConstants;

public final class Menus {
   static final String WINDOW = "titanium:window";
   static final String LOGO = "titanium:logo";
   static final String SPLASH = "titanium:splash";
   static final String VERSION = "titanium:version";
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("titanium-menus.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final AtomicReference<String> UNSAVED = new AtomicReference<>();
   private static final int LOGO_TOP = 30;
   private static final int LOGO_WIDTH = 256;
   private static final int LOGO_HEIGHT = 51;
   private static final int LOGO_PICTURE = 44;
   private static final float LARGE_ACROSS = 0.6F;
   private static final float LARGE_DOWN = 0.4F;
   private static final int LABEL = 0x404040;
   private static final float DARK = 0.35F;
   private static final Map<AbstractWidget, Item> PLACED = new IdentityHashMap<>();
   private static final List<Item> ITEMS = new ArrayList<>();
   private static final List<AbstractWidget> SEEN = new ArrayList<>();
   private static final Map<GuiEventListener, List<Item>> ROWS = new IdentityHashMap<>();
   private static List<AbstractWidget> inRows = List.of();
   private static int frame;
   private static Style.Look look = new Style.Look();
   private static Screen shown;
   private static Style own;
   private static boolean on;
   private static Item window;

   private Menus() {
   }

   public static void load() {
      if (!Files.exists(FILE)) {
         return;
      }
      try {
         restoreFrom(Files.readString(FILE));
      } catch (IOException | JsonParseException e) {
         TitaniumCore.LOGGER.warn("The menu looks cannot be read", e);
      }
   }

   static void save() {
      look.tidy();
      own = shown == null ? null : look.menus.get(id(shown));
      UNSAVED.set(GSON.toJson(look));
      Thread.ofVirtual().start(Menus::finish);
   }

   public static synchronized void finish() {
      String text = UNSAVED.getAndSet(null);
      if (text == null) {
         return;
      }
      try {
         Path next = FILE.resolveSibling(FILE.getFileName() + ".new");
         Files.writeString(next, text);
         Files.move(next, FILE, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The menu looks cannot be saved", e);
      }
   }

   static String snapshot() {
      return GSON.toJson(look);
   }

   static void restoreFrom(String text) {
      Style.Look read = GSON.fromJson(text, Style.Look.class);
      if (read != null) {
         read.tidy();
         look = read;
         own = shown == null ? null : look.menus.get(id(shown));
      }
   }

   static String id(Screen screen) {
      return screen.getClass().getName();
   }

   public static boolean isOurs(Screen screen) {
      return screen.getClass().getName().startsWith("dev.titanium.");
   }

   static Style all() {
      return look.all;
   }

   static Style own(boolean create) {
      if (own == null && create && shown != null) {
         own = new Style();
         look.menus.put(id(shown), own);
      }
      return own;
   }

   static void share() {
      if (own != null) {
         look.all.buttons = own.buttons != 0 ? own.buttons : look.all.buttons;
         look.all.text = own.text != 0 ? own.text : look.all.text;
         look.all.back = own.back != null ? own.back : look.all.back;
         own.buttons = 0;
         own.text = 0;
         own.back = null;
      }
   }

   static void colors(List<Integer> target, int[] known, int most) {
      target.clear();
      if (own != null) {
         colors(own, target, known);
      }
      colors(look.all, target, known);
      look.menus.values().forEach(style -> colors(style, target, known));
      while (target.size() > most) {
         target.removeLast();
      }
   }

   private static void colors(Style style, List<Integer> target, int[] known) {
      color(style.buttons, target, known);
      color(style.text, target, known);
      color(style.window, target, known);
      if (style.back != null && (style.back.kind == Backdrop.Kind.COLOR || style.back.kind == Backdrop.Kind.FADE)) {
         color(style.back.color, target, known);
         color(style.back.kind == Backdrop.Kind.FADE ? style.back.second : 0, target, known);
      }
      for (Style.Spot spot : style.spots.values()) {
         color(spot.color, target, known);
         color(spot.text, target, known);
      }
   }

   private static void color(int color, List<Integer> target, int[] known) {
      int solid = Colors.solid(color);
      if (color != 0 && !target.contains(solid) && Arrays.stream(known).noneMatch(other -> other == solid)) {
         target.add(solid);
      }
   }

   static void forgetOwn() {
      if (shown != null) {
         look.menus.remove(id(shown));
         own = null;
      }
   }

   public static void forgetAll() {
      look = new Style.Look();
      own = null;
      save();
   }

   static Style.Spot spot(String id, boolean create) {
      Style style = own(create);
      if (style == null) {
         return null;
      }
      return create ? style.spots.computeIfAbsent(id, key -> new Style.Spot()) : style.spots.get(id);
   }

   static List<Item> items() {
      return ITEMS;
   }

   public static void before(Screen screen) {
      if (shown != screen) {
         restore();
         shown = screen;
         own = look.menus.get(id(screen));
         Pictures.clean();
      }
      frame++;
      boolean editing = MenuEditor.isOpen();
      on = (QualityOfLife.MENUS.on() || editing) && !MenuEditor.isComparing();
      boolean moves = on && !isOurs(screen) && (own != null && !own.spots.isEmpty() || editing);
      if (!moves) {
         if (!ITEMS.isEmpty()) {
            restore();
         }
         return;
      }
      collect(screen);
      place(screen);
   }

   public static void restore() {
      ITEMS.forEach(Item::restore);
      ITEMS.clear();
      PLACED.clear();
      SEEN.clear();
      ROWS.clear();
      inRows = List.of();
      window = null;
      Containers.restore();
   }

   public static void beforeLayout(Screen screen) {
      if (shown == screen) {
         restore();
      }
   }

   static void place(Screen screen) {
      boolean editing = MenuEditor.isOpen();
      int shiftX = 0, shiftY = 0;
      if (window != null) {
         Containers.place(screen, window, spot(WINDOW, false));
         shiftX = window.x - window.baseX;
         shiftY = window.y - window.baseY;
      }
      for (Item item : ITEMS) {
         if (item != window && item.row == null) {
            item.place(spot(item.id, false), shiftX, shiftY, screen.width, screen.height, editing);
         }
      }
   }

   private static void collect(Screen screen) {
      List<AbstractWidget> widgets = Screens.getWidgets(screen);
      List<AbstractWidget> rows = widgetsInRows(widgets);
      if (!ITEMS.isEmpty() && isSame(widgets, SEEN) && isSame(rows, inRows)) {
         return;
      }
      Map<AbstractWidget, Item> before = new IdentityHashMap<>(PLACED);
      ITEMS.clear();
      PLACED.clear();
      SEEN.clear();
      SEEN.addAll(widgets);
      ROWS.clear();
      inRows = rows;
      if (Containers.is(screen)) {
         window = window == null ? new Item(WINDOW, screen.getTitle(), null) : window;
         ITEMS.add(window);
      }
      if (screen instanceof TitleScreen) {
         drawn(screen);
      }
      Map<String, Integer> names = new HashMap<>();
      for (AbstractWidget widget : SEEN) {
         Item old = before.remove(widget);
         if (widget instanceof AbstractContainerWidget || isLarge(widget, screen)) {
            continue;
         }
         String name = name(widget);
         int count = names.merge(name, 1, Integer::sum);
         Item item = old != null ? old : new Item(count == 1 ? name : name + "#" + count, title(widget), widget);
         ITEMS.add(item);
         PLACED.put(widget, item);
      }
      for (AbstractWidget widget : SEEN) {
         if (widget instanceof AbstractSelectionList<?> list) {
            collectRows(list, before, names);
         }
      }
      before.values().forEach(Item::restore);
   }

   private static List<AbstractWidget> widgetsInRows(List<AbstractWidget> widgets) {
      List<AbstractWidget> found = List.of();
      for (AbstractWidget widget : widgets) {
         if (widget instanceof AbstractSelectionList<?> list) {
            for (Object row : list.children()) {
               if (row instanceof ContainerEventHandler handler) {
                  for (GuiEventListener child : handler.children()) {
                     if (child instanceof AbstractWidget inside) {
                        found = found.isEmpty() ? new ArrayList<>() : found;
                        found.add(inside);
                     }
                  }
               }
            }
         }
      }
      return found;
   }

   private static void collectRows(AbstractSelectionList<?> list, Map<AbstractWidget, Item> before, Map<String, Integer> names) {
      boolean named = list instanceof OptionsList;
      int index = 0;
      for (GuiEventListener row : list.children()) {
         int column = 0;
         if (row instanceof ContainerEventHandler handler) {
            for (GuiEventListener child : handler.children()) {
               if (child instanceof AbstractWidget widget) {
                  String name = "row:" + (named ? name(widget) : row.getClass().getSimpleName() + "/" + index + "/" + column++);
                  int count = names.merge(name, 1, Integer::sum);
                  Item old = before.remove(widget);
                  Item item = old != null ? old : new Item(count == 1 ? name : name + "#" + count, title(widget), widget);
                  item.list = list;
                  item.row = row;
                  ITEMS.add(item);
                  PLACED.put(widget, item);
                  ROWS.computeIfAbsent(row, key -> new ArrayList<>()).add(item);
               }
            }
         }
         index++;
      }
   }

   public static void beforeRow(GuiEventListener row) {
      if (!ROWS.isEmpty()) {
         List<Item> items = ROWS.get(row);
         if (items != null) {
            items.forEach(Item::loosen);
         }
      }
   }

   public static void placeInRow(AbstractWidget widget) {
      if (!ROWS.isEmpty()) {
         Item item = PLACED.get(widget);
         if (item != null && item.row != null) {
            item.placeInRow(spot(item.id, false), MenuEditor.isOpen(), frame);
         }
      }
   }

   public static boolean reachesOut(GuiEventListener row) {
      List<Item> items = ROWS.isEmpty() || own == null ? null : ROWS.get(row);
      if (items != null) {
         for (Item item : items) {
            Style.Spot spot = own.spots.get(item.id);
            if (spot != null && (spot.y != 0 || spot.height != 0)) {
               return true;
            }
         }
      }
      return false;
   }

   public static GuiEventListener rowAt(AbstractSelectionList<?> list, double x, double y) {
      if (ROWS.isEmpty() || own == null || own.spots.isEmpty()) {
         return null;
      }
      for (Item item : ITEMS) {
         if (item.row != null && item.list == list && item.drawn >= frame - 1) {
            Style.Spot spot = own.spots.get(item.id);
            if (spot != null && !spot.hidden && item.contains(x, y)) {
               return item.row;
            }
         }
      }
      return null;
   }

   static boolean isShown(Item item) {
      int middle = item.y + item.height / 2;
      return item.row == null || item.drawn >= frame - 1 && middle >= item.list.getY() && middle < item.list.getBottom();
   }

   static void scroll(double x, double y, double amount) {
      for (AbstractWidget widget : SEEN) {
         if (widget instanceof AbstractSelectionList<?> list && list.isMouseOver(x, y)) {
            list.mouseScrolled(x, y, 0.0, amount);
            return;
         }
      }
   }

   private static void drawn(Screen screen) {
      var font = Minecraft.getInstance().font;
      ITEMS.add(Item.drawn(VERSION, Component.translatable("titanium.menus.item.version"), 2, screen.height - 11, font.width("Minecraft " + SharedConstants.getCurrentVersion().name() + I18n.get("menu.modded")) + 2, 10));
      ITEMS.add(Item.drawn(LOGO, Component.translatable("titanium.menus.item.logo"), screen.width / 2 - LOGO_WIDTH / 2, LOGO_TOP, LOGO_WIDTH, LOGO_HEIGHT));
      ITEMS.add(Item.drawn(SPLASH, Component.translatable("titanium.menus.item.splash"), screen.width / 2 + 83, 50, 80, 38));
   }

   private static boolean isSame(List<AbstractWidget> widgets, List<AbstractWidget> seen) {
      if (widgets.size() != seen.size()) {
         return false;
      }
      for (int i = 0; i < seen.size(); i++) {
         if (seen.get(i) != widgets.get(i)) {
            return false;
         }
      }
      return true;
   }

   private static boolean isLarge(AbstractWidget widget, Screen screen) {
      return widget.getWidth() > screen.width * LARGE_ACROSS && widget.getHeight() > screen.height * LARGE_DOWN;
   }

   private static String name(AbstractWidget widget) {
      String text = key(widget.getMessage());
      return text.isBlank() ? widget.getClass().getSimpleName() : text;
   }

   private static String key(Component text) {
      if (text.getContents() instanceof TranslatableContents contents) {
         Object[] arguments = contents.getArgs();
         boolean general = arguments.length > 0 && contents.getKey().startsWith("options.");
         return general && arguments[0] instanceof Component first ? contents.getKey() + "/" + key(first) : contents.getKey();
      }
      return text.getString();
   }

   private static Component title(AbstractWidget widget) {
      Component text = widget.getMessage();
      return text.getString().isBlank() ? Component.translatable("titanium.menus.item.button") : text;
   }

   private static boolean isStyled(AbstractWidget widget) {
      return on && widget != null;
   }

   private static Style.Spot spot(AbstractWidget widget) {
      Item item = PLACED.isEmpty() ? null : PLACED.get(widget);
      return item == null || own == null ? null : own.spots.get(item.id);
   }

   public static int color(AbstractWidget widget) {
      if (!isStyled(widget)) {
         return 0;
      }
      Style.Spot spot = spot(widget);
      if (spot != null && spot.color != 0) {
         return spot.color;
      }
      return own != null && own.buttons != 0 ? own.buttons : look.all.buttons;
   }

   private static int textColor(AbstractWidget widget) {
      Style.Spot spot = spot(widget);
      if (spot != null && spot.text != 0) {
         return spot.text;
      }
      return own != null && own.text != 0 ? own.text : look.all.text;
   }

   public static Component text(AbstractWidget widget, Component message) {
      if (!isStyled(widget)) {
         return message;
      }
      boolean button = widget instanceof AbstractButton || widget instanceof AbstractSliderButton;
      if (button && !widget.isActive()) {
         return message;
      }
      int color = textColor(widget);
      if (color == 0 && button) {
         int fill = color(widget);
         color = fill >>> 24 > 150 && Colors.brightness(fill) > 0.62F ? Colors.DARK_TEXT : 0;
      }
      if (color == 0) {
         return message;
      }
      int rgb = color & 0xFFFFFF;
      return message.copy().withStyle(style -> Colors.brightness(rgb) < DARK ? style.withColor(rgb).withoutShadow() : style.withColor(rgb));
   }

   public static void button(GuiGraphicsExtractor graphics, AbstractWidget widget, int color, boolean hot, float alpha) {
      int left = widget.getX(), top = widget.getY(), right = widget.getRight(), bottom = widget.getBottom();
      int fill = Colors.fade(!widget.isActive() ? Colors.fade(Colors.mix(color, color & 0xFF000000 | 0x3A3F48, 0.6F), 0.7F) : hot ? Colors.lighter(color, 0.16F) : color, alpha);
      int edge = Colors.fade(hot && widget.isActive() ? 0xFFFFFFFF : Colors.fade(Colors.darker(color, 0.55F), 1.0F), alpha);
      graphics.fill(left + 1, top, right - 1, top + 1, edge);
      graphics.fill(left + 1, bottom - 1, right - 1, bottom, edge);
      graphics.fill(left, top + 1, left + 1, bottom - 1, edge);
      graphics.fill(right - 1, top + 1, right, bottom - 1, edge);
      if (bottom - top > 6) {
         graphics.fill(left + 1, top + 1, right - 1, top + 2, Colors.lighter(fill, 0.22F));
         graphics.fill(left + 1, top + 2, right - 1, bottom - 2, fill);
         graphics.fill(left + 1, bottom - 2, right - 1, bottom - 1, Colors.darker(fill, 0.25F));
      } else {
         graphics.fill(left + 1, top + 1, right - 1, bottom - 1, fill);
      }
   }

   public static void slider(GuiGraphicsExtractor graphics, AbstractWidget widget, int color, double value, boolean hot, float alpha) {
      int left = widget.getX(), top = widget.getY(), right = widget.getRight(), bottom = widget.getBottom();
      button(graphics, widget, Colors.darker(color, 0.35F), false, alpha);
      int handle = left + (int) (value * (right - left - 8));
      graphics.fill(left + 1, top + 1, Math.max(left + 1, handle), bottom - 1, Colors.fade(Colors.fade(color, 0.45F), alpha));
      graphics.fill(handle, top, handle + 8, bottom, Colors.fade(hot ? 0xFFFFFFFF : Colors.darker(color, 0.55F) | 0xFF000000, alpha));
      graphics.fill(handle + 1, top + 1, handle + 7, bottom - 1, Colors.fade(Colors.lighter(color, hot ? 0.45F : 0.28F) | 0xFF000000, alpha));
   }

   public static Backdrop backdrop(Screen screen) {
      if (!on || screen != shown && shown != null && Minecraft.getInstance().gui.screen() != screen) {
         return null;
      }
      Backdrop back = own != null && own.back != null ? own.back : look.all.back;
      return back != null && back.isShown() ? back : null;
   }

   private static int windowColor() {
      if (window != null && own != null) {
         Style.Spot spot = own.spots.get(WINDOW);
         if (spot != null && spot.color != 0) {
            return spot.color;
         }
      }
      return look.all.window;
   }

   public static int tint(String texture, int color) {
      if (!on || !Containers.is(shown) || !texture.startsWith("textures/gui/container/")) {
         return color;
      }
      int tint = windowColor();
      return tint == 0 ? color : multiply(color, MenuLook.isActive() ? Colors.mix(tint, 0xFFFFFFFF, 0.55F) : tint);
   }

   private static int multiply(int color, int tint) {
      int result = 0;
      for (int shift = 0; shift < 32; shift += 8) {
         result |= (color >>> shift & 255) * (tint >>> shift & 255) / 255 << shift;
      }
      return result;
   }

   public static int label(int color) {
      if (!on || (color & 0xFFFFFF) != LABEL || !Containers.is(shown)) {
         return color;
      }
      Style.Spot spot = window == null || own == null ? null : own.spots.get(WINDOW);
      int text = spot != null && spot.text != 0 ? spot.text : 0;
      int tint = windowColor();
      if (text == 0 && tint != 0 && Colors.brightness(tint) < 0.55F) {
         text = Colors.LIGHT_TEXT;
      }
      return text == 0 ? color : color & 0xFF000000 | text & 0xFFFFFF;
   }

   public static int shiftX(Screen screen) {
      Style.Spot spot = on && screen == shown ? spot(WINDOW, false) : null;
      return spot == null ? 0 : spot.x;
   }

   public static int shiftY(Screen screen) {
      Style.Spot spot = on && screen == shown ? spot(WINDOW, false) : null;
      return spot == null ? 0 : spot.y;
   }

   public static float[] logo(Screen screen) {
      Style style = QualityOfLife.MENUS.on() ? look.menus.get(id(screen)) : null;
      Style.Spot spot = style == null ? null : style.spots.get(LOGO);
      Item item = Item.drawn(LOGO, Component.empty(), screen.width / 2 - LOGO_WIDTH / 2, LOGO_TOP, LOGO_WIDTH, LOGO_HEIGHT);
      item.place(spot, 0, 0, screen.width, screen.height, true);
      return spot != null && spot.hidden ? null : new float[] {item.x, item.y, item.width, LOGO_PICTURE * item.width / (float) LOGO_WIDTH};
   }

   public static boolean pushDrawn(GuiGraphicsExtractor graphics, String id) {
      if (!on || !(shown instanceof TitleScreen)) {
         return true;
      }
      Style.Spot spot = spot(id, false);
      if (spot == null) {
         return true;
      }
      if (spot.hidden && !MenuEditor.isOpen()) {
         return false;
      }
      for (Item item : ITEMS) {
         if (item.id.equals(id)) {
            float scale = item.width / (float) item.baseWidth;
            graphics.pose().translate(item.x, item.y);
            graphics.pose().scale(scale, scale);
            graphics.pose().translate(-item.baseX, -item.baseY);
         }
      }
      return true;
   }
}
