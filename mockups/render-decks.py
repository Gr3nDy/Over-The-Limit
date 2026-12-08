"""Paint new deck atlases for the Locker, in the same 256x256 layout the four hand-made ones use.

The mesh maps a deck's plan projection onto the atlas's left strip (u 0..64 px, v 0..1), and
samples one flat texel each for the wheels (128, 32) and the trucks (128, 112). So a deck is a
64x256 graphic of its top surface plus two patch colours - exactly what this script draws.

Every design here is original: bold skate-deck graphics drawn from primitives, no borrowed art.
Existing atlases are never overwritten; the script only fills in indices that do not exist yet.
"""
from pathlib import Path
import math
from PIL import Image, ImageDraw

root = Path(r"E:\Apps\Development\Over The Limit")
boards = root / "src/main/resources/assets/otl/textures/boards"

TEX = 256
STRIP = (64, 256)
UPSCALE = 4          # draw the strip at 4x and downsample, so the curves are not staircased
WORK_W, WORK_H = STRIP[0] * UPSCALE, STRIP[1] * UPSCALE


def gradient(top, bottom):
    """A vertical wash, because a flat fill reads as plastic at deck scale."""
    im = Image.new("RGBA", (WORK_W, WORK_H))
    d = ImageDraw.Draw(im)
    for y in range(WORK_H):
        t = y / (WORK_H - 1)
        d.line((0, y, WORK_W, y), fill=tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)))
    return im


def atlas_for(strip, wheel, truck):
    """Wrap a finished strip into the atlas layout the mesh expects."""
    atlas = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 255))
    atlas.paste(strip.resize(STRIP, Image.LANCZOS), (0, 0))
    d = ImageDraw.Draw(atlas)
    # Wheels and trucks each sample one texel, so a solid block is all they need.
    d.rectangle((128, 16, 160, 48), fill=wheel)
    d.rectangle((128, 96, 160, 128), fill=truck)
    return atlas


