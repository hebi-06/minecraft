package mmorpg.core;

import java.util.Map;

/** 2026-12-28 돌파 다양화: 툴팁 보기 (계열 등급 단계…) */
public final class RuneTipShow {
    public static void main(String[] a) {
        Map<String, Double> st = Map.of("str", 60.0, "dex", 60.0, "vit", 60.0, "int", 60.0);
        for (int i = 0; i + 1 < a.length; i += 3) {
            Runes.Rune r = Runes.parseRune(Runes.runeId(a[i], a[i + 1]));
            int lv = Integer.parseInt(a[i + 2]);
            RuneTip.Viewer v = new RuneTip.Viewer(st, 1, 2500);
            System.out.println("==== " + a[i] + " " + a[i + 1] + " @" + lv);
            for (String l : RuneTip.lines(r, lv, v, true)) System.out.println(l.replaceAll("§.", ""));
            System.out.println("---- detail");
            for (String l : RuneTip.detail(r, lv, v)) System.out.println(l.replaceAll("§.", ""));
        }
    }
}
