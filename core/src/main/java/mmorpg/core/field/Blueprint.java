package mmorpg.core.field;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 건물 설계 도구 (2026-11-07 섬 맵): 정해진 방향 (앞 = 남쪽, 왼쪽 위 = 0,0) 으로 상자를 쌓고, 지을 때 자리 · 방향 (남 · 서 · 북 · 동 — 시계 방향
 * 4분의 1 바퀴씩) 으로 돌려 세계 좌표의 상자 목록이 됨 (블록의 방향 상태 — facing · axis · 울타리 이음 · 문 — 도 함께 돎).
 * 블록 글자에 "|" 로 여럿을 적으면 칸마다 고정된 무작위로 하나 (이끼 낀 돌 벽돌 섞기 등).
 */
public final class Blueprint {
    /** 세계 좌표 상자 하나 */
    public record Box(int x1, int y1, int z1, int x2, int y2, int z2, String block) {}

    final List<Box> boxes = new ArrayList<>();
    /** 자리표 (NPC 자리 · 이동 지점 등 — 세계 좌표 · 바라보는 쪽) */
    final List<Mark> marks = new ArrayList<>();

    public record Mark(String id, double x, double y, double z, String facing) {}

    private final int ox;
    private final int oy;
    private final int oz;
    private final int turns;

    /**
     * @param ox 설계의 (0, 0, 0) 이 놓일 세계 x
     * @param facing 앞 (문) 이 볼 쪽 — south · west · north · east
     */
    public Blueprint(int ox, int oy, int oz, String facing) {
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.turns = switch (facing) {
            case "west" -> 1;
            case "north" -> 2;
            case "east" -> 3;
            default -> 0;
        };
    }

    public List<Box> boxes() {
        return boxes;
    }

    public List<Mark> marks() {
        return marks;
    }

    // ------------------------------------------------------------------ 돌리기

    private int wx(int x, int z) {
        return ox + switch (turns) {
            case 1 -> -z;
            case 2 -> -x;
            case 3 -> z;
            default -> x;
        };
    }

    private int wz(int x, int z) {
        return oz + switch (turns) {
            case 1 -> x;
            case 2 -> -z;
            case 3 -> -x;
            default -> z;
        };
    }

    private static final String[] DIRS = {"north", "east", "south", "west"};

    private static String turnDir(String d, int turns) {
        for (int i = 0; i < 4; i++) if (DIRS[i].equals(d)) return DIRS[(i + turns) % 4];
        return d;
    }

    /** 블록 글자의 방향 상태를 돌림 */
    static String rotate(String block, int turns) {
        if (turns == 0 || block.indexOf('[') < 0) return block;
        int i = block.indexOf('[');
        String name = block.substring(0, i);
        String[] kvs = block.substring(i + 1, block.length() - 1).split(",");
        StringBuilder sb = new StringBuilder(name).append('[');
        for (int k = 0; k < kvs.length; k++) {
            String kv = kvs[k];
            int e = kv.indexOf('=');
            String key = kv.substring(0, e);
            String val = kv.substring(e + 1);
            if (key.equals("facing") || key.equals("horizontal_facing")) val = turnDir(val, turns);
            else if (key.equals("axis") && turns % 2 == 1) val = val.equals("x") ? "z" : val.equals("z") ? "x" : val;
            else if (key.equals("north") || key.equals("east") || key.equals("south") || key.equals("west")) key = turnDir(key, turns);
            else if (key.equals("rotation")) val = String.valueOf((Integer.parseInt(val) + turns * 4) % 16);
            if (k > 0) sb.append(',');
            sb.append(key).append('=').append(val);
        }
        return sb.append(']').toString();
    }

    // ------------------------------------------------------------------ 쌓기 (설계 좌표)

