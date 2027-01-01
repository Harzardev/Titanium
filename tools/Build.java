import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.attribute.InnerClassInfo;
import java.lang.classfile.attribute.InnerClassesAttribute;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.zip.*;
import javax.tools.*;

public class Build {
   private static final Path ROOT = Path.of("").toAbsolutePath();
   private static final Path WORK = ROOT.resolve("work");
   private static final Path OUT = ROOT.resolve("out");
   private static final Map<String, String> INSTANCES = Map.of("26.4.1", "26.4.1 Fabric", "26.3", "26.3 Test");
   private static final Set<String> VERSIONS = INSTANCES.keySet().stream().filter(version -> Files.isDirectory(ROOT.resolve(version).resolve("src"))).collect(Collectors.toCollection(TreeSet::new));
   private static final List<String> SYSTEMS = List.of("windows", "linux", "macos");

   public static void main(String[] args) throws Exception {
      Set<String> words = new LinkedHashSet<>(List.of(args));
      if (VERSIONS.isEmpty()) {
         throw new IllegalStateException("Start this from the Titanium folder: java tools/Build.java");
      }
      List<String> versions = VERSIONS.stream().filter(version -> words.contains(version) || VERSIONS.stream().noneMatch(words::contains)).toList();
      List<String> systems = SYSTEMS.stream().filter(system -> words.contains(system) || system.equals("windows") && SYSTEMS.stream().noneMatch(words::contains)).toList();
      Files.createDirectories(WORK);
      Files.createDirectories(OUT);
      if (words.contains("source")) {
         tell(source());
         return;
      }
      Map<String, Path> compiled = new TreeMap<>();
      for (String version : versions) {
         Path plain = compile(version);
         compiled.put(version, plain);
         if (words.contains("check")) {
            continue;
         }
         for (String system : systems) {
            if (system.equals("macos")) {
               continue;
            }
            Path jar = join(plain, version, system);
            tell(jar);
            if (words.contains("install") && system.equals("windows")) {
               install(jar, version);
            }
         }
      }
      if (systems.contains("macos") && !words.contains("check")) {
         tell(together(compiled));
      }
   }

   private static void tell(Path file) throws IOException {
      System.out.printf("%s  %.1f MB%n", ROOT.relativize(file), Files.size(file) / 1e6);
   }

   private static Path modrinth() throws IOException {
      Path file = ROOT.resolve("tools/modrinth.txt");
      if (Files.isRegularFile(file)) {
         return Path.of(Files.readString(file).strip());
      }
      String data = System.getenv("APPDATA");
      return data != null ? Path.of(data, "ModrinthApp") : Path.of(System.getProperty("user.home"), ".local/share/ModrinthApp");
   }

   private static Path mods(String version) throws IOException {
      return modrinth().resolve("profiles").resolve(INSTANCES.get(version)).resolve("mods");
   }

   private static Path newest(Path folder, Predicate<String> wanted, String what) throws IOException {
      try (Stream<Path> files = Files.isDirectory(folder) ? Files.list(folder) : Stream.empty()) {
         return files.filter(file -> wanted.test(file.getFileName().toString())).max(Comparator.comparing(file -> file.getFileName().toString()))
            .orElseThrow(() -> new FileNotFoundException(what + " was not found in " + folder));
      }
   }

   private interface Predicate<T> {
      boolean test(T value);
   }

