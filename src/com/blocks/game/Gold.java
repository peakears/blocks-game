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
    static final int CHRISTMAS = 6,
        NEW_YEAR = 7;

    static boolean seasonal(int theme) {
        return theme == CHRISTMAS || theme == NEW_YEAR;
    }

    /** Christmas is all of December. New Year's runs from Boxing Day to the end of January. */
    static boolean inSeason(int theme, int month, int day) {
        if (theme == CHRISTMAS) return month == Calendar.DECEMBER;
        if (theme == NEW_YEAR) return (
            (month == Calendar.DECEMBER && day >= 26) || month == Calendar.JANUARY
        );
        return false;
    }

    static boolean available(int theme, int[] stats, int month, int day, boolean owned) {
        if (seasonal(theme)) return owned || inSeason(theme, month, day);
        return Achievements.unlocked(theme, stats);
    }

    static int achievementsDone(int[] stats) {
        int n = 0;
        for (Achievements.Achievement a : Achievements.ALL) if (a.done(stats)) n++;
        return n;
    }
}
