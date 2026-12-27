package com.godsandheroes.bolt.effect;

public enum BoltShape {
    BORDER,
    FOLLOW,
    AURA,
    BEAM,
    DOME,
    CUBE;

    public static BoltShape byName(String name) {
        return switch (name) {
            case "border" -> BORDER;
            case "follow" -> FOLLOW;
            case "aura" -> AURA;
            case "beam" -> BEAM;
            case "dome" -> DOME;
            case "cube" -> CUBE;
            default -> null;
        };
    }

    public String commandName() {
        return name().toLowerCase();
    }
}
