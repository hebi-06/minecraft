package mmorpg.fabric.quest;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.InteractionElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.Economy;
import mmorpg.core.Js;
import mmorpg.core.Leveling;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Props;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.field.FieldWaystones;
import mmorpg.fabric.field.FieldWorld;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-24 의뢰 게시판 (사용자 "서브 퀘스트 같은 것도 만들어서 레벨업을 하게 … 계시판에서 의뢰를 받는거 처럼" · "서브 퀘스트 개념이라서 각 거점마다 게시판을
 * 하나씩 줘서 해당 퀘스트를 클리어하게 할거고 반복퀘는 게시판에 2개씩만 주고 나머지는 휘발성 의뢰임, 예시로 휘발성 의뢰는 수르트 잡기, 반복은 재료 템 모아오기,
 * 근데 반복퀘는 보상이 좀 짜야 함 … 경험치도 다른 퀘스트에 비해 적게 반복퀘는 10분에 한번씩" · 카드 "섬마다 마을에 하나").
 * <ul>
 * <li>규칙 rules_more {@code QUEST_BOARD}: 섬마다 게시판 하나 (그 섬 이동 지점 곁) — 한 번 의뢰 (once: 그 섬 몬스터 처치 · 그 섬 보스) · 반복 의뢰 둘
 *     (repeat: 그 섬 전리품 가져오기 — 보고하고 {@code cooldownSec} 뒤 다시)</li>
 * <li>퀘스트 엔진 그대로 (side "board" · ID sq_board_&lt;id&gt; · 주는 이 board_&lt;섬&gt;): 받기 · 진행 · 길 안내 · 퀘스트 창. 받기 · 보고는 게시판 창
 *     ({@link BoardWindow})</li>
 * <li>보상: 경험치 포인트 = 그 레벨 한 레벨에 드는 경험치 (Leveling.need — 필요 경험치 ×3 뒤) × xp (처치 0.35 · 보스 1 · 월드 보스 1.5 · 반복 0.05),
 *     실버 = 그 몬스터 반복 의뢰 실버 × silver (보스는 레벨 식), 보스는 골드 + 룬 뽑기권. 레벨이 넘으면 경험치 없음 (xpMob — 반복 의뢰와 같음)</li>
 * <li>세계의 게시판: 이동 지점 곁 빈 자리에 보이기만 하는 것 (Polymer — 나무 게시판 모델 · 이름 글자 · 누르는 상자), 가까이 사람이 있을 때만</li>
 * </ul>
 */
public final class QuestBoard {
    private QuestBoard() {}

    private static final Rules R = Rules.get();
    static final Obj CFG = R.root().objOrNull("QUEST_BOARD");
    private static final Obj MONSTERS = R.obj("MONSTERS");
    private static final Obj MONSTER_DROPS = R.obj("MONSTER_DROPS");
    private static final Obj REPEAT_QUESTS = R.obj("REPEAT_QUESTS");
    private static final Obj BOSSES = R.obj("BOSSES");
    public static final String SIDE = "board";
    public static final String GIVER_PREFIX = "board_";
    public static final String ID_PREFIX = SideQuests.SIDE_PREFIX + "board_";
    /** 반복 의뢰의 다시 받는 때 (플레이어 속성 — {퀘스트 ID: 실제 시각 ms}) */
    static final String CD_KEY = "rpg:board_cd";

    /** 게시판 하나: 섬 · 이동 지점 · 이름 · 퀘스트 ID (적힌 차례) */
    public record Board(String island, String stone, String name, List<String> quests) {}

    private static volatile List<Board> boards;

    /** 규칙이 있는지 */
    public static boolean enabled() {
        return CFG != null;
    }

    /** 여관 주인의 몬스터마다 반복 의뢰를 거둠 (반복 의뢰는 게시판의 둘만 — retireInn) */
    public static boolean retiresInn() {
        return CFG != null && CFG.truthy("retireInn");
    }

    static List<Obj> objs(Obj o, String key) {
        List<Obj> l = o == null ? null : o.objsOrNull(key);
        return l == null ? List.of() : l;
    }

    public static List<Board> boards() {
        List<Board> b = boards;
        if (b != null) return b;
        List<Board> out = new ArrayList<>();
        if (CFG != null) {
            for (Obj o : objs(CFG, "boards")) {
                List<String> ids = new ArrayList<>();
                for (Obj q : objs(o, "quests")) ids.add(ID_PREFIX + q.str("id"));
                out.add(new Board(o.str("island"), o.str("stone"), o.str("name"), List.copyOf(ids)));
            }
        }
        boards = b = List.copyOf(out);
        return b;
    }

    public static Board board(String island) {
        for (Board b : boards()) if (b.island().equals(island)) return b;
        return null;
    }

    /** 주는 이 (board_&lt;섬&gt;) 의 게시판 */
    public static Board boardOfGiver(String giver) {
        return giver != null && giver.startsWith(GIVER_PREFIX) ? board(giver.substring(GIVER_PREFIX.length())) : null;
    }

    public static String giverOf(Board b) {
        return GIVER_PREFIX + b.island();
    }

    /** 게시판 의뢰인지 */
    public static boolean isBoard(Quest q) {
        return q != null && SIDE.equals(q.side);
    }

    // ------------------------------------------------------------ 퀘스트 정의 (SideQuests.buildSideQuests 가 덧붙임)

    /** 그 레벨 · 비율의 경험치 포인트 (한 레벨에 드는 경험치 × frac — 1 이상) */
    static int xpPoints(int level, double frac) {
        return (int) Math.max(1, Math.round(Leveling.need(Math.max(0, level)) * frac));
    }

    /** 레벨 식 실버 (반복 의뢰 실버 곡선 — 1렙 10 · 60렙 약 125) */
    static double levelSilver(int level) {
        return 10 + 1.9 * level;
    }

    /** 게시판 의뢰 정의 (Quest.normalizeBuiltin 이 다듬음) */
    static List<JsonObject> buildQuests() {
        List<JsonObject> out = new ArrayList<>();
        if (CFG == null) return out;
        Obj xp = CFG.obj("xp");
        Obj sv = CFG.obj("silver");
        List<Obj> bs = objs(CFG, "boards");
        for (int bi = 0; bi < bs.size(); bi++) {
            Obj b = bs.get(bi);
            String island = b.str("island");
            List<Obj> qs = objs(b, "quests");
            for (int i = 0; i < qs.size(); i++) {
                Obj o = qs.get(i);
                boolean repeat = "repeat".equals(o.str("kind"));
                String type = o.str("type");
                String target = o.str("target");
                int count = (int) o.numOr("count", 1);
                JsonObject q = J.o("id", ID_PREFIX + o.str("id"), "side", SIDE, "ord", 600 + bi * 20 + i, "giver", GIVER_PREFIX + island, "title", o.str("title"),
                        "offer", o.str("text"), "progress", o.str("text"), "done", repeat ? "고마워요! 조금이지만 받아 두세요." : "덕분에 한시름 놓았어요. 정말 고마워요!",
                        "count", count, "repeat", repeat, "requires", "");
                int level;
                double silver;
                JsonArray items = new JsonArray();
                boolean boss = type.equals("boss");
                if (boss) {
                    Obj bd = BOSSES.objOrNull(target);
                    level = bd == null ? 1 : (int) bd.numOr("level", 1);
                    silver = levelSilver(level) * sv.numOr("boss", 10);
                    J.put(q, "type", "boss", "target", target, "targetName", bd != null ? bd.strOr("name", target) : target);
                    items.add(J.o("id", MainQuests.rewardItemId(o.truthy("world") ? "ticket_adv" : "ticket"), "amount", 1));
                } else {
                    Obj m = MONSTERS.objOrNull(target);
                    level = m == null ? 1 : (int) m.numOr("level", 1);
                    Obj rq = REPEAT_QUESTS.objOrNull(target);
                    silver = (rq != null ? rq.numOr("emerald", levelSilver(level)) : levelSilver(level)) * sv.numOr(repeat ? "repeat" : "kill", 1);
                    if (type.equals("collect")) {
                        Obj d = MONSTER_DROPS.obj(target);
                        J.put(q, "type", "collect", "target", d.str("item"), "targetName", d.str("name"));
                    } else {
                        J.put(q, "type", "kill", "target", "rpg:" + target, "targetName", (m != null ? m.str("name") : target) + "(Lv." + level + ")");
                    }
                    J.put(q, "xpMob", target);
                }
                double frac = repeat ? xp.numOr("repeat", 0.05) : boss ? xp.numOr(o.truthy("world") ? "world" : "boss", 1) : xp.numOr("kill", 0.35);
                int s = (int) Math.max(1, Math.round(silver));
                JsonObject reward = J.o("emerald", s, "xp", 0, "points", 0, "weapon", "", "item", JsonNull.INSTANCE, "items", items, "xpPoints", xpPoints(level, frac));
                // 골드: 보스 = 메인 퀘스트 보스 단계와 같은 식, 반복 = 반복 의뢰와 같은 식 (실버 ÷ repeatGoldPer), 처치 = 메인 퀘스트 식
                int gold = boss ? Economy.mainGold(s, true) : repeat ? Economy.repeatGold(s) : Economy.mainGold(s, false);
                if (gold > 0) reward.addProperty("gold", gold);
                J.put(q, "reward", reward, "minLevel", Math.max(1, level - (boss ? 5 : repeat ? 2 : 3)));
                out.add(q);
            }
        }
        return out;
    }

    // ------------------------------------------------------------ 반복 의뢰의 기다림 (실제 시각 — 나갔다 들어와도 이어짐)

    static long cooldownMs() {
        return Math.round((CFG == null ? 600 : CFG.numOr("cooldownSec", 600)) * 1000);
    }

    private static JsonObject cdOf(ServerPlayer sp) {
        String raw = Props.get(sp, CD_KEY);
        try {
            if (raw != null && !raw.isBlank()) return JsonParser.parseString(raw).getAsJsonObject();
        } catch (RuntimeException ignored) {
            // 망가진 기록은 비움
        }
        return new JsonObject();
    }

    /** 반복 의뢰를 다시 받기까지 남은 초 (0 = 받을 수 있음) */
    public static long cooldownLeftSec(ServerPlayer sp, Quest q) {
        if (sp == null || !isBoard(q) || !q.repeat) return 0;
        JsonObject cd = cdOf(sp);
        if (!cd.has(q.id)) return 0;
        long left = cd.get(q.id).getAsLong() - System.currentTimeMillis();
        return left <= 0 ? 0 : (left + 999) / 1000;
    }

    /** 보고한 반복 의뢰: 다시 받는 때를 적음 */
    static void startCooldown(ServerPlayer sp, Quest q) {
        if (!isBoard(q) || !q.repeat) return;
        JsonObject cd = cdOf(sp);
        long now = System.currentTimeMillis();
        cd.entrySet().removeIf(e -> e.getValue().getAsLong() <= now);
        cd.addProperty(q.id, now + cooldownMs());
        Props.set(sp, CD_KEY, cd.toString());
    }

    /** 분:초 (8:20) */
    public static String clock(long sec) {
        long s = Math.max(0, sec);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    // ------------------------------------------------------------ 세계의 게시판 (보이기만 하는 것)

    /** 게시판 자리: 발 (블록 위 바닥) · 앞 (게시판 정면이 보는 쪽 — 이동 지점 쪽 각도) */
    public record Spot(Vec3 feet, float yaw) {}

    private static final Map<String, Spot> SPOTS = new LinkedHashMap<>();
    private static final Map<String, Holder> SHOWN = new LinkedHashMap<>();
    /** 사람이 이만큼 가까우면 세움 · 이보다 멀면 거둠 */
    static final double SHOW = 72, HIDE = 110;

    public static void init() {
        if (!enabled()) return;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (Tasks.now() % 40 == 13) tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            for (Holder h : SHOWN.values()) h.destroy();
            SHOWN.clear();
            SPOTS.clear();
        });
    }

    /** 이동 지점 */
    static FieldWaystones.Stone stoneOf(Board b) {
        for (FieldWaystones.Stone s : FieldWaystones.stones()) if (s.id().equals(b.stone())) return s;
        return null;
    }

    /** 길 안내 자리 (보고하러 갈 곳 — 게시판 앞, 아직 세우지 않았으면 이동 지점) */
    public static Vec3 navAt(String giver) {
        Board b = boardOfGiver(giver);
        if (b == null) return null;
        Spot s = SPOTS.get(b.island());
        if (s != null) return s.feet();
        FieldWaystones.Stone st = stoneOf(b);
        return st == null ? null : Vec3.atBottomCenterOf(st.pos());
    }

    /** 게시판 이름 (주는 이 board_&lt;섬&gt; — 아니면 "") */
    public static String nameOfGiver(String giver) {
        Board b = boardOfGiver(giver);
        return b == null ? "" : b.name();
    }

    /** 자리를 찾음: 이동 지점 둘레 (4 ~ 5칸) 에서 발밑이 단단하고 위 3칸이 비어 있는 첫 곳 (블록이 불러와진 때) */
    static Spot findSpot(ServerLevel level, FieldWaystones.Stone st) {
        BlockPos c = st.pos();
        int[][] offs = {{4, 0}, {-4, 0}, {0, 4}, {0, -4}, {4, 3}, {-4, 3}, {4, -3}, {-4, -3}, {5, 1}, {-5, 1}, {1, 5}, {1, -5}, {5, -2}, {-5, -2}};
        for (int[] o : offs) {
            for (int dy = 2; dy >= -4; dy--) {
                BlockPos at = c.offset(o[0], dy, o[1]);
                if (!level.isLoaded(at)) return null;
                boolean ground = !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty();
                boolean free = level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
                        && level.getBlockState(at.above(2)).getCollisionShape(level, at.above(2)).isEmpty() && level.getFluidState(at).isEmpty();
                if (ground && free) {
                    Vec3 feet = Vec3.atBottomCenterOf(at);
                    Vec3 to = Vec3.atBottomCenterOf(c).subtract(feet);
                    return new Spot(feet, (float) Math.atan2(to.x, to.z));
                }
            }
        }
        return null;
    }

    static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!FieldWorld.isField(level)) return;
        for (Board b : boards()) {
            try {
                FieldWaystones.Stone st = stoneOf(b);
                if (st == null) continue;
                Vec3 c = Vec3.atBottomCenterOf(st.pos());
                double near = Double.MAX_VALUE;
                for (ServerPlayer p : level.players()) near = Math.min(near, p.position().distanceTo(c));
                Holder h = SHOWN.get(b.island());
                if (h != null && (near > HIDE || h.getAttachment() == null)) {
                    h.destroy();
                    SHOWN.remove(b.island());
                    h = null;
                }
                if (h != null || near > SHOW || !level.isLoaded(st.pos())) continue;
                Spot s = SPOTS.get(b.island());
                if (s == null) {
                    s = findSpot(level, st);
                    if (s == null) continue;
                    SPOTS.put(b.island(), s);
                }
                h = new Holder(b, s);
                ChunkAttachment.ofTicking(h, level, s.feet());
                SHOWN.put(b.island(), h);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[board] {}", b.island(), e);
            }
        }
    }

    /** 세계의 게시판 (나무 게시판 모델 · 이름 두 줄 · 누르는 상자) */
    static final class Holder extends ElementHolder {
        final Board board;

        Holder(Board board, Spot s) {
            this.board = board;
            ItemStack st = new ItemStack(Items.PAPER);
            st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("board/quest_board"));
            st.set(DataComponents.CUSTOM_NAME, Component.empty());
            ItemDisplayElement model = new ItemDisplayElement(st);
            model.setBillboardMode(Display.BillboardConstraints.FIXED);
            model.setViewRange(1.5F);
            model.setShadowRadius(0.6F);
            model.setShadowStrength(0.6F);
            model.setLeftRotation(new Quaternionf().rotateY(s.yaw()));
            // 모델 (8, 8, 8) = 엔티티 자리 → 기둥 밑 (y 0) 이 바닥에 닿게 0.5 위로 · 크기 1.25
            model.setTranslation(new Vector3f(0, 0.625F, 0));
            model.setScale(new Vector3f(1.25F, 1.25F, 1.25F));
            model.setDisplaySize(3F, 3F);
            addElement(model);
            TextDisplayElement title = new TextDisplayElement(Component.literal("§6§l의뢰 게시판\n§7" + board.name()));
            title.setBillboardMode(Display.BillboardConstraints.CENTER);
            title.setOffset(new Vec3(0, 2.75, 0));
            title.setBackground(0x44000000);
            title.setShadow(true);
            title.setViewRange(0.6F);
            addElement(title);
            InteractionElement hit = new InteractionElement(new Click(this::open));
            hit.setSize(2.4F, 2.4F);
            addElement(hit);
        }

        void open(ServerPlayer player) {
            // 한 번 누르면 우클릭 · 위치 우클릭이 같이 올 수 있어서 같은 틱 두 번은 한 번으로
            long now = player.level().getGameTime();
            Long last = LAST_OPEN.put(player.getUUID(), now);
            if (last != null && now - last < 4) return;
            Tasks.later(0, () -> {
                if (!player.isRemoved()) BoardWindow.open(player, board, null);
            });
        }

    }

    /**
     * 게시판을 누르는 상자 (Polymer 의 InteractionHandler — 26.3 판의 우클릭 메서드 꼴을 여기서 볼 수 없어서 @Override 없이 여러 꼴을 둠:
     * 있는 것만 불림 · 시험 RpgQuestTests.repeatQuestUnlocks 가 우클릭 메서드를 하나 이상 덮었는지 봄). 좌클릭 (attack) 도 열림
     */
    public static final class Click implements VirtualElement.InteractionHandler {
        final java.util.function.Consumer<ServerPlayer> open;

        public Click(java.util.function.Consumer<ServerPlayer> open) {
            this.open = open;
        }

        public void interact(ServerPlayer player, InteractionHand hand) {
            if (hand == InteractionHand.MAIN_HAND) open.accept(player);
        }

        public void interactAt(ServerPlayer player, InteractionHand hand, Vec3 pos) {
            if (hand == InteractionHand.MAIN_HAND) open.accept(player);
        }

        public void interact(ServerPlayer player, InteractionHand hand, Vec3 pos) {
            if (hand == InteractionHand.MAIN_HAND) open.accept(player);
        }

        @Override
        public void attack(ServerPlayer player) {
            open.accept(player);
        }
    }

    private static final Map<java.util.UUID, Long> LAST_OPEN = new java.util.concurrent.ConcurrentHashMap<>();



    /** 받기 (게시판 창 · 시험 — 받을 수 있을 때만) */
    public static boolean accept(ServerPlayer sp, Quest q) {
        if (sp == null || !isBoard(q) || !Quests.statusOf(sp, q).equals("available")) return false;
        Quests.accept(sp, q);
        return true;
    }

    /** 보고 (게시판 창 · 시험 — 목표를 채웠을 때만): 보상 · 반복 의뢰는 10분 기다림. 가져올 것이 모자라면 false */
    public static boolean turnIn(ServerPlayer sp, Quest q) {
        if (sp == null || !isBoard(q) || !Quests.statusOf(sp, q).equals("ready")) return false;
        if (!Quests.finish(sp, q, QuestRewards.rewardFor(sp, q))) return false;
        startCooldown(sp, q);
        return true;
    }

    /** 시험: 반복 의뢰의 기다림을 지움 */
    public static void clearCooldowns(ServerPlayer sp) {
        Props.set(sp, CD_KEY, "{}");
    }

    /** 시험 · 사진첩: 게시판 자리 (아직 찾지 않았으면 null) · 세워진 게시판 수 */
    public static Spot spotOf(String island) {
        return SPOTS.get(island);
    }

    /** 시험 · 사진첩: 그 섬 게시판의 이동 지점 자리 (없으면 null) */
    public static BlockPos stonePosOf(String island) {
        Board b = board(island);
        FieldWaystones.Stone st = b == null ? null : stoneOf(b);
        return st == null ? null : st.pos();
    }

    public static int shownCount() {
        return SHOWN.size();
    }

    /** 시험: 퀘스트 ID 로 게시판 (없으면 null) */
    public static Board boardOfQuest(String questId) {
        for (Board b : boards()) if (b.quests().contains(questId)) return b;
        return null;
    }

    /** 경험치 · 실버 · 골드 글 (자세히 상자 · 설명 — 받는 사람의 실제 보상) */
    static String rewardLine(ServerPlayer sp, Quest q) {
        Quest.Reward r = QuestRewards.rewardFor(sp, q);
        List<String> parts = new ArrayList<>();
        if (r.xpPoints > 0) parts.add("§b경험치 " + String.format(java.util.Locale.ROOT, "%,d", r.xpPoints));
        else if (!r.capped.isEmpty()) parts.add("§8경험치 없음");
        if (r.emerald > 0) parts.add("§f실버 " + String.format(java.util.Locale.ROOT, "%,d", r.emerald));
        if (r.gold > 0) parts.add("§e골드 " + r.gold);
        for (Quest.RewardItem it : r.items) parts.add("§d" + MainQuests.rewardItemName(it.id) + (it.amount > 1 ? " ×" + it.amount : ""));
        return parts.isEmpty() ? "§8없음" : String.join(" §8· ", parts);
    }

    /** 보이는 숫자 (1,234) */
    static String num(double v) {
        return Js.str(Math.round(v));
    }
}
