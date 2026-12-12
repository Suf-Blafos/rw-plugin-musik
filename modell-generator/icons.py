"""Symbole fuer das Radialmenue (weiss auf transparent, 128 px, eigene Zeichnungen)."""
import math, os, sys
from PIL import Image, ImageDraw

S = 128
W = (255, 255, 255, 255)


def canvas():
    im = Image.new("RGBA", (S * 4, S * 4), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def done(im, name, out):
    im.resize((S, S), Image.LANCZOS).save(os.path.join(out, name + ".png"))


def k(v):            # Koordinaten 0..128 -> Zeichenflaeche (4-fach)
    return v * 4


def tri(d, pts):
    d.polygon([(k(x), k(y)) for x, y in pts], fill=W)


def rect(d, x0, y0, x1, y1, r=0):
    d.rounded_rectangle([k(x0), k(y0), k(x1), k(y1)], radius=k(r), fill=W)


def arc_arrow(d, cx, cy, r, a0, a1, width=10, head=True):
    d.arc([k(cx - r), k(cy - r), k(cx + r), k(cy + r)], a0, a1, fill=W, width=k(width))
    if head:
        a = math.radians(a1)
        px, py = cx + r * math.cos(a), cy + r * math.sin(a)
        tx, ty = -math.sin(a), math.cos(a)        # Tangente
        nx, ny = math.cos(a), math.sin(a)
        L = 18
        tri(d, [(px + tx * L, py + ty * L), (px + nx * 14, py + ny * 14), (px - nx * 14, py - ny * 14)])


def note(d, x, y, s=1.0):
    d.ellipse([k(x - 14 * s), k(y - 10 * s), k(x + 10 * s), k(y + 10 * s)], fill=W)
    rect(d, x + 4 * s, y - 62 * s, x + 11 * s, y)
    tri(d, [(x + 4 * s, y - 62 * s), (x + 34 * s, y - 44 * s), (x + 34 * s, y - 32 * s), (x + 11 * s, y - 46 * s)])


def speaker(d, x, y):
    rect(d, x, y - 14, x + 18, y + 14, 3)
    tri(d, [(x + 14, y - 14), (x + 40, y - 34), (x + 40, y + 34), (x + 14, y + 14)])


def make(out):
    os.makedirs(out, exist_ok=True)
    im, d = canvas(); tri(d, [(42, 26), (42, 102), (104, 64)]); done(im, "play", out)
    im, d = canvas(); rect(d, 34, 26, 56, 102, 4); rect(d, 72, 26, 94, 102, 4); done(im, "pause", out)
    im, d = canvas(); rect(d, 32, 32, 96, 96, 8); done(im, "stop", out)
    im, d = canvas(); tri(d, [(26, 30), (26, 98), (68, 64)]); tri(d, [(62, 30), (62, 98), (100, 64)]); rect(d, 98, 30, 108, 98, 2); done(im, "next", out)
    im, d = canvas(); tri(d, [(102, 30), (102, 98), (60, 64)]); tri(d, [(66, 30), (66, 98), (28, 64)]); rect(d, 20, 30, 30, 98, 2); done(im, "prev", out)
    im, d = canvas()
    for i in range(3):
        rect(d, 18, 30 + i * 26, 70, 40 + i * 26, 3)
    note(d, 92, 102, 0.85); done(im, "list", out)
    im, d = canvas(); arc_arrow(d, 64, 64, 36, 200, 520, 10); done(im, "mode_all", out)
    im, d = canvas(); arc_arrow(d, 64, 64, 38, 200, 520, 9); rect(d, 59, 46, 70, 84, 2); tri(d, [(59, 46), (50, 56), (59, 58)]); done(im, "mode_one", out)
    im, d = canvas(); rect(d, 16, 58, 88, 70, 3); tri(d, [(80, 40), (80, 88), (104, 64)]); rect(d, 106, 34, 114, 94, 2); done(im, "mode_once", out)
    im, d = canvas(); speaker(d, 14, 64); rect(d, 76, 59, 114, 69, 3); rect(d, 90, 45, 100, 83, 3); done(im, "vol_up", out)
    im, d = canvas(); speaker(d, 14, 64); rect(d, 76, 59, 114, 69, 3); done(im, "vol_down", out)
    for name, plus in (("radius_up", True), ("radius_down", False)):
        im, d = canvas()
        for r, w in ((52, 6), (36, 6)):
            d.ellipse([k(64 - r), k(64 - r), k(64 + r), k(64 + r)], outline=W, width=k(w))
        d.ellipse([k(56), k(56), k(72), k(72)], fill=W)
        if plus:
            tri(d, [(104, 18), (118, 18), (118, 32)]); rect(d, 96, 20, 118, 26, 2)
        else:
            tri(d, [(24, 104), (10, 104), (10, 90)])
        done(im, name, out)
    im, d = canvas(); rect(d, 32, 58, 96, 108, 8); d.arc([k(42), k(22), k(86), k(78)], 180, 360, fill=W, width=k(10)); rect(d, 42, 48, 52, 62); rect(d, 76, 48, 86, 62); done(im, "lock", out)
    im, d = canvas()
    for cx in (40, 88):
        d.ellipse([k(cx - 14), k(22), k(cx + 14), k(50)], fill=W)
        d.pieslice([k(cx - 26), k(58), k(cx + 26), k(110)], 180, 360, fill=W)
    d.ellipse([k(50), k(36), k(78), k(64)], fill=W); d.pieslice([k(36), k(70), k(92), k(122)], 180, 360, fill=W)
    done(im, "public", out)
    im, d = canvas(); tri(d, [(64, 16), (28, 56), (100, 56)]); rect(d, 54, 50, 74, 92, 2); rect(d, 20, 100, 108, 112, 3); done(im, "upload", out)
    im, d = canvas(); tri(d, [(22, 64), (60, 30), (60, 98)]); rect(d, 56, 54, 106, 74, 4); done(im, "back", out)
    im, d = canvas(); tri(d, [(30, 30), (30, 98), (70, 64)]); tri(d, [(66, 30), (66, 98), (106, 64)]); done(im, "more", out)
    im, d = canvas(); note(d, 52, 100, 1.2); done(im, "track", out)
    im, d = canvas()
    d.ellipse([k(14), k(14), k(114), k(114)], outline=W, width=k(9)); rect(d, 58, 54, 70, 96, 3); d.ellipse([k(57), k(30), k(71), k(44)], fill=W)
    done(im, "info", out)
    # Bearbeiten: Stift (schraeg)
    im, d = canvas()
    L = [(34, 96), (86, 44)]
    d.line([(k(30), k(100)), (k(88), k(42))], fill=W, width=k(20))
    tri(d, [(18, 112), (22, 88), (42, 108)])
    d.line([(k(84), k(46)), (k(100), k(30))], fill=W, width=k(20))
    d.line([(k(80), k(38)), (k(92), k(50))], fill=(0, 0, 0, 0), width=k(4))
    done(im, "edit", out)
    # Einstellungen: Zahnrad
    im, d = canvas()
    for i in range(8):
        a_ = math.radians(i * 45)
        cx, cy = 64 + math.cos(a_) * 42, 64 + math.sin(a_) * 42
        p = [(cx + math.cos(a_ + b) * 12, cy + math.sin(a_ + b) * 12) for b in (math.radians(v) for v in (45, 135, 225, 315))]
        tri(d, p[:3]); tri(d, [p[0], p[2], p[3]])
    d.ellipse([k(26), k(26), k(102), k(102)], fill=W)
    d.ellipse([k(48), k(48), k(80), k(80)], fill=(0, 0, 0, 0))
    done(im, "settings", out)
    # Uebersicht (/music): Liste mit Punkten
    im, d = canvas()
    for y in (30, 60, 90):
        d.ellipse([k(16), k(y - 8), k(32), k(y + 8)], fill=W); rect(d, 42, y - 6, 112, y + 6, 3)
    done(im, "overview", out)


if __name__ == "__main__":
    make(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/music/out/icons")
