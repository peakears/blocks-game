package com.blocks.game;

import java.util.*;

/**
 * Plays Crescendo Tower headlessly with a bot, thousands of runs, and prints what happened.
 * Not shipped. Run with ./balance.sh. The bot's skill is a noise level: 0 plays the best
 * move it can find, higher plays a random good-looking move that often.
 */
public class Balance {

    static Random dice = new Random(1);

    // ---- the bot ------------------------------------------------------------------------

    /** Scores a board after a placement: higher is better. */
    static double eval(int[][] b, int lines) {
        int[] h = new int[Game.W];
        int holes = 0;
        for (int x = 0; x < Game.W; x++) {
            int y = 0;
            while (y < Game.H && b[y][x] == 0) y++;
            h[x] = Game.H - y;
            for (int k = y; k < Game.H; k++) if (b[k][x] == 0) holes++;
        }
        int agg = 0,
            bump = 0,
            max = 0;
        for (int x = 0; x < Game.W; x++) {
            agg += h[x];
            max = Math.max(max, h[x]);
            if (x > 0) bump += Math.abs(h[x] - h[x - 1]);
        }
        double[] lineValue = { 0, 0.4, 1.6, 3.5, 7 };
        return -0.51 * agg + lineValue[lines] - 0.36 * holes - 0.18 * bump - (max > 14 ? 3 : 0);
    }

    /** Every place the piece can go: {rot, x, score}. */
    static List<double[]> options(Game g, int type) {
        List<double[]> out = new ArrayList<double[]>();
        for (int rot = 0; rot < 4; rot++) {
            int[][] cells = Game.cells(type, rot);
            for (int x = -2; x < Game.W; x++) {
                int[][] b = Game.copy(g.board);
                boolean ok = true;
                for (int[] c : cells) {
                    int cx = x + c[0];
                    if (cx < 0 || cx >= Game.W) ok = false;
                }
                if (!ok) continue;
                int y = 0;
                boolean fits = true;
                for (int[] c : cells) if (b[y + c[1]][x + c[0]] != 0) fits = false;
                if (!fits) continue;
                while (true) {
                    boolean can = true;
                    for (int[] c : cells) {
                        int yy = y + 1 + c[1];
                        if (yy >= Game.H || b[yy][x + c[0]] != 0) can = false;
                    }
                    if (!can) break;
                    y++;
                }
                for (int[] c : cells) b[y + c[1]][x + c[0]] = 9;
                int lines = 0;
                for (int row = Game.H - 1; row >= 0; row--) {
                    boolean full = true;
                    for (int v : b[row]) if (v == 0) full = false;
                    if (full) {
                        lines++;
                        for (int k = row; k > 0; k--) b[k] = b[k - 1];
                        b[0] = new int[Game.W];
                        row++;
                    }
                }
                out.add(new double[] { rot, x, eval(b, lines) });
            }
        }
        return out;
    }

    static double[] pick(List<double[]> opts, double noise) {
        Collections.sort(
            opts,
            new Comparator<double[]>() {
                public int compare(double[] a, double[] b) {
                    return Double.compare(b[2], a[2]);
                }
            }
        );
        if (opts.isEmpty()) return null;
        if (dice.nextDouble() < noise) return opts.get(dice.nextInt(Math.min(opts.size(), 6)));
        return opts.get(0);
    }

    /** Plays one piece. Returns false if nothing fits. */
    static boolean place(Rogue r, double noise) {
        Game g = r.g;
        List<double[]> cur = options(g, g.type);
        double[] best = pick(cur, noise);
        if (r.swaps > 0 && !(r.boss() && r.lord.mode != Landlord.TURNS)) {
            List<double[]> alt = options(g, g.next);
            double[] other = pick(alt, noise);
            if (best == null || (other != null && other[2] > best[2] + 1.5)) {
                if (r.swap()) best = options(g, g.type).isEmpty()
                    ? null
                    : pick(options(g, g.type), noise);
            }
        }
        if (best == null) {
            g.over = true;
            r.settle();
            return false;
        }
        g.rot = (int) best[0];
        g.px = (int) best[1];
        g.py = 0;
        if (!g.fits(g.rot, g.px, g.py)) {
            g.over = true;
            r.settle();
            return false;
        }
        r.drop();
        return true;
    }

