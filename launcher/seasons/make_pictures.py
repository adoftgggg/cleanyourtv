#!/usr/bin/env python3
"""Builds the launcher's season pictures (season_scene) from the photos listed in pictures.json.

    python launcher/seasons/make_pictures.py        (needs Pillow and numpy)

An object is cut out of its photo, a landscape melts away all round (see place), and the result is saved as WebP in the
launcher's drawable-nodpi. The small bright lights of a photo
marked "lights" are found here too, so that SeasonView can make those very bulbs twinkle: they go into SeasonPictures.java.
"""
import json
import pathlib

import numpy as np
from PIL import Image, ImageFilter

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
OUT = ROOT / "launcher/app/src/main/res/drawable-nodpi"
JAVA = ROOT / "launcher/app/src/main/java/com/gathin/tvhome/SeasonPictures.java"
W, H = 1920, 704   # the band over the tiles: 960 by 352 of a 960 by 540 screen (SeasonView.DEPTH)
GROUNDS = {"night": (11, 14, 20), "day": (241, 244, 249)}   # home_background, dark and light


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def blob(cx, cy, rx, ry, soft=0.5, seed=3):
    """A cloud-shaped patch, 1 in its middle and 0 at its rim, whose edge follows no straight line."""
    y, x = np.mgrid[0:H, 0:W].astype(np.float32) / 2
    u, v = (x - cx) / rx, (y - cy) / ry
    angle = np.arctan2(v, u)
    rng = np.random.default_rng(seed)
    rim = sum(rng.uniform(0.02, 0.055) * np.sin(k * angle + rng.uniform(0, 6.3)) for k in range(2, 8))
    d = (np.abs(u) ** 2.3 + np.abs(v) ** 2.3) ** (1 / 2.3) + rim
    return 1 - smooth(1 - soft, 1, d)


def place(im, spec, mode):
    """Sets the photo over the tiles and under the round buttons, on Home's own background. An object is cut out of its photo
    (NAME.matte.png beside it) and stands there whole, in a faint light of its own; a
    landscape keeps no border either: it melts away all round, in an uneven line."""
    im = im.convert("RGB")
    matte = HERE / "photos" / (spec.get("matte", spec["name"]) + ".matte.png")
    cut = Image.open(matte).convert("L").resize(im.size, Image.LANCZOS) if matte.exists() else None
    ground = np.array(GROUNDS[mode], np.float32)
    day = mode == "day"
    if cut and "at" not in spec:
        shape = cut
        box = shape.getbbox()
        im, shape = im.crop(box), shape.crop(box)
        x0, y0, x1, y1 = spec.get("in", [500, 84, 930, 340])   # the room it may fill, on the 960 by 540 screen
        k = min((x1 - x0) * 2 / im.width, (y1 - y0) * 2 / im.height)
        size = (round(im.width * k), round(im.height * k))
        im, shape = im.resize(size, Image.LANCZOS), shape.resize(size, Image.LANCZOS)
        left, top = round((x0 + x1) - size[0] / 2), y1 * 2 - size[1]
        if x1 == W // 2:   # it runs on past the screen's edge, as in its photo
            left = W - size[0]
        a = np.tile(ground, (H, W, 1))
        halo = blob((x0 + x1) / 2, (top / 2 + y1) / 2, size[0] / 2 * 0.95, size[1] / 2 * 0.95, 1.0)
        halo *= 1 - smooth(290, 348, np.mgrid[0:H, 0:W][0].astype(np.float32) / 2)   # gone before the band ends
        halo = halo[..., None]
        a += halo * (np.array(spec.get("halo", [255, 190, 120]), np.float32) - ground) * (spec.get("shine", 0.13) * (0.9 if day else 1))
        part = np.clip(np.asarray(im).astype(np.float32) * spec.get(mode, spec.get("light", 1.0)), 0, 255)
        spot = a[top:top + size[1], left:left + size[0]]
        m = np.asarray(shape).astype(np.float32)[..., None] / 255
        if spec.get("head"):   # the same for one cut by the upper border
            m = m * smooth(0, spec["head"] * 2, np.arange(size[1], dtype=np.float32))[:, None, None]
        if spec.get("foot"):   # cut by its photo's lower border: let it sink into the ground instead
            m = m * (1 - smooth(size[1] - spec["foot"] * 2, size[1], np.arange(size[1], dtype=np.float32)))[:, None, None]
        spot[:] = part * m + spot * (1 - m)
        out = a
    else:
        if spec.get("mirror"):
            im = im.transpose(Image.FLIP_LEFT_RIGHT)
        w, h = im.size
        for l, t, r, b in spec.get("blur", []):   # shop signs would read backwards
            box = (round(l * w), round(t * h), round(r * w), round(b * h))
            part = im.crop(box)
            plain = part.filter(ImageFilter.GaussianBlur(16)).point(lambda v: round(v * 0.55))
            soft = Image.new("L", part.size, 0)
            edge = 7
            soft.paste(255, (edge, edge, part.width - edge, part.height - edge))
            im.paste(plain, box[:2], soft.filter(ImageFilter.GaussianBlur(edge / 2)))
        # "at": where the photo's middle goes on the screen, and how tall the whole photo is there.
        cx, cy, tall = spec["at"]
        im = im.resize((round(tall * 2 * w / h), round(tall * 2)), Image.LANCZOS)
        a = np.tile(ground, (H, W, 1))
        left, top = round(cx * 2 - im.width / 2), round(cy * 2 - im.height / 2)
        part = np.asarray(im).astype(np.float32) * spec.get(mode, spec.get("light", 1.0))
        l, t, r, b = max(0, left), max(0, top), min(W, left + im.width), min(H, top + im.height)
        a[t:b, l:r] = part[t - top:b - top, l - left:r - left]
        # Where the photo itself ends on the screen it has long faded, so its own border never shows.
        y, x = np.mgrid[0:H, 0:W].astype(np.float32)
        inside = np.ones((H, W), np.float32)
        for edge, near in ((left, x - left), (top, y - top), (W - left - im.width, left + im.width - x), (H - top - im.height, top + im.height - y)):
            if edge > 0:
                inside *= smooth(2, 150, near)
        seen = blob(*spec["patch"], spec.get("soft", 0.6)) * inside
        y, x = np.mgrid[0:H, 0:W].astype(np.float32) / 2
        # Nothing bright under the round buttons, nothing at all by the tiles.
        clear = spec.get("clear", [70, 112, 322, 350])
        seen *= 1 - (1 - smooth(clear[0], clear[1], y)) * smooth(560, 660, x)
        seen *= 1 - smooth(clear[2], clear[3], y)
        seen = seen[..., None]
        out = np.clip(a, 0, 255) * seen + ground * (1 - seen)
    out = out + np.random.default_rng(5).uniform(-0.9, 0.9, (H, W, 1))   # no steps in the long fades
    return Image.fromarray(np.clip(out + 0.5, 0, 255).astype(np.uint8))


