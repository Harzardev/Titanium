package dev.titanium.shaders.glsl;

import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;

final class Preprocessor {
   private static final int VULKAN_1_2 = 4202496;

   private static long compiler;

   private Preprocessor() {
   }

   static synchronized String run(String name, String text) throws GlslException {
      ByteBuffer source = MemoryUtil.memUTF8(text, false);
      ByteBuffer file = MemoryUtil.memUTF8(name);
      ByteBuffer entry = MemoryUtil.memUTF8("main");
      if (compiler == 0L) {
         compiler = Shaderc.shaderc_compiler_initialize();
      }
      long options = Shaderc.shaderc_compile_options_initialize();
      try {
         Shaderc.shaderc_compile_options_set_target_env(options, Shaderc.shaderc_target_env_vulkan, VULKAN_1_2);
         Shaderc.shaderc_compile_options_set_suppress_warnings(options);
         long result = Shaderc.shaderc_compile_into_preprocessed_text(compiler, source, Shaderc.shaderc_fragment_shader, file, entry, options);
         try {
            if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
               throw new GlslException(Shaderc.shaderc_result_get_error_message(result));
            }
            return MemoryUtil.memUTF8(Shaderc.shaderc_result_get_bytes(result));
         } finally {
            Shaderc.shaderc_result_release(result);
         }
      } finally {
         Shaderc.shaderc_compile_options_release(options);
         MemoryUtil.memFree(entry);
         MemoryUtil.memFree(file);
         MemoryUtil.memFree(source);
      }
   }
}
