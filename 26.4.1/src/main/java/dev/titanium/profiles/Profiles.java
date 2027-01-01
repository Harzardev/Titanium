package dev.titanium.profiles;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.titanium.core.config.Option;
import dev.titanium.core.config.Switches;
import dev.titanium.core.config.TitaniumConfig;
import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Setting;
import dev.titanium.shaders.PackOptions;
import dev.titanium.shaders.Shaders;
import dev.titanium.textures.BuiltInPack;
import dev.titanium.textures.TexturePack;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;

public enum Profiles {
   VIDEO,
   QUALITY_OF_LIFE;

   public static final int LONGEST_NAME = 24;
   private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("titanium-profiles");
   private static final String NAME = "profile.name";
   private static final String SHADER = "shader";
   private static final String PACK = "pack.";
   private final Map<String, Map<String, String>> saved = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
   private String selected = "";
   private boolean loaded;

   private String id() {
      return this.name().toLowerCase(Locale.ROOT);
   }

   private Path folder() {
      return FOLDER.resolve(this.id());
   }

   private Path selection() {
      return FOLDER.resolve(this.id() + ".selected");
   }

   private Path file(String name) {
      StringBuilder plain = new StringBuilder();
      for (char letter : name.toLowerCase(Locale.ROOT).toCharArray()) {
         plain.append(letter >= 'a' && letter <= 'z' || letter >= '0' && letter <= '9' ? letter : '_');
      }
      return this.folder().resolve(plain + "-" + Integer.toHexString(name.toLowerCase(Locale.ROOT).hashCode()) + ".properties");
   }

