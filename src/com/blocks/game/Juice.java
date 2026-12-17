package com.blocks.game;

/** The maths behind making a good move feel good. No Android. */
final class Juice {

    private Juice() {}

    private static final int[] SCALE = { 0, 2, 4, 5, 7, 9, 11, 12 };

    /** Playback rate for the clear sound: up one note of a major scale per combo, to an octave. */
    static float pitch(int combo) {
        int step = SCALE[Math.max(0, Math.min(SCALE.length - 1, combo - 1))];
        return (float) Math.pow(2, step / 12.0);
    }

    static float shake(int lines, int combo) {
        if (lines == 4) return 1;
        return Math.min(1, .2f + .16f * Math.max(1, combo));
    }

    static final int GOOD = 1,
        GREAT = 2,
        INCREDIBLE = 3;

    /** How impressive a hit on a boss was, 0 for nothing special, judged against his full health. */
    static int tier(int damage, int maxHp) {
        if (damage * 4 >= maxHp) return INCREDIBLE;
        if (damage * 10 >= maxHp) return GREAT;
        if (damage * 100 >= maxHp * 3) return GOOD;
        return 0;
    }

    /** One frame of a number counting up to its real value. */
    static float count(float shown, int actual, float dt) {
        if (actual <= shown) return actual;
        float next = shown + (actual - shown) * (1 - (float) Math.exp(-7 * dt));
        return actual - next < 1 ? actual : next;
    }
}
