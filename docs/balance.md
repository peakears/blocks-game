# Balance notes

`./balance.sh runs=4000 noise=0.5 shop=smart` plays the Tower with a bot and prints win rates.
The bot plays tidy Tetris (fewest holes, lowest stack) and uses swaps and Sweeps. `noise` is the
share of moves where it plays a random good-looking move instead of the best one, so it stands in
for skill: 0.3 is sharp, 0.5 is decent, 0.7 is casual. Options: `shop=none|random|smart`,
`charm=ID` (start with a charm), `folk=ID` (force a character; `-2` for none), `lord=ID` (the only
Landlord charm it will buy; `-1` for none), `hard=1` (prefers tough fights), `gift=0`.

**What it can't tell us:** it ignores rotation kicks and reaction time, it is not calibrated to
real players, and it does not choose charms by synergy. Treat the numbers as "which things stand
out", not as exact win rates. Differences under ~3 points are noise at 4000 runs.

## Findings (Dec 2026, build 0.7.0-dev6)

**Skill ladder** (smart shop): Landlord win rate is 86% at noise 0.3, 66% at 0.5, 46% at 0.7.
Skill matters a lot, which is what we want.

**The shop is the game.** With no shop the bot reaches the Landlord 8% of the time (floor 2 is won
15% of the time). With a shop it is 96%. But buying in a smart order versus a random order only
moves the Landlord win rate 66% to 61%, so choices matter less than owning charms at all.

**Floor 1 is a freebie.** It is won 99-100% of the time with about 10 of 30 pieces to spare, even
with no shop and at casual skill. That means floor 1 characters (Boyg, Troll guard, Hummer) have
no measurable effect.

**Charm strength** (start with that charm, smart shop, noise 0.6, Landlord win rate; no charm is 56%):

| Charm          | Win % | Charm            | Win % |
| -------------- | ----- | ---------------- | ----- |
| Cheapskate     | 74    | Double Dip       | 61    |
| Grieg's Violin | 73    | Basement Dweller | 61    |
| Red Scare      | 71    | Minimalist       | 61    |
| Purist         | 60    | Procrastinator   | 57    |

Cheapskate, Violin and Red Scare are worth about 15-18 points. The rest are worth 1-5. Early on
with an empty bag, Minimalist is huge (+10 mult, 92% win with no shop), but it fades as you buy.

**Landlord charms don't pay for themselves.** Offering the bot only one of Rent Control, Lease
Loophole, Noise Complaint or Master Key before the Landlord gives 56-58%, against 59% when it buys
none (and spends the 10 coins on an ordinary charm). The bot can't use Noise Complaint's frozen
window on purpose, so a human might get more, but this is the weakest part of the shop.

**Characters** (the floor they live on, smart shop, noise 0.5, win rate on first try vs no character):

- The Bard is the only twist that bites: floor 2 is 89% against 98%, and about 4 fewer spare pieces.
- Mrs. Webb makes floor 3 **easier** (88% against 84%, 3 more spare pieces). The webbed rows each
  have a hole, so they are free extra lines.
- Sir Resting, the Button Moulder, the Mimic and the Polite Rat are within noise.

**Tough fights are worth taking.** Preferring them raised the Landlord win rate from 57% to 61%
even though floor 2 and 3 deaths went up by about 4 points. Double coins and a guaranteed upgrade
outweigh the 1.25x target. Nothing is wrong with that, but it means "tough" isn't much of a risk
while you have hearts.

## Ideas, not yet done

- Floor 1: raise the target or cut pieces so it can be lost, or accept it as the tutorial and let
  the floor 1 characters be flavour.
- Webb: webbed rows should not score as lines (or start staggered so one piece can't clear two).
- Sir Resting, Moulder, Mimic, Rat: stronger twists, or leave them as flavour and accept it.
- Cheapskate, Violin, Red Scare: either lift the rest or trim these three.
- Landlord charms: stronger effects, or a lower price.
- Log each real run (floor reached, charms, outcome) on the phone so the bot can be calibrated
  against how you actually play.
