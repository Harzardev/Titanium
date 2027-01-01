package dev.titanium.core.config;

public enum Option {
   FACING_CULL("render.facing_cull", true),
   TIGHT_FRUSTUM("render.tight_frustum", true),
   FAST_DRAW_LIST("render.fast_draw_list", true),
   WATER_MASK("render.skip_unused_water_mask", true),
   HIDDEN_TERRAIN("render.hidden_terrain", true),
   SMALL_PIECES("render.small_pieces", true),
   HIDDEN_ENTITIES("render.hidden_entities", true),
   FAST_SHADERS("render.fast_shaders", true),
   LATE_SKY("render.late_sky", true),
   FAST_BLOCKS("render.fast_blocks", true),
   COMPACT_CORNERS("render.compact_corners", false),
   SELF_TUNING("render.self_tuning", true),
   PUSH_DESCRIPTORS("vulkan.push_descriptors", true),
   BUFFER_VIEW_CACHE("vulkan.buffer_view_cache", true),
   FRAMEBUFFER_CACHE("vulkan.framebuffer_cache", true),
   BARRIER_COALESCING("vulkan.barrier_coalescing", true),
   DEBUG_LABELS("vulkan.debug_labels", false),
   CRASH_MARKERS("vulkan.crash_markers", false),
   DIRECT_DRAWS("vulkan.direct_draws", true),
   NETWORK_FLUSH("network.flush_consolidation", true),
   NETWORK_SOCKET("network.socket_tuning", true),
   NETWORK_CODEC("network.fast_codec", true),
   CHUNK_UNPACKING("network.chunk_unpacking", true),
   PRELOADING("start.preloading", true);

   public final String key;
   public final boolean defaultValue;

   Option(String key, boolean defaultValue) {
      this.key = key;
      this.defaultValue = defaultValue;
   }

   public boolean on() {
      return TitaniumConfig.get().isEnabled(this);
   }
}
