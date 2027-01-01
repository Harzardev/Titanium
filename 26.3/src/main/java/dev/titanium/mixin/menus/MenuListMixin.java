package dev.titanium.mixin.menus;

import dev.titanium.menus.Menus;
import java.util.List;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractSelectionList.class)
abstract class MenuListMixin<E extends AbstractSelectionList.Entry<E>> {
   @Shadow
   public abstract List<E> children();

   @Shadow
   protected abstract void extractItem(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, E entry);

   @Inject(method = "extractItem", at = @At("HEAD"), require = 0)
   private void titanium$beforeRow(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, E entry, CallbackInfo ci) {
      Menus.beforeRow(entry);
   }

   @Inject(method = "extractListItems", at = @At("TAIL"), require = 0)
   private void titanium$movedRows(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      AbstractWidget list = (AbstractWidget) (Object) this;
      for (E entry : this.children()) {
         if (Menus.reachesOut(entry) && (entry.getY() + entry.getHeight() < list.getY() || entry.getY() > list.getBottom())) {
            this.extractItem(graphics, mouseX, mouseY, partialTick, entry);
         }
      }
   }

   @SuppressWarnings("unchecked")
   @Inject(method = "getEntryAtPosition", at = @At("HEAD"), cancellable = true, require = 0)
   private void titanium$movedRow(double x, double y, CallbackInfoReturnable<E> cir) {
      GuiEventListener row = Menus.rowAt((AbstractSelectionList<?>) (Object) this, x, y);
      if (row != null) {
         cir.setReturnValue((E) row);
      }
   }
}
