package dev.titanium.ui;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import dev.titanium.apps.web.Web;
import dev.titanium.apps.obs.Obs;
import dev.titanium.apps.Private;
import dev.titanium.bench.Benchmark;
import dev.titanium.computer.Computer;
import dev.titanium.core.config.Option;
import dev.titanium.intro.Intro;
import dev.titanium.menus.Looks;
import dev.titanium.menus.MenuEditor;
import dev.titanium.menus.Menus;
import dev.titanium.profiles.Profiles;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Setting;
import dev.titanium.qol.skin.SkinLayers;
import dev.titanium.qol.Toggles;
import dev.titanium.qol.Zoom;
import dev.titanium.setup.SetupScreen;
import dev.titanium.textures.BuiltInPack;
import dev.titanium.textures.TexturePack;
import dev.titanium.worlds.BackupsScreen;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

public final class SettingsScreen extends Screen {
   private static final int HEADER = 28;
   private static final int FOOTER = 26;
   private static final int DETAILS = 34;
   private static final int GAP = 2;
   private static final int MARGIN = 6;
   private static final int WIDEST_PANEL = 400;
   private static final int CARD_WIDTH = 118;
   private static final int CARD_HEIGHT = 58;
   private static final int GRAPH = 66;
   private static final long NOTICE_MILLIS = 4000L;
   private static final float SCROLL_STEP = 24.0F;
   private static final Map<Area, Page> LAST = new EnumMap<>(Map.of(Area.VIDEO, Page.OVERVIEW, Area.QUALITY_OF_LIFE, Page.SCREEN));
   private static boolean showOriginal;
   private final Screen parent;
   private final Options options;
   private int mipmaps;
   private int anisotropy;
   private TextureFilteringMethod filtering;
   private final List<SettingRow> rows = new ArrayList<>();
   private final List<TabButton> buttons = new ArrayList<>();
   private final ShaderPage shaders = new ShaderPage(this::refill);
   private final Area area;
   private final ProfileBar profiles;
   private TabButton editor;
   private Component notice;
   private long noticeSince;
   private boolean graph;
   private Page page;
   private float scroll;
   private float scrollTarget;
   private boolean scrolling;
   private long lastFrame;
   private int panelRight;
   private int sidebar;

   private enum Area {
      VIDEO,
      QUALITY_OF_LIFE
   }

   private enum Page {
      OVERVIEW(Area.VIDEO),
      DISPLAY(Area.VIDEO),
      QUALITY(Area.VIDEO),
      DETAILS(Area.VIDEO),
      TEXTURES(Area.VIDEO),
      SHADERS(Area.VIDEO),
      TITANIUM(Area.VIDEO),
      SCREEN(Area.QUALITY_OF_LIFE),
      ZOOM(Area.QUALITY_OF_LIFE),
      COMBAT(Area.QUALITY_OF_LIFE),
      SKINS(Area.QUALITY_OF_LIFE),
      MENUS(Area.QUALITY_OF_LIFE),
      ITEMS(Area.QUALITY_OF_LIFE),
      WORLDS(Area.QUALITY_OF_LIFE),
      APPS(Area.QUALITY_OF_LIFE);

      private final Area area;

      Page(Area area) {
         this.area = area;
      }

      Component title() {
         return Component.translatable("titanium.page." + this.name().toLowerCase(Locale.ROOT));
      }
   }

   private SettingsScreen(Screen parent, Area area) {
      super(Component.translatable(area == Area.VIDEO ? "titanium.settings" : "titanium.qol.title"));
      this.parent = parent;
      this.area = area;
      this.page = LAST.get(area);
      this.profiles = new ProfileBar(area == Area.VIDEO ? Profiles.VIDEO : Profiles.QUALITY_OF_LIFE, this::commit, this::refill, this::tell);
      this.options = Minecraft.getInstance().options;
      this.rememberTextures();
   }

   private void rememberTextures() {
      this.mipmaps = this.options.mipmapLevels().get();
      this.anisotropy = this.options.maxAnisotropyBit().get();
      this.filtering = this.options.textureFiltering().get();
   }

   public static Screen qualityOfLife(Screen parent) {
      return new SettingsScreen(parent, Area.QUALITY_OF_LIFE);
   }

   public static Screen replace(Screen screen) {
      if (screen == null || screen.getClass() != VideoSettingsScreen.class) {
         return screen;
      }
      if (showOriginal) {
         showOriginal = false;
         return screen;
      }
      return new SettingsScreen(((VideoSettingsScreen) screen).lastScreen, Area.VIDEO);
   }

