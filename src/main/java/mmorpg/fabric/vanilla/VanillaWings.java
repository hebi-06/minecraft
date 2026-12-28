package mmorpg.fabric.vanilla;

import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-24 넓은 창 (같이 한 사람들 피드백 "UI 크기 키우기 — 메뉴 · 상점 · 대화 창" · "shift + F 로 들어가는 UI 가로로 늘리기"): 상자 창 옆에 붙는 날개 판.
 * 바닐라 상자 창은 너비 176 · 칸 9 줄이 고정이라 칸을 늘릴 수 없음 → 제목 글자로 창 양옆 (x −123 · 179) 에 판 (tools/vanilla_gui.py wing_page — 120 × 창 높이)
 * 을 그리고 칸 설명 상자에 숨어 있던 것 (총 스펙 · 조작 · 스킬 키 · 무기 · 상점 설명) 을 큰 글자 (갈무리11 — 대화창과 같은 VanillaGui.BIG_LINES) 로 늘 보이게.
 * 그림 너비는 메뉴 + 날개 둘 = 422 (GUI 배율 3 의 1280 × 720 = 426 까지 들어감).
 */
public final class VanillaWings {
    private VanillaWings() {}

    /** 날개 판 너비 · 창과의 틈 · 글 안쪽 여백 */
    public static final int W = 120, GAP = 3, PAD = 7;
    /** 왼쪽 · 오른쪽 날개의 x (창 왼쪽 기준) */
    public static final int LEFT = -(W + GAP), RIGHT = VanillaGui.BG_W + GAP;
    /** 글 너비 */
    public static final int TEXT_W = W - 2 * PAD;

    /**
     * 한 줄: label (왼쪽) · value (오른쪽 끝 맞춤). value 가 비면 label 만 (한 덩이 글). label 이 비고 value 도 비면 빈 줄.
     */
    public record Line(String label, int labelRgb, String value, int valueRgb) {
        public static Line text(String s, int rgb) {
            return new Line(s == null ? "" : s, rgb, "", 0);
        }

        public static Line pair(String label, String value) {
            return new Line(label, VanillaGui.MUTED, value, VanillaGui.WHITE);
        }

        public static Line pair(String label, String value, int valueRgb) {
            return new Line(label, VanillaGui.MUTED, value, valueRgb);
        }

        public static Line gap() {
            return new Line("", 0, "", 0);
        }

        boolean empty() {
            return label.isEmpty() && value.isEmpty();
        }
    }

    /** 상자 창 줄 수 (1 ~ 6 — 메뉴는 6) 의 날개 바탕 */
    static VanillaGui.Bg bg(int rows) {
        return switch (Math.max(1, Math.min(6, rows))) {
            case 1 -> VanillaGui.Bg.WING1;
            case 2 -> VanillaGui.Bg.WING2;
            case 3 -> VanillaGui.Bg.WING3;
            case 4 -> VanillaGui.Bg.WING4;
            case 5 -> VanillaGui.Bg.WING5;
            default -> VanillaGui.Bg.WING6;
        };
    }

    /** 창 줄 rows 의 날개 글 판 안에 드는 큰 글자 줄 (글자 위 y — 판 아래 끝 − 4 위로 글자 칸 14) */
    public static List<Integer> lines(int rows) {
        int bottom = 112 + 18 * Math.max(1, Math.min(6, rows)) - 4;
        List<Integer> out = new ArrayList<>();
        for (int y : VanillaGui.BIG_LINES) if (y >= 20 && y + 14 <= bottom) out.add(y);
        return out;
    }

