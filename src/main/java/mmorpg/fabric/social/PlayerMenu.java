package mmorpg.fabric.social;

import mmorpg.fabric.CombatPowers;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.ui.DialogForm;
import mmorpg.fabric.ui.MenuForm;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-12-24 플레이어 창 (사용자 피드백 "쉬프트 우클릭으로 상대 플레이어 정보 보고 친추 및 pvp 신청 파티 신청 가능하게"): 다른 플레이어를 Shift + 우클릭하면
 * 그 사람의 레벨 · 직업 · 전투력과 단추 — 정보 자세히 · 친구 신청 (친구면 삭제) · 결투 신청 (하늘 결투장) · 파티 초대 · 거래 신청.
 * 싸우는 중이면 열지 않음 ({@link #blocked} — Shift + 우클릭 스킬 키와 겹치지 않게, 누른 것은 스킬로 나감). 연 틱에는 같은 누름의 아이템 사용 (스킬) 을 쓰지 않음.
 * 2026-12-24 (2) 사용자 "상대방에게 쉬프트 우클릭임 전투모드에서 말고 일반 모드에서 그리고 이것도 튜토리얼로": 일반 모드에서만 (F 로 바꾼 룬 모드에서는 스킬),
 * 연 적이 있으면 표 {@link #SEEN_TAG} (튜토리얼 「다른 사람과」 걸음 — quest.Guide).
 */
public final class PlayerMenu {
    private PlayerMenu() {}

    /** 플레이어 창을 연 적이 있음 (엔티티 표 — 저장됨, 튜토리얼) */
    public static final String SEEN_TAG = "rpg_people_seen";
    private static final Map<UUID, Long> OPENED = new ConcurrentHashMap<>();

    static void init() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || !(entity instanceof ServerPlayer target)) {
                return InteractionResult.PASS;
            }
            if (!sp.isShiftKeyDown() || target == sp || sp.isSpectator() || target.isSpectator()) return InteractionResult.PASS;
            // 일반 모드에서만 (룬 모드 = 전투 — Shift + 우클릭은 스킬 키)
            if (mmorpg.fabric.vanilla.VanillaInput.mode(sp) != mmorpg.fabric.vanilla.VanillaInput.Mode.NORMAL) return InteractionResult.PASS;
            if (blocked(sp, target)) {
                // 무기를 들었으면 같은 누름이 스킬로 나가므로 말없이
                if (!mmorpg.fabric.job.JobSystem.armed(sp)) Notify.notify(sp, "§7싸우는 동안에는 다른 사람 창이 열리지 않습니다", 40);
                return InteractionResult.PASS;
            }
            OPENED.put(sp.getUUID(), Tasks.now());
            open(sp, target);
            return InteractionResult.SUCCESS;
        });
    }

    /**
     * 2027-01-02 싸우는 동안은 열지 않음 (사용자 "플레이어 쉬프트 우클릭 누르면 나오는거 싸유는 동안 안나오게"): 내가 싸우는 중 ({@link mmorpg.fabric.Fighting} — 예전에는 5초 안에
     * 맞았을 때만이라 때리기만 하거나 보스 앞에서 겹쳐 선 파티원을 누르면 열렸음), 또는 싸우는 파티원을 누름 (회복 · 버프를 겨눈 것)
     */
    public static boolean blocked(ServerPlayer sp, ServerPlayer target) {
        return mmorpg.fabric.Fighting.now(sp) || mmorpg.fabric.party.Parties.same(sp, target) && mmorpg.fabric.Fighting.now(target);
    }

    /** 방금 (이 틱 · 앞 틱) 플레이어 창을 열었는지 — 같은 Shift + 우클릭의 스킬 키를 쓰지 않게 (SkillKeys.onUse) */
    public static boolean justOpened(ServerPlayer sp) {
        Long at = OPENED.get(sp.getUUID());
        return at != null && Tasks.now() - at <= 1;
    }

    /** 그 사람 창 */
    public static void open(ServerPlayer sp, ServerPlayer target) {
        sp.addTag(SEEN_TAG);
        // 2026-12-28 사람 창 (사용자 "사람한테 shift 우클릭해서 나오는 창도 UI 만들고" — 그림 창 VanillaPeoplePage: 초상 · 장비 · 스탯 · 큰 단추 넷)
        mmorpg.fabric.vanilla.VanillaMenu.openPeople(sp, target);
    }

    /** 예전 단추 목록 창 (쓰지 않음 — 사람 창으로 바뀜) */
    static void openList(ServerPlayer sp, ServerPlayer target) {
        String name = Social.nameOf(target);
        boolean friend = Friends.isFriend(sp, target.getUUID());
        mmorpg.core.Jobs.Job job = mmorpg.fabric.job.JobSystem.job(target);
        long cp = safeCp(target);
        String body = "§eLv." + target.experienceLevel + " §f" + (job == null ? "§7직업 없음" : job.name()) + "\n§7전투력 §6" + mmorpg.fabric.vanilla.VanillaGui.compact(cp)
                + (friend ? "\n§a♥ 친구" : "") + (mmorpg.fabric.party.Parties.inParty(target.getUUID()) ? " §7· 파티 중" : "");
        List<String> labels = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        labels.add("§f정보 자세히");
        acts.add(() -> info(sp, target));
        labels.add(friend ? "§4친구 삭제" : "§a♥ 친구 신청");
        acts.add(() -> {
            if (friend) Friends.remove(sp.level().getServer(), sp, target.getUUID());
            else Friends.request(sp, target);
        });
        labels.add("§c⚔ 결투 신청 §7(하늘 결투장)");
        acts.add(() -> mmorpg.fabric.duel.DuelSystem.requestTo(sp, target));
        labels.add("§b파티 초대");
        acts.add(() -> mmorpg.fabric.party.PartySystem.invite(sp, target));
        labels.add("§6거래 신청");
        acts.add(() -> Trades.request(sp, target));
        MenuForm form = new MenuForm("§f" + name, body);
        for (String l : labels) form.button(l);
        form.button("§7닫기", DialogForm.BYE);
        form.show(sp, sel -> {
            if (sel < 0 || sel >= acts.size()) return;
            ServerPlayer t = sp.level().getServer().getPlayerList().getPlayer(target.getUUID());
            if (t == null) {
                Notify.say(sp, "§7" + name + " 님이 나갔습니다.");
                return;
            }
            acts.get(sel).run();
        });
    }

    /** 정보 자세히 (레벨 · 직업 · 전투력 · 체력 · 공격력 · 방어 · 치명 · 스탯) */
    static void info(ServerPlayer sp, ServerPlayer t) {
        RpgData d = RpgData.of(t);
        StringBuilder b = new StringBuilder();
        mmorpg.core.Jobs.Job job = mmorpg.fabric.job.JobSystem.job(t);
        b.append("§eLv.").append(t.experienceLevel).append(" §f").append(job == null ? "§7직업 없음" : job.name()).append('\n');
        try {
            CombatPowers.Sheet s = CombatPowers.of(t);
            String hp = mmorpg.fabric.UnitLevels.at(t, () -> mmorpg.core.Units.text(t.getMaxHealth(), String.valueOf(Math.round(t.getMaxHealth()))));
            String atk = mmorpg.fabric.UnitLevels.at(t, () -> mmorpg.core.Units.text(s.spec().attack(), String.valueOf(Math.round(s.spec().attack()))));
            b.append("§7전투력 §6").append(mmorpg.fabric.vanilla.VanillaGui.compact(s.cp())).append('\n');
            b.append("§7최대 체력 §f").append(hp).append(" §8· §7공격력 §f").append(atk).append('\n');
            b.append("§7치명타 §f").append(Math.round(s.spec().critChance() * 100)).append("% §8· §7치명 피해 §f×")
                    .append(mmorpg.core.Js.str(Math.round(s.spec().critMult() * 100) / 100.0)).append('\n');
        } catch (RuntimeException e) {
            mmorpg.fabric.Mmorpg.LOG.warn("[mmorpg] player info", e);
        }
        if (mmorpg.core.ArmorGear.enabled()) {
            b.append("§7방어력 §f").append(Math.round(mmorpg.fabric.gear.ArmorSystem.defense(t))).append('\n');
        }
        b.append("§c힘 §f").append(d.str()).append(" §a민첩 §f").append(d.dex()).append(" §b마력 §f").append(d.intel()).append(" §6체력 §f").append(d.vit());
        new DialogForm("§f" + Social.nameOf(t), b.toString()).choice("§7돌아가기", DialogForm.NEXT).choice("§7닫기", DialogForm.BYE).show(sp, sel -> {
            ServerPlayer again = sp.level().getServer().getPlayerList().getPlayer(t.getUUID());
            if (sel == 0 && again != null) open(sp, again);
        });
    }

    private static long safeCp(ServerPlayer t) {
        try {
            return CombatPowers.of(t).cp();
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
