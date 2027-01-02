package mmorpg.fabric.character;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import mmorpg.core.CharacterFiles;
import mmorpg.core.CharacterSlots;
import mmorpg.core.Economy;
import mmorpg.core.Jobs;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgLeave;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.quest.CharSelectScene;
import mmorpg.fabric.quest.CharSelectScene.Kind;
import mmorpg.fabric.quest.CharSelectScene.Slot;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.storage.LevelResource;

/**
 * 2026-12-24 캐릭터 여러 개 (사용자 "처음 들어왔을떄 바로 서버로 들어가는게 아니라 캐릭터를 여러개 키울수 있게 하고 싶음" · 카드 "2칸 + 골드로 늘리기" · 같이 쓰는 것
 * "치장(코스메틱)도, 골드도, 창고만, 친구 목록도" · 조작 "직업 선택과 같게" · 지우기 "두 번 확인" · 룬 "엔더상자에서 다른 캐릭터로 룬 스킬을 움기면 거래 횟수가 하나
 * 없어지게, 원래 캐릭터에서 꺼내면 거래 횟수 안늘어남 그리고 거래에서 하면 또 없어지게").
 * <ul>
 * <li>접속하면 캐릭터 고르기 ({@link CharSelectScene} — 사용자가 보낸 사진 그대로: 마을 모퉁이 · 오른쪽에 내 캐릭터 · 왼쪽 흰 글 · 아래 ◀ [슬롯] ▶ · 플레이 /
 * 옵션): A · D (휠) 로 슬롯 · 좌클릭 플레이 (캐릭터 = 들어가기 · 빈 칸 = 만들기 · 잠긴 칸 = 한 번 더 눌러 골드로 열기) · 우클릭 옵션 → 좌클릭 두 번 지우기. 메뉴의
 * 레벨 줄 · /캐릭터 로도 엶 (F 닫기)</li>
 * <li>바꾸기: 같이 쓰는 것 (골드 · 창고 · 치장 · 친구 · 본 튜토리얼) 을 적어 두고 → 우리 나감 정리 ({@link RpgLeave#fire}) → 설정 단계로 되돌림 (Fabric
 * reconfigure — 바닐라가 몸을 세계에서 빼고 플레이어 파일을 저장) → 파일 바꾸기 ({@link CharacterFiles}) → 바닐라가 다시 들여보내며 바꾼 파일을 읽음 → 같이 쓰는 것을
 * 새 몸에 (INIT). 그동안 자원 팩은 다시 보내지 않음 (같은 팩 — 바닐라 클라이언트는 다시 받으면 다시 불러옴)</li>
 * <li>예전 플레이어 = 1번 캐릭터 (룬 주인 열쇠도 UUID 그대로) · 처음 온 사람 = 고르지 않은 새 몸 (0 — 칸을 고르면 그 칸)</li>
 * </ul>
 */
public final class Characters {
    private Characters() {}

    static final String DIR = "rpg_characters";
    /** 접속 뒤 고르기 화면을 여는 틱 (다른 접속 처리 — 세계 판 바뀜 옮기기 등 — 뒤) */
    static final int LOGIN_DELAY = 30;

