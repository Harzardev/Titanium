package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.Destroyable;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import dev.titanium.core.config.Switches;
import dev.titanium.core.gpu.BarrierPlanner;
import dev.titanium.vulkan.ActivePass;
import dev.titanium.vulkan.Barriers;
import dev.titanium.vulkan.FramebufferCache;
import dev.titanium.vulkan.FramebufferCacheHolder;
import dev.titanium.vulkan.SectionTester;
import dev.titanium.vulkan.TitaniumVulkan;
import dev.titanium.vulkan.VolumeTexture;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkBufferImageCopy;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkFramebufferCreateInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanCommandEncoder.class)
abstract class VulkanCommandEncoderMixin implements ActivePass {
   @Shadow
   @Final
   private VulkanDevice device;
   @Shadow
   private VkCommandBuffer currentCommandBuffer;
   @Unique
   private GpuTexture titanium$clearedDepth;
   @Unique
   private double titanium$clearedValue;
   @Unique
   private final BarrierPlanner titanium$barriers = new BarrierPlanner();
   @Unique
   private RenderPassDescriptor titanium$descriptor;
   @Unique
   private long titanium$framebuffer;
   @Unique
   private boolean titanium$hostRead;

   @Unique
   private void titanium$emit(boolean needed) {
      if (needed && this.currentCommandBuffer != null) {
         Barriers.emit(this.currentCommandBuffer, this.titanium$barriers);
         TitaniumVulkan.countEmitted();
      }
   }

   @Unique
   private void titanium$copy(int readType, long read, long readStart, long readEnd, int writeType, long write, long writeStart, long writeEnd, int usage) {
      this.titanium$clearedDepth = null;
      BarrierPlanner barriers = this.titanium$barriers;
      if (!Switches.coalesce) {
         this.titanium$emit(barriers.beforeEnd());
         return;
      }
      this.titanium$emit(barriers.beforeCopy(readType, read, readStart, readEnd, writeType, write, writeStart, writeEnd));
      barriers.copied(readType, read, readStart, readEnd, writeType, write, writeStart, writeEnd, usage);
   }

   @Unique
   private static long titanium$buffer(GpuBuffer buffer) {
      return ((VulkanGpuBuffer) buffer).vkBuffer();
   }

   @Unique
   private static long titanium$image(GpuTexture texture) {
      return ((VulkanGpuTexture) texture).vkImage();
   }

   @Unique
   private static long titanium$unit(int mip, int layer) {
      return ((long) mip << 32) + layer;
   }

   @Inject(method = "memoryBarrier(Lorg/lwjgl/system/MemoryStack;)V", at = @At("HEAD"), cancellable = true)
   private void titanium$request(MemoryStack stack, CallbackInfo ci) {
      TitaniumVulkan.countRequested();
      if (Switches.coalesce) {
         ci.cancel();
      }
   }

   @Inject(method = "endCommandBuffer", at = @At("HEAD"))
   private void titanium$end(CallbackInfo ci) {
      this.titanium$clearedDepth = null;
      this.titanium$emit(this.titanium$barriers.beforeEnd());
   }

   @Inject(method = "createRenderPass", at = @At("HEAD"))
   private void titanium$beginPass(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPassBackend> cir) {
      this.titanium$clearedDepth = null;
      this.titanium$emit(this.titanium$barriers.beforePass());
      this.titanium$descriptor = descriptor;
      this.titanium$hostRead = false;
   }

   @Inject(method = "submitRenderPass", at = @At("RETURN"))
   private void titanium$endPass(CallbackInfo ci) {
      if (Switches.coalesce) {
         this.titanium$barriers.passed();
      }
      this.titanium$descriptor = null;
      if (this.titanium$hostRead) {
         this.titanium$hostRead = false;
         Barriers.hostRead(this.currentCommandBuffer);
      }
   }

   @Override
   public RenderPassDescriptor titanium$descriptor() {
      return this.titanium$descriptor;
   }

   @Override
   public long titanium$framebuffer() {
      return this.titanium$framebuffer;
   }

