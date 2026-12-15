package net.aoibu.core.realm;

public enum Realm {
    LOBBY("Lobby", "&b"),
    SMP("SMP", "&a"),
    SKYPVP("SkyPvP", "&d"),
    BOXPVP("BoxPvP", "&6"),
    GAME("Game", "&e");

    public final String display;
    public final String color;

    Realm(String display, String color) {
        this.display = display;
        this.color = color;
    }
}
