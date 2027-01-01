package dev.titanium.qol;

import dev.titanium.core.TitaniumCore;
import dev.titanium.far.FarDetail;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class QualityOfLife {
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("titanium-qol.properties");
   private static final Map<String, Setting<?>> ALL = new LinkedHashMap<>();
   private static boolean changed;

   public static final Toggle EXTRAS = new Toggle("extras", true);

   public static final Toggle ZOOM = new Toggle("zoom", true);
   public static final Amount ZOOM_AMOUNT = new Amount("zoom.amount", 40, 15, 200, Amount.Unit.TENTHS_OF_TIMES);
   public static final Choice<KeyStyle> ZOOM_KEY = new Choice<>("zoom.key", KeyStyle.HOLD);
   public static final Amount ZOOM_IN = new Amount("zoom.in", 5, 0, 30, Amount.Unit.TENTHS_OF_SECONDS);
   public static final Amount ZOOM_OUT = new Amount("zoom.out", 3, 0, 30, Amount.Unit.TENTHS_OF_SECONDS);
   public static final Choice<Motion> ZOOM_MOTION = new Choice<>("zoom.motion", Motion.QUICK_START);
   public static final Toggle ZOOM_SCROLL = new Toggle("zoom.scroll", true);
   public static final Toggle ZOOM_REMEMBER = new Toggle("zoom.remember", false);
   public static final Amount ZOOM_SENSITIVITY = new Amount("zoom.sensitivity", 100, 0, 100, Amount.Unit.PERCENT);
   public static final Toggle ZOOM_SMOOTH = new Toggle("zoom.smooth", false);
   public static final Toggle ZOOM_BOBBING = new Toggle("zoom.bobbing", true);
   public static final Toggle ZOOM_HAND = new Toggle("zoom.hand", true);
   public static final Toggle ZOOM_SPYGLASS = new Toggle("zoom.spyglass", false);
   public static final Amount CINEMA_AMOUNT = new Amount("cinema.amount", 40, 15, 200, Amount.Unit.TENTHS_OF_TIMES);
   public static final Amount CINEMA_IN = new Amount("cinema.in", 100, 0, 300, Amount.Unit.TENTHS_OF_SECONDS);
   public static final Toggle CINEMA_HIDE = new Toggle("cinema.hide", true);

   public static final Toggle BACKGROUND = new Toggle("displays.background", true);
   public static final Choice<TextColor> COLOR = new Choice<>("displays.color", TextColor.WHITE);
   public static final Choice<FpsStyle> FPS_STYLE = new Choice<>("fps.style", FpsStyle.SIMPLE);
   public static final Choice<ArmorNumbers> ARMOR_NUMBERS = new Choice<>("armor.numbers", ArmorNumbers.LEFT);
   public static final Toggle ARMOR_SIDEWAYS = new Toggle("armor.sideways", false);
   public static final Toggle ARMOR_HAND = new Toggle("armor.hand", true);
   public static final Toggle ARMOR_WARNING = new Toggle("armor.warning", true);
   public static final Toggle KEYS_MOUSE = new Toggle("keys.mouse", true);

   public static final Choice<CrosshairStyle> CROSSHAIR = new Choice<>("crosshair", CrosshairStyle.ORIGINAL);
   public static final Choice<TextColor> CROSSHAIR_COLOR = new Choice<>("crosshair.color", TextColor.GREEN);
   public static final Amount CROSSHAIR_SIZE = new Amount("crosshair.size", 9, 3, 25, Amount.Unit.PIXELS);
   public static final Amount FIRE = new Amount("fire", 100, 0, 100, Amount.Unit.PERCENT);
   public static final Amount SHIELD = new Amount("shield", 100, 0, 100, Amount.Unit.PERCENT);
   public static final Amount TOTEM = new Amount("totem", 100, 10, 100, Amount.Unit.PERCENT);

   public static final Toggle SKIN_LAYERS = new Toggle("skin.layers", true);
   public static final Amount SKIN_THICKNESS = new Amount("skin.thickness", 100, 50, 150, Amount.Unit.PERCENT);
   public static final Amount SKIN_DISTANCE = new Amount("skin.distance", 24, 4, 64, Amount.Unit.BLOCKS);

   public static final Amount FAR_DISTANCE = new Amount("far.distance", 32, 0, 64, Amount.Unit.CHUNKS);
   public static final Choice<FarDetail> FAR_DETAIL = new Choice<>("far.detail", FarDetail.BALANCED);

   public static final Toggle CONNECTED_GLASS = new Toggle("textures.glass", true);
   public static final Choice<GrassSides> GRASS_SIDES = new Choice<>("textures.grass", GrassSides.JOINED);
   public static final Amount COLOR_STRENGTH = new Amount("textures.colors", 60, 0, 100, Amount.Unit.PERCENT);

   public static final Amount RESOLUTION = new Amount("picture.resolution", 100, 50, 100, Amount.Unit.PERCENT);
   public static final Amount SHARPNESS = new Amount("picture.sharpness", 60, 0, 100, Amount.Unit.PERCENT);
   public static final Toggle SMART_LEAVES = new Toggle("picture.leaves", true);
   public static final Toggle DISTANCE_FOG = new Toggle("picture.fog", true);
   public static final Toggle SUN_AND_MOON = new Toggle("picture.sun", true);
   public static final Toggle STARS = new Toggle("picture.stars", true);
   public static final Toggle MOVING_WATER = new Toggle("moving.water", true);
   public static final Toggle MOVING_LAVA = new Toggle("moving.lava", true);
   public static final Toggle MOVING_FIRE = new Toggle("moving.fire", true);
   public static final Toggle MOVING_REST = new Toggle("moving.rest", true);
   public static final Toggle BLOCK_PARTICLES = new Toggle("picture.block_particles", true);
   public static final Amount CHEST_DISTANCE = new Amount("picture.chests", 64, 8, 64, Amount.Unit.BLOCKS);

   public static final Toggle INTRO = new Toggle("intro", true);
   public static final Toggle INTRO_SOUND = new Toggle("intro.sound", true);
   public static final Choice<IntroResolution> INTRO_RESOLUTION = new Choice<>("intro.resolution", IntroResolution.SCREEN);

   public static final Choice<Preview> ITEM_PREVIEW = new Choice<>("items.preview", Preview.SHIFT);
   public static final Toggle MAP_PREVIEW = new Toggle("items.maps", true);
   public static final Toggle RECIPES = new Toggle("items.recipes", true);
   public static final Toggle BACKUP_LEAVING = new Toggle("worlds.leaving", true);
   public static final Amount BACKUP_MINUTES = new Amount("worlds.minutes", 0, 0, 120, Amount.Unit.MINUTES);
   public static final Amount BACKUP_KEEP = new Amount("worlds.keep", 5, 1, 20, Amount.Unit.PIECES);
   public static final Toggle BUILDING = new Toggle("worlds.building", true);

   public static final Toggle MENUS = new Toggle("menus", true);

   public static final Toggle DISCORD = new Toggle("discord", false);
   public static final Toggle YOUTUBE = new Toggle("youtube", false);
   public static final Choice<DiscordHidden> DISCORD_HIDDEN = new Choice<>("discord.hidden", DiscordHidden.SLEEP);
   public static final Toggle DISCORD_BUTTON = new Toggle("discord.button", true);
   public static final Toggle DISCORD_VOICE = new Toggle("discord.voice", false);
   public static final Toggle DISCORD_SOUND = new Toggle("discord.sound", true);
   public static final Amount DISCORD_SEE_THROUGH = new Amount("discord.see_through", 0, 0, 70, Amount.Unit.PERCENT);
   public static final Amount DISCORD_ZOOM = new Amount("discord.zoom", 100, 50, 200, Amount.Unit.PERCENT);
   public static final Amount DISCORD_LEFT = new Amount("discord.left", 130, 0, 1000, Amount.Unit.PIECES);
   public static final Amount DISCORD_TOP = new Amount("discord.top", 80, 0, 1000, Amount.Unit.PIECES);
   public static final Amount DISCORD_WIDTH = new Amount("discord.width", 740, 200, 1000, Amount.Unit.PIECES);
   public static final Amount DISCORD_HEIGHT = new Amount("discord.height", 840, 200, 1000, Amount.Unit.PIECES);
   public static final Amount DISCORD_TAB = new Amount("discord.tab", 420, 0, 1000, Amount.Unit.PIECES);

   public static final Toggle OBS = new Toggle("obs", false);
   public static final Amount OBS_PORT = new Amount("obs.port", 4455, 1, 65535, Amount.Unit.PIECES);
   public static final Toggle OBS_START = new Toggle("obs.start", true);
   public static final Toggle OBS_DEATH = new Toggle("obs.death", false);

   static {
      for (Toggle toggle : List.of(ZOOM, SKIN_LAYERS, MAP_PREVIEW, RECIPES, BACKUP_LEAVING, BUILDING, MENUS, DISCORD, YOUTUBE, OBS)) {
         toggle.plain(false);
      }
      for (Amount amount : List.of(FIRE, SHIELD, TOTEM)) {
         amount.plain(100);
      }
      BACKUP_MINUTES.plain(0);
      CROSSHAIR.plain(CrosshairStyle.ORIGINAL);
      ITEM_PREVIEW.plain(Preview.OFF);
   }

   public enum Preview {
      OFF,
      SHIFT,
      ALWAYS
   }

   public enum DiscordHidden {
      READY,
      SLEEP,
      CLOSE
   }

   public enum IntroResolution {
      SCREEN(0),
      P1080(1080),
      P1200(1200),
      P1440(1440),
      UHD(2160);

      public final int lines;

      IntroResolution(int lines) {
         this.lines = lines;
      }
   }

   public enum GrassSides {
      ORIGINAL,
      JOINED,
      FULL
   }

   public enum KeyStyle {
      HOLD,
      PRESS
   }

   public enum Motion {
      QUICK_START,
      GENTLE,
      EVEN
   }

   public enum FpsStyle {
      SIMPLE,
      DETAILED,
      GRAPH
   }

   public enum ArmorNumbers {
      LEFT,
      PERCENT,
      LEFT_OF_ALL,
      NONE
   }

   public enum CrosshairStyle {
      ORIGINAL,
      DOT,
      CROSS,
      OPEN_CROSS,
      CIRCLE,
      CORNERS
   }

   private QualityOfLife() {
   }

   public static List<Setting<?>> settings(boolean video) {
      return ALL.values().stream().filter(setting -> isPortable(setting.key) && isVideo(setting.key) == video).toList();
   }

   private static boolean isPortable(String key) {
      return !key.equals("extras") && !key.startsWith("intro") && !key.startsWith("discord") && !key.equals("youtube") && !key.startsWith("obs") && !key.startsWith("worlds")
         && !key.startsWith("menus");
   }

   private static boolean isVideo(String key) {
      return key.startsWith("far.") || key.startsWith("textures.") || key.startsWith("picture.") || key.startsWith("moving.");
   }

   static void register(Setting<?> setting) {
      ALL.put(setting.key, setting);
   }

   static void touch() {
      changed = true;
   }

   public static void load() {
      if (!Files.exists(FILE)) {
         return;
      }
      Properties stored = new Properties();
      try (Reader reader = Files.newBufferedReader(FILE)) {
         stored.load(reader);
      } catch (IOException | IllegalArgumentException e) {
         TitaniumCore.LOGGER.warn("The quality of life settings cannot be read", e);
         return;
      }
      ALL.forEach((key, setting) -> {
         String text = stored.getProperty(key);
         if (text != null) {
            setting.load(text);
         }
      });
      if (stored.getProperty(YOUTUBE.key) == null) {
         YOUTUBE.set(DISCORD.on());
      }
   }

   public static void save() {
      if (!changed) {
         return;
      }
      changed = false;
      Properties stored = new Properties();
      ALL.forEach((key, setting) -> stored.setProperty(key, setting.save()));
      try (Writer writer = Files.newBufferedWriter(FILE)) {
         stored.store(writer, null);
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The quality of life settings cannot be saved", e);
      }
   }
}
