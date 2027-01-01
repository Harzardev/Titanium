package dev.titanium.core.config;

public final class Switches {
   public static boolean facing;
   public static boolean tight;
   public static boolean fastList;
   public static boolean hidden;
   public static boolean pieces;
   public static boolean entities;
   public static boolean shaders;
   public static boolean lateSky;
   public static boolean fastBlocks;
   public static boolean tuning;
   public static boolean coalesce;
   public static boolean markers;
   public static boolean direct;
   public static boolean framebuffers;
   public static boolean bufferViews;
   public static boolean geometryOnly;
   public static boolean skipTerrain;

   static {
      reset();
   }

   private Switches() {
   }

   public static boolean isEmptyWorld() {
      return skipTerrain || geometryOnly;
   }

   public static void reset() {
      facing = Option.FACING_CULL.on();
      tight = Option.TIGHT_FRUSTUM.on();
      fastList = Option.FAST_DRAW_LIST.on();
      hidden = Option.HIDDEN_TERRAIN.on();
      pieces = Option.SMALL_PIECES.on();
      entities = Option.HIDDEN_ENTITIES.on();
      shaders = Option.FAST_SHADERS.on();
      lateSky = Option.LATE_SKY.on();
      fastBlocks = Option.FAST_BLOCKS.on();
      tuning = Option.SELF_TUNING.on();
      coalesce = Option.BARRIER_COALESCING.on();
      markers = Option.CRASH_MARKERS.on();
      direct = Option.DIRECT_DRAWS.on();
      framebuffers = Option.FRAMEBUFFER_CACHE.on();
      bufferViews = Option.BUFFER_VIEW_CACHE.on();
      geometryOnly = false;
      skipTerrain = false;
   }

   public static void vanilla() {
      reset();
      facing = false;
      tight = false;
      fastList = false;
      hidden = false;
      pieces = false;
      entities = false;
      shaders = false;
      lateSky = false;
      coalesce = false;
      markers = true;
      direct = false;
      framebuffers = false;
      bufferViews = false;
   }
}
