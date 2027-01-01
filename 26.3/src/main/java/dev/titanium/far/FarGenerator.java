package dev.titanium.far;

import dev.titanium.core.TitaniumCore;
import dev.titanium.mixin.far.ChunkMapAccessor;
import dev.titanium.mixin.far.MinecraftServerAccessor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;

final class FarGenerator {
   static final int GROUP = 4;
   private static final int BORDER = 9;
   private static final int GRID = GROUP + BORDER * 2;
   private static final int LOWEST = 16;
   private static final int MOST_FAILURES = 4;
   private final ServerLevel level;
   private final WorldGenContext context;
   private final Path saved;
   private final LevelHeightAccessor range;
   private final LevelChunkSection[] air;
   private final AtomicInteger failures = new AtomicInteger();

   FarGenerator(ServerLevel level) {
      this.level = level;
      this.context = ((ChunkMapAccessor) level.getChunkSource().chunkMap).titanium$context();
      this.saved = ((MinecraftServerAccessor) level.getServer()).titanium$storage().getDimensionPath(level.dimension()).resolve("region");
      boolean deep = level.dimension() == Level.OVERWORLD && level.getMinY() < 0;
      this.range = deep ? LevelHeightAccessor.create(LOWEST, level.getMinY() + level.getHeight() - LOWEST) : null;
      this.air = new LevelChunkSection[level.getSectionsCount()];
      for (int i = 0; i < this.air.length; i++) {
         this.air[i] = new LevelChunkSection(level.palettedContainerFactory());
      }
   }

   boolean isWorking() {
      return this.failures.get() < MOST_FAILURES && this.level.getServer().isRunning();
   }

   void fill(int groupX, int groupZ, FarStore store, Scanner scanner, Changes changes) {
      List<ChunkPos> missing = new ArrayList<>();
      for (int i = 0; i < GROUP * GROUP; i++) {
         int x = groupX * GROUP + i % GROUP, z = groupZ * GROUP + i / GROUP;
         if (store.get(x, z) != null) {
            continue;
         }
         byte[] data = this.stored(x, z, scanner);
         if (data == null) {
            missing.add(new ChunkPos(x, z));
         } else if (store.put(x, z, data, FarStore.REAL)) {
            changes.changed(x, z);
         }
      }
      if (missing.isEmpty() || !this.isWorking()) {
         return;
      }
      try {
         Draft[] drafts = this.generate(groupX * GROUP, groupZ * GROUP);
         for (ChunkPos pos : missing) {
            Draft draft = drafts[(pos.z() - groupZ * GROUP + BORDER) * GRID + pos.x() - groupX * GROUP + BORDER];
            byte[] data = scanner.scan(this.source(draft.getSections(), pos, Source.Light.NONE));
            if (store.put(pos.x(), pos.z(), data, FarStore.GUESSED)) {
               changes.changed(pos.x(), pos.z());
            }
         }
      } catch (Exception | LinkageError e) {
         if (this.level.getServer().isRunning()) {
            int count = this.failures.incrementAndGet();
            TitaniumCore.LOGGER.warn("Could not prepare far terrain at chunk {} {}{}", groupX * GROUP, groupZ * GROUP, count == MOST_FAILURES ? ", giving up in this world" : "", e);
         }
      }
   }

   private Source source(LevelChunkSection[] sections, ChunkPos pos, Source.Light light) {
      return new Source(sections, this.level.getMinY(), pos.getMinBlockX(), pos.getMinBlockZ(), light, this.level.dimension() == Level.END);
   }

   private byte[] stored(int x, int z, Scanner scanner) {
      if (!Files.isRegularFile(this.saved.resolve("r." + (x >> 5) + "." + (z >> 5) + ".mca"))) {
         return null;
      }
      ChunkPos pos = new ChunkPos(x, z);
      try {
         Optional<CompoundTag> tag = this.level.getChunkSource().chunkMap.read(pos).get(10L, TimeUnit.SECONDS);
         if (tag.isEmpty()) {
            return null;
         }
         CompoundTag upgraded = ((ChunkMapAccessor) this.level.getChunkSource().chunkMap).titanium$upgrade(tag.get());
         SerializableChunkData data = SerializableChunkData.parse(this.level, this.level.palettedContainerFactory(), upgraded);
         if (data == null || data.chunkStatus().isBefore(ChunkStatus.FEATURES)) {
            return null;
         }
         LevelChunkSection[] sections = new LevelChunkSection[this.level.getSectionsCount()];
         DataLayer[] lights = new DataLayer[sections.length];
         for (SerializableChunkData.SectionData section : data.sectionData()) {
            int index = this.level.getSectionIndexFromSectionY(section.y());
            if (index >= 0 && index < sections.length) {
               sections[index] = section.chunkSection();
               lights[index] = section.blockLight();
            }
         }
         for (int i = 0; i < sections.length; i++) {
            if (sections[i] == null) {
               sections[i] = this.air[i];
            }
         }
         Source.Light light = (lx, ly, lz) -> {
            DataLayer layer = ly >> 4 < lights.length ? lights[ly >> 4] : null;
            return layer == null ? 0 : layer.get(lx, ly & 15, lz);
         };
         return scanner.scan(this.source(sections, pos, light));
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         return null;
      } catch (Exception e) {
         TitaniumCore.LOGGER.debug("Could not read the saved chunk {} for the far terrain", pos, e);
         return null;
      }
   }

   private Draft[] generate(int firstX, int firstZ) {
      Draft[] drafts = new Draft[GRID * GRID];
      GenerationChunkHolder[] holders = new GenerationChunkHolder[GRID * GRID];
      for (int i = 0; i < drafts.length; i++) {
         int dx = i % GRID - BORDER, dz = i / GRID - BORDER;
         ChunkPos pos = new ChunkPos(firstX + dx, firstZ + dz);
         boolean inside = isWithin(dx, dz, 0), near = isWithin(dx, dz, 1);
         drafts[i] = new Draft(pos, this.level, this.range, this.level.palettedContainerFactory(), near ? null : this.air, inside);
         holders[i] = new Draft.Holder(pos, drafts[i]);
      }
      int around = 1;
      for (ChunkStatus status : ChunkStatus.getStatusList()) {
         if (!status.isAfter(ChunkStatus.STRUCTURE_REFERENCES) || status.isAfter(ChunkStatus.FEATURES)) {
            continue;
         }
         ChunkStep step = ChunkPyramid.GENERATION_PYRAMID.getStepTo(status);
         int reach = Math.max(1, Math.min(BORDER - 1, step.directDependencies().getRadius()));
         for (int z = -around; z < GROUP + around; z++) {
            for (int x = -around; x < GROUP + around; x++) {
               StaticCache2D<GenerationChunkHolder> cache = StaticCache2D.create(
                  firstX + x, firstZ + z, reach, (cx, cz) -> holders[(cz - firstZ + BORDER) * GRID + cx - firstX + BORDER]
               );
               ChunkAccess result = step.apply(this.context, cache, drafts[(z + BORDER) * GRID + x + BORDER]).join();
               if (!(result instanceof Draft)) {
                  throw new IllegalStateException("The world generator replaced a chunk");
               }
            }
         }
         around = 0;
      }
      return drafts;
   }

   private static boolean isWithin(int dx, int dz, int margin) {
      return dx >= -margin && dz >= -margin && dx < GROUP + margin && dz < GROUP + margin;
   }

   interface Changes {
      void changed(int x, int z);
   }
}
