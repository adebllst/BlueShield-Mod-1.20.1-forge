#!/usr/bin/env python3
"""Render an editable pixel-grid spec (`tools/textures/*.json`) to a PNG.

Why this exists
---------------
The item/effect specs used to be rendered by an external skill script that lived outside the
repository, so the pipeline broke whenever that script was unavailable. This renderer is stdlib +
Pillow only and is committed alongside the specs, so `tools/textures/*.json` is fully reproducible
from a clean checkout.

Spec format
-----------
    {
      "version": 1,
      "kind": "grid",
      "palette": { ".": null, "a": "1B1F25", ... },   # char -> RRGGBB, or null for transparent
      "rows": ["....", "..a.", ...]                    # all rows must have equal length
    }

Rules:
  * every row must be the same width, otherwise the spec is rejected (catches truncated edits);
  * every character must be present in `palette`;
  * output alpha is binary (0 or 255) so Minecraft's nearest-neighbour scaling never blurs edges;
  * palette colours are compared case-insensitively and stored as 6-digit hex without '#'.

Usage:
    python3 tools/render_texture_spec.py --spec tools/textures/fracture.json \
        --out src/main/resources/assets/blueshield/textures/mob_effect/fracture.png
    python3 tools/render_texture_spec.py --spec ... --out ... --preview /tmp/p.png --scale 12
"""

from __future__ import annotations

import argparse
import json
import sys
from typing import Dict, List, Optional, Tuple

try:
    from PIL import Image
except ImportError:  # pragma: no cover
    print("Pillow is required: pip install Pillow", file=sys.stderr)
    raise


RGBA = Tuple[int, int, int, int]


def parse_colour(value: Optional[str]) -> Optional[RGBA]:
    if value is None:
        return None
    text = str(value).strip().lstrip("#")
    if len(text) == 8:  # allow RRGGBBAA for future needs
        text = text[:6]
    if len(text) != 6:
        raise ValueError("bad colour %r (expected 6 hex digits)" % (value,))
    r = int(text[0:2], 16)
    g = int(text[2:4], 16)
    b = int(text[4:6], 16)
    return (r, g, b, 255)


def load_spec(path: str) -> Tuple[List[str], Dict[str, Optional[RGBA]]]:
    with open(path, encoding="utf-8") as handle:
        spec = json.load(handle)

    if spec.get("kind", "grid") != "grid":
        raise ValueError("%s: only kind='grid' is supported" % path)

    rows: List[str] = spec["rows"]
    if not rows:
        raise ValueError("%s: empty rows" % path)

    width = len(rows[0])
    for index, row in enumerate(rows):
        if len(row) != width:
            raise ValueError(
                "%s: row %d is %d wide, expected %d (ragged grid)"
                % (path, index, len(row), width)
            )

    palette: Dict[str, Optional[RGBA]] = {}
    for key, value in spec["palette"].items():
        if len(key) != 1:
            raise ValueError("%s: palette key %r must be a single character" % (path, key))
        palette[key] = parse_colour(value)

    used = {char for row in rows for char in row}
    missing = sorted(used - set(palette))
    if missing:
        raise ValueError("%s: rows use characters missing from palette: %s" % (path, missing))

    return rows, palette


def render(rows: List[str], palette: Dict[str, Optional[RGBA]]) -> Image.Image:
    height = len(rows)
    width = len(rows[0])
    image = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    pixels = image.load()
    for y, row in enumerate(rows):
        for x, char in enumerate(row):
            colour = palette[char]
            pixels[x, y] = (0, 0, 0, 0) if colour is None else colour
    return image


def main(argv: List[str]) -> int:
    parser = argparse.ArgumentParser(description="Render a pixel-grid spec to PNG.")
    parser.add_argument("--spec", required=True)
    parser.add_argument("--out", required=True)
    parser.add_argument("--preview", help="also write a scaled preview image")
    parser.add_argument("--scale", type=int, default=12, help="preview scale (integer, default 12)")
    parser.add_argument("--background", default=None,
                        help="preview background RRGGBB (default: transparent checkerboard off)")
    args = parser.parse_args(argv)

    rows, palette = load_spec(args.spec)
    image = render(rows, palette)
    image.save(args.out, optimize=True)
    print("wrote %s (%dx%d)" % (args.out, image.width, image.height))

    if args.preview:
        scale = max(1, int(args.scale))
        big = image.resize((image.width * scale, image.height * scale), Image.NEAREST)
        if args.background:
            bg = parse_colour(args.background)
            canvas = Image.new("RGBA", big.size, bg)
            canvas.alpha_composite(big)
            big = canvas
        big.save(args.preview)
        print("wrote %s (%dx%d)" % (args.preview, big.width, big.height))

    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
