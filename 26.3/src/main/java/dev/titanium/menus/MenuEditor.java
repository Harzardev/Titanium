package dev.titanium.menus;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.apps.Apps;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.ui.Theme;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class MenuEditor {
   private static final int WIDTH = 152;
   private static final int PAD = 6;
   private static final int INNER = WIDTH - PAD * 2;
   private static final int CHIP = 13;
   private static final int HEAD = 15;
   private static final int BEFORE_WIDTH = 42;
   private static final int HANDLE = 6;
   private static final int GRAB = 3;
   private static final int SMALL = 16;
   private static final int LEFT = 1;
   private static final int RIGHT = 2;
   private static final int TOP = 4;
   private static final int BOTTOM = 8;
   private static final int ICON = 14;
   private static final int SNAP = 4;
   private static final int LONGEST_HISTORY = 80;
   private static final int NEEDED = 300;
   private static final int OUTLINE = 0x70FFFFFF;
   private static final int CHOSEN = 0xFF5CB8FF;
   private static final int BAND = 0x305CB8FF;
   private static final int TAG = 0xE010141A;
   private static final int VEIL = 0xA0101318;
   private static final int START = 0xFF5A6474;
   private static final int[] SWATCHES = {
      0xFFFFFFFF, 0xFF9AA3B0, 0xFF3B424E, 0xFF0E1116, 0xFFD9483B, 0xFFE88A3A, 0xFFEFC94C, 0xFF5BB35B, 0xFF2FA7A0, 0xFF3F86E0, 0xFF7D5BD9, 0xFFE070B0
   };
   public static KeyMapping key;
   private static final ColorPicker PICKER = new ColorPicker();
   private static final Deque<String> BEFORE = new ArrayDeque<>();
   private static final Deque<String> AFTER = new ArrayDeque<>();
   private static final List<Zone> ZONES = new ArrayList<>();
   private static final Set<String> PICKED = new LinkedHashSet<>();
   private static final Map<String, int[]> STARTS = new HashMap<>();
   private static final List<Integer> USED = new ArrayList<>();
   private static Screen open;
   private static Scope scope = Scope.ITEM;
   private static Part part = Part.FILL;
   private static boolean second;
   private static String chosen;
   private static Move move = Move.NONE;
   private static Zone held;
   private static String snapshot;
   private static boolean started;
   private static boolean comparing;
   private static boolean adding;
   private static String alone;
   private static int sides;
   private static Style.Spot copied;
   private static String copiedCode;
   private static Component hint;
   private static double pressX;
   private static double pressY;
   private static int firstX;
   private static int firstY;
   private static int panelX = Integer.MIN_VALUE;
   private static int panelY;
   private static int panelHeight = 200;
   private static int guideX = Integer.MIN_VALUE;
   private static int guideY = Integer.MIN_VALUE;
   private static String typed;
   private static Component notice;
   private static int cursor;
   private static int pointerX;
   private static int pointerY;
   private static float panelScale = 1.0F;
   private static int panelPointerX;
   private static int panelPointerY;

   private enum Scope {
      ITEM,
      MENU,
      ALL
   }

   private enum Part {
      FILL,
      TEXT,
      BACK,
      WINDOW
   }

   private enum Move {
      NONE,
      ITEM,
      STRETCH,
      BAND,
      PANEL
   }

   private enum Tool {
      ACROSS(1),
      DOWN(1),
      LEFT(2),
      TOP(2),
      SIZE(2),
      GAPS(3);

      private final int needs;

      Tool(int needs) {
         this.needs = needs;
      }

      private Component title() {
         return Component.translatable("titanium.menus.tool." + this.name().toLowerCase(Locale.ROOT));
      }
   }

   private interface Grip {
      void at(double x, double y, boolean first);
   }

   private record Zone(int left, int top, int right, int bottom, Grip grip) {
      boolean contains(double x, double y) {
         return x >= this.left && x < this.right && y >= this.top && y < this.bottom;
      }
   }

   private MenuEditor() {
   }

   public static boolean isOpen() {
      if (open == null) {
         return false;
      }
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.gui.screen() != open) {
         leave();
         return false;
      }
      return minecraft.gui.overlay() == null;
   }

   static boolean isComparing() {
      return comparing && open != null;
   }

   public static boolean canOpen(Screen screen) {
      return QualityOfLife.EXTRAS.on() && screen != null && !Menus.isOurs(screen) && !(screen instanceof KeyBindsScreen binds && binds.selectedKey != null)
         && !(screen.getFocused() instanceof EditBox);
   }

   public static void start() {
      if (!QualityOfLife.EXTRAS.on()) {
         return;
      }
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.gui.setScreen(minecraft.level == null ? new TitleScreen() : new PauseScreen(true));
      open(minecraft.gui.screen());
   }

   public static void toggle(Screen screen) {
      if (isOpen()) {
         close();
      } else {
         open(screen);
      }
   }

   private static void open(Screen screen) {
      if (!canOpen(screen)) {
         return;
      }
      QualityOfLife.MENUS.set(true);
      open = screen;
      screen.clearFocus();
      BEFORE.clear();
      AFTER.clear();
      clear();
      comparing = false;
      Menus.colors(USED, SWATCHES, SWATCHES.length);
      typed = null;
      notice = null;
      scope = Scope.ITEM;
      part = Part.FILL;
      move = Move.NONE;
      held = null;
      Apps.click();
   }

   public static void close() {
      leave();
      Apps.click();
   }

   private static void leave() {
      comparing = false;
      finish();
      open = null;
      ZONES.clear();
      Menus.save();
   }

   private static Item chosenItem() {
      for (Item item : Menus.items()) {
         if (item.id.equals(chosen)) {
            return item;
         }
      }
      return null;
   }

   private static List<Item> picked() {
      List<Item> found = new ArrayList<>();
      for (Item item : Menus.items()) {
         if (PICKED.contains(item.id)) {
            found.add(item);
         }
      }
      return found;
   }

   private static void clear() {
      PICKED.clear();
      chosen = null;
   }

   private static void toggle(Item item) {
      if (item.isWindow() || PICKED.contains(Menus.WINDOW)) {
         choose(item);
      } else if (PICKED.remove(item.id)) {
         chosen = null;
         PICKED.forEach(id -> chosen = id);
      } else {
         PICKED.add(item.id);
         focus(item);
      }
   }

   private static void remember() {
      STARTS.clear();
      for (Item item : picked()) {
         STARTS.put(item.id, new int[] {item.x, item.y, item.width, item.height});
      }
   }

   private static Item at(double x, double y) {
      List<Item> items = Menus.items();
      for (int i = items.size() - 1; i >= 0; i--) {
         if (!items.get(i).isWindow() && Menus.isShown(items.get(i)) && items.get(i).contains(x, y)) {
            return items.get(i);
         }
      }
      for (Item item : items) {
         if (item.isWindow() && item.contains(x, y)) {
            return item;
         }
      }
      return null;
   }

   private static void begin() {
      finish();
      snapshot = Menus.snapshot();
   }

   private static void finish() {
      if (snapshot != null) {
         if (!snapshot.equals(Menus.snapshot())) {
            BEFORE.push(snapshot);
            AFTER.clear();
            while (BEFORE.size() > LONGEST_HISTORY) {
               BEFORE.removeLast();
            }
            Menus.save();
            Menus.colors(USED, SWATCHES, SWATCHES.length);
         }
         snapshot = null;
      }
   }

   private static void change(Runnable action) {
      begin();
      action.run();
      finish();
   }

   private static void travel(Deque<String> from, Deque<String> to) {
      finish();
      if (!from.isEmpty()) {
         to.push(Menus.snapshot());
         Menus.restoreFrom(from.pop());
         Menus.save();
         Menus.colors(USED, SWATCHES, SWATCHES.length);
         if (Containers.is(open)) {
            open.init(open.width, open.height);
         }
      }
   }

   public static void press(double x, double y, int button) {
      typed = null;
      double panelAtX = x / panelScale, panelAtY = y / panelScale;
      for (int i = ZONES.size() - 1; i >= 0; i--) {
         Zone zone = ZONES.get(i);
         if (zone.contains(panelAtX, panelAtY)) {
            begin();
            held = zone;
            zone.grip.at(panelAtX, panelAtY, true);
            return;
         }
      }
      if (comparing) {
         return;
      }
      notice = null;
      pressX = x;
      pressY = y;
      started = false;
      alone = null;
      adding = false;
      if (isOnPanel(x, y)) {
         move = Move.PANEL;
         firstX = panelX;
         firstY = panelY;
         return;
      }
      Item last = PICKED.size() == 1 ? chosenItem() : null;
      int grabbed = last == null || button != InputConstants.MOUSE_BUTTON_LEFT ? 0 : sidesAt(last, x, y);
      if (grabbed != 0) {
         begin();
         remember();
         move = Move.STRETCH;
         sides = grabbed;
         return;
      }
      Item item = at(x, y);
      adding = Minecraft.getInstance().hasControlDown() || Minecraft.getInstance().hasShiftDown();
      if (item == null) {
         if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            move = Move.BAND;
         } else {
            background();
         }
         return;
      }
      if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
         if (!PICKED.contains(item.id)) {
            choose(item);
         }
         focus(item);
         change(MenuEditor::hide);
         return;
      }
      if (adding) {
         toggle(item);
         if (!PICKED.contains(item.id)) {
            return;
         }
      } else if (PICKED.size() > 1 && PICKED.contains(item.id)) {
         alone = item.id;
         focus(item);
      } else {
         choose(item);
      }
      begin();
      remember();
      move = Move.ITEM;
   }

   private static void background() {
      clear();
      scope = scope == Scope.ALL ? Scope.ALL : Scope.MENU;
      part = Part.BACK;
   }

   private static void pickBand() {
      if (!adding) {
         clear();
      }
      double left = Math.min(pressX, pointerX), right = Math.max(pressX, pointerX), top = Math.min(pressY, pointerY), bottom = Math.max(pressY, pointerY);
      PICKED.remove(Menus.WINDOW);
      for (Item item : Menus.items()) {
         if (!item.isWindow() && Menus.isShown(item) && item.x < right && item.x + item.width > left && item.y < bottom && item.y + item.height > top) {
            PICKED.add(item.id);
            focus(item);
         }
      }
   }

   public static void scroll(double x, double y, double amount) {
      if (move == Move.NONE && held == null && !isOnPanel(x, y)) {
         Menus.scroll(x, y, amount);
      }
   }

   private static void choose(Item item) {
      PICKED.clear();
      PICKED.add(item.id);
      focus(item);
   }

   private static void focus(Item item) {
      chosen = item.id;
      scope = Scope.ITEM;
      if (part == Part.BACK || part == Part.WINDOW || !item.canColor()) {
         part = item.canColor() ? Part.FILL : Part.TEXT;
      }
   }

   public static void release() {
      comparing = false;
      if (move == Move.ITEM && started && Menus.WINDOW.equals(chosen)) {
         open.init(open.width, open.height);
      }
      if (move == Move.ITEM && !started && alone != null) {
         PICKED.removeIf(id -> !id.equals(alone));
      }
      if (move == Move.BAND) {
         if (started) {
            pickBand();
         } else if (!adding) {
            background();
         }
      }
      held = null;
      move = Move.NONE;
      guideX = Integer.MIN_VALUE;
      guideY = Integer.MIN_VALUE;
      finish();
   }

   private static boolean isOnPanel(double screenX, double screenY) {
      double x = screenX / panelScale, y = screenY / panelScale;
      return x >= panelX && x < panelX + WIDTH && y >= panelY && y < panelY + panelHeight;
   }

   private static int sidesAt(Item item, double x, double y) {
      int left = item.x, top = item.y, right = left + item.width, bottom = top + item.height;
      if (!item.canStretch() || x < left - GRAB || x >= right + GRAB || y < top - GRAB || y >= bottom + GRAB) {
         return 0;
      }
      if (x >= right - HANDLE && y >= bottom - HANDLE) {
         return RIGHT | BOTTOM;
      }
      if (item.id.equals(Menus.LOGO) || item.width < SMALL || item.height < SMALL) {
         return 0;
      }
      int across = x < left + GRAB ? LEFT : x >= right - GRAB ? RIGHT : 0, down = y < top + GRAB ? TOP : y >= bottom - GRAB ? BOTTOM : 0;
      return across | down;
   }

   public static void follow(int x, int y) {
      pointerX = x;
      pointerY = y;
      if (held != null) {
         held.grip.at(x / panelScale, y / panelScale, false);
         return;
      }
      if (move == Move.NONE) {
         return;
      }
      int byX = (int) Math.round(x - pressX), byY = (int) Math.round(y - pressY);
      if (!started && Math.abs(byX) + Math.abs(byY) < 3) {
         return;
      }
      started = true;
      if (move == Move.PANEL) {
         panelX = firstX + Math.round(byX / panelScale);
         panelY = firstY + Math.round(byY / panelScale);
         return;
      }
      Item item = chosenItem();
      int[] first = item == null ? null : STARTS.get(item.id);
      if (first == null || move == Move.BAND) {
         return;
      }
      guideX = Integer.MIN_VALUE;
      guideY = Integer.MIN_VALUE;
      boolean free = Minecraft.getInstance().hasShiftDown();
      if (move == Move.ITEM) {
         drag(item, first, byX, byY, free);
      } else {
         stretch(item, first, byX, byY, free);
      }
   }

   private static void drag(Item item, int[] first, int byX, int byY, boolean free) {
      int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
      for (int[] start : STARTS.values()) {
         left = Math.min(left, start[0]);
         top = Math.min(top, start[1]);
         right = Math.max(right, start[0] + start[2]);
         bottom = Math.max(bottom, start[1] + start[3]);
      }
      int moveX = Math.clamp(byX, Math.min(0, -left), Math.max(0, open.width - right)), moveY = Math.clamp(byY, Math.min(0, -top), Math.max(0, open.height - bottom));
      if (!free) {
         int x = first[0] + moveX, y = first[1] + moveY;
         moveX += pull(item, true, x + first[2] / 2, x, x + first[2]);
         moveY += pull(item, false, y + first[3] / 2, y, y + first[3]);
      }
      for (Item moved : picked()) {
         int[] start = STARTS.get(moved.id);
         if (start != null) {
            moveTo(moved, start[0] + moveX, start[1] + moveY);
         }
      }
   }

   private static void stretch(Item item, int[] first, int byX, int byY, boolean free) {
      int left = first[0], top = first[1], right = left + first[2], bottom = top + first[3];
      if ((sides & LEFT) != 0) {
         left = Math.max(0, left + byX);
         left = Math.min(right - Item.SMALLEST, free ? left : left + pull(item, true, left));
      } else if ((sides & RIGHT) != 0) {
         right = Math.min(open.width, right + byX);
         right = Math.max(left + Item.SMALLEST, free ? right : right + pull(item, true, right));
      }
      if ((sides & TOP) != 0) {
         top = Math.max(0, top + byY);
         top = Math.min(bottom - Item.SMALLEST, free ? top : top + pull(item, false, top));
      } else if ((sides & BOTTOM) != 0) {
         bottom = Math.min(open.height, bottom + byY);
         bottom = Math.max(top + Item.SMALLEST, free ? bottom : bottom + pull(item, false, bottom));
      }
      resize(item, right - left, bottom - top);
      if ((sides & (LEFT | TOP)) != 0) {
         moveTo(item, left, top);
      }
   }

   private static void resize(Item item, int width, int height) {
      Style.Spot spot = Menus.spot(item.id, true);
      spot.width = width == item.baseWidth ? 0 : width;
      spot.height = height == item.baseHeight || item.widget == null ? 0 : height;
   }

   private static void moveTo(Item item, int x, int y) {
      Style.Spot spot = Menus.spot(item.id, true);
      boolean still = item.widget == null || item.row != null;
      int shiftX = still ? 0 : Menus.shiftX(open), shiftY = still ? 0 : Menus.shiftY(open);
      spot.x = x - item.baseX - shiftX;
      spot.y = y - item.baseY - shiftY;
   }

   private static int pull(Item moved, boolean across, int... marks) {
      List<Integer> lines = new ArrayList<>();
      lines.add((across ? open.width : open.height) / 2);
      for (Item item : Menus.items()) {
         if (!PICKED.contains(item.id) && Menus.isShown(item) && !(item.isWindow() && moved.widget == null)) {
            int left = across ? item.x : item.y, length = across ? item.width : item.height;
            lines.add(left);
            lines.add(left + length);
            lines.add(left + length / 2);
         }
      }
      int best = SNAP + 1, result = 0, guide = Integer.MIN_VALUE;
      for (int line : lines) {
         for (int mark : marks) {
            if (Math.abs(line - mark) < best) {
               best = Math.abs(line - mark);
               result = line - mark;
               guide = line;
            }
         }
      }
      if (across) {
         guideX = guide;
      } else {
         guideY = guide;
      }
      return result;
   }

   private static void hide() {
      Style.Spot first = chosen == null ? null : Menus.spot(chosen, false);
      boolean hidden = first == null || !first.hidden;
      for (Item item : picked()) {
         if (item.canHide()) {
            Menus.spot(item.id, true).hidden = hidden;
         }
      }
   }

   private static void reset() {
      Style own = Menus.own(true);
      PICKED.forEach(own.spots::remove);
   }

   private static void nudge(int x, int y) {
      change(() -> {
         for (Item item : picked()) {
            moveTo(item, Math.clamp(item.x + x, 0, Math.max(0, open.width - item.width)), Math.clamp(item.y + y, 0, Math.max(0, open.height - item.height)));
         }
      });
      Menus.place(open);
   }

   private static void use(Tool tool) {
      List<Item> items = picked();
      Item first = chosenItem();
      if (first == null || items.size() < tool.needs) {
         return;
      }
      int left = items.stream().mapToInt(item -> item.x).min().orElse(0), right = items.stream().mapToInt(item -> item.x + item.width).max().orElse(0);
      int top = items.stream().mapToInt(item -> item.y).min().orElse(0), bottom = items.stream().mapToInt(item -> item.y + item.height).max().orElse(0);
      int across = (open.width - right + left) / 2 - left, down = (open.height - bottom + top) / 2 - top;
      switch (tool) {
         case ACROSS -> items.forEach(item -> moveTo(item, item.x + across, item.y));
         case DOWN -> items.forEach(item -> moveTo(item, item.x, item.y + down));
         case LEFT -> items.forEach(item -> moveTo(item, first.x, item.y));
         case TOP -> items.forEach(item -> moveTo(item, item.x, first.y));
         case SIZE -> items.stream().filter(Item::canStretch).forEach(item -> resize(item, first.width, first.height));
         case GAPS -> spread(items, bottom - top >= right - left, bottom - top >= right - left ? top : left, bottom - top >= right - left ? bottom : right);
      }
      Menus.place(open);
   }

   private static void spread(List<Item> items, boolean down, int from, int to) {
      items.sort(Comparator.comparingInt(item -> down ? item.y : item.x));
      int filled = items.stream().mapToInt(item -> down ? item.height : item.width).sum(), passed = 0;
      double gap = (to - from - filled) / (double) (items.size() - 1);
      for (int i = 0; i < items.size(); i++) {
         Item item = items.get(i);
         int place = from + passed + (int) Math.round(gap * i);
         moveTo(item, down ? item.x : place, down ? place : item.y);
         passed += down ? item.height : item.width;
      }
   }

   private static void step(boolean back) {
      List<Item> items = Menus.items().stream().filter(Menus::isShown).toList();
      if (!items.isEmpty()) {
         int now = items.indexOf(chosenItem());
         choose(items.get(now < 0 ? 0 : Math.floorMod(now + (back ? -1 : 1), items.size())));
      }
   }

   private static void chooseAll() {
      clear();
      for (Item item : Menus.items()) {
         if (!item.isWindow() && Menus.isShown(item)) {
            PICKED.add(item.id);
            focus(item);
         }
      }
   }

   private static void copy() {
      Item item = chosenItem();
      if (item != null) {
         Style.Spot spot = Menus.spot(item.id, false);
         copied = new Style.Spot();
         copied.color = spot == null ? 0 : spot.color;
         copied.text = spot == null ? 0 : spot.text;
         copied.width = item.width;
         copied.height = item.height;
         copiedCode = String.format(Locale.ROOT, "#%06X", (part == Part.TEXT ? copied.text : copied.color) & 0xFFFFFF);
         Minecraft.getInstance().keyboardHandler.setClipboard(copiedCode);
         notice = Component.translatable("titanium.menus.copied");
      }
   }

   private static void paste() {
      String text = Minecraft.getInstance().keyboardHandler.getClipboard();
      if (copied == null || scope != Scope.ITEM || !text.equals(copiedCode)) {
         enter(text);
         return;
      }
      change(() -> {
         for (Item item : picked()) {
            Style.Spot spot = Menus.spot(item.id, true);
            spot.color = item.canColor() ? copied.color : spot.color;
            spot.text = item.canWrite() ? copied.text : spot.text;
            if (item.canStretch() && !item.id.equals(Menus.LOGO)) {
               resize(item, copied.width, copied.height);
            }
         }
      });
      notice = null;
   }

   public static boolean pressKey(KeyEvent event) {
      if (event.key() == InputConstants.KEY_ESCAPE) {
         if (typed != null) {
            typed = null;
         } else {
            close();
         }
         return true;
      }
      if (key.matches(event)) {
         close();
         return true;
      }
      if (event.key() >= InputConstants.KEY_F1 && event.key() <= InputConstants.KEY_F12) {
         return false;
      }
      if (typed != null) {
         if (event.key() == InputConstants.KEY_BACKSPACE && !typed.isEmpty()) {
            typed = typed.substring(0, typed.length() - 1);
         } else if (event.isConfirmation()) {
            enter(typed);
            typed = null;
         }
      }
      if (event.hasControlDown()) {
         if (event.key() == InputConstants.KEY_Z && !event.hasShiftDown()) {
            travel(BEFORE, AFTER);
         } else if (event.key() == InputConstants.KEY_Y || event.key() == InputConstants.KEY_Z) {
            travel(AFTER, BEFORE);
         } else if (event.isPaste()) {
            paste();
         } else if (event.isCopy()) {
            copy();
         } else if (event.isSelectAll()) {
            chooseAll();
         }
         return true;
      }
      if (typed == null && event.key() == InputConstants.KEY_TAB) {
         step(event.hasShiftDown());
      } else if (typed == null && chosenItem() != null) {
         int step = event.hasShiftDown() ? 10 : 1;
         switch (event.key()) {
            case InputConstants.KEY_LEFT -> nudge(-step, 0);
            case InputConstants.KEY_RIGHT -> nudge(step, 0);
            case InputConstants.KEY_UP -> nudge(0, -step);
            case InputConstants.KEY_DOWN -> nudge(0, step);
            case InputConstants.KEY_DELETE -> change(MenuEditor::hide);
            default -> {
            }
         }
      }
      return true;
   }

   public static void type(String text) {
      if (typed != null && text.length() == 1 && Character.digit(text.charAt(0), 16) >= 0 && typed.length() < 6) {
         typed += text.toUpperCase(Locale.ROOT);
         if (typed.length() == 6) {
            enter(typed);
            typed = null;
         }
      }
   }

   private static void enter(String text) {
      String digits = text.strip().replace("#", "");
      if (digits.length() == 3) {
         digits = "" + digits.charAt(0) + digits.charAt(0) + digits.charAt(1) + digits.charAt(1) + digits.charAt(2) + digits.charAt(2);
      }
      if (digits.length() == 6 && digits.chars().allMatch(letter -> Character.digit(letter, 16) >= 0) && hasPicker()) {
         int color = Integer.parseInt(digits, 16), alpha = canFade() ? color() & 0xFF000000 : 0xFF000000;
         change(() -> color((alpha == 0 ? 0xFF000000 : alpha) | color));
      }
   }

   public static void drop(List<?> files) {
      for (Object file : files) {
         try {
            Path path = file instanceof Path given ? given : Path.of(file.toString());
            if (Pictures.isPicture(path)) {
               picture(path);
               return;
            }
         } catch (InvalidPathException e) {
            continue;
         }
      }
      notice = Component.translatable("titanium.menus.picture.wrong");
   }

   private static void picture(Path path) {
      Pictures.add(path, name -> {
         if (name == null) {
            notice = Component.translatable("titanium.menus.picture.wrong");
         } else if (isOpen()) {
            if (scope == Scope.ITEM) {
               scope = Scope.MENU;
            }
            part = Part.BACK;
            notice = null;
            change(() -> usePicture(name));
         }
      });
   }

   private static void usePicture(String name) {
      Backdrop back = back(true);
      back.kind = Backdrop.Kind.PICTURE;
      back.picture = name;
   }

   private static Style style(boolean create) {
      return scope == Scope.ALL ? Menus.all() : Menus.own(create);
   }

   private static Backdrop back(boolean create) {
      Style style = style(create);
      if (style != null && style.back == null && create) {
         style.back = new Backdrop();
         Backdrop general = Menus.all().back;
         if (scope == Scope.MENU && general != null) {
            style.back.color = general.color;
            style.back.second = general.second;
            style.back.picture = general.picture;
         }
      }
      return style == null ? null : style.back;
   }

   private static int color() {
      if (scope == Scope.ITEM) {
         Style.Spot spot = chosen == null ? null : Menus.spot(chosen, false);
         return spot == null ? 0 : part == Part.TEXT ? spot.text : spot.color;
      }
      Style style = style(false);
      if (style == null) {
         return 0;
      }
      return switch (part) {
         case FILL -> style.buttons;
         case TEXT -> style.text;
         case WINDOW -> style.window;
         case BACK -> style.back == null ? 0 : second && style.back.kind == Backdrop.Kind.FADE ? style.back.second : style.back.color;
      };
   }

   private static void color(int color) {
      if (scope == Scope.ITEM) {
         for (Item item : picked()) {
            if (part == Part.TEXT && item.canWrite()) {
               Menus.spot(item.id, true).text = color;
            } else if (part != Part.TEXT && item.canColor()) {
               Menus.spot(item.id, true).color = item.isWindow() && color != 0 ? Colors.solid(color) : color;
            }
         }
         return;
      }
      if (part == Part.BACK) {
         Backdrop back = back(true);
         if (second && back.kind == Backdrop.Kind.FADE) {
            back.second = Colors.solid(color);
         } else {
            back.color = Colors.solid(color);
         }
         return;
      }
      Style style = style(true);
      switch (part) {
         case FILL -> style.buttons = color;
         case TEXT -> style.text = color;
         default -> style.window = color;
      }
   }

   private static boolean canFade() {
      return part == Part.FILL && !(scope == Scope.ITEM && Menus.WINDOW.equals(chosen));
   }

   private static boolean hasPicker() {
      if (scope == Scope.ITEM) {
         Item item = chosenItem();
         return item != null && (item.canColor() || item.canWrite());
      }
      if (part == Part.BACK) {
         Backdrop back = back(false);
         return back != null && (back.kind == Backdrop.Kind.COLOR || back.kind == Backdrop.Kind.FADE);
      }
      return true;
   }

   public static void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      Font font = Minecraft.getInstance().font;
      pointerX = mouseX;
      pointerY = mouseY;
      ZONES.clear();
      hint = null;
      graphics.nextStratum();
      extractItems(graphics, font);
      graphics.nextStratum();
      panelScale = panelScale();
      panelPointerX = (int) Math.floor(mouseX / panelScale);
      panelPointerY = (int) Math.floor(mouseY / panelScale);
      graphics.pose().pushMatrix();
      graphics.pose().scale(panelScale, panelScale);
      extractPanel(graphics, font);
      graphics.pose().popMatrix();
   }

   private static float panelScale() {
      var window = Minecraft.getInstance().getWindow();
      int scale = Math.max(1, (int) Math.round(window.getGuiScale()));
      return Math.clamp(window.getHeight() / NEEDED, 1, scale) / (float) scale;
   }

   private static void extractItems(GuiGraphicsExtractor graphics, Font font) {
      Item pointed = move != Move.NONE || held != null || isOnPanel(pointerX, pointerY) ? null : at(pointerX, pointerY);
      Item selected = PICKED.size() == 1 ? chosenItem() : null;
      int grip = selected == null ? 0 : move == Move.STRETCH ? sides : pointed == null && move != Move.NONE ? 0 : sidesAt(selected, pointerX, pointerY);
      for (Item item : Menus.items()) {
         if (!Menus.isShown(item)) {
            continue;
         }
         Style.Spot spot = Menus.spot(item.id, false);
         int left = item.x, top = item.y, right = item.x + item.width, bottom = item.y + item.height;
         if (spot != null && spot.hidden) {
            graphics.fill(left, top, right, bottom, VEIL);
            String text = Theme.fit(font, Component.translatable("titanium.menus.hidden").getString(), item.width - 2);
            graphics.text(font, text, left + (item.width - font.width(text)) / 2, top + (item.height - 8) / 2, Theme.MUTED, false);
         }
         if (PICKED.contains(item.id)) {
            graphics.outline(left - 1, top - 1, item.width + 2, item.height + 2, CHOSEN);
            if (item == selected && item.canStretch()) {
               handles(graphics, item);
            }
         } else {
            graphics.outline(left, top, item.width, item.height, item == pointed ? 0xFFFFFFFF : OUTLINE);
         }
      }
      if (move == Move.BAND && started) {
         int left = (int) Math.min(pressX, pointerX), top = (int) Math.min(pressY, pointerY), width = (int) Math.abs(pointerX - pressX), height = (int) Math.abs(pointerY - pressY);
         graphics.fill(left, top, left + width, top + height, BAND);
         graphics.outline(left, top, width, height, CHOSEN);
      }
      if (guideX != Integer.MIN_VALUE) {
         graphics.fill(guideX, 0, guideX + 1, open.height, CHOSEN);
      }
      if (guideY != Integer.MIN_VALUE) {
         graphics.fill(0, guideY, open.width, guideY + 1, CHOSEN);
      }
      Item moved = chosenItem();
      if (started && moved != null && move == Move.ITEM) {
         tag(graphics, font, moved.x + ", " + moved.y, moved);
      } else if (started && moved != null && move == Move.STRETCH) {
         tag(graphics, font, moved.width + " x " + moved.height, moved);
      } else if (pointed != null && !pointed.isWindow() && (pointed.widget == null || font.width(pointed.title) + 4 > pointed.width)) {
         tag(graphics, font, pointed.title.getString(), pointed);
      }
      if (grip != 0) {
         boolean across = (grip & (LEFT | RIGHT)) != 0, down = (grip & (TOP | BOTTOM)) != 0;
         graphics.requestCursor(across && down ? CursorTypes.RESIZE_ALL : across ? CursorTypes.RESIZE_EW : CursorTypes.RESIZE_NS);
      } else if (pointed != null) {
         graphics.requestCursor(CursorTypes.POINTING_HAND);
      }
   }

   private static void handles(GuiGraphicsExtractor graphics, Item item) {
      int left = item.x - 1, top = item.y - 1, right = item.x + item.width, bottom = item.y + item.height, middleX = item.x + item.width / 2, middleY = item.y + item.height / 2;
      if (!item.id.equals(Menus.LOGO) && item.width >= SMALL && item.height >= SMALL) {
         handle(graphics, left, top);
         handle(graphics, right, top);
         handle(graphics, left, bottom);
         if (item.width >= SMALL * 3) {
            handle(graphics, middleX, top);
            handle(graphics, middleX, bottom);
         }
         handle(graphics, left, middleY);
         handle(graphics, right, middleY);
      }
      handle(graphics, right, bottom);
   }

   private static void handle(GuiGraphicsExtractor graphics, int x, int y) {
      graphics.fill(x - 2, y - 2, x + 3, y + 3, CHOSEN);
      graphics.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFFFFFF);
   }

   private static void tag(GuiGraphicsExtractor graphics, Font font, String text, Item item) {
      int width = font.width(text) + 8, left = Math.clamp(item.x + (item.width - width) / 2, 0, Math.max(0, open.width - width)), top = item.y >= 18 ? item.y - 17 : Math.min(open.height - 13, item.y + item.height + 4);
      Theme.rounded(graphics, left, top, left + width, top + 13, TAG);
      graphics.text(font, text, left + 4, top + 3, Theme.TEXT, false);
   }

   private static void extractPanel(GuiGraphicsExtractor graphics, Font font) {
      int width = Math.round(open.width / panelScale), height = Math.round(open.height / panelScale);
      if (panelX == Integer.MIN_VALUE) {
         panelX = width - WIDTH - 5;
         panelY = Math.max(4, (height - panelHeight) / 2);
      }
      panelX = Math.clamp(panelX, 2, Math.max(2, width - WIDTH - 2));
      panelY = Math.clamp(panelY, 2, Math.max(2, height - panelHeight - 2));
      Theme.panel(graphics, panelX, panelY, panelX + WIDTH, panelY + panelHeight);
      int compare = panelX + WIDTH - PAD - 14 - BEFORE_WIDTH;
      graphics.text(font, Theme.fit(font, Component.translatable("titanium.menus.title").getString(), compare - panelX - PAD - 4), panelX + PAD, panelY + 5, Theme.TEXT, false);
      for (int i = 0; i < 3; i++) {
         graphics.fill(panelX + WIDTH - PAD - 10, panelY + 5 + i * 3, panelX + WIDTH - PAD, panelY + 6 + i * 3, Theme.FAINT);
      }
      paint(graphics, font, chip("titanium.menus.compare", comparing, () -> comparing = true), compare, compare + BEFORE_WIDTH, panelY + 2);
      cursor = panelY + HEAD + 2;
      if (comparing) {
         words(graphics, font, Component.translatable("titanium.menus.compare.help"));
         panelHeight = cursor + 3 - panelY;
         return;
      }
      row(
         graphics, font, chip("titanium.menus.scope.item", scope == Scope.ITEM, () -> scope(Scope.ITEM)), chip("titanium.menus.scope.menu", scope == Scope.MENU, () -> scope(Scope.MENU)),
         chip("titanium.menus.scope.all", scope == Scope.ALL, () -> scope(Scope.ALL))
      );
      cursor += 2;
      Item item = scope == Scope.ITEM ? chosenItem() : null;
      if (scope == Scope.ITEM && item == null) {
         words(graphics, font, Component.translatable("titanium.menus.help"));
      } else {
         extractParts(graphics, font, item);
      }
      if (notice != null) {
         words(graphics, font, notice);
      }
      cursor += 2;
      row(
         graphics, font, chip("titanium.menus.undo", false, () -> travel(BEFORE, AFTER)).when(!BEFORE.isEmpty()), chip("titanium.menus.redo", false, () -> travel(AFTER, BEFORE)).when(!AFTER.isEmpty()),
         new Chip(CommonComponents.GUI_DONE, false, MenuEditor::close)
      );
      panelHeight = cursor + 3 - panelY;
   }

   private static void scope(Scope next) {
      scope = next;
      notice = null;
      if (next == Scope.ITEM && (part == Part.BACK || part == Part.WINDOW)) {
         part = Part.FILL;
      }
      if (next == Scope.MENU && part == Part.WINDOW) {
         part = Part.BACK;
      }
   }

   private static void extractParts(GuiGraphicsExtractor graphics, Font font, Item item) {
      if (item != null) {
         int line = cursor;
         cursor += 12;
         extractTools(graphics);
         String name = hint != null ? hint.getString() : PICKED.size() > 1 ? Component.translatable("titanium.menus.several", PICKED.size()).getString() : item.title.getString();
         graphics.text(font, Theme.fit(font, name, INNER), panelX + PAD, line + 1, hint == null ? Theme.MUTED : Theme.TEXT, false);
         row(
            graphics, font, part("titanium.menus.part.fill", Part.FILL).when(item.canColor()), part("titanium.menus.part.text", Part.TEXT).when(item.canWrite())
         );
      } else if (scope == Scope.MENU) {
         row(graphics, font, part("titanium.menus.part.back", Part.BACK));
         row(graphics, font, part("titanium.menus.part.buttons", Part.FILL), part("titanium.menus.part.text", Part.TEXT));
      } else {
         row(graphics, font, part("titanium.menus.part.back", Part.BACK), part("titanium.menus.part.buttons", Part.FILL));
         row(graphics, font, part("titanium.menus.part.text", Part.TEXT), part("titanium.menus.part.window", Part.WINDOW));
      }
      if (part == Part.BACK && item == null) {
         extractBack(graphics, font);
      }
      if (hasPicker()) {
         extractPicker(graphics, font);
      }
      extractFooter(graphics, font, item);
   }

   private static void extractTools(GuiGraphicsExtractor graphics) {
      int step = (INNER + 2) / Tool.values().length, top = cursor;
      for (Tool tool : Tool.values()) {
         int left = panelX + PAD + tool.ordinal() * step, right = left + step - 2;
         boolean usable = PICKED.size() >= tool.needs && !PICKED.contains(Menus.WINDOW), hot = panelPointerX >= left && panelPointerX < right && panelPointerY >= top && panelPointerY < top + ICON;
         Theme.rounded(graphics, left, top, right, top + ICON, !usable ? Theme.ROW : hot ? Theme.FAINT : Theme.TRACK);
         icon(graphics, tool, left + (right - left - 11) / 2, top + 1, !usable ? Theme.FAINT : hot ? 0xFFFFFFFF : 0xFFC3CAD5);
         if (hot) {
            hint = tool.title();
         }
         if (usable) {
            ZONES.add(new Zone(left, top, right, top + ICON, (x, y, first) -> once(first, () -> use(tool))));
         }
      }
      cursor += ICON + 2;
   }

   private static void icon(GuiGraphicsExtractor graphics, Tool tool, int x, int y, int color) {
      switch (tool) {
         case ACROSS -> {
            graphics.fill(x + 5, y, x + 6, y + 12, CHOSEN);
            graphics.fill(x + 1, y + 2, x + 10, y + 5, color);
            graphics.fill(x + 3, y + 7, x + 8, y + 10, color);
         }
         case DOWN -> {
            graphics.fill(x, y + 5, x + 11, y + 6, CHOSEN);
            graphics.fill(x + 2, y + 1, x + 5, y + 10, color);
            graphics.fill(x + 7, y + 3, x + 10, y + 8, color);
         }
         case LEFT -> {
            graphics.fill(x, y, x + 1, y + 12, CHOSEN);
            graphics.fill(x + 2, y + 2, x + 11, y + 5, color);
            graphics.fill(x + 2, y + 7, x + 7, y + 10, color);
         }
         case TOP -> {
            graphics.fill(x, y, x + 11, y + 1, CHOSEN);
            graphics.fill(x + 2, y + 2, x + 5, y + 11, color);
            graphics.fill(x + 7, y + 2, x + 10, y + 7, color);
         }
         case SIZE -> {
            graphics.outline(x, y + 2, 5, 8, color);
            graphics.outline(x + 6, y + 2, 5, 8, color);
         }
         case GAPS -> {
            graphics.fill(x + 1, y + 1, x + 10, y + 3, color);
            graphics.fill(x + 1, y + 5, x + 10, y + 7, color);
            graphics.fill(x + 1, y + 9, x + 10, y + 11, color);
         }
      }
   }

   private static void extractBack(GuiGraphicsExtractor graphics, Font font) {
      Backdrop back = back(false);
      boolean same = back == null;
      Backdrop.Kind kind = same ? null : back.kind;
      if (scope == Scope.MENU) {
         row(graphics, font, chip("titanium.menus.back.same", same, () -> Menus.own(true).back = null), kind(Backdrop.Kind.ORIGINAL, kind));
      } else {
         row(graphics, font, chip("titanium.menus.back.original", same || kind == Backdrop.Kind.ORIGINAL, () -> Menus.all().back = null));
      }
      row(graphics, font, kind(Backdrop.Kind.COLOR, kind), kind(Backdrop.Kind.FADE, kind), kind(Backdrop.Kind.PICTURE, kind));
      if (back == null || kind == Backdrop.Kind.ORIGINAL) {
         return;
      }
      if (kind == Backdrop.Kind.FADE) {
         row(graphics, font, chip("titanium.menus.back.top", !second, () -> second = false), chip("titanium.menus.back.bottom", second, () -> second = true));
      }
      if (kind == Backdrop.Kind.PICTURE) {
         extractPicture(graphics, font, back);
      }
      boolean inWorld = Minecraft.getInstance().level != null;
      slider(graphics, font, "titanium.menus.strength", inWorld ? back.over : back.strength, value -> {
         if (inWorld) {
            back.over = value;
         } else {
            back.strength = value;
         }
      });
   }

   private static void extractPicture(GuiGraphicsExtractor graphics, Font font, Backdrop back) {
      row(graphics, font, chip("titanium.menus.picture.choose", false, MenuEditor::browse), chip("titanium.menus.picture.next", false, () -> nextPicture(back)));
      if (back.picture.isEmpty()) {
         words(graphics, font, Component.translatable("titanium.menus.picture.help"));
      } else {
         String name = Pictures.isBroken(back.picture) ? Component.translatable("titanium.menus.picture.wrong").getString() : back.picture;
         graphics.text(font, Theme.fit(font, name, INNER), panelX + PAD, cursor + 1, Theme.MUTED, false);
         cursor += 12;
      }
      slider(graphics, font, "titanium.menus.shade", back.shade, value -> back.shade = value);
      row(graphics, font, chip("titanium.menus.blur", back.blur, () -> back.blur = !back.blur));
   }

   private static void browse() {
      if (!FileChooser.open(Component.translatable("titanium.menus.picture.files").getString(), MenuEditor::picture, () -> notice = Component.translatable("titanium.menus.picture.help"))) {
         notice = Component.translatable("titanium.menus.picture.help");
      }
   }

   private static void nextPicture(Backdrop back) {
      List<String> names = Pictures.names();
      if (names.isEmpty()) {
         notice = Component.translatable("titanium.menus.picture.help");
      } else {
         notice = null;
         back.picture = names.get((names.indexOf(back.picture) + 1) % names.size());
      }
   }

   private static Chip kind(Backdrop.Kind kind, Backdrop.Kind now) {
      return chip("titanium.menus.back." + kind.name().toLowerCase(Locale.ROOT), kind == now, () -> back(true).kind = kind);
   }

   private static void extractPicker(GuiGraphicsExtractor graphics, Font font) {
      int color = color(), left = panelX + PAD, top = cursor + 1;
      boolean clear = canFade();
      PICKER.show(color == 0 ? START : color);
      PICKER.extract(graphics, left, top, clear);
      int bottom = top + ColorPicker.HEIGHT;
      ZONES.add(new Zone(left, top, ColorPicker.squareRight(left), bottom, (x, y, first) -> color(opaque(PICKER.pickSquare(x - left, y - top)))));
      int hues = ColorPicker.hueLeft(left);
      ZONES.add(new Zone(hues, top, hues + ColorPicker.strip(), bottom, (x, y, first) -> color(opaque(PICKER.pickHue(y - top)))));
      if (clear) {
         int alphas = ColorPicker.alphaLeft(left);
         ZONES.add(new Zone(alphas, top, alphas + ColorPicker.strip(), bottom, (x, y, first) -> color(PICKER.pickAlpha(y - top))));
      }
      cursor = bottom + 4;
      for (int i = 0; i < SWATCHES.length; i++) {
         swatch(graphics, i, SWATCHES[i]);
      }
      cursor += 12;
      for (int i = 0; i < USED.size(); i++) {
         swatch(graphics, i, USED.get(i));
      }
      cursor += USED.isEmpty() ? 1 : 13;
      int middle = left + INNER / 2 - 1, y = cursor;
      Theme.rounded(graphics, left, y, middle, y + CHIP, typed != null ? CHOSEN : Theme.TRACK);
      Theme.rounded(graphics, left + 1, y + 1, middle - 1, y + CHIP - 1, Theme.SIDEBAR);
      String code = typed != null ? typed + "_" : color == 0 ? "-" : String.format(Locale.ROOT, "%06X", color & 0xFFFFFF);
      graphics.text(font, "#" + code, left + 5, y + 3, color == 0 && typed == null ? Theme.FAINT : Theme.TEXT, false);
      ZONES.add(new Zone(left, y, middle, y + CHIP, (px, py, first) -> once(first, () -> typed = "")));
      if (part != Part.BACK) {
         paint(graphics, font, chip("titanium.menus.color.original", color == 0, () -> color(0)), middle + 2, left + INNER, y);
      }
      cursor += CHIP + 3;
   }

   private static void swatch(GuiGraphicsExtractor graphics, int index, int color) {
      int size = INNER / SWATCHES.length, x = panelX + PAD + index * size;
      boolean hot = panelPointerX >= x && panelPointerX < x + size && panelPointerY >= cursor && panelPointerY < cursor + 10;
      graphics.fill(x, cursor, x + size - 1, cursor + 10, hot ? 0xFFFFFFFF : Theme.LINE);
      graphics.fill(x + 1, cursor + 1, x + size - 2, cursor + 9, Colors.solid(color));
      ZONES.add(new Zone(x, cursor, x + size, cursor + 10, (px, py, first) -> once(first, () -> color(opaque(color)))));
   }

   private static int opaque(int color) {
      return canFade() ? color : Colors.solid(color);
   }

   private static void extractFooter(GuiGraphicsExtractor graphics, Font font, Item item) {
      if (item != null) {
         Style.Spot spot = Menus.spot(item.id, false);
         boolean hidden = spot != null && spot.hidden;
         row(
            graphics, font, chip(hidden ? "titanium.menus.show" : "titanium.menus.hide", hidden, MenuEditor::hide).when(item.canHide()),
            chip("titanium.menus.reset.item", false, MenuEditor::reset).when(isChanged())
         );
      } else if (scope == Scope.MENU) {
         Style own = Menus.own(false);
         row(graphics, font, chip("titanium.menus.everywhere", false, Menus::share).when(own != null && (own.buttons != 0 || own.text != 0 || own.back != null)));
         row(graphics, font, chip("titanium.menus.reset.menu", false, Menus::forgetOwn).when(own != null));
      } else {
         extractLooks(graphics, font);
      }
   }

   private static boolean isChanged() {
      for (String id : PICKED) {
         if (Menus.spot(id, false) != null) {
            return true;
         }
      }
      return false;
   }

   private static void extractLooks(GuiGraphicsExtractor graphics, Font font) {
      int left = panelX + PAD, size = INNER / (Looks.values().length + 1);
      Component text = Component.translatable("titanium.menus.looks");
      int top = cursor + 11;
      for (Looks look : Looks.values()) {
         int x = left + look.ordinal() * size;
         boolean hot = panelPointerX >= x && panelPointerX < x + size && panelPointerY >= top && panelPointerY < top + 14;
         graphics.fill(x, top, x + size - 2, top + 14, hot ? 0xFFFFFFFF : Theme.LINE);
         if (look.top == 0) {
            ColorPicker.checks(graphics, x + 1, top + 1, x + size - 3, top + 13);
         } else {
            graphics.fillGradient(x + 1, top + 1, x + size - 3, top + 13, look.top, look.bottom);
         }
         graphics.fill(x + 4, top + 5, x + size - 6, top + 9, look.buttons);
         ZONES.add(new Zone(x, top, x + size, top + 14, (px, py, first) -> once(first, look::use)));
         text = hot ? look.title() : text;
      }
      int x = left + Looks.values().length * size;
      boolean hot = panelPointerX >= x && panelPointerX < left + INNER && panelPointerY >= top && panelPointerY < top + 14;
      Theme.rounded(graphics, x, top, left + INNER, top + 14, hot ? Theme.FAINT : Theme.TRACK);
      graphics.text(font, "x", x + (left + INNER - x - 5) / 2, top + 3, Theme.TEXT, false);
      ZONES.add(new Zone(x, top, left + INNER, top + 14, (px, py, first) -> once(first, MenuEditor::originalLook)));
      graphics.text(font, hot ? Component.translatable("titanium.menus.back.original") : text, left, cursor + 1, Theme.MUTED, false);
      cursor = top + 17;
   }

   private static void originalLook() {
      Style all = Menus.all();
      all.buttons = 0;
      all.text = 0;
      all.window = 0;
      all.back = null;
   }

   private static final class Chip {
      private final Component text;
      private final boolean chosen;
      private final Runnable action;
      private boolean usable = true;

      private Chip(Component text, boolean chosen, Runnable action) {
         this.text = text;
         this.chosen = chosen;
         this.action = action;
      }

      private Chip when(boolean usable) {
         this.usable = usable;
         return this;
      }
   }

   private static Chip chip(String key, boolean chosen, Runnable action) {
      return new Chip(Component.translatable(key), chosen, action);
   }

   private static Chip part(String key, Part target) {
      return chip(key, part == target, () -> {
         part = target;
         typed = null;
      });
   }

   private static void once(boolean first, Runnable action) {
      if (first) {
         Apps.click();
         action.run();
      }
   }

   private static void row(GuiGraphicsExtractor graphics, Font font, Chip... chips) {
      int left = panelX + PAD;
      for (int i = 0; i < chips.length; i++) {
         paint(graphics, font, chips[i], left + i * (INNER + 2) / chips.length, left + (i + 1) * (INNER + 2) / chips.length - 2, cursor);
      }
      cursor += CHIP + 2;
   }

   private static void paint(GuiGraphicsExtractor graphics, Font font, Chip chip, int left, int right, int top) {
      boolean hot = chip.usable && panelPointerX >= left && panelPointerX < right && panelPointerY >= top && panelPointerY < top + CHIP;
      Theme.rounded(graphics, left, top, right, top + CHIP, !chip.usable ? Theme.ROW : hot ? Theme.FAINT : Theme.TRACK);
      if (chip.chosen) {
         Theme.accentBar(graphics, left + 1, top + CHIP - 2, right - 1, top + CHIP - 1, 0.0F, 0.6F);
      }
      String text = Theme.fit(font, chip.text.getString(), right - left - 4);
      graphics.text(font, text, left + (right - left - font.width(text)) / 2, top + 3, !chip.usable ? Theme.FAINT : chip.chosen || hot ? Theme.TEXT : 0xFFC3CAD5, false);
      if (chip.usable) {
         ZONES.add(new Zone(left, top, right, top + CHIP, (x, y, first) -> once(first, chip.action)));
      }
   }

   private interface Value {
      void set(int value);
   }

   private static void slider(GuiGraphicsExtractor graphics, Font font, String key, int value, Value target) {
      int left = panelX + PAD, right = left + INNER, top = cursor;
      String amount = value + "%";
      graphics.text(font, Component.translatable(key), left, top + 1, Theme.MUTED, false);
      graphics.text(font, amount, right - font.width(amount), top + 1, Theme.TEXT, false);
      int line = top + 13;
      graphics.fill(left, line, right, line + 2, Theme.TRACK);
      int knob = left + (INNER - 4) * value / 100;
      Theme.accentBar(graphics, left, line, knob, line + 2, 0.0F, value / 100.0F);
      graphics.fill(knob, line - 2, knob + 4, line + 4, Theme.KNOB);
      ZONES.add(new Zone(left, top + 9, right, line + 6, (x, y, first) -> target.set((int) Math.clamp(Math.round((x - left - 2) * 100.0 / (INNER - 4)), 0L, 100L))));
      cursor = line + 7;
   }

   private static void words(GuiGraphicsExtractor graphics, Font font, Component text) {
      for (FormattedCharSequence line : font.split(text, INNER)) {
         graphics.text(font, line, panelX + PAD, cursor + 1, Theme.MUTED, false);
         cursor += 10;
      }
      cursor += 2;
   }
}
