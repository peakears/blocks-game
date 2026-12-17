package com.blocks.game;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;

public class SaveTest {

    Rogue roundTrip(Rogue r) {
        return (Rogue) Save.decode(new Save(r, false, false, false).encode(), Rogue.class).run;
    }

    @Test
    public void towerRunComesBackAsItWas() {
        Rogue r = new Rogue(new Random(5));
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
        Rogue r = new Rogue(new Random(5));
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
        Lab l = new Lab(new Random(5));
        l.bless(2);
        Lab back = (Lab) Save.decode(new Save(l, false, false, false).encode(), Lab.class).run;
        assertEquals(l.deck.size(), back.deck.size());
        assertEquals(Lab.BOMB, back.deck.get(0).cells.get(0).socket);
        assertEquals(l.target(), back.target());
    }

    @Test
    public void undoingBringsBackTheSamePieces() {
        Rogue r = new Rogue(new Random(9));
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
            new Save(new Rogue(new Random()), true, false, true).encode(),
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
            Save.decode(new Save(new Lab(new Random()), false, false, false).encode(), Rogue.class)
        );
    }
}
