package dev.titanium.shaders;

import dev.titanium.far.FarTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class FrameValues {
   private static final double FARTHEST_SHIFT = 30000.0;
   private static final float SHADOW_NEAR = 0.05F;
   private static final float SHADOW_FAR = 256.0F;
   private static final double COUNTER_LIMIT = 3600.0;
   private static final int FRAME_LIMIT = 720720;
   private static final float TICKS = 20.0F;
   private static final double SLOW_FRAME = 0.034;
   private static final double FARTHEST_REUSE = 4.0;
   private final ShaderPack pack;
   private final PackUniforms uniforms;
   private final BlockIds ids;
   private final Matrix4f previousView = new Matrix4f();
   private final Matrix4f previousProjection = new Matrix4f();
   public final Matrix4f view = new Matrix4f();
   public final Matrix4f projection = new Matrix4f();
   public final Matrix4f shadowView = new Matrix4f();
   public final Matrix4f shadowProjection = new Matrix4f();
   private final Matrix4f shadowBase = new Matrix4f();
   private Vec3 shadowOrigin;
   private boolean shadowFresh;
   private Vec3 shift = Vec3.ZERO;
   private Vec3 previousPosition;
   private long lastFrame;
   private double counter;
   private int frame;
   private double wetness = -1.0;
   private double blockBrightness;
   private double skyBrightness;

   public FrameValues(ShaderPack pack, BlockIds ids) {
      this.pack = pack;
      this.uniforms = pack.uniforms;
      this.ids = ids;
   }

   public void update(LevelRenderState state, OptionsRenderState options, Matrix4fc rawProjection, int width, int height) {
      Minecraft minecraft = Minecraft.getInstance();
      ClientLevel level = minecraft.level;
      LocalPlayer player = minecraft.player;
      CameraRenderState camera = state.cameraRenderState;
      float partial = state.worldPartialTicks;
      long now = System.nanoTime();
      double seconds = this.lastFrame == 0L ? 0.016 : Math.min(1.0, (now - this.lastFrame) * 1.0E-9);
      this.lastFrame = now;
      this.counter = (this.counter + seconds) % COUNTER_LIMIT;
      this.frame = (this.frame + 1) % FRAME_LIMIT;
      PackUniforms u = this.uniforms;
      u.set("frameTime", seconds);
      u.set("frameTimeCounter", this.counter);
      u.set("frameCounter", this.frame);
      u.set("viewWidth", width);
      u.set("viewHeight", height);
      u.set("titanium_ViewSize", width, height);
      u.set("aspectRatio", (double) width / height);
      u.set("near", 0.05);
      u.set("far", Math.max(options.renderDistance, FarTerrain.reach()) * 16.0);
      u.set("pi", Math.PI);
      this.camera(camera, rawProjection);
      this.sky(state, camera, seconds);
      long time = level.getOverworldClockTime();
      u.set("worldTime", Math.floorMod(time, 24000L));
      u.set("worldDay", Math.floorDiv(time, 24000L));
      u.set("moonPhase", state.skyRenderState.moonPhase.ordinal());
      double rain = level.getRainLevel(partial);
      u.set("rainStrength", rain);
      u.set("thunderStrength", level.getThunderLevel(partial));
      double halfLife = rain > this.wetness ? this.pack.number("wetnessHalflife", 600.0) : this.pack.number("drynessHalflife", 200.0);
      this.wetness = this.wetness < 0.0 ? rain : approach(this.wetness, rain, seconds, halfLife);
      u.set("wetness", this.wetness);
      DimensionType dimension = level.dimensionType();
      u.set("hasSkylight", dimension.hasSkyLight());
      u.set("hasCeiling", dimension.hasCeiling());
      u.set("ambientLight", dimension.ambientLight());
      u.set("bedrockLevel", dimension.minY());
      u.set("heightLimit", dimension.height());
      u.set("logicalHeightLimit", dimension.logicalHeight());
      u.set("cloudHeight", state.cloudHeight);
      u.set("cloudTime", (state.gameTime + partial) * 0.03);
      BlockPos eye = BlockPos.containing(camera.pos);
      double block = level.getBrightness(LightLayer.BLOCK, eye) * 16.0, sky = level.getBrightness(LightLayer.SKY, eye) * 16.0;
      double eyeHalfLife = this.pack.number("eyeBrightnessHalflife", 10.0);
      this.blockBrightness = approach(this.blockBrightness, block, seconds, eyeHalfLife);
      this.skyBrightness = approach(this.skyBrightness, sky, seconds, eyeHalfLife);
      u.set("eyeBrightness", block, sky);
      u.set("eyeBrightnessSmooth", this.blockBrightness, this.skyBrightness);
      u.set("eyeAltitude", camera.pos.y);
      Holder<Biome> biome = level.getBiome(eye);
      u.set("biome", Biomes.id(level, biome));
      u.set("biome_category", Biomes.category(biome));
      u.set("biome_precipitation", biome.value().getPrecipitationAt(eye, level.getSeaLevel()).ordinal());
      u.set("temperature", biome.value().getBaseTemperature());
      u.set("screenBrightness", minecraft.options.gamma().get());
      u.set("hideGUI", minecraft.gameRenderer.gameRenderState().guiRenderState.isHudHidden);
      u.set("titanium_CenterFade", 1.0 - Math.pow(0.5, seconds * 10.0 / Math.max(0.01, this.pack.number("centerDepthHalflife", 1.0))));
      if (player != null) {
         this.player(player, partial, camera);
      }
      u.evaluate();
      this.previousView.set(this.view);
      this.previousProjection.set(this.projection);
      this.previousPosition = camera.pos;
   }

   private static double approach(double from, double to, double seconds, double halfLife) {
      return halfLife <= 0.0 ? to : to + (from - to) * Math.pow(0.5, seconds * 10.0 / halfLife);
   }

   private void camera(CameraRenderState camera, Matrix4fc rawProjection) {
      PackUniforms u = this.uniforms;
      this.view.set(camera.viewRotationMatrix);
      convert(rawProjection, this.projection);
      boolean first = this.previousPosition == null;
      if (first || Math.abs(camera.pos.x - this.shift.x) > FARTHEST_SHIFT || Math.abs(camera.pos.z - this.shift.z) > FARTHEST_SHIFT) {
         this.shift = new Vec3(Math.floor(camera.pos.x / FARTHEST_SHIFT) * FARTHEST_SHIFT, 0.0, Math.floor(camera.pos.z / FARTHEST_SHIFT) * FARTHEST_SHIFT);
      }
      Vec3 position = camera.pos.subtract(this.shift);
      Vec3 previous = first ? position : this.previousPosition.subtract(this.shift);
      u.set("gbufferModelView", this.view);
      u.set("titanium_CameraModelView", this.view);
      Matrix4f inverse = new Matrix4f(this.view).invert();
      u.set("gbufferModelViewInverse", inverse);
      u.set("titanium_CameraModelViewInverse", inverse);
      u.set("gbufferProjection", this.projection);
      u.set("gbufferProjectionInverse", new Matrix4f(this.projection).invert());
      u.set("gbufferPreviousModelView", first ? this.view : this.previousView);
      u.set("gbufferPreviousProjection", first ? this.projection : this.previousProjection);
      u.set("cameraPosition", position.x, position.y, position.z);
      u.set("previousCameraPosition", previous.x, previous.y, previous.z);
      u.set("eyePosition", position.x, position.y, position.z);
      u.set("cameraPositionInt", Math.floor(position.x), Math.floor(position.y), Math.floor(position.z));
      u.set("cameraPositionFract", Mth.frac(position.x), Mth.frac(position.y), Mth.frac(position.z));
      u.set("previousCameraPositionInt", Math.floor(previous.x), Math.floor(previous.y), Math.floor(previous.z));
      u.set("previousCameraPositionFract", Mth.frac(previous.x), Mth.frac(previous.y), Mth.frac(previous.z));
   }

   public void projection(Matrix4fc raw, Matrix4fc converted, boolean hand) {
      float forward = raw.m22() / raw.m23(), offset = raw.m32() - forward * raw.m33();
      float slope = converted.m22() / converted.m23(), base = converted.m32() - slope * converted.m33();
      float scale = hand ? 0.125F : 1.0F;
      this.uniforms.set("titanium_DepthFix", scale * base / (2.0F * offset), (scale * slope + 1.0F) * 0.5F - scale * base * forward / (2.0F * offset));
      this.uniforms.set("titanium_GlProjection", converted);
   }

   public static Matrix4f convert(Matrix4fc raw, Matrix4f target) {
      float forward = raw.m22() / raw.m23(), offset = raw.m32() - forward * raw.m33();
      float far = forward == 0.0F ? 65536.0F : -offset / forward;
      float near = offset * far / (far + offset);
      float slope = (far + near) / (far - near), base = -2.0F * far * near / (far - near);
      return target.set(raw).m02(slope * raw.m03()).m12(slope * raw.m13()).m22(slope * raw.m23()).m32(slope * raw.m33() + base);
   }

   private void sky(LevelRenderState state, CameraRenderState camera, double seconds) {
      PackUniforms u = this.uniforms;
      float turn = Mth.frac(state.skyRenderState.sunAngle / Mth.TWO_PI);
      float sunAngle = turn < 0.75F ? turn + 0.25F : turn - 0.75F;
      boolean day = sunAngle <= 0.5F;
      float shadowAngle = day ? sunAngle : sunAngle - 0.5F;
      u.set("sunAngle", sunAngle);
      u.set("shadowAngle", shadowAngle);
      float tilt = (float) Math.toRadians(this.pack.number("sunPathRotation", 0.0));
      Matrix4f sky = new Matrix4f(this.view).rotateY(-Mth.HALF_PI).rotateZ(tilt).rotateX(turn * Mth.TWO_PI);
      Vector4f sun = sky.transform(new Vector4f(0.0F, 100.0F, 0.0F, 0.0F)), moon = sky.transform(new Vector4f(0.0F, -100.0F, 0.0F, 0.0F));
      Vector4f light = day ? sun : moon, up = this.view.transform(new Vector4f(0.0F, 100.0F, 0.0F, 0.0F));
      u.set("sunPosition", sun.x, sun.y, sun.z);
      u.set("moonPosition", moon.x, moon.y, moon.z);
      u.set("shadowLightPosition", light.x, light.y, light.z);
      u.set("upPosition", up.x, up.y, up.z);
      SkyRenderState flash = state.skyRenderState;
      Vector4f towards = new Matrix4f(this.view).rotateY((float) Math.toRadians(180.0F - flash.endFlashYAngle)).rotateX((float) Math.toRadians(-90.0F - flash.endFlashXAngle))
         .transform(new Vector4f(0.0F, 100.0F, 0.0F, 0.0F));
      u.set("endFlashPosition", towards.x, towards.y, towards.z);
      u.set("endFlashIntensity", flash.endFlashIntensity);
      Vector4f fog = camera.fogData.color;
      u.set("fogColor", fog.x, fog.y, fog.z);
      u.set("titanium_FogColor", fog.x, fog.y, fog.z);
      if (state.skyRenderState.skyColor != null) {
         u.set("skyColor", state.skyRenderState.skyColor.x(), state.skyRenderState.skyColor.y(), state.skyRenderState.skyColor.z());
      }
      float start = Math.min(camera.fogData.environmentalStart, camera.fogData.renderDistanceStart);
      float end = Math.min(camera.fogData.environmentalEnd, camera.fogData.renderDistanceEnd);
      u.set("fogStart", start);
      u.set("fogEnd", end);
      u.set("fogMode", 9729.0);
      u.set("titanium_FogRange", start, end, 0.0, Minecraft.getInstance().options.glintStrength().get());
      u.set("isEyeInWater", switch (camera.fogType) {
         case WATER -> 1.0;
         case LAVA -> 2.0;
         case POWDER_SNOW -> 3.0;
         default -> 0.0;
      });
      this.shadow(camera.pos, shadowAngle, tilt, seconds);
   }

   private void shadow(Vec3 position, float shadowAngle, float tilt, double seconds) {
      this.shadowFresh = !this.shadowFresh || this.shadowOrigin == null || seconds > SLOW_FRAME || this.shadowOrigin.distanceToSqr(position) > FARTHEST_REUSE;
      if (this.shadowFresh) {
         this.shadowOrigin = position;
         this.light(position, shadowAngle, tilt);
         this.shadowBase.set(this.shadowView);
      } else {
         Vec3 moved = position.subtract(this.shadowOrigin);
         this.shadowBase.translate((float) moved.x, (float) moved.y, (float) moved.z, this.shadowView);
      }
      this.uniforms.set("shadowModelView", this.shadowView);
      this.uniforms.set("titanium_ShadowModelView", this.shadowView);
      this.uniforms.set("shadowModelViewInverse", new Matrix4f(this.shadowView).invert());
      this.uniforms.set("shadowProjection", this.shadowProjection);
      this.uniforms.set("shadowProjectionInverse", new Matrix4f(this.shadowProjection).invert());
   }

   public boolean isShadowFresh() {
      return this.shadowFresh;
   }

   private void light(Vec3 position, float shadowAngle, float tilt) {
      float turn = shadowAngle < 0.25F ? shadowAngle + 0.75F : shadowAngle - 0.25F;
      this.shadowView.identity().translate(0.0F, 0.0F, -100.0F).rotateX(Mth.HALF_PI).rotateZ(turn * -Mth.TWO_PI).rotateX(tilt);
      float interval = (float) this.pack.number("shadowIntervalSize", 2.0);
      if (interval > 0.0F) {
         float half = interval * 0.5F;
         this.shadowView.translate((float) (position.x % interval) - half, (float) (position.y % interval) - half, (float) (position.z % interval) - half);
      }
      float reach = this.shadowDistance();
      this.shadowProjection.identity().m00(1.0F / reach).m11(1.0F / reach).m22(2.0F / (SHADOW_NEAR - SHADOW_FAR)).m32(-(SHADOW_FAR + SHADOW_NEAR) / (SHADOW_FAR - SHADOW_NEAR));
   }

   public float shadowDistance() {
      return (float) this.pack.number("shadowDistance", 160.0);
   }

   private void player(LocalPlayer player, float partial, CameraRenderState camera) {
      PackUniforms u = this.uniforms;
      u.set("nightVision", player.hasEffect(MobEffects.NIGHT_VISION) ? GameRenderer.nightVisionScale(player, partial) : 0.0);
      u.set("blindness", player.getEffectBlendFactor(MobEffects.BLINDNESS, partial));
      u.set("darknessFactor", player.getEffectBlendFactor(MobEffects.DARKNESS, partial));
      u.set("heldItemId", this.ids.item(player.getMainHandItem()));
      u.set("heldItemId2", this.ids.item(player.getOffhandItem()));
      u.set("heldBlockLightValue", BlockIds.light(player.getMainHandItem()));
      u.set("heldBlockLightValue2", BlockIds.light(player.getOffhandItem()));
      u.set("currentPlayerHealth", player.getHealth() / player.getMaxHealth());
      u.set("maxPlayerHealth", player.getMaxHealth());
      u.set("currentPlayerHunger", player.getFoodData().getFoodLevel() / TICKS);
      u.set("maxPlayerHunger", TICKS);
      u.set("currentPlayerArmor", player.getArmorValue() / 50.0);
      u.set("maxPlayerArmor", 50.0);
      u.set("currentPlayerAir", (double) player.getAirSupply() / player.getMaxAirSupply());
      u.set("maxPlayerAir", player.getMaxAirSupply());
      Vector3f look = player.getViewVector(partial).toVector3f();
      u.set("playerLookVector", look.x, look.y, look.z);
      Vec3 eyes = player.getEyePosition(partial), away = camera.pos.subtract(eyes);
      u.set("relativeEyePosition", away.x, away.y, away.z);
      u.set("firstPersonCamera", camera.isFirstPerson);
      u.set("isSpectator", player.isSpectator());
      u.set("is_sneaking", player.isCrouching());
      u.set("is_sprinting", player.isSprinting());
      u.set("is_hurt", player.hurtTime > 0);
      u.set("is_invisible", player.isInvisible());
      u.set("is_burning", player.isOnFire());
      u.set("is_on_ground", player.onGround());
      u.set("entityId", 0.0);
      u.set("blockEntityId", 0.0);
   }
}
