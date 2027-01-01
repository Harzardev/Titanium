package dev.titanium.chunks;

import dev.titanium.core.config.Option;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;

public final class Unpacked {
   private static final ThreadPoolExecutor WORKER = worker();
   private final Level level;
   private final FutureTask<ProtoChunk> task;

   private Unpacked(Level level, FutureTask<ProtoChunk> task) {
      this.level = level;
      this.task = task;
   }

   private static ThreadPoolExecutor worker() {
      ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 10L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
         Thread thread = new Thread(task, "Titanium chunk unpacker");
         thread.setDaemon(true);
         return thread;
      });
      worker.allowCoreThreadTimeOut(true);
      return worker;
   }

   public static void begin(Level level, int x, int z, ClientboundLevelChunkPacketData data) {
      if (!Option.CHUNK_UNPACKING.on()) {
         return;
      }
      FutureTask<ProtoChunk> task = new FutureTask<>(() -> read(level, new ChunkPos(x, z), data));
      ((Holder) data).titanium$unpacked(new Unpacked(level, task));
      WORKER.execute(task);
   }

   private static ProtoChunk read(Level level, ChunkPos pos, ClientboundLevelChunkPacketData data) {
      ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level, level.palettedContainerFactory(), null);
      FriendlyByteBuf buffer = data.getReadBuffer();
      for (LevelChunkSection section : chunk.getSections()) {
         section.read(buffer);
      }
      chunk.initializeLightSources();
      return chunk;
   }

   public static ChunkSkyLightSources finish(Level level, LevelChunkSection[] sections, ClientboundLevelChunkPacketData data) {
      Unpacked unpacked = ((Holder) data).titanium$unpacked();
      if (unpacked == null) {
         return null;
      }
      ((Holder) data).titanium$unpacked(null);
      if (unpacked.level != level) {
         return null;
      }
      unpacked.task.run();
      try {
         ProtoChunk chunk = unpacked.task.get();
         LevelChunkSection[] fresh = chunk.getSections();
         if (fresh.length != sections.length) {
            return null;
         }
         for (int i = 0; i < sections.length; i++) {
            ((Adopting) sections[i]).titanium$adopt(fresh[i]);
         }
         return chunk.getSkyLightSources();
      } catch (ExecutionException e) {
         return null;
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         return null;
      }
   }

   public interface Holder {
      Unpacked titanium$unpacked();

      void titanium$unpacked(Unpacked unpacked);
   }

   public interface Adopting {
      void titanium$adopt(Object fresh);
   }
}
