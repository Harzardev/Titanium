package dev.titanium.qol.display;

import dev.titanium.apps.Apps;
import dev.titanium.apps.obs.Obs;
import dev.titanium.apps.web.SmallPlayer;
import dev.titanium.apps.web.Web;
import dev.titanium.bench.Benchmark;
import dev.titanium.building.Building;
import dev.titanium.qol.Clicks;
import dev.titanium.qol.Toggles;
import dev.titanium.ui.DisplayEditor;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class Displays {
   private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
   private static final List<Display> ALL = new ArrayList<>();

   private Displays() {
   }

   public static void register() {
      ALL.add(new FpsDisplay(Toggles.FPS));
      ALL.add(new ArmorDisplay(Toggles.ARMOR));
      ALL.add(new KeysDisplay(Toggles.KEYS));
      ALL.add(new EffectsDisplay(Toggles.EFFECTS));
      ALL.add(new TextDisplay(Toggles.CLICKS, "clicks", 0.0F, 0.12F, minecraft -> List.of(Clicks.attacks() + " | " + Clicks.uses() + " CPS"), () -> List.of("8 | 2 CPS")));
      ALL.add(new TextDisplay(Toggles.PING, "ping", 0.0F, 0.06F, Displays::ping, () -> List.of("24 ms")));
      ALL.add(new TextDisplay(Toggles.POSITION, "position", 0.0F, 0.2F, Displays::position, () -> List.of("XYZ 128 64 -320", text("titanium.direction.north"))));
      ALL.add(new TextDisplay(Toggles.CLOCK, "clock", 1.0F, 0.12F, minecraft -> List.of(LocalTime.now().format(CLOCK)), () -> List.of("21:45")));
      ALL.add(new TextDisplay(Toggles.HELD, "held", 0.5F, 0.72F, Displays::held, () -> List.of(text("titanium.display.held.sprint"))));
      ALL.add(new TextDisplay(Toggles.OBS, "obs", 1.0F, 0.0F, minecraft -> Obs.sign(), () -> List.of("\u25CF REC 0:42")));
      if (Web.isPacked()) {
         ALL.add(new SmallPlayer());
      }
      ALL.add(
         new GameDisplay(
            "hotbar", (w, h) -> new Display.Box(w / 2 - 91, h - 50, 182, 50),
            List.of(
               VanillaHudElements.HOTBAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR,
               VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.INFO_BAR_FOREGROUND,
               VanillaHudElements.HELD_ITEM_TOOLTIP
            )
         )
      );
      ALL.add(new GameDisplay("scoreboard", (w, h) -> new Display.Box(w - 101, h / 2 - 50, 100, 100), List.of(VanillaHudElements.SCOREBOARD)));
      ALL.add(new GameDisplay("boss", (w, h) -> new Display.Box(w / 2 - 91, 1, 182, 18), List.of(VanillaHudElements.BOSS_BAR)));
      ALL.add(new GameDisplay("icons", (w, h) -> new Display.Box(w - 76, 1, 75, 50), List.of(VanillaHudElements.MOB_EFFECTS)));
      ALL.add(new GameDisplay("message", (w, h) -> new Display.Box(w / 2 - 70, h - 76, 140, 14), List.of(VanillaHudElements.OVERLAY_MESSAGE)));
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("titanium", "displays"), Displays::extract);
   }

   public static List<Display> all() {
      return ALL;
   }

   private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
      Minecraft minecraft = Minecraft.getInstance();
      Building.extractHud(graphics);
      Apps.extractHud(graphics);
      if (minecraft.debugEntries.isOverlayVisible() || minecraft.gui.screen() instanceof DisplayEditor || Benchmark.isActive()) {
         return;
      }
      for (Display display : ALL) {
         if (display instanceof OwnDisplay own && own.isShown()) {
            own.extract(graphics, false);
         }
      }
   }

   private static String text(String key) {
      return Component.translatable(key).getString();
   }

   private static List<String> ping(Minecraft minecraft) {
      if (minecraft.hasSingleplayerServer() || minecraft.getConnection() == null) {
         return List.of();
      }
      PlayerInfo info = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
      return info == null ? List.of() : List.of(info.getLatency() + " ms");
   }

   private static List<String> position(Minecraft minecraft) {
      if (minecraft.showOnlyReducedInfo()) {
         return List.of();
      }
      BlockPos pos = minecraft.player.blockPosition();
      return List.of("XYZ " + pos.getX() + " " + pos.getY() + " " + pos.getZ(), text("titanium.direction." + minecraft.player.getDirection().getSerializedName()));
   }

   private static List<String> held(Minecraft minecraft) {
      List<String> result = new ArrayList<>();
      if (minecraft.options.toggleSprint().get() && minecraft.options.keySprint.isDown()) {
         result.add(text("titanium.display.held.sprint"));
      }
      if (minecraft.options.toggleCrouch().get() && minecraft.options.keyShift.isDown()) {
         result.add(text("titanium.display.held.sneak"));
      }
      return result;
   }
}
