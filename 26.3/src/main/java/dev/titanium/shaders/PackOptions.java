package dev.titanium.shaders;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PackOptions {
   private static final Pattern DEFINE = Pattern.compile("(\\s*)(//+\\s*)?#define\\s+(\\w+)(?:[ \\t]+([^\\s/]\\S*))?[ \\t]*(//.*)?");
   private static final Pattern CONSTANT = Pattern.compile("(\\s*)(//+\\s*)?const\\s+(int|float|bool)\\s+(\\w+)\\s*=\\s*([^;\\s]+)\\s*;[ \\t]*(//.*)?.*");
   private static final Pattern CHOICES = Pattern.compile("\\[([^\\]]*)]");
   private static final Pattern REFERENCE = Pattern.compile("#\\s*(?:ifdef|ifndef|if|elif)\\b([^\\n]*)");
   private static final Pattern WORD = Pattern.compile("[A-Za-z_]\\w*");
   private static final Set<String> CONSTANTS = Set.of(
      "shadowMapResolution", "shadowMapFov", "shadowDistance", "shadowDistanceRenderMul", "shadowIntervalSize", "generateShadowMipmap",
      "generateShadowColorMipmap", "shadowHardwareFiltering", "shadowHardwareFiltering0", "shadowHardwareFiltering1", "shadowtex0Mipmap", "shadowtexMipmap",
      "shadowtex1Mipmap", "shadowcolor0Mipmap", "shadowColor0Mipmap", "shadowcolor1Mipmap", "shadowColor1Mipmap", "shadowtex0Nearest", "shadowtexNearest",
      "shadow0MinMagNearest", "shadowtex1Nearest", "shadow1MinMagNearest", "shadowcolor0Nearest", "shadowColor0Nearest", "shadowColor0MinMagNearest",
      "shadowcolor1Nearest", "shadowColor1Nearest", "shadowColor1MinMagNearest", "wetnessHalflife", "drynessHalflife", "eyeBrightnessHalflife",
      "centerDepthHalflife", "sunPathRotation", "ambientOcclusionLevel", "superSamplingLevel", "noiseTextureResolution"
   );
   private final Map<String, PackOption> options = new LinkedHashMap<>();
   private final Set<String> conflicting = new HashSet<>();

   public void scan(PackFiles files) {
      Set<String> referenced = new HashSet<>();
      List<String> texts = new ArrayList<>();
      for (String name : files.names()) {
         if (isSource(name)) {
            String text = files.text(name);
            texts.add(text);
            Matcher references = REFERENCE.matcher(text);
            while (references.find()) {
               WORD.matcher(references.group(1)).results().forEach(word -> referenced.add(word.group()));
            }
         }
      }
      for (String text : texts) {
         for (String line : text.split("\n")) {
            this.scanLine(line, referenced);
         }
      }
      this.conflicting.forEach(this.options::remove);
   }

   private void scanLine(String line, Set<String> referenced) {
      if (line.contains("#define")) {
         Matcher matcher = DEFINE.matcher(line);
         if (!matcher.matches()) {
            return;
         }
         boolean disabled = matcher.group(2) != null;
         String name = matcher.group(3), value = matcher.group(4);
         List<String> choices = choices(matcher.group(5));
         if (value == null) {
            if (referenced.contains(name)) {
               this.add(new PackOption(name, PackOption.Kind.TOGGLE, disabled ? "false" : "true", List.of("false", "true")));
            }
         } else if (!disabled && !choices.isEmpty()) {
            this.add(new PackOption(name, PackOption.Kind.DEFINE, value, with(choices, value)));
         }
      } else if (line.contains("const")) {
         Matcher matcher = CONSTANT.matcher(line);
         if (!matcher.matches() || matcher.group(2) != null || !CONSTANTS.contains(matcher.group(4))) {
            return;
         }
         String value = matcher.group(5);
         List<String> choices = matcher.group(3).equals("bool") ? List.of("false", "true") : choices(matcher.group(6));
         if (!choices.isEmpty()) {
            this.add(new PackOption(matcher.group(4), PackOption.Kind.CONSTANT, value, with(choices, value)));
         }
      }
   }

   private void add(PackOption option) {
      PackOption known = this.options.putIfAbsent(option.name, option);
      if (known != null && (known.kind != option.kind || !known.original.equals(option.original))) {
         this.conflicting.add(option.name);
      }
   }

   private static List<String> choices(String comment) {
      if (comment == null) {
         return List.of();
      }
      Matcher matcher = CHOICES.matcher(comment);
      if (!matcher.find() || matcher.group(1).isBlank()) {
         return List.of();
      }
      return List.of(matcher.group(1).trim().split("\\s+"));
   }

   private static List<String> with(List<String> choices, String value) {
      if (choices.contains(value)) {
         return choices;
      }
      List<String> result = new ArrayList<>(choices);
      result.addFirst(value);
      return List.copyOf(result);
   }

   public static boolean isSource(String name) {
      return name.endsWith(".glsl") || name.endsWith(".vsh") || name.endsWith(".fsh") || name.endsWith(".csh") || name.endsWith(".gsh") || name.endsWith(".inc")
         || name.endsWith(".settings") || name.endsWith(".h");
   }

   public String apply(String line) {
      if (line.contains("#define")) {
         Matcher matcher = DEFINE.matcher(line);
         if (matcher.matches()) {
            PackOption option = this.options.get(matcher.group(3));
            if (option != null && option.isChanged()) {
               if (option.kind == PackOption.Kind.TOGGLE) {
                  return option.on() ? "#define " + option.name : "";
               }
               if (option.kind == PackOption.Kind.DEFINE && matcher.group(2) == null) {
                  return "#define " + option.name + " " + option.value();
               }
            }
         }
      } else if (line.contains("const")) {
         Matcher matcher = CONSTANT.matcher(line);
         if (matcher.matches() && matcher.group(2) == null) {
            PackOption option = this.options.get(matcher.group(4));
            if (option != null && option.kind == PackOption.Kind.CONSTANT && option.isChanged()) {
               return "const " + matcher.group(3) + " " + option.name + " = " + option.value() + ";";
            }
         }
      }
      return line;
   }

   public PackOption get(String name) {
      return this.options.get(name);
   }

   public Map<String, PackOption> all() {
      return this.options;
   }

   public Map<String, String> macros() {
      Map<String, String> result = new LinkedHashMap<>();
      for (PackOption option : this.options.values()) {
         if (option.kind == PackOption.Kind.TOGGLE) {
            if (option.on()) {
               result.put(option.name, "");
            }
         } else {
            result.put(option.name, option.value());
         }
      }
      return result;
   }

   public Map<String, String> changes() {
      Map<String, String> result = new LinkedHashMap<>();
      for (PackOption option : this.options.values()) {
         if (option.isChanged()) {
            result.put(option.name, option.value());
         }
      }
      return result;
   }

   public void load(Map<String, String> values) {
      values.forEach((name, value) -> {
         PackOption option = this.options.get(name);
         if (option != null) {
            option.set(value);
         }
      });
   }

   public void reset() {
      this.options.values().forEach(option -> option.set(option.original));
   }
}
