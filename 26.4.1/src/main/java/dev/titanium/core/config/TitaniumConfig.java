package dev.titanium.core.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TitaniumConfig {
   private static final Logger LOGGER = LoggerFactory.getLogger("Titanium");
   private static volatile TitaniumConfig instance;
   private final Path path;
   private final boolean[] flags = new boolean[Option.values().length];

   private TitaniumConfig(Path path) {
      this.path = path;
      for (Option option : Option.values()) {
         this.flags[option.ordinal()] = option.defaultValue;
      }
   }

   public static TitaniumConfig get() {
      TitaniumConfig config = instance;
      if (config == null) {
         synchronized (TitaniumConfig.class) {
            config = instance;
            if (config == null) {
               config = load(FabricLoader.getInstance().getConfigDir().resolve("titanium.properties"));
               instance = config;
            }
         }
      }
      return config;
   }

   public static TitaniumConfig load(Path path) {
      TitaniumConfig config = new TitaniumConfig(path);
      config.load();
      return config;
   }

   public boolean isEnabled(Option option) {
      return this.flags[option.ordinal()];
   }

   public void set(Option option, boolean value) {
      this.flags[option.ordinal()] = value;
      Properties properties = new Properties();
      for (Option other : Option.values()) {
         properties.setProperty(other.key, Boolean.toString(this.flags[other.ordinal()]));
      }
      this.save(properties);
   }

   public Map<String, Boolean> snapshot() {
      Map<String, Boolean> result = new TreeMap<>();
      for (Option option : Option.values()) {
         result.put(option.key, this.flags[option.ordinal()]);
      }
      return result;
   }

   private void load() {
      Properties properties = new Properties();
      if (Files.isRegularFile(this.path)) {
         try (Reader reader = Files.newBufferedReader(this.path)) {
            properties.load(reader);
         } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Could not read {}, using defaults", this.path, e);
         }
      }
      boolean complete = true;
      for (Option option : Option.values()) {
         String stored = properties.getProperty(option.key);
         complete &= stored != null;
         boolean value = this.parse(option, stored, option.defaultValue);
         this.flags[option.ordinal()] = this.parse(option, System.getProperty("titanium." + option.key), value);
      }
      if (!complete) {
         this.save(properties);
      }
   }

   private boolean parse(Option option, String text, boolean fallback) {
      if (text == null) {
         return fallback;
      }
      String value = text.trim();
      if (value.equalsIgnoreCase("true")) {
         return true;
      }
      if (value.equalsIgnoreCase("false")) {
         return false;
      }
      LOGGER.warn("Ignoring invalid value '{}' for {}, using {}", value, option.key, fallback);
      return fallback;
   }

   private void save(Properties existing) {
      Properties properties = new Properties();
      for (Option option : Option.values()) {
         properties.setProperty(option.key, existing.getProperty(option.key, Boolean.toString(option.defaultValue)));
      }
      try {
         Files.createDirectories(this.path.getParent());
         try (Writer writer = Files.newBufferedWriter(this.path)) {
            properties.store(writer, "Titanium");
         }
      } catch (IOException e) {
         LOGGER.warn("Could not write {}", this.path, e);
      }
   }
}
