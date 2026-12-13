"""Prozedural erzeugte, freie Texturen fuer die Musik-Modelle (eigene Werke, keine Spieltexturen)."""
import numpy as np
from PIL import Image

N = 512
rng = np.random.default_rng(7)


def smooth_noise(n, scale, seed):
    r = np.random.default_rng(seed)
    g = r.random((n // scale + 2, n // scale + 2))
    img = Image.fromarray((g * 255).astype(np.uint8)).resize((n + scale * 2, n + scale * 2), Image.BICUBIC)
    a = np.asarray(img, dtype=np.float32)[scale:scale + n, scale:scale + n] / 255.0
    return a


def tileable_noise(n, period, seed):
    """Kachelbares Rauschen ueber Summe von Sinuswellen mit ganzzahligen Frequenzen."""
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:n, 0:n] / n * 2 * np.pi
    out = np.zeros((n, n), np.float32)
    for _ in range(period):
        fx, fy = r.integers(1, 9, 2)
        ph = r.random() * 6.28
        out += np.sin(fx * x + fy * y + ph) / (fx + fy)
    out -= out.min()
    return out / out.max()


def to_img(rgb):
    return Image.fromarray(np.clip(rgb * 255, 0, 255).astype(np.uint8))


def col(c, a):
    return np.stack([a * c[0], a * c[1], a * c[2]], -1)


def wood(base, dark, seed, rings=22):
    y, x = np.mgrid[0:N, 0:N] / N
    warp = tileable_noise(N, 6, seed) * 0.9
    fine = np.random.default_rng(seed).random((N, 1)) * 0.25
    g = 0.5 + 0.5 * np.sin((y + warp * 0.035 + np.sin(x * 2 * np.pi) * 0.01) * rings * 2 * np.pi)
    g = g ** 4 * 0.55 + fine.repeat(N, 1) * np.ones((1, N)) * 0.8
    streak = np.random.default_rng(seed + 1).random((N, N)).astype(np.float32)
    streak = np.asarray(Image.fromarray((streak * 255).astype(np.uint8)).resize((N, N)).filter(
        __import__("PIL.ImageFilter", fromlist=["x"]).BoxBlur(0)), np.float32) / 255
    t = np.clip(g + (streak - 0.5) * 0.08, 0, 1)[..., None]
    return to_img(np.array(base) * (1 - t) + np.array(dark) * t)


def brushed(base, seed):
    r = np.random.default_rng(seed)
    line = r.random((N, 1)).astype(np.float32)
    line = np.asarray(Image.fromarray((line * 255).astype(np.uint8)).resize((1, N), Image.BILINEAR), np.float32) / 255
    a = np.repeat(line, N, 1) * 0.5 + r.random((N, N)) * 0.08
    v = base + (a - 0.3) * 0.12
    return to_img(np.stack([v, v, v * 1.02], -1))


def plastic(base, seed, rough=0.04):
    r = np.random.default_rng(seed)
    a = r.random((N, N)) * rough + tileable_noise(N, 4, seed) * rough
    return to_img(np.array(base)[None, None, :] + a[..., None] - rough)


def tolex(seed):
    r = np.random.default_rng(seed)
    a = tileable_noise(N, 12, seed) * 0.5 + r.random((N, N)) * 0.5
    a = np.asarray(Image.fromarray((a / a.max() * 255).astype(np.uint8)).resize((N, N)), np.float32) / 255
    v = 0.06 + a * 0.06
    return to_img(np.stack([v, v, v], -1))


def perforated(base, hole, pitch=16, rad=5.2):
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    row = (y // pitch).astype(int)
    xo = x + (row % 2) * pitch / 2
    dx = (xo % pitch) - pitch / 2
    dy = (y % pitch) - pitch / 2
    d = np.sqrt(dx * dx + dy * dy)
    m = np.clip(rad + 0.7 - d, 0, 1)[..., None]
    return to_img(np.array(base) * (1 - m) + np.array(hole) * m)


def fabric(c1, c2, seed, stripes=0):
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    w = (np.sin(x * np.pi / 2) * np.sin(y * np.pi / 2)) * 0.5 + 0.5
    r = np.random.default_rng(seed)
    t = w * 0.35 + r.random((N, N)) * 0.25
    if stripes:
        t += (np.sin(x / N * 2 * np.pi * stripes) > 0.85) * 0.25
    t = np.clip(t, 0, 1)[..., None]
    return to_img(np.array(c1) * (1 - t) + np.array(c2) * t)


def stoff_ruhig(c1, c2, seed):
    """Stoff ohne feine Struktur: nur weiche, grossflaechige Helligkeitsunterschiede (flimmert nicht)."""
    from PIL import ImageFilter
    r = np.random.default_rng(seed)
    n = Image.fromarray((r.random((N // 8, N // 8)) * 255).astype(np.uint8)).resize((N, N), Image.BICUBIC)
    n = np.asarray(n.filter(ImageFilter.GaussianBlur(N / 40)), np.float32) / 255
    t = np.clip(0.30 + (n - 0.5) * 0.6, 0, 1)[..., None]
    return to_img(np.array(c1) * (1 - t) + np.array(c2) * t)


def cone(cone_c, surround_c, cap_c, rings=6):
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    rr = np.sqrt((x - N / 2) ** 2 + (y - N / 2) ** 2) / (N / 2)
    img = np.zeros((N, N, 3), np.float32) + np.array(surround_c) * 0.6
    # Sicke
    sur = (rr > 0.80) & (rr <= 1.0)
    sh = 0.7 + 0.5 * np.cos((rr - 0.9) / 0.1 * np.pi / 2)
    img[sur] = (np.array(surround_c)[None, :] * sh[sur][:, None])
    # Membran mit Rillen und Lichtverlauf
    co = (rr > 0.28) & (rr <= 0.80)
    shade = 0.75 + 0.35 * (rr - 0.28) / 0.52 + 0.05 * np.sin(rr * rings * 2 * np.pi)
    img[co] = np.array(cone_c)[None, :] * shade[co][:, None]
    # Staubschutzkappe
    cp = rr <= 0.28
    hl = 1.25 - rr / 0.28 * 0.5 + 0.25 * np.clip(((x - N * 0.45) ** 2 + (y - N * 0.45) ** 2) < (N * 0.05) ** 2, 0, 1)
    img[cp] = np.array(cap_c)[None, :] * hl[cp][:, None]
    edge = (rr > 0.795) & (rr < 0.81) | (rr > 0.275) & (rr < 0.29)
    img[edge] *= 0.4
    return to_img(img)


def cone_plain(c, ribs=10):
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    rr = np.sqrt((x - N / 2) ** 2 + (y - N / 2) ** 2) / (N / 2)
    r = np.random.default_rng(12).random((N, N)) * 0.06
    v = 0.85 + 0.1 * np.sin(rr * ribs * 2 * np.pi) + r
    return to_img(np.array(c)[None, None, :] * v[..., None])


def dome(c):
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    rr = np.sqrt((x - N / 2) ** 2 + (y - N / 2) ** 2) / (N / 2)
    img = np.zeros((N, N, 3), np.float32) + 0.08
    d = rr <= 0.62
    hl = 0.6 + 0.6 * np.exp(-(((x - N * 0.43) ** 2 + (y - N * 0.42) ** 2) / (N * 0.08) ** 2))
    img[d] = np.array(c)[None, :] * hl[d][:, None]
    ring = (rr > 0.62) & (rr < 0.95)
    img[ring] = 0.18
    return to_img(img)


def lcd(bars=True):
    img = np.zeros((128, 512, 3), np.float32)
    img[:] = (0.02, 0.06, 0.12)
    # Spektrum-Balken
    r = np.random.default_rng(3)
    for i in range(24 if bars else 0):
        h = int(20 + r.random() * 80)
        x0 = 150 + i * 14
        img[118 - h:118, x0:x0 + 10] = (0.25, 0.75, 1.0)
    # Sieben-Segment-artige Ziffernbloecke (ohne Schrift)
    for k in range(4):
        x0 = 18 + k * 30
        img[30:34, x0:x0 + 20] = (0.4, 0.85, 1.0)
        img[60:64, x0:x0 + 20] = (0.4, 0.85, 1.0)
        img[90:94, x0:x0 + 20] = (0.4, 0.85, 1.0)
        img[30:94, x0:x0 + 4] = (0.4, 0.85, 1.0)
        img[30:94, x0 + 16:x0 + 20] = (0.4, 0.85, 1.0)
    return to_img(img)


def dial(bg, tick, needle, w=512, h=256, arc=False):
    img = np.zeros((h, w, 3), np.float32) + np.array(bg)
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    # weicher Leucht-Verlauf zur Mitte
    img *= (1.05 - 0.25 * (((x - w / 2) / (w / 2)) ** 2 + ((y - h / 2) / (h / 2)) ** 2))[..., None]
    if not arc:
        for i in range(41):
            x0 = int(30 + i * (w - 60) / 40)
            L = 34 if i % 5 == 0 else 18
            img[h // 2 - L // 2:h // 2 + L // 2, x0:x0 + 3] = tick
        for k, yy in enumerate((int(h * 0.2), int(h * 0.8))):
            img[yy:yy + 3, 30:w - 30] = tick
        nx = int(w * 0.62)
        img[12:h - 12, nx:nx + 5] = needle
    else:
        cx, cy = w / 2, h * 1.15
        ang = np.arctan2(x - cx, cy - y)
        rad = np.sqrt((x - cx) ** 2 + (y - cy) ** 2)
        band = (rad > h * 0.85) & (rad < h * 0.9) & (np.abs(ang) < 0.75)
        img[band] = tick
        for i in range(11):
            a = -0.75 + i * 0.15
            m = (np.abs(ang - a) < 0.012) & (rad > h * 0.75) & (rad < h * 0.9)
            img[m] = tick if i < 8 else (0.8, 0.1, 0.05)
        if needle is not None:                 # ohne Zeiger: der Zeiger ist dann ein bewegliches Modellteil
            m = (np.abs(ang - 0.2) < 0.015) & (rad < h * 0.95) & (rad > h * 0.2)
            img[m] = needle
    return to_img(img)


def record():
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    rr = np.sqrt((x - N / 2) ** 2 + (y - N / 2) ** 2) / (N / 2)
    img = np.zeros((N, N, 3), np.float32)
    base = 0.05 + 0.03 * (np.sin(rr * 220) > 0.3)
    img[:] = base[..., None]
    # Lichtreflex
    ang = np.arctan2(y - N / 2, x - N / 2)
    img += (np.exp(-((ang - 0.8) ** 2) / 0.02) * 0.12 * (rr < 0.97))[..., None]
    lab = rr < 0.33
    img[lab] = (0.75, 0.18, 0.12)
    img[rr < 0.03] = 0.85
    img[rr > 0.98] = (0.55, 0.55, 0.56)  # Plattenteller-Rand
    return to_img(img)


def smoked():
    a = np.zeros((N, N, 3), np.float32) + (0.05, 0.05, 0.06)
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    a += (np.clip(1 - np.abs((x + y) / N - 0.7) * 6, 0, 1) * 0.12)[..., None]
    return to_img(a)


def led(c):
    a = np.zeros((64, 64, 3), np.float32)
    y, x = np.mgrid[0:64, 0:64].astype(np.float32)
    rr = np.sqrt((x - 32) ** 2 + (y - 32) ** 2) / 32
    a[:] = np.array(c)[None, None, :] * np.clip(1.3 - rr, 0.3, 1)[..., None]
    return to_img(a)


def skala_breit():
    """Glasskala des alten Radios, bewusst schlicht: zwei kraeftige Skalen ohne Beschriftung, keine feinen
    Linien und kein duenner Rahmen (feine Linien/Schrift flimmerten und waren kaum lesbar)."""
    from PIL import ImageDraw
    w, h = 1024, 192
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    img = np.zeros((h, w, 3), np.float32) + np.array((0.97, 0.88, 0.62))
    img *= (1.06 - 0.22 * (((x - w / 2) / (w / 2)) ** 2 * 0.6 + ((y - h / 2) / (h / 2)) ** 2))[..., None]
    im = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))
    d = ImageDraw.Draw(im)
    ink = (92, 52, 22)
    for yy in (62, 130):
        d.line([(60, yy), (w - 60, yy)], fill=ink, width=8)
        for i in range(13):
            xx = 60 + i * (w - 120) / 12
            L = 24 if i % 3 == 0 else 14
            d.line([(xx, yy - L), (xx, yy + L)], fill=ink, width=8 if i % 3 == 0 else 6)
    d.line([(640, 18), (640, h - 18)], fill=(200, 30, 20), width=10)
    return im


def messing():
    r = np.random.default_rng(13)
    line = r.random((N, 1)).astype(np.float32)
    line = np.asarray(Image.fromarray((line * 255).astype(np.uint8)).resize((1, N), Image.BILINEAR), np.float32) / 255
    a = np.repeat(line, N, 1) * 0.35 + r.random((N, N)) * 0.05
    base = np.array((0.80, 0.62, 0.30))
    return to_img(base[None, None, :] * (0.85 + a[..., None] * 0.4))


def stoff_fein():
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    weave = (np.sin(x * np.pi / 1.5) * np.sin(y * np.pi / 1.5)) * 0.5 + 0.5
    ribs = 0.5 + 0.5 * np.sin(x / N * 2 * np.pi * 24)
    r = np.random.default_rng(14).random((N, N))
    t = np.clip(weave * 0.22 + ribs * 0.18 + r * 0.12, 0, 1)[..., None]
    c1, c2 = np.array((0.86, 0.74, 0.50)), np.array((0.58, 0.45, 0.25))
    return to_img(c1 * (1 - t) + c2 * t)


def lack_gruen():
    r = np.random.default_rng(21)
    a = tileable_noise(N, 10, 21) * 0.6 + r.random((N, N)) * 0.4
    a = np.asarray(Image.fromarray((a / a.max() * 255).astype(np.uint8)).resize((N, N)), np.float32) / 255
    base = np.array((0.30, 0.36, 0.33))
    return to_img(base[None, None, :] * (0.85 + a[..., None] * 0.3))


def display_modern_idle():
    w, h = 1024, 526
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    img = np.zeros((h, w, 3), np.float32)
    img[:] = (0.03, 0.05, 0.09)
    img += (np.exp(-(((x - w * 0.3) / (w * 0.5)) ** 2 + ((y - h * 0.2) / (h * 0.7)) ** 2)) * 0.12)[..., None] * np.array((0.3, 0.5, 1.0))
    return to_img(img)


def lcd_leer():
    w, h = 512, 64
    img = np.zeros((h, w, 3), np.float32) + (0.10, 0.06, 0.01)
    y, x = np.mgrid[0:h, 0:w]
    dots = ((x % 4) < 3) & ((y % 4) < 3)
    img[dots] = (0.16, 0.10, 0.02)
    return to_img(img)


def karte_leer():
    w, h = 512, 72
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    img = np.zeros((h, w, 3), np.float32) + (0.96, 0.92, 0.80)
    img[(y < 4) | (y > h - 5)] = (0.75, 0.15, 0.12)
    return to_img(img)


def tnoise(n, cx, cy, seed):
    """Kachelbares Wert-Rauschen: periodisches Gitter cx*cy, bikubisch hochskaliert."""
    g = np.random.default_rng(seed).random((cy, cx)).astype(np.float32)
    big = np.tile(g, (3, 3))
    im = Image.fromarray((big * 255).astype(np.uint8)).resize((3 * n, 3 * n), Image.BICUBIC)
    return np.asarray(im, np.float32)[n:2 * n, n:2 * n] / 255


def fbm(n, c, seed, oct=4, sx=1, sy=1):
    out = np.zeros((n, n), np.float32); amp = 1.0; tot = 0
    for o in range(oct):
        out += tnoise(n, max(1, int(c * sx * 2 ** o)), max(1, int(c * sy * 2 ** o)), seed + o) * amp
        tot += amp; amp *= 0.5
    return out / tot


def holz_schwarz():
    """Mattschwarz gebeizte Esche: Jahresringe mit Fladern, offene Poren, feine Faser. Faser senkrecht."""
    n = 1024
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    warp = fbm(n, 3, 31, 3) - 0.5
    flame = np.sin(2 * np.pi * y + 1.3) * 0.35 + np.sin(4 * np.pi * y + 0.4) * 0.12
    d = x * 13 + warp * 2.6 + flame * (0.6 + warp)
    fr = d - np.floor(d)
    late = np.exp(-((fr - 0.80) / 0.07) ** 2) + 0.5 * np.exp(-((fr - 0.80) / 0.20) ** 2)
    fibre = fbm(n, 4, 35, 4, sx=24, sy=1)            # feine senkrechte Fasern
    pores = (tnoise(n, 340, 24, 36) > 0.80).astype(np.float32) * np.clip(1 - late, 0, 1)
    v = 0.062 + late * 0.045 + (fibre - 0.5) * 0.028 + pores * 0.028
    rgb = np.stack([v * 1.03, v * 0.98, v * 0.93], -1)
    return to_img(rgb)


def blech_rost(seed=41, paint=(0.42, 0.47, 0.42)):
    """Alter lackierter Blechtrichter: abblaetternder gruengrauer Lack, Rostflecken, Laufspuren nach unten."""
    n = N
    big = fbm(n, 4, seed, 4)
    det = fbm(n, 16, seed + 9, 3)
    fine = np.random.default_rng(seed).random((n, n)).astype(np.float32)
    rust_mask = np.clip((big * 0.75 + det * 0.25 - 0.56) * 9, 0, 1)
    streak = np.clip((fbm(n, 2, seed + 20, 3, sx=12, sy=1) - 0.55) * 4, 0, 1) * (0.4 + big)
    pnt = np.array(paint) * (0.80 + 0.35 * det[..., None] + (fine[..., None] - 0.5) * 0.05)
    rust1 = np.array((0.36, 0.17, 0.07)); rust2 = np.array((0.64, 0.32, 0.11))
    k = np.clip(det * 1.4 - 0.2 + (fine - 0.5) * 0.3, 0, 1)[..., None]
    rust = rust1 * (1 - k) + rust2 * k
    edge = np.clip(1 - np.abs(rust_mask - 0.5) * 2.2, 0, 1)[..., None]
    out = pnt * (1 - rust_mask[..., None]) + rust * rust_mask[..., None]
    out = out * (1 - edge * 0.3) + np.array((0.66, 0.66, 0.60)) * edge * 0.3
    out = out * (1 - streak[..., None] * 0.32) + rust1 * streak[..., None] * 0.32
    return to_img(out)


def rost_eisen(seed=45):
    n = N
    a = fbm(n, 8, seed, 4); r = np.random.default_rng(seed).random((n, n)).astype(np.float32)
    c1, c2 = np.array((0.26, 0.13, 0.06)), np.array((0.52, 0.26, 0.10))
    t = np.clip(a * 1.3 - 0.15 + (r - 0.5) * 0.25, 0, 1)[..., None]
    return to_img(c1 * (1 - t) + c2 * t)


def tv_leer():
    w, h = 1024, 576
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    img = np.zeros((h, w, 3), np.float32) + (0.02, 0.025, 0.035)
    img += (np.exp(-(((x - w * 0.25) / (w * 0.6)) ** 2 + ((y - h * 0.1) / (h * 0.8)) ** 2)) * 0.05)[..., None]
    return to_img(img)


def spieluhr_lack(base=(0.62, 0.84, 0.80)):
    """Verspielte Spieluhr: Pastell-Lack mit goldenem Rankenmuster und Bluemchen (eine Kachel je Seitenflaeche)."""
    from PIL import ImageDraw
    n = 512
    img = Image.new("RGB", (n, n), tuple(int(c * 255) for c in base))
    d = ImageDraw.Draw(img)
    gold, gold2 = (214, 172, 82), (246, 214, 130)
    rose, white = (238, 150, 170), (252, 246, 240)
    m = 26
    d.rounded_rectangle([m, m, n - m, n - m], 28, outline=gold, width=7)
    d.rounded_rectangle([m + 14, m + 14, n - m - 14, n - m - 14], 20, outline=gold2, width=2)
    import math
    cx, cy = n / 2, n / 2
    for k in range(2):                         # Ranken links/rechts
        sgn = -1 if k == 0 else 1
        pts = [(cx + sgn * (40 + 150 * u), cy + 60 * math.sin(u * math.pi * 2.2)) for u in [i / 60 for i in range(61)]]
        d.line(pts, fill=gold, width=5)
        for i in range(8, 60, 10):
            x, y = pts[i]
            dy = 22 if (i // 10) % 2 == 0 else -22
            d.ellipse([x - 9, y + dy - 6, x + 9, y + dy + 6], fill=gold2)
    for (x, y, r) in ((cx, cy, 30), (cx - 205, cy - 160, 16), (cx + 205, cy - 160, 16), (cx - 205, cy + 160, 16), (cx + 205, cy + 160, 16)):
        for a in range(5):                     # Bluemchen
            ang = a * 2 * math.pi / 5
            px, py = x + math.cos(ang) * r * 0.75, y + math.sin(ang) * r * 0.75
            d.ellipse([px - r * 0.55, py - r * 0.55, px + r * 0.55, py + r * 0.55], fill=rose)
        d.ellipse([x - r * 0.4, y - r * 0.4, x + r * 0.4, y + r * 0.4], fill=gold2)
    arr = np.asarray(img, np.float32) / 255
    arr *= (0.94 + 0.08 * fbm(n, 6, 77, 3))[..., None]
    return to_img(np.clip(arr, 0, 1))


def samt_rot():
    n = N
    a = fbm(n, 24, 81, 3); r = np.random.default_rng(81).random((n, n)).astype(np.float32)
    v = (0.55 + 0.25 * a + 0.08 * r)[..., None]
    return to_img(np.array((0.62, 0.08, 0.16)) * v)


def tuell(c=(1.0, 0.80, 0.88)):
    n = 256
    m = 0.88 + 0.12 * fbm(n, 16, 83, 2)
    return to_img(np.stack([c[0] * m, c[1] * m, c[2] * m], -1))


def gold_glanz():
    n = 128
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    v = 0.78 + 0.18 * np.sin(y * 6.28) + 0.04 * fbm(n, 8, 85, 2)
    return to_img(np.stack([v * 0.95, v * 0.76, v * 0.36], -1))


def haut():
    n = 64
    return to_img(np.ones((n, n, 3), np.float32) * np.array((0.96, 0.80, 0.70)))


def spiegel():
    n = 256
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    v = 0.55 + 0.35 * np.clip(1 - np.abs(x - y - 0.1) * 3, 0, 1) + 0.1 * y
    return to_img(np.stack([v * 0.92, v * 0.95, v], -1))


def make_all(outdir):
    import os
    os.makedirs(outdir, exist_ok=True)
    _set_pal(True)
    holz_tex = {
        "kl_holz": mahagoni(),
        "w7_holz": holz_wood007(),
        "kl_holz_hell": mahagoni_hell(),
        "kl_ia_knie": intarsie(1.08, 0.46, "deckel", rahmen=False),
        "kl_schleier": schleier(0.34, 0.42),
    }
    _set_pal(False)
    PAL["kachel"] = 0.9           # Intarsien/Schleierwerk der Orgel: Grund = schwarzes Wood007 im Massstab des Korpus
    tex = {
        **holz_tex,
        "orgel_zinn_hell": zinn_hell(),
        "orgel_labium": labium(),
        "orgel_tastatur_barock": tastatur_barock(),
        "og_schleier": schleier(0.34, 0.42),
        "og_ia_seite": intarsie(0.19, 0.86, "deckel", rahmen=False, hoch=True),
        "og_ia_fries": intarsie(0.36, 0.13, "lang", rahmen=False),
        "og_ia_knie": intarsie(1.08, 0.46, "deckel", rahmen=False),
        "orgel_holz": holz_orgel(),
        "orgel_zinn": zinn(),
        "orgel_arkade": arkade(),
        "orgel_tastatur": tastatur(),
        "flamme": flamme(),
        "notenblatt": notenblatt(),
        "notenbuch": notenbuch(),
        "notenbuch_leder": notenbuch(False),
        "papierkante": papierkante(),
        "su_holz": holz_wood007_schwarz(),
        "su_tutu": tuell((0.70, 0.86, 0.93)),
        "su_mieder": satin((0.42, 0.68, 0.80), 153, 0.30, True),
        "su_strumpf": satin((0.97, 0.84, 0.80), 155, 0.15),
        "su_schuh": satin((0.96, 0.78, 0.76), 157, 0.40),
        "su_haar": satin((0.30, 0.18, 0.10), 159, 0.40),
        "su_walze": walze(),
        "su_lippe": satin((0.82, 0.42, 0.46), 161, 0.1),
        "su_haut_dunkel": satin((0.97, 0.85, 0.77), 163, 0.12),
        "holz_nuss": holz_fein((0.46, 0.27, 0.14), (0.27, 0.14, 0.07), 201),
        "holz_teak": holz_fein((0.64, 0.39, 0.20), (0.44, 0.24, 0.11), 203),
        "alu_gebuerstet": brushed(0.72, 3),
        "alu_dunkel": brushed(0.38, 4),
        "kunststoff_schwarz": plastic((0.07, 0.07, 0.08), 5),
        "kunststoff_weiss": plastic((0.86, 0.86, 0.84), 6, 0.03),
        "tolex_schwarz": tolex(7),
        "gitter_lochblech": perforated((0.26, 0.26, 0.28), (0.02, 0.02, 0.02)),
        "gitter_fein": perforated((0.22, 0.22, 0.24), (0.03, 0.03, 0.03), pitch=10, rad=3.3),
        "stoff_braun": fabric((0.42, 0.30, 0.19), (0.26, 0.17, 0.10), 8),
        "stoff_gold": fabric((0.74, 0.62, 0.38), (0.50, 0.38, 0.20), 9, stripes=14),
        "stoff_gold_ruhig": stoff_ruhig((0.80, 0.66, 0.36), (0.58, 0.44, 0.22), 9),
        "membran_schwarz": cone((0.13, 0.13, 0.14), (0.06, 0.06, 0.06), (0.20, 0.20, 0.22)),
        "membran_grau": cone((0.32, 0.32, 0.33), (0.08, 0.08, 0.08), (0.55, 0.55, 0.58)),
        "hochtoener": dome((0.80, 0.80, 0.82)),
        "membran_papier_schwarz": cone_plain((0.12, 0.12, 0.13)),
        "membran_papier_grau": cone_plain((0.36, 0.36, 0.38)),
        "membran_alu": cone_plain((0.62, 0.63, 0.66), 4),
        "display_blau": lcd(),
        "skala_radio": dial((0.95, 0.82, 0.52), (0.35, 0.22, 0.10), (0.75, 0.10, 0.05)),
        "skala_receiver": dial((0.30, 0.70, 0.95), (0.85, 0.95, 1.0), (1.0, 0.45, 0.15)),
        "vu_meter": dial((1.0, 0.78, 0.40), (0.15, 0.08, 0.02), (0.1, 0.05, 0.02), w=256, h=192, arc=True),
        "vu_leer": dial((1.0, 0.78, 0.40), (0.15, 0.08, 0.02), None, w=256, h=192, arc=True),
        "schallplatte": record(),
        "rauchglas": smoked(),
        "elfenbein": plastic((0.90, 0.85, 0.72), 10, 0.025),
        "chrom": brushed(0.85, 11),
        "led_gruen": led((0.3, 1.0, 0.45)),
        "led_blau": led((0.3, 0.6, 1.0)),
        "led_rot": led((1.0, 0.2, 0.15)),
        "led_gelb": led((1.0, 0.85, 0.2)),
        "licht_weiss": led((1.0, 1.0, 1.0)),
        "display_ziffern": lcd(False),
        "skala_breit": skala_breit(),
        "messing": messing(),
        "stoff_fein": stoff_fein(),
        "lack_gruen": lack_gruen(),
        "display_modern": display_modern_idle(),
        "lcd_leer": lcd_leer(),
        "karte_leer": karte_leer(),
        "holz_schwarz": holz_schwarz(),
        "spieluhr_lack": spieluhr_lack(),
        "samt_rot": samt_rot(),
        "tuell": tuell(),
        "trikot": tuell((0.92, 0.58, 0.70)),
        "gold_glanz": gold_glanz(),
        "gold_matt": gold_matt(),
        "metall_061": metall_061(),
        "metall_dunkel_glatt": Image.new("RGB", (8, 8), (62, 62, 66)),
        "kappe_blau": Image.new("RGB", (8, 8), (40, 110, 220)),
        "kappe_gelb": Image.new("RGB", (8, 8), (235, 185, 30)),
        "pa_typenschild": typenschild("RW-Soundpult V " + PLUGIN_VERSION),
        "loch_schwarz": Image.new("RGB", (8, 8), (4, 4, 5)),
        "haut": haut(),
        "spiegel": spiegel(),
        "blech_rost": blech_rost(),
        "rost_eisen": rost_eisen(),
        "tv_leer": tv_leer(),
        "glas": Image.new("RGB", (8, 8), (228, 238, 244)),
        "licht_voll": Image.new("RGB", (8, 8), (255, 255, 255)),
        "licht_warm": Image.new("RGB", (8, 8), (255, 214, 160)),
    }
    PAL["kachel"] = 0.25          # Spieluhr: Grund der Intarsien im Massstab des Korpus (su_holz, Kachel 0.25)
    tex.update({
        "su_ia_front": intarsie(0.196, 0.055, "lang"),
        "su_ia_seite": intarsie(0.126, 0.055, "lang"),
        "su_ia_lidfront": intarsie(0.196, 0.032, "lang"),
        "su_ia_lidseite": intarsie(0.126, 0.032, "lang"),
        "su_ia_deckel": intarsie(0.196, 0.126, "deckel"),
    })
    for k, im in tex.items():
        im.save(os.path.join(outdir, k + ".png"))
    return tex


# ---------------------------------------------------------------- Spieluhr (edel: dunkles Holz + Gold)
SU_PPM = 2600          # Pixel je Meter fuer Intarsien-Felder


def holz_dunkel():
    """Sehr dunkles, fein gemasertes Edelholz (Palisander/Ebenholz-Art), Faser waagerecht, lackiert. Kachel 0.12 m."""
    n = 1024
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    warp = fbm(n, 3, 141, 3) - 0.5
    d = y * 46 + warp * 1.6 + np.sin(2 * np.pi * x + 0.6) * 0.25 * (0.5 + warp)
    fr = d - np.floor(d)
    late = np.exp(-((fr - 0.75) / 0.06) ** 2)
    fibre = fbm(n, 2, 143, 4, sx=1, sy=90)
    fl = fbm(n, 6, 147, 3)
    pores = (tnoise(n, 30, 420, 149) > 0.82).astype(np.float32)
    v = 0.075 + late * 0.05 + (fibre - 0.5) * 0.045 + (fl - 0.5) * 0.03 - pores * 0.02
    rgb = np.stack([v * 1.25, v * 0.78, v * 0.55], -1)
    return to_img(np.clip(rgb, 0, 1))


PAL = {"sh": (18, 9, 4), "base": (176, 128, 46), "hi": (250, 214, 120), "holz": None, "kachel": 0.12}
_W7S = []


def _set_pal(holz=False):
    if holz:      # Klavier-Stil: Zierlinien in hellerem, geschnitztem Mahagoni statt Gold
        PAL.update(sh=(48, 18, 9), base=(132, 66, 36), hi=(176, 98, 58), holz="mahagoni", kachel=1.6)
    else:
        PAL.update(sh=(18, 9, 4), base=(176, 128, 46), hi=(250, 214, 120), holz=None)


def _grundholz():
    if PAL["holz"]:
        return mahagoni()
    if not _W7S:
        _W7S.append(holz_wood007_schwarz())
    return _W7S[0]


def _gold_line(d, pts, w, s):
    """Gold-Linie mit Schatten und Glanzkante (wirkt wie eingelegtes, leicht erhabenes Gold)."""
    sh = [(x + w * 0.35, y + w * 0.45) for x, y in pts]
    d.line(sh, fill=PAL["sh"], width=int(w * 1.5), joint="curve")
    d.line(pts, fill=PAL["base"], width=int(w), joint="curve")
    hl = [(x - w * 0.18, y - w * 0.2) for x, y in pts]
    d.line(hl, fill=PAL["hi"], width=max(1, int(w * 0.35)), joint="curve")


def _gold_dot(d, x, y, r):
    d.ellipse([x - r + r * 0.3, y - r + r * 0.4, x + r + r * 0.3, y + r + r * 0.4], fill=PAL["sh"])
    d.ellipse([x - r, y - r, x + r, y + r], fill=PAL["base"])
    d.ellipse([x - r * 0.55, y - r * 0.65, x + r * 0.15, y + r * 0.05], fill=PAL["hi"])


def _leaf(d, x, y, ang, L, w, s):
    import math
    pts = []
    for k in range(13):
        t = k / 12
        half = math.sin(math.pi * t) * w * (1 - 0.3 * t)
        pts.append((t * L, half))
    pts += [(t * L, -h) for t, h in [(p[0] / L, p[1]) for p in reversed(pts)]]
    ca, sa = math.cos(ang), math.sin(ang)
    P = [(x + px * ca - py * sa, y + px * sa + py * ca) for px, py in pts]
    d.polygon([(px + w * 0.25, py + w * 0.3) for px, py in P], fill=PAL["sh"])
    d.polygon(P, fill=PAL["base"])
    mid = [(x + t * L * 0.85 * ca, y + t * L * 0.85 * sa) for t in (0.1, 0.9)]
    d.line(mid, fill=PAL["hi"], width=max(1, int(w * 0.25)))


def _scroll(d, cx, cy, r0, a0, turns, sgn, w, s, leaves=True):
    """C-Schnecke: Spirale nach innen, mit Blaettchen aussen."""
    import math
    pts = []
    N_ = 60
    for k in range(N_ + 1):
        t = k / N_
        a = a0 + sgn * t * turns * 2 * math.pi
        r = r0 * (1 - 0.82 * t)
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    _gold_line(d, pts, w * (1.0), s)
    if leaves:
        for k in (8, 20, 32):
            x, y = pts[k]
            a = a0 + sgn * k / N_ * turns * 2 * math.pi
            _leaf(d, x, y, a + sgn * 0.6, r0 * 0.55, w * 1.3, s)
    _gold_dot(d, *pts[-1], w * 1.1)
    return pts


def intarsie(wm, hm, kind, seed=0, rahmen=True, hoch=False):
    """Holzfeld mit eingelegten Goldornamenten. wm/hm: Feldgroesse in Metern. kind: 'lang', 'deckel'."""
    import math
    from PIL import ImageDraw
    ss = 2
    W_, H_ = max(64, int(wm * SU_PPM)), max(32, int(hm * SU_PPM))
    tilepx = int(PAL["kachel"] * SU_PPM)
    wood_t = _grundholz().resize((tilepx, tilepx), Image.LANCZOS)
    bg = Image.new("RGB", (W_, H_))
    for ox in range(0, W_, tilepx):
        for oy in range(0, H_, tilepx):
            bg.paste(wood_t, (ox, oy))
    bgbig = bg.resize((W_ * ss, H_ * ss), Image.BICUBIC).convert("RGBA")
    # Ornament auf eigener Ebene zeichnen; "hoch": quer zeichnen und um 90 Grad drehen (Holzmaserung bleibt waagerecht)
    Wb, Hb = (H_ * ss, W_ * ss) if hoch else (W_ * ss, H_ * ss)
    layer = Image.new("RGBA", (Wb, Hb), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    u = min(Wb, Hb)
    w = max(2.0, u * 0.016)
    m1 = u * 0.08
    # Doppelte Goldlinie als Rahmen, Ecken nach innen gerundet (Viertelkreis-Ausschnitte)
    def frame(m, wl, cr):
        L, R, T, B = m, Wb - m, m, Hb - m
        P = []
        for k in range(9):
            a = math.radians(90 * k / 8); P.append((L + cr * math.sin(a), T + cr * math.cos(a)))
        for k in range(9):
            a = math.radians(90 * k / 8); P.append((R - cr * math.cos(a), T + cr * math.sin(a)))
        for k in range(9):
            a = math.radians(90 * k / 8); P.append((R - cr * math.sin(a), B - cr * math.cos(a)))
        for k in range(9):
            a = math.radians(90 * k / 8); P.append((L + cr * math.cos(a), B - cr * math.sin(a)))
        P.append(P[0])
        _gold_line(d, P, wl, ss)
    cr = u * 0.12
    if rahmen:                    # feine Rahmenlinien (bei der Orgel weggelassen: flimmern auf Abstand)
        frame(m1, w, cr)
        frame(m1 + w * 2.6, w * 0.45, cr * 0.75)
    cx, cy = Wb / 2, Hb / 2
    if kind == "deckel":
        # Ovales Medaillon mit Rosette in der Mitte, Ranken nach links/rechts, Eckfaecher
        ra, rb = u * 0.26, u * 0.19
        ov = [(cx + ra * math.cos(a), cy + rb * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 120)]
        _gold_line(d, ov, w * 1.2, ss)
        ov2 = [(cx + ra * 0.86 * math.cos(a), cy + rb * 0.82 * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 120)]
        _gold_line(d, ov2, w * 0.4, ss)
        for k in range(12):                     # Rosette
            a = k * math.pi / 6
            _leaf(d, cx, cy, a, rb * 0.62, w * 1.5, ss)
        _gold_dot(d, cx, cy, w * 2.0)
        for k in range(24):                      # Perlkranz
            a = k * math.pi / 12
            _gold_dot(d, cx + ra * 0.93 * math.cos(a), cy + rb * 0.91 * math.sin(a), w * 0.45)
        for sx in (-1, 1):
            for sy in (-1, 1):
                _scroll(d, cx + sx * (ra + u * 0.10), cy + sy * u * 0.07, u * 0.075, math.pi / 2 * (1 - sy) + (0 if sx > 0 else 0), 0.85, -sx * sy, w, ss)
            vine = [(cx + sx * (ra + t * (Wb / 2 - ra - m1 - u * 0.12)), cy + math.sin(t * math.pi * 2) * u * 0.05) for t in np.linspace(0, 1, 50)]
            _gold_line(d, vine, w * 0.8, ss)
            for i, t in enumerate(np.linspace(0.1, 0.9, 6)):
                x, y = vine[int(t * 49)]
                _leaf(d, x, y, (-math.pi / 2 if i % 2 else math.pi / 2) + sx * 0.5 + (math.pi if sx < 0 else 0) * 0, u * 0.05, w, ss)
        for (x, y, sx, sy) in ((m1, m1, 1, 1), (Wb - m1, m1, -1, 1), (Wb - m1, Hb - m1, -1, -1), (m1, Hb - m1, 1, -1)):
            for k in range(5):                    # Eckfaecher
                a = math.atan2(sy, sx) + (k - 2) * 0.32
                _leaf(d, x + sx * cr * 0.9, y + sy * cr * 0.9, a, u * 0.08, w * 1.0, ss)
            _gold_dot(d, x + sx * cr * 0.9, y + sy * cr * 0.9, w * 1.1)
    else:
        # Langes Feld: Mittelrosette, gleichmaessige S-Ranken mit paarigen Blaettern entlang der Ranke, weiche Schnecken
        rr = Hb * 0.19
        for k in range(8):
            _leaf(d, cx, cy, k * math.pi / 4 + math.pi / 8, rr, w * 1.15, ss)
        _gold_dot(d, cx, cy, w * 1.5)
        span = Wb / 2 - m1 - rr * 1.3 - Hb * 0.16
        amp = Hb * 0.12
        for sx in (-1, 1):
            N_ = 160
            pts = []
            for k in range(N_ + 1):
                t = k / N_
                pts.append((cx + sx * (rr * 1.15 + t * span), cy - amp * math.sin(t * 2 * math.pi)))
            # weiche Schnecke am Ende: Spirale, die tangential an die Ranke anschliesst
            ex, ey = pts[-1]
            r0 = Hb * 0.085
            ang0 = math.pi / 2 if sx > 0 else math.pi / 2       # Mittelpunkt liegt oberhalb des Endpunkts
            ccx, ccy = ex, ey - r0
            for k in range(1, 61):
                u = k / 60
                a_ = (math.pi / 2) + sx * (-u * 1.75 * 2 * math.pi) * 0.5
                rad = r0 * (1 - 0.65 * u)
                pts.append((ccx + rad * math.cos(a_) * sx, ccy + rad * math.sin(a_)))
            _gold_line(d, pts, w * 0.85, ss)
            _gold_dot(d, *pts[-1], w * 1.0)
            _gold_dot(d, *pts[0], w * 0.9)
            for i_, t in enumerate((0.12, 0.30, 0.48, 0.66, 0.84)):
                k = int(t * N_)
                x0, y0 = pts[k]
                x1, y1 = pts[k + 2]
                tang = math.atan2(y1 - y0, x1 - x0)
                side = 1 if i_ % 2 == 0 else -1
                _leaf(d, x0, y0, tang - side * 0.75, Hb * 0.10, w * 0.85, ss)
    if hoch:
        layer = layer.rotate(90, expand=True)
    layer = _metall(layer, int(0.15 * SU_PPM * ss))
    big = Image.alpha_composite(bgbig, layer).convert("RGB")
    img = big.resize((W_, H_), Image.LANCZOS)
    arr = np.asarray(img, np.float32) / 255
    return to_img(arr)


def satin(c, seed, sheen=0.25, gold_dots=False):
    n = 256
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    f = fbm(n, 3, seed, 3)
    v = (1 - sheen / 2 + sheen * f)[..., None]
    img = np.array(c) * v
    if gold_dots:
        g = ((np.sin(x * 2 * np.pi * 10) * np.sin(y * 2 * np.pi * 10)) > 0.92)[..., None]
        img = img * (1 - g) + np.array((0.86, 0.66, 0.28)) * g
    return to_img(np.clip(img, 0, 1))


def walze():
    """Messingwalze des Spielwerks mit Stiftchen (Punkte)."""
    n = 256
    r = np.random.default_rng(151)
    img = np.asarray(gold_glanz().resize((n, n)), np.float32) / 255
    from PIL import ImageDraw
    im = to_img(img); d = ImageDraw.Draw(im)
    for _ in range(260):
        x, y = r.random() * n, r.random() * n
        d.ellipse([x - 1.6, y - 1.6, x + 1.6, y + 1.6], fill=(235, 235, 240))
    return im


# ---------------------------------------------------------------- Kirchenorgel
def holz_orgel():
    """Altes, dunkles Eichenholz, Faser senkrecht."""
    n = 512
    a = np.asarray(wood((0.22, 0.135, 0.075), (0.10, 0.055, 0.03), 171, rings=70), np.float32) / 255
    return to_img(np.transpose(a, (1, 0, 2)))


def zinn():
    """Orgelpfeifen: mattes, leicht warmes Zinn mit feinen senkrechten Ziehspuren."""
    n = 256
    r = np.random.default_rng(173)
    line = r.random((1, n)).astype(np.float32)
    a = np.repeat(line, n, 0) * 0.10 + fbm(n, 4, 175, 3) * 0.10
    v = 0.50 + a
    return to_img(np.stack([v * 1.0, v * 0.95, v * 0.84], -1))


def arkade():
    """Sockelfeld: gotischer Spitzbogen mit Schattenkante, eine Kachel je Bogen (hoch)."""
    from PIL import ImageDraw
    w, h = 128, 768
    base = np.asarray(holz_orgel().resize((w, h)), np.float32) / 255
    img = to_img(base * 0.9)
    d = ImageDraw.Draw(img)
    def arch(x0, x1, y0, y1, col, wdt):
        import math
        cx = (x0 + x1) / 2
        rr = (x1 - x0)
        pts = [(x0, y1), (x0, y0 + rr * 0.9)]
        for k in range(11):
            a = math.radians(180 - 60 * k / 10)
            pts.append((x1 + rr * math.cos(a), y0 + rr * 0.9 - rr * math.sin(a) * 0.9 + 0))
        pts = [(x0, y1), (x0, y0 + 60)] + [(cx + (x0 - cx) * (1 - (k / 10) ** 1.6), y0 + 60 - 60 * (k / 10) ** 0.7) for k in range(1, 11)] + \
              [(cx + (x1 - cx) * (1 - (k / 10) ** 1.6), y0 + 60 - 60 * (k / 10) ** 0.7) for k in range(10, 0, -1)] + [(x1, y0 + 60), (x1, y1)]
        d.line(pts, fill=col, width=wdt, joint="curve")
    arch(14, 114, 40, 740, (20, 11, 6), 9)
    arch(18, 110, 44, 736, (120, 80, 48), 3)
    arr = np.asarray(img, np.float32) / 255
    y = np.mgrid[0:h, 0:w][0] / h
    arr *= (0.85 + 0.15 * y)[..., None]
    return to_img(arr)


def tastatur():
    """Manual von oben: 29 weisse Tasten (die schwarzen sind eigene Teile)."""
    from PIL import ImageDraw
    w, h = 1160, 160
    img = Image.new("RGB", (w, h), (232, 224, 204)); d = ImageDraw.Draw(img)
    for i in range(30):
        x = i * w / 29
        d.line([(x, 0), (x, h)], fill=(90, 80, 66), width=3)
    d.rectangle([0, 0, w, 6], fill=(60, 50, 40))
    return img


def flamme():
    n = 64
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    v = 1 - y * 0.5
    return to_img(np.stack([np.ones_like(v), 0.62 + 0.3 * v, 0.22 + 0.3 * v], -1))


def notenblatt():
    """Aufgeschlagenes Liedblatt: zwei Seiten mit Notenlinien, Noten und Titelzeile (alles erfunden)."""
    from PIL import ImageDraw
    w, h = 512, 352
    img = Image.new("RGB", (w, h), (238, 228, 200)); d = ImageDraw.Draw(img)
    r = np.random.default_rng(181)
    d.line([(w / 2, 0), (w / 2, h)], fill=(190, 176, 140), width=3)
    for page in (0, 1):
        x0 = 22 + page * w / 2; x1 = x0 + w / 2 - 44
        d.rectangle([x0 + 40, 16, x1 - 40, 22], fill=(70, 60, 50))
        for sys_ in range(6):
            y0 = 44 + sys_ * 50
            for k in range(5):
                d.line([(x0, y0 + k * 6), (x1, y0 + k * 6)], fill=(60, 52, 44), width=1)
            d.line([(x0, y0), (x0, y0 + 24)], fill=(60, 52, 44), width=2)
            x = x0 + 18
            while x < x1 - 8:
                yy = y0 + r.integers(-3, 9) * 3
                d.ellipse([x - 3.5, yy - 2.5, x + 3.5, yy + 2.5], fill=(30, 26, 22))
                d.line([(x + 3, yy), (x + 3, yy - 16)], fill=(30, 26, 22), width=1)
                x += r.integers(10, 18)
                if r.random() < 0.15:
                    d.line([(x, y0), (x, y0 + 24)], fill=(60, 52, 44), width=1); x += 6
    arr = np.asarray(img, np.float32) / 255
    arr *= (0.94 + 0.06 * fbm(256, 4, 183, 3)[np.linspace(0, 255, h).astype(int)][:, np.linspace(0, 255, w).astype(int)])[..., None]
    return to_img(arr)


def zinn_hell():
    """Polierte Prospektpfeifen: helles Zinn, fast gleichmaessig (nur sehr leichte Wolken), damit der Labium-Ring
    und das Rohr nahtlos zusammenpassen."""
    n = 128
    v = np.full((n, n), 0.78, np.float32)          # einfarbig, ohne Struktur (Wunsch: helles Metall mit Glanz)
    return to_img(np.stack([v, v * 0.99, v * 0.96], -1))

def tastatur_barock():
    """Barock-Manual: Untertasten aus Ebenholz (dunkel), Obertasten sind eigene helle Teile."""
    from PIL import ImageDraw
    w, h = 1160, 160
    img = Image.new("RGB", (w, h), (34, 24, 18)); d = ImageDraw.Draw(img)
    for i in range(30):
        x = i * w / 29
        d.line([(x, 0), (x, h)], fill=(110, 90, 60), width=3)
    d.rectangle([0, h - 8, w, h], fill=(180, 140, 70))
    return img


def schleier(wm, hm, seed=0):
    """Schleierwerk (Pfeifenabdeckung): vergoldetes Rankenwerk auf dunklem Grund, fuellt die ganze Flaeche."""
    import math
    from PIL import ImageDraw
    ss = 2
    W_, H_ = int(wm * SU_PPM), int(hm * SU_PPM)
    tilepx = int(PAL["kachel"] * SU_PPM)
    wood_t = _grundholz().resize((tilepx, tilepx), Image.LANCZOS)
    bg = Image.new("RGB", (W_, H_))
    for ox in range(0, W_, tilepx):
        for oy in range(0, H_, tilepx):
            bg.paste(wood_t, (ox, oy))
    bg = Image.fromarray((np.asarray(bg, np.float32) * 0.55).astype(np.uint8))
    big = bg.resize((W_ * ss, H_ * ss), Image.BICUBIC).convert("RGBA")
    layer = Image.new("RGBA", big.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    Wb, Hb = W_ * ss, H_ * ss
    cell = Wb / 2.0
    w = max(3.0, cell * 0.035)
    rows = max(1, int(round(Hb / cell)))
    ch = Hb / rows
    for r_ in range(rows):
        for c in range(2):
            cx, cy = cell * (c + 0.5), ch * (r_ + 0.5)
            rr = min(cell, ch) * 0.30
            for sgn in (-1, 1):
                _scroll(d, cx + sgn * rr * 0.75, cy + rr * 0.15, rr, math.pi / 2, 1.05, -sgn, w, ss)
            for k in range(5):
                _leaf(d, cx, cy - rr * 0.1, -math.pi / 2 + (k - 2) * 0.35, rr * 0.9, w * 1.3, ss)
            _gold_dot(d, cx, cy - rr * 0.1, w * 1.3)
            _gold_line(d, [(cx - rr * 1.6, cy + rr * 1.05), (cx + rr * 1.6, cy + rr * 1.05)], w * 0.8, ss)
    big = Image.alpha_composite(big, _metall(layer, int(0.15 * SU_PPM * ss))).convert("RGB")
    return to_img(np.asarray(big.resize((W_, H_), Image.LANCZOS), np.float32) / 255)


def labium():
    """Labium-Ring um die Pfeife (ganzer Umfang, vorn = Bildmitte): gleicher Zinnton wie das Rohr; vorn Unterlabium
    (Spitze nach unten), Mundspalt und flachgedruecktes Oberlabium (Spitze nach oben), mit weichen Schattierungen."""
    from PIL import ImageDraw, ImageFilter
    w, h = 512, 256
    base = np.ones((h, w, 3), np.float32) * np.array((0.76, 0.76 * 0.99, 0.76 * 0.96))
    sh = Image.new("L", (w, h), 128); d = ImageDraw.Draw(sh)
    cx, mw = w / 2, 44
    d.polygon([(cx - mw, 150), (cx + mw, 150), (cx + mw, 118), (cx, 14), (cx - mw, 118)], fill=112)      # Oberlabium
    d.polygon([(cx - mw, 180), (cx + mw, 180), (cx, 246)], fill=118)                                      # Unterlabium
    sh = sh.filter(ImageFilter.GaussianBlur(2.5))
    img = base * (np.asarray(sh, np.float32) / 128.0)[..., None]
    mouth = Image.new("L", (w, h), 0); ImageDraw.Draw(mouth).rectangle([cx - mw + 2, 151, cx + mw - 2, 179], fill=255)
    mk = (np.asarray(mouth.filter(ImageFilter.GaussianBlur(1.0)), np.float32) / 255)[..., None]
    img = img * (1 - mk) + np.array((0.03, 0.03, 0.035)) * mk
    return to_img(np.clip(img, 0, 1))


def holz_fein(light, dark, seed, rings=90):
    """Fein gemasertes Holz (fuer Kachel ca. 0.5-0.6 m): schmale, unregelmaessige Jahresringe mit Fladern,
    breite Farbwolken, feine Fasern; Faser waagerecht. Ersetzt die grobe Maserung von Jukebox, Radio und Stereoanlagen."""
    n = 1024
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    w1 = fbm(n, 2, seed, 3) - 0.5
    w2 = fbm(n, 5, seed + 1, 3) - 0.5
    flame = np.sin(2 * np.pi * x + seed) * 0.5 + np.sin(4 * np.pi * x + seed * 2) * 0.25
    d = y * rings + w1 * 14.0 + w2 * 2.5 + flame * (2.0 + 6.0 * w1)
    fr = d - np.floor(d)
    width = 0.07 + 0.08 * fbm(n, 6, seed + 2, 2)
    late = np.exp(-((fr - 0.7) / width) ** 2)
    fibre = fbm(n, 2, seed + 3, 4, sx=1, sy=120)
    cloud = fbm(n, 3, seed + 7, 3)
    t = np.clip(late * 0.45 + (fibre - 0.5) * 0.30 + (cloud - 0.5) * 0.55 + 0.1, 0, 1)[..., None]
    rgb = np.array(light) * (1 - t) + np.array(dark) * t
    return to_img(np.clip(rgb, 0, 1))


def notenbuch(cover=True):
    """Geschlossenes Notenbuch: dunkelroter Ledereinband; auf dem Deckel dezent ein Violinschluessel in mattem Gold."""
    from PIL import ImageDraw, ImageFilter
    w, h = 256, 336
    n_ = fbm(256, 12, 211, 3)[np.linspace(0, 255, h).astype(int)][:, np.linspace(0, 255, w).astype(int)]
    base = np.array((0.30, 0.10, 0.08)) * (0.85 + 0.25 * n_)[..., None]
    img = to_img(np.clip(base, 0, 1))
    if cover:
        lay = Image.new("L", (w, h), 0); d = ImageDraw.Draw(lay)
        from PIL import ImageFont                                    # ein Violinschluessel (Zeichen aus FreeSerif)
        ft = ImageFont.truetype("/usr/share/fonts/truetype/freefont/FreeSerif.ttf", 190)
        g = "\U0001D11E"
        bb = d.textbbox((0, 0), g, font=ft)
        d.text(((w - (bb[2] - bb[0])) / 2 - bb[0], (h - (bb[3] - bb[1])) / 2 - bb[1]), g, font=ft, fill=255)
        a = (np.asarray(lay.filter(ImageFilter.GaussianBlur(0.8)), np.float32) / 255)[..., None]
        arr = np.asarray(img, np.float32) / 255
        gold = np.array((0.70, 0.55, 0.28))
        arr = arr * (1 - a * 0.85) + gold * a * 0.85
        img = to_img(arr)
    return img


def papierkante():
    """Papierkante oben am Buch: einfarbig (feine Linien wuerden in Bewegung flackern)."""
    n = 32
    return to_img(np.ones((n, n, 3), np.float32) * np.array((0.86, 0.83, 0.75)))


def _holz_mahagoni(light, dark, seed):
    """Mahagoni wie ein lackiertes Klavier: Farbwolken, breite Streifen (Riegel), weiche Jahresringe und feine,
    kontrastarme Poren entlang der Faser. Liefert Farbe und Hoehe (fuer die Normal-Map)."""
    from PIL import ImageFilter
    n = 1024
    y, x = np.mgrid[0:n, 0:n].astype(np.float32) / n
    w1 = fbm(n, 2, seed, 3) - 0.5
    w2 = fbm(n, 4, seed + 1, 3) - 0.5
    d = y * 22 + w1 * 6.0 + w2 * 1.2 + np.sin(2 * np.pi * x + seed) * 1.0 * (0.5 + w1)
    fr = d - np.floor(d)
    ring = np.exp(-((fr - 0.65) / 0.16) ** 2)                      # weiche Jahresringe
    ribbon = 0.5 + 0.5 * np.sin(2 * np.pi * (y * 9 + w1 * 2.0))    # breite helle/dunkle Riegel
    cloud = fbm(n, 3, seed + 7, 3)
    fibre = fbm(n, 2, seed + 3, 4, sx=1, sy=90)                    # feine Faser
    rng = np.random.default_rng(seed)
    pores = np.zeros((n, n), np.float32)                           # Poren: kurze Striche entlang der Faser
    idx = rng.integers(0, n, size=(9000, 2))
    for (py, px) in idx:
        L = rng.integers(4, 12)
        pores[py, (px + np.arange(L)) % n] = 1.0
    pores = np.asarray(Image.fromarray((pores * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.8)), np.float32) / 255
    t = np.clip(ring * 0.22 + (ribbon - 0.5) * 0.18 + (cloud - 0.5) * 0.45 + (fibre - 0.5) * 0.10 + pores * 0.18 + 0.38, 0, 1)
    rgb = np.array(light) * (1 - t[..., None]) + np.array(dark) * t[..., None]
    h = 0.5 + (fibre - 0.5) * 0.35 - ring * 0.35 - pores * 0.12 + (ribbon - 0.5) * 0.10
    h = np.asarray(Image.fromarray(np.clip(h * 255, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(2.0)), np.float32) / 255
    return to_img(np.clip(rgb, 0, 1)), h


def normal_map(height, strength=6.0):
    """Normal-Map aus einer kachelbaren Hoehenkarte (Rand laeuft ueber, damit die Kachel nahtlos bleibt)."""
    dx = (np.roll(height, -1, 1) - np.roll(height, 1, 1)) * strength
    dy = (np.roll(height, -1, 0) - np.roll(height, 1, 0)) * strength
    nz = np.ones_like(height)
    L = np.sqrt(dx * dx + dy * dy + nz * nz)
    return to_img(np.stack([(-dx / L) * 0.5 + 0.5, (dy / L) * 0.5 + 0.5, (nz / L) * 0.5 + 0.5], -1))


_MAHA = {}


def _maha(key, light, dark, seed):
    if key not in _MAHA:
        _MAHA[key] = _holz_mahagoni(light, dark, seed)
    return _MAHA[key]


def mahagoni(light=None, dark=None, seed=None, hell=False):
    """Holz der "Orgel Holz": CC0-Textur Wood027 (ambientCG, Public Domain) im Originalton, feinste Fasern minimal
    geglaettet gegen Flimmern auf Abstand. hell=True: etwas hellere Fassung fuer die ehemals goldenen Zierteile."""
    import os
    from PIL import ImageFilter
    src = Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets", "Wood027_1K-JPG_Color.jpg")).convert("RGB")
    src = src.filter(ImageFilter.GaussianBlur(0.5))
    if not hell:
        return src
    a = np.asarray(src, np.float32) / 255
    return to_img(np.clip(a * 1.3, 0, 1))


def mahagoni_n():
    return normal_map(_maha("d", (0.47, 0.21, 0.11), (0.30, 0.12, 0.06), 221)[1])


def mahagoni_hell():
    return mahagoni(hell=True)


def mahagoni_hell_n():
    return normal_map(_maha("h", (0.58, 0.29, 0.15), (0.40, 0.18, 0.09), 227)[1])



def holz_wood007():
    """Holztextur Wood007 (ambientCG, CC0): kraeftige Maserung mit Aesten; um 90 Grad gedreht (Faser waagerecht wie
    bei den anderen Holzteilen), minimal geglaettet."""
    import os
    from PIL import ImageFilter
    src = Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets", "Wood007_1K-JPG_Color.jpg")).convert("RGB")
    return src.rotate(90, expand=True).filter(ImageFilter.GaussianBlur(0.4))


_GOLD = []


def gold_matt():
    """Goldtextur Metal048C (ambientCG, CC0), dunkler und waermer getoent; matte Wirkung ueber geringen Glanz im Material."""
    if not _GOLD:
        import os
        a = np.asarray(Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets",
                                               "Metal048C_1K-JPG_Color.jpg")).convert("RGB"), np.float32) / 255
        _GOLD.append(Image.fromarray((np.clip(a * np.array([0.76, 0.63, 0.42], np.float32), 0, 1) * 255).astype(np.uint8)))   # dunkler, waermer (wie der Notenschluessel)
    return _GOLD[0]


def _metall(layer, tilepx):
    """Eingelegtes Gold (RGBA-Ebene in PAL-Farben) mit der Goldtextur fuellen; Schatten/Glanzkante bleiben als
    Helligkeitsverhaeltnis erhalten. Nur im Schwarz/Gold-Stil."""
    if PAL["holz"]:
        return layer
    W_, H_ = layer.size
    g = gold_matt().resize((tilepx, tilepx), Image.LANCZOS)
    tl = Image.new("RGB", (W_, H_))
    for ox in range(0, W_, tilepx):
        for oy in range(0, H_, tilepx):
            tl.paste(g, (ox, oy))
    a = np.asarray(layer, np.float32) / 255
    base = np.array(PAL["base"], np.float32).mean() / 255
    ratio = a[..., :3].mean(-1, keepdims=True) / base
    rgb = np.clip(np.asarray(tl, np.float32) / 255 * ratio, 0, 1)
    return Image.fromarray((np.concatenate([rgb, a[..., 3:]], -1) * 255).astype(np.uint8), "RGBA")


# Aktuelle Plugin-Version (wie in plugin.yml). Steht u. a. auf dem Typenschild des PA-Mischpults
# ("RW-Soundpult V <Version>"). Bei JEDEM neuen Release hier und in plugin.yml anpassen, Texturen neu erzeugen.
PLUGIN_VERSION = "1.03"


def typenschild(text):
    """Schwarzes Schild mit silberner Schrift und feinem Rahmen (Rueckseite des Mischpults)."""
    from PIL import ImageDraw, ImageFont
    W_, H_ = 1000, 100
    im = Image.new("RGB", (W_, H_), (18, 18, 20))
    d = ImageDraw.Draw(im)
    # (kein heller Rahmen: duenne helle Linien flimmern im Spiel)
    f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 52)
    bb = d.textbbox((0, 0), text, font=f)
    d.text(((W_ - (bb[2] - bb[0])) / 2 - bb[0], (H_ - (bb[3] - bb[1])) / 2 - bb[1]), text, font=f, fill=(200, 200, 205))
    return im


def metall_061():
    """Metalltextur Metal061B (ambientCG, CC0) fuer Chrom-/Aluteile; Kontrast verstaerkt, damit die Struktur auch
    gross aufgelegt gut zu sehen ist."""
    import os
    a = np.asarray(Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets",
                                           "Metal061B_1K-JPG_Color.jpg")).convert("RGB"), np.float32) / 255
    L = a.mean(-1, keepdims=True)
    muL = L.mean()
    tint = a.mean((0, 1)) / muL                       # Grundton der Textur behalten, Farbflecken nicht verstaerken
    b = (muL * 0.97 + (L - muL) * 3.0) * tint
    return Image.fromarray((np.clip(b, 0, 1) * 255).astype(np.uint8))


def holz_wood007_schwarz():
    """Wood007, stark abgedunkelt (fast schwarz, Maserung bleibt sichtbar) fuer Spieluhr und Orgel Schwarz/Gold."""
    a = np.asarray(holz_wood007(), np.float32) / 255
    L = a.mean(-1, keepdims=True)
    Ln = (L / np.median(L)) ** 1.4 * 0.055           # Helligkeit ~5 %, Kontrast der Maserung leicht verstaerkt
    b = a / np.maximum(L, 1e-4) * Ln
    b = b * 0.85 + Ln * 0.15                          # etwas entsaettigt
    return Image.fromarray((np.clip(b, 0, 1) * 255).astype(np.uint8))