   @Override
   protected void init() {
      this.panelRight = this.width < WIDEST_PANEL + CARD_WIDTH ? this.width : Math.max(WIDEST_PANEL, this.width * 3 / 5);
      this.sidebar = Math.clamp(this.panelRight / 5, 66, 96);
      this.buttons.clear();
      int y = HEADER + 6;
      for (Page target : Page.values()) {
         if (target.area != this.area) {
            continue;
         }
         TabButton tab = new TabButton(target.title(), false, () -> this.page == target, () -> this.open(target));
         tab.setRectangle(this.sidebar - 8, 18, 4, y);
         this.buttons.add(this.addRenderableWidget(tab));
         y += 20;
      }
      TabButton done = new TabButton(CommonComponents.GUI_DONE, true, () -> false, this::onClose);
      done.setRectangle(70, 18, this.panelRight - MARGIN - 70, this.height - FOOTER + 4);
      boolean video = this.area == Area.VIDEO;
      TabButton original = new TabButton(
         Component.translatable(video ? "titanium.original_menu" : "titanium.displays.move"), true, () -> false, video ? this::openOriginal : this::openEditor
      );
      original.setRectangle(96, 18, this.sidebar + MARGIN, this.height - FOOTER + 4);
      this.editor = video ? null : original;
      this.restEditor();
      this.fill();
      this.buttons.add(this.addRenderableWidget(original));
      this.buttons.add(this.addRenderableWidget(done));
      this.placeProfiles();
   }

   private void placeProfiles() {
      int left = 0;
      for (Page target : Page.values()) {
         if (target.area == this.area) {
            left = Math.max(left, this.font.width(target.title()));
         }
      }
      left += this.sidebar + MARGIN + 8;
      int right = this.panelRight - MARGIN;
      this.graph = true;
      if (this.isNarrow()) {
         int counter = this.font.width("9999 FPS") + 8;
         this.graph = right - counter - GRAPH - left >= ProfileBar.least();
         right -= this.graph ? counter + GRAPH : counter;
      }
      this.profiles.place(left, right, (HEADER - 17) / 2, this.width, this.height);
      for (TabButton button : this.profiles.buttons()) {
         this.buttons.add(this.addRenderableWidget(button));
      }
   }

   private boolean isNarrow() {
      return this.panelRight + CARD_WIDTH > this.width;
   }

   private void tell(Component text) {
      this.notice = text;
      this.noticeSince = Util.getMillis();
   }

   private void open(Page target) {
      this.commit();
      this.page = target;
      LAST.put(this.area, target);
      this.scroll = 0.0F;
      this.scrollTarget = 0.0F;
      this.fill();
   }

   private void openOriginal() {
      this.commit();
      showOriginal = true;
      this.minecraft.gui.setScreen(new VideoSettingsScreen(this.parent, this.minecraft, this.options));
   }

   private void openSetup() {
      this.commit();
      this.minecraft.gui.setScreen(new SetupScreen(this));
   }

   private void restEditor() {
      if (this.editor != null) {
         this.editor.active = QualityOfLife.EXTRAS.on();
      }
   }

   private void openEditor() {
      this.commit();
      this.minecraft.gui.setScreen(new DisplayEditor(this));
   }

   private void refill() {
      this.scrollTarget = 0.0F;
      this.scroll = 0.0F;
      this.fill();
   }

   private void fill() {
      this.rows.forEach(this::removeWidget);
      this.rows.clear();
      if (this.area == Area.QUALITY_OF_LIFE && (this.page == Page.SCREEN || !QualityOfLife.EXTRAS.on())) {
         this.rows.add(Rows.of(QualityOfLife.EXTRAS));
      }
      switch (this.page) {
         case OVERVIEW -> this.overview();
         case DISPLAY -> this.display();
         case QUALITY -> this.quality();
         case DETAILS -> this.details();
         case TEXTURES -> this.textures();
         case SHADERS -> this.shaders.fill(this.rows);
         case TITANIUM -> this.titanium();
         case SCREEN -> this.screen();
         case ZOOM -> this.zoom();
         case COMBAT -> this.combat();
         case SKINS -> this.skins();
         case MENUS -> this.menus();
         case ITEMS -> this.items();
         case WORLDS -> this.worlds();
         case APPS -> this.apps();
      }
      for (SettingRow row : this.rows) {
         row.setWidth(this.panelRight - this.sidebar - MARGIN * 2);
         row.setX(this.sidebar + MARGIN);
         this.addWidget(row);
      }
      this.place();
   }

   private void overview() {
      for (Preset preset : Preset.values()) {
         this.rows.add(
            new ActionRow(
               Component.translatable(preset.key()), Component.translatable(preset.key() + ".about"), Impact.NONE, Component.translatable("titanium.apply"),
               () -> true, () -> preset.apply(this.options)
            )
         );
      }
      this.rows.add(
         new ActionRow(
            Component.translatable("titanium.benchmark"), Web.text("titanium.benchmark.about"), Impact.NONE,
            Component.translatable("titanium.benchmark.start"), () -> this.minecraft.level != null && !Benchmark.isActive(), this::startBenchmark
         )
      );
      this.rows.add(Rows.steps(QualityOfLife.RESOLUTION, 5, Impact.HIGH, () -> {}));
      this.rows.add(Rows.of(this.options.renderDistance(), "render_distance", Impact.HIGH));
      this.rows.add(Rows.farDistance());
      this.rows.add(Rows.of(this.options.enableVsync(), "vsync", Impact.HIGH));
      this.rows.add(Rows.of(this.options.framerateLimit(), "framerate", Impact.HIGH));
   }

