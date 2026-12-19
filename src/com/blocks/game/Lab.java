package com.blocks.game;

import java.util.*;

/** Lab mode: a deck of customizable pieces, a hand of three, sockets and surgeries. No Android. */
public class Lab implements Run {

    public static final int W = 10,
        H = 20;
    public static final int PLAY = 0,
        REWARD = 1,
        WON = 2,
        LOST = 3;
    // sockets
    public static final int NONE = 0,
        GOLD = 1,
        MULT = 2,
        BOMB = 3,
        ANCHOR = 4,
        GLASS = 5;
    // upgrades 0..4 are the sockets above minus one
    public static final int SAW = 5,
        GLUE = 6,
        COPY = 7;
    public static final String[] NAME = {
        "Gold",
        "Mult",
        "Bomb",
        "Anchor",
        "Glass",
        "Saw",
        "Glue",
        "Photocopier",
    };
    public static final String[] DESC = {
        "+5 coins when this square is cleared",
        "+3 mult to any line this square clears in",
        "When cleared, blows up the squares around it",
        "When placed, this square drops to the bottom",
        "x4 mult once, then the square breaks off for good",
        "Cut a square off a piece",
        "Add a square to a piece",
        "Get a second copy of a piece",
    };

    // Balance knobs.
    static final int[] TARGET = { 120, 220, 380, 600, 900, 1300 };
    static final int[] PIECES = { 30, 30, 28, 28, 26, 26 };
    static final int[] RUBBLE = { 0, 0, 2, 3, 4, 5 };
    static final int BOSS_HP = 1800;
    static final long RENT_MS = 20000,
        ANGRY_RENT_MS = 13000,
        RENT_PER_LINE_MS = 3000;
    static final int[] BASE = { 0, 10, 30, 60, 120, 200, 300 };
    static final int MAX_CELLS = 6,
        MIN_CELLS = 2,
        MAX_DECK = 16,
        REROLL = 5,
        BLAST_POINTS = 5;
    static final int GARBAGE = 8;

    public static class Cell {

        public int x, y, socket;
        final int uid;

        Cell(int x, int y, int socket, int uid) {
            this.x = x;
            this.y = y;
            this.socket = socket;
            this.uid = uid;
        }
    }

    public static class Piece {

        public int color;
        public final ArrayList<Cell> cells = new ArrayList<Cell>();

        public int width() {
            int m = 0;
            for (Cell c : cells) m = Math.max(m, c.x + 1);
            return m;
        }

        public int height() {
            int m = 0;
            for (Cell c : cells) m = Math.max(m, c.y + 1);
            return m;
        }

        void normalize() {
            int mx = 99,
                my = 99;
            for (Cell c : cells) {
                mx = Math.min(mx, c.x);
                my = Math.min(my, c.y);
            }
            for (Cell c : cells) {
                c.x -= mx;
                c.y -= my;
            }
        }

        /** The squares of this piece after r quarter turns. */
        public ArrayList<Cell> turned(int r) {
            Piece t = new Piece();
            for (Cell c : cells) t.cells.add(new Cell(c.x, c.y, c.socket, c.uid));
            for (int k = 0; k < r; k++) {
                int h = t.height();
                for (Cell c : t.cells) {
                    int nx = h - 1 - c.y;
                    c.y = c.x;
                    c.x = nx;
                }
            }
            return t.cells;
        }
    }

    /** What a placement did, or would do. */
    public static class Result {

        public int lines, points, mult, blown, coins;
        final ArrayList<Integer> shattered = new ArrayList<Integer>();

        public int total() {
            return points * mult;
        }
    }

    public final ArrayList<Piece> deck = new ArrayList<Piece>();
    final ArrayList<Piece> draw = new ArrayList<Piece>();
    public final ArrayList<Piece> hand = new ArrayList<Piece>();
    public int[][] board = new int[H][W],
        sock = new int[H][W],
        uid = new int[H][W];
    public int phase, floor, score, piecesLeft, hp, coins, combo, sel, rot, px, py;
    public final int[] offers = new int[3];
    public long rentMs;
    public boolean angry, undoUsed;
    public String lostWhy = "";
    public Result last;
    private long fall, lock;
    private int resets,
        nextUid = 1;
    private final Rng rng;

