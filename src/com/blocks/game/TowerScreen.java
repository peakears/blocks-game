package com.blocks.game;

import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.util.Random;

/** Tower mode prototype. Deliberately plain: no art, no cutscenes. */
class TowerScreen {

    final GameView v;
    final Feedback fx;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF(),
        placeBtn = new RectF(),
        menuBtn = new RectF(),
        mainBtn = new RectF(),
        homeBtn = new RectF(),
        quitBtn = new RectF(),
        swapBtn = new RectF(),
        skipBtn = new RectF(),
        undoBtn = new RectF(),
        abandonBtn = new RectF(),
        rerollBtn = new RectF(),
        nextBtn = new RectF(),
        assistBtn = new RectF();
    boolean assist;
    final RectF[] bagSlots = { new RectF(), new RectF(), new RectF() };
    int armedSlot = -1;
    long armedMs;
    final RectF[] shapeBtns = {
        new RectF(),
        new RectF(),
        new RectF(),
        new RectF(),
        new RectF(),
        new RectF(),
        new RectF(),
    };
    final RectF[] roomBtns = { new RectF(), new RectF() };
    final RectF[] offerCards = { new RectF(), new RectF(), new RectF() };
    /** Shop tabs: charms for sale, the upgrade for sale, and your pieces. */
    static final String[] SHOP_TABS = { "Charms", "Upgrade", "Shapes" };
    static final int[] UP_TINT = { 0xb0f43f5e, 0xb038bdf8, 0xb0facc15, 0xb0a78bfa };
    static final String[][] SHOP_ABOUT = {
        {
            "Charms boost your score for the whole run.",
            "You can hold 5. Tap one of yours twice to sell it.",
        },
        {
            "An upgrade sits on one square of a piece",
            "and fires whenever that square is cleared.",
        },
        { "Your 7 pieces. An icon marks a square that", "carries an upgrade (up to 2 per piece)." },
    };
    final RectF[] tabBtns = { new RectF(), new RectF(), new RectF() };
    final RectF upgradeCard = new RectF();
    int shopTab;
    /** The floor whose shop has already paid out, so coming back from buying doesn't pay twice. */
    int paidFloor = -1;
    final RectF[] ownedCards = { new RectF(), new RectF(), new RectF(), new RectF(), new RectF() };
    Rogue run;
    /** The run as it was before the last placement. */
    String undoSnap;
    boolean mother;
    final RectF[] giftCards = { new RectF(), new RectF(), new RectF() };
    boolean paused, intro, gift, abandonArmed;
    float shake, shownScore;
    String speechName = "",
        speechLine = "";
    long speechMs;
    static final long BONUS_MS = 1300;
    long bonusMs;
    final long[] flashMs = new long[Rogue.NAME.length];
    final Random rng = new Random();
    int tip = -1;
    long tipMs;
    final RectF[] charmChips = { new RectF(), new RectF(), new RectF(), new RectF(), new RectF() };
    int sellArmed = -1,
        ptr = -1,
        axis,
        gesturePiece;
    long phaseMs, downTime, violinMs;
    int seenPhase;
    float downX, downY, anchorX, anchorY, u, cell, bx, by, popup, newsT;
    String newsText = "";
    /** Boss health last frame, the draining part of the health bar, and the last hit. */
    int seenHp = -1,
        hitDamage,
        hitTier,
        pulses;
    float chipHp, hitT;
    long pulseMs;
    int newsColor, lastBeep;
    String popText = "";

    TowerScreen(GameView v, Feedback fx) {
        this.v = v;
        this.fx = fx;
        final android.content.SharedPreferences prefs = v.prefs;
        slot = new SaveSlot(
            new SaveSlot.Store() {
                public String get(String key) {
                    return prefs.getString(key, "");
                }

                public void put(String key, String value) {
                    prefs.edit().putString(key, value).apply();
                }
            },
            SAVE,
            Rogue.class
        );
        assist = v.prefs.getBoolean("assist", false);
        restart();
    }

    static final String SAVE = "save_tower";
    long savedAs;
    SaveSlot slot;
    /** How long left to tell the player their saved run couldn't be loaded. */
    long brokenMs;

    void saveNow() {
        boolean over = run.phase == Rogue.WON || run.phase == Rogue.LOST;
        if (over) slot.clear();
        else slot.write(new Save(run, mother, gift, intro));
        v.prefs
            .edit()
            .putInt(SAVE + "_floor", over ? 0 : run.floor + 1)
            .apply();
    }

    /** Changes whenever something worth keeping has happened. */
    long fingerprint() {
        long f = run.phase;
        f = f * 31 + run.floor;
        f = f * 31 + run.coins;
        f = f * 31 + run.swaps * 5 + run.bag().size() + run.g.type * 41;
        f = f * 31 + run.mode * 7 + run.strikes;
        f = f * 31 + (run.cushion ? 1 : 0) + run.hearts * 13 + run.roomKind * 3 + run.note.length();
        for (int k : run.took) f = f * 31 + k;
        f = f * 31 + run.score;
        f = f * 31 + run.piecesLeft * 31 + run.g.pieces * 7 + run.charms.size();
        return f * 31 + (mother ? 1 : 0) + (intro ? 2 : 0) + (gift ? 4 : 0);
    }

    /** Picks up the saved run, paused, if there is one. */
    void resumeSaved() {
        Save s = slot.load();
        if (s == null) {
            if (slot.broken) {
                brokenMs = 7000;
                v.prefs
                    .edit()
                    .putInt(SAVE + "_floor", 0)
                    .apply();
            }
            return;
        }
        run = (Rogue) s.run;
        mother = s.mother;
        gift = s.gift;
        intro = s.intro;
        seenPhase = run.phase;
        savedAs = fingerprint();
        // after seenPhase and savedAs, so a run that ends here is recorded and its save cleared
        run.settle();
        paidFloor = run.phase == Rogue.SHOP || run.buying ? run.floor : -1;
        paused = !mother && run.phase != Rogue.LOST;
        run.brace();
    }

    boolean canUndo() {
        return undoSnap != null && !run.undoUsed && !run.boss() && playing();
    }

    void undo() {
        Save s = Save.decode(undoSnap, Rogue.class);
        undoSnap = null;
        if (s == null) return;
        run = (Rogue) s.run;
        run.undoUsed = true;
        run.g.events = 0;
        shownScore = run.score;
        popup = shake = 0;
        saveNow();
        savedAs = fingerprint();
        fx.sound(Feedback.ROTATE);
    }

    void restart() {
        run = new Rogue(new Rng(new Random().nextLong()));
        run.castSeed = new Random().nextLong() | 1L;
        run.startFloor();
        paidFloor = -1;
        undoSnap = null;
        paused = intro = gift = abandonArmed = false;
        shake = shownScore = 0;
        tip = -1;
        mother = true;
        sellArmed = ptr = -1;
        phaseMs = violinMs = 0;
        seenPhase = Rogue.PLAY;
        popup = 0;
    }

    void pause() {
        saveNow();
        abandonArmed = false;
        if (run.phase == Rogue.PLAY || run.phase == Rogue.SHOP) paused = true;
        run.brace();
        ptr = -1;
    }

    void back() {
        if (run.phase == Rogue.WON || run.phase == Rogue.LOST) v.goHome();
        else if (paused) paused = abandonArmed = false;
        else pause();
    }

    boolean playing() {
        return run.phase == Rogue.PLAY && !paused && !intro && !mother && !gift;
    }

    void layout() {
        float w = v.getWidth(),
            top = v.padTop,
            h = v.getHeight() - v.padTop - v.padBottom;
        u = Math.min(w / 100f, h / 185f);
        float head = 48 * u,
            foot = 22 * u;
        cell = Math.min((h - head - foot) / Game.H, (w * .94f) / Game.W);
        bx = (w - cell * Game.W) / 2;
        by = top + head;
        float bottom = by + cell * Game.H;
        placeBtn.set(w / 2 - 24 * u, bottom + 4 * u, w / 2 + 24 * u, bottom + 19 * u);
        undoBtn.set(3 * u, placeBtn.top, placeBtn.left - 2 * u, placeBtn.bottom);
        swapBtn.set(placeBtn.right + 2 * u, placeBtn.top, w - 3 * u, placeBtn.bottom);
        for (int i = 0; i < 3; i++) {
            float s = Math.min(15 * u, bx - 3 * u),
                l = (bx + cell * Game.W + w - s) / 2,
                y = by + cell * 3 + i * (s + 3 * u);
            bagSlots[i].set(l, y, l + s, y + s);
        }
        menuBtn.set(w - 15 * u, top + 2 * u, w - 3 * u, top + 14 * u);
        skipBtn.set(w / 2 - 33 * u, top + 20 * u, w / 2 + 33 * u, top + 32 * u);
        float cy = top + h * .5f;
        mainBtn.set(w / 2 - 33 * u, cy + 28 * u, w / 2 + 33 * u, cy + 45 * u);
        homeBtn.set(w / 2 - 33 * u, cy + 50 * u, w / 2 + 33 * u, cy + 67 * u);
        quitBtn.set(w / 2 - 33 * u, cy + 48 * u, w / 2 + 33 * u, cy + 62 * u);
        abandonBtn.set(w / 2 - 33 * u, cy + 65 * u, w / 2 + 33 * u, cy + 78 * u);
        assistBtn.set(w / 2 - 33 * u, cy + 80 * u, w / 2 + 33 * u, cy + 92 * u);
        for (int i = 0; i < 5; i++) charmChips[i].set(
            (6 + i * 11.5f) * u,
            top + 37 * u,
            (16 + i * 11.5f) * u,
            top + 47 * u
        );
        for (int i = 0; i < 3; i++) {
            float y = top + (61 + i * 19) * u;
            offerCards[i].set(6 * u, y, w - 6 * u, y + 17.5f * u);
            float tw = (w - 12 * u - 2 * 2.5f * u) / 3;
            tabBtns[i].set(
                6 * u + i * (tw + 2.5f * u),
                top + 39.5f * u,
                6 * u + i * (tw + 2.5f * u) + tw,
                top + 48 * u
            );
        }
        upgradeCard.set(6 * u, top + 61 * u, w - 6 * u, top + 92 * u);
        for (int i = 0; i < 5; i++) {
            float y = top + (124 + i * 8.7f) * u;
            ownedCards[i].set(6 * u, y, w - 6 * u, y + 7.7f * u);
        }
        rerollBtn.set(6 * u, top + h - 16 * u, w * .42f, top + h - 2 * u);
        nextBtn.set(w * .45f, top + h - 16 * u, w - 6 * u, top + h - 2 * u);
    }

