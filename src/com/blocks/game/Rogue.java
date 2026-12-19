package com.blocks.game;

import java.util.*;

/** Tower mode prototype: run state, scoring, Charms, shop and The Landlord. No Android. */
public class Rogue implements Run {

    public static final int PLAY = 0,
        SHOP = 1,
        WON = 2,
        LOST = 3,
        MAP = 4,
        RETRY = 5,
        PICK = 6;

    // Balance knobs, all in one place for playtesting.
    static final int[] TARGET = { 150, 420, 1050 };
    static final int[] PIECES = { 30, 28, 26 };
    static final int BOSS_HP = 5000;
    public static final int PAID = 1,
        STRIKE = 2,
        SURVIVED = 4,
        BROOM = 8,
        NIBBLED = 16,
        BUTTONED = 32;
    static final int[] BASE = { 0, 10, 30, 60, 120 };
    static final int SLOTS = 5;
    static final int RED = 5,
        GARBAGE = 8;

    public final Game g = new Game();
    public final ArrayList<Integer> charms = new ArrayList<Integer>();
    /** What is for sale between floors, and the upgrade rewards. */
    public final Shop shop = new Shop(this);
    public int phase, floor, coins, score, piecesLeft, hp;
    public int lastPoints, lastMult, lastFired, bestMove, bestLines;
    /** The Landlord's half of the fight. */
    public final Landlord lord = new Landlord(this);
    /** What the boss just did, for the screen to announce and clear. */
    public int news;
    /** For the recap at the end of the run. */
    public int totalLines;
    /** Set when the dev shortcut was used, so the run doesn't count as a best. */
    public boolean skipped;
    static final int MAX_SWAPS = 3,
        BAG_SIZE = 3;
    static final float GEM_CHANCE = .6f;
    public static final int REROLL_PIECE = 0,
        BOMB = 1,
        LONG_BOY = 2;
    public static final String[] POWER_NAME = { "Reroll", "Sweep", "Long boy" };
    public static final String[] POWER_ICON = { "\uD83C\uDFB2", "\uD83E\uDDF9", "\uD83D\uDCCF" };

    /** Junk lines cleared per Sweep the janitor's brooms pay out, and how many you can hold. */
    static final int JUNK_PER_SWEEP = 3,
        MAX_SWEEPS = 2;
    /** Junk lines cleared towards the next Sweep. */
    public int broom;

    int sweeps() {
        int n = 0;
        for (int id : bag()) if (id == BOMB) n++;
        return n;
    }

    /** The janitor left brooms in the junk: every few junk lines cleared earn a Sweep. */
    void junkCleared(int rows) {
        broom += rows;
        if (broom < JUNK_PER_SWEEP) return;
        if (sweeps() < MAX_SWEEPS && bag().size() < BAG_SIZE) {
            bag().add(BOMB);
            broom -= JUNK_PER_SWEEP;
            news |= BROOM;
        }
        // no room: the meter waits, full, until there is
        broom = Math.min(broom, JUNK_PER_SWEEP);
    }

    public int swaps;
    private ArrayList<Integer> bag;

    /** Powerups dug out of the boss's junk, ready to use. */
    public ArrayList<Integer> bag() {
        if (bag == null) bag = new ArrayList<Integer>();
        return bag;
    }

    private boolean canAct() {
        return phase == PLAY && !g.over && !(boss() && lord.mode == Landlord.NOTICE);
    }

    /** Trades the current piece for the next one. */
    public boolean swap() {
        if (!canAct() || swaps <= 0) return false;
        int was = g.type;
        if (!g.become(g.next)) return false;
        g.next = was;
        swaps--;
        return true;
    }

    public boolean usePower(int slot) {
        if (!canAct() || slot < 0 || slot >= bag().size()) return false;
        int id = bag().get(slot);
        if (id == REROLL_PIECE) {
            if (!g.become((g.type + 1 + rng.nextInt(6)) % 7)) return false;
        } else if (id == LONG_BOY) {
            if (!g.become(0)) return false;
        } else {
            for (int y = Game.H - 1; y >= 2; y--) {
                g.board[y] = g.board[y - 2];
                g.power[y] = g.power[y - 2];
                g.sock[y] = g.sock[y - 2];
            }
            for (int y = 0; y < 2; y++) {
                g.board[y] = new int[Game.W];
                g.power[y] = new int[Game.W];
                g.sock[y] = new int[Game.W];
            }
            // the stack may have dropped onto the piece: keep it tucked if we can, or else
            // send it back to the top, which the bomb has just emptied
            if (!g.fits(g.rot, g.px, g.py)) {
                if (g.fits(g.rot, g.px, g.py + 2)) g.py += 2;
                else {
                    g.rot = 0;
                    g.px = 3;
                    g.py = 0;
                }
            }
        }
        bag().remove(slot);
        return true;
    }

