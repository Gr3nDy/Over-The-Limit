"""Paint the DTM module card: an obsidian monument block, outlined, with the arrow over it.

Same 64x44 pixel grid and flat palette as the other module scenes. Run
`python mockups/draw-dtm.py`, then rebake the menu labels with render-menu-ui.py.
"""
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).parents[1] / "src/main/resources/assets/otl/textures/modules/dtm.png"
out.parent.mkdir(parents=True, exist_ok=True)

INK, OBSIDIAN, OBSIDIAN_TOP, RED, GOLD = "#202431", "#2c2137", "#4b3a63", "#ff5555", "#ffbe68"

im = Image.new("RGBA", (64, 44), (0, 0, 0, 0))
d = ImageDraw.Draw(im)

# The arrow first, centred over where the block top will be.
d.polygon([(23, 2), (41, 2), (32, 10)], fill=INK)
d.polygon([(25, 3), (39, 3), (32, 8)], fill=GOLD)

# Two obsidian blocks side by side, with the picked-colour outline around both.
d.rectangle((13, 16, 50, 39), fill=RED)
d.rectangle((15, 18, 48, 37), fill=OBSIDIAN)
d.rectangle((15, 18, 48, 22), fill=OBSIDIAN_TOP)
d.rectangle((30, 18, 32, 37), fill=INK)
d.rectangle((19, 26, 24, 29), fill=OBSIDIAN_TOP)
d.rectangle((39, 27, 44, 30), fill=OBSIDIAN_TOP)

assert im.getbbox() and im.getpixel((0, 0))[3] == 0
im.save(out, optimize=True)
print(out)
