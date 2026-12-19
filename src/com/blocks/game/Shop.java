package com.blocks.game;

import java.util.ArrayList;
import java.util.Collections;

/**
 * Between floors: the coins you are paid, the charms and upgrade for sale, and choosing which
 * piece gets an upgrade. No Android.
 */
public final class Shop {

    static final int START_REROLL = 2,
        PAYOUT = 8;

    private final Rogue r;
    /** Charms for sale: ids, in slot order. */
    public final ArrayList<Integer> offers = new ArrayList<Integer>();
    /** What the next reroll costs; it goes up by one each time. */
    public int rerollCost;
    /** What the last floor paid, for the screen to show. */
    public int payout, interest;
    /** The two upgrades on offer, and which one the player has picked so far (-1: none). */
    public final int[] pickOffers = new int[2];
    public int pickChosen = -1;
    /** The upgrade for sale this visit (-1: none, or already bought), and whether a purchase is mid-way. */
    public int shopUpgrade = -1;
    public boolean buying;

    Shop(Rogue r) {
        this.r = r;
    }

    /** A floor was won: pay out, stock the shelves, and say whether an upgrade reward comes first. */
    boolean open() {
        interest = Math.min(5, r.coins / 5);
        payout = (PAYOUT + r.piecesLeft / 3) * (r.roomKind == TowerMap.HARD ? 2 : 1);
        r.coins += payout + interest;
        rerollCost = START_REROLL;
        shopUpgrade = 0;
        stock();
        // the first floor and every tough fight always give one; a normal fight sometimes does
        if (
            r.floor == 0 || r.roomKind == TowerMap.HARD || r.rng.nextFloat() < Upgrade.EXTRA_CHANCE
        ) {
            int first = r.rng.nextInt(Upgrade.ID.length),
                second = (first + 1 + r.rng.nextInt(Upgrade.ID.length - 1)) % Upgrade.ID.length;
            pickOffers[0] = first;
            pickOffers[1] = second;
            pickChosen = -1;
            return true;
        }
        return false;
    }

    /** First step of a reward: which of the two upgrades. */
    boolean pick(int i) {
        if (r.phase != Rogue.PICK || i < 0 || i > 1) return false;
        pickChosen = i;
        return true;
    }

    /** Starts buying the shop's upgrade: on to choosing a shape, and nothing is paid until then. */
    boolean buyUpgrade() {
        if (r.phase != Rogue.SHOP || shopUpgrade < 0 || r.coins < Upgrade.PRICE) return false;
        boolean room = false;
        for (int s = 0; s < 7; s++) room |= canUpgrade(s);
        if (!room) return false;
        buying = true;
        pickOffers[0] = pickOffers[1] = shopUpgrade;
        pickChosen = 0;
        r.phase = Rogue.PICK;
        return true;
    }

    void cancelBuy() {
        if (r.phase != Rogue.PICK || !buying) return;
        buying = false;
        pickChosen = -1;
        r.phase = Rogue.SHOP;
    }

    /** Can this shape take another upgrade? */
    boolean canUpgrade(int shape) {
        int n = 0;
        for (int v : r.g.upgrades[shape]) if (v != 0) n++;
        return n < Upgrade.MAX_PER_SHAPE;
    }

    /** Second step: which shape gets it. The square is chosen at random. */
    boolean upgrade(int shape) {
        if (
            r.phase != Rogue.PICK || pickChosen < 0 || shape < 0 || shape > 6 || !canUpgrade(shape)
        ) return false;
        ArrayList<Integer> free = new ArrayList<Integer>();
        for (int i = 0; i < 4; i++) if (r.g.upgrades[shape][i] == 0) free.add(i);
        r.g.upgrades[shape][free.get(r.rng.nextInt(free.size()))] = pickOffers[pickChosen] + 1;
        if (buying) {
            r.coins -= Upgrade.PRICE;
            shopUpgrade = -1;
            buying = false;
        }
        pickChosen = -1;
        r.phase = Rogue.SHOP;
        return true;
    }

    void stock() {
        offers.clear();
        ArrayList<Integer> pool = new ArrayList<Integer>(),
            landlord = new ArrayList<Integer>();
        for (int i = 0; i < Charm.NAME.length; i++) if (!r.has(i)) (Charm.landlord(i)
            ? landlord
            : pool
        ).add(i);
        Collections.shuffle(pool, r.rng);
        Collections.shuffle(landlord, r.rng);
        // the shop before the Landlord sells two charms made for him, and one ordinary one
        boolean preBoss = r.floor + 1 == Rogue.TARGET.length;
        int boss = preBoss ? Math.min(2, landlord.size()) : 0;
        for (int i = 0; i < boss; i++) offers.add(landlord.get(i));
        for (int i = 0; i < Math.min(3 - boss, pool.size()); i++) offers.add(pool.get(i));
        // one upgrade a visit: rerolling changes which, but can't bring a bought one back
        if (shopUpgrade >= 0) shopUpgrade = r.rng.nextInt(Upgrade.ID.length);
    }

    boolean buy(int slot) {
        if (r.phase != Rogue.SHOP || slot < 0 || slot >= offers.size()) return false;
        int id = offers.get(slot);
        if (r.charms.size() >= Rogue.SLOTS || r.coins < Charm.PRICE[id]) return false;
        r.coins -= Charm.PRICE[id];
        r.charms.add(id);
        offers.remove(slot);
        return true;
    }

    boolean sell(int slot) {
        if (r.phase != Rogue.SHOP || slot < 0 || slot >= r.charms.size()) return false;
        r.coins += Charm.PRICE[r.charms.remove(slot)] / 2;
        return true;
    }

    boolean reroll() {
        if (r.phase != Rogue.SHOP || r.coins < rerollCost) return false;
        r.coins -= rerollCost;
        rerollCost++;
        stock();
        return true;
    }
}
