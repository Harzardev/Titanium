package dev.titanium.recipes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class ModFiles {
   private static final Logger LOGGER = LoggerFactory.getLogger("Titanium");
   private static final String MINECRAFT = "minecraft";
   private static final String END = ".json";
   private static final String RECIPE = "recipe";
   private static final Set<String> OTHER = Set.of("recipes", "advancement", "advancements", "loot_tables", "tags", "loot_table", "worldgen", "structure", "dimension", "dimension_type", "function", "datapacks");

   record File(Identifier folder, JsonObject json) {
   }

   private ModFiles() {
   }

   private static List<Path> namespaces() {
      List<ModContainer> mods = new ArrayList<>(FabricLoader.getInstance().getAllMods());
      mods.sort(Comparator.comparing(mod -> mod.getMetadata().getId().equals(MINECRAFT) ? 0 : 1));
      List<Path> found = new ArrayList<>();
      for (ModContainer mod : mods) {
         for (Path root : mod.getRootPaths()) {
            found.addAll(folders(root.resolve("data")));
         }
      }
      return found;
   }

   private static List<Path> folders(Path parent) {
      if (!Files.isDirectory(parent)) {
         return List.of();
      }
      try (Stream<Path> children = Files.list(parent)) {
         return children.filter(Files::isDirectory).toList();
      } catch (IOException | RuntimeException e) {
         LOGGER.debug("Titanium can't look into {}", parent, e);
         return List.of();
      }
   }

   private static String name(Path path) {
      String name = path.getFileName().toString();
      return name.endsWith("/") ? name.substring(0, name.length() - 1) : name;
   }

   static Map<Identifier, JsonObject> read(String folder) {
      Map<Identifier, JsonObject> found = new LinkedHashMap<>();
      for (Path namespace : namespaces()) {
         read(namespace.resolve(folder), name(namespace), found);
      }
      return found;
   }

   static List<File> unusualRecipes() {
      List<File> found = new ArrayList<>();
      for (Path namespace : namespaces()) {
         for (Path folder : folders(namespace)) {
            String name = name(folder);
            if (name.contains(RECIPE) && !OTHER.contains(name)) {
               if (!name.equals(RECIPE)) {
                  add(found, folder, name(namespace), name);
               }
            } else if (!OTHER.contains(name)) {
               for (Path inner : folders(folder)) {
                  if (name(inner).contains(RECIPE)) {
                     add(found, inner, name, name(inner));
                  }
               }
            }
         }
      }
      return found;
   }

   private static void add(List<File> found, Path folder, String namespace, String name) {
      Identifier type = Identifier.tryBuild(namespace, name);
      if (type != null) {
         Map<Identifier, JsonObject> files = new LinkedHashMap<>();
         read(folder, namespace, files);
         files.values().forEach(json -> found.add(new File(type, json)));
      }
   }

   private static void read(Path folder, String namespace, Map<Identifier, JsonObject> found) {
      if (!Files.isDirectory(folder)) {
         return;
      }
      try (Stream<Path> files = Files.walk(folder)) {
         files.filter(file -> file.toString().endsWith(END)).forEach(file -> {
            String path = folder.relativize(file).toString().replace('\\', '/');
            Identifier id = Identifier.tryBuild(namespace, path.substring(0, path.length() - END.length()));
            JsonObject json = id == null ? null : parse(file);
            if (json != null && isWanted(json)) {
               found.put(id, json);
            }
         });
      } catch (IOException | RuntimeException e) {
         LOGGER.debug("Titanium can't read {}", folder, e);
      }
   }

   private static JsonObject parse(Path file) {
      try (Reader reader = Files.newBufferedReader(file)) {
         return JsonParser.parseReader(reader) instanceof JsonObject json ? json : null;
      } catch (IOException | RuntimeException e) {
         LOGGER.debug("Titanium can't read {}", file, e);
         return null;
      }
   }

   private static boolean isWanted(JsonObject json) {
      JsonElement conditions = json.get(ResourceConditions.CONDITIONS_KEY);
      if (conditions == null) {
         return true;
      }
      try {
         return ResourceCondition.CONDITION_CODEC.parse(JsonOps.INSTANCE, conditions).result().map(condition -> condition.test(null)).orElse(true);
      } catch (RuntimeException e) {
         return true;
      }
   }
}
