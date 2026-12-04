#!/bin/bash
# 2026-11-15 셰이더 시험 준비 (사용자 "너가 추천한거 다 넣어서 시범으로 만들어봐" — 리소스 팩 셰이더로 이펙트 명암 끄기 · 빛 번짐):
# 26.3 클라이언트 jar 의 셰이더 · 후처리 파일 목록과 선언 줄만 (본문은 찍지 않음 — 공개 저장소) · 글꼴 판 크기 상수 · 렌더 파이프라인 이름
set +e
J=""
for f in $(find .gradle "$HOME/.gradle" -name "*.jar" -path "*26.3*" 2>/dev/null); do
  if unzip -Z1 "$f" 2>/dev/null | grep -q "^assets/minecraft/shaders/"; then J="$f"; break; fi
done
echo "[shader-probe] jar ${J:-none}"
[ -n "$J" ] || exit 0
echo "----- shader · post_effect files"
unzip -Z1 "$J" | grep -E "^assets/minecraft/(shaders|post_effect)/" | sort
DECL='^\s*(#version|#extension|#moj_import|#define|#ifdef|#ifndef|#if |#if\(|#else|#elif|#endif|layout|uniform|in |out |flat |struct |(vec[234]|float|int|void|mat[34]|bool) [a-zA-Z_0-9]+\s*\()'
# 2026-12-03 파티 창 (화면 왼쪽 가장자리 가운데 — 글자 셰이더로 옮김): GUI 글자 · 그림 셰이더 (gui · position_tex · text) 의 선언 줄도
for f in $(unzip -Z1 "$J" | grep -E "^assets/minecraft/shaders/(core/(entity|rendertype_item|rendertype_entity_translucent|rendertype_text|text|item|gui|position_tex|position_color|rendertype_gui)|include/|post/(entity_outline|entity_sobel|box_blur|blit|blur|bloom))"); do
  echo "----- $f (선언 · 분기 줄만)"
  unzip -p "$J" "$f" | grep -E "$DECL"
done
for f in $(unzip -Z1 "$J" | grep -E "^assets/minecraft/post_effect/(entity_outline|blur|transparency)"); do
  echo "----- $f"
  unzip -p "$J" "$f"
  echo
done
echo "----- FontTexture · RenderPipelines (상수 · 필드 이름)"
"$JAVA_HOME/bin/javap" -constants -cp "$J" net.minecraft.client.gui.font.FontTexture 2>&1 | grep -E "static final|class" | head -20
P=$(find .gradle "$HOME/.gradle" -name "*.jar" -path "*26.3*" 2>/dev/null | head -20)
for f in $P; do
  if unzip -Z1 "$f" 2>/dev/null | grep -q "net/minecraft/client/renderer/RenderPipelines.class"; then
    "$JAVA_HOME/bin/javap" -cp "$f" net.minecraft.client.renderer.RenderPipelines 2>&1 | grep -E "ENTITY|ITEM|TEXT|OUTLINE|GLOW|static" | head -60
    break
  fi
done
# 2026-12-03 GUI 파이프라인이 쓰는 셰이더 이름 (RenderPipelines 정적 초기화의 "core/…" 문자열 · GUI 필드 차례) · 글자 속 플레이어 머리 (PlayerGlyphProvider) 가 쓰는 파이프라인
for f in $P; do
  if unzip -Z1 "$f" 2>/dev/null | grep -q "net/minecraft/client/renderer/RenderPipelines.class"; then
    echo "----- RenderPipelines <clinit> (셰이더 이름 · GUI 필드)"
    "$JAVA_HOME/bin/javap" -c -p -cp "$f" net.minecraft.client.renderer.RenderPipelines 2>&1 | grep -E "String (minecraft:)?core/|String pipeline/|putstatic.*Field (GUI|TEXT)[A-Z_]*:|Field [A-Z_]*SNIPPET:" | sed -E 's/^ +[0-9]+: //' | head -150
    for c in net.minecraft.client.gui.font.PlayerGlyphProvider 'net.minecraft.client.gui.font.PlayerGlyphProvider$Instance' net.minecraft.client.gui.font.glyphs.BakedSheetGlyph 'net.minecraft.client.gui.font.glyphs.BakedSheetGlyph$GlyphInstance' net.minecraft.client.gui.render.TextureSetup; do
      echo "----- $c (파이프라인 · 렌더 타입 참조)"
      "$JAVA_HOME/bin/javap" -c -p -cp "$f" "$c" 2>&1 | grep -E "RenderPipelines\.|RenderType|RenderPipeline |Field .*GUI|Field .*TEXT|String " | sed -E 's/^ +[0-9]+: //' | sort -u | head -40
    done
    break
  fi