    /**
     * 날개 하나 (x0 = {@link #LEFT} · {@link #RIGHT}): 바탕 + 머리 (제목 줄 글꼴 — 금빛 가운데) + 줄들 (큰 글자 — 넘치는 줄은 버림).
     * 다른 글자보다 뒤에 불러도 됨 (창 밖 — 겹치지 않음)
     */
    public static void wing(VanillaGui.Title t, int x0, int rows, String head, List<Line> lines) {
        t.background(bg(rows), x0, W);
        if (head != null && !head.isEmpty()) t.center(x0 + W / 2, 0, VanillaGui.fit(head, TEXT_W - 12), VanillaGui.GOLD);
        List<Integer> ys = lines(rows);
        int n = 0;
        for (Line l : lines) {
            if (n >= ys.size()) break;
            int y = ys.get(n++);
            if (l.empty()) continue;
            if (l.value().isEmpty()) {
                t.big(x0 + PAD, y, fit(l.label(), TEXT_W), l.labelRgb(), false);
                continue;
            }
            // 둘 다 들어가지 않으면: 짧은 이름 (키 · 번호 — 너비의 45% 까지) 은 그대로 두고 값을 줄임, 긴 이름 (스펙 — 값이 짧음) 은 이름을 줄임
            String lab = VanillaGui.bigDrawable(l.label(), false);
            String v = VanillaGui.bigDrawable(l.value(), false);
            int lw = VanillaGui.bigWidth(lab, false);
            int vw = VanillaGui.bigWidth(v, false);
            if (lw + vw + 4 > TEXT_W) {
                if (lw <= TEXT_W * 45 / 100) {
                    v = fit(v, TEXT_W - lw - 4);
                } else {
                    v = fit(v, TEXT_W * 60 / 100);
                    lab = fit(lab, TEXT_W - VanillaGui.bigWidth(v, false) - 4);
                }
                vw = VanillaGui.bigWidth(v, false);
            }
            if (!lab.isEmpty()) t.big(x0 + PAD, y, lab, l.labelRgb(), false);
            if (!v.isEmpty()) t.big(x0 + W - PAD - vw, y, v, l.valueRgb(), false);
        }
    }

    /** 큰 글자 너비가 max 를 넘으면 뒤를 자르고 "…" (max 가 너무 작으면 "") */
    public static String fit(String s, int max) {
        if (s == null) return "";
        String d = VanillaGui.bigDrawable(s, false);
        if (VanillaGui.bigWidth(d, false) <= max) return d;
        int dots = VanillaGui.bigWidth('…', false);
        if (max <= dots) return "";
        StringBuilder out = new StringBuilder();
        int w = 0;
        for (int i = 0; i < d.length(); ) {
            int cp = d.codePointAt(i);
            int cw = VanillaGui.bigWidth(cp, false);
            if (w + cw + dots > max) break;
            out.appendCodePoint(cp);
            w += cw;
            i += Character.charCount(cp);
        }
        return out.toString().stripTrailing() + "…";
    }

