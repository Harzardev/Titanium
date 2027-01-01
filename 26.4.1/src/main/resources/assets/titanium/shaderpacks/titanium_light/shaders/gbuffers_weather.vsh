#version 120
varying vec4 color;
varying vec2 texcoord;
varying vec2 lmcoord;
varying vec3 viewPosition;

void main() {
    gl_Position = ftransform();
    viewPosition = (gl_ModelViewMatrix * gl_Vertex).xyz;
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmcoord = clamp((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy * 1.0667 - 0.0333, 0.0, 1.0);
    color = gl_Color;
}
