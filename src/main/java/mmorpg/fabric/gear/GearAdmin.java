package mmorpg.fabric.gear;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import mmorpg.core.ArmorGear;
import mmorpg.core.Artifacts;
import mmorpg.core.Js;
import mmorpg.core.Relics;
import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgWeaponItem;
import mmorpg.fabric.ui.ChestForm;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.Slot;
import mmorpg.fabric.ui.UiIcons;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/**
 * 2026-12-23 운영자 장비 도구 (사용자 "장비들을 운영자가 원하는걸 꺼낼수 있게 해주고 부옵션도 마음대로 설정 가능한 명령어도 만들어줘" ·
 * "장비 꺼내는거는 명령어 치면 ui로 나오게 해줘").
 * <ul>
 * <li>{@code /장비꺼내기 [대상]} ({@code /gearbox}) — 상자 창 (6줄, 오른쪽 끝 열 = 단추): 무기 (컨셉 → 레벨 단추 · 그 레벨의 종류 10 ~ 11) · 갑옷 (섬 → 등급 × 세트 → 부위 · 세트 전부)
 *     · 룬 (위 줄 갈래 단추 — 일반 · 희귀 · 고귀 · 영웅 · 초월 · 한정, 그 갈래의 룬) · 장신구 (반지 · 목걸이 · 귀걸이 · 팔찌 — ArtifactItem, 등급 × 종류) · 아티팩트 (신화 유물 — RelicItem,
 *     등급 × 종류, 다섯 종류씩 두 쪽) — 2026-12-23 사용자 "룬하고 무기랑 아티팩트 장신구도". 칸을 누르면 받는 사람의 가방으로 (창은 그대로 — 여러 개 연달아).
 *     단추: 부옵션 (무작위 · 최대치 · 없음 — 무기 · 갑옷) · 강화 (+0 · +5 · +10 · +15 · +20 — 무기 · 갑옷 · 장신구 · 아티팩트).
 * <li>{@code /부옵션} ({@code /subopt}) — 손에 든 무기 · 갑옷 (손이 비었으면 장착한 무기) 의 부옵션 보기 · 추가 · 바꾸기 · 지우기 · 비우기 · 굴리기 · 최대.
 *     종류는 스탯 이름이 있는 옵션 모두 (보통 그 장비에 나오지 않는 것도 — 운영자 마음대로), 값은 −100000 ~ 100000 (0.1 단위), 줄은 여덟까지.
 * </ul>
 * 둘 다 운영자 (게임 마스터 권한) 만.
 */
public final class GearAdmin {
    private GearAdmin() {}

    /** 창 줄 수 (모든 쪽 같음 — 바닐라 상자 창을 다시 쓰므로 쪽을 넘겨도 깜박이지 않음) */
    static final int ROWS = 6;
    /** 오른쪽 끝 열 (단추) — 내용은 0 ~ 7 열 */
    static final int NAV_COL = 8;
    static final int WIDTH = 8;
    public static final int BACK = at(0, NAV_COL);
    public static final int MODE = at(2, NAV_COL);
    public static final int ENH = at(3, NAV_COL);
    public static final int WHO = at(4, NAV_COL);
    public static final int PAGE = at(5, NAV_COL);
    /** 처음 쪽: 위 줄 무기 · 갑옷 · 룬, 아래 줄 장신구 · 아티팩트 (0 ~ 6 열 가운데) */
    public static final int HOME_WEAPONS = at(1, 1);
    public static final int HOME_ARMOR = at(1, 3);
    public static final int HOME_RUNES = at(1, 5);
    public static final int HOME_ACCESSORIES = at(3, 2);
    public static final int HOME_RELICS = at(3, 4);
    /** 세트 쪽: 부위 넷 (2열 1 ~ 4줄 — 위에서 아래로 투구 · 갑옷 · 바지 · 신발) · 세트 전부 · 세트 설명 */
    public static final int SET_ALL = at(2, 5);
    static final int SET_INFO = at(3, 5);
    /** 부옵션 줄 수 끝 · 값 끝 */
    public static final int MAX_LINES = 8;
    static final double LIMIT = 100000;
    /** 강화 단추 차례 */
    static final int[] ENH_STEPS = {0, 5, 10, 15, 20};

    public static int at(int row, int col) {
        return row * 9 + col;
    }

    public enum Page {
        HOME, WEAPONS, CONCEPT, ISLANDS, ISLAND, SET, RUNES, ACCESSORIES, RELICS
    }

    /** 받는 장비의 부옵션 */
    public enum Subs {
        RANDOM("무작위", "등급 수만큼 굴림 (보통 얻을 때와 같음)"),
        MAX("최대치", "등급 수만큼 굴리고 값은 그 레벨의 최대"),
        NONE("없음", "부옵션 없이 (/부옵션 추가 로 직접 넣기)");

        final String label;
        final String desc;

        Subs(String label, String desc) {
            this.label = label;
            this.desc = desc;
        }

        Subs next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** 운영자마다 창 상태 (서버가 켜져 있는 동안 — 다시 열면 보던 쪽 · 단추 그대로) */
    public static final class State {
        public Page page = Page.HOME;
        public String concept;
        /** 컨셉 쪽에서 보는 레벨 (들어올 때 그 컨셉의 가장 높은 레벨) */
        public int level;
        public String island;
        public String set;
        /** 쪽 (아티팩트 — 들어올 때 0) */
        public int sub;
        /** 룬 쪽에서 보는 갈래 (등급 · 한정) */
        public String runeTab = "transcend";
        public Subs subs = Subs.RANDOM;
        public int enh;
        UUID target;
    }

    private static final Map<UUID, State> STATE = new HashMap<>();
    /** 닫기 단추 (다시 그리지 않음) */
    private static final Runnable CLOSE = () -> {};

    record Built(ChestForm form, Map<Integer, Runnable> act) {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((d, access, env) -> register(d));
        mmorpg.fabric.RpgLeave.register((handler, server) -> STATE.remove(handler.player.getUUID()));
    }

