package mmorpg.fabric.quest;

import com.mojang.serialization.Codec;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 2026-12-24 처음 안내 (사용자 피드백 "초반 아티팩트가 무엇인지 장신구가 무엇인지 장비를 어떻게 착용하는지 룬을 어떻게 착용하고 사용하는지 시각적으로 표현" ·
 * "이거는 듀토리얼 퀘스트로 넣으면 좋을듯"): 직업을 고르면 (서장 「나의 직업」) 세 걸음 — 장비 입기 · 장신구 끼기 · 아티팩트 판 (룬은 서장 「첫 룬」 · 「룬을 손에」).
 * <ul>
 * <li>걸음마다: 큰 글자 카드 (무엇 · 어디서) · 채팅 설명 · 연습용 아이템 (팔아도 골드 없음) · 오른쪽 판 맨 위에 「튜토리얼」 (무엇을 누를지 두 줄) ·
 * 메뉴에서 그 타일 · 가방의 그 아이템이 빛남 (VanillaMenu · VanillaEquip · VanillaRelicPage — {@link #focus})</li>
 * <li>해내면 (1초마다 봄): 완료 카드 · 소리 · 빛 · 무엇이 좋아졌는지 한 줄 → 2초 뒤 다음 걸음</li>
 * <li>/튜토리얼: 다시 보기 (아이템은 없을 때만) · /튜토리얼 건너뛰기</li>
 * </ul>
 * 2026-12-28 사용자 "튜토리얼 퀘스트에 넣었지?" (12-27 "탈거 튜토리얼하고 꾸미기랑 3인칭 모습 보이게 하는법, 룬 갈기 룬 끼우기 튜토리얼도 … 낚시랑 채집 튜토리얼도" ·
 * "룬 뽑기도 넣어"): 사람 창 뒤에 여섯 걸음 — 탈것 · 꾸미기 · 3인칭 모습 · 룬 갈기 · 룬 뽑기 · 낚시 · 채집 (걸음마다 그 연출 먼저 — TheaterScenesGuide). 뒤에 붙여서
 * 하던 사람의 걸음 번호는 그대로. 룬 끼우기는 서장 「룬을 손에」 (메뉴 「스킬」 을 처음 열면 연출 「룬 끼우기」). 해낸 것은 길라잡이 기록 ({@link Pathfinder#did}) 으로 봄
 * — 튜토리얼에서 한 일은 길라잡이 단계로도 남아 보상을 받음.
 */
public final class Guide {
    private Guide() {}

    /** 걸음: id · 이름 · 어디서 (두 줄 — 오른쪽 판) · 설명 (채팅) · 해낸 뒤 한 줄 */
    public record Step(String id, String title, String where, String how, String talk, String done) {}

    public static final List<Step> STEPS = List.of(
            new Step("armor", "장비 입기", "Shift + F → 장비", "가방의 갑옷을 누르면 입음",
                    "§f갑옷§7은 방어력을 올려 받는 피해를 줄입니다. §fShift + F §7메뉴 → §b장비 §7→ 아래 가방의 §f갑옷§7을 누르면 그 칸에 입습니다 (빛나는 것).",
                    "방어력이 올랐습니다 §7(화면 아래 방패 숫자)"),
            new Step("accessory", "장신구 끼기", "Shift + F → 장비", "가방의 반지를 누르면 낌",
                    "§f장신구§7 (반지 둘 · 목걸이 · 귀걸이 · 팔찌) 는 스탯을 더해 줍니다. §b장비 §7쪽에서 가방의 §f반지§7를 누르면 장신구 칸에 낍니다.",
                    "장신구 스탯이 더해졌습니다 §7(장비 쪽 총 스펙)"),
            new Step("relic", "아티팩트 판", "Shift + F → 아티팩트 판", "가방의 아티팩트를 누르면 꽂음",
                    "§f아티팩트§7는 3 × 3 판에 꽂는 돌입니다. 같은 계열을 이어 꽂으면 §e단계§7가 켜져 더 강해집니다. §6아티팩트 판 §7→ 가방의 §f아티팩트§7를 누르세요.",
                    "판에 꽂았습니다 §7— 같은 계열을 이으면 단계가 켜집니다"),
            // 2026-12-24 (2) 사용자 "Shift + 우클릭 … 이것도 튜토리얼로 알려줘야 함": 다른 플레이어 창 (혼자면 PEOPLE_WAIT 틱 뒤 저절로 넘어감)
            new Step("people", "다른 사람과", "다른 플레이어에게 Shift + 우클릭", "일반 모드에서 (룬 모드 아님)",
                    "§f다른 플레이어§7를 §fShift + 우클릭§7하면 그 사람 창이 열립니다 — §f정보 · 친구 · 결투 · 파티 · 거래§7. §e일반 모드§7에서만 열립니다 "
                            + "(F 로 바꾼 룬 모드에서는 스킬이 나갑니다).",
                    "사람 창 — 친구 · 결투 · 파티 · 거래"),
            // 2026-12-28 여섯 걸음 더 (위 설명)
            new Step("mount", "탈것 타보기", "무기 없이 Shift 두 번", "다시 두 번이면 내림 · 메뉴 「탈것」",
                    "§f탈것§7은 누구나 처음부터 하나 (다이어울프). §f무기를 들지 않은 채 Shift§7를 빠르게 두 번 누르면 부르고, 다시 두 번이면 내립니다. "
                            + "메뉴 홈 아래 줄 §f「탈것」§7에서 고르기 · 부르기도 됩니다.",
                    "탈것을 불렀습니다 §7— 먼 길은 타고 가세요"),
            new Step("cosmetic", "꾸미기 · 3인칭 모습", "Shift + F → 꾸미기", "「내 모션 보기」 켜고 F5",
                    "§f꾸미기§7 (무기 스킨 · 오라 · 칭호 · 날개 …) 는 내 몸과 §f장착한 무기 (9번 칸)§7에 입힙니다. 내 모습을 보려면 §b꾸미기 §7→ §f「내 모션 보기」§7를 켜고 "
                            + "§fF5§7 (3인칭).",
                    "내 모션 보기 켜짐 §7— F5 로 3인칭 (1인칭이 거슬리면 다시 끄기)"),
            new Step("grind", "룬 갈기", "룬 공방의 룬술사 에이빈드", "남는 룬 → 조각 · 같은 룬 둘 → 돌파",
                    "쓰지 않는 §f룬§7은 §b룬술사§7에게 갈아 §f룬 조각§7으로 — 조각으로 뽑기권을 삽니다. 같은 룬 둘은 §e돌파§7로 합쳐 별을 올립니다 (최대 6돌).",
                    "룬 조각을 얻었습니다 §7— 같은 룬 둘은 「돌파」"),
            new Step("gacha", "룬 뽑기", "Shift + F → 뽑기", "뽑기권으로 1회 · 10회",
                    "§f룬 뽑기§7: 뽑기권으로 새 룬을 뽑습니다 (상시 · 한정 · 스탯). 초월이 안 나와도 §e천장§7이 쌓여 언젠가는 나옵니다. "
                            + "뽑기권은 룬 조각 · 길라잡이 · 보스 · 퀘스트에서.",
                    "새 룬! §7— 메뉴 「스킬」 에서 룬 칸에 끼우기"),
            new Step("fish", "낚시", "항구의 어부", "낚싯대 받기 → 물에 우클릭 → Shift",
                    "§f낚시§7: 항구 잔교의 §f어부§7에게 낚싯대 (처음 하나는 그냥) → 물가에서 우클릭으로 던지고, 찌가 잠기면 다시 우클릭 → §fShift§7를 누르면 초록 칸이 →, "
                            + "떼면 ← — 물고기를 칸 안에 두면 막대가 찹니다.",
                    "첫 물고기! §7— 도감은 메뉴 가운데 물고기 단추"),
            new Step("gather", "채집", "반짝이는 채집 지점", "우클릭을 꾹 누르고 있기",
                    "§f채집§7: 섬 곳곳의 §f반짝이는 지점§7에 대고 §f우클릭을 꾹§7 — 막대가 차면 캡니다. 빛나는 지점은 세 배 · 캔 자리는 잠시 뒤 다시 (사람마다 따로). "
                            + "물고기 · 채집물은 어부에게서 요리 · 팔기.",
                    "채집했습니다 §7— 요리 재료 · 도감"));
    /** 「다른 사람과」 걸음: 혼자면 안내 뒤 이만큼 (틱) 지나 저절로 끝 (2026-12-28 뒤에 걸음이 더 있어 40초 → 20초 · 연출이 끝난 뒤부터 셈) */
    static final int PEOPLE_WAIT = 400;
    /** 걸음을 시작한 틱 (사람마다 — 저장하지 않음) */
    private static final java.util.Map<java.util.UUID, Long> STEP_AT = new java.util.concurrent.ConcurrentHashMap<>();

    /** 0 = 시작 안 함 · 1 ~ STEPS = 하는 중 (그 걸음) · DONE = 끝 */
    public static AttachmentType<Integer> TYPE;
    static final int DONE = 99;

    static void init() {
        TYPE = AttachmentRegistry.create(Mmorpg.id("guide"), b -> b.persistent(Codec.INT).copyOnDeath().initializer(() -> 0));
        ServerTickEvents.END_SERVER_TICK.register(Guide::tick);
        CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            for (String name : List.of("튜토리얼", "tutorial")) {
                d.register(Commands.literal(name).executes(c -> {
                    restart(c.getSource().getPlayerOrException());
                    return 1;
                }).then(Commands.literal("건너뛰기").executes(c -> {
                    ServerPlayer sp = c.getSource().getPlayerOrException();
                    sp.setAttached(TYPE, DONE);
                    QuestTracker.update(sp);
                    Notify.say(sp, "§7튜토리얼을 건너뛰었습니다. §f/튜토리얼 §7로 다시 볼 수 있습니다.");
                    return 1;
                })));
            }
        });
    }

    static int state(ServerPlayer sp) {
        Integer v = sp.getAttached(TYPE);
        return v == null ? 0 : v;
    }

    /** 지금 걸음 (없으면 null) */
    public static Step current(ServerPlayer sp) {
        int s = state(sp);
        return s >= 1 && s <= STEPS.size() ? STEPS.get(s - 1) : null;
    }

    /** 메뉴에서 빛낼 것 ("armor" · "accessory" · "relic" — 없으면 "") */
    public static String focus(ServerPlayer sp) {
        Step s = current(sp);
        return s == null ? "" : s.id();
    }

    /** 직업을 고른 뒤 (QuestTalk.chooseJob) — 처음이면 시작 */
    public static void start(ServerPlayer sp) {
        if (state(sp) != 0) return;
        waitFree(sp, 0);
    }

    /** 대화창 · 메뉴 · 연출이 끝날 때까지 기다렸다가 첫 걸음 (1분까지) */
    private static void waitFree(ServerPlayer sp, int tries) {
        Tasks.later(tries == 0 ? 40 : 10, () -> {
            if (sp.isRemoved() || state(sp) != 0) return;
            boolean busy = mmorpg.fabric.ui.Forms.isOpen(sp) || sp.containerMenu != sp.inventoryMenu || mmorpg.fabric.vanilla.Cutscene.watching(sp);
            if (busy && tries < 360) {
                waitFree(sp, tries + 1);
                return;
            }
            go(sp, 1, true);
        });
    }

    /** 시험: 그 걸음으로 바로 (아이템 줌) */
    public static void testGo(ServerPlayer sp, int n) {
        go(sp, n, true);
    }

    /** 시험: 알림 · 아이템 · 연출 없이 걸음 번호만 바꿈 (예전 값을 돌려줌 — 되돌리기용) */
    public static int testState(ServerPlayer sp, int n) {
        int was = state(sp);
        sp.setAttached(TYPE, n);
        return was;
    }

    /** /튜토리얼: 처음부터 (아이템은 없을 때만) */
    static void restart(ServerPlayer sp) {
        go(sp, 1, true);
    }

    private static void go(ServerPlayer sp, int n, boolean give) {
        if (n > STEPS.size()) {
            sp.setAttached(TYPE, DONE);
            QuestTracker.update(sp);
            Notify.title(sp, "§6§l튜토리얼 끝!", "§f장비 · 룬 · 탈것 · 꾸미기 · 낚시 · 채집 — 이제 모험으로", 5, 60, 20);
            Notify.say(sp, "§6[튜토리얼] §f끝! §7해 본 일은 §e길라잡이 §7(메뉴 가운데 이정표) 에서 보상 · 다시 보려면 §f/튜토리얼 §7· 기능 그림 설명은 §f/안내서");
            GuideQuests.afterTutorial(sp); // 2026-12-24 다음: 대장간 찾아가기
            return;
        }
        sp.setAttached(TYPE, n);
        STEP_AT.put(sp.getUUID(), Tasks.now()); // 연출이 있으면 안내 때 다시 (announce)
        Step s = STEPS.get(n - 1);
        if (give && !met(sp, s) && !hasItem(sp, s)) giveItem(sp, s);
        QuestTracker.update(sp);
        // 2026-12-24 (2) 사용자 "말로 하면 다 스킵을 때려서 … 애니메이션 같은 연출로": 장비 · 장신구는 먼저 연출 「장비 입기」 (처음엔 끝까지) → 그 뒤 안내
        // 아티팩트 판 · 다른 사람과도 그 걸음의 연출 먼저
        String scene = switch (s.id()) {
            case "armor" -> TheaterScenes.EQUIP;
            case "relic" -> TheaterScenes.RELIC;
            case "people" -> TheaterScenes.PEOPLE;
            case "mount" -> TheaterScenes.MOUNT;
            case "cosmetic" -> TheaterScenes.COSMETIC;
            case "grind" -> TheaterScenes.GRIND;
            case "gacha" -> TheaterScenes.GACHA;
            case "fish" -> TheaterScenes.FISHING;
            case "gather" -> TheaterScenes.GATHER;
            default -> null;
        };
        if (scene != null && !TheaterScenes.seen(sp, scene) && TheaterScenes.play(sp, scene, () -> Tasks.later(10, () -> {
            if (!sp.isRemoved() && state(sp) == n) announce(sp, n, s);
        }))) {
            return;
        }
        announce(sp, n, s);
    }

    /** 걸음 안내 (큰 글자 · 채팅 · 그림 안내서 쪽 · 소리) */
    private static void announce(ServerPlayer sp, int n, Step s) {
        STEP_AT.put(sp.getUUID(), Tasks.now());
        Notify.title(sp, "§e튜토리얼 " + n + "/" + STEPS.size() + " · " + s.title(), "§f" + s.where() + " §7→ §f" + s.how(), 8, 90, 20);
        Notify.say(sp, "§6[튜토리얼 " + n + "/" + STEPS.size() + "] §e" + s.title() + " §8— " + s.talk());
        // 2026-12-24 그림 안내서의 그 쪽 (누르면 열림)
        String page = switch (s.id()) {
            case "armor", "accessory" -> "equip";
            case "relic" -> "relic";
            case "people" -> "people";
            case "grind" -> "runesmith";
            case "gacha" -> "market";
            default -> "";
        };
        if (!page.isEmpty()) sp.sendSystemMessage(HelpBook.link(page));
        // 2026-12-28 연출 다시 보기 (그림 안내서 쪽이 없는 걸음 — 탈것 · 꾸미기 · 낚시 · 채집)
        String again = switch (s.id()) {
            case "mount" -> "탈것";
            case "cosmetic" -> "꾸미기";
            case "fish" -> "낚시";
            case "gather" -> "채집";
            default -> "";
        };
        if (!again.isEmpty()) sp.sendSystemMessage(Pathfinder.link("§7연출 다시 보기: ", "§e[" + again + "]", "/연출 " + again, "§7연출 「" + again + "」"));
        Notify.sound(sp, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8F, 1.2F);
    }

    /** 해냈는지 */
    static boolean met(ServerPlayer sp, Step s) {
        return switch (s.id()) {
            case "armor" -> mmorpg.fabric.gear.ArmorSystem.defense(sp) > 0;
            case "accessory" -> mmorpg.fabric.artifact.ArtifactSystem.worn(sp) > 0;
            case "relic" -> mmorpg.fabric.relic.RelicSystem.board(sp).filled() > 0;
            case "people" -> sp.entityTags().contains(mmorpg.fabric.social.PlayerMenu.SEEN_TAG) || Tasks.now() - STEP_AT.getOrDefault(sp.getUUID(), Tasks.now()) >= PEOPLE_WAIT;
            // 2026-12-28 길라잡이 기록 (계정에 하나 · 차례와 상관없이 — Mounts.summon · Cosmetics.equip · RuneSmith.grind · GachaSystem.draw · 물고기 · 채집 수)
            case "mount" -> Pathfinder.did(sp, "mount") || mmorpg.fabric.mount.Riding.isMounted(sp);
            case "cosmetic" -> mmorpg.fabric.vanilla.VanillaRig.selfView(sp) || Pathfinder.did(sp, "cosmetic");
            case "grind", "gacha", "fish", "gather" -> Pathfinder.did(sp, s.id());
            default -> true;
        };
    }

    /** 그 걸음의 아이템을 가방에 가졌는지 */
    static boolean hasItem(ServerPlayer sp, Step s) {
        for (int i = 0; i < 36; i++) if (matches(s.id(), sp.getInventory().getItem(i))) return true;
        return false;
    }

    /** 가방 칸의 아이템이 그 걸음의 것인지 (빛낼 것 — VanillaEquip · VanillaRelicPage) */
    public static boolean matches(String focus, ItemStack st) {
        if (st == null || st.isEmpty()) return false;
        return switch (focus) {
            case "armor" -> st.getItem() instanceof mmorpg.fabric.gear.RpgArmorItem;
            case "accessory" -> mmorpg.fabric.gear.ArtifactItem.of(st) != null;
            case "relic" -> mmorpg.fabric.gear.RelicItem.of(st) != null;
            case "grind" -> mmorpg.fabric.rune.RuneItems.runeOf(st) != null;
            case "gacha" -> mmorpg.fabric.rune.RuneItems.TICKET != null && st.is(mmorpg.fabric.rune.RuneItems.TICKET);
            default -> false;
        };
    }

    /** 연습용 아이템 (팔아도 골드 없음) */
    static void giveItem(ServerPlayer sp, Step s) {
        try {
            switch (s.id()) {
                case "armor" -> {
                    mmorpg.core.Jobs.Job job = mmorpg.fabric.job.JobSystem.job(sp);
                    String jid = job == null ? "" : job.id();
                    String concept = job != null && mmorpg.core.StatRoles.isMagicJob(job) ? "int" : List.of("guardian", "yggwarden").contains(jid) ? "hp" : "atk"; // 2026-12-25 팔라딘은 브루저 (공격)
                    mmorpg.core.ArmorGear.Def d = mmorpg.core.ArmorGear.def("midgard", concept, "chest");
                    if (d == null && !mmorpg.core.ArmorGear.all().isEmpty()) d = mmorpg.core.ArmorGear.all().get(0);
                    if (d == null) return;
                    ItemStack st = mmorpg.fabric.gear.ArmorData.markNoGold(mmorpg.fabric.gear.ArmorData.roll(d, "common", Math::random));
                    mmorpg.fabric.ui.Inv.give(sp, st);
                }
                case "accessory" -> {
                    mmorpg.core.Artifacts.Art a = mmorpg.core.Artifacts.art("ring", "common");
                    net.minecraft.world.item.Item item = a == null ? null : mmorpg.fabric.gear.GearItems.byId(a.id());
                    if (item != null) mmorpg.fabric.ui.Inv.give(sp, new ItemStack(item));
                }
                case "relic" -> mmorpg.fabric.relic.RelicSystem.grant(sp, "common", null, "튜토리얼");
                // 2026-12-28 연습용 — 한 번 해 본 사람 (길라잡이 기록) 에게는 다시 주지 않음 (/튜토리얼 을 다시 돌려 모으지 않게)
                case "grind" -> {
                    if (!Pathfinder.did(sp, "grind")) {
                        mmorpg.fabric.ui.Inv.give(sp, mmorpg.fabric.rune.RuneItems.stack(mmorpg.core.Runes.FAMILY_ORDER.get(0), "common"));
                        Notify.say(sp, "§6[튜토리얼] §7연습용 룬 하나 — 룬술사에게 가져가 갈아 보세요");
                    }
                }
                case "gacha" -> {
                    if (!Pathfinder.did(sp, "gacha")) {
                        mmorpg.fabric.ui.Inv.give(sp, mmorpg.fabric.rune.RuneItems.ticket(1, false));
                        Notify.say(sp, "§6[튜토리얼] §7뽑기권 한 장 — Shift + F → 뽑기 → 1회");
                    }
                }
                default -> {
                }
            }
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] guide item {}", s.id(), e);
        }
    }

    /** 1초마다: 해낸 걸음 → 완료 카드 · 2초 뒤 다음 */
    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 3) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            Step s = current(sp);
            // 2026-12-24 (2) 연출을 보는 동안은 넘어가지 않음 (그 걸음의 연출 — TheaterScenes)
            if (s == null || mmorpg.fabric.vanilla.Cutscene.watching(sp) || !met(sp, s)) continue;
            int n = state(sp);
            sp.setAttached(TYPE, -n); // 넘어가는 중 (다시 세지 않게)
            Notify.title(sp, "§a§l✔ " + s.title(), "§f" + s.done(), 5, 50, 15);
            Notify.sound(sp, SoundEvents.PLAYER_LEVELUP, 0.7F, 1.4F);
            QuestFx.sparkle(sp, "minecraft:totem_particle");
            Tasks.later(50, () -> {
                if (!sp.isRemoved() && state(sp) == -n) go(sp, n + 1, true);
            });
        }
    }

    /** 오른쪽 판 줄 (하는 중이면 셋 — 머리 · 어디서 · 무엇을) */
    static List<String> panel(ServerPlayer sp) {
        Step s = current(sp);
        if (s == null) return List.of();
        return List.of("튜토리얼 " + state(sp) + "/" + STEPS.size() + " · " + s.title(), s.where(), s.how());
    }

    /** 2026-12-28 낚시 · 채집 걸음의 갈 곳 — 가장 가까운 항구 어부 · 지금 보이는 채집 지점 (판의 길 안내 화살표 줄 — QuestTracker · 없으면 null) */
    public static net.minecraft.world.phys.Vec3 navTarget(ServerPlayer sp) {
        Step s = current(sp);
        if (s == null) return null;
        return switch (s.id()) {
            case "fish" -> mmorpg.fabric.leisure.Fisher.nearestSpot(sp);
            case "gather" -> mmorpg.fabric.leisure.Gathering.nearestFor(sp);
            default -> null;
        };
    }

    /** 그 자리 쪽 방향 0 ~ 7 (내가 보는 쪽 기준 ↑ ↗ → … — VanillaNav 와 같은 셈) */
    public static int dirTo(ServerPlayer sp, net.minecraft.world.phys.Vec3 at) {
        double dx = at.x - sp.getX();
        double dz = at.z - sp.getZ();
        double yaw = Math.toRadians(sp.getYRot());
        double ahead = dx * -Math.sin(yaw) + dz * Math.cos(yaw);
        double right = dx * -Math.cos(yaw) + dz * -Math.sin(yaw);
        return (int) Math.floorMod(Math.round(Math.atan2(right, ahead) / (Math.PI / 4)), 8);
    }

    /** 거리 글자 (VanillaNav 와 같은 꼴) */
    static String distText(double d) {
        return d >= 1000 ? String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000) : Math.round(d) + "m";
    }
}
