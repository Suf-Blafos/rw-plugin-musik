"""Die fuenf Musik-Geraete (Entwurf 3: realistischer, abgerundet).
Vorne = +Z, Ursprung = Mitte unten, Meter (1 m = 2 Bloecke).
Animierte Teile liegen in eigenen Gruppen; die Beschreibung steht in <Name>.anim."""
import math
import random
import numpy as np
from geo import Mesh, mat, rounded_rect, NORMALS
import geo

# Materialien: name, Textur, Kachelgroesse (m) oder None, leuchtend, Glanz
mat("holz_nuss", "holz_nuss", 0.6, shine=0.35)
mat("holz_teak", "holz_teak", 0.5, shine=0.3)
mat("alu", "metall_061", 0.6, shine=0.6)               # Metal061B (ambientCG, CC0), gross aufgelegt
mat("alu_dunkel", "alu_dunkel", 0.5, shine=0.55)
mat("klavierlack", "kunststoff_schwarz", 0.5, shine=0.7)   # weniger Glanz: glaenzende Kanten flimmerten
mat("schwarz", "kunststoff_schwarz", 0.5, shine=0.35)
mat("sa_schalter", "metall_dunkel_glatt", None, shine=0.7)   # Kippschalter alte Stereoanlage: einfarbig dunkel (Kontrast zur Front)
mat("gummi", "kunststoff_schwarz", 0.5, shine=0.08)
mat("weiss", "kunststoff_weiss", 0.5, shine=0.7)
mat("tolex", "tolex_schwarz", 0.5, shine=0.08)
mat("lochblech", "gitter_lochblech", 0.12, shine=0.3)
mat("stoff_braun", "stoff_braun", 0.25, shine=0.0)
mat("stoff_gold", "stoff_gold", None, shine=0.05)
mat("stoff_gold_ruhig", "stoff_gold_ruhig", None, shine=0.05)
mat("membran", "membran_papier_schwarz", None, shine=0.15)
mat("membran_grau", "membran_papier_grau", None, shine=0.2)
mat("membran_alu", "membran_alu", None, shine=0.6)
mat("sicke", "kunststoff_schwarz", 0.5, shine=0.12)
mat("hochtoener", "hochtoener", None, shine=0.8)
mat("ring", "kunststoff_schwarz", 0.5, shine=0.6)
mat("ring_alu", "alu_gebuerstet", 0.3, shine=0.8)
mat("display_ziffern", "display_ziffern", None, glow=True)
mat("display_balken", "led_blau", None, glow=True)
mat("skala_radio", "skala_radio", None, glow=True)
mat("skala_receiver", "skala_receiver", None, glow=True)
mat("vu", "vu_meter", None, glow=True)
mat("vu_leer", "vu_leer", None, glow=True)
mat("platte", "schallplatte", None, shine=0.6)
mat("rauchglas", "rauchglas", None, shine=0.8)
mat("elfenbein", "elfenbein", 0.3, shine=0.6)
mat("chrom", "metall_061", 0.6, shine=0.75)            # Metal061B (ambientCG, CC0), gross aufgelegt
mat("led_gruen", "led_gruen", None, glow=True)
mat("led_blau", "led_blau", None, glow=True)
mat("led_rot", "led_rot", None, glow=True)
mat("pult_gruen", "led_gruen", None, glow=True)
mat("pult_gelb", "led_gelb", None, glow=True)
mat("pult_rot", "led_rot", None, glow=True)
mat("pult_lichtband", "licht_weiss", None, glow=True)
mat("radio_auge", "led_gruen", None, glow=True)
mat("skala_breit", "skala_breit", None, glow=True)
mat("messing", "gold_matt", 0.2, shine=0.3)              # Gold/Messing: Metal048C (ambientCG, CC0), matt
mat("stoff_fein", "stoff_fein", 0.12, shine=0.05)
mat("horn", "kunststoff_schwarz", 0.5, shine=0.45)
mat("lack_gruen", "lack_gruen", 0.4, shine=0.3)
mat("bildschirm_modern", "display_modern", None, glow=True)
mat("lcd", "lcd_leer", None, glow=True)
mat("knopf_rot", "led_rot", None, glow=True)
mat("knopf_gruen", "led_gruen", None, glow=True)
mat("knopf_gelb", "led_gelb", None, glow=True)
mat("knopf_blau", "led_blau", None, glow=True)
mat("vu_tafel", "vu_leer", None, glow=True)              # Skala ohne Zeiger: Zeiger sind bewegliche Teile
mat("punkt", "licht_weiss", None, glow=True)
mat("jb_licht", "licht_weiss", None, glow=True)
mat("jb_karte", "karte_leer", None, glow=True)
mat("holz_schwarz", "holz_schwarz", 0.7, shine=0.12)
mat("ls_led", "led_blau", None, glow=True)
mat("su_lack", "spieluhr_lack", 0.19, shine=0.35)
mat("su_samt", "samt_rot", 0.2, shine=0.05)
mat("su_spiegel", "spiegel", None, shine=0.9)
mat("su_tuell", "tuell", 0.05, shine=0.1)
mat("su_trikot", "trikot", 0.05, shine=0.25)
mat("su_gold", "gold_matt", 0.12, shine=0.3)              # Gold Spieluhr: Metal048C, matt
mat("og_gold", "gold_matt", 0.4, shine=0.3)                # dasselbe Gold, groesser aufgelegt fuer die Orgel
mat("su_haut", "haut", None, shine=0.15)
mat("su_holz", "su_holz", 0.25, shine=0.6)          # Wood007 fast schwarz (ambientCG, CC0), Spieluhr
mat("og_holz7", "su_holz", 0.9, shine=0.5)          # dasselbe Holz, groesser aufgelegt fuer die Orgel Schwarz/Gold
for _k in ("front", "seite", "lidfront", "lidseite", "deckel"):
    mat("su_ia_" + _k, "su_ia_" + _k, None, shine=0.6)
mat("su_tutu", "su_tutu", None, shine=0.15)
mat("su_mieder", "su_mieder", None, shine=0.45)
mat("su_strumpf", "su_strumpf", None, shine=0.2)
mat("su_schuh", "su_schuh", None, shine=0.55)
mat("su_haar", "su_haar", None, shine=0.35)
mat("su_walze", "su_walze", None, shine=0.7)
mat("su_stahl", "chrom", 0.05, shine=0.8)
mat("su_hautd", "su_haut_dunkel", None, shine=0.3)
mat("og_holz", "orgel_holz", 0.9, shine=0.25)
mat("og_zinn", "orgel_zinn", 0.25, shine=0.45)
mat("og_arkade", "orgel_arkade", None, shine=0.2)
mat("og_tasten", "orgel_tastatur", None, shine=0.4)
mat("og_elfenbein", "elfenbein", None, shine=0.4)
mat("og_messing", "gold_matt", 0.2, shine=0.3)
mat("og_kerze", "kunststoff_weiss", None, shine=0.15)
mat("og_flamme1", "flamme", None, glow=True)
mat("og_flamme2", "flamme", None, glow=True)
mat("og_noten", "notenblatt", None, shine=0.05)
mat("ko_zinn", "orgel_zinn_hell", 0.45, shine=0.8)     # Prospektpfeifen: einfarbig helles Metall mit Glanz (ohne Struktur)
mat("ko_labium", "orgel_labium", None, shine=0.85)
mat("og_lampe", "flamme", None, glow=True)
mat("ko_taste", "elfenbein", None, shine=0.45)
mat("ko_obertaste", "kunststoff_schwarz", None, shine=0.6)
mat("ko_tasten", "orgel_tastatur_barock", None, shine=0.5)
for _k in ("seite", "fries", "knie"):
    mat("og_ia_" + _k, "og_ia_" + _k, None, shine=0.6)
mat("og_schleier", "og_schleier", None, shine=0.5)
mat("og_buch", "notenbuch", None, shine=0.25)
mat("og_buchleder", "notenbuch_leder", None, shine=0.25)
mat("og_papier", "papierkante", None, shine=0.05)
mat("kl_holz", "kl_holz", 1.0, shine=0.45)
mat("og_kl_holz", "kl_holz", 1.6, shine=0.45)            # Mahagoni der Orgel Holz, groesser aufgelegt
mat("kappe_blau", "kappe_blau", None, shine=0.5)        # farbige Reglerkappen (Mischpult)
mat("kappe_gelb", "kappe_gelb", None, shine=0.5)
mat("pa_typenschild", "pa_typenschild", None, shine=0.5)   # "RW-Soundpult V <Plugin-Version>" (textures.PLUGIN_VERSION)
mat("loch_schwarz", "loch_schwarz", None, shine=0.0)    # tiefes Schwarz ohne Struktur (Bassreflex-Oeffnung)
mat("st_holz", "kl_holz", 0.8, shine=0.45)               # Mahagoni (Wood027) wie die Orgel Holz: Stereoanlage, Mischpult
mat("kl_holz_hell", "kl_holz_hell", 0.7, shine=0.5)
mat("kl_ia_knie", "kl_ia_knie", None, shine=0.4)
mat("kl_schleier", "kl_schleier", None, shine=0.4)
mat("wz_holz", "kl_holz", 0.6, shine=0.45)            # Holztextur Wood027 (ambientCG, CC0) fuer Jukebox & Co.
mat("w7_holz", "w7_holz", 0.55, shine=0.4)           # Holztextur Wood007 (ambientCG, CC0), gross aufgelegt
mat("og_dunkel", "kunststoff_schwarz", None, shine=0.05)
mat("su_lippe", "su_lippe", None, shine=0.3)
mat("su_dunkel", "kunststoff_schwarz", None, shine=0.1)
mat("blech_rost", "blech_rost", 0.45, shine=0.25)
mat("blech_innen", "blech_rost", 0.35, shine=0.2)
mat("rost", "rost_eisen", 0.3, shine=0.15)
mat("kontroll_rot", "led_rot", None, glow=True)
mat("bildschirm_tv", "tv_leer", None, glow=True)
mat("tv_led_gruen", "led_gruen", None, glow=True)
mat("tv_led_blau", "led_blau", None, glow=True)

Z = (0, 0, 1)
Y = (0, 1, 0)


def feet(m, xs, zs, y=0.0, r=0.014, h=0.012, mm="gummi"):
    for x in xs:
        for z in zs:
            m.cyl_axis([x, y, z], Y, r, h, mm, mm, seg=16, fillet=r * 0.4)


# ----------------------------------------------------------------------
mat("st_silber", "kunststoff_weiss", 0.6, shine=0.1)     # Stereoanlage: Tasten/Schublade, mattes Silbergrau ohne Koernung


def stereo_modern():
    m = Mesh()
    W, H, D = 0.30, 0.29, 0.27
    yb = 0.012
    feet(m, (-0.11, 0.11), (-0.09, 0.09))
    m.rbox(0, yb, -0.004, W, H, D - 0.008, 0.022, "alu_dunkel", seg=3)
    zf = D / 2 - 0.008                                   # Vorderseite des Gehaeuses
    # Frontplatte (Klavierlack, 2 cm dick) mit Fenster fuer die Anzeige
    pw, ph, pz = W - 0.006, H - 0.006, 0.02
    py0 = yb + 0.003
    wx0, wx1, wy0, wy1 = -0.105, 0.105, yb + 0.212, yb + 0.262
    zc = zf - 0.002 + pz / 2
    m.rbox(0, py0, zc, pw, wy0 - py0, pz, 0.002, "klavierlack", seg=1)
    m.rbox(0, wy1, zc, pw, py0 + ph - wy1, pz, 0.002, "klavierlack", seg=1)
    m.rbox((-pw / 2 + wx0) / 2, wy0 - 0.004, zc, wx0 + pw / 2, wy1 - wy0 + 0.008, pz, 0.002, "klavierlack", seg=1)
    m.rbox((pw / 2 + wx1) / 2, wy0 - 0.004, zc, pw / 2 - wx1, wy1 - wy0 + 0.008, pz, 0.002, "klavierlack", seg=1)
    zfront = zf - 0.002 + pz
    m.panel(0, (wy0 + wy1) / 2, zf + 0.006, wx1 - wx0, wy1 - wy0, "display_ziffern")      # 6 mm vor dem Gehaeuse
    hb = wy1 - wy0 - 0.008
    for i in range(14):
        x = -0.02 + i * 0.0085
        with m.group(f"balken_{i + 1}", type="bar", axis=[0, 1, 0], travel=-hb, rate=6.0, trigger="play"):
            m.rbox(x, wy0 + 0.004, zf + 0.0115, 0.006, hb, 0.002, 0.0005, "display_balken", seg=1)   # 5 mm hinter der Front
    # CD-Schublade: eine geschlossene, matte Flaeche (der 3 mm schmale schwarze Schlitz zerfiel beim Bewegen in Striche)
    m.rbox(0, yb + 0.180, zfront + 0.001, 0.20, 0.016, 0.012, 0.001, "st_silber", seg=1)
    kx, ky = 0.075, yb + 0.095
    m.lathe([kx, ky, zfront], Z, [(0.047, 0.0), (0.047, 0.004), (0.044, 0.006), (0.042, 0.002)], "led_blau", seg=40)
    m.knob([kx, ky, zfront], Z, 0.040, 0.026, "alu", cap="ring_alu", fillet=0.008, seg=40)
    for i in range(4):
        m.rbox(-0.105 + i * 0.03, yb + 0.12, zfront, 0.022, 0.014, 0.012, 0.001, "st_silber", seg=1)
    m.rbox(-0.06, yb + 0.07, zfront, 0.10, 0.014, 0.012, 0.001, "st_silber", seg=1)
    m.anim["matprops"] = {"st_silber": {"metallic": 0.0, "smooth": 0.12, "color": [0.80, 0.80, 0.82]}}
    m.dome([-0.115, yb + 0.04, zfront], Z, 0.004, 0.002, "led_blau", seg=12)
    m.material_anim("led_blau", type="steady", min=0.35, max=1.0, trigger="play")   # leuchtet einfach (spart Log/Netzwerk)
    for sx in (-0.30, 0.30):
        feet(m, (sx - 0.07, sx + 0.07), (-0.08, 0.08))
        m.rbox(sx, yb, -0.01, 0.20, 0.32, 0.23, 0.016, "holz_nuss", seg=3)
        m.rbox(sx, yb + 0.004, 0.107, 0.19, 0.312, 0.016, 0.002, "klavierlack", seg=1)   # 10 mm vor dem Holz; fast eckig (runde Glanzkante flimmerte)
        fz = 0.115
        m.driver(sx, yb + 0.115, fz, 0.066, "membran_grau", "sicke", cap="membran_alu", ring="ring_alu")
        m.tweeter(sx, yb + 0.255, fz, 0.016, ring="ring_alu")
        m.lathe([sx, yb + 0.032, fz], Z, [(0.016, 0), (0.016, 0.006), (0.0125, 0.006), (0.012, 0.0)], "ring", seg=24)
        m.disc(sx, yb + 0.032, fz + 0.005, 0.0122, "gummi", 24)
    m.anim["colliders"] = [[0, 0.155, 0, 0.30, 0.31, 0.28], [-0.30, 0.17, 0, 0.20, 0.34, 0.25], [0.30, 0.17, 0, 0.20, 0.34, 0.25]]
    return m


# ----------------------------------------------------------------------
def horn(m, cx, cy, z, mw, mh, tw, th, depth, frame=0.018):
    """Hochton-Horn: Rahmen und vier schraege Innenwaende vom Mund (vorn) zum Hals."""
    zf = z + depth
    for (x, y, w, h) in ((cx, cy + mh / 2, mw + 2 * frame, frame), (cx, cy - mh / 2 - frame, mw + 2 * frame, frame),
                         (cx - mw / 2 - frame / 2, cy - mh / 2, frame, mh), (cx + mw / 2 + frame / 2, cy - mh / 2, frame, mh)):
        m.rbox(x, y, z + depth / 2, w, h, depth, 0.004, "horn", seg=1)
    zt = z + 0.006
    A = [(cx - mw / 2, cy - mh / 2, zf), (cx + mw / 2, cy - mh / 2, zf), (cx + mw / 2, cy + mh / 2, zf), (cx - mw / 2, cy + mh / 2, zf)]
    B = [(cx - tw / 2, cy - th / 2, zt), (cx + tw / 2, cy - th / 2, zt), (cx + tw / 2, cy + th / 2, zt), (cx - tw / 2, cy + th / 2, zt)]
    for i in range(4):
        j = (i + 1) % 4
        m.quad_raw("horn", A[i], A[j], B[j], B[i])
    m.panel(cx, cy, zt + 0.0005, tw, th, "gummi")


def wanddisplay():
    """Modernes Wand-Display: Rueckseite an der Wand (z = 0), Mitte auf Hoehe 0. Zeigt Titel und Interpret."""
    m = Mesh()
    W, H, D = 0.82, 0.50, 0.03
    m.rbox(0, -H / 2, D / 2, W, H, D, 0.0012, "alu_dunkel", front="klavierlack", seg=1)   # fast eckig: runde Glanzkante flimmerte als helle Linie
    sw, sh, scy = 0.76, 0.40, 0.012
    zs = D + 0.006
    m.panel(0, scy, zs, sw, sh, "bildschirm_modern")
    m.material_anim("bildschirm_modern", type="display", style="modern", w=sw, h=sh,
                    bar=[-0.30, -0.150, 0.60], trigger="play")
    # Status-LED und kleine Tasten unten im Rahmen
    m.dome([0.37, -0.228, D], Z, 0.004, 0.002, "led_blau", seg=12)
    for i, x in enumerate((-0.06, 0.0, 0.06)):
        m.rbox(x, -0.235, D + 0.003, 0.03, 0.008, 0.006, 0.003, "alu", seg=1)
    m.material_anim("led_blau", type="steady", min=0.35, max=1.0, trigger="play")   # leuchtet einfach (spart Log/Netzwerk)
    m.anim["wall"] = True
    m.anim["colliders"] = [[0, 0, D / 2, W, H, D + 0.02]]
    return m


def schalttafel():
    """Altmodische Schalttafel fuer die Wand: LCD mit Laufschrift, VU-Meter, beleuchtete Knoepfe, Lautsprecher."""
    m = Mesh()
    W, H, D = 0.90, 0.62, 0.05
    m.rbox(0, -H / 2, D / 2, W, H, D, 0.01, "lack_gruen", seg=2)
    zf = D
    # Messingrahmen
    for (x, y, w, h) in ((0, H / 2 - 0.02, W, 0.02), (0, -H / 2, W, 0.02), (-W / 2 + 0.01, -H / 2 + 0.02, 0.02, H - 0.04),
                         (W / 2 - 0.01, -H / 2 + 0.02, 0.02, H - 0.04)):
        m.rbox(x, y, zf + 0.005, w, h, 0.01, 0.004, "messing", seg=2)
    # Nieten
    for x in (-0.41, -0.14, 0.14, 0.41):
        for y in (0.28, -0.28):
            m.dome([x, y, zf + 0.010], Z, 0.006, 0.004, "chrom", seg=12)
    # LCD-Fenster oben (Laufschrift), schwarzer Rahmen
    lw, lh, lx, ly = 0.46, 0.075, -0.13, 0.19
    m.panel(lx, ly, zf + 0.006, lw, lh, "lcd")
    m.material_anim("lcd", type="display", style="lcd", w=lw, h=lh, chars=20, trigger="play")
    fr = 0.016
    for (x, y, w, h) in ((lx, ly + lh / 2, lw + 2 * fr, fr), (lx, ly - lh / 2 - fr, lw + 2 * fr, fr),
                         (lx - lw / 2 - fr / 2, ly - lh / 2, fr, lh), (lx + lw / 2 + fr / 2, ly - lh / 2, fr, lh)):
        m.rbox(x, y, zf + 0.007, w, h, 0.014, 0.004, "schwarz", seg=2)
    # Zwei VU-Meter mit Chromrahmen
    for k, vx in enumerate((-0.27, -0.06)):
        m.rbox(vx, -0.02, zf + 0.002, 0.17, 0.12, 0.008, 0.006, "chrom", seg=2)
        m.panel(vx, 0.04, zf + 0.011, 0.15, 0.10, "vu_tafel")
        # beweglicher Zeiger wie bei der alten Stereoanlage (Skala ist 12 % breiter gezogen -> etwas groesserer Winkel)
        ph = 0.10
        pvy = 0.04 - 0.65 * ph
        rest = math.degrees(math.atan(1.125 * math.tan(0.75)))
        with m.group(f"zeiger_{k}", type="needle", axis=[0, 0, 1], pivot=[vx, pvy, zf + 0.015], angle=-2 * rest, trigger="play"):
            with m.xform((0, 0, 1), rest, pivot=(vx, pvy, zf + 0.015)):
                m.rbox(vx, pvy + 0.36 * ph, zf + 0.015, 0.0022, 0.58 * ph, 0.0015, 0.0005, "schwarz", seg=1)
    m.material_anim("vu_tafel", type="steady", min=0.4, max=1.0, trigger="play")
    # Beleuchtete Drucktasten
    cols = ["knopf_rot", "knopf_gruen", "knopf_gelb", "knopf_blau", "knopf_gelb", "knopf_gruen"]
    for i, mm in enumerate(cols):
        x = -0.34 + i * 0.065
        m.lathe([x, -0.17, zf], Z, [(0.024, 0), (0.024, 0.008), (0.021, 0.011), (0.017, 0.010), (0.017, 0.0)], "chrom", seg=28)
        m.dome([x, -0.17, zf + 0.004], Z, 0.017, 0.016, mm, seg=24)
    for mm in ("knopf_rot", "knopf_gruen", "knopf_gelb", "knopf_blau"):
        m.material_anim(mm, type="steady", min=0.3, max=1.0, trigger="play")
    # Kippschalter und zwei Bakelit-Drehknoepfe
    for i in range(3):
        x = -0.34 + i * 0.06
        m.cyl_axis([x, -0.25, zf], Z, 0.009, 0.006, "chrom", "chrom", seg=16)
        with m.xform((1, 0, 0), -22, pivot=(x, -0.25, zf)):
            m.cyl_axis([x, -0.25, zf], Z, 0.003, 0.024, "chrom", "chrom", seg=10, fillet=0.0015)
    for kx in (-0.10, 0.03):
        m.knob([kx, -0.25, zf], Z, 0.028, 0.026, "schwarz", cap="chrom", fillet=0.007, seg=32)
    # Lautsprecher rechts: Stoff mit Messingrahmen
    sx, sy, sw, sh = 0.27, -0.02, 0.26, 0.42
    m.panel(sx, sy, zf + 0.006, sw, sh, "stoff_braun")
    for (x, y, w, h) in ((sx, sy + sh / 2, sw + 0.02, 0.01), (sx, sy - sh / 2 - 0.01, sw + 0.02, 0.01),
                         (sx - sw / 2 - 0.005, sy - sh / 2, 0.01, sh), (sx + sw / 2 + 0.005, sy - sh / 2, 0.01, sh)):
        m.rbox(x, y, zf + 0.006, w, h, 0.012, 0.003, "messing", seg=2)
    m.anim["wall"] = True
    m.anim["colliders"] = [[0, 0, D / 2, W, H, D + 0.03]]
    return m


