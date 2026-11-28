package mmorpg.fabric.job;

import mmorpg.core.Jobs;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 0.27.0 직업 스킬 연출 (메이플식 2D 그림 — tools/job_fx_art.py 의 rpg:rfx_j*, 룬 연출의 바닥 문양 · 룬 글자 · 영역 문양 대신):
 * 그림마다 빛 (넓고 흐린 겉 — 직업의 짙은 빛) + 심지 (가늘고 또렷한 속 — 옅은 빛 · 흰색) 두 장을 같은 자리에 겹쳐 frames 장을 수명 동안 차례로 넘김.
 * <ul>
 * <li>slash — 눈앞에서 휘두르는 큰 초승달 베기 (카메라를 봄 — 1인칭 화면 가운데 · 3인칭은 몸 앞)</li>
 * <li>hit — 맞은 적마다 번쩍 · 베인 줄 · 고리 · 조각</li>
 * <li>ring — 땅 (또는 허리 높이) 에 눕힌 한 바퀴 베기</li>
 * <li>dash · line — 돌진 줄기 · 일섬 (방향으로 누움)</li>
 * <li>burst — 터짐</li>
 * <li>aura — 몸에서 솟는 빛 (시전자 1인칭에서는 숨김 — 몸 가운데의 그림은 카메라가 그림 속이라 픽셀이 화면을 덮는 큰 네모가 됨)</li>
 * </ul>
 * 큰 그림은 1인칭 눈 가까이 (반 크기 안 · 앞뒤 1칸 안) 에 두지 않음 — 카메라 바로 옆의 빌보드는 몇 픽셀이 화면 가득 늘어남.
 * <p>
 * 0.47.0 (사용자 "효과 물체를 입체 모델로" · "평타 · 스킬 이펙트를 더 화려하게"): 물체 그림 (비수 · 창 · 마탄 · 화살 · 방패 · 대망치 · 구체) 은 입체 모델
 * (JobFx3d — Fx3d) 이 몸을 맡고 2D 그림은 옅은 빛으로 남음 ("flat" 선택값이면 2D 만 — 태세 동안 8틱마다 다시 그리는 그림). 타격 · 베기 · 터짐 · 고리 · 땅 찍기 ·
 * 일섬은 빛 한 겹 (잔상 · 번짐) 과 불티를 더함.
 */
final class JobFx {
    private JobFx() {}

    static final double[] WHITE = RuneKit.WHITE;
    /**
     * 0.50.0 (사용자 "3d로 되어있는 애들 2d로 다시 바꾸자 대신 엄청 고퀄로 다듬어야 함"): 효과 물체 (마탄 · 화살 · 구체 · 비수 · 창 · 망치 · 방패 …) 는 모두 2D
     * — 파티클 그림 (이 파일의 함수 — v2 그림) 과, 0.47.0 입체 모델 자리에는 같은 크기의 2D 그림 판 (JobFx3d.CARDS — 사신의 니플헤임의 문 · 망자의 손만 입체)
     */
    static final boolean FLAT = true;
    static final int SLASH = 8;
    static final int HIT = 6;
    static final int RING = 8;
    static final int DASH = 6;
    static final int LINE = 6;
    static final int BURST = 8;
    static final int AURA = 8;
    static final int SPEED = 4;
    /** 0.28.0 전사 · 매지션 · 궁수 그림 (tools/job_fx_art_more.py) 의 장 수 */
    static final int SMASH = 8;
    static final int BREAK = 6;
    static final int WHIRL = 8;
    static final int TWISTER = 8;
    static final int COMET = 4;
    static final int BOLT = 4;
    static final int SHATTER = 8;
    static final int ORB = 6;
    static final int BEAM = 6;
    static final int BOOK = 8;
    static final int PAGE = 4;
    static final int ARROW = 4;
    static final int BOW = 6;
    static final int TARGET = 6;
    static final int WIND = 8;
    /** 0.29.0 암살자 · 창술사 · 사신 그림 (tools/job_fx_art_three.py) 의 장 수 */
    static final int PETAL = 8;
    static final int DAGGER = 4;
    static final int SMOKE = 8;
    static final int CROSS = 6;
    static final int STAB = 6;
    static final int SPIN = 8;
    static final int SPEAR = 4;
    static final int SOUL = 6;
    static final int REAPER = 8;
    static final int GATE = 8;
    static final int HAND = 6;
    /** 0.30.0 성기사 · 사제 · 수호기사 그림 (tools/job_fx_art_four.py) 의 장 수 */
    static final int THUNDER = 6;
    static final int VOLT = 8;
    static final int MAUL = 4;
    static final int WING = 4;
    static final int STUN = 8;
    static final int JUDGE = 4;
    static final int HEAL = 6;
    static final int NOTE = 4;
    static final int STIGMA = 4;
    static final int BELL = 8;
    static final int CHAIN = 4;
    static final int BUCKLER = 4;
    static final int AEGIS = 6;
    /**
     * 0.50.0 v2 그림 (tools/job_fx_art_v2.py — 사용자 "3d로 되어있는 애들 2d로 다시 바꾸자 대신 엄청 고퀄로 다듬어야 함": 입체로 바꿨던 물체를 더 곱게 다시 그린
     * 2D) 의 장 수. 크기 (size) 는 v1 과 같은 뜻이 되게 각 함수에서 몸 범위의 비로 맞춤
     */
    static final int BOLT2 = 4;
    static final int ARROW2 = 4;
    static final int SPEAR2 = 4;
    static final int DAGGER2 = 8;
    static final int MAUL2 = 4;
    static final int BELL2 = 8;
    static final int BUCKLER2 = 8;
    static final int AEGIS2 = 6;
    /**
     * 0.51.0 전사 2차 그림 (tools/job_fx_art_adv.py) 의 장 수: 곰의 혼 · 곰 앞발 · 달 (블러드 나이트의 블러드 문 — 섀도 헌터 는 재설계안 2판에서 뺌) · 재설계안 2판 — 땅에서 솟는 돌창 (워로드) · 결투 말뚝 · 여덟 팔 ·
     * 결투장 바닥 (글래디에이터)
     */
    static final int BEAR = 8;
    static final int PAW = 4;
    static final int MOON = 8;
    /** 0.51.0 차원의 틈 (rfx_jtear — 디멘션 슬래시): 0 ~ 1 갈라짐 · 2 ~ 5 벌어져 일렁임 (이어 돌림) · 6 ~ 7 닫힘 */
    static final int TEAR = 8;
    static final int SPIKE = 8;
    /**
     * 0.51.0 마검사 2차 그림: 공중 룬 글자 (종류마다 장 수 · 종류) · 큰 검기 (rfx_jwave — 단타 직업 스킬의 커다란 초승달 검기, tools/job_fx_art_adv.py)
     */
    static final int GLYPH = 6;
    static final int GLYPH_KINDS = 3;
    static final int BIG_WAVE = 8;
    static final int STAR = 8;
    static final int BOW2 = 8;
    static final int HITS = 6;
    /** rfx_jhits 의 직업 줄 차례 (줄 i: 빛 칸 i × 12 + 0 ~ 5 · 심지 i × 12 + 6 ~ 11) */
    private static final java.util.List<String> HIT_ROWS = java.util.List.of("swordsman", "warrior", "spellblade", "mage", "archer", "assassin", "lancer",
            "reaper", "paladin", "priest", "guardian");
    /** 그림 칸의 고리 반지름 = 사각형 반 크기 × 0.88 (tools/job_fx_art.py ring_frame R = 칸의 0.44) */
    private static final double RING_R = 0.88;

    /** 0.51.0 그림 · 소리를 고르는 직업 id: 2차 직업은 1차 직업의 그림 (색은 2차 직업 색) — 블러드 나이트의 맞은 자리만 따로 (피 튀김) */
    static String fid(Jobs.Job j) {
        return j == null ? "" : j.advanced() ? j.base() : j.id();
    }

    // ------------------------------------------------------------ 색

    /** 겉빛: 직업 두 빛 중 더 짙은 쪽 (검사 하늘색 · 마검사 보라 · 0.51.0 글래디에이터 진홍 · 소드 콜러 청록) */
    static double[] outer(Jobs.Job j) {
        double[] a = JobKit.glow(j);
        double[] b = JobKit.core(j);
        return sat(a) >= sat(b) ? a : b;
    }

    /** 속빛: 다른 쪽을 흰색 쪽으로 (검사 흰빛 · 마검사 옅은 청록 · 0.51.0 글래디에이터 옅은 모래 금빛) */
    static double[] inner(Jobs.Job j) {
        double[] a = JobKit.glow(j);
        double[] b = JobKit.core(j);
        double[] o = sat(a) >= sat(b) ? b : a;
        return new double[] {o[0] + (1 - o[0]) * 0.55, o[1] + (1 - o[1]) * 0.55, o[2] + (1 - o[2]) * 0.55};
    }

    private static double sat(double[] c) {
        double max = Math.max(c[0], Math.max(c[1], c[2]));
        double min = Math.min(c[0], Math.min(c[1], c[2]));
        return max <= 0 ? 0 : (max - min) / max;
    }

    // ------------------------------------------------------------ 보는 사람

    /** 시전자가 1인칭이면 숨김 (몸 둘레 · 발밑 · 머리 위 그림) */
    static Opt hide1p(ServerPlayer sp) {
        return Opt.of("view", 1.0, "owner", (double) sp.getId());
    }

    /** 시전자의 1인칭에서만 (눈앞에 따로 그리는 그림) */
    static Opt only1p(ServerPlayer sp) {
        return Opt.of("view", 2.0, "owner", (double) sp.getId());
    }

    /** 보는 사람 값의 주인 (owner id — 없으면 null) */
    static ServerPlayer ownerOf(ServerLevel level, Opt view) {
        int id = view == null ? 0 : (int) view.num("owner", 0);
        return id != 0 && level.getEntity(id) instanceof ServerPlayer p ? p : null;
    }

    // ------------------------------------------------------------ 그리기

    /** 그림 한 벌 (빛 칸 0 · 심지 칸 frames): life 초 동안 frames 장. o: dir · size · spin · spinRate · speed · grow · fade · alpha · coreAlpha · vel · view · owner */
    static void two(ServerLevel level, String name, int frames, Vec3 at, double life, Opt o, double[] glow, double[] core) {
        two(level, name, frames, 0, at, life, o, glow, core);
    }

    /** 같은 것 — 빛 칸 base · 심지 칸 base + frames (rfx_jring 의 뒤집은 장면은 base = 2 × frames) */
    static void two(ServerLevel level, String name, int frames, int base, Vec3 at, double life, Opt o, double[] glow, double[] core) {
        double fps = frames / Math.max(0.05, life);
        Opt b = o.with("life", life, "frames", (double) frames, "fps", fps, "fade", o.num("fade", 0.2));
        // 2026-11-16 칠한 직업 (매지션 라인 — 직업 빛 · 스킬 빛 묶음): 예전 rfx 와 같은 자리 · 크기 · 방향 · 움직임의 칠한 그림 한 장 (PhantomFx.painted)
        if (PhantomFx.painted(level, name, base, at, b, glow)) return;
        RuneKit.rfx(level, name, at, b.with("color", glow, "cell", (double) base));
        RuneKit.rfx(level, name, at, b.with("color", core, "cell", (double) (base + frames), "alpha", o.num("coreAlpha", o.num("alpha", 1))));
    }

    /** 화면 위쪽 (보는 쪽에 수직 — 고개를 들고 숙여도 화면에서 위) */
    static Vec3 screenUp(Vec3 look) {
        Vec3 up = V.sub(V.UP, V.scale(look, V.dot(V.UP, look)));
        double l = V.len(up);
        return l < 1e-4 ? V.UP : V.scale(up, 1 / l);
    }

    /**
     * 눈앞 큰 베기 (rfx_jslash — 카메라를 봄): 눈에서 보는 쪽 ahead 칸 · 화면 아래 down 칸, size = 가로 반 칸 (세로 = 반), tilt = 화면에서 기운 각
     * (도 — 0 = 왼쪽에서 아래를 지나 오른쪽으로, 180 = 뒤집혀 오른쪽 위에서 왼쪽으로). 1인칭 화면 가운데 · 3인칭은 몸 앞
     */
    static void slash(ServerPlayer sp, Jobs.Job j, double ahead, double down, double size, double tilt, double life) {
        Vec3 look = sp.getViewVector(1F);
        Vec3 at = V.add(V.add(sp.getEyePosition(), look, ahead), screenUp(look), -down);
        PhantomFx.Lib L = PhantomFx.elem(j);
        PhantomFx.Moon moon = L != null ? slashMoon(sp, down, size, tilt, 0, 0) : null;
        WyrdKit.slash(sp, PhantomFx.lib(j), at, look, tilt, size, moon); // 2026-11-16 위르드식 바닐라 파티클 겹 (3인칭 · 다른 사람은 반달을 따라)
        if (L != null) {
            // 2026-11-28 전방 참격 (직업 도감 표시 — 트리니티 엣지 · 블레이드 아포칼립스 · 라이트닝 드로우 · 리포스트 · 블레이드 에코 · 블러드 클레이브 "1인칭 참격이 앞을
            // 안보고 있음", 늘 지킬 규칙 "참격은 따로 말이 없으면 칼빛이 앞을 봄 (1인칭 포함)"): 1인칭 (주인) = 카메라를 보는 눈앞 초승달 대신 룬 전방 참격과 같은 틀
            // (PhantomFx.fpFront — 가로 = 눈 아래 앞으로 불룩한 누운 반달 · 세로 · 대각선 = 화면 가운데를 지나는 곧은 칼빛) + 조금 크고 옅은 잔상 겹. 몸과 같이 앞으로
            // (돌진 중 베기가 뒤에 남지 않게 — 몸 빠르기의 앞쪽 몫)
            Vec3 vel = RuneKit.bodyVel(sp);
            Vec3 h = Kit.facingOf(sp);
            double fwd = Math.max(0, V.dot(vel, h));
            PhantomFx.fpFront(sp.level(), L, sp, at, h, tilt, size * 0.85, fwd, life, 1.0);
            PhantomFx.fpFront(sp.level(), L, sp, V.add(at, h, 0.15), h, tilt, size * 0.85 * 1.14, fwd, life * 0.9, 0.42); // 1인칭 잔상 겹 (조금 크게 · 옅게)
            // 2026-11-16 3인칭 · 다른 사람 = 앞을 보는 반달 (사용자 "검사 왜 자꾸 앞을 안보고 위나 아래를 보고 있냐니깐? 반달 모양으로" — 보는 쪽에 선 판은 영상 카메라에서
            // 아래로 불룩 ∪ (그물 침대) · 위로 불룩 ∩ 으로만 보였음): 몸 앞을 감싸는 휘두른 면의 반달 (불룩한 날 = 앞) + 조금 크고 기운 옅은 잔상
            PhantomFx.moonCard(sp.level(), L, moon, PhantomFx.hide1p(sp), 0.95, life, vel);
            PhantomFx.moonCard(sp.level(), L, slashMoon(sp, down, size * 1.14, tilt, 6, 7), PhantomFx.hide1p(sp), 0.45, life * 0.9, vel);
            return;
        }
        Opt own = only1p(sp);
        // 0.50.0 직업 큰 베기 그림 (재설계표 — 검사 은빛 초승달 · 전사 도끼 궤적 · 마검사 두 겹 칼빛 · 사신 큰 낫 초승달, 나머지는 공통)
        String name = slashName(j);
        int frames = slashFrames(j);
        two(sp.level(), name, frames, at, life, own.with("size", size, "spin", tilt, "vel", RuneKit.bodyVel(sp), "fade", 0.15), outer(j), inner(j));
        // 0.47.0 더 화려하게: 조금 크고 조금 기운 잔상 한 겹 (옅게 — 두 겹의 칼빛)
        two(sp.level(), name, frames, V.add(at, look, 0.15), life * 0.9, own.with("size", size * 1.14, "spin", tilt + 7, "vel", RuneKit.bodyVel(sp), "fade", 0.2,
                "alpha", 0.42, "coreAlpha", 0.3), outer(j), inner(j));
        // 0.50.0 3인칭 · 다른 사람: 카메라를 보는 그림 대신 세상에 놓인 참격 판 — 2026-11-14 앞을 봄 (1인칭 눈앞 베기와 같은 모습이 같은 자리에 섬) · 1인칭처럼
        // 조금 크고 기운 옅은 잔상 판 한 겹 (사용자 "참격이 잘 안보임" — 트리니티 엣지)
        slashCard(sp.level(), at, look, tilt, size * CARD, life, RuneKit.bodyVel(sp), j, hide1p(sp));
        slashCard(sp.level(), V.add(at, look, 0.15), look, tilt + 7, size * CARD * 1.14, life * 0.9, RuneKit.bodyVel(sp), j, hide1p(sp).with("alpha", 0.45));
    }

    /**
     * 2026-11-16 눈앞 큰 베기의 3인칭 반달 (원소 공용 묶음): 호의 가운데 = 가슴 높이 (눈 − 0.37 − 화면 아래 down × 0.25) · 몸 앞 0.3칸 → 끝 둘이 몸 양옆 · 불룩한 날이
     * 몸 앞 0.3 + 반지름 칸 (예전 판의 가운데 — 눈앞 ahead 칸 — 와 거의 같은 곳). 반지름 = size × 0.85 (예전 판의 칼빛 너비 size × 1.58 의 반보다 조금 크게 — 몸 앞을
     * 넉넉히 감쌈). lift · roll = 더 드는 각 · 앞 축 둘레로 더 기울임 (잔상 겹)
     */
    static PhantomFx.Moon slashMoon(ServerPlayer sp, double down, double size, double tilt, double lift, double roll) {
        Vec3 h = Kit.facingOf(sp);
        Vec3 C = V.add(V.up(sp.position(), sp.getEyeHeight() - 0.37 - 0.25 * down), h, 0.3);
        // 2026-11-28 전방 참격: 보는 눈 쪽으로 돌리지 않음 (휘두름 면 그대로 · 앞 날만 FRONT_LIFT — 직업 도감 표시 "3인칭 참격이 다 세로로 나감" · "가로로 안휩쓸고
        // 세로 참격이 나가는중": 눈 쪽으로 최대 65° 돌린 가로 반달이 옆 영상 카메라에서 세운 "(" 로 보였음 — 룬 전방 참격과 같음)
        return PhantomFx.moon(C, h, tilt, size * 0.85, null, PhantomFx.FRONT_LIFT + lift, roll).above(sp.getY());
    }

    /**
     * 참격 판의 방향 (2026-11-14 사용자 도감 메모 "참격이 앞을 안보고 있음" — 휘두른 면에 선 판은 옆 · 뒤에서 옆을 보는 초승달 "(" 로 보였음): FRONT = 앞을 봄
     * (판의 면이 dir — 1인칭 눈앞 베기 rfx_jslash 와 같은 모습 · 기울기가 세상에 섬, 뒤 · 3인칭에서 넓은 면), UP = 위를 봄 (땅과 나란히 누움 — 불룩한 날이 dir 의
     * 수평 쪽), SWING = 휘두른 면 (예전 — 불룩한 날이 dir 쪽 · 가로 휘두름은 보는 사람마다 dir 둘레로 돎: 날아가는 검기)
     */
    enum CardFace {
        FRONT, UP, SWING,
        /**
         * 2026-11-16 앞을 보는 반달 (기본 — 원소 공용 묶음: PhantomFx.moon · 그림 가운데 = at, 불룩한 날 = dir 의 수평). 묶음이 없는 직업 (예전 판 모델) 은 FRONT 와 같음
         */
        MOON
    }

    /** 참격 판 빛: 겉빛 */
    static double[] cardColor(Jobs.Job j) {
        return outer(j);
    }

    /**
     * 참격 판의 크기 (파티클 size 의 몫 — 파티클은 1인칭 눈앞 화면을 채우게 커서, 세상에 놓으면 몸보다 너무 큼 · 룬 ARC_CARD 와 같은 뜻). 2026-11-14 앞을 보는 판으로 바꾸며
     * 0.75 → 0.88 (뒤에서 넓은 면이 보이므로 1인칭 그림에 가깝게)
     */
    static final double CARD = 0.88;

    /**
     * 0.50.0 직업 참격 판 (사용자 "참격 방향 잡혀있는지 확인하고" — fxmodel slash_job: rfx_jslash 여덟 장을 붙인 판, 불룩한 날 = 판의 +Y): 불룩한 날이 dir 쪽,
     * 판의 면 = 화면에서 기운 각 tilt (JobFx.slash 와 같은 뜻 — 0 = 가로 휘두름) 를 dir 둘레로 옮긴 것 → 가로 휘두름은 누운 판 (보는 사람마다 dir 둘레로 돌아
     * 넓은 면을 보임 — RuneKit.faceCamIfFlat), 세로 휘두름은 선 판. vel = 같이 움직임 (칸/초). view = 보는 사람 걸러내기 (hide1p · only1p)
     */
    static void slashCard(ServerLevel level, Vec3 at, Vec3 dir, double tilt, double size, double life, Vec3 vel, Jobs.Job j, Opt view) {
        slashCard(level, at, dir, tilt, size, life, vel, j, view, CardFace.MOON);
    }