   private void display() {
      this.rows.add(Rows.of(this.options.enableVsync(), "vsync", Impact.HIGH));
      this.rows.add(Rows.of(this.options.framerateLimit(), "framerate", Impact.HIGH));
      this.rows.add(Rows.of(this.options.fullscreen(), "fullscreen", Impact.LOW));
      this.rows.add(Rows.of(this.options.exclusiveFullscreen(), "exclusive", Impact.LOW));
      this.rows.add(Rows.videoMode(this.minecraft.getWindow()));
      this.rows.add(Rows.of(this.options.guiScale(), "gui_scale", Impact.NONE));
      this.rows.add(Rows.of(this.options.gamma(), "brightness", Impact.NONE));
      this.rows.add(Rows.of(this.options.fov(), "fov", Impact.LOW));
      this.rows.add(Rows.of(this.options.inactivityFpsLimit(), "inactivity", Impact.NONE));
      this.rows.add(Rows.of(this.options.preferredGraphicsBackend(), "graphics_api", Impact.HIGH));
      this.rows.add(Rows.of(QualityOfLife.INTRO));
      this.rows.add(Rows.of(QualityOfLife.INTRO_RESOLUTION));
      this.rows.add(Rows.of(QualityOfLife.INTRO_SOUND));
      this.rows.add(
         new ActionRow(
            Component.translatable("titanium.intro.watch"), Component.translatable("titanium.intro.watch.about"), Impact.NONE,
            Component.translatable("titanium.intro.play"), () -> true, Intro::watch
         )
      );
   }

   private void quality() {
      this.rows.add(Rows.of(this.options.graphicsPreset(), "graphics_preset", Impact.NONE));
      this.rows.add(Rows.steps(QualityOfLife.RESOLUTION, 5, Impact.HIGH, () -> {}));
      this.rows.add(Rows.steps(QualityOfLife.SHARPNESS, 10, Impact.NONE, () -> {}));
      this.rows.add(Rows.of(this.options.renderDistance(), "render_distance", Impact.HIGH));
      this.rows.add(Rows.farDistance());
      this.rows.add(Rows.of(QualityOfLife.FAR_DETAIL));
      this.rows.add(Rows.of(this.options.simulationDistance(), "simulation_distance", Impact.MEDIUM));
      this.rows.add(Rows.of(this.options.textureFiltering(), "texture_filtering", Impact.HIGH));
      this.rows.add(Rows.of(this.options.maxAnisotropyBit(), "anisotropy", Impact.MEDIUM));
      this.rows.add(Rows.of(this.options.mipmapLevels(), "mipmaps", Impact.NONE));
      this.rows.add(Rows.of(this.options.improvedTransparency(), "improved_transparency", Impact.HIGH));
      this.rows.add(Rows.of(this.options.ambientOcclusion(), "smooth_lighting", Impact.NONE));
      this.rows.add(Rows.of(this.options.cutoutLeaves(), "leaves", Impact.MEDIUM));
      this.rows.add(Rows.redrawing(QualityOfLife.SMART_LEAVES, Impact.MEDIUM));
      this.rows.add(Rows.of(this.options.biomeBlendRadius(), "biome_blend", Impact.LOW));
   }

   private void details() {
      this.rows.add(Rows.of(this.options.cloudStatus(), "clouds", Impact.MEDIUM));
      this.rows.add(Rows.of(this.options.cloudRange(), "cloud_range", Impact.LOW));
      this.rows.add(Rows.of(this.options.particles(), "particles", Impact.LOW));
      this.rows.add(Rows.of(this.options.entityShadows(), "entity_shadows", Impact.LOW));
      this.rows.add(Rows.of(this.options.entityDistanceScaling(), "entity_distance", Impact.MEDIUM));
      this.rows.add(Rows.steps(QualityOfLife.CHEST_DISTANCE, 8, Impact.MEDIUM, () -> {}));
      this.rows.add(Rows.of(QualityOfLife.BLOCK_PARTICLES, Impact.LOW));
      this.rows.add(Rows.of(QualityOfLife.DISTANCE_FOG, Impact.NONE));
      this.rows.add(Rows.of(QualityOfLife.SUN_AND_MOON, Impact.LOW));
      this.rows.add(Rows.of(QualityOfLife.STARS, Impact.LOW));
      this.rows.add(Rows.of(this.options.weatherRadius(), "weather", Impact.LOW));
      this.rows.add(Rows.of(this.options.vignette(), "vignette", Impact.LOW));
      this.rows.add(Rows.of(this.options.chunkSectionFadeInTime(), "chunk_fade", Impact.NONE));
      this.rows.add(Rows.of(this.options.prioritizeChunkUpdates(), "chunk_updates", Impact.LOW));
      this.rows.add(Rows.of(this.options.menuBackgroundBlurriness(), "menu_blur", Impact.NONE));
      this.rows.add(Rows.of(this.options.attackIndicator(), "attack_indicator", Impact.NONE));
      this.rows.add(Rows.of(this.options.showAutosaveIndicator(), "autosave", Impact.NONE));
   }

