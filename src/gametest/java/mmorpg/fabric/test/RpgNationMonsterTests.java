package mmorpg.fabric.test;

import static mmorpg.fabric.test.RpgMonsterTests.fresh;
import static mmorpg.fabric.test.RpgMonsterTests.monster;
import static mmorpg.fabric.test.RpgMonsterTests.near;
import static mmorpg.fabric.test.RpgMonsterTests.player;
import static mmorpg.fabric.test.RpgMonsterTests.scaled;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.HuntZones;
import mmorpg.fabric.mob.MobData;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.NationTraits;
import mmorpg.fabric.mob.RpgEntities;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.mob.VoidMonsters;
import mmorpg.fabric.quest.Loot;
import mmorpg.fabric.quest.Quest;
import mmorpg.fabric.quest.Quests;
import mmorpg.fabric.quest.SideQuests;
import mmorpg.fabric.skill.Status;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-04 게임 시험 (서버) — 나라 섬 몬스터 여섯 (사용자 "몬스터가 섬마다 다 다르게 하고 싶은데 같은 경우가 좀 있는듯 몬스터 추가하자"):
 * 자료 (순서 25 · 지역 thunder · sage · 엔티티 · 소환 알 · 전리품 · 레벨로 열리는 반복 의뢰 · 소리 · 동작 · 텍스처 · 나라 의뢰 · 섬 맵 사냥터),
 * 특성: 갓파 씨름 박치기 (물보라 돌진 1.3배 · 젖음 구속 II) / 가마이타치 칼바람 (몸을 낮춤 → 바람이 되어 꿰뚫고 지나감 — 지나간 길의 사람 한 번 1.3배 · 베임) /
 * 라이주 벼락 타기 (털을 곤두세움 → 벼락이 되어 사라짐 — 보이지 않고 맞지 않음 → 경고 원에 내리꽂힘 1.3배 · 감전) / 부유 가오리 거품 (모아 쏨 → 닿아 터짐 ·
 * 떠오름) / 바실리스크 석화 시선 (보고 있으면 굳음 · 등을 돌리면 열기 0.5배) / 분동 골렘 무게 더하기 (끌어당김 → 내려찍음 1.5배 · 무거워짐),
 * 이미 준비한 세계의 사냥터 종류 바꾸기 (HuntZones.syncKinds). 특성이 둘레를 살피므로 시험마다 따로 묶음 (환경 mmorpg:nation_*). 통과하면 [nation-monster-test] OK 줄.
 */
public final class RpgNationMonsterTests {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-nation-monster-test");

    /** 나라 섬 몬스터 (레벨 순서 — 번개 셋 · 바위 셋) */
    static final List<String> NATION = List.of("kappa", "kamaitachi", "raiju", "float_ray", "basilisk", "weight_golem");

    private static void ok(String what) {
        LOG.info("[nation-monster-test] OK {}", what);
    }

