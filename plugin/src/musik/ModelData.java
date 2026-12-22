package musik;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Liest ein Geraete-Modell: OBJ (mit Gruppen "g ..." fuer animierte Teile), MTL (Textur, Leuchten, Glanz)
 * und die Animationsbeschreibung (Name.anim, frueher Name.anim.json).
 *
 * - Die Modelle sind rechtshaendig gebaut (vorne = +Z, rechts = +X). Rising World (Unity) ist linkshaendig,
 *   deshalb wird beim Laden X gespiegelt (mirrorX), damit z. B. der Tonarm rechts sitzt wie in der Vorschau.
 * - Gleiche Punkte werden zusammengelegt; Teile mit mehr als MAX_VERTS Punkten werden aufgeteilt.
 * - Punkte animierter Teile, die sich drehen, liegen relativ zu ihrem Drehpunkt.
 *
 * Benutzt keine Rising-World-API und kann deshalb ohne Spiel getestet werden.
 */
public final class ModelData {

    public static final int MAX_VERTS = 60000;
    public static final int MAX_TRIANGLES = 200_000;

    public static final class Mat {
        public String name;
        public String texture;      // Dateiname relativ zum Modellordner, z. B. textures/holz.png
        public boolean glow;
        public float shine;         // 0..1
        public float alpha = 1f;    // < 1: durchsichtig (Glas), aus "d" in der .mtl
        public String normal;       // Normal-Map (Oberflaechenrelief, z. B. Holzmaserung), aus "map_Bump" in der .mtl
        public float normalStrength = 1f;
        // optional aus der .anim ("matprops"): Oberflaeche genauer festlegen
        public float metallic = -1f;    // -1 = automatisch (chrom/alu)
        public float smooth = -1f;      // -1 = aus shine
        public int construction = -1;   // Bautextur des Spiels (TextureAsset.loadConstructionTexture), statt eigener Textur
        public float texScale = -1f;    // Texturskalierung (0 = einfarbig, nur die Grundfarbe der Textur)
        public float[] tint;            // Einfaerbung (z. B. sehr helles Grau -> wirkt wie Chrom)
    }

    /** Lichtquelle im Modell (z. B. Innenbeleuchtung der Jukebox), leuchtet nur waehrend Musik laeuft. */
    public static final class Lamp {
        public float[] pos = new float[3];
        public float[] color = { 1f, 0.85f, 0.6f };
        public float intensity = 300f;
        public float range = 1.5f;
        public boolean spot;           // Spot statt Rundumlicht
        public float[] dir = { 0f, -1f, 0f };
        public float angle = 90f;
        public boolean shadows;        // Schatten: Licht scheint nicht durch Waende des Modells
        public int shadowRes = 256;
        public String role = "";       // Discokugel: "beat" (Farbe im Takt), sonst leer
        public String follow;          // bewegt sich mit dieser Gruppe (z. B. Kopf des Strahlers, Neigung)    // Aufloesung der Schattenkarte (Discokugel: hoeher fuer scharfe Lichtpunkte)
    }

    public static final class Part {
        public String group;
        public String material;
        public float[] pos;         // relativ zum Drehpunkt (pivot) der Gruppe
        public float[] nrm;
        public float[] uv;
        public int[] idx;
        public float[] pivot = new float[3];
    }

    public static final class Anim {
        public String group;
        public String type = "";    // rotate, swing, telescope, bar, pump
        public String trigger = "play";
        public float[] axis = { 0, 1, 0 };
        public float[] pivot = new float[3];
        public float degPerS, angle, travel, rate, duration;
        /** "pump" mit eigener Phase: jede Gruppe drueckt in ihrem eigenen Takt (Orgeltasten). */
        public float phase;
        public boolean indep;
        /** Drehende Gruppe faehrt beim Abspielen nach oben (Ballerina): Hub, Verzoegerung, Dauer. */
        public float lift, liftDelay, liftDuration = 1f;
        /** Ablauf beim Plattenwechsel: je Schritt {Start s, Dauer s, Verschiebung entlang seqAxis, Winkel}. */
        public float[][] seq = new float[0][];
        public float[] seqAxis;
        public float accumulate;       // "step": Winkel, um den jeder Wechsel weiterdreht
        public boolean changer;        // gehoert zum Plattenwechsler (Jukebox)
        public float[] flipAxis;       // Drehachse des Wechslers (Platte flach <-> hochkant)

