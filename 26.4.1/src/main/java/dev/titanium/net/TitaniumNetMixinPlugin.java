package dev.titanium.net;

import dev.titanium.core.TitaniumCore;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class TitaniumNetMixinPlugin implements IMixinConfigPlugin {
   private boolean enabled;

   @Override
   public void onLoad(String mixinPackage) {
      this.enabled = !TitaniumCore.KRYPTON;
   }

   @Override
   public String getRefMapperConfig() {
      return null;
   }

   @Override
   public boolean shouldApplyMixin(String target, String mixin) {
      return this.enabled;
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
