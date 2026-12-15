package net.aoibu.core.game.map;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;

import java.util.Random;

/** Builds good-looking map pieces (islands, trees, temples, stalls) out of a {@link Theme}. */
public final class MapKit {
    private MapKit() {}

    // ------------------------------------------------------------------ basics
    public static void set(World w, int x, int y, int z, Material m) {
        if (m == null) return;
        if (m.name().endsWith("_LEAVES")) {
            BlockData d = m.createBlockData();
            if (d instanceof Leaves l) l.setPersistent(true);
            w.getBlockAt(x, y, z).setBlockData(d, false);
        } else {
            w.getBlockAt(x, y, z).setType(m, false);
        }
    }

    public static boolean air(World w, int x, int y, int z) {
        return w.getBlockAt(x, y, z).getType().isAir();
    }

    public static void column(World w, int x, int y, int z, int h, Material m) {
        for (int i = 0; i < h; i++) set(w, x, y + i, z, m);
    }

    public static void fill(World w, int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(w, x, y, z, m);
    }

    // ------------------------------------------------------------------ islands
    /**
     * A natural floating island with a flat top at {@code topY}: wobbly outline, soil, stone with ores,
     * and a deep rocky underside with hanging spikes.
     */
    public static void island(World w, int cx, int topY, int cz, double r, Theme t, Random rnd) {
        island(w, cx, topY, cz, r, t, rnd, 1.0);
    }

