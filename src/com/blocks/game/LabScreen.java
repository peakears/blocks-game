package com.blocks.game;

import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.util.Random;

/** Lab mode screens. Deliberately plain: this exists to find out if the mechanic is fun. */
class LabScreen {

    static final String[] ICON = {
        "\uD83E\uDE99",
        "\u2795",
        "\uD83D\uDCA3",
        "\u2693",
        "\uD83E\uDDCA",
        "\uD83E\uDE9A",
        "\uD83E\uDDF4",
        "\uD83D\uDDA8",
    };
    final GameView v;
    final Feedback fx;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF(),
        placeBtn = new RectF(),
        menuBtn = new RectF(),
        mainBtn = new RectF(),
        homeBtn = new RectF(),
        quitBtn = new RectF(),
        undoBtn = new RectF(),
        piecesBtn = new RectF(),
        abandonBtn = new RectF(),
        assistBtn = new RectF(),
        rerollBtn = new RectF(),
        skipBtn = new RectF();
    final RectF[] handCards = { new RectF(), new RectF(), new RectF() };
    final RectF[] offerCards = { new RectF(), new RectF(), new RectF() };
    final RectF[] deckCards = new RectF[Lab.MAX_DECK];
    Lab run;
    String undoSnap;
    boolean abandonArmed;
    boolean viewing;
    boolean mother;
    final RectF[] giftCards = { new RectF(), new RectF(), new RectF() };
    boolean paused, intro, assist;
    int upgrade = -1;
    Lab.Piece target;
    int ptr = -1,
        axis,
        seenPhase;
    long phaseMs, downTime;
    float downX, downY, anchorX, anchorY, u, cell, bx, by, popup, edCell, edX, edY;
    String popText = "";

