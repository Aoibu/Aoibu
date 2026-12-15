package net.aoibu.core.util;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Leaves;

import java.util.Random;

/** Small helpers that build the maps out of blocks, so no map files are needed. */
public final class Build {
    private Build() {}

    public static void set(World w, int x, int y, int z, Material m) {
        w.getBlockAt(x, y, z).setType(m, false);
    }

    public static void fill(World w, int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    w.getBlockAt(x, y, z).setType(m, false);
    }

    /** Walls only (no floor or roof). */
    public static void walls(World w, int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int y = y1; y <= y2; y++) {
            for (int x = x1; x <= x2; x++) {
                set(w, x, y, z1, m);
                set(w, x, y, z2, m);
            }
            for (int z = z1; z <= z2; z++) {
                set(w, x1, y, z, m);
                set(w, x2, y, z, m);
            }
        }
    }

    public static void disc(World w, int cx, int y, int cz, double r, Material m) {
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++)
            for (int dz = -ir; dz <= ir; dz++)
                if (dx * dx + dz * dz <= r * r) set(w, cx + dx, y, cz + dz, m);
    }

    /** A floating island: grass on top, dirt, then stone tapering down. */
    public static void island(World w, int cx, int topY, int cz, int r, Random rnd, Material top, Material mid, Material bottom) {
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + rnd.nextDouble() * 0.8 - 0.4) continue;
                int depth = (int) Math.round((r - d) * 1.2) + 2 + rnd.nextInt(2);
                for (int i = 0; i <= depth; i++) {
                    Material m = i == 0 ? top : (i <= 2 ? mid : bottom);
                    set(w, cx + dx, topY - i, cz + dz, m);
                }
            }
        }
    }

    public static void island(World w, int cx, int topY, int cz, int r, Random rnd) {
        island(w, cx, topY, cz, r, rnd, Material.GRASS_BLOCK, Material.DIRT, Material.STONE);
    }

    public static void tree(World w, int x, int y, int z) {
        Leaves leaves = (Leaves) Material.OAK_LEAVES.createBlockData();
        leaves.setPersistent(true);
        for (int dy = 2; dy <= 5; dy++) {
            int r = dy >= 5 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    w.getBlockAt(x + dx, y + dy, z + dz).setBlockData(leaves, false);
                }
        }
        for (int dy = 0; dy < 5; dy++) set(w, x, y + dy, z, Material.OAK_LOG);
    }

    /** Glass box around a standing spot. The player stands at (x, y, z). */
    public static void cage(World w, int x, int y, int z, Material glass) {
        for (int dy = 0; dy <= 2; dy++)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0) set(w, x + dx, y + dy, z + dz, glass);
        set(w, x, y + 3, z, glass);
    }

    public static void removeCage(World w, int x, int y, int z) {
        for (int dy = 0; dy <= 3; dy++)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    Block b = w.getBlockAt(x + dx, y + dy, z + dz);
                    if (b.getType().name().endsWith("GLASS")) b.setType(Material.AIR, false);
                }
    }

    /** Two-block bed; the head points towards {@code facing}. Returns the foot block. */
    public static Block bed(World w, int x, int y, int z, BlockFace facing, Material bedMaterial) {
        Block foot = w.getBlockAt(x, y, z);
        Block head = foot.getRelative(facing);
        Bed footData = (Bed) bedMaterial.createBlockData();
        footData.setFacing(facing);
        footData.setPart(Bed.Part.FOOT);
        Bed headData = (Bed) bedMaterial.createBlockData();
        headData.setFacing(facing);
        headData.setPart(Bed.Part.HEAD);
        foot.setBlockData(footData, false);
        head.setBlockData(headData, false);
        return foot;
    }

    public static void data(World w, int x, int y, int z, BlockData data) {
        w.getBlockAt(x, y, z).setBlockData(data, false);
    }

    public static long key(Block b) {
        return key(b.getX(), b.getY(), b.getZ());
    }

    public static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }
}
