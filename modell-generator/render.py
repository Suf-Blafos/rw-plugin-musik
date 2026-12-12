"""Kleiner Software-Renderer (Z-Puffer, Texturen, weiche Normalen, Glanzlicht) fuer Vorschaubilder."""
import math
import numpy as np
from PIL import Image
from geo import MATERIALS


def look_at(eye, target, up=(0, 1, 0)):
    eye, target, up = map(lambda v: np.array(v, float), (eye, target, up))
    f = target - eye; f /= np.linalg.norm(f)
    r = np.cross(f, up); r /= np.linalg.norm(r)
    u = np.cross(r, f)
    return eye, r, u, f


L1 = np.array([-0.45, 0.8, 0.55]); L1 /= np.linalg.norm(L1)
L2 = np.array([0.7, 0.3, 0.4]); L2 /= np.linalg.norm(L2)


def render(mesh, textures, tris=None, tint=None, cam=None, W=900, H=700, ss=2, yaw=-32, pitch=18, fov=30,
           bg=((0.93, 0.94, 0.96), (0.78, 0.80, 0.84)), fill=1.02):
    W2, H2 = W * ss, H * ss
    tris = tris or mesh.tris
    tint = tint or {}
    lo, hi = cam if cam else mesh.bounds()
    c = (lo + hi) / 2
    rad = np.linalg.norm(hi - lo) / 2
    dist = rad / math.sin(math.radians(fov / 2)) * fill
    yr, pr = math.radians(yaw), math.radians(pitch)
    eye = c + dist * np.array([math.sin(yr) * math.cos(pr), math.sin(pr), math.cos(yr) * math.cos(pr)])
    eye, R, U, F = look_at(eye, c)
    fpx = (H2 / 2) / math.tan(math.radians(fov / 2))
    yy = np.linspace(0, 1, H2)[:, None, None]
    img = (np.array(bg[0]) * (1 - yy) + np.array(bg[1]) * yy) * np.ones((H2, W2, 3))
    zbuf = np.full((H2, W2), np.inf)
    texarr = {k: np.asarray(v.convert("RGB"), np.float32) / 255 for k, v in textures.items()}

    for (gname, mname), tl in tris.items():
        texname, tile, glow, shine = MATERIALS[mname]
        tn = np.array(tint.get(mname, (1, 1, 1)), np.float32)
        T = texarr[texname]
        th, tw = T.shape[:2]
        P = np.stack([t[0] for t in tl]); N = np.stack([t[1] for t in tl]); UV = np.stack([t[2] for t in tl])
        rel = P - eye
        xc = rel @ R; yc = rel @ U; zc = rel @ F
        for i in range(len(tl)):
            z = zc[i]
            if np.any(z <= 0.01):
                continue
            fn = np.cross(P[i, 1] - P[i, 0], P[i, 2] - P[i, 0])
            if np.dot(fn, eye - P[i, 0]) < 0:
                continue
            sx = W2 / 2 + fpx * xc[i] / z
            sy = H2 / 2 - fpx * yc[i] / z
            x0, x1 = int(max(0, math.floor(sx.min()))), int(min(W2 - 1, math.ceil(sx.max())))
            y0, y1 = int(max(0, math.floor(sy.min()))), int(min(H2 - 1, math.ceil(sy.max())))
            if x1 < x0 or y1 < y0:
                continue
            area = (sx[1] - sx[0]) * (sy[2] - sy[0]) - (sx[2] - sx[0]) * (sy[1] - sy[0])
            if abs(area) < 1e-9:
                continue
            gy, gx = np.mgrid[y0:y1 + 1, x0:x1 + 1] + 0.5
            w0 = ((sx[1] - gx) * (sy[2] - gy) - (sx[2] - gx) * (sy[1] - gy)) / area
            w1 = ((sx[2] - gx) * (sy[0] - gy) - (sx[0] - gx) * (sy[2] - gy)) / area
            w2 = 1 - w0 - w1
            inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
            if not inside.any():
                continue
            a0, a1, a2 = w0 / z[0], w1 / z[1], w2 / z[2]
            depth = 1 / (a0 + a1 + a2)
            sub = zbuf[y0:y1 + 1, x0:x1 + 1]
            vis = inside & (depth < sub - 1e-5)
            if not vis.any():
                continue
            a0, a1, a2, dv = a0[vis], a1[vis], a2[vis], depth[vis]
            u = (a0 * UV[i, 0, 0] + a1 * UV[i, 1, 0] + a2 * UV[i, 2, 0]) * dv
            v = (a0 * UV[i, 0, 1] + a1 * UV[i, 1, 1] + a2 * UV[i, 2, 1]) * dv
            tx = (np.mod(u, 1.0) * (tw - 1)).astype(int)
            ty = ((1 - np.mod(v, 1.0)) * (th - 1)).astype(int)
            col = T[ty, tx] * tn
            if glow:
                out = col * 1.12
            else:
                nn = (a0[:, None] * N[i, 0] + a1[:, None] * N[i, 1] + a2[:, None] * N[i, 2])
                nn /= np.linalg.norm(nn, axis=1, keepdims=True) + 1e-9
                d1 = np.clip(nn @ L1, 0, None)
                d2 = np.clip(nn @ L2, 0, None)
                hemi = 0.5 + 0.5 * nn[:, 1]
                diff = 0.30 + 0.12 * hemi + 0.62 * d1 + 0.22 * d2
                hv = L1 - F; hv /= np.linalg.norm(hv)
                spec = shine * 0.55 * np.clip(nn @ hv, 0, None) ** (8 + shine * 80)
                rim = 0.08 * shine * (1 - np.abs(nn @ F)) ** 3
                out = col * diff[:, None] + (spec + rim)[:, None]
            sub[vis] = dv
            blk = img[y0:y1 + 1, x0:x1 + 1]
            blk[vis] = np.clip(out, 0, 1)
    im = Image.fromarray((img * 255).astype(np.uint8))
    return im.resize((W, H), Image.LANCZOS)
