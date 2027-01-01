package dev.titanium.mixin.bench;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuSurface;
import dev.titanium.bench.Benchmark;
import dev.titanium.bench.Waits;
import dev.titanium.render.Tuner;
import dev.titanium.shaders.Shaders;
import dev.titanium.ui.FrameHistory;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @Shadow
   @Final
   private GpuSurface windowSurface;

   @Inject(method = "renderFrame", at = @At("HEAD"), require = 0)
   private void titanium$begin(boolean advanceGameTime, CallbackInfo ci) {
      FrameHistory.record();
      Benchmark.beginFrame(this.windowSurface);
      Tuner.beginFrame(Benchmark.isActive() || Shaders.isActive());
   }

   @WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;acquireNextTexture()V"), require = 0)
   private void titanium$acquire(GpuSurface surface, Operation<Void> original) {
      long started = System.nanoTime();
      original.call(surface);
      Waits.acquired(started);
   }

   @WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"), require = 0)
   private void titanium$submit(CommandEncoder encoder, Operation<Void> original) {
      long started = System.nanoTime();
      original.call(encoder);
      Waits.submitted(started);
   }

   @WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;present()V"), require = 0)
   private void titanium$present(GpuSurface surface, Operation<Void> original) {
      long started = System.nanoTime();
      original.call(surface);
      Waits.presented(started);
   }

   @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"), require = 0)
   private void titanium$end(boolean advanceGameTime, CallbackInfo ci) {
      Benchmark.endFrame();
      Tuner.endFrame();
   }
}
