package mmorpg.core;

/** 2026-12-28 돌파 다양화 도구: 영웅 · 초월 · 한정 룬의 단계 3 · 6 총 배율 (나누기 전 — grow 를 맞출 때) */
public final class RuneGrow {
    public static void main(String[] a) {
        for (String fam : Runes.ALL_FAMILIES) {
            for (String g : Runes.GRADE_ORDER) {
                Runes.Rune r = Runes.parseRune(Runes.runeId(fam, g));
                if (r == null || !RuneBreak.awakened(r)) continue;
                System.out.println(fam + "\t" + g + "\t" + r.def().str("fn") + "\t" + RuneBreak.total(r, 0) + "\t" + RuneBreak.total(r, 3) + "\t" + RuneBreak.total(r, 6)
                        + "\t" + RuneBreak.share(r, 3) + "\t" + RuneBreak.share(r, 6));
            }
        }
    }
}
