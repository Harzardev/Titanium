#version 120
#include "/lib/settings.glsl"
#include "/lib/shadow.glsl"

varying vec2 texcoord;

void main() {
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    gl_Position = ftransform();
    gl_Position.xyz = distortShadow(gl_Position.xyz);
}
