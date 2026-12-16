package com.blocks.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;

public class GameView extends View {
    final Game g = new Game();
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    static final int[] COL = {0xff22d3ee,0xfffacc15,0xffc084fc,0xff4ade80,0xfff87171,0xff60a5fa,0xfffb923c};
    final RectF pauseBtn = new RectF();
    boolean paused, started;
    int ptr = -1, axis, gesturePiece, best;
    float downX, downY, anchorX, anchorY;
    long last, downTime;
    float cell, bx, by, u;
    int padTop, padBottom;
    SharedPreferences prefs;

    public GameView(Context c) {
        super(c);
        prefs = c.getSharedPreferences("blocks", 0);
        best = prefs.getInt("best", 0);
        setKeepScreenOn(true);
    }

    public void pause() { if (started && !g.over) paused = true; ptr = -1; save(); }
    void save() {
        if (g.score > best) { best = g.score; prefs.edit().putInt("best", best).apply(); }
    }

    void layout() {
        float w = getWidth(), h = getHeight() - padTop - padBottom;
        u = Math.min(w / 100f, h / 185f);
        float controls = 12 * u, top = 22 * u;
        cell = Math.min((h - controls - top) / Game.H, w * 0.94f / Game.W);
        bx = (w - cell * Game.W) / 2; by = padTop + top;
        pauseBtn.set(w - 17 * u, padTop + 3 * u, w - 3 * u, padTop + 19 * u);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(), idx = e.getActionIndex();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            if (ptr >= 0 && a == MotionEvent.ACTION_POINTER_DOWN) return true;
            float x = e.getX(idx), y = e.getY(idx);
            ptr = -1;
            if (!started || g.over || paused) {
                if (g.over) g.reset();
                started = true; paused = false; return true;
            }
            if (pauseBtn.contains(x, y)) { pause(); return true; }
            ptr = e.getPointerId(idx);
            downX = anchorX = x; downY = anchorY = y; axis = 0;
            downTime = SystemClock.uptimeMillis(); gesturePiece = g.pieces;
        } else if (a == MotionEvent.ACTION_MOVE && ptr >= 0) {
            int i = e.findPointerIndex(ptr);
            if (i >= 0) drag(e.getX(i), e.getY(i));
        } else if (a == MotionEvent.ACTION_CANCEL) {
            ptr = -1;
        } else if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP)
                && ptr >= 0 && e.getPointerId(idx) == ptr) {
            float x = e.getX(idx), y = e.getY(idx);
            long t = SystemClock.uptimeMillis() - downTime;
            boolean flick = t < 250 && y - downY > 1.5f * cell && y - downY > 2 * Math.abs(x - downX);
            if (!flick) drag(x, y);
            if (g.pieces == gesturePiece && !paused && !g.over) {
                if (flick) { g.hardDrop(); buzz(); }
                else if (axis == 0 && t < 400) { g.rotate(); buzz(); }
            }
            ptr = -1;
        }
        return true;
    }

    void buzz() { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); }

    void drag(float x, float y) {
        if (g.pieces != gesturePiece || paused || g.over) return;
        if (axis == 0) {
            float dx = Math.abs(x - downX), dy = Math.abs(y - downY);
            if (Math.max(dx, dy) < cell * .4f) return;
            axis = dx > dy ? 1 : 2;
        }
        if (axis == 1) {
            float step = cell * .9f;
            while (Math.abs(x - anchorX) >= step) {
                int d = x > anchorX ? 1 : -1;
                g.move(d); anchorX += d * step;
            }
        } else {
            // hold off briefly so a flick isn't treated as a soft drop
            if (SystemClock.uptimeMillis() - downTime < 250) return;
            if (y < anchorY) anchorY = y;
            while (y - anchorY >= cell) { g.softDrop(); anchorY += cell; }
        }
    }

    void block(Canvas c, int x, int y, int color, boolean ghost) {
        float s = cell * .06f;
        r.set(bx + x * cell + s, by + y * cell + s, bx + (x + 1) * cell - s, by + (y + 1) * cell - s);
        p.setColor(ghost ? (color & 0xffffff) | 0x38000000 : color);
        c.drawRoundRect(r, cell * .18f, cell * .18f, p);
        if (!ghost) {
            p.setColor(0x40ffffff);
            r.set(r.left + s, r.top + s, r.right - s, r.top + cell * .25f);
            c.drawRoundRect(r, cell * .12f, cell * .12f, p);
        }
    }

    void text(Canvas c, String s, float x, float y, float size, int color) {
        p.setColor(color); p.setTextSize(size); p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        c.drawText(s, x, y, p);
    }

    @Override protected void onDraw(Canvas c) {
        layout();
        long now = SystemClock.uptimeMillis();
        long dt = Math.min(50, now - last); last = now;
        if (started && !paused && !g.over) {
            g.tick(dt);
            if (g.over) save();
        }
        float w = getWidth();
        c.drawColor(0xff0b0f19);
        p.setColor(0xff151c2e);
        r.set(bx, by, bx + cell * Game.W, by + cell * Game.H);
        c.drawRect(r, p);
        p.setColor(0xff1e293b);
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++)
            c.drawCircle(bx + (x + .5f) * cell, by + (y + .5f) * cell, cell * .06f, p);
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++)
            if (g.board[y][x] != 0) block(c, x, y, COL[g.board[y][x] - 1], false);
        if (!g.over) {
            int gy = g.ghostY();
            for (int[] q : Game.cells(g.type, g.rot)) block(c, g.px + q[0], gy + q[1], COL[g.type], true);
            for (int[] q : Game.cells(g.type, g.rot)) block(c, g.px + q[0], g.py + q[1], COL[g.type], false);
        }
        float t = padTop;
        text(c, "SCORE", 14 * u, t + 8 * u, 4 * u, 0xff94a3b8);
        text(c, "" + g.score, 14 * u, t + 17 * u, 7 * u, 0xffffffff);
        text(c, "LEVEL", 37 * u, t + 8 * u, 4 * u, 0xff94a3b8);
        text(c, "" + g.level, 37 * u, t + 17 * u, 7 * u, 0xffffffff);
        text(c, "NEXT", 61 * u, t + 6 * u, 4 * u, 0xff94a3b8);
        float ns = 3.6f * u;
        for (int[] q : Game.cells(g.next, 0)) {
            float ox = 61 * u - (g.next < 2 ? 2 : 1.5f) * ns, oy = t + (g.next == 0 ? 6.5f : 9) * u;
            p.setColor(COL[g.next]);
            r.set(ox + q[0] * ns + 2, oy + q[1] * ns + 2, ox + (q[0] + 1) * ns - 2, oy + (q[1] + 1) * ns - 2);
            c.drawRoundRect(r, ns * .2f, ns * .2f, p);
        }
        p.setColor(0xff1e293b);
        c.drawRoundRect(pauseBtn, 3 * u, 3 * u, p);
        text(c, "II", pauseBtn.centerX(), pauseBtn.centerY() + 2.2f * u, 6 * u, 0xffe2e8f0);
        text(c, "tap: rotate   drag: move   flick down: drop", w / 2, by + cell * Game.H + 7.5f * u, 3.6f * u, 0xff64748b);
        if (!started || paused || g.over) {
            p.setColor(0xcc0b0f19);
            r.set(0, 0, w, getHeight());
            c.drawRect(r, p);
            float cy = getHeight() * .4f;
            text(c, g.over ? "GAME OVER" : paused ? "PAUSED" : "BLOCKS", w / 2, cy, 15 * u, 0xffffffff);
            if (g.over) text(c, "Score " + g.score, w / 2, cy + 16 * u, 8 * u, 0xfffacc15);
            text(c, "Best " + best, w / 2, cy + 29 * u, 6 * u, 0xff94a3b8);
            text(c, g.over ? "Tap to play again" : paused ? "Tap to resume" : "Tap to play", w / 2, cy + 48 * u, 6 * u, 0xff22d3ee);
        }
        postInvalidateOnAnimation();
    }
}
