#!/usr/bin/env bash
# 규칙 코어 빌드 · 검증 (JDK 21 + Node 만, 네트워크 · Gradle 없음)
#   1. config.js → rules.json          (tools/export_rules.mjs)
#   2. 진짜 JS 함수로 parity.json 생성  (tools/parity_dump.mjs)
#   3. javac --release 21 → core/build/javac/{main,test}, core/build/mmorpg-core.jar
#   4. ParityTest (하나라도 다르면 실패)
#
# 사용: ./check-core.sh            tools/jsenv/scripts 의 애드온 스크립트 사본으로
#       ./check-core.sh --sync     먼저 애드온 스크립트를 다시 복사 (RPG_ADDON = 애드온 소스 폴더, 기본 ../rpg_addon — RPG_BP/scripts 가 있는 곳)
set -euo pipefail
cd "$(dirname "$0")"

if [[ "${1:-}" == "--sync" ]]; then
  addon="${RPG_ADDON:-../rpg_addon}"
  if [[ ! -d "$addon/RPG_BP/scripts" ]]; then
    echo "애드온 스크립트가 없음: $addon/RPG_BP/scripts" >&2
    exit 1
  fi
  rm -rf tools/jsenv/scripts
  cp -r "$addon/RPG_BP/scripts" tools/jsenv/scripts
  echo "[0/4] 애드온 스크립트 복사: $addon/RPG_BP/scripts → tools/jsenv/scripts"
fi

for tool in node javac java jar; do
  command -v "$tool" >/dev/null || { echo "$tool 이 PATH 에 없음" >&2; exit 1; }
done

echo "[1/4] rules.json"
(cd tools/jsenv && node ../export_rules.mjs)

echo "[2/4] parity.json"
(cd tools/jsenv && node ../parity_dump.mjs)

echo "[3/4] javac"
out=core/build/javac
rm -rf "$out" core/build/mmorpg-core.jar
mkdir -p "$out/main" "$out/test"
find core/src/main/java -name '*.java' > "$out/main-sources.txt"
find core/src/test/java -name '*.java' > "$out/test-sources.txt"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/main" @"$out/main-sources.txt"
cp -r core/src/main/resources/. "$out/main/"
jar --create --file core/build/mmorpg-core.jar -C "$out/main" .
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -cp "$out/main" -d "$out/test" @"$out/test-sources.txt"
cp -r core/src/test/resources/. "$out/test/"

