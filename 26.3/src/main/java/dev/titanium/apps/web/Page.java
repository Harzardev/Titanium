package dev.titanium.apps.web;

import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Toggle;
import dev.titanium.ui.Painted;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class Page {
   public static final Page DISCORD = new Page(0, "Discord", QualityOfLife.DISCORD, System.getProperty("titanium.discord.page", "https://discord.com/app"));
   public static final Page YOUTUBE = new Page(1, "YouTube", QualityOfLife.YOUTUBE, "https://www.youtube.com/");
   public static final List<Page> ALL = List.of(DISCORD, YOUTUBE);
   final int number;
   final String name;
   final String home;
   final Painted picture;
   private final Toggle toggle;
   private volatile Path arrived;
   private Frames frames;
   volatile State state = State.OFF;
   volatile String problem = "";
   volatile int cursor;
   long hiddenSince;

   enum State {
      OFF,
      STARTING,
      RUNNING,
      SLEEPING,
      FAILED
   }

   private Page(int number, String name, Toggle toggle, String home) {
      this.number = number;
      this.name = name;
      this.toggle = toggle;
      this.home = home;
      this.picture = new Painted("Titanium " + name);
   }

   boolean isOn() {
      return this.toggle.on();
   }

   boolean isRunning() {
      return this.state == State.RUNNING && this.picture.isReady();
   }

   void begin() {
      this.clear();
      this.state = State.STARTING;
      this.problem = "";
   }

   void fail(String reason) {
      this.clear();
      this.state = State.FAILED;
      this.problem = reason;
   }

   void clear() {
      this.hiddenSince = 0L;
      this.cursor = 0;
      this.arrived = null;
      if (this.frames != null) {
         this.frames.close();
         this.frames = null;
      }
      this.picture.close();
   }

   void arrive(Path file) {
      this.arrived = file;
   }

   void update() {
      Path next = this.arrived;
      if (next != null) {
         this.arrived = null;
         if (this.frames != null) {
            this.frames.close();
            this.frames = null;
         }
         try {
            this.frames = new Frames(next);
         } catch (IOException e) {
            TitaniumCore.LOGGER.debug("A picture of {} is already gone", this.name, e);
         }
      }
      if (this.frames != null && this.frames.paint(this.picture)) {
         this.state = State.RUNNING;
      }
   }
}
