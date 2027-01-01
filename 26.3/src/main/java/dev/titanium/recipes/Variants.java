package dev.titanium.recipes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class Variants {
   private static final Logger LOGGER = LoggerFactory.getLogger("Titanium");
   private static Object origin;
   private static List<ItemStack> known = List.of();

   private Variants() {
   }

   static void forget() {
      origin = null;
      known = List.of();
   }

   static List<ItemStack> all(Minecraft minecraft) {
      ClientLevel level = minecraft.level;
      if (level == null || minecraft.player == null) {
         return List.of();
      }
      if (origin != level.registryAccess()) {
         origin = level.registryAccess();
         known = collect(minecraft, level);
      }
      return known;
   }

   private static List<ItemStack> collect(Minecraft minecraft, ClientLevel level) {
      FeatureFlagSet features = level.enabledFeatures();
      Set<ItemStack> found = ItemStackLinkedSet.createTypeAndComponentsSet();
      boolean operator = minecraft.player.canUseGameMasterBlocks() && minecraft.options.operatorItemsTab().get();
      CreativeModeTab.ItemDisplayParameters parameters = new CreativeModeTab.ItemDisplayParameters(features, operator, level.registryAccess());
      for (CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
         if (tab.getType() != CreativeModeTab.Type.CATEGORY) {
            continue;
         }
         try {
            tab.buildContents(parameters);
            for (ItemStack stack : tab.getDisplayItems()) {
               if (!stack.isEmpty()) {
                  found.add(stack.copyWithCount(1));
               }
            }
         } catch (RuntimeException | LinkageError e) {
            LOGGER.debug("Titanium can't read the items of a creative tab", e);
         }
      }
      Set<Item> items = new HashSet<>();
      found.forEach(stack -> items.add(stack.getItem()));
      List<ItemStack> result = new ArrayList<>(found);
      for (Item item : BuiltInRegistries.ITEM) {
         if (item != Items.AIR && item.isEnabled(features) && !items.contains(item)) {
            result.add(new ItemStack(item));
         }
      }
      return List.copyOf(result);
   }
}
