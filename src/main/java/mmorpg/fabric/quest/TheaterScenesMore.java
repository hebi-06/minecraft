package mmorpg.fabric.quest;

import static mmorpg.fabric.quest.TheaterScenes.*;

import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.quest.Theater.Ease;
import mmorpg.fabric.quest.Theater.Prop;
import mmorpg.fabric.quest.Theater.Stage;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 2026-12-24 (3) 튜토리얼 연출 둘째 묶음 (사용자 "ㅇㅇ 다른것도 같은 방식으로 하자" — 그림 안내서의 나머지 쪽도 글 대신 장면으로):
 * <ul>
 * <li>{@link TheaterScenes#RUNES} 「룬 · 직업 스킬」 — 공중 핫바: F → 칸이 룬으로 · 1 · 2 → 불 · 얼음 룬 (속성 색 숫자) · 칸의 남은 초 · F → 일반 · 우클릭 · Q 직업 스킬 ·
 * 키 여섯 · 메뉴 「스킬」 에서 가방의 룬을 누르면 룬 칸에</li>
 * <li>{@link TheaterScenes#RUNESMITH} 「룬술사」 — 에이빈드에게 룬 셋 → 마법진 · 갈림 → 룬 조각 → 룬 뽑기권</li>
 * <li>{@link TheaterScenes#STATS} 「스탯 · 스탯 트리」 — 메뉴 「스탯」 → + (1점) · Shift + (5점) → 「스탯 트리」 → 칸이 열림</li>
 * <li>{@link TheaterScenes#BOARD} 「의뢰 게시판」 — 게시판 우클릭 → 의뢰 고르기 · 받기 → 허수아비 0 → 12 → 보상 · 반복 의뢰 10분</li>
 * <li>{@link TheaterScenes#TRAVEL} 「이동」 — 빛나는 돌 → 섬 지도 · 핀 → 슝 · 메뉴 「이동」 · 항구 뱃사공 → 세계 지도 (검은 섬 = 잠김) → 배</li>
 * <li>{@link TheaterScenes#BOSS} 「보스 제단」 — 파티가 원 안 · 도전 → 결계 · 보스가 솟음 · 숫자 색 · 빨간 바닥 피하기 · 쓰러뜨림 · 보상 · 재사용 대기는 사람마다</li>
 * <li>{@link TheaterScenes#MARKET} 「장터 · 뽑기 · 창고」 — 메뉴 홈의 장터 (사고팔기) · 뽑기 (1회 → 영웅 룬) · 창고 (큰 상자 · 골드로 늘림)</li>
 * </ul>
 * 화면 그림은 tools/theater_assets.py (메뉴 창 그림 · 게임 화면 사진 · 세계 지도). 길이는 {@link TheaterScenes#length} 와 같게.
 */
final class TheaterScenesMore {
    private TheaterScenesMore() {}

    static final RigActor.Look EIVIND = new RigActor.Look(SKIN + "eivind.png", false, null, null, null);
    static final RigActor.Look FERRY = new RigActor.Look(SKIN + "citizen_c.png", false, null, null, null);
    static final RigActor.Look STRANGER = new RigActor.Look(SKIN + "citizen_d.png", false, null, "rpg:bow_gold_l10", null);
    static final RigActor.Look ALLY = new RigActor.Look(SKIN + "citizen_b.png", false, null, "rpg:axe_gold_l10", null);
    static final String SWORD = "rpg:sword_gold_l10";
    /** 글자 판 바탕 (사람 창 카드와 같음) */
    static final int CARD = 0xC0141824;

    // ------------------------------------------------------------ 도움

    /** 걸음: (x0, z0) → (x1, z1) 를 ticks 틱 동안 (틱마다 자리 — 다리를 저음) */
    static void stroll(Stage st, RigActor a, double x0, double z0, double x1, double z1, int at, int ticks) {
        float yaw = yawTo(x0, z0, x1, z1);
        for (int i = 0; i <= ticks; i++) {
            double f = i / (double) ticks;
            double x = x0 + (x1 - x0) * f, z = z0 + (z1 - z0) * f;
            st.on(at + i, () -> st.walk(a, x, 0, z, yaw));
        }
    }

    /** 배우가 (tx, tz) 를 봄 (그 자리 그대로) */
    static void face(Stage st, RigActor a, double x, double z, double tx, double tz, int at) {
        st.on(at, () -> st.walk(a, x, 0, z, yawTo(x, z, tx, tz)));
    }

    /** 키 그림이 나와 (at) 눌리고 (press) 사라짐 (gone) */
    static Prop key(Stage st, String name, double x, double y, double z, double k, int at, int press, int gone) {
        Prop p = st.panel(name, x, y, z, 0);
        p.show(at, 6, k);
        p.scale(press, 2, k * 0.82, Ease.OUT).scale(press + 2, 4, k, Ease.SMOOTH);
        p.hide(gone, 4);
        st.on(press, () -> st.sound("ui.button.click", x, y, z, 0.6, 1.5));
        return p;
    }

    /** 화살표를 화면의 (ix, iy) 로 (from 틱부터 dur 틱) 옮겨 누름 — 누른 틱 */
    static int press(Stage st, Prop cur, int from, int dur, double ix, double iy) {
        double[] c = tip(ix + 2, iy + 2);
        cur.move(from, dur, c[0], c[1], c[2], Ease.SMOOTH);
        int at = from + dur + 2;
        click(st, cur, at, ix + 2, iy + 2, SCREEN_K);
        return at;
    }

    /** 화면 그림을 바꿈 (넘기는 소리) */
    static void swap(Stage st, Prop screen, int at, String name) {
        st.on(at, () -> {
            screen.model(Mmorpg.NS + ":theater/" + name);
            st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.0);
        });
    }

    /** 칸 위의 흰 빛 (on ~ off) */
    static void hover(Stage st, double[] s, int on, int off) {
        double[] w = px(s[0], s[1], 0.05);
        Prop h = st.panel("hover", w[0], w[1], w[2], 0);
        h.scale(on, 0, SCREEN_K, Ease.LINEAR).scale(off, 0, 0, Ease.LINEAR);
    }

    /** 칸의 금빛 테 (크기 몫 scale) */
    static Prop glowAt(Stage st, double ix, double iy, int at, double scale) {
        double[] w = px(ix, iy, 0.04);
        Prop g = st.panel("glow", w[0], w[1], w[2], 0);
        g.show(at, 5, SCREEN_K * scale);
        return g;
    }

    /** 화면 위 글자 (gone 0 = 끝까지) */
    static Prop label(Stage st, String s, double ix, double iy, int at, int gone, double k) {
        double[] w = px(ix, iy, 0.14);
        Prop p = st.text(s, w[0], w[1], w[2], 0);
        p.show(at, 6, k);
        if (gone > 0) p.hide(gone, 4);
        return p;
    }

    /** 바탕이 있는 글자 판 */
    static Prop card(Stage st, String s, double x, double y, double z) {
        Prop p = st.text(s, x, y, z, 0);
        if (p.e instanceof TextDisplayElement t) t.setBackground(CARD);
        return p;
    }

    /** 판을 바닥에 눕힘 (그림이 위를 봄 — 그림 위쪽이 안쪽) */
    static Prop lay(Prop p) {
        p.rot.base[1] = -90F;
        p.refresh();
        return p;
    }

    /** 몸 방향 (도) 을 처음부터 */
    static Prop yaw(Prop p, double deg) {
        p.rot.base[0] = (float) deg;
        p.refresh();
        return p;
    }

    /**
     * 피해 숫자 (게임과 같은 도트 숫자 · 색 규칙 DamageNumbers.ruleColor — 흰색 · 치명타 노랑 · 속성은 제 색 · 속성 치명타는 짙게): at 틱에 튀어나와 떠오르고 사라짐
     */
    static Prop dmg(Stage st, String n, boolean crit, String el, double x, double y, double z, int at) {
        int rgb = mmorpg.fabric.DamageNumbers.ruleColor(crit, el);
        double k = crit ? 1.3 : 0.95;
        Prop p = st.textOf(mmorpg.fabric.DamageNumbers.colored(null, n, rgb, crit), x, y, z, 0);
        p.show(at, 4, k).move(at, 22, x, y + 0.55, z, Ease.OUT).hide(at + 22, 5);
        if (crit) pulse(p, at + 4, k);
        return p;
    }

    /** 두 점 사이 파티클 줄 */
    static void beam(Stage st, ParticleOptions o, double x0, double y0, double z0, double x1, double y1, double z1, int n) {
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n;
            st.fx(o, x0 + (x1 - x0) * f, y0 + (y1 - y0) * f, z0 + (z1 - z0) * f, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    /** 허수아비 과녁 (울타리 기둥 · 짚 몸 · 호박 머리) — show 틱에 나타남 (0 이면 처음부터) */
    static Prop[] dummy(Stage st, double x, double z, int show) {
        Prop post = st.block(Blocks.OAK_FENCE.defaultBlockState(), x, 0, z, 1, 1.05, 1);
        Prop body = st.block(Blocks.HAY_BLOCK.defaultBlockState(), x, 0.72, z, 0.6, 0.6, 0.6);
        Prop head = st.block(Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), x, 1.32, z, 0.46, 0.46,
                0.46);
        Prop[] d = {post, body, head};
        if (show > 0) for (Prop p : d) p.scale(0, 0, 0, Ease.LINEAR).scale(show, 6, 1, Ease.BACK);
        return d;
    }

    /** 과녁이 맞음 (흔들림 · 짚 부스러기 · 소리) */
    static void hit(Stage st, Prop[] d, int at, double x, double z) {
        for (Prop p : d) p.turn(at, 2, 0, 0, 9, Ease.OUT).turn(at + 2, 6, 0, 0, -4, Ease.SMOOTH).turn(at + 8, 6, 0, 0, 0, Ease.SMOOTH);
        st.on(at, () -> {
            st.fx(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), x, 1.0, z, 10, 0.2, 0.25, 0.2, 0.1);
            st.sound("entity.player.attack.strong", x, 1, z, 0.8, 1.0);
        });
    }

    /** 과녁이 쓰러짐 (펑) */
    static void pop(Stage st, Prop[] d, int at, double x, double z) {
        for (Prop p : d) p.hide(at, 5);
        st.on(at, () -> {
            st.fx(ParticleTypes.POOF, x, 0.9, z, 14, 0.25, 0.4, 0.25, 0.04);
            st.sound("entity.armor_stand.break", x, 1, z, 0.8, 1.0);
        });
    }

    /** 함께 움직이는 소품 묶음 (보스 · 배 — 소품마다 제자리 + 같은 옮김) */
    static final class Group {
        final List<Prop> ps = new ArrayList<>();
        final List<double[]> base = new ArrayList<>();

        /** 자리 (x, y, z) 의 소품 — 만들 때는 처음 자리 (dx, dy, dz 만큼 옮긴 곳) 에 */
        Prop block(Stage st, BlockState s, double x, double y, double z, double sx, double sy, double sz, double dx, double dy, double dz) {
            Prop p = st.block(s, x + dx, y + dy, z + dz, sx, sy, sz);
            ps.add(p);
            base.add(new double[] {x, y, z});
            return p;
        }

        Prop add(Prop p, double x, double y, double z) {
            ps.add(p);
            base.add(new double[] {x, y, z});
            return p;
        }

        void move(int at, int ticks, double dx, double dy, double dz, Ease e) {
            for (int i = 0; i < ps.size(); i++) {
                double[] b = base.get(i);
                ps.get(i).move(at, ticks, b[0] + dx, b[1] + dy, b[2] + dz, e);
            }
        }

        void hide(int at, int ticks) {
            for (Prop p : ps) p.hide(at, ticks);
        }
    }

    /** 공중에 뜬 핫바 (9칸 — 화면 아래 핫바처럼): 가운데 (x, y, z) · 너비 width */
    static final class Bar {
        final Stage st;
        final double x, y, z;
        /** 그림 1칸 (블록) */
        final double u;
        final Prop strip, sel;
        final List<Prop> icons = new ArrayList<>();

        Bar(Stage st, double x, double y, double z, double width, int show) {
            this.st = st;
            this.x = x;
            this.y = y;
            this.z = z;
            this.u = width / 182;
            strip = st.panel("hotbar", x, y, z, 0);
            strip.show(show, 8, k());
            sel = st.panel("slot_sel", cx(8), y, z + 0.05, 0);
            sel.show(show + 4, 6, k());
        }

        double k() {
            return u / Theater.PX;
        }

        /** 칸 i (0 ~ 8) 의 가운데 x */
        double cx(int i) {
            return x + (11 + 20 * i - 91) * u;
        }

        /** 칸 그림 (가방 칸처럼 — at 틱에 나타남) */
        Prop icon(String model, int i, int at) {
            Prop p = st.item(Theater.model(model), ItemDisplayContext.GUI, cx(i), y, z + 0.03, 0).scale(at, 4, 16 * u, Ease.BACK);
            icons.add(p);
            return p;
        }

        void select(int i, int at) {
            sel.move(at, 3, cx(i), y, z + 0.05, Ease.OUT);
        }

        /** 재사용 대기: 칸을 어둡게 · 남은 초를 셈 (secs → 1, step 틱마다) */
        void cool(int i, int at, int secs, int step) {
            Prop sh = st.panel("shade", cx(i), y, z + 0.06, 0);
            int done = at + secs * step;
            sh.scale(at, 0, k(), Ease.LINEAR).scale(done, 3, 0, Ease.IN);
            Prop n = st.text("§f§l" + secs, cx(i), y - 0.1, z + 0.09, 0);
            n.scale(at, 0, 0.85, Ease.LINEAR).scale(done, 2, 0, Ease.IN);
            for (int s = 1; s < secs; s++) {
                int left = secs - s;
                st.on(at + s * step, () -> n.text("§f§l" + left));
            }
            st.on(done, () -> st.sound("block.note_block.hat", cx(i), y, z, 0.5, 1.6));
        }

        void hideAll(int at) {
            strip.hide(at, 5);
            sel.hide(at, 5);
            for (Prop p : icons) p.hide(at, 4);
        }
    }

    // ------------------------------------------------------------ 룬 · 직업 스킬

    static int runes(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_ANDESITE.defaultBlockState(), -4, 4, -3, 3, 2);
        double mx = -1.5, mz = 0.1;
        double ax = 1.0, az = -0.5, bx = 2.3, bz = 0.3;
        Prop[] d1 = dummy(st, ax, az, 0);
        Prop[] d2 = dummy(st, bx, bz, 0);
        RigActor me = st.me(SWORD, mx, 0, mz, yawTo(mx, mz, ax, az));
        Bar bar = new Bar(st, 0.0, 0.42, 1.9, 3.2, 8);
        List<Prop> normal = new ArrayList<>(List.of(bar.icon("rpg:loot_scarecrow", 0, 12), bar.icon("rpg:gold_coin", 1, 13), bar.icon("rpg:artifact_ring_common", 3, 14)));
        bar.icon(SWORD, 8, 15);
        double ky = bar.y + 0.5, kz = bar.z + 0.02;
        // F → 룬 모드: 1 ~ 8 칸이 룬 그림으로
        key(st, "key_f", bar.cx(4), ky, kz, 2.6, 46, 56, 70);
        for (Prop p : normal) p.hide(56, 3);
        String[] runes = {"rpg:rune_firestorm_noble", "rpg:rune_icelance_common", "rpg:rune_lightningstrike_rare", "rpg:rune_tidalwave_hero", "rpg:rune_blade_hero",
                "rpg:rune_storm_rare", "rpg:rune_frostburst_noble", "rpg:rune_meteor_transcend"};
        for (int i = 0; i < runes.length; i++) {
            Prop r = bar.icon(runes[i], i, 58 + 2 * i);
            r.hide(178, 4);
            double rx = bar.cx(i);
            st.on(58 + 2 * i, () -> st.fx(ParticleTypes.END_ROD, rx, bar.y + 0.1, bar.z + 0.1, 2, 0.05, 0.05, 0.02, 0.02));
        }
        st.on(56, () -> {
            st.sound("block.amethyst_block.chime", 0, 1, 1.8, 0.9, 1.2);
            st.sound("block.beacon.power_select", 0, 1, 1.8, 0.4, 1.6);
        });
        Prop mode = st.text("§6§l룬 모드", bar.cx(4), bar.y + 0.24, bar.z + 0.05, 0);
        mode.show(70, 6, 0.7).hide(166, 4);

        // 1 → 불 룬 (불 숫자 · 치명타는 짙은 불색)
        key(st, "key_1", bar.cx(0), ky, kz, 2.4, 80, 90, 102);
        bar.select(0, 90);
        st.on(90, () -> me.play("rn_flame_slash", 1F));
        int hitA = 97;
        st.on(hitA, () -> {
            beam(st, ParticleTypes.FLAME, mx + 0.4, 1.1, mz, ax, 1.0, az, 10);
            st.fx(ParticleTypes.FLAME, ax, 1.0, az, 24, 0.3, 0.4, 0.3, 0.05);
            st.fx(ParticleTypes.LAVA, ax, 1.0, az, 4, 0.2, 0.2, 0.2, 0);
            st.fx(new DustParticleOptions(0xFF6B1A, 1.3F), ax, 1.1, az, 14, 0.35, 0.35, 0.35, 0);
            st.sound("item.firecharge.use", ax, 1, az, 0.8, 1.1);
        });
        hit(st, d1, hitA, ax, az);
        dmg(st, "15,300", false, "fire", ax - 0.2, 1.85, az + 0.35, hitA + 2);
        dmg(st, "38,900", true, "fire", ax + 0.2, 2.2, az + 0.35, hitA + 8);
        bar.cool(0, 92, 8, 6);

        // 2 → 얼음 룬
        key(st, "key_2", bar.cx(1), ky, kz, 2.4, 116, 126, 138);
        bar.select(1, 126);
        st.on(126, () -> {
            st.walk(me, mx, 0, mz, yawTo(mx, mz, bx, bz));
            me.play("rn_frost_thrust", 1F);
        });
        int hitB = 134;
        st.on(hitB, () -> {
            beam(st, ParticleTypes.SNOWFLAKE, mx + 0.4, 1.1, mz, bx, 1.0, bz, 12);
            st.fx(ParticleTypes.SNOWFLAKE, bx, 1.0, bz, 26, 0.3, 0.4, 0.3, 0.06);
            st.fx(new DustParticleOptions(0x80E6FF, 1.3F), bx, 1.1, bz, 16, 0.35, 0.4, 0.35, 0);
            st.fx(ParticleTypes.END_ROD, bx, 1.1, bz, 6, 0.2, 0.3, 0.2, 0.02);
            st.sound("block.glass.break", bx, 1, bz, 0.7, 1.4);
            st.sound("entity.player.hurt_freeze", bx, 1, bz, 0.6, 1.2);
        });
        hit(st, d2, hitB, bx, bz);
        dmg(st, "12,940", false, "ice", bx - 0.2, 1.85, bz + 0.35, hitB + 2);
        dmg(st, "31,200", true, "ice", bx + 0.2, 2.2, bz + 0.35, hitB + 8);
        bar.cool(1, 128, 6, 6);

        // F 한 번 더 → 일반 모드 (물건 · 무기 칸)
        key(st, "key_f", bar.cx(4), ky, kz, 2.6, 166, 176, 190);
        st.on(176, () -> st.sound("block.amethyst_block.chime", 0, 1, 1.8, 0.6, 0.8));
        for (int i = 0; i < normal.size(); i++) normal.get(i).scale(182 + i, 4, 16 * bar.u, Ease.BACK);
        bar.select(8, 180);
        Prop calm = st.text("§7일반 모드", bar.cx(4), bar.y + 0.24, bar.z + 0.05, 0);
        calm.show(190, 6, 0.7).hide(212, 4);

        // 직업 스킬: 우클릭 (흰 숫자 · 치명타 노랑) · Q (휘돌기)
        double hy = 2.45;
        key(st, "mouse_r", mx, hy, mz + 0.1, 2.6, 200, 210, 224);
        Prop job = st.text("§a§l직업 스킬", mx, hy + 0.3, mz + 0.1, 0);
        job.show(200, 6, 0.8).hide(266, 4);
        face(st, me, mx, mz, ax, az, 205);
        st.on(210, () -> me.play("skill_slash", 1F));
        int hitC = 215;
        st.on(hitC, () -> {
            st.fx(ParticleTypes.SWEEP_ATTACK, ax - 0.4, 1.1, az + 0.1, 3, 0.3, 0.2, 0.2, 0);
            st.fx(ParticleTypes.CRIT, ax, 1.1, az, 16, 0.3, 0.3, 0.3, 0.3);
            st.sound("entity.player.attack.sweep", ax, 1, az, 0.8, 1.0);
        });
        hit(st, d1, hitC, ax, az);
        dmg(st, "9,820", false, null, ax - 0.2, 1.85, az + 0.35, hitC + 2);
        dmg(st, "24,510", true, null, ax + 0.2, 2.2, az + 0.35, hitC + 8);
        key(st, "key_q", mx, hy, mz + 0.1, 2.6, 234, 244, 258);
        st.on(244, () -> me.play("rn_whirlwind", 1F));
        for (int w = 0; w < 3; w++) {
            st.on(250 + w * 8, () -> {
                st.fx(ParticleTypes.SWEEP_ATTACK, mx, 1.0, mz, 4, 0.9, 0.1, 0.9, 0);
                st.sound("entity.player.attack.sweep", mx, 1, mz, 0.6, 0.8 + Math.random() * 0.3);
            });
        }
        hit(st, d1, 252, ax, az);
        hit(st, d2, 256, bx, bz);
        dmg(st, "6,480", false, null, ax - 0.2, 1.85, az + 0.35, 254);
        dmg(st, "17,350", true, null, bx, 2.0, bz + 0.35, 258);
        dmg(st, "6,910", false, null, ax + 0.2, 2.15, az + 0.35, 262);
        pop(st, d1, 272, ax, az);

        // 스킬 키 여섯 (판)
        Prop keys6 = card(st, "§a직업 · 공용 스킬 키\n§f우클릭 §7· §fShift + 우클릭 §7· §fShift + 좌클릭\n§fShift 두 번 §7· §fQ §7· §fShift + Q", mx + 0.7, 2.0, mz + 0.5);
        keys6.show(274, 6, 0.55).hide(310, 4);

        // 메뉴 「스킬」: 가방의 룬을 누르면 룬 칸에
        int sk = 316;
        bar.hideAll(sk - 6);
        for (Prop p : d2) p.hide(sk - 6, 5);
        stroll(st, me, mx, mz, -3.4, 0.2, 294, 16);
        Prop screen = st.panel("screen_skills", 0, SCREEN_Y, SCREEN_Z, 0);
        screen.show(sk, 8, SCREEN_K);
        st.on(sk, () -> st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.2));
        double m = 16 * P;
        icon(st, runes[0], slot(1, 0), m, sk + 6);
        icon(st, runes[1], slot(1, 1), m, sk + 6);
        double[] bagR = slot(6, 3);
        Prop nr = icon(st, "rpg:rune_volcano_rare", bagR, m, sk + 6);
        icon(st, "rpg:rune_storm_common", slot(6, 5), m, sk + 6);
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(sk + 10, 4, SCREEN_K);
        int p1 = press(st, cur, sk + 14, 18, bagR[0], bagR[1]);
        hover(st, bagR, p1 - 4, p1 + 4);
        double[] s12 = slot(1, 2);
        double[] to = px(s12[0], s12[1], 0.03);
        nr.toss(p1 + 2, 12, to[0], to[1], to[2], 0.25);
        glowAt(st, s12[0], s12[1], p1 + 14, 1);
        st.on(p1 + 14, () -> {
            st.sound("block.amethyst_block.place", to[0], to[1], 0, 0.9, 1.2);
            st.sound("entity.experience_orb.pickup", to[0], to[1], 0, 0.4, 1.3);
        });
        label(st, "§b§l3번 칸!", s12[0], s12[1] - 14, p1 + 16, 0, 0.75);
        cur.hide(p1 + 40, 4);
        st.on(p1 + 30, () -> me.play("st_cheer", 1F));
        int end = p1 + 56;

        shots.add(shot(st, v(0.8, 2.6, 6.4), v(0.3, 2.1, 5.2), v(0.3, 1.0, 0.2), v(0.2, 0.9, 0.4), 44));
        shots.add(shot(st, v(-0.2, 1.65, 4.6), v(0.0, 1.55, 4.2), v(0.0, 0.95, 0.6), v(0.1, 0.9, 0.6), 116 - 44));
        shots.add(shot(st, v(0.6, 1.7, 4.4), v(0.9, 1.65, 4.1), v(0.8, 0.95, 0.4), v(1.0, 0.9, 0.4), 166 - 116));
        shots.add(shot(st, v(0.0, 1.35, 3.9), v(0.0, 1.3, 3.7), v(0.0, 0.6, 1.9), v(0.0, 0.6, 1.9), 198 - 166));
        shots.add(shot(st, v(-0.4, 2.1, 4.2), v(0.1, 1.9, 3.8), v(0.2, 1.4, 0.0), v(0.4, 1.3, 0.0), 270 - 198));
        shots.add(shot(st, v(-0.3, 2.2, 3.4), v(-0.5, 2.25, 3.2), v(-0.8, 2.15, 0.5), v(-0.8, 2.15, 0.5), 312 - 270));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0.0, 2.0, 3.35), v(0.0, 2.3, -0.6), v(0.0, 1.95, -0.6), 342 - 312));
        shots.add(shot(st, v(-0.3, 2.15, 2.6), v(-0.45, 2.2, 2.4), v(-0.35, 2.2, -0.6), v(-0.5, 2.25, -0.6), end - 342));

        lines.add(new Cutscene.Line(2, 44, null, "§b§l룬 · 직업 스킬\n§fF 한 번이면 룬 모드"));
        lines.add(new Cutscene.Line(44, 78, "브란", "F 를 누르면 핫바가 룬으로!"));
        lines.add(new Cutscene.Line(78, 116, "브란", "숫자 1 ~ 8 = 룬 스킬"));
        lines.add(new Cutscene.Line(116, 166, "브란", "쓰고 나면 칸에 남은 초가 보인다"));
        lines.add(new Cutscene.Line(166, 198, "브란", "F 를 한 번 더 — 일반 모드"));
        lines.add(new Cutscene.Line(198, 270, "브란", "직업 스킬은 우클릭 · Q 같은 키로"));
        lines.add(new Cutscene.Line(270, 312, "브란", "키는 여섯 — 룬 모드에서도 그대로"));
        lines.add(new Cutscene.Line(312, end, "브란", "룬은 메뉴 「스킬」 에서 칸에 끼운다"));
        return end;
    }

    // ------------------------------------------------------------ 룬술사

    static int runesmith(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.DEEPSLATE_TILES.defaultBlockState(), -4, 4, -3, 3, 2);
        st.wall(Blocks.BOOKSHELF.defaultBlockState(), -4, 4, -3.25, 3, 1);
        double tz = -0.6;
        st.block(Blocks.ENCHANTING_TABLE.defaultBlockState(), 0, 0, tz, 1, 1, 1);
        st.block(Blocks.AMETHYST_CLUSTER.defaultBlockState(), -1.5, 0, -1.7, 0.8, 0.8, 0.8);
        st.block(Blocks.AMETHYST_CLUSTER.defaultBlockState(), 1.6, 0, -1.5, 0.7, 0.7, 0.7);
        st.block(Blocks.AMETHYST_CLUSTER.defaultBlockState(), 1.9, 0, 0.6, 0.5, 0.5, 0.5);
        Prop circle = lay(st.panel("circle_rune", 0, 0.03, tz, 11.2));
        circle.spin(0, 0.6);
        RigActor eivind = st.actor(EIVIND, 1.0, 0, -1.3, yawTo(1.0, -1.3, -0.6, 0.7));
        double mx = -1.4, mz = 0.6;
        RigActor me = st.me(null, mx, 0, mz, yawTo(mx, mz, 0, tz));
        // 룬 셋을 건넴
        st.on(40, () -> me.play("st_offer", 1F));
        String[] give = {"rpg:rune_blade_common", "rpg:rune_storm_common", "rpg:rune_icelance_common"};
        double[][] spot = {{-0.38, 1.55}, {0.0, 1.72}, {0.38, 1.55}};
        List<Prop> rs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int at = 44 + i * 6;
            Prop r = st.item(give[i], mx + 0.35, 1.3, mz - 0.3, 0);
            r.show(at, 4, 0.55).toss(at + 2, 14, spot[i][0], spot[i][1], tz, 0.5).spin(at, 7);
            rs.add(r);
            st.on(at + 16, () -> st.sound("block.amethyst_block.place", 0, 1.5, tz, 0.7, 1.3));
        }
        // 에이빈드가 갈아 냄: 마법진 · 빛 줄기
        st.on(72, () -> {
            eivind.play("cast_up", 1F);
            st.sound("block.enchantment_table.use", 0, 1.2, tz, 1.0, 1.0);
            st.sound("block.amethyst_block.resonate", 0, 1.2, tz, 0.8, 1.2);
        });
        circle.scale(72, 6, 13.5, Ease.OUT).scale(78, 18, 11.2, Ease.SMOOTH);
        st.every(72, 104, 4, n -> {
            st.fx(ParticleTypes.ENCHANT, 0, 1.6, tz, 24, 1.3, 0.6, 1.3, 0.8);
            st.fx(new DustParticleOptions(0xB078FF, 1.0F), 0, 0.15, tz, 10, 1.1, 0.02, 1.1, 0);
        });
        for (Prop r : rs) r.turn(96, 2, 0, 0, 14, Ease.LINEAR).turn(98, 2, 0, 0, -14, Ease.LINEAR).turn(100, 2, 0, 0, 14, Ease.LINEAR).turn(102, 2, 0, 0, 0,
                Ease.LINEAR);
        // 깨짐 → 룬 조각
        int brk = 104;
        for (Prop r : rs) r.hide(brk, 3);
        st.on(brk, () -> {
            flash(st, 0, 1.6, tz);
            st.sound("block.amethyst_block.break", 0, 1.6, tz, 1.0, 0.9);
            st.sound("block.glass.break", 0, 1.6, tz, 0.7, 1.2);
        });
        List<Prop> shards = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            double a = Math.PI * 2 * i / 9;
            double r0 = 0.55 + (i % 3) * 0.15;
            Prop s = st.item("rpg:rune_shard", spot[i % 3][0], spot[i % 3][1], tz, 0);
            s.show(brk + 1, 3, 0.32).toss(brk + 2, 10, Math.cos(a) * r0, 1.2 + (i % 4) * 0.22, tz + Math.sin(a) * r0 * 0.6, 0.25).spin(brk, 12 + i);
            s.move(brk + 18, 10, (i % 3 - 1) * 0.12, 1.12 + (i / 3) * 0.06, tz, Ease.SMOOTH).scale(brk + 18, 10, 0.26, Ease.SMOOTH);
            shards.add(s);
        }
        Prop got = st.text("§d§l룬 조각 +24", 0, 2.25, tz, 0);
        got.show(brk + 20, 6, 0.9);
        pulse(got, brk + 28, 0.9);
        got.hide(146, 4);
        st.on(brk + 28, () -> st.sound("entity.experience_orb.pickup", 0, 1.3, tz, 0.7, 1.2));
        // 조각이 모여 → 룬 뽑기권
        int tk = 146;
        for (Prop s : shards) s.move(tk - 6, 6, 0, 1.25, tz, Ease.IN).hide(tk, 3);
        Prop ticket = st.item("rpg:rune_ticket", 0, 1.3, tz, 0);
        ticket.show(tk + 2, 6, 0.75).move(tk + 2, 16, 0, 1.85, tz, Ease.OUT).spin(tk, 6);
        st.on(tk + 2, () -> {
            flash(st, 0, 1.4, tz);
            st.sound("entity.player.levelup", 0, 1.4, tz, 0.7, 1.3);
            st.sound("block.end_portal_frame.fill", 0, 1.4, tz, 0.7, 1.1);
        });
        Prop tName = st.text("§6§l룬 뽑기권 +1", 0, 2.45, tz, 0);
        tName.show(tk + 12, 6, 0.9).hide(198, 4);
        // 내 손으로
        st.on(172, () -> me.play("st_reach", 1F));
        ticket.toss(176, 16, mx + 0.25, 1.35, mz - 0.2, 0.5).hide(192, 3);
        st.on(192, () -> st.sound("entity.item.pickup", mx, 1.3, mz, 0.8, 1.2));
        st.on(196, () -> me.play("st_cheer", 1F));
        // 뽑기는 메뉴의 「뽑기」
        st.on(204, () -> eivind.play("st_offer", 1F));
        Prop hint = card(st, "§fShift + F §7→ §d「뽑기」", mx + 0.3, 2.45, mz);
        hint.show(206, 6, 0.75);
        Prop tic2 = st.item("rpg:rune_ticket", mx + 0.3, 2.95, mz, 0).billboard();
        tic2.show(210, 6, 0.45);
        int end = 256;

        shots.add(shot(st, v(0.5, 2.4, 5.6), v(0.2, 2.0, 4.6), v(0, 1.2, tz), v(0, 1.25, tz), 40));
        shots.add(shot(st, v(-3.3, 2.4, 3.5), v(-3.0, 2.3, 3.1), v(-0.2, 1.4, -0.6), v(0.0, 1.45, -0.6), 72 - 40));
        shots.add(shot(st, v(0.8, 2.1, 3.1), v(0.55, 1.95, 2.6), v(0.1, 1.45, tz), v(0.1, 1.45, tz), tk - 72));
        shots.add(shot(st, v(0.6, 1.9, 3.3), v(0.2, 1.9, 3.0), v(-0.7, 1.5, -0.1), v(-0.9, 1.45, 0.1), 200 - tk));
        shots.add(shot(st, v(0.0, 2.0, 3.6), v(0.4, 2.4, 5.4), v(-0.5, 1.6, 0.0), v(-0.3, 1.4, -0.3), end - 200));

        lines.add(new Cutscene.Line(2, 40, null, "§d§l룬술사\n§f안 쓰는 룬 → 조각 → 뽑기권"));
        lines.add(new Cutscene.Line(40, 72, "에이빈드", "안 쓰는 룬이 있으면 가져와라"));
        lines.add(new Cutscene.Line(72, 120, "에이빈드", "갈아서 조각으로 만들어 주지"));
        lines.add(new Cutscene.Line(120, tk, "에이빈드", "조각이 모이면…"));
        lines.add(new Cutscene.Line(tk, 200, "에이빈드", "룬 뽑기권!"));
        lines.add(new Cutscene.Line(200, end, "에이빈드", "뽑기는 메뉴의 「뽑기」 에서"));
        return end;
    }

    // ------------------------------------------------------------ 스탯 · 스탯 트리 (큰 화면)

    static int stats(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), -4, 4, -3, 3, 2);
        RigActor bran = st.actor(BRAN, -2.25, 0, 0.35, yawTo(-2.25, 0.35, 0.5, 4));
        double k = SCREEN_K, m = 16 * P;
        Prop screen = openMenu(st, bran);
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(58, 4, k);
        // 위 탭 「스탯」 (줄 0 · 칸 2 ~ 3)
        int t1 = press(st, cur, 62, 22, 81, 40);
        int on = t1 + 4;
        swap(st, screen, on, "screen_stats");
        // 기둥 넷: 그림 (줄 2) · 값 (줄 3) — 힘 · 민첩 · 체력 · 마력
        String[] keys = {"str", "dex", "vit", "int"};
        List<Prop> nums = new ArrayList<>();
        List<Prop> over = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            over.add(icon(st, Mmorpg.NS + ":vui/icon_" + keys[i], slot(2, 1 + 2 * i), m, on));
            double[] s3 = slot(3, 1 + 2 * i);
            double[] w = px(s3[0], s3[1] + 5, 0.12);
            Prop n = st.text("§f10", w[0], w[1], w[2], 0);
            n.show(on, 5, 0.6);
            nums.add(n);
            over.add(n);
        }
        double[] pw = px(166, 25, 0.12);
        Prop pts = st.text("§a남은 점 6", pw[0], pw[1], pw[2], 0);
        pts.show(on, 5, 0.6);
        over.add(pts);
        // 힘 「+」 → 1점
        double[] plusS = slot(4, 1);
        int t2 = press(st, cur, on + 10, 18, plusS[0], plusS[1]);
        st.on(t2, () -> {
            nums.get(0).text("§a§l11");
            pts.text("§a남은 점 5");
            st.sound("entity.experience_orb.pickup", 0, 2, -0.5, 0.6, 1.4);
        });
        pulse(nums.get(0), t2, 0.6);
        over.add(label(st, "§a§l+1", plusS[0] + 13, plusS[1] + 8, t2, t2 + 18, 0.75));
        // Shift + 민첩 「+」 → 5점
        double[] plusD = slot(4, 3);
        double[] kw = px(plusD[0] + 34, plusD[1] + 20, 0.16);
        Prop sh = st.panel("key_shift", kw[0], kw[1], kw[2], 0);
        sh.show(t2 + 12, 5, 2.0);
        int t3 = press(st, cur, t2 + 12, 20, plusD[0], plusD[1]);
        sh.scale(t3 - 2, 2, 1.7, Ease.OUT).scale(t3, 4, 2.0, Ease.SMOOTH).hide(t3 + 14, 4);
        st.on(t3, () -> {
            nums.get(1).text("§a§l15");
            pts.text("§7남은 점 0");
            st.sound("entity.player.levelup", 0, 2, -0.5, 0.5, 1.6);
        });
        pulse(nums.get(1), t3, 0.6);
        over.add(label(st, "§a§l+5", plusD[0] + 13, plusD[1] + 8, t3, t3 + 20, 0.85));
        // 「스탯 트리」 (줄 5 · 칸 4) → 트리 쪽
        double[] tb = slot(5, 4);
        int t4 = press(st, cur, t3 + 22, 18, tb[0], tb[1]);
        for (Prop o : over) o.hide(t4 + 2, 3);
        swap(st, screen, t4 + 4, "screen_tree");
        // 트리 칸 (줄 3 · 칸 2) 을 누르면 열림 · 이어진 칸도 빛남
        double[] node = slot(3, 2);
        int t5 = press(st, cur, t4 + 14, 20, node[0], node[1]);
        Prop ng = glowAt(st, node[0], node[1], t5, 1.15);
        pulse(ng, t5 + 6, k * 1.15);
        st.on(t5, () -> {
            st.sound("block.beacon.power_select", 0, 2, -0.5, 0.6, 1.5);
            st.sound("entity.player.levelup", 0, 2, -0.5, 0.4, 1.2);
        });
        label(st, "§a§l열림!", node[0], node[1] - 13, t5 + 2, t5 + 40, 0.85);
        double[] next = slot(5, 2);
        glowAt(st, next[0], next[1], t5 + 14, 1.15);
        st.on(t5 + 14, () -> st.sound("block.note_block.chime", 0, 2, -0.5, 0.5, 1.5));
        int end = t5 + 70;
        cur.hide(end - 30, 4);
        st.on(end - 34, () -> {
            bran.moveTo(st.at(-2.25, 0, 0.35), yawTo(-2.25, 0.35, 0.5, 5));
            bran.play("st_salute", 1F);
        });

        shots.add(shot(st, v(0.9, 2.4, 6.2), v(0.3, 2.15, 4.6), v(0, 2.05, 0), v(0, 2.1, -0.3), 44));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0, 2.0, 3.35), v(0, 2.3, -0.6), v(0, 1.95, -0.6), 100 - 44));
        shots.add(shot(st, v(0, 1.95, 3.05), v(0, 1.9, 2.85), v(0, 2.0, -0.6), v(0, 1.95, -0.6), t4 - 10 - 100));
        shots.add(shot(st, v(0, 2.05, 3.0), v(-0.25, 2.0, 2.8), v(0, 2.05, -0.6), v(-0.3, 1.95, -0.6), end - 34 - (t4 - 10)));
        shots.add(shot(st, v(0.2, 2.1, 3.3), v(0.5, 2.4, 5.6), v(-0.6, 1.8, -0.4), v(-0.8, 1.8, -0.4), 34));

        lines.add(new Cutscene.Line(2, 42, null, "§c§l스탯 §f· §a스탯 트리\n§f레벨이 오르면 점이 생긴다"));
        lines.add(new Cutscene.Line(44, 100, "브란", "Shift + F → 위의 「스탯」"));
        lines.add(new Cutscene.Line(100, t3 - 18, "브란", "「+」 를 누르면 1점"));
        lines.add(new Cutscene.Line(t3 - 18, t4 - 10, "브란", "Shift 와 함께 누르면 5점!"));
        lines.add(new Cutscene.Line(t4 - 10, t5 + 4, "브란", "「스탯 트리」 — 스탯이 쌓이면 칸이 열린다"));
        lines.add(new Cutscene.Line(t5 + 4, end - 34, "브란", "열린 칸을 눌러 갈래를 고른다"));
        lines.add(new Cutscene.Line(end - 34, end, "브란", "잘못 찍었으면 초기화도 된다"));
        return end;
    }

    // ------------------------------------------------------------ 의뢰 게시판

    static int board(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.GRASS_BLOCK.defaultBlockState(), -4, 4, -3, -1, 2);
        st.floor(Blocks.DIRT_PATH.defaultBlockState(), -4, 4, -1, 1, 2);
        st.floor(Blocks.GRASS_BLOCK.defaultBlockState(), -4, 4, 1, 3, 2);
        double bz = -1.6;
        // 아이템 표시는 모델을 반 바퀴 돌려 그림 → 쪽지가 붙은 앞면 (모델 남쪽) 이 카메라 쪽으로 오게 반 바퀴 더 (CI 51553401219: 뒷면이 보였음)
        Prop boardP = yaw(st.item(Theater.model("rpg:board/quest_board"), ItemDisplayContext.NONE, 0, 0.625, bz, 1.25), 180);
        st.text("§6§l의뢰 게시판\n§7올라프의 농가", 0, 2.75, bz, 0.8);
        RigActor me = st.me(SWORD, -2.6, 0, 1.6, yawTo(-2.6, 1.6, -1.75, -0.4));
        stroll(st, me, -2.6, 1.6, -1.75, -0.4, 42, 18);
        // 우클릭 → 게시판 창 (게시판에서 튀어나옴)
        key(st, "mouse_r", -1.75, 2.4, -0.3, 2.6, 62, 70, 84);
        st.on(70, () -> {
            st.walk(me, -1.75, 0, -0.4, yawTo(-1.75, -0.4, -0.6, bz));
            me.play("st_reach", 1F);
            boardP.outline(0xF5D98E);
        });
        st.on(84, boardP::noOutline);
        Prop screen = st.panel("screen_board", 0, 1.4, bz + 0.15, 0);
        screen.move(74, 10, 0, SCREEN_Y, SCREEN_Z, Ease.SMOOTH).show(74, 10, SCREEN_K);
        st.on(74, () -> st.sound("item.book.page_turn", 0, 1.8, -1, 0.8, 1.1));
        double k = SCREEN_K;
        double[] c0 = tip(186, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(86, 4, k);
        // 의뢰 쪽지 (줄 0 ~ 2 · 칸 0 ~ 2 — 가운데 칸 (1, 1)) → 「받기」 (핫바 줄)
        double[] note = slot(1, 1);
        int t1 = press(st, cur, 90, 20, note[0], note[1]);
        Prop ng = glowAt(st, note[0], note[1], t1, 2.75);
        pulse(ng, t1 + 6, k * 2.75);
        st.on(t1, () -> st.sound("item.book.page_turn", 0, 2, -0.5, 0.6, 1.4));
        int t2 = press(st, cur, t1 + 12, 18, 98, 219);
        st.on(t2, () -> st.sound("entity.experience_orb.pickup", 0, 1.5, -0.5, 0.6, 1.2));
        label(st, "§a§l받음!", 98, 198, t2 + 1, t2 + 14, 0.85);
        cur.hide(t2 + 6, 3);
        ng.hide(t2 + 8, 3);
        screen.move(t2 + 10, 8, 0, 1.4, bz + 0.15, Ease.IN).hide(t2 + 10, 8);
        // 목표: 허수아비 0 → 12 (오른쪽 위 퀘스트 판처럼)
        Prop track = card(st, "§6의뢰 §f허수아비\n§e0 §7/ 12", 0.9, 2.75, 1.2);
        track.show(t2 + 16, 6, 0.7);
        double[][] dz = {{1.6, 0.1}, {1.7, 1.25}, {2.6, 0.65}};
        List<Prop[]> ds = new ArrayList<>();
        for (int i = 0; i < 3; i++) ds.add(dummy(st, dz[i][0], dz[i][1], t2 + 14 + 3 * i));
        int f0 = t2 + 20;
        stroll(st, me, -1.75, -0.4, 0.55, 0.6, f0, 16);
        String[] mo = {"slash_h", "slash_v", "thrust"};
        String[] dn = {"3,120", "7,860", "3,480"};
        boolean[] cr = {false, true, false};
        for (int i = 0; i < 3; i++) {
            int at = f0 + 20 + i * 16;
            double tx = dz[i][0], tz = dz[i][1];
            int n = (i + 1) * 4;
            String mot = mo[i];
            st.on(at, () -> {
                st.walk(me, 0.55, 0, 0.6, yawTo(0.55, 0.6, tx, tz));
                me.play(mot, 1F);
            });
            hit(st, ds.get(i), at + 4, tx, tz);
            dmg(st, dn[i], cr[i], null, tx, 1.9, tz + 0.25, at + 5);
            pop(st, ds.get(i), at + 10, tx, tz);
            st.on(at + 10, () -> track.text("§6의뢰 §f허수아비\n" + (n >= 12 ? "§a§l" + n + " / 12 완료!" : "§e" + n + " §7/ 12")));
            pulse(track, at + 10, 0.7);
        }
        // 게시판에 와서 보상
        int back = f0 + 20 + 3 * 16 + 8;
        stroll(st, me, 0.55, 0.6, -1.0, -0.3, back, 14);
        int rw = back + 18;
        st.on(rw, () -> {
            st.walk(me, -1.0, 0, -0.3, yawTo(-1.0, -0.3, -0.4, bz));
            me.play("st_reach", 1F);
            boardP.outline(0x8BE07A);
            st.sound("entity.player.levelup", 0, 1.6, bz, 0.6, 1.2);
        });
        st.on(rw + 14, boardP::noOutline);
        track.hide(rw, 4);
        Prop xp = st.text("§b§l경험치 +28", -0.3, 1.75, -1.0, 0);
        xp.show(rw + 2, 5, 0.85).move(rw + 2, 22, -0.3, 2.35, -1.0, Ease.OUT).hide(rw + 28, 4);
        Prop sil = st.text("§f§l실버 +30", 0.55, 1.55, -1.0, 0);
        sil.show(rw + 8, 5, 0.85).move(rw + 8, 22, 0.55, 2.15, -1.0, Ease.OUT).hide(rw + 34, 4);
        for (int i = 0; i < 3; i++) {
            Prop c = st.item("rpg:silver_coin", -0.2 + i * 0.2, 1.4, bz + 0.3, 0).billboard();
            c.show(rw + 6 + i * 2, 3, 0.35).toss(rw + 8 + i * 2, 12, -0.85, 1.2, -0.2, 0.45).hide(rw + 20 + i * 2, 3);
        }
        st.on(rw + 20, () -> st.sound("entity.experience_orb.pickup", -1.0, 1.2, -0.3, 0.6, 1.4));
        // 반복 의뢰 (10분마다 · 보상은 조금)
        int rp = rw + 40;
        Prop glass = st.item("rpg:icon/hourglass", 1.05, 2.25, -0.9, 0).billboard();
        glass.show(rp, 6, 0.5);
        Prop rep = card(st, "§a§l반복 의뢰\n§f10분마다 · 보상은 조금", 1.05, 1.55, -0.9);
        rep.show(rp + 4, 6, 0.65);
        st.on(rp, () -> st.sound("block.note_block.chime", 1.0, 2, -0.9, 0.6, 1.2));
        int end = rp + 52;

        shots.add(shot(st, v(0.6, 2.5, 6.2), v(0.2, 2.1, 4.9), v(0, 1.3, -1.0), v(0, 1.3, -1.0), 42));
        shots.add(shot(st, v(-3.4, 2.0, 3.0), v(-3.0, 1.9, 2.6), v(-1.2, 1.3, -0.8), v(-1.0, 1.4, -1.0), 76 - 42));
        shots.add(shot(st, v(0, 1.95, 3.35), v(0.05, 1.9, 3.1), v(0, 1.95, -0.6), v(0.05, 1.9, -0.6), t2 + 16 - 76));
        shots.add(shot(st, v(0.0, 2.3, 4.6), v(0.6, 2.1, 4.2), v(1.2, 1.2, 0.6), v(1.5, 1.2, 0.6), back - (t2 + 16)));
        shots.add(shot(st, v(0.6, 2.0, 3.6), v(0.3, 2.0, 3.3), v(-0.5, 1.6, -1.0), v(-0.4, 1.6, -1.0), rp - back));
        shots.add(shot(st, v(0.4, 2.0, 3.4), v(0.6, 2.3, 4.6), v(0.5, 1.7, -0.9), v(0.2, 1.6, -0.9), end - rp));

        lines.add(new Cutscene.Line(2, 42, null, "§a§l의뢰 게시판\n§f섬마다 마을에 하나"));
        lines.add(new Cutscene.Line(42, 86, "브란", "마을 게시판을 우클릭!"));
        lines.add(new Cutscene.Line(86, t1 + 6, "브란", "의뢰를 고르고"));
        lines.add(new Cutscene.Line(t1 + 6, f0, "브란", "「받기」"));
        lines.add(new Cutscene.Line(f0, back, "브란", "목표를 채우면…"));
        lines.add(new Cutscene.Line(back, rp, "브란", "게시판에 와서 보상!"));
        lines.add(new Cutscene.Line(rp, end, "브란", "반복 의뢰는 10분마다 — 레벨이 모자라면 게시판!"));
        return end;
    }

    // ------------------------------------------------------------ 이동

    static int travel(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.STONE_BRICKS.defaultBlockState(), -4, 0, -3, 3, 2);
        // 2026-12-24 (3) 자리 다시 (CI 51553401219: 화면을 볼 때 나 · 뱃사공이 카메라 바로 앞에 커다랗게) — 돌 · 부두의 사람은 화면 판 (z −0.6) 뒤쪽에
        st.floor(Blocks.SPRUCE_PLANKS.defaultBlockState(), 0, 4, -1, 3, 1);
        // 바다: 푸른 유리 판 (윗면 0.02 — 방의 검은 바닥 (윗면 −0.02) 이 비쳐 깊은 물빛)
        st.block(Theater.state("blue_stained_glass", Blocks.GLASS), 2.0, -0.2, -2.0, 4.0, 0.22, 2.0);
        // 빛나는 돌 (이동 지점)
        double lx = -2.4, lz = -1.6, sz = -0.75;
        st.block(Blocks.LODESTONE.defaultBlockState(), lx, 0, lz, 1, 1, 1);
        st.every(0, 330, 8, n -> st.fx(ParticleTypes.END_ROD, lx, 1.25, lz, 2, 0.25, 0.3, 0.25, 0.01));
        // 항구: 뱃사공 · 배 (블록 — 물 위)
        double fx = 2.9, fz = -0.6;
        RigActor ferry = st.actor(FERRY, fx, 0, fz, yawTo(fx, fz, 1.5, fz));
        double bx0 = 2.4, bz0 = -2.0;
        Group boat = new Group();
        BlockState plank = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        boat.block(st, plank, bx0, -0.12, bz0, 2.2, 0.22, 0.9, 0, 0, 0);
        boat.block(st, plank, bx0, 0.1, bz0 + 0.41, 2.2, 0.3, 0.08, 0, 0, 0);
        boat.block(st, plank, bx0, 0.1, bz0 - 0.41, 2.2, 0.3, 0.08, 0, 0, 0);
        boat.block(st, plank, bx0 + 1.06, 0.1, bz0, 0.1, 0.3, 0.9, 0, 0, 0);
        boat.block(st, plank, bx0 - 1.06, 0.1, bz0, 0.1, 0.3, 0.9, 0, 0, 0);
        boat.block(st, Blocks.OAK_FENCE.defaultBlockState(), bx0 + 0.2, 0.1, bz0, 1, 1.9, 1, 0, 0, 0);
        boat.block(st, Theater.state("white_wool", Blocks.BIRCH_PLANKS), bx0 + 0.3, 0.8, bz0, 0.05, 1.05, 0.8, 0, 0, 0);
        double mx = lx, mz = 1.2;
        RigActor me = st.me(null, mx, 0, mz, 180F);
        // 돌 우클릭 → 섬 지도 · 핀
        stroll(st, me, mx, mz, lx, sz, 40, 14);
        key(st, "mouse_r", lx, 2.4, sz + 0.1, 2.6, 56, 64, 78);
        st.on(64, () -> {
            st.walk(me, lx, 0, sz, yawTo(lx, sz, lx, lz));
            me.play("st_reach", 1F);
            st.fx(ParticleTypes.END_ROD, lx, 1.1, lz, 16, 0.3, 0.3, 0.3, 0.06);
            st.sound("block.amethyst_block.chime", lx, 1, lz, 0.9, 1.4);
        });
        double k = SCREEN_K, m = 16 * P;
        Prop screen = st.panel("screen_travel", 0, SCREEN_Y, SCREEN_Z, 0);
        screen.show(70, 8, k);
        st.on(70, () -> st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.2));
        String[][] pins = {{"pin_town", "2", "4"}, {"pin_harbor", "2", "6"}, {"pin_zone", "4", "2"}, {"pin_boss", "1", "3"}, {"pin_here", "3", "4"}};
        List<Prop> pinP = new ArrayList<>();
        for (int i = 0; i < pins.length; i++) {
            pinP.add(icon(st, Mmorpg.NS + ":vui/" + pins[i][0], slot(Integer.parseInt(pins[i][1]), Integer.parseInt(pins[i][2])), m, 76 + i * 2));
        }
        double[] c0 = tip(186, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(86, 4, k);
        double[] hb = slot(2, 6);
        int t1 = press(st, cur, 88, 20, hb[0], hb[1]);
        Prop hg = glowAt(st, hb[0], hb[1], t1, 1.1);
        label(st, "§b§l항구", hb[0], hb[1] - 14, t1 + 2, t1 + 14, 0.8);
        cur.hide(t1 + 6, 3);
        int gone = t1 + 8;
        screen.hide(gone, 8);
        hg.hide(gone, 4);
        for (Prop p : pinP) p.hide(gone, 4);
        // 1초 모아 → 슝 (항구 부두로)
        st.every(gone, gone + 16, 2, n -> st.fx(ParticleTypes.PORTAL, lx, 1.0, sz, 12, 0.35, 0.6, 0.35, 0.4));
        st.on(gone + 2, () -> st.sound("block.amethyst_block.resonate", lx, 1, sz, 0.8, 1.4));
        int jump = gone + 18;
        double dx = 1.2, dzz = 0.6;
        st.on(jump, () -> {
            flash(st, lx, 1.0, sz);
            st.sound("entity.enderman.teleport", lx, 1, sz, 0.8, 1.0);
            st.walk(me, dx, 0, dzz, yawTo(dx, dzz, fx, fz));
            flash(st, dx, 1.0, dzz);
            st.fx(ParticleTypes.REVERSE_PORTAL, dx, 1.0, dzz, 24, 0.3, 0.6, 0.3, 0.05);
        });
        // 메뉴 「이동」 도 같은 지도
        Prop ks = st.panel("key_shift", lx - 0.15, 2.35, lz + 0.4, 0);
        Prop kf = st.panel("key_f", lx + 0.55, 2.35, lz + 0.4, 0);
        ks.show(jump + 6, 5, 2.2).hide(jump + 36, 4);
        kf.show(jump + 8, 5, 2.2).hide(jump + 36, 4);
        Prop mv = st.text("§b→ 「이동」", lx + 0.2, 1.8, lz + 0.4, 0);
        mv.show(jump + 10, 5, 0.8).hide(jump + 36, 4);
        // 다른 섬: 항구 뱃사공 → 세계 지도
        int fy = jump + 40;
        double px0 = 1.75;
        stroll(st, me, dx, dzz, px0, fz, fy, 10);
        key(st, "mouse_r", px0, 2.4, fz + 0.1, 2.6, fy + 10, fy + 18, fy + 32);
        st.on(fy + 18, () -> {
            st.walk(me, px0, 0, fz, yawTo(px0, fz, fx, fz));
            me.play("st_reach", 1F);
        });
        st.on(fy + 22, () -> {
            ferry.play("st_offer", 1F);
            st.sound("block.bell.use", fx, 1.5, fz, 0.6, 1.2);
        });
        int mp = fy + 26;
        Prop map = st.panel("screen_map", 0, SCREEN_Y, SCREEN_Z, 0);
        map.show(mp, 8, k / 2);
        st.on(mp, () -> st.sound("item.book.page_turn", 0, 2, -0.5, 0.8, 1.0));
        // 검은 섬 = 아직 (레벨 · 전투력)
        double[] rift = {61, 50};
        Prop lock = st.item(Theater.model(Mmorpg.NS + ":vui/lock"), ItemDisplayContext.GUI, px(rift[0], rift[1], 0.04)[0], px(rift[0], rift[1], 0.04)[1],
                px(rift[0], rift[1], 0.04)[2], 0);
        lock.show(mp + 12, 5, m);
        label(st, "§7레벨 · 전투력", rift[0] + 4, rift[1] + 14, mp + 14, mp + 44, 0.6);
        Prop cur2 = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur2.show(mp + 18, 4, k);
        double[] farm = {126, 114};
        int t2 = press(st, cur2, mp + 22, 20, farm[0], farm[1]);
        Prop fg = glowAt(st, farm[0], farm[1], t2, 2.0);
        pulse(fg, t2 + 6, k * 2.0);
        label(st, "§a§l농장 섬", farm[0], farm[1] - 22, t2 + 2, t2 + 18, 0.8);
        int sail = t2 + 10;
        map.hide(sail, 8);
        lock.hide(sail, 4);
        fg.hide(sail, 4);
        cur2.hide(sail, 3);
        // 배에 타서 떠남
        int board = sail + 10;
        double sx = bx0 - 0.4, sy = 0.1;
        st.on(board, () -> {
            st.walk(me, sx, sy, bz0, -90F);
            st.fx(ParticleTypes.SPLASH, sx, 0.2, bz0, 16, 0.4, 0.1, 0.3, 0.1);
            st.sound("entity.boat.paddle_water", sx, 0.3, bz0, 0.8, 1.0);
            ferry.play("st_salute", 1F);
        });
        int go = board + 6;
        int dur = 70;
        double dist = 3.6;
        boat.move(go, dur, dist, 0, -0.3, Ease.IN);
        for (int i = 0; i <= dur; i++) {
            double f = i / (double) dur;
            double e = f * f;
            double x = sx + dist * e, z = bz0 - 0.3 * e;
            st.on(go + i, () -> st.walk(me, x, sy, z, -90F));
        }
        st.every(go, go + dur, 5, n -> {
            double f = n * 5.0 / dur;
            double x = bx0 + dist * f * f;
            st.fx(ParticleTypes.SPLASH, x - 1.1, 0.0, bz0, 8, 0.2, 0.05, 0.4, 0.1);
            st.fx(ParticleTypes.BUBBLE_POP, x - 1.2, 0.0, bz0, 4, 0.3, 0.02, 0.3, 0.02);
        });
        st.every(go, go + dur, 12, n -> st.sound("entity.boat.paddle_water", bx0 + n * 0.4, 0.2, bz0, 0.6, 0.9 + n * 0.05));
        int end = go + dur + 10;

        shots.add(shot(st, v(0.0, 2.8, 6.8), v(-0.4, 2.4, 5.6), v(-0.2, 0.9, -0.5), v(-0.3, 0.9, -0.5), 40));
        shots.add(shot(st, v(-1.1, 2.0, 2.6), v(-1.4, 1.95, 2.2), v(-2.4, 1.2, -1.1), v(-2.4, 1.25, -1.2), 70 - 40));
        shots.add(shot(st, v(0, 1.95, 3.35), v(0.1, 1.9, 3.1), v(0, 1.95, -0.6), v(0.1, 1.9, -0.6), gone - 70));
        shots.add(shot(st, v(-0.2, 2.3, 5.4), v(-0.2, 2.2, 5.0), v(-0.4, 1.2, -0.2), v(-0.3, 1.2, -0.2), fy - gone));
        shots.add(shot(st, v(0.4, 2.0, 3.2), v(0.7, 1.95, 2.9), v(2.2, 1.25, -0.6), v(2.3, 1.25, -0.6), mp - fy));
        shots.add(shot(st, v(0, 1.95, 3.35), v(0.15, 1.9, 3.1), v(0, 1.95, -0.6), v(0.2, 1.9, -0.6), sail + 4 - mp));
        shots.add(shot(st, v(0.8, 2.4, 3.4), v(2.6, 2.5, 3.6), v(2.2, 0.8, -2.0), v(4.4, 0.9, -2.3), end - (sail + 4)));

        lines.add(new Cutscene.Line(2, 40, null, "§b§l이동\n§f섬 안 · 다른 섬"));
        lines.add(new Cutscene.Line(40, 70, "브란", "빛나는 돌 = 이동 지점"));
        lines.add(new Cutscene.Line(70, gone, "브란", "누르면 섬 지도 — 핀을 고르면 그 자리로"));
        lines.add(new Cutscene.Line(gone, jump + 6, "브란", "1초 모으면 슝!"));
        lines.add(new Cutscene.Line(jump + 6, fy, "브란", "메뉴 「이동」 도 같은 지도다"));
        lines.add(new Cutscene.Line(fy, mp + 10, "브란", "다른 섬은 항구의 뱃사공에게"));
        lines.add(new Cutscene.Line(mp + 10, t2 - 4, "브란", "검은 섬은 아직 — 레벨 · 전투력이 모자라다"));
        lines.add(new Cutscene.Line(t2 - 4, end, "브란", "열린 섬을 누르면 배로!"));
        return end;
    }

    // ------------------------------------------------------------ 보스 제단

    /** 보스 체력 막대 (20칸) */
    static String hpBar(int pct) {
        int cells = Math.max(0, Math.min(20, Math.round(pct / 5F)));
        StringBuilder b = new StringBuilder("§c§l허수아비 왕\n§c");
        for (int i = 0; i < 20; i++) {
            if (i == cells) b.append("§8");
            b.append('■');
        }
        return b.toString();
    }

    static int boss(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.STONE_BRICKS.defaultBlockState(), -4, 4, -3, 3, 2);
        double cx = 0, cz = -0.4, R = 2.6;
        Prop ring = lay(st.panel("circle_boss", cx, 0.03, cz, 2 * R / 64 / Theater.PX));
        ring.spin(0, 0.3);
        Prop altar = st.item(Theater.model("rpg:altar_scarecrow_king"), ItemDisplayContext.NONE, cx, 0.5, cz, 1.0);
        // 파티 (나 · 동료) 가 원 안으로
        RigActor me = st.me(SWORD, -3.4, 0, 2.6, yawTo(-3.4, 2.6, -1.0, 1.0));
        RigActor ally = st.actor(ALLY, -3.9, 0, 1.6, yawTo(-3.9, 1.6, 0.9, 1.1));
        double mx = -1.0, mz = 1.0, ax = 0.9, az = 1.1;
        stroll(st, me, -3.4, 2.6, mx, mz, 40, 20);
        stroll(st, ally, -3.9, 1.6, ax, az, 44, 26);
        st.on(66, () -> {
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                st.fx(ParticleTypes.END_ROD, cx + Math.cos(a) * R, 0.2, cz + Math.sin(a) * R, 1, 0.02, 0.05, 0.02, 0.02);
            }
            st.sound("block.beacon.ambient", cx, 1, cz, 0.8, 1.2);
        });
        ring.scale(66, 4, 2 * R / 64 / Theater.PX * 1.06, Ease.OUT).scale(70, 8, 2 * R / 64 / Theater.PX, Ease.SMOOTH);
        face(st, me, mx, mz, cx, cz, 61);
        face(st, ally, ax, az, cx, cz, 71);
        // 도전 → 결계
        Prop ask = card(st, "§c§l허수아비 왕\n§f[ §c도전 §f]", cx - 0.2, 2.2, 1.5);
        ask.show(74, 6, 0.75);
        pulse(ask, 86, 0.75);
        st.on(86, () -> st.sound("ui.button.click", cx, 2, 1.5, 0.8, 1.2));
        ask.hide(94, 4);
        ItemStack wallSt = new ItemStack(Items.PAPER);
        wallSt.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("vfx/boss_barrier"));
        wallSt.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(0xF2A65A)));
        int n = 22;
        double h = 3.0;
        double w = 2 * R * Math.tan(Math.PI / n) + 0.04;
        int rise = 92, down = 276;
        for (int i = 0; i < n; i++) {
            double th = 2 * Math.PI * (i + 0.5) / n;
            double x = cx + Math.cos(th) * R, z = cz + Math.sin(th) * R;
            Prop p = yaw(st.item(wallSt.copy(), ItemDisplayContext.NONE, x, 0.01, z, 0), Math.toDegrees(-(th + Math.PI / 2)));
            p.scale3(0, 0, w, 0.02, 1, Ease.LINEAR);
            p.scale3(rise, 14, w, h, 1, Ease.OUT).move(rise, 14, x, h / 2, z, Ease.OUT);
            p.scale3(down, 10, w, 0.02, 1, Ease.IN).move(down, 10, x, 0.01, z, Ease.IN);
        }
        st.on(rise, () -> {
            st.sound("block.beacon.activate", cx, 1, cz, 1.0, 0.7);
            st.sound("block.respawn_anchor.charge", cx, 1, cz, 0.6, 1.0);
        });
        Prop wl = st.text("§6§l결계", 2.3, 2.9, 1.0, 0);
        wl.show(rise + 6, 6, 0.8).hide(rise + 32, 4);
        // 보스가 솟음 (허수아비 왕 — 블록으로 지은 큰 허수아비 · 호박등 머리 · 금관)
        int up = 116;
        altar.scale(up - 8, 6, 1.3, Ease.OUT).hide(up - 2, 3);
        st.on(up - 2, () -> {
            st.fx(ParticleTypes.EXPLOSION, cx, 0.6, cz, 2, 0.3, 0.2, 0.3, 0);
            st.fx(ParticleTypes.LARGE_SMOKE, cx, 0.4, cz, 30, 0.8, 0.2, 0.8, 0.03);
            st.sound("entity.generic.explode", cx, 1, cz, 0.5, 0.8);
        });
        double sink = -5.6, bz = cz - 0.3;
        Group boss = new Group();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        boss.block(st, Blocks.OAK_LOG.defaultBlockState(), cx, 0, bz, 0.42, 3.6, 0.42, 0, sink, 0);
        boss.block(st, Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X), cx, 2.75, bz, 3.2, 0.34, 0.34, 0, sink, 0);
        boss.block(st, Blocks.HAY_BLOCK.defaultBlockState(), cx, 1.75, bz, 1.5, 1.6, 1.05, 0, sink, 0);
        boss.block(st, Theater.state("red_wool", Blocks.NETHER_WART_BLOCK), cx, 1.3, bz - 0.6, 1.7, 2.1, 0.08, 0, sink, 0);
        boss.block(st, Blocks.JACK_O_LANTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), cx, 3.45, bz + 0.05, 1.25, 1.25, 1.25, 0,
                sink, 0);
        List<Prop> crown = new ArrayList<>();
        crown.add(boss.block(st, gold, cx, 4.7, bz + 0.05, 1.3, 0.24, 1.3, 0, sink, 0));
        for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            crown.add(boss.block(st, gold, cx + c[0] * 0.5, 4.94, bz + 0.05 + c[1] * 0.5, 0.24, 0.42, 0.24, 0, sink, 0));
        }
        Prop scythe = boss.add(st.item("rpg:scythe_abyss_l30", cx + 1.75, 2.55 + sink, bz + 0.3, 3.0), cx + 1.75, 2.55, bz + 0.3);
        scythe.turn(0, 0, 0, 0, -20, Ease.LINEAR);
        boss.move(up, 24, 0, 0, 0, Ease.OUT);
        st.every(up, up + 22, 3, i -> st.fx(ParticleTypes.LARGE_SMOKE, cx, 0.3, bz, 8, 0.9, 0.2, 0.9, 0.02));
        st.on(up + 12, () -> st.sound("entity.ravager.roar", cx, 3, cz, 1.0, 0.8));
        // 체력 막대 · 남은 시간
        Prop hp = st.text(hpBar(100), cx, 5.5, bz, 0);
        hp.show(up + 26, 6, 1.0);
        Prop timer = st.text("§7남은 시간 §f5:00", cx, 6.05, bz, 0);
        timer.show(up + 28, 6, 0.65);
        for (int s = 1; s <= 7; s++) {
            String t = "§7남은 시간 §f4:" + (60 - s < 10 ? "0" : "") + (60 - s);
            st.on(up + 28 + s * 20, () -> timer.text(t));
        }
        // 싸움 — 숫자 색: 흰색 · 치명타 노랑 · 속성은 제 색
        int f1 = 150;
        st.on(f1, () -> me.play("slash_h", 1F));
        st.on(f1 + 4, () -> st.sound("entity.player.attack.strong", cx, 2, bz, 0.8, 1.0));
        dmg(st, "8,420", false, null, cx - 0.6, 3.1, bz + 1.5, f1 + 4);
        st.on(f1 + 4, () -> hp.text(hpBar(93)));
        st.on(f1 + 12, () -> ally.play("slash_v", 1F));
        st.on(f1 + 16, () -> {
            st.fx(ParticleTypes.CRIT, cx + 0.4, 2.0, bz + 0.6, 16, 0.3, 0.3, 0.3, 0.3);
            st.sound("entity.player.attack.crit", cx, 2, bz, 0.8, 1.0);
            hp.text(hpBar(80));
        });
        dmg(st, "21,560", true, null, cx + 0.5, 3.5, bz + 1.5, f1 + 16);
        st.on(f1 + 26, () -> me.play("rn_flame_slash", 1F));
        st.on(f1 + 33, () -> {
            st.fx(ParticleTypes.FLAME, cx, 1.9, bz + 0.5, 30, 0.6, 0.6, 0.4, 0.05);
            st.fx(new DustParticleOptions(0xFF6B1A, 1.4F), cx, 2.0, bz + 0.5, 16, 0.6, 0.5, 0.4, 0);
            st.sound("item.firecharge.use", cx, 2, bz, 0.8, 1.0);
            hp.text(hpBar(70));
        });
        dmg(st, "15,300", false, "fire", cx - 0.4, 3.0, bz + 1.5, f1 + 33);
        dmg(st, "38,900", true, "fire", cx + 0.15, 3.8, bz + 1.5, f1 + 39);
        st.on(f1 + 39, () -> hp.text(hpBar(52)));
        // 패턴: 빨간 바닥 → 피함 → 내려찍기
        int warn = 196;
        Prop red = lay(st.panel("circle_boss", mx, 0.05, mz, 0));
        red.show(warn, 5, 6.0).spin(warn, 3);
        red.scale(warn + 6, 4, 6.8, Ease.OUT).scale(warn + 10, 4, 6.0, Ease.SMOOTH);
        st.on(warn, () -> st.sound("block.note_block.bass", mx, 0.5, mz, 0.8, 0.6));
        double ex = -1.9, ez = 0.2;
        stroll(st, me, mx, mz, ex, ez, warn + 8, 8);
        boss.move(warn + 10, 6, 0, 0.6, 0, Ease.OUT);
        boss.move(warn + 16, 3, 0, -0.25, 0, Ease.IN);
        boss.move(warn + 19, 7, 0, 0, 0, Ease.SMOOTH);
        int slam = warn + 19;
        red.hide(slam + 1, 3);
        st.on(slam, () -> {
            st.fx(ParticleTypes.EXPLOSION, mx, 0.3, mz, 3, 0.4, 0.1, 0.4, 0);
            st.fx(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()), mx, 0.2, mz, 30, 0.6, 0.1, 0.6, 0.15);
            st.sound("entity.generic.explode", mx, 0.5, mz, 0.6, 0.9);
            st.sound("entity.zombie.attack_wooden_door", mx, 0.5, mz, 0.6, 0.7);
        });
        Prop safe = st.text("§a§l피했다!", ex, 2.3, ez, 0);
        safe.show(slam + 2, 5, 0.75).hide(slam + 20, 4);
        face(st, me, ex, ez, cx, cz, slam + 6);
        // 마무리
        int f2 = 226;
        st.on(f2, () -> me.play("skill_slash", 1F));
        st.on(f2 + 5, () -> {
            st.fx(ParticleTypes.SWEEP_ATTACK, cx - 0.5, 1.8, bz + 0.6, 3, 0.3, 0.2, 0.2, 0);
            st.sound("entity.player.attack.sweep", cx, 2, bz, 0.8, 1.0);
            hp.text(hpBar(30));
        });
        dmg(st, "24,510", true, null, cx - 0.5, 3.4, bz + 1.5, f2 + 5);
        st.on(f2 + 10, () -> ally.play("thrust", 1F));
        st.on(f2 + 14, () -> hp.text(hpBar(22)));
        dmg(st, "9,970", false, null, cx + 0.6, 3.0, bz + 1.5, f2 + 14);
        st.on(f2 + 20, () -> me.play("rn_thunder_slash", 1F));
        st.on(f2 + 28, () -> {
            st.fx(ParticleTypes.ELECTRIC_SPARK, cx, 2.2, bz + 0.5, 40, 0.7, 0.8, 0.5, 0.3);
            st.fx(new DustParticleOptions(0xB861FF, 1.4F), cx, 2.2, bz + 0.5, 20, 0.6, 0.8, 0.4, 0);
            st.sound("entity.lightning_bolt.thunder", cx, 3, bz, 0.25, 1.6);
            hp.text(hpBar(10));
        });
        dmg(st, "19,880", false, "thunder", cx - 0.3, 3.1, bz + 1.5, f2 + 28);
        dmg(st, "46,020", true, "thunder", cx + 0.2, 3.9, bz + 1.5, f2 + 34);
        int die = f2 + 40;
        st.on(die - 2, () -> hp.text(hpBar(0)));
        st.on(die, () -> {
            flash(st, cx, 2.5, bz);
            st.fx(ParticleTypes.EXPLOSION, cx, 2.5, bz, 4, 0.8, 1.0, 0.6, 0);
            st.fx(ParticleTypes.LARGE_SMOKE, cx, 2.0, bz, 30, 0.8, 1.2, 0.6, 0.04);
            st.sound("entity.generic.explode", cx, 2, bz, 0.6, 1.0);
            st.sound("entity.player.levelup", cx, 2, bz, 0.7, 1.0);
        });
        // 금관은 굴러떨어짐 (몸은 사라짐)
        for (int i = 0; i < crown.size(); i++) crown.get(i).toss(die, 14, cx + 0.2 + i * 0.18, 0.12, bz + 1.4 + (i % 2) * 0.2, 1.2).hide(die + 44, 6);
        for (Prop p : boss.ps) if (!crown.contains(p)) p.hide(die + 2, 10);
        hp.hide(die, 4);
        timer.hide(die, 4);
        // 보상
        int loot = die + 10;
        Prop cube = st.item("rpg:gear_cube_harvest_rare", cx, 1.2, bz, 0);
        cube.show(loot, 6, 0.7).spin(loot, 6).toss(loot + 6, 16, ex + 0.3, 1.1, ez + 0.1, 0.8).hide(loot + 22, 3);
        for (int i = 0; i < 4; i++) {
            Prop c = st.item("rpg:gold_coin", cx, 1.4, bz, 0).billboard();
            double tx = i % 2 == 0 ? ex : ax, tzz = i % 2 == 0 ? ez : az;
            c.show(loot + 2 + i * 2, 3, 0.35).toss(loot + 4 + i * 2, 14, tx, 1.2, tzz, 0.9).hide(loot + 18 + i * 2, 3);
        }
        Prop lc = st.text("§d§l장비 상자", ex + 0.2, 2.2, ez, 0);
        lc.show(loot + 22, 5, 0.75).hide(loot + 44, 4);
        Prop lg = st.text("§6§l골드", ax, 2.3, az, 0);
        lg.show(loot + 24, 5, 0.75).hide(loot + 44, 4);
        st.on(loot + 22, () -> st.sound("entity.experience_orb.pickup", cx, 1, cz, 0.8, 1.1));
        st.on(loot + 30, () -> {
            me.play("st_cheer", 1F);
            ally.play("st_salute", 1F);
        });
        // 재사용 대기는 사람마다 (나 · 동료 10:00 — 처음 오는 사람은 바로 도전)
        int cd = loot + 46;
        for (double[] p : new double[][] {{ex, ez}, {ax, az}}) {
            Prop hg = st.item("rpg:icon/hourglass", p[0], 2.75, p[1], 0).billboard();
            hg.show(cd, 6, 0.45);
            Prop tt = st.text("§6§l10:00", p[0], 2.3, p[1], 0);
            tt.show(cd + 2, 6, 0.7);
        }
        st.on(cd, () -> st.sound("block.note_block.chime", cx, 1.5, cz, 0.6, 0.9));
        RigActor other = st.actor(STRANGER, 6.2, 0, 3.2, yawTo(6.2, 3.2, 1.6, -0.1));
        other.scaleTo(0.01F);
        st.on(cd + 2, () -> other.scaleTo(1F));
        stroll(st, other, 6.2, 3.2, 1.6, -0.1, cd + 2, 26);
        Prop ok = st.text("§a§l도전 가능!", 1.6, 2.4, -0.1, 0);
        ok.show(cd + 28, 6, 0.8);
        pulse(ok, cd + 36, 0.8);
        st.on(cd + 28, () -> st.sound("entity.experience_orb.pickup", 1.6, 1.5, -0.1, 0.6, 1.5));
        int end = cd + 64;

        shots.add(shot(st, v(0, 4.4, 7.2), v(0, 3.6, 6.2), v(0, 0.6, -0.4), v(0, 0.7, -0.4), 40));
        shots.add(shot(st, v(-4.2, 2.3, 4.6), v(-3.4, 2.1, 4.0), v(-1.0, 1.0, 0.4), v(-0.6, 1.2, 0.0), rise - 40));
        shots.add(shot(st, v(0.6, 1.8, 5.6), v(0.3, 2.4, 5.0), v(0, 1.6, -0.6), v(0, 3.0, -0.6), f1 - 4 - rise));
        shots.add(shot(st, v(-3.4, 3.0, 4.6), v(-2.8, 2.8, 4.2), v(0, 2.9, -0.4), v(-0.3, 2.6, -0.3), f2 - 2 - (f1 - 4)));
        shots.add(shot(st, v(3.3, 2.9, 4.3), v(2.9, 2.7, 3.9), v(-0.2, 2.8, -0.4), v(-0.4, 2.5, -0.4), loot - 2 - (f2 - 2)));
        shots.add(shot(st, v(0, 2.6, 4.6), v(0, 2.2, 4.0), v(-0.4, 1.2, 0.4), v(-0.4, 1.1, 0.5), cd - 2 - (loot - 2)));
        shots.add(shot(st, v(0.6, 3.0, 6.0), v(1.0, 3.2, 6.6), v(0.2, 1.3, 0.4), v(0.4, 1.3, 0.2), end - (cd - 2)));

        lines.add(new Cutscene.Line(2, 40, null, "§c§l보스 제단\n§f원 안에서 도전"));
        lines.add(new Cutscene.Line(40, 72, "브란", "파티는 모두 원 안으로"));
        lines.add(new Cutscene.Line(72, up - 4, "브란", "도전하면 결계가 닫힌다"));
        lines.add(new Cutscene.Line(up - 4, f1, "브란", "보스 등장!"));
        lines.add(new Cutscene.Line(f1, warn, "브란", "숫자: 흰색 · 치명타는 노랑 · 속성은 제 색"));
        lines.add(new Cutscene.Line(warn, f2, "브란", "바닥이 빨개지면 피해라!"));
        lines.add(new Cutscene.Line(f2, loot, "브란", "제한 시간 안에 쓰러뜨려라"));
        lines.add(new Cutscene.Line(loot, cd, "브란", "보상!"));
        lines.add(new Cutscene.Line(cd, end, "브란", "재사용 대기는 사람마다 — 처음 오는 사람은 바로 도전"));
        return end;
    }

    // ------------------------------------------------------------ 장터 · 뽑기 · 창고 (큰 화면)

    static int market(Stage st, List<Cutscene.Shot> shots, List<Cutscene.Line> lines) {
        st.room();
        st.floor(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), -4, 4, -3, 3, 2);
        RigActor bran = st.actor(BRAN, -2.25, 0, 0.35, yawTo(-2.25, 0.35, 0.5, 4));
        double k = SCREEN_K, m = 16 * P;
        Prop screen = openMenu(st, bran);
        double[] c0 = tip(190, 200);
        Prop cur = st.panel("cursor", c0[0], c0[1], c0[2], 0);
        cur.show(58, 4, k);
        // 「장터」 타일 (칸 5 ~ 6 · 줄 2 ~ 4) → 사고팔기 (값표 물건 셋 · 금화 → 산 물건)
        int t1 = press(st, cur, 62, 22, 135, 94);
        screen.hide(t1 + 4, 6);
        cur.hide(t1 + 2, 3);
        String[][] goods = {{SWORD, "§61,500 §7골드"}, {"rpg:artifact_ring_rare", "§6800 §7골드"}, {"rpg:rune_storm_rare", "§62,400 §7골드"}};
        List<Prop> items = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            double x = -1.1 + i * 1.1;
            Prop it = st.item(goods[i][0], x, 2.15, -0.4, 0);
            it.show(t1 + 10 + i * 4, 6, 0.8).spin(t1 + 10, 4);
            items.add(it);
            Prop tag = card(st, goods[i][1], x, 1.42, -0.4);
            tag.show(t1 + 14 + i * 4, 5, 0.65).hide(t1 + 60, 4);
            Prop pt = st.item("rpg:icon/price_tag", x - 0.42, 1.55, -0.35, 0).billboard();
            pt.show(t1 + 14 + i * 4, 5, 0.3).hide(t1 + 60, 4);
            st.on(t1 + 10 + i * 4, () -> st.sound("entity.item.pickup", 0, 2, -0.4, 0.5, 1.2 + Math.random() * 0.3));
        }
        int buy = t1 + 34;
        Prop coin = st.item("rpg:gold_coin", -1.6, 1.4, 0.8, 0).billboard();
        coin.show(buy, 4, 0.4).toss(buy + 2, 12, 0.0, 2.0, -0.3, 0.4).hide(buy + 14, 3);
        st.on(buy + 14, () -> {
            st.sound("entity.experience_orb.pickup", 0, 2, -0.4, 0.7, 1.1);
            st.sound("block.chain.place", 0, 2, -0.4, 0.6, 1.4);
        });
        items.get(1).move(buy + 16, 12, 0.0, 1.8, 1.8, Ease.IN).hide(buy + 24, 4);
        items.get(0).hide(t1 + 60, 4);
        items.get(2).hide(t1 + 60, 4);
        Prop bought = st.text("§a§l샀다!", 0, 2.7, -0.3, 0);
        bought.show(buy + 16, 5, 0.85).hide(buy + 34, 4);
        // 다시 메뉴 홈 → 「뽑기」 (칸 7 ~ 8)
        int back = t1 + 66;
        screen.show(back, 8, k);
        cur.show(back + 4, 4, k);
        int t2 = press(st, cur, back + 8, 18, 171, 94);
        swap(st, screen, t2 + 4, "screen_gacha");
        List<Prop> gacha = new ArrayList<>();
        gacha.add(icon(st, "rpg:rune_ticket", slot(4, 1), m, t2 + 4));
        gacha.add(icon(st, "rpg:rune_ticket", slot(4, 5), m, t2 + 4));
        gacha.add(label(st, "§f×1", slot(4, 2)[0], slot(4, 2)[1] + 4, t2 + 4, 0, 0.6));
        gacha.add(label(st, "§f×5", slot(4, 6)[0], slot(4, 6)[1] + 4, t2 + 4, 0, 0.6));
        int t3 = press(st, cur, t2 + 10, 18, 72, 112);
        double[] gc = px(108, 66, 0.1);
        st.every(t3 + 2, t3 + 22, 4, i -> {
            st.fx(ParticleTypes.END_ROD, gc[0], gc[1], gc[2] + 0.2, 2, 0.45, 0.35, 0.03, 0.02);
            st.fx(new DustParticleOptions(0xB078FF, 0.9F), gc[0], gc[1], gc[2] + 0.2, 4, 0.5, 0.4, 0.03, 0);
        });
        st.on(t3 + 4, () -> st.sound("block.end_portal_frame.fill", gc[0], gc[1], 0, 0.8, 0.9));
        Prop big = st.item(Theater.model("rpg:rune_tidalwave_hero"), ItemDisplayContext.GUI, gc[0], gc[1], gc[2] + 0.04, 0);
        big.show(t3 + 22, 8, 44 * P);
        pulse(big, t3 + 30, 44 * P);
        st.on(t3 + 22, () -> {
            st.fx(ParticleTypes.END_ROD, gc[0], gc[1], gc[2] + 0.3, 8, 0.3, 0.3, 0.05, 0.05);
            st.fx(ParticleTypes.TOTEM_OF_UNDYING, gc[0], gc[1] - 0.4, gc[2] + 0.3, 8, 0.3, 0.1, 0.05, 0.2);
            st.sound("entity.player.levelup", gc[0], gc[1], 0, 0.8, 1.2);
            st.sound("block.amethyst_block.chime", gc[0], gc[1], 0, 0.8, 1.0);
        });
        Prop hero = label(st, "§5§l영웅 룬!", 108, 100, t3 + 26, 0, 0.9);
        int t4 = t3 + 50;
        big.hide(t4, 4);
        hero.hide(t4, 4);
        for (Prop g : gacha) g.hide(t4, 3);
        // 「돌아가기」 (0, 0) → 홈 → 「창고」 (5, 1)
        int t5 = press(st, cur, t4, 16, 36, 40);
        swap(st, screen, t5 + 4, "screen_home");
        int t6 = press(st, cur, t5 + 8, 16, 54, 130);
        swap(st, screen, t6 + 4, "screen_storage");
        // 상자 다섯: 1 · 2 열림 · 3 = 다음에 살 것 · 4 · 5 잠김
        icon(st, Mmorpg.NS + ":vui/lock_buy", slot(2, 4), m, t6 + 4);
        icon(st, Mmorpg.NS + ":vui/lock", slot(2, 6), m, t6 + 4);
        icon(st, Mmorpg.NS + ":vui/lock", slot(2, 8), m, t6 + 4);
        int t7 = press(st, cur, t6 + 10, 16, 36, 76);
        glowAt(st, 36, 76, t7, 1.1);
        label(st, "§d§l큰 상자 54칸", 64, 30, t7 + 2, t7 + 34, 0.7);
        st.on(t7, () -> st.sound("block.ender_chest.open", 0, 2, -0.5, 0.7, 1.0));
        int t8 = press(st, cur, t7 + 18, 16, 108, 76);
        Prop bg = glowAt(st, 108, 76, t8, 1.1);
        pulse(bg, t8 + 6, k * 1.1);
        label(st, "§6§l골드로 늘리기", 128, 30, t8 + 2, 0, 0.7);
        st.on(t8, () -> st.sound("entity.experience_orb.pickup", 0, 2, -0.5, 0.6, 0.9));
        int end = t8 + 40;
        cur.hide(end - 16, 4);
        st.on(end - 24, () -> {
            bran.moveTo(st.at(-2.25, 0, 0.35), yawTo(-2.25, 0.35, 0.5, 5));
            bran.play("st_salute", 1F);
        });

        shots.add(shot(st, v(0.9, 2.4, 6.2), v(0.3, 2.15, 4.6), v(0, 2.05, 0), v(0, 2.1, -0.3), 44));
        shots.add(shot(st, v(0.2, 2.15, 4.4), v(0, 2.0, 3.35), v(0, 2.3, -0.6), v(0, 1.95, -0.6), t1 + 2 - 44));
        shots.add(shot(st, v(0, 2.2, 3.8), v(0.2, 2.1, 3.5), v(0, 1.9, -0.4), v(0, 1.9, -0.4), back - (t1 + 2)));
        shots.add(shot(st, v(0.1, 2.0, 3.3), v(0.3, 1.95, 3.05), v(0.1, 2.05, -0.6), v(0.25, 2.0, -0.6), t4 - back));
        shots.add(shot(st, v(-0.2, 2.05, 3.1), v(-0.3, 2.1, 2.9), v(-0.2, 2.1, -0.6), v(-0.3, 2.15, -0.6), end - 24 - t4));
        shots.add(shot(st, v(0.2, 2.1, 3.3), v(0.5, 2.4, 5.6), v(-0.6, 1.8, -0.4), v(-0.8, 1.8, -0.4), 24));

        lines.add(new Cutscene.Line(2, 42, null, "§6§l장터 §f· §d뽑기 §f· §b창고\n§f모두 메뉴 홈에서"));
        lines.add(new Cutscene.Line(44, t1, "브란", "Shift + F → 「장터」"));
        lines.add(new Cutscene.Line(t1, back, "브란", "다른 사람이 올린 물건을 사고판다"));
        lines.add(new Cutscene.Line(back, t3 - 6, "브란", "「뽑기」 — 뽑기권으로 룬을 뽑는다"));
        lines.add(new Cutscene.Line(t3 - 6, t4, "브란", "1회 · 5회 — 무엇이 나올까?"));
        lines.add(new Cutscene.Line(t4, t7 + 2, "브란", "「창고」 — 큰 상자에 넣어 둔다"));
        lines.add(new Cutscene.Line(t7 + 2, end, "브란", "상자는 골드로 늘린다"));
        return end;
    }
}
