"""Geometrie-Baukasten: abgerundete Quader, Drehkoerper (Knoepfe, Membranen, Fuesse), Extrusionen.
Weiche Normalen je Punkt. Vorne = +Z, oben = +Y, Meter (1 m = 2 Bloecke).
Teile koennen Gruppen fuer Animationen bekommen (siehe Mesh.group)."""
import math
import json
import numpy as np
from contextlib import contextmanager

MATERIALS = {}   # name -> (Textur, Kachelgroesse m | None, leuchtend, Glanz 0..1)


ALPHA = {}
NORMALS = {}   # Material -> (Normal-Map-Textur, Staerke)


def mat(name, tex, tile=None, glow=False, shine=0.2, alpha=1.0):
    MATERIALS[name] = (tex, tile, glow, shine)
    if alpha < 1.0:
        ALPHA[name] = alpha
    return name


def _norm(v):
    v = np.array(v, float)
    n = np.linalg.norm(v)
    return v / n if n > 1e-12 else v


def _basis(axis):
    a = _norm(axis)
    u = _norm(np.cross(a, (0, 1, 0)) if abs(a[1]) < 0.9 else np.cross(a, (1, 0, 0)))
    v = np.cross(a, u)
    return a, u, v


class Mesh:
    def __init__(self):
        self.tris = {}        # (gruppe, material) -> list of (p[3x3], n[3x3], uv[3x2])
        self.cur = "body"
        self.anim = {"groups": {}, "materials": {}}
        self.R = None
        self.t = None

    @contextmanager
    def xform(self, axis, deg, pivot=(0, 0, 0), move=(0, 0, 0)):
        """Folgende Teile um 'pivot' drehen (Achse, Grad) und verschieben."""
        oldR, oldt = self.R, self.t
        a = _norm(axis); th = math.radians(deg)
        K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
        Rn = np.eye(3) + math.sin(th) * K + (1 - math.cos(th)) * K @ K
        pv = np.array(pivot, float)
        tn = pv - Rn @ pv + np.array(move, float)
        if oldR is None:
            self.R, self.t = Rn, tn
        else:
            self.R, self.t = oldR @ Rn, oldR @ tn + oldt
        yield
        self.R, self.t = oldR, oldt

    @contextmanager
    def group(self, name, **anim):
        old = self.cur
        self.cur = name
        if anim:
            self.anim["groups"][name] = anim
        yield
        self.cur = old

    def material_anim(self, m, **anim):
        self.anim["materials"][m] = anim

    def add(self, m, p, n, uv):
        p = np.array(p, float)
        n = np.array(n, float)
        if n.ndim == 1:
            n = np.tile(n, (3, 1))
        uv = np.array(uv, float)
        if self.R is not None:
            p = p @ self.R.T + self.t
            n = n @ self.R.T
        fn = np.cross(p[1] - p[0], p[2] - p[0])
        if np.linalg.norm(fn) < 1e-14:
            return
        if np.dot(fn, n.sum(0)) < 0:          # einheitlich gegen den Uhrzeigersinn von aussen
            p, n, uv = p[[0, 2, 1]], n[[0, 2, 1]], uv[[0, 2, 1]]
        self.tris.setdefault((self.cur, m), []).append((p, n, uv))

    def quad(self, m, a, b, c, d, n, uvs):
        n = np.array(n, float)
        if n.ndim == 1:
            n = np.tile(n, (4, 1))
        self.add(m, [a, b, c], n[[0, 1, 2]], [uvs[0], uvs[1], uvs[2]])
        self.add(m, [a, c, d], n[[0, 2, 3]], [uvs[0], uvs[2], uvs[3]])

    # ------------------------------------------------------------------
    def rbox(self, cx, y0, cz, w, h, d, r, faces, front=None, top=None, back=None, seg=2, taper=None):
        """Quader mit abgerundeten Kanten (Radius r). taper=(sx, sy): Rueckseite schmaler (Trapez)."""
        hx, hy, hz = w / 2, h / 2, d / 2
        r = min(r, hx * 0.99, hy * 0.99, hz * 0.99)
        c = np.array([cx, y0 + hy, cz])
        ix, iy, iz = hx - r, hy - r, hz - r

        def axis_vals(i):
            vals = [i + r * math.tan(math.radians(45 * k / seg)) for k in range(seg + 1)]
            return [-v for v in reversed(vals)] + vals

        Lx, Ly, Lz = axis_vals(ix), axis_vals(iy), axis_vals(iz)
        inner = np.array([ix, iy, iz])
        faces_def = [  # (achse fest, vorzeichen, u-achse, v-achse, material)
            (2, 1, 0, 1, front or faces), (2, -1, 0, 1, back or faces),
            (0, 1, 2, 1, faces), (0, -1, 2, 1, faces),
            (1, 1, 0, 2, top or faces), (1, -1, 0, 2, faces)]
        L = [Lx, Ly, Lz]
        H = [hx, hy, hz]
        for fa, sg, ua, va, m in faces_def:
            tile = MATERIALS[m][1]
            grid = np.zeros((len(L[ua]), len(L[va]), 3))
            nrm = np.zeros_like(grid)
            uvg = np.zeros((len(L[ua]), len(L[va]), 2))
            for a, uu in enumerate(L[ua]):
                for b, vv in enumerate(L[va]):
                    q = np.zeros(3)
                    q[fa] = sg * H[fa]
                    q[ua] = uu
                    q[va] = vv
                    inn = np.clip(q, -inner, inner)
                    nn = _norm(q - inn)
                    p = inn + r * nn
                    if taper is not None:
                        t = (p[2] + hz) / (2 * hz)            # 0 hinten, 1 vorn
                        p[0] *= taper[0] + (1 - taper[0]) * t
                        p[1] *= taper[1] + (1 - taper[1]) * t
                    grid[a, b] = c + p
                    nrm[a, b] = nn
                    if tile is None:
                        uvg[a, b] = [(uu + H[ua]) / (2 * H[ua]), (vv + H[va]) / (2 * H[va])]
                    else:
                        uvg[a, b] = [(uu + H[ua]) / tile, (vv + H[va]) / tile]
            for a in range(len(L[ua]) - 1):
                for b in range(len(L[va]) - 1):
                    self.quad(m, grid[a, b], grid[a + 1, b], grid[a + 1, b + 1], grid[a, b + 1],
                              [nrm[a, b], nrm[a + 1, b], nrm[a + 1, b + 1], nrm[a, b + 1]],
                              [uvg[a, b], uvg[a + 1, b], uvg[a + 1, b + 1], uvg[a, b + 1]])

    def box(self, cx, y0, cz, w, h, d, faces, front=None, top=None):
        self.rbox(cx, y0, cz, w, h, d, min(w, h, d) * 0.08, faces, front, top, seg=1)

    def panel(self, cx, cy, z, w, h, m):
        x0, x1, y0, y1 = cx - w / 2, cx + w / 2, cy - h / 2, cy + h / 2
        tile = MATERIALS[m][1]
        uv = [[0, 0], [1, 0], [1, 1], [0, 1]] if tile is None else [[0, 0], [w / tile, 0], [w / tile, h / tile], [0, h / tile]]
        self.quad(m, [x0, y0, z], [x1, y0, z], [x1, y1, z], [x0, y1, z], (0, 0, 1), uv)

    # ------------------------------------------------------------------
    def lathe(self, p0, axis, profile, mats, seg=32, decal=None, smooth=40):
        """Drehkoerper: profile = [(radius, hoehe), ...] entlang der Achse ab p0.
        mats: ein Material oder Liste je Profilabschnitt. decal: Radius fuer Abziehbild-Koordinaten
        (Textur von oben projiziert, z. B. Membran), sonst umlaufende Koordinaten."""
        a, u, v = _basis(axis)
        p0 = np.array(p0, float)
        P = [np.array(x, float) for x in profile]
        nseg = len(P) - 1
        if isinstance(mats, str):
            mats = [mats] * nseg
        segn = []
        for i in range(nseg):
            t = P[i + 1] - P[i]
            segn.append(_norm([t[1], -t[0]]))
        def vn(i, side):     # Normale am Profilpunkt i fuer Abschnitt side
            n = segn[side]
            other = side - 1 if i == side else side + 1
            if 0 <= other < nseg:
                cosang = float(np.dot(segn[other], n))
                if cosang > math.cos(math.radians(smooth)):
                    n = _norm(segn[other] + n)
            return n
        lengths = np.cumsum([0] + [float(np.linalg.norm(P[i + 1] - P[i])) for i in range(nseg)])
        for i in range(nseg):
            m = mats[i]
            if m is None:
                continue
            tile = MATERIALS[m][1] or 1.0
            n0, n1 = vn(i, i), vn(i + 1, i)
            for k in range(seg):
                t0, t1 = 2 * math.pi * k / seg, 2 * math.pi * (k + 1) / seg
                d0 = math.cos(t0) * u + math.sin(t0) * v
                d1 = math.cos(t1) * u + math.sin(t1) * v
                def pt(Pi, d):
                    return p0 + d * Pi[0] + a * Pi[1]
                def nr(n, d):
                    return _norm(d * n[0] + a * n[1])
                q = [pt(P[i], d0), pt(P[i], d1), pt(P[i + 1], d1), pt(P[i + 1], d0)]
                nn = [nr(n0, d0), nr(n0, d1), nr(n1, d1), nr(n1, d0)]
                if decal:
                    def duv(Pi, t):
                        rr = Pi[0] / decal * 0.5
                        return [0.5 + rr * math.cos(t), 0.5 + rr * math.sin(t)]
                    uv = [duv(P[i], t0), duv(P[i], t1), duv(P[i + 1], t1), duv(P[i + 1], t0)]
                else:
                    rad = max(P[i][0], P[i + 1][0], 1e-4)
                    uv = [[t0 * rad / tile, lengths[i] / tile], [t1 * rad / tile, lengths[i] / tile],
                          [t1 * rad / tile, lengths[i + 1] / tile], [t0 * rad / tile, lengths[i + 1] / tile]]
                self.quad(m, q[0], q[1], q[2], q[3], nn, uv)

    def knob(self, c, axis, r, h, body, cap=None, fillet=None, seg=32, skirt=True):
        """Drehknopf mit Rundung oben und kleinem Kragen."""
        f = fillet if fillet is not None else r * 0.25
        prof = [(0, 0)]
        if skirt:
            prof += [(r * 1.12, 0), (r * 1.12, h * 0.12), (r, h * 0.16)]
        else:
            prof += [(r, 0)]
        steps = 4
        prof += [(r, h - f)]
        for k in range(1, steps + 1):
            ang = math.radians(90 * k / steps)
            prof.append((r - f + f * math.cos(ang), h - f + f * math.sin(ang)))
        prof.append((0, h))
        n = len(prof) - 1
        mats = [body] * n
        if cap:
            mats[-1] = cap
        self.lathe(c, axis, prof, mats, seg=seg, decal=(r if cap else None))

    def cyl_axis(self, p0, axis, r, length, side, cap, seg=24, bottom=None, fillet=0.0):
        f = min(fillet, r * 0.5, length * 0.5)
        prof = [(0, 0), (r - f, 0)]
        mats = [bottom]
        if f > 0:
            for k in range(1, 4):
                ang = math.radians(90 * k / 3)
                prof.append((r - f + f * math.sin(ang), f - f * math.cos(ang)))
                mats.append(side)
        prof.append((r, length - f)); mats.append(side)
        if f > 0:
            for k in range(1, 4):
                ang = math.radians(90 * k / 3)
                prof.append((r - f + f * math.cos(ang), length - f + f * math.sin(ang)))
                mats.append(side)
        prof.append((0, length)); mats.append(cap)
        self.lathe(p0, axis, prof, mats, seg=seg)

    def cyl(self, cx, cy, cz, r, length, side, cap, axis="z", seg=24, fillet=0.0):
        ax = (0, 0, 1) if axis == "z" else (0, 1, 0)
        self.cyl_axis([cx, cy, cz], ax, r, length, side, cap, seg, fillet=fillet)

    def disc(self, cx, cy, z, r, m, seg=32):
        self.lathe([cx, cy, z], (0, 0, 1), [(r, 0), (0, 0)], m, seg=seg, decal=r)

    def dome(self, c, axis, r, height, m, seg=24):
        prof = [(r, 0)]
        for k in range(1, 7):
            ang = math.radians(90 * k / 6)
            prof.append((r * math.cos(ang), height * math.sin(ang)))
        self.lathe(c, axis, prof, m, seg=seg, decal=r)

    def sphere(self, c, r, m, seg=16):
        prof = [(r * math.sin(math.radians(180 * k / 8)), -r * math.cos(math.radians(180 * k / 8))) for k in range(9)]
        self.lathe(c, (0, 1, 0), prof, m, seg=seg)

    def driver(self, cx, cy, z, r, cone="membran", surround="sicke", cap=None, ring="ring", depth=None, seg=40, pump=None):
        """Lautsprecher-Chassis vor der Flaeche z: Zierring (Blende), Gummisicke, trichterfoermige Membran, Staubkappe.
        (Die Gehaeuse haben keine Loecher, deshalb sitzt das Chassis in einer kleinen Blende vor der Front.)"""
        depth = depth if depth is not None else r * 0.2
        off = depth + 0.004
        rr = r * 1.12
        self.lathe([cx, cy, z], (0, 0, 1),
                   [(rr + 0.003, -0.001), (rr + 0.003, off - 0.003), (rr + 0.001, off - 0.0005), (rr - 0.002, off),
                    (r * 1.02, off), (r, off - 0.0015)], ring, seg=seg)
        zz = z + off - 0.0015
        prof = []
        rs = r * 0.12
        for k in range(7):
            ang = math.radians(180 * k / 6)
            prof.append((r - rs + rs * math.cos(ang), rs * 0.7 * math.sin(ang)))
        rc = r * 0.33
        if pump is None:
            mats = [surround] * 6
            prof.append((rc, -depth))
            mats.append(cone)
            self.lathe([cx, cy, zz], (0, 0, 1), prof, mats, seg=seg, decal=r)
            self.dome([cx, cy, zz - depth], (0, 0, 1), rc, rc * 0.55, cap or cone, seg=seg)
            return
        # Bewegt: Zierring und Sicke stehen fest, nur Membran + Staubkappe pumpen (wie beim echten Lautsprecher).
        # Ein kurzer Kragen hinter dem Membranrand verdeckt den Spalt zur Sicke, wenn die Membran vorkommt.
        self.lathe([cx, cy, zz], (0, 0, 1), prof, [surround] * 6, seg=seg, decal=r)
        re_ = r - 2 * rs
        kw = dict(pump)
        name = kw.pop("name")
        with self.group(name, **kw):
            # schraege "Gummi"-Flaeche unter die Sicke: ueberbrueckt den Uebergang, wenn die Membran vorkommt
            # (eine Drehflaeche mit weichem Uebergang: sonst zeigt der Knick am Membranrand eine dunkle Linie)
            tr = float(pump.get("travel", 0.004))
            self.lathe([cx, cy, zz], (0, 0, 1), [(re_ + rs * 0.9, -(tr + 0.004)), (re_, 0.0), (rc, -depth)],
                       [surround, cone], seg=seg, decal=r, smooth=90)
            self.dome([cx, cy, zz - depth], (0, 0, 1), rc, rc * 0.55, cap or cone, seg=seg)

    def tweeter(self, cx, cy, z, r, dome_m="hochtoener", ring="ring", seg=28):
        c = [cx, cy, z]
        self.lathe(c, (0, 0, 1), [(r * 1.5, 0), (r * 1.5, 0.002), (r * 1.35, 0.004), (r * 1.05, 0.002), (r, -0.001)],
                   ring, seg=seg)
        self.dome([cx, cy, z - 0.001], (0, 0, 1), r, r * 0.6, dome_m, seg=seg)

    def extrude_front(self, profile, z0, z1, side, front, back=None, bevel=0.0):
        """Umriss (x,y) gegen den Uhrzeigersinn von vorn, als Koerper von z0 bis z1, Vorderkante gerundet (bevel)."""
        pts = [np.array(p, float) for p in profile]
        n = len(pts)
        # Kantennormalen je Punkt (gemittelt) fuer weiche Seitenflaechen
        en = []
        for i in range(n):
            e = pts[(i + 1) % n] - pts[i]
            en.append(_norm([e[1], -e[0]]))
        pn = [_norm(en[i - 1] + en[i]) for i in range(n)]
        sc = MATERIALS[side][1] or 1.0
        layers = [(z0, 0.0, 0.0)]                      # (z, Einzug, Normal-z-Anteil)
        if bevel > 0:
            for k in range(0, 4):
                ang = math.radians(90 * k / 3)
                layers.append((z1 - bevel + bevel * math.sin(ang), bevel - bevel * math.cos(ang), math.sin(ang)))
        else:
            layers.append((z1, 0.0, 0.0))
        run = np.cumsum([0] + [float(np.linalg.norm(pts[(i + 1) % n] - pts[i])) for i in range(n)])
        for li in range(len(layers) - 1):
            za, ia, nza = layers[li]
            zb, ib, nzb = layers[li + 1]
            for i in range(n):
                j = (i + 1) % n
                A = pts[i] - pn[i] * ia
                B = pts[j] - pn[j] * ia
                C = pts[j] - pn[j] * ib
                D = pts[i] - pn[i] * ib
                def N(k, nz):
                    xy = pn[k] * math.sqrt(max(0.0, 1 - nz * nz))
                    return [xy[0], xy[1], nz]
                self.quad(side, [A[0], A[1], za], [B[0], B[1], za], [C[0], C[1], zb], [D[0], D[1], zb],
                          [N(i, nza), N(j, nza), N(j, nzb), N(i, nzb)],
                          [[run[i] / sc, za / sc], [run[i + 1] / sc, za / sc], [run[i + 1] / sc, zb / sc], [run[i] / sc, zb / sc]])
        zt, it, _ = layers[-1]
        inner = [pts[i] - pn[i] * it for i in range(n)]
        c = np.mean(inner, axis=0)
        fsc = MATERIALS[front][1] or 1.0
        for i in range(n):
            a_, b_ = inner[i], inner[(i + 1) % n]
            self.add(front, [[c[0], c[1], zt], [a_[0], a_[1], zt], [b_[0], b_[1], zt]], (0, 0, 1), [c / fsc, a_ / fsc, b_ / fsc])
            a2, b2 = pts[i], pts[(i + 1) % n]
            self.add(back or side, [[c[0], c[1], z0], [b2[0], b2[1], z0], [a2[0], a2[1], z0]], (0, 0, -1), [c / fsc, b2 / fsc, a2 / fsc])

    def tube_path(self, pts, r, m, closed=True, seg=8):
        """Duenner Rundstab entlang eines Pfads (z. B. Zierleiste)."""
        P = [np.array(p, float) for p in pts]
        n = len(P)
        cnt = n if closed else n - 1
        for i in range(cnt):
            a, b = P[i], P[(i + 1) % n]
            ax = b - a
            L = float(np.linalg.norm(ax))
            if L < 1e-6:
                continue
            self.cyl_axis(a, ax, r * 1.0, L + r * 0.6, m, m, seg=seg)   # leicht ueberlappend statt Kugelgelenke

    def arch_band(self, cx, cy, r_in, r_out, z0, z1, m, a0=0.0, a1=180.0, seg=36, front=None):
        """Bogen (Ringausschnitt) in der x-y-Ebene, Tiefe von z0 bis z1: Vorder-, Rueck-, Aussen- und Innenflaeche."""
        tile = MATERIALS[m][1] or 1.0
        for i in range(seg):
            t0 = math.radians(a0 + (a1 - a0) * i / seg)
            t1 = math.radians(a0 + (a1 - a0) * (i + 1) / seg)
            c0, s0, c1, s1 = math.cos(t0), math.sin(t0), math.cos(t1), math.sin(t1)
            P = lambda r, c, s, z: [cx + r * c, cy + r * s, z]
            fm = front or m
            ft = MATERIALS[fm][1] or 1.0
            uvf = lambda r, c, s: [(cx + r * c) / ft, (cy + r * s) / ft]
            self.quad(fm, P(r_in, c0, s0, z1), P(r_out, c0, s0, z1), P(r_out, c1, s1, z1), P(r_in, c1, s1, z1), (0, 0, 1),
                      [uvf(r_in, c0, s0), uvf(r_out, c0, s0), uvf(r_out, c1, s1), uvf(r_in, c1, s1)])
            self.quad(m, P(r_in, c1, s1, z0), P(r_out, c1, s1, z0), P(r_out, c0, s0, z0), P(r_in, c0, s0, z0), (0, 0, -1),
                      [uvf(r_in, c1, s1), uvf(r_out, c1, s1), uvf(r_out, c0, s0), uvf(r_in, c0, s0)])
            L0, L1 = r_out * t0 / tile, r_out * t1 / tile
            self.quad(m, P(r_out, c0, s0, z0), P(r_out, c1, s1, z0), P(r_out, c1, s1, z1), P(r_out, c0, s0, z1),
                      [[c0, s0, 0], [c1, s1, 0], [c1, s1, 0], [c0, s0, 0]], [[L0, z0 / tile], [L1, z0 / tile], [L1, z1 / tile], [L0, z1 / tile]])
            self.quad(m, P(r_in, c1, s1, z0), P(r_in, c0, s0, z0), P(r_in, c0, s0, z1), P(r_in, c1, s1, z1),
                      [[-c1, -s1, 0], [-c0, -s0, 0], [-c0, -s0, 0], [-c1, -s1, 0]], [[L1, z0 / tile], [L0, z0 / tile], [L0, z1 / tile], [L1, z1 / tile]])

    # ------------------------------------------------------------------
    def loft(self, pts, radii, m, seg=12, sub=4, caps=(True, True), up=(0, 0, 1)):
        """Weicher Schlauch mit wechselndem Querschnitt entlang einer Catmull-Rom-Kurve (Arme, Beine, Rumpf).
        radii: je Punkt r oder (ra, rb) fuer elliptischen Querschnitt (ra quer, rb in Richtung 'up')."""
        P = np.array(pts, float)
        R = np.array([(r, r) if np.isscalar(r) else r for r in radii], float)
        n = len(P)
        ext = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]])
        Q, RR = [], []
        for i in range(n - 1):
            p0, p1, p2, p3 = ext[i:i + 4]
            for k in range(sub):
                t = k / sub
                Q.append(0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3))
                s = 0.5 - 0.5 * math.cos(math.pi * t)
                RR.append(R[i] * (1 - s) + R[i + 1] * s)
        Q.append(P[-1]); RR.append(R[-1])
        Q, RR = np.array(Q), np.array(RR)
        T = np.gradient(Q, axis=0)
        T = np.array([_norm(t) for t in T])
        upv = np.array(up, float)
        V = upv - T[0] * np.dot(upv, T[0])
        if np.linalg.norm(V) < 1e-6:
            V = np.cross(T[0], (1, 0, 0))
        V = _norm(V)
        frames = []
        for i in range(len(Q)):
            if i > 0:
                V = V - T[i] * np.dot(V, T[i]); V = _norm(V)
            U = np.cross(V, T[i])
            frames.append((U, V))
        rings, norms = [], []
        def ring(c, U, V, ra, rb, tn=None, tw=0.0):
            pp, nn = [], []
            for j in range(seg + 1):
                a = 2 * math.pi * j / seg
                pp.append(c + math.cos(a) * ra * U + math.sin(a) * rb * V)
                nv = math.cos(a) / max(ra, 1e-9) * U + math.sin(a) / max(rb, 1e-9) * V
                nv = _norm(nv)
                if tn is not None:
                    nv = _norm(nv * math.sqrt(max(0.0, 1 - tw * tw)) + tn * tw)
                nn.append(nv)
            return pp, nn
        seq = []
        if caps[0]:
            for k in range(4, 0, -1):
                ang = math.radians(90 * k / 4)
                rm = (RR[0][0] + RR[0][1]) / 2 * 0.8
                seq.append(ring(Q[0] - T[0] * math.sin(ang) * rm, *frames[0], RR[0][0] * math.cos(ang) + 1e-6, RR[0][1] * math.cos(ang) + 1e-6, -T[0], math.sin(ang)))
        for i in range(len(Q)):
            seq.append(ring(Q[i], *frames[i], RR[i][0], RR[i][1]))
        if caps[1]:
            for k in range(1, 5):
                ang = math.radians(90 * k / 4)
                rm = (RR[-1][0] + RR[-1][1]) / 2 * 0.8
                seq.append(ring(Q[-1] + T[-1] * math.sin(ang) * rm, *frames[-1], RR[-1][0] * math.cos(ang) + 1e-6, RR[-1][1] * math.cos(ang) + 1e-6, T[-1], math.sin(ang)))
        for i in range(len(seq) - 1):
            (pa, na), (pb, nb) = seq[i], seq[i + 1]
            for j in range(seg):
                self.quad(m, pa[j], pa[j + 1], pb[j + 1], pb[j], [na[j], na[j + 1], nb[j + 1], nb[j]],
                          [[j / seg, i / len(seq)], [(j + 1) / seg, i / len(seq)], [(j + 1) / seg, (i + 1) / len(seq)], [j / seg, (i + 1) / len(seq)]])

    def ellipsoid(self, c, r, m, seg=16, rings=10, axis=None, deg=0.0):
        """Ellipsoid mit Halbachsen r=(rx, ry, rz), optional um axis gedreht."""
        c = np.array(c, float); r = np.array(r, float)
        Rm = np.eye(3)
        if axis is not None and deg:
            a = _norm(axis); th = math.radians(deg)
            K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
            Rm = np.eye(3) + math.sin(th) * K + (1 - math.cos(th)) * K @ K
        G, Nn = [], []
        for i in range(rings + 1):
            ph = math.pi * i / rings - math.pi / 2
            rowp, rown = [], []
            for j in range(seg + 1):
                th = 2 * math.pi * j / seg
                d = np.array([math.cos(ph) * math.cos(th), math.sin(ph), math.cos(ph) * math.sin(th)])
                rowp.append(c + Rm @ (d * r)); rown.append(_norm(Rm @ (d / r)))
            G.append(rowp); Nn.append(rown)
        for i in range(rings):
            for j in range(seg):
                self.quad(m, G[i][j], G[i][j + 1], G[i + 1][j + 1], G[i + 1][j], [Nn[i][j], Nn[i][j + 1], Nn[i + 1][j + 1], Nn[i + 1][j]],
                          [[j / seg, i / rings], [(j + 1) / seg, i / rings], [(j + 1) / seg, (i + 1) / rings], [j / seg, (i + 1) / rings]])

    def ruffle(self, c, r_in, r_out, m, waves=20, amp=0.0006, droop=0.0, scal=0.0, seg=120, rings=5, thick=0.0003):
        """Gewellte Scheibe (Tutu-Lage): oben und unten sichtbar, Rand gewellt und leicht gezackt."""
        c = np.array(c, float)
        def P(t, a):
            rr = r_in + (r_out - r_in) * t
            rr *= 1 + scal * t * math.sin(a * waves * 2 + 0.7)
            y = -droop * t * t + amp * t ** 1.5 * math.sin(a * waves)
            return c + np.array([rr * math.cos(a), y, rr * math.sin(a)])
        for side, off in ((1, thick / 2), (-1, -thick / 2)):
            for i in range(rings):
                for j in range(seg):
                    a0, a1 = 2 * math.pi * j / seg, 2 * math.pi * (j + 1) / seg
                    t0, t1 = i / rings, (i + 1) / rings
                    pts = [P(t0, a0), P(t0, a1), P(t1, a1), P(t1, a0)]
                    pts = [p + np.array([0, off, 0]) for p in pts]
                    nrm = []
                    for (t, a) in ((t0, a0), (t0, a1), (t1, a1), (t1, a0)):
                        e = 1e-4
                        du = P(min(1, t + e), a) - P(max(0, t - e), a)
                        dv = P(t, a + e) - P(t, a - e)
                        nv = _norm(np.cross(dv, du))
                        if nv[1] * side < 0:
                            nv = -nv
                        nrm.append(nv)
                    self.quad(m, *pts, nrm, [[t0, j / seg], [t0, (j + 1) / seg], [t1, (j + 1) / seg], [t1, j / seg]])
        # Randstreifen
        for j in range(seg):
            a0, a1 = 2 * math.pi * j / seg, 2 * math.pi * (j + 1) / seg
            p0, p1 = P(1, a0), P(1, a1)
            h = np.array([0, thick / 2, 0])
            nv = _norm([math.cos(a0), 0, math.sin(a0)])
            self.quad(m, p0 - h, p1 - h, p1 + h, p0 + h, nv, [[0, 0], [1, 0], [1, 1], [0, 1]])

    def sweep_rect(self, cx, y, cz, w, d, rc, profile, m, arc_seg=8, down=False):
        """Umlaufende Profilleiste ohne Stoesse: Profil [(aussen, hoehe), ...] entlang eines Rechtecks
        (Aussenmass w x d, Eckradius rc) gezogen. aussen > 0 steht ueber die Flaeche vor."""
        path = []
        for (sx, sz, a0) in ((1, 1, 0), (-1, 1, 90), (-1, -1, 180), (1, -1, 270)):
            ccx, ccz = cx + sx * (w / 2 - rc), cz + sz * (d / 2 - rc)
            for k in range(arc_seg + 1):
                a = math.radians(a0 + 90 * k / arc_seg)
                path.append((np.array([ccx + rc * math.cos(a), 0, ccz + rc * math.sin(a)]), np.array([math.cos(a), 0, math.sin(a)])))
        prof = [np.array(q, float) for q in profile]
        npf = len(prof)
        sn = []
        for i in range(npf - 1):
            t = prof[i + 1] - prof[i]
            sn.append(_norm([t[1], -t[0]]))
        pn = []
        for i in range(npf):
            a_ = sn[max(0, i - 1)]; b_ = sn[min(npf - 2, i)]
            pn.append(_norm(a_ + b_))
        up = np.array([0, -1.0 if down else 1.0, 0])
        def V(k, i):
            c, n = path[k]
            return np.array([c[0], y, c[2]]) + n * prof[i][0] + up * prof[i][1], _norm(n * pn[i][0] + up * pn[i][1])
        L = len(path)
        for k in range(L):
            k2 = (k + 1) % L
            for i in range(npf - 1):
                a, na = V(k, i); b, nb = V(k2, i); c, nc = V(k2, i + 1); dd, nd = V(k, i + 1)
                self.quad(m, a, b, c, dd, [na, nb, nc, nd], [[k / L, i / npf], [(k + 1) / L, i / npf], [(k + 1) / L, (i + 1) / npf], [k / L, (i + 1) / npf]])

    def quad_raw(self, m, a, b, c, d, uvs=None):
        a, b, c, d = map(lambda v: np.array(v, float), (a, b, c, d))
        n = _norm(np.cross(b - a, d - a))
        self.quad(m, a, b, c, d, n, uvs or [[0, 0], [1, 0], [1, 1], [0, 1]])

    def triangles(self):
        return sum(len(v) for v in self.tris.values())

    def bounds(self):
        p = np.concatenate([np.stack([t[0] for t in v]) for v in self.tris.values()]).reshape(-1, 3)
        return p.min(0), p.max(0)


