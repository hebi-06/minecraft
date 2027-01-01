package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.random;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Tasks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2027-01-01 큰 덩어리 보스의 굵은 그림 (사용자 사진 「타이탄 크래그」 · "이런 사진 느낌으로"): 납작한 색 블록 표시 몇 개로 만든 네모 예고 · 터지는 기둥 · 파편 · 빛줄기.
 * 파티클 원 · 무늬 대신 네모와 덩어리 — 보스 모델 (tools/chunky.py) 과 같은 말투. 색은 둘: 해 (주황 테 + 노랑) · 밤 (자홍 테 + 보라).
 */
public final class Chunky {
    private Chunky() {}

    static BlockState st(String id, net.minecraft.world.level.block.Block fallback) {
        return LokiActs.st(id, fallback);
    }

    static BlockState gold() {
        return st("yellow_concrete", Blocks.GOLD_BLOCK);
    }

    static BlockState goldRim() {
        return st("orange_concrete", Blocks.GOLD_BLOCK);
    }

    static BlockState white() {
        return st("snow_block", Blocks.QUARTZ_BLOCK); // 흰 콘크리트는 회색으로 보임 (207) → 눈 블록 (249)
    }

    static BlockState dark() {
        return st("black_concrete", Blocks.BLACKSTONE);
    }

    static BlockState night() {
        return st("purple_concrete", Blocks.AMETHYST_BLOCK);
    }

    static BlockState nightRim() {
        return st("magenta_concrete", Blocks.AMETHYST_BLOCK);
    }

    static BlockState deep() {
        return st("blue_concrete", Blocks.OBSIDIAN);
    }

    /** 가로 방향 dir 이 몸 틀의 +x 가 되는 회전 */
    static Quaternionf yaw(Vec3 dir) {
        return new Quaternionf().rotateY((float) -Math.atan2(dir.z, dir.x));
    }

    /** 가운데가 (엔티티 자리 + off) 인 상자의 변환 */
    static com.mojang.math.Transformation box(Vec3 off, double sx, double sy, double sz, Quaternionf q) {
        Vector3f h = new Vector3f((float) (sx / 2), (float) (sy / 2), (float) (sz / 2));
        q.transform(h);
        return FxDisplays.of(new Vec3(off.x - h.x(), off.y - h.y(), off.z - h.z()), q, sx, sy, sz);
    }

    static Display.BlockDisplay put(ServerLevel l, Vec3 at, BlockState s, Vec3 off, double sx, double sy, double sz, Quaternionf q, int life, int light) {
        return FxDisplays.block(l, at, s, box(off, sx, sy, sz, q), life, FxDisplays.light(light, 15));
    }

    /** wait 틱 뒤 ticks 동안 그 모양으로 */
    static void then(Display d, int wait, com.mojang.math.Transformation t, int ticks) {
        if (d == null) return;
        Tasks.later(Math.max(1, wait), () -> {
            if (!d.isRemoved()) FxDisplays.move(d, t, Math.max(1, ticks));
        });
    }

    // ------------------------------------------------------------ 예고

    /** 네모 예고: 가운데 c (바닥) · 길이 방향 dir · 길이 len · 폭 w — 테두리 판 위로 안쪽 판이 ticks 동안 차오름 (다 차면 터짐) */
    public static void square(ServerLevel l, Vec3 c, Vec3 dir, double len, double w, int ticks, boolean night) {
        Quaternionf q = yaw(dir);
        double j = random() * 0.012;
        Vec3 at = new Vec3(c.x, c.y, c.z);
        put(l, at, night ? nightRim() : goldRim(), new Vec3(0, 0.04 + j, 0), len, 0.05, w, q, ticks + 1, 15);
        Display.BlockDisplay in = put(l, at, night ? night() : gold(), new Vec3(0, 0.07 + j, 0), len * 0.06, 0.06, w * 0.06, q, ticks + 1, 15);
        double rim = Math.min(0.7, Math.min(len, w) * 0.14);
        then(in, 2, box(new Vec3(0, 0.07 + j, 0), len - rim * 2, 0.06, w - rim * 2, q), ticks - 2);
    }

