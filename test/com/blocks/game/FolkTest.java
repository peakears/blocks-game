package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Test;

public class FolkTest {

    /** A run standing on the floor where this character lives. */
    Rogue on(int id, boolean tough) {
        int floor = 0;
        for (int f = 0; f < Folk.BY_FLOOR.length; f++) for (int o : Folk.BY_FLOOR[f])
            if (o == id) floor = f;
        long seed = 1;
        while (Folk.at(seed, floor) != id) seed++;
        Rogue r = new Rogue(new Rng(5));
        r.cast.seed = seed;
        r.floor = floor;
        r.roomKind = tough ? TowerMap.HARD : TowerMap.FIGHT;
        r.startFloor();
        return r;
    }

    int junkRows(Rogue r) {
        int n = 0;
        for (int y = 0; y < Game.H; y++) {
            int junk = 0;
            for (int v : r.g.board[y]) if (v == Rogue.GARBAGE) junk++;
            if (junk == Game.W - 1) n++;
        }
        return n;
    }

    @Test
    public void aSeedOfZeroMeansNoCharacters() {
        Rogue r = new Rogue(new Rng(3));
        for (int f = 0; f < 3; f++) {
            r.floor = f;
            assertEquals(-1, r.folk());
        }
    }

    @Test
    public void everyoneCanBeOnTheirFloorAndTheBossHasNone() {
        for (int f = 0; f < Folk.BY_FLOOR.length; f++) for (int id : Folk.BY_FLOOR[f]) {
            Rogue r = on(id, false);
            assertEquals(id, r.folk());
        }
        Rogue r = on(Folk.BOYG, false);
        r.floor = Rogue.TARGET.length;
        assertEquals(-1, r.folk());
        long seed = 77;
        assertEquals(Folk.at(seed, 1), Folk.at(seed, 1));
    }

    @Test
    public void everyoneHasTheirWords() {
        int n = Folk.NAME.length;
        assertEquals(n, Folk.ARRIVE.length);
        assertEquals(n, Folk.DEFEAT.length);
        assertEquals(n, Folk.TWIST.length);
        assertEquals(n, Folk.TOUGH.length);
        assertEquals(n, Folk.SHORT.length);
    }

    @Test
    public void theTrollGuardLeavesAPillar() {
        Rogue r = on(Folk.TROLL, false);
        int col = r.g.board[Game.H - 1][4] == Rogue.GARBAGE ? 4 : 5;
        for (int i = 0; i < 3; i++) assertEquals(Rogue.GARBAGE, r.g.board[Game.H - 1 - i][col]);
        assertEquals(0, r.g.board[Game.H - 4][col]);
        Rogue t = on(Folk.TROLL, true);
        col = t.g.board[Game.H - 1][4] == Rogue.GARBAGE ? 4 : 5;
        assertEquals(Rogue.GARBAGE, t.g.board[Game.H - 5][col]);
    }

    @Test
    public void mrsWebbWebsTheBottomRows() {
        assertEquals(2, junkRows(on(Folk.WEBB, false)));
        assertEquals(3, junkRows(on(Folk.WEBB, true)));
    }

    @Test
    public void theHummerRepeatsEveryThirdPiece() {
        Rogue r = on(Folk.HUMMER, false);
        assertEquals(3, r.g.repeatEvery);
        assertEquals(r.g.next, (int) r.g.ahead.get(0));
        assertEquals(2, on(Folk.HUMMER, true).g.repeatEvery);
        assertEquals(0, on(Folk.BOYG, false).g.repeatEvery);
    }

    @Test
    public void theBardHalvesSingles() {
        Rogue r = on(Folk.BARD, false);
        assertEquals(50, r.cast.points(1, 100));
        assertEquals(100, r.cast.points(2, 100));
        assertEquals(25, on(Folk.BARD, true).cast.points(1, 100));
    }

    @Test
    public void sirRestingsArmourWearsOff() {
        Rogue r = on(Folk.KNIGHT, false);
        assertEquals(3, r.cast.armour);
        for (int i = 0; i < 3; i++) assertEquals(50, r.cast.points(2, 100));
        assertEquals(100, r.cast.points(2, 100));
        assertEquals(5, on(Folk.KNIGHT, true).cast.armour);
    }

    @Test
    public void theButtonMoulderMeltsASquare() {
        Rogue r = on(Folk.MOULDER, false);
        r.g.board = new int[Game.H][Game.W];
        r.g.board[19][0] = 3;
        for (int i = 0; i < 5; i++) r.cast.turn();
        assertEquals(3, r.g.board[19][0]);
        r.cast.turn();
        assertEquals(Rogue.GARBAGE, r.g.board[19][0]);
        assertTrue((r.news & Rogue.BUTTONED) != 0);
    }

    @Test
    public void theRatNibblesButNeverTakesTheLastCoin() {
        Rogue r = on(Folk.RAT, false);
        r.coins = 5;
        for (int i = 0; i < 6; i++) r.cast.turn();
        assertEquals(4, r.coins);
        assertTrue((r.news & Rogue.NIBBLED) != 0);
        r.coins = 1;
        for (int i = 0; i < 6; i++) r.cast.turn();
        assertEquals(1, r.coins);
        Rogue t = on(Folk.RAT, true);
        t.coins = 5;
        for (int i = 0; i < 4; i++) t.cast.turn();
        assertEquals(4, t.coins);
    }

    @Test
    public void fogAndLiesOnlyHappenForTheirCharacter() {
        Rogue r = on(Folk.BOYG, false);
        assertTrue(r.fog());
        assertFalse(r.hideLanding());
        assertTrue(on(Folk.BOYG, true).hideLanding());
        assertFalse(on(Folk.BARD, false).fog());
        Rogue m = on(Folk.MIMIC, false);
        m.g.pieces = 6;
        assertTrue(m.liar());
        m.g.pieces = 7;
        assertFalse(m.liar());
        m.g.pieces = 12;
        assertFalse(m.liar());
        Rogue tm = on(Folk.MIMIC, true);
        tm.g.pieces = 12;
        assertTrue(tm.liar());
    }

    @Test
    public void aFloorStillPlaysThroughWithACharacter() {
        Rogue r = on(Folk.KNIGHT, false);
        int before = r.piecesLeft;
        r.drop();
        assertEquals(before - 1, r.piecesLeft);
        assertEquals(1, r.cast.tick);
    }

    @Test
    public void characterStateSurvivesASave() {
        Rogue r = on(Folk.HUMMER, true);
        r.cast.tick = 3;
        r.cast.armour = 2;
        Rogue back = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        assertEquals(r.cast.seed, back.cast.seed);
        assertEquals(Folk.HUMMER, back.folk());
        assertEquals(3, back.cast.tick);
        assertEquals(2, back.cast.armour);
        assertEquals(2, back.g.repeatEvery);
    }
}