    public Blueprint fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        int ax = wx(x1, z1);
        int az = wz(x1, z1);
        int bx = wx(x2, z2);
        int bz = wz(x2, z2);
        String b = block;
        if (b.indexOf('|') < 0) b = rotate(b, turns);
        else {
            String[] parts = b.split("\\|");
            for (int i = 0; i < parts.length; i++) parts[i] = rotate(parts[i], turns);
            b = String.join("|", parts);
        }
        boxes.add(new Box(Math.min(ax, bx), oy + Math.min(y1, y2), Math.min(az, bz), Math.max(ax, bx), oy + Math.max(y1, y2), Math.max(az, bz), b));
        return this;
    }

    public Blueprint set(int x, int y, int z, String block) {
        return fill(x, y, z, x, y, z, block);
    }

    public Blueprint air(int x1, int y1, int z1, int x2, int y2, int z2) {
        return fill(x1, y1, z1, x2, y2, z2, "minecraft:air");
    }

    /** 벽 네 면 (속은 그대로) */
    public Blueprint walls(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        fill(x1, y1, z1, x2, y2, z1, block);
        fill(x1, y1, z2, x2, y2, z2, block);
        fill(x1, y1, z1, x1, y2, z2, block);
        fill(x2, y1, z1, x2, y2, z2, block);
        return this;
    }

    /** 자리표 (설계 좌표 · 바라보는 쪽 — 설계 방향 기준) */
    public Blueprint mark(String id, double x, double y, double z, String facing) {
        // 칸 가운데 기준으로 돌림 (칸 (bx, bz) 은 [bx, bx + 1) — 돌린 칸의 같은 자리)
        double px = x - 0.5;
        double pz = z - 0.5;
        double wxd = ox + 0.5 + switch (turns) {
            case 1 -> -pz;
            case 2 -> -px;
            case 3 -> pz;
            default -> px;
        };
        double wzd = oz + 0.5 + switch (turns) {
            case 1 -> px;
            case 2 -> -pz;
            case 3 -> -px;
            default -> pz;
        };
        marks.add(new Mark(id, wxd, oy + y, wzd, turnDir(facing, turns)));
        return this;
    }

    // ------------------------------------------------------------------ 조각

    /** 설계를 조각 하나로 (상자를 차례대로 — 뒤의 상자가 앞을 덮음) · 문은 뺌 · 울타리 · 판유리 · 담은 이웃에 맞게 이음 */
    public FieldBuild.Piece piece(String name) {
        return new Ops(name, merge(connect(noDoors(boxes))));
    }

    // ------------------------------------------------------------------ 2026-12-22 문 빼기 · 이음 (사용자 "울타리나 창문판 같은거는 맵에 들어가면 이상하게 블록으로
    // 되어 있더라 그리고 문을 없앨거임 문이 있으니깐 플레이어들이 장난 칠거 같음")

    /** 문 (나무 · 쇠 — 덫문은 그대로) 을 빈칸으로: 문간은 트인 채 */
    static List<Box> noDoors(List<Box> in) {
        List<Box> out = null;
        for (int i = 0; i < in.size(); i++) {
            Box b = in.get(i);
            if (!isDoor(b.block())) {
                if (out != null) out.add(b);
                continue;
            }
            if (out == null) out = new ArrayList<>(in.subList(0, i));
            out.add(new Box(b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), "minecraft:air"));
        }
        return out == null ? in : out;
    }

    static boolean isDoor(String block) {
        String n = name(block);
        return n.endsWith("_door") && !n.endsWith("trapdoor");
    }

    /** 블록 글자의 이름 (상태 · "|" 앞) */
    static String name(String block) {
        int i = block.indexOf('[');
        int j = block.indexOf('|');
        int e = block.length();
        if (i >= 0) e = Math.min(e, i);
        if (j >= 0) e = Math.min(e, j);
        return block.substring(0, e);
    }

    /** 놓을 때 "|" 에서 고르는 것과 같은 하나 (Ops.column 과 같은 식) */
    static String pick(String block, int x, int y, int z) {
        if (block.indexOf('|') < 0) return block;
        String[] parts = block.split("\\|");
        return parts[(int) (FieldNoise.hash(x, y * 31L + z, 11) * parts.length)];
    }

    /** 이어지는 블록 갈래: 0 아님 · 1 울타리 (나무) · 2 울타리 (지옥 벽돌) · 3 판유리 · 쇠창살 · 4 담 · 5 계단 (모서리 모양) */
    static int family(String block) {
        String n = name(block);
        if (n.endsWith("_fence")) return n.endsWith("nether_brick_fence") ? 2 : 1;
        if (n.endsWith("glass_pane") || n.equals("minecraft:iron_bars")) return 3;
        if (n.endsWith("_wall")) return 4;
        if (n.endsWith("_stairs")) return 5;
        return 0;
    }

    /** 블록 글자의 상태 값 하나 (없으면 기본) */
    static String prop(String block, String key, String def) {
        int i = block.indexOf('[');
        if (i < 0) return def;
        for (String kv : block.substring(i + 1, block.length() - 1).split(",")) {
            int e = kv.indexOf('=');
            if (e > 0 && kv.substring(0, e).equals(key)) return kv.substring(e + 1);
        }
        return def;
    }

    private static final String[] DIRS_CCW = {"north", "west", "south", "east"};

    /** 방향을 위에서 보아 반시계로 (바닐라 Direction.getCounterClockWise) */
    static String ccw(String d) {
        for (int i = 0; i < 4; i++) if (DIRS_CCW[i].equals(d)) return DIRS_CCW[(i + 1) % 4];
        return d;
    }

    static int dx(String d) {
        return d.equals("east") ? 1 : d.equals("west") ? -1 : 0;
    }

    static int dz(String d) {
        return d.equals("south") ? 1 : d.equals("north") ? -1 : 0;
    }

    static String opposite(String d) {
        return switch (d) {
            case "north" -> "south";
            case "south" -> "north";
            case "east" -> "west";
            default -> "east";
        };
    }

    static boolean sameAxis(String a, String b) {
        return dx(a) != 0 && dx(b) != 0 || dz(a) != 0 && dz(b) != 0;
    }

    /** 계단 모서리 모양 (바닐라 StairBlock.getStairsShape 와 같은 셈 — 이 조각 안의 이웃으로) */
    static String stairShaped(String self, java.util.function.BiFunction<Integer, Integer, String> near) {
        String f = prop(self, "facing", "north");
        String h = prop(self, "half", "bottom");
        String shape = "straight";
        String front = near.apply(dx(f), dz(f));
        if (front != null && family(front) == 5 && prop(front, "half", "bottom").equals(h)) {
            String ff = prop(front, "facing", "north");
            if (!sameAxis(ff, f) && canTake(self, near, opposite(ff))) shape = ff.equals(ccw(f)) ? "outer_left" : "outer_right";
        }
        if (shape.equals("straight")) {
            String back = near.apply(-dx(f), -dz(f));
            if (back != null && family(back) == 5 && prop(back, "half", "bottom").equals(h)) {
                String bf = prop(back, "facing", "north");
                if (!sameAxis(bf, f) && canTake(self, near, bf)) shape = bf.equals(ccw(f)) ? "inner_left" : "inner_right";
            }
        }
        return name(self) + "[facing=" + f + ",half=" + h + ",shape=" + shape + ",waterlogged=false]";
    }

    static boolean canTake(String self, java.util.function.BiFunction<Integer, Integer, String> near, String face) {
        String n = near.apply(dx(face), dz(face));
        return n == null || family(n) != 5 || !prop(n, "facing", "north").equals(prop(self, "facing", "north")) || !prop(n, "half", "bottom").equals(prop(self, "half", "bottom"));
    }

    private static final String[] NOT_FULL = {"air", "slab", "stairs", "fence", "pane", "_bars", "door", "button", "pressure_plate", "sign", "banner", "torch",
        "lantern", "chain", "carpet", "rail", "flower", "sapling", "grass", "fern", "vine", "ladder", "lever", "candle", "cake", "pot", "head", "skull", "_bed",
        "campfire", "anvil", "grindstone", "lectern", "enchanting_table", "brewing_stand", "hopper", "scaffolding", "leaves", "cluster", "_bud", "end_rod",
        "lightning_rod", "bell", "chest", "water", "lava", "cobweb", "lichen", "azalea", "dripleaf", "pickle", "kelp", "seagrass", "cactus", "bamboo", "dead_bush",
        "sugar_cane", "berry", "lily_pad", "roots", "dripstone", "repeater", "comparator", "detector", "redstone_wire", "tripwire", "stonecutter", "snow[", "frame",
        "tulip", "poppy", "dandelion", "orchid", "allium", "bluet", "daisy", "cornflower", "lily_of", "rose", "peony", "lilac", "sunflower", "wither_rose",
        "spore", "propagule", "petals", "egg", "conduit", "fan", "_coral", "big_dripleaf", "barrier", "structure_void", "moss_carpet", "grindstone",
        "pointed_dripstone", "heavy_core"};

    /** 옆면이 꽉 찬 블록인지 (울타리 · 판유리 · 담이 붙는 곳 — 이름으로 어림) */
    static boolean full(String block) {
        String n = name(block).replace("minecraft:", "");
        if (n.endsWith("_wall") || n.equals("snow") || n.equals("light") || n.equals("grindstone") || n.equals("pointed_dripstone")) return false;
        if (n.equals("shroomlight") || n.equals("jack_o_lantern")) return true;
        if (n.endsWith("_block") || n.endsWith("_bricks") || n.endsWith("_planks") || n.endsWith("_log") || n.endsWith("_wood") || n.endsWith("stone")) return !n.contains("pressure");
        if (n.endsWith("_light") || n.equals("sea_lantern") || n.endsWith("froglight") || n.equals("redstone_lamp")) return true;
        for (String k : NOT_FULL) if (n.contains(k)) return false;
        return true;
    }

    /** 울타리가 붙지 않는 꽉 찬 블록 (바닐라 FenceBlock 의 예외 — 잎 · 호박 · 수박 · 장벽 · 셜커 상자) */
    static boolean fenceException(String block) {
        String n = name(block);
        return n.contains("leaves") || n.contains("pumpkin") || n.contains("jack_o") || n.endsWith("melon") || n.contains("shulker_box") || n.endsWith("barrier");
    }

    /** this 갈래 (f) 가 이웃 블록 (nb) 쪽으로 이어지는지 */
    static boolean joins(int f, String nb) {
        if (nb == null) return false;
        int g = family(nb);
        String n = name(nb);
        if (n.endsWith("_fence_gate")) return f == 1 || f == 2 || f == 4;
        if (f == 1) return g == 1 || g == 0 && full(nb) && !fenceException(nb);
        if (f == 2) return g == 2 || g == 0 && full(nb) && !fenceException(nb);
        if (f == 3) return g == 3 || g == 4 || g == 0 && full(nb);
        if (f == 4) return g == 3 || g == 4 || g == 0 && full(nb);
        return false;
    }

    /** 이음 상태를 넣은 블록 글자 (울타리 · 판유리 · 담) */
    static String shaped(String self, String n, String e, String s, String w, String up) {
        int f = family(self);
        boolean jn = joins(f, n);
        boolean je = joins(f, e);
        boolean js = joins(f, s);
        boolean jw = joins(f, w);
        String base = name(self);
        if (f != 4) return base + "[east=" + je + ",north=" + jn + ",south=" + js + ",waterlogged=false,west=" + jw + "]";
        boolean tall = up != null && (full(up) || family(up) == 4);
        String side = tall ? "tall" : "low";
        boolean straight = (jn && js && !je && !jw) || (je && jw && !jn && !js);
        boolean post = !straight || up != null && !full(up) && !name(up).equals("minecraft:air") && family(up) != 4;
        return base + "[east=" + (je ? side : "none") + ",north=" + (jn ? side : "none") + ",south=" + (js ? side : "none") + ",up=" + post
                + ",waterlogged=false,west=" + (jw ? side : "none") + "]";
    }

    /**
     * 울타리 · 판유리 · 쇠창살 · 담을 이 조각 안의 이웃에 맞게 이음 · 계단은 모서리 모양 (안 · 바깥 귀): 세계를 만들 때 놓은 블록은 바닐라가 이웃 모양을 다시 맞추지
     * 않아 (구조물 틀은 저장된 상태를 그대로 씀) 기둥만 서 있고 지붕 귀가 곧은 계단이었음. 상자마다 맨 위 (가장 뒤) 블록을 찾아 칸 하나짜리 상자로 뒤에 덧붙임 (곧은
     * 계단은 그대로). 조각 밖 (땅 · 다른 조각) 은 잇지 않음.
     */
    static List<Box> connect(List<Box> in) {
        boolean any = false;
        for (Box b : in) {
            if (family(b.block()) != 0) {
                any = true;
                break;
            }
        }
        if (!any) return in;
        java.util.HashMap<Long, java.util.ArrayList<Integer>> idx = new java.util.HashMap<>();
        for (int i = 0; i < in.size(); i++) {
            Box b = in.get(i);
            for (int bx = b.x1() >> 3; bx <= b.x2() >> 3; bx++) {
                for (int bz = b.z1() >> 3; bz <= b.z2() >> 3; bz++) idx.computeIfAbsent(((long) bx << 32) ^ (bz & 0xffffffffL), k -> new java.util.ArrayList<>()).add(i);
            }
        }
        List<Box> extra = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            Box b = in.get(i);
            if (family(b.block()) == 0) continue;
            long cells = (long) (b.x2() - b.x1() + 1) * (b.y2() - b.y1() + 1) * (b.z2() - b.z1() + 1);
            if (cells > 20000) continue;
            for (int x = b.x1(); x <= b.x2(); x++) {
                for (int y = b.y1(); y <= b.y2(); y++) {
                    for (int z = b.z1(); z <= b.z2(); z++) {
                        if (top(idx, in, x, y, z) != i) continue;
                        String self = pick(b.block(), x, y, z);
                        int fam = family(self);
                        if (fam == 0) continue;
                        String out;
                        if (fam == 5) {
                            final int cx = x;
                            final int cy = y;
                            final int cz = z;
                            out = stairShaped(self, (ddx, ddz) -> at(idx, in, cx + ddx, cy, cz + ddz));
                            if (out.contains("shape=straight")) continue;
                        } else {
                            out = shaped(self, at(idx, in, x, y, z - 1), at(idx, in, x + 1, y, z), at(idx, in, x, y, z + 1), at(idx, in, x - 1, y, z), at(idx, in, x, y + 1, z));
                        }
                        extra.add(new Box(x, y, z, x, y, z, out));
                    }
                }
            }
        }
        if (extra.isEmpty()) return in;
        List<Box> out = new ArrayList<>(in.size() + extra.size());
        out.addAll(in);
        out.addAll(extra);
        return out;
    }

    /** 그 칸을 덮는 가장 뒤 상자의 차례 (없으면 −1) */
    static int top(java.util.Map<Long, java.util.ArrayList<Integer>> idx, List<Box> in, int x, int y, int z) {
        java.util.ArrayList<Integer> l = idx.get(((long) (x >> 3) << 32) ^ ((z >> 3) & 0xffffffffL));
        if (l == null) return -1;
        for (int k = l.size() - 1; k >= 0; k--) {
            Box b = in.get(l.get(k));
            if (x >= b.x1() && x <= b.x2() && y >= b.y1() && y <= b.y2() && z >= b.z1() && z <= b.z2()) return l.get(k);
        }
        return -1;
    }

    /** 그 칸에 놓이는 블록 (이 조각 안 — 없으면 null) */
    static String at(java.util.Map<Long, java.util.ArrayList<Integer>> idx, List<Box> in, int x, int y, int z) {
        int i = top(idx, in, x, y, z);
        return i < 0 ? null : pick(in.get(i).block(), x, y, z);
    }

    /**
     * 2026-11-29 상자 줄이기 (섬마다 꾸밈 — 잎 · 바위를 칸마다 놓아 상자가 백만 개 넘음): 차례가 이웃한 두 상자가 같은 블록이고 합치면 꼭 상자 하나가 되면 (한 축으로
     * 맞붙고 다른 두 축이 같음 · 한쪽이 다른 쪽을 품음) 하나로. 사이에 다른 상자가 없으니 놓이는 블록은 그대로.
     */
    static List<Box> merge(List<Box> in) {
        List<Box> out = new ArrayList<>(in.size());
        for (Box b : in) {
            if (!out.isEmpty()) {
                Box m = join(out.get(out.size() - 1), b);
                if (m != null) {
                    out.set(out.size() - 1, m);
                    continue;
                }
            }
            out.add(b);
        }
        return List.copyOf(out);
    }

    static Box join(Box a, Box b) {
        if (!a.block().equals(b.block())) return null;
        boolean sx = a.x1() == b.x1() && a.x2() == b.x2();
        boolean sy = a.y1() == b.y1() && a.y2() == b.y2();
        boolean sz = a.z1() == b.z1() && a.z2() == b.z2();
        if (sy && sz && (b.x1() == a.x2() + 1 || a.x1() == b.x2() + 1)) return new Box(Math.min(a.x1(), b.x1()), a.y1(), a.z1(), Math.max(a.x2(), b.x2()), a.y2(), a.z2(), a.block());
        if (sx && sz && (b.y1() == a.y2() + 1 || a.y1() == b.y2() + 1)) return new Box(a.x1(), Math.min(a.y1(), b.y1()), a.z1(), a.x2(), Math.max(a.y2(), b.y2()), a.z2(), a.block());
        if (sx && sy && (b.z1() == a.z2() + 1 || a.z1() == b.z2() + 1)) return new Box(a.x1(), a.y1(), Math.min(a.z1(), b.z1()), a.x2(), a.y2(), Math.max(a.z2(), b.z2()), a.block());
        if (inside(a, b)) return b;
        if (inside(b, a)) return a;
        return null;
    }

    /** a 가 b 안에 */
    static boolean inside(Box a, Box b) {
        return a.x1() >= b.x1() && a.x2() <= b.x2() && a.y1() >= b.y1() && a.y2() <= b.y2() && a.z1() >= b.z1() && a.z2() <= b.z2();
    }

    /** 상자 목록 조각 */
    public static final class Ops implements FieldBuild.Piece {
        final String name;
        final List<Box> boxes;
        final int minX;
        final int maxX;
        final int minZ;
        final int maxZ;
        /**
         * 2026-12-28 놓지 않는 칸 (FieldResolve — 같은 마을 · 거점의 앞 건물 블록 자리: 뒤 건물의 공기 · 블록이 앞 건물 벽 · 지붕을 뚫지 않게).
         * 칸 키 = {@link #voxel}. null = 없음
         */
        final java.util.Set<Long> mask;

        Ops(String name, List<Box> boxes) {
            this(name, boxes, null);
        }

        Ops(String name, List<Box> boxes, java.util.Set<Long> mask) {
            this.name = name;
            this.boxes = boxes;
            this.mask = mask == null || mask.isEmpty() ? null : mask;
            int a = Integer.MAX_VALUE;
            int b = Integer.MIN_VALUE;
            int c = Integer.MAX_VALUE;
            int d = Integer.MIN_VALUE;
            for (Box x : boxes) {
                a = Math.min(a, x.x1());
                b = Math.max(b, x.x2());
                c = Math.min(c, x.z1());
                d = Math.max(d, x.z2());
            }
            minX = a;
            maxX = b;
            minZ = c;
            maxZ = d;
        }

        public String name() {
            return name;
        }

        public List<Box> boxes() {
            return boxes;
        }

        /** 놓지 않는 칸 수 (시험) */
        public int masked() {
            return mask == null ? 0 : mask.size();
        }

        /** 이 칸들을 빼고 놓는 같은 조각 */
        Ops withMask(java.util.Set<Long> more) {
            if (more == null || more.isEmpty()) return this;
            java.util.Set<Long> m = new java.util.HashSet<>(more);
            if (mask != null) m.addAll(mask);
            return new Ops(name, boxes, m);
        }

        /** 칸 키 (x · y · z — 각 21비트) */
        static long voxel(int x, int y, int z) {
            return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
        }

        @Override
        public int minX() {
            return minX;
        }

        @Override
        public int maxX() {
            return maxX;
        }

        @Override
        public int minZ() {
            return minZ;
        }

        @Override
        public int maxZ() {
            return maxZ;
        }

        @Override
        public void column(int x, int z, FieldTerrain.Column ground, FieldBuild.Out out) {
            if (mask != null) {
                FieldBuild.Out real = out;
                out = (y, blk) -> {
                    if (!mask.contains(voxel(x, y, z))) real.set(y, blk);
                };
            }
            for (Box b : boxes) {
                if (x < b.x1() || x > b.x2() || z < b.z1() || z > b.z2()) continue;
                String block = b.block();
                if (block.indexOf('|') < 0) {
                    for (int y = b.y1(); y <= b.y2(); y++) out.set(y, block);
                } else {
                    String[] parts = block.split("\\|");
                    for (int y = b.y1(); y <= b.y2(); y++) out.set(y, parts[(int) (FieldNoise.hash(x, y * 31L + z, 11) * parts.length)]);
                }
            }
        }
    }

    /** 바닥 높이 맞춤용: 상자들의 블록 이름 세기 (시험) */
    public static Map<String, Integer> count(List<Box> boxes) {
        Map<String, Integer> m = new java.util.TreeMap<>();
        for (Box b : boxes) {
            long v = (long) (b.x2() - b.x1() + 1) * (b.y2() - b.y1() + 1) * (b.z2() - b.z1() + 1);
            m.merge(b.block(), (int) Math.min(Integer.MAX_VALUE, v), Integer::sum);
        }
        return m;
    }
}
