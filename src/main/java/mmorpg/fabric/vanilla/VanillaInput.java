package mmorpg.fabric.vanilla;

import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.rune.SkillBar;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundCooldownPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 3단계: 모드 없는 클라이언트의 스킬 입력 (사용자 2026-11-07 "F 한번 누르면 룬 스킬이고 …"). 바닐라 클라이언트가 서버에 알려 주는 키는 핫바 칸 번호 ·
 * F (왼손 바꾸기) · Q · 움직임 · 클릭뿐이라 그것으로 만듦. 2026-11-18 축복의 길 (사용자 "그냥 F 한번 누르면 1~8은 룬 스킬 그상태로 내가 우클릭 누르면 직업 스킬
 * 쓰면 나가게" · "그거는 다시 f누르면 돌아가게 해"): 직업 스킬 모드를 없앰 — 직업 · 공용 스킬은 스킬 키 여섯 (SkillKeys — 우클릭 · Shift + 우클릭 ·
 * Shift + 좌클릭 · Shift 두 번 · Q · Shift + Q, 룬 모드에서도 그대로).
 *
 * <ul>
 * <li>F (왼손 바꾸기 키 — 바닐라 바꾸기는 하지 않음): 일반 ↔ 룬 스킬. Shift + F = 메뉴 (VanillaMenu — 룬 모드면 나오고 엶).
 * 왼손 바꾸기는 메뉴 장비 쪽의 우클릭 · 가방 화면에서 아이템에 마우스를 올리고 F</li>
 * <li>스킬 모드 동안 든 칸은 9번 (들고 있던 무기를 9번 칸과 바꿔 둠 — 나올 때 되돌림): 숫자 키는 지금 든 칸을 다시 누르면 아무것도 보내지 않으므로,
 * 1 ~ 8 이 모두 "칸 바뀜" 을 보내도록 든 칸을 스킬 키가 아닌 9번에 둠. 칸 바뀜이 오면 그 칸의 스킬을 쓰고 든 칸을 9번으로 되돌림</li>
 * <li>룬 스킬: 숫자 1 ~ 6 = 룬 칸 1 ~ 6 ({@link SkillBar#cast} — 7 · 8 은 빈 칸)</li>
 * <li>룬 모드 동안 핫바 1 ~ 6 칸에는 룬 그림이 보임 (VanillaPackets 가 보내는 가방 내용을 바꿈 — 서버의 가방은 그대로) +
 * 재사용 대기는 바닐라 아이템 쿨타임 덮개 (룬 아이템 쿨타임 묶음)</li>
 * <li>일반으로 돌아가는 때: F 두 번째 · 가방을 누름 (누른 것은 하지 않음 — 진짜 칸이 다시 보임) · 상자 등 창이 열림 · 죽음 · 나감 · 생존 · 모험이 아님</li>
 * <li>직업 · 공용 스킬은 모드와 상관없이 스킬 키 (SkillKeys — 9번 칸에 옮긴 무기를 든 채 그대로)</li>
 * </ul>
 * 마우스 휠도 칸 바뀜을 보내므로 스킬 모드에서 휠을 굴리면 1번 · 8번 스킬이 나감 (서버가 키와 휠을 가를 수 없음 — 첫 접속 안내).
 */
public final class VanillaInput {
    private VanillaInput() {}

    /** 2026-11-18 직업 스킬 모드 (JOB) 는 없앰 — 스킬 키 여섯 (SkillKeys) */
    public enum Mode { NORMAL, RUNE }

    /** 스킬 모드에서 드는 칸 (9번) */
    static final int ANCHOR = 8;
    /** 핫바 칸 수 */
    static final int HOTBAR = 9;

    private static final class State {
        Mode mode = Mode.NORMAL;
        /** 들어올 때 든 칸 (9번과 바꿈) */
        int from = -1;
        /** 9번으로 옮긴 것 (돌려놓을 때 아직 9번에 있는지) */
        Item moved = Items.AIR;
        /** 2026-12-24 핫바 칸마다 보낸 남은 초 (0 = 숫자 없음) */
        final int[] sec = new int[HOTBAR];
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
    /** 첫 접속 안내를 본 사람 (엔티티 태그 — 저장됨) */
    private static final String GUIDE_TAG = "mmorpg.vanilla_guide";

    static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> guide(handler.player));
        mmorpg.fabric.RpgLeave.register((handler, server) -> exit(handler.player, false));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp) exit(sp, false);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            exit(oldPlayer, false);
            STATES.remove(newPlayer.getUUID());
        });
        ServerTickEvents.END_SERVER_TICK.register(VanillaInput::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
    }

    /** 지금 모드 (모드 클라이언트 · 없으면 NORMAL) */
    public static Mode mode(ServerPlayer sp) {
        State st = sp == null ? null : STATES.get(sp.getUUID());
        return st == null ? Mode.NORMAL : st.mode;
    }

    // ------------------------------------------------------------ 키

    /** F (왼손 바꾸기 패킷 — 서버 스레드): 모드 없는 클라이언트면 모드를 넘김. 바닐라 바꾸기를 막았으면 true */
    public static boolean onSwapKey(ServerPlayer sp) {
        if (GachaCinematic.input(sp)) return true; // 룬 뽑기 연출 중: F = 다음
        if (sp == null || !VanillaClients.isVanilla(sp)) return false;
        Mode m = mode(sp);
        if (sp.isShiftKeyDown() && !sp.isSpectator()) { // Shift + F: 메뉴 (사용자 2026-11-07 — 왼손 바꾸기는 메뉴 장비 쪽 · 가방 화면의 F)
            mmorpg.fabric.job.SkillKeys.shiftUsed(sp); // 이 웅크림은 Shift 두 번으로 세지 않음
            if (m != Mode.NORMAL) exit(sp, true);
            VanillaMenu.open(sp, VanillaMenu.Page.HOME);
            return true;
        }
        if (!RpgHealth.isRpgMode(sp)) { // 크리에이티브 · 관전: 스킬 모드 없음 (F 는 원래대로)
            if (m == Mode.NORMAL) return false;
            exit(sp, true);
            return true;
        }
        if (m == Mode.NORMAL) enter(sp);
        else exit(sp, true);
        return true;
    }

    /** 칸 바뀜 (숫자 키 · 휠 — 서버 스레드): 룬 모드면 그 칸의 룬 스킬을 쓰고 든 칸을 되돌림. 바닐라 처리를 막았으면 true */
    public static boolean onSlot(ServerPlayer sp, int slot) {
        State st = sp == null ? null : STATES.get(sp.getUUID());
        if (st == null || st.mode == Mode.NORMAL) return false;
        int held = sp.getInventory().getSelectedSlot();
        // 지금 든 칸 (되돌린 뒤 클라이언트가 맞춰 보내는 것 · 9번 키) · 없는 칸: 아무 일 없음
        if (slot == held || slot < 0 || slot >= HOTBAR) return true;
        sp.connection.send(new ClientboundSetHeldSlotPacket(held));
        sp.resetLastActionTime();
        if (slot < SkillBar.SIZE) SkillBar.cast(sp, slot);
        return true;
    }

    /** 가방 · 창 누름 (서버 스레드): 스킬 모드면 누른 것은 하지 않고 일반으로 (클라이언트가 본 핫바는 스킬 그림이었으므로) */
    public static boolean onInventoryClick(ServerPlayer sp) {
        if (mode(sp) == Mode.NORMAL) return false;
        exit(sp, true);
        return true;
    }

    /** 블록 · 엔티티 고르기 (가운데 클릭): 스킬 모드면 막음 (서버가 든 칸을 바꾸므로) */
    public static boolean onPick(ServerPlayer sp) {
        return mode(sp) != Mode.NORMAL;
    }

    // ------------------------------------------------------------ 모드

    private static void enter(ServerPlayer sp) {
        Inventory inv = sp.getInventory();
        State st = new State();
        st.mode = Mode.RUNE;
        int from = inv.getSelectedSlot();
        st.from = from;
        if (mmorpg.fabric.gear.Equipment.locked(sp)) {
            // 2026-12-23 장비 칸: 장착한 무기가 이미 9번 (ANCHOR) 칸 — 옮기지 않고 9번 칸만 듦 (나올 때도 9번 그대로)
            inv.setSelectedSlot(ANCHOR);
            st.from = -1;
            st.moved = inv.getItem(ANCHOR).getItem();
        } else if (from != ANCHOR && from >= 0 && from < HOTBAR) {
            ItemStack held = inv.getItem(from);
            ItemStack nine = inv.getItem(ANCHOR);
            inv.setItem(from, nine);
            inv.setItem(ANCHOR, held);
            inv.setSelectedSlot(ANCHOR);
            st.moved = held.getItem();
        } else {
            st.moved = inv.getItem(ANCHOR).getItem();
        }
        STATES.put(sp.getUUID(), st);
        sp.connection.send(new ClientboundSetHeldSlotPacket(inv.getSelectedSlot()));
        refresh(sp);
        slotCooldowns(sp);
        say(sp);
    }

    /** 일반 모드로 (9번에 옮긴 무기가 아직 있으면 원래 칸으로 되돌림) + 진짜 가방 내용을 다시 보냄 */
    public static void exit(ServerPlayer sp, boolean say) {
        if (sp == null) return;
        State st = STATES.remove(sp.getUUID());
        if (st == null || st.mode == Mode.NORMAL) return;
        Inventory inv = sp.getInventory();
        if (st.from >= 0 && st.from < HOTBAR && st.from != ANCHOR && inv.getItem(ANCHOR).is(st.moved)) {
            ItemStack a = inv.getItem(ANCHOR);
            ItemStack b = inv.getItem(st.from);
            inv.setItem(ANCHOR, b);
            inv.setItem(st.from, a);
            if (inv.getSelectedSlot() == ANCHOR) inv.setSelectedSlot(st.from);
        }
        if (sp.isRemoved() || sp.connection == null) return;
        sp.connection.send(new ClientboundSetHeldSlotPacket(inv.getSelectedSlot()));
        sp.inventoryMenu.sendAllDataToRemote();
        // 2026-12-24 창이 열려서 나왔으면 (NPC 대화창 · 상점) 그 창 내용을 다시 보냄 (사용자 "전투모드에서 npc 대화시 템창이 보임"): 위 가방 내용이
        // 클라이언트의 가방을 바꾸고, 열린 창의 아래 가방 · 핫바 줄은 그 가방을 비추므로 대화창의 빈 줄에 내 아이템이 보였음
        if (sp.containerMenu != sp.inventoryMenu) sp.containerMenu.sendAllDataToRemote();
        if (say) say(sp, Mode.NORMAL);
    }

    /** 스킬 그림 핫바를 다시 보냄 */
    static void refresh(ServerPlayer sp) {
        sendHotbar(sp);
    }

    /** 핫바 9칸을 클라이언트에 (스킬 모드면 1 ~ 6 칸은 룬 그림 · 7 · 8 은 빈 칸, 아니면 진짜) */
    static void sendHotbar(ServerPlayer sp) {
        if (sp == null || sp.connection == null || sp.isRemoved()) return;
        Inventory inv = sp.getInventory();
        for (int i = 0; i < HOTBAR; i++) {
            ItemStack fake = fake(sp, i);
            sp.connection.send(new ClientboundSetPlayerInventoryPacket(i, fake != null ? fake : inv.getItem(i).copy()));
        }
    }

    private static void say(ServerPlayer sp) {
        say(sp, mode(sp));
    }

    private static void say(ServerPlayer sp, Mode m) {
        switch (m) {
            case RUNE -> {
                Notify.notify(sp, "§b◆ 룬 스킬 §8| §f숫자 1 ~ " + SkillBar.SIZE + " §7룬 · §fF §7일반으로", 50);
                Notify.sound(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1.4F);
            }
            default -> {
                Notify.notify(sp, "§7일반 모드 §8| §fF §7룬 스킬로", 40);
                Notify.sound(sp, SoundEvents.UI_BUTTON_CLICK.value(), 0.4F, 0.8F);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (STATES.isEmpty()) return;
        for (Map.Entry<UUID, State> e : STATES.entrySet()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(e.getKey());
            if (sp == null) {
                STATES.remove(e.getKey());
                continue;
            }
            if (!RpgHealth.isRpgMode(sp) || sp.isSpectator()) exit(sp, true);
            else if (sp.containerMenu != sp.inventoryMenu) exit(sp, false); // 상자 · 상점 등 창이 열림 — 창은 진짜 칸을 보여 줌
            else if (e.getValue().mode == Mode.RUNE && server.getTickCount() % 4 == 0) secondsTick(sp, e.getValue());
        }
    }

    /** 2026-12-24 룬 모드: 남은 초가 바뀐 핫바 칸만 다시 보냄 */
    private static void secondsTick(ServerPlayer sp, State st) {
        int held = sp.getInventory().getSelectedSlot();
        for (int i = 0; i < SkillBar.SIZE && i < HOTBAR; i++) {
            if (i == held) continue;
            ItemStack r = SkillBar.get(sp, i);
            int sec = r.isEmpty() ? 0 : secondsShown(sp, r);
            if (sec == st.sec[i]) continue;
            ItemStack fake = fake(sp, i);
            if (fake != null) sp.connection.send(new ClientboundSetPlayerInventoryPacket(i, fake));
        }
    }

    // ------------------------------------------------------------ 핫바 그림 (VanillaPackets)

    /** 스킬 모드면 핫바 칸 i (0 ~ 7) 에 보일 것 (빈 칸 = EMPTY), 아니면 null (진짜 그대로) */
    static ItemStack fake(ServerPlayer sp, int i) {
        State st = sp == null ? null : STATES.get(sp.getUUID());
        if (st == null || st.mode == Mode.NORMAL || i < 0 || i >= HOTBAR) return null;
        if (i == sp.getInventory().getSelectedSlot()) return null;
        try {
            ItemStack out = i < SkillBar.SIZE ? SkillBar.get(sp, i).copy() : ItemStack.EMPTY;
            // 2026-12-28 칸마다 쿨타임 묶음 (slotGroup — 덮개: 쓰면 가득 차서 줄어듦, 엔더진주처럼)
            if (!out.isEmpty()) out.set(DataComponents.USE_COOLDOWN, new net.minecraft.world.item.component.UseCooldown(0.01F, java.util.Optional.of(slotGroup(i))));
            // 2026-12-24 남은 초 (사용자 "인벤창에서도 숫자랑 쿨타임 표시해주기" → 카드 "룬 모드 핫바 칸"): 재사용 대기 동안 칸 오른쪽 아래에 남은 초 (아이템 수 —
            // 2초부터, 덮개는 바닐라 쿨타임 그대로). 보여 주는 그림일 뿐 서버의 칸은 그대로
            int sec = out.isEmpty() ? 0 : secondsShown(sp, out);
            if (sec > 0) {
                out.set(DataComponents.MAX_STACK_SIZE, 99);
                out.setCount(sec);
            }
            st.sec[i] = sec;
            return out;
        } catch (RuntimeException ex) {
            Mmorpg.LOG.warn("[vanilla] skill hotbar {}", i, ex);
            return ItemStack.EMPTY;
        }
    }

    /** 룬 모드 핫바 칸에 보일 남은 초 (2 ~ 99 — 1초 아래 · 대기 없음 = 0: 아이템 수 1 은 숫자가 보이지 않음) */
    static int secondsShown(ServerPlayer sp, ItemStack rune) {
        mmorpg.core.Runes.Rune r = mmorpg.fabric.rune.RuneItems.runeOf(rune);
        if (r == null) return 0;
        long left = VanillaHud.cooldownLeft(sp, r.id());
        int sec = left <= 0 ? 0 : (int) Math.min(99, (left + 19) / 20);
        return sec >= 2 ? sec : 0;
    }

    /** 시험: 핫바 칸 i 에 지금 보낸 남은 초 (룬 모드가 아니면 0) */
    public static int shownSeconds(ServerPlayer sp, int i) {
        State st = sp == null ? null : STATES.get(sp.getUUID());
        return st == null || st.mode == Mode.NORMAL || i < 0 || i >= HOTBAR ? 0 : st.sec[i];
    }

    /** 직업 스킬 그림 이름 (리소스 팩 경로에 쓸 수 있게 — 소문자 · 영숫자 · _) */
    static String iconId(String skillId) {
        return skillId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
    }

    /** 직업 스킬의 바닐라 쿨타임 묶음 */
    static Identifier jobGroup(String skillId) {
        return Mmorpg.id("job/" + iconId(skillId));
    }

    /**
     * 재사용 대기 (SkillBarNet.cooldown — 룬 = 룬 ID, 직업 = "job:" + 스킬 id, 공용 = "common:" + 스킬 id): 모드 없는 클라이언트에는 바닐라 쿨타임 패킷
     * (핫바 · 메뉴의 스킬 그림 덮개).
     * 남은 틱부터 다시 그림 (줄어들면 덮개가 처음부터 짧게).
     */
    public static void cooldown(ServerPlayer sp, String name, int left) {
        if (sp == null || sp.isRemoved() || name == null || name.equals("*") || !VanillaClients.isVanilla(sp)) return;
        Identifier group = name.startsWith(JobSkills.CD_PREFIX) ? jobGroup(name.substring(JobSkills.CD_PREFIX.length()))
                : name.startsWith(mmorpg.fabric.job.CommonSkills.CD_PREFIX) ? commonGroup(name.substring(mmorpg.fabric.job.CommonSkills.CD_PREFIX.length()))
                : Identifier.tryParse(name);
        if (group != null) sp.connection.send(new ClientboundCooldownPacket(group, Math.max(0, left)));
        if (!name.startsWith(JobSkills.CD_PREFIX) && !name.startsWith(mmorpg.fabric.job.CommonSkills.CD_PREFIX)) {
            for (int i = 0; i < SkillBar.SIZE && i < HOTBAR; i++) {
                mmorpg.core.Runes.Rune r = mmorpg.fabric.rune.RuneItems.runeOf(SkillBar.get(sp, i));
                if (r != null && r.id().equals(name)) slotCooldown(sp, i, left);
            }
        }
    }

    /**
     * 2026-12-28 룬 모드 핫바 칸 i 의 쿨타임 묶음 (사용자 "엔더진주 던지면 템창에서 먼가 올라오고 그게 내려가야 작동하듯이" — 룬 아이템 id 묶음으로는
     * 핫바 덮개가 보이지 않았음 CI 52271012653): 칸마다 따로 — 룬을 쓰면 그 칸에 가득 차서 줄어듦
     */
    static Identifier slotGroup(int i) {
        return Mmorpg.id("runebar/" + i);
    }

    /** 칸 i 의 덮개를 left 틱으로 (보내는 때부터 가득 → 줄어듦 · 0 = 지움) */
    static void slotCooldown(ServerPlayer sp, int i, int left) {
        if (sp == null || sp.isRemoved() || sp.connection == null) return;
        sp.connection.send(new ClientboundCooldownPacket(slotGroup(i), Math.max(0, left)));
    }

    /** 칸마다 지금 남은 틱으로 (룬 모드에 들어갈 때 · 룬 칸이 바뀔 때) */
    static void slotCooldowns(ServerPlayer sp) {
        for (int i = 0; i < SkillBar.SIZE && i < HOTBAR; i++) {
            mmorpg.core.Runes.Rune r = mmorpg.fabric.rune.RuneItems.runeOf(SkillBar.get(sp, i));
            slotCooldown(sp, i, r == null ? 0 : (int) Math.max(0, mmorpg.fabric.rune.RuneCast.cooldownLeft(sp, r)));
        }
    }

    /** 2026-11-18 공용 스킬의 바닐라 쿨타임 묶음 (메뉴 스킬 쪽 그림의 덮개) */
    static Identifier commonGroup(String id) {
        return Mmorpg.id("common/" + iconId(id));
    }

    /** 스킬 칸이 바뀜 (SkillBarNet.sendBar) — 룬 스킬 모드면 핫바 그림을 다시 */
    public static void onBar(ServerPlayer sp) {
        if (mode(sp) != Mode.RUNE) return;
        refresh(sp);
        slotCooldowns(sp);
    }

    // ------------------------------------------------------------ 안내

    /** 모드 없는 클라이언트 접속: 처음이면 조작 안내 전부, 그 뒤로는 한 줄 */
    private static void guide(ServerPlayer sp) {
        if (sp == null || !VanillaClients.isVanilla(sp)) return;
        if (sp.entityTags().contains(GUIDE_TAG)) {
            sp.sendSystemMessage(Component.literal(Notify.PREFIX + "§7좌클릭 §f평타 §8· §7우 · ⇧우 · ⇧좌 · ⇧⇧ · Q · ⇧Q §f스킬 키 §8· §7F §f룬 모드 §8· §7Shift + F §f메뉴"));
            return;
        }
        sp.addTag(GUIDE_TAG);
        for (String line : new String[]{
                "§6━━━━━━━━ §f모드 없이 접속한 조작 §6━━━━━━━━",
                "§f좌클릭 §7: 평타 (활 · 완드도 좌클릭으로 쏨)",
                "§f우클릭 · Shift + 우클릭 · Shift + 좌클릭 · Shift 두 번 · Q · Shift + Q §7: 스킬 키 여섯 — 직업 스킬 다섯 + 공용 스킬 하나",
                "§7키마다 끼울 스킬은 §f메뉴 → 스킬 §7에서 바꿉니다 (처음: 우 1 · ⇧좌 2 · ⇧우 3 · Q 4 · ⇧Q 5 · ⇧⇧ 공용)",
                "§fF §7: §b룬 모드 §7(숫자 1 ~ " + SkillBar.SIZE + " = 룬) — 한 번 더 누르면 돌아옴, 룬 모드에서도 스킬 키는 그대로",
                "§7룬 모드 동안 핫바에 룬 그림이 보이고, 들고 있던 무기는 9번 칸에 있습니다",
                "§fShift + F §7: 메뉴 §7(스탯 · 스킬 세팅 · 장비 · 장터 · 뽑기 · 퀘스트 · 창고 · 탈것)",
                "§7왼손 바꾸기: 메뉴 장비 쪽에서 가방의 아이템 우클릭 · 가방 화면에서 아이템에 마우스를 올리고 F",
                "§7숫자 키가 멀면 §f옵션 → 조작 → 키 설정 §7의 §f핫바 칸 1 ~ " + SkillBar.SIZE + " §7을 다른 키로 바꿔 쓰세요 (예: R Z V B …)",
                "§c룬 모드에서 마우스 휠을 굴리면 1번 · 8번 룬이 나갑니다"}) {
            sp.sendSystemMessage(Component.literal(line));
        }
    }
}