    LabScreen(GameView v, Feedback fx) {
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
            Lab.class
        );
        assist = v.prefs.getBoolean("assist", false);
        for (int i = 0; i < deckCards.length; i++) deckCards[i] = new RectF();
        restart();
    }

    static final String SAVE = "save_lab";
    long savedAs;
    SaveSlot slot;
    /** How long left to tell the player their saved run couldn't be loaded. */
    long brokenMs;

    void saveNow() {
        boolean over = run.phase == Lab.WON || run.phase == Lab.LOST;
        if (over) slot.clear();
        else slot.write(new Save(run, mother, false, intro));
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
        f = f * 31 + run.score;
        f = f * 31 + run.piecesLeft * 31 + run.deck.size();
        return f * 31 + (mother ? 1 : 0) + (intro ? 2 : 0) + (false ? 4 : 0);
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
        run = (Lab) s.run;
        mother = s.mother;

        intro = s.intro;
        seenPhase = run.phase;
        savedAs = fingerprint();
        paused = !mother;
    }

    boolean canUndo() {
        return undoSnap != null && !run.undoUsed && !run.boss() && playing();
    }

    void undo() {
        Save s = Save.decode(undoSnap, Lab.class);
        undoSnap = null;
        if (s == null) return;
        run = (Lab) s.run;
        run.undoUsed = true;
        popup = 0;
        saveNow();
        savedAs = fingerprint();
        fx.sound(Feedback.ROTATE);
    }

    void restart() {
        run = new Lab(new Rng(new Random().nextLong()));
        undoSnap = null;
        viewing = false;
        paused = intro = false;
        mother = true;
        upgrade = -1;
        target = null;
        ptr = -1;
        phaseMs = 0;
        seenPhase = Lab.PLAY;
        popup = 0;
    }

    void pause() {
        saveNow();
        abandonArmed = false;
        if (run.phase == Lab.PLAY || run.phase == Lab.REWARD) paused = true;
        ptr = -1;
    }

    void back() {
        if (run.phase == Lab.WON || run.phase == Lab.LOST) v.goHome();
        else if (paused) paused = false;
        else if (viewing) viewing = false;
        else if (target != null) target = null;
        else if (upgrade >= 0) upgrade = -1;
        else pause();
    }

    boolean playing() {
        return run.phase == Lab.PLAY && !paused && !intro && !mother && !viewing;
    }

    void layout() {
        float w = v.getWidth(),
            top = v.padTop,
            h = v.getHeight() - v.padTop - v.padBottom;
        u = Math.min(w / 100f, h / 185f);
        float head = 25 * u,
            foot = 45 * u;
        cell = Math.min((h - head - foot) / Lab.H, (w * .94f) / Lab.W);
        bx = (w - cell * Lab.W) / 2;
        by = top + head;
        float bottom = by + cell * Lab.H;
        float cw = (w - 16 * u) / 3;
        for (int i = 0; i < 3; i++) {
            float l = 4 * u + i * (cw + 4 * u);
            handCards[i].set(l, bottom + 2.5f * u, l + cw, bottom + 26 * u);
        }
        placeBtn.set(w / 2 - 24 * u, bottom + 29 * u, w / 2 + 24 * u, bottom + 43 * u);
        undoBtn.set(3 * u, placeBtn.top, placeBtn.left - 2 * u, placeBtn.bottom);
        piecesBtn.set(placeBtn.right + 2 * u, placeBtn.top, w - 3 * u, placeBtn.bottom);
        menuBtn.set(w - 15 * u, top + 2 * u, w - 3 * u, top + 14 * u);
        float cy = top + h * .5f;
        mainBtn.set(w / 2 - 33 * u, cy + 28 * u, w / 2 + 33 * u, cy + 45 * u);
        homeBtn.set(w / 2 - 33 * u, cy + 50 * u, w / 2 + 33 * u, cy + 67 * u);
        quitBtn.set(w / 2 - 33 * u, cy + 48 * u, w / 2 + 33 * u, cy + 62 * u);
        abandonBtn.set(w / 2 - 33 * u, cy + 65 * u, w / 2 + 33 * u, cy + 78 * u);
        assistBtn.set(w / 2 - 33 * u, cy + 80 * u, w / 2 + 33 * u, cy + 92 * u);
        for (int i = 0; i < 3; i++) {
            float y = top + (44 + i * 32) * u;
            offerCards[i].set(6 * u, y, w - 6 * u, y + 28 * u);
        }
        rerollBtn.set(6 * u, top + h - 17 * u, w / 2 - 2 * u, top + h - 3 * u);
        skipBtn.set(w / 2 + 2 * u, top + h - 17 * u, w - 6 * u, top + h - 3 * u);
        float dw = (w - 20 * u) / 4;
        for (int i = 0; i < deckCards.length; i++) {
            float l = 4 * u + (i % 4) * (dw + 4 * u),
                t = top + (38 + (i / 4) * 31) * u;
            deckCards[i].set(l, t, l + dw, t + 28 * u);
        }
        if (target != null) {
            edCell = Math.min((w - 8 * u) / (target.width() + 2), (90 * u) / (target.height() + 2));
            edCell = Math.min(edCell, 22 * u);
            edX = (w - edCell * target.width()) / 2;
            edY = top + 48 * u + (92 * u - edCell * target.height()) / 2;
        }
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
        } else if (a == MotionEvent.ACTION_MOVE && ptr >= 0) {
            int i = e.findPointerIndex(ptr);
            if (i >= 0 && playing() && onBoard()) drag(e.getX(i), e.getY(i));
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

    boolean onBoard() {
        return downY < by + cell * Lab.H && !menuBtn.contains(downX, downY);
    }

    boolean hit(RectF b, float x, float y) {
        return b.contains(downX, downY) && b.contains(x, y);
    }

    void release(float x, float y) {
        if (paused) {
            if (hit(mainBtn, x, y)) paused = false;
            else if (hit(quitBtn, x, y)) {
                saveNow();
                v.goHome();
            } else if (hit(abandonBtn, x, y)) {
                if (!abandonArmed) {
                    abandonArmed = true;
                    return;
                }
                slot.clear();
                v.prefs
                    .edit()
                    .putInt(SAVE + "_floor", 0)
                    .apply();
                v.goHome();
            } else if (hit(assistBtn, x, y)) {
                assist = !assist;
                v.prefs.edit().putBoolean("assist", assist).apply();
            }
            return;
        }
        if (run.phase == Lab.WON || run.phase == Lab.LOST) {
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
                phaseMs = 0;
                fx.sound(Feedback.CLEAR);
            }
            return;
        }
        if (intro) {
            if (phaseMs > 700 && hit(mainBtn, x, y)) intro = false;
            return;
        }
        if (run.phase == Lab.REWARD) {
            if (phaseMs > 700) rewardTap(x, y);
            return;
        }
        if (viewing) {
            viewing = false;
            return;
        }
        if (hit(piecesBtn, x, y)) {
            viewing = true;
            return;
        }
        if (!run.boss() && undoBtn.contains(downX, downY)) {
            if (undoBtn.contains(x, y) && canUndo()) undo();
            return;
        }
        for (int i = 0; i < run.hand.size(); i++) if (hit(handCards[i], x, y)) {
            if (run.select(i)) fx.sound(Feedback.ROTATE);
            return;
        }
        if (!run.boss() && placeBtn.contains(downX, downY)) {
            if (placeBtn.contains(x, y)) place();
            return;
        }
        if (!onBoard()) return;
        long t = SystemClock.uptimeMillis() - downTime;
        boolean flick =
            run.boss() && t < 250 && y - downY > 1.5f * cell && y - downY > 2 * Math.abs(x - downX);
        if (flick) place();
        else {
            drag(x, y);
            if (axis == 0 && t < 400 && run.rotate()) fx.sound(Feedback.ROTATE);
        }
    }

    void place() {
        undoSnap = run.undoUsed || run.boss() ? null : new Save(run, false, false, false).encode();
        run.place();
        if (run.phase != Lab.PLAY) undoSnap = null;
        Lab.Result res = run.last;
        if (res != null && res.lines > 0) {
            boolean big = res.lines >= 4 || res.blown > 0;
            fx.sound(big ? Feedback.TETRIS : Feedback.CLEAR);
            fx.vibrate(big ? 120 : 50);
            popText = res.points + " \u00d7 " + res.mult + " = " + res.total();
            popup = 1;
        } else {
            fx.sound(Feedback.DROP);
            fx.vibrate(20);
        }
    }

    void startedFloor() {
        upgrade = -1;
        target = null;
        phaseMs = 0;
        intro = run.boss();
    }

    void rewardTap(float x, float y) {
        if (upgrade < 0) {
            for (int i = 0; i < 3; i++) if (hit(offerCards[i], x, y)) {
                upgrade = run.offers[i];
                fx.sound(Feedback.ROTATE);
                return;
            }
            if (hit(rerollBtn, x, y)) {
                if (run.reroll()) fx.sound(Feedback.ROTATE);
            } else if (hit(skipBtn, x, y)) {
                run.nextFloor();
                startedFloor();
            }
            return;
        }
        if (hit(skipBtn, x, y)) {
            if (target != null) target = null;
            else upgrade = -1;
            return;
        }
        if (target == null) {
            for (int i = 0; i < run.deck.size(); i++) if (hit(deckCards[i], x, y)) {
                Lab.Piece pc = run.deck.get(i);
                if (run.canUse(upgrade, pc)) {
                    target = pc;
                    fx.sound(Feedback.ROTATE);
                }
                return;
            }
            return;
        }
        int cx = (int) Math.floor((x - edX) / edCell),
            cy = (int) Math.floor((y - edY) / edCell);
        if (run.apply(upgrade, target, cx, cy)) {
            fx.sound(Feedback.CLEAR);
            fx.vibrate(60);
            startedFloor();
        }
    }

    /** With no gravity the piece follows your finger both ways, so it can tuck under overhangs. */
    void freeDrag(float x, float y) {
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
                run.move(d);
                anchorX += d * step;
                anchorY = y;
            } else if (Math.abs(dy) >= cell * 1.1f && Math.abs(dy) > Math.abs(dx)) {
                if (dy > 0) run.softDrop();
                else run.lift();
                anchorY += dy > 0 ? cell : -cell;
                anchorX = x;
            } else return;
        }
    }

    void drag(float x, float y) {
        if (!run.boss()) {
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
                run.move(d);
                anchorX += d * step;
            }
        } else if (run.boss()) {
            if (SystemClock.uptimeMillis() - downTime < 250) return;
            if (y < anchorY) anchorY = y;
            while (y - anchorY >= cell) {
                run.softDrop();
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
        if (playing()) run.tick(ms);
        if (run.phase != seenPhase) {
            seenPhase = run.phase;
            phaseMs = 0;
            ptr = -1;
            if (run.phase == Lab.LOST) fx.sound(Feedback.OVER);
            if (run.phase == Lab.WON) fx.sound(Feedback.FANFARE);
        }
        float speed = 1;
        int track = Feedback.KOROBEINIKI;
        if (run.boss()) {
            track = Feedback.GRIEG;
            speed = 1 + .3f * (1 - run.hp / (float) run.maxHp());
        }
        fx.muffle(paused);
        fx.music(track, !intro && (run.phase == Lab.PLAY || run.phase == Lab.REWARD), speed);
    }

    void text(Canvas c, String s, float x, float y, float size, int color) {
        v.text(c, s, x, y, size, color);
    }

    void button(Canvas c, RectF b, String label, int fill, int color) {
        p.setColor(fill);
        c.drawRoundRect(b, 5 * u, 5 * u, p);
        text(c, label, b.centerX(), b.centerY() + 2.1f * u, 5.4f * u, color);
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

    void block(Canvas c, float x, float y, float size, int color, int socket) {
        float s = size * .06f;
        p.setColor(color);
        r.set(x + s, y + s, x + size - s, y + size - s);
        c.drawRoundRect(r, size * .18f, size * .18f, p);
        if (socket > 0 && color >>> 24 > 0x80) text(
            c,
            ICON[socket - 1],
            x + size / 2,
            y + size * .78f,
            size * .68f,
            0xffffffff
        );
    }

    void piece(Canvas c, Lab.Piece pc, float cx, float cy, float size) {
        float ox = cx - (pc.width() * size) / 2,
            oy = cy - (pc.height() * size) / 2;
        for (Lab.Cell q : pc.cells)
            block(c, ox + q.x * size, oy + q.y * size, size, GameView.COL[pc.color - 1], q.socket);
    }

    void dim(Canvas c, int color) {
        p.setColor(color);
        r.set(0, 0, v.getWidth(), v.getHeight());
        c.drawRect(r, p);
    }

    void draw(Canvas c, float dt) {
        layout();
        float w = v.getWidth();
        c.drawColor(run.boss() ? 0xff160b12 : 0xff0b0f19);
        if (run.phase == Lab.REWARD) drawReward(c);
        else drawBoard(c, dt);
        if (run.phase != Lab.WON && run.phase != Lab.LOST) {
            p.setColor(0xff1e293b);
            c.drawRoundRect(menuBtn, 3 * u, 3 * u, p);
            text(c, "II", menuBtn.centerX(), menuBtn.centerY() + 2 * u, 5.4f * u, 0xffe2e8f0);
        }
        if (mother && !paused) drawMother(c);
        if (intro && !paused) {
            dim(c, 0xe60b0f19);
            float y = mainBtn.top;
            text(c, "THE LANDLORD", w / 2, y - 52 * u, 10 * u, 0xfff87171);
            text(c, "\"Sorry to bother you. Is he in?\"", w / 2, y - 35 * u, 4.8f * u, 0xffe2e8f0);
            text(c, "Bring whatever you've built.", w / 2, y - 14 * u, 4.2f * u, 0xff94a3b8);
            button(c, mainBtn, "Fight", 0xff991b1b, 0xffffffff);
        }
        if (run.phase == Lab.WON || run.phase == Lab.LOST) drawEnd(c);
        if (viewing && !paused && run.phase == Lab.PLAY) drawPieces(c);
        if (brokenMs > 0) {
            float mid = v.getWidth() / 2f;
            text(
                c,
                "Sorry, we couldn't load your saved run.",
                mid,
                v.padTop + 10 * u,
                3.8f * u,
                0xfffca5a5
            );
        }
        if (paused) {
            dim(c, 0xe60b0f19);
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

    void drawPieces(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        dim(c, 0xf20b0f19);
        text(c, "YOUR PIECES", w / 2, t + 22 * u, 8 * u, 0xffffffff);
        text(c, "Tap anywhere to go back", w / 2, t + 32 * u, 3.6f * u, 0xff94a3b8);
        for (int i = 0; i < run.deck.size(); i++) {
            Lab.Piece pc = run.deck.get(i);
            RectF b = deckCards[i];
            boolean held = run.hand.contains(pc),
                coming = run.draw.contains(pc);
            p.setColor(held ? 0xff1e1b4b : coming ? 0xff151c2e : 0xff0f1420);
            c.drawRoundRect(b, 4 * u, 4 * u, p);
            piece(
                c,
                pc,
                b.centerX(),
                b.centerY() - 2 * u,
                Math.min(4.6f * u, (17 * u) / Math.max(pc.width(), pc.height()))
            );
            text(
                c,
                held ? "in hand" : coming ? "coming" : "used",
                b.centerX(),
                b.bottom - 2.2f * u,
                2.8f * u,
                held ? 0xff4ade80 : coming ? 0xfffacc15 : 0xff64748b
            );
        }
    }

    void drawBoard(Canvas c, float dt) {
        float w = v.getWidth(),
            t = v.padTop;
        if (run.boss()) {
            text(
                c,
                run.angry ? "THE LANDLORD (ANGRY)" : "THE LANDLORD",
                w * .43f,
                t + 7 * u,
                4.4f * u,
                0xfff87171
            );
            bar(c, 6 * u, t + 10 * u, w * .8f, 5 * u, run.hp / (float) run.maxHp(), 0xffef4444);
            text(c, run.hp + " HP", w * .43f, t + 14 * u, 3.5f * u, 0xffffffff);
            text(
                c,
                "rent due in " + (run.rentMs + 999) / 1000 + "s",
                w * .43f,
                t + 22 * u,
                3.6f * u,
                0xfffacc15
            );
        } else {
            text(
                c,
                "FLOOR " +
                    (run.floor + 1) +
                    " OF " +
                    run.floors() +
                    "   \u00b7   " +
                    run.piecesLeft +
                    " left",
                w * .43f,
                t + 6.5f * u,
                3.8f * u,
                run.piecesLeft <= 5 ? 0xfff87171 : 0xff94a3b8
            );
            text(c, run.score + " / " + run.target(), w * .43f, t + 17 * u, 8 * u, 0xffffffff);
            bar(
                c,
                6 * u,
                t + 20 * u,
                w * .8f,
                2.5f * u,
                run.score / (float) run.target(),
                0xff4ade80
            );
        }
        p.setColor(0xa0111827);
        r.set(bx, by, bx + cell * Lab.W, by + cell * Lab.H);
        c.drawRect(r, p);
        p.setColor(0x30475569);
        for (int y = 0; y < Lab.H; y++) for (int x = 0; x < Lab.W; x++) c.drawCircle(
            bx + (x + .5f) * cell,
            by + (y + .5f) * cell,
            cell * .06f,
            p
        );
        for (int y = 0; y < Lab.H; y++) for (int x = 0; x < Lab.W; x++) {
            int val = run.board[y][x];
            if (val != 0) block(
                c,
                bx + x * cell,
                by + y * cell,
                cell,
                val == Lab.GARBAGE ? 0xff64748b : GameView.COL[val - 1],
                run.sock[y][x]
            );
        }
        if (run.phase == Lab.PLAY) {
            Lab.Piece pc = run.piece();
            int gy = run.ghostY(),
                col = GameView.COL[pc.color - 1];
            int alpha = run.boss() ? 0x38000000 : 0x70000000;
            for (Lab.Cell q : pc.turned(run.rot)) {
                block(
                    c,
                    bx + (run.px + q.x) * cell,
                    by + (gy + q.y) * cell,
                    cell,
                    (col & 0xffffff) | alpha,
                    0
                );
                block(
                    c,
                    bx + (run.px + q.x) * cell,
                    by + (run.py + q.y) * cell,
                    cell,
                    col,
                    q.socket
                );
            }
            for (int i = 0; i < run.hand.size(); i++) {
                RectF b = handCards[i];
                if (i == run.sel) {
                    p.setColor(0xff6366f1);
                    r.set(b.left - .8f * u, b.top - .8f * u, b.right + .8f * u, b.bottom + .8f * u);
                    c.drawRoundRect(r, 4.5f * u, 4.5f * u, p);
                }
                p.setColor(0xff151c2e);
                c.drawRoundRect(b, 4 * u, 4 * u, p);
                Lab.Piece hp = run.hand.get(i);
                float size = Math.min(5.5f * u, (20 * u) / Math.max(hp.width(), hp.height()));
                piece(c, hp, b.centerX(), b.centerY(), size);
            }
            if (run.boss()) text(
                c,
                "flick down to drop",
                w / 2,
                placeBtn.centerY() + u,
                3.3f * u,
                0xff64748b
            );
            else {
                button(c, placeBtn, "PLACE", 0xff4338ca, 0xffffffff);
                button(
                    c,
                    undoBtn,
                    run.undoUsed ? "Used" : "Undo",
                    0xff151c2e,
                    canUndo() ? 0xffe2e8f0 : 0xff475569
                );
            }
            button(c, piecesBtn, "Pieces", 0xff151c2e, 0xffe2e8f0);
        }
        if (assist && playing() && popup == 0) {
            Lab.Result pv = run.preview();
            String label = "No points here";
            if (pv != null && pv.lines > 0) {
                label = pv.points + " \u00d7 " + pv.mult + " = " + pv.total();
                if (pv.blown > 0) label += "   (blows up " + pv.blown + ")";
            }
            p.setColor(0xd0000000);
            r.set(
                bx + 2 * u,
                by + cell * 5.3f,
                bx + cell * Lab.W - 2 * u,
                by + cell * 5.3f + 9 * u
            );
            c.drawRoundRect(r, 4.5f * u, 4.5f * u, p);
            text(
                c,
                label,
                w / 2,
                by + cell * 5.3f + 6.1f * u,
                3.9f * u,
                pv != null && pv.lines > 0 ? 0xff4ade80 : 0xff94a3b8
            );
        }
        if (popup > 0) {
            int al = (int) (255 * Math.min(1, popup * 2.5f)) << 24;
            text(c, popText, w / 2, by + cell * (6 + 2 * popup), 9 * u, al | 0xfacc15);
            if (!paused) popup = Math.max(0, popup - dt * .7f);
        }
    }

    void drawReward(Canvas c) {
        float w = v.getWidth(),
            t = v.padTop;
        if (upgrade < 0) {
            text(c, "FLOOR CLEARED", w / 2, t + 22 * u, 8.5f * u, 0xff4ade80);
            text(c, "Pick an upgrade", w / 2, t + 32.5f * u, 4.2f * u, 0xff94a3b8);
            text(c, run.nextUp(), w / 2, t + 39.5f * u, 3.3f * u, 0xfff87171);
            for (int i = 0; i < 3; i++) {
                RectF b = offerCards[i];
                int id = run.offers[i];
                p.setColor(0xff1e1b4b);
                c.drawRoundRect(b, 5 * u, 5 * u, p);
                text(c, ICON[id], b.centerX(), b.top + 11.5f * u, 9 * u, 0xffffffff);
                text(c, Lab.NAME[id], b.centerX(), b.top + 19.5f * u, 5.2f * u, 0xffffffff);
                text(c, Lab.DESC[id], b.centerX(), b.top + 25 * u, 3 * u, 0xff94a3b8);
            }
            text(c, run.coins + " coins", w / 2, rerollBtn.top - 4 * u, 4 * u, 0xfffacc15);
            button(
                c,
                rerollBtn,
                "Reroll  " + Lab.REROLL,
                0xff1e293b,
                run.coins >= Lab.REROLL ? 0xffe2e8f0 : 0xff64748b
            );
            button(c, skipBtn, "Skip", 0xff1e293b, 0xffe2e8f0);
            return;
        }
        text(c, ICON[upgrade] + " " + Lab.NAME[upgrade], w / 2, t + 22 * u, 7 * u, 0xffffffff);
        if (target == null) {
            text(
                c,
                upgrade == Lab.COPY ? "Which piece do you want two of?" : "Which piece?",
                w / 2,
                t + 32 * u,
                4.2f * u,
                0xff94a3b8
            );
            for (int i = 0; i < run.deck.size(); i++) {
                Lab.Piece pc = run.deck.get(i);
                RectF b = deckCards[i];
                boolean ok = run.canUse(upgrade, pc);
                p.setColor(ok ? 0xff151c2e : 0xff0f1420);
                c.drawRoundRect(b, 4 * u, 4 * u, p);
                piece(
                    c,
                    pc,
                    b.centerX(),
                    b.centerY(),
                    Math.min(5 * u, (18 * u) / Math.max(pc.width(), pc.height()))
                );
            }
        } else {
            String ask =
                upgrade < Lab.SAW
                    ? "Tap the square to put it on"
                    : upgrade == Lab.SAW
                      ? "Tap the square to cut off"
                      : upgrade == Lab.GLUE
                        ? "Tap a + to add a square there"
                        : "Tap the piece to copy it";
            text(c, ask, w / 2, t + 32 * u, 4.2f * u, 0xff94a3b8);
            if (upgrade == Lab.GLUE) for (int y = -1; y <= target.height(); y++) for (
                int x = -1;
                x <= target.width();
                x++
            ) {
                boolean on = false,
                    touching = false;
                for (Lab.Cell q : target.cells) {
                    if (q.x == x && q.y == y) on = true;
                    if (Math.abs(q.x - x) + Math.abs(q.y - y) == 1) touching = true;
                }
                if (on || !touching) continue;
                block(c, edX + x * edCell, edY + y * edCell, edCell, 0xff1e293b, 0);
                text(
                    c,
                    "+",
                    edX + (x + .5f) * edCell,
                    edY + (y + .68f) * edCell,
                    edCell * .55f,
                    0xff4ade80
                );
            }
            for (Lab.Cell q : target.cells)
                block(
                    c,
                    edX + q.x * edCell,
                    edY + q.y * edCell,
                    edCell,
                    GameView.COL[target.color - 1],
                    q.socket
                );
            text(c, Lab.DESC[upgrade], w / 2, skipBtn.top - 8 * u, 3.4f * u, 0xff94a3b8);
        }
        button(c, skipBtn, "Back", 0xff1e293b, 0xffe2e8f0);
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
                Mother.LAB[i],
                b.centerX(),
                b.top + 19.5f * u,
                3.5f * u,
                i == 2 ? 0xfff87171 : 0xfffacc15
            );
        }
    }

    void drawEnd(Canvas c) {
        float w = v.getWidth();
        dim(c, phaseMs < 600 ? 0x80000000 : 0xd90b0f19);
        if (phaseMs < 600) return;
        float y = mainBtn.top;
        if (run.phase == Lab.WON) {
            text(c, "THE LANDLORD", w / 2, y - 62 * u, 6 * u, 0xff94a3b8);
            text(c, "\"...could you ask him", w / 2, y - 45 * u, 5.6f * u, 0xffffffff);
            text(c, "to turn it down?\"", w / 2, y - 37 * u, 5.6f * u, 0xffffffff);
            text(c, "You beat the Lab", w / 2, y - 14 * u, 5 * u, 0xff4ade80);
        } else {
            text(c, "RUN OVER", w / 2, y - 52 * u, 13 * u, 0xffffffff);
            text(c, run.lostWhy, w / 2, y - 36 * u, 4.6f * u, 0xfff87171);
            text(
                c,
                run.boss()
                    ? "He had " + run.hp + " HP left"
                    : "Floor " + (run.floor + 1) + ":  " + run.score + " / " + run.target(),
                w / 2,
                y - 22 * u,
                5 * u,
                0xff94a3b8
            );
        }
        if (phaseMs < 900) return;
        button(c, mainBtn, "Go again", 0xff4338ca, 0xffffffff);
        button(c, homeBtn, "Home", 0xff1e293b, 0xffe2e8f0);
    }
}
