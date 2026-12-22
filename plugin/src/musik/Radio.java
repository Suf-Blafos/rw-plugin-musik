package musik;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Internetradio: vom Admin freigegebene Sender (lokal gespeichert in radio_sender.properties, nichts online).
 * Abgespielt wird beim Spieler selbst (SoundAsset.loadFromURL): der Sender sieht dabei die IP-Adresse des Spielers.
 */
final class Radio {

    static final String PREFIX = "radio:";

    static final class Sender {
        String id;              // fortlaufend, z. B. "3"
        String name;
        String url;             // geprueftes Stream-Ziel (nach Weiterleitungen / Playlist)
        String format = "";     // z. B. "MP3 128 kbit/s"
        String approvedBy = "", approvedUid = "", date = "";
        Library.Track track;    // Laufzeit: Pseudo-Titel fuer die Wiedergabe
        String nowTitle = "";   // Laufzeit: aktueller Titel aus den Stream-Metadaten

        String key() {
            return PREFIX + id;
        }
    }

    final Map<String, Sender> senders = new LinkedHashMap<>();
    private final File file;
    private int nextId = 1;

    Radio(File file) {
        this.file = file;
    }

    static boolean isRadio(String key) {
        return key != null && key.startsWith(PREFIX);
    }

    Sender byKey(String key) {
        return isRadio(key) ? senders.get(key.substring(PREFIX.length())) : null;
    }

    Library.Track track(Sender s) {
        if (s.track == null) {
            Library.Track t = new Library.Track();
            t.key = s.key();
            t.title = s.name;
            t.artist = "";
            t.durationMs = 0;
            t.confirmed = true;
            t.url = s.url;
            s.track = t;
        }
        return s.track;
    }

    List<Sender> list() {
        return new ArrayList<>(senders.values());
    }

