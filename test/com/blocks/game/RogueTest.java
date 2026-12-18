package com.blocks.game;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Before;
import org.junit.Test;

public class RogueTest {

    Rogue r;

    @Before
    public void setUp() {
        r = new Rogue(new Rng(1));
    }

    /** Fills the bottom n rows except the last column, then drops a vertical I into it. */
    void clear(int n, int color) {
        Game g = r.g;
        g.board = new int[Game.H][Game.W];
        for (int y = Game.H - 4; y < Game.H; y++) {
            boolean full = y >= Game.H - n;
            for (int x = 0; x < Game.W - 1; x++) g.board[y][x] = full || x > 0 ? color : 0;
        }
        g.type = 0;
        g.rot = 1;
        g.px = Game.W - 3;
        g.py = 0;
        g.events = 0;
        g.hardDrop();
        r.afterLock();
    }

    void boss() {
        r.hearts = 1;
        r.floor = Rogue.TARGET.length;
        r.startFloor();
    }

    /** Sets up a clear of n rows without dropping the piece yet. */
    void aim(int n) {
        Game g = r.g;
        g.board = new int[Game.H][Game.W];
        for (int y = Game.H - n; y < Game.H; y++) for (int x = 0; x < Game.W - 1; x++) g.board[y][
            x
        ] = Rogue.RED;
        g.type = 0;
        g.rot = 1;
        g.px = Game.W - 3;
        g.py = 0;
        g.events = 0;
    }

    @Test
    public void previewMatchesWhatPlacingScores() {
        for (int n = 1; n <= 4; n++) {
            r = new Rogue(new Rng(1));
            r.charms.add(Rogue.RED_SCARE);
            r.charms.add(Rogue.BASEMENT);
            r.charms.add(Rogue.PURIST);
            r.g.combo = 2;
            aim(n);
            int[] p = r.preview();
            r.g.hardDrop();
            r.afterLock();
            assertEquals(p[0] * p[1], r.score);
        }
    }

    @Test
    public void aPieceCanTuckUnderAnOverhang() {
        Game g = r.g;
        g.board = new int[Game.H][Game.W];
        for (int x = 0; x < 4; x++) g.board[16][x] = 1;
        g.type = 1;
        g.rot = 0;
        g.px = 5;
        g.py = 0;
        for (int i = 0; i < 17; i++) g.softDrop();
        for (int i = 0; i < 8; i++) g.move(-1);
        assertEquals(-1, g.px);
        g.hardDrop();
        assertEquals(2, g.board[19][0]);
    }

    @Test
    public void aLoweredPieceCanBeLiftedBackUp() {
        r.g.board = new int[Game.H][Game.W];
        r.g.py = 8;
        r.g.lift();
        assertEquals(7, r.g.py);
    }

    @Test
    public void linesAreCountedForTheWholeRun() {
        clear(2, 1);
        r.startFloor();
        clear(3, 1);
        assertEquals(5, r.totalLines);
    }

    @Test
    public void furtherRunsRankHigher() {
        int nothing = r.rank();
        r.score = 100;
        int some = r.rank();
        assertTrue(some > nothing);
        r.floor = 1;
        r.score = 0;
        assertTrue(r.rank() > some);
        boss();
        int fresh = r.rank();
        r.hp = 1240;
        assertTrue(r.rank() > fresh);
        assertEquals("Best: Landlord, 1240 health left", r.describe());
        r.phase = Rogue.WON;
        assertEquals(Integer.MAX_VALUE, r.rank());
    }

    @Test
    public void swappingTradesWithTheNextPiece() {
        r.g.type = 3;
        r.g.next = 5;
        assertTrue(r.swap());
        assertEquals(5, r.g.type);
        assertEquals(3, r.g.next);
        assertEquals(2, r.swaps);
    }

    @Test
    public void threeSwapsAFloor() {
        for (int i = 0; i < 3; i++) assertTrue(r.swap());
        assertFalse(r.swap());
        r.startFloor();
        assertEquals(3, r.swaps);
    }

    @Test
    public void anIncredibleHitGivesASwapBack() {
        boss();
        r.swaps = 1;
        r.charms.add(Rogue.VIOLIN);
        r.charms.add(Rogue.PURIST);
        r.charms.add(Rogue.MINIMALIST);
        clear(4, 1);
        assertEquals(2, r.swaps);
    }

