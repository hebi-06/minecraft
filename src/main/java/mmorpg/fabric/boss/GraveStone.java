package mmorpg.fabric.boss;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.DisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Json;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2027-01-02 보스전 묘비의 모습 ({@link BossGraves} — 그림 tools/boss_grave.py): 땅에서 솟는 룬 비석 (가운데 틀에 쓰러진 사람의 얼굴 · 곁에 그 사람의 무기가 꽂힘) ·
 * 이름 · 살릴 수 있는 동안 바닥 고리와 둘레의 룬석 열 · 빛기둥. 동료가 곁에 서면 룬석이 1초에 하나씩 켜지고 (금빛 빛줄기 · 오르는 음) 비석 위에 남은 초.
 * 부활을 다 쓰면 고리 · 룬석 · 빛이 꺼져 가라앉고 비석만 남음. 일어나면 빛과 함께 부서짐. 바닐라 표시 엔티티라 모드 없는 클라이언트도 같음.
 * 둘레의 밀 · 키 큰 풀은 서 있는 동안 걷어 둠 (고리 · 룬석이 보이게 — 허수아비 킹의 밀밭) · 사라질 때 되돌림.
 */
public final class GraveStone extends ElementHolder {
    /** 룬석 수 */
    static final int N = 10;
    /** 비석 크기 (모델 16 픽셀 = 1칸 × S — 높이 약 1.75칸) · 모델 1 픽셀 (칸) · 솟기 전 땅속 깊이 */
    private static final float S = 1.05F, PX = S / 16F, DEEP = 2.2F;
    /** 빛 색: 기다림 (푸른 흰빛) · 살리는 중 (금빛) · 꺼짐 */
    private static final double[] SOUL = {0.66, 0.90, 1.0}, GOLD = {1.0, 0.82, 0.36}, DIM = {0.30, 0.36, 0.44}, OFF = {0.17, 0.19, 0.23};
    /** 룬석이 켜질 때의 음 (다섯 음 음계 — 반음) */
    private static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16, 19, 24};
    private static final Brightness LIT = new Brightness(11, 12);

    final ServerLevel level;
    final Vec3 at;
    final Vec3 face;
    final ItemStack head;
    final ItemStack weapon;
    final String who;
    final double radius;

    private final Quaternionf q;
    private final ItemDisplayElement slab;
    private final ItemDisplayElement portrait;
    private final ItemDisplayElement blade;
    private final ItemDisplayElement ring;
    private final ItemDisplayElement beam;
    private final ItemDisplayElement[] stones = new ItemDisplayElement[N];
    private final ItemDisplayElement[] sparks = new ItemDisplayElement[N];
    private final Vector3f[] spot = new Vector3f[N];
    private final Quaternionf[] turn = new Quaternionf[N];
    private final TextDisplayElement name;
    private final TextDisplayElement count;
    private final Plant plant;
    private final float[] bladeSpan;
    private final float bladeSize;
    /** 묘비가 서 있는 동안 걷어 둔 밀 · 키 큰 풀 */
    private final Map<BlockPos, BlockState> mown = new LinkedHashMap<>();

    private int age;
    private boolean closed;
    private int lit;
    private boolean gold;
    private int shown = -1;
    /** 부서지기 시작한 나이 (-1 = 서 있음) · 빛과 함께인지 */
    private int goneAt = -1;
    private boolean bright;

    private GraveStone(ServerLevel level, Vec3 at, Vec3 face, ItemStack head, ItemStack weapon, String who, double radius, boolean closed) {
        this.level = level;
        this.at = at;
        this.face = face;
        this.head = head;
        this.weapon = weapon;
        this.who = who;
        this.radius = radius;
        this.closed = closed;
        this.q = Vfx.look(face.scale(-1), new Vec3(0, 1, 0)); // 모델 앞 (−z) 이 face 쪽
        slab = model("boss_grave", closed ? OFF : SOUL);
        slab.setBrightness(LIT);
        portrait = item(head);
        portrait.setBrightness(LIT);
        stand(-DEEP);
        addElement(slab);
        addElement(portrait);
        if (weapon.isEmpty()) {
            blade = null;
            plant = Plant.TIP;
            bladeSpan = new float[] {0, 0, 8, 8};
            bladeSize = 0;
        } else {
            plant = plantOf(design(weapon));
            bladeSpan = SPANS.computeIfAbsent(design(weapon), GraveStone::readSpan);
            float tall = Math.max(0.3F, (bladeSpan[1] - bladeSpan[0]) / 16F); // 땅 위로 1.7 ~ 2칸 (방패는 1.25칸)
            bladeSize = Math.max(0.45F, Math.min(1.05F, (plant == Plant.LEAN ? 1.25F : plant == Plant.BUTT ? 2.2F : 2.0F) / tall));
            blade = item(weapon);
            blade.setBrightness(LIT);
        }
        name = text(0.85F, 2.02);
        name.setText(Component.literal(who).withStyle(Style.EMPTY.withColor(closed ? 0x9AA2AE : 0xF2F6FB)));
        count = text(2.7F, 2.34);
        if (closed) {
            ring = null;
            beam = null;
            return;
        }
        ring = model("grave_ring", SOUL);
        float s = (float) ((radius * 2 + 0.25) / 3.0);
        pose(ring, new Vector3f(0, 0.035F, 0), new Quaternionf(), new Vector3f(0.05F * s, 1, 0.05F * s), 8, 0, 8);
        beam = model("grave_beam", SOUL);
        pose(beam, new Vector3f(0, 0.1F, 0), new Quaternionf(), new Vector3f(1.1F, 0.01F, 1.1F), 8, 0, 8);
        double rr = radius + 0.34;
        double a0 = Math.atan2(face.x, face.z); // 얼굴 쪽부터 시계 방향으로
        for (int i = 0; i < N; i++) {
            double a = a0 - Math.PI * 2 * i / N;
            double sx = Math.sin(a) * rr;
            double sz = Math.cos(a) * rr;
            Double y = BossGraves.floorAt(level, at.x + sx, at.z + sz, at.y + 1.4, at.y - 1.6, true);
            spot[i] = new Vector3f((float) sx, y == null ? -9 : (float) (y - at.y), (float) sz);
            float tiltX = ((i * 37) % 11 - 5) * 0.022F;
            float tiltZ = ((i * 53) % 9 - 4) * 0.028F;
            turn[i] = Vfx.look(new Vec3(sx, 0, sz), new Vec3(0, 1, 0)).rotateX(tiltX).rotateZ(tiltZ); // 룬 (−z) 이 가운데를 봄
            stones[i] = model("grave_rune_" + i, DIM);
            stones[i].setBrightness(LIT);
            sparks[i] = model("grave_spark", GOLD);
            stone(i, -1);
            spark(i, 0);
        }
    }

    /** 묘비를 세움 (땅에서 솟음) */
    public static GraveStone raise(ServerLevel level, Vec3 at, Vec3 face, ItemStack head, ItemStack weapon, String who, double radius, boolean closed) {
        GraveStone g = new GraveStone(level, at, face, head, weapon, who, radius, closed);
        g.mow();
        ChunkAttachment.ofTicking(g, level, at);
        return g;
    }

    /** 다른 자리로 (밑의 바닥이 없어짐): 여기 것은 가라앉고 새로 솟음 */
    GraveStone moveTo(Vec3 to) {
        crumble(false);
        return raise(level, to, face, head, weapon, who, radius, closed);
    }

    // ------------------------------------------------------------ 조각

    private static ItemDisplayElement item(ItemStack st) {
        ItemDisplayElement e = new ItemDisplayElement(st);
        e.setItemDisplayContext(ItemDisplayContext.NONE);
        e.setViewRange(1.6F);
        e.setShadowRadius(0F);
        return e;
    }

    private static ItemDisplayElement model(String name, double[] light) {
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("vfx/" + name));
        st.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(Vfx.rgb(light))));
        return item(st);
    }

    private static void tint(ItemDisplayElement e, double[] light) {
        ItemStack st = e.getItem().copy();
        st.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(Vfx.rgb(light))));
        e.setItem(st);
    }

    /** 카메라를 보는 글자 (바닥에서 up 칸 — 엔티티 자리로 올림: 변환으로 올리면 위에서 볼 때 비석에서 벗어남) */
    private static TextDisplayElement text(float scale, double up) {
        TextDisplayElement e = new TextDisplayElement();
        e.setOffset(new Vec3(0, up, 0));
        e.setBillboardMode(Display.BillboardConstraints.CENTER);
        e.setBackground(0);
        e.setDefaultBackground(false);
        e.setShadow(true);
        e.setBrightness(Brightness.FULL_BRIGHT);
        e.setViewRange(1.2F);
        e.setScale(new Vector3f(scale, scale, scale));
        return e;
    }

    /** 모델의 점 (gx, gy, gz — 픽셀) 이 홀더 자리에서 off 만큼 떨어진 곳에 오게 (Vfx.Prop.apply 와 같은 셈) */
    private static void pose(ItemDisplayElement e, Vector3f off, Quaternionf rot, Vector3f scale, float gx, float gy, float gz) {
        Vector3f c = new Vector3f(-(gx - 8F) / 16F * scale.x, -(gy - 8F) / 16F * scale.y, -(gz - 8F) / 16F * scale.z);
        rot.transform(c);
        e.setTranslation(c.add(off));
        e.setLeftRotation(new Quaternionf(rot));
        e.setScale(new Vector3f(scale));
        e.setRightRotation(new Quaternionf().rotateY((float) Math.PI));
    }

    private static void glide(DisplayElement e, int ticks, Runnable next) {
        e.setInterpolationDuration(ticks);
        next.run();
        e.startInterpolationIfDirty();
    }

    /** 비석 좌표 (x 오른쪽 · z 뒤 — 칸) → 홀더 좌표 */
    private Vector3f local(float x, float y, float z) {
        return q.transform(new Vector3f(x, y, z));
    }

    /** 비석 · 얼굴을 바닥에서 y 칸에 */
    private void stand(float y) {
        pose(slab, new Vector3f(0, y, 0), q, new Vector3f(S, S, S), 8, 0, 8);
        // 얼굴: 머리 아이템을 납작하게 눌러 비석의 틀 (가운데 (8, 17.2) · 앞 5.2) 속에. 머리는 +z 를 보므로 반 바퀴
        Vector3f f = local(0, 17.2F * PX, (6.05F - 8F) * PX).add(0, y, 0);
        pose(portrait, f, new Quaternionf(q).rotateY((float) Math.PI), new Vector3f(0.95F, 0.95F, 0.24F), 8, 4, 8);
    }

    /** 무기를 세우는 꼴: 날 끝을 땅에 (검 · 대검 · 단검) · 자루 끝을 땅에 (도끼 · 창 · 낫 · 지팡이 · 활) · 머리를 땅에 (망치) · 비석에 기댐 (방패 · 마법책) */
    private enum Plant { TIP, BUTT, HEAD, LEAN }

    private static Plant plantOf(String design) {
        int i = design.indexOf('_');
        return switch (i < 0 ? design : design.substring(0, i)) {
            case "axe", "lance", "scythe", "wand", "staff", "scepter", "bow" -> Plant.BUTT;
            case "hammer" -> Plant.HEAD;
            case "shield", "tome" -> Plant.LEAN;
            default -> Plant.TIP;
        };
    }

    /** 무기: 비석 오른쪽 앞에 비스듬히 · 모델의 넓은 옆면 (z 축) 이 앞에서 보이고 날 (−z) 은 비석 바깥쪽으로 (up = 그 위로 뜬 높이) */
    private void stick(float up) {
        Quaternionf r = new Quaternionf(q);
        Vector3f size = new Vector3f(bladeSize, bladeSize, bladeSize);
        switch (plant) {
            // 방패: 그림이 있는 앞면 (+x) 을 앞으로, 윗부분을 비석 쪽으로 기댐
            case LEAN -> pose(blade, local(1.0F, up, -0.66F), r.rotateX(rad(14)).rotateZ(rad(-6)).rotateY(rad(90)), size, 8, bladeSpan[0], 8);
            case BUTT -> pose(blade, local(1.16F, -0.24F + up, -0.36F), r.rotateZ(rad(-7)).rotateX(rad(5)).rotateY(rad(-90)), size, 8, bladeSpan[0], bladeSpan[2]);
            case HEAD -> pose(blade, local(1.30F, -0.10F + up, -0.40F), r.rotateZ(rad(-6)).rotateX(rad(4)).rotateY(rad(-90)).rotateZ(rad(180)), size, 8, bladeSpan[1],
                    bladeSpan[3]);
            default -> pose(blade, local(1.20F, -0.30F + up, -0.42F), r.rotateZ(rad(-9)).rotateX(rad(6)).rotateY(rad(-90)).rotateZ(rad(180)), size, 8, bladeSpan[1],
                    bladeSpan[3]);
        }
    }

    private static float rad(double deg) {
        return (float) Math.toRadians(deg);
    }

    private void stone(int i, float y) {
        pose(stones[i], new Vector3f(spot[i].x, spot[i].y + y, spot[i].z), turn[i], new Vector3f(0.82F, 0.82F, 0.82F), 8, 0, 8);
    }

    private void spark(int i, float h) {
        float w = h <= 0 ? 0.01F : 1F;
        pose(sparks[i], new Vector3f(spot[i].x, spot[i].y + 0.42F, spot[i].z), new Quaternionf(), new Vector3f(w, Math.max(0.01F, h), w), 8, 0, 8);
    }

    private void ringSize(float k) {
        float s = (float) ((radius * 2 + 0.25) / 3.0) * k;
        pose(ring, new Vector3f(0, 0.035F, 0), new Quaternionf(), new Vector3f(s, 1, s), 8, 0, 8);
    }

    private void beamSize(float w, float h) {
        pose(beam, new Vector3f(0, 0.1F, 0), new Quaternionf(), new Vector3f(w, h, w), 8, 0, 8);
    }

    private static String design(ItemStack weapon) {
        Identifier id = weapon.get(DataComponents.ITEM_MODEL);
        String path = id == null ? "" : id.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /** 무기 모델 (모델 픽셀): 아래 · 위 끝 (손잡이 끝 · 날 끝) · 아래 끝과 위 끝에 있는 조각의 z 가운데 (땅에 꽂히는 점) */
    private static final Map<String, float[]> SPANS = new ConcurrentHashMap<>();

    private static float[] readSpan(String design) {
        float lo = Float.MAX_VALUE;
        float hi = -Float.MAX_VALUE;
        List<float[]> parts = new java.util.ArrayList<>(); // 조각마다 {아래, 위, z 처음, z 끝}
        try (InputStream in = GraveStone.class.getResourceAsStream("/assets/rpg/models/item/model/" + design + ".json")) {
            if (in != null && Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8)).get("elements") instanceof List<?> els) {
                for (Object o : els) {
                    if (!(o instanceof Map<?, ?> m) || !(m.get("from") instanceof List<?> f) || !(m.get("to") instanceof List<?> t) || f.size() < 3 || t.size() < 3) continue;
                    if (!(f.get(1) instanceof Number y0) || !(t.get(1) instanceof Number y1) || !(f.get(2) instanceof Number z0) || !(t.get(2) instanceof Number z1)) continue;
                    parts.add(new float[] {Math.min(y0.floatValue(), y1.floatValue()), Math.max(y0.floatValue(), y1.floatValue()), Math.min(z0.floatValue(), z1.floatValue()),
                            Math.max(z0.floatValue(), z1.floatValue())});
                    lo = Math.min(lo, parts.getLast()[0]);
                    hi = Math.max(hi, parts.getLast()[1]);
                }
            }
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[boss-grave] weapon model {}: {}", design, e.toString());
        }
        if (hi <= lo) return new float[] {-4, 20, 8, 8};
        return new float[] {lo, hi, middle(parts, lo, 0), middle(parts, hi, 1)};
    }

    /** 높이 y 의 끝 2 픽셀에 있는 조각들의 z 가운데 */
    private static float middle(List<float[]> parts, float y, int side) {
        float a = Float.MAX_VALUE;
        float b = -Float.MAX_VALUE;
        for (float[] p : parts) {
            if (Math.abs(p[side] - y) > 2) continue;
            a = Math.min(a, p[2]);
            b = Math.max(b, p[3]);
        }
        return b > a ? (a + b) / 2 : 8;
    }

    // ------------------------------------------------------------ 둘레의 풀

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** 고리 안의 밀 · 풀 · 꽃을 걷음 (부딪히지 않는 식물만) */
    private void mow() {
        int r = (int) Math.ceil(radius + 1);
        BlockPos c = BlockPos.containing(at.x, at.y + 0.1, at.z);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (Math.hypot(c.getX() + dx + 0.5 - at.x, c.getZ() + dz + 0.5 - at.z) > radius + 0.9) continue;
                for (int dy = 2; dy >= -1; dy--) {
                    BlockPos p = c.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (!(s.getBlock() instanceof VegetationBlock) || !s.getFluidState().isEmpty() || !s.getCollisionShape(level, p).isEmpty()) continue;
                    mown.put(p, s);
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
                }
            }
        }
    }

    /** 걷어 둔 풀을 되돌림 (그 사이 다른 것이 놓였으면 그대로 둠) — 사라질 때 · 서버를 끌 때 */
    void regrow() {
        for (Map.Entry<BlockPos, BlockState> e : mown.entrySet()) if (level.getBlockState(e.getKey()).isAir()) level.setBlock(e.getKey(), e.getValue(), QUIET);
        mown.clear();
    }

    /** 시험: 걷어 둔 풀 */
    public int mownCount() {
        return mown.size();
    }

    // ------------------------------------------------------------ 살리기

    /**
     * 살린 몫 (0 ~ 1) · 남은 초 (0 = 숫자 없음) · 살리는 사람의 가슴 자리 (없으면 null — 줄어드는 중): 룬석 · 고리 · 빛기둥 · 숫자
     */
    public void progress(double k, int seconds, Vec3 helper) {
        if (closed || goneAt >= 0) return;
        int want = (int) Math.floor(k * N + 1e-6);
        while (lit < want) {
            int i = lit++;
            tint(stones[i], GOLD);
            glide(sparks[i], 4, () -> spark(i, 1F));
            Vec3 s = at.add(spot[i].x, spot[i].y + 0.6, spot[i].z);
            BossKit.play(level, "block.note_block.bell", at, 0.5 * Math.pow(2, SCALE[i] / 12.0), 1.5);
            BossKit.play(level, "block.amethyst_block.chime", at, 0.8 + i * 0.08, 1.2);
            level.sendParticles(ParticleTypes.END_ROD, s.x, s.y, s.z, 6, 0.08, 0.25, 0.08, 0.02);
        }
        while (lit > want) {
            int i = --lit;
            tint(stones[i], DIM);
            glide(sparks[i], 5, () -> spark(i, 0));
            BossKit.play(level, "block.candle.extinguish", at, 0.8, 1.0);
        }
        boolean on = helper != null;
        if (on != gold) {
            gold = on;
            tint(ring, on ? GOLD : SOUL);
            tint(beam, on ? GOLD : SOUL);
            tint(slab, on ? GOLD : SOUL);
        }
        if (age > 34 && age % 5 == 0) glide(beam, 5, () -> beamSize((float) (1.1 + 0.9 * k), (float) (2.6 + 1.2 * k)));
        if (seconds != shown) {
            shown = seconds;
            count.setText(seconds <= 0 ? Component.empty() : DamageNumbers.colored("", String.valueOf(seconds), on ? 0xFFD873 : 0xB9C6D6, true));
            if (on && seconds > 0) {
                count.setScale(new Vector3f(3.3F, 3.3F, 3.3F));
                count.setInterpolationDuration(0);
                count.startInterpolation();
            }
        } else if (on && age % 20 == 3) glide(count, 6, () -> count.setScale(new Vector3f(2.7F, 2.7F, 2.7F)));
        // 살리는 사람 → 비석으로 흐르는 금빛
        if (on && age % 2 == 0) {
            Vec3 to = at.add(0, 1.15, 0);
            Vec3 d = to.subtract(helper);
            double t = (age % 12) / 12.0;
            Vec3 p = helper.add(d.scale(t)).add(0, Math.sin(t * Math.PI) * 0.45, 0);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.001);
            level.sendParticles(ParticleTypes.WAX_ON, p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.4);
        }
    }

    /** 부활을 다 씀: 고리 · 룬석 · 빛기둥이 꺼져 가라앉고 비석의 빛도 꺼짐 */
    void close() {
        if (closed || goneAt >= 0) return;
        closed = true;
        tint(slab, OFF);
        count.setText(Component.empty());
        name.setText(Component.literal(who).withStyle(Style.EMPTY.withColor(0x9AA2AE)));
        sink(12);
        BossKit.play(level, "block.beacon.deactivate", at, 0.8, 1.2);
    }

    /** 고리 · 룬석 · 빛기둥을 거둠 */
    private void sink(int ticks) {
        if (ring == null) return;
        glide(ring, ticks, () -> ringSize(0.02F));
        glide(beam, ticks, () -> beamSize(0.01F, 0.01F));
        for (int i = 0; i < N; i++) {
            int k = i;
            tint(stones[k], DIM);
            glide(stones[k], ticks, () -> stone(k, -1));
            glide(sparks[k], 3, () -> spark(k, 0));
        }
    }

    /** 사라짐: light = 부활 · 승리 (빛기둥이 크게 번쩍이며 비석이 부서짐), 아니면 땅속으로 가라앉음 */
    public void crumble(boolean light) {
        if (goneAt >= 0) return;
        goneAt = age;
        bright = light;
        regrow();
        count.setText(Component.empty());
        name.setText(Component.empty());
        if (light && ring != null && !closed) {
            tint(ring, GOLD);
            tint(beam, GOLD);
            glide(ring, 7, () -> ringSize(1.5F));
            glide(beam, 4, () -> beamSize(3.4F, 7F));
            for (int i = 0; i < N; i++) {
                int k = i;
                glide(sparks[k], 4, () -> spark(k, 1.8F));
            }
        }
        if (light) {
            glide(slab, 6, () -> pose(slab, new Vector3f(0, -0.6F, 0), q, new Vector3f(0.6F, 0.25F, 0.6F), 8, 0, 8));
            portrait.setItem(ItemStack.EMPTY);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), at.x, at.y + 0.9, at.z, 70, 0.35, 0.5, 0.35, 0.12);
            BossKit.play(level, "block.deepslate_tiles.break", at, 0.8, 1.4);
        } else {
            glide(slab, 9, () -> stand(-DEEP)); // (그 자리에서 일어나는 사람의 눈앞을 오래 가리지 않게)
            glide(portrait, 9, () -> stand(-DEEP));
            sink(9);
        }
        if (blade != null) glide(blade, light ? 6 : 9, () -> stick(light ? 2.2F : -2.6F));
    }

    public boolean standing() {
        return goneAt < 0;
    }

    /** 시험: 켜진 룬석 수 · 꺼진 묘비인지 */
    public int lit() {
        return lit;
    }

    public boolean closed() {
        return closed;
    }

    // ------------------------------------------------------------ 틱

    @Override
    protected void onTick() {
        age++;
        if (goneAt >= 0) {
            int t = age - goneAt;
            if (bright && t == 7) {
                slab.setItem(ItemStack.EMPTY);
                if (blade != null) blade.setItem(ItemStack.EMPTY);
                if (ring != null) {
                    glide(beam, 9, () -> beamSize(0.05F, 8F));
                    glide(ring, 7, () -> ringSize(1.9F));
                    for (int i = 0; i < N; i++) {
                        int k = i;
                        glide(sparks[k], 7, () -> spark(k, 0));
                        glide(stones[k], 8, () -> stone(k, -1));
                    }
                }
            }
            if (bright && t == 13 && ring != null) ring.setItem(ItemStack.EMPTY);
            if (t >= 18) destroy();
            return;
        }
        if (age == 2) {
            glide(slab, 11, () -> stand(0));
            glide(portrait, 11, () -> stand(0));
        }
        if (age <= 12 && age % 2 == 0) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), at.x, at.y + 0.1, at.z, 12, 0.5, 0.05, 0.35, 0.1);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.1, at.z, 1, 0.5, 0.05, 0.4, 0.004);
        }
        if (age == 13) {
            BossKit.play(level, "block.anvil.land", at, 0.5, 0.5);
            BossKit.play(level, "block.deepslate_tiles.place", at, 0.5, 1.6);
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.1, at.z, 14, 0.6, 0.02, 0.6, 0.04);
            addElement(name);
            addElement(count);
        }
        if (blade != null) {
            if (age == 13) {
                stick(3.2F);
                addElement(blade);
            } else if (age == 15) glide(blade, 4, () -> stick(0));
            else if (age == 19) {
                BossKit.play(level, "item.trident.hit_ground", at, 0.9, 1.2);
                Vector3f p = local(1.22F, 0.1F, -0.42F);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), at.x + p.x, at.y + 0.1, at.z + p.z, 10, 0.12, 0.05, 0.12, 0.1);
            }
        }
        if (!closed && ring != null) {
            if (age == 10) addElement(ring);
            if (age == 12) glide(ring, 12, () -> ringSize(1F));
            if (age == 16) addElement(beam);
            if (age == 18) glide(beam, 14, () -> beamSize(1.1F, 2.6F));
            for (int i = 0; i < N; i++) {
                int k = i;
                if (age == 12 + i) {
                    addElement(stones[i]);
                    addElement(sparks[i]);
                }
                if (age == 14 + i) {
                    glide(stones[i], 5, () -> stone(k, 0));
                    BossKit.play(level, "block.deepslate.step", at.add(spot[i].x, 0, spot[i].z), 0.9 + i * 0.05, 0.7);
                }
            }
            if (age > 30 && age % 9 == 0) {
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.5, at.z, 1, 0.5, 0.3, 0.5, 0.02);
            }
        }
    }
}