def ember():
    im = gradient((40, 40, 46), (12, 12, 16))
    d = ImageDraw.Draw(im)
    # Flames licking up from the tail: nested tongues, brightest at the centre.
    for i, colour in enumerate(((120, 20, 20), (200, 60, 20), (240, 130, 30), (255, 200, 70))):
        k = 1 - i * 0.22
        for x in range(0, WORK_W, WORK_W // 6):
            base = WORK_H - int(WORK_H * 0.10)
            tip = int(WORK_H * (0.62 - 0.10 * i))
            d.polygon([(x, base), (x + int(WORK_W * 0.08 * k), tip),
                       (x + int(WORK_W * 0.16 * k), base)], fill=colour + (255,))
    return im, (235, 235, 240), (150, 152, 160)


def venom():
    im = gradient((16, 60, 30), (8, 26, 14))
    d = ImageDraw.Draw(im)
    # Diagonal bands, then a zigzag spine down the middle.
    for y in range(-WORK_H, WORK_H * 2, WORK_H // 7):
        d.line((-WORK_W, y, WORK_W * 2, y + WORK_H // 4), fill=(150, 230, 60, 90),
               width=WORK_W // 9)
    points = []
    step = WORK_H // 16
    for n in range(17):
        points.append((WORK_W // 2 + (WORK_W // 4 if n % 2 else -WORK_W // 4), n * step))
    d.line(points, fill=(30, 220, 110, 255), width=WORK_W // 12, joint="curve")
    d.line(points, fill=(210, 255, 160, 255), width=WORK_W // 40, joint="curve")
    return im, (24, 24, 24), (200, 205, 200)


def orbit():
    im = gradient((14, 22, 60), (6, 10, 30))
    d = ImageDraw.Draw(im)
    for radius in (WORK_W * 2.2, WORK_W * 1.6, WORK_W * 1.1):
        box = (WORK_W // 2 - radius, WORK_H // 2 - radius,
               WORK_W // 2 + radius, WORK_H // 2 + radius)
        d.arc(box, 200, 340, fill=(230, 190, 90, 255), width=WORK_W // 22)
        d.arc(box, 20, 160, fill=(120, 160, 255, 140), width=WORK_W // 40)
    # A scatter of stars, deterministic so a re-run is byte-identical.
    for i in range(60):
        sx, sy = (i * 97) % WORK_W, (i * 211) % WORK_H
        r = WORK_W // 90 + (i % 3) * (WORK_W // 160)
        d.ellipse((sx - r, sy - r, sx + r, sy + r), fill=(255, 255, 235, 200))
    return im, (250, 250, 245), (120, 128, 150)


def noise():
    im = gradient((26, 26, 30), (10, 10, 12))
    d = ImageDraw.Draw(im)
    # Horizontal glitch bars of varying height, white and a cold grey.
    y, i = 0, 0
    while y < WORK_H:
        bar = (WORK_H // 48) * (1 + (i * 7) % 4)
        if i % 3 == 0:
            d.rectangle((0, y, WORK_W, min(WORK_H, y + bar)), fill=(240, 240, 245, 235))
        elif i % 3 == 1:
            d.rectangle((0, y, WORK_W, min(WORK_H, y + bar)), fill=(90, 100, 120, 200))
        y += bar + (WORK_H // 90) * (i % 3)
        i += 1
    # A hard band across the middle so the deck reads as a deck, not a test pattern.
    d.rectangle((0, int(WORK_H * 0.42), WORK_W, int(WORK_H * 0.5)), fill=(0, 0, 0, 255))
    return im, (238, 238, 242), (140, 144, 152)


def sunburst():
    im = gradient((255, 240, 205), (245, 205, 150))
    d = ImageDraw.Draw(im)
    cx, cy, r = WORK_W // 2, WORK_H // 2, WORK_W * 4
    for i in range(24):
        a0, a1 = math.radians(i * 15), math.radians(i * 15 + 8)
        colour = (214, 62, 40, 255) if i % 2 == 0 else (246, 170, 60, 255)
        d.polygon([(cx, cy), (cx + r * math.cos(a0), cy + r * math.sin(a0)),
                   (cx + r * math.cos(a1), cy + r * math.sin(a1))], fill=colour)
    d.ellipse((cx - WORK_W // 5, cy - WORK_W // 5, cx + WORK_W // 5, cy + WORK_W // 5),
              fill=(255, 248, 225, 255))
    d.ellipse((cx - WORK_W // 9, cy - WORK_W // 9, cx + WORK_W // 9, cy + WORK_W // 9),
              fill=(214, 62, 40, 255))
    return im, (250, 240, 220), (190, 170, 150)


def tide():
    im = gradient((10, 40, 60), (6, 16, 28))
    d = ImageDraw.Draw(im)
    # Layered waves: sine bands of decreasing amplitude towards the nose.
    for band in range(7):
        pts = []
        for x in range(0, WORK_W + 1, max(1, WORK_W // 32)):
            y = WORK_H * (0.18 + band * 0.11) + math.sin(x / WORK_W * math.tau * (1 + band * 0.4)) * (WORK_H * 0.05)
            pts.append((x, y))
        pts += [(WORK_W, WORK_H), (0, WORK_H)]
        shade = 40 + band * 26
        d.polygon(pts, fill=(shade, min(255, 120 + band * 20), 200, 255))
    return im, (220, 240, 255), (110, 130, 150)


# (builder, unique name). Indices 0..3 are the hand-made decks and are never touched.
NEW = [
    (ember, "ember"),
    (venom, "venom"),
    (orbit, "orbit"),
    (noise, "noise"),
    (sunburst, "sunburst"),
    (tide, "tide"),
]

for index, (build, name) in enumerate(NEW, start=4):
    path = boards / f"skin_{index}.png"
    if path.exists():
        print(f"skip {path.name}: already exists ({name})")
        continue
    strip, wheel, truck = build()
    atlas_for(strip, wheel, truck).save(path, optimize=True)
    print(f"wrote {path.name}: {name}")

print(f"{len(list(boards.glob('skin_*.png')))} deck atlases total")
