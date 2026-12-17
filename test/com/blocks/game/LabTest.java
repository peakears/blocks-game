package com.blocks.game;

import static com.blocks.game.Lab.*;
import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Before;
import org.junit.Test;

public class LabTest {

    Lab l;
    Piece i;

    @Before
    public void setUp() {
        l = new Lab(new Random(3));
        i = l.deck.get(0);
    }

    /** Puts a vertical I in hand above a well in the last column, with n rows ready to clear. */
    void aim(int n) {
        l.hand.set(0, i);
        l.sel = 0;
        l.board = new int[H][W];
        l.sock = new int[H][W];
        l.uid = new int[H][W];
        for (int y = H - n; y < H; y++) for (int x = 0; x < W - 1; x++) l.board[y][x] = 2;
        l.rot = 1;
        l.px = W - 1;
        l.py = 0;
    }

    void reward() {
        l.phase = REWARD;
    }

    @Test
    public void startsWithSevenPiecesAndAHandOfThree() {
        assertEquals(7, l.deck.size());
        assertEquals(3, l.hand.size());
    }

    @Test
    public void handRefillsAfterPlacing() {
        l.place();
        assertEquals(3, l.hand.size());
    }

    @Test
    public void selectingChangesThePiece() {
        Piece second = l.hand.get(1);
        assertTrue(l.select(1));
        assertSame(second, l.piece());
    }

    @Test
    public void plainTetris() {
        aim(4);
        l.place();
        assertEquals(120, l.score);
    }

    @Test
    public void multSocket() {
        i.cells.get(0).socket = MULT;
        aim(4);
        assertEquals(4, l.preview().mult);
    }

    @Test
    public void glassMultipliesThenBreaksOff() {
        i.cells.get(0).socket = GLASS;
        aim(4);
        l.place();
        assertEquals(480, l.score);
        assertEquals(3, i.cells.size());
    }

    @Test
    public void goldPaysWhenCleared() {
        i.cells.get(0).socket = GOLD;
        aim(4);
        l.place();
        assertEquals(5, l.coins);
    }

    @Test
    public void bombTakesNeighbours() {
        i.cells.get(0).socket = BOMB;
        aim(4);
        for (Cell c : i.turned(1))
            if (c.socket == BOMB) {
                int y = H - 4 + c.y;
                if (y == H - 4) l.board[H - 5][W - 2] = 3;
                else l.board[H - 5][W - 2] = 0;
            }
        Result r = l.preview();
        assertEquals(120 + 5 * r.blown, r.points);
    }

    @Test
    public void bombBlowsUpASquareAboveTheLine() {
        for (Cell c : i.cells) c.socket = BOMB;
        aim(4);
        l.board[H - 5][W - 2] = 3;
        Result r = l.preview();
        assertEquals(1, r.blown);
        assertEquals(125, r.points);
    }

    @Test
    public void anchorFillsAHole() {
        l.hand.set(0, i);
        l.sel = 0;
        l.board = new int[H][W];
        i.cells.get(0).socket = ANCHOR;
        l.board[10][0] = 2;
        l.rot = 0;
        l.px = 0;
        l.py = 0;
        l.place();
        assertNotEquals(0, l.board[H - 1][0]);
        assertEquals(0, l.board[9][0]);
    }

    @Test
    public void previewChangesNothing() {
        i.cells.get(0).socket = GLASS;
        aim(4);
        l.preview();
        assertEquals(4, i.cells.size());
        assertEquals(2, l.board[H - 1][0]);
        assertEquals(0, l.score);
    }

    @Test
    public void previewMatchesPlacing() {
        i.cells.get(1).socket = MULT;
        i.cells.get(2).socket = GLASS;
        aim(3);
        int expected = l.preview().total();
        l.place();
        assertEquals(expected, l.score);
    }

    @Test
    public void rotatingFourTimesIsTheSameShape() {
        Piece t = l.deck.get(2);
        for (int k = 0; k < 4; k++) {
            assertEquals(t.cells.get(k).x, t.turned(4).get(k).x);
            assertEquals(t.cells.get(k).y, t.turned(4).get(k).y);
        }
    }

    @Test
    public void sawRemovesASquare() {
        reward();
        assertTrue(l.apply(SAW, i, 0, 0));
        assertEquals(3, i.cells.size());
    }

    @Test
    public void sawStopsAtTwoSquares() {
        i.cells.remove(0);
        i.cells.remove(0);
        reward();
        assertFalse(l.apply(SAW, i, i.cells.get(0).x, 0));
    }

    @Test
    public void glueAddsASquare() {
        reward();
        assertTrue(l.apply(GLUE, i, 0, 1));
        assertEquals(5, i.cells.size());
    }

    @Test
    public void glueMustTouchThePiece() {
        reward();
        assertFalse(l.apply(GLUE, i, 0, 4));
    }

    @Test
    public void glueOnTheTopNormalizes() {
        reward();
        assertTrue(l.apply(GLUE, i, 0, -1));
        for (Cell c : i.cells) assertTrue(c.x >= 0 && c.y >= 0);
    }

    @Test
    public void copierKeepsSockets() {
        i.cells.get(0).socket = BOMB;
        reward();
        assertTrue(l.apply(COPY, i, 0, 0));
        Piece twin = l.deck.get(7);
        assertEquals(BOMB, twin.cells.get(0).socket);
        assertNotEquals(i.cells.get(0).uid, twin.cells.get(0).uid);
    }

    @Test
    public void applyingMovesToTheNextFloor() {
        reward();
        l.apply(BOMB - 1, i, 0, 0);
        assertEquals(1, l.floor);
        assertEquals(PLAY, l.phase);
    }

    @Test
    public void laterFloorsStartWithRubble() {
        l.floor = 4;
        l.startFloor();
        int filled = 0;
        for (int v : l.board[H - 1]) if (v == GARBAGE) filled++;
        assertTrue(filled >= 8);
    }

    @Test
    public void motherGivesABomb() {
        l.bless(1);
        assertEquals(BOMB, i.cells.get(0).socket);
        assertEquals(7, l.deck.size());
    }

    @Test
    public void riskyGiftGivesTwoBombsAndRaisesTargets() {
        l.bless(2);
        assertEquals(8, l.deck.size());
        assertEquals(150, l.target());
    }

    @Test
    public void targetsOnlyGoUp() {
        for (int k = 1; k < TARGET.length; k++) assertTrue(TARGET[k] > TARGET[k - 1]);
    }

    @Test
    public void runningOutOfPiecesLoses() {
        l.piecesLeft = 1;
        l.place();
        assertEquals(LOST, l.phase);
    }

    @Test
    public void rerollCostsCoins() {
        reward();
        assertFalse(l.reroll());
        l.coins = 5;
        assertTrue(l.reroll());
        assertEquals(0, l.coins);
    }

    @Test
    public void puzzleFloorsHaveNoGravity() {
        l.tick(60000);
        assertEquals(0, l.py);
    }

    @Test
    public void bossHasGravity() {
        l.floor = TARGET.length;
        l.startFloor();
        l.tick(800);
        assertEquals(1, l.py);
    }

    @Test
    public void bossDies() {
        l.floor = TARGET.length;
        l.startFloor();
        l.hp = 100;
        aim(4);
        l.place();
        assertEquals(WON, l.phase);
    }

    @Test
    public void landlordRaisesTheFloor() {
        l.floor = TARGET.length;
        l.startFloor();
        l.py = 5;
        l.raiseFloor();
        int filled = 0;
        for (int v : l.board[H - 1]) if (v == GARBAGE) filled++;
        assertEquals(9, filled);
    }
}
