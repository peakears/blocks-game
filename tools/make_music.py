#!/usr/bin/env python3
"""Renders res/raw/music.wav: our own 8-bit arrangement of Korobeiniki (traditional, 19th c.)."""
import struct, wave
R, BPM, SHIFT = 16000, 152, 5  # sample rate, tempo, semitones up from A minor
S = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "G#": 8, "A": 9, "B": 11}
def freq(note):
    midi = 12 * (int(note[-1]) + 1) + S[note[:-1]] + SHIFT
    return 440 * 2 ** ((midi - 69) / 12)
melody = """E5:2 B4:1 C5:1 D5:2 C5:1 B4:1 A4:2 A4:1 C5:1 E5:2 D5:1 C5:1
B4:3 C5:1 D5:2 E5:2 C5:2 A4:2 A4:4
R:1 D5:2 F5:1 A5:2 G5:1 F5:1 E5:3 C5:1 E5:2 D5:1 C5:1
B4:2 B4:1 C5:1 D5:2 E5:2 C5:2 A4:2 A4:2 R:2"""
chords = ["E A", "A A", "E E", "A A", "D D", "C A", "E E", "A A"]
roots = {"A": ("A", "C", "E"), "C": ("C", "E", "G"), "D": ("D", "F", "A"), "E": ("E", "G#", "B")}
eighth = 60 / BPM / 2
n = int(R * eighth * 64)
out = [0.0] * n
def add(start, length, f, vol, wavef, gate):
    a, b = int(R * eighth * start), int(R * eighth * (start + length * gate))
    for i in range(a, min(b, n)):
        t = i - a
        env = min(1, t / 60, (b - i) / 250)
        out[i] += vol * env * wavef((t * f / R) % 1)
pulse = lambda p: 1 if p < 0.25 else -0.33
square = lambda p: 1 if p < 0.5 else -1
tri = lambda p: 4 * abs(p - 0.5) - 1
pos = 0
for tok in melody.split():
    note, d = tok.split(":"); d = int(d)
    if note != "R": add(pos, d, freq(note), 0.20, pulse, 0.9)
    pos += d
assert pos == 64, pos
for bar, pair in enumerate(chords):
    for half, c in enumerate(pair.split()):
        notes = roots[c]
        for k in range(4):
            t = bar * 8 + half * 4 + k
            add(t, 1, freq(notes[0] + ("2" if k % 2 == 0 else "3")), 0.17, tri, 0.85)
            add(t, 1, freq(notes[[0, 1, 2, 1][k]] + "4"), 0.045, square, 0.5)
with wave.open("res/raw/music.wav", "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
    w.writeframes(struct.pack(f"<{n}h", *(int(max(-1, min(1, x)) * 32767) for x in out)))
print(f"{n / R:.1f}s")
