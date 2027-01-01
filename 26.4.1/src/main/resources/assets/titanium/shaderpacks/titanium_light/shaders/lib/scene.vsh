#include "/lib/light.glsl"
#include "/lib/shadow.glsl"
#ifdef WATER_SURFACE
#include "/lib/water.glsl"
#endif

attribute vec4 mc_Entity;
attribute vec4 mc_midTexCoord;

uniform mat4 shadowModelView;
uniform mat4 shadowProjection;

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 color;
varying vec3 viewPosition;
varying vec3 normal;
varying vec4 shadowPosition;
varying float material;

vec3 wave(vec3 world, float strength) {
    float time = frameTimeCounter * 1.7;
    float a = sin(time + world.x * 0.9 + world.z * 0.7);
    float b = cos(time * 1.31 + world.x * 0.5 - world.z * 1.1);
    return vec3(a, 0.25 * a * b, b) * strength;
}

void main() {
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmcoord = clamp((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy * 1.0667 - 0.0333, 0.0, 1.0);
    color = gl_Color;
    normal = normalize(gl_NormalMatrix * gl_Normal);
    material = mc_Entity.x;
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
#ifdef WAVING_PLANTS
    bool top = gl_MultiTexCoord0.t < mc_midTexCoord.t;
    if (mc_Entity.x == 10031.0 && top || mc_Entity.x == 10018.0) {
        vec3 scene = mat3(gbufferModelViewInverse) * view.xyz;
        scene += wave(scene + cameraPosition, (mc_Entity.x == 10018.0 ? 0.035 : 0.075) * PLANT_SWAY * lmcoord.y);
        view.xyz = mat3(gbufferModelView) * scene;
    }
#endif
#ifdef WATER_SURFACE
#ifdef WATER_WAVES
    if (mc_Entity.x == 10008.0) {
        vec3 scene = mat3(gbufferModelViewInverse) * view.xyz;
        vec3 world = scene + cameraPosition;
        float near = 1.0 - smoothstep(24.0, 56.0, length(scene));
        if (near > 0.0 && fract(world.y + 0.02) > 0.1) {
            scene.y += (swell(world.xz) - 0.02 * WAVE_HEIGHT) * near;
            view.xyz = mat3(gbufferModelView) * scene;
        }
    }
#endif
#endif
    viewPosition = view.xyz;
    gl_Position = gl_ProjectionMatrix * view;
#ifdef SHADOWS
    vec3 light = normalize(shadowLightPosition);
    float facing = max(0.0, dot(normal, light));
    vec3 player = mat3(gbufferModelViewInverse) * (view.xyz + normal * (0.05 + 0.09 * (1.0 - facing)));
    shadowPosition = shadowProjection * (shadowModelView * vec4(player, 1.0));
#else
    shadowPosition = vec4(0.0);
#endif
}
