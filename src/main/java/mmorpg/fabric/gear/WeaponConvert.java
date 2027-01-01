package mmorpg.fabric.gear;

import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.core.Weapons;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgWeaponItem;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-11 무기 컨셉: 예전 조합 무기 (rpg:&lt;종류&gt;_l&lt;레벨&gt;_&lt;등급&gt; — 철검 · 발뭉 · 그람 …) 를 같은 종류 · 같은 등급 · 같은 레벨의 컨셉 무기로 바꿈
 * (core Weapons.currentWeapon — 일반 → 철 · 강철, 희귀 → 푸른 강철, 고귀 → 황금 · 룬 · 별철, 영웅 → 심해, 초월 → 레바테인 (2026-12-31 부터 영웅)).
 * <ul>
 * <li>강화 단계 · 이름표 · 시험용 표시 같은 구성 요소는 그대로, 부옵션은 그 등급 수만큼 새로 굴림. 기본 공격력은 같거나 높음 (깡공 컨셉 +8%).
 * <li>2026-12-12 바뀐 무기는 장비 분해에서 골드를 주지 않음 (WeaponData noGold — 예전에 실버로 산 무기가 한꺼번에 골드가 되지 않게).
 * <li>언제: 접속할 때 가방 · 엔더 상자 · 창고 (/창고 의 상자들). 주기 검사는 하지 않음 — 예전 무기는 바뀌기 전에도 그대로 동작하고 (주옵션 없음), 새로 얻을 길이 없어 접속 때로 충분.
 * <li>원래 디자인 (예전 조합의 모양) 은 그 사람의 무기 스킨으로 줌 ({@link #onConvert} — cosmetic 쪽이 채움).
 * </ul>
 */
public final class WeaponConvert {
    private WeaponConvert() {}

    /** 바뀐 무기마다 부름 (플레이어 · 예전 무기 · 새 무기) — 원래 디자인을 스킨으로 주는 쪽이 건다 (없으면 아무것도 하지 않음) */
    public interface Hook {
        void converted(ServerPlayer sp, Weapon old, Weapon now);
    }

    public static Hook onConvert = (sp, old, now) -> {};

    /** Mmorpg.onInitialize */
    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.player;
            int n = convertAll(sp, sp.getInventory()) + convertAll(sp, sp.getEnderChestInventory()) + convertStorage(sp);
            if (n > 0) Notify.say(sp, "§6[무기] §f예전 무기 " + n + "자루가 새 컨셉 무기로 바뀌었습니다. §7원래 모양은 무기 스킨으로 받았습니다 (꾸미기 창).");
            demoteAll(sp);
        });
    }

    // ------------------------------------------------------------ 등급이 내려간 컨셉 (2026-12-31 레바테인: 초월 → 영웅)

    /**
     * 등급이 내려간 컨셉 (사용자 "레바테인 너무 만들기 쉬운거 같음 고귀등급으로 하향시키고 초월등급은 다른걸로 만들거임" · 카드 "이미 가진 사람 건 → 같이 고귀로 내림" · 2026-12-31 "영웅으로 바꿔" — 초월 바로 아래, 부옵션 셋):
     * 등급 · 공격력 · 주옵션 · 특수 능력은 규칙 (컨셉의 등급) 이 바꾸고, 여기서는 아이템에 적힌 부옵션을 그 등급의 줄 수로 줄임
     */
    static final java.util.Set<String> DEMOTED = java.util.Set.of("laevateinn");
    /** 접속 때 한 번 정리한 캐릭터 (엔티티 태그 — 저장됨). 그 뒤 운영자가 /부옵션 으로 늘린 것은 그대로 */
    static final String DEMOTE_TAG = "mmorpg.lae_hero";

    /**
     * 내려간 등급보다 부옵션 줄이 많은 레바테인이면 좋은 줄만 남김 (값 ÷ 그 부옵션의 최대가 큰 것부터 등급 수만큼 · 적힌 차례 그대로). 강화 · 품질 · 분해 골드 표시는 그대로.
     * 바꿨으면 true
     */
    public static boolean demote(ItemStack stack) {
        Weapon w = WeaponData.concept(stack);
        if (w == null || !DEMOTED.contains(w.concept())) return false;
        java.util.List<mmorpg.core.ArmorGear.Sub> subs = WeaponData.subsOrNull(stack);
        int n = WeaponConcepts.subCount(w.grade().id());
        if (subs == null || subs.size() <= n) return false;
        java.util.List<Integer> order = new java.util.ArrayList<>();
        for (int i = 0; i < subs.size(); i++) order.add(i);
        order.sort(java.util.Comparator.<Integer>comparingDouble(i -> -worth(subs.get(i), w.level())).thenComparingInt(i -> i));
        java.util.List<Integer> keep = new java.util.ArrayList<>(order.subList(0, n));
        java.util.Collections.sort(keep);
        java.util.List<mmorpg.core.ArmorGear.Sub> out = new java.util.ArrayList<>();
        for (int i : keep) out.add(subs.get(i));
        WeaponData.set(stack, out);
        return true;
    }

    /** 부옵션 한 줄이 얼마나 잘 굴렀는지 (값 ÷ 그 레벨의 최대) */
    private static double worth(mmorpg.core.ArmorGear.Sub s, double level) {
        double[] r = WeaponConcepts.subRange(s.kind(), level);
        return r[1] > 0 ? s.value() / r[1] : 0;
    }

    /** 접속 때 (캐릭터마다 한 번): 가방 · 엔더 상자 · 창고의 레바테인을 정리하고 알림 — 가진 레바테인 수 */
    public static int demoteAll(ServerPlayer sp) {
        if (sp.entityTags().contains(DEMOTE_TAG)) return 0;
        sp.addTag(DEMOTE_TAG);
        int n = demoteIn(sp.getInventory()) + demoteIn(sp.getEnderChestInventory());
        try {
            mmorpg.fabric.storage.StorageData d = mmorpg.fabric.storage.StorageData.TYPE == null ? null : sp.getAttached(mmorpg.fabric.storage.StorageData.TYPE);
            if (d != null) for (int p = 0; p < d.pageCount(); p++) for (ItemStack s : d.page(p)) n += demoteOne(s);
        } catch (RuntimeException e) {
            mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] weapon demote (storage)", e);
        }
        if (n > 0) {
            Notify.say(sp, "§6[무기] §f레바테인이 §6영웅§f 등급으로 바뀌었습니다. §7공격력과 옵션이 영웅에 맞게 줄고, 부옵션은 좋은 세 줄만 남습니다.");
            mmorpg.core.WeaponConcepts.Back b = mmorpg.core.WeaponConcepts.salvageBack(mmorpg.core.Weapons.conceptWeapon("sword", "laevateinn", 60));
            Notify.say(sp, b == null ? "§7버리지 마세요 — 초월 무기 §e미스틸테인§7의 재료가 됩니다."
                    : "§7버리지 마세요 — 대장간에서 분해하면 §6레바테인 조각 " + b.count() + "개§7가 나오고, 새 초월 무기 §e미스틸테인§7의 재료가 됩니다.");
        }
        return n;
    }

    private static int demoteIn(Container c) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) n += demoteOne(c.getItem(i));
        return n;
    }

    /** 레바테인이면 1 (정리할 것이 있으면 정리) */
    private static int demoteOne(ItemStack s) {
        Weapon w = WeaponData.concept(s);
        if (w == null || !DEMOTED.contains(w.concept())) return 0;
        demote(s);
        return 1;
    }

    /** 예전 조합 무기면 바뀔 컨셉 무기 (아니면 null) */
    public static Weapon target(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !WeaponConcepts.enabled() || !(stack.getItem() instanceof RpgWeaponItem item)) return null;
        Weapon old = item.weapon();
        if (old.concept() != null) return null;
        Weapon now = Weapons.currentWeapon(old);
        return now == null || now.concept() == null || RpgItems.byId(now.id()) == null ? null : now;
    }

    /** 예전 조합 무기 하나를 컨셉 무기로 (구성 요소 그대로 · 부옵션 굴림) — 바뀔 것이 없으면 null */
    public static ItemStack convert(ItemStack old) {
        Weapon now = target(old);
        if (now == null) return null;
        ItemStack out = old.transmuteCopy(RpgItems.byId(now.id()), old.getCount());
        WeaponData.markNoGold(out); // 부옵션을 굴리고 · 2026-12-12 예전 무기에서 바뀐 것은 분해 골드 없음 (예전 갑옷에서 바뀐 갑옷과 같음)
        return out;
    }

    /** 창고 (/창고 — storage.StorageData 의 상자들) 의 예전 무기도 바꿈 — 바뀐 수 */
    public static int convertStorage(ServerPlayer sp) {
        int n = 0;
        try {
            // 창고를 한 번도 쓰지 않은 사람은 기록을 만들지 않음 (getAttached — 없으면 null)
            mmorpg.fabric.storage.StorageData d = mmorpg.fabric.storage.StorageData.TYPE == null ? null : sp.getAttached(mmorpg.fabric.storage.StorageData.TYPE);
            if (d == null) return 0;
            for (int p = 0; p < d.pageCount(); p++) {
                java.util.List<ItemStack> items = d.page(p);
                for (int i = 0; i < items.size(); i++) {
                    ItemStack s = items.get(i);
                    ItemStack now = convert(s);
                    if (now == null) continue;
                    Weapon old = ((RpgWeaponItem) s.getItem()).weapon();
                    items.set(i, now);
                    n++;
                    try {
                        onConvert.converted(sp, old, ((RpgWeaponItem) now.getItem()).weapon());
                    } catch (RuntimeException e) {
                        mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] weapon convert hook", e);
                    }
                }
            }
        } catch (RuntimeException e) {
            mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] weapon convert (storage)", e);
        }
        return n;
    }

    /**
     * 2026-12-25 직업이 바뀐 사람 (수호기사 → 팔라딘 — JobSystem.dropHidden): from 종류의 무기를 같은 컨셉 · 레벨의 to 종류로 (예전 조합 무기는 먼저 컨셉 무기로 ·
     * 구성 요소 — 부옵션 · 강화 · 분해 골드 표시 — 그대로). 가방 · 엔더 상자만 (창고는 캐릭터끼리 같이 써서 다른 캐릭터의 방패일 수 있음). 바뀐 수
     */
    public static int retype(ServerPlayer sp, String from, String to) {
        return retypeAll(sp.getInventory(), from, to) + retypeAll(sp.getEnderChestInventory(), from, to);
    }

    static int retypeAll(Container c, String from, String to) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack now = retype(c.getItem(i), from, to);
            if (now == null) continue;
            c.setItem(i, now);
            n++;
        }
        return n;
    }

    /** 무기 하나를 다른 종류로 (같은 컨셉 · 레벨 — 없으면 그 등급 · 레벨 칸의 기본 컨셉) — 바뀔 것이 없으면 null */
    public static ItemStack retype(ItemStack s, String from, String to) {
        if (s == null || s.isEmpty() || !(s.getItem() instanceof RpgWeaponItem item) || !from.equals(item.weapon().type())) return null;
        ItemStack src = s;
        ItemStack conv = convert(s);
        if (conv != null) src = conv;
        Weapon w = ((RpgWeaponItem) src.getItem()).weapon();
        Weapon t = w.concept() != null ? Weapons.conceptWeapon(to, w.concept(), w.level()) : null;
        if (t == null) t = Weapons.current(to, w.level(), w.grade().id());
        if (t == null || RpgItems.byId(t.id()) == null) return null;
        return src.transmuteCopy(RpgItems.byId(t.id()), src.getCount());
    }

    /** 칸마다 바꿈 — 바뀐 수 */
    public static int convertAll(ServerPlayer sp, Container c) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            ItemStack now = convert(s);
            if (now == null) continue;
            Weapon old = ((RpgWeaponItem) s.getItem()).weapon();
            c.setItem(i, now);
            n++;
            try {
                onConvert.converted(sp, old, ((RpgWeaponItem) now.getItem()).weapon());
            } catch (RuntimeException e) {
                mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] weapon convert hook", e);
            }
        }
        return n;
    }
}
