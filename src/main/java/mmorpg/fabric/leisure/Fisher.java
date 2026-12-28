package mmorpg.fabric.leisure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.Economy;
import mmorpg.core.Leisure;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldHarbor;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.MenuForm;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 어부 (항구마다 뱃사공 곁 — NPC 열쇠 fisher_&lt;섬&gt;): 낚싯대 (처음 한 번 나무 낚싯대는 그냥 · 은 · 금 · 룬 = 실버 · 세계수 = 골드 · 도감 물고기 수 조건),
 * 팔기 (물고기 · 채집물 · 표류물 모두 — 전설 · 요리 · 그물은 빼고), 요리 (재료가 다 있는 요리를 고르면 바로 — 처음 만든 요리는 요리 도감), 로키의 그물 (로키 연어가
 * 빠져나간 뒤 — 균열 해초 · 공허 수정 · 실버), 도감 열기. 섬을 준비한 뒤에도 없는 항구에는 서버가 켜질 때 세움 (세계 속성 rpg:fisher_&lt;섬&gt;).
 */
public final class Fisher {
    private Fisher() {}

    public static final String KEY = "fisher_";
    static final String FREE_TAG = "rpg_fisher_free_rod";
    static final String PROP = "rpg:fisher_";

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Fisher::tick);
    }

    // ------------------------------------------------------------ 세우기

    /** 잔교 위 어부 자리 (설계 좌표 — 뱃사공 ferry_ 의 맞은편 · 같은 쪽을 봄: FieldHarbor.build) */
    static final double[] SPOT = {1.5, 1, -2.5};

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 200 != 41) return;
        ServerLevel level = server.overworld();
        if (!FieldWorld.isField(level)) return;
        try {
            for (FieldHarbor.Harbor h : FieldHarbor.harbors(FieldWorld.terrain())) {
                if (Props.world(server, PROP + h.island()) != null) continue;
                Blueprint.Mark m = mark(h);
                BlockPos p = BlockPos.containing(m.x(), m.y(), m.z());
                if (!level.isLoaded(p)) continue;
                // 잔교가 아직 없으면 (섬을 준비하기 전) 다음에
                if (level.getBlockState(p.below()).isAir() || !level.getBlockState(p).isAir()) continue;
                spawn(level, h, m);
                Props.setWorld(server, PROP + h.island(), "1");
            }
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[leisure] fisher", e);
        }
    }

    /** 이 항구의 어부 자리표 (세계 좌표) */
    static Blueprint.Mark mark(FieldHarbor.Harbor h) {
        Blueprint b = new Blueprint(h.x(), h.deck(), h.z(), h.facing());
        b.mark(KEY + h.island(), SPOT[0], SPOT[1], SPOT[2], "north");
        return b.marks().get(b.marks().size() - 1);
    }

    static Mannequin spawn(ServerLevel level, FieldHarbor.Harbor h, Blueprint.Mark m) {
        Vec3 at = new Vec3(m.x(), m.y(), m.z());
        Vec3 face = at.add(dir(m.facing()).scale(5)).add(0, 1.6, 0);
        Mannequin npc = NpcData.spawnAt(level, at, face);
        NpcData.setKey(npc, KEY + h.island());
        NpcData.setName(npc, "어부");
        NpcData.refresh(npc, 0);
        mmorpg.fabric.npc.GodNpcs.dressSkin(npc, "rpg:entity/god/fisher", false);
        Mmorpg.LOG.info("[leisure] fisher at {} harbor ({}, {}, {})", h.island(), (int) at.x, (int) at.y, (int) at.z);
        return npc;
    }

    static Vec3 dir(String facing) {
        return switch (facing) {
            case "north" -> new Vec3(0, 0, -1);
            case "east" -> new Vec3(1, 0, 0);
            case "west" -> new Vec3(-1, 0, 0);
            default -> new Vec3(0, 0, 1);
        };
    }

    /** 시험: 이 항구에 어부를 바로 세움 (잔교가 있든 없든) */
    public static Mannequin testSpawn(ServerLevel level, String island) {
        for (FieldHarbor.Harbor h : FieldHarbor.harbors(FieldWorld.terrain())) {
            if (h.island().equals(island)) return spawn(level, h, mark(h));
        }
        return null;
    }

    // ------------------------------------------------------------ 대화

    /** 어부를 누름 (Npcs) */
    public static void talk(ServerPlayer sp, Mannequin npc) {
        if (npc != null) mmorpg.fabric.npc.Portraits.speaking(sp, npc);
        LeisureTutorial.metFisher(sp);
        // 2026-12-28 낚시터 창 (사용자 "낚시터도 UI새로 만들고" — 그림 창 VanillaFishPage: 낚싯대 · 팔기 · 요리 · 그물 · 도감 탭)
        mmorpg.fabric.vanilla.VanillaMenu.openFish(sp, null);
    }

    /** 예전 단추 목록 창 (쓰지 않음 — 낚시터 창으로 바뀜) */
    static void talkList(ServerPlayer sp) {
        LeisureData d = LeisureData.of(sp);
        int fish = Leisure.count("fish", d.found.keySet());
        String body = "§7\"바다든 강이든, 물이 있는 곳엔 물고기가 있지. 찌가 쑥 잠기면 우클릭! 그다음은 손맛이야.\"\n"
                + "§8낚시 숙련 Lv." + d.fishLevel() + " · 채집 숙련 Lv." + d.gatherLevel() + " · 물고기 도감 " + fish + "/" + Leisure.entries("fish").size();
        MenuForm form = new MenuForm("어부", body);
        List<Runnable> acts = new ArrayList<>();
        boolean free = !sp.entityTags().contains(FREE_TAG);
        form.button(free ? "§a나무 낚싯대 받기 §8(처음 한 번)" : "§f낚싯대 사기");
        acts.add(() -> {
            if (free) giveFreeRod(sp);
            else rods(sp);
        });
        long value = sellValue(sp);
        form.button("§e물고기 · 채집물 팔기 §8(" + (value > 0 ? VanillaNum.commas(value) + " 실버" : "팔 것 없음") + ")");
        acts.add(() -> sell(sp));
        form.button("§6요리하기");
        acts.add(() -> cook(sp));
        if (d.loki >= 1) {
            form.button("§2로키의 그물 만들기");
            acts.add(() -> net(sp));
        }
        form.button("§b도감 보기");
        acts.add(() -> LeisureMenus.openDex(sp));
        form.show(sp, sel -> {
            if (sel >= 0 && sel < acts.size()) acts.get(sel).run();
        });
    }

    /** 2026-12-28 처음 한 번 무료 낚싯대를 받을 수 있는지 (낚시터 창 — VanillaFishPage) */
    public static boolean freeRodAvailable(ServerPlayer sp) {
        return !sp.entityTags().contains(FREE_TAG);
    }

    public static void giveFreeRod(ServerPlayer sp) {
        sp.addTag(FREE_TAG);
        mmorpg.fabric.ui.Inv.give(sp, LeisureItems.rod(0));
        Notify.say(sp, "§b[어부] §f\"자, 받아. 물가에서 우클릭으로 던지고, 찌가 잠기면 다시 우클릭이야.\"");
        SkillFx.playFor(sp, "entity.fishing_bobber.throw", 1.0, 0.8);
        LeisureTutorial.firstRod(sp);
    }

    /** 낚싯대 고르기 (다음 등급들) */
    static void rods(ServerPlayer sp) {
        LeisureData d = LeisureData.of(sp);
        int fish = Leisure.count("fish", d.found.keySet());
        MenuForm form = new MenuForm("어부", "§7\"좋은 낚싯대일수록 초록 칸이 넓고, 빨리 물고, 좋은 물고기가 잘 물지.\"");
        List<Leisure.Rod> list = new ArrayList<>(Leisure.rods());
        for (Leisure.Rod r : list) {
            String price = r.gold() > 0 ? "§6골드 " + r.gold() : r.silver() > 0 ? "§f" + VanillaNum.commas(Leisure.rodSilver(r)) + " 실버" : "§a그냥";
            String lock = r.dex() > fish ? " §c(물고기 도감 " + r.dex() + " 필요)" : "";
            form.button(Leisure.gradeCode(r.grade()) + r.name() + " §8· " + price + lock);
        }
        form.show(sp, sel -> {
            if (sel < 0 || sel >= list.size()) return;
            buyRod(sp, list.get(sel));
        });
    }

    public static String buyRod(ServerPlayer sp, Leisure.Rod r) {
        LeisureData d = LeisureData.of(sp);
        int fish = Leisure.count("fish", d.found.keySet());
        if (r.dex() > fish) {
            Notify.notify(sp, "§c물고기 도감 " + r.dex() + "종이 있어야 합니다 §7(지금 " + fish + ")", 60);
            return "dex";
        }
        if (r.gold() > 0) {
            if (!Wallet.pay(sp, Economy.Kind.GOLD, r.gold())) {
                Notify.notify(sp, "§c골드가 모자랍니다", 60);
                return "gold";
            }
        } else if (r.silver() > 0) {
            long cost = Leisure.rodSilver(r);
            if (!Wallet.pay(sp, Economy.Kind.SILVER, cost)) {
                Notify.notify(sp, "§c실버가 모자랍니다 §7(" + VanillaNum.commas(cost) + ")", 60);
                return "silver";
            }
        }
        mmorpg.fabric.ui.Inv.give(sp, LeisureItems.rod(r.tier()));
        Notify.say(sp, "§b[어부] §f" + Leisure.gradeCode(r.grade()) + r.name() + " §f을(를) 샀습니다");
        SkillFx.playFor(sp, "entity.villager.yes", 1.0, 0.7);
        return null;
    }

    /** 팔 수 있는 것의 값 (전설 · 요리 · 그물 빼고) */
    public static long sellValue(ServerPlayer sp) {
        long total = 0;
        for (int i = 0; i < 36; i++) total += price(sp.getInventory().getItem(i));
        return total;
    }

    public static long price(ItemStack st) {
        String id = LeisureItem.idOf(st);
        if (id == null) return 0;
        Leisure.Fish f = Leisure.fishById(id);
        if (f != null) return f.legend() ? 0 : Leisure.fishPrice(f, (f.minSize() + f.maxSize()) / 2) * st.getCount();
        Leisure.Gather g = Leisure.gatherById(id);
        if (g != null) return Leisure.gatherPrice(g) * st.getCount();
        Leisure.Drift dr = Leisure.driftById(id);
        if (dr != null) return Leisure.driftPrice(dr) * st.getCount();
        return 0;
    }

    static void sell(ServerPlayer sp) {
        sellWhere(sp, st -> true);
    }

    /** 2026-12-28 팔 수 있는 것 모두 (낚시터 창 「모두 팔기」) — 받은 실버 (0 = 팔 것 없음) */
    public static long sellAll(ServerPlayer sp) {
        return sellWhere(sp, st -> true);
    }

    /** 2026-12-28 그 종류 (아이템 id) 를 모두 팖 — 받은 실버 */
    public static long sellKind(ServerPlayer sp, String id) {
        return sellWhere(sp, st -> id.equals(LeisureItem.idOf(st)));
    }

    /** 2026-12-28 가방 칸 하나 (0 ~ 35) 를 팖 — 받은 실버 */
    public static long sellSlot(ServerPlayer sp, int slot) {
        if (slot < 0 || slot >= 36) return 0;
        ItemStack target = sp.getInventory().getItem(slot);
        return sellWhere(sp, st -> st == target);
    }

    static long sellWhere(ServerPlayer sp, java.util.function.Predicate<ItemStack> which) {
        long total = 0;
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = sp.getInventory().getItem(i);
            long p = price(st);
            if (p <= 0 || !which.test(st)) continue;
            total += p;
            n += st.getCount();
            sp.getInventory().setItem(i, ItemStack.EMPTY);
        }
        if (total <= 0) {
            Notify.notify(sp, "§7팔 물고기 · 채집물이 없습니다 §8(전설 물고기 · 요리는 팔지 않음)", 60);
            return 0;
        }
        Wallet.give(sp, Economy.Kind.SILVER, total);
        Notify.say(sp, "§b[어부] §f" + n + "개를 팔았습니다 §8· §f+" + VanillaNum.commas(total) + " 실버");
        SkillFx.playFor(sp, "entity.experience_orb.pickup", 1.1, 0.8);
        return total;
    }

    // ------------------------------------------------------------ 요리

    /** 가방의 우리 아이템 수 (id → 수) */
    public static Map<String, Integer> stock(ServerPlayer sp) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < 36; i++) {
            ItemStack st = sp.getInventory().getItem(i);
            String id = LeisureItem.idOf(st);
            if (id != null) out.merge(id, st.getCount(), Integer::sum);
        }
        return out;
    }

    /** 요리 (/요리 · 낚시터 창의 요리 탭) */
    public static void cook(ServerPlayer sp) {
        mmorpg.fabric.vanilla.VanillaMenu.openFish(sp, "cook");
    }

    /** 예전 요리 목록 창 (쓰지 않음) */
    static void cookList(ServerPlayer sp) {
        Map<String, Integer> have = stock(sp);
        LeisureData d = LeisureData.of(sp);
        List<Leisure.Food> list = new ArrayList<>(Leisure.foods());
        StringBuilder body = new StringBuilder("§7재료가 다 있는 요리를 고르면 바로 만듭니다. 음식 버프는 하나만 (새로 먹으면 바뀜).");
        List<String> labels = new ArrayList<>();
        for (Leisure.Food f : list) {
            List<String> miss = new ArrayList<>();
            boolean ok = Leisure.plan(f, have, miss) != null;
            String need = String.join(" · ", f.needs().stream().map(Leisure.Need::text).toList());
            body.append("\n").append(ok ? "§a● " : "§8○ ").append(Leisure.gradeCode(f.grade())).append(f.name()).append(" §7").append(Leisure.buffText(f.buff()))
                    .append(" §8— ").append(need);
            labels.add((ok ? "§a" : "§8") + f.name() + (d.has(f.id()) ? "" : " §e(새)") + (ok ? "" : " §8(재료 부족)"));
        }
        MenuForm form = new MenuForm("요리", body.toString());
        for (String l : labels) form.button(l);
        form.show(sp, sel -> {
            if (sel < 0 || sel >= list.size()) return;
            String why = cookOne(sp, list.get(sel));
            if (why != null) Notify.notify(sp, why, 80);
        });
    }

    /** 요리 하나: 재료를 쓰고 음식을 줌 · 처음이면 요리 도감 — 못 하면 까닭 */
    public static String cookOne(ServerPlayer sp, Leisure.Food f) {
        List<String> miss = new ArrayList<>();
        Map<String, Integer> plan = Leisure.plan(f, stock(sp), miss);
        if (plan == null) return "§c재료가 모자랍니다 §7— " + String.join(" · ", miss);
        for (Map.Entry<String, Integer> e : plan.entrySet()) take(sp, e.getKey(), e.getValue());
        LeisureData d = LeisureData.of(sp);
        boolean fresh = d.record(f.id(), 1, 0);
        d.cooked++;
        d.save(sp);
        mmorpg.fabric.ui.Inv.give(sp, LeisureItems.stack(f.id(), 1));
        CookFx.play(sp, f.id());
        Notify.say(sp, "§6[요리] §f" + Leisure.gradeCode(f.grade()) + f.name() + " §f완성!" + (fresh ? " §e✦ 새 도감!" : ""));
        LeisureDex.afterRecord(sp, f.id(), fresh);
        return null;
    }

    static void take(ServerPlayer sp, String id, int n) {
        int left = n;
        for (int i = 0; i < 36 && left > 0; i++) {
            ItemStack st = sp.getInventory().getItem(i);
            if (!id.equals(LeisureItem.idOf(st))) continue;
            int k = Math.min(left, st.getCount());
            st.shrink(k);
            left -= k;
        }
    }

    // ------------------------------------------------------------ 로키의 그물

    public static final String[][] NET_COST = {{"cape_rift_weed", "5"}, {"rift_void_crystal", "3"}};

    /** 그물 값 (실버) */
    public static long netSilver() {
        return mmorpg.core.SilverScale.amount(40, 52);
    }

    static void net(ServerPlayer sp) {
        makeNet(sp);
    }

    /** 2026-12-28 로키의 그물 만들기 (낚시터 창) — 만들었으면 true */
    public static boolean makeNet(ServerPlayer sp) {
        Map<String, Integer> have = stock(sp);
        List<String> miss = new ArrayList<>();
        for (String[] c : NET_COST) {
            int need = Integer.parseInt(c[1]);
            int got = have.getOrDefault(c[0], 0);
            if (got < need) miss.add(Leisure.entryName(c[0]) + " " + got + "/" + need);
        }
        long silver = netSilver();
        if (!miss.isEmpty()) {
            Notify.notify(sp, "§c그물 재료가 모자랍니다 §7— " + String.join(" · ", miss) + " §8+ " + VanillaNum.commas(silver) + " 실버", 100);
            return false;
        }
        if (!Wallet.pay(sp, Economy.Kind.SILVER, silver)) {
            Notify.notify(sp, "§c실버가 모자랍니다 §7(" + VanillaNum.commas(silver) + ")", 80);
            return false;
        }
        for (String[] c : NET_COST) take(sp, c[0], Integer.parseInt(c[1]));
        mmorpg.fabric.ui.Inv.give(sp, LeisureItems.stack(LeisureItems.NET, 1));
        Notify.say(sp, "§b[어부] §f\"그물이다. 장난꾸러기 연어도 이번엔 못 빠져나갈걸.\" §8(폭포 밑 · 밤)");
        SkillFx.playFor(sp, "block.wool.place", 0.8, 0.9);
        return true;
    }

    /** 실버 숫자 (쉼표) */
    static final class VanillaNum {
        static String commas(long v) {
            return String.format(java.util.Locale.ROOT, "%,d", v);
        }
    }

    static long tickNow() {
        return Tasks.now();
    }
}
