package mmorpg.fabric.vanilla;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mmorpg.core.Hp;
import mmorpg.core.Js;
import mmorpg.core.Runes;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.rune.SkillBar;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-11-08 로드맵 2번 HUD (모드 없는 클라이언트 — 사용자 "다음 작업" · "스킬 Hud로도 표현해주면 안되나"): 모드 HUD (RpgHud · SkillBarHud) 와 같은
 * 그림을 액션바 글자로 그림.
 * <ul>
 * <li>체력 (하트 줄 자리): 하트 · 체력 막대 ("196 / 316") · 25% 아래 빨간 테 깜박임 · 맞으면 깎인 부분이 잠깐 남았다가 줄어듦 · 흡수 (노란 줄)</li>
 * <li>배지 (배고픔 줄 자리): 방어 · Lv · 남은 스탯 포인트</li>
 * <li>스킬 칸 (핫바 양옆 — 액션바는 화면 가운데 기준이라 오른쪽 끝에 붙일 수 없음): 오른쪽 룬 1 ~ 6 (3 × 2), 왼쪽 스킬 키 여섯 (3 + 3 — 2026-11-18
 * 축복의 길 SkillKeys: 위 우 · ⇧우 · ⇧좌, 아래 ⇧⇧ · Q · ⇧Q — 키에 끼운 직업 스킬 · 공용 스킬).
 * 칸마다 모드 그림 (칸 틀 · 등급 / 직업 · 원소 색 테 · 키 상자 — 룬은 번호, 스킬 키는 키 그림: 마우스 · Q · 금빛 화살표 = Shift) · 룬 · 스킬 그림 · 재사용 대기
 * (위에서 덮는 어두운 덮개 + 남은 초 — 아래쪽 가운데 테두리 숫자, 마지막 1초는 노랑).
 * 룬 모드 (F) 면 룬 키 상자는 금색, 잠긴 직업 스킬 · 탈것에 탄 동안은 그림을 어둡게. 화면 너비 424 (GUI) 이상에서 다 보임</li>
 * </ul>
 * 바닐라 하트 · 갑옷 · 배고픔 그림은 팩에서 투명 (VanillaPack — 배고픔은 게임에서 꺼져 있음).
 *
 * <p>그림 (tools/vanilla_hud.py → mmorpg/vanilla/gui/hud — 글꼴 rpg:hud · rpg:hud_r1 · rpg:hud_r2, 세로 자리는 글꼴의 ascent): 액션바 글자의 시작 x =
 * 화면 가운데 − 전체 나아감 / 2. 그림은 서로 겹쳐 그리고 (모든 HUD 글꼴에 자리 옮김 글자가 있음 — 같은 글꼴 · 색은 한 조각으로 이어 보냄) 끝에 처음 자리로
 * 돌아오므로 전체 나아감 = 알림 글자 너비 W → 그림은 가운데 기준 자리 + W / 2 에 둠. 알림 (Notify · 바닐라의 액션바 글자) 은 VanillaPackets 가
 * 가로채서 이 액션바의 글자 줄로 (갈무리 — 너비를 서버가 셈, 3초). 바뀐 것이 있을 때 · 30틱마다 다시 보냄 (바닐라 액션바는 60틱 뒤 사라지고
 * 40틱부터 흐려짐).
 */
public final class VanillaHud {
    private VanillaHud() {}

