package com.blocks.game;

/**
 * Decides whether the game may play its music, so it never talks over another app. Once we've
 * heard someone else's audio we stay quiet: a gap between two songs looks exactly like silence, and
 * starting our music in that gap would stop their player.
 */
final class AudioGate {

    /** How long after we last heard another app before opening the game may start music again. */
    static final long FORGET_MS = 120000;

    /** Someone else's music or podcast is playing, or was recently. */
    private boolean other;
    private long lastHeard;
    /** Something short has the speaker, like a call or a voice assistant. */
    private boolean interrupted;

    /** The app came to the front. Call before any of our own music starts. */
    void opened(boolean audioPlaying, long now) {
        interrupted = false;
        if (audioPlaying) heard(now);
        else if (now - lastHeard > FORGET_MS) other = false;
    }

    /** Call now and then while we're quiet, to keep track of when they were last playing. */
    void poll(boolean audioPlaying, long now) {
        if (other && audioPlaying) lastHeard = now;
    }

    private void heard(long now) {
        other = true;
        lastHeard = now;
    }

    void lost(boolean forGood, long now) {
        if (forGood) heard(now);
        else interrupted = true;
    }

    void regained() {
        interrupted = false;
    }

    /** The player turned the music up themselves, so they want ours. */
    void claimed() {
        other = interrupted = false;
    }

    boolean allowed() {
        return !other && !interrupted;
    }
}