   @Override
   public void titanium$requestHostRead() {
      this.titanium$hostRead = true;
   }

   @Inject(method = "writeToBuffer", at = @At("HEAD"))
   private void titanium$writeToBuffer(GpuBufferSlice destination, ByteBuffer data, CallbackInfo ci) {
      this.titanium$copy(
         0, 0L, 0L, 0L, BarrierPlanner.BUFFER, titanium$buffer(destination.buffer()), destination.offset(), destination.offset() + data.remaining(),
         destination.buffer().usage()
      );
   }

   @Inject(method = "copyToBuffer", at = @At("HEAD"))
   private void titanium$copyToBuffer(GpuBufferSlice source, GpuBufferSlice target, CallbackInfo ci) {
      this.titanium$copy(
         BarrierPlanner.BUFFER, titanium$buffer(source.buffer()), source.offset(), source.offset() + source.length(),
         BarrierPlanner.BUFFER, titanium$buffer(target.buffer()), target.offset(), target.offset() + source.length(),
         target.buffer().usage()
      );
   }

   @WrapOperation(
      method = "writeToTexture",
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/vulkan/VK12;vkCmdCopyBufferToImage(Lorg/lwjgl/vulkan/VkCommandBuffer;JJILorg/lwjgl/vulkan/VkBufferImageCopy$Buffer;)V"
      )
   )
   private void titanium$writeSlice(
      VkCommandBuffer commands, long buffer, long image, int layout, VkBufferImageCopy.Buffer region, Operation<Void> original,
      @Local(argsOnly = true) GpuTexture destination, @Local(argsOnly = true, ordinal = 1) int slice
   ) {
      if (((VolumeTexture) destination).titanium$isVolume()) {
         region.imageOffset().z(slice);
         region.imageSubresource().baseArrayLayer(0);
      }
      original.call(commands, buffer, image, layout, region);
   }

   @Inject(method = "writeToTexture", at = @At("HEAD"))
   private void titanium$writeToTexture(GpuTexture destination, ByteBuffer source, int mip, int layer, int x, int y, int width, int height, CallbackInfo ci) {
      long unit = titanium$unit(mip, layer);
      this.titanium$copy(0, 0L, 0L, 0L, BarrierPlanner.IMAGE, titanium$image(destination), unit, unit + 1L, 0);
   }

   @Inject(method = "copyBufferToTexture", at = @At("HEAD"))
   private void titanium$copyBufferToTexture(
      GpuBufferSlice source, int sourceX, int sourceY, int sourceWidth, int sourceHeight, GpuTexture destination,
      int destinationX, int destinationY, int copyWidth, int copyHeight, int mip, int layer, CallbackInfo ci
   ) {
      long unit = titanium$unit(mip, layer);
      this.titanium$copy(
         BarrierPlanner.BUFFER, titanium$buffer(source.buffer()), source.offset(), source.offset() + source.length(),
         BarrierPlanner.IMAGE, titanium$image(destination), unit, unit + 1L, 0
      );
   }

   @Inject(
      method = "copyTextureToBuffer(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lcom/mojang/renderpearl/api/buffers/GpuBuffer;JIIIII)V",
      at = @At("HEAD")
   )
   private void titanium$copyTextureToBuffer(GpuTexture source, GpuBuffer destination, long offset, int mip, int x, int y, int width, int height, CallbackInfo ci) {
      long unit = titanium$unit(mip, 0);
      this.titanium$copy(
         BarrierPlanner.IMAGE, titanium$image(source), unit, unit + 1L,
         BarrierPlanner.BUFFER, titanium$buffer(destination), offset, destination.size(), destination.usage()
      );
   }

   @Inject(method = "copyTextureToTexture", at = @At("HEAD"))
   private void titanium$copyTextureToTexture(
      GpuTexture source, GpuTexture destination, int mip, int destX, int destY, int sourceX, int sourceY, int width, int height, CallbackInfo ci
   ) {
      long unit = titanium$unit(mip, 0);
      this.titanium$copy(
         BarrierPlanner.IMAGE, titanium$image(source), unit, unit + 1L, BarrierPlanner.IMAGE, titanium$image(destination), unit, unit + 1L, 0
      );
   }

   @Inject(method = "clearColorTexture", at = @At("HEAD"))
   private void titanium$clearColor(GpuTexture texture, Vector4fc color, CallbackInfo ci) {
      this.titanium$copy(0, 0L, 0L, 0L, BarrierPlanner.IMAGE, titanium$image(texture), 0L, Long.MAX_VALUE, 0);
   }

   @Inject(method = "clearDepthTexture", at = @At("HEAD"), cancellable = true)
   private void titanium$clearDepth(GpuTexture texture, double depth, CallbackInfo ci) {
      if (Switches.coalesce && this.titanium$clearedDepth == texture && this.titanium$clearedValue == depth) {
         ci.cancel();
         return;
      }
      this.titanium$copy(0, 0L, 0L, 0L, BarrierPlanner.IMAGE, titanium$image(texture), 0L, Long.MAX_VALUE, 0);
      this.titanium$clearedDepth = texture;
      this.titanium$clearedValue = depth;
   }

   @Inject(method = "clearStencilTexture", at = @At("HEAD"))
   private void titanium$clearStencil(GpuTexture texture, byte stencil, CallbackInfo ci) {
      this.titanium$copy(0, 0L, 0L, 0L, BarrierPlanner.IMAGE, titanium$image(texture), 0L, Long.MAX_VALUE, 0);
   }

   @Inject(method = "clearColorAndDepthTextures", at = @At("HEAD"))
   private void titanium$clearBoth(GpuTexture colorTexture, Vector4fc color, GpuTexture depthTexture, double depth, CallbackInfo ci) {
      this.titanium$copy(0, 0L, 0L, 0L, BarrierPlanner.IMAGE, titanium$image(colorTexture), 0L, Long.MAX_VALUE, 0);
      this.titanium$copy(0, 0L, 0L, 0L, BarrierPlanner.IMAGE, titanium$image(depthTexture), 0L, Long.MAX_VALUE, 0);
   }

   @WrapOperation(
      method = "createRenderPass",
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/vulkan/VK12;vkCreateFramebuffer(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkFramebufferCreateInfo;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"
      )
   )
   private int titanium$framebuffer(VkDevice vkDevice, VkFramebufferCreateInfo info, VkAllocationCallbacks callbacks, LongBuffer pointer, Operation<Integer> original) {
      if (!Switches.framebuffers) {
         int created = original.call(vkDevice, info, callbacks, pointer);
         this.titanium$framebuffer = pointer.get(pointer.position());
         return created;
      }
      FramebufferCache cache = ((FramebufferCacheHolder) this.device).titanium$framebuffers();
      FramebufferCache.Key key = cache.key(info);
      long cached = cache.find(key);
      if (cached != 0L) {
         pointer.put(pointer.position(), cached);
         this.titanium$framebuffer = cached;
         return 0;
      }
      int result = original.call(vkDevice, info, callbacks, pointer);
      if (result == 0) {
         this.titanium$framebuffer = pointer.get(pointer.position());
         cache.store(key, this.titanium$framebuffer);
      }
      return result;
   }

   @WrapOperation(
      method = "createRenderPass",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;queueForDestroy(Lcom/mojang/renderpearl/backend/vulkan/Destroyable;)V"
      )
   )
   private void titanium$keepFramebuffer(VulkanCommandEncoder encoder, Destroyable destroyable, Operation<Void> original) {
      if (!Switches.framebuffers) {
         original.call(encoder, destroyable);
      }
   }

   @Inject(method = "destroy", at = @At("RETURN"))
   private void titanium$destroy(CallbackInfo ci) {
      ((FramebufferCacheHolder) this.device).titanium$framebuffers().clear(this.device.vkDevice());
      SectionTester.destroy(this.device.vkDevice());
   }
}