   private void textures() {
      this.rows.add(Rows.pack(BuiltInPack.TEXTURES));
      this.rows.add(Rows.pack(BuiltInPack.MENUS));
      this.rows.add(Rows.redrawing(QualityOfLife.CONNECTED_GLASS, Impact.NONE));
      this.rows.add(Rows.redrawing(QualityOfLife.GRASS_SIDES, Impact.NONE));
      this.rows.add(Rows.steps(QualityOfLife.COLOR_STRENGTH, 5, Impact.NONE, TexturePack::redraw));
      this.rows.add(Rows.of(QualityOfLife.MOVING_WATER, Impact.LOW));
      this.rows.add(Rows.of(QualityOfLife.MOVING_LAVA, Impact.LOW));
      this.rows.add(Rows.of(QualityOfLife.MOVING_FIRE, Impact.LOW));
      this.rows.add(Rows.of(QualityOfLife.MOVING_REST, Impact.LOW));
   }

   private void titanium() {
      this.rows.add(Rows.of(Option.FAST_SHADERS, Impact.HIGH));
      this.rows.add(Rows.of(Option.LATE_SKY, Impact.LOW));
      this.rows.add(Rows.of(Option.FAST_BLOCKS, Impact.MEDIUM));
      this.rows.add(Rows.of(Option.HIDDEN_TERRAIN, Impact.HIGH));
      this.rows.add(Rows.of(Option.SMALL_PIECES, Impact.MEDIUM));
      this.rows.add(Rows.of(Option.HIDDEN_ENTITIES, Impact.MEDIUM));
      this.rows.add(Rows.of(Option.FACING_CULL, Impact.HIGH));
      this.rows.add(Rows.of(Option.TIGHT_FRUSTUM, Impact.LOW));
      this.rows.add(Rows.of(Option.FAST_DRAW_LIST, Impact.HIGH));
      this.rows.add(Rows.of(Option.SELF_TUNING, Impact.NONE));
      this.rows.add(Rows.of(Option.BARRIER_COALESCING, Impact.MEDIUM));
      this.rows.add(Rows.of(Option.DIRECT_DRAWS, Impact.LOW));
      this.rows.add(Rows.of(Option.NETWORK_FLUSH, Impact.LOW));
      this.rows.add(Rows.of(Option.NETWORK_SOCKET, Impact.LOW));
      this.rows.add(Rows.of(Option.NETWORK_CODEC, Impact.LOW));
      this.rows.add(Rows.of(Option.CHUNK_UNPACKING, Impact.LOW));
      this.rows.add(Rows.of(Option.PRELOADING, Impact.LOW));
   }

   private void add(Setting<?>... settings) {
      for (Setting<?> setting : settings) {
         this.tool(Rows.of(setting));
      }
   }

   private void tool(SettingRow row) {
      this.rows.add(row.asTool());
   }

   private void screen() {
      this.rows.add(
         new ActionRow(
            Component.translatable("titanium.setup"), Component.translatable("titanium.setup.again.about"), Impact.NONE,
            Component.translatable("titanium.setup.again"), () -> true, this::openSetup
         )
      );
      this.tool(
         new ActionRow(
            Component.translatable("titanium.displays.move"), Component.translatable("titanium.displays.move.about"), Impact.NONE,
            Component.translatable("titanium.shaders.open"), () -> true, this::openEditor
         )
      );
      this.add(Toggles.FPS, QualityOfLife.FPS_STYLE, Toggles.ARMOR, QualityOfLife.ARMOR_NUMBERS, QualityOfLife.ARMOR_SIDEWAYS, QualityOfLife.ARMOR_HAND);
      this.add(QualityOfLife.ARMOR_WARNING, Toggles.EFFECTS, Toggles.KEYS, QualityOfLife.KEYS_MOUSE, Toggles.CLICKS, Toggles.PING, Toggles.POSITION);
      this.add(Toggles.HELD, Toggles.CLOCK, QualityOfLife.COLOR, QualityOfLife.BACKGROUND);
   }

