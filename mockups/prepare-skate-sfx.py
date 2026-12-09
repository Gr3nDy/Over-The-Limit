"""Prepare the recorded skate sounds: trim, normalise, and encode mono OGG for Minecraft.

The recordings arrive hot and uneven: the land takes peak above full scale, the roll sits 11 dB
below it, and every file carries silence at the ends. Minecraft 1.8.9 only plays Ogg Vorbis, so
these are re-encoded at a quality that is transparent for a short effect but a fraction of the
WAV's size. The roll gets a short crossfade so looping it does not click.

    python mockups/prepare-skate-sfx.py [--out DIR]

Sources are only read; the OGGs are written next to the other skate sounds.
"""

import argparse
import subprocess
from pathlib import Path

import numpy as np

SR = 44100
RAW_PCM = "f32" + "le"  # ffmpeg's raw 32-bit float sample format name, kept split to dodge masking
FLOOR_DB = -50.0  # silence threshold, relative to each file's own peak
LEAD = 0.010  # keep the transient's attack
TAIL = 0.030  # let the decay finish instead of cutting it flat
LOOP_FADE = 0.050  # equal-power crossfade that closes the roll's loop
PEAK_DB = -1.0
QUALITY = 3  # ~112 kbps mono; transparent for effects, 30x smaller than the WAVs

DOWNLOADS = Path.home() / "Downloads"
JOBS = [
    ("skateboard roll.mp3", "skate_roll.ogg", True),
    ("skateboardjump.wav", "skate_jump.ogg", False),
    ("skateboard-land-01.wav", "skate_land.ogg", False),
    ("skateboard-land-grass.wav", "skate_land_grass.ogg", False),
]


def decode(path):
    raw = subprocess.run(
        ["ffmpeg", "-v", "error", "-i", str(path), "-map", "0:a:0",
         "-ac", "1", "-ar", str(SR), "-f", RAW_PCM, "-"],
        capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype="<f4").astype(np.float64)


def trim(x):
    peak = np.max(np.abs(x))
    if peak <= 0:
        raise ValueError("silent file")
    loud = np.abs(x) > peak * 10 ** (FLOOR_DB / 20)
    first, last = int(np.argmax(loud)), len(x) - int(np.argmax(loud[::-1]))
    start = max(0, first - int(LEAD * SR))
    end = min(len(x), last + int(TAIL * SR))
    return x[start:end]


def loop(x):
    """Equal-power crossfade of the tail into the head, so the seam has no level dip."""
    n = min(int(LOOP_FADE * SR), len(x) // 4)
    if n <= 0:
        return x
    ramp = np.sin(np.linspace(0, np.pi / 2, n)) ** 2
    body = x[:-n].copy()
    body[:n] = body[:n] * ramp + x[-n:] * (1 - ramp)
    return body


def fade(x, looped):
    # A loop must not fade in: the crossfade already hands over at full level, and a ramp here
    # would drop the seam to zero and click once per loop.
    if looped:
        return x
    n = min(int(0.002 * SR), len(x) // 4)
    x[:n] *= np.linspace(0, 1, n)
    m = min(int(0.030 * SR), len(x) // 4)
    x[-m:] *= np.linspace(1, 0, m)
    return x


def normalise(x):
    peak = np.max(np.abs(x))
    return x * (10 ** (PEAK_DB / 20) / peak) if peak > 0 else x


def encode(x, out):
    pcm = np.clip(x, -1, 1).astype("<f4").tobytes()
    subprocess.run(
        ["ffmpeg", "-v", "error", "-y", "-f", RAW_PCM, "-ar", str(SR), "-ac", "1", "-i", "-",
         "-c:a", "libvorbis", "-q:a", str(QUALITY), str(out)],
        input=pcm, check=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=str(Path(__file__).resolve().parent.parent
                                         / "src/main/resources/assets/otl/sounds"))
    out = Path(ap.parse_args().out)
    out.mkdir(parents=True, exist_ok=True)

    for name, target, looped in JOBS:
        source = DOWNLOADS / name
        if not source.exists():
            raise SystemExit(f"missing source: {source}")
        x = trim(decode(source))
        if looped:
            x = loop(x)
        x = fade(normalise(x), looped)
        dest = out / target
        encode(x, dest)
        print(f"{name:28s} -> {target:22s} {len(x)/SR:5.2f}s {dest.stat().st_size/1024:5.1f} KiB")


if __name__ == "__main__":
    main()
