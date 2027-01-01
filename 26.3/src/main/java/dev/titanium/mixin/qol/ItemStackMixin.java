package dev.titanium.mixin.qol;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.titanium.items.Preview;
import java.util.Optional;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
   @ModifyReturnValue(method = "getTooltipImage", at = @At("RETURN"))
   private Optional<TooltipComponent> titanium$preview(Optional<TooltipComponent> image) {
      return image.isPresent() ? image : Preview.of((ItemStack) (Object) this);
   }
}
