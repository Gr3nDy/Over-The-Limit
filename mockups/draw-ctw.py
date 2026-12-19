"""Paint the CTW module card: two wool blocks and the arrow of the subtitle marker.

Same 64x44 pixel grid and flat palette as the other module scenes. Run
`python mockups/draw-ctw.py`, then rebake the menu labels with render-menu-ui.py.
"""
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).parents[1] / "src/main/resources/assets/otl/textures/modules/event_subtitles.png"
out.parent.mkdir(parents=True, exist_ok=True)

INK, RED, RED_TOP, BLUE, BLUE_TOP, GOLD = (
    "#202431", "#d9574f", "#ef857d", "#5d84d6", "#86a6e8", "#ffbe68")

im = Image.new("RGBA", (64, 44), (0, 0, 0, 0))
d = ImageDraw.Draw(im)

def wool(x, y, w, h, face, top):
    d.rectangle((x, y, x + w, y + h), fill=INK)
    d.rectangle((x + 1, y + 1, x + w - 1, y + h - 1), fill=face)
    d.rectangle((x + 1, y + 1, x + w - 1, y + 5), fill=top)
    d.rectangle((x + 3, y + 8, x + 6, y + 10), fill=top)
    d.rectangle((x + w - 7, y + 8, x + w - 4, y + 10), fill=top)
    d.rectangle((x + 3, y + h - 5, x + w - 4, y + h - 3), fill=top)

# The arrow first, so the blocks sit under the point of it.
d.polygon([(23, 2), (41, 2), (32, 10)], fill=INK)
d.polygon([(25, 3), (39, 3), (32, 8)], fill=GOLD)

wool(30, 13, 22, 18, BLUE, BLUE_TOP)
wool(10, 21, 22, 18, RED, RED_TOP)

assert im.getbbox() and im.getpixel((0, 0))[3] == 0
im.save(out, optimize=True)
print(out)
