package com.blocks.game;

/** Grieg's mother, who waits at the bottom of the tower and gives you something for the climb. */
final class Mother {

    private Mother() {}

    static final int COINS = 15;
    static final float RISK = 1.25f;
    static final String[] TITLE = {
        "\"Take some money, dear.\"",
        "\"You'll need this.\"",
        "\"This was his father's.\"",
    };
    static final String[] TOWER = {
        "15 coins",
        "A random Charm",
        "A rare Charm. Everything is 25% harder",
    };
    static final String[] LAB = {
        "15 coins",
        "A bomb on your I",
        "A bomb on your I, twice. 25% harder",
    };

    /** What she says depends on how the last run ended. */
    static String line(String last, int runs) {
        if (runs >= 10 && runs % 2 == 0) return "You again. Have you eaten?";
        if ("floor1".equals(last)) return "That was quick.";
        if ("landlord".equals(last)) return "I never liked that man.";
        if ("won".equals(last)) return "You look taller.";
        if ("lost".equals(last)) return "He used to fall down those stairs too.";
        return "If you see Edvard, tell him it's getting cold.";
    }
}
