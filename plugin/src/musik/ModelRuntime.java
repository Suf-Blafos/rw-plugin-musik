package musik;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.risingworld.api.assets.MaterialAsset;
import net.risingworld.api.assets.MeshAsset;
import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.collider.BoxCollider;
import net.risingworld.api.utils.Crosshair;
import net.risingworld.api.utils.Quaternion;
import net.risingworld.api.utils.Vector3f;
import net.risingworld.api.worldelements.GameObject;
import net.risingworld.api.worldelements.Light;
import net.risingworld.api.worldelements.Model;

/**
 * Macht aus den Modelldaten Spiel-Objekte: Meshes und Materialien je Modell (einmal erzeugt, von allen Anlagen
 * geteilt), dazu pro Spieler und Anlage eigene Model-Objekte und Kollisionsboxen (Lehre aus dem Slideshow-Plugin:
 * Objekte nie zwischen Spielern teilen; Meshes mit uploadMeshData(false), sonst sieht nur der erste Spieler das Modell).
 */
final class ModelRuntime {

    static final class Def {
        String name;
        ModelData data;
        MeshAsset[] meshes;                       // je Teil
        final Map<String, MaterialAsset> mats = new HashMap<>();   // je Material (geteilt)
    }

    /** Die Objekte einer Anlage fuer EINEN Spieler. */
    static final class Parts {
        final List<Model> models = new ArrayList<>();
        final List<ModelData.Part> partOf = new ArrayList<>();      // gleiche Reihenfolge wie models
        final Map<String, List<Integer>> groupIdx = new HashMap<>(); // Gruppe -> Indizes in models
        final List<GameObject> colliders = new ArrayList<>();
        final List<Light> lights = new ArrayList<>();
        boolean lightsOn;
        // Discokugel (je Spieler): zuletzt gezeigter Schlag, gesendete Helligkeiten/Farben
        int discoBeat = -2;
        final float[] discoSent = { -1f, -1f, -1f };
        int discoColor = -1;
        long discoNext;
        // Strahler (je Spieler): Bewegung des Kopfes
        long swingStep = Long.MIN_VALUE;   // zuletzt gesendeter Schritt
        float swingOff;                    // zuletzt gesendeter Ausschlag (Grad um die Grundneigung)

        /** Lichter, die fest an einem Modellteil haengen (Strahler): das Spiel sendet und entfernt sie mit dem Teil. */
        final java.util.Set<GameObject> kids = new java.util.HashSet<>();

        /** Alles, was einzeln beim Spieler angemeldet / abgemeldet wird (ohne angehaengte Teile). */
        List<GameObject> roots() {
            List<GameObject> l = all();
            l.removeAll(kids);
            return l;
        }

        List<GameObject> all() {
            List<GameObject> l = new ArrayList<>(models);
            l.addAll(colliders);
            l.addAll(lights);
            return l;
        }
    }

    /** Faktor fuer die Helligkeit der Innenbeleuchtung (settings: lightIntensity). */
    float lightFactor = 1f;
    private final File modelsDir;
    private final boolean mirrorX;
    final Map<String, Def> defs = new LinkedHashMap<>();
    private final Set<String> bad = new HashSet<>();
    private final Map<String, TextureAsset> textures = new HashMap<>();
    boolean crosshair = true;
    int colliderLayer = -1;
    private static boolean crosshairWarned, unlitWarned;

    ModelRuntime(File modelsDir, boolean mirrorX) {
        this.modelsDir = modelsDir;
        this.mirrorX = mirrorX;
    }

    /** Namen aller Modelle im Ordner (ohne .obj), alphabetisch. */
    /** Prototypen aus der Testphase: werden nicht mehr geladen (alte Dateien duerfen liegen bleiben). */
    static final java.util.Set<String> OBSOLETE = new java.util.HashSet<>(java.util.Arrays.asList(
            "Discokugel Test", "Leuchtkugel dunkel", "Leuchtkugel silber"));

