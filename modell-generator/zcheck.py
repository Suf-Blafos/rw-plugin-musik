"""Findet Stellen, die im Spiel flackern koennen (Z-Fighting): fast deckungsgleiche, gleich ausgerichtete Flaechen
mit weniger als MIN_GAP Abstand, die sich ueberlappen. Prueft nur ebene Flaechen mit Achsen-Normalen (der Grossteil)."""
import numpy as np

MIN_GAP = 0.004     # Meter (Modellmasse, vor Skalierung)


def check(mesh, min_gap=MIN_GAP):
    planes = {}      # (achse, vorzeichen) -> Liste (ebene, umin, umax, vmin, vmax, material, gruppe)
    for (g, m), tl in mesh.tris.items():
        for p, n, uv in tl:
            fn = np.cross(p[1] - p[0], p[2] - p[0])
            l = np.linalg.norm(fn)
            if l < 1e-12:
                continue
            fn /= l
            ax = int(np.argmax(np.abs(fn)))
            if abs(fn[ax]) < 0.999:
                continue
            if np.ptp(p[:, ax]) > 1e-5:
                continue
            o = [k for k in range(3) if k != ax]
            planes.setdefault((ax, int(np.sign(fn[ax]))), []).append(
                (p[0, ax], p[:, o[0]].min(), p[:, o[0]].max(), p[:, o[1]].min(), p[:, o[1]].max(), m, g))
    issues = {}
    for key, lst in planes.items():
        arr = np.array([x[:5] for x in lst])
        order = np.argsort(arr[:, 0])
        arr = arr[order]
        lst = [lst[i] for i in order]
        for i in range(len(lst)):
            j = i + 1
            while j < len(lst) and arr[j, 0] - arr[i, 0] < min_gap:
                d = arr[j, 0] - arr[i, 0]
                if d > 1e-6 or lst[i][5] != lst[j][5]:
                    ou = min(arr[i, 2], arr[j, 2]) - max(arr[i, 1], arr[j, 1])
                    ov = min(arr[i, 4], arr[j, 4]) - max(arr[i, 3], arr[j, 3])
                    if ou > 0.002 and ov > 0.002 and (lst[i][5] != lst[j][5] or d > 1e-6):
                        k = tuple(sorted([lst[i][5], lst[j][5]])) + ("xyz"[key[0]] + ("+" if key[1] > 0 else "-"),)
                        issues[k] = min(issues.get(k, 9), d)
                j += 1
    return issues


if __name__ == "__main__":
    import models
    for name, fn in models.MODELS.items():
        iss = check(fn())
        print(name, "->", "keine" if not iss else "")
        for k, d in sorted(iss.items(), key=lambda x: x[1]):
            print("   %-18s %-18s %s  Abstand %.1f mm" % (k[0], k[1], k[2], d * 1000))
