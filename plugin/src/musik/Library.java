package musik;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import net.risingworld.api.assets.SoundAsset;

/**
 * Die Musiktitel: alle MP3s im Ordner music (vom Admin von Hand abgelegt).
 * Laengen werden einmal berechnet und in music/laengen.properties gemerkt.
 * Jeder Titel wird nur EINMAL als SoundAsset geladen und von allen Anlagen und Spielern benutzt; freigegeben wird
 * er erst, wenn er laengere Zeit niemand mehr spielt (Clients laden Assets verzoegert nach).
 */
final class Library {

    static final class Track {
        String key;            // Dateiname
        File file;
        String title;
        String artist = "";
        long durationMs;
        boolean confirmed;     // Laenge vom Spieler-Client gemeldet (exakt), nicht nur aus der MP3 geschaetzt
        String ownerUid = "";  // leer = Plugin-Musik
        long added;
        String url;            // Internetradio: Stream-Adresse (file ist dann null, Laenge 0 = live)

        boolean isServer() {
            return ownerUid.isEmpty();
        }
    }

    private final File root;
    final Map<String, Track> tracks = new LinkedHashMap<>();
    /** Playlists: Unterordner von music (eine Ebene), Name -> Titel nach Dateiname sortiert. */
    final Map<String, List<Track>> playlists = new LinkedHashMap<>();
    /** "Alle Titel": alle MP3s aus music und den Unterordnern, nach Titel sortiert, doppelte nur einmal. */
    final List<Track> all = new ArrayList<>();
    /** Blecherne Kopien fuer den Trichterlautsprecher: Schluessel des Originals -> Kopie "... [Trichter].mp3". */
    final Map<String, Track> hornVariants = new LinkedHashMap<>();
    /** Vom Admin gepruefte Titel (idOf); null = noch keine Freigabe, dann wird nichts zurueckgehalten. */
    java.util.Set<String> known;
    /** Neue Titel, die noch auf die Freigabe warten: stehen in keiner Liste und werden nicht abgespielt. */
    final List<Track> held = new ArrayList<>();

    /** Kennung fuer "geprueft": Dateiname und Groesse. Der Ordner zaehlt nicht (Verschieben in eine Playlist fragt nicht neu). */
    static String idOf(File f) {
        return f.getName() + "|" + f.length();
    }

    static final String HORN_TAG = "[Trichter]";
    private final Map<String, SoundAsset> assets = new LinkedHashMap<>();
    private final Map<String, Long> lastUse = new LinkedHashMap<>();
    private final Map<SoundAsset, Long> disposeAt = new IdentityHashMap<>();
    final Properties durations = new Properties();
    boolean streamed = true;
    static final long ASSET_IDLE_MS = 10 * 60_000L;
    static final long DISPOSE_GRACE_MS = 60_000L;

    Library(File root) {
        this.root = root;
    }

    /** Die MP3s liegen direkt im Ordner music (seit 1.0-d; vorher music/server). */
    File serverDir() {
        return root;
    }

    /**
     * Umstellung von 1.0-a bis 1.0-c: MP3s und Lizenzen aus music/server nach music verschieben, leere Ordner
     * music/server und music/players (Upload gibt es nicht mehr) entfernen. Liefert die Anzahl verschobener Dateien.
     */
    int migrateOldLayout() {
        int moved = 0;
        File old = new File(root, "server");
        if (old.isDirectory()) {
            File[] fs = old.listFiles();
            if (fs != null) {
                for (File f : fs) {
                    File dest = new File(root, f.getName());
                    if (f.isDirectory()) {
                        dest.mkdirs();
                        File[] sub = f.listFiles();
                        if (sub != null) for (File x : sub) if (x.isFile() && moveTo(x, new File(dest, x.getName()))) moved++;
                        f.delete();
                    } else if (moveTo(f, dest)) {
                        moved++;
                    }
                }
            }
            old.delete();
        }
        File players = new File(root, "players");
        if (players.isDirectory() && !containsMp3(players)) deleteTree(players);
        return moved;
    }

    private static boolean moveTo(File from, File to) {
        if (to.exists()) return false;
        try {
            Files.move(from.toPath(), to.toPath());
            return true;
        } catch (Exception e) {
            MusicPlugin.log("Konnte " + from.getName() + " nicht verschieben: " + e);
            return false;
        }
    }