        public float seqEnd() {
            float e = 0f;
            for (float[] s : seq) e = Math.max(e, s[0] + s[1]);
            return e;
        }
    }

    public static final class MatAnim {
        public String material;
        public String type = "";    // pulse, colorcycle
        public String trigger = "play";
        public float min = 0.5f, max = 1f, period = 1f, phase;
        public float[][] colors = new float[0][];
        public float gain = 1f;        // Helligkeit der Farben (Farbwechsel), > 1 = kraeftiger
        public float hold, fade;       // Farbwechsel: Farbe so lange halten, dann so lange weich ueberblenden (Sekunden)
        // Anzeigen ("display"): Stil modern / lcd / card, Groesse der Flaeche, Leiste, Zeichen je Zeile
        public String style = "";
        public float w = 1f, h = 1f;
        public float[] bar;
        public int chars = 20;
    }

    public String name;
    public final Map<String, Mat> mats = new LinkedHashMap<>();
    public final List<Part> parts = new ArrayList<>();
    public final Map<String, Anim> anims = new LinkedHashMap<>();
    public final Map<String, MatAnim> matAnims = new LinkedHashMap<>();
    public final List<float[]> colliders = new ArrayList<>();
    public final List<Lamp> lamps = new ArrayList<>();
    public Changer changer;

    /** Plattenwechsler mit Regal (Jukebox): Positionen in Modellkoordinaten (schon gespiegelt). */
    public static final class Changer {
        public float[] joint, flipAxis, hide;
        public float carryY, slotY, slotZ, flip;
        public float[] slotX;
        public int startSlot;
        public String record, head, rod, carriage, beam, slotPrefix;
    }   // {cx, cy, cz, sx, sy, sz}
    public final float[] min = { Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE };
    public final float[] max = { -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE };
    public int triangles;
    public boolean wall;           // haengt an der Wand (Rueckseite bei z = 0)
    public float changeDelay;      // Sekunden Wechsel-Animation, bevor der naechste Titel startet
    public boolean disco;
    Map<?, ?> matProps;            // aus der .anim: Oberflaeche einzelner Materialien          // Discokugel: Lichter werden von der Lichtshow gesteuert
    public boolean ceiling;        // haengt an der Decke (Ursprung = Deckenunterseite)
    public boolean spotlight;      // Strahler: Spotlicht, Farbe/Helligkeit von der Lichtshow, Kegel und Neigung je Anlage
    public boolean hidden;         // nicht in der Geraeteliste (Variante, wird automatisch gewaehlt)
    public String ceilingVariant, floorVariant, wallVariant;   // Variante fuer Decke, Boden, Wand
    public float defaultTilt;      // Grundneigung des Kopfes (Grad)

    /** Mitte des Modells (Quelle des Klangs). */
    public float[] centre() {
        return new float[] { (min[0] + max[0]) / 2, (min[1] + max[1]) / 2, (min[2] + max[2]) / 2 };
    }

