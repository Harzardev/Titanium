#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 last = textureSize(InSampler, 0) - 1;
    vec2 size = vec2(last + 1);
    vec2 at = texCoord * size - 0.5;
    vec2 corner = floor(at);
    vec2 f = at - corner;
    vec2 g = f * f;
    vec2 h = g * f;
    float a = -SHARPNESS;
    vec2 before = a * (h - 2.0 * g + f);
    vec2 first = (a + 2.0) * h - (a + 3.0) * g + 1.0;
    vec2 second = -(a + 2.0) * h + (2.0 * a + 3.0) * g - a * f;
    vec2 after = a * (g - h);
    vec2 inner = first + second;
    vec2 center = (corner + 0.5 + second / inner) / size;
    vec2 low = (corner - 0.5) / size;
    vec2 high = (corner + 2.5) / size;
    vec4 weights = vec4(before.y * inner.x, before.x * inner.y, after.x * inner.y, after.y * inner.x);
    float middle = inner.x * inner.y;
    vec3 sum = texture(InSampler, center).rgb * middle;
    sum += texture(InSampler, vec2(center.x, low.y)).rgb * weights.x;
    sum += texture(InSampler, vec2(low.x, center.y)).rgb * weights.y;
    sum += texture(InSampler, vec2(high.x, center.y)).rgb * weights.z;
    sum += texture(InSampler, vec2(center.x, high.y)).rgb * weights.w;
    sum /= middle + weights.x + weights.y + weights.z + weights.w;
    ivec2 texel = ivec2(corner);
    vec3 c0 = texelFetch(InSampler, clamp(texel, ivec2(0), last), 0).rgb;
    vec3 c1 = texelFetch(InSampler, clamp(texel + ivec2(1, 0), ivec2(0), last), 0).rgb;
    vec3 c2 = texelFetch(InSampler, clamp(texel + ivec2(0, 1), ivec2(0), last), 0).rgb;
    vec3 c3 = texelFetch(InSampler, clamp(texel + ivec2(1, 1), ivec2(0), last), 0).rgb;
    fragColor = vec4(clamp(sum, min(min(c0, c1), min(c2, c3)), max(max(c0, c1), max(c2, c3))), 1.0);
}