    List<String> names() {
        List<String> l = new ArrayList<>();
        File[] fs = modelsDir.listFiles((d, n) -> n.toLowerCase().endsWith(".obj"));
        if (fs != null) {
            for (File f : fs) {
                String n = f.getName().substring(0, f.getName().length() - 4);
                if (!OBSOLETE.contains(n)) l.add(n);
            }
        }
        l.sort(String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    /** Geraete fuer die Auswahl im Editor (ohne versteckte Varianten). */
    List<String> selectable() {
        List<String> l = new ArrayList<>();
        for (String n : names()) {
            Def d = def(n);
            if (d != null && !d.data.hidden) l.add(n);
        }
        return l;
    }

    Def def(String name) {
        Def d = defs.get(name);
        if (d != null || bad.contains(name)) return d;
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) return null;
        try {
            ModelData md = ModelData.load(new File(modelsDir, name + ".obj"), mirrorX);
            d = new Def();
            d.name = name;
            d.data = md;
            d.meshes = new MeshAsset[md.parts.size()];
            long uid = System.nanoTime();
            for (int i = 0; i < md.parts.size(); i++) {
                ModelData.Part p = md.parts.get(i);
                int vc = p.pos.length / 3;
                MeshAsset m = MeshAsset.create("Musik_" + uid + "_" + i, vc, p.idx.length);
                for (int k = 0; k < vc; k++) {
                    m.addVertex(p.pos[k * 3], p.pos[k * 3 + 1], p.pos[k * 3 + 2]);
                    m.addNormal(new Vector3f(p.nrm[k * 3], p.nrm[k * 3 + 1], p.nrm[k * 3 + 2]));
                    m.addUV(p.uv[k * 2], p.uv[k * 2 + 1]);
                }
                m.addIndices(p.idx);
                m.uploadMeshData(false);    // NIE true: sonst bekommt jeder weitere Spieler ein leeres Mesh
                d.meshes[i] = m;
            }
            for (ModelData.Mat mt : md.mats.values()) {
                d.mats.put(mt.name, material(mt, "Musik_" + name + "_" + mt.name));
            }
            defs.put(name, d);
            MusicPlugin.log("Modell \"" + name + "\" geladen: " + md.triangles + " Dreiecke, " + md.parts.size() + " Teile, "
                    + md.anims.size() + " animierte Gruppen.");
            return d;
        } catch (Throwable t) {
            bad.add(name);
            MusicPlugin.log("Modell \"" + name + "\" ist nicht nutzbar: " + t);
            return null;
        }
    }

    /** Neues Material nach Vorgabe aus der .mtl (Textur, Glanz, Leuchten). */
    MaterialAsset material(ModelData.Mat mt, String assetName) {
        MaterialAsset m = MaterialAsset.create(assetName + "_" + System.nanoTime());
        TextureAsset tex = null;
        if (mt.construction >= 0) {                          // Bautextur des Spiels (ab 0.9.4.5)
            try {
                tex = TextureAsset.loadConstructionTexture(mt.construction);
            } catch (Throwable e) {
                MusicPlugin.log("Bautextur " + mt.construction + " nicht ladbar: " + e);
            }
        }
        if (tex == null) tex = texture(mt.texture);
        if (tex != null) m.setTexture(tex);
        if (mt.texScale >= 0f) m.setTextureScale(mt.texScale, mt.texScale);
        TextureAsset nrm = texture(mt.normal);
        if (nrm != null) {                                   // Relief der Maserung: Licht faellt wie auf echtem Holz
            m.setNormalMap(nrm);
            m.setNormalMapStrength(mt.normalStrength);
        }
        if (mt.tint != null) m.setColor(mt.tint[0], mt.tint[1], mt.tint[2], mt.alpha);
        else m.setColor(1f, 1f, 1f, mt.alpha);
        if (mt.alpha < 0.999f) m.setFlags(MaterialAsset.Flags.Transparent);    // Glas
        m.setSmoothness(mt.smooth >= 0f ? mt.smooth : Math.min(0.9f, mt.shine * 0.85f));
        String n = mt.name.toLowerCase();
        m.setMetallic(mt.metallic >= 0f ? mt.metallic : n.contains("chrom") || n.contains("alu") ? 0.6f : 0f);
        if (mt.glow) makeUnlit(m);
        m.applyChanges();
        return m;
    }

    TextureAsset texture(String rel) {
        if (rel == null) return null;
        TextureAsset t = textures.get(rel);
        if (t != null) return t;
        File f = new File(modelsDir, rel);
        if (!f.isFile()) {
            MusicPlugin.log("Textur fehlt: " + rel);
            return null;
        }
        t = TextureAsset.loadFromFile(f.getAbsolutePath());   // einmal laden, von allen Modellen geteilt
        textures.put(rel, t);
        return t;
    }

    /** Material einer Anlage: animierte Materialien bekommt jede Anlage als eigene Kopie, alle anderen werden geteilt. */
    MaterialAsset materialFor(Station st, Def d, String matName) {
        if (d.data.matAnims.containsKey(matName)) {
            MaterialAsset m = st.ownMats.get(matName);
            if (m == null) {
                m = material(d.data.mats.get(matName), "Musik_St" + st.id + "_" + matName);
                ModelData.MatAnim ma = d.data.matAnims.get(matName);
                if (ma.gain > 1.001f) setIntensity(m, ma.gain);   // kraeftiger leuchten (HDR)
                float v = ("steady".equals(ma.type) || "lightcolor".equals(ma.type)) ? ma.min : "display".equals(ma.type) ? 0.45f : MusicPlugin.OFF_LEVEL;
                m.setColor(v, v, v, 1f);                  // aus, bis Musik laeuft
                m.applyChanges();
                st.matVal.put(matName, v);
                st.dispKey.put(matName, "");
                st.ownMats.put(matName, m);
            }
            return m;
        }
        return d.mats.get(matName);
    }

    Parts build(Station st, Def d) {
        initChanger(st, d);
        Parts pr = new Parts();
        for (int i = 0; i < d.data.parts.size(); i++) {
            ModelData.Part p = d.data.parts.get(i);
            Model m = new Model(d.meshes[i], materialFor(st, d, p.material));
            pr.models.add(m);
            pr.partOf.add(p);
            pr.groupIdx.computeIfAbsent(p.group, g -> new ArrayList<>()).add(pr.models.size() - 1);
        }
        for (float[] c : d.data.colliders) {
            GameObject go = new GameObject();
            go.setCollider(new BoxCollider(c[0], c[1], c[2], Math.max(0.02f, c[3]), Math.max(0.02f, c[4]), Math.max(0.02f, c[5])));
            if (colliderLayer >= 0) go.setLayer(colliderLayer);
            if (crosshair) setCrosshair(go);
            pr.colliders.add(go);
        }
        // Discokugel: Anzahl der Lichter nach Qualitaetsstufe (hoch 3, mittel 1, niedrig 0); Helligkeit steuert die Lichtshow
        // niedrig: 1 Licht OHNE Schatten (taucht den Raum sanft in die Farbe, sehr guenstig, aber keine Lichtpunkte)
        int maxLamps = !d.data.disco ? d.data.lamps.size() : st.lightQuality >= 2 ? d.data.lamps.size() : 1;
        boolean noShadow = d.data.disco && st.lightQuality == 0;
        for (ModelData.Lamp l : d.data.lamps) {
            if (pr.lights.size() >= maxLamps) break;
            int rgba = (Math.round(l.color[0] * 255) << 24) | (Math.round(l.color[1] * 255) << 16) | (Math.round(l.color[2] * 255) << 8) | 0xFF;
            Light li = new Light(l.spot ? Light.Type.Spot : Light.Type.Point, st.playing && !d.data.disco && !d.data.spotlight ? l.intensity * lightFactor : 0f, l.range * st.scale, rgba);
            if (l.spot) {
                float ang = d.data.spotlight ? st.beamAngle : l.angle;
                li.setSpotAngle(ang);
                li.setSpotInnerAngle(ang * 0.55f);
            }
            if (d.data.spotlight) {
                li.setRadius(0.08f * st.scale);              // Lichtquelle so gross wie die Linse: Kegel beginnt breit
                li.setVolumetrics(st.beamVisible);
                if (st.beamVisible) li.setVolumetricsIntensity(MusicPlugin.beamFog(st));
            }
            li.setShadowsEnabled(l.shadows && !noShadow);
            if (l.shadows && !noShadow) li.setShadowsMapResolution(l.shadowRes);
            if (noShadow) li.setRange(Math.min(l.range, 8f) * st.scale);
            pr.lights.add(li);
            ModelData.Anim fa = l.follow == null ? null : d.data.anims.get(l.follow);
            List<Integer> head = pr.groupIdx.get(l.follow);
            if (fa != null && "tilt".equals(fa.type) && head != null) {
                // Licht als Kind des neigbaren Kopfes: dreht sich zwangslaeufig exakt mit. (Vorher zwei eigene Bewegungen fuer
                // Position und Richtung: die liefen im Spiel auseinander, der Lichtkegel passte nicht zum Kopf.)
                float[] piv = fa.pivot != null ? fa.pivot : new float[3];
                li.setLocalPosition(l.pos[0] - piv[0], l.pos[1] - piv[1], l.pos[2] - piv[2]);      // im Mass des Modells (Groesse kommt vom Kopf)
                li.setLocalRotation(api(fromTo(new float[] { 0, 0, 1 }, l.dir)));
                pr.models.get(head.get(head.size() - 1)).addChild(li);
                pr.kids.add(li);
            }
        }
        pr.lightsOn = st.playing;
        pose(st, d, pr);
        return pr;
    }

    /** Kopf eines Strahlers in dur Sekunden weich auf Grundneigung + off (Grad) bewegen, das Licht wandert mit. */
    void swing(Station st, Def d, Parts pr, float off, float dur) {
        float from = pr.swingOff;
        pr.swingOff = off;
        float deg = Math.abs(off - from);
        if (deg < 0.05f) return;
        dur = Math.max(0.1f, dur);
        for (Map.Entry<String, List<Integer>> e : pr.groupIdx.entrySet()) {
            ModelData.Anim a = d.data.anims.get(e.getKey());
            if (a == null || !"tilt".equals(a.type)) continue;
            Quaternion q = groupRot(st, a, st.tilt + off);
            for (int i : e.getValue()) pr.models.get(i).rotateToLocalRotation(q, deg / dur * MusicPlugin.rotSpeedFactor);
        }
    }

    /** Stellt alle Teile sofort an ihren Platz (inkl. aktueller Animationsstellung). */
    void pose(Station st, Def d, Parts pr) {
        pr.swingOff = 0f;                          // Strahler steht wieder in der Grundneigung
        pr.swingStep = Long.MIN_VALUE;
        float[] qs = yawQuat(st.yaw);
        Quaternion qsApi = api(qs);
        for (int i = 0; i < pr.models.size(); i++) {
            Model m = pr.models.get(i);
            ModelData.Part p = pr.partOf.get(i);
            ModelData.Anim a = d.data.anims.get(p.group);
            if (a == null) {
                m.setLocalPosition(st.x, st.y, st.z);
                m.setLocalRotation(qsApi);
            } else {
                m.setLocalPosition(groupPos(st, a, p, animOffset(st, a)));
                m.setLocalRotation(api(localRot(st, a, animAngle(st, a))));
            }
            m.setLocalScale(st.scale, st.scale, st.scale);
        }
        for (int i = 0; i < pr.lights.size() && i < d.data.lamps.size(); i++) {
            ModelData.Lamp l = d.data.lamps.get(i);
            float[] lp = l.pos, ld = l.dir;
            if (pr.kids.contains(pr.lights.get(i))) continue;   // haengt am Kopf
            pr.lights.get(i).setLocalPosition(world(st, lp));
            if (l.spot) pr.lights.get(i).setLocalRotation(api(mul(qs, fromTo(new float[] { 0, 0, 1 }, ld))));   // Spot leuchtet entlang +Z
        }
        for (GameObject go : pr.colliders) {
            go.setLocalPosition(st.x, st.y, st.z);
            go.setLocalRotation(qsApi);
            go.setLocalScale(st.scale, st.scale, st.scale);
        }
    }

    // ------------------------------------------------------------------ Animationswerte

    static float animOffset(Station st, ModelData.Anim a) {
        switch (a.type) {
            case "telescope": return st.antennaOut ? a.travel : 0f;
            case "progress": return a.travel * Math.max(0f, Math.min(1f, st.progress));
            case "pump":
                if (a.indep) return Boolean.TRUE.equals(st.partOn.get(a.group)) ? a.travel : 0f;
                return st.pumpOut ? a.travel : 0f;
            case "hide": return Boolean.TRUE.equals(st.partOn.get(a.group)) ? 0f : a.travel;
            case "bar": {
                Float l = st.barLevel.get(a.group);
                return a.travel * (1f - (l == null ? 0.03f : l));
            }
            default: return 0f;
        }
    }

    static float animAngle(Station st, ModelData.Anim a) {
        if ("tilt".equals(a.type)) return st.tilt;
        if ("rotate".equals(a.type)) return rotAngle(st.rotTime, a);
        if ("swing".equals(a.type)) {
            Float o = st.seqAngle.get(a.group);
            return o != null ? o : (st.armOut ? a.angle : 0f);
        }
        if ("needle".equals(a.type)) {           // Zeiger: Ausschlag 0..1 mal voller Winkel
            Float lv = st.barLevel.get(a.group);
            return (lv == null ? 0f : lv) * a.angle;
        }
        if ("step".equals(a.type)) {
            Float o = st.stepAngle.get(a.group);
            return o == null ? 0f : o;
        }
        return 0f;
    }

    /** Winkel einer drehenden Gruppe nach t Sekunden Drehung (jede Gruppe mit ihrer eigenen Geschwindigkeit). */
    static float rotAngle(double t, ModelData.Anim a) {
        return (float) ((t * a.degPerS) % 360.0);
    }

    /** Weltposition des Ursprungs eines animierten Teils (Drehpunkt + Verschiebung entlang der Achse). */
    static Vector3f groupPos(Station st, ModelData.Anim a, ModelData.Part p, float offset) {
        float[] local = p.pivot.clone();
        if ("telescope".equals(a.type) || "bar".equals(a.type) || "pump".equals(a.type) || "progress".equals(a.type) || "hide".equals(a.type)) {
            for (int k = 0; k < 3; k++) local[k] += a.axis[k] * offset;
        }
        float[] co = st.chOffset.get(a.group);
        if (co != null) {
            for (int k = 0; k < 3; k++) local[k] += co[k];
        }
        if (a.lift != 0f && Boolean.TRUE.equals(st.partOn.get(a.group + "#lift"))) local[1] += a.lift;
        Float so = st.seqOffset.get(a.group);
        if (so != null && a.seqAxis != null) {
            for (int k = 0; k < 3; k++) local[k] += a.seqAxis[k] * so;
        }
        float[] w = rotate(yawQuat(st.yaw), new float[] { local[0] * st.scale, local[1] * st.scale, local[2] * st.scale });
        return new Vector3f(st.x + w[0], st.y + w[1], st.z + w[2]);
    }

    static Quaternion groupRot(Station st, ModelData.Anim a, float angle) {
        return api(localRot(st, a, angle));
    }

    /** Drehung einer Gruppe: Aufstellung * Kippen (Wechsler) * eigene Animation. */
    static float[] localRot(Station st, ModelData.Anim a, float angle) {
        float[] q = yawQuat(st.yaw);
        Float fl = st.chFlip.get(a.group);
        if (fl != null && fl != 0f && a.flipAxis != null) q = mul(q, axisAngle(a.flipAxis, fl));
        return mul(q, animQuat(a, angle));
    }

    /** Wechsler: verstecktes Regalfach (die aufgelegte Platte stammt daraus) beim ersten Aufbau setzen. */
    static void initChanger(Station st, Def d) {
        ModelData.Changer ch = d.data.changer;
        if (ch == null) return;
        for (ModelData.Anim a : d.data.anims.values()) if (a.changer) a.flipAxis = ch.flipAxis;
        if (st.chSlot >= 0) return;
        st.chSlot = Math.max(0, Math.min(ch.slotX.length - 1, ch.startSlot));
        st.chOffset.put(ch.slotPrefix + st.chSlot, ch.hide.clone());
    }

    /** Drehung, die Vektor a auf Vektor b dreht (x, y, z, w). */
    static float[] fromTo(float[] a, float[] b) {
        float la = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        float lb = (float) Math.sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]);
        float ax = a[0] / la, ay = a[1] / la, az = a[2] / la, bx = b[0] / lb, by = b[1] / lb, bz = b[2] / lb;
        float cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx;
        float w = 1f + ax * bx + ay * by + az * bz;
        if (w < 1e-6f) return new float[] { 0, 1, 0, 0 };        // entgegengesetzt: 180 Grad um Y
        float n = (float) Math.sqrt(cx * cx + cy * cy + cz * cz + w * w);
        return new float[] { cx / n, cy / n, cz / n, w / n };
    }

    static float[] animQuat(ModelData.Anim a, float deg) {
        if (deg == 0f) return new float[] { 0, 0, 0, 1 };
        return axisAngle(a.axis, deg);
    }

    /** Weltpunkt eines Modellpunkts (Modellkoordinaten). */
    static Vector3f world(Station st, float[] local) {
        float[] w = rotate(yawQuat(st.yaw), new float[] { local[0] * st.scale, local[1] * st.scale, local[2] * st.scale });
        return new Vector3f(st.x + w[0], st.y + w[1], st.z + w[2]);
    }

    // ------------------------------------------------------------------ Quaternionen (x, y, z, w)

    static float[] yawQuat(float yawDeg) {
        double h = Math.toRadians(yawDeg) / 2;
        return new float[] { 0f, (float) Math.sin(h), 0f, (float) Math.cos(h) };
    }

    static float[] axisAngle(float[] axis, float deg) {
        float l = (float) Math.sqrt(axis[0] * axis[0] + axis[1] * axis[1] + axis[2] * axis[2]);
        if (l < 1e-9f) return new float[] { 0, 0, 0, 1 };
        double h = Math.toRadians(deg) / 2;
        float s = (float) Math.sin(h) / l;
        return new float[] { axis[0] * s, axis[1] * s, axis[2] * s, (float) Math.cos(h) };
    }

    static float[] mul(float[] a, float[] b) {
        return new float[] {
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2] };
    }

    static float[] rotate(float[] q, float[] v) {
        // v' = q * v * q^-1
        float[] p = { v[0], v[1], v[2], 0f };
        float[] qi = { -q[0], -q[1], -q[2], q[3] };
        float[] r = mul(mul(q, p), qi);
        return new float[] { r[0], r[1], r[2] };
    }

    static Quaternion api(float[] q) {
        return new Quaternion(q[0], q[1], q[2], q[3]);
    }

    // ------------------------------------------------------------------ Hilfen

    /** Fadenkreuz "Musik" beim Anschauen (Feld ist nicht oeffentlich; klappt es nicht, bleibt das normale). */
    private static void setCrosshair(GameObject go) {
        try {
            java.lang.reflect.Field f = GameObject.class.getDeclaredField("crosshair");
            f.setAccessible(true);
            f.set(go, Crosshair.Music);
        } catch (Throwable e) {
            if (!crosshairWarned) {
                crosshairWarned = true;
                MusicPlugin.log("Fadenkreuz-Symbol konnte nicht gesetzt werden (harmlos): " + e);
            }
        }
    }

    /**
     * Leuchtkraft eines Materials erhoehen. Die Farbe selbst ist auf 0..1 begrenzt (8 Bit je Kanal); das Spiel
     * uebertraegt aber zusaetzlich "colorIntensity". Das Feld hat keinen Setter, daher wie bei makeUnlit per Reflection.
     */
    static void setIntensity(MaterialAsset m, float v) {
        try {
            java.lang.reflect.Field f = MaterialAsset.class.getDeclaredField("colorIntensity");
            f.setAccessible(true);
            f.setFloat(m, v);
        } catch (Throwable t) {
            // aeltere/neuere API: dann eben normale Helligkeit
        }
    }

    /** Leuchtende Teile (Display, Skalen, LEDs) auf "Unlit" stellen (Feld nicht oeffentlich, wie im Slideshow-Plugin). */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    static void makeUnlit(MaterialAsset m) {
        try {
            java.lang.reflect.Field f = MaterialAsset.class.getDeclaredField("materialType");
            f.setAccessible(true);
            f.set(m, Enum.valueOf((Class<Enum>) f.getType(), "Unlit"));
        } catch (Throwable e) {
            if (!unlitWarned) {
                unlitWarned = true;
                MusicPlugin.log("Leuchtende Materialien nicht moeglich (harmlos): " + e);
            }
        }
    }

    void disposeAll() {
        for (Def d : defs.values()) {
            for (MeshAsset m : d.meshes) quiet(m);
            for (MaterialAsset m : d.mats.values()) quiet(m);
        }
        for (TextureAsset t : textures.values()) quiet(t);
        defs.clear();
        textures.clear();
    }

    static void quiet(net.risingworld.api.assets.Asset a) {
        if (a == null) return;
        try {
            a.dispose();
        } catch (Throwable e) {
            // ignorieren
        }
    }
}