    /**
     * 글 (§ 서식 — 줄바꿈 \n) → 날개 줄들: 낱말 사이에서 줄을 나눔 (한 낱말이 너무 길면 글자 사이), 줄마다 첫 § 색 (없으면 rgb).
     * 상자 창 본문은 밝은 바탕 (베드락 창) 색이라 {@link #light} 로 바꿔 줌
     */
    public static List<Line> wrap(String text, int rgb) {
        List<Line> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String raw : text.split("\n")) {
            int color = firstColor(raw, rgb);
            String plain = raw.replaceAll("§.", "").strip();
            if (plain.isEmpty()) {
                out.add(Line.gap());
                continue;
            }
            StringBuilder cur = new StringBuilder();
            for (String word : plain.split(" ")) {
                if (word.isEmpty()) continue;
                String next = cur.isEmpty() ? word : cur + " " + word;
                if (VanillaGui.bigWidth(VanillaGui.bigDrawable(next, false), false) <= TEXT_W) {
                    cur.setLength(0);
                    cur.append(next);
                    continue;
                }
                if (!cur.isEmpty()) {
                    out.add(Line.text(cur.toString(), color));
                    cur.setLength(0);
                }
                // 한 낱말이 한 줄보다 길면 글자 사이에서
                String rest = word;
                while (VanillaGui.bigWidth(VanillaGui.bigDrawable(rest, false), false) > TEXT_W) {
                    int w = 0;
                    int cut = 0;
                    while (cut < rest.length()) {
                        int cp = rest.codePointAt(cut);
                        int cw = VanillaGui.bigWidth(cp, false);
                        if (w + cw > TEXT_W) break;
                        w += cw;
                        cut += Character.charCount(cp);
                    }
                    if (cut <= 0) break;
                    out.add(Line.text(rest.substring(0, cut), color));
                    rest = rest.substring(cut);
                }
                cur.append(rest);
            }
            if (!cur.isEmpty()) out.add(Line.text(cur.toString(), color));
        }
        return out;
    }

    /** 줄의 첫 § 색 (없으면 def) */
    static int firstColor(String s, int def) {
        int i = s.indexOf('§');
        while (i >= 0 && i + 1 < s.length()) {
            char c = Character.toLowerCase(s.charAt(i + 1));
            if (Character.digit(c, 16) >= 0) return VanillaGui.legacyColor("§" + c, def);
            i = s.indexOf('§', i + 2);
        }
        return def;
    }

    // ------------------------------------------------------------ 메뉴 (Shift + F) 의 날개 글

    /** 메뉴의 위 탭 쪽 (홈 · 스탯 · 장비 · 스킬) 양옆 날개 — UnitLevels.at 안에서 (숫자 단위 = 이 사람 레벨) */
    static void menu(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        net.minecraft.server.level.ServerPlayer sp = g.sp;
        switch (g.page) {
            case HOME -> {
                wing(t, LEFT, 6, "내 정보", me(sp));
                wing(t, RIGHT, 6, "조작", controls());
            }
            case STATS -> {
                wing(t, LEFT, 6, "총 스펙", spec(sp));
                wing(t, RIGHT, 6, "스탯이 하는 일", stats(sp));
            }
            case EQUIP -> {
                wing(t, LEFT, 6, "총 스펙", spec(sp));
                wing(t, RIGHT, 6, "장착한 무기", weapon(sp));
            }
            case SKILLS -> {
                wing(t, LEFT, 6, "스킬 키", keys(sp));
                wing(t, RIGHT, 6, "룬 칸 (F → 숫자)", runes(sp));
            }
            default -> {
            }
        }
    }

    /** 홈 왼쪽: 이름 · 레벨 · 직업 · 경험치 · 전투력 · 금화 · 남은 스탯 포인트 */
    static List<Line> me(net.minecraft.server.level.ServerPlayer sp) {
        List<Line> out = new ArrayList<>();
        out.add(Line.text(sp.getGameProfile().name(), VanillaGui.GOLD));
        mmorpg.core.Jobs.Job job = mmorpg.fabric.job.JobSystem.job(sp);
        out.add(Line.text("Lv." + sp.experienceLevel + " · " + (job == null ? "직업 없음" : job.name()), VanillaGui.CREAM));
        out.add(Line.gap());
        boolean maxed = mmorpg.core.Leveling.atMax(sp.experienceLevel);
        float prog = maxed ? 1F : Math.max(0F, Math.min(1F, sp.experienceProgress));
        out.add(Line.pair("경험치", maxed ? "MAX" : String.format(java.util.Locale.ROOT, "%.1f%%", Math.floor(prog * 1000) / 10.0)));
        out.add(Line.pair("전투력", VanillaGui.commas(mmorpg.fabric.CombatPowers.of(sp).cp()), VanillaGui.GOLD));
        out.add(Line.pair("금화", VanillaGui.commas(mmorpg.fabric.economy.Wallet.total(sp, mmorpg.core.Economy.Kind.GOLD)), VanillaGui.GOLD));
        int point = mmorpg.fabric.StatSheet.of(sp).point();
        out.add(Line.pair("스탯 포인트", String.valueOf(point), point > 0 ? VanillaGui.GREEN : VanillaGui.DIM));
        return out;
    }

    /** 홈 오른쪽: 조작 (메뉴 「조작」 칸 · 스킬 쪽 도움말과 같은 말) */
    static List<Line> controls() {
        List<Line> out = new ArrayList<>();
        out.add(key("F", "스킬 모드"));
        out.add(Line.text("일반 → 룬 → 직업", VanillaGui.MUTED));
        out.add(key("1 ~ " + mmorpg.fabric.rune.SkillBar.SIZE, "룬 (룬 모드)"));
        out.add(Line.text("직업 스킬 키", VanillaGui.GOLD));
        out.add(Line.text("우 · ⇧우 · ⇧좌", VanillaGui.CREAM));
        out.add(Line.text("⇧⇧ · Q · ⇧Q", VanillaGui.CREAM));
        out.add(key("⇧ + F", "메뉴"));
        out.add(key("⇧ + 우클릭", "사람"));
        out.add(Line.text("정보 · 친구 · 거래", VanillaGui.MUTED));
        out.add(key("F5", "3인칭"));
        out.add(Line.text("⇧ = Shift", VanillaGui.DIM));
        return out;
    }

    /** 조작 한 줄: 키 (금빛) · 하는 일 (크림) */
    private static Line key(String k, String what) {
        return new Line(k, VanillaGui.GOLD, what, VanillaGui.CREAM);
    }

    /** "§7이름 §f값" 꼴 줄 (총 스펙 — VanillaEquip.spec) */
    private static final java.util.regex.Pattern SPEC = java.util.regex.Pattern.compile("^§7(.+?) §([0-9a-f])(.*)$");

    /** 총 스펙 (장비 쪽 「총 스펙」 칸의 설명 상자와 같은 줄 — 빈 줄 · 끝의 안내 줄은 뺌) */
    static List<Line> spec(net.minecraft.server.level.ServerPlayer sp) {
        mmorpg.fabric.CombatPowers.Sheet power = mmorpg.fabric.CombatPowers.of(sp);
        List<String> src = VanillaEquip.spec(power, mmorpg.fabric.gear.Equipment.word(sp),
                mmorpg.core.ArmorGear.enabled() ? mmorpg.fabric.gear.ArmorSystem.defense(sp) : -1);
        List<Line> out = new ArrayList<>();
        for (String l : src) {
            java.util.regex.Matcher m = SPEC.matcher(l);
            if (!m.matches()) continue;
            String value = m.group(3);
            int rgb = VanillaGui.legacyColor("§" + m.group(2), VanillaGui.WHITE);
            int warn = value.indexOf("§c(");
            if (warn >= 0) {
                value = value.substring(0, warn);
                rgb = VanillaGui.RED;
            }
            int paren = value.indexOf(" §7(");
            if (paren >= 0) value = value.substring(0, paren);
            if (m.group(1).equals("전투력")) rgb = VanillaGui.GOLD;
            else if (rgb == 0xFFFFFF) rgb = VanillaGui.WHITE;
            out.add(Line.pair(m.group(1), value.replaceAll("§.", "").strip(), rgb));
        }
        return out;
    }

    /** 스탯 쪽 오른쪽: 스탯마다 값 (장비 · 버프로 오른 값은 초록) + 지금 하는 일 (기둥 설명 상자의 첫 줄) · 남은 포인트 */
    static List<Line> stats(net.minecraft.server.level.ServerPlayer sp) {
        mmorpg.fabric.StatSheet s = mmorpg.fabric.StatSheet.of(sp);
        mmorpg.fabric.CombatPowers.Sheet basis = mmorpg.fabric.CombatPowers.of(sp);
        String held = mmorpg.fabric.gear.Equipment.word(sp);
        double flatMult = basis.weaponAttack() > 0 ? 1 + basis.flatAttack() / basis.weaponAttack() : 1;
        List<Line> out = new ArrayList<>();
        for (String k : VanillaStats.ORDER) {
            if (!mmorpg.core.Stats.STAT_KEYS.contains(k)) continue;
            mmorpg.core.Obj info = mmorpg.core.Stats.info(k);
            int value = s.stat(k);
            int shown = (int) Math.round(mmorpg.core.Stats.get(s.eff(), k));
            out.add(new Line(info.str("name"), VanillaGui.legacyColor(info.str("color"), VanillaGui.WHITE), VanillaGui.compact(shown),
                    shown > value ? VanillaGui.GREEN : VanillaGui.WHITE));
            String does;
            if (k.equals("vit")) {
                does = "최대 체력 " + VanillaGui.commas(mmorpg.core.Units.round(s.maxHp()));
            } else {
                List<String> lines = VanillaStats.attackLines(s, k, info, basis.weapon(), basis.enh(), held, flatMult);
                does = lines.isEmpty() ? "" : lines.get(0);
                // 괄호 (1당 · 붙지 않음) · 뒤 몫 (공속 줄의 "· 평타 …") 은 뺌 — 기둥의 설명 상자에 다 있음
                for (String cut : new String[]{" §7(", " §7·"}) {
                    int at = does.indexOf(cut);
                    if (at >= 0) does = does.substring(0, at);
                }
                does = does.replaceAll("§.", "").strip();
            }
            out.add(Line.text(does, VanillaGui.MUTED));
        }
        int point = s.point();
        out.add(Line.gap());
        out.add(Line.pair("남은 포인트", String.valueOf(point), point > 0 ? VanillaGui.GREEN : VanillaGui.DIM));
        return out;
    }

    /** 장비 쪽 오른쪽: 장착한 무기의 설명 (아이템 설명 상자와 같은 줄 — 이름 · 공격력 · 주옵션 · 부옵션 · 특수 능력) */
    static List<Line> weapon(net.minecraft.server.level.ServerPlayer sp) {
        List<Line> out = new ArrayList<>();
        net.minecraft.world.item.ItemStack st = mmorpg.fabric.gear.Equipment.weaponStack(sp);
        mmorpg.core.Weapon w = mmorpg.fabric.RpgCombat.weaponOf(st);
        if (w == null) {
            out.add(Line.text("장착한 무기 없음", VanillaGui.DIM));
            out.add(Line.gap());
            out.add(Line.text("가방의 무기를 누르면 낌", VanillaGui.MUTED));
            return out;
        }
        int enh = mmorpg.fabric.gear.WeaponEnhance.of(st);
        String name = mmorpg.fabric.BedrockText.toJava(enh > 0 ? mmorpg.core.Weapons.enhancedName(w, enh, null) : w.name());
        out.add(Line.text(name.replaceAll("§.", ""), VanillaWings.firstColor(name, VanillaGui.GOLD)));
        for (String l : mmorpg.core.Weapons.weaponTip(w, false, enh, mmorpg.fabric.gear.WeaponData.subsOrNull(st), mmorpg.fabric.gear.WeaponData.qualityOrNull(st))) {
            out.addAll(wrap(mmorpg.fabric.BedrockText.toJava(l), VanillaGui.CREAM));
        }
        // 빈 줄이 이어지면 하나로
        List<Line> tidy = new ArrayList<>();
        for (Line l : out) if (!(l.empty() && (tidy.isEmpty() || tidy.get(tidy.size() - 1).empty()))) tidy.add(l);
        return tidy;
    }

    /** 스킬 쪽 왼쪽: 스킬 키 여섯 — 키 · 끼운 스킬 이름 */
    static List<Line> keys(net.minecraft.server.level.ServerPlayer sp) {
        List<Line> out = new ArrayList<>();
        for (mmorpg.fabric.job.SkillKeys.Key k : mmorpg.fabric.job.SkillKeys.Key.values()) {
            String what = mmorpg.fabric.job.SkillKeys.bound(sp, k);
            String name = mmorpg.fabric.job.SkillKeys.name(sp, what);
            boolean none = what.isEmpty() || name.startsWith("§8");
            out.add(new Line(k.shortLabel, VanillaGui.GOLD, none ? "—" : name.replaceAll("§.", ""), none ? VanillaGui.DIM : firstColor(name, VanillaGui.CREAM)));
        }
        out.add(Line.gap());
        out.add(Line.text("스킬을 누르고", VanillaGui.MUTED));
        out.add(Line.text("→ 키 칸에 끼움", VanillaGui.MUTED));
        return out;
    }

    /** 스킬 쪽 오른쪽: 룬 칸 여덟 — 번호 · 룬 이름 (등급 색) */
    static List<Line> runes(net.minecraft.server.level.ServerPlayer sp) {
        List<Line> out = new ArrayList<>();
        for (int i = 0; i < mmorpg.fabric.rune.SkillBar.SIZE && i < 8; i++) {
            mmorpg.core.Runes.Rune r = mmorpg.fabric.rune.RuneItems.runeOf(mmorpg.fabric.rune.SkillBar.get(sp, i));
            out.add(r == null ? new Line(String.valueOf(i + 1), VanillaGui.GOLD, "—", VanillaGui.DIM)
                    : new Line(String.valueOf(i + 1), VanillaGui.GOLD, r.def().str("name"), VanillaGui.legacyColor(r.gradeColor(), VanillaGui.CREAM)));
        }
        out.add(Line.gap());
        out.add(Line.pair("룬 좌클릭", "넣기", VanillaGui.CREAM));
        out.add(Line.pair("칸 우클릭", "빼기", VanillaGui.CREAM));
        return out;
    }

    /** 밝은 바탕 (베드락 상자 창 본문) 의 짙은 색 → 남색 판의 밝은 색 (MarketWindow.dark 의 반대) */
    public static String light(String s) {
        if (s == null) return "";
        return s.replace("§0", "§f").replace("§8", "§7").replace("§2", "§a").replace("§4", "§c").replace("§1", "§9").replace("§5", "§d")
                .replace("§3", "§b");
    }
}