LICHT = ["jb_licht"] * 10                  # ein einziges Leuchtteil: ganzer Bogen eine Farbe (spart Netzwerk/Log)
mat("jb_glas", "glas", None, shine=0.95, alpha=0.16)
mat("jb_innen", "licht_weiss", None, glow=True)
mat("jb_hinten", "metall_061", 0.6, shine=0.6)            # Rueckwand des Plattenregals: Metal061B
mat("jb_licht", "licht_voll", None, glow=True)    # gleichmaessig weiss: Farbe kommt aus der Animation


def jukebox():
    """Altmodische Jukebox (50er-Stil, ohne Markenzeichen). Beim Titelwechsel laeuft ein Plattenwechsel ab:
    Tonarm schwenkt weg, Platte faehrt ins Magazin, Magazin dreht weiter, neue Platte kommt, Tonarm setzt auf."""
    m = Mesh()
    W, D = 0.90, 0.60
    zb, zf = -D / 2, D / 2
    # Unterteil (Lautsprecher) und Fuesse
    for fx in (-0.38, 0.38):
        for fz in (-0.24, 0.24):
            m.cyl_axis([fx, 0, fz], Y, 0.03, 0.03, "chrom", "chrom", seg=16, fillet=0.008)
    m.rbox(0, 0.03, 0, W, 0.72, D, 0.03, "holz_nuss", seg=3)
    # Lautsprecherfeld: Stoff, davor senkrechte Chromstaebe, Chromrahmen
    gx, gy, gw, gh = 0.0, 0.40, 0.62, 0.42
    # Statt Stoff und Leisten: zurueckgesetzte dunkle Schallwand mit drei Lautsprechern (Tief-, Mittel-, Hochtoener)
    # hinter dem Chromrahmen. Tief- und Mitteltoener pumpen bei Musik.
    zsw = zf + 0.003          # (eigener Name: "zb" ist in dieser Funktion die Rueckwand!)
    m.panel(gx, gy, zsw, gw, gh, "tolex")
    m.driver(gx - 0.13, gy - 0.01, zsw, 0.135, "membran", "sicke", cap="membran", ring="ring_alu", pump={"name": "jb_tief", "type": "pump", "axis": [0, 0, 1], "travel": 0.004, "rate": 1.7, "trigger": "play"})
    m.driver(gx + 0.165, gy + 0.08, zsw, 0.075, "membran", "sicke", cap="membran_alu", ring="ring_alu", pump={"name": "jb_mittel", "type": "pump", "axis": [0, 0, 1], "travel": 0.002, "rate": 2.3, "trigger": "play"})
    m.tweeter(gx + 0.165, gy - 0.12, zsw, 0.026, ring="ring_alu")
    for (x, y, w, h) in ((0, gy + gh / 2 - 0.008, gw + 0.04, 0.024), (0, gy - gh / 2 - 0.016, gw + 0.04, 0.024),
                         (-gw / 2 - 0.008, gy - gh / 2 - 0.014, 0.024, gh + 0.028), (gw / 2 + 0.008, gy - gh / 2 - 0.014, 0.024, gh + 0.028)):
        # Seitenteile 2 mm kuerzer und 1.5 mm flacher: in den Ecken keine deckungsgleichen Flaechen (sonst Flackern)
        d_ = 0.022 if h < 0.1 else 0.019
        m.rbox(x, y, zf + 0.003 + d_ / 2, w, h, d_, 0.006, "chrom", seg=2)
    # Muenzeinwurf-Platte
    m.rbox(0, 0.10, zf + 0.004, 0.16, 0.08, 0.008, 0.006, "chrom", seg=2)
    m.rbox(0, 0.14, zf + 0.012, 0.06, 0.006, 0.004, 0.002, "schwarz", seg=1)
    # Seitliche Leuchtsaeulen vorn (Farbwechsel)
    NL = len(LICHT)
    for k, sx in enumerate((-W / 2 + 0.02, W / 2 - 0.02)):
        lm = LICHT[0] if k == 0 else LICHT[-1]
        m.cyl_axis([sx, 0.08, zf + 0.004], Y, 0.022, 0.62, lm, lm, seg=20)
    # Tasten- und Titelleiste
    m.rbox(0, 0.75, 0.0, W - 0.04, 0.10, D - 0.02, 0.02, "chrom", seg=2)
    m.panel(0, 0.80, zf - 0.01 + 0.006, 0.42, 0.06, "jb_karte")
    m.material_anim("jb_karte", type="display", style="card", w=0.42, h=0.06, trigger="play")
    for i in range(4):
        for sgn in (-1, 1):
            x = sgn * (0.25 + i * 0.045)
            m.rbox(x, 0.775, zf - 0.01 + 0.012, 0.032, 0.05, 0.024, 0.008, "elfenbein", seg=2)
    # Oberteil: Rueckwand, Seitensaeulen, Boden, Bogen (Holz), Lichtbogen, Chrombogen
    yb, top = 0.85, 1.62
    r_arch = W / 2
    yc = top - r_arch                       # Mittelpunkt des Bogens
    prof = [(-r_arch, yb), (r_arch, yb)]           # Rueckwand: genau der Umriss von Saeulen und Bogen
    for i in range(41):
        t = math.radians(180 * i / 40)
        prof.append((r_arch * math.cos(t), yc + r_arch * math.sin(t)))
    m.extrude_front(prof, zb, zb + 0.025, "holz_nuss", "holz_nuss", "holz_nuss")
    m.rbox(0, yb + 0.006, -0.02, W - 0.1, 0.02, D - 0.1, 0.005, "alu_dunkel", seg=1)              # Boden
    for sx in (-1, 1):
        m.rbox(sx * (r_arch - 0.045), yb, 0.0, 0.09, yc - yb, 0.56, 0.01, "holz_nuss", seg=2)
    # Holzbogen mit eingelegtem Leuchtband und Chromkanten
    ro, ri = r_arch, r_arch - 0.09
    m.arch_band(0, yc, ri, ro, -0.28, 0.28, "holz_nuss")
    NA = NL - 2                             # Bogenabschnitte (Saeulen bekommen den ersten/letzten)
    for k in range(NA):
        a0 = 180 - 180 * k / NA
        m.arch_band(0, yc, ri + 0.02, ro - 0.025, 0.28, 0.292, LICHT[k + 1], a0=a0 - 180 / NA, a1=a0, seg=6)
    m.arch_band(0, yc, ri + 0.005, ri + 0.015, 0.28, 0.296, "chrom")
    m.arch_band(0, yc, ro - 0.02, ro - 0.01, 0.28, 0.296, "chrom")
    for sx in (-1, 1):                      # Leuchtband und Chromkanten auch an den Saeulen
        xo = sx * (ro - 0.0425)
        m.rbox(xo, yb + 0.03, 0.286, 0.04, yc - yb - 0.03, 0.012, 0.002, LICHT[0] if sx < 0 else LICHT[-1], seg=1)
        for xr in (ri + 0.01, ro - 0.015):
            m.rbox(sx * xr, yb + 0.03, 0.288, 0.01, yc - yb - 0.03, 0.016, 0.003, "chrom", seg=1)
    # ganzer Bogen und Saeulen in einer Farbe: 10 s halten, 3 s weich in die naechste ueberblenden
    m.material_anim("jb_licht", type="colorcycle", period=12.0, phase=0.0, trigger="play", gain=1.6, hold=10.0, fade=3.0,
                    colors=[[1, 0.0, 0.08], [1, 0.45, 0.0], [1, 0.9, 0.0], [0.15, 1, 0.1], [0.0, 0.85, 1],
                            [0.15, 0.25, 1], [0.7, 0.0, 1], [1, 0.0, 0.6]])
    # ---------------- Plattenwechsler: Regal hinten, Portalarm oben, Teller vorn ----------------
    R = 0.0875                               # Single (17,5 cm), ueberall gleich gross
    py, pz = yb + 0.05, 0.10                 # Teller
    yrec = py + 0.016                        # Mitte der Platte auf dem Teller
    d = 0.016                                # Gelenk: so weit vor der Plattenmitte (in Richtung der Plattennormale)
    JT = [0.0, yrec + d, pz]                 # Gelenk in Ruhe (ueber der Plattenmitte)
    m.lathe([0, yb + 0.02, pz], Y, [(0.0, 0.0), (0.025, 0.0), (0.025, 0.03), (0.0, 0.03)], "alu_dunkel", seg=20)
    with m.group("jb_teller", type="rotate", axis=[0, 1, 0], pivot=[0, py, pz], deg_per_s=200, trigger="play"):
        m.lathe([0, py, pz], Y, [(0.0, 0.0), (0.095, 0.0), (0.095, 0.006), (0.091, 0.008), (0.0, 0.008)], "alu", seg=40)
    # Die Platte: dreht sich auf dem Teller; beim Wechsel traegt sie der Arm (Drehpunkt = Gelenk)
    with m.group("jb_platte", type="rotate", axis=[0, 1, 0], pivot=JT, deg_per_s=200, trigger="play", changer=True):
        m.lathe([0, yrec - 0.003, pz], Y, [(R, 0.0), (R, 0.003), (0.0, 0.003)], ["schwarz", "platte"], seg=40, decal=R)
        m.lathe([0, yrec + 0.003, pz], (0, -1, 0), [(R, 0.0), (R, 0.003), (0.0, 0.003)], ["schwarz", "platte"], seg=40, decal=R)   # Unterseite
        m.dome([0.016, yrec + 0.003, pz], Y, 0.005, 0.002, "weiss", seg=12)      # Punkt auf dem Etikett
    # Drehkopf am Arm: Stift durch das Mittelloch zum Gelenk, dreht die Platte zwischen flach und hochkant
    with m.group("jb_kopf", type="changer", axis=[0, 0, 1], pivot=JT, trigger="play", changer=True):
        m.cyl_axis([0, yrec + 0.003, pz], Y, 0.0035, d - 0.003, "chrom", "chrom", seg=10)
        m.cyl_axis([0, JT[1] - 0.006, pz], Y, 0.009, 0.012, "alu_dunkel", "alu_dunkel", seg=16, fillet=0.003)
    # Tonarm rechts hinten
    ax_, az_, L = 0.12, 0.02, 0.135
    m.cyl_axis([ax_, yb + 0.02, az_], Y, 0.02, 0.07, "chrom", "chrom", seg=20, fillet=0.004)
    with m.group("jb_arm", type="swing", axis=[0, 1, 0], pivot=[ax_, yb + 0.08, az_], angle=-43, duration=0.7, trigger="play",
                 seq=[[0.0, 0.7, 0.0, 0], [6.8, 0.7, 0.0, -43]]):
        ah = yb + 0.098
        m.cyl_axis([ax_, ah - 0.012, az_], Y, 0.011, 0.022, "chrom", "chrom", seg=16, fillet=0.004)
        m.cyl_axis([ax_, ah, az_ - 0.04], Z, 0.012, 0.022, "schwarz", "schwarz", seg=16, fillet=0.004)
        m.cyl_axis([ax_, ah, az_ - 0.018], Z, 0.0045, L + 0.018, "chrom", "chrom", seg=10)
        m.rbox(ax_, yb + 0.074, az_ + L - 0.008, 0.018, ah - yb - 0.074 - 0.001, 0.026, 0.004, "schwarz", seg=1)
    # Plattenregal: 16 Singles hochkant nebeneinander, schmale Seite nach vorn
    NS, sp = 16, 0.034
    sxs = [(-(NS - 1) / 2 + i) * sp for i in range(NS)]
    zs, ys = -0.165, yb + 0.1265             # Mitte der Platten im Regal
    m.rbox(0, yb + 0.026, zs, NS * sp + 0.04, 0.008, 0.2, 0.003, "alu_dunkel", seg=1)              # Bodenblech
    for sx in (-1, 1):
        m.rbox(sx * (NS * sp / 2 + 0.012), yb + 0.030, zs, 0.008, 0.126, 0.19, 0.003, "chrom", seg=1)  # Wangen
    for zz in (zs - 0.07, zs + 0.07):
        m.cyl_axis([-(NS * sp / 2 + 0.012), yb + 0.05, zz], (1, 0, 0), 0.003, NS * sp + 0.024, "chrom", "chrom", seg=8)
    for i, sx in enumerate(sxs):
        with m.group(f"jb_r{i}", type="carrier", axis=[0, 1, 0], pivot=[0, 0, 0], trigger="play"):
            m.lathe([sx - 0.003, ys, zs], (1, 0, 0), [(R, 0.0), (R, 0.003), (0.0, 0.003)], ["schwarz", "platte"], seg=32, decal=R)
            m.lathe([sx + 0.003, ys, zs], (-1, 0, 0), [(R, 0.0), (R, 0.003), (0.0, 0.003)], ["schwarz", "platte"], seg=32, decal=R)
    # Portal: zwei feste Schienen links/rechts (laengs), Bruecke (faehrt vor/zurueck), Wagen (faehrt seitlich),
    # Huelse am Wagen, Teleskopstange bis zum Gelenk
    yg = yb + 0.43
    for sx in (-0.33, 0.33):
        m.cyl_axis([sx, yg, -0.274], Z, 0.005, 0.274 + 0.245, "chrom", "chrom", seg=10)
    with m.group("jb_bruecke", type="carrier", axis=[0, 1, 0], pivot=[0, 0, 0], trigger="play", changer=True):
        m.rbox(0, yg - 0.008, pz, 0.66, 0.016, 0.022, 0.004, "alu_dunkel", seg=1)
        for sx in (-0.33, 0.33):
            m.rbox(sx, yg - 0.012, pz, 0.02, 0.024, 0.03, 0.005, "schwarz", seg=1)
    with m.group("jb_wagen", type="carrier", axis=[0, 1, 0], pivot=[0, 0, 0], trigger="play", changer=True):
        m.rbox(0, yg - 0.016, pz, 0.04, 0.032, 0.04, 0.006, "chrom", seg=2)
        m.cyl_axis([0, yb + 0.28, pz], Y, 0.007, yg - 0.016 - yb - 0.28 + 0.002, "alu", "alu", seg=12)   # Huelse
    with m.group("jb_stange", type="carrier", axis=[0, 1, 0], pivot=[0, 0, 0], trigger="play", changer=True):
        m.cyl_axis([0, JT[1], pz], Y, 0.0042, 0.22, "chrom", "chrom", seg=10)
    m.anim["changer"] = {
        "joint": JT, "carry_y": yb + 0.33, "slot_y": ys, "slot_z": zs, "slot_x": [x + d for x in sxs],
        "flip_axis": [0, 0, 1], "flip": -90, "hide": [0, -0.32, 0], "start_slot": NS // 2,
        "record": "jb_platte", "head": "jb_kopf", "rod": "jb_stange", "carriage": "jb_wagen", "beam": "jb_bruecke",
        "slot_prefix": "jb_r"}
    # Dezente Innenbeleuchtung: Lichtleiste unter dem Bogen + Lichtquelle im Spiel
    m.arch_band(0, yc, ri - 0.010, ri + 0.004, 0.17, 0.24, "jb_innen", a0=15, a1=165, seg=30)
    m.material_anim("jb_innen", type="steady", min=0.15, max=0.6, trigger="play")
    # Leuchtwand hinter dem Regal: die Platten stehen als Silhouetten davor
    m.rbox(0, yb + 0.04, -0.268, 0.60, 0.21, 0.004, 0.002, "jb_hinten", seg=1)
    # Spot unterhalb der Portalbruecke, vorne, schraeg nach hinten unten: Teller und Regal
    m.anim["lights"] = [{"type": "spot", "pos": [0.0, yb + 0.39, 0.24], "dir": [0.0, -0.75, -0.66], "angle": 125,
                         "color": [1.0, 0.84, 0.6], "intensity": 130, "range": 1.0, "shadows": True}]
    m.anim["changeDelay"] = 7.5
    m.anim["colliders"] = [[0, 0.81, 0, 0.90, 1.62, 0.62]]
    return m


