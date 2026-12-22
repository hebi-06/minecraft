package mmorpg.core;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import mmorpg.core.field.FieldBuild;
import mmorpg.core.field.FieldNoise;
import mmorpg.core.field.FieldTerrain;
import mmorpg.core.field.FieldPlan;

/**
 * 2026-11-28 짓는 것 미리 보기 (개발용 — 게임 없이): 지형 + 조각 (FieldBuild) 을 칸으로 쌓아 비스듬한 입체 그림 (남동 · 남서 · 북동 · 북서에서 내려다봄).
 * 사용: java … BuildPreview 출력.png x0 z0 x1 z1 y0 [칸 크기 px] [쪽 se|sw|ne|nw]
 */
public final class BuildPreview {
    private BuildPreview() {}

    static final Map<String, Color> CACHE = new HashMap<>();
    /** 미리 보기에 더할 조각 (게임 쪽 설계를 흉내 낸 것 — 시험 도구용) */
    public static final java.util.List<FieldBuild.Piece> EXTRA = new java.util.ArrayList<>();

    static Color color(String b) {
        return CACHE.computeIfAbsent(b, BuildPreview::pick);
    }

    private static Color pick(String b) {
        String n = b.replace("minecraft:", "");
        int i = n.indexOf('[');
        if (i >= 0) n = n.substring(0, i);
        if (n.equals("air")) return null;
        if (n.equals("bricks") || n.startsWith("brick_")) return new Color(150, 74, 58);
        String[][] map = {
            {"dark_prismarine", "52,92,76"}, {"prismarine_brick", "92,160,150"}, {"prismarine", "100,160,150"}, {"blue_concrete", "44,46,143"},
            {"white_concrete", "207,213,214"}, {"light_blue_concrete", "36,137,199"}, {"cyan_concrete", "21,119,136"}, {"purple_concrete", "100,31,156"},
            {"magenta_concrete", "169,48,159"}, {"yellow_concrete", "240,175,21"}, {"orange_concrete", "224,97,1"}, {"lime_concrete", "94,168,24"},
            {"green_concrete", "73,91,36"}, {"pink_concrete", "213,101,142"}, {"gray_concrete", "54,57,61"}, {"purpur", "169,125,169"},
            {"end_stone", "219,222,158"}, {"sea_lantern", "172,199,190"}, {"pearlescent_froglight", "236,205,226"}, {"amethyst_cluster", "170,120,220"}, {"soul_lantern", "90,200,210"}, {"end_rod", "240,236,226"}, {"crimson", "110,40,60"}, {"purple_stained_glass", "127,63,178"},
            {"magenta_stained_glass", "178,76,216"}, {"blue_stained_glass", "51,76,178"}, {"yellow_stained_glass", "229,229,51"},
            {"purple_wool", "122,42,172"}, {"magenta_wool", "190,68,180"}, {"pink_wool", "237,141,172"}, {"lime_wool", "112,185,25"},
            {"cyan_wool", "21,137,145"}, {"purple_carpet", "122,42,172"}, {"blue_carpet", "50,70,170"}, {"melon", "110,150,40"}, {"cake", "240,230,220"},
            {"lectern", "150,110,60"}, {"enchanting", "160,40,40"}, {"brewing", "120,110,90"}, {"white_wall_banner", "240,240,240"},
            {"purple_wall_banner", "122,42,172"}, {"cyan_wall_banner", "21,137,145"}, {"green_wall_banner", "84,110,28"}, {"cartography", "120,90,60"},
            {"red_nether_brick", "90,20,24"}, {"nether_brick", "48,24,28"}, {"mud_brick", "137,104,79"}, {"decorated_pot", "150,80,60"},
            {"red_wool_slab", "170,40,40"}, {"blue_wool_slab", "50,70,170"}, {"green_wool_slab", "84,110,28"}, {"yellow_wall_banner", "248,198,40"},
            {"orange_wall_banner", "240,118,20"}, {"blue_wall_banner", "50,70,170"}, {"red_wall_banner", "170,40,40"}, {"light_blue_wall_banner", "58,175,217"},
            {"azure_bluet", "220,230,240"}, {"brown_carpet", "114,72,40"}, {"red_carpet", "170,40,40"}, {"birch_", "200,180,120"},
            {"pale_oak_leaves", "150,160,150"}, {"pale_hanging_moss", "170,176,170"}, {"pale_moss", "160,168,160"}, {"pale_oak", "222,214,212"}, {"spruce_leaves", "48,84,52"}, {"birch_leaves", "112,150,74"}, {"jungle_leaves", "58,140,40"},
            {"mangrove_leaves", "74,118,40"}, {"flowering_azalea", "120,140,70"}, {"azalea_leaves", "84,128,52"}, {"oak_leaves", "72,124,44"},
            {"vine", "58,108,30"}, {"large_fern", "70,130,50"}, {"fern", "70,130,50"}, {"cactus", "60,130,50"}, {"dead_bush", "130,100,60"},
            {"jack_o", "230,150,40"}, {"pumpkin", "220,130,30"}, {"bamboo", "110,170,50"}, {"red_sandstone", "182,98,42"}, {"red_sand", "190,102,42"},
            {"orange_terracotta", "162,84,38"}, {"brown_terracotta", "77,51,36"}, {"red_terracotta", "143,61,46"}, {"terracotta", "152,94,67"},
            {"magma", "150,62,20"}, {"lava", "236,104,20"}, {"cobweb", "225,225,225"}, {"birch_log", "216,214,204"}, {"jungle_log", "88,68,38"},
            {"bee_nest", "200,160,60"}, {"farmland", "96,66,40"}, {"carrots", "100,170,60"}, {"potatoes", "100,170,60"}, {"wheat", "180,170,70"},
            {"beetroots", "100,150,60"}, {"composter", "110,80,50"}, {"quartz", "236,230,222"}, {"poppy", "200,40,40"}, {"cornflower", "70,100,220"},
            {"dandelion", "240,220,40"}, {"oxeye", "230,230,220"}, {"blue_orchid", "40,160,220"}, {"chest", "150,110,50"}, {"furnace", "110,110,110"},
            {"orange_wool", "240,118,20"}, {"yellow_wool", "248,198,40"}, {"brown_wool", "114,72,40"}, {"green_wool", "84,110,28"},
            {"light_blue_wool", "58,175,217"}, {"light_gray_wool", "142,142,134"}, {"white", "236,236,236"}, {"sea_pickle", "100,120,40"},
            {"soul_lantern", "120,230,240"}, {"soul_campfire", "90,210,230"}, {"soul_fire", "80,220,240"}, {"soul_wall_torch", "120,230,240"},
            {"soul_soil", "84,64,52"}, {"soul_sand", "92,72,58"}, {"bone_block", "226,222,200"}, {"skull", "200,200,190"},
            {"basalt", "80,80,86"}, {"gilded_blackstone", "120,90,40"}, {"raw_gold", "220,160,60"}, {"black_wool", "28,28,32"},
            {"tuff", "108,110,102"}, {"cobbled_deepslate", "78,78,82"}, {"polished_deepslate", "72,72,76"}, {"cracked_deepslate", "64,64,68"},
            {"blue_ice", "116,168,252"}, {"packed_ice", "140,180,240"}, {"snow", "248,250,252"}, {"ice", "150,190,250"},
            {"light_blue_stained_glass", "120,180,230"}, {"cyan_stained_glass", "60,150,160"}, {"iron_bars", "110,110,110"},
            {"polished_diorite", "200,200,200"}, {"diorite", "200,200,200"}, {"sculk", "20,40,50"}, {"crying_obsidian", "60,20,110"},
            {"obsidian", "20,14,30"}, {"amethyst", "150,100,210"}, {"warped_wart", "20,150,140"}, {"warped", "40,110,110"}, {"shroomlight", "240,160,80"},
            {"nylium", "40,120,110"}, {"rooted_dirt", "130,96,70"}, {"moss", "90,120,50"}, {"candle", "240,240,220"},
            {"red_concrete", "182,36,32"}, {"black_concrete", "20,20,24"}, {"polished_blackstone", "48,42,50"}, {"blackstone", "48,42,50"},
            {"oxidized", "80,160,140"}, {"weathered", "105,150,110"}, {"copper", "190,110,80"}, {"lightning_rod", "200,120,80"},
            {"gravel", "135,128,124"}, {"mossy", "100,120,90"}, {"stone_brick", "122,122,122"}, {"chiseled_stone", "118,118,118"}, {"andesite", "140,140,138"},
            {"white_terracotta", "214,184,168"}, {"deepslate_tile", "58,58,64"}, {"deepslate", "70,70,76"}, {"stripped_dark_oak", "92,68,44"},
            {"dark_oak", "66,44,24"}, {"spruce", "112,82,52"}, {"mangrove", "120,50,44"}, {"oak", "160,130,80"}, {"hay", "205,170,50"},
            {"cherry_leaves", "240,172,204"}, {"cherry_log", "66,36,44"}, {"pink_petals", "240,160,200"}, {"lantern", "255,205,90"},
            {"gold", "250,214,64"}, {"lapis", "36,66,170"}, {"glazed_terracotta", "64,176,206"}, {"cut_sandstone", "222,206,152"},
            {"chiseled_sandstone", "214,196,138"}, {"sandstone", "228,214,166"}, {"iron_chain", "60,62,72"}, {"banner", "245,245,245"},
            {"white_wool", "240,240,240"}, {"red_wool", "170,40,40"}, {"blue_wool", "50,70,170"}, {"bell", "230,190,60"}, {"end_rod", "250,250,240"},
            {"pressure_plate", "240,210,80"}, {"water", "60,100,200"}, {"mud", "84,66,58"}, {"packed_mud", "140,104,76"}, {"dirt_path", "150,124,80"},
            {"coarse_dirt", "120,86,60"}, {"dirt", "128,92,62"}, {"grass", "92,150,62"}, {"cauldron", "60,60,64"}, {"lodestone", "120,120,130"},
            {"barrel", "120,88,52"}, {"ladder", "130,100,60"}, {"door", "110,80,50"}, {"trapdoor", "120,90,55"}, {"glass", "200,220,230"},
            {"campfire", "200,90,40"}, {"bookshelf", "120,80,50"}, {"bed", "170,40,40"}, {"crafting", "140,100,60"}, {"torch", "255,220,120"},
            {"wall", "150,150,150"}, {"calcite", "226,224,218"}, {"stone", "125,125,125"}, {"podzol", "100,70,40"}, {"sand", "220,206,160"}
        };
        for (String[] m : map) {
            if (n.contains(m[0])) {
                String[] c = m[1].split(",");
                return new Color(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
            }
        }
        if (UNKNOWN.add(n)) System.err.println("preview: no color for " + n);
        return new Color(255, 0, 255);
    }

    static final java.util.Set<String> UNKNOWN = new java.util.HashSet<>();

    static String surface(FieldTerrain.Surface s) {
        return switch (s) {
            case GRASS -> "grass";
            case SAND -> "sand";
            case SANDSTONE -> "sandstone";
            case GRAVEL -> "gravel";
            case STONE -> "stone";
            case PODZOL -> "podzol";
            case MUD -> "mud";
            case COARSE -> "coarse_dirt";
            case PATH -> "dirt_path";
            case DIRT -> "dirt";
            case CALCITE -> "calcite";
            case BONE -> "bone_block";
            case SOUL -> "soul_soil";
            case BASALT -> "basalt";
            case SCULK -> "sculk";
            case OBSIDIAN -> "obsidian";
            case VOID -> "cobbled_deepslate";
            case VOID_DARK -> "tuff";
            case DEEPSLATE -> "polished_deepslate";
            case BLACKSTONE -> "blackstone";
            case SNOW -> "snow";
            default -> "stone";
        };
    }

    public static void main(String[] a) throws IOException {
        String out = a[0];
        int x0 = Integer.parseInt(a[1]);
        int z0 = Integer.parseInt(a[2]);
        int x1 = Integer.parseInt(a[3]);
        int z1 = Integer.parseInt(a[4]);
        int y0 = Integer.parseInt(a[5]);
        int px = a.length > 6 ? Integer.parseInt(a[6]) : 4;
        String side = a.length > 7 ? a[7] : "se";
        int H = 140;
        int W = x1 - x0 + 1;
        int D = z1 - z0 + 1;
        String[] vox = new String[W * D * H];
        FieldPlan plan = FieldPlan.get();
        FieldTerrain t = new FieldTerrain(plan);
        FieldBuild.Built built = FieldBuild.build(t);
        FieldTerrain.Column c = new FieldTerrain.Column();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                t.sample(x, z, c);
                int base = (x - x0) * D + (z - z0);
                for (int y = Math.max(y0, c.ground - 6); y <= c.ground && y < y0 + H; y++) vox[base * H + (y - y0)] = y == c.ground ? surface(c.top) : "stone";
                if (c.hasWater()) for (int y = c.ground + 1; y <= c.water && y < y0 + H; y++) if (y >= y0) vox[base * H + (y - y0)] = "water";
                if (c.floatTop > c.floatBottom) for (int y = Math.max(y0, c.floatBottom); y <= c.floatTop && y < y0 + H; y++) vox[base * H + (y - y0)] = "sandstone";
                final int fb = base;
                java.util.List<FieldBuild.Piece> all = new java.util.ArrayList<>(built.pieces());
                all.addAll(EXTRA);
                for (FieldBuild.Piece p : all) {
                    if (x < p.minX() || x > p.maxX() || z < p.minZ() || z > p.maxZ()) continue;
                    p.column(x, z, c, (y, b) -> {
                        if (y < y0 || y >= y0 + H) return;
                        String bb = b;
                        if (bb.indexOf('|') >= 0) {
                            String[] parts = bb.split("\\|");
                            bb = parts[(int) (FieldNoise.hash(fb, y, 3) * parts.length)];
                        }
                        vox[fb * H + (y - y0)] = bb.equals("minecraft:air") ? null : bb;
                    });
                }
            }
        }
        // 비스듬한 그림: 보는 쪽 (sx, sz) — se 이면 +x · +z 쪽에서
        int sx = side.contains("e") ? 1 : -1;
        int sz = side.startsWith("s") ? 1 : -1;
        double cs = Math.cos(Math.toRadians(30));
        double sn = 0.5;
        int imgW = (int) ((W + D) * cs * px) + 40;
        int imgH = (int) ((W + D) * sn * px + H * px) + 40;
        BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(new Color(150, 190, 230));
        g.fillRect(0, 0, imgW, imgH);
        // 화면 자리: u = (a − b) · cs, v = (a + b) · sn − y — a · b = 보는 쪽으로 커지는 좌표
        int maxS = W + D;
        for (int s = 0; s <= maxS; s++) {
            for (int ia = 0; ia < W; ia++) {
                int ib = s - ia;
                if (ib < 0 || ib >= D) continue;
                int xi = sx > 0 ? ia : W - 1 - ia;
                int zi = sz > 0 ? ib : D - 1 - ib;
                int base = xi * D + zi;
                for (int yi = 0; yi < H; yi++) {
                    String b = vox[base * H + yi];
                    if (b == null) continue;
                    boolean topOpen = yi + 1 >= H || vox[base * H + yi + 1] == null;
                    int nxi = xi + sx;
                    int nzi = zi + sz;
                    boolean aOpen = nxi < 0 || nxi >= W || vox[(nxi * D + zi) * H + yi] == null;
                    boolean bOpen = nzi < 0 || nzi >= D || vox[(xi * D + nzi) * H + yi] == null;
                    if (!topOpen && !aOpen && !bOpen) continue;
                    Color col = color(b);
                    if (col == null) continue;
                    double u = (ia - ib) * cs * px + D * cs * px + 20;
                    double v = (ia + ib) * sn * px + (H - yi) * px + 20;
                    // 꼭짓점: 위 면 마름모 · 두 옆 면
                    int[] tx = {(int) u, (int) (u + cs * px), (int) u, (int) (u - cs * px)};
                    int[] ty = {(int) (v - 2 * sn * px), (int) (v - sn * px), (int) v, (int) (v - sn * px)};
                    // 위 면: (a, b) 칸의 위쪽 (a+1, b+1 쪽이 앞)
                    double ux = u;
                    double vy = v + sn * px;
                    int[] topX = {(int) ux, (int) (ux + cs * px), (int) ux, (int) (ux - cs * px)};
                    int[] topY = {(int) (vy - 2 * sn * px), (int) (vy - sn * px), (int) vy, (int) (vy - sn * px)};
                    g.setColor(shade(col, 1.0));
                    g.fillPolygon(new Polygon(topX, topY, 4));
                    // a 쪽 면 (오른쪽 아래)
                    int[] rX = {(int) (ux + cs * px), (int) (ux + cs * px), (int) ux, (int) ux};
                    int[] rY = {(int) (vy - sn * px), (int) (vy - sn * px + px), (int) (vy + px), (int) vy};
                    g.setColor(shade(col, 0.78));
                    g.fillPolygon(new Polygon(rX, rY, 4));
                    // b 쪽 면 (왼쪽 아래)
                    int[] lX = {(int) (ux - cs * px), (int) (ux - cs * px), (int) ux, (int) ux};
                    int[] lY = {(int) (vy - sn * px), (int) (vy - sn * px + px), (int) (vy + px), (int) vy};
                    g.setColor(shade(col, 0.62));
                    g.fillPolygon(new Polygon(lX, lY, 4));
                    if (tx.length == 0 || ty.length == 0) continue;
                }
            }
        }
        g.dispose();
        // 하늘만 있는 테두리를 잘라 냄
        int sky = new Color(150, 190, 230).getRGB();
        int minX = imgW;
        int minY = imgH;
        int maxX = 0;
        int maxY = 0;
        for (int yy = 0; yy < imgH; yy++) {
            for (int xx = 0; xx < imgW; xx++) {
                if (img.getRGB(xx, yy) == sky) continue;
                minX = Math.min(minX, xx);
                minY = Math.min(minY, yy);
                maxX = Math.max(maxX, xx);
                maxY = Math.max(maxY, yy);
            }
        }
        if (maxX > minX) img = img.getSubimage(Math.max(0, minX - 8), Math.max(0, minY - 8), Math.min(imgW, maxX + 8) - Math.max(0, minX - 8), Math.min(imgH, maxY + 8) - Math.max(0, minY - 8));
        ImageIO.write(img, "png", new File(out));
        System.out.println("build preview " + imgW + "x" + imgH + " → " + out);
    }

    static Color shade(Color c, double k) {
        return new Color((int) Math.min(255, c.getRed() * k), (int) Math.min(255, c.getGreen() * k), (int) Math.min(255, c.getBlue() * k));
    }
}
