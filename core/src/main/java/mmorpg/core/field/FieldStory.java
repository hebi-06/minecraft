package mmorpg.core.field;

import java.util.List;

/**
 * 2026-12-21 새 메인 이야기 서장 ~ 4장의 자리표 (NPC 33 ~ 51 · 직업 교관 job_farm · 이야기 자리 story_*): 이미 있는 건물 · 거점 · 땅 위에만 둠
 * (블록은 놓지 않음 — 이미 만든 세계의 칸은 다시 만들어지지 않으므로 새 건물은 따로). 땅 높이는 지형 (FieldTerrain.sample) 에서.
 * <ul>
 * <li>한마당: 길드장 높새 (길드 안 카운터 뒤) · 이네 · 라라 (장터 가게 4 · 5) · 하늬 · 시그 (동문 안쪽 길)</li>
 * <li>농장 섬 밀밭 마을: 출장소 직원 · 직업 교관 (마당) · 이동 공방 에이빈드 (남쪽 어귀) · 도적의 아버지 (북쪽 숲)</li>
 * <li>사막 섬: 밀수꾼 포구 (동쪽 바닷가) · 남쪽 나루 검문소 · 묻힌 유적 (벽화 · 제단) · 서쪽 포구</li>
 * <li>바다 섬: 항구의 하늬 · 부두 끝 마레 · 밀물 문 배 · 용궁 (물개 바위 — 느릿 · 용왕 · 약초 정원)</li>
 * <li>눈꽃성 · 북쪽 섬: 성문의 시그리드 · 섭정 할그림 · 고물상 니바 · 원정대 진지 · 고개</li>
 * </ul>
 */
public final class FieldStory {
    private FieldStory() {}

    public static void build(FieldTerrain t, List<FieldBuild.Piece> out, List<Blueprint.Mark> marks) {
        FieldPlan plan = t.plan();
        // ---------------------------------------------------------------- 한마당 (서장)
        FieldPlan.Site town = plan.site("town");
        if (town != null) {
            int cx = (int) Math.round(town.x());
            int cz = (int) Math.round(town.z());
            int g = FieldCamps.plotY(t, "town", plan.sea + 9);
            // 2026-12-23 한마당 (섬 전체가 마을 — FieldCapital) 이면 그 길드 · 시전 · 동문 자리
            boolean capital = FieldTerrain.treeInTown(plan);
            int wall = capital ? FieldCapital.WALL : FieldCity.WALL;
            Blueprint guild = capital ? FieldCapital.guildBlueprint(cx, cz, g) : FieldCity.guildBlueprint(cx, cz, g);
            guild.mark("npc_33", FieldCivic.GUILD_MASTER[0], FieldCivic.GUILD_MASTER[1], FieldCivic.GUILD_MASTER[2], "south");
            marks.addAll(guild.marks());
            Blueprint rice = capital ? FieldCapital.stallBlueprint(cx, cz, g, 4) : FieldCity.stallBlueprint(cx, cz, g, 4);
            rice.mark("npc_34", 2.5, 1, 1.5, "south");
            marks.addAll(rice.marks());
            Blueprint cake = capital ? FieldCapital.stallBlueprint(cx, cz, g, 5) : FieldCity.stallBlueprint(cx, cz, g, 5);
            cake.mark("npc_35", 2.5, 1, 1.5, "south");
            marks.addAll(cake.marks());
            marks.add(new Blueprint.Mark("npc_36", cx + wall - 9 + 0.5, g + 1, cz - 2 + 0.5, "west"));
            marks.add(new Blueprint.Mark("npc_37", cx + wall - 9 + 0.5, g + 1, cz + 3 + 0.5, "west"));
            marks.add(new Blueprint.Mark("story_east_gate", cx + wall - 4 + 0.5, g + 1, cz + 0.5, "east"));
        }
        // ---------------------------------------------------------------- 농장 섬 (1장)
        FieldPlan.Site ham = plan.site("hamlet_farm");
        if (ham != null) {
            int x = (int) Math.round(ham.x());
            int z = (int) Math.round(ham.z());
            int g = FieldCamps.plotY(t, "hamlet_farm", plan.sea + 3);
            marks.add(new Blueprint.Mark("npc_38", x + 3.5, g + 1, z - 2.5, "west"));
            marks.add(new Blueprint.Mark("job_farm", x - 2.5, g + 1, z - 2.5, "east"));
            marks.add(new Blueprint.Mark("npc_40", x - 3.5, g + 1, z + 9.5, "south"));
            ground(t, marks, "npc_39", x + 30, z - 68, "south");
            ground(t, marks, "story_bandit_den", x + 24, z - 76, "south");
        }
        // ---------------------------------------------------------------- 사막 섬 (2장)
        FieldPlan.Island sands = plan.island("sands");
        if (sands != null) {
            double sk = sands.radius() / 560.0; // 2026-12-22 섬 줄임 — 설계 반지름 560 에서 잰 자리
            coast(t, marks, "npc_41", sands, 20, 7, "west");
            coast(t, marks, "story_smugglers", sands, 26, 14, "west");
            coast(t, marks, "npc_42", sands, 95, 8, "north");
            coast(t, marks, "story_west_port", sands, 185, 6, "east");
            ground(t, marks, "npc_43", sands.x() - 150 * sk, sands.z() + 150 * sk, "south");
            ground(t, marks, "story_ruins_mural", sands.x() - 140 * sk, sands.z() + 162 * sk, "north");
            ground(t, marks, "story_ruins_altar", sands.x() - 122 * sk, sands.z() + 176 * sk, "north");
        }
        // ---------------------------------------------------------------- 바다 섬 (3장)
        Blueprint.Mark bjorn = find(marks, "npc_15");
        if (bjorn != null) {
            ground(t, marks, "npc_44", bjorn.x() + 5, bjorn.z() + 4, "west");
        }
        FieldPlan.Island tides = plan.island("tides");
        if (tides != null) {
            coast(t, marks, "npc_45", tides, 352, 5, "east");
            coast(t, marks, "story_tide_boat", tides, 345, 4, "east");
        }
        FieldPlan.Island seal = plan.island("seal");
        if (seal != null) {
            ground(t, marks, "npc_46", seal.x() - 10, seal.z() - 8, "north");
            ground(t, marks, "npc_47", seal.x() + 2, seal.z() + 4, "north");
            ground(t, marks, "story_garden", seal.x() - 4, seal.z() - 2, "north");
        }
        // ---------------------------------------------------------------- 눈꽃성 · 북쪽 섬 (4장)
        FieldPlan.Site snow = plan.site("snow_gate");
        if (snow != null) {
            int x = (int) Math.round(snow.x());
            int z = (int) Math.round(snow.z());
            ground(t, marks, "npc_48", x + 4, z - 6, "south");
            ground(t, marks, "npc_49", x - 6, z - 16, "south");
            ground(t, marks, "npc_50", x + 10, z - 16, "south");
        }
        FieldPlan.Island frost = plan.island("frost");
        if (frost != null) {
            double fk = frost.radius() / 600.0; // 2026-12-22 섬 줄임 — 설계 반지름 600 에서 잰 자리
            ground(t, marks, "npc_51", frost.x() + 4 * fk, frost.z() - 210 * fk, "south");
            ground(t, marks, "story_camp", frost.x(), frost.z() - 204 * fk, "south");
            ground(t, marks, "story_pass", frost.x() + 70 * fk, frost.z() - 300 * fk, "north");
        }
        // ---------------------------------------------------------------- 번개 나라 섬 (9장 「빈 이삭」)
        // 2026-12-29 산허리 물 논 (사당 길 서쪽 26칸 · 사당에서 남쪽 154칸 — 지형 표본에서 물 논이 가장 넓고 평평한 단, 숲 · 길 · 마을 밖): 공허 굴착자가 솟는 곳
        FieldPlan.Island thunder = plan.island("thunder");
        if (thunder != null) {
            double tk = thunder.radius() / 360.0;
            ground(t, marks, "ch9_paddy", thunder.x() - 26 * tk, thunder.z() + 146 * tk, "north");
        }
    }

