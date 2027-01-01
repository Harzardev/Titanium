#version 120
#include "/lib/scene.fsh"

void main() {
    vec4 surface = texture2D(texture, texcoord) * color;
    vec3 albedo = toLinear(surface.rgb);
    vec3 lit = lightSurface(albedo, facingLight());
    if (abs(material - 10089.0) < 0.5) {
        lit += albedo * 1.6;
    }
    gl_FragData[0] = vec4(applyFog(lit, viewPosition), surface.a);
}
