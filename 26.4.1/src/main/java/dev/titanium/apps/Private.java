package dev.titanium.apps;

import dev.titanium.computer.Computer;
import dev.titanium.core.TitaniumCore;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Private {
   private static final Properties VALUES = new Properties();
   private static Path loaded;

   private Private() {
   }

   private static Path file() {
      Computer computer = Computer.chosen();
      return computer == null ? null : computer.data().resolve("private.properties");
   }

   public static synchronized String get(String key) {
      Path file = file();
      if (file != null && !file.equals(loaded)) {
         loaded = file;
         if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
               VALUES.load(reader);
            } catch (IOException | IllegalArgumentException e) {
               TitaniumCore.LOGGER.warn("The private settings cannot be read");
            }
         }
      }
      return VALUES.getProperty(key, "");
   }

   public static synchronized void set(String key, String value) {
      if (get(key).equals(value)) {
         return;
      }
      VALUES.setProperty(key, value);
      Path file = file();
      if (file == null) {
         return;
      }
      try {
         Files.createDirectories(file.getParent());
         try (Writer writer = Files.newBufferedWriter(file)) {
            VALUES.store(writer, null);
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The private settings cannot be saved");
      }
   }
}
