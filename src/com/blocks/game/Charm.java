package com.blocks.game;

/** The charms: which exist, what they are called and cost. What they do is in Rogue.mult. */
final class Charm {

    private Charm() {}

    public static final int PURIST = 0,
        RED_SCARE = 1,
        BASEMENT = 2,
        PROCRASTINATOR = 3,
        VIOLIN = 4,
        DOUBLE_DIP = 5,
        MINIMALIST = 6,
        CHEAPSKATE = 7,
        // Landlord charms: only sold in the shop before the Landlord, and only help against him
        RENT_CONTROL = 8,
        LOOPHOLE = 9,
        NOISE_COMPLAINT = 10,
        MASTER_KEY = 11;
    /** Charms below this can turn up anywhere; the rest are a boss's. */
    public static final int REGULAR = 8;
    public static final String[] NAME = {
        "Purist",
        "Red Scare",
        "Basement Dweller",
        "Procrastinator",
        "Grieg's Violin",
        "Double Dip",
        "Minimalist",
        "Cheapskate",
        "Rent Control",
        "Lease Loophole",
        "Noise Complaint",
        "Master Key",
    };
    public static final String[] DESC = {
        "Crescendos get +4 mult",
        "+1 mult per red block in a cleared line",
        "Clearing the bottom row scores triple",
        "+10 mult on your last 5 pieces of a floor",
        "x3 mult. The music never stops speeding up",
        "Doubles get +3 mult",
        "+2 mult per empty Charm slot",
        "+1 mult per 5 coins held, up to +6",
        "Rent comes due 2 pieces later",
        "Each missed rent makes 1 fewer junk row",
        "x1.5 points while the rent clock is frozen",
        "Every missed rent hides a powerup in the junk",
    };
    public static final String[] ICON = {
        "\uD83D\uDC8E",
        "\uD83D\uDEA9",
        "\uD83D\uDCE6",
        "\u23F0",
        "\uD83C\uDFBB",
        "\uD83C\uDF66",
        "\uD83C\uDF43",
        "\uD83D\uDC37",
        "\uD83C\uDFF7",
        "\uD83D\uDD73",
        "\uD83D\uDCE3",
        "\uD83D\uDD11",
    };
    public static final int[] PRICE = { 7, 6, 7, 6, 10, 6, 8, 5, 10, 10, 10, 10 };

    public static boolean landlord(int id) {
        return id >= REGULAR;
    }
}
