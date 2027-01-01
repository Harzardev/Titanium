#version 120
#include "/lib/scene.fsh"
#include "/lib/water.glsl"

#if defined(WATER_BENDING) || defined(TERRAIN_REFLECTIONS)
uniform sampler2D colortex0;
#endif
uniform sampler2D depthtex1;
uniform mat4 gbufferProjection;
uniform float viewWidth;
uniform float viewHeight;

float viewDepth(float depth) {
    return -gbufferProjection[3][2] / (depth * 2.0 - 1.0 + gbufferProjection[2][2]);
}

vec3 waterTint() {
#if WATER_TINT == 1
    return vec3(0.16, 0.40, 0.80);
#elif WATER_TINT == 2
    return vec3(0.12, 0.54, 0.74);
#elif WATER_TINT == 3
    return vec3(0.10, 0.26, 0.42);
#else
    return color.rgb;
#endif
}

#ifdef TERRAIN_REFLECTIONS
vec4 terrainMirror(vec3 start, vec3 direction) {
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float stride = 0.5 + 0.02 * length(start);
    vec3 place = start + direction * stride * noise;
    for (int i = 0; i < MIRROR_STEPS; i++) {
        place += direction * stride;
        vec4 clip = gbufferProjection * vec4(place, 1.0);
        vec2 spot = clip.xy / clip.w * 0.5 + 0.5;
        if (clip.w <= 0.0 || abs(spot.x - 0.5) >= 0.5 || abs(spot.y - 0.5) >= 0.5) {
            break;
        }
        float depth = texture2D(depthtex1, spot).r;
        float gap = viewDepth(depth) - place.z;
        if (depth < 1.0 && gap > 0.0 && gap < stride * 2.0 + 1.0) {
            vec3 back = direction * stride;
            for (int k = 0; k < 4; k++) {
                back *= 0.5;
                place += gap > 0.0 ? -back : back;
                clip = gbufferProjection * vec4(place, 1.0);
                spot = clip.xy / clip.w * 0.5 + 0.5;
                gap = viewDepth(texture2D(depthtex1, spot).r) - place.z;
            }
            vec2 border = smoothstep(vec2(0.5), vec2(0.38), abs(spot - 0.5));
            return vec4(texture2D(colortex0, spot).rgb, border.x * border.y);
        }
        stride *= 1.0 + 6.0 / float(MIRROR_STEPS);
    }
    return vec4(0.0);
}
#endif

