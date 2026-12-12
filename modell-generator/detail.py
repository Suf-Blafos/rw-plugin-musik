"""Nahaufnahmen als GIF: Mischpult, Anzeige, Plattenspieler (Musik startet: Tonarm schwenkt ein, Teller dreht)."""
import numpy as np, math
from PIL import Image
import textures, models, render, anim
tex = textures.make_all("/tmp/tx")
jobs = {"PA-Anlage Detail Mischpult": ("PA-Anlage", (np.array([-0.36, 0.74, -0.36]), np.array([0.36, 0.92, 0.16])), dict(yaw=-20, pitch=38)),
        "Stereoanlage Detail Anzeige": ("Stereoanlage", (np.array([-0.15, 0.06, 0.1]), np.array([0.15, 0.30, 0.16])), dict(yaw=-12, pitch=8)),
        "Stereoanlage alt Detail Plattenspieler": ("Stereoanlage alt", (np.array([-0.24, 0.55, -0.2]), np.array([0.25, 0.66, 0.22])), dict(yaw=-25, pitch=42))}
for out, (name, cam, v) in jobs.items():
    m = models.MODELS[name]()
    fr = []
    n = 32 if "Platten" in out else 24
    for f in range(n):
        t = f / n * (4.0 if n == 32 else 3.0)
        if "Platten" in out:
            k = min(1.0, max(0.0, (t - 0.6) / 1.6)); k = 0.5 - 0.5 * math.cos(k * math.pi)
            st, tn = anim.state(m, max(0, t - 0.6), t > 0.6, 1.0, k)
        else:
            st, tn = anim.state(m, t, True, 1.0)
        fr.append(render.render(m, tex, st, tn, cam, W=480, H=320, ss=2, **v).convert("P", palette=Image.ADAPTIVE, colors=255))
    fr[0].save(f"/home/claude/music/out/vorschau/{out}.gif", save_all=True, append_images=fr[1:], duration=125, loop=0)
