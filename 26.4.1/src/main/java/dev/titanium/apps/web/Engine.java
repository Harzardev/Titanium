package dev.titanium.apps.web;

import dev.titanium.computer.Computer;
import dev.titanium.core.TitaniumCore;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.HexFormat;
import java.util.Map;

public final class Engine implements AutoCloseable {
   public static final int SHIFT = 2;
   public static final int CONTROL = 4;
   public static final int ALT = 8;
   static final int HIDDEN = 0;
   static final int ACTIVE = 1;
   static final int WATCHED = 2;
   static final int SMOOTH = 60;
   private static final String WITHOUT_GRAPHICS_CARD = "disable-gpu disable-gpu-compositing";
   private static final long PICTURE_LIMIT = 10000L;
   private static final long CLOSE_LIMIT = 9000L;
   private static final int MANY = 4000;
   private static final int LONGEST = 1000;
   private static final int EAGER = Thread.NORM_PRIORITY + 1;
   private static Engine latest;
   private final Listener listener;
   private final Computer computer;
   private final LinkedBlockingQueue<String> lines = new LinkedBlockingQueue<>();
   private final Wanted[] wanted = new Wanted[Page.ALL.size()];
   private volatile boolean voice;
   private volatile boolean closed;
   private volatile boolean ready;
   private volatile boolean seen;
   private volatile long loadedAt;
   private volatile long watchedAt;
   private volatile Process process;
   private volatile Thread worker;
   private Engine before;

   interface Listener {
      void unpacking(int percent);

      void starting();

      void pictures(Page page, Path file);

      void title(Page page, String title);

      void address(Page page, String address);

      void cursor(Page page, int kind);

      void selected(String text);

      void outside(Page page, URI address);

      void playing(int state);

      void whole(boolean whole);

      void failed(Page page, String reason);

      void ended(String reason);
   }

   private static final class Wanted {
      private volatile boolean open;
      private volatile String size = "1280 800 1000";
      private volatile int visible;
      private volatile int rate = SMOOTH;
   }

   Engine(Listener listener, Computer computer, boolean voice) {
      this.listener = listener;
      this.computer = computer;
      this.voice = voice;
      for (int i = 0; i < this.wanted.length; i++) {
         this.wanted[i] = new Wanted();
      }
   }

   void start() {
      this.before = latest;
      latest = this;
      this.worker = thread(this::run, "Titanium Chromium", Thread.NORM_PRIORITY);
   }

   private static Thread thread(Runnable task, String name, int priority) {
      Thread thread = new Thread(task, name);
      thread.setDaemon(true);
      thread.setPriority(priority);
      thread.start();
      return thread;
   }

   static boolean isGone() {
      Engine last = latest;
      return last == null || last.closed && (last.worker == null || !last.worker.isAlive());
   }

   private void run() {
      try {
         if (this.before != null) {
            this.before.await();
            this.before = null;
         }
         Path engine = Chromium.prepare(this.computer, this.listener::unpacking, () -> this.closed);
         this.listener.starting();
         int code = this.session(engine, "");
         if (!this.closed && !this.seen) {
            TitaniumCore.LOGGER.info("Chromium showed no picture with the graphics card, it starts again without it");
            code = this.session(engine, WITHOUT_GRAPHICS_CARD);
         }
         if (!this.closed) {
            this.end("Chromium closed (" + code + ")");
         }
      } catch (InterruptedException e) {
         this.kill();
      } catch (IOException | RuntimeException e) {
         if (!this.closed) {
            TitaniumCore.LOGGER.warn("Chromium cannot be shown", e);
            this.end(e.getMessage() == null ? e.toString() : e.getMessage());
         }
      }
   }

   private void end(String reason) {
      if (!this.closed) {
         this.closed = true;
         this.listener.ended(reason);
      }
      this.kill();
   }