    @Test
    public void clearingJunkWithAPowerupInItFillsTheBag() {
        boss();
        aim(1);
        r.g.power[Game.H - 1][2] = Rogue.BOMB + 1;
        r.g.hardDrop();
        r.afterLock();
        assertEquals(1, r.bag().size());
        assertEquals(Rogue.BOMB, (int) r.bag().get(0));
    }

    @Test
    public void theBagHoldsThree() {
        boss();
        for (int i = 0; i < 3; i++) r.bag().add(Rogue.LONG_BOY);
        aim(1);
        r.g.power[Game.H - 1][2] = Rogue.BOMB + 1;
        r.g.hardDrop();
        r.afterLock();
        assertEquals(3, r.bag().size());
        assertFalse(r.bag().contains(Rogue.BOMB));
    }

    @Test
    public void junkPowerupsRiseWithTheJunk() {
        boss();
        r.g.board = new int[Game.H][Game.W];
        r.g.py = 5;
        r.raiseFloor(true);
        int[] gem = r.g.power[Game.H - 1].clone();
        r.raiseFloor();
        assertArrayEquals(gem, r.g.power[Game.H - 2]);
        for (int v : r.g.power[Game.H - 1]) assertEquals(0, v);
    }

    @Test
    public void rerollChangesThePiece() {
        r.bag().add(Rogue.REROLL_PIECE);
        int was = r.g.type;
        assertTrue(r.usePower(0));
        assertNotEquals(was, r.g.type);
        assertTrue(r.bag().isEmpty());
    }

    @Test
    public void longBoyIsAnIPiece() {
        r.bag().add(Rogue.LONG_BOY);
        r.g.type = 4;
        assertTrue(r.usePower(0));
        assertEquals(0, r.g.type);
    }

    @Test
    public void bombRemovesTheBottomTwoRows() {
        r.bag().add(Rogue.BOMB);
        r.g.board = new int[Game.H][Game.W];
        r.g.board[19][0] = 1;
        r.g.board[18][0] = 1;
        r.g.board[17][0] = 3;
        assertTrue(r.usePower(0));
        assertEquals(3, r.g.board[19][0]);
        assertEquals(0, r.g.board[18][0]);
    }

    @Test
    public void nothingWorksDuringTheCountdown() {
        boss();
        strikeOut();
        r.bag().add(Rogue.BOMB);
        assertFalse(r.swap());
        assertFalse(r.usePower(0));
    }

    /** One drop away from topping out, in the middle of an eviction. */
    void aboutToTopOut() {
        boss();
        strikeOut();
        r.tick(Rogue.NOTICE_MS);
        Game g = r.g;
        g.board = new int[Game.H][Game.W];
        for (int y = 2; y < Game.H; y++) for (int x = 0; x < Game.W - 1; x++) g.board[y][x] = 1;
        g.type = 1;
        g.rot = 0;
        g.px = 3;
        g.py = 0;
        g.events = 0;
    }

    @Test
    public void aFlickThatTopsYouOutEndsTheRunBeforeItCanBeSaved() {
        aboutToTopOut();
        r.drop();
        Rogue loaded = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        assertEquals(Rogue.LOST, loaded.phase);
    }

    @Test
    public void aDropIsOnlyCountedOnce() {
        clear(1, 1);
        int perClear = r.score;
        r = new Rogue(new Rng(1));
        aim(1);
        r.drop();
        r.afterLockKeepingEvents();
        assertEquals(perClear, r.score);
        assertEquals(1, r.totalLines);
    }

    @Test
    public void aDeadBoardThatWasSavedAsPlayingEndsOnLoad() {
        aboutToTopOut();
        r.g.hardDrop();
        assertTrue(r.g.over);
        Rogue loaded = (Rogue) Save.decode(
            new Save(r, false, false, false).encode(),
            Rogue.class
        ).run;
        loaded.settle();
        assertEquals(Rogue.LOST, loaded.phase);
    }

    @Test
    public void settlingAHealthyRunChangesNothing() {
        r.settle();
        assertEquals(Rogue.PLAY, r.phase);
    }

