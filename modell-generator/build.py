import os, sys, math
from PIL import Image, ImageDraw, ImageFont
import textures, geo, models, render, anim

OUT = sys.argv[1] if len(sys.argv) > 1 else "/home/claude/music/out"
FRAMES = int(os.environ.get("FRAMES", "24"))
os.makedirs(OUT + "/models/textures", exist_ok=True)
os.makedirs(OUT + "/vorschau", exist_ok=True)
tex = textures.make_all(OUT + "/models/textures")
font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 20)
small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 15)
stills, gifs, info = [], [], []
VIEW = {"Stereoanlage alt": dict(pitch=30), "PA-Anlage": dict(pitch=22)}
for name, fn in models.MODELS.items():
    m = fn()
    geo.write_obj(m, name, OUT + "/models")
    lo, hi = m.bounds()
    # Kamera fest auf die ausgefahrene Form (Antenne), damit nichts aus dem Bild ragt
    s_full, _ = anim.state(m, 0, True, 1.0)
    import numpy as np
    allp = np.concatenate([np.stack([t[0] for t in v]) for v in s_full.values()]).reshape(-1, 3)
    cam = (allp.min(0), allp.max(0))
    size = hi - lo
    info.append((name, size))
    v = VIEW.get(name, {})
    st, tn = anim.state(m, 0.3, True, 1.0)
    im = render.render(m, tex, st, tn, cam, **v)
    im.save(OUT + f"/vorschau/{name}.png")
    stills.append((name, im))
    frames = []
    for f in range(FRAMES if FRAMES else 0):
        t = f / FRAMES * 3.0
        k = min(1.0, max(0.0, (t - 0.5) / 1.2))
        k = 0.5 - 0.5 * math.cos(k * math.pi)
        if name == "Radio alt":   # Antenne: eingefahren -> F -> faehrt aus -> bleibt
            st, tn = anim.state(m, t, t > 0.5, k)
        elif name == "Stereoanlage alt":   # Musik startet: Tonarm schwenkt ein, Teller dreht
            st, tn = anim.state(m, max(0.0, t - 0.5), t > 0.5, 1.0, k)
        else:
            st, tn = anim.state(m, t, True, 1.0)
        fr = render.render(m, tex, st, tn, cam, W=420, H=330, ss=2, **v)
        frames.append(fr)
    gifs.append((name, frames))
    print(f"{name}: {m.triangles()} Dreiecke, Groesse {size.round(2)} m = {(size * 2).round(2)} Bloecke, Gruppen {len(m.anim['groups'])}")

# Uebersicht (Standbild) und animierte Uebersicht
cw, ch = 600, 467
sheet = Image.new("RGB", (cw * 3, (ch + 40) * 2), (245, 246, 248))
d = ImageDraw.Draw(sheet)
for i, (name, im) in enumerate(stills):
    x, y = (i % 3) * cw, (i // 3) * (ch + 40)
    sheet.paste(im.resize((cw, ch), Image.LANCZOS), (x, y + 40))
    sz = dict(info)[name] * 2
    d.text((x + 14, y + 8), f"{i + 1}. {name}", fill=(30, 30, 40), font=font)
    d.text((x + 330, y + 12), f"{sz[0]:.1f} x {sz[1]:.1f} x {sz[2]:.1f} Bloecke", fill=(90, 90, 100), font=small)
sheet.save(OUT + "/vorschau/Uebersicht.png")
tw, th = 420, 330
out = []
for f in range(FRAMES):
    g = Image.new("RGB", (tw * 3, (th + 30) * 2), (245, 246, 248))
    dd = ImageDraw.Draw(g)
    for i, (name, frames) in enumerate(gifs):
        x, y = (i % 3) * tw, (i // 3) * (th + 30)
        g.paste(frames[f], (x, y + 30))
        dd.text((x + 10, y + 6), f"{i + 1}. {name}", fill=(30, 30, 40), font=small)
    out.append(g.convert("P", palette=Image.ADAPTIVE, colors=255))
if out: out[0].save(OUT + "/vorschau/Animationen.gif", save_all=True, append_images=out[1:], duration=125, loop=0)
for name, frames in gifs:
    fr = [x.convert("P", palette=Image.ADAPTIVE, colors=255) for x in frames]
    if fr: fr[0].save(OUT + f"/vorschau/{name} animiert.gif", save_all=True, append_images=fr[1:], duration=125, loop=0)
