package dev.titanium.apps.web;

import com.sun.management.OperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;

final class Memory {
   private static final long LEAST = 700L << 20;
   private static final int PART = 20;
   private static final int TIMES = 3;
   private static final Path LINUX = Path.of("/proc/meminfo");
   private static volatile int tight;

   private Memory() {
   }

   static void look() {
      Thread.startVirtualThread(() -> {
         if (!(ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean system)) {
            return;
         }
         long free = free(system);
         tight = free > 0L && free < Math.max(LEAST, system.getTotalMemorySize() / PART) ? tight + 1 : 0;
      });
   }

   private static long free(OperatingSystemMXBean system) {
      if (Files.isReadable(LINUX)) {
         try {
            for (String line : Files.readAllLines(LINUX)) {
               if (line.startsWith("MemAvailable:")) {
                  return Long.parseLong(line.replaceAll("\\D", "")) << 10;
               }
            }
         } catch (IOException | NumberFormatException e) {
            return 0L;
         }
      }
      return system.getFreeMemorySize();
   }

   static boolean isTight() {
      return tight >= TIMES;
   }

   static void relax() {
      tight = 0;
   }
}
