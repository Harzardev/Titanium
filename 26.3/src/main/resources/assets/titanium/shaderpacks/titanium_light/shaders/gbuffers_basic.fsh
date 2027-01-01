#version 120
#include "/lib/light.glsl"
varying vec4 color;
varying vec2 lmcoord;
varying vec3 viewPosition;

void main() {
    gl_FragData[0] = vec4(applyFog(toLinear(color.rgb), viewPosition), color.a);
}