    /** Plays ms of an eviction on a board kept clear, and says whether junk came up. */
    boolean junkWithin(long ms) {
        r.g.board = new int[Game.H][Game.W];
        r.g.py = 3;
        r.tick(ms);
        for (int v : r.g.board[Game.H - 1]) if (v == Rogue.GARBAGE) return true;
        return false;
    }

    @Test
    public void pausingDoesNotResetTheJunkTimer() {
        boss();
        strikeOut();
        r.tick(Rogue.NOTICE_MS);
        assertFalse(junkWithin(Rogue.FRENZY_JUNK_MS - 1000));
        r.brace();
        r.tick(Rogue.NOTICE_MS);
        assertTrue(junkWithin(1000));
    }

    @Test
    public void everyEvictionStartsWithAFullJunkTimer() {
        boss();
        r.junkMs = 5;
        strikeOut();
        r.tick(Rogue.NOTICE_MS);
        assertEquals(Rogue.FRENZY_JUNK_MS, r.junkMs);
    }

    /** Sets off a bomb with an O piece at (2, py) and one block at (3, blockRow). */
    void bombWith(int py, int blockRow) {
        Game g = r.g;
        g.board = new int[Game.H][Game.W];
        g.board[blockRow][3] = 3;
        g.type = 1;
        g.rot = 0;
        g.px = 2;
        g.py = py;
        g.events = 0;
        r.bag().add(Rogue.BOMB);
        assertTrue(r.usePower(0));
        assertTrue(g.fits(g.rot, g.px, g.py));
    }

    @Test
    public void bombLeavesThePieceAloneIfNothingLandsOnIt() {
        bombWith(5, 15);
        assertEquals(5, r.g.py);
    }

    @Test
    public void bombMovesATuckedPieceDownWithItsOverhang() {
        bombWith(10, 8);
        assertEquals(12, r.g.py);
        assertEquals(2, r.g.px);
        r.g.hardDrop();
        assertEquals("the overhang is still there", 3, r.g.board[10][3]);
    }

    @Test
    public void bombSendsThePieceToTheTopIfItCantMoveDown() {
        bombWith(18, 16);
        assertEquals(0, r.g.py);
        assertEquals(3, r.g.px);
    }

    @Test
    public void pausingLateInTheCountdownStartsItOver() {
        boss();
        strikeOut();
        r.tick(Rogue.NOTICE_MS - 100);
        r.brace();
        assertEquals(Rogue.NOTICE_MS, r.noticeMs);
        r.tick(500);
        assertFalse(r.live());
    }

    @Test
    public void pausingOutsideAnEvictionStartsNoCountdown() {
        boss();
        r.brace();
        assertEquals(Rogue.TURNS, r.mode);
    }

    @Test
    public void previewChangesNothing() {
        aim(2);
        int[][] before = Game.copy(r.g.board);
        r.preview();
        assertArrayEquals(before, r.g.board);
        assertEquals(0, r.score);
    }

    @Test
    public void previewIsEmptyWhenNothingClears() {
        r.g.board = new int[Game.H][Game.W];
        assertNull(r.preview());
    }

    @Test
    public void basePoints() {
        clear(1, 1);
        assertEquals(10, r.score);
    }

    @Test
    public void oneTetrisIsNotEnoughForFloorOne() {
        clear(4, 1);
        assertEquals(120, r.score);
        assertEquals(Rogue.PLAY, r.phase);
    }

    @Test
    public void reachingTheTargetOpensTheShop() {
        r.score = r.target() - 120;
        clear(4, 1);
        claim(r);
        assertEquals(Rogue.SHOP, r.phase);
    }

    @Test
    public void targetsAndPiecesGetTighter() {
        for (int i = 1; i < Rogue.TARGET.length; i++) {
            assertTrue(Rogue.TARGET[i] > Rogue.TARGET[i - 1]);
            assertTrue(Rogue.PIECES[i] < Rogue.PIECES[i - 1]);
        }
    }

    @Test
    public void onlyCharmsThatDidSomethingFire() {
        r.charms.add(Rogue.PURIST);
        r.charms.add(Rogue.DOUBLE_DIP);
        assertEquals(1 << Rogue.DOUBLE_DIP, r.fired(2, 0, false));
        assertEquals(1 << Rogue.PURIST, r.fired(4, 0, false));
        assertEquals(0, r.fired(1, 0, false));
    }

