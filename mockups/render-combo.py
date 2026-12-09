"""Bake the skate combo trick art: teal marker lettering on a transparent 512x128 strip.

The HUD scales the whole 512x128 strip, so the ink must fill 120 px of height like the other
tricks. A leading number ("360 SHOVE IT") is set smaller and raised like a superscript, then
the strip is squeezed only as far as it needs to fit; shrinking the whole word would read
half-size. The black outline is grown from the final mask, so the squeeze does not eat it.
Glyphs are placed by hand (rotation, lift, tracking) because the reference lettering is
irregular; one draw.text() looks like a font, not a marker.

    python mockups/render-combo.py            # re-bake shove_it only
    python mockups/render-combo.py --all      # re-bake every trick
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps

W, H = 512, 128
INK_H = 120  # total ink height, outline included, like the rest of the set
# The HUD draws the strip at ~96 px wide, a 5x downscale, so the stroke has to be fat at source
# to survive it. The rest of the set measures 15 px of black around 90 px of teal in the 120 px
# ink height; anything thinner disappears when scaled down and reads as "no outline".
OUT = 15  # black outline thickness
TEAL = (0, 255, 170, 255)
FONT = "C:/Windows/Fonts/HATTEN.TTF"  # Haettenschweiler: condensed heavy, like the reference

# Swirl of per-glyph rotation (degrees) and lift (px) so the word looks hand-set.
ROT = [-4, 3, -2, 4, -3, 2, -4, 3, -2, 4, -3, 2]
LIFT = [3, -2, 4, 0, -3, 2, 5, -1, 3, -2, 4, 0]
TRACK = -3  # px between glyphs; condensed faces need a little negative tracking
SHEAR = 0.18  # synthetic italic, since the face has no italic cut
SIZE = 200
SMALL = 0.52  # superscript number size, relative to the word

TRICKS = {
    "ollie": "OLLIE",
    "kickflip": "KICKFLIP",
    "shove_it": "360 SHOVE IT",
    "treflip": "TREFLIP",
    "grind": "GRIND",
}


def glyph(ch, size, rot, lift):
    font = ImageFont.truetype(FONT, size)
    box = font.getbbox(ch)
    pad = 20
    tile = Image.new("RGBA", (box[2] - box[0] + pad * 2, box[3] - box[1] + pad * 2), (0, 0, 0, 0))
    ImageDraw.Draw(tile).text((pad - box[0], pad - box[1]), ch, font=font, fill=TEAL)
    tile = tile.transform(
        tile.size,
        Image.AFFINE,
        (1, SHEAR, -SHEAR * tile.height / 2, 0, 1, 0),
        resample=Image.BICUBIC,
    )
    return tile.rotate(rot, resample=Image.BICUBIC, expand=True), -lift


def render(text):
    head, sep, tail = text.partition(" ")
    numeral = sep and head.isdigit()
    strip = Image.new("RGBA", (W * 6, H * 3), (0, 0, 0, 0))
    x = 80
    placed = []
    for i, ch in enumerate(text):
        size = round(SIZE * SMALL) if numeral and i < len(head) else SIZE
        if ch == " ":
            x += size // 3
            continue
        tile, lift = glyph(ch, size, ROT[i % len(ROT)], LIFT[i % len(LIFT)])
        ink = tile.getbbox()
        tile = tile.crop(ink)
        # Align on the cap line, not the tile box: the small number then sits raised.
        placed.append((tile, x, lift))
        x += tile.width + TRACK

    top = min(t.getbbox()[1] for t, _, _ in placed)
    for tile, gx, lift in placed:
        strip.alpha_composite(tile, (gx, top + lift))
    strip = strip.crop(strip.getbbox())

    # Leave room for the outline inside the 120 px ink height; squeeze X only to fit width.
    word_h = INK_H - OUT * 2
    sx = word_h / strip.height
    if strip.width * sx > W - 16 - OUT * 2:
        sx = (W - 16 - OUT * 2) / strip.width
    strip = strip.resize((round(strip.width * sx), word_h), Image.LANCZOS)

    # Fatter outline grown from the same mask: pad first, because a filter never resizes.
    mask = ImageOps.expand(strip.getchannel("A"), OUT, fill=0)
    outline = mask.filter(ImageFilter.MaxFilter(OUT * 2 + 1))
    size = outline.size
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    pos = ((W - size[0]) // 2, (H - size[1]) // 2)
    out.paste((0, 0, 0, 255), pos, outline)
    out.paste(TEAL, pos, mask)
    return out


def main():
    targets = list(TRICKS) if "--all" in sys.argv else ["shove_it"]
    root = Path(__file__).resolve().parent.parent / "src/main/resources/assets/otl/textures/combo"
    for name in targets:
        art = render(TRICKS[name])
        art.save(root / (name + ".png"), optimize=True)
        print("wrote", name, art.size, TRICKS[name])


if __name__ == "__main__":
    main()
