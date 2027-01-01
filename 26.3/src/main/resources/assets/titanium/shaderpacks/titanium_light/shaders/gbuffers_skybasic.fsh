#version 120
#include "/lib/light.glsl"
uniform int renderStage;
varying vec4 color;
varying vec3 viewPosition;

void main() {
    if (renderStage == MC_RENDER_STAGE_STARS) {
        gl_FragData[0] = vec4(color.rgb * color.a * 0.35 * STAR_LIGHT, color.a);
        return;
    }
    if (renderStage == MC_RENDER_STAGE_SUNSET) {
        discard;
    }
    vec3 direction = normalize(viewPosition);
    gl_FragData[0] = vec4(isEyeInWater == 0 && openSky() ? skyGradient(direction) : fogTint(direction), 1.0);
}
