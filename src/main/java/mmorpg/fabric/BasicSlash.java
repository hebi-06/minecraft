package mmorpg.fabric;

import java.util.List;
import mmorpg.core.Motions;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.Weapon;
import mmorpg.fabric.motion.MotionPoses;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-11-14 기본 평타 참격 판 (사용자 "근접 애들은 참격 나가게" · "참격 좀 큼직막하게 만들어줘" · "광역 애들은 광역 답게 넓게 참격 좀 두껍게 잘 보이게" ·
 * "날가롭게 얅은데 참격 앞을 보고 있으면 뒤에 참격 잔상이 두껍게 사진 같은 요런 느낌, 그렇다고 도트로 하지말고"): 궤적 평타 동작 (rules_more TRAIL.basic) 마다
 * 무기 색 참격 판 (fxmodel slash_basic — tools/basic_slash_art.py: 가늘고 날카로운 머리 · 뒤로 두꺼워지며 짙어지는 잔상) 을 Fx3d 로 띄움 — 모드 클라이언트는
 * 모델, 모드 없는 클라이언트는 글자 표시 (vfx.PBridge · 글자 256픽셀). 전에는 궤적 평타가 모드 클라이언트의 칼 궤적 (BladeTrails) 뿐이라 모드 없는 클라이언트에서
 * 참격이 보이지 않았음.
 * <ul>
 *   <li>up (가로 베기 · 반대 가로 · 창 휘두르기 · 방패 밀치기): 몸 둘레에 땅과 나란히 누운 판 — 반지름 = 무기 종류 · 등급의 궤적 거리 (MOTION.area.reach)
 *       × radius, 둘레 사람 · 3인칭에는 위아래 옅은 겹 (layers — 같은 높이 눈에서 가는 옆선이 되지 않게)</li>
 *   <li>front (세로 베기 · 내려찍기 · 올려 베기 · X자): 쓴 사람 쪽을 보는 선 판 — 휘두름 시작 쪽 start (화면 도: 0 오른쪽 · 90 위), 볼록한 쪽은 그 90° 반시계
 *       (mirror 면 시계), squash = 볼록한 쪽 납작하게. 쓴 사람의 1인칭에는 조금 멀리 · 옅게 따로. 2026-11-27 세로 베기 (plane side — 세로 베기 ·
 *       내려찍기 · 홀 내려치기) 는 둘레 사람 · 3인칭 = 몸 앞뒤로 선 면 (머리 위 → 앞 → 앞 땅) + 옆 겹, 1인칭 = 화면 가운데를 위 → 아래로 (반달 가운데를 눈앞
 *       가운데 줄에)</li>
 *   <li>때: 동작의 궤적 구간 (window) 이 시작할 때 나타나 휘두름 동안 머리가 나아가고 (판의 움직임 0 ~ sweepShare) 남은 동안 잔상이 거둬짐 —
 *       공속만큼 빠르게 (Motions.playSpeed — 몸 동작과 같음)</li>
 *   <li>광역 무기 (thick — 마검 · 낫 · 전투 망치 · 창): 두꺼운 띠 (slash_basic_w)</li>
 * </ul>
 * 규칙은 rules_more BASIC_SLASH.
 */
public final class BasicSlash {
    private BasicSlash() {}

    /** 시험: 띄운 판 수 · 마지막 휘두름의 판 수 (겹 포함) · 마지막 모델 · 반지름 (칸) · 삶 (초) · 늦춤 (초) */
    public static int spawned;
    public static int lastCards;
    public static String lastModel = "";
    public static double lastRadius;
    public static double lastLife;
    public static double lastDelay;
    /** 시험 (2026-11-27 세로 베기): 둘레 사람 판의 면 방향 · 1인칭 판 가운데의 눈앞 가운데 줄에서 옆 거리 (칸 — 오른쪽 +, 볼록한 왼쪽을 메움) */
    public static Vec3 lastFace = Vec3.ZERO;
    public static double lastFpCenterSide;
    /** 시험 (2027-01-01 평타 색 — SlashColors): 마지막 휘두름의 몸통 · 날 끝 색 */
    public static double[] lastGlow = {0, 0, 0};
    public static double[] lastCore = {0, 0, 0};
    /** 시험 (2026-11-27): 마지막 휘두름의 평타 강화 모습 배율 (판 반지름에 곱한 값 — 없으면 1) */
    public static double lastLookScale = 1;
    /** 2026-11-27 평타 강화 모습 동안 판도 키움 (끄면 예전 — 영상 견주기 runepre:) */
    public static volatile boolean lookCards = true;

