package dev.titanium.core.gpu;

public final class HazardTracker {
   public static final int BUFFER = 0;
   public static final int IMAGE = 1;
   private static final int LIMIT = 192;
   private final long[] handles = new long[LIMIT];
   private final long[] starts = new long[LIMIT];
   private final long[] ends = new long[LIMIT];
   private final byte[] kinds = new byte[LIMIT];
   private int count;
   private boolean global;
   private boolean declared;

   public boolean conflictsRead(int type, long handle, long start, long end) {
      return this.global || this.overlaps(type, handle, start, end, false);
   }

   public boolean conflictsWrite(int type, long handle, long start, long end) {
      return this.global || this.count >= LIMIT - 4 || this.overlaps(type, handle, start, end, true);
   }

   private boolean overlaps(int type, long handle, long start, long end, boolean write) {
      for (int i = this.count - 1; i >= 0; i--) {
         if (this.handles[i] == handle && (this.kinds[i] & 1) == type && start < this.ends[i] && this.starts[i] < end && (write || (this.kinds[i] & 2) != 0)) {
            return true;
         }
      }
      return false;
   }

   public void read(int type, long handle, long start, long end) {
      this.add((byte) type, handle, start, end);
   }

   public void write(int type, long handle, long start, long end) {
      this.add((byte) (type | 2), handle, start, end);
   }

   private void add(byte kind, long handle, long start, long end) {
      int last = this.count - 1;
      if (last >= 0 && this.handles[last] == handle && this.kinds[last] == kind && this.ends[last] == start) {
         this.ends[last] = end;
         return;
      }
      if (this.count == LIMIT) {
         this.global = true;
         return;
      }
      this.handles[this.count] = handle;
      this.starts[this.count] = start;
      this.ends[this.count] = end;
      this.kinds[this.count++] = kind;
   }

   public void declare() {
      this.declared = true;
   }

   public void request() {
      if (this.declared) {
         this.declared = false;
      } else {
         this.global = true;
      }
   }

   public boolean isPending() {
      return this.global || this.count != 0;
   }

   public void reset() {
      this.count = 0;
      this.global = false;
      this.declared = false;
   }
}
