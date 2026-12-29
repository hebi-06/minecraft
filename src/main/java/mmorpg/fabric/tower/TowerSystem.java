package mmorpg.fabric.tower;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Economy;
import mmorpg.core.Jobs;
import mmorpg.core.Tower;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.CombatPowers;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.character.Characters;
import mmorpg.fabric.cosmetic.CosmeticDefs;
import mmorpg.fabric.cosmetic.Cosmetics;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.quest.MainQuests;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-29 무한의 탑 (core Tower · 사용자 "무한의 탑부터 하자 무한의 탑 순위표 직업별로"): 훅 · 틱 · 명령어 · 보상 · 한마당의 탑의 문 · 순위 게시판.
 * <ul>
 * <li>탑의 문 (한마당 세계수 광장 남쪽 — 시민 마당 서쪽): 검은 돌 문틀 · 보랏빛 문 · 떠서 도는 자수정 · 이름 글자 — 문으로 들어서면 탑 창 (도전 · 순위표)</li>
 * <li>순위 게시판 (같은 마당 동쪽): 이번 주 위 다섯 · 전투력 1위 · 초기화까지 (30초마다)</li>
 * <li>매주 (월요일 06:00): 순위 보상 → 받을 보상 (들어와 있는 캐릭터는 바로) · 이번 주 기록 지움 · 지난주 위 셋</li>
 * <li>전투력: 들어와 있는 사람마다 1분마다 잼 (전투력 순위 — 나가도 마지막 값)</li>
 * <li>/탑 (창) · /탑 도전 · /탑 나가기 · /탑 순위 · /탑관리 (운영자 — 층 · 정산 · 지우기)</li>
 * </ul>
 */
public final class TowerSystem {
    private TowerSystem() {}

