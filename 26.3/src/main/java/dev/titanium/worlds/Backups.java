package dev.titanium.worlds;

import dev.titanium.qol.QualityOfLife;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.Files;
import java.nio.file.FileVisitResult;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Backups {
   private static final Logger LOGGER = LoggerFactory.getLogger("Titanium");
   private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd_HH-mm-ss", Locale.ROOT);
   private static final long SHORTEST_VISIT = 30_000L;
   private static final int SAFETY_COPIES = 3;
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "Titanium world backups");
      thread.setDaemon(true);
      thread.setPriority(Thread.MIN_PRIORITY);
      return thread;
   });
   private static volatile CompletableFuture<?> work = CompletableFuture.completedFuture(null);
   private static volatile boolean restoring;
   private static volatile boolean leaving;
   private static volatile boolean closing;
   private static long openedAt;
   private static long savedAt;

   private Backups() {
   }

   public enum Reason {
      LEAVING,
      PLAYING,
      EDITING,
      MANUAL,
      RESTORING;

      String id() {
         return this.name().toLowerCase(Locale.ROOT);
      }

      boolean isAutomatic() {
         return this != MANUAL && this != RESTORING;
      }
   }

   public record Backup(Path file, String world, LocalDateTime time, Reason reason, long size) {
   }

   public static void register() {
      ServerLifecycleEvents.SERVER_STARTING.register(server -> {
         finish();
         leaving = false;
         openedAt = savedAt = System.currentTimeMillis();
      });
      ServerLifecycleEvents.SERVER_STOPPING.register(server -> leaving = true);
      ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
         if (isOwn(server) && QualityOfLife.BACKUP_LEAVING.on() && System.currentTimeMillis() - openedAt >= SHORTEST_VISIT) {
            Path world = folder(server);
            submit(() -> save(world, Reason.LEAVING, () -> false));
         }
      });
      ServerTickEvents.END_SERVER_TICK.register(server -> {
         int minutes = QualityOfLife.BACKUP_MINUTES.get();
         if (minutes > 0 && System.currentTimeMillis() - savedAt >= minutes * 60_000L && isOwn(server) && !server.isPaused()) {
            now(server, Reason.PLAYING);
         }
      });
      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         closing = true;
         finish();
      }, "Titanium backup end"));
   }

   private static boolean isOwn(MinecraftServer server) {
      return server.isSingleplayer();
   }

   private static void finish() {
      try {
         work.join();
      } catch (RuntimeException e) {
         LOGGER.warn("A world backup failed", e);
      }
   }

   public static boolean isWorking() {
      return !work.isDone();
   }

   static boolean isRestoring() {
      return restoring;
   }

   private interface Task {
      void run() throws IOException;
   }

   private static synchronized CompletableFuture<Boolean> submit(Task task) {
      CompletableFuture<Boolean> next = CompletableFuture.supplyAsync(() -> {
         try {
            task.run();
            return true;
         } catch (IOException | RuntimeException e) {
            LOGGER.warn("Titanium could not finish a world backup", e);
            return false;
         }
      }, WORKER);
      work = next;
      return next;
   }

   private static Path folder(MinecraftServer server) {
      return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
   }

   public static CompletableFuture<Boolean> now(MinecraftServer server, Reason reason) {
      savedAt = System.currentTimeMillis();
      CompletableFuture<Boolean> result = new CompletableFuture<>();
      server.execute(() -> {
         List<ServerLevel> held = new ArrayList<>();
         server.saveEverything(true, true, true);
         for (ServerLevel level : server.getAllLevels()) {
            if (!level.noSave) {
               level.noSave = true;
               held.add(level);
            }
         }
         Path world = folder(server);
         submit(() -> save(world, reason, () -> leaving)).whenComplete((done, problem) -> {
            server.execute(() -> held.forEach(level -> level.noSave = false));
            result.complete(problem == null && Boolean.TRUE.equals(done));
         });
      });
      return result;
   }

   private static Path home() {
      return FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize().resolve("backups").resolve("titanium");
   }

   private interface Cancel {
      boolean now();
   }

   private static final class Cancelled extends IOException {
   }

   private static long size(Path folder) throws IOException {
      try (Stream<Path> files = Files.walk(folder)) {
         return files.mapToLong(file -> Files.isRegularFile(file) ? file.toFile().length() : 0L).sum();
      }
   }

   private static void save(Path world, Reason reason, Cancel cancel) throws IOException {
      if (!Files.isDirectory(world)) {
         return;
      }
      Path folder = home().resolve(world.getFileName().toString());
      Files.createDirectories(folder);
      long size = size(world);
      if (Files.getFileStore(folder).getUsableSpace() < size + (1L << 30)) {
         throw new IOException("There is not enough free space for a backup of " + world.getFileName());
      }
      Path file = folder.resolve(TIME.format(LocalDateTime.now()) + "_" + reason.id() + ".zip"), draft = folder.resolve(file.getFileName() + ".part");
      long start = System.nanoTime();
      try (ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(draft), 1 << 18))) {
         out.setLevel(Deflater.BEST_SPEED);
         byte[] buffer = new byte[1 << 16];
         Files.walkFileTree(world, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path path, BasicFileAttributes attributes) throws IOException {
               if (!path.equals(world)) {
                  out.putNextEntry(new ZipEntry(world.relativize(path).toString().replace('\\', '/') + "/"));
                  out.closeEntry();
               }
               return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path path, BasicFileAttributes attributes) throws IOException {
               if (!attributes.isRegularFile() || path.getFileName().toString().equals("session.lock")) {
                  return FileVisitResult.CONTINUE;
               }
               out.setLevel(closing ? Deflater.NO_COMPRESSION : Deflater.BEST_SPEED);
               ZipEntry entry = new ZipEntry(world.relativize(path).toString().replace('\\', '/'));
               entry.setLastModifiedTime(attributes.lastModifiedTime());
               out.putNextEntry(entry);
               try (var in = Files.newInputStream(path)) {
                  for (int read; (read = in.read(buffer)) > 0; ) {
                     if (cancel.now()) {
                        throw new Cancelled();
                     }
                     out.write(buffer, 0, read);
                  }
               }
               out.closeEntry();
               return FileVisitResult.CONTINUE;
            }
         });
      } catch (Cancelled e) {
         Files.deleteIfExists(draft);
         return;
      } catch (IOException | RuntimeException e) {
         Files.deleteIfExists(draft);
         throw e;
      }
      move(draft, file);
      LOGGER.info("Titanium saved a backup of {} ({} MB in {} ms)", world.getFileName(), Files.size(file) >> 20, (System.nanoTime() - start) / 1_000_000L);
      tidy(world.getFileName().toString());
   }

   private static void move(Path from, Path to) throws IOException {
      try {
         Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e) {
         Files.move(from, to);
      }
   }

   private static void tidy(String world) throws IOException {
      int automatic = 0, safety = 0;
      for (Backup backup : of(home().resolve(world))) {
         boolean old = backup.reason.isAutomatic() ? ++automatic > QualityOfLife.BACKUP_KEEP.get() : backup.reason == Reason.RESTORING && ++safety > SAFETY_COPIES;
         if (old) {
            Files.deleteIfExists(backup.file);
         }
      }
   }

   private static List<Backup> of(Path folder) throws IOException {
      List<Backup> found = new ArrayList<>();
      try (Stream<Path> files = Files.list(folder)) {
         for (Path file : files.toList()) {
            String name = file.getFileName().toString();
            int split = name.lastIndexOf('_');
            if (name.endsWith(".zip") && split > 0) {
               try {
                  Reason reason = Reason.valueOf(name.substring(split + 1, name.length() - 4).toUpperCase(Locale.ROOT));
                  found.add(new Backup(file, folder.getFileName().toString(), LocalDateTime.parse(name.substring(0, split), TIME), reason, Files.size(file)));
               } catch (IllegalArgumentException | DateTimeParseException e) {
                  LOGGER.debug("{} is not a Titanium backup", file);
               }
            }
         }
      }
      found.sort(Comparator.comparing(Backup::time).reversed());
      return found;
   }

   public static List<Backup> all() {
      List<Backup> found = new ArrayList<>();
      Path home = home();
      if (Files.isDirectory(home)) {
         try (Stream<Path> worlds = Files.list(home)) {
            for (Path world : worlds.filter(Files::isDirectory).toList()) {
               found.addAll(of(world));
            }
         } catch (IOException e) {
            LOGGER.warn("Titanium could not list the world backups", e);
         }
      }
      found.sort(Comparator.comparing(Backup::time).reversed());
      return found;
   }

   public static CompletableFuture<Boolean> restore(Backup backup) {
      LevelStorageSource source = Minecraft.getInstance().getLevelSource();
      restoring = true;
      return submit(() -> {
         Path world = source.getLevelPath(backup.world).toAbsolutePath().normalize();
         Path fresh = home().resolve(".restoring"), old = home().resolve(".replaced");
         erase(fresh);
         unpack(backup.file, fresh);
         if (!Files.isRegularFile(fresh.resolve("level.dat"))) {
            erase(fresh);
            throw new IOException("There is no world in " + backup.file);
         }
         if (Files.isSymbolicLink(world)) {
            erase(fresh);
            throw new IOException("The world folder is a link: " + world);
         }
         if (Files.isDirectory(world)) {
            source.createAccess(backup.world).close();
            save(world, Reason.RESTORING, () -> false);
            erase(old);
            move(world, old);
         }
         try {
            move(fresh, world);
         } catch (IOException e) {
            if (Files.isDirectory(old) && !Files.exists(world)) {
               move(old, world);
            }
            throw e;
         }
         erase(old);
         LOGGER.info("Titanium restored {} from {}", backup.world, backup.file.getFileName());
      }).whenComplete((done, problem) -> restoring = false);
   }

   public static void delete(Backup backup) {
      try {
         Files.deleteIfExists(backup.file);
      } catch (IOException e) {
         LOGGER.warn("Titanium could not delete {}", backup.file, e);
      }
   }

   private static void unpack(Path file, Path folder) throws IOException {
      Files.createDirectories(folder);
      try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(Files.newInputStream(file), 1 << 18))) {
         for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
            Path target = folder.resolve(entry.getName()).normalize();
            if (!target.startsWith(folder)) {
               throw new IOException("A file in the backup leaves its folder: " + entry.getName());
            }
            if (entry.isDirectory()) {
               Files.createDirectories(target);
            } else {
               Files.createDirectories(target.getParent());
               Files.copy(in, target);
            }
         }
      }
   }

   private static void erase(Path folder) throws IOException {
      if (Files.isDirectory(folder)) {
         try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
               Files.delete(file);
            }
         }
      }
   }

   public static Component name(Reason reason) {
      return Component.translatable("titanium.backups.reason." + reason.id());
   }
}
