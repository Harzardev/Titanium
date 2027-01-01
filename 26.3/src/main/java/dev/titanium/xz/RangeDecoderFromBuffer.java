package dev.titanium.xz;

import java.io.DataInputStream;
import java.io.IOException;

public final class RangeDecoderFromBuffer extends RangeDecoder {
   private static final int INIT_SIZE = 5;

   private final byte[] buf;
   private int pos;

   public RangeDecoderFromBuffer(int inputSizeMax, ArrayCache arrayCache) {
      buf = arrayCache.getByteArray(inputSizeMax - INIT_SIZE, false);
      pos = buf.length;
   }

   public void putArraysToCache(ArrayCache arrayCache) {
      arrayCache.putArray(buf);
   }

   public void prepareInputBuffer(DataInputStream in, int len)
         throws IOException {
      if (len < INIT_SIZE)
         throw new CorruptedInputException();

      if (in.readUnsignedByte() != 0x00)
         throw new CorruptedInputException();

      code = in.readInt();
      range = 0xFFFFFFFF;

      len -= INIT_SIZE;
      pos = buf.length - len;
      in.readFully(buf, pos, len);
   }

   public boolean isFinished() {
      return pos == buf.length && code == 0;
   }

   @Override
   public void normalize() throws IOException {
      if ((range & TOP_MASK) == 0) {
         try {
            code = (code << SHIFT_BITS) | (buf[pos++] & 0xFF);
            range <<= SHIFT_BITS;
         } catch (ArrayIndexOutOfBoundsException e) {
            throw new CorruptedInputException();
         }
      }
   }
}
