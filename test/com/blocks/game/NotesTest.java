package com.blocks.game;

import static com.blocks.game.Notes.*;
import static org.junit.Assert.*;

import org.junit.Test;

public class NotesTest {

    @Test
    public void everySongHasACostAndDescription() {
        assertEquals(SONG.length, COST.length);
        assertEquals(SONG.length, DESC.length);
    }

    @Test
    public void originalIsFree() {
        assertEquals(0, COST[0]);
    }

    @Test
    public void homeThemeIsFree() {
        assertTrue(free(CLIMB));
        assertFalse(canBuy(CLIMB, 999, false));
    }

    @Test
    public void needsEnoughNotes() {
        assertFalse(canBuy(3, COST[3] - 1, false));
        assertTrue(canBuy(3, COST[3], false));
    }

    @Test
    public void cannotBuyTwice() {
        assertFalse(canBuy(3, 999, true));
    }

    @Test
    public void onlySecretsCountAsSecrets() {
        int[] stats = new int[Achievements.KEY.length];
        stats[Achievements.LINES] = 100000;
        assertEquals(0, secretsDone(stats));
        stats[Achievements.LANDLORDS] = 1;
        assertEquals(1, secretsDone(stats));
    }

    @Test
    public void motherRemembersHowYouDied() {
        assertEquals("That was quick.", Mother.line("floor1", 0));
        assertEquals("I never liked that man.", Mother.line("landlord", 0));
        assertTrue(Mother.line("", 0).contains("Edvard"));
    }

    @Test
    public void motherRecognisesARegular() {
        assertEquals("You again. Have you eaten?", Mother.line("lost", 10));
        assertFalse(Mother.line("lost", 9).contains("eaten"));
    }
}
