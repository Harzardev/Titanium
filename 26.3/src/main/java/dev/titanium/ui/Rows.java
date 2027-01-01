package dev.titanium.ui;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import dev.titanium.core.config.Option;
import dev.titanium.core.config.Switches;
import dev.titanium.core.config.TitaniumConfig;
import dev.titanium.qol.Amount;
import dev.titanium.qol.Choice;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Setting;
import dev.titanium.qol.TextColor;
import dev.titanium.qol.Toggle;
import dev.titanium.textures.BuiltInPack;
import dev.titanium.textures.TexturePack;
import java.util.Optional;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

final class Rows {
   private static final int FAR_STEP = 4;

   private Rows() {
   }

   static <T> SettingRow of(OptionInstance<T> option, String about, Impact impact) {
      Component description = Component.translatable("titanium.about." + about);
      if (option.values() == OptionInstance.BOOLEAN_VALUES) {
         return new ToggleRow(option.caption, description, impact, false, () -> Boolean.TRUE.equals(option.get()), value -> set(option, value));
      }
      if (option.values() instanceof OptionInstance.CycleableValueSet<T> cycle) {
         return new ChoiceRow<>(
            option.caption, description, impact, () -> cycle.valueListSupplier().getSelectedList(), option::get, option::set, value -> label(option, value)
         );
      }
      if (option.values() instanceof OptionInstance.SliderableValueSet<T> slider) {
         return new SliderRow<>(option.caption, description, impact, slider, option::get, option::set, value -> label(option, value));
      }
      throw new IllegalArgumentException(about);
   }

   @SuppressWarnings("unchecked")
   private static <T> void set(OptionInstance<T> option, Boolean value) {
      option.set((T) value);
   }

   private static <T> Component label(OptionInstance<T> option, T value) {
      Component text = option.toString.apply(value);
      if (text.getContents() instanceof TranslatableContents contents && contents.getArgs().length == 2) {
         Object argument = contents.getArgs()[1];
         Component plain = argument instanceof Component component ? component : Component.literal(String.valueOf(argument));
         switch (contents.getKey()) {
            case "options.generic_value" -> {
               return plain;
            }
            case "options.percent_value" -> {
               return plain.copy().append("%");
            }
            case "options.pixel_value" -> {
               return plain.copy().append("px");
            }
            default -> {
               return text;
            }
         }
      }
      return text;
   }

   static SettingRow of(Option option, Impact gain) {
      return new ToggleRow(
         Component.translatable("titanium.option." + option.key), Component.translatable("titanium.option." + option.key + ".about"), gain, true, () -> TitaniumConfig.get().isEnabled(option),
         value -> {
            TitaniumConfig.get().set(option, value);
            Switches.reset();
         }
      );
   }

   static SettingRow farDistance() {
      Amount distance = QualityOfLife.FAR_DISTANCE;
      return new SliderRow<>(
         Component.translatable("titanium.qol.far.distance"), Component.translatable("titanium.qol.far.distance.about"), Impact.MEDIUM,
         new OptionInstance.IntRange(distance.lowest / FAR_STEP, distance.highest / FAR_STEP, false), () -> distance.get() / FAR_STEP,
         value -> distance.set(value * FAR_STEP), value -> Component.literal(distance.describe(value * FAR_STEP))
      );
   }

   static SettingRow pack(BuiltInPack pack) {
      String key = "titanium." + pack.id() + ".pack";
      return new ToggleRow(Component.translatable(key), Component.translatable(key + ".about"), Impact.NONE, false, pack::isSelected, pack::select);
   }

   static SettingRow steps(Amount amount, int step, Impact impact, Runnable after) {
      return new SliderRow<>(
         Component.translatable("titanium.qol." + amount.key), Component.translatable("titanium.qol." + amount.key + ".about"), impact,
         new OptionInstance.IntRange(amount.lowest / step, amount.highest / step, false), () -> amount.get() / step,
         value -> {
            if (amount.get() != value * step) {
               amount.set(value * step);
               after.run();
            }
         }, value -> Component.literal(amount.describe(value * step))
      );
   }

   static SettingRow redrawing(Setting<?> setting, Impact impact) {
      Component name = Component.translatable("titanium.qol." + setting.key), about = Component.translatable("titanium.qol." + setting.key + ".about");
      return switch (setting) {
         case Toggle toggle -> new ToggleRow(name, about, impact, false, toggle::on, value -> {
            toggle.set(value);
            TexturePack.redraw();
         });
         case Choice<?> choice -> redrawing(choice, name, about, impact);
         default -> throw new IllegalArgumentException(setting.key);
      };
   }

   private static <E extends Enum<E>> SettingRow redrawing(Choice<E> choice, Component name, Component about, Impact impact) {
      return new ChoiceRow<>(name, about, impact, () -> choice.values, choice::get, value -> {
         choice.set(value);
         TexturePack.redraw();
      }, value -> Component.translatable("titanium.qol." + choice.key + "." + Choice.name(value)));
   }

   static SettingRow of(Setting<?> setting) {
      return of(setting, Impact.NONE);
   }

   static SettingRow of(Setting<?> setting, Impact impact) {
      Component name = Component.translatable("titanium.qol." + setting.key), about = Component.translatable("titanium.qol." + setting.key + ".about");
      return switch (setting) {
         case Toggle toggle -> new ToggleRow(name, about, impact, false, toggle::on, toggle::set);
         case Choice<?> choice -> choice(choice, name, about);
         case Amount amount -> new SliderRow<>(
            name, about, impact, new OptionInstance.IntRange(amount.lowest, amount.highest, true), amount::get, amount::set,
            value -> Component.literal(amount.describe(value))
         );
         default -> throw new IllegalArgumentException(setting.key);
      };
   }

   private static <E extends Enum<E>> SettingRow choice(Choice<E> choice, Component name, Component about) {
      String prefix = choice.fallback instanceof TextColor ? "titanium.color." : "titanium.qol." + choice.key + ".";
      return new ChoiceRow<>(name, about, Impact.NONE, () -> choice.values, choice::get, choice::set, value -> Component.translatable(prefix + Choice.name(value)));
   }

   static SettingRow videoMode(Window window) {
      Monitor monitor = window.findBestMonitor();
      int count = monitor == null ? 0 : monitor.modeCount();
      SliderRow<Integer> row = new SliderRow<>(
         Component.translatable("options.fullscreen.exclusive.mode"), Component.translatable("titanium.about.video_mode"), Impact.HIGH,
         new OptionInstance.IntRange(-1, Math.max(0, count - 1), false),
         () -> monitor == null ? -1 : window.getPreferredFullscreenVideoMode().map(monitor::indexOfMode).orElse(-1),
         value -> window.setPreferredFullscreenVideoMode(value < 0 || value >= count ? Optional.empty() : Optional.of(monitor.mode(value))),
         value -> value < 0 || value >= count ? Component.translatable("options.fullscreen.current") : describe(monitor.mode(value))
      );
      row.active = count > 0;
      return row;
   }

   private static Component describe(VideoMode mode) {
      return Component.literal(mode.getWidth() + "x" + mode.getHeight() + " " + mode.refreshRateLabel() + "Hz");
   }
}