    public Lab(Rng rng) {
        this.rng = rng;
        for (int t = 0; t < 7; t++) {
            Piece p = new Piece();
            p.color = t + 1;
            for (int[] c : Game.cells(t, 0)) p.cells.add(new Cell(c[0], c[1], NONE, nextUid++));
            p.normalize();
            deck.add(p);
        }
        startFloor();
    }

    // Names used in save files. Never change one that has shipped.
    static final String[] SOCKET_ID = { "none", "gold", "mult", "bomb", "anchor", "glass" };
    static final String[] UPGRADE_ID = {
        "gold",
        "mult",
        "bomb",
        "anchor",
        "glass",
        "saw",
        "glue",
        "photocopier",
    };
    static final String[] PHASE_ID = { "play", "reward", "won", "lost" };

    void write(Map<String, Object> m) {
        m.put("phase", PHASE_ID[phase]);
        m.put("floor", floor);
        m.put("coins", coins);
        m.put("score", score);
        m.put("piecesLeft", piecesLeft);
        m.put("combo", combo);
        m.put("undoUsed", undoUsed);
        m.put("difficulty", scale);
        m.put("rng", rng.state());
        m.put("hp", hp);
        m.put("angry", angry);
        m.put("rentMs", rentMs);
        m.put("lostWhy", lostWhy);
        List<Object> pieces = new ArrayList<Object>();
        for (Piece p : deck) {
            Map<String, Object> pm = new LinkedHashMap<String, Object>();
            pm.put("color", p.color);
            List<Object> cells = new ArrayList<Object>();
            for (Cell c : p.cells) {
                Map<String, Object> cm = new LinkedHashMap<String, Object>();
                cm.put("x", c.x);
                cm.put("y", c.y);
                cm.put("socket", SOCKET_ID[c.socket]);
                cm.put("id", c.uid);
                cells.add(cm);
            }
            pm.put("cells", cells);
            pieces.add(pm);
        }
        m.put("deck", pieces);
        m.put("draw", indexes(draw));
        m.put("hand", indexes(hand));
        m.put("nextId", nextUid);
        m.put("selected", sel);
        m.put("x", px);
        m.put("y", py);
        m.put("rotation", rot);
        m.put("board", Save.Read.board(board));
        List<Object> squares = new ArrayList<Object>();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (
            sock[y][x] != 0 || uid[y][x] != 0
        ) {
            Map<String, Object> q = new LinkedHashMap<String, Object>();
            q.put("x", x);
            q.put("y", y);
            q.put("socket", SOCKET_ID[sock[y][x]]);
            q.put("id", uid[y][x]);
            squares.add(q);
        }
        m.put("squares", squares);
        List<String> off = new ArrayList<String>();
        for (int o : offers) off.add(UPGRADE_ID[o]);
        m.put("offers", off);
    }

    private List<Integer> indexes(List<Piece> from) {
        List<Integer> out = new ArrayList<Integer>();
        for (Piece p : from) if (deck.indexOf(p) >= 0) out.add(deck.indexOf(p));
        return out;
    }

