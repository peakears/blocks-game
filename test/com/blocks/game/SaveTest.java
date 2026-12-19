package com.blocks.game;

import static org.junit.Assert.*;

import java.io.File;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;

public class SaveTest {

    Rogue roundTrip(Rogue r) {
        return (Rogue) Save.decode(new Save(r, false, false, false).encode(), Rogue.class).run;
    }

    @Test
    public void towerRunComesBackAsItWas() {
        Rogue r = new Rogue(new Rng(5));
        r.bless(1);
        for (int i = 0; i < 4; i++) {
            r.g.hardDrop();
            r.afterLock();
        }
        r.coins = 23;
        Rogue back = roundTrip(r);
        assertEquals(23, back.coins);
        assertEquals(r.charms, back.charms);
        assertEquals(r.piecesLeft, back.piecesLeft);
        assertEquals(r.g.type, back.g.type);
        assertArrayEquals(r.g.board, back.g.board);
    }

    @Test
    public void reloadingDoesNotRerollWhatComesNext() {
        Rogue r = new Rogue(new Rng(5));
        String saved = new Save(r, false, false, false).encode();
        Rogue a = (Rogue) Save.decode(saved, Rogue.class).run,
            b = (Rogue) Save.decode(saved, Rogue.class).run;
        for (int i = 0; i < 12; i++) {
            a.g.board = new int[Game.H][Game.W];
            b.g.board = new int[Game.H][Game.W];
            a.g.hardDrop();
            b.g.hardDrop();
            assertEquals(a.g.next, b.g.next);
        }
    }

    @Test
    public void labKeepsYourCustomPieces() {
        Lab l = new Lab(new Rng(5));
        l.bless(2);
        Lab back = (Lab) Save.decode(new Save(l, false, false, false).encode(), Lab.class).run;
        assertEquals(l.deck.size(), back.deck.size());
        assertEquals(Lab.BOMB, back.deck.get(0).cells.get(0).socket);
        assertEquals(l.target(), back.target());
    }

    @Test
    public void undoingBringsBackTheSamePieces() {
        Rogue r = new Rogue(new Rng(9));
        String before = new Save(r, false, false, false).encode();
        int type = r.g.type,
            next = r.g.next;
        r.g.hardDrop();
        r.afterLock();
        Rogue undone = (Rogue) Save.decode(before, Rogue.class).run;
        assertEquals(type, undone.g.type);
        assertEquals(next, undone.g.next);
        undone.g.hardDrop();
        undone.afterLock();
        assertEquals(r.g.next, undone.g.next);
    }

    @Test
    public void screenStateIsKept() {
        Save s = Save.decode(
            new Save(new Rogue(new Rng(3)), true, false, true).encode(),
            Rogue.class
        );
        assertTrue(s.mother && s.intro && !s.gift);
    }

    @Test
    public void junkIsIgnored() {
        assertNull(Save.decode(null, Rogue.class));
        assertNull(Save.decode("", Rogue.class));
        assertNull(Save.decode("not a save", Rogue.class));
        assertNull(Save.decode("abcd", Rogue.class));
    }

    @Test
    public void aLabSaveIsNotATowerSave() {
        assertNull(
            Save.decode(new Save(new Lab(new Rng(3)), false, false, false).encode(), Rogue.class)
        );
    }

    /** A run in the middle of the Landlord fight, with something in every part of the save. */
    Rogue midFight() {
        Rogue r = new Rogue(new Rng(11));
        r.charms.add(Charm.PURIST);
        r.charms.add(Charm.DOUBLE_DIP);
        r.floor = Rogue.TARGET.length;
        r.startFloor();
        r.lord.raiseFloor(true);
        r.hp = 3240;
        r.coins = 14;
        r.lord.strikes = 1;
        r.lord.rentIn = 4;
        r.swaps = 2;
        r.bag().add(Rogue.BOMB);
        r.totalLines = 31;
        r.bestMove = 1800;
        r.bestLines = 4;
        return r;
    }

    @Test
    public void everythingAboutABossFightComesBack() {
        Rogue r = midFight();
        Rogue back = roundTrip(r);
        assertEquals(
            new Save(r, false, false, false).encode(),
            new Save(back, false, false, false).encode()
        );
        assertEquals(3240, back.hp);
        assertEquals(1, back.lord.strikes);
        assertEquals(Arrays.asList(Rogue.BOMB), back.bag());
        assertArrayEquals(r.g.power, back.g.power);
    }

