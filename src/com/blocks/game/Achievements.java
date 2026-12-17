package com.blocks.game;

/** All-time stats, the achievements they count toward, and the themes those unlock. */
public final class Achievements {

    private Achievements() {}

    // stats
    public static final int LINES = 0,
        GAMES = 1,
        TETRISES = 2,
        POWERUPS = 3;
    public static final int CLOVERS = 4,
        GRIEGS = 5,
        SAVES = 6,
        BEST_COMBO = 7,
        LANDLORDS = 8,
        FLOOR_ONE_DEATHS = 9,
        LAST_PIECE_WINS = 10;
    static final String[] KEY = {
        "stat_lines",
        "stat_games",
        "stat_tetrises",
        "stat_powerups",
        "stat_clovers",
        "stat_griegs",
        "stat_saves",
        "stat_best_combo",
        "stat_landlords",
        "stat_floor_one_deaths",
        "stat_last_piece_wins",
    };

    public static final class Achievement {

        final String title, desc;
        final int stat, target, theme;
        boolean secret;

        Achievement secret() {
            secret = true;
            return this;
        }

        Achievement(String title, String desc, int stat, int target, int theme) {
            this.title = title;
            this.desc = desc;
            this.stat = stat;
            this.target = target;
            this.theme = theme;
        }

        boolean done(int[] stats) {
            return stats[stat] >= target;
        }
    }

    // Targets are easy to tweak. theme is an index into THEMES, or -1 for bragging rights.
    static final Achievement[] ALL = {
        new Achievement("Handheld", "Clear 100 lines", LINES, 100, 1),
        new Achievement("Electric", "Get 25 Crescendos", TETRISES, 25, 2),
        new Achievement("Party animal", "Set off 50 powerups", POWERUPS, 50, 3),
        new Achievement("Luck of the Irish", "Set off 10 clovers", CLOVERS, 10, 4),
        new Achievement("Mountain King", "Survive Grieg 5 times", GRIEGS, 5, 5),
        new Achievement("Warming up", "Finish 10 games", GAMES, 10, -1),
        new Achievement("Regular", "Finish 100 games", GAMES, 100, -1),
        new Achievement("Combo merchant", "Get a x5 combo", BEST_COMBO, 5, -1),
        new Achievement("Cheated death", "Use Second wind 5 times", SAVES, 5, -1),
        new Achievement("Line cook", "Clear 1,000 lines", LINES, 1000, -1),
        new Achievement("Seek help", "Clear 10,000 lines", LINES, 10000, -1),
        new Achievement("Noise complaint", "Beat the Landlord", LANDLORDS, 1, -1).secret(),
        new Achievement(
            "Short tour",
            "Die on floor 1 of the tower",
            FLOOR_ONE_DEATHS,
            1,
            -1
        ).secret(),
        new Achievement(
            "Buzzer beater",
            "Clear a floor with your last piece",
            LAST_PIECE_WINS,
            1,
            -1
        ).secret(),
    };

    public static final class Theme {

        final String name;
        final int bg, board;
        final int[] blocks;

        Theme(String name, int bg, int board, int[] blocks) {
            this.name = name;
            this.bg = bg;
            this.board = board;
            this.blocks = blocks;
        }
    }

    static final Theme[] THEMES = {
        new Theme(
            "Classic",
            0x0b0f19,
            0x151c2e,
            new int[] {
                0xff22d3ee, 0xfffacc15, 0xffc084fc, 0xff4ade80, 0xfff87171, 0xff60a5fa, 0xfffb923c,
            }
        ),
        new Theme(
            "Game Boy",
            0x0f380f,
            0x1d4a1d,
            new int[] {
                0xff9bbc0f, 0xffcadc9f, 0xff8bac0f, 0xffb5cc4a, 0xff6f9a1a, 0xff7ea51c, 0xffa8c64e,
            }
        ),
        new Theme(
            "Neon",
            0x05000d,
            0x12001f,
            new int[] {
                0xff00fff0, 0xfff8ff00, 0xffd000ff, 0xff39ff14, 0xffff0054, 0xff2d5bff, 0xffff7b00,
            }
        ),
        new Theme(
            "N64",
            0x1a1a1f,
            0x2b2b33,
            new int[] {
                0xff1e88e5, 0xfffdd835, 0xff8e24aa, 0xff43a047, 0xffe53935, 0xff3949ab, 0xfffb8c00,
            }
        ),
        new Theme(
            "Irish",
            0x062b16,
            0x0c3f22,
            new int[] {
                0xff34d399, 0xfffbbf24, 0xfff0fdf4, 0xff22c55e, 0xfff97316, 0xff15803d, 0xffa3e635,
            }
        ),
        new Theme(
            "Mountain King",
            0x140607,
            0x260b0e,
            new int[] {
                0xffb91c1c, 0xffd4a017, 0xff7f1d1d, 0xff9f1239, 0xffef4444, 0xff6b21a8, 0xffc2410c,
            }
        ),
        new Theme(
            "Christmas",
            0x07121f,
            0x0d1f33,
            new int[] {
                0xff15803d, 0xffd4a017, 0xffb91c1c, 0xff22a34a, 0xffe11d48, 0xff1d4ed8, 0xffdc2626,
            }
        ),
        new Theme(
            "New Year's",
            0x06040f,
            0x120d24,
            new int[] {
                0xffe5e7eb, 0xfffde047, 0xffd4a017, 0xfff5d0fe, 0xfff59e0b, 0xff93c5fd, 0xfffef3c7,
            }
        ),
    };

    static boolean unlocked(int theme, int[] stats) {
        if (theme == 0) return true;
        for (Achievement a : ALL) if (a.theme == theme) return a.done(stats);
        return false;
    }

    /** Snapshot of the stats one game has produced so far. */
    static int[] of(Game g) {
        int[] s = new int[KEY.length];
        s[LINES] = g.lines;
        s[TETRISES] = g.tetrises;
        for (int n : g.used) s[POWERUPS] += n;
        s[CLOVERS] = g.used[Powerups.CLOVER];
        s[GRIEGS] = g.griegsSurvived;
        s[SAVES] = g.saves;
        s[BEST_COMBO] = g.maxCombo;
        return s;
    }

    /** Adds what happened since the last snapshot. Best combo is a maximum, the rest are sums. */
    static void merge(int[] total, int[] before, int[] now) {
        for (int i = 0; i < total.length; i++) if (i == BEST_COMBO) total[i] = Math.max(
            total[i],
            now[i]
        );
        else if (i != GAMES) total[i] += Math.max(0, now[i] - before[i]);
    }
}
