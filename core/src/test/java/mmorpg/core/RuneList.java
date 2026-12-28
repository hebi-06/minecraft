package mmorpg.core;

/** 2026-12-28 돌파 다양화: 영웅 · 초월 · 한정 룬 목록 (계열 · 등급 · fn · 이름 · 배율 합 · 재사용) */
public final class RuneList {
    public static void main(String[] a) {
        for (String fam : Runes.ALL_FAMILIES) {
            for (String g : Runes.GRADE_ORDER) {
                Runes.Rune r = Runes.parseRune(Runes.runeId(fam, g));
                if (r == null) continue;
                boolean lim = Runes.LIMITED_ORDER.contains(fam);
                if (!lim && !g.equals("hero") && !g.equals("transcend")) continue;
                System.out.println((lim ? "limited" : g) + "\t" + fam + "\t" + r.def().str("fn") + "\t" + r.def().strOr("name", "?") + "\t" + r.cd() + "\t" + Runes.runeTotalMult(r.def()));
            }
        }
    }
}
