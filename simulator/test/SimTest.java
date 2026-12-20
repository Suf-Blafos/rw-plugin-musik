package musik;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import net.risingworld.api.*;
import net.risingworld.api.objects.*;
import net.risingworld.api.events.player.*;
import net.risingworld.api.events.player.ui.*;
import net.risingworld.api.ui.*;
import net.risingworld.api.utils.*;
import net.risingworld.api.worldelements.*;
import net.risingworld.api.sounds.Sound;
import net.risingworld.api.assets.*;

/** Simulator: spielt die wichtigsten Ablaeufe mit Ersatzklassen durch. Ersetzt KEINEN Test im echten Spiel. */
public class SimTest {
    static MusicPlugin pl;
    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok    " : "  FEHLER ") + what);
        if (!ok) fails++;
    }

    @SuppressWarnings("unchecked")
    static <T> T get(Object o, String f) throws Exception {
        Field x = o.getClass().getDeclaredField(f);
        x.setAccessible(true);
        return (T) x.get(o);
    }

    static void set(Object o, String f, Object v) throws Exception {
        Field x = o.getClass().getDeclaredField(f);
        x.setAccessible(true);
        x.set(o, v);
    }

    static void tick() {
        for (net.risingworld.api.Timer t : new ArrayList<>(Sim.timers)) if (t.interval >= 1f) t.task.run();
    }

    static void fast(int n) throws Exception {
        for (int i = 0; i < n; i++) {
            for (net.risingworld.api.Timer t : new ArrayList<>(Sim.timers)) if (t.interval < 1f) t.task.run();
            Thread.sleep(100);
        }
    }

    static UILabel find(Player p, String text) {
        for (UIElement e : p.ui) {
            UILabel l = find(e, text);
            if (l != null) return l;
        }
        return null;
    }

    static UILabel find(UIElement e, String text) {
        if (e instanceof UILabel && ((UILabel) e).text != null && ((UILabel) e).text.startsWith(text) && e.clickable) return (UILabel) e;
        for (UIElement c : e.children) {
            UILabel l = find(c, text);
            if (l != null) return l;
        }
        return null;
    }

    static boolean click(Player p, String text) throws Exception {
        UILabel l = find(p, text);
        if (l == null) {
            System.out.println("    (Knopf nicht gefunden: " + text + ")");
            return false;
        }
        pl.onUIClick(new PlayerUIElementClickEvent(p, l));
        Thread.sleep(300);
        return true;
    }

    static int radial(Player p, String label) {
        if (p.radialLabels == null) return -1;
        for (int i = 0; i < p.radialLabels.length; i++) if (p.radialLabels[i].contains(label)) return i;
        return -1;
    }

    static boolean choose(Player p, String label) {
        int i = radial(p, label);
        if (i < 0) {
            System.out.println("    (Menuepunkt nicht gefunden: " + label + " in " + Arrays.toString(p.radialLabels) + ")");
            return false;
        }
        p.radialCb.onCall(i);
        return true;
    }

    static Object sess(Player p) throws Exception {
        return ((Map<Integer, Object>) get(pl, "sessions")).get(p.getDbID());
    }

    static String smode(Player p) throws Exception {
        Object x = sess(p);
        return x == null ? "-" : String.valueOf((Object) get(x, "mode"));
    }

    /** Player-Fenster der angeschauten Anlage frisch oeffnen (F) und einen Knopf druecken. */
    static void ui(Player p, String what) throws Exception {
        Object x = sess(p);
        if (x != null) {
            Method cs = MusicPlugin.class.getDeclaredMethod("closeSession", x.getClass());
            cs.setAccessible(true);
            cs.invoke(pl, x);
        }
        pl.onInteract(new PlayerGameObjectInteractionEvent(p, findColl(p)));
        press(p, what);
    }

    /** Knopf im offenen Player-Fenster: play/pause, stop, prev, next oder ein Text. */
    static void press(Player p, String what) throws Exception {
        Object x = sess(p);
        if (x == null || !"PLAYER".equals(smode(p))) {
            System.out.println("    (kein Player-Fenster offen fuer " + what + ")");
            return;
        }
        if (what.equals("open")) return;
        Object v = get(x, "view");
        String f = null;
        switch (what) {
            case "Abspielen": case "Pause": f = "play"; break;
            case "Stopp": f = "stop"; break;
            case "Weiter": f = "next"; break;
            case "Zurück": f = "prev"; break;
            default: break;
        }
        if (f != null) {
            pl.onUIClick(new PlayerUIElementClickEvent(p, (UIElement) get(v, f)));
            Thread.sleep(300);
        } else {
            click(p, what);
        }
    }

    /** Seite "Verwaltung der Anlage" ueber den Knopf im Player-Fenster. */
    static void manage(Player p) throws Exception {
        if (!"PLAYER".equals(smode(p))) pl.onInteract(new PlayerGameObjectInteractionEvent(p, findColl(p)));
        click(p, "⚙");
        fast(2);
    }

    static Map<Integer, Station> stations() throws Exception {
        return get(pl, "stations");
    }

    public static void main(String[] a) throws Exception {
        File dir = new File(Plugin.PATH);
        System.out.println("Plugin-Ordner: " + dir);
        pl = new MusicPlugin();
        Player A = new Player(1, "UID_A", "Stefan", true);
        Player B = new Player(2, "UID_B", "Gast", false);
        A.pos = new Vector3f(100, 50, 100);
        A.view = new Vector3f(0, 0, 1);
        B.pos = new Vector3f(103, 50, 100);
        Server.players.add(A);
        Server.players.add(B);
        pl.onEnable();
        check(!new File(dir, "music/server").exists() && !new File(dir, "music/players").exists()
                && new File(dir, "music/Cinematic Music (nastelbom).mp3").isFile() && new File(dir, "music/Lizenzen/lizenz.txt").isFile(),
                "alte Ablage umgestellt: MP3s und Lizenzen direkt in music, server/ und players/ entfernt");
        pl.onSpawn(new PlayerSpawnEvent(A));
        pl.onSpawn(new PlayerSpawnEvent(B));
        check(A.keys.contains(Key.F) && A.listen, "F-Taste ist registriert (Ersatzweg)");

        System.out.println("\n0) Bestaetigung beim ersten Verwenden");
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        check(find(A, "Ich bestätige") != null && find(A, "Neue Anlage") == null, "erstes /music: erst die Bestaetigung, noch keine Verwaltung");
        click(A, "Ablehnen");
        check(find(A, "Neue Anlage") == null, "Ablehnen: Plugin bleibt gesperrt");
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        check(find(A, "Ich bestätige") != null, "erneut /music: Bestaetigung wird wieder verlangt");
        click(A, "Ich bestätige");
        fast(2);
        check(find(A, "Neue Anlage") != null, "nach Bestaetigung oeffnet sich die Verwaltung");
        java.io.File zf = new java.io.File("/tmp/musiksim/zustimmungen.properties");
        check(zf.exists() && new String(java.nio.file.Files.readAllBytes(zf.toPath()), "UTF-8").contains(A.getUID()), "Bestaetigung gespeichert (zustimmungen.properties)");
        click(A, "X");

        System.out.println("\n1) Aufstellen mit /music (Admin)");
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        check(find(A, "Neue Anlage") != null, "Verwaltung offen (keine zweite Bestaetigung)");
        click(A, "Neue Anlage");
        Library lib = get(pl, "lib");
        ModelRuntime models = get(pl, "models");
        for (int i = 0; i < 14; i++) click(A, ">");                        // alle Modelle einmal durchschalten
        check(models.defs.size() == 14, "alle 14 Modelle laden (" + models.defs.keySet() + ")");
        boolean meshesOk = true;
        for (ModelRuntime.Def d : models.defs.values()) for (MeshAsset m : d.meshes) meshesOk &= m.uploaded && !m.cleanup;
        check(meshesOk, "alle Meshes mit uploadMeshData(false) hochgeladen");
        int before = A.objects.size();
        check(before > 0, "Vorschau ist sichtbar (" + before + " Objekte)");
        click(A, "Speichern");
        check(stations().size() == 1, "Anlage gespeichert");
        Station st = stations().values().iterator().next();
        check(st.model.equals("Stereoanlage"), "Modell ist Stereoanlage (Standard)");
        check(st.z - 100f > 3f && st.z - 100f < 6f && Math.abs(st.yaw) > 170, "steht gut sichtbar vor dem Spieler, Vorderseite zum Spieler (Abstand " + (st.z - 100f) + " m, yaw=" + st.yaw + ")");
        check(Math.abs(st.scale - 1.6f) < 0.01f, "Grundgroesse Stereoanlage 160 % (" + st.scale + ")");
        check(A.objects.isEmpty(), "Vorschau nach dem Speichern entfernt");
        tick();
        check(!A.objects.isEmpty() && !B.objects.isEmpty(), "beide Spieler bekommen die Objekte (A " + A.objects.size() + ", B " + B.objects.size() + ")");
        Set<GameObject> common = new HashSet<>(A.objects);
        common.retainAll(B.objects);
        check(common.isEmpty(), "Spieler bekommen eigene Objekt-Kopien (keine geteilten Objekte)");
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));

        System.out.println("\n2) Bedienen mit F (Admin, Ersatzweg ueber Taste)");
        A.view = new Vector3f(0, 0, 1);      // Blick geradeaus (ueber die niedrige Anlage hinweg): Toleranz muss greifen
        pl.onKey(new PlayerKeyEvent(A, Key.F, true));
        fast(4);
        check(sess(A) == null, "Blick geradeaus ueber die Anlage: kein Fenster (Winkel zu gross)");
        A.view = new Vector3f(0, -0.55f, 0.83f);
        pl.onKey(new PlayerKeyEvent(A, Key.F, true));
        fast(4);
        check("PLAYER".equals(smode(A)) && A.radialLabels == null, "F oeffnet das Player-Fenster (kein Radialmenue)");
        check(find(A, "⚙") != null && findAny(A, "Alle Titel") && findAny(A, "JETZT LÄUFT"), "Admin sieht \"Verwaltung der Anlage\", Playlists und \"Jetzt läuft\"");
        press(A, "Abspielen");
        tick();
        check(st.playing, "Anlage spielt");
        check(A.sounds.size() == 1 && B.sounds.size() == 1, "beide Spieler im Radius hoeren (A " + A.sounds.size() + ", B " + B.sounds.size() + ")");
        check(!A.gameMusic && !B.gameMusic, "Spielmusik bei beiden aus");
        float mn = A.sounds.get(0).min, mx = A.sounds.get(0).max;
        float t = (st.radius - mn) / (mx - mn), volAtR = (1 - t) * (1 - t);
        check(Math.abs(mn - st.radius * 0.6f) < 0.01f && Math.abs(mx - st.radius * 1.5f) < 0.01f && volAtR > 0.25f && volAtR < 0.4f,
                "Lautstaerke: voll bis " + mn + " m, am Radius " + st.radius + " m noch " + Math.round(volAtR * 100) + " %, still bei " + mx + " m");
        check(SoundAsset.loads == 1, "Titel nur EINMAL als Asset geladen (" + SoundAsset.loads + ")");

        System.out.println("\n3) Besucher B (nicht freigegeben)");
        B.view = new Vector3f(-0.4f, 0, 0.9f);
        B.radialLabels = null;
        GameObject coll = null;
        for (GameObject g : B.objects) if (g.collider != null) coll = g;
        pl.onInteract(new PlayerGameObjectInteractionEvent(B, coll));
        check(B.radialLabels == null && B.msgs.get(B.msgs.size() - 1).contains("nicht freigegeben"), "B bekommt Hinweis statt Menue");
        manage(A);
        check("MANAGE".equals(smode(A)) && A.radialLabels == null && find(A, "Nur ich + Admins") != null && find(A, "✎") != null
                && find(A, "Übersicht der Anlagen") != null && find(A, "⚙  Plugin") != null && find(A, "einlesen") == null,
                "Verwaltung der Anlage als Seite im Fenster (kein Radialmenue)");
        click(A, "Alle Spieler");
        fast(2);
        check(st.shared && "MANAGE".equals(smode(A)), "Admin hat freigegeben, Seite bleibt offen");
        click(A, "Zurück");
        fast(2);
        check("PLAYER".equals(smode(A)), "Zurück oeffnet wieder den Player");
        pl.onInteract(new PlayerGameObjectInteractionEvent(B, coll));
        check(B.radialLabels == null && find(B, "Ich bestätige") != null, "B (erstes F): erst die Bestaetigung");
        click(B, "Ich bestätige");
        fast(2);
        check("PLAYER".equals(smode(B)), "nach Bestaetigung oeffnet sich das Player-Fenster der Anlage");
        check(find(B, "⚙") == null && find(B, "Musik neu einlesen") != null, "B: ohne Verwaltung der Anlage, aber mit \"Musik neu einlesen\"");
        String t1 = st.trackKey;
        press(B, "Weiter");
        tick();
        check(!st.trackKey.equals(t1), "Weiter wechselt den Titel (" + t1 + " -> " + st.trackKey + ")");
        check(A.sounds.size() == 1 && B.sounds.size() == 1, "nach Titelwechsel je ein Sound (A " + A.sounds.size() + ", B " + B.sounds.size() + ")");
        press(B, "+");
        check(Math.abs(st.volume - 0.9f) < 0.01f && Math.abs(A.sounds.get(0).vol - 0.9f) < 0.01f, "Lauter (+) wirkt auf laufende Sounds");
        check("PLAYER".equals(smode(B)) && findAny(B, "Lautstärke 90 %"), "Fenster bleibt offen und zeigt 90 %");
        check(findAny(A, "Lautstärke 90 %"), "A sieht die Änderung von B sofort");
        pl.onInteract(new PlayerGameObjectInteractionEvent(B, coll));
        check(sess(B) == null, "erneut F schliesst das Fenster");

        System.out.println("\n4) Ende eines Titels / Modi");
        st.mode = Station.MODE_ONE_LOOP;
        String k = st.trackKey;
        Sound oldA = A.sounds.get(0);
        st.elapsedMs = lib.tracks.get(k).durationMs + 1000;
        st.runningSince = -1;
        tick();
        check(st.trackKey.equals(k) && st.playing && st.position(System.currentTimeMillis()) < 2000, "Song endlos: gleicher Titel beginnt neu");
        check(!oldA.stopped && A.sounds.contains(oldA) && !st.sounds.containsKey(A.getDbID()) && !st.fading.isEmpty(),
                "Liedende: alter Ton wird nicht abgeschnitten, sondern blendet aus; neuer Ton wartet");
        fast(20);
        check(!oldA.stopped && oldA.vol > 0.02f && oldA.vol < 0.9f * 0.5f, "nach 2 s: deutlich leiser (" + oldA.vol + ")");
        fast(25);
        check(oldA.stopped && st.fading.isEmpty(), "nach ca. 4 s: alter Ton beendet");
        check(st.sounds.containsKey(A.getDbID()) && st.sounds.get(A.getDbID()) != oldA && Math.abs(st.sounds.get(A.getDbID()).vol - st.volume) < 0.01f,
                "danach startet der naechste Titel mit voller Lautstaerke");
        st.mode = Station.MODE_ONCE;
        List<Library.Track> pls = lib.all;
        st.trackKey = pls.get(pls.size() - 1).key;
        st.elapsedMs = pls.get(pls.size() - 1).durationMs + 1000;
        st.runningSince = -1;
        tick();
        check(!st.playing && st.sounds.isEmpty() && !st.fading.isEmpty(), "Playlist einmal: nach dem letzten Titel Stopp (letztes Lied blendet aus)");
        fast(45);
        check(A.sounds.isEmpty() && B.sounds.isEmpty(), "danach still");
        tick();
        check(A.gameMusic && B.gameMusic, "Spielmusik wieder an");
        st.mode = Station.MODE_ALL_LOOP;
        st.elapsedMs = pls.get(pls.size() - 1).durationMs + 1000;
        st.playing = true;
        tick();
        check(st.playing && st.trackKey.equals(pls.get(0).key), "Alle endlos: nach dem letzten kommt wieder der erste");

        System.out.println("\n5) Reichweite");
        Sound sA = A.sounds.get(0);
        A.pos = new Vector3f(100, 50, 142);    // 40 m weg: ausserhalb der Hoerweite (1,5 x 20), aber innerhalb der Weiterlauf-Zone
        tick();
        check(A.sounds.size() == 1 && A.sounds.get(0) == sA && A.gameMusic, "kurz raus: Sound laeuft unhoerbar weiter, Spielmusik an");
        A.pos = new Vector3f(100, 50, 100);
        tick();
        check(A.sounds.size() == 1 && A.sounds.get(0) == sA && !A.gameMusic, "wieder rein: derselbe Sound laeuft weiter (kein Neustart), Spielmusik aus");
        B.pos = new Vector3f(100, 50, 170);
        tick();
        check(B.sounds.isEmpty() && B.gameMusic, "B ausserhalb des Radius: kein Sound, Spielmusik an");
        check(!B.objects.isEmpty(), "B sieht die Anlage noch (Sichtweite 100 m)");
        A.pos = new Vector3f(100, 50, 170);
        tick();
        long p1 = st.position(System.currentTimeMillis());
        Thread.sleep(1200);
        tick();
        long p2 = st.position(System.currentTimeMillis());
        check(st.runningSince < 0 && Math.abs(p2 - p1) < 50, "niemand in der Naehe: Anlage haelt an der Stelle an");
        A.pos = new Vector3f(100, 50, 100);
        tick();
        check(A.sounds.size() == 1 && Math.abs(A.sounds.get(0).pos - p2 / 1000f) < 0.3f, "A kommt von weit her zurueck: neuer Sound, Position sofort gesetzt (" + A.sounds.get(0).pos + " s)");
        fast(12);
        check(Math.abs(A.sounds.get(0).pos - p2 / 1000f) < 1.6f, "nach kurzer Verzoegerung: Musik setzt an der Stelle fort (" + A.sounds.get(0).pos + " s, erwartet ~" + (p2 / 1000f) + ")");

        System.out.println("\n6) Animationen (Stereoanlage: Spektrum-Balken, Leuchtring)");
        int ref0 = Sim.refresh;
        fast(20);
        int moves = 0;
        for (GameObject g : A.objects) moves += g.moves;
        check(moves > 50, "Balken bewegen sich (" + moves + " Bewegungen in 2 s)");
        int refresh = Sim.refresh - ref0;
        check(refresh == 0, "Lichter leuchten ruhig: keine Material-Aenderungen waehrend des Spielens (" + refresh + " in 2 s)");

        System.out.println("\n7) Kein Upload, Musik vom Admin (Ordner + Neu einlesen)");
        ui(A, "open");
        check(!findAny(A, "Hochladen") && !findAny(A, "hochladen"), "Player-Fenster hat keinen Upload");
        Files.copy(new File(a[0]).toPath(), new File(dir, "music/Mein Lieblingslied.mp3").toPath(), StandardCopyOption.REPLACE_EXISTING);
        press(A, "Musik neu einlesen");
        check("PLAYER".equals(smode(A)) && find(A, "Mein Lieblingslied") != null, "Fenster bleibt offen und zeigt den neuen Titel");
        ui(B, "Musik neu einlesen");
        check(B.msgs.get(B.msgs.size() - 1).contains("gerade erst"), "zweites Einlesen innerhalb von 10 s wird abgewiesen");
        check(lib.tracks.size() == 3 && A.msgs.get(A.msgs.size() - 1).contains("1 neu"), "Neu einlesen findet den neuen Titel: " + A.msgs.get(A.msgs.size() - 1));
        Library.Track neu = null;
        for (Library.Track tr : lib.tracks.values()) if (tr.title.equals("Mein Lieblingslied")) neu = tr;
        check(neu != null && Math.abs(neu.durationMs - 165616) < 50, "Titel und Laenge stimmen (" + (neu == null ? "-" : neu.title + " " + Mp3Info.format(neu.durationMs)) + ")");

        System.out.println("\n8) Titel waehlen (Klick in der Liste)");
        press(A, "Mein Lieblingslied");
        tick();
        check(st.trackKey.equals(neu.key), "neuer Titel laeuft");
        check(findAny(A, "▶ ") && findAny(A, "Titel ") , "laufender Titel markiert, Zaehler \"Titel x von n\"");

        System.out.println("\n9) Titel aus dem Ordner entfernen");
        new File(dir, "music/Mein Lieblingslied.mp3").delete();
        Thread.sleep(10_100);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Musik");
        click(A, "Neu einlesen");
        tick();
        check(lib.tracks.size() == 2 && st.playing && !st.trackKey.equals(neu.key) && A.sounds.size() == 1, "entfernter Titel: Anlage spielt mit dem naechsten weiter");
        click(A, "Zurück");

        System.out.println("\n10) Berechtigungen / Limit");
        pl.onCommand(new PlayerCommandEvent(B, "/music"));
        check(B.msgs.get(B.msgs.size() - 1).contains("darfst keine"), "B ohne Erlaubnis: /music verweigert");
        click(A, "Einstellungen");
        click(A, "Erlauben");
        pl.onCommand(new PlayerCommandEvent(B, "/music"));
        for (int i = 0; i < 3; i++) {
            B.view = new Vector3f(i - 1, 0, 1);
            if (!click(B, "Neue Anlage")) break;
            click(B, "Speichern");
        }
        check(findAny(B, "Limit erreicht") && countOwner("UID_B") == 3, "B darf genau 3 Anlagen aufstellen (" + countOwner("UID_B") + ")");


        System.out.println("\n12) Plattenspieler (Stereoanlage alt) und Radio-Antenne");
        A.pos = new Vector3f(300, 50, 300);
        A.view = new Vector3f(0, -0.35f, 0.94f);
        B.pos = new Vector3f(900, 50, 900);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        click(A, ">");
        click(A, "Speichern");
        Station alt = null;
        for (Station x : stations().values()) if (x.model.equals("Stereoanlage alt")) alt = x;
        check(alt != null, "Stereoanlage alt aufgestellt");
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
        tick();
        tick();
        Map<Integer, ModelRuntime.Parts> parts = alt.parts;
        ModelRuntime.Parts pr = parts.get(A.getDbID());
        java.util.function.Function<String, Integer> rots = g -> { int r2 = 0; for (int i : pr.groupIdx.get(g)) r2 += pr.models.get(i).rots; return r2; };
        int arm0 = rots.apply("tonarm"), plat0 = rots.apply("plattenteller");
        fast(5);
        check(rots.apply("plattenteller") == plat0, "Teller steht, solange keine Musik laeuft");
        pl.onKey(new PlayerKeyEvent(A, Key.F, true));
        fast(4);
        press(A, "Abspielen");
        tick();
        check(rots.apply("tonarm") > arm0 && alt.armOut, "Tonarm schwenkt beim Abspielen auf die Platte");
        fast(10);
        check(rots.apply("plattenteller") > plat0 + 2, "Teller dreht sich bei Musik (" + (rots.apply("plattenteller") - plat0) + " Schritte in 1 s)");
        int z0 = rots.apply("zeiger_0");
        fast(20);
        int zd = rots.apply("zeiger_0") - z0;
        check(zd >= 3 && zd <= 6, "VU-Zeiger schwingen (" + zd + " Ausschlaege in 2 s), ohne Material-Aenderung");
        press(A, "Stopp");
        int plat1 = rots.apply("plattenteller");
        int arm1 = rots.apply("tonarm");
        fast(5);
        check(!alt.armOut && rots.apply("tonarm") == arm1 && rots.apply("plattenteller") == plat1, "Stopp: Tonarm zurueck, Teller steht");
        check(alt.barLevel.getOrDefault("zeiger_0", 0f) == 0f, "Stopp: Zeiger in Ruhe");
        A.pos = new Vector3f(500, 50, 500);
        A.rayHit = new Vector3f(500, 49.5f, 507f);        // Spieler schaut auf den Boden 7 m vor sich
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        fast(2);
        click(A, "<");
        fast(2);
        click(A, "<");
        fast(2);
        click(A, "<");             // seit 1.02: Spieluhr steht alphabetisch vor der Schalttafel
        fast(2);
        click(A, "Speichern");
        Station radio = null;
        for (Station x : stations().values()) if (x.model.equals("Radio alt")) radio = x;
        check(radio != null, "Radio alt aufgestellt");
        check(radio != null && Math.abs(radio.z - 507f) < 0.01f && Math.abs(radio.y - 49.5f) < 0.01f, "neue Anlage steht am Fadenkreuz-Treffer (z=" + (radio == null ? 0 : radio.z) + ")");
        check(radio != null && Math.abs(radio.scale - 1.5f) < 0.01f, "Grundgroesse Radio 150 %");
        A.rayHit = null;
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
        tick();
        tick();
        ModelRuntime.Parts rp = radio.parts.get(A.getDbID());
        int mv0 = 0;
        for (int i : rp.groupIdx.get("antenne_3")) mv0 += rp.models.get(i).moves;
        Vector3f tipBefore = rp.models.get(rp.groupIdx.get("antenne_3").get(0)).pos;
        A.pos = new Vector3f(500, 50, 503.5f);
        A.view = new Vector3f(0, -0.4f, 0.92f);       // Blick auf das Radio (steht 3,5 m vor dem Spieler)
        pl.onKey(new PlayerKeyEvent(A, Key.F, true));
        fast(4);
        int mv1 = 0;
        for (int i : rp.groupIdx.get("antenne_3")) mv1 += rp.models.get(i).moves;
        Vector3f after = rp.models.get(rp.groupIdx.get("antenne_3").get(0)).pos;
        check(radio.antennaOut && mv1 > mv0 && after.y > tipBefore.y + 0.2f, "F: Antenne faehrt aus (Spitze " + tipBefore + " -> " + after + ")");
        check("PLAYER".equals(smode(A)), "und das Player-Fenster geht auf");
        click(A, "X");
        radio.antennaUntil = 0;
        tick();
        check(!radio.antennaOut, "ohne Musik faehrt die Antenne nach der Wartezeit wieder ein");
        MaterialAsset skala = radio.ownMats.get("skala_breit");
        pl.onKey(new PlayerKeyEvent(A, Key.F, true));
        fast(4);
        press(A, "Abspielen");
        tick();
        fast(3);
        check(radio.playing && radio.antennaOut, "Radio spielt, Antenne draussen");
        check(skala != null && Math.abs(skala.r - 0.9f) < 0.01f, "Glasskala leuchtet gleichmaessig (" + (skala == null ? "-" : skala.r) + ")");
        int ref1 = Sim.refresh;
        fast(10);
        check(Math.abs(skala.r - 0.9f) < 0.01f, "Glasskala bleibt ohne Animation hell");
        press(A, "Stopp");
        fast(2);
        Vector3f tipNow = rp.models.get(rp.groupIdx.get("antenne_3").get(0)).pos;
        check(!radio.antennaOut && Math.abs(tipNow.y - tipBefore.y) < 0.01f, "Stopp: Antenne faehrt SOFORT wieder ein (" + tipNow + ")");
        check(Math.abs(skala.r - 0.45f) < 0.01f, "Glasskala nach Stopp gedimmt (" + skala.r + ")");

        System.out.println("\n13) Wanddisplay: an die Wand haengen, Titel und Interpret");
        A.pos = new Vector3f(700, 50, 700);
        A.view = new Vector3f(1, 0, 0);
        A.rayHit = new Vector3f(704f, 51.5f, 700.3f);      // Wand 4 m rechts vom Spieler, Normale zeigt zum Spieler (-X)
        A.rayNormal = new Vector3f(-1, 0, 0);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        fast(2);
        for (int i = 0; i < 3; i++) { click(A, "<"); fast(2); }   // Stereoanlage -> Schalttafel -> Radio alt -> ... rueckwaerts bis Wanddisplay
        Station draft = null;
        Map<Integer, Object> sess = get(pl, "sessions");
        draft = get(sess.get(A.getDbID()), "draft");
        int guard = 0;
        while (draft != null && !draft.model.equals("Wanddisplay") && guard++ < 10) { click(A, ">"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
        check(draft != null && draft.model.equals("Wanddisplay"), "Wanddisplay gewaehlt");
        click(A, "Ans Fadenkreuz");
        fast(2);
        click(A, "Speichern");
        Station wd = null;
        for (Station x : stations().values()) if (x.model.equals("Wanddisplay")) wd = x;
        check(wd != null && Math.abs(wd.x - 703.99f) < 0.02f && Math.abs(wd.y - 51.5f) < 0.01f && Math.abs(Math.abs(wd.yaw) - 90f) < 0.5f,
                "haengt an der Wand, Vorderseite in Richtung Normale (x=" + (wd == null ? 0 : wd.x) + ", y=" + (wd == null ? 0 : wd.y) + ", yaw=" + (wd == null ? 0 : wd.yaw) + ")");
        A.rayHit = null;
        A.rayNormal = null;
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
        tick();
        tick();
        MaterialAsset scr = wd.ownMats.get("bildschirm_modern");
        TextureAsset idleTex = scr.tex;
        A.pos = new Vector3f(702.5f, 50, 700f);
        A.view = new Vector3f(0.93f, 0.37f, 0);
        ui(A, "Abspielen");
        tick();
        fast(3);
        check(scr.tex != null && scr.tex != idleTex && Math.abs(scr.r - 1f) < 0.01f, "Display zeigt ein eigenes Titelbild (hell)");
        Map<String, Object> dc = get(pl, "dispCache");
        check(dc.size() == 1, "Titelbild wird zwischengespeichert (" + dc.size() + ")");
        ModelRuntime.Parts wp = wd.parts.get(A.getDbID());
        Library.Track tr = lib.all.get(0);
        for (Library.Track x : lib.tracks.values()) if (x.key.equals(wd.trackKey)) tr = x;
        float sollSpeed = 0.60f * wd.scale / (tr.durationMs / 1000f);       // ganze Leiste in Titellaenge
        check(wp.groupIdx.get("fortschritt") == null, "kein Fortschrittspunkt mehr (lief im Spiel nicht genau mit)");
        check(!tr.artist.isEmpty(), "Interpret aus dem Dateinamen: " + MusicPlugin.full(tr));
        press(A, "Weiter");
        fast(3);
        check(dc.size() == 2 && scr.tex != idleTex, "naechster Titel: neues Titelbild");
        press(A, "Stopp");
        fast(3);
        check(scr.tex == idleTex && Math.abs(scr.r - 0.45f) < 0.01f, "Stopp: Display aus (Grundbild, gedimmt)");

        System.out.println("\n14) Schalttafel: LCD mit Laufschrift, beleuchtete Knoepfe");
        A.pos = new Vector3f(800, 50, 800);
        A.view = new Vector3f(0, 0, 1);
        A.rayHit = new Vector3f(800f, 51.6f, 804f);
        A.rayNormal = new Vector3f(0, 0, -1);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        fast(2);
        draft = get(sess.get(A.getDbID()), "draft");
        guard = 0;
        while (draft != null && !draft.model.equals("Schalttafel") && guard++ < 10) { click(A, "<"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
        click(A, "Ans Fadenkreuz");
        fast(2);
        click(A, "Speichern");
        Station sp = null;
        for (Station x : stations().values()) if (x.model.equals("Schalttafel")) sp = x;
        check(sp != null && Math.abs(Math.abs(sp.yaw) - 180f) < 0.5f && Math.abs(sp.z - 803.99f) < 0.02f, "Schalttafel haengt an der Wand (yaw=" + (sp == null ? 0 : sp.yaw) + ")");
        A.rayHit = null;
        A.rayNormal = null;
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
        tick();
        tick();
        // langer Titel erzwingen: Titel mit Interpret, der nicht in 20 Zeichen passt
        String longKey = null;
        for (Library.Track x : lib.tracks.values()) if (x.title.length() > 20 || x.artist.length() > 20) longKey = x.key;
        if (longKey == null) { Library.Track x = lib.tracks.values().iterator().next(); x.title = "Ein sehr langer Musiktitel zum Testen"; longKey = x.key; }
        sp.trackKey = longKey;
        A.pos = new Vector3f(800, 50, 802.5f);
        A.view = new Vector3f(0, 0.5f, 0.86f);
        ui(A, "Abspielen");
        tick();
        MaterialAsset lcd = sp.ownMats.get("lcd");
        MaterialAsset knopf = sp.ownMats.get("knopf_rot");
        fast(3);
        int tc0 = lcd.texChanges;
        fast(30);
        check(lcd.texChanges - tc0 >= 5, "LCD-Laufschrift laeuft (" + (lcd.texChanges - tc0) + " Schritte in 3 s)");
        check(Math.abs(knopf.r - 1f) < 0.01f, "Knoepfe leuchten (" + knopf.r + ")");
        ModelRuntime.Parts spp = sp.parts.get(A.getDbID());
        int sz = 0;
        for (int i : spp.groupIdx.get("zeiger_1")) sz += spp.models.get(i).rots;
        check(sz >= 3, "Schalttafel: VU-Zeiger schwingen (" + sz + " Ausschlaege)");
        press(A, "Pause");
        fast(3);
        check(Math.abs(knopf.r - 0.3f) < 0.01f && Math.abs(lcd.r - 0.45f) < 0.01f, "Pause: Knoepfe und LCD gedimmt");

        System.out.println("\n15) Jukebox: Plattenwechsel, Ton erst danach");
        A.pos = new Vector3f(900, 50, 950);
        A.view = new Vector3f(0, -0.3f, 0.95f);
        A.rayHit = new Vector3f(900f, 50f, 955f);
        A.rayNormal = new Vector3f(0, 1, 0);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        fast(2);
        draft = get(sess.get(A.getDbID()), "draft");
        guard = 0;
        while (draft != null && !draft.model.equals("Jukebox") && guard++ < 10) { click(A, "<"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
        click(A, "Speichern");
        Station jb = null;
        for (Station x : stations().values()) if (x.model.equals("Jukebox")) jb = x;
        check(jb != null && Math.abs(jb.y - 50f) < 0.01f, "Jukebox steht auf dem Boden");
        A.rayHit = null;
        A.rayNormal = null;
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
        tick();
        tick();
        A.pos = new Vector3f(900, 50, 953.2f);
        A.view = new Vector3f(0, 0.2f, 0.98f);
        int soundsBefore = A.sounds.size();
        ModelRuntime.Parts jp = jb.parts.get(A.getDbID());
        java.util.function.Function<String, Integer> jr = g -> { int r2 = 0; for (int i : jp.groupIdx.get(g)) r2 += jp.models.get(i).rots; return r2; };
        int slot0 = jb.chSlot;
        final Station jbf = jb;
        java.util.function.Supplier<java.util.List<Integer>> hidden = () -> {
            java.util.List<Integer> h = new java.util.ArrayList<>();
            for (int i = 0; i < 16; i++) { float[] o = jbf.chOffset.get("jb_r" + i); if (o != null && o[1] < -0.1f) h.add(i); }
            return h; };
        check(slot0 >= 0 && hidden.get().equals(java.util.List.of(slot0)), "Regal: genau ein Fach leer (Platte liegt auf dem Teller), Fach " + slot0);
        ui(A, "Abspielen");
        tick();
        check(jb.playing && jb.sounds.isEmpty(), "Abspielen: erst Plattenwechsel, noch kein Ton");
        check(findAny(A, "Changing record") && findAny(A, "CHANGING RECORD"), "Player-Fenster zeigt \"Changing record …\" (auch als Ueberschrift)");
        fast(35);
        check(jb.chSlot != slot0 && hidden.get().equals(java.util.List.of(jb.chSlot)), "alte Platte steht wieder im Fach " + slot0 + ", neue kommt aus Fach " + jb.chSlot + " (leer: " + hidden.get() + ")");
        float[] ro = jb.chOffset.get("jb_platte");
        check(ro != null && Math.abs(Math.abs(jb.chFlip.getOrDefault("jb_platte", 0f)) - 90f) < 0.1f, "Platte hochkant im Regal (Kippwinkel " + jb.chFlip.get("jb_platte") + ")");
        check(jb.sounds.isEmpty(), "nach 3,5 s noch kein Ton");
        fast(45);
        tick();
        float[] ro2 = jb.chOffset.get("jb_platte");
        check(ro2 != null && Math.abs(ro2[0]) + Math.abs(ro2[1]) + Math.abs(ro2[2]) < 1e-4f && jb.chFlip.getOrDefault("jb_platte", 0f) == 0f, "Platte liegt wieder flach auf dem Teller");
        check(jb.sounds.containsKey(A.getDbID()) && jb.seqStart < 0, "nach dem Wechsel (7,5 s) laeuft der Ton");
        check(jb.armOut && jb.seqAngle.isEmpty(), "Tonarm liegt auf der Platte");
        fast(6);
        GameObject plo = jp.models.get(jp.groupIdx.get("jb_platte").get(0));
        check(Math.abs(plo.lastRotSpeed - 200f * MusicPlugin.rotSpeedFactor) < 1f, "Platte dreht mit Plattentempo (Spielwert " + plo.lastRotSpeed + " = 200 Grad/s x Faktor " + MusicPlugin.rotSpeedFactor + ")");
        check(!findAny(A, "Changing record") && !findAny(A, "CHANGING RECORD") && findAny(A, "JETZT LÄUFT"), "nach dem Wechsel verschwindet der Hinweis");
        press(A, "Weiter");
        check(jb.sounds.isEmpty() && jb.seqStart > 0, "Weiter: Ton aus, Plattenwechsel beginnt");
        fast(15);
        press(A, "Pause");
        check(jb.seqStart < 0 && jb.holdUntil == 0 && jb.seqOffset.isEmpty() && !jb.armOut && jb.chFlip.isEmpty()
                && hidden.get().equals(java.util.List.of(jb.chSlot)) && !jb.chOffset.containsKey("jb_platte"),
                "Pause mitten im Wechsel: Ablauf abgebrochen, Platte auf dem Teller, ein Fach leer (" + hidden.get() + ")");
        ModelRuntime.Parts jpr = jb.parts.get(A.getDbID());
        check(!jpr.lights.isEmpty() && jpr.lights.get(0).intensity == 0f, "Innenlicht aus, solange die Jukebox nicht spielt");
        press(A, "Abspielen");
        tick();
        fast(80);
        tick();
        check(jb.sounds.containsKey(A.getDbID()), "Jukebox spielt wieder");
        int refJ = Sim.refresh;
        fast(100);
        int refs = Sim.refresh - refJ;
        check(refs <= 10, "Lichtanimation sparsam (ganzer Bogen eine Farbe, 10 s halten, 3 s ueberblenden): " + refs + " Material-Aenderungen in 10 s (urspruenglich ca. 200)");
        check(jpr.lights.get(0).intensity > 0f, "Innenlicht leuchtet dezent (" + jpr.lights.get(0).intensity + ")");
        check(jpr.lights.get(0).type == net.risingworld.api.worldelements.Light.Type.Spot && jpr.lights.get(0).shadows,
                "Innenlicht ist ein Spot nach unten mit Schatten (scheint nicht durch die Rueckwand)");
        MaterialAsset bogen = jb.ownMats.get("jb_licht");
        check(bogen != null && Math.abs(bogen.intensity() - 1.6f) < 0.01f && bogen.r <= 1f && bogen.g <= 1f && bogen.b <= 1f,
                "Farbbogen: kraeftig ueber colorIntensity (" + (bogen == null ? "-" : bogen.intensity()) + "), Farbwerte bleiben 0..1");
        check(jb.ownMats.get("jb_hinten") == null, "Rueckwand des Regals ist Metall (keine Leuchtwand mehr)");
        // Liedende: das naechste Lied darf erst nach dem Plattenwechsel anlaufen
        jb.mode = Station.MODE_ALL_LOOP;
        String oldKey = jb.trackKey;
        java.util.Set<net.risingworld.api.sounds.Sound> sndBefore = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        sndBefore.addAll(A.sounds);
        jb.elapsedMs = lib.tracks.get(oldKey).durationMs + 500;
        jb.runningSince = -1;
        tick();
        check(!jb.trackKey.equals(oldKey) && jb.seqStart > 0, "Liedende: naechster Titel gewaehlt, Plattenwechsel laeuft");
        int started = 0;
        for (net.risingworld.api.sounds.Sound so : A.sounds) if (!sndBefore.contains(so)) started++;
        check(jb.sounds.isEmpty() && started == 0, "Liedende: neues Lied startet NICHT sofort (kein kurzes Anspielen, neu: " + started + ")");
        tick();
        fast(10);
        check(jb.sounds.isEmpty(), "waehrend des Wechsels weiter still");
        fast(70);
        tick();
        check(jb.sounds.containsKey(A.getDbID()) && jb.position(System.currentTimeMillis()) < 1500, "nach dem Wechsel startet das neue Lied von vorn");

        System.out.println("\n17) Anlage bearbeiten / Plugin-Einstellungen aus \"Verwaltung der Anlage\"");
        manage(A);
        check(find(A, "✎") != null && find(A, "Übersicht der Anlagen") != null && find(A, "⚙  Plugin") != null,
                "Admin sieht Anlage bearbeiten, Übersicht der Anlagen, Plugin-Einstellungen");
        click(A, "✎");
        fast(2);
        Object sessA = ((Map<Integer, Object>) get(pl, "sessions")).get(A.getDbID());
        Station dr = sessA == null ? null : get(sessA, "draft");
        check(dr != null && dr.model.equals("Jukebox") && jb.editingBy == A.getDbID(), "Editor fuer genau diese Jukebox offen");
        click(A, "Abbrechen");
        fast(2);
        check(jb.editingBy < 0, "Abbrechen: Jukebox wieder frei");
        check("MANAGE".equals(smode(A)) && find(A, "✎") != null, "Abbrechen fuehrt zurueck zur Seite \"Verwaltung der Anlage\"");
        click(A, "⚙  Plugin");
        fast(2);
        sessA = ((Map<Integer, Object>) get(pl, "sessions")).get(A.getDbID());
        check(sessA != null && String.valueOf((Object) get(sessA, "mode")).equals("SETTINGS"), "Einstellungen-Fenster offen");
        click(A, "Zurück");
        fast(2);
        check("MANAGE".equals(smode(A)), "Zurueck aus den Einstellungen: wieder auf der Verwaltungsseite");
        click(A, "X");
        fast(2);
        check(sess(A) == null, "X schliesst das Fenster");

        System.out.println("\n19) Playlists (Unterordner), Modi, TV, Trichterlautsprecher");
        File party = new File(dir, "music/Party");
        party.mkdirs();
        File m1 = new File(dir, "music/Cinematic Music (nastelbom).mp3"), m2 = new File(dir, "music/Epic Cinematic Trailer (paulyudin).mp3");
        Files.copy(m2.toPath(), new File(party, "01 - Epic Cinematic Trailer (paulyudin).mp3").toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(m1.toPath(), new File(party, "02 - Cinematic Music (nastelbom).mp3").toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(m2.toPath(), new File(party, "01 - Epic Cinematic Trailer (paulyudin) [Trichter].mp3").toPath(), StandardCopyOption.REPLACE_EXISTING);
        new File(dir, "music/Ruhig").mkdirs();
        Files.copy(m1.toPath(), new File(dir, "music/Ruhig/Cinematic Music (nastelbom).mp3").toPath(), StandardCopyOption.REPLACE_EXISTING);
        set(pl, "lastRescan", 0L);
        int allBefore = lib.all.size();
        A.pos = new Vector3f(1100, 50, 1100);
        A.view = new Vector3f(0, 0, 1);
        A.rayHit = new Vector3f(1100f, 51.5f, 1104f);
        A.rayNormal = new Vector3f(0, 0, -1);
        B.pos = new Vector3f(2000, 50, 2000);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        fast(2);
        draft = get(sess.get(A.getDbID()), "draft");
        guard = 0;
        while (draft != null && !draft.model.equals("TV") && guard++ < 12) { click(A, ">"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
        check(draft != null && Math.abs(draft.scale - 1.5f) < 0.01f, "TV: Grundgroesse 150 % (" + (draft == null ? 0 : draft.scale) + ")");
        click(A, "Ans Fadenkreuz");
        fast(2);
        click(A, "Speichern");
        Station tv = null;
        for (Station x : stations().values()) if (x.model.equals("TV")) tv = x;
        check(tv != null && Math.abs(Math.abs(tv.yaw) - 180f) < 0.5f, "TV haengt an der Wand");
        A.rayHit = null;
        A.rayNormal = null;
        click(A, "X");
        tick();
        tick();
        A.pos = new Vector3f(1100, 50, 1102.5f);
        A.view = new Vector3f(0, 0.3f, 0.95f);
        ui(A, "Musik neu einlesen");
        check(lib.playlists.keySet().equals(new java.util.LinkedHashSet<>(java.util.List.of("Party", "Ruhig"))), "Unterordner werden Playlists: " + lib.playlists.keySet());
        List<Library.Track> pp = lib.playlists.get("Party");
        check(pp.size() == 2 && pp.get(0).title.equals("Epic Cinematic Trailer") && pp.get(0).artist.equals("paulyudin"),
                "Reihenfolge nach Dateiname, Nummer \"01 - \" ausgeblendet: " + MusicPlugin.full(pp.get(0)));
        check(lib.all.size() == allBefore, "\"Alle Titel\": dasselbe Lied aus mehreren Ordnern nur einmal (" + lib.all.size() + ")");
        check(lib.hornVariants.size() == 1 && !lib.tracks.containsKey("Party/01 - Epic Cinematic Trailer (paulyudin) [Trichter].mp3"),
                "[Trichter]-Kopie ist kein eigener Titel, sondern Variante (" + lib.hornVariants.keySet() + ")");
        check(find(A, "Party") != null && find(A, "Ruhig") != null && find(A, "Alle Titel") != null, "Player-Fenster zeigt die Playlists");
        press(A, "Party");
        check(tv.playlist.equals("Party") && tv.trackKey.startsWith("Party/"), "Playlist gewaehlt, erster Titel bereit (" + tv.trackKey + ")");
        check(findAny(A, "<b>Party"), "Titelliste zeigt die Playlist");
        press(A, "Abspielen");
        tick();
        fast(3);
        MaterialAsset tvs = tv.ownMats.get("bildschirm_tv");
        check(tvs != null && tvs.tex != null && Math.abs(tvs.r - 1f) < 0.01f, "TV zeigt ein Bild (Jetzt laeuft, naechste Titel)");
        int tvTex = tvs.texChanges;
        fast(20);
        check(tvs.texChanges == tvTex, "TV-Bild aendert sich waehrend des Titels nicht (spart Netzverkehr)");
        ModelRuntime.Parts tp = tv.parts.get(A.getDbID());
        check(tp != null && !tp.groupIdx.containsKey("fortschritt"), "TV ohne Fortschrittspunkt");
        Object tvView = get(sess(A), "view");
        Library.Track cur = lib.tracks.get(tv.trackKey);
        check(get(tvView, "bar") != null && findAny(A, Mp3Info.format(cur.durationMs)), "Player-Fenster mit Fortschrittsbalken und Gesamtlaenge");
        // --- Neue Plugin-API (Spiel 0.9.4.5): Start-/Endmeldung des Clients, Springen per Klick ---
        {
            net.risingworld.api.sounds.Sound sa = A.sounds.get(A.sounds.size() - 1);
            long realMs = cur.durationMs + 3200;                             // Client misst die exakte Laenge (VBR)
            long clock = tv.position(System.currentTimeMillis());
            pl.onSoundStart(new net.risingworld.api.events.player.PlayerSoundStartEvent(A, sa, realMs / 1000f, 0f));
            check(cur.confirmed && cur.durationMs == realMs, "Startmeldung: exakte Laenge vom Client uebernommen (" + cur.durationMs + " ms)");
            check(clock < 700 || Math.abs(sa.pos * 1000 - tv.position(System.currentTimeMillis())) < 300,
                    "Startmeldung: Ton an die Uhr der Anlage angeglichen (" + sa.pos + " s)");
            // Nachzuegler hat lange geladen: Start bei 0 gemeldet, Anlage ist bei ~20 s -> nachstellen
            tv.elapsedMs = 20000;
            tv.runningSince = tv.runningSince >= 0 ? System.currentTimeMillis() : -1;
            sa.pos = 0f;
            pl.onSoundStart(new net.risingworld.api.events.player.PlayerSoundStartEvent(A, sa, realMs / 1000f, 0f));
            check(Math.abs(sa.pos - 20f) < 0.5f, "Nachzuegler: Ton springt an die laufende Stelle (" + sa.pos + " s)");
            // kleine Abweichung (< 0,7 s) wird nicht nachgestellt
            sa.pos = 19.6f;
            pl.onSoundStart(new net.risingworld.api.events.player.PlayerSoundStartEvent(A, sa, realMs / 1000f, 19.6f));
            check(Math.abs(sa.pos - 19.6f) < 0.01f, "kleine Abweichung bleibt (kein unnoetiger Sprung)");
            // Klick auf den Fortschrittsbalken bei 50 %
            Map<Integer, Object> evs = get(sess(A), "evActions");
            check(evs.size() == 1, "Fortschrittsbalken ist anklickbar");
            int hid = evs.keySet().iterator().next();
            UIElement hit = null;
            java.util.ArrayDeque<UIElement> q = new java.util.ArrayDeque<>(A.ui);
            while (!q.isEmpty()) { UIElement e = q.poll(); if (e.getID() == hid) hit = e; q.addAll(e.children); }
            pl.onUIClick(new PlayerUIElementClickEvent(A, hit, 50f));
            long half = realMs / 2;
            check(Math.abs(tv.position(System.currentTimeMillis()) - half) < 1500 && Math.abs(sa.pos * 1000 - half) < 1500,
                    "Klick bei 50 %: Anlage und Ton springen zur Mitte (" + tv.position(System.currentTimeMillis()) + " ms)");
            // Ende beim Client kurz vor der Uhr: Uebergang gleich ausloesen, kurze Pause, da Laenge exakt
            String trackBefore = tv.trackKey;
            tv.elapsedMs = realMs - 1500;
            tv.runningSince = tv.runningSince >= 0 ? System.currentTimeMillis() : -1;
            pl.onSoundEnd(new net.risingworld.api.events.player.PlayerSoundEndEvent(A, sa, net.risingworld.api.events.player.PlayerSoundEndEvent.Reason.Finished));
            tick();
            check(!tv.trackKey.equals(trackBefore) && tv.gapUntil - System.currentTimeMillis() <= MusicPlugin.GAP_EXACT_MS,
                    "Liedende vom Client: naechster Titel nach kurzer Pause (" + (tv.gapUntil - System.currentTimeMillis()) + " ms)");
            Thread.sleep(MusicPlugin.GAP_EXACT_MS + 100);
            tick();
            // defekte Datei: einmal ueberspringen
            net.risingworld.api.sounds.Sound sb = A.sounds.get(A.sounds.size() - 1);
            String bad = tv.trackKey;
            pl.onSoundEnd(new net.risingworld.api.events.player.PlayerSoundEndEvent(A, sb, net.risingworld.api.events.player.PlayerSoundEndEvent.Reason.Failed));
            check(!tv.trackKey.equals(bad) && bad.equals(tv.failedTrack), "nicht abspielbarer Titel wird uebersprungen");
            Thread.sleep(MusicPlugin.FADE_MS + 100);
            tick();
            fast(2);
        }
        // Modi
        press(A, "Song einmal");
        check(tv.mode == Station.MODE_SONG_ONCE, "Modus Song einmal gewaehlt");
        tv.elapsedMs = cur.durationMs + 500;
        tv.runningSince = -1;
        tick();
        check(!tv.playing && tv.trackKey.equals(cur.key), "Song einmal: nach dem Lied Stopp, gleicher Titel bleibt");
        press(A, "Zufall");
        press(A, "Abspielen");
        tick();
        check(tv.mode == Station.MODE_SHUFFLE && tv.playing, "Zufall aktiv");
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 8; i++) { press(A, "Weiter"); seen.add(tv.trackKey); }
        check(seen.size() == 2 && seen.stream().allMatch(x -> x.startsWith("Party/")), "Zufall spielt nur Titel der Playlist (" + seen + ")");
        String beforePrev = tv.trackKey;
        press(A, "Weiter");
        String afterNext = tv.trackKey;
        press(A, "Zurück");
        check(tv.trackKey.equals(beforePrev), "Zufall + Zurueck: vorheriger Titel (" + afterNext + " -> " + tv.trackKey + ")");
        press(A, "Playlist endlos");
        check(tv.mode == Station.MODE_ALL_LOOP, "Modus Playlist endlos");
        // Trichterlautsprecher mit blecherner Kopie
        A.pos = new Vector3f(1300, 50, 1300);
        A.view = new Vector3f(0, 0, 1);
        A.rayHit = new Vector3f(1300f, 53f, 1304f);
        A.rayNormal = new Vector3f(0, 0, -1);
        tick();
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        fast(2);
        draft = get(sess.get(A.getDbID()), "draft");
        guard = 0;
        while (draft != null && !draft.model.equals("Trichterlautsprecher") && guard++ < 12) { click(A, ">"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
        click(A, "Ans Fadenkreuz");
        fast(2);
        click(A, "Speichern");
        Station horn = null;
        for (Station x : stations().values()) if (x.model.equals("Trichterlautsprecher")) horn = x;
        check(horn != null && Math.abs(horn.y - 53f) < 0.01f, "Trichterlautsprecher an der Wand");
        A.rayHit = null;
        A.rayNormal = null;
        click(A, "X");
        tick();
        tick();
        A.pos = new Vector3f(1300, 50, 1302.5f);
        A.view = new Vector3f(0, 0.55f, 0.83f);
        ui(A, "Party");
        horn.trackKey = "Party/01 - Epic Cinematic Trailer (paulyudin).mp3";
        press(A, "Abspielen");
        tick();
        check(horn.playing && A.sounds.size() == 1 && A.sounds.get(0).a.getPath().contains("[Trichter]"), "Trichter spielt die blecherne Kopie ("
                + (A.sounds.isEmpty() ? "-" : new File(A.sounds.get(0).a.getPath()).getName()) + ")");
        MaterialAsset kl = horn.ownMats.get("kontroll_rot");
        fast(3);
        check(kl != null && kl.r > 0.8f, "rotes Kontrolllicht glimmt bei Musik (" + (kl == null ? "-" : kl.r) + ")");
        press(A, "Weiter");
        tick();
        check(A.sounds.size() == 1 && !A.sounds.get(0).a.getPath().contains("[Trichter]"), "Titel ohne Kopie: Original");
        press(A, "Stopp");
        click(A, "X");
        // Lautsprecher (Standbox)
        check(models.def("Lautsprecher") != null && models.def("Lautsprecher").data.anims.containsKey("membran_1"), "Lautsprecher (Standbox) mit pumpenden Membranen");
        java.lang.reflect.Method sf = MusicPlugin.class.getDeclaredMethod("scaleFor", String.class);
        sf.setAccessible(true);
        check(Math.abs((Float) sf.invoke(pl, "Lautsprecher") - 2.0f) < 0.01f, "Lautsprecher: Grundgroesse 200 %");

        System.out.println("\n17b) Spieluhr und Orgel (neu in 1.02)");
        A.pos = new Vector3f(1500, 50, 1500);
        A.view = new Vector3f(0, -0.35f, 0.94f);
        B.pos = new Vector3f(3000, 50, 3000);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        click(A, "<");                                   // Stereoanlage -> Spieluhr
        click(A, "Speichern");
        Station su = null;
        for (Station x : stations().values()) if (x.model.equals("Spieluhr")) su = x;
        check(su != null, "Spieluhr aufgestellt");
        check(su != null && Math.abs(su.scale - 3.0f) < 0.01f, "Grundgroesse Spieluhr 300 %");
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
        tick();
        tick();
        ModelRuntime.Parts sup = su.parts.get(A.getDbID());
        java.util.function.Function<String, Integer> srot = g -> { int r2 = 0; for (int i : sup.groupIdx.get(g)) r2 += sup.models.get(i).rots; return r2; };
        int bal0 = srot.apply("ballerina"), dk0 = srot.apply("deckel");
        fast(5);
        check(srot.apply("ballerina") == bal0, "Ballerina steht ohne Musik");
        A.view = new Vector3f(0, -0.5f, 0.86f);
        pl.onKey(new PlayerKeyEvent(A, Key.F, true));
        fast(4);
        press(A, "Abspielen");
        tick();
        fast(10);
        check(su.armOut && srot.apply("deckel") > dk0, "Deckel klappt beim Abspielen auf");
        check(srot.apply("ballerina") > bal0 + 2, "Ballerina dreht sich (" + (srot.apply("ballerina") - bal0) + " Schritte in 1 s)");
        float spd = sup.models.get(sup.groupIdx.get("ballerina").get(0)).lastRotSpeed;
        check(Math.abs(spd - 60f * MusicPlugin.rotSpeedFactor) < 0.001f, "Ballerina: gleichmaessige Geschwindigkeit (60 Grad/s = " + spd + " rad/s) mit Vorlauf");
        fast(25);
        check(Boolean.TRUE.equals(su.partOn.get("ballerina#lift")), "Ballerina faehrt nach dem Oeffnen hoch");
        check(srot.apply("walze") > 0 && srot.apply("schluessel") > 0, "Walze und Schluessel drehen mit");
        press(A, "Stopp");
        fast(3);
        click(A, "X");
        check(!su.armOut, "Stopp: Deckel geht zu");
        check(!Boolean.TRUE.equals(su.partOn.get("ballerina#lift")), "Stopp: Ballerina faehrt wieder runter");

        A.pos = new Vector3f(1600, 50, 1600);
        A.view = new Vector3f(0, -0.35f, 0.94f);
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        click(A, "Neue Anlage");
        for (int i = 0; i < 6; i++) click(A, "<");       // Stereoanlage -> Orgel (vor "Orgel Holz")
        click(A, "Speichern");
        Station og = null;
        for (Station x : stations().values()) if (x.model.equals("Orgel")) og = x;
        check(og != null, "Orgel aufgestellt");
        pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
        tick();
        tick();
        ModelRuntime.Parts op = og.parts.get(A.getDbID());
        java.util.function.Supplier<Integer> keyMoves = () -> { int mv = 0; for (int kk = 1; kk <= 11; kk++) for (int i : op.groupIdx.get("taste_" + kk)) mv += op.models.get(i).moves; return mv; };
        int km0 = keyMoves.get();
        fast(10);
        check(keyMoves.get() == km0 && op.lights.size() == 1 && op.lights.get(0).intensity == 0f, "ohne Musik: Tasten ruhen, Notenleuchte aus");
        A.view = new Vector3f(0, -0.2f, 0.98f);
        pl.onKey(new PlayerKeyEvent(A, Key.F, true));
        fast(4);
        press(A, "Abspielen");
        tick();
        fast(30);
        check(op.lights.get(0).intensity > 0f, "bei Musik: Notenleuchte an (" + op.lights.get(0).intensity + ")");
        int km1 = keyMoves.get() - km0;
        check(km1 >= 8 && km1 <= 60, "bei Musik: Tasten bewegen sich versetzt (" + km1 + " Bewegungen in 3 s)");
        press(A, "Stopp");
        fast(5);
        click(A, "X");
        check(op.lights.get(0).intensity == 0f, "Stopp: Notenleuchte aus");

        System.out.println("\n18) Loeschen: Objekte verschwinden bei ALLEN Spielern (Multiplayer: Sitzungs-ID != DB-ID)");
        B.pos = new Vector3f(900, 50, 952f);
        A.pos = new Vector3f(900, 50, 953.2f);
        tick();
        tick();
        int jbObjB = 0, jbObjA = 0;
        ModelRuntime.Parts pbB = jb.parts.get(B.getDbID()), pbA = jb.parts.get(A.getDbID());
        check(pbB != null && pbA != null, "A und B sehen die Jukebox");
        java.lang.reflect.Method del = MusicPlugin.class.getDeclaredMethod("deleteStation", Station.class);
        del.setAccessible(true);
        del.invoke(pl, jb);
        for (GameObject go : pbB.all()) if (B.objects.contains(go)) jbObjB++;
        for (GameObject go : pbA.all()) if (A.objects.contains(go)) jbObjA++;
        check(jbObjA == 0 && jbObjB == 0, "nach dem Loeschen keine Jukebox-Teile mehr bei A (" + jbObjA + ") und B (" + jbObjB + ")");
        tick();
        check(!stations().containsKey(jb.id), "Anlage ist weg und wird nicht neu aufgebaut");

        System.out.println("\n16) Laengen-Zwischenspeicher raeumt alte Eintraege auf");
        java.io.File lf = new java.io.File("/tmp/musiksim/music/laengen.properties");
        java.util.Properties lp = new java.util.Properties();
        try (java.io.FileInputStream in = new java.io.FileInputStream(lf)) { lp.load(in); }
        lp.setProperty("alt-umbenannt.mp3|123|456", "99999");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(lf)) { lp.store(out, null); }
        lib.durations.setProperty("alt-umbenannt.mp3|123|456", "99999");
        lib.scan();
        java.util.Properties lp2 = new java.util.Properties();
        try (java.io.FileInputStream in = new java.io.FileInputStream(lf)) { lp2.load(in); }
        long okMarks = lp2.keySet().stream().filter(kk -> kk.toString().startsWith("ok|")).count();
        check(!lp2.containsKey("alt-umbenannt.mp3|123|456") && lp2.size() - okMarks == lib.tracks.size() + lib.hornVariants.size() && okMarks > 0,
                "nach dem Einlesen nur noch vorhandene Lieder (" + lp2.size() + " Eintraege, " + lib.tracks.size() + " Lieder)");

        System.out.println("\n11) Neustart (Speichern/Laden)");
        int n = stations().size();
        pl.onDisable();
        check(A.objects.isEmpty() && B.objects.isEmpty() && A.sounds.isEmpty(), "beim Stoppen alles entfernt");
        check(A.gameMusic && B.gameMusic, "Spielmusik wieder an");
        Sim.timers.clear();
        pl = new MusicPlugin();
        pl.onEnable();
        check(stations().size() == n, "alle " + n + " Anlagen wieder geladen");
        Station st2 = stations().get(st.id);
        check(st2.playing && st2.shared && Math.abs(st2.volume - 0.9f) < 0.01f, "Zustand der ersten Anlage erhalten (spielt, freigegeben, 90 %)");
        A.pos = new Vector3f(100, 50, 100);    // zurueck zur ersten Anlage
        tick();
        check(A.sounds.size() == 1, "Musik laeuft nach Neustart weiter");
        pl.onDisable();
        System.out.println("\nAssets erzeugt: " + Sim.assets + ", freigegeben: " + Sim.disposed);
        System.out.println(fails == 0 ? "\nALLE SIMULATOR-TESTS OK" : "\n" + fails + " FEHLER");
        System.exit(fails == 0 ? 0 : 1);
    }

    static boolean findAny(Player p, String text) {
        for (UIElement e : p.ui) if (findAny(e, text)) return true;
        return false;
    }

    static boolean findAny(UIElement e, String text) {
        if (e instanceof UILabel && ((UILabel) e).text != null && ((UILabel) e).text.startsWith(text)) return true;
        for (UIElement c : e.children) if (findAny(c, text)) return true;
        return false;
    }

    static GameObject findColl(Player p) {
        for (GameObject g : p.objects) if (g.collider != null) return g;
        return null;
    }

    static int countOwner(String uid) throws Exception {
        int n = 0;
        for (Station s : stations().values()) if (s.ownerUid.equals(uid)) n++;
        return n;
    }
}
