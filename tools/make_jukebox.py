#!/usr/bin/env python3
"""Renders the unlockable jukebox versions of Korobeiniki (traditional, 19th c.) as ogg files."""
import math, random, struct, subprocess, tempfile, wave
R, SHIFT = 22050, 5
S = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "G#": 8, "A": 9, "B": 11}
def freq(note, octave=0):
    midi = 12 * (int(note[-1]) + 1 + octave) + S[note[:-1]] + SHIFT
    return 440 * 2 ** ((midi - 69) / 12)
melody = """E5:2 B4:1 C5:1 D5:2 C5:1 B4:1 A4:2 A4:1 C5:1 E5:2 D5:1 C5:1
B4:3 C5:1 D5:2 E5:2 C5:2 A4:2 A4:4
R:1 D5:2 F5:1 A5:2 G5:1 F5:1 E5:3 C5:1 E5:2 D5:1 C5:1
B4:2 B4:1 C5:1 D5:2 E5:2 C5:2 A4:2 A4:2 R:2"""
chords = "E A A A E E A A D D C A E E A A".split()
roots = {"A": ("A", "C", "E"), "C": ("C", "E", "G"), "D": ("D", "F", "A"), "E": ("E", "G#", "B")}
sine = lambda p: math.sin(2 * math.pi * p)
tri = lambda p: 4 * abs(p - 0.5) - 1
pulse = lambda p: 1 if p < 0.25 else -0.33
bell = lambda p: sine(p) + 0.4 * sine(3 * p) + 0.2 * sine(5.4 * p)
drive = lambda p: math.tanh(3 * (2 * p - 1) + 1.5 * sine(2 * p))

def render(name, bpm, style):
    random.seed(7)
    eighth = 60 / bpm / 2
    n = int(R * eighth * 64)
    out = [0.0] * n
    def add(start, length, f, vol, wavef, gate=0.9, decay=0.0):
        a = int(R * eighth * start)
        b = min(n, int(R * eighth * (start + length * gate)))
        for i in range(a, b):
            t = i - a
            env = min(1, t / 60, (b - i) / 250) * math.exp(-decay * t / R)
            out[i] += vol * env * wavef((t * f / R) % 1)
    def hit(start, vol, decay, f=0):
        a = int(R * eighth * start)
        for i in range(a, min(n, a + int(R * 5 / decay))):
            t = (i - a) / R
            s = sine(f * t * math.exp(-8 * t)) if f else random.uniform(-1, 1)
            out[i] += vol * s * math.exp(-decay * t)
    pos = 0
    for tok in melody.split():
        note, d = tok.split(":"); d = int(d)
        if note != "R":
            if style == "box": add(pos, d + 2, freq(note, 1), 0.20, bell, 1, 3.5)
            elif style == "lofi": add(pos, d, freq(note), 0.19, tri, 0.95, 1.2)
            elif style == "metal": add(pos, d, freq(note), 0.13, drive)
            else:
                add(pos, d, freq(note), 0.17, pulse)
                add(pos, d + 1, freq(note, 1), 0.06, bell, 1, 4)
        pos += d
    for half, c in enumerate(chords):
        notes = roots[c]
        t0 = half * 4
        if style == "box":
            for k in range(4): add(t0 + k, 2, freq(notes[k % 3] + "4"), 0.05, bell, 1, 4)
        elif style == "lofi":
            for x in notes: add(t0, 4, freq(x + "3"), 0.055, sine, 1, 0.8)
            add(t0, 4, freq(notes[0] + "2"), 0.15, sine, 0.95, 0.6)
            hit(t0, 0.35, 14, 70); hit(t0 + 2, 0.07, 25)
        elif style == "metal":
            for k in range(4):
                add(t0 + k, 1, freq(notes[0] + "2"), 0.11, drive, 0.7)
                add(t0 + k, 1, freq(notes[2] + "2"), 0.07, drive, 0.7)
                hit(t0 + k, 0.06, 45)
            hit(t0, 0.42, 16, 65); hit(t0 + 2, 0.22, 20)
        else:
            for k in range(4):
                add(t0 + k, 1, freq(notes[0] + ("2" if k % 2 == 0 else "3")), 0.15, tri, 0.85)
                hit(t0 + k, 0.085 if k % 2 == 0 else 0.05, 22)
    if style == "lofi":
        for i in range(n):
            out[i] += random.uniform(-1, 1) * 0.012
            if random.random() < 0.0004: out[i] += random.uniform(-0.2, 0.2)
    with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
        with wave.open(tmp.name, "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
            w.writeframes(struct.pack(f"<{n}h", *(int(max(-1, min(1, x)) * 32767) for x in out)))
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp.name, "-c:a", "libvorbis",
                        "-q:a", "3", f"res/raw/{name}.ogg"], check=True)
    print(name, f"{n / R:.1f}s")

render("music_box", 104, "box")
render("music_lofi", 84, "lofi")
render("music_metal", 172, "metal")
render("music_xmas", 144, "xmas")
