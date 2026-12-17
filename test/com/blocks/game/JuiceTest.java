package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Test;

public class JuiceTest {

    @Test
    public void pitchRisesWithComboAndStopsAtAnOctave() {
        assertEquals(1f, Juice.pitch(1), .001f);
        for (int c = 2; c <= 8; c++) assertTrue(Juice.pitch(c) > Juice.pitch(c - 1));
        assertEquals(2f, Juice.pitch(8), .001f);
        assertEquals(2f, Juice.pitch(99), .001f);
    }

    @Test
    public void shakeGrowsWithCombo() {
        assertTrue(Juice.shake(1, 3) > Juice.shake(1, 1));
        assertEquals(1f, Juice.shake(4, 1), 0);
        assertTrue(Juice.shake(1, 99) <= 1);
    }

    @Test
    public void countingUpArrivesExactly() {
        float s = 0;
        for (int i = 0; i < 300; i++) s = Juice.count(s, 840, .016f);
        assertEquals(840f, s, 0);
    }

    @Test
    public void hitsAreGradedAgainstBossHealth() {
        assertEquals(0, Juice.tier(149, 5000));
        assertEquals(Juice.GOOD, Juice.tier(150, 5000));
        assertEquals(Juice.GOOD, Juice.tier(499, 5000));
        assertEquals(Juice.GREAT, Juice.tier(500, 5000));
        assertEquals(Juice.GREAT, Juice.tier(1249, 5000));
        assertEquals(Juice.INCREDIBLE, Juice.tier(1250, 5000));
    }

    @Test
    public void countingSnapsDownOnReset() {
        assertEquals(0f, Juice.count(500, 0, .016f), 0);
    }
}
