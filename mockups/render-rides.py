"""Bake the ride meshes that are not a deck: the cart, the dolly and the scooter.

Every ride is one OBJ with explicit UVs plus a flat-colour atlas, so the reader needs no
position-based mapping: a flat-shaded ride only needs one texel per part. Patches sit on the
texture's mid row so a flipped V convention cannot change the colours. The feet plane is Y=0.13
exactly where the deck's top face is, and the wheels touch Y=0, so each ride drops into the
existing board pivot with no new mount offset. Metres, Y up, length along Z, like skateboard.obj.

    python mockups/render-rides.py            # re-bake every ride
    python mockups/render-rides.py dolly      # just one

The cart was baked by the old render-cart.py; this file keeps its geometry unchanged and only
adds the other two, so the cart in the Locker does not move.
"""

import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/otl/models"
ATLASES = ROOT / "src/main/resources/assets/otl/textures/boards"
CARDS = ROOT / "src/main/resources/assets/otl/textures/locker"
MOCKUPS_DIR = ROOT / "mockups"

FLOOR = 0.13  # the deck's top face, where the feet land

# One flat colour per ride part, all on the texture's mid row so a flipped V convention cannot
# change them. Each ride carries its own palette, because a grey-and-red dolly and a teal-and-
# yellow scooter are the same silhouette at a glance; the colour is what separates them.
STEEL = (154, 160, 168)
DARK = (74, 78, 86)
RED = (198, 52, 44)
RUBBER = (26, 26, 30)

# One layer per visible part, not one layer per material: the atlas is what lets a single
# mesh be repainted, so every part a player can tell apart gets its own block.
LAYERS = {
    "cart": {"steel": STEEL, "dark": DARK, "red": RED, "rubber": RUBBER},
    "dolly": {"frame": STEEL, "plate": DARK, "tape": (48, 50, 56), "bar": RED,
              "rubber": RUBBER},
    # A kids' scooter: painted teal frame, yellow grips, charcoal deck with black tape.
    "scooter": {"frame": (24, 198, 180), "stem": (16, 158, 144), "deck": (52, 54, 62),
                "tape": (30, 32, 36), "handle": (240, 196, 40), "rubber": RUBBER},
}

PATCH, COLOR = {}, {}

verts, uvs, norms, faces = [], [], [], []
MODEL = ATLAS = CARD = PREVIEW = None


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def unit(v):
    length = math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    return (v[0] / length, v[1] / length, v[2] / length)


def normal(a, b, c):
    n = cross((b[0] - a[0], b[1] - a[1], b[2] - a[2]), (c[0] - a[0], c[1] - a[1], c[2] - a[2]))
    length = math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2])
    return None if length < 1e-9 else (n[0] / length, n[1] / length, n[2] / length)


def quad(a, b, c, d, patch):
    """A flat quad as two triangles sharing one texel."""
    n = normal(a, b, c)
    if n is None:
        return
    u, v = PATCH[patch]
    base = len(verts)
    for p in (a, b, c, d):
        verts.append(p)
        uvs.append((u, v))
        norms.append(n)
    faces.append((base, base + 1, base + 2))
    faces.append((base, base + 2, base + 3))


def tri(a, b, c, patch):
    n = normal(a, b, c)
    if n is None:
        return
    u, v = PATCH[patch]
    base = len(verts)
    for p in (a, b, c):
        verts.append(p)
        uvs.append((u, v))
        norms.append(n)
    faces.append((base, base + 1, base + 2))


def bar(p0, p1, thick, patch):
    """A square-section bar between two points."""
    d = unit((p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]))
    side = unit(cross(d, (0.0, 1.0, 0.0) if abs(d[1]) < 0.9 else (1.0, 0.0, 0.0)))
    up = unit(cross(d, side))
    h = thick / 2

    def at(p, sx, sy):
        return (p[0] + (side[0] * sx + up[0] * sy) * h,
                p[1] + (side[1] * sx + up[1] * sy) * h,
                p[2] + (side[2] * sx + up[2] * sy) * h)

    corners = ((1, 1), (-1, 1), (-1, -1), (1, -1))
    for i in range(4):
        a, b = corners[i], corners[(i + 1) % 4]
        quad(at(p0, *a), at(p0, *b), at(p1, *b), at(p1, *a), patch)


