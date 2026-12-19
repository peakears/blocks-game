package com.blocks.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.util.*;

public class GameView extends View {

    static final int CLASSIC = 0,
        SPRINT = 1,
        BLITZ = 2,
        PARTY = 3,
        TOWER = 4,
        MODES = 4;
    static final String[] NAME = { "CLASSIC", "SPRINT", "BLITZ", "PARTY", "TOWER" };
    TowerScreen tower;
    LabScreen lab;
    final RectF labBtn = new RectF(),
        titleArea = new RectF();
    // dev features are unlocked by tapping the title, like Android's developer options
    static final int DEV_TAPS = 7;
    boolean dev;
    int titleTaps;
    long lastTitleTap, devToast;
    final RectF towerBtn = new RectF();
    static final String[] DESC = {
        "Survive as long as you can",
        "Clear 40 lines, fast",
        "Top score in 2 minutes",
        "Powerups. Some are traps",
        "Roguelike prototype",
    };
    static final String[] KEY = { "best", "best_sprint", "best_blitz", "best_party", "best_tower" };
    static final int SPRINT_LINES = 40;
    static final long BLITZ_MS = 120000;
    static final int[] COL = {
        0xff22d3ee, 0xfffacc15, 0xffc084fc, 0xff4ade80, 0xfff87171, 0xff60a5fa, 0xfffb923c,
    };
    static final int[] BG = {
        0x0b0f19, 0x0a1420, 0x0a1a1a, 0x101a0d, 0x1c170a, 0x1f0f0b, 0x1e0b16, 0x160b22,
    };

    final Game g = new Game();
    final Feedback fx;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    final RectF pauseBtn = new RectF(),
        playBtn = new RectF(),
        soundBtn = new RectF(),
        musicBtn = new RectF(),
        vibeBtn = new RectF();
    final RectF mainBtn = new RectF(),
        homeBtn = new RectF();
    final Random rng = new Random();
    final ArrayList<float[]> parts = new ArrayList<float[]>(); // x, y, vx, vy, life, color bits

    boolean home = true,
        paused,
        finished,
        won,
        newBest,
        sound,
        vibration,
        music,
        danger;
    // game over sequence timings, in ms since the game ended
    static final long OVERLAY_AT = 800,
        COUNT_FROM = 1100,
        COUNT_TO = 2200,
        BUTTONS_AT = 1500;
    final ArrayList<float[]> debris = new ArrayList<float[]>(); // x, y, vx, vy, color bits
    final ArrayList<float[]> confetti = new ArrayList<float[]>();
    long endMs;
    boolean celebrated;
    String[] award;
    // achievements and themes
    static final int HOME = 0,
        TROPHIES = 1,
        THEMES = 2,
        JUKEBOX = 3;
    int musicVol, soundVol;
    boolean volumeOpen;
    String version = "";
    final RectF[] volBtns = new RectF[10];
    int notes,
        song,
        songArmed = -1,
        homeSong,
        day;
    boolean homeTab = true;
    final RectF homeTabBtn = new RectF(),
        gameTabBtn = new RectF();
    final boolean[] ownsSong = new boolean[Notes.SONG.length];
    final RectF jukeBtn = new RectF();
    final RectF[] songCards = new RectF[Notes.SONG.length];
    int page, theme;
    int gold, gameGold, month;
    boolean ownsChristmas, ownsNewYear;
    int buyArmed = -1;
    float snowT;
    final RectF keepBtn = new RectF(),
        keepNyBtn = new RectF();
    final int[] stats = new int[Achievements.KEY.length];
    int[] counted = new int[Achievements.KEY.length];
    final ArrayList<String> unlocks = new ArrayList<String>();
    final RectF trophyBtn = new RectF(),
        themeBtn = new RectF(),
        backBtn = new RectF();
    final RectF[] themeCards = new RectF[Achievements.THEMES.length];
    long countdown, goFlash, heartbeat, rewind;
    static final long REWIND_ANIM_MS = 1800;
    int mode,
        ptr = -1,
        axis,
        gesturePiece;
    float downX, downY, anchorX, anchorY, slide;
    long last, downTime, elapsed, endedAt;
    float cell,
        bx,
        by,
        u,
        bgR = 0x0b,
        bgG = 0x0f,
        bgB = 0x19;
    float shake, flash, trail, popup, shownScore;
    String popText = "",
        popSub = "";
    int padTop, padBottom;
    SharedPreferences prefs;

    public GameView(Context c, Feedback fx) {
        super(c);
        this.fx = fx;
        prefs = c.getSharedPreferences("blocks", 0);
        soundVol = prefs.getInt("sound_vol", prefs.getBoolean("sound", true) ? 100 : 0);
        for (int i = 0; i < volBtns.length; i++) volBtns[i] = new RectF();
        vibration = prefs.getBoolean("vibration", true);
        musicVol = prefs.getInt("music_vol", prefs.getBoolean("music", true) ? 100 : 0);
        mode = prefs.getInt("mode", 0);
        if (mode < 0 || mode >= MODES) mode = CLASSIC;
        for (int i = 0; i < stats.length; i++) stats[i] = prefs.getInt(Achievements.KEY[i], 0);
        gold = prefs.getInt("gold", 0);
        dev = prefs.getBoolean("dev", false);
        ownsChristmas = prefs.getBoolean("own_christmas", false);
        ownsNewYear = prefs.getBoolean("own_newyear", false);
        notes = prefs.getInt("notes", 0);
        for (int i = 0; i < ownsSong.length; i++) ownsSong[i] =
            Notes.free(i) || prefs.getBoolean("own_song_" + i, false);
        homeSong = prefs.getInt("home_song", Notes.CLIMB);
        if (homeSong < 0 || homeSong >= ownsSong.length || !ownsSong[homeSong]) homeSong =
            Notes.CLIMB;
        song = prefs.getInt("song", 0);
        if (song < 0 || song >= ownsSong.length || !ownsSong[song]) song = 0;
        for (int i = 0; i < songCards.length; i++) songCards[i] = new RectF();
        month = Calendar.getInstance().get(Calendar.MONTH);
        day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        theme = prefs.getInt("theme", 0);
        if (theme < 0 || theme >= themeCards.length || !available(theme)) theme = 0;
        for (int i = 0; i < themeCards.length; i++) themeCards[i] = new RectF();
    }

    void titleTap() {
        long now = SystemClock.uptimeMillis();
        // taps have to come in one quick run
        if (now - lastTitleTap > 1500) titleTaps = 0;
        lastTitleTap = now;
        if (++titleTaps < DEV_TAPS) return;
        titleTaps = 0;
        dev = !dev;
        devToast = now + 2500;
        prefs.edit().putBoolean("dev", dev).apply();
        fx.sound(Feedback.FANFARE);
        fx.vibrate(120);
    }

    void startLab() {
        lab = new LabScreen(this, fx);
        lab.resumeSaved();
        home = paused = finished = false;
        ptr = -1;
        setKeepScreenOn(true);
    }

    void startTower() {
        tower = new TowerScreen(this, fx);
        tower.resumeSaved();
        home = paused = finished = false;
        ptr = -1;
        setKeepScreenOn(true);
    }

    void start() {
        if (!home) recordStats(false);
        g.party = mode == PARTY;
        g.reset();
        counted = new int[Achievements.KEY.length];
        gameGold = 0;
        unlocks.clear();
        rewind = 0;
        debris.clear();
        confetti.clear();
        home = paused = finished = won = newBest = false;
        elapsed = 0;
        countdown = 3000;
        goFlash = heartbeat = 0;
        danger = false;
        fx.sound(Feedback.BEEP);
        ptr = -1;
        parts.clear();
        shake = flash = trail = popup = 0;
        prefs.edit().putInt("mode", mode).apply();
        setKeepScreenOn(true);
    }

    boolean available(int i) {
        return Gold.available(i, stats, month, day, owns(i));
    }

    boolean owns(int i) {
        return i == Gold.CHRISTMAS ? ownsChristmas : i == Gold.NEW_YEAR && ownsNewYear;
    }

    void earnNotes(int amount) {
        if (amount <= 0) return;
        notes += amount;
        prefs.edit().putInt("notes", notes).apply();
    }

    void earn(int amount) {
        if (amount <= 0) return;
        gold += amount;
        gameGold += amount;
        prefs.edit().putInt("gold", gold).apply();
    }