    /**
     * 같은 것 — 방향 정함. FRONT: 판의 면 = dir 의 반대 (dir 쪽을 보는 사람에게 앞면), 불룩한 날 = 화면 아래를 tilt 도 반시계로 돌린 쪽 (rfx_jslash 의 spin 과 같은 뜻 —
     * 0 = 아래로 불룩, 판 모델은 그림을 180° 돌려 불룩한 날이 +Y 라 그 사람 눈에 그림 그대로). UP: 면 = 위, 불룩한 날 = dir 의 수평을 위에서 tilt 도 돌린 쪽
     */
    static void slashCard(ServerLevel level, Vec3 at, Vec3 dir, double tilt, double size, double life, Vec3 vel, Jobs.Job j, Opt view, CardFace face) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) {
            // 2026-11-15 원소 공용 묶음: 칼빛 초승달 판 — 앞을 보고 섬 (앞뒤 두 면) · UP 은 땅에 누움. 사용자 "참격이 앞을 바라봐야 하는데 위를 보는데?" (카메라를 보는
            // 판은 높은 카메라 쪽으로 뒤로 누워 위를 보는 것처럼 보였음) → 2026-11-14 메모 때 정한 앞을 보는 판으로 되돌림
            // 크기: 예전 판 모델 slash_job 은 scale 1 에 가로 2칸 (칼빛은 그 0.9) — size 그대로 쓰면 예전의 반이었음
            double w = size * 2 * PhantomFx.SLASH_FILL;
            if (face == CardFace.UP) PhantomFx.cardUp(level, L, at, dir, tilt, w, PhantomFx.who(view));
            else if (face == CardFace.SWING) PhantomFx.cardSwing(level, L, null, at, dir, V.len(vel), w, tilt, life, PhantomFx.who(view), view.num("alpha", 1.0));
            else if (face == CardFace.FRONT || Math.hypot(dir.x, dir.z) < 0.2) PhantomFx.card(level, L, at, dir, tilt, w, PhantomFx.who(view), view.num("alpha", 0.95), life,
                    vel);
            else {
                // 2026-11-16 앞을 보는 반달 (사용자 "앞을 안보고 위나 아래를 보고" — 보는 쪽에 선 판은 ∪ · ∩ 로만 보였음): 그림 가운데 = at (예전 판 자리) · 칼빛 너비 w →
                // 반지름 w / 2 · 가장 낮은 날이 땅 위
                // 2026-11-28 전방 참격: 보는 눈 쪽으로 돌리지 않음 (slashMoon 과 같음)
                PhantomFx.Moon m = PhantomFx.moon(at, dir, tilt, w / 2, null, PhantomFx.FRONT_LIFT, 0).centered(at);
                m = m.above(RuneKit.groundAt(level, at, -1e9));
                PhantomFx.moonCard(level, L, m, PhantomFx.who(view), view.num("alpha", 0.95), life, vel);
            }
            return;
        }
        Vec3 d = V.len(dir) > 1e-6 ? V.unit(dir) : V.UP;
        double lf = Math.max(0.05, life);
        double roll = -tilt;
        Opt card = Opt.of("dir", d, "face", V.UP, "roll", roll, "scale", size, "life", lf, "grow", 0.15, "vel", vel, "anim", "play", "animSpeed", 1.0 / lf,
                "fadeIn", 0.0, "fadeOut", lf * 0.3, "glowAlpha", 0.0, "color", cardColor(j), "glow", inner(j), "alpha", view.num("alpha", 0.95), "shine", 0.15, "view",
                view.num("view", 0), "owner", view.num("owner", 0));
        switch (face) {
            case FRONT, MOON -> {
                Vec3 up = screenUp(d);
                Vec3 right = V.cross(d, up);
                right = V.len(right) > 1e-6 ? V.unit(right) : V.rightOf(V.flat(d).lengthSqr() > 1e-6 ? V.unit(V.flat(d)) : new Vec3(0, 0, 1));
                double a = Math.toRadians(tilt);
                Vec3 bulge = V.unit(V.add(V.scale(up, -Math.cos(a)), right, Math.sin(a)));
                mmorpg.fabric.Fx3d.spawn(level, slashModel(j), at, card.with("dir", bulge, "face", V.scale(d, -1), "roll", 0.0));
            }
            case UP -> {
                Vec3 h = V.flat(d);
                h = V.len(h) > 1e-6 ? V.unit(h) : new Vec3(0, 0, 1);
                mmorpg.fabric.Fx3d.spawn(level, slashModel(j), at, card.with("dir", V.turnY(h, tilt), "face", V.UP, "roll", 0.0));
            }
            default -> mmorpg.fabric.Fx3d.spawn(level, slashModel(j), at, RuneKit.faceCamIfFlat(card, d, V.UP, roll));
        }
    }

    /**
     * 0.50.0 날아가는 검기 (연참 검기 · 룬 베기 검기): 시전자 1인칭에는 지금 그림 (카메라를 보는 rfx_jslash — dir · speed 로 날아감),
     * 3인칭 · 다른 사람에게는 날아가는 참격 판 (불룩한 날이 날아가는 쪽 — 룬 0.48.2 와 같음). o = 파티클 값 (size · spin · grow · alpha · fade …)
     */
    static void wave(ServerPlayer sp, Jobs.Job j, Vec3 at, Vec3 dir, double speed, double life, Opt o) {
        ServerLevel level = sp.level();
        Vec3 d = V.len(dir) > 1e-6 ? V.unit(dir) : V.UP;
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) {
            // 2026-11-15 원소 공용 묶음: 날아가는 칼빛 초승달 — 1인칭 (주인) 은 카메라를 봄 (눈앞 베기와 같은 기울기 뜻: 검기 기울기 = 베기 + 180), 3인칭 · 다른 사람은
            // 앞을 보고 선 판이 날아감 (사용자 "참격이 앞을 바라봐야 하는데 위를 보는데?")
            WyrdKit.trail(level, L, at, V.add(at, d, speed * life), (int) Math.round(life * 20), o.num("size", 1), PhantomFx.hide1p(sp)); // 2026-11-16 바닐라 꼬리
            // 3인칭 · 다른 사람: 날아가는 반달 (2026-11-16 — 불룩한 날 = 날아가는 쪽 · 눈앞 베기 반달과 같은 방향 뜻) — 예전 크기 size × CARD × 1.1 (판 모델 가로 2칸)
            double w = o.num("size", 1) * CARD * 1.1 * 2 * PhantomFx.SLASH_FILL;
            if (Math.abs(d.y) > 0.7) {
                PhantomFx.wave(level, L, at, d, speed, o.num("size", 1) * 0.9, o.num("spin", 0) + 180, life, PhantomFx.only1p(sp), o.num("alpha", 1));
                PhantomFx.cardSwing(level, L, sp, at, d, speed, w, o.num("spin", 0), life, PhantomFx.hide1p(sp), o.num("alpha", 1));
            } else {
                // 2026-11-28 전방 참격: 1인칭은 fpFront (카메라를 보는 초승달 대신) · 3인칭 반달은 보는 눈 쪽으로 돌리지 않음
                PhantomFx.fpFront(level, L, sp, at, d, o.num("spin", 0), w / 2, speed, life, o.num("alpha", 1));
                PhantomFx.Moon m = PhantomFx.moon(at, d, o.num("spin", 0), w / 2, null, PhantomFx.FRONT_LIFT, 0).centered(at);
                PhantomFx.moonFly(level, L, m.above(sp.getY()), d, speed, life, PhantomFx.hide1p(sp), o.num("alpha", 1));
            }
            return;
        }
        two(level, slashName(j), slashFrames(j), at, life, o.with("dir", d, "speed", speed, "view", 2.0, "owner", (double) sp.getId()), outer(j), inner(j));
        slashCard(level, at, d, o.num("spin", 0), o.num("size", 1) * CARD * 1.1, life, V.scale(d, speed), j, hide1p(sp), CardFace.SWING);
    }

    /**
     * 0.50.0 직업 고유 타격음 (사용자 "직업 고유 연출"): 검사 맑은 칼 소리 · 전사 둔탁한 쿵 · 마검사 울림 · 매지션 맑은 팅 · 궁수 꽂힘 · 암살자 짧은 샥 ·
     * 창술사 꿰뚫음 · 사신 낮은 혼 소리 · 성기사 천둥 · 사제 종 · 수호기사 금속 — {소리, 높이, 크기}
     */
    private static final java.util.Map<String, Object[]> HIT_SOUND = java.util.Map.ofEntries(
            java.util.Map.entry("swordsman", new Object[] {"block.amethyst_block.hit", 1.9, 0.5}),
            java.util.Map.entry("warrior", new Object[] {"mace.smash_ground", 0.85, 0.35}),
            java.util.Map.entry("spellblade", new Object[] {"block.amethyst_block.resonate", 1.3, 0.45}),
            java.util.Map.entry("mage", new Object[] {"block.amethyst_block.chime", 1.7, 0.5}),
            java.util.Map.entry("archer", new Object[] {"entity.arrow.hit", 1.25, 0.45}),
            java.util.Map.entry("assassin", new Object[] {"entity.player.attack.sweep", 1.8, 0.35}),
            java.util.Map.entry("lancer", new Object[] {"item.trident.hit", 1.15, 0.45}),
            java.util.Map.entry("reaper", new Object[] {"particle.soul_escape", 0.8, 0.5}),
            java.util.Map.entry("paladin", new Object[] {"item.trident.thunder", 1.8, 0.12}),
            java.util.Map.entry("priest", new Object[] {"block.bell.hit", 1.9, 0.3}),
            java.util.Map.entry("guardian", new Object[] {"item.shield.block", 1.35, 0.4}));

    /** 맞은 자리 (rfx_jhit): 몸 가운데 · 몸 크기에 맞춤 · 아무렇게나 기욺 */
    static void hit(LivingEntity e, Jobs.Job j, double scale) {
        if (!(e.level() instanceof ServerLevel level)) return;
        // 0.51.0 워록은 사제의 종소리 대신 젖은 찌름 (피)
        Object[] snd = j == null ? null : JobTraits14.WK.equals(j.id()) ? new Object[] {"entity.player.hurt_sweet_berry_bush", 0.85, 0.45} : HIT_SOUND.get(fid(j));
        if (snd != null && RuneKit.fxQuota("jobHitSound", 3)) mmorpg.fabric.skill.SkillFx.play(level, (String) snd[0], e.position(), (double) snd[1], (double) snd[2]);
        double size = (0.75 + Kit.bodyPad(e) * 0.6) * scale;
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) { // 2026-11-15 원소 공용 묶음: X 베기 · 섬광 (피 = 피 튐) · 날아가는 작은 그림
            PhantomFx.hit(level, L, e, scale);
            if (j != null && JobTraits16.FR.equals(j.id())) {
                // 2026-11-16 프로스트 레이더 서리 묶음: 예전처럼 맞은 자리에 얼음 결정 (칠한 jfrost — 자라나 금 가며 깨짐)
                two(level, "jfrost", FROST, Kit.bodyPoint(e), 0.32, Opt.of("size", size * 0.85, "spin", Kit.rand() * 40 - 20, "fade", 0.25), outer(j), inner(j));
            }
            return;
        }
        if (PhantomArcher.family(j)) { // 2026-11-15 팬텀 아처 · 2차 둘: 2D 깃털 바람 대신 단색 블록 베인 자리 (PhantomArcher.hitMark — 직업 색)
            PhantomArcher.hitMark(level, e, size, PhantomArcher.accent(j)); // 2026-11-15 아스널 킹은 금빛 (루비 빨강이 금빛 묶음과 어긋났음)
            // 2026-11-16 위르드식 바닐라 파티클 겹 — 예전 불티 (rpg:arrow_spark → 모드 없는 클라이언트의 색 먼지 다섯) 는 뺌: 위르드식은 먼지를 피 묶음만 씀 (둘레 빛을
            // 받아 해질녘 검은 점) · 겹이 스스로 빛나는 불티 · 번쩍임을 뿌림 (CI 43868005237 라이징 엣지 jobcensus arrow_spark 40)
            WyrdKit.hit(level, PhantomFx.lib(j), e, scale);
            return;
        }
        Vec3 b = Kit.bodyPoint(e);
        // 0.50.0 직업마다 다른 맞은 자리 (rfx_jhits — 재설계표 "맞은 자리": 검사 은빛 베인 줄 · 전사 곰 발톱 세 줄 · 마검사 룬 균열 · 매지션 별 터짐 ·
        // 궁수 깃털 바람 · 암살자 자홍 X · 창술사 원뿔 충격 · 사신 빠져나가는 혼 · 성기사 번개 갈래 · 사제 빛 꽃 · 수호기사 육각 판 금속 섬광 — 처음 두 장 번쩍 → 흩어짐)
        int row = j == null ? -1 : HIT_ROWS.indexOf(fid(j));
        // 사신 (혼이 위로 솟음) 은 돌리지 않음, 나머지는 조금씩 기울임
        double tilt = "reaper".equals(fid(j)) ? 0 : Kit.rand() * 40 - 20;
        if (j != null && JobTraits5.BK.equals(j.id())) {
            // 0.51.0 블러드 나이트: 맞은 자리에 피 튀김 (rfx_jblood — 베인 줄 · 튀는 핏방울) + 은빛 베인 줄 한 겹 (핏빛)
            JobTraits5.blood(level, b, size * 1.05, j, 0.36, Opt.of("spin", tilt));
            two(level, "jhits", HITS, 0, b, 0.3, Opt.of("size", size * 0.8, "spin", tilt, "fade", 0.25, "alpha", 0.8), outer(j), inner(j));
        } else if (j != null && JobTraits14.WK.equals(j.id())) {
            // 0.51.0 워록: 사제의 빛 꽃 대신 피 튀김 (rfx_jblood — 진홍 · 금빛 속)
            JobTraits5.blood(level, b, size, j, 0.34, Opt.of("spin", tilt));
        } else if (j != null && JobTraits16.FR.equals(j.id())) {
            // 2026-11-07 프로스트 레이더: 얼음 결정 (rfx_jfrost — 자라나 금 가며 깨짐) + 전사의 도끼 자국 (옅게)
            two(level, "jfrost", FROST, b, 0.32, Opt.of("size", size * 0.85, "spin", tilt, "fade", 0.25), outer(j), inner(j));
            two(level, "jhits", HITS, Math.max(0, row) * 12, b, 0.3, Opt.of("size", size * 0.85, "spin", tilt, "fade", 0.25, "alpha", 0.7), outer(j), inner(j));
        } else if (row >= 0) two(level, "jhits", HITS, row * 12, b, 0.32, Opt.of("size", size * 0.9, "spin", tilt, "fade", 0.25), outer(j), inner(j));
        else two(level, "jhit", HIT, b, 0.3, Opt.of("size", size, "spin", Kit.rand() * 360, "fade", 0.2), outer(j), inner(j));
        // 0.47.0 더 화려하게: 맞은 자리의 짧은 번쩍 (터짐 작은 장) · 튀는 불티 (직업 빛)
        two(level, "jburst2", BURST, b, 0.2, Opt.of("size", size * 0.55, "spin", Kit.rand() * 360, "alpha", 0.75, "coreAlpha", 0.9, "fade", 0.3), outer(j), inner(j));
        mmorpg.fabric.skill.SkillFx.sparks(level, b, inner(j), 5, 3.5 + scale);
    }

    /**
     * 땅 (또는 그 높이) 에 눕힌 한 바퀴 베기 (rfx_jring — 면은 늘 위를 봄): 반지름 radius 칸, reverse = 반시계 (좌우를 뒤집은 장면 — 면을 아래로 눕히면 위에서
     * 보이지 않음). o: alpha · coreAlpha · fade · view · owner · grow · vel
     */
    static void ring(ServerLevel level, Vec3 center, double radius, Jobs.Job j, boolean reverse, double life, Opt o) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        // 2026-11-16 위르드식 바닐라 파티클 겹 (칠한 직업 모두 — 원소 공용 · 칠한 매지션 라인 · 팬텀 아처 줄기)
        WyrdKit.ring(level, PhantomFx.lib(j), center, radius, reverse, (int) Math.round(life * 20), PhantomFx.who(o));
        // 2026-11-16 칠한 직업 (매지션 라인) 은 아래 예전 길 — jring2 를 같은 수명 (도는 장면이 수명에 맞춤) · 같은 잔상 고리로 칠한 고리 (PhantomFx.painted). 원소 공용
        // 길 (spin 8틱 · 오래 머무는 고리는 가는 땅 고리) 은 예전 고리보다 일찍 사라지거나 가늘었음 (CI 43777285755 프로스트 블링크 · 포비든 그리모어)
        if (L != null && PhantomFx.painter(outer(j)) == null) { // 2026-11-15 원소 공용 묶음: 한 바퀴 베기 (강철 spin — 짧은 것) · 오래 머무는 범위 고리는 땅 고리
            PhantomFx.spin(level, L, center, radius, reverse, o.num("alpha", 1), (int) Math.round(life * 20), PhantomFx.who(o));
            return;
        }
        if (j != null && "priest".equals(fid(j))) {
            // 0.50.0 사제는 베는 고리 대신 빛 고리 (재설계표 "빛 고리") — 조금 바깥의 옅은 고리 한 겹
            halo(level, center, radius, j, life, o);
            double a = o.num("alpha", 1);
            halo(level, V.up(center, 0.02), radius * 1.12, j, life * 0.9, o.with("alpha", a * 0.4, "coreAlpha", a * 0.3));
            return;
        }
        two(level, "jring2", RING, reverse ? 2 * RING : 0, center, life, o.with("dir", V.UP, "size", radius / RING_R, "spin", o.num("spin", 0)), outer(j), inner(j));
        // 0.47.0 더 화려하게: 조금 바깥의 옅은 잔상 고리 (거꾸로 — 겹친 두 바퀴)
        double a = o.num("alpha", 1);
        two(level, "jring2", RING, reverse ? 0 : 2 * RING, V.up(center, 0.02), life * 0.9, o.with("dir", V.UP, "size", radius * 1.07 / RING_R, "spin", o.num("spin", 0) + 40,
                "alpha", a * 0.38, "coreAlpha", a * 0.28), outer(j), inner(j));
    }

    /** 세운 둥근 베기 (rfx_jring 을 normal 쪽을 보게 — 보는 사람 쪽을 보게 두면 눈앞 고리 · 적 둘레 고리) */
    static void ringFacing(ServerLevel level, Vec3 center, double radius, Jobs.Job j, Vec3 normal, double life, Opt o) {
        two(level, "jring2", RING, center, life, o.with("dir", normal, "size", radius / RING_R, "spin", o.num("spin", 0)), outer(j), inner(j));
    }

    /** 1인칭 눈앞 고리 (시전자의 1인칭에만 — 태세 · 각성 신호): 눈앞 ahead 칸에 반지름 radius 칸, 화면을 보고 시계 방향으로 한 바퀴 */
    static void eyeRing(ServerPlayer sp, Jobs.Job j, double ahead, double radius, double life) {
        eyeRing(sp, j, ahead, radius, life, RuneKit.bodyVel(sp));
    }

    /** 같은 것 — vel (칸/초) 로 같이 움직임 (0.29.0 순간 이동 걸음으로 나아가는 망령 걸음: 걸음마다 그리면 다음 틱에 카메라 뒤로 지나감) */
    static void eyeRing(ServerPlayer sp, Jobs.Job j, double ahead, double radius, double life, Vec3 vel) {
        Vec3 look = sp.getViewVector(1F);
        ringFacing(sp.level(), V.add(sp.getEyePosition(), look, ahead), radius, j, V.scale(look, -1), life, only1p(sp).with("vel", vel));
    }

    /** 빠른 줄 (rfx_jspeed — 시전자의 1인칭에만, 화면 가장자리): 눈앞 1.4칸, life 초 동안 깜빡이며 흐름 (순간 이동 뒤에 부름 — 자리를 따라가지 않음) */
    static void speed(ServerPlayer sp, Jobs.Job j, double life, double alpha) {
        speed(sp, j, life, alpha, V.ZERO);
    }

    /** 같은 것 — vel (칸/초) 로 같이 움직임 (0.29.0 망령 걸음 — 걸음 동안 눈앞에 머무름) */
    static void speed(ServerPlayer sp, Jobs.Job j, double life, double alpha, Vec3 vel) {
        Vec3 look = sp.getViewVector(1F);
        // 반 크기 1.35 (1.4칸 앞): 줄 안쪽 끝이 화면 가운데에서 약 30° — 위아래 시야 (반 35°) 안에도 줄이 보임
        Opt o = only1p(sp).with("size", 1.35, "loop", 1.0, "alpha", alpha, "fade", 0.4, "spin", Kit.rand() * 360, "vel", vel);
        Opt base = o.with("life", life, "frames", (double) SPEED, "fps", 24.0);
        Vec3 at = V.add(sp.getEyePosition(), look, 1.4);
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null && PhantomFx.has(L, "speed")) { // 2026-11-16 위르드식: 묶음의 칠한 빠른 줄 (같은 자리 · 크기 · 되풀이 — 장 수만 그림판의 것)
            PhantomFx.rfx(sp.level(), L.n("speed"), 1, 0, at, base.with("frames", (double) mmorpg.fabric.vfx.Vfx.sheet(L.n("speed")).frames(), "fps", 16.0),
                    PhantomFx.BILL, 1);
            return;
        }
        RuneKit.rfx(sp.level(), "jspeed2", at, base.with("color", outer(j), "cell", 0.0));
        RuneKit.rfx(sp.level(), "jspeed2", at, base.with("color", inner(j), "cell", (double) SPEED, "alpha", alpha * 0.9));
    }

    /** 같은 것 — 색을 정함 · 묶음 = 그 빛의 묶음 (2026-11-27 공용 스킬 라이트닝 스프린트 — 달리는 동안 1인칭 빠른 줄, vel 로 몸과 함께 나아감) */
    static void speed(ServerPlayer sp, double[] glow, double[] core, double life, double alpha, Vec3 vel) {
        Vec3 look = sp.getViewVector(1F);
        Opt o = only1p(sp).with("size", 1.35, "loop", 1.0, "alpha", alpha, "fade", 0.4, "spin", Kit.rand() * 360, "vel", vel);
        Opt base = o.with("life", life, "frames", (double) SPEED, "fps", 24.0);
        Vec3 at = V.add(sp.getEyePosition(), look, 1.4);
        PhantomFx.Lib L = PhantomFx.painter(glow);
        if (L != null && PhantomFx.has(L, "speed")) {
            PhantomFx.rfx(sp.level(), L.n("speed"), 1, 0, at, base.with("frames", (double) mmorpg.fabric.vfx.Vfx.sheet(L.n("speed")).frames(), "fps", 16.0),
                    PhantomFx.BILL, 1);
            return;
        }
        RuneKit.rfx(sp.level(), "jspeed2", at, base.with("color", glow, "cell", 0.0));
        RuneKit.rfx(sp.level(), "jspeed2", at, base.with("color", core, "cell", (double) SPEED, "alpha", alpha * 0.9));
    }

    /**
     * 2026-11-16 분신 (예전 RuneKit.shadeClone — rfx_shade 와 같은 값): 빛 core (없으면 glow) 를 칠하는 묶음에 분신 그림 (tools/jobvfx/clone.py — 같은 틀 · 자세 · 좌우)
     * 이 있으면 그 그림 (트릭스터 거울 유리 · 전사 · 마검사 잔상), 없으면 예전 길. 발 feet = 그림 아래 끝 · 높이 = 반 크기 size × 2 · 세로축만 카메라를 봄
     */
    static void shade(ServerPlayer sp, ServerLevel level, Vec3 feet, Vec3 face, int pose, double[] glow, double[] core, Opt o) {
        PhantomFx.Lib L = PhantomFx.painter(core);
        if (L == null || !PhantomFx.has(L, "shade")) L = PhantomFx.painter(glow);
        if (L == null || !PhantomFx.has(L, "shade")) {
            RuneKit.shadeClone(sp, level, feet, face, pose, glow, core, o);
            return;
        }
        boolean left = !sp.isRemoved() && V.dot(V.flat(face), V.rightOf(V.flat(sp.getViewVector(1F)))) < 0;
        double size = o.num("size", 0.95);
        Opt b = Opt.of("size", size, "life", o.num("life", 0.4), "fade", o.num("fade", 0.5), "grow", o.num("grow", 0), "alpha", o.num("alpha", 0.92), "frames", 1.0,
                "vel", o.vec("vel", V.ZERO));
        if (o.has("view")) b = b.with("view", o.num("view", 0), "owner", o.num("owner", 0));
        PhantomFx.rfx(level, L.n("shade"), 1, Math.max(0, Math.min(3, pose)) + (left ? 4 : 0), V.up(feet, size), b, PhantomFx.VERT, 1);
    }

    /** 0.29.0 1인칭 화면 네 귀퉁이의 옅은 연기 (시전자의 1인칭에만 — 암영 은신 · 망령 걸음): 눈앞 1.3칸, vel (칸/초) 로 같이 움직임 */
    static void cornerSmoke(ServerPlayer sp, Jobs.Job j, double size, double life, double alpha, Vec3 vel) {
        Vec3 look = sp.getViewVector(1F);
        Vec3 up = screenUp(look);
        Vec3 right = V.unit(V.cross(look, up));
        Vec3 c = V.add(sp.getEyePosition(), look, 1.3);
        for (int i = 0; i < 4; i++) {
            double sx = (i % 2 == 0 ? -1 : 1) * 0.95;
            double sy = (i < 2 ? -1 : 1) * 0.55;
            smoke(sp.level(), V.add(V.add(c, right, sx), up, sy), size, j, life, only1p(sp).with("alpha", alpha, "vel", vel));
        }
    }

    /** 돌진 줄기 (rfx_jdash — 오른쪽이 앞): from → to. 굵기 = 길이의 1/4 (줄 여럿이 그 안에) */
    static void dash(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.2) return;
        two(level, "jdash2", DASH, V.lerp(from, to, 0.5), life, o.with("dir", V.scale(d, 1 / len), "size", len / 2), outer(j), inner(j));
        streakSparks(level, from, to, j, o);
    }

    /** 같은 것 — 색을 정함 (불티 없이) */
    static void dash(ServerLevel level, Vec3 from, Vec3 to, double[] glow, double[] core, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.2) return;
        two(level, "jdash2", DASH, V.lerp(from, to, 0.5), life, o.with("dir", V.scale(d, 1 / len), "size", len / 2), glow, core);
    }

    /** 0.47.0 더 화려하게: 줄기 · 일섬을 따라 흩어지는 불티 (몇 개 — 1인칭 숨김 그림이면 같이 숨김은 못 함: 줄 위 1칸 넘게 떨어진 곳만) */
    private static void streakSparks(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, Opt o) {
        if (o.num("view", 0) != 0) return;
        for (int i = 0; i < 3; i++) {
            Vec3 p = V.lerp(from, to, 0.2 + 0.3 * i + Kit.rand() * 0.1);
            mmorpg.fabric.skill.SkillFx.fx(level, "rpg:arrow_spark", p, Opt.of("dir", V.unit(new Vec3(Kit.rand() - 0.5, 0.7, Kit.rand() - 0.5)), "speed", 2.2, "size", 0.12,
                    "grow", 0.6, "life", 0.32, "color", inner(j), "alpha", 1.0));
        }
    }

    /** 일섬 (rfx_jline): from → to — 가는 선이 그어지고 가운데가 부풀었다 사라짐 */
    static void line(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.2) return;
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null && PhantomFx.hasArt(L, "cut")) { // 2026-11-15 원소 공용 묶음: 일섬 (그어짐 → 잠깐 머묾 → 터져 벌어짐)
            PhantomFx.cut(level, L, from, to, Math.max(1, (int) Math.round(life * 20) - 6), true, PhantomFx.who(o));
            return;
        }
        two(level, "jline2", LINE, V.lerp(from, to, 0.5), life, o.with("dir", V.scale(d, 1 / len), "size", len / 2), outer(j), inner(j));
        streakSparks(level, from, to, j, o);
    }

    /** 같은 것 — 색을 정함 (불티 없이) */
    static void line(ServerLevel level, Vec3 from, Vec3 to, double[] glow, double[] core, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.2) return;
        PhantomFx.Lib L = PhantomFx.painter(glow);
        if (L != null && PhantomFx.hasArt(L, "cut")) { // 2026-11-16 칠한 직업 빛 (트릭스터 거울 속 나의 일섬 등): 그 묶음의 일섬
            PhantomFx.cut(level, L, from, to, Math.max(1, (int) Math.round(life * 20) - 6), true, PhantomFx.who(o));
            return;
        }
        two(level, "jline2", LINE, V.lerp(from, to, 0.5), life, o.with("dir", V.scale(d, 1 / len), "size", len / 2), glow, core);
    }

    /** 터짐 (rfx_jburst — 카메라를 봄) */
    static void burst(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) { // 2026-11-15 원소 공용 묶음: 섬광 · 작은 폭발 · 큰 폭발 (크기에 따라)
            PhantomFx.burst(level, L, at, size, PhantomFx.who(o));
            return;
        }
        two(level, "jburst2", BURST, at, life, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), outer(j), inner(j));
        // 0.47.0 더 화려하게: 크게 번지는 옅은 빛 한 겹 · (큰 터짐은) 불티
        double a = o.num("alpha", 1);
        two(level, "jburst2", BURST, at, life * 1.15, o.with("size", size * 1.4, "spin", Kit.rand() * 360, "alpha", a * 0.32, "coreAlpha", a * 0.22, "fade", 0.4), outer(j),
                inner(j));
        if (size >= 0.6 && o.num("view", 0) == 0) mmorpg.fabric.skill.SkillFx.sparks(level, at, inner(j), (int) Math.min(10, 3 + size * 3), 3 + size * 1.5);
    }

    /** 같은 것 — 색을 정함 */
    static void burst(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        two(level, "jburst2", BURST, at, life, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), glow, core);
        double a = o.num("alpha", 1);
        two(level, "jburst2", BURST, at, life * 1.15, o.with("size", size * 1.4, "spin", Kit.rand() * 360, "alpha", a * 0.32, "coreAlpha", a * 0.22, "fade", 0.4), glow,
                core);
    }

    /** 몸에서 솟는 빛 (rfx_jaura — 세워 카메라 쪽으로 돎): 높이 약 height 칸, life 초 동안 이어 돌림. 시전자 1인칭에서는 숨김 */
    static void aura(ServerPlayer sp, Jobs.Job j, double height, double life, double alpha) {
        aura(sp, outer(j), inner(j), height, life, alpha);
    }

    /** 같은 것 — 색을 정함 (2026-11-27 공용 스킬 라이트닝 스프린트의 번개 기운) */
    static void aura(ServerPlayer sp, double[] glow, double[] core, double height, double life, double alpha) {
        // 그림 칸 128 × 256: 반 너비 = 0.3 × 높이 (몸 뒤에 다 가려지지 않게 넓게), 반 높이 = 0.6 × 높이 — 아래 끝이 발밑 조금 아래
        Vec3 c = V.up(sp.position(), height * 0.6 - 0.15);
        Opt o = hide1p(sp).with("size", height * 0.3, "loop", 1.0, "alpha", alpha, "coreAlpha", alpha * 0.8, "vel", RuneKit.bodyVel(sp), "fade", 0.3);
        double fps = AURA / 0.45; // 한 바퀴 0.45초
        Opt base = o.with("life", life, "frames", (double) AURA, "fps", fps);
        if (PhantomFx.painted(sp.level(), "jaura2", 0, c, base, glow)) return; // 2026-11-16 칠한 직업: 솟는 별빛 · 녹색 혼불 띠
        RuneKit.rfx(sp.level(), "jaura2", c, base.with("color", glow, "cell", 0.0));
        RuneKit.rfx(sp.level(), "jaura2", c, base.with("color", core, "cell", (double) AURA, "alpha", alpha * 0.8));
    }

    // ------------------------------------------------------------ 0.28.0 전사 · 매지션 · 궁수 그림

    /** 칸 범위 하나 (빛 칸 start ~ · 심지 칸 total + start ~, count 장 — 책 · 활 · 과녁처럼 장면 일부만): fps (0 = 수명에 맞춤) · loop */
    static void cells(ServerLevel level, String name, int total, int start, int count, Vec3 at, double life, double fps, boolean loop, Opt o, double[] glow,
            double[] core) {
        double f = fps > 0 ? fps : count / Math.max(0.05, life);
        Opt b = o.with("life", life, "frames", (double) count, "fps", f, "fade", o.num("fade", 0.2), "loop", loop ? 1.0 : null, "phase",
                loop ? (o.has("phase") ? o.num("phase", 0) : Kit.rand() * count) : null);
        if (PhantomFx.painted(level, name, start, at, b, glow)) return; // 2026-11-16 칠한 직업 (two 와 같음)
        // 0.29.0 solo (주인마다 하나만 — owner 가 있어야 함): 빛 · 심지가 서로를 지우지 않게 번호를 나눔
        double solo = o.num("solo", 0);
        RuneKit.rfx(level, name, at, b.with("color", glow, "cell", (double) start, "solo", solo > 0 ? solo * 2 : null));
        RuneKit.rfx(level, name, at, b.with("color", core, "cell", (double) (total + start), "alpha", o.num("coreAlpha", o.num("alpha", 1)), "solo",
                solo > 0 ? solo * 2 + 1 : null));
    }

    /**
     * 2026-11-15 이 직업의 그림 묶음 (PhantomFx.elem) 에 그림 art 가 있으면 예전 rfx (cells 와 같은 값 — fps 0 = 수명에 맞춤 · loop) 와 같은 자리 · 크기 · 방향 ·
     * 움직임으로 그 칠한 그림을 그림 (true) — 없으면 false (예전 길). k = 조각 (2 = 2 × 2) · facing = PhantomFx.BILL · FACE_DIR · VERT · sy = 세로 몫
     */
    static boolean art(ServerLevel level, Jobs.Job j, String art, int k, int first, int count, Vec3 at, double life, double fps, boolean loop, Opt o, int facing,
            double sy) {
        PhantomFx.Lib L = PhantomFx.holder(PhantomFx.elem(j), art); // 2026-11-16 없으면 가까운 묶음 (트릭스터 → 그림자)
        if (L == null) return false;
        double f = fps > 0 ? fps : count / Math.max(0.05, life);
        Opt b = o.with("life", life, "frames", (double) count, "fps", f, "fade", o.num("fade", 0.2), "loop", loop ? 1.0 : null, "phase",
                loop ? (o.has("phase") ? o.num("phase", 0) : Kit.rand() * count) : null);
        PhantomFx.rfx(level, L.n(art), k, first, at, b, facing, sy);
        return true;
    }

    /** 이어 돌리는 그림 (회전 칼날 · 회오리 · 구체 · 책장 …): 장 frames 개를 fps 로 되풀이 */
    static void loop(ServerLevel level, String name, int frames, Vec3 at, double life, double fps, Opt o, double[] glow, double[] core) {
        cells(level, name, frames, 0, frames, at, life, fps, true, o, glow, core);
    }

    /**
     * 2026-11-16 위르드식 불티 (남은 직업): 직업 묶음이 있으면 칠한 불씨 (도트) + 바닐라 겹, 없으면 예전 색 먼지 불티 (SkillFx.sparks — rpg:arrow_spark 는 모드 없는
     * 클라이언트에서 색 먼지라 둘레 빛을 받아 해질녘 검은 점 — 위르드식은 먼지를 피 묶음만). n 개 · speed (칸/초 — 예전 값: 날아가는 거리 ≈ speed × 0.3)
     */
    static void sparks(ServerLevel level, Vec3 at, Jobs.Job j, int n, double speed) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L == null) {
            mmorpg.fabric.skill.SkillFx.sparks(level, at, inner(j), n, speed);
            return;
        }
        PhantomFx.embers(level, L, at, Math.max(1, (int) Math.round(n * 0.75)), Math.max(0.4, speed * 0.3), 0.32, 14);
    }

    /**
     * 2026-11-16 위르드식 퍼지는 땅 고리 (예전 SkillFx.shock — rpg:shock_ring 칠한 예전 그림 대신 묶음의 속이 빈 충격파 + 바닐라 겹 — 묶음이 없으면 예전 길): 반지름
     * radius 칸까지 · life 초 (예전 값 — 묶음 충격파는 그림의 장 수로)
     */
    static void shockRing(ServerLevel level, Vec3 at, Jobs.Job j, double radius, double life) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L == null) {
            mmorpg.fabric.skill.SkillFx.shock(level, at, outer(j), radius, life);
            return;
        }
        PhantomFx.shock(level, L, V.up(at, -0.06), radius * 2.0, life >= 0.5 ? 2 : 1);
    }

    /** 2026-11-16 위르드식 흙먼지 (예전 누런 회색 먼지 불티 SkillFx.sparks(DUST) 대신 묶음의 칠한 흙먼지 한 장 + 바닐라 땅 겹 — 묶음이 없으면 예전 길) */
    static void dirt(ServerLevel level, Vec3 ground, Jobs.Job j, int n, double speed, double[] dustColor) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L == null) {
            mmorpg.fabric.skill.SkillFx.sparks(level, V.up(ground, 0.2), dustColor, n, speed);
            return;
        }
        PhantomFx.dust(level, L, ground, Math.min(2.6, 0.9 + n * 0.12));
    }

    /** 땅에 눕는 내려찍기 (rfx_jsmash): 충격 고리 반지름 radius 칸 (그림 고리 끝 = 반 크기 × 0.92) · 금 · 튀는 돌조각 */
    static void smash(ServerLevel level, Vec3 at, double radius, Jobs.Job j, double life, Opt o) {
        if (j != null && "warrior".equals(fid(j))) {
            // 0.50.0 전사는 갈라지는 땅 · 돌조각 12장 (재설계표 "내려찍기 v2") — 2026-11-16 분노 묶음이면 같은 자리 · 크기의 칠한 갈라지는 땅 (PAINT jquake) + 원소 충격파
            quake(level, at, radius, j, life * 1.25, o);
            return;
        }
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) { // 2026-11-15 원소 공용 묶음: 충격파 · 땅 자국 · 흙먼지
            PhantomFx.smash(level, L, at, radius, PhantomFx.who(o));
            return;
        }
        two(level, "jsmash2", SMASH, at, life, o.with("dir", V.UP, "size", radius / 0.92, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), outer(j), inner(j));
        // 0.47.0 더 화려하게: 땅을 따라 퍼지는 충격파 · 튀는 불티
        mmorpg.fabric.skill.SkillFx.shock(level, at, inner(j), radius * 0.9, life * 0.8);
        mmorpg.fabric.skill.SkillFx.sparks(level, V.up(at, 0.2), outer(j), (int) Math.min(12, 4 + radius * 1.5), 3.5 + radius * 0.5);
    }

    /** 방어 깨짐 (rfx_jbreak — 카메라를 봄): 머리 위에 방패가 갈라짐 */
    static void breakMark(LivingEntity e, Jobs.Job j, double size, double life, double alpha) {
        if (!(e.level() instanceof ServerLevel level)) return;
        two(level, "jbreak2", BREAK, RuneKit.overHead(e, 0.55 + size * 0.4), life, Opt.of("size", size, "alpha", alpha, "vel", RuneKit.entVel(e), "fade", 0.3), outer(j),
                inner(j));
    }

    /** 땅 (또는 허리 높이) 에 눕는 회전 칼날 (rfx_jwhirl — 이어 돌림): 칼날 반지름 radius 칸 (= 반 크기 × 0.8) */
    static void whirl(ServerLevel level, Vec3 center, double radius, Jobs.Job j, double life, Opt o) {
        loop(level, "jwhirl2", WHIRL, center, life, o.num("fps", 30), o.with("dir", V.UP, "size", radius / 0.8), outer(j), inner(j));
    }

    /** 몸에서 솟는 회오리 (rfx_jtwister — 세워 카메라 쪽으로 돎, 이어 돌림): 높이 약 height 칸 — 시전자 1인칭에서는 숨김 */
    static void twister(ServerPlayer sp, Jobs.Job j, double height, double life, double alpha) {
        Vec3 c = V.up(sp.position(), height * 0.6 - 0.2);
        loop(sp.level(), "jtwister2", TWISTER, c, life, 22, hide1p(sp).with("size", height * 0.34, "alpha", alpha, "coreAlpha", alpha * 0.85, "vel", RuneKit.bodyVel(sp),
                "fade", 0.3), outer(j), inner(j));
    }

    /** 불꽃 꼬리 (rfx_jcomet — 머리가 앞): 머리 head 가 dir 쪽 (단위) 으로 speed 칸/초. 길이 = size × 2 */
    static void comet(ServerLevel level, Vec3 head, Vec3 dir, double size, double speed, double life, Jobs.Job j, Opt o) {
        Vec3 c = V.add(head, dir, -size * 0.64);
        loop(level, "jcomet2", COMET, c, life, 16, o.with("dir", dir, "size", size, "speed", speed), outer(j), inner(j));
    }

    /** 같은 것 — 색을 정함 (금서의 불 · 얼음 주문) */
    static void comet(ServerLevel level, Vec3 head, Vec3 dir, double size, double speed, double life, double[] glow, double[] core, Opt o) {
        Vec3 c = V.add(head, dir, -size * 0.64);
        loop(level, "jcomet2", COMET, c, life, 16, o.with("dir", dir, "size", size, "speed", speed), glow, core);
    }

    /** 날아가는 그림 (머리가 앞 — 마탄 · 빛의 화살): 머리가 from 근처에서 나와 to 에 닿음. headAt = 머리 자리 (그림 길이의 비율 — 가운데 기준 −1 ~ 1). 닿는 틱 */
    private static int fly(ServerLevel level, String name, int frames, Vec3 from, Vec3 to, double speed, double size, double headAt, Opt o, double[] glow,
            double[] core) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.1) return 0;
        Vec3 u = V.scale(d, 1 / len);
        double life = Math.max(0.05, len / speed);
        // 처음: 꼬리 끝이 from (머리는 from + 길이) — 1인칭 화면 뒤에서 튀어나오지 않게, 길이보다 짧은 거리면 그만큼만
        double lead = Math.min(size * (1 + headAt), len * 0.6);
        Vec3 c0 = V.add(from, u, lead - size * headAt);
        double travel = Math.max(0, len - lead);
        loop(level, name, frames, c0, life, 14, o.with("dir", u, "size", size, "speed", travel / life, "fade", o.num("fade", 0.1)), glow, core);
        return Math.max(1, (int) Math.round(life * 20));
    }

    /**
     * 2026-11-14 3D 화살 · 창과 함께 나는 2D 그림 (궁수 계열 — 3D 화살에 두르는 빛): 처음 머리가 head0 (꼬리는 그 뒤로 그림 길이만큼), 머리가 headSpeed 칸/초로 to 에
     * 닿음 — 닿는 틱. headAt = 머리 자리 (그림 길이의 비율 — 가운데 기준 −1 ~ 1)
     */
    static int flyHead(ServerLevel level, String name, int frames, double headAt, Vec3 head0, Vec3 to, double headSpeed, double size, Opt o, double[] glow,
            double[] core) {
        Vec3 d = V.sub(to, head0);
        double rem = V.len(d);
        if (rem < 0.05) return 0;
        Vec3 u = V.scale(d, 1 / rem);
        double life = Math.max(0.05, rem / Math.max(0.1, headSpeed));
        loop(level, name, frames, V.add(head0, u, -size * headAt), life, 14, o.with("dir", u, "size", size, "speed", rem / life, "fade", o.num("fade", 0.1)), glow, core);
        return Math.max(1, (int) Math.round(life * 20));
    }

    /** 마탄 (rfx_jbolt) 이 from → to: 닿는 틱 */
    static int bolt(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double speed, double size, Opt o) {
        int t = bolt(level, from, to, outer(j), inner(j), speed, size, o);
        WyrdKit.trail(level, PhantomFx.lib(j), from, to, t, size, PhantomFx.who(o)); // 2026-11-16 위르드식 바닐라 꼬리
        return t;
    }

    /**
     * 0.31.0 색을 정한 마탄 (스킬 강화 — 재료마다 그 색의 빛이 모임): from → to, 닿는 틱. 0.50.0 v2 별 마탄 (rfx_jbolt2 — 도는 네 뿔 별 머리 · 가늘어지는
     * 꼬리 · 반짝임, 머리 = 길이의 0.58): v1 과 같은 길이 (× 1.09)
     */
    static int bolt(ServerLevel level, Vec3 from, Vec3 to, double[] glow, double[] core, double speed, double size, Opt o) {
        return fly(level, "jbolt2", BOLT2, from, to, speed, size * 1.09, 0.58, o, glow, core);
    }

    /** 빛의 화살 (0.50.0 v2 바람 화살 rfx_jarrow2 — 잎 촉 · 살대 · 깃 셋 · 살대를 감아 도는 바람 띠 둘) 이 from → to: 닿는 틱 */
    static int arrow(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double speed, double size, Opt o) {
        int t = fly(level, "jarrow2", ARROW2, from, to, speed, size, 0.97, o, outer(j), inner(j));
        WyrdKit.trail(level, PhantomFx.lib(j), from, to, t, size, PhantomFx.who(o)); // 2026-11-16 위르드식 바닐라 꼬리
        return t;
    }

    /** 같은 것 — 색을 정함 (2026-11-14 궁수 계열 — 3D 화살에 두르는 2D 빛) */
    static int arrow(ServerLevel level, Vec3 from, Vec3 to, double speed, double size, Opt o, double[] glow, double[] core) {
        return fly(level, "jarrow2", ARROW2, from, to, speed, size, 0.97, o, glow, core);
    }

    /** 멈춰 있는 빛의 화살 (잔상 — 촉이 tip, 방향 dir) */
    static void arrowAt(ServerLevel level, Vec3 tip, Vec3 dir, double size, double life, Jobs.Job j, Opt o) {
        loop(level, "jarrow2", ARROW2, V.add(tip, dir, -size * 0.97), life, 10, o.with("dir", dir, "size", size), outer(j), inner(j));
    }

    /** 깨지는 거울 (rfx_jshatter — 카메라를 봄): 금이 퍼지고 조각이 흩어짐 (반지름 약 size 칸) */
    static void shatter(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        two(level, "jshatter2", SHATTER, at, life, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), outer(j), inner(j));
    }

    /**
     * 마력 구체 → 0.50.0 v2 떠도는 별 (rfx_jstar — 구 안의 빛나는 별 · 서로 다른 빠르기로 도는 기운 고리 둘 · 도는 반짝임, 카메라를 봄, 이어 돌림): 구 반지름
     * radius 칸 (v1 rfx_jorb 의 반 크기 × 0.6 과 같은 전체 크기 — × 1.17)
     */
    static void orb(ServerLevel level, Vec3 at, double radius, Jobs.Job j, double life, Opt o) {
        loop(level, "jstar", STAR, at, life, 12, o.with("size", radius / 0.6 * 1.17), outer(j), inner(j));
    }

    /**
     * 굵은 광선 (rfx_jbeam — 방향으로 누움): from → to 를 길이 seg 칸 조각으로 (그림은 길이에 따라 굵기가 늘어서 — 조각마다 굵기 = 조각 길이 × 0.25),
     * 조각끼리 조금 겹침
     */
    static void beam(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double seg, double life, Opt o) {
        beam(level, from, to, outer(j), inner(j), seg, life, o);
        WyrdKit.beam(level, PhantomFx.lib(j), from, to, PhantomFx.who(o)); // 2026-11-16 위르드식 바닐라 겹
    }

    /** 같은 것 — 색을 정함 (0.51.0 프리즘 레이의 다섯 갈래) */
    static void beam(ServerLevel level, Vec3 from, Vec3 to, double[] glow, double[] core, double seg, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.3) return;
        Vec3 u = V.scale(d, 1 / len);
        int n = Math.max(1, (int) Math.ceil(len / (seg * 0.82)));
        double step = len / n;
        for (int i = 0; i < n; i++) {
            Vec3 c = V.add(from, u, step * (i + 0.5));
            two(level, "jbeam2", BEAM, c, life, o.with("dir", u, "size", Math.max(step * 0.62, seg / 2)), glow, core);
        }
    }

    /** 날리는 책장 (rfx_jpage — 이어 돌림) */
    static void page(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        loop(level, "jpage2", PAGE, at, life, 10, o.with("size", size), glow, core);
    }

    /**
     * 빛의 활 (0.50.0 v2 리커브 활 rfx_jbow2 — 시위를 당기며 빛이 모임 0 ~ 5 · 놓음 6 ~ 7, 옆에서 본 활을 눕혀 (spin −90 — 화살이 화면 위 = 앞, 궁극기의 활 판과 같은
     * 모습)): cell · count 는 v1 (0 ~ 3 = 당긴 정도, 4 ~ 5 = 놓음) 의 칸 — v2 칸으로 옮김. 활 길이 약 size × 1.72 칸
     */
    static void bow(ServerLevel level, Vec3 at, double size, Jobs.Job j, int cell, int count, double life, Opt o) {
        int c0 = Math.max(0, Math.min(BOW - 1, cell));
        int c1 = Math.max(c0, Math.min(BOW - 1, cell + Math.max(1, count) - 1));
        int a = bow2(c0);
        int b = bow2(c1);
        cells(level, "jbow2", BOW2, a, b - a + 1, at, life, 0, false, o.with("size", size, "spin", o.num("spin", -90)), outer(j), inner(j));
    }

    /** v1 활 칸 → v2 칸 (당김 0 ~ 3 → 0 ~ 5 · 놓음 4 ~ 5 → 6 ~ 7) */
    private static int bow2(int c) {
        return c <= 3 ? (int) Math.round(c * 5 / 3.0) : 6 + Math.min(1, c - 4);
    }

    /** 과녁 (rfx_jtarget — 면이 normal 쪽): 바깥 고리 반지름 radius 칸 (= 반 크기 × 0.84). stage 0 = 조여 들어옴 (0 ~ 3) · 1 = 맞춰진 채 깜빡임 (3 ~ 5 이어 돌림) */
    static void target(ServerLevel level, Vec3 at, double radius, Jobs.Job j, Vec3 normal, int stage, double life, Opt o) {
        target(level, at, radius, outer(j), inner(j), normal, stage, life, o);
    }

    /** 같은 것 — 색을 정함 */
    static void target(ServerLevel level, Vec3 at, double radius, double[] glow, double[] core, Vec3 normal, int stage, double life, Opt o) {
        Opt b = o.with("dir", normal, "size", radius / 0.84);
        if (stage == 0) cells(level, "jtarget2", TARGET, 0, 4, at, life, 0, false, b, glow, core);
        else cells(level, "jtarget2", TARGET, 3, 3, at, life, 8, true, b, glow, core);
    }

    /** 땅에 눕는 바람 고리 (rfx_jwind): 바깥 반지름 약 radius 칸 */
    static void wind(ServerLevel level, Vec3 at, double radius, Jobs.Job j, double life, Opt o) {
        two(level, "jwind2", WIND, at, life, o.with("dir", V.UP, "size", radius, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), outer(j), inner(j));
    }

    // ------------------------------------------------------------ 0.29.0 암살자 · 창술사 · 사신 그림

    /** 꽃 (rfx_jpetal 0 ~ 3 — 카메라를 봄, 이어 돌림): 다섯 꽃잎 (표식 · 낙화). 꽃 지름 약 size × 1.6 칸 */
    static void blossom(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        Opt b = o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360);
        if (art(level, j, "blossom", 1, 0, 4, at, life, 8, true, b, PhantomFx.BILL, 1)) return; // 2026-11-15 그림자 묶음: 칠한 표식 꽃
        cells(level, "jpetal2", PETAL, 0, 4, at, life, 8, true, b, outer(j), inner(j));
    }

    /** 꽃잎 하나 (rfx_jpetal 4 ~ 7 — 카메라를 봄, 팔랑임): dir (단위) 쪽으로 speed 칸/초 */
    static void petal(ServerLevel level, Vec3 at, Vec3 dir, double speed, double size, Jobs.Job j, double life, Opt o) {
        Opt b = o.with("dir", dir, "speed", speed, "size", size, "spin", Kit.rand() * 360, "spinRate", (Kit.rand() - 0.5) * 500);
        if (art(level, j, "petal", 1, 0, 4, at, life, 10, true, b, PhantomFx.BILL, 1)) return; // 2026-11-15 그림자 묶음: 칠한 꽃잎 (팔랑임 넷)
        cells(level, "jpetal2", PETAL, 4, 4, at, life, 10, true, b, outer(j), inner(j));
    }

    /** 꽃잎 흩날림: at 에서 n 장이 사방 (조금 위쪽) 으로 */
    static void petals(ServerLevel level, Vec3 at, int n, double speed, double size, Jobs.Job j, double life, Opt o) {
        for (int i = 0; i < n; i++) {
            double a = Kit.rand() * Math.PI * 2;
            Vec3 d = V.unit(new Vec3(Math.cos(a), 0.15 + Kit.rand() * 0.75, Math.sin(a)));
            petal(level, at, d, speed * (0.5 + Kit.rand() * 0.7), size * (0.8 + Kit.rand() * 0.4), j, life * (0.8 + Kit.rand() * 0.4), o);
        }
    }

    /** 도는 비수 (rfx_jdagger2 — 카메라를 봄, 화면에서 팽이처럼 돎): from → to 를 ticks 틱에. 비수 길이 약 size × 1.6 칸 */
    static void dagger(ServerLevel level, Vec3 from, Vec3 to, int ticks, double size, Jobs.Job j, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        double life = Math.max(0.05, ticks / 20.0);
        // 0.50.0 v2 휜 단검 (rfx_jdagger2 — 여덟 장이 한 바퀴 · 가는 원 꼬리): 장이 돌림 (24장/초 = 초당 세 바퀴 — 그림을 더 돌리지 않음)
        Opt b = o.with("dir", len > 1e-3 ? V.scale(d, 1 / len) : V.UP, "speed", len / life, "size", size * 1.1, "spin", Kit.rand() * 360, "spinRate", o.num(
                "spinRate", 0), "fade", o.num("fade", 0.1));
        if (art(level, j, "dagger", 1, 0, 8, from, life, o.num("fps", 24), true, b, PhantomFx.BILL, 1)) return; // 2026-11-15 그림자 묶음: 칠한 도는 비수
        loop(level, "jdagger2", DAGGER2, from, life, o.num("fps", 24), b, outer(j), inner(j));
    }

    /** 그림자 연기 (rfx_jsmoke — 카메라를 봄): 뭉게뭉게 퍼지며 사라짐 (반지름 약 size 칸). 색 = 짙은 빛 · 그보다 옅은 빛 (어두운 연기는 섞는 그림이라 어둡게 보임) */
    static void smoke(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        two(level, "jsmoke2", SMOKE, at, life, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360, "fade", o.num("fade", 0.45)), glow, core);
    }

    /** 직업의 짙은 연기 (어두운 둘째 빛 · 그 반쯤) */
    static void smoke(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        // 2026-11-15 그림자 묶음: 칠한 그림자 연기 (예전 rfx_jsmoke2 와 같은 자리 · 크기 · 옅어짐)
        if (art(level, j, "smoke", 1, 0, SMOKE, at, life, 0, false, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360, "fade", o.num(
                "fade", 0.45)), PhantomFx.BILL, 1)) return;
        double[] c = JobKit.core(j);
        smoke(level, at, size, new double[] {c[0] * 0.45, c[1] * 0.45, c[2] * 0.45}, c, life, o);
    }

    /** 엇갈린 두 베기 (rfx_jcross — 카메라를 봄): X 자로 그어졌다 사라짐 (반 크기 size) */
    static void cross(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        Opt b = o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360);
        if (art(level, j, "cross", 1, 0, CROSS, at, life, 0, false, b, PhantomFx.BILL, 1)) return; // 2026-11-15 그림자 묶음: 칠한 엇갈린 두 베기
        // 2026-11-16 X 자국 그림이 없는 묶음 (룬 · 원소 …) 은 그 묶음의 X 베기 (2 × 2 xslash — CI 43887309301 아케인 블레이드 예전 rfx_jcross2)
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null && PhantomFx.has(L, "xslash_00")) {
            PhantomFx.xslash(level, L, at, size * 2, b.num("spin", 0));
            return;
        }
        two(level, "jcross2", CROSS, at, life, b, outer(j), inner(j));
    }

    /** 같은 것 — 색을 정함 (2026-11-07 트릭스터 거울 속 나의 X 자국 — 청록 환영빛) */
    static void cross(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        two(level, "jcross2", CROSS, at, life, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), glow, core);
    }

    /** 찌르기 번쩍 (rfx_jstab — 카메라를 봄): 길쭉한 창끝 빛 · 가로 충격 줄 · 퍼지는 고리 (반 크기 size) */
    static void stab(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        Opt b = o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : (Kit.rand() - 0.5) * 50);
        if (art(level, j, "stab", 1, 0, STAB, at, life, 0, false, b, PhantomFx.BILL, 1)) return; // 2026-11-15 그림자 묶음: 칠한 찌르기 번쩍
        two(level, "jstab2", STAB, at, life, b, outer(j), inner(j));
    }

    /** 도는 창 (rfx_jspin — 면이 normal 쪽, 이어 돌림): 양끝 창날이 도는 원판 — 날 끝 반지름 radius 칸 (= 반 크기 × 0.86) */
    static void spin(ServerLevel level, Vec3 center, double radius, Jobs.Job j, Vec3 normal, double life, Opt o) {
        loop(level, "jspin2", SPIN, center, life, o.num("fps", 28), o.with("dir", normal, "size", radius / 0.86), outer(j), inner(j));
    }

    /** 빛의 창 (rfx_jspear — 방향으로 누움, 오른쪽이 창끝): 창끝 tip 이 dir (단위) 쪽으로 speed 칸/초 (0 = 멈춤). 길이 = size × 2 */
    static void spear(ServerLevel level, Vec3 tip, Vec3 dir, double size, double speed, double life, Jobs.Job j, Opt o) {
        // 0.50.0 v2 긴 창 (rfx_jspear2 — 잎 창날 · 작은 가름쇠 · 감은 손잡이 · 흐르는 빛, 창끝 = 길이의 0.98)
        loop(level, "jspear2", SPEAR2, V.add(tip, dir, -size * 0.98), life, 14, o.with("dir", dir, "size", size, "speed", speed), outer(j), inner(j));
    }

    /** 날아가는 빛의 창 from → to (창끝이 to 에 닿음): 닿는 틱 */
    static int spearFly(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double speed, double size, Opt o) {
        return fly(level, "jspear2", SPEAR2, from, to, speed, size, 0.98, o, outer(j), inner(j));
    }

    /** 혼불 (rfx_jsoul — 카메라를 봄, 이어 돌림): 흔들리는 혼의 불꽃 (높이 약 size × 2 칸) */
    static void soul(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        soul(level, at, size, outer(j), inner(j), life, o);
    }

    /** 같은 것 — 색을 정함 */
    static void soul(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        loop(level, "jsoul2", SOUL, at, life, 12, o.with("size", size), glow, core);
    }

    /** 날아가는 혼불 from → to (speed 칸/초): 닿는 틱 */
    static int soulFly(ServerLevel level, Vec3 from, Vec3 to, double speed, double size, Jobs.Job j, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.1) return 0;
        double life = Math.max(0.05, len / speed);
        soul(level, from, size, j, life, o.with("dir", V.scale(d, 1 / len), "speed", len / life, "fade", 0.15));
        return Math.max(1, (int) Math.round(life * 20));
    }

    /** 사신 그림자 (rfx_jreaper — 세워 카메라 쪽으로 돎): stage 0 = 서서 흔들림 (0 ~ 3 이어 돌림) · 1 = 낫을 휘두름 (4 ~ 7). 높이 약 size × 2.67 칸 (at = 가운데) */
    static void reaper(ServerLevel level, Vec3 at, double size, Jobs.Job j, int stage, double life, Opt o) {
        if (stage == 0) cells(level, "jreaper2", REAPER, 0, 4, at, life, 6, true, o.with("size", size), outer(j), inner(j));
        else cells(level, "jreaper2", REAPER, 4, 4, at, life, 0, false, o.with("size", size), outer(j), inner(j));
    }

    /** 명계의 문 (rfx_jgate — 세워 카메라 쪽으로 돎): stage 0 = 솟음 (0 ~ 2) · 1 = 열린 채 소용돌이 (3 ~ 5 이어 돌림) · 2 = 닫힘 (6 ~ 7). 높이 약 size × 2 칸 (at = 가운데) */
    static void gate(ServerLevel level, Vec3 at, double size, Jobs.Job j, int stage, double life, Opt o) {
        Opt b = o.with("size", size);
        switch (stage) {
            case 0 -> cells(level, "jgate2", GATE, 0, 3, at, life, 0, false, b, outer(j), inner(j));
            case 1 -> cells(level, "jgate2", GATE, 3, 3, at, life, 8, true, b, outer(j), inner(j));
            default -> cells(level, "jgate2", GATE, 6, 2, at, life, 0, false, b, outer(j), inner(j));
        }
    }

    /** 망자의 손 (rfx_jhand — 세워 카메라 쪽으로 돎): 땅 ground 에서 솟아 움켜쥠 (높이 약 size × 4 칸 — 그림 아래 끝이 땅) */
    static void hand(ServerLevel level, Vec3 ground, double size, Jobs.Job j, double life, Opt o) {
        two(level, "jhand2", HAND, V.up(ground, size * 2), life, o.with("size", size), outer(j), inner(j));
    }

    // ------------------------------------------------------------ 0.30.0 성기사 · 사제 · 수호기사 그림

    /**
     * 내리치는 벼락 (rfx_jthunder — 세워 카메라 쪽으로 돎, 그림 128 × 512): 아래 끝이 ground · 높이 height 칸 (반 너비 = 높이 / 8). 위에서 내려와 번쩍 →
     * 가지가 갈라져 깜빡이며 사라짐
     */
    static void thunder(ServerLevel level, Vec3 ground, double height, Jobs.Job j, double life, Opt o) {
        two(level, "jthunder2", THUNDER, V.up(ground, height / 2), life, o.with("size", height / 8), outer(j), inner(j));
    }

    /** 같은 것 — 색을 정함 */
    static void thunder(ServerLevel level, Vec3 ground, double height, double[] glow, double[] core, double life, Opt o) {
        two(level, "jthunder2", THUNDER, V.up(ground, height / 2), life, o.with("size", height / 8), glow, core);
    }

    /** 땅에 눕는 번개 고리 (rfx_jvolt — 면이 위): 고리 반지름 radius 칸 (= 반 크기 × 0.8) — 나타나 지직거리다 사라짐 (안쪽 무늬 없음) */
    static void volt(ServerLevel level, Vec3 center, double radius, Jobs.Job j, double life, Opt o) {
        volt(level, center, radius, outer(j), inner(j), life, o);
    }

    /** 같은 것 — 색을 정함 */
    static void volt(ServerLevel level, Vec3 center, double radius, double[] glow, double[] core, double life, Opt o) {
        two(level, "jvolt2", VOLT, center, life, o.with("dir", V.UP, "size", radius / 0.8, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), glow, core);
    }

    /** 번개 대망치 (rfx_jmaul2 — 세워 카메라 쪽으로 돎, 이어 돌림 · 머리가 아래): 가운데 at · 높이 약 size × 2.67 칸 */
    static void maul(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        // 0.50.0 v2 대망치 (rfx_jmaul2 — 머리를 기어 다니는 번개 · 빛나는 룬 띠, 그림 256 × 384): v1 과 같은 높이 (× 0.88)
        loop(level, "jmaul2", MAUL2, at, life, 12, o.with("size", size * 0.88), outer(j), inner(j));
    }

    /**
     * 빛의 날개 (rfx_jwing — 세워 면이 앞뒤로, 이어 돌림 · 천천히 날갯짓, 그림 256 × 192): 가운데 at (등 뒤) · 너비 약 size × 2 칸. 사각형은 앞면만 그려지므로
     * (뒷면은 걸러짐 — 0.30.0 사진첩: 면이 보는 쪽 facing 이면 뒤 3인칭에서 날개가 안 보였음) 뒤를 보는 장 (뒤 3인칭 · 뒤의 사람) 과 앞을 보는 장 (앞의 사람) 둘.
     * solo 가 있으면 앞 장은 solo + 16
     */
    static void wing(ServerLevel level, Vec3 at, Vec3 facing, double size, Jobs.Job j, double life, Opt o) {
        loop(level, "jwing2", WING, at, life, 5, o.with("dir", V.scale(facing, -1), "size", size), outer(j), inner(j));
        double solo = o.num("solo", 0);
        loop(level, "jwing2", WING, at, life, 5, o.with("dir", facing, "size", size, "solo", solo > 0 ? solo + 16 : null), outer(j), inner(j));
    }

    /** 기절 별 (rfx_jstun — 카메라를 봄, 이어 돌림): 머리 위를 도는 별 다섯 (너비 약 몸 + 0.8칸) — ticks 동안 */
    static void stunStars(LivingEntity e, Jobs.Job j, int ticks) {
        if (!(e.level() instanceof ServerLevel level) || ticks <= 0) return;
        double size = 0.45 + Kit.bodyPad(e) * 0.4;
        // 2026-11-16 위르드식: 처음부터 도트로 그린 기절 별 (tools/jobvfx/icons.py — 같은 틀 · 8칸 되풀이 · 가로 2 : 세로 1)
        if (mmorpg.fabric.vfx.Vfx.hasSheet("el_icon_stun")) {
            int n = mmorpg.fabric.vfx.Vfx.sheet("el_icon_stun").frames();
            PhantomFx.rfx(level, "el_icon_stun", 1, 0, RuneKit.overHead(e, 0.32), Opt.of("size", size, "life", ticks / 20.0, "vel", RuneKit.entVel(e), "fade", 0.12,
                    "frames", (double) n, "fps", 14.0, "loop", 1.0, "phase", Kit.rand() * n), PhantomFx.BILL, 0.5);
            return;
        }
        loop(level, "jstun2", STUN, RuneKit.overHead(e, 0.32), ticks / 20.0, 14, Opt.of("size", size, "vel", RuneKit.entVel(e), "fade", 0.12, "alpha", 0.95),
                new double[] {1, 0.86, 0.3}, new double[] {1, 1, 0.82});
    }

    /** 심판 표시 (rfx_jjudge — 카메라를 봄, 깜빡임): 작은 번개 문장 (반 크기 size) */
    static void judgePip(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        loop(level, "jjudge2", JUDGE, at, life, 10, o.with("size", size), outer(j), inner(j));
    }

    /** 회복 십자 (rfx_jheal — 카메라를 봄): 십자 빛이 피어나 조금 떠오르며 사라짐 (반 크기 size) */
    static void healCross(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        two(level, "jheal2", HEAL, at, life, o.with("size", size), outer(j), inner(j));
    }

    /** 같은 것 — 색을 정함 (성기사의 성역 · 맹세 회복은 금빛) */
    static void healCross(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        two(level, "jheal2", HEAL, at, life, o.with("size", size), glow, core);
    }

    /** 음표 (rfx_jnote — 카메라를 봄, kind 0 ~ 3 중 한 장): o 의 dir · speed 로 떠감 (높이 약 size × 2) */
    static void note(ServerLevel level, Vec3 at, int kind, double size, Jobs.Job j, double life, Opt o) {
        cells(level, "jnote2", NOTE, Math.floorMod(kind, NOTE), 1, at, life, 1, false, o.with("size", size), outer(j), inner(j));
    }

    /** 성흔 (rfx_jstigma — 카메라를 봄, 이어 돌림): 빛나는 십자가와 빛살 (반 크기 size) */
    static void stigma(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        loop(level, "jstigma2", STIGMA, at, life, 8, o.with("size", size), outer(j), inner(j));
    }

    /** 큰 종 (0.50.0 v2 장식 종 rfx_jbell2 — 세워 카메라 쪽으로 돎): 왼쪽 → 가운데 → 오른쪽 → 가운데로 흔들리며 울림 (아래로 퍼지는 소리 고리) · 가운데 at · 높이 약 size × 2 칸 */
    static void bell(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        two(level, "jbell2", BELL2, at, life, o.with("size", size * 0.91), glow, core);
    }

    /** 가만히 매달린 종 (rfx_jbell2 의 가운데 장 — 내려오는 동안) */
    static void bellStill(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        cells(level, "jbell2", BELL2, BELL_STILL, 1, at, life, 1, false, o.with("size", size * 0.91), glow, core);
    }

    /** rfx_jbell2 에서 종이 똑바로 선 장 */
    static final int BELL_STILL = 2;

    /** 빛의 사슬 (rfx_jchain — 방향으로 누움, 이어 돌림 · 그림 256 × 32): from → to 를 seg 칸 조각으로 (굵기 = 조각 길이 / 8) */
    static void chain(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double seg, double life, Opt o) {
        chain(level, from, to, outer(j), inner(j), seg, 1.0, life, o);
    }

    /**
     * 같은 것 — 색 · 마디 수를 정함 (2026-11-14 헬 체인 — 사용자 "사슬이 잘 안보임"): seg 칸마다 한 장 (사슬 고리 넷 · 굵기 = 장 길이의 1/8), upTo (0 ~ 1) = from
     * 에서 그만큼만 (뻗어 나가는 사슬)
     */
    static void chain(ServerLevel level, Vec3 from, Vec3 to, double[] glow, double[] core, double seg, double upTo, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.3) return;
        Vec3 u = V.scale(d, 1 / len);
        int n = Math.max(1, (int) Math.ceil(len / seg));
        double step = len / n;
        int m = Math.max(1, (int) Math.ceil(n * Math.max(0, Math.min(1, upTo))));
        for (int i = 0; i < m; i++) {
            Vec3 c = V.add(from, u, step * (i + 0.5));
            loop(level, "jchain2", CHAIN, c, life, 10, o.with("dir", u, "size", step / 2 * 1.04), glow, core);
        }
    }

    /** 둥근 방패 (0.50.0 v2 rfx_jbuckler2 — 카메라를 봄, 앞면이 타원으로 눌렸다 펴지며 도는 여덟 장 + 화면에서 팽이처럼 돎): 반지름 약 size × 0.9 칸 */
    static void buckler(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        loop(level, "jbuckler2", BUCKLER2, at, life, 20, o.with("size", size, "spin", Kit.rand() * 360, "spinRate", o.num("spinRate", 720)), outer(j), inner(j));
    }

    /** 날아가는 방패 from → to (speed 칸/초): 닿는 틱 */
    static int bucklerFly(ServerLevel level, Vec3 from, Vec3 to, double speed, double size, Jobs.Job j, Opt o) {
        return fly(level, "jbuckler2", BUCKLER2, from, to, speed, size, 0, o.with("spin", Kit.rand() * 360, "spinRate", o.num("spinRate", 720)), outer(j), inner(j));
    }

    /**
     * 빛의 방패 (rfx_jaegis2 — 세워 카메라 쪽으로 돎, 긴 연 모양): stage 0 = 나타남 · 1 = 버팀 (이어 돌림) · 2 = 금이 가며 사라짐. 가운데 at · 높이 약 size × 2.67 칸
     */
    static void aegis(ServerLevel level, Vec3 at, double size, Jobs.Job j, int stage, double life, Opt o) {
        // 0.50.0 v2 연 모양 문장 방패 (rfx_jaegis2 — 날개 달린 별 문장, 0 ~ 2 빛 줄에서 나타남 · 3 ~ 5 버팀 (빛이 지나감)): v1 과 같은 높이 (× 1.18).
        // 사라짐 (stage 2) 은 v2 에 깨지는 장이 없어 버팀 마지막 장이 흐려지며 깨지는 거울 (rfx_jshatter) 이 겹침
        Opt b = o.with("size", size * 1.18);
        switch (stage) {
            case 0 -> cells(level, "jaegis2", AEGIS2, 0, 3, at, life, 0, false, b, outer(j), inner(j));
            case 1 -> cells(level, "jaegis2", AEGIS2, 3, 3, at, life, 6, true, b, outer(j), inner(j));
            default -> {
                cells(level, "jaegis2", AEGIS2, 5, 1, at, life, 0, false, b.with("fade", 0.9), outer(j), inner(j));
                shatter(level, at, size * 1.3, j, life, o.with("alpha", o.num("alpha", 1) * 0.85));
            }
        }
    }

    // ------------------------------------------------------------ 0.50.0 직업 고유 그림 (tools/job_fx_art_v2.py — 사용자 "직업 고유 연출")

    static final int VALWING = 6;
    static final int ECLIPSE = 8;
    static final int ROSE = 8;
    static final int FROST = 6;
    static final int RUNES = 4;
    static final int FEATHER = 8;
    static final int WALL = 4;

    /**
     * 발키리의 날개 (rfx_jvalwing — 세워 카메라 쪽으로 돎, 이어 돌림 · 천천히 날갯짓): 등 뒤 (몸에서 뒤로 0.35칸 · 위로 1.3칸) · 너비 약 size × 2 칸, ticks 동안
     * 2틱마다 다시 그림 (주인마다 하나 — solo). 몸을 매 틱 옮기는 동작 (JobMove — 몸의 속도는 0) 중에도 따라가게 지난 자리에서 잰 빠르기로 움직임 (0.50.0 영상: 솟아오르는
     * 동안 날개가 다리 아래에 남았음). 1인칭에서는 숨김 (등 뒤라 눈앞을 가리지 않게)
     */
    static void valWings(ServerPlayer sp, Jobs.Job j, double size, int ticks, double alpha) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null && PhantomFx.wings(sp, L, size, ticks, alpha)) return; // 2026-11-15 손으로 칠한 깃털 날개 (el_steel_wings — 날갯짓)
        String life = RuneKit.lifeToken(sp);
        double phase = Kit.rand() * VALWING;
        Vec3[] last = {null};
        int step = 2;
        for (int t = 0; t < Math.max(1, ticks); t += step) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 f = Kit.facingOf(sp);
                Vec3 p = sp.position();
                Vec3 vel = last[0] == null ? RuneKit.bodyVel(sp) : V.scale(V.sub(p, last[0]), 20.0 / step);
                last[0] = p;
                Vec3 at = V.up(V.add(p, f, -0.35), 1.3);
                double fade = tt + step >= ticks ? 0.6 : 0.0;
                cells(sp.level(), "jvalwing", VALWING, 0, VALWING, at, 0.2, 8, true, hide1p(sp).with("size", size * (tt == 0 ? 0.85 : 1.0), "vel", vel, "solo", 37.0,
                        "phase", phase + tt * 8 / 20.0, "alpha", alpha, "fade", fade), outer(j), inner(j));
            });
        }
    }

    /** 검은 해 (rfx_jeclipse — 카메라를 봄): 커지며 나타남 (0 ~ 3) 뒤 일렁이는 코로나가 맥동 (4 ~ 7 이어 돌림). 지름 약 size × 1.6 칸 */
    static void eclipse(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null && PhantomFx.has(L, "eclipse_")) {
            // 2026-11-15 그림자 묶음: 칠한 검은 해 (2 × 2) — 예전과 같은 두 마디 (커지며 나타남 0 ~ 3 → 코로나 맥동 4 ~ 7 이어 돌림)
            double grow = Math.min(0.5, life * 0.3);
            art(level, j, "eclipse", 2, 0, 4, at, grow, 0, false, o.with("size", size, "fade", 0.0), PhantomFx.BILL, 1);
            RuneKit.later(Math.max(1, (int) Math.round(grow * 20) - 1), () -> art(level, j, "eclipse", 2, 4, 4, at, Math.max(0.1, life - grow), 8, true, o.with(
                    "size", size, "fade", o.num("fade", 0.25)), PhantomFx.BILL, 1));
            return;
        }
        eclipse(level, at, size, outer(j), inner(j), life, o);
    }

    /** 같은 것 — 색을 정함 (2026-11-14 그림자 사수 — 섀도 레기온의 검은 해) */
    static void eclipse(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        double grow = Math.min(0.5, life * 0.3);
        cells(level, "jeclipse", ECLIPSE, 0, 4, at, grow, 0, false, o.with("size", size, "fade", 0.0), glow, core);
        RuneKit.later(Math.max(1, (int) Math.round(grow * 20) - 1), () -> cells(level, "jeclipse", ECLIPSE, 4, 4, at, Math.max(0.1, life - grow), 8, true,
                o.with("size", size, "fade", o.num("fade", 0.25)), glow, core));
    }

    /** 검은 장미 (rfx_jrose — 카메라를 봄): 피어나 (0 ~ 4) 꽃잎이 흩어짐 (5 ~ 7). 지름 약 size × 1.5 칸 */
    static void rose(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        Opt b = o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 30 - 15, "fade", o.num("fade", 0.2));
        if (art(level, j, "rose", 1, 0, ROSE, at, life, 0, false, b, PhantomFx.BILL, 1)) return; // 2026-11-15 그림자 묶음: 칠한 검은 장미
        two(level, "jrose", ROSE, at, life, b, outer(j), inner(j));
    }

    /** 얼음 결정 표시 (rfx_jfrost — 카메라를 봄): 자라나 (빙결) 금이 가며 깨짐 — 몸 가운데 · 몸 크기에 맞춤, ticks 동안. 색 = 얼음 빛 (glow · core) */
    static void frost(LivingEntity e, double[] glow, double[] core, int ticks) {
        if (!(e.level() instanceof ServerLevel level)) return;
        double size = 0.75 + Kit.bodyPad(e) * 0.8 + e.getBbHeight() * 0.15;
        two(level, "jfrost", FROST, Kit.bodyPoint(e), Math.max(0.2, ticks / 20.0), Opt.of("size", size, "spin", Kit.rand() * 30 - 15, "fade", 0.2, "vel",
                RuneKit.entVel(e)), glow, core);
    }

    /**
     * 룬 고리 (rfx_jrunes — 방향으로 눕는 각진 글자 띠, 이어 돌림 · 차례로 깜빡임): center 둘레 반지름 radius 칸의 수평 고리를 n 조각의 띠로 (조각마다 고리를 따라
     * 누움 — 보는 사람 쪽으로 돎). turn = 고리를 돌리는 각 (도 — 조각 자리)
     */
    static void runeRing(ServerLevel level, Vec3 center, double radius, Jobs.Job j, int n, double turn, double life, Opt o) {
        int m = Math.max(3, n);
        double half = Math.PI * radius / m * 1.02;
        for (int i = 0; i < m; i++) {
            double a = Math.toRadians(turn) + i * 2 * Math.PI / m;
            Vec3 at = new Vec3(center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius);
            Vec3 tan = new Vec3(-Math.sin(a), 0, Math.cos(a));
            cells(level, "jrunes", RUNES, 0, RUNES, at, life, 8, true, o.with("dir", tan, "size", half, "phase", (double) (i % RUNES)), outer(j), inner(j));
        }
    }

    /** 떠다니는 깃털 n 개 (rfx_jfeather — 카메라를 봄, 이어 돌림 · 뒤집힘): at 둘레 spread 칸에서 천천히 내려앉음 (크기 약 size 칸) */
    static void feathers(ServerLevel level, Vec3 at, int n, double spread, double size, Jobs.Job j, double life, Opt o) {
        feathers(level, at, n, spread, size, outer(j), inner(j), life, o);
    }

    /** 같은 것 — 색을 정함 */
    static void feathers(ServerLevel level, Vec3 at, int n, double spread, double size, double[] glow, double[] core, double life, Opt o) {
        for (int i = 0; i < n; i++) {
            Vec3 p = V.add(at, new Vec3((Kit.rand() - 0.5) * 2 * spread, (Kit.rand() - 0.3) * spread, (Kit.rand() - 0.5) * 2 * spread));
            Vec3 vel = new Vec3((Kit.rand() - 0.5) * 0.6, -0.35 - Kit.rand() * 0.35, (Kit.rand() - 0.5) * 0.6);
            cells(level, "jfeather", FEATHER, 0, FEATHER, p, life * (0.8 + Kit.rand() * 0.4), 10, true, o.with("size", size * (0.8 + Kit.rand() * 0.4), "vel", vel,
                    "spin", Kit.rand() * 360, "fade", o.num("fade", 0.4)), glow, core);
        }
    }

    /** 땅에서 솟는 돌 성벽 (rfx_jwall — 세워 카메라 쪽으로 돎): 낮음 → 다 솟음 (0 ~ 3, rise 초) 뒤 그대로 (금은 빛 줄). 땅 ground 에 아래 끝 · 높이 약 size × 2 칸 */
    static void wall(ServerLevel level, Vec3 ground, double size, Jobs.Job j, double rise, double life, Opt o) {
        Vec3 at = V.up(ground, size);
        cells(level, "jwall", WALL, 0, WALL, at, Math.max(0.05, rise), 0, false, o.with("size", size, "fade", 0.0), outer(j), inner(j));
        RuneKit.later(Math.max(1, (int) Math.round(rise * 20) - 1), () -> cells(level, "jwall", WALL, WALL - 1, 1, at, Math.max(0.1, life - rise), 1, false,
                o.with("size", size, "fade", o.num("fade", 0.3)), outer(j), inner(j)));
    }

    // ------------------------------------------------------------ 0.50.0 재설계표에 남아 있던 2D 그림 (tools/job_fx_art_v2c_slash.py · _marks.py · _more.py)
    // 사용자 "직업 스킬 재설계표에 있던 다시 그릴 2d 그림 같은거 안햤던 작업들 다시 하고" — 직업마다 "다시 그릴 2D 그림" 중 그리지 않았던 것

    static final int SLASH_SW = 12;
    static final int GLINT = 6;
    static final int BLADERING = 8;
    static final int QUAKE = 12;
    static final int WOLF = 6;
    static final int NINERUNES = 12;
    static final int WAIL = 8;
    static final int FIREBALL = 4;
    static final int ICELANCE = 4;
    static final int SPARKORB = 4;
    static final int SUNARROW = 4;
    static final int PINNED = 6;
    static final int MAULSWING = 6;
    static final int WHEEL = 6;
    static final int HALO = 8;
    static final int BIFROST = 6;
    /** 머리 자리 (그림 길이의 비율 — 가운데 기준 −1 ~ 1): 늑대 머리 · 불덩이 · 얼음 창 끝 · 번개 구슬 · 태양 화살 촉 */
    static final double WOLF_HEAD = 0.6;
    static final double FIREBALL_HEAD = 0.6;
    static final double ICELANCE_HEAD = 0.9;
    static final double SPARKORB_HEAD = 0.56;
    static final double SUNARROW_HEAD = 0.91;
    /** 번개 망치 내려치기 그림에서 내려친 자리 (칸 아래 가운데) 의 높이 — 칸 가운데에서 반 크기 × 이만큼 아래 */
    static final double MAULSWING_IMPACT = 0.7;

    /**
     * 직업 큰 베기 그림 (재설계표): 검사 은빛 초승달 (가늘고 긴 날 · 세 겹 빛 · 12장) · 전사 도끼 궤적 (두꺼운 초승달 · 튀는 조각) · 마검사 두 겹 칼빛 (겉 · 속 두 날 —
     * 보라 · 청록) · 사신 큰 낫 초승달 (갈고리 끝 · 혼불 꼬리), 나머지 직업은 공통 (rfx_jslash2). 모두 rfx_jslash2 와 같은 칸 · 같은 몸 범위 · 같은 쓸어 그림
     */
    private static final java.util.Map<String, String> SLASH_OF = java.util.Map.of("swordsman", "jslash_sw", "warrior", "jslash_wa", "spellblade", "jslash_sb",
            "reaper", "jslash_rp");

    static String slashName(Jobs.Job j) {
        return j == null ? "jslash2" : SLASH_OF.getOrDefault(fid(j), "jslash2");
    }

    static int slashFrames(Jobs.Job j) {
        return "jslash_sw".equals(slashName(j)) ? SLASH_SW : SLASH;
    }

    /** 참격 판 모델: slash_job (공통) · slash_job_sw · _wa · _sb · _rp (tools/fx_models_card.py — 같은 그림 · 같은 장 수) */
    static String slashModel(Jobs.Job j) {
        String n = slashName(j);
        return n.startsWith("jslash_") ? "slash_job_" + n.substring(7) : "slash_job";
    }

    /** 칼끝 섬광 (rfx_jglint — 카메라를 봄): 네 뿔 별 · 긴 가로 빛줄기 · 작은 고리가 번쩍 (0 ~ 1) → 작아지며 돌아 사라짐. 크기 약 size × 2 칸 */
    static void glint(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) { // 2026-11-15 원소 공용 묶음: 섬광 + (길면) 깜박이는 반짝임
            PhantomFx.glint(level, L, at, size, life, o.has("vel") ? o.vec("vel", V.ZERO) : null, PhantomFx.who(o));
            return;
        }
        two(level, "jglint", GLINT, at, life, o.with("size", size, "fade", o.num("fade", 0.3)), outer(j), inner(j));
    }

    /** 같은 것 — 색을 정함 */
    static void glint(ServerLevel level, Vec3 at, double size, double[] glow, double[] core, double life, Opt o) {
        two(level, "jglint", GLINT, at, life, o.with("size", size, "fade", o.num("fade", 0.3)), glow, core);
    }

    /** 땅에 눕는 칼날 고리 (rfx_jbladering — 여섯 자루가 바깥을 겨눔, 이어 돌림): 칼끝 반지름 radius 칸 (= 반 크기 × 0.9) */
    static void bladeRing(ServerLevel level, Vec3 center, double radius, Jobs.Job j, double life, double fps, Opt o) {
        loop(level, "jbladering", BLADERING, center, life, fps, o.with("dir", V.UP, "size", radius / 0.9), outer(j), inner(j));
    }

    /** 전사의 내려찍기 (rfx_jquake — 땅에 누움 · 12장): 번쩍 → 갈라져 퍼지는 땅 · 튀어 떨어지는 돌조각 · 먼지 고리 (고리 끝 = 반 크기 × 0.92 — smash 와 같은 뜻) */
    static void quake(ServerLevel level, Vec3 at, double radius, Jobs.Job j, double life, Opt o) {
        two(level, "jquake", QUAKE, at, life, o.with("dir", V.UP, "size", radius / 0.92, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), outer(j), inner(j));
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) {
            // 2026-11-16 위르드식 (분노 · 곰 묶음): 예전 충격 고리 · 색 먼지 불티 (rpg:arrow_spark — 먼지) 대신 칠한 충격파 (예전 고리처럼 radius × 0.9 까지 퍼짐 —
            // 1판 영상에서 큰 고리가 빠져 내려찍기가 작아 보였음) · 바닐라 겹 충격파 · 불씨 (칠한 땅의 금은 위 jquake)
            PhantomFx.shock(level, L, V.up(at, -0.06), radius * 1.8, 1, PhantomFx.who(o)); // 바닐라 겹 (WyrdKit.shock) 은 안에서
            PhantomFx.embers(level, L, V.up(at, 0.3), (int) Math.min(14, 5 + radius * 1.5), radius * 0.6, 0.35, 16);
            return;
        }
        mmorpg.fabric.skill.SkillFx.shock(level, at, inner(j), radius * 0.9, life * 0.6);
        mmorpg.fabric.skill.SkillFx.sparks(level, V.up(at, 0.2), outer(j), (int) Math.min(12, 4 + radius * 1.5), 3.5 + radius * 0.5);
    }

    // ------------------------------------------------------------ 0.51.0 전사 2차 그림 (tools/job_fx_art_adv.py)

    /**
     * 곰의 혼 (rfx_jbear — 카메라를 봄): 0 ~ 2 기운이 모여 곰이 됨 · 3 ~ 6 포효 (이어 돌림 — 턱 · 털이 일렁임) · 7 흩어짐. 장 from 부터 count 장 (loop 면 이어 돌림 ·
     * 아니면 수명에 맞춤). 곰 머리 가운데가 칸 가운데 조금 위 — 크기 약 size × 2 칸. 빛 = 몸 (짙은 갈색) · 심지 = 눈 · 이빨 · 털끝 (주황)
     */
    static void bear(ServerLevel level, Vec3 at, double size, double life, int from, int count, boolean loop, Opt o, double[] glow, double[] core) {
        cells(level, "jbear", BEAR, Math.max(0, Math.min(BEAR - 1, from)), Math.max(1, Math.min(BEAR - from, count)), at, life, loop ? 9 : 0, loop, o.with("size", size,
                "fade", o.num("fade", 0.3)), glow, core);
    }

    /** 곰 앞발 (rfx_jpaw — 카메라를 봄, 이어 돌림): 발바닥 · 발가락 넷 · 아래로 뻗은 발톱 넷 · 위로 끌리는 바람 줄. 발바닥 가운데 = 칸 가운데, 크기 약 size × 2 칸 */
    static void paw(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        loop(level, "jpaw", PAW, at, life, 14, o.with("size", size, "fade", o.num("fade", 0.25)), glow, core);
    }

    /**
     * 0.51.0 땅에서 솟는 돌창 무리 (rfx_jspike — 세워 카메라 쪽으로 돎, 아래 끝 = 땅): stage 0 = 땅을 뚫고 솟음 (0 ~ 2 · 흙 튐) · 1 = 서 있음 (3 ~ 5 이어 돌림 —
     * 갈라진 틈의 빛이 맥동) · 2 = 금이 가 무너짐 (6 ~ 7). 아래 끝 = ground · 높이 약 size × 2 칸 (너비도 같음). 빛 = 돌 몸 (짙은 갈색 — 거의 불투명) · 심지 = 틈의 주황
     */
    static void spike(ServerLevel level, Vec3 ground, double size, int stage, double life, Opt o, double[] glow, double[] core) {
        Vec3 at = V.up(ground, size);
        Opt b = o.with("size", size);
        switch (stage) {
            case 0 -> cells(level, "jspike", SPIKE, 0, 3, at, life, 0, false, b.with("fade", o.num("fade", 0.0)), glow, core);
            case 1 -> cells(level, "jspike", SPIKE, 3, 3, at, life, 8, true, b.with("fade", o.num("fade", 0.15)), glow, core);
            default -> cells(level, "jspike", SPIKE, 6, 2, at, life, 0, false, b.with("fade", o.num("fade", 0.35)), glow, core);
        }
    }

    /** 돌창이 솟아 서 있다가 무너짐 (rise 초 솟음 → hold 초 서 있음 → 0.3초 무너짐) */
    static void spikeLife(ServerLevel level, Vec3 ground, double size, double rise, double hold, Opt o, double[] glow, double[] core) {
        spike(level, ground, size, 0, Math.max(0.05, rise), o, glow, core);
        int t1 = Math.max(1, (int) Math.round(rise * 20) - 1);
        int t2 = Math.max(t1 + 1, (int) Math.round((rise + hold) * 20) - 1);
        RuneKit.later(t1, () -> spike(level, ground, size, 1, Math.max(0.1, hold + 0.05), o, glow, core));
        RuneKit.later(t2, () -> spike(level, ground, size, 2, 0.32, o, glow, core));
    }

    /** 전사 곰 발톱 세 줄 (rfx_jhits 의 전사 줄 — 곰의 화신 평타가 넓어짐): 크게 · 기울여 (직업 겉 · 속빛) */
    static void bearClaws(ServerLevel level, Vec3 at, double size, double spin, double life, Opt o, Jobs.Job j) {
        int row = HIT_ROWS.indexOf("warrior");
        two(level, "jhits", HITS, row * 12, at, life, o.with("size", size, "spin", spin, "fade", 0.25), outer(j), inner(j));
    }

    /**
     * 달 (rfx_jmoon — 카메라를 봄): 0 보름달 (바다 · 구덩이 · 둥근 빛무리) · 1 ~ 6 검은 그림자가 오른쪽에서 달을 삼킴 · 7 남은 붉은 테 (월식). 장 from 부터 count 장
     * (수명에 맞춤 — count 1 이면 그 장 그대로). 크기 약 size × 2 칸 (달 원판 반지름 = size × 0.62)
     */
    static void moon(ServerLevel level, Vec3 at, double size, int from, int count, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jmoon", MOON, Math.max(0, Math.min(MOON - 1, from)), Math.max(1, Math.min(MOON - from, count)), at, life, 0, false, o.with("size", size, "fade",
                o.num("fade", 0.2)), glow, core);
    }

    /** 펜리르의 늑대 기운 (rfx_jwolf — 가는 쪽으로 누움, 이어 돌림): 늑대 머리가 head (dir 쪽을 봄) · 갈기가 뒤로 흩날림. 길이 약 size × 2 칸 */
    static void wolf(ServerLevel level, Vec3 head, Vec3 dir, double size, double life, Jobs.Job j, Opt o) {
        loop(level, "jwolf", WOLF, V.add(head, dir, -size * WOLF_HEAD), life, 12, o.with("dir", dir, "size", size), outer(j), inner(j));
    }

    /**
     * 하늘의 룬 아홉 (rfx_jninerunes — 카메라를 봄): 아홉 글자가 위로 굽은 줄로 차례로 켜짐 (0 ~ 8, ignite 초) → 모두 번쩍이며 빛줄로 이어짐 (9 ~ 11 이어 돌림, hold 초).
     * 너비 약 size × 2 칸
     */
    static void nineRunes(ServerLevel level, Vec3 at, double size, Jobs.Job j, double ignite, double hold, Opt o) {
        cells(level, "jninerunes", NINERUNES, 0, 9, at, Math.max(0.1, ignite), 0, false, o.with("size", size, "fade", 0.0), outer(j), inner(j));
        RuneKit.later(Math.max(1, (int) Math.round(ignite * 20) - 1), () -> cells(level, "jninerunes", NINERUNES, 9, 3, at, Math.max(0.1, hold), 8, true,
                o.with("size", size, "fade", o.num("fade", 0.3)), outer(j), inner(j)));
    }

    // ------------------------------------------------------------ 0.51.0 마검사 2차 그림 (tools/job_fx_art_adv.py)

    /**
     * 공중에 새긴 룬 글자 (rfx_jglyph — 카메라를 봄): 글자 kind (0 ~ 2 — 지어낸 각진 글자 셋) 의 장 from 부터 count 장 — 0 ~ 1 획이 그어지며 새겨짐 · 2 ~ 3 빛남
     * (loop 면 이어 돌림) · 4 번쩍 · 5 터져 흩어짐. 크기 약 size × 2 칸 (글자 높이 ≈ size × 1.2)
     */
    static void glyph(ServerLevel level, Vec3 at, double size, int kind, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int k = Math.floorMod(kind, GLYPH_KINDS);
        int f = Math.max(0, Math.min(GLYPH - 1, from));
        int n = Math.max(1, Math.min(GLYPH - f, count));
        cells(level, "jglyph", GLYPH * GLYPH_KINDS, k * GLYPH + f, n, at, life, loop ? 6 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.2)), glow, core);
    }

    static void glyph(ServerLevel level, Vec3 at, double size, int kind, int from, int count, double life, boolean loop, Opt o, Jobs.Job j) {
        glyph(level, at, size, kind, from, count, life, loop, o, outer(j), inner(j));
    }

    // ------------------------------------------------------------ 0.51.0 큰 검기 · 힘 모으기 (사용자 2026-11-05 "단타 애들이 너무 밋밋해 좀 더 화려하게 커다란 검기가 나오면서 때리면")

    /**
     * 큰 검기 (rfx_jwave — 카메라를 보는 초승달): at 에서 dir 쪽으로 speed 칸/초 life 초 날아감 (0 ~ 1 일어남 · 2 ~ 5 날아감 · 6 ~ 7 부서짐) · 반 크기 size 칸 ·
     * 기울기 tilt 도 (0 = 가로 — 위로 불룩, 90 = 세로, 180 = 아래로 불룩, ±45 = X 의 한 획) · 뒤따르는 옅은 잔상 둘 (1 · 2틱 뒤 같은 자리에서 — 끌리는 검기).
     * sp 가 있으면 그 사람의 1인칭에서는 0.6배 · 0.8칸 앞에서 (눈앞을 덮지 않게), 나머지 (3인칭 · 다른 사람) 는 그대로. speed 0 이면 그 자리에서 피었다 부서짐.
     * glow · core 가 null 이면 직업 겉빛 · 속빛
     */
    static void bigWave(ServerLevel level, ServerPlayer sp, Vec3 at, Vec3 dir, double speed, double size, double tilt, double life, Jobs.Job j, double[] glow,
            double[] core, Opt o) {
        Vec3 d = V.len(dir) > 1e-6 ? V.unit(dir) : V.UP;
        double[] g = glow != null ? glow : outer(j);
        double[] c = core != null ? core : inner(j);
        double a = o.num("alpha", 1.0);
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null) {
            // 2026-11-15 원소 공용 묶음: 날아가는 칼빛 초승달 (카메라를 봄) — 쓴 사람의 1인칭에서는 0.6배 · 0.8칸 앞에서 (눈앞을 덮지 않게).
            // 2026-11-16 3인칭 · 다른 사람은 날아가는 반달 (불룩한 날 = 날아가는 쪽 — 사용자 "앞을 안보고 위나 아래를 보고": 카메라를 보는 검기는 ∩ · ∪ 로만 보였음).
            // 검기 기울기 = 베기 기울기 + 180 (slashWave) → 반달은 베기 뜻 (tilt + 180) · 반지름 = 반폭 × 0.9. 거의 위 · 아래로 날면 예전 그대로 · camFace (사용자가
            // 따로 정한 모양 — 블러드 나이트 궁극기의 위로 불룩한 땅 검기 "참격이 위를 보게") 도 예전 그대로
            boolean steep = Math.abs(d.y) > 0.7 || o.truthy("camFace");
            if (speed > 0) WyrdKit.trail(level, L, at, V.add(at, d, speed * life), (int) Math.round(life * 20), size, sp != null ? PhantomFx.hide1p(sp) : PhantomFx.who(o));
            if (sp != null && !steep && o.truthy("front")) {
                // 2026-11-28 전방 참격 (slashWave — 칼질에 붙는 검기): 3인칭 반달은 보는 눈 쪽으로 돌리지 않음 · 1인칭은 fpFront (0.8칸 앞 · 0.6배 — 예전과 같은 자리)
                PhantomFx.Moon m = PhantomFx.moon(at, d, tilt + 180, size * PhantomFx.SLASH_R, null, PhantomFx.FRONT_LIFT, 0).centered(at);
                PhantomFx.moonFly(level, L, m.above(RuneKit.groundAt(level, at, -1e9)), d, speed, life, PhantomFx.hide1p(sp), a);
                PhantomFx.fpFront(level, L, sp, V.add(at, d, 0.8), d, tilt + 180, size * 0.6 * PhantomFx.SLASH_R, speed, life, a);
                return;
            }
            if (sp != null) {
                if (steep) PhantomFx.wave(level, L, at, d, speed, size, tilt, life, PhantomFx.hide1p(sp), a);
                else waveMoon(level, L, sp, at, d, speed, size, tilt, life, PhantomFx.hide1p(sp), a);
                PhantomFx.wave(level, L, V.add(at, d, 0.8), d, speed, size * 0.6, tilt, life, PhantomFx.only1p(sp), a);
            } else if (steep) PhantomFx.wave(level, L, at, d, speed, size, tilt, life, PhantomFx.who(o), a);
            else waveMoon(level, L, ownerOf(level, o), at, d, speed, size, tilt, life, PhantomFx.who(o), a);
            return;
        }
        Opt b = o.with("dir", d, "speed", speed, "spin", tilt, "fade", o.num("fade", 0.18));
        if (sp != null) {
            Opt far = b.with("view", 1.0, "owner", (double) sp.getId());
            Opt near = b.with("view", 2.0, "owner", (double) sp.getId());
            wavePair(level, at, life, far.with("size", size), a, g, c);
            wavePair(level, V.add(at, d, 0.8), life, near.with("size", size * 0.6), a, g, c);
        } else {
            wavePair(level, at, life, b.with("size", size), a, g, c);
        }
    }

    static void bigWave(ServerLevel level, ServerPlayer sp, Vec3 at, Vec3 dir, double speed, double size, double tilt, double life, Jobs.Job j, Opt o) {
        bigWave(level, sp, at, dir, speed, size, tilt, life, j, null, null, o);
    }

    /** 2026-11-16 날아가는 반달 검기 (bigWave 의 3인칭 · 다른 사람): 그림 가운데 at · 반폭 size · 검기 기울기 waveTilt (bigWave 의 뜻 — 베기 뜻 = + 180) */
    private static void waveMoon(ServerLevel level, PhantomFx.Lib L, ServerPlayer owner, Vec3 at, Vec3 d, double speed, double size, double waveTilt, double life,
            java.util.function.Predicate<ServerPlayer> who, double alpha) {
        Vec3 eye = PhantomFx.viewEye(owner, level, at);
        PhantomFx.Moon m = PhantomFx.moon(at, d, waveTilt + 180, size * PhantomFx.SLASH_R, eye, PhantomFx.MOON_LIFT, 0).centered(at);
        PhantomFx.moonFly(level, L, m.above(RuneKit.groundAt(level, at, -1e9)), d, speed, life, who, alpha);
    }

    /**
     * 칼질에 붙는 큰 검기 (2차 직업 단타 — 사용자 "커다란 검기가 나오면서 때리면"): 가슴 높이 앞 0.9칸에서 보는 쪽 (수평) 으로 len 칸 (벽 앞까지) speed 칸/초로 날아감.
     * slashTilt = 같이 쓰는 눈앞 큰 베기 (slash) 의 기울기 — 검기는 같은 모양이 되게 180 도 돌림 (slash 0 = 아래로 불룩 · 검기 0 = 위로 불룩), size = 반 크기 칸
     */
    static void slashWave(ServerPlayer sp, Jobs.Job j, double slashTilt, double size, double len, double speed) {
        Vec3 f = Kit.facingOf(sp);
        Vec3 at = V.up(V.add(sp.position(), f, 0.9), 1.15);
        double L = Math.max(1.0, RuneKit.rayLength(sp.level(), at, f, len));
        bigWave(sp.level(), sp, at, f, speed, size, slashTilt + 180, L / speed + 0.12, j, Opt.of("front", 1.0));
    }

    /**
     * 땅을 타고 달리는 세로 검기 (내려찍기 · 내려 박기에 붙음): 땅 g 에서 f 쪽 (수평) 으로 len 칸 speed 칸/초 — 아래 끝이 땅을 스치게 (가운데 높이 = size × 0.62)
     */
    static void groundWave(ServerLevel level, ServerPlayer sp, Vec3 g, Vec3 f, double size, double len, double speed, Jobs.Job j) {
        Vec3 d = V.flat(f);
        if (V.len(d) < 1e-3) return;
        d = V.unit(d);
        Vec3 at = V.up(g, size * 0.62);
        double L = Math.max(1.0, RuneKit.rayLength(level, at, d, len));
        bigWave(level, sp, at, d, speed, size, 90 + (Kit.rand() - 0.5) * 8, L / speed + 0.12, j, Opt.empty());
    }

    /**
     * 둘레로 퍼지는 큰 검기 n 개 (한 바퀴 휘두름 — 아케인 템페스트 · 카타클리즘): c 에서 from 칸 → reach 칸까지 secs 초에 · 높이 h. 쓴 사람의 뒤쪽 (보는 쪽과 반대 —
     * 3인칭 카메라가 있는 쪽) 은 짧고 작고 옅게 (영상 1: 카메라 쪽으로 날아온 검기가 화면을 다 덮었음), 1인칭에서는 숨김
     */
    static void radialWaves(ServerPlayer sp, Jobs.Job j, Vec3 c, int n, double from, double reach, double h, double size, double secs, double turn) {
        Vec3 f = Kit.facingOf(sp);
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(i * 360.0 / n + turn);
            Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
            double dot = d.x * f.x + d.z * f.z;
            boolean back = dot < -0.25;
            double to = back ? Math.min(reach, from + 1.6) : reach;
            bigWave(sp.level(), null, V.up(V.add(c, d, from), h), d, (to - from) / secs, back ? size * 0.6 : size, 0, secs + 0.1, j, hide1p(sp).with("alpha",
                    back ? 0.45 : 1.0));
        }
    }

    /** 검기 한 벌 + 잔상 둘 (1 · 2틱 뒤 — 옅고 조금 작게) */
    private static void wavePair(ServerLevel level, Vec3 at, double life, Opt o, double alpha, double[] glow, double[] core) {
        two(level, "jwave", BIG_WAVE, at, life, o.with("alpha", alpha), glow, core);
        double size = o.num("size", 1);
        for (int k = 1; k <= 2; k++) {
            int kk = k;
            RuneKit.later(k, () -> two(level, "jwave", BIG_WAVE, at, Math.max(0.1, life - 0.05 * kk), o.with("size", size * (1 - 0.07 * kk), "alpha",
                    alpha * (0.42 - 0.14 * kk), "coreAlpha", alpha * (0.3 - 0.1 * kk)), glow, core));
        }
    }

    /**
     * 힘 모으기 (사용자 "크게 감는 동작" — 예비 동작 동안): ticks 틱 동안 2틱마다 쓴 사람 기준 rel ([오른쪽, 위, 앞] 칸) 자리로 둘레 1.6칸에서 빛 알갱이 넷이 빨려
     * 들어가고 그 자리의 빛이 점점 커짐 (rfx_jglint — size 까지) · 처음에 발밑 빛 고리 · 끝에 번쩍. 소리: 차오르는 울림 (점점 높게)
     */
    static void charge(ServerPlayer sp, Jobs.Job j, Vec3 rel, int ticks, double size) {
        if (sp == null || ticks <= 0) return;
        PhantomFx.Lib L = PhantomFx.elem(j);
        if (L != null && PhantomFx.has(L, "charge")) { // 2026-11-16 모으는 빛 그림이 없는 묶음 (성광 · 꽃잎) 은 예전 길 (CI 43903024474 하트 어코드 — el_holy_ring_00 없음)
            chargeLib(sp, j, L, rel, ticks, size);
            return;
        }
        String life = RuneKit.lifeToken(sp);
        ring(sp.level(), V.up(sp.position(), 0.08), 1.4, j, false, ticks / 20.0 + 0.1, Opt.of("alpha", 0.7));
        SkillFx.play(sp.level(), "block.respawn_anchor.charge", sp.position(), 1.3, 0.45);
        for (int t = 0; t < ticks; t += 2) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                ServerLevel lv = sp.level();
                Vec3 f = Kit.facingOf(sp);
                Vec3 p = V.up(V.add(V.add(sp.position(), V.rightOf(f), rel.x), f, rel.z), rel.y);
                double q = (tt + 2.0) / ticks;
                for (int i = 0; i < 4; i++) {
                    Vec3 r = V.unit(new Vec3(Kit.rand() - 0.5, (Kit.rand() - 0.4) * 0.8, Kit.rand() - 0.5));
                    Vec3 from = V.add(p, r, 1.3 + Kit.rand() * 0.5);
                    SkillFx.fx(lv, "rpg:arrow_spark", from, Opt.of("dir", V.scale(r, -1), "speed", 6.0, "size", 0.12, "grow", 0.3, "life", 0.24, "color", i % 2 == 0
                            ? inner(j) : outer(j), "alpha", 1.0));
                }
                glint(lv, p, size * (0.35 + 0.65 * Math.min(1, q)), j, 0.16, Opt.of("vel", RuneKit.bodyVel(sp)));
                if (tt % 4 == 0) SkillFx.play(lv, "block.amethyst_block.resonate", p, 0.8 + 0.6 * q, 0.35);
            });
        }
        RuneKit.later(ticks, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            Vec3 p = V.up(V.add(V.add(sp.position(), V.rightOf(f), rel.x), f, rel.z), rel.y);
            glint(sp.level(), p, size * 1.4, j, 0.2, Opt.of("vel", RuneKit.bodyVel(sp)));
        });
    }

    /** 쓴 사람 기준 rel ([오른쪽, 위, 앞] 칸) 자리 */
    private static Vec3 relPoint(ServerPlayer sp, Vec3 rel) {
        Vec3 f = Kit.facingOf(sp);
        return V.up(V.add(V.add(sp.position(), V.rightOf(f), rel.x), f, rel.z), rel.y);
    }

    /**
     * 2026-11-15 원소 공용 묶음의 힘 모으기: 발밑 땅 고리 (모으는 동안) · rel 자리의 모으는 빛 (charge — 되풀이, 몸을 따라가며 커짐) · 빨려 드는 빛 알갱이 (2틱마다) ·
     * 끝에 섬광
     */
    private static void chargeLib(ServerPlayer sp, Jobs.Job j, PhantomFx.Lib L, Vec3 rel, int ticks, double size) {
        String life = RuneKit.lifeToken(sp);
        // 발밑 고리는 주인 1인칭에서 숨김 (눈 바로 아래 · 비스듬한 그림은 픽셀이 크게 늘어나 화면 가장자리에 덩어리로 보였음 — CI 43693784623)
        if (PhantomFx.has(L, "ring_00")) PhantomFx.ring(sp.level(), L, PhantomFx.ground(sp.level(), sp.position()), 1.4, 3, Math.max(2, ticks - 2), PhantomFx.hide1p(sp),
                0.8);
        SkillFx.play(sp.level(), "block.respawn_anchor.charge", sp.position(), 1.3, 0.45);
        Vec3 p0 = relPoint(sp, rel);
        // 2026-11-15 1인칭 영상 2 (블러드 문 얼굴 앞 · 뛰어오른 머리 위 · 엑스칼리버 머리 위): 모으는 자리가 눈 바로 앞 · 위면 (끝 섬광이 눈에서 그 크기의 0.4 배 안)
        // 주인 1인칭에서는 그 자리의 빛 · 섬광을 숨기고 눈앞 1.6칸에 반 크기로 따로 둠 — 눈에 붙은 그림은 한 픽셀이 화면 수십 픽셀로 늘어나 화면을 네모 덩어리로 덮었음
        boolean nearEye = p0.distanceTo(sp.getEyePosition()) < size * 2.6 * 0.4;
        java.util.function.Predicate<ServerPlayer> who3 = nearEye ? PhantomFx.hide1p(sp) : null;
        mmorpg.fabric.vfx.Vfx.Fx fx = mmorpg.fabric.vfx.Vfx.at(sp.level(), p0, ticks + 6, who3);
        mmorpg.fabric.vfx.Vfx.Sprite s = PhantomFx.charge(fx, L, p0, size * 0.6, false); // 바닐라 겹은 아래 chargeTick
        mmorpg.fabric.vfx.Vfx.Fx fx1 = nearEye ? mmorpg.fabric.vfx.Vfx.at(sp.level(), eyeCharge(sp, rel), ticks + 6, PhantomFx.only1p(sp)) : null;
        if (fx1 != null) {
            mmorpg.fabric.vfx.Vfx.Sprite s1 = PhantomFx.charge(fx1, L, eyeCharge(sp, rel), size * 0.3, false);
            // 몸을 따라 틱마다 (뛰어오르는 동안 2틱 간격이면 눈앞 빛이 화면 아래로 처졌음)
            fx1.each(1, ticks, 1, age -> {
                if (!RuneKit.sameLife(sp, life)) {
                    fx1.end();
                    return;
                }
                double q = Math.min(1, (age + 1.0) / ticks);
                s1.to(eyeCharge(sp, rel), size * 0.5 * (0.6 + 1.1 * q), 1);
            });
        }
        for (int t = 0; t < ticks; t += 2) {
            int tt = t;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) {
                    fx.end();
                    return;
                }
                ServerLevel lv = sp.level();
                Vec3 p = relPoint(sp, rel);
                double q = Math.min(1, (tt + 2.0) / ticks);
                s.to(p, size * (0.6 + 1.1 * q), 2);
                WyrdKit.chargeTick(lv, L, p, q, size, who3); // 2026-11-16 위르드식 바닐라 파티클 겹
                for (int i = 0; i < 3; i++) {
                    Vec3 r = V.unit(new Vec3(Kit.rand() - 0.5, (Kit.rand() - 0.4) * 0.8, Kit.rand() - 0.5));
                    Vec3 from = V.add(p, r, 1.3 + Kit.rand() * 0.5);
                    Opt so = Opt.of("dir", V.scale(r, -1), "speed", 6.0, "size", 0.12, "grow", 0.3, "life", 0.24, "color", i % 2 == 0 ? inner(j) : outer(j), "alpha", 1.0);
                    // 눈 바로 앞으로 빨려 드는 알갱이 (가루) 는 주인 1인칭에서 숨김 — 얼굴 둘레 붉은 네모 (블러드 문 1인칭 영상 2)
                    SkillFx.fx(lv, "rpg:arrow_spark", from, nearEye ? so.with("view", 1.0, "owner", (double) sp.getId()) : so);
                }
                if (tt % 4 == 0) SkillFx.play(lv, "block.amethyst_block.resonate", p, 0.8 + 0.6 * q, 0.35);
            });
        }
        RuneKit.later(ticks, () -> {
            fx.end();
            if (fx1 != null) fx1.end();
            if (!RuneKit.sameLife(sp, life)) return;
            WyrdKit.enter(); // 끝 섬광의 바닐라 겹은 chargeEnd 하나로
            try {
                PhantomFx.flash(sp.level(), L, relPoint(sp, rel), size * 2.6, who3);
                if (nearEye) PhantomFx.flash(sp.level(), L, eyeCharge(sp, rel), size * 1.3, PhantomFx.only1p(sp));
            } finally {
                WyrdKit.leave();
            }
            WyrdKit.chargeEnd(sp.level(), L, relPoint(sp, rel), size, who3);
        });
    }

    /**
     * 주인 1인칭의 모으는 빛 자리 (chargeLib — 모으는 자리가 눈 바로 앞 · 위일 때): 눈앞 1.6칸 · 옆은 rel.x 의 0.6 배 + 오른쪽 0.35 (쥔 칼 쪽 — 가운데 과녁을 가리지
     * 않게) · 높이는 rel 의 눈 기준 높이에서 0.3 내려 −0.55 ~ +0.45 (얼굴 앞 칼 → 화면 가운데 조금 아래 · 머리 위 → 화면 위쪽)
     */
    private static Vec3 eyeCharge(ServerPlayer sp, Vec3 rel) {
        Vec3 f = Kit.facingOf(sp);
        double dy = Math.max(-0.55, Math.min(0.45, rel.y - sp.getEyeHeight() - 0.3));
        return V.up(V.add(V.add(sp.getEyePosition(), V.rightOf(f), rel.x * 0.6 + 0.35), f, 1.6), dy);
    }

    /** 망자의 비명 (rfx_jwail — 카메라를 봄): 연기가 비명 지르는 얼굴이 되어 (0 ~ 4) 찢겨 흩어짐 (5 ~ 7). 크기 약 size × 2 칸 */
    static void wail(ServerLevel level, Vec3 at, double size, Jobs.Job j, double life, Opt o) {
        two(level, "jwail", WAIL, at, life, o.with("size", size, "fade", o.num("fade", 0.25)), outer(j), inner(j));
    }

    /**
     * 갈드라보크의 주문 (가는 쪽으로 누움, 이어 돌림): kind 0 불 = 불덩이 (rfx_jfireball) · 1 얼음 = 얼음 창 (rfx_jicelance) · 2 번개 = 번개 구슬 (rfx_jsparkorb).
     * 머리가 from 근처에서 나와 life 초에 to 에 닿음 (길이 약 size × 2 칸)
     */
    static void spell(ServerLevel level, int kind, Vec3 from, Vec3 to, double size, double life, double[] glow, double[] core) {
        String name = kind == 0 ? "jfireball" : kind == 1 ? "jicelance" : "jsparkorb";
        int frames = kind == 0 ? FIREBALL : kind == 1 ? ICELANCE : SPARKORB;
        double head = kind == 0 ? FIREBALL_HEAD : kind == 1 ? ICELANCE_HEAD : SPARKORB_HEAD;
        double len = V.len(V.sub(to, from));
        fly(level, name, frames, from, to, Math.max(0.5, len) / Math.max(0.05, life), size, head, Opt.empty(), glow, core);
    }

    /** 솔의 화살 (rfx_jsunarrow — 가는 쪽으로 누움, 이어 돌림): 태양 고리 · 빛살을 두른 거대한 화살이 from → to (길이 약 size × 2 칸): 닿는 틱 */
    static int sunArrow(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double speed, double size, Opt o) {
        return fly(level, "jsunarrow", SUNARROW, from, to, speed, size, SUNARROW_HEAD, o, outer(j), inner(j));
    }

    /** 같은 것 — 색을 정함 (2026-11-14 천벌의 사수 — 금빛 · 흰 성광) */
    static int sunArrow(ServerLevel level, Vec3 from, Vec3 to, double speed, double size, Opt o, double[] glow, double[] core) {
        return fly(level, "jsunarrow", SUNARROW, from, to, speed, size, SUNARROW_HEAD, o, glow, core);
    }

    /**
     * 꽂힌 화살 (rfx_jpinned — 세워 카메라 쪽으로 돎): 아래 끝 = ground (화살이 꽂힌 땅) · 높이 약 size × 3 칸 — 꽂히며 번쩍 (0 ~ 1) 뒤 묶는 빛 고리가 맥동
     * (2 ~ 5 이어 돌림)
     */
    static void pinned(ServerLevel level, Vec3 ground, double size, Jobs.Job j, double life, Opt o) {
        Vec3 at = V.up(ground, size * 1.11); // 땅 점 = 칸 가운데에서 반 크기 × 1.11 아래
        cells(level, "jpinned", PINNED, 0, 2, at, 0.1, 0, false, o.with("size", size, "fade", 0.0), outer(j), inner(j));
        RuneKit.later(2, () -> cells(level, "jpinned", PINNED, 2, 4, at, Math.max(0.1, life - 0.1), 10, true, o.with("size", size, "fade", o.num("fade", 0.3)), outer(j),
                inner(j)));
    }

    /** 번개 망치 내려치기 (rfx_jmaulswing — 카메라를 봄 · 6장): 오른쪽 위에서 휘둘러 (0 ~ 3) 내려친 자리 (칸 아래 가운데 = impact) 에서 번개가 터짐 (4 ~ 5) */
    static void maulSwing(ServerLevel level, Vec3 impact, double size, Jobs.Job j, double life, Opt o) {
        two(level, "jmaulswing", MAULSWING, V.up(impact, size * MAULSWING_IMPACT), life, o.with("size", size, "fade", o.num("fade", 0.2)), outer(j), inner(j));
    }

    /** 천둥 바퀴 자국 (rfx_jwheel — 땅에 누움, 길을 따라): from → to 사이 땅에 그을린 두 줄 · 지직거리는 번개 (밝음 → 사라짐) */
    static void wheel(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double life, Opt o) {
        double len = V.hdist(from, to); // 0.51.0 V.flat 은 단위 방향 — 길이는 hdist (전에는 늘 1 로 재어 조각이 걸음 길이와 맞지 않았음)
        if (len < 0.2) return;
        Vec3 f = V.flat(V.sub(to, from));
        // direction_z (면 = 위): 칸의 +X 는 세계 −X, +Y 는 +Z → 칸 안에서 spin 도 돌리면 +X = (−cos, 0, sin) — 길 쪽 f 가 되게
        double spin = Math.toDegrees(Math.atan2(f.z, -f.x));
        // 끝이 흐려지므로 조각끼리 겹치게 (한쪽 약 10% — 이음매가 어둡지 않게)
        two(level, "jwheel", WHEEL, V.lerp(from, to, 0.5), life, o.with("dir", V.UP, "size", len / 2 * 1.24, "spin", spin), outer(j), inner(j));
    }

    /** 빛 고리 (rfx_jhalo — 땅에 누움): 반지름 radius 칸 (= 반 크기 × 0.88 — ring 과 같은 뜻) — 부드러운 빛 고리 · 가는 빛살 · 반짝임이 조금 퍼지며 사라짐 */
    static void halo(ServerLevel level, Vec3 center, double radius, Jobs.Job j, double life, Opt o) {
        halo(level, center, radius, outer(j), inner(j), life, o);
    }

    /** 같은 것 — 색을 정함 */
    static void halo(ServerLevel level, Vec3 center, double radius, double[] glow, double[] core, double life, Opt o) {
        two(level, "jhalo", HALO, center, life, o.with("dir", V.UP, "size", radius / RING_R, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360), glow, core);
    }

    /** 무지개 다리 비프로스트의 다섯 빛 (위에서부터 빨강 · 주황 · 초록 · 파랑 · 보라) */
    static final double[][] RAINBOW = {{1.0, 0.3, 0.34}, {1.0, 0.66, 0.22}, {0.38, 0.95, 0.45}, {0.32, 0.6, 1.0}, {0.72, 0.4, 1.0}};

    /**
     * 무지개 다리 줄기 (rfx_jbifrost — 가는 쪽으로 누움, 이어 돌림): from → to 를 따라 무지개 다섯 띠 (위에서 빨강 → 보라, 띠 사이 gap 칸 — 0.11 이면 띠가 맞닿음).
     * 조각 길이를 2.5칸으로 정해 (2.2칸마다 · 끝 조각은 길 끝에 맞춤) 띠 굵기 (높이의 35% — 약 0.11칸) 가 길이와 상관없이 같게
     */
    /**
     * 2026-11-13 단색 빛의 다리 (직업 도감 메모 세이비어 러시 "무지개는 좀 그럼 차라리 단색으로"): 무지개 다섯 띠 대신 직업 빛 (겉빛 · 속빛) 의 세 띠 — 가운데 띠가
     * 가장 짙고 위아래로 옅어짐
     */
    static void bifrost(ServerLevel level, Vec3 from, Vec3 to, double gap, double life, Opt o, Jobs.Job j) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.3) return;
        Vec3 u = V.scale(d, 1 / len);
        int n = Math.max(1, (int) Math.ceil(len / 2.2));
        double a = o.num("alpha", 1.0);
        for (int s = 0; s < n; s++) {
            Vec3 mid = V.add(from, u, n == 1 ? len / 2 : Math.min(len - 1.1, 1.1 + 2.2 * s));
            for (int i = 0; i < 3; i++) {
                double[] c = i == 1 ? outer(j) : inner(j);
                loop(level, "jbifrost", BIFROST, V.up(mid, (1 - i) * gap * 1.6), life, 12, o.with("dir", u, "size", 1.25, "phase", (double) ((s + i) % BIFROST), "alpha",
                        a * (i == 1 ? 1.0 : 0.6)), c, inner(j));
            }
        }
    }

    static void bifrost(ServerLevel level, Vec3 from, Vec3 to, double gap, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.3) return;
        Vec3 u = V.scale(d, 1 / len);
        int n = Math.max(1, (int) Math.ceil(len / 2.2));
        for (int s = 0; s < n; s++) {
            Vec3 mid = V.add(from, u, n == 1 ? len / 2 : Math.min(len - 1.1, 1.1 + 2.2 * s));
            for (int i = 0; i < RAINBOW.length; i++) {
                double[] c = RAINBOW[i];
                double[] core = {c[0] + (1 - c[0]) * 0.6, c[1] + (1 - c[1]) * 0.6, c[2] + (1 - c[2]) * 0.6};
                loop(level, "jbifrost", BIFROST, V.up(mid, (2 - i) * gap), life, 12, o.with("dir", u, "size", 1.25, "phase", (double) ((s + i) % BIFROST)), c, core);
            }
        }
    }

    // ------------------------------------------------------------ 0.51.0 매지션 2차 그림 (tools/job_fx_art_adv.py — 아크메이지 · 네크로맨서)

    /** 장 수: 별자리의 별 · 별똥 · 뼈 창 · 망자의 해골 · 갈라진 땅 (뼈 방벽 rfx_jbonewall 은 2026-11-06 매지션 2판에서 뺌) */
    static final int STARNODE = 8;
    static final int FALLSTAR = 4;
    static final int BONESPEAR = 4;
    static final int SKULL = 6;
    static final int RIFT = 6;
    /** 머리 자리 (그림 길이의 비율 — 가운데 기준 −1 ~ 1): 별똥의 별 · 뼈 창 끝 */
    static final double FALLSTAR_HEAD = 0.78;
    static final double BONESPEAR_HEAD = 0.94;

    /**
     * 별자리의 별 (rfx_jstarnode — 카메라를 봄): 0 번쩍 · 1 피어남 → 2 ~ 5 반짝임 (loop 면 이어 돌림 — 네 갈래 빛살이 조금씩 돎) → 6 크게 번쩍 · 7 별빛 조각으로 흩어짐.
     * 장 from 부터 count 장, 크기 약 size × 2 칸 (별 = size × 0.9)
     */
    static void starNode(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(STARNODE - 1, from));
        int n = Math.max(1, Math.min(STARNODE - f, count));
        cells(level, "jstarnode", STARNODE, f, n, at, life, loop ? 8 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.2)), glow, core);
    }

    /** 별똥 (rfx_jfallstar — 가는 쪽으로 누움, 이어 돌림): 빛나는 별 머리 · 길게 가늘어지는 꼬리 · 반짝이 가루. 머리가 from 근처에서 나와 to 에 닿음 (길이 약 size × 2 칸): 닿는 틱 */
    static int fallStar(ServerLevel level, Vec3 from, Vec3 to, double speed, double size, Opt o, double[] glow, double[] core) {
        return fly(level, "jfallstar", FALLSTAR, from, to, speed, size, FALLSTAR_HEAD, o, glow, core);
    }

    /** 뼈 창 (rfx_jbonespear — 가는 쪽으로 누움, 이어 돌림): 들쭉날쭉한 뼈 끝 · 등뼈 자루 · 갈비 가시 · 녹색 혼불 꼬리. from → to (길이 약 size × 2 칸): 닿는 틱 */
    static int boneSpear(ServerLevel level, Vec3 from, Vec3 to, Jobs.Job j, double speed, double size, Opt o) {
        return fly(level, "jbonespear", BONESPEAR, from, to, speed, size, BONESPEAR_HEAD, o, outer(j), inner(j));
    }

    /** 멈춘 뼈 창 (손에 빚는 중 · 박힌 것): 끝 tip 이 dir 쪽 (길이 약 size × 2 칸) — life 초 이어 돌림 */
    static void boneSpearAt(ServerLevel level, Vec3 tip, Vec3 dir, double size, double life, Jobs.Job j, Opt o) {
        Vec3 u = V.len(dir) < 1e-3 ? V.UP : V.unit(dir);
        loop(level, "jbonespear", BONESPEAR, V.add(tip, u, -size * BONESPEAR_HEAD), life, 12, o.with("dir", u, "size", size), outer(j), inner(j));
    }

    /**
     * 망자의 해골 (rfx_jskull — 카메라를 봄): 0 연기가 모여 해골 · 1 ~ 3 눈구멍의 혼불이 맥동 (loop 면 이어 돌림) · 4 턱이 벌어지며 비명 · 5 연기로 흩어짐. 장 from 부터
     * count 장, 크기 약 size × 2 칸
     */
    static void skull(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o, Jobs.Job j) {
        int f = Math.max(0, Math.min(SKULL - 1, from));
        int n = Math.max(1, Math.min(SKULL - f, count));
        cells(level, "jskull", SKULL, f, n, at, life, loop ? 7 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.25)), outer(j), inner(j));
    }

    /**
     * 갈라진 땅 (rfx_jrift — 땅에 누움, 그림 위 = 갈라지는 쪽): 0 가는 금 · 1 ~ 2 벌어지며 돌조각 · 3 ~ 4 틈의 녹색 빛 맥동 (loop 면 이어 돌림) · 5 닫히며 흐려짐.
     * center = 금 가운데, facing = 금이 뻗는 쪽 (수평), 길이 약 size × 5 칸 · 너비 size × 2 칸
     */
    static void rift(ServerLevel level, Vec3 center, Vec3 facing, double size, int from, int count, double life, boolean loop, Opt o, Jobs.Job j) {
        int f = Math.max(0, Math.min(RIFT - 1, from));
        int n = Math.max(1, Math.min(RIFT - f, count));
        Vec3 fl = V.flat(facing);
        double spin = Math.toDegrees(Math.atan2(fl.x, fl.z));
        cells(level, "jrift", RIFT, f, n, V.up(center, 0.06), life, loop ? 6 : 0, loop, o.with("dir", V.UP, "size", size, "spin", spin, "fade", o.num("fade", 0.25)),
                outer(j), inner(j));
    }

    // ------------------------------------------------------------ 0.51.0 매지션 2차 재설계안 2판 그림 (2026-11-06 — 스타 볼텍스 · 무덤)

    /** 장 수: 별의 소용돌이 · 무덤 (별빛 독수리 rfx_jeagle 는 2026-11-07 셀레스티얼 이글이 콘스텔레이션으로 바뀌며 뺌) */
    static final int GALAXY = 8;
    static final int GRAVE = 8;
    /** 별의 소용돌이 팔 끝 (반 크기의 몫) */
    static final double GALAXY_R = 0.9;
    /** 무덤: 그림 높이 / 너비 · 아래 끝 (땅) 의 여백 (반 높이의 몫 — 192 칸 점 중 아래 8) */
    static final double GRAVE_H = 1.5;
    static final double GRAVE_BASE = 8.0 / 96.0;

    /**
     * 별의 소용돌이 (rfx_jgalaxy — 땅에 누움): 0 ~ 1 가운데에서 팔이 펼쳐짐 · 2 ~ 5 소용돌이 (이어 돌림 — 별이 반짝임, 도는 것은 spinRate) · 6 팔이 감기며 조여 듦 ·
     * 7 한 점으로 번쩍. 팔 끝 반지름 = radius 칸
     */
    static void galaxy(ServerLevel level, Vec3 center, double radius, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(GALAXY - 1, from));
        int n = Math.max(1, Math.min(GALAXY - f, count));
        cells(level, "jgalaxy", GALAXY, f, n, V.up(center, 0.08), life, loop ? 8 : 0, loop, o.with("dir", V.UP, "size", radius / GALAXY_R, "fade", o.num("fade", 0.15)),
                glow, core);
    }

    /**
     * 무덤 (rfx_jgrave — 세워 카메라 쪽으로 돎, 아래 끝 = 땅 ground): 0 ~ 1 흙을 튀기며 묘비가 솟음 · 2 ~ 5 서 있음 (꼭대기의 녹색 혼불 · 새긴 해골의 눈 빛 — 이어 돌림) ·
     * 6 금이 감 · 7 무너져 돌무더기 · 먼지. 너비 약 size × 2 칸 · 높이 size × 3 칸 (혼불 포함)
     */
    static void grave(ServerLevel level, Vec3 ground, double size, int from, int count, double life, boolean loop, Opt o, Jobs.Job j) {
        int f = Math.max(0, Math.min(GRAVE - 1, from));
        int n = Math.max(1, Math.min(GRAVE - f, count));
        Vec3 at = V.up(ground, size * GRAVE_H * (1 - GRAVE_BASE));
        cells(level, "jgrave", GRAVE, f, n, at, life, loop ? 7 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.2)), outer(j), inner(j));
    }

    // ------------------------------------------------------------ 0.51.0 궁수 2차 그림 (tools/job_fx_art_adv.py — 스나이퍼 · 배틀 아처, 재설계안 2판에서 섀도 헌터 의
    // 검은 화살 · 저주 문양 · 어둠숲 가시덤불은 뺌)

    /** 장 수: 약점 과녁 · 거대한 셋째 화살 · 그물 · 폭풍 매 */
    static final int WEAK = 6;
    static final int GREATARROW = 4;
    static final int NET = 8;
    static final int FALCON = 6;
    /** 머리 자리 (그림 길이의 비율 — 가운데 기준 −1 ~ 1): 셋째 화살 촉 */
    static final double GREATARROW_HEAD = 0.95;

    /**
     * 약점 과녁 (rfx_jweak — 카메라를 봄): 0 조여 들며 나타남 · 1 ~ 3 맥동 (loop 면 이어 돌림 — 테가 돌고 가운데 사과빛 점이 깜빡임) · 4 맞음 (가운데가 깨지며 흰 섬광) ·
     * 5 흐려짐. 장 from 부터 count 장, 크기 약 size × 2 칸
     */
    static void weak(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(WEAK - 1, from));
        int n = Math.max(1, Math.min(WEAK - f, count));
        cells(level, "jweak", WEAK, f, n, at, life, loop ? 8 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.2)), glow, core);
    }

    /** 거대한 셋째 화살 (rfx_jgreatarrow — 가는 쪽으로 누움, 이어 돌림): 넓은 잎 촉 · 감아 도는 바람 띠 · 흰 섬광 깃. from → to (길이 약 size × 2 칸): 닿는 틱 */
    static int greatArrow(ServerLevel level, Vec3 from, Vec3 to, double speed, double size, Opt o, double[] glow, double[] core) {
        return fly(level, "jgreatarrow", GREATARROW, from, to, speed, size, GREATARROW_HEAD, o, glow, core);
    }

    /** 멈춘 셋째 화살 (시위에 걸림 · 꽂힘): 촉 tip 이 dir 쪽 (길이 약 size × 2 칸) — life 초 이어 돌림 */
    static void greatArrowAt(ServerLevel level, Vec3 tip, Vec3 dir, double size, double life, Opt o, double[] glow, double[] core) {
        Vec3 u = V.len(dir) < 1e-3 ? V.UP : V.unit(dir);
        loop(level, "jgreatarrow", GREATARROW, V.add(tip, u, -size * GREATARROW_HEAD), life, 12, o.with("dir", u, "size", size), glow, core);
    }

    /**
     * 그물이 날아감 (rfx_jnet 0 ~ 3 — 카메라를 봄): 묶인 다발이 from → to 를 ticks 틱에 날아가며 펼쳐짐 (펼친 그물 지름 약 size × 1.6 칸). 겉빛 = 밧줄 (직업 겉빛) · 심지 =
     * 매듭 · 추 (직업 심지)
     */
    static void netFly(ServerLevel level, Vec3 from, Vec3 to, int ticks, double size, Jobs.Job j, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        double life = Math.max(0.05, ticks / 20.0);
        cells(level, "jnet", NET, 0, 4, from, life, 0, false, o.with("dir", len > 1e-3 ? V.scale(d, 1 / len) : V.UP, "speed", len / life, "size", size, "spin",
                Kit.rand() * 360, "fade", o.num("fade", 0.0)), outer(j), inner(j));
    }

    /** 감긴 그물 (rfx_jnet 4 ~ 5 이어 돌림 → 6 ~ 7 끊어져 흩어짐 — 카메라를 봄): at 에 life 초 (자루 꼴 지름 약 size × 1.6 칸) */
    static void netWrap(ServerLevel level, Vec3 at, double size, double life, Jobs.Job j, Opt o) {
        double hold = Math.max(0.1, life - 0.25);
        cells(level, "jnet", NET, 4, 2, at, hold, 6, true, o.with("size", size, "fade", 0.0), outer(j), inner(j));
        Opt tail = o.has("vel") ? Opt.of("vel", o.vec("vel", V.ZERO)) : Opt.empty();
        RuneKit.later((int) Math.round(hold * 20), () -> cells(level, "jnet", NET, 6, 2, at, 0.3, 0, false, tail.with("size", size * 1.05, "fade", 0.35), outer(j), inner(j)));
    }

    /**
     * 폭풍 매 (rfx_jfalcon — 가는 쪽으로 누움, 오른쪽 = 머리): dive 가 아니면 0 ~ 3 날갯짓 (이어 돌림 · 12장/초) · dive 면 4 ~ 5 날개를 접고 내리꽂음. at = 몸 가운데,
     * 날개 끝 사이 약 size × 1.7 칸
     */
    static void falcon(ServerLevel level, Vec3 at, Vec3 dir, double size, boolean dive, double life, Opt o, Jobs.Job j) {
        Vec3 u = V.len(dir) < 1e-3 ? V.UP : V.unit(dir);
        Opt b = o.with("dir", u, "size", size, "fade", o.num("fade", 0.0));
        if (dive) cells(level, "jfalcon", FALCON, 4, 2, at, life, 10, true, b, outer(j), inner(j));
        else cells(level, "jfalcon", FALCON, 0, 4, at, life, 12, true, b, outer(j), inner(j));
    }

    // ------------------------------------------------------------ 0.51.0 암살자 2차 그림 (tools/job_fx_art_adv.py — 재설계안 2판 2026-11-06: 트릭스터 · 피에로)

    /** 장 수: 거울 조각 · 거울 · 깨지는 거울 (2026-11-07 3판 — 육망성 rfx_jhexa · 들불 표식 rfx_jmaw 는 뺌) · 색종이 · 풍선 · 불꽃놀이 · 조명 */
    static final int MIRROR = 6;
    static final int PANE = 4;
    static final int MSHATTER = 8;
    static final int CONFETTI = 6;
    static final int BALLOON = 8;
    static final int FIREWORK = 6;
    static final int SPOT = 4;
    /** 서커스 색종이 · 풍선 · 불꽃놀이의 빛 쌍 (빛 · 심지): 빨강 · 금빛 · 청록 · 분홍 · 보라 · 흰빛 */
    static final double[][][] CIRCUS = {{{0.98, 0.2, 0.28}, {1.0, 0.82, 0.78}}, {{1.0, 0.78, 0.18}, {1.0, 0.97, 0.75}}, {{0.15, 0.85, 0.78}, {0.8, 1.0, 0.96}},
        {{1.0, 0.42, 0.72}, {1.0, 0.88, 0.95}}, {{0.62, 0.38, 1.0}, {0.9, 0.84, 1.0}}, {{0.92, 0.94, 1.0}, {1.0, 1.0, 1.0}}};

    /** 환영이 깨지는 거울 조각 (rfx_jmirror — 카메라를 봄): 0 금 간 빛 · 1 ~ 3 조각이 사방으로 튐 (조각 테 = glow · 면 = core) · 4 ~ 5 흐려짐. 지름 약 size × 2 칸 */
    static void mirror(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jmirror", MIRROR, 0, MIRROR, at, life, 0, false, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360, "fade",
                o.num("fade", 0.25)), glow, core);
    }

    /**
     * 거울 (rfx_jpane — 세워 면이 dir 쪽 · 앞면만 그려지므로 둘레를 도는 거울은 바깥 · 안쪽 두 장, 이어 돌림 — 빛줄기가 거울면을 비스듬히 쓸고 지나감 · 테 장식이 반짝임):
     * 가운데 at · 높이 height 칸 (너비 = 높이 × 0.57)
     */
    static void pane(ServerLevel level, Vec3 at, Vec3 dir, double height, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jpane", PANE, 0, PANE, at, life, 8, true, o.with("dir", V.len(dir) < 1e-3 ? V.UP : V.unit(dir), "size", height / 3.5, "fade", o.num("fade", 0.15)),
                glow, core);
    }

    /**
     * 2026-11-07 깨지는 거울 (rfx_jmshatter — 세워 면이 dir 쪽, rfx_jpane 과 같은 아치 거울): 0 맞은 자리 번쩍 · 짧은 금 → 1 ~ 2 금이 끝까지 뻗고 환히 빛남 → 3 갈라져
     * 튐 → 4 ~ 7 조각이 돌며 바깥으로 날아가 떨어짐 (life 초에 걸쳐). 가운데 at · 거울 높이 height 칸 ({@link #pane} 과 같은 크기 — 칸이 둘레 여유만큼 커서 반 너비 =
     * height / 1.75). 앞면만 그려지므로 둘레 어디서나 보이게 하려면 두 장 (dir · −dir)
     */
    static void mirrorShatter(ServerLevel level, Vec3 at, Vec3 dir, double height, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jmshatter", MSHATTER, 0, MSHATTER, at, life, 0, false, o.with("dir", V.len(dir) < 1e-3 ? V.UP : V.unit(dir), "size", height / 1.75, "fade",
                o.num("fade", 0.2)), glow, core);
    }

    /** 서 있는 불꽃 (rfx_jflame — 이어 돌림): 아래 끝 at 에서 위로 높이 약 size × 2.4 칸 · 색을 정함 */
    static void flame(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        loop(level, "jflame", SwordmasterSkills.FLAME, V.up(at, size * 0.85), life, 14, o.with("size", size, "fade", o.num("fade", 0.15)), glow, core);
    }

    /**
     * 색종이 폭죽 (rfx_jconfetti — 카메라를 봄): 0 번쩍 · 1 ~ 3 네모 조각 · 리본이 돌며 사방으로 튐 · 4 ~ 5 흩날리며 떨어짐. 서커스 빛 셋을 겹쳐 그림 (빛마다 돌린 각이
     * 달라 조각이 섞여 보임). 지름 약 size × 2 칸
     */
    static void confetti(ServerLevel level, Vec3 at, double size, double life, Opt o) {
        int k = (int) (Kit.rand() * CIRCUS.length);
        for (int i = 0; i < 3; i++) {
            double[][] c = CIRCUS[(k + i * 2) % CIRCUS.length];
            cells(level, "jconfetti", CONFETTI, 0, CONFETTI, at, life * (0.9 + 0.1 * i), 0, false, o.with("size", size * (1.0 - 0.08 * i), "spin", Kit.rand() * 360,
                    "fade", o.num("fade", 0.3)), c[0], c[1]);
        }
    }

    /** 풍선 동물 (rfx_jballoon — 카메라를 봄, 이어 돌림 — 둥실 흔들림): kind 0 강아지 · 1 기린. 키 약 size × 2 칸 */
    static void balloon(ServerLevel level, Vec3 at, int kind, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jballoon", BALLOON, kind == 1 ? 2 : 0, 2, at, life, 4, true, o.with("size", size, "fade", o.num("fade", 0.15)), glow, core);
    }

    /** 풍선이 칭칭 감음 (rfx_jballoon 4 ~ 5 — 비틀린 풍선 고리, 이어 돌림): 지름 약 size × 2 칸 */
    static void balloonWrap(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jballoon", BALLOON, 4, 2, at, life, 6, true, o.with("size", size, "fade", o.num("fade", 0.15)), glow, core);
    }

    /** 풍선이 펑 (rfx_jballoon 6 ~ 7 — 터지는 고리 · 고무 조각): 지름 약 size × 2 칸 */
    static void balloonPop(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jballoon", BALLOON, 6, 2, at, life, 0, false, o.with("size", size, "spin", Kit.rand() * 360, "fade", o.num("fade", 0.3)), glow, core);
    }

    /** 불꽃놀이 (rfx_jfirework — 카메라를 봄): 0 번쩍 · 1 ~ 3 빛 구슬이 꼬리를 끌며 둥글게 퍼짐 · 4 ~ 5 버들처럼 처지며 흐려짐. 지름 약 size × 2 칸 */
    static void firework(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jfirework", FIREWORK, 0, FIREWORK, at, life, 0, false, o.with("size", size, "spin", Kit.rand() * 360, "fade", o.num("fade", 0.3)), glow, core);
    }

    static final int MASK = 8;

    /**
     * 2026-11-28 웃는 광대 가면 (el_circus_mask — 카메라를 봄, 칠한 그림만: 사용자 "스타레일의 아하 느낌" — 느낌만, 이름 · 고유 디자인은 쓰지 않음): 0 튀어나옴 (번쩍) ·
     * 1 웃음 · 2 ~ 5 깔깔 (입이 벌어졌다 닫힘 · 좌우로 기울며 들썩) · 6 윙크 · 7 금이 가며 흩어짐. first 장부터 count 장 (loop 면 되풀이). 키 약 size × 2 칸
     */
    static void mask(ServerLevel level, Vec3 at, double size, double life, int first, int count, boolean loop, Opt o) {
        cells(level, "jmask", MASK, first, count, at, life, loop ? 8 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.2)), CIRCUS[0][0], CIRCUS[0][1]);
    }

    /** 가면이 한 번 나타나 깔깔 웃고 터짐 (0 → 7 장, life 초) */
    static void mask(ServerLevel level, Vec3 at, double size, double life, Opt o) {
        mask(level, at, size, life, 0, MASK, false, o);
    }

    /** 조명 (rfx_jspot — 세워 카메라 쪽으로 돎, 이어 돌림): 위에서 내리비추는 빛 원뿔 · 바닥의 밝은 웅덩이 · 떠도는 먼지. 바닥 가운데 at · 높이 height 칸 */
    static void spotlight(ServerLevel level, Vec3 at, double height, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jspot", SPOT, 0, SPOT, V.up(at, height * 0.5), life, 6, true, o.with("size", height / 6, "fade", o.num("fade", 0.3)), glow, core);
    }

    /** 빛 리본 (rfx_jribbon — 땅과 나란히 누움, 이어 돌림): 몸 둘레를 휘감아 도는 리본 고리 (끝이 가늘어지는 두 띠 · 반짝임). 고리 반지름 radius 칸 (= 반 크기 × 0.85) */
    static void ribbon(ServerLevel level, Vec3 center, double radius, Jobs.Job j, double life, double fps, Opt o) {
        loop(level, "jribbon", RIBBON, center, life, fps, o.with("dir", V.UP, "size", radius / 0.85, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360,
                "fade", o.num("fade", 0.3)), outer(j), inner(j));
    }

    static final int RIBBON = 8;

    // ------------------------------------------------------------ 0.51.0 창술사 2차 그림 (tools/job_fx_art_adv.py — 2026-11-06: 스톰 랜서 · 드라군)

    /** 장 수: 바람 소용돌이 · 용의 혼 · 불꽃 덩이 */
    static final int SWIRL = 8;
    static final int DRAGON = 8;
    static final int FIRE = 8;

    /**
     * 바람 소용돌이 (rfx_jswirl — 카메라를 봄): 0 번쩍 → 1 펼쳐짐 → 2 ~ 5 세 갈래 바람 팔 → 6 풀림 → 7 흩어짐, 한 번 (life 초). 도는 빠르기 spinRate (없으면 600 도/초).
     * 팔 끝 반지름 약 size × 0.86 칸
     */
    static void swirl(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jswirl", SWIRL, 0, SWIRL, at, life, 0, false, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360, "spinRate",
                o.num("spinRate", 600), "fade", o.num("fade", 0.25)), glow, core);
    }

    /** 이어 도는 바람 소용돌이 (rfx_jswirl 2 ~ 5 — 이어 돌림): 폭풍의 눈 · 드릴 · 감긴 바람 */
    static void swirlLoop(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jswirl", SWIRL, 2, 4, at, life, 12, true, o.with("size", size, "spin", o.has("spin") ? o.num("spin", 0) : Kit.rand() * 360, "spinRate",
                o.num("spinRate", 600), "fade", o.num("fade", 0.2)), glow, core);
    }

    /**
     * 용의 혼 (rfx_jdragon — 카메라를 봄, 앞뒤가 같은 꼴): 0 생겨남 · 1 다 생김 · 2 ~ 5 날갯짓 (loop 면 이어 돌림) · 6 포효 (머리 위 불) · 7 내리꽂음 (머리가 아래).
     * from · count = 그릴 장, 가슴 at · 날개 끝 사이 약 size × 1.7 칸 (그림 칸 448 의 반 크기 size)
     */
    static void dragon(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(DRAGON - 1, from));
        int n = Math.max(1, Math.min(DRAGON - f, count));
        // 그림의 가슴 (224, 238) 은 칸 가운데보다 14 점 아래 → 가운데를 그만큼 위로
        cells(level, "jdragon", DRAGON, f, n, V.up(at, size * 14 / 224.0), life, loop ? 10 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.2)), glow, core);
    }

    /** 불꽃 덩이 (rfx_jfire — 카메라를 봄, 위 = 솟는 쪽): 0 불붙음 → 1 ~ 3 부풀어 오름 → 4 ~ 6 흩어짐 → 7 불티, 한 번. 지름 약 size × 1.6 칸 */
    static void fire(ServerLevel level, Vec3 at, double size, double life, Opt o, double[] glow, double[] core) {
        cells(level, "jfire", FIRE, 0, FIRE, at, life, 0, false, o.with("size", size, "fade", o.num("fade", 0.2)), glow, core);
    }

    // ------------------------------------------------------------ 0.51.0 사신 2차 그림 (2026-11-06 — 소울 리퍼 · 엑시큐셔너, tools/job_fx_art_adv.py)

    /** 장 수: 처형 표식 (2026-11-07 3판 — 영혼 등불 rfx_jlantern · 망령 단두대 날 rfx_jguillotine 뺌 · 2026-11-14 하늘의 단두대 rfx_jgallows 도 뺌: 3D 단두대) */
    static final int XMARK = 8;
    /** 처형 표식의 획 끝 반지름 (반 크기의 몫) */
    static final double XMARK_R = 0.9;

    /**
     * 처형 표식 (rfx_jxmark — 땅에 누움): 0 ~ 2 붓 획 둘이 그어지며 X 자가 번짐 · 3 ~ 5 맥동 (loop 면 이어 돌림 — 획 둘레의 금빛이 일렁임) · 6 번쩍 (벰) · 7 타 들어가
     * 흐려짐. 획 끝 반지름 = radius 칸, o 의 spin = 땅에서 돌린 각 (도)
     */
    static void xmark(ServerLevel level, Vec3 center, double radius, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(XMARK - 1, from));
        int n = Math.max(1, Math.min(XMARK - f, count));
        cells(level, "jxmark", XMARK, f, n, V.up(center, 0.07), life, loop ? 8 : 0, loop, o.with("dir", V.UP, "size", radius / XMARK_R, "fade", o.num("fade", 0.15)),
                glow, core);
    }

    // ------------------------------------------------------------ 0.51.0 성기사 2차 그림 (2026-11-06 — 썬더로드 · 타이런트, tools/job_fx_art_adv.py)

    /** 장 수: 번개 줄 · 번개 기둥 · 먹구름 · 돌 껍데기 · 거인 왕의 손 · 번개 왕관 */
    static final int ARC = 8;
    static final int PILLAR = 8;
    static final int CLOUD = 8;
    static final int STONE = 8;
    static final int GRIP = 8;
    static final int CROWN = 8;

    /**
     * 번개 줄 (rfx_jarc — 방향으로 누움, 그림 512 × 128 · 줄 끝 = 칸 가로 끝 · 가운데 높이): from → to 를 3.5칸 넘으면 조각으로 (조각마다 굵기 = 조각 길이 / 4 —
     * 조각 끝이 가운데 높이라 이어짐), life 동안 지직임 (0 ~ 3 이어 돌림 — 조각마다 다른 장). o 의 flash 가 있으면 4 ~ 7 (번쩍 → 가지 → 사그라짐) 한 번
     */
    static void arc(ServerLevel level, Vec3 from, Vec3 to, double[] glow, double[] core, double life, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.2) return;
        Vec3 u = V.scale(d, 1 / len);
        int n = Math.max(1, (int) Math.ceil(len / 3.5));
        double step = len / n;
        boolean flash = o.truthy("flash");
        for (int i = 0; i < n; i++) {
            Vec3 c = V.add(from, u, step * (i + 0.5));
            Opt b = o.with("dir", u, "size", step / 2 * 1.03, "fade", o.num("fade", 0.25), "flash", null);
            if (flash) cells(level, "jarc", ARC, 4, 4, c, life, 0, false, b, glow, core);
            else cells(level, "jarc", ARC, 0, 4, c, life, 24, true, b, glow, core);
        }
    }

    /**
     * 번개 기둥 (rfx_jpillar — 세워 카메라 쪽으로 돎, 그림 160 × 640): 0 가는 길잡이 번개가 내려옴 · 1 굵은 기둥이 내리꽂힘 (가장 밝음 · 가지) · 2 땅에 튀는 빛 →
     * 3 ~ 5 지직이는 기둥 (loop 면 이어 돌림) → 6 끊어지며 사그라짐 · 7 남은 불티. 아래 끝이 ground · 높이 height 칸 (너비 height / 4)
     */
    static void pillar(ServerLevel level, Vec3 ground, double height, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(PILLAR - 1, from));
        int n = Math.max(1, Math.min(PILLAR - f, count));
        cells(level, "jpillar", PILLAR, f, n, V.up(ground, height / 2), life, loop ? 14 : 0, loop, o.with("size", height / 8, "fade", o.num("fade", 0.15)), glow, core);
    }

    /**
     * 먹구름 (rfx_jcloud — 카메라를 봄, 그림 384 × 192): 0 ~ 1 모여 듦 · 2 ~ 5 일렁임 (loop 면 이어 돌림 — 빛 칸 = 짙은 구름 몸, 심지 칸 = 속에서 번쩍이는 번개) · 6 ~ 7
     * 흩어짐. 가운데 at · 너비 size × 2 칸 (높이 size 칸)
     */
    static void cloud(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(CLOUD - 1, from));
        int n = Math.max(1, Math.min(CLOUD - f, count));
        cells(level, "jcloud", CLOUD, f, n, at, life, loop ? 8 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.2)), glow, core);
    }

    /**
     * 돌 껍데기 (rfx_jstone — 세워 카메라 쪽으로 돎, 그림 192 × 256): 0 발부터 돌이 차오름 · 1 가슴까지 → 2 ~ 3 다 굳음 (loop 면 이어 돌림 — 빛 칸 = 돌 몸, 심지 칸 = 테의
     * 새벽빛) → 4 금이 가며 금빛이 새어 나옴 → 5 금이 벌어짐 · 빛이 터져 나옴 → 6 ~ 7 조각이 사방으로 흩어짐. 아래 끝이 feet · 높이 height 칸 (너비 height × 0.75)
     */
    static void stone(ServerLevel level, Vec3 feet, double height, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(STONE - 1, from));
        int n = Math.max(1, Math.min(STONE - f, count));
        cells(level, "jstone", STONE, f, n, V.up(feet, height / 2), life, loop ? 6 : 0, loop, o.with("size", height * 0.375, "fade", o.num("fade", 0.15)), glow, core);
    }

    /**
     * 거인 왕의 손 (rfx_jgrip — 카메라를 봄, 그림 256 × 256 · 손 가운데 = 칸 가운데): 0 편 손이 내려옴 · 1 손가락을 오므림 → 2 움켜쥠 (가운데가 빈 주먹 — 쥔 적이 보이게) →
     * 3 ~ 4 쥐어짬 (loop 면 이어 돌림 — 손등의 번개 핏줄 · 새는 핏빛) → 5 내리꽂음 (아래로 끌리는 줄) → 6 ~ 7 보랏빛 연기로 흩어짐. 너비 size × 2 칸
     */
    static void grip(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(GRIP - 1, from));
        int n = Math.max(1, Math.min(GRIP - f, count));
        cells(level, "jgrip", GRIP, f, n, at, life, loop ? 8 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.15)), glow, core);
    }

    /**
     * 번개 왕관 (rfx_jcrown — 카메라를 봄, 그림 192 × 128): 0 ~ 1 불티가 모여 왕관 · 2 ~ 5 뿔 사이를 잇는 번개가 지직임 (loop 면 이어 돌림) · 6 ~ 7 흩어짐. 가운데 at ·
     * 너비 size × 2 칸
     */
    static void crown(ServerLevel level, Vec3 at, double size, int from, int count, double life, boolean loop, Opt o, double[] glow, double[] core) {
        int f = Math.max(0, Math.min(CROWN - 1, from));
        int n = Math.max(1, Math.min(CROWN - f, count));
        cells(level, "jcrown", CROWN, f, n, at, life, loop ? 10 : 0, loop, o.with("size", size, "fade", o.num("fade", 0.15)), glow, core);
    }

    /** 날아가는 혼불 — 색을 정함 (0.51.0 타이런트 강탈의 핏빛 기운): from → to (speed 칸/초), 닿는 틱 */
    static int soulFly(ServerLevel level, Vec3 from, Vec3 to, double speed, double size, double[] glow, double[] core, Opt o) {
        Vec3 d = V.sub(to, from);
        double len = V.len(d);
        if (len < 0.1) return 0;
        double life = Math.max(0.05, len / speed);
        loop(level, "jsoul2", SOUL, from, life, 12, o.with("size", size, "dir", V.scale(d, 1 / len), "speed", len / life, "fade", 0.15), glow, core);
        return Math.max(1, (int) Math.round(life * 20));
    }

    /** 땅에서 솟는 회오리 (rfx_jtwister — 세워 카메라 쪽으로 돎, 이어 돌림): 아래 끝 ground · 높이 약 height 칸 (몸에 붙지 않는 twister) */
    static void twisterAt(ServerLevel level, Vec3 ground, double height, Jobs.Job j, double life, Opt o) {
        Vec3 c = V.up(ground, height * 0.6 - 0.2);
        double a = o.num("alpha", 1);
        loop(level, "jtwister2", TWISTER, c, life, 22, o.with("size", height * 0.34, "alpha", a, "coreAlpha", a * 0.85, "fade", o.num("fade", 0.3)), outer(j), inner(j));
    }
}
