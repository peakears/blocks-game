package com.blocks.game;

import java.util.Random;

/** The same generator as java.util.Random, except its state can be saved and put back. */
final class Rng extends Random {

    private static final long MULT = 0x5DEECE66DL,
        MASK = (1L << 48) - 1;
    private long state;

    Rng(long seed) {
        super(seed);
    }

    @Override
    public synchronized void setSeed(long seed) {
        state = (seed ^ MULT) & MASK;
    }

    @Override
    protected int next(int bits) {
        state = (state * MULT + 0xBL) & MASK;
        return (int) (state >>> (48 - bits));
    }

    long state() {
        return state;
    }

    void restore(long saved) {
        state = saved & MASK;
    }
}
