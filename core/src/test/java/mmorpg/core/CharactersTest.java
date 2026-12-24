package mmorpg.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-24 캐릭터 여러 개 시험 (JUnit 없이 main — check-core.sh): 칸 규칙 (처음 2칸 · 최대 5칸 · 3번부터 골드 — 사용자 카드 "2칸 + 골드로 늘리기") 과 파일 바꾸기
 * (CharacterFiles — 지금 캐릭터 파일 ↔ 칸 파일 · 새 캐릭터는 플레이어 파일 없음 (백업 .dat_old 도) · 지우기 · 서버가 도중에 멈춘 뒤 이어서 끝냄). 하나라도 틀리면 종료 코드 1.
 */
public final class CharactersTest {
    private CharactersTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static String read(Path p) throws IOException {
        return Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8) : null;
    }

    private static void write(Path p, String s) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, s, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws IOException {
        // ---- 칸 규칙
        check(CharacterSlots.free() == 2, "2 free slots");
        check(CharacterSlots.max() == 5, "5 slots at most");
        check(CharacterSlots.price(1) == -1 && CharacterSlots.price(2) == -1 && CharacterSlots.price(6) == -1, "no price for free / out of range");
        check(CharacterSlots.price(3) == 50 && CharacterSlots.price(4) == 100 && CharacterSlots.price(5) == 200, "slot 3 · 4 · 5 = 50 · 100 · 200 gold");
        for (int s = 4; s <= CharacterSlots.max(); s++) check(CharacterSlots.price(s) > CharacterSlots.price(s - 1), "slot " + s + " costs more");
        check(CharacterSlots.next(2) == 3 && CharacterSlots.next(5) == -1 && CharacterSlots.next(0) == 3, "next slot to buy");
        check(CharacterSlots.clamp(0) == 2 && CharacterSlots.clamp(9) == 5, "clamp");
        check(CharacterSlots.chapterOf("mq_c0_03").equals("서장") && CharacterSlots.chapterOf("mq_c3_11").equals("3장") && CharacterSlots.chapterOf("x").isEmpty(), "chapter label");
        long day = 86_400_000L;
        check(CharacterSlots.ago(1000, 1000 + 5).equals("오늘") && CharacterSlots.ago(1, 1 + day).equals("어제") && CharacterSlots.ago(1, 1 + 3 * day).equals("3일 전"), "ago");

        // ---- 파일 바꾸기
        Path tmp = Files.createTempDirectory("chars");
        Path dir = tmp.resolve("rpg_characters").resolve("uuid");
        Path live = tmp.resolve("players").resolve("uuid.dat");
        Path liveOld = tmp.resolve("players").resolve("uuid.dat_old");
        write(live, "A");
        write(liveOld, "A-old");
        CharacterFiles.Account a = new CharacterFiles.Account(1, 2);
        a.chars.put(1, new CharacterFiles.Summary("swordsman", 12, "2장", 1, 2));
        CharacterFiles.save(dir, a);
        CharacterFiles.Account back = CharacterFiles.load(dir);
        check(back != null && back.current == 1 && back.slots == 2 && back.chars.get(1).job().equals("swordsman") && back.chars.get(1).level() == 12, "account round trip");

        // 1 → 2 (새 캐릭터): A 는 칸 1 파일로 · 플레이어 파일 없음 (백업도)
        a.chars.put(2, new CharacterFiles.Summary("", 1, "", 3, 3));
        CharacterFiles.swap(dir, live, liveOld, a, 2, CharacterFiles.SAVE, 10);
        check("A".equals(read(CharacterFiles.slotFile(dir, 1))), "A saved to slot 1");
        check(!Files.exists(live) && !Files.exists(liveOld), "new character: no player file (vanilla makes a fresh body) " + read(live) + " " + read(liveOld));
        check(a.current == 2 && a.swap == null && CharacterFiles.load(dir).current == 2, "current = 2");
        // 바닐라가 B 를 만들고 저장함
        write(live, "B");
        // 2 → 1: B 는 칸 2 로 · A 가 돌아옴
        CharacterFiles.swap(dir, live, liveOld, a, 1, CharacterFiles.SAVE, 20);
        check("A".equals(read(live)) && "A-old".equals(read(liveOld)), "A back as the player file (with its backup)");
        check("B".equals(read(CharacterFiles.slotFile(dir, 2))) && !Files.exists(CharacterFiles.slotFile(dir, 1)), "B saved to slot 2");
        check(a.current == 1, "current = 1");

        // 지금이 아닌 칸 지우기
        CharacterFiles.delete(dir, a, 2, 30);
        check(!Files.exists(CharacterFiles.slotFile(dir, 2)) && !a.chars.containsKey(2) && Files.exists(dir.resolve("deleted").resolve("slot2-30.dat")), "delete slot 2 (kept in deleted/)");
        boolean threw = false;
        try {
            CharacterFiles.delete(dir, a, 1, 31);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check(threw, "current character is not deleted directly");

        // 지금 캐릭터 지우기 (바꾸기 delete → 0 = 고르지 않은 새 몸)
        CharacterFiles.swap(dir, live, liveOld, a, 0, CharacterFiles.DELETE, 40);
        check(!Files.exists(live) && !Files.exists(liveOld) && a.current == 0 && !a.chars.containsKey(1), "delete current → fresh body");
        check(Files.exists(dir.resolve("deleted").resolve("slot1-40.dat")), "deleted current kept in deleted/");
        // 새 몸이 저장됨 → 칸 1 의 새 캐릭터를 고르면 그대로 (바꾸기 없이 current = 1 — 서버가 함), 다른 칸 (만들어 둔 C) 로 가면 새 몸은 버림
        write(live, "fresh");
        write(CharacterFiles.slotFile(dir, 2), "C");
        a.chars.put(2, new CharacterFiles.Summary("mage", 30, "5장", 5, 6));
        CharacterFiles.swap(dir, live, liveOld, a, 2, CharacterFiles.DISCARD, 50);
        check("C".equals(read(live)) && a.current == 2, "fresh body discarded · C loaded");
        check(!Files.exists(CharacterFiles.slotFile(dir, 0)), "no slot 0 file");

        // 서버가 도중에 멈춤 (1단계 — 적었지만 옮기지 못함): 이어서 끝냄
        a.chars.put(3, new CharacterFiles.Summary("", 1, "", 7, 7));
        a.slots = 3;
        a.swap = new CharacterFiles.Swap(2, 3, CharacterFiles.SAVE, 1, 60);
        CharacterFiles.save(dir, a);
        CharacterFiles.Account crashed = CharacterFiles.load(dir);
        check(crashed.swap != null && crashed.swap.to() == 3 && crashed.swap.stage() == 1, "journal survives");
        check(CharacterFiles.resume(dir, live, liveOld, crashed, 61), "resume runs");
        check("C".equals(read(CharacterFiles.slotFile(dir, 2))) && !Files.exists(live) && crashed.current == 3 && crashed.swap == null, "resumed: C saved to slot 2, new character 3");
        // 2단계 (칸 저장은 끝, 불러오기 전): 칸 2 를 다시 덮지 않음
        write(live, "D");
        crashed.swap = new CharacterFiles.Swap(3, 2, CharacterFiles.SAVE, 1, 70);
        CharacterFiles.save(dir, crashed);
        // 1단계를 끝낸 것처럼: D 를 칸 3 으로 옮기고 stage 2 를 적음
        Files.move(live, CharacterFiles.slotFile(dir, 3));
        crashed.swap = new CharacterFiles.Swap(3, 2, CharacterFiles.SAVE, 2, 70);
        CharacterFiles.save(dir, crashed);
        CharacterFiles.Account c2 = CharacterFiles.load(dir);
        CharacterFiles.resume(dir, live, liveOld, c2, 71);
        check("C".equals(read(live)) && "D".equals(read(CharacterFiles.slotFile(dir, 3))) && c2.current == 2, "resumed at stage 2: C loaded, D kept");
        check(!CharacterFiles.resume(dir, live, liveOld, c2, 72), "nothing to resume");
        check(c2.firstEmpty() == -1 || c2.firstEmpty() == 1, "first empty slot " + c2.firstEmpty());

        System.out.println("CharactersTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