    static int height(Game g) {
        for (int y = 0; y < Game.H; y++) for (int v : g.board[y]) if (v != 0) return Game.H - y;
        return 0;
    }

    // ---- the run ------------------------------------------------------------------------

    static class Stats {

        int runs, reachedBoss, wonRuns;
        int[] attempts = new int[4],
            wins = new int[4];
        int[] firstAttempts = new int[4],
            firstWins = new int[4];
        long[] slack = new long[4];
        long bossHpLeft;
        long coinsEarned;
        int[] folkAttempts = new int[9],
            folkWins = new int[9];
        int[] folkTough = new int[9],
            folkToughWins = new int[9];
        int[] roomHard = new int[1],
            roomHardWins = new int[1];
        int[] heartsAtEnd = new int[4];
        long floorsCleared;
        int[] diedOn = new int[5];
        long bossEvictions;
        double progress;
    }

    /** What the bot spends in the shop. */
    static final int NONE = 0,
        SMART = 1,
        RANDOM = 2;
    // smart buying order: what a thoughtful player grabs first
    static final int[] WISH = {
        Charm.VIOLIN,
        Charm.PURIST,
        Charm.DOUBLE_DIP,
        Charm.MINIMALIST,
        Charm.CHEAPSKATE,
        Charm.PROCRASTINATOR,
        Charm.BASEMENT,
        Charm.RED_SCARE,
        Charm.NOISE_COMPLAINT,
        Charm.RENT_CONTROL,
        Charm.MASTER_KEY,
        Charm.LOOPHOLE,
    };

    static void shop(Rogue r, int policy) {
        if (policy == NONE) return;
        boolean again = true;
        while (again) {
            again = false;
            if (r.charms.size() < Rogue.SLOTS) {
                int bestSlot = -1,
                    bestRank = 99;
                for (int i = 0; i < r.shop.offers.size(); i++) {
                    int id = r.shop.offers.get(i);
                    if (Charm.PRICE[id] > r.coins) continue;
                    if (id >= Charm.REGULAR && lordOnly != id) continue;
                    int rank =
                        policy == RANDOM ? dice.nextInt(50) : Arrays.binarySearch(new int[0], 0);
                    if (policy == SMART) {
                        rank = 50;
                        for (int k = 0; k < WISH.length; k++) if (WISH[k] == id) rank = k;
                    }
                    if (rank < bestRank) {
                        bestRank = rank;
                        bestSlot = i;
                    }
                }
                if (bestSlot >= 0 && r.buy(bestSlot)) again = true;
            }
        }
        // an upgrade, onto the shape that shows up most: the I piece for clears, otherwise anywhere
        if (r.shop.shopUpgrade >= 0 && r.coins >= Upgrade.PRICE && r.buyUpgrade()) {
            int[] order = { 0, 6, 1, 2, 3, 4, 5 };
            for (int s : order) if (r.upgrade(s)) break;
            if (r.phase == Rogue.PICK) r.cancelBuy();
        }
    }

    static void pickUpgrade(Rogue r) {
        r.pick(dice.nextInt(2));
        int[] order = { 0, 6, 1, 2, 3, 4, 5 };
        for (int s : order) if (r.upgrade(s)) return;
    }

    static boolean useSweep(Rogue r) {
        for (int i = 0; i < r.bag().size(); i++) if (
            r.bag().get(i) == Rogue.BOMB && height(r.g) >= 14
        ) return r.usePower(i);
        return false;
    }

    static int forceFolk = -1;

    static long seedFor(int id) {
        int floor = 0;
        for (int f = 0; f < Folk.BY_FLOOR.length; f++) for (int o : Folk.BY_FLOOR[f])
            if (o == id) floor = f;
        // the same character shows up on every floor it can; other floors get a random one
        long s = 1;
        while (Folk.at(s, floor) != id) s += 2;
        return s;
    }

    static int lordOnly = -1;
    static int startCharm = -1;
    static boolean gift = true;
    static int policy = SMART;
    static double noise = 0.0;
    static boolean hardy = false;

