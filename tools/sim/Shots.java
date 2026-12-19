package com.blocks.game;

import android.os.SystemClock;
import android.view.MotionEvent;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;
import javax.imageio.*;

public class Shots {

    static GameView v;
    static android.graphics.Canvas c = new android.graphics.Canvas();
    static long t = 1000;

    static void ev(int a, float x, float y) {
        SystemClock.t = t;
        MotionEvent e = new MotionEvent();
        e.a = a;
        e.x = x;
        e.y = y;
        v.onTouchEvent(e);
    }

    static void tap(android.graphics.RectF r) {
        ev(0, r.centerX(), r.centerY());
        t += 80;
        ev(1, r.centerX(), r.centerY());
    }

    static void frames(int n) {
        for (int i = 0; i < n; i++) {
            t += 16;
            SystemClock.t = t;
            v.onDraw(c);
        }
    }

    static void ok(String n, boolean b) {
        System.out.println((b ? "PASS " : "FAIL ") + n);
    }

    static BufferedImage shot() {
        BufferedImage im = new BufferedImage(540, 1140, 1);
        c.g = im.createGraphics();
        c.g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        c.g.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BILINEAR
        );
        frames(1);
        c.g = new BufferedImage(540, 1140, 1).createGraphics();
        return im;
    }

    static int lastTrack = 99;
    static int buzz;
    static android.content.SharedPreferences store = new android.content.SharedPreferences();

    static void boot() {
        v = new GameView(
            new android.content.Context() {
                public android.content.SharedPreferences getSharedPreferences(String n, int m) {
                    return store;
                }
            },
            new Feedback() {
                public void sound(int i) {}

                public void sound(int i, float r) {}

                public void muffle(boolean b) {}

                public void vibrate(int ms) {
                    buzz++;
                }

                public void music(int k, boolean p, float s) {}
            }
        );
        v.month = 5;
        v.theme = 0;
        frames(5);
    }

    static String outDir = "shots";
    static int n = 0;

    static void snap(String name) throws Exception {
        File d = new File(outDir);
        d.mkdirs();
        ImageIO.write(shot(), "png", new File(d, String.format("%02d-%s.png", n++, name)));
    }

    static void seed(Rogue r, long s) throws Exception {
        java.lang.reflect.Field f = Game.class.getDeclaredField("rng");
        f.setAccessible(true);
        ((java.util.Random) f.get(r.g)).setSeed(s);
        r.g.reset();
        r.g.events = 0;
    }

    static void seedGame(Game g, long s) throws Exception {
        java.lang.reflect.Field f = Game.class.getDeclaredField("rng");
        f.setAccessible(true);
        ((java.util.Random) f.get(g)).setSeed(s);
        g.reset();
        g.events = 0;
    }

    static void fixedBoard(Game g) {
        g.board = new int[20][10];
        for (int y = 14; y < 20; y++) for (int x = 0; x < 10; x++) if (
            (x + y) % 4 != 0 && x != 3 + (y % 3)
        ) g.board[y][x] = 1 + ((x * 3 + y) % 7);
    }

    static long folkSeed(int floor, int id) {
        long s = 1;
        while (Folk.at(s, floor) != id) s += 2;
        return s;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) outDir = a[0];
        c.g = new BufferedImage(540, 1140, 1).createGraphics();
        boot();
        v.rng.setSeed(1);
        snap("home");
        // ---- classic ----
        v.start();
        seedGame(v.g, 21);
        frames(250);
        snap("classic-play");
        v.paused = true;
        frames(10);
        snap("classic-pause");
        v.paused = false;
        v.g.board = new int[20][10];
        for (int y = 8; y < 20; y++) for (int x = 0; x < 10; x++) if (x != 4) v.g.board[y][x] =
            1 + ((x + y) % 7);
        frames(30);
        snap("classic-danger");
        v.g.over = true;
        frames(200);
        snap("classic-over");
        v.goHome();
        frames(30);
        // ---- Tower ----
        tap(v.towerBtn);
        frames(60);
        TowerScreen w = v.tower;
        w.rng.setSeed(1);
        w.run = new Rogue(new Rng(5));
        w.run.cast.seed = folkSeed(0, Folk.BOYG);
        seed(w.run, 11);
        w.mother = true;
        frames(30);
        snap("tower-gift");
        tap(w.giftCards[0]);
        frames(60);
        snap("tower-intro");
        tap(w.mainBtn);
        frames(30);
        fixedBoard(w.run.g);
        frames(10);
        snap("tower-play");
        w.paused = true;
        frames(20);
        snap("tower-pause");
        w.paused = false;
        frames(5);
        w.run.score = w.run.target();
        w.run.winFloor();
        w.intro = false;
        frames(40);
        snap("tower-pick");
        w.run.pick(0);
        for (int s = 0; s < 7; s++) if (w.run.upgrade(s)) break;
        w.intro = false;
        frames(240);
        snap("tower-shop-charms");
        w.shopTab = 1;
        frames(10);
        snap("tower-shop-upgrade");
        w.shopTab = 2;
        frames(10);
        snap("tower-shop-shapes");
        w.shopTab = 0;
        w.run.next();
        frames(40);
        snap("tower-map");
        w.run.choose(0);
        frames(40);
        snap("tower-next-floor");
        w.run.lose("Out of pieces");
        frames(40);
        snap("tower-retry");
        w.run.hearts = 1;
        w.run.lose("Out of pieces");
        frames(40);
        snap("tower-lost");
        w.run = new Rogue(new Rng(6));
        w.run.cast.seed = folkSeed(2, Folk.WEBB);
        w.run.floor = 2;
        w.run.roomKind = TowerMap.HARD;
        w.run.startFloor();
        seed(w.run, 12);
        w.intro = true;
        w.phaseMs = 0;
        frames(60);
        snap("tower-tough-intro");
        frames(60);
        tap(w.mainBtn);
        frames(60);
        snap("tower-web-play");
        w.run.floor = 3;
        w.run.startFloor();
        seed(w.run, 13);
        w.intro = true;
        w.phaseMs = 0;
        frames(60);
        snap("tower-boss-intro");
        frames(60);
        tap(w.mainBtn);
        frames(60);
        fixedBoard(w.run.g);
        w.run.hp = 3300;
        w.run.lord.strikes = 2;
        frames(10);
        snap("tower-boss-play");
        w.run.lord.mode = Landlord.NOTICE;
        w.run.lord.noticeMs = 1500;
        frames(30);
        snap("tower-boss-notice");
        w.run.hp = 0;
        w.run.phase = Rogue.WON;
        frames(60);
        snap("tower-boss-won");
        // ---- Lab ----
        v.dev = true;
        v.home = true;
        v.startLab();
        frames(40);
        LabScreen l = v.lab;
        l.run = new Lab(new Rng(9));
        l.mother = true;
        frames(30);
        snap("lab-gift");
        tap(l.giftCards[0]);
        frames(60);
        snap("lab-intro-or-play");
        l.intro = false;
        frames(10);
        snap("lab-play");
        l.paused = true;
        frames(20);
        snap("lab-pause");
        l.paused = false;
        l.run.phase = Lab.REWARD;
        frames(40);
        snap("lab-reward");
        System.out.println("wrote " + n + " screens to " + outDir);
    }
}
