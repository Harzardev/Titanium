package dev.titanium.intro;

import dev.titanium.menus.Menus;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.ui.Theme;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class Intro extends Overlay {
   public static final int DARK = 0xFF0A0C10;
   private static final int EDGE = 0x6A000000;
   private static final String NAME = "Titanium";
   private static final String TAGLINE = "The only Mod you need";
   private static final String WELCOME = "Welcome to";
   private static final String OPTIMIZED = "Optimized!";
   private static final float LEVER = 0.65F;
   private static final float STAMP = 0.075F;
   private static final float FALLING = 0.13F;
   private static final float HOVER = 2.8F;
   private static final float DEPTH = 7.4F;
   private static final float LETTER = 0.25F;
   private static final float NAME_Y = 1.75F;
   private static final float LINE_Y = 0.36F;
   private static final int LINE_PARTS = 28;
   private static final float SHINE = 0.55F;
   private static final float SHINE_AGAIN = 2.1F;
   private static final float HOLD = 3.1F;
   private static final float LEAVE = 1.15F;
   private static final float LONGEST_FRAME = 0.05F;
   private static final float[][] LAMPS = {{4.5F, -2.5F}, {4.5F, -5.5F}, {-4.5F, -5.5F}, {-4.5F, -2.5F}};
   private static boolean played;
   private static Intro shown;
   private final Minecraft minecraft = Minecraft.getInstance();
   private final Sheet sheet = new Sheet();
   private final Title title = new Title();
   private final Circuit circuit = new Circuit();
   private final Light light = new Light();
   private final Camera camera = new Camera();
   private final Sparks sparks = new Sparks();
   private final float[] letters = new float[NAME.length()];
   private final float nameHalf;
   private final boolean studio;
   private final float doorOpens;
   private final float logoRises;
   private final float doorCloses;
   private final float lampsStart;
   private final float nameStart;
   private final float welcome;
   private final float optimized;
   private final float pulse;
   private final float slam;
   private final float shine;
   private long lastFrame;
   private float time;
   private float leaving = -1.0F;
   private float shake;
   private float heard;
   private float[] goal;

   private Intro(boolean studio) {
      this.studio = studio;
      float each = 0.022F;
      float corner = this.circuit.run(-14.5F, -5.5F, -14.5F, 2.5F, LEVER + 0.1F, each, 3);
      float across = this.circuit.run(-14.5F, 3.5F, 14.5F, 3.5F, corner, 0.033F, -1);
      float down = this.circuit.run(14.5F, 2.5F, 14.5F, -3.5F, across, each, 3);
      float door = this.circuit.run(13.5F, -3.5F, 2.5F, -3.5F, down, each, 5);
      this.circuit.open(8);
      for (int strip = 0; strip < Title.STRIPS; strip++) {
         this.title.starts[strip] = this.circuit.reaches(Title.middle(strip), 3.5F) + 0.02F;
      }
      this.doorOpens = door + 0.05F;
      this.logoRises = this.doorOpens + 0.3F;
      this.doorCloses = this.logoRises + 0.75F;
      this.lampsStart = this.doorCloses + 0.05F;
      this.nameStart = this.logoRises + 0.5F;
      this.welcome = this.nameStart + 0.3F;
      this.pulse = this.lampsStart + 1.0F;
      this.slam = this.title.starts[Title.STRIPS - 1] + 0.1F;
      this.shine = this.nameStart + NAME.length() * STAMP + 0.2F;
      this.optimized = this.shine + 0.45F;
      this.nameHalf = this.minecraft.font.width(NAME) * LETTER / 2.0F;
      for (int i = 0; i < NAME.length(); i++) {
         this.letters[i] = (this.minecraft.font.width(NAME.substring(0, i)) + this.minecraft.font.width(NAME.substring(i, i + 1)) / 2.0F) * LETTER - this.nameHalf;
      }
      this.view(corner, across, down, door);
      this.effects();
   }

   private void view(float corner, float across, float down, float door) {
      this.camera.stop(0.0F, -14.3F, -5.7F, 3.0F);
      this.camera.stop(LEVER, -13.9F, -5.2F, 2.7F);
      this.camera.stop(corner, -11.2F, 0.6F, 1.8F);
      this.camera.stop((corner + across) / 2.0F, -2.8F, 3.3F, 1.45F);
      this.camera.stop(across, 5.2F, 2.7F, 1.32F);
      this.camera.stop(down, 7.6F, 0.2F, 1.38F);
      this.camera.stop(door, 2.6F, -3.1F, 1.62F);
      this.camera.stop(this.logoRises, 0.0F, -3.6F, 1.74F);
      this.camera.stop(this.nameStart, 0.0F, -1.3F, 1.30F);
      this.camera.stop(this.nameStart + NAME.length() * STAMP, 0.0F, -0.3F, 1.08F);
      this.camera.stop(this.lampsStart + 0.8F, 0.0F, 0.0F, 1.0F);
      this.camera.stop(this.lampsStart + HOLD + 0.4F, 0.0F, 0.0F, 1.035F);
   }

   private void effects() {
      this.sparks.add(Sparks.Kind.BRIGHT, LEVER, -14.5F, -6.0F, 0.8F, 12, 4.5F, 4.5F, 0.6F);
      this.circuit.sparks(this.sparks);
      for (int strip = 0; strip < Title.STRIPS; strip++) {
         float x = Title.middle(strip);
         this.sparks.add(Sparks.Kind.DUST, this.title.starts[strip], x, Title.BOTTOM, 0.1F, 5, 3.4F, 0.0F, 0.7F);
         this.sparks.add(Sparks.Kind.DUST, this.title.starts[strip], x, Title.BOTTOM + Title.HEIGHT, 0.1F, 3, 3.0F, 0.0F, 0.6F);
         this.sparks.add(Sparks.Kind.BRIGHT, this.slam, x, Title.BOTTOM, 0.4F, 3, 5.0F, 4.0F, 0.7F);
      }
      for (int side = 0; side < 4; side++) {
         float x = side == 0 ? -Floor.DOOR : side == 1 ? Floor.DOOR : 0.0F, y = Floor.DOOR_Y + (side == 2 ? -Floor.DOOR : side == 3 ? Floor.DOOR : 0.0F);
         this.sparks.add(Sparks.Kind.DUST, this.doorOpens, x, y, 0.1F, 9, 4.0F, 0.0F, 0.8F);
         this.sparks.add(Sparks.Kind.DUST, this.doorCloses + 0.25F, x, y, 0.1F, 7, 3.4F, 0.0F, 0.7F);
      }
      this.sparks.add(Sparks.Kind.COLORED, this.logoRises + 0.14F, 0.0F, Floor.DOOR_Y, 0.6F, 70, 13.0F, 9.5F, 1.3F);
      this.sparks.add(Sparks.Kind.BRIGHT, this.logoRises + 0.14F, 0.0F, Floor.DOOR_Y, 0.6F, 24, 17.0F, 7.0F, 0.9F);
      for (int i = 0; i < NAME.length(); i++) {
         this.sparks.add(Sparks.Kind.COLORED, this.lands(i), this.letters[i], NAME_Y - 0.9F, 0.1F, 7, 4.6F, 4.2F, 0.6F);
         this.sparks.add(Sparks.Kind.DUST, this.lands(i), this.letters[i], NAME_Y - 0.8F, 0.1F, 4, 2.8F, 0.0F, 0.5F);
      }
      for (int lamp = 0; lamp < LAMPS.length; lamp++) {
         this.sparks.add(Sparks.Kind.BRIGHT, this.lampsStart + lamp * 0.12F, LAMPS[lamp][0], LAMPS[lamp][1], 0.2F, 7, 3.6F, 3.6F, 0.6F);
      }
   }

   private float lands(int letter) {
      return this.nameStart + letter * STAMP + FALLING;
   }

   public static boolean isWanted() {
      return !played && QualityOfLife.INTRO.on();
   }

   public static void begin(Minecraft minecraft) {
      played = true;
      if (minecraft.gui.screen() instanceof TitleScreen) {
         show(minecraft, true);
      }
   }

   public static void watch() {
      show(Minecraft.getInstance(), false);
   }

   private static void show(Minecraft minecraft, boolean studio) {
      cleanUp(null);
      shown = new Intro(studio);
      minecraft.gui.setOverlay(shown);
   }

   static void cleanUp(Overlay current) {
      if (shown != null && shown != current) {
         shown.sheet.close();
         shown = null;
      }
   }

   public static boolean isShown(Minecraft minecraft) {
      return minecraft.gui.overlay() instanceof Intro;
   }

   public static boolean skip(Minecraft minecraft) {
      if (!(minecraft.gui.overlay() instanceof Intro intro) || intro.leaving >= 0.0F) {
         return false;
      }
      if (intro.time > 0.2F) {
         intro.leave();
      }
      return true;
   }

   boolean isLeaving() {
      return this.leaving >= 0.0F;
   }

   private float gone() {
      return this.leaving < 0.0F ? 0.0F : Math.clamp((this.time - this.leaving) / LEAVE, 0.0F, 1.0F);
   }

   public static float logo(float alpha) {
      return Minecraft.getInstance().gui.overlay() instanceof Intro intro && intro.goal != null ? alpha * smooth(0.84F, 0.16F, intro.gone()) : alpha;
   }

   private void leave() {
      this.leaving = this.time;
      if (this.studio && this.leaving > this.slam && this.minecraft.gui.screen() instanceof TitleScreen screen) {
         this.goal = Menus.logo(screen);
      }
      for (int row = -10; row <= 10; row++) {
         this.sparks.add(Sparks.Kind.COLORED, this.leaving + 0.06F, row % 2 == 0 ? 0.05F : -0.05F, row, 0.2F, 5, 7.0F, 5.0F, 0.8F);
         this.sparks.add(Sparks.Kind.DUST, this.leaving + 0.04F, row % 2 == 0 ? 0.05F : -0.05F, row + 0.5F, 0.1F, 4, 4.0F, 0.0F, 0.7F);
      }
      this.shake = 0.9F;
      this.play("piston.contract", 0.55F, 0.7F);
      this.play("iron_door.open", 0.6F, 0.5F);
      if (this.minecraft.gui.screen() instanceof TitleScreen screen) {
         screen.fading = false;
      }
   }

   private void play(String name, float pitch, float volume) {
      if (QualityOfLife.INTRO_SOUND.on()) {
         SoundEvent sound = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block." + name));
         this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), pitch, volume));
      }
   }

   private boolean passed(float moment) {
      return this.heard < moment && this.time >= moment;
   }

   private void at(float moment, String name, float pitch, float volume, float shake) {
      if (this.passed(moment)) {
         this.play(name, pitch, volume);
         this.shake = Math.max(this.shake, shake);
      }
   }

   private void advance() {
      long now = System.nanoTime();
      if (this.lastFrame != 0L) {
         float elapsed = Math.min((now - this.lastFrame) / 1.0E9F, LONGEST_FRAME);
         this.time += elapsed;
         this.shake *= (float) Math.exp(-elapsed * 12.0F);
      }
      this.lastFrame = now;
      if (this.leaving < 0.0F) {
         this.sounds();
         if (this.time > this.lampsStart + HOLD) {
            this.leave();
         }
      }
      this.heard = this.time;
   }

   private void sounds() {
      this.at(LEVER, "lever.click", 0.6F, 0.8F, 0.2F);
      this.at(LEVER, "respawn_anchor.charge", 1.5F, 0.25F, 0.0F);
      List<Float> clicks = this.circuit.clicks();
      for (int i = 0; i < clicks.size(); i++) {
         this.at(clicks.get(i), "comparator.click", 0.55F + i * 0.05F, 0.5F, 0.0F);
      }
      for (int strip = 0; strip < Title.STRIPS; strip += 2) {
         this.at(this.title.starts[strip], "piston.extend", 0.75F + strip * 0.02F, 0.45F, 0.35F);
      }
      this.at(this.slam, "netherite_block.place", 0.7F, 0.9F, 1.0F);
      this.at(this.slam, "anvil.land", 0.5F, 0.16F, 0.0F);
      this.at(this.optimized, "note_block.bell", 1.2F, 0.6F, 0.0F);
      this.at(this.doorOpens, "piston.contract", 0.7F, 0.7F, 0.3F);
      this.at(this.logoRises, "beacon.activate", 1.4F, 0.4F, 0.0F);
      this.at(this.logoRises + 0.1F, "beacon.power_select", 1.3F, 0.45F, 0.9F);
      this.at(this.doorCloses, "piston.extend", 0.65F, 0.7F, 0.4F);
      for (int letter = 0; letter < NAME.length(); letter++) {
         this.at(this.lands(letter), "netherite_block.place", 1.0F + letter * 0.06F, 0.35F, letter == NAME.length() - 1 ? 0.5F : 0.22F);
      }
      for (int lamp = 0; lamp < LAMPS.length; lamp++) {
         this.at(this.lampsStart + lamp * 0.12F, "copper_bulb.turn_on", 0.8F + lamp * 0.12F, 0.7F, 0.0F);
      }
      this.at(this.shine, "amethyst_block.chime", 0.9F, 0.9F, 0.0F);
      for (int strip = 0; strip < Title.STRIPS; strip += 4) {
         this.at(this.pulse + strip * 0.045F, "piston.extend", 1.1F + strip * 0.02F, 0.2F, 0.0F);
      }
   }

   private static float smooth(float from, float length, float time) {
      float t = Math.clamp((time - from) / length, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics) {
      this.advance();
      float gone = this.gone();
      this.camera.aim(gone > 0.0F ? this.leaving : this.time);
      if (gone > 0.0F) {
         this.camera.leave(gone);
      }
      Stage stage = new Stage(this.sheet, graphics.guiWidth(), graphics.guiHeight(), this.camera);
      Screen screen = this.minecraft.gui.screen();
      if (gone > 0.0F && screen != null) {
         float size = 0.94F + 0.06F * smooth(0.0F, 1.0F, gone);
         graphics.pose().pushMatrix();
         graphics.pose().translate(stage.width * (1.0F - size) / 2.0F, stage.height * (1.0F - size) / 2.0F);
         graphics.pose().scale(size, size);
         graphics.extractWithoutMouse(() -> screen.extractRenderStateWithTooltipAndSubtitles(graphics));
         graphics.pose().popMatrix();
         graphics.nextStratum();
      }
      if (this.shake > 0.01F) {
         stage.shiftX = (float) Math.sin(this.time * 97.0F) * this.shake * 0.09F;
         stage.shiftY = (float) Math.cos(this.time * 83.0F) * this.shake * 0.09F;
      }
      this.scene(stage, gone);
      stage.draw(graphics);
      if (gone == 0.0F) {
         graphics.fillGradient(0, 0, stage.width, stage.height / 5, EDGE, 0);
         graphics.fillGradient(0, stage.height - stage.height / 5, stage.width, stage.height, 0, EDGE);
      }
      this.words(graphics, stage, 1.0F - Math.min(1.0F, gone * 3.5F));
      if (gone > 0.0F && this.goal != null) {
         this.title.fly(stage, gone, this.goal);
         stage.draw(graphics);
      }
      float curtain = this.time < 0.4F ? 1.0F - this.time / 0.4F : 0.0F;
      if (curtain > 0.0F && gone == 0.0F) {
         graphics.fill(0, 0, stage.width, stage.height, Stage.fade(DARK, curtain));
         if (this.studio) {
            Studio.draw(graphics, curtain);
         }
      }
   }

   private void scene(Stage stage, float gone) {
      float now = this.time, apart = smooth(0.08F, 0.92F, gone) * (stage.halfWidth + 3.0F), since = now - this.logoRises;
      float opened = smooth(this.doorOpens, 0.28F, now) - smooth(this.doorCloses, 0.3F, now), rise = smooth(this.logoRises, 0.45F, now);
      float wave = now - this.pulse, running = wave > 0.0F ? now - (this.pulse - LEVER - 0.35F) : -1.0F;
      float after = since - 0.9F, shine = after > 0.0F ? 0.75F + 0.25F * (float) Math.sin(after * 3.0F) : smooth(0.25F, 0.5F, since) * 0.75F;
      this.light.clear();
      this.circuit.light(this.light, now, running);
      this.light.redstone(-14.5F, -6.5F, now < LEVER ? 0.0F : 0.7F);
      this.light.lamp(-14.5F, -6.5F, 0.42F * Math.min(1.0F, now * 1.8F));
      this.light.logo(0.0F, Floor.DOOR_Y, Math.max(opened * 0.75F, rise * (0.85F + 0.06F * (float) Math.sin(now * 2.6F))));
      for (int i = 0; i < LAMPS.length; i++) {
         this.light.lamp(LAMPS[i][0], LAMPS[i][1], this.lamp(i));
      }
      this.light.wave(0.0F, Title.BOTTOM, now - this.slam, 0.45F);
      this.light.wave(0.0F, Floor.DOOR_Y, since - 0.12F, 1.25F);
      this.light.wave(0.0F, Floor.DOOR_Y, since - 0.34F, 0.6F);
      Floor floor = new Floor(stage);
      Logo logo = new Logo(stage);
      float calm = Math.max(0.0F, since), bob = after > 0.0F ? (float) Math.sin(after * 2.1F) * 0.28F : 0.0F;
      float height = HOVER - DEPTH * (float) (Math.exp(-calm * 3.4F) * Math.cos(calm * 7.0F)) + bob, falling = gone * gone * 26.0F;
      float yaw = 0.78F + calm * 0.85F - 9.5F * (float) Math.exp(-calm * 2.5F), pitch = 0.55F + 0.55F * (float) Math.exp(-calm * 3.5F);
      boolean below = height < 0.6F, shown = since > 0.0F;
      floor.pit(stage, gone > 0.0F ? 0.0F : opened, opened, 1.0F);
      if (gone == 0.0F && opened > 0.0F) {
         floor.door(stage, opened, this.light, 1.0F);
      }
      if (shown && below && gone == 0.0F) {
         logo.draw(0.0F, Floor.DOOR_Y, height, yaw, pitch, shine, 1.0F);
      }
      if (shown && gone > 0.0F) {
         logo.draw(0.0F, Floor.DOOR_Y, height - falling, yaw + gone * 5.0F, pitch, shine, 1.0F - gone);
      }
      floor.tiles(stage, now, apart, this.light, opened > 0.0F && gone == 0.0F, 1.0F);
      this.circuit.draw(stage, now, running, apart, this.light, 1.0F);
      this.lever(stage, now, apart);
      this.lamps(stage, apart);
      this.beam(stage, opened, since, gone);
      if (gone == 0.0F || this.goal == null) {
         this.title.draw(stage, now, wave, apart, 1.0F);
      }
      this.line(stage, apart);
      if (shown && !below && gone == 0.0F) {
         stage.glow(0.0F, Floor.DOOR_Y - 0.4F, 0.0F, 2.9F, Stage.fade(0xFF000000, 0.75F * (1.0F - opened)));
         stage.glow(0.0F, Floor.DOOR_Y, 0.4F, 6.2F, Stage.fade(Theme.accent(0.35F), 0.30F * shine));
         logo.draw(0.0F, Floor.DOOR_Y, height, yaw, pitch, shine, 1.0F);
      }
      this.sparks.motes(stage, since, 0.0F, Floor.DOOR_Y, smooth(0.5F, 0.8F, since) * (1.0F - Math.min(1.0F, gone * 3.0F)));
      this.sparks.draw(stage, now, apart);
      this.seam(stage, gone);
   }

   private void beam(Stage stage, float opened, float since, float gone) {
      float strength = gone > 0.0F ? 0.0F : opened * (1.0F - smooth(0.2F, 0.5F, since)), flash = gone == 0.0F && since > 0.08F ? (float) Math.exp(-(since - 0.08F) * 6.5F) : 0.0F;
      for (int i = 0; strength > 0.01F && i < 9; i++) {
         stage.glow(0.0F, Floor.DOOR_Y, i * 1.7F - 2.0F, 2.5F + i * 0.1F, Stage.fade(Theme.accent(0.15F + i * 0.06F), 0.24F * strength * (1.0F - i / 10.0F)));
      }
      if (flash > 0.01F) {
         stage.glow(0.0F, Floor.DOOR_Y, 0.5F, 9.0F, Stage.fade(0xFFE6DCFF, 0.75F * flash));
      }
   }

   private void line(Stage stage, float apart) {
      float grown = smooth(this.shine - 0.15F, 0.45F, this.time), home = stage.shiftX, half = (this.nameHalf + 0.6F) * grown, size = half * 2.0F / LINE_PARTS;
      if (grown <= 0.0F) {
         return;
      }
      for (int i = 0; i < LINE_PARTS; i++) {
         float left = i * size - half, edge = Math.min(1.0F, Math.min(i + 1, LINE_PARTS - i) / 5.0F);
         stage.shiftX = home + (i < LINE_PARTS / 2 ? -apart : apart);
         stage.box(left, LINE_Y, left + size, LINE_Y + 0.085F, 0.05F, Stage.fade(Theme.accent((i + 0.5F) / LINE_PARTS), 0.9F * edge));
      }
      stage.shiftX = home;
   }

   private void seam(Stage stage, float gone) {
      float strength = smooth(0.0F, 0.07F, gone) * (1.0F - smooth(0.12F, 0.4F, gone));
      if (strength <= 0.0F) {
         return;
      }
      int rows = (int) Math.ceil(stage.halfHeight) + 1;
      for (int row = -rows; row <= rows; row++) {
         int color = Theme.accent((row + rows) / (rows * 2.0F));
         stage.glow(0.0F, row, 0.1F, 2.4F, Stage.fade(color, 0.5F * strength));
         stage.box(-0.05F, row - 0.5F, 0.05F, row + 0.5F, 0.1F, Stage.fade(0xFFF4EEFF, strength));
      }
   }

   private float lamp(int index) {
      float since = this.time - this.lampsStart - index * 0.12F;
      return since < 0.0F || since > 0.05F && since < 0.09F ? 0.0F : 0.8F;
   }

   private void lamps(Stage stage, float apart) {
      float home = stage.shiftX;
      for (int i = 0; i < LAMPS.length; i++) {
         float x = LAMPS[i][0], y = LAMPS[i][1], on = this.lamp(i);
         stage.shiftX = home + (x < 0.0F ? -apart : apart);
         float z = this.light.lift(x, y);
         float[] around = this.light.at(x, y);
         int color = on > 0.0F ? 0xFFFFFFFF : Stage.tint(around[0] + 0.05F, around[1] + 0.05F, around[2] + 0.05F, 1.0F);
         stage.flat(x - 0.5F, y - 0.5F, x + 0.5F, y + 0.5F, z, stage.sheet.get(on > 0.0F ? "redstone_lamp_on" : "redstone_lamp"), color);
         if (on > 0.0F) {
            stage.glow(x, y, z, 2.4F, 0x55FFB460);
         }
      }
      stage.shiftX = home;
   }

   private void lever(Stage stage, float now, float apart) {
      float home = stage.shiftX, x = -14.5F, y = -6.5F, swing = smooth(LEVER - 0.05F, 0.1F, now) * 2.0F - 1.0F, angle = swing * 0.75F;
      stage.shiftX = home - apart;
      Sheet.Region base = stage.sheet.get("cobblestone").part(4, 5, 8, 6), stick = stage.sheet.get("lever").part(7, 6, 2, 10), tip = stage.sheet.get("lever").part(7, 6, 2, 2);
      float red = now < LEVER ? 0.0F : 0.3F;
      stage.cuboid(
         new float[] {x, y, 0.16F}, new float[] {0.32F, 0, 0}, new float[] {0, 0.42F, 0}, new float[] {0, 0, 0.16F}, new Sheet.Region[] {base, base, base, base, base, base},
         new float[] {0.75F, 0.5F, 0.5F, 0.5F, 0.6F, 0.42F}, 1.0F
      );
      float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle), size = 0.62F;
      stage.cuboid(
         new float[] {x, y + sin * size, 0.3F + cos * size}, new float[] {0.11F, 0, 0}, new float[] {0, sin * size, cos * size}, new float[] {0, -cos * 0.11F, sin * 0.11F},
         new Sheet.Region[] {stick, stick, stick, stick, tip, tip}, new float[] {0.95F, 0.95F, 0.75F, 0.75F, 1.0F, 0.6F}, 1.0F
      );
      if (red > 0.0F) {
         stage.glow(x, y + sin * size * 2.0F, 1.0F, 1.6F, Stage.fade(0xFFFF2A0A, red));
      }
      stage.shiftX = home;
   }

   private void words(GuiGraphicsExtractor graphics, Stage stage, float alpha) {
      if (alpha <= 0.03F) {
         return;
      }
      float small = Math.max(1.0F, stage.scale * 0.074F), large = stage.scale * LETTER, middle = stage.x(0.0F, 0.0F);
      this.text(graphics, WELCOME, middle, stage.y(Math.min(10.35F, stage.lookY + (stage.height / 2.0F - 8.0F) / stage.scale), 0.0F), small * 1.7F, Stage.fade(0xFFE9EDF3, smooth(this.welcome, 0.35F, this.time) * alpha));
      float swept = this.time - this.shine, place = (swept > 0.0F ? swept % SHINE_AGAIN : -1.0F) / SHINE * (this.nameHalf * 2.0F + 4.0F) - this.nameHalf - 2.0F;
      for (int i = 0; i < NAME.length(); i++) {
         float falling = (this.time - this.nameStart - i * STAMP) / FALLING, landed = this.time - this.lands(i);
         if (falling <= 0.0F) {
            break;
         }
         float part = Math.min(1.0F, falling), squash = landed > 0.0F ? (float) (Math.exp(-landed * 16.0F) * Math.cos(landed * 40.0F)) * 0.14F : 0.0F;
         float grown = large * (1.0F + (1.0F - part * part) * 1.8F - squash), glint = Math.max(0.0F, 1.0F - Math.abs(this.letters[i] - place) / 1.7F), hot = landed < 0.0F ? 1.0F : (float) Math.exp(-landed * 7.0F);
         int accent = Theme.accent((i + 0.5F) / NAME.length());
         int color = mix(mix(0xFFB4BBC7, accent, hot * 0.85F), 0xFFFFFFFF, glint);
         this.text(graphics, NAME.substring(i, i + 1), stage.x(this.letters[i], 0.0F), stage.y(NAME_Y, 0.0F), grown, Stage.fade(color, part * part * alpha));
      }
      this.text(graphics, TAGLINE, middle, stage.y(-0.35F, 0.0F), small, Stage.fade(0xFFC4CAD3, smooth(this.shine, 0.4F, this.time) * alpha));      float splash = this.time - this.optimized;
      if (splash > 0.0F) {
         float pop = Math.min(1.0F, splash / 0.14F) + 0.35F * (float) (Math.exp(-splash * 9.0F) * Math.sin(splash * 20.0F)), beat = 1.0F - Math.abs((float) Math.sin(this.time * Math.PI * 2.0F)) * 0.06F;
         graphics.pose().pushMatrix();
         graphics.pose().translate(stage.x(9.6F, 1.6F), stage.y(Title.BOTTOM + 0.15F, 1.6F));
         graphics.pose().rotate((float) (-Math.PI / 9.0));
         graphics.pose().scale(pop * beat, pop * beat);
         this.text(graphics, OPTIMIZED, 0.0F, 0.0F, stage.scale * 0.125F, Stage.fade(0xFFFFFF00, alpha));
         graphics.pose().popMatrix();
      }
      if (this.time > 1.4F) {
         Component hint = Component.translatable("titanium.intro.skip");
         int color = Stage.fade(0xFF8F99A8, smooth(1.4F, 0.6F, this.time) * 0.6F * alpha);
         if (color >>> 24 > 8) {
            graphics.text(this.minecraft.font, hint, stage.width - this.minecraft.font.width(hint) - 6, stage.height - 14, color, false);
         }
      }
   }

   private static int mix(int from, int to, float part) {
      int result = 0xFF;
      for (int shift = 16; shift >= 0; shift -= 8) {
         int a = from >> shift & 255, b = to >> shift & 255;
         result = result << 8 | Math.clamp(Math.round(a + (b - a) * part), 0, 255);
      }
      return result;
   }

   private void text(GuiGraphicsExtractor graphics, String text, float middleX, float middleY, float scale, int color) {
      if (color >>> 24 < 8) {
         return;
      }
      graphics.pose().pushMatrix();
      graphics.pose().translate(middleX, middleY);
      graphics.pose().scale(scale, scale);
      graphics.pose().translate(-this.minecraft.font.width(text) / 2.0F, -4.0F);
      graphics.text(this.minecraft.font, text, 0, 0, color, true);
      graphics.pose().popMatrix();
   }

   @Override
   public void tick() {
      if (this.leaving >= 0.0F && this.time - this.leaving >= LEAVE) {
         this.minecraft.gui.setOverlay(null);
      }
   }
}
