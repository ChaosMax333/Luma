"""Generate Luma's seven original, mono PCM earcons with soft attacks and decays."""
import math
import struct
import sys
import wave
from pathlib import Path

OUT = Path(sys.argv[1] if len(sys.argv) > 1 else 'app/src/main/res/raw')
OUT.mkdir(parents=True, exist_ok=True)
RATE = 24000
NOTES = {
    'complete': (392.0, 493.88, 587.33),
    'level': (440.0, 554.37, 659.25, 880.0),
    'badge': (659.25, 830.61, 739.99, 987.77),
}
for name, notes in NOTES.items():
    samples = [0.0] * int(RATE * (0.24 + 0.095 * (len(notes) - 1)))
    for i, freq in enumerate(notes):
        for j in range(int(RATE * 0.235)):
            t = j / RATE
            env = min(t / 0.018, 1) * (1 - t / 0.235) ** 2
            phase = math.tau * freq * t
            samples[int(i * RATE * 0.095) + j] += env * (math.sin(phase) + 0.09 * math.sin(phase * 2))
    peak = max(map(abs, samples))
    assert 0 < peak < 2
    with wave.open(str(OUT / f'cue_{name}.wav'), 'wb') as sound:
        sound.setparams((1, 2, RATE, 0, 'NONE', ''))
        sound.writeframes(b''.join(struct.pack('<h', int(x * 8500 / peak)) for x in samples))

# Answer cues have a rounded strike, a sustained fundamental and a shorter bell partial.
# Durations also appear in Effects.kt so the next utterance waits for the full decay.
for name, pitches, duration, level in (
    ('right', (659.25, 987.77), 0.440, 0.62),
    ('wrong', (440.0, 329.63), 0.420, 0.53),
):
    samples = [0.0] * round(RATE * duration)
    for i, freq in enumerate(pitches):
        start = round(RATE * (0.155 if i else 0))
        length = len(samples) - start if i else round(RATE * 0.225)
        attack = 0.008 if name == 'right' else 0.016
        for j in range(length):
            t = j / RATE
            edge = (length - 1 - j) / RATE
            envelope = math.sin(math.pi * 0.5 * min(1, t / attack)) ** 2
            envelope *= math.sin(math.pi * 0.5 * min(1, edge / 0.090)) ** 2
            phase = math.tau * freq * t
            bell = math.sin(phase) + 0.21 * math.sin(phase * 2.003) * math.exp(-12 * t)
            if name == 'right':
                bell += 0.14 * math.sin(phase * 3.014) * math.exp(-18 * t)
            samples[start + j] += envelope * bell * math.exp(-6 * t) * (1 if i else 0.90)
    peak = max(map(abs, samples))
    with wave.open(str(OUT / f'cue_{name}.wav'), 'wb') as sound:
        sound.setparams((1, 2, RATE, 0, 'NONE', ''))
        sound.writeframes(b''.join(struct.pack('<h', round(x * 32767 * level / peak)) for x in samples))


# Short flourishes for Luma Quest. Keep a little silence before releasing
# the SoundPool stream so the next TTS line starts after the tail.
def chime(t, hz):
    if t < 0:
        return 0
    phase = math.tau * t * hz
    envelope = (1 - math.exp(-t * 230)) * math.exp(-t * 14)
    return envelope * (math.sin(phase) + .12 * math.sin(phase * 2.01))


for name, pitches, gap, duration in (
    ("combo", (659, 988), .092, .32),
    ("quest", (523, 659, 784, 1047), .078, .47),
):
    frames = bytearray()
    for i in range(int(RATE * duration)):
        t = i / RATE
        value = sum(chime(t - gap * j, hz) for j, hz in enumerate(pitches))
        frames.extend(struct.pack("<h", int(9700 * value * min(1, (duration - t) * 45))))
    with wave.open(str(OUT / f"cue_{name}.wav"), "wb") as audio:
        audio.setparams((1, 2, RATE, 0, "NONE", "NONE"))
        audio.writeframes(frames)