echo "[4/4] ParityTest · MolangTest · StatTreeTest · RuneBreakTest · MonstersMoreTest · WeaponsMoreTest · ArmorMoreTest · ArmorGearTest · RunesMoreTest · GachaTest · LimitedRunesTest · RuneTipTest · RuneScaleTest · RuneLoadoutTest · EconomyTest · SilverScaleTest · StorageTest · JobsTest · ArtifactsTest · MotionsTest · RelicsTest · ElementsTest · FieldTest · CombatPowerTest · StatRolesTest · BossBarViewTest · LeisureTest · PathfinderTest · TowerTest · SlashColorsTest"
# 대조 시험은 애드온 config.js 그대로의 규칙으로 (자바 전용 덧붙임 rules_more.json 없이 — Rules.PURE)
java -Dstdout.encoding=UTF-8 -Dmmorpg.pureRules=true -cp "$out/main:$out/test" mmorpg.core.ParityTest
# 애드온 파티클 Molang 식 (tools/molang_cases.py 가 따로 짠 계산기로 푼 답) 과 자바 Molang
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.MolangTest
# 스탯 트리 (7단계 — stat_tree.json 의 모양 · 계산 · 스탯 룬 뽑기권)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.StatTreeTest
# 룬 돌파 (8단계 — rune_break.json 의 모양 · 계수 · 합치기 · 초월 3 · 6돌 강화 · 글자)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.RuneBreakTest
# 9단계 (자바 전용 규칙 덧붙임 — 새 몬스터 8종 · 전리품 · 반복 의뢰, 레벨업 곡선 ×3)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.MonstersMoreTest
# 12단계 (자바 전용 규칙 덧붙임 — 새 무기 종류 4개: 조합 · 요구 스탯 · 세기 · 설명 줄 · 제작 · 정령왕 강림 — 무기 스킬은 2026-11-16 지움)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.WeaponsMoreTest
# 2026-12-11 무기 컨셉 (자바 전용 WEAPON_CONCEPTS — 컨셉 28 · 주옵션 · 깡공 · 부옵션 · 예전 조합 → 컨셉 · 레벨 올리기 · 설명)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.WeaponConceptsTest
# 0.12.5 밸런스 (자바 전용 규칙 덧붙임 — 두 스탯 무기용 갑옷 5종 · 방패 상시 감소 상한 25% · 가벼운 갑옷 방어 민첩 0.9 · 마력 0.8)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.ArmorMoreTest
# 2026-12-04 갑옷 개편 (자바 전용 — ARMOR_GEAR: 섬마다 컨셉 넷 · 주옵션 · 부옵션 · 방어력 · 초월 특수 능력 · 강화 상한 없음 · 드랍 섬 · 제작 · 상점 · 예전 갑옷 바꾸기)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.ArmorGearTest
# 0.12.6 (자바 전용 규칙 덧붙임 — 사신 계열 룬 (피의 초승달 — 0.27.0 부터 낫 조건 없음) · 성기사 룬 적용 스탯 체력 + 힘 × 0.5)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.RunesMoreTest
# 0.14.0 룬 뽑기 (자바 전용 — gacha.json: 원신식 천장 · 반천장 / 확천장 · 한정 뽑기 설정 · 통합 확률 모의)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.GachaTest
# 0.16.0 한정 초월 룬 셋 (자바 전용 — 계열 arcana · dipper · skyeye: 네 스탯의 합 × 1.0 · 배율 34 · 42 · 55 · 한정 뽑기의 초월 픽업으로만 · 돌파)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.LimitedRunesTest
# 0.16.1: 자바 판 룬 툴팁 (총 피해 숫자 · 뺀 줄 · 계수 · 돌파 줄)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.RuneTipTest
# 0.49.0 룬 재설계 (RUNE_SPREAD: 유틸 값 — 기절 1초당 10% · 선딜 1틱 +1% (6틱 미만 0 · 최대 +30%) · 시간 보정 상한 ×1.3 · 규칙을 따르는 피해 룬 102 = 예산 · 도약 11)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.RuneScaleTest
# 2026-11-28 룬 8칸 교차 사용 (직업마다 피해 · 버팀 조합 — 근접 ÷ 원거리 · 지키는 유틸 값 · 탱커 · 힐러가 딜 룬을 껴도 검사보다 낮음)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.RuneLoadoutTest
# 0.21.0 화폐 (골드 · 실버 지갑) · 유저 장터 (수수료 · 개수 · 기간 · 정렬) · 골드 보상
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.EconomyTest
# 2026-12-26 실버 단위 (SILVER_SCALE — 곡선 · 둥글게 · 레바테인 30만 · 제작 재료 2배 · 몬스터 · 보스 · 상점 · 장신구)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.SilverScaleTest
# 0.22.0 엔더 창고 (상자 5개 · 기본 1개 · 54칸 · 2번 실버 · 3번부터 골드 · 차례로)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.StorageTest
# 2026-12-24 캐릭터 여러 개 (CHARACTERS — 처음 2칸 · 최대 5칸 · 3번부터 골드, 파일 바꾸기 · 새 캐릭터 · 지우기 · 도중에 멈춘 뒤 이어서)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.CharactersTest
# 0.27.0 직업 (jobs.json: 직업 11 · 칸 다섯 · 세기 = 검사 틀 × 직업 세기 · 해금 레벨 · 위력 P · 지속 보정 · 마검사 마력 검술 · 마검 힘 계수 1%)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.JobsTest
# 0.37.0 아티팩트 (rules_more.json ARTIFACTS: 종류 넷 · 등급 다섯 · 칸 다섯 · 옵션 · 착용 레벨 · 합 · 상한 · 제작 비용)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.ArtifactsTest
# 0.38.0 동작 (rules_more.json MOTION — 연타 차례 · 단계 규칙 · 회전 베기 · 구르기 · 스킬 → 동작 표가 모든 스킬을 덮는지 · poses.json 이름)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.MotionsTest
# 0.43.0 아티팩트 (rules_more.json RELICS: 종류 열 · 계열 4 + 6 · 판 3 × 3 · 이웃 연결 · 단계 3 · 5 · 7 · 스탯 줄 · 패시브 · 드랍) · 장신구 · 아티팩트 강화 (ENHANCE_GEAR)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.RelicsTest
# 2026-11-07 원소 반응 (rules_more.json ELEMENTS: 원소 다섯 · 반응 열 · 원소 스킬 −5% · 무속성이 더 많음 — 룬 RUNE_SPREAD.runes · 직업 스킬 jobs.json 의 elem)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.ElementsTest
# 2026-11-07 섬 맵 (field.json — 섬 · 다리 · 자리가 땅 위 · 평평한 자리 · 다리 길이 · 바이옴 목록 · 같은 답 · 속도)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.FieldTest
# 2026-11-08 총 전투력 (CombatPower — 보여주기 · 순위용: 값마다 오름 · 곱의 제곱근 · 무기 11종 대표 투자가 1.6배 안 · 처음 · 끝 크기)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.CombatPowerTest
# 2026-12-05 스탯 역할 (자바 전용 STAT_ROLES — 무기 치명 0 · 민첩 치명 곡선 · 물리 힘 / 마법 마력 (치명 없음 · × magicMult) · 요구 체력 몫 · 단검 · 활 · 낫 요구 ½ + ½)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.StatRolesTest
# 2026-12-27 낚시 · 채집 · 도감 · 요리 (leisure.json — 물고기 74 · 채집 48 · 표류물 12 · 요리 12 · 고르기 · 게이지 봇 · 숙련 · 도감 보상 · 요리 재료)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.LeisureTest
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.PathfinderTest
# 2026-12-29 무한의 탑 (rules_more TOWER — 층 · 수문장 · 배율 · 테마 · 순위 (층 → 시간) · 월요일 06:00 초기화 · 층 · 순위 보상)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.TowerTest
# 2027-01-01 평타 색 (rules_more SLASH_COLOR — 2차 직업 22 · 무기 컨셉 29 · 몸통 직업 색 + 날 끝 무기 색 · 날이 묻히지 않음)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.SlashColorsTest
# 2026-12-22 보스 체력바 (BossBarView — 클로드 디자인 「보스 몹 PC」: 줄 나누기 · 채움 · 색 번갈아 · 다음 줄 · 체력 · 시간 글자 · 이름)
java -Dstdout.encoding=UTF-8 -cp "$out/main:$out/test" mmorpg.core.BossBarViewTest
