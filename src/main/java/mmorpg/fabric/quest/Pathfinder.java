package mmorpg.fabric.quest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Economy;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.skill.SkillFx;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-27 길라잡이 (사용자 "길라잡이라는걸 추가할거임 2차 전직 시키는게 마지막이고 하나씩 깰때마다 골드 실버 상시 뽑기권, 한정 뽑기권 등을 줄거임 이거는 무엇을 할지
 * 모르는 뉴비들을 위한 것이고 메뉴창 열기, 강화 해보기, 장비 착용 해보기, 룬 갈아보기, 룬 돌파해보기, 탈것 타보기 이런 사소한거"). 단계 · 보상 = core
 * {@link mmorpg.core.Pathfinder} (pathfinder.json).
 * <ul>
 * <li>해낸 일 (did): 그 일을 할 때 {@link #mark} (메뉴 · 탈것 · 룬 스킬 · 강화 · 의뢰 · 이동 · 룬 갈기 · 돌파 · 뽑기 · 꾸미기 · 보스) + 1초마다 상태 (장비 · 무기 ·
 * 직업 · 룬 칸 · 스탯 · 장신구 · 아티팩트 · 낚시 · 채집 · 2차 전직). 차례와 상관없이 기억</li>
 * <li>받기: 지금 단계 (받지 않은 첫 단계) 를 해냈으면 — 메뉴 홈 가운데 「길라잡이」 창 (vanilla.VanillaPathPage) · /길라잡이. 실버 (그 단계 레벨 배율) · 골드 ·
 * 상시 뽑기권 · 한정 뽑기권</li>
 * <li>알림: 지금 단계를 해내면 큰 글자 · 소리 · 빛 / 받으면 다음 단계 (어디서 · 어떻게 · 「연출 보기」)</li>
 * <li>오른쪽 판: 맨 아래 줄 「길라잡이 · 단계 이름」 (QuestTracker)</li>
 * <li>계정에 하나 (캐릭터를 바꿔도 같음 — Characters 같이 쓰는 것: 새 캐릭터로 보상을 다시 받지 않게)</li>
 * </ul>
 */
public final class Pathfinder {
    private Pathfinder() {}

    /** {"did":[…], "claimed":[…]} */
    public static AttachmentType<String> TYPE;
    /** 2026-12-28 길라잡이 창을 한 번이라도 열어 봄 (튜토리얼 마지막 걸음 「길라잡이」 — quest.Guide · VanillaPathPage 가 붙임) */
    public static final String OPENED_TAG = "rpg_pathfinder_opened";

    static final class State {
        final Set<String> did = new LinkedHashSet<>();
        final Set<String> claimed = new LinkedHashSet<>();
        String raw = "";
    }

    private static final Map<UUID, State> CACHE = new ConcurrentHashMap<>();
    /** 시험: 받은 보상 수 · 표시한 수 */
    public static int claims, marks;

    static void init() {
        TYPE = AttachmentRegistry.create(Mmorpg.id("pathfinder"), b -> b.persistent(Codec.STRING).copyOnDeath().initializer(() -> ""));
        ServerTickEvents.END_SERVER_TICK.register(Pathfinder::tick);
        mmorpg.fabric.RpgLeave.register((handler, server) -> CACHE.remove(handler.player.getUUID()));
        // 룬 스킬 (RuneCast 의 쓰임 훅 — 이어 붙임)
        var prev = mmorpg.fabric.rune.RuneCast.onCast;
        mmorpg.fabric.rune.RuneCast.onCast = (p, r) -> {
            prev.accept(p, r);
            mark(p, "rune");
        };
        CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            for (String name : List.of("길라잡이", "pathfinder")) {
                d.register(Commands.literal(name).executes(c -> {
                    mmorpg.fabric.vanilla.VanillaMenu.open(c.getSource().getPlayerOrException(), mmorpg.fabric.vanilla.VanillaMenu.Page.PATH);
                    return 1;
                }).then(Commands.literal("reset").requires(s -> s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)).executes(c -> {
                    ServerPlayer sp = c.getSource().getPlayerOrException();
                    reset(sp);
                    c.getSource().sendSystemMessage(Component.literal("§a[길라잡이] 처음부터"));
                    return 1;
                })).then(Commands.literal("did").requires(s -> s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                        .then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                            ServerPlayer sp = c.getSource().getPlayerOrException();
                            mark(sp, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "id"));
                            return 1;
                        }))));
            }
        });
    }

    // ------------------------------------------------------------ 저장

    static State state(ServerPlayer sp) {
        String raw = sp.getAttachedOrElse(TYPE, "");
        State s = CACHE.get(sp.getUUID());
        if (s != null && s.raw.equals(raw)) return s;
        s = parse(raw);
        CACHE.put(sp.getUUID(), s);
        return s;
    }

    static State parse(String raw) {
        State s = new State();
        s.raw = raw == null ? "" : raw;
        if (s.raw.isEmpty()) return s;
        try {
            JsonObject o = JsonParser.parseString(s.raw).getAsJsonObject();
            if (o.has("did")) for (JsonElement e : o.getAsJsonArray("did")) s.did.add(e.getAsString());
            if (o.has("claimed")) for (JsonElement e : o.getAsJsonArray("claimed")) s.claimed.add(e.getAsString());
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[pathfinder] bad data: {}", e.toString());
        }
        return s;
    }

    static void save(ServerPlayer sp, State s) {
        JsonObject o = new JsonObject();
        JsonArray did = new JsonArray();
        for (String id : s.did) did.add(id);
        JsonArray cl = new JsonArray();
        for (String id : s.claimed) cl.add(id);
        o.add("did", did);
        o.add("claimed", cl);
        s.raw = o.toString();
        sp.setAttached(TYPE, s.raw);
        CACHE.put(sp.getUUID(), s);
    }

    public static void reset(ServerPlayer sp) {
        sp.setAttached(TYPE, "");
        CACHE.remove(sp.getUUID());
        QuestTracker.update(sp);
    }

    // ------------------------------------------------------------ 묻기

    /** 지금 단계 (모두 받았으면 null) */
    public static mmorpg.core.Pathfinder.Step current(ServerPlayer sp) {
        int i = mmorpg.core.Pathfinder.current(state(sp).claimed);
        return i < mmorpg.core.Pathfinder.size() ? mmorpg.core.Pathfinder.steps().get(i) : null;
    }

    public static int currentIndex(ServerPlayer sp) {
        return mmorpg.core.Pathfinder.current(state(sp).claimed);
    }

    public static boolean did(ServerPlayer sp, String id) {
        return state(sp).did.contains(id);
    }

    public static boolean claimed(ServerPlayer sp, String id) {
        return state(sp).claimed.contains(id);
    }

    /** 지금 받을 수 있는지 (지금 단계를 해냄) */
    public static boolean ready(ServerPlayer sp) {
        mmorpg.core.Pathfinder.Step s = current(sp);
        return s != null && state(sp).did.contains(s.id());
    }

    /** 잇달아 받을 수 있는 수 */
    public static int readyCount(ServerPlayer sp) {
        State s = state(sp);
        return mmorpg.core.Pathfinder.claimRun(s.claimed, s.did).size();
    }

    public static boolean finished(ServerPlayer sp) {
        return mmorpg.core.Pathfinder.finished(state(sp).claimed);
    }

    // ------------------------------------------------------------ 해냄

    /** 그 일을 했음 (처음이고 지금 단계면 알림) */
    public static void mark(ServerPlayer sp, String id) {
        if (sp == null || sp.isRemoved() || TYPE == null || mmorpg.core.Pathfinder.step(id) == null) return;
        State s = state(sp);
        if (s.did.contains(id)) return;
        s.did.add(id);
        save(sp, s);
        marks++;
        mmorpg.core.Pathfinder.Step cur = current(sp);
        if (cur != null && cur.id().equals(id)) Tasks.later(10, () -> announceDone(sp, cur));
        QuestTracker.update(sp);
    }

    static void announceDone(ServerPlayer sp, mmorpg.core.Pathfinder.Step s) {
        if (sp.isRemoved()) return;
        Notify.title(sp, "§a§l✔ 길라잡이 · " + s.name(), "§e보상 받기 §7— Shift + F → 가운데 「길라잡이」", 5, 50, 15);
        SkillFx.playFor(sp, "ui.toast.challenge_complete", 1.3, 0.6);
        QuestFx.sparkle(sp, "minecraft:totem_particle");
        sp.sendSystemMessage(link("§a[길라잡이] §f" + s.name() + " §a완료! §7보상: §f" + mmorpg.core.Pathfinder.rewardText(s) + " ", "§e[받기]", "/길라잡이",
                "§7길라잡이 창 열기"));
    }

    /** 1초마다: 상태로 보는 단계 (장비 · 직업 · 룬 칸 …) */
    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 7 || TYPE == null) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isRemoved() || sp.isSpectator()) continue;
            State s = state(sp);
            if (mmorpg.core.Pathfinder.finished(s.claimed)) continue;
            for (mmorpg.core.Pathfinder.Step st : mmorpg.core.Pathfinder.steps()) {
                if (st.check().equals("mark") || s.did.contains(st.id())) continue;
                boolean met;
                try {
                    met = met(sp, st.check());
                } catch (RuntimeException e) {
                    met = false;
                }
                if (met) mark(sp, st.id());
            }
        }
    }

    /** 상태 조건 */
    static boolean met(ServerPlayer sp, String check) {
        return switch (check) {
            case "armor" -> mmorpg.fabric.gear.ArmorSystem.defense(sp) > 0;
            case "weapon" -> mmorpg.fabric.gear.Equipment.weaponStack(sp).getItem() instanceof mmorpg.fabric.RpgWeaponItem;
            case "job" -> mmorpg.fabric.job.JobSystem.job(sp) != null;
            case "socket" -> Quests.runeCount(sp) > 0;
            case "stat" -> {
                mmorpg.fabric.RpgData d = mmorpg.fabric.RpgData.of(sp);
                yield d.str() + d.dex() + d.intel() + d.vit() > 0;
            }
            case "accessory" -> mmorpg.fabric.artifact.ArtifactSystem.worn(sp) > 0;
            case "relic" -> mmorpg.fabric.relic.RelicSystem.board(sp).filled() > 0;
            case "fish" -> mmorpg.fabric.leisure.LeisureData.of(sp).fishCount > 0;
            case "gather" -> mmorpg.fabric.leisure.LeisureData.of(sp).gatherCount > 0;
            case "job2" -> {
                mmorpg.core.Jobs.Job j = mmorpg.fabric.job.JobSystem.job(sp);
                yield j != null && j.advanced();
            }
            default -> false;
        };
    }

    // ------------------------------------------------------------ 받기

    /** 지금 단계 보상 받기 — 받았으면 null, 아니면 까닭 */
    public static String claim(ServerPlayer sp) {
        State s = state(sp);
        mmorpg.core.Pathfinder.Step st = current(sp);
        if (st == null) return "§7길라잡이를 모두 마쳤습니다";
        if (!s.did.contains(st.id())) return "§7아직 「" + st.name() + "」 을(를) 하지 않았습니다 §8(" + st.where() + ")";
        give(sp, st);
        s.claimed.add(st.id());
        save(sp, s);
        claims++;
        String text = mmorpg.core.Pathfinder.rewardText(st);
        Notify.say(sp, "§6[길라잡이] §f" + st.name() + " §7보상: §f" + text);
        SkillFx.playFor(sp, "entity.player.levelup", 1.3, 0.8);
        SkillFx.playFor(sp, "block.amethyst_block.chime", 1.4, 0.7);
        QuestFx.sparkle(sp, "minecraft:totem_particle");
        mmorpg.core.Pathfinder.Step next = current(sp);
        if (next == null) {
            Notify.title(sp, "§6§l길라잡이 완주!", "§f" + text, 5, 80, 20);
            Notify.say(sp, "§6[길라잡이] §e모든 단계를 마쳤습니다! §7이제 자유롭게 — 남은 이야기 · 레이드 · 도감을 채워 보세요");
            SkillFx.playFor(sp, "ui.toast.challenge_complete", 1.0, 0.9);
        } else {
            Notify.title(sp, "§6길라잡이 보상", "§f" + text, 4, 40, 12);
            Tasks.later(30, () -> announceNext(sp, next));
        }
        QuestTracker.update(sp);
        return null;
    }

    /** 잇달아 받기 (받은 수) */
    public static int claimAll(ServerPlayer sp) {
        int n = 0;
        while (n < mmorpg.core.Pathfinder.size() && claim(sp) == null) n++;
        return n;
    }

    static void give(ServerPlayer sp, mmorpg.core.Pathfinder.Step st) {
        long silver = mmorpg.core.Pathfinder.silver(st);
        if (silver > 0) Wallet.give(sp, Economy.Kind.SILVER, silver);
        if (st.reward().gold() > 0) Wallet.give(sp, Economy.Kind.GOLD, st.reward().gold());
        if (st.reward().ticket() > 0) mmorpg.fabric.ui.Inv.give(sp, mmorpg.fabric.rune.RuneItems.ticket(st.reward().ticket(), false));
        if (st.reward().limited() > 0 && mmorpg.fabric.rune.RuneItems.LIMITED_TICKET != null) {
            mmorpg.fabric.ui.Inv.give(sp, new ItemStack(mmorpg.fabric.rune.RuneItems.LIMITED_TICKET, st.reward().limited()));
        }
    }

    /** 다음 단계 안내 (어디서 · 어떻게 · 연출 보기) — 이미 했으면 바로 받기 */
    static void announceNext(ServerPlayer sp, mmorpg.core.Pathfinder.Step st) {
        if (sp.isRemoved()) return;
        int n = mmorpg.core.Pathfinder.index(st.id()) + 1;
        String head = "§b[길라잡이 " + n + "/" + mmorpg.core.Pathfinder.size() + "] §f" + st.name() + " §8— §7" + st.where() + " §8· §7" + st.how() + " ";
        if (did(sp, st.id())) {
            sp.sendSystemMessage(link(head, "§e[받기 — 이미 했음]", "/길라잡이", "§7길라잡이 창 열기"));
            return;
        }
        prepare(sp, st);
        if (!st.scene().isEmpty() && TheaterScenes.has(st.scene())) sp.sendSystemMessage(link(head, "§d[연출 보기]", "/연출 " + st.scene(), "§7이 단계를 그림으로 보기"));
        else sp.sendSystemMessage(Component.literal(head));
    }

    /** 연습 재료: 룬 갈기 (갈 룬이 없으면 일반 룬 하나) · 룬 돌파 (합칠 룬이 없으면 같은 일반 룬 둘) */
    static void prepare(ServerPlayer sp, mmorpg.core.Pathfinder.Step st) {
        try {
            switch (st.id()) {
                case "grind" -> {
                    boolean any = false;
                    for (int i = 0; i < 36 && !any; i++) any = mmorpg.fabric.rune.RuneItems.runeOf(sp.getInventory().getItem(i)) != null;
                    if (!any) give(sp, "§7연습용 룬 하나 — 룬술사에게 가져가 갈아 보세요", 1);
                }
                case "breakthrough" -> {
                    if (mmorpg.fabric.rune.Breakthrough.options(sp).isEmpty()) give(sp, "§7연습용 같은 룬 둘 — 룬술사의 「돌파」 에서 합쳐 보세요", 2);
                }
                default -> {
                }
            }
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[pathfinder] prepare {}", st.id(), e);
        }
    }

    private static void give(ServerPlayer sp, String why, int n) {
        String fam = mmorpg.core.Runes.FAMILY_ORDER.get(0);
        for (int i = 0; i < n; i++) mmorpg.fabric.ui.Inv.give(sp, mmorpg.fabric.rune.RuneItems.stack(fam, "common"));
        Notify.say(sp, "§b[길라잡이] " + why);
    }

    /** 앞 글 + 누르는 글 (명령어) */
    static Component link(String text, String button, String command, String hover) {
        MutableComponent c = Component.literal(text);
        c.append(Component.literal(button).withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(hover)))));
        return c;
    }

    /** 연출 보기 (창의 단추) — 틀었으면 true */
    public static boolean watch(ServerPlayer sp, mmorpg.core.Pathfinder.Step st) {
        if (st == null || st.scene().isEmpty() || !TheaterScenes.has(st.scene())) return false;
        if (!TheaterScenes.calm(sp)) {
            Notify.notify(sp, "§c싸우는 중에는 연출을 볼 수 없습니다", 60);
            return false;
        }
        return TheaterScenes.play(sp, st.scene(), null);
    }

    // ------------------------------------------------------------ 오른쪽 판

    /** 오른쪽 판 줄: {이름, 오른쪽 글} (모두 마쳤으면 null) */
    static String[] panel(ServerPlayer sp) {
        if (TYPE == null) return null;
        mmorpg.core.Pathfinder.Step st = current(sp);
        if (st == null) return null;
        boolean r = did(sp, st.id());
        return new String[] {"길라잡이 · " + st.name(), r ? "받기!" : (mmorpg.core.Pathfinder.index(st.id()) + 1) + "/" + mmorpg.core.Pathfinder.size()};
    }
}
