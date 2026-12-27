package mmorpg.fabric.leisure;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Economy;
import mmorpg.core.Leisure;
import mmorpg.fabric.Notify;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.quest.QuestFx;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-27 도감 보상 (카드: 칭호 · 꾸미기 + 작은 영구 스탯 + 골드 · 재료): 분류마다 모은 수 (Leisure.milestones) · 섬 물고기 여섯 (골드 + 실버) — 도감 창에서 받기
 * (모두 받기). 영구 스탯은 받은 보상에서 셈 (LeisureStats — 스탯 트리 합에 더함, 캐릭터 모두). 새로 찾으면 받을 수 있는 보상을 알림.
 */
public final class LeisureDex {
    private LeisureDex() {}

    public static final String ISLAND = "island:";

    /** 새 항목 뒤: 받을 수 있는 보상 알림 */
    static void afterRecord(ServerPlayer sp, String id, boolean fresh) {
        if (!fresh) return;
        LeisureData d = LeisureData.of(sp);
        int n = claimable(sp).size();
        Leisure.Fish f = Leisure.fishById(id);
        if (f != null && !f.legend() && Leisure.islandDone(f.region(), d.found.keySet()) && !d.claimed.contains(ISLAND + f.region())) {
            Leisure.Region r = Leisure.region(f.region());
            Notify.title(sp, "§b" + (r == null ? "" : r.name()) + " 물고기 도감 완성!", "§7Shift + F → 도감에서 보상 받기", 5, 50, 15);
            SkillFx.playFor(sp, "ui.toast.challenge_complete", 1.2, 0.7);
        } else if (n > 0) {
            SkillFx.playFor(sp, "block.note_block.chime", 1.5, 0.7);
        }
        if (n > 0) Notify.say(sp, "§e[도감] §f받을 수 있는 보상 §e" + n + "개 §7— §fShift + F → 도감 §7(또는 §f/도감§7)");
    }

    /** 받을 수 있는 보상 열쇠 (분류 보상 · 섬) */
    public static List<String> claimable(ServerPlayer sp) {
        LeisureData d = LeisureData.of(sp);
        List<String> out = new ArrayList<>();
        for (Leisure.Milestone m : Leisure.claimable(d.found.keySet(), d.claimed)) out.add(m.key());
        for (Leisure.Region r : Leisure.regions()) {
            if (!d.claimed.contains(ISLAND + r.id()) && Leisure.islandDone(r.id(), d.found.keySet())) out.add(ISLAND + r.id());
        }
        return out;
    }

    /** 보상 받기 — 받았으면 null, 아니면 까닭 */
    public static String claim(ServerPlayer sp, String key) {
        LeisureData d = LeisureData.of(sp);
        if (d.claimed.contains(key)) return "§7이미 받은 보상입니다";
        if (!claimable(sp).contains(key)) return "§7아직 받을 수 없는 보상입니다";
        List<String> got = new ArrayList<>();
        if (key.startsWith(ISLAND)) {
            String region = key.substring(ISLAND.length());
            int gold = Leisure.islandGold();
            long silver = Leisure.islandSilver(region);
            if (gold > 0) Wallet.give(sp, Economy.Kind.GOLD, gold);
            if (silver > 0) Wallet.give(sp, Economy.Kind.SILVER, silver);
            got.add("§6골드 " + gold);
            got.add("§f실버 " + silver);
        } else {
            Leisure.Milestone m = null;
            for (Leisure.Milestone x : Leisure.milestones()) if (x.key().equals(key)) m = x;
            if (m == null) return "§c없는 보상입니다";
            if (m.title() != null && mmorpg.fabric.cosmetic.Cosmetics.give(sp, m.title())) got.add("§e칭호 " + cosName(m.title()));
            if (m.aura() != null && mmorpg.fabric.cosmetic.Cosmetics.give(sp, m.aura())) got.add("§d오라 " + cosName(m.aura()));
            for (var e : m.stats().entrySet()) got.add("§a영구 " + Leisure.statText(e.getKey(), e.getValue()));
            if (m.gold() > 0) {
                Wallet.give(sp, Economy.Kind.GOLD, m.gold());
                got.add("§6골드 " + m.gold());
            }
            for (Object[] it : m.items()) {
                ItemStack st = mmorpg.fabric.quest.QuestRewards.materialStack(String.valueOf(it[0]), (Integer) it[1]);
                if (!st.isEmpty()) {
                    mmorpg.fabric.ui.Inv.give(sp, st);
                    got.add("§f" + st.getHoverName().getString() + " ×" + it[1]);
                }
            }
        }
        d.claimed.add(key);
        d.save(sp);
        LeisureStats.changed(sp);
        Notify.title(sp, "§6✦ 도감 보상", String.join(" §8· ", got), 5, 50, 15);
        Notify.say(sp, "§6[도감] §f보상: " + String.join(" §8· ", got));
        SkillFx.playFor(sp, "entity.player.levelup", 1.3, 0.8);
        QuestFx.sparkle(sp, "minecraft:totem_particle");
        return null;
    }

    /** 받을 수 있는 보상 모두 (받은 수) */
    public static int claimAll(ServerPlayer sp) {
        int n = 0;
        for (String k : claimable(sp)) if (claim(sp, k) == null) n++;
        return n;
    }

    static String cosName(String id) {
        var d = mmorpg.fabric.cosmetic.CosmeticDefs.get(id);
        return d == null ? id : d.name();
    }

    /** 숙련 레벨이 오름 (큰 글자 · 소리 · 문이 열리면 한 줄) */
    static void levelUp(ServerPlayer sp, String kind, int lv) {
        Notify.title(sp, "§b" + kind + " 숙련 Lv." + lv, kind.equals("낚시") ? "§7붙잡는 칸이 넓어지고 운이 오름" : "§7더 빨리 캐고 두 배로 얻을 때가 많아짐", 5, 40, 15);
        SkillFx.playFor(sp, "entity.player.levelup", 1.1, 0.7);
        if (kind.equals("낚시")) {
            if (lv == 5) Notify.say(sp, "§6[낚시] §f이제 §6영웅 §f물고기가 물기 시작합니다");
            if (lv == 12) Notify.say(sp, "§c[낚시] §f이제 §c초월 §f물고기가 물기 시작합니다");
            if (lv == 20) Notify.say(sp, "§e[낚시] §f폭포 밑 웅덩이에서 §6전설§f의 그림자가 보이기 시작합니다…");
        }
    }
}