    void touch(MotionEvent e) {
        layout();
        int a = e.getActionMasked(),
            idx = e.getActionIndex();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            if (ptr >= 0 && a == MotionEvent.ACTION_POINTER_DOWN) return;
            ptr = e.getPointerId(idx);
            downX = anchorX = e.getX(idx);
            downY = anchorY = e.getY(idx);
            axis = 0;
            downTime = SystemClock.uptimeMillis();
            gesturePiece = run.g.pieces;
        } else if (a == MotionEvent.ACTION_MOVE && ptr >= 0) {
            int i = e.findPointerIndex(ptr);
            if (i >= 0 && playing()) drag(e.getX(i), e.getY(i));
        } else if (a == MotionEvent.ACTION_CANCEL) {
            ptr = -1;
        } else if (
            (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) &&
            ptr >= 0 &&
            e.getPointerId(idx) == ptr
        ) {
            ptr = -1;
            release(e.getX(idx), e.getY(idx));
        }
    }

    boolean hit(RectF b, float x, float y) {
        return b.contains(downX, downY) && b.contains(x, y);
    }

    void release(float x, float y) {
        if (paused) {
            if (hit(mainBtn, x, y)) paused = abandonArmed = false;
            else if (hit(quitBtn, x, y)) {
                saveNow();
                v.goHome();
            } else if (hit(abandonBtn, x, y)) {
                if (abandonArmed) {
                    slot.clear();
                    v.prefs
                        .edit()
                        .putInt(SAVE + "_floor", 0)
                        .apply();
                    v.goHome();
                } else abandonArmed = true;
            } else if (hit(assistBtn, x, y)) {
                assist = !assist;
                v.prefs.edit().putBoolean("assist", assist).apply();
            } else if (v.dev && !run.boss() && hit(skipBtn, x, y)) {
                // dev shortcut for testing the fight
                run.floor = Rogue.TARGET.length;
                run.skipped = true;
                int[] kit = { Rogue.PURIST, Rogue.DOUBLE_DIP, Rogue.VIOLIN };
                for (int id : kit) if (!run.has(id) && run.charms.size() < 3) run.charms.add(id);
                run.startFloor();
                run.bag().clear();
                for (int id = 0; id < 3; id++) run.bag().add(id);
                undoSnap = null;
                paused = abandonArmed = gift = false;
                intro = true;
                phaseMs = 0;
            }
            return;
        }
        if (run.phase == Rogue.WON || run.phase == Rogue.LOST) {
            if (phaseMs < 900) return;
            if (hit(mainBtn, x, y)) restart();
            else if (hit(homeBtn, x, y)) v.goHome();
            return;
        }
        if (hit(menuBtn, x, y)) {
            pause();
            return;
        }
        if (mother) {
            if (phaseMs > 500) for (int i = 0; i < 3; i++) if (hit(giftCards[i], x, y)) {
                run.bless(i);
                mother = false;
                gift = true;
                phaseMs = 0;
                fx.sound(Feedback.CLEAR);
            }
            return;
        }
        if (gift) {
            if (phaseMs > 500 && hit(mainBtn, x, y)) {
                gift = false;
                intro = run.folk() >= 0;
                phaseMs = 0;
            }
            return;
        }
        if (intro) {
            if (phaseMs > 700 && hit(mainBtn, x, y)) {
                intro = false;
                bonusMs = run.cushion ? BONUS_MS : 0;
                if (run.cushion) fx.vibrate(40);
            }
            return;
        }
        if (run.phase == Rogue.MAP) {
            if (phaseMs > 400) mapTap(x, y);
            return;
        }
        if (run.phase == Rogue.PICK) {
            if (phaseMs > 1500) pickTap(x, y);
            return;
        }
        if (run.phase == Rogue.RETRY) {
            if (phaseMs > 900 && hit(mainBtn, x, y)) {
                run.retry();
                phaseMs = 0;
                fx.sound(Feedback.CLEAR);
            }
            return;
        }
        if (run.phase == Rogue.SHOP) {
            if (phaseMs > 1500) shopTap(x, y);
            return;
        }
        for (int i = 0; i < run.charms.size(); i++) if (hit(charmChips[i], x, y)) {
            tip = tip == i ? -1 : i;
            tipMs = 4000;
            return;
        }
        Game g = run.g;
        if (run.boss() && run.mode == Rogue.NOTICE) return;
        if (swapBtn.contains(downX, downY)) {
            if (swapBtn.contains(x, y) && playing() && run.swap()) fx.sound(Feedback.ROTATE);
            return;
        }
        int slot = slotAt(downX, downY);
        if (slot >= 0) {
            if (slot == slotAt(x, y) && playing()) {
                // first tap says what it is, second tap uses it
                if (armedSlot != slot) {
                    armedSlot = slot;
                    armedMs = 3000;
                } else {
                    boolean bomb = run.bag().get(slot) == Rogue.BOMB;
                    if (run.usePower(slot)) {
                        fx.sound(bomb ? Feedback.TETRIS : Feedback.CLEAR);
                        fx.vibrate(bomb ? 120 : 50);
                        if (bomb) shake = 1;
                        undoSnap = null;
                        saveNow();
                    }
                    armedSlot = -1;
                }
            }
            return;
        }
        armedSlot = -1;
        if (!run.boss() && undoBtn.contains(downX, downY)) {
            if (undoBtn.contains(x, y) && canUndo()) undo();
            return;
        }
        if (!run.live() && placeBtn.contains(downX, downY)) {
            if (placeBtn.contains(x, y)) {
                undoSnap =
                    run.undoUsed || run.boss() ? null : new Save(run, false, false, false).encode();
                run.drop();
                if (run.phase != Rogue.PLAY) undoSnap = null;
            }
            return;
        }
        long t = SystemClock.uptimeMillis() - downTime;
        boolean flick =
            run.live() && t < 250 && y - downY > 1.5f * cell && y - downY > 2 * Math.abs(x - downX);
        if (!flick) drag(x, y);
        if (g.pieces != gesturePiece) return;
        if (flick) run.drop();
        else if (axis == 0 && t < 400) g.rotate();
    }

    int slotAt(float x, float y) {
        for (int i = 0; i < run.bag().size() && i < 3; i++) if (
            bagSlots[i].contains(x, y)
        ) return i;
        return -1;
    }

    void pickTap(float x, float y) {
        if (run.pickChosen < 0) {
            for (int i = 0; i < 2; i++) if (hit(offerCards[i], x, y) && run.pick(i)) {
                fx.sound(Feedback.ROTATE);
                return;
            }
            return;
        }
        if (hit(rerollBtn, x, y)) {
            if (run.buying) run.cancelBuy();
            else run.pickChosen = -1;
            return;
        }
        for (int s = 0; s < 7; s++) if (hit(shapeBtns[s], x, y) && run.upgrade(s)) {
            fx.sound(Feedback.CLEAR);
            fx.vibrate(40);
            return;
        }
    }

    void mapTap(float x, float y) {
        if (run.note.length() > 0) {
            if (hit(nextBtn, x, y)) {
                run.proceed();
                intro = run.boss() || run.folk() >= 0;
                phaseMs = 0;
                fx.sound(Feedback.CLEAR);
            }
            return;
        }
        for (int side = 0; side < 2; side++) if (hit(roomBtns[side], x, y) && run.choose(side)) {
            phaseMs = 0;
            fx.sound(Feedback.ROTATE);
            fx.vibrate(30);
            return;
        }
    }

    void shopTap(float x, float y) {
        for (int i = 0; i < 3; i++) if (hit(tabBtns[i], x, y)) {
            if (shopTab != i) fx.sound(Feedback.ROTATE);
            shopTab = i;
            sellArmed = -1;
            return;
        }
        if (shopTab == 1 && hit(upgradeCard, x, y)) {
            if (run.buyUpgrade()) fx.sound(Feedback.ROTATE);
            sellArmed = -1;
            return;
        }
        if (shopTab == 0) for (int i = 0; i < run.offers.size(); i++) if (
            hit(offerCards[i], x, y)
        ) {
            if (run.buy(i)) {
                fx.sound(Feedback.CLEAR);
                fx.vibrate(40);
            }
            sellArmed = -1;
            return;
        }
        if (shopTab == 0) for (int i = 0; i < run.charms.size(); i++) if (
            hit(ownedCards[i], x, y)
        ) {
            if (sellArmed == i) {
                run.sell(i);
                sellArmed = -1;
                fx.sound(Feedback.DROP);
            } else sellArmed = i;
            return;
        }
        sellArmed = -1;
        if (hit(rerollBtn, x, y)) {
            if (run.reroll()) fx.sound(Feedback.ROTATE);
        } else if (hit(nextBtn, x, y)) {
            run.next();
            phaseMs = 0;
            intro = run.boss() || run.folk() >= 0;
        }
    }

    /** With no gravity the piece follows your finger both ways, so it can tuck under overhangs. */
    void freeDrag(float x, float y) {
        Game g = run.g;
        if (axis == 0) {
            if (Math.max(Math.abs(x - downX), Math.abs(y - downY)) < cell * .4f) return;
            axis = 1;
        }
        float step = cell * .9f;
        while (true) {
            float dx = x - anchorX,
                dy = y - anchorY;
            if (Math.abs(dx) >= step && Math.abs(dx) >= Math.abs(dy)) {
                int d = dx > 0 ? 1 : -1;
                g.move(d);
                anchorX += d * step;
                anchorY = y;
            } else if (Math.abs(dy) >= cell * 1.1f && Math.abs(dy) > Math.abs(dx)) {
                if (dy > 0) g.softDrop();
                else g.lift();
                anchorY += dy > 0 ? cell : -cell;
                anchorX = x;
            } else return;
        }
    }

    void drag(float x, float y) {
        Game g = run.g;
        if (
            g.pieces != gesturePiece ||
            swapBtn.contains(downX, downY) ||
            slotAt(downX, downY) >= 0 ||
            (run.boss() && run.mode == Rogue.NOTICE) ||
            (!run.live() && placeBtn.contains(downX, downY)) ||
            (!run.boss() && undoBtn.contains(downX, downY))
        ) return;
        if (!run.live()) {
            freeDrag(x, y);
            return;
        }
        if (axis == 0) {
            float dx = Math.abs(x - downX),
                dy = Math.abs(y - downY);
            if (Math.max(dx, dy) < cell * .4f) return;
            axis = dx > dy ? 1 : 2;
        }
        if (axis == 1) {
            float step = cell * .9f;
            while (Math.abs(x - anchorX) >= step) {
                int d = x > anchorX ? 1 : -1;
                g.move(d);
                anchorX += d * step;
            }
        } else if (run.live()) {
            if (SystemClock.uptimeMillis() - downTime < 250) return;
            if (y < anchorY) anchorY = y;
            while (y - anchorY >= cell) {
                g.softDrop();
                anchorY += cell;
            }
        }
    }

    void update(long ms) {
        brokenMs = Math.max(0, brokenMs - ms);
        phaseMs += ms;
        if (fingerprint() != savedAs) {
            savedAs = fingerprint();
            saveNow();
        }
        if (armedSlot >= 0 && (armedMs -= ms) <= 0) armedSlot = -1;
        if (!paused && bonusMs > 0) bonusMs = Math.max(0, bonusMs - ms);
        if (!paused && speechMs > 0) speechMs = Math.max(0, speechMs - ms);
        if (!paused) for (int i = 0; i < flashMs.length; i++) flashMs[i] = Math.max(
            0,
            flashMs[i] - ms
        );
        if ((tip >= 0 && (tipMs -= ms) <= 0) || run.phase != Rogue.PLAY) tip = -1;
        if (playing()) run.tick(ms);
        if (run.news != 0) {
            if ((run.news & Rogue.SURVIVED) != 0) announce("YOU SURVIVED", 0xff4ade80);
            else if ((run.news & Rogue.STRIKE) != 0) {
                announce(
                    run.strikes >= run.maxStrikes() ? "" : "STRIKE " + run.strikes,
                    0xfff87171
                );
                shake = 1;
                fx.vibrate(200);
            } else if ((run.news & Rogue.BROOM) != 0) {
                announce("SWEEP EARNED", 0xff4ade80);
                fx.vibrate(40);
            } else if ((run.news & Rogue.NIBBLED) != 0) {
                announce("THE RAT TOOK A COIN", 0xfffacc15);
            } else if ((run.news & Rogue.BUTTONED) != 0) {
                announce("A SQUARE BECAME A BUTTON", 0xff94a3b8);
            } else announce("RENT BLOCKED", 0xfffacc15);
            run.news = 0;
        }
        if (playing() && run.boss() && run.mode == Rogue.NOTICE) {
            int n = (int) ((run.noticeMs + Rogue.COUNT_MS - 1) / Rogue.COUNT_MS);
            if (n != lastBeep && n <= 3 && n > 0) fx.sound(Feedback.BEEP);
            lastBeep = n;
        } else lastBeep = 0;
        if (!paused && run.has(Rogue.VIOLIN)) violinMs += ms;
        int ev = run.g.events;
        run.g.events = 0;
        watchBoss(ms);
        if ((ev & Game.ROTATE) != 0) fx.sound(Feedback.ROTATE);
        if ((ev & Game.CLEAR) != 0) {
            boolean big = run.g.clearedCount == 4;
            if (big) fx.sound(Feedback.TETRIS);
            else fx.sound(Feedback.CLEAR, Juice.pitch(run.g.combo));
            shake = Juice.shake(run.g.clearedCount, run.g.combo);
            for (int i = 0; i < flashMs.length; i++) if ((run.lastFired & (1 << i)) != 0) flashMs[
                i
            ] = 900;
            fx.vibrate(big ? 120 : 50);
            popText =
                run.lastPoints + " \u00d7 " + run.lastMult + " = " + run.lastPoints * run.lastMult;
            popup = 1;
        } else if ((ev & (Game.DROP | Game.LOCK)) != 0) {
            fx.sound(Feedback.DROP);
            fx.vibrate(20);
        }
        if (run.phase != seenPhase) {
            int from = seenPhase;
            seenPhase = run.phase;
            if (run.phase == Rogue.SHOP && from == Rogue.PLAY) shopTab = 0;
            if (
                from == Rogue.PLAY &&
                (run.phase == Rogue.SHOP || run.phase == Rogue.PICK) &&
                run.folk() >= 0
            ) {
                speechName = Folk.NAME[run.folk()];
                speechLine = Folk.DEFEAT[run.folk()];
                speechMs = 3400;
            }
            if (
                (run.phase == Rogue.WON || run.phase == Rogue.LOST) &&
                !run.skipped &&
                run.rank() > v.prefs.getInt("best_run_rank", 0)
            ) v.prefs
                .edit()
                .putInt("best_run_rank", run.rank())
                .putString("best_run", run.describe())
                .apply();
            if (run.phase == Rogue.WON || run.phase == Rogue.LOST) v.prefs
                .edit()
                .putInt("runs", v.prefs.getInt("runs", 0) + 1)
                .putString(
                    "last_run",
                    run.phase == Rogue.WON
                        ? "won"
                        : run.boss()
                          ? "landlord"
                          : run.floor == 0
                            ? "floor1"
                            : "lost"
                )
                .apply();
            if (run.phase == Rogue.SHOP && paidFloor != run.floor) {
                paidFloor = run.floor;
                v.earn(Gold.PER_FLOOR);
                if (run.piecesLeft == 0) v.bumpStat(Achievements.LAST_PIECE_WINS);
            }
            if (run.phase == Rogue.WON) {
                v.earnNotes(Notes.LANDLORD);
                v.earn(Gold.LANDLORD);
                v.bumpStat(Achievements.LANDLORDS);
            }
            if (run.phase == Rogue.LOST && run.floor == 0) v.bumpStat(
                Achievements.FLOOR_ONE_DEATHS
            );

            // the shop that follows an upgrade pick shouldn't wait on the board again
            phaseMs =
                from == Rogue.PICK || (from == Rogue.SHOP && run.phase == Rogue.PICK) ? 2000 : 0;
            ptr = -1;
            if (run.phase == Rogue.LOST || run.phase == Rogue.RETRY) fx.sound(Feedback.OVER);
            if (run.phase == Rogue.WON) fx.sound(Feedback.FANFARE);
            int reached =
                run.floor +
                (run.phase == Rogue.SHOP || run.phase == Rogue.WON || run.phase == Rogue.PICK
                    ? 2
                    : 1);
            v.towerReached(Math.min(4, reached));
        }
        boolean sounding =
            playing() ||
            run.phase == Rogue.SHOP ||
            run.phase == Rogue.PICK ||
            run.phase == Rogue.MAP ||
            (paused && run.phase == Rogue.PLAY && !intro && !mother && !gift);
        fx.muffle(paused);
        float speed = 1;
        int track = Feedback.KOROBEINIKI;
        if (run.boss()) {
            track = Feedback.GRIEG;
            speed = 1 + .3f * (1 - run.hp / (float) run.maxHp());
            if (run.live()) speed = 1.6f;
            // silence while the notice is read
            if (run.mode == Rogue.NOTICE && !paused) sounding = false;
        }
        if (run.has(Rogue.VIOLIN)) speed = Math.min(2f, speed + violinMs / 600000f);
        // nothing plays once he's beaten
        fx.music(track, sounding && run.phase != Rogue.WON, speed);
    }

    static final String[] PRAISE = { "", "GOOD", "GREAT!", "INCREDIBLE!!" };
    static final int[] PRAISE_COLOR = { 0xffffffff, 0xff4ade80, 0xfffacc15, 0xfff472b6 };

    /** Notices damage to the boss and makes it felt: one buzz for good, two for great, three. */
    void watchBoss(long ms) {
        if (!run.boss() || seenHp < 0 || run.hp > seenHp) {
            seenHp = run.boss() ? run.hp : -1;
            chipHp = run.hp;
            hitT = 0;
            pulses = 0;
            return;
        }
        if (run.hp < seenHp) {
            hitDamage = seenHp - run.hp;
            hitTier = Juice.tier(hitDamage, run.maxHp());
            hitT = 1;
            pulses = hitTier;
            pulseMs = 0;
            shake = Math.max(shake, .45f * hitTier);
            seenHp = run.hp;
        }
        if (paused) return;
        if (pulses > 0 && (pulseMs -= ms) <= 0) {
            fx.vibrate(hitTier == Juice.INCREDIBLE ? 90 : 45);
            pulses--;
            pulseMs = 170;
        }
        // the white part of the bar hangs for a beat, then drains
        if (hitT < .65f) chipHp += (run.hp - chipHp) * (1 - (float) Math.exp((-6 * ms) / 1000f));
    }

    void drawHit(Canvas c, float dt) {
        if (hitT <= 0 || !run.boss()) return;
        float w = v.getWidth(),
            age = 1 - hitT;
        if (hitTier == Juice.INCREDIBLE && age < .25f) {
            p.setColor(((int) (110 * (1 - age * 4)) << 24) | 0xf472b6);
            r.set(0, 0, w, v.getHeight());
            c.drawRect(r, p);
        }
        int al = (int) (255 * Math.min(1, hitT * 3)) << 24,
            color = al | (PRAISE_COLOR[hitTier] & 0xffffff);
        float pop = 1 + .35f * Math.max(0, 1 - age * 6),
            y = by + cell * (7.5f - 2.5f * age);
        text(c, "-" + hitDamage, w / 2, y, (10 + 2.5f * hitTier) * u * pop, color);
        if (hitTier > 0) text(
            c,
            PRAISE[hitTier],
            w / 2,
            y + 11 * u,
            (5.5f + hitTier) * u * pop,
            color
        );
        if (!paused) hitT = Math.max(0, hitT - dt * .6f);
    }

    void drawTools(Canvas c) {
        p.setColor(0xff151c2e);
        c.drawRoundRect(swapBtn, 5 * u, 5 * u, p);
        int col = run.swaps > 0 ? 0xffe2e8f0 : 0xff475569;
        text(c, "Swap", swapBtn.centerX(), swapBtn.centerY() + .2f * u, 4.6f * u, col);
        for (int i = 0; i < Rogue.MAX_SWAPS; i++) {
            p.setColor(i < run.swaps ? 0xff818cf8 : 0xff334155);
            c.drawCircle(
                swapBtn.centerX() + (i - 1) * 4 * u,
                swapBtn.centerY() + 4.6f * u,
                1.2f * u,
                p
            );
        }
        int n = run.bag().size();
        if (n == 0 && !run.boss()) return;
        for (int i = 0; i < 3; i++) {
            RectF b = bagSlots[i];
            p.setColor(i == armedSlot ? 0xff4338ca : 0xff151c2e);
            c.drawRoundRect(b, 3.5f * u, 3.5f * u, p);
            if (i < n) text(
                c,
                Rogue.POWER_ICON[run.bag().get(i)],
                b.centerX(),
                b.centerY() + b.height() * .2f,
                b.height() * .55f,
                0xffffffff
            );
        }
        if (run.boss()) {
            // the janitor's brooms: junk lines cleared towards the next Sweep
            for (int i = 0; i < Rogue.JUNK_PER_SWEEP; i++) {
                p.setColor(i < run.broom ? 0xff4ade80 : 0xff263044);
                c.drawCircle(
                    bagSlots[1].centerX() + (i - 1) * 3.4f * u,
                    bagSlots[2].bottom + 2.6f * u,
                    1.1f * u,
                    p
                );
            }
        }
        if (armedSlot >= 0 && armedSlot < n) {
            float y = bagSlots[2].bottom + 9 * u;
            text(
                c,
                Rogue.POWER_NAME[run.bag().get(armedSlot)],
                bagSlots[0].centerX(),
                y,
                3.3f * u,
                0xffffffff
            );
            text(c, "tap again", bagSlots[0].centerX(), y + 4.5f * u, 2.9f * u, 0xff94a3b8);
        }
    }

    void announce(String s, int color) {
        newsText = s;
        newsColor = color;
        newsT = s.length() > 0 ? 1 : 0;
    }

    void text(Canvas c, String s, float x, float y, float size, int color) {
        v.text(c, s, x, y, size, color);
    }

    void button(Canvas c, RectF b, String label, int fill, int color) {
        p.setColor(fill);
        c.drawRoundRect(b, 5 * u, 5 * u, p);
        text(c, label, b.centerX(), b.centerY() + 2.1f * u, 5.6f * u, color);
    }

    void bar(Canvas c, float l, float t, float right, float h, float frac, int color) {
        p.setColor(0xff1e293b);
        r.set(l, t, right, t + h);
        c.drawRoundRect(r, h / 2, h / 2, p);
        if (frac <= 0) return;
        p.setColor(color);
        r.set(l, t, l + (right - l) * Math.min(1, frac), t + h);
        c.drawRoundRect(r, h / 2, h / 2, p);
    }

    void block(Canvas c, float x, float y, float size, int color) {
        float s = size * .06f;
        p.setColor(color);
        r.set(x + s, y + s, x + size - s, y + size - s);
        c.drawRoundRect(r, size * .18f, size * .18f, p);
    }

    void draw(Canvas c, float dt) {
        layout();
        float w = v.getWidth();
        c.drawColor(run.boss() ? 0xff160b12 : 0xff0b0f19);
        if (!paused) shownScore = Juice.count(shownScore, run.score, dt);
        // hold on the board for a moment so the winning clear can land
        if (run.phase == Rogue.SHOP && phaseMs > 1300) drawShop(c);
        else if (run.phase == Rogue.PICK && phaseMs > 1300) drawPick(c);
        else if (run.phase == Rogue.MAP) drawMap(c);
        else {
            c.save();
            if (shake > .01f && !paused) c.translate(
                (rng.nextFloat() - .5f) * shake * cell * .6f,
                (rng.nextFloat() - .5f) * shake * cell * .6f
            );
            drawBoard(c, dt);
            c.restore();
            if (!paused) shake *= (float) Math.exp(-7 * dt);
        }
        if (run.phase != Rogue.WON && run.phase != Rogue.LOST) {
            p.setColor(0xff1e293b);
            c.drawRoundRect(menuBtn, 3 * u, 3 * u, p);
            text(c, "II", menuBtn.centerX(), menuBtn.centerY() + 2 * u, 5.4f * u, 0xffe2e8f0);
        }
        if (mother && !paused) drawMother(c);
        if (gift && !paused) drawGift(c);
        if (brokenMs > 0) drawBroken(c);
        if (intro && !paused && !run.boss()) drawFolkIntro(c, w);
        else if (intro && !paused) {
            dim(c, 0xe60b0f19);
            float y = mainBtn.top;
            text(c, "FLOOR 4", w / 2, y - 66 * u, 5 * u, 0xff94a3b8);
            text(c, "THE LANDLORD", w / 2, y - 52 * u, 10 * u, 0xfff87171);
            text(c, "\"Sorry to bother you. Is he in?\"", w / 2, y - 35 * u, 4.8f * u, 0xffe2e8f0);
            text(c, "Clear 2 lines before rent is due", w / 2, y - 19 * u, 4 * u, 0xff94a3b8);
            text(c, "or you get junk rows and a strike.", w / 2, y - 13 * u, 4 * u, 0xff94a3b8);
            if (run.cushion) text(
                c,
                "\u2665 Your spare heart gives you a 4th strike.",
                w / 2,
                y - 26 * u,
                3.8f * u,
                0xfff43f5e
            );
            text(
                c,
                (run.cushion ? "Four" : "Three") + " strikes and time unfreezes.",
                w / 2,
                y - 7 * u,
                4 * u,
                0xfff87171
            );
            button(c, mainBtn, "Fight", 0xff991b1b, 0xffffffff);
        }
        if (speechMs > 0 && !paused) drawSpeech(c, w);
        if (run.phase == Rogue.RETRY && !paused) drawRetry(c);
        if (run.phase == Rogue.WON || run.phase == Rogue.LOST) drawEnd(c);
        if (
            run.boss() && run.mode == Rogue.NOTICE && run.phase == Rogue.PLAY && !paused && !intro
        ) {
            r.set(0, by + cell * 5, w, by + cell * 14);
            p.setColor(0xe6450a0a);
            c.drawRect(r, p);
            text(c, "EVICTION", w / 2, by + cell * 7.3f, 13 * u, 0xfff87171);
            text(c, "NOTICE", w / 2, by + cell * 9.3f, 13 * u, 0xfff87171);
            long n = (run.noticeMs + Rogue.COUNT_MS - 1) / Rogue.COUNT_MS;
            if (n <= 3) text(c, String.valueOf(n), w / 2, by + cell * 12, 16 * u, 0xffffffff);
            text(
                c,
                "survive " + (run.frenzyMs + 999) / 1000 + " seconds",
                w / 2,
                by + cell * 13.4f,
                4.4f * u,
                0xffe2e8f0
            );
        }
        if (paused) {
            dim(c, 0xe60b0f19);
            if (v.dev && !run.boss() && run.phase == Rogue.PLAY) button(
                c,
                skipBtn,
                "Dev: skip to Landlord",
                0xff151c2e,
                0xff94a3b8
            );
            text(c, "PAUSED", w / 2, mainBtn.top - 35 * u, 13 * u, 0xffffffff);
            text(c, "Your run is saved", w / 2, mainBtn.top - 17 * u, 4.4f * u, 0xff94a3b8);
            button(c, mainBtn, "Resume", 0xff4338ca, 0xffffffff);
            button(c, quitBtn, "Save and quit", 0xff1e293b, 0xffe2e8f0);
            button(
                c,
                abandonBtn,
                abandonArmed ? "Tap again to quit" : "Abandon run",
                abandonArmed ? 0xff7f1d1d : 0xff1e293b,
                abandonArmed ? 0xffffffff : 0xfff87171
            );
            button(
                c,
                assistBtn,
                assist ? "Assist: on" : "Assist: off",
                0xff151c2e,
                assist ? 0xff4ade80 : 0xff94a3b8
            );
        }
    }

    void drawBroken(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        p.setColor(0xf07f1d1d);
        r.set(6 * u, t + 2 * u, w - 6 * u, t + 17 * u);
        c.drawRoundRect(r, 4 * u, 4 * u, p);
        text(c, "Sorry, we couldn't load your saved run.", w / 2, t + 9 * u, 3.8f * u, 0xffffffff);
        text(c, "This one's a fresh climb.", w / 2, t + 14 * u, 3.3f * u, 0xfffca5a5);
    }

    void dim(Canvas c, int color) {
        p.setColor(color);
        r.set(0, 0, v.getWidth(), v.getHeight());
        c.drawRect(r, p);
    }

    void drawBoard(Canvas c, float dt) {
        float w = v.getWidth(),
            t = v.padTop;
        Game g = run.g;
        if (run.boss()) {
            text(
                c,
                run.angry ? "THE LANDLORD (ANGRY)" : "THE LANDLORD",
                w * .44f,
                t + 8 * u,
                5 * u,
                0xfff87171
            );
            bar(c, 6 * u, t + 16 * u, w * .76f, 5 * u, run.hp / (float) run.maxHp(), 0xffef4444);
            if (chipHp > run.hp + 1) {
                float full = w * .76f - 6 * u;
                p.setColor(0xfffde68a);
                r.set(
                    6 * u + (full * run.hp) / run.maxHp(),
                    t + 16 * u,
                    6 * u + (full * chipHp) / run.maxHp(),
                    t + 21 * u
                );
                c.drawRect(r, p);
            }
            text(c, run.hp + " HP", w * .41f, t + 20 * u, 3.6f * u, 0xffffffff);
            if (run.mode != Rogue.TURNS) {
                bar(
                    c,
                    6 * u,
                    t + 25 * u,
                    w * .76f,
                    3 * u,
                    run.frenzyMs / (float) Rogue.FRENZY_MS,
                    0xffef4444
                );
                text(
                    c,
                    "SURVIVE  " + (run.frenzyMs + 999) / 1000 + "s",
                    w * .41f,
                    t + 34 * u,
                    4.2f * u,
                    0xfff87171
                );
            } else if (run.stun > 0) {
                text(c, "He's catching his breath", w * .41f, t + 28 * u, 3.8f * u, 0xff4ade80);
                text(
                    c,
                    run.stun + (run.stun == 1 ? " free piece" : " free pieces"),
                    w * .41f,
                    t + 34 * u,
                    3.5f * u,
                    0xff94a3b8
                );
            } else {
                text(
                    c,
                    "Rent in " +
                        run.rentIn +
                        (run.rentIn == 1 ? " piece: +" : " pieces: +") +
                        run.rentRows() +
                        " junk rows",
                    w * .41f,
                    t + 28 * u,
                    3.6f * u,
                    run.rentIn == 1 ? 0xfff87171 : 0xfffacc15
                );
                int left = Rogue.RENT_LINES - run.rentPaid;
                text(
                    c,
                    "Clear " + left + (left == 1 ? " line" : " lines") + " to block",
                    w * .41f,
                    t + 34 * u,
                    3.5f * u,
                    0xffe2e8f0
                );
            }
            // strikes, on the right of the charm row; a spare heart adds a fourth
            int slots = run.maxStrikes();
            for (int i = 0; i < slots; i++) {
                boolean bonus = i == Rogue.STRIKES;
                float x = w - (25.5f - i * 6.5f) * u,
                    size = 5.4f * u;
                int color = i < run.strikes ? 0xffef4444 : bonus ? 0xfff43f5e : 0xff3f2a33;
                if (bonus && bonusMs > 0) {
                    // the heart's strike drops in: grows past full size, settles, with a ring
                    float k = 1 - bonusMs / (float) BONUS_MS,
                        s = k < .45f ? (k / .45f) * 1.7f : 1.7f - ((k - .45f) / .55f) * .7f;
                    size *= s;
                    int a = (int) (200 * (1 - k));
                    p.setColor((a << 24) | 0xf43f5e);
                    c.drawCircle(x, t + 43.2f * u, 3 * u + 9 * u * k, p);
                }
                text(c, bonus && i >= run.strikes ? "\u2665" : "✕", x, t + 45 * u, size, color);
            }
        } else {
            text(
                c,
                "FLOOR " + (run.floor + 1) + " OF 4",
                w * .41f,
                t + 8 * u,
                4.4f * u,
                0xff94a3b8
            );
            text(
                c,
                (int) shownScore + " / " + run.target(),
                w * .41f,
                t + 20 * u,
                9 * u,
                0xffffffff
            );
            bar(c, 6 * u, t + 24 * u, w * .76f, 3 * u, shownScore / run.target(), 0xff4ade80);
            text(
                c,
                run.piecesLeft + (run.piecesLeft == 1 ? " piece left" : " pieces left"),
                w * .41f,
                t + 34 * u,
                3.8f * u,
                run.piecesLeft <= 5 ? 0xfff87171 : 0xff94a3b8
            );
        }
        if (!run.boss() && run.phase != Rogue.WON) drawHearts(c, w, t);
        if (run.folk() >= 0 && run.phase == Rogue.PLAY) text(
            c,
            Folk.NAME[run.folk()] + " \u00b7 " + Folk.SHORT[run.folk()],
            w * .41f,
            t + 39 * u,
            3.1f * u,
            0xff7c8aa5
        );
        int shown = run.boss() ? 1 : 3;
        float ns = 2.7f * u;
        text(c, "NEXT", w - 11 * u, t + 19.5f * u, 3.2f * u, 0xff94a3b8);
        for (int i = 0; i < shown; i++) {
            if (run.fog()) {
                text(c, "?", w - 11 * u, t + (25 + i * 9f) * u, 5.5f * u, 0xff475569);
                continue;
            }
            int type = i == 0 ? g.next : g.ahead.get(i - 1);
            if (i == 0 && run.liar()) type = (g.next + 1 + (g.pieces % 6)) % 7;
            float ox = w - 11 * u - (type < 2 ? 2 : 1.5f) * ns,
                oy = t + (21 + i * 9f) * u - (type == 0 ? ns : 0);
            {
                int[][] sq = Game.cells(type, 0);
                for (int k = 0; k < 4; k++) {
                    block(c, ox + sq[k][0] * ns, oy + sq[k][1] * ns, ns, GameView.COL[type]);
                    if (g.upgrades[type][k] != 0) text(
                        c,
                        Rogue.UP_ICON[g.upgrades[type][k] - 1],
                        ox + (sq[k][0] + .5f) * ns,
                        oy + (sq[k][1] + .85f) * ns,
                        ns * .8f,
                        0xffffffff
                    );
                }
            }
        }
        p.setColor(0xa0111827);
        r.set(bx, by, bx + cell * Game.W, by + cell * Game.H);
        c.drawRect(r, p);
        p.setColor(0x30475569);
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) c.drawCircle(
            bx + (x + .5f) * cell,
            by + (y + .5f) * cell,
            cell * .06f,
            p
        );
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) {
            int val = g.board[y][x];
            if (val != 0) block(
                c,
                bx + x * cell,
                by + y * cell,
                cell,
                val == Rogue.GARBAGE ? 0xff64748b : GameView.COL[val - 1]
            );
        }
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) {
            int up = g.sock[y][x];
            if (up > 0 && g.board[y][x] != 0) text(
                c,
                Rogue.UP_ICON[up - 1],
                bx + (x + .5f) * cell,
                by + (y + .78f) * cell,
                cell * .62f,
                0xffffffff
            );
        }
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) {
            int pw = g.power[y][x];
            if (pw > 0 && g.board[y][x] != 0) text(
                c,
                Rogue.POWER_ICON[pw - 1],
                bx + (x + .5f) * cell,
                by + (y + .78f) * cell,
                cell * .72f,
                0xffffffff
            );
        }
        if (run.phase == Rogue.PLAY && !g.over) {
            int gy = g.ghostY(),
                col = GameView.COL[g.type];
            // puzzle floors get a strong ghost: it is exactly what Place will do
            int alpha = run.live() ? 0x38000000 : 0x70000000;
            for (int[] q : Game.cells(g.type, g.rot)) {
                if (!run.hideLanding()) block(
                    c,
                    bx + (g.px + q[0]) * cell,
                    by + (gy + q[1]) * cell,
                    cell,
                    (col & 0xffffff) | alpha
                );
                block(c, bx + (g.px + q[0]) * cell, by + (g.py + q[1]) * cell, cell, col);
            }
        }
        int[][] pieceSquares = Game.cells(g.type, g.rot);
        if (run.phase == Rogue.PLAY && !g.over && !run.hideLanding()) {
            // where the upgrades will land, and how far a bomb will reach
            int gy = g.ghostY();
            for (int i = 0; i < 4; i++) {
                int up = g.upgrades[g.type][i];
                if (up == 0) continue;
                int gx = g.px + pieceSquares[i][0],
                    gyy = gy + pieceSquares[i][1];
                if (up == Game.UP_BOMB) {
                    p.setColor(0x38f43f5e);
                    r.set(
                        bx + Math.max(0, gx - 1) * cell,
                        by + Math.max(0, gyy - 1) * cell,
                        bx + Math.min(Game.W, gx + 2) * cell,
                        by + Math.min(Game.H, gyy + 2) * cell
                    );
                    c.drawRoundRect(r, cell * .2f, cell * .2f, p);
                }
                // a bright tile under the icon so it can't be missed on the faint ghost
                p.setColor(UP_TINT[up - 1]);
                r.set(
                    bx + (gx + .08f) * cell,
                    by + (gyy + .08f) * cell,
                    bx + (gx + .92f) * cell,
                    by + (gyy + .92f) * cell
                );
                c.drawRoundRect(r, cell * .2f, cell * .2f, p);
                text(
                    c,
                    Rogue.UP_ICON[up - 1],
                    bx + (gx + .5f) * cell,
                    by + (gyy + .78f) * cell,
                    cell * .62f,
                    0xffffffff
                );
            }
        }
        for (int i = 0; i < 4; i++) if (run.phase == Rogue.PLAY && g.upgrades[g.type][i] != 0) text(
            c,
            Rogue.UP_ICON[g.upgrades[g.type][i] - 1],
            bx + (g.px + pieceSquares[i][0] + .5f) * cell,
            by + (g.py + pieceSquares[i][1] + .78f) * cell,
            cell * .62f,
            0xffffffff
        );
        if (assist && playing() && popup == 0) {
            int[] pv = run.preview();
            String label =
                pv == null ? "No points here" : pv[0] + " \u00d7 " + pv[1] + " = " + pv[0] * pv[1];
            p.setColor(0xd0000000);
            r.set(w / 2 - 25 * u, by + cell * 2.3f, w / 2 + 25 * u, by + cell * 2.3f + 9 * u);
            c.drawRoundRect(r, 4.5f * u, 4.5f * u, p);
            text(
                c,
                label,
                w / 2,
                by + cell * 2.3f + 6.2f * u,
                4.4f * u,
                pv == null ? 0xff94a3b8 : 0xff4ade80
            );
        }
        drawHit(c, dt);
        if (popup > 0 && !(run.boss() && hitT > 0)) {
            int al = (int) (255 * Math.min(1, popup * 2.5f)) << 24;
            text(c, popText, w / 2, by + cell * (6 + 2 * popup), 9 * u, al | 0xfacc15);
            if (!paused) popup = Math.max(0, popup - dt * .7f);
        }
        if (newsT > 0) {
            int al = (int) (255 * Math.min(1, newsT * 2.5f)) << 24;
            text(c, newsText, w / 2, by + cell * 4.5f, 8 * u, al | (newsColor & 0xffffff));
            if (!paused) newsT = Math.max(0, newsT - dt * .6f);
        }
        if (run.phase == Rogue.PLAY || run.phase == Rogue.SHOP) drawCharms(c);
        if (run.phase == Rogue.PLAY && !(run.boss() && run.mode == Rogue.NOTICE)) drawTools(c);
        if (run.phase != Rogue.PLAY) return;
        if (run.boss() && run.mode == Rogue.NOTICE) return;
        if (run.live()) text(
            c,
            "tap: rotate   drag: move   flick down: drop",
            w / 2,
            placeBtn.top + 6 * u,
            3.6f * u,
            0xff64748b
        );
        else {
            button(c, placeBtn, "PLACE", 0xff4338ca, 0xffffffff);
            if (!run.boss()) button(
                c,
                undoBtn,
                run.undoUsed ? "Used" : "Undo",
                0xff151c2e,
                canUndo() ? 0xffe2e8f0 : 0xff475569
            );
        }
    }

    /** Hearts for the run, on the right of the charm row. */
    void drawHearts(Canvas c, float w, float t) {
        drawHeartsAt(c, 5 * u, t + 9.5f * u);
    }

    void drawHeartsAt(Canvas c, float x, float y) {
        for (int i = 0; i < Rogue.MAX_HEARTS; i++) text(
            c,
            "\u2665",
            x + i * 6.5f * u,
            y,
            5.4f * u,
            i < run.hearts ? 0xfff43f5e : 0xff3a2330
        );
    }

    void drawRetry(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        dim(c, 0xe60b0f19);
        text(c, run.lostWhy.toUpperCase(), w / 2, t + 52 * u, 5 * u, 0xff94a3b8);
        text(c, "YOU LOST A HEART", w / 2, t + 68 * u, 8.5f * u, 0xfff43f5e);
        drawHeartsAt(c, w / 2 - 6.5f * u, t + 82 * u);
        text(
            c,
            run.hearts == 1 ? "One heart left. Make it count." : run.hearts + " hearts left.",
            w / 2,
            t + 96 * u,
            4.4f * u,
            0xffe2e8f0
        );
        text(c, "Same floor, fresh pieces.", w / 2, t + 104 * u, 3.8f * u, 0xff94a3b8);
        button(c, mainBtn, "Try again", 0xff9f1239, 0xffffffff);
    }

    /** The tower from the side, climbed from the bottom. Cleared floors go dark. */
    void drawMap(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        text(
            c,
            run.note.length() > 0 ? "TOWER" : "CHOOSE A ROOM",
            w * .4f,
            t + 12 * u,
            6.4f * u,
            0xffffffff
        );
        drawHeartsAt(c, w * .4f - 6.5f * u, t + 19.5f * u);
        float left = 7 * u,
            right = w - 7 * u,
            band = 33 * u,
            top = t + 24 * u;
        // roof: the Landlord
        p.setColor(0xff3b0d14);
        r.set(left, top, right, top + band - 3 * u);
        c.drawRoundRect(r, 4 * u, 4 * u, p);
        text(c, "\uD83D\uDC54", left + 12 * u, top + 20 * u, 11 * u, 0xffffffff);
        text(c, "THE LANDLORD", w / 2 + 8 * u, top + 15 * u, 5.4f * u, 0xfff87171);
        text(c, run.maxHp() + " health", w / 2 + 8 * u, top + 23 * u, 3.4f * u, 0xff94a3b8);
        for (int level = Rogue.TARGET.length - 1; level >= 0; level--) {
            float y = top + band * (Rogue.TARGET.length - level);
            r.set(left, y, right, y + band - 3 * u);
            boolean cleared = level < run.floor,
                current = level == run.floor;
            p.setColor(cleared ? 0xff080a10 : current ? 0xff1e1b4b : 0xff151c2e);
            c.drawRoundRect(r, 4 * u, 4 * u, p);
            if (cleared) {
                int kind = run.took[level] < 0 ? Rogue.FIGHT : run.took[level];
                text(c, Rogue.icon(kind), left + 12 * u, y + 19 * u, 9 * u, 0x55ffffff);
                text(
                    c,
                    "Floor " + (level + 1) + " \u00b7 cleared",
                    w / 2 + 8 * u,
                    y + 14 * u,
                    4 * u,
                    0xff475569
                );
            } else if (current) {
                float rw = (right - left - 9 * u) / 2;
                for (int side = 0; side < 2; side++) {
                    RectF b = roomBtns[side];
                    b.set(
                        left + 3 * u + side * (rw + 3 * u),
                        y + 2 * u,
                        left + 3 * u + side * (rw + 3 * u) + rw,
                        y + band - 6 * u
                    );
                    int kind = run.rooms[level][side];
                    boolean live = run.note.length() == 0;
                    p.setColor(
                        !live
                            ? 0xff151c2e
                            : kind == Rogue.HARD
                              ? 0xff4c0519
                              : kind == Rogue.REST
                                ? 0xff052e2b
                                : kind == Rogue.MYSTERY
                                  ? 0xff2e1065
                                  : 0xff1e293b
                    );
                    c.drawRoundRect(b, 3 * u, 3 * u, p);
                    text(
                        c,
                        Rogue.icon(kind),
                        b.centerX(),
                        b.top + 10 * u,
                        8 * u,
                        live ? 0xffffffff : 0x55ffffff
                    );
                    String[] lines = Rogue.hint(kind).split(" \u00b7 ");
                    for (int i = 0; i < lines.length; i++) text(
                        c,
                        lines[i],
                        b.centerX(),
                        b.top + (17.5f + i * 4.6f) * u,
                        3.1f * u,
                        live ? (i == 0 ? 0xffe2e8f0 : 0xfffacc15) : 0xff64748b
                    );
                }
            } else {
                text(c, "Floor " + (level + 1), left + 18 * u, y + 19 * u, 4.4f * u, 0xff64748b);
                for (int i = 0; i < 4; i++) {
                    p.setColor(0xfffbbf24 & 0x80ffffff);
                    r.set(w / 2 + (2 + i * 9) * u, y + 11 * u, w / 2 + (7 + i * 9) * u, y + 20 * u);
                    c.drawRoundRect(r, u, u, p);
                }
            }
        }
        float y = top + band * (Rogue.TARGET.length + 1);
        p.setColor(0xff0f172a);
        r.set(left - 3 * u, y, right + 3 * u, y + 3 * u);
        c.drawRect(r, p);
        text(c, run.coins + " coins", w / 2, y + 12 * u, 4.6f * u, 0xfffacc15);
        if (run.note.length() > 0) {
            p.setColor(0xff0b0f19);
            r.set(left, top + band * 1.2f, right, top + band * 3.6f);
            c.drawRoundRect(r, 4 * u, 4 * u, p);
            String say = run.note;
            int cut = say.length() > 30 ? say.lastIndexOf(' ', 30) : -1;
            float ny = top + band * 2.4f;
            if (cut < 0) text(c, say, w / 2, ny, 4.4f * u, 0xffe2e8f0);
            else {
                text(c, say.substring(0, cut), w / 2, ny - 3 * u, 4.4f * u, 0xffe2e8f0);
                text(c, say.substring(cut + 1), w / 2, ny + 4 * u, 4.4f * u, 0xffe2e8f0);
            }
            button(
                c,
                nextBtn,
                run.floor == Rogue.TARGET.length - 1 ? "To the roof" : "Climb",
                0xff4338ca,
                0xffffffff
            );
        }
    }

    /** The reward for a floor: pick an upgrade, then the shape that carries it. */
    void drawPick(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        text(c, "UPGRADE", w / 2, t + 15 * u, 10 * u, 0xffffffff);
        if (run.pickChosen < 0) {
            text(c, "Pick one", w / 2, t + 24 * u, 4.4f * u, 0xff94a3b8);
            for (int i = 0; i < 2; i++) {
                int id = run.pickOffers[i];
                RectF b = offerCards[i];
                p.setColor(0xff1e1b4b);
                c.drawRoundRect(b, 5 * u, 5 * u, p);
                text(
                    c,
                    Rogue.UP_ICON[id],
                    b.left + 14 * u,
                    b.centerY() + 4 * u,
                    11 * u,
                    0xffffffff
                );
                text(
                    c,
                    Rogue.UP_NAME[id],
                    b.centerX() + 8 * u,
                    b.top + 8.5f * u,
                    6 * u,
                    0xffffffff
                );
                text(
                    c,
                    Rogue.UP_DESC[id],
                    b.centerX() + 8 * u,
                    b.top + 14.5f * u,
                    3.3f * u,
                    0xff94a3b8
                );
            }
            text(
                c,
                "It goes on one of your shapes and stays all run.",
                w / 2,
                t + 98 * u,
                3.4f * u,
                0xff64748b
            );
            return;
        }
        int id = run.pickOffers[run.pickChosen];
        text(
            c,
            Rogue.UP_ICON[id] + "  " + Rogue.UP_NAME[id],
            w / 2,
            t + 26 * u,
            6.4f * u,
            0xfffacc15
        );
        text(
            c,
            run.buying
                ? Rogue.UP_DESC[id] + " \u00b7 " + Rogue.UP_PRICE + " coins"
                : Rogue.UP_DESC[id],
            w / 2,
            t + 33 * u,
            3.6f * u,
            0xff94a3b8
        );
        text(
            c,
            "Which shape? A random square of it gets the upgrade.",
            w / 2,
            t + 41 * u,
            3.3f * u,
            0xffe2e8f0
        );
        float tile = 21 * u,
            gap = 3 * u;
        for (int s = 0; s < 7; s++) {
            int row = s / 4,
                col = s % 4,
                inRow = row == 0 ? 4 : 3;
            float left = (w - inRow * tile - (inRow - 1) * gap) / 2 + col * (tile + gap),
                top = t + (50 + row * 25) * u;
            RectF b = shapeBtns[s];
            b.set(left, top, left + tile, top + tile);
            boolean can = run.canUpgrade(s);
            p.setColor(can ? 0xff1e1b4b : 0xff0f1420);
            c.drawRoundRect(b, 4 * u, 4 * u, p);
            float ns = 4.2f * u;
            int[][] sq = Game.cells(s, 0);
            int minX = 9,
                minY = 9,
                maxX = 0,
                maxY = 0;
            for (int[] q : sq) {
                minX = Math.min(minX, q[0]);
                minY = Math.min(minY, q[1]);
                maxX = Math.max(maxX, q[0]);
                maxY = Math.max(maxY, q[1]);
            }
            float ox = b.centerX() - ((maxX - minX + 1) * ns) / 2,
                oy = b.centerY() - ((maxY - minY + 1) * ns) / 2;
            for (int k = 0; k < 4; k++) {
                float sx = ox + (sq[k][0] - minX) * ns,
                    sy = oy + (sq[k][1] - minY) * ns;
                block(c, sx, sy, ns, can ? GameView.COL[s] : 0xff334155);
                int up = run.g.upgrades[s][k];
                if (up != 0) text(
                    c,
                    Rogue.UP_ICON[up - 1],
                    sx + ns / 2,
                    sy + ns * .82f,
                    ns * .75f,
                    0xffffffff
                );
            }
        }
        text(c, "Full shapes are greyed out (2 each)", w / 2, t + 106 * u, 3.1f * u, 0xff64748b);
        button(c, rerollBtn, "Back", 0xff1e293b, 0xffe2e8f0);
    }

    void drawShop(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        text(c, "SHOP", w / 2, t + 15 * u, 10 * u, 0xffffffff);
        String earned = "+" + run.payout + " for the floor";
        if (run.interest > 0) earned += "   +" + run.interest + " interest";
        text(c, earned, w / 2, t + 22.5f * u, 3.4f * u, 0xff94a3b8);

        text(c, run.coins + " coins", w / 2, t + 30.5f * u, 5.4f * u, 0xfffacc15);
        text(c, run.nextUp(), w / 2, t + 36 * u, 3.3f * u, 0xfff87171);
        for (int i = 0; i < 3; i++) {
            RectF b = tabBtns[i];
            boolean on = i == shopTab;
            p.setColor(on ? 0xff4338ca : 0xff151c2e);
            c.drawRoundRect(b, 3.5f * u, 3.5f * u, p);
            text(
                c,
                SHOP_TABS[i] + (i == 1 && run.shopUpgrade >= 0 ? " \u2022" : ""),
                b.centerX(),
                b.centerY() + 1.3f * u,
                3.6f * u,
                on ? 0xffffffff : 0xff94a3b8
            );
        }
        String[] about = SHOP_ABOUT[shopTab];
        text(c, about[0], w / 2, t + 53.5f * u, 3.1f * u, 0xff94a3b8);
        text(c, about[1], w / 2, t + 58 * u, 3.1f * u, 0xff94a3b8);
        if (shopTab == 1) drawShopUpgrade(c, w, t);
        else if (shopTab == 2) drawShopShapes(c, w, t);
        for (int i = 0; shopTab == 0 && i < run.offers.size(); i++) {
            int id = run.offers.get(i);
            RectF b = offerCards[i];
            boolean can = run.coins >= Rogue.PRICE[id] && run.charms.size() < Rogue.SLOTS;
            p.setColor(can ? (Rogue.landlordCharm(id) ? 0xff3b0d14 : 0xff1e1b4b) : 0xff151c2e);
            c.drawRoundRect(b, 5 * u, 5 * u, p);
            text(
                c,
                Rogue.NAME[id],
                b.centerX(),
                b.top + 7.5f * u,
                5.2f * u,
                can ? 0xffffffff : 0xff64748b
            );
            text(c, Rogue.DESC[id], b.centerX(), b.top + 12.2f * u, 3.2f * u, 0xff94a3b8);
            text(
                c,
                Rogue.PRICE[id] + " coins" + (Rogue.landlordCharm(id) ? "  \u00b7  LANDLORD" : ""),
                b.centerX(),
                b.top + 16.2f * u,
                3.2f * u,
                can ? 0xfffacc15 : 0xff64748b
            );
        }
        if (shopTab == 0) {
            text(
                c,
                "YOUR CHARMS  " + run.charms.size() + " / 5",
                w / 2,
                t + 121.5f * u,
                4 * u,
                0xff94a3b8
            );
            for (int i = 0; i < run.charms.size(); i++) {
                int id = run.charms.get(i);
                RectF b = ownedCards[i];
                p.setColor(sellArmed == i ? 0xff450a0a : 0xff151c2e);
                c.drawRoundRect(b, 3 * u, 3 * u, p);
                text(
                    c,
                    sellArmed == i
                        ? "Tap again to sell for " + Rogue.PRICE[id] / 2
                        : Rogue.NAME[id] + "  \u00b7  " + Rogue.DESC[id],
                    b.centerX(),
                    b.centerY() + 1.2f * u,
                    3.05f * u,
                    sellArmed == i ? 0xfff87171 : 0xffe2e8f0
                );
            }
        }
        button(
            c,
            rerollBtn,
            "Reroll  " + run.reroll,
            0xff1e293b,
            run.coins >= run.reroll ? 0xffe2e8f0 : 0xff64748b
        );
        button(c, nextBtn, run.floor == 2 ? "Boss floor" : "Climb", 0xff4338ca, 0xffffffff);
    }

    void drawShopUpgrade(Canvas c, float w, float t) {
        RectF b = upgradeCard;
        if (run.shopUpgrade >= 0) {
            int id = run.shopUpgrade;
            boolean can = run.coins >= Rogue.UP_PRICE;
            p.setColor(can ? 0xff1c2d4a : 0xff151c2e);
            c.drawRoundRect(b, 5 * u, 5 * u, p);
            text(
                c,
                Rogue.UP_ICON[id],
                b.left + 12 * u,
                b.centerY() + 4 * u,
                10 * u,
                can ? 0xffffffff : 0x66ffffff
            );
            float mid = b.centerX() + 7 * u;
            text(c, Rogue.UP_NAME[id], mid, b.top + 8 * u, 5.6f * u, can ? 0xffffffff : 0xff64748b);
            String say = Rogue.UP_LONG[id];
            int cut = say.length() > 34 ? say.lastIndexOf(' ', 34) : -1;
            if (cut < 0) text(c, say, mid, b.top + 13.5f * u, 3.1f * u, 0xffcbd5e1);
            else {
                text(c, say.substring(0, cut), mid, b.top + 13.5f * u, 3.1f * u, 0xffcbd5e1);
                String rest = say.substring(cut + 1);
                int cut2 = rest.length() > 36 ? rest.lastIndexOf(' ', 36) : -1;
                if (cut2 < 0) text(c, rest, mid, b.top + 17.5f * u, 3.1f * u, 0xffcbd5e1);
                else {
                    text(c, rest.substring(0, cut2), mid, b.top + 17.5f * u, 3.1f * u, 0xffcbd5e1);
                    text(c, rest.substring(cut2 + 1), mid, b.top + 21.5f * u, 3.1f * u, 0xffcbd5e1);
                }
            }
            text(
                c,
                Rogue.UP_PRICE + " coins \u00b7 tap to buy",
                mid,
                b.bottom - 2.2f * u,
                3.3f * u,
                can ? 0xfffacc15 : 0xff64748b
            );
        } else {
            p.setColor(0xff111827);
            c.drawRoundRect(b, 5 * u, 5 * u, p);
            text(c, "Sold out", b.centerX(), b.centerY() - .5f * u, 5 * u, 0xff64748b);
            text(
                c,
                "One upgrade a visit. Another one next floor.",
                b.centerX(),
                b.centerY() + 5 * u,
                3.2f * u,
                0xff64748b
            );
        }
        text(
            c,
            "One upgrade for sale each visit. After buying,",
            w / 2,
            t + 100 * u,
            3.2f * u,
            0xff94a3b8
        );
        text(c, "you pick which piece carries it.", w / 2, t + 104.5f * u, 3.2f * u, 0xff94a3b8);
    }

    /** Your seven pieces and the upgrades each carries. */
    void drawShopShapes(Canvas c, float w, float t) {
        float cw = (w - 12 * u) / 4,
            ns = 4.2f * u;
        for (int type = 0; type < 7; type++) {
            int row = type / 4,
                col = type % 4;
            float cx = 6 * u + col * cw + cw / 2,
                top = t + (62 + row * 33) * u;
            p.setColor(0xff111827);
            r.set(cx - cw / 2 + .8f * u, top, cx + cw / 2 - .8f * u, top + 31 * u);
            c.drawRoundRect(r, 3.5f * u, 3.5f * u, p);
            int[][] sq = Game.cells(type, 0);
            int x0 = 9,
                x1 = 0,
                y0 = 9,
                y1 = 0;
            for (int[] q : sq) {
                x0 = Math.min(x0, q[0]);
                x1 = Math.max(x1, q[0]);
                y0 = Math.min(y0, q[1]);
                y1 = Math.max(y1, q[1]);
            }
            // centred in the space above the count
            float ox = cx - ((x1 - x0 + 1) * ns) / 2 - x0 * ns,
                oy = top + (24 * u - (y1 - y0 + 1) * ns) / 2 - y0 * ns;
            int n = 0;
            for (int k = 0; k < 4; k++) {
                block(c, ox + sq[k][0] * ns, oy + sq[k][1] * ns, ns, GameView.COL[type]);
                int up = run.g.upgrades[type][k];
                if (up != 0) {
                    n++;
                    text(
                        c,
                        Rogue.UP_ICON[up - 1],
                        ox + (sq[k][0] + .5f) * ns,
                        oy + (sq[k][1] + .85f) * ns,
                        ns * .8f,
                        0xffffffff
                    );
                }
            }
            text(
                c,
                n + " / " + Rogue.MAX_PER_SHAPE,
                cx,
                top + 28 * u,
                3.2f * u,
                n == Rogue.MAX_PER_SHAPE ? 0xfffacc15 : 0xff94a3b8
            );
        }
    }

    /** Splits a line at spaces so each piece is at most max characters. */
    static java.util.List<String> wrap(String s, int max) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        while (s.length() > max) {
            int cut = s.lastIndexOf(' ', max);
            if (cut <= 0) break;
            out.add(s.substring(0, cut));
            s = s.substring(cut + 1);
        }
        out.add(s);
        return out;
    }

    void drawFolkIntro(Canvas c, float w) {
        int f = run.folk();
        dim(c, 0xe60b0f19);
        float y = mainBtn.top;
        text(
            c,
            "FLOOR " + (run.floor + 1) + (run.tough() ? "  \u00b7  TOUGH FIGHT" : ""),
            w / 2,
            y - 70 * u,
            5 * u,
            run.tough() ? 0xfff87171 : 0xff94a3b8
        );
        text(c, Folk.NAME[f].toUpperCase(), w / 2, y - 57 * u, 7.6f * u, 0xffa5b4fc);
        float ly = y - 42 * u;
        for (String line : wrap(Folk.ARRIVE[f], 34)) {
            text(c, line, w / 2, ly, 4.6f * u, 0xffe2e8f0);
            ly += 6 * u;
        }
        ly += 5 * u;
        for (String line : Folk.TWIST[f]) {
            text(c, line, w / 2, ly, 4 * u, 0xfffacc15);
            ly += 5.6f * u;
        }
        if (run.tough()) {
            ly += 3 * u;
            for (String line : wrap(Folk.TOUGH[f], 38)) {
                text(c, line, w / 2, ly, 3.6f * u, 0xfff87171);
                ly += 5 * u;
            }
        }
        button(c, mainBtn, "Go", 0xff4338ca, 0xffffffff);
    }

    /** What the character says when you beat them. It fades by itself. */
    void drawSpeech(Canvas c, float w) {
        float a = Math.min(1, speechMs / 700f);
        int al = (int) (255 * a) << 24;
        float y = rerollBtn.top - 30 * u;
        p.setColor(((int) (235 * a) << 24) | 0x0b0f19);
        r.set(8 * u, y, w - 8 * u, y + 24 * u);
        c.drawRoundRect(r, 5 * u, 5 * u, p);
        text(c, speechName, w / 2, y + 8 * u, 4.4f * u, al | 0xa5b4fc);
        float ly = y + 15 * u;
        for (String line : wrap(speechLine, 38)) {
            text(c, line, w / 2, ly, 3.8f * u, al | 0xe2e8f0);
            ly += 5 * u;
        }
    }

    void drawMother(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        p.setColor(0xfa0b0f19);
        r.set(0, t + 16 * u, w, v.getHeight());
        c.drawRect(r, p);
        text(c, "\uD83D\uDC75", w / 2, t + 44 * u, 24 * u, 0xffffffff);
        text(c, "GRIEG'S MOTHER", w / 2, t + 58 * u, 5 * u, 0xff94a3b8);
        String say = Mother.line(v.prefs.getString("last_run", ""), v.prefs.getInt("runs", 0));
        int cut = say.length() > 32 ? say.lastIndexOf(' ', 32) : -1;
        if (cut < 0) text(c, say, w / 2, t + 70 * u, 4.6f * u, 0xffe2e8f0);
        else {
            text(c, say.substring(0, cut), w / 2, t + 67.5f * u, 4.6f * u, 0xffe2e8f0);
            text(c, say.substring(cut + 1), w / 2, t + 74 * u, 4.6f * u, 0xffe2e8f0);
        }
        int[] fill = { 0xff151c2e, 0xff1e1b4b, 0xff450a0a };
        for (int i = 0; i < 3; i++) {
            RectF b = giftCards[i];
            b.set(6 * u, t + (85 + i * 30) * u, w - 6 * u, t + (111 + i * 30) * u);
            p.setColor(fill[i]);
            c.drawRoundRect(b, 5 * u, 5 * u, p);
            text(c, Mother.TITLE[i], b.centerX(), b.top + 11 * u, 4.6f * u, 0xffffffff);
            text(
                c,
                Mother.TOWER[i],
                b.centerX(),
                b.top + 19.5f * u,
                3.5f * u,
                i == 2 ? 0xfff87171 : 0xfffacc15
            );
        }
    }

    void drawCharms(Canvas c) {
        for (int i = 0; i < run.charms.size(); i++) {
            RectF b = charmChips[i];
            float f = flashMs[run.charms.get(i)] / 900f,
                pop = 2.2f * u * f * f;
            if (f > 0) {
                p.setColor(((int) (220 * f) << 24) | 0xfacc15);
                r.set(b.left - pop - u, b.top - pop - u, b.right + pop + u, b.bottom + pop + u);
                c.drawRoundRect(r, 4 * u, 4 * u, p);
            }
            p.setColor(tip == i ? 0xff4338ca : 0xff1e1b4b);
            r.set(b.left - pop, b.top - pop, b.right + pop, b.bottom + pop);
            c.drawRoundRect(r, 3 * u, 3 * u, p);
            text(
                c,
                Rogue.ICON[run.charms.get(i)],
                b.centerX(),
                b.centerY() + 2.1f * u + pop * .4f,
                6 * u + pop,
                0xffffffff
            );
        }
        if (tip < 0 || tip >= run.charms.size()) return;
        int id = run.charms.get(tip);
        float w = v.getWidth(),
            y = v.padTop + 49 * u;
        p.setColor(0xf01e1b4b);
        r.set(4 * u, y, w - 4 * u, y + 17 * u);
        c.drawRoundRect(r, 4 * u, 4 * u, p);
        text(c, Rogue.NAME[id], w / 2, y + 7.5f * u, 4.4f * u, 0xffffffff);
        text(c, Rogue.DESC[id], w / 2, y + 13.5f * u, 3.2f * u, 0xffc7d2fe);
    }

    void drawGift(Canvas c) {
        float w = v.getWidth(),
            y = mainBtn.top;
        dim(c, 0xf20b0f19);
        boolean coins = run.charms.isEmpty();
        text(c, "SHE GAVE YOU", w / 2, y - 78 * u, 5 * u, 0xff94a3b8);
        int id = coins ? 0 : run.charms.get(0);
        text(c, coins ? "\uD83E\uDE99" : Rogue.ICON[id], w / 2, y - 45 * u, 26 * u, 0xffffffff);
        text(
            c,
            coins ? Mother.COINS + " coins" : Rogue.NAME[id],
            w / 2,
            y - 25 * u,
            8 * u,
            0xfffacc15
        );
        text(
            c,
            coins ? "Spend them in the shop after floor 1" : Rogue.DESC[id],
            w / 2,
            y - 15 * u,
            3.5f * u,
            0xffe2e8f0
        );
        if (run.scale > 1) text(
            c,
            "Everything is 25% harder",
            w / 2,
            y - 7 * u,
            3.5f * u,
            0xfff87171
        );
        button(c, mainBtn, "Start climbing", 0xff4338ca, 0xffffffff);
    }

    float stat(Canvas c, float y, String label, String value, int color) {
        float w = v.getWidth();
        text(c, label, w / 2, y, 3.2f * u, 0xff64748b);
        text(c, value, w / 2, y + 6.5f * u, 4.5f * u, color);
        return y + 16.5f * u;
    }

    void drawEnd(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        dim(c, phaseMs < 600 ? 0x80000000 : 0xe60b0f19);
        if (phaseMs < 600) return;
        if (run.phase == Rogue.WON) {
            text(c, "YOU WON", w / 2, t + 26 * u, 13 * u, 0xff4ade80);
            text(
                c,
                "\"...could you ask him to turn it down?\"",
                w / 2,
                t + 39 * u,
                4 * u,
                0xffe2e8f0
            );
        } else {
            text(c, "RUN OVER", w / 2, t + 26 * u, 13 * u, 0xffffffff);
            text(c, run.lostWhy, w / 2, t + 39 * u, 4.4f * u, 0xfff87171);
        }
        p.setColor(0xff151c2e);
        r.set(8 * u, t + 47 * u, w - 8 * u, mainBtn.top - 6 * u);
        c.drawRoundRect(r, 5 * u, 5 * u, p);
        float y = t + 58 * u;
        String where =
            run.phase == Rogue.WON
                ? "Beat the Landlord"
                : run.boss()
                  ? "Landlord, " + run.hp + " HP left"
                  : "Floor " + (run.floor + 1) + ",  " + run.score + " / " + run.target();
        y = stat(c, y, "YOU GOT TO", where, 0xffffffff);
        String[] move = { "", "Single", "Double", "Triple", "Crescendo" };
        y = stat(
            c,
            y,
            "BEST MOVE",
            run.bestMove == 0
                ? "we don't have to talk about it"
                : move[run.bestLines] + " for " + run.bestMove,
            0xfffacc15
        );
        String lines = String.valueOf(run.totalLines);
        if (run.evictions > 0) lines +=
            "   \u00b7   survived " +
            run.evictions +
            (run.evictions == 1 ? " eviction" : " evictions");
        y = stat(c, y, "LINES CLEARED", lines, 0xff4ade80);
        text(c, "CHARMS", w / 2, y, 3.2f * u, 0xff64748b);
        if (run.charms.isEmpty()) text(
            c,
            "none. raw talent",
            w / 2,
            y + 7 * u,
            4.2f * u,
            0xff94a3b8
        );
        else {
            int n = run.charms.size();
            for (int i = 0; i < n; i++) text(
                c,
                Rogue.ICON[run.charms.get(i)],
                w / 2 + (i - (n - 1) / 2f) * 12 * u,
                y + 9 * u,
                8 * u,
                0xffffffff
            );
        }
        if (phaseMs < 900) return;
        button(c, mainBtn, "Go again", 0xff4338ca, 0xffffffff);
        button(c, homeBtn, "Home", 0xff1e293b, 0xffe2e8f0);
    }
}