   private void zoom() {
      if (Zoom.isBlocked()) {
         this.rows.add(
            new ActionRow(
               Component.translatable("titanium.qol.zoom"), Component.translatable("titanium.qol.zoom.blocked"), Impact.NONE, CommonComponents.OPTION_OFF, () -> false, () -> {}
            )
         );
         return;
      }
      this.add(QualityOfLife.ZOOM, QualityOfLife.ZOOM_AMOUNT, QualityOfLife.ZOOM_KEY, QualityOfLife.ZOOM_SCROLL, QualityOfLife.ZOOM_REMEMBER, QualityOfLife.ZOOM_IN);
      this.add(QualityOfLife.ZOOM_OUT, QualityOfLife.ZOOM_MOTION, QualityOfLife.ZOOM_SENSITIVITY, QualityOfLife.ZOOM_SMOOTH, QualityOfLife.ZOOM_BOBBING);
      this.add(QualityOfLife.ZOOM_HAND, QualityOfLife.ZOOM_SPYGLASS, QualityOfLife.CINEMA_AMOUNT, QualityOfLife.CINEMA_IN, QualityOfLife.CINEMA_HIDE);
   }

   private void skins() {
      if (SkinLayers.isBlocked()) {
         this.rows.add(
            new ActionRow(
               Component.translatable("titanium.qol.skin.layers"), Component.translatable("titanium.qol.skin.layers.blocked"), Impact.NONE,
               CommonComponents.OPTION_OFF, () -> false, () -> {}
            )
         );
         return;
      }
      this.add(QualityOfLife.SKIN_LAYERS, QualityOfLife.SKIN_THICKNESS, QualityOfLife.SKIN_DISTANCE);
   }

   private void menus() {
      this.tool(
         new ActionRow(
            Component.translatable("titanium.menus.title"), Component.translatable("titanium.menus.row.about", MenuEditor.key.getTranslatedKeyMessage()), Impact.NONE,
            Component.translatable("titanium.shaders.open"), () -> true, () -> {
               this.commit();
               MenuEditor.start();
            }
         )
      );
      this.add(QualityOfLife.MENUS);
      for (Looks look : Looks.values()) {
         this.tool(
            new ActionRow(
               Component.translatable("titanium.menus.look", look.title()), Component.translatable("titanium.menus.look.about"), Impact.NONE,
               Component.translatable("titanium.apply"), () -> true, () -> {
                  look.apply();
                  QualityOfLife.MENUS.set(true);
                  this.tell(look.title());
               }
            )
         );
      }
      this.rows.add(
         new ActionRow(
            Component.translatable("titanium.menus.forget"), Component.translatable("titanium.menus.forget.about"), Impact.NONE,
            Component.translatable("titanium.shaders.reset.button"), () -> true, () -> {
               Menus.forgetAll();
               this.tell(Component.translatable("titanium.menus.forgotten"));
            }
         )
      );
      this.rows.add(this.keys("titanium.keys.menus"));
   }

   private void items() {
      this.add(QualityOfLife.ITEM_PREVIEW, QualityOfLife.MAP_PREVIEW, QualityOfLife.RECIPES);
      this.rows.add(this.keys("titanium.keys.recipes"));
   }

   private void worlds() {
      this.add(QualityOfLife.BACKUP_LEAVING);
      this.tool(Rows.steps(QualityOfLife.BACKUP_MINUTES, 5, Impact.NONE, () -> {}));
      this.add(QualityOfLife.BACKUP_KEEP);
      this.rows.add(
         new ActionRow(
            Component.translatable("titanium.backups.title"), Component.translatable("titanium.backups.about"), Impact.NONE,
            Component.translatable("titanium.shaders.open"), () -> true, () -> {
               this.commit();
               this.minecraft.gui.setScreen(new BackupsScreen(this));
            }
         )
      );
      this.add(QualityOfLife.BUILDING);
      this.rows.add(this.keys("titanium.keys.building"));
   }

   private ActionRow keys(String key) {
      return this.keys(key, Component.translatable(key + ".about"));
   }

   private ActionRow keys(String key, Component about) {
      return new ActionRow(
         Component.translatable(key), about, Impact.NONE, Component.translatable("titanium.keys.change"), () -> true, () -> {
            this.commit();
            this.minecraft.gui.setScreen(new KeyBindsScreen(this, this.options));
         }
      );
   }