    /** 작은 네모 예고 (표시 하나 — 한꺼번에 많이 깔 때): 안쪽에서 차오르는 판 하나 */
    public static void plate(ServerLevel l, Vec3 c, Vec3 dir, double len, double w, int ticks, boolean night) {
        Quaternionf q = yaw(dir);
        double y = 0.06 + random() * 0.012;
        Display.BlockDisplay in = put(l, c, night ? night() : gold(), new Vec3(0, y, 0), len * 0.3, 0.06, w * 0.3, q, ticks + 1, 15);
        then(in, 2, box(new Vec3(0, y, 0), len - 0.9, 0.06, w - 0.9, q), ticks - 2);
    }

    /** 그 네모 안인지 (가로) */
    public static boolean inSquare(Vec3 p, Vec3 c, Vec3 dir, double len, double w, double pad) {
        double dx = p.x - c.x;
        double dz = p.z - c.z;
        double a = dx * dir.x + dz * dir.z;
        double b = -dx * dir.z + dz * dir.x;
        return Math.abs(a) <= len / 2 + pad && Math.abs(b) <= w / 2 + pad;
    }

    // ------------------------------------------------------------ 터짐

    /** 네모에서 덩어리 기둥이 솟아 가늘어지며 사라짐 */
    public static void pillar(ServerLevel l, Vec3 c, Vec3 dir, double len, double w, double h, boolean night) {
        Quaternionf q = yaw(dir);
        Display.BlockDisplay d = put(l, c, night ? night() : gold(), new Vec3(0, 0.1, 0), len * 0.9, 0.2, w * 0.9, q, 16, 15);
        then(d, 1, box(new Vec3(0, h / 2, 0), len * 0.84, h, w * 0.84, q), 3);
        then(d, 5, box(new Vec3(0, h * 0.62, 0), 0.05, h * 1.24, 0.05, q), 7);
        Display.BlockDisplay k = put(l, c, white(), new Vec3(0, 0.1, 0), len * 0.5, 0.2, w * 0.5, q, 14, 15);
        then(k, 1, box(new Vec3(0, h * 0.62, 0), len * 0.46, h * 1.24, w * 0.46, q), 3);
        then(k, 5, box(new Vec3(0, h * 0.8, 0), 0.05, h * 1.6, 0.05, q), 6);
    }

    /** 기둥 하나 (표시 하나 — 한꺼번에 많이 세울 때) */
    public static void slab(ServerLevel l, Vec3 c, Vec3 dir, double len, double w, double h, boolean night) {
        Quaternionf q = yaw(dir);
        Display.BlockDisplay d = put(l, c, random() < 0.3 ? white() : night ? night() : gold(), new Vec3(0, 0.1, 0), len * 0.9, 0.2, w * 0.9, q, 15, 15);
        then(d, 1, box(new Vec3(0, h / 2, 0), len * 0.86, h, w * 0.86, q), 3);
        then(d, 5, box(new Vec3(0, h * 0.6, 0), len * 0.2, h * 1.2, w * 0.05, q), 6);
    }

    /** 파편 덩어리 n 개가 튀어 올랐다 떨어지며 작아짐 */
    public static void debris(ServerLevel l, Vec3 at, int n, double power, BlockState... states) {
        for (int i = 0; i < n; i++) {
            double a = random() * Math.PI * 2;
            double s = 0.45 + random() * 0.85;
            double r = power * (0.5 + random() * 0.8);
            double up = power * (0.5 + random() * 0.7);
            Quaternionf q0 = new Quaternionf().rotateXYZ((float) (random() * 3), (float) (random() * 3), (float) (random() * 3));
            Quaternionf q1 = new Quaternionf(q0).rotateX((float) (1.4 + random())).rotateZ((float) (random() * 1.6));
            Quaternionf q2 = new Quaternionf(q1).rotateX((float) (1.2 + random())).rotateY((float) random());
            Display.BlockDisplay d = put(l, at, states[i % states.length], new Vec3(0, 0.5, 0), s, s, s, q0, 24, 15);
            then(d, 1, box(new Vec3(Math.cos(a) * r * 0.6, up, Math.sin(a) * r * 0.6), s, s, s, q1), 7);
            then(d, 9, box(new Vec3(Math.cos(a) * r * 1.15, 0.2, Math.sin(a) * r * 1.15), s * 0.25, s * 0.25, s * 0.25, q2), 10);
        }
    }

