package dev.titanium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import dev.titanium.bench.Benchmark;
import dev.titanium.computer.Computer;
import dev.titanium.core.TitaniumCore;
import dev.titanium.vulkan.TitaniumVulkan;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Shaders {
   public static final String BUILT_IN = "titanium_light";
   private static final String BUILT_IN_PATH = "assets/titanium/shaderpacks/";
   private static final Path FOLDER = FabricLoader.getInstance().getGameDir().resolve("shaderpacks");
   private static final Path SELECTION = FabricLoader.getInstance().getConfigDir().resolve("titanium-shaders.properties");
   private static final String PACK_KEY = "pack";
   private static String selected;
   private static PackFiles files;
   private static PackOptions options;
   private static PackRenderer renderer;
   private static String dimension;
   private static String failure;
   private static boolean stale = true;
   private static boolean active;

   private Shaders() {
   }

   public static boolean isActive() {
      return active;
   }

   public static PackRenderer renderer() {
      return renderer;
   }

   public static boolean isSupported() {
      return TitaniumVulkan.shaderPacks() && !TitaniumCore.SODIUM && multidraw();
   }

   public static boolean multidraw() {
      DeviceInfo device = RenderSystem.getDevice().getDeviceInfo();
      return device.limits().maxDrawIndirectDrawCount() > 0 && device.features().nonZeroFirstInstance() && !device.hintsAndWorkarounds().multiDrawIndirectHasKnownIssues();
   }

   public static Path folder() {
      return FOLDER;
   }

   public static String failure() {
      return failure;
   }

   public static List<String> problems() {
      return renderer == null ? List.of() : renderer.pack.problems;
   }

   public static String selected() {
      if (selected == null) {
         Properties properties = read(SELECTION);
         selected = properties.getProperty(PACK_KEY, "");
      }
      return selected;
   }

   public static List<String> packs() {
      List<String> result = new ArrayList<>();
      result.add(BUILT_IN);
      if (Files.isDirectory(FOLDER)) {
         try (Stream<Path> entries = Files.list(FOLDER)) {
            entries.filter(PackFiles::isPack).map(path -> path.getFileName().toString()).sorted(String.CASE_INSENSITIVE_ORDER).forEach(result::add);
         } catch (IOException e) {
            TitaniumCore.LOGGER.warn("The shaderpacks folder cannot be read", e);
         }
      }
      return result;
   }

   public static void select(String pack) {
      if (!pack.equals(selected()) || files == null && failure != null) {
         selected = pack;
         Properties properties = new Properties();
         properties.setProperty(PACK_KEY, pack);
         write(SELECTION, properties);
         files = null;
         options = null;
         failure = null;
         stale = true;
      }
   }

   public static PackFiles files() {
      if (files == null && failure == null && !selected().isEmpty()) {
         try {
            files = PackFiles.open(location(selected()));
            options = new PackOptions();
            options.scan(files);
            Map<String, String> values = new LinkedHashMap<>();
            Properties saved = read(optionsFile());
            saved.stringPropertyNames().forEach(name -> values.put(name, saved.getProperty(name)));
            options.load(values);
         } catch (IOException | RuntimeException e) {
            fail(e);
         }
      }
      return files;
   }

   public static PackOptions options() {
      files();
      return options;
   }

   public static PackMenu menu() {
      if (files() == null) {
         return null;
      }
      Map<String, String> all = macros();
      all.putAll(options.macros());
      return new PackMenu(files, options, PackProperties.read(files, "shaders.properties", all), Minecraft.getInstance().options.languageCode);
   }

   private static Path location(String pack) throws IOException {
      if (pack.equals(BUILT_IN)) {
         return FabricLoader.getInstance().getModContainer(TitaniumCore.ID).flatMap(mod -> mod.findPath(BUILT_IN_PATH + BUILT_IN))
            .orElseThrow(() -> new IOException("The built-in shader pack is missing"));
      }
      Path path = FOLDER.resolve(pack).normalize();
      if (!path.startsWith(FOLDER)) {
         throw new IOException("The shader pack is outside of the shaderpacks folder");
      }
      return path;
   }

   private static Path optionsFile() {
      return FOLDER.resolve(selected() + ".txt");
   }

   public static void applyOptions() {
      Properties properties = new Properties();
      properties.putAll(options.changes());
      write(optionsFile(), properties);
      failure = null;
      stale = true;
   }

   public static void refresh() {
      files = null;
      options = null;
      failure = null;
      stale = true;
   }

   private static Properties read(Path path) {
      Properties result = new Properties();
      if (Files.isRegularFile(path)) {
         try (var reader = Files.newBufferedReader(path)) {
            result.load(reader);
         } catch (IOException | IllegalArgumentException e) {
            TitaniumCore.LOGGER.warn("{} cannot be read", path, e);
         }
      }
      return result;
   }

   private static void write(Path path, Properties properties) {
      try {
         Files.createDirectories(path.getParent());
         try (var writer = Files.newBufferedWriter(path)) {
            properties.store(writer, null);
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("{} cannot be written", path, e);
      }
   }

   public static void beginFrame(int width, int height) {
      active = false;
      Minecraft minecraft = Minecraft.getInstance();
      if (selected().isEmpty() || failure != null || minecraft.level == null || minecraft.player == null || Benchmark.isActive() || !isSupported()) {
         if (renderer != null) {
            close();
            stale = true;
         }
         ColorSplit.want(false);
         return;
      }
      String current = minecraft.level.dimension().identifier().toString();
      if (stale || renderer == null || renderer.width != width || renderer.height != height || !current.equals(dimension)) {
         stale = false;
         dimension = current;
         load(minecraft, width, height);
      }
      active = renderer != null;
      ColorSplit.want(active);
   }

   private static void load(Minecraft minecraft, int width, int height) {
      close();
      if (files() == null) {
         return;
      }
      BlockIds ids = null;
      try {
         long start = System.nanoTime();
         ShaderPack pack = new ShaderPack(selected(), files, options, dimension, macros(), Biomes.constants(minecraft.level));
         ids = new BlockIds(PackProperties.read(files, "block.properties", pack.macros), PackProperties.read(files, "item.properties", pack.macros));
         renderer = new PackRenderer(pack, ids, width, height);
         TitaniumCore.LOGGER.info("Shader pack {} loaded in {} ms with {} programs", selected(), (System.nanoTime() - start) / 1_000_000L, pack.all().size());
         pack.problems.forEach(problem -> TitaniumCore.LOGGER.warn("Shader pack {}: {}", selected(), problem));
      } catch (RuntimeException e) {
         if (ids != null && renderer == null) {
            ids.close();
         }
         PackTexture.closeAll();
         fail(e);
      }
   }

   public static void fail(Exception e) {
      TitaniumCore.LOGGER.error("The shader pack {} cannot be used", selected(), e);
      failure = e.getMessage() == null ? e.toString() : e.getMessage();
      active = false;
      Minecraft minecraft = Minecraft.getInstance();
      Component message = Component.translatable("titanium.shaders.failed", selected(), failure);
      minecraft.schedule(() -> {
         if (minecraft.player != null) {
            minecraft.player.sendSystemMessage(message);
         }
      });
   }

   private static Map<String, String> macros() {
      Map<String, String> result = new LinkedHashMap<>();
      result.put("MC_VERSION", version());
      result.put("MC_GL_VERSION", "460");
      result.put("MC_GLSL_VERSION", "460");
      result.put(switch (Computer.chosen()) {
         case WINDOWS -> "MC_OS_WINDOWS";
         case MACOS -> "MC_OS_MAC";
         case LINUX -> "MC_OS_LINUX";
         case null -> "MC_OS_UNKNOWN";
      }, "");
      String vendor = RenderSystem.getDevice().getDeviceInfo().vendorName().toUpperCase(Locale.ROOT);
      String known = vendor.contains("INTEL") ? "INTEL" : vendor.contains("NVIDIA") ? "NVIDIA" : vendor.contains("AMD") ? "AMD" : "OTHER";
      result.put("MC_GL_VENDOR_" + known, "");
      result.put(known.equals("NVIDIA") ? "MC_GL_RENDERER_GEFORCE" : known.equals("AMD") ? "MC_GL_RENDERER_RADEON" : "MC_GL_RENDERER_" + known, "");
      result.put("MC_RENDER_QUALITY", "1.0");
      result.put("MC_SHADOW_QUALITY", "1.0");
      result.put("MC_HAND_DEPTH", "0.125");
      RenderStage.define(result);
      return result;
   }

   private static String version() {
      String[] parts = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString().split("[^0-9]+");
      int result = 0;
      for (int i = 0; i < 3; i++) {
         result = result * 100 + (i < parts.length && !parts[i].isEmpty() ? Integer.parseInt(parts[i]) : 0);
      }
      return Integer.toString(result);
   }

   public static void close() {
      active = false;
      if (renderer != null) {
         renderer.close();
         renderer = null;
      }
   }
}
