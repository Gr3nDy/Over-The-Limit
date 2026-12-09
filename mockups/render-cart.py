"""Bake the shopping-cart ride: one OBJ with explicit UVs, a flat-colour atlas, and a preview.

The cart is drawn through the same pivot as the deck, so the basket floor sits at Y=0.13 exactly
where the deck's top face is; the feet land on the wire floor and the wheels touch Y=0. Metres,
Y up, length along Z, like skateboard.obj. Faces carry their own UV, so the reader needs no
position-based mapping: a flat-shaded cart only needs one texel per part. Patches sit on the
texture's mid row so a flipped V convention cannot change the colours.

    python mockups/render-cart.py            # write the OBJ, atlas and preview
"""

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/resources/assets/otl/models/cart.obj"
ATLAS = ROOT / "src/main/resources/assets/otl/textures/boards/skin_10.png"
CARD = ROOT / "src/main/resources/assets/otl/textures/locker/deck_10.png"
PREVIEW = ROOT / "mockups/cart-preview.png"

# Atlas: one flat colour per 64 px block, all on the mid row.
PATCH = {
    "steel": (0.125, 0.5),
    "dark": (0.375, 0.5),
    "red": (0.625, 0.5),
    "rubber": (0.875, 0.5),
}
COLOR = {
    "steel": (154, 160, 168),
    "dark": (74, 78, 86),
    "red": (198, 52, 44),
    "rubber": (26, 26, 30),
}

FLOOR = 0.13  # the deck's top face, where the feet land
RIM = 0.58
FRONT = -0.36
BACK = 0.24
HALF_W = 0.27
TAPER = 0.74
HANDLE = 0.92

verts, uvs, norms, faces = [], [], [], []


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


def plan(t):
    """Basket plan at height fraction t, tapered inward at the floor."""
    k = TAPER + (1 - TAPER) * t
    return HALF_W * k, FRONT * k, BACK * k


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


def write_obj():
    MODEL.parent.mkdir(parents=True, exist_ok=True)
    lines = ["# Shopping-cart ride, baked by mockups/render-cart.py. Y up, metres, wheels at Y=0."]
    lines += ["v %.4f %.4f %.4f" % p for p in verts]
    lines += ["vt %.4f %.4f" % uv for uv in uvs]
    lines += ["vn %.4f %.4f %.4f" % n for n in norms]
    for f in faces:
        lines.append("f %d/%d/%d %d/%d/%d %d/%d/%d" % (f[0] + 1, f[0] + 1, f[0] + 1,
                                                      f[1] + 1, f[1] + 1, f[1] + 1,
                                                      f[2] + 1, f[2] + 1, f[2] + 1))
    MODEL.write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_atlas():
    ATLAS.parent.mkdir(parents=True, exist_ok=True)
    im = Image.new("RGBA", (256, 256), (0, 0, 0, 255))
    d = ImageDraw.Draw(im)
    for name, (u, _) in PATCH.items():
        cx = u * 256
        d.rectangle((cx - 32, 96, cx + 32, 160), fill=COLOR[name] + (255,))
    im.save(ATLAS, optimize=True)


def preview():
    """Orthographic 3/4 painter's-algorithm render, only to eyeball the generator."""
    yaw, pitch = math.radians(-32), math.radians(18)
    light = unit((0.45, 0.85, 0.3))
    scale, ox, oy = 330, 260, 395
    colour, _ = raster(520, 520, scale, ox, oy, yaw, pitch, light)
    im = Image.new("RGB", (520, 520), (232, 236, 240))
    im.paste(colour, (0, 0), colour)
    im.save(PREVIEW)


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


def card():
    """The locker card: the cart on transparency, with the same dark rim the decks get."""
    yaw, pitch = math.radians(-30), math.radians(14)
    light = unit((0.45, 0.85, 0.3))
    xs, ys = [], []
    for p in verts:
        x, y, _ = screen(p, yaw, pitch)
        xs.append(x)
        ys.append(y)
    # Fit both axes: the diagonal view makes the cart wider than it looks from the side.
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


CARD_W, CARD_H = 243, 319


basket_wires()
handle()
chassis()
write_obj()
write_atlas()
preview()
card()
print("cart: %d verts, %d tris -> %s" % (len(verts), len(faces), MODEL))
