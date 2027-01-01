package dev.titanium.xz;

public final class X86 implements SimpleFilter {
   public static final int ALIGNMENT = 1;

   private final boolean isEncoder;
   private int pos;

   private int prevMask = 0;

   private static boolean test86MSByte(int b) {
      return ((b + 1) & 0xFE) == 0;
   }

   public X86(boolean isEncoder, int startPos) {
      this.isEncoder = isEncoder;

      pos = startPos + 5;
   }

   @Override
   public int code(byte[] buf, int off, int len) {
      int prevPos = off;
      int end = off + len - 5;
      int i;

      for (i = off; i <= end; ++i) {
         if ((buf[i] & 0xFE) != 0xE8)
            continue;

         prevPos = i - prevPos;
         prevMask = prevPos > 3 ? 0 : prevMask >>> prevPos;
         prevPos = i;

         if (test86MSByte(buf[i + 4]) && (prevMask == 0
               || (prevMask <= 4 && prevMask != 3
                  && !test86MSByte(buf[i + 1 + (prevMask >>> 1)])))) {
            int src = ByteArrayView.getIntLE(buf, i + 1);

            int pc = pos + i - off;
            if (!isEncoder)
               pc = 0 - pc;

            int dest = src + pc;

            if (prevMask != 0) {
               int j = (prevMask & 6) << 2;
               if (test86MSByte(dest >>> j)) {
                  dest ^= (0x100 << j) - 1;
                  dest += pc;
                  assert(!test86MSByte(dest >>> j));
               }
            }

            dest <<= 7;
            dest >>= 7;

            ByteArrayView.setIntLE(buf, i + 1, dest);
            i += 4;
         } else {
            prevMask |= 1 << 3;
         }
      }

      prevPos = i - prevPos;
      prevMask = prevPos > 3 ? 0 : prevMask >>> prevPos;

      i -= off;
      pos += i;
      return i;
   }
}
