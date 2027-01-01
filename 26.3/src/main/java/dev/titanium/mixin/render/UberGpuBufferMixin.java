package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.StagingBuffer;
import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import dev.titanium.render.TitaniumMesh;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(UberGpuBuffer.class)
abstract class UberGpuBufferMixin {
   @Shadow
   @Final
   private Map<Object, TlsfAllocator.Allocation> allocationMap;
   @Unique
   private int titanium$slot = -1;

   @Inject(method = "<init>", at = @At("RETURN"))
   private void titanium$init(String name, int usage, int heapSize, int alignSize, StagingBuffer staging, CallbackInfo ci) {
      boolean indices = usage == GpuBuffer.USAGE_INDEX;
      if (indices || (usage & GpuBuffer.USAGE_VERTEX) != 0) {
         for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            if (layer.label().equals(name)) {
               this.titanium$slot = layer.ordinal() << 1 | (indices ? 1 : 0);
            }
         }
      }
   }

   @WrapOperation(
      method = "uploadStagedAllocations",
      at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")
   )
   private Object titanium$put(Map<Object, Object> map, Object key, Object allocation, Operation<Object> original) {
      if (this.titanium$slot >= 0 && key instanceof TitaniumMesh mesh) {
         mesh.titanium$setAllocation(this.titanium$slot, (TlsfAllocator.Allocation) allocation);
      }
      return original.call(map, key, allocation);
   }

   @WrapOperation(
      method = "freeAllocation",
      at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;")
   )
   private Object titanium$remove(Map<Object, Object> map, Object key, Operation<Object> original) {
      if (this.titanium$slot >= 0 && key instanceof TitaniumMesh mesh) {
         mesh.titanium$setAllocation(this.titanium$slot, null);
      }
      return original.call(map, key);
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void titanium$close(CallbackInfo ci) {
      if (this.titanium$slot >= 0) {
         for (Object key : this.allocationMap.keySet()) {
            if (key instanceof TitaniumMesh mesh) {
               mesh.titanium$setAllocation(this.titanium$slot, null);
            }
         }
      }
   }

   @Inject(method = "getAllocation", at = @At("HEAD"), cancellable = true)
   private void titanium$get(Object key, CallbackInfoReturnable<TlsfAllocator.Allocation> cir) {
      if (this.titanium$slot >= 0 && key instanceof TitaniumMesh mesh) {
         cir.setReturnValue(mesh.titanium$allocation(this.titanium$slot));
      }
   }
}