   private int session(Path engine, String switches) throws IOException, InterruptedException {
      Path folder = Chromium.folder(this.computer), profile = folder.resolve("profile"), frames = folder.resolve("frames");
      Files.createDirectories(profile);
      Files.createDirectories(frames);
      Path program = Chromium.program(this.computer, engine);
      ProcessBuilder builder = new ProcessBuilder(program.toString()).directory(engine.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
      Map<String, String> variables = builder.environment();
      variables.put("TITANIUM_HOME", Page.DISCORD.home);
      variables.put("TITANIUM_VIDEOS", Page.YOUTUBE.home);
      variables.put("TITANIUM_DATA", profile.toString());
      variables.put("TITANIUM_FRAMES", frames.toString());
      variables.put("TITANIUM_VOICE", this.voice ? "1" : "0");
      variables.put("TITANIUM_SWITCHES", switches);
      if (this.closed) {
         return 0;
      }
      this.loadedAt = 0L;
      this.ready = false;
      this.lines.clear();
      Process started = builder.start();
      this.process = started;
      Thread writer = thread(() -> this.write(started), "Titanium Chromium input", EAGER);
      try (BufferedReader reader = started.inputReader(StandardCharsets.US_ASCII)) {
         String line;
         while ((line = reader.readLine()) != null) {
            this.read(line);
         }
      }
      int code = started.waitFor();
      writer.join();
      return code;
   }

   private String beginning() {
      StringBuilder text = new StringBuilder(this.voice ? "O0 1\n" : "O0 0\n");
      for (int i = 0; i < this.wanted.length; i++) {
         Wanted page = this.wanted[i];
         text.append('S').append(i).append(' ').append(page.size).append("\nG").append(i).append(' ').append(page.rate).append("\nV").append(i).append(' ').append(page.visible).append('\n');
         if (page.open) {
            text.append('N').append(i).append('\n');
         }
      }
      return text.toString();
   }

   private boolean isWatched() {
      for (Wanted page : this.wanted) {
         if (page.open && page.visible != HIDDEN) {
            return true;
         }
      }
      return false;
   }

   private void write(Process target) {
      StringBuilder text = new StringBuilder();
      try (OutputStream output = target.getOutputStream()) {
         send(output, this.beginning());
         while (target.isAlive()) {
            String line = this.closed ? null : this.lines.poll(500L, TimeUnit.MILLISECONDS);
            if (this.closed) {
               send(output, "Q\n");
               if (!target.waitFor(CLOSE_LIMIT, TimeUnit.MILLISECONDS)) {
                  stop(target.toHandle());
               }
               return;
            }
            if (line == null) {
               if (!this.seen && this.isWatched() && this.loadedAt != 0L && System.currentTimeMillis() - Math.max(this.loadedAt, this.watchedAt) > PICTURE_LIMIT) {
                  stop(target.toHandle());
               }
               continue;
            }
            text.setLength(0);
            while (line != null) {
               text.append(line).append('\n');
               line = this.lines.poll();
            }
            send(output, text.toString());
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.debug("Chromium does not listen any more", e);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }

   private static void send(OutputStream output, String text) throws IOException {
      output.write(text.getBytes(StandardCharsets.US_ASCII));
      output.flush();
   }

   private void read(String line) throws IOException {
      if (line.length() < 3 || this.closed) {
         return;
      }
      int number = line.charAt(1) - '0';
      String text;
      if (number < 0 || number >= this.wanted.length) {
         return;
      }
      try {
         text = new String(HexFormat.of().parseHex(line, 3, line.length()), StandardCharsets.UTF_8);
      } catch (IllegalArgumentException e) {
         return;
      }
      Page page = Page.ALL.get(number);
      switch (line.charAt(0)) {
         case 'R' -> this.ready = true;
         case 'M' -> {
            this.seen = true;
            this.listener.pictures(page, Path.of(text));
         }
         case 'L' -> {
            if (this.loadedAt == 0L) {
               this.loadedAt = System.currentTimeMillis();
            }
         }
         case 'T' -> this.listener.title(page, text);
         case 'A' -> this.listener.address(page, text);
         case 'C' -> this.listener.cursor(page, number(text));
         case 'X' -> this.listener.selected(text);
         case 'O' -> this.leave(page, text);
         case 'I' -> this.listener.playing(number(text));
         case 'F' -> this.listener.whole(text.equals("1"));
         case 'N' -> this.fail(page, page.name + " cannot be reached (" + text + ")");
         case 'E' -> {
            if (!this.ready) {
               throw new IOException(text);
            }
            this.fail(page, text);
         }
         default -> {
         }
      }
   }

   private static int number(String text) {
      try {
         return Integer.parseInt(text);
      } catch (NumberFormatException e) {
         return 0;
      }
   }

   private void fail(Page page, String reason) {
      TitaniumCore.LOGGER.warn("{} cannot be shown: {}", page.name, reason);
      this.close(page);
      this.listener.failed(page, reason);
   }

   private void leave(Page page, String address) {
      try {
         URI uri = URI.create(address);
         if ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) {
            this.listener.outside(page, uri);
         }
      } catch (IllegalArgumentException e) {
         TitaniumCore.LOGGER.debug("A link in {} cannot be opened", page.name);
      }
   }

   private void send(char kind, Page page, String rest) {
      if (!this.closed && this.lines.size() < MANY) {
         this.lines.add(kind + Integer.toString(page.number) + (rest.isEmpty() ? "" : " " + rest));
      }
   }

   boolean isOpen(Page page) {
      return !this.closed && this.wanted[page.number].open;
   }

   boolean isEmpty() {
      for (Wanted page : this.wanted) {
         if (page.open) {
            return false;
         }
      }
      return true;
   }

   void open(Page page) {
      if (!this.wanted[page.number].open) {
         this.wanted[page.number].open = true;
         this.send('N', page, "");
      }
   }

   void close(Page page) {
      if (this.wanted[page.number].open) {
         this.wanted[page.number].open = false;
         this.send('Z', page, "");
      }
   }

   void resize(Page page, int width, int height, double scale) {
      String size = width + " " + height + " " + Math.round(scale * 1000.0);
      if (!size.equals(this.wanted[page.number].size)) {
         this.wanted[page.number].size = size;
         this.send('S', page, size);
      }
   }

   void show(Page page, int visible) {
      if (this.wanted[page.number].visible != visible) {
         this.wanted[page.number].visible = visible;
         this.watchedAt = System.currentTimeMillis();
         this.send('V', page, Integer.toString(visible));
      }
   }

   void rate(Page page, int rate) {
      if (this.wanted[page.number].rate != rate) {
         this.wanted[page.number].rate = rate;
         this.send('G', page, Integer.toString(rate));
      }
   }

   void fill(Page page, boolean whole) {
      this.send('F', page, whole ? "1" : "0");
   }

   void ask(Page page) {
      this.send('I', page, "");
   }

   void playOrPause(Page page) {
      this.send('P', page, "");
   }

   void move(Page page, double x, double y, int keys) {
      this.send('M', page, Math.round(x) + " " + Math.round(y) + " " + keys);
   }

   void wheel(Page page, double x, double y, double across, double up, int keys) {
      this.send('W', page, Math.round(x) + " " + Math.round(y) + " " + Math.round(across) + " " + Math.round(up) + " " + keys);
   }

   void press(Page page, double x, double y, int button, boolean down, int clicks, int keys) {
      this.send('B', page, Math.round(x) + " " + Math.round(y) + " " + button + " " + (down ? 1 : 0) + " " + clicks + " " + keys);
   }

   void type(Page page, String text) {
      for (int start = 0; start < text.length(); ) {
         int end = Math.min(text.length(), start + LONGEST);
         if (end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
         }
         this.send('T', page, HexFormat.of().formatHex(text.substring(start, end).getBytes(StandardCharsets.UTF_8)));
         start = end;
      }
   }

   void stroke(Page page, int key, int keys) {
      this.send('K', page, key + " " + keys + " " + (key == Keys.ENTER ? Keys.ENTER : 0));
   }

   void edit(Page page, String name) {
      this.send('D', page, name);
   }

   void paste(Page page, String text) {
      if (this.computer == Computer.WINDOWS || text.isEmpty()) {
         this.edit(page, "paste");
         return;
      }
      String[] parts = text.replace("\r", "").split("\n", -1);
      for (int i = 0; i < parts.length; i++) {
         if (i > 0) {
            this.stroke(page, Keys.ENTER, SHIFT);
         }
         this.type(page, parts[i]);
      }
   }

   void home(Page page) {
      this.send('H', page, "");
   }

   void voice(boolean on) {
      if (this.voice != on) {
         this.voice = on;
         this.send('O', Page.DISCORD, on ? "1" : "0");
      }
   }

   private static void stop(ProcessHandle handle) {
      handle.descendants().forEach(ProcessHandle::destroyForcibly);
      handle.destroyForcibly();
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         this.lines.add("");
      }
   }

   void kill() {
      Process running = this.process;
      if (running != null && running.isAlive()) {
         stop(running.toHandle());
      }
   }

   void await() {
      Thread running = this.worker;
      if (running != null) {
         try {
            running.join(CLOSE_LIMIT + 1000L);
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }
         this.kill();
      }
   }
}