    @Test
    public void charmsAreSavedByName() {
        String json = new Save(midFight(), false, false, false).encode();
        assertTrue(json.contains("\"charms\":[\"purist\",\"double_dip\"]"));
        assertTrue(json.startsWith("{\"version\":1,"));
    }

    @Test
    public void aFieldThatDidntExistYetGetsItsDefault() {
        String json = new Save(midFight(), false, false, false).encode();
        Rogue back = (Rogue) Save.decode(json.replace("\"swaps\":2,", ""), Rogue.class).run;
        assertEquals(Rogue.MAX_SWAPS, back.swaps);
    }

    @Test
    public void aFieldWeDontKnowIsIgnored() {
        String json = new Save(midFight(), false, false, false).encode();
        assertNotNull(
            Save.decode(json.replace("\"coins\":14", "\"coins\":14,\"map\":[1,2]"), Rogue.class)
        );
    }

    @Test
    public void aCharmWeRemovedIsDropped() {
        String json = new Save(midFight(), false, false, false).encode();
        Rogue back = (Rogue) Save.decode(json.replace("double_dip", "retired"), Rogue.class).run;
        assertEquals(Arrays.asList(Charm.PURIST), back.charms);
    }

    @Test
    public void aSaveFromANewerVersionIsNotGuessedAt() {
        String json = new Save(midFight(), false, false, false).encode();
        assertNull(Save.decode(json.replace("\"version\":1", "\"version\":999"), Rogue.class));
    }

    @Test
    public void halfASaveIsNotASave() {
        String json = new Save(midFight(), false, false, false).encode();
        for (int n = 0; n < json.length(); n += 7) assertNull(
            Save.decode(json.substring(0, n), Rogue.class)
        );
    }

    @Test
    public void reloadingDoesNotRerollTheShopOrTheJunk() {
        String json = new Save(midFight(), false, false, false).encode();
        Rogue a = (Rogue) Save.decode(json, Rogue.class).run,
            b = (Rogue) Save.decode(json, Rogue.class).run;
        a.shop.stock();
        b.shop.stock();
        assertEquals(a.shop.offers, b.shop.offers);
        a.lord.raiseFloor(true);
        b.lord.raiseFloor(true);
        assertArrayEquals(a.g.board, b.g.board);
        assertArrayEquals(a.g.power, b.g.power);
    }

    static class Memory implements SaveSlot.Store {

        final Map<String, String> m = new HashMap<String, String>();

        public String get(String key) {
            return m.containsKey(key) ? m.get(key) : "";
        }

        public void put(String key, String value) {
            m.put(key, value);
        }
    }

    Memory disk = new Memory();
    SaveSlot slot = new SaveSlot(disk, "run", Rogue.class);

    void write(int coins) {
        Rogue r = midFight();
        r.coins = coins;
        slot.write(new Save(r, false, false, false));
    }

    int loadedCoins() {
        return ((Rogue) slot.load().run).coins;
    }

    @Test
    public void theLatestSaveWins() {
        write(1);
        write(2);
        assertEquals(2, loadedCoins());
    }

    @Test
    public void aCorruptSaveFallsBackToTheOneBefore() {
        write(1);
        write(2);
        disk.put("run", "{\"version\":1,\"mo");
        assertEquals(1, loadedCoins());
        assertFalse(slot.broken);
    }

    @Test
    public void aCorruptSaveDoesNotReplaceAGoodBackup() {
        write(1);
        write(2);
        disk.put("run", "garbage");
        write(3);
        disk.put("run", "garbage");
        assertEquals(1, loadedCoins());
    }

    @Test
    public void ifNothingLoadsWeSaySoAndKeepTheFile() {
        disk.put("run", "from the future");
        assertNull(slot.load());
        assertTrue(slot.broken);
        assertEquals("from the future", disk.get("run_unreadable"));
    }

    @Test
    public void noSaveIsNotABrokenSave() {
        assertNull(slot.load());
        assertFalse(slot.broken);
    }

    @Test
    public void aFinishedRunDoesNotComeBackFromTheBackup() {
        write(1);
        write(2);
        slot.clear();
        assertNull(slot.load());
        assertFalse(slot.broken);
    }

