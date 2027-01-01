import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Program {
   private static final int DICTIONARY = 64 << 20;
   private static final List<String> COMMON = List.of(
      "-std=gnu17", "-O2", "-s", "-Wall", "-Wno-unused-parameter", "-Wno-parentheses", "-DCEF_API_VERSION=15000", "-Iinclude-root", "host.c"
   );
   private static Path here;
   private static String zig;

   public static void main(String[] args) throws Exception {
      here = Path.of("chromium-program").toAbsolutePath();
      if (args.length == 0 || !Files.exists(here.resolve("host.c"))) {
         System.out.println("Start it in the Titanium folder: java chromium-program/Program.java <zig program>");
         System.exit(1);
      }
      zig = Path.of(args[0]).toAbsolutePath().toString();
      Path work = Path.of("work", "chromium-program").toAbsolutePath();
      Files.createDirectories(work);
      pack("windows", windows(work));
      pack("linux", linux(work));
   }

   private static Path windows(Path work) throws Exception {
      Path target = work.resolve("titanium-discord.exe");
      run(here, List.of(zig, "dlltool", "-m", "i386:x86-64", "-d", "libcef.def", "-l", "cef.lib"));
      List<String> command = new ArrayList<>(List.of(zig, "cc", "-target", "x86_64-windows-gnu"));
      command.addAll(COMMON);
      command.addAll(List.of("-DUNICODE", "-D_UNICODE", "windows.c", "titanium.rc", "cef.lib", "-luser32", "-lkernel32", "-Wl,--subsystem,windows", "-o", target.toString()));
      run(here, command);
      return target;
   }

   private static Path linux(Path work) throws Exception {
      Path target = work.resolve("titanium-discord"), names = work.resolve("libcef.c"), library = work.resolve("libcef.so");
      StringBuilder code = new StringBuilder();
      for (String line : Files.readAllLines(here.resolve("libcef.def"))) {
         if (line.strip().startsWith("cef_")) {
            code.append("void ").append(line.strip()).append("(void) {}\n");
         }
      }
      Files.writeString(names, code);
      run(here, List.of(zig, "cc", "-target", "x86_64-linux-gnu.2.28", "-shared", "-Wl,-soname,libcef.so", "-o", library.toString(), names.toString()));
      List<String> command = new ArrayList<>(List.of(zig, "cc", "-target", "x86_64-linux-gnu.2.28"));
      command.addAll(COMMON);
      command.addAll(List.of("linux.c", library.toString(), "-lpthread", "-Wl,-rpath,$ORIGIN", "-o", target.toString()));
      run(here, command);
      return target;
   }

   private static void run(Path folder, List<String> command) throws Exception {
      Process process = new ProcessBuilder(command).directory(folder.toFile()).inheritIO().start();
      if (process.waitFor() != 0) {
         throw new IOException("This did not work: " + String.join(" ", command));
      }
   }

   private static void pack(String system, Path program) throws Exception {
      Path folder = Path.of("chromium", system);
      List<String> lines = Files.readAllLines(folder.resolve("list")), rows = new ArrayList<>();
      byte[] old = unpack(Files.readAllBytes(folder.resolve("data")), sum(lines));
      Map<String, byte[]> parts = new LinkedHashMap<>();
      int at = 0;
      for (String line : lines.subList(1, lines.size())) {
         String[] words = line.split(" ", 4);
         if (!words[0].equals("data")) {
            rows.add(line);
            continue;
         }
         byte[] content = Arrays.copyOfRange(old, at, at += Integer.parseInt(words[1]));
         if (!hash(content).equals(words[2])) {
            throw new IOException(system + ": " + words[3] + " is damaged");
         }
         if (words[3].equals(program.getFileName().toString())) {
            content = Files.readAllBytes(program);
         }
         parts.put(words[3], content);
         rows.add("data " + content.length + " " + hash(content) + " " + words[3]);
      }
      ByteArrayOutputStream all = new ByteArrayOutputStream();
      for (byte[] content : parts.values()) {
         all.write(content);
      }
      byte[] packed = compress(all.toByteArray());
      if (!Arrays.equals(unpack(packed, all.size()), all.toByteArray())) {
         throw new IOException(system + ": the packed files cannot be read again");
      }
      String version = lines.getFirst().substring(0, lines.getFirst().indexOf('-'));
      Files.write(folder.resolve("data"), packed);
      Files.writeString(folder.resolve("list"), version + "-" + hash(String.join("\n", rows).getBytes(StandardCharsets.UTF_8)).substring(0, 8) + "\n" + String.join("\n", rows) + "\n");
      System.out.println(system + ": " + all.size() + " bytes packed to " + packed.length);
   }

   private static int sum(List<String> lines) {
      return lines.stream().filter(line -> line.startsWith("data ")).mapToInt(line -> Integer.parseInt(line.split(" ")[1])).sum();
   }

   private static String hash(byte[] content) throws Exception {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
   }

   private static byte[] unpack(byte[] packed, int size) throws Exception {
      URL[] places = {Path.of("work", "26.4.1", "classes").toUri().toURL()};
      try (URLClassLoader loader = new URLClassLoader(places)) {
         Constructor<?> reader = loader.loadClass("dev.titanium.xz.LZMA2InputStream").getDeclaredConstructor(InputStream.class, int.class);
         reader.setAccessible(true);
         try (InputStream plain = (InputStream) reader.newInstance(new ByteArrayInputStream(packed), DICTIONARY)) {
            byte[] result = plain.readNBytes(size);
            if (result.length != size) {
               throw new IOException("The packed files are too short");
            }
            return result;
         }
      }
   }

   private static byte[] compress(byte[] plain) throws Exception {
      Path folder = Files.createTempDirectory("titanium-pack"), file = folder.resolve("all"), packed = folder.resolve("all.xz");
      try {
         Files.write(file, plain);
         run(folder, List.of("tar", "--format=raw", "--xz", "--options", "xz:compression-level=9", "-cf", packed.toString(), "all"));
         return stream(Files.readAllBytes(packed));
      } finally {
         Files.deleteIfExists(file);
         Files.deleteIfExists(packed);
         Files.deleteIfExists(folder);
      }
   }

   private static byte[] stream(byte[] xz) throws IOException {
      int start = 12 + ((xz[12] & 255) + 1) * 4, at = start;
      if (xz[0] != (byte) 0xFD || xz[1] != '7') {
         throw new IOException("tar made no xz file");
      }
      while (xz[at] != 0) {
         int control = xz[at] & 255, packed = ((xz[at + 1] & 255) << 8 | xz[at + 2] & 255) + 1;
         if (control < 0x80) {
            at += 3 + packed;
         } else {
            at += (control >= 0xC0 ? 6 : 5) + ((xz[at + 3] & 255) << 8 | xz[at + 4] & 255) + 1;
         }
      }
      return Arrays.copyOfRange(xz, start, at + 1);
   }
}
