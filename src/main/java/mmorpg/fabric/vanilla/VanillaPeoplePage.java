package mmorpg.fabric.vanilla;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import mmorpg.fabric.CombatPowers;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.artifact.ArtifactSystem;
import mmorpg.fabric.social.Friends;
import mmorpg.fabric.social.Social;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * 2026-12-28 사람 창 (사용자 "사람한테 shift 우클릭해서 나오는 창도 UI 만들고" — 다른 플레이어를 Shift + 우클릭 · 친구 목록): 그림 많이 · 글 적게.
 * 왼쪽 초상 판 = 그 사람의 큰 머리 (rpg:vtile/head — 플레이어 머리 특수 모델 · 프로필 스킨) · 아래 Lv · 직업. 오른쪽 위 = 낀 장비 (갑옷 넷 · 무기 / 장신구 다섯 —
 * 마우스를 올리면 그 아이템 설명), 그 아래 스탯 그림 다섯 (체력 · 공격력 · 방어력 · 치명타 · 전투력 — 값은 아래 띠에). 아래 큰 단추 넷 (친구 · 파티 · 결투 · 거래).
 * 바탕 그림 tools/vanilla_gui.py menu_people.
 */
final class VanillaPeoplePage {
    private VanillaPeoplePage() {}

    /** 큰 머리 아이템 모델 (VanillaPack — 플레이어 머리 특수 모델, 칸 밖까지 크게) */
    static final String HEAD_MODEL = "vtile/head";
    static final int[] BTN_COL = {0, 2, 5, 7};

