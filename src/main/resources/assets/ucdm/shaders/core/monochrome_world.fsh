#version 150

uniform sampler2D SceneSampler;
uniform sampler2D BeforeSampler;
uniform sampler2D MaskSampler;
uniform float Amount;
uniform float Restored;

in vec2 at;
out vec4 fragColor;

// Which of the seven colours it is, from red (0) to purple (6).
float band(vec3 c) {
    float high = max(c.r, max(c.g, c.b)), span = high - min(c.r, min(c.g, c.b));
    if (span < 0.002) return 0.0;
    float hue = high == c.r ? mod((c.g - c.b) / span, 6.0) : high == c.g ? (c.b - c.r) / span + 2.0 : (c.r - c.g) / span + 4.0;
    hue *= 60.0;
    if (hue < 16.0 || hue >= 325.0) return 0.0;
    if (hue < 42.0) return 1.0;
    if (hue < 70.0) return 2.0;
    if (hue < 165.0) return 3.0;
    if (hue < 206.0) return 4.0;
    if (hue < 258.0) return 5.0;
    return 6.0;
}

void main() {
    vec3 scene = texture(SceneSampler, at).rgb;
    // the hand is drawn after the level: where the picture changed since, it is not him
    vec3 change = abs(scene - texture(BeforeSampler, at).rgb);
    float his = texture(MaskSampler, at).a > 0.5 && change.r + change.g + change.b < 0.02 ? 1.0 : 0.0;
    float kept = max(his, clamp(Restored - band(scene), 0.0, 1.0));
    float grey = dot(scene, vec3(0.299, 0.587, 0.114));
    grey = clamp((grey - 0.5) * 1.12 + 0.5, 0.0, 1.0);
    fragColor = vec4(mix(scene, vec3(grey), Amount * (1.0 - kept)), 1.0);
}
