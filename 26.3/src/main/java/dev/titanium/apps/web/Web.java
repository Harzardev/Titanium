package dev.titanium.apps.web;

import dev.titanium.computer.Computer;
import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public final class Web {
   static final long SLEEP_AFTER = 5L * 60L * 1000L;
   private static final Pattern COUNT = Pattern.compile("^\\((\\d+)\\)");
   private static final String ACCOUNTS = "accounts.google.com";
   private static final int NOT_UNPACKING = -1;
   private static final int LOOK_EVERY = 100;
   private static volatile Engine engine;
   private static volatile int unread;
   private static volatile int unpacked = NOT_UNPACKING;
   private static boolean blocked;
   private static boolean wasAwake;
   private static int ticks;

   private Web() {
   }

   public static boolean isPossible() {
      return isPossible(Computer.chosen());
   }

   public static boolean isPossible(Computer computer) {
      return computer != null && computer != Computer.MACOS && Chromium.isPacked(computer);
   }

   public static Component impossible() {
      return impossible(Computer.chosen());
   }

   public static Component impossible(Computer computer) {
      return computer == null || computer == Computer.MACOS
         ? Component.translatable("titanium.discord.impossible") : Component.translatable("titanium.discord.other_file", computer.title());
   }

   public static boolean isOn() {
      return (Page.DISCORD.isOn() || Page.YOUTUBE.isOn()) && isPossible();
   }

   public static boolean isBlocked() {
      return blocked;
   }

   public static boolean isPacked() {
      return Chromium.isPacked(Computer.WINDOWS) || Chromium.isPacked(Computer.LINUX);
   }

   public static Component text(String key) {
      return Component.translatable(isPacked() ? key : key + ".without");
   }

   static Engine engine() {
      return engine;
   }

   static int unread() {
      return unread;
   }

   static int unpacked() {
      return unpacked;
   }

   static boolean isOpen(Page page) {
      Engine running = engine;
      return running != null && running.isOpen(page);
   }

   static boolean isUsable(Page page) {
      return isOpen(page) && page.isRunning();
   }

   static void wake(Page page, int width, int height, double scale, int visible, int rate) {
      if (blocked) {
         return;
      }
      Engine running = engine;
      boolean fresh = running == null;
      if (fresh) {
         Listener listener = new Listener();
         running = new Engine(listener, Computer.chosen(), QualityOfLife.DISCORD_VOICE.on());
         listener.owner = running;
         engine = running;
      }
      page.hiddenSince = visible == Engine.HIDDEN ? System.currentTimeMillis() : 0L;
      running.resize(page, width, height, scale);
      running.rate(page, rate);
      running.show(page, visible);
      if (!running.isOpen(page)) {
         page.begin();
         running.open(page);
      }
      if (fresh) {
         running.start();
      }
   }

   static void retry(Page page) {
      close(page);
   }

   static void hide(Page page) {
      if (isOpen(page)) {
         engine.show(page, Engine.HIDDEN);
         page.hiddenSince = System.currentTimeMillis();
      }
   }

   static void close(Page page) {
      Engine running = engine;
      if (running != null) {
         running.close(page);
      }
      page.clear();
      page.state = Page.State.OFF;
      if (page == Page.DISCORD) {
         unread = 0;
      } else {
         Videos.forget();
      }
      if (running != null && running.isEmpty()) {
         stop();
      }
   }

   public static void stop() {
      Engine running = engine;
      engine = null;
      if (running != null) {
         running.close();
      }
      unread = 0;
      unpacked = NOT_UNPACKING;
      Videos.forget();
      for (Page page : Page.ALL) {
         page.clear();
         page.state = Page.State.OFF;
      }
   }

   public static void abandon() {
      Engine running = engine;
      if (running != null) {
         running.kill();
      }
   }

   public static void quit() {
      Engine running = engine;
      stop();
      if (running != null) {
         running.await();
      }
   }

   public static void forget(boolean everything) {
      Engine running = engine;
      stop();
      Path folder = Chromium.folder(Computer.chosen());
      List<String> names = everything ? List.of("profile", "frames", "firefox", "chromium") : List.of("profile/YouTube");
      Thread cleaner = new Thread(() -> {
         if (running != null) {
            running.await();
         }
         names.forEach(name -> Chromium.remove(folder.resolve(name)));
      }, "Titanium Chromium cleaner");
      cleaner.setDaemon(true);
      cleaner.start();
   }

   public static boolean isListening() {
      return isOpen(Page.DISCORD) && QualityOfLife.DISCORD_VOICE.on();
   }

   public static void block() {
      wasAwake = isOpen(Page.DISCORD);
      blocked = true;
      stop();
   }

   public static boolean isGone() {
      return engine == null && Engine.isGone();
   }

   public static void unblock() {
      if (blocked) {
         blocked = false;
         if (wasAwake && Page.DISCORD.isOn() && isPossible() && !QualityOfLife.DISCORD_HIDDEN.is(QualityOfLife.DiscordHidden.CLOSE)) {
            WebWindow.wake(Page.DISCORD, Engine.HIDDEN);
         }
      }
   }

   public static void tick() {
      if (engine == null) {
         return;
      }
      if (!isOn()) {
         stop();
         return;
      }
      for (Page page : Page.ALL) {
         if (!page.isOn() && isOpen(page)) {
            close(page);
         }
      }
      if (engine == null) {
         return;
      }
      engine.voice(QualityOfLife.DISCORD_VOICE.on());
      if (Page.DISCORD.hiddenSince != 0L && QualityOfLife.DISCORD_HIDDEN.is(QualityOfLife.DiscordHidden.SLEEP) && !QualityOfLife.DISCORD_VOICE.on()
         && System.currentTimeMillis() - Page.DISCORD.hiddenSince > SLEEP_AFTER) {
         sleep(Page.DISCORD);
      }
      Videos.tick();
      if (++ticks % LOOK_EVERY == 0) {
         Memory.look();
      }
      if (Memory.isTight()) {
         save();
      }
   }

   static void sleep(Page page) {
      close(page);
      page.state = Page.State.SLEEPING;
   }

   private static void save() {
      for (Page page : Page.ALL) {
         boolean busy = page == Page.DISCORD ? QualityOfLife.DISCORD_VOICE.on() : Videos.isPlaying();
         if (isOpen(page) && page.hiddenSince != 0L && !busy) {
            TitaniumCore.LOGGER.info("The computer is almost out of memory, {} goes to sleep", page.name);
            sleep(page);
            Memory.relax();
            return;
         }
      }
   }

   private static final class Listener implements Engine.Listener {
      private Engine owner;

      private boolean isCurrent() {
         return this.owner != null && this.owner == engine;
      }

      private void later(Runnable action) {
         Minecraft.getInstance().execute(() -> {
            if (this.isCurrent()) {
               action.run();
            }
         });
      }

      @Override
      public void unpacking(int percent) {
         if (this.isCurrent()) {
            unpacked = percent;
         }
      }

      @Override
      public void starting() {
         if (this.isCurrent()) {
            unpacked = NOT_UNPACKING;
         }
      }

      @Override
      public void pictures(Page page, Path file) {
         this.later(() -> {
            if (isOpen(page)) {
               page.arrive(file);
            }
         });
      }

      @Override
      public void title(Page page, String title) {
         if (page != Page.DISCORD || !this.isCurrent()) {
            return;
         }
         Matcher count = COUNT.matcher(title);
         int now = count.find() ? Math.min(99, Integer.parseInt(count.group(1).length() > 3 ? "99" : count.group(1))) : 0;
         this.later(() -> {
            if (now > unread && page.hiddenSince != 0L && QualityOfLife.DISCORD_SOUND.on()) {
               Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4F, 0.6F));
            }
            unread = now;
         });
      }

      @Override
      public void address(Page page, String address) {
         if (page == Page.YOUTUBE) {
            this.later(() -> Videos.visited(address));
         }
      }

      @Override
      public void cursor(Page page, int kind) {
         if (this.isCurrent()) {
            page.cursor = kind;
         }
      }

      @Override
      public void selected(String text) {
         if (Computer.is(Computer.LINUX)) {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.execute(() -> minecraft.keyboardHandler.setClipboard(text));
         }
      }

      @Override
      public void outside(Page page, URI address) {
         this.later(() -> {
            if (page == Page.YOUTUBE && ACCOUNTS.equals(address.getHost())) {
               WebWindow.tell(Component.translatable("titanium.youtube.guest"));
            } else if (Minecraft.getInstance().gui.screen() instanceof WebScreen screen) {
               ConfirmLinkScreen.confirmLinkNow(screen, address, false);
            }
         });
      }

      @Override
      public void playing(int state) {
         this.later(() -> Videos.answered(state));
      }

      @Override
      public void whole(boolean whole) {
         this.later(() -> Videos.filled(whole));
      }

      @Override
      public void failed(Page page, String reason) {
         this.later(() -> {
            page.fail(reason);
            if (page == Page.YOUTUBE) {
               Videos.forget();
            }
            if (this.owner.isEmpty()) {
               engine = null;
               this.owner.close();
            }
         });
      }

      @Override
      public void ended(String reason) {
         Minecraft.getInstance().execute(() -> {
            if (this.isCurrent()) {
               List<Page> open = Page.ALL.stream().filter(page -> page.state != Page.State.OFF && page.state != Page.State.SLEEPING).toList();
               stop();
               open.forEach(page -> page.fail(reason));
            }
         });
      }
   }
}
