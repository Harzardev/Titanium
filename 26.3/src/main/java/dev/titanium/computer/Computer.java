package dev.titanium.computer;

import dev.titanium.core.TitaniumCore;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

public enum Computer {
   WINDOWS,
   LINUX,
   MACOS;

   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("titanium-computer.properties");
   private static Computer chosen;
   private static boolean loaded;

   private static String owner() {
      return Integer.toHexString(System.getProperty("user.home", "").hashCode());
   }

   public static Computer chosen() {
      if (!loaded) {
         loaded = true;
         if (Files.isRegularFile(FILE)) {
            Properties stored = new Properties();
            try (Reader reader = Files.newBufferedReader(FILE)) {
               stored.load(reader);
               for (Computer computer : values()) {
                  if (computer.id().equals(stored.getProperty("system")) && owner().equals(stored.getProperty("owner"))) {
                     chosen = computer;
                  }
               }
            } catch (IOException | IllegalArgumentException e) {
               TitaniumCore.LOGGER.warn("The chosen system cannot be read", e);
            }
         }
      }
      return chosen;
   }

   public static boolean is(Computer computer) {
      return chosen() == computer;
   }

   public String id() {
      return this.name().toLowerCase(Locale.ROOT);
   }

   public Component title() {
      return Component.translatable("titanium.computer." + this.id());
   }

   public void choose() {
      loaded = true;
      chosen = this;
      Properties stored = new Properties();
      stored.setProperty("system", this.id());
      stored.setProperty("owner", owner());
      try {
         Files.createDirectories(FILE.getParent());
         try (Writer writer = Files.newBufferedWriter(FILE)) {
            stored.store(writer, null);
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The chosen system cannot be saved", e);
      }
   }

   public Path data() {
      Path home = Path.of(System.getProperty("user.home", "."));
      String base = switch (this) {
         case WINDOWS -> System.getenv("LOCALAPPDATA");
         case LINUX -> System.getenv("XDG_DATA_HOME");
         case MACOS -> null;
      };
      if (base != null && !base.isBlank()) {
         return Path.of(base).resolve("Titanium");
      }
      return switch (this) {
         case WINDOWS -> home.resolve("AppData").resolve("Local").resolve("Titanium");
         case LINUX -> home.resolve(".local").resolve("share").resolve("Titanium");
         case MACOS -> home.resolve("Library").resolve("Application Support").resolve("Titanium");
      };
   }
}