def pa_anlage():
    m = Mesh()
    for sx in (-1.15, 1.15):
        # Lautsprecher zeigen nach hinten zum Publikum; der DJ steht vorne am Mischpult
        with m.xform((0, 1, 0), 180, pivot=(sx, 0, 0)):
            # Subwoofer: 15-Zoll-Chassis offen, zwei Bassreflex-Oeffnungen, Metallecken, Griffmulden
            m.rbox(sx, 0.0, 0, 0.56, 0.62, 0.62, 0.028, "tolex", seg=3)
            m.driver(sx, 0.35, 0.31, 0.2, "membran", "sicke", cap="membran", ring="alu_dunkel",
                     pump={"name": f"pa_sub_{0 if sx < 0 else 1}", "type": "pump", "axis": [0, 0, -1], "travel": 0.006, "rate": 1.6, "trigger": "play"})
            for px in (-0.19, 0.19):
                m.lathe([sx + px, 0.08, 0.31], Z, [(0.05, 0), (0.05, 0.008), (0.045, 0.012), (0.038, 0.009), (0.036, 0.0)], "schwarz", seg=28)
                m.disc(sx + px, 0.08, 0.3115, 0.0362, "loch_schwarz", 28)   # offene Bassreflex-Oeffnung (statt Gummideckel)
            for cx in (-0.26, 0.26):
                for cy in (0.0, 0.58):
                    m.rbox(sx + cx, cy - 0.008, 0.29, 0.07, 0.058, 0.07, 0.022, "alu_dunkel", seg=2)
            for side in (-1, 1):
                m.rbox(sx + side * 0.285, 0.34, 0, 0.012, 0.05, 0.17, 0.004, "schwarz")
            # Flansch, Distanzstange mit Klemme
            m.cyl_axis([sx, 0.62, 0], Y, 0.05, 0.03, "alu_dunkel", "alu_dunkel", seg=24, fillet=0.006)
            m.cyl_axis([sx, 0.65, 0], Y, 0.018, 0.90, "chrom", "chrom", seg=20)
            m.cyl_axis([sx, 1.05, 0], Y, 0.026, 0.06, "alu_dunkel", "alu_dunkel", seg=20, fillet=0.006)
            m.cyl_axis([sx + 0.026, 1.08, 0], (1, 0, 0), 0.006, 0.04, "schwarz", "schwarz", seg=12, fillet=0.002)
            # Topteil (Trapez): 12-Zoll-Tieftoener offen, Hochton-Horn darueber
            y0 = 1.52
            m.rbox(sx, y0, -0.02, 0.43, 0.68, 0.36, 0.03, "tolex", seg=3, taper=(0.72, 0.9))
            fz = 0.16
            m.driver(sx, y0 + 0.24, fz, 0.155, "membran", "sicke", cap="membran_alu", ring="alu_dunkel",
                     pump={"name": f"pa_top_{0 if sx < 0 else 1}", "type": "pump", "axis": [0, 0, -1], "travel": 0.004, "rate": 2.1, "trigger": "play"})
            horn(m, sx, y0 + 0.535, fz, 0.30, 0.13, 0.07, 0.035, 0.035)
            m.cyl_axis([sx - 0.07, y0 + 0.68, -0.02], (1, 0, 0), 0.012, 0.14, "schwarz", "schwarz", seg=16, fillet=0.004)
            m.dome([sx + 0.165, y0 + 0.045, fz], Z, 0.005, 0.003, "led_blau", seg=12)
    # Mischpult-Staender
    m.cyl_axis([0, 0, -0.1], Y, 0.16, 0.015, "alu_dunkel", "alu_dunkel", seg=32, fillet=0.006)
    m.cyl_axis([0, 0.015, -0.1], Y, 0.022, 0.75, "chrom", "chrom", seg=20)
    # Fuss im Boden verschraubt: 4 Sechskantmuttern mit Unterlegscheibe und Gewindeende (leicht eingesenkt, nichts koplanar)
    for k in range(4):
        a_ = math.radians(45 + 90 * k)
        nx, nz = 0.11 * math.cos(a_), -0.1 + 0.11 * math.sin(a_)
        m.cyl_axis([nx, 0.0145, nz], Y, 0.016, 0.0025, "alu", "alu", seg=20)
        m.cyl_axis([nx, 0.0165, nz], Y, 0.012, 0.009, "alu_dunkel", "alu_dunkel", seg=6)
        m.cyl_axis([nx, 0.025, nz], Y, 0.0055, 0.004, "alu", "alu", seg=12)
    m.rbox(0, 0.765, -0.1, 0.72, 0.03, 0.48, 0.01, "schwarz", seg=2)
    # Lichtband um die Tischkante (wechselt die Farbe), 8 mm vor der Kante
    m.rbox(0, 0.767, 0.144, 0.70, 0.024, 0.008, 0.003, "pult_lichtband", seg=1)
    m.rbox(-0.364, 0.767, -0.1, 0.008, 0.024, 0.46, 0.003, "pult_lichtband", seg=1)
    m.rbox(0.364, 0.767, -0.1, 0.008, 0.024, 0.46, 0.003, "pult_lichtband", seg=1)
    # Mischpult als Keil: liegt mit der ganzen Unterseite auf der Tischplatte, vorne flach, hinten hoch.
    # Hinten eine Messbruecke mit Laufschrift-Display, zwei VU-Metern und leuchtenden Drucktasten.
    y0, PW = 0.795, 0.66
    zf_, zb_ = 0.09, -0.31
    hf, hb = 0.028, 0.098
    ang = math.degrees(math.atan((hb - hf) / (zf_ - zb_)))
    L = (zf_ - zb_) / math.cos(math.radians(ang))
    xl, xr = -PW / 2, PW / 2
    q = lambda x, y, z: [x, y, z]
    # Unterteil: Seiten und Rueckseite aus dem Mahagoni der Orgel Holz (glatte Kanten, keine aufgesetzten Wangen),
    # Oberseite und Front schwarz. Hinten ein Typenschild.
    WT = 0.8                                     # Kachelgroesse st_holz
    nt = (0.0, math.cos(math.radians(ang)), math.sin(math.radians(ang)))
    m.quad("schwarz", q(xl, y0 + hf, zf_), q(xr, y0 + hf, zf_), q(xr, y0 + hb, zb_), q(xl, y0 + hb, zb_), nt,
           [[0, 0], [PW / 0.5, 0], [PW / 0.5, L / 0.5], [0, L / 0.5]])
    m.quad("schwarz", q(xl, y0, zf_), q(xr, y0, zf_), q(xr, y0 + hf, zf_), q(xl, y0 + hf, zf_), (0, 0, 1),
           [[0, 0], [PW / 0.5, 0], [PW / 0.5, hf / 0.5], [0, hf / 0.5]])
    m.quad("st_holz", q(xr, y0, zb_), q(xl, y0, zb_), q(xl, y0 + hb, zb_), q(xr, y0 + hb, zb_), (0, 0, -1),
           [[xr / WT, y0 / WT], [xl / WT, y0 / WT], [xl / WT, (y0 + hb) / WT], [xr / WT, (y0 + hb) / WT]])
    m.quad("st_holz", q(xl, y0, zb_), q(xr, y0, zb_), q(xr, y0, zf_), q(xl, y0, zf_), (0, -1, 0),
           [[0, 0], [1, 0], [1, 1], [0, 1]])
    for sx, n_ in ((xl, (-1, 0, 0)), (xr, (1, 0, 0))):
        pts = [q(sx, y0, zf_), q(sx, y0 + hf, zf_), q(sx, y0 + hb, zb_), q(sx, y0, zb_)]
        if sx > 0:
            pts = pts[::-1]
        m.quad("st_holz", *pts, n_, [[-p[2] / WT, p[1] / WT] for p in pts])
    # Typenschild hinten
    tw, th_ = 0.45, 0.045                      # 150 % (vorher 0.30 x 0.030)
    ty = y0 + hb * 0.45
    zt = zb_ - 0.0015
    m.quad("pa_typenschild", q(tw / 2, ty - th_ / 2, zt), q(-tw / 2, ty - th_ / 2, zt), q(-tw / 2, ty + th_ / 2, zt), q(tw / 2, ty + th_ / 2, zt),
           (0, 0, -1), [[0, 0], [1, 0], [1, 1], [0, 1]])
    with m.xform((1, 0, 0), ang, pivot=(0, y0 + hf, zf_)):
        top = y0 + hf                          # lokale Oberseite (vor der Drehung waagerecht)
        zbl = zf_ - L                          # lokale Hinterkante
        # Kanaele: 8 Zuege mit je 3 Drehreglern, 5 LEDs und einem Fader
        for i in range(8):
            x = -0.28 + i * 0.08
            for k in (1, 2):                   # vordere Reihe (rot, zu nah an der Bruecke) entfernt
                m.knob([x, top, zbl + 0.115 + k * 0.034], Y, 0.010, 0.013, "schwarz",
                       cap=("kappe_blau" if k == 1 else "kappe_gelb"), fillet=0.003, seg=16, skirt=False)
            for k in range(5):
                mm = "pult_gruen" if k < 3 else ("pult_gelb" if k < 4 else "pult_rot")
                m.rbox(x - 0.022, top, zbl + 0.265 - k * 0.014, 0.012, 0.005, 0.010, 0.002, mm, seg=1)
            m.rbox(x + 0.008, top, zf_ - 0.075, 0.006, 0.005, 0.115, 0.001, "gummi", seg=1)
            fz = zf_ - 0.115 + (i % 4) * 0.022
            m.rbox(x + 0.008, top, fz, 0.024, 0.015, 0.016, 0.004, "alu", seg=2)
        # Messbruecke hinten, nach hinten gekippt: Display, VU-Meter und Tasten schauen schraeg nach oben zum DJ
        bd, bh = 0.05, 0.15
        bz = zbl + 0.065 + bd / 2
        zfb = bz + bd / 2                       # Vorderseite der Bruecke (unten)
        with m.xform((1, 0, 0), -(28 + ang), pivot=(0, top, zfb)):     # ca. 28 Grad nach oben geneigt
            m.rbox(0, top - 0.03, bz, 0.56, bh + 0.03, bd, 0.006, "alu", front="schwarz", seg=2)   # schmaler als das Pult (filigraner)   # Rueckseite/Oberseite: Metalltextur wie die Seitenwangen
            # Display mit Laufschrift (wie an der Schalttafel)
            lw, lh, lx, ly = 0.40, 0.042, 0.0, top + bh - 0.035
            m.panel(lx, ly, zfb + 0.004, lw, lh, "lcd")
            m.material_anim("lcd", type="display", style="lcd", w=lw, h=lh, chars=18, trigger="play")
            fr = 0.008
            for (x, y, w, h) in ((lx, ly + lh / 2, lw + 2 * fr, fr), (lx, ly - lh / 2 - fr, lw + 2 * fr, fr),
                                 (lx - lw / 2 - fr / 2, ly - lh / 2, fr, lh), (lx + lw / 2 + fr / 2, ly - lh / 2, fr, lh)):
                m.rbox(x, y, zfb + 0.001, w, h, 0.007, 0.002, "alu", seg=1)
            # Zwei VU-Meter mit beweglichem Zeiger
            vw, vh, vy = 0.085, 0.056, top + 0.0465      # Oberkante buendig mit der oberen Tastenreihe
            rest = math.degrees(math.atan(1.125 * math.tan(0.75)))
            for k, vx in enumerate((-0.205, -0.11)):
                m.rbox(vx, vy - vh / 2 - 0.005, zfb + 0.001, vw + 0.01, vh + 0.01, 0.004, 0.003, "chrom", seg=1)
                m.panel(vx, vy, zfb + 0.0045, vw, vh, "vu_tafel")
                pvy = vy - 0.65 * vh                 # Drehpunkt unter der Skala (wie an der Schalttafel)
                # Gruppen-Drehachse und -Punkt in Weltkoordinaten (m.group kennt die xform-Drehung nicht)
                pw_ = (m.R @ np.array([vx, pvy, zfb + 0.007]) + m.t).tolist()
                aw_ = (m.R @ np.array([0.0, 0.0, 1.0])).tolist()
                with m.group(f"vu_{k}", type="needle", axis=aw_, pivot=pw_, angle=-2 * rest, trigger="play"):
                    with m.xform((0, 0, 1), rest, pivot=(vx, pvy, zfb + 0.007)):
                        m.rbox(vx, pvy + 0.36 * vh, zfb + 0.007, 0.0012, 0.58 * vh, 0.0008, 0.0003, "schwarz", seg=1)
            m.material_anim("vu_tafel", type="steady", min=0.4, max=1.0, trigger="play")
            # Leuchtende Drucktasten (2 Reihen)
            cols = ["knopf_rot", "knopf_gruen", "knopf_gelb", "knopf_blau", "knopf_gelb", "knopf_gruen",
                    "knopf_blau", "knopf_rot", "knopf_gruen", "knopf_gelb", "knopf_rot", "knopf_blau"]
            for n_i, mm in enumerate(cols):
                x = 0.01 + (n_i % 6) * 0.045
                y = top + 0.068 - (n_i // 6) * 0.034
                m.rbox(x, y - 0.0115, zfb + 0.0005, 0.030, 0.023, 0.006, 0.003, "chrom", seg=1)
                m.rbox(x, y - 0.0095, zfb + 0.004, 0.026, 0.019, 0.006, 0.004, mm, seg=2)
        for mm in ("knopf_rot", "knopf_gruen", "knopf_gelb", "knopf_blau"):
            m.material_anim(mm, type="steady", min=0.3, max=1.0, trigger="play")
    # sparsam (jede Lichtaenderung ist eine Meldung im Server-Log): LEDs leuchten einfach, solange Musik laeuft,
    # das Lichtband wechselt alle 10 s hart die Farbe
    m.material_anim("pult_gruen", type="steady", min=0.3, max=1.0, trigger="play")
    m.material_anim("pult_gelb", type="steady", min=0.25, max=1.0, trigger="play")
    m.material_anim("pult_rot", type="steady", min=0.2, max=1.0, trigger="play")
    m.material_anim("pult_lichtband", type="colorcycle", period=6.0, trigger="play", hold=10.0, fade=0.0,
                    colors=[[1, 0.1, 0.6], [0.2, 0.4, 1], [0.1, 1, 0.8], [1, 0.7, 0.1]])
    m.anim["colliders"] = [[-1.15, 1.1, 0, 0.56, 2.2, 0.62], [1.15, 1.1, 0, 0.56, 2.2, 0.62], [0, 0.54, -0.1, 0.72, 1.08, 0.48]]
    return m


# ----------------------------------------------------------------------
def lautsprecher_klein():
    m = Mesh()
    for i, sx in enumerate((-0.22, 0.22)):
        feet(m, (sx - 0.045, sx + 0.045), (-0.045, 0.045), r=0.01, h=0.008)
        m.rbox(sx, 0.008, 0, 0.14, 0.22, 0.15, 0.035, "weiss", seg=4)
        fz = 0.075
        m.driver(sx, 0.090, fz, 0.042, "membran", "sicke", cap="membran_alu", ring="ring_alu", pump={"name": f"membran_{i + 1}", "type": "pump", "axis": [0, 0, 1], "travel": 0.004, "rate": 2.0, "trigger": "play"})
        m.tweeter(sx, 0.165, fz, 0.012, ring="ring_alu")
        if i == 1:
            m.dome([sx, 0.03, fz - 0.003], Z, 0.004, 0.002, "led_blau", seg=12)
    m.material_anim("led_blau", type="steady", min=0.35, max=1.0, trigger="play")   # leuchtet einfach (spart Log/Netzwerk)
    m.anim["colliders"] = [[-0.22, 0.115, 0, 0.14, 0.23, 0.16], [0.22, 0.115, 0, 0.14, 0.23, 0.16]]
    return m


# ----------------------------------------------------------------------
def stereo_alt():
    m = Mesh()
    feet(m, (-0.24, 0.24), (-0.17, 0.17), r=0.02, h=0.02, mm="alu_dunkel")
    m.rbox(0, 0.02, 0, 0.56, 0.30, 0.44, 0.012, "holz_teak", seg=3)
    m.panel(0, 0.04 + 0.13, 0.223, 0.51, 0.26, "rauchglas")      # Glastuer als flache Scheibe 3 mm vor dem Schrank (keine Kanten/Oberseite, die flimmern)
    m.cyl_axis([0.20, 0.13, 0.2295], Y, 0.006, 0.08, "chrom", "chrom", seg=12, fillet=0.003)   # Griff liegt auf der Glasscheibe
    y = 0.32
    # Receiver
    m.rbox(0, y, 0, 0.54, 0.15, 0.40, 0.012, "holz_teak", seg=3)
    m.rbox(0, y + 0.008, 0.203, 0.50, 0.134, 0.012, 0.004, "alu", seg=2)            # Front 9 mm vor dem Holz
    zf = 0.209
    m.rbox(-0.07, y + 0.078, zf + 0.002, 0.316, 0.062, 0.008, 0.003, "chrom", seg=2)
    m.panel(-0.07, y + 0.109, zf + 0.011, 0.30, 0.05, "skala_receiver")
    for k, vx in enumerate((0.145, 0.21)):
        m.rbox(vx, y + 0.082, zf + 0.002, 0.064, 0.054, 0.008, 0.003, "chrom", seg=2)
        m.panel(vx, y + 0.109, zf + 0.011, 0.056, 0.046, "vu_leer")
        # beweglicher Zeiger: Drehpunkt wie im Skalenbild (unterhalb der Skala), in Ruhe ganz links
        ph = 0.046
        pvy = y + 0.109 - 0.65 * ph
        rest = math.degrees(0.75)                      # Ruhe: 43 Grad nach links
        with m.group(f"zeiger_{k}", type="needle", axis=[0, 0, 1], pivot=[vx, pvy, zf + 0.015], angle=-86, trigger="play"):
            with m.xform((0, 0, 1), rest, pivot=(vx, pvy, zf + 0.015)):
                m.rbox(vx, pvy + 0.36 * ph, zf + 0.015, 0.0011, 0.58 * ph, 0.001, 0.0003, "schwarz", seg=1)
    m.knob([-0.17, y + 0.042, zf], Z, 0.026, 0.022, "alu", cap="ring_alu", fillet=0.005, seg=32)
    m.knob([0.185, y + 0.042, zf], Z, 0.030, 0.024, "alu", cap="ring_alu", fillet=0.006, seg=32)
    for i in range(6):
        bx = -0.10 + i * 0.035
        m.cyl_axis([bx, y + 0.042, zf], Z, 0.007, 0.006, "sa_schalter", "sa_schalter", seg=16)
        with m.xform((1, 0, 0), -20, pivot=(bx, y + 0.042, zf)):
            m.cyl_axis([bx, y + 0.042, zf], Z, 0.0025, 0.018, "sa_schalter", "sa_schalter", seg=10, fillet=0.001)
    m.dome([0.24, y + 0.03, zf], Z, 0.005, 0.003, "led_rot", seg=12)
    m.material_anim("skala_receiver", type="steady", min=0.35, max=1.0, trigger="play")   # leuchtet einfach (spart Log/Netzwerk)
    y += 0.15
    # Kassettendeck
    m.rbox(0, y, 0, 0.52, 0.11, 0.38, 0.01, "alu", seg=3)
    zf = 0.19
    m.panel(-0.10, y + 0.017 + 0.04, zf + 0.003, 0.21, 0.08, "rauchglas")                # flache Scheibe (s. Tuer)
    for i in range(6):
        m.rbox(0.06 + i * 0.03, y + 0.014, zf + 0.002, 0.025, 0.02, 0.012, 0.003, "schwarz", seg=2)
    m.rbox(0.16, y + 0.062, zf + 0.004, 0.084, 0.03, 0.008, 0.002, "chrom", seg=1)
    m.panel(0.16, y + 0.077, zf + 0.013, 0.078, 0.025, "vu")
    y += 0.11
    # Plattenspieler
    m.rbox(0, y, 0, 0.52, 0.08, 0.40, 0.012, "holz_teak", seg=3)
    ty = y + 0.09
    m.rbox(0, y + 0.072, 0, 0.49, ty - (y + 0.072), 0.37, 0.004, "alu_dunkel", seg=1)    # Deckplatte 10 mm ueber dem Holz
    px, pz = -0.05, 0.0
    with m.group("plattenteller", type="rotate", axis=[0, 1, 0], pivot=[px, ty, pz], deg_per_s=200, trigger="play"):
        m.lathe([px, ty, pz], Y, [(0.0, 0.0), (0.152, 0.0), (0.152, 0.018), (0.149, 0.021), (0.147, 0.02)], "alu", seg=48)
        m.lathe([px, ty + 0.02, pz], Y, [(0.147, 0.0), (0.147, 0.005), (0.0, 0.005)], [None, "platte"], seg=48, decal=0.147)
        m.cyl_axis([px, ty + 0.025, pz], Y, 0.003, 0.012, "chrom", "chrom", seg=10, fillet=0.0015)
    ax_, az_ = 0.17, -0.11
    m.cyl_axis([ax_, ty, az_], Y, 0.026, 0.012, "alu", "alu", seg=24, fillet=0.004)
    m.cyl_axis([0.17, ty, 0.11], Y, 0.006, 0.05, "chrom", "chrom", seg=12, fillet=0.002)
    with m.group("tonarm", type="swing", axis=[0, 1, 0], pivot=[ax_, ty, az_], angle=-34, duration=0.9, trigger="play"):
        m.cyl_axis([ax_, ty + 0.012, az_], Y, 0.010, 0.035, "chrom", "chrom", seg=16, fillet=0.003)
        ah = ty + 0.044
        m.cyl_axis([ax_, ah, az_ - 0.07], Z, 0.016, 0.03, "schwarz", "schwarz", seg=20, fillet=0.004)
        m.cyl_axis([ax_, ah, az_ - 0.04], Z, 0.004, 0.25, "chrom", "chrom", seg=10)
        with m.xform((0, 1, 0), 18, pivot=(ax_, ah, az_ + 0.21)):
            m.rbox(ax_, ah - 0.01, az_ + 0.225, 0.018, 0.012, 0.035, 0.003, "schwarz", seg=1)
    # Standlautsprecher mit Stoffbespannung
    for sx in (-0.58, 0.58):
        m.rbox(sx, 0.0, 0, 0.36, 0.86, 0.32, 0.014, "holz_teak", seg=3)
        m.rbox(sx, 0.025, 0.162, 0.33, 0.81, 0.016, 0.008, "stoff_braun", seg=2)          # 10 mm vor dem Holz
        m.rbox(sx, 0.05, 0.173, 0.06, 0.012, 0.004, 0.002, "chrom", seg=1)
    m.anim["colliders"] = [[0, 0.33, 0, 0.56, 0.66, 0.46], [-0.58, 0.43, 0, 0.36, 0.86, 0.32], [0.58, 0.43, 0, 0.36, 0.86, 0.32]]
    return m


# ----------------------------------------------------------------------
mat("ra_rahmen", "kunststoff_weiss", 0.6, shine=0.1)     # Radio alt: Skalenrahmen, mattes Silbergrau ohne Koernung (Farbton per matprops)


def radio_alt():
    m = Mesh()
    W, H, D = 0.56, 0.40, 0.24
    y0 = 0.03
    zb = -D / 2
    F = D / 2                                       # Vorderseite des Rahmens
    m.extrude_front(rounded_rect(-W / 2, y0, W / 2, y0 + H, 0.15, 0.03), zb, F - 0.02, "holz_nuss", "holz_nuss", bevel=0.014)
    inner = rounded_rect(-W / 2 + 0.016, y0 + 0.014, W / 2 - 0.016, y0 + H - 0.012, 0.135, 0.02)
    m.extrude_front(inner, F - 0.03, F, "holz_teak", "holz_nuss", bevel=0.01)
    piping = rounded_rect(-W / 2 + 0.03, y0 + 0.028, W / 2 - 0.03, y0 + H - 0.026, 0.12, 0.012, seg=12)
    m.tube_path([(x, y, F + 0.001) for x, y in piping], 0.0028, "messing")
    for fx in (-0.21, 0.21):
        for fz in (-0.075, 0.075):
            m.lathe([fx, 0.0, fz], Y, [(0, 0), (0.02, 0), (0.024, 0.008), (0.018, 0.016), (0.022, 0.024), (0.016, 0.032), (0, 0.032)],
                    "messing", seg=20)
    # Glasskala (kleiner, innerhalb der Zierleiste), leuchtet bei Musik dauerhaft
    sw, sh, sy = 0.30, 0.055, 0.335
    m.panel(0, sy, F + 0.006, sw, sh, "skala_breit")
    # Rahmen aus EINEM Stueck, Ecken auf Gehrung, je Seite nur eine breite, nach innen geneigte matte Flaeche:
    # keine gerundeten Glanzkanten, keine Stoesse, keine koernige Metallstruktur -> nichts, was beim Bewegen flimmert
    fr, ein = 0.012, 0.002                          # Breite; greift 2 mm ueber die Skala
    def ecken(dx, z):
        a_, b_ = sw / 2 + dx, sh / 2 + dx
        return [np.array(q) for q in ([-a_, sy - b_, z], [a_, sy - b_, z], [a_, sy + b_, z], [-a_, sy + b_, z])]
    R0, R1, R2 = ecken(fr, F - 0.002), ecken(fr, F + 0.012), ecken(-ein, F + 0.005)
    for i in range(4):
        j = (i + 1) % 4
        for A_, B_ in ((R0, R1), (R1, R2)):
            q = [A_[i], A_[j], B_[j], B_[i]]
            nf = np.cross(q[1] - q[0], q[3] - q[0]); nf = nf / np.linalg.norm(nf)
            L_ = float(np.linalg.norm(q[1] - q[0])) / 0.6
            m.quad("ra_rahmen", *q, nf, [[0, 0], [L_, 0], [L_, 0.02], [0, 0.02]])
    m.anim["matprops"] = {"ra_rahmen": {"metallic": 0.0, "smooth": 0.12, "color": [0.80, 0.80, 0.82]}}
    m.material_anim("skala_breit", type="steady", min=0.45, max=0.9, trigger="play")
    # Magisches Auge rechts neben der Skala
    m.lathe([0.198, sy, F], Z, [(0.02, 0), (0.02, 0.008), (0.017, 0.012), (0.0, 0.013)],
            ["ra_rahmen", "ra_rahmen", "radio_auge"], seg=28, decal=0.017)
    m.material_anim("radio_auge", type="steady", min=0.35, max=1.0, trigger="play")   # leuchtet einfach (spart Log/Netzwerk)
    # Messing-Stationsanzeiger links (Gegenstueck zum Auge)
    m.lathe([-0.198, sy, F], Z, [(0.016, 0), (0.016, 0.006), (0.012, 0.009), (0.0, 0.010)], "messing", seg=24)
    # Lautsprecherbespannung
    cw, ch, cy = 0.40, 0.165, 0.2
    m.panel(0, cy, F + 0.006, cw, ch, "stoff_fein")
    for (x, y, w, h) in ((0, cy + ch / 2, cw + 0.016, 0.008), (0, cy - ch / 2 - 0.008, cw + 0.016, 0.008),
                         (-cw / 2 - 0.004, cy - ch / 2, 0.008, ch), (cw / 2 + 0.004, cy - ch / 2, 0.008, ch)):
        m.rbox(x, y, F + 0.006, w, h, 0.012, 0.003, "messing", seg=2)
    for i in range(9):
        x = -0.16 + i * 0.04
        if abs(x) < 0.03:
            continue
        m.rbox(x, cy - ch / 2, F + 0.011, 0.004, ch, 0.004, 0.0015, "messing", seg=1)
    m.lathe([0, cy, F + 0.006], Z, [(0.028, 0), (0.028, 0.006), (0.025, 0.009), (0.018, 0.009), (0.015, 0.012), (0.0, 0.013)],
            "messing", seg=36)
    m.rbox(0, 0.058, F + 0.005, 0.40, 0.048, 0.01, 0.006, "alu_dunkel", seg=2)
    for i in range(7):
        m.rbox(-0.162 + i * 0.054, 0.064, F + 0.016, 0.046, 0.036, 0.022, 0.007, "elfenbein", seg=2)
    for kx in (-0.245, 0.245):
        m.lathe([kx, 0.10, F], Z, [(0.036, 0), (0.036, 0.004), (0.033, 0.007), (0.028, 0.007), (0.027, 0.0)], "messing", seg=36)
        m.knob([kx, 0.10, F], Z, 0.025, 0.034, "elfenbein", cap="messing", fillet=0.009, seg=36)
    base = np.array([0.13, y0 + H - 0.006, -0.07])
    ax = np.array([math.sin(math.radians(28)), math.cos(math.radians(28)), -0.18])
    ax /= np.linalg.norm(ax)
    m.sphere(base, 0.016, "chrom", 16)
    seg_len = [0.16, 0.16, 0.16]
    radii = [0.0055, 0.0042, 0.003]
    m.cyl_axis(base, ax, radii[0], seg_len[0], "chrom", "chrom", seg=12)
    for k in (1, 2):
        with m.group(f"antenne_{k + 1}", type="telescope", axis=ax.round(4).tolist(),
                     travel=round(0.145 * k, 4), duration=1.2, trigger="interact"):
            m.cyl_axis(base + ax * 0.005, ax, radii[k], seg_len[k], "chrom", "chrom", seg=12)
            if k == 2:
                m.sphere(base + ax * (0.005 + seg_len[k]), 0.006, "chrom", 10)
    m.anim["colliders"] = [[0, 0.215, 0, 0.56, 0.43, 0.25]]
    return m


# ----------------------------------------------------------------------
def lautsprecher():
    """Klassische schwarze Standbox, Esche schwarz gebeizt mit deutlicher Maserung. Zwei Tieftoener pumpen."""
    m = Mesh()
    W, H, D = 0.30, 0.96, 0.34
    yb = 0.05
    # Sockel mit Spikes
    m.rbox(0, 0.012, 0, W + 0.04, 0.03, D + 0.04, 0.006, "schwarz", seg=2)
    for x in (-0.15, 0.15):
        for z in (-0.16, 0.16):
            m.lathe([x, 0.0, z], Y, [(0.0, 0.0), (0.012, 0.012)], "alu", seg=12)
    m.rbox(0, 0.042, 0, W - 0.03, 0.010, D - 0.03, 0.003, "gummi", seg=1)
    m.rbox(0, yb, 0, W, H, D, 0.014, "holz_schwarz", seg=3)
    fz = D / 2
    m.rbox(0, yb + 0.008, fz - 0.004, W - 0.016, H - 0.016, 0.012, 0.006, "holz_schwarz", seg=2)   # Schallwand
    fz += 0.008
    m.tweeter(0, yb + H - 0.11, fz, 0.019, ring="ring_alu")
    m.driver(0, yb + H - 0.29, fz, 0.085, "membran", "sicke", cap="membran_alu", ring="ring_alu", pump={"name": "membran_1", "type": "pump", "axis": [0, 0, 1], "travel": 0.003, "rate": 2.0, "trigger": "play"})
    m.driver(0, yb + H - 0.55, fz, 0.105, "membran", "sicke", cap="membran", ring="ring_alu", pump={"name": "membran_2", "type": "pump", "axis": [0, 0, 1], "travel": 0.004, "rate": 1.7, "trigger": "play"})
    # Bassreflex-Rohr und kleines Typenschild
    # Das Rohr steckte frueher hinter der (geschlossenen) Schallwand -> man sah nur einen Kreis. Jetzt: Kragen
    # steht vor, innen eine matt-schwarze Oeffnung 1.5 mm vor der Schallwand (wirkt wie ein tiefes Loch).
    m.lathe([0, yb + 0.12, fz], Z, [(0.038, -0.006), (0.038, 0.004), (0.034, 0.008), (0.029, 0.007), (0.029, -0.0045)], "schwarz", seg=32)
    m.disc(0, yb + 0.12, fz - 0.0045, 0.0292, "loch_schwarz", 32)
    m.rbox(0, yb + 0.035, fz, 0.07, 0.014, 0.003, 0.002, "ls_led", seg=1)          # LED-Leiste: leuchtet blau bei Musik
    m.material_anim("ls_led", type="steady", min=0.25, max=1.0, trigger="play")
    m.anim["colliders"] = [[0, (yb + H) / 2, 0, W + 0.04, yb + H, D + 0.04]]
    return m


def _horn_section(t, throat=0.055, mw=0.46, mh=0.30, power=2.4, n=3.2):
    """Halbachsen (a, b) und Superellipsen-Exponent des Trichters an der Stelle t (0 = Hals, 1 = Mund)."""
    f = t ** power
    a = throat + (mw / 2 - throat) * f
    b = throat + (mh / 2 - throat) * f
    e = 2.0 + (n - 2.0) * t                     # vom Kreis (Hals) zum abgerundeten Rechteck (Mund)
    return a, b, e


def _se(a, b, e, ang):
    c, s = math.cos(ang), math.sin(ang)
    return (a * math.copysign(abs(c) ** (2 / e), c), b * math.copysign(abs(s) ** (2 / e), s))


def trichter():
    """Alter, rostiger Blech-Trichterlautsprecher fuer die Wand, leicht nach unten geneigt, mit Blechtafel und
    rotem Kontrolllicht. Rueckseite an der Wand (z = 0), Mitte der Wandplatte auf Hoehe 0."""
    m = Mesh()
    # Wandtafel aus Blech mit Schrauben und Kontrolllicht
    PW, PH = 0.30, 0.40
    m.rbox(0, -PH / 2, 0.004, PW, PH, 0.008, 0.01, "blech_rost", seg=2)
    for x in (-0.12, 0.12):
        for y in (-0.17, 0.17):
            m.dome([x, y, 0.008], Z, 0.008, 0.004, "rost", seg=10)
    # Kontrolllicht unten auf der Tafel: Fassung + rote Kappe (glimmt bei Musik)
    m.lathe([0, -0.13, 0.008], Z, [(0.022, 0.0), (0.022, 0.010), (0.017, 0.014), (0.015, 0.012)], "rost", seg=20)
    m.dome([0, -0.13, 0.019], Z, 0.014, 0.010, "kontroll_rot", seg=18)
    m.material_anim("kontroll_rot", type="steady", min=0.25, max=0.85, trigger="play")
    # Buegel: Wandschiene + zwei Arme
    zp, ax = 0.20, 0.135
    m.rbox(0, 0.01, 0.014, 2 * ax + 0.03, 0.05, 0.012, 0.004, "rost", seg=1)
    for sx in (-ax, ax):
        m.rbox(sx, 0.01, (0.02 + zp) / 2, 0.012, 0.05, zp - 0.02 + 0.03, 0.004, "rost", seg=1)
        m.cyl_axis([sx * 1.12, 0.035, zp], (1, 0, 0), 0.016, 0.012 if sx > 0 else -0.012, "rost", "rost", seg=14)
    TILT = 18.0
    with m.xform((1, 0, 0), TILT, pivot=(0, 0.035, zp)):
        cy = 0.035
        # Treiber (Zylinder) mit Schelle und Seitenzapfen
        m.cyl_axis([0, cy, zp - 0.11], Z, 0.075, 0.15, "blech_rost", "rost", seg=28, fillet=0.012)
        m.cyl_axis([0, cy, zp - 0.115], Z, 0.05, 0.01, "rost", "rost", seg=20)
        m.cyl_axis([0, cy, zp - 0.02], Z, 0.081, 0.04, "rost", "rost", seg=28)
        for sx in (-1, 1):
            m.cyl_axis([sx * 0.078, cy, zp], (sx, 0, 0), 0.014, 0.05, "rost", "rost", seg=12)
        # Trichter: Superellipsen-Loft, aussen und innen
        z0, L = zp + 0.04, 0.48
        K, J = 16, 40
        secs = []
        for k in range(K + 1):
            t = k / K
            a, b, e = _horn_section(t)
            z = z0 + L * t
            secs.append([(np.array([*_se(a, b, e, 2 * math.pi * j / J), 0.0]) + [0, cy, z]) for j in range(J)])
        for k in range(K):
            for j in range(J):
                j2 = (j + 1) % J
                A, B, C, Dd = secs[k][j], secs[k][j2], secs[k + 1][j2], secs[k + 1][j]
                uv = [[j / J * 2.2, k / K], [(j + 1) / J * 2.2, k / K], [(j + 1) / J * 2.2, (k + 1) / K], [j / J * 2.2, (k + 1) / K]]
                def vn(P):
                    d = P - np.array([0, cy, P[2]]); d = d / (np.linalg.norm(d) + 1e-9)
                    v = d - np.array([0, 0, 0.35]); return v / np.linalg.norm(v)
                nA, nB, nC, nD = vn(A), vn(B), vn(C), vn(Dd)
                # Aussenhaut (Normale nach aussen, leicht nach hinten), Innenhaut (nach innen), weich schattiert
                m.quad("blech_rost", A, B, C, Dd, [nA, nB, nC, nD], uv)
                m.quad("blech_innen", Dd, C, B, A, [-nD, -nC, -nB, -nA], [uv[3], uv[2], uv[1], uv[0]])
        # Gebördelter Rand am Mund und Nietband in der Mitte
        mouth = secs[K]
        m.tube_path([p + [0, 0, 0.002] for p in mouth], 0.009, "blech_rost", closed=True, seg=8)
        km = int(K * 0.55)
        band = [(p - [0, cy, p[2]]) * 1.015 + [0, cy, p[2]] for p in secs[km]]
        m.tube_path(band, 0.006, "rost", closed=True, seg=6)
        for j in range(0, J, 4):
            p = band[j]
            d = p - [0, cy, p[2]]; d = d / np.linalg.norm(d)
            m.sphere(p + d * 0.006, 0.0055, "rost", 8)
        # Regenschutz-Krempe oben
        a, b, e = _horn_section(1.0)
        top = [np.array([*_se(a * 1.06, b * 1.06, e, math.radians(ang)), 0]) + [0, cy, z0 + L] for ang in range(25, 156, 5)]
        for i in range(len(top) - 1):
            p0, p1 = top[i], top[i + 1]
            m.quad_raw("blech_rost", p0 + [0, 0.0, -0.02], p1 + [0, 0.0, -0.02], p1 + [0, 0.004, 0.05], p0 + [0, 0.004, 0.05])
            m.quad_raw("blech_innen", p0 + [0, 0.004, 0.05], p1 + [0, 0.004, 0.05], p1 + [0, 0.0, -0.02], p0 + [0, 0.0, -0.02])
        m.tube_path([p + [0, 0.004, 0.05] for p in top], 0.004, "blech_rost", closed=False, seg=6)
        # Phasenkegel im Hals
        m.lathe([0, cy, z0 - 0.01], Z, [(0.035, 0.0), (0.03, 0.05), (0.018, 0.09), (0.0, 0.11)], "rost", seg=20)
    m.anim["wall"] = True
    m.anim["colliders"] = [[0, -0.02, 0.40, 0.50, 0.48, 0.80]]
    return m


def tv():
    """Grosser Flach-TV fuer die Wand: Rueckseite an der Wand (z = 0), Mitte auf Hoehe 0.
    Bild: 'Jetzt laeuft' im Player-Stil, wird nur beim Titelwechsel neu erzeugt; Fortschritt als bewegtes Teil."""
    m = Mesh()
    W, H, D = 1.62, 0.95, 0.045
    m.rbox(0, -0.45 - 0.02, 0.012, 0.40, 0.30, 0.024, 0.01, "schwarz", seg=1)          # Wandhalter (hinten)
    m.rbox(0, -H / 2, D / 2 + 0.02, W, H, D, 0.0012, "alu_dunkel", front="klavierlack", seg=1)   # fast eckig (s. Wanddisplay)
    sw, sh = 1.56, 0.8775
    zs = D + 0.02 + 0.002
    m.panel(0, 0.012, zs, sw, sh, "bildschirm_tv")
    m.material_anim("bildschirm_tv", type="display", style="tv", w=sw, h=sh,
                    bar=[-0.66, -0.300, 0.80], trigger="play")
    # Unterkante: Logo-Leiste und zwei Kontroll-LEDs
    yb = -H / 2 + 0.018
    m.rbox(0, yb - 0.004, D + 0.022, 0.08, 0.008, 0.003, 0.002, "alu", seg=1)
    m.dome([0.70, yb, D + 0.02], Z, 0.0045, 0.002, "tv_led_gruen", seg=12)
    m.dome([0.725, yb, D + 0.02], Z, 0.0045, 0.002, "tv_led_blau", seg=12)
    m.material_anim("tv_led_gruen", type="steady", min=0.3, max=1.0, trigger="play")
    m.material_anim("tv_led_blau", type="steady", min=0.2, max=1.0, trigger="play")
    m.anim["wall"] = True
    m.anim["colliders"] = [[0, 0, (D + 0.02) / 2, W, H, D + 0.03]]
    return m


# ----------------------------------------------------------------------
def _frame(m, y, w, d, h, b, mat_="su_gold"):
    """Rahmen aus vier Leisten (statt einer vollen Platte)."""
    m.rbox(0, y, d / 2 - b / 2, w, h, b, min(h, b) / 2, mat_, seg=2)
    m.rbox(0, y, -d / 2 + b / 2, w, h, b, min(h, b) / 2, mat_, seg=2)
    m.rbox(w / 2 - b / 2, y, 0, b, h, d - 2 * b, min(h, b) / 2, mat_, seg=2)
    m.rbox(-w / 2 + b / 2, y, 0, b, h, d - 2 * b, min(h, b) / 2, mat_, seg=2)


def _bead(h0, H, out, n=8):
    """Halbrund-Wulst von Hoehe h0 bis h0+H, steht 'out' vor."""
    return [(out * math.sin(math.pi * k / n), h0 + H * (1 - math.cos(math.pi * k / n)) / 2) for k in range(n + 1)]


def _profil_sockel(H=0.008):
    return [(-0.001, 0.0)] + _bead(0.0, H * 0.6, 0.0055) + _bead(H * 0.6, H * 0.4, 0.0032, 6)[1:] + [(-0.001, H)]


def _profil_kante(H=0.005, out=0.0040):
    return [(-0.001, 0.0)] + [(o + 0.0008, h) for o, h in _bead(0.0, H, out - 0.0008)] + [(-0.001, H)]


def _ballerina(m, c, S=1.0):
    """Feine Ballerina in Arabeske auf Spitze, Arme in der fuenften Position ueber dem Kopf.
    c = Fusspunkt (Spitze des Standbeins). Gesicht zeigt nach +z, Spielbein nach hinten (-z)."""
    cx, cy, cz = c
    P = lambda x, y, z: [cx + x * S, cy + y * S, cz + z * S]
    r = lambda v: v * S
    # Standbein (links, +x) auf Spitze
    m.loft([P(0.0012, 0.0000, 0.0006), P(0.0012, 0.0025, 0.0003), P(0.0013, 0.0052, -0.0002)],
           [r(0.00055), r(0.00095), r(0.00085)], "su_schuh", seg=10, sub=3)
    m.loft([P(0.0013, 0.0050, -0.0002), P(0.0016, 0.0110, -0.0004), P(0.0018, 0.0185, 0.0002), P(0.0020, 0.0260, 0.0001), P(0.0024, 0.0335, 0.0)],
           [r(0.00078), r(0.00140), r(0.00120), r(0.00200), r(0.0025)], "su_strumpf", seg=12, sub=4, caps=(False, True))
    # Baender am Knoechel
    for k in range(2):
        yy = 0.0046 + k * 0.0011
        ring = [P(0.0013 + 0.00092 * math.cos(a), yy + 0.0005 * math.sin(a * 1.0) * (1 if k else -1), -0.0002 + 0.00092 * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 15)]
        m.tube_path(ring, r(0.00013), "su_schuh", closed=True, seg=5)
    # Spielbein (rechts, -x): Oberschenkel schraeg nach unten vorn, Knie angewinkelt, Unterschenkel nach hinten,
    # gestreckter Fuss hinter dem Standbein (wie eine Spieluhr-Ballerina im "Attitude"-Knick)
    leg = [P(-0.0022, 0.0335, 0.0), P(-0.0045, 0.0270, 0.0025), P(-0.0065, 0.0200, 0.0045),
           P(-0.0035, 0.0165, -0.0010), P(0.0000, 0.0135, -0.0045)]
    m.loft(leg, [r(0.0025), r(0.0020), r(0.00125), r(0.00140), r(0.00080)], "su_strumpf", seg=12, sub=4, caps=(True, False))
    m.loft([P(0.0000, 0.0136, -0.0044), P(0.0002, 0.0115, -0.0056), P(0.0003, 0.0095, -0.0066)],
           [r(0.00088), r(0.0008), r(0.0005)], "su_schuh", seg=10, sub=3)
    for k in range(1):                        # nur ein Band: das obere stand schraeg zum Bein als freier Ring ab
        yy = 0.0138 + k * 0.0010
        ring = [P(0.0000 + 0.0009 * math.cos(a), yy + 0.0004 * math.sin(a) * (1 if k else -1), -0.0043 + 0.0009 * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 15)]
        m.tube_path(ring, r(0.00013), "su_schuh", closed=True, seg=5)
    # Becken und Rumpf (leicht nach vorn geneigt), Mieder bis zur Brust
    m.ellipsoid(P(0.0, 0.0345, 0.0), (r(0.0041), r(0.0036), r(0.0031)), "su_mieder", seg=18, rings=10)
    torso = [P(0, 0.0345, 0.0), P(0, 0.0395, 0.0004), P(0, 0.0445, 0.0010), P(0, 0.0482, 0.0013)]
    m.loft(torso, [(r(0.0036), r(0.0027)), (r(0.0028), r(0.0021)), (r(0.0037), r(0.0027)), (r(0.0040), r(0.0025))],
           "su_mieder", seg=18, sub=4, caps=(False, False))
    # Schultern / Dekollete in Haut
    m.loft([P(0, 0.0480, 0.0013), P(0, 0.0500, 0.0013), P(0, 0.0512, 0.0011)],
           [(r(0.0040), r(0.0024)), (r(0.0044), r(0.0022)), (r(0.0026), r(0.0017))], "su_hautd", seg=18, sub=3, caps=(False, True))
    m.tube_path([P(0.0040 * math.cos(a), 0.0481, 0.0013 + 0.0025 * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 25)], r(0.00016),
                "su_gold", closed=True, seg=5)     # Goldborte am Mieder
    # Hals und Kopf
    m.loft([P(0, 0.0508, 0.0012), P(0, 0.0531, 0.0014), P(0, 0.0546, 0.0016)], [r(0.00125), r(0.00105), r(0.0011)], "su_hautd", seg=12, sub=3,
           caps=(False, False))
    hc = P(0, 0.0576, 0.0018)
    m.ellipsoid(hc, (r(0.0026), r(0.0033), r(0.0029)), "su_hautd", seg=20, rings=12)
    m.ellipsoid(P(0, 0.0557, 0.0035), (r(0.0014), r(0.0013), r(0.0012)), "su_hautd", seg=12, rings=8)        # Kinn
    m.ellipsoid(P(0, 0.0587, 0.0012), (r(0.00275), r(0.0031), r(0.0028)), "su_haar", seg=20, rings=12, axis=(1, 0, 0), deg=-18)   # Haar, Gesicht frei
    m.ellipsoid(P(0, 0.0608, -0.0016), (r(0.0019), r(0.0016), r(0.0017)), "su_haar", seg=14, rings=8)      # Dutt
    m.tube_path([P(0.0019 * math.cos(a), 0.0608 + 0.0006 * math.sin(a * 3), -0.0016 + 0.0017 * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 19)],
                r(0.00022), "su_tutu", closed=True, seg=5)    # Haarband
    # Diadem
    dia = [P(0.0027 * math.cos(a), 0.0604 + 0.0004 * math.sin(a), 0.0014 + 0.0027 * math.sin(a)) for a in np.linspace(0.25, math.pi - 0.25, 11)]
    m.tube_path(dia, r(0.00018), "su_gold", closed=False, seg=5)
    m.ellipsoid(P(0, 0.0614, 0.0041), (r(0.0004), r(0.0006), r(0.0002)), "su_gold", seg=8, rings=5)
    # Augen und Mund (zart)
    for sx in (-1, 1):
        m.ellipsoid(P(sx * 0.00105, 0.0580, 0.00445), (r(0.00030), r(0.00012), r(0.00008)), "su_haar", seg=8, rings=4, axis=(0, 0, 1), deg=-sx * 8)
    m.ellipsoid(P(0, 0.0559, 0.0046), (r(0.00032), r(0.00011), r(0.00008)), "su_lippe", seg=8, rings=4)
    # Arme: Schulter - Ellbogen - Handgelenk - Finger, runde ovale Haltung ueber dem Kopf (fuenfte Position)
    for sx in (-1, 1):
        arm = [P(sx * 0.0041, 0.0502, 0.0012), P(sx * 0.0068, 0.0540, 0.0018), P(sx * 0.0086, 0.0598, 0.0026),
               P(sx * 0.0075, 0.0660, 0.0030), P(sx * 0.0045, 0.0700, 0.0030), P(sx * 0.0016, 0.0712, 0.0028)]
        m.loft(arm, [r(0.00115), r(0.00102), r(0.00080), r(0.00072), r(0.00052), r(0.00036)], "su_hautd", seg=10, sub=4)
    # Tutu: mehrere gewellte Tuell-Lagen (Teller-Tutu) und Mittelteil
    for i, (ro, yo) in enumerate(((0.0172, 0.0337), (0.0165, 0.0341), (0.0155, 0.0345), (0.0140, 0.0349))):
        m.ruffle(P(0, yo, 0), r(0.0030), r(ro), "su_tutu", waves=19 + i * 2, amp=r(0.0007), droop=r(0.0008 - i * 0.0002),
                 scal=0.02, seg=110, rings=4, thick=r(0.00025))
    for k in range(18):                       # goldene Paillettenpunkte auf der oberen Lage
        a = k * 2 * math.pi / 18
        m.ellipsoid(P(0.0105 * math.cos(a), 0.03515, 0.0105 * math.sin(a)), (r(0.00035), r(0.00008), r(0.00035)), "su_gold", seg=6, rings=3)


def spieluhr():
    """Edle Spieluhr: dunkles, fein gemasertes Holz mit Goldintarsien und Goldbeschlaegen, innen roter Samt.
    Beim Abspielen klappt der Deckel (mit Spiegel) auf, die Ballerina dreht sich, die Spielwalze und der
    Aufziehschluessel drehen sich mit."""
    m = Mesh()
    W, D, H, LH = 0.22, 0.15, 0.075, 0.05
    wt = 0.009                 # Wandstaerke
    yb = 0.014                 # Fuesse
    top = yb + H
    fy = top - 0.022           # Boden des Innenraums; die Ballerina faehrt aus einem Loch darin hoch
    lift = 0.050                 # Hub (tief genug, dass auch der Rock unter dem Boden verschwindet) der Ballerina (oben: Podest buendig mit dem Boden)
    eps = 0.0010              # Abstand der Intarsienfelder zur Holzflaeche (gegen Flackern)
    # Fuesse: goldene Kugel-Fuesse mit Kragen
    for x in (-W / 2 + 0.016, W / 2 - 0.016):
        for z in (-D / 2 + 0.016, D / 2 - 0.016):
            m.lathe([x, 0, z], Y, [(0.0, 0.0), (0.006, 0.0), (0.0085, 0.004), (0.008, 0.008), (0.005, 0.011), (0.0065, 0.0125), (0.0065, yb), (0.0, yb)],
                    "su_gold", seg=20)
    # Korpus (hohl): Boden, vier Waende
    m.rbox(0, yb, 0, W, 0.0008, D, 0.0003, "su_holz", seg=1)      # Bodenplatte (darueber Schacht und Samtboden)
    m.rbox(0, yb, D / 2 - wt / 2, W, H, wt, 0.002, "su_holz", seg=2)
    m.rbox(0, yb, -D / 2 + wt / 2, W, H, wt, 0.002, "su_holz", seg=2)
    for sx in (-1, 1):
        m.rbox(sx * (W / 2 - wt / 2), yb, 0, wt, H, D - 0.001, 0.002, "su_holz", seg=2)
    # Samtauskleidung innen
    m.rbox(0, fy, D / 2 - wt - 0.0006, W - 2 * wt, top - fy - 0.002, 0.0012, 0.0005, "su_samt", seg=1)
    m.rbox(0, fy, -D / 2 + wt + 0.0006, W - 2 * wt, top - fy - 0.002, 0.0012, 0.0005, "su_samt", seg=1)
    for sx in (-1, 1):
        m.rbox(sx * (W / 2 - wt - 0.0006), fy, 0, 0.0012, top - fy - 0.002, D - 2 * wt, 0.0005, "su_samt", seg=1)
    # Goldleisten: Sockel und Oberkante Korpus
    m.sweep_rect(0, yb - 0.001, 0, W, D, 0.003, _profil_sockel(), "su_gold")
    m.sweep_rect(0, top - 0.005, 0, W, D, 0.003, _profil_kante(), "su_gold")
    # Intarsienfelder Korpus
    fy0, fy1 = yb + 0.0068, top - 0.0058
    pw, sw = 0.196, 0.126
    m.quad_raw("su_ia_front", [-pw / 2, fy0, D / 2 + eps], [pw / 2, fy0, D / 2 + eps], [pw / 2, fy1, D / 2 + eps], [-pw / 2, fy1, D / 2 + eps])
    m.quad_raw("su_ia_front", [pw / 2, fy0, -D / 2 - eps], [-pw / 2, fy0, -D / 2 - eps], [-pw / 2, fy1, -D / 2 - eps], [pw / 2, fy1, -D / 2 - eps])
    m.quad_raw("su_ia_seite", [W / 2 + eps, fy0, sw / 2], [W / 2 + eps, fy0, -sw / 2], [W / 2 + eps, fy1, -sw / 2], [W / 2 + eps, fy1, sw / 2])
    m.quad_raw("su_ia_seite", [-W / 2 - eps, fy0, -sw / 2], [-W / 2 - eps, fy0, sw / 2], [-W / 2 - eps, fy1, sw / 2], [-W / 2 - eps, fy1, -sw / 2])
    # Eckbeschlaege (senkrechte Goldkanten mit Knoepfen)
    for sx in (-1, 1):
        for sz in (-1, 1):
            m.cyl_axis([sx * (W / 2 - 0.003), yb + 0.004, sz * (D / 2 - 0.003)], Y, 0.0046, H - 0.007, "su_gold", "su_gold", seg=20)
    # Schloss-Schild vorn mit Schluesselloch
    sy = yb + H * 0.5
    m.lathe([0, sy, D / 2], (0, 0, 1), [(0.0, 0.0), (0.011, 0.0), (0.011, 0.0012), (0.0095, 0.0022), (0.0, 0.0024)], "su_gold", seg=28)
    m.ellipsoid([0, sy + 0.0012, D / 2 + 0.0025], (0.0016, 0.0016, 0.0003), "su_dunkel", seg=10, rings=4)
    m.quad_raw("su_dunkel", [-0.0008, sy - 0.0035, D / 2 + 0.00255], [0.0008, sy - 0.0035, D / 2 + 0.00255], [0.0005, sy + 0.001, D / 2 + 0.00255], [-0.0005, sy + 0.001, D / 2 + 0.00255])
    # Trennwand: vorne Fach mit Spielwerk
    zdiv = D / 2 - wt - 0.034
    m.rbox(0, fy, zdiv, W - 2 * wt, top - 0.013 - fy, 0.004, 0.001, "su_holz", seg=1)
    m.rbox(0, top - 0.013, zdiv, W - 2 * wt, 0.0025, 0.0055, 0.001, "su_gold", seg=1)
    zc = (zdiv + D / 2 - wt) / 2
    pf = top - 0.019           # erhoehter Boden im vorderen Fach
    m.rbox(0, fy, zc + 0.001, W - 2 * wt - 0.003, pf - fy, D / 2 - wt - zdiv - 0.004, 0.001, "su_samt", seg=1)
    # Spielwerk: Grundplatte, Kamm, drehende Walze mit Stiften; rechts ein Samtkissen
    m.rbox(-0.045, pf, zc, 0.09, 0.0025, 0.026, 0.001, "su_gold", seg=1)
    wy = pf + 0.0095
    m.cyl_axis([-0.040, wy, zc - 0.002], (0, 0, 1), 0.0, 0.0, "su_gold", "su_gold", seg=4) if False else None
    for sx in (-0.083, -0.012):
        m.rbox(sx, pf + 0.002, zc - 0.002, 0.004, 0.0105, 0.008, 0.001, "su_gold", seg=1)
    with m.group("walze", type="rotate", axis=[1, 0, 0], pivot=[0, wy, zc - 0.002], deg_per_s=40, trigger="play"):
        m.cyl_axis([-0.080, wy, zc - 0.002], (1, 0, 0), 0.0058, 0.065, "su_walze", "su_gold", seg=24)
    for i in range(22):                        # Stahlkamm vor der Walze
        x = -0.078 + i * 0.0029
        L = 0.012 - i * 0.00022
        m.rbox(x, wy - 0.0012, zc + 0.0058 + L / 2, 0.0021, 0.0009, L, 0.0003, "su_stahl", seg=1)
    m.rbox(-0.046, wy - 0.0035, zc + 0.0060 + 0.012, 0.070, 0.004, 0.006, 0.001, "su_stahl", seg=1)
    m.rbox(0.045, pf, zc, 0.08, 0.009, 0.026, 0.004, "su_samt", seg=3)
    for k in range(3):
        m.rbox(0.020 + k * 0.025, pf + 0.0088, zc, 0.0008, 0.0006, 0.024, 0.0003, "su_dunkel", seg=1)
    # Deckel (hohl, klappt hinten auf), innen Spiegel im Goldrahmen
    with m.group("deckel", type="swing", axis=[1, 0, 0], pivot=[0, top, -D / 2], angle=-105, duration=1.6, trigger="play"):
        pt = 0.006
        m.rbox(0, top + LH - pt, 0, W, pt, D, 0.003, "su_holz", seg=2)
        m.rbox(0, top, D / 2 - wt / 2, W, LH - pt + 0.001, wt, 0.002, "su_holz", seg=2)
        m.rbox(0, top, -D / 2 + wt / 2, W, LH - pt + 0.001, wt, 0.002, "su_holz", seg=2)
        for sx in (-1, 1):
            m.rbox(sx * (W / 2 - wt / 2), top + 0.0004, 0, wt - 0.0004, LH - pt + 0.0002, D - 2 * wt + 0.002, 0.002, "su_holz", seg=2)   # zwischen Vorder- und Rueckwand, keine deckungsgleichen Ecken
        m.sweep_rect(0, top, 0, W, D, 0.003, _profil_kante(), "su_gold")
        m.sweep_rect(0, top + LH - 0.006, 0, W, D, 0.003, _profil_kante(0.0062, 0.0048), "su_gold")
        ly0, ly1 = top + 0.0055, top + LH - 0.0065
        m.quad_raw("su_ia_lidfront", [-pw / 2, ly0, D / 2 + eps], [pw / 2, ly0, D / 2 + eps], [pw / 2, ly1, D / 2 + eps], [-pw / 2, ly1, D / 2 + eps])
        m.quad_raw("su_ia_lidfront", [pw / 2, ly0, -D / 2 - eps], [-pw / 2, ly0, -D / 2 - eps], [-pw / 2, ly1, -D / 2 - eps], [pw / 2, ly1, -D / 2 - eps])
        m.quad_raw("su_ia_lidseite", [W / 2 + eps, ly0, sw / 2], [W / 2 + eps, ly0, -sw / 2], [W / 2 + eps, ly1, -sw / 2], [W / 2 + eps, ly1, sw / 2])
        m.quad_raw("su_ia_lidseite", [-W / 2 - eps, ly0, -sw / 2], [-W / 2 - eps, ly0, sw / 2], [-W / 2 - eps, ly1, sw / 2], [-W / 2 - eps, ly1, -sw / 2])
        yt = top + LH + eps
        m.quad_raw("su_ia_deckel", [-pw / 2, yt, sw / 2], [pw / 2, yt, sw / 2], [pw / 2, yt, -sw / 2], [-pw / 2, yt, -sw / 2])
        for sx in (-1, 1):
            for sz in (-1, 1):
                m.cyl_axis([sx * (W / 2 - 0.003), top + 0.003, sz * (D / 2 - 0.003)], Y, 0.0046, LH - 0.007, "su_gold", "su_gold", seg=20)
        # Schliesse vorn
        m.rbox(0, top - 0.006, D / 2 + 0.0025, 0.008, 0.014, 0.002, 0.001, "su_gold", seg=1)   # Rueckseite 1.5 mm vor der Intarsie (nicht deckungsgleich)
        # Innen: Samt an den Waenden, Spiegel mit Goldrahmen unter der Deckplatte
        # Nur EINE Samtflaeche, 0.8 mm unter der Deckplatte und an allen Seiten 1 mm in die Waende hineingezogen:
        # vorher lagen eine Samtplatte (Kanten deckungsgleich mit den Wandinnenseiten) und 0.4 mm darunter eine
        # zweite Samtflaeche uebereinander -> Flackern und helle Punkte an den Raendern.
        yi = top + LH - pt
        ys = yi - 0.0008
        mw, md = W - 2 * wt + 0.002, D - 2 * wt + 0.002
        m.quad_raw("su_samt", [-mw / 2, ys, -md / 2], [mw / 2, ys, -md / 2], [mw / 2, ys, md / 2], [-mw / 2, ys, md / 2])
        # (Der fruehere goldene Innenrahmen zeigte im Spiel nur seine Rueckseite: unsichtbar bis auf eine Reihe
        #  heller Punkte im Samt. Entfernt.)
    # Ballerina auf goldenem Podest (dreht sich nur bei Musik)
    bz = (-D / 2 + wt + zdiv) / 2
    # Samtboden mit rundem Loch, darunter ein dunkler Schacht, in dem die Ballerina bei geschlossenem Deckel steckt
    hr = 0.0235                # Loch etwas groesser als der Rock (0.022)
    hw, hd = (W - 2 * wt) / 2, (D - 2 * wt) / 2
    nseg = 48
    yfl = fy + 0.0008
    def edge(a):
        """Schnittpunkt des Strahls vom Lochmittelpunkt mit dem Innenrand; liefert Punkt und Wand (x/z, Vorzeichen)."""
        dx, dz = math.cos(a), math.sin(a)
        tx = hw / max(abs(dx), 1e-9)
        tz = ((hd - bz) if dz > 0 else (hd + bz)) / max(abs(dz), 1e-9)
        if tx <= tz:
            return [dx * tx, yfl, bz + dz * tx], ("x", 1 if dx > 0 else -1)
        return [dx * tz, yfl, bz + dz * tz], ("z", 1 if dz > 0 else -1)
    for i in range(nseg):
        a0, a1 = 2 * math.pi * i / nseg, 2 * math.pi * (i + 1) / nseg
        ca = lambda a: [hr * math.cos(a), yfl, bz + hr * math.sin(a)]
        (e0, w0), (e1, w1) = edge(a0), edge(a1)
        m.quad("su_samt", ca(a0), e0, e1, ca(a1), [0, 1, 0], [[0.5, 0.5], [0, 0], [1, 0], [0.5, 0.5]])
        if w0 != w1:                           # Ecke: Dreieck bis in die Ecke, sonst bleibt sie schwarz
            sxw = w0[1] if w0[0] == "x" else w1[1]
            szw = w0[1] if w0[0] == "z" else w1[1]
            corner = [sxw * hw, yfl, szw * hd]
            m.add("su_samt", [e0, corner, e1], [0, 1, 0], [[0, 0], [1, 0], [1, 1]])
        sh0, sh1 = yb + 0.0008, yfl
        p_ = lambda a, yy: [hr * math.cos(a), yy, bz + hr * math.sin(a)]
        m.quad("su_dunkel", p_(a1, sh0), p_(a0, sh0), p_(a0, sh1), p_(a1, sh1), [[-math.cos(a1), 0, -math.sin(a1)], [-math.cos(a0), 0, -math.sin(a0)],
               [-math.cos(a0), 0, -math.sin(a0)], [-math.cos(a1), 0, -math.sin(a1)]], [[0, 0], [1, 0], [1, 1], [0, 1]])
    m.lathe([0, yfl - 0.0006, bz], Y, [(hr + 0.0035, 0.0), (hr + 0.0035, 0.0008), (hr + 0.0005, 0.0012), (hr, 0.0006)], "su_gold", seg=48)   # Goldring
    with m.group("ballerina", type="rotate", axis=[0, 1, 0], pivot=[0, fy, bz], deg_per_s=60, trigger="play",
                 lift=lift, lift_delay=1.3, lift_duration=1.2):
        p0 = yfl - lift - 0.0030
        m.lathe([0, p0, bz], Y, [(0.0, 0.0), (hr - 0.0008, 0.0), (hr - 0.0008, 0.0030), (0.0, 0.0030)], "su_gold", seg=48)   # Podest fuellt das Loch, oben buendig im Boden
        _ballerina(m, [0, p0 + 0.0030, bz], 1.25)
    # Aufziehschluessel rechts (dreht sich langsam)
    kx, ky = W / 2 + 0.002, yb + H * 0.5
    with m.group("schluessel", type="rotate", axis=[1, 0, 0], pivot=[kx, ky, 0], deg_per_s=45, trigger="play"):
        m.cyl_axis([kx, ky, 0], (1, 0, 0), 0.0025, 0.012, "su_gold", "su_gold", seg=12)
        m.sphere([kx + 0.012, ky, 0], 0.0035, "su_gold", 12)
        for sgn in (-1, 1):
            loop = [[kx + 0.013, ky + sgn * (0.003 + 0.007 * (1 - math.cos(a)) / 2 * 1.6), 0.0065 * math.sin(a)] for a in np.linspace(0, 2 * math.pi, 17)]
            m.tube_path(loop, 0.0015, "su_gold", closed=True, seg=8)
    # dezentes, neutrales Licht im Inneren (leuchtet bei Musik, damit man die Spieluhr auch nachts sieht)
    # (frueher 14 mm ueber dem Boden direkt vor den Beinen: Podest und Beine ueberstrahlt. Jetzt ueber dem Kasten,
    #  leicht vor der Figur, schwaecher und weiter gestreut -> gleichmaessiger, blendet nicht)
    m.anim["lights"] = [{"type": "point", "pos": [0.0, top + 0.045, bz + 0.035], "color": [1.0, 0.80, 0.55], "intensity": 5, "range": 0.32,
                         "shadows": False}]
    m.anim["colliders"] = [[0, (top + LH) / 2, 0, W + 0.02, top + LH, D + 0.02]]
    return m


# ----------------------------------------------------------------------
def _pfeife(m, x, z, y0, L, r, mat="og_zinn"):
    """Orgelpfeife: kegeliger Fuss, glatter Koerper, oben offen. Bei den Prospektpfeifen (ko_zinn) ist der Pfeifenmund
    Teil der Rohroberflaeche: ein Ring mit Labium-Textur direkt ueber dem Fuss (keine aufgesetzte Flaeche)."""
    foot = min(0.24, L * 0.2)
    if mat != "ko_zinn":
        m.lathe([x, y0, z], Y, [(0.0, 0.0), (r * 0.15, 0.0), (r * 0.94, foot), (r, foot + 0.008), (r, L), (r * 0.88, L), (r * 0.88, L - 0.012), (0.0, L - 0.012)],
                [mat, mat, mat, mat, "og_dunkel", "og_dunkel", "og_dunkel"], seg=18)
        return
    # Echter Pfeifenmund: vorn ein Ausschnitt (Mundspalt) im Rohr; Unter- und Oberlabium sind flachgedrueckte,
    # spitz zulaufende Flaechen (Unterlabium nach unten, Oberlabium nach oben). Dahinter eine dunkle Kernflaeche,
    # damit man durch den Spalt ins dunkle Innere schaut. Vorn (+z) liegt bei t = pi.
    seg = 48
    al = 2 * math.pi * 5 / seg                     # halbe Mundbreite (37.5 Grad) -> Mundbreite ca. 1.2 r
    ya = foot + 0.006
    hl, hm, hu = r * 1.0, r * 0.42, r * 1.7         # Unterlabium, Mundhoehe, Oberlabium
    ym0, ym1 = ya + hl, ya + hl + hm
    ye = ym1 + hu
    tile = geo.MATERIALS[mat][1] or 1.0
    m.lathe([x, y0, z], Y, [(0.0, 0.0), (r * 0.15, 0.0), (r, foot), (r, ya)], mat, seg=seg)
    ys = [ya + hl * k / 5 for k in range(6)] + [ym1 + hu * k / 8 for k in range(9)]
    def a_eff(yy):
        if yy <= ym0:
            return al * (yy - ya) / hl
        if yy >= ym1:
            return al * max(0.0, 1 - (yy - ym1) / hu)
        return al
    def pt(t, yy):
        ph = t - math.pi
        ae = a_eff(yy)
        if abs(ph) < ae - 1e-9:                    # flachgedrueckt: Punkt auf der Sehne bei +-ae
            return [x + r * math.sin(ph), y0 + yy, z + r * math.cos(ae)], [0.0, 0.0, 1.0]
        return [x + r * math.sin(ph), y0 + yy, z + r * math.cos(ph)], [math.sin(ph), 0.0, math.cos(ph)]
    rows = [(ys[k], ys[k + 1]) for k in range(5)] + [(ym0, ym1)] + [(ys[k], ys[k + 1]) for k in range(6, 14)]
    for (ya_, yb2) in rows:
        for k in range(seg):
            t0, t1 = 2 * math.pi * k / seg, 2 * math.pi * (k + 1) / seg
            if ya_ >= ym0 - 1e-9 and yb2 <= ym1 + 1e-9 and abs((t0 + t1) / 2 - math.pi) < al:
                continue                            # Mundspalt offen
            (p00, n00), (p10, n10) = pt(t0, ya_), pt(t1, ya_)
            (p11, n11), (p01, n01) = pt(t1, yb2), pt(t0, yb2)
            m.quad(mat, p00, p10, p11, p01, [n00, n10, n11, n01],
                   [[t0 * r / tile, ya_ / tile], [t1 * r / tile, ya_ / tile], [t1 * r / tile, yb2 / tile], [t0 * r / tile, yb2 / tile]])
    # dunkles Inneres hinter dem Spalt: geschlossene, nach innen gerichtete Dose (man sieht nicht durch das Rohr)
    # Querschnitt wie das Rohr am Mund (vorn flach, 0.985-fach): liegt ringsum an, auch schraeg gesehen bleibt kein Schlitz
    yk0, yk1 = ym0 - r * 0.1, ym1 + r * 0.1
    def innen(t):
        ph = t - math.pi
        return x + 0.985 * r * math.sin(ph), z + 0.985 * r * (math.cos(al) if abs(ph) < al - 1e-9 else math.cos(ph))
    uv3 = [[0, 0], [1, 0], [1, 1]]
    for k in range(seg):
        t0, t1 = 2 * math.pi * k / seg, 2 * math.pi * (k + 1) / seg
        (ax, az), (bx, bz) = innen(t0), innen(t1)
        for yy, ny in ((yk0, 1.0), (yk1, -1.0)):                # Boden (sichtbar von oben) und Decke (von unten)
            m.add("og_dunkel", [[x, y0 + yy, z], [ax, y0 + yy, az], [bx, y0 + yy, bz]], [0.0, ny, 0.0], uv3)
        if abs((t0 + t1) / 2 - math.pi) > al:                    # Wand, nach innen gerichtet
            n0 = geo._norm(np.array([x - ax, 0.0, z - az])); n1 = geo._norm(np.array([x - bx, 0.0, z - bz]))
            m.quad("og_dunkel", [bx, y0 + yk0, bz], [ax, y0 + yk0, az], [ax, y0 + yk1, az], [bx, y0 + yk1, bz], [n1, n0, n0, n1],
                   [[0, 0], [1, 0], [1, 1], [0, 1]])
    m.lathe([x, y0 + ye, z], Y, [(r, 0.0), (r, L - ye), (r * 0.88, L - ye), (r * 0.88, L - ye - 0.012), (0.0, L - ye - 0.012)],
            [mat, "og_dunkel", "og_dunkel", "og_dunkel"], seg=seg)      # oben dunkel geschlossen (von der Empore kein Durchblick)


def _fiale(m, x, y, z, s=0.07):
    """Spitztuermchen: vierkantige Pyramide mit Kragen."""
    m.rbox(x, y, z, s * 1.25, 0.03, s * 1.25, 0.006, "og_holz", seg=1)
    with m.xform((0, 1, 0), 45, pivot=(x, y, z)):
        m.lathe([x, y + 0.03, z], Y, [(0.0, 0.0), (s * 0.85, 0.0), (s * 0.55, s * 1.2), (0.0, s * 2.6)], "og_holz", seg=4)


def _kerze(m, x, y, z, flame, arm=0.08):
    """Kerze auf Messinghalter, Arm ragt nach vorn."""
    m.rbox(x, y - 0.012, z + arm / 2, 0.012, 0.012, arm, 0.004, "og_messing", seg=1)
    m.lathe([x, y, z + arm], Y, [(0.0, 0.0), (0.035, 0.0), (0.038, 0.008), (0.012, 0.006), (0.0, 0.006)], "og_messing", seg=16)
    m.cyl_axis([x, y + 0.006, z + arm], Y, 0.013, 0.09, "og_kerze", "og_kerze", seg=12)
    m.ellipsoid([x, y + 0.112, z + arm], (0.008, 0.02, 0.008), flame, seg=10, rings=8)


def kirchenorgel():
    """Kirchenorgel nach SUFs eigenem Bau, aber kleiner: dunkles Holzgehaeuse mit Mittelturm und geschwungener Krone,
    zwei Seitentuerme mit Spitztuermchen, Pfeifenfelder, ein durchgehender Querriegel,
    Spieltisch mit zwei Manualen (Unterkante ca. 0.85 m = 1.7 Bloecke), Registerzuegen, Notenstaender mit
    Liedblatt und Pedal. Ohne Rueckwand und ohne Bank (bauen die Spieler selbst). Rueckseite z = -0.6."""
    m = Mesh()
    BW, BD, BH = 2.6, 0.62, 1.05       # Sockel
    z0, zf = -0.6, 0.02
    # ---- Sockel links und rechts, Arkadenfelder vorn
    for sx in (-1, 1):
        cx = sx * (0.45 + (BW / 2 - 0.45) / 2)
        wseg = BW / 2 - 0.45
        m.rbox(cx, 0, (z0 + zf) / 2, wseg, BH, BD, 0.01, "og_holz", seg=1)
        x0, x1 = (0.45, BW / 2 - 0.02) if sx > 0 else (-BW / 2 + 0.02, -0.45)
        n_ = round((x1 - x0) / 0.12)
        m.quad_raw("og_arkade", [x0, 0.06, zf + 0.001], [x1, 0.06, zf + 0.001], [x1, BH - 0.06, zf + 0.001], [x0, BH - 0.06, zf + 0.001],
                   [[0, 0], [n_, 0], [n_, 1], [0, 1]])
        m.rbox(cx, 0, zf + 0.01, wseg + 0.02, 0.06, 0.04, 0.01, "og_holz", seg=1)
    # ---- Mitte hinten (hinter dem Spieltisch) und Kaempfergesims ueber die ganze Breite
    m.rbox(0, 0, (z0 - 0.25) / 2, 0.9, BH, -0.25 - z0, 0.01, "og_holz", seg=1)
    for sx in (-1, 1):                 # Kaempfergesims links und rechts (Mitte bleibt fuer den Spieltisch frei)
        wq = BW / 2 + 0.03 - 0.45
        m.rbox(sx * (0.45 + wq / 2), BH, (z0 + zf + 0.06) / 2, wq, 0.07, BD + 0.08, 0.015, "og_holz", seg=2)
        m.rbox(sx * (0.45 + (wq - 0.03) / 2), BH + 0.07, (z0 + zf) / 2, wq - 0.03, 0.025, BD, 0.008, "og_holz", seg=1)
    m.rbox(0, BH + 0.07, -0.42, 0.90, 0.025, 0.36, 0.008, "og_holz", seg=1)
    m.rbox(0, 1.20, -0.20, 0.86, 0.03, 0.06, 0.008, "og_holz", seg=1)      # Abschluss ueber der Registerwand
    dy = BH - 0.92
    with m.xform((0, 1, 0), 0, move=(0, dy, 0)):
        yp = 0.92 + 0.095                  # Pfeifenfuesse (vor der Verschiebung)
        for sx in (-1, 1):                 # schmale Seitenwangen der Tuerme
            m.rbox(sx * (BW / 2 - 0.025), yp, -0.27, 0.05, 1.60, 0.45, 0.01, "og_holz", seg=1)
        # Krone ueber dem Mittelturm (geschwungen), steht frei auf den Pfosten
        prof = [(-0.62, 2.35), (0.62, 2.35)]
        for x in np.linspace(0.62, -0.62, 41):
            u = abs(x) / 0.62
            prof.append((x, 2.35 + 1.05 * (0.5 + 0.5 * math.cos(math.pi * u)) ** 0.75))
        m.extrude_front(prof, -0.40, -0.34, "og_holz", "og_holz", bevel=0.01)
        m.rbox(0, 2.30, -0.37, 0.88, 0.06, 0.08, 0.01, "og_holz", seg=1)
        # Pfeifen
        for i in range(7):
            x = -0.30 + i * 0.10
            _pfeife(m, x, -0.27, yp, 1.75 + 0.55 * (1 - abs(i - 3) / 3) ** 1.2, 0.042)
        for i in range(13):
            x = -0.36 + i * 0.06
            _pfeife(m, x, -0.10, yp, 1.05 + 0.75 * (1 - abs(i - 6) / 6), 0.026)
        for sx in (-1, 1):
            for i in range(8):
                _pfeife(m, sx * (0.47 + i * 0.054), -0.10, yp, 1.05 + 0.06 * i, 0.025)
            for i in range(5):
                _pfeife(m, sx * (0.94 + i * 0.075), -0.12, yp, 1.55 + 0.25 * (1 - abs(i - 2) / 2), 0.034)
        # Lisenen mit Spitztuermchen
        for sx in (-1, 1):
            for px, top in ((0.415, 2.45), (0.885, 2.75), (BW / 2 - 0.03, 2.75)):
                m.rbox(sx * px, yp - 0.02, -0.02, 0.07, top - yp, 0.08, 0.008, "og_holz", seg=1)
                _fiale(m, sx * px, top, -0.02)
        # ein durchgehender Querriegel vor den Pfeifen
        m.rbox(0, 1.86, 0.035, BW - 0.04, 0.04, 0.035, 0.008, "og_holz", seg=1)
        # 2 Kerzen an den inneren Pfosten
        _kerze(m, -0.415, 1.92, 0.04, "og_flamme1", arm=0.06)
        _kerze(m, 0.415, 1.92, 0.04, "og_flamme2", arm=0.06)
    # ---- Spieltisch (Manuale: untere Oberkante 0.85 m, obere 0.93 m)
    m.rbox(0, 0, -0.04, 0.86, 0.06, 0.52, 0.01, "og_holz", seg=1)                 # Podest
    for sx in (-1, 1):
        m.rbox(sx * 0.42, 0.06, -0.08, 0.06, 1.02, 0.44, 0.01, "og_holz", seg=1)   # Seitenwangen
    m.rbox(0, 0.06, -0.29, 0.78, 1.0, 0.02, 0.003, "og_dunkel", seg=1)             # dunkler Fussraum
    m.rbox(0, 0.74, -0.10, 0.80, 0.08, 0.40, 0.008, "og_holz", seg=1)             # Unterkasten
    for k, (y, z) in enumerate(((0.818, 0.02), (0.898, -0.06))):
        m.rbox(0, y, z - 0.03, 0.80, 0.03, 0.16, 0.004, "og_holz", seg=1)
        m.quad_raw("og_tasten", [-0.34, y + 0.032, z + 0.06], [0.34, y + 0.032, z + 0.06], [0.34, y + 0.032, z - 0.06], [-0.34, y + 0.032, z - 0.06])
        m.rbox(0, y + 0.03, z + 0.058, 0.68, 0.006, 0.006, 0.001, "og_elfenbein", seg=1)
        wk = 0.68 / 29
        for i in range(28):
            if i % 7 in (2, 6):
                continue
            m.rbox(-0.34 + (i + 1) * wk, y + 0.032, z - 0.02, wk * 0.55, 0.012, 0.075, 0.002, "og_dunkel", seg=1)
    m.rbox(0, 0.92, -0.20, 0.80, 0.28, 0.04, 0.006, "og_holz", seg=1)              # Registerwand
    for sx in (-1, 1):
        for row in range(3):
            for col in range(3):
                x = sx * (0.20 + col * 0.07)
                y = 0.99 + row * 0.07
                m.cyl_axis([x, y, -0.18], (0, 0, 1), 0.007, 0.035, "og_holz", "og_holz", seg=10)
                m.cyl_axis([x, y, -0.145], (0, 0, 1), 0.016, 0.012, "og_elfenbein", "og_elfenbein", seg=16)
    # Notenstaender mit aufgeschlagenem Liedblatt
    with m.xform((1, 0, 0), -12, pivot=(0, 0.975, -0.105)):
        m.rbox(0, 0.975, -0.11, 0.32, 0.24, 0.012, 0.004, "og_holz", seg=1)
        m.rbox(0, 0.975, -0.092, 0.34, 0.018, 0.035, 0.004, "og_holz", seg=1)
        m.quad_raw("og_noten", [-0.15, 0.994, -0.1035], [0.15, 0.994, -0.1035], [0.15, 1.20, -0.1035], [-0.15, 1.20, -0.1035])
    # Pedal
    m.rbox(0, 0.06, 0.08, 0.80, 0.03, 0.10, 0.005, "og_holz", seg=1)
    for i in range(13):
        m.rbox(-0.36 + i * 0.06, 0.065, -0.05, 0.035, 0.03, 0.42, 0.005, "og_holz" if i % 2 == 0 else "og_elfenbein", seg=1)
    for i in (1, 3, 6, 8, 10):
        m.rbox(-0.36 + i * 0.06 - 0.03, 0.095, -0.14, 0.03, 0.03, 0.18, 0.005, "og_dunkel", seg=1)
    # 2 Kerzen seitlich am Spieltisch (beleuchten die Noten)
    _kerze(m, -0.42, 1.08, 0.02, "og_flamme2", arm=0.08)
    _kerze(m, 0.42, 1.08, 0.02, "og_flamme1", arm=0.08)
    m.material_anim("og_flamme1", type="pulse", period=0.43, min=0.75, max=1.0)
    m.material_anim("og_flamme2", type="pulse", period=0.31, min=0.72, max=1.0, phase=0.4)
    m.anim["colliders"] = [[0, 1.5, -0.29, BW + 0.06, 3.0, 0.66], [0, 0.55, 0.0, 0.9, 1.1, 0.3]]
    return m


# ----------------------------------------------------------------------
def _goldrahmen_vorn(m, cx, cy, z, w, h, prof=None):
    """Umlaufender Goldrahmen auf einer Vorderflaeche (Mitte cx/cy, Ebene z), aus einem Stueck."""
    with m.xform((1, 0, 0), 90, pivot=(0, cy, z)):
        m.sweep_rect(cx, cy, z, w, h, 0.004, prof or [(-0.004, 0.0)] + [(-0.004 + 0.008 * (1 - math.cos(math.pi * k / 8)) / 2, 0.006 * math.sin(math.pi * k / 8)) for k in range(1, 9)],
                     "su_gold")


def _schnecke(m, cx, cy, z, r0, a0, turns, sgn, rt=0.006, n=40):
    pts = []
    for k in range(n + 1):
        t = k / n
        a = a0 + sgn * t * turns * 2 * math.pi
        r = r0 * (1 - 0.8 * t)
        pts.append([cx + r * math.cos(a), cy + r * math.sin(a), z])
    m.tube_path(pts, rt, "su_gold", closed=False, seg=6)
    m.sphere(pts[-1], rt * 1.6, "su_gold", 8)
    return pts


def _schleier(m, x0, x1, yb0, yb1, yt, z):
    """Goldenes Schleierwerk ueber den Pfeifen: Rankenbogen zwischen schraeger Unterkante und Gesims."""
    n = max(2, int(round(abs(x1 - x0) / 0.13)))
    m.tube_path([[x0, yb0, z], [x1, yb1, z]], 0.007, "su_gold", closed=False, seg=6)
    for i in range(n):
        u0, u1 = i / n, (i + 1) / n
        xa, xb = x0 + (x1 - x0) * u0, x0 + (x1 - x0) * u1
        ya, yb = yb0 + (yb1 - yb0) * u0, yb0 + (yb1 - yb0) * u1
        xm, ym = (xa + xb) / 2, (ya + yb) / 2
        hgt = yt - ym
        rr = min(abs(xb - xa) * 0.42, hgt * 0.36)
        _schnecke(m, xm - rr * 0.55, ym + hgt * 0.45, z, rr, -math.pi / 2, 0.85, 1, 0.005)
        _schnecke(m, xm + rr * 0.55, ym + hgt * 0.45, z, rr, -math.pi / 2, 0.85, -1, 0.005)
        m.tube_path([[xm, ym, z], [xm, ym + hgt * 0.2, z]], 0.005, "su_gold", closed=False, seg=6)
        _leaf3d = [[xm, ym + hgt * 0.75, z], [xm - rr * 0.3, ym + hgt * 0.88, z], [xm, yt - 0.01, z], [xm + rr * 0.3, ym + hgt * 0.88, z]]
        m.tube_path(_leaf3d, 0.004, "su_gold", closed=True, seg=5)


def _urne(m, x, y, z, s=1.0):
    m.lathe([x, y, z], Y, [(0.0, 0.0), (0.05 * s, 0.0), (0.05 * s, 0.015 * s), (0.025 * s, 0.03 * s), (0.055 * s, 0.08 * s), (0.045 * s, 0.13 * s),
                           (0.02 * s, 0.15 * s), (0.03 * s, 0.17 * s), (0.008 * s, 0.21 * s), (0.0, 0.23 * s)], "su_gold", seg=20)


def _goldblume(m, cx, cy, z, r):
    """Kleine Blume aus Gold als Relief auf einer Vorderflaeche: 8 spitze Blaetter, dazwischen 8 kleine, runde Mitte."""
    for k in range(8):
        a = k * math.pi / 4 + math.pi / 8
        m.ellipsoid([cx + math.cos(a) * r * 0.55, cy + math.sin(a) * r * 0.55, z + r * 0.06], (r * 0.5, r * 0.16, r * 0.08), "su_gold",
                    seg=10, rings=5, axis=(0, 0, 1), deg=math.degrees(a))
        b = a + math.pi / 8
        m.ellipsoid([cx + math.cos(b) * r * 0.42, cy + math.sin(b) * r * 0.42, z + r * 0.05], (r * 0.3, r * 0.1, r * 0.06), "su_gold",
                    seg=8, rings=4, axis=(0, 0, 1), deg=math.degrees(b))
    m.ellipsoid([cx, cy, z + r * 0.1], (r * 0.2, r * 0.2, r * 0.14), "su_gold", seg=12, rings=6)


def kabinettorgel(NK=29, holz=False):
    """Freier Entwurf: barocke Kabinettorgel. Dunkles Edelholz mit Goldintarsien und Goldleisten, polierte Zinnpfeifen
    (runder Mittelturm, zwei Harfenfelder, zwei Spitztuerme), goldenes Schleierwerk, seitliche Goldranken,
    oben ein goldener Zimbelstern (dreht sich beim Spielen). Spieltisch mit zwei Barock-Manualen
    (Oberkante 0.85 / 0.93 m), Registerzuegen, Notenpult mit Liedblatt, Pedal und zwei Kerzenleuchtern."""
    m = Mesh()
    zB = -0.62
    # ================= Unterbau
    for sx in (-1, 1):
        cx = sx * 0.765                       # Seitenkasten schmal (0.58 .. 0.95), damit das Manual breit sein kann
        zs0, zs1 = zB - 0.005, 0.040                                        # Sockel reicht vorn bis vor die Saeulen
        m.rbox(cx, 0.0, (zs0 + zs1) / 2, 0.41, 0.09, zs1 - zs0, 0.01, "su_holz", seg=1)
        m.sweep_rect(cx, 0.09, (zB + 0.038) / 2, 0.39, 0.038 - zB, 0.006, _profil_kante(0.012, 0.006) + [(-0.005, 0.012), (-0.005, -0.002)], "su_gold")   # Goldrand laeuft um die Saeulen
        m.rbox(cx, 0.09, zB / 2, 0.37, 1.06, -zB, 0.004, "su_holz", seg=1)                         # Seitenkorpus
        # Zwei Holzsaeulen (aussen und neben den Registern), dazwischen eine goldene Blume
        _goldblume(m, sx * 0.82, 0.63, 0.0, 0.034)
        for cxs in (0.913, 0.728):
            cx_, cz_ = sx * cxs, 0.002          # Saeule halb im Korpus, Sockel vorn buendig mit der Ablage darueber
            m.rbox(cx_, 0.09, cz_, 0.068, 0.04, 0.066, 0.005, "su_holz", seg=1)                    # Saeulenfuss auf dem Sockel
            m.lathe([cx_, 0.13, cz_], Y, [(0.032, 0.0), (0.032, 0.010), (0.027, 0.019), (0.029, 0.025), (0.024, 0.033)], "su_holz", seg=28)
            m.lathe([cx_, 0.168, cz_], Y, [(0.0232, -0.008), (0.024, 0.0), (0.022, 0.82), (0.023, 0.872)], "su_holz", seg=28)    # Schaft
            m.lathe([cx_, 0.995, cz_], Y, [(0.023, 0.0), (0.028, 0.005), (0.023, 0.010)], "su_holz", seg=28)
            m.lathe([cx_, 1.040, cz_], Y, [(0.023, 0.0), (0.026, 0.025), (0.034, 0.05), (0.034, 0.058), (0.0, 0.058)], "su_holz", seg=28)
            m.lathe([cx_, 1.072, cz_], Y, [(0.026, 0.0), (0.032, 0.0), (0.037, 0.004), (0.032, 0.008), (0.029, 0.008)], "su_gold", seg=28)
            m.rbox(cx_, 1.098, cz_, 0.079, 0.052, 0.07, 0.005, "su_holz", seg=1)                 # Deckplatte bis unter die Ablage (1.15); aussen 2.5 mm ueber die Korpusseite (sonst deckungsgleich -> Flackern)
        # Registerzuege innen am Korpus (2 Spalten x 4)
        for col in range(2):
            for row in range(4):
                x = sx * (0.615 + col * 0.046); y = 0.80 + row * 0.075
                m.cyl_axis([x, y, 0.0], (0, 0, 1), 0.006, 0.03, "su_holz", "su_holz", seg=8)
                m.cyl_axis([x, y, 0.03], (0, 0, 1), 0.016, 0.01, "og_elfenbein", "og_elfenbein", seg=14)
                m.disc(x, y, 0.0415, 0.007, "su_dunkel", 10)
    # Mitte: Kniebrett hinten, Spieltischplatte
    m.rbox(0, 0.0, (zB - 0.36) / 2, 1.16, 1.15, -0.36 - zB, 0.004, "su_holz", seg=1)
    m.quad_raw("og_ia_knie", [-0.54, 0.14, -0.3585], [0.54, 0.14, -0.3585], [0.54, 0.60, -0.3585], [-0.54, 0.60, -0.3585])   # 1.5 mm vor der Flaeche (kein Flackern)
    # Spieltisch: duenne Tischplatte, darauf zwei Manuale treppenfoermig, seitlich durchgehende Backen (Manualrahmen)
    wk = min(0.034, 0.99 / NK)               # Manualbreite ca. 1 m
    k0 = -NK * wk / 2
    mw = NK * wk + 0.01
    m.rbox(0, 0.785, (-0.36 + 0.205) / 2, 1.16, 0.03, 0.205 + 0.36, 0.004, "su_holz", seg=1)          # Tischplatte
    m.rbox(0, 0.815, 0.025, mw, 0.083, 0.15, 0.003, "su_holz", seg=1)                                 # Unterbau des Obermanuals
    for sx in (-1, 1):                                                                                 # Backen links/rechts
        xc = sx * (mw / 2 + 0.025)
        m.rbox(xc, 0.815, (-0.05 + 0.215) / 2, 0.05, 0.062, 0.265, 0.008, "su_holz", seg=2)            # unten (vor dem Untermanual)
        m.rbox(xc, 0.815, (-0.05 + 0.135) / 2, 0.05, 0.142, 0.185, 0.008, "su_holz", seg=2)            # oben (neben dem Obermanual)
    # Tasten, die sich beim Spielen bewegen (linke Hand Akkord unten, rechte Hand Melodie oben)
    spiel = [  # (Manual, Taste, Obertaste?, Takt/s, Phase)
        (0, 7, False, 0.55, 0.00), (0, 9, False, 0.55, 0.00), (0, 11, False, 0.55, 0.00),
        (0, 10, False, 0.42, 0.50), (0, 12, False, 0.42, 0.50),
        (1, 17, False, 1.30, 0.00), (1, 18, False, 1.10, 0.35), (1, 19, False, 0.90, 0.65),
        (1, 21, False, 1.45, 0.20), (1, 18, True, 0.75, 0.80), (1, 23, False, 1.20, 0.55)]
    ko = (NK - 29) // 2                   # bei mehr Tasten mittig spielen
    spiel = [(mn, ky + ko, ob, ra, ph_) for mn, ky, ob, ra, ph_ in spiel]
    bewegt = {(man, key, ober) for man, key, ober, _r, _p in spiel}
    UH, OH = 0.010, 0.020                 # Hoehe Untertaste / Obertaste
    def unter(i, y, z):
        m.rbox(k0 + (i + 0.5) * wk, y + 0.0325, z + 0.002, wk * 0.9, UH, 0.114, 0.002, "ko_taste", seg=1)
    def ober(i, y, z):
        m.rbox(k0 + (i + 1) * wk, y + 0.0325, z - 0.02, wk * 0.55, OH, 0.075, 0.0025, "ko_obertaste", seg=1)
    for k, (y, z) in enumerate(((0.818, 0.16), (0.898, 0.08))):
        m.rbox(0, y, z - 0.03, mw, 0.03, 0.16, 0.004, "su_holz", seg=1)
        m.rbox(0, y + 0.026, z, mw, 0.006, 0.12, 0.001, "su_dunkel", seg=1)          # Tastenbett
        for i in range(NK):                   # Untertasten (elfenbeinweiss)
            if (k, i, False) not in bewegt:
                unter(i, y, z)
        for i in range(NK - 1):               # Obertasten (schwarz)
            if i % 7 not in (2, 6) and (k, i, True) not in bewegt:
                ober(i, y, z)
        m.rbox(0, y + 0.014, z + 0.0515, mw - 0.02, 0.006, 0.002, 0.001, "su_gold", seg=1)  # Goldleiste unter den Tasten
    for gi, (man, key, ob_, rate, ph) in enumerate(spiel):
        y, z = ((0.818, 0.16), (0.898, 0.08))[man]
        with m.group(f"taste_{gi + 1}", type="pump", axis=[0, -1, 0], travel=0.0045, rate=rate, phase=ph, trigger="play"):
            (ober if ob_ else unter)(key, y, z)
    m.rbox(0, 0.93, -0.20, 1.16, 0.22, 0.03, 0.004, "su_holz", seg=1)                 # Namensbrett
    m.rbox(0, 1.06, -0.185, 0.30, 0.008, 0.004, 0.001, "su_gold", seg=1)
    # Pedal (kurze Oktave): schmale dunkle Untertasten, erhoehte helle Obertasten, kaum vor dem Gehaeuse
    NP = 17
    p0x = -(NP - 1) * 0.048 / 2
    m.rbox(0, 0.0, -0.12, NP * 0.048 + 0.03, 0.035, 0.32, 0.006, "su_holz", seg=1)
    for i in range(NP):
        m.rbox(p0x + i * 0.048, 0.035, -0.12, 0.026, 0.018, 0.30, 0.004, "su_holz", seg=1)
    for i in range(NP - 1):
        if i % 7 in (2, 6):
            continue
        m.rbox(p0x + i * 0.048 + 0.024, 0.053, -0.20, 0.02, 0.022, 0.12, 0.004, "og_elfenbein", seg=1)
    # Kaempfergesims (Seiten) mit Goldwulst
    for sx in (-1, 1):
        m.rbox(sx * 0.775, 1.15, zB / 2 + 0.01, 0.42, 0.06, -zB + 0.06, 0.01, "su_holz", seg=2)
        m.sweep_rect(sx * 0.775, 1.162, zB / 2 + 0.01, 0.42, -zB + 0.06, 0.003, _profil_kante(0.010, 0.006), "su_gold")
    # ================= Fries mit Intarsien, Notenpult davor
    yf0, yf1, zf = 1.21, 1.42, -0.10
    m.rbox(0, 1.15, (zB + zf) / 2, 1.86, yf1 - 1.15, zf - zB, 0.006, "su_holz", seg=1)
    for cx in (-0.62, 0.62):
        _goldblume(m, cx, 1.32, zf, 0.026)
    # Profil beginnt 10 mm unter der Oberkante an der senkrechten Flaeche (oben ist die Kante gerundet -> sonst Spalt)
    m.sweep_rect(0, yf1 - 0.010, (zB + zf) / 2, 1.86, zf - zB, 0.004, _profil_kante(0.040, 0.022), "su_holz")
    # Goldleiste rundum geschlossen: oben 4 mm nach innen und dort senkrecht bis in die Deckplatte (sonst sieht man flach
    # von der Seite durch die offene Innenseite)
    m.sweep_rect(0, yf1 + 0.03, (zB + zf) / 2, 1.86, zf - zB, 0.007, _profil_kante(0.012, 0.03) + [(-0.005, 0.012), (-0.005, 0.004)], "su_gold")
    with m.xform((1, 0, 0), -10, pivot=(0, 1.00, 0.0), move=(0, 0, 0.04)):
        m.rbox(0, 1.00, -0.06, 0.40, 0.32, 0.014, 0.004, "su_holz", seg=1)
        m.rbox(0, 1.00, -0.035, 0.42, 0.02, 0.04, 0.004, "su_gold", seg=1)
        # geschlossenes Notenbuch (Ledereinband, drei Noten auf dem Deckel)
        m.rbox(0, 1.021, -0.0495, 0.21, 0.27, 0.004, 0.0012, "og_buchleder", front="og_buch", seg=1)    # duennes Notenheft, rundum rot
    # Deckplatte: schliesst die hohlen Zierprofile oben und seitlich (greift 5 mm in die Profile, liegt 2.5 mm unter dem Goldrand)
    m.rbox(0, yf1 - 0.012, (zB + zf) / 2, 1.87, 0.0515, zf - zB + 0.01, 0.001, "su_holz", seg=1)
    # ================= Oberbau
    yb = yf1 + 0.042                        # Oberkante Gesims
    yp = yb + 0.03                          # Pfeifenfuesse
    zp = -0.20                              # Pfeifenebene
    def wand(x0, x1, ya, yb_):
        m.extrude_front([(x0, yb - 0.012), (x1, yb - 0.012), (x1, yb_), (x0, ya)], zB + 0.02, zp - 0.05, "su_holz", "su_holz")
    # Mittelturm (rund, ragt vor)
    Rt, ztc = 0.17, zp
    m.lathe([0, yb - 0.10, ztc], Y, [(0.0, 0.0), (0.06, 0.0), (0.10, 0.03), (Rt + 0.02, 0.08), (Rt + 0.05, 0.10), (Rt + 0.05, 0.13), (0.0, 0.13)], "su_holz", seg=40)
    m.lathe([0, yb + 0.025, ztc], Y, [(Rt + 0.05, 0.0), (Rt + 0.065, 0.006), (Rt + 0.05, 0.012), (Rt + 0.044, 0.012), (Rt + 0.044, 0.002)], "su_gold", seg=40)   # innen geschlossen
    for i in range(7):
        a = math.pi * i / 6
        x, z = Rt * 0.82 * math.cos(a), ztc + Rt * 0.82 * math.sin(a)
        _pfeife(m, x, z, yp, 1.28 - 0.06 * abs(i - 3) / 3, 0.034, "ko_zinn")
    ytc = yp + 1.30
    wand(-0.24, 0.24, ytc + 0.02, ytc + 0.02)
    m.lathe([0, ytc, ztc], Y, [(0.0, 0.0), (Rt + 0.02, 0.0), (Rt + 0.05, 0.03), (Rt + 0.05, 0.07), (Rt + 0.08, 0.10), (Rt + 0.08, 0.12), (0.0, 0.12)], "su_holz", seg=40)
    m.lathe([0, ytc + 0.06, ztc], Y, [(Rt + 0.05, 0.0), (Rt + 0.068, 0.008), (Rt + 0.05, 0.016)], "su_gold", seg=40)
    m.lathe([0, ytc + 0.12, ztc], Y, [(Rt + 0.08, 0.0), (Rt + 0.09, 0.007), (Rt + 0.08, 0.014), (0.0, 0.014)], "su_gold", seg=40)
    _urne(m, 0, ytc + 0.134, ztc, 1.25)                  # goldene Urne als Bekroenung
    # Harfenfelder (zur Mitte hoeher) mit Schleierwerk und Gesims
    for sx in (-1, 1):
        xs_ = [sx * (0.27 + i * 0.05) for i in range(7)]
        Ls = [0.98 - i * 0.05 for i in range(7)]
        for x, L in zip(xs_, Ls):
            _pfeife(m, x, zp, yp, L, 0.024, "ko_zinn")
        m.rbox(sx * 0.42, yb - 0.012, zp - 0.026, 0.36, 0.046, 0.068, 0.003, "su_holz", seg=1)   # Pfeifenstock: darauf stehen die Pfeifen
        yg = yp + 1.08
        a_, b_ = sorted((sx * 0.24, sx * 0.60))
        wand(a_, b_, yg + 0.06, yg + 0.06)
        m.rbox(sx * 0.42, yg, zp - 0.02, 0.38, 0.05, 0.10, 0.008, "su_holz", seg=1)
        m.rbox(sx * 0.42, yg + 0.05, zp - 0.015, 0.38, 0.012, 0.11, 0.005, "su_gold", seg=1)
        # Schleierwerk: Rankenfeld ueber den Pfeifen, Unterkante folgt den Pfeifenspitzen
        xi, xo = sx * 0.245, sx * 0.595
        ybi, ybo, yt_ = yp + Ls[0] + 0.01, yp + Ls[-1] + 0.01, yg
        vi = (ybi - ybo) / (yt_ - ybo)
        ui, uo = (0.0, 1.0) if sx > 0 else (1.0, 0.0)
        zs = zp + 0.03
        if sx > 0:
            m.quad_raw("og_schleier", [xi, ybi, zs], [xo, ybo, zs], [xo, yt_, zs], [xi, yt_, zs], [[0.0, vi], [1.0, 0.0], [1.0, 1.0], [0.0, 1.0]])
        else:
            m.quad_raw("og_schleier", [xo, ybo, zs], [xi, ybi, zs], [xi, yt_, zs], [xo, yt_, zs], [[0.0, 0.0], [1.0, vi], [1.0, 1.0], [0.0, 1.0]])
        m.tube_path([[xi, ybi, zs + 0.004], [xo, ybo, zs + 0.004]], 0.006, "su_gold", closed=False, seg=6)
        for e_ in ([xi, ybi, zs + 0.004], [xo, ybo, zs + 0.004]):          # runde Enden (sonst offenes Roehrchen)
            m.sphere(e_, 0.0075, "su_gold", 8)
        # Spitzturm aussen: drei Pfeifen im Dreieck
        tx = sx * 0.74
        m.lathe([tx, yb - 0.06, zp], Y, [(0.0, 0.0), (0.03, 0.0), (0.09, 0.05), (0.13, 0.09), (0.0, 0.09)], "su_holz", seg=24)
        for j, (dx, dz, L) in enumerate(((-0.06, 0.0, 1.06), (0.0, 0.05, 1.16), (0.06, 0.0, 1.06))):
            _pfeife(m, tx + dx, zp + dz, yp, L, 0.028, "ko_zinn")
        ytt = yp + 1.20
        a_, b_ = sorted((sx * 0.60, sx * 0.88))
        wand(a_, b_, ytt + 0.04, ytt + 0.04)
        m.lathe([tx, ytt, zp], Y, [(0.0, 0.0), (0.11, 0.0), (0.13, 0.03), (0.13, 0.05), (0.15, 0.08), (0.0, 0.08)], "su_holz", seg=24)
        m.lathe([tx, ytt + 0.04, zp], Y, [(0.13, 0.0), (0.142, 0.006), (0.13, 0.012)], "su_gold", seg=24)
        _urne(m, tx, ytt + 0.08, zp, 1.0)
        # Lisenen mit goldenen Kapitellen
        for px in (0.24, 0.60, 0.88):
            top = {0.24: ytc, 0.60: ytt, 0.88: ytt}[px]
            m.rbox(sx * px, yb - 0.012, zp - 0.02, 0.05, top - yb + 0.002, 0.07, 0.006, "su_holz", seg=1)   # endet im Kapitell
            m.rbox(sx * px, top - 0.054, zp - 0.02, 0.065, 0.050, 0.085, 0.008, "su_gold", seg=1)   # 4 mm unter dem Gesims: keine gemeinsame Flaeche
            m.rbox(sx * px, yb, zp + 0.016, 0.012, top - yb - 0.06, 0.004, 0.002, "su_gold", seg=1)
    # Altmodische Notenleuchte (Messing) ueber dem Notenpult: leuchtet bei Musik warm auf Noten, Tasten und Front
    m.lathe([0, 1.375, -0.10], (0, 0, 1), [(0.0, 0.0), (0.03, 0.0), (0.03, 0.006), (0.018, 0.012), (0.0, 0.014)], "og_messing", seg=20)
    m.loft([[0, 1.375, -0.088], [0, 1.43, -0.05], [0, 1.465, 0.03], [0, 1.455, 0.10]], [0.006, 0.006, 0.0055, 0.005], "og_messing", seg=10, sub=5)
    ly, lz, lw = 1.425, 0.105, 0.44
    m.cyl_axis([-lw / 2, ly, lz], (1, 0, 0), 0.030, lw, "og_messing", "og_messing", seg=24)
    m.rbox(0, ly + 0.024, lz, 0.05, 0.012, 0.03, 0.005, "og_messing", seg=1)              # Gelenk
    for sx in (-1, 1):                                       # seitliche Abschluesse aus dunklem Holz, aussen Messingknopf
        m.lathe([sx * (lw / 2 - 0.001), ly, lz], (sx, 0, 0), [(0.0, 0.0), (0.0315, 0.0), (0.0315, 0.006), (0.026, 0.009), (0.0, 0.009)],
                "su_holz", seg=24)
        m.sphere([sx * (lw / 2 + 0.014), ly, lz], 0.009, "og_messing", 12)
    m.quad_raw("og_lampe", [-lw / 2 + 0.01, ly - 0.0305, lz - 0.018], [-lw / 2 + 0.01, ly - 0.0305, lz + 0.018],
               [lw / 2 - 0.01, ly - 0.0305, lz + 0.018], [lw / 2 - 0.01, ly - 0.0305, lz - 0.018])
    m.material_anim("og_lampe", type="steady", min=0.12, max=1.0)
    m.anim["lights"] = [{"type": "spot", "pos": [0.0, ly - 0.035, lz + 0.01], "dir": [0.0, -0.99, 0.12], "angle": 120,
                         "color": [1.0, 0.82, 0.55], "intensity": 90, "range": 1.3, "shadows": False}]
    m.anim["colliders"] = [[0, 1.5, zB / 2, 1.9, 3.0, -zB], [0, 0.5, 0.0, 1.16, 1.0, 0.2]]
    if holz:                                  # Variante im Stil des Klaviers: Mahagoni statt dunklem Holz und Gold
        mp = {"su_holz": "og_kl_holz", "su_gold": "kl_holz_hell", "og_ia_knie": "kl_ia_knie", "og_schleier": "kl_schleier"}
        neu = {}
        for (g, mt), tl in m.tris.items():
            neu.setdefault((g, mp.get(mt, mt)), []).extend(tl)
        m.tris = neu
    else:                                     # Schwarz/Gold: schwarzes Wood007 im Orgel-Massstab
        neu = {}
        for (g, mt), tl in m.tris.items():
            neu.setdefault((g, {"su_holz": "og_holz7", "su_gold": "og_gold"}.get(mt, mt)), []).extend(tl)
        m.tris = neu
    return m




def _mit_holz027(fn, ziel="wz_holz"):
    """Gleiches Modell, aber das bisherige Holz (Nuss/Teak) durch eine Foto-Holztextur ersetzt (Wood027 oder Wood007)."""
    def build():
        m = fn()
        mp = {"holz_nuss": ziel, "holz_teak": ziel}
        neu = {}
        for (g, mt), tl in m.tris.items():
            neu.setdefault((g, mp.get(mt, mt)), []).extend(tl)
        m.tris = neu
        return m
    return build


mat("dk_spiegel", "metall_061", 0.15, shine=1.0)       # Spiegelplaettchen der Discokugel (hell, glaenzend)
mat("dk_spiegel2", "alu_dunkel", 0.15, shine=1.0)      # etwas dunklere Plaettchen (spiegeln anders)
mat("dk_funkel", "metall_061", 0.15, glow=True, shine=1.0)   # funkelnde Plaettchen: leuchten im Takt in der aktiven Farbe
mat("dk_innen", "kunststoff_schwarz", 0.5, shine=0.0)  # Innenseite der Huelle (nur Schattenwurf)


mat("dk_glut", "kunststoff_schwarz", 0.5, glow=True)    # Innenseite: leuchtet beim Spielen durch die Loecher


def discokugel():
    """Discokugel (0,5 m) an der Decke: runde Montageplatte, kurze Stange, Spiegelkugel.
    Gelochte Huelle, innen drei farbige Lichter (Rot, Gruen, Blau) MIT Schatten, leicht versetzt: jede Farbe wirft ihr
    eigenes Punktmuster auf Boden, Waende und Decke. Die Huelle dreht sich beim Spielen (Punkte wandern).
    Helligkeit und Farbwechsel steuert die Lichtshow des Plugins (Takt / Lautstaerke).
    Ursprung = Deckenunterseite (y=0), das Modell haengt nach unten."""
    m = Mesh()
    R = 0.25
    cy = -0.03 - 0.14 - R
    m.lathe([0, -0.03, 0], Y, [(0.0, 0.0), (0.07, 0.0), (0.075, 0.004), (0.075, 0.026), (0.07, 0.03), (0.0, 0.03)], "chrom", seg=24)
    for k in range(3):                                              # drei Schrauben in der Platte
        a = math.radians(30 + 120 * k)
        m.cyl_axis([0.05 * math.cos(a), -0.0335, 0.05 * math.sin(a)], Y, 0.006, 0.0035, "alu_dunkel", "alu_dunkel", seg=6)
    m.cyl_axis([0, cy + R - 0.01, 0], Y, 0.008, 0.14 + 0.01, "chrom", "chrom", seg=12)
    m.cyl_axis([0, cy + R - 0.012, 0], Y, 0.02, 0.014, "chrom", "chrom", seg=16)   # Kappe oben auf der Kugel
    NB, NL = 16, 32
    def pt(i, j, r):
        th = math.pi * i / NB; ph = 2 * math.pi * j / NL
        return [r * math.sin(th) * math.cos(ph), cy - r * math.cos(th), r * math.sin(th) * math.sin(ph)]
    def lerp(a, b, f): return [a[k] + (b[k] - a[k]) * f for k in range(3)]
    def q(mat, a, b, c, d):
        v = [a, b, c, d]
        for s in range(4):
            w = v[s:] + v[:s]
            e1 = [w[1][k] - w[0][k] for k in range(3)]; e2 = [w[3][k] - w[0][k] for k in range(3)]
            cr = [e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]]
            if sum(x * x for x in cr) > 1e-14:
                m.quad_raw(mat, *w)
                return
    Ri = R - 0.006
    with m.group("dk_kugel", type="rotate", axis=[0, 1, 0], pivot=[0, cy, 0], deg_per_s=18, trigger="play"):
        for i in range(NB):
            for j in range(NL):
                o = [pt(i, j, R), pt(i, j + 1, R), pt(i + 1, j + 1, R), pt(i + 1, j, R)]
                n_ = [pt(i, j, Ri), pt(i, j + 1, Ri), pt(i + 1, j + 1, Ri), pt(i + 1, j, Ri)]
                hole = 1 <= i <= NB - 2 and (i * 5 + j * 2) % 3 == 0
                if not hole:
                    q("dk_spiegel", o[0], o[3], o[2], o[1])
                    q("dk_glut", n_[0], n_[1], n_[2], n_[3])
                    continue
                c_o = [sum(v[k] for v in o) / 4 for k in range(3)]
                c_i = [sum(v[k] for v in n_) / 4 for k in range(3)]
                f = 0.42                                            # Mittelweg: Punkte gross genug fuer scharfe Kanten
                oi = [lerp(c_o, v, f) for v in o]
                ii = [lerp(c_i, v, f) for v in n_]
                for a in range(4):
                    b = (a + 1) % 4
                    q("dk_spiegel", o[a], oi[a], oi[b], o[b])
                    q("dk_glut", n_[a], n_[b], ii[b], ii[a])
                    q("dk_innen", oi[a], oi[b], ii[b], ii[a])
                    q("dk_innen", oi[a], ii[a], ii[b], oi[b])
    m.material_anim("dk_glut", type="steady", min=0.0, max=0.9, trigger="play")
    L = []
    for k, (col, inten) in enumerate((([1.0, 0.1, 0.1], 1800), ([0.1, 1.0, 0.15], 1800), ([0.25, 0.4, 1.0], 2600))):
        a = math.radians(90 + 120 * k)
        L.append({"type": "point", "pos": [0.04 * math.cos(a), cy, 0.04 * math.sin(a)], "color": col, "intensity": inten,
                  "range": 18.0, "shadows": True, "shadowRes": 2048})
    m.anim["lights"] = L
    # Spiegel: Bautexturen des Spiels, einfarbig (Skalierung 0), voll metallisch und sehr glatt -> echte Spiegelwirkung
    m.anim["matprops"] = {
        "dk_spiegel": {"construction": 701, "scale": 0, "metallic": 1.0, "smooth": 0.96, "color": [1.0, 1.0, 1.0]},
        "chrom": {"metallic": 1.0, "smooth": 0.85},
    }
    m.anim["disco"] = True
    m.anim["ceiling"] = True
    m.anim["colliders"] = [[0, (cy - R) / 2, 0, 2 * R + 0.04, -(cy - R) + 0.04, 2 * R + 0.04]]   # Mitte + Groesse: Decke bis Unterkante
    return m

