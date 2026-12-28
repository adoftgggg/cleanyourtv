#!/usr/bin/env python3
"""Puts the finished season pictures (season_scene) into the launcher.

    python launcher/seasons/make_pictures.py        (needs Pillow, numpy and opencv-python)

table.py and nature.py photograph the scenes in Blender and sprites.py what falls and flies over them; sky.py sets each scene on Home's own
background. This script saves the result as WebP in the launcher's drawable-nodpi, finds the bulbs that SeasonView makes twinkle, draws
the candles' fire, and writes SeasonPictures.java. CREDITS.md says how to run the whole chain.
"""
import json
import os
import pathlib

import cv2
import numpy as np
from PIL import Image

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
STUDIO = pathlib.Path(os.environ.get("STUDIO", ROOT / "work/studio"))
OUT = ROOT / "launcher/app/src/main/res/drawable-nodpi"
JAVA = ROOT / "launcher/app/src/main/java/com/gathin/tvhome/SeasonPictures.java"
W, H = 1920, 704   # the band over the tiles: 960 by 352 of a 960 by 540 screen (SeasonView.DEPTH)
TILE = 64
STRIPS = {"snow": 3, "petals": 3, "roses": 3, "leaves": 4, "confetti": 6, "gold": 3, "butterfly": 0, "bat": 0}   # rows also kept out of focus


def strip(name, near):
    """A strip from sprites.py at the size it is drawn; its first rows once more, blurred like what passes close to the eye."""
    a = np.asarray(Image.open(STUDIO / f"out/strip_{name}.png").convert("RGBA")).astype(np.float32) / 255
    a[..., :3] *= a[..., 3:]
    rows = a.shape[0] * 16 // a.shape[1]
    a = cv2.resize(a, (TILE * 16, TILE * rows), interpolation=cv2.INTER_AREA)
    if near:
        soft = np.zeros_like(a)
        for r in range(rows):
            for f in range(16):
                box = np.s_[r * TILE:(r + 1) * TILE, f * TILE:(f + 1) * TILE]
                part = cv2.resize(a[box], (44, 44), interpolation=cv2.INTER_AREA)
                room = np.zeros((TILE, TILE, 4), np.float32)
                room[10:54, 10:54] = part
                soft[box] = cv2.GaussianBlur(room, (0, 0), 2.6)
        a = np.concatenate([a, soft])
    a[..., :3] = np.where(a[..., 3:] > 1e-3, a[..., :3] / np.maximum(a[..., 3:], 1e-3), 0)
    return save(Image.fromarray((np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8)), f"season_strip_{name}", 90)


def flame():
    """Sixteen moments of a candle flame, the last leading back to the first: blue at the wick, gold, then thin orange."""
    n, w, h, s = 16, 48, 96, 4
    y, x = np.mgrid[0:h * s, 0:w * s].astype(np.float32)
    up = 1 - (y / s + 0.5) / h
    frames = []
    for i in range(n):
        a = 2 * np.pi * i / n
        tall = 0.66 + 0.045 * np.sin(a) + 0.030 * np.sin(2 * a + 1)
        v = (up - 0.09) / tall
        lean = (0.055 * np.sin(a + 0.6) + 0.030 * np.sin(2 * a + 2) + 0.022 * np.sin(3 * a)) * np.clip(v, 0, 2) ** 1.7 + 0.020 * np.sin(v * 7 - 2 * a) * np.clip(v, 0, 1)
        u = ((x / s + 0.5) / w - 0.5) * 1.0 - lean * 1.6
        q = np.clip(v, 1e-4, 1)
        wide = 0.205 * np.sin(np.pi * q ** 0.60) ** 0.95 * (1 - 0.30 * q) + 1e-4
        d = np.abs(u) / wide
        inside = np.clip(v / 0.05, 0, 1) * np.clip((1 - v) / 0.10, 0, 1)
        body = np.clip((1.06 - d) / 0.34, 0, 1) ** 1.2 * inside
        core = np.clip(1 - d, 0, 1)
        gold = np.stack([np.ones_like(v), np.clip(0.96 - 0.62 * np.clip(v - 0.35, 0, 1) ** 1.3 - 0.35 * np.clip(d - 0.45, 0, 1), 0, 1), np.clip(0.74 * core * np.exp(-((v - 0.36) / 0.30) ** 2) + 0.16, 0, 1)], -1)
        low = np.clip(1 - v / 0.20, 0, 1)[..., None]
        color = gold * (1 - low) + np.array([0.24, 0.46, 1.0]) * low
        alpha = body * np.clip(0.30 + 2.6 * np.clip(v, 0, 1), 0, 1) * (0.72 + 0.28 * np.clip(1.4 - v, 0, 1))
        im = np.dstack([color * alpha[..., None], alpha])
        im = cv2.resize(cv2.GaussianBlur(im, (0, 0), 1.6 * s / 2), (w, h), interpolation=cv2.INTER_AREA)
        im[..., :3] = np.where(im[..., 3:] > 1e-3, im[..., :3] / np.maximum(im[..., 3:], 1e-3), 0)
        frames.append(im)
    return save(Image.fromarray((np.clip(np.hstack(frames), 0, 1) * 255 + 0.5).astype(np.uint8)), "season_flame", 92)