    private static Obj cfg() {
        return Rules.get().root().objOrNull("BASIC_SLASH");
    }

    /** 이 평타 동작에 참격 판이 있는지 */
    public static boolean has(String motion) {
        Obj c = cfg();
        if (c == null || !c.truthy("enabled") || motion == null) return false;
        Obj ms = c.objOrNull("motions");
        return ms != null && ms.has(motion);
    }

    /**
     * 휘두름 (Slash.swing — 요구 조건을 맞춘 근접 무기의 궤적 평타): 동작의 판들. style = 참격 모습 (Slash.styleOf — 2차 직업 = glow 직업 색 · core 든 무기의 색, 그 전 = 든
     * 무기의 색 · 평타 강화 모습 — glow 빛깔 · core 날 빛)
     */
    public static void swing(ServerPlayer sp, Weapon w, Obj style, String motion) {
        swing(sp, w, style, motion, false);
    }

    /** 같은 것 — 2026-11-18 축복의 길: 첫 판의 휘두름에 스킬급 연출 (BasicFx — 직업 그림 묶음의 눈앞 베기 · 불티, finisher = 연타의 마지막 타면 크게) */
    public static void swing(ServerPlayer sp, Weapon w, Obj style, String motion, boolean finisher) {
        if (sp == null || w == null || !has(motion)) return;
        MotionPoses.Motion mo = MotionPoses.get(motion);
        if (mo == null) return;
        Obj c = cfg();
        double speed = Motions.playSpeed(RpgCombat.attackSpeed.applyAsDouble(sp));
        int ticks = Motions.playTicks(mo.ticks, speed);
        Double reach = Motions.reach(w.type(), w.gradeIndex());
        double base = reach != null ? reach : c.numOr("defaultReach", 2.4);
        double[] glow = color(style, "glow", new double[] {0.8, 0.9, 1});
        double[] core = style != null && style.has("core") ? color(style, "core", glow) : whiten(glow, c.numOr("coreWhite", 0.72));
        lastGlow = glow;
        lastCore = core;
        List<Object> thickTypes = c.listOrNull("thick");
        boolean thick = thickTypes != null && thickTypes.contains(w.type());
        List<Obj> specs = c.obj("motions").objsOrNull(motion);
        if (specs == null) return;
        // 2026-11-27 사용자 "평타강화도 배율로 키우자": 평타 강화 모습 (날 세우기 × 1.15 ~ 검신 강림 × 1.5 · 사신 현신 6.75칸) 동안 판도 피해 범위와 같은 배율
        // (SwingArea.lookScale — 예전에는 범위만 넓어져 판 밖 적이 맞았음)
        double look = lookCards ? SwingArea.lookScale(sp, w, motion) : 1;
        lastLookScale = look;
        for (Obj s : specs) {
            // 휘두름 구간: 궤적 구간 (window) — 2026-11-14 궤적이 없는 동작 (찌르기 · 밀치기) 은 판의 time [시작, 끝] (동작 길이의 몫)
            float[] tw;
            List<Object> tl = s.listOrNull("time");
            if (tl != null && tl.size() >= 2) tw = new float[] {(float) num(tl, 0), (float) num(tl, 1)};
            else if (mo.trail != null && mo.trail.length > 0) tw = mo.trail[Math.max(0, Math.min(mo.trail.length - 1, (int) s.numOr("window", 0)))];
            else continue;
            // 동작은 다음 틱에 시작 (ClientMotions · VanillaRig 의 start = 지금 + 1)
            double delay = (1 + tw[0] * ticks) / 20.0;
            double sweep = Math.max(0.05, (tw[1] - tw[0]) * ticks / 20.0);
            double life = Math.max(c.numOr("minLife", 0.3), sweep / c.numOr("sweepShare", 0.4));
            // 2026-11-14 reach = 판이 정한 거리 (창 찌르기 줄 4칸 · 방패 밀치기 2.6칸 — 궤적 거리 표가 아님)
            // 2026-11-26 사용자 "참격은 더 크게": 판 × scale. 2026-11-27 "피해 범위를 키우고": 찌르기 줄 · 밀치기 판도 같은 배율 — 범위 피해 (Motions.area) 도 × scale 이라 판 = 범위
            double scale = c.numOr("scale", 1);
            double radius = Math.max(c.numOr("minRadius", 1.4), (s.has("reach") ? s.num("reach") : base) * s.numOr("radius", 1)) * scale * look;
            spawn(sp, s, thick, radius, delay, life, glow, core);
            if (s.has("impact")) impact(sp, s, radius, delay + sweep, glow, core);
            if (s == specs.get(0)) mmorpg.fabric.job.BasicFx.swing(sp, s, delay, radius, finisher);
        }
    }

