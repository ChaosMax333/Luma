"""Render Luma's five original rank motifs as 24 kHz mono PCM."""
from pathlib import Path
from math import sin, tau, exp, pi
import struct
import wave

rate = 24000
out = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
# Starts in beats, MIDI note, gain. Last beat leaves room for a soft release.
scores = {
    "explorer": (.165, [(0, 62, .8), (1, 69, .8), (2, 74, 1), (3, 78, .68)]),
    "adventurer": (.152, [(0, 55, .8), (1, 62, .85), (1.5, 67, .7), (2.5, 71, .8), (3.5, 74, 1), (3.5, 67, .65)]),
    "scholar": (.174, [(0, 65, .6), (.5, 69, .7), (1, 72, .8), (2, 76, .9), (3, 74, .6), (4, 77, 1), (4, 69, .4)]),
    "master": (.18, [(0, 55, .8), (0, 62, .7), (1, 62, .7), (1.5, 62, .7), (2.5, 67, 1), (3.5, 71, .9), (4.5, 74, 1), (4.5, 55, .7), (4.5, 67, .7)]),
    "legend": (.155, [(0, 57, .65), (.5, 64, .6), (1, 69, .7), (2, 73, .85), (2.5, 76, .65), (3.5, 80, .7), (4, 76, .65), (5, 69, .8), (5, 73, .8), (5, 76, .8), (5.5, 81, .9), (6.5, 88, .3)])
}
for rank, (beat, notes) in scores.items():
    samples = [0.] * int(rate * 1.65)
    for start, note, volume in notes:
        freq = 440 * 2 ** ((note - 69) / 12)
        offset = round(start * beat * rate)
        for i in range(len(samples) - offset):
            t = i / rate
            phase = tau * freq * t
            brass = rank == "master"
            envelope = (1 - exp(-t * 95)) * exp(-t * (5 if brass else 6))
            timbre = sin(phase) + (.31 if brass else .15) * sin(phase * 2.003) + .09 * sin(phase * 3.01)
            samples[offset + i] += volume * envelope * timbre
    scale = 13400 / max(map(abs, samples))
    audio = [round(x * scale * min(1, (len(samples) - i) / (rate * .16))) for i, x in enumerate(samples)]
    with wave.open(str(out / f"cue_{rank}.wav"), 'wb') as sound:
        sound.setparams((1, 2, rate, 0, 'NONE', ''))
        sound.writeframes(struct.pack(f"<{len(audio)}h", *audio))
