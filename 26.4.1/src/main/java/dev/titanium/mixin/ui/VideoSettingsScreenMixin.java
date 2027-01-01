package dev.titanium.mixin.ui;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.List;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VideoSettingsScreen.class)
abstract class VideoSettingsScreenMixin {
   @WrapWithCondition(method = "displayOptions", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 0))
   private static boolean titanium$hidePresentation(List<Object> options, Object option) {
      return false;
   }
}
