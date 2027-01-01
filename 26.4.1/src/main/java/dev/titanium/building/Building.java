package dev.titanium.building;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.apps.Apps;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.ui.Theme;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class Building {
   private static final double REACH = 160.0;
   private static final int FIRST = 0xFF3FA7F5;
   private static final int SECOND = 0xFFF09A5B;
   private static final int BOX = 0xFF7C6CF2;
   private static final int PLACE = 0xFF5FD39A;
   private static KeyMapping key;
   private static boolean on;
   private static boolean pasting;
   private static Object world;
   static BlockPos first;
   static BlockPos second;
   static Clip clip;
   static boolean air;
   static ItemStack wanted = ItemStack.EMPTY;
   static ItemStack filling = ItemStack.EMPTY;

   private Building() {
   }

   public static void register(KeyMapping.Category category) {
      key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.building", InputConstants.KEY_B, category));
      ClientTickEvents.START_CLIENT_TICK.register(Building::tick);
      ClientTickEvents.END_CLIENT_TICK.register(Building::show);
      Edits.register();
   }

   static boolean isPossible(Minecraft minecraft) {
      IntegratedServer server = minecraft.getSingleplayerServer();
      return QualityOfLife.BUILDING.on() && server != null && !server.isPublished() && minecraft.player != null
         && minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
   }

   private static void tick(Minecraft minecraft) {
      if (minecraft.level != world) {
         world = minecraft.level;
         first = null;
         second = null;
         pasting = false;
         if (minecraft.level == null) {
            clip = null;
            on = false;
         }
      }
      while (key.consumeClick()) {
         if (minecraft.player == null || minecraft.gui.screen() != null || !QualityOfLife.EXTRAS.on()) {
            continue;
         }
         if (!isPossible(minecraft)) {
            minecraft.player.sendOverlayMessage(Component.translatable(QualityOfLife.BUILDING.on() ? "titanium.building.not_allowed" : "titanium.building.turned_off"));
         } else if (on) {
            pasting = false;
            minecraft.gui.setScreen(new BuildingScreen());
         } else {
            on = true;
         }
      }
      if (on && !isPossible(minecraft)) {
         on = false;
      }
      if (!on || minecraft.gui.screen() != null) {
         return;
      }
      boolean left = false, right = false, middle = false;
      while (minecraft.options.keyAttack.consumeClick()) {
         left = true;
      }
      while (minecraft.options.keyUse.consumeClick()) {
         right = true;
      }
      while (minecraft.options.keyPickItem.consumeClick()) {
         middle = true;
      }
      minecraft.options.keyAttack.setDown(false);
      minecraft.options.keyUse.setDown(false);
      if (!left && !right && !middle) {
         return;
      }
      if (pasting) {
         if (middle) {
            clip = clip.turned();
         } else if (left) {
            pasting = false;
         } else {
            BlockPos at = target(minecraft, true);
            if (at != null) {
               Edits.paste(clip, at, air);
               pasting = false;
            }
         }
         Apps.click();
         return;
      }
      BlockPos at = minecraft.player.isShiftKeyDown() ? minecraft.player.blockPosition() : target(minecraft, false);
      if (at != null && (left || right)) {
         if (left) {
            first = at;
         } else {
            second = at;
         }
         Apps.click();
      }
   }

   private static BlockPos target(Minecraft minecraft, boolean beside) {
      HitResult hit = minecraft.player.pick(REACH, 1.0F, false);
      if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
         return beside ? block.getBlockPos().relative(block.getDirection()) : block.getBlockPos();
      }
      return null;
   }

   static Region region() {
      return first == null || second == null ? null : Region.of(first, second);
   }

   static void paste() {
      pasting = clip != null;
   }

   static void leave() {
      on = false;
      first = null;
      second = null;
      pasting = false;
   }

   private static void show(Minecraft minecraft) {
      if (!on || minecraft.player == null) {
         return;
      }
      if (pasting) {
         BlockPos at = target(minecraft, true);
         if (at != null) {
            box(clip.at(at).box(), PLACE, 0x305FD39A);
         }
         return;
      }
      Region region = region();
      if (region != null) {
         box(region.box(), BOX, 0x247C6CF2);
      }
      if (first != null) {
         box(new AABB(first), FIRST, 0x403FA7F5);
      }
      if (second != null) {
         box(new AABB(second), SECOND, 0x40F09A5B);
      }
      BlockPos at = minecraft.gui.screen() == null ? target(minecraft, false) : null;
      if (at != null) {
         Gizmos.cuboid(new AABB(at).inflate(0.004), GizmoStyle.stroke(0xFFFFFFFF, 2.0F));
      }
   }

   private static void box(AABB box, int line, int fill) {
      AABB larger = box.inflate(0.01);
      Gizmos.cuboid(larger, GizmoStyle.strokeAndFill(line, 3.0F, fill));
      Gizmos.cuboid(larger, GizmoStyle.stroke(line & 0xFFFFFF | 0x60000000, 1.5F)).setAlwaysOnTop();
   }

   public static void extractHud(GuiGraphicsExtractor graphics) {
      Minecraft minecraft = Minecraft.getInstance();
      if (!on || minecraft.gui.screen() != null) {
         return;
      }
      Font font = minecraft.font;
      Region region = region();
      int percent = Edits.percent();
      Component title = percent >= 0 ? Component.translatable("titanium.building.working", percent)
         : pasting ? Component.translatable("titanium.building.paste.title", clip.width(), clip.height(), clip.depth())
         : region == null ? Component.translatable("titanium.building.title")
         : Component.translatable("titanium.building.size", region.width(), region.height(), region.depth(), String.format("%,d", region.blocks()));
      Component help = pasting ? Component.translatable("titanium.building.paste.help", minecraft.options.keyPickItem.getTranslatedKeyMessage())
         : Component.translatable("titanium.building.help", key.getTranslatedKeyMessage());
      int width = Math.max(font.width(title), font.width(help)) + 12, left = (graphics.guiWidth() - width) / 2;
      Theme.rounded(graphics, left, 4, left + width, 30, 0xC0101419);
      Theme.accentBar(graphics, left + 1, 4, left + width - 1, 5, 0.0F, 1.0F);
      for (Component line : List.of(title, help)) {
         int y = line == title ? 9 : 19;
         graphics.text(font, line, left + (width - font.width(line)) / 2, y, line == title ? Theme.TEXT : Theme.MUTED, false);
      }
      if (percent >= 0) {
         graphics.fill(left + 2, 28, left + 2 + (width - 4) * percent / 100, 29, Theme.GOOD);
      }
   }
}