    private static void spawn(ServerPlayer sp, Obj s, boolean thick, double radius, double delay, double life, double[] glow, double[] core) {
        Obj c = cfg();
        ServerLevel level = sp.level();
        boolean mirror = s.truthy("mirror");
        String model = s.has("model") ? s.str("model") : "slash_basic" + (thick ? "_w" : "") + (mirror ? "_l" : "");
        double yaw = Math.toRadians(sp.getYRot());
        Vec3 f = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 r = V.cross(f, V.UP); // 오른쪽
        List<Object> at = s.listOrNull("at");
        Vec3 feet = sp.position();
        Vec3 p = V.add(V.add(V.add(feet, r, num(at, 0)), V.UP, num(at, 1)), f, num(at, 2));
        Vec3 vel = mmorpg.fabric.rune.RuneKit.bodyVel(sp);
        // 2026-11-14 둘 (둘레 사람 · 3인칭 판 + 쓴 사람 1인칭 판) — spawned 는 판 수
        Opt card = Opt.of("scale", radius, "life", life, "delay", delay, "grow", c.numOr("grow", 0.05), "vel", vel, "anim", "play", "animSpeed", 1.0 / life,
                "fadeIn", 0.0, "fadeOut", life * 0.08, "glowAlpha", 0.0, "color", glow, "glow", core, "alpha", c.numOr("alpha", 0.95), "shine", 0.1);
        int owner = sp.getId();
        int extra = 0;
        String kind = s.strOr("face", "up");
        if ("thrust".equals(kind)) {
            // 2026-11-14 창 찌르기 판 (slash_thrust — +Y = 찌르는 쪽 · 원점 = 손): 보는 쪽 (위아래 ±25° 까지) 으로 뻗고, 판은 그 축 둘레로 보는 사람을 봄 (faceCam).
            // 둘레 사람 · 3인칭 = 손 자리, 쓴 사람 1인칭 = 조금 앞 · 옅게
            Vec3 look = sp.getViewVector(1F);
            double pitch = Math.max(-0.42, Math.min(0.42, look.y));
            Vec3 dir = V.add(V.scale(f, Math.sqrt(1 - pitch * pitch)), V.UP, pitch);
            mmorpg.fabric.Fx3d.spawn(level, model, p, card.with("dir", dir, "faceCam", 1.0, "roll", 0.0, "view", 1.0, "owner", (double) owner));
            mmorpg.fabric.Fx3d.spawn(level, model, V.add(p, dir, c.numOr("fpAhead", 0.6)), card.with("dir", dir, "faceCam", 1.0, "roll", 0.0, "view", 2.0, "owner",
                    (double) owner, "alpha", c.numOr("fpAlpha", 0.7)));
        } else if ("front".equals(kind) && "side".equals(s.strOr("plane", ""))) {
            // 2026-11-27 사용자 "세로 베기들 다 전방 일자로 베는거 맞음? 왜 1인칭은 왼쪽으로 가 있지?": 세로 베기 (위 → 아래 — slash_v · gs_slam · chop · smite)
            // 의 선 판은 볼록한 쪽이 왼쪽이라 1인칭에서 반달 가운데가 눈앞 왼쪽 약 2칸 (화면 45° 왼쪽), 둘레 사람 · 3인칭에서도 몸 앞 왼쪽 (turn 40°) 에 떴음 —
            // 피해 범위 (앞 띠) 와 어긋남. 둘레 사람 · 3인칭: 몸 앞뒤로 선 면 (그림 +X = 위 · +Y = 앞 — 머리 위 → 앞 → 앞 땅, 무기 끝이 지나는 길) + 옆으로
            // 옅은 겹 (layers — 뒤에서 보면 가는 세로줄이 되지 않게). 쓴 사람 1인칭: 눈을 보는 판을 납작하게 (fpSquash) 하고 반달 가운데를 눈앞 가운데 줄에
            // 맞춤 (위 → 아래로 화면 가운데를 곧게 지나감)
            Vec3 stretch = new Vec3(s.numOr("length", 1), s.numOr("squash", 0.45), 1);
            Vec3 left = V.scale(r, -1);
            mmorpg.fabric.Fx3d.spawn(level, model, p, card.with("dir", f, "face", left, "roll", 0.0, "stretch", stretch, "view", 1.0, "owner", (double) owner));
            lastFace = left;
            List<Object> layers = s.has("layers") ? s.listOrNull("layers") : c.listOrNull("layers");
            if (layers != null) {
                for (Object o : layers) {
                    if (!(o instanceof List<?> l) || l.isEmpty()) continue;
                    @SuppressWarnings("unchecked")
                    List<Object> lo = (List<Object>) l;
                    double al = lo.size() > 1 ? num(lo, 1) : 1;
                    double rs = lo.size() > 2 ? num(lo, 2) : 1;
                    mmorpg.fabric.Fx3d.spawn(level, model, V.add(p, r, num(lo, 0)), card.with("dir", f, "face", left, "roll", 0.0, "stretch", stretch, "view", 1.0,
                            "owner", (double) owner, "alpha", c.numOr("alpha", 0.95) * al, "scale", radius * rs));
                    extra++;
                }
            }
            // 1인칭: 볼록한 쪽 (시작 쪽 start 에서 반시계 90° — 위에서 내려오면 왼쪽) 으로 반달 가운데가 판 가운데에서 반지름 × fpSquash → 판 가운데를
            // 그 반대로 (몸통 — 바깥 날의 fpApexIn 몫) 옮겨 반달 가운데가 눈앞 가운데 줄 (눈 높이) 에 오게
            double sq = s.numOr("fpSquash", c.numOr("fpSquash", 0.3));
            double b = Math.toRadians(s.numOr("start", 90)) + Math.PI / 2;
            Vec3 bulge = V.add(V.scale(r, Math.cos(b)), V.UP, Math.sin(b));
            Vec3 eyeLine = V.add(V.add(feet, V.UP, sp.getEyeHeight()), f, num(at, 2) + c.numOr("fpAhead", 0.6));
            Vec3 fpc = V.add(eyeLine, bulge, -radius * sq * c.numOr("fpApexIn", 0.85));
            lastFpCenterSide = V.dot(V.sub(fpc, eyeLine), r);
            mmorpg.fabric.Fx3d.spawn(level, model, fpc, front(card, f, s, false).with("stretch", new Vec3(s.numOr("length", 1), sq, 1), "view", 2.0, "owner",
                    (double) owner, "alpha", c.numOr("fpAlpha", 0.7)));
        } else if ("front".equals(kind)) {
            // 쓴 사람 쪽을 보는 선 판: 시작 쪽 start · 볼록한 쪽 (반시계 90° · mirror 면 시계 90°) · 휘두름 쪽 길이 length · 볼록한 쪽 납작하게 squash.
            // 둘레 사람 · 3인칭: 면을 turn 도 왼쪽으로 돌림 (뒤 · 옆 카메라 모두에서 넓은 면) / 쓴 사람 1인칭: 눈을 봄 · 조금 멀리 · 옅게 (화면 가운데를 덜 가림)
            // (2026-11-27 부터 대각선 — 낫 올려 베기 · 단검 X자 — 만. 세로 베기는 위 plane side)
            Vec3 stretch = new Vec3(s.numOr("length", 1), s.numOr("squash", 0.45), 1);
            double turn = Math.toRadians(s.numOr("turn", c.numOr("turn", 40)));
            Vec3 f2 = V.add(V.scale(f, Math.cos(turn)), r, Math.sin(turn));
            mmorpg.fabric.Fx3d.spawn(level, model, p, front(card, f2, s, mirror).with("stretch", stretch, "view", 1.0, "owner", (double) owner));
            Vec3 fp = V.add(p, f, c.numOr("fpAhead", 0.6));
            mmorpg.fabric.Fx3d.spawn(level, model, fp, front(card, f, s, mirror).with("stretch", stretch, "view", 2.0, "owner", (double) owner, "alpha",
                    c.numOr("fpAlpha", 0.7)));
        } else {
            // 몸 둘레에 누운 판 (그림 위 = 앞 · +X = 오른쪽). 2026-11-14 사용자 "가로로 평행하게 베는 걸로 하자 대각선 별로다": 땅과 나란히 (tilt 0 —
            // 앞쪽을 들면 옆 · 뒤 옆 카메라에서 대각선). 둘레 사람 · 3인칭: 같은 높이의 눈에서는 누운 판이 가는 옆선이라, 위아래로 옅은 겹 (layers —
            // [위 칸, 투명 몫, 반지름 몫]) 을 더해 두께 있는 칼빛으로 보이게. 쓴 사람 1인칭: 눈에서 낮게 (fpHeight — 발 위 칸) 한 장 (화면 아래로 띠가
            // 지나감 — 수평선 위는 가리지 않음)
            double tilt = Math.toRadians(s.numOr("tilt", c.numOr("tilt", 0)));
            Vec3 dir = V.add(V.scale(f, Math.cos(tilt)), V.UP, Math.sin(tilt));
            Vec3 face = V.add(V.scale(V.UP, Math.cos(tilt)), f, -Math.sin(tilt));
            mmorpg.fabric.Fx3d.spawn(level, model, p, card.with("dir", dir, "face", face, "roll", 0.0, "view", 1.0, "owner", (double) owner));
            List<Object> layers = s.has("layers") ? s.listOrNull("layers") : c.listOrNull("layers");
            if (layers != null) {
                for (Object o : layers) {
                    if (!(o instanceof List<?> l) || l.isEmpty()) continue;
                    @SuppressWarnings("unchecked")
                    List<Object> lo = (List<Object>) l;
                    double al = lo.size() > 1 ? num(lo, 1) : 1;
                    double rs = lo.size() > 2 ? num(lo, 2) : 1;
                    mmorpg.fabric.Fx3d.spawn(level, model, V.add(p, V.UP, num(lo, 0)), card.with("dir", dir, "face", face, "roll", 0.0, "view", 1.0, "owner",
                            (double) owner, "alpha", c.numOr("alpha", 0.95) * al, "scale", radius * rs));
                    extra++;
                }
            }
            double ft = Math.toRadians(s.numOr("fpTilt", c.numOr("fpTilt", 0)));
            Vec3 pf = V.add(V.add(V.add(feet, r, num(at, 0)), V.UP, s.numOr("fpHeight", c.numOr("fpHeight", 0.95))), f, num(at, 2));
            mmorpg.fabric.Fx3d.spawn(level, model, pf, card.with("dir", V.add(V.scale(f, Math.cos(ft)), V.UP, Math.sin(ft)), "face",
                    V.add(V.scale(V.UP, Math.cos(ft)), f, -Math.sin(ft)), "roll", 0.0, "view", 2.0, "owner", (double) owner));
        }
        spawned += 2 + extra;
        lastCards = 2 + extra;
        lastModel = model;
        lastRadius = radius;
        lastLife = life;
        lastDelay = delay;
    }

