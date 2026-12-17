package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Before;
import org.junit.Test;

public class AwardsTest {

    Game g;

    @Before
    public void setUp() {
        g = new Game();
        g.lines = 12;
    }

    void expect(String title, long ms) {
        assertEquals(title, Awards.pick(g, ms)[0]);
    }

    @Test
    public void ordinaryGame() {
        expect("Respectable, honestly", 120000);
    }

    @Test
    public void shortGame() {
        expect("Speedrunning failure", 20000);
    }

    @Test
    public void noLines() {
        g.lines = 0;
        expect("Technically played Tetris", 120000);
    }

    @Test
    public void manyLines() {
        g.lines = 100;
        expect("Touch grass", 600000);
    }

    @Test
    public void tetrises() {
        g.tetrises = 4;
        expect("Long boy respecter", 120000);
    }

    @Test
    public void combos() {
        g.maxCombo = 4;
        expect("Combo merchant", 120000);
    }

    @Test
    public void bombs() {
        g.used[Powerups.BOMB] = 3;
        expect("Bomb enthusiast", 120000);
    }

    @Test
    public void rewind() {
        g.used[Powerups.REWIND] = 1;
        expect("Time criminal", 120000);
    }

    @Test
    public void secondWind() {
        g.saves = 1;
        expect("Should be dead", 120000);
    }

    @Test
    public void griegBeatsEverything() {
        g.saves = 1;
        g.griegsSurvived = 1;
        expect("Survived Grieg", 120000);
    }

    @Test
    public void statsResetBetweenGames() {
        g.saves = g.griegsSurvived = g.tetrises = g.maxCombo = 3;
        g.used[0] = 3;
        g.reset();
        assertEquals(0, g.saves + g.griegsSurvived + g.tetrises + g.maxCombo + g.used[0]);
    }
}
