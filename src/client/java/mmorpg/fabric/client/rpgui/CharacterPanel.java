package mmorpg.fabric.client.rpgui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import mmorpg.core.Economy;
import mmorpg.core.Hp;
import mmorpg.core.Js;
import mmorpg.core.Stats;
import mmorpg.core.Weapon;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.StatSheet;
import mmorpg.fabric.client.ClientRpgState;
import mmorpg.fabric.client.ClientWallet;
import mmorpg.fabric.client.MmorpgClient;
import mmorpg.fabric.client.StatScreen;
import mmorpg.fabric.client.mixin.AbstractContainerScreenAccessor;
import mmorpg.fabric.client.mixin.AbstractRecipeBookScreenAccessor;
import mmorpg.fabric.economy.EconomyItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * 0.23.0 캐릭터 정보 패널 (인벤토리 창 왼쪽 — 사용자가 고른 것): 이름 · 레벨 · 경험치 막대, 체력 (막대), 힘 · 민첩 · 마력 · 체력, 기준 무기의 피해 ·
 * 치명타 (스탯 창과 같은 식), 방어, 골드 · 실버, "스탯" 단추 (남은 포인트가 있으면 +N) · 0.43.0 그림 단추 둘 (반지 = 장신구 창 · 유물 = 아티팩트 판 —
 * 0.37.0 "아티팩트" 단추 자리를 나눔). 스탯 줄에 마우스를 올리면 스탯 창과 같은 풀이.
 * 조합법 책이 열리면 (창 왼쪽을 책이 씀) · 화면이 좁으면 숨김. 패널을 누르면 아래로 새지 않음 (든 아이템이 버려지지 않게).
 */
public final class CharacterPanel extends AbstractWidget {
    public static final int W = 100;
    public static final int H = 166;
    static final int GAP = 2;
    /** 스탯 줄 (위에서) · 줄 높이 */
    static final int STAT_Y = 43;
    static final int STAT_H = 13;
    /** 단추 (위에서 · 높이) — 0.37.0 둘로 나눔: 왼쪽 스탯 창 · 오른쪽 아티팩트 창 (너비 BTN_W · 사이 BTN_GAP) */
    static final int BTN_Y = 146;
    static final int BTN_H = 15;
    static final int BTN_W = 40;
    static final int BTN_GAP = 4;
    /** 0.43.0 둘째 단추 자리 (BTN_W) 를 그림 단추 둘로 (장신구 · 아티팩트 — 사이 2) */
    static final int ICON_BTN_W = (BTN_W - 2) / 2;
    static final int ICON = 10;
    private static ItemStack accessoryIcon;
    private static ItemStack relicIcon;
    private static final ItemStack GOLD = new ItemStack(EconomyItems.GOLD_COIN);
    private static final ItemStack SILVER = new ItemStack(EconomyItems.SILVER_COIN);

    private final InventoryScreen screen;
    private boolean pressed;

    CharacterPanel(InventoryScreen screen) {
        super(0, 0, W, H, Component.literal("캐릭터 정보"));
        this.screen = screen;
        place();
    }

    /** 창 왼쪽에 (조합법 책을 열고 닫으면 창이 움직이므로 그릴 때마다) */
    private void place() {
        AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
        setX(a.mmorpg$leftPos() - W - GAP);
        setY(a.mmorpg$topPos());
    }

    /** 보이는지: 조합법 책이 닫혀 있고 창 왼쪽에 자리가 있을 때 */
    public boolean shown() {
        place();
        if (getX() < 2) return false;
        var book = ((AbstractRecipeBookScreenAccessor) screen).mmorpg$recipeBook();
        return book == null || !book.isVisible();
    }

    /** 시험용: 스탯 창 단추 가운데 (화면 좌표) */
    public int[] buttonCenter() {
        place();
        return new int[] {getX() + 8 + BTN_W / 2, getY() + BTN_Y + BTN_H / 2};
    }

    /** 아티팩트 판 단추가 있는지 (규칙에 아티팩트가 있을 때 — 없으면 장신구 단추가 자리를 다 씀) */
    private static boolean relicButton() {
        return mmorpg.core.Relics.enabled();
    }

    private int accX() {
        return getX() + 8 + BTN_W + BTN_GAP;
    }

