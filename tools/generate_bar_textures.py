#!/usr/bin/env python3
"""Generate the five 256x16 HUD bar textures.

The textures are drawn at native 256x16 and are later cropped/stretched by
CustomHudOverlay. Backgrounds have rounded ends and are semi-transparent;
fill layers use a vertical gradient plus a thin top highlight.
"""

from __future__ import annotations

import pathlib
from PIL import Image, ImageDraw

W, H = 256, 16
OUT = pathlib.Path("src/main/resources/assets/blueshield/textures/gui")
OUT.mkdir(parents=True, exist_ok=True)


def lerp(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))  # type: ignore[return-value]


def gradient_fill(top: str, mid: str, bottom: str, radius: int = 7) -> Image.Image:
    a = tuple(int(top[i:i + 2], 16) for i in (0, 2, 4))
    b = tuple(int(mid[i:i + 2], 16) for i in (0, 2, 4))
    c = tuple(int(bottom[i:i + 2], 16) for i in (0, 2, 4))

    image = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    for y in range(H):
        t = y / (H - 1)
        colour = lerp(a, b, t * 2) if t < 0.5 else lerp(b, c, (t - 0.5) * 2)
        for x in range(W):
            image.putpixel((x, y), (*colour, 255))

    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, W - 1, H - 1], radius=radius, fill=255)
    image.putalpha(mask)

    # 1px highlight along the top and a darker bottom lip.
    for x in range(radius, W - radius):
        image.putpixel((x, 1), (255, 255, 255, 95))
    for x in range(radius, W - radius):
        image.putpixel((x, H - 2), (0, 0, 0, 45))
    return image


def background() -> Image.Image:
    image = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([0, 0, W - 1, H - 1], radius=8, fill=(12, 14, 19, 205),
                           outline=(0, 0, 0, 235), width=1)
    draw.line([9, 1, W - 10, 1], fill=(255, 255, 255, 22), width=1)
    draw.line([9, H - 2, W - 10, H - 2], fill=(0, 0, 0, 90), width=1)
    return image


def main() -> None:
    bars = {
        "bar_bg": background(),
        "bar_red": gradient_fill("FF7A7A", "D93636", "8E1B1B"),
        "bar_blue": gradient_fill("7FB2FF", "2166FF", "123E9E"),
        "bar_yellow": gradient_fill("FFE59A", "D9A441", "8A5A1E"),
        "bar_gold": gradient_fill("FFF3A0", "FFD24A", "B37A00"),
    }

    for name, image in bars.items():
        path = OUT / f"{name}.png"
        image.save(path)
        print(f"[DPA_UI] {{\"stage\":\"render\",\"primary\":\"{path.resolve()}\",\"size\":[256,16]}}")

    # Preview at native HUD size on a dark background.
    preview = Image.new("RGBA", (190, 44), (23, 32, 51, 255))
    rows = [("bar_gold", 4, 6, 0.55), ("bar_blue", 12, 6, 0.70),
            ("bar_red", 20, 8, 0.90), ("bar_yellow", 30, 6, 0.65)]
    for name, y, h, ratio in rows:
        preview.alpha_composite(bars["bar_bg"].resize((182, h)), (4, y))
        fill = bars[name]
        fw = max(1, round(180 * ratio))
        src = max(1, round(256 * ratio))
        preview.alpha_composite(fill.crop((0, 0, src, H)).resize((fw, h - 2)), (5, y + 1))
    preview.resize((preview.width * 4, preview.height * 4), Image.NEAREST).save("/tmp/hud_bars_preview.png")


if __name__ == "__main__":
    main()