   private void web() {
      if (!Web.isPossible()) {
         this.rows.add(
            new ActionRow(
               Component.translatable("titanium.qol.discord"), Web.impossible(), Impact.NONE, CommonComponents.OPTION_OFF, () -> false, () -> {}
            )
         );
      } else {
         this.add(QualityOfLife.DISCORD, QualityOfLife.YOUTUBE, Toggles.YOUTUBE);
         this.add(QualityOfLife.DISCORD_HIDDEN, QualityOfLife.DISCORD_BUTTON, QualityOfLife.DISCORD_VOICE, QualityOfLife.DISCORD_SOUND);
         this.add(QualityOfLife.DISCORD_SEE_THROUGH);
         this.tool(Rows.steps(QualityOfLife.DISCORD_ZOOM, 10, Impact.NONE, () -> {}));
         this.rows.add(
            new ActionRow(
               Component.translatable("titanium.discord.forget"), Component.translatable("titanium.discord.forget.about"), Impact.NONE,
               Component.translatable("titanium.shaders.reset.button"), () -> true, () -> {
                  Web.forget(true);
                  this.tell(Component.translatable("titanium.discord.forgotten"));
               }
            )
         );
         this.rows.add(
            new ActionRow(
               Component.translatable("titanium.youtube.forget"), Component.translatable("titanium.youtube.forget.about"), Impact.NONE,
               Component.translatable("titanium.shaders.reset.button"), () -> true, () -> {
                  Web.forget(false);
                  this.tell(Component.translatable("titanium.youtube.forgotten"));
               }
            )
         );
      }
   }

   private void apps() {
      if (Web.isPacked()) {
         this.web();
      }
      this.add(QualityOfLife.OBS);
      this.tool(
         new TextRow(
            Component.translatable("titanium.obs.password"), Component.translatable("titanium.obs.password.about"), 80, true, () -> Private.get(Obs.PASSWORD),
            value -> Private.set(Obs.PASSWORD, value)
         )
      );
      this.tool(
         new TextRow(
            Component.translatable("titanium.qol.obs.port"), Component.translatable("titanium.qol.obs.port.about"), 5, false,
            () -> Integer.toString(QualityOfLife.OBS_PORT.get()), QualityOfLife.OBS_PORT::change
         )
      );
      this.add(QualityOfLife.OBS_START, QualityOfLife.OBS_DEATH, Toggles.OBS);
      this.rows.add(this.keys("titanium.keys.apps", Web.text("titanium.keys.apps.about")));
      this.rows.add(
         new ActionRow(
            Component.translatable("titanium.computer.row"), Web.text("titanium.computer.row.about"), Impact.NONE,
            Computer.chosen() == null ? Component.translatable("titanium.keys.change") : Computer.chosen().title(), () -> true,
            this::openSetup
         )
      );
   }

   private void combat() {
      this.add(QualityOfLife.CROSSHAIR, QualityOfLife.CROSSHAIR_COLOR, QualityOfLife.CROSSHAIR_SIZE, QualityOfLife.FIRE, QualityOfLife.SHIELD, QualityOfLife.TOTEM);
      this.rows.add(Rows.of(this.options.attackIndicator(), "attack_indicator", Impact.NONE));
      this.rows.add(Rows.of(this.options.toggleSprint(), "toggle_sprint", Impact.NONE));
      this.rows.add(Rows.of(this.options.toggleCrouch(), "toggle_sneak", Impact.NONE));
      this.rows.add(Rows.of(this.options.autoJump(), "auto_jump", Impact.NONE));
      this.rows.add(Rows.of(this.options.bobView(), "view_bobbing", Impact.NONE));
   }

   private void startBenchmark() {
      this.commit();
      this.minecraft.gui.setScreen(null);
      Benchmark.start();
   }

   private int listTop() {
      return HEADER + 6;
   }

   private int listBottom() {
      return this.height - FOOTER - DETAILS;
   }

   private float maxScroll() {
      return Math.max(0, this.rows.size() * (SettingRow.HEIGHT + GAP) - GAP - (this.listBottom() - this.listTop()));
   }

   private void place() {
      this.scrollTarget = Math.clamp(this.scrollTarget, 0.0F, this.maxScroll());
      this.scroll = Math.clamp(this.scroll, 0.0F, this.maxScroll());
      int y = this.listTop() - Math.round(this.scroll);
      for (SettingRow row : this.rows) {
         row.setY(y);
         row.visible = true;
         y += SettingRow.HEIGHT + GAP;
      }
   }

   private boolean isInList(double x, double y) {
      return x >= this.sidebar && x < this.panelRight && y >= this.listTop() && y < this.listBottom();
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (this.profiles.mouseClicked(event, doubleClick)) {
         return true;
      }
      if (this.isOnScrollbar(event.x(), event.y())) {
         this.scrolling = true;
         this.dragScrollbar(event.y());
         return true;
      }
      if (this.isInList(event.x(), event.y())) {
         return super.mouseClicked(event, doubleClick);
      }
      for (TabButton button : this.buttons) {
         if (button.mouseClicked(event, doubleClick)) {
            this.setFocused(button);
            return true;
         }
      }
      return false;
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      return this.profiles.keyPressed(event) || super.keyPressed(event);
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      return this.profiles.charTyped(event) || super.charTyped(event);
   }