    private int accW() {
        return relicButton() ? ICON_BTN_W : BTN_W;
    }

    private int relicX() {
        return accX() + ICON_BTN_W + 2;
    }

    /** 시험용: 장신구 창 단추 가운데 (화면 좌표 — 0.37.0 아티팩트 단추 자리의 왼쪽 반) */
    public int[] artifactButtonCenter() {
        place();
        return new int[] {accX() + accW() / 2, getY() + BTN_Y + BTN_H / 2};
    }

    /** 시험용: 0.43.0 아티팩트 판 단추 가운데 (화면 좌표) */
    public int[] relicButtonCenter() {
        place();
        return new int[] {relicX() + ICON_BTN_W / 2, getY() + BTN_Y + BTN_H / 2};
    }

    /** 시험용: 스탯 줄 i 의 가운데 */
    public int[] statCenter(int i) {
        place();
        return new int[] {getX() + W / 2, getY() + STAT_Y + i * STAT_H + STAT_H / 2};
    }

    private boolean inButton(double mx, double my) {
        return mx >= getX() + 8 && mx < getX() + 8 + BTN_W && my >= getY() + BTN_Y && my < getY() + BTN_Y + BTN_H;
    }

    private boolean inArtifactButton(double mx, double my) {
        int x = accX();
        return mx >= x && mx < x + accW() && my >= getY() + BTN_Y && my < getY() + BTN_Y + BTN_H;
    }

    private boolean inRelicButton(double mx, double my) {
        if (!relicButton()) return false;
        int x = relicX();
        return mx >= x && mx < x + ICON_BTN_W && my >= getY() + BTN_Y && my < getY() + BTN_Y + BTN_H;
    }

    private static ItemStack accessoryIcon() {
        if (accessoryIcon == null) {
            net.minecraft.world.item.Item it = mmorpg.fabric.ui.Icon.itemById("rpg:artifact_ring_noble");
            accessoryIcon = it == null ? ItemStack.EMPTY : new ItemStack(it);
        }
        return accessoryIcon;
    }

    private static ItemStack relicIcon() {
        if (relicIcon == null) {
            net.minecraft.world.item.Item it = mmorpg.fabric.ui.Icon.itemById(mmorpg.core.Relics.id("draupnir", "hero"));
            relicIcon = it == null ? ItemStack.EMPTY : new ItemStack(it);
        }
        return relicIcon;
    }

    private int statAt(double mx, double my) {
        if (mx < getX() + 6 || mx >= getX() + W - 6) return -1;
        for (int i = 0; i < Stats.STAT_KEYS.size(); i++) {
            int y = getY() + STAT_Y + i * STAT_H;
            if (my >= y && my < y + STAT_H) return i;
        }
        return -1;
    }

