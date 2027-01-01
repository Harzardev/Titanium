package dev.titanium.mixin.render;

import dev.titanium.render.NameOnly;
import java.util.List;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
abstract class EntityRenderStateMixin implements NameOnly {
   @Shadow
   public boolean displayFireAnimation;
   @Shadow
   @Final
   public List<EntityRenderState.ShadowPiece> shadowPieces;
   @Unique
   private boolean titanium$onlyName;

   @Override
   public void titanium$showOnlyName() {
      this.titanium$onlyName = true;
      this.displayFireAnimation = false;
      this.shadowPieces.clear();
   }

   @Override
   public boolean titanium$isOnlyName() {
      return this.titanium$onlyName;
   }
}
