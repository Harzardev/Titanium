package dev.titanium.qol;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.apps.Apps;
import dev.titanium.building.Building;
import dev.titanium.items.Preview;
import dev.titanium.menus.MenuEditor;
import dev.titanium.menus.Menus;
import dev.titanium.qol.display.Displays;
import dev.titanium.recipes.RecipeScreen;
import dev.titanium.setup.SetupScreen;
import dev.titanium.worlds.Backups;
import dev.titanium.ui.DisplayEditor;
import dev.titanium.ui.SettingsScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class Comfort {
   private Comfort() {
   }

   public static void register() {
      Displays.register();
      QualityOfLife.load();
      KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("titanium", "main"));
      Zoom.register(category);
      Apps.register(category);
      Preview.register();
      RecipeScreen.register(category);
      Building.register(category);
      Backups.register();
      Menus.load();
      MenuEditor.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.menus", InputConstants.KEY_F7, category));
      KeyMapping menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.menu", InputConstants.UNKNOWN.getValue(), category));
      KeyMapping editor = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.displays", InputConstants.UNKNOWN.getValue(), category));
      ClientTickEvents.END_CLIENT_TICK.register(minecraft -> keys(minecraft, menu, editor));
      ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> {
         QualityOfLife.save();
         Menus.finish();
      });
   }

   private static void keys(Minecraft minecraft, KeyMapping menu, KeyMapping editor) {
      SetupScreen.ask(minecraft);
      while (menu.consumeClick()) {
         minecraft.gui.setScreen(SettingsScreen.qualityOfLife(null));
      }
      while (MenuEditor.key.consumeClick()) {
         if (minecraft.gui.screen() == null) {
            MenuEditor.start();
         }
      }
      while (editor.consumeClick()) {
         if (QualityOfLife.EXTRAS.on()) {
            minecraft.gui.setScreen(new DisplayEditor(null));
         }
      }
   }
}
