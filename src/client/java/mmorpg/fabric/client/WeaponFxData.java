package mmorpg.fabric.client;

import java.util.Map;

/**
 * 무기 빛 알갱이 (애드온 영웅 · 초월 무기 attachable 의 fx 파티클 — RPG_RP/particles/rpg/weapon_fx) — tools/weapon_models.py 가 만듦, 손으로 고치지 않음.
 * 무기를 들고 있는 동안 무기의 fx 자리에서 초당 rate 개: 반지름 radius 공 안 아무 곳에서 바깥쪽으로 speed, 위로 accel 가속 · drag 끌림,
 * 반 크기 size 에서 수명 life 동안 줄어들어 사라짐. 색은 무작위 r 이 cuts[i] 보다 작으면 colors[i] (없으면 마지막 색).
 *
 * @param fpX  1인칭 fx 자리: 카메라 공간 (블록 — 오른쪽 +x · 위 +y · 앞 -z), 오른손 · 휘두르기 없음 · 손 시야 70
 * @param armX 3인칭 fx 자리: 오른팔 공간 (자바 모델 공간 블록 — 팔 축 기준 · 팔 회전 전, x 왼쪽 · y 아래 · z 뒤)
 */
public final class WeaponFxData {
    private WeaponFxData() {}

    public record Spec(String design, float fpX, float fpY, float fpZ, float armX, float armY, float armZ, float rate, float radius, float speed,
            float accel, float drag, float life, float size, String texture, float[] cuts, int[] colors) {}