    static Lab read(Map<String, Object> m) {
        Lab l = new Lab(new Rng(0));
        l.phase = Save.Read.name(PHASE_ID, m, "phase", PLAY);
        l.floor = Save.Read.num(m, "floor", 0);
        if (l.floor < 0 || l.floor > TARGET.length) throw new IllegalArgumentException(
            "no such floor"
        );
        l.coins = Save.Read.num(m, "coins", 0);
        l.score = Save.Read.num(m, "score", 0);
        l.piecesLeft = Save.Read.num(m, "piecesLeft", 0);
        l.combo = Save.Read.num(m, "combo", 0);
        l.undoUsed = Save.Read.bool(m, "undoUsed", false);
        l.scale = Save.Read.dec(m, "difficulty", 1);
        l.hp = Save.Read.num(m, "hp", l.maxHp());
        l.angry = Save.Read.bool(m, "angry", false);
        l.rentMs = Save.Read.big(m, "rentMs", RENT_MS);
        l.lostWhy = Save.Read.str(m, "lostWhy", "");
        l.last = null;
        l.deck.clear();
        for (Object o : Save.Read.list(m, "deck")) {
            Map<String, Object> pm = Save.Read.map(o);
            Piece p = new Piece();
            p.color = Save.Read.num(pm, "color", 1);
            for (Object co : Save.Read.list(pm, "cells")) {
                Map<String, Object> cm = Save.Read.map(co);
                int socket = Arrays.asList(SOCKET_ID).indexOf(cm.get("socket"));
                p.cells.add(
                    new Cell(
                        Save.Read.num(cm, "x", 0),
                        Save.Read.num(cm, "y", 0),
                        Math.max(NONE, socket),
                        Save.Read.num(cm, "id", 0)
                    )
                );
            }
            if (p.cells.isEmpty()) throw new IllegalArgumentException("empty piece");
            l.deck.add(p);
        }
        if (l.deck.isEmpty()) throw new IllegalArgumentException("empty deck");
        l.draw.clear();
        for (Object o : Save.Read.list(m, "draw")) l.draw.add(l.deck.get(((Number) o).intValue()));
        l.hand.clear();
        for (Object o : Save.Read.list(m, "hand")) l.hand.add(l.deck.get(((Number) o).intValue()));
        l.nextUid = Save.Read.num(m, "nextId", 1000);
        l.sel = Save.Read.num(m, "selected", 0);
        l.px = Save.Read.num(m, "x", 3);
        l.py = Save.Read.num(m, "y", 0);
        l.rot = Save.Read.num(m, "rotation", 0) & 3;
        l.board = Save.Read.board(m, "board", H, W);
        l.sock = new int[H][W];
        l.uid = new int[H][W];
        for (Object o : Save.Read.list(m, "squares")) {
            Map<String, Object> q = Save.Read.map(o);
            int x = Save.Read.num(q, "x", 0),
                y = Save.Read.num(q, "y", 0);
            l.sock[y][x] = Math.max(NONE, Arrays.asList(SOCKET_ID).indexOf(q.get("socket")));
            l.uid[y][x] = Save.Read.num(q, "id", 0);
        }
        List<?> off = Save.Read.list(m, "offers");
        for (int i = 0; i < 3; i++) l.offers[i] =
            i < off.size() ? Math.max(0, Arrays.asList(UPGRADE_ID).indexOf(off.get(i))) : i;
        if (
            l.phase == PLAY && (l.sel < 0 || l.sel >= l.hand.size())
        ) throw new IllegalArgumentException("nothing in hand");
        l.rng.restore(Save.Read.big(m, "rng", l.rng.state()));
        return l;
    }

    public boolean over() {
        return phase == WON || phase == LOST;
    }

    public int currentPhase() {
        return phase;
    }

    public int floorIndex() {
        return floor;
    }

    public void markUndone() {
        undoUsed = true;
    }

    public boolean boss() {
        return floor == TARGET.length;
    }

    public int floors() {
        return TARGET.length + 1;
    }

    public int target() {
        return boss() ? maxHp() : Math.round(TARGET[floor] * scale);
    }

    float scale = 1;

    public int maxHp() {
        return Math.round(BOSS_HP * scale);
    }

    /** Grieg's mother's gift, taken before floor 1. */
    public void bless(int choice) {
        if (choice == 0) {
            coins += Mother.COINS;
            return;
        }
        Piece i = deck.get(0);
        i.cells.get(0).socket = BOMB;
        if (choice == 2) {
            Piece twin = new Piece();
            twin.color = i.color;
            for (Cell c : i.cells) twin.cells.add(new Cell(c.x, c.y, c.socket, nextUid++));
            deck.add(twin);
            scale = Mother.RISK;
        }
        startFloor();
    }

    /** What the upgrade screen says is coming after it. */
    public String nextUp() {
        int f = floor + 1;
        if (f == TARGET.length) return "Next: The Landlord \u00b7 " + maxHp() + " health";
        return (
            "Next: floor " +
            (f + 1) +
            " \u00b7 " +
            Math.round(TARGET[f] * scale) +
            " points \u00b7 " +
            PIECES[f] +
            " pieces"
        );
    }

    void startFloor() {
        phase = PLAY;
        undoUsed = false;
        score = combo = 0;
        last = null;
        board = new int[H][W];
        sock = new int[H][W];
        uid = new int[H][W];
        piecesLeft = boss() ? 0 : PIECES[floor];
        hp = maxHp();
        angry = false;
        rentMs = RENT_MS;
        if (!boss()) for (int i = 0; i < RUBBLE[floor]; i++) garbageRow(H - 1 - i, 2);
        draw.clear();
        draw.addAll(deck);
        Collections.shuffle(draw, rng);
        hand.clear();
        refill();
        sel = 0;
        spawn();
    }

