#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 pixel = abs(vec2(dFdx(texCoord.x), dFdy(texCoord.y)));
    ivec2 count = clamp(ivec2(ceil(pixel * vec2(textureSize(InSampler, 0)) - 0.01)), ivec2(1), ivec2(8));
    vec2 part = pixel / vec2(count);
    vec2 first = texCoord - pixel * 0.5 + part * 0.5;
    vec3 sum = vec3(0.0);
    for (int y = 0; y < count.y; y++) {
        for (int x = 0; x < count.x; x++) {
            sum += texture(InSampler, first + part * vec2(x, y)).rgb;
        }
    }
    fragColor = vec4(sum / float(count.x * count.y), 1.0);
}
