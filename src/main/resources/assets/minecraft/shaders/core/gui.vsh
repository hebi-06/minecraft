#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec4 vertexColor;

// RPG BEGIN hotbar cooldown overlay (2026-12-04, user: remove the vanilla attack-speed display while hunting)
// The server plays first-person weapon motions on the item cooldown clock, so every basic attack puts a
// cooldown on the held weapon. Vanilla draws that cooldown as a white half-transparent rectangle over the
// item (GuiGraphics item cooldown: white, alpha ~127). Here only those rectangles inside the HUD hotbar
// (182 wide, bottom 22 rows of the GUI) are made fully transparent; the fragment shader then discards them.
// 2026-12-18: the band is widened to the offhand slot on either side of the hotbar (items at 101..117 from the
// centre). First-person bare arms are drawn by a short-lived item in the offhand slot that runs on its own
// cooldown clock, so its overlay would flash beside the hotbar on every skill.
// 2026-12-28 (user: rune hotbar cooldown should rise and fall like an ender pearl): only hotbar slot 9 (the
// equipped weapon - its rect spans 72..88 right of the centre) and the offhand slots (101..117 either side) are
// hidden now. Slots 1..8 keep the vanilla cover again: rune mode shows the runes there, and pearls / food too.
// Menus and every other GUI fill are untouched. Only an orthographic projection (the GUI)
// is touched. Comments stay ASCII: some GL drivers reject non-ASCII bytes even inside comments.
bool rpgHotbarCooldown(vec3 p, vec4 c) {
    if (ProjMat[3][3] != 1.0 || ProjMat[0][0] <= 0.0) return false;
    if (c.r < 0.99 || c.g < 0.99 || c.b < 0.99 || c.a < 0.45 || c.a > 0.55) return false;
    float guiW = ceil(2.0 / ProjMat[0][0] - 0.01);
    float guiH = ceil(2.0 / abs(ProjMat[1][1]) - 0.01);
    float dx = p.x - guiW * 0.5;
    bool weapon = dx >= 70.5 && dx <= 89.5;
    bool offhand = abs(dx) >= 99.5 && abs(dx) <= 120.5;
    return (weapon || offhand) && p.y >= guiH - 22.5 && p.y <= guiH + 0.5;
}
// RPG END

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexColor = Color;
    if (rpgHotbarCooldown(Position, Color)) vertexColor = vec4(0.0); // RPG
}
