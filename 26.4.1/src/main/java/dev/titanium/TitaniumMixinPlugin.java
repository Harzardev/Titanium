package dev.titanium;

import dev.titanium.core.TitaniumCore;
import dev.titanium.core.config.Option;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class TitaniumMixinPlugin implements IMixinConfigPlugin {
   private boolean terrain;
   private boolean waterMask;

   @Override
   public void onLoad(String mixinPackage) {
      this.terrain = !TitaniumCore.SODIUM;
      this.waterMask = Option.WATER_MASK.on();
   }

   @Override
   public String getRefMapperConfig() {
      return null;
   }

   @Override
   public boolean shouldApplyMixin(String target, String mixin) {
      if (mixin.contains(".mixin.render.")) {
         return this.terrain;
      }
      if (mixin.endsWith(".WaterMaskMixin")) {
         return this.waterMask;
      }
      return true;
   }

   @Override
   public void acceptTargets(Set<String> mine, Set<String> others) {
   }

   @Override
   public List<String> getMixins() {
      return null;
   }

   @Override
   public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
   }

   @Override
   public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
   }
}
