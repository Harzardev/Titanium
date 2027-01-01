package dev.titanium.qol;

public final class Toggle extends Setting<Boolean> {
   Toggle(String key, boolean fallback) {
      super(key, fallback);
   }

   public boolean on() {
      return this.get();
   }

   @Override
   protected Boolean read(String text) {
      return Boolean.valueOf(text);
   }
}