def lights(im, most=64):
    """The small bright spots away from the clock, strongest first and well apart: x, y (960x540), RGB."""
    a = np.asarray(im).astype(np.float32)
    lum = a.max(axis=2)
    around = np.asarray(im.filter(ImageFilter.GaussianBlur(14))).astype(np.float32).max(axis=2)
    score = np.where(lum > 175, lum - around, 0)
    score[int(H * 0.93):] = 0
    score[:, :int(W * 0.45)] = 0
    score[:, int(W * 0.985):] = 0
    found = []
    for i in np.argsort(score.ravel())[::-1][:60000]:
        y, x = divmod(int(i), W)
        if score[y, x] < 40 or len(found) >= most:
            break
        if all((x - p[0]) ** 2 + (y - p[1]) ** 2 > 26 ** 2 for p in found):
            c = np.asarray(im.crop((x - 5, y - 5, x + 6, y + 6))).reshape(-1, 3).astype(np.float32).mean(axis=0)
            c = c / max(1, c.max()) * 255
            found.append((x, y, int(c[0]) << 16 | int(c[1]) << 8 | int(c[2])))
    return [(x // 2, y // 2, c) for x, y, c in found]


def main():
    rows, total = [], 0
    for spec in json.loads((HERE / "pictures.json").read_text(encoding="utf-8")):
        for mode in spec.get("modes", ["night", "day"]):
            im = place(Image.open(ROOT / spec["photo"]), spec, mode)
            name = f'season_{spec["name"]}_{mode}'
            im.save(OUT / f"{name}.webp", quality=spec.get("quality", 78), method=6)
            size = (OUT / f"{name}.webp").stat().st_size
            total += size
            at = lights(im) if spec.get("lights") else []
            glow = [n for g in spec.get("glow", []) for n in g]
            rows.append((spec["scene"], mode == "day", name, spec["moves"], at, glow))
            print(f"{name}: {size // 1024} KB, {len(at)} lights")
    body = ",\n".join(
        f'            new SeasonPictures("{s}", {str(d).lower()}, R.drawable.{n}, "{m}",\n                    new int[] {{'
        + ", ".join(f"{x}, {y}, 0x{c:06X}" for x, y, c in a) + "},\n                    new int[] {"
        + ", ".join(map(str, g)) + "})" for s, d, n, m, a, g in rows)
    JAVA.write_text(f'''package com.gathin.tvhome;

/**
 * The photos behind Home for each scene (Season), what moves over each (SeasonView), and where its lights are. Written by
 * launcher/seasons/make_pictures.py; the photos and their licences are in launcher/seasons/CREDITS.md.
 */
final class SeasonPictures {{
    final String scene, moves;
    /** For Home in light, by day; else for the dark one. */
    final boolean day;
    final int picture;
    /** Bulbs and windows that twinkle: x, y on a 960 by 540 screen, colour. */
    final int[] lights;
    /** A flame's glow: x, y, radius, colour. */
    final int[] glow;

    private SeasonPictures(String scene, boolean day, int picture, String moves, int[] lights, int[] glow) {{
        this.scene = scene;
        this.day = day;
        this.picture = picture;
        this.moves = moves;
        this.lights = lights;
        this.glow = glow;
    }}

    /** The date's picture for a scene, another one each day when it has several; null when it has none for that light. */
    static SeasonPictures of(String scene, boolean day, long date) {{
        int n = 0;
        for (SeasonPictures p : ALL) if (p.day == day && p.scene.equals(scene)) n++;
        if (n == 0) return null;
        int k = (int) Math.floorMod(date, (long) n);
        for (SeasonPictures p : ALL) if (p.day == day && p.scene.equals(scene) && k-- == 0) return p;
        return null;
    }}

    private static final SeasonPictures[] ALL = {{
{body}}};
}}
''', encoding="utf-8", newline="\n")
    print(total // 1024, "KB in all")


if __name__ == "__main__":
    main()