    public boolean undoUsed;

    // The tower: each level between the first and the Landlord offers two rooms.
    public static final int FIGHT = 0,
        HARD = 1,
        REST = 2,
        MYSTERY = 3,
        MAX_HEARTS = 3;
    static final float HARD_SCALE = 1.25f;
    /** Rooms on each level, left and right. -1 where there's no choice. */
    public final int[][] rooms = new int[TARGET.length][2];
    /** The room taken on each level so far, or -1. */
    public final int[] took = new int[TARGET.length];
    /** What the current floor is: FIGHT or HARD. */
    public int roomKind = FIGHT;
    public int hearts = MAX_HEARTS;
    /** What a rest or mystery room just did, shown until the player moves on. */
    public String note = "";
    public String lostWhy = "";
    final Rng rng;

    public Rogue(Rng rng) {
        this.rng = rng;
        for (int[] row : rooms) Arrays.fill(row, -1);
        Arrays.fill(took, -1);
        rooms[0][0] = FIGHT;
        startFloor();
    }

    /** Lays out the rest of the tower the first time it's needed, so it's decided once. */
    private void buildTower() {
        if (rooms[1][0] >= 0) return;
        ArrayList<Integer> extras = new ArrayList<Integer>();
        extras.add(HARD);
        extras.add(REST);
        extras.add(MYSTERY);
        Collections.shuffle(extras, rng);
        for (int level = 1; level < rooms.length; level++) {
            int side = rng.nextInt(2);
            rooms[level][side] = FIGHT;
            rooms[level][1 - side] = extras.get(level - 1);
        }
    }

    /** What a room promises, for the tower screen. */
    public static String hint(int kind) {
        if (kind == FIGHT) return "Fight";
        if (kind == HARD) return "Tough fight \u00b7 double coins";
        if (kind == REST) return "Rest \u00b7 +1 heart";
        return "Mystery \u00b7 ???";
    }

    public static String icon(int kind) {
        return kind == FIGHT
            ? "\ud83d\udc7a"
            : kind == HARD
              ? "\ud83d\udc79"
              : kind == REST
                ? "\ud83d\udecf"
                : "\u2753";
    }

    /** Picks a room on the level you're about to climb to. */
    public boolean choose(int side) {
        if (
            phase != MAP || note.length() > 0 || side < 0 || side > 1 || rooms[floor][side] < 0
        ) return false;
        int kind = rooms[floor][side];
        took[floor] = kind;
        if (kind == FIGHT || kind == HARD) {
            roomKind = kind;
            startFloor();
        } else if (kind == REST) {
            if (hearts < MAX_HEARTS) {
                hearts++;
                note = "You put your feet up. +1 heart.";
            } else if (bag().size() < BAG_SIZE) {
                bag().add(rng.nextInt(POWER_NAME.length));
                note = "Hearts are full, so someone left you a powerup.";
            } else {
                coins += 8;
                note = "Hearts and bag are full. You found 8 coins in the couch.";
            }
        } else mystery();
        return true;
    }

    private void mystery() {
        int roll = rng.nextInt(3);
        ArrayList<Integer> pool = new ArrayList<Integer>();
        for (int i = 0; i < Charm.REGULAR; i++) if (!has(i)) pool.add(i);
        if (roll == 1 && bag().size() < BAG_SIZE) {
            int id = rng.nextInt(POWER_NAME.length);
            bag().add(id);
            note = "A stranger hands you a " + POWER_NAME[id] + ".";
        } else if (roll == 2 && charms.size() < SLOTS && !pool.isEmpty()) {
            int id = pool.get(rng.nextInt(pool.size()));
            charms.add(id);
            note = "Grandma presses a charm into your hand: " + Charm.NAME[id] + ".";
        } else {
            coins += 12;
            note = "You find 12 coins behind the radiator.";
        }
    }

