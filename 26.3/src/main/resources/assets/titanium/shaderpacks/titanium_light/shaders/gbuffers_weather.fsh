#version 120
#include "/lib/light.glsl"
uniform sampler2D texture;
varying vec4 color;
varying vec2 texcoord;
varying vec2 lmcoord;
varying vec3 viewPosition;

void main() {
    vec4 surface = texture2D(texture, texcoord) * color;
    vec3 light = skyLight() + indoorLight(lmcoord);
    gl_FragData[0] = vec4(toLinear(surface.rgb) * light, surface.a * 0.6);
}
