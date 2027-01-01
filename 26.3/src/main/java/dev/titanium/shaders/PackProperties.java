package dev.titanium.shaders;

import dev.titanium.shaders.glsl.Samplers;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PackProperties {
   private final Map<String, String> values = new LinkedHashMap<>();

   private PackProperties() {
   }

   public static PackProperties read(PackFiles files, String path, Map<String, String> macros) {
      PackProperties result = new PackProperties();
      String text = files.text(path);
      if (text == null) {
         return result;
      }
      String joined = text.replaceAll("\\\\[ \\t]*\\n[ \\t]*", "");
      for (String line : new Conditions(macros).filter(joined).split("\n")) {
         String trimmed = line.trim();
         int split = trimmed.indexOf('=');
         if (split <= 0 || trimmed.startsWith("#") || trimmed.startsWith("//")) {
            continue;
         }
         result.values.put(trimmed.substring(0, split).trim(), trimmed.substring(split + 1).trim());
      }
      return result;
   }

   public String get(String key) {
      return this.values.get(key);
   }

   public String get(String key, String fallback) {
      return this.values.getOrDefault(key, fallback);
   }

   public boolean flag(String key, boolean fallback) {
      String value = this.values.get(key);
      return value == null ? fallback : value.equals("true") || value.equals("on");
   }

   public List<String> words(String key) {
      String value = this.values.get(key);
      return value == null || value.isBlank() ? List.of() : List.of(value.split("\\s+"));
   }

   public String forBuffer(String prefix, String buffer) {
      for (Map.Entry<String, String> entry : this.values.entrySet()) {
         if (entry.getKey().startsWith(prefix) && Samplers.buffer(entry.getKey().substring(prefix.length())).equals(buffer)) {
            return entry.getValue();
         }
      }
      return null;
   }

   public Map<String, String> all() {
      return this.values;
   }

   public Map<String, String> startingWith(String prefix) {
      Map<String, String> result = new LinkedHashMap<>();
      this.values.forEach((key, value) -> {
         if (key.startsWith(prefix)) {
            result.put(key.substring(prefix.length()), value);
         }
      });
      return result;
   }
}