    static final Map<UUID, Integer> CURRENT = new HashMap<>();
    static final Map<UUID, CharacterFiles.Account> ACCOUNTS = new HashMap<>();
    /** 고르는 중 (서장 시작을 미룸) */
    static final Set<UUID> CHOOSING = new HashSet<>();
    /** 바꾸는 중 (설정 단계 — 자원 팩을 다시 보내지 않음) → 시작 시각 */
    static final Map<UUID, Long> SWAPPING = new ConcurrentHashMap<>();
    /** 바꾼 뒤 들어온 사람 (이번 접속 처음 — 책을 다시 펴지 않음) */
    static final Set<UUID> SWAP_JOIN = ConcurrentHashMap.newKeySet();
    /** 설정 단계로 돌아간 옛 놀이 연결 (그 뒤 보내는 것은 버림 — 남은 참조가 놀이 패킷을 보내면 연결이 끊김) */
    static final Set<Object> DEAD = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    static MinecraftServer server;
    /** 시험: 바꾼 수 · 남긴 자원 팩 수 */
    public static int swaps, keptPacks;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            recoverAll(s);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            server = null;
            ACCOUNTS.clear();
            CURRENT.clear();
            CHOOSING.clear();
            SWAPPING.clear();
            SWAP_JOIN.clear();
        });
        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, s) -> {
            var gp = handler.getOwner();
            if (gp != null) recover(s, gp.id());
        });
        ServerPlayConnectionEvents.INIT.register((handler, s) -> onInit(handler.player));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> s.execute(() -> onJoin(handler.player)));
        RpgLeave.register((handler, s) -> onLeave(handler.player));
        CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            for (String name : List.of("캐릭터", "character")) {
                d.register(Commands.literal(name).executes(c -> {
                    ServerPlayer sp = c.getSource().getPlayerOrException();
                    String why = openMenu(sp);
                    if (why != null) sp.sendSystemMessage(Component.literal("§c" + why));
                    return 1;
                }));
            }
        });
    }

    // ------------------------------------------------------------ 바깥에서

    /** 지금 캐릭터 칸 (1부터 — 고르지 않은 새 몸 · 모르면 1) */
    public static int slot(ServerPlayer sp) {
        Integer s = sp == null ? null : CURRENT.get(sp.getUUID());
        return s == null || s < 1 ? 1 : s;
    }

    /** 룬 주인 열쇠: 1번 캐릭터 = UUID (예전 룬과 같음) · 그 뒤 = UUID#칸 */
    public static String key(ServerPlayer sp) {
        int s = slot(sp);
        return s <= 1 ? sp.getUUID().toString() : sp.getUUID() + "#" + s;
    }

    /** 룬 주인 이름 ("홍길동" · "홍길동 (2번 캐릭터)") */
    public static String label(ServerPlayer sp) {
        int s = slot(sp);
        String n = sp.getName().getString();
        return s <= 1 ? n : n + " (" + s + "번 캐릭터)";
    }

    /** 캐릭터를 고르는 중 (접속 책 — 서장 시작을 미룸) */
    public static boolean choosing(ServerPlayer sp) {
        return sp != null && CHOOSING.contains(sp.getUUID());
    }

    /** 이번 접속이 캐릭터를 바꾼 뒤 다시 들어온 것인지 (JOIN 처리 중 — 처음 접속 처리를 다시 하지 않게) */
    public static boolean swapJoin(ServerPlayer sp) {
        return sp != null && SWAP_JOIN.contains(sp.getUUID());
    }

    /** 시험: 지금 캐릭터 칸을 정함 (파일은 그대로) */
    public static void testSlot(ServerPlayer sp, int slot) {
        CURRENT.put(sp.getUUID(), slot);
    }

    /** 계정 (시험 — 읽은 것, 없으면 null) */
    public static CharacterFiles.Account accountOf(ServerPlayer sp) {
        return sp == null ? null : ACCOUNTS.get(sp.getUUID());
    }

    /** 계정 (없으면 읽거나 만듦) */
    public static CharacterFiles.Account ensureAccount(ServerPlayer sp) {
        return sp == null ? null : account(sp);
    }

    // ------------------------------------------------------------ 파일 자리

    static Path dir(MinecraftServer s, UUID id) {
        return s.getWorldPath(LevelResource.ROOT).resolve(DIR).resolve(id.toString());
    }

    /** 바닐라 플레이어 파일 폴더 (판마다 이름이 다를 수 있어 LevelResource 의 이름으로 찾고 · 없으면 아는 이름들) */
    static Path playerDir(MinecraftServer s) {
        try {
            Object res = LevelResource.class.getField("PLAYER_DATA_DIR").get(null);
            if (res instanceof LevelResource lr) return s.getWorldPath(lr);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // 아래
        }
        Path root = s.getWorldPath(LevelResource.ROOT);
        for (Path p : List.of(root.resolve("players").resolve("data"), root.resolve("playerdata"))) if (Files.isDirectory(p)) return p;
        return root.resolve("playerdata");
    }

    static Path live(MinecraftServer s, UUID id) {
        return playerDir(s).resolve(id + ".dat");
    }

    static Path liveOld(MinecraftServer s, UUID id) {
        return playerDir(s).resolve(id + ".dat_old");
    }

    static Path pendingFile(MinecraftServer s, UUID id) {
        return dir(s, id).resolve("pending.json");
    }

    // ------------------------------------------------------------ 계정

    /** 계정 (없으면 만듦 — 예전 플레이어 = 1번 캐릭터, 처음 온 사람 = 0) */
    static CharacterFiles.Account account(ServerPlayer sp) {
        UUID id = sp.getUUID();
        CharacterFiles.Account a = ACCOUNTS.get(id);
        if (a != null) return a;
        MinecraftServer s = sp.level().getServer();
        try {
            a = CharacterFiles.load(dir(s, id));
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[characters] read account {}", id, e);
        }
        if (a == null) {
            boolean old = mmorpg.fabric.RpgData.of(sp).started();
            a = new CharacterFiles.Account(old ? 1 : 0, CharacterSlots.free());
            if (old) a.chars.put(1, summary(sp, null));
            save(s, id, a);
            Mmorpg.LOG.info("[characters] new account {} · {}", sp.getName().getString(), old ? "existing player = character 1" : "fresh");
        }
        a.slots = CharacterSlots.clamp(a.slots);
        ACCOUNTS.put(id, a);
        CURRENT.put(id, a.current);
        return a;
    }

    static void save(MinecraftServer s, UUID id, CharacterFiles.Account a) {
        try {
            CharacterFiles.save(dir(s, id), a);
        } catch (IOException e) {
            Mmorpg.LOG.warn("[characters] save account {}", id, e);
        }
    }

    /** 지금 몸의 요약 (직업 · 레벨 · 이야기 · 만든 때 · 지금 접속) */
    static CharacterFiles.Summary summary(ServerPlayer sp, CharacterFiles.Summary prev) {
        long now = System.currentTimeMillis();
        String story = "";
        try {
            mmorpg.fabric.quest.Quest q = mmorpg.fabric.quest.Quests.nextMain(sp);
            if (q == null) story = "이야기를 마침";
            else {
                String ch = CharacterSlots.chapterOf(q.id);
                story = ch.isEmpty() ? q.title : ch + " · " + q.title;
            }
        } catch (RuntimeException e) {
            // 이야기를 몰라도 됨
        }
        return new CharacterFiles.Summary(mmorpg.fabric.job.JobSystem.jobOf(sp), sp.experienceLevel, story, prev == null ? now : prev.created(), now);
    }

    /** 서버를 켤 때: 하던 바꾸기를 모두 끝냄 */
    static void recoverAll(MinecraftServer s) {
        Path root = s.getWorldPath(LevelResource.ROOT).resolve(DIR);
        if (!Files.isDirectory(root)) return;
        try (var list = Files.list(root)) {
            for (Path d : list.toList()) {
                try {
                    recover(s, UUID.fromString(d.getFileName().toString()));
                } catch (IllegalArgumentException e) {
                    // 다른 파일
                }
            }
        } catch (IOException e) {
            Mmorpg.LOG.warn("[characters] recover", e);
        }
    }

    /** 한 사람의 하던 바꾸기를 끝냄 (접속 설정 단계 — 플레이어 파일을 읽기 전) */
    static void recover(MinecraftServer s, UUID id) {
        Path d = dir(s, id);
        if (!Files.isRegularFile(CharacterFiles.accountFile(d))) return;
        try {
            CharacterFiles.Account a = CharacterFiles.load(d);
            if (a != null && a.swap != null) {
                CharacterFiles.resume(d, live(s, id), liveOld(s, id), a, System.currentTimeMillis());
                ACCOUNTS.put(id, a);
                CURRENT.put(id, a.current);
                Mmorpg.LOG.info("[characters] finished a swap for {} → character {}", id, a.current);
            }
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[characters] recover {}", id, e);
        }
    }

    // ------------------------------------------------------------ 접속 · 나감

    /** 놀이 연결이 생김 (파일을 읽은 뒤 · JOIN 처리 전): 계정 · 바꾼 뒤면 같이 쓰는 것을 새 몸에 */
    static void onInit(ServerPlayer sp) {
        if (sp == null) return;
        UUID id = sp.getUUID();
        MinecraftServer s = sp.level().getServer();
        boolean swapped = SWAPPING.remove(id) != null;
        ACCOUNTS.remove(id);
        CharacterFiles.Account a = account(sp);
        Path pf = pendingFile(s, id);
        if (Files.isRegularFile(pf)) {
            try {
                JsonObject o = JsonParser.parseString(Files.readString(pf, StandardCharsets.UTF_8)).getAsJsonObject();
                applyShared(sp, o.getAsJsonObject("shared"));
                Files.deleteIfExists(pf);
                swapped = true;
                Mmorpg.LOG.info("[characters] {} now character {} · shared things carried over", sp.getName().getString(), a.current);
            } catch (IOException | RuntimeException e) {
                Mmorpg.LOG.warn("[characters] apply shared {}", id, e);
            }
        }
        if (swapped) SWAP_JOIN.add(id);
    }

    static void onJoin(ServerPlayer sp) {
        if (sp == null || sp.isRemoved()) return;
        UUID id = sp.getUUID();
        CharacterFiles.Account a = account(sp);
        // 바꾼 뒤 들어옴 표시는 잠시 남김 (MinecraftServer.execute 는 서버 스레드에서 바로 돌아 다른 JOIN 처리보다 먼저 지울 수 있었음 — CI 51599033240: 화면 시험이
        // 처음부터 다시 시작됨)
        boolean swapped = SWAP_JOIN.contains(id);
        if (swapped) Tasks.later(20, () -> SWAP_JOIN.remove(id));
        if (swapped && a.current != 0) return;
        if (!loginBook(sp)) {
            if (a.current == 0) assign(sp, a, 1);
            return;
        }
        CHOOSING.add(id);
        Tasks.later(LOGIN_DELAY, () -> {
            if (sp.isRemoved() || sp.hasDisconnected()) {
                CHOOSING.remove(id);
                return;
            }
            if (openSelect(sp, true) == null) {
                CHOOSING.remove(id);
                if (a.current == 0) assign(sp, a, 1);
            }
        });
    }

    /** 접속할 때 고르기 화면을 여는지: 진짜 접속 (시험 서버 · 가짜 · 머리 없는 창 · 화면 시험 클라이언트 빼고) */
    static boolean loginBook(ServerPlayer sp) {
        if (Boolean.getBoolean("mmorpg.probe")) return false;
        return mmorpg.fabric.quest.JobBook.usable(sp);
    }

    static void onLeave(ServerPlayer sp) {
        if (sp == null) return;
        UUID id = sp.getUUID();
        CHOOSING.remove(id);
        CharacterFiles.Account a = ACCOUNTS.get(id);
        MinecraftServer s = sp.level().getServer();
        if (a != null && a.current >= 1 && s != null) {
            a.chars.put(a.current, summary(sp, a.chars.get(a.current)));
            save(s, id, a);
        }
    }

    /** 고르지 않은 새 몸을 칸에 (바꾸기 없이 — 그 칸의 새 캐릭터) */
    static void assign(ServerPlayer sp, CharacterFiles.Account a, int slot) {
        a.current = slot;
        a.chars.put(slot, summary(sp, null));
        CURRENT.put(sp.getUUID(), slot);
        save(sp.level().getServer(), sp.getUUID(), a);
        Mmorpg.LOG.info("[characters] {} starts character {}", sp.getName().getString(), slot);
    }

    // ------------------------------------------------------------ 캐릭터 고르기 (마을 모퉁이)

    /** 메뉴 · /캐릭터: 싸우는 중이 아니면 고르기 화면을 엶 — 못 열면 까닭 */
    public static String openMenu(ServerPlayer sp) {
        if (!mmorpg.fabric.quest.TheaterScenes.calm(sp)) return "싸우는 중에는 캐릭터를 바꿀 수 없습니다";
        if (CharSelectScene.active(sp)) return null;
        return openSelect(sp, false) == null ? "지금은 캐릭터 고르기를 열 수 없습니다 (다른 연출 · 창이 열려 있음)" : null;
    }

    /** 캐릭터 고르기를 엶 (지금 캐릭터 슬롯에서 — 고르지 않은 새 몸이면 첫 빈 슬롯) · login = 접속 고르기 (F 닫기 없음) */
    public static CharSelectScene openSelect(ServerPlayer sp, boolean login) {
        CharacterFiles.Account a = account(sp);
        int start = a.current >= 1 ? a.current - 1 : Math.max(0, a.firstEmpty() - 1);
        UUID id = sp.getUUID();
        return CharSelectScene.open(sp, slots(sp, a), start, countLine(a), login, new CharSelectScene.Actions() {
            @Override
            public void play(CharSelectScene c, Slot s) {
                Characters.play(sp, c, s);
            }

            @Override
            public void delete(CharSelectScene c, Slot s) {
                Characters.delete(sp, c, account(sp), s.no());
            }

            @Override
            public void back(CharSelectScene c) {
                c.close(false, () -> CHOOSING.remove(id));
            }
        }, () -> CHOOSING.remove(id));
    }

    /** "캐릭터 슬롯: 1 / 2" (만든 캐릭터 · 연 슬롯) */
    static String countLine(CharacterFiles.Account a) {
        int made = 0;
        for (int s = 1; s <= a.slots; s++) if (a.chars.containsKey(s) || s == a.current) made++;
        return "캐릭터 슬롯: " + made + " / " + a.slots;
    }

    static List<Slot> slots(ServerPlayer sp, CharacterFiles.Account a) {
        List<Slot> out = new ArrayList<>();
        for (int s = 1; s <= a.slots; s++) {
            CharacterFiles.Summary c = a.chars.get(s);
            boolean cur = s == a.current;
            if (cur) c = summary(sp, c);
            out.add(c == null ? empty(s) : character(s, c, cur));
        }
        int next = CharacterSlots.next(a.slots);
        if (next > 0) out.add(locked(next, Wallet.total(sp, Economy.Kind.GOLD)));
        return out;
    }

    /** 2026-12-25 수호기사 → 팔라딘 (숨긴 수호기사 · 이그드라실 워든 캐릭터는 들어가기 전에도 팔라딘 · 썬더로드로 보임 — JobSystem.replacement) */
    static final List<String> ICONS = List.of("swordsman", "warrior", "mage", "archer", "assassin", "priest", "paladin", "spiritist");

    /** 직업 아이콘 이름 (2차 직업은 바탕 직업 · 직업 없음 = novice) */
    static String iconOf(String job) {
        if (job == null || job.isEmpty()) return "novice";
        job = mmorpg.fabric.job.JobSystem.replacement(job);
        String j = job;
        for (int i = 0; i < 4 && !ICONS.contains(j); i++) {
            Jobs.Job jj = Jobs.job(j);
            if (jj == null || jj.base() == null || jj.base().isEmpty() || jj.base().equals(j)) break;
            j = jj.base();
        }
        if (ICONS.contains(j)) return j;
        Jobs.Job jj = Jobs.job(job);
        if (jj != null && !jj.weapons().isEmpty()) {
            String w = jj.weapons().get(0);
            for (String id : ICONS) {
                Jobs.Job b = Jobs.job(id);
                if (b != null && b.weapons().contains(w)) return id;
            }
        }
        return "novice";
    }

    /** 직업 무기 모델 (배우가 듦 — 직업 첫 무기 종류의 청강 20렙 모양, 없으면 검 · 직업 없음 = 맨손) */
    static String weaponOf(String job) {
        if (job == null || job.isEmpty()) return null;
        Jobs.Job jj = Jobs.job(job);
        String w = jj == null || jj.weapons().isEmpty() ? "sword" : jj.weapons().get(0);
        for (String name : new String[] {w + "_bluesteel_l20", w + "_gold_l20", w + "_iron_l10", "sword_bluesteel_l20"}) {
            if (Characters.class.getResource("/assets/" + Mmorpg.NS + "/items/" + name + ".json") != null) return Mmorpg.NS + ":" + name;
        }
        return null;
    }

    static Slot character(int slot, CharacterFiles.Summary c, boolean cur) {
        String jid = c.job() == null || c.job().isEmpty() ? null : mmorpg.fabric.job.JobSystem.replacement(c.job());
        Jobs.Job job = jid == null ? null : Jobs.job(jid);
        String jobName = job == null ? "견습 모험가" : job.name();
        String played = CharacterSlots.ago(c.played(), System.currentTimeMillis());
        String detail = c.story().isEmpty() ? "" : c.story();
        String when = cur ? "지금 캐릭터" : played.isEmpty() ? "" : "마지막 접속 " + played;
        if (!when.isEmpty()) detail = detail.isEmpty() ? when : detail + " · " + when;
        String line = cur ? "좌클릭하여 모험을 이어가세요." : "좌클릭하여 이 캐릭터로 접속하세요.";
        return new Slot(slot, Kind.CHAR, "[ " + jobName + " · Lv." + c.level() + " ]", detail, line, iconOf(jid), weaponOf(jid), 0, cur);
    }

    static Slot empty(int slot) {
        return new Slot(slot, Kind.EMPTY, "[ 신규 캐릭터 생성 ]", "", "좌클릭하여 캐릭터를 생성하세요.", "plus", null, 0, false);
    }

    static Slot locked(int slot, long gold) {
        long price = CharacterSlots.price(slot);
        return new Slot(slot, Kind.LOCKED, "[ 잠긴 슬롯 ]", "가진 골드 " + gold, "좌클릭하여 " + price + " 골드로 슬롯을 여세요.", "lock", null, price, false);
    }

    /** 플레이 (좌클릭): 캐릭터 = 들어가기 · 빈 칸 = 만들기 · 잠긴 칸 = 열기 (확인을 마친 뒤) */
    static void play(ServerPlayer sp, CharSelectScene c, Slot s) {
        CharacterFiles.Account a = account(sp);
        UUID id = sp.getUUID();
        int slot = s.no();
        switch (s.kind()) {
            case LOCKED -> buy(sp, c, slot);
            case EMPTY -> {
                if (a.current == 0) {
                    c.close(true, () -> {
                        assign(sp, a, slot);
                        CHOOSING.remove(id);
                        sp.sendSystemMessage(Component.literal("§6[캐릭터] §f" + slot + "번 슬롯에서 새 모험을 시작합니다"));
                    });
                } else c.close(true, () -> swap(sp, slot, CharacterFiles.SAVE));
            }
            case CHAR -> {
                if (slot == a.current) {
                    c.close(true, () -> {
                        CHOOSING.remove(id);
                        sp.sendSystemMessage(Component.literal("§6[캐릭터] §f" + slot + "번 캐릭터로 모험을 이어갑니다"));
                    });
                    return;
                }
                String mode = a.current >= 1 ? CharacterFiles.SAVE : CharacterFiles.DISCARD;
                c.close(true, () -> swap(sp, slot, mode));
            }
        }
    }

    static void buy(ServerPlayer sp, CharSelectScene c, int slot) {
        CharacterFiles.Account a = account(sp);
        long price = CharacterSlots.price(slot);
        if (slot != CharacterSlots.next(a.slots) || price < 0 || !Wallet.pay(sp, Economy.Kind.GOLD, price)) {
            c.reset(slots(sp, a), slot - 1, countLine(a));
            c.notice("골드가 모자라요 — " + price + " 골드가 있어야 열 수 있어요");
            return;
        }
        a.slots = slot;
        save(sp.level().getServer(), sp.getUUID(), a);
        Mmorpg.LOG.info("[characters] {} bought slot {} for {} gold", sp.getName().getString(), slot, price);
        c.celebrate(true);
        c.reset(slots(sp, a), slot - 1, countLine(a));
    }

    static void delete(ServerPlayer sp, CharSelectScene c, CharacterFiles.Account a, int slot) {
        MinecraftServer s = sp.level().getServer();
        c.vanish();
        if (slot == a.current) {
            // 지금 캐릭터: 몸을 빼고 지운 뒤 고르지 않은 새 몸으로 (고르기 화면이 다시 열림)
            c.close(false, () -> swap(sp, 0, CharacterFiles.DELETE));
            return;
        }
        try {
            CharacterFiles.delete(dir(s, sp.getUUID()), a, slot, System.currentTimeMillis());
            Mmorpg.LOG.info("[characters] {} deleted character {}", sp.getName().getString(), slot);
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[characters] delete {}", slot, e);
        }
        c.reset(slots(sp, a), slot - 1, countLine(a));
    }

    // ------------------------------------------------------------ 바꾸기

    /**
     * 캐릭터를 바꿈 (to = 칸 — 0 = 고르지 않은 새 몸): 같이 쓰는 것을 적고 · 우리 나감 정리 · 설정 단계로 (몸을 빼고 저장) · 파일을 바꿈. 바닐라가 다시 들여보내며 새 파일을
     * 읽음 (없으면 새 몸 — 서장)
     */
    public static boolean swap(ServerPlayer sp, int to, String mode) {
        if (sp == null || sp.isRemoved() || sp.hasDisconnected()) return false;
        MinecraftServer s = sp.level().getServer();
        UUID id = sp.getUUID();
        CharacterFiles.Account a = account(sp);
        Path d = dir(s, id);
        try {
            JsonObject p = new JsonObject();
            p.addProperty("from", a.current);
            p.addProperty("to", to);
            p.add("shared", captureShared(sp));
            Files.createDirectories(d);
            Files.writeString(pendingFile(s, id), p.toString(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[characters] swap: write shared {}", id, e);
            sp.sendSystemMessage(Component.literal("§c캐릭터를 바꾸지 못했습니다 (저장 오류)"));
            return false;
        }
        if (CharacterFiles.SAVE.equals(mode) && a.current >= 1) a.chars.put(a.current, summary(sp, a.chars.get(a.current)));
        if (to >= 1 && !a.chars.containsKey(to)) a.chars.put(to, new CharacterFiles.Summary("", 1, "", System.currentTimeMillis(), System.currentTimeMillis()));
        CHOOSING.remove(id);
        swaps++;
        Mmorpg.LOG.info("[characters] {} swaps character {} → {} ({})", sp.getName().getString(), a.current, to, mode);
        if (sp.isPassenger()) sp.stopRiding();
        sp.closeContainer();
        mmorpg.fabric.ui.Forms.close(sp);
        SWAPPING.put(id, System.currentTimeMillis());
        RpgLeave.fire(sp.connection, s);
        ServerPlayNetworking.reconfigure(sp);
        try {
            CharacterFiles.swap(d, live(s, id), liveOld(s, id), a, to, mode, System.currentTimeMillis());
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[characters] swap files {} (finished when the player is configured)", id, e);
        }
        CURRENT.put(id, a.current);
        return true;
    }

    /** 같이 쓰는 것 (골드 · 창고 · 친구 · 치장 · 본 튜토리얼) */
    static JsonObject captureShared(ServerPlayer sp) {
        JsonObject o = new JsonObject();
        o.addProperty("gold", Wallet.get(sp, Economy.Kind.GOLD));
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, sp.registryAccess());
        encode(o, "storage", mmorpg.fabric.storage.StorageData.TYPE, sp, ops);
        encode(o, "friends", mmorpg.fabric.social.Friends.TYPE, sp, ops);
        encode(o, "leisure", mmorpg.fabric.leisure.LeisureData.TYPE, sp, ops); // 2026-12-27 도감 · 낚시 · 채집 숙련 (계정에 하나)
        encode(o, "pathfinder", mmorpg.fabric.quest.Pathfinder.TYPE, sp, ops); // 2026-12-27 길라잡이 (새 캐릭터로 보상을 다시 받지 않게)
        String cos = Props.get(sp, mmorpg.fabric.cosmetic.Cosmetics.DATA);
        if (cos != null) o.addProperty("cosmetics", cos);
        JsonArray seen = new JsonArray();
        for (String t : sp.entityTags()) if (t.startsWith(mmorpg.fabric.quest.TheaterScenes.TAG)) seen.add(t);
        o.add("seen", seen);
        return o;
    }

    static <A> void encode(JsonObject o, String key, AttachmentType<A> type, ServerPlayer sp, RegistryOps<JsonElement> ops) {
        if (type == null) return;
        A v = sp.getAttached(type);
        Codec<A> codec = type.persistenceCodec();
        if (v == null || codec == null) return;
        codec.encodeStart(ops, v).resultOrPartial(e -> Mmorpg.LOG.warn("[characters] encode {}: {}", key, e)).ifPresent(j -> o.add(key, j));
    }

    static <A> void decode(JsonObject o, String key, AttachmentType<A> type, ServerPlayer sp, RegistryOps<JsonElement> ops) {
        if (type == null || o == null || !o.has(key)) return;
        Codec<A> codec = type.persistenceCodec();
        if (codec == null) return;
        codec.parse(ops, o.get(key)).resultOrPartial(e -> Mmorpg.LOG.warn("[characters] decode {}: {}", key, e)).ifPresent(v -> sp.setAttached(type, v));
    }

    /** 같이 쓰는 것을 새 몸에 (골드는 지갑 · 은화는 그 캐릭터 것 그대로) — 연결이 막 생긴 때라 보내는 것 없이 값만 (화면은 접속 처리가 맞춤) */
    static void applyShared(ServerPlayer sp, JsonObject o) {
        if (o == null) return;
        if (o.has("gold")) {
            Wallet.Purse cur = sp.getAttachedOrElse(Wallet.TYPE, Wallet.Purse.EMPTY);
            sp.setAttached(Wallet.TYPE, new Wallet.Purse(Math.max(0, o.get("gold").getAsLong()), cur.silver()));
        }
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, sp.registryAccess());
        decode(o, "storage", mmorpg.fabric.storage.StorageData.TYPE, sp, ops);
        decode(o, "friends", mmorpg.fabric.social.Friends.TYPE, sp, ops);
        decode(o, "leisure", mmorpg.fabric.leisure.LeisureData.TYPE, sp, ops);
        decode(o, "pathfinder", mmorpg.fabric.quest.Pathfinder.TYPE, sp, ops);
        if (o.has("cosmetics")) Props.set(sp, mmorpg.fabric.cosmetic.Cosmetics.DATA, o.get("cosmetics").getAsString());
        if (o.has("seen")) for (JsonElement e : o.getAsJsonArray("seen")) sp.addTag(e.getAsString());
    }

    // ------------------------------------------------------------ 창고의 룬

    /**
     * 창고 창의 누름 (EquipClickMixin — 창고 칸): 칸의 룬이 같은 사람의 다른 캐릭터 것이면 거래 1회를 쓰고 이 캐릭터의 것으로 (꺼내는 누름 — 집기 · Shift · 숫자 키 · 버리기 모두
     * 칸을 누름), 남은 거래가 없으면 막음 (true — 창은 바닐라가 되돌림)
     */
    public static boolean storageClick(net.minecraft.world.inventory.AbstractContainerMenu menu, ServerPlayer sp, int slotId) {
        if (!(menu instanceof mmorpg.fabric.storage.StorageWindow.StorageMenu) || slotId < 0 || slotId >= mmorpg.core.Storage.SIZE || slotId >= menu.slots.size()) return false;
        net.minecraft.world.item.ItemStack st = menu.getSlot(slotId).getItem();
        if (st.isEmpty()) return false;
        String no = mmorpg.fabric.rune.RuneTrade.claimFromStorage(sp, st);
        if (no == null) return false;
        sp.sendSystemMessage(Component.literal(no));
        mmorpg.fabric.skill.SkillFx.playFor(sp, "block.note_block.bass", 0.8, 0.6);
        return true;
    }

    // ------------------------------------------------------------ 연결 지킴 (mixin)

    /** 설정 단계로 돌아간 놀이 연결 (switchToConfig 끝 — CharacterSwapMixin) */
    public static void switched(Object playListener) {
        DEAD.add(playListener);
    }

    /**
     * 보내기 직전 (CharacterSwapMixin): 설정 단계로 돌아간 옛 놀이 연결로 가는 것은 버림 (true) · 캐릭터를 바꾸는 중의 설정 단계에서 자원 팩을 다시 보내려 하면 보내지
     * 않고 클라이언트가 받아 쓴 것처럼 대답함 (이미 같은 팩을 쓰는 중 — 바닐라 클라이언트는 같은 팩을 다시 받으면 다시 불러옴: 수십 초)
     */
    public static boolean guardSend(Object listener, Packet<?> packet) {
        if (!DEAD.isEmpty() && listener instanceof ServerGamePacketListenerImpl && DEAD.contains(listener)) return true;
        if (SWAPPING.isEmpty() || !(listener instanceof ServerConfigurationPacketListenerImpl cfg) || !(packet instanceof ClientboundResourcePackPushPacket push)) return false;
        var gp = cfg.getOwner();
        if (gp == null || !SWAPPING.containsKey(gp.id())) return false;
        MinecraftServer s = server;
        if (s == null) return false;
        keptPacks++;
        Mmorpg.LOG.info("[characters] kept resource pack {} for {} (no reload)", push.id(), gp.name());
        s.execute(() -> {
            for (ServerboundResourcePackPacket.Action act : new ServerboundResourcePackPacket.Action[] {ServerboundResourcePackPacket.Action.ACCEPTED,
                    ServerboundResourcePackPacket.Action.DOWNLOADED, ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED}) {
                try {
                    cfg.handleResourcePackResponse(new ServerboundResourcePackPacket(push.id(), act));
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[characters] pack answer {}", act, e);
                }
            }
        });
        return true;
    }
}