    @Test
    public void remembersTheBestMove() {
        clear(4, 1);
        assertEquals(120, r.bestMove);
        assertEquals(4, r.bestLines);
    }

    @Test
    public void shopSaysWhatIsNext() {
        assertEquals("Next: floor 2 \u00b7 420 points \u00b7 28 pieces", r.nextUp());
        r.floor = 2;
        assertEquals("Next: The Landlord \u00b7 5000 health", r.nextUp());
    }

    @Test
    public void aNewFloorGivesTheUndoBack() {
        r.undoUsed = true;
        r.startFloor();
        assertFalse(r.undoUsed);
    }

    @Test
    public void motherGivesCoins() {
        r.bless(0);
        assertEquals(15, r.coins);
    }

    @Test
    public void motherGivesACommonCharm() {
        r.bless(1);
        assertEquals(1, r.charms.size());
        assertTrue(Rogue.PRICE[r.charms.get(0)] < 8);
    }

    @Test
    public void riskyGiftIsRareAndMakesEverythingHarder() {
        r.bless(2);
        assertTrue(Rogue.PRICE[r.charms.get(0)] >= 8);
        assertEquals(188, r.target());
        boss();
        assertEquals(6250, r.hp);
    }

    @Test
    public void purist() {
        r.charms.add(Rogue.PURIST);
        clear(4, 1);
        assertEquals(600, r.score);
    }

    @Test
    public void doubleDip() {
        r.charms.add(Rogue.DOUBLE_DIP);
        clear(2, 1);
        assertEquals(120, r.score);
    }

    @Test
    public void basementTriplesBottomRow() {
        r.charms.add(Rogue.BASEMENT);
        clear(1, 1);
        assertEquals(30, r.score);
    }

    @Test
    public void redScareCountsRed() {
        r.charms.add(Rogue.RED_SCARE);
        clear(1, Rogue.RED);
        assertEquals(10 * (1 + 9), r.score);
    }

    @Test
    public void procrastinatorOnlyAtTheEnd() {
        r.charms.add(Rogue.PROCRASTINATOR);
        assertEquals(1, r.mult(1, 1, 0));
        r.piecesLeft = 5;
        assertEquals(11, r.mult(1, 1, 0));
    }

    @Test
    public void violinTriples() {
        r.charms.add(Rogue.VIOLIN);
        assertEquals(6, r.mult(1, 2, 0));
    }

    @Test
    public void minimalistCountsEmptySlots() {
        r.charms.add(Rogue.MINIMALIST);
        assertEquals(9, r.mult(1, 1, 0));
    }

    @Test
    public void cheapskateIsCapped() {
        r.charms.add(Rogue.CHEAPSKATE);
        r.coins = 500;
        assertEquals(7, r.mult(1, 1, 0));
    }

    @Test
    public void comboAddsMult() {
        assertEquals(3, r.mult(1, 3, 0));
    }

    @Test
    public void runningOutOfPiecesEndsTheRun() {
        r.hearts = 1;
        r.piecesLeft = 1;
        r.g.events = 0;
        r.g.hardDrop();
        r.afterLock();
        assertEquals(Rogue.LOST, r.phase);
    }

    @Test
    public void winningOnTheLastPieceCounts() {
        r.piecesLeft = 1;
        r.score = r.target() - 120;
        clear(4, 1);
        claim(r);
        assertEquals(Rogue.SHOP, r.phase);
    }

    @Test
    public void toppingOutEndsTheRun() {
        r.hearts = 1;
        r.g.over = true;
        r.g.events = Game.LOCK;
        r.afterLock();
        assertEquals(Rogue.LOST, r.phase);
    }

    @Test
    public void payoutIncludesUnusedPiecesAndInterest() {
        r.coins = 12;
        r.winFloor();
        claim(r);
        assertEquals(12 + Rogue.PAYOUT + 10 + 2, r.coins);
    }

    @Test
    public void buyingSpendsCoins() {
        r.coins = 100;
        r.winFloor();
        claim(r);
        int id = r.offers.get(0),
            before = r.coins;
        assertTrue(r.buy(0));
        assertTrue(r.has(id));
        assertEquals(before - Rogue.PRICE[id], r.coins);
    }

