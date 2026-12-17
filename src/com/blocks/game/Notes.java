package com.blocks.game;

/** The second currency. Earned by doing something impressive, spent in the jukebox. No Android. */
public final class Notes {

    private Notes() {}

    // Balance knobs.
    static final int NEW_BEST = 1,
        LANDLORD = 3,
        SECRET = 2;
    static final String[] SONG = {
        "Original",
        "Music box",
        "Lo-fi",
        "Metal",
        "Christmas",
        "The Climb",
    };
    static final int CLIMB = 5;
    static final String[] DESC = {
        "The 8-bit classic",
        "Slow, tiny, a little haunted",
        "Blocks to relax and study to",
        "Korobeiniki, but angry",
        "Now with sleigh bells",
        "The Blocks theme",
    };
    static final int[] COST = { 0, 3, 5, 8, 5, 0 };

    static boolean canBuy(int song, int notes, boolean owned) {
        return !owned && !free(song) && notes >= COST[song];
    }

    static boolean free(int song) {
        return COST[song] == 0;
    }

    static int secretsDone(int[] stats) {
        int n = 0;
        for (Achievements.Achievement a : Achievements.ALL) if (a.secret && a.done(stats)) n++;
        return n;
    }
}
