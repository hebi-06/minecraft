package mmorpg.fabric.client;

import com.mojang.blaze3d.platform.InputConstants;
import mmorpg.core.RuneTip;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgNet;
import mmorpg.fabric.RpgParticles;
import mmorpg.fabric.StatSheet;
import mmorpg.fabric.rune.RuneItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

/**
 * 클라이언트: 스탯 창 키 (K), 서버가 보낸 스탯 데이터, 체력 바 HUD, 이펙트 그림 파티클, 무기 빛 알갱이, 화면 흔들림,
 * 초월 룬 하늘빛 · 화면 번쩍임 (UltFx), 갑옷 입은 모습 (ArmorModels), 길 안내 칸 (NavHud),
 * 스킬 칸 (11단계 — 룬을 올려 둔 칸 8 · 칸마다 키 R Z V B Y H N M · 스킬 칸 창 J · 화면 오른쪽 아래 HUD),
 * 장식 (0.13.0 — 장식 창 U · 무기 · 갑옷 스킨 · 머리 · 등 장식 · 오라 · 칭호를 보이는 사람마다 그림),
 * 큐브 자동분해 단계 (2026-12-12 — 화면 왼쪽 아래 지갑 위 표시 · 키 F7).
 * HUD 는 Fabric HUD API 로 바닐라 하트 자리를 바꿈 (모드가 있는 서버의 생존 · 모험에서만 — 아니면 바닐라 그대로).
 */
