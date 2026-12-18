package com.blocks.game;

import java.util.Random;

/** The people and creatures on the floors between bosses: one per floor, each with a small twist. */
final class Folk {

    private Folk() {}

    static final int BOYG = 0,
        TROLL = 1,
        HUMMER = 2,
        BARD = 3,
        KNIGHT = 4,
        MOULDER = 5,
        WEBB = 6,
        MIMIC = 7,
        RAT = 8;

    /** Who might be on floors 1, 2 and 3. */
    static final int[][] BY_FLOOR = {
        { BOYG, TROLL, HUMMER },
        { BARD, KNIGHT, MOULDER },
        { WEBB, MIMIC, RAT },
    };

    static final String[] NAME = {
        "The Boyg",
        "Troll guard",
        "The Hummer",
        "The Bard",
        "Sir Resting",
        "The Button Moulder",
        "Mrs. Webb",
        "The Mimic",
        "The Polite Rat",
    };

    static final String[] ARRIVE = {
        "\"Go round about.\"",
        "\"Halt. Who goes... you're not on the list.\"",
        "\"Sorry. Is it in my head or in yours?\"",
        "\"I'll show you how music is done.\"",
        "\"I'm not stuck. I'm resting.\"",
        "\"Is that a button? Hold still.\"",
        "\"Mind the web. It's load-bearing.\"",
        "\"Stairs this way! Come on up!\"",
        "\"Excuse me. Are you with the Landlord? I'm not here.\"",
    };

    static final String[] DEFEAT = {
        "\"...fine. Straight through, then.\"",
        "\"Union says that's my break.\"",
        "\"Oh. It stopped. ...no, it's back.\"",
        "\"It was a bit flat. The tower, I mean.\"",
        "\"...do you know any way out?\"",
        "\"You're not ready for the ladle. Not yet.\"",
        "\"Fine. Take it. It was ugly anyway.\"",
        "\"...it was a nice stairwell, though.\"",
        "\"If he asks, I moved out. In 1923.\"",
    };

    /** The twist, in two short lines for the intro. */
    static final String[][] TWIST = {
        { "You can't see what's coming.", "Your NEXT pieces are hidden." },
        { "A stone pillar stands in the middle", "of the board. Play around it." },
        { "Every third piece is a repeat", "of the one before." },
        { "Single lines score half.", "Clear two or more at once." },
        { "Armour. Your first 3 clears", "score half." },
        { "Every 6th piece, he melts one of", "your squares into gray junk." },
        { "The bottom two rows are webbed up", "with junk. The board is shorter." },
        { "Once, your NEXT preview", "shows the wrong piece." },
        { "Every 6th piece, he nibbles", "one of your coins." },
    };

    /** What changes on a tough fight. */
    static final String[] TOUGH = {
        "Tough fight: you can't see where a piece will land either.",
        "Tough fight: the pillar is five squares tall.",
        "Tough fight: every other piece is a repeat.",
        "Tough fight: single lines score a quarter.",
        "Tough fight: the first 5 clears score half.",
        "Tough fight: he melts a square every 4th piece.",
        "Tough fight: three rows of web.",
        "Tough fight: it lies twice.",
        "Tough fight: he nibbles every 4th piece.",
    };

    /** A few words for the header while you play. */
    static final String[] SHORT = {
        "fog: NEXT is hidden",
        "pillar in the way",
        "earworm: repeats",
        "singles score half",
        "armour on clears",
        "melts your squares",
        "webbed bottom rows",
        "the preview may lie",
        "nibbles your coins",
    };

    /** Which character is on a floor of a run. A seed of 0 means a run without characters. */
    static int at(long seed, int floor) {
        if (seed == 0 || floor < 0 || floor >= BY_FLOOR.length) return -1;
        int[] options = BY_FLOOR[floor];
        return options[new Random(seed * 31 + floor).nextInt(options.length)];
    }
}
