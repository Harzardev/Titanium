package dev.titanium.qol;

public abstract class Setting<T> {
   public final String key;
   public final T fallback;
   private T value;
   private T plain;

   protected Setting(String key, T fallback) {
      this.key = key;
      this.fallback = fallback;
      this.value = fallback;
      QualityOfLife.register(this);
   }

   public final T get() {
      return this.plain == null || QualityOfLife.EXTRAS.on() ? this.value : this.plain;
   }

   public final void plain(T value) {
      this.plain = value;
   }

   public void set(T value) {
      if (!value.equals(this.value)) {
         this.value = value;
         QualityOfLife.touch();
      }
   }

   public final void reset() {
      this.set(this.fallback);
   }

   final void load(String text) {
      T read = this.read(text);
      if (read != null) {
         this.value = read;
      }
   }

   final String save() {
      return this.write(this.value);
   }

   public final void change(String text) {
      T read = this.read(text);
      if (read != null) {
         this.set(read);
      }
   }

   public final String text() {
      return this.write(this.value);
   }

   protected abstract T read(String text);

   protected String write(T value) {
      return value.toString();
   }
}
