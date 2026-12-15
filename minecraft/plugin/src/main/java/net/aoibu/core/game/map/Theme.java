package net.aoibu.core.game.map;

import org.bukkit.Material;

import java.util.List;
import java.util.Random;

import static org.bukkit.Material.*;

/** A block palette for a map. Every game picks one at random, so the same mode looks different each time. */
public final class Theme {
    public enum Tree {OAK, CHERRY, SPRUCE, PALM, FUNGUS, CHORUS}

    public final String name;
    public final Material top, soil, stone;
    public final Material[] ores;
    public final Material floor, floor2, trim, pillar, slab, wall, fence, light, log, leaves;
    public final Material[] plants;
    public final Tree tree;

    private Theme(String name, Material top, Material soil, Material stone, Material[] ores,
                  Material floor, Material floor2, Material trim, Material pillar, Material slab,
                  Material wall, Material fence, Material light, Material log, Material leaves,
                  Tree tree, Material... plants) {
        this.name = name;
        this.top = top;
        this.soil = soil;
        this.stone = stone;
        this.ores = ores;
        this.floor = floor;
        this.floor2 = floor2;
        this.trim = trim;
        this.pillar = pillar;
        this.slab = slab;
        this.wall = wall;
        this.fence = fence;
        this.light = light;
        this.log = log;
        this.leaves = leaves;
        this.tree = tree;
        this.plants = plants;
    }

    private static final Material[] STONE_ORES = {COAL_ORE, IRON_ORE, COPPER_ORE, ANDESITE, GRAVEL};

    public static final Theme MEADOW = new Theme("Meadow", GRASS_BLOCK, DIRT, STONE, STONE_ORES,
            STONE_BRICKS, POLISHED_ANDESITE, MOSSY_STONE_BRICKS, STRIPPED_OAK_LOG, SPRUCE_SLAB,
            OAK_PLANKS, OAK_FENCE, LANTERN, OAK_LOG, OAK_LEAVES, Tree.OAK,
            SHORT_GRASS, SHORT_GRASS, SHORT_GRASS, POPPY, DANDELION, OXEYE_DAISY, CORNFLOWER, AZURE_BLUET);

    public static final Theme SAKURA = new Theme("Sakura", GRASS_BLOCK, DIRT, STONE, STONE_ORES,
            POLISHED_ANDESITE, CALCITE, PINK_TERRACOTTA, STRIPPED_CHERRY_LOG, DARK_OAK_SLAB,
            CHERRY_PLANKS, CHERRY_FENCE, LANTERN, CHERRY_LOG, CHERRY_LEAVES, Tree.CHERRY,
            PINK_PETALS, PINK_PETALS, SHORT_GRASS, PINK_TULIP, ALLIUM, LILY_OF_THE_VALLEY);

    public static final Theme DESERT = new Theme("Desert", SAND, SANDSTONE, SANDSTONE,
            new Material[]{TERRACOTTA, ORANGE_TERRACOTTA, GOLD_ORE, SMOOTH_SANDSTONE},
            CUT_SANDSTONE, SMOOTH_SANDSTONE, CHISELED_SANDSTONE, SMOOTH_SANDSTONE, SMOOTH_SANDSTONE_SLAB,
            CUT_RED_SANDSTONE, BIRCH_FENCE, LANTERN, JUNGLE_LOG, JUNGLE_LEAVES, Tree.PALM,
            DEAD_BUSH, DEAD_BUSH, CACTUS);

    public static final Theme FROST = new Theme("Frost", SNOW_BLOCK, PACKED_ICE, STONE,
            new Material[]{BLUE_ICE, PACKED_ICE, IRON_ORE, DIORITE},
            POLISHED_DIORITE, PACKED_ICE, BLUE_ICE, STRIPPED_SPRUCE_LOG, SPRUCE_SLAB,
            SPRUCE_PLANKS, SPRUCE_FENCE, SOUL_LANTERN, SPRUCE_LOG, SPRUCE_LEAVES, Tree.SPRUCE,
            SNOW, SNOW, SNOW, FERN);

    public static final Theme NETHER = new Theme("Inferno", CRIMSON_NYLIUM, NETHERRACK, BLACKSTONE,
            new Material[]{NETHER_GOLD_ORE, NETHER_QUARTZ_ORE, MAGMA_BLOCK, GILDED_BLACKSTONE},
            POLISHED_BLACKSTONE_BRICKS, NETHER_BRICKS, GILDED_BLACKSTONE, POLISHED_BASALT, BLACKSTONE_SLAB,
            CRIMSON_PLANKS, NETHER_BRICK_FENCE, SHROOMLIGHT, CRIMSON_STEM, NETHER_WART_BLOCK, Tree.FUNGUS,
            CRIMSON_ROOTS, CRIMSON_ROOTS, CRIMSON_FUNGUS);

    public static final Theme END = new Theme("Starfall", END_STONE, END_STONE, OBSIDIAN,
            new Material[]{PURPUR_BLOCK, AMETHYST_BLOCK, CRYING_OBSIDIAN},
            PURPUR_BLOCK, END_STONE_BRICKS, PURPUR_PILLAR, PURPUR_PILLAR, PURPUR_SLAB,
            END_STONE_BRICKS, END_ROD, END_ROD, CHORUS_PLANT, CHORUS_FLOWER, Tree.CHORUS);

    public static final List<Theme> ALL = List.of(MEADOW, SAKURA, DESERT, FROST, NETHER, END);

    public static Theme random(Random r) {
        return ALL.get(r.nextInt(ALL.size()));
    }

    public Material plant(Random r) {
        return plants.length == 0 ? null : plants[r.nextInt(plants.length)];
    }
}
