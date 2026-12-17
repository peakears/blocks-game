#!/usr/bin/env python3
"""Renders res/raw/music_home.ogg: "The Climb", the original home screen theme for Blocks."""
import math, struct, subprocess, tempfile, wave
R, BPM = 22050, 96
S = {"C": 0, "C#": 1, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "Bb": 10, "B": 11}
def freq(note):
    midi = 12 * (int(note[-1]) + 1) + S[note[:-1]]
    return 440 * 2 ** ((midi - 69) / 12)
melody = """D5:3 E5:1 F5:2 A5:2 G5:3 F5:1 E5:4 F5:3 E5:1 D5:2 Bb4:2 C#5:3 D5:1 E5:4
D5:3 E5:1 F5:2 A5:2 Bb5:3 A5:1 G5:4 F5:2 E5:2 D5:2 C#5:2 D5:6 R:2
A5:4 G5:2 F5:2 G5:4 E5:4 F5:4 E5:2 D5:2 E5:6 R:2
A5:4 Bb5:2 A5:2 G5:4 F5:2 E5:2 F5:2 E5:2 D5:2 C#5:2 D5:6 R:2"""
chords = "Dm C Bb A Dm Gm A Dm F C Dm A F C A Dm".split()
tones = {"Dm": ("D", "F", "A"), "C": ("C", "E", "G"), "Bb": ("Bb", "D", "F"), "A": ("A", "C#", "E"),
         "Gm": ("G", "Bb", "D"), "F": ("F", "A", "C")}
eighth = 60 / BPM / 2
n = int(R * eighth * 128)
out = [0.0] * n
def add(start, length, f, vol, wavef, gate=0.92, decay=0.0):
    a = int(R * eighth * start)
    b = min(n, int(R * eighth * (start + length * gate)))
    for i in range(a, b):
        t = i - a
        env = min(1, t / 120, (b - i) / 500) * math.exp(-decay * t / R)
        out[i] += vol * env * wavef((t * f / R) % 1)
pulse = lambda p: 1 if p < 0.25 else -0.33
square = lambda p: 1 if p < 0.5 else -1
tri = lambda p: 4 * abs(p - 0.5) - 1
pos = 0
for tok in melody.split():
    note, d = tok.split(":"); d = int(d)
    if note != "R":
        add(pos, d, freq(note), 0.13, pulse, 0.92, 0.5)
        add(pos + 1.5, d, freq(note), 0.035, pulse, 0.8, 1.5)  # echo up the stairwell
    pos += d
assert pos == 128, pos
for bar, name in enumerate(chords):
    r, third, fifth = tones[name]
    t0 = bar * 8
    add(t0, 4, freq(r + "2"), 0.17, tri, 0.95, 0.5)
    add(t0 + 4, 4, freq(fifth + "2"), 0.13, tri, 0.95, 0.5)
    for k, x in enumerate([r, third, fifth, third] * 2):
        add(t0 + k, 1, freq(x + "4"), 0.028, square, 0.6, 3)
with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
    with wave.open(tmp.name, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
        w.writeframes(struct.pack(f"<{n}h", *(int(max(-1, min(1, x)) * 32767) for x in out)))
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp.name, "-c:a", "libvorbis",
                    "-q:a", "3", "res/raw/music_home.ogg"], check=True)
print(f"{n / R:.1f}s")
