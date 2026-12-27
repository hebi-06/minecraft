package mmorpg.fabric.leisure;

import mmorpg.fabric.vanilla.VanillaFishHud;

/**
 * 2026-12-27 여가 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음 도감 컨텐츠도" — 카드: 셋 다 한 번에 · 게이지 붙잡기 · 보상 = 칭호 · 꾸미기 + 작은 영구 스탯 + 골드 · 재료 ·
 * 덤 = 전설 물고기 · 요리). 규칙 · 수치는 core {@link mmorpg.core.Leisure} (leisure.json — tools/leisure_data.py).
 * <ul>
 * <li>{@link Fishing} 낚시 (바닐라 낚싯대 + 손맛 게이지) · {@link CatchReveal} 낚은 물고기 연출 · {@link FishSchools} 물고기 떼</li>
 * <li>{@link Gathering} 채집 (섬마다 반짝이는 지점 — 꾹 눌러 캐기 · 빛나는 변종)</li>
 * <li>{@link LeisureDex} 도감 보상 · {@link LeisureStats} 도감 영구 스탯 + 음식 버프 · {@link Fisher} 항구 어부 (낚싯대 · 팔기 · 요리 · 그물)</li>
 * <li>화면: 게이지 · 채집 막대 = vanilla.VanillaFishHud (행동 막대 글자 — 화면 가운데), 도감 창 = vanilla.VanillaDexPage</li>
 * </ul>
 */
public final class LeisureSystem {
    private LeisureSystem() {}

    public static void init() {
        LeisureData.init();
        LeisureItems.init();
        Fishing.init();
        Gathering.init();
        FishSchools.init();
        LeisureStats.init();
        Fisher.init();
        LeisureCommands.init();
        VanillaFishHud.source = sp -> {
            VanillaFishHud.Frame f = Fishing.frame(sp);
            return f != null ? f : Gathering.frame(sp);
        };
    }
}