    @Override
    public boolean isMouseOver(double mx, double my) {
        return visible && shown() && mx >= getX() && mx < getX() + W && my >= getY() && my < getY() + H;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!isMouseOver(event.x(), event.y())) return false;
        if (inButton(event.x(), event.y())) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            Minecraft.getInstance().gui.setScreen(new StatScreen());
        } else if (inArtifactButton(event.x(), event.y())) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            mmorpg.fabric.client.GearTabs.last = mmorpg.fabric.client.GearTabs.ACCESSORIES;
            Minecraft.getInstance().gui.setScreen(new mmorpg.fabric.client.ArtifactScreen());
        } else if (inRelicButton(event.x(), event.y())) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            mmorpg.fabric.client.GearTabs.last = mmorpg.fabric.client.GearTabs.RELICS;
            Minecraft.getInstance().gui.setScreen(new mmorpg.fabric.client.RelicScreen());
        }
        return true; // 패널 위를 누르면 창 밖 누르기 (든 아이템 버리기) 가 되지 않게
    }

    /** 1,234 · 12.3k · 1.2m (칸에 들어가게) */
    static String shortAmount(long v) {
        if (v < 10_000) return Economy.fmt(v);
        if (v < 1_000_000) return String.format(Locale.ROOT, "%.1fk", v / 1000.0).replace(".0k", "k");
        return String.format(Locale.ROOT, "%.1fm", v / 1_000_000.0).replace(".0m", "m");
    }

    private static String num(double v) {
        return Js.str(Js.round(v * 10) / 10.0);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !shown()) return;
        Font font = mc.font;
        StatSheet s = ClientRpgState.sheet();
        int x = getX();
        int y = getY();
        int right = x + W - 9;
        RpgUi.panel(g, x, y, W, H);

        // 이름 · 레벨 · 경험치
        int level = Math.max(ClientRpgState.lvmax(), p.experienceLevel);
        String lv = "Lv " + level;
        int lvW = font.width(lv);
        String name = p.getName().getString();
        int nameMax = W - 18 - lvW - 4;
        if (font.width(name) > nameMax) name = font.plainSubstrByWidth(name, nameMax - font.width("…")) + "…";
        g.text(font, name, x + 9, y + 7, 0xFFFFFFFF, true);
        g.text(font, lv, right - lvW, y + 7, RpgUi.GOLD_TEXT, true);
        RpgUi.bar(g, x + 9, y + 18, W - 18, 2, p.experienceProgress, 0x78DC5A);

        // 체력
        float hp = p.getHealth();
        float max = p.getMaxHealth();
        g.text(font, "체력", x + 9, y + 23, 0xFFFF7878, true);
        String hpText = Hp.hpNumber(p.isDeadOrDying(), hp) + " / " + mmorpg.core.Units.text(max, Js.str(Js.round(max * 10) / 10.0)); // 2026-12-23 보이는 단위
        g.text(font, hpText, right - font.width(hpText), y + 23, 0xFFFFFFFF, true);
        RpgUi.bar(g, x + 9, y + 33, W - 18, 2, max > 0 ? hp / max : 0, 0xDC3232);
        RpgUi.sep(g, x + 8, x + W - 8, y + 39);

        // 스탯 넷
        int hover = statAt(mx, my);
        for (int i = 0; i < Stats.STAT_KEYS.size(); i++) {
            String key = Stats.STAT_KEYS.get(i);
            int ry = y + STAT_Y + i * STAT_H;
            if (i == hover) g.fill(x + 6, ry, x + W - 6, ry + STAT_H, 0x26FFFFFF);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Mmorpg.id("stats/icon_" + key), x + 9, ry + 1, ICON, ICON);
            g.text(font, BedrockText.toJava(Stats.info(key).str("color") + Stats.info(key).str("name")), x + 22, ry + 2, 0xFFFFFFFF, true);
            String v = String.valueOf(s.stat(key));
            g.text(font, v, right - font.width(v), ry + 2, 0xFFFFFFFF, true);
        }
        RpgUi.sep(g, x + 8, x + W - 8, y + 97);

        // 기준 무기 피해 · 치명타 · 방어
        Weapon w = StatSheet.referenceWeapon(p.getMainHandItem(), p.getOffhandItem(), p.getInventory().getNonEquipmentItems(), s::usable);
        int enh = mmorpg.fabric.gear.WeaponEnhance.reference(p.getMainHandItem(), p.getInventory().getNonEquipmentItems(), w);
        double[] now = s.weaponNow(w, enh);
        String dmg = now == null ? "—" : now[3] > 0 ? mmorpg.core.Units.text(now[0], num(now[0])) : "0"; // 2026-12-23 보이는 단위
        int dmgColor = now == null ? 0xFF8A8A8A : now[3] > 0 ? 0xFFFFFFFF : 0xFFFF5555;
        row(g, font, "피해", dmg, x, y + 100, dmgColor);
        row(g, font, "치명타", now == null ? "—" : num(now[1] * 100) + "%", x, y + 110, now == null ? 0xFF8A8A8A : 0xFFFFFFFF);
        row(g, font, "방어", armorText(p), x, y + 120, 0xFFFFFFFF);
        RpgUi.sep(g, x + 8, x + W - 8, y + 130);

        // 골드 · 실버
        icon(g, GOLD, x + 9, y + 133);
        g.text(font, shortAmount(ClientWallet.total(Economy.Kind.GOLD)), x + 21, y + 134, 0xFFFFD25A, true);
        icon(g, SILVER, x + 52, y + 133);
        g.text(font, shortAmount(ClientWallet.total(Economy.Kind.SILVER)), x + 64, y + 134, 0xFFDCDCE6, true);

        // 스탯 창 단추 · 0.43.0 장신구 · 아티팩트 그림 단추 (0.37.0 아티팩트 단추 자리를 둘로)
        boolean overBtn = inButton(mx, my);
        RpgUi.button(g, x + 8, y + BTN_Y, BTN_W, BTN_H, overBtn, false);
        int pts = s.point();
        String key = MmorpgClient.statsKey == null ? "K" : MmorpgClient.statsKey.getTranslatedKeyMessage().getString();
        String label = "스탯" + (pts > 0 ? ((System.currentTimeMillis() / 500) % 2 == 0 ? " §e+" : " §6+") + pts : " §7[" + key + "]");
        fitCentered(g, font, label, x + 8 + BTN_W / 2, y + BTN_Y + 4, BTN_W - 4, RpgUi.GOLD_TEXT);
        boolean overArt = inArtifactButton(mx, my);
        boolean overRelic = inRelicButton(mx, my);
        int ax = accX();
        RpgUi.button(g, ax, y + BTN_Y, accW(), BTN_H, overArt, false);
        if (relicButton()) {
            buttonIcon(g, accessoryIcon(), ax, y + BTN_Y, accW());
            RpgUi.button(g, relicX(), y + BTN_Y, ICON_BTN_W, BTN_H, overRelic, false);
            buttonIcon(g, relicIcon(), relicX(), y + BTN_Y, ICON_BTN_W);
        } else {
            fitCentered(g, font, "§d장신구", ax + BTN_W / 2, y + BTN_Y + 4, BTN_W - 4, 0xFFFFFFFF);
        }

        // 풀이
        List<Component> tip = null;
        if (hover >= 0) {
            tip = new ArrayList<>();
            for (String l : s.tooltip(Stats.STAT_KEYS.get(hover))) tip.add(Component.literal(BedrockText.toJava(l)));
        } else if (overBtn) {
            tip = List.of(Component.literal("§6§l스탯 창 §7[" + key + "]"), Component.literal("§7스탯 찍기 · 스탯 트리 · 장터 · 창고 · 탈것 · 장식 · 뽑기"),
                    Component.literal(pts > 0 ? "§e남은 포인트 " + pts : "§8남은 포인트 없음"));
        } else if (overArt) {
            tip = new ArrayList<>();
            String akey = MmorpgClient.artifactKey == null ? "I" : MmorpgClient.artifactKey.getTranslatedKeyMessage().getString();
            tip.add(Component.literal("§d§l장신구 창 §7[" + akey + "]"));
            tip.add(Component.literal("§7반지 둘 · 목걸이 · 귀걸이 · 팔찌 (낀 칸 " + mmorpg.fabric.client.ClientArtifacts.worn() + "/5)"));
            for (int i = 0; i < 5; i++) {
                mmorpg.core.Artifacts.Art a = mmorpg.fabric.client.ClientArtifacts.art(i);
                int en = mmorpg.fabric.gear.WeaponEnhance.of(mmorpg.fabric.client.ClientArtifacts.get(i));
                if (a != null) tip.add(Component.literal(BedrockText.toJava("§7" + mmorpg.core.Artifacts.slotName(i) + ": " + (en > 0 ? a.gradeColor() + "+" + en + " " + a.name() : a.coloredName()))));
            }
            String all = mmorpg.core.StatTree.bonusText(mmorpg.fabric.client.ClientArtifacts.totals());
            if (!all.isEmpty()) tip.add(Component.literal("§a" + all));
            tip.add(Component.literal("§8대장장이에게서 제작 · 들고 우클릭해도 낌"));
        } else if (overRelic) {
            tip = new ArrayList<>();
            String akey = MmorpgClient.artifactKey == null ? "I" : MmorpgClient.artifactKey.getTranslatedKeyMessage().getString();
            mmorpg.core.Relics.Board b = mmorpg.fabric.client.ClientRelics.board();
            tip.add(Component.literal("§6§l아티팩트 판 §7[" + akey + "]"));
            tip.add(Component.literal("§7꽂은 칸 " + b.filled() + "/" + mmorpg.fabric.client.ClientRelics.SIZE + " · 패시브 " + b.active()));
            for (String k : mmorpg.core.Relics.types()) {
                int t = b.tier(k);
                if (t > 0) tip.add(Component.literal(BedrockText.toJava("§e「" + mmorpg.core.Relics.type(k).passive().name() + "」 §6" + t + "단계 §7" + mmorpg.core.Relics.type(k).name())));
            }
            String all = mmorpg.core.StatTree.bonusText(b.totals());
            if (!all.isEmpty()) tip.add(Component.literal("§a" + all));
            tip.add(Component.literal("§8같은 계열 이웃 " + mmorpg.core.Relics.tiersText() + " = 패시브 1 · 2 · 3단계"));
            tip.add(Component.literal("§8보스 · 몬스터에게서 얻음 · 들고 우클릭해도 꽂힘"));
        } else if (my >= y + 98 && my < y + 130 && mx >= x && mx < x + W) {
            tip = new ArrayList<>();
            tip.add(Component.literal("§6기준 무기 " + (w == null ? "§7없음" : "§f" + BedrockText.toJava(w.name()))));
            if (now != null) {
                tip.add(Component.literal("§7피해 §f" + mmorpg.core.Units.text(now[0], num(now[0])) + (enh > 0 ? " §6(+" + enh + " 강화)" : "")));
                tip.add(Component.literal("§7치명타 §f" + num(now[1] * 100) + "% §7· 배율 §f×" + num(now[2])));
                if (now[3] <= 0) tip.add(Component.literal("§c요구 조건이 모자라 지금은 피해 0"));
            } else {
                tip.add(Component.literal("§7RPG 무기를 가지고 있으면 실제 피해가 나옵니다"));
            }
            if (mmorpg.core.ArmorGear.enabled()) {
                double d = mmorpg.fabric.gear.ArmorData.defenseOf(p);
                tip.add(Component.literal("§7방어력 §f" + Math.round(d) + " §7· 받는 피해 §f−" + num(mmorpg.core.ArmorGear.reduction(d) * 100) + "% §8(갑옷)"));
            } else {
                tip.add(Component.literal("§7방어 §f" + p.getArmorValue() + " §8(갑옷)"));
            }
        } else if (my >= y + 131 && my < y + 145 && mx >= x && mx < x + W) {
            tip = List.of(Component.literal(BedrockText.toJava(Economy.amount(Economy.Kind.GOLD, ClientWallet.total(Economy.Kind.GOLD)))),
                    Component.literal(BedrockText.toJava(Economy.amount(Economy.Kind.SILVER, ClientWallet.total(Economy.Kind.SILVER)))),
                    Component.literal("§8골드 = 장터 · 장식 · 창고, 실버 = 상점 · NPC"));
        }
        if (tip != null) g.setComponentTooltipForNextFrame(font, tip, mx, my);
    }

    /** 단추 글자를 가운데 cx 에 (넓으면 가로로 줄여 maxW 안에 — 남은 포인트가 세 자리여도 단추 밖으로 넘치지 않게) */
    private static void fitCentered(GuiGraphicsExtractor g, Font font, String s, int cx, int y, int maxW, int color) {
        int w = font.width(s);
        if (w <= maxW) {
            g.text(font, s, cx - w / 2, y, color, true);
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(cx - maxW / 2F, y);
        g.pose().scale(maxW / (float) w, 1F);
        g.text(font, s, 0, 0, color, true);
        g.pose().popMatrix();
    }

    private static void row(GuiGraphicsExtractor g, Font font, String label, String value, int x, int y, int valueColor) {
        g.text(font, label, x + 9, y, 0xFFB8B8C8, true);
        g.text(font, value, x + W - 9 - font.width(value), y, valueColor, true);
    }

    /** 단추 가운데 아이템 그림 (12 × 12 — 16 의 3/4) */
    private static void buttonIcon(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int w) {
        if (stack.isEmpty()) return;
        g.pose().pushMatrix();
        g.pose().translate(x + (w - 12) / 2F, y + (BTN_H - 12) / 2F);
        g.pose().scale(0.75F, 0.75F);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    /** 동전 그림 (아이템 10 × 10 — 16 의 5/8) */
    private static void icon(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(ICON / 16F, ICON / 16F);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    /** 2026-12-04 방어 줄: RPG 방어력 (갑옷 개편 — 바닐라 방어 점수는 0) */
    private static String armorText(net.minecraft.world.entity.player.Player p) {
        if (!mmorpg.core.ArmorGear.enabled()) return String.valueOf(p.getArmorValue());
        return String.valueOf(Math.round(mmorpg.fabric.gear.ArmorData.defenseOf(p)));
    }
}