    public static ModelData load(File obj, boolean mirrorX) throws IOException {
        if (!obj.isFile()) {
            throw new IOException("Datei nicht gefunden: " + obj.getName());
        }
        if (obj.length() > 60L * 1024 * 1024) {
            throw new IOException("Datei zu gross");
        }
        ModelData md = new ModelData();
        String base = obj.getName().replaceAll("(?i)\\.obj$", "");
        md.name = base;
        File dir = obj.getParentFile();
        float sx = mirrorX ? -1f : 1f;

        // --- Animationen zuerst (Drehpunkte werden beim Aufteilen gebraucht)
        // Ab 1.02 heisst die Datei <Name>.anim (OZ Tools behaelt bei Updates alle *.json-Dateien als
        // "Nutzerdaten" und wuerde neue Animationen sonst nie einspielen). Alte <Name>.anim.json nur als Ersatz.
        File af = new File(dir, base + ".anim");
        if (!af.isFile()) af = new File(dir, base + ".anim.json");
        if (af.isFile()) {
            Map<String, Object> root = Json.map(Json.parse(new String(Files.readAllBytes(af.toPath()), StandardCharsets.UTF_8)));
            for (Map.Entry<String, Object> e : Json.map(root.get("groups")).entrySet()) {
                Map<String, Object> g = Json.map(e.getValue());
                Anim a = new Anim();
                a.group = e.getKey();
                a.type = Json.str(g.get("type"), "");
                a.trigger = Json.str(g.get("trigger"), "play");
                if (g.containsKey("axis")) a.axis = Json.vec(g.get("axis"), 3);
                if (g.containsKey("pivot")) a.pivot = Json.vec(g.get("pivot"), 3);
                a.degPerS = Json.num(g.get("deg_per_s"), 0f);
                a.angle = Json.num(g.get("angle"), 0f);
                a.travel = Json.num(g.get("travel"), 0f);
                a.rate = Json.num(g.get("rate"), 1f);
                a.duration = Json.num(g.get("duration"), 1f);
                a.phase = Json.num(g.get("phase"), 0f);
                a.indep = g.containsKey("phase");
                a.lift = Json.num(g.get("lift"), 0f);
                a.liftDelay = Json.num(g.get("lift_delay"), 0f);
                a.liftDuration = Json.num(g.get("lift_duration"), 1f);
                List<Object> sq = Json.list(g.get("seq"));
                a.seq = new float[sq.size()][];
                for (int k = 0; k < sq.size(); k++) a.seq[k] = Json.vec(sq.get(k), 4);
                if (g.containsKey("seq_axis")) a.seqAxis = Json.vec(g.get("seq_axis"), 3);
                a.accumulate = Json.num(g.get("accumulate"), 0f);
                a.changer = Boolean.TRUE.equals(g.get("changer"));
                a.axis[0] *= sx;
                a.pivot[0] *= sx;
                if (a.seqAxis != null) a.seqAxis[0] *= sx;
                if (mirrorX) {                 // Spiegeln kehrt den Drehsinn um
                    a.degPerS = -a.degPerS;
                    a.angle = -a.angle;
                    a.accumulate = -a.accumulate;
                    for (float[] st : a.seq) st[3] = -st[3];
                }
                md.anims.put(a.group, a);
            }
            for (Map.Entry<String, Object> e : Json.map(root.get("materials")).entrySet()) {
                Map<String, Object> g = Json.map(e.getValue());
                MatAnim a = new MatAnim();
                a.material = e.getKey();
                a.type = Json.str(g.get("type"), "");
                a.trigger = Json.str(g.get("trigger"), "play");
                a.min = Json.num(g.get("min"), 0.5f);
                a.max = Json.num(g.get("max"), 1f);
                a.period = Math.max(0.05f, Json.num(g.get("period"), 1f));
                a.phase = Json.num(g.get("phase"), 0f);
                a.gain = Json.num(g.get("gain"), 1f);
                a.hold = Json.num(g.get("hold"), 0f);
                a.fade = Json.num(g.get("fade"), 0f);
                a.style = Json.str(g.get("style"), "");
                a.w = Json.num(g.get("w"), 1f);
                a.h = Json.num(g.get("h"), 1f);
                if (g.containsKey("bar")) a.bar = Json.vec(g.get("bar"), 3);
                a.chars = (int) Json.num(g.get("chars"), 20f);
                List<Object> cols = Json.list(g.get("colors"));
                a.colors = new float[cols.size()][];
                for (int k = 0; k < cols.size(); k++) {
                    a.colors[k] = Json.vec(cols.get(k), 3);
                }
                md.matAnims.put(a.material, a);
            }
            md.wall = Boolean.TRUE.equals(root.get("wall"));
            if (root.get("changer") instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> c = (Map<String, Object>) root.get("changer");
                Changer ch = new Changer();
                ch.joint = Json.vec(c.get("joint"), 3);
                ch.flipAxis = Json.vec(c.get("flip_axis"), 3);
                ch.hide = Json.vec(c.get("hide"), 3);
                ch.carryY = Json.num(c.get("carry_y"), 0f);
                ch.slotY = Json.num(c.get("slot_y"), 0f);
                ch.slotZ = Json.num(c.get("slot_z"), 0f);
                ch.flip = Json.num(c.get("flip"), -90f);
                List<Object> xs = Json.list(c.get("slot_x"));
                ch.slotX = new float[xs.size()];
                for (int k = 0; k < xs.size(); k++) ch.slotX[k] = Json.num(xs.get(k), 0f);
                ch.startSlot = (int) Json.num(c.get("start_slot"), 0f);
                ch.record = Json.str(c.get("record"), "");
                ch.head = Json.str(c.get("head"), "");
                ch.rod = Json.str(c.get("rod"), "");
                ch.carriage = Json.str(c.get("carriage"), "");
                ch.beam = Json.str(c.get("beam"), "");
                ch.slotPrefix = Json.str(c.get("slot_prefix"), "");
                if (mirrorX) {                  // spiegeln wie die Geometrie
                    ch.joint[0] = -ch.joint[0];
                    ch.hide[0] = -ch.hide[0];
                    for (int k = 0; k < ch.slotX.length; k++) ch.slotX[k] = -ch.slotX[k];
                    ch.flipAxis[0] = -ch.flipAxis[0];
                    ch.flip = -ch.flip;
                }
                md.changer = ch;
            }
            md.changeDelay = Json.num(root.get("changeDelay"), 0f);
            md.disco = Boolean.TRUE.equals(root.get("disco"));
            Object mp = root.get("matprops");
            if (mp instanceof Map) md.matProps = (Map<?, ?>) mp;          // wird nach dem Lesen der .mtl angewendet
            md.ceiling = Boolean.TRUE.equals(root.get("ceiling"));
            md.spotlight = Boolean.TRUE.equals(root.get("spotlight"));
            md.hidden = Boolean.TRUE.equals(root.get("hidden"));
            md.ceilingVariant = root.get("ceilingVariant") == null ? null : Json.str(root.get("ceilingVariant"), null);
            md.floorVariant = root.get("floorVariant") == null ? null : Json.str(root.get("floorVariant"), null);
            md.wallVariant = root.get("wallVariant") == null ? null : Json.str(root.get("wallVariant"), null);
            md.defaultTilt = Json.num(root.get("defaultTilt"), 0f);
            for (Object o : Json.list(root.get("lights"))) {
                @SuppressWarnings("unchecked")
                Map<String, Object> lo = (Map<String, Object>) o;
                Lamp l = new Lamp();
                l.pos = Json.vec(lo.get("pos"), 3);
                if (mirrorX) l.pos[0] = -l.pos[0];
                if (lo.containsKey("color")) l.color = Json.vec(lo.get("color"), 3);
                l.intensity = Json.num(lo.get("intensity"), 300f);
                l.range = Json.num(lo.get("range"), 1.5f);
                l.spot = "spot".equals(Json.str(lo.get("type"), "point"));
                if (lo.containsKey("dir")) l.dir = Json.vec(lo.get("dir"), 3);
                if (mirrorX) l.dir[0] = -l.dir[0];
                l.angle = Json.num(lo.get("angle"), 90f);
                l.shadows = Boolean.TRUE.equals(lo.get("shadows"));
                l.shadowRes = (int) Json.num(lo.get("shadowRes"), 256f);
                l.role = Json.str(lo.get("role"), "");
                l.follow = lo.get("follow") == null ? null : Json.str(lo.get("follow"), null);
                md.lamps.add(l);
            }
            for (Object o : Json.list(root.get("colliders"))) {
                float[] c = Json.vec(o, 6);
                c[0] *= sx;
                md.colliders.add(c);
            }
        }

        // --- OBJ lesen
        List<float[]> v = new ArrayList<>(), vn = new ArrayList<>(), vt = new ArrayList<>();
        // Dreiecke je (Gruppe, Material): Liste von {p,n,t, p,n,t, p,n,t}
        Map<String, List<int[]>> tris = new LinkedHashMap<>();
        String group = "body", material = "default", mtllib = null;
        try (BufferedReader br = Files.newBufferedReader(obj.toPath(), StandardCharsets.UTF_8)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                String[] t = line.split("\\s+");
                switch (t[0]) {
                    case "v": v.add(new float[] { f(t[1]) * sx, f(t[2]), f(t[3]) }); break;
                    case "vn": vn.add(new float[] { f(t[1]) * sx, f(t[2]), f(t[3]) }); break;
                    case "vt": vt.add(new float[] { f(t[1]), t.length > 2 ? f(t[2]) : 0f }); break;
                    case "g": case "o": group = t.length > 1 ? line.substring(2).trim() : "body"; break;
                    case "usemtl": material = line.substring(6).trim(); break;
                    case "mtllib": mtllib = line.substring(6).trim(); break;
                    case "f": {
                        int n = t.length - 1;
                        if (n < 3) break;
                        int[][] c = new int[n][];
                        for (int k = 0; k < n; k++) {
                            String[] q = t[k + 1].split("/", -1);
                            c[k] = new int[] { ref(q[0], v.size()), q.length > 2 && !q[2].isEmpty() ? ref(q[2], vn.size()) : -1,
                                    q.length > 1 && !q[1].isEmpty() ? ref(q[1], vt.size()) : -1 };
                        }
                        List<int[]> l = tris.computeIfAbsent(group + "\u0000" + material, x -> new ArrayList<>());
                        for (int k = 1; k + 1 < n; k++) {
                            l.add(new int[] { c[0][0], c[0][1], c[0][2], c[k][0], c[k][1], c[k][2], c[k + 1][0], c[k + 1][1], c[k + 1][2] });
                            if (++md.triangles > MAX_TRIANGLES) {
                                throw new IOException("zu viele Dreiecke");
                            }
                        }
                        break;
                    }
                    default: break;
                }
            }
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            throw new IOException("keine gueltige OBJ-Datei (" + e.getMessage() + ")");
        }
        if (tris.isEmpty()) {
            throw new IOException("keine Flaechen gefunden");
        }
        for (float[] p : v) {
            for (int k = 0; k < 3; k++) {
                md.min[k] = Math.min(md.min[k], p[k]);
                md.max[k] = Math.max(md.max[k], p[k]);
            }
        }
        readMtl(md, new File(dir, mtllib != null ? mtllib : base + ".mtl"));

