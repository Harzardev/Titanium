#version 120
#include "/lib/light.glsl"
uniform sampler2D texture;
varying vec4 color;
varying vec2 texcoord;
varying vec3 viewPosition;

void main() {
    vec4 surface = texture2D(texture, texcoord) * color;
    gl_FragData[0] = vec4(applyFog(toLinear(surface.rgb) * 1.8, viewPosition), surface.a);
}