    private void garbageRow(int y, int holes) {
        Arrays.fill(board[y], GARBAGE);
        Arrays.fill(sock[y], 0);
        Arrays.fill(uid[y], 0);
        for (int i = 0; i < holes; i++) board[y][rng.nextInt(W)] = 0;
    }

    private void refill() {
        while (hand.size() < 3) {
            if (draw.isEmpty()) {
                for (Piece p : deck) if (!hand.contains(p)) draw.add(p);
                Collections.shuffle(draw, rng);
                if (draw.isEmpty()) return;
            }
            hand.add(draw.remove(draw.size() - 1));
        }
    }

    public Piece piece() {
        return hand.get(sel);
    }

    boolean fits(Piece p, int r, int x, int y) {
        for (Cell c : p.turned(r)) {
            int cx = x + c.x,
                cy = y + c.y;
            if (cx < 0 || cx >= W || cy < 0 || cy >= H || board[cy][cx] != 0) return false;
        }
        return true;
    }

    private boolean spawnPiece(int i) {
        Piece p = hand.get(i);
        for (int r = 0; r < 4; r++) {
            int mid = (W - p.width()) / 2;
            for (int d = 0; d < W; d++) {
                int x = mid + (d % 2 == 0 ? d / 2 : -(d + 1) / 2);
                if (fits(p, r, x, 0)) {
                    sel = i;
                    rot = r;
                    px = x;
                    py = 0;
                    fall = lock = 0;
                    resets = 0;
                    return true;
                }
            }
        }
        return false;
    }

    void spawn() {
        for (int k = 0; k < hand.size(); k++) if (spawnPiece((sel + k) % hand.size())) return;
        lose("You topped out");
    }

    /** Switches to another piece in the hand. Against the boss it keeps its height. */
    public boolean select(int i) {
        if (phase != PLAY || i < 0 || i >= hand.size() || i == sel) return false;
        if (!boss()) return spawnPiece(i);
        Piece p = hand.get(i);
        for (int dx : new int[] { 0, -1, 1, -2, 2, -3, 3 })
            if (fits(p, 0, px + dx, py)) {
                sel = i;
                rot = 0;
                px += dx;
                return true;
            }
        return false;
    }

    public boolean move(int dx) {
        if (phase != PLAY || !fits(piece(), rot, px + dx, py)) return false;
        px += dx;
        nudged();
        return true;
    }

    private void nudged() {
        if (resets < 15) {
            lock = 0;
            resets++;
        }
    }

    public boolean rotate() {
        if (phase != PLAY) return false;
        int r = (rot + 1) % 4;
        for (int dy : new int[] { 0, -1, 1 })
            for (int dx : new int[] { 0, -1, 1, -2, 2, -3, 3 })
                if (fits(piece(), r, px + dx, py + dy)) {
                    rot = r;
                    px += dx;
                    py += dy;
                    nudged();
                    return true;
                }
        return false;
    }

    /** Moves the piece back up a row. */
    public void lift() {
        if (phase == PLAY && fits(piece(), rot, px, py - 1)) py--;
    }

    public void softDrop() {
        if (phase == PLAY && fits(piece(), rot, px, py + 1)) py++;
    }

    public int ghostY() {
        int y = py;
        while (fits(piece(), rot, px, y + 1)) y++;
        return y;
    }

    /** Puts the piece into the given grids and resolves any clears. */
    Result resolve(int[][] b, int[][] s, int[][] id) {
        Piece p = piece();
        int y0 = ghostY();
        ArrayList<Cell> cs = p.turned(rot);
        ArrayList<Cell> anchors = new ArrayList<Cell>();
        for (Cell c : cs) {
            if (c.socket == ANCHOR) {
                anchors.add(c);
                continue;
            }
            b[y0 + c.y][px + c.x] = p.color;
            s[y0 + c.y][px + c.x] = c.socket;
            id[y0 + c.y][px + c.x] = c.uid;
        }
        for (Cell c : anchors) {
            int x = px + c.x,
                y = H - 1;
            while (y > 0 && b[y][x] != 0) y--;
            b[y][x] = p.color;
            s[y][x] = ANCHOR;
            id[y][x] = c.uid;
        }
        Result res = new Result();
        int[] mg = new int[2];
        // a bomb can drop squares into a gap that finishes another row, and so on
        while (clearPass(b, s, id, res, mg)) {}
        if (res.lines > 0) {
            res.points = BASE[Math.min(res.lines, BASE.length - 1)] + BLAST_POINTS * res.blown;
            res.mult = (Math.max(1, combo + 1) + 3 * mg[0]) * (int) Math.pow(4, Math.min(mg[1], 4));
        }
        return res;
    }