mat("lk_schale", "kunststoff_weiss", 0.5, shine=0.3)     # Leuchtkugel: matte Huelle (Grau per Farbton)
mat("lk_silber", "metall_061", 0.3, shine=0.9)            # Leuchtkugel silber: Bautextur 701 (wie Discokugel), weiss bemalt
LK_FARBEN = [[1.0, 0.80, 0.52]]                           # warmes, helles Gluehen in allen Loechern
for _k in range(len(LK_FARBEN)):
    mat("lk_licht%d" % _k, "licht_voll", None, glow=True)


def _fib(n):
    """n moeglichst gleichmaessig verteilte Richtungen auf der Kugel (Fibonacci-Gitter)."""
    ga = math.pi * (3 - math.sqrt(5))
    out = []
    for k in range(n):
        y = 1 - 2 * (k + 0.5) / n
        r = math.sqrt(max(0.0, 1 - y * y))
        out.append(np.array([r * math.cos(ga * k), y, r * math.sin(ga * k)]))
    return out


def leuchtkugel(art="grau"):
    """Leuchtkugel (0,5 m) an der Decke: gleiche Technik wie die Discokugel (drei farbige Lichter MIT Schatten
    in einer gelochten Huelle), aber mit RUNDEN, ueberall GLEICH GROSSEN Loechern, in denen eine Leuchtscheibe sitzt.
    Die Scheibe hat nur eine Aussenseite: fuer die Lichter innen ist sie eine Rueckseite und wirft keinen Schatten,
    das Licht scheint hindurch, von aussen sieht man einen warm leuchtenden Punkt.
    Lochmitten: Fibonacci-Gitter (gleichmaessig verteilt). Huelle: konvexe Huelle aus Lochkreisen + Fuellpunkten
    (ein lueckenloses Netz, keine Ritzen fuer Streulicht). art: "grau", "dunkel" (weniger, groessere Loecher), "silber".
    Ursprung = Deckenunterseite (y=0)."""
    from scipy.spatial import ConvexHull
    m = Mesh()
    R = 0.25
    cy = -0.03 - 0.14 - R
    dunkel = art == "dunkel"
    sm = "lk_silber" if art == "silber" else "lk_schale"
    hm = "chrom" if art == "silber" else "lk_schale"
    m.lathe([0, -0.03, 0], Y, [(0.0, 0.0), (0.07, 0.0), (0.075, 0.004), (0.075, 0.026), (0.07, 0.03), (0.0, 0.03)], hm, seg=24)
    for k in range(3):
        a = math.radians(30 + 120 * k)
        m.cyl_axis([0.05 * math.cos(a), -0.0335, 0.05 * math.sin(a)], Y, 0.006, 0.0035, "alu_dunkel", "alu_dunkel", seg=6)
    m.cyl_axis([0, cy + R - 0.01, 0], Y, 0.008, 0.14 + 0.01, hm, hm, seg=12)
    m.cyl_axis([0, cy + R - 0.012, 0], Y, 0.02, 0.014, hm, hm, seg=16)
    NH, RHO, K, NF = (60, 0.105, 20, 700) if dunkel else (190, 0.052, 14, 1100)
    top = math.cos(0.42)                                   # oben um die Stange keine Loecher
    holes = [d for d in _fib(NH) if d[1] < top]
    Ri = R - 0.006
    C = np.array([0.0, cy, 0.0])
    pts, owner = [], []
    rings = []
    for h, d in enumerate(holes):
        a0 = np.array([0.0, 1.0, 0.0]) if abs(d[1]) < 0.9 else np.array([1.0, 0.0, 0.0])
        E = np.cross(a0, d); E /= np.linalg.norm(E)
        V = np.cross(d, E)
        ring = []
        for k in range(K):
            a = 2 * math.pi * k / K
            q = d + math.tan(RHO) * (math.cos(a) * E + math.sin(a) * V)
            q /= np.linalg.norm(q)
            ring.append(len(pts)); pts.append(q); owner.append(h)
        rings.append(ring)
    lim = math.cos(RHO * 1.45)
    for f in _fib(NF):
        if all(np.dot(f, d) < lim for d in holes):
            pts.append(f); owner.append(-1)
    P = np.array(pts)
    hull = ConvexHull(P)
    inside = 0
    with m.group("dk_kugel", type="rotate", axis=[0, 1, 0], pivot=[0, cy, 0], deg_per_s=18, trigger="play"):
        for tri_ in hull.simplices:
            o = [owner[i] for i in tri_]
            if o[0] >= 0 and o[0] == o[1] == o[2]:
                inside += 1                                # liegt im Lochkreis -> offen
                continue
            ds = [P[i] for i in tri_]
            m.add(sm, [C + R * x for x in ds], ds, [[0, 0], [1, 0], [1, 1]])
            m.add("dk_glut", [C + Ri * x for x in ds], [-x for x in ds], [[0, 0], [1, 0], [1, 1]])
        for h, d in enumerate(holes):
            ring = rings[h]
            pc = C + (R - 0.002) * d
            for k in range(K):
                qa, qb = P[ring[k]], P[ring[(k + 1) % K]]
                na = qa - d * np.dot(qa, d); nb = qb - d * np.dot(qb, d)
                na /= np.linalg.norm(na); nb /= np.linalg.norm(nb)
                pa_o, pb_o, pa_i, pb_i = C + R * qa, C + R * qb, C + Ri * qa, C + Ri * qb
                uv = [[0, 0], [1, 0], [1, 1], [0, 1]]
                m.quad("dk_innen", pa_o, pb_o, pb_i, pa_i, [-na, -nb, -nb, -na], uv)   # Lochwand beidseitig (Schatten)
                m.quad("dk_innen", pa_o, pb_o, pb_i, pa_i, [na, nb, nb, na], uv)
                m.add("lk_licht0", [pc, C + (R - 0.002) * qa, C + (R - 0.002) * qb], [d, qa, qb], [[0, 0], [1, 0], [1, 1]])
    assert inside == len(holes) * (K - 2), (inside, len(holes) * (K - 2))   # jedes Loch sauber offen
    for k, c in enumerate(LK_FARBEN):
        m.material_anim("lk_licht%d" % k, type="steady", min=0.04, max=1.0, colors=[c], trigger="play")
    m.material_anim("dk_glut", type="steady", min=0.0, max=0.9, trigger="play")
    L = []
    for k, (col, inten) in enumerate((([1.0, 0.1, 0.1], 1800), ([0.1, 1.0, 0.15], 1800), ([0.25, 0.4, 1.0], 2600))):
        a = math.radians(90 + 120 * k)
        L.append({"type": "point", "pos": [0.04 * math.cos(a), cy, 0.04 * math.sin(a)], "color": col, "intensity": inten,
                  "range": 18.0, "shadows": True, "shadowRes": 2048})
    m.anim["lights"] = L
    if art == "silber":
        m.anim["matprops"] = {"lk_silber": {"construction": 701, "scale": 0, "metallic": 1.0, "smooth": 0.96, "color": [1.0, 1.0, 1.0]},
                              "chrom": {"metallic": 1.0, "smooth": 0.85}}
    else:
        m.anim["matprops"] = {"lk_schale": {"color": [0.10, 0.10, 0.11] if dunkel else [0.42, 0.42, 0.44],
                                            "smooth": 0.3 if dunkel else 0.35}}
    m.anim["disco"] = True
    m.anim["ceiling"] = True
    m.anim["colliders"] = [[0, (cy - R) / 2, 0, 2 * R + 0.04, -(cy - R) + 0.04, 2 * R + 0.04]]   # Mitte + Groesse: Decke bis Unterkante
    m.anim["holes"] = len(holes)
    return m

