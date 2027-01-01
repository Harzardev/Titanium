const int shadowMapResolution = 1024; // [512 1024 1536 2048 3072]
const float shadowDistance = 80.0; // [32.0 48.0 64.0 80.0 96.0 128.0 160.0]
const float shadowIntervalSize = 2.0;
const float sunPathRotation = -28.0; // [-40.0 -28.0 -15.0 0.0 15.0 28.0 40.0]
const bool shadowHardwareFiltering = true;

const float SHADOW_CENTER = 0.16;

vec3 distortShadow(vec3 position) {
    float factor = length(position.xy) * (1.0 - SHADOW_CENTER) + SHADOW_CENTER;
    return vec3(position.xy / factor, position.z * 0.25);
}
