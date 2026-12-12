package mmorpg.fabric.gear;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.List;
import mmorpg.core.ArmorGear;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgNet;
import mmorpg.fabric.skill.SkillFx;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-12 큐브 자동분해 (사용자 "큐브 자동분해 기능도 추가할거임 인터페이스 하단에 큐브 자동분해 넣을거임 한번 누르면 일반등급이하 분해 한번 더 누르면 희귀 등급
 * 이하 분해 이런식으로 쭉쭉" · 고른 것: 평소 화면 아래 (핫바 옆) 표시 + 키 · 단계는 영웅 이하까지):
 * <ul>
 *   <li>사람마다 단계 하나 (플레이어 속성 {@link #PROP} — 저장 · 죽어도 그대로): 0 꺼짐 → 1 일반 이하 → 2 희귀 이하 → 3 고귀 이하 → 4 영웅 이하 → 꺼짐
 *       (core ArmorGear.autoSalvageNext — 가장 높은 단계는 규칙 ARMOR_GEAR.cube.autoSalvage, 초월은 어떤 단계에서도 가방으로).</li>
 *   <li>큐브를 열 때 ({@link GearCubes#open}) 그 단계 이하 등급의 갑옷은 가방 대신 골드로 (장비 분해와 같은 값 — core ArmorGear.salvageGold): 큐브에서 금화가
 *       튀어나와 빨려 들고 지갑으로.</li>
 *   <li>바꾸는 곳: 모드 클라이언트 = 화면 아래 표시 (지갑 위 — client CubeAutoHud) 의 키 (기본 F7 → {@link RpgNet.StatActionPayload} "{@value #ACTION}"),
 *       모두 = 대장장이 장비 분해 창의 단계 칸 (smith.Salvage.AUTO_SLOT) · 명령어 "/자동분해" (한 단계) · "/자동분해 0 ~ 4" · "/자동분해 끄기".</li>
 *   <li>지금 단계는 접속할 때 · 바뀔 때 모드 클라이언트에 보냄 ({@link StepPayload}).</li>
 * </ul>
 */
public final class CubeAuto {
    private CubeAuto() {}

    /** 플레이어 속성 이름 (값 = 단계 숫자 — 꺼짐이면 없음) */
    public static final String PROP = "cubeAuto";
    /** 클라이언트 키가 보내는 동작 이름 (RpgNet.StatActionPayload) */
    public static final String ACTION = "cube_auto";

    /** 서버 → 클라이언트: 지금 단계 · 가장 높은 단계 (0 이면 자동분해 없음 — 표시를 숨김) */
    public record StepPayload(int step, int max) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<StepPayload> TYPE = new CustomPacketPayload.Type<>(Mmorpg.id("cube_auto"));
        public static final StreamCodec<FriendlyByteBuf, StepPayload> CODEC = CustomPacketPayload.codec(StepPayload::write, StepPayload::read);

        private static StepPayload read(FriendlyByteBuf buf) {
            return new StepPayload(buf.readVarInt(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(step);
            buf.writeVarInt(max);
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** ArmorSystem.init */
    static void init() {
        PayloadTypeRegistry.clientboundPlay().register(StepPayload.TYPE, StepPayload.CODEC);
        RpgNet.onStatAction(ACTION, CubeAuto::cycle);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            for (String name : List.of("autosalvage", "자동분해")) {
                LiteralArgumentBuilder<CommandSourceStack> cmd = Commands.literal(name).executes(c -> {
                    cycle(c.getSource().getPlayerOrException());
                    return 1;
                });
                for (String off : List.of("off", "끄기")) {
                    cmd.then(Commands.literal(off).executes(c -> {
                        choose(c.getSource().getPlayerOrException(), 0);
                        return 1;
                    }));
                }
                cmd.then(Commands.argument("step", IntegerArgumentType.integer(0, 9)).executes(c -> {
                    choose(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "step"));
                    return 1;
                }));
                dispatcher.register(cmd);
            }
        });
    }

    /** 자동분해가 있는지 (규칙에 cube.autoSalvage · 장비 분해) */
    public static boolean enabled() {
        return ArmorGear.enabled() && ArmorGear.autoSalvageMax() > 0;
    }

    /** 이 사람의 지금 단계 (0 = 꺼짐) */
    public static int step(ServerPlayer sp) {
        if (sp == null || !enabled()) return 0;
        return ArmorGear.autoSalvageClamp((int) Math.round(Props.num(sp, PROP, 0)));
    }

    /** 단계를 정함 (알림 없이 — 범위 밖은 범위 안으로) · 모드 클라이언트에 보냄 */
    public static void set(ServerPlayer sp, int step) {
        if (sp == null) return;
        int s = enabled() ? ArmorGear.autoSalvageClamp(step) : 0;
        Props.set(sp, PROP, s <= 0 ? null : String.valueOf(s));
        sync(sp);
    }

    /** 한 번 누름: 다음 단계로 (꺼짐 → 일반 이하 → … → 가장 높은 단계 → 꺼짐) · 알림 · 소리. 바뀐 단계 */
    public static int cycle(ServerPlayer sp) {
        if (sp == null || sp.isRemoved()) return 0;
        if (!enabled()) {
            Notify.warn(sp, "§7큐브 자동분해를 쓸 수 없습니다");
            return 0;
        }
        return choose(sp, ArmorGear.autoSalvageNext(step(sp)));
    }

    /** 그 단계로 (알림 · 소리) — 바뀐 단계 */
    public static int choose(ServerPlayer sp, int step) {
        if (sp == null || sp.isRemoved()) return 0;
        if (!enabled()) {
            Notify.warn(sp, "§7큐브 자동분해를 쓸 수 없습니다");
            return 0;
        }
        set(sp, step);
        int now = step(sp);
        announce(sp, now);
        return now;
    }

    /** 단계가 바뀐 알림: 화면 하단 글 + 소리 (높은 단계일수록 높은 소리 · 꺼짐은 낮은 소리) */
    private static void announce(ServerPlayer sp, int step) {
        String label = ArmorGear.autoSalvageLabel(step, false);
        Notify.notify(sp, "§6큐브 자동분해: " + label + (step > 0 ? " §7— 큐브에서 나오면 바로 골드로" : " §7— 모두 가방으로"), 60);
        if (step > 0) SkillFx.playFor(sp, "block.note_block.bell", 0.9 + 0.12 * step, 0.7);
        else SkillFx.playFor(sp, "block.note_block.bass", 0.8, 0.7);
    }

    /** 단계 설명 줄 (창 칸 · 명령어): 무엇이 분해되는지 · 받는 골드는 장비 분해와 같음 · 초월은 늘 가방으로 */
    public static List<String> lore(int step) {
        List<String> out = new ArrayList<>();
        int max = ArmorGear.autoSalvageMax();
        List<String> grades = ArmorGear.grades();
        if (step <= 0) out.add("§r§7큐브에서 나온 갑옷을 모두 가방으로 받습니다");
        else out.add("§r§7큐브를 열 때 " + ArmorGear.autoSalvageLabel(step, false) + "§r§7 갑옷은 바로 골드로");
        out.add("§r§8받는 골드는 장비 분해와 같음");
        StringBuilder steps = new StringBuilder("§r§8단계: ");
        for (int i = 0; i <= max; i++) {
            if (i > 0) steps.append("§8 → ");
            steps.append(i == step ? "§f§l" : "§8").append(i == 0 ? "꺼짐" : ArmorGear.gradeName(grades.get(i - 1)) + " 이하").append("§r");
        }
        out.add(steps.toString());
        if (max < grades.size()) out.add("§r§8" + ArmorGear.gradeName(grades.get(max)) + " 갑옷은 늘 가방으로");
        return out;
    }

    /** 지금 단계를 모드 클라이언트에 (화면 아래 표시) */
    public static void sync(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || !ServerPlayNetworking.canSend(sp, StepPayload.TYPE)) return;
        ServerPlayNetworking.send(sp, new StepPayload(step(sp), enabled() ? ArmorGear.autoSalvageMax() : 0));
    }
}
