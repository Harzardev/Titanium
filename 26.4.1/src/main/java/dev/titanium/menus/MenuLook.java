package dev.titanium.menus;

import com.mojang.blaze3d.platform.NativeImage;
import dev.titanium.core.TitaniumCore;
import dev.titanium.textures.BuiltInPack;
import dev.titanium.ui.Theme;
import java.io.InputStream;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

public final class MenuLook {
   private static final Identifier INVENTORY = Identifier.withDefaultNamespace("textures/gui/container/inventory.png");
   private static final int[] TONES = {0, 20, 43, 55, 85, 139, 168, 198, 224, 255};
   private static final int[] COLORS = {0x2A313C, 0x232932, 0x161B22, 0x0C0F14, 0x1A1F27, 0x1E242D, 0x181D24, 0x12161C, 0x222933, 0x2F3743};
   private static final int GRAY_SPREAD = 10;
   private static final int PANEL = 198;
   private static final int LABEL = 0x404040;
   private static final int SHORTEST_EDGE = 90;
   private static volatile boolean active;

   private MenuLook() {
   }

   public static boolean isActive() {
      return active;
   }

   public static void reloaded() {
      active = BuiltInPack.MENUS.isSelected() && Minecraft.getInstance().getResourceManager().getResource(INVENTORY).filter(MenuLook::isBelow).isPresent();
   }

   private static boolean isFromUser(Resource resource) {
      return resource.sourcePackId().startsWith("file/");
   }

   private static boolean isBelow(Resource resource) {
      if (!isFromUser(resource)) {
         return true;
      }
      List<String> order = List.copyOf(Minecraft.getInstance().getResourcePackRepository().getSelectedIds());
      return order.indexOf(resource.sourcePackId()) < order.indexOf(BuiltInPack.MENUS.location().toString());
   }

   public static int label(int color) {
      return active && (color & 0xFFFFFF) == LABEL ? color & 0xFF000000 | Theme.TEXT & 0xFFFFFF : color;
   }

   public static int lighter(int color, int replacement) {
      return active ? replacement : color;
   }

   public static NativeImage texture(NativeImage image, Identifier location, Resource resource) {
      if (!location.getPath().startsWith("textures/gui/") || !isWanted(resource)) {
         return image;
      }
      NativeImage plain = plain(image, location, resource);
      if (!hasPanel(plain)) {
         if (plain != image) {
            plain.close();
         }
         return image;
      }
      if (plain != image) {
         image.close();
      }
      recolor(plain, false);
      topEdge(plain);
      return plain;
   }

   public static NativeImage sprite(NativeImage image, Identifier location, Resource resource) {
      String path = location.getPath();
      boolean container = path.contains("container/") && !path.contains("container/slot/");
      if (!container && !path.startsWith("recipe_book/") && !path.startsWith("advancements/tab_") && !path.startsWith("statistics/header") || !isWanted(resource)) {
         return image;
      }
      NativeImage plain = plain(image, location.withPath("textures/gui/sprites/" + path + ".png"), resource);
      if (plain != image) {
         image.close();
      }
      recolor(plain, path.contains("progress") || path.contains("bubbles") || path.contains("arrow"));
      return plain;
   }

   private static boolean isWanted(Resource resource) {
      return BuiltInPack.MENUS.isSelected() && !resource.sourcePackId().startsWith("titanium") && isBelow(resource);
   }

   private static NativeImage plain(NativeImage image, Identifier location, Resource resource) {
      if (!isFromUser(resource)) {
         return image;
      }
      List<Resource> all = Minecraft.getInstance().getResourceManager().getResourceStack(location);
      for (int i = all.size() - 1; i >= 0; i--) {
         if (!isFromUser(all.get(i))) {
            try (InputStream stream = all.get(i).open()) {
               return NativeImage.read(stream);
            } catch (IOException e) {
               TitaniumCore.LOGGER.warn("The original of {} cannot be read", location, e);
               return image;
            }
         }
      }
      return image;
   }

   private static boolean hasPanel(NativeImage image) {
      int panel = 0, filled = 0;
      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            int color = image.getPixel(x, y);
            if (color >>> 24 > 127) {
               filled++;
               panel += (color & 0xFFFFFF) == 0xC6C6C6 ? 1 : 0;
            }
         }
      }
      return panel * 25 > filled && filled > 0;
   }

   private static void recolor(NativeImage image, boolean filling) {
      int width = image.getWidth(), height = image.getHeight();
      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int color = image.getPixel(x, y);
            int alpha = color >>> 24, red = color >> 16 & 255, green = color >> 8 & 255, blue = color & 255;
            if (alpha == 0 || Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue)) > GRAY_SPREAD) {
               continue;
            }
            int tone = (red + green + blue) / 3;
            int target = filling && tone > PANEL + 12 ? Theme.accent(0.1F + 0.8F * (x + y) / (width + height)) : shade(tone);
            image.setPixel(x, y, alpha << 24 | target & 0xFFFFFF);
         }
      }
   }

   private static int shade(int tone) {
      int i = 0;
      while (i < TONES.length - 2 && tone > TONES[i + 1]) {
         i++;
      }
      float part = (tone - TONES[i]) / (float) (TONES[i + 1] - TONES[i]);
      int from = COLORS[i], to = COLORS[i + 1], result = 0;
      for (int shift = 16; shift >= 0; shift -= 8) {
         int a = from >> shift & 255, b = to >> shift & 255;
         result |= Math.round(a + (b - a) * part) << shift;
      }
      return result;
   }

   private static void topEdge(NativeImage image) {
      int edge = 0xFF000000 | COLORS[0];
      for (int y = 0; y < Math.min(4, image.getHeight()); y++) {
         int start = -1;
         for (int x = 0; x <= image.getWidth(); x++) {
            boolean on = x < image.getWidth() && image.getPixel(x, y) == edge;
            if (on && start < 0) {
               start = x;
            } else if (!on && start >= 0) {
               if (x - start >= SHORTEST_EDGE) {
                  for (int i = start; i < x; i++) {
                     image.setPixel(i, y, Theme.accent((i - start) / (float) (x - start - 1)));
                  }
                  return;
               }
               start = -1;
            }
         }
      }
   }
}