def wheel(cx, cy, cz, radius, width, patch):
    """A short cylinder on the X axis: tread ring plus two disc caps."""
    seg = 12
    ring = [(math.cos(2 * math.pi * i / seg), math.sin(2 * math.pi * i / seg)) for i in range(seg)]
    for i in range(seg):
        y0, z0 = ring[i]
        y1, z1 = ring[(i + 1) % seg]
        quad((cx - width / 2, cy + y0 * radius, cz + z0 * radius),
             (cx - width / 2, cy + y1 * radius, cz + z1 * radius),
             (cx + width / 2, cy + y1 * radius, cz + z1 * radius),
             (cx + width / 2, cy + y0 * radius, cz + z0 * radius), patch)
        for x in (cx - width / 2, cx + width / 2):
            tri((x, cy, cz), (x, cy + y0 * radius, cz + z0 * radius),
                (x, cy + y1 * radius, cz + z1 * radius), patch)


def slab(x0, x1, y0, y1, z0, z1, patch, top=None):
    """An axis-aligned box; the top face can take its own patch so a deck reads as a deck."""
    quad((x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1), top or patch)
    quad((x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1), patch)
    quad((x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), patch)
    quad((x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1), patch)
    quad((x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0), patch)
    quad((x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0), patch)


# ----------------------------------------------------------------------------- cart

RIM = 0.58
FRONT = -0.36
BACK = 0.24
HALF_W = 0.27
TAPER = 0.74
HANDLE = 0.92


def plan(t):
    """Basket plan at height fraction t, tapered inward at the floor."""
    k = TAPER + (1 - TAPER) * t
    return HALF_W * k, FRONT * k, BACK * k


def cart():
    def basket_wires():
        for t in (0.0, 0.33, 0.66, 1.0):
            w, z0, z1 = plan(t)
            y = FLOOR + (RIM - FLOOR) * t
            bar((-w, y, z0), (w, y, z0), 0.013, "steel")
            bar((-w, y, z1), (w, y, z1), 0.013, "steel")
            bar((-w, y, z0), (-w, y, z1), 0.013, "steel")
            bar((w, y, z0), (w, y, z1), 0.013, "steel")

        # Vertical wires lean in with the taper, so they meet both rings.
        def wires(p0, p1, count):
            for i in range(1, count - 1):
                s = i / (count - 1.0)
                x = p0[0] + (p1[0] - p0[0]) * s
                z = p0[1] + (p1[1] - p0[1]) * s
                bar((x * TAPER, FLOOR, z * TAPER), (x, RIM, z), 0.008, "steel")

        wires((-HALF_W, FRONT), (HALF_W, FRONT), 11)
        wires((-HALF_W, BACK), (HALF_W, BACK), 11)
        wires((-HALF_W, FRONT), (-HALF_W, BACK), 7)
        wires((HALF_W, FRONT), (HALF_W, BACK), 7)

        # Floor grid: the rider is visibly standing on wires.
        for i in range(8):
            x = -HALF_W * TAPER + 2 * HALF_W * TAPER * i / 7.0
            bar((x, FLOOR, FRONT * TAPER), (x, FLOOR, BACK * TAPER), 0.008, "steel")
        for i in range(8):
            z = FRONT * TAPER + (BACK - FRONT) * TAPER * i / 7.0
            bar((-HALF_W * TAPER, FLOOR, z), (HALF_W * TAPER, FLOOR, z), 0.008, "steel")

    def handle():
        z0, z1 = BACK * 0.94, BACK + 0.12
        for x in (-HALF_W * 0.86, HALF_W * 0.86):
            bar((x, RIM, z0), (x, HANDLE, z1), 0.020, "steel")
        bar((-HALF_W * 0.86, HANDLE, z1), (HALF_W * 0.86, HANDLE, z1), 0.032, "red")
        bar((-HALF_W, RIM, BACK), (HALF_W, RIM, BACK), 0.018, "red")

    def chassis():
        y = 0.105
        for x in (-HALF_W * 0.84, HALF_W * 0.84):
            bar((x, y, FRONT + 0.05), (x, y, BACK), 0.022, "dark")
        bar((-HALF_W * 0.84, y, FRONT + 0.05), (HALF_W * 0.84, y, FRONT + 0.05), 0.020, "dark")
        bar((-HALF_W * 0.84, y, BACK), (HALF_W * 0.84, y, BACK), 0.020, "dark")
        for x in (-HALF_W * 0.78, HALF_W * 0.78):
            for z in (FRONT + 0.07, BACK - 0.03):
                bar((x, y, z), (x, 0.075, z), 0.026, "dark")
                bar((x - 0.020, 0.055, z), (x + 0.020, 0.055, z), 0.020, "steel")
                wheel(x, 0.045, z, 0.045, 0.030, "rubber")

    basket_wires()
    handle()
    chassis()


