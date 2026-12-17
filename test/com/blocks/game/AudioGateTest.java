package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Test;

public class AudioGateTest {

    AudioGate a = new AudioGate();

    @Test
    public void playsWhenNothingElseIs() {
        a.opened(false);
        assertTrue(a.allowed());
    }

    @Test
    public void staysQuietOverSpotifyUntilItStops() {
        a.opened(true);
        assertFalse(a.allowed());
        a.poll(true);
        assertFalse(a.allowed());
        a.poll(false);
        assertTrue(a.allowed());
    }

    @Test
    public void stopsWhenAnotherAppStartsPlaying() {
        a.opened(false);
        a.lost(true);
        assertFalse(a.allowed());
    }

    @Test
    public void comesBackAfterACall() {
        a.opened(false);
        a.lost(false);
        assertFalse(a.allowed());
        a.regained();
        assertTrue(a.allowed());
    }
}