    /** After a rest or mystery room: on to the next level. */
    public void proceed() {
        if (phase != MAP || note.length() == 0) return;
        note = "";
        floor++;
        if (boss()) startFloor();
    }

    /** After failing a floor with hearts left: the same floor again. */
    public void retry() {
        if (phase == RETRY) startFloor();
    }

    // Names used in save files. Never change one that has shipped.
    static final String[] CHARM_ID = {
        "purist",
        "red_scare",
        "basement_dweller",
        "procrastinator",
        "griegs_violin",
        "double_dip",
        "minimalist",
        "cheapskate",
        "rent_control",
        "lease_loophole",
        "noise_complaint",
        "master_key",
    };
    static final String[] POWER_ID = { "reroll", "bomb", "long_boy" };
    static final String[] PHASE_ID = { "play", "shop", "won", "lost", "map", "retry", "pick" };

    void write(Map<String, Object> m) {
        m.put("phase", PHASE_ID[phase]);
        m.put("floor", floor);
        m.put("coins", coins);
        Map<String, Object> tw = new LinkedHashMap<String, Object>();
        tw.put("hearts", hearts);
        tw.put("castSeed", castSeed);
        tw.put("armour", armour);
        tw.put("folkTick", folkTick);
        List<Object> rs = new ArrayList<Object>();
        for (int[] row : rooms) {
            List<Integer> pair = new ArrayList<Integer>();
            pair.add(row[0]);
            pair.add(row[1]);
            rs.add(pair);
        }
        tw.put("rooms", rs);
        List<Integer> tk = new ArrayList<Integer>();
        for (int k : took) tk.add(k);
        tw.put("took", tk);
        tw.put("roomKind", roomKind);
        tw.put("note", note);
        List<String> po = new ArrayList<String>();
        for (int id : shop.pickOffers) po.add(Upgrade.ID[id]);
        tw.put("pickOffers", po);
        tw.put("pickChosen", shop.pickChosen);
        tw.put("shopUpgrade", shop.shopUpgrade < 0 ? "none" : Upgrade.ID[shop.shopUpgrade]);
        tw.put("buying", shop.buying);
        m.put("tower", tw);
        m.put("charms", names(CHARM_ID, charms));
        m.put("offers", names(CHARM_ID, shop.offers));
        m.put("swaps", swaps);
        m.put("broom", broom);
        m.put("powerups", names(POWER_ID, bag()));
        m.put("score", score);
        m.put("piecesLeft", piecesLeft);
        m.put("undoUsed", undoUsed);
        m.put("difficulty", scale);
        m.put("rng", rng.state());
        Map<String, Object> b = new LinkedHashMap<String, Object>();
        b.put("hp", hp);
        lord.write(b);
        m.put("boss", b);
        Map<String, Object> s = new LinkedHashMap<String, Object>();
        s.put("reroll", shop.rerollCost);
        s.put("payout", shop.payout);
        s.put("interest", shop.interest);
        m.put("shop", s);
        Map<String, Object> t = new LinkedHashMap<String, Object>();
        t.put("bestMove", bestMove);
        t.put("bestLines", bestLines);
        t.put("totalLines", totalLines);
        t.put("evictions", lord.evictions);
        t.put("skipped", skipped);
        t.put("lastPoints", lastPoints);
        t.put("lastMult", lastMult);
        t.put("lostWhy", lostWhy);
        m.put("stats", t);
        m.put("countedPiece", counted);
        g.write(m);
    }

