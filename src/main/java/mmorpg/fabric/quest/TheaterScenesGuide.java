package mmorpg.fabric.quest;

import static mmorpg.fabric.quest.TheaterScenes.*;
import static mmorpg.fabric.quest.TheaterScenesMore.*;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.quest.Theater.Ease;
import mmorpg.fabric.quest.Theater.Prop;
import mmorpg.fabric.quest.Theater.Stage;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 2026-12-27 튜토리얼 연출 셋째 묶음 (사용자 "탈거 튜토리얼하고 꾸미기랑 3인칭 모습 보이게 하는법, 룬 갈기 룬 끼우기 튜토리얼도 추가해야함 낚시랑 채집 튜토리얼도" ·
 * "룬 뽑기도 넣어"): 글 대신 보여 주는 장면 일곱 (처음 만날 때 · 길라잡이 「연출 보기」 · /연출).
 * <ul>
 * <li>{@link TheaterScenes#MOUNT} 「탈것」 — 핫바 9번 칸 (장착한 무기) → 빈 칸 · Shift 두 번 → 늑대가 솟음 · 올라타 달림 · 다시 두 번 → 내림 · 메뉴 「탈것」 (좌 · 우클릭)</li>
 * <li>{@link TheaterScenes#COSMETIC} 「꾸미기 · 3인칭 모습」 — 메뉴 「꾸미기」 → 무기 스킨 (장착한 무기에만) · 오라 · 칭호 → 「내 모션 보기」 → F5 (뒤에서 본 내 모습)</li>
 * <li>{@link TheaterScenes#SOCKET} 「룬 끼우기」 — 메뉴 「스킬」: 가방 룬 → 빈 룬 칸 · 룬 칸 ↔ 가방 룬 바꾸기 · 룬 칸 + 빼기</li>
 * <li>{@link TheaterScenes#GRIND} 「룬 갈기 · 돌파」 — 룬술사 마법진: 룬 셋 → 기운 세 번 → 조각 · 같은 룬 둘 → 1돌 · 조각 → 뽑기권</li>
 * <li>{@link TheaterScenes#GACHA} 「룬 뽑기」 — 메뉴 「뽑기」 → 10회 → 카드 열 장이 차례로 뒤집힘 (등급 색 · 마지막 초월 빛기둥) · 천장</li>
 * <li>{@link TheaterScenes#FISHING} 「낚시」 — 던지기 · 기다림 · 「!」 우클릭 · 게이지 (Shift → · 떼면 ←, 채움) · 물고기가 튀어 오름 · 새 도감 · 어부 · 폭포 밑 전설</li>
 * <li>{@link TheaterScenes#GATHER} 「채집」 — 반짝이는 지점 · 우클릭 꾹 (막대) · 가방으로 · 빛나는 지점 세 배 · 사람마다 따로 · 도감</li>
 * </ul>
 * 길이는 TheaterScenes.length 와 같게 (끝 틱을 상수로).
 */
final class TheaterScenesGuide {
    private TheaterScenesGuide() {}

    static final int MOUNT_LEN = 330, COSMETIC_LEN = 340, SOCKET_LEN = 300, GRIND_LEN = 340, GACHA_LEN = 330, FISHING_LEN = 380, GATHER_LEN = 300;

    static final RigActor.Look FISHER = new RigActor.Look(SKIN + "fisher.png", false, null, "rpg:leisure/rod_gold", null);

    static BlockState st(String id, net.minecraft.world.level.block.Block fallback) {
        return Theater.state(id, fallback);
    }

    // ------------------------------------------------------------ 탈것

    /** 블록 늑대 (탈것 — 다리 넷 · 안장): 몸 가운데 (x, z) · 앞 = +x */
    static Group wolf(Stage st, double x, double z, List<Prop> legs) {
        Group g = new Group();
        BlockState fur = st("light_gray_concrete", Blocks.SMOOTH_STONE), dark = st("gray_concrete", Blocks.STONE), belly = st("white_concrete", Blocks.QUARTZ_BLOCK);
        g.block(st, fur, x, 0.48, z, 1.3, 0.6, 0.62, 0, 0, 0);
        g.block(st, belly, x, 0.46, z, 1.0, 0.08, 0.5, 0, 0, 0);
        g.block(st, fur, x + 0.82, 0.74, z, 0.56, 0.54, 0.56, 0, 0, 0);
        g.block(st, dark, x + 1.18, 0.78, z, 0.3, 0.24, 0.3, 0, 0, 0);
        g.block(st, st("black_concrete", Blocks.BLACKSTONE), x + 1.34, 0.94, z, 0.07, 0.07, 0.1, 0, 0, 0);
        for (int s = -1; s <= 1; s += 2) {
            g.block(st, dark, x + 0.76, 1.28, z + s * 0.17, 0.14, 0.2, 0.12, 0, 0, 0);
            g.block(st, st("yellow_concrete", Blocks.GOLD_BLOCK), x + 1.105, 1.0, z + s * 0.15, 0.02, 0.07, 0.08, 0, 0, 0);
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                Prop leg = g.block(st, dark, x + sx * 0.44, 0, z + sz * 0.19, 0.2, 0.52, 0.2, 0, 0, 0);
                legs.add(leg);
            }
        }
        Prop tail = g.block(st, fur, x - 0.86, 0.86, z, 0.5, 0.16, 0.16, 0, 0, 0);
        tail.turn(0, 0, 0, 0, 32, Ease.LINEAR);
        g.block(st, st("red_concrete", Blocks.RED_NETHER_BRICKS), x, 1.07, z, 0.72, 0.05, 0.7, 0, 0, 0);
        g.block(st, st("brown_concrete", Blocks.SPRUCE_PLANKS), x, 1.1, z, 0.56, 0.09, 0.62, 0, 0, 0);
        g.block(st, Blocks.GOLD_BLOCK.defaultBlockState(), x + 0.29, 1.12, z, 0.04, 0.12, 0.64, 0, 0, 0);
        return g;
    }

    static int mount(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.MOSS_BLOCK.defaultBlockState(), -6, 6, -3, 4, 2);
        double mx = -2.2, mz = 0.8;
        RigActor me = st.me(SWORD, mx, 0, mz, yawTo(mx, mz, 4, mz));
        Bar bar = new Bar(st, 0.0, 0.42, 2.1, 3.2, 8);
        bar.icon("rpg:leisure/midgard_leaf", 1, 12);
        bar.icon("rpg:gold_coin", 3, 13);
        bar.icon(SWORD, 8, 14);
        Prop eq = st.text("§b장착한 무기 §7(9번 칸)", bar.cx(8), bar.y + 0.28, bar.z + 0.05, 0);
        eq.show(18, 6, 0.55).hide(64, 4);
        // 빈 칸으로 (무기를 든 손을 비움)
        bar.select(0, 46);
        st.on(48, () -> {
            me.holdMain(null);
            st.sound("ui.button.click", bar.cx(0), bar.y, bar.z, 0.5, 1.4);
        });
        Prop empty = st.text("§f빈 손", bar.cx(0), bar.y + 0.28, bar.z + 0.05, 0);
        empty.show(50, 6, 0.6).hide(104, 4);
        // Shift 두 번
        double kx = 0.3, ky = 2.5, kz = 1.0;
        Prop ks = key(st, "key_shift", kx, ky, kz, 2.6, 66, 76, 112);
        ks.scale(84, 2, 2.6 * 0.82, Ease.OUT).scale(86, 4, 2.6, Ease.SMOOTH);
        st.on(84, () -> st.sound("ui.button.click", kx, ky, kz, 0.6, 1.6));
        Prop x2 = st.text("§e§l×2", kx + 1.0, ky, kz, 0);
        x2.show(78, 4, 0.9).hide(112, 4);
        // 부름: 빛 고리 → 늑대가 솟음
        double wx = 0.2, wz = mz;
        int call = 92;
        st.every(call, call + 16, 2, i -> {
            double r = 1.3 - (i - call) * 0.05;
            for (int k = 0; k < 10; k++) {
                double a = k * Math.PI / 5 + i * 0.4;
                st.fx(ParticleTypes.END_ROD, wx + Math.cos(a) * r, 0.15 + (i - call) * 0.04, wz + Math.sin(a) * r, 1, 0.01, 0.01, 0.01, 0);
            }
        });
        st.on(call, () -> {
            st.sound("block.beacon.power_select", wx, 1, wz, 0.7, 1.4);
            st.sound("entity.wolf.howl", wx, 1, wz, 0.5, 1.2);
        });
        List<Prop> legs = new ArrayList<>();
        Group wolf = wolf(st, wx, wz, legs);
        for (Prop p : wolf.ps) p.scale(0, 0, 0, Ease.LINEAR).scale(call + 10, 8, 1, Ease.BACK);
        st.on(call + 12, () -> {
            st.fx(ParticleTypes.WAX_ON, wx, 0.8, wz, 20, 0.7, 0.5, 0.5, 0.2);
            st.fx(new DustParticleOptions(0xDDE6F5, 1.0F), wx, 0.8, wz, 16, 0.8, 0.5, 0.5, 0);
            st.sound("entity.wolf.ambient", wx, 1, wz, 0.7, 1.0);
        });
        // 올라탐
        int up = call + 26;
        double ry = 1.02;
        st.on(up, () -> {
            st.walk(me, wx - 0.05, ry, wz, yawTo(0, 0, 1, 0));
            me.play("st_ride", 1F);
            st.sound("entity.horse.saddle", wx, 1, wz, 0.8, 1.1);
        });
        Prop rode = st.text("§b§l탔다!", wx, 2.7, wz, 0);
        rode.show(up + 2, 5, 0.85).hide(up + 28, 4);
        // 달림 (60틱 — 다리를 번갈아 · 흙먼지)
        int run0 = up + 24, run1 = run0 + 60;
        double dist = 3.0;
        wolf.move(run0, run1 - run0, dist, 0, 0, Ease.SMOOTH);
        for (int i = 0; i <= run1 - run0; i++) {
            double f = Ease.SMOOTH.at(i / (double) (run1 - run0));
            double bob = Math.abs(Math.sin(i * 0.5)) * 0.06;
            double px = wx - 0.05 + dist * f;
            st.on(run0 + i, () -> st.walk(me, px, ry + bob, wz, yawTo(0, 0, 1, 0)));
        }
        for (int i = run0; i < run1; i += 4) {
            boolean even = ((i - run0) / 4) % 2 == 0;
            for (int k = 0; k < legs.size(); k++) {
                double swing = ((k % 2 == 0) == even ? 28 : -28);
                legs.get(k).turn(i, 4, 0, 0, swing, Ease.SMOOTH);
            }
        }
        for (Prop leg : legs) leg.turn(run1, 4, 0, 0, 0, Ease.SMOOTH);
        st.every(run0, run1, 3, i -> {
            double f = Ease.SMOOTH.at((i - run0) / (double) (run1 - run0));
            double rx = wx - 0.7 + dist * f;
            st.fx(new DustParticleOptions(0x6E8A4A, 0.9F), rx, 0.1, wz, 3, 0.2, 0.05, 0.2, 0);
            st.fx(ParticleTypes.END_ROD, rx - 0.2, 0.5, wz, 1, 0.1, 0.1, 0.1, 0.01);
        });
        st.every(run0, run1, 10, i -> st.sound("entity.wolf.step", wx + dist * (i - run0) / (double) (run1 - run0), 0.5, wz, 0.6, 1.1));
        Prop fast = st.text("§f빠르다! §7(탄 동안은 스킬 X)", wx + dist / 2, 2.8, wz, 0);
        fast.show(run0 + 6, 6, 0.65).hide(run1, 4);
        // 내림: Shift 두 번 한 번 더
        int off = run1 + 10;
        double ex = wx + dist;
        Prop ks2 = key(st, "key_shift", ex, ky, kz, 2.6, off - 6, off, off + 26);
        ks2.scale(off + 8, 2, 2.6 * 0.82, Ease.OUT).scale(off + 10, 4, 2.6, Ease.SMOOTH);
        st.on(off + 8, () -> st.sound("ui.button.click", ex, ky, kz, 0.6, 1.6));
        for (Prop p : wolf.ps) p.scale(off + 12, 6, 0, Ease.IN);
        st.on(off + 12, () -> {
            st.walk(me, ex + 0.6, 0, wz + 0.5, yawTo(0, 0, 0, 1));
            me.play("st_stand", 1F);
            st.fx(ParticleTypes.WAX_ON, ex, 0.8, wz, 16, 0.6, 0.4, 0.4, 0.2);
            st.fx(new DustParticleOptions(0xDDE6F5, 1.0F), ex, 0.8, wz, 12, 0.7, 0.4, 0.4, 0);
            st.sound("entity.wolf.whine", ex, 1, wz, 0.6, 1.1);
        });
        // 메뉴 「탈것」 (줄 5 · 칸 2): 좌클릭 부르기 · 우클릭 고르기
        int menu = off + 34;
        Prop screen = st.panel("screen_home", 0, SCREEN_Y, SCREEN_Z, 0);
        screen.show(menu, 8, SCREEN_K);
        st.on(menu, () -> st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.2));
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(menu + 6, 4, SCREEN_K);
        double[] mb = slot(5, 2);
        int t1 = press(st, cur, menu + 10, 16, mb[0] - 2, mb[1] - 2);
        glowAt(st, mb[0], mb[1], t1, 1.1);
        label(st, "§e좌클릭 §f부르기 · 돌려보내기", mb[0] + 20, mb[1] - 28, t1 + 2, 0, 0.62);
        label(st, "§e우클릭 §f탈것 고르기", mb[0] + 20, mb[1] - 16, t1 + 14, 0, 0.62);
        cur.hide(MOUNT_LEN - 10, 4);
        int end = MOUNT_LEN;

        shots.add(shot(st, v(0.6, 2.4, 6.6), v(0.2, 2.0, 5.6), v(-0.4, 1.0, 0.8), v(-0.2, 0.9, 0.9), 44));
        shots.add(shot(st, v(-0.2, 1.25, 4.6), v(0.0, 1.15, 4.2), v(0.0, 0.55, 2.1), v(0.0, 0.5, 2.1), call - 44));
        shots.add(shot(st, v(1.6, 2.0, 5.0), v(1.0, 1.8, 4.5), v(0.2, 0.9, 0.8), v(0.2, 1.0, 0.8), run0 - call));
        shots.add(shot(st, v(2.0, 2.2, 5.6), v(4.4, 2.0, 4.8), v(1.0, 1.0, 0.8), v(3.2, 1.0, 0.8), off - run0));
        shots.add(shot(st, v(3.6, 1.9, 4.8), v(3.2, 1.8, 4.4), v(3.2, 0.9, 0.8), v(3.4, 0.9, 1.0), menu - off));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0.0, 2.0, 3.4), v(0.0, 2.3, -0.6), v(0.0, 1.95, -0.6), end - menu));

        lines.add(new Cutscene.Line(2, 44, null, "§b§l탈것\n§f무기를 들지 않고 Shift 두 번"));
        lines.add(new Cutscene.Line(44, call, "브란", "무기를 든 9번 칸에서 빈 칸으로"));
        lines.add(new Cutscene.Line(call, run0, "브란", "Shift 를 톡톡 — 탈것이 온다!"));
        lines.add(new Cutscene.Line(run0, off, "브란", "빠르다! 탄 동안은 스킬을 쓸 수 없다"));
        lines.add(new Cutscene.Line(off, menu, "브란", "Shift 두 번 한 번 더 — 내림"));
        lines.add(new Cutscene.Line(menu, end, "브란", "메뉴 「탈것」 — 좌클릭 부르기 · 우클릭 고르기"));
        return end;
    }

    // ------------------------------------------------------------ 꾸미기 · 3인칭 모습

    static int cosmetic(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), -4, 6, -3, 3, 2);
        double ax = 3.1, az = 0.7;
        RigActor me = st.me(SWORD, ax, 0, az, yawTo(ax, az, 0.5, 5));
        double k = SCREEN_K, m = 16 * P;
        Prop screen = openMenu(st, null);
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(58, 4, k);
        // 「꾸미기」 (줄 5 · 칸 6)
        double[] qb = slot(5, 6);
        int t1 = press(st, cur, 62, 18, qb[0] - 2, qb[1] - 2);
        swap(st, screen, t1 + 4, "screen_cosmetic");
        // 무기 탭 (줄 1 · 칸 2) 의 스킨 셋
        List<Prop> skins = new ArrayList<>(List.of(icon(st, "rpg:cosmetic_sakura_sword", slot(2, 0), m, t1 + 6),
                icon(st, "rpg:cosmetic_obsidian_dagger", slot(2, 1), m, t1 + 6), icon(st, "rpg:cosmetic_lava_axe", slot(2, 2), m, t1 + 6)));
        Prop tabGlow = glowAt(st, slot(1, 2)[0], slot(1, 2)[1], t1 + 6, 1);
        double[] sk = slot(2, 0);
        int t2 = press(st, cur, t1 + 12, 16, sk[0] - 2, sk[1] - 2);
        glowAt(st, sk[0], sk[1], t2, 1);
        st.on(t2 + 2, () -> {
            me.holdMain("rpg:w/sword_skin_sakura");
            st.fx(ParticleTypes.CHERRY_LEAVES, ax + 0.3, 1.2, az + 0.3, 20, 0.4, 0.5, 0.4, 0.02);
            st.fx(ParticleTypes.END_ROD, ax + 0.3, 1.2, az + 0.3, 8, 0.3, 0.4, 0.3, 0.03);
            st.sound("block.amethyst_block.chime", ax, 1, az, 0.9, 1.3);
            me.play("st_salute", 1F);
        });
        Prop note = card(st, "§d벚꽃 검 §7— §f장착한 무기 (9번 칸) 에만\n§8왼손 · 안 낀 무기는 원래 모습", ax - 0.2, 2.55, az + 0.3);
        note.show(t2 + 4, 6, 0.5).hide(t2 + 46, 4);
        // 오라 탭 (칸 5) → 별빛 오라
        int t3 = press(st, cur, t2 + 50, 14, slot(1, 5)[0] - 2, slot(1, 5)[1] - 2);
        tabGlow.move(t3, 4, px(slot(1, 5)[0], slot(1, 5)[1], 0.04)[0], px(slot(1, 5)[0], slot(1, 5)[1], 0.04)[1], SCREEN_Z + 0.04, Ease.OUT);
        for (Prop p : skins) p.hide(t3 + 2, 3);
        Prop au = icon(st, "rpg:cosmetic_star_aura", slot(2, 0), m, t3 + 4);
        icon(st, "rpg:cosmetic_sakura_aura", slot(2, 1), m, t3 + 4);
        int t4 = press(st, cur, t3 + 8, 14, sk[0] - 2, sk[1] - 2);
        glowAt(st, sk[0], sk[1], t4, 1);
        st.on(t4 + 2, () -> st.sound("block.beacon.power_select", ax, 1, az, 0.7, 1.6));
        st.every(t4 + 2, COSMETIC_LEN, 2, i -> {
            for (int j = 0; j < 3; j++) {
                double a = i * 0.25 + j * Math.PI * 2 / 3;
                st.fx(ParticleTypes.END_ROD, ax + Math.cos(a) * 0.75, 0.9 + Math.sin(i * 0.15 + j) * 0.5, az + Math.sin(a) * 0.75, 1, 0, 0, 0, 0);
            }
        });
        // 칭호 탭 (칸 6) → 머리 위 칭호
        int t5 = press(st, cur, t4 + 24, 14, slot(1, 6)[0] - 2, slot(1, 6)[1] - 2);
        au.hide(t5 + 2, 3);
        int t6 = press(st, cur, t5 + 8, 14, sk[0] - 2, sk[1] - 2);
        Prop title = st.text("§e✦ 낚시왕 ✦", ax, 2.35, az, 0);
        title.show(t6 + 2, 6, 0.6);
        st.on(t6 + 2, () -> st.sound("entity.player.levelup", ax, 1, az, 0.6, 1.6));
        // 「내 모션 보기」 (줄 5 · 칸 7)
        double[] sv = slot(5, 7);
        int t7 = press(st, cur, t6 + 22, 16, sv[0] - 2, sv[1] - 2);
        Prop sg = glowAt(st, sv[0], sv[1], t7, 1.1);
        pulse(sg, t7 + 6, k * 1.1);
        Prop on = label(st, "§a켬 §7— 3인칭에서 내 모션 · 오라가 보임", sv[0] - 20, sv[1] - 18, t7 + 2, t7 + 40, 0.6);
        Prop off = label(st, "§8(1인칭 화면을 가려서 기본은 꺼짐)", sv[0] - 20, sv[1] - 6, t7 + 10, t7 + 40, 0.55);
        // F5 → 뒤에서 본 내 모습
        int f5 = t7 + 44;
        screen.hide(f5, 6);
        cur.hide(f5, 4);
        Prop key5 = key(st, "key_f5", 0.6, 2.2, 1.0, 2.8, f5 + 2, f5 + 12, f5 + 34);
        st.on(f5 + 14, () -> {
            st.walk(me, ax, 0, az, yawTo(ax, az, ax - 0.3, az - 5));
            me.play("st_cheer", 1F);
        });
        Prop tp = st.text("§b§l3인칭 §f(F5)", ax, 2.85, az, 0);
        tp.show(f5 + 16, 6, 0.8);
        int end = COSMETIC_LEN;

        shots.add(shot(st, v(0.9, 2.4, 6.2), v(0.3, 2.15, 4.6), v(0.6, 2.05, 0), v(0.3, 2.1, -0.3), 44));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0.0, 2.0, 3.35), v(0.0, 2.3, -0.6), v(0.0, 1.95, -0.6), t2 - 44));
        shots.add(shot(st, v(1.6, 2.0, 4.6), v(1.9, 1.9, 4.4), v(1.4, 1.7, 0.0), v(1.6, 1.6, 0.2), t3 - t2));
        shots.add(shot(st, v(0.6, 2.1, 4.2), v(0.9, 2.0, 4.0), v(0.6, 1.95, -0.4), v(0.9, 1.9, -0.3), t7 - t3));
        shots.add(shot(st, v(0.6, 2.0, 3.4), v(0.8, 1.95, 3.2), v(0.8, 1.0, -0.6), v(0.9, 1.0, -0.6), f5 - t7));
        shots.add(shot(st, v(1.8, 2.3, 4.6), v(ax + 0.2, 2.1, az + 3.6), v(ax, 1.2, az), v(ax, 1.3, az), 30));
        shots.add(shot(st, v(ax + 0.3, 2.2, az + 3.4), v(ax + 0.5, 2.3, az + 3.8), v(ax, 1.3, az), v(ax, 1.4, az), end - f5 - 30));

        lines.add(new Cutscene.Line(2, 44, null, "§d§l꾸미기 · 3인칭 모습\n§f메뉴 홈 → 「꾸미기」"));
        lines.add(new Cutscene.Line(44, t2, "브란", "Shift + F → 「꾸미기」 (팔레트 단추)"));
        lines.add(new Cutscene.Line(t2, t3, "브란", "무기 스킨은 장착한 무기 (9번 칸) 에만!"));
        lines.add(new Cutscene.Line(t3, t7, "브란", "오라 · 칭호 · 등 장식도 눌러서 입는다"));
        lines.add(new Cutscene.Line(t7, f5, "브란", "「내 모션 보기」 를 켜면…"));
        lines.add(new Cutscene.Line(f5, end, "브란", "F5 — 3인칭에서 내 모습이 보인다!"));
        return end;
    }

    // ------------------------------------------------------------ 룬 끼우기

    static int socket(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), -4, 4, -3, 3, 2);
        RigActor bran = st.actor(BRAN, -2.25, 0, 0.35, yawTo(-2.25, 0.35, 0.5, 4));
        double k = SCREEN_K, m = 16 * P;
        Prop screen = openMenu(st, bran);
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(58, 4, k);
        // 「스킬」 타일 (칸 2 ~ 3 · 줄 2 ~ 4)
        int t1 = press(st, cur, 62, 20, 79, 92);
        swap(st, screen, t1 + 4, "screen_skills");
        Prop fire = icon(st, "rpg:rune_firestorm_noble", slot(1, 0), m, t1 + 6);
        Prop ice = icon(st, "rpg:rune_icelance_common", slot(1, 1), m, t1 + 6);
        double[] bagA = slot(6, 2), bagB = slot(7, 1), bagC = slot(6, 6);
        Prop volc = icon(st, "rpg:rune_volcano_rare", bagA, m, t1 + 6);
        Prop blade = icon(st, "rpg:rune_blade_hero", bagB, m, t1 + 6);
        icon(st, "rpg:rune_storm_common", slot(6, 4), m, t1 + 6);
        // ① 가방 룬 → 빈 룬 칸 (3번)
        int p1 = press(st, cur, t1 + 12, 16, bagA[0] - 2, bagA[1] - 2);
        hover(st, bagA, p1 - 2, p1 + 10);
        Prop pick = label(st, "§e고름", bagA[0], bagA[1] - 14, p1 + 1, p1 + 18, 0.6);
        double[] s3 = slot(1, 2);
        int p2 = press(st, cur, p1 + 10, 14, s3[0] - 2, s3[1] - 2);
        double[] to3 = px(s3[0], s3[1], 0.03);
        volc.toss(p2 + 1, 12, to3[0], to3[1], to3[2], 0.25);
        glowAt(st, s3[0], s3[1], p2 + 13, 1);
        st.on(p2 + 13, () -> st.sound("block.amethyst_block.place", to3[0], to3[1], 0, 0.9, 1.2));
        label(st, "§b§l3번 칸!", s3[0], s3[1] - 14, p2 + 14, p2 + 40, 0.7);
        // ② 룬 칸 ↔ 가방 룬 (서로 바꿈)
        double[] s1 = slot(1, 0);
        int p3 = press(st, cur, p2 + 44, 16, s1[0] - 2, s1[1] - 2);
        hover(st, s1, p3 - 2, p3 + 10);
        int p4 = press(st, cur, p3 + 10, 14, bagB[0] - 2, bagB[1] - 2);
        double[] w1 = px(s1[0], s1[1], 0.03), wb = px(bagB[0], bagB[1], 0.03);
        blade.toss(p4 + 1, 12, w1[0], w1[1], w1[2], 0.3);
        fire.toss(p4 + 1, 12, wb[0], wb[1], wb[2], -0.3);
        glowAt(st, s1[0], s1[1], p4 + 13, 1);
        st.on(p4 + 13, () -> st.sound("block.amethyst_block.place", w1[0], w1[1], 0, 0.9, 1.0));
        label(st, "§d§l바꿈!", (s1[0] + bagB[0]) / 2 + 20, (s1[1] + bagB[1]) / 2, p4 + 14, p4 + 40, 0.7);
        // ③ 룬 칸 + 빼기 → 가방으로
        double[] s2 = slot(1, 1), out = slot(1, 8);
        int p5 = press(st, cur, p4 + 44, 14, s2[0] - 2, s2[1] - 2);
        hover(st, s2, p5 - 2, p5 + 10);
        int p6 = press(st, cur, p5 + 10, 16, out[0] - 2, out[1] - 2);
        double[] wc = px(bagC[0], bagC[1], 0.03);
        ice.toss(p6 + 1, 14, wc[0], wc[1], wc[2], -0.4);
        st.on(p6 + 15, () -> st.sound("entity.item.pickup", wc[0], wc[1], 0, 0.7, 1.2));
        label(st, "§7빼기 → 가방", out[0] - 16, out[1] + 16, p6 + 2, p6 + 36, 0.6);
        // F → 숫자 키
        int fin = p6 + 40;
        Prop kf = key(st, "key_f", -0.9, 0.62, 0.5, 2.4, fin, fin + 10, SOCKET_LEN - 4);
        key(st, "key_1", 0.0, 0.62, 0.5, 2.4, fin + 12, fin + 22, SOCKET_LEN - 4);
        Prop nums = st.text("§f숫자 키 1 ~ 6", 0.9, 0.62, 0.5, 0);
        nums.show(fin + 14, 5, 0.6);
        st.on(fin + 24, () -> bran.play("st_cheer", 1F));
        cur.hide(fin, 4);
        int end = SOCKET_LEN;

        shots.add(shot(st, v(0.9, 2.4, 6.2), v(0.3, 2.15, 4.6), v(0, 2.05, 0), v(0, 2.1, -0.3), 44));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0.0, 2.0, 3.35), v(0, 2.3, -0.6), v(0, 1.95, -0.6), t1 - 44));
        shots.add(shot(st, v(0.0, 2.1, 3.6), v(-0.1, 2.05, 3.3), v(-0.2, 2.1, -0.6), v(-0.3, 2.1, -0.6), p3 - 6 - t1));
        shots.add(shot(st, v(-0.4, 2.2, 3.4), v(-0.5, 2.25, 3.2), v(-0.6, 2.2, -0.6), v(-0.6, 2.2, -0.6), fin - (p3 - 6)));
        shots.add(shot(st, v(0.2, 1.9, 4.6), v(0.4, 1.8, 4.8), v(-0.3, 1.2, 0.0), v(-0.3, 1.1, 0.0), end - fin));

        lines.add(new Cutscene.Line(2, 44, null, "§b§l룬 끼우기\n§f메뉴 「스킬」 의 룬 칸 여섯"));
        lines.add(new Cutscene.Line(44, t1, "브란", "Shift + F → 「스킬」"));
        lines.add(new Cutscene.Line(t1, p3 - 6, "브란", "가방의 룬을 누르고 → 빈 룬 칸을 누르면 끼움"));
        lines.add(new Cutscene.Line(p3 - 6, p5 - 6, "브란", "룬 칸 → 가방 룬을 누르면 서로 바꿈"));
        lines.add(new Cutscene.Line(p5 - 6, fin, "브란", "룬 칸을 고르고 「빼기」 → 가방으로"));
        lines.add(new Cutscene.Line(fin, end, "브란", "끼운 룬은 F → 숫자 키 1 ~ 6 으로 쓴다"));
        return end;
    }

    // ------------------------------------------------------------ 룬 갈기 · 돌파

    static int grind(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), -4, 4, -3, 3, 2);
        RigActor eiv = st.actor(EIVIND, 2.4, 0, -0.6, yawTo(2.4, -0.6, 0, 2));
        RigActor me = st.me(SWORD, -2.4, 0, 0.9, yawTo(-2.4, 0.9, 0, 0));
        double cx = 0, cz = 0.1;
        Prop circle = lay(st.panel("circle_rune", cx, 0.03, cz, 2.6 / 64 / Theater.PX));
        circle.scale(0, 0, 0, Ease.LINEAR).scale(30, 10, 2.6 / 64 / Theater.PX, Ease.BACK).spin(30, 0.8);
        st.on(30, () -> st.sound("block.beacon.activate", cx, 1, cz, 0.7, 1.4));
        // 룬 셋 → 마법진 가운데 위로
        String[] r3 = {"rpg:rune_firestorm_noble", "rpg:rune_icelance_common", "rpg:rune_storm_rare"};
        List<Prop> runes = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Prop r = st.item(Theater.model(r3[i]), ItemDisplayContext.GUI, -2.2, 1.2, 0.9, 0);
            int at = 44 + i * 6;
            r.show(at, 4, 0.5).toss(at + 2, 16, cx + (i - 1) * 0.55, 1.7, cz, 0.6).spin(at + 18, 4);
            runes.add(r);
        }
        st.on(44, () -> me.play("st_offer", 1F));
        // 기운 세 번 → 깨짐 → 조각
        int push = 80;
        for (int n = 0; n < 3; n++) {
            int at = push + n * 14;
            st.on(at, () -> {
                beam(st, new DustParticleOptions(0xB078FF, 0.9F), 2.2, 1.4, -0.6, cx, 1.7, cz, 14);
                st.fx(ParticleTypes.END_ROD, cx, 1.7, cz, 8, 0.4, 0.2, 0.2, 0.05);
                st.sound("block.amethyst_block.resonate", cx, 1.5, cz, 0.8, 1.0 + 0.2 * Math.random());
            });
            Prop num = st.text("§d§l" + (n + 1), cx, 2.35, cz, 0);
            num.show(at, 3, 0.9).hide(at + 10, 3);
            for (Prop r : runes) r.scale(at, 2, 0.6, Ease.OUT).scale(at + 2, 4, 0.5, Ease.SMOOTH);
        }
        st.on(push - 2, () -> eiv.play("cast_up", 1F));
        int brk = push + 44;
        for (Prop r : runes) r.hide(brk, 2);
        st.on(brk, () -> {
            st.fx(ParticleTypes.END_ROD, cx, 1.7, cz, 24, 0.5, 0.3, 0.3, 0.1);
            st.fx(new DustParticleOptions(0xD8A8FF, 1.2F), cx, 1.7, cz, 30, 0.6, 0.4, 0.4, 0);
            st.sound("block.glass.break", cx, 1.5, cz, 0.9, 1.2);
            st.sound("block.amethyst_cluster.break", cx, 1.5, cz, 0.9, 0.9);
        });
        List<Prop> shards = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Prop s = st.item(Theater.model("rpg:rune_shard"), ItemDisplayContext.GUI, cx, 1.7, cz, 0);
            double a = i * Math.PI / 3;
            s.show(brk, 2, 0.35).toss(brk + 1, 12, cx + Math.cos(a) * 0.9, 0.35, cz + Math.sin(a) * 0.5, 0.7).spin(brk, 9);
            shards.add(s);
        }
        Prop gotS = st.text("§d§l룬 조각 +42", cx, 2.4, cz, 0);
        gotS.show(brk + 10, 5, 0.85).hide(brk + 40, 4);
        // 돌파: 같은 룬 둘 → 1돌
        int br = brk + 46;
        for (Prop s : shards) s.move(br - 4, 8, -2.2, 0.9, 0.9, Ease.IN).hide(br + 4, 2);
        Prop ba = st.item(Theater.model("rpg:rune_blade_rare"), ItemDisplayContext.GUI, cx - 1.2, 1.6, cz, 0);
        Prop bb = st.item(Theater.model("rpg:rune_blade_rare"), ItemDisplayContext.GUI, cx + 1.2, 1.6, cz, 0);
        ba.show(br, 5, 0.5);
        bb.show(br, 5, 0.5);
        Prop same = st.text("§b같은 룬 둘", cx, 2.35, cz, 0);
        same.show(br + 4, 5, 0.7).hide(br + 26, 3);
        ba.move(br + 18, 12, cx - 0.02, 1.7, cz, Ease.IN);
        bb.move(br + 18, 12, cx + 0.02, 1.7, cz, Ease.IN).hide(br + 30, 2);
        int fl = br + 30;
        st.on(fl, () -> {
            st.fx(ParticleTypes.TOTEM_OF_UNDYING, cx, 1.6, cz, 30, 0.4, 0.4, 0.4, 0.3);
            st.fx(ParticleTypes.END_ROD, cx, 1.7, cz, 16, 0.3, 0.3, 0.3, 0.08);
            st.sound("entity.player.levelup", cx, 1.5, cz, 0.8, 1.3);
            st.sound("block.anvil.use", cx, 1.5, cz, 0.4, 1.6);
        });
        ba.scale(fl, 3, 0.8, Ease.OUT).scale(fl + 3, 6, 0.6, Ease.SMOOTH).spin(fl, fl + 40, 6);
        Prop star = st.text("§e§l★ 1돌", cx, 2.4, cz, 0);
        star.show(fl + 2, 5, 0.9).hide(fl + 44, 4);
        Prop coef = card(st, "§f같은 룬 둘 → §e1돌 §7(계수 +) · 최대 6돌\n§6영웅 이상: 3돌 특성 · 6돌 각성\n§8겹친 룬 모두 돌파 · 갈기도 한 번에", cx, 0.95, cz + 1.2);
        coef.show(fl + 6, 6, 0.5).hide(fl + 48, 4);
        ba.hide(fl + 46, 4);
        // 조각 → 뽑기권
        int tk = fl + 52;
        Prop pile = st.item(Theater.model("rpg:rune_shard"), ItemDisplayContext.GUI, cx, 1.6, cz, 0);
        pile.show(tk, 5, 0.6).spin(tk, 8);
        Prop ticket = st.item(Theater.model("rpg:rune_ticket"), ItemDisplayContext.GUI, cx, 1.7, cz, 0);
        pile.hide(tk + 16, 3);
        ticket.show(tk + 16, 6, 0.75).spin(tk + 16, 5);
        st.on(tk + 16, () -> {
            st.fx(ParticleTypes.END_ROD, cx, 1.7, cz, 14, 0.3, 0.3, 0.3, 0.06);
            st.sound("ui.toast.challenge_complete", cx, 1.5, cz, 0.6, 1.4);
        });
        Prop tl = st.text("§b§l룬 뽑기권!", cx, 2.4, cz, 0);
        tl.show(tk + 18, 5, 0.9);
        ticket.move(tk + 40, 10, -2.2, 1.2, 0.9, Ease.IN).hide(tk + 50, 3);
        st.on(tk + 52, () -> me.play("st_cheer", 1F));
        int end = GRIND_LEN;

        shots.add(shot(st, v(0.2, 2.6, 6.0), v(0.0, 2.3, 5.0), v(0, 1.2, 0), v(0, 1.3, 0), 44));
        shots.add(shot(st, v(-1.2, 2.0, 4.2), v(-0.8, 1.9, 3.8), v(-0.6, 1.5, 0.4), v(0, 1.6, 0.1), push - 44));
        shots.add(shot(st, v(0.0, 2.0, 3.6), v(0.2, 1.95, 3.3), v(0, 1.75, 0.1), v(0, 1.7, 0.1), br - push));
        shots.add(shot(st, v(0.4, 1.9, 3.2), v(0.2, 1.85, 3.0), v(0, 1.7, 0.1), v(0, 1.7, 0.1), tk - br));
        shots.add(shot(st, v(-0.4, 2.0, 3.6), v(-0.8, 2.1, 4.2), v(0, 1.7, 0.1), v(-0.6, 1.5, 0.3), end - tk));

        lines.add(new Cutscene.Line(2, 44, null, "§d§l룬 갈기 · 돌파\n§f마을의 룬술사"));
        lines.add(new Cutscene.Line(44, push, "에이빈드", "안 쓰는 룬은 이리 다오"));
        lines.add(new Cutscene.Line(push, brk + 2, "에이빈드", "기운을 세 번 밀어 넣으면…"));
        lines.add(new Cutscene.Line(brk + 2, br, "에이빈드", "룬 조각! 겹친 룬은 한 번에 모두 갈 수 있다"));
        lines.add(new Cutscene.Line(br, tk, "에이빈드", "같은 룬 둘을 합치면 돌파 — 3돌 · 6돌엔 룬마다 새 힘이"));
        lines.add(new Cutscene.Line(tk, end, "에이빈드", "조각을 모으면 룬 뽑기권!"));
        return end;
    }

    // ------------------------------------------------------------ 룬 뽑기

    static int gacha(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), -4, 4, -3, 3, 2);
        RigActor bran = st.actor(BRAN, -2.25, 0, 0.35, yawTo(-2.25, 0.35, 0.5, 4));
        double k = SCREEN_K, m = 16 * P;
        Prop screen = openMenu(st, bran);
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(58, 4, k);
        // 「뽑기」 타일 (칸 7 ~ 8)
        int t1 = press(st, cur, 62, 18, 169, 92);
        swap(st, screen, t1 + 4, "screen_gacha");
        int multi = mmorpg.core.Gacha.multi();
        icon(st, "rpg:rune_ticket", slot(4, 1), m, t1 + 6);
        icon(st, "rpg:rune_ticket", slot(4, 5), m, t1 + 6);
        label(st, "§f×1", slot(4, 2)[0], slot(4, 2)[1] + 4, t1 + 6, 0, 0.6);
        label(st, "§f×" + multi, slot(4, 6)[0], slot(4, 6)[1] + 4, t1 + 6, 0, 0.6);
        label(st, "§f상시 §7· §d한정 §7· §e스탯 뽑기", 108, 28, t1 + 8, t1 + 40, 0.6);
        int t2 = press(st, cur, t1 + 30, 16, slot(4, 5)[0] - 2, slot(4, 5)[1] - 2);
        glowAt(st, slot(4, 5)[0], slot(4, 5)[1], t2, 1.1);
        Prop yes = label(st, "§a§l네 — " + multi + "장 써서 뽑기", 108, 150, t2 + 4, t2 + 22, 0.7);
        int go = t2 + 24;
        screen.hide(go, 6);
        cur.hide(go, 4);
        // 카드 열 장: 부채꼴로 나와 차례로 뒤집힘 (마지막 = 초월)
        String[] res = {"rpg:rune_storm_common", "rpg:rune_icelance_common", "rpg:rune_volcano_rare", "rpg:rune_storm_common", "rpg:rune_blade_rare",
                "rpg:rune_frostburst_noble", "rpg:rune_icelance_common", "rpg:rune_tidalwave_hero", "rpg:rune_storm_common", "rpg:rune_meteor_transcend"};
        int[] col = {0xE6E6EE, 0xE6E6EE, 0x5A96FF, 0xE6E6EE, 0x5A96FF, 0xB46EFF, 0xE6E6EE, 0xFFA03C, 0xE6E6EE, 0xFF4848};
        List<Prop> cards = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            double x = (i % 5 - 2) * 0.72, y = i < 5 ? 2.45 : 1.45;
            Prop c = st.item(Theater.model(Mmorpg.NS + ":vui/card_back"), ItemDisplayContext.GUI, 0, 1.9, 0.2, 0);
            c.show(go + 4 + i * 2, 4, 0.55).move(go + 4 + i * 2, 8, x, y, 0.2, Ease.OUT);
            cards.add(c);
            st.on(go + 4 + i * 2, () -> st.sound("item.book.page_turn", 0, 2, 0.2, 0.4, 1.4 + Math.random() * 0.3));
        }
        int flip = go + 36;
        for (int i = 0; i < 10; i++) {
            Prop c = cards.get(i);
            int at = flip + i * (i == 9 ? 9 : 7);
            if (i == 9) at += 12;
            final int fat = at;
            final int fi = i;
            c.turn(at, 3, 270, 0, 0, Ease.IN);
            st.on(at + 3, () -> c.model(res[fi]));
            c.turn(at + 3, 3, 180, 0, 0, Ease.OUT);
            double x = (i % 5 - 2) * 0.72, y = i < 5 ? 2.45 : 1.45;
            st.on(at + 4, () -> {
                st.fx(new DustParticleOptions(col[fi], fi == 9 ? 1.6F : 1.0F), x, y, 0.3, fi >= 5 ? 14 : 6, 0.25, 0.25, 0.05, 0);
                st.sound(fi == 9 ? "ui.toast.challenge_complete" : fi == 7 ? "entity.player.levelup" : "block.amethyst_block.chime", x, y, 0.3, 0.7,
                        fi == 9 ? 1.0 : 1.2 + fi * 0.03);
            });
            if (i == 9) {
                c.scale(fat + 6, 4, 0.8, Ease.OUT);
                pulse(c, fat + 10, 0.8);
                st.every(fat + 4, fat + 40, 2, n -> {
                    st.fx(new DustParticleOptions(0xFF4848, 1.4F), x, y + (n - fat) * 0.08, 0.3, 4, 0.12, 0.05, 0.05, 0);
                    st.fx(ParticleTypes.END_ROD, x, y + 0.2, 0.3, 2, 0.3, 0.6, 0.1, 0.05);
                });
            }
        }
        int top = flip + 9 * 7 + 12 + 9;
        Prop tr = st.text("§c§l초월!", 1.44, 3.2, 0.3, 0);
        tr.show(top + 4, 5, 1.0);
        // 천장 수는 진짜 규칙 (gacha.json pity.hard — 90) 에서 (예전 글은 80 이라 틀렸음)
        Prop pity = card(st, "§6천장 23 / " + mmorpg.core.Gacha.defaultPity().hard() + " §7— 초월이 안 나와도 쌓인다\n§8뽑기권: 룬술사 조각 · 퀘스트 · 길라잡이 · 도감", 0, 0.7, 0.8);
        pity.show(top + 14, 6, 0.5);
        st.on(top + 16, () -> bran.play("st_cheer", 1F));
        int end = GACHA_LEN;

        shots.add(shot(st, v(0.9, 2.4, 6.2), v(0.3, 2.15, 4.6), v(0, 2.05, 0), v(0, 2.1, -0.3), 44));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0.0, 2.0, 3.35), v(0, 2.3, -0.6), v(0, 1.95, -0.6), go - 44));
        shots.add(shot(st, v(0.0, 2.0, 4.6), v(0.0, 2.0, 4.2), v(0, 1.95, 0.2), v(0, 1.95, 0.2), top - go));
        shots.add(shot(st, v(0.6, 2.1, 3.4), v(0.8, 2.2, 3.6), v(0.8, 1.7, 0.2), v(0.4, 1.6, 0.2), end - top));

        lines.add(new Cutscene.Line(2, 44, null, "§d§l룬 뽑기\n§f메뉴 홈 → 「뽑기」"));
        lines.add(new Cutscene.Line(44, t2, "브란", "상시 · 한정 · 스탯 뽑기 — 뽑기권으로"));
        lines.add(new Cutscene.Line(t2, go, "브란", "1회 · " + multi + "회 — 고르고 「네」"));
        lines.add(new Cutscene.Line(go, top, "브란", "카드가 뒤집힌다 — 색이 곧 등급!"));
        lines.add(new Cutscene.Line(top, end, "브란", "천장이 있어 언젠가는 초월이 온다"));
        return end;
    }

    // ------------------------------------------------------------ 낚시

    static int fishing(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.MOSS_BLOCK.defaultBlockState(), -6, 0, -3, 4, 2);
        // 물: 물결이 흐르는 도트 판 (water_sea — 96 × 128 · 8 장면 움직임) 을 바닥에 눕힘 = 6 × 8 칸 (x 0 ~ 6 · z −3 ~ 5).
        // 블록 표시는 물을 그리지 않고, 색유리는 칸마다 테두리가 보여 바닥 타일 같았음 · 방의 검은 바닥 (윗면 −0.02) 보다 높게 (0.02)
        lay(st.panel("water_sea", 3, 0.02, 1, 6.0 / 96 / Theater.PX));
        double mx = -0.5, mz = 0.4;
        RigActor me = st.me("rpg:leisure/rod_wood", mx, 0, mz, yawTo(mx, mz, 4, mz));
        // 던짐 → 찌
        double bx = 2.7, bz = mz, by = 0.01; // 물 판 (윗면 0.05) 위로 붉은 몸이 조금 보이게
        st.on(40, () -> me.play("cast", 1F));
        Prop bobT = st.block(st("white_concrete", Blocks.QUARTZ_BLOCK), mx + 0.9, 1.7, mz, 0.12, 0.08, 0.12);
        Prop bobB = st.block(st("red_concrete", Blocks.RED_NETHER_BRICKS), mx + 0.9, 1.62, mz, 0.12, 0.08, 0.12);
        bobT.scale(0, 0, 0, Ease.LINEAR).scale(44, 2, 1, Ease.LINEAR).toss(44, 14, bx, by + 0.08, bz, 1.2);
        bobB.scale(0, 0, 0, Ease.LINEAR).scale(44, 2, 1, Ease.LINEAR).toss(44, 14, bx, by, bz, 1.2);
        st.on(44, () -> st.sound("entity.fishing_bobber.throw", mx, 1.5, mz, 0.8, 1.0));
        st.on(58, () -> {
            st.fx(ParticleTypes.SPLASH, bx, 0.08, bz, 14, 0.2, 0.05, 0.2, 0.1);
            st.sound("entity.fishing_bobber.splash", bx, 0.2, bz, 0.6, 1.2);
            me.play("st_fish", 1F);
        });
        // 줄 (낚싯대 끝 → 찌)
        st.every(58, 262, 3, i -> beam(st, new DustParticleOptions(0xEEEEEE, 0.35F), mx + 1.0, 1.75, mz, bx, 0.06, bz, 10));
        // 물고기가 다가오는 물결 → 입질
        st.every(70, 108, 3, i -> {
            double f = (i - 70) / 38.0;
            st.fx(ParticleTypes.FISHING, bx + 2.2 * (1 - f), 0.08, bz - 1.2 * (1 - f), 2, 0.05, 0, 0.05, 0);
        });
        int bite = 110;
        bobT.move(bite, 2, bx, by - 0.04, bz, Ease.IN).move(bite + 4, 3, bx, by + 0.06, bz, Ease.OUT);
        bobB.move(bite, 2, bx, by - 0.12, bz, Ease.IN).move(bite + 4, 3, bx, by - 0.02, bz, Ease.OUT);
        st.on(bite, () -> {
            st.fx(ParticleTypes.SPLASH, bx, 0.08, bz, 12, 0.25, 0.05, 0.25, 0.15);
            st.fx(ParticleTypes.BUBBLE_POP, bx, 0.08, bz, 6, 0.2, 0.05, 0.2, 0.02);
            st.sound("block.note_block.bell", bx, 1, bz, 0.9, 1.7);
        });
        Prop ex = st.panel("fish_bite", bx, 0.9, bz, 0);
        ex.show(bite, 3, 3.0).hide(bite + 22, 3);
        pulse(ex, bite + 4, 3.0);
        key(st, "mouse_r", mx + 0.2, 2.5, mz + 0.3, 2.6, bite + 4, bite + 14, bite + 28);
        // 게이지 (Shift → · 떼면 ←, 물고기가 칸 안이면 채움이 오름)
        int g0 = 132, g1 = 262;
        double gx = 0.9, gy = 2.55, gz = 1.4, gk = 3.4 / 184 / Theater.PX, upx = gk * Theater.PX;
        Prop track = st.panel("fish_track", gx, gy, gz, 0);
        track.show(g0, 6, gk);
        Prop zone = st.panel("fish_zone", gx, gy, gz + 0.02, 0);
        zone.show(g0 + 2, 6, gk);
        Prop fish = st.panel("fish_fish", gx, gy, gz + 0.04, 0);
        fish.show(g0 + 2, 6, gk);
        Prop frame = st.panel("fish_prog", gx, gy - 12 * upx, gz, 0);
        frame.show(g0, 6, gk);
        Prop fill = st.panel("fish_fill_3", gx, gy - 12 * upx, gz + 0.02, 0);
        fill.show(g0 + 2, 6, gk);
        st.on(g0, () -> me.play("st_reel", 1F));
        double prog = 0.3;
        int lastStep = 3;
        double zoneX = -30;
        List<int[]> held = new ArrayList<>();
        int holdFrom = -1;
        for (int t = g0; t <= g1; t += 2) {
            double u = t - g0;
            double fishX = 44 * Math.sin(u * 0.06) + 16 * Math.sin(u * 0.17 + 1);
            double want = fishX;
            boolean push = want > zoneX + 2;
            zoneX += push ? 3.2 : -2.6;
            zoneX = Math.max(-67, Math.min(67, zoneX));
            if (push && holdFrom < 0) holdFrom = t;
            if (!push && holdFrom >= 0) {
                held.add(new int[] {holdFrom, t});
                holdFrom = -1;
            }
            boolean in = Math.abs(fishX - zoneX) < 20;
            prog = Math.max(0, Math.min(1, prog + (in ? 0.018 : -0.012)));
            if (t >= g1 - 6) prog = 1;
            fish.move(t, 2, gx + fishX * upx, gy, gz + 0.04, Ease.LINEAR);
            zone.move(t, 2, gx + zoneX * upx, gy, gz + 0.02, Ease.LINEAR);
            int step = (int) Math.round(prog * 10);
            if (step != lastStep) {
                final int s = step;
                st.on(t, () -> fill.model(Mmorpg.NS + ":theater/fish_fill_" + s));
                lastStep = step;
            }
            double jig = Math.sin(u * 0.7) * 0.05;
            bobT.move(t, 2, bx + jig, by + 0.08, bz + fishX * 0.004, Ease.LINEAR);
            bobB.move(t, 2, bx + jig, by, bz + fishX * 0.004, Ease.LINEAR);
        }
        if (holdFrom >= 0) held.add(new int[] {holdFrom, g1});
        Prop sk = st.panel("key_shift", gx, gy + 0.55, gz, 0);
        sk.show(g0 + 4, 4, 2.4);
        for (int[] h : held) {
            sk.scale(h[0], 2, 2.4 * 0.82, Ease.OUT).scale(h[1], 3, 2.4, Ease.SMOOTH);
        }
        sk.hide(g1, 4);
        // 게이지 판이 커서 (카메라가 멂) 설명 글자도 크게 — 0.6 은 영상에서 거의 안 읽힘
        Prop how = st.text("§fShift §7= 초록 칸 → §8· §7떼면 ←", gx, gy + 1.0, gz, 0);
        how.show(g0 + 6, 6, 1.15).hide(g0 + 70, 4);
        Prop how2 = st.text("§a물고기를 칸 안에 §7— 아래 막대가 차오름", gx, gy + 1.0, gz, 0);
        how2.show(g0 + 74, 6, 1.15).hide(g1, 4);
        st.every(g0, g1, 6, i -> {
            st.fx(ParticleTypes.SPLASH, bx, 0.08, bz, 4, 0.2, 0.05, 0.2, 0.08);
            if (i % 12 == 0) st.sound("entity.fishing_bobber.retrieve", bx, 0.5, bz, 0.4, 1.1);
        });
        for (Prop p : List.of(track, zone, fish, frame, fill)) p.hide(g1 + 2, 4);
        // 낚음: 물고기가 튀어 오름 (희귀 — 파란 빛)
        int c = g1 + 2;
        bobT.hide(c, 2);
        bobB.hide(c, 2);
        Prop catchP = st.item(Theater.model("rpg:leisure/tides_red_seabream"), ItemDisplayContext.FIXED, bx, 0.1, bz, 0);
        catchP.show(c, 2, 0.4).toss(c, 14, 0.9, 1.75, 1.6, 1.6).scale(c, 14, 1.0, Ease.OUT).spin(c, c + 14, 50).turn(c + 14, 2, 0, 0, 0, Ease.LINEAR);
        catchP.outline(0x5A96FF);
        st.on(c, () -> {
            st.fx(ParticleTypes.SPLASH, bx, 0.1, bz, 30, 0.4, 0.1, 0.4, 0.35);
            st.sound("entity.player.splash", bx, 0.5, bz, 0.7, 1.2);
            me.play("st_cheer", 1F);
        });
        st.every(c, c + 30, 2, i -> st.fx(new DustParticleOptions(0x5A96FF, 1.2F), bx, 0.2 + (i - c) * 0.12, bz, 4, 0.12, 0.08, 0.12, 0));
        st.on(c + 14, () -> {
            st.fx(ParticleTypes.END_ROD, 0.9, 1.75, 1.6, 10, 0.3, 0.3, 0.3, 0.04);
            st.sound("entity.player.levelup", 0.9, 1.75, 1.6, 0.8, 1.4);
        });
        Prop name = card(st, "§9§l참돔 §f42.3cm\n§e✦ 새 도감!", 0.9, 2.5, 1.6);
        name.show(c + 16, 5, 0.85).hide(c + 40, 4); // 카메라가 멀어 0.55 는 작았음
        catchP.move(c + 34, 6, mx, 1.0, mz, Ease.IN).hide(c + 40, 2);
        // 어부 (낚싯대 · 팔기 · 요리)
        int fz = c + 42;
        RigActor fisher = st.actor(FISHER, -3.2, 0, -0.6, yawTo(-3.2, -0.6, 0, 3));
        st.on(fz, () -> fisher.play("st_offer", 1F));
        Prop fc = card(st, "§b어부 §7— §f낚싯대 · 팔기 · 요리 · 로키의 그물\n§8항구마다 뱃사공 곁", -3.0, 2.45, -0.2);
        fc.show(fz + 2, 6, 0.7).hide(fz + 38, 4);
        Prop legend = card(st, "§6폭포 밑 웅덩이에는 전설이…\n§8낚시 숙련 Lv.20", 1.6, 2.2, 0.4);
        legend.show(fz + 42, 6, 0.8);
        st.every(fz + 42, FISHING_LEN, 4, i -> st.fx(new DustParticleOptions(0xFFD24A, 0.9F), 3.4, 0.1, -0.8, 3, 0.4, 0.05, 0.4, 0));
        int end = FISHING_LEN;

        shots.add(shot(st, v(-2.4, 2.4, 5.4), v(-1.6, 2.0, 4.6), v(1.0, 0.6, 0.4), v(1.4, 0.5, 0.4), 58));
        shots.add(shot(st, v(-1.6, 1.9, 3.6), v(-1.2, 1.7, 3.2), v(bx, 0.2, bz), v(bx, 0.1, bz), bite + 20 - 58));
        shots.add(shot(st, v(0.6, 2.4, 6.2), v(0.8, 2.5, 6.0), v(0.9, 2.2, 1.2), v(0.9, 2.3, 1.2), g1 - (bite + 20)));
        shots.add(shot(st, v(-0.6, 1.9, 4.6), v(-0.2, 1.9, 4.4), v(0.9, 1.5, 1.4), v(0.9, 1.7, 1.6), fz - g1));
        shots.add(shot(st, v(-1.2, 2.1, 4.6), v(-0.4, 2.1, 5.2), v(-2.4, 1.4, -0.4), v(1.4, 1.0, 0.0), end - fz));

        lines.add(new Cutscene.Line(2, 40, null, "§b§l낚시\n§f물가에서 낚싯대를 우클릭"));
        lines.add(new Cutscene.Line(40, bite, "어부", "던지고 기다린다 — 물고기 떼 근처는 빨리 문다"));
        lines.add(new Cutscene.Line(bite, g0, "어부", "「!」 — 지금 우클릭!"));
        lines.add(new Cutscene.Line(g0, g0 + 70, "어부", "Shift 를 누르면 초록 칸이 → · 떼면 ←"));
        lines.add(new Cutscene.Line(g0 + 70, g1, "어부", "물고기를 칸 안에 두면 아래 막대가 차오른다"));
        lines.add(new Cutscene.Line(g1, fz, "어부", "낚았다! 크기 · 새 도감"));
        lines.add(new Cutscene.Line(fz, fz + 40, "어부", "낚싯대 · 팔기 · 요리는 항구의 나에게"));
        lines.add(new Cutscene.Line(fz + 40, end, "어부", "폭포 밑에는… 전설이 산다더군"));
        return end;
    }

    // ------------------------------------------------------------ 채집

    static int gather(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.MOSS_BLOCK.defaultBlockState(), -5, 5, -3, 3, 2);
        double ax = 0.6, az = 0.0, bx = 2.6, bz = -0.6;
        Prop na = st.item(Theater.model("rpg:leisure/node_midgard_leaf"), ItemDisplayContext.FIXED, ax, 0.7, az, 1.4).billboard();
        Prop nb = st.item(Theater.model("rpg:leisure/node_midgard_dew_mushroom"), ItemDisplayContext.FIXED, bx, 0.7, bz, 1.4).billboard();
        nb.outline(0xFFD24A);
        st.every(0, GATHER_LEN, 6, i -> {
            st.fx(ParticleTypes.WAX_ON, ax, 0.8, az, 1, 0.4, 0.4, 0.3, 0.02);
            st.fx(ParticleTypes.END_ROD, bx, 0.9, bz, 1, 0.4, 0.4, 0.3, 0.01);
        });
        RigActor me = st.me(null, -2.8, 0, 0.6, yawTo(-2.8, 0.6, ax, az)); // 빈 손으로 캠 (칼로 찌르는 것처럼 안 보이게)
        stroll(st, me, -2.8, 0.6, ax - 0.9, az + 0.4, 30, 22);
        face(st, me, ax - 0.9, az + 0.4, ax, az, 54);
        // 우클릭 꾹 → 막대
        int h0 = 60, h1 = 100;
        Prop mk = key(st, "mouse_r", ax - 0.9, 2.45, az + 0.6, 2.6, h0 - 4, h0, h1 + 6);
        mk.scale(h0 + 6, 2, 2.6 * 0.82, Ease.OUT).scale(h1, 3, 2.6, Ease.SMOOTH);
        Prop hold = st.text("§e§l꾹", ax - 0.2, 2.45, az + 0.6, 0);
        hold.show(h0 + 2, 4, 0.8).hide(h1, 3);
        st.on(h0, () -> me.play("st_reach", 1F));
        double gk = 1.6 / 124 / Theater.PX;
        Prop gf = st.panel("gbar_frame", ax, 1.75, az + 0.3, 0);
        gf.show(h0, 4, gk);
        Prop gb = st.panel("gbar_fill_0", ax, 1.75, az + 0.32, 0);
        gb.show(h0, 4, gk);
        for (int s = 1; s <= 10; s++) {
            final int fs = s;
            st.on(h0 + s * 4, () -> {
                gb.model(Mmorpg.NS + ":theater/gbar_fill_" + fs);
                st.fx(new DustParticleOptions(0x7FD36E, 0.8F), ax, 0.6, az, 3, 0.25, 0.2, 0.25, 0);
            });
        }
        st.every(h0, h1, 8, i -> st.sound("block.grass.hit", ax, 0.5, az, 0.6, 1.2));
        gf.hide(h1 + 2, 3);
        gb.hide(h1 + 2, 3);
        na.scale(h1, 4, 0, Ease.IN);
        st.on(h1, () -> {
            st.fx(ParticleTypes.HAPPY_VILLAGER, ax, 0.7, az, 10, 0.4, 0.3, 0.4, 0);
            st.fx(ParticleTypes.WAX_ON, ax, 0.7, az, 8, 0.3, 0.3, 0.3, 0.1);
            st.sound("block.grass.break", ax, 0.5, az, 0.8, 1.1);
        });
        Prop leaf = st.item(Theater.model("rpg:leisure/midgard_leaf"), ItemDisplayContext.GUI, ax, 0.8, az, 0);
        leaf.show(h1, 3, 0.5).toss(h1 + 2, 12, ax - 0.9, 1.1, az + 0.4, 0.8).hide(h1 + 14, 2);
        st.on(h1 + 14, () -> st.sound("entity.item.pickup", ax - 0.9, 1, az + 0.4, 0.7, 1.2));
        Prop plus = st.text("§a+1 §f세계수 잎", ax - 0.9, 2.2, az + 0.4, 0);
        plus.show(h1 + 14, 4, 0.7).hide(h1 + 34, 4);
        // 빛나는 지점 = 세 배
        int g0 = 130;
        Prop glowL = st.text("§e빛나는 지점 = 세 배!", bx, 2.0, bz, 0);
        glowL.show(g0 - 6, 6, 0.7).hide(g0 + 60, 4);
        stroll(st, me, ax - 0.9, az + 0.4, bx - 0.9, bz + 0.4, g0, 20);
        face(st, me, bx - 0.9, bz + 0.4, bx, bz, g0 + 21);
        int q0 = g0 + 26, q1 = q0 + 34;
        st.on(q0, () -> me.play("st_reach", 1F));
        Prop gf2 = st.panel("gbar_frame", bx, 1.75, bz + 0.3, 0);
        gf2.show(q0, 4, gk);
        Prop gb2 = st.panel("gbar_fill_0", bx, 1.75, bz + 0.32, 0);
        gb2.show(q0, 4, gk);
        for (int s = 1; s <= 10; s++) {
            final int fs = s;
            st.on(q0 + s * 3, () -> gb2.model(Mmorpg.NS + ":theater/gbar_fill_" + fs));
        }
        gf2.hide(q1 + 2, 3);
        gb2.hide(q1 + 2, 3);
        nb.scale(q1, 4, 0, Ease.IN);
        st.on(q1, () -> {
            st.fx(ParticleTypes.TOTEM_OF_UNDYING, bx, 0.8, bz, 20, 0.4, 0.4, 0.4, 0.25);
            st.fx(ParticleTypes.END_ROD, bx, 0.8, bz, 10, 0.3, 0.3, 0.3, 0.05);
            st.sound("entity.player.levelup", bx, 0.5, bz, 0.7, 1.5);
        });
        for (int i = 0; i < 3; i++) {
            Prop f = st.item(Theater.model("rpg:leisure/midgard_dew_mushroom"), ItemDisplayContext.GUI, bx, 0.8, bz, 0);
            f.show(q1 + i * 3, 3, 0.45).toss(q1 + 2 + i * 3, 12, bx - 0.9, 1.1, bz + 0.4, 0.9).hide(q1 + 14 + i * 3, 2);
        }
        Prop plus3 = st.text("§e§l+3", bx - 0.9, 2.2, bz + 0.4, 0);
        plus3.show(q1 + 16, 4, 0.9).hide(q1 + 40, 4);
        // 세 번째 장면 카메라 (0.8, 1.8, 3.0 → 빛나는 지점) 의 오른쪽 위 — 화면 안에 다 들어옴 (+3 글자와 안 겹침)
        Prop info = card(st, "§7지점은 사람마다 따로 §8· §7캔 지점은 잠시 뒤 다시\n§7섬마다 다른 채집물 §8· §7낮 · 밤에만 피는 것도", 3.15, 2.45, 0.6);
        info.show(q1 + 20, 6, 0.45).hide(240, 4);
        // 도감
        Prop screen = st.panel("screen_dex", 0, SCREEN_Y, SCREEN_Z, 0);
        screen.show(242, 8, SCREEN_K);
        st.on(242, () -> st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.2));
        double m = 16 * P;
        icon(st, "rpg:leisure/midgard_leaf", slot(1, 1), m, 248);
        icon(st, "rpg:leisure/midgard_dew_mushroom", slot(1, 2), m, 252);
        glowAt(st, slot(1, 2)[0], slot(1, 2)[1], 254, 1);
        label(st, "§b도감에 기록 §7— 모으면 칭호 · 영구 스탯", 108, 26, 256, 0, 0.6);
        int end = GATHER_LEN;

        shots.add(shot(st, v(-0.6, 2.6, 5.8), v(-0.2, 2.2, 5.0), v(0.6, 0.8, 0.0), v(0.8, 0.7, 0.0), 54));
        shots.add(shot(st, v(-1.4, 1.7, 3.2), v(-1.2, 1.6, 3.0), v(ax, 1.0, az), v(ax, 1.0, az), g0 - 54));
        shots.add(shot(st, v(0.4, 1.9, 3.4), v(0.8, 1.8, 3.0), v(bx, 1.0, bz), v(bx, 1.0, bz), 242 - g0));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0.0, 2.0, 3.4), v(0, 2.3, -0.6), v(0, 1.95, -0.6), end - 242));

        lines.add(new Cutscene.Line(2, 30, null, "§a§l채집\n§f섬 곳곳의 반짝이는 지점"));
        lines.add(new Cutscene.Line(30, h0, "브란", "반짝이는 풀 · 꽃 · 바위 · 수정을 찾아라"));
        lines.add(new Cutscene.Line(h0, h1 + 4, "브란", "우클릭을 꾹 — 막대가 차면 캔다"));
        lines.add(new Cutscene.Line(h1 + 4, g0, "브란", "가방으로 쏙!"));
        lines.add(new Cutscene.Line(g0, q1 + 20, "브란", "빛나는 지점은 세 배!"));
        lines.add(new Cutscene.Line(q1 + 20, 242, "브란", "지점은 사람마다 따로 — 잠시 뒤 다시 생긴다"));
        lines.add(new Cutscene.Line(242, end, "브란", "모은 것은 도감에 — 모으면 칭호 · 영구 스탯"));
        return end;
    }
}
