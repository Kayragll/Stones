"""Tileable pixel-art stone textures for Stone Plague. Usage: python3 gen.py OUTDIR"""
import sys, os
import numpy as np
from PIL import Image

N = 64
OUT = sys.argv[1]


def value_noise(period, rng):
    """Tileable smooth noise in [0,1] with `period` cells across the tile."""
    g = rng.random((period, period))
    ys, xs = np.mgrid[0:N, 0:N] / N * period
    x0 = np.floor(xs).astype(int); y0 = np.floor(ys).astype(int)
    tx = xs - x0; ty = ys - y0
    sx = tx * tx * (3 - 2 * tx); sy = ty * ty * (3 - 2 * ty)
    x1 = (x0 + 1) % period; y1 = (y0 + 1) % period
    x0 %= period; y0 %= period
    a = g[y0, x0] * (1 - sx) + g[y0, x1] * sx
    b = g[y1, x0] * (1 - sx) + g[y1, x1] * sx
    return a * (1 - sy) + b * sy


def fbm(rng, periods=(4, 8, 16), weights=(0.55, 0.3, 0.15)):
    return sum(w * value_noise(p, rng) for p, w in zip(periods, weights))


def worley(count, rng, stretch=1.0):
    """Tileable cellular noise: returns (cell_id, f1, f2)."""
    pts = rng.random((count, 2)) * N
    ys, xs = np.mgrid[0:N, 0:N].astype(float)
    d = np.empty((count, N, N))
    for i, (px, py) in enumerate(pts):
        dx = np.abs(xs - px); dx = np.minimum(dx, N - dx)
        dy = np.abs(ys - py); dy = np.minimum(dy, N - dy) * stretch
        d[i] = np.sqrt(dx * dx + dy * dy)
    order = np.argsort(d, axis=0)
    ids = order[0]
    f = np.take_along_axis(d, order[:2], axis=0)
    return ids, f[0], f[1]


def shift(a, dx, dy):
    return np.roll(np.roll(a, dy, axis=0), dx, axis=1)


def bevel(h):
    """Light from top-left: positive where surface faces the light."""
    return (shift(h, 1, 1) - shift(h, -1, -1))


def quantize(v, palette):
    v = np.clip(v, 0, 0.9999)
    idx = (v * len(palette)).astype(int)
    pal = np.array(palette, dtype=np.uint8)
    return pal[idx]


def save(name, rgb):
    img = Image.fromarray(rgb, "RGB").convert("RGBA")
    img.save(os.path.join(OUT, name + ".png"))
    # preview: 2x2 tile scaled x6 to check seams
    tiled = Image.new("RGBA", (N * 2, N * 2))
    for i in range(2):
        for j in range(2):
            tiled.paste(img, (i * N, j * N))
    tiled.resize((N * 2 * 4, N * 2 * 4), Image.NEAREST).save(os.path.join(OUT, name + "_preview.png"))


def hexes(*h):
    return [tuple(int(x[i:i + 2], 16) for i in (0, 2, 4)) for x in h]


# ---------------------------------------------------------------- classic
def classic(seed=11):
    rng = np.random.default_rng(seed)
    ids, f1, f2 = worley(34, rng)
    tone = rng.choice([-0.12, -0.05, 0.0, 0.0, 0.06, 0.12], size=34)
    h = 0.5 + tone[ids] + (fbm(rng) - 0.5) * 0.35
    # rounded stones: slightly higher in the middle of each cell
    h += np.clip(f2 - f1, 0, 6) * 0.018
    seam = (f2 - f1) < 0.9
    keep = rng.random(34) < 0.55            # only some cell borders are visible cracks
    seam &= keep[ids]
    h[seam] -= 0.22
    v = h + bevel(h) * 1.1
    v += (rng.random((N, N)) - 0.5) * 0.06   # tiny dither
    pal = hexes("4a4a4c", "58585a", "666668", "737375", "7f7f81", "8c8c8e", "9a9a9c", "a9a9ab")
    return quantize((v - 0.18) / 0.75, pal)


# ---------------------------------------------------------------- weathered statue
def statue(seed=5):
    rng = np.random.default_rng(seed)
    base = 0.55 + (fbm(rng, (2, 4, 8), (0.5, 0.35, 0.15)) - 0.5) * 0.5   # soft grime
    grain = (fbm(rng, (16, 32), (0.6, 0.4)) - 0.5) * 0.18
    h = base + grain
    crack = np.zeros((N, N), bool)
    for _ in range(6):                       # long, thin, gently curving cracks
        x, y = rng.random(2) * N
        ang = rng.random() * np.pi * 2
        for _ in range(rng.integers(12, 26)):
            crack[int(y) % N, int(x) % N] = True
            ang += (rng.random() - 0.5) * 0.9
            x += np.cos(ang); y += np.sin(ang)
            if rng.random() < 0.06:          # small branch
                bx, by, ba = x, y, ang + rng.choice([-1, 1]) * 0.9
                for _ in range(rng.integers(3, 7)):
                    crack[int(by) % N, int(bx) % N] = True
                    bx += np.cos(ba); by += np.sin(ba)
    h[crack] -= 0.32
    lit = shift(crack, 1, 1) & ~crack       # light edge below-right of each crack
    h[lit] += 0.08
    pores = rng.random((N, N)) < 0.012
    h[pores] -= 0.16
    v = h + bevel(base + grain) * 0.6
    pal = hexes("5c5952", "6b6860", "7a776e", "89867c", "98958a", "a6a398", "b4b1a6", "c2bfb4")
    return quantize((v - 0.2) / 0.75, pal)


# ---------------------------------------------------------------- mossy
def mossy(seed=11):
    rgb = classic(seed).copy()
    rng = np.random.default_rng(seed + 100)
    m = fbm(rng, (4, 8, 16), (0.45, 0.35, 0.2)) + (rng.random((N, N)) - 0.5) * 0.16
    moss_pal = np.array(hexes("3d4f22", "4d6229", "5e7631", "70893a"), dtype=np.uint8)
    mask = m > 0.64
    shade = np.clip(((m - 0.64) / 0.2 + (rng.random((N, N)) - 0.5) * 0.6) * 4, 0, 3.999).astype(int)
    rgb[mask] = moss_pal[shade[mask]]
    return rgb


os.makedirs(OUT, exist_ok=True)
save("classic", classic())
save("statue", statue())
save("mossy", mossy())
print("done")
