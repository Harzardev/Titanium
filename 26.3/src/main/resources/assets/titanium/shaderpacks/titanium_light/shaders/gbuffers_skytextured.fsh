#version 120
#include "/lib/light.glsl"
uniform sampler2D texture;
varying vec4 color;
varying vec2 texcoord;

void main() {
    vec4 surface = texture2D(texture, texcoord) * color;
    float strength = mix(0.55, 5.0, dayAmount());
    gl_FragData[0] = vec4(toLinear(surface.rgb) * strength * (openSky() ? 1.0 : 0.1), surface.a);
}
