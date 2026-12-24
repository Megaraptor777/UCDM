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
    // An echo of the Leader's Grace: the guardian's own texture read as light, from amber in its darks to white gold.
    float bright = pow(clamp(dot(texel.rgb, vec3(0.299, 0.587, 0.114)) * 1.35, 0.0, 1.0), 0.65);
    vec3 gold = mix(vec3(0.80, 0.42, 0.06), vec3(1.0, 0.95, 0.72), bright);
    float shade = mix(1.0, max(vertexColor.r, max(vertexColor.g, vertexColor.b)), 0.45);
    fragColor = linear_fog(vec4(gold * shade, vertexColor.a * ColorModulator.a), vertexDistance, FogStart, FogEnd, FogColor);
}
