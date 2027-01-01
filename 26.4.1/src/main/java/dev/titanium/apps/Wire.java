package dev.titanium.apps;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.titanium.core.TitaniumCore;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.URI;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class Wire implements WebSocket.Listener, AutoCloseable {
   private static final Duration PATIENCE = Duration.ofSeconds(5L);
   private static final int NORMAL = 1000;
   private static final int LOST = 1006;
   private static HttpClient client;
   private final StringBuilder text = new StringBuilder();
   private final Consumer<JsonObject> incoming;
   private final IntConsumer ended;
   private CompletableFuture<?> sending = CompletableFuture.completedFuture(null);
   private WebSocket socket;
   private volatile boolean finished;

   private Wire(Consumer<JsonObject> incoming, IntConsumer ended) {
      this.incoming = incoming;
      this.ended = ended;
   }

   private static synchronized HttpClient client() {
      if (client == null) {
         ExecutorService workers = Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "Titanium connection");
            thread.setDaemon(true);
            return thread;
         });
         client = HttpClient.newBuilder().executor(workers).proxy(HttpClient.Builder.NO_PROXY).connectTimeout(PATIENCE).build();
      }
      return client;
   }

   public static CompletableFuture<Wire> open(int port, String path, Consumer<JsonObject> incoming, IntConsumer ended) {
      Wire wire = new Wire(incoming, ended);
      return client().newWebSocketBuilder().connectTimeout(PATIENCE).buildAsync(URI.create("ws://127.0.0.1:" + port + path), wire).thenApply(socket -> {
         wire.socket = socket;
         return wire;
      });
   }

   public synchronized void send(JsonObject message) {
      if (!this.finished) {
         this.sending = this.sending.thenCompose(done -> this.socket.sendText(message.toString(), true)).exceptionally(error -> {
            this.end(LOST);
            return null;
         });
      }
   }

   private void end(int code) {
      synchronized (this) {
         if (this.finished) {
            return;
         }
         this.finished = true;
      }
      this.ended.accept(code);
   }

   @Override
   public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
      this.text.append(data);
      if (last) {
         String whole = this.text.toString();
         this.text.setLength(0);
         if (!this.finished) {
            try {
               this.incoming.accept(JsonParser.parseString(whole).getAsJsonObject());
            } catch (RuntimeException e) {
               TitaniumCore.LOGGER.debug("A message was not understood", e);
            }
         }
      }
      socket.request(1L);
      return null;
   }

   @Override
   public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer data, boolean last) {
      socket.request(1L);
      return null;
   }

   @Override
   public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
      this.end(code);
      return null;
   }

   @Override
   public void onError(WebSocket socket, Throwable error) {
      this.end(LOST);
   }

   @Override
   public void close() {
      synchronized (this) {
         this.finished = true;
      }
      if (this.socket != null) {
         this.socket.sendClose(NORMAL, "").whenComplete((done, error) -> this.socket.abort());
      }
   }
}
