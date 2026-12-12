"""Paint the Boat HUD module card: a rowboat with a northwest arrow over it.

Same 64x44 pixel grid and flat palette as the other module scenes. Run
`python mockups/draw-boathud.py`, then rebake the menu labels with render-menu-ui.py.
"""
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).parents[1] / "src/main/resources/assets/otl/textures/modules/boat_hud.png"
out.parent.mkdir(parents=True, exist_ok=True)

INK, WOOD, WOOD_DARK, CREAM, GOLD = "#202431", "#b07b45", "#7d5530", "#fff0cf", "#ffbe68"

im = Image.new("RGBA", (64, 44), (0, 0, 0, 0))
d = ImageDraw.Draw(im)

# Northwest arrow: a diagonal shaft with its head at the top-left corner.
d.line((28, 27, 13, 12), fill=INK, width=4)
d.line((28, 27, 13, 12), fill=GOLD, width=2)
d.polygon([(4, 3), (17, 5), (10, 15)], fill=INK)
d.polygon([(7, 6), (14, 8), (10, 12)], fill=GOLD)

# Hull: rim, planks, pointed bow to the right.
d.polygon([(8, 22), (56, 22), (50, 38), (16, 38)], fill=INK)
d.polygon([(10, 24), (53, 24), (48, 36), (19, 36)], fill=WOOD)
d.rectangle((10, 24, 53, 27), fill=CREAM)
d.rectangle((17, 30, 49, 32), fill=WOOD_DARK)
d.rectangle((24, 33, 43, 35), fill=WOOD_DARK)

assert im.getbbox() and im.getpixel((0, 0))[3] == 0
im.save(out, optimize=True)
print(out)
