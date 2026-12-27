#version 330
#extension GL_ARB_separate_shader_objects : require

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 3) in ivec2 UV2;
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
uniform sampler2D Sampler2;
layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
#endif
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

// RPG BEGIN party frames (2026-12-03, server side: mmorpg.fabric.party.PartyHud)
// The party frames are glyphs of the action bar, drawn far to the left of the screen centre:
//   x = floor(gui width / 2) - (K + slot * S + count * C + head * H) + local    (0 <= local < W)
//   K 4000, S 2000 (frame slot 0..2), C 400 (frame count - 1), H 200 (1 = the 8x8 player head), W 180
// Nothing else in the GUI is drawn that far left, so only these glyphs move: to the left edge of the
// screen, the frames stacked around its vertical middle (pitch 30). The head sprite is snapped to a
// 16x16 box. Only an orthographic projection (the GUI) is touched; world text keeps its vertices.
// Comments stay ASCII: some GL drivers reject non-ASCII bytes even inside comments.
vec3 rpgPartyFrame(vec3 p) {
    if (ProjMat[3][3] != 1.0 || ProjMat[0][0] <= 0.0) return p;
    float guiW = ceil(2.0 / ProjMat[0][0] - 0.01);
    float guiH = ceil(2.0 / abs(ProjMat[1][1]) - 0.01);
    float u = floor(guiW * 0.5) - p.x;
    if (u < 3800.0 || u > 12000.0) return p;
    float v = u - 4000.0 + 180.0;
    float slot = floor(v / 2000.0);
    float r = v - slot * 2000.0;
    float count = floor(r / 400.0);
    float head = floor((r - count * 400.0) / 200.0);
    float local = 4000.0 + slot * 2000.0 + count * 400.0 + head * 200.0 - u;
    // y inside the frame: the action bar line top is gui height - 72 (Gui: height - 68, text y - 4)
    float ry = p.y - (guiH - 72.0);
    float top = floor(guiH * 0.5 - (count + 1.0) * 15.0) + slot * 30.0;
    if (head > 0.5) {
        float hx = local < 8.0 ? 4.0 : 20.0;
        float hy = ry < 4.0 ? 5.0 : 21.0;
        return vec3(3.0 + hx, top + hy, p.z);
    }
    return vec3(3.0 + local, top + ry, p.z);
}

// RPG BEGIN exp line (2026-12-24, server side: mmorpg.fabric.vanilla.VanillaHud.expLine)
// The experience line is a few glyphs of the action bar drawn far to the right of the screen centre:
//   x = floor(gui width / 2) + 4000 + local    (0 <= local <= 256, background 256 wide, fill strips on top)
// They are stretched over the whole gui width and pinned to the bottom edge (4 px: background rows 0..4,
// fill rows 1..4 - the glyph ascent puts them at action bar line y 0 and 1).
vec3 rpgExpLine(vec3 p) {
    if (ProjMat[3][3] != 1.0 || ProjMat[0][0] <= 0.0) return p;
    float guiW = ceil(2.0 / ProjMat[0][0] - 0.01);
    float guiH = ceil(2.0 / abs(ProjMat[1][1]) - 0.01);
    float u = p.x - floor(guiW * 0.5);
    if (u < 3800.0 || u > 4600.0) return p;
    float local = clamp(u - 4000.0, 0.0, 256.0);
    float ry = p.y - (guiH - 72.0);
    return vec3(local / 256.0 * guiW, guiH - 4.0 + ry, p.z);
}

// RPG BEGIN fishing gauge (2026-12-27, server side: mmorpg.fabric.vanilla.VanillaFishHud)
// The fishing gauge, the gathering bar and the bite mark are glyphs of the action bar drawn even further
// right of the screen centre:  x = floor(gui width / 2) + 6000 + local  (-200 <= local <= 200).
// They move to the screen centre, just below the crosshair: x = floor(gui width / 2) + local and
// y = floor(gui height / 2) + 14 + (y inside the action bar line - the glyph ascent places the rows).
vec3 rpgFishGauge(vec3 p) {
    if (ProjMat[3][3] != 1.0 || ProjMat[0][0] <= 0.0) return p;
    float guiW = ceil(2.0 / ProjMat[0][0] - 0.01);
    float guiH = ceil(2.0 / abs(ProjMat[1][1]) - 0.01);
    float u = p.x - floor(guiW * 0.5);
    if (u < 5700.0 || u > 6300.0) return p;
    float local = u - 6000.0;
    float ry = p.y - (guiH - 72.0);
    return vec3(floor(guiW * 0.5) + local, floor(guiH * 0.5) + 14.0 + ry, p.z);
}
// RPG END

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * ModelViewMat * vec4(rpgFishGauge(rpgExpLine(rpgPartyFrame(Position))), 1.0); // RPG

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color * sample_lightmap(Sampler2, UV2);
#else
    vertexColor = Color;
#endif
    texCoord0 = UV0;
}