void main() {
    vec4 surface = texture2D(texture, texcoord) * color;
    if (abs(material - 10008.0) > 0.5) {
        vec3 lit = lightSurface(toLinear(surface.rgb), facingLight());
        gl_FragData[0] = vec4(applyFog(lit, viewPosition), surface.a);
        return;
    }
    float range = length(viewPosition);
    vec3 toEye = -viewPosition / range;
    vec3 scene = mat3(gbufferModelViewInverse) * viewPosition;
    vec3 world = scene + cameraPosition;
    float level = dot(normal, normalize(upPosition));
    vec2 slope = vec2(0.0);
#ifdef WATER_WAVES
    if (abs(level) > 0.7) {
        slope = waveSlope(world.xz, 1.0 / (1.0 + range * 0.004)) / (1.0 + range * 0.018);
    }
#endif
    vec3 bump = abs(level) > 0.7 ? mat3(gbufferModelView) * normalize(vec3(-slope.x, 1.0, -slope.y)) : normal;
    if (dot(bump, toEye) < 0.0 && isEyeInWater == 1) {
        bump = -bump;
    }

    float sun = 1.0;
#ifdef SHADOWS
    sun = shadowAmount();
#else
    sun = smoothstep(0.55, 0.95, lmcoord.y);
#endif
    vec3 direct = hasSkylight ? directLight() * sun : vec3(0.0);
    float open = lmcoord.y * lmcoord.y;
    vec3 light = skyLight() * open + indoorLight(lmcoord) * 0.5;

    vec2 spot = gl_FragCoord.xy / vec2(viewWidth, viewHeight);
    float depth = texture2D(depthtex1, spot).r;
    float path = depth < 1.0 ? max(0.0, (viewPosition.z - viewDepth(depth)) * range / -viewPosition.z) : 64.0;
#ifdef WATER_BENDING
    vec2 bent = spot + (mat3(gbufferModelView) * vec3(slope.x, 0.0, slope.y)).xy * 0.20 * min(1.0, path * 0.25) / (1.0 + range * 0.08);
    float bentDepth = texture2D(depthtex1, bent).r;
    float bentPath = bentDepth < 1.0 ? (viewPosition.z - viewDepth(bentDepth)) * range / -viewPosition.z : 64.0;
    if (bentPath > 0.05 && abs(bent.x - 0.5) < 0.5 && abs(bent.y - 0.5) < 0.5) {
        spot = bent;
        path = bentPath;
    }
#endif

    vec3 tint = waterTint();
    vec3 pure = mix(tint / max(max(tint.r, tint.g), max(tint.b, 0.01)), vec3(0.20, 0.82, 0.92), 0.45);
    vec3 body = (toLinear(tint) * vec3(0.12, 0.15, 0.065) + vec3(0.002, 0.018, 0.021)) * WATER_BRIGHTNESS * (light + direct * 0.30);
    vec3 through = exp(-path * (1.30 - pure) * 0.14 / WATER_CLARITY);
    vec3 lit;
    float alpha;
    if (isEyeInWater == 1) {
        body = fogTint(-toEye);
        through = vec3(0.92);
    }
#ifdef WATER_BENDING
    vec3 below = texture2D(colortex0, spot).rgb;
#ifdef WATER_LIGHT_PATTERN
    if (isEyeInWater == 0 && path < 24.0 && range < 72.0) {
        vec3 ground = world - mat3(gbufferModelViewInverse) * toEye * path;
        float deep = max(0.0, world.y - ground.y);
        float glow = lightPattern(ground.xz + deep * 0.35) * smoothstep(0.1, 1.2, deep) * exp(-deep * 0.16) * (1.0 - smoothstep(40.0, 72.0, range));
        below *= 1.0 + glow * 1.6 * direct / (light + direct + 0.05);
    }
#endif
    lit = below * through + body * (1.0 - through);
    alpha = 1.0;
#else
    alpha = 1.0 - dot(through, vec3(0.30, 0.45, 0.25));
    lit = body;
#endif

#ifdef WATER_FOAM
    if (level > 0.7 && isEyeInWater == 0 && range < 64.0) {
        float edge = 1.0 - smoothstep(0.0, 0.75, path * max(0.25, dot(normal, toEye)));
        float wash = 0.5 + 0.5 * sin(edge * 9.0 - frameTimeCounter * WAVE_SPEED * 1.6 + (slope.x + slope.y) * 14.0);
        float foam = edge * edge * (0.35 + 0.65 * wash) * (1.0 - smoothstep(36.0, 64.0, range));
        lit = mix(lit, vec3(0.42, 0.46, 0.48) * (light + direct * 0.5), foam * 0.55);
        alpha = max(alpha, foam * 0.6);
    }
#endif

    if (level < 0.7 && level > -0.7) {
        float fall = dot(surface.rgb, vec3(0.333)) / max(0.05, dot(color.rgb, vec3(0.333)));
        lit += body * fall * 0.9;
    }

#ifdef WATER_REFLECTIONS
    float facing = clamp(dot(bump, toEye), 0.0, 1.0);
    if (isEyeInWater == 0) {
        float grazing = 1.0 - min(1.0, facing + 0.06);
        float square = grazing * grazing;
        float mirror = min(1.0, (0.02 + 0.80 * square * square * grazing) * SHININESS);
        vec3 direction = reflect(-toEye, bump);
        vec3 up = normalize(upPosition);
        direction = normalize(direction + up * max(0.0, 0.04 - dot(direction, up)) * 1.5);
        vec3 image = skyGradient(direction) * open;
#ifdef TERRAIN_REFLECTIONS
        if (mirror > 0.015) {
            vec4 land = terrainMirror(viewPosition, direction);
            image = mix(image, land.rgb, land.a);
        }
#endif
        lit = mix(lit, image, mirror);
        alpha = mix(alpha, 1.0, mirror);
        float glint = pow(max(0.0, dot(direction, normalize(shadowLightPosition))), 420.0) * (0.02 + 0.98 * grazing * sqrt(grazing)) * smoothstep(0.75, 0.95, level) * SUN_GLINT;
        lit += min(direct * glint, vec3(0.6));
        alpha = min(1.0, alpha + glint);
    } else {
        float inside = smoothstep(0.52, 0.70, facing);
        lit = mix(body, lit, inside);
    }
#endif
    gl_FragData[0] = vec4(applyFog(lit, viewPosition), alpha);
}
