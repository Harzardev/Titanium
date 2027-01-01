package dev.titanium.shaders;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

public final class PackFiles {
   private static final String ROOT = "shaders";
   private static final int DEPTH = 3;
   private static final long LARGEST_FILE = 64L << 20;
   private final Map<String, byte[]> files = new TreeMap<>();

   private PackFiles() {
   }

   public static PackFiles open(Path location) throws IOException {
      if (Files.isDirectory(location)) {
         return read(location);
      }
      try (FileSystem archive = FileSystems.newFileSystem(location, Map.of())) {
         return read(archive.getPath("/"));
      }
   }

   public static boolean isPack(Path location) {
      try {
         if (Files.isDirectory(location)) {
            return findRoot(location) != null;
         }
         if (!location.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) {
            return false;
         }
         try (FileSystem archive = FileSystems.newFileSystem(location, Map.of())) {
            return findRoot(archive.getPath("/")) != null;
         }
      } catch (IOException | RuntimeException e) {
         return false;
      }
   }

   private static PackFiles read(Path start) throws IOException {
      Path root = findRoot(start);
      if (root == null) {
         throw new IOException("There is no shaders folder in this pack");
      }
      PackFiles result = new PackFiles();
      try (Stream<Path> paths = Files.walk(root)) {
         for (Path path : (Iterable<Path>) paths::iterator) {
            if (Files.isRegularFile(path) && Files.size(path) <= LARGEST_FILE) {
               result.files.put(root.relativize(path).toString().replace('\\', '/'), Files.readAllBytes(path));
            }
         }
      }
      return result;
   }

   private static Path findRoot(Path start) throws IOException {
      try (Stream<Path> paths = Files.find(start, DEPTH, (path, attributes) -> attributes.isDirectory() && named(path))) {
         return paths.min((a, b) -> Integer.compare(a.getNameCount(), b.getNameCount())).orElse(null);
      }
   }

   private static boolean named(Path path) {
      Path name = path.getFileName();
      return name != null && name.toString().replace("/", "").equals(ROOT);
   }

   public Set<String> names() {
      return this.files.keySet();
   }

   public boolean has(String path) {
      return this.files.containsKey(path);
   }

   public boolean hasFolder(String folder) {
      String prefix = folder + "/";
      return this.files.keySet().stream().anyMatch(name -> name.startsWith(prefix));
   }

   public byte[] bytes(String path) {
      return this.files.get(path);
   }

   public String text(String path) {
      byte[] data = this.files.get(path);
      if (data == null) {
         return null;
      }
      String text = new String(data, StandardCharsets.UTF_8);
      return (text.startsWith("\uFEFF") ? text.substring(1) : text).replace("\r\n", "\n").replace('\r', '\n');
   }
}
