"""Paint the Autovote module card: a marked ballot going into the box, plus a raindrop.

Same 64x44 pixel grid and flat palette as the other module scenes, so the new card sits in the
desk without looking imported. Run `python mockups/draw-autovote.py`, then rebake the menu labels
with render-menu-ui.py.
"""
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).parents[1] / "src/main/resources/assets/otl/textures/modules/autovote.png"
out.parent.mkdir(parents=True, exist_ok=True)

INK, CREAM, GOLD, TEAL, BLUE = "#202431", "#fff0cf", "#ffbe68", "#49b8b1", "#7c94cc"

im = Image.new("RGBA", (64, 44), (0, 0, 0, 0))
d = ImageDraw.Draw(im)

# Ballot box: lid, slot, and a lighter front face for the block's second plane.
d.rectangle((5, 29, 39, 40), fill=GOLD)
d.rectangle((5, 29, 39, 32), fill="#e0a145")
d.rectangle((13, 27, 31, 29), fill=INK)
d.rectangle((9, 35, 35, 36), fill="#e0a145")

# Ballot paper, one pixel of ink edge so it does not melt into the light backdrop.
d.rectangle((9, 6, 34, 28), fill=INK)
d.rectangle((10, 7, 33, 27), fill=CREAM)
d.line((16, 19, 21, 24), fill=TEAL, width=3)
d.line((21, 24, 30, 11), fill=TEAL, width=3)
d.line((14, 12, 26, 12), fill="#c9b98d", width=1)

# The payout: a raindrop, which is what voting is actually for.
d.polygon([(49, 7), (57, 22), (49, 24), (41, 22)], fill=BLUE)
d.ellipse((42, 17, 57, 32), fill=BLUE)
d.rectangle((46, 20, 49, 27), fill="#a8bce4")

assert im.getbbox() and im.getpixel((0, 0))[3] == 0
im.save(out, optimize=True)
print(out)