   @Override
   public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
      if (this.profiles.mouseScrolled(scrollY)) {
         return true;
      }
      if (x >= this.panelRight) {
         return false;
      }
      this.scrollTarget = Math.clamp(this.scrollTarget - (float) Theme.notches(scrollY) * SCROLL_STEP, 0.0F, this.maxScroll());
      return true;
   }

   private boolean isOnScrollbar(double x, double y) {
      return this.maxScroll() > 0.0F && x >= this.panelRight - MARGIN && x < this.panelRight && y >= this.listTop() && y < this.listBottom();
   }

   private int scrollbarSize() {
      int space = this.listBottom() - this.listTop();
      return Math.max(16, Math.round(space * space / (space + this.maxScroll())));
   }

   private void dragScrollbar(double y) {
      int size = this.scrollbarSize();
      float part = (float) (y - this.listTop() - size / 2.0F) / Math.max(1, this.listBottom() - this.listTop() - size);
      this.scrollTarget = Math.clamp(part, 0.0F, 1.0F) * this.maxScroll();
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.scrolling) {
         this.dragScrollbar(event.y());
         return true;
      }
      return super.mouseDragged(event, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      this.scrolling = false;
      return super.mouseReleased(event);
   }

   @Override
   public void setFocused(GuiEventListener focused) {
      boolean gone = focused instanceof SettingRow removed && !this.rows.contains(removed);
      super.setFocused(gone ? null : focused);
      if (!gone && focused instanceof SettingRow row && this.minecraft.getLastInputType().isKeyboard()) {
         int index = this.rows.indexOf(row);
         float top = index * (SettingRow.HEIGHT + GAP);
         float space = Math.max(0, this.listBottom() - this.listTop() - SettingRow.HEIGHT);
         this.scrollTarget = Math.clamp(this.scrollTarget, top - space, top);
      }
   }

   private void animate() {
      long now = Util.getMillis();
      float elapsed = this.lastFrame == 0L ? 0.0F : Math.min(now - this.lastFrame, 100L);
      this.lastFrame = now;
      if (this.scroll != this.scrollTarget) {
         float distance = this.scrollTarget - this.scroll;
         this.scroll += distance * Math.min(1.0F, elapsed / 55.0F);
         if (Math.abs(this.scrollTarget - this.scroll) < 0.5F) {
            this.scroll = this.scrollTarget;
         }
         this.place();
      }
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      if (this.minecraft.level == null) {
         super.extractBackground(graphics, mouseX, mouseY, partialTick);
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      this.animate();
      graphics.fill(this.sidebar, 0, this.panelRight, this.height, Theme.PANEL);
      graphics.fill(0, 0, this.sidebar, this.height, Theme.SIDEBAR);
      Theme.accentBar(graphics, 0, HEADER - 1, this.panelRight, HEADER, 0.0F, 1.0F);
      graphics.text(this.font, "Titanium", 9, (HEADER - 8) / 2, Theme.TEXT, false);
      graphics.text(this.font, this.page.title(), this.sidebar + MARGIN, (HEADER - 8) / 2, Theme.TEXT, false);
      if (!this.isNarrow()) {
         this.extractCard(graphics, this.width - CARD_WIDTH - MARGIN, MARGIN);
      } else {
         String fps = String.format(Locale.ROOT, "%.0f FPS", FrameHistory.framesPerSecond());
         int left = this.panelRight - MARGIN - this.font.width(fps);
         graphics.text(this.font, fps, left, (HEADER - 8) / 2, Theme.TEXT, false);
         if (this.graph) {
            this.extractGraph(graphics, left - GRAPH, 6, left - 6, HEADER - 6);
         }
      }
      graphics.enableScissor(this.sidebar, this.listTop(), this.panelRight, this.listBottom());
      for (SettingRow row : this.rows) {
         if (this.isInView(row)) {
            row.extractRenderState(graphics, mouseX, mouseY, partialTick);
         }
      }
      graphics.disableScissor();
      this.extractScrollbar(graphics, mouseX, mouseY);
      this.extractDetails(graphics);
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      this.profiles.extractArrow(graphics);
      this.profiles.extractOver(graphics, mouseX, mouseY);
   }

   private void extractScrollbar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      float max = this.maxScroll();
      if (max <= 0.0F) {
         return;
      }
      int space = this.listBottom() - this.listTop();
      int size = this.scrollbarSize();
      int top = this.listTop() + Math.round((space - size) * this.scroll / max);
      graphics.fill(this.panelRight - 4, top, this.panelRight - 1, top + size, this.scrolling || this.isOnScrollbar(mouseX, mouseY) ? Theme.KNOB : Theme.FAINT);
   }

   private boolean isInView(SettingRow row) {
      return row.getBottom() > this.listTop() && row.getY() < this.listBottom();
   }

   private SettingRow highlighted() {
      for (SettingRow row : this.rows) {
         if (this.isInView(row) && (row.isHovered() || row.isFocused() && !this.minecraft.getLastInputType().isMouse())) {
            return row;
         }
      }
      return null;
   }

   private void extractDetails(GuiGraphicsExtractor graphics) {
      int left = this.sidebar + MARGIN;
      int top = this.listBottom() + 2;
      int right = this.panelRight - MARGIN;
      graphics.fill(left, top, right, top + 1, Theme.LINE);
      SettingRow row = this.profiles.isBusy() ? null : this.highlighted();
      Component text = row != null ? row.description() : this.status();
      int space = right - left;
      if (row != null && row.impact() != Impact.NONE) {
         Component impact = row.impactText();
         int width = this.font.width(impact);
         graphics.text(this.font, impact, right - width, top + 5, row.impactColor(), false);
         for (int i = 0; i < 3; i++) {
            int x = right - 17 + i * 6;
            graphics.fill(x, top + 23 - i * 3, x + 4, top + 26, i < row.impact().bars ? row.impactColor() : Theme.TRACK);
         }
         space -= Math.max(width, 20) + 8;
      }
      int y = top + 5;
      List<FormattedCharSequence> lines = this.font.split(text, space);
      for (int i = 0; i < Math.min(3, lines.size()); i++) {
         graphics.text(this.font, lines.get(i), left, y, row != null ? Theme.TEXT : Theme.MUTED, false);
         y += 9;
      }
   }

   private Component status() {
      if (this.notice != null && Util.getMillis() - this.noticeSince < NOTICE_MILLIS) {
         return this.notice;
      }
      if (this.page == Page.APPS && QualityOfLife.OBS.on()) {
         return Obs.describe();
      }
      if (this.options.isRestartRequiredToApplyVideoSettings()) {
         return Component.translatable("options.restartRequired");
      }
      DeviceInfo device = RenderSystem.getDevice().getDeviceInfo();
      Window window = this.minecraft.getWindow();
      return Component.literal(device.name() + ", " + device.backendName() + ", " + window.getWidth() + "x" + window.getHeight());
   }

   private void extractCard(GuiGraphicsExtractor graphics, int left, int top) {
      Theme.rounded(graphics, left, top, left + CARD_WIDTH, top + CARD_HEIGHT, Theme.PANEL);
      Theme.accentBar(graphics, left + 1, top, left + CARD_WIDTH - 1, top + 1, 0.0F, 1.0F);
      double fps = FrameHistory.framesPerSecond();
      graphics.text(this.font, String.format(Locale.ROOT, "%.0f FPS", fps), left + 6, top + 6, Theme.TEXT, false);
      String low = String.format(Locale.ROOT, "1%% low %.0f", FrameHistory.lowestPercent());
      graphics.text(this.font, low, left + CARD_WIDTH - 6 - this.font.width(low), top + 6, Theme.MUTED, false);
      this.extractGraph(graphics, left + 6, top + 18, left + CARD_WIDTH - 6, top + CARD_HEIGHT - 5);
   }

   private void extractGraph(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
      int count = Math.min(FrameHistory.size(), (right - left) / 2);
      float highest = 1.0F;
      for (int i = 0; i < count; i++) {
         highest = Math.max(highest, FrameHistory.millis(i));
      }
      float scale = (bottom - top) / Math.min(highest, 50.0F);
      for (int i = 0; i < count; i++) {
         int size = Math.clamp(Math.round(FrameHistory.millis(i) * scale), 1, bottom - top);
         int x = right - 2 - i * 2;
         graphics.fill(x, bottom - size, x + 1, bottom, Theme.accent((x - left) / (float) (right - left)));
      }
   }

   @Override
   public void tick() {
      super.tick();
      this.shaders.tick();
      this.profiles.tick();
      this.restEditor();
      for (SettingRow row : this.rows) {
         if (row.getMessage() == this.options.maxAnisotropyBit().caption) {
            row.active = this.options.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC;
         }
      }
   }

   private void commit() {
      this.shaders.commit();
      for (SettingRow row : this.rows) {
         if (row instanceof SliderRow<?> slider) {
            slider.commit();
         }
      }
   }

   @Override
   public void onClose() {
      this.commit();
      this.minecraft.getWindow().changeFullscreenVideoMode();
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      this.profiles.close();
      this.shaders.commit();
      this.options.save();
      QualityOfLife.save();
      if (this.options.mipmapLevels().get() != this.mipmaps || this.options.maxAnisotropyBit().get() != this.anisotropy
         || this.options.textureFiltering().get() != this.filtering) {
         this.minecraft.updateMaxMipLevel(this.options.mipmapLevels().get());
         this.minecraft.delayTextureReload();
         this.rememberTextures();
      }
   }
}
