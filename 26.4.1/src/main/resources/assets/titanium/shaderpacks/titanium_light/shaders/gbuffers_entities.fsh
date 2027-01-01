#version 120
#include "/lib/scene.fsh"

void main() {
    vec4 surface = texture2D(texture, texcoord) * color;
    surface.rgb = mix(surface.rgb, entityColor.rgb, entityColor.a);
    float facing = 0.25 + 0.75 * max(0.0, dot(normal, normalize(shadowLightPosition)));
    vec3 lit = lightSurface(toLinear(surface.rgb), facing);
    gl_FragData[0] = vec4(applyFog(lit, viewPosition), surface.a);
}
