"""Copy the PGM map collection into OTL's bundled gallery.

Source is Warzone/PublicMaps, the same dataset the mcresourcepile site renders. Everything
lands in src/main/resources/assets/otl/maps, so the mod ships the maps and makes no request.

Run from the repo root:  python tools/sync_public_maps.py [--limit N] [--dry-run]
Re-runs only fetch files whose source blob changed (manifest in tools/.cache).
"""
import argparse
import json
import re
import shutil
import sys
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from io import BytesIO
from pathlib import Path

from PIL import Image

REPO = "Warzone/PublicMaps"
BRANCH = "main"
ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/otl/maps"
CACHE = ROOT / "tools/.cache"
MANIFEST = CACHE / "publicmaps.json"
THUMB = 170
VARIANTS = {
    "christmas", "halloween", "pride", "april_fools", "easter", "summer", "winter",
    "new_year", "valentines", "birthday", "anniversary", "spooky", "festive",
}
# Arcade/Standard is the site's "Arcade" category; elsewhere "Standard" sits under DTM.
CATEGORY = {"Standard": "Arcade"}


def fetch(url, timeout=60):
    req = urllib.request.Request(url, headers={"User-Agent": "OTL-map-sync"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.read()


def tree():
    CACHE.mkdir(parents=True, exist_ok=True)
    cached = CACHE / "publicmaps-tree.json"
    if cached.is_file() and time.time() - cached.stat().st_mtime < 3600:
        return json.loads(cached.read_text("utf-8"))
    data = json.loads(fetch(f"https://api.github.com/repos/{REPO}/git/trees/{BRANCH}?recursive=1"))
    if data.get("truncated"):
        raise SystemExit("GitHub tree was truncated; refusing to sync a partial index")
    cached.write_text(json.dumps(data), "utf-8")
    return data


def slug(text):
    return re.sub(r"_+", "_", re.sub(r"[^a-z0-9]+", "_", text.lower())).strip("_")


def gamemode(parts):
    if parts[0] in ("CTW", "KoTH"):
        return parts[0]
    return CATEGORY.get(parts[1], parts[1])


def layout(path):
    """(gamemode, map slug, variant) for a map.xml path; variant folders are not map names."""
    parts = path.split("/")[:-1]
    variant = ""
    # A trailing variant folder only counts when a map folder sits before it.
    if len(parts) >= 3 and parts[-1].lower() in VARIANTS:
        variant = slug(parts.pop())
    return slug(gamemode(parts)), slug(parts[-1]), variant

def existing():
    """Bundled map keys, so a map already shipped is never duplicated or overwritten."""
    found = set()
    for xml in ASSETS.rglob("map.xml"):
        rel = xml.relative_to(ASSETS).parent.parts
        if len(rel) < 2:
            continue
        variant = rel[-1] if rel[-1].lower() in VARIANTS else ""
        found.add((rel[-2].lower() if variant else rel[-1].lower(), variant))
    return found


def thumbnail(png):
    # The client crops previews to a centred square and never draws them past 170px.
    image = Image.open(BytesIO(png)).convert("RGB")
    width, height = image.size
    side = min(width, height)
    left, top = (width - side) // 2, (height - side) // 2
    image = image.crop((left, top, left + side, top + side))
    if side != THUMB:
        image = image.resize((THUMB, THUMB), Image.LANCZOS)
    image = image.quantize(256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    out = BytesIO()
    image.save(out, "PNG", optimize=True)
    return out.getvalue()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--limit", type=int, default=0, help="stop after N new maps")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--refresh", action="store_true", help="re-download unchanged files")
    args = ap.parse_args()

    manifest = json.loads(MANIFEST.read_text("utf-8")) if MANIFEST.is_file() else {}
    known = existing()
    blobs = {e["path"]: e for e in tree()["tree"] if e["type"] == "blob"}
    targets = []
    seen = set()
    for path in sorted(blobs):
        if not path.endswith("/map.xml") or path.startswith("includes/"):
            continue
        mode, name, variant = layout(path)
        key = (name, variant)
        if key in known or key in seen:
            continue
        png = path[:-8] + "/map.png"
        if png not in blobs:
            continue
        seen.add(key)
        targets.append((path, png, mode, name, variant))
    if args.limit:
        targets = targets[: args.limit]

    print(f"{len(targets)} new maps to add")
    if args.dry_run:
        for _, _, mode, name, variant in targets[:20]:
            print(f"  {mode}/{name}{'/' + variant if variant else ''}")
        return

    added = 0
    def sync(job):
        nonlocal added
        xml_path, png_path, mode, name, variant = job
        folder = ASSETS / mode / name / variant if variant else ASSETS / mode / name
        xml_url = f"https://raw.githubusercontent.com/{REPO}/{BRANCH}/{urllib.parse.quote(xml_path)}"
        png_url = f"https://raw.githubusercontent.com/{REPO}/{BRANCH}/{urllib.parse.quote(png_path)}"
        try:
            changed = args.refresh or manifest.get(xml_path) != blobs[xml_path]["sha"]
            data = fetch(xml_url) if changed else None
            thumb = thumbnail(fetch(png_url)) if changed else None
            folder.mkdir(parents=True, exist_ok=True)
            if data is not None:
                (folder / "map.xml").write_bytes(data)
            if thumb is not None:
                (folder / "map.png").write_bytes(thumb)
            manifest[xml_path] = blobs[xml_path]["sha"]
            added += 1
            if added % 25 == 0:
                print(f"  {added}/{len(targets)}")
        except Exception as exc:  # one bad map must not stop the sync
            print(f"  skip {xml_path}: {exc}", file=sys.stderr)

    with ThreadPoolExecutor(max_workers=8) as pool:
        list(pool.map(sync, targets))
    CACHE.mkdir(parents=True, exist_ok=True)
    MANIFEST.write_text(json.dumps(manifest, indent=1, sort_keys=True), "utf-8")
    print(f"added {added} maps; run the build to regenerate the preview index")


if __name__ == "__main__":
    main()