    /** 시험 자리 바닥 (y 1): 8 × 8 돌 */
    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) h.setBlock(new net.minecraft.core.BlockPos(x, 1, z), Blocks.STONE);
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static boolean played(BedrockMob m, String name) {
        return m.syncedAnims().stream().anyMatch(p -> p.anim().endsWith("." + name));
    }

    private static JsonObject resourceJson(String path) {
        try (InputStream in = Monsters.class.getResourceAsStream(path)) {
            if (in == null) return null;
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private static void effect(GameTestHelper h, ServerPlayer sp, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int amp, int ticks, String what) {
        MobEffectInstance x = sp.getEffect(e);
        h.assertTrue(x != null && x.getAmplifier() == amp && Math.abs(x.getDuration() - ticks) <= 3, what + ": " + x);
    }

    /** 플레이어가 그 자리를 보게 (서버 시선 — 바실리스크 석화 판정) */
    private static void look(ServerPlayer sp, Vec3 at) {
        Vec3 eye = sp.getEyePosition();
        double dx = at.x - eye.x;
        double dy = at.y - eye.y;
        double dz = at.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        sp.snapTo(sp.getX(), sp.getY(), sp.getZ(), yaw, pitch);
        sp.setYHeadRot(yaw);
    }

    // ------------------------------------------------------------ 자료

    /**
     * 나라 섬 여섯: 몬스터 순서 25 (레벨 순), 지역 thunder · sage (공허 아님), 특성, 엔티티 · 소환 알 · 전리품 · 반복 의뢰 (레벨로 열림) · 소리 (몬스터 · 특성 연출),
     * 그림 (모델 · idle · walk · attack · 특성 동작 · 텍스처 · 빛나는 텍스처), 갓파는 물뭍 (물속에서도), 소환하면 체력 · 크기 · 이름표, 나라 의뢰의 처치 · 전리품 대상
     */
    @GameTest(environment = "mmorpg:nation_data", maxTicks = 40)
    public void nationMonstersData(GameTestHelper h) {
        List<String> order = Rules.get().strings("MONSTER_ORDER");
        h.assertTrue(order.size() == 27 && order.containsAll(NATION), "monster order (2026-12-21 + 도적 둘) " + order);
        Obj monsters = Rules.get().obj("MONSTERS");
        Obj rq = Rules.get().obj("REPEAT_QUESTS");
        for (int i = 0; i < NATION.size(); i++) {
            String key = NATION.get(i);
            Monsters.Kind k = Monsters.kind(key);
            String region = i < 3 ? "thunder" : "sage";
            h.assertTrue(k != null && !k.traits().isVoid() && region.equals(monsters.obj(key).str("region")), key + " region " + region);
            h.assertTrue(RpgEntities.type("rpg:" + key) != null && RpgEntities.eggs().containsKey(key), key + " entity · spawn egg");
            h.assertTrue(GearItems.byId("rpg:loot_" + key) != null && Loot.dropItemIds().contains("rpg:loot_" + key), key + " loot item");
            h.assertTrue(Monsters.soundOf(k.windupSound()) != null && Monsters.soundOf(k.hitSound()) != null, key + " sounds " + k.windupSound() + " / " + k.hitSound());
            Quest rep = Quests.getQuest(SideQuests.repeatId(key));
            if (mmorpg.fabric.quest.QuestBoard.retiresInn()) h.assertTrue(rep == null, key + " inn repeat quest retired (게시판)"); // 2026-12-24
            else h.assertTrue(rep != null && rep.repeat && rep.afterStep == 0 && rep.minLevel == (int) rq.obj(key).num("minLevel") && rep.target.equals("rpg:loot_" + key),
                    key + " repeat quest opens by level " + (rep == null ? null : rep.minLevel));
        }
        Monsters.Kind kappa = Monsters.kind("kappa");
        h.assertTrue(kappa.charge() != null && kappa.charge().water() && kappa.traits() == VoidMonsters.NONE && kappa.onHit() != null, "kappa: water charge · wet");
        h.assertTrue(MobData.swims("rpg:kappa"), "kappa: amphibious (swims like the nix)");
        h.assertTrue(Monsters.kind("kamaitachi").traits().gust() != null && Monsters.kind("kamaitachi").pack() != null
                && "screech".equals(Monsters.kind("kamaitachi").pack().anim()), "kamaitachi: gust · pack");
        h.assertTrue(Monsters.kind("raiju").traits().strike() != null, "raiju: strike");
        h.assertTrue(Monsters.kind("float_ray").traits().bubble() != null, "float ray: bubble");
        h.assertTrue(Monsters.kind("basilisk").traits().gaze() != null, "basilisk: gaze");
        h.assertTrue(Monsters.kind("weight_golem").traits().well() != null && "weight".equals(Monsters.kind("weight_golem").shock().fx()), "golem: well · weight shock");
        for (String s : NationTraits.SOUNDS) h.assertTrue(Monsters.soundOf(s) != null, "nation sound " + s);
        // 그림: 엔티티 (모델 · 동작 이름) · 텍스처 · 빛나는 텍스처
        JsonObject rend = resourceJson("/assets/mmorpg/bedrock/entities.json");
        h.assertTrue(rend != null, "bedrock render data");
        Map<String, List<String>> special = Map.of("kappa", List.of("charge_prep", "charge"), "kamaitachi", List.of("gust_prep", "gust", "screech"), "raiju",
                List.of("strike_prep", "strike", "strike_land"), "float_ray", List.of("bubble"), "basilisk", List.of("gaze_prep", "gaze"), "weight_golem",
                List.of("well_prep", "well"));
        for (String key : NATION) {
            JsonObject e = rend.getAsJsonObject("entities").getAsJsonObject("rpg:" + key);
            h.assertTrue(e != null, key + " render entity");
            JsonObject a = e.getAsJsonObject("animations");
            // 2026-12-04 다듬기: hurt (늘 — 맞으면 움찔) · die (죽을 때 서버가 틂) 도
            List<String> need = new ArrayList<>(List.of("idle", "walk", "attack", "hurt", "die"));
            need.addAll(special.get(key));
            for (String n : need) {
                String full = "animation.rpg.monster." + key + "." + n;
                h.assertTrue(a.has(n) && a.get(n).getAsString().equals(full) && rend.getAsJsonObject("animations").has(full), key + " animation " + n);
            }
            h.assertTrue(e.getAsJsonObject("scripts").getAsJsonArray("animate").toString().contains("\"hurt\""), key + " hurt is always animated");
            h.assertTrue(rend.getAsJsonObject("models").has(e.getAsJsonObject("geometry").get("default").getAsString()), key + " model");
            h.assertTrue(Monsters.class.getResource("/assets/mmorpg/textures/entity/rpg/monsters/" + key + ".png") != null, key + " texture");
            h.assertTrue(Monsters.class.getResource("/assets/mmorpg/textures/entity/rpg/monsters/" + key + "_emissive.png") != null, key + " glow texture");
        }
        // 소환: 체력 · 크기 · 이름표 · 숨지 않음
        List<RpgMonster> spawned = new ArrayList<>();
        for (int i = 0; i < NATION.size(); i++) {
            String key = NATION.get(i);
            Monsters.Kind k = Monsters.kind(key);
            RpgMonster m = monster(h, key, 1.5 + (i % 3) * 2.5, 2, 1.5 + (i / 3) * 3.5, false);
            spawned.add(m);
            near(h, m.getMaxHealth(), k.hp(), 1e-3, key + " max hp");
            near(h, m.getBbWidth(), k.half() * 2, 1e-3, key + " width");
            near(h, m.getBbHeight(), k.height(), 1e-3, key + " height");
            h.assertTrue(("§eLv." + k.level() + " §f" + k.name()).equals(Monsters.labelOf(m)), key + " label " + Monsters.labelOf(m));
            h.assertTrue(!VoidMonsters.phased(m) && !m.isInvisible() && !m.voidKind(), key + " plain at spawn");
            h.assertTrue(mmorpg.fabric.vanilla.VanillaModels.ownDeath(m), key + " has its own death (no vanilla fall-over)");
        }
        // 죽음: 하던 동작을 멈추고 제 죽음 동작 (die) 을 틂
        for (RpgMonster m : spawned) {
            m.playAnimation("animation.rpg.monster." + Monsters.kindOf(m).key() + ".attack", "x", "0");
            m.hurtServer(h.getLevel(), h.getLevel().damageSources().magic(), 1.0e7F);
            h.assertTrue(m.isDeadOrDying() && played(m, "die") && !played(m, "attack"), Monsters.kindOf(m).key() + " plays die on death " + m.syncedAnims());
        }
        // 나라 의뢰: 번개 나라는 갓파 · 가마이타치 · 라이주, 바위 나라는 부유 가오리 · 바실리스크 · 분동 골렘을 잡고 모음 (공허 몬스터 · 다른 섬 몬스터 없음).
        // 2026-12-19 5장 (메인 이야기 · 불 나라 섬): 검은 틈의 공허 도약충 · 공허 추적자 (불 나라 섬 사냥터)
        for (SideQuests.Nation n : SideQuests.NATIONS) {
            // 2026-12-19 6장 (균열 곶): 공허 해파리 · 공허 굴착자
            List<String> want = n.id().equals("thunder") ? NATION.subList(0, 3) : n.id().equals("ch5") ? List.of("void_leaper", "void_stalker")
                    : n.id().equals("ch6") ? List.of("void_jelly", "void_borer")
                    // 2026-12-26 8장 (공허 속 무대 앞 · 대균열): 공허의 거수
                    : n.id().equals("ch8") ? List.of("void_behemoth") : NATION.subList(3, 6);
            for (SideQuests.NationStep st : n.steps()) {
                if (st.goal().equals("kill") || st.goal().equals("collect")) h.assertTrue(want.contains(st.what()), n.id() + " step " + st.title() + " → " + st.what());
            }
        }
        ok("nation data: order · region · traits · entities · eggs · loot · repeat by level · sounds · animations · textures · spawn · nation quests");
        for (RpgMonster m : spawned) m.discard();
        h.succeed();
    }

    // ------------------------------------------------------------ 갓파

    /** 씨름 박치기 (멧돼지 돌진 길 — fx water): 발을 구름 → 들이받음 → 피해 × 1.3 · 밀쳐냄 · 젖음 (구속 II 2초) */
    @GameTest(environment = "mmorpg:nation_charge", maxTicks = 220)
    public void kappaCharges(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, 1.5, 2, 1.5, 300);
        Monsters.Kind k = Monsters.kind("kappa");
        Monsters.Charge c = k.charge();
        RpgMonster m = monster(h, "kappa", 1.5 + k.half() + 0.3 + 4.5, 2, 1.5, false); // 몸 가장자리 사이 4.5칸 (reach 밖, range 안)
        float[] hp0 = {-1};
        boolean[] seen = {false, false, false}; // [발 구름, 달림, 박치기 동작]
        // 판정된 틱의 기록: [맞힘, 빗나감, 받은 피해, 젖음, 밀쳐 띄움] — 판정 뒤 근접 공격이 이어져도 그때 값으로 봄
        double[][] rec = {null};
        h.runAfterDelay(66, () -> {
            fresh(sp);
            hp0[0] = sp.getHealth();
            m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 1F);
            h.assertTrue(Monsters.fightOf(m) != null, "fight");
            m.setDeltaMovement(Vec3.ZERO);
            m.setNoAi(false); // 달리려면 몸이 움직여야
        });
        h.onEachTick(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            if (f == null || m.isRemoved() || hp0[0] < 0) return;
            if ("prep".equals(f.chargePhase())) seen[0] = true;
            if ("dash".equals(f.chargePhase())) seen[1] = true;
            if (played(m, "charge_prep") || played(m, "charge")) seen[2] = true;
            if (rec[0] == null && "charge".equals(f.lastKind())) {
                MobEffectInstance slow = sp.getEffect(MobEffects.SLOWNESS);
                rec[0] = new double[] {f.hits(), f.misses(), hp0[0] - sp.getHealth(), slow == null ? -1 : slow.getAmplifier(),
                        f.lastPush() == null ? -1 : f.lastPush().y};
            }
        });
        h.succeedWhen(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(rec[0] != null, "charge resolved (last " + (f == null ? null : f.lastKind()) + " · prep " + seen[0] + " · dash " + seen[1] + ")");
            double[] r = rec[0];
            h.assertTrue(r[0] == 1 && r[1] == 0, "charge hit the player (hits " + r[0] + ", misses " + r[1] + ")");
            h.assertTrue(seen[0] && seen[1] && seen[2], "prep then dash · animations " + seen[0] + " " + seen[1] + " " + seen[2]);
            near(h, r[2], scaled(h, k.attack() * c.mult()), 1e-3, "charge damage ×" + c.mult());
            h.assertTrue(r[3] == k.onHit().amplifier(), "kappa: wet (slowness " + r[3] + ")");
            h.assertTrue(r[4] > 0, "pushed up " + r[4]);
            ok("kappa charge: stomp → ram ×" + c.mult() + " · wet");
            m.discard();
            h.getLevel().getServer().getPlayerList().remove(sp);
        });
    }

    // ------------------------------------------------------------ 가마이타치

    /** 칼바람: 몸을 낮춤 (prep — 멈춰 섬) → 바람이 되어 꿰뚫고 지나감 (dash — 내 자리를 지나 뒤로) → 지나간 길의 사람 한 번 × 1.3 · 베임 (시듦) */
    @GameTest(environment = "mmorpg:nation_gust", maxTicks = 200)
    public void kamaitachiGust(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, 2.0, 2, 2.0, 300);
        Monsters.Kind k = Monsters.kind("kamaitachi");
        NationTraits.Gust g = k.traits().gust();
        RpgMonster m = monster(h, "kamaitachi", 6.5, 2, 6.5, false);
        float[] hp0 = {-1};
        float[] hpHit = {-1};
        int[] hits0 = {0};
        boolean[] seen = {false, false, false}; // [몸을 낮춤, 바람 돌진, 칼바람 동작]
        Vec3[] from = {null};
        // 끝난 틱의 기록: [벤 수, 시듦, 지나간 거리]
        double[][] rec = {null};
        h.runAfterDelay(66, () -> {
            fresh(sp);
            hp0[0] = sp.getHealth();
            hits0[0] = NationTraits.lastGustHits;
            m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 1F);
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null, "fight");
            VoidMonsters.readyTrait(f);
            m.setDeltaMovement(Vec3.ZERO);
            m.setNoAi(false); // 바람이 되어 달리려면 몸이 움직여야
        });
        h.onEachTick(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            if (f == null || hp0[0] < 0) return;
            String ph = VoidMonsters.runPhase(f);
            if ("gust".equals(VoidMonsters.runKind(f)) && "prep".equals(ph) && !seen[0]) {
                seen[0] = true;
                from[0] = m.position();
            }
            if ("gust".equals(VoidMonsters.runKind(f)) && "dash".equals(ph)) seen[1] = true;
            if (played(m, "gust_prep") || played(m, "gust")) seen[2] = true;
            if (hpHit[0] < 0 && NationTraits.lastGustHits > hits0[0]) hpHit[0] = sp.getHealth();
            if (rec[0] == null && "gust".equals(f.lastKind()) && VoidMonsters.runKind(f) == null) {
                rec[0] = new double[] {NationTraits.lastGustHits - hits0[0], sp.hasEffect(MobEffects.WITHER) ? 1 : 0,
                        from[0] == null ? -99 : flat(from[0], m.position()) - flat(from[0], sp.position())};
            }
        });
        h.succeedWhen(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(rec[0] != null, "gust resolved (last " + (f == null ? null : f.lastKind()) + " · run " + (f == null ? null : VoidMonsters.runKind(f)) + " · prep "
                    + seen[0] + " · dash " + seen[1] + ")");
            double[] r = rec[0];
            h.assertTrue(seen[0] && seen[1] && seen[2], "prep → dash · animations " + seen[0] + " " + seen[1] + " " + seen[2]);
            h.assertTrue(r[0] == 1, "hit once on the way " + r[0]);
            h.assertTrue(hpHit[0] >= 0, "damage seen");
            near(h, hp0[0] - hpHit[0], scaled(h, k.attack() * g.mult()), 1.01, "gust damage ×" + g.mult()); // 시듦 한 번 (1) 까지
            h.assertTrue(r[1] == 1, "bleed (wither)");
            h.assertTrue(r[2] > 0.5, "passed through the player " + r[2]);
            ok("kamaitachi gust: crouch → wind dash through (+" + String.format(java.util.Locale.ROOT, "%.1f", r[2]) + ") ×" + g.mult() + " · bleed");
            m.discard();
            h.getLevel().getServer().getPlayerList().remove(sp);
        });
    }

    /** 무리: 처음 맞은 가마이타치가 울고 (screech) 둘레의 싸우지 않던 가마이타치도 때린 사람에게 덤빔 */
    @GameTest(environment = "mmorpg:nation_swarm", maxTicks = 120)
    public void kamaitachiPack(GameTestHelper h) {
        ServerPlayer sp = player(h, 1.5, 2, 1.5, 300);
        RpgMonster a = monster(h, "kamaitachi", 4.5, 2, 1.5, false);
        RpgMonster b = monster(h, "kamaitachi", 4.5, 2, 4.5, false);
        RpgMonster c = monster(h, "kamaitachi", 7.0, 2, 6.5, false);
        h.runAfterDelay(66, () -> {
            a.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 1F);
            Monsters.Fight fa = Monsters.fightOf(a);
            h.assertTrue(fa != null && fa.packCalled() >= 2, "screech called the pack " + (fa == null ? null : fa.packCalled()));
            for (RpgMonster w : List.of(b, c)) {
                Monsters.Fight fw = Monsters.fightOf(w);
                h.assertTrue(fw != null && fw.player() == sp, "pack joins the fight");
            }
            h.assertTrue(played(a, "screech"), "screech animation " + a.syncedAnims());
            ok("kamaitachi pack: screech calls " + fa.packCalled());
            for (RpgMonster m : List.of(a, b, c)) m.discard();
            RpgGearTests.done(h, sp);
        });
    }

    // ------------------------------------------------------------ 라이주

    /** 벼락 타기: 털을 곤두세움 (prep — 내 자리에 경고 원) → 벼락이 되어 사라짐 (air — 보이지 않고 맞지 않음 · 이름표 없음) → 경고 원에 내리꽂힘 × 1.3 · 감전 */
    @GameTest(environment = "mmorpg:nation_strike", maxTicks = 200)
    public void raijuStrikes(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, 1.5, 2, 1.5, 300);
        Monsters.Kind k = Monsters.kind("raiju");
        NationTraits.Strike s = k.traits().strike();
        RpgMonster m = monster(h, "raiju", 6.5, 2, 6.5, false);
        float[] hp0 = {-1};
        int[] stun0 = {0};
        boolean[] air = {false, false, false}; // [보이지 않음 · 맞지 않음 상태, 맞지 않음, 이름표 없음]
        boolean[] rooted = {false};
        Vec3[] spot = {null};
        h.runAfterDelay(66, () -> {
            fresh(sp);
            hp0[0] = sp.getHealth();
            stun0[0] = NationTraits.lastStunned;
            m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 1F);
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null, "fight");
            VoidMonsters.readyTrait(f);
        });
        h.onEachTick(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            if (f == null) return;
            if (spot[0] == null && VoidMonsters.runSpot(f) != null && "strike".equals(VoidMonsters.runKind(f))) spot[0] = VoidMonsters.runSpot(f);
            if (Status.isRooted(sp)) rooted[0] = true;
            if (!"air".equals(VoidMonsters.runPhase(f)) || air[0]) return;
            air[0] = m.isInvisible() && VoidMonsters.phased(m);
            float before = m.getHealth();
            m.setInvulnerableTime(0);
            m.damageCooldownTime = 0;
            air[1] = !m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 5F) && m.getHealth() == before;
            air[2] = Monsters.labelOf(m) == null;
        });
        h.succeedWhen(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null && "strike".equals(f.lastKind()) && VoidMonsters.runKind(f) == null, "strike resolved " + (f == null ? null : f.lastKind()));
            h.assertTrue(air[0] && air[1] && air[2], "in the air: invisible · not hit · no tag " + air[0] + " " + air[1] + " " + air[2]);
            h.assertTrue(spot[0] != null && flat(spot[0], sp.position()) < 0.6, "warning circle under the player " + spot[0]);
            // 벼락은 원 가운데 (그 사람 자리), 몸은 온 쪽으로 반 몸 + 0.6칸 비켜 내려섬 (사람과 겹치지 않게)
            h.assertTrue(!m.isInvisible() && !VoidMonsters.phased(m) && Math.abs(flat(m.position(), spot[0]) - (k.half() + 0.6)) < 0.3,
                    "landed beside the circle center " + flat(m.position(), spot[0]));
            h.assertTrue(f.hits() >= 1 && NationTraits.lastStunned > stun0[0] && rooted[0], "stunned " + (NationTraits.lastStunned - stun0[0]) + " rooted " + rooted[0]);
            near(h, hp0[0] - sp.getHealth(), scaled(h, k.attack() * s.mult()), 1e-3, "strike damage ×" + s.mult());
            h.assertTrue(played(m, "strike_prep") || played(m, "strike") || played(m, "strike_land"), "strike animations " + m.syncedAnims());
            ok("raiju strike: bristle → lightning (invisible · immune) → land ×" + s.mult() + " · stun " + s.stun() + "s");
            m.discard();
            h.getLevel().getServer().getPlayerList().remove(sp);
        });
    }

    // ------------------------------------------------------------ 부유 가오리

    /** 무게 빼앗기: 사거리 밖이면 배를 빛내 (bubble) 거품을 쏨 → 날아가 닿으면 터짐 (둘레 피해 = 거품 attack) · 떠오름 (위로 lift · 천천히 내려옴) */
    @GameTest(environment = "mmorpg:nation_bubble", maxTicks = 240)
    public void floatRayBubble(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, 1.5, 2, 1.5, 300);
        Monsters.Kind k = Monsters.kind("float_ray");
        NationTraits.Bubble b = k.traits().bubble();
        RpgMonster m = monster(h, "float_ray", 6.0, 2, 6.0, false); // 넓은 몸이 시험 자리 barrier 벽 (x 8) 에 들지 않게
        float[] hp0 = {-1};
        int[] fired0 = {0};
        int[] burst0 = {0};
        boolean[] flew = {false};
        double[] lift = {0};
        h.runAfterDelay(66, () -> {
            fresh(sp);
            hp0[0] = sp.getHealth();
            fired0[0] = NationTraits.bubblesFired;
            burst0[0] = NationTraits.bubblesBurst;
            m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 1F);
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null, "fight");
            VoidMonsters.readyTrait(f);
        });
        h.onEachTick(() -> {
            if (NationTraits.bubbleCount() > 0) flew[0] = true;
            lift[0] = Math.max(lift[0], sp.getDeltaMovement().y);
        });
        h.succeedWhen(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null && "bubble".equals(f.lastKind()), "bubble fired " + (f == null ? null : f.lastKind()));
            h.assertTrue(NationTraits.bubblesFired > fired0[0] && NationTraits.bubblesBurst > burst0[0] && flew[0], "bubble flew and burst");
            near(h, hp0[0] - sp.getHealth(), scaled(h, b.attack()), 1e-3, "bubble burst damage");
            h.assertTrue(lift[0] >= b.lift() - 1e-6, "lifted " + lift[0]);
            effect(h, sp, MobEffects.SLOW_FALLING, 0, (int) Math.round(b.floatSec() * 20), "weightless: slow falling");
            h.assertTrue(played(m, "bubble"), "bubble animation " + m.syncedAnims());
            ok("float ray bubble: glow → fly → burst " + b.attack() + " · lift " + lift[0]);
            m.discard();
            h.getLevel().getServer().getPlayerList().remove(sp);
        });
    }

    // ------------------------------------------------------------ 바실리스크

    /**
     * 석화 시선: 몸을 일으켜 눈을 빛냄 (prep) → 노려봄 — 그 순간 바실리스크를 보고 있으면 굳음 (속박 · 침묵, 피해 없음), 다시 노려볼 때 등을 돌리면
     * 굳지 않고 시선의 열기만 (attack × 0.5)
     */
    @GameTest(environment = "mmorpg:nation_gaze", maxTicks = 320)
    public void basiliskGaze(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, 1.5, 2, 1.5, 300);
        Monsters.Kind k = Monsters.kind("basilisk");
        NationTraits.Gaze g = k.traits().gaze();
        RpgMonster m = monster(h, "basilisk", 5.5, 2, 5.5, false);
        float[] hp = {-1, -1}; // [첫 시선 전, 두 번째 시선 전]
        int[] round = {0}; // 0 = 첫 시선 기다림, 1 = 굳음 확인 · 두 번째 준비, 2 = 두 번째 시선 기다림, 3 = 끝
        boolean[] stone = {false, false, false}; // [석화, 침묵, 첫 시선 피해 없음]
        float[] second = {-1};
        int[] petrified = {-1, -1};
        long[] resolved = {-1};
        h.runAfterDelay(66, () -> {
            fresh(sp);
            look(sp, new Vec3(m.getX(), m.getY() + k.height() * 0.62, m.getZ()));
            hp[0] = sp.getHealth();
            m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 1F);
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null, "fight");
            VoidMonsters.readyTrait(f);
            round[0] = 0;
        });
        h.onEachTick(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            if (f == null || hp[0] < 0) return;
            if (round[0] == 0) {
                look(sp, new Vec3(m.getX(), m.getY() + k.height() * 0.62, m.getZ())); // 바실리스크를 봄
                if ("gaze".equals(f.lastKind()) && VoidMonsters.runKind(f) == null) {
                    stone[0] = Status.isRooted(sp);
                    stone[1] = Status.isSilenced(sp);
                    stone[2] = Math.abs(hp[0] - sp.getHealth()) < 1e-3;
                    petrified[0] = NationTraits.lastPetrified;
                    resolved[0] = f.lastResolved();
                    round[0] = 1;
                }
            } else if (round[0] == 1) {
                // 풀고 등을 돌림 → 다시 노려봄
                Status.unroot(sp);
                fresh(sp);
                Vec3 away = new Vec3(2 * sp.getX() - m.getX(), sp.getEyeY(), 2 * sp.getZ() - m.getZ());
                look(sp, away);
                hp[1] = sp.getHealth();
                VoidMonsters.readyTrait(f);
                round[0] = 2;
            } else if (round[0] == 2) {
                Vec3 away = new Vec3(2 * sp.getX() - m.getX(), sp.getEyeY(), 2 * sp.getZ() - m.getZ());
                look(sp, away);
                if ("gaze".equals(f.lastKind()) && VoidMonsters.runKind(f) == null && f.lastResolved() > resolved[0]) {
                    second[0] = sp.getHealth();
                    petrified[1] = NationTraits.lastPetrified;
                    round[0] = 3;
                }
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(round[0] == 3, "two gazes (round " + round[0] + ")");
            h.assertTrue(stone[0] && stone[1] && stone[2] && petrified[0] == 1, "looking: petrified (rooted " + stone[0] + " · silenced " + stone[1] + " · no damage "
                    + stone[2] + " · count " + petrified[0] + ")");
            h.assertTrue(petrified[1] == 0, "looking away: not petrified " + petrified[1]);
            near(h, hp[1] - second[0], scaled(h, k.attack() * g.mult()), 1e-3, "looking away: gaze heat ×" + g.mult());
            h.assertTrue(played(m, "gaze_prep") || played(m, "gaze"), "gaze animations " + m.syncedAnims());
            ok("basilisk gaze: look → stone (" + g.stone() + "s) · look away → ×" + g.mult());
            Status.unroot(sp);
            m.discard();
            h.getLevel().getServer().getPlayerList().remove(sp);
        });
    }

    // ------------------------------------------------------------ 분동 골렘

    /** 무게 더하기: 두 추를 들어 올림 (prep — 둘레를 끌어당김: 속도가 골렘 쪽) → 내려찍음 (둘레 slam 칸 × 1.5 · 무거워짐 구속 III) */
    @GameTest(environment = "mmorpg:nation_well", maxTicks = 220)
    public void golemWell(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h, 1.5, 2, 1.5, 300);
        Monsters.Kind k = Monsters.kind("weight_golem");
        NationTraits.Well w = k.traits().well();
        RpgMonster m = monster(h, "weight_golem", 5.5, 2, 5.5, false);
        float[] hp0 = {-1};
        int[] pulled0 = {0};
        double[] toward = {-1};
        boolean[] moved = {false};
        h.runAfterDelay(66, () -> {
            fresh(sp);
            pulled0[0] = NationTraits.lastPulled;
            m.hurtServer(h.getLevel(), sp.damageSources().playerAttack(sp), 1F);
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null, "fight");
            VoidMonsters.readyTrait(f);
        });
        h.onEachTick(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            if (f == null || moved[0] || !"pull".equals(VoidMonsters.runPhase(f))) return;
            Vec3 v = sp.getDeltaMovement();
            Vec3 d = new Vec3(m.getX() - sp.getX(), 0, m.getZ() - sp.getZ()).normalize();
            double along = v.x * d.x + v.z * d.z;
            if (along > toward[0]) toward[0] = along;
            if (NationTraits.lastPulled > pulled0[0]) {
                // 끌려 들어옴 (서버의 가짜 플레이어는 속도로 움직이지 않음 — 끌려온 자리로 옮김)
                Vec3 to = new Vec3(m.getX() - d.x * (w.slam() - 1.2), sp.getY(), m.getZ() - d.z * (w.slam() - 1.2));
                sp.snapTo(to.x, to.y, to.z, sp.getYRot(), sp.getXRot());
                fresh(sp);
                hp0[0] = sp.getHealth();
                moved[0] = true;
            }
        });
        h.succeedWhen(() -> {
            Monsters.Fight f = Monsters.fightOf(m);
            h.assertTrue(f != null && "well".equals(f.lastKind()) && VoidMonsters.runKind(f) == null, "well resolved " + (f == null ? null : f.lastKind()));
            h.assertTrue(toward[0] >= w.pull() * 0.9 && NationTraits.lastPulled > pulled0[0], "pulled toward the golem " + toward[0]);
            h.assertTrue(moved[0] && NationTraits.lastSlamHits >= 1 && f.hits() >= 1, "slam hit " + NationTraits.lastSlamHits);
            near(h, hp0[0] - sp.getHealth(), scaled(h, k.attack() * w.mult()), 1e-3, "slam damage ×" + w.mult());
            effect(h, sp, MobEffects.SLOWNESS, w.heavyAmp(), (int) Math.round(w.heavySec() * 20), "heavy (slowness)");
            h.assertTrue(played(m, "well_prep") || played(m, "well"), "well animations " + m.syncedAnims());
            ok("weight golem well: lift → pull (" + String.format(java.util.Locale.ROOT, "%.2f", toward[0]) + ") → slam ×" + w.mult() + " · heavy");
            m.discard();
            h.getLevel().getServer().getPlayerList().remove(sp);
        });
    }

    // ------------------------------------------------------------ 이미 준비한 세계

    /** 섬 맵 사냥터의 종류가 바뀌면 (field.json) 같은 자리의 기록을 바꾸고 (번호 · 수 그대로) 불러와진 옛 몬스터를 치움 — 두 번째는 바뀐 것 없음 */
    @GameTest(environment = "mmorpg:nation_zone", maxTicks = 40)
    public void huntZoneRetype(GameTestHelper h) {
        ServerPlayer sp = player(h, 1.5, 2, 1.5, 0);
        Vec3 c = h.absoluteVec(new Vec3(4.5, 2, 4.5));
        int x = (int) Math.floor(c.x);
        int y = (int) Math.floor(c.y);
        int z = (int) Math.floor(c.z);
        HuntZones.Zone zone = HuntZones.addZoneAt(h.getLevel().getServer(), h.getLevel(), "worm_larva", 3, x, y, z);
        h.assertTrue(zone != null && zone.kind().equals("worm_larva"), "zone added " + zone);
        RpgMonster old = monster(h, "worm_larva", 4.5, 2, 4.5, false);
        old.addTag(zone.tag());
        RpgMonster other = monster(h, "nix", 1.5, 2, 5.5, false); // 사냥터 밖 몬스터는 그대로
        int n = HuntZones.syncKinds(h.getLevel().getServer(), h.getLevel(), List.of(new HuntZones.Want(x, z, "kappa")));
        HuntZones.Zone now = HuntZones.zoneList().stream().filter(q -> q.id().equals(zone.id())).findFirst().orElse(null);
        h.assertTrue(n == 1 && now != null && now.kind().equals("kappa") && now.count() == 3 && now.x() == x && now.z() == z, "retyped " + n + " " + now);
        h.assertTrue(old.isRemoved() && !other.isRemoved(), "old zone monster cleared (" + old.isRemoved() + "), others kept (" + !other.isRemoved() + ")");
        h.assertTrue(HuntZones.syncKinds(h.getLevel().getServer(), h.getLevel(), List.of(new HuntZones.Want(x, z, "kappa"))) == 0, "second sync: nothing to change");
        String msg = HuntZones.removeNearestZone(sp, 16);
        h.assertTrue(HuntZones.zoneList().stream().noneMatch(q -> q.id().equals(zone.id())), "test zone removed: " + msg);
        ok("hunt zone retype: worm_larva → kappa (" + zone.id() + ") · old monster cleared");
        other.discard();
        RpgGearTests.done(h, sp);
    }
}
