#version 330
#extension GL_ARB_separate_shader_objects : require

#ifdef GLINT
#include <minecraft:globals.glsl>
#endif
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

#ifdef GLINT
uniform sampler2D GlintSampler;
#endif

#ifndef OIT_ALPHA_ONLY
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
#endif
layout(location = 2) in vec4 vertexColor;
#ifndef OIT_ALPHA_ONLY
layout(location = 3) in vec4 lightMapColor;
layout(location = 4) in vec4 overlayColor;
#endif
layout(location = 5) in vec2 texCoord0;
// RPG BEGIN self rig (2026-12-23, user: "in first person I can see Steve doing the motion")
// The server cannot know whether a vanilla client is in first or third person. Things sent only to their owner
// (the motion body riding the player - "my motion view", the player's own back decoration, wings and crown
// worn by a skill) are drawn with marked copies of their textures. Marked texels are dropped within
// RPG_SELF_NEAR blocks of the camera: in first person they sit around the camera and disappear, in third person
// the camera is about four blocks away and they are drawn. Unmarked art keeps every texel.
// 2026-12-27 (user: "my own wings and crown are not visible in third person"): translucent texels are marked
// too (glowing wings, crown crystals), and the mark moved to mixed colour bits because plain 101 in every
// channel was common in grey palettes. Mark: the low three bits of red, green and blue are 011, 100, 101, and
// alpha is 254 (opaque texels) or has the low three bits 001 (translucent texels, alpha below 254).
layout(location = 7) in float rpgCamDist;
#define RPG_SELF_NEAR 3.2
bool rpgSelfNear(vec4 c) {
    if (rpgCamDist >= RPG_SELF_NEAR) return false;
    ivec4 v = ivec4(round(c * 255.0));
    bool alphaMark = v.a == 254 || (v.a < 254 && (v.a & 7) == 1);
    return alphaMark && (v.r & 7) == 3 && (v.g & 7) == 4 && (v.b & 7) == 5;
}
// RPG END
#ifdef GLINT
layout(location = 6) in vec2 texCoordGlint;
#endif

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

#ifndef OIT_ALPHA_ONLY
vec4 calculateFinalColor(vec4 color) {
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;

    #ifdef GLINT
    vec4 glintColor = GlintAlpha * texture(GlintSampler, texCoordGlint);// Glint color modulator?
    // Matches BlendFuntion.GLINT
    color.rgb += glintColor.rgb * glintColor.rgb;
    #endif

    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
    #else
    vec4 fogColor = FogColor;
    #endif

    return apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
}
#endif

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (rpgSelfNear(color)) discard; // RPG
    #ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
    #endif

    color *= vertexColor * ColorModulator;

    #ifdef GLINT
    color.a = max(color.a, GlintAlpha);
    #endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
