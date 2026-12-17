#!/usr/bin/env python3
"""Renders res/raw/music_sprint.wav: 8-bit In the Hall of the Mountain King (Grieg, 1875)."""
import struct, wave
R, BPM = 16000, 126
S = {"C": 0, "C#": 1, "D": 2, "D#": 3, "E": 4, "F": 5, "F#": 6, "G": 7, "G#": 8, "A": 9, "A#": 10, "B": 11}
def midi(note): return 12 * (int(note[-1]) + 1) + S[note[:-1]]
def freq(m): return 440 * 2 ** ((m - 69) / 12)
theme = """B3:1 C#4:1 D4:1 E4:1 F#4:1 D4:1 F#4:2
F4:1 C#4:1 F4:2 E4:1 C4:1 E4:2
B3:1 C#4:1 D4:1 E4:1 F#4:1 D4:1 F#4:1 B4:1
A4:1 F#4:1 D4:1 F#4:1 A4:4"""
# (transpose, backing volume): low and creepy, up a fifth, then full
passes = [(0, 0.6), (7, 0.8), (12, 1.0)]
eighth = 60 / BPM / 2
n = int(R * eighth * 32 * len(passes))
out = [0.0] * n
def add(start, length, f, vol, fn, gate):
    a, b = int(R * eighth * start), min(n, int(R * eighth * (start + length * gate)))
    for i in range(a, b):
        t = i - a
        out[i] += vol * min(1, t / 60, (b - i) / 220) * fn((t * f / R) % 1)
pulse = lambda p: 1 if p < 0.25 else -0.33
square = lambda p: 1 if p < 0.5 else -1
tri = lambda p: 4 * abs(p - 0.5) - 1
for k, (shift, back) in enumerate(passes):
    pos = 0
    for tok in theme.split():
        note, d = tok.split(":"); d = int(d)
        add(k * 32 + pos, d, freq(midi(note) + shift), 0.19, pulse, 0.62 if d == 1 else 0.8)
        pos += d
    assert pos == 32
    root = 35 + shift % 12  # B1, or F#2 for the middle pass
    for beat in range(16):
        add(k * 32 + beat * 2, 1.3, freq(root + (7 if beat % 2 else 0)), 0.17 * back, tri, 0.8)
        if k == 2:
            add(k * 32 + beat * 2 + 1, 1, freq(root + 27), 0.04, square, 0.45)
with wave.open("res/raw/music_sprint.wav", "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
    w.writeframes(struct.pack(f"<{n}h", *(int(max(-1, min(1, x)) * 32767) for x in out)))
print(f"{n / R:.1f}s")