    static Rogue read(Map<String, Object> m) {
        Rogue r = new Rogue(new Rng(0));
        r.phase = Save.Read.name(PHASE_ID, m, "phase", PLAY);
        r.floor = Save.Read.num(m, "floor", 0);
        if (r.floor < 0 || r.floor > TARGET.length) throw new IllegalArgumentException(
            "no such floor"
        );
        r.coins = Save.Read.num(m, "coins", 0);
        Map<String, Object> tw = section(m, "tower");
        r.hearts = Math.max(1, Math.min(MAX_HEARTS, Save.Read.num(tw, "hearts", MAX_HEARTS)));
        r.castSeed = Save.Read.big(tw, "castSeed", 0);
        r.armour = Math.max(0, Save.Read.num(tw, "armour", 0));
        r.folkTick = Math.max(0, Save.Read.num(tw, "folkTick", 0));
        List<?> rs = Save.Read.list(tw, "rooms");
        for (int i = 0; i < rs.size() && i < r.rooms.length; i++) for (int s = 0; s < 2; s++) {
            int kind = ((Number) ((List<?>) rs.get(i)).get(s)).intValue();
            r.rooms[i][s] = kind >= -1 && kind <= MYSTERY ? kind : -1;
        }
        List<?> tk = Save.Read.list(tw, "took");
        for (int i = 0; i < tk.size() && i < r.took.length; i++) r.took[i] = (
            (Number) tk.get(i)
        ).intValue();
        r.roomKind = Save.Read.num(tw, "roomKind", FIGHT) == HARD ? HARD : FIGHT;
        r.g.repeatEvery = r.folk() == Folk.HUMMER ? (r.tough() ? 2 : 3) : 0;
        r.note = Save.Read.str(tw, "note", "");
        List<?> po = Save.Read.list(tw, "pickOffers");
        for (int i = 0; i < 2; i++) r.shop.pickOffers[i] =
            i < po.size() ? Math.max(0, Arrays.asList(Upgrade.ID).indexOf(po.get(i))) : i;
        r.shop.pickChosen = Save.Read.num(tw, "pickChosen", -1);
        if (r.shop.pickChosen < -1 || r.shop.pickChosen > 1) r.shop.pickChosen = -1;
        r.shop.shopUpgrade = Arrays.asList(Upgrade.ID).indexOf(
            Save.Read.str(tw, "shopUpgrade", "none")
        );
        r.shop.buying =
            Save.Read.bool(tw, "buying", false) && r.phase == PICK && r.shop.pickChosen >= 0;
        if (
            r.phase == MAP &&
            (r.floor < 1 ||
                r.floor >= TARGET.length ||
                r.rooms[r.floor][0] + r.rooms[r.floor][1] < 0)
        ) throw new IllegalArgumentException("no rooms to choose from");
        ids(CHARM_ID, m, "charms", r.charms);
        ids(CHARM_ID, m, "offers", r.shop.offers);
        r.swaps = Save.Read.num(m, "swaps", MAX_SWAPS);
        r.broom = Save.Read.num(m, "broom", 0);
        ids(POWER_ID, m, "powerups", r.bag());
        r.score = Save.Read.num(m, "score", 0);
        r.piecesLeft = Save.Read.num(m, "piecesLeft", 0);
        r.undoUsed = Save.Read.bool(m, "undoUsed", false);
        r.scale = Save.Read.dec(m, "difficulty", 1);
        Map<String, Object> b = section(m, "boss");
        r.hp = Save.Read.num(b, "hp", r.maxHp());
        r.lord.read(b);
        Map<String, Object> s = section(m, "shop");
        r.shop.rerollCost = Save.Read.num(s, "reroll", Shop.START_REROLL);
        r.shop.payout = Save.Read.num(s, "payout", 0);
        r.shop.interest = Save.Read.num(s, "interest", 0);
        Map<String, Object> t = section(m, "stats");
        r.bestMove = Save.Read.num(t, "bestMove", 0);
        r.bestLines = Save.Read.num(t, "bestLines", 0);
        r.totalLines = Save.Read.num(t, "totalLines", 0);
        r.lord.evictions = Save.Read.num(t, "evictions", 0);
        r.skipped = Save.Read.bool(t, "skipped", false);
        r.lastPoints = Save.Read.num(t, "lastPoints", 0);
        r.lastMult = Save.Read.num(t, "lastMult", 0);
        r.lostWhy = Save.Read.str(t, "lostWhy", "");
        r.counted = Save.Read.num(m, "countedPiece", -1);
        r.g.read(m);
        r.rng.restore(Save.Read.big(m, "rng", r.rng.state()));
        return r;
    }

    private static Map<String, Object> section(Map<String, Object> m, String k) {
        Object o = m.get(k);
        return o == null ? new LinkedHashMap<String, Object>() : Save.Read.map(o);
    }

    private static List<String> names(String[] table, List<Integer> ids) {
        List<String> out = new ArrayList<String>();
        for (int id : ids) out.add(table[id]);
        return out;
    }

