package dev.titanium.shaders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class PackMenu {
   private static final int DEEPEST_PROFILE = 8;
   private final PackOptions options;
   private final PackProperties properties;
   private final Map<String, String> texts = new HashMap<>();

   public PackMenu(PackFiles files, PackOptions options, PackProperties properties, String language) {
      this.options = options;
      this.properties = properties;
      for (String name : files.names()) {
         String lower = name.toLowerCase(Locale.ROOT);
         if (lower.equals("lang/en_us.lang")) {
            this.read(files.text(name), false);
         } else if (lower.equals("lang/" + language.toLowerCase(Locale.ROOT) + ".lang")) {
            this.read(files.text(name), true);
         }
      }
   }

   private void read(String text, boolean replace) {
      for (String line : text.split("\n")) {
         int split = line.indexOf('=');
         if (split > 0 && !line.startsWith("#")) {
            String key = line.substring(0, split).trim(), value = line.substring(split + 1).trim();
            if (replace) {
               this.texts.put(key, value);
            } else {
               this.texts.putIfAbsent(key, value);
            }
         }
      }
   }

   public List<Entry> screen(String name) {
      List<String> words = this.properties.words(name.isEmpty() ? "screen" : "screen." + name);
      List<Entry> result = new ArrayList<>();
      if (words.isEmpty() && name.isEmpty()) {
         if (!this.profiles().isEmpty()) {
            result.add(new Entry(Kind.PROFILE, ""));
         }
         this.options.all().keySet().stream().filter(option -> !isTechnical(option)).forEach(option -> result.add(new Entry(Kind.OPTION, option)));
         return result;
      }
      for (String word : words) {
         if (word.equals("<profile>")) {
            result.add(new Entry(Kind.PROFILE, ""));
         } else if (word.startsWith("[") && word.endsWith("]")) {
            result.add(new Entry(Kind.SCREEN, word.substring(1, word.length() - 1)));
         } else if (word.equals("*")) {
            this.unlisted().forEach(option -> result.add(new Entry(Kind.OPTION, option)));
         } else if (this.options.get(word) != null) {
            result.add(new Entry(Kind.OPTION, word));
         }
      }
      return result;
   }

   private static boolean isTechnical(String option) {
      return option.startsWith("INCLUDE") || option.endsWith("_GLSL") || option.endsWith("_INCLUDED");
   }

   private List<String> unlisted() {
      Set<String> listed = new HashSet<>();
      this.properties.all().forEach((key, value) -> {
         if (key.equals("screen") || key.startsWith("screen.")) {
            listed.addAll(List.of(value.split("\\s+")));
         }
      });
      return this.options.all().keySet().stream().filter(option -> !listed.contains(option) && !isTechnical(option)).toList();
   }

   public String title(String screen) {
      return this.texts.getOrDefault("screen." + screen, screen.replace('_', ' '));
   }

   public String about(String screen) {
      return this.texts.getOrDefault("screen." + screen + ".comment", "");
   }

   public boolean isSlider(PackOption option) {
      return option.choices.size() > 2 && this.properties.words("sliders").contains(option.name);
   }

   public String name(PackOption option) {
      return this.texts.getOrDefault("option." + option.name, option.name.replace('_', ' '));
   }

   public String comment(PackOption option) {
      return this.texts.getOrDefault("option." + option.name + ".comment", "").replace(". ", ".\n").replace('\n', ' ');
   }

   public String value(PackOption option, String value) {
      String known = this.texts.get("value." + option.name + "." + value);
      return known != null ? known : this.texts.getOrDefault("prefix." + option.name, "") + value + this.texts.getOrDefault("suffix." + option.name, "");
   }

   public List<String> profiles() {
      return this.properties.startingWith("profile.").keySet().stream().toList();
   }

   public String profileName(String profile) {
      return this.texts.getOrDefault("profile." + profile, profile);
   }

   private Map<String, String> profile(String name, int depth) {
      Map<String, String> result = new LinkedHashMap<>();
      for (String word : this.properties.words("profile." + name)) {
         if (word.startsWith("profile.")) {
            if (depth < DEEPEST_PROFILE) {
               result.putAll(this.profile(word.substring(8), depth + 1));
            }
         } else if (word.startsWith("!program.") || word.startsWith("program.")) {
            continue;
         } else if (word.startsWith("!")) {
            result.put(word.substring(1), "false");
         } else {
            int split = Math.max(word.indexOf(':'), word.indexOf('='));
            result.put(split < 0 ? word : word.substring(0, split), split < 0 ? "true" : word.substring(split + 1));
         }
      }
      return result;
   }

   public String currentProfile() {
      for (String name : this.profiles()) {
         boolean same = this.profile(name, 0).entrySet().stream().allMatch(entry -> {
            PackOption option = this.options.get(entry.getKey());
            return option == null || option.value().equals(entry.getValue());
         });
         if (same) {
            return name;
         }
      }
      return null;
   }

   public void applyProfile(String name) {
      this.options.load(this.profile(name, 0));
   }

   public enum Kind {
      OPTION,
      SCREEN,
      PROFILE
   }

   public record Entry(Kind kind, String name) {
   }
}
