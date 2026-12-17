package com.blocks.game;

import java.util.*;

/** Pure game logic, no Android dependencies. */
public class Game {

    public static final int W = 10,
        H = 20;
    static final int[][][] BASE = {
        {
            { 0, 1 },
            { 1, 1 },
            { 2, 1 },
            { 3, 1 },
        }, // I
        {
            { 1, 0 },
            { 2, 0 },
            { 1, 1 },
            { 2, 1 },
        }, // O
        {
            { 1, 0 },
            { 0, 1 },
            { 1, 1 },
            { 2, 1 },
        }, // T
        {
            { 1, 0 },
            { 2, 0 },
            { 0, 1 },
            { 1, 1 },
        }, // S
        {
            { 0, 0 },
            { 1, 0 },
            { 1, 1 },
            { 2, 1 },
        }, // Z
        {
            { 0, 0 },
            { 0, 1 },
            { 1, 1 },
            { 2, 1 },
        }, // J
        {
            { 2, 0 },
            { 0, 1 },
            { 1, 1 },
            { 2, 1 },
        }, // L
    };
    static final int[] SIZE = { 4, 4, 3, 3, 3, 3, 3 };
    public int[][] board = new int[H][W];
    public int type, rot, px, py, next, score, lines, level, pieces;
    public boolean over, zapped;
    // what just happened, for the view to animate
    public int events, combo, clearedCount, dropFrom, dropTo;
    public int[] clearedRows = new int[4];
    public int[][] clearedCells = new int[4][];
    public int[][] dropCells;
    public int dropX, dropType;
    public static final int LOCK = 1,
        DROP = 2,
        CLEAR = 4,
        ROTATE = 8;
    private final ArrayList<Integer> bag = new ArrayList<Integer>();
    private final Random rng = new Random();
    private long fall, lock;
    // Moves and rotations can restart the lock delay only this many times per row reached.
    static final int MAX_LOCK_RESETS = 15;
    private int lockResets, lowest;
    private boolean touched;

    public Game() {
        reset();
    }

    public void reset() {
        board = new int[H][W];
        score = lines = 0;
        level = 1;
        over = false;
        combo = events = 0;
        bag.clear();
        next = draw();
        spawn();
    }

    private int draw() {
        if (bag.isEmpty()) {
            for (int i = 0; i < 7; i++) bag.add(i);
            Collections.shuffle(bag, rng);
        }
        return bag.remove(bag.size() - 1);
    }

    void spawn() {
        pieces++;
        type = next;
        next = draw();
        rot = 0;
        px = 3;
        py = 0;
        fall = lock = 0;
        lowest = lockResets = 0;
        touched = false;
        if (!fits(rot, px, py)) over = true;
    }

    public static int[][] cells(int t, int r) {
        int[][] out = new int[4][2];
        for (int i = 0; i < 4; i++) {
            int x = BASE[t][i][0],
                y = BASE[t][i][1];
            if (t != 1) for (int k = 0; k < r; k++) {
                int nx = SIZE[t] - 1 - y;
                y = x;
                x = nx;
            }
            out[i][0] = x;
            out[i][1] = y;
        }
        return out;
    }

    boolean fits(int r, int x, int y) {
        for (int[] c : cells(type, r)) {
            int cx = x + c[0],
                cy = y + c[1];
            if (cx < 0 || cx >= W || cy < 0 || cy >= H || board[cy][cx] != 0) return false;
        }
        return true;
    }

    public boolean move(int dx) {
        if (over || !fits(rot, px + dx, py)) return false;
        px += dx;
        resetLock();
        return true;
    }

    private void resetLock() {
        if (!touched) lock = 0;
        else if (lockResets < MAX_LOCK_RESETS) {
            lock = 0;
            lockResets++;
        }
    }

    public void rotate() {
        if (over) return;
        int r = (rot + 1) % 4;
        int[][] kicks = {
            { 0, 0 },
            { -1, 0 },
            { 1, 0 },
            { -2, 0 },
            { 2, 0 },
            { 0, -1 },
            { -1, -1 },
            { 1, -1 },
            { 0, 1 },
        };
        for (int[] k : kicks)
            if (fits(r, px + k[0], py + k[1])) {
                rot = r;
                px += k[0];
                py += k[1];
                resetLock();
                events |= ROTATE;
                return;
            }
    }

    public void softDrop() {
        if (!over && fits(rot, px, py + 1)) {
            py++;
            score++;
            fall = 0;
        }
    }

    public int ghostY() {
        int y = py;
        while (fits(rot, px, y + 1)) y++;
        return y;
    }

    public void hardDrop() {
        if (over) return;
        int y = ghostY();
        score += 2 * (y - py);
        dropFrom = py;
        dropTo = y;
        dropX = px;
        dropType = type;
        dropCells = cells(type, rot);
        events |= DROP;
        py = y;
        place();
    }

    public void tick(long ms) {
        if (over) return;
        if (py > lowest) {
            lowest = py;
            lock = 0;
            lockResets = 0;
            touched = false;
        }
        if (fits(rot, px, py + 1)) {
            // out of resets: the timer keeps running even if the piece is kicked into the air
            if (touched && lockResets >= MAX_LOCK_RESETS) lock += ms;
            fall += ms;
            long interval = Math.max(70, (long) (800 * Math.pow(0.84, level - 1)));
            if (fall >= interval) {
                fall = 0;
                py++;
            }
        } else {
            touched = true;
            lock += ms;
            if (lock >= 500) place();
        }
    }

    void place() {
        for (int[] c : cells(type, rot)) board[py + c[1]][px + c[0]] = type + 1;
        int n = 0;
        for (int y = H - 1; y >= 0; y--) {
            boolean full = true;
            for (int v : board[y])
                if (v == 0) {
                    full = false;
                    break;
                }
            if (full) {
                clearedRows[n] = y;
                clearedCells[n] = board[y].clone();
                n++;
            } else if (n > 0) board[y + n] = board[y].clone();
        }
        for (int y = 0; y < n; y++) board[y] = new int[W];
        events |= LOCK;
        if (n > 0) {
            events |= CLEAR;
            clearedCount = n;
            combo++;
            score += 50 * (combo - 1) * level;
        } else combo = 0;
        int[] pts = { 0, 100, 300, 500, 800 };
        score += pts[n] * level;
        lines += n;
        level = 1 + lines / 10;
        spawn();
    }
}
