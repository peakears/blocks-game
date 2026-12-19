package com.blocks.game;

import java.util.ArrayList;
import java.util.Arrays;

/** The character on each puzzle floor and the small rule twist they bring. See Folk for who. */
public final class Cast {

    private final Rogue r;
    /** Seeds who is on each floor. Zero means no characters, which is what old saves get. */
    public long seed;
    /** Clears left that Sir Resting's armour halves. */
    public int armour;
    /** Pieces placed on this floor, for the characters that act every few pieces. */
    public int tick;

    Cast(Rogue r) {
        this.r = r;
    }

    /** The character on this floor, or -1. */
    public int folk() {
        return r.boss() ? -1 : Folk.at(seed, r.floor);
    }

    private boolean tough() {
        return r.tough();
    }

    /** The Boyg hides what is coming. */
    public boolean fog() {
        return folk() == Folk.BOYG && r.phase == Rogue.PLAY;
    }

    /** On a tough fight the Boyg hides where a piece will land too. */
    public boolean hideLanding() {
        return fog() && tough();
    }

    /** The Mimic shows the wrong NEXT piece once (twice on a tough fight). */
    public boolean liar() {
        return folk() == Folk.MIMIC && (r.g.pieces == 6 || (tough() && r.g.pieces == 12));
    }

    /** Before the board is reset for the floor: rules the piece supply follows. */
    void beforeFloor() {
        r.g.repeatEvery = folk() == Folk.HUMMER ? (tough() ? 2 : 3) : 0;
    }

    /** After the board is reset: counters, and anything that starts on the board. */
    void startFloor() {
        Game g = r.g;
        int f = folk();
        tick = 0;
        armour = f == Folk.KNIGHT ? (tough() ? 5 : 3) : 0;
        if (f == Folk.TROLL) {
            int col = 4 + r.rng.nextInt(2);
            for (int i = 0; i < (tough() ? 5 : 3); i++) g.board[Game.H - 1 - i][col] =
                Rogue.GARBAGE;
        }
        if (f == Folk.WEBB) for (int i = 0; i < (tough() ? 3 : 2); i++) {
            int[] row = new int[Game.W];
            Arrays.fill(row, Rogue.GARBAGE);
            row[r.rng.nextInt(Game.W)] = 0;
            g.board[Game.H - 1 - i] = row;
        }
    }

    /** What a clear scores once the character on this floor has had their say. */
    int points(int lines, int points) {
        int f = folk();
        if (f == Folk.BARD && lines == 1) return points / (tough() ? 4 : 2);
        if (f == Folk.KNIGHT && armour > 0) {
            armour--;
            return points / 2;
        }
        return points;
    }

    /** Characters that act every few pieces. */
    void turn() {
        Game g = r.g;
        int f = folk();
        tick++;
        int every = tough() ? 4 : 6;
        if (tick % every != 0) return;
        if (f == Folk.RAT && r.coins > 1) {
            r.coins--;
            r.news |= Rogue.NIBBLED;
        } else if (f == Folk.MOULDER) {
            ArrayList<int[]> squares = new ArrayList<int[]>();
            for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) {
                int v = g.board[y][x];
                if (v != 0 && v != Rogue.GARBAGE) squares.add(new int[] { x, y });
            }
            if (squares.isEmpty()) return;
            int[] q = squares.get(r.rng.nextInt(squares.size()));
            g.board[q[1]][q[0]] = Rogue.GARBAGE;
            r.news |= Rogue.BUTTONED;
        }
    }
}
