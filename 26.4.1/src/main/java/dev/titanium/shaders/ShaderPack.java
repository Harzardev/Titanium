package dev.titanium.shaders;

import dev.titanium.core.TitaniumCore;
import dev.titanium.shaders.glsl.GlslException;
import dev.titanium.shaders.glsl.Program;
import dev.titanium.shaders.glsl.Samplers;
import dev.titanium.shaders.glsl.SourceReader;
import dev.titanium.shaders.glsl.Stage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ShaderPack {
   private static final Map<String, String> FALLBACKS = Map.ofEntries(
      Map.entry("gbuffers_line", "gbuffers_basic"), Map.entry("gbuffers_textured", "gbuffers_basic"), Map.entry("gbuffers_textured_lit", "gbuffers_textured"),
      Map.entry("gbuffers_skybasic", "gbuffers_basic"), Map.entry("gbuffers_skytextured", "gbuffers_textured"), Map.entry("gbuffers_clouds", "gbuffers_textured"),
      Map.entry("gbuffers_terrain", "gbuffers_textured_lit"), Map.entry("gbuffers_terrain_solid", "gbuffers_terrain"),
      Map.entry("gbuffers_terrain_cutout", "gbuffers_terrain"), Map.entry("gbuffers_damagedblock", "gbuffers_terrain"),
      Map.entry("gbuffers_block", "gbuffers_terrain"), Map.entry("gbuffers_beaconbeam", "gbuffers_textured"), Map.entry("gbuffers_item", "gbuffers_textured_lit"),
      Map.entry("gbuffers_entities", "gbuffers_textured_lit"), Map.entry("gbuffers_entities_translucent", "gbuffers_entities"),
      Map.entry("gbuffers_lightning", "gbuffers_entities"), Map.entry("gbuffers_particles", "gbuffers_textured_lit"),
      Map.entry("gbuffers_particles_translucent", "gbuffers_particles"), Map.entry("gbuffers_armor_glint", "gbuffers_textured"),
      Map.entry("gbuffers_spidereyes", "gbuffers_textured"), Map.entry("gbuffers_hand", "gbuffers_textured_lit"),
      Map.entry("gbuffers_hand_water", "gbuffers_hand"), Map.entry("gbuffers_weather", "gbuffers_textured_lit"), Map.entry("gbuffers_water", "gbuffers_terrain"),
      Map.entry("shadow_solid", "shadow"), Map.entry("shadow_cutout", "shadow"), Map.entry("shadow_water", "shadow"), Map.entry("shadow_entities", "shadow"),
      Map.entry("shadow_block", "shadow")
   );
   private static final Pattern COMPUTE = Pattern.compile("(setup|begin|shadow|shadowcomp|prepare|deferred|composite|final)(\\d{0,2})(_[a-z])?");
   private static final Pattern PASS = Pattern.compile("(prepare|deferred|composite)(\\d{0,2})");
   private static final Pattern FORMAT = Pattern.compile("(\\w+?)Format");
   private static final Pattern CLEAR = Pattern.compile("(\\w+?)Clear");
   private static final Pattern CLEAR_COLOR = Pattern.compile("(\\w+?)ClearColor");
   private static final String DEFAULT_VERTEX = """
      #version 120
      varying vec2 texcoord;
      varying vec2 texCoord;
      varying vec4 color;
      varying vec4 glcolor;
      varying vec2 lmcoord;
      void main() {
         gl_Position = ftransform();
         texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
         texCoord = texcoord;
         lmcoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
         color = gl_Color;
         glcolor = gl_Color;
      }
      """;
   public final String name;
   public final PackFiles files;
   public final PackOptions options;
   public final PackProperties properties;
   public final PackUniforms uniforms;
   public final Map<String, String> macros;
   public final Map<String, String> formats = new LinkedHashMap<>();
   public final Map<String, Boolean> clears = new LinkedHashMap<>();
   public final Map<String, float[]> clearColors = new LinkedHashMap<>();
   public final List<String> problems = new ArrayList<>();
   private boolean compute;
   private final Map<String, Program> programs = new LinkedHashMap<>();
   private final Map<String, String> directives = new LinkedHashMap<>();

   public ShaderPack(String name, PackFiles files, PackOptions options, String dimension, Map<String, String> system, Map<String, double[]> constants) {
      this.name = name;
      this.files = files;
      this.options = options;
      this.macros = new LinkedHashMap<>(system);
      Map<String, String> all = new LinkedHashMap<>(system);
      all.putAll(options.macros());
      this.properties = PackProperties.read(files, "shaders.properties", all);
      this.uniforms = new PackUniforms(this.properties, constants);
      this.load(this.folder(dimension, all));
   }

   private String folder(String dimension, Map<String, String> all) {
      PackProperties dimensions = PackProperties.read(this.files, "dimension.properties", all);
      for (Map.Entry<String, String> entry : dimensions.startingWith("dimension.").entrySet()) {
         if (List.of(entry.getValue().split("\\s+")).contains(dimension) && this.files.hasFolder(entry.getKey())) {
            return entry.getKey() + "/";
         }
      }
      String numbered = switch (dimension) {
         case "minecraft:the_nether" -> "world-1";
         case "minecraft:the_end" -> "world1";
         default -> "world0";
      };
      if (this.files.hasFolder(numbered)) {
         return numbered + "/";
      }
      return "";
   }

   private void load(String folder) {
      SourceReader reader = new SourceReader(this.files, this.options, this.macros);
      Conditions conditions = new Conditions(this.options.macros());
      TreeSet<String> names = new TreeSet<>(FALLBACKS.keySet());
      names.addAll(FALLBACKS.values());
      names.add("final");
      for (String file : this.files.names()) {
         if (file.startsWith(folder) && file.endsWith(".fsh") && file.indexOf('/', folder.length()) < 0) {
            String candidate = file.substring(folder.length(), file.length() - 4);
            if (PASS.matcher(candidate).matches()) {
               names.add(candidate);
            }
         } else if (file.startsWith(folder) && file.endsWith(".csh") && file.indexOf('/', folder.length()) < 0
            && COMPUTE.matcher(file.substring(folder.length(), file.length() - 4)).matches() && this.enabled(conditions, folder, file.substring(folder.length(), file.length() - 4))) {
            this.compute = true;
         }
      }
      for (String program : names) {
         String path = folder + program;
         if (this.files.has(path + ".fsh") && this.enabled(conditions, folder, program)) {
            this.compile(reader, program, path);
         }
      }
      if (this.compute || this.programs.values().stream().anyMatch(program -> program.vertex.storesImages() || program.fragment.storesImages())) {
         this.problems.add("coloured block lights and other effects that need compute shaders");
      }
   }

   private boolean enabled(Conditions conditions, String folder, String program) {
      String condition = this.properties.get("program." + folder + program + ".enabled", this.properties.get("program." + program + ".enabled"));
      return condition == null || conditions.test(condition);
   }

   private void compile(SourceReader reader, String program, String path) {
      try {
         if (this.files.has(path + ".gsh")) {
            throw new GlslException(path + " needs a geometry shader");
         }
         boolean world = program.startsWith("gbuffers") || program.startsWith("shadow");
         SourceReader.Source vertexSource = reader.read(path + ".vsh");
         if (vertexSource == null) {
            vertexSource = reader.inline(path + ".vsh", DEFAULT_VERTEX);
         }
         Stage vertex = new Stage(vertexSource, true, world);
         Stage fragment = new Stage(reader.read(path + ".fsh"), false, world);
         Program result = new Program(program, vertex, fragment);
         this.programs.put(program, result);
         fragment.directives.forEach((key, value) -> this.directive(program, key, value));
         vertex.directives.forEach(this.directives::putIfAbsent);
      } catch (GlslException | RuntimeException e) {
         this.problems.add(program + ": " + e.getMessage());
         TitaniumCore.LOGGER.warn("Shader pack {}: {} cannot be used: {}", this.name, program, e.toString());
      }
   }

   private void directive(String program, String key, String value) {
      this.directives.putIfAbsent(key, value);
      Matcher format = FORMAT.matcher(key);
      if (format.matches()) {
         this.formats.put(buffer(format.group(1)), value);
         return;
      }
      Matcher clear = CLEAR.matcher(key);
      if (clear.matches()) {
         this.clears.put(buffer(clear.group(1)), value.equals("true"));
         return;
      }
      Matcher color = CLEAR_COLOR.matcher(key);
      if (color.matches()) {
         String[] parts = value.replaceAll("^\\s*vec4\\s*\\(|\\)\\s*$", "").split(",");
         float[] result = new float[4];
         try {
            for (int i = 0; i < 4; i++) {
               result[i] = Float.parseFloat(parts[Math.min(i, parts.length - 1)].trim());
            }
            this.clearColors.put(buffer(color.group(1)), result);
         } catch (NumberFormatException e) {
            TitaniumCore.LOGGER.warn("Shader pack {}: {} in {} is not a color", this.name, value, program);
         }
      }
   }

   private static String buffer(String name) {
      return Samplers.buffer(name);
   }

   public Program find(String program) {
      String current = program;
      while (current != null) {
         Program result = this.programs.get(current);
         if (result != null) {
            return result;
         }
         current = FALLBACKS.get(current);
      }
      return null;
   }

   public Program exact(String program) {
      return this.programs.get(program);
   }

   public List<Program> passes(String group) {
      List<Program> result = new ArrayList<>();
      for (int i = 0; i < 100; i++) {
         Program program = this.programs.get(i == 0 ? group : group + i);
         if (program != null) {
            result.add(program);
         }
      }
      return result;
   }

   public List<Program> worldPrograms() {
      return this.programs.values().stream().filter(program -> program.name.startsWith("gbuffers")).toList();
   }

   public List<Program> all() {
      return List.copyOf(this.programs.values());
   }

   public double number(String directive, double fallback) {
      String value = this.directives.get(directive);
      if (value == null) {
         return fallback;
      }
      try {
         return Double.parseDouble(value.replaceAll("[fF]$", "").replace("(", "").replace(")", ""));
      } catch (NumberFormatException e) {
         return fallback;
      }
   }

   public boolean flag(String directive, boolean fallback) {
      String value = this.directives.get(directive);
      return value == null ? fallback : value.equals("true");
   }

   public boolean samples(String sampler) {
      return this.programs.values().stream().anyMatch(program -> program.samples(sampler));
   }
}
