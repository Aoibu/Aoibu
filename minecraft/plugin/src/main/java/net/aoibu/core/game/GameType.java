package net.aoibu.core.game;

public enum GameType {
    SKYWARS("skywars", "SkyWars", "&a", 8),
    BEDWARS("bedwars", "BedWars", "&c", 8),
    EGGWARS("eggwars", "EggWars", "&e", 8),
    DUELS("duels", "Duels", "&6", 2);

    public final String id;
    public final String display;
    public final String color;
    public final int max;

    GameType(String id, String display, String color, int max) {
        this.id = id;
        this.display = display;
        this.color = color;
        this.max = max;
    }

    public static GameType parse(String s) {
        if (s == null) return null;
        return switch (s.toLowerCase()) {
            case "skywars", "sw" -> SKYWARS;
            case "bedwars", "bw" -> BEDWARS;
            case "eggwars", "ew" -> EGGWARS;
            case "duels", "duel", "pvp", "1v1" -> DUELS;
            default -> null;
        };
    }
}
