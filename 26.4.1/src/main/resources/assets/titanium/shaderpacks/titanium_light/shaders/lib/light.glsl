#include "/lib/settings.glsl"

uniform mat4 gbufferModelView;
uniform mat4 gbufferModelViewInverse;
uniform vec3 shadowLightPosition;
uniform vec3 sunPosition;
uniform vec3 upPosition;
uniform vec3 fogColor;
uniform vec3 skyColor;
uniform vec3 cameraPosition;
uniform float rainStrength;
uniform float nightVision;
uniform float blindness;
uniform float darknessFactor;
uniform float screenBrightness;
uniform float far;
uniform float frameTimeCounter;
uniform float fogStart;
uniform float fogEnd;
uniform int isEyeInWater;
uniform int biome_category;
uniform bool hasSkylight;

const vec3 TORCH = vec3(1.70, 0.86, 0.38);

bool openSky() {
    return hasSkylight && biome_category != 8;
}

float sunHeight() {
    return dot(normalize(sunPosition), normalize(upPosition));
}

float dayAmount() {
    return smoothstep(-0.12, 0.16, sunHeight());
}

float duskAmount() {
    float height = sunHeight();
    return smoothstep(-0.20, 0.04, height) * (1.0 - smoothstep(0.04, 0.42, height));
}

vec3 toLinear(vec3 color) {
    return color * color * (0.75 * color + 0.25);
}

vec3 directLight() {
    vec3 noon = vec3(2.30, 2.12, 1.86);
    vec3 dusk = mix(vec3(1.90, 1.50, 1.20), vec3(2.30, 1.02, 0.42), clamp(WARMTH, 0.0, 1.5) * 0.66);
    vec3 day = mix(noon, dusk, duskAmount());
    vec3 night = vec3(0.150, 0.210, 0.340) * NIGHT_LIGHT;
    float strength = smoothstep(0.01, 0.14, abs(sunHeight()));
    return mix(night, day * SUN_LIGHT, dayAmount()) * strength * (1.0 - 0.85 * rainStrength);
}

vec3 skyLight() {
    vec3 day = mix(vec3(0.62, 0.76, 1.00), vec3(0.70, 0.60, 0.66), duskAmount());
    day = mix(day, vec3(0.62, 0.67, 0.74), rainStrength);
    vec3 night = vec3(0.075, 0.100, 0.165) * NIGHT_LIGHT;
    return mix(night, day, dayAmount()) * SHADE_LIGHT;
}

vec3 skyGradient(vec3 direction) {
    vec3 up = normalize(upPosition);
    float height = dot(direction, up);
    float day = dayAmount();
    vec3 zenith = mix(vec3(0.0060, 0.0095, 0.0220), toLinear(skyColor) * 0.95, day);
    vec3 horizon = mix(vec3(0.0170, 0.0250, 0.0470), vec3(0.50, 0.66, 0.88), day);
    float toSun = max(0.0, dot(direction, normalize(sunPosition)));
    vec3 glow = mix(vec3(0.90, 0.62, 0.44), vec3(1.55, 0.52, 0.16), clamp(WARMTH, 0.0, 1.0));
    horizon = mix(horizon, glow, duskAmount() * (0.25 + 0.75 * toSun * toSun));
    vec3 rain = vec3(0.23, 0.26, 0.30) * (0.06 + 0.94 * day);
    zenith = mix(zenith, rain * 0.8, rainStrength);
    horizon = mix(horizon, rain, rainStrength);
    float blend = exp(-max(0.0, height) * 4.2);
    vec3 color = mix(zenith, horizon, blend);
    float halo = pow(toSun, 24.0) * 0.22 + pow(toSun, 220.0) * 0.55;
    return color + directLight() * halo * (1.0 - rainStrength) * step(0.0, sunHeight() + 0.2);
}

vec3 fogTint(vec3 direction) {
    if (isEyeInWater == 1) {
        return vec3(0.010, 0.055, 0.090) * (0.25 + 0.75 * dayAmount());
    }
    if (isEyeInWater > 1 || !openSky()) {
        return toLinear(fogColor);
    }
    return skyGradient(direction);
}

vec3 applyFog(vec3 color, vec3 view) {
    float distance = length(view);
    float amount;
    if (isEyeInWater == 1) {
        amount = 1.0 - exp(-distance * 0.045 * UNDERWATER_FOG);
    } else if (isEyeInWater > 1 || blindness + darknessFactor > 0.0) {
        amount = smoothstep(fogStart, fogEnd, distance);
    } else {
        float range = distance / far;
        amount = 1.0 - exp(-range * range * range * 2.6 * FOG_AMOUNT * (1.0 + 3.0 * rainStrength));
        amount = max(amount, smoothstep(0.86, 1.0, range));
    }
    return amount <= 0.0 ? color : mix(color, fogTint(view / max(distance, 0.001)), amount);
}

vec3 indoorLight(vec2 lightmap) {
    float torch = lightmap.x * lightmap.x;
    torch = torch * (0.55 + 0.45 * torch) * 1.35;
    vec3 cave = vec3(0.022, 0.024, 0.030) * (1.0 + 2.5 * screenBrightness) + vec3(0.42) * nightVision;
    vec3 floorLight = openSky() ? cave : cave + vec3(0.30, 0.27, 0.26);
    return mix(vec3(0.98), TORCH, TORCH_WARMTH) * torch * TORCH_LIGHT + floorLight;
}
