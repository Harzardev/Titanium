package dev.titanium.menus;

import com.mojang.blaze3d.platform.NativeImage;
import dev.titanium.core.TitaniumCore;
import dev.titanium.ui.Painted;
import dev.titanium.ui.Quads;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.IntBuffer;
import java.util.function.Consumer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

final class Pictures {
   private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("titanium-pictures");
   private static final long LARGEST_FILE = 64L << 20;
   private static final int LARGEST_SIDE = 4096;
   private static final long UNUSED_MILLIS = 20000L;
   private static final Map<String, Picture> LOADED = new HashMap<>();
   private static final Quads QUADS = new Quads();

   private static final class Picture {
      private final Painted painted = new Painted("Titanium menu picture");
      private volatile NativeImage image;
      private volatile boolean broken;
      private long used = Util.getMillis();
   }

   private Pictures() {
   }

   static boolean isPicture(Path file) {
      String name = file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
      return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
   }

   static List<String> names() {
      if (!Files.isDirectory(FOLDER)) {
         return List.of();
      }
      try (Stream<Path> files = Files.list(FOLDER)) {
         return files.filter(Pictures::isPicture).map(file -> file.getFileName().toString()).sorted(String.CASE_INSENSITIVE_ORDER).toList();
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The menu pictures cannot be listed", e);
         return List.of();
      }
   }

   static void add(Path file, Consumer<String> done) {
      Minecraft minecraft = Minecraft.getInstance();
      Util.ioPool().execute(() -> {
         String name = null;
         try {
            if (isPicture(file) && Files.isRegularFile(file) && Files.size(file) <= LARGEST_FILE) {
               Files.createDirectories(FOLDER);
               Path copy = FOLDER.resolve(file.getFileName().toString());
               if (!copy.toAbsolutePath().normalize().equals(file.toAbsolutePath().normalize())) {
                  Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
               }
               name = copy.getFileName().toString();
            }
         } catch (IOException e) {
            TitaniumCore.LOGGER.warn("The menu picture {} cannot be copied", file.getFileName(), e);
         }
         String result = name;
         minecraft.execute(() -> {
            if (result != null) {
               forget(result);
            }
            done.accept(result);
         });
      });
   }

   private static void forget(String name) {
      Picture old = LOADED.remove(name);
      if (old != null) {
         NativeImage image = old.image;
         old.image = null;
         if (image != null) {
            image.close();
         }
         old.painted.close();
      }
   }

   static boolean isReady(String name) {
      Picture picture = get(name);
      if (picture == null) {
         return false;
      }
      picture.used = Util.getMillis();
      NativeImage image = picture.image;
      if (image != null) {
         picture.image = null;
         picture.painted.paint(image);
         image.close();
      }
      return picture.painted.isReady();
   }

   static boolean isBroken(String name) {
      Picture picture = get(name);
      return picture == null || picture.broken;
   }

   private static Picture get(String name) {
      if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) {
         return null;
      }
      Picture picture = LOADED.get(name);
      if (picture == null) {
         picture = new Picture();
         LOADED.put(name, picture);
         Picture target = picture;
         Util.ioPool().execute(() -> read(FOLDER.resolve(name), target));
      }
      return picture;
   }

   static void clean() {
      if (LOADED.size() > 1) {
         long now = Util.getMillis();
         LOADED.values().removeIf(picture -> {
            if (now - picture.used < UNUSED_MILLIS || picture.image != null || !picture.painted.isReady()) {
               return false;
            }
            picture.painted.close();
            return true;
         });
      }
   }

   private static void read(Path file, Picture target) {
      ByteBuffer data = null;
      try (MemoryStack stack = MemoryStack.stackPush()) {
         byte[] bytes = Files.readAllBytes(file);
         data = MemoryUtil.memAlloc(bytes.length);
         IntBuffer width = stack.mallocInt(1), height = stack.mallocInt(1), parts = stack.mallocInt(1);
         ByteBuffer pixels = STBImage.stbi_load_from_memory(data.put(bytes).flip(), width, height, parts, 4);
         if (pixels == null) {
            throw new IOException(STBImage.stbi_failure_reason());
         }
         target.image = smaller(new NativeImage(NativeImage.Format.RGBA, width.get(0), height.get(0), true, MemoryUtil.memAddress(pixels)));
      } catch (IOException | RuntimeException e) {
         target.broken = true;
         TitaniumCore.LOGGER.warn("The menu picture {} cannot be read", file.getFileName(), e);
      } finally {
         MemoryUtil.memFree(data);
      }
   }

   private static NativeImage smaller(NativeImage image) {
      var window = Minecraft.getInstance().getWindow();
      int fitting = Math.min(image.getWidth() / Math.max(1, window.getScreenWidth()), image.getHeight() / Math.max(1, window.getScreenHeight()));
      int needed = (Math.max(image.getWidth(), image.getHeight()) + LARGEST_SIDE - 1) / LARGEST_SIDE;
      int step = Math.max(fitting, needed);
      if (step <= 1) {
         return image;
      }
      int width = Math.max(1, image.getWidth() / step), height = Math.max(1, image.getHeight() / step);
      NativeImage result = new NativeImage(width, height, false);
      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int alpha = 0, red = 0, green = 0, blue = 0;
            for (int i = 0; i < step * step; i++) {
               int color = image.getPixel(Math.min(image.getWidth() - 1, x * step + i % step), Math.min(image.getHeight() - 1, y * step + i / step));
               alpha += color >>> 24;
               red += color >> 16 & 255;
               green += color >> 8 & 255;
               blue += color & 255;
            }
            int count = step * step;
            result.setPixel(x, y, alpha / count << 24 | red / count << 16 | green / count << 8 | blue / count);
         }
      }
      image.close();
      return result;
   }

   static void draw(GuiGraphicsExtractor graphics, String name, int width, int height, float alpha) {
      Picture picture = get(name);
      if (picture == null || !picture.painted.isReady() || width <= 0 || height <= 0) {
         return;
      }
      float scale = Math.max(width / (float) picture.painted.width(), height / (float) picture.painted.height());
      float across = width / scale / picture.painted.width() / 2.0F, down = height / scale / picture.painted.height() / 2.0F;
      QUADS.box(0.0F, 0.0F, width, height, 0.5F - across, 0.5F - down, 0.5F + across, 0.5F + down, Colors.fade(0xFFFFFFFF, alpha));
      QUADS.draw(graphics, picture.painted.setup());
   }
}
