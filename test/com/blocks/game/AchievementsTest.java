package com.blocks.game;

import static com.blocks.game.Achievements.*;
import static org.junit.Assert.*;

import org.junit.Test;

public class AchievementsTest {

    int[] total = new int[KEY.length];

    @Test
    public void onlyClassicIsFree() {
        assertTrue(unlocked(0, total));
        for (int i = 1; i < THEMES.length; i++) assertFalse(unlocked(i, total));
    }

    @Test
    public void gameBoyUnlocksAtExactly100Lines() {
        total[LINES] = 99;
        assertFalse(unlocked(1, total));
        total[LINES] = 100;
        assertTrue(unlocked(1, total));
    }

    @Test
    public void everyThemeCanBeUnlocked() {
        java.util.Arrays.fill(total, 1000000);
        for (int i = 0; i < THEMES.length; i++) if (i != Gold.CHRISTMAS) assertTrue(
            unlocked(i, total)
        );
    }

    @Test
    public void statsAddUpAcrossGames() {
        int[] none = new int[KEY.length],
            game = new int[KEY.length];
        game[LINES] = 40;
        merge(total, none, game);
        merge(total, none, game);
        assertEquals(80, total[LINES]);
    }

    @Test
    public void savingTwiceDoesNotDoubleCount() {
        int[] none = new int[KEY.length],
            game = new int[KEY.length];
        game[LINES] = 40;
        merge(total, none, game);
        merge(total, game, game);
        assertEquals(40, total[LINES]);
    }

    @Test
    public void rewardsAreNeverTakenAway() {
        int[] before = new int[KEY.length],
            now = new int[KEY.length];
        total[LINES] = 100;
        before[LINES] = 30;
        merge(total, before, now);
        assertEquals(100, total[LINES]);
    }

    @Test
    public void bestComboIsAMaximum() {
        int[] none = new int[KEY.length],
            game = new int[KEY.length];
        game[BEST_COMBO] = 4;
        merge(total, none, game);
        game[BEST_COMBO] = 2;
        merge(total, none, game);
        assertEquals(4, total[BEST_COMBO]);
    }

    @Test
    public void secretsStartLockedAndUnlockFromTheirStat() {
        int secrets = 0;
        for (Achievement a : ALL) {
            if (!a.secret) continue;
            secrets++;
            int[] s = new int[KEY.length];
            assertFalse(a.done(s));
            s[a.stat] = 1;
            assertTrue(a.done(s));
        }
        assertEquals(3, secrets);
    }

    @Test
    public void snapshotReadsTheGame() {
        Game g = new Game();
        g.lines = 7;
        g.used[Powerups.CLOVER] = 2;
        g.used[Powerups.BOMB] = 1;
        int[] s = of(g);
        assertEquals(7, s[LINES]);
        assertEquals(3, s[POWERUPS]);
        assertEquals(2, s[CLOVERS]);
    }
}
