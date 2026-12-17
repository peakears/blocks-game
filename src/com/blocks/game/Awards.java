package com.blocks.game;

/** Picks the award shown on the game over screen. First match wins. */
public final class Awards {

    private Awards() {}

    public static String[] pick(Game g, long elapsedMs) {
        if (g.griegsSurvived > 0) return award("Survived Grieg", "You have seen things");
        if (g.saves > 0) return award("Should be dead", "And yet");
        if (g.used[Powerups.REWIND] > 0) return award("Time criminal", "The past was a suggestion");
        if (g.used[Powerups.BOMB] >= 3) return award("Bomb enthusiast", "We have some questions");
        if (g.lines >= 100) return award("Touch grass", "Respectfully");
        if (g.tetrises >= 4) return award("Long boy respecter", "You waited. It paid off");
        if (g.maxCombo >= 4) return award("Combo merchant", "Business is good");
        if (g.lines == 0) return award("Technically played Tetris", "Blocks were involved");
        if (elapsedMs < 30000) return award(
            "Speedrunning failure",
            "A new personal best, in a way"
        );
        return award("Respectable, honestly", "No notes");
    }

    private static String[] award(String title, String line) {
        return new String[] { title, line };
    }
}
