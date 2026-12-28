package mmorpg.fabric.rune;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import mmorpg.core.RuneTip;
import mmorpg.core.Runes;
import mmorpg.fabric.BedrockText;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * 룬 아이템 하나 (rpg:rune_&lt;계열&gt;_&lt;등급&gt;): 설명은 규칙 코어 RuneTip (0.16.1 — 총 피해 · 회복을 보는 사람의 지금 스탯으로 계산한 숫자,
 * 계수 줄 · 돌파 줄, 연출 · 용도 · 공식 줄 없음 — 대조 시험의 Runes.runeLore 는 애드온 그대로 둠). 숫자에 쓰는 스탯은 {@link #viewer} (클라이언트).
 * 룬은 스킬 칸 (11단계 — SkillBar) 에 올려 키로만 씀 (요구 스탯 없음 — RuneCast): 들고 우클릭하면 쓰지 않고 빈 스킬 칸에 올림
 * (같은 룬이 칸에 있으면 바꿔 끼움). 돌파 단계 (8단계 — Breakthrough) 는 이름 뒤 "[3돌]" · 설명 · 위력에.
 * 재사용 대기는 가방의 같은 룬 아이콘에도 쓸기로 보임 (아이템 재사용 대기).
 */
public final class RuneItem extends Item {
    private final Runes.Rune rune;
    /** 툴팁 숫자를 계산할 보는 사람 (클라이언트가 정함 — MmorpgClient: 받은 스탯 · 스탯 트리 · 최대 체력). null 이면 "위력×N" · 비율로 */
    public static volatile Supplier<RuneTip.Viewer> viewer = () -> null;

    /**
     * 2026-12-22 사용자 "룬 피해 총 피해 숫자로 정확히 몇": 모드 없는 클라이언트는 서버가 설명을 만들므로 (VanillaItems — Polymer) 클라이언트 쪽 viewer 가 없어
     * "위력×N" 으로 보였음 → 서버가 보내는 동안 받는 사람의 스탯으로 셈 (seenBy — 스탯이 바뀌면 RpgStats 가 가방을 다시 보냄)
     */
    private static final ThreadLocal<ServerPlayer> SENDING = new ThreadLocal<>();

    /** 받는 사람 sp 의 스탯으로 설명을 만들게 하고 make 를 부름 (sp 가 null 이면 그냥) */
    public static <T> T seenBy(ServerPlayer sp, Supplier<T> make) {
        if (sp == null) return make.get();
        ServerPlayer prev = SENDING.get();
        SENDING.set(sp);
        try {
            return make.get();
        } finally {
            if (prev == null) SENDING.remove();
            else SENDING.set(prev);
        }
    }

    /** 서버의 그 사람 스탯 (클라이언트 viewer 와 같은 식 — 룬 위력은 레벨 비례 · % = 직업의 공격력 / 마력 % + 룬 피해 %) */
    public static RuneTip.Viewer serverViewer(ServerPlayer sp) {
        mmorpg.fabric.StatSheet s = mmorpg.fabric.StatSheet.of(sp);
        boolean magicJob = mmorpg.core.StatRoles.isMagicJob(mmorpg.core.Jobs.job(s.job()));
        // 2026-12-28 직업 (피해량 % 의 룬 맞춤 값 — core SkillBase)
        // 0.51.9 룬 맞춤 값 = 이 사람의 예전 위력 ÷ 지금 바탕 (설명 % × 지금 공격력 = 한 타)
        return new RuneTip.Viewer(s.eff(), 1 + (s.tree(magicJob ? "matk" : "atk") + s.tree("rune")) / 100, sp.getMaxHealth(), s.job(), RuneCast.tipK(sp));
    }

    public RuneItem(Runes.Rune rune, Item.Properties properties) {
        super(properties);
        this.rune = rune;
    }

    public Runes.Rune rune() {
        return rune;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(BedrockText.toJava(rune.gradeColor() + rune.def().str("name") + Breakthrough.nameTag(Breakthrough.of(stack)) + "§r§7 · "
                + Runes.kindLabel(rune) + " (" + rune.gradeName() + ")")); // 2026-11-17 새 룬은 "룬 (희귀)" — 계열 이름 없음
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        // 돌파 단계의 설명 (총 피해 · 회복 숫자 = 보는 사람의 지금 스탯, 돌파 줄 · 초월 3 · 6돌 줄)
        RuneTip.Viewer v;
        try {
            ServerPlayer to = SENDING.get();
            v = to != null ? serverViewer(to) : viewer.get();
        } catch (RuntimeException e) {
            v = null;
        }
        // 2026-12-24 룬의 피해 · 회복 숫자 = 보는 사람 레벨의 단위 (core Units)
        RuneTip.Viewer vv = v;
        ServerPlayer who = SENDING.get();
        // 2026-12-28 새 형식 · 펼침 (Shift + 우클릭 — mmorpg.fabric.ui.TipToggle)
        boolean open = mmorpg.fabric.ui.TipToggle.open(who);
        List<String> lines = who != null ? mmorpg.fabric.UnitLevels.at(who, () -> RuneTip.lines(rune, Breakthrough.of(stack), vv, open))
                : RuneTip.lines(rune, Breakthrough.of(stack), vv, false);
        for (String line : lines) tooltip.accept(Component.literal(BedrockText.toJava(line)));
        for (String line : RuneTrade.tipLines(stack)) tooltip.accept(Component.literal(BedrockText.toJava(line))); // 2026-12-23 남은 거래
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) SkillBar.equipHeld(sp, hand); // 쓰지 않고 스킬 칸에 올림
        return InteractionResult.CONSUME;
    }
}
