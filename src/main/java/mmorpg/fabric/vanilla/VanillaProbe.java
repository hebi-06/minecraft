package mmorpg.fabric.vanilla;

import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgItems;
import mmorpg.fabric.RpgWeaponItem;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.gear.RpgArmorItem;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.npc.Dummy;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * CI 시험 (ci/vanilla_probe.sh 가 서버를 -Dmmorpg.probe=true 로 켤 때만): 모드 없는 클라이언트 "Probe" (바닐라 + 사진만 찍는 작은 모드 src/probe)
 * 가 들어오면 장면을 차례로 만들고 채팅 신호로 사진을 찍게 함 — "[probe] shot 이름" (지금 화면) · "inv 이름" (인벤토리를 열고) · "cam back|first"
 * (3인칭 · 1인칭) · "done" (끝 — 클라이언트가 닫힘). 서버 로그 "[vanilla-probe] …".
 */
final class VanillaProbe {
    private VanillaProbe() {}

    static final String NAME = "Probe";

    static void init() {
        if (!Boolean.getBoolean("mmorpg.probe")) return;
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.getPlayer();
            String name = p.getGameProfile().name();
            log("joined " + name + " modded=" + VanillaClients.isModded(p));
            // 2026-12-24 캐릭터를 바꾼 뒤 다시 들어옴 (설정 단계 → 다시 놀이): 시험 차례를 처음부터 다시 하지 않음 (바꾸기 시험이 이어 감)
            if (mmorpg.fabric.character.Characters.swapJoin(p)) {
                log("rejoined after a character swap");
                return;
            }
            // 2026-12-24 (3) 처음 만난 기능 연출 (TheaterScenes.firstThen) 이 창을 여는 시험을 막지 않게 — 튜토리얼 영상은 film() 이 지우고 틂
            if (NAME.equals(name)) mmorpg.fabric.quest.TheaterScenes.seeAll(p);
            if (NAME.equals(name)) Tasks.later(160, () -> {
                String films = System.getProperty("mmorpg.probe.films", "");
                if (!films.isEmpty() && !films.equals("false")) {
                    filmList(films);
                    film(p, 0);
                } else scene(p, 0);
            });
        });
    }

    /** 2026-12-22 대화 넘김 시험: 마지막 쪽에서 고른 것 · 서버가 대화를 보낸 수 */
    private static int dialogSel = Integer.MIN_VALUE;
    /** 2026-12-23 진짜 프로필 스킨 받기 결과 (VanillaRig.probeProfile) */
    private static volatile String rigProfile;
    /** 2026-12-23 얼굴 없는 긴 대화창의 대답 */
    private static int talkSel = Integer.MIN_VALUE;
    private static int dialogSent;
    private static int dialogWait;
    /** 대화창 장 넘김을 기다린 수 (사진 뒤 누름 — 늦게 올 수 있음) */
    private static int talkWait;

    /** 4b 시험: 스탯 창 투자 전 값 · 옮긴 룬 · 가방의 룬 수 */
    private static int strBefore, pointBefore, bagRunes, bagSlot;
    private static net.minecraft.world.inventory.AbstractContainerMenu statsMenu;
    private static ItemStack movedRune = ItemStack.EMPTY;
    /** 2026-12-24 가방 룬 좌클릭이 들어갈 첫 빈 룬 칸 */
    private static int emptyCell = -1;
    /** 메뉴 시험: 뺐다 낄 투구 · 아티팩트 수 · 뽑기 전 룬 수 */
    private static ItemStack helmet = ItemStack.EMPTY;
    /** 장비 큐브 장면 동안 치워 둔 왼손 아이템 */
    /** 맨팔 시험: 재생 전의 되돌린 수 */
    private static int armRestored;
    private static ItemStack cubeOff = ItemStack.EMPTY;
    /** 레바테인 장면 동안 치워 둔 오른손 아이템 */
    private static ItemStack laeKeep = ItemStack.EMPTY;
    /** 2026-12-23 설명 사진 (품질 · 룬 거래) 에 쓰는 가방 칸 · 있던 것 */
    private static final int TIP_SLOT = 35;
    private static ItemStack tipKeep = ItemStack.EMPTY;
    private static int artBefore, runesBefore;
    /** 2026-12-23 장비 칸 시험: 바꿔 낀 무기가 간 가방 칸 · 처음 낀 무기 */
    private static int swapAt = -1;
    /** 2026-12-23 둘째 바꿀 칸 (같은 직업 무기) · 그 무기 ID */
    private static int swapAt2 = -1;
    private static String altId = "";
    private static ItemStack weaponBefore = ItemStack.EMPTY;
    /** 2026-12-23 운영자 장비 꺼내기 창 장면 전의 가방 (끝에 되돌림) · 든 칸 · 받은 레바테인 검 수 */
    private static ItemStack[] gearSnap = new ItemStack[0];
    private static int gearSel = 8;
    private static int gearSwords;

    private static int countRunes(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; i++) {
            if (mmorpg.fabric.rune.RuneItems.runeOf(p.getInventory().getItem(i)) != null) n += p.getInventory().getItem(i).getCount();
        }
        return n;
    }

    /** 창 시험의 응답 (상자 · 버튼 창 — 누른 번호, 입력창 — 값) */
    private static int formResult = Integer.MIN_VALUE;
    private static int formId = -1;
    private static java.util.Map<String, Object> modalResult;

    /** 장면에 둔 몬스터 (스킬 시험 전에 치움 — 오래 두면 시험 사람을 침) */
    private static final List<net.minecraft.world.entity.Entity> SPAWNED = new ArrayList<>();
    /** 2026-12-22 보스 체력바 장면의 보스 (움직이지 않음 · 공격하지 않음) */
    private static final List<mmorpg.fabric.mob.BedrockMob> BAR_MOBS = new ArrayList<>();

    /** 왼손의 장비 큐브 하나를 초월이 나오게 굴려 엶 (연 수) */
    private static int openCube(ServerPlayer p) {
        java.util.function.DoubleSupplier was = mmorpg.fabric.gear.ArmorSystem.rand;
        mmorpg.fabric.gear.ArmorSystem.rand = () -> 0.9999;
        try {
            return mmorpg.fabric.gear.GearCubes.open(p, net.minecraft.world.InteractionHand.OFF_HAND, false);
        } finally {
            mmorpg.fabric.gear.ArmorSystem.rand = was;
        }
    }

    private static void scene(ServerPlayer p, int step) {
        if (p.isRemoved() || p.hasDisconnected()) {
            log("left at step " + step);
            return;
        }
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(0, 0, 0));
        int y = top.getY();
        switch (step) {
            case 0 -> {
                run(server, "gamerule advance_time false");
                run(server, "gamerule advance_weather false");
                // 평지 세계에 저절로 생기는 슬라임이 시험 사람을 죽이면 장면이 거기서 멈춘다 (CI 49050412299: "Probe was slain by Slime" → "left at step 7") — 자연 스폰을 끄고 이미 생긴 것을 치움
                run(server, "gamerule spawn_mobs false");
                run(server, "kill @e[type=minecraft:slime]");
                run(server, "time set noon");
                run(server, "weather clear");
                run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 15");
                give(p);
                next(p, 1, 20); // 가방 내용은 틱 끝에 감 — 채팅 신호보다 늦음
            }
            case 1 -> {
                say(p, "shot 01_hand");
                next(p, 2, 40);
            }
            case 2 -> {
                say(p, "inv 02_inventory");
                next(p, 950, 80);
            }
            // 2026-12-12 레바테인 새 디자인 (tools/weapon_laevateinn.py — 22.5° 단위가 아닌 각으로 돌린 상자 · 움직이는 그림): 모드 없는 클라이언트가
            // 리소스 팩만으로 같은 모습을 보는지 — 검 · 낫을 차례로 들어 사진, 그다음 들고 있던 무기로 되돌리고 원래 장면으로
            case 950 -> {
                laeKeep = p.getMainHandItem().copy();
                Item sword = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("sword_laevateinn_l40"));
                check("laevateinn sword item", sword instanceof RpgWeaponItem);
                equipHeld(p, new ItemStack(sword));
                next(p, 951, 40);
            }
            case 951 -> {
                say(p, "shot 02a_laevateinn_sword");
                next(p, 952, 40);
            }
            case 952 -> {
                Item scythe = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("scythe_laevateinn_l40"));
                check("laevateinn scythe item", scythe instanceof RpgWeaponItem);
                equipHeld(p, new ItemStack(scythe));
                next(p, 953, 40);
            }
            case 953 -> {
                say(p, "shot 02a_laevateinn_scythe");
                next(p, 955, 40);
            }
            // 2026-12-17 단검은 뒤로 잡음 (모델의 손 자세 — 리소스 팩만으로): 모드 없는 클라이언트에서 레바테인 단검을 든 모습
            case 955 -> {
                Item dagger = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("dagger_laevateinn_l40"));
                check("laevateinn dagger item", dagger instanceof RpgWeaponItem);
                equipHeld(p, new ItemStack(dagger));
                next(p, 956, 40);
            }
            case 956 -> {
                // 2026-12-22 단검을 쥔 팔 (FpArms — 단검을 든 동안 왼손 칸에 팔 아이템): 손바닥이 손잡이에 · 팔은 화면 밖 오른쪽 아래로
                log("fp hold: shown " + FpArms.holdShown + " played " + FpArms.holdPlayed + " model " + FpArms.lastModel + " · dagger motions " + FpArms.DAGGER_DEFS.size()
                        + " frames " + FpArms.builtHoldLeaves);
                check("dagger hold arm shown", FpArms.holdShown >= 1 && FpArms.lastModel.contains("/dg/"));
                say(p, "shot 02a_laevateinn_dagger");
                next(p, 9561, 40);
            }
            // 2026-12-23 사용자 "모든 무기(지팡이 완드 포함)드는 기울기를 마크 일반적인 검처럼" · "도끼, 홀 아래쪽 손잡이가 김" · "단검 날 방향을 반대로": 도끼 · 홀 ·
            // 완드를 든 1인칭 (리소스 팩만으로 — 검처럼 바깥으로 기운 모습 · 짧아진 손잡이)
            case 9561, 9563, 9565 -> {
                String id = step == 9561 ? "axe_laevateinn_l40" : step == 9563 ? "scepter_laevateinn_l40" : "wand_laevateinn_l40";
                Item it = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg(id));
                check("laevateinn item " + id, it instanceof RpgWeaponItem);
                equipHeld(p, new ItemStack(it));
                next(p, step + 1, 40);
            }
            case 9562, 9564, 9566 -> {
                say(p, "shot 02a_laevateinn_" + (step == 9562 ? "axe" : step == 9564 ? "scepter" : "wand"));
                next(p, step == 9566 ? 9567 : step + 1, 40);
            }
            // 2026-12-24 사용자 "1인칭은 활이랑 단검 빼고 만족 … 3인칭을 바닐라 무기 드는 기울기로 바꿔 활도 활 시위가 뒤로 가게": 1인칭 활 (시위가 뒤 — 카메라 쪽) ·
            // 3인칭 옆 모습 (칼 · 활 · 단검 · 도끼 · 완드 — 오른쪽 앞에서 몸을 봄)
            case 9567 -> {
                Item bow = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("bow_laevateinn_l40"));
                check("laevateinn bow item", bow instanceof RpgWeaponItem);
                equipHeld(p, new ItemStack(bow));
                next(p, 9568, 40);
            }
            case 9568 -> {
                say(p, "shot 02a_laevateinn_bow");
                next(p, 9570, 30);
            }
            case 9570, 9572, 9574, 9576, 9578 -> {
                String[] ids = {"sword", "bow", "dagger", "axe", "wand"};
                String id = ids[(step - 9570) / 2];
                Item it = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg(id + "_laevateinn_l40"));
                equipHeld(p, new ItemStack(it));
                if (step == 9570) say(p, "cam film -70 2.6 1.25 1.0 0 0");
                next(p, step + 1, step == 9570 ? 40 : 25);
            }
            case 9571, 9573, 9575, 9577, 9579 -> {
                String[] ids = {"sword", "bow", "dagger", "axe", "wand"};
                say(p, "shot 02e_third_" + ids[(step - 9571) / 2]);
                if (step == 9579) {
                    say(p, "cam off");
                    say(p, "cam first");
                }
                next(p, step == 9579 ? 957 : step + 1, 30);
            }
            // 2026-12-18 1인칭 동작마다 제 프레임 (FpFrames — 손 모델 디자인마다 정의 rpg:w/<디자인>): 자리표 컨셉 무기 (예전에는 1인칭 프레임이 없어 바닐라
            // 휘두르기만) 를 들고 룬 동작 (어스 브레이커 rn_ground_slam — 예전에는 닮은 대표 dash 로 보임) → 내려찍는 중의 사진
            case 957 -> {
                Item sword = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("sword_abyss_l40"));
                check("placeholder sword item", sword instanceof RpgWeaponItem);
                equipHeld(p, new ItemStack(sword));
                log("fp frames: definitions " + FpFrames.builtDefinitions + " frames " + FpFrames.builtFrames + " leaves " + FpFrames.builtLeaves + " json "
                        + FpFrames.builtChars + " · items with frames " + VanillaFirstPerson.wrappedCount());
                check("fp design definitions built", FpFrames.builtDefinitions >= 300 && FpFrames.builtLeaves > 0);
                next(p, 958, 30);
            }
            case 958 -> {
                VanillaFirstPerson.resetCounters();
                VanillaFirstPerson.play(p, "rn_ground_slam", 1F);
                check("fp own frames on placeholder weapon", "rn_ground_slam".equals(VanillaFirstPerson.lastAsked) && VanillaFirstPerson.ownPlays == 1);
                next(p, 959, 9);
            }
            case 959 -> {
                say(p, "shot 02b_placeholder_fp_slam");
                next(p, 980, 40);
            }
            // 2026-12-18 1인칭 맨팔 (FpArms — 왼손 칸의 팔 아이템): 두 손이 맨손인 룬 동작 (하이드로 캐논 rn_palm_blast — 24틱, 10틱쯤부터 두 손바닥을 앞으로) 을
            // 바닐라 기본 스킨 (클라이언트 그림을 쓰는 팔 모델) · 색 입힌 팔 (스킨 그림을 읽은 사람의 길 — 우리 기본 그림) 로 → 동작 가운데의 사진, 끝나면 왼손 칸을 되돌림
            case 980, 983 -> {
                FpArms.testSkin = step == 983 ? VanillaRig.ours() : null;
                int before = FpArms.played;
                armRestored = FpArms.restored;
                VanillaFirstPerson.play(p, "rn_palm_blast", 1F);
                check("fp arms play " + (step == 983 ? "tinted" : "default skin"), FpArms.played == before + 1 && "rn_palm_blast".equals(FpArms.lastMotion));
                log("fp arms: model " + FpArms.lastModel + (step == 980 ? " · definitions " + FpArms.builtDefinitions + " frames " + FpArms.builtLeaves + " json "
                        + FpArms.builtChars + " · " + FpArms.summary() : ""));
                next(p, step + 1, 11);
            }
            case 981, 984 -> {
                say(p, step == 981 ? "shot 02z_arms_default" : "shot 02z_arms_tinted");
                next(p, step + 1, 30);
            }
            case 982, 985 -> {
                check("fp arms restore the off hand " + (step == 985 ? "tinted" : "default skin"), FpArms.restored == armRestored + 1);
                FpArms.testSkin = null;
                next(p, step == 982 ? 983 : 954, 10);
            }
            case 954 -> {
                equipHeld(p, laeKeep);
                laeKeep = ItemStack.EMPTY;
                next(p, 900, 20);
            }
            // 2026-12-11 장비 큐브 (모드 없는 클라이언트 — 큐브 12종의 가방 그림 · 손에 든 모습 · 열기 연출): 가방 둘째 줄부터 섬마다 한 묶음 →
            // 왼손에 사막 섬 큐브를 들고 초월이 나오게 굴려 엶 (색 오름 · 터짐 사진) → 갑옷 하나가 가방으로 → 치우고 원래 장면으로
            case 900 -> {
                List<mmorpg.core.ArmorGear.Island> isles = mmorpg.core.ArmorGear.cubeIslands();
                // 2026-12-23 등급 큐브: 둘째 줄 = 사막 섬 일반 ~ 초월 + 예전 큐브 넷, 셋째 줄 = 섬 아홉의 초월 (넷째 줄은 비움 — 다음 칸에서 연 갑옷이 들어올 자리,
                // CI 51360205222: 가방이 가득 차 "two transcend armor pieces from two cubes" 가 실패했음)
                List<String> gs = mmorpg.core.ArmorGear.cubeGrades();
                mmorpg.core.ArmorGear.Island sands = mmorpg.core.ArmorGear.island("sands");
                for (int i = 0; i < gs.size(); i++) p.getInventory().setItem(9 + i, mmorpg.fabric.gear.GearCubes.stack(sands, gs.get(i), 1 + i));
                for (int i = 0; i < 4 && i < isles.size(); i++) p.getInventory().setItem(14 + i, mmorpg.fabric.gear.GearCubes.stack(isles.get(i), 1 + i));
                for (int i = 0; i < 9 && i < isles.size(); i++) p.getInventory().setItem(18 + i, mmorpg.fabric.gear.GearCubes.stack(isles.get(i), i % 2 == 0 ? "transcend" : "hero", 1));
                check("cube items for every island", isles.size() == 12 && p.getInventory().getItem(9).getItem() instanceof mmorpg.fabric.gear.GearCubeItem);
                check("graded cubes", gs.size() == 5 && p.getInventory().getItem(13).getItem() instanceof mmorpg.fabric.gear.GearCubeItem c && "transcend".equals(c.grade()));
                say(p, "inv 02b_cubes");
                next(p, 901, 80);
            }
            case 901 -> {
                cubeOff = p.getOffhandItem().copy();
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, mmorpg.fabric.gear.GearCubes.stack(mmorpg.core.ArmorGear.island("sands"), 3));
                run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 -8"); // 큐브는 몸 앞 2칸 · 머리 위에 뜸
                next(p, 902, 20);
            }
            case 902 -> {
                // 첫 열기는 사진 없이 (테두리 빛을 처음 그릴 때 시험 클라이언트가 잠깐 멈춤 — CI 48764259482 의 첫 사진이 열기 전 화면이었음)
                check("cube opened (armor comes after the reveal)", openCube(p) == 1 && mmorpg.fabric.gear.GearCubes.opening(p));
                check("one cube used", p.getOffhandItem().getCount() == (p.getAbilities().instabuild ? 3 : 2));
                next(p, 903, 70);
            }
            case 903 -> {
                check("second cube opened", !mmorpg.fabric.gear.GearCubes.opening(p) && openCube(p) == 1);
                next(p, 904, 6);
            }
            // 색 오름: 6틱 파랑 → 10틱 보라 → 14틱 주황 → 18틱 빨강, 22틱부터 부풂, 26틱 터짐
            case 904 -> {
                say(p, "shot 02c_cube_1");
                next(p, 905, 6);
            }
            case 905 -> {
                say(p, "shot 02c_cube_2");
                next(p, 906, 6);
            }
            case 906 -> {
                say(p, "shot 02c_cube_3");
                next(p, 907, 6);
            }
            case 907 -> {
                say(p, "shot 02c_cube_4");
                next(p, 908, 6);
            }
            case 908 -> {
                say(p, "shot 02d_cube_burst");
                next(p, 909, 40);
            }
            case 909 -> {
                int armor = 0;
                boolean transcend = true;
                for (int i = 0; i < 36; i++) {
                    ItemStack s = p.getInventory().getItem(i);
                    if (s.getItem() instanceof RpgArmorItem) {
                        armor += s.getCount();
                        transcend &= "transcend".equals(mmorpg.fabric.gear.ArmorData.of(s).grade());
                    }
                    if (s.getItem() instanceof RpgArmorItem || s.getItem() instanceof mmorpg.fabric.gear.GearCubeItem) p.getInventory().setItem(i, ItemStack.EMPTY);
                }
                check("two transcend armor pieces from two cubes", armor == 2 && transcend && !mmorpg.fabric.gear.GearCubes.opening(p));
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, cubeOff);
                cubeOff = ItemStack.EMPTY;
                run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 15");
                next(p, 3, 20);
            }
            case 3 -> {
                Block altar = BuiltInRegistries.BLOCK.getValue(Mmorpg.rpg("altar_scarecrow_king"));
                if (altar != null) level.setBlockAndUpdate(new BlockPos(-2, y, 5), altar.defaultBlockState());
                SPAWNED.add(Monsters.spawnAt(level, "scarecrow", new Vec3(1.5, y, 6.5), 180F));
                SPAWNED.add(Monsters.spawnAt(level, "draugr", new Vec3(4.5, y, 8.5), 200F));
                SPAWNED.add(Monsters.spawnAt(level, "troll", new Vec3(-3.5, y, 10.5), 160F));
                SPAWNED.add(Monsters.spawnAt(level, "gulon", new Vec3(0.5, y, 12.5), 180F));
                Dummy.spawnDummy(p);
                next(p, 4, 40); // 모델 뼈가 붙고 첫 자세가 갈 때까지
            }
            case 4 -> {
                say(p, "shot 03_world");
                next(p, 5, 40);
            }
            case 5 -> {
                say(p, "cam back");
                next(p, 6, 30);
            }
            case 6 -> {
                say(p, "shot 04_third");
                next(p, 7, 40);
            }
            case 7 -> {
                say(p, "cam first");
                for (net.minecraft.world.entity.Entity e : SPAWNED) if (e != null && !e.isRemoved()) e.discard();
                SPAWNED.clear();
                prepareSkills(p);
                next(p, 8, 30);
            }
            case 8 -> {
                say(p, "key f"); // 일반 → 룬 스킬
                next(p, 9, 30);
            }
            case 9 -> {
                check("rune mode", VanillaInput.mode(p) == VanillaInput.Mode.RUNE);
                check("held slot 9", p.getInventory().getSelectedSlot() == VanillaInput.ANCHOR);
                // 2026-12-23 장비 칸: 장착한 무기가 이미 9번 칸 (옮기지 않음)
                check("equipped weapon in slot 9", p.getInventory().getItem(VanillaInput.ANCHOR).getItem() instanceof RpgWeaponItem);
                say(p, "shot 05_rune_mode");
                next(p, 10, 20);
            }
            case 10 -> {
                say(p, "key 1"); // 룬 스킬 칸 1
                next(p, 11, 12);
            }
            case 11 -> {
                mmorpg.core.Runes.Rune r = mmorpg.fabric.rune.RuneItems.runeOf(mmorpg.fabric.rune.SkillBar.get(p, 0));
                check("rune 1 cast (cooldown)", r != null && mmorpg.fabric.rune.RuneCast.cooldownLeft(p, r) > 0);
                check("held slot still 9", p.getInventory().getSelectedSlot() == VanillaInput.ANCHOR);
                // 2026-12-24 룬 모드 핫바 칸에 남은 초 (사용자 "인벤창에서도 숫자랑 쿨타임 표시해주기")
                long cdl = r == null ? 0 : mmorpg.fabric.rune.RuneCast.cooldownLeft(p, r);
                int shown = VanillaInput.shownSeconds(p, 0);
                log("rune 1 hotbar seconds " + shown + " (cooldown " + cdl + " ticks)");
                check("rune 1 hotbar shows the seconds left", cdl < 40 || shown >= 2);
                say(p, "shot 06_cast");
                next(p, 12, 30);
            }
            case 12 -> {
                say(p, "key f"); // 2026-11-18 룬 → 일반 (직업 스킬 모드는 없앰 — 스킬 키 여섯)
                next(p, 13, 30);
            }
            case 13 -> {
                check("normal mode (F again)", VanillaInput.mode(p) == VanillaInput.Mode.NORMAL);
                // 2026-12-23 장비 칸: 나와도 무기 칸 (9번) 을 든 그대로 · 무기도 9번 칸 그대로
                check("still holding the weapon slot 9", p.getInventory().getSelectedSlot() == mmorpg.fabric.gear.Equipment.SLOT);
                check("weapon stays in slot 9", p.getInventory().getItem(mmorpg.fabric.gear.Equipment.SLOT).getItem() instanceof RpgWeaponItem);
                say(p, "shot 08_normal");
                next(p, 190, 30);
            }
            // 2026-11-18 축복의 길 스킬 키 여섯 (SkillKeys — 진짜 모드 없는 클라이언트의 입력): 우 · Q · ⇧⇧ · ⇧좌 · ⇧우 · ⇧Q
            case 190 -> {
                mmorpg.fabric.job.SkillKeys.reset(p);
                mmorpg.fabric.job.JobSkills.resetCooldowns(p);
                keyMark = mmorpg.fabric.job.SkillKeys.pressedCount(p);
                say(p, "now use"); // 우클릭 (허공)
                next(p, 191, 10);
            }
            case 191 -> {
                check("right click = skill key rmb", mmorpg.fabric.job.SkillKeys.lastKey(p) == mmorpg.fabric.job.SkillKeys.Key.RMB
                        && mmorpg.fabric.job.SkillKeys.pressedCount(p) == keyMark + 1);
                mmorpg.fabric.job.JobSkills.Skill s = mmorpg.fabric.job.JobSkills.skill(p, 0);
                boolean locked = s != null && !s.lock(p).isEmpty();
                check("rmb cast job skill 1 (" + (s == null ? "none" : s.id()) + (locked ? " locked" : "") + ")",
                        s != null && (locked || mmorpg.fabric.job.JobSkills.cooldownLeft(p, s) > 0));
                say(p, "now key q");
                next(p, 192, 10);
            }
            case 192 -> {
                check("q = skill key q (weapon not dropped)", mmorpg.fabric.job.SkillKeys.lastKey(p) == mmorpg.fabric.job.SkillKeys.Key.Q
                        && p.getMainHandItem().getItem() instanceof RpgWeaponItem);
                say(p, "now shift2");
                next(p, 193, 14);
            }
            case 193 -> {
                check("shift twice = skill key ss", mmorpg.fabric.job.SkillKeys.lastKey(p) == mmorpg.fabric.job.SkillKeys.Key.SHIFT2);
                say(p, "now sneak on");
                next(p, 194, 5);
            }
            case 194 -> {
                say(p, "now attack"); // 웅크린 좌클릭
                next(p, 195, 6);
            }
            case 195 -> {
                check("shift + left click = skill key slmb", mmorpg.fabric.job.SkillKeys.lastKey(p) == mmorpg.fabric.job.SkillKeys.Key.SHIFT_LMB);
                say(p, "now use");
                next(p, 196, 6);
            }
            case 196 -> {
                check("shift + right click = skill key srmb", mmorpg.fabric.job.SkillKeys.lastKey(p) == mmorpg.fabric.job.SkillKeys.Key.SHIFT_RMB);
                say(p, "now key q");
                next(p, 197, 6);
            }
            case 197 -> {
                check("shift + q = skill key sq", mmorpg.fabric.job.SkillKeys.lastKey(p) == mmorpg.fabric.job.SkillKeys.Key.SHIFT_Q);
                check("six key presses", mmorpg.fabric.job.SkillKeys.pressedCount(p) == keyMark + 6);
                say(p, "now sneak off");
                say(p, "shot 07_skill_keys"); // HUD 왼쪽 스킬 키 여섯 (재사용 대기 덮개)
                next(p, 160, 30);
            }
            case 160 -> { // 2026-11-08 HUD (VanillaHud): 체력 막대 · 배지 + 알림 줄 (액션바 글자를 가로채서 합침)
                check("hud active (vanilla · survival)", VanillaHud.active(p));
                mmorpg.fabric.Notify.notify(p, "§a시험 알림 §7— 액션바 글자 줄", 80);
                check("notify goes to hud message line", VanillaHud.message(p).contains("시험 알림"));
                // 스킬 칸 HUD (사용자 "스킬 Hud로도"): 룬 1 · 2 재사용 대기 (덮개 · 남은 초) — 룬 재사용과 같은 길 (SkillBarNet.cooldown)
                // 룬 1 · 2 · 3 = 12초 · 6초 · 마지막 1초 (노랑) — 19_hud_msg 사진 (15틱 뒤)
                int[] cds = {240, 120, 32};
                String cdName = null;
                for (int i = 0; i < cds.length; i++) {
                    mmorpg.core.Runes.Rune r = mmorpg.fabric.rune.RuneItems.runeOf(mmorpg.fabric.rune.SkillBar.get(p, i));
                    if (r == null) continue;
                    mmorpg.fabric.rune.SkillBarNet.cooldown(p, r.id(), cds[i], 300);
                    if (cdName == null) cdName = r.id();
                }
                check("skill hud knows rune cooldown", cdName != null && VanillaHud.cooldownLeft(p, cdName) > 0);
                // 남은 초는 칸 아래쪽 가운데 두 글자까지 (CI 42445608056 사진: 가운데 "12" 의 앞 숫자가 키 상자에 가려짐 → 테두리 숫자 그림)
                check("cooldown seconds fit a slot", VanillaHud.secsText(12).equals("12") && VanillaHud.secsText(99).equals("99")
                        && VanillaHud.secsText(100).equals("2m") && VanillaHud.secsText(5000).equals("9m"));
                boolean digits = true;
                for (char c : "0123456789m".toCharArray()) digits &= VanillaHud.hasSkillGlyph("sec_" + c);
                for (char c : "0123456789".toCharArray()) digits &= VanillaHud.hasSkillGlyph("secb_" + c); // 2026-12-24 큰 남은 초
                check("cooldown digit glyphs in skill fonts", digits);
                // 2026-11-18 스킬 키 여섯의 키 그림 · 공용 스킬 그림 (tools/vanilla_hud.py · tools/common_skill_icons.py)
                boolean keyGlyphs = true;
                for (mmorpg.fabric.job.SkillKeys.Key k : mmorpg.fabric.job.SkillKeys.Key.values()) keyGlyphs &= VanillaHud.hasSkillGlyph("key_" + k.id);
                check("skill key label glyphs", keyGlyphs);
                boolean commonGlyphs = true;
                for (String id : mmorpg.core.StatTree.skillDefs().keySet()) commonGlyphs &= VanillaHud.hasSkillGlyph("job:" + VanillaHud.commonIcon(id));
                check("common skill icon glyphs", commonGlyphs);
                next(p, 161, 15);
            }
            case 161 -> {
                say(p, "shot 19_hud_msg");
                next(p, 162, 6); // 체력은 사진 뒤에 바꿈 (지난 판: 같은 틱에 바꿔서 사진에 낮은 체력이 찍힘)
            }
            case 162 -> {
                hpBefore = p.getHealth();
                p.setHealth(p.getMaxHealth() * 0.18F); // 25% 아래 → 빨간 테 깜박임 · 깎인 부분이 잠깐 밝게
                p.setAbsorptionAmount(p.getMaxHealth() * 0.1F);
                next(p, 163, 4);
            }
            case 163 -> {
                say(p, "shot 19b_hud_low");
                next(p, 164, 30);
            }
            case 164 -> {
                say(p, "shot 19c_hud_low_later");
                next(p, 165, 10);
            }
            case 165 -> {
                p.setAbsorptionAmount(0);
                p.setHealth(hpBefore > 0 ? hpBefore : p.getMaxHealth());
                next(p, 16, 20);
            }
            case 16 -> { // 4단계: 상자 창 → 바닐라 상자 메뉴
                formResult = Integer.MIN_VALUE;
                mmorpg.fabric.ui.ChestForm f = new mmorpg.fabric.ui.ChestForm("§6시험 상자 창", 3);
                f.fillRange(0, 9, mmorpg.fabric.ui.Slot.PANE);
                f.set(10, mmorpg.fabric.ui.Slot.of(p.getInventory().getItem(0).copy(), "§f무기 칸").lore("§7설명 한 줄"));
                f.set(12, mmorpg.fabric.ui.Slot.of(mmorpg.fabric.ui.Icon.sprite("icon_check"), "§a확인"));
                f.set(14, mmorpg.fabric.ui.Slot.of(mmorpg.fabric.ui.Icon.sprite("icon_cross"), "§c취소"));
                f.set(16, mmorpg.fabric.ui.Slot.of(mmorpg.fabric.ui.UiIcons.of("gem"), "§a가격 칸").price(1500));
                f.body("§7상자 창 본문 첫 줄\n§7둘째 줄");
                f.show(p, sel -> formResult = sel);
                next(p, 17, 20);
            }
            case 17 -> {
                check("chest form opened as chest menu", p.containerMenu != p.inventoryMenu);
                say(p, "shot 09_chest");
                next(p, 18, 20);
            }
            case 18 -> {
                say(p, "close"); // 상자 메뉴를 닫음 (Esc 와 같은 패킷)
                next(p, 19, 20);
            }
            case 19 -> {
                check("chest closed answers -1", formResult == -1);
                formResult = Integer.MIN_VALUE;
                int id = new mmorpg.fabric.ui.MenuForm("§b시험 버튼 창", "§f본문 글 §7(대화창)").button("첫째").button("둘째").button("셋째")
                        .show(p, sel -> formResult = sel);
                formId = id;
                next(p, 20, 20);
            }
            case 20 -> {
                say(p, "shot 10_menu");
                next(p, 21, 20);
            }
            case 21 -> {
                say(p, "click " + formId + " 1"); // 둘째 단추 (클라이언트가 보내는 것과 같은 패킷)
                next(p, 22, 20);
            }
            case 22 -> {
                check("menu button answers 1", formResult == 1);
                modalResult = null;
                new mmorpg.fabric.ui.ModalForm("§d시험 입력창").label("§7설명 글").text("name", "이름", "입력", "기본값")
                        .dropdown("pick", "고르기", List.of("가", "나", "다"), 1).slider("num", "숫자", 0, 10, 5).toggle("on", "켜기", true)
                        .show(p, map -> modalResult = map);
                formId = mmorpg.fabric.ui.Forms.pendingId(p);
                next(p, 23, 20);
            }
            case 23 -> {
                say(p, "shot 11_modal");
                next(p, 24, 20);
            }
            case 24 -> {
                say(p, "submit " + formId);
                next(p, 25, 20);
            }
            case 25 -> {
                java.util.Map<String, Object> m = modalResult;
                check("modal values " + m, m != null && "abc".equals(m.get("name")) && Integer.valueOf(2).equals(m.get("pick"))
                        && Integer.valueOf(7).equals(m.get("num")) && Boolean.FALSE.equals(m.get("on")));
                next(p, 300, 20);
            }
            case 300 -> { // 2026-12-22 대화 넘김 → 2026-12-23 네모난 대화창 (VanillaTalk — 상자 창: 얼굴 판 · 대사 · 아래 단추, 한 장씩 바로 바뀜)
                // 2026-12-23 진짜 스킨 길 (모장 세션 서버 → 스킨 그림 → 읽기 — 노치 프로필): 305 에서 봄
                rigProfile = null;
                VanillaRig.probeProfile("069a79f444e94726a5befca90e38aaf5").thenAccept(r -> rigProfile = r);
                dialogSel = Integer.MIN_VALUE;
                dialogSent = 0;
                dialogWait = 0;
                // 이름이 메인 NPC (길드장 높새 — 스킨 nopsae) 면 왼쪽 위 네모 얼굴 판에 머리 · 제목 줄은 직함 회색 · 이름 금빛
                mmorpg.fabric.ui.DialogForm.showPages(p, "길드장 높새", "§f모험가 길드에 온 걸 환영한다. 오늘부터 너도 길드의 한 사람이다. 길드의 일은 많지 않다 — "
                        + "§e의뢰판§f을 보고, 할 수 있는 일을 골라, 끝까지 해내면 된다.|지난달에는 항구 창고에 쥐가 들끓었고, 그 전에는 §b서리풀 §f우물이 막혔지. "
                        + "작은 일이라고 우습게 보지 마라. 작은 일을 끝까지 하는 사람에게 큰일이 온다.|의뢰를 받으면 오른쪽 판에 목표가 뜨고, 바닥의 화살표가 "
                        + "갈 곳을 알려 준다. 모르는 것이 있으면 언제든 길드로 와라. 길드 문은 밤에도 열려 있다.||§f둘째 쪽||§f셋째 쪽 (마지막 — 고르기)", "", text -> {
                    dialogSent++;
                    new mmorpg.fabric.ui.DialogForm("길드장 높새", text).choice("§a확인", mmorpg.fabric.ui.DialogForm.OK).show(p, sel -> dialogSel = sel);
                });
                next(p, 301, 20);
            }
            case 301 -> {
                // 2판 (사용자 "저러면 너무 가독성이 떨어지지 않나"): 큰 글자 · 넓은 말 상자 — 첫 쪽 글이 두 장 (문장 끝에서 끊김)
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                check("talk window open with a face", g != null && g.hasFace());
                log("talk p1 lines " + (g == null ? "-" : g.lines()) + " buttons " + (g == null ? "-" : g.buttons()));
                check("talk text: two sheets, first ends a sentence", g != null && g.sheets() == 2 && !g.lines().isEmpty()
                        && g.lines().get(g.lines().size() - 1).strip().endsWith("."));
                say(p, "hover -1");
                say(p, "shot 11b_talk_p1");
                say(p, "slot " + VanillaMenu.idx(9, 3)); // 「다음 ▼」 (같은 대사의 다음 장 — 응답 아님)
                next(p, 320, 8);
            }
            case 320 -> {
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                // 클라이언트는 사진을 찍은 뒤에 누름 — 장이 바뀔 때까지 조금 기다림 (CI 51464206630: 8틱 안에 안 바뀌었음, 다음 확인은 통과)
                if ((g == null || g.sheet() != 1) && talkWait++ < 12) {
                    next(p, 320, 5);
                    return;
                }
                talkWait = 0;
                check("talk sheet 2 of the same page (no answer)", g != null && g.sheet() == 1 && dialogSent == 0);
                say(p, "shot 11b2_talk_p1_sheet2");
                say(p, "slot " + VanillaMenu.idx(9, 3)); // 「다음」 (DialogForm 의 선택지 — 다음 쪽)
                next(p, 302, 8);
            }
            case 302 -> {
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                log("talk p2 lines " + (g == null ? "-" : g.lines()));
                check("talk page 2 in the same window", g != null && g.lines().size() == 1 && g.lines().get(0).contains("둘째"));
                say(p, "shot 11c_talk_p2");
                say(p, "slot " + VanillaMenu.idx(9, 5));
                next(p, 303, 8);
            }
            case 303 -> {
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                check("pages turned one by one (no answer yet)", dialogSel == Integer.MIN_VALUE && dialogSent == 1);
                check("last page shows its choice", g != null && g.buttons().size() == 1 && g.buttons().get(0).contains("확인"));
                say(p, "shot 11d_talk_p3");
                say(p, "slot " + VanillaMenu.idx(9, 1));
                next(p, 304, 10);
            }
            case 304 -> {
                // 클라이언트는 사진을 찍은 뒤에 누름 — 대답이 올 때까지 조금 기다림 (CI 50868988435: 누름과 확인이 같은 초)
                if (dialogSel == Integer.MIN_VALUE && dialogWait++ < 12) {
                    next(p, 304, 5);
                    return;
                }
                check("last page answers ok (" + dialogSel + ")", dialogSel == 0);
                check("talk window closed after the last answer", VanillaTalk.current(p) == null);
                // 2026-12-22 길 안내 막대 · 오른쪽 알림판 (메인 이야기 첫 단계를 받음)
                check("main story quest accepted", mmorpg.fabric.quest.QuestTracker.probeStart(p));
                next(p, 305, 50);
            }
            case 305 -> {
                log("rig skin from a real profile: " + rigProfile);
                check("rig skin: real profile skin fetched and read (" + rigProfile + ")", rigProfile != null && rigProfile.startsWith("ok"));
                String bar = mmorpg.fabric.nav.VanillaNav.text(p);
                java.util.List<String> board = mmorpg.fabric.quest.QuestTracker.lines(p);
                log("guide hint " + bar + " · board " + board);
                // 2026-12-22 2판: 화면 위 길 안내 막대는 없앰 — 화살표 · 거리는 오른쪽 판의 한 줄 (모의 세계에는 갈 곳이 없을 수 있음 — 판 사진은 11i · 11j 에서 고정해 찍음)
                String hintKey = bar == null || bar.isEmpty() ? null : bar.substring(bar.lastIndexOf(' ') + 1);
                if (hintKey != null) check("guide hint on the board", board != null && board.stream().anyMatch(l -> l.contains(hintKey)));
                check("quest board shown", board != null && !board.isEmpty());
                say(p, "shot 11e_guide_bar_board");
                next(p, 330, 10);
            }
            case 330 -> { // 2026-12-23 퀘스트 창 (사용자 "퀘스트 목록창도 우리 UI로 만들고 싶음" — quest.QuestWindow)
                mmorpg.fabric.quest.QuestLog.openQuestLog(p);
                next(p, 331, 20);
            }
            case 331 -> {
                mmorpg.fabric.quest.QuestWindow.Gui g = mmorpg.fabric.quest.QuestWindow.current(p);
                check("quest window open (our UI)", g != null);
                log("quest window titles " + (g == null ? "-" : g.titles()) + " selected " + (g == null ? "-" : g.selected()));
                check("quest window lists the main story quest", g != null && !g.titles().isEmpty());
                say(p, "hover -1");
                say(p, "shot 11e2_quest_window");
                say(p, "hover " + VanillaMenu.idx(1, 4));
                next(p, 335, 8);
            }
            case 335 -> {
                say(p, "shot 11e3_quest_hover");
                say(p, "hover -1");
                say(p, "slot " + VanillaMenu.idx(9, 7)); // 일지
                next(p, 332, 20);
            }
            case 332 -> {
                VanillaTalk.TalkGui t = VanillaTalk.current(p);
                check("quest window → story journal (talk window)", t != null && mmorpg.fabric.quest.QuestWindow.current(p) == null);
                log("journal from quest window buttons " + (t == null ? "-" : t.buttons()));
                say(p, "shot 11e4_quest_journal");
                int rows = t == null ? 1 : Math.min(4, t.buttons().size());
                say(p, "slot " + VanillaMenu.idx(9, 3)); // 마지막 단추 = ◀ 퀘스트 목록
                next(p, 333, 20);
            }
            case 333 -> {
                check("journal back → quest window again", mmorpg.fabric.quest.QuestWindow.current(p) != null);
                say(p, "close"); // Esc
                next(p, 334, 10);
            }
            case 334 -> {
                check("quest window closed with Esc", mmorpg.fabric.quest.QuestWindow.current(p) == null);
                next(p, 336, 10);
            }
            case 336 -> { // 2026-12-24 의뢰 게시판 창 (사용자 "각 거점마다 게시판을 하나씩 … 반복퀘는 게시판에 2개씩만" — quest.BoardWindow)
                // 게시판 의뢰는 1렙부터 (사진첩 사람은 0렙 — CI 51518708303 「locked」) · 뒤에서 되돌림
                boardLevel = p.experienceLevel;
                if (p.experienceLevel < 1) p.setExperienceLevels(1);
                mmorpg.fabric.quest.BoardWindow.open(p, mmorpg.fabric.quest.QuestBoard.board("harvest"), null);
                next(p, 337, 20);
            }
            case 337 -> {
                mmorpg.fabric.quest.BoardWindow.Gui g = mmorpg.fabric.quest.BoardWindow.current(p);
                check("board window open (our UI)", g != null);
                log("board notes " + (g == null ? "-" : g.shownIds()) + " selected " + (g == null ? "-" : g.selected()));
                check("board window shows notes", g != null && !g.shownIds().isEmpty());
                say(p, "hover -1");
                say(p, "shot 11e5_board_window");
                say(p, "hover " + VanillaMenu.idx(0, 1)); // 첫 종이의 그림 칸
                next(p, 338, 8);
            }
            case 338 -> {
                say(p, "shot 11e6_board_hover");
                say(p, "hover -1");
                say(p, "slot " + VanillaMenu.idx(9, 2)); // 받기
                next(p, 339, 15);
            }
            case 339 -> {
                mmorpg.fabric.quest.BoardWindow.Gui g = mmorpg.fabric.quest.BoardWindow.current(p);
                mmorpg.fabric.quest.Quest q = g == null || g.selected() == null ? null : mmorpg.fabric.quest.Quests.getQuest(g.selected());
                String st = q == null ? "-" : mmorpg.fabric.quest.Quests.statusOf(p, q);
                check("board: accept from the window (" + st + ")", st.equals("active") || st.equals("ready"));
                say(p, "hover -1");
                say(p, "shot 11e7_board_accepted");
                say(p, "close");
                // 뒤 단계 (퀘스트 판 · 길 안내) 가 메인 이야기를 보게 받은 의뢰는 내려놓음
                if (q != null) mmorpg.fabric.quest.Quests.abandon(p, q);
                if (boardLevel >= 0 && p.experienceLevel != boardLevel) p.setExperienceLevels(boardLevel);
                next(p, 340, 10);
            }
            case 340 -> { // 2026-12-24 그림 안내서 (사용자 "하나하나 자세히 그림 같은걸로 알려줘야" — quest.HelpBook)
                mmorpg.fabric.quest.HelpBook.open(p, null);
                next(p, 341, 20);
            }
            case 341 -> {
                mmorpg.fabric.quest.HelpBook.Gui g = mmorpg.fabric.quest.HelpBook.current(p);
                check("help book open on the index", g != null && g.pageId().equals("index"));
                say(p, "hover -1");
                say(p, "shot 11e8_book_index");
                say(p, "slot " + VanillaMenu.idx(0, 0)); // 대장간 칸
                next(p, 342, 15);
            }
            case 342 -> {
                mmorpg.fabric.quest.HelpBook.Gui g = mmorpg.fabric.quest.HelpBook.current(p);
                check("help book: index tile → smith page", g != null && g.pageId().equals("smith"));
                say(p, "hover -1");
                say(p, "shot 11e9_book_smith");
                say(p, "slot " + VanillaMenu.idx(9, 1)); // ▶
                next(p, 343, 15);
            }
            case 343 -> {
                mmorpg.fabric.quest.HelpBook.Gui g = mmorpg.fabric.quest.HelpBook.current(p);
                check("help book: ▶ → smith_more page", g != null && g.pageId().equals("smith_more"));
                say(p, "hover -1");
                say(p, "shot 11e10_book_smith_more");
                mmorpg.fabric.quest.HelpBook.open(p, "runes");
                next(p, 344, 12);
            }
            case 344 -> {
                say(p, "shot 11e11_book_runes");
                mmorpg.fabric.quest.HelpBook.open(p, "board");
                next(p, 345, 12);
            }
            case 345 -> {
                say(p, "shot 11e12_book_board");
                mmorpg.fabric.quest.HelpBook.open(p, "boss");
                next(p, 346, 12);
            }
            case 346 -> {
                say(p, "shot 11e13_book_boss");
                say(p, "close");
                next(p, 306, 10);
            }
            case 306 -> {
                // 2026-12-22 이야기 일지 (첫 장 → 지금 장)
                mmorpg.fabric.quest.StoryJournal.open(p);
                next(p, 307, 20);
            }
            case 307 -> {
                // 일지 = 대화창 (선택지가 넷을 넘으면 셋씩 + 다른 선택지) — 첫 선택지 (서장) 를 누름
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                log("journal buttons " + (g == null ? "-" : g.buttons()));
                say(p, "hover -1");
                say(p, "shot 11f_journal");
                int rows = g == null ? 1 : Math.min(4, g.buttons().size());
                say(p, "slot " + VanillaMenu.idx(10 - rows, 2));
                next(p, 308, 20);
            }
            case 308 -> {
                say(p, "screen");
                say(p, "shot 11g_journal_chapter");
                next(p, 309, 6);
            }
            case 309 -> {
                mmorpg.fabric.ui.Forms.close(p); // 기다리던 일지 창을 치우고 대화창도 닫음
                check("face item for a story NPC", mmorpg.fabric.npc.Portraits.face(p, "길드장 높새") != null);
                // 2026-12-23 얼굴 없는 안내 대화창: 넘치는 글 (다음 ▼ — 응답 아님) · 선택지 여섯 (셋씩 + 다른 선택지 ▶) · Esc = 닫기 (-1)
                talkSel = Integer.MIN_VALUE;
                StringBuilder sb = new StringBuilder("§7항구 게시판에 붙은 안내문.§f\n");
                for (int i = 1; i <= 9; i++) {
                    sb.append("§e").append(i).append(".§f 배는 해가 뜰 때와 질 때 떠난다. 짐은 두 상자까지, 살아 있는 짐승은 우리에 넣어 싣는다. 뱃삯은 내릴 때 은화로 낸다.\n");
                }
                mmorpg.fabric.ui.DialogForm f = new mmorpg.fabric.ui.DialogForm("§6항구 안내", sb.toString());
                for (String o : new String[] {"수확의 섬", "숲의 섬", "광산의 섬", "얼음 섬", "화산 섬", "돌아가기"}) f.choice("§f" + o, mmorpg.fabric.ui.DialogForm.NEXT);
                f.show(p, sel -> talkSel = sel);
                dialogWait = 0;
                next(p, 310, 20);
            }
            case 310 -> {
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                check("long talk: no face, several sheets", g != null && !g.hasFace() && g.sheets() >= 2);
                log("long talk sheets " + (g == null ? "-" : g.sheets()) + " lines " + (g == null ? "-" : g.lines()));
                say(p, "hover -1");
                say(p, "shot 11h_talk_long");
                next(p, 319, 4);
            }
            case 319 -> { // 다음 ▼ 를 한 번씩 (마지막 장까지 — 응답 아님)
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                if (g != null && g.sheet() < g.sheets() - 1 && dialogWait++ < 40) {
                    say(p, "slot " + VanillaMenu.idx(9, 4));
                    next(p, 319, 6);
                    return;
                }
                next(p, 316, 6);
            }
            case 316 -> {
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                check("long talk: last sheet with 3 choices + more", g != null && g.sheet() == g.sheets() - 1 && g.buttons().size() == 4
                        && talkSel == Integer.MIN_VALUE);
                log("long talk last buttons " + (g == null ? "-" : g.buttons()));
                say(p, "shot 11h2_talk_choices");
                say(p, "slot " + VanillaMenu.idx(9, 6)); // 다른 선택지 ▶
                next(p, 317, 10);
            }
            case 317 -> {
                VanillaTalk.TalkGui g = VanillaTalk.current(p);
                check("long talk: second choice page", g != null && g.buttons().size() == 4 && g.buttons().get(0).contains("얼음"));
                say(p, "shot 11h3_talk_more");
                say(p, "close"); // Esc
                next(p, 318, 10);
            }
            case 318 -> {
                check("long talk: Esc answers -1 (" + talkSel + ")", talkSel == -1 && VanillaTalk.current(p) == null);
                next(p, 311, 4);
            }
            case 311 -> {
                VanillaForms.close(p);
                // 2026-12-22 오른쪽 퀘스트 판 (그림 UI — 사용자 "오른쪽 퀘스트 표시 좀 더 세련되게"): 화살표 · 거리 · 높이 줄
                mmorpg.fabric.nav.VanillaNav.probePin(p, new mmorpg.fabric.nav.VanillaNav.Hint(1, "37m", "▲8", false, ""));
                next(p, 312, 20);
            }
            case 312 -> {
                java.util.List<String> board = mmorpg.fabric.quest.QuestTracker.lines(p);
                log("quest panel " + board);
                check("quest panel nav row", board != null && board.stream().anyMatch(l -> l.contains("37m") && l.contains("▲8")));
                say(p, "shot 11i_quest_panel_nav");
                next(p, 313, 10);
            }
            case 313 -> {
                mmorpg.fabric.nav.VanillaNav.probePin(p, new mmorpg.fabric.nav.VanillaNav.Hint(-1, "", "", true, "여기!"));
                next(p, 314, 20);
            }
            case 314 -> {
                java.util.List<String> board = mmorpg.fabric.quest.QuestTracker.lines(p);
                check("quest panel arrived row", board != null && board.stream().anyMatch(l -> l.contains("도착")));
                say(p, "shot 11j_quest_panel_here");
                next(p, 315, 10);
            }
            case 315 -> {
                mmorpg.fabric.nav.VanillaNav.probePin(p, null);
                next(p, 26, 10);
            }
            case 26 -> { // 4b: 메뉴 (Shift + F — VanillaMenu)
                p.setExperienceLevels(60);
                wearSet(p);
                mmorpg.fabric.RpgPlayers.addPoints(p, 10);
                // 2026-11-08 총 스펙 · 전투력은 든 무기로 셈 → 쓸 수 있는 가장 높은 칼 (+7) 을 손 칸 (핫바 1) 에
                RpgWeaponItem usable = null;
                for (RpgWeaponItem w : RpgItems.WEAPONS) {
                    if (!w.weapon().type().equals("sword") || !mmorpg.fabric.RpgCombat.levelLackOf(p, w.weapon()).isEmpty()) continue;
                    if (usable == null || w.weapon().level() > usable.weapon().level()
                            || w.weapon().level() == usable.weapon().level() && w.weapon().gradeIndex() > usable.weapon().gradeIndex()) usable = w;
                }
                if (usable != null) {
                    ItemStack sword = new ItemStack(usable);
                    mmorpg.fabric.gear.WeaponEnhance.write(sword, 7);
                    equipHeld(p, sword);
                    log("held sword " + usable.weapon().id() + " +7");
                }
                if (mmorpg.fabric.rune.RuneItems.TICKET != null) p.getInventory().setItem(20, new ItemStack(mmorpg.fabric.rune.RuneItems.TICKET, 12));
                Item art = lowestArtifact();
                if (art != null) p.getInventory().setItem(22, new ItemStack(art));
                say(p, "shift on");
                next(p, 27, 10);
            }
            case 27 -> {
                say(p, "key f"); // Shift + F → 메뉴
                next(p, 28, 15);
            }
            case 28 -> {
                say(p, "shift off");
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("shift+F opens menu home", g != null && g.page == VanillaMenu.Page.HOME && p.containerMenu != p.inventoryMenu);
                check("still normal mode", VanillaInput.mode(p) == VanillaInput.Mode.NORMAL);
                statsMenu = p.containerMenu;
                say(p, "shot 12_menu_home");
                next(p, 29, 20);
            }
            case 29 -> {
                say(p, "slot " + VanillaMenu.idx(0, 2)); // 위 탭 = 스탯
                next(p, 30, 15);
            }
            case 30 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("stats tab (same menu)", g != null && g.page == VanillaMenu.Page.STATS && p.containerMenu == statsMenu);
                strBefore = mmorpg.fabric.RpgData.of(p).str();
                pointBefore = mmorpg.fabric.RpgData.of(p).point();
                say(p, "hover " + VanillaMenu.idx(2, 1)); // 힘 그림 위에 마우스 (설명 상자 모양 rpg:menu)
                next(p, 104, 10);
            }
            case 104 -> {
                // 2026-11-08 힘 설명: 피해 % 대신 공격력 +n (기준 무기 — 총 스펙과 같은 무기), "장비 · 버프" 줄은 그대로
                String tip = tipText(p, 2, 1);
                check("str tooltip shows attack +n, not damage % (" + tip.replace('\n', '|') + ")", tip.contains("공격력 +") && !tip.contains("피해 +"));
                say(p, "shot 13_stats");
                next(p, 105, 10);
            }
            case 105 -> {
                say(p, "hover -1");
                next(p, 31, 10);
            }
            case 31 -> {
                say(p, "slot " + VanillaMenu.idx(2, 1)); // 힘 그림 좌클릭 (+1)
                next(p, 32, 15);
            }
            case 32 -> {
                mmorpg.fabric.RpgData d = mmorpg.fabric.RpgData.of(p);
                check("str +1 (left click)", d.str() == strBefore + 1 && d.point() == pointBefore - 1);
                say(p, "shiftslot " + VanillaMenu.idx(3, 1)); // 힘 기둥 값 Shift + 좌클릭 (+5)
                next(p, 33, 15);
            }
            case 33 -> {
                mmorpg.fabric.RpgData d = mmorpg.fabric.RpgData.of(p);
                check("str +5 (shift left click)", d.str() == strBefore + 6 && d.point() == pointBefore - 6);
                check("menu still open (same menu)", p.containerMenu == statsMenu);
                say(p, "shot 13b_stats_after");
                next(p, 100, 20);
            }
            case 100 -> {
                say(p, "slot " + VanillaMenu.idx(5, 4)); // 가운데 아래 스탯 트리 단추
                next(p, 101, 15);
            }
            case 101 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("stat tree page from stats button", g != null && g.page == VanillaMenu.Page.TREE && p.containerMenu == statsMenu);
                check("stat tree view shows the first fork (top)", g != null && g.treeTop == 0); // 2026-11-18 축복의 길: 첫 갈래 = 칸 1 (줄 3)
                say(p, "shot 13c_tree");
                next(p, 102, 20);
            }
            case 102 -> {
                say(p, "slot " + VanillaMenu.idx(3, VanillaTree.LEFT)); // 첫 갈래 왼쪽 길 (칸 1 · 줄 3 — 첫 누름 = 고르기)
                next(p, 103, 15);
            }
            case 103 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("stat tree node selected (not picked yet)", g != null && g.treeSel == VanillaTree.code(1, 0)
                        && mmorpg.fabric.stattree.StatTrees.state(p).picksOf(g.treeStat).isEmpty());
                say(p, "slot " + VanillaMenu.idx(3, VanillaTree.LEFT)); // 한 번 더 = 갈래를 고름
                next(p, 106, 15);
            }
            case 106 -> {
                String st = VanillaMenu.current(p) == null ? "str" : VanillaMenu.current(p).treeStat;
                check("stat tree fork picked (second click)", !mmorpg.fabric.stattree.StatTrees.state(p).picksOf(st).isEmpty());
                say(p, "shot 13d_tree_pick");
                next(p, 107, 15);
            }
            case 107 -> {
                say(p, "slot " + VanillaMenu.idx(VanillaTree.DOWN[0], VanillaTree.DOWN[1])); // 방향 키 ▼ (아래 판 가운데)
                next(p, 108, 15);
            }
            case 108 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("stat tree scrolled down (D-pad)", g != null && g.treeTop == 2);
                say(p, "shot 13e_tree_down");
                next(p, 109, 15);
            }
            case 109 -> {
                say(p, "slot " + VanillaMenu.idx(9, 6)); // 합계 탭 (Σ)
                next(p, 110, 15);
            }
            case 110 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("stat tree sum tab", g != null && VanillaTree.SUM.equals(g.treeStat));
                say(p, "shot 13f_tree_sum");
                next(p, 34, 20);
            }
            case 34 -> {
                say(p, "slot " + VanillaMenu.idx(0, 6)); // 위 탭 = 스킬
                next(p, 35, 15);
            }
            case 35 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("skills tab", g != null && g.page == VanillaMenu.Page.SKILLS);
                say(p, "shot 14_skills");
                movedRune = mmorpg.fabric.rune.SkillBar.get(p, 0).copy();
                next(p, 36, 20);
            }
            case 36 -> {
                say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.RUNE_ROW, 0)); // 룬 칸 1 고르기
                next(p, 37, 15);
            }
            case 37 -> {
                say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.RUNE_ROW, 5)); // 룬 칸 6 (비어 있음) 으로 옮기기
                next(p, 38, 15);
            }
            case 38 -> {
                check("rune moved 1 -> 6", mmorpg.fabric.rune.SkillBar.get(p, 0).isEmpty()
                        && ItemStack.isSameItem(mmorpg.fabric.rune.SkillBar.get(p, 5), movedRune) && !movedRune.isEmpty());
                bagRunes = countRunes(p);
                say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.RUNE_ROW, 5)); // 룬 칸 6 고르기
                next(p, 39, 15);
            }
            case 39 -> {
                say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.RUNE_ROW, 8)); // 빼기
                next(p, 40, 15);
            }
            case 40 -> {
                check("rune removed to bag", mmorpg.fabric.rune.SkillBar.get(p, 5).isEmpty() && countRunes(p) == bagRunes + 1);
                bagSlot = -1;
                for (int i = 0; i < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; i++) {
                    if (ItemStack.isSameItem(p.getInventory().getItem(i), movedRune)) bagSlot = i;
                }
                emptyCell = VanillaSkillBar.firstEmptyShown(p);
                say(p, "slot " + VanillaMenu.invIndex(Math.max(0, bagSlot))); // 2026-12-24 가방의 그 룬 좌클릭 = 첫 빈 칸에 바로 넣기
                next(p, 41, 15);
            }
            case 41 -> {
                check("bag rune left-click equips to the first empty cell", bagSlot >= 0 && emptyCell >= 0
                        && ItemStack.isSameItem(mmorpg.fabric.rune.SkillBar.get(p, emptyCell), movedRune));
                if (emptyCell != 0) say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.RUNE_ROW, emptyCell)); // 그 칸을 고르고
                next(p, emptyCell != 0 ? 1043 : 42, 15);
            }
            case 1043 -> {
                say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.RUNE_ROW, 0)); // 룬 칸 1 로 옮기기
                next(p, 42, 15);
            }
            case 42 -> {
                check("bag rune equipped to 1", bagSlot >= 0 && ItemStack.isSameItem(mmorpg.fabric.rune.SkillBar.get(p, 0), movedRune));
                say(p, "shot 14b_skills_after");
                mmorpg.fabric.job.SkillKeys.reset(p);
                next(p, 187, 20);
            }
            // 2026-11-18 스킬 키 끼우기 (메뉴 스킬 쪽 — 가진 스킬 줄 → 키 칸): 직업 1 을 ⇧좌 로 (우에서 옮겨 옴)
            case 187 -> {
                say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.OWN_ROW, 0)); // 가진 스킬 — 직업 1
                next(p, 188, 12);
            }
            case 188 -> {
                say(p, "slot " + VanillaMenu.idx(VanillaSkillBar.KEY_ROW, 2)); // 키 칸 — ⇧좌
                next(p, 189, 12);
            }
            case 189 -> {
                check("menu binds job 1 to shift+left (moved from rmb)", "j1".equals(mmorpg.fabric.job.SkillKeys.bound(p, mmorpg.fabric.job.SkillKeys.Key.SHIFT_LMB))
                        && mmorpg.fabric.job.SkillKeys.bound(p, mmorpg.fabric.job.SkillKeys.Key.RMB).isEmpty());
                say(p, "shot 14c_skill_keys");
                mmorpg.fabric.job.SkillKeys.reset(p);
                next(p, 43, 20);
            }
            case 43 -> {
                say(p, "slot " + VanillaMenu.idx(0, 4)); // 위 탭 = 장비
                next(p, 44, 15);
            }
            case 44 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("equip tab", g != null && g.page == VanillaMenu.Page.EQUIP);
                helmet = p.getItemBySlot(EquipmentSlot.HEAD).copy();
                check("wearing helmet", !helmet.isEmpty());
                say(p, "shot 15_equip");
                next(p, 140, 20);
            }
            case 140 -> {
                say(p, "hover " + VanillaMenu.idx(5, 0)); // 왼쪽 아래 정보 단추 = 총 스펙 (2026-11-08)
                next(p, 141, 10);
            }
            case 141 -> {
                mmorpg.fabric.CombatPowers.Sheet c = mmorpg.fabric.CombatPowers.of(p);
                String tip = tipText(p, 5, 0);
                check("total spec tooltip (" + tip.replace('\n', '|') + ")", c.cp() > 0 && tip.contains("총 스펙")
                        && tip.contains("전투력 " + VanillaGui.commas(c.cp())) && tip.contains("공격력 ") && tip.contains("최대 체력 "));
                // 2026-12-23 장비 칸: 장착한 무기 (핫바 9번) 로 셈 — 다른 칸을 들어도 전투력이 그대로 (사용자 "그냥 무기 들면 갑자기 공격력이 1만씩 튀는데"),
                // 잠깐 걸리는 룬 버프는 뺌
                mmorpg.core.Weapon held = mmorpg.fabric.RpgCombat.weaponOf(mmorpg.fabric.gear.Equipment.weaponStack(p));
                int sel = p.getInventory().getSelectedSlot();
                int bare = -1;
                for (int i = 0; i < 9 && bare < 0; i++) if (mmorpg.fabric.RpgCombat.weaponOf(p.getInventory().getItem(i)) == null) bare = i;
                p.getInventory().setSelectedSlot(Math.max(0, bare));
                long other = mmorpg.fabric.CombatPowers.of(p).cp();
                p.getInventory().setSelectedSlot(sel);
                check("combat power follows the equipped weapon, not the held slot (" + (held == null ? "-" : held.id()) + " " + c.cp() + " / holding slot " + bare
                        + " " + other + ")", held != null && c.weapon() != null && c.weapon().id().equals(held.id()) && bare >= 0 && other == c.cp());
                mmorpg.fabric.RpgStats.setBuff(p, 0.2);
                long buffed = mmorpg.fabric.CombatPowers.of(p).cp();
                mmorpg.fabric.RpgStats.setBuff(p, 0);
                check("combat power ignores rune buff (" + c.cp() + " / " + buffed + ")", buffed == c.cp());
                log("combat power " + c.cp() + " weapon " + (c.weapon() == null ? "-" : c.weapon().id() + " +" + c.enh() + (c.usable() ? "" : " (lack)")) + " spec " + c.spec());
                say(p, "shot 15c_equip_spec");
                next(p, 142, 10);
            }
            case 142 -> {
                say(p, "hover " + VanillaMenu.idx(5, 3)); // 든 무기 칸 — 무기 설명 (2026-11-08 공격력 · 1당 공격력, % 없음)
                next(p, 143, 10);
            }
            case 143 -> {
                say(p, "shot 15d_equip_weapon");
                next(p, 144, 10);
            }
            case 144 -> {
                say(p, "hover -1");
                next(p, 1441, 10);
            }
            // 2026-12-23 사용자 "무기 제작시 품질에 따라 주옵션의 % 나 스탯이 달라짐" · "모든 부옵션도 랜덤한 %" · "룬 … 거래 제안 … 2회": 가방 마지막 칸에 품질 73% 레바테인
            // 검 (부옵션마다 굴림 %) → 설명 사진, 그다음 처음 뽑은 룬 (거래 2회 남음 · 주인) → 설명 사진, 칸을 되돌림
            case 1441 -> {
                tipKeep = p.getInventory().getItem(TIP_SLOT).copy();
                ItemStack w = mmorpg.fabric.gear.WeaponData.setQuality(new ItemStack(BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("sword_laevateinn_l60"))), 0.73);
                check("quality stamped (73%)", Math.abs(mmorpg.fabric.gear.WeaponData.quality(w) - 0.73) < 1e-9);
                p.getInventory().setItem(TIP_SLOT, w);
                next(p, 1442, 15);
            }
            case 1442, 1445 -> {
                say(p, "hover " + VanillaMenu.invIndex(TIP_SLOT));
                next(p, step + 1, 10);
            }
            case 1443 -> {
                say(p, "shot 15e_weapon_quality");
                next(p, 1444, 10);
            }
            case 1444 -> {
                say(p, "hover -1");
                ItemStack r = mmorpg.fabric.rune.RuneTrade.fresh(mmorpg.fabric.rune.RuneItems.stack("crosscut", "common"), p);
                check("fresh rune: 2 trades · owner", mmorpg.fabric.rune.RuneTrade.trades(r) == mmorpg.fabric.rune.RuneTrade.DEFAULT
                        && p.getUUID().equals(mmorpg.fabric.rune.RuneTrade.owner(r)));
                p.getInventory().setItem(TIP_SLOT, r);
                next(p, 1445, 15);
            }
            case 1446 -> {
                say(p, "shot 15f_rune_trade");
                next(p, 1447, 10);
            }
            case 1447 -> {
                say(p, "hover -1");
                p.getInventory().setItem(TIP_SLOT, tipKeep);
                tipKeep = ItemStack.EMPTY;
                next(p, 45, 10);
            }
            case 45 -> {
                say(p, "slot " + VanillaMenu.idx(1, 0)); // 투구 칸 → 가방으로
                next(p, 46, 15);
            }
            case 46 -> {
                int at = -1;
                for (int i = 0; i < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; i++) {
                    if (!helmet.isEmpty() && ItemStack.isSameItem(p.getInventory().getItem(i), helmet)) at = i;
                }
                check("helmet taken off to bag", p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && at >= 0);
                say(p, "slot " + VanillaMenu.invIndex(Math.max(0, at))); // 가방의 투구 → 다시 끼기
                next(p, 47, 15);
            }
            case 47 -> {
                check("helmet worn again from bag", ItemStack.isSameItem(p.getItemBySlot(EquipmentSlot.HEAD), helmet));
                artBefore = mmorpg.fabric.artifact.ArtifactSystem.worn(p);
                say(p, "slot " + VanillaMenu.invIndex(22)); // 가방의 아티팩트 → 끼기
                next(p, 48, 15);
            }
            case 48 -> {
                check("artifact equipped from bag", mmorpg.fabric.artifact.ArtifactSystem.worn(p) == artBefore + 1);
                say(p, "shot 15b_equip_after");
                next(p, 4801, 20);
            }
            case 4801 -> {
                // 2026-12-23 장비 칸 (사용자 "무기도 방어구처럼 장착하는 형식으로"): 가방의 무기를 메뉴에서 누르면 무기 칸 (핫바 9번) 에 끼고 예전 무기는 그 가방 칸으로.
                // 2026-12-23 직업 무기만 (사용자 "해당하는 직업이 아니면 해당 무기를 못 장착하고 … 해당하는 무기가 아닙니다"): 검사가 활을 누르면 거절 · 다른 칼은 낌
                weaponBefore = p.getInventory().getItem(mmorpg.fabric.gear.Equipment.SLOT).copy();
                mmorpg.core.Weapon held = mmorpg.fabric.RpgCombat.weaponOf(weaponBefore);
                RpgWeaponItem bow = null, alt = null;
                for (RpgWeaponItem w : RpgItems.WEAPONS) {
                    if (!mmorpg.fabric.RpgCombat.levelLackOf(p, w.weapon()).isEmpty()) continue;
                    if (w.weapon().type().equals("bow") && (bow == null || w.weapon().level() > bow.weapon().level())) bow = w;
                    if (held != null && w.weapon().type().equals(held.type()) && !w.weapon().id().equals(held.id())
                            && (alt == null || w.weapon().level() > alt.weapon().level())) alt = w;
                }
                swapAt = -1;
                swapAt2 = -1;
                for (int i = 9; i < 36 && swapAt2 < 0; i++) {
                    if (!p.getInventory().getItem(i).isEmpty()) continue;
                    if (swapAt < 0) swapAt = i;
                    else swapAt2 = i;
                }
                altId = alt == null ? "" : alt.weapon().id();
                check("equip lock applies to the vanilla probe", mmorpg.fabric.gear.Equipment.locked(p) && !weaponBefore.isEmpty());
                check("job weapon rule: " + (mmorpg.fabric.job.JobSystem.job(p) == null ? "-" : mmorpg.fabric.job.JobSystem.job(p).id()) + " may not use a bow · may use another " + (held == null ? "-" : held.type()),
                        bow != null && !mmorpg.fabric.job.JobSystem.weaponAllowed(p, bow.weapon()) && alt != null && mmorpg.fabric.job.JobSystem.weaponAllowed(p, alt.weapon()));
                if (bow != null && swapAt >= 0) p.getInventory().setItem(swapAt, new ItemStack(bow));
                if (alt != null && swapAt2 >= 0) p.getInventory().setItem(swapAt2, new ItemStack(alt));
                next(p, 4802, 12); // 메뉴의 가방 그림은 5틱마다 맞춤
            }
            case 4802 -> {
                say(p, "slot " + VanillaMenu.invIndex(Math.max(9, swapAt))); // 활 → 거절
                next(p, 48021, 15);
            }
            case 48021 -> {
                net.minecraft.world.entity.player.Inventory inv = p.getInventory();
                mmorpg.core.Weapon bowLeft = mmorpg.fabric.RpgCombat.weaponOf(inv.getItem(Math.max(9, swapAt)));
                check("wrong job weapon refused (bow stays in the bag · weapon unchanged)", bowLeft != null && bowLeft.type().equals("bow")
                        && ItemStack.isSameItemSameComponents(inv.getItem(mmorpg.fabric.gear.Equipment.SLOT), weaponBefore));
                log("wrong weapon text: " + mmorpg.fabric.job.JobSystem.wrongWeaponText(p));
                say(p, "shot 15e_equip_wrong_weapon");
                next(p, 48022, 10);
            }
            case 48022 -> {
                say(p, "slot " + VanillaMenu.invIndex(Math.max(9, swapAt2))); // 다른 칼 → 낌
                next(p, 4803, 15);
            }
            case 4803 -> {
                net.minecraft.world.entity.player.Inventory inv = p.getInventory();
                mmorpg.core.Weapon now = mmorpg.fabric.RpgCombat.weaponOf(inv.getItem(mmorpg.fabric.gear.Equipment.SLOT));
                check("weapon equipped from the menu (slot 9 = the other job weapon · old weapon to the bag · slot 9 held)", now != null && now.id().equals(altId)
                        && swapAt2 >= 0 && ItemStack.isSameItemSameComponents(inv.getItem(swapAt2), weaponBefore) && inv.getSelectedSlot() == mmorpg.fabric.gear.Equipment.SLOT);
                mmorpg.fabric.CombatPowers.Sheet c = mmorpg.fabric.CombatPowers.of(p);
                check("total spec follows the equipped weapon", c.weapon() != null && c.weapon().id().equals(altId));
                say(p, "shot 15e_equip_weapon_swap");
                next(p, 4804, 20);
            }
            case 4804 -> {
                say(p, "slot " + VanillaMenu.invIndex(Math.max(9, swapAt2))); // 다시 처음 무기로
                next(p, 4805, 15);
            }
            case 4805 -> {
                check("weapon swapped back", ItemStack.isSameItemSameComponents(p.getInventory().getItem(mmorpg.fabric.gear.Equipment.SLOT), weaponBefore));
                if (swapAt >= 0) p.getInventory().setItem(swapAt, ItemStack.EMPTY);
                if (swapAt2 >= 0) p.getInventory().setItem(swapAt2, ItemStack.EMPTY);
                say(p, "close");
                next(p, 4806, 15);
            }
            case 4806 -> {
                say(p, "invopen"); // 바닐라 가방 화면 (E)
                next(p, 4807, 20);
            }
            case 4807 -> {
                say(p, "slot 44"); // 가방 화면의 핫바 9번 칸 (무기 칸) 을 집어 봄
                next(p, 4808, 12);
            }
            case 4808 -> {
                check("weapon slot locked in the inventory screen", ItemStack.isSameItemSameComponents(p.getInventory().getItem(mmorpg.fabric.gear.Equipment.SLOT),
                        weaponBefore) && p.containerMenu.getCarried().isEmpty());
                say(p, "slot 5"); // 투구 칸을 집어 봄
                next(p, 4809, 12);
            }
            case 4809 -> {
                check("armor slots locked in the inventory screen", ItemStack.isSameItem(p.getItemBySlot(EquipmentSlot.HEAD), helmet) && p.containerMenu.getCarried().isEmpty());
                say(p, "shot 15f_inv_locked");
                next(p, 4810, 12);
            }
            case 4810 -> {
                // 2026-12-23 운영자 장비 꺼내기 창 (사용자 "장비 꺼내는거는 명령어 치면 ui로" · "룬하고 무기랑 아티팩트 장신구도") — 명령어로 엶 (진짜 서버 · 모드 없는 클라이언트).
                // 가방을 적어 두고 끝에 되돌림
                net.minecraft.world.entity.player.Inventory inv = p.getInventory();
                gearSnap = new ItemStack[36];
                for (int i = 0; i < 36; i++) gearSnap[i] = inv.getItem(i).copy();
                gearSel = inv.getSelectedSlot();
                mmorpg.fabric.gear.GearAdmin.State st = mmorpg.fabric.gear.GearAdmin.state(p);
                st.page = mmorpg.fabric.gear.GearAdmin.Page.HOME;
                st.subs = mmorpg.fabric.gear.GearAdmin.Subs.RANDOM;
                st.enh = 0;
                adminCommand(p, "장비꺼내기");
                next(p, 4811, 20);
            }
            case 4811 -> {
                check("gear box opens from the command (6-row chest)", p.containerMenu != p.inventoryMenu && mmorpg.fabric.ui.Forms.pending(p)
                        && p.containerMenu.slots.size() >= 54);
                say(p, "hover -1");
                say(p, "shot 15g_gearbox_home");
                next(p, 4812, 20);
            }
            case 4812 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.HOME_WEAPONS);
                next(p, 4813, 15);
            }
            case 4813 -> {
                check("gear box: weapon concepts page", mmorpg.fabric.gear.GearAdmin.state(p).page == mmorpg.fabric.gear.GearAdmin.Page.WEAPONS);
                say(p, "hover -1");
                say(p, "shot 15h_gearbox_weapons");
                next(p, 4814, 20);
            }
            case 4814 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.conceptSlot("laevateinn"));
                next(p, 4815, 15);
            }
            case 4815 -> {
                mmorpg.fabric.gear.GearAdmin.State st = mmorpg.fabric.gear.GearAdmin.state(p);
                check("gear box: laevateinn page (level tabs · types at Lv.60)", st.page == mmorpg.fabric.gear.GearAdmin.Page.CONCEPT && "laevateinn".equals(st.concept)
                        && st.level == 60);
                gearSwords = laevateinn(p).size();
                say(p, "hover -1");
                say(p, "shot 15i_gearbox_concept");
                next(p, 4816, 20);
            }
            case 4816 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.weaponSlot("laevateinn", "sword"));
                next(p, 4817, 15);
            }
            case 4817 -> {
                List<ItemStack> swords = laevateinn(p);
                check("gear box: a click gives a rolled laevateinn sword · the box stays open", swords.size() == gearSwords + 1
                        && mmorpg.fabric.gear.WeaponData.subs(swords.get(swords.size() - 1)).size() == 3 && mmorpg.fabric.ui.Forms.pending(p)); // 2026-12-31 영웅 — 부옵션 셋
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // 컨셉 → 무기
                next(p, 4818, 12);
            }
            case 4818 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // 무기 → 처음
                next(p, 4819, 12);
            }
            case 4819 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.HOME_ARMOR);
                next(p, 4820, 12);
            }
            case 4820 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.islandSlot("frost"));
                next(p, 4821, 15);
            }
            case 4821 -> {
                mmorpg.fabric.gear.GearAdmin.State st = mmorpg.fabric.gear.GearAdmin.state(p);
                check("gear box: island page (grades × sets)", st.page == mmorpg.fabric.gear.GearAdmin.Page.ISLAND && "frost".equals(st.island));
                say(p, "hover -1");
                say(p, "shot 15j_gearbox_island");
                next(p, 4822, 20);
            }
            case 4822 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.setSlot("frost", mmorpg.core.ArmorGear.sets("frost", "transcend").get(0)));
                next(p, 4823, 15);
            }
            case 4823 -> {
                check("gear box: set page", mmorpg.fabric.gear.GearAdmin.state(p).page == mmorpg.fabric.gear.GearAdmin.Page.SET);
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.SET_ALL);
                next(p, 4824, 15);
            }
            case 4824 -> {
                String set = mmorpg.core.ArmorGear.sets("frost", "transcend").get(0);
                int pieces = 0;
                for (int i = 0; i < 36; i++) {
                    ItemStack it = p.getInventory().getItem(i);
                    if (it.getItem() instanceof mmorpg.fabric.gear.RpgArmorItem a && a.def().island().equals("frost") && a.def().concept().equals(set)
                            && mmorpg.fabric.gear.ArmorData.of(it).subs().size() == 4) pieces++;
                }
                check("gear box: whole transcend set (four pieces · four subs each)", pieces == 4);
                say(p, "hover " + mmorpg.fabric.gear.GearAdmin.pieceSlot("chest")); // 창 안의 부위 설명
                next(p, 4825, 10);
            }
            case 4825 -> {
                say(p, "shot 15k_gearbox_set");
                next(p, 4826, 20);
            }
            case 4826 -> {
                say(p, "hover -1");
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // 세트 → 섬
                next(p, 4827, 12);
            }
            case 4827 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // 섬 → 섬 고르기
                next(p, 4828, 12);
            }
            case 4828 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // → 처음
                next(p, 4829, 12);
            }
            case 4829 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.HOME_RUNES);
                next(p, 4830, 15);
            }
            case 4830 -> {
                check("gear box: rune page", mmorpg.fabric.gear.GearAdmin.state(p).page == mmorpg.fabric.gear.GearAdmin.Page.RUNES);
                say(p, "hover -1");
                say(p, "shot 15l_gearbox_runes");
                next(p, 4831, 20);
            }
            case 4831 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // 룬 → 처음
                next(p, 4832, 12);
            }
            case 4832 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.HOME_RELICS);
                next(p, 4833, 15);
            }
            case 4833 -> {
                check("gear box: artifact page", mmorpg.fabric.gear.GearAdmin.state(p).page == mmorpg.fabric.gear.GearAdmin.Page.RELICS);
                say(p, "hover -1");
                say(p, "shot 15m_gearbox_artifacts");
                next(p, 4834, 20);
            }
            case 4834 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // → 처음
                next(p, 4835, 12);
            }
            case 4835 -> {
                say(p, "slot " + mmorpg.fabric.gear.GearAdmin.BACK); // 처음 쪽의 닫기
                next(p, 4836, 15);
            }
            case 4836 -> {
                check("gear box: close button closes", p.containerMenu == p.inventoryMenu && !mmorpg.fabric.ui.Forms.pending(p));
                // /부옵션: 받은 레바테인 검을 핫바 1번에 들고 (장착한 무기는 그대로)
                net.minecraft.world.entity.player.Inventory inv = p.getInventory();
                List<ItemStack> swords = laevateinn(p);
                ItemStack sword = swords.isEmpty() ? ItemStack.EMPTY : swords.get(swords.size() - 1);
                for (int i = 0; i < 36; i++) if (i != mmorpg.fabric.gear.Equipment.SLOT && inv.getItem(i) == sword) inv.setItem(i, ItemStack.EMPTY);
                inv.setItem(0, sword);
                inv.setSelectedSlot(0);
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(0));
                adminCommand(p, "부옵션 비우기");
                adminCommand(p, "부옵션 추가 치명타피해 50");
                adminCommand(p, "부옵션 추가 보스피해 30");
                adminCommand(p, "부옵션 바꾸기 2 공격력 25");
                adminCommand(p, "부옵션");
                check("subopt command on the held weapon (clear · add · set)", mmorpg.fabric.gear.WeaponData.subs(inv.getItem(0)).equals(List.of(
                        new mmorpg.core.ArmorGear.Sub("critDmg", 50), new mmorpg.core.ArmorGear.Sub("atk", 25))));
                say(p, "shot 15n_subopt_chat");
                next(p, 4837, 20);
            }
            case 4837 -> {
                say(p, "invopen");
                next(p, 4838, 20);
            }
            case 4838 -> {
                say(p, "hover 36"); // 가방 화면의 핫바 1번
                next(p, 4839, 10);
            }
            case 4839 -> {
                say(p, "shot 15o_subopt_tooltip");
                next(p, 4840, 20);
            }
            case 4840 -> {
                say(p, "hover -1");
                net.minecraft.world.entity.player.Inventory inv = p.getInventory();
                for (int i = 0; i < Math.min(36, gearSnap.length); i++) inv.setItem(i, gearSnap[i]);
                inv.setSelectedSlot(gearSel);
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(gearSel));
                say(p, "close");
                next(p, 4841, 15);
            }
            case 4841 -> {
                check("inventory restored after the gear box scene", ItemStack.isSameItemSameComponents(p.getInventory().getItem(mmorpg.fabric.gear.Equipment.SLOT), weaponBefore)
                        && laevateinn(p).size() == gearSwords);
                VanillaMenu.open(p, VanillaMenu.Page.EQUIP); // 아래 장면은 메뉴에서 이어짐 (위 탭 = 홈) — 서버가 연 창이 가방 화면을 바꿈
                next(p, 49, 20);
            }
            case 49 -> {
                // 2026-11-08 CI 42444726662: 둘레의 슬라임이 연출 중에 때려 연출이 끝남 (맞으면 바로 끝 — GachaCinematic) → 남은 장면은 맞지 않게
                for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(48),
                        e -> e instanceof net.minecraft.world.entity.monster.Enemy)) m.discard();
                p.getAbilities().invulnerable = true; // 플레이어 무적 (창작 모드와 같은 능력 — 26.3 에는 setInvulnerable 이 없음)
                p.onUpdateAbilities();
                // 한정 뽑기를 엶 (관리자 설정과 같은 것 — 초월 픽업 1 · 영웅 픽업 3) + 한정 룬 뽑기권
                List<String> all = mmorpg.core.Runes.ACTIVE_FAMILIES;
                String err = mmorpg.fabric.gacha.GachaSystem.saveLimited(p.level().getServer(), new java.util.LinkedHashMap<>(java.util.Map.of(
                        "name", "불꽃의 축제", "featured5", List.of(all.get(all.size() - 1)),
                        "featured4", mmorpg.core.Runes.pickable("hero").subList(0, 3), "days", 14.0)), null); // 2026-11-17 영웅 룬 셋
                check("limited banner opened " + (err == null ? "" : err), err == null);
                if (mmorpg.fabric.rune.RuneItems.LIMITED_TICKET != null) p.getInventory().setItem(23, new ItemStack(mmorpg.fabric.rune.RuneItems.LIMITED_TICKET, 12));
                say(p, "slot " + VanillaMenu.idx(0, 1)); // 위 탭 = 홈
                next(p, 50, 15);
            }
            case 50 -> {
                say(p, "slot " + VanillaMenu.idx(4, 7)); // 뽑기 타일
                next(p, 51, 15);
            }
            case 51 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("gacha page from home card", g != null && g.page == VanillaMenu.Page.GACHA);
                check("limited banner selected first (top of list)", g != null && mmorpg.fabric.gacha.GachaSystem.LIMITED.equals(g.gachaKey));
                say(p, "shot 16_gacha");
                next(p, 112, 20);
            }
            case 112 -> {
                say(p, "slot " + VanillaMenu.idx(1, VanillaGacha.LIST_COL)); // 목록 둘째 = 일반
                next(p, 113, 15);
            }
            case 113 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("normal banner from list", g != null && mmorpg.fabric.gacha.GachaSystem.NORMAL.equals(g.gachaKey));
                say(p, "shot 16a_gacha_normal");
                next(p, 114, 15);
            }
            case 114 -> {
                say(p, "slot " + VanillaMenu.idx(0, VanillaGacha.LIST_COL)); // 목록 맨 위 = 한정
                next(p, 52, 15);
            }
            case 52 -> {
                runesBefore = countRunes(p);
                say(p, "slot " + VanillaMenu.idx(4, 1)); // 1회 뽑기 (뽑기권 그림 칸)
                next(p, 53, 15);
            }
            case 53 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("pull asks first (confirm 1)", g != null && g.gachaConfirm == 1 && countRunes(p) == runesBefore);
                say(p, "shot 16b_gacha_confirm");
                next(p, 115, 15);
            }
            case 115 -> {
                say(p, "slot " + VanillaMenu.idx(5, 2)); // 네
                next(p, 116, 14);
            }
            case 116 -> {
                check("yes pulls 1 rune", countRunes(p) == runesBefore + 1);
                check("cinematic plays (menu closed)", GachaCinematic.active(p) && p.containerMenu == p.inventoryMenu);
                say(p, "shot 16c_cine_intro");
                next(p, 117, 32);
            }
            case 117 -> {
                check("cinematic sealed", "SEALED".equals(GachaCinematic.phase(p)));
                say(p, "shot 16d_cine_sealed");
                next(p, 118, 6);
            }
            case 118 -> {
                say(p, "key f"); // 다음 (좌클릭 · 우클릭 · F 가 같은 일 — 시험은 F 패킷)
                next(p, 119, 16);
            }
            case 119 -> {
                check("left click opens (reveal)", "SUMMARY".equals(GachaCinematic.phase(p)));
                say(p, "shot 16e_cine_reveal");
                next(p, 120, 6);
            }
            case 120 -> {
                say(p, "key f"); // 닫기
                next(p, 121, 24);
            }
            case 121 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("after cinematic: gacha page again", !GachaCinematic.active(p) && g != null && g.page == VanillaMenu.Page.GACHA);
                runesBefore = countRunes(p);
                say(p, "shot 16f_gacha_after");
                next(p, 54, 15);
            }
            case 54 -> {
                say(p, "slot " + VanillaMenu.idx(4, 6)); // 10회 뽑기 (×10 칸)
                next(p, 122, 15);
            }
            case 122 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("10 pull asks first", g != null && g.gachaConfirm == mmorpg.core.Gacha.multi());
                say(p, "slot " + VanillaMenu.idx(5, 2)); // 네
                next(p, 123, 52);
            }
            case 123 -> {
                check("gacha 10 pulls give runes", countRunes(p) == runesBefore + mmorpg.core.Gacha.multi());
                check("ten cinematic sealed", "SEALED".equals(GachaCinematic.phase(p)));
                say(p, "shot 16g_cine_ten_sealed");
                next(p, 124, 6);
            }
            case 124 -> {
                say(p, "key f"); // 열기 (차례로 깨짐)
                next(p, 125, 13);
            }
            case 125 -> {
                say(p, "shot 16h_cine_ten_opening");
                next(p, 126, 45);
            }
            case 126 -> {
                say(p, "shot 16i_cine_ten_result");
                shiftTries = 0;
                next(p, 128, 4);
            }
            case 128 -> {
                if (GachaCinematic.active(p) && shiftTries++ < 4) {
                    say(p, "shift on"); // Shift: 건너뛰기 (결과에서는 닫기)
                    next(p, 129, 6);
                } else {
                    VanillaMenu.MenuGui g = VanillaMenu.current(p);
                    check("shift skips/closes, gacha page again", !GachaCinematic.active(p) && g != null && g.page == VanillaMenu.Page.GACHA);
                    say(p, "shot 16j_gacha_after_ten");
                    next(p, 56, 15);
                }
            }
            case 129 -> {
                say(p, "shift off");
                next(p, 128, 20);
            }
            case 56 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                var tab = g == null ? null : g.getGuiElement(VanillaMenu.idx(0, 2)); // 다른 쪽이면 스탯 탭 자리
                check("gacha window has no top tabs", g != null && g.page == VanillaMenu.Page.GACHA && (tab == null || tab.getItemStack().isEmpty()));
                say(p, "slot " + VanillaMenu.idx(0, 0)); // 돌아가기
                next(p, 130, 15);
            }
            case 130 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("back button goes home", g != null && g.page == VanillaMenu.Page.HOME);
                say(p, "slot " + VanillaMenu.idx(0, 8)); // 닫기 단추 (홈)
                next(p, 58, 15);
            }
            case 58 -> {
                check("close button closes menu", VanillaMenu.current(p) == null && p.containerMenu == p.inventoryMenu);
                mmorpg.fabric.gacha.GachaSystem.useTicketItem(p, mmorpg.fabric.rune.RuneItems.TICKET); // 뽑기권 우클릭과 같음
                next(p, 131, 15);
            }
            case 131 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("ticket use opens gacha window (normal)", g != null && g.page == VanillaMenu.Page.GACHA
                        && mmorpg.fabric.gacha.GachaSystem.NORMAL.equals(g.gachaKey));
                say(p, "shot 16k_gacha_ticket");
                next(p, 132, 15);
            }
            case 132 -> {
                say(p, "close");
                next(p, 150, 15);
            }
            case 150 -> { // 2026-11-08 진짜 상자 메뉴 (창고 · 쓰레기통) 도 메뉴와 같은 남색 · 금테 바탕 (VanillaGui.containerTitle)
                check("storage opens", mmorpg.fabric.storage.StorageWindow.open(p, -1, null, null));
                next(p, 151, 15);
            }
            case 151 -> {
                check("storage menu with navy title", p.containerMenu instanceof mmorpg.fabric.storage.StorageWindow.StorageMenu);
                say(p, "shot 17_storage");
                next(p, 152, 15);
            }
            case 152 -> {
                say(p, "close");
                next(p, 153, 15);
            }
            case 153 -> {
                check("trash opens", mmorpg.fabric.economy.TrashWindow.open(p));
                next(p, 154, 15);
            }
            case 154 -> {
                check("trash menu with navy title", p.containerMenu instanceof mmorpg.fabric.economy.TrashWindow.TrashMenu);
                say(p, "shot 18_trash");
                next(p, 155, 15);
            }
            case 155 -> {
                say(p, "close");
                next(p, 170, 15);
            }
            case 170 -> { // 2026-11-08 꾸미기 (VanillaCosmeticPage · VanillaCosmetics)
                run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 12");
                mmorpg.fabric.economy.Wallet.add(p, mmorpg.core.Economy.Kind.GOLD, 500);
                RpgWeaponItem sword = null;
                for (RpgWeaponItem w : RpgItems.WEAPONS) {
                    if (!w.weapon().type().equals("sword") || !mmorpg.fabric.RpgCombat.levelLackOf(p, w.weapon()).isEmpty()) continue;
                    if (sword == null || w.weapon().level() > sword.weapon().level()) sword = w;
                }
                if (sword != null) equipHeld(p, new ItemStack(sword));
                say(p, "cam back");
                next(p, 168, 20);
            }
            case 168 -> { // 갑옷 (RPG 힘 세트) 을 입었지만 보이지 않음 (사용자 "갑옷 아예 빼버려 안보이게를 기본으로")
                say(p, "shot 20a_self_no_armor");
                say(p, "cam first");
                // 2026-12-21 세계 지도: 25렙 · 전투력 2,600 으로 봄 (한마당 · 농장 · 사막 · 번개 나라 · 바다 섬이 열리고 나머지는 검은 실루엣) → 열린 섬 설명 → 잠긴 섬의 조건
                mmorpg.fabric.field.WorldMap.reset(p);
                mmorpg.fabric.field.WorldMap.preview = new int[] {25, mapPreviewCp()};
                VanillaMenu.open(p, VanillaMenu.Page.MAP);
                next(p, 4001, 15);
            }
            case 4001 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("map page opens", g != null && g.page == VanillaMenu.Page.MAP);
                check("map glyphs", VanillaWorldMap.hasGlyph("isl_harvest") && VanillaWorldMap.hasGlyph("isl_harvest_dark") && VanillaWorldMap.hasGlyph("here_midgard"));
                check("map: 25 → harvest · tides open, frost · rift locked", mmorpg.fabric.field.WorldMap.unlocked(p, mmorpg.fabric.field.WorldMap.island("harvest"))
                        && mmorpg.fabric.field.WorldMap.unlocked(p, mmorpg.fabric.field.WorldMap.island("tides"))
                        && !mmorpg.fabric.field.WorldMap.unlocked(p, mmorpg.fabric.field.WorldMap.island("frost"))
                        && !mmorpg.fabric.field.WorldMap.unlocked(p, mmorpg.fabric.field.WorldMap.island("rift")));
                say(p, "shot 20m_map_start");
                List<int[]> cells = VanillaWorldMap.cellsOf("harvest");
                if (!cells.isEmpty()) say(p, "hover " + VanillaMenu.idx(cells.get(0)[0], cells.get(0)[1]));
                next(p, 4002, 12);
            }
            case 4002 -> {
                check("harvest tip", tipText(p, VanillaWorldMap.cellsOf("harvest").get(0)[0], VanillaWorldMap.cellsOf("harvest").get(0)[1]).contains("농장 섬"));
                say(p, "shot 20m_map_open");
                List<int[]> cells = VanillaWorldMap.cellsOf("rift");
                if (!cells.isEmpty()) say(p, "hover " + VanillaMenu.idx(cells.get(0)[0], cells.get(0)[1]));
                next(p, 4003, 12);
            }
            case 4003 -> {
                check("locked tip", tipText(p, VanillaWorldMap.cellsOf("rift").get(0)[0], VanillaWorldMap.cellsOf("rift").get(0)[1]).contains("열리는 조건"));
                say(p, "shot 20m_map_locked_tip");
                mmorpg.fabric.field.WorldMap.preview = null;
                mmorpg.fabric.field.WorldMap.reset(p);
                // 2026-12-23 아티팩트 판 (사용자 "아티팩트도 바꾸는게 안되고 있음"): 힘 계열 셋 (0 · 1 · 4번 — 이어져 1단계) + 가방에 둘
                for (int i = 0; i < mmorpg.fabric.relic.RelicSystem.SIZE; i++) mmorpg.fabric.relic.RelicSystem.set(p, i, ItemStack.EMPTY, null);
                String[][] board = {{"0", "megingjord", "hero", "atk"}, {"1", "draupnir", "transcend", "crit"}, {"4", "aegishjalmr", "noble", "critDmg"}};
                for (String[] b0 : board) {
                    mmorpg.core.Relics.Relic r = mmorpg.core.Relics.relic(b0[1], b0[2]);
                    net.minecraft.world.item.Item item = r == null ? null : mmorpg.fabric.gear.GearItems.byId(r.id());
                    if (item != null) mmorpg.fabric.relic.RelicSystem.set(p, Integer.parseInt(b0[0]), new ItemStack(item), b0[3]);
                }
                mmorpg.fabric.relic.RelicSystem.grant(p, "rare", "skidbladnir", "probe");
                mmorpg.fabric.relic.RelicSystem.grant(p, "common", "mimir", "probe");
                // 같은 메뉴에서 홈 쪽으로 (닫고 다시 열면 늦게 온 «close» 가 새 메뉴를 닫을 수 있음 — 사진 찍는 동안 명령이 밀림)
                VanillaMenu.open(p, VanillaMenu.Page.HOME);
                next(p, 4011, 15);
            }
            case 4011 -> {
                say(p, "slot " + VanillaMenu.idx(5, 4)); // 홈 빠른 단추 「아티팩트 판」
                next(p, 4012, 12);
            }
            case 4012 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("relic page from home button", g != null && g.page == VanillaMenu.Page.RELIC);
                check("relic board: str group of 3 lights tier 1", mmorpg.fabric.relic.RelicSystem.board(p).tier("megingjord") == 1);
                say(p, "hover " + VanillaMenu.idx(1, 4));
                say(p, "shot 20r_relic_board");
                next(p, 4013, 15);
            }
            case 4013 -> {
                say(p, "slot " + VanillaMenu.idx(2, 3)); // 빈 4번 칸 고르기
                next(p, 4014, 10);
            }
            case 4014 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("relic cell select", g != null && g.relicSel == 3);
                int bag = -1;
                for (int s = 0; s < 36 && bag < 0; s++) {
                    mmorpg.core.Relics.Relic r = mmorpg.fabric.gear.RelicItem.of(p.getInventory().getItem(s));
                    if (r != null && r.type().equals("skidbladnir")) bag = s;
                }
                check("relic in bag", bag >= 0);
                if (bag >= 0 && g != null) say(p, "slot " + VanillaMenu.invIndex(bag)); // 가방의 아티팩트 → 고른 칸에 꽂기
                next(p, 4015, 10);
            }
            case 4015 -> {
                mmorpg.core.Relics.Relic r = mmorpg.fabric.relic.RelicSystem.relic(p, 3);
                check("bag relic equips into selected cell", r != null && r.type().equals("skidbladnir"));
                if (VanillaMenu.current(p) != null) say(p, "slot " + VanillaMenu.idx(1, 1)); // 스탯 줄 「치명타 확률」 (둘째 줄)
                next(p, 4016, 10);
            }
            case 4016 -> {
                check("stat line chip sets selected cell line", mmorpg.core.Relics.lineKeys().get(1).equals(mmorpg.fabric.relic.RelicSystem.stat(p, 3)));
                say(p, "hover " + VanillaMenu.idx(2, 3));
                say(p, "shot 20r_relic_equip");
                next(p, 4017, 15);
            }
            case 4017 -> {
                if (VanillaMenu.current(p) != null) say(p, "shiftslot " + VanillaMenu.idx(3, 5)); // Shift + 좌클릭: 고른 4번 칸과 9번 칸 자리 바꾸기
                next(p, 4018, 10);
            }
            case 4018 -> {
                mmorpg.core.Relics.Relic r = mmorpg.fabric.relic.RelicSystem.relic(p, 8);
                check("shift click swaps cells", r != null && r.type().equals("skidbladnir") && mmorpg.fabric.relic.RelicSystem.get(p, 3).isEmpty());
                if (VanillaMenu.current(p) != null) say(p, "rslot " + VanillaMenu.idx(3, 5)); // 우클릭: 가방으로 빼기
                next(p, 4019, 10);
            }
            case 4019 -> {
                check("right click unequips to bag", mmorpg.fabric.relic.RelicSystem.get(p, 8).isEmpty());
                say(p, "hover " + VanillaMenu.idx(5, 4));
                say(p, "shot 20r_relic_sum");
                // 창고 고르기: 1번만 열림 → 2번 (실버) 두 번 눌러 사기
                mmorpg.fabric.storage.StorageData.of(p).setUnlocked(mmorpg.core.Storage.free());
                mmorpg.fabric.economy.Wallet.add(p, mmorpg.core.Economy.Kind.SILVER, 1000);
                next(p, 4020, 15);
            }
            case 4020 -> {
                if (VanillaMenu.current(p) != null) say(p, "slot " + VanillaMenu.idx(0, 0)); // 돌아가기
                next(p, 4021, 10);
            }
            case 4021 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("relic back goes home", g != null && g.page == VanillaMenu.Page.HOME);
                if (g != null) say(p, "slot " + VanillaMenu.idx(5, 1)); // 홈 빠른 단추 「창고」
                next(p, 4022, 12);
            }
            case 4022 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("storage page from home button", g != null && g.page == VanillaMenu.Page.STORAGE);
                say(p, "hover " + VanillaMenu.idx(2, VanillaStoragePage.COLS[1]));
                say(p, "shot 20s_storage");
                next(p, 4023, 15);
            }
            case 4023 -> {
                if (VanillaMenu.current(p) != null) say(p, "slot " + VanillaMenu.idx(2, VanillaStoragePage.COLS[1])); // 첫 누름 = 사기 확인
                next(p, 4024, 8);
            }
            case 4024 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("storage first click arms", g != null && g.storeArm == 2);
                if (g != null) say(p, "slot " + VanillaMenu.idx(2, VanillaStoragePage.COLS[1])); // 두 번째 = 사기
                next(p, 4025, 10);
            }
            case 4025 -> {
                check("storage chest 2 bought", mmorpg.fabric.storage.StorageData.of(p).unlocked() == 2);
                say(p, "shot 20s_storage_bought");
                next(p, 4026, 15);
            }
            case 4026 -> {
                if (VanillaMenu.current(p) != null) say(p, "slot " + VanillaMenu.idx(1, VanillaStoragePage.COLS[1])); // 열린 2번 상자 → 창고 창
                next(p, 4027, 12);
            }
            case 4027 -> {
                check("storage chest 2 opens", p.containerMenu instanceof mmorpg.fabric.storage.StorageWindow.StorageMenu);
                say(p, "shot 20s_storage_chest2");
                next(p, 4028, 15);
            }
            case 4028 -> {
                VanillaMenu.open(p, VanillaMenu.Page.COSMETIC); // 창고 창 위에 새 메뉴 (서버가 연 창이 바꿈)
                next(p, 171, 15);
            }
            case 171 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("cosmetic page opens", g != null && g.page == VanillaMenu.Page.COSMETIC);
                say(p, "hover " + weaponSkinSlot(p, "sakura_sword"));
                say(p, "shot 20_cosmetic");
                next(p, 172, 15);
            }
            case 172 -> {
                say(p, "slot " + weaponSkinSlot(p, "sakura_sword")); // 벚꽃 검: 첫 번째 누름 = 사기 확인 (2026-12-29 2차 직업 스킨 14 가 앞에 — 칸은 차례에서 찾음)
                next(p, 173, 8);
            }
            case 173 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("first click arms purchase", g != null && "sakura_sword".equals(g.cosArm));
                say(p, "slot " + weaponSkinSlot(p, "sakura_sword")); // 두 번째 누름 = 사기 (바로 입음)
                next(p, 174, 10);
            }
            case 174 -> {
                check("bought and wearing sword skin", mmorpg.fabric.cosmetic.Cosmetics.owns(p, "sakura_sword")
                        && "sakura_sword".equals(VanillaCosmetics.lookOf(p).weaponSkin("sword")));
                // 2027-01-01 싸우는 동안 남에게 보이는 몸 (뼈 몸) 도 장착한 무기의 스킨을 듦 (디자인은 리소스 팩이 있는 이 환경에서만 — 게임 시험에는 없음)
                int sel = p.getInventory().getSelectedSlot();
                p.getInventory().setSelectedSlot(mmorpg.fabric.gear.Equipment.SLOT);
                ItemStack worn = new ItemStack(BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("sword_bamboo_l20")));
                String main = VanillaCosmetics.testHandModel(p, worn, true);
                String off = VanillaCosmetics.testHandModel(p, worn, false);
                p.getInventory().setSelectedSlot(sel);
                check("fighting body holds the sword skin: main " + main + " · off " + off, main.endsWith("/sword_skin_sakura") && !off.equals(main));
                for (String id : List.of("crown", "angel_wings", "star_aura", "title_hero")) {
                    mmorpg.fabric.cosmetic.Cosmetics.give(p, id);
                    mmorpg.fabric.cosmetic.Cosmetics.equip(p, id);
                }
                say(p, "slot " + (9 + VanillaCosmeticPage.TAB0 + 1)); // 머리 장식 탭 (2026-11-11 탭 다섯 — 가운데 칸 2 ~ 6)
                next(p, 175, 10);
            }
            case 175 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("cosmetic tab switches", g != null && "head".equals(g.cosTab));
                say(p, "hover 18");
                say(p, "shot 20b_cosmetic_head");
                next(p, 176, 15);
            }
            case 176 -> {
                mmorpg.fabric.cosmetic.Look look = VanillaCosmetics.lookOf(p);
                check("vanilla look cache follows equips", "crown".equals(look.get("head")) && "angel_wings".equals(look.get("back"))
                        && "title_hero".equals(look.get("title")));
                check("crown replaces helmet on head", VanillaCosmetics.visual(look, "helmet", false).kind() == VanillaCosmetics.HEAD_ITEM);
                // 2026-11-08 사용자 "갑옷 아예 빼버려 안보이게를 기본으로 하자 보이게 하지 마"
                check("armor hidden by default", VanillaCosmetics.visual(mmorpg.fabric.cosmetic.Look.EMPTY, "helmet", false).kind() == VanillaCosmetics.HIDE
                        && VanillaCosmetics.visual(mmorpg.fabric.cosmetic.Look.EMPTY, "chest", false).kind() == VanillaCosmetics.HIDE
                        && VanillaCosmetics.visual(look, "chest", false).kind() == VanillaCosmetics.HIDE
                        && VanillaCosmetics.visual(look, "helmet", true).kind() == VanillaCosmetics.HIDE);
                // 2026-11-11 사용자 "없애 갑옷 스킨과 모드 창의 숨기기 없애고"
                check("no armor skin slots", !mmorpg.fabric.cosmetic.CosmeticDefs.SLOTS.contains("chest")
                        && mmorpg.fabric.cosmetic.CosmeticDefs.all().values().stream().allMatch(d -> mmorpg.fabric.cosmetic.CosmeticDefs.SLOTS.contains(d.slot())));
                String info = VanillaCosmetics.holderInfo(p);
                log("holder " + info);
                check("title and wings ride the player", info.startsWith("title") && !info.endsWith("bones 0"));
                check("self motion view off by default", !VanillaRig.selfView(p));
                say(p, "slot 52"); // 2026-11-13 내 모션 보기 단추 (5, 7)
                next(p, 183, 8);
            }
            case 183 -> {
                check("self motion view toggles on", VanillaRig.selfView(p));
                say(p, "slot 51"); // 미리보기 (창을 닫고 마네킹)
                next(p, 177, 14);
            }
            case 177 -> {
                net.minecraft.world.entity.decoration.Mannequin m = VanillaCosmetics.previewOf(p);
                check("preview mannequin stands", m != null && VanillaMenu.current(p) == null);
                check("preview wears the look", m != null && VanillaCosmetics.holderInfo(m).startsWith("title"));
                check("equipment rewritten for viewers", VanillaCosmetics.rewrites > 0 && "crown".equals(VanillaCosmetics.lastHead));
                log("rewrites " + VanillaCosmetics.rewrites + " lastHead " + VanillaCosmetics.lastHead);
                if (m != null) {
                    log("mannequin " + m.getId() + " holder " + VanillaCosmetics.holderIds(m) + " passenger attachment "
                            + m.getDimensions(m.getPose()).attachments().getNullable(net.minecraft.world.entity.EntityAttachment.PASSENGER, 0, 0F)
                            + " player attachment " + p.getDimensions(p.getPose()).attachments().getNullable(net.minecraft.world.entity.EntityAttachment.PASSENGER, 0, 0F));
                }
                say(p, "ents");
                say(p, "shot 21_preview_front");
                next(p, 178, 62);
            }
            case 178 -> {
                say(p, "shot 21b_preview_back");
                next(p, 179, 10);
            }
            case 179 -> {
                say(p, "cam back");
                next(p, 180, 15);
            }
            case 180 -> {
                // 2026-12-27 사용자 "꾸미기 날개 … 3인칭으로 봤을때 안 보임 — 다른 사람은 보이는데 본인이 안 보임": 내 화면에도 등 장식 사본 (표시한 그림 · 태운 표시) —
                // 3인칭 사진에 내 천사 날개가 보여야 함 (1인칭은 셰이더가 버림)
                String mine = VanillaCosmetics.selfHolderInfo(p);
                log("own back copy " + mine);
                log(String.format("yaw %.1f server body %.1f sim body %.1f", p.getYRot(), p.yBodyRot, VanillaCosmetics.bodyYawOf(p)));
                check("own wings ride me as a marked copy", mine.startsWith("bones ") && !mine.startsWith("bones 0") && mine.contains("watchers 1")
                        && mine.contains("revealed true"));
                say(p, "ents");
                say(p, "shot 21c_self_back");
                say(p, "cam first");
                next(p, 181, 15);
            }
            case 181 -> {
                say(p, "shot 21d_hand_skin");
                next(p, 182, 10);
            }
            case 182 -> { // 2026-11-13 뼈 몸 (내 모션 보기 — 왕관 · 벚꽃 검 스킨): 3인칭에서 평타 한 번
                say(p, "cam back");
                next(p, 184, 12);
            }
            case 184 -> {
                mmorpg.fabric.motion.MotionSystem.swung(p, mmorpg.fabric.RpgCombat.weaponOf(p.getMainHandItem()));
                next(p, 185, 5);
            }
            case 185 -> {
                check("rig on self with the crown", VanillaRig.active(p) && !VanillaCosmetics.hatFor(p).isEmpty());
                check("wings follow the rig torso", VanillaRig.frames(p) != null);
                say(p, "ents");
                say(p, "shot 22_rig_self");
                next(p, 186, 14);
            }
            case 186 -> {
                say(p, "shot 22b_rig_self_later");
                // 2026-12-23 사용자 "1인칭으로 했을때 스티브가 모션 하는게 보임": 내 모션 보기는 내 화면에 표시한 사본 (SelfRig) — 1인칭에서 평타 · 사진 (뼈 몸 없이
                // 1인칭 무기만 보여야 함)
                check("self view mirror carries marked items", VanillaRig.mirrors > 0 && SelfRig.definitions > 0 && SelfRig.textures > 0);
                log("self rig definitions " + SelfRig.definitions + " models " + SelfRig.models + " textures " + SelfRig.textures + " mirrors " + VanillaRig.mirrors);
                say(p, "cam first");
                next(p, 1861, 14);
            }
            case 1861 -> {
                mmorpg.fabric.motion.MotionSystem.swung(p, mmorpg.fabric.RpgCombat.weaponOf(p.getMainHandItem()));
                next(p, 1862, 4);
            }
            case 1862 -> {
                check("rig on self in first person", VanillaRig.active(p));
                say(p, "shot 22c_rig_self_first");
                next(p, 1863, 6);
            }
            case 1863 -> {
                say(p, "shot 22d_rig_self_first_later");
                VanillaRig.selfView(p, false);
                check("self view off removes the rig", !VanillaRig.active(p) && !VanillaRig.selfView(p));
                mmorpg.fabric.cosmetic.Cosmetics.reset(p);
                next(p, 5100, 15);
            }
            // 2026-12-22 보스 체력바 (사용자 "보스 체력바가 아티팩트에 있는대로 안나옴" — 클로드 디자인 「보스 몹 PC」 · VanillaBossBar): 모드 없는 클라이언트가
            // 리소스 팩만으로 같은 막대를 보는지 — 하나 (허수아비 킹 · 줄 가운데) → 둘 (사막 · 바위 전갈 — 아래로 쌓임 · 시간 줄) → 마지막 1분 · 마지막 줄
            case 5100 -> {
                run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 5");
                BAR_MOBS.add(barMob(level, "rpg:boss_scarecrow_king", 0.5, y, 9.0, 5010.0 / 7500.0));
                // 2026-12-22 일반 보스 제한 시간 5분 (BossClock) — 막대 아래 모래시계 줄
                BAR_MOBS.get(BAR_MOBS.size() - 1).setBarTime(4 * 1200 + 37 * 20, false);
                next(p, 5101, 30);
            }
            case 5101 -> {
                mmorpg.fabric.mob.BedrockMob b = BAR_MOBS.isEmpty() ? null : BAR_MOBS.get(0);
                check("boss bar shown", b != null && b.bossBar() != null && b.bossBar().getPlayers().contains(p) && b.bossRow().getPlayers().contains(p));
                log("boss bar " + (b == null ? "-" : b.bossBar().getName().getString().replaceAll("[\uE000-\uF8FF]", "")));
                say(p, "shot 23a_bossbar");
                next(p, 5102, 10);
            }
            case 5102 -> {
                clearBarMobs();
                BAR_MOBS.add(barMob(level, "rpg:boss_desert_scorpion", -5.5, y, 12.0, 0.62));
                next(p, 5103, 12);
            }
            case 5103 -> {
                // 둘째는 첫째 뒤 (보스 막대는 받은 차례로 쌓임 — 첫째의 아래 줄 다음)
                mmorpg.fabric.mob.BedrockMob rock = barMob(level, "rpg:boss_rock_scorpion", 6.5, y, 12.0, 0.81);
                if (rock != null) rock.setBarTime(11041, false);
                BAR_MOBS.add(rock);
                next(p, 5104, 30);
            }
            case 5104 -> {
                check("two boss bars", BAR_MOBS.size() == 2 && BAR_MOBS.stream().allMatch(b -> b != null && b.bossBar().getPlayers().contains(p)));
                say(p, "shot 23b_bossbar_two");
                mmorpg.fabric.mob.BedrockMob d = BAR_MOBS.get(0);
                if (d != null) d.setHealth(d.getMaxHealth() * 0.01F);
                mmorpg.fabric.mob.BedrockMob r = BAR_MOBS.get(1);
                if (r != null) r.setBarTime(600, true);
                next(p, 5105, 12);
            }
            case 5105 -> {
                check("urgent timer row", BAR_MOBS.get(1) != null && BAR_MOBS.get(1).barUrgent());
                say(p, "shot 23c_bossbar_last");
                next(p, 5106, 10);
            }
            case 5106 -> {
                clearBarMobs();
                next(p, 57, 15);
            }
            default -> {
                say(p, "done");
                log("done");
            }
        }
    }

    /** 스킬 시험 준비: 스탯 · 스킬 칸 룬 넷 (계열 앞 넷의 일반 등급) · 직업 (검사) · 체력 60% (하트 비율 확인) */
    private static void prepareSkills(ServerPlayer p) {
        for (String k : new String[]{"str", "dex", "vit", "int"}) mmorpg.fabric.RpgPlayers.setStat(p, k, 120);
        int slot = 0;
        for (String fam : mmorpg.core.Runes.FAMILY_ORDER) {
            if (slot >= 4) break;
            Item rune = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(mmorpg.core.Runes.runeId(fam, "common")));
            if (rune == null || rune == net.minecraft.world.item.Items.AIR) continue;
            mmorpg.fabric.rune.SkillBar.set(p, slot++, new ItemStack(rune));
        }
        mmorpg.fabric.job.JobSystem.setJob(p, "swordsman");
        p.getInventory().setSelectedSlot(8); // 2026-12-23 장비 칸: 장착한 칼 = 9번 칸
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8));
        p.setHealth(p.getMaxHealth() * 0.6F);
        log("skills: runes " + slot + ", max health " + p.getMaxHealth() + ", health " + p.getHealth());
    }

    /** 뽑기 연출 Shift 시도 수 */
    private static int shiftTries;
    /** 2026-11-18 스킬 키 시험 전 누른 수 */
    private static int keyMark;
    /** HUD 사진 전 체력 */
    private static float hpBefore;

    private static void check(String what, boolean ok) {
        log("check " + (ok ? "ok" : "fail") + ": " + what);
    }

    /** 메뉴 칸 (줄 r · 칸 c) 의 이름 · 설명 글자 (§ 서식 빼고 — 줄마다 \n) */
    private static String tipText(ServerPlayer p, int r, int c) {
        VanillaMenu.MenuGui g = VanillaMenu.current(p);
        var el = g == null ? null : g.getGuiElement(VanillaMenu.idx(r, c));
        if (el == null) return "";
        ItemStack st = el.getItemStack();
        StringBuilder b = new StringBuilder();
        Component name = st.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (name != null) b.append(name.getString()).append('\n');
        net.minecraft.world.item.component.ItemLore lore = st.get(net.minecraft.core.component.DataComponents.LORE);
        if (lore != null) for (Component l : lore.lines()) b.append(l.getString()).append('\n');
        return b.toString().replaceAll("§.", "");
    }

    /** 보스 체력바 장면의 보스 하나 (AI 없음 · 과녁 꼬리표 — 공격 · 이동 없음, 체력 = 최대 × frac) */
    private static mmorpg.fabric.mob.BedrockMob barMob(ServerLevel level, String id, double x, double y, double z, double frac) {
        mmorpg.fabric.mob.BedrockMob b = mmorpg.fabric.mob.RpgEntities.type(id).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (b == null) return null;
        b.snapTo(x, y, z, 180F, 0F);
        b.setNoAi(true);
        b.addTag(Monsters.FILM_TARGET_TAG);
        b.setHealth((float) Math.max(1, b.getMaxHealth() * frac));
        level.addFreshEntity(b);
        return b;
    }

    private static void clearBarMobs() {
        for (mmorpg.fabric.mob.BedrockMob b : BAR_MOBS) if (b != null) b.discard();
        BAR_MOBS.clear();
    }

    private static void next(ServerPlayer p, int step, int ticks) {
        Tasks.later(ticks, () -> scene(p, step));
    }

    // ------------------------------------------------------------ 2026-11-11 영상 (VFILM — 3D 효과 엔진 시범)

    /** 시범 (-Dmmorpg.probe.films=true): 도끼 넷 · 불의 정령 · 찍을 장 수 (틱) */
    static final List<String> PILOT_RUNES = List.of("rpg:rune_axe_common", "rpg:rune_axe_noble", "rpg:rune_axe_hero", "rpg:rune_axe_transcend",
            "rpg:rune_spirit_common");
    static final int[] PILOT_FRAMES = {72, 62, 66, 150, 96};
    /** 이번에 찍을 룬 · 장 수 (filmList) */
    static final List<String> FILM_RUNES = new ArrayList<>();
    static final List<Integer> FILM_FRAMES = new ArrayList<>();
    /** 2026-11-12 census: 영상 대신 룬마다 사진 둘 · 파티클 다리 셈 (모든 룬 — 모드 없는 클라이언트가 보는 것) */
    static boolean census;

    /**
     * 찍을 룬 (-Dmmorpg.probe.films=…): true = 시범, census = 모든 룬 (사진 · 셈), 그 밖 = 쉼표 목록 — 계열 (그 계열의 모든 등급) 또는 계열_등급,
     * 2026-11-12 job:&lt;직업 id&gt; (다섯 칸) · job:&lt;스킬 id&gt; (그 칸 — films/vanilla_job_&lt;스킬 id&gt;).
     * 장 수는 등급마다 (영웅 · 초월은 길게 — 모드 영상 RpgFilm.untilQuiet 의 끝과 비슷하게), 직업 스킬은 모드 영상의 끝 틱 (JOB_TIMES)
     */
    static void filmList(String spec) {
        FILM_RUNES.clear();
        FILM_FRAMES.clear();
        if (spec.equals("true")) {
            FILM_RUNES.addAll(PILOT_RUNES);
            for (int f : PILOT_FRAMES) FILM_FRAMES.add(f);
            return;
        }
        census = spec.equals("census");
        List<String> keys = new ArrayList<>();
        if (census) {
            for (String fam : mmorpg.core.Runes.ACTIVE_FAMILIES) { // 2026-11-14 숨긴 계열 빼고
                for (String g : mmorpg.core.Runes.GRADE_ORDER) if (mmorpg.core.Runes.hasGrade(fam, g)) keys.add(fam + "_" + g); // 2026-11-17 새 룬은 등급 하나씩
            }
        } else {
            for (String k : spec.split(",")) {
                k = k.trim();
                if (k.isEmpty()) continue;
                if (k.startsWith("job:")) {
                    jobList(k.substring(4)); // 2026-11-12 직업 스킬 (job:<직업> = 다섯 칸 · job:<스킬 id> = 하나)
                    continue;
                }
                if (k.startsWith("jobpop:") || k.startsWith("jobpopfp:")) {
                    // 2026-11-28 피에로 펑! (쇼타임 — 맞으려는 순간 폭죽처럼 터져 사라짐): 과녁 몬스터가 한 번 때림 (films/vanilla_job_pierrot_pop · vanilla_jobfp_pierrot_pop)
                    boolean pfp = k.startsWith("jobpopfp:");
                    FILM_RUNES.add("job:" + k.substring(pfp ? 9 : 7) + ":pop" + (pfp ? ":fp" : ""));
                    FILM_FRAMES.add(POP_FRAMES);
                    continue;
                }
                if (k.startsWith("jobf5:")) {
                    // 2027-01-02 쓴 사람의 3인칭 (F5 — 변신한 내 몸이 내 화면에 보이는지): films/vanilla_jobf5_<스킬 id>
                    int before = FILM_RUNES.size();
                    jobList(k.substring(6));
                    for (int f = before; f < FILM_RUNES.size(); f++) FILM_RUNES.set(f, FILM_RUNES.get(f) + ":f5");
                    continue;
                }
                if (k.startsWith("jobfp:")) {
                    // 2026-11-14 1인칭 화면 (곰 · 용 변신 — 쓴 사람의 눈): job:<…> 과 같고 사진기 카메라를 끔 (films/vanilla_jobfp_<스킬 id>)
                    int before = FILM_RUNES.size();
                    jobList(k.substring(6));
                    for (int f = before; f < FILM_RUNES.size(); f++) FILM_RUNES.set(f, FILM_RUNES.get(f) + ":fp");
                    continue;
                }
                if (k.equals("questboard")) {
                    // 2026-12-24 의뢰 게시판 (섬 맵 세계 — 농장 섬 이동 지점 곁): 세계의 게시판 사진 → 진짜 우클릭 → 게시판 창 → 받기 (사진 vanilla_vboard_*)
                    FILM_RUNES.add(k);
                    FILM_FRAMES.add(0);
                    continue;
                }
                if (k.equals("harbor")) {
                    // 2026-12-23 항구 뱃사공 시험 (사용자 "항구에서 npc한테 말을 걸어도 아무것도 안하고 그냥 가만히 있고 다른 섬으로 못 넘어감" — 섬 맵 세계):
                    // 진짜 우클릭 → 세계 지도 → 농장 섬 → 농장 섬 항구 (사진 vanilla_vharbor_*)
                    FILM_RUNES.add(k);
                    FILM_FRAMES.add(0);
                    continue;
                }
                if (k.startsWith("scene:")) {
                    // 2026-12-19 5장 자리 연출 (scene:ch5_wall · ch5_night · ch5_memory — 섬 맵 세계 · films/vanilla_scene_<이름>)
                    FILM_RUNES.add(k);
                    FILM_FRAMES.add(SCENE_FRAMES);
                    continue;
                }
                if (k.startsWith("bossmodel:")) {
                    // 2026-12-20 보스 모델 보기 (bossmodel:<엔티티 키>[@높이][:동작/초~동작/초…] — 싸움 없이 세워 두고 연출 카메라가 가까이서 돎:
                    // films/vanilla_bossmodel_<키>) — 사용자 "보스 모델링 … 더 손볼거고"
                    FILM_RUNES.add(k);
                    FILM_FRAMES.add(MODEL_FRAMES);
                    continue;
                }
                if (k.startsWith("motion:")) {
                    // 2026-11-13 뼈 몸 모션 (motion:<무기 종류> — 평타 연타 두 바퀴)
                    FILM_RUNES.add(k);
                    FILM_FRAMES.add(motionFrames(k.substring(7)));
                    continue;
                }
                if (k.startsWith("motionfp:")) {
                    // 2026-11-14 평타 1인칭 (motionfp:<무기 종류> — 쓴 사람의 눈: films/vanilla_motionfp_<종류>)
                    FILM_RUNES.add("motion:" + k.substring(9) + ":fp");
                    FILM_FRAMES.add(motionFrames(k.substring(9)));
                    continue;
                }
                if (k.startsWith("common:")) {
                    // 2026-11-18 축복의 길 공용 스킬 (common:<id> · common:all — 3인칭: films/vanilla_common_<id>)
                    String cid = k.substring(7);
                    for (String id : cid.equals("all") ? new ArrayList<>(mmorpg.core.StatTree.skillDefs().keySet()) : List.of(cid)) {
                        FILM_RUNES.add("common:" + id);
                        FILM_FRAMES.add(COMMON_FRAMES);
                    }
                    continue;
                }
                if (k.startsWith("party:")) {
                    // 2026-12-03 파티 창 (party:hud — 사진: shots/vanilla_party_*): 화면 왼쪽 가장자리 가운데 (셰이더 core/text.vsh)
                    FILM_RUNES.add(k);
                    FILM_FRAMES.add(1);
                    continue;
                }
                if (k.startsWith("elem:")) {
                    // 2026-11-25 원소 표시 · 반응 (elem:react — 3인칭: films/vanilla_elem_react)
                    FILM_RUNES.add(k);
                    FILM_FRAMES.add(ELEM_FRAMES);
                    continue;
                }
                if (k.startsWith("gods")) {
                    // 2026-11-28 원소신 NPC 다섯 (gods — 사진 shots/gods_* · 영상 films/vanilla_gods_row)
                    FILM_RUNES.add("gods:all");
                    FILM_FRAMES.add(GODS_FRAMES);
                    continue;
                }
                if (k.startsWith("fppilot:") || k.startsWith("fp:")) {
                    // 2026-11-18 1인칭 모션 (fp:<무기 종류> · fp:all — 쓴 사람의 눈: films/vanilla_fp_<종류>, 예전 fppilot: 도 같음)
                    String t = k.substring(k.indexOf(':') + 1);
                    for (String type : t.equals("all") ? FP_TYPES : List.of(t)) {
                        FILM_RUNES.add("fp:" + type);
                        FILM_FRAMES.add(fpPilotFrames(type));
                    }
                    continue;
                }
                if (k.startsWith("boss:") || k.startsWith("bossab:")) {
                    // 2026-11-17 보스 영상 (boss:<보스 key> — 그 보스의 신전을 지어 부르고 싸움을 찍음: films/vanilla_boss_<key>) · bossab: 는 예전 그림 (보스 위르드식
                    // 끔 — films/vanilla_boss_<key>_old) 을 먼저
                    boolean bab = k.startsWith("bossab:");
                    String key = k.substring(bab ? 7 : 5);
                    if (bab) {
                        FILM_RUNES.add("boss:" + key + ":old");
                        FILM_FRAMES.add(BOSS_FRAMES);
                    }
                    FILM_RUNES.add("boss:" + key);
                    // 2026-12-19 신의 시험 (BOSSES.<키>.trial): 싸움 전체 (1페이즈 · 거대한 형상 · 큰 북 · 풍년가 · 통과) 를 한 편에 — 더 길게
                    mmorpg.core.Obj bdef = mmorpg.fabric.boss.Arena.BOSSES.objOrNull(key);
                    FILM_FRAMES.add(mmorpg.fabric.boss.Bosses.isTrial(bdef) ? TRIAL_FRAMES : key.equals("surtr_wall") ? WALL_FRAMES
                            : key.equals("void_knight_pass") ? KNIGHT_FRAMES : key.equals("hel_story") ? HEL_STORY_FRAMES : key.equals("hel") ? HEL_DEMO_FRAMES
                            : key.equals("hel:more") ? HEL_MORE_FRAMES : key.equals("loki:more") ? LOKI_MORE_FRAMES : key.equals("baldr:more") ? BALDR_MORE_FRAMES : key.endsWith(":more") ? MORE_FRAMES
                            : key.equals("loki") ? LOKI_FRAMES : key.equals("baldr") ? BALDR_FRAMES
                            : key.equals("loki_story") ? LOKI_STORY_FRAMES : BOSS_FRAMES);
                    continue;
                }
                if (k.startsWith("runeboss:")) {
                    // 2026-11-18 룬 ↔ 보스 (runeboss:<계열_등급> — 과녁 가운데 보스 하나 (허수아비 킹 — 싸움 밖 · 움직이지 않는 과녁, 보스 모델 · 싸움은 건드리지 않음) ·
                    // 앞 양옆 드라우그 둘: films/vanilla_runeboss_<계열>_<등급>) — 만년빙하의 보스 파쇄 (보스는 얼지 않고 빙결 차례의 얼음이 더 셈) 와 옆 과녁의 빙결을 한 영상에
                    keys.add(k.substring(9) + ":boss");
                    continue;
                }
                if (k.startsWith("runeb6:")) {
                    // 2026-11-28 6돌로 쓰는 룬 영상 (runeb6:<계열_등급> — 6돌 전용 연출 (finale) · 짙은 하늘빛까지: films/vanilla_<계열>_<등급>_b6, 210장)
                    keys.add(k.substring(7) + ":b6");
                    continue;
                }
                if (k.startsWith("runefp:") || k.startsWith("runefpw:") || k.startsWith("runew:")) {
                    // 2026-11-17 룬 1인칭 (runefp:<계열 또는 계열_등급> — 쓴 사람의 눈: films/vanilla_runefp_<계열>_<등급>)
                    // 2026-12-18 칼을 든 채 (runew: 3인칭 · runefpw: 1인칭 — films/vanilla_runew_… · vanilla_runefpw_…): 룬 동작의 1인칭 무기 프레임이 3인칭 몸 동작과
                    // 같은지 견주기 (다른 룬 영상은 빈손 — 가방을 비움)
                    boolean fpw = k.startsWith("runefpw:");
                    boolean w3 = k.startsWith("runew:");
                    String f = k.substring(k.indexOf(':') + 1);
                    String tail = (w3 ? "" : ":fp") + (fpw || w3 ? ":w" : "");
                    if (mmorpg.core.Runes.ALL_FAMILIES.contains(f)) {
                        for (String g : mmorpg.core.Runes.GRADE_ORDER) if (mmorpg.core.Runes.hasGrade(f, g)) keys.add(f + "_" + g + tail);
                    } else {
                        keys.add(f + tail);
                    }
                    continue;
                }
                // 2026-11-16 룬 위르드식 견주기 (runeab:<계열 또는 계열_등급>): 룬마다 예전 그림 (old: — PhantomFx.RUNE_WYRD 끔 · films/vanilla_<계열>_<등급>_old) 과 새 그림을 차례로
                boolean ab = k.startsWith("runeab:");
                // 2026-11-27 runepre:<계열 또는 계열_등급> — 오늘 바꾼 것 (룬 시전 서명 · 평타 강화 판 배율) 을 끈 영상 (pre: — films/vanilla_<계열>_<등급>_pre) 과 켠 영상을 차례로
                boolean pr = k.startsWith("runepre:");
                if (ab) k = k.substring(7);
                if (pr) k = k.substring(8);
                String pre = ab ? "old:" : pr ? "pre:" : "";
                if (mmorpg.core.Runes.ALL_FAMILIES.contains(k)) {
                    for (String g : mmorpg.core.Runes.GRADE_ORDER) {
                        if (!mmorpg.core.Runes.hasGrade(k, g)) continue; // 2026-11-17 새 룬은 등급 하나씩
                        if (ab || pr) keys.add(pre + k + "_" + g);
                        keys.add(k + "_" + g);
                    }
                } else {
                    if (ab || pr) keys.add(pre + k);
                    keys.add(k);
                }
            }
        }
        for (String k0 : keys) {
            boolean old = k0.startsWith("old:");
            boolean preK = k0.startsWith("pre:"); // 2026-11-27 runepre:
            String k = old || preK ? k0.substring(4) : k0;
            boolean wk = k.endsWith(":w"); // 2026-12-18 runew: · runefpw: (칼을 든 채)
            if (wk) k = k.substring(0, k.length() - 2);
            boolean b6k = k.endsWith(":b6"); // 2026-11-28 runeb6:
            if (b6k) k = k.substring(0, k.length() - 3);
            boolean bossk = k.endsWith(":boss"); // 2026-11-18 runeboss:
            if (bossk) k = k.substring(0, k.length() - 5);
            boolean fpk = k.endsWith(":fp");
            if (fpk) k = k.substring(0, k.length() - 3);
            int cut = k.lastIndexOf('_');
            if (cut < 0) continue;
            String fam = k.substring(0, cut);
            String g = k.substring(cut + 1);
            String id = mmorpg.core.Runes.runeId(fam, g);
            if (mmorpg.core.Runes.parseRune(id) == null) continue;
            FILM_RUNES.add((old ? "old:" + id : preK ? "pre:" + id : id) + (fpk ? ":fp" : "") + (bossk ? ":boss" : "") + (b6k ? ":b6" : "") + (wk ? ":w" : ""));
            if (b6k) {
                // 2026-11-29 얼음 여왕의 분노 6돌 무너지는 왕관 (빙하 붕괴 42틱 뒤 — 210장이면 붕괴 무렵에 끝남, CI 46231166149) 은 280장 · 2026-12-20 얼음 여왕의 창 (같은 틱에 꽂힘 → 15틱 뒤 산산조각)
                FILM_FRAMES.add("glacier".equals(fam) ? 280 : 210);
                continue;
            }
            FILM_FRAMES.add(switch (g) {
                case "transcend" -> 150;
                // 2026-12-03 스톰 클라우드 (시전 4틱 + 큰 벼락 102틱 + 구름이 흩어짐) 는 140장
                // 2026-12-03 힐링 레인 (비구름 모임 · 빗줄기 · 회복 여덟 번 160틱 · 구름이 흩어짐) 은 186장
                case "hero" -> "stormcloud".equals(fam) ? 140 : "healingrain".equals(fam) ? 186 : 96;
                // 2026-12-03 워터 베일 (보호막 120틱 — 끝에 장막이 물방울로 흩어지며 회복) 은 136장
                case "noble" -> "waterveil".equals(fam) ? 136 : 76;
                // 2026-12-03 메일스트롬 (소용돌이 58틱 + 물기둥) 은 86장
                default -> "maelstrom".equals(fam) ? 86 : 66;
            });
        }
        log("film list " + spec + " → " + FILM_RUNES.size() + " films" + (census ? " (census)" : ""));
    }
    /** 영상 동안 서버 틱 빠르기 (클라이언트가 틱마다 한 장을 찍을 틈 — 클라이언트도 같은 빠르기로 돎) */
    static final int FILM_RATE = 5;
    /**
     * 2026-11-15 직업 스킬 영상의 서버 틱 빠르기: 리소스 팩 후처리 (빛 번짐 흐림) 가 켜진 장면은 CI 소프트웨어 렌더러가 한 장에 1초 가까이 걸려 5 로는 같은 장이 4 ~ 6장씩
     * 겹쳤음 (CI 43672651858 — 그림이 틱마다 바뀌지 않고 뚝뚝 끊겨 보임). 2 = 틱마다 0.5초
     */
    static final int JOB_FILM_RATE = 2;

    /**
     * -Dmmorpg.probe.films=true 일 때 (ci/vanilla_probe.sh VFILM): 다른 장면 없이 룬마다 과녁 앞에서 쓰고 모드 영상 (RpgRuneGallery) 과 같은 카메라
     * (옆 뒤 105° · 높이 — 사진기의 cam film, 화면 줄 숨김) 로 틱마다 사진 →
     * films/vanilla_&lt;계열&gt;_&lt;등급&gt; (ci/films.py 가 mp4)
     */
    private static void film(ServerPlayer p, int step) {
        if (p.isRemoved() || p.hasDisconnected()) {
            log("left film at step " + step);
            return;
        }
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        int y = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(0, 0, 0)).getY();
        if (step == 0) {
            run(server, "gamerule advance_time false");
            run(server, "gamerule advance_weather false");
            // 2026-11-14 영상 (CI 43533817567): 평지 세계에 슬라임 · 동물이 생겨 과녁 앞을 가렸음 → 몹이 생기지 않게 (26.x 이름 · 옛 이름 둘 다 — 없는 이름은 무시됨)
            run(server, "gamerule spawn_mobs false");
            run(server, "gamerule doMobSpawning false");
            clearStrays(server);
            run(server, "time set noon");
            run(server, "weather clear");
            p.getAbilities().invulnerable = true;
            p.onUpdateAbilities();
            p.setExperienceLevels(40);
            mmorpg.fabric.RpgPlayers.checkLevelUp(p);
            for (String k : new String[]{"str", "dex", "vit", "int"}) mmorpg.fabric.RpgPlayers.setStat(p, k, 150);
            p.getInventory().clearContent();
            // 2026-11-13 뼈 몸 모션 (VanillaRig): 사진기는 프로브 자신의 화면 — 내 모션 보기를 켬 (기본은 내 화면에 뼈 몸을 그리지 않음)
            VanillaRig.selfView(p, true);
            // 2026-11-13 몸풀기: 첫 룬을 영상 전에 한 번 써 둠 — 묶음의 첫 영상만 쓴 직후 4 ~ 6장이 멈춘 채 찍혔음 (CI 43428424571 강철 피부 · 43423572384
            // 수호의 외침 — 이웃 프레임 차이 0, 그 뒤 한꺼번에 따라잡음: 처음 쓰는 길의 클래스 적재 · 모델 첫 표시). 남은 연출은 첫 영상의 filmReset 이 끝냄
            int wait = 40;
            // 2026-11-15 직업 전용 2D 그림 몸풀기 (처음 보는 큰 그림은 몇 틱 늦게 나타났음 — CI 43668850426 팬텀 버스트 3인칭 폭발 5장): 눈앞 2칸에 아주 작게 모든 칸을 한 번씩
            // 2026-11-15 직업마다 그림판 (팬텀 아처 pa_ · 아스널 킹 ak_ · 블레이드 레인저 br_): 영상 목록에 있는 직업 것만
            java.util.Set<String> warmPrefixes = new java.util.LinkedHashSet<>();
            for (String fr : FILM_RUNES) {
                if (!fr.startsWith("job:")) continue;
                String[] jp = fr.split(":");
                String pre = jp.length > 1 ? mmorpg.fabric.job.PhantomArcher.vfxPrefix(jp[1]) : null;
                if (pre != null) warmPrefixes.add(pre);
            }
            Tasks.later(4, () -> {
                if (p.isRemoved()) return;
                Vec3 eye = p.getEyePosition();
                for (String pre : warmPrefixes) {
                    int t = mmorpg.fabric.vfx.Vfx.warm(p.level(), eye.add(p.getViewVector(1F).scale(2.0)), pre);
                    log("film warm sprites " + pre + " " + t + " ticks");
                }
            });
            mmorpg.core.Runes.Rune warm = FILM_RUNES.isEmpty() || census ? null
                    : mmorpg.core.Runes.parseRune(FILM_RUNES.get(0).replace("old:", "").replace(":fp", "").replace(":boss", ""));
            if (warm != null) {
                Tasks.later(10, () -> {
                    if (p.isRemoved()) return;
                    mmorpg.fabric.rune.RuneCast.resetCooldowns(p);
                    log("film warm-up " + FILM_RUNES.get(0) + " " + mmorpg.fabric.rune.RuneCast.castRune(p, warm, false));
                });
                wait = 110;
            }
            Tasks.later(wait, () -> film(p, 1));
            return;
        }
        int i = step - 1;
        for (net.minecraft.world.entity.Entity e : SPAWNED) if (e != null && !e.isRemoved()) e.discard();
        SPAWNED.clear();
        mmorpg.fabric.BasicSlash.lookCards = true; // 2026-11-27 앞 영상이 runepre: (오늘 바꾼 것 끔) 였어도 되돌림
        mmorpg.fabric.rune.RuneSign.enabled = true;
        if (i >= FILM_RUNES.size()) {
            mmorpg.fabric.job.JobSystem.RUNE_WYRD = true;
            mmorpg.fabric.job.JobSystem.BOSS_WYRD = false; // 2026-11-17 보스 위르드식 멈춤 (기본 끔)
            run(server, "tick rate 20");
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            if (census) log("census total seen " + mmorpg.fabric.vfx.PBridge.SEEN + " made " + mmorpg.fabric.vfx.PBridge.made + " dust "
                    + mmorpg.fabric.vfx.PBridge.dusts + " dropped " + mmorpg.fabric.vfx.PBridge.dropped + " noGlyph " + mmorpg.fabric.vfx.PBridge.noGlyph
                    + " cards " + mmorpg.fabric.vfx.PBridge.cards + " solo " + mmorpg.fabric.vfx.PBridge.soloReused);
            say(p, "cam off");
            say(p, "done");
            log("done");
            return;
        }
        mmorpg.fabric.job.JobSystem.RUNE_WYRD = true; // 2026-11-16 앞 영상이 예전 그림 견주기 (old:) 였어도 되돌림
        mmorpg.fabric.job.JobSystem.BOSS_WYRD = false; // 2026-11-17 보스 위르드식 멈춤 (기본 끔)
        if (FILM_RUNES.get(i).startsWith("job:")) {
            jobFilm(p, step, FILM_RUNES.get(i), FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("boss:")) {
            bossFilm(p, step, FILM_RUNES.get(i), FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("motion:")) {
            motionFilm(p, step, FILM_RUNES.get(i).substring(7), FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("bossmodel:")) {
            bossModelFilm(p, step, FILM_RUNES.get(i).substring(10), FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("scene:")) {
            sceneFilm(p, step, FILM_RUNES.get(i).substring(6));
            return;
        }
        if (FILM_RUNES.get(i).equals("harbor")) {
            harborScene(p, step, 0);
            return;
        }
        if (FILM_RUNES.get(i).equals("questboard")) {
            boardScene(p, step, 0);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("fp:")) {
            fpPilotFilm(p, step, FILM_RUNES.get(i).substring(3), FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("common:")) {
            commonFilm(p, step, FILM_RUNES.get(i).substring(7), FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("elem:")) {
            elemFilm(p, step, FILM_RUNES.get(i).substring(5), FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("party:")) {
            partyShots(p, step, y);
            return;
        }
        if (FILM_RUNES.get(i).startsWith("gods:")) {
            godsFilm(p, step, FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1)), y);
            return;
        }
        // 2026-11-17 룬 1인칭 (runefp: — 끝에 :fp)
        String entry = FILM_RUNES.get(i);
        boolean armed = entry.endsWith(":w"); // 2026-12-18 runew: · runefpw: (40렙 영웅 칼을 든 채)
        if (armed) entry = entry.substring(0, entry.length() - 2);
        boolean b6Look = entry.endsWith(":b6"); // 2026-11-28 runeb6: (6돌로 씀)
        if (b6Look) entry = entry.substring(0, entry.length() - 3);
        boolean bossLook = entry.endsWith(":boss"); // 2026-11-18 runeboss: (과녁 가운데 보스)
        if (bossLook) entry = entry.substring(0, entry.length() - 5);
        boolean fpLook = entry.endsWith(":fp");
        if (fpLook) entry = entry.substring(0, entry.length() - 3);
        boolean oldLook = entry.startsWith("old:"); // 2026-11-16 룬 위르드식 견주기 (예전 그림)
        boolean preLook = entry.startsWith("pre:"); // 2026-11-27 오늘 바꾼 것 (룬 시전 서명 · 평타 강화 판 배율) 을 끈 영상
        mmorpg.fabric.job.JobSystem.RUNE_WYRD = !oldLook;
        mmorpg.fabric.BasicSlash.lookCards = !preLook;
        mmorpg.fabric.rune.RuneSign.enabled = !preLook;
        mmorpg.core.Runes.Rune r = mmorpg.core.Runes.parseRune(oldLook || preLook ? entry.substring(4) : entry);
        if (r == null) {
            check("film rune " + FILM_RUNES.get(i), false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p); // 2026-11-13 앞 룬의 남은 연출 · 버프 (신체 강화의 기운 · 하트) 가 이 영상에 남지 않게
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 12");
        mmorpg.fabric.rune.RuneCast.resetCooldowns(p);
        mmorpg.fabric.RpgHealth.healFull(p);
        // 2026-11-28 회복하는 지원 룬 (그로브 블레싱 · 라이프 볼트 · 새크리드 서클 · 에덴 블룸 — 둘레 아군 몫 share): 체력을 40% 로 내려 회복 숫자가 보이게
        if (r.def().truthy("share")) p.setHealth(Math.max(1F, p.getMaxHealth() * 0.4F));
        // 과녁: 모드 영상 (RpgRuneGallery.TARGETS) 과 같은 여섯 자리 — 앞 무리 넷 · 양옆 둘 (두 영상을 나란히 견주게)
        double[][] spots = bossLook ? new double[][] {{-1.8, 2.2}, {2.8, 2.2}} : new double[][] {{0.5, 5.5}, {-1.0, 6.5}, {2.0, 6.0}, {0.5, 8.0}, {-1.8, 2.2}, {2.8, 2.2}};
        if (bossLook) {
            // 2026-11-18 보스 과녁 (허수아비 킹 — 싸움 밖이라 보스 엔진 없이 바닐라 피해, 움직이지 않음 · 쓰러지지 않음): 조준한 과녁 = 필드 가운데
            mmorpg.fabric.mob.BedrockMob b = mmorpg.fabric.mob.RpgEntities.type("rpg:boss_scarecrow_king").create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (b != null) {
                b.snapTo(0.5, y, 6.0, 180F, 0F);
                b.setNoAi(true);
                b.addTag(Monsters.FILM_TARGET_TAG);
                var hp = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(200_000);
                b.setHealth(b.getMaxHealth());
                level.addFreshEntity(b);
                SPAWNED.add(b);
            }
            check("film boss target", b != null && mmorpg.fabric.boss.Bosses.isBossEntity(b));
        }
        for (double[] sp : spots) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(sp[0], y, sp[1]), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                // 2026-11-17 룬 영상의 과녁도 공격하지 않음 (직업 영상과 같은 꼬리표 — 과녁이 달려들며 낸 청록 빛줄기 · 붉은 예고 고리 · 회색 터짐이 룬 영상마다
                // 수십 장 끼어 남은 예전 그림 셈을 흐렸음: CI 43982885199 arrow_trail#73f2ff 433)
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(200_000); // 영상 동안 쓰러지지 않게
                m.setHealth(m.getMaxHealth());
            }
            SPAWNED.add(e);
        }
        String name = "vanilla_" + (fpLook ? (armed ? "runefpw_" : "runefp_") : armed ? "runew_" : "") + (bossLook ? "runeboss_" : "") + r.family() + "_" + r.grade()
                + (oldLook ? "_old" : "") + (preLook ? "_pre" : "") + (b6Look ? "_b6" : "");
        int frames = FILM_FRAMES.get(Math.min(i, FILM_FRAMES.size() - 1));
        if (fpLook) {
            // 2026-11-17 1인칭: 쓴 사람의 눈 (사진기 카메라 끔 — 눈앞 그림도 보임 · 내 뼈 몸 보기 끔, 직업 jobfp 와 같음) — 룬 그림이 1인칭 화면을 덮는지 보기
            if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            say(p, "cam off");
            say(p, "cam first");
        } else {
            // 모드 없는 클라이언트는 1 · 3인칭을 서버가 모름 — 영상 카메라는 3인칭 (몸 둘레 그림 · 판을 봄, 1인칭 눈앞 그림은 숨김)
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
            // 카메라: 모드 영상과 같은 자리 (RpgRuneGallery.film — 영웅 · 초월은 넓게), 사진기가 지금 (옮긴 뒤) 몸 자리를 기준으로 삼음
            boolean big = r.grade().equals("hero") || r.grade().equals("transcend");
            say(p, "cam film 105 " + (big ? "7.6 4.2 1.9" : "7.0 3.6 1.1") + " 3.0 0.6");
            mmorpg.fabric.vfx.PBridge.filmCam(p, 105, big ? 7.6 : 7.0, big ? 4.2 : 3.6, big ? 1.9 : 1.1, 3.0, 0.6);
        }
        if (census) {
            Tasks.later(30, () -> census(p, r, name, step));
            return;
        }
        // 2026-11-13 평타 강화 룬 (피의 칼날 · 검신 강림 …): 칼을 들고 쓴 뒤 평타 넷 (평타마다 붙는 연출 — 검신 강림의 어깨 위 검이 찌름)
        boolean strikeRune = r.family().equals("strike");
        if (strikeRune || armed) {
            run(server, "item replace entity " + NAME + " hotbar.8 with rpg:sword_l40_hero");
            p.getInventory().setSelectedSlot(8);
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8)); // 2026-12-23 장비 칸: 무기 = 9번 칸
        } else {
            p.getInventory().clearContent();
        }
        Tasks.later(30, () -> {
            run(server, "tick rate " + FILM_RATE);
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> {
                censusWatch(name, frames); // 2026-11-16 룬 영상도 파티클 다리 · 그림판 셈 (위르드식 남은 예전 그림 찾기 — 직업 영상과 같은 줄)
                boolean ok = mmorpg.fabric.rune.RuneCast.castRune(p, r, false, b6Look ? 6 : 0);
                check("film cast " + name, ok);
                log("film " + name + " vfx " + mmorpg.fabric.vfx.Vfx.active() + " fx · props " + mmorpg.fabric.vfx.Vfx.propsMade + " · sprites "
                        + mmorpg.fabric.vfx.Vfx.spritesMade);
            });
            if (strikeRune) {
                for (int a = 0; a < 4; a++) {
                    Tasks.later(34 + a * 16, () -> {
                        if (p.isRemoved()) return;
                        net.minecraft.world.entity.Entity best = null;
                        double bd = 1e9;
                        for (net.minecraft.world.entity.Entity e : SPAWNED) {
                            if (e == null || e.isRemoved()) continue;
                            double d = e.distanceToSqr(p);
                            if (d < bd) {
                                bd = d;
                                best = e;
                            }
                        }
                        if (best != null) p.attack(best);
                    });
                }
            }
            Tasks.later(frames + 24, () -> film(p, step + 1));
        });
    }

    /**
     * 2026-11-16 영상 하나의 파티클 다리 · 칠한 그림판 셈 (jobcensus 줄 — 직업 영상과 같은 모양: 보낸 파티클 ID · 글자 표시 · 가루 · 버림 · 카드 · 가장 많이 떠 있던 수 ||
     * 그림판=수@가장 큰 크기): 지금부터 frames 틱 뒤에 로그
     */
    static void censusWatch(String name, int frames) {
        // 2026-11-17 남은 예전 그림의 빛 · 맥락 셈 (SkillFx.diag — 칠한 다리가 그리지 않은 것: 이름#빛@맥락)
        if (mmorpg.fabric.skill.SkillFx.diag == null) mmorpg.fabric.skill.SkillFx.diag = new java.util.TreeMap<>();
        java.util.Map<String, Integer> diag0 = new java.util.TreeMap<>(mmorpg.fabric.skill.SkillFx.diag);
        java.util.Map<String, Integer> seen0 = new java.util.TreeMap<>(mmorpg.fabric.vfx.PBridge.SEEN);
        java.util.Map<String, Integer> used0 = new java.util.TreeMap<>(mmorpg.fabric.vfx.Vfx.USED);
        int[] c0 = {mmorpg.fabric.vfx.PBridge.made, mmorpg.fabric.vfx.PBridge.dusts, mmorpg.fabric.vfx.PBridge.dropped, mmorpg.fabric.vfx.PBridge.noGlyph,
                mmorpg.fabric.vfx.PBridge.cards, mmorpg.fabric.vfx.PBridge.soloReused};
        int[] peak = {0};
        for (int t = 1; t <= frames; t++) Tasks.later(t, () -> peak[0] = Math.max(peak[0], mmorpg.fabric.vfx.PBridge.live()));
        Tasks.later(frames + 1, () -> {
            StringBuilder sb = new StringBuilder();
            for (var e : mmorpg.fabric.vfx.PBridge.SEEN.entrySet()) {
                int d = e.getValue() - seen0.getOrDefault(e.getKey(), 0);
                if (d > 0) sb.append(e.getKey().replace("rpg:", "")).append('=').append(d).append(' ');
            }
            StringBuilder ub = new StringBuilder();
            for (var e : mmorpg.fabric.vfx.Vfx.USED.entrySet()) {
                int d = e.getValue() - used0.getOrDefault(e.getKey(), 0);
                if (d > 0) ub.append(e.getKey()).append('=').append(d).append('@')
                        .append(String.format(java.util.Locale.ROOT, "%.2f", mmorpg.fabric.vfx.Vfx.SIZE_MAX.getOrDefault(e.getKey(), 0.0))).append(' ');
            }
            log("jobcensus " + name + " made " + (mmorpg.fabric.vfx.PBridge.made - c0[0]) + " dust " + (mmorpg.fabric.vfx.PBridge.dusts - c0[1]) + " dropped "
                    + (mmorpg.fabric.vfx.PBridge.dropped - c0[2]) + " noGlyph " + (mmorpg.fabric.vfx.PBridge.noGlyph - c0[3]) + " cards "
                    + (mmorpg.fabric.vfx.PBridge.cards - c0[4]) + " solo " + (mmorpg.fabric.vfx.PBridge.soloReused - c0[5]) + " peak " + peak[0] + " | "
                    + sb.toString().trim() + " || sheets " + ub.toString().trim());
            // 2026-11-17 남은 예전 그림 (많은 차례 30개) — 따로 한 줄 (jobcensus 줄을 읽는 셈 도구가 그대로 읽게)
            List<java.util.Map.Entry<String, Integer>> miss = new ArrayList<>();
            for (var e : mmorpg.fabric.skill.SkillFx.diag.entrySet()) {
                int d = e.getValue() - diag0.getOrDefault(e.getKey(), 0);
                if (d > 0) miss.add(java.util.Map.entry(e.getKey(), d));
            }
            miss.sort((a, b) -> b.getValue() - a.getValue());
            StringBuilder mb = new StringBuilder();
            for (int k = 0; k < Math.min(30, miss.size()); k++) mb.append(miss.get(k).getKey()).append('=').append(miss.get(k).getValue()).append(' ');
            log("jobmiss " + name + " " + mb.toString().trim());
        });
    }

    /** 2026-11-17 보스 영상의 장 수 (부름 60틱 · 등장 · 싸움 — 패턴 사이를 줄여 여럿이 나오게) */
    static final int BOSS_FRAMES = 420;
    /** 2026-12-26 헬 영상: 패턴 열 가지를 차례로 (BossHel.DEMO — 등장 · 입장 연출 뒤 약 45초) */
    static final int HEL_DEMO_FRAMES = 1300;
    /** 2026-12-26 헬 덧붙임 영상 (boss:hel:more — BossHel.DEMO_MORE: 새 패턴 · 연계 · 싸움터, 각성 뒤 2페이즈까지) */
    static final int HEL_MORE_FRAMES = 2400;
    /** 2026-12-26 다른 필드 보스 덧붙임 영상 (boss:<키>:more — BossMore: 광역 기믹 둘 · 2단계 · 한 번 더 — 공허의 기사 2단계 붕괴가 길어 110초) */
    static final int MORE_FRAMES = 2200;
    /** 2026-12-27 로키 레이드 영상 (BossLoki.DEMO — 1페이즈 · 협동 · 막간극 · 깨진 가면 · 2페이즈 · 아는 얼굴들) · 이야기 로키 (「멈칫」 · 「…헬.」 까지) */
    static final int LOKI_FRAMES = 2600;
    /** 2026-12-27 로키 3판 boss:loki:more (막간극 → 깨진 가면 → 새 패턴 · 협동 → 라그나로크 — BossLoki.DEMO_MORE) */
    static final int LOKI_MORE_FRAMES = 2800;
    static final int LOKI_STORY_FRAMES = 2000;
    /** 2027-01-01 발드르 레이드 영상 (BossBaldr.DEMO — 1페이즈 · 협동 넷) · boss:baldr:more (일식 → 한밤 → 새벽 — DEMO_MORE) */
    static final int BALDR_FRAMES = 2500;
    static final int BALDR_MORE_FRAMES = 2150;
    /** 이야기 로키 영상: 체력 절반으로 (「멈칫」) · 쓰러뜨림 (「…헬.」) 틱 (부른 뒤) */
    static final int LOKI_HALF_AT = 520;
    static final int LOKI_KILL_AT = 1180;
    /** 2026-12-19 신의 시험 영상 (등장 · 1페이즈 패턴 다섯 · 2페이즈 · 큰 북 · 풍년가 · 통과 인사) */
    static final int TRIAL_FRAMES = 1150;
    /** 2026-12-19 5장 자리 연출 영상의 장 수 (가장 긴 「2차 전직의 큰 기억」 + 뒤의 검은 틈 + 앞뒤) */
    static final int SCENE_FRAMES = 960;

    /**
     * 2026-12-19 5장 자리 연출 영상 (scene:&lt;이름&gt; — Ch5Scenes.film: 그 연출 자리로 옮겨 바로 틂 · 섬 맵 세계에서만): 연출 카메라를 그대로 찍음 (films/vanilla_scene_&lt;이름&gt;)
     */
    private static void sceneFilm(ServerPlayer p, int step, String which) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        if (which.startsWith("tut_")) {
            tutFilm(p, step, which.substring(4));
            return;
        }
        if (which.equals("book_job")) {
            bookJobFilm(p, step);
            return;
        }
        if (which.equals("chars")) {
            charsFilm(p, step);
            return;
        }
        if (which.equals("leisure")) {
            leisureFilm(p, step);
            return;
        }
        if (which.equals("uipages")) {
            uiPagesFilm(p, step);
            return;
        }
        if (which.equals("runebar")) {
            runeBarFilm(p, step);
            return;
        }
        if (which.equals("weaponui")) {
            weaponUiFilm(p, step);
            return;
        }
        if (which.startsWith("skins")) { // skins · skins_fp (14 모두) · skins_<종류> · skins_fp_<종류> (그 종류만 — 맨 앞은 스킨 없는 레바테인)
            boolean fp = which.startsWith("skins_fp");
            String type = which.substring(fp ? 8 : 5);
            jobSkinFilm(p, step, fp, type.isEmpty() ? null : type.substring(1), which);
            return;
        }
        if (which.startsWith("concept")) { // concept_<컨셉> (3인칭 한 바퀴 · 끝에 밤) · conceptfp_<컨셉> (1인칭 — 들고 있다가 평타 두 번)
            boolean fp = which.startsWith("conceptfp_");
            conceptFilm(p, step, fp, which.substring(which.indexOf('_') + 1), which);
            return;
        }
        if (which.startsWith("slashcolor")) { // slashcolor (3인칭) · slashcolorfp (1인칭): 평타 색 — 무기마다 (2차 전직 전) → 2차 직업마다
            slashColorFilm(p, step, which.endsWith("fp"), which);
            return;
        }
        if (which.startsWith("power")) { // power_<컨셉> (3인칭) · powerfp_<컨셉> (1인칭): 초월 무기의 특수 능력 (열매 다섯 → 흰 가지 창)
            boolean fp = which.startsWith("powerfp_");
            powerFilm(p, step, fp, which.substring(which.indexOf('_') + 1), which);
            return;
        }
        if (which.equals("tutorial_path")) {
            tutorialPathFilm(p, step);
            return;
        }
        if (which.equals("tower")) {
            towerFilm(p, step);
            return;
        }
        if (which.equals("raidui")) {
            raidUiFilm(p, step);
            return;
        }
        if (which.equals("mountkeys")) {
            mountKeysFilm(p, step);
            return;
        }
        if (which.equals("graves")) { // 묘비 늘어놓기 (무기 열두 종)
            gravesFilm(p, step);
            return;
        }
        if (which.startsWith("grave")) { // grave (허수아비 킹) · grave_<보스 키>
            graveFilm(p, step, which.length() > 6 ? which.substring(6) : "scarecrow_king", which);
            return;
        }
        if (which.startsWith("raid_")) {
            raidFilm(p, step, which.substring(5), 0);
            return;
        }
        if (!mmorpg.fabric.field.FieldWorld.isField(level)) {
            check("film scene " + which + ": field world", false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p); // 앞 영상에서 열린 창 (보스 도전 창 등)
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        // 먼저 그 자리 둘레 땅을 불러옴 (섬 맵 청크가 생김) · 2026-12-19 6장 (ch6_phantom · ch6_messenger — Ch6Scenes)
        // 2026-12-27 8장 (ch8_curtain · ch8_faces — 엔드의 무대 · ch8_watchers — 틈 앞)
        // 2026-12-29 9장 (ch9_empty — 산허리 논 · ch9_swallow · ch9_finale — 벼락받이 사당 마당)
        int len = which.startsWith("ch9_") ? mmorpg.fabric.quest.Ch9Scenes.film(p, which) : which.startsWith("ch8_") ? mmorpg.fabric.quest.Ch8Scenes.film(p, which)
                : which.startsWith("ch7_") ? mmorpg.fabric.quest.Ch7Scenes.film(p, which)
                : which.startsWith("ch6_") ? mmorpg.fabric.quest.Ch6Scenes.film(p, which) : mmorpg.fabric.quest.Ch5Scenes.film(p, which);
        if (len <= 0) {
            check("film scene " + which, false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        // 연출은 옮긴 뒤 100틱에 시작 — 그 20틱 앞부터 찍음
        Tasks.later(80, () -> {
            if (p.isRemoved()) return;
            p.getAbilities().flying = false;
            p.getAbilities().mayfly = false;
            p.onUpdateAbilities();
            mmorpg.fabric.RpgHealth.healFull(p);
            run(server, "tick rate " + JOB_FILM_RATE);
            int frames = Math.min(SCENE_FRAMES, len - 80 + 20);
            String name = "vanilla_scene_" + which;
            // 찍는 동안 쓰러지지 않게 (큰 기억 뒤의 추적자 무리)
            for (int t = 20; t < frames; t += 20) Tasks.later(t, () -> {
                if (!p.isRemoved()) mmorpg.fabric.RpgHealth.healFull(p);
            });
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> censusWatch(name, frames));
            Tasks.later(frames + 20, () -> {
                // 남은 것 정리 (밤 하늘 · 안개는 연출이 걷음)
                film(p, step + 1);
            });
        });
    }

    /**
     * 2026-12-28 튜토리얼 마지막 걸음 「길라잡이」 (scene:tutorial_path — films/vanilla_scene_tutorial_path · 사용자 "길라잡이가 있다는 정도만 하는 퀘스트로 넣어"):
     * 걸음 안내 (큰 글자 · 채팅 · 오른쪽 판) → 메뉴 홈 (제목 줄 「▶ 가운데 이정표」 · 이정표 고리) → 길라잡이 창을 열면 해냄 (✔). 끝나기 전에 걸음을 되돌려
     * 튜토리얼 끝 · 대장간 퀘스트가 이어지지 않게
     */
    /**
     * 2026-12-29 무한의 탑 (scene:tower — 섬 맵 세계 · films/vanilla_scene_tower): 한마당 광장 남쪽 탑의 문 · 순위 게시판 → 문으로 들어서면 탑 창 (전체 · 전투력 · 직업 ·
     * 2차 탭) → 도전 (10층 큰 수문장 — 새벽 회랑) → 깸 · 빛기둥 → 11층 (서리 회랑 — 무대를 테마로 다시 지음) → 깸 → 나가기 발판 → 광장으로
     */
    private static void towerFilm(ServerPlayer p, int step) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        if (!mmorpg.fabric.field.FieldWorld.isField(level)) {
            check("film scene tower: field world", false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        if (mmorpg.fabric.job.JobSystem.jobOf(p).isEmpty()) mmorpg.fabric.job.JobSystem.setJob(p, "swordsman");
        if (mmorpg.fabric.RpgData.of(p).lvmax() < 60) {
            p.setExperienceLevels(60);
            mmorpg.fabric.RpgPlayers.update(p, mmorpg.fabric.RpgData.of(p).withLvmax(60));
        }
        mmorpg.fabric.RpgHealth.healFull(p);
        // 순위표가 비지 않게 (이번 주 기록 · 전투력)
        String[][] fake = {{"t_f1", "라그나", "warrior", "giantslayer", "31"}, {"t_f2", "하늬바람", "priest", "warlock", "28"}, {"t_f3", "서리꽃", "mage", "arcmage", "27"},
            {"t_f4", "검은달", "assassin", "pierrot", "24"}, {"t_f5", "볏단", "paladin", "thunderlord", "22"}, {"t_f6", "모래바람", "archer", "arsenalking", "19"},
            {"t_f7", "은빛칼", "swordsman", "bloodknight", "17"}, {"t_f8", "작은별", "swordsman", "", "12"}};
        long now = System.currentTimeMillis();
        for (int i = 0; i < fake.length; i++) {
            String[] f = fake[i];
            mmorpg.fabric.tower.TowerSystem.testRecord(f[0], f[1], f[2], f[3], Integer.parseInt(f[4]), 60_000 + 7_131L * i, now - 100_000 + i);
            mmorpg.fabric.tower.TowerSystem.testCp(f[0], f[1], f[2], f[3], 18_000 - 1_300L * i);
        }
        mmorpg.fabric.tower.TowerSystem.testSetFloor(p, 9, 74_250);
        Vec3 gate = mmorpg.fabric.tower.TowerSystem.gate();
        if (gate == null) {
            check("tower: gate position", false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        int frames = 900;
        int f0 = 80;
        // 문 앞 (광장 쪽 — 북에서 남을 봄) → 게시판 앞 → 문으로
        Vec3 view = gate.add(2.0, 0, -7.5);
        level.getChunk(BlockPos.containing(view));
        p.teleportTo(level, view.x, view.y, view.z, java.util.Set.of(), 15F, -12F, true);
        Vec3 boardAt = mmorpg.fabric.tower.TowerSystem.board();
        if (boardAt != null) {
            Vec3 bv = boardAt.add(-1.2, 0, -4.6);
            Tasks.later(f0 + 35, () -> p.teleportTo(level, bv.x, bv.y, bv.z, java.util.Set.of(), -14F, -6F, true));
        }
        Tasks.later(10, () -> check("tower: gate · board built", mmorpg.fabric.tower.TowerSystem.testGate(level)));
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_tower " + frames);
            Tasks.later(3, () -> censusWatch("vanilla_scene_tower", frames));
        });
        Tasks.later(f0 + 20, () -> check("tower: board text lists the top", mmorpg.fabric.tower.TowerSystem.gateInfo().contains("라그나")));
        // 문으로 들어섬 → 창
        Tasks.later(f0 + 60, () -> p.teleportTo(level, gate.x, gate.y, gate.z - 0.2, java.util.Set.of(), 180F, 0F, true));
        Tasks.later(f0 + 80, () -> {
            VanillaMenu.MenuGui g = VanillaMenu.current(p);
            if (g == null || g.page != VanillaMenu.Page.TOWER) mmorpg.fabric.tower.TowerSystem.open(p);
            g = VanillaMenu.current(p);
            check("tower: walking into the gate opens the tower window", g != null && g.page == VanillaMenu.Page.TOWER);
        });
        String[][] tabs = {{"cp", null}, {"job:swordsman", "swordsman"}, {"job:warlock", "priest"}, {"all", null}};
        for (int i = 0; i < tabs.length; i++) {
            String[] tb = tabs[i];
            Tasks.later(f0 + 120 + 40 * i, () -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                if (g == null) return;
                g.towerBoard = tb[0];
                g.towerJob = tb[1];
                g.towerPage = 0;
                g.refresh();
            });
        }
        // 도전 (10층 — 큰 수문장)
        Tasks.later(f0 + 290, () -> {
            mmorpg.fabric.ui.Forms.close(p);
            p.closeContainer();
            String why = mmorpg.fabric.tower.TowerRun.enter(p);
            check("tower: enter floor 10 (" + why + ")", why == null && mmorpg.fabric.tower.TowerRun.state(p).startsWith("intro 10 "));
        });
        Tasks.later(f0 + 380, () -> check("tower: guard fight " + mmorpg.fabric.tower.TowerRun.state(p), mmorpg.fabric.tower.TowerRun.state(p).startsWith("fight 10")
                && !mmorpg.fabric.tower.TowerRun.mobs(p).isEmpty()));
        Tasks.later(f0 + 470, () -> mmorpg.fabric.tower.TowerSystem.testKillAll(p));
        Tasks.later(f0 + 490, () -> check("tower: floor 10 cleared " + mmorpg.fabric.tower.TowerRun.state(p), mmorpg.fabric.tower.TowerRun.state(p).startsWith("clear 10")));
        Tasks.later(f0 + 540, () -> {
            Vec3 mid = mmorpg.fabric.tower.TowerSystem.testMid(0);
            p.teleportTo(p.level(), mid.x, mid.y, mid.z + 0.2, java.util.Set.of(), 180F, -10F, true);
        });
        Tasks.later(f0 + 600, () -> {
            check("tower: ascended to floor 11 " + mmorpg.fabric.tower.TowerRun.state(p), mmorpg.fabric.tower.TowerRun.state(p).contains(" 11 "));
            check("tower: floor rebuilt in the frost theme (" + mmorpg.fabric.tower.TowerSystem.testMarker(0) + ")",
                    mmorpg.fabric.tower.TowerSystem.testMarker(0).contains("light_blue_concrete"));
        });
        Tasks.later(f0 + 720, () -> {
            int n = 0;
            while (mmorpg.fabric.tower.TowerRun.state(p).startsWith("fight 11") && n++ < 3) mmorpg.fabric.tower.TowerSystem.testKillAll(p);
        });
        Tasks.later(f0 + 760, () -> mmorpg.fabric.tower.TowerSystem.testKillAll(p));
        Tasks.later(f0 + 800, () -> {
            check("tower: floor 11 cleared " + mmorpg.fabric.tower.TowerRun.state(p), mmorpg.fabric.tower.TowerRun.state(p).startsWith("clear 11"));
            Vec3 ex = mmorpg.fabric.tower.TowerSystem.testExit(0);
            p.teleportTo(p.level(), ex.x, ex.y, ex.z, java.util.Set.of(), 0F, 0F, true);
        });
        Tasks.later(f0 + 860, () -> check("tower: left by the exit pad → plaza", !mmorpg.fabric.tower.TowerRun.inRun(p) && p.level() == level));
        Tasks.later(f0 + frames + 40, () -> film(p, step + 1));
    }

    private static void tutorialPathFilm(ServerPlayer p, int step) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.removeTag(mmorpg.fabric.quest.Pathfinder.OPENED_TAG);
        int was = mmorpg.fabric.quest.Guide.testState(p, 4);
        int frames = 200;
        int f0 = 40;
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_tutorial_path " + frames);
            Tasks.later(3, () -> censusWatch("vanilla_scene_tutorial_path", frames));
        });
        Tasks.later(f0, () -> mmorpg.fabric.quest.Guide.testGo(p, 5));
        Tasks.later(f0 + 20, () -> check("tutorial: last step = pathfinder", "pathfinder".equals(mmorpg.fabric.quest.Guide.focus(p))));
        Tasks.later(f0 + 70, () -> VanillaMenu.open(p, VanillaMenu.Page.HOME));
        Tasks.later(f0 + 120, () -> VanillaMenu.open(p, VanillaMenu.Page.PATH));
        Tasks.later(f0 + 146, () -> {
            check("tutorial: opening the guide marks it", p.entityTags().contains(mmorpg.fabric.quest.Pathfinder.OPENED_TAG));
            check("tutorial: pathfinder step done", mmorpg.fabric.quest.Guide.testState(p, was) == -5);
            mmorpg.fabric.quest.QuestTracker.update(p);
        });
        Tasks.later(f0 + 175, p::closeContainer);
        Tasks.later(f0 + frames + 30, () -> film(p, step + 1));
    }

    /**
     * 2026-12-28 낚시터 창 · 사람 창 (scene:uipages — films/vanilla_scene_uipages · 사용자 "낚시터도 UI새로 만들고 사람한테 shift 우클릭해서 나오는 창도 UI
     * 만들고"): 낚시터 탭 넷 (낚싯대 · 팔기 · 요리 · 그물) → 사람 창 (나를 그 사람으로 — 초상 · 장비 · 스탯 · 큰 단추)
     */
    /**
     * 2026-12-28 룬 칸 (HUD 오른쪽 3 × 2 — 직업 스킬 칸과 같은 모양) · 룬 모드 핫바의 쿨타임 덮개 (사용자 "엔더진주 던지면 템창에서 먼가 올라오고 그게
     * 내려가야 작동하듯이"): F → 숫자 1 · 2 · 3 (진짜 키) → 핫바 칸 덮개 · HUD 칸 덮개가 줄어드는 것
     */
    /** 2차 직업 무기 스킨 영상: 스킨 하나의 장 수 (3인칭 = 한 바퀴 · 1인칭 = 쉬다가 한 번 휘두름) */
    static final int SKIN_TURN = 32, SKIN_FP = 28;

    /**
     * 2026-12-29 2차 직업 무기 스킨 14 (skin_&lt;직업&gt;): 3인칭 (scene:skins — 사진기는 그대로 · 사람이 한 바퀴 돎) · 1인칭 (scene:skins_fp — 들고 있다가 평타 한 번, 끝에 꾸미기 창
     * 무기 칸 두 쪽). 사진기는 영상을 찍는 동안 카메라 명령을 받지 않아 둘로 나눔
     */
    private static void jobSkinFilm(ServerPlayer p, int step, boolean fp, String type, String which) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.closeContainer();
        int y = p.getBlockY();
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 4");
        mmorpg.fabric.RpgHealth.healFull(p);
        List<mmorpg.fabric.cosmetic.CosmeticDefs.Def> skins = new ArrayList<>();
        if (type != null) skins.add(null); // 스킨 없는 무기
        for (var d : mmorpg.fabric.cosmetic.CosmeticDefs.of("weapon", type)) if (d.id().startsWith("skin_")) skins.add(d);
        check("skins: job weapon skins " + skins.size(), type == null ? skins.size() == 14 : skins.size() >= 2);
        String name = "vanilla_scene_" + which;
        int per = type != null ? 46 : fp ? SKIN_FP : SKIN_TURN;
        int page = fp && type == null ? 70 : 0;
        int frames = per * skins.size() + page;
        List<net.minecraft.world.entity.LivingEntity> foes = new ArrayList<>();
        if (fp) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(0.5, y, 4.2), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(2_000_000);
                m.setHealth(m.getMaxHealth());
                foes.add(m);
            }
            SPAWNED.add(e);
            if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            say(p, "cam off");
            say(p, "cam first");
        } else {
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            say(p, "cam film 0 5.4 1.9 1.05 0 0");
            mmorpg.fabric.vfx.PBridge.filmCam(p, 0, 5.4, 1.9, 1.05, 0, 0);
        }
        java.util.function.IntConsumer wear = i -> {
            var d = skins.get(i);
            Item it = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg((d == null ? type : d.weapon()) + "_laevateinn_l40"));
            if (d == null) {
                mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null);
                equipHeld(p, new ItemStack(it));
                return;
            }
            mmorpg.fabric.cosmetic.Cosmetics.give(p, d.id());
            String why = mmorpg.fabric.cosmetic.Cosmetics.equip(p, d.id());
            equipHeld(p, new ItemStack(it));
            check("skins: wear " + d.id() + (why == null ? "" : " " + why), why == null && d.id().equals(VanillaCosmetics.lookOf(p).weaponSkin(d.weapon())) && FpFrames.hasDesign(d.design()));
        };
        wear.accept(0);
        int f0 = 40;
        Tasks.later(20, () -> {
            // 가방 전체를 다시 보낼 때도 처음부터 스킨 (전에는 그 뒤 칸 하나로 덮어 한 장 번쩍였음)
            List<ItemStack> all = new ArrayList<>();
            for (var s : p.inventoryMenu.slots) all.add(s.getItem().copy());
            var r = VanillaPackets.rewrite(p, new net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket(0, p.inventoryMenu.getStateId(), all, ItemStack.EMPTY));
            int marked = 0;
            if (r instanceof net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket c) for (ItemStack s : c.items()) if (!s.isEmpty() && VanillaCosmetics.skinned(s)) marked++;
            check("skins: whole inventory packet carries the skin mark on one weapon (" + marked + ")", marked == 1);
            if (type != null && "dagger".equals(type)) check("skins: dagger hold arm shown", FpArms.holdsDagger(p));
        });
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film " + name + " " + frames);
        });
        for (int i = 0; i < skins.size(); i++) {
            int k = i;
            int at = f0 + per * i;
            if (i > 0) Tasks.later(at, () -> wear.accept(k));
            Tasks.later(at + 9, () -> p.inventoryMenu.sendAllDataToRemote()); // 스탯이 바뀐 때처럼 가방 전체를 다시 (번쩍이지 않는지)
            Tasks.later(at + 19, () -> p.inventoryMenu.sendAllDataToRemote());
            if (fp) {
                for (int hit : type != null ? new int[] {14, 29} : new int[] {11}) {
                    Tasks.later(at + hit, () -> {
                        var e = nearest(p.position(), foes);
                        if (!p.isRemoved() && e != null) p.attack(e);
                    });
                }
            } else {
                for (int q = 0; q < per; q++) {
                    float yaw = 360F * q / per;
                    Tasks.later(at + q, () -> {
                        if (!p.isRemoved()) p.teleportTo(level, 0.5, y, 0.5, java.util.Set.of(), yaw, 4F, true);
                    });
                }
            }
        }
        if (page > 0) {
            int at = f0 + per * skins.size() + 4;
            Tasks.later(at, () -> {
                mmorpg.fabric.job.JobSystem.setJob(p, "warlock");
                VanillaMenu.open(p, VanillaMenu.Page.COSMETIC);
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("skins: cosmetic page (weapon tab)", g != null && g.page == VanillaMenu.Page.COSMETIC && "weapon".equals(g.cosTab));
                List<mmorpg.fabric.cosmetic.CosmeticDefs.Def> list = VanillaCosmeticPage.weapons(p, mmorpg.fabric.cosmetic.CosmeticDefs.of("weapon", null));
                check("skins: my job's skin first " + list.get(0).id(), list.get(0).id().equals("skin_warlock") && list.subList(0, 14).stream().allMatch(d -> d.id().startsWith("skin_")));
            });
            Tasks.later(at + 34, () -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                if (g == null) return;
                g.cosPage = 1;
                g.refresh();
                check("skins: second page", g.cosPage == 1);
            });
            Tasks.later(at + 60, () -> {
                p.closeContainer();
                mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null);
            });
        } else Tasks.later(f0 + frames + 2, () -> mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null));
        Tasks.later(f0 + frames + 24, () -> film(p, step + 1));
    }

    /** 컨셉 무기 영상: 종류 하나의 장 수 (3인칭 = 한 바퀴 · 1인칭 = 쉬다가 평타 두 번) · 밤 장면의 장 수 */
    static final int CONCEPT_TURN = 36, CONCEPT_FP = 40, CONCEPT_NIGHT = 24;

    /**
     * 2026-12-29 모양부터 새로 그린 컨셉 무기 (사용자 "무기 디자인 새로 하나 씩 뽑자" — 심해부터): 그 컨셉의 종류를 차례로 들고
     * 3인칭 (scene:concept_&lt;컨셉&gt; — 사진기는 그대로 · 사람이 한 바퀴 돎, 끝에 밤 셋) · 1인칭 (scene:conceptfp_&lt;컨셉&gt; — 들고 있다가 평타 두 번 · 활 · 완드는 쏨)
     */
    private static void conceptFilm(ServerPlayer p, int step, boolean fp, String name, String which) {
        // 2027-01-02 컨셉__종류 (concept_gold__tome) = 그 종류만 (새 무기 종류를 짧게 봄)
        int dot = name.indexOf("__");
        String key = dot < 0 ? name : name.substring(0, dot);
        String onlyType = dot < 0 ? null : name.substring(dot + 2);
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        run(server, "time set noon");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.closeContainer();
        mmorpg.core.WeaponConcepts.Concept concept = mmorpg.core.WeaponConcepts.get(key);
        check("concept film: " + key, concept != null);
        if (concept == null) {
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null);
        int y = p.getBlockY();
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 4");
        mmorpg.fabric.RpgHealth.healFull(p);
        List<String> types = onlyType == null ? mmorpg.core.WeaponConcepts.types(concept) : List.of(onlyType);
        int weaponLevel = concept.levels().get(concept.levels().size() - 1);
        // 2026-12-30 앞 영상의 직업이 남으면 ("해당하는 무기가 아닙니다") · 레벨이 모자라면 (공허 = 50렙) 평타가 바닐라 휘두르기로 나감
        if (!mmorpg.fabric.job.JobSystem.jobOf(p).isEmpty()) mmorpg.fabric.job.JobSystem.setJob(p, "");
        if (p.experienceLevel < weaponLevel) {
            p.setExperienceLevels(weaponLevel);
            mmorpg.fabric.RpgPlayers.checkLevelUp(p);
        }
        List<String> night = fp || onlyType != null ? List.of() : List.of("sword", "shield", "scythe");
        int per = fp ? CONCEPT_FP : CONCEPT_TURN;
        int frames = per * types.size() + CONCEPT_NIGHT * night.size();
        List<net.minecraft.world.entity.LivingEntity> foes = new ArrayList<>();
        if (fp) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(0.5, y, 4.2), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(2_000_000);
                m.setHealth(m.getMaxHealth());
                foes.add(m);
            }
            SPAWNED.add(e);
            if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            say(p, "cam off");
            say(p, "cam first");
        } else {
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            say(p, "cam film 0 5.4 1.9 1.05 0 0");
            mmorpg.fabric.vfx.PBridge.filmCam(p, 0, 5.4, 1.9, 1.05, 0, 0);
        }
        java.util.function.Consumer<String> hold = t -> {
            Item it = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg(mmorpg.core.WeaponConcepts.id(t, key, weaponLevel).replace("rpg:", "")));
            check("concept film: " + t + " " + key, it instanceof RpgWeaponItem && (t + "_c_" + key).equals(FpFrames.designOf(it)));
            equipHeld(p, new ItemStack(it));
        };
        hold.accept(types.get(0));
        int f0 = 40;
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_" + which + " " + frames);
        });
        for (int i = 0; i < types.size() + night.size(); i++) {
            boolean dark = i >= types.size();
            String t = dark ? night.get(i - types.size()) : types.get(i);
            int at = dark ? f0 + per * types.size() + CONCEPT_NIGHT * (i - types.size()) : f0 + per * i;
            int n = dark ? CONCEPT_NIGHT : per;
            if (i > 0) Tasks.later(at, () -> hold.accept(t));
            if (i == types.size()) Tasks.later(at, () -> run(server, "time set midnight"));
            if (fp) {
                boolean ranged = t.equals("bow") || t.equals("wand");
                for (int hit : new int[] {14, 26}) {
                    Tasks.later(at + hit, () -> {
                        if (p.isRemoved()) return;
                        var e = nearest(p.position(), foes);
                        if (ranged) { // 2026-12-30 우클릭은 모드 없는 클라이언트의 스킬 키라 쏘지 않았음 (활 · 완드가 가만히 찍힘) → 평타를 바로 쏨
                            mmorpg.fabric.RpgCombat.fireRanged(p, p.getMainHandItem(), mmorpg.core.Weapons.conceptWeapon(t, key, weaponLevel), e);
                            return;
                        }
                        if (e != null) p.attack(e);
                    });
                }
            } else {
                for (int q = 0; q < n; q++) {
                    float yaw = 360F * q / n;
                    Tasks.later(at + q, () -> {
                        if (!p.isRemoved()) p.teleportTo(level, 0.5, y, 0.5, java.util.Set.of(), yaw, 4F, true);
                    });
                }
            }
        }
        Tasks.later(f0 + frames + 2, () -> run(server, "time set noon"));
        Tasks.later(f0 + frames + 24, () -> film(p, step + 1));
    }

    /** 평타 색 영상: 한 차림 (직업 · 무기) 의 장 수 · 때리는 틱 */
    static final int TINT_LOOK = 42;
    static final int[] TINT_HITS = {6, 17, 28};
    /** 활 · 완드는 두 번 (완드는 시전 10틱 뒤에 나감 — 공속 1.6배의 재사용 대기 20틱) */
    static final int[] TINT_BOW = {6, 28}, TINT_WAND = {1, 22};
    /** 평타 색 영상의 차림 {직업 ("" = 없음), 무기 종류, 컨셉 (, 무기 스킨)} — 직업이 있어도 색은 든 무기의 것 */
    static final String[][] TINT_LOOKS = {{"", "sword", "bamboo"}, {"", "sword", "flame"}, {"", "sword", "void"}, {"", "axe", "tide"}, {"", "dagger", "coral"},
            {"", "hammer", "gold"}, {"", "bow", "frost"}, {"", "wand", "rune"}, {"swordmaster", "sword", "frost"},
            {"swordmaster", "sword", "laevateinn"}, {"bloodknight", "sword", "thunder"}, {"giantslayer", "axe", "gold"}, {"frostraider", "axe", "laevateinn"},
            {"thunderlord", "hammer", "bluesteel"}, {"darkknight", "hammer", "mistilteinn"}, {"arcmage", "wand", "gold"}, {"necromancer", "wand", "void"},
            {"arsenalking", "bow", "worldtree"}, {"bladeranger", "bow", "abyss"}, {"trickster", "dagger", "mistilteinn"}, {"pierrot", "dagger", "rune"},
            {"", "sword", "iron", "sakura_sword"}, {"darkknight", "hammer", "steel", "skin_darkknight"}, {"priest", "scepter", "abyss"},
            {"saint", "scepter", "laevateinn"}};

    /**
     * 2027-01-01 평타 색 = 든 무기의 색 (core SlashColors — 사용자 "그냥 무기 색에 따라서 바뀌게 해야겠다"): 차림마다 평타 세 번.
     * scene:slashcolor (3인칭 — 평타 영상과 같은 사진기) · scene:slashcolorfp (1인칭). 휘두를 때마다 그 차림의 색이 나갔는지 확인
     */
    private static void slashColorFilm(ServerPlayer p, int step, boolean fp, String which) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        run(server, "time set noon");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.closeContainer();
        mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null);
        int y = p.getBlockY();
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 " + (fp ? 4 : 10));
        if (p.experienceLevel < 60) {
            p.setExperienceLevels(60);
            mmorpg.fabric.RpgPlayers.checkLevelUp(p);
        }
        mmorpg.fabric.RpgPlayers.setStat(p, "dex", 60); // 공속 1.6배
        // 가까운 과녁 (근접 · 앞 3.2칸) 과 먼 과녁 (활 · 완드 · 홀 — 왼쪽 앞: 날아가는 빛이 옆으로 보이게)
        List<net.minecraft.world.entity.LivingEntity> foes = new ArrayList<>();
        for (double[] t : new double[][] {{0.5, 3.4}, {3.4, 7.4}}) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(t[0], y, t[1]), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(9_000_000);
                m.setHealth(m.getMaxHealth());
                foes.add(m);
            }
            SPAWNED.add(e);
        }
        if (fp) {
            if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            say(p, "cam off");
            say(p, "cam first");
        } else {
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
            // 평타 영상보다 높이 (가로 베기의 누운 판이 넓은 면으로 보이게)
            say(p, "cam film 125 5.40 4.20 0.90 1.6 1.00");
            mmorpg.fabric.vfx.PBridge.filmCam(p, 125, 5.4, 4.2, 0.9, 1.6, 1.0);
        }
        java.util.function.IntConsumer wear = i -> {
            String[] k = TINT_LOOKS[i];
            mmorpg.fabric.rune.RuneKit.filmReset(p);
            mmorpg.fabric.job.JobSystem.setJob(p, k[0]);
            mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null);
            if (k.length > 3) {
                mmorpg.fabric.cosmetic.Cosmetics.give(p, k[3]);
                mmorpg.fabric.cosmetic.Cosmetics.equip(p, k[3]);
            }
            List<Integer> lv = mmorpg.core.WeaponConcepts.get(k[2]).levels();
            Item it = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg(mmorpg.core.WeaponConcepts.id(k[1], k[2], lv.get(lv.size() - 1)).replace("rpg:", "")));
            check("slash color: " + String.join(" ", k), it instanceof RpgWeaponItem && k[0].equals(mmorpg.fabric.job.JobSystem.jobOf(p)));
            equipHeld(p, new ItemStack(it));
            mmorpg.fabric.RpgHealth.healFull(p);
        };
        wear.accept(0);
        int f0 = 40;
        int frames = TINT_LOOK * TINT_LOOKS.length;
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_" + which + " " + frames);
        });
        for (int i = 0; i < TINT_LOOKS.length; i++) {
            int k = i;
            String[] look = TINT_LOOKS[i];
            int at = f0 + TINT_LOOK * i;
            if (i > 0) Tasks.later(at, () -> wear.accept(k));
            boolean shot = look[1].equals("bow") || look[1].equals("wand");
            boolean far = shot || look[1].equals("scepter");
            int[] hits = look[1].equals("bow") ? TINT_BOW : look[1].equals("wand") ? TINT_WAND : TINT_HITS;
            for (int q = 0; q < hits.length; q++) {
                int hit = q;
                Tasks.later(at + hits[q], () -> {
                    if (p.isRemoved() || foes.size() < 2) return;
                    var e = foes.get(far ? 1 : 0);
                    if (shot) mmorpg.fabric.RpgCombat.fireRanged(p, p.getMainHandItem(), mmorpg.fabric.RpgCombat.weaponOf(p.getMainHandItem()), e);
                    else p.attack(e);
                    if (look.length > 3 && hit == 1) {
                        // 싸우는 동안 남에게 보이는 몸도 스킨을 든 모습
                        String model = VanillaCosmetics.testHandModel(p, p.getMainHandItem(), true);
                        check("slash color: fighting body holds the skin " + model, model.endsWith("/" + mmorpg.fabric.cosmetic.CosmeticDefs.get(look[3]).design())
                                && !VanillaCosmetics.testHandModel(p, p.getMainHandItem(), false).equals(model));
                    }
                    if (hit != 0 || far) return;
                    mmorpg.core.SlashColors.Paint want = look.length > 3 ? mmorpg.core.SlashColors.skin(look[3], mmorpg.fabric.cosmetic.CosmeticDefs.get(look[3]).color())
                            : mmorpg.core.SlashColors.weapon(look[2]);
                    check("slash color shown: " + String.join(" ", look), want != null && java.util.Arrays.equals(want.glow(), mmorpg.fabric.BasicSlash.lastGlow)
                            && java.util.Arrays.equals(want.core(), mmorpg.fabric.BasicSlash.lastCore));
                });
            }
        }
        Tasks.later(f0 + frames + 2, () -> {
            mmorpg.fabric.job.JobSystem.setJob(p, "");
            mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null);
            mmorpg.fabric.RpgPlayers.setStat(p, "dex", 150);
        });
        Tasks.later(f0 + frames + 24, () -> film(p, step + 1));
    }

    /** 특수 능력 영상: 무기마다 타격 사이 틱 · 타격 수 (열매 다섯 + 창) · 끝의 틈 */
    static final int POWER_GAP = 13, POWER_HITS = 6, POWER_REST = 34;

    /**
     * 2026-12-30 초월 무기의 특수 능력 (gear.WeaponPowers — 미스틸테인 「맹세하지 않은 가지」): 줄지어 선 망자 넷 앞에서 검 · 마검 · 활로 여섯 번씩 — 다섯 번에 열매가 가득
     * (등 뒤의 후광) · 여섯 번째에 흰 가지 창이 넷을 꿰뚫음. scene:power_&lt;컨셉&gt; (3인칭 — 뒤 옆) · scene:powerfp_&lt;컨셉&gt; (1인칭)
     */
    private static void powerFilm(ServerPlayer p, int step, boolean fp, String key, String which) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        run(server, "time set noon");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.closeContainer();
        mmorpg.core.WeaponConcepts.Concept concept = mmorpg.core.WeaponConcepts.get(key);
        check("power film: " + key, mmorpg.core.WeaponConcepts.special(concept) != null);
        if (mmorpg.core.WeaponConcepts.special(concept) == null) {
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        mmorpg.fabric.cosmetic.Cosmetics.clear(p, "weapon", null);
        int y = p.getBlockY();
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 4");
        mmorpg.fabric.RpgHealth.healFull(p);
        int weaponLevel = concept.levels().get(concept.levels().size() - 1);
        if (!mmorpg.fabric.job.JobSystem.jobOf(p).isEmpty()) mmorpg.fabric.job.JobSystem.setJob(p, "");
        if (p.experienceLevel < weaponLevel) {
            p.setExperienceLevels(weaponLevel);
            mmorpg.fabric.RpgPlayers.checkLevelUp(p);
        }
        List<net.minecraft.world.entity.LivingEntity> foes = new ArrayList<>();
        for (double[] at : new double[][] {{0.5, 3.6}, {1.0, 6.4}, {0.1, 9.2}, {0.7, 12.4}}) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(at[0], y, at[1]), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(2_000_000);
                m.setHealth(m.getMaxHealth());
                foes.add(m);
            }
            SPAWNED.add(e);
        }
        if (fp) {
            if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            say(p, "cam off");
            say(p, "cam first");
        } else {
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            say(p, "cam film 128 6.6 2.9 1.2 3.0 0");
            mmorpg.fabric.vfx.PBridge.filmCam(p, 128, 6.6, 2.9, 1.2, 3.0, 0);
        }
        List<String> types = List.of("sword", "greatsword", "bow");
        java.util.function.Consumer<String> hold = t -> equipHeld(p, new ItemStack(BuiltInRegistries.ITEM.getValue(Mmorpg.rpg(mmorpg.core.WeaponConcepts.id(t, key, weaponLevel)
                .replace("rpg:", "")))));
        hold.accept(types.get(0));
        int per = POWER_GAP * POWER_HITS + POWER_REST;
        int frames = per * types.size();
        int f0 = 40;
        double[] far0 = new double[types.size()];
        boolean[] halo = new boolean[types.size()];
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_" + which + " " + frames);
        });
        for (int i = 0; i < types.size(); i++) {
            String t = types.get(i);
            int n = i;
            int at = f0 + per * i;
            if (i > 0) Tasks.later(at, () -> hold.accept(t));
            Tasks.later(at + 2, () -> {
                if (!foes.isEmpty()) far0[n] = foes.get(foes.size() - 1).getHealth();
                if (t.equals("bow")) mmorpg.fabric.gear.WeaponPowers.setBerries(p, 4, 600); // (활은 느려서 여섯 번에 다 못 채움)
            });
            for (int q = 0; q < POWER_HITS; q++) {
                int hit = q;
                Tasks.later(at + 12 + POWER_GAP * q, () -> {
                    if (p.isRemoved() || foes.isEmpty()) return;
                    halo[n] |= mmorpg.fabric.gear.WeaponPowers.haloOpen(p);
                    log(which + ": " + t + " before hit " + (hit + 1) + " berries " + mmorpg.fabric.gear.WeaponPowers.berries(p));
                    if (t.equals("bow")) mmorpg.fabric.RpgCombat.fireRanged(p, p.getMainHandItem(), mmorpg.core.Weapons.conceptWeapon("bow", key, weaponLevel), foes.get(0));
                    else p.attack(foes.get(0));
                });
            }
            Tasks.later(at + per - 4, () -> {
                double lost = foes.isEmpty() ? 0 : far0[n] - foes.get(foes.size() - 1).getHealth();
                log(which + ": " + t + " the farthest foe lost " + lost);
                check(which + ": " + t + " halo behind the back", halo[n]);
                check(which + ": " + t + " the spear reaches the farthest foe", lost > 0);
            });
        }
        Tasks.later(f0 + frames + 24, () -> film(p, step + 1));
    }

    private static void runeBarFilm(ServerPlayer p, int step) {
        MinecraftServer server = p.level().getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        prepareSkills(p);
        int frames = 300;
        int f0 = 60;
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_runebar " + frames);
            Tasks.later(3, () -> censusWatch("vanilla_scene_runebar", frames));
        });
        // 영상을 찍는 동안 클라이언트는 키 신호를 받지 않음 (CI 52268815595 — 끝난 뒤에 눌림) → 서버에서 같은 처리 (F = onSwapKey · 숫자 = onSlot)
        Tasks.later(f0 + 10, () -> VanillaInput.onSwapKey(p));
        for (int i = 0; i < 3; i++) {
            int slot = i;
            Tasks.later(f0 + 40 + 30 * i, () -> VanillaInput.onSlot(p, slot));
        }
        Tasks.later(f0 + 140, () -> {
            check("runebar: rune mode", VanillaInput.mode(p) == VanillaInput.Mode.RUNE);
            int on = 0;
            for (int i = 0; i < 3; i++) {
                mmorpg.core.Runes.Rune r = mmorpg.fabric.rune.RuneItems.runeOf(mmorpg.fabric.rune.SkillBar.get(p, i));
                if (r != null && mmorpg.fabric.rune.RuneCast.cooldownLeft(p, r) > 0) on++;
            }
            log("runebar: runes on cooldown " + on);
            check("runebar: three runes cooling down", on == 3);
            // 받는 쪽 (바닐라 클라이언트) 이 받는 핫바 칸 2 의 쿨타임 묶음 = 그 룬 id (서버가 쓸 때 보내는 쿨타임 묶음과 같음 — 덮개는 셰이더 gui.vsh 가
            // 9번 칸 · 왼손 칸만 숨김: 2026-12-28 예전에는 핫바 전체를 숨겨 룬 덮개가 안 보였음)
            ItemStack fake = VanillaInput.fake(p, 1);
            ItemStack seen = fake == null ? ItemStack.EMPTY : eu.pb4.polymer.core.api.item.PolymerItemUtils.getPolymerItemStack(fake, p.getPacketContext(), p.registryAccess());
            net.minecraft.world.item.component.UseCooldown uc = seen.get(net.minecraft.core.component.DataComponents.USE_COOLDOWN);
            mmorpg.core.Runes.Rune r2 = mmorpg.fabric.rune.RuneItems.runeOf(mmorpg.fabric.rune.SkillBar.get(p, 1));
            log("runebar: client slot 2 item " + seen.getItem() + " cooldown group " + (uc == null ? "none" : uc.cooldownGroup()));
            check("runebar: hotbar slot cooldown group is the rune id", uc != null && r2 != null && uc.cooldownGroup().map(g -> g.toString().equals(r2.id())).orElse(false));
        });
        Tasks.later(f0 + frames - 10, () -> VanillaInput.exit(p, false));
        Tasks.later(f0 + frames + 30, () -> film(p, step + 1));
    }

    /**
     * 2026-12-31 무기가 나오는 창 (scene:weaponui — films/vanilla_scene_weaponui): 무기 상점 → 대장장이 영웅 쪽 → 레바테인 종류 고르기 → 「무기 익히기」 를 건네는
     * 조교의 말 (빌려줄 무기 이름) → 빌려주는 일곱 자루 (핫바 — 홀을 듦). 상점 · 제작에 고를 수 있는 직업의 무기 일곱만 나오는지 (방패 · 마검 · 창 · 낫 없음)
     */
    private static void weaponUiFilm(ServerPlayer p, int step) {
        MinecraftServer server = p.level().getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        int frames = 420;
        int f0 = 60;
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_weaponui " + frames);
            Tasks.later(3, () -> censusWatch("vanilla_scene_weaponui", frames));
        });
        Tasks.later(f0 + 4, () -> mmorpg.fabric.shop.Store.openStore(p, 20, "weapons"));
        Tasks.later(f0 + 60, () -> weaponsInWindow(p, "shop", 14));
        Tasks.later(f0 + 84, () -> {
            mmorpg.fabric.ui.Forms.close(p);
            mmorpg.fabric.smith.Smith.openCraftPage(p, 3);
        });
        Tasks.later(f0 + 150, () -> mmorpg.fabric.ui.Forms.answer(p, 11, null)); // 영웅 쪽 셋째 칸 = 레바테인
        Tasks.later(f0 + 200, () -> weaponsInWindow(p, "laevateinn types", 7));
        Tasks.later(f0 + 226, () -> {
            mmorpg.fabric.ui.Forms.close(p);
            // 조교의 말 마지막 장 (빌려줄 무기 이름 + 목표 · 수락하기 — QuestTalk.offerFlow 와 같은 모양)
            mmorpg.fabric.quest.Quest q = mmorpg.fabric.quest.Quests.getQuest(mmorpg.fabric.quest.StoryQuests.stepId("c0", 8));
            List<String> pages = mmorpg.fabric.ui.DialogForm.toPages(q.offer);
            new mmorpg.fabric.ui.DialogForm("훈련 조교 브란", pages.get(pages.size() - 1) + "\n\n§e§l" + q.title + "§r\n§7목표: §f" + mmorpg.fabric.quest.QuestText.objectiveText(q))
                    .choice("§a수락하기", mmorpg.fabric.ui.DialogForm.OK).choice("§7다음에 할게요", mmorpg.fabric.ui.DialogForm.BYE).show(p, sel -> {});
        });
        ItemStack[] keep = new ItemStack[9];
        Tasks.later(f0 + 306, () -> {
            mmorpg.fabric.ui.Forms.close(p);
            List<String> lent = mmorpg.fabric.quest.MainQuests.TRIAL_ORDER;
            check("weaponui: the trial lends " + lent, lent.equals(mmorpg.core.Jobs.weaponTypes()) && lent.size() == 8);
            for (int i = 0; i < 9; i++) keep[i] = p.getInventory().getItem(i).copy();
            for (int i = 0; i < 9; i++) p.getInventory().setItem(i, i < lent.size() ? mmorpg.fabric.quest.QuestRewards.trialItem(lent.get(i)) : ItemStack.EMPTY);
            p.getInventory().setItem(8, mmorpg.fabric.quest.QuestRewards.trialItem("scepter"));
            p.getInventory().setSelectedSlot(8);
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8));
        });
        Tasks.later(f0 + frames - 4, () -> {
            for (int i = 0; i < 9; i++) if (keep[i] != null) p.getInventory().setItem(i, keep[i]);
        });
        Tasks.later(f0 + frames + 30, () -> film(p, step + 1));
    }

    /**
     * 2027-01-01 레이드 창들 (scene:raidui — films/vanilla_scene_raidui): 대장장이 강화 창 (가운데 칸 = 부옵션 다시 뽑기) → 장비 고르기 → 줄 고르기 → 지금 것 ↔ 새 것 → 적음 →
     * 초월 쪽 (미스틸테인 제작법) → 대균열 틈의 고르는 창 (거짓의 무대 / 빛이 꺼진 전당)
     */
    private static void raidUiFilm(ServerPlayer p, int step) {
        MinecraftServer server = p.level().getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        int frames = 560;
        int f0 = 60;
        ItemStack[] keep = new ItemStack[9];
        for (int i = 0; i < 9; i++) keep[i] = p.getInventory().getItem(i).copy();
        ItemStack blade = new ItemStack(mmorpg.fabric.RpgItems.byId("rpg:sword_laevateinn_l60"));
        mmorpg.fabric.gear.WeaponData.fresh(blade);
        p.getInventory().setItem(0, blade);
        p.getInventory().setItem(1, new ItemStack(mmorpg.fabric.gear.SubReroll.mat(), 5));
        for (String[] m : new String[][] {{"rpg:baldr_twig", "7"}, {"rpg:sun_shard", "12"}, {"rpg:laevateinn_shard", "20"}, {"rpg:loki_mask", "6"}, {"rpg:puppet_thread", "2"}}) {
            p.getInventory().add(new ItemStack(mmorpg.fabric.ui.Icon.itemById(m[0]), Integer.parseInt(m[1])));
        }
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_raidui " + frames);
            Tasks.later(3, () -> censusWatch("vanilla_scene_raidui", frames));
        });
        Tasks.later(f0 + 4, () -> mmorpg.fabric.smith.Smith.openSmith(p, "enhance"));
        Tasks.later(f0 + 60, () -> mmorpg.fabric.ui.Forms.answer(p, 5, null));
        Tasks.later(f0 + 120, () -> mmorpg.fabric.ui.Forms.answer(p, 9, null));
        Tasks.later(f0 + 180, () -> mmorpg.fabric.ui.Forms.answer(p, 11, null));
        Tasks.later(f0 + 250, () -> mmorpg.fabric.ui.Forms.answer(p, 15, null));
        Tasks.later(f0 + 300, () -> {
            check("raidui: sub re-roll used a thread", mmorpg.fabric.gear.SubReroll.rolled > 0 && mmorpg.fabric.ui.Inv.count(p, mmorpg.fabric.gear.SubReroll.mat()) == 4);
            mmorpg.fabric.ui.Forms.close(p);
            mmorpg.fabric.smith.Smith.openCraftPage(p, 4);
        });
        Tasks.later(f0 + 370, () -> mmorpg.fabric.ui.Forms.answer(p, 9, null));
        Tasks.later(f0 + 440, () -> {
            mmorpg.fabric.ui.Forms.close(p);
            mmorpg.fabric.boss.BossCooldowns.start(p, "loki", 3 * 86400);
            mmorpg.fabric.boss.LokiStage.ask(p, mmorpg.fabric.boss.LokiStage.halls());
        });
        Tasks.later(f0 + frames - 6, () -> {
            mmorpg.fabric.ui.Forms.close(p);
            mmorpg.fabric.boss.BossCooldowns.clear(p, null);
            p.getInventory().clearContent();
            for (int i = 0; i < 9; i++) p.getInventory().setItem(i, keep[i]);
        });
        Tasks.later(f0 + frames + 30, () -> film(p, step + 1));
    }

    /**
     * 2027-01-02 탈것과 Shift (scene:mountkeys — films/vanilla_scene_mountkeys): 진짜 키로 맨손 Shift 두 번 (두 번째는 사람처럼 누른 채 12틱) → 탄 채로 있는지 · 2초 안에 또 눌러도
     * 그대로인지 · 2초 뒤에 누르면 내려서 사라지는지 (사용자 "쉬프트 쉬프트로 소환하면 갑자기 내려지면서 사라짐")
     */
    private static void mountKeysFilm(ServerPlayer p, int step) {
        MinecraftServer server = p.level().getServer();
        run(server, "tick rate 20");
        run(server, "time set noon");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.closeContainer();
        mmorpg.fabric.RpgHealth.healFull(p);
        mmorpg.fabric.quest.TheaterScenes.seeAll(p); // 탈것 튜토리얼이 먼저 나오지 않게
        mmorpg.fabric.mount.Mounts.resetCooldown(p);
        run(server, "tp " + NAME + " 0.5 " + p.getBlockY() + " 0.5 0 4");
        int slot = p.getInventory().getSelectedSlot();
        ItemStack keep = p.getInventory().getItem(slot).copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        int frames = 150;
        int f0 = 60;
        say(p, "cam film 140 7.5 3.0 1.6 1.0 1.0");
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_mountkeys " + frames);
        });
        int[][] keys = {{10, 1}, {13, 0}, {15, 1}, {27, 0}, {34, 1}, {40, 0}, {80, 1}, {86, 0}};
        for (int[] k : keys) Tasks.later(f0 + k[0], () -> say(p, "now sneak " + (k[1] == 1 ? "on" : "off")));
        Tasks.later(f0 + 24, () -> check("mountkeys: still riding while the second Shift is held", mmorpg.fabric.mount.Riding.isMounted(p) && p.isShiftKeyDown()));
        Tasks.later(f0 + 39, () -> check("mountkeys: Shift within 2 s does not dismount", mmorpg.fabric.mount.Riding.isMounted(p) && p.isShiftKeyDown()));
        Tasks.later(f0 + 78, () -> check("mountkeys: still riding after 3 s", mmorpg.fabric.mount.Riding.isMounted(p)));
        Tasks.later(f0 + 90, () -> check("mountkeys: later Shift dismounts and the mount is gone", !p.isPassenger() && mmorpg.fabric.mount.Mounts.mountOf(p) == null));
        Tasks.later(f0 + frames + 10, () -> {
            say(p, "now sneak off");
            say(p, "cam off");
            say(p, "cam first");
            p.getInventory().setItem(slot, keep);
            film(p, step + 1);
        });
    }

    /** 2027-01-02 둘째 사람 (가짜 연결 — 게임 시험의 시험 플레이어와 같게): 파티가 있어야 하는 영상 */
    private static ServerPlayer extra(MinecraftServer s, ServerLevel level, String name, Vec3 at, float yaw) {
        com.mojang.authlib.GameProfile profile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(("mmorpg-film:" + name)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)), name);
        net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer b = new ServerPlayer(s, level, profile, cookie.clientInformation());
        net.minecraft.network.Connection c = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(c);
        s.getPlayerList().placeNewPlayer(c, b, cookie);
        try {
            java.lang.reflect.Method m = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredMethod("markClientLoaded");
            m.setAccessible(true);
            m.invoke(b.connection);
        } catch (ReflectiveOperationException e) {
            log("extra player: " + e);
        }
        b.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        mmorpg.fabric.boss.BossKit.place(b, level, at, yaw);
        return b;
    }

    /** 가짜 사람이 to 로 걸어감 (ticks 틱 — 걷는 쪽을 봄) */
    private static void walk(ServerPlayer b, Vec3 to, int ticks) {
        Vec3 from = b.position();
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
        for (int i = 1; i <= ticks; i++) {
            double k = i / (double) ticks;
            Tasks.later(i, () -> {
                if (b.isRemoved() || b.isSpectator()) return;
                b.snapTo(from.x + (to.x - from.x) * k, to.y, from.z + (to.z - from.z) * k, yaw, 0F);
                b.setYHeadRot(yaw);
                b.setYBodyRot(yaw);
            });
        }
    }

    /**
     * 2027-01-02 보스전 묘비 (scene:grave — films/vanilla_scene_grave · boss.BossGraves): 둘이 싸우다 동료가 쓰러짐 → 묘비 → 곁에 10초 서서 살림 → 내가 쓰러짐 → 묘비 연출 →
     * 관전 (자유 시점 · 진짜 좌클릭 = 동료를 따라감 · 진짜 Shift = 자유) → 동료가 살림 → 부활을 다 쓴 뒤의 어두운 묘비 → 모두 쓰러짐 → 제자리에서 일어남
     */
    private static void graveFilm(ServerPlayer p, int step, String key, String which) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.closeContainer();
        clearStrays(server);
        mmorpg.fabric.quest.TheaterScenes.seeAll(p);
        if (mmorpg.fabric.job.JobSystem.jobOf(p).isEmpty()) mmorpg.fabric.job.JobSystem.setJob(p, "swordsman");
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        int by = Math.max(p.getBlockY(), level.getMinY() + 10);
        BlockPos pos = new BlockPos(7000 + step * 300, by, 7000);
        run(server, "tp " + NAME + " " + pos.getX() + " " + (by + 8) + " " + (pos.getZ() + 10) + " 180 20");
        Tasks.later(40, () -> {
            if (p.isRemoved()) return;
            mmorpg.fabric.boss.Arena.Altar al = mmorpg.fabric.boss.Arena.addAltar(key, mmorpg.fabric.npc.NpcData.dimId(level), pos);
            al.cooldownUntil = 0;
            al.field = true;
            mmorpg.fabric.boss.BossCooldowns.clear(p, null);
            boolean building = mmorpg.fabric.boss.ArenaBuild.buildArena(al, null);
            if (!building) {
                stoneField(level, pos, mmorpg.fabric.boss.Arena.arenaSize(al).radius());
                al.built = true;
            }
            graveWait(p, step, key, which, al, 0);
        });
    }

    /** 2027-01-02 묘비 늘어놓기 (scene:graves): 다섯 개씩 세 줄 — 무기마다 꽂힌 모습 · 가운데 하나는 살리는 중 → 일어남 */
    private static void gravesFilm(ServerPlayer p, int step) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        p.closeContainer();
        clearStrays(server);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        int y = Math.max(p.getBlockY(), level.getMinY() + 10) + 12;
        BlockPos o = new BlockPos(7000 + step * 300, y, 9000);
        run(server, String.format(java.util.Locale.ROOT, "tp %s %.1f %.1f %.1f 180 10", NAME, o.getX() + 0.5, y + 1.0, o.getZ() + 9.2));
        String[] ids = {"sword_l40_transcend", "greatsword_l40_transcend", "dagger_l40_transcend", "axe_l40_hero", "lance_l40_transcend",
                "hammer_l40_transcend", "bow_l40_transcend", "scythe_l40_transcend", "wand_l40_transcend", "shield_l40_transcend",
                "scepter_l40_transcend", "axe_l40_transcend", "scythe_l40_hero", "sword_l30_hero", "shield_l40_hero"};
        ItemStack head = new ItemStack(net.minecraft.world.item.Items.PLAYER_HEAD);
        head.set(net.minecraft.core.component.DataComponents.PROFILE, net.minecraft.world.item.component.ResolvableProfile.createResolved(p.getGameProfile()));
        Tasks.later(40, () -> {
            stoneField(level, o, 14);
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_graves 250");
        });
        for (int row = 0; row < 3; row++) {
            int r = row;
            Tasks.later(44 + row * 84, () -> {
                mmorpg.fabric.boss.GraveStone[] g = new mmorpg.fabric.boss.GraveStone[5];
                for (int i = 0; i < 5; i++) {
                    String id = ids[r * 5 + i];
                    net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Mmorpg.rpg(id));
                    ItemStack w = item == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : VanillaCosmetics.effectStack(Mmorpg.rpg(id), p);
                    check("graves: weapon " + id, w != null && !w.isEmpty());
                    g[i] = mmorpg.fabric.boss.GraveStone.raise(level, new Vec3(o.getX() + 0.5 - 7.6 + i * 3.8, y, o.getZ() + 1.5), new Vec3(0, 0, 1), head,
                            w == null ? ItemStack.EMPTY : w, id.substring(0, id.indexOf('_')), 1.3, i != 2);
                }
                for (int t = 30; t <= 62; t++) {
                    double k = (t - 30) / 32.0;
                    Tasks.later(t, () -> g[2].progress(k, (int) Math.ceil((1 - k) * 10), p.position()));
                }
                Tasks.later(64, () -> g[2].crumble(true));
                Tasks.later(70, () -> {
                    for (mmorpg.fabric.boss.GraveStone s : g) s.crumble(false);
                });
            });
        }
        Tasks.later(330, () -> {
            run(server, "tick rate 20");
            film(p, step + 1);
        });
    }

    private static void graveWait(ServerPlayer p, int step, String key, String which, mmorpg.fabric.boss.Arena.Altar al, int waited) {
        if (p.isRemoved()) return;
        if ((mmorpg.fabric.boss.ArenaBuild.isBuilding(al) || !al.built) && waited < 2400) {
            Tasks.later(20, () -> graveWait(p, step, key, which, al, waited + 20));
            return;
        }
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        Vec3 c = mmorpg.fabric.boss.Arena.arenaCenter(al);
        p.getAbilities().flying = false;
        p.getAbilities().mayfly = false;
        p.onUpdateAbilities();
        mmorpg.fabric.RpgHealth.healFull(p);
        run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %d %.2f 180 4", NAME, c.x + 1, al.y, c.z + 13));
        ServerPlayer b = extra(server, level, "Freyr", new Vec3(c.x - 4.5, al.y, c.z + 9.5), 180F);
        mmorpg.fabric.quest.TheaterScenes.seeAll(b);
        Tasks.later(8, () -> {
            net.minecraft.world.item.Item sword = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("sword_l30_hero"));
            int slot = VanillaCosmetics.equippedIndex(b);
            b.getInventory().setItem(slot, new ItemStack(sword));
            b.getInventory().setSelectedSlot(slot);
            mmorpg.fabric.job.JobSystem.setJob(b, "swordsman");
            mmorpg.fabric.boss.BossKit.place(b, level, new Vec3(c.x - 4.5, al.y, c.z + 9.5), 180F);
            p.getInventory().setItem(VanillaCosmetics.equippedIndex(p), new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    Mmorpg.rpg("sword_l40_transcend"))));
            mmorpg.fabric.party.Parties.testParty(p, b);
        });
        String name = "vanilla_scene_" + which;
        int frames = 860;
        int f0 = 150; // 입장 연출이 끝난 뒤
        mmorpg.fabric.boss.Bosses.Enc[] enc = {null};
        Tasks.later(20, () -> {
            mmorpg.fabric.boss.BossGraves.falls = mmorpg.fabric.boss.BossGraves.revives = mmorpg.fabric.boss.BossGraves.wipes = 0;
            boolean asked = VanillaMenu.current(p) != null && VanillaMenu.current(p).page == VanillaMenu.Page.BOSS;
            enc[0] = mmorpg.fabric.boss.BossFields.start(b, al); // 동료가 먼저 도전을 누름
            check("grave: fight with a party of two", enc[0] != null);
            check("grave: my challenge window was open and closes with the teammate's start", asked && VanillaMenu.current(p) == null);
        });
        // 결계가 닫힌 뒤 (보스는 가만히 — 묘비를 보는 영상) 찍기 시작
        int s0 = 20 + (int) mmorpg.fabric.boss.Arena.BOSS.num("summonDelay") + f0;
        Tasks.later(s0 - 20, () -> {
            if (enc[0] == null) return;
            check("grave: both locked in", enc[0].locked != null && enc[0].locked.size() == 2);
            mmorpg.fabric.boss.Bosses.hold(enc[0], true);
            mmorpg.fabric.boss.Bosses.cast(enc[0], "pause", 100_000);
            enc[0].farAt = Long.MAX_VALUE / 4;
            say(p, "cam film 150 7.0 3.4 1.2 3.0 0.9");
        });
        Tasks.later(s0 - 4, () -> {
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> censusWatch(name, frames));
        });
        java.util.function.BiConsumer<Integer, Runnable> at = (t, r) -> Tasks.later(s0 + t, () -> {
            if (!p.isRemoved() && enc[0] != null) r.run();
        });
        Vec3[] g = new Vec3[3];
        // 1 동료가 쓰러짐 → 곁에 서서 살림
        at.accept(14, () -> {
            mmorpg.fabric.skill.Status.kill(b, enc[0].boss);
            var d = mmorpg.fabric.boss.BossGraves.of(b.getUUID());
            check("grave: teammate down, grave up", d != null && b.isSpectator());
            if (d != null) g[0] = d.at();
        });
        at.accept(60, () -> {
            if (g[0] != null) run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %.2f %.2f 120 6", NAME, g[0].x + 1.7, g[0].y, g[0].z + 1.5));
            say(p, "now cam film 150 6.4 3.0 1.0 1.6 0.9");
        });
        at.accept(160, () -> {
            var d = mmorpg.fabric.boss.BossGraves.of(b.getUUID());
            check("grave: half way after five seconds " + (d == null ? "gone" : String.format(java.util.Locale.ROOT, "%.2f", d.progress())), d != null && d.progress() > 0.4
                    && d.progress() < 0.6);
        });
        at.accept(272, () -> check("grave: teammate revived", !b.isSpectator() && mmorpg.fabric.boss.BossGraves.revives == 1 && !mmorpg.fabric.boss.BossGraves.isDown(b)));
        // 2 내가 쓰러짐 → 연출 → 관전 (진짜 클라이언트의 화면 · 누름)
        at.accept(296, () -> {
            say(p, "now cam off");
            walk(b, b.position().add(-4, 0, -2), 20);
        });
        at.accept(306, () -> {
            mmorpg.fabric.skill.Status.kill(p, enc[0].boss);
            var d = mmorpg.fabric.boss.BossGraves.of(p.getUUID());
            check("grave: I am down, no death screen", d != null && p.isSpectator() && p.isAlive());
            if (d != null) g[1] = d.at();
        });
        at.accept(366, () -> {
            say(p, "now mode");
            check("grave: free camera above the grave", g[1] != null && !Cutscene.watching(p) && p.position().distanceTo(g[1]) > 3);
        });
        at.accept(378, () -> say(p, "now attack"));
        at.accept(384, () -> check("grave: a real left click follows the teammate", b.getUUID().equals(mmorpg.fabric.boss.BossGraves.watching(p))));
        at.accept(388, () -> walk(b, b.position().add(7, 0, 1.5), 40));
        at.accept(432, () -> {
            say(p, "now mode");
            say(p, "now sneak on");
        });
        at.accept(436, () -> say(p, "now sneak off"));
        at.accept(440, () -> check("grave: a real Shift returns to the free camera", mmorpg.fabric.boss.BossGraves.watching(p) == null && p.getCamera() == p));
        at.accept(444, () -> {
            if (g[1] != null) walk(b, g[1].add(1.4, 0, 1.2), 16);
        });
        at.accept(674, () -> {
            check("grave: I am revived at my grave", !p.isSpectator() && g[1] != null && mmorpg.fabric.boss.BossGraves.revives == 2 && p.position().distanceTo(g[1]) < 1.5);
            say(p, "now mode");
        });
        at.accept(690, () -> say(p, "now cam on 150 7.0 3.4 1.2 3.0 0.9"));
        // 3 부활을 다 씀: 어두운 묘비 → 모두 쓰러짐 → 제자리에서
        at.accept(736, () -> {
            mmorpg.fabric.skill.Status.kill(b, enc[0].boss);
            var d = mmorpg.fabric.boss.BossGraves.of(b.getUUID());
            check("grave: no revives left, dark grave", d != null && d.closed());
        });
        at.accept(768, () -> {
            say(p, "now cam off");
            if (g[1] != null) run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %.2f %.2f 180 8", NAME, g[1].x - 5, g[1].y, g[1].z + 1));
        });
        at.accept(780, () -> {
            g[2] = p.position();
            mmorpg.fabric.skill.Status.kill(p, enc[0].boss);
            check("grave: wipe", enc[0].wipeAt > 0 && mmorpg.fabric.boss.BossGraves.wipes == 1);
        });
        at.accept(848, () -> check("grave: everyone up where they fell, not at the spawn", !p.isSpectator() && !b.isSpectator() && mmorpg.fabric.boss.Bosses.encounterAt(al) == null
                && p.position().distanceTo(g[2]) < 1.5 && p.getHealth() > p.getMaxHealth() * 0.95));
        Tasks.later(s0 + frames + 20, () -> {
            say(p, "now sneak off");
            if (enc[0] != null && mmorpg.fabric.boss.Bosses.encounterAt(al) == enc[0]) mmorpg.fabric.boss.Bosses.endEncounter(enc[0], "manual");
            mmorpg.fabric.boss.Arena.removeAltar(al);
            mmorpg.fabric.party.Parties.testLeave(b);
            server.getPlayerList().remove(b);
            run(server, "tick rate 20");
            film(p, step + 1);
        });
    }

    /** 열린 상자 창의 무기 칸: 수가 맞고 모두 고를 수 있는 직업의 무기인지 */
    private static void weaponsInWindow(ServerPlayer p, String what, int want) {
        List<String> use = mmorpg.core.Jobs.weaponTypes();
        List<String> seen = new ArrayList<>();
        for (net.minecraft.world.inventory.Slot s : p.containerMenu.slots) {
            if (s.container == p.getInventory()) continue;
            mmorpg.core.Weapon w = mmorpg.fabric.RpgCombat.weaponOf(s.getItem());
            if (w != null) seen.add(w.type());
        }
        check("weaponui: " + what + " " + seen, seen.size() == want && use.containsAll(seen));
    }

    private static void uiPagesFilm(ServerPlayer p, int step) {
        MinecraftServer server = p.level().getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        mmorpg.fabric.leisure.LeisureData.reset(p);
        mmorpg.fabric.leisure.LeisureData d = mmorpg.fabric.leisure.LeisureData.of(p);
        int k = 0;
        for (mmorpg.core.Leisure.Fish f : mmorpg.core.Leisure.fish()) {
            if (k++ < 9) {
                d.record(f.id(), 1, (f.minSize() + f.maxSize()) / 2);
                if (k <= 6) p.getInventory().add(mmorpg.fabric.leisure.LeisureItems.stack(f.id(), 1 + k));
            }
        }
        for (mmorpg.core.Leisure.Gather g : mmorpg.core.Leisure.gather()) {
            if (g.region().equals("midgard")) p.getInventory().add(mmorpg.fabric.leisure.LeisureItems.stack(g.id(), 3));
        }
        d.fishXp = 180;
        d.loki = 1;
        d.save(p);
        int frames = 480;
        int f0 = 60;
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_uipages " + frames);
            Tasks.later(3, () -> censusWatch("vanilla_scene_uipages", frames));
        });
        String[] tabs = {"rod", "sell", "cook", "net"};
        for (int i = 0; i < tabs.length; i++) {
            String tab = tabs[i];
            Tasks.later(f0 + 45 * i, () -> {
                VanillaMenu.openFish(p, tab);
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("uipages: fish page " + tab, g != null && g.page == VanillaMenu.Page.FISH && tab.equals(g.fishTab));
            });
        }
        Tasks.later(f0 + 190, () -> {
            VanillaMenu.openPeople(p, p);
            VanillaMenu.MenuGui g = VanillaMenu.current(p);
            check("uipages: people page", g != null && g.page == VanillaMenu.Page.PEOPLE);
        });
        // 2026-12-28 보스 도전 창 (그림 창 — 초월 · 일반 · 레이드 · 신): 멀리 떨어진 자리의 제단 (데이터만) 으로 묻기 → 닫으면 -1
        String[] bosses = {"surtr", "scarecrow_king", "loki", "baldr", "laeta"};
        List<mmorpg.fabric.boss.Arena.Altar> altars = new ArrayList<>();
        for (int i = 0; i < bosses.length; i++) {
            String key = bosses[i];
            int n = i;
            Tasks.later(f0 + 240 + 55 * i, () -> {
                if (p.isRemoved()) return;
                mmorpg.fabric.boss.Arena.Altar a = mmorpg.fabric.boss.Arena.addAltar(key, mmorpg.fabric.npc.NpcData.dimId(p.level()),
                        p.blockPosition().offset(3000 + 40 * n, 0, 3000));
                altars.add(a);
                a.built = true;
                a.cooldownUntil = 0;
                int[] picked = {-9};
                mmorpg.fabric.boss.Bosses.askChallenge(p, a, mmorpg.fabric.boss.Arena.BOSSES.obj(key), sel -> picked[0] = sel);
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("uipages: boss page " + key, g != null && g.page == VanillaMenu.Page.BOSS && g.bossAsk != null && VanillaBossPage.hasPortrait(key)
                        && picked[0] == -9);
            });
        }

        Tasks.later(f0 + frames - 10, () -> {
            p.closeContainer();
            for (mmorpg.fabric.boss.Arena.Altar a : altars) mmorpg.fabric.boss.Arena.removeAltar(a);
        });
        Tasks.later(f0 + frames + 30, () -> film(p, step + 1));
    }

    /**
     * 2026-12-27 낚시 · 채집 · 도감 · 길라잡이 (scene:leisure — films/vanilla_scene_leisure): 메뉴 홈 (가운데 길라잡이 · 도감 단추) → 길라잡이 창 → 도감 (물고기 ·
     * 보상 탭) → 낚싯대를 들고 눈앞 찌로 게이지 (진짜 Shift 입력 — 누르면 초록 칸이 오른쪽으로 가는지) → 낚음 (튀어 오름 · 도감) → 빛나는 채집 지점을 누르고 있어 캠 →
     * 어부 대화창 (얼굴). 모드 없는 클라이언트 화면 그대로 찍음
     */
    private static void leisureFilm(ServerPlayer p, int step) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        mmorpg.fabric.RpgHealth.healFull(p);
        // 도감 · 길라잡이 몇 개 (창이 비지 않게)
        mmorpg.fabric.leisure.LeisureData.reset(p);
        mmorpg.fabric.leisure.LeisureData d = mmorpg.fabric.leisure.LeisureData.of(p);
        int k = 0;
        for (mmorpg.core.Leisure.Fish f : mmorpg.core.Leisure.fish()) {
            if (f.region().equals("midgard") || (f.region().equals("tides") && k++ < 4)) d.record(f.id(), 1, (f.minSize() + f.maxSize()) / 2);
        }
        for (mmorpg.core.Leisure.Gather g : mmorpg.core.Leisure.gather()) if (g.region().equals("midgard")) d.record(g.id(), 2, 0);
        d.fishXp = 180;
        d.save(p);
        mmorpg.fabric.quest.Pathfinder.reset(p);
        for (String id : List.of("menu", "equip", "weapon", "job", "mount")) mmorpg.fabric.quest.Pathfinder.mark(p, id);
        mmorpg.fabric.quest.Pathfinder.claim(p);
        mmorpg.fabric.quest.Pathfinder.claim(p);
        int frames = 520;
        int f0 = 80;
        Tasks.later(f0 - 4, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film vanilla_scene_leisure " + frames);
            Tasks.later(3, () -> censusWatch("vanilla_scene_leisure", frames));
        });
        Tasks.later(f0, () -> VanillaMenu.open(p, VanillaMenu.Page.HOME));
        Tasks.later(f0 + 40, () -> {
            VanillaMenu.open(p, VanillaMenu.Page.PATH);
            VanillaMenu.MenuGui g = VanillaMenu.current(p);
            check("leisure: guide page opens", g != null && g.page == VanillaMenu.Page.PATH);
        });
        Tasks.later(f0 + 90, () -> {
            VanillaMenu.open(p, VanillaMenu.Page.DEX);
            VanillaMenu.MenuGui g = VanillaMenu.current(p);
            check("leisure: dex page opens", g != null && g.page == VanillaMenu.Page.DEX);
        });
        Tasks.later(f0 + 130, () -> {
            VanillaMenu.MenuGui g = VanillaMenu.current(p);
            if (g != null) {
                g.dexTab = "reward";
                g.refresh();
            }
        });
        // 낚시: 낚싯대 · 눈앞 찌 · 게이지
        double[] zone = {-1, -1};
        Tasks.later(f0 + 165, () -> {
            p.closeContainer();
            p.teleportTo(level, p.getX(), p.getY(), p.getZ(), java.util.Set.of(), p.getYRot(), 18F, true);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mmorpg.fabric.leisure.LeisureItems.rod(1));
            net.minecraft.world.entity.projectile.FishingHook hook = net.minecraft.world.entity.EntityTypes.FISHING_BOBBER.create(level,
                    net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (hook == null) {
                check("leisure: fishing hook", false);
                return;
            }
            net.minecraft.world.phys.Vec3 look = p.getLookAngle();
            net.minecraft.world.phys.Vec3 at = p.position().add(look.x * 3.5, 0.1, look.z * 3.5);
            hook.snapTo(at.x, at.y, at.z, 0F, 0F);
            hook.setOwner(p);
            p.fishing = hook;
            level.addFreshEntity(hook);
            mmorpg.core.Leisure.Gauge gg = mmorpg.fabric.leisure.Fishing.testStart(p, hook, "tides_ran_ray");
            check("leisure: gauge starts", gg != null);
            if (gg != null) zone[0] = gg.zonePos;
        });
        // 영상 찍는 동안 클라이언트는 줄 서는 명령을 미룸 — 바로 되는 "now sneak …" (진짜 Shift 키 입력 → VanillaInputMixin → Fishing.onInput)
        int[][] shift = {{172, 190}, {200, 222}, {232, 246}, {256, 270}, {280, 292}};
        for (int[] sh : shift) {
            Tasks.later(f0 + sh[0], () -> say(p, "now sneak on"));
            Tasks.later(f0 + sh[1], () -> say(p, "now sneak off"));
        }
        // 영상: 물고기가 도망가 끝나지 않게 채움을 0.3 아래로는 안 떨어뜨림 (낚는 순간까지 보이게 — 칸 움직임은 진짜 입력 그대로)
        for (int t = f0 + 166; t < f0 + 300; t++) {
            Tasks.later(t, () -> {
                mmorpg.core.Leisure.Gauge gg = mmorpg.fabric.leisure.Fishing.gauge(p);
                if (gg != null && gg.progress < 0.3) gg.progress = 0.3;
            });
        }
        Tasks.later(f0 + 189, () -> {
            mmorpg.core.Leisure.Gauge gg = mmorpg.fabric.leisure.Fishing.gauge(p);
            if (gg != null) zone[1] = gg.zonePos;
            check("leisure: holding Shift pushes the zone right (" + zone[0] + " → " + zone[1] + ")", zone[1] > zone[0]);
        });
        Tasks.later(f0 + 300, () -> {
            mmorpg.fabric.leisure.Fishing.testEnd(p, true);
            check("leisure: caught fish recorded", mmorpg.fabric.leisure.LeisureData.of(p).has("tides_ran_ray"));
        });
        // 채집: 빛나는 지점 (눈앞 2칸) 을 누르고 있음
        int[] node = {-1};
        Tasks.later(f0 + 362, () -> {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.teleportTo(level, p.getX(), p.getY(), p.getZ(), java.util.Set.of(), p.getYRot(), 30F, true);
            net.minecraft.world.phys.Vec3 look = p.getLookAngle();
            BlockPos at = BlockPos.containing(p.getX() + look.x * 2.2, p.getY(), p.getZ() + look.z * 2.2);
            node[0] = mmorpg.fabric.leisure.Gathering.testSpot(level, at, "midgard_dew_mushroom", true);
        });
        for (int t = f0 + 368; t < f0 + 420; t++) {
            Tasks.later(t, () -> {
                if (node[0] >= 0 && mmorpg.fabric.leisure.Gathering.testVisible(p, node[0])) mmorpg.fabric.leisure.Gathering.testPress(p, node[0]);
            });
        }
        Tasks.later(f0 + 425, () -> check("leisure: gathered (dex)", mmorpg.fabric.leisure.LeisureData.of(p).has("midgard_dew_mushroom")));
        // 어부 대화창 (얼굴)
        Tasks.later(f0 + 432, () -> {
            p.teleportTo(level, p.getX(), p.getY(), p.getZ(), java.util.Set.of(), p.getYRot(), 0F, true);
            net.minecraft.world.phys.Vec3 look = p.getLookAngle();
            net.minecraft.world.phys.Vec3 at = p.position().add(look.x * 2.5, 0, look.z * 2.5);
            net.minecraft.world.entity.decoration.Mannequin npc = mmorpg.fabric.npc.NpcData.spawnAt(level, at, p.getEyePosition());
            mmorpg.fabric.npc.NpcData.setKey(npc, mmorpg.fabric.leisure.Fisher.KEY + "probe");
            mmorpg.fabric.npc.NpcData.setName(npc, "어부");
            mmorpg.fabric.npc.NpcData.refresh(npc, 0);
            mmorpg.fabric.npc.GodNpcs.dressSkin(npc, "rpg:entity/god/fisher", false);
            Tasks.later(10, () -> {
                mmorpg.fabric.leisure.Fisher.talk(p, npc);
                VanillaMenu.MenuGui fg = VanillaMenu.current(p);
                check("leisure: fisher window opens", fg != null && fg.page == VanillaMenu.Page.FISH);
            });
            Tasks.later(frames - 432 + 20, () -> {
                mmorpg.fabric.ui.Forms.close(p);
                p.closeContainer();
                npc.discard();
            });
        });
        Tasks.later(f0 + frames + 40, () -> film(p, step + 1));
    }

    /**
     * 2026-12-24 튜토리얼 연출 (scene:tut_smith · scene:tut_equip — quest.TheaterScenes): 평평한 세계 그 자리에서 (무대는 머리 위 하늘 — 보는 사람에게만) 처음 보는
     * 것처럼 (건너뛸 수 없음) 틀고 찍음: films/vanilla_scene_tut_<이름>. 가운데쯤 Shift 를 눌러도 건너뛰지 않는지 · 끝나면 무대 · 배우를 치웠는지
     */
    private static void tutFilm(ServerPlayer p, int step, String id) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        int len = mmorpg.fabric.quest.TheaterScenes.length(id);
        if (len <= 0) {
            check("tutorial scene " + id + " exists", false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        mmorpg.fabric.RpgHealth.healFull(p);
        int actors0 = RigActor.active();
        Tasks.later(100, () -> {
            if (p.isRemoved()) return;
            int got = mmorpg.fabric.quest.TheaterScenes.film(p, id);
            check("tutorial scene " + id + " plays (" + got + " ticks)", got == len);
            check("tutorial scene " + id + " first view cannot be skipped", mmorpg.fabric.quest.TheaterScenes.lastLocked);
            check("tutorial scene " + id + " stage has props", mmorpg.fabric.quest.TheaterScenes.props(p) > 20);
            log("tutorial scene " + id + " stage at " + mmorpg.fabric.quest.TheaterScenes.origin(p) + " · feet " + p.position());
        });
        // 가운데쯤 건너뛰기를 눌러 봄 (처음 보는 것이라 그대로)
        Tasks.later(100 + len / 2, () -> say(p, "shift on"));
        Tasks.later(100 + len / 2 + 6, () -> {
            say(p, "shift off");
            check("tutorial scene " + id + " still playing after Shift", Cutscene.watching(p) && mmorpg.fabric.quest.Theater.playing(p));
        });
        Tasks.later(100 + len + 30, () -> {
            check("tutorial scene " + id + " ended (stage gone)", !Cutscene.watching(p) && !mmorpg.fabric.quest.Theater.playing(p));
            check("tutorial scene " + id + " actors removed", RigActor.active() <= actors0);
            check("tutorial scene " + id + " marked seen", mmorpg.fabric.quest.TheaterScenes.seen(p, id));
        });
        Tasks.later(80, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            int frames = Math.min(SCENE_FRAMES, len + 40);
            String name = "vanilla_scene_tut_" + id;
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> censusWatch(name, frames));
            Tasks.later(frames + 60, () -> film(p, step + 1));
        });
    }

    /**
     * 2026-12-24 직업의 서 (scene:book_job — quest.JobBook · BookScene): 서재의 3D 책을 펴고 (책 위에 직업 아이콘) 우클릭 여섯 번 (마지막 직업) → 끝에서 한 번 더
     * (툭) → 좌클릭 두 번 → Shift (아이콘이 빛남 · 물음) → Shift 한 번 더 (고름 — 책이 빛남 · 닫힘). 진짜 클라이언트 입력 (now use · now attack · shift on/off) 이 책으로 가는지 ·
     * 고른 직업이 그 쪽 직업인지 · 닫힌 뒤 무대가 치워졌는지. films/vanilla_scene_book_job
     */
    private static void bookJobFilm(ServerPlayer p, int step) {
        MinecraftServer server = p.level().getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        mmorpg.fabric.ui.Forms.close(p);
        Cutscene.skip(p);
        mmorpg.fabric.RpgHealth.healFull(p);
        String[] chosen = {null};
        boolean[] later = {false};
        mmorpg.fabric.quest.BookScene[] book = {null};
        int flips0 = mmorpg.fabric.quest.BookScene.flips;
        int actors0 = RigActor.active();
        Tasks.later(100, () -> {
            if (p.isRemoved()) return;
            book[0] = mmorpg.fabric.quest.JobBook.openAt(p, mmorpg.fabric.quest.QuestTalk.pickableJobs(), 0, j -> chosen[0] = j.id(), () -> later[0] = true);
            check("job book opens", book[0] != null);
        });
        int t0 = 100 + 64;
        int gap = 40;
        for (int i = 0; i < 6; i++) Tasks.later(t0 + i * gap, () -> say(p, "now use"));
        int tEnd = t0 + 6 * gap;
        Tasks.later(tEnd, () -> {
            mmorpg.fabric.quest.BookScene b = book[0];
            check("job book: 6 right clicks reach the last job (" + (b == null ? -1 : b.index()) + ")", b != null && b.index() == b.count() - 1);
            check("job book: pages turned with real right clicks", mmorpg.fabric.quest.BookScene.flips - flips0 >= 6);
            check("job book: no actors (icons only)", RigActor.active() <= actors0);
        });
        Tasks.later(tEnd + 6, () -> say(p, "now use"));
        Tasks.later(tEnd + 30, () -> say(p, "now attack"));
        Tasks.later(tEnd + 30 + gap, () -> say(p, "now attack"));
        int tp = tEnd + 30 + 2 * gap + 10;
        Tasks.later(tp - 2, () -> {
            mmorpg.fabric.quest.BookScene b = book[0];
            check("job book: 2 left clicks go back (" + (b == null ? -1 : b.index()) + ")", b != null && b.index() == b.count() - 3);
        });
        Tasks.later(tp, () -> say(p, "now sneak on"));
        Tasks.later(tp + 4, () -> say(p, "now sneak off"));
        Tasks.later(tp + 12, () -> check("job book asks before choosing", book[0] != null && book[0].asking()));
        Tasks.later(tp + 44, () -> say(p, "now sneak on"));
        Tasks.later(tp + 48, () -> say(p, "now sneak off"));
        Tasks.later(tp + 48 + 80, () -> {
            List<String> order = mmorpg.fabric.quest.JobBook.lastOrder;
            String want = order.size() >= 3 ? order.get(order.size() - 3) : "?";
            check("job book chose the open page's job (" + chosen[0] + " · want " + want + ")", want.equals(chosen[0]));
            check("job book closed (camera back · stage gone)", !mmorpg.fabric.quest.BookScene.active(p) && !Cutscene.watching(p) && !mmorpg.fabric.quest.Theater.playing(p));
            check("job book: not 'later'", !later[0]);
        });
        Tasks.later(80, () -> {
            if (p.isRemoved()) return;
            run(server, "tick rate " + JOB_FILM_RATE);
            int frames = Math.min(SCENE_FRAMES, tp + 48 + 70 - 80);
            String name = "vanilla_scene_book_job";
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> censusWatch(name, frames));
            Tasks.later(frames + 80, () -> film(p, step + 1));
        });
    }

    /** 캐릭터 바꾸기 시험: 1번 캐릭터 표시 (가방 칸 20 의 이름 붙은 종이 · 태그) */
    static final String CHAR_MARK = "char1 marker", CHAR_TAG = "rpg_char_probe_1";

    /**
     * 2026-12-24 캐릭터 여러 개 (scene:chars — character.Characters): 진짜 클라이언트로 끝까지. 1번 캐릭터 (레벨 7 · 표시 종이 · 태그 · 골드 500) 에서 모험가의 서를
     * 펴고 (영상 chars_a) 우클릭 → 빈 2번 칸 → Shift 두 번 (새 캐릭터) → 설정 단계로 갔다 다시 들어옴 → 새 몸 (레벨 0 · 표시 없음 · 골드 500 그대로) → 책 → 좌클릭 →
     * Shift (1번으로 — 묻지 않음) → 다시 1번 (레벨 7 · 표시 그대로) → 책 (영상 chars_b): 잠긴 3번 칸을 골드 50 으로 열기 · 2번 캐릭터 지우기 (Q · Q · Shift) · 1번으로
     * 닫기. 클라이언트가 끊기지 않았는지 · 자원 팩을 다시 받지 않았는지 (keptPacks — 서버가 다시 보내려 했다면)
     */
    private static void charsFilm(ServerPlayer p0, int step) {
        MinecraftServer server = p0.level().getServer();
        UUID id = p0.getUUID();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p0);
        mmorpg.fabric.ui.Forms.close(p0);
        Cutscene.skip(p0);
        mmorpg.fabric.RpgHealth.healFull(p0);
        mmorpg.fabric.economy.Wallet.set(p0, mmorpg.core.Economy.Kind.GOLD, 500);
        p0.setExperienceLevels(7);
        net.minecraft.world.item.ItemStack mark = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER);
        mark.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(CHAR_MARK));
        p0.getInventory().setItem(20, mark);
        p0.addTag(CHAR_TAG);
        int swaps0 = mmorpg.fabric.character.Characters.swaps;
        mmorpg.core.CharacterFiles.Account a0 = mmorpg.fabric.character.Characters.accountOf(p0);
        log("chars: account " + (a0 == null ? "none" : "current " + a0.current + " slots " + a0.slots + " chars " + a0.chars.keySet()));
        check("chars: probe is character 1", a0 != null && a0.current == 1);
        Tasks.later(16, () -> {
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p0, "film vanilla_scene_chars_a 150");
            Tasks.later(3, () -> censusWatch("vanilla_scene_chars_a", 150));
        });
        Tasks.later(20, () -> {
            mmorpg.fabric.quest.CharSelectScene c = mmorpg.fabric.character.Characters.openSelect(p0, false);
            check("chars: select opens (" + (c == null ? -1 : c.count()) + " slots)", c != null && c.count() == 3 && c.index() == 0);
        });
        // D (오른쪽) → 빈 2번 슬롯 → 좌클릭 (새 캐릭터 — 묻지 않고 바로)
        Tasks.later(20 + 70, () -> say(p0, "now right on"));
        Tasks.later(20 + 74, () -> say(p0, "now right off"));
        Tasks.later(20 + 100, () -> {
            mmorpg.fabric.quest.CharSelectScene c = mmorpg.fabric.quest.CharSelectScene.of(p0);
            check("chars: D moves to empty slot 2", c != null && c.index() == 1 && c.slot().kind() == mmorpg.fabric.quest.CharSelectScene.Kind.EMPTY);
        });
        Tasks.later(20 + 110, () -> say(p0, "now attack"));
        Tasks.later(170, () -> run(server, "tick rate 20"));
        Tasks.later(420, () -> {
            ServerPlayer p2 = server.getPlayerList().getPlayer(id);
            mmorpg.core.CharacterFiles.Account a = p2 == null ? null : mmorpg.fabric.character.Characters.accountOf(p2);
            check("chars: client came back after the swap (new body)", p2 != null && p2 != p0 && !p2.hasDisconnected());
            check("chars: swapped once", mmorpg.fabric.character.Characters.swaps == swaps0 + 1);
            if (p2 == null) {
                Tasks.later(2, () -> log("chars: probe gone"));
                return;
            }
            check("chars: now character 2 (" + (a == null ? "?" : a.current) + ")", a != null && a.current == 2);
            check("chars: new character is fresh (level " + p2.experienceLevel + ")", p2.experienceLevel == 0 && !p2.entityTags().contains(CHAR_TAG));
            check("chars: character 1's bag stays with character 1", !CHAR_MARK.equals(p2.getInventory().getItem(20).getHoverName().getString()));
            long g = mmorpg.fabric.economy.Wallet.get(p2, mmorpg.core.Economy.Kind.GOLD);
            check("chars: gold is shared (" + g + ")", g == 500);
            check("chars: tutorials seen stay seen", mmorpg.fabric.quest.TheaterScenes.seen(p2, mmorpg.fabric.quest.TheaterScenes.SMITH));
            log("chars: resource pack pushes kept from the client " + mmorpg.fabric.character.Characters.keptPacks);
            mmorpg.fabric.quest.CharSelectScene c = mmorpg.fabric.character.Characters.openSelect(p2, false);
            check("chars: select opens on character 2", c != null && c.index() == 1);
            // A (왼쪽) → 1번 캐릭터 → 좌클릭 (들어가기)
            Tasks.later(70, () -> say(p2, "now left on"));
            Tasks.later(74, () -> say(p2, "now left off"));
            Tasks.later(100, () -> say(p2, "now attack"));
            Tasks.later(400, () -> charsBack(server, id, p2, swaps0, step));
        });
    }

    /** 캐릭터 바꾸기 시험 뒤쪽: 1번으로 돌아옴 · 슬롯 사기 · 지우기 (영상 chars_b) */
    private static void charsBack(MinecraftServer server, UUID id, ServerPlayer p2, int swaps0, int step) {
        ServerPlayer p3 = server.getPlayerList().getPlayer(id);
        mmorpg.core.CharacterFiles.Account a = p3 == null ? null : mmorpg.fabric.character.Characters.accountOf(p3);
        check("chars: back to character 1 (" + (a == null ? "?" : a.current) + ")", p3 != null && p3 != p2 && a != null && a.current == 1);
        check("chars: swapped twice", mmorpg.fabric.character.Characters.swaps == swaps0 + 2);
        if (p3 == null) return;
        check("chars: character 1 kept level 7 (" + p3.experienceLevel + ")", p3.experienceLevel == 7);
        check("chars: character 1 kept its bag", CHAR_MARK.equals(p3.getInventory().getItem(20).getHoverName().getString()));
        check("chars: character 1 kept its tag", p3.entityTags().contains(CHAR_TAG));
        check("chars: gold still shared (" + mmorpg.fabric.economy.Wallet.get(p3, mmorpg.core.Economy.Kind.GOLD) + ")",
                mmorpg.fabric.economy.Wallet.get(p3, mmorpg.core.Economy.Kind.GOLD) == 500);
        run(server, "tick rate " + JOB_FILM_RATE);
        say(p3, "film vanilla_scene_chars_b 390");
        Tasks.later(3, () -> censusWatch("vanilla_scene_chars_b", 390));
        Tasks.later(4, () -> {
            mmorpg.fabric.quest.CharSelectScene c = mmorpg.fabric.character.Characters.openSelect(p3, false);
            check("chars: select opens again (" + (c == null ? -1 : c.count()) + ")", c != null && c.count() == 3);
        });
        // D 둘 → 잠긴 3번 슬롯 → 좌클릭 (확인) → 좌클릭 (골드 50)
        Tasks.later(64, () -> say(p3, "now right on"));
        Tasks.later(68, () -> say(p3, "now right off"));
        Tasks.later(94, () -> say(p3, "now right on"));
        Tasks.later(98, () -> say(p3, "now right off"));
        Tasks.later(124, () -> say(p3, "now attack"));
        Tasks.later(140, () -> {
            mmorpg.fabric.quest.CharSelectScene c = mmorpg.fabric.quest.CharSelectScene.of(p3);
            check("chars: locked slot asks before paying", c != null && c.index() == 2 && c.asking());
        });
        Tasks.later(150, () -> say(p3, "now attack"));
        Tasks.later(170, () -> {
            mmorpg.core.CharacterFiles.Account x = mmorpg.fabric.character.Characters.accountOf(p3);
            long g = mmorpg.fabric.economy.Wallet.get(p3, mmorpg.core.Economy.Kind.GOLD);
            check("chars: slot 3 bought for 50 gold (slots " + (x == null ? -1 : x.slots) + " · gold " + g + ")", x != null && x.slots == 3 && g == 450);
        });
        // A → 2번 캐릭터 → 우클릭 (옵션) → 좌클릭 → 좌클릭 (지우기)
        Tasks.later(190, () -> say(p3, "now left on"));
        Tasks.later(194, () -> say(p3, "now left off"));
        Tasks.later(214, () -> say(p3, "now use"));
        Tasks.later(238, () -> say(p3, "now attack"));
        Tasks.later(252, () -> {
            mmorpg.fabric.quest.CharSelectScene c = mmorpg.fabric.quest.CharSelectScene.of(p3);
            check("chars: delete asks twice (" + (c == null ? "-" : c.mode()) + ")", c != null && "CONFIRM_DELETE".equals(c.mode()));
        });
        Tasks.later(262, () -> say(p3, "now attack"));
        Tasks.later(284, () -> {
            mmorpg.core.CharacterFiles.Account x = mmorpg.fabric.character.Characters.accountOf(p3);
            check("chars: character 2 deleted after two confirmations", x != null && !x.chars.containsKey(2) && x.current == 1);
        });
        // A → 1번 (지금 캐릭터) → 좌클릭 (바꾸지 않고 닫힘)
        Tasks.later(300, () -> say(p3, "now left on"));
        Tasks.later(304, () -> say(p3, "now left off"));
        Tasks.later(324, () -> say(p3, "now attack"));
        Tasks.later(380, () -> {
            check("chars: select closed on the current character (no swap)",
                    !mmorpg.fabric.quest.CharSelectScene.active(p3) && mmorpg.fabric.character.Characters.swaps == swaps0 + 2);
            run(server, "tick rate 20");
        });
        Tasks.later(450, () -> film(p3, step + 1));
    }

    /** 항구 시험: 뱃사공 (찾은 것) · 그 앞에 선 자리 */
    private static net.minecraft.world.entity.decoration.Mannequin harborFerry;

    /**
     * 2026-12-23 항구 뱃사공 (섬 맵 세계): 한마당 뱃사공 앞에 서서 (보는 쪽 = 뱃사공 머리) — 먼저 응답 없이 닫힌 창 (Forms 에 남은 것 — 대화창이 응답 없이 닫힌 경우와
     * 같음) 을 만들고 → 진짜 우클릭 → 세계 지도 쪽이 열림 → 농장 섬 칸을 누름 → 1초 뒤 농장 섬 항구에 내림.
     */
    /** 2026-12-24 세계 지도 시험의 전투력 (레벨 계수 — 섬마다 필요한 전투력이 레벨 곡선을 따름: 바다 섬 (22렙) 이 열리는 만큼, 예전 값 2,600 보다 작지 않게) */
    static int mapPreviewCp() {
        mmorpg.fabric.field.WorldMap.Island tides = mmorpg.fabric.field.WorldMap.island("tides");
        return (int) Math.max(2600, tides == null ? 0 : mmorpg.fabric.field.WorldMap.needCp(tides));
    }

    /** 게시판 장면: 기다린 횟수 */
    private static int boardWait;
    /** 게시판 창 시험 앞의 레벨 (되돌림) */
    private static int boardLevel = -1;

    /**
     * 2026-12-24 의뢰 게시판 (섬 맵 세계): 농장 섬 이동 지점으로 옮겨 게시판이 서기를 기다림 → 게시판 앞에서 봄 (vboard_0_world) → 진짜 우클릭 (Polymer 누르는 상자 —
     * 26.3 의 우클릭 메서드를 덮었는지 실제로 봄) → 게시판 창 (vboard_1_window) → 받기 (vboard_2_accepted)
     */
    private static void boardScene(ServerPlayer p, int step, int phase) {
        ServerLevel level = p.level();
        if (p.isRemoved()) return;
        switch (phase) {
            case 0 -> {
                if (!mmorpg.fabric.field.FieldWorld.isField(level)) {
                    check("board: field world", false);
                    Tasks.later(2, () -> film(p, step + 1));
                    return;
                }
                run(level.getServer(), "tick rate 20");
                Cutscene.skip(p);
                mmorpg.fabric.ui.Forms.close(p);
                net.minecraft.core.BlockPos stone = mmorpg.fabric.quest.QuestBoard.stonePosOf("harvest");
                check("board: farm waystone", stone != null);
                if (stone == null) {
                    Tasks.later(2, () -> film(p, step + 1));
                    return;
                }
                p.teleportTo(level, stone.getX() + 0.5, stone.getY() + 1, stone.getZ() + 2.5, java.util.Set.of(), 0F, 0F, true);
                boardWait = 0;
                Tasks.later(60, () -> boardScene(p, step, 1));
            }
            case 1 -> {
                mmorpg.fabric.quest.QuestBoard.Spot s = mmorpg.fabric.quest.QuestBoard.spotOf("harvest");
                if (s == null && boardWait++ < 20) {
                    Tasks.later(20, () -> boardScene(p, step, 1));
                    return;
                }
                check("board: the farm board stands by the waystone", s != null && mmorpg.fabric.quest.QuestBoard.shownCount() > 0);
                net.minecraft.core.BlockPos stone = mmorpg.fabric.quest.QuestBoard.stonePosOf("harvest");
                if (s == null || stone == null) {
                    Tasks.later(2, () -> film(p, step + 1));
                    return;
                }
                // 게시판 앞 (이동 지점 쪽으로 3.2칸) 에 서서 게시판 가운데를 봄
                Vec3 feet = s.feet();
                Vec3 toStone = Vec3.atBottomCenterOf(stone).subtract(feet).multiply(1, 0, 1);
                Vec3 dir = toStone.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toStone.normalize();
                Vec3 at = feet.add(dir.scale(3.2));
                int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, net.minecraft.util.Mth.floor(at.x),
                        net.minecraft.util.Mth.floor(at.z));
                Vec3 stand = new Vec3(at.x, Math.max(gy, feet.y), at.z);
                Vec3 look = feet.add(0, 1.4, 0).subtract(stand.add(0, p.getEyeHeight(), 0));
                float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                float pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
                p.teleportTo(level, stand.x, stand.y, stand.z, java.util.Set.of(), yaw, pitch, true);
                log("board spot " + feet + " stand " + stand + " yaw " + yaw + " pitch " + pitch);
                Tasks.later(30, () -> {
                    if (p.isRemoved()) return;
                    say(p, "hover -1");
                    say(p, "shot vboard_0_world");
                    say(p, "rclick");
                    Tasks.later(25, () -> boardScene(p, step, 2));
                });
            }
            case 2 -> {
                mmorpg.fabric.quest.BoardWindow.Gui g = mmorpg.fabric.quest.BoardWindow.current(p);
                check("board: right-clicking the board opens the board window", g != null);
                log("board window notes " + (g == null ? "-" : g.shownIds()));
                if (g == null) {
                    Tasks.later(10, () -> film(p, step + 1));
                    return;
                }
                say(p, "hover -1");
                say(p, "shot vboard_1_window");
                say(p, "slot " + VanillaMenu.idx(9, 2)); // 받기
                Tasks.later(20, () -> boardScene(p, step, 3));
            }
            case 3 -> {
                mmorpg.fabric.quest.BoardWindow.Gui g = mmorpg.fabric.quest.BoardWindow.current(p);
                mmorpg.fabric.quest.Quest q = g == null || g.selected() == null ? null : mmorpg.fabric.quest.Quests.getQuest(g.selected());
                String st = q == null ? "-" : mmorpg.fabric.quest.Quests.statusOf(p, q);
                check("board: accepted from the world board (" + st + ")", st.equals("active") || st.equals("ready"));
                say(p, "hover -1");
                say(p, "shot vboard_2_accepted");
                say(p, "close");
                Tasks.later(20, () -> {
                    if (p.isRemoved()) return;
                    say(p, "shot vboard_3_after");
                    Tasks.later(10, () -> film(p, step + 1));
                });
            }
            default -> Tasks.later(2, () -> film(p, step + 1));
        }
    }

    /** 항구 장면: 서장 첫 장면을 건너뛰었는지 · 기다린 횟수 · 이동 창으로 항구에 갔는지 */
    private static boolean harborReady, harborTravelled;
    private static int harborWait;

    private static void harborScene(ServerPlayer p, int step, int phase) {
        ServerLevel level = p.level();
        if (p.isRemoved()) return;
        switch (phase) {
            case 0 -> {
                if (!mmorpg.fabric.field.FieldWorld.isField(level)) {
                    check("harbor: field world", false);
                    Tasks.later(2, () -> film(p, step + 1));
                    return;
                }
                run(level.getServer(), "tick rate 20");
                // 2026-12-23 CI 51249929206: 처음 들어온 사람은 서장 첫 장면 (StoryFlow.startIfNew — 마을 200칸 안) 이 카메라를 가져가 우클릭이 허공 (MISS) →
                // 이야기가 시작된 뒤 장면을 건너뛰고, 끝 대사 창이 뜰 틈을 두고 창을 치운 다음 항구로
                if (!harborReady) {
                    mmorpg.fabric.quest.Quest first = mmorpg.fabric.quest.Quests.getQuest(mmorpg.fabric.quest.StoryQuests.id("c0", 1));
                    if (first != null && "available".equals(mmorpg.fabric.quest.Quests.statusOf(p, first)) && harborWait++ < 30) {
                        Tasks.later(10, () -> harborScene(p, step, 0));
                        return;
                    }
                    Cutscene.skip(p);
                    harborReady = true;
                    Tasks.later(60, () -> harborScene(p, step, 0));
                    return;
                }
                Cutscene.skip(p);
                mmorpg.fabric.ui.Forms.close(p);
                if (!harborTravelled) {
                    // 2026-12-23 섬 안 이동 창 (TravelWindow — 섬 지도 + 핀): 마을에서 열고 항구 핀을 눌러 항구로 간 뒤 뱃사공 시험
                    harborTravelled = true;
                    mmorpg.fabric.field.IslandTravel.open(p);
                    Tasks.later(20, () -> harborScene(p, step, 10));
                    return;
                }
                mmorpg.core.field.Blueprint.Mark m = null;
                for (mmorpg.core.field.Blueprint.Mark k : mmorpg.core.field.FieldBuild.build(mmorpg.fabric.field.FieldWorld.terrain()).marks()) {
                    if (k.id().equals("ferry_midgard")) m = k;
                }
                check("harbor: ferry mark on the village island", m != null);
                if (m == null) {
                    Tasks.later(2, () -> film(p, step + 1));
                    return;
                }
                Vec3 at = new Vec3(m.x(), m.y(), m.z());
                int[] d = switch (m.facing()) {
                    case "east" -> new int[] {1, 0};
                    case "west" -> new int[] {-1, 0};
                    case "north" -> new int[] {0, -1};
                    default -> new int[] {0, 1};
                };
                Vec3 stand = at.add(d[0] * 2.6, 0, d[1] * 2.6);
                p.teleportTo(level, stand.x, stand.y, stand.z, java.util.Set.of(), 0F, 0F, true);
                p.getAbilities().flying = false;
                p.getAbilities().mayfly = false;
                p.onUpdateAbilities();
                mmorpg.fabric.field.WorldMap.preview = new int[] {25, mapPreviewCp()};
                Tasks.later(40, () -> {
                    if (p.isRemoved()) return;
                    harborFerry = null;
                    for (net.minecraft.world.entity.decoration.Mannequin e : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.Mannequin.class,
                            new net.minecraft.world.phys.AABB(at, at).inflate(8))) {
                        if (mmorpg.fabric.npc.NpcData.key(e).equals("ferry_midgard")) harborFerry = e;
                    }
                    check("harbor: ferry NPC stands at the harbor", harborFerry != null);
                    if (harborFerry != null) {
                        // 뱃사공 머리를 봄
                        Vec3 eye = p.getEyePosition();
                        Vec3 head = harborFerry.position().add(0, 1.5, 0);
                        Vec3 v = head.subtract(eye);
                        float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
                        float pitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z)));
                        p.teleportTo(level, p.getX(), p.getY(), p.getZ(), java.util.Set.of(), yaw, pitch, true);
                    }
                    // 응답 없이 닫힌 창 (예: 바닐라 대화창이 다른 화면에 밀려 닫힘) — 서버는 아직 기다리는 중으로 앎. 2026-12-23 NPC 대화는 상자 창 (VanillaTalk — Esc 가
                    // 닫기 응답) 이라 바닐라 대화창으로 남은 버튼 목록 (MenuForm) 으로 만듦
                    new mmorpg.fabric.ui.MenuForm("시험", "응답 없이 닫힐 창").button("§7닫기").show(p, sel -> {});
                    Tasks.later(4, () -> {
                        if (!p.isRemoved()) p.connection.send(net.minecraft.network.protocol.common.ClientboundClearDialogPacket.INSTANCE);
                    });
                    Tasks.later(20, () -> harborScene(p, step, 1));
                });
            }
            case 10 -> {
                mmorpg.fabric.field.TravelWindow.Gui g = mmorpg.fabric.field.TravelWindow.current(p);
                check("travel window open (island map)", g != null);
                log("travel pins " + (g == null ? "-" : g.pins()));
                int harborPin = g == null ? -1 : g.pinOf("harbor");
                check("travel window: town and harbor pins", g != null && g.pinOf("town") >= 0 && harborPin >= 0);
                say(p, "hover -1");
                say(p, "shot vharbor_0_travel");
                if (harborPin < 0) {
                    Tasks.later(10, () -> harborScene(p, step, 0));
                    return;
                }
                say(p, "hover " + harborPin);
                Tasks.later(10, () -> {
                    say(p, "shot vharbor_0b_travel_pin");
                    say(p, "hover -1");
                    say(p, "slot " + harborPin);
                    Tasks.later(70, () -> harborScene(p, step, 11));
                });
            }
            case 11 -> {
                mmorpg.core.field.Blueprint.Mark hm = null;
                for (mmorpg.core.field.Blueprint.Mark k : mmorpg.core.field.FieldBuild.build(mmorpg.fabric.field.FieldWorld.terrain()).marks()) {
                    if (k.id().equals("harbor_midgard")) hm = k;
                }
                double dist = hm == null ? -1 : Math.sqrt(p.distanceToSqr(hm.x(), hm.y(), hm.z()));
                check("travel window: harbor pin took me to the harbor (" + String.format(java.util.Locale.ROOT, "%.1f", dist) + " blocks)", hm != null && dist >= 0 && dist < 10);
                say(p, "shot vharbor_0c_at_harbor");
                Tasks.later(10, () -> harborScene(p, step, 0));
            }
            case 1 -> {
                check("harbor: no cutscene / talk window before the click", !Cutscene.watching(p) && VanillaTalk.current(p) == null);
                log("harbor: pending form before the click " + mmorpg.fabric.ui.Forms.pendingId(p));
                check("harbor: a stale form is still marked open before the click", mmorpg.fabric.ui.Forms.isOpen(p));
                say(p, "hover -1");
                say(p, "shot vharbor_1_ferry");
                say(p, "rclick");
                Tasks.later(25, () -> harborScene(p, step, 2));
            }
            case 2 -> {
                VanillaMenu.MenuGui g = VanillaMenu.current(p);
                check("harbor: right-clicking the ferry opens the world map", g != null && g.page == VanillaMenu.Page.MAP);
                say(p, "hover -1");
                say(p, "shot vharbor_2_map");
                List<int[]> cells = VanillaWorldMap.cellsOf("harvest");
                if (g == null || cells.isEmpty()) {
                    mmorpg.fabric.field.WorldMap.preview = null;
                    Tasks.later(30, () -> film(p, step + 1));
                    return;
                }
                int[] rc = cells.get(cells.size() / 2);
                Tasks.later(20, () -> {
                    say(p, "slot " + VanillaMenu.idx(rc[0], rc[1]));
                    Tasks.later(70, () -> harborScene(p, step, 3));
                });
            }
            default -> {
                mmorpg.core.field.Blueprint.Mark m = null;
                for (mmorpg.core.field.Blueprint.Mark k : mmorpg.core.field.FieldBuild.build(mmorpg.fabric.field.FieldWorld.terrain()).marks()) {
                    if (k.id().equals("harbor_harvest")) m = k;
                }
                double dist = m == null ? -1 : Math.sqrt(p.distanceToSqr(m.x(), m.y(), m.z()));
                check("harbor: sailed to the farm island harbor (" + String.format(java.util.Locale.ROOT, "%.1f", dist) + " blocks)", m != null && dist >= 0 && dist < 8);
                say(p, "hover -1");
                say(p, "shot vharbor_3_arrive");
                mmorpg.fabric.field.WorldMap.preview = null;
                Tasks.later(30, () -> film(p, step + 1));
            }
        }
    }

    /** 2026-12-19 5장 성벽 위의 수르트 영상 (하늘에서 내려앉음 · 「다시, 성벽 위에서」 · 싸움 조금 · 쓰러뜨림 · 「ㄳ」) */
    static final int WALL_FRAMES = 900;
    /** 2026-12-19 6장 길목의 공허 기사 영상 (「다시, 그 길목」 330틱 · 싸움 조금 · KNIGHT_KILL_AT 에 쓰러뜨림 · 「맹세」 880틱) */
    static final int KNIGHT_FRAMES = 1440;
    static final int KNIGHT_KILL_AT = 520;
    /** 2026-12-20 7장 이야기 헬 영상 (「망자의 여왕」 400틱 · 싸움 조금 · HEL_STORY_KILL_AT 에 절반 → 「두 헬」 760틱) */
    static final int HEL_STORY_FRAMES = 1500;
    static final int HEL_STORY_KILL_AT = 660;
    /** 성벽 위의 수르트 영상: 부른 뒤 이 틱에 쓰러뜨림 (「ㄳ」 연출이 남은 장 안에) */
    static final int WALL_KILL_AT = 520;

    /** 보스 영상 동안 패턴 사이 배율 (Unit.cdMult — 보통 1) */
    static final double BOSS_FILM_CD = 0.4;

    /**
     * 2026-11-17 보스 영상 (boss:&lt;key&gt;[:old]): 영상마다 먼 곳 (x 4000 + 300 × 차례) 에 그 보스의 신전을 지어 (ArenaBuild — 못 지으면 돌 바닥) 부르고, 가운데에서
     * 남쪽으로 떨어져 보스를 보며 섬 → 뒤 위 카메라로 부름 · 등장 · 싸움을 찍음 (사람은 무적 — 맞아도 그대로). :old = 예전 그림 (JobSystem.BOSS_WYRD 끔)
     */
    private static void bossFilm(ServerPlayer p, int step, String entry, int frames, int y) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        String[] a = entry.split(":");
        String key = a[1];
        boolean old = a.length > 2 && a[2].equals("old");
        // 2026-12-26 boss:hel:more — 헬 덧붙임 차례 (BossHel.DEMO_MORE) · 영상 이름 vanilla_boss_hel_more
        boolean more = a.length > 2 && a[2].equals("more");
        mmorpg.fabric.boss.BossHel.demoMore = more;
        mmorpg.fabric.boss.BossMore.demo = more && !key.equals("hel") && !key.equals("loki") && !key.equals("baldr") ? key : null; // 2026-12-26 다른 보스 덧붙임 차례
        mmorpg.fabric.boss.BossBaldr.demoMore = more && key.equals("baldr"); // 2027-01-01 발드르 2 · 3페이즈 차례
        mmorpg.fabric.boss.BossLoki.demoMore = more && key.equals("loki"); // 2026-12-27 로키 3판 2 · 3페이즈 차례 (BossLoki.DEMO_MORE)
        if (mmorpg.fabric.boss.Bosses.module(key) == null || mmorpg.fabric.boss.Arena.BOSSES.objOrNull(key) == null) {
            check("film boss " + entry, false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        // 2026-12-19 5장 성벽 위의 수르트 · 6장 길목의 공허 기사: 섬 맵 세계 (ci/vanilla_probe.sh — 이 묶음만 mmorpg:field) 의 제단에서 찍음
        if (key.equals("surtr_wall") || key.equals("void_knight_pass") || key.equals("hel_story")) {
            wallFilm(p, step, frames, key);
            return;
        }
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        clearStrays(server);
        mmorpg.fabric.job.JobSystem.BOSS_WYRD = false; // 2026-11-17 보스 위르드식 멈춤 (사용자 "보스는 건들지 말아봐") — 보스 영상은 지금 그림 그대로
        // 짓기 규칙의 높이 (바닥 아래 4칸이 세계 바닥 + 5칸 위) — 평지 세계면 땅보다 조금 위
        int bx = 4000 + step * 300;
        int bz = 4000;
        int by = Math.max(y, level.getMinY() + 10);
        BlockPos pos = new BlockPos(bx, by, bz);
        // 몸을 먼저 옮겨 둘레 땅을 불러옴 (짓는 동안 떠 있음)
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        run(server, "tp " + NAME + " " + bx + " " + (by + 8) + " " + (bz + 10) + " 180 20");
        Tasks.later(40, () -> {
            if (p.isRemoved()) return;
            level.setBlock(pos, mmorpg.fabric.boss.AltarBlocks.block(key).defaultBlockState(), Block.UPDATE_ALL);
            mmorpg.fabric.boss.Arena.Altar al = mmorpg.fabric.boss.Arena.addAltar(key, mmorpg.fabric.npc.NpcData.dimId(level), pos);
            al.cooldownUntil = 0;
            mmorpg.fabric.boss.BossCooldowns.clear(p, null); // 2026-12-24 재사용 대기는 사람마다
            boolean building = mmorpg.fabric.boss.ArenaBuild.buildArena(al, null);
            log("film boss " + key + " build " + building + (building ? "" : " — " + mmorpg.fabric.boss.ArenaBuild.buildProblem(al)));
            if (!building) {
                stoneField(level, pos, mmorpg.fabric.boss.Arena.arenaSize(al).radius());
                al.built = true;
            }
            bossWait(p, step, key, old ? "_old" : more ? "_more" : "", frames, al, 0);
        });
    }

    /**
     * 2026-12-19 5장 5-8 성벽 위의 수르트 영상 (사용자 "성벽 위 새 싸움터"): 섬 맵의 큰 문 요새 테라스 제단 (FieldExtras — b_surtr_wall) 가운데 북쪽에 남쪽을 보고 섬 →
     * 부름 — 남쪽 하늘에서 내려앉는 등장 연출 「다시, 성벽 위에서」 → 싸움 조금 → WALL_KILL_AT 틱에 쓰러뜨림 → 「ㄳ」 연출. 섬 맵이 아니면 (제단이 없음) 건너뜀
     */
    private static void wallFilm(ServerPlayer p, int step, int frames, String key) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        BlockPos pos = null;
        // 2026-12-20 7장 이야기 헬: 필드 헬 제단 (갈래 — 이 사람이 부르면 hel_story)
        boolean helStory = key.equals("hel_story");
        String altarKey = helStory ? "hel" : key;
        for (mmorpg.fabric.field.FieldExtras.AltarSpot sp : mmorpg.fabric.field.FieldExtras.altars()) if (sp.key().equals(altarKey)) pos = sp.pos();
        String dim = mmorpg.fabric.npc.NpcData.dimId(level);
        // 2026-12-19 6장 길목의 공허 기사: 가운데 남쪽 (앞장선 사람 자리 — scene.lead) 에서 북쪽 (돌다리) 을 봄 · 「맹세」 까지
        boolean knight = key.equals("void_knight_pass") || helStory;
        int killAt = helStory ? HEL_STORY_KILL_AT : knight ? KNIGHT_KILL_AT : WALL_KILL_AT;
        if (helStory) mmorpg.fabric.quest.Ch7Scenes.forceStory = p.getUUID();
        if (pos == null || !mmorpg.fabric.field.FieldWorld.isField(level)) {
            check("film " + key + ": field world altar", false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        BlockPos at = pos;
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        clearStrays(server);
        mmorpg.fabric.job.JobSystem.BOSS_WYRD = false;
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        double dz = helStory ? -10 : knight ? -8 : 14;
        int face = knight ? 180 : 0;
        run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %d %.2f %d 8", NAME, at.getX() + 0.5, at.getY() + 6, at.getZ() + 0.5 - dz, face));
        // 땅 (요새 · 테라스 · 신전 — 섬 맵 청크가 생김) 을 불러올 때까지
        Tasks.later(100, () -> {
            if (p.isRemoved()) return;
            mmorpg.fabric.boss.Arena.Altar al = mmorpg.fabric.boss.Arena.altarAt(dim, at);
            if (al == null) al = mmorpg.fabric.boss.Arena.addAltar(altarKey, dim, at);
            al.field = true;
            al.built = true;
            al.cooldownUntil = 0;
            mmorpg.fabric.boss.BossCooldowns.clear(p, null); // 2026-12-24 재사용 대기는 사람마다
            mmorpg.fabric.boss.Arena.Altar fal = al;
            Vec3 c = mmorpg.fabric.boss.Arena.arenaCenter(al);
            p.getAbilities().flying = false;
            p.getAbilities().mayfly = false;
            p.onUpdateAbilities();
            mmorpg.fabric.RpgHealth.healFull(p);
            run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %d %.2f %d 8", NAME, c.x, al.y, c.z - dz, face));
            log("film " + key + " at " + at.toShortString() + " · floor " + level.getBlockState(at.below()) + " · chains " + mmorpg.fabric.boss.Arena.arenaFeatures(al).chains().size());
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
            Tasks.later(10, () -> {
                if (p.isRemoved()) return;
                // 카메라: 사람 뒤 (북쪽) 위에서 가운데 너머 남쪽 하늘
                mmorpg.fabric.vfx.PBridge.filmCam(p, 150, 11.0, 6.5, 4.0, Math.abs(dz), 0.2);
                mmorpg.fabric.boss.Bosses.Enc enc = mmorpg.fabric.boss.Bosses.summon(fal, p);
                check("film boss summon " + key, enc != null);
                run(server, "tick rate " + JOB_FILM_RATE);
                say(p, "film vanilla_boss_" + key + " " + frames);
                Tasks.later(3, () -> censusWatch("vanilla_boss_" + key, frames));
                Tasks.later(160, () -> {
                    if (enc == null) return;
                    enc.cdMult = BOSS_FILM_CD;
                    for (mmorpg.fabric.boss.Bosses.Unit u : enc.units) u.cdMult = BOSS_FILM_CD;
                });
                // 쓰러뜨림 → 「ㄳ」 · 「맹세」 (찍는 동안 쓰러지지 않게)
                for (int t = 20; t < frames; t += 20) Tasks.later(t, () -> {
                    if (!p.isRemoved()) mmorpg.fabric.RpgHealth.healFull(p);
                });
                Tasks.later(killAt, () -> {
                    if (enc == null || enc.boss == null || !enc.boss.isAlive()) return;
                    enc.immune = false;
                    enc.boss.setHealth(50F);
                    enc.boss.hurtServer(level, p.damageSources().playerAttack(p), 1000F);
                    log("film " + key + " kill · state " + enc.state);
                });
                Tasks.later(frames + 20, () -> {
                    if (enc != null && mmorpg.fabric.boss.Bosses.encounterAt(fal) == enc) mmorpg.fabric.boss.Bosses.endEncounter(enc, "manual");
                    film(p, step + 1);
                });
            });
        });
    }

    /** 신전을 다 지을 때까지 (최대 2분) 기다린 뒤 부름 */
    private static void bossWait(ServerPlayer p, int step, String key, String suffix, int frames, mmorpg.fabric.boss.Arena.Altar al, int waited) {
        if (p.isRemoved()) return;
        if ((mmorpg.fabric.boss.ArenaBuild.isBuilding(al) || !al.built) && waited < 2400) {
            Tasks.later(20, () -> bossWait(p, step, key, suffix, frames, al, waited + 20));
            return;
        }
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        log("film boss " + key + " built " + al.built + " after " + waited + " ticks · errors " + mmorpg.fabric.boss.ArenaBuild.lastErrors(al));
        Vec3 c = mmorpg.fabric.boss.Arena.arenaCenter(al);
        double R = mmorpg.fabric.boss.Arena.arenaSize(al).radius();
        // 2026-12-19 신의 시험: 가장자리 북 받침 (반지름 R − 2) 이 카메라 앞을 가리지 않게 사람을 더 안쪽에 · 카메라를 가깝게
        boolean trial = mmorpg.fabric.boss.Bosses.isTrial(mmorpg.fabric.boss.Arena.BOSSES.objOrNull(key));
        // 2026-12-23 필드 넓히기 뒤: 카메라 (사람 뒤 11칸) 가 결계 벽 (반지름 R) 안에 오게 R × 0.55 → 0.4
        // 2027-01-01 filmCam.back: 사람을 이만큼 떨어뜨림 · far: 카메라 거리 (큰 덩어리 보스 — 발밑의 예고까지 한 화면에)
        mmorpg.core.Obj fcam = mmorpg.fabric.boss.Arena.BOSSES.objOrNull(key) == null ? null : mmorpg.fabric.boss.Arena.BOSSES.obj(key).objOrNull("filmCam");
        double dz0 = trial ? Math.min(7, R * 0.35) : Math.min(14, R * 0.4);
        double dz = fcam != null ? fcam.numOr("back", dz0) : dz0;
        // 2026-12-19 포르티아: 사람 크기 신은 카메라를 더 가깝고 낮게 (멀면 화면에서 작음)
        // 2026-12-26 아주 큰 보스 (수르트 키 약 33칸): 카메라를 높이 · 조금 멀리 · 몸 가운데를 보게 (CI 51941232250 수르트 영상이 거의 다리만 보였음)
        mmorpg.core.Obj bdef = mmorpg.fabric.boss.Arena.BOSSES.objOrNull(key);
        double bh = bdef != null && bdef.listOrNull("box") != null ? mmorpg.fabric.boss.BossKit.bossSize(bdef).height() : 0;
        double big = !trial && bh > 16 ? bh - 16 : 0;
        double camDist0 = trial ? 7.5 : big > 0 ? Math.min(R * 0.45, 11.0 + big * 0.4) : 11.0;
        double camLook0 = 4.0 + big * 0.45;
        double camUp0 = trial ? 4.6 : 6.5 + big * 0.65;
        // 2026-12-27 보스별 영상 카메라 덮어쓰기 (BOSSES.키.filmCam {dist · up · look}): 로키 (모델 키 약 28칸 — 상자 22칸보다 큼) 영상이 허리 아래만 보였음 (CI 51975211486)
        double camDist = fcam == null ? camDist0 : fcam.has("far") ? fcam.num("far") : Math.min(camDist0, fcam.numOr("dist", camDist0));
        double camUp = fcam != null ? fcam.numOr("up", camUp0) : camUp0;
        double camLook = fcam != null ? fcam.numOr("look", camLook0) : camLook0;
        p.getAbilities().flying = false;
        p.getAbilities().mayfly = false;
        p.onUpdateAbilities();
        mmorpg.fabric.RpgHealth.healFull(p);
        run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %d %.2f 180 8", NAME, c.x, al.y, c.z + dz));
        String name = "vanilla_boss_" + key + suffix;
        mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
        if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
        Tasks.later(10, () -> {
            if (p.isRemoved()) return;
            // 카메라: 사람 뒤 오른쪽 위에서 가운데 (보스) 쪽을 봄 — 보스가 크고 필드가 넓어 직업 영상보다 멀리 · 높이
            String cam = String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f %.1f %.2f", camDist, camUp, camLook, dz, 0.2);
            say(p, "cam film 150 " + cam);
            mmorpg.fabric.vfx.PBridge.filmCam(p, 150, camDist, camUp, camLook, dz, 0.2);
            mmorpg.fabric.boss.Bosses.filmDemo = true; // 2026-12-19 신의 시험: 패턴 · 페이즈를 차례로 (다른 보스는 쓰지 않음)
            if (key.equals("baldr")) baldrCams(p, cam);
            mmorpg.fabric.boss.BossIntro.FORCE.add(p.getUUID()); // 2026-12-23 보스 입장 연출도 찍음 (시험 서버는 기본으로 꺼 둠)
            // 2026-12-24 필드 싸움처럼 결계가 닫힘 (결계 벽 — BossFields.Barrier 도 찍음): 필드 제단으로 바꾸고 도전 (신의 시험은 그대로 부름)
            mmorpg.fabric.boss.Bosses.Enc locked = null;
            if (!trial) {
                al.field = true;
                locked = mmorpg.fabric.boss.BossFields.start(p, al);
            }
            mmorpg.fabric.boss.Bosses.Enc enc = locked != null ? locked : mmorpg.fabric.boss.Bosses.summon(al, p);
            check("film boss summon " + key, enc != null);
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film " + name + " " + frames);
            log("film start tick " + Tasks.now() + " " + name); // 2026-12-26 영상 자막 자리 (보스 기록의 틱 − 이 틱 = 장)
            // 2026-12-27 이야기 로키: 체력 절반 → 「멈칫」 · 쓰러질 피해 → 「…헬.」 (헬이 곁에서 · 처치로 끝)
            if (key.equals("loki_story") && enc != null) {
                Tasks.later(LOKI_HALF_AT, () -> {
                    if (enc.boss == null || !enc.boss.isAlive()) return;
                    enc.boss.setHealth(enc.boss.getMaxHealth() * 0.52F);
                    enc.boss.hurtServer(level, p.damageSources().playerAttack(p), enc.boss.getMaxHealth() * 0.04F);
                    log("film loki_story half · halves " + mmorpg.fabric.boss.LokiStory.halves);
                });
                Tasks.later(LOKI_KILL_AT, () -> {
                    if (enc.boss == null || !enc.boss.isAlive()) return;
                    enc.boss.setHealth(enc.boss.getMaxHealth() * 0.02F);
                    enc.boss.hurtServer(level, p.damageSources().playerAttack(p), enc.boss.getMaxHealth() * 0.1F);
                    log("film loki_story finale · finales " + mmorpg.fabric.boss.LokiStory.finales);
                });
            }
            Tasks.later(3, () -> censusWatch(name, frames));
            // 등장이 끝난 뒤 패턴 사이를 줄임 (영상 안에 여럿)
            Tasks.later(90, () -> {
                if (enc == null) return;
                enc.cdMult = BOSS_FILM_CD;
                for (mmorpg.fabric.boss.Bosses.Unit u : enc.units) u.cdMult = BOSS_FILM_CD;
            });
            Tasks.later(frames + 20, () -> {
                mmorpg.fabric.boss.Bosses.filmDemo = false;
                mmorpg.fabric.boss.BossHel.demoMore = false;
                mmorpg.fabric.boss.BossMore.demo = null;
                mmorpg.fabric.boss.BossBaldr.demoCam = id -> {};
                mmorpg.fabric.boss.BossIntro.FORCE.remove(p.getUUID());
                if (enc != null && mmorpg.fabric.boss.Bosses.encounterAt(al) == enc) mmorpg.fabric.boss.Bosses.endEncounter(enc, "manual");
                mmorpg.fabric.boss.Arena.removeAltar(al);
                film(p, step + 1);
            });
        });
    }

    /** 2027-01-01 발드르 영상: 「눈먼 형제」 (회드 · 보스 · 사람이 한 줄) 만 옆에서, 나머지는 사람 뒤에서 (cam = 거리 높이 보는높이 앞 따라감) */
    private static void baldrCams(ServerPlayer p, String cam) {
        String[] last = {""};
        mmorpg.fabric.boss.BossBaldr.demoCam = id -> {
            String c = id.equals("hodr") ? "88 32.0 18.0 8.0 24.0 0.2" : "150 " + cam;
            if (c.equals(last[0]) || p.isRemoved()) return;
            last[0] = c;
            say(p, "now cam film " + c);
            double[] v = java.util.Arrays.stream(c.split(" ")).mapToDouble(Double::parseDouble).toArray();
            mmorpg.fabric.vfx.PBridge.filmCam(p, v[0], v[1], v[2], v[3], v[4], v[5]);
        };
    }

    /** 2027-01-01 레이드 전당 영상의 장 수 (도착 연출 15초 + 등장 + 싸움 + 「새벽」) */
    static final int RAID_FRAMES = 2420;

    /**
     * 2027-01-01 주간 레이드를 진짜 자리에서 (scene:raid_baldr — 섬 맵 세계 · films/vanilla_scene_raid_baldr): 엔드의 전당이 다 지어지기를 기다려 틈으로 간 것처럼 도착 →
     * 「헬의 부탁」 → 싸움 원에서 부름 → BossBaldr.DEMO_RAID 차례 → 「새벽」 (보상까지)
     */
    private static void raidFilm(ServerPlayer p, int step, String film, int waited) {
        boolean acts = film.endsWith("_acts"); // 도착 · 끝 연출 없이 협동 기믹만
        String key = acts ? film.substring(0, film.length() - 5) : film;
        if (p.isRemoved()) return;
        MinecraftServer server = p.level().getServer();
        if (waited == 0) {
            run(server, "tick rate 20");
            mmorpg.fabric.rune.RuneKit.filmReset(p);
            mmorpg.fabric.ui.Forms.close(p);
            clearStrays(server);
        }
        List<mmorpg.fabric.boss.Arena.Altar> st = mmorpg.fabric.boss.LokiStage.stages(key, true);
        if (st.isEmpty()) {
            if (waited < 9000) Tasks.later(40, () -> raidFilm(p, step, film, waited + 40));
            else {
                check("film raid " + key + ": hall built", false);
                film(p, step + 1);
            }
            return;
        }
        log("film raid " + key + " hall built after " + waited + " ticks");
        mmorpg.fabric.boss.Arena.Altar al = st.get(0);
        String name = "vanilla_scene_raid_" + film;
        int frames = acts ? 2150 : RAID_FRAMES;
        p.getAbilities().flying = false;
        p.getAbilities().mayfly = false;
        p.onUpdateAbilities();
        mmorpg.fabric.RpgHealth.healFull(p);
        mmorpg.fabric.boss.BossCooldowns.clear(p, null);
        if (mmorpg.fabric.job.JobSystem.jobOf(p).isEmpty()) mmorpg.fabric.job.JobSystem.setJob(p, "swordsman");
        Cutscene.skip(p); // 새 사람의 이야기 연출이 돌고 있으면
        p.addTag("rpg.baldr_ask"); // 도착 연출은 카메라를 맞춘 뒤 바로 틂
        // 원에 들어섰을 때의 도전 창이 화면을 덮지 않게 (부르기 직전에 되돌림)
        var sealed0 = mmorpg.fabric.boss.BossFields.sealed;
        mmorpg.fabric.boss.BossFields.sealed = (q, b) -> q == p || sealed0.test(q, b);
        check("film raid " + key + ": arrived", mmorpg.fabric.boss.LokiStage.travel(p, al, key) == al);
        mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
        if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
        mmorpg.core.Obj fcam = mmorpg.fabric.boss.Arena.BOSSES.obj(key).obj("filmCam");
        Vec3 c = mmorpg.fabric.boss.Arena.arenaCenter(al);
        String cam = String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f %.1f %.2f", fcam.num("far"), fcam.num("up"), fcam.num("look"), fcam.num("back"), 0.2);
        Tasks.later(20, () -> {
            Cutscene.skip(p);
            mmorpg.fabric.ui.Forms.close(p);
            run(server, String.format(java.util.Locale.ROOT, "execute in %s run tp %s %.2f %d %.2f 180 8", al.dim, NAME, c.x, al.y, c.z + fcam.num("back")));
        });
        // 땅이 다 보일 때까지 조금 기다린 뒤 카메라 → 찍기 (영상이 도는 동안은 사진기가 다른 신호를 미룸)
        Tasks.later(90, () -> {
            say(p, "cam film 150 " + cam);
            mmorpg.fabric.vfx.PBridge.filmCam(p, 150, fcam.num("far"), fcam.num("up"), fcam.num("look"), fcam.num("back"), 0.2);
        });
        int s0 = 100;
        Tasks.later(s0, () -> {
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film " + name + " " + frames);
            log("film start tick " + Tasks.now() + " " + name);
        });
        Tasks.later(s0 + 3, () -> censusWatch(name, frames));
        for (int t = 20; t < frames; t += 20) Tasks.later(s0 + t, () -> {
            if (!p.isRemoved()) mmorpg.fabric.RpgHealth.healFull(p);
        });
        log("film raid " + film + " dark spots on arrival " + mmorpg.fabric.boss.StageLight.darkCount(al));
        Tasks.later(s0 + 400, () -> check("film raid " + film + ": the hall is lit (" + mmorpg.fabric.boss.StageLight.darkCount(al) + " dark spots, "
                + mmorpg.fabric.boss.StageLight.repaired + " recomputed)", mmorpg.fabric.boss.StageLight.darkCount(al) == 0));
        if (!acts) Tasks.later(s0 + 8, () -> {
            Cutscene.skip(p);
            mmorpg.fabric.boss.BaldrStory.ask(p, al);
        });
        Tasks.later(s0 + 8 + (acts ? 0 : mmorpg.fabric.boss.BaldrStory.ASK + 16), () -> {
            if (p.isRemoved()) return;
            baldrCams(p, cam);
            mmorpg.fabric.boss.Bosses.filmDemo = true;
            mmorpg.fabric.boss.BossBaldr.demoList = acts ? mmorpg.fabric.boss.BossBaldr.DEMO_RAID_ACTS : mmorpg.fabric.boss.BossBaldr.DEMO_RAID;
            mmorpg.fabric.boss.BossIntro.FORCE.add(p.getUUID());
            mmorpg.fabric.boss.BossFields.sealed = sealed0;
            mmorpg.fabric.boss.Bosses.Enc enc = mmorpg.fabric.boss.Bosses.summon(al, p);
            check("film raid summon " + key, enc != null);
        });
        Tasks.later(s0 + frames + 20, () -> {
            mmorpg.fabric.boss.Bosses.filmDemo = false;
            mmorpg.fabric.boss.BossBaldr.demoList = null;
            mmorpg.fabric.boss.BossBaldr.demoCam = id -> {};
            mmorpg.fabric.boss.BossIntro.FORCE.remove(p.getUUID());
            mmorpg.fabric.boss.Bosses.Enc enc = mmorpg.fabric.boss.Bosses.encounterAt(al);
            if (!acts) check("film raid " + key + ": dawn reached", mmorpg.fabric.boss.BaldrStory.finales > 0);
            if (enc != null) mmorpg.fabric.boss.Bosses.endEncounter(enc, "manual");
            run(server, "tick rate 20");
            mmorpg.fabric.boss.LokiStage.goBack(p);
            Tasks.later(40, () -> film(p, step + 1));
        });
    }

    /** 신전을 못 지을 때의 돌 바닥 (게임 시험 RpgNidhoggTests.field 와 같음 — 반지름 + 6 · 위 10칸 비움) */
    /** 2026-12-20 보스 모델 보기 영상의 장 수 (대기 · 동작 몇 · 카메라가 한 바퀴 반) */
    static final int MODEL_FRAMES = 400;

    /**
     * 2026-12-20 보스 모델 보기 (bossmodel:&lt;엔티티 키&gt;[@높이][:동작/초~동작/초…] — 영상 목록이 + 를 쉼표로 바꾸므로 동작 사이는 ~): 싸움 없이 먼 평평한 돌 바닥 (x 6000 + 400 × 차례) 에 보스 엔티티
     * (rpg:boss_&lt;키&gt; — 움직이지 않음 · 맞지 않음) 를 세우고, 연출 카메라 (Cutscene — 내 몸은 숨김) 가 높이 H 칸 (기본 8) 에 맞춘 거리에서
     * 앞 → 오른쪽 → 뒤 → 왼쪽 → 앞으로 천천히 돎 · 끝에 얼굴 가까이. 동작은 대기 2초 뒤 정한 것을 차례로 (동작마다 그 길이 + 1초 쉼) 다시 처음부터.
     */
    private static void bossModelFilm(ServerPlayer p, int step, String spec, int frames, int y) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        String[] parts = spec.split(":", 2);
        String key = parts[0];
        double H = 8;
        int at = key.indexOf('@');
        if (at > 0) {
            try {
                H = Double.parseDouble(key.substring(at + 1));
            } catch (NumberFormatException ignored) {
                // 기본 높이
            }
            key = key.substring(0, at);
        }
        // 2026-12-21 소품 · 몬스터 모델 보기 (사용자 "패턴하고 연출에서도 모댈 바꾸고"): 키 뒤 #이름=값 = 엔티티 속성 rpg:이름 (고리 반지름 · 핵 부위)
        final java.util.Map<String, Double> props = new java.util.LinkedHashMap<>();
        int hash = key.indexOf('#');
        if (hash > 0) {
            for (String kv : key.substring(hash + 1).split("#")) {
                int eq = kv.indexOf('=');
                if (eq > 0) {
                    try {
                        props.put("rpg:" + kv.substring(0, eq), Double.parseDouble(kv.substring(eq + 1)));
                    } catch (NumberFormatException ignored) {
                        // 숫자가 아니면 뺌
                    }
                }
            }
            key = key.substring(0, hash);
        }
        final String k = key;
        final double h = H;
        final List<String> moves = parts.length > 1 ? List.of(parts[1].split("~")) : List.of();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        clearStrays(server);
        int bx = 6000 + step * 400;
        int bz = 6000;
        int by = Math.max(y, level.getMinY() + 10);
        BlockPos pos = new BlockPos(bx, by, bz);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        run(server, "tp " + NAME + " " + bx + " " + (by + 8) + " " + (bz + 14) + " 180 20");
        Tasks.later(40, () -> {
            if (p.isRemoved()) return;
            stoneField(level, pos, (int) Math.ceil(h * 1.6) + 4);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            var type = mmorpg.fabric.mob.RpgEntities.type("rpg:boss_" + k);
            final boolean bossType = type != null;
            if (type == null) type = mmorpg.fabric.mob.RpgEntities.type("rpg:" + k); // 소품 (prop_…) · 몬스터 (worm_larva)
            mmorpg.fabric.mob.BedrockMob b = type == null ? null : type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (b == null) {
                check("film bossmodel " + k, false);
                Tasks.later(2, () -> film(p, step + 1));
                return;
            }
            Vec3 c = new Vec3(bx + 0.5, by, bz + 0.5);
            b.snapTo(c.x, c.y, c.z, 0F, 0F);
            b.setNoAi(true);
            b.addTag(Monsters.FILM_TARGET_TAG);
            var hp = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(200_000);
            b.setHealth(b.getMaxHealth());
            props.forEach((pk, pv) -> b.setProp(pk, pv.doubleValue()));
            level.addFreshEntity(b);
            SPAWNED.add(b);
            check("film bossmodel " + k, true);
            // 동작: 대기 2초 → 정한 것을 차례로 (길이를 모르면 3초) · 1초 쉼 → 끝까지 되풀이
            int t = 40;
            int guard = 0;
            while (!moves.isEmpty() && t < frames - 20 && guard++ < 40) {
                for (String mv : moves) {
                    if (t >= frames - 20) break;
                    // 동작 이름 뒤 /초 = 그 동작에 줄 시간 (없으면 4초)
                    String[] mt = mv.split("/");
                    // 동작 이름 (보스 animation.rpg.boss.<키> · 소품 animation.rpg.prop.<키 — prop_ 뺌> · 몬스터 animation.rpg.monster.<키>, 「소품.동작」 이면 그 소품의 것)
                    final String id = mt[0].contains(".") ? "animation.rpg.prop." + mt[0]
                            : bossType ? "animation.rpg.boss." + mmorpg.core.Mobs.baseKey(k) + "." + mt[0]
                            : k.startsWith("prop_") ? "animation.rpg.prop." + k.substring(5) + "." + mt[0] : "animation.rpg.monster." + k + "." + mt[0];
                    double len = 4.0;
                    if (mt.length > 1) {
                        try {
                            len = Double.parseDouble(mt[1]);
                        } catch (NumberFormatException ignored) {
                            // 기본 4초
                        }
                    }
                    final int tt = t;
                    Tasks.later(tt + 20, () -> {
                        if (!b.isRemoved()) b.playAnimation(id, "rpg_atk", "0");
                    });
                    t += (int) Math.round(len * 20) + 20;
                }
            }
            // 카메라: 얼굴 쪽 (+Z — 엔티티가 보는 쪽) 에서 시작해 한 바퀴 반 (각 다리 linear) → 얼굴 가까이
            double R = Math.max(5, h * 1.25);
            double eyeY = c.y + h * 0.55;
            Vec3 look = new Vec3(c.x, c.y + h * 0.5, c.z);
            List<mmorpg.fabric.vanilla.Cutscene.Shot> shots = new ArrayList<>();
            int legs = 12;
            int legT = (frames - 70) / legs;
            for (int i = 0; i < legs; i++) {
                double a0 = Math.PI * 2 * i / 8.0;
                double a1 = Math.PI * 2 * (i + 1) / 8.0;
                double r0 = R * (i < 8 ? 1.0 : 0.85);
                double r1 = R * (i + 1 < 8 ? 1.0 : 0.85);
                Vec3 e0 = new Vec3(c.x + Math.sin(a0) * r0, eyeY + (i >= 8 ? h * 0.25 : 0), c.z + Math.cos(a0) * r0);
                Vec3 e1 = new Vec3(c.x + Math.sin(a1) * r1, eyeY + (i + 1 >= 8 ? h * 0.25 : 0), c.z + Math.cos(a1) * r1);
                shots.add(mmorpg.fabric.vanilla.Cutscene.Shot.linear(e0, e1, look, look, legT));
            }
            Vec3 face = new Vec3(c.x, c.y + h * 0.85, c.z);
            Vec3 last = shots.get(shots.size() - 1).eyeTo();
            shots.add(new mmorpg.fabric.vanilla.Cutscene.Shot(last, new Vec3(c.x + h * 0.25, c.y + h * 0.9, c.z + h * 0.55), look, face, 60, true));
            Tasks.later(20, () -> {
                if (p.isRemoved()) return;
                run(server, "tick rate " + JOB_FILM_RATE);
                mmorpg.fabric.vanilla.Cutscene.playWithoutSelf(level, List.of(p), shots, List.of(), null);
                say(p, "film vanilla_bossmodel_" + k + " " + frames);
                Tasks.later(frames + 24, () -> {
                    if (!b.isRemoved()) b.discard();
                    film(p, step + 1);
                });
            });
        });
    }

    private static void stoneField(ServerLevel level, BlockPos pos, int radius) {
        net.minecraft.world.level.block.state.BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        net.minecraft.world.level.block.state.BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -(radius + 6); dx <= radius + 6; dx++) {
            for (int dz = -(radius + 6); dz <= radius + 6; dz++) {
                m.set(pos.getX() + dx, pos.getY() - 1, pos.getZ() + dz);
                level.setBlock(m, stone, Block.UPDATE_CLIENTS);
                for (int dy = 0; dy < 10; dy++) {
                    if (dx == 0 && dz == 0 && dy == 0) continue; // 제단 블록
                    m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!level.getBlockState(m).isAir()) level.setBlock(m, air, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /**
     * 2026-11-12 census: 룬 하나를 쓰고 사진 둘 (쓴 뒤 10 · 26틱 — 영상 카메라) · 파티클 다리 셈을 로그 (이 룬이 보낸 파티클 ID · 글자 표시 · 가루 · 버림 · 그림 없음 ·
     * 카드 · 가장 많이 떠 있던 수) → 다음 룬 (쓴 뒤 70틱)
     */
    private static void census(ServerPlayer p, mmorpg.core.Runes.Rune r, String name, int step) {
        java.util.Map<String, Integer> seen0 = new java.util.TreeMap<>(mmorpg.fabric.vfx.PBridge.SEEN);
        int made0 = mmorpg.fabric.vfx.PBridge.made;
        int dust0 = mmorpg.fabric.vfx.PBridge.dusts;
        int drop0 = mmorpg.fabric.vfx.PBridge.dropped;
        int no0 = mmorpg.fabric.vfx.PBridge.noGlyph;
        int card0 = mmorpg.fabric.vfx.PBridge.cards;
        int solo0 = mmorpg.fabric.vfx.PBridge.soloReused;
        int[] peak = {0};
        boolean ok = mmorpg.fabric.rune.RuneCast.castRune(p, r, false);
        check("census cast " + name, ok);
        for (int t = 1; t <= 66; t++) Tasks.later(t, () -> peak[0] = Math.max(peak[0], mmorpg.fabric.vfx.PBridge.live()));
        Tasks.later(10, () -> say(p, "shot census_" + r.family() + "_" + r.grade() + "_a"));
        Tasks.later(26, () -> say(p, "shot census_" + r.family() + "_" + r.grade() + "_b"));
        Tasks.later(68, () -> {
            StringBuilder b = new StringBuilder();
            for (var e : mmorpg.fabric.vfx.PBridge.SEEN.entrySet()) {
                int d = e.getValue() - seen0.getOrDefault(e.getKey(), 0);
                if (d > 0) b.append(e.getKey().replace("rpg:", "")).append('=').append(d).append(' ');
            }
            log("census " + name + " made " + (mmorpg.fabric.vfx.PBridge.made - made0) + " dust " + (mmorpg.fabric.vfx.PBridge.dusts - dust0) + " dropped "
                    + (mmorpg.fabric.vfx.PBridge.dropped - drop0) + " noGlyph " + (mmorpg.fabric.vfx.PBridge.noGlyph - no0) + " cards "
                    + (mmorpg.fabric.vfx.PBridge.cards - card0) + " solo " + (mmorpg.fabric.vfx.PBridge.soloReused - solo0) + " peak " + peak[0] + " vfx "
                    + mmorpg.fabric.vfx.Vfx.active() + " | " + b.toString().trim());
            Tasks.later(2, () -> film(p, step + 1));
        });
    }

    // ------------------------------------------------------------ 2026-11-12 직업 스킬 영상 (VFILM job:<직업> · job:<스킬 id>)

    /**
     * 직업 스킬 영상의 끝 틱 (모드 영상 RpgJobGallery 의 CASES — 칸 순서. "24a3" = 태세 · 강화라 끝에 평타를 치고 3틱 더): 영상 장 수 = 쓰기 전 3 + 끝 + 8
     * (+ 평타 뒤 + 12)
     */
    private static final java.util.Map<String, String> JOB_TIMES = java.util.Map.ofEntries(
            java.util.Map.entry("swordsman", "30 16 22 24a3 66"),
            java.util.Map.entry("spellblade", "22 20 42 28 72"),
            java.util.Map.entry("warrior", "24 22 54 24a3 80"),
            java.util.Map.entry("mage", "18 18 76 58 84"),
            // 2026-11-15 팬텀 아처 (RpgJobGallery CASES_AR). 직업 전용 이펙트 영상: 블레이드 레인 (꽂힌 칼이 56틱에 터짐 — 64 는 폭발 첫 칸에서 끝났음) ·
            // 팬텀 버스트 (폭발 꼬리) 를 끝까지 (CI 43675143452: 90 · 60 · 112 는 폭발 뒤 빈 장면이 1초 남짓 — 줄임)
            java.util.Map.entry("archer", "18 30 80 50 100"),
            java.util.Map.entry("assassin", "20 50 50 24a4 58"),
            java.util.Map.entry("lancer", "20 22 24 30a3 66"),
            java.util.Map.entry("reaper", "22 34 16 24a3 90"),
            java.util.Map.entry("paladin", "34 28 34 30a3 86"), // 2026-12-25 새 스킬셋 (썬더 콤보 셋째 25 · 러시 내려찍기 14 · 솟구침 18 · 십자가 터짐 62)
            java.util.Map.entry("priest", "24 20 100 24a12 114"), // 2026-12-27 꽃의 성녀 (칼날 14 · 블링크 10 · 정원이 핌 90 · 나비 · 꽃씨 개화 102 — 같은 날 세인트에서 옮김)
            java.util.Map.entry("guardian", "14 16 30 24a3 180"),
            java.util.Map.entry("swordmaster", "28 26 36 26a3 52"),
            java.util.Map.entry("bloodknight", "42 18 46 26a3 52"),
            java.util.Map.entry("giantslayer", "30 34 40 30a4 74"), // 2026-11-28 자이언트 슬레이어 (워로드 자리 — 헤븐 클리버 쪼개짐 44 · 가라앉는 도끼까지)
            java.util.Map.entry("frostraider", "34 26 42 26a3 66"),
            java.util.Map.entry("arcaneblade", "28 22 32 30 48"),
            java.util.Map.entry("elementalblade", "30 22 50 20a4 86"),
            java.util.Map.entry("arcmage", "28 32 82 80 80"),
            java.util.Map.entry("necromancer", "36 80 56 124 90"),
            java.util.Map.entry("spiritist", "36a10 34a10 58a10 42a10 68a10"), // 2027-01-02 정령술사 (정령이 작아져 곁에 온 뒤 평타 — 곁의 정령이 탄을 쏨)
            java.util.Map.entry("elementalist", "46a10 34a10 88a10 58a10 124"), // 2027-01-02 엘리멘탈리스트 (키메라가 다시 흩어지는 것까지)
            java.util.Map.entry("spiritbrawler", "40a4 42a4 48a4 64a4 108"), // 2027-01-02 스피릿 브롤러 (사람으로 돌아온 뒤 평타 = 정령의 주먹)
            java.util.Map.entry("arsenalking", "22 30 66 40 104"), // 2026-11-15 궁수 2차 (옛 스나이퍼 · 배틀 아처 대신)
            java.util.Map.entry("bladeranger", "20 30 40 40 104"), // 2026-11-16 라이징 엣지 (30 내리꽂음) · 블레이드 이클립스 (88 거대한 X)
            java.util.Map.entry("trickster", "40 26 46 24a8 90"), // 2026-12-27 표식 15 — 터뜨린 숫자 열여섯 줄 · 가득 장미 셋까지
            java.util.Map.entry("pierrot", "58 22 34 70 100"),
            java.util.Map.entry("stormlancer", "36 28 48 34 86"),
            java.util.Map.entry("dragoon", "40 48 46 42 82"), // 2026-11-13 변신: 사람으로 돌아오는 것까지 (끝 + DragonForm.LINGER)
            java.util.Map.entry("soulreaper", "30 30 62 26a3 66"),
            java.util.Map.entry("executioner", "30 24 34 26a3 80"),
            java.util.Map.entry("thunderlord", "28 24 40 24a3 66"),
            java.util.Map.entry("tyrant", "22 24 54 24a3 62"),
            java.util.Map.entry("saint", "26 18 100 24a8 124"), // 2026-12-27 빛의 성녀 (스마이트 터짐 16 · 차지 6 · 서클 기둥 90 · 프레이어 빛의 창 셋 · 대천사 폭발 106 → 흩어짐 — 같은 날 사제에서 옮김)
            java.util.Map.entry("warlock", "110 26 30a3 126 60"), // 2026-12-23 리메이크: 생귄 레인 (10초 중 앞 5초) · 크로스 · 블러드 윙 (태세 — 끝에 평타) · 체인 (120 까지) · 창세록 (왕관 → 24 터짐)
            java.util.Map.entry("yggwarden", "26 22 52 34 186"), // 2026-11-28 이그드라실 워든 (피닉스 가드 자리 — 포트리스 8초 · 무너짐 170 까지)
            java.util.Map.entry("darkknight", "28 22 52 30a3 74")); // 2026-12-26 명계불 집행관 (혼불 16 · 내려찍기 8 · 처형 38 · 단두대 46 → 기사가 흩어짐 66)
    /** 2026-11-28 피에로 펑! 영상의 장 수 (맞음 → 30틱 투명 → 짠 → 남은 색종이) */
    static final int POP_FRAMES = 64;
    /** 다시 쓰는 스킬 (RpgJobGallery.AGAIN — JobRecast): 쓴 뒤 이 틱들에 같은 칸을 다시 누름 */
    private static final java.util.Map<String, int[]> JOB_AGAIN = java.util.Map.ofEntries(java.util.Map.entry("bloodknight_cleave", new int[] {12, 24}),
            java.util.Map.entry("necromancer_call", new int[] {16}),
            java.util.Map.entry("trickster_swap", new int[] {12}), java.util.Map.entry("trickster_dash", new int[] {16}),
            java.util.Map.entry("stormlancer_drive", new int[] {12}), java.util.Map.entry("stormlancer_rend", new int[] {20}),
            java.util.Map.entry("dragoon_jump", new int[] {16}), java.util.Map.entry("executioner_ult", new int[] {36}),
            java.util.Map.entry("executioner_headhunt", new int[] {14}),
            java.util.Map.entry("frostraider_throw", new int[] {14}), java.util.Map.entry("elementalblade_flare", new int[] {12}));
    /** 과녁 자리 (RpgJobGallery.TARGETS — 앞 과녁 · 무리 · 양옆): 집 (0.5, 0.5) 에서 남쪽 (+z) 을 봄 */
    private static final double[][] JOB_TARGETS = {{0.5, 3.2}, {-1.2, 4.5}, {2.2, 4.5}, {0.5, 6.0}, {-3.0, 2.5}, {4.0, 2.5}};

    /** what = 직업 id (다섯 칸) 또는 스킬 id (그 칸 하나) */
    private static void jobList(String what) {
        mmorpg.core.Jobs.Job j = mmorpg.core.Jobs.job(what);
        if (j != null) {
            for (int s = 0; s < mmorpg.core.Jobs.SLOTS; s++) {
                mmorpg.core.Jobs.Skill k = j.skill(s);
                if (k != null && !k.id().isEmpty()) addJob(j, s);
            }
            return;
        }
        List<mmorpg.core.Jobs.Job> all = new ArrayList<>(mmorpg.core.Jobs.all());
        all.addAll(mmorpg.core.Jobs.allAdvanced());
        for (mmorpg.core.Jobs.Job x : all) {
            mmorpg.core.Jobs.Skill k = x.skill(what);
            if (k != null) {
                addJob(x, k.slot());
                return;
            }
        }
        log("film list: no job or job skill '" + what + "'");
    }

    private static void addJob(mmorpg.core.Jobs.Job j, int slot) {
        int[] t = jobTime(j.id(), slot);
        FILM_RUNES.add("job:" + j.id() + ":" + slot);
        FILM_FRAMES.add(3 + t[0] + 8 + (t[1] > 0 ? t[2] + 12 : 0));
    }

    /** {끝 틱, 평타를 치는지 (1), 평타 뒤 틱} — 표에 없으면 60틱 */
    private static int[] jobTime(String job, int slot) {
        String row = JOB_TIMES.get(job);
        String[] a = row == null ? new String[0] : row.split(" ");
        if (slot < 0 || slot >= a.length) return new int[] {60, 0, 3};
        String c = a[slot];
        int cut = c.indexOf('a');
        if (cut < 0) return new int[] {Integer.parseInt(c), 0, 3};
        return new int[] {Integer.parseInt(c.substring(0, cut)), 1, Integer.parseInt(c.substring(cut + 1))};
    }

    /** 2026-11-14 영상 세계에 저절로 생긴 슬라임 · 동물 (영상 과녁 앞을 가림 — CI 43533817567) 을 지움. RPG 몹 · 과녁은 건드리지 않음 */
    private static void clearStrays(MinecraftServer server) {
        for (String t : new String[] {"slime", "pig", "cow", "sheep", "chicken", "horse", "donkey", "rabbit"}) run(server, "kill @e[type=minecraft:" + t + "]");
    }

    /** 영상 카메라 (RpgJobGallery.filmView — 거리 · 높이 · 보는 높이 · 따라가는 몫, 그 밖은 RpgFilm 처음 값) */
    private static double[] jobView(String id) {
        return switch (id) {
            case "swordmaster_ult" -> new double[] {11.5, 3.0, 5.6, 0.4};
            case "swordmaster_echo" -> new double[] {8.5, 3.2, 1.2, 0.3};
            // 2026-11-15 소드 생추어리: 12칸 불꽃 고리 · 칼 들판 · 겨눈 곳 하늘 7칸에서 내리꽂힘 — 위에서 넓게
            case "archer_ult" -> new double[] {13.0, 4.6, 1.6, 0.3};
            // 블레이드 레인: 과녁 위 7칸 하늘의 칼 물결
            case "archer_blades" -> new double[] {6.0, 3.0, 3.6, 0.5}; // 2026-11-15 9칸 · 7.5칸은 칼 물결 · 폭발이 작게 보였음
            // 2026-11-15 가까이 (사용자 "너무 저퀄" — 멀리서 작게 보였음): 소드 볼트 · 크로스 팽 · 팬텀 버스트
            // (2026-11-15 처음 값 6.0 ~ 7.0 은 기본 6.0 과 거의 같아 그대로 멀었음 → 4 ~ 5칸)
            case "archer_volley" -> new double[] {4.2, 1.8, 1.5, 0.7};
            case "archer_cross" -> new double[] {5.0, 2.0, 1.4, 0.5};
            case "archer_burst" -> new double[] {4.4, 1.9, 1.5, 0.7};
            // 2026-11-15 아스널 킹: 등 뒤 문 (뒤 · 위 3 ~ 6칸) 이 보이게 옆에서 · 하늘 문 · 거대한 보물은 멀리 위를
            case "arsenalking_volley" -> new double[] {5.5, 2.4, 2.4, 0.6};
            // 2026-11-15 직업 전용 그림 영상 (CI 43681025801): 하늘 문 · 큰 문이 화면 위로 잘렸음 → 위를 봄, 킹스 체인은 작아 가까이
            case "arsenalking_chain" -> new double[] {5.4, 2.3, 1.8, 0.5};
            case "arsenalking_rain" -> new double[] {10.5, 3.0, 5.0, 0.5};
            case "arsenalking_judge" -> new double[] {9.0, 2.6, 4.8, 0.5};
            case "arsenalking_ult" -> new double[] {13.0, 4.4, 3.6, 0.3};
            // 블레이드 레인저: 가까이 (쌍검 베기) · 라이징 엣지 · 블레이드 이클립스는 둘레가 보이게
            case "bladeranger_twin" -> new double[] {4.6, 1.9, 1.6, 0.7};
            // 2026-11-15 직업 전용 그림 영상: 블레이드 부메랑 · 포지 브레이커가 작게 보였음 → 가까이
            case "bladeranger_boomerang" -> new double[] {5.0, 2.2, 1.5, 0.5};
            case "bladeranger_storm" -> new double[] {7.0, 2.6, 2.1, 0.6}; // 2026-11-16 라이징 엣지: 2.6칸 뛰어올라 공중 연타 — 조금 멀리 · 위를
            case "bladeranger_forge" -> new double[] {5.2, 2.6, 2.0, 0.6};
            case "bladeranger_ult" -> new double[] {12.5, 4.6, 1.6, 0.35}; // 2026-11-16 블레이드 이클립스: 9칸까지 퍼지는 칼 고리
            case "trickster_twin" -> new double[] {7.0, 2.8, 1.4, 0.35};
            case "trickster_waltz" -> new double[] {7.5, 2.8, 1.2, 0.6};
            case "trickster_ult" -> new double[] {10.0, 3.8, 1.6, 0.35};
            case "arcmage_ult" -> new double[] {12.0, 3.6, 5.0, 0.4};
            case "arcmage_orbit" -> new double[] {7.0, 2.8, 1.6, 0.6};
            // 2026-11-13 3D 빙하 도끼 (길이 약 11칸 — 하늘에서 돌 때 자루 끝이 13칸 가까이) · 3D 빙하: 멀리 · 위를 봄
            case "frostraider_ult" -> new double[] {13.5, 3.6, 4.6, 0.4};
            case "frostraider_jotunn" -> new double[] {8.5, 3.0, 2.4, 0.5};
            case "frostraider_shatter" -> new double[] {8.0, 3.0, 1.6, 0.6};
            case "frostraider_leap" -> new double[] {8.5, 3.0, 1.4, 0.6};
            case "warrior_whirl" -> new double[] {7.5, 3.0, 1.2, 0.8};
            case "frostraider_throw" -> new double[] {8.0, 3.0, 2.2, 0.6};
            case "executioner_ult" -> new double[] {12.0, 3.6, 4.4, 0.35};
            case "executioner_raven" -> new double[] {8.0, 3.0, 1.4, 0.4};
            case "executioner_chains" -> new double[] {8.5, 3.0, 1.6, 0.5};
            case "executioner_knell" -> new double[] {7.0, 2.8, 2.0, 0.6};
            case "soulreaper_scythe" -> new double[] {8.0, 3.0, 1.8, 0.6};
            // 2026-12-23 워록 리메이크: 피의 창세록 (머리 위 2.3칸에서 내려와 씌워지는 왕관 · 둘레 7칸 피 기둥) · 생귄 레인 (등 뒤 창 부채 · 과녁으로 휘어 날아감) · 블러드 윙
            // (등 뒤 날개 — 가까이) · 블러드 체인 (4칸 앞 둘레 6칸 사슬)
            case "warlock_ult" -> new double[] {9.0, 3.0, 2.4, 0.5};
            case "warlock_rain" -> new double[] {9.5, 3.2, 3.0, 0.5}; // 2026-12-23 3판: 머리 위 하늘의 마법진 줄 (발에서 4칸) 까지 보이게
            case "warlock_wings" -> new double[] {6.0, 2.4, 1.8, 0.6};
            case "warlock_chain" -> new double[] {9.0, 3.4, 1.4, 0.5};
            // 2026-11-28 그랜드 피날레의 하늘 가면 (앞 12칸 · 6칸 위) · 펑! (몸 둘레 폭죽 · 머리 위로 떠오르는 가면)
            case "pierrot_ult" -> new double[] {12.0, 3.4, 3.8, 0.4};
            case "pierrot_pop" -> new double[] {6.0, 2.4, 1.6, 0.6};
            // 2026-11-13 3D 검: 왕의 보물고 (몸 뒤 하늘의 금빛 문 아치 — 좌우 6.5칸 · 높이 7칸 · 과녁 위 8.8칸 대검) · 아스트랄 클레이모어 (6.9칸 거검 — 3칸 떠오름) ·
            // 월드 클리버 (머리 위 8.8칸 대검)
            case "elementalblade_ult" -> new double[] {13.5, 3.8, 4.4, 0.4};
            case "spellblade_ult" -> new double[] {11.5, 3.6, 4.0, 0.5};
            case "arcaneblade_ult" -> new double[] {12.5, 3.6, 4.6, 0.4};
            // 2026-11-13 3D 심장 · 망치 · 묘비: 머리 위 심장 (2칸) · 하늘의 거대한 심장 (4칸 남짓 — 겨눈 곳 위 6칸) · 떨어지는 망치 (6.7칸) · 묘비 고리
            case "tyrant_ult" -> new double[] {12.0, 3.6, 4.2, 0.4};
            case "necromancer_yard" -> new double[] {9.0, 3.4, 1.4, 0.6};
            // 2026-11-13 3D 왕의 손 · 심연의 아가리 · 금서
            case "tyrant_grip" -> new double[] {8.5, 3.2, 2.0, 0.6};
            case "darkknight_feast" -> new double[] {9.5, 3.4, 2.4, 0.5}; // 2026-12-26 헬 그립: 거대한 손 (높이 6칸 · 앞 4칸) · 뛰어올라 내려찍음
            case "mage_ult" -> new double[] {12.0, 3.6, 4.0, 0.4};
            case "elementalblade_surge" -> new double[] {8.5, 3.0, 1.4, 0.5};
            case "darkknight_ult" -> new double[] {13.0, 3.8, 4.6, 0.4}; // 2026-12-26 라스트 벨: 등 뒤 오른쪽의 거대한 망자 기사 (키 8칸 남짓) · 앞 처형대
            case "darkknight_lunge", "yggwarden_ram" -> new double[] {7.0, 2.6, 1.3, 0.7};
            // 2026-12-27 아크엔젤 디센트: 앞 13칸의 빛의 대천사 (키 약 10칸 — CI 52058953516 영상: 머리 · 고리가 화면 위로 잘림) — 멀리서 올려다봄 · 엘리시움 블룸: 둘레 12칸
            // 땅의 연꽃 · 앞 하늘의 꽃봉오리 — 위에서 넓게 · 디바인 서클 · 로즈 가든 (둘레 6칸 원) — 위에서
            case "saint_ult" -> new double[] {15.0, 4.2, 5.6, 0.35}; // 2026-12-27 대천사는 2차 세인트 (빛의 성녀)
            case "priest_ult" -> new double[] {12.0, 4.8, 2.4, 0.4}; // 엘리시움 블룸은 1차 사제 (꽃의 성녀)
            case "priest_hymn", "saint_wing" -> new double[] {10.0, 4.0, 1.8, 0.5};
            // 2026-11-28 이그드라실 워든: 세계수 뿌리 요새 (뿌리 키 6칸 남짓 · 둘레 7칸) · 가시덩굴 고리 (둘레 5칸) — 멀리 · 위를 봄
            case "yggwarden_ult" -> new double[] {13.0, 4.2, 4.6, 0.4};
            case "yggwarden_thorns" -> new double[] {9.5, 3.4, 1.8, 0.5};
            case "yggwarden_grasp" -> new double[] {8.0, 3.0, 1.6, 0.6};
            // 2026-11-12 드라군의 3D 용 (곁 · 오른쪽 뒤 · 하늘): 조금 멀리 · 드래곤폴은 하늘에 탄 모습과 땅이 다 보이게 올려다봄 (영상 1: 하늘에 있는 동안 화면 밖)
            case "dragoon_jump" -> new double[] {7.5, 2.4, 2.2, 0.9};
            case "dragoon_impale" -> new double[] {7.5, 2.6, 2.0, 1.0};
            case "dragoon_breath" -> new double[] {7.5, 2.4, 1.6, 1.0};
            case "dragoon_ult" -> new double[] {13.0, 4.0, 6.0, 0.5};
            // 2026-11-13 드라군 변신 (사람 대신 용 — 꼬리가 둘레 3칸을 휩쓺): 조금 멀리
            case "dragoon_tail" -> new double[] {7.5, 2.6, 1.4, 1.0};
            // 2026-11-28 자이언트 슬레이어: 하늘까지 닿는 도끼 (13 ~ 26칸 — 하늘로 치켜든 동안 화면에 들게 멀리 · 올려다봄) · 거대한 휩쓸기 (둘레 5 ~ 7칸) · 뛰어내려찍기
            case "giantslayer_ult" -> new double[] {15.0, 4.6, 7.0, 0.35};
            // 2026-11-14 나글파르 (입체 배 — 길이 10칸 남짓, 모드 없는 클라이언트에도): 멀리 · 위를 봄
            case "necromancer_ult" -> new double[] {12.0, 3.6, 3.0, 0.4};
            case "giantslayer_sweep" -> new double[] {9.5, 3.4, 1.8, 0.5};
            case "giantslayer_leap" -> new double[] {8.5, 3.2, 2.2, 0.5};
            case "giantslayer_heart" -> new double[] {8.5, 3.0, 2.6, 0.5};
            // 2026-11-13 3D 망령 사신 (키 3칸 남짓 — 몸 뒤 오른쪽) · 페일 하베스트의 거대한 사신 (2.4배): 멀리 · 위를 봄 (CI 43445225021 — 머리가 화면 위로 잘림)
            case "reaper_avatar" -> new double[] {8.5, 3.0, 2.0, 0.5};
            case "soulreaper_ult" -> new double[] {12.5, 3.6, 4.4, 0.4};
            // 2026-11-13 직업 도감 메모 손질: 미러 블레이드 · 문라이트 서클 등 뒤 커다란 날개 (1.7 배 — 날개 끝이 머리 위로) · 세이비어 러시 빛의 다리 (몸에서 과녁까지)
            case "swordsman_mirror", "swordsman_moon" -> new double[] {7.5, 2.8, 1.8, 0.8};
            case "guardian_rush" -> new double[] {8.0, 3.0, 1.4, 0.7};
            // 2027-01-02 정령술사: 정령이 크게 나옴 (새가 낚아챔 · 물뱀이 몸을 세움 · 사슴이 내달림 · 산만 한 곰)
            case "spiritist_fox" -> new double[] {7.0, 2.4, 1.2, 0.9};
            case "spiritist_wing" -> new double[] {9.0, 3.0, 2.2, 0.7};
            case "spiritist_tide" -> new double[] {10.5, 3.6, 2.6, 0.5};
            case "spiritist_horn" -> new double[] {9.0, 3.2, 1.6, 0.6};
            case "spiritist_ult" -> new double[] {14.0, 4.4, 4.2, 0.4};
            case "elementalist_ninetail" -> new double[] {8.0, 2.8, 1.9, 0.8};
            case "elementalist_coil" -> new double[] {8.0, 2.8, 1.4, 0.7};
            case "elementalist_storm" -> new double[] {11.5, 3.2, 3.2, 0.5};
            case "elementalist_stampede" -> new double[] {9.0, 3.2, 1.7, 0.7};
            case "elementalist_ult" -> new double[] {8.5, 3.2, 3.0, 1.6, 158};
            case "spiritbrawler_knuckle" -> new double[] {6.5, 2.2, 1.3, 0.9};
            case "spiritbrawler_tackle" -> new double[] {8.0, 2.8, 1.3, 0.7};
            case "spiritbrawler_crusher" -> new double[] {9.5, 3.4, 2.4, 0.6};
            case "spiritbrawler_barrage" -> new double[] {6.5, 2.2, 1.3, 0.9};
            case "spiritbrawler_ult" -> new double[] {10.0, 2.6, 2.8, 0.5};
            default -> new double[] {6.0, 2.1, 1.0, 1.0};
        };
    }

    /**
     * 직업 스킬 하나 (모드 영상 RpgJobGallery.filmSkills 와 같은 차림): 집으로 · 직업 다시 (앞 칸의 태세 · 자원 지움) · 직업 무기 (40렙 영웅 — 1번 칸) · 과녁 여섯
     * (드라우그 — 룬 영상과 같음, 쓰러지지 않게) → 30틱 뒤 영상 시작 · 게이지 차림 (RpgJobGallery.prepare 중 서버에서 되는 것 — 아군 · 무덤 연출은 빼고) →
     * 3틱 뒤 JobSkills.press (모드 · 바닐라 클라이언트와 같은 길) · 다시 쓰기 · 태세면 끝에 평타
     */
    private static void jobFilm(ServerPlayer p, int step, String entry, int frames, int y) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        String[] a = entry.split(":");
        mmorpg.core.Jobs.Job j = a.length < 3 ? null : mmorpg.core.Jobs.job(a[1]);
        boolean pop = a.length >= 3 && a[2].equals("pop"); // 2026-11-28 피에로 펑! (스킬이 아니라 맞는 순간 — 과녁이 한 번 때림)
        int slot = a.length < 3 ? -1 : pop ? 0 : Integer.parseInt(a[2]);
        mmorpg.core.Jobs.Skill k = j == null ? null : j.skill(slot);
        if (k == null) {
            check("film job " + entry, false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        run(server, "tick rate 20");
        // 2026-11-15 앞 영상의 남은 연출 · 태세를 죽은 것처럼 끝냄 (룬 영상과 같은 RuneKit.filmReset — 미러 블레이드 태세의 날개가 다음 블레이드 아포칼립스 영상에 남았음, CI 43693784623)
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        clearStrays(server);
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 10");
        String type = j.weapons().isEmpty() ? "sword" : j.weapons().get(0);
        run(server, "item replace entity " + NAME + " hotbar.8 with rpg:" + type + "_l40_hero");
        p.getInventory().setSelectedSlot(8);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8)); // 2026-12-23 장비 칸: 무기 = 9번 칸
        mmorpg.fabric.job.JobSystem.setJob(p, j.id());
        // 2026-12-23 기억의 조각 (2026-12-21 — 칸 i 는 기억 i + 1 까지): 영상 사람은 기억 다섯 (CI 51342987120 — 워록 영상의 2 ~ 5번 칸이 "기억" 잠김으로 안 나갔음)
        mmorpg.fabric.quest.Memories.set(p, 5);
        mmorpg.fabric.job.JobSkills.resetCooldowns(p);
        mmorpg.fabric.rune.RuneCast.resetCooldowns(p);
        mmorpg.fabric.RpgHealth.healFull(p);
        List<net.minecraft.world.entity.LivingEntity> foes = new ArrayList<>();
        for (double[] t : JOB_TARGETS) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(t[0], y, t[1]), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG); // 2026-11-14 과녁은 공격하지 않음 (영상에 붉은 예고 고리 · 서리 불티가 끼었음)
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(200_000);
                m.setHealth(m.getMaxHealth());
                foes.add(m);
            }
            SPAWNED.add(e);
        }
        String id = pop ? j.id() + "_pop" : k.id();
        // 2026-11-15 시범 (팬텀 버스트 — 사용자 "너가 추천한거 다 넣어서 시범으로"): 해 질 녘 (빛 효과가 어두운 땅 · 노을 하늘에 또렷), 다른 영상은 한낮.
        // 2판: 찍기 30틱 전에 (1판은 찍기 시작과 같은 틱이라 첫 세 장이 한낮이었음)
        run(server, id.equals("archer_burst") ? "time set 12850" : "time set noon");
        boolean f5 = a.length > 3 && a[3].equals("f5");
        boolean fp = f5 || a.length > 3 && a[3].equals("fp");
        String name = (f5 ? "vanilla_jobf5_" : fp ? "vanilla_jobfp_" : "vanilla_job_") + id;
        int[] time = pop ? new int[] {POP_FRAMES - 11, 0, 3} : jobTime(j.id(), slot);
        if (fp) {
            // 1인칭: 쓴 사람의 눈 (사진기 카메라 끔 — 눈앞 그림도 보임). 2026-11-14 내 뼈 몸 보기는 끔 (기본값)
            if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            say(p, "cam off");
            say(p, f5 ? "cam back" : "cam first");
        } else {
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
            double[] cam = jobView(id);
            // 모드 직업 영상 (RpgFilm) 과 같은 카메라: 보는 쪽에서 왼쪽 뒤 125° · 몸 앞 2.5칸을 봄
            double side = cam.length > 4 ? cam[4] : 125; // 2027-01-02 다섯째 = 보는 쪽에서 왼쪽 뒤 각도 (프라이멀 키메라 — 등 뒤에서)
            say(p, String.format(java.util.Locale.ROOT, "cam film %.0f %.2f %.2f %.2f 2.5 %.2f", side, cam[0], cam[1], cam[2], cam[3]));
            mmorpg.fabric.vfx.PBridge.filmCam(p, (int) side, cam[0], cam[1], cam[2], 2.5, cam[3]);
        }
        Tasks.later(30, () -> {
            run(server, "tick rate " + JOB_FILM_RATE);
            jobPrepare(p, j, id, foes, y);
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> {
                if (id.equals("assassin_shade")) run(server, "tp " + NAME + " ~ ~ ~ ~180 ~"); // 과녁을 등지고 씀 (모드 영상 TURN_AFTER)
                jobBeforeCast(p, id, foes);
                // 2026-11-14 파티클 다리 셈 (이 영상이 보낸 파티클 ID · 글자 표시 · 가루 · 버림 · 카드 · 가장 많이 떠 있던 수 · 칠한 그림판) — 2026-11-17 룬 영상과 같은
                // censusWatch (남은 예전 그림의 빛 · 맥락 jobmiss 줄도)
                censusWatch(name, frames);
                if (pop) {
                    // 펑!: 앞 과녁 몬스터가 때림 (영상 과녁은 스스로 공격하지 않음) → 쇼타임이 그 공격을 막고 터져 사라짐 → 30틱 뒤 짠
                    mmorpg.fabric.job.JobTraits10.popReset(p);
                    p.setInvulnerableTime(0);
                    boolean inv = p.getAbilities().invulnerable; // 영상 플레이어는 무적 능력 — Player.hurtServer 가 거기서 끝나 펑! (LivingEntity.hurtServer 앞) 까지 가지 않음
                    p.getAbilities().invulnerable = false;
                    boolean hurt = !foes.isEmpty() && p.hurtServer(level, p.damageSources().mobAttack(foes.get(0)), 6F);
                    p.getAbilities().invulnerable = inv;
                    check("film pop " + name, !hurt && mmorpg.fabric.job.JobTraits10.popped(p));
                    return; // 다음 영상은 바깥 (frames + 24 틱 뒤)
                }
                boolean ok = mmorpg.fabric.job.JobSkills.press(p, slot);
                check("film cast " + name, ok);
                log("film " + name + " vfx " + mmorpg.fabric.vfx.Vfx.active() + " fx · props " + mmorpg.fabric.vfx.Vfx.propsMade + " · sprites "
                        + mmorpg.fabric.vfx.Vfx.spritesMade);
                for (int again : JOB_AGAIN.getOrDefault(id, new int[0])) {
                    Tasks.later(again, () -> log("film " + name + " again " + mmorpg.fabric.job.JobSkills.press(p, slot)));
                }
                if (time[1] > 0) Tasks.later(time[0], () -> jobBasic(p, j, foes));
            });
            Tasks.later(frames + 24, () -> film(p, step + 1));
        });
    }

    /**
     * 2026-11-14 뼈 몸 모션 영상의 두 바퀴 (민첩 = 공속): 바퀴마다 {민첩, 평타 사이 틱} — 첫 바퀴는 무기의 요구 민첩 (공속이 가장 느린 쪽), 둘째는 민첩 150
     * (공속 ×2 — 평타 사이 반)
     */
    static int[][] motionPlan(String type) {
        mmorpg.core.Weapon w = mmorpg.core.Weapons.weaponFrom(type, 40, motionGrade(type));
        int req = w == null ? 0 : (int) Math.ceil(mmorpg.core.AttackSpeed.reqOf(w));
        int[] dex = {req, 150};
        int[][] out = new int[2][];
        for (int r = 0; r < 2; r++) out[r] = new int[] {dex[r], mmorpg.core.Motions.attackInterval(mmorpg.core.AttackSpeed.speedOf(dex[r]))};
        return out;
    }

    /** 모션 영상의 무기 등급: 40렙 영웅 — 없으면 초월 (마검은 초월만) · 희귀 */
    static String motionGrade(String type) {
        for (String g : new String[] {"hero", "transcend", "rare"}) if (mmorpg.core.Weapons.weaponFrom(type, 40, g) != null) return g;
        return "hero";
    }

    /** 모션 영상의 평타 수 (한 바퀴 — 연타 단계가 하나 · 둘이면 셋까지 되풀이) */
    static int motionPer(String type) {
        return Math.max(3, mmorpg.core.Motions.combo(type).size());
    }

    /** 모션 영상의 장 수 (두 바퀴 · 바퀴 사이 20틱 쉼 + 뼈 몸이 남아 있는 모습) */
    static int motionFrames(String type) {
        int t = 3;
        for (int[] r : motionPlan(type)) t += motionPer(type) * r[1] + 20;
        return t + 12;
    }

    /**
     * 2026-11-13 뼈 몸 모션 영상 (VFILM motion:&lt;무기 종류&gt; — films/vanilla_motion_&lt;종류&gt;): 그 무기 (40렙 영웅) 를 들고 과녁 앞에서 평타 연타
     * (칼은 가로 · 반대 가로, 단계가 하나 · 둘이면 셋까지 되풀이) 두 바퀴 (사이 20틱 쉼). 2026-11-14 공속: 첫 바퀴는 요구 민첩 · 둘째는 민첩 150 — 평타 사이
     * (Motions.attackInterval(공속)) 마다 ({@link #motionPlan}). 내 모션 보기를 켠 3인칭 화면 (직업 영상과 같은 카메라).
     * 첫 평타 뒤: 뼈 몸이 떴는지 (check) · 클라이언트의 둘레 엔티티 (뼈가 사람에게 탔는지 — ents)
     */
    private static void motionFilm(ServerPlayer p, int step, String spec, int frames, int y) {
        final boolean fp = spec.endsWith(":fp"); // 2026-11-14 1인칭 (motionfp:)
        final String type = fp ? spec.substring(0, spec.length() - 3) : spec;
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 10");
        run(server, "item replace entity " + NAME + " hotbar.8 with rpg:" + type + "_l40_" + motionGrade(type));
        p.getInventory().setSelectedSlot(8);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8)); // 2026-12-23 장비 칸: 무기 = 9번 칸
        mmorpg.fabric.RpgHealth.healFull(p);
        List<net.minecraft.world.entity.LivingEntity> foes = new ArrayList<>();
        for (double[] t : JOB_TARGETS) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(t[0], y, t[1]), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG); // 2026-11-14 과녁은 공격하지 않음 (영상에 붉은 예고 고리 · 서리 불티가 끼었음)
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(200_000);
                m.setHealth(m.getMaxHealth());
                foes.add(m);
            }
            SPAWNED.add(e);
        }
        String name = (fp ? "vanilla_motionfp_" : "vanilla_motion_") + type;
        int per = motionPer(type);
        int[][] plan = motionPlan(type);
        mmorpg.fabric.RpgPlayers.setStat(p, "dex", plan[0][0]);
        if (fp) {
            // 1인칭: 쓴 사람의 눈 (사진기 카메라 끔 — 1인칭 판 · 눈앞 그림). 2026-11-14 내 뼈 몸 보기는 끔 (기본값 — 켜 두면 1인칭 눈앞을 뼈 몸의 팔 · 칼이 가림)
            if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
            mmorpg.fabric.vfx.PBridge.filmCamOff(p);
            say(p, "cam off");
            say(p, "cam first");
        } else {
            mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
            if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
            say(p, "cam film 125 6.00 2.10 1.00 2.5 1.00");
            mmorpg.fabric.vfx.PBridge.filmCam(p, 125, 6.0, 2.1, 1.0, 2.5, 1.0);
        }
        Tasks.later(30, () -> {
            // 2026-11-26 평타 3인칭 영상도 JOB_FILM_RATE (2): 5 에서는 CI 렌더러가 따라오지 못해 같은 장이 2 ~ 5장씩 겹쳐 (CI 45608241332 도끼 · 창 — 장 사이 차이 0)
            // 몸 동작이 멈췄다 뛰어 보였음
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film " + name + " " + frames);
            int at = 3;
            for (int[] round : plan) {
                int dex = round[0];
                Tasks.later(Math.max(0, at - 2), () -> mmorpg.fabric.RpgPlayers.setStat(p, "dex", dex));
                for (int k = 0; k < per; k++) {
                    Tasks.later(at + k * round[1], () -> {
                        if (p.isRemoved()) return;
                        var e = nearest(p.position(), foes);
                        if (e != null) p.attack(e);
                    });
                }
                at += per * round[1] + 20;
            }
            Tasks.later(frames, () -> mmorpg.fabric.RpgPlayers.setStat(p, "dex", 150));
            Tasks.later(9, () -> {
                if (!fp) check("rig shown " + type + " (" + VanillaRig.lastMotion + ")", VanillaRig.active(p));
                say(p, "ents");
            });
            Tasks.later(frames + 24, () -> film(p, step + 1));
        });
    }

    /** 공용 스킬 영상의 장 수 (이동기 · 작은 공격 — 쓰고 남은 연출까지 3초 남짓) */
    static final int COMMON_FRAMES = 64;

    /** 공용 스킬 영상의 카메라 (보는 쪽에서 뒤 125° · 거리 · 높이 · 보는 높이 · 앞을 보는 몫 — jobView 와 같은 뜻): 뛰어오르는 것 · 넓은 것은 멀리 */
    static double[] commonView(String id) {
        return switch (id) {
            case "blaze_leap", "rock_launch", "hailstone" -> new double[] {9.0, 3.4, 2.4, 0.6};
            case "spark_blink", "ice_slide", "crystal_shift", "flicker_shot", "volt_dagger", "steel_charge", "boulder_roll" -> new double[] {8.0, 3.0, 1.4, 0.7};
            case "ember_nova", "cryo_pulse", "aftershock" -> new double[] {7.5, 3.0, 1.4, 0.7};
            default -> new double[] {6.5, 2.4, 1.1, 0.9};
        };
    }

    /**
     * 2026-11-18 축복의 길 공용 스킬 하나 (common:&lt;id&gt; — films/vanilla_common_&lt;id&gt;): 집으로 · 40렙 영웅 칼 · 과녁 여섯 (드라우그 — 직업 영상과 같음,
     * 쓰러지지 않게) → 30틱 뒤 영상 시작 · 3틱 뒤 CommonSkills.cast (열림 · 재사용 대기를 보지 않음 — 그림 · 움직임 · 원소 · 숫자를 봄)
     */
    private static void commonFilm(ServerPlayer p, int step, String id, int frames, int y) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        mmorpg.core.StatTree.Skill k = mmorpg.core.StatTree.skill(id);
        if (k == null || !mmorpg.fabric.job.CommonSkills.implemented().contains(id)) {
            check("film common " + id, false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        clearStrays(server);
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 10");
        run(server, "item replace entity " + NAME + " hotbar.8 with rpg:sword_l40_hero");
        p.getInventory().setSelectedSlot(8);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8)); // 2026-12-23 장비 칸: 무기 = 9번 칸
        mmorpg.fabric.job.CommonSkills.resetCooldown(p);
        mmorpg.fabric.RpgHealth.healFull(p);
        p.removeAllEffects();
        // 2026-11-25 앞으로 움직이는 이동기는 과녁 무리를 그 거리만큼 뒤로 (끝에서 가운데 과녁과 1.2칸 — 밀침은 그대로 닿음): 예전 자리에서는 무리 속으로 들어가
        // 따라가는 카메라와 몸 사이를 과녁이 가렸음 (CI 45586370783 스틸 차지 · 스파크 블링크 · 아이스 슬라이드 · 보울더 롤)
        double moveLen = switch (id) {
            case "blaze_leap" -> 7.0;
            case "spark_blink" -> 6.0;
            case "ice_slide" -> 8.0;
            case "steel_charge", "boulder_roll" -> 5.0;
            default -> 0.0;
        };
        double push = Math.max(0.0, moveLen - 1.5);
        for (double[] t : JOB_TARGETS) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(t[0], y, t[1] + push), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(200_000);
                m.setHealth(m.getMaxHealth());
            }
            SPAWNED.add(e);
        }
        run(server, "time set noon");
        String name = "vanilla_common_" + id;
        mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
        if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
        double[] cam = commonView(id);
        say(p, String.format(java.util.Locale.ROOT, "cam film 125 %.2f %.2f %.2f 2.5 %.2f", cam[0], cam[1], cam[2], cam[3]));
        mmorpg.fabric.vfx.PBridge.filmCam(p, 125, cam[0], cam[1], cam[2], 2.5, cam[3]);
        Tasks.later(30, () -> {
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> {
                censusWatch(name, frames);
                boolean ok = mmorpg.fabric.job.CommonSkills.cast(p, id, true);
                check("film cast " + name, ok);
                Tasks.later(14, () -> log("film " + name + " " + k.kind() + " dealt " + String.format(java.util.Locale.ROOT, "%.1f", mmorpg.fabric.job.CommonSkills.lastDealt(p))
                        + " moved " + String.format(java.util.Locale.ROOT, "%.1f", Math.hypot(p.getX() - 0.5, p.getZ() - 0.5))));
            });
            Tasks.later(frames + 24, () -> film(p, step + 1));
        });
    }

    /**
     * 2026-12-03 파티 창 사진 (party:hud — shots/vanilla_party_3 · _3msg · _2 · _1): 1인칭 · HUD 켬. 파티원 셋 (파티장 82% + 보호막 · 46% · 쓰러짐 —
     * 머리는 프로브 자신 · 다른 UUID 둘 (기본 스킨)) 을 VanillaPartyHud.testFrames 로 → 셰이더가 왼쪽 가장자리 가운데로 옮겼는지. 알림 글자가 있어도
     * (액션바 가운데 맞춤이 바뀌어도) 같은 자리인지 · 둘 · 하나일 때 세로 가운데
     */
    private static void partyShots(ServerPlayer p, int step, int y) {
        MinecraftServer server = p.level().getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        clearStrays(server);
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 5");
        run(server, "time set noon");
        say(p, "cam off");
        say(p, "cam first");
        java.util.UUID a = p.getUUID();
        java.util.UUID b = java.util.UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        java.util.UUID c = java.util.UUID.fromString("853c80ef-3c37-49fd-aa49-938b674adae6");
        List<VanillaPartyHud.Frame> three = List.of(new VanillaPartyHud.Frame(a, "Probe", true, false, false, 54, 10, 82, 45, false),
                new VanillaPartyHud.Frame(b, "Healer_Kim", false, false, false, 30, 0, 46, 44, false),
                new VanillaPartyHud.Frame(c, "Tanker99", false, true, false, 0, 0, 0, 46, false));
        // 2026-12-03 파티 채팅 (사진 vanilla_party_chat): 줄 셋 (파티장 · 파티원 · 긴 줄) + 말한 파티원의 말풍선
        List<VanillaPartyHud.Frame> talk = List.of(new VanillaPartyHud.Frame(a, "Probe", true, false, false, 54, 10, 82, 45, false),
                new VanillaPartyHud.Frame(b, "Healer_Kim", false, false, false, 30, 0, 46, 44, true),
                new VanillaPartyHud.Frame(c, "Tanker99", false, true, false, 0, 0, 0, 46, false));
        VanillaPartyHud.testFrames = sp -> three;
        Tasks.later(40, () -> say(p, "shot vanilla_party_3"));
        Tasks.later(60, () -> mmorpg.fabric.Notify.notify(p, "§e파티 창 시험 §f— 알림 글자가 있어도 같은 자리", 80));
        Tasks.later(75, () -> say(p, "shot vanilla_party_3msg"));
        Tasks.later(95, () -> VanillaPartyHud.testFrames = sp -> three.subList(0, 2));
        Tasks.later(115, () -> say(p, "shot vanilla_party_2"));
        Tasks.later(135, () -> VanillaPartyHud.testFrames = sp -> three.subList(1, 2));
        Tasks.later(155, () -> say(p, "shot vanilla_party_1"));
        Tasks.later(165, () -> {
            say(p, "cam first"); // 채팅 지움 (사진기 신호 줄)
            VanillaPartyHud.testFrames = sp -> talk;
        });
        Tasks.later(172, () -> {
            mmorpg.fabric.party.PartyChat.testLine(p, a, "Probe", true, "보스 들어갑니다 — 왼쪽으로 모여 주세요");
            mmorpg.fabric.party.PartyChat.testLine(p, b, "Healer_Kim", false, "넵! 보호막 먼저 걸게요");
            mmorpg.fabric.party.PartyChat.testLine(p, c, "Tanker99", false, "ㅠㅠ 부활 대기 중... 30초만 버텨 주세요");
        });
        Tasks.later(190, () -> say(p, "shot vanilla_party_chat"));
        Tasks.later(205, () -> {
            VanillaPartyHud.testFrames = null;
            check("party shots", true);
            film(p, step + 1);
        });
    }

    /** 원소 표시 · 반응 영상 (elem:react) 의 장 수 */
    static final int ELEM_FRAMES = 100;

    /** 원소신 NPC 영상 (gods) 의 장 수 — 북 고리 · 떠오르는 돌이 도는 것을 봄 */
    static final int GODS_FRAMES = 80;

    /** 사진 하나: 이름 · 서는 자리 (x, z) · 보는 쪽 (도) · 카메라 높이 · 보는 높이 · 보는 거리 */
    private record GodShot(String name, double x, double z, float yaw, double h, double lookY, double ahead) {}

    /**
     * 2026-11-28 원소신 NPC 다섯 (사용자 "그냥 이런 느낌에 npc 넣기만 할래" — GodNpcs): z 6.5 에 한 줄로 세움 (−5.5 · −2.5 · 0.5 · 3.5 · 6.5, 북쪽을 봄) →
     * 프로브는 투명 · 카메라는 프로브 눈 자리 (cam film 180 0.01 …): 한 줄 앞 · 신마다 앞 · 뒤 3/4 · 얼굴 · 한 줄 뒤 · 한 줄 앞 영상 (북 고리 · 돌이 돎).
     * 확인: 프로필 스킨 패치 (texture · model · cape) · 머리 · 손 · 둘레 소품 수
     */
    private static void godsFilm(ServerPlayer p, int step, int frames, int y) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        clearStrays(server);
        run(server, "time set noon");
        p.getInventory().clearContent();
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 20 * 600, 0, false, false));
        String[] ids = {"laeta", "nivaria", "marea", "fortia", "gravis"};
        List<net.minecraft.world.entity.decoration.Mannequin> gods = new ArrayList<>();
        for (int k = 0; k < ids.length; k++) {
            mmorpg.fabric.npc.GodNpcs.God g = mmorpg.fabric.npc.GodNpcs.get(ids[k]);
            if (g == null) {
                check("gods def " + ids[k], false);
                continue;
            }
            Vec3 at = new Vec3(-5.5 + k * 3.0, y, 6.5);
            net.minecraft.world.entity.decoration.Mannequin m = mmorpg.fabric.npc.NpcData.spawnAt(level, at, at.add(0, 1.6, -5));
            mmorpg.fabric.npc.GodNpcs.dress(m, g);
            mmorpg.fabric.npc.GodNpcs.attachNow(m);
            SPAWNED.add(m);
            gods.add(m);
            var patch = m.getProfile().skinPatch();
            boolean skin = patch.body().isPresent() && patch.body().get().id().equals(g.skin());
            boolean model = patch.model().isPresent() && patch.model().get() == (g.slim() ? net.minecraft.world.entity.player.PlayerModelType.SLIM
                    : net.minecraft.world.entity.player.PlayerModelType.WIDE);
            boolean cape = g.cape() == null ? patch.cape().isEmpty() : patch.cape().isPresent() && patch.cape().get().id().equals(g.cape());
            check("gods profile patch " + ids[k] + " skin " + skin + " model " + model + " cape " + cape, skin && model && cape);
            boolean head = g.head().equals(m.getItemBySlot(EquipmentSlot.HEAD).get(net.minecraft.core.component.DataComponents.ITEM_MODEL));
            check("gods head item " + ids[k], head);
            check("gods props " + ids[k] + " " + mmorpg.fabric.npc.GodNpcs.propCount(m) + "/" + g.props().size(),
                    mmorpg.fabric.npc.GodNpcs.propCount(m) == g.props().size());
        }
        List<GodShot> shots = new ArrayList<>();
        shots.add(new GodShot("gods_00_row", 0.5, -4.0, 0F, 1.9, 1.3, 10.5));
        for (int k = 0; k < ids.length; k++) {
            double gx = -5.5 + k * 3.0;
            shots.add(new GodShot("gods_" + (1 + k) + "a_" + ids[k] + "_front", gx, 3.35, 0F, 1.2, 1.15, 3.15));
            shots.add(new GodShot("gods_" + (1 + k) + "b_" + ids[k] + "_back", gx + 2.3, 6.5 + 2.3, 135F, 1.3, 1.15, 3.25));
            shots.add(new GodShot("gods_" + (1 + k) + "c_" + ids[k] + "_face", gx, 5.25, 0F, 1.75, 1.75, 1.25));
        }
        shots.add(new GodShot("gods_06_row_back", 0.5, 17.0, 180F, 1.9, 1.3, 10.5));
        mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
        Tasks.later(50, () -> godShot(p, shots, 0, y, () -> {
            // 한 줄 앞 영상 (돌고 오르내리는 소품) → 한밤 사진 → 다음
            GodShot row = shots.get(0);
            run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %d %.2f %.1f 0", NAME, row.x(), y, row.z(), row.yaw()));
            Tasks.later(6, () -> {
                say(p, String.format(java.util.Locale.ROOT, "cam film 180 0.01 %.2f %.2f %.2f 0", row.h(), row.lookY(), row.ahead()));
                Tasks.later(10, () -> {
                    say(p, "film vanilla_gods_row " + frames);
                    Tasks.later(frames + 20, () -> {
                        p.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                        film(p, step + 1);
                    });
                });
            });
        }));
    }

    private static void godShot(ServerPlayer p, List<GodShot> shots, int i, int y, Runnable done) {
        if (p.isRemoved() || p.hasDisconnected()) return;
        if (i >= shots.size()) {
            done.run();
            return;
        }
        GodShot s = shots.get(i);
        MinecraftServer server = p.level().getServer();
        run(server, String.format(java.util.Locale.ROOT, "tp %s %.2f %d %.2f %.1f 0", NAME, s.x(), y, s.z(), s.yaw()));
        Tasks.later(6, () -> {
            say(p, String.format(java.util.Locale.ROOT, "cam film 180 0.01 %.2f %.2f %.2f 0", s.h(), s.lookY(), s.ahead()));
            Tasks.later(12, () -> {
                say(p, "shot " + s.name());
                Tasks.later(10, () -> godShot(p, shots, i + 1, y, done));
            });
        });
    }

    /**
     * 2026-11-25 원소 표시 · 반응 영상 (elem:react — films/vanilla_elem_react, 사용자 "속성 두개 뭍이면 해당 속성 반응이 터지는 이펙트가 나오고 속성이 사라지게 해줘
     * 서로 반응 안하면 마지막에 뭍인거만 남게"): 드라우그 다섯 (줄) 에 불 · 물 · 전기 · 얼음 · 바위 → 16 둘째 원소로 반응 다섯 (증발 · 감전 · 초전도 · 쇄빙 · 용암 —
     * 머리 위 그림이 바로 사라짐) → 34 첫째에 불 · 셋째에 전기 → 44 첫째에 물 (반응 대기 중 — 반응 없이 마지막에 묻은 물만 남음) → 50 첫째 · 셋째를 밀어 냄 (그림이
     * 몸을 따라감 — 예전에는 맞은 몹의 속도로 날아갔음) → 64 대기 끝: 첫째에 불 (증발) · 셋째에 얼음 (초전도) — 그림이 사라짐. 원소는 ElementSystem.apply 로 바로 묻힘
     */
    private static void elemFilm(ServerPlayer p, int step, String id, int frames, int y) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        mmorpg.fabric.rune.RuneKit.filmReset(p);
        clearStrays(server);
        mmorpg.fabric.job.ElementSystem.testClear();
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 10");
        run(server, "item replace entity " + NAME + " hotbar.8 with rpg:sword_l40_hero");
        p.getInventory().setSelectedSlot(8);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8)); // 2026-12-23 장비 칸: 무기 = 9번 칸
        mmorpg.fabric.RpgHealth.healFull(p);
        p.removeAllEffects();
        List<net.minecraft.world.entity.Mob> t = new ArrayList<>();
        for (int k = 0; k < 5; k++) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(-3.5 + k * 2.0, y, 6.5), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(200_000);
                m.setHealth(m.getMaxHealth());
                t.add(m);
            }
            SPAWNED.add(e);
        }
        run(server, "time set noon");
        String name = "vanilla_elem_" + id;
        if (t.size() < 5) {
            check("film elem targets " + name, false);
            Tasks.later(2, () -> film(p, step + 1));
            return;
        }
        mmorpg.fabric.vfx.PBridge.thirdPerson(p, true);
        if (!VanillaRig.selfView(p)) VanillaRig.selfView(p, true);
        say(p, "cam film 125 9.50 3.40 1.80 2.5 0.80");
        mmorpg.fabric.vfx.PBridge.filmCam(p, 125, 9.5, 3.4, 1.8, 2.5, 0.8);
        double power = mmorpg.fabric.rune.RuneCast.power(p, "str");
        String[] first = {"fire", "water", "thunder", "ice", "rock"};
        String[] second = {"water", "thunder", "ice", "rock", "fire"};
        String[] react = {"vaporize", "shock", "superconduct", "shatter", "lava"};
        Tasks.later(30, () -> {
            run(server, "tick rate " + JOB_FILM_RATE);
            say(p, "film " + name + " " + frames);
            Tasks.later(3, () -> {
                censusWatch(name, frames);
                for (int k = 0; k < 5; k++) mmorpg.fabric.job.ElementSystem.apply(p, t.get(k), first[k], power, false, false);
                boolean ok = true;
                for (int k = 0; k < 5; k++) ok &= first[k].equals(mmorpg.fabric.job.ElementSystem.iconOf(t.get(k)));
                check("elem icons over five " + name, ok);
            });
            Tasks.later(3 + 16, () -> {
                boolean ok = true;
                StringBuilder got = new StringBuilder();
                for (int k = 0; k < 5; k++) {
                    mmorpg.core.Elements.Reaction r = mmorpg.fabric.job.ElementSystem.apply(p, t.get(k), second[k], power, false, false);
                    got.append(' ').append(r == null ? "-" : r.id());
                    ok &= r != null && r.id().equals(react[k]) && mmorpg.fabric.job.ElementSystem.iconOf(t.get(k)) == null
                            && mmorpg.fabric.job.ElementSystem.auraOf(t.get(k)) == null;
                }
                log("elem reactions" + got);
                check("elem reactions clear both elements and the icon " + name, ok);
            });
            Tasks.later(3 + 34, () -> {
                mmorpg.fabric.job.ElementSystem.apply(p, t.get(0), "fire", power, false, false);
                mmorpg.fabric.job.ElementSystem.apply(p, t.get(2), "thunder", power, false, false);
            });
            Tasks.later(3 + 44, () -> {
                var r = mmorpg.fabric.job.ElementSystem.apply(p, t.get(0), "water", power, false, false);
                check("elem waiting: no reaction, the last element (water) stays " + name, r == null && "water".equals(mmorpg.fabric.job.ElementSystem.auraOf(t.get(0)))
                        && "water".equals(mmorpg.fabric.job.ElementSystem.iconOf(t.get(0))));
            });
            Tasks.later(3 + 50, () -> {
                // 밀어 냄 (맞은 몹이 밀려나는 것처럼 — 잠깐 AI 를 켜고 느리게 해 걸어오지 않게)
                for (int k : new int[] {0, 2}) {
                    net.minecraft.world.entity.Mob m = t.get(k);
                    m.setNoAi(false);
                    m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 30, 10, false, false));
                    mmorpg.fabric.rune.RuneKit.knock(m, new Vec3(0, 0, 1), 1.1, 0.45);
                }
            });
            Tasks.later(3 + 62, () -> {
                for (int k : new int[] {0, 2}) t.get(k).setNoAi(true);
                boolean follow = "water".equals(mmorpg.fabric.job.ElementSystem.iconOf(t.get(0))) && "thunder".equals(mmorpg.fabric.job.ElementSystem.iconOf(t.get(2)));
                log(String.format(java.util.Locale.ROOT, "elem pushed %.1f %.1f", t.get(0).getZ() - 6.5, t.get(2).getZ() - 6.5));
                check("elem icons stay on pushed targets " + name, follow);
            });
            Tasks.later(3 + 64, () -> {
                var r0 = mmorpg.fabric.job.ElementSystem.apply(p, t.get(0), "fire", power, false, false);
                var r2 = mmorpg.fabric.job.ElementSystem.apply(p, t.get(2), "ice", power, false, false);
                check("elem after the wait: vaporize · superconduct, icons gone " + name, r0 != null && r0.id().equals("vaporize") && r2 != null
                        && r2.id().equals("superconduct") && mmorpg.fabric.job.ElementSystem.iconOf(t.get(0)) == null
                        && mmorpg.fabric.job.ElementSystem.iconOf(t.get(2)) == null);
            });
            Tasks.later(frames + 24, () -> film(p, step + 1));
        });
    }

    /** 1인칭 영상의 스킬 하나 사이 (대표 동작 8 ~ 14틱 · 이름 지움 · 쉼) */
    private static final int FP_SKILL_GAP = 26;
    /** 1인칭 영상: 활 · 완드 평타 사이 (원거리 재사용 대기보다 넉넉히) */
    private static final int FP_RANGED_GAP = 36;
    /** 1인칭 영상을 찍을 무기 종류 (fp:all) */
    static final List<String> FP_TYPES = List.of("sword", "greatsword", "scythe", "dagger", "axe", "hammer", "lance", "scepter", "tome", "shield", "bow", "wand");

    private static boolean fpRanged(String type) {
        return type.equals("bow") || type.equals("wand");
    }

    private static int fpInterval(String type) {
        return fpRanged(type) ? FP_RANGED_GAP : motionPlan(type)[0][1];
    }

    /** 그 종류에 구운 대표 동작 수 (바탕 · 연타 동작 빼고 — fp_map.json baked) */
    private static int fpSkills(String type) {
        int n = 0;
        for (String m : VanillaFirstPerson.bakedFor(type)) if (!m.equals(VanillaFirstPerson.baseOf(type)) && !mmorpg.core.Motions.combo(type).contains(m)) n++;
        return Math.max(1, n);
    }

    /**
     * 1인칭 영상의 장 수 (평타 넷 · 쉼 · 대표 동작마다 스킬 하나 · Q 둘 · 평타 + 우클릭 · 끝). 2026-11-25 휘두르기 끄기를 뺀 평타 넷 (진단 — CI 44296333035
     * 에서 차이 없음) 을 뺌
     */
    static int fpPilotFrames(String type) {
        int iv = fpInterval(type);
        return 3 + 4 * iv + 16 + fpSkills(type) * FP_SKILL_GAP + 32 + (iv + 8) + 12;
    }

    /**
     * 2026-11-18 1인칭 모션 (VFILM fp:&lt;무기 종류&gt; · fp:all · 예전 fppilot: — films/vanilla_fp_&lt;종류&gt;, 축복의 길 "1인칭 프레임: 무기 종류 모두"):
     * 쓴 사람의 1인칭 화면 · 40렙 무기 ({@link VanillaFirstPerson} — 모드 1인칭 동작을 디자인마다 구운 프레임 · 쿨타임 패킷으로 재생).
     * 시범 (CI 44256605383 · 44286558279) 뒤 정한 꼴:
     * <ol>
     * <li>평타 넷 (근접 = 연타 단계마다 그 동작 · 활 shoot · 완드 cast — 좌클릭 길)</li>
     * <li>구운 대표 동작마다 그것으로 보이는 진짜 스킬 동작 하나 (직업 jb_ · 룬 rn_ — fp_map.json 의 닮은 대표)</li>
     * <li>Q 둘 (사진기가 Q 키 — 스킬 키 Q: 버리지 않고 손 칸을 되돌림): 무기가 깜빡이는지</li>
     * <li>평타 3틱 뒤 우클릭: 1인칭 쿨타임 중에도 우클릭 패킷이 서버에 닿는지</li>
     * </ol>
     * 손이 내려갔다 올라오는지 (hand_animation_on_swap) 는 사진기 기록 "film hand … min · dips".
     */
    private static void fpPilotFilm(ServerPlayer p, int step, String type, int frames, int y) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        run(server, "tick rate 20");
        run(server, "tp " + NAME + " 0.5 " + y + " 0.5 0 10");
        run(server, "item replace entity " + NAME + " hotbar.8 with rpg:" + type + "_l40_" + motionGrade(type));
        p.getInventory().setSelectedSlot(8);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(8)); // 2026-12-23 장비 칸: 무기 = 9번 칸
        mmorpg.fabric.RpgHealth.healFull(p);
        List<net.minecraft.world.entity.LivingEntity> foes = new ArrayList<>();
        for (double[] t : JOB_TARGETS) {
            net.minecraft.world.entity.Entity e = Monsters.spawnAt(level, "draugr", new Vec3(t[0], y, t[1]), 180F);
            if (e instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.addTag(Monsters.FILM_TARGET_TAG);
                var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(200_000);
                m.setHealth(m.getMaxHealth());
                foes.add(m);
            }
            SPAWNED.add(e);
        }
        String name = "vanilla_fp_" + type;
        int iv = fpInterval(type);
        if (!fpRanged(type)) {
            mmorpg.fabric.RpgPlayers.setStat(p, "dex", motionPlan(type)[0][0]);
        } else {
            // 활 · 완드: 요구 스탯을 채움 (모자라면 쏘지 않음 — RpgCombat.fireRanged)
            mmorpg.core.Weapon rw = mmorpg.core.Weapons.weaponFrom(type, 40, motionGrade(type));
            if (rw != null && rw.reqs() != null) for (mmorpg.core.Weapons.Req r : rw.reqs()) mmorpg.fabric.RpgPlayers.setStat(p, r.stat(), (int) Math.ceil(r.value()));
        }
        boolean wasEnabled = VanillaFirstPerson.enabled;
        VanillaFirstPerson.enabled = true;
        VanillaFirstPerson.skillMotions = true;
        VanillaFirstPerson.resetCounters();
        Tasks.later(4, () -> {
            if (!p.isRemoved()) p.containerMenu.sendAllDataToRemote(); // 켠 뒤의 모습 (휘두르기 끔) 으로 가방을 다시 보냄
        });
        net.minecraft.resources.Identifier held = BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem());
        java.util.Map<String, Integer> baked = VanillaFirstPerson.bakedOf(held);
        log("fp " + type + " item " + held + " baked " + baked + " (wrapped items " + VanillaFirstPerson.wrappedCount() + ")");
        check("fp frames wrapped " + type, baked != null && !baked.isEmpty());
        String base = VanillaFirstPerson.baseOf(type);
        // 대표 동작마다 그것으로 보이는 진짜 스킬 동작 (없으면 대표 동작 그대로)
        List<String> plays = new ArrayList<>();
        if (baked != null) {
            for (String shown : VanillaFirstPerson.bakedFor(type)) {
                if (!baked.containsKey(shown) || shown.equals(base) || mmorpg.core.Motions.combo(type).contains(shown)) continue;
                String ex = VanillaFirstPerson.exampleFor(type, shown);
                plays.add(ex != null ? ex : shown);
                log("fp " + type + " " + shown + " ← " + (ex != null ? ex : "(itself)"));
            }
        }
        if (VanillaRig.selfView(p)) VanillaRig.selfView(p, false);
        mmorpg.fabric.vfx.PBridge.thirdPerson(p, false);
        mmorpg.fabric.vfx.PBridge.filmCamOff(p);
        say(p, "cam off");
        say(p, "cam first");
        Runnable swing = () -> {
            if (p.isRemoved()) return;
            if (fpRanged(type)) {
                mmorpg.fabric.RpgCombat.punchRanged(p);
                return;
            }
            var e = nearest(p.position(), foes);
            if (e != null) p.attack(e);
        };
        int[] mark = new int[4];
        Tasks.later(30, () -> {
            run(server, "tick rate " + FILM_RATE);
            say(p, "film " + name + " " + frames);
            VanillaFirstPerson.resetCounters();
            int at = 3;
            // 1) 평타 넷
            for (int k = 0; k < 4; k++) Tasks.later(at + k * iv, swing);
            Tasks.later(at + iv + 2, () -> say(p, "now cd"));
            at += 4 * iv + 16;
            // 2026-11-25 휘두르기 끄기 진단 (끄고 켠 평타 넷) 은 뺌 — CI 44296333035 에서 차이 없음 (VanillaFirstPerson.noSwingOn 기록)
            Tasks.later(at - 2, () -> {
                mark[0] = VanillaFirstPerson.played;
                log("fp basic done " + type + " (played " + VanillaFirstPerson.played + " resent " + VanillaFirstPerson.resent + ")");
            });
            // 2) 대표 동작마다 스킬 하나
            for (int k = 0; k < plays.size(); k++) {
                String m = plays.get(k);
                int s = at + k * FP_SKILL_GAP;
                Tasks.later(s, () -> VanillaFirstPerson.play(p, m, 1F));
                Tasks.later(s + 1, () -> log("fp " + type + " asked " + VanillaFirstPerson.lastAsked + " shown " + VanillaFirstPerson.lastMotion));
            }
            at += Math.max(1, fpSkills(type)) * FP_SKILL_GAP;
            // 3) Q 둘
            int q = at;
            Tasks.later(q - 2, () -> mark[1] = VanillaFirstPerson.played);
            Tasks.later(q, () -> say(p, "now key q"));
            Tasks.later(q + 16, () -> say(p, "now key q"));
            at += 32;
            // 4) 평타 3틱 뒤 우클릭 (1인칭 쿨타임 중)
            Tasks.later(at, swing);
            Tasks.later(at + 3, () -> say(p, "now use"));
            Tasks.later(frames, () -> {
                log("fp film " + type + ": played " + VanillaFirstPerson.played + " (basic " + mark[0] + " skills " + (mark[1] - mark[0]) + " mapped "
                        + VanillaFirstPerson.mappedPlays + " own " + VanillaFirstPerson.ownPlays + ") last " + VanillaFirstPerson.lastMotion + " ticks " + VanillaFirstPerson.lastTicks + " resent "
                        + VanillaFirstPerson.resent + " drops " + VanillaFirstPerson.drops + " uses " + VanillaFirstPerson.uses + " uses-in-cooldown "
                        + VanillaFirstPerson.usesInCooldown + " hand " + p.getMainHandItem());
                VanillaFirstPerson.noSwingOn = true;
                check("fp basic plays " + type, mark[0] >= 4);
                // 2026-12-18 룬 · 직업 스킬 동작은 제 프레임 (이 종류 무기로 나올 수 있는 것) — 닮은 대표로 바꿔 보여 준 것은 이 종류로는 나오지 않는 동작뿐
                check("fp skill motions play " + type, mark[1] - mark[0] >= plays.size());
                check("fp skill motions play their own frames " + type, plays.isEmpty() || VanillaFirstPerson.ownPlays >= 1);
                check("fp drop blocked " + type, VanillaFirstPerson.drops >= 2 && p.getMainHandItem().getItem() instanceof mmorpg.fabric.RpgWeaponItem);
                check("fp use reaches server in cooldown " + type, VanillaFirstPerson.usesInCooldown >= 1);
                VanillaFirstPerson.enabled = wasEnabled;
            });
            Tasks.later(frames + 24, () -> film(p, step + 1));
        });
    }

    /** 게이지 차림 (RpgJobGallery.prepare 의 서버 쪽 — 과녁은 드라우그, 아군 · 시험 허스크만 쓰는 것은 뺌) */
    private static void jobPrepare(ServerPlayer sp, mmorpg.core.Jobs.Job j, String id, List<net.minecraft.world.entity.LivingEntity> foes, int y) {
        String job = j.id();
        net.minecraft.world.entity.LivingEntity front = foes.isEmpty() ? null : foes.get(0);
        if (id.equals("swordsman_flurry")) mmorpg.fabric.job.JobTraits.setStacks(sp, 3);
        if (id.equals("warrior_crush")) mmorpg.fabric.job.JobTraitsMore.setRage(sp, 60);
        mmorpg.fabric.job.JobTraitsMore.setChain(sp, 0);
        if (id.equals("assassin_bloom") || id.equals("assassin_ult")) for (var e : byFar(sp, foes)) mmorpg.fabric.job.JobTraits3.setMarks(sp, e, 5);
        if (id.equals("reaper_burst")) mmorpg.fabric.job.JobTraits3.setSouls(sp, 10);
        if (id.equals("paladin_smite") || id.equals("thunderlord_arc") || id.equals("thunderlord_spire")) {
            for (var e : byFar(sp, foes)) mmorpg.fabric.job.JobTraits4.setJudges(sp, e, 3);
        }
        if (id.equals("priest_hymn") || id.equals("priest_ult") || id.equals("saint_wing") || id.equals("saint_ult")) mmorpg.fabric.job.JobTraits4.setFaith(sp, 3);
        // 2026-12-27 신앙 5 (축복 — 금빛 고리 · 아군 모두): 홀리 스마이트 · 페탈 블레이드 영상
        if (id.equals("priest_heal") || id.equals("saint_accord")) mmorpg.fabric.job.JobTraits4.setFaith(sp, 5);
        if (id.equals("guardian_bash")) mmorpg.fabric.job.JobTraits4.setCounter(sp, 30);
        if (id.equals("swordmaster_draw")) mmorpg.fabric.job.JobTraits.setStacks(sp, 3);
        if (id.equals("swordmaster_echo")) mmorpg.fabric.job.JobTraits.setStacks(sp, 8);
        if (id.startsWith("bloodknight_")) sp.setHealth(sp.getMaxHealth() * 0.6F);
        if (job.equals("warlock")) sp.setHealth(sp.getMaxHealth()); // 2026-12-23 워록 리메이크: 스킬마다 제 체력을 깎으므로 영상마다 가득 채움
        if (job.equals("giantslayer")) mmorpg.fabric.job.JobTraits18.setStacks(sp, id.equals("giantslayer_heart") ? 2 : 6); // 2026-11-28 거대화 (커진 도끼가 보이게 — 하트는 단숨에 최대로)
        if (id.startsWith("frostraider_") && front != null) mmorpg.fabric.job.JobTraits16.setFrost(sp, front, 3);
        if (job.equals("elementalblade")) {
            mmorpg.fabric.job.ElementSystem.testClear();
            mmorpg.fabric.job.JobTraits17.testBlade(sp, null);
            String pre = switch (id) {
                case "elementalblade_flare", "elementalblade_bolt" -> "water";
                case "elementalblade_surge" -> "ice";
                case "elementalblade_tide" -> "fire";
                default -> null;
            };
            double power = mmorpg.fabric.job.JobSystem.power(sp, j);
            for (var e : foes) {
                e.addTag(mmorpg.fabric.job.ElementSystem.TEST_ELEMENTS);
                if (pre != null) mmorpg.fabric.job.ElementSystem.apply(sp, e, pre, power, true, false);
            }
        }
        if (id.equals("arcmage_vortex")) {
            mmorpg.fabric.job.JobTraitsMore.setChain(sp, 4);
            mmorpg.fabric.job.JobTraits8.testStars(sp, 4);
        }
        if (job.equals("necromancer")) {
            mmorpg.fabric.job.JobTraits8.clearGraves();
            mmorpg.fabric.job.NecroCrew.testClear(sp);
        }
        if (id.equals("necromancer_call")) {
            for (double[] g : new double[][] {{-2.5, 1.0}, {3.5, 1.0}, {0.5, -2.5}}) mmorpg.fabric.job.JobTraits8.testGrave(sp.level(), new Vec3(g[0], y, g[1]), 200);
        }
        if (id.equals("necromancer_mist")) {
            mmorpg.fabric.job.NecroCrew.testRaise(sp, new Vec3(-1.5, y, -1.0));
            mmorpg.fabric.job.NecroCrew.testRaise(sp, new Vec3(2.5, y, -1.0));
        }
        // 2026-12-27 트릭스터 4판 (표식 15): 섀도 스와프는 14 (꿰뚫어 15 — 가득 터뜨림 × 1.2) · 미러 월드는 11 (거울 환영 넷이 15 까지)
        if (id.equals("trickster_swap")) for (var e : byFar(sp, foes)) mmorpg.fabric.job.JobTraits3.setMarks(sp, e, 14);
        if (id.equals("trickster_ult")) for (var e : byFar(sp, foes)) mmorpg.fabric.job.JobTraits3.setMarks(sp, e, 11);
        if (job.equals("stormlancer")) mmorpg.fabric.job.JobTraits11.setWind(sp, 3);
        if (job.equals("soulreaper")) mmorpg.fabric.job.JobTraits3.setSouls(sp, id.equals("soulreaper_crescent") ? 14 : 6);
        if (job.equals("tyrant")) mmorpg.fabric.job.JobTraits13.setPower(sp, 4);
        // 엑시큐셔너: 체인 오브 저지먼트 · 길로틴 오브 헤븐은 앞 과녁이 체력 10% (처형 — 큰 숫자 · 해골 · 길로틴 오브 헤븐 다시 쓰기)
        if ((id.equals("executioner_chains") || id.equals("executioner_ult")) && front != null) front.setHealth(front.getMaxHealth() * 0.1F);
        if (job.equals("yggwarden") || job.equals("darkknight")) {
            mmorpg.fabric.job.JobTraits15.testClear(sp);
            mmorpg.fabric.RpgHealth.clearShield(sp);
            if (id.equals("yggwarden_ram") || id.equals("darkknight_lunge")) {
                // 앞으로 움직이는 스킬: 앞 과녁 · 오른쪽 과녁을 비킴 (모드 영상과 같음)
                moveFoe(sp, foes, new Vec3(0.5, y, 3.2), new Vec3(-1.6, y, 2.0));
                moveFoe(sp, foes, new Vec3(4.0, y, 2.5), new Vec3(-4.2, y, 5.4));
            }
            if (job.equals("yggwarden")) mmorpg.fabric.job.JobTraits4.setCounter(sp, mmorpg.fabric.job.JobTraits4.counterCap(sp, j) * 0.6);
            else {
                // 2026-12-26 명계불 집행관: 체력을 바치는 스킬이라 영상마다 가득 채움 · 과녁마다 낙인 2 (머리 위 청백 해골). 라스트 벨은 앞 과녁 체력 20% · 낙인 3
                // (단두대에 처형 — 큰 숫자 · 하늘에서 꽂히는 줄 · 해골 비명)
                sp.setHealth(sp.getMaxHealth());
                for (var e : foes) if (e.isAlive()) mmorpg.fabric.job.JobTraits15.setBrands(sp, e, 2);
                if (id.equals("darkknight_ult") && front != null) {
                    front.setHealth(front.getMaxHealth() * 0.2F);
                    mmorpg.fabric.job.JobTraits15.setBrands(sp, front, 3);
                }
            }
        }
    }

    /** 먼 것부터 (게이지 대상 = 마지막에 찍은 가까운 과녁 — 모드 영상과 같음) */
    private static List<net.minecraft.world.entity.LivingEntity> byFar(ServerPlayer sp, List<net.minecraft.world.entity.LivingEntity> foes) {
        List<net.minecraft.world.entity.LivingEntity> out = new ArrayList<>(foes);
        out.removeIf(e -> e.isRemoved() || !e.isAlive());
        out.sort(java.util.Comparator.comparingDouble(e -> -e.distanceToSqr(sp)));
        return out;
    }

    private static net.minecraft.world.entity.LivingEntity nearest(Vec3 at, List<net.minecraft.world.entity.LivingEntity> foes) {
        net.minecraft.world.entity.LivingEntity best = null;
        for (var e : foes) {
            if (e.isRemoved() || !e.isAlive()) continue;
            if (best == null || e.distanceToSqr(at) < best.distanceToSqr(at)) best = e;
        }
        return best;
    }

    private static void moveFoe(ServerPlayer sp, List<net.minecraft.world.entity.LivingEntity> foes, Vec3 from, Vec3 to) {
        var e = nearest(from, foes);
        if (e == null || e.distanceToSqr(from) > 9) return;
        e.snapTo(to.x, to.y, to.z, 180F, 0F);
        e.setYHeadRot(180F);
        e.setYBodyRot(180F);
    }

    /** 키를 누르기 바로 전 (RpgJobGallery.beforeCast — 헌터스 마크 둘째까지 맞힘 · 받아넘기기에 맞음 · 이그니션 막음 · 맞음) */
    private static void jobBeforeCast(ServerPlayer sp, String id, List<net.minecraft.world.entity.LivingEntity> foes) {
        switch (id) {
            case "swordmaster_parry" -> Tasks.later(4, () -> foeHits(sp, nearest(sp.position(), foes), 4F, false));
            case "yggwarden_bark" -> { // 2026-11-28 바크 아머: 막고 (수액 · 뿌리) · 맞음 (가시)
                Tasks.later(8, () -> foeHits(sp, nearest(new Vec3(0.5, sp.getY(), 3.2), foes), 8F, true));
                Tasks.later(18, () -> foeHits(sp, nearest(new Vec3(0.5, sp.getY(), 3.2), foes), 8F, false));
            }
            default -> {}
        }
    }

    /** 과녁이 나를 침 (받는 피해 처리 — 과녁은 움직이지 않음 · block 이면 그 틱만 웅크려 막음) */
    private static void foeHits(ServerPlayer who, net.minecraft.world.entity.LivingEntity from, float amount, boolean block) {
        if (who == null || from == null || who.isRemoved() || from.isRemoved()) return;
        boolean was = who.isShiftKeyDown();
        if (block) who.setShiftKeyDown(true);
        float hp = who.getHealth();
        who.setHealth(mmorpg.fabric.RpgHealth.onLoss(who, who.damageSources().mobAttack(from), hp, hp - amount));
        if (block) who.setShiftKeyDown(was);
    }

    /** 태세 · 강화 뒤 평타 (모드 영상의 마우스 — 활 · 완드는 쓰기 (우클릭), 그 밖은 가장 가까운 과녁을 침 (Player#attack → 참격 · 범위)) */
    private static void jobBasic(ServerPlayer p, mmorpg.core.Jobs.Job j, List<net.minecraft.world.entity.LivingEntity> foes) {
        if (p.isRemoved()) return;
        boolean ranged = j.usesWeapon("bow") || j.usesWeapon("wand");
        if (ranged) {
            p.gameMode.useItem(p, p.level(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            Tasks.later(1, () -> {
                if (!p.isRemoved() && p.isUsingItem()) p.releaseUsingItem();
            });
            return;
        }
        var e = nearest(p.position(), foes);
        if (e == null) return;
        p.attack(e); // 평타 동작 · 참격은 Slash.onAttack (PlayerMixin) 이 둘레에 알림
    }

    /** 꾸미기 창 무기 칸 첫 쪽에서 그 스킨이 놓인 칸 (줄 2 ~ 4 — VanillaCosmeticPage.weapons 차례) */
    private static int weaponSkinSlot(ServerPlayer p, String id) {
        List<mmorpg.fabric.cosmetic.CosmeticDefs.Def> list = VanillaCosmeticPage.weapons(p, mmorpg.fabric.cosmetic.CosmeticDefs.of("weapon", null));
        for (int i = 0; i < Math.min(list.size(), VanillaCosmeticPage.PER_PAGE); i++) if (list.get(i).id().equals(id)) return 18 + i;
        check("weapon skin on the first page " + id, false);
        return 18;
    }

    /** 2026-12-23 장비 칸: 무기를 무기 칸 (핫바 9번) 에 넣고 그 칸을 듦 (모드 없는 클라이언트는 장착한 무기만 씀) — 예전 손 칸 (setItemInHand) 자리 */
    private static void equipHeld(ServerPlayer p, ItemStack stack) {
        p.getInventory().setItem(mmorpg.fabric.gear.Equipment.SLOT, stack);
        p.getInventory().setSelectedSlot(mmorpg.fabric.gear.Equipment.SLOT);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(mmorpg.fabric.gear.Equipment.SLOT));
    }

    /** 핫바: 무기 넷 (검 · 활 · 완드 · 마검 — 종류마다 마지막 = 높은 등급) · 룬 · 장신구 · 유물 · 재료 · 제단, 갑옷: 힘 계열 한 벌 */
    private static void give(ServerPlayer p) {
        List<Item> hotbar = new ArrayList<>();
        for (String type : new String[]{"sword", "bow", "wand", "greatsword"}) {
            RpgWeaponItem last = null;
            for (RpgWeaponItem w : RpgItems.WEAPONS) if (w.weapon().type().equals(type)) last = w;
            if (last != null) hotbar.add(last);
        }
        for (String cls : new String[]{"RuneItem", "ArtifactItem", "RelicItem", "MaterialItem"}) {
            Item found = null;
            for (Item item : BuiltInRegistries.ITEM) {
                if (VanillaSupport.ours(BuiltInRegistries.ITEM.getKey(item)) && item.getClass().getSimpleName().equals(cls)) found = item;
            }
            if (found != null) hotbar.add(found);
        }
        Item altarItem = BuiltInRegistries.ITEM.getValue(Mmorpg.rpg("altar_scarecrow_king"));
        if (altarItem != null) hotbar.add(altarItem);
        // 2026-12-23 장비 칸: 첫 무기 (검) 는 무기 칸 (핫바 9번) — 나머지는 1번 칸부터
        if (!hotbar.isEmpty() && hotbar.get(0) instanceof RpgWeaponItem) hotbar.add(Math.min(8, hotbar.size() - 1), hotbar.remove(0));
        for (int i = 0; i < hotbar.size() && i < 9; i++) p.getInventory().setItem(i, new ItemStack(hotbar.get(i)));
        p.getInventory().setSelectedSlot(mmorpg.fabric.gear.Equipment.SLOT);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(mmorpg.fabric.gear.Equipment.SLOT));
        RpgArmorItem chest = wearSet(p);
        log("gave " + hotbar.size() + " hotbar items, armor set " + (chest != null ? chest.def().island() + "_" + chest.def().concept() : "-"));
    }

    /** 2026-12-04 갑옷 개편: 마을 섬 (0렙) 희귀의 첫 세트 한 벌 (부옵션 하나 — 2026-12-10 세트마다 등급이 정해져 있음) 을 입힘. 그 가슴 갑옷 아이템 (없으면 null) */
    private static RpgArmorItem wearSet(ServerPlayer p) {
        RpgArmorItem chest = null;
        java.util.List<String> rare = mmorpg.core.ArmorGear.sets("midgard", "rare");
        for (String piece : mmorpg.core.ArmorGear.PIECES) {
            mmorpg.core.ArmorGear.Def d = rare.isEmpty() ? null : mmorpg.core.ArmorGear.def("midgard", rare.get(0), piece);
            if (d == null) continue;
            ItemStack st = mmorpg.fabric.gear.ArmorData.roll(d, "rare", () -> 0.5);
            if (st.isEmpty()) continue;
            p.setItemSlot(RpgArmorItem.slotOf(piece), st);
            if (piece.equals("chest")) chest = (RpgArmorItem) st.getItem();
        }
        return chest;
    }

    /** 착용 레벨이 가장 낮은 아티팩트 아이템 */
    private static Item lowestArtifact() {
        Item best = null;
        int bestLv = Integer.MAX_VALUE;
        for (Item item : BuiltInRegistries.ITEM) {
            mmorpg.core.Artifacts.Art a = mmorpg.fabric.gear.ArtifactItem.of(new ItemStack(item));
            if (a != null && a.level() < bestLv) {
                best = item;
                bestLv = a.level();
            }
        }
        return best;
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    /** 운영자 명령어 (권한 OWNER — 진짜 서버의 명령어 갈래로) */
    private static void adminCommand(ServerPlayer p, String command) {
        p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER),
                command);
    }

    /** 가방의 레바테인 검 60 (칸 차례) */
    private static List<ItemStack> laevateinn(ServerPlayer p) {
        net.minecraft.world.item.Item item = RpgItems.byId(mmorpg.core.WeaponConcepts.id("sword", "laevateinn", 60));
        List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < 36; i++) if (item != null && p.getInventory().getItem(i).getItem() == item) out.add(p.getInventory().getItem(i));
        return out;
    }

    private static void say(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal("[probe] " + text));
        log("say " + text);
    }

    private static void log(String text) {
        Mmorpg.LOG.info("[vanilla-probe] {}", text);
    }

    static Identifier id(String path) {
        return Mmorpg.rpg(path);
    }
}