    /** 선 판의 방향: 앞 fwd 의 반대를 봄 · 볼록한 쪽 = 시작 쪽 start 에서 반시계 90° (mirror 면 시계 90° — 그림이 거울) */
    private static Opt front(Opt card, Vec3 fwd, Obj s, boolean mirror) {
        Vec3 r = V.cross(fwd, V.UP);
        double a = Math.toRadians(s.numOr("start", 90));
        double b = a + (mirror ? -Math.PI / 2 : Math.PI / 2);
        Vec3 bulge = V.add(V.scale(r, Math.cos(b)), V.UP, Math.sin(b));
        return card.with("dir", bulge, "face", V.scale(fwd, -1), "roll", 0.0);
    }

    /** 내려찍기의 땅 충격 (휘두름이 끝나는 때): 땅 고리 · 튀는 불티 */
    private static void impact(ServerPlayer sp, Obj s, double radius, double at, double[] glow, double[] core) {
        List<Object> ip = s.listOrNull("impact");
        int delay = Math.max(0, (int) Math.round(at * 20));
        Tasks.later(delay, () -> {
            if (sp.isRemoved()) return;
            double yaw = Math.toRadians(sp.getYRot());
            Vec3 f = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 r = V.cross(f, V.UP);
            Vec3 p = V.add(V.add(V.add(sp.position(), r, num(ip, 0)), V.UP, num(ip, 1)), f, num(ip, 2));
            double size = radius * cfg().numOr("impactSize", 0.7);
            // 2026-11-26 사용자 "마크 파티클은 최소한으로": 땅 충격 고리 · 3D 조각만 (튀는 불티 sparks 와 위르드식 바닐라 겹은 뺌 — BasicFx.quiet)
            mmorpg.fabric.job.BasicFx.quiet(() -> {
                mmorpg.fabric.skill.SkillFx.shock(sp.level(), p, glow, size, 0.42);
                mmorpg.fabric.skill.SkillFx.shock(sp.level(), p, core, size * 0.6, 0.3);
            });
            // 2026-11-14 그림체 "섞음" (3D 는 블록 픽셀): 내려찍은 자리에서 3D 바위 조각이 솟아 앞으로 튐 (RuneSwing.erupt — 틈의 빛 = 무기 색)
            int debris = (int) s.numOr("debris", 0);
            if (debris > 0) mmorpg.fabric.rune.RuneSwing.erupt(sp.level(), p, f, debris, s.numOr("debrisSpread", 150), 0.3, size * 0.5, 0.3, 0.55, size * 0.6, glow, false);
        });
    }

