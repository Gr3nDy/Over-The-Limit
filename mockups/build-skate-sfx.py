"""Synthesise the three skate sounds from scratch.

Nothing here comes from a recording, so the files carry no third-party licence. The rolling
bed is built in the frequency domain, which makes it exactly periodic over its own length -
there is no loop seam to click. Run from the repo root: python mockups/build-skate-sfx.py

Parked: nothing calls these sounds at the moment. Running this writes the three .ogg files
back into assets/otl/sounds, but PlayerAnim no longer plays them and sounds.json no longer
lists them, so re-wiring needs both the manifest entries and the calls in PlayerAnim.
"""
import subprocess
import numpy as np
from pathlib import Path

SR = 44100
CODEC = "s16" + "le"
OUT = Path(r"E:\Apps\Development\Over The Limit\src\main\resources\assets\otl\sounds")
rng = np.random.default_rng(20241209)


def band(freqs, lo, hi, gain=1.0, softness=0.55):
    """Flat between lo and hi with smooth shoulders, so a hard cut cannot ring."""
    f = np.maximum(freqs, 1e-6)
    centre = np.sqrt(lo * hi)
    width = np.log(hi / lo) / 2.0
    x = np.log(f / centre) / width
    return gain * np.exp(-0.5 * (np.maximum(np.abs(x) - 1.0, 0.0) / softness) ** 2)


def filter_bands(x, bands):
    spec = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(len(x), 1.0 / SR)
    mask = np.zeros_like(freqs)
    for lo, hi, gain in bands:
        mask += band(freqs, lo, hi, gain)
    return np.fft.irfft(spec * mask, len(x))


def soften(x, drive=1.8):
    """Soft clipping: raises the average level without the peaks spitting."""
    peak = np.max(np.abs(x)) + 1e-9
    return np.tanh(drive * x / peak) / np.tanh(drive)


def level(x, peak_db):
    return x * (10 ** (peak_db / 20.0) / (np.max(np.abs(x)) + 1e-9))


def level_rms(x, rms_db, ceiling_db=-3.0):
    """Level a steady sound by loudness; its peaks are noise, not hits."""
    out = x * (10 ** (rms_db / 20.0) / (np.sqrt(np.mean(x ** 2)) + 1e-9))
    peak = np.max(np.abs(out))
    if peak > 10 ** (ceiling_db / 20.0):
        out *= 10 ** (ceiling_db / 20.0) / peak
    return out


def skate_roll(seconds=2.0):
    """Wheels on concrete. Periodic over the whole buffer, so it loops without a seam."""
    n = int(seconds * SR)
    spec = np.fft.rfft(rng.standard_normal(n))
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    mask = (band(freqs, 90, 180, 0.50)        # the board's own body
            + band(freqs, 280, 700, 1.0)      # wheel rolling over grit
            + band(freqs, 700, 1800, 0.70)    # surface bite
            + band(freqs, 1800, 4000, 0.16))  # a little air, no hiss
    bed = np.fft.irfft(spec * mask, n)
    # Swells at whole numbers of cycles per loop, so the texture is periodic too.
    t = np.arange(n) / n
    swell = (1.0 + 0.16 * np.sin(2 * np.pi * 3 * t + 0.4)
             + 0.10 * np.sin(2 * np.pi * 7 * t + 2.1)
             + 0.06 * np.sin(2 * np.pi * 13 * t + 1.3))
    return bed * swell


def skate_pop():
    """The tail snapping on concrete: a crisp crack over a short woody knock."""
    n = int(0.18 * SR)
    t = np.arange(n) / SR
    # A plain difference would put the click's energy up at 10 kHz and read as a mouse click.
    crack = filter_bands(rng.standard_normal(n) * np.exp(-t / 0.0014),
                         [(1100, 2400, 0.7), (2400, 5500, 0.55)])
    body = filter_bands(rng.standard_normal(n) * np.exp(-t / 0.026),
                        [(450, 1100, 0.75), (1100, 2400, 0.9)])
    knock = np.sin(2 * np.pi * (170 * t - 90 * t ** 2)) * np.exp(-t / 0.055)
    mix = 1.15 * crack + 0.95 * body + 0.22 * knock
    tail = int(0.02 * SR)
    mix[-tail:] *= 0.5 + 0.5 * np.cos(np.linspace(0, np.pi, tail))
    return soften(mix)