    static boolean op(CommandSourceStack s) {
        return s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static State state(ServerPlayer sp) {
        return STATE.computeIfAbsent(sp.getUUID(), k -> new State());
    }

    // ------------------------------------------------------------------ 명령어

    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : List.of("장비꺼내기", "gearbox")) {
            d.register(Commands.literal(name).requires(GearAdmin::op).executes(c -> open(c.getSource().getPlayerOrException(), null))
                    .then(Commands.argument("target", EntityArgument.player())
                            .executes(c -> open(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "target")))));
        }
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("부옵션").requires(GearAdmin::op).executes(c -> list(me(c), null));
        // 추가 <종류> <값>: 종류 이름마다 (한국어 · 영어 키) 그 값
        LiteralArgumentBuilder<CommandSourceStack> addB = Commands.literal("추가");
        // 바꾸기 <번호> <종류> <값> · 바꾸기 <번호> <값> (그 줄의 값만)
        RequiredArgumentBuilder<CommandSourceStack, Integer> lineForSet = line();
        for (Kind k : kinds()) {
            for (String name : k.names()) {
                addB.then(Commands.literal(name).then(value(k.key()).executes(c -> add(me(c), k.key(), fromShown(me(c), k.key(), v(c))))));
                lineForSet.then(Commands.literal(name).then(value(k.key()).executes(c -> set(me(c), n(c), k.key(), fromShown(me(c), k.key(), v(c))))));
            }
        }
        lineForSet.then(value(null).executes(c -> setValue(me(c), n(c), v(c))));
        LiteralCommandNode<CommandSourceStack> add = addB.build();
        LiteralCommandNode<CommandSourceStack> set = Commands.literal("바꾸기").then(lineForSet).build();
        LiteralCommandNode<CommandSourceStack> remove = Commands.literal("지우기").then(line().executes(c -> remove(me(c), n(c)))).build();
        LiteralCommandNode<CommandSourceStack> clear = Commands.literal("비우기").executes(c -> clear(me(c))).build();
        LiteralCommandNode<CommandSourceStack> reroll = Commands.literal("굴리기").executes(c -> reroll(me(c))).build();
        LiteralCommandNode<CommandSourceStack> max = Commands.literal("최대").executes(c -> maxAll(me(c))).build();
        root.then(add).then(set).then(remove).then(clear).then(reroll).then(max);
        // 영어 이름 (같은 갈래로 이어짐)
        root.then(Commands.literal("add").redirect(add)).then(Commands.literal("set").redirect(set)).then(Commands.literal("remove").redirect(remove))
                .then(Commands.literal("clear").executes(c -> clear(me(c)))).then(Commands.literal("reroll").executes(c -> reroll(me(c))))
                .then(Commands.literal("max").executes(c -> maxAll(me(c))));
        LiteralCommandNode<CommandSourceStack> node = d.register(root);
        d.register(Commands.literal("subopt").requires(GearAdmin::op).executes(c -> list(me(c), null)).redirect(node));
    }

    /** 종류 (스탯 키 · 한국어 이름들 — 띄어쓰기 없이) */
    public record Kind(String key, List<String> names) {}

    /** 짧은 한국어 이름 (명령어에 치는 것 — 띄어쓰기 없음 · 이름이 같은 % 종류는 % 를 붙임) */
    private static final Map<String, List<String>> KO = Map.ofEntries(Map.entry("atk", List.of("공격력")), Map.entry("atkFlat", List.of("깡공격력", "깡공")),
            Map.entry("crit", List.of("치명타확률", "치확")), Map.entry("critDmg", List.of("치명타피해", "치피")), Map.entry("hp", List.of("체력")),
            Map.entry("hpPct", List.of("체력%")), Map.entry("def", List.of("방어력")), Map.entry("defPct", List.of("방어력%")), Map.entry("int", List.of("마력")),
            Map.entry("matk", List.of("마력%")), Map.entry("drop", List.of("드랍확률")), Map.entry("raid", List.of("레이드드랍")), Map.entry("exp", List.of("경험치")),
            Map.entry("aspd", List.of("공격속도", "공속")), Map.entry("speed", List.of("이동속도", "이속")), Map.entry("cdr", List.of("쿨감", "재사용감소")),
            Map.entry("rune", List.of("룬피해")), Map.entry("basic", List.of("평타피해")), Map.entry("skill", List.of("스킬피해")), Map.entry("boss", List.of("보스피해")),
            Map.entry("mob", List.of("몬스터피해")), Map.entry("steal", List.of("흡혈")), Map.entry("dodge", List.of("회피")), Map.entry("elem", List.of("원소반응")),
            Map.entry("heal", List.of("치유량")), Map.entry("regen", List.of("재생")), Map.entry("shield", List.of("보호막")), Map.entry("thorns", List.of("가시")),
            Map.entry("silver", List.of("실버")), Map.entry("defBase", List.of("기본방어력")));

    /** 고를 수 있는 종류 (ArmorGear stats 차례 — 이름이 겹치면 뒤의 것은 영어 키만) */
    public static List<Kind> kinds() {
        List<Kind> out = new ArrayList<>();
        java.util.Set<String> used = new java.util.HashSet<>();
        for (String k : ArmorGear.statKinds()) {
            List<String> names = new ArrayList<>();
            for (String n : KO.getOrDefault(k, List.of(ArmorGear.statName(k).replace(" ", "")))) if (!n.isEmpty() && used.add(n)) names.add(n);
            if (used.add(k)) names.add(k);
            out.add(new Kind(k, List.copyOf(names)));
        }
        return out;
    }

    /** 그 이름의 종류 키 (한국어 이름 · 영어 키 — 없으면 null) */
    public static String kindOf(String name) {
        for (Kind k : kinds()) if (k.names().contains(name)) return k.key();
        return null;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> line() {
        return Commands.argument("n", IntegerArgumentType.integer(1, MAX_LINES)).suggests(lineHint());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Double> value(String kind) {
        return Commands.argument("value", DoubleArgumentType.doubleArg(-LIMIT, LIMIT)).suggests(valueHint(kind));
    }

    private static ServerPlayer me(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return c.getSource().getPlayerOrException();
    }

    private static int n(CommandContext<CommandSourceStack> c) {
        return IntegerArgumentType.getInteger(c, "n");
    }

    private static double v(CommandContext<CommandSourceStack> c) {
        return DoubleArgumentType.getDouble(c, "value");
    }

    // ------------------------------------------------------------------ 창

    /** 창을 엶 (target = 받는 사람 — null 이면 나) */
    public static int open(ServerPlayer sp, ServerPlayer target) {
        State st = state(sp);
        st.target = target == null || target == sp ? null : target.getUUID();
        show(sp);
        return 1;
    }

    /** 지금 쪽을 그려 보여 주고, 누르면 그 일을 한 뒤 다시 그림 (닫기 · 창을 닫으면 끝) */
    public static void show(ServerPlayer sp) {
        State st = state(sp);
        Built b = build(sp, st);
        b.form().show(sp, sel -> {
            Runnable r = sel < 0 ? CLOSE : b.act().get(sel);
            if (r == CLOSE) return;
            if (r != null) {
                try {
                    r.run();
                } catch (RuntimeException e) {
                    mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] gear admin", e);
                }
            }
            if (!sp.isRemoved()) show(sp);
        });
    }

    static Built build(ServerPlayer sp, State st) {
        Map<Integer, Runnable> act = new HashMap<>();
        ChestForm f = new ChestForm(title(st), ROWS);
        switch (st.page) {
            case WEAPONS -> weapons(f, act, st);
            case CONCEPT -> concept(sp, f, act, st);
            case ISLANDS -> islands(f, act, st);
            case ISLAND -> island(f, act, st);
            case SET -> set(sp, f, act, st);
            case RUNES -> runes(sp, f, act, st);
            case ACCESSORIES -> accessories(sp, f, act, st);
            case RELICS -> relics(sp, f, act, st);
            default -> home(f, act, st);
        }
        nav(sp, f, act, st);
        return new Built(f, act);
    }

    static String title(State st) {
        String head = "장비 꺼내기";
        return switch (st.page) {
            case WEAPONS -> head + " §8· §7무기";
            case CONCEPT -> {
                WeaponConcepts.Concept c = WeaponConcepts.get(st.concept);
                yield head + " §8· §7무기 · " + (c == null ? "" : c.name());
            }
            case ISLANDS -> head + " §8· §7갑옷";
            case ISLAND -> {
                ArmorGear.Island i = ArmorGear.island(st.island);
                yield head + " §8· §7갑옷 · " + (i == null ? "" : i.name());
            }
            case SET -> head + " §8· §7" + ArmorGear.setName(st.island, st.set);
            case RUNES -> head + " §8· §7룬";
            case ACCESSORIES -> head + " §8· §7장신구";
            case RELICS -> head + " §8· §7아티팩트 " + (st.sub + 1) + "/" + RELIC_PAGES;
            default -> head + " §8· 운영자";
        };
    }

    /** 오른쪽 끝 열: 뒤로 (처음 쪽은 닫기) · 부옵션 · 강화 · 받는 사람 · (아티팩트) 쪽 넘기기 — 빈 곳은 장식 */
    static void nav(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, State st) {
        if (st.page == Page.HOME) {
            f.set(BACK, Slot.of(Icon.sprite("icon_cross"), "§c닫기"));
            act.put(BACK, CLOSE);
        } else {
            f.set(BACK, Slot.of(Icon.sprite("icon_prev"), "§e뒤로").lore("§7" + parentName(st)));
            act.put(BACK, () -> back(st));
        }
        List<String> mode = new ArrayList<>();
        for (Subs s : Subs.values()) mode.add((s == st.subs ? "§a▶ §f" : "§8   ") + s.label + (s == st.subs ? " §7— " + s.desc : ""));
        mode.add("");
        mode.add("§e누르면 바꿈");
        f.set(MODE, Slot.of(Icon.item(UiIcons.of("quill_scroll")), "§b부옵션 §f" + st.subs.label).lore(mode));
        act.put(MODE, () -> st.subs = st.subs.next());
        Slot enh = Slot.of(Icon.item(UiIcons.of("smith_hammer")), "§6강화 §f+" + st.enh).lore("§7받는 장비의 강화 단계 (+0 · +5 · +10 · +15 · +20)", "", "§e누르면 바꿈");
        if (st.enh > 1) enh.count(st.enh);
        f.set(ENH, enh);
        act.put(ENH, () -> st.enh = nextEnh(st.enh));
        ServerPlayer to = receiver(sp, st);
        f.set(WHO, Slot.of(Icon.item(UiIcons.of("person")), "§a받는 사람 §f" + to.getName().getString())
                .lore("§7다른 사람에게 주려면 §f/장비꺼내기 <이름>", "§7부옵션 고치기: 장비를 손에 들고 §f/부옵션").deco());
        int pages = st.page == Page.RELICS ? RELIC_PAGES : 1;
        if (pages > 1) {
            boolean last = st.sub >= pages - 1;
            f.set(PAGE, Slot.of(Icon.sprite(last ? "icon_prev" : "icon_next"), "§e" + (last ? "첫 쪽" : "다음 쪽")).lore("§7지금 " + (st.sub + 1) + " / " + pages + "쪽"));
            act.put(PAGE, () -> st.sub = (st.sub + 1) % pages);
        }
        for (int r = 0; r < ROWS; r++) f.fillRange(at(r, NAV_COL), at(r, NAV_COL) + 1, Slot.PANE);
    }

    static int nextEnh(int now) {
        for (int i = 0; i < ENH_STEPS.length; i++) if (ENH_STEPS[i] > now) return ENH_STEPS[i];
        return ENH_STEPS[0];
    }

    static String parentName(State st) {
        return switch (st.page) {
            case CONCEPT -> "무기 컨셉";
            case ISLAND -> "섬 고르기";
            case SET -> "세트 고르기";
            default -> "처음";
        };
    }

    static void back(State st) {
        st.page = switch (st.page) {
            case CONCEPT -> Page.WEAPONS;
            case ISLAND -> Page.ISLANDS;
            case SET -> Page.ISLAND;
            default -> Page.HOME;
        };
    }

    static ServerPlayer receiver(ServerPlayer sp, State st) {
        if (st.target == null) return sp;
        ServerPlayer p = sp.level().getServer().getPlayerList().getPlayer(st.target);
        return p == null || p.isRemoved() ? sp : p;
    }

    // ---- 처음

    static void home(ChestForm f, Map<Integer, Runnable> act, State st) {
        int weapons = WeaponConcepts.allIds().size();
        f.set(HOME_WEAPONS, Slot.of(look(weaponSample("sword", "mistilteinn", -1)), "§6§l무기").lore("§7컨셉 " + WeaponConcepts.all().size() + "가지 · " + weapons + "자루",
                "§8컨셉 → 종류 × 레벨", "", "§e▶ 누르면 컨셉 고르기"));
        act.put(HOME_WEAPONS, () -> st.page = Page.WEAPONS);
        f.set(HOME_ARMOR, Slot.of(look(armorSample()), "§b§l갑옷").lore("§7섬 " + ArmorGear.islands().size() + "곳 · " + GearItems.armor().size() + "부위",
                "§8섬 → 등급 × 세트 → 부위 · 세트 전부", "", "§e▶ 누르면 섬 고르기"));
        act.put(HOME_ARMOR, () -> st.page = Page.ISLANDS);
        f.set(HOME_RUNES, Slot.of(look(runeSample()), "§5§l룬").lore("§7룬 " + runeCount() + "개 — 등급 다섯 · 한정 룬", "", "§e▶ 누르면 열기"));
        act.put(HOME_RUNES, () -> st.page = Page.RUNES);
        f.set(HOME_ACCESSORIES, Slot.of(look(artifactSample()), "§d§l장신구").lore("§7반지 · 목걸이 · 귀걸이 · 팔찌 × 등급 " + Artifacts.all().size() + "개",
                "", "§e▶ 누르면 열기"));
        act.put(HOME_ACCESSORIES, () -> st.page = Page.ACCESSORIES);
        f.set(HOME_RELICS, Slot.of(look(relicSample()), "§6§l아티팩트").lore("§7신화 유물 " + relicTypes().size() + "종 × 등급 " + Relics.all().size() + "개", "",
                "§e▶ 누르면 열기"));
        act.put(HOME_RELICS, () -> {
            st.page = Page.RELICS;
            st.sub = 0;
        });
    }

    // ---- 무기

    /** 컨셉 판: 등급마다 새 줄 (한 줄에 여덟 — 가운데 맞춤): 일반 두 줄 · 희귀 · 고귀 · 영웅 · 초월 */
    static void weapons(ChestForm f, Map<Integer, Runnable> act, State st) {
        int row = 0;
        for (String g : ArmorGear.grades()) {
            List<WeaponConcepts.Concept> cs = WeaponConcepts.ofGrade(g);
            for (int i = 0; i < cs.size() && row < ROWS; i += WIDTH, row++) {
                List<WeaponConcepts.Concept> line = cs.subList(i, Math.min(cs.size(), i + WIDTH));
                int c0 = (WIDTH - line.size()) / 2;
                for (int k = 0; k < line.size(); k++) {
                    WeaponConcepts.Concept c = line.get(k);
                    int slot = at(row, c0 + k);
                    f.set(slot, conceptTile(c));
                    act.put(slot, () -> {
                        st.concept = c.key();
                        st.level = c.maxLevel();
                        st.page = Page.CONCEPT;
                    });
                }
            }
        }
    }

    /** 무기 판의 그 컨셉 칸 번호 (없으면 -1 — 시험) */
    public static int conceptSlot(String key) {
        int row = 0;
        for (String g : ArmorGear.grades()) {
            List<WeaponConcepts.Concept> cs = WeaponConcepts.ofGrade(g);
            for (int i = 0; i < cs.size() && row < ROWS; i += WIDTH, row++) {
                List<WeaponConcepts.Concept> line = cs.subList(i, Math.min(cs.size(), i + WIDTH));
                for (int k = 0; k < line.size(); k++) if (line.get(k).key().equals(key)) return at(row, (WIDTH - line.size()) / 2 + k);
            }
        }
        return -1;
    }

    static Slot conceptTile(WeaponConcepts.Concept c) {
        List<String> lv = new ArrayList<>();
        for (int l : c.levels()) lv.add(String.valueOf(l));
        List<String> names = new ArrayList<>();
        for (String t : types(c)) names.add(WeaponConcepts.typeName(t));
        return Slot.of(look(weaponSample(types(c).isEmpty() ? "sword" : types(c).get(0), c.key(), -1)), ArmorGear.gradeColor(c.grade(), false) + "§l" + c.name())
                .lore("§7" + ArmorGear.gradeName(c.grade()) + " · 레벨 " + String.join(" · ", lv), "§8" + String.join(" · ", names), "", "§e▶ 누르면 종류 · 레벨 고르기");
    }

    /** 무기 종류 보이는 차례 (근접 → 방패 → 원거리 · 마법 — 없는 종류는 뺌, 모르는 종류는 끝에) */
    static final List<String> TYPE_SHOW = List.of("sword", "greatsword", "dagger", "axe", "lance", "scythe", "hammer", "shield", "bow", "wand", "scepter", "tome");
    /** 컨셉 쪽: 위 줄 = 레벨 단추 (고른 것 아래 초록 판), 셋째 줄부터 = 그 레벨의 종류 네 칸씩 (2 ~ 5열 — 끝 줄은 가운데) */
    static final int TYPE_COLS = 4;
    static final int TYPE_ROW0 = 2;

    /** 그 컨셉의 무기 종류 (아이템이 있는 것만 — 보통 10종, 레바테인은 마검까지 11종) */
    static List<String> types(WeaponConcepts.Concept c) {
        List<String> all = new ArrayList<>();
        for (String t : WeaponConcepts.types(c)) if (RpgItems.byId(WeaponConcepts.id(t, c.key(), c.minLevel())) != null) all.add(t);
        List<String> out = new ArrayList<>();
        for (String t : TYPE_SHOW) if (all.contains(t)) out.add(t);
        for (String t : all) if (!out.contains(t)) out.add(t);
        return out;
    }

    /** 컨셉 쪽의 그 레벨 단추 칸 번호 (없으면 -1 — 시험) */
    public static int levelTabSlot(String concept, int level) {
        WeaponConcepts.Concept c = WeaponConcepts.get(concept);
        if (c == null) return -1;
        List<Integer> lv = c.levels();
        int i = lv.indexOf(level);
        int n = Math.min(WIDTH, lv.size());
        return i < 0 || i >= WIDTH ? -1 : at(0, (WIDTH - n) / 2 + i);
    }

    /** 컨셉 쪽의 그 종류 칸 번호 (보는 레벨의 그 종류 — 없으면 -1, 시험) */
    public static int weaponSlot(String concept, String type) {
        WeaponConcepts.Concept c = WeaponConcepts.get(concept);
        if (c == null) return -1;
        List<String> ts = types(c);
        int i = ts.indexOf(type);
        if (i < 0) return -1;
        int row = TYPE_ROW0 + i / TYPE_COLS;
        int inRow = Math.min(TYPE_COLS, ts.size() - (i / TYPE_COLS) * TYPE_COLS);
        return row < ROWS ? at(row, (WIDTH - inRow) / 2 + i % TYPE_COLS) : -1;
    }

    static void concept(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, State st) {
        WeaponConcepts.Concept c = WeaponConcepts.get(st.concept);
        if (c == null) {
            st.page = Page.WEAPONS;
            weapons(f, act, st);
            return;
        }
        if (!c.levels().contains(st.level)) st.level = c.maxLevel();
        for (int lv : c.levels()) {
            int slot = levelTabSlot(c.key(), lv);
            if (slot < 0) continue;
            boolean on = lv == st.level;
            Slot tab = Slot.of(Icon.item(UiIcons.of("level_badge")), (on ? "§a▶ " : "§f") + "Lv." + lv).lore(on ? "§a보는 중" : "§e누르면 이 레벨의 무기");
            if (lv > 1) tab.count(lv);
            f.set(slot, tab);
            if (on) f.set(slot + 9, Slot.of(Icon.sprite("pane_yes"), "").deco());
            act.put(slot, () -> st.level = lv);
        }
        for (String type : types(c)) {
            int slot = weaponSlot(c.key(), type);
            RpgWeaponItem item = RpgItems.byId(WeaponConcepts.id(type, c.key(), st.level));
            if (slot < 0 || item == null) continue;
            f.set(slot, Slot.of(new ItemStack(item), ArmorGear.gradeColor(c.grade(), false) + WeaponConcepts.title(c, type) + " §7Lv." + st.level).lore(hint(st)));
            act.put(slot, () -> give(sp, st, makeWeapon(item, st.subs, st.enh)));
        }
    }

    // ---- 갑옷

    /** 섬 판: 여섯씩 두 줄 (1 · 3줄 — 가운데 맞춤) */
    static void islands(ChestForm f, Map<Integer, Runnable> act, State st) {
        List<ArmorGear.Island> all = ArmorGear.islands();
        for (int i = 0; i < all.size(); i++) {
            int slot = islandSlotAt(i, all.size());
            if (slot < 0) continue;
            ArmorGear.Island is = all.get(i);
            int sets = 0;
            for (String g : ArmorGear.grades()) sets += ArmorGear.sets(is.key(), g).size();
            f.set(slot, Slot.of(look(islandSample(is)), "§f§l" + is.name() + " §7Lv." + is.level()).lore("§7세트 " + sets + "개 · 등급 다섯", "", "§e▶ 누르면 세트 고르기"));
            act.put(slot, () -> {
                st.island = is.key();
                st.page = Page.ISLAND;
            });
        }
    }

    static int islandSlotAt(int i, int n) {
        int per = 6;
        int rows = (n + per - 1) / per;
        int row = i / per;
        int inRow = Math.min(per, n - row * per);
        int r = rows <= 3 ? 1 + row * 2 : row;
        if (r >= ROWS) return -1;
        return at(r, (WIDTH - inRow) / 2 + i % per);
    }

    /** 섬 판의 그 섬 칸 번호 (없으면 -1 — 시험) */
    public static int islandSlot(String key) {
        List<ArmorGear.Island> all = ArmorGear.islands();
        for (int i = 0; i < all.size(); i++) if (all.get(i).key().equals(key)) return islandSlotAt(i, all.size());
        return -1;
    }

    /** 섬 쪽: 줄 = 등급 (일반 ~ 초월) · 칸 = 그 등급의 세트 (가운데 맞춤) */
    static void island(ChestForm f, Map<Integer, Runnable> act, State st) {
        ArmorGear.Island is = ArmorGear.island(st.island);
        if (is == null) {
            st.page = Page.ISLANDS;
            islands(f, act, st);
            return;
        }
        List<String> grades = ArmorGear.grades();
        for (String g : grades) {
            for (String concept : ArmorGear.sets(is.key(), g)) {
                int slot = setSlot(is.key(), concept);
                if (slot < 0) continue;
                f.set(slot, setTile(is, concept, g));
                act.put(slot, () -> {
                    st.set = concept;
                    st.page = Page.SET;
                });
            }
        }
    }

    /** 섬 쪽의 그 세트 칸 번호 (없으면 -1 — 시험) */
    public static int setSlot(String island, String concept) {
        List<String> grades = ArmorGear.grades();
        int r0 = Math.max(0, (ROWS - grades.size()) / 2);
        for (int gi = 0; gi < grades.size() && r0 + gi < ROWS; gi++) {
            List<String> sets = ArmorGear.sets(island, grades.get(gi));
            int k = sets.indexOf(concept);
            if (k >= 0) {
                int c0 = Math.max(0, (WIDTH - sets.size()) / 2);
                return c0 + k < WIDTH ? at(r0 + gi, c0 + k) : -1;
            }
        }
        return -1;
    }

    static Slot setTile(ArmorGear.Island is, String concept, String grade) {
        ArmorGear.Def d = ArmorGear.def(is.key(), concept, "chest");
        return Slot.of(look(ArmorData.create(d, grade, List.of(), 0)), ArmorGear.gradeColor(grade, false) + "§l" + ArmorGear.setName(is.key(), concept))
                .lore(setLines(concept, grade, "§e▶ 누르면 부위 고르기"));
    }

    static List<String> setLines(String concept, String grade, String last) {
        List<String> out = new ArrayList<>();
        ArmorGear.Concept c = ArmorGear.concept(concept);
        out.add("§7" + ArmorGear.gradeName(grade) + (c == null ? "" : c.raw() ? " · 깡 방어" : " · 주옵션 " + ArmorGear.statName(c.stat())));
        if ("transcend".equals(grade) && c != null && c.ability() != null) out.add("§c특수 능력 「" + c.abilityName() + "」");
        out.add("");
        out.add(last);
        return out;
    }

    /** 세트 쪽: 부위 넷 (2열 1 ~ 4줄) · 세트 전부 · 세트 설명 */
    static void set(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, State st) {
        ArmorGear.Island is = ArmorGear.island(st.island);
        String grade = ArmorGear.gradeOf(st.island, st.set);
        if (is == null || grade == null) {
            st.page = Page.ISLAND;
            island(f, act, st);
            return;
        }
        String color = ArmorGear.gradeColor(grade, false);
        String name = ArmorGear.setName(is.key(), st.set);
        List<ArmorGear.Def> defs = new ArrayList<>();
        for (int k = 0; k < ArmorGear.PIECES.size(); k++) {
            String piece = ArmorGear.PIECES.get(k);
            ArmorGear.Def d = ArmorGear.def(is.key(), st.set, piece);
            if (d == null || GearItems.armorItem(d) == null) continue;
            defs.add(d);
            int slot = at(1 + k, 2);
            f.set(slot, Slot.of(ArmorData.create(d, grade, List.of(), 0), color + name + " " + ArmorGear.pieceName(piece)).lore(hint(st)));
            act.put(slot, () -> give(sp, st, makeArmor(d, grade, st.subs, st.enh)));
        }
        f.set(SET_ALL, Slot.of(look(ArmorData.create(ArmorGear.def(is.key(), st.set, "chest"), grade, List.of(), 0)), "§e§l세트 전부 받기")
                .lore("§7투구 · 갑옷 · 바지 · 신발 " + defs.size() + "부위", "§8부옵션 " + st.subs.label + " · 강화 +" + st.enh, "", "§e▶ 누르면 받기"));
        act.put(SET_ALL, () -> {
            for (ArmorGear.Def d : defs) give(sp, st, makeArmor(d, grade, st.subs, st.enh));
        });
        f.set(SET_INFO, Slot.of(Icon.item(UiIcons.of("armor_emblem")), color + "§l" + name).lore(setLines(st.set, grade, "§8" + is.name() + " · 요구 레벨 " + is.level()))
                .deco());
    }

    /** 세트 쪽의 그 부위 칸 번호 (시험) */
    public static int pieceSlot(String piece) {
        int k = ArmorGear.PIECES.indexOf(piece);
        return k < 0 ? -1 : at(1 + k, 2);
    }

    // ---- 룬 · 장신구 · 아티팩트

    /** 룬 계열 (보이는 계열 · 한정 계열 차례 — 숨긴 계열 빼고) */
    static List<String> runeFamilies() {
        List<String> out = new ArrayList<>();
        for (String fam : mmorpg.core.Runes.ACTIVE_FAMILIES) if (!mmorpg.core.Runes.hidden(fam) && !out.contains(fam)) out.add(fam);
        return out;
    }

    /** 룬 하나 (계열 · 등급 — 지금 룬은 계열마다 등급 하나) */
    public record RuneRef(String family, String grade) {}

    /** 룬 쪽 갈래: 등급 다섯 (한정 룬 빼고) + 한정 룬 */
    public static final String LIMITED_TAB = "limited";

    static List<String> runeTabs() {
        List<String> out = new ArrayList<>(mmorpg.core.Runes.GRADE_ORDER);
        out.add(LIMITED_TAB);
        return out;
    }

    /** 그 갈래의 룬 (계열 차례) */
    static List<RuneRef> runesIn(String tab) {
        List<RuneRef> out = new ArrayList<>();
        boolean lim = LIMITED_TAB.equals(tab);
        for (String fam : runeFamilies()) {
            if (mmorpg.core.Runes.limited(fam) != lim) continue;
            for (String g : mmorpg.core.Runes.GRADE_ORDER) {
                if (!lim && !g.equals(tab)) continue;
                if (!mmorpg.fabric.rune.RuneItems.stack(fam, g).isEmpty()) out.add(new RuneRef(fam, g));
            }
        }
        return out;
    }

    static int runeCount() {
        int n = 0;
        for (String tab : runeTabs()) n += runesIn(tab).size();
        return n;
    }

    /** 룬 쪽의 그 갈래 단추 칸 번호 (위 줄 — 없으면 -1, 시험) */
    public static int runeTabSlot(String tab) {
        List<String> tabs = runeTabs();
        int i = tabs.indexOf(tab);
        return i < 0 || i >= WIDTH ? -1 : at(0, (WIDTH - Math.min(WIDTH, tabs.size())) / 2 + i);
    }

    /** 룬 쪽 (그 갈래를 볼 때) 의 그 룬 칸 번호 (셋째 줄부터 여덟씩 — 그 갈래에 없으면 -1, 시험) */
    public static int runeSlot(String tab, String family, String grade) {
        List<RuneRef> list = runesIn(tab);
        int i = list.indexOf(new RuneRef(family, grade));
        if (i < 0) return -1;
        int row = TYPE_ROW0 + i / WIDTH;
        int inRow = Math.min(WIDTH, list.size() - (i / WIDTH) * WIDTH);
        return row < ROWS ? at(row, (WIDTH - inRow) / 2 + i % WIDTH) : -1;
    }

    /** 룬 쪽: 위 줄 = 갈래 단추 (일반 · 희귀 · 고귀 · 영웅 · 초월 · 한정 — 고른 것 아래 초록 판), 셋째 줄부터 = 그 갈래의 룬 */
    static void runes(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, State st) {
        if (!runeTabs().contains(st.runeTab)) st.runeTab = "transcend";
        for (String tab : runeTabs()) {
            int slot = runeTabSlot(tab);
            if (slot < 0) continue;
            List<RuneRef> list = runesIn(tab);
            boolean on = tab.equals(st.runeTab);
            ItemStack icon = list.isEmpty() ? ItemStack.EMPTY : mmorpg.fabric.rune.RuneItems.stack(list.get(0).family(), list.get(0).grade());
            String name = LIMITED_TAB.equals(tab) ? "§c§l한정 룬" : ArmorGear.gradeColor(tab, false) + "§l" + ArmorGear.gradeName(tab);
            f.set(slot, Slot.of(look(icon), (on ? "§a▶ " : "") + name + " §7" + list.size() + "개").lore(on ? "§a보는 중" : "§e누르면 이 룬들"));
            if (on) f.set(slot + 9, Slot.of(Icon.sprite("pane_yes"), "").deco());
            act.put(slot, () -> st.runeTab = tab);
        }
        for (RuneRef r : runesIn(st.runeTab)) {
            int slot = runeSlot(st.runeTab, r.family(), r.grade());
            ItemStack rune = mmorpg.fabric.rune.RuneItems.stack(r.family(), r.grade());
            if (slot < 0 || rune.isEmpty()) continue;
            Item item = rune.getItem();
            f.set(slot, Slot.of(rune, rune.getHoverName().getString()).lore(hint(st, false, false)));
            act.put(slot, () -> give(sp, st, new ItemStack(item)));
        }
    }

    /** 장신구 쪽 (반지 · 목걸이 · 귀걸이 · 팔찌 — ArtifactItem): 줄 = 등급 · 칸 = 종류 (2 ~ 5열) */
    static void accessories(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, State st) {
        for (Artifacts.Art a : Artifacts.all()) {
            int slot = accessorySlot(a.id());
            Item item = GearItems.byId(a.id());
            if (slot < 0 || item == null) continue;
            f.set(slot, Slot.of(new ItemStack(item), a.coloredName()).lore(hint(st, false, true)));
            act.put(slot, () -> give(sp, st, makePlain(item, st.enh)));
        }
    }

    /** 장신구 쪽의 그 칸 번호 (없으면 -1 — 시험) */
    public static int accessorySlot(String id) {
        List<String> types = new ArrayList<>();
        for (Artifacts.Art a : Artifacts.all()) if (!types.contains(a.type())) types.add(a.type());
        List<String> grades = ArmorGear.grades();
        int r0 = Math.max(0, (ROWS - grades.size()) / 2), c0 = Math.max(0, (WIDTH - types.size()) / 2);
        for (Artifacts.Art a : Artifacts.all()) {
            if (!a.id().equals(id)) continue;
            int r = grades.indexOf(a.grade()), c = types.indexOf(a.type());
            return r < 0 || c < 0 || r0 + r >= ROWS || c0 + c >= WIDTH ? -1 : at(r0 + r, c0 + c);
        }
        return -1;
    }

    static List<String> relicTypes() {
        List<String> out = new ArrayList<>();
        for (Relics.Relic r : Relics.all()) if (!out.contains(r.type())) out.add(r.type());
        return out;
    }

    static final int RELIC_PAGES = 2;

    /** 아티팩트 쪽 (신화 유물 — RelicItem, 다섯 종류씩 두 쪽): 줄 = 등급 · 칸 = 종류 */
    static void relics(ServerPlayer sp, ChestForm f, Map<Integer, Runnable> act, State st) {
        if (st.sub >= RELIC_PAGES) st.sub = 0;
        for (Relics.Relic r : Relics.all()) {
            int slot = relicSlot(r.id(), st.sub);
            Item item = GearItems.byId(r.id());
            if (slot < 0 || item == null) continue;
            f.set(slot, Slot.of(new ItemStack(item), r.coloredName()).lore(hint(st, false, true)));
            act.put(slot, () -> give(sp, st, makePlain(item, st.enh)));
        }
    }

    /** 그 쪽 (0 · 1) 의 그 아티팩트 (신화 유물) 칸 번호 (그 쪽에 없으면 -1 — 시험) */
    public static int relicSlot(String id, int page) {
        List<String> types = relicTypes();
        int per = (types.size() + RELIC_PAGES - 1) / RELIC_PAGES;
        List<String> grades = ArmorGear.grades();
        int r0 = Math.max(0, (ROWS - grades.size()) / 2), c0 = Math.max(0, (WIDTH - per) / 2);
        for (Relics.Relic r : Relics.all()) {
            if (!r.id().equals(id)) continue;
            int t = types.indexOf(r.type()), g = grades.indexOf(r.grade());
            if (t < 0 || g < 0 || t / per != page || r0 + g >= ROWS) return -1;
            return at(r0 + g, c0 + t % per);
        }
        return -1;
    }

    // ------------------------------------------------------------------ 만들기 · 주기

    static List<String> hint(State st) {
        return hint(st, true, true);
    }

    /** 받기 줄 (subs = 부옵션 단추가 닿는 것 · enh = 강화 단추가 닿는 것) */
    static List<String> hint(State st, boolean subs, boolean enh) {
        List<String> parts = new ArrayList<>();
        if (subs) parts.add("부옵션 " + st.subs.label);
        if (enh) parts.add("강화 +" + st.enh);
        return List.of("", "§e▶ 누르면 받기" + (parts.isEmpty() ? "" : " §8(" + String.join(" · ", parts) + ")"));
    }

    /** 컨셉 무기 하나 (부옵션 · 강화) */
    public static ItemStack makeWeapon(RpgWeaponItem item, Subs subs, int enh) {
        ItemStack st = new ItemStack(item);
        Weapon w = item.weapon();
        switch (subs) {
            case NONE -> WeaponData.set(st, List.of());
            case MAX -> {
                WeaponData.fresh(st);
                WeaponData.set(st, maxed(WeaponData.subs(st), k -> WeaponConcepts.subRange(k, w.level())));
            }
            default -> WeaponData.fresh(st);
        }
        WeaponEnhance.write(st, Math.max(0, Math.min(mmorpg.core.Enhance.CAP, enh)));
        return st;
    }

    /** 갑옷 하나 (그 세트 등급 · 부옵션 · 강화) */
    public static ItemStack makeArmor(ArmorGear.Def d, String grade, Subs subs, int enh) {
        ItemStack st = subs == Subs.NONE ? ArmorData.create(d, grade, List.of(), 0) : ArmorData.roll(d, grade, ArmorSystem.rand);
        if (st.isEmpty()) return st;
        ArmorData.Data data = ArmorData.of(st);
        if (subs == Subs.NONE) data = data.withSubs(List.of());
        if (subs == Subs.MAX) data = data.withSubs(maxed(data.subs(), k -> ArmorGear.subRange(k, d.level())));
        ArmorData.set(st, data.withEnh(Math.max(0, enh)));
        return st;
    }

    /** 장신구 · 아티팩트 (강화만) */
    static ItemStack makePlain(Item item, int enh) {
        ItemStack st = new ItemStack(item);
        WeaponEnhance.write(st, Math.max(0, Math.min(mmorpg.core.Enhance.CAP, enh)));
        return st;
    }

    static List<ArmorGear.Sub> maxed(List<ArmorGear.Sub> subs, Function<String, double[]> range) {
        List<ArmorGear.Sub> out = new ArrayList<>();
        for (ArmorGear.Sub s : subs) {
            double[] r = range.apply(s.kind());
            out.add(new ArmorGear.Sub(s.kind(), r[1] > 0 ? r[1] : s.value()));
        }
        return out;
    }

    static void give(ServerPlayer sp, State st, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        ServerPlayer to = receiver(sp, st);
        String name = stack.getHoverName().getString();
        Inv.give(to, stack);
        Notify.sound(sp, SoundEvents.ITEM_PICKUP, 0.7F, 1.2F);
        Notify.say(sp, "§a꺼냄 §f" + name + (to != sp ? " §7→ §f" + to.getName().getString() : ""));
        if (to != sp) Notify.say(to, "§a운영자가 장비를 줬습니다: §f" + name);
    }

    // ---- 그림

    /** 그림만 (모델 · 등급 그림 글자 · 반짝임 — 아이템 자체 설명 없이: 고르는 칸) */
    static ItemStack look(ItemStack real) {
        if (real == null || real.isEmpty()) return UiIcons.blank();
        ItemStack s = new ItemStack(Items.PAPER);
        Identifier model = real.get(DataComponents.ITEM_MODEL);
        s.set(DataComponents.ITEM_MODEL, model != null ? model : BuiltInRegistries.ITEM.getKey(real.getItem()));
        CustomModelData cmd = real.get(DataComponents.CUSTOM_MODEL_DATA);
        if (cmd != null) s.set(DataComponents.CUSTOM_MODEL_DATA, cmd);
        Boolean glint = real.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        if (glint != null) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
        return s;
    }

    /** 그 컨셉 · 종류의 무기 (level −1 = 가장 높은 레벨) */
    static ItemStack weaponSample(String type, String concept, int level) {
        WeaponConcepts.Concept c = WeaponConcepts.get(concept);
        if (c == null) return ItemStack.EMPTY;
        RpgWeaponItem item = RpgItems.byId(WeaponConcepts.id(type, concept, level < 0 ? c.maxLevel() : level));
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    static ItemStack islandSample(ArmorGear.Island is) {
        List<String> grades = ArmorGear.grades();
        for (int i = grades.size() - 1; i >= 0; i--) {
            List<String> sets = ArmorGear.sets(is.key(), grades.get(i));
            if (sets.isEmpty()) continue;
            ArmorGear.Def d = ArmorGear.def(is.key(), sets.get(0), "chest");
            if (d != null) return ArmorData.create(d, grades.get(i), List.of(), 0);
        }
        return ItemStack.EMPTY;
    }

    static ItemStack armorSample() {
        List<ArmorGear.Island> all = ArmorGear.islands();
        return all.isEmpty() ? ItemStack.EMPTY : islandSample(all.get(all.size() - 1));
    }

    static ItemStack artifactSample() {
        ItemStack best = ItemStack.EMPTY;
        for (Artifacts.Art a : Artifacts.all()) {
            Item item = GearItems.byId(a.id());
            if (item != null && "transcend".equals(a.grade())) return new ItemStack(item);
            if (item != null && best.isEmpty()) best = new ItemStack(item);
        }
        return best;
    }

    static ItemStack runeSample() {
        List<String> fams = runeFamilies();
        for (int i = fams.size() - 1; i >= 0; i--) {
            ItemStack s = mmorpg.fabric.rune.RuneItems.stack(fams.get(i), "transcend");
            if (!s.isEmpty()) return s;
        }
        return ItemStack.EMPTY;
    }

    static ItemStack relicSample() {
        ItemStack best = ItemStack.EMPTY;
        for (Relics.Relic r : Relics.all()) {
            Item item = GearItems.byId(r.id());
            if (item != null && "transcend".equals(r.grade())) return new ItemStack(item);
            if (item != null && best.isEmpty()) best = new ItemStack(item);
        }
        return best;
    }

    // ------------------------------------------------------------------ 부옵션

    /** 고칠 장비: 손에 든 컨셉 무기 · 새 갑옷 (아니면 장착한 무기 — 모드 없는 클라이언트의 핫바 9번) */
    public record Target(ItemStack stack, Weapon weapon, ArmorGear.Def def) {
        boolean isWeapon() {
            return weapon != null;
        }

        int level() {
            return weapon != null ? weapon.level() : def.level();
        }

        List<ArmorGear.Sub> subs() {
            return weapon != null ? WeaponData.subs(stack) : ArmorData.of(stack).subs();
        }

        void write(List<ArmorGear.Sub> subs) {
            if (weapon != null) WeaponData.set(stack, subs);
            else ArmorData.set(stack, ArmorData.of(stack).withSubs(subs));
        }

        /** 그 종류가 이 장비에 보통 나오는 범위 [최소, 최대] (안 나오면 [0, 0]) */
        double[] range(String kind) {
            return weapon != null ? WeaponConcepts.subRange(kind, weapon.level()) : ArmorGear.subRange(kind, def.level());
        }

        String grade() {
            return weapon != null ? weapon.grade().id() : ArmorData.of(stack).grade();
        }

        String name() {
            return stack.getHoverName().getString();
        }
    }

    public static Target target(ServerPlayer sp) {
        Target t = targetOf(sp.getMainHandItem());
        if (t == null && Equipment.locked(sp)) t = targetOf(sp.getInventory().getItem(Equipment.SLOT));
        return t;
    }

    static Target targetOf(ItemStack st) {
        if (st == null || st.isEmpty()) return null;
        Weapon w = WeaponData.concept(st);
        if (w != null) return new Target(st, w, null);
        if (st.getItem() instanceof RpgArmorItem a) return new Target(st, null, a.def());
        return null;
    }

    private static Target need(ServerPlayer sp) {
        Target t = target(sp);
        if (t == null) {
            ItemStack main = sp.getMainHandItem();
            boolean other = main.getItem() instanceof ArtifactItem || main.getItem() instanceof RelicItem || main.getItem() instanceof mmorpg.fabric.rune.RuneItem;
            Notify.say(sp, other ? "§c룬 · 장신구 · 아티팩트는 부옵션이 없습니다." : "§c부옵션을 고칠 무기 (컨셉 무기) 나 갑옷을 손에 들고 쓰세요.");
        }
        return t;
    }

    static int list(ServerPlayer sp, String done) {
        Target t = need(sp);
        if (t == null) return 0;
        if (done != null) Notify.say(sp, done);
        List<ArmorGear.Sub> subs = t.subs();
        boolean unrolled = t.isWeapon() && WeaponData.subsOrNull(t.stack()) == null;
        sp.sendSystemMessage(Component.literal(BedrockText.toJava(Notify.PREFIX + "§b부옵션 §8— §f" + t.name() + " §8(" + (t.isWeapon() ? "무기" : "갑옷") + ")")));
        if (subs.isEmpty()) {
            sp.sendSystemMessage(Component.literal(BedrockText.toJava(unrolled ? "§8  아직 굴리지 않음 — 얻을 때 굴림" : "§8  (없음)")));
        }
        for (int i = 0; i < subs.size(); i++) {
            ArmorGear.Sub s = subs.get(i);
            double[] r = t.range(s.kind());
            String range = r[1] > 0 ? "§8  보통 " + Js.str(r[0]) + " ~ " + Js.str(r[1]) : "§8  보통은 안 나오는 옵션";
            MutableComponent line = Component.literal(BedrockText.toJava("§7  " + (i + 1) + ". §f" + ArmorGear.statName(s.kind()) + " §e" + ArmorGear.fmt(s.kind(), s.value())
                    + range));
            String cmd = "/부옵션 바꾸기 " + (i + 1) + " ";
            sp.sendSystemMessage(line.withStyle(x -> x.withClickEvent(new ClickEvent.SuggestCommand(cmd))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(BedrockText.toJava("§e누르면 " + cmd + "<종류> <값>"))))));
        }
        MutableComponent bar = Component.literal(BedrockText.toJava("§8  "));
        bar.append(button("[추가]", "/부옵션 추가 ", "/부옵션 추가 <종류> <값> — 예: 치명타피해 30"));
        bar.append(Component.literal(" "));
        bar.append(button("[비우기]", "/부옵션 비우기", "모두 지움"));
        bar.append(Component.literal(" "));
        bar.append(button("[굴리기]", "/부옵션 굴리기", "등급 수만큼 새로 굴림"));
        bar.append(Component.literal(" "));
        bar.append(button("[최대]", "/부옵션 최대", "지금 줄 값을 그 레벨의 최대로"));
        sp.sendSystemMessage(bar);
        return 1;
    }

    private static MutableComponent button(String label, String cmd, String hover) {
        return Component.literal(BedrockText.toJava("§b" + label)).withStyle(x -> x.withClickEvent(new ClickEvent.SuggestCommand(cmd))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(BedrockText.toJava("§f" + cmd + "\n§7" + hover)))));
    }

    static int add(ServerPlayer sp, String kind, double value) {
        Target t = need(sp);
        if (t == null) return 0;
        List<ArmorGear.Sub> subs = new ArrayList<>(t.subs());
        if (subs.size() >= MAX_LINES) {
            Notify.say(sp, "§c부옵션은 " + MAX_LINES + "줄까지입니다.");
            return 0;
        }
        ArmorGear.Sub s = new ArmorGear.Sub(kind, ArmorGear.round1(value));
        subs.add(s);
        return apply(sp, t, subs, "§a추가 §f" + subs.size() + ". " + ArmorGear.line(s.kind(), s.value()));
    }

    static int set(ServerPlayer sp, int n, String kind, double value) {
        Target t = need(sp);
        if (t == null) return 0;
        List<ArmorGear.Sub> subs = new ArrayList<>(t.subs());
        if (n < 1 || n > subs.size()) return noLine(sp, n, subs.size());
        ArmorGear.Sub s = new ArmorGear.Sub(kind, ArmorGear.round1(value));
        subs.set(n - 1, s);
        return apply(sp, t, subs, "§a바꿈 §f" + n + ". " + ArmorGear.line(s.kind(), s.value()));
    }

    static int setValue(ServerPlayer sp, int n, double value) {
        Target t = need(sp);
        if (t == null) return 0;
        List<ArmorGear.Sub> subs = new ArrayList<>(t.subs());
        if (n < 1 || n > subs.size()) return noLine(sp, n, subs.size());
        return set(sp, n, subs.get(n - 1).kind(), fromShown(sp, subs.get(n - 1).kind(), value));
    }

    /** 2026-12-23 명령어에 친 값 (보이는 단위 — 공격력 · 체력 깡은 core Units 로 보임 · 2026-12-24 든 장비 레벨의 단위) → 저장 값 */
    static double fromShown(ServerPlayer sp, String kind, double v) {
        if (!ArmorGear.hpUnit(kind) || !mmorpg.core.Units.on()) return v;
        Target t = sp == null ? null : targetOf(sp.getMainHandItem());
        return v / mmorpg.core.LevelScale.of(t == null ? mmorpg.core.LevelScale.TO : t.level()); // 2026-12-24 레벨 계수 (그 장비 레벨 — Units.flat 과 같게)
    }

    /** 2026-12-23 저장 값 → 명령어 값 (보이는 단위 — 그 장비 레벨) */
    static double toShown(Target t, String kind, double v) {
        if (!ArmorGear.hpUnit(kind) || !mmorpg.core.Units.on()) return v;
        double s = v * mmorpg.core.LevelScale.of(t == null ? mmorpg.core.LevelScale.TO : t.level());
        return s >= 100 ? Math.round(s) : Js.round(s * 10) / 10;
    }

    static int remove(ServerPlayer sp, int n) {
        Target t = need(sp);
        if (t == null) return 0;
        List<ArmorGear.Sub> subs = new ArrayList<>(t.subs());
        if (n < 1 || n > subs.size()) return noLine(sp, n, subs.size());
        ArmorGear.Sub s = subs.remove(n - 1);
        return apply(sp, t, subs, "§e지움 §f" + ArmorGear.line(s.kind(), s.value()));
    }

    static int clear(ServerPlayer sp) {
        Target t = need(sp);
        if (t == null) return 0;
        return apply(sp, t, List.of(), "§e부옵션을 모두 지웠습니다.");
    }

    static int reroll(ServerPlayer sp) {
        Target t = need(sp);
        if (t == null) return 0;
        List<ArmorGear.Sub> subs = t.isWeapon() ? WeaponConcepts.rollSubs(t.weapon(), ArmorSystem.rand) : ArmorGear.rollSubs(t.def(), t.grade(), ArmorSystem.rand);
        return apply(sp, t, subs, "§a새로 굴렸습니다 §8(" + ArmorGear.gradeName(t.grade()) + " — " + subs.size() + "줄)");
    }

    static int maxAll(ServerPlayer sp) {
        Target t = need(sp);
        if (t == null) return 0;
        return apply(sp, t, maxed(t.subs(), t::range), "§a값을 그 레벨의 최대로 맞췄습니다 §8(보통 안 나오는 옵션은 그대로)");
    }

    private static int noLine(ServerPlayer sp, int n, int size) {
        Notify.say(sp, "§c" + n + "번 줄이 없습니다 §8(지금 " + size + "줄)");
        return 0;
    }

    private static int apply(ServerPlayer sp, Target t, List<ArmorGear.Sub> subs, String done) {
        t.write(subs);
        Notify.sound(sp, SoundEvents.ANVIL_USE, 0.5F, 1.4F);
        sp.inventoryMenu.broadcastChanges();
        if (sp.containerMenu != sp.inventoryMenu) sp.containerMenu.broadcastChanges();
        return list(sp, done);
    }

    // ---- 명령어 칸의 도움말

    private static SuggestionProvider<CommandSourceStack> lineHint() {
        return (c, b) -> {
            ServerPlayer sp = c.getSource().getPlayer();
            Target t = sp == null ? null : target(sp);
            if (t != null) {
                List<ArmorGear.Sub> subs = t.subs();
                for (int i = 0; i < subs.size(); i++) b.suggest(i + 1, Component.literal(ArmorGear.line(subs.get(i).kind(), subs.get(i).value())));
            }
            return b.buildFuture();
        };
    }

    private static SuggestionProvider<CommandSourceStack> valueHint(String kind) {
        return (c, b) -> {
            ServerPlayer sp = c.getSource().getPlayer();
            Target t = sp == null ? null : target(sp);
            String k = kind;
            if (k == null && t != null) { // 값만 바꾸기: 그 줄의 종류
                try {
                    int n = IntegerArgumentType.getInteger(c, "n");
                    List<ArmorGear.Sub> subs = t.subs();
                    if (n >= 1 && n <= subs.size()) k = subs.get(n - 1).kind();
                } catch (IllegalArgumentException e) {
                    // 번호 없음
                }
            }
            double[] r = t == null || k == null ? new double[] {0, 0} : t.range(k);
            if (r[1] > 0) {
                // 2026-12-23 보이는 단위 (공격력 · 체력 깡 ×core Units.HP — 친 값도 이 단위)
                String lo = Js.str(toShown(t, k, r[0]));
                String hi = Js.str(toShown(t, k, r[1]));
                b.suggest(hi, Component.literal("보통 최대 (" + lo + " ~ " + hi + ")"));
                b.suggest(lo, Component.literal("보통 최소"));
            } else {
                b.suggest("10", Component.literal("이 장비에는 보통 안 나오는 옵션 — 아무 값"));
            }
            return b.buildFuture();
        };
    }

    /** 이름 → 종류 (명령어 갈래 — 테스트가 이름 목록을 봄) */
    public static Map<String, String> kindNames() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Kind k : kinds()) for (String n : k.names()) out.put(n, k.key());
        return out;
    }
}