    /**
     * Saves written by every version we've released. If this fails, the change you're making would
     * cost players their run. Don't edit the files: add a default or a migration.
     */
    @Test
    public void everyReleasedSaveStillLoads() throws Exception {
        File[] releases = new File("test/fixtures/saves").listFiles();
        int loaded = 0;
        for (File release : releases)
            for (File f : release.listFiles()) {
                String json = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                Class<?> type = f.getName().startsWith("lab") ? Lab.class : Rogue.class;
                assertNotNull(f.getPath() + " no longer loads", Save.decode(json, type));
                loaded++;
            }
        assertTrue(loaded >= 3);
    }

    void fields(Class<?> type, String expected) {
        Set<String> actual = new TreeSet<String>();
        for (Field f : type.getDeclaredFields())
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) actual.add(f.getName());
        assertEquals(
            "Fields on " +
                type.getSimpleName() +
                " changed. If a new one should survive closing the app, add it to write() and read(). Then update this list.",
            new TreeSet<String>(Arrays.asList(expected.split(" "))).toString(),
            actual.toString()
        );
    }

    /** So nobody adds a field and forgets to decide whether it's saved. */
    @Test
    public void newFieldsHaveToBeThoughtAbout() {
        fields(
            Rogue.class,
            "bag bestLines bestMove broom cast charms coins counted floor g hearts hp lastFired lastMult lastPoints lord lostWhy map news phase piecesLeft rng roomKind scale score shop skipped swaps totalLines undoUsed"
        );
        fields(Cast.class, "armour r seed tick");
        fields(TowerMap.class, "note r rooms took");
        fields(
            Shop.class,
            "buying interest offers payout pickChosen pickOffers r rerollCost shopUpgrade"
        );
        fields(
            Landlord.class,
            "angry cushion evictions frenzyMs junkMs mode noticeMs r rentIn rentPaid strikes stun"
        );
        fields(
            Lab.class,
            "angry board coins combo deck draw fall floor hand hp last lock lostWhy nextUid offers phase piecesLeft px py rentMs resets rng rot scale score sel sock uid undoUsed"
        );
    }

    @Test
    public void theTowerMapAndHeartsComeBack() {
        Rogue r = new Rogue(new Rng(4));
        r.winFloor();
        claim(r);
        claim(r);
        r.next();
        r.hearts = 2;
        r.map.rooms[1][0] = TowerMap.REST;
        r.map.rooms[1][1] = TowerMap.FIGHT;
        r.choose(0);
        Rogue back = roundTrip(r);
        assertEquals(Rogue.MAP, back.phase);
        assertEquals(1, back.floor);
        assertEquals(3, back.hearts);
        assertEquals(r.map.note, back.map.note);
        assertArrayEquals(r.map.rooms[1], back.map.rooms[1]);
        assertArrayEquals(r.map.rooms[2], back.map.rooms[2]);
        assertArrayEquals(r.map.took, back.map.took);
        back.proceed();
        assertEquals(2, back.floor);
    }

    @Test
    public void aRetryScreenComesBack() {
        Rogue r = new Rogue(new Rng(4));
        r.lose("Out of pieces");
        Rogue back = roundTrip(r);
        assertEquals(Rogue.RETRY, back.phase);
        assertEquals(2, back.hearts);
        back.retry();
        assertEquals(Rogue.PLAY, back.phase);
    }

    @Test
    public void aSaveWithNoTowerStillLoads() {
        String json = new Save(new Rogue(new Rng(4)), false, false, false).encode();
        int from = json.indexOf("\"tower\":"),
            to = json.indexOf("\"charms\":");
        String old = json.substring(0, from) + json.substring(to);
        assertFalse(old.contains("\"tower\":{"));
        Rogue back = (Rogue) Save.decode(old, Rogue.class).run;
        assertEquals(Rogue.MAX_HEARTS, back.hearts);
        assertEquals(TowerMap.FIGHT, back.map.rooms[0][0]);
    }

    /** The first floor always pays an upgrade; take one so the test can carry on to the shop. */
    static void claim(Rogue r) {
        if (r.phase != Rogue.PICK) return;
        r.pick(0);
        r.upgrade(0);
    }
}