    /** Folds this game's progress into the all-time stats. Safe to call more than once. */
    void recordStats(boolean gameFinished) {
        boolean[] had = new boolean[Achievements.ALL.length];
        for (int i = 0; i < had.length; i++) had[i] = Achievements.ALL[i].done(stats);
        int[] now = Achievements.of(g);
        int earned =
            Gold.PER_LINE * Math.max(0, now[Achievements.LINES] - counted[Achievements.LINES]);
        int doneBefore = Gold.achievementsDone(stats);
        Achievements.merge(stats, counted, now);
        counted = now;
        if (gameFinished) stats[Achievements.GAMES]++;
        earn(earned + Gold.PER_ACHIEVEMENT * (Gold.achievementsDone(stats) - doneBefore));
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < stats.length; i++) e.putInt(Achievements.KEY[i], stats[i]);
        e.apply();
        for (int i = 0; i < had.length; i++) {
            Achievements.Achievement a = Achievements.ALL[i];
            if (had[i] || !a.done(stats)) continue;
            unlocks.add(
                a.theme >= 0 ? Achievements.THEMES[a.theme].name + " theme unlocked!" : a.title
            );
        }
    }

    void bumpStat(int stat) {
        int doneBefore = Gold.achievementsDone(stats);
        int secretsBefore = Notes.secretsDone(stats);
        stats[stat]++;
        earnNotes(Notes.SECRET * (Notes.secretsDone(stats) - secretsBefore));
        earn(Gold.PER_ACHIEVEMENT * (Gold.achievementsDone(stats) - doneBefore));
        prefs.edit().putInt(Achievements.KEY[stat], stats[stat]).apply();
    }

    void towerReached(int floor) {
        if (floor > best(TOWER)) prefs.edit().putInt(KEY[TOWER], floor).apply();
    }

    void goHome() {
        if (!home) recordStats(false);
        page = HOME;
        month = Calendar.getInstance().get(Calendar.MONTH);
        day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        if (!available(theme)) theme = 0;
        if (tower == null && lab == null) saveBest();
        tower = null;
        lab = null;
        home = true;
        paused = false;
        ptr = -1;
        parts.clear();
        debris.clear();
        confetti.clear();
        shake = flash = trail = popup = 0;
        setKeepScreenOn(false);
    }

    public void pause() {
        if (lab != null) {
            lab.pause();
            return;
        }
        if (tower != null) {
            tower.pause();
            return;
        }
        if (!home && !finished) paused = true;
        if (!home) recordStats(false);
        ptr = -1;
        saveBest();
    }

    /** Returns true if the back press was handled. */
    public boolean back() {
        if (home && volumeOpen) {
            volumeOpen = false;
            invalidate();
            return true;
        }
        if (home && page != HOME) {
            page = HOME;
            invalidate();
            return true;
        }
        if (home) return false;
        if (lab != null) {
            lab.back();
            invalidate();
            return true;
        }
        if (tower != null) {
            tower.back();
            invalidate();
            return true;
        }
        if (finished || paused) goHome();
        else pause();
        invalidate();
        return true;
    }

    int best(int m) {
        return prefs.getInt(KEY[m], 0);
    }

    void saveBest() {
        int b = best(mode);
        if (mode == SPRINT) {
            if (finished && won && (b == 0 || elapsed < b)) {
                prefs
                    .edit()
                    .putInt(KEY[mode], (int) elapsed)
                    .apply();
                newBest = true;
            }
        } else if (g.score > b) {
            prefs.edit().putInt(KEY[mode], g.score).apply();
            newBest = true;
        }
    }

    static String time(long ms) {
        long t = ms / 100;
        return t / 600 + ":" + ((t / 10) % 60 < 10 ? "0" : "") + ((t / 10) % 60) + "." + (t % 10);
    }

    void layout() {
        float w = getWidth(),
            h = getHeight() - padTop - padBottom;
        u = Math.min(w / 100f, h / 185f);
        float controls = 12 * u,
            top = 22 * u;
        cell = Math.min((h - controls - top) / Game.H, (w * 0.94f) / Game.W);
        bx = (w - cell * Game.W) / 2;
        by = padTop + top;
        pauseBtn.set(w - 17 * u, padTop + 3 * u, w - 3 * u, padTop + 19 * u);
        float cy = padTop + h * .46f,
            o = padTop + (Math.max(0, h / u - 185) / 2) * u;
        towerBtn.set(6 * u, o + 33 * u, w - 6 * u, o + 80 * u);
        playBtn.set(w / 2 - 25 * u, o + 130 * u, w / 2 + 25 * u, o + 147 * u);
        float bottom = padTop + h;
        titleArea.set(12 * u, o + 10 * u, w - 12 * u, o + 31 * u);
        int cols = dev ? 4 : 3;
        float col = (w - (12 + 3 * (cols - 1)) * u) / cols,
            step = col + 3 * u;
        trophyBtn.set(6 * u, bottom - 31 * u, 6 * u + col, bottom - 18 * u);
        themeBtn.set(6 * u + step, bottom - 31 * u, 6 * u + step + col, bottom - 18 * u);
        jukeBtn.set(6 * u + 2 * step, bottom - 31 * u, 6 * u + 2 * step + col, bottom - 18 * u);
        if (dev) labBtn.set(6 * u + 3 * step, bottom - 31 * u, w - 6 * u, bottom - 18 * u);
        else labBtn.set(-1, -1, -1, -1);
        float third = (w - 20 * u) / 3;
        musicBtn.set(6 * u, bottom - 15 * u, 6 * u + third, bottom - 3 * u);
        soundBtn.set(10 * u + third, bottom - 15 * u, 10 * u + 2 * third, bottom - 3 * u);
        vibeBtn.set(14 * u + 2 * third, bottom - 15 * u, w - 6 * u, bottom - 3 * u);
        backBtn.set(5 * u, padTop + 9 * u, 22 * u, padTop + 25 * u);
        float cw = (w - 18 * u) / 2;
        for (int i = 0; i < themeCards.length; i++) {
            float l = 6 * u + (i % 2) * (cw + 6 * u),
                tt = padTop + (38 + (i / 2) * 36.5f) * u;
            themeCards[i].set(l, tt, l + cw, tt + 34 * u);
        }
        placeKeep(keepBtn, themeCards[Gold.CHRISTMAS]);
        placeKeep(keepNyBtn, themeCards[Gold.NEW_YEAR]);
        for (int i = 0; i < songCards.length; i++) songCards[i].set(
            6 * u,
            padTop + (53 + i * 22) * u,
            w - 6 * u,
            padTop + (73 + i * 22) * u
        );
        homeTabBtn.set(6 * u, padTop + 40 * u, w / 2 - u, padTop + 49.5f * u);
        gameTabBtn.set(w / 2 + u, padTop + 40 * u, w - 6 * u, padTop + 49.5f * u);

        float drop = finished ? 20 * u : 0;
        mainBtn.set(w / 2 - 33 * u, cy + 24 * u + drop, w / 2 + 33 * u, cy + 42 * u + drop);
        homeBtn.set(w / 2 - 33 * u, cy + 47 * u + drop, w / 2 + 33 * u, cy + 65 * u + drop);
    }

    void select(int m) {
        m = (m + MODES) % MODES;
        if (m != mode) {
            slide = m == (mode + 1) % MODES ? 1 : -1;
            mode = m;
            fx.sound(Feedback.ROTATE);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (lab != null && !home) {
            lab.touch(e);
            return true;
        }
        if (tower != null && !home) {
            tower.touch(e);
            return true;
        }
        int a = e.getActionMasked(),
            idx = e.getActionIndex();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            if (ptr >= 0 && a == MotionEvent.ACTION_POINTER_DOWN) return true;
            float x = e.getX(idx),
                y = e.getY(idx);
            ptr = -1;
            if (home) {
                ptr = e.getPointerId(idx);
                downX = x;
                downY = scrollY = y;
                scrollVel = 0;
                downTime = SystemClock.uptimeMillis();
                return true;
            }
            if (finished) {
                if (endMs < BUTTONS_AT) return true;
                if (mainBtn.contains(x, y)) start();
                else if (homeBtn.contains(x, y)) goHome();
                return true;
            }
            if (paused) {
                if (mainBtn.contains(x, y)) paused = false;
                else if (homeBtn.contains(x, y)) goHome();
                return true;
            }
            if (pauseBtn.contains(x, y)) {
                pause();
                return true;
            }
            if (countdown > 0 || rewind > 0) return true;
            ptr = e.getPointerId(idx);
            downX = anchorX = x;
            downY = anchorY = y;
            axis = 0;
            downTime = SystemClock.uptimeMillis();
            gesturePiece = g.pieces;
        } else if (a == MotionEvent.ACTION_MOVE && ptr >= 0 && !home) {
            int i = e.findPointerIndex(ptr);
            if (i >= 0) drag(e.getX(i), e.getY(i));
        } else if (a == MotionEvent.ACTION_MOVE && ptr >= 0 && page == TROPHIES) {
            int i = e.findPointerIndex(ptr);
            if (i >= 0) {
                float y = e.getY(i);
                long now = SystemClock.uptimeMillis();
                scroll = Math.max(0, Math.min(maxScroll(), scroll + scrollY - y));
                scrollVel = ((scrollY - y) * 1000f) / Math.max(16, now - downTime);
                downTime = now;
                scrollY = y;
            }
        } else if (a == MotionEvent.ACTION_CANCEL) {
            ptr = -1;
        } else if (
            (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) &&
            ptr >= 0 &&
            e.getPointerId(idx) == ptr
        ) {
            float x = e.getX(idx),
                y = e.getY(idx);
            ptr = -1;
            if (home) {
                homeTouch(x, y);
                return true;
            }
            long t = SystemClock.uptimeMillis() - downTime;
            boolean flick =
                t < 250 && y - downY > 1.5f * cell && y - downY > 2 * Math.abs(x - downX);
            if (!flick) drag(x, y);
            if (g.pieces == gesturePiece && !paused && !finished) {
                if (flick) g.hardDrop();
                else if (axis == 0 && t < 400) g.rotate();
            }
        }
        return true;
    }

    void layoutVolume() {
        float w = getWidth(),
            cell = (w - 12 * u - 8 * u) / 5;
        for (int i = 0; i < 10; i++) {
            float l = 6 * u + (i % 5) * (cell + 2 * u),
                t = padTop + (i < 5 ? 72 : 118) * u;
            volBtns[i].set(l, t, l + cell, t + 16 * u);
        }
    }

    void volumeTap(float x, float y) {
        layoutVolume();
        for (int i = 0; i < 10; i++) if (volBtns[i].contains(x, y)) {
            int level = (i % 5) * 25;
            if (i < 5) musicVol = level;
            else soundVol = level;
            prefs
                .edit()
                .putInt(i < 5 ? "music_vol" : "sound_vol", level)
                .apply();
            if (i >= 5) fx.sound(Feedback.CLEAR);

            return;
        }
        if (y > padTop + 146 * u || y < padTop + 40 * u) volumeOpen = false;
    }

    void drawVolume(Canvas c) {
        layoutVolume();
        float w = getWidth();
        p.setColor(0xf20b0f19);
        r.set(0, 0, w, getHeight());
        c.drawRect(r, p);
        text(c, "VOLUME", w / 2, padTop + 40 * u, 9 * u, 0xffffffff);
        text(c, "Music", w / 2, padTop + 66 * u, 5 * u, 0xff94a3b8);
        text(c, "Sound effects", w / 2, padTop + 112 * u, 5 * u, 0xff94a3b8);
        for (int i = 0; i < 10; i++) {
            int level = (i % 5) * 25;
            boolean on = level == (i < 5 ? musicVol : soundVol);
            button(c, volBtns[i], "", on ? 0xff4338ca : 0xff151c2e, 0);
            text(
                c,
                level == 0 ? "Off" : level + "%",
                volBtns[i].centerX(),
                volBtns[i].centerY() + 1.3f * u,
                3.6f * u,
                on ? 0xffffffff : 0xff94a3b8
            );
        }
        if (musicVol == 0) text(
            c,
            "With music off, sound effects follow your ringer.",
            w / 2,
            padTop + 97 * u,
            3.1f * u,
            0xfffacc15
        );
        text(c, "Tap below to close", w / 2, padTop + 160 * u, 3.6f * u, 0xff64748b);
    }

    void homeTouch(float x, float y) {
        if (volumeOpen) {
            volumeTap(x, y);
            return;
        }
        if (page != HOME) {
            if (Math.abs(x - downX) > 10 * u || Math.abs(y - downY) > 10 * u) return;
            if (backBtn.contains(x, y)) page = HOME;
            else if (page == THEMES && !ownsChristmas && keepBtn.contains(x, y)) keepTap(
                Gold.CHRISTMAS
            );
            else if (page == THEMES && !ownsNewYear && keepNyBtn.contains(x, y)) keepTap(
                Gold.NEW_YEAR
            );
            else if (page == JUKEBOX) songTap(x, y);
            else if (page == THEMES) for (int i = 0; i < themeCards.length; i++) if (
                themeCards[i].contains(x, y) && available(i)
            ) {
                theme = i;
                prefs.edit().putInt("theme", i).apply();
                fx.sound(Feedback.CLEAR);
            }
            return;
        }
        if (towerBtn.contains(downX, downY) && towerBtn.contains(x, y)) {
            startTower();
            return;
        }
        if (titleArea.contains(downX, downY) && titleArea.contains(x, y)) {
            titleTap();
            return;
        }
        if (dev && labBtn.contains(downX, downY) && labBtn.contains(x, y)) {
            startLab();
            return;
        }
        if (trophyBtn.contains(downX, downY) && trophyBtn.contains(x, y)) {
            page = TROPHIES;
            scroll = scrollVel = 0;
            return;
        }
        if (jukeBtn.contains(downX, downY) && jukeBtn.contains(x, y)) {
            page = JUKEBOX;
            songArmed = -1;
            return;
        }
        if (themeBtn.contains(downX, downY) && themeBtn.contains(x, y)) {
            page = THEMES;
            return;
        }
        float dx = x - downX;
        if (Math.abs(dx) > 10 * u) {
            select(mode + (dx < 0 ? 1 : -1));
            return;
        }
        if (Math.abs(y - downY) > 10 * u) return;
        float cy = playBtn.top - 20 * u;
        if (playBtn.contains(x, y)) start();
        else if (soundBtn.contains(x, y) || musicBtn.contains(x, y)) {
            volumeOpen = true;
        } else if (vibeBtn.contains(x, y)) {
            vibration = !vibration;
            prefs.edit().putBoolean("vibration", vibration).apply();
            fx.vibrate(40);
        } else if (Math.abs(y - cy) < 20 * u) {
            if (x < 16 * u) select(mode - 1);
            else if (x > getWidth() - 16 * u) select(mode + 1);
        }
    }

    void keepTap(int which) {
        if (owns(which) || gold < Gold.CHRISTMAS_PRICE) return;
        if (buyArmed != which) {
            buyArmed = which;
            return;
        }
        buyArmed = -1;
        gold -= Gold.CHRISTMAS_PRICE;
        boolean xmas = which == Gold.CHRISTMAS;
        if (xmas) ownsChristmas = true;
        else ownsNewYear = true;
        prefs
            .edit()
            .putInt("gold", gold)
            .putBoolean(xmas ? "own_christmas" : "own_newyear", true)
            .apply();
        fx.sound(xmas ? Feedback.JINGLE : Feedback.FANFARE);
    }

    void songTap(float x, float y) {
        if (homeTabBtn.contains(x, y) || gameTabBtn.contains(x, y)) {
            homeTab = homeTabBtn.contains(x, y);
            songArmed = -1;
            return;
        }
        String slot = homeTab ? "home_song" : "song";
        for (int i = 0; i < songCards.length; i++) if (songCards[i].contains(x, y)) {
            if (ownsSong[i]) {
                pick(i);
                songArmed = -1;
                prefs.edit().putInt(slot, i).apply();
            } else if (!Notes.canBuy(i, notes, false)) songArmed = -1;
            else if (songArmed != i) songArmed = i;
            else {
                notes -= Notes.COST[i];
                ownsSong[i] = true;
                pick(i);
                songArmed = -1;
                prefs
                    .edit()
                    .putInt("notes", notes)
                    .putInt(slot, i)
                    .putBoolean("own_song_" + i, true)
                    .apply();
                fx.sound(Feedback.FANFARE);
            }
            return;
        }
    }

    void pick(int i) {
        if (homeTab) homeSong = i;
        else song = i;
    }

    void drawJukebox(Canvas c) {
        int picked = homeTab ? homeSong : song;
        button(c, homeTabBtn, "", homeTab ? 0xff4338ca : 0xff151c2e, 0);
        button(c, gameTabBtn, "", homeTab ? 0xff151c2e : 0xff4338ca, 0);
        text(
            c,
            "Home screen",
            homeTabBtn.centerX(),
            homeTabBtn.centerY() + 1.3f * u,
            3.6f * u,
            homeTab ? 0xffffffff : 0xff94a3b8
        );
        text(
            c,
            "In game",
            gameTabBtn.centerX(),
            gameTabBtn.centerY() + 1.3f * u,
            3.6f * u,
            homeTab ? 0xff94a3b8 : 0xffffffff
        );
        float w = getWidth();
        button(c, backBtn, "<", 0xff1e293b, 0xffe2e8f0);
        text(c, "JUKEBOX", w / 2, backBtn.centerY() + 3 * u, 8 * u, 0xffffffff);
        text(
            c,
            "\uD83C\uDFB5 " + notes + (notes == 1 ? " note" : " notes"),
            w / 2,
            padTop + 36 * u,
            4.6f * u,
            0xffc084fc
        );
        for (int i = 0; i < songCards.length; i++) {
            RectF b = songCards[i];
            if (i == picked) {
                p.setColor(0xffe2e8f0);
                r.set(b.left - u, b.top - u, b.right + u, b.bottom + u);
                c.drawRoundRect(r, 6 * u, 6 * u, p);
            }
            p.setColor(ownsSong[i] ? 0xff1e1b4b : 0xff151c2e);
            c.drawRoundRect(b, 5 * u, 5 * u, p);
            text(
                c,
                Notes.SONG[i],
                b.centerX(),
                b.top + 8 * u,
                4.6f * u,
                ownsSong[i] ? 0xffffffff : 0xff94a3b8
            );
            text(c, Notes.DESC[i], b.centerX(), b.top + 12.8f * u, 2.8f * u, 0xff94a3b8);
            String sub =
                i == picked
                    ? "Playing"
                    : ownsSong[i]
                      ? "Tap to play"
                      : songArmed == i
                        ? "Tap again to unlock"
                        : Notes.COST[i] + " notes";
            text(
                c,
                sub,
                b.centerX(),
                b.top + 17.3f * u,
                2.9f * u,
                i == picked
                    ? 0xff4ade80
                    : Notes.canBuy(i, notes, ownsSong[i])
                      ? 0xfffacc15
                      : 0xff64748b
            );
        }
        text(
            c,
            "Earn notes with high scores, boss wins and secrets",
            w / 2,
            padTop + 188.5f * u,
            2.8f * u,
            0xff64748b
        );
    }

    void drawSnow(Canvas c, float dt) {
        snowT += dt;
        float w = getWidth(),
            h = getHeight();
        for (int i = 0; i < 70; i++) {
            float speed = (7 + ((i * 7) % 11)) * u,
                y = (i * 97.3f * u + snowT * speed) % h,
                x = (i * 61.7f * u + (float) Math.sin(snowT * .8f + i) * 3 * u) % w;
            p.setColor(i % 3 == 0 ? 0xa0ffffff : 0x55ffffff);
            c.drawCircle(x, y, (.5f + (i % 4) * .25f) * u, p);
        }
        // drifts build up along the bottom over the first couple of minutes
        float depth = Math.min(1, snowT / 120f) * 7 * u + 1.5f * u;
        p.setColor(0xd0eef6ff);
        for (int i = 0; i <= 12; i++) c.drawCircle(
            (i * w) / 12,
            h + 6 * u - depth * (.75f + .25f * (float) Math.sin(i * 2.3f)),
            9 * u,
            p
        );
    }

    void drag(float x, float y) {
        if (g.pieces != gesturePiece || paused || finished) return;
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
                g.move(g.butterMs > 0 ? -d : d);
                anchorX += d * step;
            }
        } else {
            // hold off briefly so a flick isn't treated as a soft drop
            if (SystemClock.uptimeMillis() - downTime < 250) return;
            if (y < anchorY) anchorY = y;
            while (y - anchorY >= cell) {
                g.softDrop();
                anchorY += cell;
            }
        }
    }

    void handleEvents(long now) {
        int ev = g.events;
        g.events = 0;
        for (int[] b : g.blasted)
            for (int k = 0; k < 8; k++) parts.add(new float[] {
                b[0] + rng.nextFloat(),
                b[1] + rng.nextFloat(),
                (rng.nextFloat() - .5f) * 18,
                -rng.nextFloat() * 16 - 2,
                .6f + rng.nextFloat() * .6f,
                Float.intBitsToFloat(COL[b[2] - 1]),
            });
        g.blasted.clear();
        if ((ev & Game.ROTATE) != 0) fx.sound(Feedback.ROTATE);
        if ((ev & Game.DROP) != 0) {
            trail = 1;
            shake = Math.max(shake, .25f);
            fx.vibrate(25);
        }
        if ((ev & Game.CLEAR) != 0) {
            int n = g.clearedCount;
            flash = 1;
            for (int i = 0; i < n; i++) for (int x = 0; x < Game.W; x++) for (
                int k = 0;
                k < 6;
                k++
            ) parts.add(new float[] {
                x + rng.nextFloat(),
                g.clearedRows[i] + rng.nextFloat(),
                (rng.nextFloat() - .5f) * 16,
                -rng.nextFloat() * 14 - 2,
                .6f + rng.nextFloat() * .6f,
                Float.intBitsToFloat(COL[g.clearedCells[i][x] - 1]),
            });
            String[] words = { "", "", "DOUBLE", "TRIPLE", "CRESCENDO!" };
            popText = words[n];
            popSub = g.combo > 1 ? "COMBO x" + g.combo : "";
            if (popText.length() == 0) {
                popText = popSub;
                popSub = "";
            }
            popup = popText.length() > 0 ? 1 : 0;
            shake = Math.max(shake, Juice.shake(n, g.combo));
            if (n == 4) {
                fx.sound(
                    theme == Gold.CHRISTMAS
                        ? Feedback.JINGLE
                        : theme == Gold.NEW_YEAR
                          ? Feedback.FANFARE
                          : Feedback.TETRIS
                );
                fx.vibrate(120);
            } else {
                fx.sound(Feedback.CLEAR, Juice.pitch(g.combo));
                fx.vibrate(50);
            }
        } else if ((ev & (Game.DROP | Game.LOCK)) != 0) fx.sound(Feedback.DROP);
        if (!g.fired.isEmpty()) {
            int id = g.fired.get(g.fired.size() - 1);
            popText = Powerups.NAME[id];
            popSub = Powerups.ICON[id];
            popup = 1;
            shake = Math.max(shake, .8f);
            fx.sound(Feedback.TETRIS);
            fx.vibrate(120);
            if (g.fired.contains(Powerups.REWIND) && !g.rewindFrames.isEmpty()) rewind =
                REWIND_ANIM_MS;
            g.fired.clear();
        }
        if (!finished) {
            if (mode == SPRINT && g.lines >= SPRINT_LINES) {
                finished = won = true;
            } else if (mode == BLITZ && elapsed >= BLITZ_MS) {
                elapsed = BLITZ_MS;
                finished = won = true;
            } else if (g.over) finished = true;
            if (finished) {
                endedAt = now;
                ptr = -1;
                saveBest();
                fx.sound(won ? Feedback.TETRIS : Feedback.OVER);
                endMs = 0;
                celebrated = false;
                award = Awards.pick(g, elapsed);
                recordStats(true);
                if (newBest) earnNotes(Notes.NEW_BEST);
                if (!won) crumble();
                setKeepScreenOn(false);
            }
        }
    }

    void crumble() {
        shake = 1;
        fx.vibrate(250);
        parts.clear();
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) if (
            g.board[y][x] != 0
        ) debris.add(new float[] {
            x,
            y,
            (rng.nextFloat() - .5f) * 7,
            -rng.nextFloat() * 9 - (Game.H - y) * .15f,
            Float.intBitsToFloat(COL[g.board[y][x] - 1]),
        });
    }

    void drawGameOver(Canvas c, float dt) {
        float w = getWidth(),
            h = getHeight();
        endMs += (long) (dt * 1000);
        for (Iterator<float[]> it = debris.iterator(); it.hasNext(); ) {
            float[] q = it.next();
            q[0] += q[2] * dt;
            q[1] += q[3] * dt;
            q[3] += 48 * dt;
            if (by + q[1] * cell > h) it.remove();
            else block(c, q[0], q[1], Float.floatToRawIntBits(q[4]), false);
        }
        float fade = Math.max(0, Math.min(1, (endMs - OVERLAY_AT) / 400f));
        p.setColor(((int) (0xcc * fade) << 24) | 0x0b0f19);
        r.set(0, 0, w, h);
        c.drawRect(r, p);
        int a = (int) (255 * fade) << 24;
        float cy = mainBtn.top - 44 * u;
        if (fade > 0) {
            String head = !won ? "GAME OVER" : mode == BLITZ ? "TIME'S UP" : "FINISHED!";
            text(c, head, w / 2, cy - 22 * u, 14 * u, a | 0xffffff);
            float t = Math.max(
                0,
                Math.min(1, (endMs - COUNT_FROM) / (float) (COUNT_TO - COUNT_FROM))
            );
            float eased = 1 - (1 - t) * (1 - t) * (1 - t);
            String res =
                mode != SPRINT
                    ? "Score " + (int) (g.score * eased)
                    : won
                      ? time((long) (elapsed * eased))
                      : g.lines + " / 40 lines";
            text(c, res, w / 2, cy - 2 * u, 9 * u, a | 0xfacc15);
        }
        if (endMs >= COUNT_TO) {
            if (newBest) {
                if (!celebrated) {
                    celebrated = true;
                    fx.sound(Feedback.FANFARE);
                    fx.vibrate(180);
                    for (int i = 0; i < 140; i++) confetti.add(new float[] {
                        rng.nextFloat() * w,
                        -rng.nextFloat() * h * .7f,
                        (rng.nextFloat() - .5f) * 14 * u,
                        (38 + rng.nextFloat() * 45) * u,
                        rng.nextFloat() * 6,
                        Float.intBitsToFloat(COL[rng.nextInt(7)]),
                    });
                }
                float pulse = 1 + .08f * (float) Math.sin(endMs / 160f);
                text(c, "New best!", w / 2, cy + 10 * u, 6.5f * u * pulse, 0xff4ade80);
            }
            String stats = g.lines + (g.lines == 1 ? " line" : " lines");
            if (g.tetrises > 0) stats +=
                "  \u00b7  " + g.tetrises + (g.tetrises == 1 ? " Crescendo" : " Crescendos");
            if (g.maxCombo > 1) stats += "  \u00b7  best combo x" + g.maxCombo;
            text(c, stats, w / 2, cy + 20 * u, 4.2f * u, 0xff94a3b8);
            text(c, award[0], w / 2, cy + 31 * u, 6.2f * u, 0xffc084fc);
            text(c, award[1], w / 2, cy + 38 * u, 4.2f * u, 0xff94a3b8);
            if (gameGold > 0) text(
                c,
                "+" + gameGold + " gold",
                w / 2,
                cy + 45.5f * u,
                4.6f * u,
                0xfffacc15
            );
        }
        if (endMs >= BUTTONS_AT) {
            button(c, mainBtn, "Play again", 0xff4338ca, 0xffffffff);
            button(c, homeBtn, "Home", 0xff1e293b, 0xffe2e8f0);
        }
        if (endMs >= COUNT_TO) for (int i = 0; i < Math.min(3, unlocks.size()); i++) {
            float y = padTop + (24 + i * 14) * u;
            p.setColor(0xf0422006);
            r.set(10 * u, y, w - 10 * u, y + 12 * u);
            c.drawRoundRect(r, 4 * u, 4 * u, p);
            text(c, "\uD83C\uDFC6", 19 * u, y + 8.6f * u, 6.5f * u, 0xffffffff);
            text(c, unlocks.get(i), w / 2 + 5 * u, y + 8 * u, 4.4f * u, 0xfffacc15);
        }
        for (Iterator<float[]> it = confetti.iterator(); it.hasNext(); ) {
            float[] q = it.next();
            q[1] += q[3] * dt;
            q[0] += q[2] * dt;
            q[4] += 7 * dt;
            if (q[1] > h) {
                it.remove();
                continue;
            }
            p.setColor(Float.floatToRawIntBits(q[5]));
            float sx = 1.3f * u * (.25f + .75f * Math.abs((float) Math.cos(q[4])));
            r.set(q[0] - sx, q[1] - 2 * u, q[0] + sx, q[1] + 2 * u);
            c.drawRect(r, p);
        }
    }

    int stackHeight() {
        for (int y = 0; y < Game.H; y++) for (int v : g.board[y]) if (v != 0) return Game.H - y;
        return 0;
    }

    void updateDanger(long ms) {
        int height = stackHeight();
        // separate on/off thresholds so it doesn't flicker at the boundary
        if (height >= 15) danger = true;
        else if (height <= 12) danger = false;
        if (!danger || finished) {
            heartbeat = 0;
            return;
        }
        long before = heartbeat;
        heartbeat += ms;
        if (before == 0) fx.vibrate(30);
        else if (before < 180 && heartbeat >= 180) fx.vibrate(45);
        if (heartbeat >= 900) heartbeat = 0;
    }

    int musicTrack() {
        switch (g.gag) {
            case Powerups.CLOVER:
                return Feedback.IRISH;
            case Powerups.DISCO:
                return Feedback.FUNK;
            case Powerups.GRIEG:
                return Feedback.GRIEG;
            default:
                return Feedback.KOROBEINIKI;
        }
    }

    float musicSpeed() {
        if (g.gag == Powerups.GRIEG) return 1 + 0.6f * (1 - g.gagMs / (float) Powerups.GAG_MS);
        if (g.gag == Powerups.CLOVER || g.gag == Powerups.DISCO) return 1;
        return Math.min(1.3f, 1 + 0.03f * (g.level - 1)) + (danger ? 0.15f : 0);
    }

    static final int[] GREENS = {
        0xff4ade80, 0xfffacc15, 0xff22c55e, 0xff86efac, 0xff16a34a, 0xff15803d, 0xffa3e635,
    };

    long gagTime() {
        return Powerups.GAG_MS - g.gagMs;
    }

    int skin(int color) {
        int i = 0;
        while (i < 7 && COL[i] != color) i++;
        if (i == 7) return color;
        if (
            home || (g.gag != Powerups.CLOVER && g.gag != Powerups.DISCO)
        ) return Achievements.THEMES[theme].blocks[i];
        if (g.gag == Powerups.CLOVER) return GREENS[i];
        // one color step per beat at 114 bpm
        return COL[(int) ((i + gagTime() / 526) % 7)];
    }

    static int shade(int color, float f) {
        return (
            0xff000000 |
            ((int) (((color >> 16) & 255) * f) << 16) |
            ((int) (((color >> 8) & 255) * f) << 8) |
            (int) ((color & 255) * f)
        );
    }

    /** Scenery for the gag powerups, drawn over the board. */
    void drawGag(Canvas c) {
        float bw = cell * Game.W,
            bh = cell * Game.H;
        long gt = gagTime();
        float s = gt / 1000f;
        if (g.gag == Powerups.CLOVER) {
            p.setColor(0x2222c55e);
            r.set(bx, by, bx + bw, by + bh);
            c.drawRect(r, p);
            for (int i = 0; i < 9; i++) {
                float fy = (s * (.09f + .02f * (i % 3)) + i * .137f) % 1;
                float fx0 = (i + .5f) / 9 + .03f * (float) Math.sin(s * 2 + i);
                text(
                    c,
                    Powerups.ICON[Powerups.CLOVER],
                    bx + fx0 * bw,
                    by + fy * bh,
                    cell * .8f,
                    0xffffffff
                );
            }
        } else if (g.gag == Powerups.DISCO) {
            for (int i = 0; i < 5; i++) {
                p.setColor((COL[(i + (int) (gt / 526)) % 7] & 0xffffff) | 0x26000000);
                c.drawCircle(
                    bx + bw * (.5f + .42f * (float) Math.sin(s * (.7 + i * .13) + i * 2)),
                    by + bh * (.5f + .42f * (float) Math.cos(s * (.5 + i * .11) + i)),
                    cell * 2.3f,
                    p
                );
            }
            float drop = Math.min(1, s / .9f);
            drop = 1 - (1 - drop) * (1 - drop) * (1 - drop);
            float cx = bx + bw / 2,
                rad = cell * 1.5f,
                cy = by - rad + drop * cell * 3.6f;
            p.setColor(0xff94a3b8);
            r.set(cx - cell * .04f, by, cx + cell * .04f, Math.max(by, cy));
            c.drawRect(r, p);
            p.setColor(0xffcbd5e1);
            c.drawCircle(cx, cy, rad, p);
            for (int j = -3; j <= 3; j++) for (int i = -3; i <= 3; i++) {
                if (i * i + j * j > 11) continue;
                int k = (i * 7 + j * 13 + (int) (gt / 263) * 5 + 700) % 7;
                p.setColor(k < 2 ? COL[(k + i + j + 14) % 7] : k < 5 ? 0xff64748b : 0xfff8fafc);
                float q = rad * .27f;
                r.set(
                    cx + i * q - q * .42f,
                    cy + j * q - q * .42f,
                    cx + i * q + q * .42f,
                    cy + j * q + q * .42f
                );
                c.drawRect(r, p);
            }
        } else if (g.gag == Powerups.SIXTY_FOUR) {
            for (int i = 0; i < 14; i++) {
                p.setColor(((int) (120 * (1 - i / 14f)) << 24) | 0xb6c2d1);
                r.set(bx, by + i * cell * .5f, bx + bw, by + (i + 1) * cell * .5f);
                c.drawRect(r, p);
            }
            if (gt < 2600) {
                p.setColor(0xf0111827);
                r.set(bx + cell * .6f, by + cell * 6, bx + bw - cell * .6f, by + cell * 10);
                c.drawRect(r, p);
                text(c, "Please insert", bx + bw / 2, by + cell * 7.7f, cell * .85f, 0xfffacc15);
                text(c, "Expansion Pak", bx + bw / 2, by + cell * 9, cell * .85f, 0xfffacc15);
            }
        } else if (g.gag == Powerups.GRIEG) {
            float f = 1 - g.gagMs / (float) Powerups.GAG_MS;
            p.setColor(((int) (20 + 45 * f) << 24) | 0x7f1d1d);
            r.set(bx, by, bx + bw, by + bh);
            c.drawRect(r, p);
            float bob = (float) Math.sin(s * (4 + 7 * f)) * cell * (.3f + .5f * f);
            text(
                c,
                Powerups.ICON[Powerups.GRIEG],
                bx + bw / 2,
                by + cell * 2.6f + bob,
                cell * 2.2f,
                0xffffffff
            );
        }
    }

    void block(Canvas c, float x, float y, int color, boolean ghost) {
        color = skin(color);
        if (!ghost && !home && g.gag == Powerups.SIXTY_FOUR) {
            // flat-shaded "3D" cube: lit top, dark side
            float l = bx + x * cell,
                t = by + y * cell,
                e = cell * .22f;
            p.setColor(shade(color, .5f));
            r.set(l, t, l + cell, t + cell);
            c.drawRect(r, p);
            p.setColor((color & 0xfefefe) / 2 + 0xff808080);
            r.set(l, t, l + cell - e, t + e);
            c.drawRect(r, p);
            p.setColor(color);
            r.set(l, t + e, l + cell - e, t + cell);
            c.drawRect(r, p);
            return;
        }
        float s = cell * .06f;
        r.set(
            bx + x * cell + s,
            by + y * cell + s,
            bx + (x + 1) * cell - s,
            by + (y + 1) * cell - s
        );
        p.setColor(ghost ? (color & 0xffffff) | 0x38000000 : color);
        c.drawRoundRect(r, cell * .18f, cell * .18f, p);
        if (!ghost && theme == Gold.CHRISTMAS && g.gag < 0) {
            // wrapped like a present
            float cx = r.centerX(),
                cy = r.centerY(),
                t = cell * .08f,
                l = r.left,
                top = r.top,
                rt = r.right,
                b = r.bottom;
            p.setColor(color == 0xffd4a017 ? 0xffb91c1c : 0xfffde68a);
            r.set(cx - t, top, cx + t, b);
            c.drawRect(r, p);
            r.set(l, cy - t, rt, cy + t);
            c.drawRect(r, p);
            return;
        }
        if (!ghost) {
            p.setColor(0x40ffffff);
            r.set(r.left + s, r.top + s, r.right - s, r.top + cell * .25f);
            c.drawRoundRect(r, cell * .12f, cell * .12f, p);
        }
    }

    int shownX, shownY, shownRot, shownPiece;
    long shownTick;

    void icon(Canvas c, int x, int y, int id) {
        text(
            c,
            Powerups.ICON[id],
            bx + (x + .5f) * cell,
            by + (y + .78f) * cell,
            cell * .72f,
            0xffffffff
        );
    }

    String status() {
        String s = g.shield ? Powerups.ICON[Powerups.SECOND_WIND] + "  " : "";
        if (g.freezeMs > 0) s += Powerups.ICON[Powerups.FREEZE] + " " + (g.freezeMs + 999) / 1000;
        if (g.butterMs > 0) s +=
            Powerups.ICON[Powerups.BUTTERFINGERS] + " " + (g.butterMs + 999) / 1000;
        if (g.gag >= 0) s += Powerups.ICON[g.gag] + " " + (g.gagMs + 999) / 1000;
        return s.trim();
    }

    void text(Canvas c, String s, float x, float y, float size, int color) {
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        c.drawText(s, x, y, p);
    }

    void button(Canvas c, RectF b, String label, int fill, int color) {
        p.setColor(fill);
        c.drawRoundRect(b, 5 * u, 5 * u, p);
        text(c, label, b.centerX(), b.centerY() + 2.1f * u, 6 * u, color);
    }

    static final String[] TROPHY_ICON = {
        "\uD83C\uDFAE",
        "\u26A1",
        "\uD83C\uDF89",
        "\uD83C\uDF40",
        "\uD83D\uDC51",
        "\uD83D\uDD25",
        "\u2615",
        "\uD83D\uDD17",
        "\uD83D\uDCA8",
        "\uD83C\uDF73",
        "\uD83D\uDECB",
        "\uD83E\uDD2B",
        "\uD83E\uDEA6",
        "\uD83D\uDEA8",
    };
    float scroll, scrollVel, scrollY;

    float maxScroll() {
        float content = (44 + Achievements.ALL.length * 30 + 6) * u;
        return Math.max(0, content - (getHeight() - padTop - padBottom));
    }

    void textLeft(Canvas c, String s, float x, float y, float size, int color) {
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.LEFT);
        p.setFakeBoldText(true);
        c.drawText(s, x, y, p);
    }

    void drawTrophies(Canvas c, float dt) {
        float w = getWidth(),
            top = padTop;
        if (ptr < 0) {
            scroll += scrollVel * dt;
            scrollVel *= (float) Math.exp(-4 * dt);
        }
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        int row = 0;
        // unlocked first, then the rest in their usual order
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < Achievements.ALL.length; i++) {
            Achievements.Achievement a = Achievements.ALL[i];
            boolean done = a.done(stats);
            if (done != (pass == 0)) continue;
            float y = top + (44 + row++ * 30) * u - scroll;
            if (y > getHeight() || y + 27 * u < 0) continue;
            p.setColor(done ? 0xff2b2410 : 0xff151c2e);
            r.set(5 * u, y, w - 5 * u, y + 27 * u);
            c.drawRoundRect(r, 4 * u, 4 * u, p);
            p.setColor(done ? 0xff4a3b0c : 0xff1e293b);
            c.drawCircle(17 * u, y + 13.5f * u, 8.5f * u, p);
            boolean hidden = a.secret && !done;
            text(c, hidden ? "\u2753" : TROPHY_ICON[i], 17 * u, y + 16.3f * u, 8 * u, 0xffffffff);
            float l = 30 * u,
                right = w - 10 * u;
            textLeft(
                c,
                hidden ? "???" : a.title,
                l,
                y + 9 * u,
                5 * u,
                done ? 0xfffacc15 : 0xffffffff
            );
            textLeft(
                c,
                hidden ? "Secret achievement" : a.desc,
                l,
                y + 15.5f * u,
                3.5f * u,
                0xff94a3b8
            );
            if (a.theme >= 0) textLeft(
                c,
                "Reward: " + Achievements.THEMES[a.theme].name + " theme",
                l,
                y + 20.3f * u,
                3 * u,
                0xffc084fc
            );
            if (hidden) continue;
            int have = Math.min(stats[a.stat], a.target);
            float end = right - 19 * u;
            p.setColor(0xff0b0f19);
            r.set(l, y + 22.2f * u, end, y + 24.2f * u);
            c.drawRoundRect(r, u, u, p);
            if (have > 0) {
                p.setColor(done ? 0xfffacc15 : 0xff6366f1);
                r.set(l, y + 22.2f * u, l + ((end - l) * have) / a.target, y + 24.2f * u);
                c.drawRoundRect(r, u, u, p);
            }
            p.setTextSize(3 * u);
            p.setTextAlign(Paint.Align.RIGHT);
            p.setColor(done ? 0xfffacc15 : 0xff94a3b8);
            c.drawText(done ? "Done" : have + "/" + a.target, right, y + 24.4f * u, p);
        }
        // header is drawn last so cards scroll underneath it
        p.setColor(0xff000000 | ((int) bgR << 16) | ((int) bgG << 8) | (int) bgB);
        r.set(0, 0, w, top + 41 * u);
        c.drawRect(r, p);
        button(c, backBtn, "<", 0xff1e293b, 0xffe2e8f0);
        text(c, "TROPHIES", w / 2, backBtn.centerY() + 3 * u, 8 * u, 0xffffffff);
        text(
            c,
            stats[Achievements.LINES] +
                " lines  \u00b7  " +
                stats[Achievements.TETRISES] +
                " Crescendos  \u00b7  " +
                stats[Achievements.GAMES] +
                " games",
            w / 2,
            top + 35 * u,
            4 * u,
            0xff94a3b8
        );
    }

    void drawThemes(Canvas c) {
        float w = getWidth();
        button(c, backBtn, "<", 0xff1e293b, 0xffe2e8f0);
        text(c, "THEMES", w / 2, backBtn.centerY() + 3 * u, 8 * u, 0xffffffff);
        for (int i = 0; i < themeCards.length; i++) {
            RectF b = themeCards[i];
            Achievements.Theme th = Achievements.THEMES[i];
            boolean open = Achievements.unlocked(i, stats);
            if (i == theme) {
                p.setColor(0xffe2e8f0);
                r.set(b.left - u, b.top - u, b.right + u, b.bottom + u);
                c.drawRoundRect(r, 6 * u, 6 * u, p);
            }
            p.setColor(0xff000000 | th.board);
            c.drawRoundRect(b, 5 * u, 5 * u, p);
            float s = (b.right - b.left) / 9;
            open = available(i);
            for (int k = 0; k < 7; k++) {
                p.setColor(open ? th.blocks[k] : shade(th.blocks[k], .28f));
                r.set(
                    b.left + (k + 1.08f) * s,
                    b.top + 3.5f * u,
                    b.left + (k + 1.92f) * s,
                    b.top + 3.5f * u + .84f * s
                );
                c.drawRoundRect(r, s * .18f, s * .18f, p);
            }
            text(
                c,
                th.name,
                b.centerX(),
                b.top + (Gold.seasonal(i) && !owns(i) ? 16.5f : 20.5f) * u,
                4.6f * u,
                open ? 0xffffffff : 0xff94a3b8
            );
            String sub = i == theme ? "Selected" : open ? "Tap to use" : "";
            if (Gold.seasonal(i) && i != theme) {
                boolean xmas = i == Gold.CHRISTMAS;
                sub = owns(i)
                    ? "Tap to use"
                    : open
                      ? xmas
                          ? "Free in December"
                          : "Free until Jan 31"
                      : xmas
                        ? "Back in December"
                        : "Back Dec 26";
            }
            for (Achievements.Achievement a : Achievements.ALL)
                if (!open && a.theme == i) sub =
                    a.desc + "  (" + stats[a.stat] + "/" + a.target + ")";
            text(
                c,
                sub,
                b.centerX(),
                b.top + (Gold.seasonal(i) && !owns(i) ? 21.5f : 28 * 1f) * u,
                2.7f * u,
                i == theme ? 0xff4ade80 : 0xff94a3b8
            );
        }
    }

    void placeKeep(RectF b, RectF card) {
        b.set(card.left + 3 * u, card.top + 24 * u, card.right - 3 * u, card.top + 32.5f * u);
    }

    void drawKeep(Canvas c) {
        float w = getWidth();
        text(c, "\uD83E\uDE99 " + gold + " gold", w / 2, padTop + 34 * u, 4.6f * u, 0xfffacc15);
        keepButton(c, keepBtn, Gold.CHRISTMAS);
        keepButton(c, keepNyBtn, Gold.NEW_YEAR);
    }

    void keepButton(Canvas c, RectF b, int which) {
        if (owns(which)) return;
        boolean can = gold >= Gold.CHRISTMAS_PRICE;
        p.setColor(can ? 0xff854d0e : 0xff1e293b);
        c.drawRoundRect(b, 3.5f * u, 3.5f * u, p);
        String label =
            buyArmed == which ? "Tap again to buy" : "Keep for " + Gold.CHRISTMAS_PRICE + " gold";
        text(c, label, b.centerX(), b.centerY() + u, 2.9f * u, can ? 0xfffde047 : 0xff64748b);
    }

    void drawFireworks(Canvas c, float dt) {
        snowT += dt;
        float w = getWidth(),
            h = getHeight();
        int[] hues = { 0xfde047, 0xf472b6, 0x60a5fa, 0x4ade80, 0xf59e0b };
        for (int i = 0; i < 4; i++) {
            float period = 2.6f + i * .53f,
                clock = snowT + i * .9f,
                age = (clock % period) / 1.5f;
            if (age > 1) continue;
            int n = (int) (clock / period) * 4 + i;
            float x = w * (.12f + .76f * (((n * 37) % 100) / 100f)),
                y = h * (.08f + .5f * (((n * 61) % 100) / 100f)),
                far = 26 * u * (1 - (1 - age) * (1 - age));
            p.setColor(((int) (150 * (1 - age)) << 24) | hues[n % hues.length]);
            for (int k = 0; k < 18; k++) {
                double a = (k * Math.PI) / 9;
                c.drawCircle(
                    x + far * (float) Math.cos(a),
                    y + far * (float) Math.sin(a) + 14 * u * age * age,
                    .9f * u,
                    p
                );
            }
        }
    }

    void toggleless(Canvas c, RectF b, String label, int color) {
        p.setColor(0xff151c2e);
        c.drawRoundRect(b, 4 * u, 4 * u, p);
        text(c, label, b.centerX(), b.centerY() + 1.4f * u, (dev ? 3.5f : 4.1f) * u, color);
    }

    void toggle(Canvas c, RectF b, String label, boolean on) {
        p.setColor(0xff151c2e);
        c.drawRoundRect(b, 4 * u, 4 * u, p);
        text(
            c,
            label + (on ? " on" : " off"),
            b.centerX(),
            b.centerY() + 1.4f * u,
            3.7f * u,
            on ? 0xffe2e8f0 : 0xff64748b
        );
    }

    void drawHome(Canvas c, float dt) {
        float w = getWidth();
        float o = towerBtn.top - 33 * u;
        text(c, "\uD83E\uDE99 " + gold, w / 2 - 13 * u, padTop + 7 * u, 4.2f * u, 0xfffacc15);
        text(c, "\uD83C\uDFB5 " + notes, w / 2 + 13 * u, padTop + 7 * u, 4.2f * u, 0xffc084fc);
        String title = "CRESCENDO";
        for (int i = 0; i < title.length(); i++) text(
            c,
            title.substring(i, i + 1),
            w / 2 + (i - 4) * 10 * u,
            o + 19 * u,
            12.5f * u,
            COL[new int[] { 0, 6, 1, 3, 5, 2, 4, 6, 1 }[i]]
        );
        for (int i = 0; i < 5; i++) text(
            c,
            "TOWER".substring(i, i + 1),
            w / 2 + (i - 2) * 10 * u,
            o + 30.5f * u,
            9 * u,
            0xffe2e8f0
        );
        RectF t = towerBtn;
        p.setColor(0xff7f1d1d);
        c.drawRoundRect(t, 7 * u, 7 * u, p);
        p.setColor(0xff210b10);
        r.set(t.left + u, t.top + u, t.right - u, t.bottom - u);
        c.drawRoundRect(r, 6.3f * u, 6.3f * u, p);
        float x = t.centerX();
        text(c, "\uD83D\uDC51", x, t.top + 13 * u, 9 * u, 0xffffffff);
        text(c, "THE TOWER", x, t.top + 24.5f * u, 9.5f * u, 0xffffffff);
        text(c, "In the Hall of the Mountain King", x, t.top + 31 * u, 3.7f * u, 0xfff87171);
        int floor = best(TOWER);
        text(
            c,
            prefs.getInt("save_tower_floor", 0) > 0
                ? "Continue: floor " + prefs.getInt("save_tower_floor", 0) + "   >"
                : "Climb  >",
            x,
            t.top + 41 * u,
            4.6f * u,
            0xfffacc15
        );
        String bestRun = prefs.getString("best_run", "");
        if (bestRun.length() == 0 && floor > 0) bestRun = "Best: floor " + floor;
        if (bestRun.length() > 0) text(c, bestRun, x, t.top + 46.5f * u, 3 * u, 0xff94a3b8);
        text(c, "QUICK PLAY", w / 2, o + 88 * u, 3.6f * u, 0xff64748b);
        slide *= (float) Math.exp(-14 * dt);
        if (Math.abs(slide) < .002f) slide = 0;
        float off = slide * 40 * u;
        p.setColor(0xff151c2e);
        r.set(w / 2 - 35 * u + off, o + 91 * u, w / 2 + 35 * u + off, o + 126 * u);
        c.drawRoundRect(r, 6 * u, 6 * u, p);
        x = w / 2 + off;
        text(c, NAME[mode], x, o + 104 * u, 9 * u, 0xffffffff);
        text(c, DESC[mode], x, o + 112 * u, 4 * u, 0xff94a3b8);
        int b = best(mode);
        text(
            c,
            "Best  " + (b == 0 ? "--" : mode == SPRINT ? time(b) : "" + b),
            x,
            o + 120.5f * u,
            4.8f * u,
            0xfffacc15
        );
        text(c, "<", 8 * u, o + 112 * u, 11 * u, 0xff64748b);
        text(c, ">", w - 8 * u, o + 112 * u, 11 * u, 0xff64748b);
        for (int i = 0; i < MODES; i++) {
            p.setColor(i == mode ? 0xffe2e8f0 : 0xff334155);
            c.drawCircle(w / 2 + (i - (MODES - 1) / 2f) * 6 * u, o + 123.8f * u, u, p);
        }
        button(c, playBtn, "PLAY", 0xff4338ca, 0xffffffff);
        toggleless(c, trophyBtn, "Trophies", 0xfffacc15);
        toggleless(c, themeBtn, "Themes", 0xffc084fc);
        toggleless(c, jukeBtn, "Jukebox", 0xff60a5fa);
        if (dev) toggleless(c, labBtn, "Lab", 0xff4ade80);
        if (SystemClock.uptimeMillis() < devToast) text(
            c,
            dev ? "Dev mode on" : "Dev mode off",
            w / 2,
            o + 32 * u,
            3.6f * u,
            0xff4ade80
        );
        toggleless(
            c,
            musicBtn,
            musicVol == 0 ? "Music off" : "Music " + musicVol + "%",
            musicVol == 0 ? 0xff64748b : 0xffe2e8f0
        );
        toggleless(
            c,
            soundBtn,
            soundVol == 0 ? "Sound off" : "Sound " + soundVol + "%",
            soundVol == 0 ? 0xff64748b : 0xffe2e8f0
        );
        if (version.length() > 0) text(
            c,
            "v" + version,
            12 * u,
            padTop + 6.5f * u,
            2.6f * u,
            0xff475569
        );
        if (volumeOpen) drawVolume(c);
        toggle(c, vibeBtn, "Vibrate", vibration);
    }

    @Override
    protected void onDraw(Canvas c) {
        layout();
        long now = SystemClock.uptimeMillis();
        long ms = Math.min(50, now - last);
        last = now;
        float dt = ms / 1000f;
        if (lab != null && !home) {
            lab.update(ms);
            lab.draw(c, dt);
            postInvalidateOnAnimation();
            return;
        }
        if (tower != null && !home) {
            tower.update(ms);
            tower.draw(c, dt);
            postInvalidateOnAnimation();
            return;
        }
        advance(ms, now);
        updateAudio();
        drawBackground(c, dt);
        if (home) {
            drawHomePage(c, dt);
            postInvalidateOnAnimation();
            return;
        }
        drawField(c, dt);
        float w = getWidth(),
            t = padTop;
        drawDanger(c, w);
        drawCountdown(c, w);
        drawPopup(c, w);
        drawStats(c, dt, t);
        drawNextBox(c, t);
        drawFooter(c, w);
        if (finished) drawGameOver(c, dt);
        drawPauseOverlay(c, w);
        postInvalidateOnAnimation();
    }

    /** Moves the clock on: the countdown, a rewind, or the game itself. */
    void advance(long ms, long now) {
        if (!home && !paused && !finished) {
            if (countdown > 0) {
                long before = countdown;
                countdown = Math.max(0, countdown - ms);
                if (countdown == 0) {
                    goFlash = 700;
                    fx.sound(Feedback.GO);
                } else if ((before - 1) / 1000 != (countdown - 1) / 1000) fx.sound(Feedback.BEEP);
            } else if (rewind > 0) {
                rewind = Math.max(0, rewind - ms);
            } else {
                goFlash = Math.max(0, goFlash - ms);
                elapsed += ms;
                g.tick(ms);
                handleEvents(now);
                updateDanger(ms);
            }
        }
    }

    /** Music and muffling follow what is on screen. */
    void updateAudio() {
        fx.muffle(!home && paused);
        if (home) fx.music(
            page == JUKEBOX && !homeTab ? Feedback.KOROBEINIKI : Feedback.HOME,
            true,
            1
        );
        else fx.music(musicTrack(), !finished && countdown == 0, musicSpeed());
    }

    /** Eases the background to the level colour, plus the seasonal theme. */
    void drawBackground(Canvas c, float dt) {
        int bg =
            theme != 0
                ? Achievements.THEMES[theme].bg
                : BG[home ? 0 : Math.min(BG.length - 1, g.level - 1)];
        float k = 1 - (float) Math.exp(-3 * dt);
        bgR += (((bg >> 16) & 255) - bgR) * k;
        bgG += (((bg >> 8) & 255) - bgG) * k;
        bgB += ((bg & 255) - bgB) * k;
        c.drawColor(0xff000000 | ((int) bgR << 16) | ((int) bgG << 8) | (int) bgB);
        if (theme == Gold.CHRISTMAS) drawSnow(c, paused ? 0 : dt);
        if (theme == Gold.NEW_YEAR) drawFireworks(c, paused ? 0 : dt);
    }

    /** Whichever home page is open. */
    void drawHomePage(Canvas c, float dt) {
        if (page != THEMES) buyArmed = -1;
        if (page == TROPHIES) drawTrophies(c, dt);
        else if (page == JUKEBOX) drawJukebox(c);
        else if (page == THEMES) {
            drawThemes(c);
            drawKeep(c);
        } else drawHome(c, dt);
    }

    /** The board: squares, trail, the falling piece, flashes and particles. */
    void drawField(Canvas c, float dt) {
        Game g = this.g;
        c.save();
        if (shake > .01f && !paused) c.translate(
            (rng.nextFloat() - .5f) * shake * cell * .7f,
            (rng.nextFloat() - .5f) * shake * cell * .7f
        );
        p.setColor(0xa0000000 | Achievements.THEMES[theme].board);
        r.set(bx, by, bx + cell * Game.W, by + cell * Game.H);
        c.drawRect(r, p);
        p.setColor(0x30475569);
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) c.drawCircle(
            bx + (x + .5f) * cell,
            by + (y + .5f) * cell,
            cell * .06f,
            p
        );
        if (trail > .01f && g.dropCells != null) {
            int col = skin(COL[g.dropType]) & 0xffffff;
            for (int[] q : g.dropCells)
                for (int y = g.dropFrom; y < g.dropTo; y++) {
                    float f = (y - g.dropFrom + 1f) / (g.dropTo - g.dropFrom);
                    p.setColor(col | ((int) (110 * f * trail) << 24));
                    r.set(
                        bx + (g.dropX + q[0] + .15f) * cell,
                        by + (y + q[1]) * cell,
                        bx + (g.dropX + q[0] + .85f) * cell,
                        by + (y + q[1] + 1) * cell
                    );
                    c.drawRect(r, p);
                }
        }
        int[][] shown = g.board;
        if (rewind > 0 && !g.rewindFrames.isEmpty()) {
            int last = g.rewindFrames.size() - 1;
            shown = g.rewindFrames.get((int) ((1 - rewind / (float) REWIND_ANIM_MS) * last));
        }
        for (int y = 0; y < Game.H; y++) for (int x = 0; x < Game.W; x++) if (
            shown[y][x] != 0 && !(finished && !won)
        ) {
            block(c, x, y, COL[shown[y][x] - 1], false);
            if (rewind == 0 && g.power[y][x] != 0) icon(c, x, y, g.power[y][x] - 1);
        }
        if (rewind > 0) {
            p.setColor(0x30ffffff);
            for (int i = 0; i < 24; i++) {
                float ly = by + (((i + (rewind % 300) / 300f) * Game.H) / 24f) * cell;
                r.set(bx, ly, bx + cell * Game.W, ly + cell * .12f);
                c.drawRect(r, p);
            }
        }
        if (g.freezeMs > 0 || g.butterMs > 0) {
            p.setColor(g.freezeMs > 0 ? 0x2a7dd3fc : 0x28fde047);
            r.set(bx, by, bx + cell * Game.W, by + cell * Game.H);
            c.drawRect(r, p);
        }
        drawActivePiece(c);
        if (g.gag >= 0 && !finished) drawGag(c);
        if (flash > .01f) for (int i = 0; i < g.clearedCount; i++) {
            p.setColor(((int) (200 * flash) << 24) | 0xffffff);
            r.set(
                bx,
                by + g.clearedRows[i] * cell,
                bx + cell * Game.W,
                by + (g.clearedRows[i] + 1) * cell
            );
            c.drawRect(r, p);
        }
        drawParticles(c, dt);
        c.restore();
        if (!paused) {
            shake *= (float) Math.exp(-7 * dt);
            flash *= (float) Math.exp(-9 * dt);
            trail *= (float) Math.exp(-10 * dt);
            popup = Math.max(0, popup - dt * .9f);
        }
    }

    /** The falling piece, its ghost, and the powerup on it. */
    void drawActivePiece(Canvas c) {
        if (!finished && rewind == 0) {
            // 64-bit mode draws the falling piece at a very authentic 7 fps
            if (
                g.gag != Powerups.SIXTY_FOUR ||
                shownPiece != g.pieces ||
                gagTime() / 140 != shownTick
            ) {
                shownPiece = g.pieces;
                shownTick = gagTime() / 140;
                shownX = g.px;
                shownY = g.py;
                shownRot = g.rot;
            }
            int gy = g.ghostY();
            for (int[] q : Game.cells(g.type, g.rot))
                block(c, g.px + q[0], gy + q[1], COL[g.type], true);
            for (int[] q : Game.cells(g.type, shownRot))
                block(c, shownX + q[0], shownY + q[1], COL[g.type], false);
            if (g.piecePower >= 0) {
                int[] q = Game.cells(g.type, shownRot)[g.pieceCell];
                icon(c, shownX + q[0], shownY + q[1], g.piecePower);
            }
        }
    }

    /** Bits flying off cleared squares. */
    void drawParticles(Canvas c, float dt) {
        for (Iterator<float[]> it = parts.iterator(); it.hasNext(); ) {
            float[] q = it.next();
            if (!paused) {
                q[0] += q[2] * dt;
                q[1] += q[3] * dt;
                q[3] += 45 * dt;
                q[4] -= dt;
            }
            if (q[4] <= 0) {
                it.remove();
                continue;
            }
            int col = skin(Float.floatToRawIntBits(q[5])) & 0xffffff;
            p.setColor(col | ((int) (255 * Math.min(1, q[4] * 2)) << 24));
            float s = cell * .13f;
            r.set(
                bx + q[0] * cell - s,
                by + q[1] * cell - s,
                bx + q[0] * cell + s,
                by + q[1] * cell + s
            );
            c.drawRect(r, p);
        }
    }

    /** A red pulsing border when the stack is high. */
    void drawDanger(Canvas c, float w) {
        if (danger && !finished && !paused) {
            float beat = 0.5f + 0.5f * (float) Math.cos((heartbeat / 900f) * 2 * Math.PI);
            float h = getHeight(),
                band = 1.3f * u;
            for (int i = 0; i < 8; i++) {
                p.setColor(((int) ((35 + 110 * beat) * (1 - i / 8f)) << 24) | 0xef4444);
                float a = i * band,
                    b = a + band;
                r.set(a, a, w - a, b);
                c.drawRect(r, p);
                r.set(a, h - b, w - a, h - a);
                c.drawRect(r, p);
                r.set(a, b, b, h - b);
                c.drawRect(r, p);
                r.set(w - b, b, w - a, h - b);
                c.drawRect(r, p);
            }
        }
    }

    /** 3, 2, 1, GO. */
    void drawCountdown(Canvas c, float w) {
        if (!paused && !finished && (countdown > 0 || goFlash > 0)) {
            float frac = countdown > 0 ? ((countdown - 1) % 1000) / 1000f : goFlash / 700f;
            String label = countdown > 0 ? "" + (countdown + 999) / 1000 : "GO!";
            int alpha = (int) (255 * Math.min(1, frac * 3)) << 24;
            float size = (countdown > 0 ? 38 : 32) * u * (1 + 0.35f * frac * frac * frac);
            text(
                c,
                label,
                w / 2,
                by + cell * 10,
                size,
                alpha | (countdown > 0 ? 0xffffff : 0x4ade80)
            );
        }
    }

    /** Big text for the last clear. */
    void drawPopup(Canvas c, float w) {
        if (popup > 0 && !finished) {
            int al = (int) (255 * Math.min(1, popup * 2.5f)) << 24;
            float grow = 1 + .5f * (float) Math.pow(popup, 6),
                py = by + cell * 6 - (1 - popup) * cell * 2;
            text(
                c,
                popText,
                w / 2,
                py,
                (popText.length() > 8 ? 9.5f : 13) * u * grow,
                al | 0xffffff
            );
            if (popSub.length() > 0) text(c, popSub, w / 2, py + 11 * u, 7 * u, al | 0xfacc15);
        }
    }

    /** Score, level or time, depending on the mode. */
    void drawStats(Canvas c, float dt, float t) {
        if (mode == SPRINT) {
            text(c, "TIME", 14 * u, t + 8 * u, 4 * u, 0xff94a3b8);
            text(c, time(elapsed), 14 * u, t + 17 * u, 6 * u, 0xffffffff);
            text(c, "LEFT", 39 * u, t + 8 * u, 4 * u, 0xff94a3b8);
            text(
                c,
                "" + Math.max(0, SPRINT_LINES - g.lines),
                39 * u,
                t + 17 * u,
                7 * u,
                0xffffffff
            );
        } else {
            text(c, "SCORE", 14 * u, t + 8 * u, 4 * u, 0xff94a3b8);
            shownScore = Juice.count(shownScore, g.score, dt);
            text(c, "" + (int) shownScore, 14 * u, t + 17 * u, 6.5f * u, 0xffffffff);
            text(c, mode == BLITZ ? "TIME" : "LEVEL", 39 * u, t + 8 * u, 4 * u, 0xff94a3b8);
            long left = BLITZ_MS - elapsed;
            text(
                c,
                mode == BLITZ ? time(left + 99) : "" + g.level,
                39 * u,
                t + 17 * u,
                6.5f * u,
                mode == BLITZ && left < 10000 ? 0xfff87171 : 0xffffffff
            );
        }
    }

    /** The next piece, top right. */
    void drawNextBox(Canvas c, float t) {
        text(c, "NEXT", 66 * u, t + 6 * u, 4 * u, 0xff94a3b8);
        float ns = 3.6f * u;
        for (int[] q : Game.cells(g.next, 0)) {
            float ox = 66 * u - (g.next < 2 ? 2 : 1.5f) * ns,
                oy = t + (g.next == 0 ? 6.5f : 9) * u;
            p.setColor(skin(COL[g.next]));
            r.set(
                ox + q[0] * ns + 2,
                oy + q[1] * ns + 2,
                ox + (q[0] + 1) * ns - 2,
                oy + (q[1] + 1) * ns - 2
            );
            c.drawRoundRect(r, ns * .2f, ns * .2f, p);
        }
        if (g.nextPower >= 0) text(
            c,
            Powerups.ICON[g.nextPower],
            74.5f * u,
            t + 15.5f * u,
            6 * u,
            0xffffffff
        );
    }

    /** Pause button and the line under the board. */
    void drawFooter(Canvas c, float w) {
        p.setColor(0xff1e293b);
        c.drawRoundRect(pauseBtn, 3 * u, 3 * u, p);
        text(c, "II", pauseBtn.centerX(), pauseBtn.centerY() + 2.2f * u, 6 * u, 0xffe2e8f0);
        String status = mode == PARTY ? status() : "";
        if (status.length() > 0) text(
            c,
            status,
            w / 2,
            by + cell * Game.H + 8.5f * u,
            6 * u,
            0xffffffff
        );
        else text(
            c,
            "tap: rotate   drag: move   flick down: drop",
            w / 2,
            by + cell * Game.H + 7.5f * u,
            3.6f * u,
            0xff64748b
        );
    }

    /** The pause menu. */
    void drawPauseOverlay(Canvas c, float w) {
        if (paused) {
            p.setColor(0xcc0b0f19);
            r.set(0, 0, w, getHeight());
            c.drawRect(r, p);
            float cy = mainBtn.top - 24 * u;
            text(c, "PAUSED", w / 2, cy - 20 * u, 14 * u, 0xffffffff);
            button(c, mainBtn, "Resume", 0xff4338ca, 0xffffffff);
            button(c, homeBtn, "Home", 0xff1e293b, 0xffe2e8f0);
        }
    }
}