   private void load() {
      if (this.loaded) {
         return;
      }
      this.loaded = true;
      if (Files.isDirectory(this.folder())) {
         try (Stream<Path> files = Files.list(this.folder())) {
            for (Path file : files.filter(file -> file.toString().endsWith(".properties")).toList()) {
               this.read(file);
            }
         } catch (IOException e) {
            TitaniumCore.LOGGER.warn("The profiles cannot be read", e);
         }
      }
      try {
         if (Files.exists(this.selection())) {
            this.selected = Files.readString(this.selection()).trim();
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The selected profile cannot be read", e);
      }
   }

   private void read(Path file) {
      Properties stored = new Properties();
      try (Reader reader = Files.newBufferedReader(file)) {
         stored.load(reader);
      } catch (IOException | IllegalArgumentException e) {
         TitaniumCore.LOGGER.warn("The profile {} cannot be read", file.getFileName(), e);
         return;
      }
      Map<String, String> values = new TreeMap<>();
      stored.stringPropertyNames().forEach(key -> values.put(key, stored.getProperty(key)));
      String name = values.remove(NAME);
      if (name != null && !name.isBlank()) {
         this.saved.put(name, values);
      }
   }

   public List<String> names() {
      this.load();
      return new ArrayList<>(this.saved.keySet());
   }

   public boolean exists(String name) {
      this.load();
      return this.saved.containsKey(name.trim());
   }

   public String selected() {
      this.load();
      return this.saved.containsKey(this.selected) ? this.selected : "";
   }

   public boolean isChanged() {
      Map<String, String> values = this.saved.get(this.selected());
      return values != null && !values.equals(this.capture());
   }

   private void choose(String name) {
      this.selected = name;
      try {
         Files.createDirectories(FOLDER);
         Files.writeString(this.selection(), name);
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The selected profile cannot be saved", e);
      }
   }

   public boolean save(String text) {
      this.load();
      String name = text.trim();
      Map<String, String> values = this.capture();
      Properties stored = new Properties();
      stored.putAll(values);
      stored.setProperty(NAME, name);
      try {
         Files.createDirectories(this.folder());
         try (Writer writer = Files.newBufferedWriter(this.file(name))) {
            stored.store(writer, null);
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The profile {} cannot be saved", name, e);
         return false;
      }
      this.saved.remove(name);
      this.saved.put(name, values);
      this.choose(name);
      return true;
   }

   public void delete(String name) {
      this.saved.remove(name);
      if (name.equalsIgnoreCase(this.selected)) {
         this.choose("");
      }
      try {
         Files.deleteIfExists(this.file(name));
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The profile {} cannot be deleted", name, e);
      }
   }

   private Map<String, OptionInstance<?>> game() {
      Options options = Minecraft.getInstance().options;
      Map<String, OptionInstance<?>> result = new LinkedHashMap<>();
      if (this == QUALITY_OF_LIFE) {
         result.put("attackIndicator", options.attackIndicator());
         result.put("toggleSprint", options.toggleSprint());
         result.put("toggleCrouch", options.toggleCrouch());
         result.put("autoJump", options.autoJump());
         result.put("bobView", options.bobView());
         return result;
      }
      result.put("renderDistance", options.renderDistance());
      result.put("simulationDistance", options.simulationDistance());
      result.put("enableVsync", options.enableVsync());
      result.put("maxFps", options.framerateLimit());
      result.put("fullscreen", options.fullscreen());
      result.put("exclusiveFullscreen", options.exclusiveFullscreen());
      result.put("guiScale", options.guiScale());
      result.put("gamma", options.gamma());
      result.put("fov", options.fov());
      result.put("inactivityFpsLimit", options.inactivityFpsLimit());
      result.put("textureFiltering", options.textureFiltering());
      result.put("maxAnisotropyBit", options.maxAnisotropyBit());
      result.put("mipmapLevels", options.mipmapLevels());
      result.put("improvedFog", options.improvedFog());
      result.put("improvedTransparency", options.improvedTransparency());
      result.put("ao", options.ambientOcclusion());
      result.put("cutoutLeaves", options.cutoutLeaves());
      result.put("biomeBlendRadius", options.biomeBlendRadius());
      result.put("renderClouds", options.cloudStatus());
      result.put("cloudRange", options.cloudRange());
      result.put("particles", options.particles());
      result.put("entityShadows", options.entityShadows());
      result.put("entityDistanceScaling", options.entityDistanceScaling());
      result.put("weatherRadius", options.weatherRadius());
      result.put("vignette", options.vignette());
      result.put("chunkSectionFadeInTime", options.chunkSectionFadeInTime());
      result.put("prioritizeChunkUpdates", options.prioritizeChunkUpdates());
      result.put("menuBackgroundBlurriness", options.menuBackgroundBlurriness());
      result.put("showAutosaveIndicator", options.showAutosaveIndicator());
      return result;
   }

   private Map<String, String> capture() {
      Map<String, String> result = new TreeMap<>();
      this.game().forEach((key, option) -> result.put("game." + key, write(option)));
      for (Setting<?> setting : QualityOfLife.settings(this == VIDEO)) {
         result.put("qol." + setting.key, setting.text());
      }
      if (this == VIDEO) {
         result.put("game.graphicsPreset", write(Minecraft.getInstance().options.graphicsPreset()));
         TitaniumConfig.get().snapshot().forEach((key, value) -> result.put("titanium." + key, value.toString()));
         for (BuiltInPack pack : BuiltInPack.values()) {
            result.put(PACK + pack.id(), Boolean.toString(pack.isSelected()));
         }
         result.put(SHADER, Shaders.selected());
         PackOptions options = Shaders.selected().isEmpty() ? null : Shaders.options();
         if (options != null) {
            options.changes().forEach((key, value) -> result.put(SHADER + "." + key, value));
         }
      }
      return result;
   }

   public void apply(String name) {
      this.load();
      Map<String, String> values = this.saved.get(name);
      if (values == null) {
         return;
      }
      Minecraft minecraft = Minecraft.getInstance();
      if (this == VIDEO) {
         change(minecraft.options.graphicsPreset(), GraphicsPreset.CUSTOM);
      }
      this.game().forEach((key, option) -> read(option, values.get("game." + key)));
      if (this == VIDEO) {
         read(minecraft.options.graphicsPreset(), values.get("game.graphicsPreset"));
         this.game().forEach((key, option) -> read(option, values.get("game." + key)));
      }
      boolean redraw = false;
      for (Setting<?> setting : QualityOfLife.settings(this == VIDEO)) {
         String text = values.get("qol." + setting.key);
         if (text != null && !text.equals(setting.text())) {
            setting.change(text);
            redraw |= setting.key.startsWith("textures.") || setting.key.equals("picture.leaves");
         }
      }
      if (this == VIDEO) {
         this.applyVideo(values);
         if (redraw) {
            TexturePack.redraw();
         }
      }
      minecraft.options.save();
      QualityOfLife.save();
      this.choose(name);
   }

   private void applyVideo(Map<String, String> values) {
      for (Option option : Option.values()) {
         String text = values.get("titanium." + option.key);
         if (text != null && Boolean.parseBoolean(text) != option.on()) {
            TitaniumConfig.get().set(option, Boolean.parseBoolean(text));
         }
      }
      Switches.reset();
      String shader = values.getOrDefault(SHADER, "");
      if (shader.isEmpty() || Shaders.packs().contains(shader)) {
         Shaders.select(shader);
         PackOptions options = shader.isEmpty() ? null : Shaders.options();
         if (options != null) {
            Map<String, String> wanted = new LinkedHashMap<>();
            values.forEach((key, value) -> {
               if (key.startsWith(SHADER + ".")) {
                  wanted.put(key.substring(SHADER.length() + 1), value);
               }
            });
            if (!wanted.equals(options.changes())) {
               options.reset();
               options.load(wanted);
               Shaders.applyOptions();
            }
         }
      }
      for (BuiltInPack pack : BuiltInPack.values()) {
         String text = values.get(PACK + pack.id());
         if (text != null && Boolean.parseBoolean(text) != pack.isSelected()) {
            pack.select(Boolean.parseBoolean(text));
         }
      }
   }

   private static <T> String write(OptionInstance<T> option) {
      return option.codec().encodeStart(JsonOps.INSTANCE, option.get()).result().map(JsonElement::toString).orElse("");
   }

   private static <T> void read(OptionInstance<T> option, String text) {
      if (text == null || text.isEmpty()) {
         return;
      }
      try {
         option.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(text)).result().ifPresent(value -> change(option, value));
      } catch (RuntimeException e) {
         TitaniumCore.LOGGER.warn("A profile value cannot be read: {}", text, e);
      }
   }

   private static <T> void change(OptionInstance<T> option, T value) {
      if (!option.get().equals(value)) {
         option.set(value);
      }
   }
}
