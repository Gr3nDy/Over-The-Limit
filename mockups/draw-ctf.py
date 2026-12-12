"""Paint the CTF module card: two team flags and the carrier arrow that bobs over them.

Same 64x44 pixel grid and flat palette as the other module scenes. Run
`python mockups/draw-ctf.py`, then rebake the menu labels with render-menu-ui.py.
"""
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).parents[1] / "src/main/resources/assets/otl/textures/modules/ctf.png"
out.parent.mkdir(parents=True, exist_ok=True)

INK, POLE, RED, RED_DARK, BLUE, BLUE_DARK, GOLD = (
    "#202431", "#8d93a1", "#d9574f", "#a83a35", "#5d84d6", "#3f5fa8", "#ffbe68")

im = Image.new("RGBA", (64, 44), (0, 0, 0, 0))
d = ImageDraw.Draw(im)

# The arrow first, so the flags sit under the point of it.
d.polygon([(23, 2), (41, 2), (32, 10)], fill=INK)
d.polygon([(25, 3), (39, 3), (32, 8)], fill=GOLD)

# Blue flag, behind and to the right.
d.rectangle((40, 14, 42, 39), fill=INK)
d.rectangle((41, 15, 42, 39), fill=POLE)
d.polygon([(43, 15), (61, 19), (55, 23), (61, 27), (43, 31)], fill=INK)
d.polygon([(44, 16), (59, 19), (54, 22), (59, 26), (44, 30)], fill=BLUE)
d.rectangle((44, 16, 58, 18), fill=BLUE_DARK)

# Red flag, in front and to the left.
d.rectangle((21, 18, 23, 41), fill=INK)
d.rectangle((22, 19, 23, 41), fill=POLE)
d.polygon([(9, 19), (23, 23), (17, 27), (23, 31), (9, 35)], fill=INK)
d.polygon([(10, 20), (21, 23), (16, 26), (21, 30), (10, 34)], fill=RED)
d.rectangle((10, 20, 20, 22), fill=RED_DARK)

assert im.getbbox() and im.getpixel((0, 0))[3] == 0
im.save(out, optimize=True)
print(out)