        // --- Teile bauen (gleiche Punkte zusammenlegen, Drehpunkt abziehen, ggf. aufteilen)
        for (Map.Entry<String, List<int[]>> e : tris.entrySet()) {
            String[] gm = e.getKey().split("\u0000", 2);
            Anim a = md.anims.get(gm[0]);
            float[] pivot = (a != null && ("rotate".equals(a.type) || "swing".equals(a.type) || "step".equals(a.type) || "changer".equals(a.type) || "needle".equals(a.type) || "tilt".equals(a.type))) ? a.pivot : new float[3];
            if (!md.mats.containsKey(gm[1])) {
                Mat m = new Mat();
                m.name = gm[1];
                md.mats.put(gm[1], m);
            }
            Builder b = new Builder(gm[0], gm[1], pivot);
            for (int[] f : e.getValue()) {
                float[] pa = v.get(f[0]), pb = v.get(f[3]), pc = v.get(f[6]);
                float[] na = f[1] >= 0 ? vn.get(f[1]) : null, nb = f[4] >= 0 ? vn.get(f[4]) : null, nc = f[7] >= 0 ? vn.get(f[7]) : null;
                float[] ta = f[2] >= 0 ? vt.get(f[2]) : ZERO2, tb = f[5] >= 0 ? vt.get(f[5]) : ZERO2, tc = f[8] >= 0 ? vt.get(f[8]) : ZERO2;
                float[] gn = cross(sub(pb, pa), sub(pc, pa));
                if (len(gn) < 1e-14f) continue;
                if (na == null || nb == null || nc == null) {
                    float[] u = unit(gn);
                    na = nb = nc = u;
                }
                float[] ref = { na[0] + nb[0] + nc[0], na[1] + nb[1] + nc[1], na[2] + nb[2] + nc[2] };
                if (dot(gn, ref) < 0f) {          // Umlaufsinn so, dass die Vorderseite nach aussen zeigt (wie im Slideshow-Plugin)
                    float[] x = pb; pb = pc; pc = x;
                    x = nb; nb = nc; nc = x;
                    x = tb; tb = tc; tc = x;
                }
                if (b.count + 3 > MAX_VERTS) {
                    md.parts.add(b.build());
                    b = new Builder(gm[0], gm[1], pivot);
                }
                b.add(pa, na, ta);
                b.add(pb, nb, tb);
                b.add(pc, nc, tc);
            }
            if (b.idx.size() > 0) {
                md.parts.add(b.build());
            }
        }
        if (md.colliders.isEmpty()) {         // ohne Angabe: ein Quader um das ganze Modell
            float[] c = md.centre();
            md.colliders.add(new float[] { c[0], c[1], c[2], md.max[0] - md.min[0], md.max[1] - md.min[1], md.max[2] - md.min[2] });
        }
        if (md.matProps != null) {
            for (Map.Entry<?, ?> pe : md.matProps.entrySet()) {
                Mat mt = md.mats.get(String.valueOf(pe.getKey()));
                if (mt == null || !(pe.getValue() instanceof Map)) continue;
                Map<?, ?> pv = (Map<?, ?>) pe.getValue();
                mt.metallic = Json.num(pv.get("metallic"), -1f);
                mt.smooth = Json.num(pv.get("smooth"), -1f);
                mt.construction = (int) Json.num(pv.get("construction"), -1f);
                mt.texScale = Json.num(pv.get("scale"), -1f);
                if (pv.get("color") != null) mt.tint = Json.vec(pv.get("color"), 3);
            }
        }
        return md;
    }

    private static void readMtl(ModelData md, File f) throws IOException {
        if (!f.isFile()) {
            return;
        }
        Mat cur = null;
        for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] t = line.split("\\s+");
            switch (t[0]) {
                case "newmtl":
                    cur = new Mat();
                    cur.name = line.substring(7).trim();
                    md.mats.put(cur.name, cur);
                    break;
                case "map_Kd":
                    if (cur != null) cur.texture = line.substring(6).trim().replace('\\', '/');
                    break;
                case "map_Bump":
                case "norm":
                    if (cur != null) {
                        String r = line.substring(t[0].length()).trim();
                        if (r.startsWith("-bm ")) {                 // Staerke: "map_Bump -bm 0.6 textures/x.png"
                            String[] q = r.split("\\s+", 3);
                            cur.normalStrength = f(q[1]);
                            r = q.length > 2 ? q[2] : "";
                        }
                        cur.normal = r.replace('\\', '/');
                    }
                    break;
                case "d":
                    if (cur != null && t.length >= 2) cur.alpha = Math.max(0.02f, Math.min(1f, f(t[1])));
                    break;
                case "Ke":
                    if (cur != null && t.length >= 4) cur.glow = f(t[1]) + f(t[2]) + f(t[3]) > 0.01f;
                    break;
                case "Ns":
                    if (cur != null) cur.shine = Math.max(0f, Math.min(1f, (f(t[1]) - 10f) / 240f));
                    break;
                default: break;
            }
        }
    }

    private static final class Builder {
        final String group, material;
        final float[] pivot;
        final List<Float> pos = new ArrayList<>(), nrm = new ArrayList<>(), uv = new ArrayList<>();
        final List<Integer> idx = new ArrayList<>();
        final Map<String, Integer> seen = new HashMap<>();
        int count;

        Builder(String g, String m, float[] pivot) {
            group = g;
            material = m;
            this.pivot = pivot;
        }

        void add(float[] p, float[] n, float[] t) {
            float x = p[0] - pivot[0], y = p[1] - pivot[1], z = p[2] - pivot[2];
            String key = q(x) + "," + q(y) + "," + q(z) + "|" + q(n[0] * 100) + "," + q(n[1] * 100) + "," + q(n[2] * 100) + "|" + q(t[0] * 10) + "," + q(t[1] * 10);
            Integer i = seen.get(key);
            if (i == null) {
                i = count++;
                seen.put(key, i);
                pos.add(x); pos.add(y); pos.add(z);
                float[] u = unit(n);
                nrm.add(u[0]); nrm.add(u[1]); nrm.add(u[2]);
                uv.add(t[0]); uv.add(t[1]);
            }
            idx.add(i);
        }

        private static long q(float f) {
            return Math.round(f * 10000.0);
        }

        Part build() {
            Part p = new Part();
            p.group = group;
            p.material = material;
            p.pivot = pivot.clone();
            p.pos = toArr(pos);
            p.nrm = toArr(nrm);
            p.uv = toArr(uv);
            p.idx = new int[idx.size()];
            for (int k = 0; k < p.idx.length; k++) p.idx[k] = idx.get(k);
            return p;
        }
    }

    private static float[] toArr(List<Float> l) {
        float[] a = new float[l.size()];
        for (int k = 0; k < a.length; k++) a[k] = l.get(k);
        return a;
    }

    private static final float[] ZERO2 = { 0f, 0f };

    private static float f(String s) {
        return Float.parseFloat(s);
    }

    private static int ref(String s, int size) {
        int i = Integer.parseInt(s);
        return i < 0 ? size + i : i - 1;
    }

    static float[] sub(float[] a, float[] b) {
        return new float[] { a[0] - b[0], a[1] - b[1], a[2] - b[2] };
    }

    static float[] cross(float[] a, float[] b) {
        return new float[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static float len(float[] a) {
        return (float) Math.sqrt(dot(a, a));
    }

    static float[] unit(float[] a) {
        float l = len(a);
        return l < 1e-12f ? new float[] { 0, 1, 0 } : new float[] { a[0] / l, a[1] / l, a[2] / l };
    }
}
