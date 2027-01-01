package dev.titanium.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityRendererAccessor {
   @Invoker("affectedByCulling")
   boolean titanium$affectedByCulling(Entity entity);

   @Invoker("getBoundingBoxForCulling")
   AABB titanium$cullingBox(Entity entity, float partialTicks);

   @Invoker("shouldShowName")
   boolean titanium$showsName(Entity entity, double distance);

   @Invoker("submitNameDisplay")
   void titanium$submitName(EntityRenderState state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera);
}
