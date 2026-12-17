package com.blocks.game;

import static com.blocks.game.Gold.*;
import static org.junit.Assert.*;

import java.util.Calendar;
import org.junit.Test;

public class GoldTest {

    int[] stats = new int[Achievements.KEY.length];

    @Test
    public void christmasIsFreeAllDecember() {
        assertTrue(available(CHRISTMAS, stats, Calendar.DECEMBER, false));
    }

    @Test
    public void christmasIsLockedTheRestOfTheYear() {
        for (int m = Calendar.JANUARY; m < Calendar.DECEMBER; m++) assertFalse(
            available(CHRISTMAS, stats, m, false)
        );
    }

    @Test
    public void owningItKeepsItAllYear() {
        for (int m = Calendar.JANUARY; m <= Calendar.DECEMBER; m++) assertTrue(
            available(CHRISTMAS, stats, m, true)
        );
    }

    @Test
    public void otherThemesStillFollowAchievements() {
        assertFalse(available(1, stats, Calendar.DECEMBER, true));
        stats[Achievements.LINES] = 100;
        assertTrue(available(1, stats, Calendar.JUNE, false));
    }

    @Test
    public void countsFinishedAchievements() {
        assertEquals(0, achievementsDone(stats));
        stats[Achievements.LINES] = 1000;
        assertEquals(2, achievementsDone(stats));
    }
}
