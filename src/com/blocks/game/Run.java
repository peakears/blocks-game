package com.blocks.game;

/** What the two game modes (Tower and Lab) have in common, so one screen class can run either. */
interface Run {
    /** Won or lost: nothing more to do but look at the result. */
    boolean over();

    boolean boss();

    /** The mode's own phase number, which the screen watches for changes. */
    int currentPhase();

    /** Zero-based floor, for the "continue" label on the home screen. */
    int floorIndex();

    /** Called on the run that undo brings back, so it can't be undone twice. */
    void markUndone();
}
