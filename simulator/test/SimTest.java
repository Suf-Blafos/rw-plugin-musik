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
        click(p, "Anlage einstellen");
        fast(2);
    }

    /** Neue Titel bestaetigen (Fenster nach "Musik neu einlesen"). */
    static void approve(Player p) throws Exception {
        if (!"MP3_OK".equals(smode(p))) { System.out.println("    (kein Freigabe-Fenster, Seite " + smode(p) + ")"); return; }
        click(p, "Bestätigen");
    }

    static void dumpPages(Player A, Player B, Station st, File dir, String mp3) throws Exception {
            java.util.function.BiConsumer<Player, String> dump = (pp, n2) -> { try (java.io.PrintWriter w = new java.io.PrintWriter("/tmp/ui_" + n2 + ".json", "UTF-8")) { w.print("["); for (UIElement e : pp.ui) dumpUi(w, e, 0, 0); w.print("null]"); } catch (Exception ex) { throw new RuntimeException(ex); } };
            for (int k = 0; k < 9; k++) { Player gp = new Player(50 + k, "UID_G" + k, "Spieler " + (k + 1), false); gp.pos = new Vector3f(5000, 50, 5000); Server.players.add(gp); }
            Radio rr = get(pl, "radios"); for (int k = 0; k < 6; k++) rr.add("Beispielradio " + (k + 1), "http://r" + k + ".example/live", "MP3 128 kbit/s", "Stefan", "UID_A");
            Station ball = null; for (Station x : stations().values()) { if (x.model.equals("Leuchtkugel")) ball = x; }
            Method mo = MusicPlugin.class.getDeclaredMethod("onStationInteract", Player.class, Station.class); mo.setAccessible(true);
            Station[] ss = { st, st, ball };
            String[] nm = { "player", "-", "ball" };
            for (int k = 0; k < 3; k += k == 0 ? 2 : 1) { if (ss[k] == null) { System.out.println("DUMP: fehlt " + nm[k]); continue; } mo.invoke(pl, A, ss[k]); if (k == 0) dump.accept(A, "mp3"); else { click(A, "Lichtshow"); dump.accept(A, nm[k]); } }
            ball.model = "Strahler"; ball.linkedTo = st.id; Station b2 = ball.copy(); b2.id = 900; b2.linkedTo = st.id; stations().put(900, b2);
            mo.invoke(pl, A, ball); click(A, "Lichtshow"); dump.accept(A, "spot"); stations().remove(900); mo.invoke(pl, A, st);
            click(A, "Internetradio"); dump.accept(A, "radio"); click(A, "Anlage einstellen"); dump.accept(A, "anlage"); click(A, "Admin"); dump.accept(A, "admin");
            click(A, "Alle Anlagen"); dump.accept(A, "alle"); click(A, "Meine Einstellungen"); dump.accept(A, "me"); click(A, "Neue Anlage"); dump.accept(A, "editor"); click(A, "Abbrechen");
            boolean sh = st.shared; st.shared = true; mo.invoke(pl, B, st); dump.accept(B, "besucher"); click(B, "Meine Einstellungen"); dump.accept(B, "besucherme"); st.shared = sh;
            Files.copy(new File(mp3).toPath(), new File(dir, "music/Ganz neues Lied.mp3").toPath(), StandardCopyOption.REPLACE_EXISTING); java.nio.file.Files.write(new File(dir, "music/Ganz neues Lied.mp3").toPath(), new byte[7], java.nio.file.StandardOpenOption.APPEND);
            set(pl, "lastRescan", 0L); click(A, "Musik (MP3)"); click(A, "Musik neu einlesen"); dump.accept(A, "neu");
            click(A, "Später"); ((java.util.Properties) get(pl, "consent")).clear(); click(A, "Admin"); click(A, "Musik freigeben"); dump.accept(A, "erst");
    }

    static void dumpUi(java.io.PrintWriter w, UIElement e, float px, float py) {
        boolean sv = e instanceof net.risingworld.api.ui.UIScrollView;
        w.print("{\"x\":" + (px + e.x) + ",\"y\":" + (py + e.y) + ",\"w\":" + e.w + ",\"h\":" + e.h + ",\"bg\":" + Arrays.toString(e.bg) + ",\"bc\":" + Arrays.toString(e.bc) + ",\"b\":" + e.border + ",\"vis\":" + e.vis);
        if (e instanceof UILabel) { UILabel l = (UILabel) e; w.print(",\"t\":\"" + l.text.replace("\\", "").replace("\"", "'") + "\",\"fs\":" + l.fs + ",\"fc\":" + Arrays.toString(l.fc) + ",\"al\":\"" + l.al + "\",\"wrap\":" + l.wrap); }
        w.print(",\"scroll\":" + sv + ",\"c\":[");
        int i = 0;
        for (UIElement c : e.children) { dumpUi(w, c, 0, sv ? (i++) * c.h : 0); }
        w.print("null]},");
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

        System.out.println("\n0) Admin gibt die MP3-Musik einmalig frei (Spieler-Bestaetigung ab Werk aus)");
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        check(find(A, "Ich bestätige, dass ich die nötigen") != null && find(A, "Neue Anlage") == null, "erstes /music (Admin): erst die Musik-Freigabe mit Haekchen");
        check(find(A, "Bestätigen") == null, "Freigabe-Knopf gesperrt, solange das Haekchen fehlt");
        click(A, "Ich bestätige, dass ich die nötigen");
        check(find(A, "Bestätigen") != null, "Haekchen gesetzt: Knopf frei");
        click(A, "Bestätigen");
        fast(2);
        check(find(A, "Neue Anlage") != null, "nach der Freigabe oeffnet sich die Verwaltung");
        java.io.File zf = new java.io.File("/tmp/musiksim/zustimmungen.properties");
        String zfs = zf.exists() ? new String(java.nio.file.Files.readAllBytes(zf.toPath()), "UTF-8") : "";
        check(zfs.contains("admin.mp3") && zfs.contains(A.getUID()) && zfs.contains("Stefan"), "Freigabe gespeichert mit Name und Steam-ID (zustimmungen.properties)");
        click(A, "X");

        System.out.println("\n1) Aufstellen mit /music (Admin)");
        pl.onCommand(new PlayerCommandEvent(A, "/music"));
        check(find(A, "Neue Anlage") != null, "Verwaltung offen (keine zweite Bestaetigung)");
        click(A, "Neue Anlage");
        Library lib = get(pl, "lib");
        ModelRuntime models = get(pl, "models");
        for (int i = 0; i < 17; i++) click(A, ">");                        // alle Geraete einmal durchschalten (Deckenvariante versteckt)
        check(models.defs.size() == 19, "alle 19 Modelle laden, 17 waehlbar (" + models.defs.keySet() + ")");
        { ModelData lkd = models.def("Leuchtkugel") == null ? null : models.def("Leuchtkugel").data;
          check(lkd != null && lkd.disco && lkd.ceiling && lkd.lamps.size() == 3, "Leuchtkugel: Discotechnik (3 Lichter, Decke)");
          check(lkd != null && lkd.matAnims.get("lk_licht0") != null && lkd.matAnims.get("lk_licht0").colors.length == 1, "Leuchtpunkte mit fester warmer Farbe");
          check(models.def("Leuchtkugel dunkel") == null && models.def("Leuchtkugel silber") == null, "Test-Varianten werden nicht geladen"); }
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
        check(find(A, "Anlage einstellen") != null && findAny(A, "Alle Titel") && findAny(A, "JETZT LÄUFT"), "Admin sieht \"Anlage einstellen\", Playlists und \"Jetzt läuft\"");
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
        check("MANAGE".equals(smode(A)) && A.radialLabels == null && find(A, "Nur ich + Admins") != null && find(A, "Verschieben, drehen") != null
                && find(A, "Alle Anlagen") != null && find(A, "Admin") != null && find(A, "Diese Anlage löschen") != null && find(A, "Lichtshow") == null,
                "Verwaltung der Anlage als Seite im Fenster (kein Radialmenue)");
        click(A, "Alle Spieler");
        fast(2);
        check(st.shared && "MANAGE".equals(smode(A)), "Admin hat freigegeben, Seite bleibt offen");
        click(A, "Musik (MP3)");
        fast(2);
        check("PLAYER".equals(smode(A)), "Menue links: Musik (MP3) oeffnet den Player");
        pl.onInteract(new PlayerGameObjectInteractionEvent(B, coll));
        fast(2);
        check(B.radialLabels == null && find(B, "Ich bestätige") == null && "PLAYER".equals(smode(B)), "B (erstes F): ohne eigene Bestaetigung gleich das Player-Fenster");
        check(find(B, "Anlage einstellen") == null && find(B, "Alle Anlagen") == null && find(B, "Admin") == null && find(B, "Meine Einstellungen") != null && find(B, "Musik neu einlesen") != null, "B: ohne Anlage einstellen/Admin, aber mit \"Musik neu einlesen\"");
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
        check("MP3_OK".equals(smode(A)) && findAny(A, "Ich bestätige, dass ich die nötigen Nutzungsrechte") && findAny(A, "Dieses Plugin ist nur ein Abspieler") && findAny(A, "Mein Lieblingslied") && find(A, "Bestätigen") != null,
                "neuer Titel: kurze Rueckfrage mit Liste, ohne Haekchen");
        check(lib.tracks.size() == 2 && lib.held.size() == 1 && st.playing, "nur der neue Titel wartet, die alte Musik laeuft weiter");
        click(A, "Später");
        check("PLAYER".equals(smode(A)) && find(A, "Mein Lieblingslied") == null, "Später: zurueck im Player, Titel noch nicht in der Liste");
        click(A, "Admin");
        check(findAny(A, "1 neuer Titel wartet"), "Admin-Seite zeigt den wartenden Titel");
        click(A, "Jetzt prüfen");
        approve(A);
        check("ADMIN".equals(smode(A)) && lib.held.isEmpty() && new File(dir, "musik_geprueft.properties").isFile(), "freigegeben und gemerkt");
        click(A, "Musik (MP3)");
        check("PLAYER".equals(smode(A)) && find(A, "Mein Lieblingslied") != null, "der neue Titel steht in der Liste");
        ui(B, "Musik neu einlesen");
        check(B.msgs.stream().anyMatch(m -> m.contains("gerade erst")), "zweites Einlesen innerhalb von 10 s wird abgewiesen");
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
        click(A, "Musik (MP3)");
        click(A, "Musik neu einlesen");
        tick();
        check(lib.tracks.size() == 2 && st.playing && !st.trackKey.equals(neu.key) && A.sounds.size() == 1, "entfernter Titel: Anlage spielt mit dem naechsten weiter");
        check("PLAYER".equals(smode(A)), "ohne neue Titel keine Rueckfrage nach dem Einlesen");

        System.out.println("\n10) Berechtigungen / Limit");
        pl.onCommand(new PlayerCommandEvent(B, "/music"));
        check(B.msgs.get(B.msgs.size() - 1).contains("darfst keine"), "B ohne Erlaubnis: /music verweigert");
        click(A, "Admin");
        check("ADMIN".equals(smode(A)) && findAny(A, "Anlagen pro Spieler") && findAny(A, "INTERNETRADIO") && findAny(A, "Animationen"), "Admin: alles auf einer Seite");
        click(A, "Nur erlaubte Spieler");
        click(A, "erlaubt");
        pl.onCommand(new PlayerCommandEvent(B, "/music"));
        for (int i = 0; i < 3; i++) {
            B.view = new Vector3f(i - 1, 0, 1);
            if (!click(B, "Neue Anlage")) break;
            click(B, "Speichern");
        }
        check(findAny(B, "Deine Anlagen: 3 von 3  ·  Limit erreicht") && countOwner("UID_B") == 3, "B darf genau 3 Anlagen aufstellen (" + countOwner("UID_B") + ")");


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
        while (draft != null && !draft.model.equals("Wanddisplay") && guard++ < 25) { click(A, ">"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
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
        while (draft != null && !draft.model.equals("Schalttafel") && guard++ < 25) { click(A, "<"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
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
        while (draft != null && !draft.model.equals("Jukebox") && guard++ < 25) { click(A, "<"); fast(2); draft = get(sess.get(A.getDbID()), "draft"); }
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
        check(find(A, "Verschieben, drehen") != null, "Anlage einstellen: Knopf zum Editor");
        click(A, "Verschieben, drehen");
        fast(2);
        Object sessA = ((Map<Integer, Object>) get(pl, "sessions")).get(A.getDbID());
        Station dr = sessA == null ? null : get(sessA, "draft");
        check(dr != null && dr.model.equals("Jukebox") && jb.editingBy == A.getDbID(), "Editor fuer genau diese Jukebox offen");
        click(A, "Abbrechen");
        fast(2);
        check(jb.editingBy < 0, "Abbrechen: Jukebox wieder frei");
        check("MANAGE".equals(smode(A)) && find(A, "Verschieben, drehen") != null, "Abbrechen fuehrt zurueck zur Seite \"Verwaltung der Anlage\"");
        click(A, "Admin");
        fast(2);
        sessA = ((Map<Integer, Object>) get(pl, "sessions")).get(A.getDbID());
        check(sessA != null && String.valueOf((Object) get(sessA, "mode")).equals("ADMIN"), "Admin-Seite offen");
        click(A, "Anlage einstellen");
        fast(2);
        check("MANAGE".equals(smode(A)), "Menue links: von Admin zurueck zu Anlage einstellen");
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
        check("MP3_OK".equals(smode(A)) && lib.held.size() == 2 && lib.playlists.containsKey("Ruhig") && lib.playlists.keySet().stream().noneMatch(x -> x.equals("Party")), "neue Titel: Rueckfrage, bis dahin zurueckgehalten (" + lib.held.size() + ")");
        approve(A);
        check(lib.held.isEmpty() && "PLAYER".equals(smode(A)), "nach der Freigabe zurueck im Player");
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
        check(km1 >= 8 && km1 <= 70, "bei Musik: Tasten bewegen sich versetzt (" + km1 + " Bewegungen in 3 s)");
        press(A, "Stopp");
        fast(5);
        click(A, "X");
        check(op.lights.get(0).intensity == 0f, "Stopp: Notenleuchte aus");

        System.out.println("\n17c) Discokugel (1.05): Lichtshow im Takt, Qualitaet, persoenliche Einstellung, Kopplung, Deckenmontage");
        {
            A.pos = new Vector3f(1700, 50, 1700);
            A.view = new Vector3f(0, -0.35f, 0.94f);
            B.pos = new Vector3f(3000, 50, 3000);
            pl.onCommand(new PlayerCommandEvent(A, "/music"));
            click(A, "Neue Anlage");
            for (int i = 0; i < 10; i++) { click(A, ">"); if (sess(A) != null && get(sess(A), "draft") != null && "Discokugel".equals(((Station) get(sess(A), "draft")).model)) break; }
            Station dd = get(sess(A), "draft");
            check(dd != null && dd.model.equals("Discokugel"), "Discokugel im Editor waehlbar");
            click(A, "Speichern");
            Station dk = null;
            for (Station x : stations().values()) if (x.model.equals("Discokugel")) dk = x;
            check(dk != null, "Discokugel aufgestellt");
            pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
            tick();
            tick();
            ModelRuntime.Parts dp = dk.parts.get(A.getDbID());
            check(dp != null && dp.lights.size() == 3 && dp.lights.stream().allMatch(l -> l.shadows), "Qualitaet hoch: 3 Lichter mit Schatten");
            fast(3);
            check(dp.lights.stream().allMatch(l -> l.intensity == 0f), "ohne Musik: Lichter aus");
            // Abspielen (Titel mit klarem Takt bevorzugen)
            Station dkf = dk;
            Library.Track good = null;
            for (Library.Track tt : lib.all) if (tt.title.toLowerCase().contains("cinematic music")) good = tt;
            if (good != null) { dk.trackKey = good.key; dk.elapsedMs = 20000; }
            A.view = new Vector3f(0, -0.2f, 0.98f);
            dk.playing = true;
            dk.runningSince = System.currentTimeMillis();
            Method bo = MusicPlugin.class.getDeclaredMethod("beatOf", Library.Track.class);
            bo.setAccessible(true);
            Beat bt = null;
            for (int w = 0; w < 40 && bt == null; w++) { bt = (Beat) bo.invoke(pl, good); Thread.sleep(100); }
            check(bt != null && bt.bpm > 60 && bt.beatsMs.length > 20, "Takt im Hintergrund analysiert (" + (bt == null ? "-" : Math.round(bt.bpm) + " BPM, Sicherheit " + bt.confidence) + ")");
            check(new File("/tmp/musiksim/takt").isDirectory() && new File("/tmp/musiksim/takt").list().length > 0, "Takt gespeichert (Ordner takt, nicht im Musikordner)");
            dk.lightMode = Station.LIGHT_BEAT;
            java.util.Set<Integer> actives = new java.util.HashSet<>();
            for (int kq = 0; kq < 30; kq++) {
                fast(1);
                int act = -1; float mxv = 0, sum = 0;
                for (int i = 0; i < 3; i++) { float v = dp.lights.get(i).intensity; sum += v; if (v > mxv) { mxv = v; act = i; } }
                if (mxv > 0 && mxv > (sum - mxv)) actives.add(act);
            }
            check(actives.size() >= 2, "im Takt: wechselnde Farbe leuchtet auf (" + actives + ")");
            // Wechsel nur bei jedem 4. Schlag: deutlich weniger Farbwechsel
            int ch1 = 0, ch4 = 0, last = -1;
            for (int kq = 0; kq < 40; kq++) { fast(1); int act = -1; float mxv = 0; for (int i = 0; i < 3; i++) if (dp.lights.get(i).intensity > mxv) { mxv = dp.lights.get(i).intensity; act = i; } if (act != last) { ch1++; last = act; } }
            dk.lightEvery = 4;
            last = -1;
            for (int kq = 0; kq < 40; kq++) { fast(1); int act = -1; float mxv = 0; for (int i = 0; i < 3; i++) if (dp.lights.get(i).intensity > mxv) { mxv = dp.lights.get(i).intensity; act = i; } if (act != last) { ch4++; last = act; } }
            check(ch4 < ch1 && ch4 >= 1, "Wechsel jeder 4. Schlag: seltener (" + ch1 + " -> " + ch4 + " Wechsel in 4 s)");
            dk.lightEvery = 1;
            ModelRuntime mrt = get(pl, "models");
            ModelData.Mat spm = mrt.def("Discokugel").data.mats.get("dk_spiegel");
            check(spm != null && spm.construction == 701 && spm.texScale == 0f && spm.metallic == 1f && spm.tint != null && spm.tint[0] > 0.9f,
                    "Spiegelplaettchen: Bautextur 701, Skalierung 0, metallisch, hellgrau eingefaerbt");
            // Blitzeffekte aus (persoenlich): alle drei gleichmaessig, sanft
            Map<String, int[]> prefs = get(pl, "lightPrefs");
            prefs.put(A.getUID(), new int[] { 100, 1 });
            for (ModelRuntime.Parts dpx : dk.parts.values()) { dpx.discoBeat = -2; dpx.discoNext = 0; }
            fast(4);
            float a0 = dp.lights.get(0).intensity, a1 = dp.lights.get(1).intensity;
            check(a0 > 0 && Math.abs(a0 * (2600f / 1800f) - dp.lights.get(2).intensity) < a0 * 0.2f && Math.abs(a0 - a1) < a0 * 0.05f, "Blitzeffekte aus: alle Farben gleichmaessig (" + a0 + ", " + a1 + ")");
            prefs.put(A.getUID(), new int[] { 0, 0 });
            for (ModelRuntime.Parts dpx : dk.parts.values()) { dpx.discoBeat = -2; dpx.discoNext = 0; }
            fast(3);
            check(dp.lights.stream().anyMatch(l -> l.intensity > 0f), "wer bedienen darf: persoenliche Lichtstaerke gilt nicht (stellt oben ein)");
            prefs.remove(A.getUID());
            // Qualitaet mittel: ein Licht, Farbe wechselt im Takt
            dk.lightQuality = 1;
            Method rao = MusicPlugin.class.getDeclaredMethod("removeAllObjects", Station.class);
            rao.setAccessible(true);
            rao.invoke(pl, dk);
            tick();
            ModelRuntime.Parts dp2 = dk.parts.get(A.getDbID());
            java.util.Set<String> cols = new java.util.HashSet<>();
            for (int kq = 0; kq < 30; kq++) { fast(1); if (dp2 != null && !dp2.lights.isEmpty()) cols.add(dp2.lights.get(0).cr + "/" + dp2.lights.get(0).cg + "/" + dp2.lights.get(0).cb); }
            check(dp2 != null && dp2.lights.size() == 1 && cols.size() >= 2, "Qualitaet mittel: 1 Licht, Farbe wechselt (" + cols.size() + " Farben)");
            dk.lightQuality = 0;
            rao.invoke(pl, dk);
            tick();
            check(dk.parts.get(A.getDbID()) != null && dk.parts.get(A.getDbID()).lights.size() == 1 && !dk.parts.get(A.getDbID()).lights.get(0).shadows,
                    "Qualitaet niedrig: 1 Raumlicht ohne Schatten (keine Lichtpunkte)");
            dk.lightQuality = 2;
            rao.invoke(pl, dk);
            tick();
            // Kopplung: Kugel folgt einer anderen Anlage, spielt selbst keinen Ton
            dk.playing = false;
            Station src = null;
            for (Station x : stations().values()) if (x != dk && x.model.equals("Spieluhr")) src = x;
            if (src != null) {
                src.x = dk.x + 6; src.y = dk.y - 2; src.z = dk.z;
                src.trackKey = dk.trackKey; src.playing = true; src.elapsedMs = 30000; src.runningSince = System.currentTimeMillis();
                dk.linkedTo = src.id;
                tick();
                fast(5);
                check(dk.sounds.isEmpty() && dk.playing && dk.trackKey.equals(src.trackKey), "gekoppelt: kein eigener Ton, folgt Titel und Zustand");
                check(dk.parts.get(A.getDbID()).lights.stream().anyMatch(l -> l.intensity > 0f), "gekoppelt: Lichtshow laeuft mit der anderen Anlage");
                ModelRuntime.Parts dkp = dk.parts.get(A.getDbID());
                int rot0 = 0; for (int i : dkp.groupIdx.get("dk_kugel")) rot0 += dkp.models.get(i).rots;
                fast(10);
                int rot1 = 0; for (int i : dkp.groupIdx.get("dk_kugel")) rot1 += dkp.models.get(i).rots;
                check(rot1 > rot0, "gekoppelt: Kugel dreht sich (" + (rot1 - rot0) + " Schritte in 1 s)");
                src.playing = false;
                tick();
                fast(3);
                check(!dk.playing && dk.parts.get(A.getDbID()).lights.stream().allMatch(l -> l.intensity == 0f), "andere Anlage gestoppt: Kugel ruht");
                // Entfernte Anlage -> Kopplung loest sich
                int sid = src.id;
                stations().remove(sid);
                tick();
                check(dk.linkedTo == -1, "gekoppelte Anlage weg: Kopplung geloest");
                stations().put(sid, src);
            }
            // Besucher ohne Rechte: F oeffnet nur "Fuer mich"
            dk.shared = false;
            B.pos = new Vector3f(dk.x, dk.y - 3f, dk.z - 3f);
            tick();
            Method osi = MusicPlugin.class.getDeclaredMethod("onStationInteract", Player.class, Station.class);
            osi.setAccessible(true);
            osi.invoke(pl, B, dk);
            check("ME".equals(smode(B)) && findAny(B, "LICHTSHOW FÜR MICH") && findAny(B, "Meine Lichtstärke") && !findAny(B, "FÜR DIE ANLAGE"), "Besucher: F zeigt nur die eigene Lichteinstellung");
            check(find(B, "Lichtshow") == null && find(B, "Musik (MP3)") == null, "Besucher ohne Rechte: Lichtshow und Musik ausgegraut");
            click(B, "aus");                                             // Blitzeffekte -> aus
            check(Arrays.equals(prefs.get(B.getUID()), new int[] { 100, 1 }), "Besucher stellt Blitzeffekte fuer sich aus (gespeichert)");
            click(B, "X");
            B.pos = new Vector3f(3000, 50, 3000);
            dk.playing = false;
            dkf.lightMode = Station.LIGHT_AUTO;
        }

        System.out.println("\n17e) Leuchtkugel (1.05): Leuchtfarbe waehlbar, Farbwechsel mit den Lichtern");
        {
            A.pos = new Vector3f(2300, 50, 2300);
            A.view = new Vector3f(0, -0.35f, 0.94f);
            pl.onCommand(new PlayerCommandEvent(A, "/music"));
            click(A, "Neue Anlage");
            for (int i = 0; i < 25; i++) { click(A, ">"); if (sess(A) != null && get(sess(A), "draft") != null && "Leuchtkugel".equals(((Station) get(sess(A), "draft")).model)) break; }
            click(A, "Speichern");
            Station lk = null;
            for (Station x : stations().values()) if (x.model.equals("Leuchtkugel")) lk = x;
            check(lk != null, "Leuchtkugel aufgestellt");
            pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
            tick();
            tick();
            Method osi3 = MusicPlugin.class.getDeclaredMethod("onStationInteract", Player.class, Station.class);
            osi3.setAccessible(true);
            A.pos = new Vector3f(lk.x, lk.y - 1, lk.z - 3);
            osi3.invoke(pl, A, lk);
            click(A, "Lichtshow");
            check("LIGHT".equals(smode(A)) && findAny(A, "Leuchtfarbe") && findAny(A, "Farbe wechselt mit Licht") && findAny(A, "R 255"),
                    "Lichtshow-Seite: Leuchtfarbe, R/G/B, Farbwechsel");
            pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
            Library.Track any = lib.all.get(0);
            lk.trackKey = any.key;
            lk.elapsedMs = 20000;
            lk.playing = true;
            lk.runningSince = System.currentTimeMillis();
            fast(2);
            net.risingworld.api.assets.MaterialAsset gm = lk.ownMats.get("lk_licht0");
            check(gm != null && gm.r > 0.9f && gm.g > 0.7f && gm.b > 0.4f && gm.b < 0.6f, "Werksfarbe warm (" + (gm == null ? "-" : gm.r + "/" + gm.g + "/" + gm.b) + ")");
            lk.glowColor = 0x3060FF;
            lk.glowKeys.clear();
            fast(2);
            check(gm != null && gm.b > 0.9f && gm.r < 0.25f, "eigene Farbe Blau gesendet");
            int before2 = net.risingworld.api.Sim.refresh;
            fast(2);
            check(net.risingworld.api.Sim.refresh == before2 || lk.glowSync, "feste Farbe: keine weiteren Aenderungen (" + (net.risingworld.api.Sim.refresh - before2) + ")");
            lk.glowSync = true;
            lk.lightMode = Station.LIGHT_LOUD;
            java.util.Set<String> seenGlow = new java.util.HashSet<>();
            for (int w = 0; w < 14; w++) { fast(1); Thread.sleep(500); seenGlow.add(Math.round(gm.r * 10) + "," + Math.round(gm.g * 10) + "," + Math.round(gm.b * 10)); }
            check(seenGlow.size() >= 2, "Farbwechsel mit den Lichtern (" + seenGlow + ")");
            lk.glowSync = false;
            lk.playing = false;
            lk.runningSince = -1;
            fast(2);
            check(gm.b < 0.1f, "gestoppt: Leuchtpunkte aus");
        }

        System.out.println("\n17d) Strahler (1.05): Kegel, Neigung, Varianten, automatisch koppeln, Lauflicht, Farben, max. 10");
        {
            ModelRuntime mrt2 = get(pl, "models");
            check(mrt2.selectable().contains("Strahler") && !mrt2.selectable().contains("Strahler Decke") && !mrt2.selectable().contains("Strahler Wand"),
                    "Strahler waehlbar, Decken- und Wandvariante versteckt (automatisch)");
            check(mrt2.def("Strahler Wand").data.wall && "Strahler".equals(mrt2.def("Strahler Wand").data.floorVariant)
                    && "Strahler Wand".equals(mrt2.def("Strahler").data.wallVariant), "Wandvariante: haengt an der Wand, gehoert zum Strahler");
            A.pos = new Vector3f(1800, 50, 1800);
            A.view = new Vector3f(0, -0.35f, 0.94f);
            B.pos = new Vector3f(3000, 50, 3000);
            pl.onCommand(new PlayerCommandEvent(A, "/music"));
            click(A, "Neue Anlage");
            for (int i = 0; i < 20; i++) { Station drs = get(sess(A), "draft"); if ("Strahler".equals(drs.model)) break; click(A, ">"); }
            Station dr0 = get(sess(A), "draft");
            check("Strahler".equals(dr0.model) && Math.abs(dr0.tilt - 20f) < 0.01f, "Strahler im Editor, Grundneigung 20 Grad (" + dr0.tilt + ")");
            click(A, "Speichern");
            Station spx = null;
            for (Station x : stations().values()) if (x.model.equals("Strahler")) spx = x;
            check(spx != null, "Strahler aufgestellt");
            pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
            tick();
            tick();
            ModelRuntime.Parts sppx = spx.parts.get(A.getDbID());
            check(sppx != null && sppx.lights.size() == 1 && sppx.lights.get(0).type == net.risingworld.api.worldelements.Light.Type.Spot
                    && !sppx.lights.get(0).shadows && Math.abs(sppx.lights.get(0).spotAngle - 30f) < 0.01f && !sppx.lights.get(0).volumetrics,
                    "1 Spotlicht ohne Schatten, Kegel 30 Grad, Lichtkegel unsichtbar (Werkseinstellung)");
            Method aps = MusicPlugin.class.getDeclaredMethod("applySpot", Station.class);
            aps.setAccessible(true);
            net.risingworld.api.worldelements.GameObject spKopf = sppx.lights.get(0).parent;
            check(spKopf != null && sppx.models.contains(spKopf) && A.objects.contains(spKopf) && !A.objects.contains(sppx.lights.get(0)),
                    "Licht haengt fest am Kopf (Kind), wird nicht einzeln angemeldet");
            Object r0 = spKopf.rot;
            spx.beamAngle = 60; spx.beamVisible = true; spx.tilt = -30f;
            aps.invoke(pl, spx);
            check(Math.abs(sppx.lights.get(0).spotAngle - 60f) < 0.01f && sppx.lights.get(0).volumetrics, "Kegel 60 Grad und sichtbarer Lichtkegel sofort uebernommen");
            check(spKopf.rot != null && !spKopf.rot.equals(r0), "Neigung dreht Kopf samt Lichtkegel");
            spx.beamVisible = false; aps.invoke(pl, spx);
            // Quelle: Spieluhr in der Naehe spielt -> Strahler koppelt sich automatisch
            Station su2 = null;
            for (Station x : stations().values()) if (x.model.equals("Spieluhr")) su2 = x;
            Library.Track gtr = null;
            for (Library.Track tt : lib.all) if (tt.title.toLowerCase().contains("cinematic music")) gtr = tt;
            su2.x = spx.x + 5; su2.y = spx.y; su2.z = spx.z; su2.linkedTo = -1;
            su2.trackKey = gtr.key; su2.playing = true; su2.elapsedMs = 15000; su2.runningSince = System.currentTimeMillis(); su2.shared = true;
            tick();
            check(spx.linkedTo == su2.id, "Strahler koppelt sich automatisch an die spielende Anlage in der Naehe");
            // weitere Strahler (insgesamt 3) fuer Lauflicht und Farben
            int nid = get(pl, "nextId");
            List<Station> grp = new ArrayList<>();
            grp.add(spx);
            for (int kz = 0; kz < 2; kz++) {
                Station c = spx.copy(); c.id = nid + kz; c.x = spx.x + 1 + kz; c.linkedTo = -1; c.autoLink = true; c.playing = false;
                stations().put(c.id, c); grp.add(c);
            }
            set(pl, "nextId", nid + 2);
            tick();
            tick();
            final int su2id = su2.id;
            check(grp.stream().allMatch(x -> x.linkedTo == su2id), "alle Strahler in der Naehe automatisch gekoppelt");
            {   // neu gekoppelt: uebernimmt die Lichtshow der Gruppe, Neigung und Kegelbreite bleiben eigen
                for (Station x : grp) { x.beamVisible = true; x.lightLevel = 250; x.colorMode = 1; }
                Station nw = grp.get(2);
                nw.linkedTo = -1; nw.playing = false; nw.beamVisible = false; nw.lightLevel = 100; nw.colorMode = 0; nw.tilt = 35f; nw.beamAngle = 45;
                tick();
                check(nw.linkedTo == su2id && nw.beamVisible && nw.lightLevel == 250 && nw.colorMode == 1 && nw.tilt == grp.get(0).tilt && nw.beamAngle == grp.get(0).beamAngle,
                        "neu gekoppelter Strahler uebernimmt alle Einstellungen der Gruppe");
                check(nw.parts.get(A.getDbID()).lights.get(0).volumetrics, "sichtbarer Lichtkegel sofort gesendet");
                for (Station x : grp) { x.beamVisible = false; x.lightLevel = 100; x.colorMode = 0; }
                // Aenderung auf der Lichtshow-Seite gilt fuer alle
                Method osiG = MusicPlugin.class.getDeclaredMethod("onStationInteract", Player.class, Station.class);
                osiG.setAccessible(true);
                osiG.invoke(pl, A, grp.get(0));
                click(A, "Lichtshow");
                check(findAny(A, "Gemeinsam einstellen"), "Lichtshow-Seite: Gemeinsam einstellen");
                float gt1 = grp.get(1).tilt; grp.get(1).tilt = 5f;
                click(A, "Welle");
                check(grp.stream().allMatch(x -> x.swingMode == Station.SWING_WAVE) && grp.get(1).tilt == grp.get(0).tilt, "Aenderung gilt sofort fuer alle gekoppelten Strahler");
                grp.get(2).groupEdit = false; Thread.sleep(300);
                click(A, "gegenläufig");
                check(grp.get(1).swingMode == Station.SWING_COUNTER && grp.get(2).swingMode == Station.SWING_WAVE, "Gemeinsam einstellen aus: Strahler bleibt eigenstaendig");
                grp.get(2).groupEdit = true;
                for (Station x : grp) { x.swingMode = 0; }
                pl.onUIClick(new PlayerUIElementClickEvent(A, find(A, "X")));
                tick(); fast(2);
            }
            for (Station x : grp) { x.lightMode = Station.LIGHT_BEAT; x.chase = true; x.colorMode = 0; }
            Beat bt2 = null;
            Method bo2 = MusicPlugin.class.getDeclaredMethod("beatOf", Library.Track.class);
            bo2.setAccessible(true);
            for (int w = 0; w < 40 && bt2 == null; w++) { bt2 = (Beat) bo2.invoke(pl, gtr); Thread.sleep(100); }
            // Bewegung im Takt
            check(grp.stream().allMatch(x -> x.swingMode == 0 && x.parts.get(A.getDbID()).swingOff == 0f), "Bewegung ab Werk aus");
            for (Station x : grp) { x.swingMode = Station.SWING_COUNTER; x.swingDeg = 20; }
            net.risingworld.api.worldelements.Light swl = grp.get(0).parts.get(A.getDbID()).lights.get(0);
            net.risingworld.api.worldelements.GameObject swh = swl.parent; int swm = swh.rots, swl0 = swl.moves + swl.rots;
            java.util.Set<Float> swoffs = new java.util.TreeSet<>();
            boolean swcounter = true; int swsteps = 0; float swlast = 0;
            for (int kq = 0; kq < 60; kq++) {
                fast(1);
                float o0 = grp.get(0).parts.get(A.getDbID()).swingOff, o1 = grp.get(1).parts.get(A.getDbID()).swingOff;
                swoffs.add(o0); if (o0 != swlast) swsteps++; swlast = o0;
                if (Math.abs(o0 + o1) > 0.01f) swcounter = false;
            }
            check(swoffs.contains(20f) && swoffs.contains(-20f) && swcounter, "gegenlaeufig: +-20 Grad, Nachbarn entgegengesetzt (" + swoffs + ")");
            check(swh.rots > swm && swh.rots - swm <= swsteps + 1 && swl.moves + swl.rots == swl0, "Kopf schwenkt weich, ein Auftrag je Schritt (" + (swh.rots - swm) + "/" + swsteps + "), Licht ohne eigene Bewegung");
            check(swh.lastRotSpeed > 0f && swh.lastRotSpeed < 12f, "Drehgeschwindigkeit plausibel (" + swh.lastRotSpeed + " rad/s)");
            for (Station x : grp) x.swingMode = Station.SWING_WAVE;
            java.util.Set<Float> swwave = new java.util.TreeSet<>(); boolean swdiff = false;
            for (int kq = 0; kq < 100; kq++) { fast(1); float o0 = grp.get(0).parts.get(A.getDbID()).swingOff; swwave.add(o0); if (o0 != grp.get(1).parts.get(A.getDbID()).swingOff) swdiff = true; }
            check(swwave.size() == 3 && swdiff, "Welle: Mitte, oben, unten, je Strahler versetzt (" + swwave + ")");
            { java.util.Properties swp = new java.util.Properties(); Station swc = grp.get(0).copy();
              check(swc.swingMode == Station.SWING_WAVE && swc.swingDeg == 20, "Bewegung wird mitkopiert"); }
            for (Station x : grp) x.swingMode = Station.SWING_OFF;
            fast(3);
            check(grp.stream().allMatch(x -> x.parts.get(A.getDbID()).swingOff == 0f), "aus: Kopf faehrt in die Grundneigung zurueck");
            java.util.Set<Integer> litIdx = new java.util.HashSet<>();
            boolean oneAtATime = true;
            for (int kq = 0; kq < 40; kq++) {
                fast(1);
                int lit = 0, who = -1; float mxx = 0;
                for (int i = 0; i < 3; i++) { float v = grp.get(i).parts.get(A.getDbID()).lights.get(0).intensity; if (v > mxx) { mxx = v; who = i; } }
                for (int i = 0; i < 3; i++) if (grp.get(i).parts.get(A.getDbID()).lights.get(0).intensity > mxx * 0.5f) lit++;
                if (mxx > 0) { litIdx.add(who); if (lit != 1) oneAtATime = false; }
            }
            check(oneAtATime && litIdx.size() >= 2, "Lauflicht: immer genau einer leuchtet, wandert weiter (" + litIdx + ")");
            for (Station x : grp) { x.chase = false; x.colorMode = 1; }
            for (Station x : grp) for (ModelRuntime.Parts pp2 : x.parts.values()) { pp2.discoBeat = -2; pp2.discoColor = -1; }
            fast(3);
            java.util.Set<String> cset = new java.util.HashSet<>();
            for (Station x : grp) { net.risingworld.api.worldelements.Light l = x.parts.get(A.getDbID()).lights.get(0); cset.add(l.cr + "/" + l.cg + "/" + l.cb); }
            check(cset.size() == 3, "Farben wechselnd: jeder Strahler eine andere Farbe (" + cset.size() + ")");
            for (Station x : grp) x.colorMode = 0;
            for (Station x : grp) for (ModelRuntime.Parts pp2 : x.parts.values()) { pp2.discoBeat = -2; pp2.discoColor = -1; }
            fast(3);
            cset.clear();
            for (Station x : grp) { net.risingworld.api.worldelements.Light l = x.parts.get(A.getDbID()).lights.get(0); cset.add(l.cr + "/" + l.cg + "/" + l.cb); }
            check(cset.size() == 1, "Farben alle gleich: alle Strahler dieselbe Farbe");
            // Limit: 10 Strahler je Anlage
            for (int kz = 0; kz < 9; kz++) {
                Station c = spx.copy(); c.id = nid + 2 + kz; c.x = spx.x - 1 - kz; c.linkedTo = -1; c.autoLink = true; c.playing = false;
                stations().put(c.id, c);
            }
            set(pl, "nextId", nid + 11);
            tick();
            Method lsp = MusicPlugin.class.getDeclaredMethod("linkedSpots", Station.class);
            lsp.setAccessible(true);
            check((int) lsp.invoke(pl, su2) == 10, "hoechstens 10 Strahler je Anlage (" + lsp.invoke(pl, su2) + ")");
            // Entkoppeln: automatisches Koppeln aus, bleibt entkoppelt
            Method osi2 = MusicPlugin.class.getDeclaredMethod("onStationInteract", Player.class, Station.class);
            osi2.setAccessible(true);
            A.pos = new Vector3f(spx.x, spx.y + 1, spx.z - 3);
            osi2.invoke(pl, A, spx);
            click(A, "Lichtshow");
            check("LIGHT".equals(smode(A)) && findAny(A, "Lauflicht") && findAny(A, "Neigung") && !findAny(A, "Qualität"), "Lichtshow-Seite des Strahlers (Kegel, Neigung, Farben, Lauflicht)");
            click(A, "Entkoppeln");
            tick();
            check(spx.linkedTo == -1 && !spx.autoLink, "Entkoppeln schaltet automatisches Koppeln aus");
            click(A, "X");
            Method rao2 = MusicPlugin.class.getDeclaredMethod("removeAllObjects", Station.class);
            rao2.setAccessible(true);
            java.util.List<Integer> gone = new java.util.ArrayList<>();
            for (int kz = 0; kz < 11; kz++) gone.add(nid + kz);
            gone.add(spx.id);
            for (int gid : gone) {
                Station gs = stations().get(gid);
                if (gs != null) rao2.invoke(pl, gs);
                stations().remove(gid);
                new File("/tmp/musiksim/stations/station_" + gid + ".properties").delete();
            }
            su2.playing = false;
            tick();
        }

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

        System.out.println("\n19) Internetradio (1.05): Sender pruefen, freigeben, abspielen, abschalten, serverweit");
        {
            check("MP3".equals(Radio.format("audio/mpeg", new byte[0])) && "OGG".equals(Radio.format("application/ogg", new byte[0]))
                    && Radio.format("audio/aacp", new byte[0]) == null, "Formate: MP3/OGG ja, AAC nein");
            check("http://x.example/stream".equals(Radio.firstUrl("[playlist]\nFile1=http://x.example/stream\n")) && "https://y.example/a.mp3".equals(Radio.firstUrl("#EXTM3U\nhttps://y.example/a.mp3")),
                    "Playlist (.pls/.m3u) wird aufgeloest");
            Radio.Check c1 = Radio.test("ftp://example.org/x", false);
            check(!c1.ok && c1.error.contains("http"), "nur http/https erlaubt (" + c1.error + ")");
            Radio.Check c2 = Radio.test("http://127.0.0.1:9/stream", false);
            check(!c2.ok && c2.warnings.stream().anyMatch(w -> w.contains("lokale")), "lokale Adresse: Warnung, nicht erreichbar (" + c2.error + ")");
            // kleiner ICY-Sender auf dem eigenen Rechner: Test und laufender Titel
            java.net.ServerSocket ss = new java.net.ServerSocket(0);
            int port = ss.getLocalPort();
            Thread srv = new Thread(() -> {
                for (int kk2 = 0; kk2 < 2; kk2++) {
                    try (java.net.Socket so = ss.accept()) {
                        java.io.InputStream in = so.getInputStream();
                        byte[] rq = new byte[2048]; in.read(rq);
                        boolean meta = new String(rq, "ISO-8859-1").toLowerCase().contains("icy-metadata: 1");
                        java.io.OutputStream out = so.getOutputStream();
                        out.write(("HTTP/1.0 200 OK\r\nContent-Type: audio/mpeg\r\nicy-name: Lokal FM\r\nicy-br: 128\r\n" + (meta ? "icy-metaint: 16\r\n" : "") + "\r\n").getBytes("ISO-8859-1"));
                        byte[] audio = new byte[16]; audio[0] = (byte) 0xFF; audio[1] = (byte) 0xFB;
                        out.write(audio);
                        if (meta) {
                            byte[] m = java.util.Arrays.copyOf("StreamTitle='Interpret - Lied';".getBytes("UTF-8"), 32);
                            out.write(2); out.write(m);
                        } else {
                            out.write(new byte[5000]);
                        }
                        out.flush();
                    } catch (Exception ex) { }
                }
            });
            srv.setDaemon(true); srv.start();
            Radio.Check c3 = Radio.test("http://127.0.0.1:" + port + "/live", false);
            check(c3.ok && c3.format.equals("MP3 128 kbit/s") && c3.stationName.equals("Lokal FM"), "Sendertest erkennt MP3, Bitrate und Sendernamen (" + c3.format + " / " + c3.error + ")");
            check("Interpret - Lied".equals(Radio.fetchTitle("http://127.0.0.1:" + port + "/live")), "laufender Titel aus den Stream-Metadaten");
            ss.close();
            // Admin: Sender eintragen (Test-Ergebnis vorgegeben, ohne Netz)
            A.pos = new Vector3f(st.x, st.y, st.z - 3);
            B.pos = new Vector3f(st.x + 2, st.y, st.z - 3);
            Method osiR = MusicPlugin.class.getDeclaredMethod("onStationInteract", Player.class, Station.class);
            osiR.setAccessible(true);
            osiR.invoke(pl, A, st);
            check("PLAYER".equals(smode(A)) && find(A, "Admin") != null && find(A, "Internetradio") != null, "Player-Fenster: Knopf Admin und Internetradio");
            click(A, "Admin");
            check("ADMIN".equals(smode(A)) && findAny(A, "✔ Freigegeben von Stefan"), "Admin-Seite: MP3-Freigabe angezeigt");
            click(A, "Neuen Sender hinzufügen");
            check("RADIO_ADD".equals(smode(A)) && find(A, "Sender prüfen") != null, "Sender hinzufuegen: Felder und Pruefen");
            Object sa = sess(A);
            Radio.Check ok = new Radio.Check();
            ok.ok = true; ok.url = "http://radio.example/live"; ok.format = "MP3 128 kbit/s"; ok.stationName = "Example FM";
            java.lang.reflect.Field fc = sa.getClass().getDeclaredField("check"); fc.setAccessible(true); fc.set(sa, ok);
            java.lang.reflect.Field fu = sa.getClass().getDeclaredField("radioUrl"); fu.setAccessible(true); fu.set(sa, "http://radio.example/live");
            Method sra = MusicPlugin.class.getDeclaredMethod("showRadioAdd", sa.getClass()); sra.setAccessible(true); sra.invoke(pl, sa);
            ((net.risingworld.api.ui.UITextField) get(sa, "nameField")).text = "Testradio";
            ((net.risingworld.api.ui.UITextField) get(sa, "urlField")).text = "http://radio.example/live";
            check(find(A, "Sender freigeben und speichern") == null && findAny(A, "Ich bin berechtigt"), "Speichern gesperrt bis zum Haekchen");
            click(A, "Ich bin berechtigt");
            fast(1);
            click(A, "Sender freigeben und speichern");
            fast(1);
            Radio radios = get(pl, "radios");
            Radio.Sender rsx = radios.list().isEmpty() ? null : radios.list().get(0);
            check(rsx != null && rsx.name.equals("Testradio") && rsx.approvedBy.equals("Stefan") && rsx.approvedUid.equals("UID_A") && !rsx.date.isEmpty(),
                    "Sender gespeichert mit Name, Steam-ID und Datum");
            check(new File("/tmp/musiksim/radio_sender.properties").isFile(), "radio_sender.properties lokal gespeichert");
            // Abspielen
            click(A, "Internetradio");
            check("PLAYER".equals(smode(A)) && findAny(A, "Freigegeben von Stefan") && find(A, "Neuen Sender hinzufügen") != null && find(A, "Playlist endlos") == null,
                    "Player-Fenster zeigt die Senderliste (mit \"Neuen Sender hinzufuegen\", ohne Playlist-Modi)");
            click(A, "Testradio");
            tick(); tick();
            check(Radio.isRadio(st.trackKey) && st.playing, "Anlage spielt Internetradio");
            check("RADIO_ACK".equals(smode(A)), "auch A bekommt vor dem ersten Radio den Hinweis");
            click(A, "Radio anhören");
            tick(); tick();
            check("PLAYER".equals(smode(A)) && findAny(A, "Neuen Sender hinzufügen"), "nach dem Hinweis zurueck im Player (Senderliste)");
            Sound ra = st.sounds.get(A.getDbID());
            check(ra != null && "http://radio.example/live".equals(ra.a.getPath()), "Ton kommt vom Stream (loadFromURL)");
            check("RADIO_ACK".equals(smode(B)) && findAny(B, "Der Sender sieht dabei deine IP-Adresse") && st.sounds.get(B.getDbID()) == null,
                    "B: erst der Hinweis zur IP-Adresse, Radio startet noch nicht");
            click(B, "Radio anhören");
            tick(); tick();
            check(st.sounds.get(B.getDbID()) != null && sess(B) == null, "nach der Bestaetigung startet das Radio");
            tick(); tick();
            check(sess(B) == null, "Hinweis nur einmal");
            pl.onCommand(new PlayerCommandEvent(B, "/music aus"));
            tick(); tick();
            check(st.sounds.get(B.getDbID()) == null && st.sounds.get(A.getDbID()) != null, "/music aus: Radio nur fuer B aus (B " + st.sounds.get(B.getDbID()) + ", A " + st.sounds.get(A.getDbID()) + ")");
            pl.onCommand(new PlayerCommandEvent(B, "/music an"));
            tick(); tick();
            check(st.sounds.get(B.getDbID()) != null, "/music an: wieder an");
            // Stream bricht ab: kein Titelwechsel, spaeter neu versuchen
            Sound bs = st.sounds.get(B.getDbID());
            pl.onSoundEnd(new PlayerSoundEndEvent(B, bs, PlayerSoundEndEvent.Reason.Failed));
            check(Radio.isRadio(st.trackKey) && st.sounds.get(B.getDbID()) == null && st.radioRetry.containsKey(B.getDbID()), "Abbruch: Sender bleibt, neuer Versuch spaeter");
            // serverweit
            check("PLAYER".equals(smode(A)), "A: Player-Fenster offen");
            click(A, "Serverweit abspielen");
            check(findAny(A, "Alle anderen Musikanlagen verstummen"), "Rueckfrage mit Hinweis: alle anderen verstummen");
            st.radioRetry.clear();
            click(A, "Ja, serverweit abspielen");
            check("PLAYER".equals(smode(A)) && find(A, "Serverweites Abspielen beenden") != null, "zurueck im Player, Knopf zum Beenden");
            tick(); tick();
            check((int) get(pl, "serverWideId") == st.id, "serverweit an");
            boolean othersQuiet = true;
            for (Station o : stations().values()) if (o != st && !o.sounds.isEmpty()) othersQuiet = false;
            check(othersQuiet, "alle anderen Anlagen verstummen");
            B.pos = new Vector3f(st.x + 900, st.y, st.z + 900);
            tick(); tick();
            Sound fb = st.sounds.get(B.getDbID());
            check(fb != null && fb.twoD, "weit weg: hoert serverweit (2D, ohne Entfernung)");
            check(B.msgs.stream().anyMatch(m -> m.contains("/music aus") && m.contains("nicht in der Konsole")), "Chat-Hinweis: /music aus im normalen Chat");
            click(A, "Serverweites Abspielen beenden");
            tick(); tick();
            check((int) get(pl, "serverWideId") == -1 && st.sounds.get(B.getDbID()) == null, "beendet: weit weg wieder nichts zu hoeren");
            click(A, "X");
            pl.onCommand(new PlayerCommandEvent(A, "/music"));
            check("MENU".equals(smode(A)) && findAny(A, stations().size() + " Anlagen, nächste zuerst") && find(A, "Bedienen") != null, "/music oeffnet Alle Anlagen, naechste zuerst");
            click(A, "Bedienen");
            check("PLAYER".equals(smode(A)) && (int) get(sess(A), "stationId") == st.id, "Bedienen: wechselt zur naechsten Anlage");
            click(A, "X");
            Method sel = MusicPlugin.class.getDeclaredMethod("selectTrack", Station.class, Library.Track.class); sel.setAccessible(true);
            sel.invoke(pl, st, lib.all.get(0));
            tick(); tick();
            check(!Radio.isRadio(st.trackKey), "zurueck zur MP3-Musik");
            B.pos = new Vector3f(103, 50, 100);
        }

        if (System.getenv("DUMP") != null) { dumpPages(A, B, st, dir, a[0]); System.exit(0); }

        {
            Method sm = MusicPlugin.class.getDeclaredMethod("onStationInteract", Player.class, Station.class); sm.setAccessible(true);
            if (!"PLAYER".equals(smode(A))) sm.invoke(pl, A, st);
            click(A, "Musik (MP3)");
            String oldPl = st.playlist;
            Object sesA = ((Map<?, ?>) get(pl, "sessions")).get(A.getDbID());
            UIElement panelBefore = get(sesA, "panel");
            for (int k9 = 0; k9 < 3; k9++) { click(A, "Party"); click(A, "Ruhig"); }
            int acts = ((Map<?, ?>) get(sesA, "actions")).size();
            click(A, "Party");
            check(st.playlist.equals("Party") && get(sesA, "panel") == panelBefore, "Playlist wechseln: Fenster bleibt stehen (Scrollposition bleibt)");
            click(A, "Ruhig");
            check(((Map<?, ?>) get(sesA, "actions")).size() == acts, "alte Klickziele werden aufgeraeumt (" + acts + ")");
            click(A, oldPl.isEmpty() ? "Alle Titel" : oldPl);
            check(st.playlist.equals(oldPl) && findAny(A, "▶ "), "zurueck: laufender Titel wieder markiert");
        }

        {
            click(A, "Neue Anlage");
            Object sesM = ((Map<?, ?>) get(pl, "sessions")).get(A.getDbID());
            List<String> fwd = new ArrayList<>(), back = new ArrayList<>();
            boolean variant = false;
            for (int k8 = 0; k8 < 17; k8++) { click(A, ">"); fwd.add(((Station) get(sesM, "draft")).model.replaceAll("^(Strahler).*", "$1")); variant |= findAny(A, "Strahler Wand") || findAny(A, "Strahler Decke"); }
            for (int k8 = 0; k8 < 17; k8++) { back.add(0, ((Station) get(sesM, "draft")).model.replaceAll("^(Strahler).*", "$1")); click(A, "<"); variant |= findAny(A, "Strahler Wand") || findAny(A, "Strahler Decke"); }
            check(fwd.equals(back) && new HashSet<>(fwd).size() == 17, "Editor: vor und zurueck dieselben 17 Geraete " + fwd);
            check(!variant, "Bauformen des Strahlers erscheinen nie als eigener Name");
            click(A, "Abbrechen");
        }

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
