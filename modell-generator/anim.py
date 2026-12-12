"""Zustand der animierten Teile zu einem Zeitpunkt (fuer die Vorschau; das Plugin macht dasselbe im Spiel).
playing: Musik laeuft. interact: Fortschritt Antenne 0..1. swing: Fortschritt Tonarm 0..1."""
import math
import numpy as np


def rot(axis, deg):
    a = np.array(axis, float); a /= np.linalg.norm(a)
    th = math.radians(deg)
    K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
    return np.eye(3) + math.sin(th) * K + (1 - math.cos(th)) * K @ K


def state(mesh, t, playing=True, interact=1.0, swing=None):
    if swing is None:
        swing = 1.0 if playing else 0.0
    out = {}
    for (g, m), tl in mesh.tris.items():
        a = mesh.anim["groups"].get(g)
        if not a:
            out[(g, m)] = tl
            continue
        typ = a["type"]
        on = playing if a.get("trigger") == "play" else True
        if typ in ("rotate", "swing"):
            deg = (a["deg_per_s"] * t if on else 0) if typ == "rotate" else a["angle"] * swing
            R = rot(a["axis"], deg)
            pv = np.array(a["pivot"])
            lift = 0.0
            if a.get("lift") and on:
                k = min(1.0, max(0.0, (t - a.get("lift_delay", 0)) / max(0.01, a.get("lift_duration", 1))))
                lift = a["lift"] * (0.5 - 0.5 * math.cos(math.pi * k))
            dl = np.array([0.0, lift, 0.0])
            out[(g, m)] = [((p - pv) @ R.T + pv + dl, n @ R.T, uv) for p, n, uv in tl]
            continue
        ax = np.array(a["axis"], float)
        if typ == "bar":
            idx = int(g.split("_")[-1])
            lvl = 0.5 + 0.3 * math.sin(t * a["rate"] + idx * 1.7) + 0.2 * math.sin(t * a["rate"] * 2.3 + idx * 0.6)
            lvl *= max(0.15, 1 - idx / 18)
            off = a["travel"] * (1 - lvl) if on else a["travel"] * 0.97
        elif typ == "pump":
            off = a["travel"] * max(0.0, math.sin((t * a["rate"] + a.get("phase", 0.0)) * 2 * math.pi)) if on else 0
        elif typ == "hide":
            off = 0.0 if on else a["travel"]
        elif typ == "telescope":
            off = a["travel"] * interact
        else:
            off = 0
        d = ax * off
        out[(g, m)] = [(p + d, n, uv) for p, n, uv in tl]
    tint = {}
    for m, a in mesh.anim["materials"].items():
        if a.get("trigger") == "play" and not playing:
            tint[m] = (0.35, 0.35, 0.35)
            continue
        if a["type"] == "pulse":
            ph = (t / a["period"] + a.get("phase", 0)) * 2 * math.pi
            v = a["min"] + (a["max"] - a["min"]) * (0.5 + 0.5 * math.sin(ph))
            tint[m] = (v, v, v)
        elif a["type"] == "colorcycle":
            cols = a["colors"]
            x = ((t / a["period"] + a.get("phase", 0)) % 1) * len(cols)
            i, f = int(x), x - int(x)
            c0, c1 = np.array(cols[i]), np.array(cols[(i + 1) % len(cols)])
            tint[m] = tuple(c0 * (1 - f) + c1 * f)
    return out, tint
