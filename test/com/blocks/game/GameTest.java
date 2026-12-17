package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Before;
import org.junit.Test;

public class GameTest {

    static final int I = 0,
        O = 1,
        T = 2;
    Game g;

    @Before
    public void setUp() {
        g = new Game();
    }

    void piece(int type, int rot, int x, int y) {
        g.type = type;
        g.rot = rot;
        g.px = x;
        g.py = y;
    }

    /** Fills the bottom n rows except column 5, then drops a vertical I into the gap. */
    void clearRows(int n) {
        for (int y = Game.H - n; y < Game.H; y++) for (int x = 0; x < Game.W; x++) g.board[y][x] =
            x == 5 ? 0 : 1;
        piece(I, 1, 3, Game.H - 4);
        g.place();
    }

    // Spawning
    @Test
    public void startsEmpty() {
        for (int[] row : g.board) for (int v : row) assertEquals(0, v);
        assertEquals(0, g.score);
        assertEquals(0, g.lines);
        assertEquals(1, g.level);
        assertFalse(g.over);
    }

    @Test
    public void bagContainsEveryPieceOnce() {
        boolean[] seen = new boolean[7];
        for (int i = 0; i < 7; i++) {
            assertFalse(seen[g.type]);
            seen[g.type] = true;
            g.spawn();
        }
    }

    @Test
    public void blockedSpawnEndsGame() {
        for (int y = 0; y < 3; y++) for (int x = 0; x < Game.W; x++) g.board[y][x] = 1;
        g.spawn();
        assertTrue(g.over);
    }

    // Movement
    @Test
    public void movesLeftAndRight() {
        piece(T, 0, 3, 5);
        assertTrue(g.move(-1));
        assertEquals(2, g.px);
        assertTrue(g.move(1));
        assertEquals(3, g.px);
    }

    @Test
    public void stopsAtLeftWall() {
        piece(T, 0, 0, 5);
        assertFalse(g.move(-1));
    }

    @Test
    public void stopsAtRightWall() {
        piece(T, 0, 7, 5);
        assertFalse(g.move(1));
    }

    @Test
    public void stopsAtOtherBlocks() {
        piece(T, 0, 3, 5);
        g.board[6][2] = 1;
        assertFalse(g.move(-1));
    }

    @Test
    public void cannotMoveAfterGameOver() {
        piece(T, 0, 3, 5);
        g.over = true;
        assertFalse(g.move(1));
    }

    // Rotation
    @Test
    public void fourRotationsReturnToStart() {
        for (int t = 0; t < 7; t++) assertArrayEquals(Game.cells(t, 0), Game.cells(t, 4));
    }

    @Test
    public void rotatesInOpenSpace() {
        piece(T, 0, 3, 5);
        g.rotate();
        assertEquals(1, g.rot);
    }

    @Test
    public void kicksOffWall() {
        piece(I, 1, -2, 5);
        assertTrue(g.fits(1, -2, 5));
        g.rotate();
        assertEquals(2, g.rot);
        assertTrue(g.fits(g.rot, g.px, g.py));
    }

    @Test
    public void noRotationWhenBoxedIn() {
        for (int[] row : g.board) java.util.Arrays.fill(row, 1);
        piece(T, 0, 3, 5);
        for (int[] c : Game.cells(T, 0)) g.board[5 + c[1]][3 + c[0]] = 0;
        g.rotate();
        assertEquals(0, g.rot);
    }

    // Dropping
    @Test
    public void ghostLandsOnFloor() {
        piece(O, 0, 3, 0);
        assertEquals(18, g.ghostY());
    }

    @Test
    public void ghostLandsOnStack() {
        piece(O, 0, 3, 0);
        g.board[10][4] = 1;
        assertEquals(8, g.ghostY());
    }

    @Test
    public void softDropScoresOnePoint() {
        piece(O, 0, 3, 0);
        g.softDrop();
        assertEquals(1, g.py);
        assertEquals(1, g.score);
    }

    @Test
    public void softDropDoesNothingOnFloor() {
        piece(O, 0, 3, 18);
        g.softDrop();
        assertEquals(18, g.py);
        assertEquals(0, g.score);
    }

    @Test
    public void hardDropLocksAndScoresTwoPerRow() {
        piece(O, 0, 3, 0);
        g.hardDrop();
        assertEquals(36, g.score);
        assertEquals(O + 1, g.board[19][4]);
    }

    // Gravity and locking
    @Test
    public void fallsAfterInterval() {
        piece(O, 0, 3, 0);
        g.tick(799);
        assertEquals(0, g.py);
        g.tick(1);
        assertEquals(1, g.py);
    }

