package mmorpg.fabric.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * 2026-12-23 보스 입장 연출 (사용자 "모든 보스들 입장했을때 보스 입장 연출이 나왔으면 좋겠음 신들처럼" · 고름 "들어갈 때마다 전체" · "전체로 보여준는데 스킵할수
 * 있게임"): 제 등장 연출이 없는 보스 (신의 시험 이나에 · 포르티아 · 이야기 싸움 — scene 이 있는 것은 제 연출) 를 부르면, 소환진이 끝나 보스가 나타나는 때 싸울 사람
 * 모두에게 3인칭 연출 ({@link #LENGTH} 틱 — 약 5초, 들어갈 때마다 전체, Shift 로 건너뜀 · 모두 건너뛰면 바로 싸움):
 * <ol>
 *   <li>뒤 위에서 필드 전체 — 싸울 사람들 너머로 보스를 내려다보며 천천히 옆으로 (0 ~ 36틱)</li>
 *   <li>낮게 보스 둘레를 돌며 올려다봄 (36 ~ 68틱)</li>
 *   <li>얼굴 쪽으로 다가감 · 포효 (보스 소리 · 충격파 고리) · 제목 카드 (68 ~ {@link #LENGTH}틱). 2026-12-23 (사용자 "스토리에 나오는 연출처럼" · 스케치
 *   "보스는 왼쪽, 오른쪽 상자에 위 수식어 / 아래 보스명"): 보스를 화면 왼쪽에 두고 (보는 곳을 카메라 오른쪽으로) 오른쪽에 움직이는 카드
 *   ({@link mmorpg.fabric.vanilla.BossCard} — 어두운 판 · 둥근 문양 · 수식어 · 큰 이름 · Lv). 카드 그림이 없는 보스는 가운데 글 "이름 / 칭호 · Lv"</li>
 * </ol>
 * 연출 동안 보스는 무적 · 가만히 (싸움 상태 "intro" — 모듈 시작 · 제한 시간은 연출이 끝난 뒤, 보는 사람은 걷지 못함). 제 등장이 있는 보스 (arrive — 이미르는 호수에서 ·
 * 수르트는 구덩이에서 솟음) 는 그 등장을 그대로 두고 카메라만 (그동안 그 보스의 등장이 무적). 카메라 거리 · 높이는 보스 몸 크기와 필드 반지름으로 맞춤.
 */
public final class BossIntro {
    private BossIntro() {}

    /** 연출 길이 (틱 — 2026-12-23 104 → 128: 카드를 읽을 시간) · 포효 틱 · 카드가 나오는 틱 */
    public static final int LENGTH = 128;
    static final int ROAR_AT = 68, CARD_AT = 72;
    /** 연출이 끝났다는 소식이 오지 않을 때 그래도 싸움을 시작하는 틱 (연출 길이 + 여유) */
    static final int TIMEOUT = LENGTH + 60;

    /** 입장 연출을 틀지 (게임 시험은 끔 — 기존 시험의 부른 뒤 틱이 그대로 · 시험 · 영상은 {@link #FORCE} 로 켬) */
    public static java.util.function.Predicate<Bosses.Enc> on = e -> true;
    /** 이 사람이 부르면 늘 연출 (시험 · 영상) */
    public static final Set<UUID> FORCE = ConcurrentHashMap.newKeySet();

    /** 연출이 끝난 뒤 첫 평타까지 (틱 — 연출 동안 다가와 있던 보스가 끝나자마자 때리지 않게) */
    static final int GRACE = 30;
    /** 연출 동안 이 연출이 제자리에 묶은 마리 (끝나면 풂 — 원래 묶여 있던 것은 그대로) */
    private static final Map<Bosses.Enc, List<Bosses.Unit>> HELD = new ConcurrentHashMap<>();

    /** 돌아가는 연출 (싸움마다) · 연출을 시작한 틱 */
    private static final Map<Bosses.Enc, Cutscene.Run> RUNS = new ConcurrentHashMap<>();
    private static final Map<Bosses.Enc, Long> SINCE = new ConcurrentHashMap<>();
    /** 시험: 튼 입장 연출 수 · 마지막으로 연출을 튼 보스 */
    public static volatile int played;
    public static volatile String lastKey;

    /** 이 보스가 제 연출 대신 입장 연출을 쓰는지 (신의 시험 · 이야기 끝 · 이야기 장면이 있는 것은 제 연출) */
    public static boolean applies(Obj def) {
        return def != null && !Bosses.isTrial(def) && !Bosses.isStoryEnd(def) && def.objOrNull("scene") == null && !def.truthy("story");
    }

    /** 이 싸움에 입장 연출을 틀지 */
    public static boolean enabled(Bosses.Enc enc) {
        if (enc == null || !applies(enc.def)) return false;
        if (enc.starter != null && FORCE.contains(enc.starter.getUUID())) return true;
        return on.test(enc);
    }

    /** 보스가 제 등장 (솟아오름) 을 가졌는지 — 그 등장을 그대로 두고 카메라만 */
    static boolean ownArrival(Obj def) {
        return def != null && def.objOrNull("arrive") != null;
    }

    /**
     * 보스가 나타난 때 (Bosses.spawnBoss): 연출을 틀면 true — 제 등장이 없는 보스는 싸움 상태 "intro" (가만히 · 무적, 연출이 끝나면 {@link Bosses#startFight}), 제 등장이
     * 있는 보스는 카메라만 틀고 false (싸움은 그대로 시작). 볼 사람이 없으면 false
     */
    static boolean begin(Bosses.Enc enc, long now) {
        if (!enabled(enc)) return false;
        List<ServerPlayer> who = BossKit.fighters(enc);
        if (who.isEmpty()) return false;
        boolean hold = !ownArrival(enc.def);
        Frame f = frame(enc, who);
        List<Cutscene.Shot> shots = shots(enc.dim, f);
        mmorpg.fabric.vanilla.BossCard art = mmorpg.fabric.vanilla.BossCard.of(enc.key, BossKit.rgb(enc.def, "color"));
        List<Cutscene.Line> lines = List.of(art != null ? Cutscene.Line.card(CARD_AT, LENGTH - 2, art) : new Cutscene.Line(CARD_AT, LENGTH - 2, null, card(enc.def)));
        if (hold) {
            enc.state = "intro";
            enc.immune = true;
            // 2026-12-24 (3) 사용자 "보스 들어갔을때 연츌 되는데 그때 보스가 움직이면서 플레이어 때림": 무적 · 패턴만 멈추고 몸은 행동 팩 목표 (가장 가까운 사람을 쫓기)
            // 대로 움직여, 걷지 못하는 보는 사람에게 다가가 있다가 연출이 끝나자마자 때렸음 → 연출 동안 제자리 (이동 빠르기 0 · 쫓던 것 놓기)
            freeze(enc);
        }
        played++;
        lastKey = enc.key;
        SINCE.put(enc, now);
        Cutscene.Run run = Cutscene.play(enc.dim, who, shots, lines, () -> finish(enc));
        if (run == null) {
            // 볼 사람이 모두 다른 장면을 보는 중 — onEnd (finish) 가 이미 불려 가만히 있던 보스는 싸움을 시작했음
            SINCE.remove(enc);
            return hold;
        }
        RUNS.put(enc, run);
        Tasks.later(ROAR_AT, () -> roar(enc));
        return hold;
    }

    /** 제목 카드: "이름" / "칭호 · Lv.N" */
    public static String card(Obj def) {
        String title = def.strOr("title", "");
        String lv = "Lv." + Js.str(def.numOr("level", 1));
        return def.strOr("name", "") + "\n" + (title.isEmpty() ? lv : title + " · " + lv);
    }

    /** 포효: 보스 소리 · 발밑 충격파 고리 둘 (보스 색) */
    private static void roar(Bosses.Enc enc) {
        if (Bosses.encounterAt(enc.a) != enc) return;
        double[] col = BossKit.rgb(enc.def, "color");
        for (Bosses.Unit u : enc.units) {
            if (!Bosses.valid(u.boss)) continue;
            Vec3 at = u.boss.position();
            SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(at.x, at.y + 0.1, at.z), Opt.of("dir", Vec3.ZERO, "size", 4.0 + u.boss.getBbWidth(), "life", 0.9, "color", col,
                    "alpha", 0.9));
            SkillFx.fx(enc.dim, "rpg:bash_burst", new Vec3(at.x, at.y + u.boss.getBbHeight() * 0.7, at.z), Opt.of("dir", new Vec3(0, 0, 1), "size",
                    2.0 + u.boss.getBbHeight() * 0.4, "life", 0.6, "color", col, "alpha", 0.85));
        }
        BossKit.sound(enc, BossKit.snd(enc, "roar"), enc.center, 0.75, 1.6);
    }

    /** 연출이 끝남 (다 봤거나 모두 건너뜀 · 시간 넘김): 가만히 있던 보스면 싸움 시작 */
    static void finish(Bosses.Enc enc) {
        RUNS.remove(enc);
        SINCE.remove(enc);
        List<Bosses.Unit> held = HELD.remove(enc);
        if (Bosses.encounterAt(enc.a) != enc || !"intro".equals(enc.state)) return;
        enc.immune = false;
        long now = Tasks.now();
        if (held != null) for (Bosses.Unit u : held) Bosses.hold(u, false);
        for (Bosses.Unit u : enc.units) u.meleeAt = Math.max(u.meleeAt, now + GRACE);
        Bosses.startFight(enc, now);
    }

    /** 연출 동안 제자리: 이동 빠르기 0 (rpg:hold — 이미 묶인 마리는 그대로) · 쫓던 사람 · 길 놓기 */
    static void freeze(Bosses.Enc enc) {
        List<Bosses.Unit> held = new ArrayList<>();
        for (Bosses.Unit u : enc.units) {
            if (!Bosses.valid(u.boss)) continue;
            if (!u.held) {
                Bosses.hold(u, true);
                held.add(u);
            }
            stopChase(u);
        }
        HELD.put(enc, held);
    }

    /** 쫓던 사람 · 길을 놓고 옆으로 밀리던 것을 멈춤 (행동 팩 목표가 다시 고르면 다음 틱에 또) */
    static void stopChase(Bosses.Unit u) {
        if (!Bosses.valid(u.boss)) return;
        u.boss.setTarget(null);
        u.boss.getNavigation().stop();
        Vec3 v = u.boss.getDeltaMovement();
        u.boss.setDeltaMovement(0, v.y, 0);
    }

    /** "intro" 상태의 싸움 틱 (Bosses.tick): 싸울 사람이 모두 나가면 끝, 연출 소식이 없으면 시간 넘김으로 시작 */
    static void tick(Bosses.Enc enc, long now) {
        for (Bosses.Unit u : enc.units) stopChase(u);
        Long since = SINCE.get(enc);
        if (since == null || now - since > TIMEOUT) {
            Cutscene.Run r = RUNS.remove(enc);
            if (r != null) Cutscene.stop(r, false);
            finish(enc);
            return;
        }
        if (BossKit.fighters(enc).isEmpty() && (RUNS.get(enc) == null || RUNS.get(enc).ended())) {
            stop(enc);
            Bosses.endEncounter(enc, "empty");
        }
    }

    /** 싸움이 끝남 (Bosses.endEncounter · cleanup): 도는 연출을 거둠 (싸움은 시작하지 않음) */
    static void stop(Bosses.Enc enc) {
        Cutscene.Run r = RUNS.remove(enc);
        SINCE.remove(enc);
        HELD.remove(enc);
        if (r != null && !r.ended()) Cutscene.stop(r, false);
    }

    /** 시험: 이 싸움의 연출 (없으면 null) */
    public static Cutscene.Run runOf(Bosses.Enc enc) {
        return RUNS.get(enc);
    }

    // ------------------------------------------------------------ 카메라

    /** 구도: 보스 발 c · 몸 키 H · 너비 W · 보는 사람 쪽 F (수평) · 옆 S · 카메라 거리 D · 필드 반지름 R */
    record Frame(Vec3 c, double h, double w, Vec3 f, Vec3 s, double d, double r) {}

    static Frame frame(Bosses.Enc enc, List<ServerPlayer> who) {
        Vec3 c = enc.center;
        double h = 2;
        double w = 1;
        double sx = 0;
        double sz = 0;
        int n = 0;
        for (Bosses.Unit u : enc.units) {
            if (!Bosses.valid(u.boss)) continue;
            h = Math.max(h, u.boss.getBbHeight());
            w = Math.max(w, u.boss.getBbWidth());
            sx += u.boss.getX();
            sz += u.boss.getZ();
            n++;
        }
        if (n > 0) c = new Vec3(sx / n, enc.center.y, sz / n);
        // 제 등장 (솟아오름) 이 있는 보스는 아직 땅 밑 — 키는 설정의 상자 × 크기
        if (ownArrival(enc.def)) {
            List<Double> box = enc.def.numbersOrNull("box");
            if (box != null && box.size() >= 2) h = Math.max(h, box.get(1) * enc.def.numOr("scale", 1));
        }
        double px = 0;
        double pz = 0;
        for (ServerPlayer p : who) {
            px += p.getX();
            pz += p.getZ();
        }
        Vec3 toward = new Vec3(px / who.size() - c.x, 0, pz / who.size() - c.z);
        if (toward.lengthSqr() < 1e-4 && enc.starter != null && !enc.starter.isRemoved()) toward = new Vec3(enc.starter.getX() - c.x, 0, enc.starter.getZ() - c.z);
        if (toward.lengthSqr() < 1e-4) toward = new Vec3(0, 0, 1);
        Vec3 f = toward.normalize();
        Vec3 s = new Vec3(-f.z, 0, f.x);
        double r = Math.max(10, Arena.arenaSize(enc.a).radius());
        double d = Math.max(5, Math.min(r * 0.8, h * 1.25 + w * 0.6 + 3));
        // 2026-12-24 여러 마리 (전갈 한 쌍 — 필드 넓히기로 24칸 떨어짐): 가운데를 보면 둘 다 들어오게 떨어져 봄 (CI 51385395410 — 한 마리가 화면을 다 가림)
        double spread = 0;
        for (Bosses.Unit u : enc.units) if (Bosses.valid(u.boss)) spread = Math.max(spread, Math.hypot(u.boss.getX() - c.x, u.boss.getZ() - c.z));
        if (spread > 2) d = Math.max(d, Math.min(r * 0.9, spread * 1.3 + 4));
        return new Frame(c, h, w, f, s, d, r);
    }

    /** 수평 쪽 f 를 deg 도 돌림 (위에서 보아 시계 반대) */
    static Vec3 turn(Vec3 f, double deg) {
        double a = Math.toRadians(deg);
        double cos = Math.cos(a);
        double sin = Math.sin(a);
        return new Vec3(f.x * cos - f.z * sin, 0, f.x * sin + f.z * cos);
    }

    static Vec3 at(Vec3 c, Vec3 dir, double dist, double up) {
        return new Vec3(c.x + dir.x * dist, c.y + up, c.z + dir.z * dist);
    }

    /**
     * 카메라 길 (눈 a → b · 보는 곳 la → lb — 열한 군데) 이 블록에 막히지 않게 올릴 높이 (0.75칸씩 · 6칸까지). CI 51360205222 · 51366308582 허수아비 킹 영상:
     * 낮게 도는 컷의 두 열쇠 자리는 비었어도 그 사이 길이 짚단 블록을 지나거나 (화면 가득 짚단) 앞 블록이 보스를 가림 → 컷 전체를 같은 높이만큼 올림
     */
    static double lift(ServerLevel level, Vec3[]... segs) {
        if (level == null) return 0;
        for (int i = 0; i <= 8; i++) {
            if (pathOpen(level, i * 0.75, segs)) return i * 0.75;
        }
        return 6;
    }

    static boolean pathOpen(ServerLevel level, double up, Vec3[][] segs) {
        for (Vec3[] g : segs) {
            for (int k = 0; k <= 10; k++) {
                double t = k / 10.0;
                Vec3 e = g[0].lerp(g[1], t).add(0, up, 0);
                if (!open(level, e) || !sight(level, e, g[2].lerp(g[3], t))) return false;
            }
        }
        return true;
    }

    /** 눈 자리 둘레 (0.3칸) 가 비었는지 */
    static boolean open(ServerLevel level, Vec3 p) {
        for (double dx : new double[] {-0.3, 0.3}) {
            for (double dz : new double[] {-0.3, 0.3}) {
                for (double dy : new double[] {-0.3, 0.3}) {
                    BlockPos b = BlockPos.containing(p.x + dx, p.y + dy, p.z + dz);
                    if (!level.getBlockState(b).getCollisionShape(level, b).isEmpty()) return false;
                }
            }
        }
        return true;
    }

    /** 눈 자리에서 보는 곳까지 블록이 가리지 않는지 (보는 곳 바로 앞 1칸은 봐 줌 — 보스 몸 둘레 바닥) */
    static boolean sight(ServerLevel level, Vec3 eye, Vec3 look) {
        Vec3 d = look.subtract(eye);
        double len = d.length();
        if (len < 1.2) return true;
        Vec3 end = eye.add(d.scale((len - 1.0) / len));
        return level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    /** 컷 셋 (+ 도는 컷은 둘로 — 활처럼 돌게) · 블록에 막힌 카메라 길은 컷마다 올림 ({@link #lift}) */
    static List<Cutscene.Shot> shots(ServerLevel level, Frame k) {
        List<Cutscene.Shot> out = new ArrayList<>();
        Vec3 c = k.c();
        double h = k.h();
        double d = k.d();
        double far = Math.min(k.r() * 0.9, d * 2.4);
        // ① 뒤 위에서 필드 전체 (싸울 사람들 너머로) — 옆으로 천천히
        Vec3 a0 = at(c, k.f(), far, h + 6);
        a0 = new Vec3(a0.x + k.s().x * d * 0.8, a0.y, a0.z + k.s().z * d * 0.8);
        Vec3 a1 = at(c, k.f(), far * 0.92, h + 4.5);
        a1 = new Vec3(a1.x - k.s().x * d * 0.2, a1.y, a1.z - k.s().z * d * 0.2);
        Vec3 la0 = at(c, k.f(), 0, h * 0.45);
        Vec3 la1 = at(c, k.f(), 0, h * 0.5);
        double ua = lift(level, new Vec3[] {a0, a1, la0, la1});
        out.add(new Cutscene.Shot(a0.add(0, ua, 0), a1.add(0, ua, 0), la0, la1, 36));
        // ② 낮게 돌며 올려다봄 (55° → 30° → 5°)
        Vec3 look = at(c, k.f(), 0, h * 0.7);
        Vec3 b0 = at(c, turn(k.f(), 55), d * 1.15, 0.9);
        Vec3 b1 = at(c, turn(k.f(), 30), d * 1.1, 0.9);
        Vec3 b2 = at(c, turn(k.f(), 5), d * 1.05, 1.0);
        double ub = lift(level, new Vec3[] {b0, b1, look, look}, new Vec3[] {b1, b2, look, look});
        b0 = b0.add(0, ub, 0);
        b1 = b1.add(0, ub, 0);
        b2 = b2.add(0, ub, 0);
        out.add(Cutscene.Shot.linear(b0, b1, look, look, 16));
        out.add(Cutscene.Shot.linear(b1, b2, look, look, 16));
        // ③ 얼굴 쪽으로 다가감 (포효 · 카드) — 2026-12-23 보스를 화면 왼쪽에 (사용자 스케치 — 오른쪽은 카드): 보는 곳을 카메라 오른쪽으로 거리 × SIDE
        Vec3 face0 = at(c, k.f(), 0, h * 0.72);
        Vec3 face1 = at(c, k.f(), 0, h * 0.8);
        Vec3 c0 = at(c, turn(k.f(), 8), d * 1.05, Math.max(1.2, h * 0.5));
        Vec3 c1 = at(c, turn(k.f(), 2), d * 0.8, Math.max(1.4, h * 0.62));
        Vec3 lc0 = beside(c0, face0, SIDE);
        Vec3 lc1 = beside(c1, face1, SIDE);
        double uc = lift(level, new Vec3[] {c0, c1, face0, face1});
        out.add(new Cutscene.Shot(c0.add(0, uc, 0), c1.add(0, uc, 0), lc0.add(0, uc * 0.5, 0), lc1.add(0, uc * 0.5, 0), LENGTH - ROAR_AT));
        return out;
    }

    /** 마지막 컷에서 보는 곳을 카메라 오른쪽으로 미는 정도 (거리 × — 0.5 ≈ 27°: 보스가 화면 가운데에서 왼쪽으로 약 40 %) */
    static final double SIDE = 0.5;

    /** 눈 eye 에서 본 target 을 카메라 오른쪽으로 (수평 거리 × side) 민 보는 곳 — target 이 화면 왼쪽에 놓임 */
    static Vec3 beside(Vec3 eye, Vec3 target, double side) {
        double dx = target.x - eye.x;
        double dz = target.z - eye.z;
        // 마인크래프트: 남쪽 (+z) 을 보면 오른쪽은 서쪽 (−x) → 오른쪽 = (−dz, 0, dx) / 거리 — 거리 × side 만큼
        return new Vec3(target.x - dz * side, target.y, target.z + dx * side);
    }
}
