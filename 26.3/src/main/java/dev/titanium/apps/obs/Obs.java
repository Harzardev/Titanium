package dev.titanium.apps.obs;

import com.google.gson.JsonObject;
import dev.titanium.apps.Private;
import dev.titanium.apps.Wire;
import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Obs {
   public static final String PASSWORD = "obs.password";
   private static final int HELLO = 0;
   private static final int IDENTIFY = 1;
   private static final int IDENTIFIED = 2;
   private static final int EVENT = 5;
   private static final int REQUEST = 6;
   private static final int RESPONSE = 7;
   private static final int OUTPUT_EVENTS = 1 << 6;
   private static final int WRONG_PASSWORD = 4009;
   private static final long RETRY = 5000L;
   private static final long CHECK = 4000L;
   private static final long DEATH_DELAY = 1500L;
   private static volatile State state = State.OFF;
   private static volatile boolean recording;
   private static volatile boolean replaying;
   private static volatile boolean replayPossible = true;
   private static long checkAt;
   private static volatile long recordingSince;
   private static Wire wire;
   private static int generation;
   private static long retryAt;
   private static long deathClip;
   private static boolean dead;
   private static String used = "";

   public enum State {
      OFF,
      SEARCHING,
      WRONG_PASSWORD,
      READY
   }

   private Obs() {
   }

   public static boolean isRecording() {
      return recording;
   }

   public static State state() {
      return state;
   }

   public static Component describe() {
      String key = "titanium.obs.state." + state.name().toLowerCase(Locale.ROOT);
      return Component.translatable(state == State.READY && !replayPossible ? "titanium.obs.state.no_replay" : key);
   }

   public static List<String> sign() {
      if (state != State.READY) {
         return List.of();
      }
      if (recording) {
         long seconds = (System.currentTimeMillis() - recordingSince) / 1000L;
         return List.of(String.format(Locale.ROOT, "\u25CF REC %d:%02d", seconds / 60L, seconds % 60L));
      }
      return replaying ? List.of("\u25CF " + Component.translatable("titanium.obs.sign.ready").getString()) : List.of("OBS");
   }

   public static void tick(Minecraft minecraft) {
      long now = System.currentTimeMillis();
      String wanted = QualityOfLife.OBS.on() ? QualityOfLife.OBS_PORT.get() + " " + Private.get(PASSWORD) : "";
      if (!wanted.equals(used)) {
         used = wanted;
         disconnect();
         state = wanted.isEmpty() ? State.OFF : State.SEARCHING;
         retryAt = now;
      }
      if (state != State.OFF && state != State.READY && retryAt != 0L && now >= retryAt) {
         connect();
      }
      if (state == State.READY && !replayPossible && now >= checkAt) {
         checkAt = now + CHECK;
         request("GetReplayBufferStatus");
      }
      boolean dying = minecraft.player != null && minecraft.player.isDeadOrDying();
      if (dying && !dead && QualityOfLife.OBS_DEATH.on() && state == State.READY && replaying) {
         deathClip = now + DEATH_DELAY;
      }
      dead = dying;
      if (deathClip != 0L && now >= deathClip) {
         deathClip = 0L;
         clip();
      }
   }

   private static synchronized void connect() {
      retryAt = 0L;
      int own = ++generation;
      Wire.open(QualityOfLife.OBS_PORT.get(), "/", message -> read(own, message), code -> lost(own, code)).whenComplete((opened, error) -> {
         synchronized (Obs.class) {
            if (own != generation) {
               if (opened != null) {
                  opened.close();
               }
            } else if (error != null) {
               lost(own, 0);
            } else {
               wire = opened;
               if (hello != null) {
                  identify(hello);
               }
            }
         }
      });
   }

   private static JsonObject hello;

   private static synchronized void lost(int own, int code) {
      if (own != generation) {
         return;
      }
      wire = null;
      hello = null;
      recording = false;
      replaying = false;
      state = code == WRONG_PASSWORD ? State.WRONG_PASSWORD : State.SEARCHING;
      retryAt = System.currentTimeMillis() + RETRY;
   }

   private static synchronized void disconnect() {
      generation++;
      if (wire != null) {
         wire.close();
         wire = null;
      }
      hello = null;
      recording = false;
      replaying = false;
      retryAt = 0L;
   }

   public static void close() {
      disconnect();
      state = State.OFF;
      used = "";
   }

   private static void send(int operation, JsonObject data) {
      Wire current = wire;
      if (current != null) {
         JsonObject message = new JsonObject();
         message.addProperty("op", operation);
         message.add("d", data);
         current.send(message);
      }
   }

   private static void request(String type) {
      JsonObject data = new JsonObject();
      data.addProperty("requestType", type);
      data.addProperty("requestId", type);
      send(REQUEST, data);
   }

   private static synchronized void read(int own, JsonObject message) {
      if (own != generation) {
         return;
      }
      JsonObject data = message.getAsJsonObject("d");
      switch (message.get("op").getAsInt()) {
         case HELLO -> {
            hello = data;
            if (wire != null) {
               identify(data);
            }
         }
         case IDENTIFIED -> {
            state = State.READY;
            replayPossible = true;
            request("GetRecordStatus");
            request("GetReplayBufferStatus");
         }
         case EVENT -> event(data.get("eventType").getAsString(), data.has("eventData") ? data.getAsJsonObject("eventData") : new JsonObject());
         case RESPONSE -> answer(
            data.get("requestType").getAsString(), data.getAsJsonObject("requestStatus").get("result").getAsBoolean(),
            data.has("responseData") && data.get("responseData").isJsonObject() ? data.getAsJsonObject("responseData") : new JsonObject()
         );
         default -> {
         }
      }
   }

   private static void identify(JsonObject greeting) {
      JsonObject data = new JsonObject();
      data.addProperty("rpcVersion", 1);
      data.addProperty("eventSubscriptions", OUTPUT_EVENTS);
      if (greeting.has("authentication")) {
         JsonObject secret = greeting.getAsJsonObject("authentication");
         String mixed = hash(Private.get(PASSWORD) + secret.get("salt").getAsString());
         data.addProperty("authentication", hash(mixed + secret.get("challenge").getAsString()));
      }
      hello = null;
      send(IDENTIFY, data);
   }

   private static String hash(String text) {
      try {
         return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   private static void event(String type, JsonObject data) {
      switch (type) {
         case "RecordStateChanged" -> {
            boolean now = data.get("outputActive").getAsBoolean();
            String step = data.has("outputState") ? data.get("outputState").getAsString() : "";
            if (step.endsWith("STARTED") || step.endsWith("STOPPED")) {
               recording = now;
               recordingSince = System.currentTimeMillis();
               tell(now ? "titanium.obs.recording" : "titanium.obs.recorded");
            }
         }
         case "ReplayBufferStateChanged" -> replaying = data.get("outputActive").getAsBoolean();
         case "ReplayBufferSaved" -> tell("titanium.obs.saved");
         default -> {
         }
      }
   }

   private static void answer(String type, boolean fine, JsonObject data) {
      switch (type) {
         case "GetRecordStatus" -> {
            recording = fine && data.get("outputActive").getAsBoolean();
            recordingSince = System.currentTimeMillis() - (fine ? data.get("outputDuration").getAsLong() : 0L);
         }
         case "GetReplayBufferStatus" -> {
            replayPossible = fine;
            replaying = fine && data.get("outputActive").getAsBoolean();
            if (fine && !replaying && QualityOfLife.OBS_START.on()) {
               request("StartReplayBuffer");
            }
         }
         case "SaveReplayBuffer", "StartReplayBuffer" -> {
            if (!fine) {
               tell("titanium.obs.no_replay");
            }
         }
         case "ToggleRecord" -> {
            if (!fine) {
               tell("titanium.obs.no_record");
            }
         }
         default -> {
         }
      }
      if (!fine && !type.equals("GetReplayBufferStatus")) {
         TitaniumCore.LOGGER.info("OBS refused {}", type);
      }
   }

   public static void clip() {
      if (state != State.READY) {
         tell(state == State.OFF ? "titanium.obs.off" : "titanium.obs.missing");
      } else if (!replayPossible) {
         tell("titanium.obs.no_replay");
      } else if (!replaying) {
         request("StartReplayBuffer");
         tell("titanium.obs.started");
      } else {
         request("SaveReplayBuffer");
      }
   }

   public static void record() {
      if (state == State.READY) {
         request("ToggleRecord");
      } else {
         tell(state == State.OFF ? "titanium.obs.off" : "titanium.obs.missing");
      }
   }

   private static void tell(String key) {
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.execute(() -> {
         if (minecraft.player != null && QualityOfLife.EXTRAS.on()) {
            minecraft.player.sendOverlayMessage(Component.translatable(key));
         }
      });
   }
}
