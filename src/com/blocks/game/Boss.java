package com.blocks.game;

import java.util.Map;

/**
 * What every boss fight has to provide, so Rogue can run any boss the same way. The Landlord is the
 * only one so far. A new boss implements this and keeps its own state and save fields.
 */
interface Boss {
    /** A fresh floor: back to the opening state. */
    void reset(boolean boss, int hearts);

    /** Called after each placed piece with the lines it cleared, while the fight is turn-based. */
    void turn(int lines);

    /** Hit points just changed; a boss can get angry, change phase, and so on. */
    void onDamage(int hp, int maxHp);

    /** Adjusts the points a clear deals to the boss (charms that only work against him). */
    int gain(int gained);

    /** True while pieces fall by themselves. */
    boolean live();

    /** Called after a pause or load, to give the player a moment before real time resumes. */
    void brace();

    /** Real-time part of the fight. */
    void tick(long ms);

    void write(Map<String, Object> out);

    void read(Map<String, Object> in);
}