    /** Game draws its own pieces from a private generator: seed it so a whole run can be replayed. */
    static void seedGame(Game g, long seed) {
        try {
            java.lang.reflect.Field f = Game.class.getDeclaredField("rng");
            f.setAccessible(true);
            ((Random) f.get(g)).setSeed(seed);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static void playRun(Stats st, long seed) {
        Rogue r = new Rogue(new Rng(seed));
        seedGame(r.g, seed ^ 0x5DEECE66DL);
        r.cast.seed =
            forceFolk == -2 ? 0 : forceFolk >= 0 ? seedFor(forceFolk) : dice.nextLong() | 1L;
        if (gift) r.bless(0);
        if (startCharm >= 0) r.charms.add(startCharm);
        r.startFloor();
        st.runs++;
        boolean[] seen = new boolean[4];
        int guard = 0;
        long startCoins = r.coins;
        while (guard++ < 20000) {
            int ph = r.phase;
            if (ph == Rogue.PLAY) {
                if (r.boss()) {
                    if (r.lord.mode == Landlord.NOTICE) {
                        r.tick(100);
                        continue;
                    }
                    if (r.lord.mode != Landlord.TURNS) {
                        // pieces fall by themselves: a player needs about this long per piece
                        for (int t = 0; t < 8 && r.phase == Rogue.PLAY; t++) r.tick(100);
                        if (r.phase != Rogue.PLAY) continue;
                    }
                    useSweep(r);
                }
                if (!place(r, noise)) {
                    if (r.phase == Rogue.PLAY) break;
                }
            } else if (ph == Rogue.PICK) {
                if (r.shop.buying) r.cancelBuy();
                else pickUpgrade(r);
            } else if (ph == Rogue.SHOP) {
                int f = r.floor;
                shop(r, policy);
                r.next();
            } else if (ph == Rogue.MAP) {
                if (r.map.note.length() > 0) {
                    r.proceed();
                    continue;
                }
                int a = r.map.rooms[r.floor][0],
                    b = r.map.rooms[r.floor][1];
                int side = a < 0 ? 1 : b < 0 ? 0 : prefer(a) >= prefer(b) ? 0 : 1;
                r.choose(side);
            } else if (ph == Rogue.RETRY) {
                r.retry();
            } else break;
            if (r.phase == Rogue.WON || r.phase == Rogue.LOST) {
                // fallthrough to the bookkeeping below via loop top
            }
            record(st, r, seen);
        }
        record(st, r, seen);
        if (r.boss()) {
            st.reachedBoss++;
            st.bossHpLeft += r.phase == Rogue.WON ? 0 : r.hp;
            st.bossEvictions += r.lord.evictions;
        }
        if (r.phase == Rogue.WON) st.wonRuns++;
        st.diedOn[Math.min(4, r.floor)] += r.phase == Rogue.LOST ? 1 : 0;
        st.floorsCleared += Math.min(3, r.floor);
        st.progress +=
            Math.min(3, r.floor) +
            (r.phase == Rogue.WON ? 1.0 : r.boss() ? 1.0 - r.hp / (double) r.maxHp() : 0);
        st.heartsAtEnd[Math.max(0, Math.min(3, r.hearts))]++;
    }

    static int prefer(int kind) {
        // fights are the way forward; rests heal. A bot that likes hearts when it is low.
        return kind == TowerMap.HARD && hardy
            ? 5
            : kind == TowerMap.REST
              ? 3
              : kind == TowerMap.FIGHT
                ? 2
                : kind == TowerMap.MYSTERY
                  ? 1
                  : 0;
    }

    static int lastPhase = -1,
        lastFloor = -1,
        lastKind = -1;
    static boolean lastWasFirst = true;

    /** Notes the end of each floor attempt exactly once. */
    static void record(Stats st, Rogue r, boolean[] seen) {
        // detect transitions out of PLAY on puzzle floors
        if (
            lastPhase == Rogue.PLAY &&
            r.phase != Rogue.PLAY &&
            lastFloor < 3 &&
            lastFloor == r.floor
        ) {
            boolean won = r.phase == Rogue.SHOP || r.phase == Rogue.PICK;
            int f = r.floor;
            st.attempts[f]++;
            if (won) st.wins[f]++;
            if (!seen[f]) {
                st.firstAttempts[f]++;
                if (won) st.firstWins[f]++;
                seen[f] = true;
            }
            if (won) st.slack[f] += r.piecesLeft;
            int fk = r.folk();
            if (fk >= 0) {
                if (r.roomKind == TowerMap.HARD) {
                    st.folkTough[fk]++;
                    if (won) st.folkToughWins[fk]++;
                } else {
                    st.folkAttempts[fk]++;
                    if (won) st.folkWins[fk]++;
                }
            }
            if (r.roomKind == TowerMap.HARD) {
                st.roomHard[0]++;
                if (won) st.roomHardWins[0]++;
            }
        } else if (
            lastPhase == Rogue.PLAY && r.phase != Rogue.PLAY && lastFloor == 3 && r.floor == 3
        ) {
            st.attempts[3]++;
            if (r.phase == Rogue.WON) st.wins[3]++;
        }
        lastPhase = r.phase;
        lastFloor = r.floor;
    }

    static String pct(int a, int b) {
        return b == 0 ? "  - " : String.format("%3d%%", Math.round((100.0 * a) / b));
    }

    public static void main(String[] args) {
        int runs = 1000;
        for (int i = 0; i < args.length; i++) {
            String[] kv = args[i].split("=");
            if (kv[0].equals("runs")) runs = Integer.parseInt(kv[1]);
            if (kv[0].equals("noise")) noise = Double.parseDouble(kv[1]);
            if (kv[0].equals("shop")) policy = kv[1].equals("none")
                ? NONE
                : kv[1].equals("random")
                  ? RANDOM
                  : SMART;
            if (kv[0].equals("charm")) startCharm = Integer.parseInt(kv[1]);
            if (kv[0].equals("lord")) lordOnly = Integer.parseInt(kv[1]);
            if (kv[0].equals("folk")) forceFolk = Integer.parseInt(kv[1]);
            if (kv[0].equals("hard")) hardy = kv[1].equals("1");
            if (kv[0].equals("gift")) gift = kv[1].equals("1");
            if (kv[0].equals("seed")) dice = new Random(Long.parseLong(kv[1]));
        }
        Stats st = new Stats();
        for (int i = 0; i < runs; i++) {
            lastPhase = -1;
            playRun(st, dice.nextLong());
        }
        System.out.println(
            "runs " +
                st.runs +
                "  noise " +
                noise +
                "  shop " +
                policy +
                (startCharm >= 0 ? "  start charm " + Charm.NAME[startCharm] : "")
        );
        System.out.println(
            "reached the Landlord " +
                pct(st.reachedBoss, st.runs) +
                "   beat him " +
                pct(st.wonRuns, st.runs) +
                "   avg floors cleared " +
                String.format("%.2f", st.floorsCleared / (double) st.runs) +
                "   progress(0-4) " +
                String.format("%.2f", st.progress / st.runs)
        );
        for (int f = 0; f < 3; f++) System.out.println(
            "floor " +
                (f + 1) +
                ": first try " +
                pct(st.firstWins[f], st.firstAttempts[f]) +
                "  any try " +
                pct(st.wins[f], st.attempts[f]) +
                " (" +
                st.attempts[f] +
                " tries)" +
                "  avg pieces to spare " +
                String.format("%.1f", st.wins[f] == 0 ? 0 : st.slack[f] / (double) st.wins[f])
        );
        System.out.println(
            "Landlord: tries " +
                st.attempts[3] +
                "  won " +
                st.wins[3] +
                "  avg HP he has left when you lose " +
                (st.reachedBoss - st.wonRuns == 0
                    ? 0
                    : st.bossHpLeft / (st.reachedBoss - st.wonRuns))
        );
        System.out.println(
            "tough fights won " +
                pct(st.roomHardWins[0], st.roomHard[0]) +
                " (" +
                st.roomHard[0] +
                ")"
        );
        System.out.println(
            "died on floor 1/2/3/boss: " +
                st.diedOn[0] +
                "/" +
                st.diedOn[1] +
                "/" +
                st.diedOn[2] +
                "/" +
                st.diedOn[3]
        );
        System.out.println("characters (win rate, normal / tough):");
        for (int k = 0; k < Folk.NAME.length; k++) System.out.println(
            "  " +
                String.format("%-20s", Folk.NAME[k]) +
                pct(st.folkWins[k], st.folkAttempts[k]) +
                " (" +
                st.folkAttempts[k] +
                ")  /  " +
                pct(st.folkToughWins[k], st.folkTough[k]) +
                " (" +
                st.folkTough[k] +
                ")"
        );
    }
}
