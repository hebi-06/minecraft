package mmorpg.fabric.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.SkillBarNet;
import mmorpg.fabric.skill.Status;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 0.26.0 직업 스킬 칸 (사용자 "각 무기에 맞는 직업을 추가할 거라서 직업 스킬도 — 룬 스킬 단축키 말고 직업 스킬 단축도, shift 누르고 r 이런 식으로 공간을
 * 5개만 더"): 칸 SIZE 개. 2026-11-18 축복의 길: 키는 스킬 키 여섯 (SkillKeys — 우 · ⇧우 · ⇧좌 · ⇧⇧ · Q · ⇧Q 에 칸을 끼움, 모드 · 모드 없는 클라이언트 같음 —
 * 예전 Shift + 룬 칸 키는 없앰).
 * <ul>
 * <li>칸 i 의 스킬은 {@link #provider} 가 정함 (0.27.0 — JobSystem: 직업의 스킬, 레벨 · 무기가 맞지 않으면 잠김 {@link Skill#lock})</li>
 * <li>누르면 그 스킬을 씀: 잠김 · 재사용 대기 (스킬마다) · 침묵 · 탈것은 룬과 같음, 빈 칸이면 안내만</li>
 * <li>칸의 이름 · 그림 · 잠김 · 직업 이름 · 색은 클라이언트에 (접속 · 다시 태어남 · {@link #send} — 직업 · 레벨 · 무기가 바뀌면 JobSystem 이 다시 보냄) —
 * 화면 오른쪽 아래 룬 칸 위 · 스킬 칸 창 (J). 재사용 대기는 룬과 같은 패킷 (SkillBarNet.cooldown — 이름 "job:" + 스킬 id),
 * 0.27.0 직업 자원 (검세 · 마력 각인 …) · 태세 남은 시간은 {@link GaugePayload}</li>
 * </ul>
 */
public final class JobSkills {
    private JobSkills() {}

    public static final int SIZE = 5;
    /** 재사용 대기 패킷의 이름 앞 (룬 ID 와 겹치지 않게) */
    public static final String CD_PREFIX = "job:";

    /** 직업 스킬 하나 */
    public interface Skill {
        String id();

        String name();

        /** 칸 그림 */
        ItemStack icon();

        /** 재사용 대기 (틱) */
        int cooldown();

        /** 씀 — 나갔으면 true (재사용 대기 시작) */
        boolean cast(ServerPlayer sp);

        /** 0.27.0 잠김 사유 ("" = 쓸 수 있음 — 해금 레벨 "15렙" · 직업 무기 "칼 · 마검" · 요구 스탯) */
        default String lock(ServerPlayer sp) {
            return "";
        }

        /** 0.31.0 직업 스킬 강화 단계 (0 ~ 5 — 칸 배지) */
        default int up(ServerPlayer sp) {
            return 0;
        }
    }

    /** 0.27.0 칸 위 직업 표시: id · 이름 · 두 빛 (0xRRGGBB) — 직업이 없으면 null */
    public record Header(String id, String name, int colorA, int colorB) {}

    /** 이 사람의 칸 i (0 ~ SIZE - 1) 에 든 직업 스킬 (없으면 null) — JobSystem 이 바꿈 (시험은 시험용 스킬) */
    public static volatile BiFunction<ServerPlayer, Integer, Skill> provider = (sp, i) -> null;
    /** 이 사람의 직업 표시 (없으면 null) — JobSystem 이 바꿈 */
    public static volatile Function<ServerPlayer, Header> header = sp -> null;

    /** "UUID|스킬 id" → 재사용 대기가 끝나는 서버 틱 */
    private static final Map<String, Long> COOLDOWNS = new HashMap<>();
    /** "UUID|스킬 id" → 그 재사용 대기의 전체 틱 (줄일 때 칸의 덮개 비율) */
    private static final Map<String, Integer> TOTALS = new HashMap<>();

    /**
     * 서버 → 클라이언트: 직업 스킬 칸 (늘 SIZE 개 — 빈 칸은 id "", 잠김은 사유 글자, 0.31.0 강화 단계) + 직업 (없으면 job "") +
     * 2026-11-18 스킬 키 여섯 (SkillKeys — 키마다 "j1" ~ "j5" · "c" · "") · 끼운 공용 스킬 (id · 이름 · 나무 스탯 — 없으면 "")
     */
    public record BarPayload(String job, String jobName, int colorA, int colorB, List<String> ids, List<String> names, List<ItemStack> icons,
            List<String> locks, List<Integer> ups, List<String> keys, String common, String commonName, String commonStat) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BarPayload> TYPE = new CustomPacketPayload.Type<>(Mmorpg.id("job_bar"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BarPayload> CODEC = CustomPacketPayload.codec(BarPayload::write, BarPayload::read);

        private static BarPayload read(RegistryFriendlyByteBuf buf) {
            String job = buf.readUtf(32);
            String jobName = buf.readUtf(64);
            int a = buf.readInt();
            int b = buf.readInt();
            int n = Math.min(16, buf.readVarInt());
            List<String> ids = new ArrayList<>(n);
            List<String> names = new ArrayList<>(n);
            List<ItemStack> icons = new ArrayList<>(n);
            List<String> locks = new ArrayList<>(n);
            List<Integer> ups = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                ids.add(buf.readUtf(64));
                names.add(buf.readUtf(128));
                icons.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                locks.add(buf.readUtf(64));
                ups.add(buf.readVarInt());
            }
            int k = Math.min(16, buf.readVarInt());
            List<String> keys = new ArrayList<>(k);
            for (int i = 0; i < k; i++) keys.add(buf.readUtf(8));
            return new BarPayload(job, jobName, a, b, List.copyOf(ids), List.copyOf(names), List.copyOf(icons), List.copyOf(locks), List.copyOf(ups),
                    List.copyOf(keys), buf.readUtf(64), buf.readUtf(128), buf.readUtf(8));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(job, 32);
            buf.writeUtf(jobName, 64);
            buf.writeInt(colorA);
            buf.writeInt(colorB);
            buf.writeVarInt(ids.size());
            for (int i = 0; i < ids.size(); i++) {
                buf.writeUtf(ids.get(i), 64);
                buf.writeUtf(names.get(i), 128);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, icons.get(i));
                buf.writeUtf(i < locks.size() ? locks.get(i) : "", 64);
                buf.writeVarInt(i < ups.size() ? Math.max(0, ups.get(i)) : 0);
            }
            buf.writeVarInt(keys.size());
            for (String k : keys) buf.writeUtf(k, 8);
            buf.writeUtf(common, 64);
            buf.writeUtf(commonName, 128);
            buf.writeUtf(commonStat, 8);
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * 0.27.0 서버 → 클라이언트: 직업 자원 게이지 (칸 위 — 검세 칼날 다섯 · 마력 각인 셋 …: name · value / max, max 0 = 없음) + 태세 (명경지수 · 마검 각성 —
     * stance 이름 · 남은 틱 / 전체 틱, 0 = 없음)
     */
    /** 0.51.0 speed = 공격 속도 배율 (RpgCombat.attackSpeed — 클라이언트 선입력 평타 사이가 같은 값을 씀: 소드마스터 용의 피 · 블러드 나이트 광란 · 피의 갈증 · 워로드 거인의 무게 · 글래디에이터 불사의 분노) */
    public record GaugePayload(String name, int value, int max, String stance, int left, int total, float speed) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<GaugePayload> TYPE = new CustomPacketPayload.Type<>(Mmorpg.id("job_gauge"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GaugePayload> CODEC = CustomPacketPayload.codec(GaugePayload::write, GaugePayload::read);

        private static GaugePayload read(RegistryFriendlyByteBuf buf) {
            return new GaugePayload(buf.readUtf(32), buf.readVarInt(), buf.readVarInt(), buf.readUtf(32), buf.readVarInt(), buf.readVarInt(), buf.readFloat());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(name, 32);
            buf.writeVarInt(Math.max(0, value));
            buf.writeVarInt(Math.max(0, max));
            buf.writeUtf(stance, 32);
            buf.writeVarInt(Math.max(0, left));
            buf.writeVarInt(Math.max(0, total));
            buf.writeFloat(speed);
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** SkillBar.init (스킬 칸과 함께) */
    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(BarPayload.TYPE, BarPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GaugePayload.TYPE, GaugePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(JobUpgrades.FxPayload.TYPE, JobUpgrades.FxPayload.CODEC); // 0.31.0 직업 스킬 강화 화면 연출
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
    }

    /** 칸 i 의 직업 스킬 (없으면 null) */
    public static Skill skill(ServerPlayer sp, int i) {
        if (sp == null || i < 0 || i >= SIZE) return null;
        try {
            return provider.apply(sp, i);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] job skill provider", e);
            return null;
        }
    }

    private static String key(ServerPlayer sp, Skill s) {
        return sp.getUUID() + "|" + s.id();
    }

    /** 남은 재사용 대기 (틱) */
    public static long cooldownLeft(ServerPlayer sp, Skill s) {
        Long until = COOLDOWNS.get(key(sp, s));
        return until == null ? 0 : Math.max(0, until - Tasks.now());
    }

    /** 스킬 id 로 남은 재사용 대기 (틱 — 시험 · 표시) */
    public static long cooldownLeft(ServerPlayer sp, String skillId) {
        Long until = COOLDOWNS.get(sp.getUUID() + "|" + skillId);
        return until == null ? 0 : Math.max(0, until - Tasks.now());
    }

    /** 0.51.0 다시 쓰기 창이 닫힘 (JobRecast): 그 스킬의 재사용 대기를 cd 틱으로 시작 */
    static void startCooldown(ServerPlayer sp, String skillId, int cd) {
        if (sp == null || cd <= 0) return;
        String k = sp.getUUID() + "|" + skillId;
        COOLDOWNS.put(k, Tasks.now() + cd);
        TOTALS.put(k, cd);
        SkillBarNet.cooldown(sp, CD_PREFIX + skillId, cd, cd);
    }

    /** 0.51.0 그 스킬의 재사용 대기를 바로 끝냄 (아크메이지 스펠 서지 — 다른 스킬을 쓰면 스타 체인이 돌아옴): 덮개를 걷어 클라이언트에 보냄 */
    static void clearCooldown(ServerPlayer sp, String skillId) {
        if (sp == null) return;
        String k = sp.getUUID() + "|" + skillId;
        Long until = COOLDOWNS.remove(k);
        if (until == null) return;
        int total = TOTALS.getOrDefault(k, (int) Math.max(1, until - Tasks.now()));
        SkillBarNet.cooldown(sp, CD_PREFIX + skillId, 0, total);
    }

    /** 이 사람의 직업 스킬 재사용 대기를 모두 지움 (시험 · 직업 바꿈 · 2026-12-29 결투 시작 — 스킬 칸 덮개도 걷음) */
    public static void resetCooldowns(ServerPlayer sp) {
        String p = sp.getUUID() + "|";
        java.util.List<String> shown = new java.util.ArrayList<>();
        for (String k : COOLDOWNS.keySet()) if (k.startsWith(p)) shown.add(k.substring(p.length()));
        COOLDOWNS.keySet().removeIf(k -> k.startsWith(p));
        TOTALS.keySet().removeIf(k -> k.startsWith(p));
        JobRecast.clear(sp); // 0.51.0 다시 쓰기 창도
        for (String id : shown) SkillBarNet.cooldown(sp, CD_PREFIX + id, 0, 0);
    }

    /** 2026-12-29 결투 (duel.DuelPrep): 이 사람의 재사용 대기 {스킬 id: [끝 틱, 전체 틱]} */
    public static Map<String, long[]> snapshot(ServerPlayer sp) {
        String p = sp.getUUID() + "|";
        Map<String, long[]> out = new HashMap<>();
        for (Map.Entry<String, Long> e : COOLDOWNS.entrySet()) {
            if (e.getKey().startsWith(p)) out.put(e.getKey().substring(p.length()), new long[] {e.getValue(), TOTALS.getOrDefault(e.getKey(), 0)});
        }
        return out;
    }

    /** 2026-12-29 결투가 끝나 돌아갈 때: 적어 둔 재사용 대기로 되돌림 (결투 동안 쓴 것은 지움 · 덮개도 — 끝난 것은 빼고) */
    public static void restore(ServerPlayer sp, Map<String, long[]> snap) {
        resetCooldowns(sp);
        if (snap == null) return;
        String p = sp.getUUID() + "|";
        long now = Tasks.now();
        for (Map.Entry<String, long[]> e : snap.entrySet()) {
            long left = e.getValue()[0] - now;
            if (left <= 0) continue;
            int total = (int) Math.max(left + 1, e.getValue()[1]); // left < total — 다시 쓴 것으로 보지 않게 (SkillBarNet.skillHook)
            COOLDOWNS.put(p + e.getKey(), e.getValue()[0]);
            TOTALS.put(p + e.getKey(), total);
            SkillBarNet.cooldown(sp, CD_PREFIX + e.getKey(), (int) left, total);
        }
    }

    /**
     * 0.28.0 이 사람의 직업 스킬 재사용 대기를 모두 ticks 틱 줄임 (매지션 「주문 연쇄」 — 완드 평타가 맞을 때): 줄어든 칸은 클라이언트에 다시 보냄
     * (전체 틱은 그대로 — 덮개가 그만큼 걷힘). 줄인 칸 수
     */
    public static int reduceCooldowns(ServerPlayer sp, int ticks) {
        return reduceCooldowns(sp, ticks, null);
    }

    /** 같은 것 — 스킬 except 는 빼고 (0.51.0 엑시큐셔너 원 라스트 데이: "다른 직업 스킬" 재사용 대기) */
    public static int reduceCooldowns(ServerPlayer sp, int ticks, String except) {
        if (sp == null || ticks <= 0) return 0;
        String p = sp.getUUID() + "|";
        long now = Tasks.now();
        int n = 0;
        for (var it = COOLDOWNS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (!e.getKey().startsWith(p) || e.getValue() <= now) continue;
            String id = e.getKey().substring(p.length());
            if (id.equals(except)) continue;
            long until = Math.max(now, e.getValue() - ticks);
            int total = TOTALS.getOrDefault(e.getKey(), (int) (e.getValue() - now));
            n++;
            if (until <= now) {
                it.remove();
                SkillBarNet.cooldown(sp, CD_PREFIX + id, 0, total);
            } else {
                e.setValue(until);
                SkillBarNet.cooldown(sp, CD_PREFIX + id, (int) (until - now), total);
            }
        }
        return n;
    }

    /** 칸 i 의 키 (Shift + 룬 칸 i 의 키): 그 직업 스킬을 씀. 나갔으면 true */
    /**
     * 잠김 사유 (Skill.lock — "30렙" · "무기 40렙" · "요구 스탯" · 직업 무기 이름) → 알림 · 툴팁 문장: "30렙부터", "든 무기는 40렙부터", "든 무기의 요구 스탯이
     * 모자람", "칼 을(를) 들어야 함" (서버 알림 · 클라이언트 스킬 칸 창이 같이 씀)
     */
    public static String lockText(String lock) {
        if (lock == null || lock.isEmpty()) return "";
        if (lock.equals(JobSystem.TOWN)) return "마을 안에서는 직업 스킬을 쓸 수 없습니다";
        if (lock.equals(JobSystem.WEAPON)) return "장착한 무기를 들어야 씁니다 §8(무기 없이 Shift 두 번 = 탈것)";
        if (lock.startsWith("기억 ")) return lock.substring(3) + "번째 기억을 되찾으면 열림 §8(메인 이야기)";
        if (lock.startsWith("무기 ") && lock.endsWith("렙")) return "든 무기는 " + lock.substring(3) + "부터";
        if (lock.endsWith("렙")) return lock + "부터";
        if (lock.contains("스탯")) return "든 무기의 요구 스탯이 모자람";
        return lock + " 을(를) 들어야 함";
    }

    /** HUD 칸 아래의 짧은 사유: 해금 레벨 "30렙" 그대로, 든 무기 레벨 · 직업 무기 아님 "무기", 요구 스탯 "스탯" */
    public static String lockShort(String lock) {
        if (lock == null || lock.isEmpty()) return "";
        if (lock.startsWith("무기 ")) return "무기";
        if (lock.startsWith("기억 ")) return "기억";
        if (lock.equals(JobSystem.TOWN)) return "마을";
        if (lock.endsWith("렙")) return lock;
        return lock.contains("스탯") ? "스탯" : "무기";
    }

    public static boolean press(ServerPlayer sp, int i) {
        if (sp == null || i < 0 || i >= SIZE || sp.isRemoved() || sp.isSpectator() || sp.isDeadOrDying()) return false;
        Skill s = skill(sp, i);
        if (s == null) {
            Header h = header.apply(sp);
            Notify.notify(sp, h == null ? "§7직업 스킬 " + (i + 1) + "번 칸이 비어 있습니다 §8(마을의 직업 교관에게서 직업을 고르면 직업 스킬이 들어갑니다)"
                    : "§7직업 스킬 " + (i + 1) + "번 칸이 비어 있습니다", 30);
            return false;
        }
        String lock = s.lock(sp);
        if (lock != null && !lock.isEmpty()) {
            Notify.notify(sp, "§c" + s.name() + " §7— " + lockText(lock), 30);
            return false;
        }
        if (Status.blockedBySilence(sp)) return false; // 보스 기믹: 침묵 (룬과 같음)
        if (mmorpg.fabric.mount.Riding.blocked(sp, "skill")) return false; // 탈것에 탄 동안 (룬과 같음)
        // 0.51.0 다시 쓰기 (JobRecast — 리븐 R · 아트록스 Q): 창이 열려 있으면 재사용 대기를 보지 않음
        boolean recast = JobRecast.pending(sp, s.id());
        if (recast && !JobRecast.ready(sp, s.id())) return false;
        long left = recast ? 0 : cooldownLeft(sp, s);
        if (left > 0) {
            Notify.notify(sp, "§c" + s.name() + " §7재사용 대기 §f" + String.format(Locale.ROOT, "%.1f", left / 20.0) + "초", 20);
            return false;
        }
        boolean ok;
        // 2026-11-16 칠할 묶음 맥락 (Tasks.paint — later 가 이어 줌): 이 스킬이 칠한 빛 배열이 아닌 빛으로 부른 예전 불티 · 공용 룬 그림도 직업 묶음으로 (PhantomFx.jobLib)
        Object paint = Tasks.paint(PhantomFx.ctxOf(sp));
        try {
            ok = s.cast(sp);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] job skill {}", s.id(), e);
            ok = false;
        } finally {
            Tasks.paint(paint);
        }
        if (!ok) return false;
        if (JobRecast.pending(sp, s.id())) return true; // 다음 단계를 기다림 — 재사용 대기는 마지막 단계 · 창이 닫힐 때
        int cd = Math.max(0, s.cooldown());
        if (cd > 0) {
            COOLDOWNS.put(key(sp, s), Tasks.now() + cd);
            TOTALS.put(key(sp, s), cd);
            SkillBarNet.cooldown(sp, CD_PREFIX + s.id(), cd, cd);
        }
        return true;
    }

    /** 칸들을 클라이언트에 (모드가 있는 클라이언트만) — 직업 · 레벨 · 무기가 바뀌면 부름 */
    public static void send(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || !ServerPlayNetworking.canSend(sp, BarPayload.TYPE)) return;
        ServerPlayNetworking.send(sp, payload(sp));
    }

    /** 지금 칸들 (보낼 것 — JobSystem 이 바뀌었는지 견줌) */
    public static BarPayload payload(ServerPlayer sp) {
        List<String> ids = new ArrayList<>(SIZE);
        List<String> names = new ArrayList<>(SIZE);
        List<ItemStack> icons = new ArrayList<>(SIZE);
        List<String> locks = new ArrayList<>(SIZE);
        List<Integer> ups = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            Skill s = skill(sp, i);
            ids.add(s == null ? "" : s.id());
            names.add(s == null ? "" : s.name());
            icons.add(s == null || s.icon() == null ? ItemStack.EMPTY : s.icon().copy());
            String lock = "";
            int up = 0;
            if (s != null) {
                try {
                    lock = s.lock(sp);
                    up = s.up(sp);
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[mmorpg] job skill lock {}", s.id(), e);
                }
            }
            locks.add(lock == null ? "" : lock);
            ups.add(up);
        }
        Header h = null;
        try {
            h = header.apply(sp);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] job header", e);
        }
        // 2026-11-18 스킬 키 여섯 · 끼운 공용 스킬 (모드 HUD 의 키 칸)
        List<String> keys = List.of(SkillKeys.binds(sp));
        String common = CommonSkills.equipped(sp);
        mmorpg.core.StatTree.Skill ck = common == null ? null : mmorpg.core.StatTree.skill(common);
        String cid = ck == null ? "" : common;
        String cname = ck == null ? "" : ck.name();
        String cstat = ck == null ? "" : ck.stat();
        return h == null ? new BarPayload("", "", 0, 0, ids, names, icons, locks, ups, keys, cid, cname, cstat)
                : new BarPayload(h.id(), h.name(), h.colorA(), h.colorB(), ids, names, icons, locks, ups, keys, cid, cname, cstat);
    }

    /** 0.27.0 직업 자원 게이지를 클라이언트에 */
    public static void sendGauge(ServerPlayer sp, GaugePayload g) {
        if (sp == null || sp.isRemoved() || !ServerPlayNetworking.canSend(sp, GaugePayload.TYPE)) return;
        ServerPlayNetworking.send(sp, g);
    }
}
