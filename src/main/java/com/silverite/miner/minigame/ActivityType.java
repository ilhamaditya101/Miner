package com.silverite.miner.minigame;

public enum ActivityType {
    MINING("mining", "MINING", 1, "&6", "block.stone.hit"),
    RIVER_WASHING("river-washing", "WASHING", 2, "&b", "entity.generic.splash"),
    STATION_WASHING("station-washing", "WASHING", 2, "&b", "entity.generic.splash"),
    SMELTING("smelting", "SMELTING", 3, "&6", "block.blastfurnace.fire_crackle");

    private final String key;
    private final String title;
    private final int hudMode;
    private final String color;
    private final String sound;

    ActivityType(String key, String title, int hudMode, String color, String sound) {
        this.key = key;
        this.title = title;
        this.hudMode = hudMode;
        this.color = color;
        this.sound = sound;
    }

    public String key() { return key; }
    public String title() { return title; }
    public int hudMode() { return hudMode; }
    public String color() { return color; }
    public String sound() { return sound; }
}