    static final Identifier FONT = Mmorpg.rpg("hud");
    /** 글자 글꼴 (줄 글꼴과 같은 글자판 — 액션바 글자 줄 기준 칸 위 = 화면 아래 − 75 + d): 막대 글자 · 배지 글자 · 알림 줄 */
    public static final int BAR_D = 29, BADGE_D = 30, MSG_D = 1;
    /** 스킬 칸 줄 (위 · 아래) 의 칸 위 = 화면 아래 − ROW_K (tools/vanilla_hud.py SKILL_ROWS) */
    static final int[] ROW_K = {39, 20};
    static final int[] TEXT_D = {BAR_D, BADGE_D, MSG_D};
    /**
     * 남은 초 숫자 그림 (줄 글꼴의 sec_0 ~ sec_9 · sec_m — 7 × 9, 테두리 1px 포함, 그림 위 = 칸 위 + 8): 너비 · 숫자 사이 (테두리끼리 겹침).
     * 칸 아래쪽 가운데 — 왼쪽 위 키 상자 (8 × 9) 를 가리지 않음 (모드 SkillBarHud 와 같은 자리). CI 42445608056 사진: 가운데에 두면 "12" 의
     * 앞 숫자가 키 상자에 가려 "2" 로 보였음
     */
    static final int SEC_W = 7, SEC_ADV = 6;
    /** 2026-12-24 큰 남은 초 (tools/vanilla_hud.py BIG_DIGITS — 테두리 포함 8 × 12, 테두리 1px 겹쳐 7 씩) */
    static final int BIG_W = 8, BIG_ADV = 7;
    /** 숫자 글꼴 (작은 숫자판 — 칸 위 = 화면 아래 − 75 + d): 키 번호 (칸 위 − 2 = 73 − k), 줄마다 */
    static final int[] NUM_D = {73 - ROW_K[0], 73 - ROW_K[1]};
    /** 칸 크기 · 칸 사이 (칸 + 1) · 룬 칸 왼쪽 끝 (가운데 + RUNE_X) · 직업 칸 오른쪽 끝 (가운데 − JOB_RIGHT) */
    static final int SLOT = 18, PITCH = 19, RUNE_X = 137, JOB_RIGHT = 137;
    /** 알림을 보여 주는 틱 (바닐라 액션바와 같음) */
    static final int MSG_TICKS = 60;
    /** 바뀐 것이 없어도 다시 보내는 틱 */
    static final int KEEP = 30;
    /** 채움 최대 너비 (tools/vanilla_hud.py FILL_W) */
    static final int FILL_W = 94;
    static final int WHITE = 0xFFFFFF, GRAY = 0xAAAAAA, GOLD = 0xFFCC52, YELLOW = 0xFFE066, ABSORB = 0xFFD24A,
            TRAIL = 0xD4A86A, // 깎인 부분: 크림색은 흰 글자가 묻힘 (CI 42441254551 사진) → 어두운 살구색
            KEY_ON = 0xFFD678, KEY_OFF = 0x9A9CB4, DIM = 0x5A5A66, EMPTY_EDGE = 0x4A4C60,
            KEY_LABEL = 0xE8EAF4; // 스킬 키 그림 (그림에 금빛 화살표가 있어 거의 흰색으로)

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
    /** 사람 → 재사용 대기 (이름 → {끝나는 틱, 전체 틱}) — SkillBarNet.cooldown (룬 = 룬 id, 직업 = "job:" + 스킬 id) */
    private static final Map<UUID, Map<String, long[]>> COOLDOWNS = new ConcurrentHashMap<>();
    /** 이 HUD 가 보내는 액션바는 VanillaPackets 가 가로채지 않음 */
    private static final ThreadLocal<Boolean> SENDING = ThreadLocal.withInitial(() -> false);
    /** 이름 → {글자, 나아감} (체력 그림: rpg:hud, 스킬 칸 그림: 줄 글꼴 rpg:hud_r1 · rpg:hud_r2 — 글자는 같음) */
    private static Map<String, String[]> glyphs;
    private static Map<String, String[]> skillGlyphs;
    private static int[] strips = {64, 32, 16, 8, 4, 2, 1};
    private static int[] lvWidths = {34, 38, 42, 46};

