#!/usr/bin/env python3
"""8-bit disco funk arrangement of Korobeiniki (traditional)."""
import math, random, struct, sys, wave
R, BPM, SHIFT = 16000, 114, 5
S = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "G#": 8, "A": 9, "B": 11}
def freq(note):
    midi = 12 * (int(note[-1]) + 1) + S[note[:-1]] + SHIFT
    return 440 * 2 ** ((midi - 69) / 12)
melody = """E5:2 B4:1 C5:1 D5:2 C5:1 B4:1 A4:2 A4:1 C5:1 E5:2 D5:1 C5:1
B4:3 C5:1 D5:2 E5:2 C5:2 A4:2 A4:4
R:1 D5:2 F5:1 A5:2 G5:1 F5:1 E5:3 C5:1 E5:2 D5:1 C5:1
B4:2 B4:1 C5:1 D5:2 E5:2 C5:2 A4:2 A4:2 R:2"""
chords = ["E A", "A A", "E E", "A A", "D D", "C A", "E E", "A A"]
triads = {"A": "ACE", "C": "CEG", "D": "DFA", "E": "EG#B"}
names = {"A": ["A","C","E"], "C": ["C","E","G"], "D": ["D","F","A"], "E": ["E","G#","B"]}
e8 = 60 / BPM / 2
def at(p):  # position in eighths -> seconds, with a light swing on the off-sixteenths
    six = p * 2
    return six * e8 / 2 + (0.16 * e8 / 2 if round(six) % 2 else 0)
INTRO, BARS = 2, 10
n = int(R * e8 * 8 * BARS)
out = [0.0] * n
def add(start, length, f, vol, fn, gate=0.9, decay=0):
    a, b = int(R * at(start)), min(n, int(R * at(start + length * gate)))
    ph = 0
    for i in range(a, b):
        t = i - a; ph += f / R
        out[i] += vol * min(1, t / 40, (b - i) / 160) * math.exp(-decay * t / R) * fn(ph % 1, t / R)
pulse = lambda p, t: 1 if p < 0.25 else -0.33
slap = lambda p, t: 0.7 * (4 * abs(p - 0.5) - 1) + 0.5 * math.exp(-30 * t) * (1 if p < 0.5 else -1)
def wah(p, t):
    w = 0.12 + 0.33 * abs(math.sin(t * 14))
    return 1 if p < w else -w / (1 - w)
random.seed(11)
def drum(pos, kind):
    a = int(R * at(pos))
    dur = {"kick": .16, "snare": .15, "hat": .035, "open": .12}[kind]
    for i in range(a, min(n, a + int(R * dur))):
        t = (i - a) / R
        if kind == "kick": x = .34 * math.sin(2 * math.pi * (120 * t - 260 * t * t)) * math.exp(-18 * t)
        elif kind == "snare": x = (.17 * random.uniform(-1, 1) + .08 * math.sin(2*math.pi*190*t)) * math.exp(-26 * t)
        elif kind == "hat": x = .045 * random.uniform(-1, 1) * math.exp(-110 * t)
        else: x = .06 * random.uniform(-1, 1) * math.exp(-28 * t)
        out[i] += x
for bar in range(BARS):
    o = bar * 8
    for q in range(4):
        drum(o + 2*q, "kick"); drum(o + 2*q + 1, "open")
        if q % 2: drum(o + 2*q, "snare")
    for s in range(16):
        if s % 4 != 2: drum(o + s / 2, "hat")
    pair = chords[(bar - INTRO) % 8 if bar >= INTRO else 1].split()
    for half, c in enumerate(pair):
        root, _, fifth = names[c]; h = o + half * 4
        for pos, note, oc, d in [(0, root, 2, .9), (1, root, 3, .45), (1.5, root, 3, .45), (2.5, fifth, 2, .5), (3, root, 3, .5), (3.5, fifth, 2, .5)]:
            add(h + pos, d, freq(note + str(oc)), 0.17, slap, decay=4)
        if bar >= 1:
            for pos in (1, 2.5, 3):
                for nn in names[c]:
                    add(h + pos, .42, freq(nn + "4"), 0.028, wah, decay=7)
pos = INTRO * 8
for tok in melody.split():
    note, d = tok.split(":"); d = int(d)
    if note != "R": add(pos, d, freq(note), 0.175, pulse, 0.72 if d < 3 else 0.88)
    pos += d
assert pos == BARS * 8
peak = max(map(abs, out)); g = min(1, 0.9 / peak)
with wave.open("res/raw/music_funk.wav", "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
    w.writeframes(struct.pack(f"<{n}h", *(int(x * g * 32767) for x in out)))
print(f"{n / R:.1f}s, peak {peak:.2f}")
