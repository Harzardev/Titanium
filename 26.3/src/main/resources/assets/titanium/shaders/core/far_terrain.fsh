#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec3 position;
layout(location = 1) flat in vec3 color;
layout(location = 2) flat in vec3 inward;

layout(location = 0) out vec4 fragColor;

void main() {
    float spherical = fog_spherical_distance(position);
    vec3 cell = floor((position - CameraOffset - inward) * 2.0) + vec3((CameraBlockPos & 1023) * 2);
    float grain = fract(52.9829189 * fract(dot(cell, vec3(0.06711056, 0.00583715, 0.03237418))));
    float strength = 0.10 * clamp(1.25 - spherical / 420.0, 0.0, 1.0);
    vec4 shaded = vec4(color * (1.0 + (grain - 0.5) * strength), 1.0);
    fragColor = apply_fog(shaded, spherical, fog_cylindrical_distance(position), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
