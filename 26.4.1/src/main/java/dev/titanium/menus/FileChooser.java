package dev.titanium.menus;

import dev.titanium.core.TitaniumCore;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.system.MemoryUtil;

final class FileChooser {
   private static SDL_DialogFileCallback callback;
   private static SDL_DialogFileFilter.Buffer filters;
   private static volatile boolean open;

   private FileChooser() {
   }

   static boolean open(String about, Consumer<Path> chosen, Runnable failed) {
      if (open) {
         return true;
      }
      Minecraft minecraft = Minecraft.getInstance();
      try {
         if (callback != null) {
            callback.free();
         }
         if (filters == null) {
            filters = SDL_DialogFileFilter.calloc(1);
            filters.get(0).name(MemoryUtil.memUTF8(about)).pattern(MemoryUtil.memUTF8("png;jpg;jpeg"));
         }
         callback = SDL_DialogFileCallback.create((data, files, filter) -> {
            open = false;
            if (files == 0L) {
               minecraft.execute(failed);
            } else {
               long first = MemoryUtil.memGetAddress(files);
               if (first != 0L) {
                  Path path = Path.of(MemoryUtil.memUTF8(first));
                  minecraft.execute(() -> chosen.accept(path));
               }
            }
         });
         open = true;
         SDLDialog.SDL_ShowOpenFileDialog(callback, 0L, minecraft.getWindow().handle(), filters, (CharSequence) null, false);
         return true;
      } catch (RuntimeException | LinkageError e) {
         open = false;
         TitaniumCore.LOGGER.warn("The file dialog cannot be opened", e);
         return false;
      }
   }
}