    @Test
    public void cannotBuyWhenBroke() {
        r.winFloor();
        claim(r);
        r.coins = 0;
        assertFalse(r.buy(0));
    }

    @Test
    public void cannotBuyWithFullSlots() {
        r.winFloor();
        claim(r);
        r.coins = 100;
        for (int i = 0; i < 5; i++) r.charms.add(-1);
        assertFalse(r.buy(0));
    }

    @Test
    public void sellingGivesHalfBack() {
        r.charms.add(Rogue.VIOLIN);
        r.winFloor();
        claim(r);
        int before = r.coins;
        assertTrue(r.sell(0));
        assertEquals(before + 5, r.coins);
    }

    @Test
    public void rerollGetsMoreExpensive() {
        r.winFloor();
        claim(r);
        r.coins = 20;
        assertTrue(r.reroll());
        assertTrue(r.reroll());
        assertEquals(15, r.coins);
    }

    @Test
    public void nextFloorResetsTheBoard() {
        r.score = r.target() - 120;
        clear(4, 1);
        r.g.board[19][0] = 3;
        claim(r);
        r.next();
        assertEquals(Rogue.MAP, r.phase);
        r.choose(fightSide());
        assertEquals(Rogue.PLAY, r.phase);
        assertEquals(1, r.floor);
        assertEquals(0, r.score);
        assertEquals(0, r.g.stackHeight());
        assertEquals(28, r.piecesLeft);
    }

    @Test
    public void previewMatchesWhatSpawns() {
        int a = r.g.next,
            b = r.g.ahead.get(0),
            c = r.g.ahead.get(1);
        for (int expected : new int[] { a, b, c }) {
            r.g.board = new int[Game.H][Game.W];
            r.g.hardDrop();
            assertEquals(expected, r.g.type);
        }
    }

    @Test
    public void puzzleFloorsHaveNoGravity() {
        int y = r.g.py;
        r.tick(60000);
        assertEquals(y, r.g.py);
    }

    @Test
    public void bossTakesDamage() {
        boss();
        clear(4, 1);
        assertEquals(Rogue.BOSS_HP - 120, r.hp);
        assertEquals(Rogue.PLAY, r.phase);
    }

    @Test
    public void bossGetsAngryAtHalf() {
        boss();
        r.hp = Rogue.BOSS_HP / 2 + 60;
        clear(4, 1);
        assertTrue(r.angry);
    }

    @Test
    public void bossDies() {
        boss();
        r.hp = 100;
        clear(4, 1);
        assertEquals(Rogue.WON, r.phase);
    }

    /** Drops a piece on an empty board, clearing nothing. */
    void dud() {
        Game g = r.g;
        g.board = new int[Game.H][Game.W];
        g.type = 1;
        g.rot = 0;
        g.px = 3;
        g.py = 0;
        g.events = 0;
        g.hardDrop();
        r.afterLock();
    }

    void strikeOut() {
        for (int i = 0; i < Rogue.STRIKES * Rogue.RENT_PIECES; i++) dud();
    }

    @Test
    public void theLandlordWaitsForYou() {
        boss();
        int y = r.g.py;
        r.tick(600000);
        assertEquals(y, r.g.py);
        assertEquals(Rogue.RENT_PIECES, r.rentIn);
    }

    @Test
    public void eachPieceBringsRentCloser() {
        boss();
        dud();
        assertEquals(Rogue.RENT_PIECES - 1, r.rentIn);
    }

    @Test
    public void clearingTwoLinesBlocksTheRent() {
        boss();
        dud();
        clear(2, 1);
        assertEquals(Rogue.PAID, r.news);
        assertEquals(Rogue.RENT_PIECES, r.rentIn);
        assertEquals(0, r.strikes);
    }

    @Test
    public void singlesAddUp() {
        boss();
        clear(1, 1);
        assertEquals(1, r.rentPaid);
        clear(1, 1);
        assertEquals(Rogue.PAID, r.news);
    }