public final class MmorpgClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Mmorpg.id("main"));
    public static KeyMapping statsKey;
    /** 스킬 칸 키 (칸 순서 — 조작 설정에서 바꿈) · 스킬 칸 창 키 */
    public static KeyMapping[] skillKeys = new KeyMapping[0];
    public static KeyMapping skillBarKey;
    /** 장식 창 키 (0.13.0 — U) */
    public static KeyMapping cosmeticKey;
    /** 0.37.0 아티팩트 창 키 (I — O 는 26.x 의 친구 창 키) */
    public static KeyMapping artifactKey;
    /** 2026-12-12 큐브 자동분해 단계 키 (F7 — 누를 때마다 한 단계: 화면 아래 표시 CubeAutoHud) */
    public static KeyMapping cubeAutoKey;
    /**
     * 그 키의 처음 값 F7 — 글자 키는 바닐라 · 스킬 칸이 모두 쓰고 있고 (26.3: F1 ~ F6 · F11 도 바닐라), 가끔 누르는 설정이라 싸우다 잘못 누르지 않는 자리로.
     * (키 번호를 숫자로 적지 않음 — 26.x 의 키 번호는 예전 GLFW 번호와 달라서 296 은 이름 없는 키가 됨: CI 48942641882 의 화면에 "[KE]")
     */
    public static final int KEY_CUBE_AUTO = InputConstants.KEY_F7;
    /** 스킬 칸 기본 키: 왼손을 WASD 에 둔 채 닿는 키 중 바닐라가 쓰지 않는 것 (G 는 26.3 의 빠른 동작 키라 Y — CI 화면 시험이 바닐라 키와 겹치지 않는지 확인) */
    public static final int[] SKILL_KEYS = {InputConstants.KEY_R, InputConstants.KEY_Z, InputConstants.KEY_V, InputConstants.KEY_B, InputConstants.KEY_Y,
        InputConstants.KEY_H, InputConstants.KEY_N, InputConstants.KEY_M};

    @Override
    public void onInitializeClient() {
        // 2026-12-24 레벨 계수 (core LevelScale): 이 클라이언트가 그리는 깡 체력 · 깡 공격력은 내 최고 레벨의 계수로
        mmorpg.core.Units.viewer = () -> Math.max(1, ClientRpgState.lvmax());
        // 2026-11-07 1번: 이 클라이언트에 모드가 있다고 서버에 알림 (설정 단계 채널 — 서버가 아이템 · 엔티티를 그대로 보냄)
        net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking.registerGlobalReceiver(
                mmorpg.fabric.vanilla.VanillaClients.HelloPayload.TYPE, (payload, context) -> {});
        // 이펙트 그림 (활 빛줄기 · 마법진 · 참격 …) — assets/mmorpg/particles/fx.json 의 그림 순서 = FxParticle 의 TEX_*
        ParticleProviderRegistry.getInstance().register(RpgParticles.FX,
                sprites -> (options, level, x, y, z, xd, yd, zd, random) -> new FxParticle(level, x, y, z, options, sprites));
        // 애드온 파티클 119종 (식 그대로 — assets/mmorpg/addon_particles.json)
        AddonParticles.init();
        ParticleProviderRegistry.getInstance().register(RpgParticles.ADDON,
                sprites -> (options, level, x, y, z, xd, yd, zd, random) -> AddonParticles.create(level, x, y, z, options, sprites));
        // RPG 갑옷 240 의 입은 모습 (애드온 3D 모델 20 — 세트마다, 종류와 상관없음)
        ArmorModels.init();
        // 훈련용 허수아비 (애드온 모델 · 흔들림)
        DummyRenderer.init();
        // 몬스터 · 보스 · 보스 소품 (애드온 모델 · 동작 · 렌더 컨트롤러 그대로)
        mmorpg.fabric.client.bedrock.BedrockRenderer.init();
        // 서버 창 (상자 창 · 대화창 · 버튼 목록 · 입력창)
        mmorpg.fabric.client.form.FormClient.init();
        // 길 안내 화면 칸 (화면 위 가운데 화살표 · 이름 · 거리)
        NavHud.init();
        TitleFit.init();
        // 장식 (0.13.0): 받은 장식 · 모습들, 장식 모델 (갑옷 스킨 · 머리 · 등 장식), 사람 렌더러에 장식 층
        ClientCosmetics.init();
        ClientGacha.init(); // 룬 뽑기 창 · 연출 (0.14.0)
        // 룬 툴팁 (0.16.1): 총 피해 · 회복을 내 스탯으로 (받은 스탯 · 장비 · 버프 · 스탯 트리 공격력 + 룬 피해 % · 최대 체력 — 서버 RuneCast 와 같은 식)
        RuneItem.viewer = () -> {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (!ClientRpgState.synced() || mc.player == null) return null;
            StatSheet s = ClientRpgState.sheet();
            // 2026-12-05 스탯 역할 2판 (core StatRoles): 룬 위력은 레벨 비례, % = 직업의 공격력 · 마력 % (마력 계수 직업 = 마력) + 룬 피해 %
            boolean magicJob = mmorpg.core.StatRoles.isMagicJob(mmorpg.core.Jobs.job(s.job()));
            return new RuneTip.Viewer(s.eff(), 1 + (s.tree(magicJob ? "matk" : "atk") + s.tree("rune")) / 100, mc.player.getMaxHealth());
        };
        CosmeticModels.init();
        CosmeticLayer.init();
        statsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mmorpg.stats", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, CATEGORY));
        // 스킬 칸 (11단계): 칸 8 키 + 스킬 칸 창 키, 서버가 보낸 칸들 · 룬 재사용 대기
        KeyMapping[] keys = new KeyMapping[ClientSkillBar.SIZE];
        for (int i = 0; i < keys.length; i++) {
            int def = i < SKILL_KEYS.length ? SKILL_KEYS[i] : InputConstants.UNKNOWN.getValue();
            keys[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mmorpg.skill" + (i + 1), InputConstants.Type.KEYBOARD, def, CATEGORY));
        }
        skillKeys = keys;
        skillBarKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mmorpg.skillbar", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, CATEGORY));
        cosmeticKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mmorpg.cosmetic", InputConstants.Type.KEYBOARD, InputConstants.KEY_U, CATEGORY));
        artifactKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mmorpg.artifact", InputConstants.Type.KEYBOARD, InputConstants.KEY_I, CATEGORY));
        cubeAutoKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mmorpg.cube_auto", InputConstants.Type.KEYBOARD, KEY_CUBE_AUTO, CATEGORY));
        // 2026-12-12 큐브 자동분해: 서버가 보낸 단계 (화면 아래 표시)
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.gear.CubeAuto.StepPayload.TYPE, (payload, context) -> ClientCubeAuto.update(payload));
        // 0.37.0 아티팩트: 서버가 보낸 칸 다섯 (open 이면 창) · 아티팩트 설명의 지금 레벨
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.artifact.ArtifactNet.SlotsPayload.TYPE, (payload, context) -> ClientArtifacts.update(payload));
        mmorpg.fabric.gear.ArtifactItem.viewer = () -> ClientRpgState.synced() ? ClientArtifacts.level() : -1;
        // 0.43.0 아티팩트 판: 서버가 보낸 칸 아홉 · 고른 스탯 줄 (open 이면 판 창) · 아티팩트 설명의 지금 레벨
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.relic.RelicNet.BoardPayload.TYPE, (payload, context) -> ClientRelics.update(payload));
        mmorpg.fabric.gear.RelicItem.viewer = () -> ClientRpgState.synced() ? ClientArtifacts.level() : -1;
        // 2026-12-04 갑옷 설명의 단계 값 (5/10/15/20%): 내가 입은 초월 부위 가운데 그 컨셉 수만큼의 단계만 밝게
        mmorpg.fabric.gear.RpgArmorItem.viewer = concept -> {
            net.minecraft.client.player.LocalPlayer p = net.minecraft.client.Minecraft.getInstance().player;
            if (p == null) return -1;
            int n = 0;
            for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.HEAD,
                    net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
                mmorpg.core.ArmorGear.Worn w = mmorpg.fabric.gear.ArmorData.worn(p.getItemBySlot(slot));
                if (w != null && "transcend".equals(w.grade()) && w.def().concept().equals(concept)) n++;
            }
            return n;
        };
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.rune.SkillBarNet.BarPayload.TYPE, (payload, context) -> ClientSkillBar.update(payload));
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.rune.SkillBarNet.CooldownPayload.TYPE, (payload, context) -> ClientSkillBar.cooldown(payload));
        // 0.26.0 직업 스킬 칸 5 + 2026-11-18 스킬 키 여섯 (키마다 끼운 것 · 공용 스킬)
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.job.JobSkills.BarPayload.TYPE, (payload, context) -> ClientJobBar.update(payload));
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.job.JobSkills.GaugePayload.TYPE, (payload, context) -> ClientJobBar.gauge(payload)); // 0.27.0 직업 자원 · 태세
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.job.JobUpgrades.FxPayload.TYPE, (payload, context) -> JobUpgradeHud.start(payload)); // 0.31.0 직업 스킬 강화 연출
        ClientPlayNetworking.registerGlobalReceiver(RpgNet.SyncPayload.TYPE, (payload, context) -> {
            ClientRpgState.update(payload);
            if (payload.open()) context.client().gui.setScreen(new StatScreen());
        });
        ClientPlayNetworking.registerGlobalReceiver(RpgNet.MountPayload.TYPE, (payload, context) -> ClientRpgState.updateMount(payload));
        // 0.21.0 지갑 (골드 · 실버 — 화면 왼쪽 아래)
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.economy.EconomyNet.WalletPayload.TYPE, (payload, context) -> ClientWallet.update(payload));
        // 0.22.0 엔더 창고 (큰 상자 창 왼쪽의 상자 탭 · 사기)
        ClientStorage.init();
        // 0.23.0 RPG 창 (인벤토리 캐릭터 정보 패널 · 상자 정렬 · 넣기 단추 — 바탕 · 글자 · 등급 색 칸은 믹스인)
        mmorpg.fabric.client.rpgui.ClientRpgUi.init();
        // 스탯 트리 (7단계): 기록 · 보너스 합, open 이면 그 탭으로 창 (열려 있으면 탭만 바꿈)
        ClientPlayNetworking.registerGlobalReceiver(RpgNet.StatTreePayload.TYPE, (payload, context) -> {
            String open = ClientRpgState.updateStatTree(payload);
            if (open == null || open.isEmpty()) return;
            if (context.client().gui.screen() instanceof StatTreeScreen s) s.select(open);
            else context.client().gui.setScreen(new StatTreeScreen(open));
        });
        ClientPlayNetworking.registerGlobalReceiver(RpgNet.ShakePayload.TYPE, (payload, context) -> CameraShake.add(payload.intensity(), payload.seconds()));
        // 0.38.0 동작 (다른 사람의 평타 · 스킬 · 구르기, 내 스킬)
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.motion.MotionNet.PlayPayload.TYPE, (payload, context) -> mmorpg.fabric.client.motion.ClientMotions.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.motion.MotionNet.LookPayload.TYPE, (payload, context) -> mmorpg.fabric.client.motion.ClientMotions.receiveLook(payload));
        // 0.51.0 멈칫 (맞는 순간 동작 · 궤적이 잠깐 멈춤 — 화면은 흔들지 않음)
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.motion.MotionNet.StopPayload.TYPE, (payload, context) -> mmorpg.fabric.client.motion.ClientMotions.receiveStop(payload));
        // 0.44.0 대장장이 전용 창 (open 이면 창) · 망치질 (창 패널 · 세상의 대장장이 NPC)
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.smith.SmithNet.ViewPayload.TYPE, (payload, context) -> ClientSmith.view(payload, context.client()));
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.smith.SmithNet.WorkPayload.TYPE, (payload, context) -> ClientSmith.work(payload));
        // 초월 룬 하늘빛 · 화면 번쩍임
        ClientPlayNetworking.registerGlobalReceiver(RpgNet.SkyPayload.TYPE, (payload, context) -> UltFx.sky(payload));
        ClientPlayNetworking.registerGlobalReceiver(RpgNet.FlashPayload.TYPE, (payload, context) -> UltFx.flash(payload));
        // 0.47.0 입체 효과 물체 (직업 스킬의 환영 검 · 창 · 비수 · 화살 · 방패 …)
        ClientPlayNetworking.registerGlobalReceiver(mmorpg.fabric.Fx3d.Payload.TYPE, (payload, context) -> FxModels.receive(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
            ClientRpgState.clear();
            ClientSkillBar.clear();
            ClientArtifacts.clear();
            ClientRelics.clear();
            ClientJobBar.clear();
            ClientCosmetics.clear();
            ClientGacha.clear();
            ClientWallet.clear();
            ClientCubeAuto.clear();
            CameraShake.clear();
            UltFx.clear();
            mmorpg.fabric.client.motion.ClientMotions.clear();
            mmorpg.fabric.client.motion.BladeTrails.clear(); // 0.40.0 참격 궤적
            FxModels.clear(); // 0.47.0 입체 효과 물체
            ClientSmith.clear(); // 0.44.0 대장장이 전용 창
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            UltFx.tick(); // 2026-11-07 하늘빛 · 번쩍임의 시계 (틱)
            while (statsKey.consumeClick()) {
                if (client.player == null || client.gui.screen() != null) continue;
                if (ClientRpgState.synced()) client.gui.setScreen(new StatScreen());
                else client.player.sendSystemMessage(Component.literal("§c이 서버에는 MMO RPG 모드가 없습니다."));
            }
            // 스킬 칸: 창 키 · 칸 키 (창이 열려 있으면 바닐라가 키를 넘기지 않음 — 창 안에서는 창이 받음)
            while (skillBarKey.consumeClick()) {
                if (client.player == null || client.gui.screen() != null) continue;
                if (ClientRpgState.synced()) client.gui.setScreen(new SkillBarScreen());
                else client.player.sendSystemMessage(Component.literal("§c이 서버에는 MMO RPG 모드가 없습니다."));
            }
            while (cosmeticKey.consumeClick()) {
                if (client.player == null || client.gui.screen() != null) continue;
                if (ClientRpgState.synced() || ClientCosmetics.received()) client.gui.setScreen(new CosmeticScreen());
                else client.player.sendSystemMessage(Component.literal("§c이 서버에는 MMO RPG 모드가 없습니다."));
            }
            while (artifactKey.consumeClick()) {
                if (client.player == null || client.gui.screen() != null) continue;
                // 0.43.0 마지막에 본 탭 (장신구 · 아티팩트)
                if (ClientRpgState.synced() || ClientArtifacts.received() || ClientRelics.received()) client.gui.setScreen(GearTabs.lastScreen());
                else client.player.sendSystemMessage(Component.literal("§c이 서버에는 MMO RPG 모드가 없습니다."));
            }
            // 2026-12-12 큐브 자동분해: 누를 때마다 한 단계 (서버가 바꾸고 단계를 다시 보냄 — 창이 열려 있으면 받지 않음)
            while (cubeAutoKey.consumeClick()) {
                if (client.player == null || client.gui.screen() != null || !ClientCubeAuto.available()) continue;
                ClientPlayNetworking.send(new RpgNet.StatActionPayload(mmorpg.fabric.gear.CubeAuto.ACTION));
            }
            for (int i = 0; i < skillKeys.length; i++) {
                while (skillKeys[i].consumeClick()) {
                    if (client.player == null || client.gui.screen() != null || !ClientSkillBar.received()) continue;
                    // 2026-11-18 축복의 길: 직업 · 공용 스킬은 스킬 키 여섯 (서버 SkillKeys — 우 · ⇧우 · ⇧좌 · ⇧⇧ · Q · ⇧Q) — 예전 Shift + 이 키는 없앰
                    ClientSkillBar.press(i);
                }
            }
            ClientSkillBar.tick(client);
            ClientJobBar.tick(client);
            RpgHud.tick(client);
            ClientWallet.tick();
            if (!client.isPaused()) CameraShake.tick();
            WeaponAura.tick(client);
            CosmeticAura.tick(client);
            ClientSmith.tick(client); // 0.44.0 망치가 닿는 틱 (모루 소리 · 창의 불꽃)
            mmorpg.fabric.client.motion.ClientMotions.tick(client); // 0.38.0 동작 (2026-11-18 쉬프트 두 번 구르기는 지움 — 스킬 키 ⇧⇧)
        });
        // 체력 줄 자리에 RPG 체력 바 · 갑옷 · 레벨 · 공기, 배고픔 · 갑옷 · 공기 줄 · 바닐라 레벨 숫자는 숨김 (RPG HUD 일 때만)
        HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, old -> (graphics, delta) -> {
            if (RpgHud.active()) RpgHud.render(graphics);
            else old.extractRenderState(graphics, delta);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.ARMOR_BAR, old -> (graphics, delta) -> {
            if (!RpgHud.active()) old.extractRenderState(graphics, delta);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, old -> (graphics, delta) -> {
            if (!RpgHud.active()) old.extractRenderState(graphics, delta);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.AIR_BAR, old -> (graphics, delta) -> {
            if (!RpgHud.active()) old.extractRenderState(graphics, delta);
        });
        // 0.24.1 경험치 막대 가운데 위의 바닐라 레벨 숫자 (초록) 도 숨김 — 레벨은 RPG 줄의 "Lv" 칸만 (사용자 요청, RPG HUD 일 때만 · 경험치 막대는 그대로)
        HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL, old -> (graphics, delta) -> {
            if (!RpgHud.active()) old.extractRenderState(graphics, delta);
        });
        // 스킬 칸 (11단계): 화면 오른쪽 아래 (핫바 옆)
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Mmorpg.id("skill_bar"), SkillBarHud::render);
        // 0.21.0 지갑: 화면 왼쪽 아래 (골드 · 실버)
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Mmorpg.id("wallet"), WalletHud::render);
        // 2026-12-12 큐브 자동분해 단계: 지갑 바로 위 (화면 왼쪽 아래)
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Mmorpg.id("cube_auto"), CubeAutoHud::render);
        // 화면 번쩍임 (초월 룬): HUD 맨 위
        HudElementRegistry.addLast(Mmorpg.id("ult_edge"), (graphics, delta) -> UltFx.renderEdge(graphics)); // 6돌 초월 룬의 테두리 빛 (8단계)
        HudElementRegistry.addLast(Mmorpg.id("ult_flash"), (graphics, delta) -> UltFx.renderFlash(graphics));
        HudElementRegistry.addLast(Mmorpg.id("job_up"), (graphics, delta) -> JobUpgradeHud.render(graphics)); // 0.31.0 직업 스킬 강화 성공
    }
}
