package dev.titanium.apps.web;

import dev.titanium.computer.Computer;
import dev.titanium.ui.Painted;
import java.net.URI;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentLinkedQueue;

public class EngineTest {
   static final long begin = System.currentTimeMillis();
   static final Frames[] FRAMES = new Frames[2];
   static final Painted[] PAINTED = {new Painted(), new Painted()};
   static final Path[] ARRIVED = new Path[2];
   static volatile int playing = -1;
   static volatile boolean whole;
   static volatile String ended;

   static void print(String text) {
      System.out.printf("%6.1f  %s%n", (System.currentTimeMillis() - begin) / 1000.0, text);
   }

   static void paint(double seconds) throws Exception {
      long until = System.currentTimeMillis() + (long) (seconds * 1000);
      while (System.currentTimeMillis() < until) {
         for (int i = 0; i < 2; i++) {
            synchronized (ARRIVED) {
               if (ARRIVED[i] != null) {
                  if (FRAMES[i] != null) {
                     FRAMES[i].close();
                  }
                  FRAMES[i] = new Frames(ARRIVED[i]);
                  ARRIVED[i] = null;
               }
            }
            if (FRAMES[i] != null) {
               FRAMES[i].paint(PAINTED[i]);
            }
         }
         Thread.sleep(16);
      }
   }

   static void check(String what, boolean good) {
      print((good ? "OK    " : "WRONG ") + what);
   }

   public static void main(String[] args) throws Exception {
      int[] last = {-10};
      Engine engine = new Engine(new Engine.Listener() {
         @Override
         public void unpacking(int percent) {
            if (percent >= last[0] + 25) {
               last[0] = percent;
               print("unpacking " + percent);
            }
         }

         @Override
         public void starting() {
            print("starting");
         }

         @Override
         public void pictures(Page page, Path file) {
            synchronized (ARRIVED) {
               ARRIVED[page.number] = file;
            }
         }

         @Override
         public void title(Page page, String title) {
         }

         @Override
         public void address(Page page, String address) {
            print(page.name + " " + address);
         }

         @Override
         public void cursor(Page page, int kind) {
         }

         @Override
         public void selected(String text) {
         }

         @Override
         public void outside(Page page, URI address) {
            print("outside " + address);
         }

         @Override
         public void playing(int state) {
            playing = state;
         }

         @Override
         public void whole(boolean now) {
            whole = now;
         }

         @Override
         public void failed(Page page, String reason) {
            print("failed " + page.name + " " + reason);
         }

         @Override
         public void ended(String reason) {
            ended = reason;
            print("ended " + reason);
         }
      }, Computer.WINDOWS, false);
      engine.resize(Page.YOUTUBE, 1280, 720, 1.0);
      engine.show(Page.YOUTUBE, Engine.ACTIVE);
      engine.open(Page.YOUTUBE);
      engine.start();
      long limit = System.currentTimeMillis() + 60000;
      while (!PAINTED[1].isReady() && System.currentTimeMillis() < limit) {
         paint(0.2);
      }
      check("first YouTube picture " + PAINTED[1].width + "x" + PAINTED[1].height, PAINTED[1].width == 1280 && PAINTED[1].height == 720);
      engine.resize(Page.DISCORD, 800, 600, 1.25);
      engine.show(Page.DISCORD, Engine.ACTIVE);
      engine.show(Page.YOUTUBE, Engine.WATCHED);
      engine.open(Page.DISCORD);
      for (int i = 0; i < 100 && !PAINTED[0].isReady(); i++) {
         paint(0.2);
      }
      check("first Discord picture " + PAINTED[0].width + "x" + PAINTED[0].height, PAINTED[0].width == 1000 && PAINTED[0].height == 750);
      long asked = System.currentTimeMillis();
      engine.ask(Page.YOUTUBE);
      for (int i = 0; i < 60 && playing < 0; i++) {
         paint(0.1);
      }
      print("answer took " + (System.currentTimeMillis() - asked) + " ms");
      check("YouTube answers, state " + playing, playing >= 0);
      engine.resize(Page.YOUTUBE, 640, 360, 0.75);
      engine.rate(Page.YOUTUBE, 30);
      for (int i = 0; i < 4 && !whole; i++) {
         engine.fill(Page.YOUTUBE, true);
         paint(1.5);
      }
      long shrunk = System.currentTimeMillis();
      for (int i = 0; i < 60 && PAINTED[1].width != 480; i++) {
         paint(0.1);
      }
      print("new size after another " + (System.currentTimeMillis() - shrunk) + " ms");
      check("small player " + PAINTED[1].width + "x" + PAINTED[1].height + " filled " + whole, whole && PAINTED[1].width == 480 && PAINTED[1].height == 270);
      engine.close(Page.DISCORD);
      paint(1);
      check("Discord is closed, YouTube stays", !engine.isOpen(Page.DISCORD) && engine.isOpen(Page.YOUTUBE) && !engine.isEmpty() && ended == null);
      engine.fill(Page.YOUTUBE, false);
      paint(0.7);
      check("back to the page", !whole);
      engine.close();
      long started = System.currentTimeMillis();
      while (!Engine.isGone() && System.currentTimeMillis() - started < 15000) {
         Thread.sleep(50);
      }
      check("Chromium is gone after " + (System.currentTimeMillis() - started) + " ms", Engine.isGone());
      for (Frames frames : FRAMES) {
         if (frames != null) {
            frames.close();
         }
      }
   }
}
