package dev.titanium.items;

import dev.titanium.qol.QualityOfLife;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

public final class Preview {
   private Preview() {
   }

   record Contents(ItemStack owner, ItemContainerContents items) implements TooltipComponent {
   }

   record Drawing(MapId id, MapItemSavedData data) implements TooltipComponent {
   }

   public static void register() {
      ClientTooltipComponentCallback.EVENT.register(component -> switch (component) {
         case Contents contents -> new ContentsTooltip(contents);
         case Drawing drawing -> new MapTooltip(drawing);
         default -> null;
      });
   }

   public static Optional<TooltipComponent> of(ItemStack stack) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft == null || !minecraft.isSameThread() || stack.isEmpty()) {
         return Optional.empty();
      }
      ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
      if (contents != null && contents.nonEmptyItems().iterator().hasNext() && isShown(QualityOfLife.ITEM_PREVIEW.get(), minecraft)) {
         return Optional.of(new Contents(stack, contents));
      }
      MapId map = stack.get(DataComponents.MAP_ID);
      if (map != null && minecraft.level != null && QualityOfLife.MAP_PREVIEW.on()) {
         MapItemSavedData data = minecraft.level.getMapData(map);
         return data == null ? Optional.empty() : Optional.of(new Drawing(map, data));
      }
      return Optional.empty();
   }

   private static boolean isShown(QualityOfLife.Preview preview, Minecraft minecraft) {
      return preview == QualityOfLife.Preview.ALWAYS || preview == QualityOfLife.Preview.SHIFT && minecraft.hasShiftDown();
   }
}
