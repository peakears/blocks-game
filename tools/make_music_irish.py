#!/usr/bin/env python3
"""8-bit Irish jig arrangement of Korobeiniki (traditional)."""
import math, random, struct, sys, wave
R, BPM, SHIFT = 16000, 122, 5
S = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "G#": 8, "A": 9, "B": 11}
def freq(note):
    midi = 12 * (int(note[-1]) + 1) + S[note[:-1]] + SHIFT
    return 440 * 2 ** ((midi - 69) / 12)
melody = """E5:2 B4:1 C5:1 D5:2 C5:1 B4:1 A4:2 A4:1 C5:1 E5:2 D5:1 C5:1
B4:3 C5:1 D5:2 E5:2 C5:2 A4:2 A4:4
R:1 D5:2 F5:1 A5:2 G5:1 F5:1 E5:3 C5:1 E5:2 D5:1 C5:1
B4:2 B4:1 C5:1 D5:2 E5:2 C5:2 A4:2 A4:2 R:2"""
chords = ["E A", "A A", "E E", "A A", "D D", "C A", "E E", "A A"]
roots = {"A": "A", "C": "C", "D": "D", "E": "E"}
unit = 60 / BPM / 3                      # one jig eighth
warp = lambda p: 3 * (p // 2) + 2 * (p % 2)  # straight eighths -> long-short jig lilt
loop = 96
n = int(R * unit * loop * 2)
out = [0.0] * n
def add(start, length, f, vol, fn, gate=0.92, vib=0):
    a, b = int(R * unit * start), min(n, int(R * unit * (start + length * gate)))
    ph = 0
    for i in range(a, b):
        t = i - a
        ph += f * (1 + vib * math.sin(2 * math.pi * 5.5 * t / R) * min(1, t / 3000)) / R
        out[i] += vol * min(1, t / 90, (b - i) / 250) * fn(ph % 1)
whistle = lambda p: 0.65 * (4 * abs(p - 0.5) - 1) + 0.35 * (1 if p < 0.5 else -1)
pipe = lambda p: 1 if p < 0.25 else -0.33
tri = lambda p: 4 * abs(p - 0.5) - 1
up = {"A4": "B4", "B4": "C5", "C5": "D5", "D5": "E5", "E5": "F5", "F5": "G5", "G5": "A5", "A5": "B5"}
random.seed(7)
for rep in range(2):
    off, pos = rep * loop, 0
    for tok in melody.split():
        note, d = tok.split(":"); d = int(d)
        if note != "R":
            s, e = warp(pos), warp(pos + d)
            if d >= 2:  # a "cut": quick grace note from above
                add(off + s, 0.22, freq(up[note]), 0.17, whistle, 1)
                add(off + s + 0.22, e - s - 0.22, freq(note), 0.21, whistle, vib=0.006)
            else:
                add(off + s, e - s, freq(note), 0.21, whistle)
        pos += d
    assert pos == 64
    for bar, pair in enumerate(chords):
        for half, c in enumerate(pair.split()):
            for k in range(2):
                t = off + bar * 12 + half * 6 + k * 3
                add(t, 2.7, freq(roots[c] + "2"), 0.14, tri)
                if rep:  # pipes join on the second time through
                    add(t, 2.7, freq(roots[c] + "4"), 0.035, pipe)
    add(off, loop, freq("A2"), 0.035, pipe, 1)   # drone
    add(off, loop, freq("E3"), 0.022, pipe, 1)
    for u in range(loop):  # bodhran
        a = int(R * unit * (off + u))
        strong = u % 3 == 0
        for i in range(a, min(n, a + int(R * (0.11 if strong else 0.05)))):
            t = (i - a) / R
            if strong: out[i] += 0.20 * math.sin(2 * math.pi * (95 - 180 * t) * t) * math.exp(-28 * t)
            else: out[i] += (0.045 if u % 3 == 2 else 0.028) * random.uniform(-1, 1) * math.exp(-75 * t)
with wave.open("res/raw/music_irish.wav", "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
    w.writeframes(struct.pack(f"<{n}h", *(int(max(-1, min(1, x)) * 32767) for x in out)))
print(f"{n / R:.1f}s, peak {max(map(abs, out)):.2f}")
