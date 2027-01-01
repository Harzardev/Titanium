package dev.titanium.qol.display;

import com.google.common.collect.Ordering;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Toggle;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;

final class EffectsDisplay extends OwnDisplay {
   private static final int ICON = 18;
   private static final int GAP = 4;
   private static final int ENDING_TICKS = 200;
   private static final int HIGHEST_NAMED = 10;
   private static final int ENDING = 0xFFFF8A6B;
   private static final List<MobEffectInstance> EXAMPLE = List.of(new MobEffectInstance(MobEffects.SPEED, 1790, 1), new MobEffectInstance(MobEffects.STRENGTH, 900));
   private List<MobEffectInstance> effects = List.of();

   EffectsDisplay(Toggle shown) {
      super(shown, "effects", 0.0F, 0.5F);
   }

   @Override
   protected boolean measure(boolean sample) {
      this.effects = sample ? EXAMPLE : this.minecraft.player == null ? List.of()
         : Ordering.natural().reverse().sortedCopy(this.minecraft.player.getActiveEffects()).stream().filter(MobEffectInstance::showIcon).toList();
      this.width = ICON + GAP + this.effects.stream().mapToInt(effect -> Math.max(this.font().width(name(effect)), this.font().width(this.time(effect)))).max().orElse(0);
      this.height = this.effects.size() * (ICON + 2) - 2;
      return !this.effects.isEmpty();
   }

   private static String name(MobEffectInstance effect) {
      String name = effect.getEffect().value().getDisplayName().getString();
      int level = effect.getAmplifier();
      if (level == 0) {
         return name;
      }
      return name + " " + (level < HIGHEST_NAMED ? Component.translatable("enchantment.level." + (level + 1)).getString() : Integer.toString(level + 1));
   }

   private String time(MobEffectInstance effect) {
      float rate = this.minecraft.level == null ? 20.0F : this.minecraft.level.tickRateManager().tickrate();
      return MobEffectUtil.formatDuration(effect, 1.0F, rate).getString();
   }

   @Override
   protected void draw(GuiGraphicsExtractor graphics, boolean sample) {
      int y = 0;
      for (MobEffectInstance effect : this.effects) {
         graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(effect.getEffect()), 0, y, ICON, ICON);
         line(graphics, this.font(), name(effect), ICON + GAP, y);
         line(graphics, this.font(), this.time(effect), ICON + GAP, y + LINE, effect.endsWithin(ENDING_TICKS) ? ENDING : QualityOfLife.COLOR.get().argb());
         y += ICON + 2;
      }
   }
}