def rounded_rect(x0, y0, x1, y1, r_top, r_bottom, seg=10):
    pts = []
    def arc(cx, cy, r, a0, a1):
        if r <= 0:
            pts.append((cx, cy)); return
        for i in range(seg + 1):
            a = a0 + (a1 - a0) * i / seg
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    arc(x1 - r_bottom, y0 + r_bottom, r_bottom, -math.pi / 2, 0)
    arc(x1 - r_top, y1 - r_top, r_top, 0, math.pi / 2)
    arc(x0 + r_top, y1 - r_top, r_top, math.pi / 2, math.pi)
    arc(x0 + r_bottom, y0 + r_bottom, r_bottom, math.pi, 1.5 * math.pi)
    out = []
    for p in pts:
        if not out or abs(out[-1][0] - p[0]) + abs(out[-1][1] - p[1]) > 1e-6:
            out.append(p)
    if abs(out[0][0] - out[-1][0]) + abs(out[0][1] - out[-1][1]) < 1e-6:
        out.pop()
    return out


def write_obj(mesh, name, outdir):
    import os
    lines = [f"# {name} - Rising-World-Musik-Plugin (frei verwendbar). Masse in Metern (1 m = 2 Bloecke).",
             f"mtllib {name}.mtl"]
    vi = 1
    groups = {}
    for (g, m), tris in mesh.tris.items():
        groups.setdefault(g, []).append((m, tris))
    for g, parts in groups.items():
        lines.append(f"g {g}")
        for m, tris in parts:
            lines.append(f"usemtl {m}")
            for p, n, uv in tris:
                for k in range(3):
                    lines.append("v %.5f %.5f %.5f" % tuple(p[k]))
                for k in range(3):
                    lines.append("vt %.5f %.5f" % tuple(uv[k]))
                for k in range(3):
                    lines.append("vn %.4f %.4f %.4f" % tuple(n[k]))
                lines.append(f"f {vi}/{vi}/{vi} {vi + 1}/{vi + 1}/{vi + 1} {vi + 2}/{vi + 2}/{vi + 2}")
                vi += 3
    open(os.path.join(outdir, name + ".obj"), "w").write("\n".join(lines) + "\n")
    mt = []
    for m in sorted({m for (_, m) in mesh.tris}):
        tex, tile, glow, shine = MATERIALS[m]
        mt += [f"newmtl {m}", "Kd 1.0 1.0 1.0", f"Ns {int(10 + shine * 240)}", f"map_Kd textures/{tex}.png"]
        if m in NORMALS:
            mt += [f"map_Bump -bm {NORMALS[m][1]:.2f} textures/{NORMALS[m][0]}.png"]
        if glow:
            mt += ["Ke 1.0 1.0 1.0"]
        if m in ALPHA:
            mt += [f"d {ALPHA[m]:.3f}"]
        mt.append("")
    open(os.path.join(outdir, name + ".mtl"), "w").write("\n".join(mt))
    json.dump(mesh.anim, open(os.path.join(outdir, name + ".anim"), "w"), indent=2, ensure_ascii=False)   # nicht *.json: OZ Tools wuerde sie bei Updates als Nutzerdaten behalten
