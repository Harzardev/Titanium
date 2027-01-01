package dev.titanium.ui;

import com.mojang.blaze3d.Blaze3D;
import dev.titanium.core.TitaniumCore;
import dev.titanium.shaders.PackMenu;
import dev.titanium.shaders.PackOption;
import dev.titanium.shaders.PackOptions;
import dev.titanium.shaders.Shaders;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

final class ShaderPage {
   private static final long APPLY_DELAY = 500L;
   private final Runnable refill;
   private final Deque<String> path = new ArrayDeque<>();
   private PackMenu menu;
   private PackOptions shownOptions;
   private String shownPack;
   private String wantedPack;
   private long changed;
   private boolean pending;

   ShaderPage(Runnable refill) {
      this.refill = refill;
   }

   void fill(List<SettingRow> rows) {
      if (!Shaders.isSupported()) {
         rows.add(
            new ActionRow(
               Component.translatable("titanium.shaders.pack"), Component.translatable("titanium.shaders.unsupported"), Impact.NONE,
               Component.translatable("titanium.shaders.off"), () -> false, () -> {}
            )
         );
         return;
      }
      String pack = Shaders.selected();
      if (!pack.equals(this.shownPack) || this.shownOptions != Shaders.options()) {
         this.path.clear();
         this.menu = null;
         this.shownPack = pack;
         this.shownOptions = Shaders.options();
      }
      this.wantedPack = null;
      if (this.path.isEmpty()) {
         this.top(rows, pack);
      } else {
         rows.add(this.link(this.menu.title(this.path.peek()), this.menu.about(this.path.peek()), Component.translatable("titanium.shaders.back"), this.path::pop));
      }
      if (this.menu == null && !pack.isEmpty()) {
         this.menu = Shaders.menu();
      }
      if (this.menu != null) {
         for (PackMenu.Entry entry : this.menu.screen(this.path.isEmpty() ? "" : this.path.peek())) {
            rows.add(this.row(entry));
         }
      }
   }

   private void top(List<SettingRow> rows, String pack) {
      List<String> packs = new ArrayList<>(Shaders.packs());
      packs.addFirst("");
      rows.add(
         new ChoiceRow<String>(
            Component.translatable("titanium.shaders.pack"), this.about(), Impact.HIGH, () -> packs, () -> this.wantedPack == null ? Shaders.selected() : this.wantedPack,
            this::choose, ShaderPage::packName
         ) {
            @Override
            Component description() {
               return ShaderPage.this.about();
            }
         }
      );
      rows.add(
         new ActionRow(
            Component.translatable("titanium.shaders.folder"), Component.translatable("titanium.shaders.folder.about"), Impact.NONE,
            Component.translatable("titanium.shaders.open"), () -> true, ShaderPage::openFolder
         )
      );
      if (!pack.isEmpty()) {
         rows.add(
            new ActionRow(
               Component.translatable("titanium.shaders.reset"), Component.translatable("titanium.shaders.reset.about"), Impact.NONE,
               Component.translatable("titanium.shaders.reset.button"), () -> Shaders.options() != null && !Shaders.options().changes().isEmpty(), () -> {
                  Shaders.options().reset();
                  this.touch();
               }
            )
         );
      }
   }

   private Component about() {
      if (Shaders.failure() != null) {
         return Component.translatable("titanium.shaders.failed", packName(Shaders.selected()), Shaders.failure());
      }
      List<String> problems = Shaders.problems();
      return problems.isEmpty() ? Component.translatable("titanium.shaders.pack.about") : Component.translatable("titanium.shaders.problem", String.join("; ", problems));
   }

   private static Component packName(String pack) {
      if (pack.isEmpty()) {
         return Component.translatable("titanium.shaders.off");
      }
      return pack.equals(Shaders.BUILT_IN) ? Component.translatable("titanium.shaders.titanium_light") : Component.literal(pack.replaceFirst("\\.zip$", ""));
   }

   private void choose(String pack) {
      this.wantedPack = pack;
      this.changed = Util.getMillis();
   }

   private static void openFolder() {
      try {
         Files.createDirectories(Shaders.folder());
         Blaze3D.openPath(Shaders.folder());
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("The shaderpacks folder cannot be opened", e);
      }
   }

   private ActionRow link(String title, String about, Component button, Runnable action) {
      return new ActionRow(Component.literal(title), Component.literal(about), Impact.NONE, button, () -> true, () -> {
         action.run();
         this.refill.run();
      });
   }

   private SettingRow row(PackMenu.Entry entry) {
      return switch (entry.kind()) {
         case SCREEN -> this.link(this.menu.title(entry.name()), this.menu.about(entry.name()), Component.translatable("titanium.shaders.open"), () -> this.path.push(entry.name()));
         case PROFILE -> new ChoiceRow<>(
            Component.translatable("titanium.shaders.profile"), Component.translatable("titanium.shaders.profile.about"), Impact.NONE, this.menu::profiles,
            this.menu::currentProfile, profile -> {
               this.menu.applyProfile(profile);
               this.touch();
            }, profile -> profile == null ? Component.translatable("titanium.shaders.custom") : Component.literal(this.menu.profileName(profile))
         );
         case OPTION -> this.option(Shaders.options().get(entry.name()));
      };
   }

   private SettingRow option(PackOption option) {
      Component name = Component.literal(this.menu.name(option));
      Component about = Component.literal(this.menu.comment(option));
      if (option.isToggle()) {
         return new ToggleRow(name, about, Impact.NONE, false, option::on, on -> {
            option.set(on.toString());
            this.touch();
         });
      }
      if (this.menu.isSlider(option)) {
         return new SliderRow<>(
            name, about, Impact.NONE, new OptionInstance.IntRange(0, option.choices.size() - 1, false), () -> Math.max(0, option.choices.indexOf(option.value())), index -> {
               option.set(option.choices.get(index));
               this.touch();
            }, index -> Component.literal(this.menu.value(option, option.choices.get(index)))
         );
      }
      return new ChoiceRow<>(name, about, Impact.NONE, () -> option.choices, option::value, value -> {
         option.set(value);
         this.touch();
      }, value -> value.equals("true") ? CommonComponents.OPTION_ON : value.equals("false") ? CommonComponents.OPTION_OFF : Component.literal(this.menu.value(option, value)));
   }

   private void touch() {
      this.pending = true;
      this.changed = Util.getMillis();
   }

   void tick() {
      if (Util.getMillis() - this.changed < APPLY_DELAY) {
         return;
      }
      if (this.wantedPack != null && !this.wantedPack.equals(Shaders.selected())) {
         this.commit();
         this.refill.run();
      }
      this.commit();
   }

   void commit() {
      if (this.wantedPack != null) {
         Shaders.select(this.wantedPack);
         this.wantedPack = null;
      }
      if (this.pending) {
         this.pending = false;
         if (Shaders.options() != null) {
            Shaders.applyOptions();
         }
      }
   }
}
