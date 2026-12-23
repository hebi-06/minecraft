package mmorpg.fabric.vanilla;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import mmorpg.core.Js;
import mmorpg.core.Obj;
import mmorpg.core.Stats;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.StatSheet;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 메뉴의 스탯 쪽 (VanillaMenu). 2판 — 띄운 기둥 넷 (칸 1 · 3 · 5 · 7, 바탕에 이름 띠 · 그림 받침 · 값 받침):
 * <pre>
 * 스탯                                  남은 포인트 15
 * [ 힘 ] [민첩] [체력] [마력]       줄 1  이름 (바탕)
 * ( ⚔ ) ( ➶ ) ( ♥ ) ( ★ )       줄 2  그림 (아이템)
 *  126    85    60   240         줄 3  값 (버프로 오른 값은 초록) — 효과는 설명 상자 (힘 · 민첩 · 마력 = 공격력 +n, 체력 = 최대 체력)
 *   +     +     +     +          줄 4
 *        [ ⚘ 스탯 트리 ]            줄 5  (가운데 점선 화살표가 가리킴)
 * </pre>
 * 기둥의 칸 (줄 1 ~ 4) 아무 데나 좌클릭 +1 · Shift + 좌클릭 +5. 스탯 트리 단추 = 스탯 트리 쪽 (VanillaTree).
 */
public final class VanillaStats {
    private VanillaStats() {}

    /** 기둥 차례 (바탕 그림과 같음 — 빨강 · 초록 · 분홍 · 파랑) */
    static final String[] ORDER = {"str", "dex", "vit", "int"};

    /** 스탯 쪽으로 메뉴 열기 (RpgNet.openStats — 스탯 책) */
    public static void open(ServerPlayer sp) {
        VanillaMenu.open(sp, VanillaMenu.Page.STATS);
    }

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        StatSheet s = StatSheet.of(sp);
        int point = s.point();
        // 제목 줄: 남은 포인트만 (마름모 + 숫자 — 사용자 "글자를 최대한 줄여서")
        String pt = String.valueOf(point);
        t.right(166, 0, pt, point > 0 ? VanillaGui.GREEN : VanillaGui.DIM);
        t.text(166 - VanillaGui.width(pt) - VanillaGui.width(VanillaGui.GEM) - 2, 0, VanillaGui.GEM, VanillaGui.WHITE);