    /** Reads a list of names back into ids. Anything we no longer have is dropped. */
    private static void ids(String[] table, Map<String, Object> m, String k, List<Integer> into) {
        into.clear();
        for (Object o : Save.Read.list(m, k)) {
            int id = Arrays.asList(table).indexOf(o);
            if (id >= 0) into.add(id);
        }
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

    public int target() {
        return boss()
            ? maxHp()
            : Math.round(TARGET[floor] * scale * (roomKind == HARD ? HARD_SCALE : 1));
    }

    float scale = 1;

    public int maxHp() {
        return Math.round(BOSS_HP * scale);
    }

    /** Grieg's mother's gift, taken before floor 1. 0: coins, 1: a Charm, 2: a rare Charm, harder. */
    public void bless(int choice) {
        if (choice == 0) {
            coins += Mother.COINS;
            return;
        }
        boolean rare = choice == 2;
        ArrayList<Integer> pool = new ArrayList<Integer>();
        for (int i = 0; i < Charm.REGULAR; i++) if (
            Charm.PRICE[i] >= 8 == rare && !has(i)
        ) pool.add(i);
        charms.add(pool.get(rng.nextInt(pool.size())));
        if (rare) scale = Mother.RISK;
    }

    /** What the shop says is coming after it. */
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

    /** How far this run got, for comparing runs. Bigger is better. */
    public int rank() {
        if (phase == WON) return Integer.MAX_VALUE;
        long done = boss() ? maxHp() - hp : Math.min(score, target());
        return floor * 100000 + 1 + (int) ((done * 99000) / target());
    }

    public String describe() {
        if (phase == WON) return "Best: beat the Landlord";
        if (boss()) return "Best: Landlord, " + hp + " health left";
        return "Best: floor " + (floor + 1) + ", " + score + " / " + target();
    }

    /** Seeds who is on each floor. Zero means no characters, which is what old saves get. */
    public long castSeed;
    /** Clears left that Sir Resting's armour halves. */
    public int armour;
    /** Pieces placed on this floor, for the characters that act every few pieces. */
    public int folkTick;

    /** The character on this floor, or -1. */
    public int folk() {
        return boss() ? -1 : Folk.at(castSeed, floor);
    }

    boolean tough() {
        return roomKind == HARD;
    }

    /** The Boyg hides what is coming. */
    public boolean fog() {
        return folk() == Folk.BOYG && phase == PLAY;
    }

    /** On a tough fight the Boyg hides where a piece will land too. */
    public boolean hideLanding() {
        return fog() && tough();
    }

    /** The Mimic shows the wrong NEXT piece once (twice on a tough fight). */
    public boolean liar() {
        return folk() == Folk.MIMIC && (g.pieces == 6 || (tough() && g.pieces == 12));
    }

    void startFloor() {
        phase = PLAY;
        undoUsed = false;
        swaps = MAX_SWAPS;
        score = lastPoints = lastMult = 0;
        piecesLeft = boss() ? 0 : PIECES[floor];
        hp = maxHp();
        news = 0;
        lord.reset(boss(), hearts);
        g.minLevel = 0;
        g.look = boss() ? 0 : 2;
        int f = folk();
        g.repeatEvery = f == Folk.HUMMER ? (tough() ? 2 : 3) : 0;
        g.reset();
        g.events = 0;
        folkTick = 0;
        armour = f == Folk.KNIGHT ? (tough() ? 5 : 3) : 0;
        if (f == Folk.TROLL) {
            int col = 4 + rng.nextInt(2);
            for (int i = 0; i < (tough() ? 5 : 3); i++) g.board[Game.H - 1 - i][col] = GARBAGE;
        }
        if (f == Folk.WEBB) for (int i = 0; i < (tough() ? 3 : 2); i++) {
            int[] row = new int[Game.W];
            Arrays.fill(row, GARBAGE);
            row[rng.nextInt(Game.W)] = 0;
            g.board[Game.H - 1 - i] = row;
        }
    }

    /** What a clear scores once the character on this floor has had their say. */
    int folkPoints(int lines, int points) {
        int f = folk();
        if (f == Folk.BARD && lines == 1) return points / (tough() ? 4 : 2);
        if (f == Folk.KNIGHT && armour > 0) {
            armour--;
            return points / 2;
        }
        return points;
    }

    /** Characters that act every few pieces. */
    void folkTurn() {
        int f = folk();
        folkTick++;
        int every = tough() ? 4 : 6;
        if (folkTick % every != 0) return;
        if (f == Folk.RAT && coins > 1) {
            coins--;
            news |= NIBBLED;
        } else if (f == Folk.MOULDER) {
            ArrayList<int[]> squares = new ArrayList<int[]>();
            for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) {
                int v = g.board[y][x];
                if (v != 0 && v != GARBAGE) squares.add(new int[] { x, y });
            }
            if (squares.isEmpty()) return;
            int[] q = squares.get(rng.nextInt(squares.size()));
            g.board[q[1]][q[0]] = GARBAGE;
            news |= BUTTONED;
        }
    }