    Sender add(String name, String url, String format, String adminName, String adminUid) {
        Sender s = new Sender();
        s.id = String.valueOf(nextId++);
        s.name = name;
        s.url = url;
        s.format = format == null ? "" : format;
        s.approvedBy = adminName;
        s.approvedUid = adminUid;
        s.date = new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date());
        senders.put(s.id, s);
        save();
        return s;
    }

    void remove(String id) {
        senders.remove(id);
        save();
    }

    void load() {
        senders.clear();
        if (!file.exists()) return;
        Properties p = new Properties();
        try (InputStream in = new java.io.FileInputStream(file)) {
            p.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return;
        }
        nextId = Math.max(1, parse(p.getProperty("nextId"), 1));
        List<Integer> ids = new ArrayList<>();
        for (String k : p.stringPropertyNames()) {
            if (k.endsWith(".url")) ids.add(parse(k.substring(0, k.length() - 4), -1));
        }
        ids.sort(null);
        for (int id : ids) {
            if (id < 0) continue;
            String b = id + ".";
            String url = p.getProperty(b + "url", "");
            if (!url.startsWith("http://") && !url.startsWith("https://")) continue;
            Sender s = new Sender();
            s.id = String.valueOf(id);
            s.url = url;
            s.name = p.getProperty(b + "name", "Radio " + id);
            s.format = p.getProperty(b + "format", "");
            s.approvedBy = p.getProperty(b + "approvedBy", "");
            s.approvedUid = p.getProperty(b + "approvedUid", "");
            s.date = p.getProperty(b + "date", "");
            senders.put(s.id, s);
            nextId = Math.max(nextId, id + 1);
        }
    }

    void save() {
        Properties p = new Properties();
        p.setProperty("nextId", String.valueOf(nextId));
        for (Sender s : senders.values()) {
            String b = s.id + ".";
            p.setProperty(b + "name", s.name);
            p.setProperty(b + "url", s.url);
            p.setProperty(b + "format", s.format);
            p.setProperty(b + "approvedBy", s.approvedBy);
            p.setProperty(b + "approvedUid", s.approvedUid);
            p.setProperty(b + "date", s.date);
        }
        try (java.io.OutputStream out = new java.io.FileOutputStream(file)) {
            p.store(new java.io.OutputStreamWriter(out, StandardCharsets.UTF_8),
                    "Musik: freigegebene Internetradio-Sender (nur lokal gespeichert). Freigabe: Name und Steam-ID des Admins, Datum");
        } catch (Exception e) {
            // ignorieren
        }
    }

    private static int parse(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    // ------------------------------------------------------------------ Sendertest

    /** Ergebnis des Tests: ok = abspielbar; Hinweise (Warnungen) sperren nicht. */
    static final class Check {
        boolean ok;
        String error = "";          // Grund, warum der Sender nicht geht
        String url = "";            // tatsaechliches Stream-Ziel
        String format = "";
        String stationName = "";
        final List<String> warnings = new ArrayList<>();
    }

    static final int TIMEOUT_MS = 6000;
    static final int MAX_REDIRECTS = 5;
    static final int MAX_BYTES = 32 * 1024;

    /**
     * Prueft einen Sender (im Hintergrund aufrufen): nur http/https, Weiterleitungen einzeln geprueft,
     * Zeit- und Datengrenzen, Playlist (.m3u/.pls) wird einmal aufgeloest, Warnung bei lokalen Adressen.
     */
    static Check test(String input, boolean english) {
        Check c = new Check();
        String url = input == null ? "" : input.trim();
        try {
            for (int level = 0; level < 2; level++) {
                Object[] r = fetch(url, c, english);
                if (r == null) return c;
                String type = (String) r[0];
                byte[] data = (byte[]) r[1];
                String fin = (String) r[2];
                HttpURLConnection con = (HttpURLConnection) r[3];
                String lower = fin.toLowerCase();
                String head = new String(data, 0, Math.min(data.length, 512), StandardCharsets.ISO_8859_1);
                boolean playlist = type.contains("mpegurl") || type.contains("scpls") || lower.contains(".m3u") || lower.contains(".pls")
                        || head.startsWith("#EXTM3U") || head.startsWith("[playlist]");
                if (playlist) {
                    if (head.contains("#EXT-X-")) {
                        c.error = english ? "HLS streams (.m3u8) are not supported. Please use a direct MP3 or OGG stream address."
                                : "HLS-Streams (.m3u8) werden nicht unterstützt. Bitte eine direkte MP3- oder OGG-Stream-Adresse verwenden.";
                        return c;
                    }
                    String inner = firstUrl(new String(data, StandardCharsets.UTF_8));
                    if (inner == null || level == 1) {
                        c.error = english ? "The playlist contains no usable stream address." : "Die Playlist enthält keine verwendbare Stream-Adresse.";
                        return c;
                    }
                    c.warnings.add(english ? "Playlist resolved to: " + inner : "Playlist aufgelöst zu: " + inner);
                    url = inner;
                    continue;
                }
                String fmt = format(type, data);
                if (fmt == null) {
                    c.error = english ? "Unsupported format (" + (type.isEmpty() ? "unknown" : type) + "). The game plays MP3 and OGG streams."
                            : "Format nicht unterstützt (" + (type.isEmpty() ? "unbekannt" : type) + "). Das Spiel spielt MP3- und OGG-Streams.";
                    return c;
                }
                String br = con.getHeaderField("icy-br");
                c.format = fmt + (br != null && br.trim().matches("\\d{2,4}") ? " " + br.trim() + " kbit/s" : "");
                String nm = con.getHeaderField("icy-name");
                if (nm != null) c.stationName = new String(nm.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8).trim();
                c.url = fin;
                c.ok = true;
                return c;
            }
        } catch (Exception e) {
            c.error = (english ? "Not reachable: " : "Nicht erreichbar: ") + e.getClass().getSimpleName()
                    + (e.getMessage() != null ? " (" + e.getMessage() + ")" : "");
        }
        return c;
    }

    /** {Content-Type, erste Bytes, endgueltige Adresse, Verbindung} oder null (Fehler steht in c). */
    private static Object[] fetch(String url, Check c, boolean en) throws Exception {
        long deadline = System.currentTimeMillis() + 2L * TIMEOUT_MS;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            URI u;
            try {
                u = new URI(url);
            } catch (Exception e) {
                c.error = en ? "Invalid address." : "Ungültige Adresse.";
                return null;
            }
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
            if (!scheme.equals("http") && !scheme.equals("https")) {
                c.error = en ? "Only http:// and https:// addresses are allowed." : "Nur Adressen mit http:// oder https:// sind erlaubt.";
                return null;
            }
            if (u.getHost() == null || u.getHost().isEmpty()) {
                c.error = en ? "The address has no host name." : "Die Adresse enthält keinen Servernamen.";
                return null;
            }
            checkLocal(u.getHost(), c, en);
            HttpURLConnection con = (HttpURLConnection) u.toURL().openConnection();
            con.setInstanceFollowRedirects(false);              // jede Weiterleitung selbst pruefen
            con.setConnectTimeout(TIMEOUT_MS);
            con.setReadTimeout(TIMEOUT_MS);
            con.setRequestProperty("User-Agent", "RisingWorld-Musik-Plugin");
            con.setRequestProperty("Icy-MetaData", "0");
            int code = con.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = con.getHeaderField("Location");
                con.disconnect();
                if (loc == null) {
                    c.error = en ? "Redirect without target." : "Weiterleitung ohne Ziel.";
                    return null;
                }
                url = u.resolve(loc).toString();
                continue;
            }
            if (code != 200) {
                con.disconnect();
                c.error = (en ? "The server answered with HTTP " : "Der Server antwortete mit HTTP ") + code + ".";
                return null;
            }
            String type = con.getContentType() == null ? "" : con.getContentType().toLowerCase();
            byte[] buf = new byte[MAX_BYTES];
            int n = 0;
            try (InputStream in = con.getInputStream()) {
                while (n < 4096 && System.currentTimeMillis() < deadline) {  // die ersten Bytes reichen fuer die Pruefung
                    int r = in.read(buf, n, buf.length - n);
                    if (r < 0) break;
                    n += r;
                    if (type.contains("mpegurl") || type.contains("scpls") || type.startsWith("text")) {
                        if (n >= buf.length) break;
                    } else if (n >= 4096) {
                        break;
                    }
                }
            }
            con.disconnect();
            byte[] data = java.util.Arrays.copyOf(buf, n);
            return new Object[] { type, data, url, con };
        }
        c.error = en ? "Too many redirects." : "Zu viele Weiterleitungen.";
        return null;
    }

    private static void checkLocal(String host, Check c, boolean en) {
        try {
            for (InetAddress a : InetAddress.getAllByName(host)) {
                if (a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress() || a.isAnyLocalAddress()) {
                    String w = en ? "Note: " + host + " is a local network address – other players usually cannot reach it."
                            : "Hinweis: " + host + " ist eine lokale Netzwerkadresse – andere Spieler erreichen sie meist nicht.";
                    if (!c.warnings.contains(w)) c.warnings.add(w);
                    return;
                }
            }
        } catch (Exception e) {
            // Aufloesung schlaegt spaeter beim Verbinden fehl
        }
    }

    /**
     * Laufender Titel aus den ICY-Metadaten ("StreamTitle"), oder null. Liest hoechstens einen Metadatenblock
     * (bis 64 KB Ton werden dabei uebersprungen), dann wird die Verbindung geschlossen. Im Hintergrund aufrufen.
     */
    static String fetchTitle(String url) {
        HttpURLConnection con = null;
        try {
            URI u = new URI(url);
            String sc = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
            if (!sc.equals("http") && !sc.equals("https")) return null;
            con = (HttpURLConnection) u.toURL().openConnection();
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(TIMEOUT_MS);
            con.setReadTimeout(TIMEOUT_MS);
            con.setRequestProperty("User-Agent", "RisingWorld-Musik-Plugin");
            con.setRequestProperty("Icy-MetaData", "1");
            if (con.getResponseCode() != 200) return null;
            String mi = con.getHeaderField("icy-metaint");
            if (mi == null) return null;
            int metaint = Integer.parseInt(mi.trim());
            if (metaint <= 0 || metaint > 65536) return null;
            long deadline = System.currentTimeMillis() + 2L * TIMEOUT_MS;
            try (InputStream in = con.getInputStream()) {
                byte[] skip = new byte[8192];
                int left = metaint;
                while (left > 0) {
                    if (System.currentTimeMillis() > deadline) return null;
                    int r = in.read(skip, 0, Math.min(skip.length, left));
                    if (r < 0) return null;
                    left -= r;
                }
                int len = in.read();
                if (len <= 0) return null;
                byte[] meta = new byte[len * 16];
                int n = 0;
                while (n < meta.length) {
                    int r = in.read(meta, n, meta.length - n);
                    if (r < 0) break;
                    n += r;
                }
                String s = decode(java.util.Arrays.copyOf(meta, n));
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("StreamTitle='(.*?)';").matcher(s);
                if (!m.find()) return null;
                String title = m.group(1).trim();
                return title.isEmpty() || title.equals("-") ? null : title;
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    private static String decode(byte[] b) {
        try {
            return java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString();
        } catch (Exception e) {
            return new String(b, StandardCharsets.ISO_8859_1);              // aeltere Sender: Latin-1
        }
    }

    /** Erste http(s)-Adresse aus einer M3U- oder PLS-Playlist. */
    static String firstUrl(String text) {
        for (String line : text.split("\\r?\\n")) {
            String l = line.trim();
            if (l.toLowerCase().startsWith("file") && l.contains("=")) l = l.substring(l.indexOf('=') + 1).trim();
            if (l.startsWith("http://") || l.startsWith("https://")) return l;
        }
        return null;
    }

    /** Erkanntes Format ("MP3", "OGG") oder null, wenn das Spiel es nicht abspielen kann. */
    static String format(String type, byte[] d) {
        if (type.contains("aac") || type.contains("mp4") || type.contains("aacp")) return null;
        if (type.contains("ogg") || type.contains("opus") || type.contains("vorbis")) return "OGG";
        if (type.contains("mpeg") || type.contains("mp3")) return "MP3";
        if (d.length >= 4 && d[0] == 'O' && d[1] == 'g' && d[2] == 'g' && d[3] == 'S') return "OGG";
        if (d.length >= 3 && d[0] == 'I' && d[1] == 'D' && d[2] == '3') return "MP3";
        for (int i = 0; i + 1 < Math.min(d.length, 4096); i++) {
            if ((d[i] & 0xFF) == 0xFF && (d[i + 1] & 0xE0) == 0xE0 && ((d[i + 1] >> 1) & 3) == 1) return "MP3";   // MPEG Layer III
        }
        return null;
    }
}
