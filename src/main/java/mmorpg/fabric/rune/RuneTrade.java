package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import mmorpg.core.Runes;
import mmorpg.fabric.Notify;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * 2026-12-23 룬 거래 제한 (사용자 "룬 스킬을 서로 번갈아가면서 쓰는 것을 막기 위해 거래 제한을 둘거임 처음 뽑으면 2회를 기본으로 줄거임").
 * <ul>
 * <li>룬마다 주인 · 남은 거래 (아이템 CUSTOM_DATA — {@link #OWNER} · {@link #TRADES} · 이름 {@link #NAME}). 뽑으면 주인 = 뽑은 사람 · 거래 {@link #DEFAULT}회.</li>
 * <li>다른 사람의 룬을 스킬 칸에 올리면 ({@link SkillBar#equip}) 거래 1회를 쓰고 그 사람의 것이 됨. 남은 거래가 없으면 올릴 수 없음 (귀속) — 룬은 스킬 칸에서만
 * 쓰므로 주고받아 번갈아 쓰는 것을 막음.</li>
 * <li>주인이 없는 룬 (이 판 전의 룬 · 보스 · 퀘스트 · 명령어) 은 처음 올린 사람의 것 (거래를 쓰지 않음).</li>
 * <li>장터: 남은 거래가 없는 룬은 올릴 수 없음 (산 사람이 쓸 수 없어서 — MarketStore.refuse). 설명에 남은 거래.</li>
 * </ul>
 */
public final class RuneTrade {
    private RuneTrade() {}

    static final String OWNER = "rpg_rune_owner";
    static final String NAME = "rpg_rune_owner_name";
    static final String TRADES = "rpg_rune_trades";
    /** 뽑은 룬 · 주인이 없는 룬의 거래 횟수 */
    public static final int DEFAULT = 2;

    private static CompoundTag tag(ItemStack st) {
        CustomData d = st == null ? null : st.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }

    /** 주인 (없으면 null) — 2026-12-24 캐릭터마다 ({@link mmorpg.fabric.character.Characters#key}: 1번 캐릭터 = UUID · 그 뒤 = UUID#칸) */
    public static UUID owner(ItemStack st) {
        String s = ownerKey(st);
        if (s == null) return null;
        int hash = s.indexOf('#');
        try {
            return UUID.fromString(hash < 0 ? s : s.substring(0, hash));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 주인 캐릭터 열쇠 (없으면 null) */
    public static String ownerKey(ItemStack st) {
        String s = tag(st).getStringOr(OWNER, "");
        return s.isEmpty() ? null : s;
    }

    /** 남은 거래 (적힌 것이 없으면 {@link #DEFAULT}) */
    public static int trades(ItemStack st) {
        return Math.max(0, tag(st).getIntOr(TRADES, DEFAULT));
    }

    /** 주인 · 남은 거래를 적음 */
    public static void stamp(ItemStack st, ServerPlayer sp, int trades) {
        if (st == null || st.isEmpty() || sp == null) return;
        CompoundTag t = tag(st);
        t.putString(OWNER, mmorpg.fabric.character.Characters.key(sp));
        t.putString(NAME, mmorpg.fabric.character.Characters.label(sp));
        t.putInt(TRADES, Math.max(0, trades));
        st.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    /** 뽑은 룬: 주인 = 뽑은 사람 · 거래 {@link #DEFAULT}회 */
    public static ItemStack fresh(ItemStack st, ServerPlayer sp) {
        if (RuneItems.runeOf(st) != null) stamp(st, sp, DEFAULT);
        return st;
    }

    /**
     * 스킬 칸에 올리기 전에: 내 룬 · 주인 없는 룬이면 그대로 (주인 없는 것은 내 것으로), 다른 사람의 룬이면 거래 1회를 쓰고 내 것으로 (알림), 남은 거래가 없으면
     * 막힘. 막힌 글 (되면 null — st 를 바꿈)
     */
    public static String claim(ServerPlayer sp, ItemStack st) {
        Runes.Rune r = RuneItems.runeOf(st);
        if (r == null || sp == null) return null;
        String o = ownerKey(st);
        int t = trades(st);
        if (o == null) {
            stamp(st, sp, t);
            return null;
        }
        if (o.equals(mmorpg.fabric.character.Characters.key(sp))) return null;
        String name = r.gradeColor() + r.def().str("name");
        if (t <= 0) return "§c" + name + " §7— " + ownerName(st) + "에게 귀속된 룬입니다 §8(남은 거래 0회)";
        stamp(st, sp, t - 1);
        Notify.notify(sp, "§d룬 거래 §7— " + name + " §7이제 내 룬 §8(남은 거래 " + (t - 1) + "회)", 70);
        return null;
    }

    /**
     * 2026-12-24 창고에서 꺼냄 (사용자 "엔더상자에서 다른 캐릭터로 룬 스킬을 움기면 거래 횟수가 하나 없어지게, 원래 캐릭터에서 꺼내면 거래 횟수 안늘어남 그리고 거래에서 하면 또
     * 없어지게"): 같은 사람의 다른 캐릭터 룬이면 거래 1회를 쓰고 이 캐릭터의 것으로 (알림), 남은 거래가 없으면 막힘 (막힌 글 — 되면 null, st 를 바꿈). 주인이 없거나 이
     * 캐릭터 · 다른 사람의 룬이면 그대로 (다른 사람의 룬은 스킬 칸에 올릴 때 — {@link #claim})
     */
    public static String claimFromStorage(ServerPlayer sp, ItemStack st) {
        Runes.Rune r = RuneItems.runeOf(st);
        if (r == null || sp == null) return null;
        String o = ownerKey(st);
        String me = mmorpg.fabric.character.Characters.key(sp);
        if (o == null || o.equals(me) || !sp.getUUID().equals(owner(st))) return null;
        int t = trades(st);
        String name = r.gradeColor() + r.def().str("name");
        if (t <= 0) return "§c" + name + " §7— " + ownerName(st) + "에게 귀속된 룬이라 다른 캐릭터로 옮길 수 없습니다 §8(남은 거래 0회)";
        stamp(st, sp, t - 1);
        Notify.notify(sp, "§d룬 거래 §7— 다른 캐릭터의 " + name + " §7을 꺼냄 · 이제 이 캐릭터의 룬 §8(남은 거래 " + (t - 1) + "회)", 80);
        return null;
    }

    /** 장터에 올릴 수 없는 까닭 (룬이 아니거나 올릴 수 있으면 null) */
    public static String marketRefusal(ItemStack st) {
        if (RuneItems.runeOf(st) == null) return null;
        return owner(st) != null && trades(st) <= 0 ? "남은 거래가 없는 (귀속된) 룬은 올릴 수 없습니다" : null;
    }

    /** 설명 줄 ("거래 2회 남음 · 주인 홍길동" · "귀속 — 거래 불가") */
    public static List<String> tipLines(ItemStack st) {
        List<String> out = new ArrayList<>();
        if (RuneItems.runeOf(st) == null) return out;
        int t = trades(st);
        String who = owner(st) == null ? "" : " §8· 주인 " + ownerName(st);
        out.add(t > 0 ? "§d거래 " + t + "회 남음" + who : "§c귀속 — 거래 불가" + who);
        return out;
    }

    static String ownerName(ItemStack st) {
        String n = tag(st).getStringOr(NAME, "");
        return n.isEmpty() ? "다른 사람" : n;
    }
}
