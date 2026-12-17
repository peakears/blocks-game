package com.blocks.game;

/** Sound and vibration, implemented by the activity. */
public interface Feedback {
    int ROTATE = 0,
        DROP = 1,
        CLEAR = 2,
        TETRIS = 3,
        OVER = 4,
        BEEP = 5,
        GO = 6,
        FANFARE = 7,
        JINGLE = 8;
    int KOROBEINIKI = 0,
        IRISH = 1,
        FUNK = 2,
        GRIEG = 3;
    /** Whichever song is picked for the home screen. */
    int HOME = -1;
    void sound(int id);
    /** Same, at a different pitch. */
    void sound(int id, float rate);
    /** Makes the music sound like it's coming from behind a door. */
    void muffle(boolean on);
    /** The player asked for the game's music, even if another app was playing. */
    void claimMusic();
    /** True while our music is off because the player is listening to their own. */
    boolean ownMusic();
    void vibrate(int ms);
    /** Called every frame; speed is a playback rate multiplier. */
    void music(int track, boolean playing, float speed);
}
