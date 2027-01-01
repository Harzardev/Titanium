#version 120
#include "/lib/light.glsl"
varying vec4 color;
varying vec3 viewPosition;

void main() {
    vec3 light = skyLight() * 0.85 + directLight() * (0.18 + 0.27 * color.r);
    vec3 direction = normalize(viewPosition);
    float range = length(viewPosition) / (far * 4.0);
    vec3 result = mix(color.rgb * light, skyGradient(direction), clamp(range * range, 0.0, 1.0));
    gl_FragData[0] = vec4(result, color.a * (1.0 - smoothstep(0.75, 1.0, range)));
}