    /** 시험: 지금 시각 (ms) */
    public static java.util.function.LongSupplier clock = System::currentTimeMillis;
    /** 탑 창을 여는 곳 (vanilla.VanillaMenu 가 끼움 — 없으면 채팅 요약) */
    public static java.util.function.BiConsumer<ServerPlayer, String> openWindow = (p, tab) -> mmorpg.fabric.vanilla.VanillaMenu.openTower(p, tab);
    private static boolean boardDirty = true;
    /** 문 안 (가까이) 에 누가 서 있음 — 문 빛 알갱이를 쉼 */
    private static boolean gateBusy;
    private static MinecraftServer server;
    public static int settles, delivered;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            TowerData.load(s);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            TowerRun.stopAll();
            TowerData.flush(s);
            dropGate();
        });
        ServerTickEvents.END_SERVER_TICK.register(TowerSystem::tick);
        // 몬스터 훅 (Monsters): 공격 배율 · 경험치 · 전리품 없음 · 수문장 이름표
        var prevHit = Monsters.hitMult;
        Monsters.hitMult = m -> prevHit.applyAsDouble(m) * TowerRun.atk(m);
        var prevLoot = Monsters.noLoot;
        Monsters.noLoot = e -> prevLoot.test(e) || e.entityTags().contains(TowerRun.TAG);
        var prevTag = Monsters.labelTag;
        Monsters.labelTag = e -> TowerRun.isGuard(e) ? "§c§l[수문장] §r" : prevTag.apply(e);
        // 쓰러짐 (RpgHealth) · 바닐라 죽음
        var prevRescue = RpgHealth.rescue;
        RpgHealth.rescue = (p, src) -> TowerRun.rescue(p) || prevRescue.test(p, src);
        var prevRescued = RpgHealth.rescued;
        RpgHealth.rescued = (p, src) -> {
            if (TowerRun.inRun(p)) TowerRun.rescued(p);
            else prevRescued.accept(p, src);
        };
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof ServerPlayer sp && TowerRun.saveFromDeath(sp)));
        // 들어옴 · 나감
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> TowerRun.left(h.player.getUUID()));
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayer sp = h.player;
            Tasks.later(20, () -> {
                if (sp.isRemoved()) return;
                TowerRun.joined(sp);
                deliver(sp);
            });
        });
        // 무대 보호 (운영자만 부숨 · 놓음)
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !(level instanceof ServerLevel lv && TowerArena.inAny(lv, pos) && !admin(player)));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> level instanceof ServerLevel lv && TowerArena.inAny(lv, hit.getBlockPos()) && !admin(player)
                && player.getItemInHand(hand).getItem() instanceof BlockItem ? InteractionResult.FAIL : InteractionResult.PASS);
        CommandRegistrationCallback.EVENT.register((d, access, env) -> register(d));
    }

    static boolean admin(net.minecraft.world.entity.player.Player p) {
        return p instanceof ServerPlayer sp && sp.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    // ------------------------------------------------------------ 틱

    static void tick(MinecraftServer s) {
        server = s;
        TowerData.ensure(s);
        TowerRun.tick(s);
        long now = Tasks.now();
        if (now % 400 == 37) settleNow(s);
        if (now % 100 == 0) TowerData.flush(s);
        if (now % 1200 == 300) for (ServerPlayer p : s.getPlayerList().getPlayers()) sampleCp(p);
        if (now % 600 == 450) for (ServerPlayer p : s.getPlayerList().getPlayers()) deliver(p);
        gateTick(s, now);
    }

    /** 이번 주가 끝났으면 정산 (보상 · 기록 지움) — 정산했으면 true */
    public static boolean settleNow(MinecraftServer s) {
        int rows = TowerData.settle(clock.getAsLong());
        if (rows < 0) return false;
        settles++;
        TowerData.flush(s);
        boardDirty = true;
        s.getPlayerList().broadcastSystemMessage(Component.literal(BedrockText.toJava("§d[무한의 탑] §f이번 주 순위가 마감되었습니다 §7— 순위 보상 " + rows
                + "명 §8· §f새 주가 시작됩니다 (모두 1층부터)")), false);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) deliver(p);
        return true;
    }

    /** 캐릭터 정보 (이름 · 직업 · 레벨) 를 기록에 */
    static TowerData.Char touch(ServerPlayer sp) {
        TowerData.Char c = TowerData.of(Characters.key(sp));
        c.uuid = sp.getUUID().toString();
        c.name = sp.getGameProfile().name();
        c.slot = Characters.slot(sp);
        Jobs.Job j = JobSystem.job(sp);
        if (j == null) {
            c.job1 = "";
            c.job2 = "";
        } else if (j.advanced()) {
            c.job1 = j.base();
            c.job2 = j.id();
        } else {
            c.job1 = j.id();
            c.job2 = "";
        }
        c.lv = RpgData.of(sp).lvmax();
        TowerData.markDirty();
        return c;
    }

    /** 전투력 잼 (직업이 있는 사람 — 순위용) */
    static void sampleCp(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || Characters.choosing(sp) || JobSystem.jobOf(sp).isEmpty()) return;
        try {
            long cp = CombatPowers.of(sp).cp();
            TowerData.Char c = touch(sp);
            c.cp = cp;
            c.cpAt = clock.getAsLong();
            boardDirty = true;
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[tower] cp", e);
        }
    }

    public static void boardDirty() {
        boardDirty = true;
    }

    // ------------------------------------------------------------ 보상

    /** 보상 주기 (골드 · 뽑기권 · 장식) + 알림 */
    static void give(ServerPlayer sp, Tower.Reward rw, String head) {
        if (rw == null || rw.empty()) return;
        List<String> got = new ArrayList<>();
        if (rw.gold() > 0) {
            Wallet.give(sp, Economy.Kind.GOLD, rw.gold());
            got.add("§6골드 " + rw.gold());
        }
        if (rw.adv() > 0 && item(sp, MainQuests.rewardItemId("ticket_adv"), rw.adv())) got.add("§d한정 뽑기권 " + rw.adv());
        if (rw.ticket() > 0 && item(sp, MainQuests.rewardItemId("ticket"), rw.ticket())) got.add("§b상시 뽑기권 " + rw.ticket());
        for (String id : rw.cosmetics()) {
            var def = CosmeticDefs.get(id);
            if (def == null) continue;
            boolean fresh = Cosmetics.give(sp, id);
            got.add((def.slot().equals("title") ? "§e칭호 " : def.slot().equals("weapon") ? "§c무기 스킨 " : "§d오라 ") + "「" + def.name() + "」" + (fresh ? "" : " §8(이미 가짐)"));
        }
        if (got.isEmpty()) return;
        Notify.say(sp, head + " §8· " + String.join(" §8· ", got));
        SkillFx.playFor(sp, "entity.player.levelup", 1.2, 0.6);
    }

    static boolean item(ServerPlayer sp, String id, int n) {
        Item it = Icon.itemById(id);
        if (it == null) return false;
        Inv.give(sp, new ItemStack(it, Math.max(1, n)));
        return true;
    }

    /** 받을 보상 (지난주 순위) 을 지금 캐릭터에게 */
    static void deliver(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || Characters.choosing(sp)) return;
        for (Map<String, Object> row : TowerData.takePending(Characters.key(sp))) {
            String cos = TowerData.str(row.get("cos"));
            List<String> ids = new ArrayList<>();
            for (String c : cos.split(",")) if (!c.isBlank()) ids.add(c.trim());
            Tower.Reward rw = new Tower.Reward((int) TowerData.num(row.get("gold")), (int) TowerData.num(row.get("ticket")), (int) TowerData.num(row.get("adv")), ids);
            give(sp, rw, "§d[무한의 탑] §f" + TowerData.str(row.get("why")) + " §7보상");
            Notify.title(sp, "§d§l무한의 탑", "§f" + TowerData.str(row.get("why")), 6, 60, 14);
            delivered++;
        }
    }

    // ------------------------------------------------------------ 창 · 요약

    public static void open(ServerPlayer sp) {
        open(sp, null);
    }

    public static void open(ServerPlayer sp, String tab) {
        if (sp == null) return;
        touch(sp);
        try {
            openWindow.accept(sp, tab);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[tower] window", e);
            summary(sp);
        }
    }

    /** 채팅 요약 (창이 없을 때 · /탑 순위) */
    static void summary(ServerPlayer sp) {
        TowerData.Char c = TowerData.of(Characters.key(sp));
        List<Tower.Rec> all = TowerData.board("all");
        Notify.say(sp, "§d[무한의 탑] §f이번 주 내 기록: " + (c.f > 0 ? "§e" + c.f + "층 §f" + Tower.clock(c.t) + " §7(전체 " + Tower.rankOf(all, c.key) + "위)" : "§7없음")
                + " §8· §7다음 " + (c.f + 1) + "층 · " + Tower.resetText() + " 초기화 (" + Tower.leftText(TowerData.weekEnd - clock.getAsLong()) + ")");
        for (int i = 0; i < Math.min(5, all.size()); i++) {
            Tower.Rec r = all.get(i);
            Notify.say(sp, "§e" + (i + 1) + " §f" + r.name() + " §7" + jobName(r.job()) + " §e" + r.floor() + "층 §f" + Tower.clock(r.ms()));
        }
    }

    public static String jobName(String id) {
        Jobs.Job j = id == null || id.isEmpty() ? null : Jobs.job(id);
        return j == null ? "-" : j.name();
    }

    /** 창이 쓰는 것 (vanilla 쪽): 순위표 · 전투력 · 내 기록 · 지난주 */
    public static List<Tower.Rec> board(String key) {
        return TowerData.board(key);
    }

    public static List<Tower.CpRec> cpBoard() {
        return TowerData.cpBoard();
    }

    /** 내 이번 주 기록 (층 · 시간 — 없으면 0) */
    public static int[] mine(ServerPlayer sp) {
        TowerData.Char c = TowerData.peek(Characters.key(sp));
        return c == null ? new int[] {0, 0} : new int[] {c.f, (int) Math.min(Integer.MAX_VALUE, c.t)};
    }

    public static String myKey(ServerPlayer sp) {
        return Characters.key(sp);
    }

    public static long weekLeft() {
        return TowerData.weekEnd - clock.getAsLong();
    }

    public static List<List<Object>> lastTop(String key) {
        synchronized (TowerData.class) {
            return new ArrayList<>(TowerData.LAST.getOrDefault(key, List.of()));
        }
    }

    // ------------------------------------------------------------ 한마당 탑의 문 · 순위 게시판

    private static final List<Display> GATE = new ArrayList<>();
    private static Display.TextDisplay gateText, boardText;
    private static Display spin;
    private static final Set<UUID> NEAR = new HashSet<>();
    private static Vec3 gateAt, boardAt;

    /** 한마당 가운데 (이동 지점 waystone_midgard 에서 — 광장 고리 146.25° · 42.3칸) */
    static Vec3 capital() {
        Vec3 w = mmorpg.fabric.quest.StoryScenes.mark("waystone_midgard");
        if (w == null) return null;
        return new Vec3(Math.floor(w.x) - 24, w.y - 1, Math.floor(w.z) - 35);
    }

    /** 탑의 문 (발 자리 — 광장 남쪽 시민 마당 서쪽) · 게시판 (동쪽) */
    public static Vec3 gate() {
        Vec3 c = capital();
        return c == null ? null : new Vec3(c.x - 9.5, c.y + 1, c.z + 42.5);
    }

    public static Vec3 board() {
        Vec3 c = capital();
        return c == null ? null : new Vec3(c.x + 9.5, c.y + 1, c.z + 42.5);
    }

    static void gateTick(MinecraftServer s, long now) {
        ServerLevel lv = s.overworld();
        if (lv == null || !FieldWorld.isField(lv)) return;
        if (now % 100 == 13) {
            Vec3 g = gate();
            boolean near = false;
            if (g != null) for (ServerPlayer p : lv.players()) if (p.position().distanceToSqr(g) < 96 * 96) near = true;
            if (near && (GATE.isEmpty() || GATE.stream().anyMatch(Display::isRemoved) || gateText == null || gateText.isRemoved())) buildGate(lv);
            if (!near && !GATE.isEmpty()) dropGate();
        }
        if (GATE.isEmpty() || gateAt == null) return;
        // 빛 · 도는 수정 (문 안에 누가 서 있으면 쉼 — 보라 알갱이가 눈앞을 덮지 않게)
        if (now % 8 == 0 && !gateBusy) {
            lv.sendParticles(ParticleTypes.PORTAL, gateAt.x, gateAt.y + 2.0, gateAt.z, 10, 0.55, 1.2, 0.05, 0.25);
            lv.sendParticles(ParticleTypes.END_ROD, gateAt.x, gateAt.y + 5.2, gateAt.z, 1, 0.5, 0.3, 0.5, 0.01);
        }
        if (now % 40 == 0 && spin != null && !spin.isRemoved()) {
            double a = (now / 40 % 4) * Math.PI / 2 + Math.PI / 4;
            FxDisplays.move(spin, FxDisplays.of(new Vec3(-0.35, -0.35, -0.35), new Quaternionf().rotateY((float) a).rotateX(0.62F), 0.7), 40);
        }
        if ((boardDirty && now % 20 == 0) || now % 600 == 0) {
            boardDirty = false;
            refreshTexts();
        }
        // 문으로 들어섬 → 탑 창
        if (now % 5 == 0) {
            boolean busy = false;
            for (ServerPlayer p : lv.players()) {
                double dx = Math.abs(p.getX() - gateAt.x), dz = Math.abs(p.getZ() - gateAt.z), dy = p.getY() - gateAt.y;
                if (dx <= 1.8 && dz <= 1.8 && dy > -1 && dy < 3) busy = true;
                boolean in = dx <= 1.1 && dz <= 0.9 && dy > -0.6 && dy < 2.5;
                boolean away = dx > 3 || dz > 3;
                if (in && !NEAR.contains(p.getUUID()) && !p.isSpectator() && !mmorpg.fabric.ui.Forms.isOpen(p)) {
                    NEAR.add(p.getUUID());
                    SkillFx.playFor(p, "block.amethyst_block.chime", 0.9, 0.9);
                    lv.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
                    open(p);
                } else if (away) NEAR.remove(p.getUUID());
            }
            gateBusy = busy;
        }
    }

    static Display.BlockDisplay piece(ServerLevel lv, Vec3 at, BlockState st, double sx, double sy, double sz, double ox, double oy, double oz) {
        Transformation t = FxDisplays.of(new Vec3(ox - sx / 2, oy, oz - sz / 2), new Quaternionf(), sx, sy, sz);
        Display.BlockDisplay d = FxDisplays.block(lv, at, st, t, Integer.MAX_VALUE / 4, FxDisplays.light(15, 15));
        if (d != null) GATE.add(d);
        return d;
    }

    static void buildGate(ServerLevel lv) {
        dropGate();
        Vec3 g = gate();
        Vec3 b = board();
        if (g == null || b == null) return;
        gateAt = g;
        boardAt = b;
        BlockState base = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        piece(lv, g, base, 3.6, 0.25, 1.8, 0, 0, 0);
        piece(lv, g, Blocks.GILDED_BLACKSTONE.defaultBlockState(), 3.9, 0.12, 2.1, 0, -0.05, 0);
        for (int sgn : new int[] {-1, 1}) {
            piece(lv, g, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 0.7, 4.3, 0.7, sgn * 1.35, 0.25, 0);
            piece(lv, g, Blocks.GOLD_BLOCK.defaultBlockState(), 0.86, 0.22, 0.86, sgn * 1.35, 4.5, 0);
            piece(lv, g, Blocks.AMETHYST_CLUSTER.defaultBlockState(), 0.6, 0.6, 0.6, sgn * 1.35, 4.72, 0);
        }
        piece(lv, g, Blocks.OBSIDIAN.defaultBlockState(), 3.5, 0.6, 0.9, 0, 4.55, 0);
        piece(lv, g, mmorpg.fabric.quest.Theater.state("purple_stained_glass", Blocks.GLASS), 2.0, 4.2, 0.1, 0, 0.3, 0);
        piece(lv, g, mmorpg.fabric.quest.Theater.state("magenta_stained_glass", Blocks.GLASS), 1.5, 3.6, 0.06, 0, 0.55, 0.06);
        Display.BlockDisplay sp = FxDisplays.block(lv, g.add(0, 5.9, 0), Blocks.AMETHYST_BLOCK.defaultBlockState(),
                FxDisplays.of(new Vec3(-0.35, -0.35, -0.35), new Quaternionf().rotateY((float) (Math.PI / 4)).rotateX(0.62F), 0.7), Integer.MAX_VALUE / 4,
                FxDisplays.light(15, 15));
        if (sp != null) {
            GATE.add(sp);
            spin = sp;
        }
        // 게시판 (나무 틀 · 검은 판 · 다리)
        piece(lv, b, Blocks.DARK_OAK_LOG.defaultBlockState(), 0.3, 1.4, 0.3, -1.6, 0, 0);
        piece(lv, b, Blocks.DARK_OAK_LOG.defaultBlockState(), 0.3, 1.4, 0.3, 1.6, 0, 0);
        piece(lv, b, Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3.8, 2.9, 0.22, 0, 1.2, 0.08);
        piece(lv, b, mmorpg.fabric.quest.Theater.state("black_concrete", Blocks.POLISHED_BLACKSTONE), 3.5, 2.6, 0.06, 0, 1.35, -0.06);
        piece(lv, b, Blocks.GOLD_BLOCK.defaultBlockState(), 3.9, 0.12, 0.3, 0, 4.1, 0.05);
        gateText = FxDisplays.text(lv, g.add(0, 6.6, 0), Component.empty(), FxDisplays.of(Vec3.ZERO, new Quaternionf(), 1.0), Integer.MAX_VALUE / 4, 0x50000000,
                Display.BillboardConstraints.CENTER, false);
        if (gateText != null) GATE.add(gateText);
        // 게시판 글자: 판 앞 (북쪽 — 광장 쪽) 을 보게
        // 글자는 아래 끝이 자리 — 판 (1.35 ~ 3.95) 가운데쯤을 채우게 (0.42 면 판의 1/3 만 채웠음 · 2026-12-29 영상)
        boardText = FxDisplays.text(lv, b.add(0, 1.75, -0.13), Component.empty(),
                FxDisplays.of(Vec3.ZERO, new Quaternionf().rotateY((float) Math.PI), 0.8), Integer.MAX_VALUE / 4, 0x00000000, Display.BillboardConstraints.FIXED, false);
        if (boardText != null) {
            boardText.setLineWidth(360);
            GATE.add(boardText);
        }
        refreshTexts();
    }

    static void refreshTexts() {
        List<Tower.Rec> all = TowerData.board("all");
        String top = all.isEmpty() ? "§7이번 주 아직 아무도 오르지 않았다" : "§e이번 주 정점 §f" + all.get(0).name() + " §e" + all.get(0).floor() + "층";
        if (gateText != null && !gateText.isRemoved()) {
            FxDisplays.retext(gateText, Component.literal(BedrockText.toJava("§d§l무한의 탑\n§7격을 재는 탑 §8· §f문으로 들어서면 열림\n" + top)));
        }
        if (boardText == null || boardText.isRemoved()) return;
        StringBuilder sb = new StringBuilder("§6§l무한의 탑 순위 §r§7(이번 주)\n");
        for (int i = 0; i < 5; i++) {
            if (i < all.size()) {
                Tower.Rec r = all.get(i);
                String medal = i == 0 ? "§6" : i == 1 ? "§f" : i == 2 ? "§c" : "§7";
                sb.append(medal).append(i + 1).append(". §f").append(r.name()).append(" §7").append(jobName(r.job())).append(" §e").append(r.floor()).append("층 §f")
                        .append(Tower.clock(r.ms())).append('\n');
            } else sb.append("§8").append(i + 1).append(". —\n");
        }
        List<Tower.CpRec> cp = TowerData.cpBoard();
        sb.append(cp.isEmpty() ? "§7전투력 1위 —" : "§b전투력 1위 §f" + cp.get(0).name() + " §b" + mmorpg.fabric.vanilla.VanillaGui.commas(cp.get(0).cp())).append('\n');
        sb.append("§8").append(Tower.resetText()).append(" 초기화 · ").append(Tower.leftText(weekLeft())).append(" 남음");
        FxDisplays.retext(boardText, Component.literal(BedrockText.toJava(sb.toString())));
    }

    static void dropGate() {
        for (Display d : GATE) FxDisplays.remove(d);
        GATE.clear();
        gateText = null;
        boardText = null;
        spin = null;
    }

    /** 시험 · 영상: 문 · 게시판 글자 */
    public static String gateInfo() {
        return (gateText == null ? "" : gateText.getText().getString()) + "\n" + (boardText == null ? "" : boardText.getText().getString());
    }

    // ------------------------------------------------------------ 명령어

    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : new String[] {"탑", "tower"}) {
            d.register(Commands.literal(name).executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                open(p);
                return 1;
            }).then(Commands.literal("도전").executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                String why = TowerRun.enter(p);
                if (why != null) Notify.say(p, why);
                return why == null ? 1 : 0;
            })).then(Commands.literal("나가기").executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                if (!TowerRun.quit(p)) Notify.say(p, "§7탑 안이 아닙니다");
                return 1;
            })).then(Commands.literal("순위").executes(c -> {
                summary(c.getSource().getPlayerOrException());
                return 1;
            })));
        }
        d.register(Commands.literal("탑관리").requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .then(Commands.literal("층").then(Commands.argument("floor", IntegerArgumentType.integer(0, 9999)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int f = IntegerArgumentType.getInteger(c, "floor");
                    TowerData.Char ch = touch(p);
                    ch.f = f;
                    ch.t = f > 0 ? 60_000 : 0;
                    ch.at = clock.getAsLong();
                    if (f > 0) for (String j : new String[] {ch.job1, ch.job2}) if (!j.isEmpty()) ch.by.put(j, new TowerData.Best(f, 60_000, ch.at));
                    TowerData.markDirty();
                    boardDirty = true;
                    Notify.say(p, "§d[탑관리] §f이번 주 기록 = " + f + "층 (다음 " + (f + 1) + "층)");
                    return 1;
                }))).then(Commands.literal("정산").executes(c -> {
                    TowerData.weekEnd = Math.min(TowerData.weekEnd, clock.getAsLong());
                    boolean ok = settleNow(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("[탑관리] 정산 " + (ok ? "함" : "할 것 없음")), true);
                    return 1;
                })).then(Commands.literal("층보기").then(Commands.argument("floor", IntegerArgumentType.integer(1, 9999)).executes(c -> {
                    Tower.Floor f = Tower.floor(IntegerArgumentType.getInteger(c, "floor"));
                    c.getSource().sendSuccess(() -> Component.literal("[탑관리] " + f.n() + "층 Lv." + f.level() + " " + f.themeName() + " 수문장 " + f.guardKey() + " 체력 ×"
                            + String.format("%.2f", f.hpMult()) + " 공격 ×" + String.format("%.2f", f.atkMult()) + " 물결 " + f.waves()), false);
                    return 1;
                }))));
    }

    /** 시험: 남은 몬스터 모두 쓰러뜨림 (영상 · 시험이 층을 빨리 넘김) */
    public static int testKillAll(ServerPlayer sp) {
        int n = 0;
        for (RpgMonster m : TowerRun.mobs(sp)) {
            m.hurtServer((ServerLevel) m.level(), sp.damageSources().playerAttack(sp), Float.MAX_VALUE / 4);
            if (!m.isAlive() || m.isRemoved()) n++;
            else {
                m.setHealth(0F);
                m.die(sp.damageSources().playerAttack(sp));
                n++;
            }
        }
        return n;
    }

    static MinecraftServer server() {
        return server;
    }

    // ------------------------------------------------------------ 시험

    /** 시험: 기록 · 도전 모두 지움 */
    public static void testReset(MinecraftServer s) {
        TowerRun.testReset(s);
        TowerData.testReset();
        settles = 0;
        delivered = 0;
    }

    /** 시험: 무대를 이 세계 · 자리에 (null = 설정대로) */
    public static void testArena(java.util.function.Function<MinecraftServer, ServerLevel> level, net.minecraft.core.BlockPos origin) {
        TowerArena.levelOf = level != null ? level : s -> mmorpg.fabric.npc.NpcData.levelOf(s, Tower.dim());
        TowerArena.origin = origin;
    }

    /** 시험: 무대 k 의 가운데 · 들어오는 자리 · 나가기 발판 */
    public static Vec3 testMid(int k) {
        return TowerArena.mid(k);
    }

    public static Vec3 testExit(int k) {
        return TowerArena.exit(k);
    }

    /** 시험: 캐릭터 기록을 바로 (열쇠 · 이름 · 1차 · 2차 · 층 · 시간 · 깬 때) — 이번 주 처음 깬 층이면 true */
    public static boolean testRecord(String key, String name, String job1, String job2, int floor, long ms, long at) {
        TowerData.Char c = TowerData.of(key);
        c.name = name;
        c.job1 = job1 == null ? "" : job1;
        c.job2 = job2 == null ? "" : job2;
        return TowerData.record(c, floor, ms, at);
    }

    /** 시험: 이번 주가 끝나는 때 (ms) 를 정함 · 읽음 */
    public static void testWeekEnd(long at) {
        TowerData.weekEnd = at;
    }

    public static long testWeekEndNow() {
        return TowerData.weekEnd;
    }

    /** 시험: 받을 보상 줄 (꺼내지 않음) */
    public static List<Map<String, Object>> testPending(String key) {
        synchronized (TowerData.class) {
            return new ArrayList<>(TowerData.PENDING.getOrDefault(key, List.of()));
        }
    }

    /** 시험: 지금 캐릭터에게 받을 보상 주기 (deliver) */
    public static void testDeliver(ServerPlayer sp) {
        deliver(sp);
    }

    /** 시험 · 영상: 전투력 기록 (열쇠 · 이름 · 1차 · 2차 · 전투력) */
    public static void testCp(String key, String name, String job1, String job2, long cp) {
        TowerData.Char c = TowerData.of(key);
        c.name = name;
        c.job1 = job1 == null ? "" : job1;
        c.job2 = job2 == null ? "" : job2;
        c.cp = cp;
        c.cpAt = clock.getAsLong();
        TowerData.markDirty();
        boardDirty = true;
    }

    /** 영상: 한마당 탑의 문 · 게시판을 지금 세움 (섬 맵 세계) — 세웠으면 true */
    public static boolean testGate(ServerLevel lv) {
        buildGate(lv);
        return !GATE.isEmpty() && gateText != null && boardText != null;
    }

    /** 영상: 무대 k 가운데 밑 표식 블록 (테마) */
    public static String testMarker(int k) {
        ServerLevel lv = TowerArena.level(server);
        return lv == null ? "" : lv.getBlockState(TowerArena.center(k).below(2)).getBlock().getDescriptionId();
    }

    /** 영상: 이 사람의 이번 주 기록을 f 층 · ms 로 (직업 기록도) */
    public static void testSetFloor(ServerPlayer sp, int f, long ms) {
        TowerData.Char c = touch(sp);
        synchronized (TowerData.class) {
            c.f = f;
            c.t = ms;
            c.at = clock.getAsLong();
            c.by.clear();
            for (String j : new String[] {c.job1, c.job2}) if (!j.isEmpty() && f > 0) c.by.put(j, new TowerData.Best(f, ms, c.at));
        }
        TowerData.markDirty();
        boardDirty = true;
    }

    /** 시험: 이 캐릭터의 이번 주 층 */
    public static int testFloor(String key) {
        TowerData.Char c = TowerData.peek(key);
        return c == null ? 0 : c.f;
    }
}
