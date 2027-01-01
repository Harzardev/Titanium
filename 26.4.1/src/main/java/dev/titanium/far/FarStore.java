package dev.titanium.far;

import dev.titanium.core.TitaniumCore;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.world.level.ChunkPos;

final class FarStore {
   static final byte GUESSED = 1;
   static final byte REAL = 2;
   private static final int VERSION = 0x54690002;
   private static final int FIRST_VERSION = 0x54690001;
   private static final int SHIFT = 5;
   private static final int REGION = 1 << SHIFT;
   private static final int LARGEST_CHUNK = 1 << 20;
   private final Path folder;
   private final boolean rebuilds;
   final Palette palette;
   private final Map<Long, Region> regions = new ConcurrentHashMap<>();

   FarStore(Path folder, boolean rebuilds) {
      this.folder = folder;
      this.rebuilds = rebuilds;
      this.palette = new Palette(folder.resolve("blocks.txt"));
   }

   private static final class Region {
      private final int x;
      private final int z;
      private final byte[][] chunks = new byte[REGION * REGION][];
      private final byte[] quality = new byte[REGION * REGION];
      private boolean dirty;
      private boolean loaded;

      private Region(int x, int z) {
         this.x = x;
         this.z = z;
      }
   }

   private static long key(int x, int z) {
      return ChunkPos.pack(x >> SHIFT, z >> SHIFT);
   }

   private static int slot(int x, int z) {
      return (z & REGION - 1) << SHIFT | x & REGION - 1;
   }

   byte[] get(int x, int z) {
      Region region = this.regions.get(key(x, z));
      return region == null ? null : region.chunks[slot(x, z)];
   }

   boolean isReal(int x, int z) {
      Region region = this.regions.get(key(x, z));
      return region != null && region.quality[slot(x, z)] == REAL;
   }

   boolean isLoaded(int x, int z) {
      Region region = this.regions.get(key(x, z));
      return region != null && region.loaded;
   }

   void load(int x, int z) {
      Region region = this.regions.computeIfAbsent(key(x, z), key -> new Region(x >> SHIFT, z >> SHIFT));
      synchronized (region) {
         if (!region.loaded) {
            this.read(region);
            region.loaded = true;
         }
      }
   }

   boolean put(int x, int z, byte[] data, byte quality) {
      this.load(x, z);
      Region region = this.regions.get(key(x, z));
      if (region == null) {
         return false;
      }
      int slot = slot(x, z);
      synchronized (region) {
         if (region.quality[slot] > quality) {
            return false;
         }
         boolean changed = !Arrays.equals(region.chunks[slot], data);
         region.dirty |= changed || region.quality[slot] != quality;
         region.quality[slot] = quality;
         region.chunks[slot] = data;
         return changed;
      }
   }

   private Path file(Region region) {
      return this.folder.resolve("r." + region.x + "." + region.z + ".far");
   }

   private void read(Region region) {
      Path file = this.file(region);
      if (!Files.isRegularFile(file)) {
         return;
      }
      try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file)), 1 << 16))) {
         int version = in.readInt();
         if (version != VERSION && (this.rebuilds || version != FIRST_VERSION)) {
            return;
         }
         int count = in.readUnsignedShort();
         for (int i = 0; i < count; i++) {
            int slot = in.readUnsignedShort();
            byte quality = in.readByte();
            int length = in.readInt();
            if (slot >= region.chunks.length || length < 0 || length > LARGEST_CHUNK) {
               throw new IOException("Broken chunk");
            }
            byte[] data = new byte[length];
            in.readFully(data);
            if (region.quality[slot] == 0) {
               region.chunks[slot] = data;
               region.quality[slot] = quality;
            }
         }
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("Could not read far terrain {}", file, e);
      }
   }

   void save(int x, int z, int reach) {
      for (Map.Entry<Long, Region> entry : this.regions.entrySet()) {
         Region region = entry.getValue();
         this.save(region);
         int dx = Math.max(Math.max(region.x * REGION - x, x - region.x * REGION - REGION + 1), 0);
         int dz = Math.max(Math.max(region.z * REGION - z, z - region.z * REGION - REGION + 1), 0);
         if (Math.max(dx, dz) > reach + REGION) {
            synchronized (region) {
               if (!region.dirty) {
                  this.regions.remove(entry.getKey(), region);
               }
            }
         }
      }
      try {
         this.palette.save();
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("Could not save the far terrain block list in {}", this.folder, e);
      }
   }

   private void save(Region region) {
      byte[][] chunks;
      byte[] quality;
      synchronized (region) {
         if (!region.dirty || !region.loaded) {
            return;
         }
         region.dirty = false;
         chunks = region.chunks.clone();
         quality = region.quality.clone();
      }
      Path file = this.file(region), temporary = file.resolveSibling(file.getFileName() + ".new");
      Deflater deflater = new Deflater(Deflater.BEST_SPEED);
      try {
         this.palette.save();
         Files.createDirectories(this.folder);
         try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(temporary), deflater), 1 << 16))) {
            out.writeInt(VERSION);
            int count = 0;
            for (byte[] chunk : chunks) {
               count += chunk == null ? 0 : 1;
            }
            out.writeShort(count);
            for (int slot = 0; slot < chunks.length; slot++) {
               if (chunks[slot] != null) {
                  out.writeShort(slot);
                  out.writeByte(quality[slot]);
                  out.writeInt(chunks[slot].length);
                  out.write(chunks[slot]);
               }
            }
         }
         Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("Could not save far terrain {}", file, e);
      } finally {
         deflater.end();
      }
   }

   long bytes() {
      long total = 0L;
      for (Region region : this.regions.values()) {
         for (byte[] chunk : region.chunks) {
            total += chunk == null ? 0L : chunk.length;
         }
      }
      return total;
   }
}
