package com.blocks.game;

/**
 * Decides whether the game may play its music, so it never talks over another app. A gap between
 * two songs looks exactly like silence, so once we've heard someone else's audio we don't try to
 * guess when they're done: our music stays off until the player turns it back on.
 */
final class AudioGate {

    /** The player is listening to something of their own. Saved between launches. */
    private boolean other;
    /** Something short has the speaker, like a call or a voice assistant. */
    private boolean interrupted;

    AudioGate(boolean other) {
        this.other = other;
    }

    /** The app came to the front. Call before any of our own music starts. */
    void opened(boolean audioPlaying) {
        interrupted = false;
        if (audioPlaying) other = true;
    }

    void lost(boolean forGood) {
        if (forGood) other = true;
        else interrupted = true;
    }

    void regained() {
        interrupted = false;
    }

    /** The player turned the music up themselves, so they want ours. */
    void claimed() {
        other = interrupted = false;
    }

    boolean otherAudio() {
        return other;
    }

    boolean allowed() {
        return !other && !interrupted;
    }
}
