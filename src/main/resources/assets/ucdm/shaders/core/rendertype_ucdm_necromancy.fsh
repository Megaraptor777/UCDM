#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    if (texel.a < 0.1) {
        discard;
    }
    // Rocket Tyrant's necromancy: the risen are drawn in black and white, taken from their own texture (so the light
    // never drowns them in black), the greys pushed apart, lit only gently, and half see-through.
    float grey = dot(texel.rgb, vec3(0.299, 0.587, 0.114));
    grey = clamp((grey - 0.4) * 1.9 + 0.55, 0.0, 1.0);
    vec3 light = mix(vec3(1.0), (vertexColor * lightMapColor).rgb, 0.45);
    vec4 color = vec4(vec3(grey) * light, texel.a * vertexColor.a * ColorModulator.a * 0.55);
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