    static void render(VanillaMenu.MenuGui g, VanillaGui.Title t) {
        ServerPlayer sp = g.sp;
        g.set(0, 8, VanillaGui.blank("§c닫기", List.of()), VanillaMenu.MenuGui.left(g::close));
        ServerPlayer target = target(g);
        if (target == null) {
            VanillaMenu.title(t, "사람");
            t.text(VanillaGui.cellX(0) + 4, VanillaGui.rowLine(2), "나간 사람입니다", VanillaGui.DIM);
            return;
        }
        boolean self = target == sp;
        String name = Social.nameOf(target);
        mmorpg.core.Jobs.Job job = mmorpg.fabric.job.JobSystem.job(target);
        String jobName = job == null ? "직업 없음" : job.name();
        boolean friend = !self && Friends.isFriend(sp, target.getUUID());
        boolean party = mmorpg.fabric.party.Parties.inParty(target.getUUID());
        VanillaMenu.title(t, name + "  Lv." + target.experienceLevel + (friend ? "  ♥" : ""));
        // 초상 (가운데 칸 (2, 1) 의 큰 머리) · 이름판 (줄 4)
        List<String> who = new ArrayList<>();
        who.add("§eLv." + target.experienceLevel + " §f" + jobName);
        if (friend) who.add("§c♥ 친구");
        if (party) who.add("§7파티 중");
        g.set(2, 1, VanillaGui.named(head(target), "§f" + name, who), null);
        String plate = jobName;
        int pw = VanillaGui.width(VanillaGui.fit(plate, 3 * 18 + 2));
        t.text(VanillaGui.cellX(0) + Math.max(0, (3 * 18 + 2 - pw) / 2), VanillaGui.rowLine(4), VanillaGui.fit(plate, 3 * 18 + 2), VanillaGui.GOLD);
        // 장비: 줄 1 = 갑옷 넷 · 무기, 줄 2 = 장신구 다섯
        EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] armorName = {"투구", "갑옷", "바지", "신발"};
        for (int i = 0; i < 4; i++) {
            ItemStack a = target.getItemBySlot(armor[i]);
            g.set(1, 4 + i, a.isEmpty() ? VanillaGui.blank("§8" + armorName[i] + " 없음", List.of()) : a.copy(), null);
        }
        ItemStack w = mmorpg.fabric.gear.Equipment.weaponStack(target);
        g.set(1, 8, w == null || w.isEmpty() ? VanillaGui.blank("§8무기 없음", List.of()) : VanillaCosmetics.markEquipped(w.copy()), null);
        for (int i = 0; i < ArtifactSystem.SIZE && i < 5; i++) {
            ItemStack a = ArtifactSystem.get(target, i);
            g.set(2, 4 + i, a == null || a.isEmpty() ? VanillaGui.blank("§8" + mmorpg.core.Artifacts.slotName(i) + " 없음", List.of()) : a.copy(), null);
        }
        // 스탯 그림 (줄 3) · 값 (줄 4 띠)
        stats(g, t, target);
        // 큰 단추 넷 (줄 6 ~ 7 · 두 칸씩) · 이름 (줄 8)
        String[] label = {friend ? "끊기" : "친구", "파티", "결투", "거래"};
        String[] tip = {friend ? "§7친구 목록에서 뺌" : "§7받으면 친구 목록 · 접속 알림", "§7함께 사냥 · 보스 (경험치 · 보상 나눔)", "§7하늘 결투장에서 1 : 1",
                "§7아이템 · 실버를 주고받음"};
        for (int i = 0; i < 4; i++) {
            int k = i;
            boolean off = self;
            String[] full = {friend ? "친구 끊기" : "친구 신청", "파티 초대", "결투 신청", "거래 신청"};
            ItemStack b = VanillaGui.blank((off ? "§8" : i == 0 && friend ? "§c" : "§f") + full[i], List.of(tip[i], "", off ? "§8나 자신" : "§e눌러서"));
            for (int r = 6; r <= 7; r++) {
                for (int c = BTN_COL[i]; c <= BTN_COL[i] + 1; c++) {
                    g.set(r, c, b, VanillaMenu.MenuGui.left(() -> act(g, k, friend)));
                }
            }
            String lb = label[i];
            int lw = VanillaGui.width(lb);
            t.text(VanillaGui.cellX(BTN_COL[i]) + Math.max(0, (36 - lw) / 2), VanillaGui.cellY(8), lb, off ? VanillaGui.DIM : VanillaGui.CREAM);
        }
    }

    static ServerPlayer target(VanillaMenu.MenuGui g) {
        UUID id = g.peopleId;
        return id == null || g.sp.level().getServer() == null ? null : g.sp.level().getServer().getPlayerList().getPlayer(id);
    }

    /** 단추 (0 친구 · 1 파티 · 2 결투 · 3 거래) — 하고 창을 닫음 (요청은 채팅 · 알림으로) */
    static void act(VanillaMenu.MenuGui g, int i, boolean friend) {
        ServerPlayer sp = g.sp;
        ServerPlayer t = target(g);
        if (t == null) {
            Notify.notify(sp, "§7그 사람이 나갔습니다", 40);
            g.refresh();
            return;
        }
        if (t == sp) return;
        g.closeThen(p -> {
            switch (i) {
                case 0 -> {
                    if (friend) Friends.remove(p.level().getServer(), p, t.getUUID());
                    else Friends.request(p, t);
                }
                case 1 -> mmorpg.fabric.party.PartySystem.invite(p, t);
                case 2 -> mmorpg.fabric.duel.DuelSystem.requestTo(p, t);
                default -> mmorpg.fabric.social.Trades.request(p, t);
            }
        });
    }

    /** 스탯 그림 다섯 (줄 3) · 값 (줄 4 — 짧게) */
    static void stats(VanillaMenu.MenuGui g, VanillaGui.Title t, ServerPlayer target) {
        RpgData d = RpgData.of(target);
        CombatPowers.Sheet s;
        try {
            s = CombatPowers.of(target);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] people stats", e);
            return;
        }
        boolean magic = mmorpg.core.StatRoles.isMagicJob(mmorpg.fabric.job.JobSystem.job(target));
        double hp = target.getMaxHealth();
        double atk = s.spec().attack();
        double def = mmorpg.core.ArmorGear.enabled() ? mmorpg.fabric.gear.ArmorSystem.defense(target) : target.getArmorValue();
        int crit = (int) Math.round(s.spec().critChance() * 100);
        String hpT = mmorpg.fabric.UnitLevels.at(target, () -> mmorpg.core.Units.text(hp, String.valueOf(Math.round(hp))));
        String atkT = mmorpg.fabric.UnitLevels.at(target, () -> mmorpg.core.Units.text(atk, String.valueOf(Math.round(atk))));
        String[] icon = {"kind_hp", magic ? "kind_matk" : "kind_atk", "kind_def", "kind_crit", "sum"};
        String[] name = {"§c최대 체력 §f" + hpT, (magic ? "§b마력 공격력 §f" : "§6공격력 §f") + atkT, "§7방어력 §f" + Math.round(def),
                "§e치명타 §f" + crit + "% §8· 피해 ×" + mmorpg.core.Js.str(Math.round(s.spec().critMult() * 100) / 100.0), "§6전투력 §f" + VanillaGui.commas(s.cp())};
        List<String> statLine = List.of("§c힘 §f" + d.str() + "  §a민첩 §f" + d.dex() + "  §b마력 §f" + d.intel() + "  §6체력 §f" + d.vit());
        String[] value = {shortNum(hpT), shortNum(atkT), String.valueOf(Math.round(def)), crit + "%", VanillaGui.compact(s.cp())};
        int[] rgb = {0xF06E6E, magic ? 0x6EDCE6 : 0xFFD678, 0xC8CEDE, 0xFFE070, 0xFFD678};
        for (int i = 0; i < 5; i++) {
            g.set(3, 4 + i, VanillaGui.ui(icon[i], name[i], statLine), null);
            String v = VanillaGui.fit(value[i], 22);
            int vw = VanillaGui.width(v);
            t.text(VanillaGui.cellX(4 + i) + Math.max(0, (18 - vw) / 2), VanillaGui.rowLine(4), v, rgb[i]);
        }
    }

    /** 긴 숫자를 칸 너비로 (쉼표 · 단위가 붙은 글자는 앞 네 글자까지) */
    static String shortNum(String s) {
        String plain = s.replace(",", "");
        try {
            double v = Double.parseDouble(plain);
            return VanillaGui.compact(Math.round(v));
        } catch (NumberFormatException e) {
            return s.length() > 5 ? s.substring(0, 5) : s;
        }
    }

    /** 큰 머리 (플레이어 머리 + 프로필 — rpg:vtile/head) */
    static ItemStack head(ServerPlayer target) {
        return head(target, HEAD_MODEL);
    }

    static ItemStack head(ServerPlayer target, String model) {
        ItemStack st = new ItemStack(Items.PLAYER_HEAD);
        st.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(target.getGameProfile().name()));
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg(model));
        return st;
    }

    /** 시험 영상: 자리 옮김 없는 큰 머리 (rpg:vtile/head_raw) 를 칸 (8, 4) 에 — 모델 자리 맞추기 */
    static void probeRaw(VanillaMenu.MenuGui g) {
        ServerPlayer t = target(g);
        if (t != null) g.set(8, 4, head(t, "vtile/head_raw"), null);
    }
}
