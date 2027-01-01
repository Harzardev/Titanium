package dev.titanium.far;

import dev.titanium.core.TitaniumCore;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

final class FarStores {
   private static final int KEPT = 2;
   private static final int MOST_WORLDS = 8;
   private static final int ALIKE_COLUMNS = Columns.COUNT * 3 / 5;
   private static final int EVERYWHERE = Integer.MAX_VALUE / 2;
   private static final Map<Path, FarStore> OPEN = new LinkedHashMap<>();

   private FarStores() {
   }

   static synchronized FarStore open(Path folder, boolean rebuilds) {
      FarStore result = OPEN.remove(folder);
      if (result == null) {
         result = new FarStore(folder, rebuilds);
      }
      OPEN.put(folder, result);
      while (OPEN.size() > KEPT) {
         OPEN.remove(OPEN.keySet().iterator().next()).save(0, 0, EVERYWHERE);
      }
      return result;
   }

   static synchronized void saveAll() {
      OPEN.values().forEach(store -> store.save(0, 0, EVERYWHERE));
   }

   static synchronized void forgetMaterials() {
      Material.forget();
      OPEN.values().forEach(store -> store.palette.forget());
   }

   static FarStore recognize(Path base, List<LevelChunk> chunks) {
      Path unsure = null, oldest = null;
      int free = 0;
      for (int i = 1; i <= MOST_WORLDS; i++) {
         Path folder = base.resolve("world " + i);
         if (!Files.isDirectory(folder)) {
            free = free == 0 ? i : free;
            continue;
         }
         FarStore known = new FarStore(folder, false);
         int alike = 0, different = 0;
         for (LevelChunk chunk : chunks) {
            int x = chunk.getPos().x(), z = chunk.getPos().z();
            known.load(x, z);
            byte[] data = known.get(x, z);
            if (data != null) {
               if (isAlike(chunk, data)) {
                  alike++;
               } else {
                  different++;
               }
            }
         }
         if (alike > 0 && alike >= different) {
            return open(folder, false);
         }
         if (different == 0 && (unsure == null || age(folder) > age(unsure))) {
            unsure = folder;
         }
         if (oldest == null || age(folder) < age(oldest)) {
            oldest = folder;
         }
      }
      if (unsure != null) {
         return open(unsure, false);
      }
      if (free == 0) {
         clear(oldest);
         return open(oldest, false);
      }
      return open(base.resolve("world " + free), false);
   }

   private static long age(Path folder) {
      try {
         return Files.getLastModifiedTime(folder.resolve("blocks.txt")).toMillis();
      } catch (IOException e) {
         return 0L;
      }
   }

   private static synchronized void clear(Path folder) {
      OPEN.remove(folder);
      try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "{r.*.far,blocks.txt}")) {
         for (Path file : files) {
            Files.delete(file);
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("Could not clear old far terrain in {}", folder, e);
      }
   }

   private static boolean isAlike(LevelChunk chunk, byte[] data) {
      Columns columns = new Columns().read(data);
      LevelChunkSection[] sections = chunk.getSections();
      int same = 0;
      for (int column = 0; column < Columns.COUNT; column++) {
         int from = columns.starts[column], known = from == columns.starts[column + 1] ? 0 : Columns.top(columns.runs[from]);
         same += surface(sections, column & 15, column >> 4) == known ? 1 : 0;
      }
      return same >= ALIKE_COLUMNS;
   }

   private static int surface(LevelChunkSection[] sections, int x, int z) {
      for (int s = sections.length - 1; s >= 0; s--) {
         if (sections[s].hasOnlyAir()) {
            continue;
         }
         for (int y = 15; y >= 0; y--) {
            byte kind = Kinds.of(sections[s].getBlockState(x, y, z));
            if (kind != Kinds.SKIP && kind != Kinds.COVER && kind != Kinds.LAND_PLANT) {
               return (s << 4 | y) + 1;
            }
         }
      }
      return 0;
   }
}
