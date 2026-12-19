package com.blocks.game;

import java.util.Arrays;
import java.util.Map;

/**
 * The Landlord's side of the boss fight: the rent clock, strikes, evictions, and the junk he
 * raises. Turn-based until three strikes, then a timed eviction. No Android.
 */
public final class Landlord implements Boss {

    // Clear RENT_LINES before the rent is due or take junk and a strike.
    static final int RENT_LINES = 2,
        RENT_PIECES = 6,
        ANGRY_RENT_PIECES = 5,
        RENT_ROWS = 2,
        ANGRY_RENT_ROWS = 3,
        STRIKES = 3,
        STUN_PIECES = 5;
    // a beat to read the notice, then 3, 2, 1
    static final long COUNT_MS = 700,
        NOTICE_MS = 400 + 3 * COUNT_MS,
        FRENZY_MS = 15000,
        FRENZY_JUNK_MS = 6000;
    static final int FRENZY_LEVEL = 6;
    /** The fight is in one of three modes. */
    public static final int TURNS = 0,
        NOTICE = 1,
        FRENZY = 2;
    static final String[] MODE_ID = { "turns", "notice", "frenzy" };

    private final Rogue r;
    public int mode, strikes, rentIn, rentPaid, stun;
    public long noticeMs, frenzyMs, junkMs;
    public boolean angry;
    /** Arriving at the Landlord with 2 or more hearts gives a fourth strike. */
    public boolean cushion;
    /** Evictions survived, for the recap at the end of the run. */
    public int evictions;

    Landlord(Rogue r) {
        this.r = r;
    }

    /** A fresh floor: back to turns, no strikes. */
    @Override
    public void reset(boolean boss, int hearts) {
        angry = false;
        mode = TURNS;
        strikes = stun = rentPaid = 0;
        cushion = boss && hearts >= 2;
        noticeMs = frenzyMs = junkMs = 0;
        rentIn = rentPieces();
    }

    int rentPieces() {
        return (angry ? ANGRY_RENT_PIECES : RENT_PIECES) + (r.has(Charm.RENT_CONTROL) ? 2 : 0);
    }

    public int rentRows() {
        return (angry ? ANGRY_RENT_ROWS : RENT_ROWS) - (r.has(Charm.LOOPHOLE) ? 1 : 0);
    }

    /** Strikes before time unfreezes: a spare heart buys a fourth. */
    public int maxStrikes() {
        return STRIKES + (cushion ? 1 : 0);
    }

    /** Noise Complaint: hits land harder while the rent clock is stopped. */
    @Override
    public int gain(int gained) {
        return r.has(Charm.NOISE_COMPLAINT) && stun > 0 ? (gained * 3) / 2 : gained;
    }

    /** True while pieces fall by themselves. */
    @Override
    public boolean live() {
        return mode == FRENZY;
    }

    /** Half his health gone: the rent comes due sooner and costs more rows. */
    @Override
    public void onDamage(int hp, int maxHp) {
        if (hp > maxHp / 2 || angry) return;
        angry = true;
        rentIn = Math.min(rentIn, ANGRY_RENT_PIECES);
    }

    /** The Landlord's side of a placed piece. */
    @Override
    public void turn(int lines) {
        if (stun > 0) {
            stun--;
            return;
        }
        rentPaid += lines;
        if (rentPaid >= RENT_LINES) {
            r.news |= Rogue.PAID;
            rentPaid = 0;
            rentIn = rentPieces();
            return;
        }
        if (--rentIn > 0) return;
        for (int i = 0; i < rentRows() && r.phase == Rogue.PLAY; i++) raiseFloor(
            i == 0 && r.gemRoll()
        );
        rentPaid = 0;
        rentIn = rentPieces();
        if (r.phase != Rogue.PLAY) return;
        r.news |= Rogue.STRIKE;
        if (++strikes >= maxStrikes()) {
            mode = NOTICE;
            noticeMs = NOTICE_MS;
            frenzyMs = FRENZY_MS;
            junkMs = FRENZY_JUNK_MS;
        }
    }

    /** Gives the player a countdown before real time starts again, e.g. after a pause. */
    @Override
    public void brace() {
        if (mode == TURNS) return;
        mode = NOTICE;
        noticeMs = NOTICE_MS;
    }

    /** The clock. It only matters during an eviction; everything else waits for you. */
    @Override
    public void tick(long ms) {
        if (mode == TURNS) return;
        Game g = r.g;
        if (mode == NOTICE) {
            noticeMs -= ms;
            if (noticeMs <= 0) {
                mode = FRENZY;
                g.minLevel = FRENZY_LEVEL;
                r.counted = g.pieces;
            }
            return;
        }
        g.tick(ms);
        r.afterLockKeepingEvents();
        if (r.phase != Rogue.PLAY) return;
        frenzyMs -= ms;
        if (frenzyMs <= 0) {
            mode = TURNS;
            r.news |= Rogue.SURVIVED;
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

    /** Pushes everything up a row and adds a junk row with one hole. */
    void raiseFloor(boolean gem) {
        Game g = r.g;
        for (int v : g.board[0])
            if (v != 0) {
                roofCollapse();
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
        Arrays.fill(row, Rogue.GARBAGE);
        int hole = r.rng.nextInt(Game.W);
        row[hole] = 0;
        if (gem) g.power[Game.H - 1][(hole + 1 + r.rng.nextInt(Game.W - 1)) % Game.W] =
            1 + r.rng.nextInt(Rogue.POWER_NAME.length);
        g.board[Game.H - 1] = row;
        while (!g.fits(g.rot, g.px, g.py)) {
            if (g.py == 0) {
                roofCollapse();
                return;
            }
            g.py--;
        }
    }

    private void roofCollapse() {
        r.g.over = true;
        r.lose("The Landlord raised the roof into you");
    }

    // ---- saving -----------------------------------------------------------------------------

    @Override
    public void write(Map<String, Object> b) {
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
    }

    @Override
    public void read(Map<String, Object> b) {
        angry = Save.Read.bool(b, "angry", false);
        mode = Save.Read.name(MODE_ID, b, "phase", TURNS);
        strikes = Save.Read.num(b, "strikes", 0);
        cushion = Save.Read.bool(b, "cushion", false);
        rentIn = Save.Read.num(b, "rentIn", rentPieces());
        rentPaid = Save.Read.num(b, "rentPaid", 0);
        stun = Save.Read.num(b, "stun", 0);
        noticeMs = Save.Read.big(b, "noticeMs", 0);
        frenzyMs = Save.Read.big(b, "frenzyMs", 0);
        junkMs = Save.Read.big(b, "junkMs", FRENZY_JUNK_MS);
    }
}