    private static final Spec AXE_HERO_LV0 = new Spec("axe_hero_lv0", 0.76078F, 0.00979F, -1.51786F, -0.0625F, 0.67508F, -0.63846F,
            10.0F, 0.188F, 0.15F, 1.6F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xFF7417});
    private static final Spec AXE_TRANSCEND_LV0 = new Spec("axe_transcend_lv0", 0.555F, 0.13251F, -2.02861F, -0.0625F, 1.46998F, -1.1098F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xC2FFD4});
    private static final Spec BOW_HERO_LV0 = new Spec("bow_hero_lv0", 1.10878F, -0.37704F, -2.0406F, -0.06481F, 0.71445F, -0.0135F,
            10.0F, 0.313F, 0.15F, -0.8F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x53FFBC});
    private static final Spec BOW_TRANSCEND_LV0 = new Spec("bow_transcend_lv0", 1.14362F, -0.34003F, -1.95433F, -0.06278F, 0.61859F, -0.00825F,
            10.0F, 0.45F, 0.15F, 0.8F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xA0C1FF});
    private static final Spec DAGGER_HERO_LV0 = new Spec("dagger_hero_lv0", 0.73919F, -0.63261F, -1.34458F, -0.0625F, 0.19143F, 0.35895F,
            10.0F, 0.156F, 0.15F, 0.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xB97AFF});
    private static final Spec DAGGER_TRANSCEND_LV0 = new Spec("dagger_transcend_lv0", 0.70307F, -0.7487F, -1.38656F, -0.0625F, -0.16051F, 0.67876F,
            10.0F, 0.375F, 0.15F, 0.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xFFCC59});
    private static final Spec GREATSWORD_SKIN_ABYSS = new Spec("greatsword_skin_abyss", 0.72335F, 0.37279F, -1.60019F, -0.0625F, 0.81613F, -1.43839F,
            10.0F, 0.42F, 0.15F, 0.7F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x9E8FFF});
    private static final Spec GREATSWORD_TRANSCEND_LV0 = new Spec("greatsword_transcend_lv0", 0.72335F, 0.37279F, -1.60019F, -0.0625F, 0.81613F, -1.43839F,
            10.0F, 0.42F, 0.15F, 0.7F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x9ED7FF});
    private static final Spec HAMMER_HERO_LV0 = new Spec("hammer_hero_lv0", 0.71276F, 0.47558F, -1.6235F, -0.0625F, 0.80742F, -1.389F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x47FF7E});
    private static final Spec HAMMER_TRANSCEND_LV0 = new Spec("hammer_transcend_lv0", 0.74863F, 0.03663F, -1.6115F, -0.09466F, 0.83544F, -0.90717F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x7AE0FF});
    private static final Spec LANCE_HERO_LV0 = new Spec("lance_hero_lv0", 0.6814F, 0.77978F, -1.6925F, -0.0625F, 0.93069F, -2.08812F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xFF1E31});
    private static final Spec LANCE_TRANSCEND_LV0 = new Spec("lance_transcend_lv0", 0.67319F, 0.92929F, -1.70839F, -0.0625F, 0.92051F, -2.181F,
            10.0F, 0.156F, 0.15F, 0.8F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x51D3FF});
    private static final Spec SCEPTER_HERO_LV0 = new Spec("scepter_hero_lv0", 0.6828F, 0.76616F, -1.68941F, -0.0625F, 0.85419F, -1.65424F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xFFB22F});
    private static final Spec SCEPTER_TRANSCEND_LV0 = new Spec("scepter_transcend_lv0", 0.66215F, 0.9665F, -1.73485F, -0.0625F, 0.89637F, -1.89345F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xFFC85B});
    private static final Spec SCYTHE_HERO_LV0 = new Spec("scythe_hero_lv0", 0.62144F, 0.72046F, -1.84425F, -0.0625F, 1.14203F, -1.90564F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xB093FF});
    private static final Spec SCYTHE_TRANSCEND_LV0 = new Spec("scythe_transcend_lv0", 0.56476F, 0.73737F, -1.98546F, -0.0625F, 1.35122F, -1.94372F,
            10.0F, 0.18F, 0.15F, 1.4F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xAF6DFF});
    private static final Spec SHIELD_HERO_LV0 = new Spec("shield_hero_lv0", 0.87549F, -0.18702F, -1.0108F, -0.2696F, 0.26738F, 0.0F,
            10.0F, 0.188F, 0.15F, 0.8F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xFFB22F});
    private static final Spec SHIELD_TRANSCEND_LV0 = new Spec("shield_transcend_lv0", 0.88779F, -0.4308F, -0.97241F, -0.28356F, 0.51408F, 0.0F,
            10.0F, 0.297F, 0.15F, 0.2F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x35ADFF});
    private static final Spec STAFF_HERO_LV0 = new Spec("staff_hero_lv0", 1.06049F, 0.28906F, -1.74991F, -0.11197F, 0.86538F, -1.07675F,
            10.0F, 0.094F, 0.15F, 0.8F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x60FFAC});
    private static final Spec STAFF_TRANSCEND_LV0 = new Spec("staff_transcend_lv0", 0.87068F, 0.94366F, -1.89579F, -0.0625F, 0.93008F, -2.08462F,
            10.0F, 0.188F, 0.15F, 0.8F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0xFFF0C1});
    private static final Spec SWORD_HERO_LV0 = new Spec("sword_hero_lv0", 0.73654F, 0.24487F, -1.57118F, -0.0625F, 0.71715F, -0.87705F,
            10.0F, 0.25F, 0.15F, 1.6F, 1.0F, 0.9F, 0.05F, "generic_0", new float[] {}, new int[] {0x66DBFF});
    private static final Spec SWORD_TRANSCEND_LV0 = new Spec("sword_transcend_lv0", 0.69777F, 0.62097F, -1.65648F, -0.0625F, 0.83994F, -1.57344F,
            10.0F, 0.344F, 0.15F, 2.4F, 1.0F, 0.9F, 0.05F, "flame", new float[] {}, new int[] {0xFF463A});

    /** 무기 ID (rpg: 뒤) → 빛 알갱이 */
    public static final Map<String, Spec> BY_ITEM = Map.ofEntries(
            Map.entry("axe_l30_hero", AXE_HERO_LV0),
            Map.entry("axe_l35_hero", AXE_HERO_LV0),
            Map.entry("axe_l40_hero", AXE_HERO_LV0),
            Map.entry("axe_l40_transcend", AXE_TRANSCEND_LV0),
            Map.entry("axe_l45_transcend", AXE_TRANSCEND_LV0),
            Map.entry("axe_l50_transcend", AXE_TRANSCEND_LV0),
            Map.entry("axe_l55_transcend", AXE_TRANSCEND_LV0),
            Map.entry("axe_l60_transcend", AXE_TRANSCEND_LV0),
            Map.entry("bow_l30_hero", BOW_HERO_LV0),
            Map.entry("bow_l35_hero", BOW_HERO_LV0),
            Map.entry("bow_l40_hero", BOW_HERO_LV0),
            Map.entry("bow_l40_transcend", BOW_TRANSCEND_LV0),
            Map.entry("bow_l45_transcend", BOW_TRANSCEND_LV0),
            Map.entry("bow_l50_transcend", BOW_TRANSCEND_LV0),
            Map.entry("bow_l55_transcend", BOW_TRANSCEND_LV0),
            Map.entry("bow_l60_transcend", BOW_TRANSCEND_LV0),
            Map.entry("dagger_l30_hero", DAGGER_HERO_LV0),
            Map.entry("dagger_l35_hero", DAGGER_HERO_LV0),
            Map.entry("dagger_l40_hero", DAGGER_HERO_LV0),
            Map.entry("dagger_l40_transcend", DAGGER_TRANSCEND_LV0),
            Map.entry("dagger_l45_transcend", DAGGER_TRANSCEND_LV0),
            Map.entry("dagger_l50_transcend", DAGGER_TRANSCEND_LV0),
            Map.entry("dagger_l55_transcend", DAGGER_TRANSCEND_LV0),
            Map.entry("dagger_l60_transcend", DAGGER_TRANSCEND_LV0),
            Map.entry("greatsword_l40_transcend", GREATSWORD_TRANSCEND_LV0),
            Map.entry("greatsword_l45_transcend", GREATSWORD_TRANSCEND_LV0),
            Map.entry("greatsword_l50_transcend", GREATSWORD_TRANSCEND_LV0),
            Map.entry("greatsword_l55_transcend", GREATSWORD_TRANSCEND_LV0),
            Map.entry("greatsword_l60_transcend", GREATSWORD_TRANSCEND_LV0),
            Map.entry("hammer_l30_hero", HAMMER_HERO_LV0),
            Map.entry("hammer_l35_hero", HAMMER_HERO_LV0),
            Map.entry("hammer_l40_hero", HAMMER_HERO_LV0),
            Map.entry("hammer_l40_transcend", HAMMER_TRANSCEND_LV0),
            Map.entry("hammer_l45_transcend", HAMMER_TRANSCEND_LV0),
            Map.entry("hammer_l50_transcend", HAMMER_TRANSCEND_LV0),
            Map.entry("hammer_l55_transcend", HAMMER_TRANSCEND_LV0),
            Map.entry("hammer_l60_transcend", HAMMER_TRANSCEND_LV0),
            Map.entry("lance_l30_hero", LANCE_HERO_LV0),
            Map.entry("lance_l35_hero", LANCE_HERO_LV0),
            Map.entry("lance_l40_hero", LANCE_HERO_LV0),
            Map.entry("lance_l40_transcend", LANCE_TRANSCEND_LV0),
            Map.entry("lance_l45_transcend", LANCE_TRANSCEND_LV0),
            Map.entry("lance_l50_transcend", LANCE_TRANSCEND_LV0),
            Map.entry("lance_l55_transcend", LANCE_TRANSCEND_LV0),
            Map.entry("lance_l60_transcend", LANCE_TRANSCEND_LV0),
            Map.entry("scepter_l30_hero", SCEPTER_HERO_LV0),
            Map.entry("scepter_l35_hero", SCEPTER_HERO_LV0),
            Map.entry("scepter_l40_hero", SCEPTER_HERO_LV0),
            Map.entry("scepter_l40_transcend", SCEPTER_TRANSCEND_LV0),
            Map.entry("scepter_l45_transcend", SCEPTER_TRANSCEND_LV0),
            Map.entry("scepter_l50_transcend", SCEPTER_TRANSCEND_LV0),
            Map.entry("scepter_l55_transcend", SCEPTER_TRANSCEND_LV0),
            Map.entry("scepter_l60_transcend", SCEPTER_TRANSCEND_LV0),
            Map.entry("scythe_l30_hero", SCYTHE_HERO_LV0),
            Map.entry("scythe_l35_hero", SCYTHE_HERO_LV0),
            Map.entry("scythe_l40_hero", SCYTHE_HERO_LV0),
            Map.entry("scythe_l40_transcend", SCYTHE_TRANSCEND_LV0),
            Map.entry("scythe_l45_transcend", SCYTHE_TRANSCEND_LV0),
            Map.entry("scythe_l50_transcend", SCYTHE_TRANSCEND_LV0),
            Map.entry("scythe_l55_transcend", SCYTHE_TRANSCEND_LV0),
            Map.entry("scythe_l60_transcend", SCYTHE_TRANSCEND_LV0),
            Map.entry("shield_l30_hero", SHIELD_HERO_LV0),
            Map.entry("shield_l35_hero", SHIELD_HERO_LV0),
            Map.entry("shield_l40_hero", SHIELD_HERO_LV0),
            Map.entry("shield_l40_transcend", SHIELD_TRANSCEND_LV0),
            Map.entry("shield_l45_transcend", SHIELD_TRANSCEND_LV0),
            Map.entry("shield_l50_transcend", SHIELD_TRANSCEND_LV0),
            Map.entry("shield_l55_transcend", SHIELD_TRANSCEND_LV0),
            Map.entry("shield_l60_transcend", SHIELD_TRANSCEND_LV0),
            Map.entry("sword_l30_hero", SWORD_HERO_LV0),
            Map.entry("sword_l35_hero", SWORD_HERO_LV0),
            Map.entry("sword_l40_hero", SWORD_HERO_LV0),
            Map.entry("sword_l40_transcend", SWORD_TRANSCEND_LV0),
            Map.entry("sword_l45_transcend", SWORD_TRANSCEND_LV0),
            Map.entry("sword_l50_transcend", SWORD_TRANSCEND_LV0),
            Map.entry("sword_l55_transcend", SWORD_TRANSCEND_LV0),
            Map.entry("sword_l60_transcend", SWORD_TRANSCEND_LV0),
            Map.entry("wand_l30_hero", STAFF_HERO_LV0),
            Map.entry("wand_l35_hero", STAFF_HERO_LV0),
            Map.entry("wand_l40_hero", STAFF_HERO_LV0),
            Map.entry("wand_l40_transcend", STAFF_TRANSCEND_LV0),
            Map.entry("wand_l45_transcend", STAFF_TRANSCEND_LV0),
            Map.entry("wand_l50_transcend", STAFF_TRANSCEND_LV0),
            Map.entry("wand_l55_transcend", STAFF_TRANSCEND_LV0),
            Map.entry("wand_l60_transcend", STAFF_TRANSCEND_LV0));

    /** 무기 스킨 (장식 ID — cosmetics.json) → 빛 알갱이 (없으면 스킨을 든 동안 빛 알갱이 없음) */
    public static final Map<String, Spec> BY_SKIN = Map.ofEntries(
            Map.entry("abyss_greatsword", GREATSWORD_SKIN_ABYSS),
            Map.entry("classic_axe_hero", AXE_HERO_LV0),
            Map.entry("classic_axe_transcend", AXE_TRANSCEND_LV0),
            Map.entry("classic_bow_hero", BOW_HERO_LV0),
            Map.entry("classic_bow_transcend", BOW_TRANSCEND_LV0),
            Map.entry("classic_dagger_hero", DAGGER_HERO_LV0),
            Map.entry("classic_dagger_transcend", DAGGER_TRANSCEND_LV0),
            Map.entry("classic_greatsword_transcend", GREATSWORD_TRANSCEND_LV0),
            Map.entry("classic_hammer_hero", HAMMER_HERO_LV0),
            Map.entry("classic_hammer_transcend", HAMMER_TRANSCEND_LV0),
            Map.entry("classic_lance_hero", LANCE_HERO_LV0),
            Map.entry("classic_lance_transcend", LANCE_TRANSCEND_LV0),
            Map.entry("classic_scepter_hero", SCEPTER_HERO_LV0),
            Map.entry("classic_scepter_transcend", SCEPTER_TRANSCEND_LV0),
            Map.entry("classic_scythe_hero", SCYTHE_HERO_LV0),
            Map.entry("classic_scythe_transcend", SCYTHE_TRANSCEND_LV0),
            Map.entry("classic_shield_hero", SHIELD_HERO_LV0),
            Map.entry("classic_shield_transcend", SHIELD_TRANSCEND_LV0),
            Map.entry("classic_sword_hero", SWORD_HERO_LV0),
            Map.entry("classic_sword_transcend", SWORD_TRANSCEND_LV0),
            Map.entry("classic_wand_hero", STAFF_HERO_LV0),
            Map.entry("classic_wand_transcend", STAFF_TRANSCEND_LV0));
}
