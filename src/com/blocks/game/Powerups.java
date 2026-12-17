package com.blocks.game;

/** Party mode powerups. All the tunable numbers live here. */
public final class Powerups {

    private Powerups() {}

    public static final int BOMB = 0,
        FREEZE = 1,
        LASER = 2,
        LONG_BOYS = 3;
    public static final int GRAVITY = 4,
        SECOND_WIND = 5,
        REWIND = 6,
        BUTTERFINGERS = 7;
    public static final int CLOVER = 8,
        DISCO = 9,
        SIXTY_FOUR = 10,
        GRIEG = 11;

    /** Relative odds of each powerup, once a piece has been chosen to carry one. */
    static final int[] WEIGHT = { 15, 13, 13, 10, 9, 6, 6, 3, 8, 7, 6, 4 };
    static final boolean[] TIMED = {
        false,
        true,
        false,
        false,
        false,
        false,
        false,
        true,
        true,
        true,
        true,
        true,
    };
    static final boolean[] CURSED = {
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        true,
        false,
        false,
        false,
        true,
    };

    static final double CHANCE = 1.0 / 8;
    static final int GUARANTEED_AFTER = 25;
    static final long CURSED_NOT_BEFORE_MS = 120000;
    static final int DANGER_HEIGHT = 15;

    static final long FREEZE_MS = 10000;
    static final int FREEZE_SLOWDOWN = 3;
    static final long BUTTERFINGERS_MS = 10000;
    static final int LONG_BOYS_COUNT = 3;
    static final int REWIND_SECONDS = 10;
    static final long GAG_MS = 15000;

    public static final String[] ICON = {
        "\uD83D\uDCA3",
        "\uD83E\uDDCA",
        "\u26A1",
        "\uD83D\uDCCF",
        "\uD83C\uDF0A",
        "\uD83D\uDEE1\uFE0F",
        "\u23EA",
        "\uD83E\uDDC8",
        "\uD83C\uDF40",
        "\uD83D\uDD7A",
        "\uD83C\uDFAE",
        "\uD83C\uDFBB",
    };
    public static final String[] NAME = {
        "BOMB!",
        "FREEZE",
        "LASER!",
        "LONG BOYS",
        "GRAVITY",
        "SECOND WIND",
        "REWIND",
        "BUTTERFINGERS",
        "LUCKY!",
        "DISCO",
        "64-BIT MODE",
        "GRIEG",
    };
}