    /**
     * 2026-11-14 맞은 자리 섬광 (hit_spark — 빛살 여덟 · 가운데 섬광 · 퍼지는 고리, 판이 보는 사람을 봄): 판이 나간 휘두르기가 맞힌 적마다 (Slash.hit) —
     * 예전 흰 고리 (bashHit · thrustHit) 대신. 적 몸 가운데에서 쓴 사람 쪽으로 조금 앞, 치명타는 크게 · 치명타 색
     */
    public static void hitSpark(ServerPlayer attacker, net.minecraft.world.entity.LivingEntity victim, Obj style, boolean crit) {
        Obj c = cfg();
        if (c == null || !c.truthy("enabled") || victim == null || !(victim.level() instanceof ServerLevel level)) return;
        Obj k = c.objOrNull("spark");
        if (k == null) return;
        Vec3 head = victim.getEyePosition();
        Vec3 mid = new Vec3(head.x, head.y - 0.45, head.z);
        Vec3 to = V.sub(attacker.getEyePosition(), mid);
        double len = Math.max(1e-6, to.length());
        Vec3 at = V.add(mid, V.scale(to, 1 / len), Math.min(k.numOr("ahead", 0.45), len * 0.5));
        double[] glow = color(style, "glow", new double[] {0.8, 0.9, 1});
        double[] col = crit ? color(style, "critColor", new double[] {1.0, 0.85, 0.3}) : glow;
        double[] core = whiten(col, 0.8);
        double life = k.numOr("life", 0.25);
        double size = k.numOr("size", 0.8) * (crit ? k.numOr("crit", 1.4) : 1);
        mmorpg.fabric.Fx3d.spawn(level, "hit_spark", at, Opt.of("scale", size, "life", life, "anim", "play", "animSpeed", 1.0 / life, "faceCam", 1.0,
                "fadeIn", 0.0, "fadeOut", life * 0.1, "glowAlpha", 0.0, "color", col, "glow", core, "alpha", 1.0, "roll", attacker.getRandom().nextDouble() * 90));
        sparks++;
    }

    /** 시험: 띄운 맞은 자리 섬광 수 */
    public static int sparks;

    // ------------------------------------------------------------ 도움

    private static double num(List<Object> l, int i) {
        return l != null && i < l.size() && l.get(i) instanceof Number n ? n.doubleValue() : 0;
    }

    private static double[] color(Obj style, String key, double[] def) {
        if (style == null || !style.has(key)) return def;
        List<Object> l = style.list(key);
        if (l.size() < 3) return def;
        return new double[] {((Number) l.get(0)).doubleValue(), ((Number) l.get(1)).doubleValue(), ((Number) l.get(2)).doubleValue()};
    }

    private static double[] whiten(double[] c, double t) {
        return new double[] {c[0] + (1 - c[0]) * t, c[1] + (1 - c[1]) * t, c[2] + (1 - c[2]) * t};
    }
}
