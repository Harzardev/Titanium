package dev.titanium.apps;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.apps.obs.Obs;
import dev.titanium.apps.web.Videos;
import dev.titanium.apps.web.Web;
import dev.titanium.apps.web.WebScreen;
import dev.titanium.apps.web.WebWindow;
import dev.titanium.bench.Benchmark;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public final class Apps {
   public static KeyMapping discordKey;
   public static KeyMapping videoKey;
   public static KeyMapping clipKey;
   public static KeyMapping recordKey;

   private Apps() {
   }

   public static void register(KeyMapping.Category category) {
      if (Web.isPacked()) {
         discordKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.discord", InputConstants.KEY_F8, category));
         videoKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.video", InputConstants.KEY_F10, category));
      }
      clipKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.clip", InputConstants.KEY_F9, category));
      recordKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.record", InputConstants.UNKNOWN.getValue(), category));
      ClientTickEvents.END_CLIENT_TICK.register(Apps::tick);
      ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> {
         Obs.close();
         Web.quit();
      });
      Runtime.getRuntime().addShutdownHook(new Thread(Web::abandon, "Titanium Chromium end"));
      ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
         if (showsSide(screen)) {
            Hooks.side(screen);
            ScreenMouseEvents.allowMouseClick(screen).register((opened, event) -> {
               if (WebWindow.isOnSide(event.x(), event.y(), opened.width, opened.height)) {
                  click();
                  WebScreen.toggle(minecraft);
                  return false;
               }
               return true;
            });
            if (!(screen instanceof ChatScreen)) {
               ScreenKeyboardEvents.allowKeyPress(screen).register((opened, event) -> {
                  if (opened.getFocused() instanceof EditBox) {
                     return true;
                  }
                  if (Web.isOn() && isDiscordKey(event)) {
                     WebScreen.toggle(minecraft);
                     return false;
                  }
                  if (Web.isOn() && isVideoKey(event)) {
                     Videos.playOrPause(minecraft);
                     return false;
                  }
                  return true;
               });
            }
         }
      });
   }

   private static boolean showsSide(Screen screen) {
      return screen instanceof AbstractContainerScreen<?> || screen instanceof ChatScreen || screen instanceof PauseScreen;
   }

   public static boolean isDiscordKey(KeyEvent event) {
      return discordKey != null && discordKey.matches(event);
   }

   public static boolean isVideoKey(KeyEvent event) {
      return videoKey != null && videoKey.matches(event);
   }

   private static void tick(Minecraft minecraft) {
      while (discordKey != null && discordKey.consumeClick()) {
         WebScreen.toggle(minecraft);
      }
      while (videoKey != null && videoKey.consumeClick()) {
         Videos.playOrPause(minecraft);
      }
      while (clipKey.consumeClick()) {
         Obs.clip();
      }
      while (recordKey.consumeClick()) {
         Obs.record();
      }
      Web.tick();
      Obs.tick(minecraft);
      Benchmark.tick(minecraft);
   }

   public static void extractHud(GuiGraphicsExtractor graphics) {
      if (Minecraft.getInstance().gui.screen() == null) {
         WebWindow.extractSide(graphics, -1, -1);
         WebWindow.extractClosing(graphics);
      }
   }

   public static void click() {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
   }
}
