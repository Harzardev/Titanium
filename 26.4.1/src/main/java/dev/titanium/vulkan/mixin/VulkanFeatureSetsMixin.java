package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import dev.titanium.core.config.Option;
import dev.titanium.vulkan.TitaniumVulkan;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanFeatureSets.class)
abstract class VulkanFeatureSetsMixin {
   @ModifyReturnValue(method = "optionalFeatureSets", at = @At("RETURN"))
   private static Set<FeatureSet> titanium$optional(Set<FeatureSet> original) {
      Set<FeatureSet> result = new ObjectOpenHashSet<>(original);
      result.add(TitaniumVulkan.SHADER_PACK_FEATURESET);
      if (!Option.PUSH_DESCRIPTORS.on()) {
         return result;
      }
      result.add(TitaniumVulkan.PUSH_DESCRIPTOR_FEATURESET);
      result.add(TitaniumVulkan.SECTION_TEST_FEATURESET);
      return result;
   }
}