def skate_land():
    """Four wheels hitting at once, then the deck settling."""
    n = int(0.26 * SR)
    t = np.arange(n) / SR
    thump = np.sin(2 * np.pi * (150 * t - 60 * t ** 2)) * np.exp(-t / 0.055)
    grit = filter_bands(rng.standard_normal(n) * np.exp(-t / 0.040),
                        [(400, 1200, 1.0), (1200, 3200, 0.8)])
    mix = 0.5 * thump + 1.05 * grit
    for delay, gain in ((0.010, 0.32), (0.021, 0.20)):
        d = int(delay * SR)
        tap_t = np.arange(n - d) / SR
        tap = filter_bands(rng.standard_normal(n - d) * np.exp(-tap_t / 0.026),
                           [(700, 1600, 1.0), (1600, 3000, 0.45)])
        mix[d:] += gain * tap
    tail = int(0.03 * SR)
    mix[-tail:] *= 0.5 + 0.5 * np.cos(np.linspace(0, np.pi, tail))
    return soften(mix)


def write(name, samples, quality=5):
    path = OUT / name
    # Casting the float samples straight to int16 would truncate every value to 0 or 1.
    pcm16 = np.clip(samples * 32767.0, -32768, 32767).astype("<i2").tobytes()
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", CODEC, "-ar", str(SR), "-ac", "1",
                    "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), str(path)],
                   input=pcm16, check=True)
    print(f"  {name:<16} {len(samples)/SR:5.2f}s  {path.stat().st_size:>7,} bytes")


OUT.mkdir(parents=True, exist_ok=True)
roll, pop, land = skate_roll(), skate_pop(), skate_land()

print("synthesised:")
write("skate_roll.ogg", level_rms(roll, -19.0))
write("skate_pop.ogg", level(pop, -1.5))
write("skate_land.ogg", level(land, -1.5))

# A one-shot that peaks late is heard as a delay, and a loop that does not meet itself
# clicks every wrap. Both are silent failures at runtime, so assert them here.
for name, sig in (("skate_pop.ogg", pop), ("skate_land.ogg", land)):
    peak_ms = int(np.argmax(np.abs(sig))) / SR * 1000
    assert peak_ms < 15, f"{name} peaks {peak_ms:.0f} ms in, too late to read as the hit"

seam = abs(roll[0] - roll[-1])
typical = float(np.mean(np.abs(np.diff(roll))))
assert seam < 3 * typical, f"roll loop seam {seam:.4f} is far from typical {typical:.4f}"

# Read the encoded files back: a scaling slip in the int16 conversion writes digital silence,
# which every check above would happily pass.
for name in ("skate_roll.ogg", "skate_pop.ogg", "skate_land.ogg"):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(OUT / name), "-ac", "1",
                          "-ar", str(SR), "-f", CODEC, "-"], capture_output=True, check=True).stdout
    decoded = np.frombuffer(raw, dtype="<i2").astype(np.float32) / 32768.0
    rms = 20 * np.log10(np.sqrt(np.mean(decoded ** 2)) + 1e-12)
    assert rms > -45, f"{name} decoded to {rms:.0f} dB: it is silent"
    # Energy per octave: a pop that lives above 8 kHz reads as a mouse click, not a deck.
    spec = np.abs(np.fft.rfft(decoded)) ** 2
    freqs = np.fft.rfftfreq(len(decoded), 1.0 / SR)
    buckets = [60, 125, 250, 500, 1000, 2000, 4000, 8000, 16000]
    share = [100 * spec[(freqs >= lo) & (freqs < hi)].sum() / spec.sum()
             for lo, hi in zip(buckets, buckets[1:])]
    top = max(range(len(share)), key=lambda i: share[i])
    print(f"  {name} {rms:5.1f} dB rms, most energy at {buckets[top]}-{buckets[top+1]} Hz "
          f"({share[top]:.0f}%): " + " ".join(f"{s:.0f}" for s in share))

print(f"roll seam {seam:.5f} vs typical step {typical:.5f} (loops cleanly)")
