package com.blocks.game;

import static org.junit.Assert.*;

import org.junit.Test;

public class AudioGateTest {

    AudioGate a = new AudioGate(false);

    @Test
    public void playsWhenNothingElseIs() {
        a.opened(false);
        assertTrue(a.allowed());
    }

    @Test
    public void staysQuietOverSpotify() {
        a.opened(true);
        assertFalse(a.allowed());
    }

    @Test
    public void aGapBetweenSongsIsNotAnInvitation() {
        a.opened(true);
        a.opened(false);
        assertFalse(a.allowed());
    }

    @Test
    public void stillQuietAfterTheAppIsRelaunched() {
        a.opened(true);
        AudioGate relaunched = new AudioGate(a.otherAudio());
        relaunched.opened(false);
        assertFalse(relaunched.allowed());
    }

    @Test
    public void stopsWhenAnotherAppStartsPlaying() {
        a.opened(false);
        a.lost(true);
        assertFalse(a.allowed());
    }

    @Test
    public void turningTheMusicUpTakesItBack() {
        a.opened(true);
        a.claimed();
        assertTrue(a.allowed());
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
