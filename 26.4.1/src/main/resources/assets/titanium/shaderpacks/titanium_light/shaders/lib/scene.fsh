#include "/lib/light.glsl"
#include "/lib/shadow.glsl"

uniform sampler2D texture;
uniform sampler2DShadow shadowtex0;
uniform vec4 entityColor;

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 color;
varying vec3 viewPosition;
varying vec3 normal;
varying vec4 shadowPosition;
varying float material;

float shadowAmount() {
    vec3 position = shadowPosition.xyz;
    float edge = max(abs(position.x), abs(position.y));
    float open = smoothstep(0.55, 0.95, lmcoord.y);
    if (edge >= 1.0) {
        return open;
    }
    position = distortShadow(position) * 0.5 + 0.5;
    position.z -= 0.00035;
    float result;
#ifdef SOFT_SHADOWS
    vec2 texel = vec2(0.9 / float(shadowMapResolution));
    result = shadow2D(shadowtex0, position + vec3(texel.x * 0.5, texel.y, 0.0)).x;
    result += shadow2D(shadowtex0, position + vec3(-texel.x, texel.y * 0.5, 0.0)).x;
    result += shadow2D(shadowtex0, position + vec3(texel.x, -texel.y * 0.5, 0.0)).x;
    result += shadow2D(shadowtex0, position + vec3(-texel.x * 0.5, -texel.y, 0.0)).x;
    result *= 0.25;
#else
    result = shadow2D(shadowtex0, position).x;
#endif
    return mix(result, open, smoothstep(0.85, 1.0, edge));
}

vec3 lightSurface(vec3 albedo, float facing) {
    vec3 light = skyLight() * lmcoord.y * lmcoord.y + indoorLight(lmcoord);
    if (hasSkylight && facing > 0.0 && lmcoord.y > 0.02) {
#ifdef SHADOWS
        light += directLight() * facing * shadowAmount();
#else
        light += directLight() * facing * smoothstep(0.55, 0.95, lmcoord.y);
#endif
    }
    return albedo * light;
}

float facingLight() {
    vec3 up = normalize(upPosition);
    float direct = dot(normal, normalize(shadowLightPosition));
    return abs(material - 10031.0) < 0.5 ? 0.65 : abs(material - 10018.0) < 0.5 ? 0.42 + 0.48 * max(0.0, direct) : max(0.0, direct);
}