done
# 2026-12-03 파티 창 셰이더 (core/text.vsh 덮어쓰기) 에 필요한 이음새만 — 공개 저장소라 본문은 찍지 않음:
# 전처리 줄 (#include 등 — # 로 시작하는 모든 줄) · 유니폼 블록의 멤버 (형 · 이름) · gl_Position 을 정하는 줄 · 글자 그림 종류가 쓰는 파이프라인
for f in assets/minecraft/shaders/core/text.vsh assets/minecraft/shaders/core/position_tex_color.vsh assets/minecraft/shaders/core/gui.vsh; do
  echo "----- $f (전처리 줄 · gl_Position 줄)"
  unzip -p "$J" "$f" | grep -nE '^\s*#|gl_Position' | head -40
done
for f in assets/minecraft/shaders/include/dynamictransforms.glsl assets/minecraft/shaders/include/projection.glsl assets/minecraft/shaders/include/globals.glsl assets/minecraft/shaders/include/fog.glsl; do
  echo "----- $f (블록 멤버)"
  unzip -p "$J" "$f" | grep -nE '^\s*#|^\s*(mat[234]|vec[234]|ivec[234]|float|int|uint|bool)\s+[A-Za-z_0-9]+\s*;' | head -40
done
for f in $P; do
  if unzip -Z1 "$f" 2>/dev/null | grep -q "net/minecraft/client/gui/font/GlyphRenderTypes.class"; then
    for c in net.minecraft.client.gui.font.GlyphRenderTypes 'net.minecraft.client.renderer.PlayerSkinRenderCache$RenderInfo' net.minecraft.client.renderer.PlayerSkinRenderCache; do
      echo "----- $c (파이프라인 참조)"
      "$JAVA_HOME/bin/javap" -c -p -cp "$f" "$c" 2>&1 | grep -E "public|static|RenderPipelines\.|Field .*GUI|Field .*TEXT|createFor" | sed -E 's/^ +[0-9]+: //' | head -40
    done
    break
  fi
done
# 2026-12-03 파티 창: 글자 속 플레이어 머리 (ObjectContents · PlayerSprite) 와 프로필 (ResolvableProfile) 의 만들기 함수 이름
for f in $P; do
  if unzip -Z1 "$f" 2>/dev/null | grep -q "net/minecraft/network/chat/contents/objects/PlayerSprite.class"; then
    for c in net.minecraft.network.chat.contents.objects.PlayerSprite net.minecraft.network.chat.contents.ObjectContents net.minecraft.world.item.component.ResolvableProfile 'net.minecraft.world.item.component.ResolvableProfile$Dynamic' 'net.minecraft.world.item.component.ResolvableProfile$Static'; do
      echo "----- $c (공개 선언)"
      "$JAVA_HOME/bin/javap" -cp "$f" "$c" 2>&1 | grep -E "public|static" | head -30
    done
    echo "----- net.minecraft.network.chat.Component (object)"
    "$JAVA_HOME/bin/javap" -cp "$f" net.minecraft.network.chat.Component 2>&1 | grep -iE "object" | head -10
    break
  fi