    private static boolean containsMp3(File dir) {
        File[] fs = dir.listFiles();
        if (fs == null) return false;
        for (File f : fs) {
            if (f.isDirectory() ? containsMp3(f) : f.getName().toLowerCase().endsWith(".mp3")) return true;
        }
        return false;
    }

    private static void deleteTree(File dir) {
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) {
            if (f.isDirectory()) deleteTree(f);
            else f.delete();
        }
        dir.delete();
    }

    File playerDir(String uid) {
        return new File(new File(root, "players"), safeUid(uid));
    }

    static String safeUid(String uid) {
        return uid == null ? "_" : uid.replaceAll("[^A-Za-z0-9_\\-]", "_");
    }

    /** Liest alle Titel neu ein (beim Start und nach Aenderungen). */
    void scan() {
        serverDir().mkdirs();
        File cache = new File(root, "laengen.properties");
        if (cache.isFile() && durations.isEmpty()) {
            try (InputStream in = new FileInputStream(cache)) {
                durations.load(in);
            } catch (Exception e) {
                MusicPlugin.log("Laengen-Cache nicht lesbar: " + e);
            }
        }
        Map<String, Track> found = new LinkedHashMap<>();
        Map<String, Track> horn = new LinkedHashMap<>();
        Map<String, List<Track>> lists = new LinkedHashMap<>();
        List<Track> rootList = new ArrayList<>();
        held.clear();
        collect(serverDir(), "", found, horn, rootList);
        File[] dirs = serverDir().listFiles(File::isDirectory);
        if (dirs != null) {
            java.util.Arrays.sort(dirs, Comparator.comparing(f -> f.getName().toLowerCase()));
            for (File d : dirs) {
                if (d.getName().startsWith(".") || d.getName().equalsIgnoreCase("players") || d.getName().equalsIgnoreCase("server")) continue;
                List<Track> l = new ArrayList<>();
                collect(d, d.getName() + "/", found, horn, l);
                if (!l.isEmpty()) lists.put(d.getName(), l);
            }
        }
        tracks.clear();
        tracks.putAll(found);
        playlists.clear();
        playlists.putAll(lists);
        hornVariants.clear();
        for (Map.Entry<String, Track> e : horn.entrySet()) if (found.containsKey(e.getKey())) hornVariants.put(e.getKey(), e.getValue());
        all.clear();
        java.util.Set<String> seen = new java.util.HashSet<>();
        List<Track> sorted = new ArrayList<>(found.values());
        sorted.sort(Comparator.comparing((Track t) -> t.title.toLowerCase()).thenComparing(t -> t.artist.toLowerCase()));
        for (Track t : sorted) {
            String id = t.title.toLowerCase() + "|" + t.artist.toLowerCase() + "|" + (t.durationMs / 2000);
            if (seen.add(id)) all.add(t);                    // dasselbe Lied in mehreren Playlists nur einmal
        }
        // Eintraege fuer umbenannte, ersetzte oder geloeschte Dateien entfernen
        java.util.Set<String> keep = new java.util.HashSet<>();
        for (Track t : found.values()) keep.add(t.key + "|" + t.file.length() + "|" + t.file.lastModified());
        for (Track t : held) keep.add(t.key + "|" + t.file.length() + "|" + t.file.lastModified());
        for (Track t : hornVariants.values()) keep.add(t.key + "|" + t.file.length() + "|" + t.file.lastModified());
        durations.keySet().removeIf(k -> !keep.contains(k.toString().startsWith("ok|") ? k.toString().substring(3) : k));
        saveDurations();
    }

    /** MP3s eines Ordners einlesen; "... [Trichter].mp3" sind Kopien fuer den Trichterlautsprecher. */
    private void collect(File dir, String prefix, Map<String, Track> found, Map<String, Track> horn, List<Track> list) {
        for (File f : mp3s(dir)) {
            String base = f.getName().replaceAll("(?i)\\.mp3$", "");
            int hi = base.toLowerCase().lastIndexOf(HORN_TAG.toLowerCase());
            if (hi >= 0 && base.substring(hi).trim().equalsIgnoreCase(HORN_TAG)) {
                Track v = make(prefix + f.getName(), f, "");
                if (v != null) horn.put(prefix + base.substring(0, hi).trim() + ".mp3", v);
                continue;
            }
            Track t = make(prefix + f.getName(), f, "");
            if (t != null && known != null && !known.contains(idOf(f))) {
                held.add(t);
            } else if (t != null) {
                found.put(t.key, t);
                list.add(t);
            }
        }
    }

    /** Titel einer Playlist ("" oder unbekannt = alle Titel). */
    List<Track> playlist(String name) {
        if (name != null && !name.isEmpty()) {
            List<Track> l = playlists.get(name);
            if (l != null) return l;
        }
        return all;
    }

    /** Fuer den Trichterlautsprecher: die blecherne Kopie, wenn es eine gibt, sonst der Titel selbst. */
    Track hornOf(Track t) {
        Track v = hornVariants.get(t.key);
        return v != null ? v : t;
    }

    private static File[] mp3s(File dir) {
        File[] fs = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".mp3"));
        if (fs == null) return new File[0];
        java.util.Arrays.sort(fs, Comparator.comparing(f -> f.getName().toLowerCase()));
        return fs;
    }

    private Track make(String key, File f, String owner) {
        String ck = key + "|" + f.length() + "|" + f.lastModified();
        long ms;
        String c = durations.getProperty(ck);
        if (c != null) {
            ms = Long.parseLong(c);
        } else {
            try {
                ms = Mp3Info.read(f).durationMs;
                durations.setProperty(ck, String.valueOf(ms));
            } catch (Exception e) {
                MusicPlugin.log("Titel uebersprungen (" + f.getName() + "): " + e.getMessage());
                return null;
            }
        }
        Track t = new Track();
        t.key = key;
        t.file = f;
        String[] nameParts = splitName(stripNumber(f.getName()));
        String[] tags = Mp3Info.readTags(f);
        t.title = !tags[0].isEmpty() ? tags[0] : nameParts[0];
        t.artist = !tags[1].isEmpty() ? tags[1] : nameParts[1];
        t.durationMs = ms;
        t.confirmed = durations.getProperty("ok|" + ck) != null;
        t.ownerUid = owner;
        t.added = f.lastModified();
        return t;
    }

    /** Vom Client gemeldete, exakte Laenge uebernehmen und merken (gilt bis sich die Datei aendert). */
    void confirmDuration(Track t, long ms) {
        String ck = t.key + "|" + t.file.length() + "|" + t.file.lastModified();
        t.durationMs = ms;
        t.confirmed = true;
        durations.setProperty(ck, String.valueOf(ms));
        durations.setProperty("ok|" + ck, "1");
    }

    void saveDurations() {
        try (OutputStream out = new FileOutputStream(new File(root, "laengen.properties"))) {
            durations.store(out, "Laengen der Musiktitel in ms (wird automatisch erzeugt)");
        } catch (Exception e) {
            // unwichtig
        }
    }

    /**
     * Titel und Interpret aus dem Dateinamen: "Interpret - Titel.mp3" oder "Titel (Interpret).mp3".
     * Sonst nur der Titel (Pixabay-Nummer am Ende wird weggelassen).
     */
    static String[] splitName(String fileName) {
        String base = fileName.replaceAll("(?i)\\.mp3$", "").replace('_', ' ').replaceAll("\\s+", " ").trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.+?)\\s*\\(([^()]+)\\)$").matcher(base);
        if (m.matches()) return new String[] { m.group(1).trim(), m.group(2).trim() };
        int i = base.indexOf(" - ");
        if (i > 0) return new String[] { base.substring(i + 3).trim(), base.substring(0, i).trim() };
        return new String[] { titleOf(fileName), "" };
    }

    /** "01 Titel (Interpret).mp3" -> "Titel (Interpret).mp3" (Nummern nur fuer die Reihenfolge). */
    static String stripNumber(String fileName) {
        // "01 - ", "1. ", "12) ", "03_" ... oder "01 " mit fuehrender Null ("99 Luftballons" bleibt, wie es ist)
        String r = fileName.replaceFirst("^(\\d{1,3}\\s*[-._)]|0\\d{1,2}\\s)\\s*", "");
        return r.toLowerCase().equals(".mp3") || r.isEmpty() ? fileName : r;
    }

    static String titleOf(String fileName) {
        String t = fileName.replaceAll("(?i)\\.mp3$", "").replace('_', ' ');
        if (!t.contains(" ")) t = t.replace('-', ' ');      // "wort-wort-wort" (z. B. Pixabay) -> Woerter
        t = t.replaceAll("\\s+", " ").trim();
        t = t.replaceAll(" \\d{5,}$", "");            // Pixabay-Nummer am Ende weglassen
        if (t.isEmpty()) return fileName;
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    static String readOwner(File dir) {
        File o = new File(dir, ".owner");
        try {
            if (o.isFile()) {
                return new String(Files.readAllBytes(o.toPath()), StandardCharsets.UTF_8).split("\n")[0].trim();
            }
        } catch (Exception e) {
            // ignorieren
        }
        return dir.getName();
    }

    static String readOwnerName(File dir) {
        File o = new File(dir, ".owner");
        try {
            String[] l = new String(Files.readAllBytes(o.toPath()), StandardCharsets.UTF_8).split("\n");
            return l.length > 1 ? l[1].trim() : l[0].trim();
        } catch (Exception e) {
            return "?";
        }
    }

    /** Titel, die auf einer Anlage dieses Besitzers laufen: Plugin-Musik, dann seine Uploads. */
    List<Track> playlistFor(String ownerUid) {
        List<Track> l = new ArrayList<>();
        for (Track t : tracks.values()) {
            if (t.isServer()) l.add(t);
        }
        l.sort(Comparator.comparing(t -> t.title.toLowerCase()));
        List<Track> own = uploadsOf(ownerUid);
        l.addAll(own);
        return l;
    }

    List<Track> uploadsOf(String uid) {
        List<Track> l = new ArrayList<>();
        if (uid == null || uid.isEmpty()) return l;
        for (Track t : tracks.values()) {
            if (uid.equals(t.ownerUid)) l.add(t);
        }
        l.sort(Comparator.comparingLong(t -> t.added));
        return l;
    }

    List<Track> allUploads() {
        List<Track> l = new ArrayList<>();
        for (Track t : tracks.values()) {
            if (!t.isServer()) l.add(t);
        }
        l.sort(Comparator.comparing((Track t) -> t.ownerUid).thenComparingLong(t -> t.added));
        return l;
    }

    /** Liefert das (einmal geladene) SoundAsset eines Titels. */
    SoundAsset asset(Track t) {
        SoundAsset a = assets.get(t.key);
        if (a == null || a.isDisposed()) {
            a = t.url != null ? SoundAsset.loadFromURL(t.url) : SoundAsset.loadFromFile(t.file.getAbsolutePath(), streamed);
            assets.put(t.key, a);
            disposeAt.remove(a);
        }
        lastUse.put(t.key, System.currentTimeMillis());
        return a;
    }

    void touch(String key) {
        if (assets.containsKey(key)) {
            lastUse.put(key, System.currentTimeMillis());
        }
    }

    /** Gibt lange nicht benutzte Titel frei (verzoegert). Aufruf etwa jede Minute. */
    void housekeeping(java.util.Set<String> inUse) {
        long now = System.currentTimeMillis();
        for (String k : new ArrayList<>(assets.keySet())) {
            if (inUse.contains(k)) {
                lastUse.put(k, now);
                continue;
            }
            Long lu = lastUse.get(k);
            if (lu == null || now - lu > ASSET_IDLE_MS) {
                SoundAsset a = assets.remove(k);
                lastUse.remove(k);
                if (a != null) disposeAt.put(a, now + DISPOSE_GRACE_MS);
            }
        }
        for (Map.Entry<SoundAsset, Long> e : new ArrayList<>(disposeAt.entrySet())) {
            if (e.getValue() <= now) {
                disposeAt.remove(e.getKey());
                quiet(e.getKey());
            }
        }
    }

    /** Titel entfernen (Datei loeschen). Das Asset wird verzoegert freigegeben. */
    void remove(Track t) {
        tracks.remove(t.key);
        SoundAsset a = assets.remove(t.key);
        if (a != null) disposeAt.put(a, System.currentTimeMillis() + DISPOSE_GRACE_MS);
        if (t.file.isFile() && !t.file.delete()) {
            t.file.deleteOnExit();
        }
    }

    void disposeAll() {
        for (SoundAsset a : assets.values()) quiet(a);
        for (SoundAsset a : disposeAt.keySet()) quiet(a);
        assets.clear();
        disposeAt.clear();
    }

    private static void quiet(SoundAsset a) {
        try {
            a.dispose();
        } catch (Throwable e) {
            // ignorieren
        }
    }
}
