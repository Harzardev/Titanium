package dev.titanium.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import dev.titanium.core.TitaniumCore;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.vulkan.KHRDynamicRendering;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK13;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRenderingCreateInfoKHR;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;
import org.lwjgl.vulkan.VkPushConstantRange;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkVertexInputAttributeDescription;
import org.lwjgl.vulkan.VkVertexInputBindingDescription;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

public final class SectionTester {
   public static final int BOX_SIZE = 40;
   private static final int BOX_VERTICES = 36;
   private static final int PUSH_SIZE = 68;
   private static final String VERTEX = """
      #version 450
      layout(push_constant) uniform Push { mat4 clip; float bias; } push;
      layout(location = 0) in vec3 low;
      layout(location = 1) in vec3 high;
      layout(location = 2) in uvec4 slots;
      layout(location = 0) flat out uvec4 marked;
      const int CORNERS[36] = int[36](
         0, 1, 5, 5, 4, 0,
         2, 6, 7, 7, 3, 2,
         0, 2, 3, 3, 1, 0,
         4, 5, 7, 7, 6, 4,
         0, 4, 6, 6, 2, 0,
         1, 3, 7, 7, 5, 1
      );
      void main() {
         int corner = CORNERS[gl_VertexIndex];
         vec3 position = mix(low, high, vec3(corner & 1, corner >> 1 & 1, corner >> 2));
         vec4 clip = push.clip * vec4(position, 1.0);
         clip.z = clip.w > push.bias + 0.1 ? min(clip.z * clip.w / (clip.w - push.bias), clip.w) : clip.z;
         gl_Position = clip;
         marked = slots;
      }
      """;
   private static final String FRAGMENT = """
      #version 450
      layout(early_fragment_tests) in;
      layout(std430, binding = 0) writeonly buffer Results { uint data[]; } results;
      layout(location = 0) flat in uvec4 marked;
      void main() {
         results.data[marked.x] = 1u;
         results.data[marked.y] = 1u;
         results.data[marked.z] = 1u;
         results.data[marked.w] = 1u;
      }
      """;
   private static long setLayout;
   private static long pipelineLayout;
   private static long pipeline;
   private static boolean failed;

   private SectionTester() {
   }

   public static boolean ready(GpuDevice device, GpuFormat color, GpuFormat depth) {
      if (failed || !TitaniumVulkan.sectionTests()) {
         return false;
      }
      if (pipeline == 0L) {
         if (!(device instanceof FrontDevice front) || !(front.titanium$backend() instanceof VulkanDevice vulkan)) {
            failed = true;
            return false;
         }
         create(vulkan, VulkanConst.toVk(color), VulkanConst.toVk(depth));
      }
      return pipeline != 0L && !failed;
   }

