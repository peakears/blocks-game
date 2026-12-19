package com.blocks.game;

import android.graphics.*;

/**
 * What the Tower and Lab screens share: saving and resuming a run, undo, pause and back, the
 * pause/gift plumbing, and the small drawing helpers. A mode fills in the few blanks.
 */
abstract class RunScreen<R extends Run> {

    final GameView v;
    final Feedback fx;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Scratch rectangle for drawing. */
    final RectF r = new RectF();
    final RectF[] giftCards = { new RectF(), new RectF(), new RectF() };
    final String saveKey;
    final SaveSlot slot;

    R run;
    /** The run as it was before the last placement. */
    String undoSnap;
    boolean paused, intro, mother, abandonArmed, assist;
    int ptr = -1,
        axis,
        seenPhase;
    long phaseMs, downTime, savedAs;
    /** How long left to tell the player their saved run couldn't be loaded. */
    long brokenMs;
    float downX, downY, anchorX, anchorY, u, cell, bx, by, popup;
    String popText = "";

    RunScreen(GameView v, Feedback fx, String saveKey, Class<R> type) {
        this.v = v;
        this.fx = fx;
        this.saveKey = saveKey;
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
            saveKey,
            type
        );
        assist = v.prefs.getBoolean("assist", false);
    }

    // ---- what a mode supplies ---------------------------------------------------------------

    abstract R newRun();

    abstract Class<R> runType();

    /** Whether the pause menu can open in the run's current phase. */
    abstract boolean pausable();

    /** Whether the board is live: the run is playing and nothing is covering it. */
    abstract boolean playing();

    /** What the run has changed that is worth saving, folded into {@link #fingerprint}. */
    abstract long runFingerprint();

    /** The three gift lines Mother offers. */
    abstract String[] giftText();

    /** Resets the mode's own screen state; called after the shared state is reset. */
    abstract void resetScreen();

    /** After a saved run has been loaded and the shared state restored. */
    abstract void resumed();

    /** After undo has swapped the run back in. */
    abstract void undone();

    /** Closes the topmost mode-specific overlay. False if there was none. */
    boolean closeOverlay() {
        return false;
    }

    /** A flag the Tower saves beside the run. */
    boolean giftOpen() {
        return false;
    }

    void restoreGift(Save s) {}

    /** Called when the run is paused or backed out of, before the shared state changes. */
    void beforePause() {}

    // ---- saving, resuming, undo -------------------------------------------------------------

    void saveNow() {
        boolean over = run.over();
        if (over) slot.clear();
        else slot.write(new Save(run, mother, giftOpen(), intro));
        v.prefs
            .edit()
            .putInt(saveKey + "_floor", over ? 0 : run.floorIndex() + 1)
            .apply();
    }

    /** Changes whenever something worth keeping has happened. */
    long fingerprint() {
        return runFingerprint() * 31 + (mother ? 1 : 0) + (intro ? 2 : 0) + (giftOpen() ? 4 : 0);
    }

    /** Picks up the saved run, paused, if there is one. */
    void resumeSaved() {
        Save s = slot.load();
        if (s == null) {
            if (slot.broken) {
                brokenMs = 7000;
                v.prefs
                    .edit()
                    .putInt(saveKey + "_floor", 0)
                    .apply();
            }
            return;
        }
        run = runType().cast(s.run);
        mother = s.mother;
        restoreGift(s);
        intro = s.intro;
        seenPhase = run.currentPhase();
        savedAs = fingerprint();
        resumed();
    }

    boolean canUndo() {
        return undoSnap != null && !undoUsed() && !run.boss() && playing();
    }

    abstract boolean undoUsed();

    void undo() {
        Save s = Save.decode(undoSnap, runType());
        undoSnap = null;
        if (s == null) return;
        run = runType().cast(s.run);
        run.markUndone();
        undone();
        saveNow();
        savedAs = fingerprint();
        fx.sound(Feedback.ROTATE);
    }

    void restart() {
        run = newRun();
        undoSnap = null;
        paused = intro = abandonArmed = false;
        mother = true;
        ptr = -1;
        phaseMs = 0;
        seenPhase = run.currentPhase();
        popup = 0;
        resetScreen();
    }

    void pause() {
        saveNow();
        abandonArmed = false;
        if (pausable()) paused = true;
        beforePause();
        ptr = -1;
    }

    void back() {
        if (run.over()) v.goHome();
        else if (paused) paused = abandonArmed = false;
        else if (!closeOverlay()) pause();
    }

    // ---- drawing helpers --------------------------------------------------------------------

    /** Text size, in units, of the label on a button. */
    float buttonText = 5.6f;

    boolean hit(RectF b, float x, float y) {
        return b.contains(downX, downY) && b.contains(x, y);
    }

    void text(Canvas c, String s, float x, float y, float size, int color) {
        v.text(c, s, x, y, size, color);
    }

    void button(Canvas c, RectF b, String label, int fill, int color) {
        p.setColor(fill);
        c.drawRoundRect(b, 5 * u, 5 * u, p);
        text(c, label, b.centerX(), b.centerY() + 2.1f * u, buttonText * u, color);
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

    void dim(Canvas c, int color) {
        p.setColor(color);
        r.set(0, 0, v.getWidth(), v.getHeight());
        c.drawRect(r, p);
    }

    /** Grieg's mother, who waits at the start of a run with a gift. */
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
        String[] gift = giftText();
        for (int i = 0; i < 3; i++) {
            RectF b = giftCards[i];
            b.set(6 * u, t + (85 + i * 30) * u, w - 6 * u, t + (111 + i * 30) * u);
            p.setColor(fill[i]);
            c.drawRoundRect(b, 5 * u, 5 * u, p);
            text(c, Mother.TITLE[i], b.centerX(), b.top + 11 * u, 4.6f * u, 0xffffffff);
            text(
                c,
                gift[i],
                b.centerX(),
                b.top + 19.5f * u,
                3.5f * u,
                i == 2 ? 0xfff87171 : 0xfffacc15
            );
        }
    }
}