    /** 한 사람의 HUD 상태 (깎인 부분 · 알림 · 마지막으로 보낸 것) */
    static final class State {
        float trail = -1;
        float last = -1;
        int hold;
        String msg = "";
        long msgUntil;
        long sent = -1000;
        String key = "";
    }

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) tick(sp);
        });
        mmorpg.fabric.RpgLeave.register((handler, server) -> {
            STATES.remove(handler.player.getUUID());
            COOLDOWNS.remove(handler.player.getUUID());
            READY.remove(handler.player.getUUID());
        });
    }

    /** 이 사람에게 HUD 를 그릴지 (모드 없는 클라이언트 · 생존 · 모험 · 살아 있음 · 룬 뽑기 연출 중이 아님) */
    public static boolean active(ServerPlayer sp) {
        return sp != null && !sp.isRemoved() && VanillaClients.isVanilla(sp) && !sp.isSpectator() && !sp.isCreative() && sp.isAlive()
                && !GachaCinematic.active(sp) && !Cutscene.watching(sp);
    }

    /**
     * VanillaPackets: 액션바로 가는 글자 (알림 · 상태 줄 · 바닐라 것). HUD 를 그리는 사람이면 알림 줄로 넣고 HUD 와 합친 패킷을 돌려줌 (바꿔 보냄),
     * 아니면 null (그대로).
     */
    public static Packet<?> overlay(ServerPlayer sp, Component text) {
        if (SENDING.get() || !active(sp)) return null;
        State st = STATES.computeIfAbsent(sp.getUUID(), k -> new State());
        st.msg = text == null ? "" : text.getString();
        st.msgUntil = Tasks.now() + MSG_TICKS;
        return packet(sp, st, true);
    }

    /**
     * 재사용 대기 (SkillBarNet.cooldown — 모드 없는 클라이언트도): 이름 = 룬 id · "job:" + 직업 스킬 id, "*" = 룬 재사용 대기를 모두 지움.
     * left 0 = 끝 (덮개를 걷음)
     */
    public static void cooldown(ServerPlayer sp, String name, int left, int total) {
        if (sp == null || name == null || !VanillaClients.isVanilla(sp)) return;
        Map<String, long[]> m = COOLDOWNS.computeIfAbsent(sp.getUUID(), k -> new ConcurrentHashMap<>());
        if (name.equals("*")) { // 룬 재사용 대기만 (직업 · 공용 스킬은 그대로)
            m.keySet().removeIf(k -> !k.startsWith(JobSkills.CD_PREFIX) && !k.startsWith(mmorpg.fabric.job.CommonSkills.CD_PREFIX));
            return;
        }
        if (left <= 0) m.remove(name);
        else m.put(name, new long[]{Tasks.now() + left, Math.max(left, total)});
    }

    /** 시험 · 사진: 지금 보이는 알림 글자 */
    public static String message(ServerPlayer sp) {
        State st = STATES.get(sp.getUUID());
        return st == null || st.msgUntil <= Tasks.now() ? "" : st.msg;
    }

    /** 시험: 이름의 남은 재사용 대기 (틱, 없으면 0) — HUD 가 아는 값 */
    public static long cooldownLeft(ServerPlayer sp, String name) {
        Map<String, long[]> m = COOLDOWNS.get(sp.getUUID());
        long[] c = m == null ? null : m.get(name);
        return c == null ? 0 : Math.max(0, c[0] - Tasks.now());
    }

    static void tick(ServerPlayer sp) {
        if (!active(sp)) {
            State st = STATES.get(sp.getUUID());
            if (st != null) {
                st.trail = st.last = -1;
                st.key = "";
            }
            return;
        }
        State st = STATES.computeIfAbsent(sp.getUUID(), k -> new State());
        float max = sp.getMaxHealth();
        float ratio = max > 0 ? Math.max(0, Math.min(1, sp.getHealth() / max)) : 0;
        if (st.last < 0 || st.trail < ratio) st.trail = ratio;
        if (ratio < st.last - 1e-4) st.hold = 10;
        st.last = ratio;
        if (st.hold > 0) st.hold--;
        else if (st.trail > ratio) st.trail = Math.max(ratio, st.trail - 0.02F);
        Packet<?> p = packet(sp, st, false);
        if (p == null) return;
        SENDING.set(true);
        try {
            sp.connection.send(p);
        } finally {
            SENDING.set(false);
        }
    }

    /** 스킬 칸 하나 (그릴 것): 그림 이름 (없으면 null = 빈 칸) · 테 색 · 그림 색 · 덮개 줄 수 (0 ~ 16) · 남은 초 (0 = 없음) */
    record Slot(String icon, int edge, int tint, int cover, int secs) {
        String key() {
            return icon + "," + Integer.toHexString(edge) + "," + Integer.toHexString(tint) + "," + cover + "," + secs;
        }
    }

    /** 이번 HUD 액션바 — 바뀐 것이 없고 KEEP 틱이 안 지났으면 null (force = 알림이 새로 옴) */
    static Packet<?> packet(ServerPlayer sp, State st, boolean force) {
        long now = Tasks.now();
        float hp = sp.getHealth();
        float max = sp.getMaxHealth();
        float ratio = max > 0 ? Math.max(0, Math.min(1, hp / max)) : 0;
        int pct = Math.max(0, Math.min(100, (int) Math.floor(ratio * 100)));
        if (hp > 0 && pct == 0) pct = 1;
        int fill = Math.round(FILL_W * pct / 100F);
        int trailW = st.trail > ratio ? Math.round(FILL_W * st.trail) : 0;
        float absorb = sp.getAbsorptionAmount();
        int absorbW = absorb > 0 && max > 0 ? Math.min(FILL_W, Math.round(FILL_W * absorb / max)) : 0;
        boolean warn = pct > 0 && pct < 26 && (now / 10) % 2 == 0;
        // 2026-12-23 보이는 단위 (core Units — "42,500 / 42,500"), 보호막은 짧게 ("+5.0k" — 막대 너비 94 안에). 2026-12-24 이 사람 레벨의 단위 (1렙 "20 / 20")
        String hpText = mmorpg.fabric.UnitLevels.at(sp, () -> Hp.hpNumber(!sp.isAlive(), hp));
        String maxText = mmorpg.core.Units.on()
                ? mmorpg.fabric.UnitLevels.at(sp, () -> " / " + mmorpg.core.Units.text(max, Js.str(Js.round(max * 10) / 10.0))
                        + (absorb > 0 ? " +" + (mmorpg.core.Units.hp(absorb) < 1000 ? mmorpg.core.Units.text(absorb, "") : VanillaGui.compact(mmorpg.core.Units.round(absorb))) : ""))
                : " / " + Js.str(Js.round(max * 10) / 10.0) + (absorb > 0 ? " +" + Js.str(Js.round(absorb * 10) / 10.0) : "");
        // 2026-12-04 갑옷 개편: 방어 숫자 = RPG 방어력 (갑옷 기본 방어력 + 방어력 옵션 — ArmorSystem)
        int armor = mmorpg.core.ArmorGear.enabled() ? (int) Math.min(999, Math.round(mmorpg.fabric.gear.ArmorSystem.defense(sp))) : Math.min(99, sp.getArmorValue());
        RpgData d = RpgData.of(sp);
        int level = Math.min(999, Math.max(d.lvmax(), sp.experienceLevel));
        int points = d.point();
        String msg = st.msgUntil > now ? st.msg : "";
        VanillaInput.Mode mode = VanillaInput.mode(sp);
        Slot[] runes = runeSlots(sp, now);
        Slot[] jobs = keySlots(sp, now);
        List<VanillaPartyHud.Frame> party = VanillaPartyHud.frames(sp); // 2026-12-03 파티 창
        StringBuilder key = new StringBuilder().append(fill).append('|').append(trailW).append('|').append(absorbW).append('|').append(warn).append('|')
                .append(hpText).append(maxText).append('|').append(armor).append('|').append(level).append('|').append(points).append('|').append(mode)
                .append('|').append(msg);
        for (Slot s : runes) key.append('|').append(s.key());
        for (Slot s : jobs) key.append('|').append(s.key());
        for (VanillaPartyHud.Frame f : party) key.append("|p").append(f.key());
        // 2026-12-24 경험치 줄 (사용자 "바닐라 레벨 창 말고 인벤토리 아래에 줄로") — 채운 너비 (256 중) · 퍼센트 (한 자리)
        boolean maxed = mmorpg.core.Leveling.atMax(sp.experienceLevel);
        float prog = maxed ? 1F : Math.max(0F, Math.min(1F, sp.experienceProgress));
        int expFill = Math.round(EXPL_W * prog);
        String expPct = maxed ? "MAX" : String.format(java.util.Locale.ROOT, "%.1f%%", Math.floor(prog * 1000) / 10.0);
        key.append("|x").append(expFill).append(expPct);
        // 2026-12-27 낚시 손맛 게이지 · 채집 막대 · 입질 (화면 가운데 — VanillaFishHud · 셰이더 rpgFishGauge)
        VanillaFishHud.Frame fish = VanillaFishHud.frame(sp);
        if (fish != null) key.append("|f").append(fish.key());
        String k = key.toString();
        if (!force && k.equals(st.key) && now - st.sent < KEEP) return null;
        st.key = k;
        st.sent = now;
        return new ClientboundSetActionBarTextPacket(build(fill, trailW, absorbW, warn, hpText, maxText, armor, level, points, mode, runes, jobs, msg, party,
                expFill, maxed ? EXP_MAX : EXP_GOLD, expPct, fish));
    }

    /**
     * 2026-12-24 화면 맨 아래 경험치 줄 (사용자 "레벨 UI 개선 필요 바닐라 레벨 창 말고 인벤토리 아래에 줄로 표현" — tools/exp_line.py · 셰이더 text.vsh rpgExpLine):
     * 글꼴 rpg:expl — 바탕 U+E780 (256 × 4) · 흰 조각 U+E781 ~ (1 · 2 · 4 … 128 × 3). 가운데 오른쪽 EXPL_X 에 그리면 셰이더가 화면 너비 전체로 늘려 맨 아래에 붙임.
     * 바닐라 경험치 막대 그림은 투명 (VanillaPack) · 레벨 숫자는 0 으로 보냄 (VanillaPackets — 초록 숫자가 안 나옴)
     */
    static final Identifier EXPL = Mmorpg.rpg("expl");
    static final int EXPL_X = 4000, EXPL_W = 256;
    static final char EXPL_FIRST = '\uE780';
    static final int[] EXPL_STRIPS = {128, 64, 32, 16, 8, 4, 2, 1};
    static final int EXP_GOLD = 0xFFC94A, EXP_MAX = 0xC79BFF, EXP_PCT = 0xE8D9A8;

    static void expLine(Line l, int base, int fill, int rgb) {
        if (fill < 0) return;
        l.raw(EXPL, base + EXPL_X, String.valueOf(EXPL_FIRST), EXPL_W + 1, WHITE, 0);
        int x = 0;
        for (int w : EXPL_STRIPS) {
            while (Math.min(fill, EXPL_W) - x >= w) {
                char ch = (char) (EXPL_FIRST + 1 + Integer.numberOfTrailingZeros(w));
                l.raw(EXPL, base + EXPL_X + x, String.valueOf(ch), w + 1, rgb, 0);
                x += w;
            }
        }
    }

    /** 룬 칸 8 (SkillBar): 그림 = 룬 그림 (아이템 모델 이름 — 룬 텍스처와 같음), 테 = 등급 색 (모드 SkillBarHud.gradeColor) */
    static Slot[] runeSlots(ServerPlayer sp, long now) {
        Slot[] out = new Slot[SkillBar.SIZE];
        boolean riding = sp.isPassenger();
        for (int i = 0; i < SkillBar.SIZE; i++) {
            ItemStack st = SkillBar.get(sp, i);
            Runes.Rune r = st.isEmpty() ? null : RuneItems.runeOf(st);
            if (r == null) {
                out[i] = new Slot(null, EMPTY_EDGE, WHITE, 0, 0);
                continue;
            }
            Identifier model = st.get(DataComponents.ITEM_MODEL);
            String icon = "rune:" + (model != null ? model.getPath() : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath());
            int[] cd = cover(sp, r.id(), now);
            out[i] = new Slot(icon, flash(sp, r.id(), cd, gradeColor(r.grade()), now), riding ? DIM : WHITE, cd[0], cd[1]);
        }
        return out;
    }

    /**
     * 2026-11-18 스킬 키 여섯 (SkillKeys — 키 차례): 직업 스킬 칸 → 직업 스킬 그림 · 직업 색 테 · 잠기면 어둡게, 공용 스킬 → 공용 스킬 그림 (job_skill/common_&lt;id&gt;) ·
     * 그 나무 원소 색 테, 빈 키 → 빈 칸
     */
    static Slot[] keySlots(ServerPlayer sp, long now) {
        mmorpg.fabric.job.SkillKeys.Key[] keys = mmorpg.fabric.job.SkillKeys.Key.values();
        String[] binds = mmorpg.fabric.job.SkillKeys.binds(sp);
        Slot[] out = new Slot[keys.length];
        JobSkills.Header h = JobSkills.header.apply(sp);
        int color = h == null ? EMPTY_EDGE : h.colorA() & 0xFFFFFF;
        boolean riding = sp.isPassenger();
        for (int i = 0; i < keys.length; i++) {
            String what = binds[i];
            if (what.equals(mmorpg.fabric.job.SkillKeys.COMMON)) {
                String id = mmorpg.fabric.job.CommonSkills.equipped(sp);
                mmorpg.core.StatTree.Skill k = id == null ? null : mmorpg.core.StatTree.skill(id);
                if (k == null) {
                    out[i] = new Slot(null, EMPTY_EDGE, WHITE, 0, 0);
                    continue;
                }
                int[] cd = cover(sp, mmorpg.fabric.job.CommonSkills.CD_PREFIX + id, now);
                int edge = flash(sp, mmorpg.fabric.job.CommonSkills.CD_PREFIX + id, cd, elementEdge(k.stat()), now);
                out[i] = new Slot("job:" + commonIcon(id), edge, riding || !mmorpg.fabric.job.JobSystem.armed(sp) ? DIM : WHITE, cd[0], cd[1]); // 2026-12-27 맨손이면 흐리게
                continue;
            }
            JobSkills.Skill s = what.isEmpty() ? null : JobSkills.skill(sp, what.charAt(1) - '1');
            if (s == null) {
                out[i] = new Slot(null, EMPTY_EDGE, WHITE, 0, 0);
                continue;
            }
            // 2026-12-24 레벨 · 기억으로 잠긴 직업 스킬은 칸에 보이지 않음 (하나씩 깨어남 — JobSystem.awake · 사용자 "하나씩 풀릴때 마다 직업 스킬 하나씩 추가")
            if (!mmorpg.fabric.job.JobSystem.awake(sp, s)) {
                out[i] = new Slot(null, EMPTY_EDGE, WHITE, 0, 0);
                continue;
            }
            String lock = s.lock(sp);
            boolean locked = lock != null && !lock.isEmpty();
            // 2026-12-27 잠깐 막힘 (맨손 · 마을) 은 재사용 대기 덮개를 그대로 보임
            boolean brief = mmorpg.fabric.job.JobSystem.WEAPON.equals(lock) || mmorpg.fabric.job.JobSystem.TOWN.equals(lock);
            int[] cd = locked && !brief ? new int[]{0, 0} : cover(sp, JobSkills.CD_PREFIX + s.id(), now);
            int edge = locked ? color : flash(sp, JobSkills.CD_PREFIX + s.id(), cd, color, now);
            out[i] = new Slot("job:" + VanillaInput.iconId(s.id()), edge, locked || riding ? DIM : WHITE, cd[0], cd[1]);
        }
        return out;
    }

    /** 공용 스킬 그림 이름 (직업 스킬 그림과 같은 곳 — tools/common_skill_icons.py: job_skill/common_&lt;id&gt;.png) */
    public static String commonIcon(String id) {
        return "common_" + VanillaInput.iconId(id);
    }

    /** 공용 스킬 칸 테: 그 나무 원소 색 (스탯 트리 창 색 — 힘 불 주황 · 민첩 번개 노랑 · 마력 얼음 하늘빛 · 체력 바위 호박빛) */
    static int elementEdge(String stat) {
        return switch (stat == null ? "" : stat) {
            case "dex" -> 0xFFD84A;
            case "int" -> 0x7FD4FF;
            case "vit" -> 0xE0A050;
            default -> 0xFF7A2E;
        };
    }

    /** 재사용 대기 덮개 {줄 수 1 ~ 16 (0 = 없음), 남은 초 (올림)} */
    static int[] cover(ServerPlayer sp, String name, long now) {
        Map<String, long[]> m = COOLDOWNS.get(sp.getUUID());
        long[] c = m == null ? null : m.get(name);
        if (c == null) return new int[]{0, 0};
        long left = c[0] - now;
        if (left <= 0) {
            m.remove(name);
            return new int[]{0, 0};
        }
        int rows = (int) Math.max(1, Math.min(16, Math.ceil(16.0 * left / Math.max(1, c[1]))));
        return new int[]{rows, (int) Math.ceil(left / 20.0)};
    }

    /** 2026-12-24 다시 쓸 수 있게 된 틱 (사람 · 칸 이름 — 칸 테가 잠깐 밝게 빛남, READY_FLASH 틱) */
    private static final Map<UUID, Map<String, Long>> READY = new ConcurrentHashMap<>();
    static final int READY_FLASH = 12;
    static final int READY_EDGE = 0xFFF1A8;

    /** 재사용 대기가 끝난 칸이면 READY_FLASH 틱 동안 밝은 테 (아니면 edge 그대로) — cover 를 부른 뒤 */
    static int flash(ServerPlayer sp, String name, int[] cd, int edge, long now) {
        Map<String, Long> m = READY.computeIfAbsent(sp.getUUID(), k -> new ConcurrentHashMap<>());
        if (cd[0] > 0) {
            m.put(name, -1L); // 대기 중 (끝나면 빛남)
            return edge;
        }
        Long at = m.get(name);
        if (at == null) return edge;
        if (at < 0) {
            m.put(name, now);
            at = now;
        }
        if (now - at < READY_FLASH) return ((now - at) / 3) % 2 == 0 ? READY_EDGE : 0xFFFFFF;
        m.remove(name);
        return edge;
    }

    /** 등급 색 (모드 SkillBarHud.gradeColor 와 같음) */
    static int gradeColor(String grade) {
        return switch (grade == null ? "" : grade) {
            case "rare" -> 0x4C8BFF;
            case "noble" -> 0xB66CFF;
            case "hero" -> 0xFF9A2E;
            case "transcend" -> 0xFF4A3D;
            default -> 0xC8C8C8;
        };
    }

    /** HUD 글자 (가운데 기준 자리 → + W / 2) + 알림 글자 */
    static Component build(int fill, int trailW, int absorbW, boolean warn, String hpText, String maxText, int armor, int level, int points,
                           VanillaInput.Mode mode, Slot[] runes, Slot[] jobs, String msg) {
        return build(fill, trailW, absorbW, warn, hpText, maxText, armor, level, points, mode, runes, jobs, msg, List.of(), -1, 0, "", null);
    }

    static Component build(int fill, int trailW, int absorbW, boolean warn, String hpText, String maxText, int armor, int level, int points,
                           VanillaInput.Mode mode, Slot[] runes, Slot[] jobs, String msg, List<VanillaPartyHud.Frame> party, int expFill, int expRgb, String expPct,
                           VanillaFishHud.Frame fish) {
        String m = drawableKeep(msg);
        int base = VanillaGui.width(m) / 2;
        Line l = new Line();
        // 체력 (왼쪽 — 하트 줄 자리)
        l.glyph(FONT, base - 123, "hp_icon", WHITE);
        l.glyph(FONT, base - 109, "hp_frame", WHITE);
        if (trailW > fill) l.strip(base - 108 + fill, trailW - fill, "trail", TRAIL);
        if (fill > 0) l.glyph(FONT, base - 108, "fill_" + Math.min(FILL_W, fill), WHITE);
        if (absorbW > 0) l.strip(base - 108, absorbW, "absorb", ABSORB);
        if (warn) l.glyph(FONT, base - 111, "hp_warn", WHITE);
        int tw = VanillaGui.width(hpText) + VanillaGui.width(maxText);
        int tx = base - 61 - tw / 2;
        l.text(textFont(BAR_D), tx, hpText, WHITE);
        l.text(textFont(BAR_D), tx + VanillaGui.width(hpText), maxText, GRAY);
        // 방어 · 레벨 · 포인트 (오른쪽 — 배고픔 줄 자리)
        l.glyph(FONT, base + 12, "armor_badge", WHITE);
        l.glyph(FONT, base + 15, "armor_icon", WHITE);
        String armorText = String.valueOf(armor);
        l.text(textFont(BADGE_D), base + 26, armorText, WHITE);
        String lv = String.valueOf(level);
        int need = Math.max(34, 8 + VanillaGui.width("Lv") + 2 + VanillaGui.width(lv));
        int lw = lvWidths[lvWidths.length - 1];
        for (int w : lvWidths) {
            if (w >= need) {
                lw = w;
                break;
            }
        }
        // 2026-12-04 방어력이 세 자리면 레벨 칸을 그만큼 오른쪽으로 (두 자리까지는 그대로)
        int lx = base + 44 + Math.max(0, VanillaGui.width(armorText) - VanillaGui.width("99"));
        l.glyph(FONT, lx, "lv_badge_" + lw, WHITE);
        l.text(textFont(BADGE_D), lx + 4, "Lv", GOLD);
        l.text(textFont(BADGE_D), lx + 6 + VanillaGui.width("Lv"), lv, WHITE);
        int qx = lx + lw + 3;
        if (expPct != null && !expPct.isEmpty()) { // 2026-12-24 경험치 퍼센트 (레벨 배지 오른쪽 — 줄은 화면 맨 아래)
            l.text(textFont(BADGE_D), qx, expPct, expRgb == EXP_MAX ? EXP_MAX : EXP_PCT);
            qx += VanillaGui.width(expPct) + 4;
        }
        if (points > 0) {
            l.glyph(FONT, qx, "point", WHITE);
            l.text(textFont(BADGE_D), qx + 17, "+" + points, YELLOW);
        }
        // 스킬 칸: 오른쪽 룬 1 ~ 6 (3 × 2 — 2026-12-28 룬 칸 여섯: 왼쪽 스킬 키 여섯과 같은 모양) · 왼쪽 스킬 키 여섯 (위 우 · ⇧우 · ⇧좌, 아래 ⇧⇧ · Q · ⇧Q)
        for (int i = 0; i < runes.length; i++) {
            slot(l, base + RUNE_X + (i % 3) * PITCH, i / 3, String.valueOf(i + 1), runes[i], false, mode == VanillaInput.Mode.RUNE);
        }
        mmorpg.fabric.job.SkillKeys.Key[] keys = mmorpg.fabric.job.SkillKeys.Key.values();
        for (int i = 0; i < jobs.length; i++) {
            slot(l, base - JOB_RIGHT - 3 * PITCH + 1 + (i % 3) * PITCH, i / 3, "key_" + keys[i].id, jobs[i], true, false);
        }
        // 2026-12-03 파티 창 (가운데에서 아주 왼쪽에 그리면 셰이더가 화면 왼쪽 가장자리 가운데로 옮김 — VanillaPartyHud)
        VanillaPartyHud.draw(l, base, party);
        // 2026-12-24 경험치 줄 (가운데에서 아주 오른쪽 — 셰이더가 화면 맨 아래 전체 너비로)
        expLine(l, base, expFill, expRgb);
        // 2026-12-27 낚시 게이지 · 채집 막대 (가운데에서 더 오른쪽 — 셰이더가 화면 가운데 조준점 아래로)
        if (fish != null) VanillaFishHud.draw(l, base, fish);
        // 알림 줄 (처음 자리부터 — 가운데 맞춤)
        l.move(0);
        if (!m.isEmpty()) l.text(textFont(MSG_D), 0, m, WHITE);
        return l.build();
    }

    /** 칸 하나: 틀 · 테 · 그림 · 덮개 · 남은 초 · 키 상자 (룬 = 상자 + 번호 label, 스킬 키 = 키 그림 label "key_…") (x = 칸 왼쪽, row 0 = 위 줄) */
    private static void slot(Line l, int x, int row, String label, Slot s, boolean job, boolean on) {
        Identifier f = Mmorpg.rpg(row == 0 ? "hud_r1" : "hud_r2");
        l.skill(f, x, job ? "job_frame" : "skill_frame", WHITE);
        if (s.icon() != null) l.skill(f, x + 1, s.icon(), s.tint());
        if (s.cover() > 0) l.skill(f, x + 1, "cover_" + s.cover(), WHITE);
        l.skill(f, x, job ? "job_edge" : "skill_edge", s.edge());
        if (s.secs() > 0 && s.secs() <= 99) {
            // 2026-12-24 큰 남은 초 (사용자 "직업 스킬 쿨타임 더 보기 편하게"): 칸 가운데 굵은 숫자 (secb — 8 × 12), 키 상자는 대기 동안 숨김 (가려지지 않게)
            String t = String.valueOf(s.secs());
            int sx = x + (SLOT - (BIG_ADV * (t.length() - 1) + BIG_W)) / 2;
            int rgb = s.secs() <= 1 ? YELLOW : WHITE;
            for (int i = 0; i < t.length(); i++) l.skill(f, sx + i * BIG_ADV, "secb_" + t.charAt(i), rgb);
            return;
        }
        if (s.secs() > 0) { // 남은 초 (100초 넘게): 아래쪽 가운데 테두리 숫자 (분)
            String t = secsText(s.secs());
            int sx = x + (SLOT - (SEC_ADV * (t.length() - 1) + SEC_W)) / 2;
            for (int i = 0; i < t.length(); i++) l.skill(f, sx + i * SEC_ADV, "sec_" + t.charAt(i), WHITE);
        }
        if (label.startsWith("key_")) { // 스킬 키: 키 그림 (마우스 · Q · 금빛 화살표 = Shift — tools/vanilla_hud.py)
            l.skill(f, x - 1, label, KEY_LABEL);
            return;
        }
        l.skill(f, x - 1, "key", on ? KEY_ON : KEY_OFF);
        l.text(numFont(73 - ROW_K[row]), x + 1, label, on ? KEY_ON : KEY_OFF);
    }

    /** 남은 초 글자 (칸에 두 자리까지): 99 초까지 그대로, 그 위는 분 (올림 · "2m" — 9m 까지) */
    static String secsText(int secs) {
        if (secs <= 99) return String.valueOf(Math.max(0, secs));
        return Math.min(9, (secs + 59) / 60) + "m";
    }

    static Identifier textFont(int d) {
        return Mmorpg.rpg("hud_t" + d);
    }

    static Identifier numFont(int d) {
        return Mmorpg.rpg("hud_n" + d);
    }

    /**
     * 액션바 한 줄 만들기 (처음 자리 = 0). 같은 글꼴 · 색이 이어지면 한 조각으로 (모든 HUD 글꼴에 자리 옮김 글자 U+F801 ~ · U+F811 ~ 가 있음 —
     * VanillaPack) — 조각 수 · 패킷 크기를 줄임.
     */
    static final class Line {
        final MutableComponent root = Component.empty().withStyle(Style.EMPTY.withColor(WHITE));
        int cursor;
        private Identifier font;
        private int color;
        /** 2026-12-03 그림자 색 (null = 바닐라 그대로 — 파티 창: 그림 조각은 0 (없음), 글자는 어두운 색) */
        private Integer shadow;
        private final StringBuilder run = new StringBuilder();

        private void flush() {
            if (run.length() == 0) return;
            Style st = Style.EMPTY.withFont(new FontDescription.Resource(font)).withColor(color);
            if (shadow != null) st = st.withShadowColor(shadow);
            root.append(Component.literal(run.toString()).withStyle(st));
            run.setLength(0);
        }

        private void use(Identifier f, int rgb) {
            use(f, rgb, null);
        }

        private void use(Identifier f, int rgb, Integer sh) {
            if (f.equals(font) && rgb == color && java.util.Objects.equals(sh, shadow)) return;
            flush();
            font = f;
            color = rgb;
            shadow = sh;
        }

        /** 2026-12-03 글자 하나 (나아감 adv 를 아는 그림 — 파티 창) */
        void raw(Identifier f, int x, String ch, int adv, int rgb, int sh) {
            use(f, rgb, sh);
            move(x);
            run.append(ch);
            cursor += adv;
        }

        /** 2026-12-03 글자 (그림자 색을 정함 — 파티 창) */
        void text(Identifier f, int x, String s, int rgb, int sh) {
            if (s == null || s.isEmpty()) return;
            String t = drawableKeep(s);
            use(f, rgb, sh);
            move(x);
            run.append(t);
            String path = f.getPath();
            cursor += numFontPath(path) ? VanillaGui.numWidth(t) : VanillaGui.width(t);
            if (t.indexOf('§') >= 0) {
                flush();
                font = null;
            }
        }

        /** 2026-12-03 글자가 아닌 조각 (글자 속 플레이어 머리 — 나아감 adv) */
        void object(int x, Component obj, int adv, int rgb, int sh) {
            move(x);
            flush();
            root.append(obj.copy().withStyle(Style.EMPTY.withColor(rgb).withShadowColor(sh)));
            font = null;
            cursor += adv;
        }

        void move(int x) {
            if (x == cursor) return;
            if (font == null) use(FONT, WHITE);
            run.append(VanillaGui.spaces(x - cursor));
            cursor = x;
        }

        void glyph(Identifier f, int x, String name, int rgb) {
            put(f, x, glyphs().get(name), rgb);
        }

        void skill(Identifier f, int x, String name, int rgb) {
            glyphs();
            put(f, x, skillGlyphs.get(name), rgb);
        }

        private void put(Identifier f, int x, String[] g, int rgb) {
            if (g == null) return;
            use(f, rgb);
            move(x);
            run.append(g[0]);
            cursor += Integer.parseInt(g[1]);
        }

        /** 흰 조각 (trail · absorb — 1 · 2 · 4 … 64) 으로 너비 w 를 채움 (조각마다 나아감 = 너비 + 1 이라 1 씩 되돌림) */
        void strip(int x, int w, String kind, int rgb) {
            int at = x;
            int left = w;
            for (int s : strips) {
                while (left >= s) {
                    glyph(FONT, at, kind + "_" + s, rgb);
                    at += s;
                    left -= s;
                }
            }
        }

        /** 글자 (§ 서식이 있으면 그 조각을 끝냄 — 뒤 그림에 색이 번지지 않게) */
        void text(Identifier f, int x, String s, int rgb) {
            if (s == null || s.isEmpty()) return;
            String t = drawableKeep(s);
            use(f, rgb);
            move(x);
            run.append(t);
            cursor += numFontPath(f.getPath()) ? VanillaGui.numWidth(t) : VanillaGui.width(t);
            if (t.indexOf('§') >= 0) {
                flush();
                font = null;
            }
        }

        Component build() {
            flush();
            return root;
        }

        /** 숫자판 글꼴 (갈무리7 — 너비는 numWidth): HUD · 파티 창 · 2026-12-22 보스 체력바 (boss_n&lt;d&gt;) */
        static boolean numFontPath(String path) {
            return path.startsWith("hud_n") || path.startsWith("party_n") || path.startsWith("boss_n") || path.startsWith("quest_n");
        }
    }

    /** 글자판에 없는 글자는 빈칸으로 (§ 서식은 그대로 — 색, 굵게 · 뒤섞기는 뺌: 나아감이 바뀌어 가운데가 어긋남) */
    static String drawableKeep(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            if (cp == '§' && i + 1 < s.length()) {
                char f = Character.toLowerCase(s.charAt(i + 1));
                if (f != 'l' && f != 'k') out.append('§').append(s.charAt(i + 1));
                i += 2;
                continue;
            }
            out.append(VanillaGui.drawable(new String(Character.toChars(cp))));
            i += Character.charCount(cp);
        }
        return out.toString();
    }

    /** 그림 글자 표 (hud.json glyphs · skill_glyphs — 이름 → {글자, 나아감}) */
    private static synchronized Map<String, String[]> glyphs() {
        if (glyphs != null) return glyphs;
        Map<String, String[]> m = new HashMap<>();
        Map<String, String[]> sk = new HashMap<>();
        try (InputStream in = VanillaHud.class.getResourceAsStream("/mmorpg/vanilla/gui/hud/hud.json")) {
            if (in != null) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                read(o.getAsJsonObject("glyphs"), m);
                if (o.has("skill_glyphs")) read(o.getAsJsonObject("skill_glyphs"), sk);
                if (o.has("strips")) {
                    List<Integer> s = new java.util.ArrayList<>();
                    for (com.google.gson.JsonElement x : o.getAsJsonArray("strips")) s.add(x.getAsInt());
                    s.sort(java.util.Comparator.reverseOrder());
                    strips = s.stream().mapToInt(Integer::intValue).toArray();
                }
                if (o.has("lv_widths")) {
                    List<Integer> s = new java.util.ArrayList<>();
                    for (com.google.gson.JsonElement x : o.getAsJsonArray("lv_widths")) s.add(x.getAsInt());
                    s.sort(null);
                    lvWidths = s.stream().mapToInt(Integer::intValue).toArray();
                }
            }
        } catch (Exception e) {
            Mmorpg.LOG.warn("[vanilla] hud glyphs: {}", e.toString());
        }
        skillGlyphs = sk;
        glyphs = m;
        return m;
    }

    /** 스킬 칸 글꼴에 이 그림이 있는지 (VanillaProbe) */
    static boolean hasSkillGlyph(String name) {
        glyphs();
        return skillGlyphs != null && skillGlyphs.containsKey(name);
    }

    private static void read(JsonObject o, Map<String, String[]> into) {
        for (Map.Entry<String, com.google.gson.JsonElement> e : o.entrySet()) {
            com.google.gson.JsonArray a = e.getValue().getAsJsonArray();
            into.put(e.getKey(), new String[]{a.get(0).getAsString(), a.get(1).getAsString()});
        }
    }
}