    @Test
    public void missingRentIsJunkAndAStrike() {
        boss();
        for (int i = 0; i < Rogue.RENT_PIECES; i++) dud();
        assertEquals(1, r.strikes);
        assertEquals(Rogue.STRIKE, r.news);
        for (int row = Game.H - 2; row < Game.H; row++) {
            int junk = 0;
            for (int v : r.g.board[row]) if (v == Rogue.GARBAGE) junk++;
            assertEquals(Game.W - 1, junk);
        }
    }

    @Test
    public void angryRentIsDueSooner() {
        boss();
        r.hp = Rogue.BOSS_HP / 2 + 60;
        clear(4, 1);
        assertEquals(Rogue.ANGRY_RENT_PIECES, r.rentIn);
        assertEquals(Rogue.ANGRY_RENT_ROWS, r.rentRows());
    }

    @Test
    public void threeStrikesIsAnEvictionNotice() {
        boss();
        strikeOut();
        assertEquals(Rogue.NOTICE, r.mode);
        assertFalse(r.live());
        r.tick(Rogue.NOTICE_MS);
        assertTrue(r.live());
    }

    @Test
    public void piecesFallDuringAnEviction() {
        boss();
        strikeOut();
        r.tick(Rogue.NOTICE_MS);
        r.g.board = new int[Game.H][Game.W];
        r.g.py = 3;
        r.tick(400);
        assertEquals(4, r.g.py);
    }

    @Test
    public void junkKeepsComingDuringAnEviction() {
        boss();
        strikeOut();
        r.tick(Rogue.NOTICE_MS);
        r.g.board = new int[Game.H][Game.W];
        r.g.py = 3;
        r.junkMs = 10;
        r.tick(20);
        assertEquals(Rogue.GARBAGE, r.g.board[19][0] + r.g.board[19][1] - Rogue.GARBAGE);
    }

    @Test
    public void survivingStunsHimAndWipesYourStrikes() {
        boss();
        strikeOut();
        r.tick(Rogue.NOTICE_MS);
        r.g.board = new int[Game.H][Game.W];
        r.frenzyMs = 10;
        r.tick(20);
        assertEquals(Rogue.TURNS, r.mode);
        assertEquals(0, r.strikes);
        assertEquals(Rogue.STUN_PIECES, r.stun);
        assertEquals(1, r.evictions);
        dud();
        assertEquals(Rogue.STUN_PIECES - 1, r.stun);
        assertEquals(Rogue.RENT_PIECES, r.rentIn);
    }

    @Test
    public void pausingAnEvictionGivesYouACountdownBack() {
        boss();
        strikeOut();
        r.tick(Rogue.NOTICE_MS);
        r.frenzyMs = 12000;
        r.brace();
        assertEquals(Rogue.NOTICE, r.mode);
        assertEquals(12000, r.frenzyMs);
    }

    @Test
    public void raisingIntoTheCeilingEndsTheRun() {
        boss();
        r.g.board[0][0] = 1;
        r.raiseFloor();
        assertEquals(Rogue.LOST, r.phase);
    }

    int fightSide() {
        return r.rooms[r.floor][0] == Rogue.FIGHT ? 0 : 1;
    }

    void toTheMap() {
        r.winFloor();
        claim(r);
        claim(r);
        r.next();
    }

    @Test
    public void failingAFloorCostsAHeartAndOffersARetry() {
        r.piecesLeft = 1;
        r.g.events = 0;
        r.g.hardDrop();
        r.afterLock();
        assertEquals(Rogue.RETRY, r.phase);
        assertEquals(2, r.hearts);
        r.coins = 9;
        r.retry();
        assertEquals(Rogue.PLAY, r.phase);
        assertEquals(0, r.floor);
        assertEquals(0, r.score);
        assertEquals(9, r.coins);
    }

    @Test
    public void theLastHeartEndsTheRun() {
        for (int i = 0; i < Rogue.MAX_HEARTS; i++) {
            r.lose("Out of pieces");
            if (r.phase == Rogue.RETRY) r.retry();
        }
        assertEquals(Rogue.LOST, r.phase);
        assertEquals(0, r.hearts);
    }

    @Test
    public void theLandlordDoesNotGetARetry() {
        r.floor = Rogue.TARGET.length;
        r.startFloor();
        r.lose("You topped out");
        assertEquals(Rogue.LOST, r.phase);
    }

