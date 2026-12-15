package net.aoibu.core.game.team;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class GameTeam {
    public final String id;
    public final String name;
    public final String color;
    public final NamedTextColor text;
    public final Color armor;
    public final Material wool;
    public final Material bed;
    public final Material glass;
    public final Set<UUID> members = new LinkedHashSet<>();
    public final List<Block> core = new ArrayList<>();
    public final List<Generator> forge = new ArrayList<>();
    public final Map<String, Integer> upgrades = new HashMap<>();
    public Location spawn;
    public boolean coreAlive = true;
    public boolean used = false;
    public boolean eliminated = false;

    public GameTeam(String id, String name, String color, NamedTextColor text, Color armor, Material wool, Material bed, Material glass) {
        this.id = id;
        this.name = name;
        this.color = color;
        this.text = text;
        this.armor = armor;
        this.wool = wool;
        this.bed = bed;
        this.glass = glass;
    }

    public int upgrade(String key) {
        return upgrades.getOrDefault(key, 0);
    }

    public String display() {
        return color + "&l" + name;
    }

    public static List<GameTeam> defaults() {
        List<GameTeam> l = new ArrayList<>();
        l.add(new GameTeam("red", "Red", "&c", NamedTextColor.RED, Color.RED, Material.RED_WOOL, Material.RED_BED, Material.RED_STAINED_GLASS));
        l.add(new GameTeam("blue", "Blue", "&9", NamedTextColor.BLUE, Color.BLUE, Material.BLUE_WOOL, Material.BLUE_BED, Material.BLUE_STAINED_GLASS));
        l.add(new GameTeam("green", "Green", "&a", NamedTextColor.GREEN, Color.LIME, Material.LIME_WOOL, Material.LIME_BED, Material.LIME_STAINED_GLASS));
        l.add(new GameTeam("yellow", "Yellow", "&e", NamedTextColor.YELLOW, Color.YELLOW, Material.YELLOW_WOOL, Material.YELLOW_BED, Material.YELLOW_STAINED_GLASS));
        return l;
    }
}
