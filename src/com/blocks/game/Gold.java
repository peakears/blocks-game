package com.blocks.game;

import java.util.Calendar;

/** The all-time currency and the seasonal themes it can buy. No Android. */
public final class Gold {

    private Gold() {}

    // Balance knobs.
    static final int PER_LINE = 1,
        PER_ACHIEVEMENT = 50,
        PER_FLOOR = 20,
        LANDLORD = 100,
        CHRISTMAS_PRICE = 500;
    static final int CHRISTMAS = 6;

    static boolean inSeason(int theme, int month) {
        return theme == CHRISTMAS && month == Calendar.DECEMBER;
    }

    static boolean available(int theme, int[] stats, int month, boolean ownsChristmas) {
        if (theme == CHRISTMAS) return ownsChristmas || inSeason(theme, month);
        return Achievements.unlocked(theme, stats);
    }

    static int achievementsDone(int[] stats) {
        int n = 0;
        for (Achievements.Achievement a : Achievements.ALL) if (a.done(stats)) n++;
        return n;
    }
}
