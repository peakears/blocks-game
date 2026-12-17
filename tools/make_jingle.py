"""Generates res/raw/jingle.wav: an 8-bit Jingle Bells sting (public domain, 1857)."""
import math, random, struct, wave
from pathlib import Path

RATE = 22050
E, G, C, D = 659.25, 783.99, 523.25, 587.33
notes = [(E, .13), (E, .13), (E, .26), (E, .13), (E, .13), (E, .26),
         (E, .13), (G, .13), (C, .19), (D, .07), (E, .45)]
random.seed(1)
out = []
for freq, dur in notes:
    n = int(RATE * dur)
    for i in range(n):
        t = i / RATE
        env = min(1, i / 60) * math.exp(-3.2 * t / dur)
        square = 1 if (t * freq) % 1 < .25 else -1
        bells = random.uniform(-1, 1) * math.exp(-28 * t)
        out.append(env * .28 * square + .16 * bells)
path = Path(__file__).resolve().parent.parent / "res/raw/jingle.wav"
with wave.open(str(path), "wb") as f:
    f.setnchannels(1); f.setsampwidth(2); f.setframerate(RATE)
    f.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s)) * 32767)) for s in out))
