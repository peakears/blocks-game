package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Test;

public class UpgradeTest {

    /** A flat floor with a four wide gap, and an I piece ready to drop into it from x=3. */
    Rogue gap() {
        Rogue r = new Rogue(new Rng(1));
        r.g.board = new int[Game.H][Game.W];
        for (int x = 0; x < Game.W; x++) if (x < 3 || x > 6) r.g.board[19][x] = 2;
        r.g.type = 0;
        r.g.rot = 0;
        r.g.px = 3;
        r.g.py = 0;
        return r;
    }

    @Test
    public void anUpgradedSquareLandsOnTheBoard() {
        Rogue r = gap();
        r.g.board = new int[Game.H][Game.W];
        r.g.upgrades[0][2] = Game.UP_GOLD;
        r.drop();
        assertEquals(Game.UP_GOLD, r.g.sock[19][5]);
        int n = 0;
        for (int[] row : r.g.sock) for (int v : row) if (v != 0) n++;
        assertEquals(1, n);
    }

    @Test
    public void aBombTakesTheSquaresAroundIt() {
        Rogue r = gap();
        r.g.board[18][2] = 3;
        r.g.board[17][2] = 3;
        r.g.upgrades[0][0] = Game.UP_BOMB;
        r.drop();
        assertEquals(1, r.g.blown);
        assertEquals(10 + Rogue.BLAST_POINTS, r.lastPoints);
        // the square beside the bomb went, and the one two rows up stayed and dropped a row
        assertEquals(0, r.g.board[19][2]);
        assertEquals(3, r.g.board[18][2]);
    }

    @Test
    public void bombsSetOffBombs() {
        Rogue r = gap();
        r.g.board[18][2] = 3;
        r.g.sock[18][2] = Game.UP_BOMB;
        r.g.board[17][1] = 3;
        r.g.upgrades[0][0] = Game.UP_BOMB;
        r.drop();
        // the first bomb takes the second, and the second takes the square beside it
        assertEquals(2, r.g.blown);
        assertEquals(0, r.g.board[18][1]);
    }

    @Test
    public void goldPaysCoins() {
        Rogue r = gap();
        r.g.upgrades[0][1] = Game.UP_GOLD;
        int before = r.coins;
        r.drop();
        assertEquals(before + Rogue.UP_COINS, r.coins);
    }

    @Test
    public void multAddsToTheMultiplier() {
        Rogue plain = gap(),
            hot = gap();
        hot.g.upgrades[0][1] = Game.UP_MULT;
        plain.drop();
        hot.drop();
        assertEquals(plain.lastMult + Rogue.UP_MULT, hot.lastMult);
    }

    @Test
    public void freezeGivesFreePiecesOnAFloor() {
        Rogue r = gap();
        r.g.upgrades[0][3] = Game.UP_FREEZE;
        int before = r.piecesLeft;
        r.drop();
        assertEquals(before + Rogue.UP_FREE - 1, r.piecesLeft);
    }

    @Test
    public void freezeStopsTheRentClockAgainstTheLandlord() {
        Rogue r = gap();
        r.floor = Rogue.TARGET.length;
        r.startFloor();
        r.hearts = 1;
        r.g.board = new int[Game.H][Game.W];
        for (int x = 0; x < Game.W; x++) if (x < 3 || x > 6) r.g.board[19][x] = 2;
        r.g.type = 0;
        r.g.rot = 0;
        r.g.px = 3;
        r.g.py = 0;
        r.g.upgrades[0][3] = Game.UP_FREEZE;
        r.drop();
        // two pieces' worth of rent clock were held, and the one just placed used one up
        assertEquals(Rogue.UP_FREE - 1, r.stun);
    }

    @Test
    public void upgradesOnlyFireWhenTheirRowClears() {
        Rogue r = gap();
        r.g.board[19][4] = 2;
        r.g.upgrades[0][1] = Game.UP_GOLD;
        r.drop();
        assertEquals(0, r.coins);
        assertTrue(r.g.sock[19][4] == 0 || r.g.sock[19][4] == Game.UP_GOLD);
    }

    @Test
    public void theFirstFloorAlwaysPaysAnUpgrade() {
        for (int seed = 0; seed < 20; seed++) {
            Rogue r = new Rogue(new Rng(seed));
            r.winFloor();
            assertEquals(Rogue.PICK, r.phase);
            assertNotEquals(r.pickOffers[0], r.pickOffers[1]);
        }
    }

    @Test
    public void aToughFightAlwaysPaysAnUpgrade() {
        for (int seed = 0; seed < 20; seed++) {
            Rogue r = new Rogue(new Rng(seed));
            r.floor = 1;
            r.roomKind = Rogue.HARD;
            r.startFloor();
            r.winFloor();
            assertEquals(Rogue.PICK, r.phase);
        }
    }

    @Test
    public void aNormalFightSometimesDoes() {
        int got = 0;
        for (int seed = 0; seed < 200; seed++) {
            Rogue r = new Rogue(new Rng(seed));
            r.floor = 1;
            r.startFloor();
            r.winFloor();
            if (r.phase == Rogue.PICK) got++;
        }
        assertTrue("got " + got, got > 30 && got < 90);
    }

    @Test
    public void pickingAnUpgradeThenAShapeFitsItToThatShape() {
        Rogue r = new Rogue(new Rng(3));
        r.winFloor();
        assertFalse(r.upgrade(0));
        assertTrue(r.pick(1));
        assertTrue(r.upgrade(4));
        assertEquals(Rogue.SHOP, r.phase);
        int n = 0;
        for (int v : r.g.upgrades[4]) if (v == r.pickOffers[1] + 1) n++;
        assertEquals(1, n);
    }

    @Test
    public void aShapeHoldsTwoUpgradesAtMost() {
        Rogue r = new Rogue(new Rng(3));
        for (int i = 0; i < Rogue.MAX_PER_SHAPE; i++) {
            r.phase = Rogue.PICK;
            r.pick(0);
            assertTrue(r.upgrade(2));
        }
        r.phase = Rogue.PICK;
        r.pick(0);
        assertFalse(r.canUpgrade(2));
        assertFalse(r.upgrade(2));
        assertEquals(Rogue.PICK, r.phase);
    }

    @Test
    public void upgradesAndTheirSquaresSurviveASave() {
        Rogue r = gap();
        r.g.board = new int[Game.H][Game.W];
        r.g.upgrades[0][1] = Game.UP_BOMB;
        r.g.upgrades[3][0] = Game.UP_MULT;
        r.drop();
        Rogue back = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        assertArrayEquals(r.g.upgrades, back.g.upgrades);
        assertArrayEquals(r.g.sock, back.g.sock);
    }

    @Test
    public void aPendingRewardSurvivesASave() {
        Rogue r = new Rogue(new Rng(8));
        r.winFloor();
        r.pick(1);
        Rogue back = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        assertEquals(Rogue.PICK, back.phase);
        assertEquals(1, back.pickChosen);
        assertArrayEquals(r.pickOffers, back.pickOffers);
        assertTrue(back.upgrade(0));
    }
}
