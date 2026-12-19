package com.blocks.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

/**
 * The tower between the floors: each level after the first offers two rooms, and the rest and
 * mystery rooms pay out on the spot. No Android.
 */
public final class TowerMap {

    public static final int FIGHT = 0,
        HARD = 1,
        REST = 2,
        MYSTERY = 3;

    private final Rogue r;
    /** Rooms on each level, left and right. -1 where there's no choice. */
    public final int[][] rooms = new int[Rogue.TARGET.length][2];
    /** The room taken on each level so far, or -1. */
    public final int[] took = new int[Rogue.TARGET.length];
    /** What a rest or mystery room just did, shown until the player moves on. */
    public String note = "";

    TowerMap(Rogue r) {
        this.r = r;
        for (int[] row : rooms) Arrays.fill(row, -1);
        Arrays.fill(took, -1);
        rooms[0][0] = FIGHT;
    }

    /** Lays out the rest of the tower the first time it's needed, so it's decided once. */
    void build() {
        if (rooms[1][0] >= 0) return;
        ArrayList<Integer> extras = new ArrayList<Integer>();
        extras.add(HARD);
        extras.add(REST);
        extras.add(MYSTERY);
        Collections.shuffle(extras, r.rng);
        for (int level = 1; level < rooms.length; level++) {
            int side = r.rng.nextInt(2);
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
    boolean choose(int side) {
        int floor = r.floor;
        if (
            r.phase != Rogue.MAP ||
            note.length() > 0 ||
            side < 0 ||
            side > 1 ||
            rooms[floor][side] < 0
        ) return false;
        int kind = rooms[floor][side];
        took[floor] = kind;
        if (kind == FIGHT || kind == HARD) {
            r.roomKind = kind;
            r.startFloor();
        } else if (kind == REST) rest();
        else mystery();
        return true;
    }

    private void rest() {
        if (r.hearts < Rogue.MAX_HEARTS) {
            r.hearts++;
            note = "You put your feet up. +1 heart.";
        } else if (r.bag().size() < Rogue.BAG_SIZE) {
            r.bag().add(r.rng.nextInt(Rogue.POWER_NAME.length));
            note = "Hearts are full, so someone left you a powerup.";
        } else {
            r.coins += 8;
            note = "Hearts and bag are full. You found 8 coins in the couch.";
        }
    }

    private void mystery() {
        int roll = r.rng.nextInt(3);
        ArrayList<Integer> pool = new ArrayList<Integer>();
        for (int i = 0; i < Charm.REGULAR; i++) if (!r.has(i)) pool.add(i);
        if (roll == 1 && r.bag().size() < Rogue.BAG_SIZE) {
            int id = r.rng.nextInt(Rogue.POWER_NAME.length);
            r.bag().add(id);
            note = "A stranger hands you a " + Rogue.POWER_NAME[id] + ".";
        } else if (roll == 2 && r.charms.size() < Rogue.SLOTS && !pool.isEmpty()) {
            int id = pool.get(r.rng.nextInt(pool.size()));
            r.charms.add(id);
            note = "Grandma presses a charm into your hand: " + Charm.NAME[id] + ".";
        } else {
            r.coins += 12;
            note = "You find 12 coins behind the radiator.";
        }
    }

    /** After a rest or mystery room: on to the next level. */
    void proceed() {
        if (r.phase != Rogue.MAP || note.length() == 0) return;
        note = "";
        r.floor++;
        if (r.boss()) r.startFloor();
    }
}