   private static Path compile(String version) throws Exception {
      Path meta = modrinth().resolve("meta");
      Path game = newest(meta.resolve("versions"), name -> name.startsWith(version + "-") && !name.endsWith(".json"), "Minecraft " + version + " with Fabric");
      String name = game.getFileName().toString();
      Path sources = ROOT.resolve(version).resolve("src/main/java"), resources = ROOT.resolve(version).resolve("src/main/resources");
      List<Path> classpath = new ArrayList<>();
      classpath.add(widen(game.resolve(name + ".jar"), resources.resolve("titanium.accesswidener"), version));
      Path loader = null;
      Matcher matcher = Pattern.compile("\"name\"\\s*:\\s*\"([^\":]+):([^\":]+):([^\":]+)(?::([^\":]+))?\"").matcher(Files.readString(game.resolve(name + ".json")));
      while (matcher.find()) {
         String file = matcher.group(2) + "-" + matcher.group(3) + (matcher.group(4) == null ? "" : "-" + matcher.group(4)) + ".jar";
         Path library = meta.resolve("libraries").resolve(matcher.group(1).replace('.', '/')).resolve(matcher.group(2)).resolve(matcher.group(3)).resolve(file);
         if (Files.isRegularFile(library)) {
            classpath.add(library);
            if (matcher.group(2).equals("fabric-loader")) {
               loader = library;
            }
         }
      }
      if (loader == null) {
         throw new FileNotFoundException("The Fabric Loader library was not found in " + meta);
      }
      Path api = newest(mods(version), file -> file.startsWith("fabric-api-") && file.endsWith(".jar"), "Fabric API");
      classpath.addAll(nested(loader, version + "/loader"));
      classpath.addAll(nested(api, version + "/api"));
      Path classes = WORK.resolve(version).resolve("classes");
      clean(classes);
      Files.createDirectories(classes);
      List<Path> files;
      try (Stream<Path> walk = Files.walk(sources)) {
         files = walk.filter(file -> file.toString().endsWith(".java")).toList();
      }
      JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
      try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
         List<String> options = List.of(
            "-proc:none", "-nowarn", "--release", "25", "-d", classes.toString(), "-cp",
            classpath.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator))
         );
         if (!compiler.getTask(null, manager, null, options, null, manager.getJavaFileObjectsFromPaths(files)).call()) {
            throw new IllegalStateException("Titanium for " + version + " has mistakes, see the lines above");
         }
      }
      try (Stream<Path> walk = Files.walk(resources)) {
         for (Path file : walk.toList()) {
            Path target = classes.resolve(resources.relativize(file).toString());
            if (Files.isDirectory(file)) {
               Files.createDirectories(target);
            } else {
               Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
         }
      }
      Path jar = WORK.resolve(version).resolve("titanium.jar");
      try (ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(jar))); Stream<Path> walk = Files.walk(classes)) {
         out.putNextEntry(new ZipEntry("META-INF/"));
         out.closeEntry();
         out.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
         out.write(("Manifest-Version: 1.0\r\nFabric-Mapping-Namespace: official\r\nFabric-Minecraft-Version: " + version + "\r\nFabric-Loom-Mixin-Remap-Type: static\r\n\r\n").getBytes(StandardCharsets.UTF_8));
         out.closeEntry();
         for (Path file : walk.sorted().toList()) {
            String path = classes.relativize(file).toString().replace('\\', '/');
            if (path.isEmpty()) {
               continue;
            }
            out.putNextEntry(new ZipEntry(Files.isDirectory(file) ? path + "/" : path));
            if (Files.isRegularFile(file)) {
               Files.copy(file, out);
            }
            out.closeEntry();
         }
      }
      System.out.printf("%s compiled: %d files, %.2f MB without Chromium%n", version, files.size(), Files.size(jar) / 1e6);
      return jar;
   }

   private static List<Path> nested(Path jar, String place) throws IOException {
      Path folder = WORK.resolve(place);
      clean(folder);
      Files.createDirectories(folder);
      List<Path> found = new ArrayList<>();
      try (ZipFile zip = new ZipFile(jar.toFile())) {
         for (ZipEntry entry : Collections.list(zip.entries())) {
            if (entry.getName().startsWith("META-INF/jars/") && entry.getName().endsWith(".jar")) {
               Path target = folder.resolve(entry.getName().substring("META-INF/jars/".length()));
               try (InputStream in = zip.getInputStream(entry)) {
                  Files.copy(in, target);
               }
               found.add(target);
            }
         }
      }
      return found;
   }

   private static void clean(Path folder) throws IOException {
      if (!Files.isDirectory(folder) || !folder.startsWith(WORK)) {
         return;
      }
      try (Stream<Path> walk = Files.walk(folder)) {
         for (Path file : walk.sorted(Comparator.reverseOrder()).toList()) {
            Files.delete(file);
         }
      }
   }

   private static Path widen(Path game, Path rules, String version) throws Exception {
      Path target = WORK.resolve(version).resolve("minecraft-open.jar"), mark = WORK.resolve(version).resolve("minecraft-open.txt");
      Files.createDirectories(target.getParent());
      String state = Files.size(game) + "\n" + Files.readString(rules);
      if (Files.isRegularFile(target) && Files.isRegularFile(mark) && Files.readString(mark).equals(state)) {
         return target;
      }
      Set<String> classes = new HashSet<>(), members = new HashSet<>(), touched = new HashSet<>();
      for (String line : Files.readAllLines(rules)) {
         String[] parts = line.strip().split("\\s+");
         if (parts.length < 3 || line.startsWith("accessWidener") || line.startsWith("#")) {
            continue;
         }
         touched.add(parts[2]);
         if (parts[1].equals("class")) {
            classes.add(parts[2]);
         } else {
            members.add(parts[2] + "." + parts[3] + parts[4]);
         }
      }
      ClassFile reader = ClassFile.of();
      try (ZipFile in = new ZipFile(game.toFile()); ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(target)))) {
         for (ZipEntry entry : Collections.list(in.entries())) {
            if (!entry.getName().endsWith(".class")) {
               continue;
            }
            byte[] content = in.getInputStream(entry).readAllBytes();
            String name = entry.getName().substring(0, entry.getName().length() - 6);
            if (touched.contains(name) || touched.stream().anyMatch(other -> other.startsWith(name + "$"))) {
               content = open(reader, reader.parse(content), name, classes, members);
            }
            out.putNextEntry(new ZipEntry(entry.getName()));
            out.write(content);
            out.closeEntry();
         }
      }
      Files.writeString(mark, state);
      return target;
   }

   private static int open(int flags, boolean unlock) {
      int result = flags & ~(ClassFile.ACC_PRIVATE | ClassFile.ACC_PROTECTED) | ClassFile.ACC_PUBLIC;
      return unlock ? result & ~ClassFile.ACC_FINAL : result;
   }

   private static byte[] open(ClassFile file, ClassModel model, String name, Set<String> classes, Set<String> members) {
      return file.transformClass(model, (builder, element) -> {
         switch (element) {
            case AccessFlags flags when classes.contains(name) -> builder.withFlags(open(flags.flagsMask(), false));
            case InnerClassesAttribute inner -> builder.with(InnerClassesAttribute.of(inner.classes().stream().map(info ->
               classes.contains(info.innerClass().asInternalName())
                  ? InnerClassInfo.of(info.innerClass(), info.outerClass(), info.innerName(), open(info.flagsMask(), false)) : info).toList()));
            case FieldModel field when members.contains(name + "." + field.fieldName().stringValue() + field.fieldType().stringValue()) ->
               builder.transformField(field, (target, part) -> {
                  if (part instanceof AccessFlags flags) {
                     target.withFlags(open(flags.flagsMask(), true));
                  } else {
                     target.with(part);
                  }
               });
            case MethodModel method when members.contains(name + "." + method.methodName().stringValue() + method.methodType().stringValue()) ->
               builder.transformMethod(method, (target, part) -> {
                  if (part instanceof AccessFlags flags) {
                     target.withFlags(open(flags.flagsMask(), false));
                  } else {
                     target.with(part);
                  }
               });
            default -> builder.with(element);
         }
      });
   }

   private static String number(String version) throws IOException {
      Matcher matcher = Pattern.compile("\"version\"\\s*:\\s*\"([^\"+]+)").matcher(Files.readString(ROOT.resolve(version).resolve("src/main/resources/fabric.mod.json")));
      if (!matcher.find()) {
         throw new IllegalStateException("fabric.mod.json has no version");
      }
      return matcher.group(1);
   }

   private static Path chromium(String system) throws IOException {
      Path folder = ROOT.resolve("chromium").resolve(system);
      if (Files.isRegularFile(folder.resolve("list")) && Files.isRegularFile(folder.resolve("code")) && Files.isRegularFile(folder.resolve("data"))) {
         return folder;
      }
      List<Path> places = new ArrayList<>(List.of(ROOT, OUT));
      places.add(ROOT.toAbsolutePath().getParent());
      places.add(Path.of(System.getProperty("user.home"), "Documents"));
      places.add(Path.of(System.getProperty("user.home"), "Downloads"));
      for (String version : VERSIONS) {
         places.add(mods(version));
      }
      for (Path place : places) {
         if (place == null || !Files.isDirectory(place)) {
            continue;
         }
         List<Path> jars;
         try (Stream<Path> files = Files.list(place)) {
            jars = files.filter(file -> file.getFileName().toString().matches("titanium-.*\\.jar")).sorted(Comparator.reverseOrder()).toList();
         }
         for (Path jar : jars) {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
               if (zip.getEntry("titanium-chromium/" + system + "/list") == null) {
                  continue;
               }
               Files.createDirectories(folder);
               for (String part : List.of("code", "data", "list")) {
                  try (InputStream in = zip.getInputStream(zip.getEntry("titanium-chromium/" + system + "/" + part))) {
                     Files.copy(in, folder.resolve(part), StandardCopyOption.REPLACE_EXISTING);
                  }
               }
               System.out.println("Chromium for " + system + " was taken from " + jar);
               return folder;
            }
         }
      }
      throw new FileNotFoundException("Chromium for " + system + " is missing: put any Titanium 2.3.0 or newer jar for " + system + " into " + ROOT);
   }

   private static Path join(Path plain, String version, String system) throws Exception {
      Path target = OUT.resolve("titanium-" + number(version) + "-mc" + version + "-" + system + ".jar"), parts = chromium(system);
      try (ZipFile in = new ZipFile(plain.toFile()); ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(target)))) {
         for (ZipEntry entry : Collections.list(in.entries())) {
            out.putNextEntry(new ZipEntry(entry.getName()));
            in.getInputStream(entry).transferTo(out);
            out.closeEntry();
         }
         for (String part : List.of("list", "code", "data")) {
            store(out, "titanium-chromium/" + system + "/" + part, Files.readAllBytes(parts.resolve(part)));
         }
      }
      return target;
   }

   private static void store(ZipOutputStream out, String name, byte[] content) throws IOException {
      CRC32 sum = new CRC32();
      sum.update(content);
      ZipEntry entry = new ZipEntry(name);
      entry.setMethod(ZipEntry.STORED);
      entry.setSize(content.length);
      entry.setCompressedSize(content.length);
      entry.setCrc(sum.getValue());
      out.putNextEntry(entry);
      out.write(content);
      out.closeEntry();
   }

   private static Path together(Map<String, Path> compiled) throws Exception {
      for (String version : VERSIONS) {
         if (!compiled.containsKey(version)) {
            compiled.put(version, compile(version));
         }
      }
      String newest = compiled.keySet().stream().reduce((first, second) -> second).orElseThrow();
      Path resources = ROOT.resolve(newest).resolve("src/main/resources"), target = OUT.resolve("titanium-" + number(newest) + "-mc" + String.join("-", compiled.keySet()) + "-macos.jar");
      Matcher about = Pattern.compile("\"description\"\\s*:\\s*(\"(?:[^\"\\\\]|\\\\.)*\")").matcher(Files.readString(resources.resolve("fabric.mod.json")));
      if (!about.find()) {
         throw new IllegalStateException("fabric.mod.json has no description");
      }
      String games = compiled.keySet().stream().map(version -> "\"~" + version + "\"").collect(Collectors.joining(", "));
      String jars = compiled.keySet().stream().map(version -> "{\"file\": \"META-INF/jars/titanium-" + version + ".jar\"}").collect(Collectors.joining(", "));
      String description = """
         {
           "schemaVersion": 1,
           "id": "titanium-macos",
           "version": "%s",
           "name": "Titanium for macOS",
           "description": %s,
           "authors": ["Titanium"],
           "license": "MIT",
           "icon": "icon.png",
           "environment": "client",
           "depends": {"titanium": "*", "minecraft": [%s]},
           "jars": [%s]
         }
         """.formatted(number(newest), about.group(1), games, jars);
      try (ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(target)))) {
         store(out, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nFabric-Mapping-Namespace: official\r\n\r\n".getBytes(StandardCharsets.UTF_8));
         store(out, "fabric.mod.json", description.getBytes(StandardCharsets.UTF_8));
         store(out, "icon.png", Files.readAllBytes(resources.resolve("assets/titanium/icon.png")));
         for (Map.Entry<String, Path> entry : compiled.entrySet()) {
            store(out, "META-INF/jars/titanium-" + entry.getKey() + ".jar", Files.readAllBytes(entry.getValue()));
         }
      }
      return target;
   }

   private static Path source() throws IOException {
      Path target = OUT.resolve("titanium-" + number(VERSIONS.iterator().next()) + "-src.zip");
      try (ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(target)))) {
         for (String system : List.of("windows", "linux")) {
            for (String version : VERSIONS) {
               String folder = system + "-" + version + "/";
               pack(out, folder, version, "chromium-program", "tools", "LICENSE");
               for (String part : List.of("list", "code", "data")) {
                  store(out, folder + "chromium/" + system + "/" + part, Files.readAllBytes(chromium(system).resolve(part)));
               }
            }
         }
         List<String> places = new ArrayList<>(VERSIONS);
         places.addAll(List.of("tools", "LICENSE"));
         pack(out, "macos-" + String.join("-", VERSIONS) + "/", places.toArray(String[]::new));
      }
      return target;
   }

   private static void pack(ZipOutputStream out, String folder, String... places) throws IOException {
      for (String place : places) {
         try (Stream<Path> walk = Files.walk(ROOT.resolve(place))) {
            for (Path file : walk.filter(Files::isRegularFile).sorted().toList()) {
               String name = ROOT.relativize(file).toString().replace('\\', '/');
               if (!name.endsWith(".log") && !name.equals("tools/modrinth.txt")) {
                  out.putNextEntry(new ZipEntry(folder + name));
                  Files.copy(file, out);
                  out.closeEntry();
               }
            }
         }
      }
   }

   private static String hash(Path file) throws Exception {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      digest.update(Files.readAllBytes(file));
      return HexFormat.of().formatHex(digest.digest());
   }

   private static void install(Path jar, String version) throws Exception {
      Path folder = mods(version), target = folder.resolve(jar.getFileName().toString());
      Files.copy(jar, target, StandardCopyOption.REPLACE_EXISTING);
      if (!hash(jar).equals(hash(target))) {
         throw new IOException(target + " is not the same as the built file");
      }
      System.out.println("Installed: " + target);
      try (Stream<Path> files = Files.list(folder)) {
         files.filter(file -> file.getFileName().toString().matches("titanium-.*\\.jar") && !file.equals(target)).forEach(file -> System.out.println("Old file, can be deleted: " + file));
      }
   }
}
