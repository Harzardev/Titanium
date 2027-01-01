#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:terrainglobals.glsl>

layout(location = 0) in vec3 TileOffset;

uniform sampler2D Sampler2;
uniform usamplerBuffer FarQuads;

layout(location = 0) out vec3 position;
layout(location = 1) flat out vec3 color;
layout(location = 2) flat out vec3 inward;

void main() {
    uvec4 quad = texelFetch(FarQuads, gl_VertexIndex >> 2);
    int corner = gl_VertexIndex & 3;
    int face = int(quad.x >> 29);
    int far = corner >> 1;
    int raised = 1 - (((corner + 1) >> 1) & 1);
    vec3 local = vec3(float(quad.x & 255u), float((quad.x >> 16) & 8191u), float((quad.x >> 8) & 255u));
    float width = float((quad.y & 127u) + 1u);
    float height = float((quad.y >> 7) & 8191u);
    uint kind = (quad.y >> 24) & 7u;
    vec3 normal;
    float shade;
    if (face == 2 || face == 5) {
        local.x += far == 1 ? width : 0.0;
        local.z += (face == 2) == (raised == 0) ? height : 0.0;
        normal = vec3(0.0, face == 2 ? 1.0 : -1.0, 0.0);
        shade = face == 2 ? 1.0 : 0.5;
    } else if (face == 1 || face == 3) {
        local.x += (face == 3) == (far == 1) ? width : 0.0;
        local.y += raised == 1 ? height : 0.0;
        normal = vec3(0.0, 0.0, face == 3 ? 1.0 : -1.0);
        shade = 0.8;
    } else {
        local.z += (face == 0) == (far == 1) ? width : 0.0;
        local.y += raised == 1 ? height : 0.0;
        normal = vec3(face == 4 ? 1.0 : -1.0, 0.0, 0.0);
        shade = 0.6;
    }
    local.y -= kind == 3u ? 0.2 : 0.08;
    position = (local + TileOffset) * 1.0005;
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    vec3 tint = vec3(uvec3(quad.z >> 16, quad.z >> 8, quad.z) & 255u) / 255.0;
    float glow = float((quad.y >> 20) & 15u) + 0.5;
    vec3 light = texture(Sampler2, vec2(glow, 15.5 - float((quad.y >> 27) & 15u)) / 16.0).rgb;
    if (kind == 3u && face == 2) {
        vec3 ground = vec3(uvec3(quad.w >> 16, quad.w >> 8, quad.w) & 255u) / 255.0;
        color = mix(ground * light, tint * texture(Sampler2, vec2(glow, 15.5) / 16.0).rgb, float(quad.z >> 24) / 255.0);
    } else {
        color = tint * light * (kind == 7u ? 1.0 : shade) * (kind == 2u ? 0.86 : 1.0);
    }
    inward = normal * 0.25;
}
