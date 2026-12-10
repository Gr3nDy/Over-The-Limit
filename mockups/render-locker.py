"""Bake the Locker's deck thumbnails and its fixed UI labels.

The atlas already holds each deck's plan projection in its left strip (u 0..64, v 0..256). The
thumbnail is that strip masked to the deck's real outline - measured from the grip deck's own
pixels, because the geometry is identical for every skin - so no atlas background leaks onto the
card as a pale edge. A new deck PNG gets a matching card for free when this script is re-run.

Labels go into textures/menu/labels next to the ones already shipping, because BedrockUi.menuText
reads only there. They follow mockups/render-menu-ui.py exactly - same font, same 7px cell, same
alpha snap - so a baked word here is indistinguishable from the existing ones.
"""
from pathlib import Path
import re
from PIL import Image, ImageDraw, ImageFont, ImageFilter

root = Path(r"E:\Apps\Development\Over The Limit")
boards = root / "src/main/resources/assets/otl/textures/boards"
out = root / "src/main/resources/assets/otl/textures/locker"
out.mkdir(parents=True, exist_ok=True)

STRIP = (64, 256)         # the deck's plan projection inside every skin atlas
DECK = (86, 344)          # thumbnail working size, close to the real 0.22 x 0.81 m
ANGLE = 34                # degrees, so the deck lies on the card instead of standing straight up
MARGIN = 3                # transparent pixels kept around the silhouette, for the rim
# Grip is the only deck whose surface is dark, so it is the one that can measure the outline.
OUTLINE_SOURCE = 0


def deck_mask():
    """The deck's true outline, read row by row from the grip deck's dark pixels."""
    strip = Image.open(boards / f"skin_{OUTLINE_SOURCE}.png").convert("RGBA").crop(
        (0, 0, STRIP[0], STRIP[1]))
    mask = Image.new("L", STRIP, 0)
    d = ImageDraw.Draw(mask)
    spans, last = {}, None
    for y in range(STRIP[1]):
        dark = [x for x in range(STRIP[0]) if sum(strip.getpixel((x, y))[:3]) / 3 < 150]
        # A bolt or a highlight row can be all-pale; fall back to the nearest measured row.
        last = (min(dark), max(dark)) if dark else last
        if last:
            spans[y] = last
    assert spans, "the grip deck has no dark pixels; the outline cannot be measured"
    for y, (left, right) in spans.items():
        d.line((left, y, right, y), fill=255)
    # One pixel of give, so the silhouette does not sit inside the artwork's own edge. The blur
    # then threshold rounds the row-by-row staircase, which would otherwise read as a jagged edge.
    mask = mask.filter(ImageFilter.MaxFilter(3))
    mask = mask.filter(ImageFilter.GaussianBlur(1.2)).point(lambda a: 255 if a > 110 else 0)
    return mask.resize(DECK, Image.LANCZOS)


def thumbnail(skin, mask):
    atlas = Image.open(boards / f"skin_{skin}.png").convert("RGBA")
    strip = atlas.crop((0, 0, STRIP[0], STRIP[1])).resize(DECK, Image.LANCZOS)

    deck = Image.new("RGBA", DECK, (0, 0, 0, 0))
    deck.paste(strip, (0, 0), mask)

    # A 1px darker rim so the deck separates from the card behind it.
    rim = Image.new("RGBA", DECK, (0, 0, 0, 0))
    rim.paste((14, 16, 20, 255), (0, 0), mask)
    rim = rim.filter(ImageFilter.MaxFilter(7))

    tilted = deck.rotate(ANGLE, resample=Image.BICUBIC, expand=True)
    tilted_rim = rim.rotate(ANGLE, resample=Image.BICUBIC, expand=True)

    card = Image.new("RGBA", tilted.size, (0, 0, 0, 0))
    card.paste(tilted_rim, (0, 0), tilted_rim)
    card.paste(tilted, (0, 0), tilted)

    # Crop to the silhouette: the card fits the bake by height, so empty margin is wasted size.
    left, top, right, bottom = card.getchannel("A").getbbox()
    return card.crop((max(0, left - MARGIN), max(0, top - MARGIN),
                      min(card.width, right + MARGIN), min(card.height, bottom + MARGIN)))


labels = root / "src/main/resources/assets/otl/textures/menu/labels"
font = ImageFont.truetype("C:/Windows/Fonts/consola.ttf", 11)
WHITE, ACCENT = (255, 255, 255, 255), (255, 186, 116, 255)


def label(filename, text, color):
    image = Image.new("RGBA", (len(text) * 7, 13))
    painter = ImageDraw.Draw(image)
    for i, char in enumerate(text):
        painter.text((i * 7, -1), char, fill=color, font=font)
    # The game magnifies GUI pixels; keep the letters sharp rather than half-transparent.
    image.putalpha(image.getchannel("A").point(lambda a: 255 if a > 100 else 0))
    assert image.getbbox(), filename
    image.save(labels / (filename + ".png"), optimize=True)


skins = sorted(boards.glob("skin_*.png"))
skins_java = (root / "src/main/java/otl/client/SkateboardSkins.java").read_text("utf-8")
# The Locker draws one card per deck, so a new skin without a re-bake would bind a missing texture.
declared = int(re.search(r"COUNT\s*=\s*(\d+)", skins_java).group(1))
names = re.search(r'NAMES\s*=\s*\{([^}]*)\}', skins_java).group(1)
names = [n.strip().strip('"') for n in names.split(",") if n.strip()]
# Every ride from the cart on swaps the mesh, so it has its own baked card and no deck strip.
rides_from = names.index("cart")
assert len(skins) == declared, f"{len(skins)} deck PNGs but SkateboardSkins.COUNT={declared}"
assert len(names) == declared, f"{len(names)} deck names but SkateboardSkins.COUNT={declared}"

mask = deck_mask()
sizes = set()
for i in range(len(skins)):
    # A ride's card is a render of its own mesh, baked by render-rides.py; its atlas is not a
    # deck strip, so cropping one out of it would produce a grey rectangle.
    if i >= rides_from:
        label("deck_" + names[i], names[i].upper(), WHITE)
        continue
    card = thumbnail(i, mask)
    card.save(out / f"deck_{i}.png", optimize=True)
    label("deck_" + names[i], names[i].upper(), WHITE)
    sizes.add(card.size)
# One size for every deck: LockerLayout has a single DECK_W/DECK_H and would stretch a stray one.
assert len(sizes) == 1, f"deck thumbnails differ in size: {sorted(sizes)}"

# Category rail, matching the MODULES / SETTINGS pair already baked.
label("locker_title", "COSMETICS", WHITE)
label("locker_skateboards", "RIDEABLES", ACCENT)
label("locker_loadout", "LOADOUT", WHITE)

print(f"baked {rides_from} deck thumbnails at {sizes.pop()} and {declared + 3} labels")

# Every label the screen asks for must exist, or the game binds the magenta missing-texture checker.
# A literal followed by + is a prefix for a deck name, which the loop above already baked per deck.
screen = (root / "src/main/java/otl/client/LockerScreen.java").read_text("utf-8")
wanted = set(re.findall(r'menuText\("([a-z0-9_]+)"(?!\s*\+)', screen))
missing = sorted(w for w in wanted if not (labels / (w + ".png")).exists())
assert not missing, f"LockerScreen asks for labels that were never baked: {missing}"
print("labels referenced by LockerScreen:", ", ".join(sorted(wanted)))