# ---------------------------------------------------------------------------- dolly

# The ride is drawn at BOARD_SCALE (1.7x), so a bar has to be baked low to land under the
# rider's hands: 0.78 here is about 1.33 m in world, just below the shoulder.
DOLLY_TOP = 0.78  # top of the uprights, where the hands grip
DOLLY_LEAN = 0.26  # how far back the uprights lean at the top
DOLLY_PLATE = 0.42  # toe plate, front to back
DOLLY_W = 0.46


def dolly():
    half = DOLLY_W / 2
    # The toe plate the rider stands on, its top on the deck plane.
    slab(-half, half, FLOOR - 0.025, FLOOR, -0.34, 0.06, "plate", top="tape")
    # Uprights lean back a little, so the frame reads as a hand truck and not a wardrobe.
    for x in (-half + 0.03, half - 0.03):
        bar((x, FLOOR, 0.06), (x, DOLLY_TOP, DOLLY_LEAN), 0.030, "frame")
    bar((-half + 0.03, DOLLY_TOP, DOLLY_LEAN), (half - 0.03, DOLLY_TOP, DOLLY_LEAN),
        0.036, "bar")
    # Cross braces, following the lean of the uprights.
    for t in (0.34, 0.68):
        y = FLOOR + (DOLLY_TOP - FLOOR) * t
        z = 0.06 + (DOLLY_LEAN - 0.06) * t
        bar((-half + 0.03, y, z), (half - 0.03, y, z), 0.020, "plate")
    # Axle and the two big wheels, which is what the whole thing balances on.
    bar((-half - 0.02, FLOOR, 0.16), (half + 0.02, FLOOR, 0.16), 0.022, "plate")
    for x in (-half - 0.005, half + 0.005):
        wheel(x, FLOOR, 0.16, 0.13, 0.055, "rubber")
    # Struts from the plate's back corners down to the axle.
    for x in (-half + 0.05, half - 0.05):
        bar((x, FLOOR, 0.06), (x, FLOOR, 0.16), 0.020, "plate")


# -------------------------------------------------------------------------- scooter

SCOOTER_BAR = 0.72  # about 1.22 m at BOARD_SCALE: waist-high, so the stem is not a mast
SCOOTER_STEM = -0.30  # the stem rakes forward, putting the bar under the hands
SCOOTER_W = 0.17  # wide enough to look like a deck under two feet, not a stick


