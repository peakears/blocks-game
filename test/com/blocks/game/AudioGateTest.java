package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Test;

public class AudioGateTest {

    AudioGate a = new AudioGate();

    @Test
    public void playsWhenNothingElseIs() {
        a.opened(false, 1000);
        assertTrue(a.allowed());
    }

    @Test
    public void staysQuietOverSpotify() {
        a.opened(true, 1000);
        assertFalse(a.allowed());
    }

    @Test
    public void aGapBetweenSongsIsNotAnInvitation() {
        a.opened(true, 1000);
        a.poll(false, 200000);
        assertFalse(a.allowed());
        a.poll(false, 900000);
        assertFalse(a.allowed());
    }

    @Test
    public void comingBackToTheGameDuringAGapStaysQuiet() {
        a.opened(true, 1000);
        a.poll(true, 300000);
        a.opened(false, 305000);
        assertFalse(a.allowed());
    }

    @Test
    public void openingItLongAfterTheyStoppedPlaysMusic() {
        a.opened(true, 1000);
        a.opened(false, 1001 + AudioGate.FORGET_MS);
        assertTrue(a.allowed());
    }

    @Test
    public void stopsWhenAnotherAppStartsPlaying() {
        a.opened(false, 1000);
        a.lost(true, 5000);
        assertFalse(a.allowed());
    }

    @Test
    public void turningTheMusicUpTakesItBack() {
        a.opened(true, 1000);
        a.claimed();
        assertTrue(a.allowed());
    }

    @Test
    public void comesBackAfterACall() {
        a.opened(false, 1000);
        a.lost(false, 5000);
        assertFalse(a.allowed());
        a.regained();
        assertTrue(a.allowed());
    }
}