    boolean gemRoll() {
        return has(Charm.MASTER_KEY) || rng.nextFloat() < GEM_CHANCE;
    }

    // The Landlord's half of the fight is in Landlord; these are what the screens ask most.
    public boolean live() {
        return boss() && lord.live();
    }

    public int rentRows() {
        return lord.rentRows();
    }

    public int maxStrikes() {
        return lord.maxStrikes();
    }

    /** Gives the player a countdown before real time starts again, e.g. after a pause. */
    public void brace() {
        if (boss()) lord.brace();
    }

    /** The clock. It only matters during an eviction; everything else waits for you. */
    public void tick(long ms) {
        if (phase == PLAY && boss()) lord.tick(ms);
    }

    public boolean has(int charm) {
        return charms.contains(charm);
    }

    /** Bitmask of the owned Charms that do something for this clear. */
    int fired(int lines, int red, boolean bottom) {
        int f = 0;
        if (has(Charm.PURIST) && lines == 4) f |= 1 << Charm.PURIST;
        if (has(Charm.RED_SCARE) && red > 0) f |= 1 << Charm.RED_SCARE;
        if (has(Charm.BASEMENT) && bottom) f |= 1 << Charm.BASEMENT;
        if (has(Charm.PROCRASTINATOR) && !boss() && piecesLeft <= 5) f |= 1 << Charm.PROCRASTINATOR;
        if (has(Charm.DOUBLE_DIP) && lines == 2) f |= 1 << Charm.DOUBLE_DIP;
        if (has(Charm.MINIMALIST) && charms.size() < SLOTS) f |= 1 << Charm.MINIMALIST;
        if (has(Charm.CHEAPSKATE) && coins >= 5) f |= 1 << Charm.CHEAPSKATE;
        if (has(Charm.VIOLIN)) f |= 1 << Charm.VIOLIN;
        return f;
    }

    int mult(int lines, int combo, int red) {
        int m = Math.max(1, combo);
        if (has(Charm.PURIST) && lines == 4) m += 4;
        if (has(Charm.RED_SCARE)) m += red;
        if (has(Charm.PROCRASTINATOR) && !boss() && piecesLeft <= 5) m += 10;
        if (has(Charm.DOUBLE_DIP) && lines == 2) m += 3;
        if (has(Charm.MINIMALIST)) m += 2 * (SLOTS - charms.size());
        if (has(Charm.CHEAPSKATE)) m += Math.min(6, coins / 5);
        if (has(Charm.VIOLIN)) m *= 3;
        return m;
    }

    /**
     * What placing the current piece where it's aimed would score, as {points, mult}, or null if
     * it wouldn't clear anything. Changes nothing.
     */
    public int[] preview() {
        if (phase != PLAY || g.over) return null;
        int[][] b = Game.copy(g.board);
        int y = g.ghostY();
        for (int[] c : Game.cells(g.type, g.rot)) b[y + c[1]][g.px + c[0]] = g.type + 1;
        int n = 0,
            red = 0;
        boolean bottom = false;
        for (int row = 0; row < Game.H; row++) {
            boolean full = true;
            int reds = 0;
            for (int v : b[row]) {
                if (v == 0) full = false;
                if (v == RED) reds++;
            }
            if (!full) continue;
            n++;
            red += reds;
            if (row == Game.H - 1) bottom = true;
        }
        if (n == 0) return null;
        return new int[] {
            BASE[n] * (bottom && has(Charm.BASEMENT) ? 3 : 1),
            mult(n, g.combo + 1, red),
        };
    }

