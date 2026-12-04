package com.monsterra.ui.overworld;

/**
 * Terrain kinds of the overworld tile grid, keyed by the character used in
 * {@code data/map/*.map} files.
 */
public enum Terrain {
    SKY('~', false),
    MOUNTAIN('^', false),
    GRASS('.', true),
    HIGH('H', true),
    CLIFF('C', false),
    STAIRS('T', true),
    WATERFALL('F', false),
    WATER('w', false),
    BRIDGE_H('B', true),
    BRIDGE_V('I', true),
    PATH('P', true),
    COBBLE('K', true),
    TALL_GRASS('"', true),
    FLOWERS('*', true),
    LEDGE('L', false),
    JUNGLE('J', false),
    RUINS_FLOOR('R', true),
    RUINS_WALL('X', false),
    FENCE('f', false),
    PALM('t', false),
    TREE('Y', false);

    private final char symbol;
    private final boolean walkable;

    Terrain(char symbol, boolean walkable) {
        this.symbol = symbol;
        this.walkable = walkable;
    }

    public char symbol() {
        return symbol;
    }

    /** Whether a character can stand on this tile (ledges are handled separately). */
    public boolean walkable() {
        return walkable;
    }

    public boolean isBridge() {
        return this == BRIDGE_H || this == BRIDGE_V;
    }

    /** Tiles that are drawn as part of a vertical cliff face. */
    public boolean isFace() {
        return this == CLIFF || this == STAIRS || this == WATERFALL;
    }

    /** Ground a pushed boulder may slide onto (keeps roads from being blocked). */
    public boolean boulderCanRestOn() {
        return this == GRASS || this == FLOWERS || this == RUINS_FLOOR;
    }

    public static Terrain fromSymbol(char c) {
        for (Terrain t : values()) {
            if (t.symbol == c) {
                return t;
            }
        }
        throw new IllegalArgumentException("Unknown terrain symbol '" + c + "'");
    }
}