        // 힘 · 민첩 · 마력의 공격력은 지금 든 무기로 (장비 쪽 총 스펙 · 전투력과 같은 무기 — 2026-12-23 장비 칸이면 장착한 무기)
        mmorpg.fabric.CombatPowers.Sheet basis = mmorpg.fabric.CombatPowers.of(sp);
        for (int i = 0; i < ORDER.length; i++) {
            if (!Stats.STAT_KEYS.contains(ORDER[i])) continue;
            pillar(g, t, s, ORDER[i], 1 + 2 * i, point, basis);
        }
        // 스탯 트리 단추 (줄 5 · 칸 4 — 그림만) + 화살표 둘레 (줄 4 · 칸 4)
        List<String> tip = List.of("§7남은 포인트 §f" + point, "§7스탯마다 열리는 칸 · 고를 갈래", "", "§e눌러서 열기");
        GuiElement.ClickCallback tree = VanillaMenu.MenuGui.left(() -> {
            g.treeSel = -1;
            g.treeTop = -1;
            g.show(VanillaMenu.Page.TREE);
        });
        g.set(5, 4, VanillaGui.blank("§a스탯 트리", tip), tree);
        g.set(4, 4, VanillaGui.blank("§a스탯 트리", tip), tree);
        resetButton(g, s);
    }

    /** 2026-12-24 스탯 초기화 값 (rules_more STAT_RESET — 레벨 × goldPerLevel, 올림 · min 이상) */
    private static final Obj RESET = mmorpg.core.Rules.get().root().objOrNull("STAT_RESET");
    /** 스탯 초기화를 한 번 누른 틱 (사람마다 — 이 안에 다시 누르면 초기화) */
    private static final java.util.Map<java.util.UUID, Long> RESET_ARMED = new java.util.concurrent.ConcurrentHashMap<>();
    static final int RESET_WINDOW = 100;

    /** 스탯 초기화 골드 (레벨 lv) */
    public static long resetCost(int lv) {
        double per = RESET == null ? 0.2 : RESET.numOr("goldPerLevel", 0.2);
        long min = RESET == null ? 1 : (long) RESET.numOr("min", 1);
        return Math.max(min, (long) Math.ceil(Math.max(0, lv) * per - 1e-9));
    }

    /**
     * 2026-12-24 스탯 초기화 (사용자 피드백 "스탯 초기화 넣기" · 카드 "골드를 냄"): 스탯 쪽 오른쪽 아래 칸 — 한 번 누르면 값 확인 (빨간 글), 5초 안에 다시 누르면 골드를
     * 내고 찍은 스탯을 모두 포인트로 (RpgPlayers.reset). 찍은 것이 없으면 누를 일 없음
     */
    private static void resetButton(VanillaMenu.MenuGui g, StatSheet s) {
        ServerPlayer sp = g.sp;
        int spent = s.stat("str") + s.stat("dex") + s.stat("int") + s.stat("vit");
        long cost = resetCost(sp.experienceLevel);
        Long at = RESET_ARMED.get(sp.getUUID());
        boolean armed = at != null && mmorpg.fabric.Tasks.now() - at <= RESET_WINDOW;
        List<String> lore = new ArrayList<>();
        lore.add("§7찍은 스탯 §f" + spent + "포인트§7를 모두 돌려받습니다");
        lore.add("§7값 §6" + cost + " 골드 §8(레벨에 비례)");
        lore.add("");
        lore.add(spent <= 0 ? "§8찍은 스탯이 없습니다" : armed ? "§c§l한 번 더 누르면 초기화" : "§e누르면 확인");
        GuiElement.ClickCallback cb = VanillaMenu.MenuGui.left(() -> {
            if (spent <= 0) return;
            Long a = RESET_ARMED.get(sp.getUUID());
            if (a == null || mmorpg.fabric.Tasks.now() - a > RESET_WINDOW) {
                RESET_ARMED.put(sp.getUUID(), mmorpg.fabric.Tasks.now());
                g.refresh();
                return;
            }
            RESET_ARMED.remove(sp.getUUID());
            if (!mmorpg.fabric.economy.Wallet.pay(sp, mmorpg.core.Economy.Kind.GOLD, cost)) {
                mmorpg.fabric.Notify.notify(sp, "§c골드가 모자랍니다 §7(" + cost + " 골드)", 60);
                g.refresh();
                return;
            }
            int n = mmorpg.fabric.RpgPlayers.reset(sp);
            mmorpg.fabric.Notify.say(sp, "§e스탯을 초기화했습니다 §7— " + n + "포인트를 돌려받았습니다 (§6" + cost + " 골드§7)");
            mmorpg.fabric.Notify.sound(sp, net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 0.6F, 0.8F);
            g.refresh();
        });
        g.set(5, 8, VanillaGui.named(mmorpg.fabric.ui.UiIcons.of("reset"), armed ? "§c§l스탯 초기화?" : "§e스탯 초기화", lore), cb);
    }

    /** 시험용: 스탯 초기화 대기를 지움 */
    public static void clearResetArm(ServerPlayer sp) {
        RESET_ARMED.remove(sp.getUUID());
    }

    /**
     * 기둥 하나 (칸 c · 줄 1 ~ 4): 그림 (줄 2) · 값 (숫자 d 68) — 칸 넷 모두 좌클릭 +1 · Shift + 좌클릭 +5.
     * 설명: 힘 · 민첩 · 마력은 피해 % 대신 기준 무기에 더하는 공격력 (2026-11-08 사용자 "힘이랑 민첩, 마력 공격력 + n으로 바꿔"), 체력은 그대로 (최대 체력).
     */
    private static void pillar(VanillaMenu.MenuGui g, VanillaGui.Title t, StatSheet s, String k, int c, int point, mmorpg.fabric.CombatPowers.Sheet basis) {
        Obj info = Stats.info(k);
        int value = s.stat(k);
        double eff = Stats.get(s.eff(), k);
        int shown = (int) Math.round(eff);
        boolean buffed = shown > value;
        int mid = VanillaGui.cellMid(c);
        t.numCenter(mid, 68, VanillaGui.compact(shown), buffed ? VanillaGui.GREEN : VanillaGui.WHITE);

        List<String> tip = new ArrayList<>();
        if (k.equals("vit")) {
            tip.addAll(s.tooltip(k));
            if (!tip.isEmpty()) tip.remove(tip.size() - 1); // 모드 창의 "눌러서 +1 (Shift: +5)" 줄
        } else {
            String held = mmorpg.fabric.gear.Equipment.word(g.sp);
            // 2026-12-23 깡 공격력 (갑옷 · 무기 부옵션) 이 있으면 스탯 몫도 그만큼 (총 스펙의 "스탯 +" 와 같은 셈)
            double flatMult = basis.weaponAttack() > 0 ? 1 + basis.flatAttack() / basis.weaponAttack() : 1;
            tip.addAll(attackLines(s, k, info, basis.weapon(), basis.enh(), held, flatMult));
            if (basis.weapon() != null && !basis.usable()) tip.add("§c" + held + " 무기의 요구 조건이 모자람 (지금은 피해 0)");
        }
        if (buffed) tip.add("§7찍은 값 §f" + value + " §7+ 장비 · 버프 §a" + (shown - value));
        if (k.equals("vit")) tip.add("§7최대 체력 " + VanillaGui.compact(mmorpg.core.Units.round(s.maxHp()))); // 2026-12-23 보이는 단위 ×250
        tip.add("§7남은 포인트 §f" + point);
        tip.add("");
        tip.add(point > 0 ? "§a좌클릭 +1 §7· §aShift + 좌클릭 +5" : "§8남은 포인트가 없습니다");
        String title = colorCode(info.str("color")) + "§l" + info.str("name") + " §r§f" + value + (buffed ? " §a(" + shown + ")" : "");
        GuiElement.ClickCallback plus = (ix, type, a, gg) -> plus(g, k, type);
        for (int r = 1; r <= 4; r++) {
            g.set(r, c, r == 2 ? VanillaGui.ui("icon_" + k, title, tip) : VanillaGui.blank(title, tip), plus);
        }
    }

    /**
     * 힘 · 민첩 · 마력의 공격력 줄: "공격력 +79.2 (1당 +0.6)" · "칼·도끼·마검·창·망치 · 든 칼 기준". 공격력 = 이 스탯이 지금 든 무기 (강화 포함) 에 더하는 값 —
     * 무기 설명 · 강화 창의 "공격력" 과 같은 단위 (스탯 트리 공격력 % 는 총 스펙에서 곱함).
     */
    static List<String> attackLines(StatSheet s, String k, Obj info, mmorpg.core.Weapon w, int enh) {
        return attackLines(s, k, info, w, enh, "든", 1);
    }

    /** held = "장착한" (2026-12-23 장비 칸) / "든", flatMult = 1 + 깡 공격력 ÷ 무기 공격력 (스탯 몫에 곱함) */
    static List<String> attackLines(StatSheet s, String k, Obj info, mmorpg.core.Weapon w, int enh, String held, double flatMult) {
        List<String> out = new ArrayList<>();
        if (w == null) {
            out.add("§7공격력 — " + held + " RPG 무기가 없음");
            out.add("§7" + info.str("weapons"));
            return out;
        }
        double n = s.statAttack(w, enh, k) * flatMult;
        double per = s.statAttackPer(w, enh, k) * flatMult;
        if (mmorpg.core.MagicWeapons.is(w) && k.equals(mmorpg.core.StatRoles.magicStat())) {
            // 2026-12-23 완드 · 홀 (core MagicWeapons): 마법 평타 = 마력 합 (찍은 것 + 장비 + 무기 마력) × 마력 1 의 피해
            per = mmorpg.core.MagicWeapons.perPoint(w);
            n = s.intWith(w, enh) * per;
            out.add("§7마법 평타 §f" + atk(n) + " §7(마력 1당 +" + atk(per) + " · 무기 마력 +" + mmorpg.core.MagicWeapons.weaponInt(w, enh) + " 포함)");
            out.add("§7" + held + " " + w.typeLabel() + " 기준");
            return out;
        }
        boolean speedStat = mmorpg.core.AttackSpeed.enabled() && k.equals(mmorpg.core.AttackSpeed.stat());
        if (speedStat) {
            // 2026-11-14 민첩 = 공속: 공속 · 평타 사이, 상한을 넘은 민첩만 공격력 (민첩 계수 무기는 요구 민첩만큼은 무기 공격력에 늘 들어감)
            double spd = mmorpg.core.AttackSpeed.speed(s.eff());
            out.add("§7공속 §f×" + two(spd) + " §7· 평타 §f" + two(mmorpg.core.Motions.attackInterval(spd) / 20.0) + "초 §7(" + one(mmorpg.core.AttackSpeed.cap())
                    + "까지 1당 +" + one(mmorpg.core.AttackSpeed.perPoint() * 100) + "%)");
            out.add("§7넘은 민첩 공격력 §f+" + atk(n) + (per > 0 ? " §7(1당 +" + atkPer(per) + ")" : ""));
            out.add("§7" + held + " " + w.typeLabel() + " 기준");
            return out;
        }
        out.add("§7공격력 §f+" + atk(n) + (per > 0 ? " §7(1당 +" + atkPer(per) + ")" : " §7(" + w.typeLabel() + "에는 붙지 않음)"));
        out.add("§7" + info.str("weapons") + " · " + held + " " + w.typeLabel() + " 기준");
        return out;
    }

    /** 2026-12-23 공격력 · 피해 숫자 (보이는 단위 core Units ×250 — 단위가 없으면 소수 한 자리) */
    static String atk(double v) {
        return mmorpg.core.Units.text(v, one(v));
    }

    /** 2026-12-23 1당 공격력 (보이는 단위 — 단위가 없으면 1 보다 작을 때 소수 둘째) */
    static String atkPer(double v) {
        return mmorpg.core.Units.text(v, v >= 1 ? one(v) : two(v));
    }

    /** 소수 한 자리 (끝의 0 은 뺌) */
    static String one(double v) {
        return Js.str(Math.round(v * 10) / 10.0);
    }

    /** 소수 둘째 자리 */
    static String two(double v) {
        return Js.str(Math.round(v * 100) / 100.0);
    }

    /** 좌클릭 +1, Shift + 좌클릭 +5 */
    private static void plus(VanillaMenu.MenuGui g, String k, ClickType type) {
        if (!type.isLeft) return;
        int before = StatSheet.of(g.sp).point();
        RpgPlayers.spend(g.sp, k, type.shift ? 5 : 1);
        if (StatSheet.of(g.sp).point() < before) SkillFx.playFor(g.sp, "entity.experience_orb.pickup", type.shift ? 1.4 : 1.1, 0.5);
        g.refresh();
    }

    /** "§c" 같은 색 글자만 (Stats.info color 는 "§c" 꼴) */
    static String colorCode(String c) {
        return c == null || c.length() < 2 ? "§f" : c.substring(0, 2);
    }

    /** § 서식 빼기 */
    static String strip(String s) {
        return s == null ? "" : s.replaceAll("§.", "");
    }
}
