package com.blocks.game;

/** The piece upgrades: what exists and what each is worth. What they do is in Game and Rogue. */
final class Upgrade {

    private Upgrade() {}

    // Piece upgrades: a square on one of your shapes that does something when it's cleared.
    // The ids are Game.UP_* minus one.
    static final String[] ID = { "bomb", "freeze", "gold", "mult" };
    public static final String[] NAME = { "Bomb", "Freeze", "Gold", "Mult" };
    public static final String[] ICON = { "\uD83D\uDCA3", "\u2744", "\uD83E\uDE99", "\u26A1" };
    public static final String[] DESC = {
        "Blows up the squares around it",
        "2 free pieces (stops the rent clock)",
        "+5 coins",
        "+3 mult",
    };
    public static final String[] LONG = {
        "When this square clears, it blows up the squares around it.",
        "When this square clears, you get 2 free pieces. Against the Landlord, the rent clock stops.",
        "When this square clears, you earn 5 coins.",
        "When this square clears, that clear scores +3 mult.",
    };
    static final int MAX_PER_SHAPE = 2,
        COINS = 5,
        BLAST_POINTS = 5,
        MULT = 3,
        FREE = 2;
    static final float EXTRA_CHANCE = .3f;
    public static final int PRICE = 8;
}