    /** Clears the full rows, sets off bombs, and lets things fall. False if nothing cleared. */
    private boolean clearPass(int[][] b, int[][] s, int[][] id, Result res, int[] mg) {
        boolean[] full = new boolean[H];
        int lines = 0;
        ArrayDeque<int[]> bombs = new ArrayDeque<int[]>();
        for (int y = 0; y < H; y++) {
            full[y] = true;
            for (int v : b[y]) if (v == 0) full[y] = false;
            if (!full[y]) continue;
            lines++;
            for (int x = 0; x < W; x++) if (s[y][x] == BOMB) bombs.add(new int[] { x, y });
        }
        if (lines == 0) return false;
        res.lines += lines;
        boolean[][] gone = new boolean[H][W];
        int[] hole = new int[W];
        Arrays.fill(hole, -1);
        for (int y = 0; y < H; y++) if (full[y]) Arrays.fill(gone[y], true);
        while (!bombs.isEmpty()) {
            int[] q = bombs.poll();
            for (int y = q[1] - 1; y <= q[1] + 1; y++) for (int x = q[0] - 1; x <= q[0] + 1; x++) {
                if (x < 0 || x >= W || y < 0 || y >= H || gone[y][x] || b[y][x] == 0) continue;
                gone[y][x] = true;
                res.blown++;
                if (s[y][x] == BOMB) bombs.add(new int[] { x, y });
            }
        }
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (!gone[y][x]) continue;
            if (s[y][x] == MULT) mg[0]++;
            if (s[y][x] == GOLD) res.coins += 5;
            if (s[y][x] == GLASS) {
                mg[1]++;
                res.shattered.add(id[y][x]);
            }
            b[y][x] = s[y][x] = id[y][x] = 0;
            if (!full[y]) hole[x] = Math.max(hole[x], y);
        }
        int to = H - 1;
        for (int y = H - 1; y >= 0; y--) {
            if (full[y]) continue;
            b[to] = b[y].clone();
            s[to] = s[y].clone();
            id[to] = id[y].clone();
            to--;
        }
        for (; to >= 0; to--) {
            b[to] = new int[W];
            s[to] = new int[W];
            id[to] = new int[W];
        }
        for (int x = 0; x < W; x++) {
            if (hole[x] < 0) continue;
            int at = hole[x];
            for (int y = H - 1; y > hole[x]; y--) if (full[y]) at++;
            int drop = at;
            for (int y = at; y >= 0; y--) if (b[y][x] != 0) {
                b[drop][x] = b[y][x];
                s[drop][x] = s[y][x];
                id[drop][x] = id[y][x];
                b[y][x] = s[y][x] = id[y][x] = 0;
                drop--;
            }
        }
        return true;
    }

    /** What placing the current piece where it's aimed would do. Changes nothing. */
    public Result preview() {
        if (phase != PLAY) return null;
        return resolve(Game.copy(board), Game.copy(sock), Game.copy(uid));
    }

    public void place() {
        if (phase != PLAY) return;
        Result res = resolve(board, sock, uid);
        last = res;
        combo = res.lines > 0 ? combo + 1 : 0;
        coins += res.coins;
        Piece used = hand.remove(sel);
        for (int id : res.shattered) shatter(id);
        if (!deck.contains(used)) draw.remove(used);
        refill();
        sel = Math.min(sel, hand.size() - 1);
        int gained = res.total();
        score += gained;
        if (boss()) {
            hp = Math.max(0, hp - gained);
            rentMs += RENT_PER_LINE_MS * res.lines;
            if (hp <= maxHp() / 2 && !angry) {
                angry = true;
                rentMs = Math.min(rentMs, ANGRY_RENT_MS);
            }
            if (hp == 0) {
                phase = WON;
                return;
            }
        } else {
            piecesLeft--;
            if (score >= target()) {
                phase = REWARD;
                roll();
                return;
            }
            if (piecesLeft == 0) {
                lose("Out of pieces");
                return;
            }
        }
        spawn();
    }

    /** Glass: the square leaves its deck piece forever. The last square of a deck stays. */
    void shatter(int id) {
        for (Piece p : deck)
            for (Cell c : p.cells)
                if (c.uid == id) {
                    if (p.cells.size() > 1) {
                        p.cells.remove(c);
                        p.normalize();
                    } else if (deck.size() > 1) {
                        deck.remove(p);
                        hand.remove(p);
                        draw.remove(p);
                    } else c.socket = NONE;
                    return;
                }
    }

    void lose(String why) {
        phase = LOST;
        lostWhy = why;
    }

    void roll() {
        ArrayList<Integer> pool = new ArrayList<Integer>();
        for (int i = 0; i < NAME.length; i++) pool.add(i);
        Collections.shuffle(pool, rng);
        for (int i = 0; i < 3; i++) offers[i] = pool.get(i);
    }

    public boolean reroll() {
        if (phase != REWARD || coins < REROLL) return false;
        coins -= REROLL;
        roll();
        return true;
    }

    public boolean canUse(int upgrade, Piece p) {
        if (upgrade == SAW) return p.cells.size() > MIN_CELLS;
        if (upgrade == GLUE) return p.cells.size() < MAX_CELLS;
        if (upgrade == COPY) return deck.size() < MAX_DECK;
        return true;
    }

    /**
     * Applies an upgrade to a deck piece and starts the next floor. For sockets and the saw, (x, y)
     * is a square of the piece; for glue it is an empty spot touching it; the copier ignores it.
     */
    public boolean apply(int upgrade, Piece p, int x, int y) {
        if (phase != REWARD || !deck.contains(p) || !canUse(upgrade, p)) return false;
        Cell at = null;
        boolean touching = false;
        for (Cell c : p.cells) {
            if (c.x == x && c.y == y) at = c;
            if (Math.abs(c.x - x) + Math.abs(c.y - y) == 1) touching = true;
        }
        if (upgrade < SAW) {
            if (at == null) return false;
            at.socket = upgrade + 1;
        } else if (upgrade == SAW) {
            if (at == null) return false;
            p.cells.remove(at);
            p.normalize();
        } else if (upgrade == GLUE) {
            if (at != null || !touching) return false;
            p.cells.add(new Cell(x, y, NONE, nextUid++));
            p.normalize();
        } else {
            Piece twin = new Piece();
            twin.color = p.color;
            for (Cell c : p.cells) twin.cells.add(new Cell(c.x, c.y, c.socket, nextUid++));
            deck.add(twin);
        }
        nextFloor();
        return true;
    }

    public void nextFloor() {
        if (phase != REWARD) return;
        floor++;
        startFloor();
    }

    /** Real time, for the boss. Puzzle floors have no clock. */
    public void tick(long ms) {
        if (phase != PLAY || !boss()) return;
        if (fits(piece(), rot, px, py + 1)) {
            fall += ms;
            if (fall >= (angry ? 550 : 750)) {
                fall = 0;
                py++;
            }
        } else {
            lock += ms;
            if (lock >= 500) place();
        }
        if (phase != PLAY) return;
        rentMs -= ms;
        if (rentMs <= 0) {
            rentMs = angry ? ANGRY_RENT_MS : RENT_MS;
            raiseFloor();
        }
    }

    void raiseFloor() {
        for (int v : board[0])
            if (v != 0) {
                lose("The Landlord raised the roof into you");
                return;
            }
        for (int y = 0; y < H - 1; y++) {
            board[y] = board[y + 1];
            sock[y] = sock[y + 1];
            uid[y] = uid[y + 1];
        }
        board[H - 1] = new int[W];
        sock[H - 1] = new int[W];
        uid[H - 1] = new int[W];
        garbageRow(H - 1, 1);
        while (!fits(piece(), rot, px, py)) {
            if (py == 0) {
                lose("The Landlord raised the roof into you");
                return;
            }
            py--;
        }
    }
}
