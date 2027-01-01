package dev.titanium.vulkan;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.nio.LongBuffer;
import java.util.Arrays;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkFramebufferCreateInfo;

public final class FramebufferCache {
   private final Object2LongOpenHashMap<Key> entries = new Object2LongOpenHashMap<>();

   public Key key(VkFramebufferCreateInfo info) {
      LongBuffer attachments = info.pAttachments();
      long[] views = new long[info.attachmentCount()];
      for (int i = 0; i < views.length; i++) {
         views[i] = attachments.get(attachments.position() + i);
      }
      return new Key(info.renderPass(), views, info.width(), info.height());
   }

   public long find(Key key) {
      return this.entries.getLong(key);
   }

   public void store(Key key, long framebuffer) {
      this.entries.put(key, framebuffer);
   }

   public void evict(VkDevice device, long view) {
      if (this.entries.isEmpty()) {
         return;
      }
      var iterator = this.entries.object2LongEntrySet().fastIterator();
      while (iterator.hasNext()) {
         Object2LongMap.Entry<Key> entry = iterator.next();
         if (entry.getKey().uses(view)) {
            VK10.vkDestroyFramebuffer(device, entry.getLongValue(), null);
            iterator.remove();
         }
      }
   }

   public void clear(VkDevice device) {
      for (long framebuffer : this.entries.values()) {
         VK10.vkDestroyFramebuffer(device, framebuffer, null);
      }
      this.entries.clear();
   }

   public static final class Key {
      private final long renderPass;
      private final long[] views;
      private final int width;
      private final int height;
      private final int hash;

      Key(long renderPass, long[] views, int width, int height) {
         this.renderPass = renderPass;
         this.views = views;
         this.width = width;
         this.height = height;
         this.hash = ((Long.hashCode(renderPass) * 31 + Arrays.hashCode(views)) * 31 + width) * 31 + height;
      }

      boolean uses(long view) {
         for (long v : this.views) {
            if (v == view) {
               return true;
            }
         }
         return false;
      }

      @Override
      public int hashCode() {
         return this.hash;
      }

      @Override
      public boolean equals(Object other) {
         return other instanceof Key key
            && key.renderPass == this.renderPass
            && key.width == this.width
            && key.height == this.height
            && Arrays.equals(key.views, this.views);
      }
   }
}
