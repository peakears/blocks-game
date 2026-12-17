package com.blocks.game;

import static com.blocks.game.Powerups.*;
import static org.junit.Assert.*;

import org.junit.Before;
import org.junit.Test;

public class PartyTest {

    Game g;

    @Before
    public void setUp() {
        g = new Game();
        g.party = true;
        g.reset();
        g.piecePower = g.nextPower = -1;
    }

    void fill(int y) {
        for (int x = 0; x < Game.W; x++) g.board[y][x] = 1;
    }

    @Test
    public void clearingARowTriggersItsPowerup() {
        for (int x = 0; x < Game.W; x++) g.board[19][x] = x == 5 ? 0 : 1;
        g.power[19][0] = FREEZE + 1;
        g.type = 0;
        g.rot = 1;
        g.px = 3;
        g.py = 16;
        g.place();
        assertTrue(g.freezeMs > 0);
    }

    @Test
    public void powerupsMoveDownWithTheirRow() {
        fill(19);
        g.board[18][2] = 3;
        g.power[18][2] = LASER + 1;
        g.clearFull();
        assertEquals(LASER + 1, g.power[19][2]);
        assertEquals(0, g.power[18][2]);
    }

    @Test
    public void bombClearsThreeByThree() {
        for (int y = 10; y < 15; y++) for (int x = 2; x < 7; x++) g.board[y][x] = 1;
        g.activate(BOMB, 4, 12);
        assertEquals(9, g.blasted.size());
        assertEquals(0, g.board[11][3]);
        assertEquals(1, g.board[10][2]);
    }

    @Test
    public void bombStaysInsideTheBoard() {
        g.activate(BOMB, 0, 19);
        g.activate(BOMB, 9, 0);
    }

    @Test
    public void laserClearsTheTallestColumn() {
        g.board[19][2] = 1;
        for (int y = 8; y < 20; y++) g.board[y][7] = 1;
        g.activate(LASER, 0, 0);
        for (int y = 0; y < 20; y++) assertEquals(0, g.board[y][7]);
        assertEquals(1, g.board[19][2]);
    }

    @Test
    public void freezeSlowsGravity() {
        g.activate(FREEZE, 0, 0);
        g.type = 1;
        g.rot = 0;
        g.px = 3;
        g.py = 0;
        g.tick(2000);
        assertEquals(0, g.py);
        g.tick(500);
        assertEquals(1, g.py);
    }

    @Test
    public void freezeWearsOff() {
        g.activate(FREEZE, 0, 0);
        g.tick(FREEZE_MS);
        assertEquals(0, g.freezeMs);
    }

    @Test
    public void longBoysGivesThreeIPieces() {
        g.activate(LONG_BOYS, 0, 0);
        for (int i = 0; i < 3; i++) {
            g.spawn();
            assertEquals(0, g.type);
        }
        assertEquals(0, g.longLeft);
    }

    @Test
    public void gravityFillsHoles() {
        g.board[10][3] = 2;
        g.activate(GRAVITY, 0, 0);
        assertEquals(2, g.board[19][3]);
        assertEquals(0, g.board[10][3]);
    }

    @Test
    public void gravityClearsLinesItCompletes() {
        for (int x = 0; x < Game.W; x++) g.board[x == 4 ? 12 : 19][x] = 1;
        g.activate(GRAVITY, 0, 0);
        assertEquals(1, g.lines);
        assertEquals(0, g.stackHeight());
    }

    @Test
    public void secondWindSavesATopOut() {
        g.shield = true;
        for (int y = 0; y < 20; y++) fill(y);
        g.spawn();
        assertFalse(g.over);
        assertFalse(g.shield);
        assertEquals(10, g.stackHeight());
    }

    @Test
    public void withoutSecondWindATopOutEndsTheGame() {
        for (int y = 0; y < 20; y++) fill(y);
        g.spawn();
        assertTrue(g.over);
    }

    @Test
    public void onlyOneSecondWindAtATime() {
        g.shield = true;
        assertFalse(g.allowed(SECOND_WIND));
    }

    @Test
    public void rewindRestoresAnEarlierBoard() {
        g.tick(1);
        g.board[19][0] = 5;
        g.activate(REWIND, 0, 0);
        assertEquals(0, g.board[19][0]);
        assertFalse(g.rewindFrames.isEmpty());
    }

    @Test
    public void historyKeepsAboutTenSeconds() {
        g.freezeMs = 0;
        for (int i = 0; i < 40; i++) {
            g.type = 1;
            g.rot = 0;
            g.px = 3;
            g.py = 0;
            g.tick(1000);
        }
        assertEquals(REWIND_SECONDS + 1, g.history.size());
    }

    @Test
    public void butterfingersLasts() {
        g.clock = CURSED_NOT_BEFORE_MS;
        g.activate(BUTTERFINGERS, 0, 0);
        assertEquals(BUTTERFINGERS_MS, g.butterMs);
    }

    @Test
    public void noCursesInTheFirstTwoMinutes() {
        g.clock = CURSED_NOT_BEFORE_MS - 1;
        assertFalse(g.allowed(BUTTERFINGERS));
        g.activate(BUTTERFINGERS, 4, 10);
        assertEquals(0, g.butterMs);
        assertTrue(g.fired.contains(BOMB));
    }

    @Test
    public void noCursesInDanger() {
        g.clock = CURSED_NOT_BEFORE_MS;
        g.board[5][0] = 1;
        assertFalse(g.allowed(BUTTERFINGERS));
    }

    @Test
    public void timedEffectsDoNotStack() {
        g.clock = CURSED_NOT_BEFORE_MS;
        g.activate(FREEZE, 0, 0);
        g.activate(BUTTERFINGERS, 0, 0);
        assertEquals(0, g.butterMs);
        g.tick(FREEZE_MS);
        assertTrue(g.butterMs > 0);
    }

    @Test
    public void gagsRunForFifteenSeconds() {
        g.clock = CURSED_NOT_BEFORE_MS;
        for (int id : new int[] { CLOVER, DISCO, SIXTY_FOUR, GRIEG }) {
            g.activate(id, 0, 0);
            assertEquals(id, g.gag);
            g.tick(GAG_MS);
            assertEquals(-1, g.gag);
        }
    }

    @Test
    public void youNeverGetIrishDiscoGrieg() {
        g.clock = CURSED_NOT_BEFORE_MS;
        g.activate(CLOVER, 0, 0);
        g.activate(DISCO, 0, 0);
        g.activate(GRIEG, 0, 0);
        assertEquals(CLOVER, g.gag);
        assertEquals(2, g.queued.size());
    }

    @Test
    public void noGriegInTheFirstTwoMinutes() {
        assertFalse(g.allowed(GRIEG));
    }

    @Test
    public void noGriegInDanger() {
        g.clock = CURSED_NOT_BEFORE_MS;
        g.board[5][0] = 1;
        assertFalse(g.allowed(GRIEG));
    }

    @Test
    public void powerupGuaranteedAfterDrySpell() {
        g.sincePower = GUARANTEED_AFTER - 1;
        assertTrue(g.rollPower() >= 0);
    }

    @Test
    public void noPowerupsOutsidePartyMode() {
        Game classic = new Game();
        for (int i = 0; i < 500; i++) {
            classic.board = new int[Game.H][Game.W];
            classic.spawn();
            assertEquals(-1, classic.nextPower);
        }
    }
}