    /** 네모난 충격파: 바닥의 얇은 테 넷이 R 까지 퍼짐 */
    public static void wave(ServerLevel l, Vec3 c, double r0, double R, int ticks, boolean night) {
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i;
            Vec3 n = new Vec3(Math.cos(a), 0, Math.sin(a));
            Quaternionf q = yaw(new Vec3(-n.z, 0, n.x));
            Display.BlockDisplay d = put(l, c, night ? nightRim() : gold(), new Vec3(n.x * r0, 0.5, n.z * r0), r0 * 2, 1.0, 0.8, q, ticks + 4, 15);
            then(d, 1, box(new Vec3(n.x * R, 0.12, n.z * R), R * 2, 0.2, 0.25, q), ticks);
        }
    }

    // ------------------------------------------------------------ 날아가는 칼날 햇살 · 빛줄기

    /** 칼날 햇살 하나 (몸 틀: 가운데가 0 · 앞 +x · 길이 약 9): 금 몸 · 뾰족한 끝 · 흰 심 */
    static List<LokiActs.Part> bladeParts(boolean night) {
        List<LokiActs.Part> p = new ArrayList<>();
        BlockState b = night ? night() : gold();
        BlockState r = night ? nightRim() : goldRim();
        p.add(LokiActs.part(r, -3.6, -0.5, -0.9, 1.6, 1.0, 1.8, null, 15));
        p.add(LokiActs.part(b, -2.2, -0.45, -1.15, 4.0, 0.9, 2.3, null, 15));
        p.add(LokiActs.part(b, 1.8, -0.4, -0.75, 1.7, 0.8, 1.5, null, 15));
        p.add(LokiActs.part(b, 3.5, -0.35, -0.35, 1.3, 0.7, 0.7, null, 15));
        p.add(LokiActs.part(white(), -3.0, -0.6, -0.3, 6.6, 1.2, 0.6, null, 15));
        return p;
    }

    /** from → to 로 ticks 동안 날아가는 칼날 햇살 (높이 h) */
    public static void blade(ServerLevel l, Vec3 from, Vec3 to, double h, int ticks, boolean night) {
        blade(l, from, to, h, ticks, night, 1.0);
    }

    /** k = 크기 배 */
    public static void blade(ServerLevel l, Vec3 from, Vec3 to, double h, int ticks, boolean night, double k) {
        double yaw = Math.atan2(to.z - from.z, to.x - from.x);
        LokiActs.Group g = LokiActs.group(l, new Vec3(from.x, from.y + h, from.z), yaw, k, bladeParts(night), ticks + 12);
        Tasks.later(1, () -> LokiActs.glide(g, new Vec3(to.x, to.y + h, to.z), ticks));
        Tasks.later(ticks + 2, () -> LokiActs.burst(g, 1.6, 1.4, 6));
    }

    /** 두 점을 잇는 네모난 빛줄기 (겉 · 흰 심) — {@link #aim} 으로 매번 옮김. at = 엔티티 자리 (고정) */
    public static final class Beam {
        final Vec3 at;
        final Display.BlockDisplay out;
        final Display.BlockDisplay core;
        final double w;

        Beam(ServerLevel l, Vec3 at, Vec3 a, Vec3 b, double w, boolean night, int life) {
            this.at = at;
            this.w = w;
            out = FxDisplays.block(l, at, night ? night() : gold(), span(at, a, b, w), life, FxDisplays.light(15, 15));
            core = FxDisplays.block(l, at, white(), span(at, a, b, w * 0.5), life, FxDisplays.light(15, 15));
        }

        public void aim(Vec3 a, Vec3 b, int ticks) {
            aim(a, b, w, ticks);
        }

        public void aim(Vec3 a, Vec3 b, double width, int ticks) {
            if (out != null && !out.isRemoved()) FxDisplays.move(out, span(at, a, b, width), ticks);
            if (core != null && !core.isRemoved()) FxDisplays.move(core, span(at, a, b, width * 0.5), ticks);
        }

        public void remove() {
            FxDisplays.remove(out);
            FxDisplays.remove(core);
        }
    }

    /** a → b 를 잇는 굵기 w 의 막대 (엔티티 자리 at 에서) */
    static com.mojang.math.Transformation span(Vec3 at, Vec3 a, Vec3 b, double w) {
        Vec3 v = b.subtract(a);
        double L = Math.max(0.05, v.length());
        Quaternionf q = new Quaternionf().rotationTo(1F, 0F, 0F, (float) (v.x / L), (float) (v.y / L), (float) (v.z / L));
        Vec3 mid = a.add(v.scale(0.5)).subtract(at);
        return box(mid, L, w, w, q);
    }

    public static Beam beam(ServerLevel l, Vec3 a, Vec3 b, double w, boolean night, int life) {
        return new Beam(l, a, a, b, w, night, life);
    }
}
