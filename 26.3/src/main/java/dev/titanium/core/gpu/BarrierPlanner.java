package dev.titanium.core.gpu;

public final class BarrierPlanner {
   public static final int BUFFER = HazardTracker.BUFFER;
   public static final int IMAGE = HazardTracker.IMAGE;
   private static final long STAGE_TRANSFER = 0x1000L;
   private static final long STAGE_HOST = 0x4000L;
   private static final long STAGE_ALL_GRAPHICS = 0x8000L;
   private static final long ACCESS_INDIRECT_READ = 0x1L;
   private static final long ACCESS_INDEX_READ = 0x2L;
   private static final long ACCESS_VERTEX_READ = 0x4L;
   private static final long ACCESS_UNIFORM_READ = 0x8L;
   private static final long ACCESS_INPUT_ATTACHMENT_READ = 0x10L;
   private static final long ACCESS_COLOR_READ = 0x80L;
   private static final long ACCESS_COLOR_WRITE = 0x100L;
   private static final long ACCESS_DEPTH_READ = 0x200L;
   private static final long ACCESS_DEPTH_WRITE = 0x400L;
   private static final long ACCESS_TRANSFER_READ = 0x800L;
   private static final long ACCESS_TRANSFER_WRITE = 0x1000L;
   private static final long ACCESS_HOST_READ = 0x2000L;
   private static final long ACCESS_SAMPLED_READ = 0x100000000L;
   private static final int USAGE_MAP_READ = 1;
   private static final int USAGE_VERTEX = 32;
   private static final int USAGE_INDEX = 64;
   private static final int USAGE_UNIFORM = 128;
   private static final int USAGE_TEXEL = 256;
   private static final int USAGE_INDIRECT = 512;
   private static final long ATTACHMENTS = ACCESS_COLOR_READ | ACCESS_COLOR_WRITE | ACCESS_DEPTH_READ | ACCESS_DEPTH_WRITE;
   private static final long TEXTURES = ACCESS_SAMPLED_READ | ACCESS_INPUT_ATTACHMENT_READ;
   private final HazardTracker copies = new HazardTracker();
   private boolean copyBeforePass;
   private boolean passBeforeCopy;
   private boolean passBeforePass;
   private long bufferReads;
   private boolean hostRead;
   public long sourceStage;
   public long sourceAccess;
   public long targetStage;
   public long targetAccess;

   public boolean beforeCopy(int readType, long read, long readStart, long readEnd, int writeType, long write, long writeStart, long writeEnd) {
      boolean conflict = this.copies.conflictsWrite(writeType, write, writeStart, writeEnd)
         || read != 0L && this.copies.conflictsRead(readType, read, readStart, readEnd);
      if (!conflict && !this.passBeforeCopy) {
         return false;
      }
      this.source(conflict, this.passBeforeCopy);
      this.targetStage = STAGE_TRANSFER;
      this.targetAccess = ACCESS_TRANSFER_READ | ACCESS_TRANSFER_WRITE;
      if (conflict) {
         this.copies.reset();
      }
      this.passBeforeCopy = false;
      return true;
   }

   public void copied(int readType, long read, long readStart, long readEnd, int writeType, long write, long writeStart, long writeEnd, int usage) {
      if (read != 0L) {
         this.copies.read(readType, read, readStart, readEnd);
      }
      this.copies.write(writeType, write, writeStart, writeEnd);
      this.copyBeforePass = true;
      if (writeType == BUFFER) {
         this.bufferReads |= reads(usage);
         this.hostRead |= (usage & USAGE_MAP_READ) != 0;
      }
   }

   public boolean beforePass() {
      if (!this.copyBeforePass && !this.passBeforePass) {
         return false;
      }
      this.source(this.copyBeforePass, this.passBeforePass);
      this.targetStage = STAGE_ALL_GRAPHICS;
      this.targetAccess = ATTACHMENTS | TEXTURES | this.bufferReads;
      this.copyBeforePass = false;
      this.passBeforePass = false;
      this.bufferReads = 0L;
      return true;
   }

   public void passed() {
      this.passBeforeCopy = true;
      this.passBeforePass = true;
   }

   public boolean beforeEnd() {
      boolean copied = this.copies.isPending();
      boolean passed = this.passBeforeCopy || this.passBeforePass;
      if (!copied && !passed && !this.copyBeforePass) {
         return false;
      }
      this.source(copied || this.copyBeforePass, passed);
      this.targetStage = STAGE_TRANSFER | STAGE_ALL_GRAPHICS | (this.hostRead ? STAGE_HOST : 0L);
      this.targetAccess = ACCESS_TRANSFER_READ | ACCESS_TRANSFER_WRITE | ATTACHMENTS | TEXTURES | this.bufferReads
         | (this.hostRead ? ACCESS_HOST_READ : 0L);
      this.reset();
      return true;
   }

   private static long reads(int usage) {
      long access = 0L;
      if ((usage & USAGE_VERTEX) != 0) {
         access |= ACCESS_VERTEX_READ;
      }
      if ((usage & USAGE_INDEX) != 0) {
         access |= ACCESS_INDEX_READ;
      }
      if ((usage & USAGE_UNIFORM) != 0) {
         access |= ACCESS_UNIFORM_READ;
      }
      if ((usage & USAGE_TEXEL) != 0) {
         access |= ACCESS_SAMPLED_READ;
      }
      if ((usage & USAGE_INDIRECT) != 0) {
         access |= ACCESS_INDIRECT_READ;
      }
      return access;
   }

   private void source(boolean copied, boolean passed) {
      this.sourceStage = (copied ? STAGE_TRANSFER : 0L) | (passed ? STAGE_ALL_GRAPHICS : 0L);
      this.sourceAccess = (copied ? ACCESS_TRANSFER_WRITE : 0L) | (passed ? ACCESS_COLOR_WRITE | ACCESS_DEPTH_WRITE : 0L);
   }

   public void reset() {
      this.copies.reset();
      this.copyBeforePass = false;
      this.passBeforeCopy = false;
      this.passBeforePass = false;
      this.bufferReads = 0L;
      this.hostRead = false;
   }
}
