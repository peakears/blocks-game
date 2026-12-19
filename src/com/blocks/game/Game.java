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
    /** Pieces already drawn beyond `next`, for modes that preview more than one. */
    public final ArrayList<Integer> ahead = new ArrayList<Integer>();
    public int look;
    /** Powerups freed by line clears outside Party mode, waiting for the mode to pick them up. */
    ArrayList<Integer> collected;
    /** Gravity never runs slower than this level. */
    public int minLevel;
    // what just happened, for the view to animate
    public int events, combo, clearedCount, dropFrom, dropTo;
    public int[] clearedRows = new int[4];
    public int[][] clearedCells = new int[4][];
    public int[][] dropCells;
    public int dropX, dropType;
    public static final int LOCK = 1,
        DROP = 2,
        CLEAR = 4,
        ROTATE = 8,
        POWER = 16;

    // Party mode. power[][] holds powerup id + 1 for board cells that carry one.
    public boolean party, shield;
    // stats for the game over recap
    public int tetrises, maxCombo, saves, griegsSurvived;
    public final int[] used = new int[Powerups.WEIGHT.length];
    public int[][] power = new int[H][W];
    // Upgrades (Crescendo Tower). upgrades[shape][square] is an upgrade id, 0 for none, and it
    // stays for the whole run. sock[][] is where the squares of those upgrades sit on the board.
    public static final int UP_BOMB = 1,
        UP_FREEZE = 2,
        UP_GOLD = 3,
        UP_MULT = 4;
    public final int[][] upgrades = new int[7][4];
    public int[][] sock = new int[H][W];
    /** What the last clear set off: squares blown up by bombs, and upgrades cleared. */
    public int blown, goldCleared, multCleared, freezeCleared;
    /** Per column, the lowest square a bomb took from a row that stays (or -1), so what is above it can fall. */
    private final int[] hole = new int[W];
    public int piecePower = -1,
        pieceCell,
        nextPower = -1,
        nextCell;
    public long clock, freezeMs, butterMs, gagMs;
    /** The cosmetic effect that is running (clover, disco, 64-bit, Grieg), or -1. */
    public int gag = -1;
    int longLeft, sincePower;
    final ArrayList<Integer> queued = new ArrayList<Integer>();
    /** Powerups that went off, and blocks they destroyed ({x, y, color}), for the view. */
    public final ArrayList<Integer> fired = new ArrayList<Integer>();
    public final ArrayList<int[]> blasted = new ArrayList<int[]>();
    public final ArrayList<int[][]> rewindFrames = new ArrayList<int[][]>();
    final ArrayList<int[][][]> history = new ArrayList<int[][][]>();
    private final ArrayList<int[]> triggered = new ArrayList<int[]>();
    private long nextSnapshot;
    private final ArrayList<Integer> bag = new ArrayList<Integer>();
    private final Rng rng = new Rng(new Random().nextLong());
    private long fall, lock;
    // Moves and rotations can restart the lock delay only this many times per row reached.
    static final int MAX_LOCK_RESETS = 15;
    private int lockResets, lowest;
    private boolean touched;

    public Game() {
        reset();
    }

    /** The parts of a game that a saved Tower run needs. Party mode isn't saved. */
    void write(Map<String, Object> m) {
        m.put("board", Save.Read.board(board));
        List<Object> gems = new ArrayList<Object>();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (power[y][x] != 0) {
            Map<String, Object> gem = new LinkedHashMap<String, Object>();
            gem.put("x", x);
            gem.put("y", y);
            gem.put("powerup", Rogue.POWER_ID[power[y][x] - 1]);
            gems.add(gem);
        }
        m.put("gems", gems);
        List<Object> ups = new ArrayList<Object>();
        for (int t = 0; t < 7; t++) for (int i = 0; i < 4; i++) if (upgrades[t][i] != 0) {
            Map<String, Object> u = new LinkedHashMap<String, Object>();
            u.put("shape", letter(t));
            u.put("square", i);
            u.put("upgrade", Upgrade.ID[upgrades[t][i] - 1]);
            ups.add(u);
        }
        m.put("upgrades", ups);
        List<Object> squares = new ArrayList<Object>();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (sock[y][x] != 0) {
            Map<String, Object> q = new LinkedHashMap<String, Object>();
            q.put("x", x);
            q.put("y", y);
            q.put("upgrade", Upgrade.ID[sock[y][x] - 1]);
            squares.add(q);
        }
        m.put("squares", squares);
        Map<String, Object> p = new LinkedHashMap<String, Object>();
        p.put("type", letter(type));
        p.put("x", px);
        p.put("y", py);
        p.put("rotation", rot);
        m.put("piece", p);
        m.put("next", letter(next));
        m.put("ahead", letters(ahead));
        m.put("bag", letters(bag));
        m.put("pieceRng", rng.state());
        m.put("piecesSpawned", pieces);
        m.put("combo", combo);
        m.put("gameScore", score);
        m.put("gameLines", lines);
        m.put("level", level);
        m.put("minLevel", minLevel);
        m.put("look", look);
        m.put("over", over);
    }

    void read(Map<String, Object> m) {
        board = Save.Read.board(m, "board", H, W);
        power = new int[H][W];
        for (Object o : Save.Read.list(m, "gems")) {
            Map<String, Object> gem = Save.Read.map(o);
            int id = Arrays.asList(Rogue.POWER_ID).indexOf(gem.get("powerup"));
            // a powerup that no longer exists just becomes an ordinary block
            if (id >= 0) power[Save.Read.num(gem, "y", 0)][Save.Read.num(gem, "x", 0)] = id + 1;
        }
        for (int[] row : upgrades) Arrays.fill(row, 0);
        for (Object o : Save.Read.list(m, "upgrades")) {
            Map<String, Object> u = Save.Read.map(o);
            int id = Arrays.asList(Upgrade.ID).indexOf(u.get("upgrade"));
            int sq = Save.Read.num(u, "square", -1);
            // an upgrade that no longer exists is simply gone
            if (id >= 0 && sq >= 0 && sq < 4) upgrades[type(u.get("shape"))][sq] = id + 1;
        }
        sock = new int[H][W];
        for (Object o : Save.Read.list(m, "squares")) {
            Map<String, Object> q = Save.Read.map(o);
            int id = Arrays.asList(Upgrade.ID).indexOf(q.get("upgrade"));
            if (id >= 0) sock[Save.Read.num(q, "y", 0)][Save.Read.num(q, "x", 0)] = id + 1;
        }
        Map<String, Object> p = Save.Read.map(m.get("piece"));
        type = type(p.get("type"));
        px = Save.Read.num(p, "x", 3);
        py = Save.Read.num(p, "y", 0);
        rot = Save.Read.num(p, "rotation", 0) & 3;
        next = type(m.get("next"));
        ahead.clear();
        for (Object o : Save.Read.list(m, "ahead")) ahead.add(type(o));
        bag.clear();
        for (Object o : Save.Read.list(m, "bag")) bag.add(type(o));
        rng.restore(Save.Read.big(m, "pieceRng", rng.state()));
        pieces = Save.Read.num(m, "piecesSpawned", 1);
        combo = Save.Read.num(m, "combo", 0);
        score = Save.Read.num(m, "gameScore", 0);
        lines = Save.Read.num(m, "gameLines", 0);
        level = Save.Read.num(m, "level", 1);
        minLevel = Save.Read.num(m, "minLevel", 0);
        look = Save.Read.num(m, "look", 0);
        over = Save.Read.bool(m, "over", false);
        events = 0;
        while (ahead.size() < look) ahead.add(draw());
        if (!over && !fits(rot, px, py)) throw new IllegalArgumentException("piece doesn't fit");
    }

    private static final String LETTERS = "IOTSZJL";

    private static String letter(int t) {
        return LETTERS.substring(t, t + 1);
    }

    private static List<String> letters(List<Integer> types) {
        List<String> out = new ArrayList<String>();
        for (int t : types) out.add(letter(t));
        return out;
    }

    private static int type(Object letter) {
        int t = LETTERS.indexOf((String) letter);
        if (t < 0 || ((String) letter).length() != 1) throw new IllegalArgumentException(
            "unknown piece " + letter
        );
        return t;
    }

    public void reset() {
        board = new int[H][W];
        score = lines = 0;
        level = 1;
        over = false;
        combo = events = 0;
        tetrises = maxCombo = saves = griegsSurvived = 0;
        Arrays.fill(used, 0);
        power = new int[H][W];
        sock = new int[H][W];
        blown = goldCleared = multCleared = freezeCleared = 0;
        shield = false;
        clock = freezeMs = butterMs = gagMs = nextSnapshot = 0;
        gag = -1;
        longLeft = sincePower = 0;
        piecePower = nextPower = -1;
        queued.clear();
        fired.clear();
        blasted.clear();
        rewindFrames.clear();
        history.clear();
        triggered.clear();
        bag.clear();
        ahead.clear();
        drawn = 0;
        lastDrawn = -1;
        next = draw();
        spawn();
    }

    /** Every Nth piece drawn is a copy of the one before (0 = never). */
    int repeatEvery;

    private int drawn,
        lastDrawn = -1;

    private int draw() {
        drawn++;
        if (repeatEvery > 0 && drawn % repeatEvery == 0 && lastDrawn >= 0) return lastDrawn;
        if (bag.isEmpty()) {
            for (int i = 0; i < 7; i++) bag.add(i);
            Collections.shuffle(bag, rng);
        }
        lastDrawn = bag.remove(bag.size() - 1);
        return lastDrawn;
    }

    void spawn() {
        pieces++;
        type = next;
        piecePower = nextPower;
        pieceCell = nextCell;
        if (longLeft > 0) {
            next = 0;
            longLeft--;
        } else {
            while (ahead.size() <= look) ahead.add(draw());
            next = ahead.remove(0);
        }
        nextPower = party ? rollPower() : -1;
        nextCell = rng.nextInt(4);
        rot = 0;
        px = 3;
        py = 0;
        fall = lock = 0;
        lowest = lockResets = 0;
        touched = false;
        if (!fits(rot, px, py) && shield) secondWind();
        if (!fits(rot, px, py)) over = true;
    }

    int stackHeight() {
        for (int y = 0; y < H; y++) for (int v : board[y]) if (v != 0) return H - y;
        return 0;
    }

    boolean allowed(int id) {
        if (
            Powerups.CURSED[id] &&
            (clock < Powerups.CURSED_NOT_BEFORE_MS || stackHeight() >= Powerups.DANGER_HEIGHT)
        ) return false;
        if (Powerups.TIMED[id] && timedActive()) return false;
        if (id == Powerups.SECOND_WIND && shield) return false;
        if (id == Powerups.REWIND && clock < Powerups.REWIND_SECONDS * 1000L) return false;
        return true;
    }

    boolean timedActive() {
        return freezeMs > 0 || butterMs > 0 || gagMs > 0;
    }

    int rollPower() {
        sincePower++;
        if (
            sincePower < Powerups.GUARANTEED_AFTER && rng.nextDouble() >= Powerups.CHANCE
        ) return -1;
        int total = 0;
        for (int i = 0; i < Powerups.WEIGHT.length; i++) if (allowed(i)) total += Powerups.WEIGHT[
            i
        ];
        int roll = rng.nextInt(total);
        for (int i = 0; i < Powerups.WEIGHT.length; i++) {
            if (!allowed(i)) continue;
            roll -= Powerups.WEIGHT[i];
            if (roll < 0) {
                sincePower = 0;
                return i;
            }
        }
        return -1;
    }

    private void blast(int x, int y) {
        if (board[y][x] == 0) return;
        blasted.add(new int[] { x, y, board[y][x] });
        board[y][x] = 0;
        power[y][x] = 0;
        sock[y][x] = 0;
    }

    private void secondWind() {
        shield = false;
        saves++;
        for (int y = 0; y < H / 2; y++) for (int x = 0; x < W; x++) blast(x, y);
        fired.add(Powerups.SECOND_WIND);
        events |= POWER;
    }

    void activate(int id, int x, int y) {
        // a curse that was fair when it spawned might not be fair now
        if (
            Powerups.CURSED[id] &&
            (clock < Powerups.CURSED_NOT_BEFORE_MS || stackHeight() >= Powerups.DANGER_HEIGHT)
        ) id = Powerups.BOMB;
        if (Powerups.TIMED[id] && timedActive()) {
            queued.add(id);
            return;
        }
        fired.add(id);
        used[id]++;
        events |= POWER;
        switch (id) {
            case Powerups.BOMB:
                int cx = Math.max(1, Math.min(W - 2, x)),
                    cy = Math.max(1, Math.min(H - 2, y));
                for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) blast(cx + i, cy + j);
                break;
            case Powerups.LASER:
                int best = 0,
                    top = H;
                for (int i = 0; i < W; i++) for (int j = 0; j < top; j++) if (board[j][i] != 0) {
                    best = i;
                    top = j;
                }
                for (int j = 0; j < H; j++) blast(best, j);
                break;
            case Powerups.FREEZE:
                freezeMs = Powerups.FREEZE_MS;
                break;
            case Powerups.BUTTERFINGERS:
                butterMs = Powerups.BUTTERFINGERS_MS;
                break;
            case Powerups.CLOVER:
            case Powerups.DISCO:
            case Powerups.SIXTY_FOUR:
            case Powerups.GRIEG:
                gag = id;
                gagMs = Powerups.GAG_MS;
                break;
            case Powerups.LONG_BOYS:
                next = 0;
                longLeft = Powerups.LONG_BOYS_COUNT - 1;
                break;
            case Powerups.SECOND_WIND:
                shield = true;
                break;
            case Powerups.GRAVITY:
                int n;
                do {
                    for (int i = 0; i < W; i++) {
                        int to = H - 1;
                        for (int j = H - 1; j >= 0; j--) if (board[j][i] != 0) {
                            int v = board[j][i],
                                pw = power[j][i],
                                sk = sock[j][i];
                            board[j][i] = power[j][i] = sock[j][i] = 0;
                            board[to][i] = v;
                            power[to][i] = pw;
                            sock[to][i] = sk;
                            to--;
                        }
                    }
                    n = clearFull();
                    lines += n;
                    score += 100 * n * level;
                } while (n > 0);
                level = 1 + lines / 10;
                break;
            case Powerups.REWIND:
                if (history.isEmpty()) break;
                rewindFrames.clear();
                rewindFrames.add(copy(board));
                for (int i = history.size() - 1; i >= 0; i--) rewindFrames.add(history.get(i)[0]);
                board = copy(history.get(0)[0]);
                power = copy(history.get(0)[1]);
                for (int[] row : power)
                    for (int i = 0; i < W; i++) if (row[i] == Powerups.REWIND + 1) row[i] = 0;
                history.clear();
                triggered.clear();
                break;
        }
    }

    static int[][] copy(int[][] a) {
        int[][] out = new int[a.length][];
        for (int i = 0; i < a.length; i++) out[i] = a[i].clone();
        return out;
    }

    /** Removes full rows, remembering any powerups that were in them. */
    int clearFull() {
        blown = goldCleared = multCleared = freezeCleared = 0;
        int total = 0,
            n;
        // a bomb can drop squares into a gap that finishes another row, and so on
        do {
            n = clearPass(total);
            total += n;
        } while (n > 0);
        return total;
    }

    private int clearPass(int already) {
        blast();
        // how many full rows sit below each row, which is how far it will fall
        int[] clearedBelow = new int[H];
        for (int y = H - 1, c = 0; y >= 0; y--) {
            clearedBelow[y] = c;
            boolean full = true;
            for (int v : board[y]) if (v == 0) full = false;
            if (full) c++;
        }
        int n = 0;
        for (int y = H - 1; y >= 0; y--) {
            boolean full = true;
            for (int v : board[y])
                if (v == 0) {
                    full = false;
                    break;
                }
            if (full) {
                if (already + n < 4) {
                    clearedRows[already + n] = y;
                    clearedCells[already + n] = board[y].clone();
                }
                for (int x = 0; x < W; x++) if (power[y][x] != 0) triggered.add(new int[] {
                    power[y][x] - 1,
                    x,
                    y,
                });
                n++;
            } else if (n > 0) {
                board[y + n] = board[y].clone();
                power[y + n] = power[y].clone();
                sock[y + n] = sock[y].clone();
            }
        }
        for (int y = 0; y < n; y++) {
            board[y] = new int[W];
            power[y] = new int[W];
            sock[y] = new int[W];
        }
        fillHoles(clearedBelow);
        return n;
    }

    /**
     * Sets off the upgrades in rows that are about to clear: bombs take the squares around them
     * (and chain), and the rest are counted for the mode to pay out.
     */
    private void blast() {
        Arrays.fill(hole, -1);
        boolean[][] gone = new boolean[H][W];
        boolean[] full = new boolean[H];
        ArrayList<int[]> bombs = new ArrayList<int[]>();
        boolean any = false;
        for (int y = 0; y < H; y++) {
            full[y] = true;
            for (int v : board[y]) if (v == 0) full[y] = false;
            if (!full[y]) continue;
            any = true;
            Arrays.fill(gone[y], true);
            for (int x = 0; x < W; x++) if (sock[y][x] == UP_BOMB) bombs.add(new int[] { x, y });
        }
        if (!any) return;
        while (!bombs.isEmpty()) {
            int[] q = bombs.remove(0);
            for (int y = q[1] - 1; y <= q[1] + 1; y++) for (int x = q[0] - 1; x <= q[0] + 1; x++) {
                if (x < 0 || x >= W || y < 0 || y >= H || gone[y][x] || board[y][x] == 0) continue;
                gone[y][x] = true;
                blown++;
                if (sock[y][x] == UP_BOMB) bombs.add(new int[] { x, y });
            }
        }
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (!gone[y][x]) continue;
            if (sock[y][x] == UP_GOLD) goldCleared++;
            else if (sock[y][x] == UP_MULT) multCleared++;
            else if (sock[y][x] == UP_FREEZE) freezeCleared++;
            sock[y][x] = 0;
            if (full[y]) continue;
            hole[x] = Math.max(hole[x], y);
            // a square a bomb took from a row that stays: any powerup in it is freed
            if (power[y][x] != 0) triggered.add(new int[] { power[y][x] - 1, x, y });
            board[y][x] = power[y][x] = 0;
        }
    }

    /** Once the full rows are gone, what sat above a bomb's hole falls into it. */
    private void fillHoles(int[] clearedBelow) {
        for (int x = 0; x < W; x++) {
            if (hole[x] < 0) continue;
            int to = hole[x] + clearedBelow[hole[x]];
            for (int y = to; y >= 0; y--) if (board[y][x] != 0) {
                board[to][x] = board[y][x];
                power[to][x] = power[y][x];
                sock[to][x] = sock[y][x];
                board[y][x] = power[y][x] = sock[y][x] = 0;
                to--;
            }
        }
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

    /** Moves the piece back up a row, for the modes where it doesn't fall by itself. */
    public void lift() {
        if (!over && fits(rot, px, py - 1)) py--;
    }

    /** Turns the falling piece into another type, in place if it fits, else back at the top. */
    boolean become(int t) {
        if (over) return false;
        int old = type;
        type = t;
        if (fits(0, px, py)) {
            rot = 0;
            return true;
        }
        if (fits(0, 3, 0)) {
            rot = 0;
            px = 3;
            py = 0;
            return true;
        }
        type = old;
        return false;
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
        clock += ms;
        if (party) {
            freezeMs = Math.max(0, freezeMs - ms);
            butterMs = Math.max(0, butterMs - ms);
            gagMs = Math.max(0, gagMs - ms);
            if (gagMs == 0) {
                if (gag == Powerups.GRIEG) griegsSurvived++;
                gag = -1;
            }
            if (!timedActive() && !queued.isEmpty()) activate(queued.remove(0), 0, 0);
            if (clock >= nextSnapshot) {
                nextSnapshot = clock + 1000;
                history.add(new int[][][] { copy(board), copy(power) });
                if (history.size() > Powerups.REWIND_SECONDS + 1) history.remove(0);
            }
        }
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
            long interval = Math.max(
                70,
                (long) (800 * Math.pow(0.84, Math.max(level, minLevel) - 1))
            );
            if (freezeMs > 0) interval *= Powerups.FREEZE_SLOWDOWN;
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
        for (int i = 0; i < 4; i++) if (upgrades[type][i] != 0) {
            int[] c = cells(type, rot)[i];
            sock[py + c[1]][px + c[0]] = upgrades[type][i];
        }
        if (piecePower >= 0) {
            int[] c = cells(type, rot)[pieceCell];
            power[py + c[1]][px + c[0]] = piecePower + 1;
        }
        triggered.clear();
        int n = clearFull();
        events |= LOCK;
        if (n > 0) {
            events |= CLEAR;
            clearedCount = Math.min(n, 4);
            combo++;
            maxCombo = Math.max(maxCombo, combo);
            if (n >= 4) tetrises++;
            score += 50 * (combo - 1) * level;
        } else combo = 0;
        int[] pts = { 0, 100, 300, 500, 800 };
        score += pts[Math.min(n, 4)] * level;
        lines += n;
        level = 1 + lines / 10;
        // powerups can clear more lines, which can set off more powerups
        while (!triggered.isEmpty()) {
            int[] t = triggered.remove(0);
            if (party) activate(t[0], t[1], t[2]);
            else {
                if (collected == null) collected = new ArrayList<Integer>();
                collected.add(t[0]);
            }
        }
        spawn();
    }
}
