package com.silverite.miner.entity;

public enum ObjectType {
    ORE("ore", "ore", "silverite_ore"),
    STATION("washing-station", "station", "silverite_washing_station"),
    SMELTER("smelter", "smelter", "silverite_smelter");

    private final String key;
    private final String argument;
    private final String defaultModel;

    ObjectType(String key, String argument, String defaultModel) {
        this.key = key;
        this.argument = argument;
        this.defaultModel = defaultModel;
    }

    public String key() { return key; }
    public String argument() { return argument; }
    public String defaultModel() { return defaultModel; }

    public static ObjectType fromArgument(String value) {
        for (ObjectType type : values()) {
            if (type.argument.equalsIgnoreCase(value)) return type;
        }
        return null;
    }
}
