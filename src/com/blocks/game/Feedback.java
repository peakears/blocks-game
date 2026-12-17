package com.blocks.game;

/** Sound and vibration, implemented by the activity. */
public interface Feedback {
    int ROTATE = 0,
        DROP = 1,
        CLEAR = 2,
        TETRIS = 3,
        OVER = 4;
    void sound(int id);
    void vibrate(int ms);
}
