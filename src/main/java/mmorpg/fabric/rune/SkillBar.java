package mmorpg.fabric.rune;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import mmorpg.core.Runes;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 스킬 칸 (11단계 — 자바 판, 사용자 요청 "룬을 인벤에 두고 바꿔 들지 않고 메이플 스킬처럼 올려 두고 키로"): 룬 SIZE 개를 올려 두는 칸.
 * <ul>
 * <li>플레이어에 저장 (아이템 그대로 — 돌파 단계도) · 죽어도 남음. 올리면 가방 (인벤토리) 에서 빠지고, 빼면 가방으로 (가방 → 핫바 순으로 빈 칸)</li>
 * <li>같은 룬 (룬 ID) 은 한 칸에만 (재사용 대기가 룬마다 하나라 두 칸이면 헷갈림)</li>
 * <li>클라이언트가 칸의 키를 누르면 그 룬을 씀 ({@link #cast} → RuneCast.castRune — 재사용 대기 · 돌파 단계 · 침묵 · 탈것은 룬을 들고 쓸 때와 같음,
 * 손에 든 무기는 그대로)</li>
 * <li>칸이 바뀌면 클라이언트에 보냄 (화면 오른쪽 아래 스킬 칸 · 스킬 칸 창 — SkillBarNet). 룬 재사용 대기도 보냄 (칸의 덮개 · 남은 초)</li>
 * <li>돌파 (Breakthrough) 는 스킬 칸의 룬도 합침 (칸 번호 SLOT_BASE + i — 결과는 칸에 그대로), 갈기 (RuneSmith) 는 가방의 룬만</li>
 * </ul>
 */
public final class SkillBar {
    private SkillBar() {}

    /** 칸 수 — 2026-12-26 8 → 6 (사용자 "룬 사용 착용 갯수를 8개에서 6개로 줄여") */
    public static final int SIZE = 6;
    /**
     * 저장하는 칸 수 (예전 8칸 그대로) — SIZE 를 넘는 칸 (예전 7 · 8번) 에 남은 룬은 쓰지 않고, 접속할 때 · 그 뒤 10초마다 가방 (가득이면 창고) 으로 돌려줌
     * ({@link #returnExtra}). 돌려주기 전까지는 저장에 남아 사라지지 않음
     */
    public static final int STORE = 8;
    /** 돌파 (Breakthrough.Held) 에서 스킬 칸을 나타내는 칸 번호의 시작 (가방 0 ~ 35 · 왼손 40 과 겹치지 않게) */
    public static final int SLOT_BASE = 100;

    /**
     * 저장하는 칸들 (늘 STORE 개 — 빈 칸은 EMPTY · 쓰는 칸은 앞의 SIZE 개). 2026-11-11 칸마다 따로 읽음 (orElse) — 지운 룬 (만상귀일 · 칠성 강림 · 천공의 눈) 처럼
     * 이제 없는 아이템이 한 칸에 있어도 그 칸만 비고 나머지 칸은 그대로.
     */
    public record Data(List<ItemStack> slots) {
        public static final Codec<Data> CODEC = ItemStack.OPTIONAL_CODEC.orElse(ItemStack.EMPTY).listOf().xmap(Data::of, Data::slots);

        /** STORE 칸으로 맞춤 (모자라면 빈 칸, 넘치면 버림) — 복사본 */
        static Data of(List<ItemStack> list) {
            List<ItemStack> out = new ArrayList<>(STORE);
            for (int i = 0; i < STORE; i++) {
                ItemStack s = i < list.size() ? list.get(i) : ItemStack.EMPTY;
                out.add(s == null || s.isEmpty() ? ItemStack.EMPTY : s.copy());
            }
            return new Data(Collections.unmodifiableList(out));
        }

        static Data empty() {
            return of(List.of());
        }
    }

    public static AttachmentType<Data> TYPE;

    /** RuneSystem.init */
    static void init() {
        TYPE = AttachmentRegistry.create(Mmorpg.id("skill_bar"), builder -> builder
                .persistent(Data.CODEC)
                .copyOnDeath()
                .initializer(Data::empty));
        SkillBarNet.register();
        mmorpg.fabric.job.JobSkills.init(); // 0.26.0 직업 스킬 칸 5 (Shift + 룬 칸 1 ~ 5 의 키)
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            returnExtra(handler.player);
            SkillBarNet.sendBar(handler.player);
        });
        // 2026-12-26 6칸: 예전 7 · 8번 칸의 룬을 가방이 차서 못 돌려줬으면 10초마다 다시
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 200 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (hasExtra(p)) returnExtra(p);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> SkillBarNet.sendBar(newPlayer));
    }

    private static Data data(ServerPlayer sp) {
        return sp.getAttachedOrCreate(TYPE);
    }

    /** 쓰는 칸들 (늘 SIZE 개 — 고치지 말 것) */
    public static List<ItemStack> slots(ServerPlayer sp) {
        return data(sp).slots().subList(0, SIZE);
    }

    /** 예전 7 · 8번 칸 (SIZE ~ STORE − 1) 에 룬이 남았는지 */
    public static boolean hasExtra(ServerPlayer sp) {
        List<ItemStack> all = data(sp).slots();
        for (int i = SIZE; i < all.size(); i++) if (!all.get(i).isEmpty()) return true;
        return false;
    }

    /**
     * 2026-12-26 룬 칸 8 → 6: 예전 7 · 8번 칸에 남은 룬을 가방 (9 ~ 35 → 핫바) 으로, 가방이 가득이면 창고의 빈 칸으로 돌려줌. 둘 다 가득이면 칸에 남겨 두고
     * 한 번 알림 (10초마다 다시 — init). 돌려준 수
     */
    public static int returnExtra(ServerPlayer sp) {
        if (sp == null || sp.isRemoved()) return 0;
        List<ItemStack> list = new ArrayList<>(data(sp).slots());
        int back = 0;
        int left = 0;
        for (int i = SIZE; i < list.size(); i++) {
            ItemStack s = list.get(i);
            if (s.isEmpty()) continue;
            if (addToBag(sp, s.copy()) || addToStorage(sp, s.copy())) {
                list.set(i, ItemStack.EMPTY);
                back++;
            } else {
                left++;
            }
        }
        if (back > 0) {
            sp.setAttached(TYPE, Data.of(list));
            Notify.notify(sp, "§d룬 칸이 6칸으로 줄었습니다 §7— 예전 7 · 8번 칸의 룬 " + back + "개를 가방 · 창고로 돌려줬습니다", 80);
        }
        if (left > 0 && back == 0 && EXTRA_TOLD.add(sp.getUUID())) {
            Notify.notify(sp, "§c가방 · 창고가 가득 차 예전 7 · 8번 칸의 룬 " + left + "개를 아직 못 돌려줬습니다 §7(빈 칸이 생기면 돌려줌)", 100);
        }
        if (left == 0) EXTRA_TOLD.remove(sp.getUUID());
        return back;
    }

    /** 가방이 가득이라 못 돌려준다고 알린 사람 (같은 알림을 10초마다 되풀이하지 않게 — 서버를 다시 켜면 한 번 더) */
    static final java.util.Set<java.util.UUID> EXTRA_TOLD = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 창고 (열린 쪽) 의 첫 빈 칸에 넣음. 넣었으면 true */
    static boolean addToStorage(ServerPlayer sp, ItemStack stack) {
        mmorpg.fabric.storage.StorageData d = mmorpg.fabric.storage.StorageData.of(sp);
        if (d == null) return false;
        for (int p = 0; p < d.unlocked(); p++) {
            net.minecraft.core.NonNullList<ItemStack> page = d.page(p);
            for (int i = 0; i < page.size(); i++) {
                if (!page.get(i).isEmpty()) continue;
                page.set(i, stack);
                return true;
            }
        }
        return false;
    }

    /** 칸 i 의 아이템 (빈 칸 · 없는 칸 (SIZE 밖) 이면 EMPTY — 고치지 말 것) */
    public static ItemStack get(ServerPlayer sp, int i) {
        return i < 0 || i >= SIZE ? ItemStack.EMPTY : data(sp).slots().get(i);
    }

    /** 칸 i 에 놓음 (복사본) + 클라이언트에 보냄 */
    public static void set(ServerPlayer sp, int i, ItemStack stack) {
        if (i < 0 || i >= SIZE) return;
        List<ItemStack> list = new ArrayList<>(data(sp).slots());
        list.set(i, stack == null ? ItemStack.EMPTY : stack);
        sp.setAttached(TYPE, Data.of(list));
        SkillBarNet.sendBar(sp);
    }

    /** 이 룬 (ID) 이 올라간 칸 (없으면 -1) */
    public static int indexOf(ServerPlayer sp, String runeId) {
        List<ItemStack> list = slots(sp);
        for (int i = 0; i < list.size(); i++) {
            Runes.Rune r = RuneItems.runeOf(list.get(i));
            if (r != null && r.id().equals(runeId)) return i;
        }
        return -1;
    }

    /** 돌파의 칸 번호가 스킬 칸인지 (SLOT_BASE ~ SLOT_BASE + SIZE - 1) */
    public static boolean isBarSlot(int heldSlot) {
        return heldSlot >= SLOT_BASE && heldSlot < SLOT_BASE + SIZE;
    }

    /** 가방 칸 번호가 올바른지 (핫바 + 가방 0 ~ 35 · 왼손 40) */
    public static boolean invSlot(int i) {
        return (i >= 0 && i < Inventory.INVENTORY_SIZE) || i == Inventory.SLOT_OFFHAND;
    }

    // ------------------------------------------------------------ 올리기 · 빼기 · 옮기기

    /**
     * 가방 칸 inv 의 룬을 스킬 칸 slot 에 올림 — 그 칸에 룬이 있으면 그 룬은 가방 칸 inv 로 (서로 바꿈). 같은 룬이 다른 칸에 있으면 안 됨.
     * 실패 문구 (되면 null)
     */
    public static String equip(ServerPlayer sp, int inv, int slot) {
        if (slot < 0 || slot >= SIZE || !invSlot(inv)) return fail(sp, "§c잘못된 칸입니다");
        Inventory pinv = sp.getInventory();
        ItemStack it = pinv.getItem(inv);
        Runes.Rune r = RuneItems.runeOf(it);
        if (r == null) return fail(sp, "§c룬만 스킬 칸에 올릴 수 있습니다");
        int other = indexOf(sp, r.id());
        if (other >= 0 && other != slot) return fail(sp, "§c" + r.def().str("name") + " §7— 이미 " + (other + 1) + "번 스킬 칸에 있습니다");
        ItemStack old = get(sp, slot).copy();
        ItemStack one = it.copyWithCount(1);
        // 2026-12-23 룬 거래 제한: 다른 사람의 룬이면 거래 1회를 쓰고 내 것으로 (남은 거래가 없으면 못 올림 — RuneTrade)
        String trade = RuneTrade.claim(sp, one);
        if (trade != null) return fail(sp, trade);
        if (it.getCount() > 1) {
            // 룬은 한 칸에 하나지만 명령어로 겹쳤으면: 하나만 올리고 원래 칸의 룬은 다른 빈 칸으로
            if (!old.isEmpty() && !addToBag(sp, old)) return fail(sp, "§c가방에 빈 칸이 없습니다 §7(한 칸 비우고 다시)");
            it.shrink(1);
        } else {
            pinv.setItem(inv, old);
        }
        pinv.setChanged();
        set(sp, slot, one);
        return null;
    }

    /** 스킬 칸 slot 의 룬을 가방으로 (가방 → 핫바 순으로 빈 칸). 빈 칸이면 아무 일 없음. 실패 문구 (되면 null) */
    public static String unequip(ServerPlayer sp, int slot) {
        if (slot < 0 || slot >= SIZE) return fail(sp, "§c잘못된 칸입니다");
        ItemStack old = get(sp, slot);
        if (old.isEmpty()) return null;
        if (!addToBag(sp, old.copy())) return fail(sp, "§c가방에 빈 칸이 없습니다 §7(한 칸 비우고 다시)");
        set(sp, slot, ItemStack.EMPTY);
        return null;
    }

    /** 두 스킬 칸을 서로 바꿈 (한쪽이 비었으면 옮김). 실패 문구 (되면 null) */
    public static String move(ServerPlayer sp, int from, int to) {
        if (from < 0 || from >= SIZE || to < 0 || to >= SIZE) return fail(sp, "§c잘못된 칸입니다");
        if (from == to) return null;
        List<ItemStack> list = new ArrayList<>(data(sp).slots());
        Collections.swap(list, from, to);
        sp.setAttached(TYPE, Data.of(list));
        SkillBarNet.sendBar(sp);
        return null;
    }

    /** 첫 빈 스킬 칸 (없으면 -1) */
    public static int firstEmpty(ServerPlayer sp) {
        List<ItemStack> list = slots(sp);
        for (int i = 0; i < list.size(); i++) if (list.get(i).isEmpty()) return i;
        return -1;
    }

    /**
     * 든 룬을 우클릭 (RuneItem.use — 룬은 스킬 칸에서만 씀): 같은 룬이 칸에 있으면 그 칸과 바꿔 끼움 (돌파 단계가 다를 때 — 같으면 안내만),
     * 없으면 첫 빈 칸에 올림. 빈 칸이 없으면 안내. 실패 문구 (되면 null)
     */
    public static String equipHeld(ServerPlayer sp, InteractionHand hand) {
        int inv = hand == InteractionHand.MAIN_HAND ? sp.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
        ItemStack it = sp.getInventory().getItem(inv);
        Runes.Rune r = RuneItems.runeOf(it);
        if (r == null) return null;
        String name = r.gradeColor() + r.def().str("name") + Breakthrough.nameTag(Breakthrough.of(it));
        int same = indexOf(sp, r.id());
        int slot = same >= 0 ? same : firstEmpty(sp);
        if (same >= 0 && Breakthrough.of(get(sp, same)) == Breakthrough.of(it)) {
            return fail(sp, name + " §7— 이미 " + (same + 1) + "번 스킬 칸에 있습니다 §8(룬은 스킬 칸에서 키로 씀)");
        }
        if (slot < 0) return fail(sp, "§c빈 스킬 칸이 없습니다 §7(스킬 칸 창에서 바꾸기)");
        String err = equip(sp, inv, slot);
        if (err == null) Notify.notify(sp, name + " §7→ §b" + (slot + 1) + "번 스킬 칸" + (same >= 0 ? " §7(바꿔 끼움)" : ""), 40); // 소리 · 칸 반짝임은 클라이언트
        return err;
    }

    /** 가방의 빈 칸에 넣음 (가방 9 ~ 35 먼저, 그다음 핫바 — 룬을 다시 핫바에 두지 않게). 넣었으면 true */
    static boolean addToBag(ServerPlayer sp, ItemStack stack) {
        Inventory inv = sp.getInventory();
        for (int pass = 0; pass < 2; pass++) {
            int from = pass == 0 ? Inventory.SELECTION_SIZE : 0;
            int to = pass == 0 ? Inventory.INVENTORY_SIZE : Inventory.SELECTION_SIZE;
            for (int i = from; i < to; i++) {
                if (!inv.getItem(i).isEmpty()) continue;
                inv.setItem(i, stack);
                inv.setChanged();
                return true;
            }
        }
        return false;
    }

    private static String fail(ServerPlayer sp, String text) {
        Notify.notify(sp, text, 40);
        SkillBarNet.sendBar(sp); // 창이 먼저 바꿔 그렸으면 되돌림
        return text;
    }

    // ------------------------------------------------------------ 쓰기

    /** 스킬 칸 slot 의 룬을 씀 (키). 재사용 대기 중이면 소리 없이 알림만 (칸을 골라 쓴 것과 같음). 나갔으면 true */
    public static boolean cast(ServerPlayer sp, int slot) {
        if (slot < 0 || slot >= SIZE || sp.isRemoved() || sp.isSpectator() || sp.isDeadOrDying()) return false;
        ItemStack st = get(sp, slot);
        Runes.Rune r = RuneItems.runeOf(st);
        if (r == null) {
            Notify.notify(sp, "§7" + (slot + 1) + "번 스킬 칸이 비어 있습니다 §8(스킬 칸 창에서 룬을 올림)", 30);
            return false;
        }
        return RuneCast.castRune(sp, r, true, Breakthrough.of(st));
    }

    /** 클라이언트가 보낸 일 (cast · job · equip · unequip · move) */
    static void action(ServerPlayer sp, String action, int a, int b) {
        if (sp == null || sp.isRemoved()) return;
        switch (action) {
            case "cast" -> cast(sp, a);
            case "job" -> mmorpg.fabric.job.JobSkills.press(sp, a); // 0.26.0 직업 스킬 칸 (Shift + 키)
            case "equip" -> equip(sp, a, b);
            case "unequip" -> unequip(sp, a);
            case "move" -> move(sp, a, b);
            case "sync" -> SkillBarNet.sendBar(sp);
            default -> {
            }
        }
    }
}
