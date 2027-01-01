const mat2 WAVE_TURN = mat2(-0.7374, 0.6755, -0.6755, -0.7374);

float swell(vec2 place) {
    float time = frameTimeCounter * WAVE_SPEED;
    float high = sin(place.x * 0.62 + place.y * 0.38 + time * 1.15) * 0.45;
    high += sin(place.y * 0.91 - place.x * 0.47 + time * 1.43) * 0.33;
    high += sin(place.x * 1.53 + place.y * 1.21 - time * 1.94) * 0.22;
    return high * 0.055 * WAVE_HEIGHT;
}

vec2 waveSlope(vec2 place, float fine) {
    float time = frameTimeCounter * WAVE_SPEED;
    place += vec2(sin(place.y * 0.23 + time * 0.31), sin(place.x * 0.19 - time * 0.27)) * 1.6;
    vec2 direction = vec2(0.8480, 0.5300);
    vec2 slope = vec2(0.0);
    float length = 0.55;
    float height = 0.115;
    float speed = 0.95;
    for (int i = 0; i < WAVE_DETAIL; i++) {
        float phase = dot(direction, place) * length + time * speed;
        float rise = exp(sin(phase) - 1.0) * cos(phase);
        slope += direction * rise * height * length;
        place -= direction * rise * 0.42 / length;
        direction = WAVE_TURN * direction;
        length *= 1.52;
        height *= 0.74 * fine;
        speed *= 1.24;
    }
    return slope * WAVE_HEIGHT;
}

float lightPattern(vec2 place) {
    float time = frameTimeCounter * WAVE_SPEED * 0.8;
    vec2 a = place * 1.35 + vec2(sin(place.y * 0.93 + time), cos(place.x * 1.07 - time * 0.83)) * 0.95;
    vec2 b = (WAVE_TURN * place) * 1.9 + vec2(cos(place.y * 1.31 - time * 1.17), sin(place.x * 1.19 + time * 0.91)) * 0.80;
    float first = 1.0 - abs(sin(a.x) + sin(a.y)) * 0.5;
    float second = 1.0 - abs(sin(b.x) + sin(b.y)) * 0.5;
    float lines = first * second;
    lines *= lines;
    return lines * lines;
}
