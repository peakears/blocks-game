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
        assertEquals(10 + Upgrade.BLAST_POINTS, r.lastPoints);
        // the square beside the bomb went, and the one above it fell into the gap
        assertEquals(3, r.g.board[19][2]);
        assertEquals(0, r.g.board[18][2]);
    }

    @Test
    public void aBombFallThatFinishesARowClearsIt() {
        Game g = new Game();
        g.board = new int[Game.H][Game.W];
        for (int x = 0; x < Game.W; x++) {
            g.board[19][x] = 3;
            if (x != 4) g.board[17][x] = 3;
        }
        g.sock[19][3] = Game.UP_BOMB;
        g.board[18][4] = 3;
        g.board[16][4] = 3;
        g.board[15][4] = 3;
        // row 19 clears, the bomb takes (4,18), and what was above falls in and finishes row 17
        assertEquals(2, g.clearFull());
        // one square is left, resting on the floor
        int left = 0;
        for (int[] row : g.board) for (int v : row) if (v != 0) left++;
        assertEquals(1, left);
        assertEquals(3, g.board[19][4]);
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
        assertEquals(before + Upgrade.COINS, r.coins);
    }

    @Test
    public void multAddsToTheMultiplier() {
        Rogue plain = gap(),
            hot = gap();
        hot.g.upgrades[0][1] = Game.UP_MULT;
        plain.drop();
        hot.drop();
        assertEquals(plain.lastMult + Upgrade.MULT, hot.lastMult);
    }

    @Test
    public void freezeGivesFreePiecesOnAFloor() {
        Rogue r = gap();
        r.g.upgrades[0][3] = Game.UP_FREEZE;
        int before = r.piecesLeft;
        r.drop();
        assertEquals(before + Upgrade.FREE - 1, r.piecesLeft);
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
        assertEquals(Upgrade.FREE - 1, r.lord.stun);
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
            assertNotEquals(r.shop.pickOffers[0], r.shop.pickOffers[1]);
        }
    }

    @Test
    public void aToughFightAlwaysPaysAnUpgrade() {
        for (int seed = 0; seed < 20; seed++) {
            Rogue r = new Rogue(new Rng(seed));
            r.floor = 1;
            r.roomKind = TowerMap.HARD;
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
        for (int v : r.g.upgrades[4]) if (v == r.shop.pickOffers[1] + 1) n++;
        assertEquals(1, n);
    }

    @Test
    public void aShapeHoldsTwoUpgradesAtMost() {
        Rogue r = new Rogue(new Rng(3));
        for (int i = 0; i < Upgrade.MAX_PER_SHAPE; i++) {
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
        assertEquals(1, back.shop.pickChosen);
        assertArrayEquals(r.shop.pickOffers, back.shop.pickOffers);
        assertTrue(back.upgrade(0));
    }

    Rogue shop() {
        Rogue r = new Rogue(new Rng(5));
        r.winFloor();
        r.pick(0);
        r.upgrade(0);
        r.coins = 20;
        return r;
    }

    @Test
    public void theShopSellsOneUpgrade() {
        Rogue r = shop();
        assertEquals(Rogue.SHOP, r.phase);
        assertTrue(r.shop.shopUpgrade >= 0);
    }

    @Test
    public void youPayWhenYouPickTheShape() {
        Rogue r = shop();
        int id = r.shop.shopUpgrade;
        assertTrue(r.buyUpgrade());
        assertEquals(Rogue.PICK, r.phase);
        assertEquals(20, r.coins);
        assertTrue(r.upgrade(6));
        assertEquals(Rogue.SHOP, r.phase);
        assertEquals(20 - Upgrade.PRICE, r.coins);
        int n = 0;
        for (int v : r.g.upgrades[6]) if (v == id + 1) n++;
        assertEquals(1, n);
        assertEquals(-1, r.shop.shopUpgrade);
    }

    @Test
    public void backingOutCostsNothing() {
        Rogue r = shop();
        int id = r.shop.shopUpgrade;
        r.buyUpgrade();
        r.cancelBuy();
        assertEquals(Rogue.SHOP, r.phase);
        assertEquals(20, r.coins);
        assertEquals(id, r.shop.shopUpgrade);
    }

    @Test
    public void youCantBuyWithoutTheCoins() {
        Rogue r = shop();
        r.coins = Upgrade.PRICE - 1;
        assertFalse(r.buyUpgrade());
        assertEquals(Rogue.SHOP, r.phase);
    }

    @Test
    public void rerollingDoesNotBringABoughtUpgradeBack() {
        Rogue r = shop();
        r.buyUpgrade();
        r.upgrade(6);
        r.coins = 50;
        r.reroll();
        assertEquals(-1, r.shop.shopUpgrade);
        assertFalse(r.buyUpgrade());
    }

    @Test
    public void aNewShopSellsAnotherUpgrade() {
        Rogue r = shop();
        r.buyUpgrade();
        r.upgrade(6);
        r.next();
        r.choose(r.map.rooms[1][0] == TowerMap.FIGHT ? 0 : 1);
        r.winFloor();
        assertTrue(r.shop.shopUpgrade >= 0);
    }

    @Test
    public void aPurchaseInProgressSurvivesASave() {
        Rogue r = shop();
        r.buyUpgrade();
        Rogue back = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        assertTrue(back.shop.buying);
        assertEquals(Rogue.PICK, back.phase);
        back.cancelBuy();
        assertEquals(r.shop.shopUpgrade, back.shop.shopUpgrade);
        assertEquals(20, back.coins);
    }

    int landlordCharms(Rogue r) {
        int n = 0;
        for (int id : r.shop.offers) if (Charm.landlord(id)) n++;
        return n;
    }

    @Test
    public void theShopBeforeTheLandlordSellsTwoCharmsMadeForHim() {
        for (int seed = 0; seed < 20; seed++) {
            Rogue r = new Rogue(new Rng(seed));
            r.floor = Rogue.TARGET.length - 1;
            r.startFloor();
            r.winFloor();
            assertEquals(2, landlordCharms(r));
            assertEquals(3, r.shop.offers.size());
            r.coins = 99;
            r.reroll();
            assertEquals(2, landlordCharms(r));
        }
    }

    @Test
    public void otherShopsAndGiftsNeverSellThem() {
        for (int seed = 0; seed < 40; seed++) {
            Rogue r = new Rogue(new Rng(seed));
            r.winFloor();
            assertEquals(0, landlordCharms(r));
            r.coins = 99;
            for (int i = 0; i < 5; i++) {
                r.reroll();
                assertEquals(0, landlordCharms(r));
            }
            r = new Rogue(new Rng(seed));
            r.bless(1);
            r.bless(2);
            for (int id : r.charms) assertFalse(Charm.landlord(id));
        }
    }

    Rogue landlord(int charm) {
        Rogue r = new Rogue(new Rng(9));
        r.floor = Rogue.TARGET.length;
        r.startFloor();
        r.hearts = 1;
        r.charms.add(charm);
        return r;
    }

    @Test
    public void rentControlGivesTwoMorePieces() {
        assertEquals(Landlord.RENT_PIECES + 2, landlord(Charm.RENT_CONTROL).lord.rentPieces());
        assertEquals(Landlord.RENT_PIECES, landlord(Charm.PURIST).lord.rentPieces());
    }

    @Test
    public void theLoopholeTakesOneJunkRowOff() {
        assertEquals(Landlord.RENT_ROWS - 1, landlord(Charm.LOOPHOLE).rentRows());
        Rogue r = landlord(Charm.LOOPHOLE);
        r.lord.angry = true;
        assertEquals(Landlord.ANGRY_RENT_ROWS - 1, r.rentRows());
    }

    @Test
    public void noiseComplaintOnlyHelpsWhileTheClockIsFrozen() {
        Rogue r = landlord(Charm.NOISE_COMPLAINT);
        r.lord.stun = 0;
        assertEquals(1000, r.lord.gain(1000));
        r.lord.stun = 1;
        assertEquals(1500, r.lord.gain(1000));
        Rogue plain = landlord(Charm.PURIST);
        plain.lord.stun = 3;
        assertEquals(1000, plain.lord.gain(1000));
    }

    @Test
    public void theMasterKeyAlwaysHidesAPowerup() {
        Rogue r = landlord(Charm.MASTER_KEY);
        for (int i = 0; i < 100; i++) assertTrue(r.gemRoll());
    }

    @Test
    public void landlordCharmsSurviveASave() {
        Rogue r = landlord(Charm.MASTER_KEY);
        r.charms.add(Charm.RENT_CONTROL);
        Rogue back = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        assertEquals(r.charms, back.charms);
    }

    @Test
    public void everyThirdJunkLineEarnsASweep() {
        Rogue r = landlord(Charm.PURIST);
        r.bag().clear();
        r.junkCleared(1);
        r.junkCleared(1);
        assertEquals(0, r.bag().size());
        assertEquals(2, r.broom);
        r.junkCleared(1);
        assertEquals(1, r.bag().size());
        assertEquals(Rogue.BOMB, (int) r.bag().get(0));
        assertEquals(0, r.broom);
        assertTrue((r.news & Rogue.BROOM) != 0);
    }

    @Test
    public void youCanHoldTwoSweepsAndTheMeterWaits() {
        Rogue r = landlord(Charm.PURIST);
        r.bag().clear();
        r.junkCleared(9);
        // 3 lines at a time: one Sweep per call; a big clear pays one and keeps the rest, capped
        assertEquals(1, r.bag().size());
        r.junkCleared(3);
        assertEquals(2, r.sweeps());
        r.junkCleared(3);
        assertEquals(2, r.sweeps());
        assertEquals(3, r.broom);
        r.bag().remove(0);
        r.junkCleared(0);
        assertEquals(2, r.sweeps());
        assertEquals(0, r.broom);
    }

    @Test
    public void theBroomMeterIsSaved() {
        Rogue r = landlord(Charm.PURIST);
        r.junkCleared(2);
        Rogue back = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        assertEquals(2, back.broom);
    }
}