    /** Call after g has locked a piece, with g.events still set. */
    public void afterLock() {
        if (phase != PLAY || (g.events & Game.LOCK) == 0) return;
        if (g.collected != null) {
            for (int id : g.collected) if (bag().size() < BAG_SIZE) bag().add(id);
            g.collected.clear();
        }
        if ((g.events & Game.CLEAR) != 0) {
            int n = g.clearedCount,
                red = 0;
            totalLines += n;
            boolean bottom = false;
            int junk = 0;
            for (int i = 0; i < n; i++) {
                if (g.clearedRows[i] == Game.H - 1) bottom = true;
                boolean junky = false;
                for (int v : g.clearedCells[i]) {
                    if (v == RED) red++;
                    if (v == GARBAGE) junky = true;
                }
                if (junky) junk++;
            }
            if (boss() && junk > 0) junkCleared(junk);
            lastPoints =
                BASE[n] * (bottom && has(Charm.BASEMENT) ? 3 : 1) + Upgrade.BLAST_POINTS * g.blown;
            if (!boss()) lastPoints = folkPoints(n, lastPoints);
            lastMult = mult(n, g.combo, red) + Upgrade.MULT * g.multCleared;
            coins += Upgrade.COINS * g.goldCleared;
            if (boss()) lord.stun += Upgrade.FREE * g.freezeCleared;
            else piecesLeft += Upgrade.FREE * g.freezeCleared;
            lastFired = fired(n, red, bottom);
            int gained = lastPoints * lastMult;
            if (boss()) gained = lord.gain(gained);
            if (gained > bestMove) {
                bestMove = gained;
                bestLines = n;
            }
            score += gained;
            if (boss() && Juice.tier(gained, maxHp()) == Juice.INCREDIBLE) swaps = Math.min(
                MAX_SWAPS,
                swaps + 1
            );
            if (boss()) {
                hp = Math.max(0, hp - gained);
                if (hp <= maxHp() / 2) lord.enrage();
            }
        }
        if (boss()) {
            if (hp == 0) phase = WON;
            else if (g.over) lose("You topped out");
            else if (lord.mode == Landlord.TURNS) lord.turn(
                (g.events & Game.CLEAR) != 0 ? g.clearedCount : 0
            );
            return;
        }
        folkTurn();
        piecesLeft--;
        if (score >= target()) winFloor();
        else if (g.over) lose("You topped out");
        else if (piecesLeft == 0) lose("Out of pieces");
    }

    void lose(String why) {
        lostWhy = why;
        // the Landlord is the last stand; anywhere else, a heart buys another go
        if (!boss() && hearts > 1) {
            hearts--;
            phase = RETRY;
        } else {
            if (!boss()) hearts = 0;
            phase = LOST;
        }
    }

    void winFloor() {
        phase = shop.open() ? PICK : SHOP;
    }

    // ---- the shop, which has its own class ----

    public boolean pick(int i) {
        return shop.pick(i);
    }

    public boolean buyUpgrade() {
        return shop.buyUpgrade();
    }

    public void cancelBuy() {
        shop.cancelBuy();
    }

    public boolean canUpgrade(int shape) {
        return shop.canUpgrade(shape);
    }

    public boolean upgrade(int shape) {
        return shop.upgrade(shape);
    }

    public boolean buy(int slot) {
        return shop.buy(slot);
    }

    public boolean sell(int slot) {
        return shop.sell(slot);
    }

    public boolean reroll() {
        return shop.reroll();
    }

    public void next() {
        if (phase != SHOP) return;
        floor++;
        if (boss()) {
            startFloor();
            return;
        }
        buildTower();
        phase = MAP;
    }

    void afterLockKeepingEvents() {
        if ((g.events & Game.LOCK) != 0 && counted != g.pieces) {
            counted = g.pieces;
            afterLock();
        }
    }

    int counted = -1;

    /**
     * Drops the piece and deals with the result in one step. Doing these separately leaves a
     * moment where the board is dead but the run still says it's playing, and that can be saved.
     */
    public void drop() {
        if (phase != PLAY || g.over) return;
        g.hardDrop();
        counted = g.pieces;
        afterLock();
    }

    /** Call on a run that was just loaded: a dead board can't still be in play. */
    public void settle() {
        if (phase == PLAY && g.over) lose("You topped out");
    }
}