def scooter():
    """A chunky kick scooter: painted frame, kicktail, folding hinge, yellow grips.

    Deliberately not the dolly's thin grey tubing. A rider sees this from behind at a distance,
    so the silhouette and the paint both have to differ, not just the shape of the bar.
    """
    half = SCOOTER_W / 2
    # Deck with a kicktail: two slabs, the back one lifted so the tail reads as bent up.
    slab(-half, half, FLOOR - 0.030, FLOOR, -0.30, 0.16, "deck", top="tape")
    slab(-half, half, FLOOR - 0.030, FLOOR + 0.035, 0.16, 0.30, "deck", top="tape")
    # A rail along each edge of the deck, which the plain slab does not read as.
    for x in (-half, half):
        bar((x, FLOOR - 0.014, -0.30), (x, FLOOR - 0.014, 0.16), 0.016, "frame")
    # Wheels: small and fat, the way a kick scooter's are.
    wheel(0.0, 0.095, -0.40, 0.095, 0.055, "rubber")
    wheel(0.0, 0.085, 0.36, 0.085, 0.050, "rubber")
    # Fork blades down to the front axle.
    for x in (-0.045, 0.045):
        bar((x, FLOOR - 0.01, -0.28), (x, 0.095, -0.40), 0.024, "frame")
    # Folding hinge, then a fat raked stem up to the bar.
    slab(-0.055, 0.055, FLOOR - 0.02, FLOOR + 0.05, -0.30, -0.20, "frame")
    bar((0.0, FLOOR + 0.02, -0.25), (0.0, SCOOTER_BAR, SCOOTER_STEM), 0.048, "stem")
    # T-bar: painted bar, yellow grips at the ends.
    bar((-0.21, SCOOTER_BAR, SCOOTER_STEM), (0.21, SCOOTER_BAR, SCOOTER_STEM), 0.034, "frame")
    for s in (-1, 1):
        bar((s * 0.125, SCOOTER_BAR, SCOOTER_STEM), (s * 0.215, SCOOTER_BAR, SCOOTER_STEM),
            0.046, "handle")
    # Brake fender hugging the back wheel.
    slab(-0.06, 0.06, 0.175, 0.20, 0.24, 0.34, "frame")


# ----------------------------------------------------------------------------- bake


def screen(q, yaw, pitch):
    cy, sy = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)
    x = q[0] * cy - q[2] * sy
    z = q[0] * sy + q[2] * cy
    y = q[1] * cp - z * sp
    d = q[0] * sy * cp + q[1] * sp + q[2] * cy * cp
    return x, y, d


def raster(w, h, scale, ox, oy, yaw, pitch, light):
    """Painter's algorithm: no z-buffer, which is fine for one convex-ish object."""
    cy, sy = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)
    tris = []
    for f in faces:
        n = norms[f[0]]
        if n[0] * sy * cp + n[1] * sp + n[2] * cy * cp > 0.02:
            continue  # back face
        pts, depth = [], 0.0
        for q in [verts[i] for i in f]:
            x, y, d = screen(q, yaw, pitch)
            depth += d / 3.0
            pts.append((ox + x * scale, oy - y * scale))
        shade = 0.45 + 0.55 * max(0.0, n[0] * light[0] + n[1] * light[1] + n[2] * light[2])
        base = next(c for name, c in COLOR.items() if PATCH[name] == uvs[f[0]])
        tris.append((depth, pts, tuple(min(255, round(c * shade)) for c in base)))
    tris.sort(key=lambda t: -t[0])
    colour = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(colour)
    m = ImageDraw.Draw(mask)
    for _, pts, col in tris:
        d.polygon(pts, fill=col + (255,))
        m.polygon(pts, fill=255)
    return colour, mask


CARD_W, CARD_H = 243, 319