def save(im, name, quality):
    path = OUT / f"{name}.webp"
    im.save(path, quality=quality, alpha_quality=100, method=6)
    print(f"{name}: {path.stat().st_size // 1024} KB")
    return path.stat().st_size


def lights(im, box, most, floor):
    """The small bright spots inside a box (on the 960 by 540 screen), strongest first and well apart: x, y, colour."""
    a = np.asarray(im).astype(np.float32)
    lum = a.max(axis=2)
    score = np.where(lum > floor, lum - cv2.GaussianBlur(lum, (0, 0), 14), 0)
    keep = np.zeros_like(score)
    keep[box[1] * 2:box[3] * 2, box[0] * 2:box[2] * 2] = 1
    score *= keep
    found = []
    for i in np.argsort(score.ravel())[::-1][:60000]:
        y, x = divmod(int(i), W)
        if score[y, x] < 30 or len(found) >= most:
            break
        if all((x - p[0]) ** 2 + (y - p[1]) ** 2 > 24 ** 2 for p in found):
            c = a[max(0, y - 5):y + 6, max(0, x - 5):x + 6].reshape(-1, 3).mean(axis=0)
            c = c / max(1, c.max()) * 255
            found.append((x, y, int(c[0]) << 16 | int(c[1]) << 8 | int(c[2])))
    return [(x // 2, y // 2, c) for x, y, c in found]


def main():
    total = flame() + sum(strip(k, v) for k, v in STRIPS.items())
    rows = []
    for spec in json.loads((HERE / "pictures.json").read_text(encoding="utf-8")):
        for mode, letter in (("night", "N"), ("day", "J")):
            of = {**spec, **spec.get(mode, {})}
            im = Image.open(STUDIO / f'bands/{spec["scene"]}_{letter}.png').convert("RGB")
            name = f'season_{spec["scene"].replace("-", "_")}_{mode}'
            total += save(im, name, of.get("quality", 86))
            fire = STUDIO / f'bands/{spec["scene"]}_{letter}.flames.json'
            at = [n for p in lights(im, *of["lights"]) for n in p] if of.get("lights") else []
            drawn = lambda k: f"R.drawable.season_strip_{of[k]}" if of.get(k) else "0"
            rows.append((spec["scene"], mode == "day", name, of["moves"], drawn("strip"), drawn("wings"), at, [n for g in of.get("glow", []) for n in g],
                         [round(v * 10) for f in json.loads(fire.read_text()) for v in f] if fire.exists() else []))
    ints = lambda v, hexed=0: "new int[] {" + ", ".join(f"0x{n:06X}" if hexed and i % hexed == hexed - 1 else str(n) for i, n in enumerate(v)) + "}"
    pad = ",\n                    "
    body = ",\n".join(f'            new SeasonPictures("{s}", {str(d).lower()}, R.drawable.{n}, "{m}", {st}, {w}{pad}{ints(a, 3)}{pad}{ints(g, 4)}{pad}{ints(f)})'
                      for s, d, n, m, st, w, a, g, f in rows)
    JAVA.write_text(f'''package com.gathin.tvhome;

/**
 * The pictures behind Home for each scene (Season), what moves over each (SeasonView), and where its lights are. Written by
 * launcher/seasons/make_pictures.py; how they are made and from what is in launcher/seasons/CREDITS.md.
 */
final class SeasonPictures {{
    final String scene, moves;
    /** For Home in light, by day; else for the dark one. */
    final boolean day;
    /** The picture; what falls over it and what flies over it, turned once round in 3D, or 0 (SeasonView.FRAMES). */
    final int picture, strip, wings;
    /** Bulbs that twinkle and gold that catches the light: x, y on a 960 by 540 screen, colour. */
    final int[] lights;
    /** A flame's glow: x, y, radius, colour. */
    final int[] glow;
    /** The candles, in tenths of a dp: foot x, foot y, height of the flame. */
    final int[] flames;

    private SeasonPictures(String scene, boolean day, int picture, String moves, int strip, int wings, int[] lights, int[] glow, int[] flames) {{
        this.scene = scene;
        this.day = day;
        this.picture = picture;
        this.moves = moves;
        this.strip = strip;
        this.wings = wings;
        this.lights = lights;
        this.glow = glow;
        this.flames = flames;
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
