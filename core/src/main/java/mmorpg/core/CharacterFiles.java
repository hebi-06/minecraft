package mmorpg.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * 2026-12-24 캐릭터 여러 개의 파일 (자바 전용 — 서버 · 시험이 같은 것을 씀). 한 사람 (UUID) 의 폴더 dir 에:
 * <ul>
 * <li>account.json — 지금 캐릭터 칸 (current — 0 = 아직 고르지 않은 새 몸), 열린 칸 수, 칸마다 요약 (직업 · 레벨 · 이야기 · 만든 때 · 마지막 접속), 하던 바꾸기
 * (swap — 서버가 도중에 멈춰도 이어서 끝냄)</li>
 * <li>slot&lt;N&gt;.dat — 지금 캐릭터가 아닌 캐릭터의 플레이어 파일 (지금 캐릭터는 세계의 플레이어 파일 live 에 그대로 — 바닐라 · 모드가 늘 하던 대로)</li>
 * <li>deleted/ — 지운 캐릭터 (되살릴 수 있게 남김 — 보이지 않음)</li>
 * </ul>
 * 바꾸기 (from → to): 1) 지금 캐릭터 파일 (live) 을 slot&lt;from&gt; 으로 (save) · 지움 (discard — 고르지 않은 새 몸) · deleted 로 (delete) → 2) slot&lt;to&gt; 를
 * live 로 (없으면 live 없음 — 바닐라가 새 몸을 만듦). 단계마다 account.json 의 swap.stage 를 적고, 파일 옮김은 한 번에 (같은 디스크 안 이름 바꾸기).
 */
public final class CharacterFiles {
    private CharacterFiles() {}

    public static final String SAVE = "save", DISCARD = "discard", DELETE = "delete";

    /** 칸 하나의 요약 */
    public record Summary(String job, int level, String story, long created, long played) {
        public Map<String, Object> json() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("job", job == null ? "" : job);
            m.put("level", level);
            m.put("story", story == null ? "" : story);
            m.put("created", created);
            m.put("played", played);
            return m;
        }

