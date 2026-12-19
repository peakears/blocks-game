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
    // The Landlord is turn-based: clear RENT_LINES before the rent is due or take junk and a strike.
    static final int RENT_LINES = 2,
        RENT_PIECES = 6,
        ANGRY_RENT_PIECES = 5,
        RENT_ROWS = 2,
        ANGRY_RENT_ROWS = 3,
        STRIKES = 3,
        STUN_PIECES = 5;
    // Three strikes and time unfreezes.
    // a beat to read the notice, then 3, 2, 1
    static final long COUNT_MS = 700,
        NOTICE_MS = 400 + 3 * COUNT_MS,
        FRENZY_MS = 15000,
        FRENZY_JUNK_MS = 6000;
    static final int FRENZY_LEVEL = 6;
    public static final int TURNS = 0,
        NOTICE = 1,
        FRENZY = 2;
    public static final int PAID = 1,
        STRIKE = 2,
        SURVIVED = 4,
        BROOM = 8,
        NIBBLED = 16,
        BUTTONED = 32;
    static final int[] BASE = { 0, 10, 30, 60, 120 };
    static final int SLOTS = 5,
        START_REROLL = 2,
        PAYOUT = 8;
    static final int RED = 5,
        GARBAGE = 8;

    public static final int PURIST = 0,
        RED_SCARE = 1,
        BASEMENT = 2,
        PROCRASTINATOR = 3,
        VIOLIN = 4,
        DOUBLE_DIP = 5,
        MINIMALIST = 6,
        CHEAPSKATE = 7,
        // Landlord charms: only sold in the shop before the Landlord, and only help against him
        RENT_CONTROL = 8,
        LOOPHOLE = 9,
        NOISE_COMPLAINT = 10,
        MASTER_KEY = 11;
    /** Charms below this can turn up anywhere; the rest are a boss's. */
    public static final int REGULAR = 8;
    public static final String[] NAME = {
        "Purist",
        "Red Scare",
        "Basement Dweller",
        "Procrastinator",
        "Grieg's Violin",
        "Double Dip",
        "Minimalist",
        "Cheapskate",
        "Rent Control",
        "Lease Loophole",
        "Noise Complaint",
        "Master Key",
    };
    public static final String[] DESC = {
        "Crescendos get +4 mult",
        "+1 mult per red block in a cleared line",
        "Clearing the bottom row scores triple",
        "+10 mult on your last 5 pieces of a floor",
        "x3 mult. The music never stops speeding up",
        "Doubles get +3 mult",
        "+2 mult per empty Charm slot",
        "+1 mult per 5 coins held, up to +6",
        "Rent comes due 2 pieces later",
        "Each missed rent makes 1 fewer junk row",
        "x1.5 points while the rent clock is frozen",
        "Every missed rent hides a powerup in the junk",
    };
    public static final String[] ICON = {
        "\uD83D\uDC8E",
        "\uD83D\uDEA9",
        "\uD83D\uDCE6",
        "\u23F0",
        "\uD83C\uDFBB",
        "\uD83C\uDF66",
        "\uD83C\uDF43",
        "\uD83D\uDC37",
        "\uD83C\uDFF7",
        "\uD83D\uDD73",
        "\uD83D\uDCE3",
        "\uD83D\uDD11",
    };
    public static final int[] PRICE = { 7, 6, 7, 6, 10, 6, 8, 5, 10, 10, 10, 10 };

    public static boolean landlordCharm(int id) {
        return id >= REGULAR;
    }

    public final Game g = new Game();
    public final ArrayList<Integer> charms = new ArrayList<Integer>();
    public final ArrayList<Integer> offers = new ArrayList<Integer>();
    public int phase, floor, coins, score, piecesLeft, hp, reroll, payout, interest;
    public int lastPoints, lastMult, lastFired, bestMove, bestLines;
    public int mode, strikes, rentIn, rentPaid, stun;
    public long noticeMs, frenzyMs, junkMs;
    /** What the boss just did, for the screen to announce and clear. */
    public int news;
    /** For the recap at the end of the run. */
    public int totalLines, evictions;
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
        return phase == PLAY && !g.over && !(boss() && mode == NOTICE);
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

    public boolean angry, undoUsed;

    // Piece upgrades: a square on one of your shapes that does something when it's cleared.
    // The ids are Game.UP_* minus one.
    static final String[] UP_ID = { "bomb", "freeze", "gold", "mult" };
    public static final String[] UP_NAME = { "Bomb", "Freeze", "Gold", "Mult" };
    public static final String[] UP_ICON = { "\uD83D\uDCA3", "\u2744", "\uD83E\uDE99", "\u26A1" };
    public static final String[] UP_DESC = {
        "Blows up the squares around it",
        "2 free pieces (stops the rent clock)",
        "+5 coins",
        "+3 mult",
    };
    public static final String[] UP_LONG = {
        "When this square clears, it blows up the squares around it.",
        "When this square clears, you get 2 free pieces. Against the Landlord, the rent clock stops.",
        "When this square clears, you earn 5 coins.",
        "When this square clears, that clear scores +3 mult.",
    };
    static final int MAX_PER_SHAPE = 2,
        UP_COINS = 5,
        BLAST_POINTS = 5,
        UP_MULT = 3,
        UP_FREE = 2;
    static final float EXTRA_UPGRADE_CHANCE = .3f;
    /** The two upgrades on offer, and which one the player has picked so far (-1: none). */
    public final int[] pickOffers = new int[2];
    public int pickChosen = -1;
    /** The upgrade for sale this shop visit (-1: none, or already bought), and whether a purchase is mid-way. */
    public int shopUpgrade = -1;
    public boolean buying;
    public static final int UP_PRICE = 8;
    /** Arriving at the Landlord with 2 or more hearts gives a fourth strike. */
    public boolean cushion;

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
    private final Rng rng;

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
        for (int i = 0; i < REGULAR; i++) if (!has(i)) pool.add(i);
        if (roll == 1 && bag().size() < BAG_SIZE) {
            int id = rng.nextInt(POWER_NAME.length);
            bag().add(id);
            note = "A stranger hands you a " + POWER_NAME[id] + ".";
        } else if (roll == 2 && charms.size() < SLOTS && !pool.isEmpty()) {
            int id = pool.get(rng.nextInt(pool.size()));
            charms.add(id);
            note = "Grandma presses a charm into your hand: " + NAME[id] + ".";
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
    static final String[] MODE_ID = { "turns", "notice", "frenzy" };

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
        for (int id : pickOffers) po.add(UP_ID[id]);
        tw.put("pickOffers", po);
        tw.put("pickChosen", pickChosen);
        tw.put("shopUpgrade", shopUpgrade < 0 ? "none" : UP_ID[shopUpgrade]);
        tw.put("buying", buying);
        m.put("tower", tw);
        m.put("charms", names(CHARM_ID, charms));
        m.put("offers", names(CHARM_ID, offers));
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
        b.put("angry", angry);
        b.put("phase", MODE_ID[mode]);
        b.put("strikes", strikes);
        b.put("cushion", cushion);
        b.put("rentIn", rentIn);
        b.put("rentPaid", rentPaid);
        b.put("stun", stun);
        b.put("noticeMs", noticeMs);
        b.put("frenzyMs", frenzyMs);
        b.put("junkMs", junkMs);
        m.put("boss", b);
        Map<String, Object> s = new LinkedHashMap<String, Object>();
        s.put("reroll", reroll);
        s.put("payout", payout);
        s.put("interest", interest);
        m.put("shop", s);
        Map<String, Object> t = new LinkedHashMap<String, Object>();
        t.put("bestMove", bestMove);
        t.put("bestLines", bestLines);
        t.put("totalLines", totalLines);
        t.put("evictions", evictions);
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
        for (int i = 0; i < 2; i++) r.pickOffers[i] =
            i < po.size() ? Math.max(0, Arrays.asList(UP_ID).indexOf(po.get(i))) : i;
        r.pickChosen = Save.Read.num(tw, "pickChosen", -1);
        if (r.pickChosen < -1 || r.pickChosen > 1) r.pickChosen = -1;
        r.shopUpgrade = Arrays.asList(UP_ID).indexOf(Save.Read.str(tw, "shopUpgrade", "none"));
        r.buying = Save.Read.bool(tw, "buying", false) && r.phase == PICK && r.pickChosen >= 0;
        if (
            r.phase == MAP &&
            (r.floor < 1 ||
                r.floor >= TARGET.length ||
                r.rooms[r.floor][0] + r.rooms[r.floor][1] < 0)
        ) throw new IllegalArgumentException("no rooms to choose from");
        ids(CHARM_ID, m, "charms", r.charms);
        ids(CHARM_ID, m, "offers", r.offers);
        r.swaps = Save.Read.num(m, "swaps", MAX_SWAPS);
        r.broom = Save.Read.num(m, "broom", 0);
        ids(POWER_ID, m, "powerups", r.bag());
        r.score = Save.Read.num(m, "score", 0);
        r.piecesLeft = Save.Read.num(m, "piecesLeft", 0);
        r.undoUsed = Save.Read.bool(m, "undoUsed", false);
        r.scale = Save.Read.dec(m, "difficulty", 1);
        Map<String, Object> b = section(m, "boss");
        r.hp = Save.Read.num(b, "hp", r.maxHp());
        r.angry = Save.Read.bool(b, "angry", false);
        r.mode = Save.Read.name(MODE_ID, b, "phase", TURNS);
        r.strikes = Save.Read.num(b, "strikes", 0);
        r.cushion = Save.Read.bool(b, "cushion", false);
        r.rentIn = Save.Read.num(b, "rentIn", r.rentPieces());
        r.rentPaid = Save.Read.num(b, "rentPaid", 0);
        r.stun = Save.Read.num(b, "stun", 0);
        r.noticeMs = Save.Read.big(b, "noticeMs", 0);
        r.frenzyMs = Save.Read.big(b, "frenzyMs", 0);
        r.junkMs = Save.Read.big(b, "junkMs", FRENZY_JUNK_MS);
        Map<String, Object> s = section(m, "shop");
        r.reroll = Save.Read.num(s, "reroll", START_REROLL);
        r.payout = Save.Read.num(s, "payout", 0);
        r.interest = Save.Read.num(s, "interest", 0);
        Map<String, Object> t = section(m, "stats");
        r.bestMove = Save.Read.num(t, "bestMove", 0);
        r.bestLines = Save.Read.num(t, "bestLines", 0);
        r.totalLines = Save.Read.num(t, "totalLines", 0);
        r.evictions = Save.Read.num(t, "evictions", 0);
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
        for (int i = 0; i < REGULAR; i++) if (PRICE[i] >= 8 == rare && !has(i)) pool.add(i);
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
        angry = false;
        mode = TURNS;
        strikes = stun = rentPaid = news = 0;
        cushion = boss() && hearts >= 2;
        noticeMs = frenzyMs = junkMs = 0;
        rentIn = rentPieces();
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

    int rentPieces() {
        return (angry ? ANGRY_RENT_PIECES : RENT_PIECES) + (has(RENT_CONTROL) ? 2 : 0);
    }

    public int rentRows() {
        return (angry ? ANGRY_RENT_ROWS : RENT_ROWS) - (has(LOOPHOLE) ? 1 : 0);
    }

    /** Noise Complaint: hits land harder while the rent clock is stopped. */
    int bossGain(int gained) {
        return has(NOISE_COMPLAINT) && stun > 0 ? (gained * 3) / 2 : gained;
    }

    boolean gemRoll() {
        return has(MASTER_KEY) || rng.nextFloat() < GEM_CHANCE;
    }

    /** True while pieces fall by themselves. */
    public boolean live() {
        return boss() && mode == FRENZY;
    }

    public boolean has(int charm) {
        return charms.contains(charm);
    }

    /** Bitmask of the owned Charms that do something for this clear. */
    int fired(int lines, int red, boolean bottom) {
        int f = 0;
        if (has(PURIST) && lines == 4) f |= 1 << PURIST;
        if (has(RED_SCARE) && red > 0) f |= 1 << RED_SCARE;
        if (has(BASEMENT) && bottom) f |= 1 << BASEMENT;
        if (has(PROCRASTINATOR) && !boss() && piecesLeft <= 5) f |= 1 << PROCRASTINATOR;
        if (has(DOUBLE_DIP) && lines == 2) f |= 1 << DOUBLE_DIP;
        if (has(MINIMALIST) && charms.size() < SLOTS) f |= 1 << MINIMALIST;
        if (has(CHEAPSKATE) && coins >= 5) f |= 1 << CHEAPSKATE;
        if (has(VIOLIN)) f |= 1 << VIOLIN;
        return f;
    }

    int mult(int lines, int combo, int red) {
        int m = Math.max(1, combo);
        if (has(PURIST) && lines == 4) m += 4;
        if (has(RED_SCARE)) m += red;
        if (has(PROCRASTINATOR) && !boss() && piecesLeft <= 5) m += 10;
        if (has(DOUBLE_DIP) && lines == 2) m += 3;
        if (has(MINIMALIST)) m += 2 * (SLOTS - charms.size());
        if (has(CHEAPSKATE)) m += Math.min(6, coins / 5);
        if (has(VIOLIN)) m *= 3;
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
        return new int[] { BASE[n] * (bottom && has(BASEMENT) ? 3 : 1), mult(n, g.combo + 1, red) };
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
            lastPoints = BASE[n] * (bottom && has(BASEMENT) ? 3 : 1) + BLAST_POINTS * g.blown;
            if (!boss()) lastPoints = folkPoints(n, lastPoints);
            lastMult = mult(n, g.combo, red) + UP_MULT * g.multCleared;
            coins += UP_COINS * g.goldCleared;
            if (boss()) stun += UP_FREE * g.freezeCleared;
            else piecesLeft += UP_FREE * g.freezeCleared;
            lastFired = fired(n, red, bottom);
            int gained = lastPoints * lastMult;
            if (boss()) gained = bossGain(gained);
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
                if (hp <= maxHp() / 2 && !angry) {
                    angry = true;
                    rentIn = Math.min(rentIn, ANGRY_RENT_PIECES);
                }
            }
        }
        if (boss()) {
            if (hp == 0) phase = WON;
            else if (g.over) lose("You topped out");
            else if (mode == TURNS) bossTurn((g.events & Game.CLEAR) != 0 ? g.clearedCount : 0);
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
        interest = Math.min(5, coins / 5);
        payout = (PAYOUT + piecesLeft / 3) * (roomKind == HARD ? 2 : 1);
        coins += payout + interest;
        reroll = START_REROLL;
        shopUpgrade = 0;
        stock();
        // the first floor and every tough fight always give one; a normal fight sometimes does
        if (floor == 0 || roomKind == HARD || rng.nextFloat() < EXTRA_UPGRADE_CHANCE) {
            int first = rng.nextInt(UP_ID.length),
                second = (first + 1 + rng.nextInt(UP_ID.length - 1)) % UP_ID.length;
            pickOffers[0] = first;
            pickOffers[1] = second;
            pickChosen = -1;
            phase = PICK;
        } else phase = SHOP;
    }

    /** First step of a reward: which of the two upgrades. */
    public boolean pick(int i) {
        if (phase != PICK || i < 0 || i > 1) return false;
        pickChosen = i;
        return true;
    }

    /** Starts buying the shop's upgrade: on to choosing a shape, and nothing is paid until then. */
    public boolean buyUpgrade() {
        if (phase != SHOP || shopUpgrade < 0 || coins < UP_PRICE) return false;
        boolean room = false;
        for (int s = 0; s < 7; s++) room |= canUpgrade(s);
        if (!room) return false;
        buying = true;
        pickOffers[0] = pickOffers[1] = shopUpgrade;
        pickChosen = 0;
        phase = PICK;
        return true;
    }

    public void cancelBuy() {
        if (phase != PICK || !buying) return;
        buying = false;
        pickChosen = -1;
        phase = SHOP;
    }

    /** Can this shape take another upgrade? */
    public boolean canUpgrade(int shape) {
        int n = 0;
        for (int v : g.upgrades[shape]) if (v != 0) n++;
        return n < MAX_PER_SHAPE;
    }

    /** Second step: which shape gets it. The square is chosen at random. */
    public boolean upgrade(int shape) {
        if (
            phase != PICK || pickChosen < 0 || shape < 0 || shape > 6 || !canUpgrade(shape)
        ) return false;
        ArrayList<Integer> free = new ArrayList<Integer>();
        for (int i = 0; i < 4; i++) if (g.upgrades[shape][i] == 0) free.add(i);
        g.upgrades[shape][free.get(rng.nextInt(free.size()))] = pickOffers[pickChosen] + 1;
        if (buying) {
            coins -= UP_PRICE;
            shopUpgrade = -1;
            buying = false;
        }
        pickChosen = -1;
        phase = SHOP;
        return true;
    }

    void stock() {
        offers.clear();
        ArrayList<Integer> pool = new ArrayList<Integer>(),
            landlord = new ArrayList<Integer>();
        for (int i = 0; i < NAME.length; i++) if (!has(i)) (landlordCharm(i) ? landlord : pool).add(
            i
        );
        Collections.shuffle(pool, rng);
        Collections.shuffle(landlord, rng);
        // the shop before the Landlord sells two charms made for him, and one ordinary one
        boolean preBoss = floor + 1 == TARGET.length;
        int boss = preBoss ? Math.min(2, landlord.size()) : 0;
        for (int i = 0; i < boss; i++) offers.add(landlord.get(i));
        for (int i = 0; i < Math.min(3 - boss, pool.size()); i++) offers.add(pool.get(i));
        // one upgrade a visit: rerolling changes which, but can't bring a bought one back
        if (shopUpgrade >= 0) shopUpgrade = rng.nextInt(UP_ID.length);
    }

    public boolean buy(int slot) {
        if (phase != SHOP || slot < 0 || slot >= offers.size()) return false;
        int id = offers.get(slot);
        if (charms.size() >= SLOTS || coins < PRICE[id]) return false;
        coins -= PRICE[id];
        charms.add(id);
        offers.remove(slot);
        return true;
    }

    public boolean sell(int slot) {
        if (phase != SHOP || slot < 0 || slot >= charms.size()) return false;
        coins += PRICE[charms.remove(slot)] / 2;
        return true;
    }

    public boolean reroll() {
        if (phase != SHOP || coins < reroll) return false;
        coins -= reroll;
        reroll++;
        stock();
        return true;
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

    /** The Landlord's side of a placed piece. */
    void bossTurn(int lines) {
        if (stun > 0) {
            stun--;
            return;
        }
        rentPaid += lines;
        if (rentPaid >= RENT_LINES) {
            news |= PAID;
            rentPaid = 0;
            rentIn = rentPieces();
            return;
        }
        if (--rentIn > 0) return;
        for (int i = 0; i < rentRows() && phase == PLAY; i++) raiseFloor(i == 0 && gemRoll());
        rentPaid = 0;
        rentIn = rentPieces();
        if (phase != PLAY) return;
        news |= STRIKE;
        if (++strikes >= maxStrikes()) {
            mode = NOTICE;
            noticeMs = NOTICE_MS;
            frenzyMs = FRENZY_MS;
            junkMs = FRENZY_JUNK_MS;
        }
    }

    /** Strikes before time unfreezes: a spare heart buys a fourth. */
    public int maxStrikes() {
        return STRIKES + (cushion ? 1 : 0);
    }

    /** Gives the player a countdown before real time starts again, e.g. after a pause. */
    public void brace() {
        if (!boss() || mode == TURNS) return;
        mode = NOTICE;
        noticeMs = NOTICE_MS;
    }

    /** The clock. It only matters during an eviction; everything else waits for you. */
    public void tick(long ms) {
        if (phase != PLAY || !boss() || mode == TURNS) return;
        if (mode == NOTICE) {
            noticeMs -= ms;
            if (noticeMs <= 0) {
                mode = FRENZY;
                g.minLevel = FRENZY_LEVEL;
                counted = g.pieces;
            }
            return;
        }
        g.tick(ms);
        afterLockKeepingEvents();
        if (phase != PLAY) return;
        frenzyMs -= ms;
        if (frenzyMs <= 0) {
            mode = TURNS;
            news |= SURVIVED;
            evictions++;
            strikes = rentPaid = 0;
            stun = STUN_PIECES;
            rentIn = rentPieces();
            g.minLevel = 0;
            return;
        }
        junkMs -= ms;
        if (junkMs <= 0) {
            junkMs = FRENZY_JUNK_MS;
            raiseFloor(true);
        }
    }

    void afterLockKeepingEvents() {
        if ((g.events & Game.LOCK) != 0 && counted != g.pieces) {
            counted = g.pieces;
            afterLock();
        }
    }

    private int counted = -1;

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

    void raiseFloor() {
        raiseFloor(false);
    }

    void raiseFloor(boolean gem) {
        for (int v : g.board[0])
            if (v != 0) {
                g.over = true;
                lose("The Landlord raised the roof into you");
                return;
            }
        for (int y = 0; y < Game.H - 1; y++) {
            g.board[y] = g.board[y + 1];
            g.power[y] = g.power[y + 1];
            g.sock[y] = g.sock[y + 1];
        }
        g.power[Game.H - 1] = new int[Game.W];
        g.sock[Game.H - 1] = new int[Game.W];
        int[] row = new int[Game.W];
        Arrays.fill(row, GARBAGE);
        int hole = rng.nextInt(Game.W);
        row[hole] = 0;
        if (gem) g.power[Game.H - 1][(hole + 1 + rng.nextInt(Game.W - 1)) % Game.W] =
            1 + rng.nextInt(POWER_NAME.length);
        g.board[Game.H - 1] = row;
        while (!g.fits(g.rot, g.px, g.py)) {
            if (g.py == 0) {
                g.over = true;
                lose("The Landlord raised the roof into you");
                return;
            }
            g.py--;
        }
    }
}
