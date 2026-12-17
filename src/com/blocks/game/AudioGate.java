package com.blocks.game;

/** Decides whether the game may play its music, so it never talks over another app. */
final class AudioGate {

    /** Someone else's music or podcast is playing. */
    private boolean other;
    /** Something short has the speaker, like a call or a voice assistant. */
    private boolean interrupted;

    /** The app came to the front. Call before any of our own music starts. */
    void opened(boolean audioAlreadyPlaying) {
        other = audioAlreadyPlaying;
        interrupted = false;
    }

    /** Check now and then while we're quiet: they may have stopped their music. */
    void poll(boolean audioPlaying) {
        if (other && !audioPlaying) other = false;
    }

    void lost(boolean forGood) {
        if (forGood) other = true;
        else interrupted = true;
    }

    void regained() {
        interrupted = false;
    }

    boolean allowed() {
        return !other && !interrupted;
    }
}