        static Summary of(Obj o) {
            return new Summary(o.strOr("job", ""), (int) o.numOr("level", 1), o.strOr("story", ""), (long) o.numOr("created", 0), (long) o.numOr("played", 0));
        }
    }

    /** 하던 바꾸기: from · to · from 을 어떻게 (save · discard · delete) · 단계 (1 = 시작, 2 = from 끝남) */
    public record Swap(int from, int to, String mode, int stage, long time) {}

    /** 한 사람의 계정 */
    public static final class Account {
        public int current;
        public int slots;
        public final TreeMap<Integer, Summary> chars = new TreeMap<>();
        public Swap swap;

        public Account(int current, int slots) {
            this.current = current;
            this.slots = slots;
        }

        /** 칸에 캐릭터가 있는지 (지금 캐릭터 포함) */
        public boolean has(int slot) {
            return chars.containsKey(slot);
        }

        /** 빈 칸 중 가장 앞 (없으면 -1) */
        public int firstEmpty() {
            for (int s = 1; s <= slots; s++) if (!chars.containsKey(s)) return s;
            return -1;
        }
    }

    public static Path accountFile(Path dir) {
        return dir.resolve("account.json");
    }

    public static Path slotFile(Path dir, int slot) {
        return dir.resolve("slot" + slot + ".dat");
    }

    static Path slotOld(Path dir, int slot) {
        return dir.resolve("slot" + slot + ".dat_old");
    }

    /** 계정을 읽음 (없으면 null) */
    public static Account load(Path dir) throws IOException {
        Path f = accountFile(dir);
        if (!Files.isRegularFile(f)) return null;
        Obj o = new Obj(Json.parseObject(Files.readString(f, StandardCharsets.UTF_8)), "account");
        Account a = new Account((int) o.numOr("current", 1), Math.max(1, (int) o.numOr("slots", 2)));
        Obj chars = o.objOrNull("chars");
        if (chars != null) {
            for (String k : chars.keys()) {
                Obj c = chars.objOrNull(k);
                if (c == null) continue;
                try {
                    a.chars.put(Integer.parseInt(k), Summary.of(c));
                } catch (NumberFormatException e) {
                    // 모르는 칸 이름은 건너뜀
                }
            }
        }
        Obj sw = o.objOrNull("swap");
        if (sw != null && sw.has("to")) {
            a.swap = new Swap((int) sw.numOr("from", 0), (int) sw.numOr("to", 0), sw.strOr("mode", SAVE), (int) sw.numOr("stage", 1), (long) sw.numOr("time", 0));
        }
        return a;
    }

    /** 계정을 씀 (임시 파일 → 이름 바꾸기) */
    public static void save(Path dir, Account a) throws IOException {
        Files.createDirectories(dir);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("version", 1);
        m.put("current", a.current);
        m.put("slots", a.slots);
        Map<String, Object> chars = new LinkedHashMap<>();
        for (Map.Entry<Integer, Summary> e : a.chars.entrySet()) chars.put(String.valueOf(e.getKey()), e.getValue().json());
        m.put("chars", chars);
        if (a.swap != null) {
            Map<String, Object> sw = new LinkedHashMap<>();
            sw.put("from", a.swap.from());
            sw.put("to", a.swap.to());
            sw.put("mode", a.swap.mode());
            sw.put("stage", a.swap.stage());
            sw.put("time", a.swap.time());
            m.put("swap", sw);
        }
        Path tmp = dir.resolve("account.json.tmp");
        Files.writeString(tmp, Json.stringify(m), StandardCharsets.UTF_8);
        move(tmp, accountFile(dir));
    }

    /**
     * 바꾸기 (지금 캐릭터 파일 live · 그 백업 liveOld 는 이미 저장됨 — 서버가 몸을 세계에서 뺀 뒤): from 을 mode 대로 · to 를 live 로 · current = to. 단계마다 적음
     * (멈추면 {@link #resume} 이 이어서)
     */
    public static void swap(Path dir, Path live, Path liveOld, Account a, int to, String mode, long now) throws IOException {
        a.swap = new Swap(a.current, to, mode, 1, now);
        save(dir, a);
        resume(dir, live, liveOld, a, now);
    }

    /** 하던 바꾸기를 이어서 끝냄 (없으면 아무것도 안 함) — true 면 끝냄 */
    public static boolean resume(Path dir, Path live, Path liveOld, Account a, long now) throws IOException {
        Swap s = a.swap;
        if (s == null) return false;
        if (s.stage() < 2) {
            int from = s.from();
            switch (s.mode()) {
                case SAVE -> {
                    if (from >= 1) {
                        if (Files.exists(live)) move(live, slotFile(dir, from));
                        if (Files.exists(liveOld)) move(liveOld, slotOld(dir, from));
                    } else {
                        Files.deleteIfExists(live);
                        Files.deleteIfExists(liveOld);
                    }
                }
                case DELETE -> {
                    Path del = dir.resolve("deleted");
                    Files.createDirectories(del);
                    if (Files.exists(live)) move(live, del.resolve("slot" + from + "-" + now + ".dat"));
                    Files.deleteIfExists(liveOld);
                    a.chars.remove(from);
                }
                default -> {
                    Files.deleteIfExists(live);
                    Files.deleteIfExists(liveOld);
                }
            }
            a.swap = s = new Swap(s.from(), s.to(), s.mode(), 2, s.time());
            save(dir, a);
        }
        int to = s.to();
        if (to >= 1 && Files.exists(slotFile(dir, to))) {
            move(slotFile(dir, to), live);
            if (Files.exists(slotOld(dir, to))) move(slotOld(dir, to), liveOld);
        } else {
            // 새 캐릭터 (또는 고르지 않은 새 몸): 플레이어 파일이 없어야 바닐라가 새 몸을 만듦 (백업 .dat_old 로 돌아가지 않게)
            Files.deleteIfExists(live);
            Files.deleteIfExists(liveOld);
        }
        a.current = to;
        a.swap = null;
        save(dir, a);
        return true;
    }

    /** 지금이 아닌 칸의 캐릭터를 지움 (deleted 로 옮김 · 요약을 지움) */
    public static void delete(Path dir, Account a, int slot, long now) throws IOException {
        if (slot == a.current) throw new IllegalArgumentException("current character: swap with mode delete");
        Path del = dir.resolve("deleted");
        Files.createDirectories(del);
        if (Files.exists(slotFile(dir, slot))) move(slotFile(dir, slot), del.resolve("slot" + slot + "-" + now + ".dat"));
        Files.deleteIfExists(slotOld(dir, slot));
        a.chars.remove(slot);
        save(dir, a);
    }

    private static void move(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
