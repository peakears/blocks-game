# Crescendo Tower design

The plan for the roguelike mode. It changes as we playtest. See [story.md](story.md) for the lore and [roadmap.md](roadmap.md) for status.

## The pitch

Balatro, but with falling blocks, and you're climbing a tower to fight Edvard Grieg. You build a ridiculous scoring engine, plan your way through puzzle floors, then survive boss floors in real time.

## A run

About 20 minutes. 12 floors: three acts of three puzzle rounds and a boss, with Grieg always last. The board resets on every floor. Missing a target or topping out ends the run.

- **Puzzle floors** have no gravity. You get a limited number of pieces to hit a target score, see the next 3 pieces, and press Place to lock one in. No undo and no hold slot by default.
- **Boss floors** have gravity and show 1 piece ahead. Your score is damage against the boss's health bar. At half health they enter a second phase.

Every clear scores points x mult. Base points: single 10, double 30, triple 60, Crescendo (four lines) 120.

## Charms, Tools and Mods

- **Charms** are passive, 5 slots. For example Purist: +4 mult on Crescendos.
- **Tools** are single use. The Party mode powerups become Tools.
- **Mods** permanently change your bag or your rules, such as removing S-pieces or unlocking a hold slot.

## Custom pieces (being tested in Lab)

Your pieces are your deck. You pick which to play from a hand of 3, socket bonuses into individual squares (Gold, Mult, Bomb, Anchor, Glass) and reshape them (Saw, Glue, Photocopier).

## Sketchy Steve

A shady dealer with one absurd item in every shop. Always strong, always with a catch.

| Deal              | You get          | The catch                    |
| ----------------- | ---------------- | ---------------------------- |
| Blindfold         | x5 mult          | You can't see the next piece |
| Payday Loan       | 50 coins now     | All targets are 25% higher   |
| The Monkey's Paw  | Every piece is I | You can't rotate             |
| Grieg's Contract  | Any Charm, free  | Grieg is now every boss      |
| Squatter's Rights | x4 mult          | Your board never resets      |

Turn down five of his deals in a row and he becomes a secret boss.

## Bosses

| Boss         | The rule it breaks                                                                                  |
| ------------ | --------------------------------------------------------------------------------------------------- |
| The Janitor  | Sweeps your board one column left every 15 seconds                                                  |
| The Landlord | Turn-based. Clear 2 lines before rent is due or take junk and a strike. 3 strikes: 15s in real time |
| The Magician | Hides your next piece, and sometimes lies about it                                                  |
| The Referee  | Singles don't count                                                                                 |
| Edvard Grieg | Music and gravity speed up, then the board flips                                                    |

Bosses are turn-based by default and show what they are about to do. Real time is the punishment,
so it can be seen coming and played around. Each boss twists it differently: the Janitor turns the
lights off (a flashlight around the piece, an outline of the stack, lightning now and then), the
Referee has a speed-round penalty box, and Grieg flips between the two when the crescendo hits.

Every floor gives you 3 swaps (trade your piece for the next one, and an Incredible hit on a boss gives one back). Some of a boss's junk has a powerup inside: clear it and it goes into a bar that holds three, to use whenever you like.

## Between runs

New Charms and Mods unlock, along with starting bags: The Regular, The Architect, The Degenerate, The Irishman and The Composer. No permanent stat upgrades. A first win unlocks Endless and Hard, and beating Hard unlocks Grieg Mode.

## Tower difficulty targets

For a player who knows the game, the share of runs that should get past each floor:

| Floor 1 | Floor 2 | Floor 3 | The Landlord |
| ------- | ------- | ------- | ------------ |
| 80%     | 55%     | 35%     | 20%          |

The numbers in `Rogue.java` were tuned with a bot (two-piece lookahead) to land close to this. Bot
results are a starting point; playtests decide. When retuning, look for a floor where runs pile up
and die: that floor is a wall.
