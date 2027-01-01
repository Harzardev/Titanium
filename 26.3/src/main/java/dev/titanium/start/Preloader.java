package dev.titanium.start;

import dev.titanium.core.config.Option;
import dev.titanium.core.TitaniumCore;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.List;

public final class Preloader {
   private static final String LIST = "/titanium-start/classes.txt";
   private static final int MOST_HELPERS = 3;
   private static final int PROCESSORS_EACH = 4;
   private final AtomicInteger next = new AtomicInteger();
   private final AtomicInteger missed = new AtomicInteger();
   private final AtomicInteger working = new AtomicInteger();
   private final long started = System.nanoTime();
   private List<String> names = List.of();

   private Preloader() {
   }

   public static void start() {
      int helpers = Math.min(MOST_HELPERS, Runtime.getRuntime().availableProcessors() / PROCESSORS_EACH);
      if (helpers > 0 && Option.PRELOADING.on()) {
         Preloader preloader = new Preloader();
         thread(() -> preloader.prepare(helpers), 0);
      }
   }

   private static void thread(Runnable task, int number) {
      Thread thread = new Thread(task, "Titanium start " + number);
      thread.setDaemon(true);
      thread.start();
   }

   private void prepare(int helpers) {
      try (InputStream stream = Preloader.class.getResourceAsStream(LIST)) {
         if (stream == null) {
            return;
         }
         this.names = new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
      } catch (IOException e) {
         TitaniumCore.LOGGER.debug("The list for a faster start cannot be read", e);
         return;
      }
      this.working.set(helpers);
      for (int i = 1; i < helpers; i++) {
         thread(this::load, i);
      }
      this.load();
   }

   private void load() {
      ClassLoader loader = Preloader.class.getClassLoader();
      int at;
      while ((at = this.next.getAndIncrement()) < this.names.size()) {
         try {
            Class.forName(this.names.get(at), false, loader).getDeclaredConstructors();
         } catch (ClassNotFoundException | LinkageError | RuntimeException e) {
            this.missed.incrementAndGet();
         }
      }
      if (this.working.decrementAndGet() == 0) {
         long millis = (System.nanoTime() - this.started) / 1_000_000L;
         TitaniumCore.LOGGER.info("Loaded {} parts of Minecraft ahead in {} ms, {} not needed", this.names.size() - this.missed.get(), millis, this.missed.get());
      }
   }
}
