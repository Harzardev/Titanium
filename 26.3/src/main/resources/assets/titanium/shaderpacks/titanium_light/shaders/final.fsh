#version 120
#include "/lib/settings.glsl"

/*
const int colortex0Format = R11F_G11F_B10F;
const bool colortex0Clear = false;
*/

uniform sampler2D colortex0;
#ifdef GOD_RAYS
uniform sampler2D depthtex0;
uniform mat4 gbufferProjection;
uniform vec3 shadowLightPosition;
uniform float sunAngle;
#endif
uniform float rainStrength;

varying vec2 texcoord;

vec3 tonemap(vec3 color) {
    color *= 0.92 * BRIGHTNESS;
    color = color * (2.51 * color + 0.03) / (color * (2.43 * color + 0.59) + 0.14);
    return clamp(color, 0.0, 1.0);
}

void main() {
    vec3 color = texture2D(colortex0, texcoord).rgb;
#ifdef GOD_RAYS
    vec4 light = gbufferProjection * vec4(shadowLightPosition, 1.0);
    if (light.w > 0.0) {
        vec2 source = light.xy / light.w * 0.5 + 0.5;
        vec2 stride = (source - texcoord) / 14.0;
        float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        float open = 0.0;
        for (int i = 0; i < 12; i++) {
            open += step(1.0, texture2D(depthtex0, texcoord + stride * (float(i) + noise)).r);
        }
        float near = max(0.0, 1.0 - length(source - texcoord) * 1.1);
        color += vec3(1.0, 0.82, 0.58) * open / 12.0 * near * near * 0.38 * GOD_RAY_STRENGTH * (1.0 - rainStrength) * step(sunAngle, 0.5);
    }
#endif
    color = pow(tonemap(color), vec3(0.4545));
    color = clamp((color - 0.5) * CONTRAST + 0.5, 0.0, 1.0);
    float gray = dot(color, vec3(0.299, 0.587, 0.114));
    color = clamp(mix(vec3(gray), color, SATURATION), 0.0, 1.0);
    vec2 corner = texcoord - 0.5;
    color *= 1.0 - VIGNETTE * smoothstep(0.10, 0.62, dot(corner, corner) * 1.6);
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    gl_FragColor = vec4(color + (noise - 0.5) / 255.0, 1.0);
}