mat("sp_gehaeuse", "kunststoff_schwarz", 0.5, shine=0.45)     # Strahler: schwarz lackiertes Gehaeuse
mat("sp_linse", "metall_061", 0.3, glow=True)                  # Linse: leuchtet beim Spielen


def strahler(decke=False, wand=False):
    """Buehnenstrahler (Fresnel) mit U-Buegel und vier Klappen. Der Kopf ist im Buegel neigbar (Neigung je Anlage).
    Spotlicht mit rundem Kegel (Winkel je Anlage einstellbar), Farbe und Helligkeit steuert die Lichtshow.
    Boden: Buegel steht auf einer Fussplatte. decke=True: haengt an der Decke (Ursprung = Deckenunterseite).
    wand=True: Buegel an einer Wandplatte (Rueckseite bei z = 0), ragt waagrecht heraus, Kopf davor."""
    m = Mesh()
    S = -1.0 if decke else 1.0
    PY = 0.27                                    # Laenge des Buegels bis zur Kippachse
    HR, HL = 0.10, 0.34
    AX = HR + 0.035                              # Abstand der Buegelarme von der Mitte
    def lager(x, sx, hy, hz):
        """Kippachse: Rundstange vom Leuchtkoerper durch den Buegelarm, aussen ein rundum geschlossener Drehknopf."""
        m.cyl_axis([sx * 0.085, hy, hz], [sx, 0, 0], 0.013, AX - 0.085, "st_silber", "st_silber", seg=20, bottom="st_silber")
        m.cyl_axis([sx * (HR - 0.004), hy, hz], [sx, 0, 0], 0.026, 0.012, "sp_gehaeuse", "sp_gehaeuse", seg=24, bottom="sp_gehaeuse")  # Flansch am Kopf
        m.cyl_axis([x + sx * 0.003, hy, hz], [sx, 0, 0], 0.024, 0.026, "st_silber", "st_silber", seg=24, bottom="st_silber", fillet=0.004)
    UE = 0.032                                   # Buegelarme reichen ueber die Achse hinaus (Knopf sitzt ganz auf dem Arm)
    if wand:
        hy, hz = 0.0, PY                         # Kippachse vor der Wand
        m.rbox(0, -0.08, 0.006, 0.30, 0.16, 0.012, 0.003, "sp_gehaeuse", seg=1)          # Wandplatte
        for sx in (-1, 1):
            x = sx * AX
            m.rbox(x, -0.030, (0.012 + PY + UE) / 2, 0.014, 0.06, PY + UE - 0.012, 0.002, "sp_gehaeuse", seg=1)
            lager(x, sx, hy, hz)
        m.rbox(0, -0.025, 0.018, 2 * AX + 0.014, 0.05, 0.012, 0.002, "sp_gehaeuse", seg=1)
    else:
        hy, hz = S * PY, 0.0
        m.rbox(0, 0.0 if not decke else -0.012, 0, 0.30, 0.012, 0.16, 0.003, "sp_gehaeuse", seg=1)
        for sx in (-1, 1):
            x = sx * AX
            y0, y1 = (0.006, PY + UE) if not decke else (-PY - UE, -0.006)
            m.rbox(x, y0, 0, 0.014, y1 - y0, 0.06, 0.002, "sp_gehaeuse", seg=1)
            lager(x, sx, hy, hz)
        m.rbox(0, (0.006 if not decke else -0.018), 0, 2 * AX + 0.014, 0.012, 0.05, 0.002, "sp_gehaeuse", seg=1)
    with m.group("sp_kopf", type="tilt", axis=[-1, 0, 0], pivot=[0, hy, hz]):   # + = Kopf nach oben
        z0 = hz - HL * 0.45
        m.cyl_axis([0, hy, z0], [0, 0, 1], HR, HL, "sp_gehaeuse", "sp_gehaeuse", seg=28, fillet=0.01, bottom="sp_gehaeuse")
        m.cyl_axis([0, hy, z0 - 0.03], [0, 0, 1], HR * 0.8, 0.0305, "sp_gehaeuse", "sp_gehaeuse", seg=24, bottom="sp_gehaeuse")
        ze = z0 + HL
        m.cyl_axis([0, hy, ze - 0.001], [0, 0, 1], HR * 1.06, 0.021, "sp_gehaeuse", "sp_gehaeuse", seg=28, bottom="sp_gehaeuse")
        m.lathe([0, hy, ze + 0.0255], [0, 0, 1], [(HR * 0.84, -0.006), (HR * 0.82, 0.0), (0.0, 0.0)], "sp_linse", seg=28)   # 5.5 mm vor dem Ring
        for k in range(4):                       # Kuehlrippen oben: alle gleich hoch, reichen tief in den Zylinder (fest verbunden)
            zr = z0 + 0.07 + k * 0.05
            ya, yb = hy + S * 0.068, hy + S * (HR + 0.016)          # 0.068: auch an den Rippenkanten (x = 0,05) im Zylinder
            m.rbox(0, min(ya, yb), zr, 0.10, abs(yb - ya), 0.014, 0.002, "sp_gehaeuse", seg=1)
        zf = ze + 0.032                          # Scharniere vorn auf dem Klappenrahmen
        # Klappenrahmen: quadratischer Rahmen vorn am Leuchtkoerper, an dem die vier Klappen in Scharnieren haengen
        ho, hi_ = HR * 1.12, HR * 0.90
        bw = ho - hi_
        for sx_, sy_, w_, h_ in ((0, 1, 2 * ho, bw), (0, -1, 2 * ho, bw), (1, 0, bw, 2 * hi_), (-1, 0, bw, 2 * hi_)):
            cx_ = sx_ * (hi_ + bw / 2)
            cyc = hy + sy_ * (hi_ + bw / 2)
            m.rbox(cx_, cyc - h_ / 2, ze + 0.011, w_, h_, 0.042, 0.002, "sp_gehaeuse", seg=1)   # Vorderseite 12 mm vor dem Ring (lag vorher genau in dessen Ebene -> Flackern)
        m.rbox(0, hy - ho + 0.004, ze + 0.0095, 2 * ho - 0.008, 2 * ho - 0.008, 0.010, 0.002, "sp_gehaeuse", seg=1)   # Rueckplatte: schliesst die vier Ecken zwischen Ring und Rahmen
        for sgn in (1, -1):                      # Scharnierstangen oben/unten und links/rechts
            m.cyl_axis([-HR * 1.0, hy + sgn * HR * 1.08, zf], [1, 0, 0], 0.006, 2 * HR, "sp_gehaeuse", "sp_gehaeuse", seg=8)
            m.cyl_axis([sgn * HR * 1.08, hy - HR * 1.0, zf], [0, 1, 0], 0.006, 2 * HR, "sp_gehaeuse", "sp_gehaeuse", seg=8)
        L = 0.13
        for ang, (ax, piv, size) in (
                (-35, ([1, 0, 0], [0, hy + S * HR * 1.08, zf], (2 * HR * 1.08, 0.003, L))),   # oben: nach aussen
                (35, ([1, 0, 0], [0, hy - S * HR * 1.08, zf], (2 * HR * 1.08, 0.003, L))),    # unten
                (30, ([0, 1, 0], [HR * 1.08, hy, zf], (0.003, 2 * HR * 1.08, L))),            # rechts
                (-30, ([0, 1, 0], [-HR * 1.08, hy, zf], (0.003, 2 * HR * 1.08, L)))):         # links
            with m.xform(ax, ang * (S if ax[0] else 1), pivot=piv):
                w, h, d = size
                m.rbox(piv[0], piv[1] - h / 2, piv[2] + d / 2, w, h, d, 0.001, "sp_gehaeuse", seg=1)
    m.material_anim("sp_linse", type="steady", min=0.3, max=0.9, trigger="play")   # Linse: aus = abgedunkeltes Glas, beim Spielen hell
    ze = hz - HL * 0.45 + HL
    m.anim["lights"] = [{"type": "spot", "pos": [0.0, hy, ze + 0.045], "dir": [0.0, 0.0, 1.0], "angle": 30,
                         "color": [1.0, 1.0, 1.0], "intensity": 900, "range": 25.0, "shadows": False, "follow": "sp_kopf"}]
    m.anim["spotlight"] = True
    m.anim["matprops"] = {"st_silber": {"metallic": 0.0, "smooth": 0.12, "color": [0.80, 0.80, 0.82]}}
    if decke:
        m.anim["defaultTilt"] = -45
        m.anim["ceiling"] = True
        m.anim["hidden"] = True                 # Varianten erscheinen nicht in der Geraeteliste (automatisch gewaehlt)
        m.anim["floorVariant"] = "Strahler"
        m.anim["colliders"] = [[0, -0.31, 0.06, 0.50, 0.62, 0.70]]   # Mitte + Groesse: Platte, Buegel und Kopf in jeder Neigung
    elif wand:
        m.anim["defaultTilt"] = -20
        m.anim["wall"] = True
        m.anim["hidden"] = True
        m.anim["floorVariant"] = "Strahler"
        m.anim["colliders"] = [[0, 0.0, 0.33, 0.50, 0.56, 0.66]]
    else:
        m.anim["defaultTilt"] = 20
        m.anim["ceilingVariant"] = "Strahler Decke"
        m.anim["wallVariant"] = "Strahler Wand"
        m.anim["colliders"] = [[0, 0.31, 0.06, 0.50, 0.62, 0.70]]
    return m

MODELS = {
    "Stereoanlage": _mit_holz027(stereo_modern, "st_holz"),
    "PA-Anlage": pa_anlage,
    "Lautsprecher klein": lautsprecher_klein,
    "Stereoanlage alt": _mit_holz027(stereo_alt),
    "Radio alt": _mit_holz027(radio_alt, "w7_holz"),
    "Wanddisplay": wanddisplay,
    "Schalttafel": schalttafel,
    "Jukebox": _mit_holz027(jukebox),
    "Lautsprecher": lautsprecher,
    "Trichterlautsprecher": trichter,
    "TV": tv,
    "Spieluhr": spieluhr,
    "Orgel": kabinettorgel,
    "Orgel Holz": lambda: kabinettorgel(holz=True),
    "Discokugel": discokugel,
    "Leuchtkugel": lambda: leuchtkugel("silber"),            # 1.05: die silberne Variante (Varianten "grau"/"dunkel" bleiben im Generator)
    "Strahler": strahler,
    "Strahler Decke": lambda: strahler(decke=True),
    "Strahler Wand": lambda: strahler(wand=True),
}