    @Test
    public void everyLevelAfterTheFirstHasAFightAndSomethingElse() {
        toTheMap();
        assertEquals(Rogue.MAP, r.phase);
        for (int level = 1; level < Rogue.TARGET.length; level++) {
            int a = r.rooms[level][0],
                b = r.rooms[level][1];
            assertTrue(a == Rogue.FIGHT || b == Rogue.FIGHT);
            assertTrue(a != b && a >= 0 && b >= 0);
        }
        assertNotEquals(r.rooms[1][0] + r.rooms[1][1], r.rooms[2][0] + r.rooms[2][1]);
    }

    @Test
    public void aToughFightIsBiggerAndPaysDouble() {
        toTheMap();
        int base = r.target();
        r.roomKind = Rogue.HARD;
        assertEquals(Math.round(base * Rogue.HARD_SCALE), r.target());
        r.coins = 0;
        r.piecesLeft = 0;
        r.winFloor();
        claim(r);
        assertEquals(Rogue.PAYOUT * 2, r.coins);
    }

    @Test
    public void restGivesAHeartThenMovesOn() {
        toTheMap();
        r.rooms[1][0] = Rogue.REST;
        r.rooms[1][1] = Rogue.FIGHT;
        r.hearts = 2;
        assertTrue(r.choose(0));
        assertEquals(3, r.hearts);
        assertEquals(Rogue.MAP, r.phase);
        assertFalse(r.choose(1));
        r.proceed();
        assertEquals(2, r.floor);
        assertEquals(Rogue.MAP, r.phase);
    }

    @Test
    public void restWithFullHeartsGivesSomethingElse() {
        toTheMap();
        r.rooms[1][0] = Rogue.REST;
        r.bag().clear();
        r.choose(0);
        assertEquals(Rogue.MAX_HEARTS, r.hearts);
        assertEquals(1, r.bag().size());
    }

    @Test
    public void skippingToTheLandlordStartsHim() {
        toTheMap();
        r.rooms[1][0] = Rogue.MYSTERY;
        r.choose(0);
        r.proceed();
        r.rooms[2][0] = Rogue.REST;
        r.choose(0);
        r.proceed();
        assertTrue(r.boss());
        assertEquals(Rogue.PLAY, r.phase);
    }

    @Test
    public void aMysteryRoomAlwaysGivesSomething() {
        for (int seed = 0; seed < 30; seed++) {
            r = new Rogue(new Rng(seed));
            toTheMap();
            r.rooms[1][0] = Rogue.MYSTERY;
            int coins = r.coins;
            r.choose(0);
            assertTrue(r.note.length() > 0);
            assertTrue(r.coins > coins || r.bag().size() > 0 || r.charms.size() > 0);
        }
    }

    void rentIsMissed() {
        r.rentIn = 1;
        r.rentPaid = 0;
        r.bossTurn(0);
    }

    Rogue landlordWith(int hearts) {
        Rogue b = new Rogue(new Rng(2));
        b.hearts = hearts;
        b.floor = Rogue.TARGET.length;
        b.startFloor();
        return b;
    }

    @Test
    public void twoHeartsBuyAFourthStrike() {
        r = landlordWith(2);
        assertTrue(r.cushion);
        assertEquals(4, r.maxStrikes());
        for (int i = 0; i < 3; i++) {
            r.rentIn = 1;
            r.bossTurn(0);
            assertEquals(i + 1, r.strikes);
            assertEquals(Rogue.TURNS, r.mode);
        }

        r.rentIn = 1;
        r.bossTurn(0);
        assertEquals(4, r.strikes);
        assertEquals(Rogue.NOTICE, r.mode);
    }

    @Test
    public void oneHeartGetsNoExtraStrike() {
        r = landlordWith(1);
        assertFalse(r.cushion);
        assertEquals(3, r.maxStrikes());
        for (int i = 0; i < 3; i++) {
            r.rentIn = 1;
            r.bossTurn(0);
        }
        assertEquals(Rogue.NOTICE, r.mode);
    }

    /** The first floor always pays an upgrade; take one so the test can carry on to the shop. */
    static void claim(Rogue r) {
        if (r.phase != Rogue.PICK) return;
        r.pick(0);
        r.upgrade(0);
    }
}