    @Test
    public void fallsFasterAtHigherLevels() {
        piece(O, 0, 3, 0);
        g.level = 10;
        g.tick(200);
        assertEquals(1, g.py);
    }

    @Test
    public void locksAfterDelay() {
        piece(O, 0, 3, 18);
        int before = g.pieces;
        g.tick(499);
        assertEquals(before, g.pieces);
        g.tick(1);
        assertEquals(before + 1, g.pieces);
    }

    @Test
    public void movingResetsLockDelay() {
        piece(O, 0, 3, 18);
        int before = g.pieces;
        g.tick(400);
        g.move(1);
        g.tick(400);
        assertEquals(before, g.pieces);
    }

    @Test
    public void wigglingCannotStallForever() {
        piece(O, 0, 3, 18);
        int before = g.pieces;
        for (int i = 0; i < 40 && g.pieces == before; i++) {
            g.tick(400);
            if (g.pieces == before) g.move(i % 2 == 0 ? 1 : -1);
        }
        assertEquals(before + 1, g.pieces);
    }

    @Test
    public void allowsFifteenLockResets() {
        piece(O, 0, 3, 18);
        int before = g.pieces;
        for (int i = 0; i < 15; i++) {
            g.tick(400);
            g.move(i % 2 == 0 ? 1 : -1);
        }
        assertEquals(before, g.pieces);
        g.tick(400);
        g.move(-1);
        g.tick(100);
        assertEquals(before + 1, g.pieces);
    }

    @Test
    public void fallingToNewRowRestoresLockResets() {
        g.board[19][4] = 1;
        piece(O, 0, 3, 17);
        int before = g.pieces;
        for (int i = 0; i < 15; i++) {
            g.tick(400);
            g.move(0);
        }
        g.board[19][4] = 0;
        g.softDrop();
        for (int i = 0; i < 15; i++) {
            g.tick(400);
            g.move(0);
        }
        assertEquals(before, g.pieces);
    }

    // Line clears and scoring
    @Test
    public void single() {
        clearRows(1);
        assertEquals(1, g.lines);
        assertEquals(100, g.score);
    }

    @Test
    public void twoLines() {
        clearRows(2);
        assertEquals(2, g.lines);
        assertEquals(300, g.score);
    }

    @Test
    public void threeLines() {
        clearRows(3);
        assertEquals(3, g.lines);
        assertEquals(500, g.score);
    }

    @Test
    public void tetris() {
        clearRows(4);
        assertEquals(4, g.lines);
        assertEquals(800, g.score);
    }

    @Test
    public void scoreScalesWithLevel() {
        g.level = 3;
        clearRows(1);
        assertEquals(300, g.score);
    }

    @Test
    public void incompleteRowStays() {
        g.board[19][0] = 1;
        piece(O, 0, 3, 10);
        g.place();
        assertEquals(0, g.lines);
        assertEquals(1, g.board[19][0]);
    }

    @Test
    public void rowsAboveShiftDown() {
        for (int x = 0; x < Game.W; x++) g.board[19][x] = x == 5 ? 0 : 1;
        g.board[15][0] = 7;
        piece(I, 1, 3, 16);
        g.place();
        assertEquals(7, g.board[16][0]);
        assertEquals(0, g.board[15][0]);
    }

    @Test
    public void clearsNonAdjacentRows() {
        for (int y : new int[] { 17, 19 })
            for (int x = 0; x < Game.W; x++) g.board[y][x] = x == 5 ? 0 : 1;
        g.board[18][0] = 6;
        piece(I, 1, 3, 16);
        g.place();
        assertEquals(2, g.lines);
        assertEquals(6, g.board[19][0]);
    }

    // Combos and levels
    @Test
    public void consecutiveClearsBuildCombo() {
        clearRows(1);
        g.board = new int[Game.H][Game.W];
        clearRows(1);
        assertEquals(2, g.combo);
        assertEquals(250, g.score);
    }

    @Test
    public void lockWithoutClearResetsCombo() {
        clearRows(1);
        g.board = new int[Game.H][Game.W];
        piece(O, 0, 3, 18);
        g.place();
        assertEquals(0, g.combo);
    }

    @Test
    public void levelUpEveryTenLines() {
        g.lines = 9;
        clearRows(1);
        assertEquals(2, g.level);
    }

    // Reset
    @Test
    public void resetClearsEverything() {
        clearRows(4);
        g.over = true;
        g.reset();
        assertEquals(0, g.score);
        assertEquals(0, g.lines);
        assertEquals(0, g.combo);
        assertEquals(1, g.level);
        assertFalse(g.over);
    }
}