    static Blueprint.Mark find(List<Blueprint.Mark> marks, String id) {
        for (Blueprint.Mark m : marks) if (m.id().equals(id)) return m;
        return null;
    }

    /** 땅 위 (물 · 바다면 가까운 땅 — 나선으로 24칸까지) 에 자리표 */
    static void ground(FieldTerrain t, List<Blueprint.Mark> marks, String id, double x, double z, String facing) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        for (int r = 0; r <= 24; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    t.sample(bx + dx, bz + dz, c);
                    if (!c.land() || c.hasWater()) continue;
                    marks.add(new Blueprint.Mark(id, bx + dx + 0.5, c.ground + 1, bz + dz + 0.5, facing));
                    return;
                }
            }
        }
        t.sample(bx, bz, c);
        marks.add(new Blueprint.Mark(id, bx + 0.5, Math.max(c.ground, plan(t).sea) + 1, bz + 0.5, facing));
    }

    private static FieldPlan plan(FieldTerrain t) {
        return t.plan();
    }

    /** 섬 가운데에서 각도 deg (0 = 동쪽 · 90 = 남쪽) 로 나가 바닷가 땅 끝에서 inland 칸 안쪽 */
    static void coast(FieldTerrain t, List<Blueprint.Mark> marks, String id, FieldPlan.Island is, double deg, int inland, String facing) {
        FieldTerrain.Column c = new FieldTerrain.Column();
        double a = Math.toRadians(deg);
        double ux = Math.cos(a);
        double uz = Math.sin(a);
        double last = 0;
        for (double d = 0; d < is.radius() * 1.6; d += 2) {
            t.sample((int) Math.floor(is.x() + ux * d), (int) Math.floor(is.z() + uz * d), c);
            if (c.land() && !c.hasWater()) last = d;
        }
        double d = Math.max(0, last - inland);
        ground(t, marks, id, is.x() + ux * d, is.z() + uz * d, facing);
    }
}