def write_obj(name):
    MODEL.parent.mkdir(parents=True, exist_ok=True)
    lines = ["# %s ride, baked by mockups/render-rides.py. Y up, metres, wheels at Y=0." % name]
    lines += ["v %.4f %.4f %.4f" % p for p in verts]
    lines += ["vt %.4f %.4f" % uv for uv in uvs]
    lines += ["vn %.4f %.4f %.4f" % n for n in norms]
    for f in faces:
        lines.append("f %d/%d/%d %d/%d/%d %d/%d/%d" % (f[0] + 1, f[0] + 1, f[0] + 1,
                                                      f[1] + 1, f[1] + 1, f[1] + 1,
                                                      f[2] + 1, f[2] + 1, f[2] + 1))
    MODEL.write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_atlas():
    """One block per layer, the atlas split evenly, so a ride may have any number of parts.

    Four layers land on exactly the old 64 px blocks, which is why the cart's atlas does not
    change; six split into six 42 px blocks instead of overlapping.
    """
    ATLAS.parent.mkdir(parents=True, exist_ok=True)
    im = Image.new("RGBA", (256, 256), (0, 0, 0, 255))
    d = ImageDraw.Draw(im)
    half = (256 // len(PATCH)) // 2
    for name, (u, _) in PATCH.items():
        cx = round(u * 256)
        d.rectangle((cx - half, 96, cx + half, 160), fill=COLOR[name] + (255,))
    im.save(ATLAS, optimize=True)


def preview(name):
    """Orthographic 3/4 painter's-algorithm render, only to eyeball the generator."""
    yaw, pitch = math.radians(-32), math.radians(18)
    light = unit((0.45, 0.85, 0.3))
    scale, ox, oy = 330, 260, 395
    colour, _ = raster(520, 520, scale, ox, oy, yaw, pitch, light)
    im = Image.new("RGB", (520, 520), (232, 236, 240))
    im.paste(colour, (0, 0), colour)
    im.save(PREVIEW)


def card(name):
    """The locker card: the ride on transparency, with the same dark rim the decks get."""
    yaw, pitch = math.radians(-30), math.radians(14)
    light = unit((0.45, 0.85, 0.3))
    xs, ys = [], []
    for p in verts:
        x, y, _ = screen(p, yaw, pitch)
        xs.append(x)
        ys.append(y)
    # Fit both axes: the diagonal view makes a ride wider than it looks from the side.
    scale = min((CARD_W - 28) / (max(xs) - min(xs)), (CARD_H - 28) / (max(ys) - min(ys)))
    ox = CARD_W / 2 - (max(xs) + min(xs)) / 2 * scale
    oy = CARD_H / 2 + (max(ys) + min(ys)) / 2 * scale
    colour, mask = raster(CARD_W, CARD_H, scale, ox, oy, yaw, pitch, light)
    rim = mask.filter(ImageFilter.MaxFilter(7))
    out = Image.new("RGBA", (CARD_W, CARD_H), (0, 0, 0, 0))
    out.paste((14, 16, 20, 255), (0, 0), rim)
    out.paste(colour, (0, 0), colour)
    CARD.parent.mkdir(parents=True, exist_ok=True)
    out.save(CARD, optimize=True)


# name, builder, skin index
RIDES = [("cart", cart, 10), ("dolly", dolly, 11), ("scooter", scooter, 12)]


def build(name, builder, index):
    global verts, uvs, norms, faces, MODEL, ATLAS, CARD, PREVIEW, PATCH, COLOR
    verts, uvs, norms, faces = [], [], [], []
    # One texel per layer, evenly spread along the atlas mid row, matching write_atlas().
    COLOR = LAYERS[name]
    PATCH = {part: ((i + 0.5) / len(COLOR), 0.5) for i, part in enumerate(COLOR)}
    MODEL = MODELS / (name + ".obj")
    ATLAS = ATLASES / ("skin_%d.png" % index)
    CARD = CARDS / ("deck_%d.png" % index)
    PREVIEW = MOCKUPS_DIR / (name + "-preview.png")
    builder()
    write_obj(name)
    write_atlas()
    preview(name)
    card(name)
    print("%s: %d verts, %d tris -> %s" % (name, len(verts), len(faces), MODEL))


def main():
    wanted = [a for a in sys.argv[1:] if not a.startswith("-")]
    for name, builder, index in RIDES:
        if wanted and name not in wanted:
            continue
        build(name, builder, index)


if __name__ == "__main__":
    main()
