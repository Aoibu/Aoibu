package net.aoibu.core.lobby;

import net.aoibu.core.util.Build;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.type.Leaves;

import java.util.List;
import java.util.Random;

/**
 * Builds the hub out of blocks: a big floating island with a fountain plaza, a crystal spire with a
 * parkour around it, seven pavilions (one per mode) with themed statues, giant letters and gardens.
 * Floor level is Y = 100; players stand at Y = 101.
 */
public final class HubBuilder {
    public static final int Y = 100;
    public static final int ISLAND_R = 58;
    public static final int PLAZA_R = 20;
    public static final int RING_R = 35;
    public static final int PAVILION_R = 7;
    /** Hills start at this distance and rise to the edge, so the hub sits in a green valley. */
    static final int HILLS_FROM = 46;
    public static final int SPIRE_TOP = 117;

    /** Pavilions clockwise from north-north-east. Low statues next to north keep the letters visible. */
    public static final List<String> LAYOUT = List.of("bedwars", "skywars", "duels", "smp", "eggwars", "skypvp", "boxpvp");
    static final java.util.Map<String, String> COLORS = java.util.Map.of("skywars", "LIME", "bedwars", "RED",
            "eggwars", "YELLOW", "duels", "ORANGE", "skypvp", "MAGENTA", "boxpvp", "LIGHT_BLUE", "smp", "GREEN");

    private final World w;
    private final Random r = new Random(2026);

    public HubBuilder(World w) {
        this.w = w;
    }

    /** Angle of pavilion i (0 = east, -90 = north). Half a step off north so the north side stays open. */
    static double angle(int i, int n) {
        return Math.toRadians(-90 + (360.0 / n) * (i + 0.5));
    }

    private void set(int x, int y, int z, Material m) {
        Build.set(w, x, y, z, m);
    }

    private Material get(int x, int y, int z) {
        return w.getBlockAt(x, y, z).getType();
    }

    private static Material mat(String color, String kind) {
        return Material.valueOf(color + "_" + kind);
    }

    public void build() {
        int modes = LAYOUT.size();
        island();
        floatingIslands();
        plaza();
        promenade();
        fountainAndSpire();
        for (int i = 0; i < modes; i++) {
            double a = angle(i, modes);
            path(a);
            pavilion(i, a);
        }
        statues(modes);
        letters();
        gardens(modes);
        Parkour.buildCourse(w);
    }

    // ------------------------------------------------------------------ terrain
    private void island() {
        int R = ISLAND_R;
        for (int dx = -R - 5; dx <= R + 5; dx++) {
            for (int dz = -R - 5; dz <= R + 5; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                double ang = Math.atan2(dz, dx);
                double edge = R + 3 * Math.sin(ang * 3) + 2 * Math.cos(ang * 5 + 1) + Math.sin(ang * 11) * 0.8;
                if (d > edge) continue;
                int depth = 3 + (int) ((edge - d) * 0.55) + r.nextInt(2);
                if (r.nextInt(40) == 0) depth += 3 + r.nextInt(6);
                int hill = hill(d, ang, edge);
                for (int i = -hill; i <= depth; i++) {
                    Material m;
                    int fromTop = i + hill;
                    if (fromTop == 0) m = Material.GRASS_BLOCK;
                    else if (fromTop <= 2) m = r.nextInt(6) == 0 ? Material.COARSE_DIRT : Material.DIRT;
                    else if (i > 13) m = r.nextInt(3) == 0 ? Material.COBBLED_DEEPSLATE : Material.DEEPSLATE;
                    else m = switch (r.nextInt(7)) {
                        case 0 -> Material.ANDESITE;
                        case 1 -> Material.TUFF;
                        default -> Material.STONE;
                    };
                    set(dx, Y - i, dz, m);
                }
            }
        }
    }

    /** Height of the hills at this spot (0 inside the valley). */
    private static int hill(double d, double ang, double edge) {
        if (d <= HILLS_FROM) return 0;
        double t = Math.min(1, (d - HILLS_FROM) / Math.max(1, edge - 2 - HILLS_FROM));
        double h = Math.pow(t, 1.4) * 13 * (0.75 + 0.25 * Math.sin(ang * 4 + 0.7));
        if (d > edge - 2) h *= Math.max(0, (edge - d) / 2.0); // round off the outer edge
        return (int) Math.round(h);
    }