   public static void test(RenderPass pass, GpuBufferSlice boxes, int count, GpuBufferSlice results, Matrix4fc clip, float bias, boolean split) {
      FrontPass front = (FrontPass) pass;
      PassState state = (PassState) front.titanium$backend();
      VulkanDevice device = state.titanium$device();
      ActivePass active = (ActivePass) device.createCommandEncoder();
      VkCommandBuffer commands = state.titanium$commands();
      try (MemoryStack stack = MemoryStack.stackPush()) {
         VK10.vkCmdBindPipeline(commands, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, pipeline);
         VkDescriptorBufferInfo.Buffer info = VkDescriptorBufferInfo.calloc(1, stack)
            .buffer(((VulkanGpuBuffer) results.buffer()).vkBuffer())
            .offset(results.offset())
            .range(results.length());
         VkWriteDescriptorSet.Buffer write = VkWriteDescriptorSet.calloc(1, stack)
            .sType$Default()
            .dstBinding(0)
            .descriptorCount(1)
            .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_BUFFER)
            .pBufferInfo(info);
         KHRPushDescriptor.vkCmdPushDescriptorSetKHR(commands, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, pipelineLayout, 0, write);
         ByteBuffer matrix = stack.malloc(PUSH_SIZE);
         clip.get(matrix);
         matrix.putFloat(64, bias);
         VK10.vkCmdPushConstants(commands, pipelineLayout, VK10.VK_SHADER_STAGE_VERTEX_BIT, 0, matrix);
         VK10.vkCmdBindVertexBuffers(commands, 0, stack.longs(((VulkanGpuBuffer) boxes.buffer()).vkBuffer()), stack.longs(boxes.offset()));
         VK10.vkCmdDraw(commands, BOX_VERTICES, count, 0, 0);
         if (split) {
            restart(stack, OpenPass.descriptor(), commands);
         } else {
            active.titanium$requestHostRead();
         }
      }
      state.titanium$invalidate();
      front.titanium$forgetPipeline();
   }

   private static void restart(MemoryStack stack, RenderPassDescriptor descriptor, VkCommandBuffer commands) {
      KHRDynamicRendering.vkCmdEndRenderingKHR(commands);
      Barriers.emit(
         stack, commands,
         VK13.VK_PIPELINE_STAGE_2_FRAGMENT_SHADER_BIT | VK13.VK_PIPELINE_STAGE_2_COLOR_ATTACHMENT_OUTPUT_BIT
            | VK13.VK_PIPELINE_STAGE_2_EARLY_FRAGMENT_TESTS_BIT | VK13.VK_PIPELINE_STAGE_2_LATE_FRAGMENT_TESTS_BIT,
         VK13.VK_ACCESS_2_SHADER_STORAGE_WRITE_BIT | VK13.VK_ACCESS_2_COLOR_ATTACHMENT_WRITE_BIT | VK13.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT,
         VK13.VK_PIPELINE_STAGE_2_DRAW_INDIRECT_BIT | VK13.VK_PIPELINE_STAGE_2_HOST_BIT | VK13.VK_PIPELINE_STAGE_2_COLOR_ATTACHMENT_OUTPUT_BIT
            | VK13.VK_PIPELINE_STAGE_2_EARLY_FRAGMENT_TESTS_BIT | VK13.VK_PIPELINE_STAGE_2_LATE_FRAGMENT_TESTS_BIT
            | VK13.VK_PIPELINE_STAGE_2_FRAGMENT_SHADER_BIT,
         VK13.VK_ACCESS_2_SHADER_STORAGE_WRITE_BIT | VK13.VK_ACCESS_2_INDIRECT_COMMAND_READ_BIT | VK13.VK_ACCESS_2_HOST_READ_BIT | VK13.VK_ACCESS_2_COLOR_ATTACHMENT_READ_BIT
            | VK13.VK_ACCESS_2_COLOR_ATTACHMENT_WRITE_BIT | VK13.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_READ_BIT
            | VK13.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT
      );
      int count = descriptor.colorAttachments().size();
      VkRenderingAttachmentInfo.Buffer colors = VkRenderingAttachmentInfo.calloc(count, stack);
      for (int i = 0; i < count; i++) {
         RenderPassDescriptor.Attachment<?> attachment = descriptor.colorAttachments().get(i);
         keep(colors.get(i).sType$Default(), attachment == null ? null : attachment.textureView());
      }
      VkRenderingInfo info = VkRenderingInfo.calloc(stack).sType$Default().layerCount(1).pColorAttachments(colors);
      if (descriptor.depthAttachment() != null) {
         VkRenderingAttachmentInfo depth = VkRenderingAttachmentInfo.calloc(stack).sType$Default();
         keep(depth, descriptor.depthAttachment().textureView());
         info.pDepthAttachment(depth);
      }
      RenderPass.RenderArea area = descriptor.renderArea();
      info.renderArea().offset().set(area.x(), area.y());
      info.renderArea().extent().set(area.width(), area.height());
      KHRDynamicRendering.vkCmdBeginRenderingKHR(commands, info);
   }

   private static void keep(VkRenderingAttachmentInfo info, GpuTextureView view) {
      if (view == null) {
         info.loadOp(VK10.VK_ATTACHMENT_LOAD_OP_DONT_CARE).storeOp(VK10.VK_ATTACHMENT_STORE_OP_DONT_CARE);
         return;
      }
      info.imageView(((VulkanGpuTextureView) view).vkImageView())
         .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
         .loadOp(VK10.VK_ATTACHMENT_LOAD_OP_LOAD)
         .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
   }

   private static void create(VulkanDevice device, int colorFormat, int depthFormat) {
      VkDevice vk = device.vkDevice();
      try (MemoryStack stack = MemoryStack.stackPush()) {
         LongBuffer pointer = stack.callocLong(1);
         VkDescriptorSetLayoutBinding.Buffer binding = VkDescriptorSetLayoutBinding.calloc(1, stack)
            .binding(0)
            .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_BUFFER)
            .descriptorCount(1)
            .stageFlags(VK10.VK_SHADER_STAGE_FRAGMENT_BIT);
         VkDescriptorSetLayoutCreateInfo set = VkDescriptorSetLayoutCreateInfo.calloc(stack)
            .sType$Default()
            .flags(KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR)
            .pBindings(binding);
         VulkanUtils.crashIfFailure(device, VK10.vkCreateDescriptorSetLayout(vk, set, null, pointer), "Couldn't create section test layout");
         setLayout = pointer.get(0);
         VkPushConstantRange.Buffer range = VkPushConstantRange.calloc(1, stack).stageFlags(VK10.VK_SHADER_STAGE_VERTEX_BIT).size(PUSH_SIZE);
         VkPipelineLayoutCreateInfo layout = VkPipelineLayoutCreateInfo.calloc(stack)
            .sType$Default()
            .pSetLayouts(stack.longs(setLayout))
            .pPushConstantRanges(range);
         VulkanUtils.crashIfFailure(device, VK10.vkCreatePipelineLayout(vk, layout, null, pointer), "Couldn't create section test pipeline layout");
         pipelineLayout = pointer.get(0);
         long vertex = module(device, VERTEX, Shaderc.shaderc_glsl_vertex_shader);
         long fragment = module(device, FRAGMENT, Shaderc.shaderc_glsl_fragment_shader);
         VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);
         stages.get(0).sType$Default().stage(VK10.VK_SHADER_STAGE_VERTEX_BIT).module(vertex).pName(stack.UTF8("main"));
         stages.get(1).sType$Default().stage(VK10.VK_SHADER_STAGE_FRAGMENT_BIT).module(fragment).pName(stack.UTF8("main"));
         VkVertexInputBindingDescription.Buffer input = VkVertexInputBindingDescription.calloc(1, stack)
            .stride(BOX_SIZE)
            .inputRate(VK10.VK_VERTEX_INPUT_RATE_INSTANCE);
         VkVertexInputAttributeDescription.Buffer attributes = VkVertexInputAttributeDescription.calloc(3, stack);
         attributes.get(0).location(0).format(VK10.VK_FORMAT_R32G32B32_SFLOAT).offset(0);
         attributes.get(1).location(1).format(VK10.VK_FORMAT_R32G32B32_SFLOAT).offset(12);
         attributes.get(2).location(2).format(VK10.VK_FORMAT_R32G32B32A32_UINT).offset(24);
         VkPipelineColorBlendAttachmentState.Buffer blend = VkPipelineColorBlendAttachmentState.calloc(1, stack);
         VkPipelineRenderingCreateInfoKHR rendering = VkPipelineRenderingCreateInfoKHR.calloc(stack)
            .sType$Default()
            .pColorAttachmentFormats(stack.ints(colorFormat))
            .depthAttachmentFormat(depthFormat);
         rendering.colorAttachmentCount(1);
         VkGraphicsPipelineCreateInfo.Buffer info = VkGraphicsPipelineCreateInfo.calloc(1, stack)
            .sType$Default()
            .pNext(rendering)
            .pStages(stages)
            .pVertexInputState(
               VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default().pVertexBindingDescriptions(input).pVertexAttributeDescriptions(attributes)
            )
            .pInputAssemblyState(VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST))
            .pViewportState(VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1))
            .pRasterizationState(
               VkPipelineRasterizationStateCreateInfo.calloc(stack)
                  .sType$Default()
                  .polygonMode(VK10.VK_POLYGON_MODE_FILL)
                  .cullMode(VK10.VK_CULL_MODE_BACK_BIT)
                  .frontFace(VK10.VK_FRONT_FACE_CLOCKWISE)
                  .lineWidth(1.0F)
            )
            .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT))
            .pDepthStencilState(
               VkPipelineDepthStencilStateCreateInfo.calloc(stack)
                  .sType$Default()
                  .depthTestEnable(true)
                  .depthWriteEnable(false)
                  .depthCompareOp(VK10.VK_COMPARE_OP_GREATER_OR_EQUAL)
            )
            .pColorBlendState(VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(blend))
            .pDynamicState(
               VkPipelineDynamicStateCreateInfo.calloc(stack)
                  .sType$Default()
                  .pDynamicStates(stack.ints(VK10.VK_DYNAMIC_STATE_VIEWPORT, VK10.VK_DYNAMIC_STATE_SCISSOR))
            )
            .layout(pipelineLayout);
         VulkanUtils.crashIfFailure(device, VK10.vkCreateGraphicsPipelines(vk, 0L, info, null, pointer), "Couldn't create section test pipeline");
         pipeline = pointer.get(0);
         VK10.vkDestroyShaderModule(vk, vertex, null);
         VK10.vkDestroyShaderModule(vk, fragment, null);
      } catch (RuntimeException e) {
         failed = true;
         TitaniumCore.LOGGER.warn("Hidden terrain skipping is unavailable", e);
      }
   }

   private static long module(VulkanDevice device, String source, int kind) {
      long compiler = Shaderc.shaderc_compiler_initialize();
      long options = Shaderc.shaderc_compile_options_initialize();
      Shaderc.shaderc_compile_options_set_target_env(options, Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_2);
      Shaderc.shaderc_compile_options_set_optimization_level(options, Shaderc.shaderc_optimization_level_performance);
      long result = Shaderc.shaderc_compile_into_spv(compiler, source, kind, "titanium", "main", options);
      try (MemoryStack stack = MemoryStack.stackPush()) {
         if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
            throw new IllegalStateException(Shaderc.shaderc_result_get_error_message(result));
         }
         LongBuffer pointer = stack.callocLong(1);
         VkShaderModuleCreateInfo info = VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(Shaderc.shaderc_result_get_bytes(result));
         VulkanUtils.crashIfFailure(device, VK10.vkCreateShaderModule(device.vkDevice(), info, null, pointer), "Couldn't create section test shader");
         return pointer.get(0);
      } finally {
         Shaderc.shaderc_result_release(result);
         Shaderc.shaderc_compile_options_release(options);
         Shaderc.shaderc_compiler_release(compiler);
      }
   }

   public static void destroy(VkDevice device) {
      if (pipeline != 0L) {
         VK10.vkDestroyPipeline(device, pipeline, null);
         pipeline = 0L;
      }
      if (pipelineLayout != 0L) {
         VK10.vkDestroyPipelineLayout(device, pipelineLayout, null);
         pipelineLayout = 0L;
      }
      if (setLayout != 0L) {
         VK10.vkDestroyDescriptorSetLayout(device, setLayout, null);
         setLayout = 0L;
      }
   }
}