    public static void island(World w, int cx, int topY, int cz, double r, Theme t, Random rnd, double depth) {
        double p1 = rnd.nextDouble() * Math.PI * 2, p2 = rnd.nextDouble() * Math.PI * 2;
        double a1 = 0.10 + rnd.nextDouble() * 0.08, a2 = 0.05 + rnd.nextDouble() * 0.05;
        int ir = (int) Math.ceil(r * 1.25) + 1;
        for (int dx = -ir; dx <= ir; dx++) {
            for (int dz = -ir; dz <= ir; dz++) {
                double ang = Math.atan2(dz, dx);
                double rr = r * (1 + a1 * Math.sin(3 * ang + p1) + a2 * Math.sin(5 * ang + p2));
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > rr) continue;
                double edge = 1 - d / rr;
                int deep = 2 + (int) Math.round(Math.pow(edge, 0.7) * rr * 0.95 * depth) + rnd.nextInt(2);
                if (edge > 0.25 && rnd.nextDouble() < 0.07) deep += 3 + rnd.nextInt(6);
                int soilDepth = 1 + rnd.nextInt(2);
                for (int i = 0; i <= deep; i++) {
                    Material m;
                    if (i == 0) m = edge < 0.08 && rnd.nextDouble() < 0.4 ? t.soil : t.top;
                    else if (i <= soilDepth) m = t.soil;
                    else m = rnd.nextDouble() < 0.06 ? t.ores[rnd.nextInt(t.ores.length)] : t.stone;
                    set(w, cx + dx, topY - i, cz + dz, m);
                }
            }
        }
    }

    /** Plants, grass and flowers on the island's top blocks. */
    public static void scatter(World w, int cx, int topY, int cz, double r, Theme t, Random rnd, double density) {
        int ir = (int) Math.ceil(r * 1.25) + 1;
        for (int dx = -ir; dx <= ir; dx++)
            for (int dz = -ir; dz <= ir; dz++) {
                if (rnd.nextDouble() > density) continue;
                int x = cx + dx, z = cz + dz;
                Material below = w.getBlockAt(x, topY, z).getType();
                if (below != t.top || !air(w, x, topY + 1, z)) continue;
                Material p = t.plant(rnd);
                if (p == Material.CACTUS) {
                    if (!air(w, x + 1, topY + 1, z) || !air(w, x - 1, topY + 1, z) || !air(w, x, topY + 1, z + 1) || !air(w, x, topY + 1, z - 1))
                        continue;
                    column(w, x, topY + 1, z, 1 + rnd.nextInt(2), Material.CACTUS);
                } else set(w, x, topY + 1, z, p);
            }
    }

    /** Small rock spikes and floating debris around a point, only for looks. */
    public static void debris(World w, int cx, int y, int cz, double r, Theme t, Random rnd, int count) {
        for (int i = 0; i < count; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = r * (0.6 + rnd.nextDouble() * 0.6);
            int x = cx + (int) Math.round(Math.cos(a) * d), z = cz + (int) Math.round(Math.sin(a) * d);
            int yy = y - 4 + rnd.nextInt(10);
            island(w, x, yy, z, 1.3 + rnd.nextDouble() * 1.4, t, rnd, 1.4);
        }
    }

    // ------------------------------------------------------------------ trees
    public static void tree(World w, int x, int y, int z, Theme t, Random rnd) {
        switch (t.tree) {
            case CHERRY -> cherry(w, x, y, z, t, rnd);
            case SPRUCE -> spruce(w, x, y, z, t, rnd);
            case PALM -> palm(w, x, y, z, t, rnd);
            case FUNGUS -> fungus(w, x, y, z, t, rnd);
            case CHORUS -> chorus(w, x, y, z, rnd);
            default -> oak(w, x, y, z, t, rnd);
        }
    }

    private static void blob(World w, int cx, int cy, int cz, double rx, double ry, Material m, Random rnd) {
        int ix = (int) Math.ceil(rx), iy = (int) Math.ceil(ry);
        for (int dx = -ix; dx <= ix; dx++)
            for (int dy = -iy; dy <= iy; dy++)
                for (int dz = -ix; dz <= ix; dz++) {
                    double v = (dx * dx + dz * dz) / (rx * rx) + (double) (dy * dy) / (ry * ry);
                    if (v <= 1 && (v < 0.7 || rnd.nextDouble() < 0.6) && air(w, cx + dx, cy + dy, cz + dz))
                        set(w, cx + dx, cy + dy, cz + dz, m);
                }
    }

    private static void oak(World w, int x, int y, int z, Theme t, Random rnd) {
        int h = 4 + rnd.nextInt(3);
        column(w, x, y, z, h, t.log);
        blob(w, x, y + h - 1, z, 2.8, 2.2, t.leaves, rnd);
        set(w, x, y + h, z, t.leaves);
    }

    private static void cherry(World w, int x, int y, int z, Theme t, Random rnd) {
        int h = 4 + rnd.nextInt(2);
        int dx = rnd.nextBoolean() ? 1 : -1, dz = rnd.nextBoolean() ? 1 : -1;
        column(w, x, y, z, h, t.log);
        set(w, x + dx, y + h, z, t.log);
        set(w, x - dx, y + h - 1, z + dz, t.log);
        blob(w, x + dx, y + h + 1, z, 3.4, 1.6, t.leaves, rnd);
        blob(w, x - dx, y + h, z + dz, 2.6, 1.4, t.leaves, rnd);
        for (int i = 0; i < 8; i++) {
            int lx = x + rnd.nextInt(7) - 3, lz = z + rnd.nextInt(7) - 3;
            if (air(w, lx, y + h - 1, lz) && !air(w, lx, y + h, lz)) set(w, lx, y + h - 1, lz, t.leaves);
        }
    }

    private static void spruce(World w, int x, int y, int z, Theme t, Random rnd) {
        int h = 7 + rnd.nextInt(3);
        int[] radii = {2, 2, 1, 2, 1, 1, 0};
        for (int i = 0; i < radii.length; i++) {
            int yy = y + h - radii.length + i + 1, r = radii[i];
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (Math.abs(dx) + Math.abs(dz) <= r + (r > 1 ? 1 : 0)) set(w, x + dx, yy, z + dz, t.leaves);
        }
        set(w, x, y + h + 1, z, t.leaves);
        column(w, x, y, z, h, t.log);
        if (t == Theme.FROST)
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    for (int yy = y + h + 1; yy >= y + 2; yy--)
                        if (!air(w, x + dx, yy, z + dz)) {
                            if (air(w, x + dx, yy + 1, z + dz) && w.getBlockAt(x + dx, yy, z + dz).getType() == t.leaves)
                                set(w, x + dx, yy + 1, z + dz, Material.SNOW);
                            break;
                        }
    }

    private static void palm(World w, int x, int y, int z, Theme t, Random rnd) {
        int h = 5 + rnd.nextInt(3);
        int lean = rnd.nextBoolean() ? 1 : -1;
        int tx = x, tz = z;
        for (int i = 0; i < h; i++) {
            if (i == h / 2) tx += lean;
            set(w, tx, y + i, tz, t.log);
        }
        int ty = y + h;
        set(w, tx, ty, tz, t.leaves);
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int[] d : dirs) {
            int len = d[0] != 0 && d[1] != 0 ? 2 : 3;
            for (int i = 1; i <= len; i++) set(w, tx + d[0] * i, ty - (i == len ? 1 : 0), tz + d[1] * i, t.leaves);
        }
    }

    private static void fungus(World w, int x, int y, int z, Theme t, Random rnd) {
        int h = 5 + rnd.nextInt(3);
        column(w, x, y, z, h, t.log);
        int r = 3;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 0.3) continue;
                int top = y + h + (d < 1.5 ? 1 : 0);
                set(w, x + dx, top, z + dz, rnd.nextDouble() < 0.12 ? Material.SHROOMLIGHT : t.leaves);
                if (d > r - 1.1) {
                    set(w, x + dx, top - 1, z + dz, t.leaves);
                    if (rnd.nextDouble() < 0.4) set(w, x + dx, top - 2, z + dz, Material.WEEPING_VINES_PLANT);
                }
            }
    }

    private static void chorus(World w, int x, int y, int z, Random rnd) {
        int h = 4 + rnd.nextInt(3);
        column(w, x, y, z, h, Material.CHORUS_PLANT);
        set(w, x, y + h, z, Material.CHORUS_FLOWER);
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            if (rnd.nextDouble() < 0.35) continue;
            int by = y + 2 + rnd.nextInt(Math.max(1, h - 2));
            int bh = 1 + rnd.nextInt(3);
            set(w, x + d[0], by, z + d[1], Material.CHORUS_PLANT);
            column(w, x + d[0] * 2, by, z + d[1] * 2, bh, Material.CHORUS_PLANT);
            set(w, x + d[0], by, z + d[1], Material.CHORUS_PLANT);
            set(w, x + d[0] * 2, by + bh, z + d[1] * 2, Material.CHORUS_FLOWER);
        }
    }

    // ------------------------------------------------------------------ builds
    /** A round paved floor with rings and a trim edge. */
    public static void plaza(World w, int cx, int y, int cz, double r, Theme t) {
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++)
            for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r) continue;
                Material m;
                if (d > r - 1) m = t.trim;
                else if (((int) d) % 3 == 1) m = t.floor2;
                else m = t.floor;
                set(w, cx + dx, y, cz + dz, m);
            }
        set(w, cx, y, cz, t.trim);
    }

    /** A square paved pad. */
    public static void pad(World w, int cx, int y, int cz, int half, Theme t) {
        for (int dx = -half; dx <= half; dx++)
            for (int dz = -half; dz <= half; dz++) {
                boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
                set(w, cx + dx, y, cz + dz, edge ? t.trim : ((dx + dz) & 1) == 0 ? t.floor : t.floor2);
            }
    }

    /** A lamp post: a few fence blocks with a light on top. */
    public static void lamp(World w, int x, int y, int z, Theme t, int h) {
        if (t.fence == Material.END_ROD) {
            column(w, x, y, z, h + 1, Material.END_ROD);
            return;
        }
        set(w, x, y, z, t.trim);
        column(w, x, y + 1, z, h - 1, t.fence);
        set(w, x, y + h, z, t.light);
    }

    /** A pillar with a base and a capital. */
    public static void pillar(World w, int x, int y, int z, int h, Theme t) {
        set(w, x, y, z, t.trim);
        column(w, x, y + 1, z, h - 2, t.pillar);
        set(w, x, y + h - 1, z, t.trim);
    }

    /** Ring of pillars with a slab roof ring on top: an open temple. */
    public static void temple(World w, int cx, int y, int cz, int r, int h, int count, Theme t, boolean roofed) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            int x = cx + (int) Math.round(Math.cos(a) * r), z = cz + (int) Math.round(Math.sin(a) * r);
            pillar(w, x, y, z, h, t);
        }
        int top = y + h;
        for (int dx = -r - 1; dx <= r + 1; dx++)
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= r + 1.2 && d >= r - 1.2) set(w, cx + dx, top, cz + dz, t.trim);
                else if (roofed && d < r - 1.2) {
                    int lift = (int) ((r - d) / 2);
                    set(w, cx + dx, top + lift, cz + dz, d < 1.5 ? t.light : t.slab);
                }
            }
    }

    /** A broken pillar for ruins. */
    public static void ruin(World w, int x, int y, int z, Theme t, Random rnd) {
        int h = 2 + rnd.nextInt(4);
        pillar(w, x, y, z, h, t);
        if (rnd.nextBoolean()) set(w, x + (rnd.nextBoolean() ? 1 : -1), y + 1, z, t.slab);
    }

    /** Four posts and a striped awning, like a market stall. Leaves the middle open. */
    public static void stall(World w, int cx, int y, int cz, int h, Theme t, Material stripeA, Material stripeB) {
        for (int dx : new int[]{-2, 2})
            for (int dz : new int[]{-2, 2}) column(w, cx + dx, y, cz + dz, h, t.fence == Material.END_ROD ? t.pillar : t.fence);
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) set(w, cx + dx, y + h, cz + dz, ((dx + 2) & 1) == 0 ? stripeA : stripeB);
        set(w, cx, y + h + 1, cz, t.light);
    }

    /** Two pillars joined at the top, in front of a wall of nothing: a gate. Runs along (ax, az). */
    public static void arch(World w, int cx, int y, int cz, int ax, int az, int half, int h, Theme t, Material top) {
        pillar(w, cx + ax * half, y, cz + az * half, h, t);
        pillar(w, cx - ax * half, y, cz - az * half, h, t);
        for (int i = -half; i <= half; i++) set(w, cx + ax * i, y + h, cz + az * i, top);
        set(w, cx, y + h + 1, cz, t.light);
    }

    /** A flag pole with a 3x2 flag. */
    public static void flag(World w, int x, int y, int z, int dx, int dz, Theme t, Material cloth) {
        column(w, x, y, z, 6, t.fence == Material.END_ROD ? Material.END_ROD : t.fence);
        set(w, x, y + 6, z, t.light);
        for (int i = 1; i <= 3; i++)
            for (int j = 3; j <= 4; j++) set(w, x + dx * i, y + j, z + dz * i, cloth);
    }

    /** A floating glass crystal, only for looks. */
    public static void crystal(World w, int x, int y, int z, Material glass, Material core) {
        set(w, x, y, z, core);
        set(w, x, y + 1, z, glass);
        set(w, x, y - 1, z, glass);
        set(w, x + 1, y, z, glass);
        set(w, x - 1, y, z, glass);
        set(w, x, y, z + 1, glass);
        set(w, x, y, z - 1, glass);
        set(w, x, y + 2, z, glass);
        set(w, x, y - 2, z, glass);
    }

    public static Material concrete(Material wool) {
        return Material.valueOf(wool.name().replace("_WOOL", "_CONCRETE"));
    }

    public static Material terracotta(Material wool) {
        return Material.valueOf(wool.name().replace("_WOOL", "_TERRACOTTA"));
    }

    public static Material glazed(Material wool) {
        return Material.valueOf(wool.name().replace("_WOOL", "_GLAZED_TERRACOTTA"));
    }

    /** Clears a box (used when an old version of a permanent map is upgraded). */
    public static void clear(World w, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++)
                for (int y = y1; y <= y2; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) b.setType(Material.AIR, false);
                }
    }
}
