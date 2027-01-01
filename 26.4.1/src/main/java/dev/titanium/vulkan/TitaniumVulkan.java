package dev.titanium.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.backend.vulkan.init.VulkanFeature;
import java.util.Set;

public final class TitaniumVulkan {
   public static final String PUSH_DESCRIPTOR_EXTENSION = "VK_KHR_push_descriptor";
   public static final int MAX_PUSH_DESCRIPTORS = 32;
   public static final FeatureSet PUSH_DESCRIPTOR_FEATURESET = new FeatureSet("Titanium Push Descriptors", Set.of(PUSH_DESCRIPTOR_EXTENSION), Set.of());
   public static final FeatureSet SECTION_TEST_FEATURESET = new FeatureSet(
      "Titanium Section Tests", Set.of(), Set.of(new VulkanFeature(VulkanFeatureSets.VK10_FEATURES_STRUCT, "fragmentStoresAndAtomics"))
   );
   public static final FeatureSet SHADER_PACK_FEATURESET = new FeatureSet(
      "Titanium Shader Packs", Set.of(), Set.of(new VulkanFeature(VulkanFeatureSets.VK10_FEATURES_STRUCT, "independentBlend"))
   );
   private static volatile boolean pushDescriptors;
   private static volatile boolean sectionTests;
   private static volatile boolean shaderPacks;
   private static long barriersRequested;
   private static long barriersEmitted;

   private TitaniumVulkan() {
   }

   public static boolean pushDescriptors() {
      return pushDescriptors;
   }

   public static boolean sectionTests() {
      return sectionTests;
   }

   public static boolean shaderPacks() {
      return shaderPacks;
   }

   public static void setShaderPacks(boolean enabled) {
      shaderPacks = enabled;
   }

   public static void setSectionTests(boolean enabled) {
      sectionTests = enabled;
   }

   public static void setPushDescriptors(boolean enabled) {
      pushDescriptors = enabled;
   }

   public static void countRequested() {
      barriersRequested++;
   }

   public static void countEmitted() {
      barriersEmitted++;
   }

   public static long barriersRequested() {
      return barriersRequested;
   }

   public static long barriersEmitted() {
      return barriersEmitted;
   }
}