    /** Y of the highest solid block in this column (Y if nothing above). */
    private int top(int x, int z) {
        for (int y = Y + 20; y > Y; y--) {
            Material m = get(x, y, z);
            if (m.isSolid()) return y;
        }
        return Y;
    }

    private void floatingIslands() {
        int[][] spots = {{70, 96, 10}, {-68, 104, 20}, {15, 92, 74}, {-30, 110, -66}, {52, 112, -50}, {-58, 94, 50}, {64, 100, 45}, {-75, 108, -20}};
        for (int[] s : spots) {
            int rad = 3 + r.nextInt(4);
            Build.island(w, s[0], s[1], s[2], rad, r);
            if (rad >= 5) tree(s[0], s[1] + 1, s[2], r.nextBoolean());
            else set(s[0], s[1] + 1, s[2], Material.SHORT_GRASS);
        }
    }

    // ------------------------------------------------------------------ plaza
    private void plaza() {
        for (int dx = -PLAZA_R - 1; dx <= PLAZA_R + 1; dx++) {
            for (int dz = -PLAZA_R - 1; dz <= PLAZA_R + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > PLAZA_R + 0.5 || d <= 6) continue;
                double ang = Math.toDegrees(Math.atan2(dz, dx)) + 360;
                Material m;
                if (d > PLAZA_R - 0.5) m = Material.POLISHED_BLACKSTONE_BRICKS;
                else if (d > PLAZA_R - 1.5) m = Material.SMOOTH_QUARTZ;
                else if (d <= 7) m = Material.POLISHED_BLACKSTONE_BRICKS;
                else if ((d > 10 && d <= 11) || (d > 16 && d <= 17)) m = Material.PRISMARINE_BRICKS;
                else m = ((int) (ang / 22.5)) % 2 == 0 ? Material.SMOOTH_QUARTZ : Material.POLISHED_DIORITE;
                set(dx, Y, dz, m);
            }
        }
        // lights in the floor
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(22.5 + i * 45);
            set((int) Math.round(Math.cos(a) * 13.5), Y, (int) Math.round(Math.sin(a) * 13.5), Material.SEA_LANTERN);
            double b = Math.toRadians(i * 45);
            set((int) Math.round(Math.cos(b) * 18.5), Y, (int) Math.round(Math.sin(b) * 18.5), Material.SEA_LANTERN);
        }
        // benches and lamps on the edge, between the paths
        for (int i = 0; i < 7; i++) {
            double a = angle(i, 7) + Math.PI / 7;
            if (Math.abs(Math.toDegrees(a) + 90) < 10 || Math.abs(Math.toDegrees(a) - 270) < 10) continue; // keep the view from the spawn open
            int x = (int) Math.round(Math.cos(a) * (PLAZA_R - 1)), z = (int) Math.round(Math.sin(a) * (PLAZA_R - 1));
            lamp(x, z, 4);
        }
    }

    private void lamp(int x, int z, int height) {
        for (int y = 1; y < height; y++) set(x, Y + y, z, Material.POLISHED_BLACKSTONE_WALL);
        set(x, Y + height, z, Material.LANTERN);
    }

    private void fountainAndSpire() {
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 6.0) continue;
                if (d > 5) {
                    set(dx, Y, dz, Material.QUARTZ_BRICKS);
                    set(dx, Y + 1, dz, Material.SMOOTH_QUARTZ_SLAB);
                } else {
                    set(dx, Y - 1, dz, (dx + dz) % 3 == 0 ? Material.SEA_LANTERN : Material.PRISMARINE_BRICKS);
                    set(dx, Y, dz, Material.WATER);
                }
            }
        }
        // spire
        for (int y = Y; y < SPIRE_TOP; y++) {
            Material m = (y - Y) % 4 == 3 ? Material.SEA_LANTERN : Material.QUARTZ_PILLAR;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (Math.abs(dx) + Math.abs(dz) < 2 || y < Y + 3) set(dx, y, dz, m);
        }
        // top platform (parkour finish)
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= 3.3) set(dx, SPIRE_TOP, dz, d > 2.3 ? Material.SMOOTH_QUARTZ : Material.POLISHED_BLACKSTONE_BRICKS);
            }
        int[][] rods = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] rd : rods) set(rd[0], SPIRE_TOP + 1, rd[1], Material.END_ROD);
        // floating crystal
        int cy = SPIRE_TOP + 8;
        for (int dx = -3; dx <= 3; dx++)
            for (int dy = -4; dy <= 4; dy++)
                for (int dz = -3; dz <= 3; dz++) {
                    int dist = Math.abs(dx) + Math.abs(dz) + (int) Math.ceil(Math.abs(dy) * 0.75);
                    if (dist > 3) continue;
                    set(dx, cy + dy, dz, dist <= 1 ? Material.SEA_LANTERN : Material.LIGHT_BLUE_STAINED_GLASS);
                }
    }

    // ------------------------------------------------------------------ paths and pavilions
    private void path(double a) {
        double cos = Math.cos(a), sin = Math.sin(a);
        for (double d = PLAZA_R - 0.5; d <= RING_R - PAVILION_R + 0.5; d += 0.5) {
            for (double s = -2; s <= 2; s += 0.5) {
                int x = (int) Math.round(cos * d - sin * s), z = (int) Math.round(sin * d + cos * s);
                Material m = Math.abs(s) > 1.4 ? (r.nextInt(8) == 0 ? Material.MOSSY_STONE_BRICKS : Material.STONE_BRICKS)
                        : (r.nextInt(10) == 0 ? Material.ANDESITE : Material.POLISHED_ANDESITE);
                set(x, Y, z, m);
            }
        }
        for (double d = PLAZA_R + 2; d < RING_R - PAVILION_R; d += 4) {
            for (int side : new int[]{-1, 1}) {
                int x = (int) Math.round(cos * d - sin * 3.2 * side), z = (int) Math.round(sin * d + cos * 3.2 * side);
                lamp(x, z, 3);
            }
        }
        hedgeAlong(cos, sin, PLAZA_R + 0.5, RING_R - PAVILION_R - 1, 4.4);
    }

    private void hedgeAlong(double cos, double sin, double from, double to, double offset) {
        Leaves hedge = (Leaves) Material.AZALEA_LEAVES.createBlockData();
        hedge.setPersistent(true);
        Leaves flowering = (Leaves) Material.FLOWERING_AZALEA_LEAVES.createBlockData();
        flowering.setPersistent(true);
        for (double d = from; d <= to; d += 0.5) {
            for (int side : new int[]{-1, 1}) {
                int x = (int) Math.round(cos * d - sin * offset * side), z = (int) Math.round(sin * d + cos * offset * side);
                if (get(x, Y, z) == Material.GRASS_BLOCK && get(x, Y + 1, z).isAir())
                    w.getBlockAt(x, Y + 1, z).setBlockData(r.nextInt(4) == 0 ? flowering : hedge, false);
            }
        }
    }

    /** A wide avenue from the plaza to the giant letters on the hill. */
    private void promenade() {
        for (int z = -PLAZA_R + 1; z >= -HILLS_FROM - 2; z--) {
            for (int x = -4; x <= 4; x++) {
                Material m = Math.abs(x) == 4 ? Material.STONE_BRICKS : x == 0 ? Material.SMOOTH_QUARTZ
                        : (z % 6 == 0 ? Material.CHISELED_STONE_BRICKS : Material.POLISHED_ANDESITE);
                set(x, Y, z, m);
                for (int y = Y + 1; y <= Y + 8; y++) if (get(x, y, z).isSolid()) set(x, y, z, Material.AIR);
            }
            if (z % 5 == 0 && z < -PLAZA_R) {
                lamp(-5, z, 4);
                lamp(5, z, 4);
            }
        }
        hedgeAlong(0, -1, PLAZA_R + 0.5, HILLS_FROM, 6.2);
    }

    private void pavilion(int i, double a) {
        String c = COLORS.getOrDefault(LAYOUT.get(i), "WHITE");
        int cx = (int) Math.round(Math.cos(a) * RING_R), cz = (int) Math.round(Math.sin(a) * RING_R);
        for (int dx = -PAVILION_R - 1; dx <= PAVILION_R + 1; dx++) {
            for (int dz = -PAVILION_R - 1; dz <= PAVILION_R + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > PAVILION_R + 0.4) continue;
                Material m;
                if (d > PAVILION_R - 0.6) m = Material.POLISHED_BLACKSTONE_BRICKS;
                else if (d <= 1.5) m = Material.SEA_LANTERN;
                else if (d <= 2.6) m = mat(c, "GLAZED_TERRACOTTA");
                else m = ((dx + dz) & 1) == 0 ? mat(c, "CONCRETE") : mat(c, "TERRACOTTA");
                set(cx + dx, Y, cz + dz, m);
            }
        }
        double pr = PAVILION_R - 0.8;
        for (int k = 0; k < 8; k++) {
            double pa = Math.toRadians(22.5 + k * 45);
            int px = cx + (int) Math.round(Math.cos(pa) * pr), pz = cz + (int) Math.round(Math.sin(pa) * pr);
            for (int y = Y + 1; y <= Y + 6; y++) set(px, y, pz, Material.QUARTZ_PILLAR);
            set(px, Y + 7, pz, Material.CHISELED_QUARTZ_BLOCK);
        }
        // ring beam and a glass dome in the mode's colour
        int domeY = Y + 7;
        double dr = PAVILION_R - 0.2;
        for (int dx = -PAVILION_R - 1; dx <= PAVILION_R + 1; dx++) {
            for (int dz = -PAVILION_R - 1; dz <= PAVILION_R + 1; dz++) {
                for (int dy = 0; dy <= PAVILION_R; dy++) {
                    double dist = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.6);
                    if (dist > dr || dist <= dr - 1.05) continue;
                    int x = cx + dx, y = domeY + dy, z = cz + dz;
                    if (get(x, y, z) != Material.AIR) continue;
                    Material m = dy == 0 ? Material.SMOOTH_QUARTZ : (dx == 0 || dz == 0) && dy > 0 ? Material.WHITE_STAINED_GLASS : mat(c, "STAINED_GLASS");
                    set(x, y, z, m);
                }
            }
        }
        int topY = domeY + (int) Math.floor(dr / Math.sqrt(1.6));
        set(cx, topY + 1, cz, Material.SEA_LANTERN);
        set(cx, topY + 2, cz, Material.END_ROD);
    }

    /** One big themed statue behind each pavilion. */
    private void statues(int modes) {
        for (int i = 0; i < modes; i++) {
            double a = angle(i, modes);
            double ux = Math.cos(a), uz = Math.sin(a);
            int sx = (int) Math.round(ux * (RING_R + 9)), sz = (int) Math.round(uz * (RING_R + 9));
            String id = LAYOUT.get(i);
            switch (id) {
                case "skywars" -> {
                    Build.island(w, sx, Y + 4, sz, 4, r);
                    tree(sx, Y + 5, sz, false);
                    set(sx + 2, Y + 5, sz + 1, Material.CHEST);
                    Build.island(w, sx + (int) Math.round(-uz * 9), Y + 4, sz + (int) Math.round(ux * 9), 2, r);
                    Build.island(w, sx + (int) Math.round(uz * 9), Y + 10, sz + (int) Math.round(-ux * 9), 2, r);
                }
                case "bedwars" -> giantBed(sx, sz, ux, uz);
                case "eggwars" -> giantEgg(sx, sz);
                case "duels" -> giantSword(sx, sz, ux, uz);
                case "skypvp" -> {
                    cloud(sx, Y + 9, sz, 4);
                    cloud(sx + (int) Math.round(-uz * 6), Y + 6, sz + (int) Math.round(ux * 6), 3);
                    cloud(sx + (int) Math.round(uz * 6), Y + 12, sz + (int) Math.round(-ux * 6), 3);
                }
                case "boxpvp" -> oreCube(sx, sz);
                case "smp" -> giantTree(sx, sz);
                default -> {
                }
            }
        }
    }

    private void giantBed(int sx, int sz, double ux, double uz) {
        // u = along the path (outwards), v = across
        for (int u = -3; u <= 4; u++) {
            for (int v = -2; v <= 2; v++) {
                int x = sx + (int) Math.round(ux * u - uz * v), z = sz + (int) Math.round(uz * u + ux * v);
                set(x, Y + 1, z, Material.DARK_OAK_PLANKS);
                if (u == 4) {
                    for (int y = Y + 2; y <= Y + 4; y++) set(x, y, z, Material.DARK_OAK_PLANKS);
                } else if (u >= 2) {
                    set(x, Y + 2, z, Material.WHITE_WOOL);
                } else {
                    set(x, Y + 2, z, Material.RED_WOOL);
                    if (u <= -1) set(x, Y + 3, z, Material.RED_WOOL);
                }
            }
        }
    }

    private void giantEgg(int sx, int sz) {
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) set(sx + dx, Y + 1, sz + dz, Material.END_STONE_BRICKS);
        for (int dy = 0; dy <= 8; dy++) {
            double t = dy / 8.0;
            double rad = 2.8 * Math.sqrt(Math.max(0, 1 - Math.pow(2 * t - 0.8, 2))) * (1 - 0.15 * t);
            for (int dx = -3; dx <= 3; dx++)
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz > rad * rad) continue;
                    Material m = r.nextInt(9) == 0 ? Material.CRYING_OBSIDIAN : r.nextInt(14) == 0 ? Material.PURPLE_CONCRETE : Material.OBSIDIAN;
                    set(sx + dx, Y + 2 + dy, sz + dz, m);
                }
        }
    }

    private void giantSword(int sx, int sz, double ux, double uz) {
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                if (dx * dx + dz * dz <= 5) set(sx + dx, Y, sz + dz, r.nextBoolean() ? Material.CRACKED_STONE_BRICKS : Material.COBBLESTONE);
        for (int y = Y + 1; y <= Y + 9; y++) {
            for (int v = -1; v <= 1; v++) {
                int x = sx + (int) Math.round(-uz * v), z = sz + (int) Math.round(ux * v);
                set(x, y, z, v == 0 ? Material.IRON_BLOCK : Material.POLISHED_DIORITE);
            }
        }
        for (int v = -3; v <= 3; v++)
            set(sx + (int) Math.round(-uz * v), Y + 10, sz + (int) Math.round(ux * v), Material.GOLD_BLOCK);
        for (int y = Y + 11; y <= Y + 13; y++) set(sx, y, sz, Material.DARK_OAK_LOG);
        set(sx, Y + 14, sz, Material.GOLD_BLOCK);
    }

    private void cloud(int cx, int cy, int cz, int rad) {
        for (int dx = -rad - 1; dx <= rad + 1; dx++)
            for (int dy = -2; dy <= 2; dy++)
                for (int dz = -rad - 1; dz <= rad + 1; dz++) {
                    double v = (dx * dx + dz * dz) / (double) (rad * rad) + (dy * dy) / 2.5;
                    if (v <= 1 + r.nextDouble() * 0.25) set(cx + dx, cy + dy, cz + dz, r.nextInt(5) == 0 ? Material.WHITE_CONCRETE : Material.WHITE_WOOL);
                }
    }

    private void oreCube(int sx, int sz) {
        List<Material> ores = List.of(Material.DIAMOND_ORE, Material.EMERALD_ORE, Material.GOLD_ORE, Material.IRON_ORE,
                Material.DEEPSLATE_DIAMOND_ORE, Material.REDSTONE_ORE, Material.LAPIS_ORE);
        for (int dx = -2; dx <= 2; dx++)
            for (int dy = 0; dy <= 4; dy++)
                for (int dz = -2; dz <= 2; dz++) {
                    int edges = (Math.abs(dx) == 2 ? 1 : 0) + (dy == 0 || dy == 4 ? 1 : 0) + (Math.abs(dz) == 2 ? 1 : 0);
                    Material m = edges >= 2 ? Material.OBSIDIAN : ores.get(r.nextInt(ores.size()));
                    set(sx + dx, Y + 1 + dy, sz + dz, m);
                }
        set(sx, Y + 6, sz, Material.DIAMOND_BLOCK);
    }

    private void giantTree(int sx, int sz) {
        Leaves leaves = (Leaves) Material.OAK_LEAVES.createBlockData();
        leaves.setPersistent(true);
        for (int y = Y + 1; y <= Y + 12; y++)
            for (int dx = 0; dx <= 1; dx++)
                for (int dz = 0; dz <= 1; dz++) set(sx + dx, y, sz + dz, Material.OAK_LOG);
        blob(sx, Y + 14, sz, 6, 4, leaves);
        blob(sx + 4, Y + 11, sz + 2, 3, 2, leaves);
        blob(sx - 3, Y + 12, sz - 3, 3, 2, leaves);
    }

    private void blob(int cx, int cy, int cz, int rad, int hr, org.bukkit.block.data.BlockData data) {
        for (int dx = -rad; dx <= rad; dx++)
            for (int dy = -hr; dy <= hr; dy++)
                for (int dz = -rad; dz <= rad; dz++) {
                    double v = (dx * dx + dz * dz) / (double) (rad * rad) + (dy * dy) / (double) (hr * hr);
                    if (v <= 1 && get(cx + dx, cy + dy, cz + dz) == Material.AIR && r.nextInt(12) != 0)
                        w.getBlockAt(cx + dx, cy + dy, cz + dz).setBlockData(data, false);
                }
    }

    // ------------------------------------------------------------------ letters
    private static final String[][] FONT = {
            {".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"}, // A
            {".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."}, // O
            {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"}, // I
            {"####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."}, // B
            {"#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."}, // U
    };
    private static final Material[] LETTER_COLORS = {Material.CYAN_CONCRETE, Material.LIGHT_BLUE_CONCRETE,
            Material.BLUE_CONCRETE, Material.PURPLE_CONCRETE, Material.MAGENTA_CONCRETE};

    /** "AOIBU" in giant letters behind the north pavilion, readable from the spawn. */
    private void letters() {
        int scale = 2, z = -54, baseY = Y + 13;
        int x0 = -33;
        for (int li = 0; li < FONT.length; li++) {
            String[] rows = FONT[li];
            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < 5; col++) {
                    if (rows[row].charAt(col) != '#') continue;
                    for (int sx = 0; sx < scale; sx++)
                        for (int sy = 0; sy < scale; sy++) {
                            int x = x0 + li * (5 * scale + 4) + col * scale + sx;
                            int y = baseY + (6 - row) * scale + sy;
                            set(x, y, z, LETTER_COLORS[li]);
                            set(x, y, z - 1, Material.BLACK_CONCRETE);
                        }
                }
            }
        }
        // a stone base under the letters, down to the hill
        for (int x = x0 - 2; x <= -x0 + 1; x++)
            for (int dz = -2; dz <= 1; dz++) {
                int ground = top(x, z + dz);
                for (int y = Math.min(ground + 1, baseY - 1); y <= baseY - 1; y++)
                    set(x, y, z + dz, y == baseY - 1 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.STONE_BRICKS);
                if (dz == 1 && (x % 4 == 0)) set(x, baseY, z + dz, Material.SEA_LANTERN);
            }
    }

    // ------------------------------------------------------------------ nature
    private void tree(int x, int y, int z, boolean cherry) {
        if (!cherry) {
            Build.tree(w, x, y, z);
            return;
        }
        Leaves leaves = (Leaves) Material.CHERRY_LEAVES.createBlockData();
        leaves.setPersistent(true);
        for (int dy = 0; dy < 5; dy++) set(x, y + dy, z, Material.CHERRY_LOG);
        blob(x, y + 5, z, 3, 2, leaves);
    }

    private void gardens(int modes) {
        // trees around the outside, away from the pavilions and statues
        int placed = 0;
        for (int tries = 0; tries < 900 && placed < 60; tries++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = 42 + r.nextDouble() * 13;
            boolean nearPavilion = false;
            for (int i = 0; i < modes; i++) {
                double diff = Math.abs(Math.atan2(Math.sin(a - angle(i, modes)), Math.cos(a - angle(i, modes))));
                if (diff < Math.toRadians(17)) nearPavilion = true;
            }
            int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d);
            if (nearPavilion || z < -40 && Math.abs(x) < 38 || Math.abs(x) < 8 && z < 0) continue;
            int gy = top(x, z);
            if (get(x, gy, z) != Material.GRASS_BLOCK || get(x, gy + 1, z) != Material.AIR) continue;
            tree(x, gy + 1, z, r.nextInt(3) == 0);
            placed++;
        }
        // flowers and grass
        Material[] flowers = {Material.POPPY, Material.DANDELION, Material.CORNFLOWER, Material.ALLIUM,
                Material.OXEYE_DAISY, Material.AZURE_BLUET, Material.PINK_TULIP, Material.LILY_OF_THE_VALLEY};
        for (int dx = -ISLAND_R; dx <= ISLAND_R; dx++) {
            for (int dz = -ISLAND_R; dz <= ISLAND_R; dz++) {
                int gy = top(dx, dz);
                if (get(dx, gy, dz) != Material.GRASS_BLOCK || get(dx, gy + 1, dz) != Material.AIR) continue;
                int roll = r.nextInt(100);
                if (roll < 9) set(dx, gy + 1, dz, Material.SHORT_GRASS);
                else if (roll < 13) set(dx, gy + 1, dz, flowers[r.nextInt(flowers.length)]);
            }
        }
    }
}
