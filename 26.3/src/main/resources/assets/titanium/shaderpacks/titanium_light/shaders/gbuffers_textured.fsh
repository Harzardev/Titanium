#version 120
#include "/lib/light.glsl"
uniform sampler2D texture;
varying vec4 color;
varying vec2 texcoord;
varying vec2 lmcoord;
varying vec3 viewPosition;

void main() {
    vec4 surface = texture2D(texture, texcoord) * color;
    vec3 light = skyLight() * lmcoord.y * lmcoord.y + directLight() * 0.45 * smoothstep(0.55, 0.95, lmcoord.y) + indoorLight(lmcoord);
    gl_FragData[0] = vec4(applyFog(toLinear(surface.rgb) * light, viewPosition), surface.a);
}