done
# 2026-12-03 파티 창: 글자 속 머리 (PlayerSprite) 의 나아감 · 크기 (상수 · GlyphInfo 만)
for f in $P; do
  if unzip -Z1 "$f" 2>/dev/null | grep -q "net/minecraft/client/gui/font/PlayerGlyphProvider.class"; then
    for c in $(unzip -Z1 "$f" | grep -E "^net/minecraft/client/gui/font/(PlayerGlyphProvider|AtlasGlyphProvider|GlyphInfo)" | sed 's/\.class$//; s#/#.#g'); do
      echo "----- $c (상수 · GlyphInfo)"
      "$JAVA_HOME/bin/javap" -c -p -constants -cp "$f" "$c" 2>&1 | grep -E "static final|ldc|fconst|bipush|sipush|GlyphInfo|advance|Advance|float|Method .*(simple|of)" | sed -E 's/^ +[0-9]+: //' | head -40
    done
    break
  fi
done
# 2026-12-03 우리 core/text.vsh 와 26.3 원본을 줄마다 견줌 (공개 저장소 — 내용 없이 같음 · 다름 · 줄 번호만): // RPG 줄 · RPG BEGIN ~ END 는 뺌
OURS=src/main/resources/assets/minecraft/shaders/core/text.vsh
if [ -f "$OURS" ]; then
  echo "----- core/text.vsh 견줌"
  unzip -p "$J" assets/minecraft/shaders/core/text.vsh > /tmp/orig_text.vsh
  python3 ci/shader_diff.py /tmp/orig_text.vsh "$OURS"
fi
# 2026-12-04 우리 core/gui.vsh (핫바 칸 쿨타임 막) 와 26.3 원본 — 원본은 유니폼 블록을 안에 적고 우리는 #include (position_color.vsh 와 같음) 라 그 줄만 다름
OURS=src/main/resources/assets/minecraft/shaders/core/gui.vsh
if [ -f "$OURS" ]; then
  echo "----- core/gui.vsh 견줌 (원본 6 ~ 14 = 블록 · 우리 4 ~ 5 = include 이면 정상)"
  unzip -p "$J" assets/minecraft/shaders/core/gui.vsh > /tmp/orig_gui.vsh
  python3 ci/shader_diff.py /tmp/orig_gui.vsh "$OURS"
fi
echo "----- include/sample_lightmap.glsl (함수 선언 · 줄 수)"
unzip -p "$J" assets/minecraft/shaders/include/sample_lightmap.glsl | grep -nE '^\s*#|^\s*(vec[234]|float|int|void|mat[34]|bool)\s+[A-Za-z_0-9]+\s*\(' | head
echo "lines: $(unzip -p "$J" assets/minecraft/shaders/include/sample_lightmap.glsl | wc -l)"
# 2026-12-04 핫바 칸의 쿨타임 흰 막 (사용자 "공속 제한 뜨는거 없앨거임" — 1인칭 모션의 시계로 쓰는 쿨타임을 핫바 자리에서만 안 그림):
# 그리는 함수의 상수 · 파이프라인 참조 (본문 줄은 찍지 않음) · GUI 셰이더의 선언 줄 · gl_Position 줄 · 줄 수
for f in $P; do
  if unzip -Z1 "$f" 2>/dev/null | grep -q "net/minecraft/client/gui/GuiGraphics.class"; then
    echo "----- GuiGraphics (쿨타임 막 · 아이템 장식: 상수 · 파이프라인)"
    "$JAVA_HOME/bin/javap" -c -p -cp "$f" net.minecraft.client.gui.GuiGraphics 2>&1 | awk '/^  [a-z].*(Cooldown|ItemDecorations|ItemBar)\(/{show=1; print; next} /^  [a-z]/{show=0} show && /(ldc|RenderPipelines|fill|sipush|bipush|iconst_m1|getCooldownPercent)/' | sed -E 's/^ +[0-9]+: //' | head -40
    break
  fi
done
for f in assets/minecraft/shaders/core/gui.vsh assets/minecraft/shaders/core/gui.fsh assets/minecraft/shaders/core/position_color.vsh; do
  echo "----- $f (선언 · 전처리 · gl_Position · 대입 줄 왼쪽 · 줄 수)"
  unzip -p "$J" "$f" | grep -nE '^\s*#|gl_Position|^\s*(layout|in |out |uniform|void |\}|if |discard)|^\s*[A-Za-z_]+(\.[a-z]+)?\s*=.{0,60}$' | head -30
  echo "lines: $(unzip -p "$J" "$f" | wc -l)"
done
echo "[shader-probe] done"
