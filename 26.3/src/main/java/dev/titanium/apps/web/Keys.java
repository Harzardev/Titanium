package dev.titanium.apps.web;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;

final class Keys {
   static final int ENTER = 13;
   private static final Map<Integer, Integer> SPECIAL = Map.ofEntries(
      Map.entry(InputConstants.KEY_RETURN, ENTER), Map.entry(InputConstants.KEY_NUMPADENTER, ENTER), Map.entry(InputConstants.KEY_BACKSPACE, 8), Map.entry(InputConstants.KEY_TAB, 9),
      Map.entry(InputConstants.KEY_DELETE, 46), Map.entry(InputConstants.KEY_INSERT, 45), Map.entry(InputConstants.KEY_HOME, 36), Map.entry(InputConstants.KEY_END, 35),
      Map.entry(InputConstants.KEY_PAGEUP, 33), Map.entry(InputConstants.KEY_PAGEDOWN, 34), Map.entry(InputConstants.KEY_LEFT, 37), Map.entry(InputConstants.KEY_UP, 38),
      Map.entry(InputConstants.KEY_RIGHT, 39), Map.entry(InputConstants.KEY_DOWN, 40)
   );

   private Keys() {
   }

   static int special(int key) {
      return SPECIAL.getOrDefault(key, 0);
   }

   static int letter(int key) {
      return key >= InputConstants.KEY_A && key <= InputConstants.KEY_Z ? 'A' + key - InputConstants.KEY_A : 0;
   }
}
