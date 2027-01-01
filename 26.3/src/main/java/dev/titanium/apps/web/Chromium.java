package dev.titanium.apps.web;

import dev.titanium.computer.Computer;
import dev.titanium.core.TitaniumCore;
import dev.titanium.xz.LZMA2InputStream;
import dev.titanium.xz.SimpleInputStream;
import dev.titanium.xz.X86;
import java.io.BufferedInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

final class Chromium {
   private static final int DICTIONARY = 64 << 20;
   private static final String COMPLETE = "complete";
   private static final String CODE = "code";
   private static final String DATA = "data";
   private static final Map<Computer, Boolean> PACKED = new ConcurrentHashMap<>();

   private record Part(String group, long size, String hash, String name) {
   }

   private Chromium() {
   }

   private static String resource(Computer computer, String name) {
      return "/titanium-chromium/" + computer.id() + "/" + name;
   }

   static boolean isPacked(Computer computer) {
      return PACKED.computeIfAbsent(computer, key -> Chromium.class.getResource(resource(key, "list")) != null);
   }

   static Path folder(Computer computer) {
      return computer.data().resolve("discord");
   }

   static Path program(Computer computer, Path engine) {
      return engine.resolve(computer == Computer.WINDOWS ? "titanium-discord.exe" : "titanium-discord");
   }

   static Path prepare(Computer computer, IntConsumer progress, BooleanSupplier stopped) throws IOException {
      List<String> lines;
      try (InputStream list = open(computer, "list")) {
         lines = new String(list.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
      }
      List<Part> parts = new ArrayList<>();
      long total = 0L;
      for (String line : lines.subList(1, lines.size())) {
         String[] words = line.split(" ", 4);
         parts.add(new Part(words[0], Long.parseLong(words[1]), words[2], words[3]));
         total += Long.parseLong(words[1]);
      }
      Path engines = folder(computer).resolve("engine"), engine = engines.resolve(lines.getFirst());
      if (isComplete(engine, parts)) {
         return engine;
      }
      Files.createDirectories(engine);
      try (FileChannel lock = FileChannel.open(engines.resolve("lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
         lock.lock();
         if (isComplete(engine, parts)) {
            return engine;
         }
         if (Files.getFileStore(engine).getUsableSpace() < total + (100L << 20)) {
            throw new IOException("There is not enough free space, Chromium needs " + ((total >> 20) + 100L) + " MB");
         }
         Counter counter = new Counter(total, progress, stopped);
         unpack(computer, CODE, engine, parts, counter);
         unpack(computer, DATA, engine, parts, counter);
         if (computer == Computer.LINUX && !program(computer, engine).toFile().setExecutable(true)) {
            throw new IOException("The Chromium program cannot be made runnable");
         }
         Files.writeString(engine.resolve(COMPLETE), lines.getFirst());
         removeOld(engines, engine);
      }
      return engine;
   }

   private static InputStream open(Computer computer, String name) throws IOException {
      InputStream stream = Chromium.class.getResourceAsStream(resource(computer, name));
      if (stream == null) {
         throw new FileNotFoundException("This Titanium file has no Chromium for " + computer.id());
      }
      return stream;
   }

   private static boolean isComplete(Path engine, List<Part> parts) throws IOException {
      if (!Files.isRegularFile(engine.resolve(COMPLETE))) {
         return false;
      }
      for (Part part : parts) {
         Path file = engine.resolve(part.name);
         if (!Files.isRegularFile(file) || Files.size(file) != part.size) {
            return false;
         }
      }
      return true;
   }

   private static final class Counter {
      private final long total;
      private final IntConsumer progress;
      private final BooleanSupplier stopped;
      private long done;
      private int told = -1;

      Counter(long total, IntConsumer progress, BooleanSupplier stopped) {
         this.total = total;
         this.progress = progress;
         this.stopped = stopped;
      }

      void add(int count) throws IOException {
         if (this.stopped.getAsBoolean()) {
            throw new IOException("Unpacking was stopped");
         }
         this.done += count;
         int percent = (int) (this.done * 100L / this.total);
         if (percent != this.told) {
            this.told = percent;
            this.progress.accept(percent);
         }
      }
   }

   private static void unpack(Computer computer, String group, Path engine, List<Part> parts, Counter counter) throws IOException {
      byte[] buffer = new byte[1 << 16];
      try (InputStream packed = new BufferedInputStream(open(computer, group), 1 << 16)) {
         InputStream plain = new LZMA2InputStream(packed, DICTIONARY);
         if (group.equals(CODE)) {
            plain = new SimpleInputStream(plain, new X86(false, 0));
         }
         for (Part part : parts) {
            if (!part.group.equals(group)) {
               continue;
            }
            Path file = engine.resolve(part.name);
            Files.createDirectories(file.getParent());
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (OutputStream target = Files.newOutputStream(file)) {
               long left = part.size;
               while (left > 0L) {
                  int count = plain.read(buffer, 0, (int) Math.min(buffer.length, left));
                  if (count < 0) {
                     throw new IOException(part.name + " is not complete");
                  }
                  target.write(buffer, 0, count);
                  digest.update(buffer, 0, count);
                  left -= count;
                  counter.add(count);
               }
            }
            if (!HexFormat.of().formatHex(digest.digest()).equals(part.hash)) {
               throw new IOException(part.name + " is damaged");
            }
         }
      } catch (NoSuchAlgorithmException e) {
         throw new IOException(e);
      }
   }

   private static void removeOld(Path engines, Path engine) {
      try (Stream<Path> folders = Files.list(engines)) {
         folders.filter(folder -> Files.isDirectory(folder) && !folder.equals(engine)).forEach(Chromium::remove);
      } catch (IOException e) {
         TitaniumCore.LOGGER.debug("An old Chromium could not be removed", e);
      }
   }

   static void remove(Path folder) {
      if (!Files.isDirectory(folder) || !folder.toString().toLowerCase(Locale.ROOT).contains("titanium")) {
         return;
      }
      try (Stream<Path> files = Files.walk(folder)) {
         for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
            Files.deleteIfExists(file);
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("A Chromium folder could not be removed completely", e);
      }
   }
}
