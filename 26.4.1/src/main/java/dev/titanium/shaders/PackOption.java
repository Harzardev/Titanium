package dev.titanium.shaders;

import java.util.List;

public final class PackOption {
   public enum Kind {
      TOGGLE,
      DEFINE,
      CONSTANT
   }

   public final String name;
   public final Kind kind;
   public final String original;
   public final List<String> choices;
   private String value;

   PackOption(String name, Kind kind, String original, List<String> choices) {
      this.name = name;
      this.kind = kind;
      this.original = original;
      this.choices = choices;
      this.value = original;
   }

   public String value() {
      return this.value;
   }

   public boolean isToggle() {
      return this.choices.size() == 2 && this.choices.get(0).equals("false") && this.choices.get(1).equals("true");
   }

   public boolean on() {
      return this.value.equals("true");
   }

   public boolean isChanged() {
      return !this.value.equals(this.original);
   }

   public void set(String value) {
      if (this.isToggle()) {
         this.value = value.equals("true") || value.equals("on") ? "true" : "false";
      } else {
         this.value = value;
      }
   }

   public void step(int direction) {
      int index = this.choices.indexOf(this.value);
      this.value = this.choices.get(Math.floorMod(index + direction, this.choices.size()));
   }
}
