package dev.titanium.qol;

import java.util.List;
import java.util.Locale;

public final class Choice<E extends Enum<E>> extends Setting<E> {
   public final List<E> values;

   Choice(String key, E fallback) {
      super(key, fallback);
      this.values = List.of(fallback.getDeclaringClass().getEnumConstants());
   }

   public boolean is(E value) {
      return this.get() == value;
   }

   public static String name(Enum<?> value) {
      return value.name().toLowerCase(Locale.ROOT);
   }

   @Override
   protected E read(String text) {
      return this.values.stream().filter(value -> name(value).equals(text)).findFirst().orElse(null);
   }

   @Override
   protected String write(E value) {
      return name(value);
   }
}
