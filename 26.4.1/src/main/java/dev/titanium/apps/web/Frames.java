package dev.titanium.apps.web;

import dev.titanium.ui.Painted;
import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.VarHandle;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

final class Frames implements AutoCloseable {
   private static final VarHandle INT = ValueLayout.JAVA_INT.varHandle();
   private static final int MAGIC = 0x54694632;
   private static final int LATEST = 1;
   private static final int READING = 2;
   private static final int SLOT_SIZE = 3;
   private static final int SIZES = 8;
   private static final int RING = 32;
   private static final int PAST = 32;
   private static final int PART = 5;
   private static final long DATA = 4096L;
   private static final int NOBODY = -1;
   private final Arena arena = Arena.ofShared();
   private final MemorySegment memory;
   private final long slotSize;
   private ByteBuffer pieces = ByteBuffer.allocateDirect(1 << 16);
   private int shown = NOBODY;

   Frames(Path file) throws IOException {
      try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
         this.memory = channel.map(FileChannel.MapMode.READ_WRITE, 0L, channel.size(), this.arena);
      } catch (IOException e) {
         this.arena.close();
         throw e;
      }
      if (this.get(0) != MAGIC) {
         this.arena.close();
         throw new IOException("The pictures cannot be read");
      }
      this.slotSize = this.get(SLOT_SIZE);
   }

   private int get(int index) {
      return (int) INT.getVolatile(this.memory, index * 4L);
   }

   private void set(int index, int value) {
      INT.setVolatile(this.memory, index * 4L, value);
   }

   boolean paint(Painted target) {
      int latest = this.get(LATEST);
      if (latest < 0 || latest >> 2 == this.shown && target.isReady()) {
         return false;
      }
      while (true) {
         this.set(READING, latest & 3);
         int now = this.get(LATEST);
         if (now == latest) {
            break;
         }
         latest = now;
      }
      try {
         return this.paint(target, latest >> 2, latest & 3);
      } finally {
         this.set(READING, NOBODY);
      }
   }

   private boolean paint(Painted target, int number, int slot) {
      int width = this.get(SIZES + slot * 2), height = this.get(SIZES + slot * 2 + 1);
      if (width <= 0 || height <= 0 || (long) width * height * 4L > this.slotSize) {
         return false;
      }
      boolean whole = target.prepare(width, height) || this.shown == NOBODY || number <= this.shown || number - this.shown >= PAST;
      int left = width, top = height, right = 0, bottom = 0;
      for (int i = this.shown + 1; !whole && i <= number; i++) {
         int at = RING + i % PAST * PART;
         int before = this.get(at), a = this.get(at + 1), b = this.get(at + 2), c = this.get(at + 3), d = this.get(at + 4);
         whole = before != i || this.get(at) != i;
         left = Math.min(left, a);
         top = Math.min(top, b);
         right = Math.max(right, c);
         bottom = Math.max(bottom, d);
      }
      if (whole) {
         left = 0;
         top = 0;
         right = width;
         bottom = height;
      } else {
         left = Math.clamp(left, 0, width);
         top = Math.clamp(top, 0, height);
         right = Math.clamp(right, 0, width);
         bottom = Math.clamp(bottom, 0, height);
      }
      this.shown = number;
      if (right <= left || bottom <= top) {
         return true;
      }
      long start = DATA + this.slotSize * slot, row = width * 4L;
      if ((right - left) * 3 > width * 2) {
         target.write(this.memory.asSlice(start + top * row, (bottom - top) * row).asByteBuffer(), 0, top, width, bottom - top);
         return true;
      }
      int part = (right - left) * 4, size = part * (bottom - top);
      if (this.pieces.capacity() < size) {
         this.pieces = ByteBuffer.allocateDirect(size + size / 4);
      }
      MemorySegment pieces = MemorySegment.ofBuffer(this.pieces.clear());
      for (int y = top; y < bottom; y++) {
         MemorySegment.copy(this.memory, start + y * row + left * 4L, pieces, (long) (y - top) * part, part);
      }
      target.write(this.pieces.limit(size), left, top, right - left, bottom - top);
      return true;
   }

   @Override
   public void close() {
      this.arena.close();
   }
}
