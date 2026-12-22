package musik;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.imageio.ImageIO;

import net.risingworld.api.Plugin;
import net.risingworld.api.Server;
import net.risingworld.api.Timer;
import net.risingworld.api.assets.Asset;
import net.risingworld.api.assets.MaterialAsset;
import net.risingworld.api.assets.SoundAsset;
import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.events.EventMethod;
import net.risingworld.api.events.Listener;
import net.risingworld.api.events.player.PlayerCommandEvent;
import net.risingworld.api.events.player.PlayerDisconnectEvent;
import net.risingworld.api.events.player.PlayerSoundEndEvent;
import net.risingworld.api.events.player.PlayerSoundStartEvent;
import net.risingworld.api.events.player.PlayerGameObjectInteractionEvent;
import net.risingworld.api.events.player.PlayerKeyEvent;
import net.risingworld.api.events.player.PlayerSpawnEvent;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.sounds.Sound;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.style.ScaleMode;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.utils.Key;
import net.risingworld.api.utils.Layer;
import net.risingworld.api.utils.Quaternion;
import net.risingworld.api.utils.Vector3f;
import net.risingworld.api.worldelements.GameObject;
import net.risingworld.api.worldelements.Model;

/**
 * Musik-Plugin 1.02 (erstellt mit Hilfe von Claude, Anthropic)
 *
 * /music            Verwaltung: Anlagen aufstellen, bearbeiten, loeschen; eigene Musik hochladen; Admin-Einstellungen
 * F auf eine Anlage  Radialmenue: Abspielen/Pause, Stopp, Titel, Modus, Lautstaerke, Radius, Freigabe
 *
 * - Musik ist nur fuer Spieler im Hoerradius aktiv (pro Spieler ein eigener Sound an der Anlage, ungefaehr
 *   synchron: Spieler, die dazukommen, steigen an der aktuellen Stelle ein). Ist niemand in der Naehe, haelt
 *   die Anlage an der aktuellen Stelle an.
 * - Waehrend man eine laufende Anlage hoert, ist die Spielmusik aus (Geraeusche wie Schritte, Wind, Tiere bleiben).
 * - Musik: nur MP3s, die der Admin von Hand in den Ordner music legt (kein Upload durch Spieler).
 */
public class MusicPlugin extends Plugin implements Listener {

    static final String VERSION = "1.05";

    // ------------------------------------------------------------------ Einstellungen (settings.properties)
    private int maxPerPlayer = 3;
    private boolean allowAll = false;
    private float defaultRadius = 20f;
    private float minRadius = 3f;
    private float maxRadius = 60f;
    private float linkRadius = 100f;                // Discokugel: Kopplung an Anlagen bis zu dieser Entfernung (m)
    private float defaultVolume = 0.8f;
    private boolean stopGameMusic = true;
    private boolean animations = true;
    private float animRange = 30f;
    private float animInterval = 0.25f;
    private float matAnimInterval = 0.5f;
    /** Vorlauf (Sekunden) fuer drehende Teile: so lange dreht ein Teil weiter, auch wenn kein neues Paket kommt. */
    private float rotLead = 1.0f;
    /**
     * Umrechnung Grad/s -> Geschwindigkeitswert fuer rotateToLocalRotation. Das Spiel erwartet offenbar Bogenmass pro
     * Sekunde (mit Grad drehte alles rund 57-mal zu schnell: Deckel schlug auf, Ballerina sprang von Ziel zu Ziel).
     * Einstellbar in settings.properties (rotSpeedScale); 1 waere wieder "Grad".
     */
    static float rotSpeedFactor = (float) (Math.PI / 180.0);
    private float viewRange = 100f;
    private boolean keyFallback = true;
    private float interactDistance = 5f;
    private boolean mirrorX = true;
    private boolean streamMusic = true;
    private boolean crosshairIcon = true;
    private int colliderLayer = -1;
    private boolean scrollLists = true;          // Listen im Player-Fenster mit Scrollbalken (false = Blaettern)
    private float scrollStep = 3.3f;             // Mausrad: eine Raste = etwa 3 Lieder (im Spiel gemessen: 6 -> ~5,4 Zeilen)
    private int nextId = 1;
    private final Map<String, String> allowed = new LinkedHashMap<>();   // UID -> Name
    private final Map<String, String> langs = new HashMap<>();           // UID -> "de"/"en"

    private static final int MAX_PER_PLAYER_LIMIT = 50;
    /** Grundgroesse je Modell beim Aufstellen (settings.properties: scale.<Modell>). */
    private final Map<String, Float> defaultScale = new LinkedHashMap<>();
    {
        defaultScale.put("PA-Anlage", 1.9f);
        defaultScale.put("Stereoanlage", 1.6f);
        defaultScale.put("Stereoanlage alt", 1.3f);
        defaultScale.put("Lautsprecher klein", 2.5f);
        defaultScale.put("Radio alt", 1.5f);
        defaultScale.put("Jukebox", 2.0f);
        defaultScale.put("TV", 1.5f);
        defaultScale.put("Lautsprecher", 2.0f);
        defaultScale.put("Spieluhr", 3.0f);
        defaultScale.put("Orgel", 1.9f);
        defaultScale.put("Orgel Holz", 1.9f);
        defaultScale.put("Discokugel", 2.0f);
        defaultScale.put("Leuchtkugel", 2.0f);
        defaultScale.put("Strahler", 2.0f);
        defaultScale.put("Strahler Decke", 2.0f);
        defaultScale.put("Strahler Wand", 2.0f);
    }
    /** So weit (Meter) ausserhalb des Hoerradius laeuft der Sound noch weiter (unhoerbar), damit er beim Zurueckkommen nicht neu starten muss. */
    private float keepRange = 25f;
    /** Helligkeit der Innenbeleuchtung (Jukebox), 1 = normal, 0 = aus. */
    private float lightIntensity = 1f;
    /** Verzoegerung, bevor die Abspielposition fuer spaet Dazukommende gesetzt wird (das Spiel muss den Sound erst starten). */
    private float seekDelay = 1.0f;
    /** Einmalige Umstellung alter Anlagen (100 %) auf die neuen Grundgroessen (ab 1.0-c). */
    private boolean scalesMigrated = false;
    /** Einmalige Umstellung vorhandener Jukeboxen (100 %) auf 200 % (ab 1.0-h). */
    private boolean jukeboxScaled = false;
    /** Einmalige Umstellung vorhandener Standboxen (100 %) auf 200 % (ab 1.01). */
    private boolean speakerScaled = false;
    private boolean scaled102 = false;
    private boolean tvScaled = false;
    private static final float[] STEPS = { 1f, 0.1f, 0.01f };
    private static final float HYST = 3f;

    // ------------------------------------------------------------------ Zustand
    private final Object lock = new Object();
    private final Map<Integer, Station> stations = new LinkedHashMap<>();
    private final Map<Integer, Integer> objToStation = new HashMap<>();     // GameObject-ID -> Anlage
    private final Map<Integer, Session> sessions = new HashMap<>();
    private final Map<Integer, Menu> menus = new HashMap<>();               // offenes Radialmenue je Spieler
    private final Map<Integer, Long> escRelease = new HashMap<>();          // ESC wieder freigeben ab (Zeitpunkt)
    private final Map<Integer, Sound> guards = new HashMap<>();             // stiller Platzhalter je Spieler (Spielmusik bleibt aus)
    private SoundAsset silence;
    private final Set<Integer> musicOff = new HashSet<>();                  // Spieler, bei denen die Spielmusik aus ist
    private final Map<Integer, Long> lastInteractEvent = new HashMap<>();
    private final Map<Integer, Long> pendingKey = new HashMap<>();
    private final Set<Integer> soundStarted = new HashSet<>();               // Sound-IDs, deren Start der Client gemeldet hat
    private boolean durationsDirty;                                         // neue exakte Laengen noch nicht gespeichert
    private long durationsSaved;
    /** Ab dieser Abweichung (ms) zwischen Ton beim Spieler und Uhr der Anlage wird nachgestellt. */
    static final long SYNC_TOLERANCE_MS = 700;
    /** Pause zwischen zwei Titeln, wenn die Laenge exakt bekannt ist (sonst FADE_MS als Sicherheitspuffer). */
    static final long GAP_EXACT_MS = 1200;
    private final List<Object[]> pendingSeek = new ArrayList<>();           // {Station, Spieler-ID, Sound, faellig}          // F gedrueckt (Ersatzweg), Zeitpunkt
    private final ConcurrentLinkedQueue<Runnable> mainQueue = new ConcurrentLinkedQueue<>();
    private final Map<Asset, Long> latePending = new IdentityHashMap<>();
    private final Random rnd = new Random();
    private final Map<String, TextureAsset> icons = new HashMap<>();
    private TextureAsset flagDe, flagEn;
    private Library lib;
    private ModelRuntime models;
    private Timer tickTimer, fastTimer, discoTimer;
    private long lastHousekeeping;
    private long lastSave;

    // ------------------------------------------------------------------ Start / Stopp

    @Override
    public void onEnable() {
        try {
            File sf = new File(getPath(), "sounds" + File.separator + "stille.mp3");
            if (sf.isFile()) silence = SoundAsset.loadFromFile(sf.getAbsolutePath(), false);
        } catch (Throwable e) {
            silence = null;
        }
        System.setProperty("java.awt.headless", "true");
        loadSettings();
        new File(getPath(), "stations").mkdirs();
        new File(getPath(), "music").mkdirs();
        lib = new Library(new File(getPath(), "music"));
        loadConsent();
        radios = new Radio(new File(getPath(), "radio_sender.properties"));
        radios.load();
        loadRadioPlayers();
        lib.streamed = streamMusic;
        loadKnown();
        int moved = lib.migrateOldLayout();
        if (moved > 0) log(moved + " Datei(en) aus music/server direkt nach music verschoben (neue Ablage).");
        lib.scan();
        if (mp3Approved() && lib.known == null) {                      // Umstellung auf 1.05: alles bisher Freigegebene gilt als geprueft
            lib.known = new HashSet<>();
            String[] ap = consent.getProperty(MP3_KEY).split("\\|", 3);
            markKnown(new ArrayList<>(lib.tracks.values()), ap[0] + "|" + (ap.length > 1 ? ap[1] : "?"));
        }
        if (!lib.held.isEmpty()) log(lib.held.size() + " neue(r) Titel warten auf die Freigabe durch einen Admin.");
        models = new ModelRuntime(new File(getPath(), "models"), mirrorX);
        models.crosshair = crosshairIcon;
        models.colliderLayer = colliderLayer;
        models.lightFactor = lightIntensity;
        loadIcons();
        flagDe = makeFlag(false);
        flagEn = makeFlag(true);
        synchronized (lock) {
            loadStations();
            if (!scalesMigrated) {
                int n = 0;
                for (Station st : stations.values()) {
                    if (Math.abs(st.scale - 1f) < 0.001f && Math.abs(scaleFor(st.model) - 1f) > 0.001f) {
                        st.scale = scaleFor(st.model);
                        saveStation(st);
                        n++;
                    }
                }
                scalesMigrated = true;
                saveSettings();
                if (n > 0) log(n + " Anlage(n) auf die neue Grundgroesse umgestellt.");
            }
            if (!jukeboxScaled) {
                if (!defaultScale.containsKey("Jukebox") || defaultScale.get("Jukebox") < 1.001f) defaultScale.put("Jukebox", 2.0f);
                for (Station st : stations.values()) {
                    if ("Jukebox".equals(st.model) && Math.abs(st.scale - 1f) < 0.001f) {
                        st.scale = 2.0f;
                        saveStation(st);
                    }
                }
                jukeboxScaled = true;
                saveSettings();
            }
            if (!speakerScaled) {
                if (!defaultScale.containsKey("Lautsprecher") || defaultScale.get("Lautsprecher") < 1.001f) defaultScale.put("Lautsprecher", 2.0f);
                for (Station st : stations.values()) {
                    if ("Lautsprecher".equals(st.model) && Math.abs(st.scale - 1f) < 0.001f) {
                        st.scale = 2.0f;
                        saveStation(st);
                    }
                }
                speakerScaled = true;
                saveSettings();
            }
            if (!scaled102) {     // 1.02: Spieluhr 300 %, Orgeln 190 % (alte Testwerte 100 %/200 % ueberschreiben)
                String[] mods = {"Spieluhr", "Orgel", "Orgel Holz"};
                float[] sc = {3.0f, 1.9f, 1.9f};
                for (int i = 0; i < mods.length; i++) {
                    Float cur = defaultScale.get(mods[i]);
                    boolean orgel = i > 0;
                    if (cur == null || cur < 1.001f || (orgel && Math.abs(cur - 2f) < 0.001f)) defaultScale.put(mods[i], sc[i]);
                    for (Station st : stations.values()) {
                        if (mods[i].equals(st.model) && (Math.abs(st.scale - 1f) < 0.001f || (orgel && Math.abs(st.scale - 2f) < 0.001f))) {
                            st.scale = sc[i];
                            saveStation(st);
                        }
                    }
                }
                scaled102 = true;
                saveSettings();
            }
            if (!tvScaled) {      // 1.02: TV 150 % (vorher 120 %)
                Float cur = defaultScale.get("TV");
                if (cur == null || Math.abs(cur - 1.2f) < 0.001f || cur < 1.001f) defaultScale.put("TV", 1.5f);
                for (Station st : stations.values()) {
                    if ("TV".equals(st.model) && (Math.abs(st.scale - 1.2f) < 0.001f || Math.abs(st.scale - 1f) < 0.001f)) {
                        st.scale = 1.5f;
                        saveStation(st);
                    }
                }
                tvScaled = true;
                saveSettings();
            }
        }
        registerEventListener(this);
        for (Player p : Server.getAllPlayers()) {
            setupKeys(p);
        }
        tickTimer = new Timer(1f, 1f, -1, this::tick);
        tickTimer.start();
        fastTimer = new Timer(0.1f, 0.1f, -1, this::fast);
        fastTimer.start();
        discoTimer = new Timer(0.03f, 0.03f, -1, this::discoTick);   // Lichtshow: fein getaktet, damit Wechsel auf dem Schlag sitzen
        discoTimer.start();
        loadLightPrefs();
        log("Version " + VERSION + " gestartet. " + stations.size() + " Anlage(n), " + lib.tracks.size() + " Musiktitel (Ordner "
                + lib.serverDir().getAbsolutePath() + "), Modelle: " + models.names());
    }

    @Override
    public void onDisable() {
        synchronized (lock) {
            for (Session s : new ArrayList<>(sessions.values())) closeSession(s);
            if (tickTimer != null) tickTimer.kill();
            if (fastTimer != null) fastTimer.kill();
            if (discoTimer != null) discoTimer.kill();
            beatExec.shutdownNow();
            metaExec.shutdownNow();
            if (durationsDirty) lib.saveDurations();
            for (Station st : stations.values()) {
                st.freeze(System.currentTimeMillis());
                saveStation(st);
                removeAllObjects(st);
                stopFading(st);
                stopAllSounds(st);
                for (MaterialAsset m : st.ownMats.values()) ModelRuntime.quiet(m);
            }
            for (Sound g : guards.values()) {
                try { g.stop(true); } catch (Throwable e) { /* ignorieren */ }
            }
            guards.clear();
            for (Player p : Server.getAllPlayers()) {
                if (musicOff.remove(p.getDbID())) {
                    try { p.enableGameMusic(); } catch (Throwable e) { /* ignorieren */ }
                }
            }
            for (Asset a : latePending.keySet()) ModelRuntime.quiet(a);
            latePending.clear();
            lib.disposeAll();
            models.disposeAll();
            for (TextureAsset t : icons.values()) ModelRuntime.quiet(t);
            ModelRuntime.quiet(flagDe);
            ModelRuntime.quiet(flagEn);
        }
        log("gestoppt");
    }

    static void log(String msg) {
        String s = msg.replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("Ä", "Ae").replace("Ö", "Oe")
                .replace("Ü", "Ue").replace("ß", "ss");
        System.out.println("-- Musik: " + s);
    }

    private void loadIcons() {
        String[] names = { "play", "pause", "stop", "next", "prev", "list", "mode_all", "mode_one", "mode_once", "vol_up",
                "vol_down", "radius_up", "radius_down", "lock", "public", "back", "more", "track", "info", "edit", "settings", "overview" };
        File dir = new File(getPath(), "icons");
        for (String n : names) {
            File f = new File(dir, n + ".png");
            if (f.isFile()) {
                try {
                    icons.put(n, TextureAsset.loadFromFile(f.getAbsolutePath()));   // einmal laden, nie neu
                } catch (Throwable t) {
                    log("Symbol " + n + " nicht ladbar: " + t);
                }
            } else {
                log("Symbol fehlt: icons/" + n + ".png");
            }
        }
    }

    // ------------------------------------------------------------------ Ereignisse

    @EventMethod
    public void onSpawn(PlayerSpawnEvent e) {
        setupKeys(e.getPlayer());
        synchronized (lock) {
            Station sw = serverWide();
            if (sw != null) notifyServerWide(e.getPlayer(), sw);
        }
    }

    private void setupKeys(Player p) {
        try {
            if (!keyFallback) {
                p.registerKeys(Key.Escape);                 // ESC schliesst offene Fenster
                p.setListenForKeyInput(true);
                return;
            }
            p.registerKeys(Key.F, Key.Escape);
            p.setListenForKeyInput(true);
        } catch (Throwable t) {
            log("Tasten konnten nicht registriert werden: " + t);
        }
    }

    @EventMethod
    public void onCommand(PlayerCommandEvent event) {
        String cmd = event.getCommand().trim();
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        String[] parts = cmd.split("\\s+");
        if (parts.length == 0 || !(parts[0].equalsIgnoreCase("music") || parts[0].equalsIgnoreCase("musik"))) return;
        Player p = event.getPlayer();
        synchronized (lock) {
            if (parts.length >= 2 && parts[1].toLowerCase().matches("aus|off|an|on")) {    // Internetradio fuer sich ab-/anschalten
                boolean off = parts[1].equalsIgnoreCase("aus") || parts[1].equalsIgnoreCase("off");
                if (off) radioOff.add(p.getUID());
                else {
                    radioOff.remove(p.getUID());
                    radioSeen.add(p.getUID());                     // wer es selbst einschaltet, kennt den Hinweis
                }
                saveRadioPlayers();
                p.sendTextMessage(off ? L(p, "Internetradio ist für dich jetzt aus (alle Anlagen und serverweit). Wieder an: /music an",
                        "Internet radio is now off for you (all stations and server-wide). Turn it back on: /music on")
                        : L(p, "Internetradio ist für dich wieder an.", "Internet radio is on again for you."));
                return;
            }
            if (!canUse(p)) {
                p.sendTextMessage(L(p, "Du darfst keine Musikanlagen verwalten. Frage einen Admin. (Freigegebene Anlagen kannst du mit F bedienen.)",
                        "You are not allowed to manage music stations. Ask an admin. (You can operate shared stations with F.)"));
                return;
            }
            if (!hasConsent(p)) {
                askConsent(p, () -> showMenu(openSession(p)));
                return;
            }
            if (needsApproval(p)) {
                showMp3Approve(openSession(p), () -> showMenu(openSession(p)));
                return;
            }
            showMenu(openSession(p));
        }
    }

    /** Aus dem Radialmenue ein Fenster oeffnen: erst das Radialmenue schliessen, das Fenster im naechsten Takt. */
    private void panelFromMenu(Player p, Runnable open) {
        menus.remove(p.getDbID());
        try { p.hideRadialMenu(false); } catch (Throwable t) { /* ignorieren */ }
        mainQueue.add(() -> {
            synchronized (lock) {
                if (p.isConnected()) open.run();
            }
        });
    }

    /** Verwaltungsfenster oeffnen (wie /music); eine alte Sitzung wird geschlossen. */
    private Session openSession(Player p) {
        Session old = sessions.get(p.getDbID());
        if (old != null) closeSession(old);
        Session s = new Session(p);
        sessions.put(p.getDbID(), s);
        p.setMouseCursorVisible(true);
        return s;
    }

    @EventMethod
    public void onInteract(PlayerGameObjectInteractionEvent e) {
        GameObject go = e.getGameObject();
        if (go == null) return;
        synchronized (lock) {
            Integer sid = objToStation.get(go.getID());
            if (sid == null) return;
            Station st = stations.get(sid);
            if (st == null) return;
            Player p = e.getPlayer();
            lastInteractEvent.put(p.getDbID(), System.currentTimeMillis());
            pendingKey.remove(p.getDbID());
            onStationInteract(p, st);
        }
    }

    @EventMethod
    public void onKey(PlayerKeyEvent event) {
        Player p = event.getPlayer();
        Key key = event.getKey();
        synchronized (lock) {
            if (key == Key.Escape) {
                // ESC wie "X": offenes Fenster schliessen (Bestaetigung: ablehnen wie dort das X)
                Session s = sessions.get(p.getDbID());
                if (event.isPressed() && s != null && s.panel != null) {
                    // ESC fuer das Spiel noch kurz gesperrt lassen: das Spiel reagiert offenbar erst beim Loslassen
                    // der Taste. Freigabe erst nach dem Loslassen (bzw. spaetestens nach 1,5 s).
                    s.keepEscBlocked = true;
                    escRelease.put(p.getDbID(), System.currentTimeMillis() + 1500);
                    if (s.mode == Mode.CONSENT) declineConsent(s);
                    else closeSession(s);
                } else if (!event.isPressed() && escRelease.containsKey(p.getDbID())) {
                    escRelease.put(p.getDbID(), System.currentTimeMillis() + 150);
                }
                return;
            }
            if (key == Key.F) {
                Session ts = sessions.get(p.getDbID());
                if (ts != null && ts.mode == Mode.RADIO_ADD) return;          // beim Eintippen der Senderadresse kein F-Ersatzweg
                if (event.isPressed() && keyFallback) {
                    pendingKey.put(p.getDbID(), System.currentTimeMillis());   // kurz warten: kommt das Interaktions-Ereignis, gilt das
                }
                return;
            }
            Session s = sessions.get(p.getDbID());
            if (s == null || s.mode != Mode.EDIT || s.draft == null || !isMoveKey(key)) return;
            if (event.isPressed()) {
                s.held.add(key);
                s.pressedAt.put(key, System.currentTimeMillis());
                move(s, key);
            } else {
                s.held.remove(key);
                s.pressedAt.remove(key);
            }
        }
    }

    @EventMethod
    public void onUIClick(PlayerUIElementClickEvent event) {
        Session s = sessions.get(event.getPlayer().getDbID());
        if (s == null) return;
        int eid = event.getUIElement().getID();
        Runnable action = s.actions.get(eid);
        java.util.function.Consumer<PlayerUIElementClickEvent> ev = s.evActions.get(eid);
        if (action == null && ev == null) return;
        synchronized (lock) {
            if (s.mode == Mode.ADMIN || s.mode == Mode.RADIO_ADD || s.mode == Mode.MP3_OK) {   // nur Admins
                if (!s.player.isAdmin()) {
                    closeSession(s);
                    return;
                }
            } else if (s.mode == Mode.PLAYER || s.mode == Mode.RADIO) {   // Player-Fenster: wer die Anlage bedienen darf (auch Besucher)
                if (playerStation(s) == null) {
                    closeSession(s);
                    return;
                }
            } else if (s.mode == Mode.LIGHT) {                    // Licht: "Fuer mich" darf jeder, die Anlage nur wer sie bedienen darf
                if (stations.get(s.stationId) == null) {
                    closeSession(s);
                    return;
                }
            } else if (s.mode == Mode.LINK) {
                Station ls = stations.get(s.stationId);
                if (ls == null || !canControl(s.player, ls)) {
                    closeSession(s);
                    return;
                }
            } else if (s.mode == Mode.MANAGE) {                   // Verwaltung: Besitzer und Admins
                Station ms = stations.get(s.stationId);
                if (ms == null || !isOwnerOrAdmin(s.player, ms)) {
                    closeSession(s);
                    return;
                }
            } else if (s.mode != Mode.CONSENT && s.mode != Mode.RADIO_ACK && s.mode != Mode.ME && !canUse(s.player)) {   // Bestaetigen duerfen alle
                closeSession(s);
                return;
            }
            try {
                if (ev != null) ev.accept(event);
                else action.run();
            } catch (Throwable t) {
                log("Fehler in der Oberflaeche: " + t);
            }
        }
    }

    /** Sucht die Anlage, zu der ein Sound eines Spielers gehoert (null = nicht von uns oder schon ersetzt). */
    private Station stationOfSound(int playerId, int soundId) {
        for (Station st : stations.values()) {
            Sound s = st.sounds.get(playerId);
            if (s != null && s.getID() == soundId) return st;
        }
        return null;
    }

    /**
     * Der Titel laeuft beim Spieler tatsaechlich (Datei geladen). Liefert die exakte Laenge und die Startposition:
     * Laenge uebernehmen, Ton an die Uhr der Anlage angleichen (Nachzuegler, langsames Laden).
     */
    @EventMethod
    public void onSoundStart(PlayerSoundStartEvent event) {
        if (event.isGameSound()) return;
        int id = event.getPlayer().getDbID();
        synchronized (lock) {
            Station st = stationOfSound(id, event.getSoundID());
            if (st == null) return;
            Sound s = st.sounds.get(id);
            soundStarted.add(s.getID());
            Library.Track t = lib.tracks.get(st.soundTrack.get(id));
            if (t == null) return;
            if (t.key.equals(st.failedTrack)) st.failedTrack = null;
            long now = System.currentTimeMillis();
            long d = Math.round(event.getDuration() * 1000.0);
            if (!isHorn(st) && d > 1000 && (!t.confirmed || Math.abs(d - t.durationMs) > 250)) {
                if (Math.abs(d - t.durationMs) > 250) log("Laenge von \"" + t.title + "\" korrigiert: "
                        + Mp3Info.format(t.durationMs) + " -> " + Mp3Info.format(d));
                lib.confirmDuration(t, d);
                durationsDirty = true;
                st.progressSent = -1;
                st.progressRunning = false;
                syncPlayers(st);
            }
            if (!st.playing || now < st.holdUntil || now < st.gapUntil) return;
            long want = st.position(now);
            long have = Math.round(event.getStartPosition() * 1000.0);
            if (Math.abs(want - have) > SYNC_TOLERANCE_MS && want < t.durationMs - 2000) {
                try {
                    s.setTimelinePosition(want / 1000f, false);
                } catch (Throwable x) {
                    log("Abspielposition konnte nicht nachgestellt werden: " + x);
                }
            }
        }
    }

    /** Titel beim Spieler zu Ende: defekte Datei ueberspringen, natuerliches Ende fuer einen sauberen Uebergang nutzen. */
    @EventMethod
    public void onSoundEnd(PlayerSoundEndEvent event) {
        if (event.isGameSound()) return;
        int id = event.getPlayer().getDbID();
        synchronized (lock) {
            Station st = stationOfSound(id, event.getSoundID());
            if (st == null) return;
            soundStarted.remove(event.getSoundID());
            String key = st.soundTrack.get(id);
            if (Radio.isRadio(key)) {                              // Stream beim Spieler abgebrochen / nicht erreichbar
                stopSound(st, id);
                st.radioRetry.put(id, System.currentTimeMillis() + 10000);   // in 10 s erneut versuchen
                if (event.getReason() == PlayerSoundEndEvent.Reason.Failed && !key.equals(st.failedTrack)) {
                    st.failedTrack = key;
                    log("Anlage #" + st.id + ": Internetradio konnte bei " + event.getPlayer().getName() + " nicht abgespielt werden.");
                }
                return;
            }
            Library.Track t = lib.tracks.get(key);
            if (t == null || !st.playing || !key.equals(st.trackKey)) return;
            long now = System.currentTimeMillis();
            switch (event.getReason()) {
                case Failed:
                    if (!key.equals(st.failedTrack)) {
                        st.failedTrack = key;
                        log("Anlage #" + st.id + ": \"" + t.title + "\" konnte bei " + event.getPlayer().getName()
                                + " nicht abgespielt werden (Datei defekt oder nicht unterstuetzt) - naechster Titel.");
                        advance(st, 1, true);
                        syncPlayers(st);
                    }
                    break;
                case Finished: {
                    // Lied beim Spieler ganz gespielt, die Uhr der Anlage ist kurz davor: Ende gleich ausloesen
                    long left = t.durationMs - st.position(now);
                    if (left > 0 && left < 3000) {
                        st.elapsedMs = t.durationMs;
                        if (st.runningSince >= 0) st.runningSince = now;
                    }
                    break;
                }
                default:
                    break;
            }
        }
    }

    @EventMethod
    public void onDisconnect(PlayerDisconnectEvent event) {
        int id = event.getPlayer().getDbID();
        synchronized (lock) {
            Session s = sessions.get(id);
            if (s != null) closeSession(s);
            menus.remove(id);
            musicOff.remove(id);
            swNotified.remove(id);
            radioAsked.remove(id);
            heldAsked.remove(id);
            guards.remove(id);
            pendingKey.remove(id);
            lastInteractEvent.remove(id);
            for (Station st : stations.values()) {
                ModelRuntime.Parts pr = st.parts.remove(id);
                if (pr != null) forget(pr);
                st.viewers.remove(id);
                st.listeners.remove(id);
                Sound gone = st.sounds.remove(id);
                if (gone != null) soundStarted.remove(gone.getID());
                st.soundTrack.remove(id);
                st.animNear.remove(id);
            }
        }
    }

    // ------------------------------------------------------------------ Rechte / Sprache

    private boolean canUse(Player p) {
        return p.isAdmin() || allowAll || allowed.containsKey(p.getUID());
    }

    private boolean isOwnerOrAdmin(Player p, Station st) {
        return p.isAdmin() || p.getUID().equals(st.ownerUid);
    }

    private boolean canControl(Player p, Station st) {
        return isOwnerOrAdmin(p, st) || st.shared;
    }

    private int countOwned(String uid) {
        int n = 0;
        for (Station st : stations.values()) if (uid.equals(st.ownerUid)) n++;
        return n;
    }

    boolean isEnglish(Player p) {
        String o = langs.get(p.getUID());
        if (o != null) return "en".equals(o);
        try {
            return !"de".equalsIgnoreCase(p.getLanguage());
        } catch (Throwable t) {
            return false;
        }
    }

    String L(Player p, String de, String en) {
        return isEnglish(p) ? en : de;
    }

    String L(Session s, String de, String en) {
        return L(s.player, de, en);
    }

    private String modeName(Player p, int mode) {
        switch (mode) {
            case Station.MODE_ONE_LOOP: return L(p, "Song endlos", "Repeat song");
            case Station.MODE_ONCE: return L(p, "Playlist einmal", "Playlist once");
            case Station.MODE_SONG_ONCE: return L(p, "Song einmal", "Song once");
            case Station.MODE_SHUFFLE: return L(p, "Zufall", "Shuffle");
            default: return L(p, "Playlist endlos", "Repeat playlist");
        }
    }

    /** "Titel – Interpret" (ohne Interpret nur der Titel). */
    static String full(Library.Track t) {
        return t.artist == null || t.artist.isEmpty() ? t.title : t.title + " – " + t.artist;
    }

    private String modelLabel(Player p, String model) {
        if (model.startsWith("Strahler")) return isEnglish(p) ? "Spotlight" : "Strahler";      // Bauformen Boden, Wand, Decke: ein Geraet
        if (!isEnglish(p)) return model;
        switch (model) {
            case "Stereoanlage": return "Stereo system";
            case "Stereoanlage alt": return "Vintage stereo";
            case "PA-Anlage": return "PA system";
            case "Lautsprecher klein": return "Small speakers";
            case "Radio alt": return "Vintage radio";
            case "Wanddisplay": return "Wall display";
            case "Schalttafel": return "Switch panel";
            case "Jukebox": return "Jukebox";
            case "Lautsprecher": return "Speaker";
            case "Trichterlautsprecher": return "Horn speaker";
            case "Spieluhr": return "Music box";
            case "Discokugel": return "Disco ball";
            case "Leuchtkugel": return "Glow ball";
            case "Orgel": return "Organ";
            case "Orgel Holz": return "Organ (wood)";
            default: return model;
        }
    }

    // ------------------------------------------------------------------ Takt: jede Sekunde

    private void tick() {
        synchronized (lock) {
            long now = System.currentTimeMillis();
            Player[] players = Server.getAllPlayers();
            Set<Integer> hearing = new HashSet<>();
            autoLinkSpots();
            pollRadioTitles(now);
            for (Station st : new ArrayList<>(stations.values())) {
                try {
                    tickStation(st, players, now, hearing);
                } catch (Throwable t) {
                    if (!st.errorLogged) {
                        st.errorLogged = true;
                        log("Fehler bei Anlage #" + st.id + ": " + t);
                    }
                }
            }
            // Spielmusik: aus, solange man eine laufende Anlage hoert
            for (Player p : players) {
                int id = p.getDbID();
                boolean want = stopGameMusic && hearing.contains(id);
                try {
                    if (want && musicOff.add(id)) {
                        p.disableGameMusic();
                    } else if (!want && musicOff.remove(id)) {
                        p.enableGameMusic();
                    }
                    musicGuard(p, id, want);
                } catch (Throwable t) {
                    // Spieler evtl. gerade getrennt
                }
            }
            for (Session x : new ArrayList<>(sessions.values())) {
                try {
                    if (x.mode == Mode.PLAYER) updatePlayer(x);
                    else updateMini(x);
                } catch (Throwable t) {
                    log("Player-Fenster: " + t);
                }
            }
            if (now - lastHousekeeping > 60_000L) {
                lastHousekeeping = now;
                Set<String> inUse = new HashSet<>();
                for (Station st : stations.values()) {
                    for (String k : st.soundTrack.values()) {
                        inUse.add(k);
                        Library.Track hv = lib.hornVariants.get(k);
                        if (hv != null) inUse.add(hv.key);
                    }
                }
                lib.housekeeping(inUse);
                displayHousekeeping(now);
            }
            if (now - lastSave > 30_000L) {     // Wiedergabeposition gelegentlich sichern
                lastSave = now;
                for (Station st : stations.values()) if (st.playing) saveStation(st);
            }
            purgeLate(false);
        }
    }

    private void tickStation(Station st, Player[] players, long now, Set<Integer> hearing) {
        boolean was = ticking;
        ticking = true;
        try {
            tickStation0(st, players, now, hearing);
        } finally {
            ticking = was;
        }
    }

    private void tickStation0(Station st, Player[] players, long now, Set<Integer> hearing) {
        ModelRuntime.Def def = models.def(st.model);
        if (def == null) return;
        Vector3f c = ModelRuntime.world(st, def.data.centre());
        Map<Integer, Player> byId = new HashMap<>();
        Set<Integer> wantView = new HashSet<>(), wantHear = new HashSet<>(), wantKeep = new HashSet<>(), wantAnim = new HashSet<>();
        for (Player p : players) {
            int id = p.getDbID();
            byId.put(id, p);
            Vector3f pp = p.getPosition();
            float dx = pp.x - c.x, dy = pp.y - c.y, dz = pp.z - c.z;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d <= viewRange + (st.viewers.contains(id) ? 10f : 0f) && st.editingBy != id) wantView.add(id);
            if (st.playing && d <= fadeEnd(st) + HYST) wantHear.add(id);
            if (st.playing && d <= fadeEnd(st) + keepRange + (st.listeners.contains(id) ? HYST : 0f)) wantKeep.add(id);
            if (d <= animRange + (st.animNear.contains(id) ? HYST : 0f)) wantAnim.add(id);
        }
        // Objekte zeigen / entfernen
        for (Integer id : wantView) {
            if (!st.viewers.contains(id)) {
                Player p = byId.get(id);
                try {
                    ModelRuntime.Parts pr = models.build(st, def);
                    for (GameObject go : pr.roots()) p.addGameObject(go);
                    remember(st, pr);
                    st.parts.put(id, pr);
                    st.viewers.add(id);
                    log("Anlage #" + st.id + " (" + st.model + "): Objekte an " + p.getName() + " gesendet.");
                } catch (Throwable t) {
                    if (!st.addErrorLogged) {
                        st.addErrorLogged = true;
                        log("Anlage #" + st.id + ": Objekte konnten nicht gesendet werden an " + p.getName() + ": " + t);
                    }
                }
            }
        }
        for (Integer id : new ArrayList<>(st.viewers)) {
            if (!wantView.contains(id)) {
                ModelRuntime.Parts pr = st.parts.remove(id);
                Player p = byId.get(id);
                if (pr != null) {
                    if (p != null) removeObjects(p, pr);
                    forget(pr);
                }
                st.viewers.remove(id);
                st.animNear.remove(id);
                if (p != null) log("Anlage #" + st.id + ": Objekte bei " + p.getName() + " entfernt.");
            }
        }
        // Wer neu in Animationsreichweite kommt, bekommt den aktuellen Stand sofort
        for (Integer id : wantAnim) {
            if (!st.animNear.contains(id)) {
                ModelRuntime.Parts pr = st.parts.get(id);
                if (pr != null) {
                    models.pose(st, def, pr);
                    st.progressSent = -1;              // laufenden Fortschrittspunkt neu anstossen
                }
            }
        }
        st.animNear.clear();
        st.animNear.addAll(wantAnim);
        st.animNear.retainAll(st.viewers);

        // Gekoppelte Discokugel: kein eigener Ton, uebernimmt Titel und Zustand der anderen Anlage
        if (st.linkedTo >= 0) {
            Station src = stations.get(st.linkedTo);
            if (src == null || src == st) {
                log("Anlage #" + st.id + ": gekoppelte Anlage #" + st.linkedTo + " gibt es nicht mehr - Kopplung geloest.");
                st.linkedTo = -1;
                st.playing = false;
                st.runningSince = -1;
                saveStation(st);
            } else {
                stopAllSounds(st);
                st.listeners.clear();
                st.listeners.addAll(wantAnim);       // kein eigener Ton; "Zuhoerer" = wer nah genug ist (Drehung, Animationen)
                st.playing = src.playing;
                st.trackKey = src.trackKey;
                st.holdUntil = src.holdUntil;
                st.gapUntil = src.gapUntil;
                st.elapsedMs = src.position(now);
                st.runningSince = -1;
                return;
            }
        }
        // Zeitachse: laeuft nur, wenn jemand zuhoert
        st.listeners.clear();
        st.listeners.addAll(wantKeep);       // Sound laeuft (ausserhalb des Radius unhoerbar) weiter, solange man nicht weit weg ist
        Station sw = serverWide();
        if (sw == st) {                      // serverweit: alle Spieler auf dem Server hoeren zu (ohne Entfernung)
            for (Player p : players) st.listeners.add(p.getDbID());
        }
        boolean hold = st.playing && (now < st.holdUntil || now < st.gapUntil);   // Plattenwechsel bzw. Pause zwischen Titeln
        if (st.playing) {
            Library.Track t = currentTrack(st);
            if (t == null) {
                stop(st);
            } else {
                if (st.listeners.isEmpty() || hold) {
                    st.freeze(now);
                } else if (st.runningSince < 0) {
                    st.runningSince = now;
                }
                if (t.url == null && st.position(now) >= t.durationMs - 150) {
                    // Der Ton beim Spieler hinkt der Uhr hinterher (Laden/Puffern). Nicht abschneiden, sondern
                    // ausblenden; der naechste Titel startet erst danach.
                    fadeOutSounds(st, now);
                    boolean exact = t.confirmed;
                    advance(st, 1, true);
                    if (st.playing) st.gapUntil = now + (exact ? GAP_EXACT_MS : FADE_MS);
                }
            }
        }
        // Sounds je Spieler. hold neu pruefen: advance() kann eben einen Plattenwechsel gestartet haben,
        // dann darf das naechste Lied noch nicht anlaufen (sonst kurz an, wieder aus, dann erst richtig).
        hold = st.playing && (now < st.holdUntil || now < st.gapUntil);
        Library.Track t = st.playing && !hold ? currentTrack(st) : null;
        if (t != null && t.url == null && !mp3Approved()) t = null;          // MP3: erst nach der Freigabe durch den Admin
        if (sw != null && sw != st) t = null;                                // serverweites Radio: alle anderen Anlagen verstummen
        for (Integer id : new ArrayList<>(st.sounds.keySet())) {
            Player sp = byId.get(id);
            if (t == null || !st.listeners.contains(id) || !t.key.equals(st.soundTrack.get(id))
                    || (t.url != null && sp != null && radioOff.contains(sp.getUID()))) {
                stopSound(st, id);
            }
        }
        if (t != null) {
            for (Integer id : st.listeners) {
                Player p = byId.get(id);
                if (p == null || st.sounds.containsKey(id)) continue;
                if (t.url != null) {
                    if (radioOff.contains(p.getUID())) continue;               // Radio fuer sich abgeschaltet
                    Long ra = st.radioRetry.get(id);
                    if (ra != null && now < ra) continue;                     // Stream abgebrochen: kurz warten
                    if (!radioSeen.contains(p.getUID())) {                    // erst nach dem bestaetigten Hinweis (IP-Adresse)
                        askRadio(p, t);
                        continue;
                    }
                }
                startSound(st, p, t, now);
            }
            lib.touch(t.key);
        }
        if (st.playing) hearing.addAll(wantHear);
        // Antenne: draussen, solange Musik laeuft; sonst nach kurzer Zeit wieder einfahren
        if (st.playing && !st.antennaOut) setAntenna(st, def, true);
        else if (st.antennaOut && !st.playing && now > st.antennaUntil) setAntenna(st, def, false);
    }

    private void remember(Station st, ModelRuntime.Parts pr) {
        for (GameObject go : pr.all()) objToStation.put(go.getID(), st.id);
    }

    private void forget(ModelRuntime.Parts pr) {
        for (GameObject go : pr.all()) objToStation.remove(go.getID());
    }

    private void removeObjects(Player p, ModelRuntime.Parts pr) {
        for (GameObject go : pr.roots()) {
            try {
                p.removeGameObject(go);
            } catch (Throwable e) {
                // ignorieren
            }
        }
    }

    private void removeAllObjects(Station st) {
        for (Map.Entry<Integer, ModelRuntime.Parts> e : st.parts.entrySet()) {
            Player p = Server.getPlayerByDbID(e.getKey());   // Schluessel ist die DB-ID (getPlayer erwartet die Sitzungs-ID!)
            if (p != null) removeObjects(p, e.getValue());
            forget(e.getValue());
        }
        st.parts.clear();
        st.viewers.clear();
        st.animNear.clear();
    }

    // ------------------------------------------------------------------ Wiedergabe

    /** Titel der Playlist dieser Anlage (unbekannte/geloeschte Playlist = alle Titel). */
    private List<Library.Track> tracksOf(Station st) {
        return lib.playlist(st.playlist);
    }

    private String playlistName(Player p, Station st) {
        return st.playlist == null || st.playlist.isEmpty() || !lib.playlists.containsKey(st.playlist)
                ? L(p, "Alle Titel", "All tracks") : st.playlist;
    }

    private Library.Track currentTrack(Station st) {
        if (Radio.isRadio(st.trackKey)) {
            Radio.Sender rs = radios.byKey(st.trackKey);
            if (rs != null) return radios.track(rs);
            st.trackKey = "";                         // Sender wurde entfernt: zurueck zur Musik
        }
        List<Library.Track> l = tracksOf(st);
        Library.Track cur = lib.tracks.get(st.trackKey);
        if (cur != null) return cur;                 // laeuft weiter, auch wenn er nicht (mehr) in der Playlist steht
        if (l.isEmpty()) return null;
        st.trackKey = l.get(0).key;
        st.elapsedMs = 0;
        return l.get(0);
    }

    private void startSound(Station st, Player p, Library.Track t, long now) {
        ModelRuntime.Def def = models.def(st.model);
        if (def == null) return;
        try {
            SoundAsset a = lib.asset(isHorn(st) ? lib.hornOf(t) : t);    // Trichter: blecherne Kopie, wenn vorhanden
            Vector3f pos = ModelRuntime.world(st, def.data.centre());
            Sound s = st.id == serverWideId ? p.playSound(a, false, st.volume, 1f, (Vector3f) null)   // serverweit: ueberall hoerbar
                    : p.playSound(a, false, st.volume, 1f, fullUntil(st), fadeEnd(st), pos);
            if (s == null) return;
            long ms = st.position(now);
            if (t.url == null && ms > 500) {
                // Einstieg mitten im Titel: Position gleich setzen (gilt ab Spiel 0.9.4.5 schon vor dem Laden);
                // die Startmeldung des Clients korrigiert danach die Ladezeit. Ersatzweg fuer aeltere Clients:
                try {
                    s.setTimelinePosition(ms / 1000f, false);
                } catch (Throwable x) {
                    // ignorieren
                }
                pendingSeek.add(new Object[] { st, p.getDbID(), s, now + (long) (seekDelay * 1000) });
            }
            if (stopGameMusic) s.setGameMusicFade(1f);
            st.sounds.put(p.getDbID(), s);
            st.soundTrack.put(p.getDbID(), t.key);
        } catch (Throwable e) {
            if (!st.soundErrorLogged) {
                st.soundErrorLogged = true;
                log("Anlage #" + st.id + ": Titel \"" + t.title + "\" konnte nicht abgespielt werden: " + e);
            }
        }
    }

    private static boolean isHorn(Station st) {
        return "Trichterlautsprecher".equals(st.model);
    }

    /** An eine Stelle im Titel springen (Klick auf den Fortschrittsbalken). */
    private void seek(Station st, long ms) {
        Library.Track t = currentTrack(st);
        if (t == null || t.url != null) return;                    // Radio: live, kein Springen
        long now = System.currentTimeMillis();
        if (now < st.holdUntil) return;                            // Jukebox wechselt gerade die Platte
        ms = Math.max(0, Math.min(ms, t.durationMs - 1500));
        st.elapsedMs = ms;
        st.runningSince = st.playing && st.runningSince >= 0 ? now : -1;
        for (Map.Entry<Integer, Sound> e : st.sounds.entrySet()) {
            try {
                e.getValue().setTimelinePosition(ms / 1000f, false);
            } catch (Throwable x) {
                // ignorieren
            }
            pendingSeek.add(new Object[] { st, e.getKey(), e.getValue(), now + 400 });   // nochmal setzen (sicher ist sicher)
        }
        st.progressSent = -1;
        st.progressRunning = false;
        saveStation(st);
    }

    private void stopSound(Station st, int id) {
        Sound s = st.sounds.remove(id);
        st.soundTrack.remove(id);
        if (s != null) {
            soundStarted.remove(s.getID());
            try {
                s.stop(false);
            } catch (Throwable e) {
                // Spieler evtl. getrennt
            }
        }
    }

    private void stopAllSounds(Station st) {
        for (Integer id : new ArrayList<>(st.sounds.keySet())) stopSound(st, id);
    }

    /** Fade-Out am Liedende (ms). */
    static final long FADE_MS = 4000;

    /** Laufende Sounds nicht stoppen, sondern ausblenden (sie gehoeren dann nicht mehr zum aktuellen Titel). */
    private void fadeOutSounds(Station st, long now) {
        for (Sound snd : st.sounds.values()) st.fading.add(new Object[] { snd, st.volume, now, st.volume });
        st.sounds.clear();
        st.soundTrack.clear();
    }

    /** Lautstaerke der ausblendenden Sounds senken (nur bei spuerbarer Aenderung senden), am Ende stoppen. */
    private void processFading(Station st, long now) {
        for (java.util.Iterator<Object[]> it = st.fading.iterator(); it.hasNext();) {
            Object[] f = it.next();
            Sound snd = (Sound) f[0];
            float frac = (now - (Long) f[2]) / (float) FADE_MS;
            try {
                if (frac >= 1f) {
                    snd.stop(false);
                    it.remove();
                    continue;
                }
                float v = (Float) f[1] * (1f - frac) * (1f - frac);
                if (Math.abs(v - (Float) f[3]) >= 0.06f) {
                    snd.setVolume(v);
                    f[3] = v;
                }
            } catch (Throwable e) {
                it.remove();                     // Spieler evtl. getrennt
            }
        }
    }

    /** Ausblenden sofort beenden (Stopp, Pause, Weiter, anderer Titel per Hand). */
    private void stopFading(Station st) {
        for (Object[] f : st.fading) {
            try {
                ((Sound) f[0]).stop(false);
            } catch (Throwable e) {
                // ignorieren
            }
        }
        st.fading.clear();
        st.gapUntil = 0;
    }

    private void play(Station st) {
        long now = System.currentTimeMillis();
        if (currentTrack(st) == null) return;
        if (!st.playing) {
            st.playing = true;
            st.runningSince = -1;          // der naechste Takt startet die Zeit, sobald jemand zuhoert
            startChange(st, now);          // Jukebox: erst die Platte auflegen
        }
        setArm(st, true);
        updateLights(st);
        saveStation(st);
        tickNow(st, now);
    }

    private void pause(Station st) {
        long now = System.currentTimeMillis();
        st.freeze(now);
        st.playing = false;
        stopAllSounds(st);
        cancelChange(st);
        setArm(st, false);
        updateLights(st);
        st.progressSent = -1;
        st.antennaUntil = 0;               // Antenne sofort einfahren
        ModelRuntime.Def def = models.def(st.model);
        if (def != null) setAntenna(st, def, false);
        saveStation(st);
    }

    private void stop(Station st) {
        st.gapUntil = 0;
        pause(st);
        st.elapsedMs = 0;
        st.progressSent = -1;
        saveStation(st);
    }

    /** Naechster (dir = 1) oder vorheriger (dir = -1) Titel. auto = Titel ist zu Ende gelaufen. */
    private void advance(Station st, int dir, boolean auto) {
        if (!auto) stopFading(st);
        if (Radio.isRadio(st.trackKey)) {                          // Internetradio: Zurueck/Weiter = vorheriger/naechster Sender
            List<Radio.Sender> rl = radios.list();
            if (rl.isEmpty() || auto) return;
            int ri = rl.indexOf(radios.byKey(st.trackKey));
            selectTrack(st, radios.track(rl.get(Math.floorMod(ri + dir, rl.size()))));
            return;
        }
        List<Library.Track> l = tracksOf(st);
        if (l.isEmpty()) {
            stop(st);
            return;
        }
        int i = -1;
        for (int k = 0; k < l.size(); k++) if (l.get(k).key.equals(st.trackKey)) i = k;
        if (auto && st.mode == Station.MODE_SONG_ONCE) {          // Song einmal: am Ende stehen bleiben
            stop(st);
            return;
        }
        if (st.mode == Station.MODE_SHUFFLE) {
            if (dir < 0) {                                         // Zufall + Zurueck: vorher gespielter Titel
                String prev = st.history.pollLast();
                Library.Track pt = prev == null ? null : lib.tracks.get(prev);
                if (pt != null) {
                    st.shuffleQueue.add(0, st.trackKey);
                    selectTrack(st, pt, false);
                    return;
                }
            }
            Library.Track nt = nextShuffle(st, l);
            if (nt != null) {
                selectTrack(st, nt);
                return;
            }
        }
        int ni;
        if (auto && st.mode == Station.MODE_ONE_LOOP) {
            ni = Math.max(0, i);
        } else if (i < 0) {
            ni = 0;                                                // Titel stammt aus einer anderen Playlist
        } else {
            ni = i + dir;
            if (ni >= l.size()) {
                if (auto && st.mode == Station.MODE_ONCE) {
                    st.trackKey = l.get(0).key;
                    stop(st);
                    return;
                }
                ni = 0;
            }
            if (ni < 0) ni = l.size() - 1;
        }
        selectTrack(st, l.get(ni));
    }

    /** Zufall: naechster Titel aus der vorbereiteten Reihenfolge (wird bei Bedarf neu gemischt). */
    private Library.Track nextShuffle(Station st, List<Library.Track> l) {
        fillShuffle(st, l);
        while (!st.shuffleQueue.isEmpty()) {
            Library.Track t = lib.tracks.get(st.shuffleQueue.remove(0));
            if (t != null && l.contains(t)) {
                fillShuffle(st, l);
                return t;
            }
        }
        return l.isEmpty() ? null : l.get(rnd.nextInt(l.size()));
    }

    /** Haelt immer mindestens 6 kommende Titel bereit (fuer den TV: "Up next"). */
    private void fillShuffle(Station st, List<Library.Track> l) {
        st.shuffleQueue.removeIf(k -> { Library.Track t = lib.tracks.get(k); return t == null || !l.contains(t); });
        if (l.size() <= 1) {
            if (st.shuffleQueue.isEmpty() && !l.isEmpty()) st.shuffleQueue.add(l.get(0).key);
            return;
        }
        while (st.shuffleQueue.size() < Math.min(6, l.size() * 2)) {
            List<Library.Track> bag = new ArrayList<>(l);
            java.util.Collections.shuffle(bag, rnd);
            String last = st.shuffleQueue.isEmpty() ? st.trackKey : st.shuffleQueue.get(st.shuffleQueue.size() - 1);
            if (bag.get(0).key.equals(last)) java.util.Collections.swap(bag, 0, bag.size() - 1);
            for (Library.Track t : bag) st.shuffleQueue.add(t.key);
        }
    }

    /** Die naechsten Titel (fuer Anzeigen), hoechstens n. */
    private List<Library.Track> upcoming(Station st, int n) {
        List<Library.Track> l = tracksOf(st);
        List<Library.Track> out = new ArrayList<>();
        if (l.isEmpty()) return out;
        if (st.mode == Station.MODE_SHUFFLE) {
            fillShuffle(st, l);
            for (String k : st.shuffleQueue) {
                Library.Track t = lib.tracks.get(k);
                if (t != null && out.size() < n) out.add(t);
            }
            return out;
        }
        if (st.mode == Station.MODE_ONE_LOOP || st.mode == Station.MODE_SONG_ONCE) return out;
        int i = -1;
        for (int k = 0; k < l.size(); k++) if (l.get(k).key.equals(st.trackKey)) i = k;
        for (int k = 1; k <= n && k < l.size() + (i < 0 ? 1 : 0); k++) {
            int j = i + k;
            if (j >= l.size()) {
                if (st.mode == Station.MODE_ONCE) break;
                j %= l.size();
            }
            out.add(l.get(j));
        }
        return out;
    }

    private void selectTrack(Station st, Library.Track t) {
        selectTrack(st, t, true);
    }

    private void selectTrack(Station st, Library.Track t, boolean remember) {
        long now = System.currentTimeMillis();
        if (remember && st.trackKey != null && !st.trackKey.isEmpty() && !st.trackKey.equals(t.key)) {
            st.history.addLast(st.trackKey);
            while (st.history.size() > 30) st.history.pollFirst();
        }
        st.trackKey = t.key;
        st.elapsedMs = 0;
        st.runningSince = st.playing && !st.listeners.isEmpty() ? now : -1;
        st.progressSent = -1;
        st.progressRunning = false;
        if (st.playing) startChange(st, now);     // Jukebox: Plattenwechsel, dann erst der Ton
        stopAllSounds(st);            // der naechste Takt startet den neuen Titel bei allen Zuhoerern
        saveStation(st);
        if (st.playing) tickNow(st, now);
    }

    /** Sofort die Sounds starten (nicht erst im naechsten Takt). */
    private void tickNow(Station st, long now) {
        if (ticking) return;               // laeuft schon (z. B. automatischer Titelwechsel im Takt)
        Set<Integer> hearing = new HashSet<>();
        tickStation(st, Server.getAllPlayers(), now, hearing);
    }

    private boolean ticking;

    /** Plattenwechsel starten (nur Modelle mit changeDelay, z. B. Jukebox). Der Ton wartet so lange. */
    private void startChange(Station st, long now) {
        ModelRuntime.Def def = models.def(st.model);
        if (def == null || def.data.changeDelay <= 0f) return;
        st.seqStart = now;
        st.seqDone.clear();
        float total = def.data.changeDelay;
        if (def.data.changer != null) total = Math.max(total, planChanger(st, def));
        st.holdUntil = now + (long) (total * 1000);
        st.runningSince = -1;
    }

    /**
     * Ablauf des Plattenwechslers planen: Arm hebt die Platte vom Teller, kippt sie hochkant, stellt sie in ihr Fach,
     * faehrt am Regal entlang zu einer zufaelligen anderen Platte, holt sie, kippt sie flach und legt sie auf.
     * Trick: In dem Moment, in dem die alte Platte im Fach steht, wird die Regalplatte dort sichtbar und die
     * bewegliche Platte springt unsichtbar in das neue Fach (die Regalplatte dort wird versteckt).
     * Gibt die Dauer in Sekunden zurueck.
     */
    private float planChanger(Station st, ModelRuntime.Def def) {
        ModelData.Changer ch = def.data.changer;
        ModelRuntime.initChanger(st, def);
        st.chSteps.clear();
        st.chGroups.clear();
        st.chDone = 0;
        int a = st.chSlot, n = ch.slotX.length;
        int b = n <= 1 ? a : (a + 1 + rnd.nextInt(n - 1)) % n;          // ein anderes Fach
        float[] jt = ch.joint;
        float zt = jt[2], ph = ch.carryY, f = ch.flip;
        float[] overT = { jt[0], ph, zt };
        float[] overA = { ch.slotX[a], ph, ch.slotZ }, inA = { ch.slotX[a], ch.slotY, ch.slotZ };
        float[] overB = { ch.slotX[b], ph, ch.slotZ }, inB = { ch.slotX[b], ch.slotY, ch.slotZ };
        armStep(st, ch, 0.7f, overT, 0f, 0.6f, true);
        armStep(st, ch, 1.3f, overA, f, 1.1f, true);
        armStep(st, ch, 2.4f, inA, f, 0.5f, true);
        chStep(st, ch.slotPrefix + a, 2.9f, new float[3], Float.NaN, 0f);              // alte Platte steht jetzt im Regal
        chStep(st, ch.slotPrefix + b, 2.9f, ch.hide, Float.NaN, 0f);                   // neue Platte: Regalplatte weg ...
        chStep(st, ch.record, 2.9f, sub(inB, jt), f, 0f);                              // ... bewegliche Platte an ihre Stelle
        chStep(st, "#slot", 2.9f, new float[] { b, 0, 0 }, Float.NaN, 0f);
        armStep(st, ch, 2.95f, overA, f, 0.45f, false);
        armStep(st, ch, 3.4f, overB, f, 0.8f, false);
        armStep(st, ch, 4.2f, inB, f, 0.45f, false);
        armStep(st, ch, 4.65f, overB, f, 0.5f, true);
        armStep(st, ch, 5.15f, overT, 0f, 1.1f, true);
        armStep(st, ch, 6.25f, jt.clone(), 0f, 0.55f, true);
        return 7.5f;
    }

    private static float[] sub(float[] p, float[] q) {
        return new float[] { p[0] - q[0], p[1] - q[1], p[2] - q[2] };
    }

    /** Arm (Gelenk) zu einem Punkt fahren; mit Platte, wenn sie mitfahren soll. */
    private void armStep(Station st, ModelData.Changer ch, float t, float[] joint, float flip, float dur, boolean withRecord) {
        float[] o = sub(joint, ch.joint);
        chStep(st, ch.head, t, o, flip, dur);
        chStep(st, ch.rod, t, o, Float.NaN, dur);
        chStep(st, ch.carriage, t, new float[] { o[0], 0, o[2] }, Float.NaN, dur);
        chStep(st, ch.beam, t, new float[] { 0, 0, o[2] }, Float.NaN, dur);
        if (withRecord) chStep(st, ch.record, t, o, flip, dur);
    }

    private void chStep(Station st, String group, float t, float[] off, float flip, float dur) {
        st.chSteps.add(new float[] { t, off[0], off[1], off[2], flip, dur });
        st.chGroups.add(group);
    }

    /** Faellige Schritte des Wechslers ausfuehren. */
    private void runChanger(Station st, ModelData md, float t) {
        while (st.chDone < st.chSteps.size() && t >= st.chSteps.get(st.chDone)[0]) {
            float[] sp = st.chSteps.get(st.chDone);
            String g = st.chGroups.get(st.chDone);
            st.chDone++;
            if ("#slot".equals(g)) {
                st.chSlot = (int) sp[1];
                continue;
            }
            st.chOffset.put(g, new float[] { sp[1], sp[2], sp[3] });
            if (!Float.isNaN(sp[4])) st.chFlip.put(g, sp[4]);
            ModelData.Anim a = md.anims.get(g);
            if (a != null) sendGroup(st, a, sp[5]);
        }
    }

    /** Wechsler in Ruhestellung: Platte auf dem Teller, Arm in Ruhe, nur das Fach der aufgelegten Platte leer. */
    private void resetChanger(Station st, ModelData md, float dur) {
        ModelData.Changer ch = md.changer;
        if (ch == null) return;
        st.chSteps.clear();
        st.chGroups.clear();
        st.chOffset.clear();
        st.chFlip.clear();
        if (st.chSlot >= 0) st.chOffset.put(ch.slotPrefix + st.chSlot, ch.hide.clone());
        for (ModelData.Anim a : md.anims.values()) {
            if (a.changer) sendGroup(st, a, dur);
            else if (a.group.startsWith(ch.slotPrefix)) sendGroup(st, a, 0f);
        }
    }

    /** Wechsel abbrechen (Pause/Stopp): Teile zurueck in die Ruhestellung. */
    private void cancelChange(Station st) {
        st.holdUntil = 0;
        if (st.seqStart < 0) return;
        st.seqStart = -1;
        st.seqOffset.clear();
        st.seqAngle.clear();
        ModelRuntime.Def def = models.def(st.model);
        if (def == null) return;
        for (ModelData.Anim a : def.data.anims.values()) {
            if (a.seq.length > 0) sendGroup(st, a, 0.6f);
        }
        resetChanger(st, def.data, 0.6f);
    }

    /**
     * Lautstaerke-Verlauf. Das Spiel blendet "linear-quadratisch" aus (minDistance = voll laut, maxDistance = still),
     * die Lautstaerke faellt also anfangs sehr schnell. Damit der Radius im Menue stimmt ("bis hier gut hoerbar"):
     * bis 60 % des Radius voll laut, am Radius noch etwa ein Drittel, still erst beim 1,5-fachen Radius.
     */
    static float fullUntil(Station st) {
        return Math.max(1f, st.radius * 0.6f);
    }

    static float fadeEnd(Station st) {
        return Math.max(fullUntil(st) + 1f, st.radius * 1.5f);
    }

    private void applyVolumeRadius(Station st) {
        for (Sound s : st.sounds.values()) {
            try {
                s.setVolume(st.volume);
                s.setMinMaxDistance(fullUntil(st), fadeEnd(st));
            } catch (Throwable e) {
                // ignorieren
            }
        }
        saveStation(st);
    }

    // ------------------------------------------------------------------ Takt: alle 0,1 s (Animationen, Warteschlangen, Editor)

    private void fast() {
        synchronized (lock) {
            long now = System.currentTimeMillis();
            Runnable r;
            while ((r = mainQueue.poll()) != null) {
                try {
                    r.run();
                } catch (Throwable t) {
                    log("Fehler: " + t);
                }
            }
            for (Map.Entry<Integer, Long> e : new ArrayList<>(escRelease.entrySet())) {
                if (now < e.getValue()) continue;
                escRelease.remove(e.getKey());
                Session open = sessions.get(e.getKey());
                if (open != null && open.panel != null) continue;          // inzwischen neues Fenster offen: gesperrt lassen
                Player p = Server.getPlayerByDbID(e.getKey());
                if (p != null) {
                    try { p.enableClientsideInput("Menu"); } catch (Throwable x) { /* ignorieren */ }
                }
            }
            // F-Taste (Ersatzweg): nur, wenn kein Interaktions-Ereignis kam
            for (Map.Entry<Integer, Long> e : new ArrayList<>(pendingKey.entrySet())) {
                if (now - e.getValue() < 250) continue;
                pendingKey.remove(e.getKey());
                Long ev = lastInteractEvent.get(e.getKey());
                if (ev != null && now - ev < 1000) continue;
                Player p = Server.getPlayerByDbID(e.getKey());   // Schluessel ist die DB-ID (getPlayer erwartet die Sitzungs-ID!)
                if (p == null) continue;
                Station st = lookedAt(p);
                if (st != null) onStationInteract(p, st);
            }
            for (Session s : new ArrayList<>(sessions.values())) {
                if (s.mode == Mode.EDIT && s.draft != null) holdTick(s, now);
            }
            if (durationsDirty && now - durationsSaved > 10000) {        // exakte Laengen gesammelt speichern
                durationsDirty = false;
                durationsSaved = now;
                lib.saveDurations();
            }
            for (Object[] ps : new ArrayList<>(pendingSeek)) {
                if ((Long) ps[3] > now) continue;
                pendingSeek.remove(ps);
                Station st = (Station) ps[0];
                Sound snd = (Sound) ps[2];
                if (st.sounds.get((Integer) ps[1]) != snd) continue;       // inzwischen gestoppt/ersetzt
                if (soundStarted.contains(snd.getID())) continue;         // Client hat den Start gemeldet: schon nachgestellt
                try {
                    snd.setTimelinePosition(st.position(now) / 1000f, false);
                } catch (Throwable t) {
                    log("Abspielposition konnte nicht gesetzt werden: " + t);
                }
            }
            for (Station st : new ArrayList<>(stations.values())) {
                if (!st.fading.isEmpty()) processFading(st, now);
                if (st.holdUntil > 0 && now >= st.holdUntil) {
                    st.holdUntil = 0;
                    tickNow(st, now);          // Plattenwechsel fertig: Ton starten
                }
                if (st.gapUntil > 0 && now >= st.gapUntil) {
                    st.gapUntil = 0;
                    tickNow(st, now);          // altes Lied ausgeblendet: naechsten Titel starten
                }
            }
            if (animations) {
                for (Station st : stations.values()) {
                    try {
                        animate(st, now);
                    } catch (Throwable t) {
                        if (!st.animErrorLogged) {
                            st.animErrorLogged = true;
                            log("Animationsfehler bei Anlage #" + st.id + ": " + t);
                        }
                    }
                }
            }
        }
    }

    /** Welche Anlage schaut der Spieler an? (Strahl aus Augenhoehe gegen die Kollisionsboxen) */
    private Station lookedAt(Player p) {
        Vector3f pos = p.getPosition();
        Vector3f dir = p.getViewDirection();
        float[] eye = { pos.x, pos.y + 1.6f, pos.z };
        float[] d = { dir.x, dir.y, dir.z };
        Station best = null;
        float bestT = interactDistance;
        for (Station st : stations.values()) {
            ModelRuntime.Def def = models.def(st.model);
            if (def == null) continue;
            float dx = st.x - eye[0], dz = st.z - eye[2];
            if (dx * dx + dz * dz > (interactDistance + 6f) * (interactDistance + 6f)) continue;
            // in Modellkoordinaten umrechnen
            float[] qi = ModelRuntime.yawQuat(-st.yaw);
            float[] o = ModelRuntime.rotate(qi, new float[] { eye[0] - st.x, eye[1] - st.y, eye[2] - st.z });
            float[] rd = ModelRuntime.rotate(qi, d);
            for (int k = 0; k < 3; k++) {
                o[k] /= st.scale;
            }
            for (float[] b : def.data.colliders) {
                float tHit = rayBox(o, rd, b);
                if (tHit >= 0 && tHit * st.scale < bestT) {
                    bestT = tHit * st.scale;
                    best = st;
                }
            }
        }
        if (best != null) return best;
        // Toleranz: Blick zeigt ungefaehr (bis 15 Grad) auf die Mitte einer nahen Anlage
        float bestAng = (float) Math.toRadians(15);
        float dl = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        for (Station st : stations.values()) {
            ModelRuntime.Def def = models.def(st.model);
            if (def == null) continue;
            Vector3f c = ModelRuntime.world(st, def.data.centre());
            float vx = c.x - eye[0], vy = c.y - eye[1], vz = c.z - eye[2];
            float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (vl > interactDistance + 1f || vl < 1e-3f) continue;
            float cos = (vx * d[0] + vy * d[1] + vz * d[2]) / (vl * dl);
            float ang = (float) Math.acos(Math.max(-1f, Math.min(1f, cos)));
            if (ang < bestAng) {
                bestAng = ang;
                best = st;
            }
        }
        return best;
    }

    private static float rayBox(float[] o, float[] d, float[] b) {
        float tmin = 0f, tmax = Float.MAX_VALUE;
        for (int k = 0; k < 3; k++) {
            float lo = b[k] - b[k + 3] / 2 - 0.05f, hi = b[k] + b[k + 3] / 2 + 0.05f;
            if (Math.abs(d[k]) < 1e-7f) {
                if (o[k] < lo || o[k] > hi) return -1f;
            } else {
                float t1 = (lo - o[k]) / d[k], t2 = (hi - o[k]) / d[k];
                if (t1 > t2) { float x = t1; t1 = t2; t2 = x; }
                tmin = Math.max(tmin, t1);
                tmax = Math.min(tmax, t2);
                if (tmin > tmax) return -1f;
            }
        }
        return tmin;
    }

    // ------------------------------------------------------------------ Animationen

    private void animate(Station st, long now) {
        ModelRuntime.Def def = models.def(st.model);
        if (def == null) return;
        ModelData md = def.data;
        boolean anyNear = !st.animNear.isEmpty();
        runChange(st, md, now);
        runProgress(st, md, now);
        updateLights(st);
        // Bewegungen (Teller, Balken, Membranen)
        long moveMs = (long) (animInterval * 1000);
        if (anyNear && now - st.lastMoveAnim >= moveMs) {
            float dt = st.lastMoveAnim == 0 ? animInterval : Math.min(1f, (now - st.lastMoveAnim) / 1000f);
            boolean rotatedThisTick = false;
            st.lastMoveAnim = now;
            boolean on = st.playing && !st.listeners.isEmpty();
            boolean pumpToggled = false;
            // Membranen/Tasten erst, wenn der Ton wirklich laeuft (nicht waehrend Plattenwechsel oder Titelpause)
            boolean sounding = on && now >= st.holdUntil && now >= st.gapUntil;
            if (on && st.onSince == 0) st.onSince = now;
            if (!on) st.onSince = 0;
            for (ModelData.Anim a : md.anims.values()) {
                if (a.lift != 0f) {                    // z. B. Ballerina: faehrt nach dem Oeffnen des Deckels hoch, bei Stopp wieder runter
                    boolean up = on && now - st.onSince >= (long) (a.liftDelay * 1000);
                    if (Boolean.TRUE.equals(st.partOn.get(a.group + "#lift")) != up) {
                        st.partOn.put(a.group + "#lift", up);
                        sendMove(st, def, a, up ? a.liftDuration : Math.min(1.0f, a.liftDuration));
                    }
                }
                switch (a.type) {
                    case "rotate":
                        if (on && !((a.seq.length > 0 || a.changer) && st.seqStart >= 0)) {
                            if (!rotatedThisTick) {      // alle drehenden Teile teilen sich die Drehzeit: nur einmal weiterzaehlen
                                st.rotTime += dt;
                                rotatedThisTick = true;
                            }
                            sendRotateAhead(st, def, a);
                        }
                        break;
                    case "hide": {                        // z. B. Kerzenflammen: nur sichtbar, solange Musik laeuft
                        boolean want = on;
                        if (Boolean.TRUE.equals(st.partOn.get(a.group)) != want) {
                            st.partOn.put(a.group, want);
                            sendMove(st, def, a, 0.05f);
                        }
                        break;
                    }
                    case "bar": {
                        Float old = st.barLevel.get(a.group);
                        float target;
                        if (on) {
                            int idx = 0;
                            try { idx = Integer.parseInt(a.group.replaceAll("\\D+", "")); } catch (NumberFormatException e) { /* 0 */ }
                            float base = Math.max(0.15f, 1f - idx / 18f);
                            target = Math.min(1f, (0.25f + rnd.nextFloat() * 0.75f) * base);
                            if (old != null) target = old * 0.35f + target * 0.65f;
                        } else {
                            target = 0.03f;
                            if (old != null && Math.abs(old - target) < 0.001f) break;
                        }
                        st.barLevel.put(a.group, target);
                        sendMove(st, def, a, animInterval * 1.05f);
                        break;
                    }
                    case "needle": {                      // VU-Zeiger: etwa 2x pro Sekunde ein neuer Ausschlag (Drehung, keine Log-Meldung)
                        Float old = st.barLevel.get(a.group);
                        if (on) {
                            Long nx = st.needleNext.get(a.group);
                            if (nx != null && now < nx) break;
                            float tgt = 0.35f + rnd.nextFloat() * 0.45f;           // meist im mittleren Bereich
                            if (rnd.nextFloat() < 0.15f) tgt = 0.85f + rnd.nextFloat() * 0.12f;   // ab und zu in den roten Bereich
                            if (old != null) tgt = old * 0.3f + tgt * 0.7f;
                            st.barLevel.put(a.group, tgt);
                            st.needleNext.put(a.group, now + 260 + rnd.nextInt(180));
                            sendRotate(st, def, a, 0.12f);   // flink wie ein echter VU-Zeiger
                        } else if (old != null && old > 0.001f) {
                            st.barLevel.put(a.group, 0f);                            // zurueck in die Ruhe
                            sendRotate(st, def, a, 0.4f);
                        }
                        break;
                    }
                    case "pump":
                        if (a.indep) {                    // Orgeltasten: jede Taste in ihrem eigenen Takt, nur bei Wechsel senden
                            boolean want = sounding && Math.sin((now / 1000.0 * a.rate + a.phase) * 2 * Math.PI) > 0.25;
                            if (Boolean.TRUE.equals(st.partOn.get(a.group)) != want) {
                                st.partOn.put(a.group, want);
                                sendMove(st, def, a, 0.08f);
                            }
                            break;
                        }
                        if (sounding || st.pumpOut) {
                            if (!pumpToggled) {
                                st.pumpOut = sounding && !st.pumpOut;
                                pumpToggled = true;
                            }
                            sendMove(st, def, a, animInterval * 0.9f);
                        }
                        break;
                    default:
                        break;
                }
            }
        }
        // Materialien (Pulsieren, Farbwechsel, Dauerlicht, Anzeigen); Materialien sind pro Anlage eigene Kopien
        long matMs = (long) (matAnimInterval * 1000);
        boolean matTick = now - st.lastMatAnim >= matMs;
        if (matTick) st.lastMatAnim = now;
        boolean on = st.playing && !st.listeners.isEmpty() && anyNear;
        for (ModelData.MatAnim a : md.matAnims.values()) {
            MaterialAsset m = st.ownMats.get(a.material);
            if (m == null) continue;
            if ("display".equals(a.type)) {
                updateDisplay(st, def, a, m, now, anyNear);
                continue;
            }
            if ("steady".equals(a.type)) {          // leuchtet gleichmaessig, solange die Anlage spielt
                if (a.colors.length > 0 && a.colors[0] != null && a.colors[0].length >= 3) {   // Leuchtpunkte (Leuchtkugel)
                    if (st.glowSync && st.playing) continue;                     // Farbe folgt den Lichtern: glowFollow
                    float v = st.playing ? a.max : a.min;
                    float[] c = glowRGB(st, a, def);
                    String key = Math.round(c[0] * 255) + "," + Math.round(c[1] * 255) + "," + Math.round(c[2] * 255) + "@" + v;
                    if (!key.equals(st.glowKeys.get(a.material))) {
                        m.setColor(c[0] * v, c[1] * v, c[2] * v, 1f);
                        m.applyChanges();
                        st.glowKeys.put(a.material, key);
                        st.matVal.put(a.material, v);
                    }
                    continue;
                }
                setLevel(st, a.material, m, st.playing ? a.max : a.min);
                continue;
            }
            if (!matTick) continue;
            if (!on) {
                setLevel(st, a.material, m, OFF_LEVEL);
                continue;
            }
            // Sparsam senden: jede Aenderung ist ein Netzwerkpaket an die Spieler (im Server-Log "REFRESH ASSET").
            boolean cycle = "colorcycle".equals(a.type) && a.colors.length > 0;
            boolean level = !cycle && a.period < matAnimInterval * 2.5f;     // schneller als der Takt: zufaellig wie ein Pegel
            boolean holdFade = cycle && a.hold > 0f;                         // halten + ueberblenden: sendet nur beim Ueberblenden
            long gap = holdFade ? matMs : (cycle || level) ? Math.max(matMs, 1000L) : matMs;   // sonst hoechstens 1x pro Sekunde
            Long sent = st.matSent.get(a.material);
            if (sent != null && now - sent < gap - 60) continue;
            float r, g, b;
            if (cycle) {
                // double rechnen: als float ist die Uhrzeit (ms seit 1970) nur auf Minuten genau -> Farbe blieb stehen
                int n = a.colors.length;
                int i;
                float f;
                if (holdFade) {
                    double step = a.hold + Math.max(0.1f, a.fade);
                    double x = now / 1000.0 / step + a.phase * n;          // Phase in ganzen Farben (Verlauf ueber die Abschnitte)
                    long ix = (long) Math.floor(x);
                    double local = (x - ix) * step;
                    i = (int) (ix % n);
                    double t = local < a.hold ? 0.0 : (local - a.hold) / Math.max(0.1f, a.fade);
                    f = (float) (t * t * (3 - 2 * t));                     // weich ein- und ausblenden
                } else {
                    float x = (float) (((now / 1000.0 / a.period + a.phase) % 1.0) * n);   // Phase: Farbverlauf ueber mehrere Abschnitte
                    i = (int) x;
                    f = x - i;
                }
                float[] c0 = a.colors[i % a.colors.length], c1 = a.colors[(i + 1) % a.colors.length];
                // Farbe bleibt 0..1 (wird als 8 Bit je Kanal uebertragen); die Helligkeit kommt aus colorIntensity (gain)
                r = c0[0] * (1 - f) + c1[0] * f;
                g = c0[1] * (1 - f) + c1[1] * f;
                b = c0[2] * (1 - f) + c1[2] * f;
            } else {
                float v;
                if (level) {                       // Pegel in 4 Stufen: oft bleibt die Stufe gleich -> nichts senden
                    v = a.min + (a.max - a.min) * Math.round(rnd.nextFloat() * 3f) / 3f;
                } else {
                    double ph = (now / 1000.0 / a.period + a.phase) * 2 * Math.PI;
                    v = (float) (a.min + (a.max - a.min) * (0.5 + 0.5 * Math.sin(ph)));
                }
                r = g = b = v;
            }
            float[] last = st.matCol.get(a.material);
            if (last != null && Math.max(Math.abs(last[0] - r), Math.max(Math.abs(last[1] - g), Math.abs(last[2] - b))) < 0.04f) continue;
            m.setColor(r, g, b, 1f);
            m.applyChanges();
            st.matCol.put(a.material, new float[] { r, g, b });
            st.matSent.put(a.material, now);
            st.matVal.put(a.material, -1f);        // beim Ausschalten sicher neu setzen
        }
    }

    static final float OFF_LEVEL = 0.35f;

    // ------------------------------------------------------------------ Discokugel: Takt und Lichtshow

    private final Map<String, Beat> beats = new java.util.concurrent.ConcurrentHashMap<>();
    private final Set<String> beatPending = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final java.util.concurrent.ExecutorService beatExec = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "Musik-Taktanalyse");
        th.setDaemon(true);
        th.setPriority(Thread.MIN_PRIORITY);
        return th;
    });
    /** Persoenliche Lichteinstellung je Spieler (UID): {Lichtstaerke 0-100, Blitzeffekte aus 0/1}. */
    private final Map<String, int[]> lightPrefs = new HashMap<>();
    /** Farbfolge fuer die mittlere Qualitaet (ein Licht wechselt die Farbe). */
    private static final float[][] DISCO_PALETTE = { { 1f, 0.1f, 0.1f }, { 0.1f, 1f, 0.15f }, { 0.2f, 0.35f, 1f },
            { 1f, 0.85f, 0.1f }, { 0.1f, 0.9f, 1f }, { 1f, 0.15f, 0.9f } };

    private File beatFile(Library.Track t) {
        String ck = t.key + "|" + t.file.length() + "|" + t.file.lastModified();
        return new File(new File(getPath(), "takt"), Integer.toHexString(ck.hashCode()) + "_" + t.file.getName().replaceAll("[^A-Za-z0-9._-]", "_") + ".txt");
    }

    /** Takt eines Titels (aus dem Speicher; sonst im Hintergrund analysieren und vorerst null). */
    Beat beatOf(Library.Track t) {
        if (t == null || t.file == null) return null;
        String ck = t.key + "|" + t.file.length() + "|" + t.file.lastModified();
        Beat b = beats.get(ck);
        if (b != null) return b;
        if (!beatPending.add(ck)) return null;
        final File src = t.file, dst = beatFile(t);
        beatExec.submit(() -> {
            try {
                Beat nb = Beat.load(dst);
                if (nb == null) {
                    nb = Beat.analyze(src);
                    nb.save(dst);
                    log("Takt von \"" + src.getName() + "\": " + Math.round(nb.bpm) + " BPM" + (nb.clear() ? "" : " (kein klarer Takt)"));
                }
                beats.put(ck, nb);
            } catch (Throwable e) {
                log("Takt von \"" + src.getName() + "\" nicht lesbar: " + e.getMessage());
            } finally {
                beatPending.remove(ck);
            }
        });
        return null;
    }

    int[] lightPref(Player p) {
        int[] v = lightPrefs.get(p.getUID());
        return v != null ? v : new int[] { 100, 0 };
    }

    private File lightPrefsFile() {
        return new File(getPath(), "licht_spieler.properties");
    }

    private void loadLightPrefs() {
        File f = lightPrefsFile();
        if (!f.isFile()) return;
        Properties p;
        try {
            p = read(f);
        } catch (IOException e) {
            log("licht_spieler.properties nicht lesbar: " + e);
            return;
        }
        for (String k : p.stringPropertyNames()) {
            try {
                String[] a = p.getProperty(k).split(",");
                lightPrefs.put(k, new int[] { clampI(Integer.parseInt(a[0].trim()), 0, 100), a.length > 1 && "1".equals(a[1].trim()) ? 1 : 0 });
            } catch (Exception e) {
                // ignorieren
            }
        }
    }

    void saveLightPrefs() {
        Properties p = new Properties();
        for (Map.Entry<String, int[]> e : lightPrefs.entrySet()) p.setProperty(e.getKey(), e.getValue()[0] + "," + e.getValue()[1]);
        store(p, lightPrefsFile(), "Persoenliche Lichteinstellungen (Lichtstaerke 0-100, Blitzeffekte aus 0/1) je Spieler-UID");
    }

    /** Woher kommen Titel und Takt? Gekoppelt: von der anderen Anlage, sonst von der Kugel selbst. */
    Station discoSource(Station st) {
        if (st.linkedTo < 0) return st;
        Station src = stations.get(st.linkedTo);
        return src != null ? src : st;
    }

    /** Lichtshow aller Discokugeln (alle 30 ms): Lichtwechsel auf dem Schlag, Helligkeit nach Lautstaerke. */
    private void discoTick() {
        synchronized (lock) {
            long now = System.currentTimeMillis();
            for (Station st : stations.values()) {
                if (st.parts.isEmpty()) continue;
                ModelRuntime.Def def = models.def(st.model);
                if (def == null || !(def.data.disco || def.data.spotlight)) continue;
                try {
                    discoStation(st, def, now);
                } catch (Throwable e) {
                    if (!st.addErrorLogged) {
                        st.addErrorLogged = true;
                        log("Discokugel #" + st.id + ": " + e);
                    }
                }
            }
        }
    }

    private void discoStation(Station st, ModelRuntime.Def def, long now) {
        Station src = discoSource(st);
        boolean on = src.playing && now >= src.holdUntil && now >= src.gapUntil;
        Library.Track t = on ? currentTrack(src) : null;
        if (t == null) on = false;
        Beat b = on ? beatOf(t) : null;
        long pos = on ? src.position(now) : 0;
        glowFollow(st, def, on, b, pos, now);
        int gk = 0, gn = 1;                                                    // Strahler: Platz in der Gruppe (Lauflicht, Farben)
        if (def.data.spotlight) {
            List<Station> g = spotGroup(src);
            gn = Math.max(1, g.size());
            gk = Math.max(0, g.indexOf(st));
        }
        for (Map.Entry<Integer, ModelRuntime.Parts> e : st.parts.entrySet()) {
            ModelRuntime.Parts pr = e.getValue();
            int nl = pr.lights.size();
            if (nl == 0) continue;
            Player p = Server.getPlayerByDbID(e.getKey());
            if (p == null) continue;
            int[] pref = lightPref(p);
            if (def.data.spotlight) spotSwing(st, def, pr, p, pref, on, b, pos, now, gk);
            int myLevel = canControl(p, st) ? 100 : pref[0];               // wer bedienen darf, stellt die Anlage selbst ein
            float base = def.data.lamps.get(0).intensity * lightIntensity * st.lightLevel / 100f * myLevel / 100f;
            if (st.lightQuality == 0) base *= 0.25f;                       // niedrig: nur sanftes Raumlicht (ohne Schatten)
            if (!on || base <= 0f) {
                for (int i = 0; i < nl; i++) discoSet(pr, i, 0f);
                pr.discoBeat = -2;
                continue;
            }
            boolean beatMode = st.lightMode == Station.LIGHT_BEAT || (st.lightMode == Station.LIGHT_AUTO && b != null && b.clear());
            if (pref[1] == 1 || b == null) beatMode = false;               // Blitzeffekte aus / Takt noch unbekannt
            int ping = 0;
            try {
                ping = Math.max(0, Math.min(400, p.getPing()));
            } catch (Throwable x) {
                // ohne Ping
            }
            long lead = ping / 2 + (st.lightShift && b != null && b.bpm > 0 ? Math.round(30000 / b.bpm) : 0);
            float loud = b != null ? b.loudAt(pos + lead) : 0.7f;
            if (beatMode) {
                int idx = Math.floorDiv(b.beatIndexAt(pos + lead), Math.max(1, st.lightEvery));   // nur jeder n-te Schlag
                if (idx == pr.discoBeat) continue;
                pr.discoBeat = idx;
                float hi = base * (0.55f + 0.6f * loud), lo = base * 0.08f;
                if (nl >= 3) {
                    int act = Math.floorMod(idx, 3);                        // je Schlag leuchtet eine Farbe auf
                    for (int i = 0; i < nl; i++) discoSet(pr, i, (i == act ? hi * 1.4f : lo) * lampGain(def, i));
                } else if (def.data.spotlight) {
                    discoColor(pr, Math.floorMod(st.colorMode == 1 ? idx + gk : idx, DISCO_PALETTE.length));
                    boolean lit = !st.chase || gn <= 1 || Math.floorMod(idx, gn) == gk;   // Lauflicht: einer nach dem anderen
                    discoSet(pr, 0, lit ? hi * 1.4f : base * 0.04f);
                } else {
                    discoColor(pr, Math.floorMod(idx, DISCO_PALETTE.length));
                    discoSet(pr, 0, hi * 1.4f);
                }
            } else {
                if (now < pr.discoNext) continue;                           // sanft: 4 Aenderungen je Sekunde
                pr.discoNext = now + 250;
                pr.discoBeat = -2;
                float v = base * (0.35f + 0.65f * loud);
                if (def.data.spotlight) {
                    int step = (int) (now / 3000);
                    discoColor(pr, Math.floorMod(st.colorMode == 1 ? step + gk : step, DISCO_PALETTE.length));
                    boolean lit = !st.chase || gn <= 1 || pref[1] == 1 || Math.floorMod((int) (now / 1000), gn) == gk;
                    discoSet(pr, 0, lit ? v : base * 0.04f);
                    continue;
                }
                for (int i = 0; i < nl; i++) discoSet(pr, i, v * lampGain(def, i));
                if (nl == 1) discoColor(pr, (int) ((now / 3000) % DISCO_PALETTE.length));   // langsames Farbwandern
            }
        }
    }

    /**
     * Strahler: Kopf hebt und senkt sich im Takt um die eingestellte Neigung. Je Schritt (Einstellung "Wechsel") nur EIN
     * Auftrag an den Spieler, das Spiel dreht selbst weich bis zum naechsten Schritt. gk = Platz in der Gruppe, dieselbe
     * Reihenfolge wie beim Lauflicht: gegenlaeufig / Welle bewegen die Strahler dadurch unterschiedlich.
     * Ohne klaren Takt (Radio, ruhige Titel) oder mit abgeschalteten Blitzeffekten: langsam, alle 2 Sekunden ein Schritt.
     */
    private void spotSwing(Station st, ModelRuntime.Def def, ModelRuntime.Parts pr, Player p, int[] pref, boolean on, Beat b,
            long pos, long now, int gk) {
        if (!on || st.swingMode == Station.SWING_OFF || !animations) {
            if (pr.swingStep != Long.MIN_VALUE) {                            // zurueck in die Grundneigung
                pr.swingStep = Long.MIN_VALUE;
                models.swing(st, def, pr, 0f, 0.8f);
            }
            return;
        }
        boolean beat = b != null && pref[1] == 0 && b.beatsMs.length > 1 && (st.lightMode == Station.LIGHT_BEAT || b.clear());
        long step;
        float dur;
        if (beat) {
            int every = Math.max(1, st.lightEvery);
            int ping = 0;
            try {
                ping = Math.max(0, Math.min(400, p.getPing()));
            } catch (Throwable x) {
                // ohne Ping
            }
            long at = pos + ping / 2 + (st.lightShift && b.bpm > 0 ? Math.round(30000 / b.bpm) : 0);
            step = Math.floorDiv(b.beatIndexAt(at), every);
            if (step == pr.swingStep) return;
            long next = (step + 1) * every;
            dur = next >= 0 && next < b.beatsMs.length ? (b.beatsMs[(int) next] - at) / 1000f : every * 60f / Math.max(40f, b.bpm);
        } else {
            step = 1_000_000_000L + now / 2000;
            if (step == pr.swingStep) return;
            dur = 2f;
        }
        pr.swingStep = step;
        float f;
        if (st.swingMode == Station.SWING_WAVE) {
            int k = (int) Math.floorMod(step - gk, 4L);                      // Welle: Mitte - oben - Mitte - unten, je Strahler versetzt
            f = k == 1 ? 1f : k == 3 ? -1f : 0f;
        } else {
            f = Math.floorMod(step + (st.swingMode == Station.SWING_COUNTER ? gk : 0), 2L) == 0 ? 1f : -1f;
        }
        models.swing(st, def, pr, f * st.swingDeg, Math.max(0.15f, Math.min(8f, dur * 0.95f)));
    }

    /** Material-Animation der Leuchtpunkte (Dauerlicht mit fester Farbe), oder null. */
    static ModelData.MatAnim glowAnim(ModelRuntime.Def def) {
        if (def == null) return null;
        for (ModelData.MatAnim a : def.data.matAnims.values())
            if ("steady".equals(a.type) && a.colors.length > 0 && a.colors[0] != null && a.colors[0].length >= 3) return a;
        return null;
    }

    /** Leuchtfarbe der Punkte: vom Spieler gewaehlt oder die Werksfarbe des Modells (0..1). */
    static float[] glowRGB(Station st, ModelData.MatAnim a, ModelRuntime.Def def) {
        if (st.glowColor >= 0 && a == glowAnim(def) && !def.data.spotlight)
            return new float[] { ((st.glowColor >> 16) & 255) / 255f, ((st.glowColor >> 8) & 255) / 255f, (st.glowColor & 255) / 255f };
        return a.colors[0];
    }

    /**
     * Leuchtpunkte mit "Farbwechsel mit den Lichtern": nehmen die Farbe des gerade aufleuchtenden Lichts an.
     * Ein Material je Anlage. Jede Aenderung ist ein Asset-Update (eine Zeile "REFRESH ASSET" im Log),
     * darum hoechstens etwa einmal pro Sekunde; im sanften Modus wandert die Farbe alle 3 Sekunden.
     */
    private void glowFollow(Station st, ModelRuntime.Def def, boolean on, Beat b, long pos, long now) {
        if (!st.glowSync || !on || def.data.lamps.isEmpty()) return;
        ModelData.MatAnim ga = glowAnim(def);
        MaterialAsset m = ga == null ? null : st.ownMats.get(ga.material);
        if (m == null) return;
        boolean beat = b != null && st.lightMode != Station.LIGHT_LOUD && (st.lightMode == Station.LIGHT_BEAT || b.clear());
        int nl = Math.min(3, def.data.lamps.size());
        int key;
        if (beat) {
            int idx = Math.floorDiv(b.beatIndexAt(pos), Math.max(1, st.lightEvery));   // derselbe Schlag wie bei den Lichtern
            key = Math.floorMod(idx, nl);
        } else {
            key = 100 + (int) Math.floorMod(now / 3000, (long) nl);
        }
        if (key == st.sparkBeat || now < st.sparkAt) return;
        st.sparkBeat = key;
        st.sparkAt = now + 900;
        float[] c = def.data.lamps.get(key % 100).color;
        float mx = Math.max(c[0], Math.max(c[1], c[2]));
        float k = mx > 0 ? ga.max / mx : 1f;
        m.setColor(c[0] * k, c[1] * k, c[2] * k, 1f);
        m.applyChanges();
        st.glowKeys.clear();                       // danach (Stopp / Wechsel aus) sicher neu senden
    }

    /** Helligkeit eines Lichts im Verhaeltnis zum ersten (z. B. Blau etwas staerker). */
    private static float lampGain(ModelRuntime.Def def, int i) {
        float b0 = def.data.lamps.get(0).intensity;
        return i < def.data.lamps.size() && b0 > 0f ? def.data.lamps.get(i).intensity / b0 : 1f;
    }

    private static void discoSet(ModelRuntime.Parts pr, int i, float v) {
        if (i >= pr.lights.size() || i >= 3) return;
        float old = pr.discoSent[i];
        if (old >= 0 && Math.abs(old - v) <= Math.max(1f, old * 0.04f)) return;
        pr.discoSent[i] = v;
        pr.lights.get(i).setIntensity(v);
    }

    private static void discoColor(ModelRuntime.Parts pr, int c) {
        if (pr.discoColor == c || pr.lights.isEmpty()) return;
        pr.discoColor = c;
        float[] col = DISCO_PALETTE[c];
        pr.lights.get(0).setColor(col[0], col[1], col[2], 1f);
    }

    /** Innenbeleuchtung an, solange die Anlage spielt (nur bei Aenderung senden). */
    private void updateLights(Station st) {
        ModelRuntime.Def def = models.def(st.model);
        if (def == null || def.data.lamps.isEmpty() || def.data.disco) return;   // Discokugel: steuert discoTick
        for (ModelRuntime.Parts pr : st.parts.values()) {
            if (pr.lightsOn == st.playing) continue;
            for (int i = 0; i < pr.lights.size() && i < def.data.lamps.size(); i++) {
                pr.lights.get(i).setIntensity(st.playing ? def.data.lamps.get(i).intensity * lightIntensity : 0f);
            }
            pr.lightsOn = st.playing;
        }
    }

    /** Helligkeit setzen, nur wenn sie sich aendert (spart Netzverkehr). */
    private static void setLevel(Station st, String name, MaterialAsset m, float v) {
        Float old = st.matVal.get(name);
        if (old != null && Math.abs(old - v) < 0.002f) return;
        m.setColor(v, v, v, 1f);
        m.applyChanges();
        st.matVal.put(name, v);
        st.matCol.remove(name);                  // naechste Animationsfarbe auf jeden Fall senden
    }

    /** Wechsel-Ablauf (Jukebox): Schritte zur richtigen Zeit an die Spieler schicken. */
    private void runChange(Station st, ModelData md, long now) {
        if (st.seqStart < 0) return;
        float t = (now - st.seqStart) / 1000f;
        boolean finished = true;
        if (md.changer != null) {
            runChanger(st, md, t);
            if (st.chDone < st.chSteps.size()) finished = false;
        }
        for (ModelData.Anim a : md.anims.values()) {
            if (a.seq.length == 0) continue;
            int done = st.seqDone.getOrDefault(a.group, 0);
            while (done < a.seq.length && t >= a.seq[done][0]) {
                float[] sq = a.seq[done];
                if ("step".equals(a.type)) {
                    st.stepAngle.merge(a.group, sq[3], (x, y) -> (x + y) % 360f);
                } else {
                    st.seqOffset.put(a.group, sq[2]);
                    if ("swing".equals(a.type)) st.seqAngle.put(a.group, sq[3]);
                }
                sendGroup(st, a, sq[1]);
                done++;
            }
            st.seqDone.put(a.group, done);
            if (t < a.seqEnd()) finished = false;
        }
        if (finished) {
            st.seqStart = -1;
            st.seqOffset.clear();
            st.seqAngle.clear();
            st.chSteps.clear();
            st.chGroups.clear();
        }
    }

    /** Fortschrittspunkt: faehrt beim Client selbst bis zum Ende; alle 5 s und bei Aenderungen neu gesendet. */
    private void runProgress(Station st, ModelData md, long now) {
        ModelData.Anim pa = null;
        for (ModelData.Anim a : md.anims.values()) if ("progress".equals(a.type)) pa = a;
        if (pa == null) return;
        Library.Track t = currentTrack(st);
        long dur = t == null ? 0 : Math.max(1, t.durationMs);
        long pos = t == null ? 0 : Math.min(dur, st.position(now));
        float frac = t == null ? 0f : pos / (float) dur;
        boolean running = st.playing && t != null && st.runningSince >= 0;
        st.progress = frac;
        if (running) {
            if (!st.progressRunning || st.progressSent < 0 || now - st.progressSent > 5000) {
                st.progress = 1f;
                sendMove(st, null, pa, Math.max(0.1f, (dur - pos) / 1000f));
                st.progress = frac;
                st.progressRunning = true;
                st.progressSent = now;
            }
        } else if (st.progressRunning || st.progressSent < 0) {
            sendMove(st, null, pa, 0.3f);
            st.progressRunning = false;
            st.progressSent = now;
        }
    }

    // ------------------------------------------------------------------ Anzeigen (Titel und Interpret)

    /** Fertige Bilder einer Anzeige fuer einen Titel (von allen Anlagen desselben Modells geteilt). */
    private static final class DispEntry {
        TextureAsset[] tex;
        int[] seq = { 0 };
        long lastUsed;
    }

    private final Map<String, DispEntry> dispCache = new HashMap<>();
    static final long LCD_STEP_MS = 300;

    private void updateDisplay(Station st, ModelRuntime.Def def, ModelData.MatAnim a, MaterialAsset m, long now, boolean anyNear) {
        Library.Track t = st.playing ? currentTrack(st) : null;
        String shown = st.dispKey.get(a.material);
        if (t == null) {                                    // aus: Grundbild, gedimmt
            if (!"".equals(shown)) {
                TextureAsset idle = models.texture(def.data.mats.get(a.material).texture);
                if (idle != null) m.setTexture(idle);
                m.setColor(0.45f, 0.45f, 0.45f, 1f);
                m.applyChanges();
                st.dispKey.put(a.material, "");
            }
            return;
        }
        String key = def.name + "|" + a.material + "|" + t.key + "|" + t.title + "|" + t.artist + "|" + t.durationMs;
        List<Library.Track> upNext = null;
        if ("tv".equals(a.style)) {                         // TV: auch Playlist und die naechsten Titel gehoeren zum Bild
            upNext = upcoming(st, 5);
            StringBuilder sb = new StringBuilder(key).append('|').append(st.playlist).append('|').append(st.mode);
            for (Library.Track n : upNext) sb.append('|').append(n.key);
            key = sb.toString();
        }
        DispEntry e = dispCache.get(key);
        if (e == null) {
            e = renderDisplay(a, t, st, upNext);
            if (e == null) return;
            dispCache.put(key, e);
        }
        e.lastUsed = now;
        if (!key.equals(shown)) {
            st.dispStep.put(a.material, 0);
            st.dispNext = now + LCD_STEP_MS;
            m.setTexture(e.tex[e.seq[0]]);
            m.setColor(1f, 1f, 1f, 1f);
            m.applyChanges();
            st.dispKey.put(a.material, key);
            return;
        }
        if (e.seq.length > 1 && anyNear && now >= st.dispNext) {   // Laufschrift nur, wenn jemand in der Naehe ist
            int step = st.dispStep.getOrDefault(a.material, 0);
            int next = (step + 1) % e.seq.length;
            st.dispStep.put(a.material, next);
            st.dispNext = now + LCD_STEP_MS;
            if (e.seq[next] != e.seq[step]) {
                m.setTexture(e.tex[e.seq[next]]);
                m.applyChanges();
            }
        }
    }

    private DispEntry renderDisplay(ModelData.MatAnim a, Library.Track t, Station st, List<Library.Track> next) {
        try {
            DispEntry e = new DispEntry();
            List<byte[]> imgs = new ArrayList<>();
            switch (a.style) {
                case "lcd": {
                    Display.Lcd l = Display.lcd(t.title, t.artist, t.durationMs, a.chars);
                    imgs.addAll(l.images);
                    e.seq = l.seq;
                    break;
                }
                case "card":
                    imgs.add(Display.card(t.title, t.artist));
                    break;
                case "tv": {
                    List<Library.Track> l = tracksOf(st);
                    int i = l.indexOf(t);
                    String pl = st.playlist == null || st.playlist.isEmpty() || !lib.playlists.containsKey(st.playlist) ? "All tracks" : st.playlist;
                    String counter = st.mode == Station.MODE_SHUFFLE ? "Shuffle" : (i >= 0 ? "Track " + (i + 1) + " / " + l.size() : "");
                    List<String[]> nx = new ArrayList<>();
                    if (next != null) for (Library.Track n : next) nx.add(new String[] { n.title, n.artist, Mp3Info.format(n.durationMs) });
                    imgs.add(Display.tv(pl, counter, t.title, t.artist, t.durationMs, nx, a.w, a.h, a.bar));
                    break;
                }
                default:
                    imgs.add(Display.modern(t.title, t.artist, t.durationMs, a.w, a.h, a.bar));
                    break;
            }
            e.tex = new TextureAsset[imgs.size()];
            for (int i = 0; i < imgs.size(); i++) e.tex[i] = TextureAsset.load(imgs.get(i));
            return e;
        } catch (Throwable x) {
            log("Anzeige konnte nicht gezeichnet werden (" + a.style + ", \"" + t.title + "\"): " + x);
            return null;
        }
    }

    /** Bilder, die 10 Minuten keine Anlage mehr zeigt, freigeben. */
    private void displayHousekeeping(long now) {
        Set<String> inUse = new HashSet<>();
        for (Station st : stations.values()) inUse.addAll(st.dispKey.values());
        for (Map.Entry<String, DispEntry> e : new ArrayList<>(dispCache.entrySet())) {
            if (!inUse.contains(e.getKey()) && now - e.getValue().lastUsed > 600_000L) {
                dispCache.remove(e.getKey());
                for (TextureAsset x : e.getValue().tex) disposeLater(x);
            }
        }
    }

    private void sendRotate(Station st, ModelRuntime.Def def, ModelData.Anim a, float dur) {
        float ang = ModelRuntime.animAngle(st, a);
        for (Integer id : st.animNear) {
            ModelRuntime.Parts pr = st.parts.get(id);
            if (pr == null) continue;
            List<Integer> idx = pr.groupIdx.get(a.group);
            if (idx == null) continue;
            for (int i : idx) rotateObj(pr.models.get(i), ModelRuntime.groupRot(st, a, ang), dur);
        }
    }

    /**
     * Gleichmaessiges Drehen ohne Ruckeln: Ziel ist der Winkel etwas in der Zukunft (Vorlauf), die Geschwindigkeit ist
     * genau die Drehgeschwindigkeit. Das Teil dreht so ununterbrochen weiter, auch wenn ein Netzwerkpaket spaet kommt;
     * jedes neue Paket schiebt das Ziel nur weiter. Vorlauf unter 180 Grad, damit der kuerzeste Weg die Drehrichtung ist.
     */
    private void sendRotateAhead(Station st, ModelRuntime.Def def, ModelData.Anim a) {
        float speed = Math.abs(a.degPerS);
        if (speed < 0.01f) return;
        double lead = Math.min(rotLead, 150.0 / speed);
        Quaternion target = ModelRuntime.groupRot(st, a, ModelRuntime.rotAngle(st.rotTime + lead, a));
        for (Integer id : st.animNear) {
            ModelRuntime.Parts pr = st.parts.get(id);
            if (pr == null) continue;
            List<Integer> idx = pr.groupIdx.get(a.group);
            if (idx == null) continue;
            for (int i : idx) pr.models.get(i).rotateToLocalRotation(target, speed * rotSpeedFactor);
        }
    }

    /**
     * Bewegen in einer bestimmten Zeit. Achtung: Die API erwartet eine GESCHWINDIGKEIT (Einheiten pro Sekunde),
     * keine Dauer. Darum wird aus Strecke und gewuenschter Dauer die Geschwindigkeit berechnet.
     */
    static void moveObj(GameObject go, Vector3f target, float dur) {
        Vector3f cur = go.getLocalPosition();
        float d = cur == null ? 0f : cur.distance(target);
        if (dur <= 0.01f || d < 1e-5f) {
            go.setLocalPosition(target);
            return;
        }
        go.moveToLocalPosition(target, d / dur);
    }

    /** Drehen in einer bestimmten Zeit; die API erwartet auch hier eine Geschwindigkeit (Grad pro Sekunde). */
    static void rotateObj(GameObject go, Quaternion target, float dur) {
        Quaternion cur = go.getLocalRotation();
        float deg = 0f;
        if (cur != null) {
            float dot = Math.abs(cur.x * target.x + cur.y * target.y + cur.z * target.z + cur.w * target.w);
            deg = (float) Math.toDegrees(2 * Math.acos(Math.min(1f, dot)));
        }
        if (dur <= 0.01f || deg < 0.01f) {
            go.setLocalRotation(target);
            return;
        }
        go.rotateToLocalRotation(target, Math.max(0.01f, deg / dur * rotSpeedFactor));
    }

    /** Position und Drehung einer Gruppe senden (Wechsel-Ablauf). */
    private void sendGroup(Station st, ModelData.Anim a, float dur) {
        float off = ModelRuntime.animOffset(st, a);
        float ang = ModelRuntime.animAngle(st, a);
        for (Integer id : st.animNear) {
            ModelRuntime.Parts pr = st.parts.get(id);
            if (pr == null) continue;
            List<Integer> idx = pr.groupIdx.get(a.group);
            if (idx == null) continue;
            for (int i : idx) {
                moveObj(pr.models.get(i), ModelRuntime.groupPos(st, a, pr.partOf.get(i), off), dur);
                rotateObj(pr.models.get(i), ModelRuntime.groupRot(st, a, ang), dur);
            }
        }
    }

    private void sendMove(Station st, ModelRuntime.Def def, ModelData.Anim a, float dur) {
        float off = ModelRuntime.animOffset(st, a);
        for (Integer id : st.animNear) {
            ModelRuntime.Parts pr = st.parts.get(id);
            if (pr == null) continue;
            List<Integer> idx = pr.groupIdx.get(a.group);
            if (idx == null) continue;
            for (int i : idx) moveObj(pr.models.get(i), ModelRuntime.groupPos(st, a, pr.partOf.get(i), off), dur);
        }
    }

    /** Tonarm auf die Platte / zurueck (nur wenn sich etwas aendert). */
    private void setArm(Station st, boolean out) {
        if (st.armOut == out) return;
        st.armOut = out;
        ModelRuntime.Def def = models.def(st.model);
        if (def == null) return;
        for (ModelData.Anim a : def.data.anims.values()) {
            if ("swing".equals(a.type) && !(a.seq.length > 0 && st.seqStart >= 0)) sendRotate(st, def, a, a.duration);
        }
    }

    private void setAntenna(Station st, ModelRuntime.Def def, boolean out) {
        if (st.antennaOut == out) return;
        st.antennaOut = out;
        for (ModelData.Anim a : def.data.anims.values()) {
            if ("telescope".equals(a.type)) sendMove(st, def, a, a.duration);
        }
    }

    // ------------------------------------------------------------------ Bedienung mit F: Radialmenue

    /** Eintrag im Radialmenue. */
    private static final class Entry {
        String icon, label, tip;
        Runnable action;
        boolean keepOpen;

        Entry(String icon, String label, String tip, boolean keepOpen, Runnable action) {
            this.icon = icon;
            this.label = label;
            this.tip = tip;
            this.keepOpen = keepOpen;
            this.action = action;
        }
    }

    private static final class Menu {
        int stationId;
        List<Entry> entries;
        Runnable reopen;
    }

    private void onStationInteract(Player p, Station st) {
        ModelRuntime.Def def = models.def(st.model);
        if (def != null) {
            st.antennaUntil = System.currentTimeMillis() + 8_000L;     // ohne Musik nach 8 s wieder einfahren
            setAntenna(st, def, true);
        }
        if (!canControl(p, st) && def != null && def.data.disco) {     // Discokugel: Besucher stellen ihr eigenes Licht ein
            Session open = sessions.get(p.getDbID());
            if (open != null && open.mode == Mode.ME && open.stationId == st.id) {
                closeSession(open);
                return;
            }
            Session ls = openSession(p);
            ls.stationId = st.id;
            showMe(ls);
            return;
        }
        if (!canControl(p, st)) {
            Library.Track t = st.playing ? currentTrack(st) : null;
            p.showStatusMessage(L(p, "Diese Anlage gehört " + st.ownerName + " und ist nicht freigegeben.",
                    "This station belongs to " + st.ownerName + " and is not shared.")
                    + (t != null ? "  ♪ " + full(t) : ""), 4);
            return;
        }
        if (!hasConsent(p)) {
            askConsent(p, () -> openPlayer(p, st));
            return;
        }
        if (needsApproval(p)) {                                        // Admin: Musik freigeben (einmalig, danach nur neue Titel)
            Session as = openSession(p);
            as.stationId = st.id;
            showMp3Approve(as, () -> openPlayer(p, st));
            return;
        }
        Session open = sessions.get(p.getDbID());
        if (open != null && open.mode == Mode.PLAYER && open.stationId == st.id) {   // erneut F: Fenster schliessen
            closeSession(open);
            return;
        }
        openPlayer(p, st);
    }

    // ------------------------------------------------------------------ Bestaetigung (Verantwortung fuer die Musik)

    private final java.util.Properties consent = new java.util.Properties();
    /** Spieler muessen beim ersten Verwenden selbst bestaetigen (settings.properties: playerConsent, ab Werk aus). */
    private boolean playerConsent = false;
    /** Schluessel der einmaligen Admin-Freigabe der MP3-Musik in zustimmungen.properties. */
    static final String MP3_KEY = "admin.mp3";

    // Internetradio
    private Radio radios;
    /** Anlage, die gerade serverweit spielt (-1 = keine). Alle anderen Anlagen verstummen solange. */
    private int serverWideId = -1;
    /** Spieler (UID), die Internetradio fuer sich abgeschaltet haben (/music aus). */
    private final Set<String> radioOff = new HashSet<>();
    /** Spieler (UID), die den Hinweis zur IP-Adresse schon bekommen haben. */
    private final Set<String> radioSeen = new HashSet<>();
    /** Spieler (DB-ID), die in dieser Sitzung den Hinweis zum serverweiten Radio bekommen haben. */
    private final Set<Integer> swNotified = new HashSet<>();
    /** Spieler (DB-ID), die den Radio-Hinweis in dieser Sitzung weggeklickt haben (nicht erneut fragen). */
    private final Set<Integer> radioAsked = new HashSet<>();
    /** Zuletzt geoeffnetes Player-Fenster je Spieler (DB-ID -> Anlage), fuer "Zum Player". */
    private final Map<Integer, Integer> lastPlayer = new HashMap<>();
    /** Internetradio: laufender Titel ("Interpret - Titel") aus den Stream-Metadaten, je Sender abgefragt. */
    private final java.util.concurrent.ExecutorService metaExec = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "Musik-Radiotitel");
        th.setDaemon(true);
        return th;
    });
    private final Set<String> metaPending = new HashSet<>();
    private final Map<String, Long> metaNext = new HashMap<>();

    private File consentFile() {
        return new File(getPath(), "zustimmungen.properties");
    }

    private void loadConsent() {
        File f = consentFile();
        if (!f.exists()) return;
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
            consent.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            log("zustimmungen.properties nicht lesbar: " + e);
        }
    }

    private void saveConsent() {
        try (java.io.OutputStream out = new java.io.FileOutputStream(consentFile())) {
            consent.store(new java.io.OutputStreamWriter(out, java.nio.charset.StandardCharsets.UTF_8),
                    "Musik: Spieler, die die Verantwortung fuer die abgespielte Musik bestaetigt haben (UID = Datum, Name)");
        } catch (Exception e) {
            log("zustimmungen.properties nicht speicherbar: " + e);
        }
    }

    boolean hasConsent(Player p) {
        return !playerConsent || consent.containsKey(p.getUID());
    }

    /** MP3-Musik vom Admin einmalig freigegeben (serverweit). Bis dahin bleibt sie aus. */
    boolean mp3Approved() {
        return consent.getProperty(MP3_KEY) != null;
    }

    // ---- Gepruefte Titel: nach der ersten Freigabe muss der Admin nur noch NEUE Titel bestaetigen

    /** Dateiname|Groesse -> "Datum|Admin" der geprueften Titel (musik_geprueft.properties). */
    private final Properties knownInfo = new Properties();
    /** Admins (DB-ID), die in dieser Sitzung schon nach neuen Titeln gefragt wurden. */
    private final Set<Integer> heldAsked = new HashSet<>();

    private File knownFile() {
        return new File(getPath(), "musik_geprueft.properties");
    }

    private void loadKnown() {
        if (!mp3Approved() || !knownFile().isFile()) return;
        try {
            knownInfo.putAll(read(knownFile()));
            lib.known = new HashSet<>(knownInfo.stringPropertyNames());
        } catch (Exception e) {
            log("musik_geprueft.properties nicht lesbar: " + e);
        }
    }

    private void markKnown(List<Library.Track> l, String by) {
        if (lib.known == null) lib.known = new HashSet<>();
        for (Library.Track t : l) {
            lib.known.add(Library.idOf(t.file));
            knownInfo.setProperty(Library.idOf(t.file), by);
        }
        store(knownInfo, knownFile(), "Musik: vom Admin gepruefte Titel (Dateiname|Groesse = Datum|Name). Neue Titel bleiben bis zur Freigabe aus.");
    }

    /** Admin: Fenster zur Freigabe zeigen? Erstmals immer, bei neuen Titeln einmal pro Sitzung. */
    private boolean needsApproval(Player p) {
        if (!p.isAdmin()) return false;
        if (!mp3Approved()) return !lib.tracks.isEmpty();
        return !lib.held.isEmpty() && heldAsked.add(p.getDbID());
    }

    /** Bestaetigungsfenster zeigen; nach "Ich bestaetige" wird then ausgefuehrt. */
    private void askConsent(Player p, Runnable then) {
        Session s = openSession(p);
        s.afterConsent = then;
        showConsent(s);
    }

    private void showConsent(Session s) {
        s.mode = Mode.CONSENT;
        float w = 600, h = 430;
        frame(s, L(s, "Musik-Plugin – bitte einmalig bestätigen", "Music plugin – please confirm once"), w, () -> declineConsent(s));
        String[] de = {
            "Dieses Plugin ist nur ein Abspieler und enthält keine Musik.",
            "Für die abgespielte Musik ist allein verantwortlich, wer sie bereitstellt",
            "und abspielt.",
            "Auf Multiplayer-Servern darf nur lizenzierte Musik abgespielt werden,",
            "deren Lizenz das Abspielen für andere Spieler erlaubt.",
            "Der Administrator haftet selbst für die Musik auf seinem Server.",
            "Der Autor des Plugins übernimmt keine Haftung für dessen Nutzung.",
            "",
            "Mit „Ich bestätige“ übernimmst du die Verantwortung für die Musik,",
            "die du abspielst. Die Bestätigung wird einmalig gespeichert." };
        String[] en = {
            "This plugin is only a player and contains no music.",
            "Whoever provides and plays the music is solely responsible for it.",
            "",
            "On multiplayer servers only licensed music may be played whose",
            "licence allows playing it to other players.",
            "The administrator is liable for the music on their server.",
            "The author of the plugin accepts no liability for its use.",
            "",
            "By pressing \"I confirm\" you take responsibility for the music",
            "you play. Your confirmation is saved once." };
        String[] lines = isEnglish(s.player) ? en : de;
        for (int i = 0; i < lines.length; i++) {
            if (!lines[i].isEmpty()) text(s, lines[i], 14, 46 + i * 26, w - 28, 24, 14);
        }
        UILabel ok = button(s, L(s, "Ich bestätige", "I confirm"), 14, h - 82, 270, 38, () -> acceptConsent(s));
        highlight(ok, true);
        button(s, L(s, "Ablehnen", "Decline"), w - 284, h - 82, 270, 38, () -> declineConsent(s));
    }

    private void acceptConsent(Session s) {
        Player p = s.player;
        consent.setProperty(p.getUID(), new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date()) + " " + p.getName());
        saveConsent();
        log("Spieler " + p.getName() + " hat die Verantwortung fuer die abgespielte Musik bestaetigt.");
        Runnable then = s.afterConsent;
        s.afterConsent = null;
        closeSession(s);
        if (then != null) {
            mainQueue.add(() -> {
                synchronized (lock) {
                    if (p.isConnected()) then.run();
                }
            });
        }
    }

    private void declineConsent(Session s) {
        Player p = s.player;
        closeSession(s);
        p.showStatusMessage(L(p, "Ohne Bestätigung kann das Musik-Plugin nicht benutzt werden.",
                "The music plugin cannot be used without confirmation."), 4);
    }

    // ------------------------------------------------------------------ Player-Fenster (F auf eine Anlage)

    /** Fenster: links das feste Menue (NAV breit), rechts der Inhalt (CW breit). Rueckfragen: kleineres Fenster ohne Menue. */
    private static final float PW = 1120, PH = 680, NAV = 212, CW = PW - NAV;
    private static final float DW = 920, DH = 624;
    private static final float BOX_Y = 410, BAR_X = 96, BAR_Y = BOX_Y + 102, BAR_W = CW - 192;

    /** Verweise auf die Elemente des Player-Fensters (fuer kleine Aktualisierungen ohne Neuaufbau). */
    private static final class PlayerView {
        String builtPlaylist, builtLang, builtKey;
        boolean builtRadio;
        List<Library.Track> listRef;
        boolean builtManage;
        UILabel header, title, artist, counter, status, bar, fill, knob, time, total, prev, play, stop, next, volFill, volText;
        UILabel[] modeBtns;
        final Map<String, UILabel[]> rows = new HashMap<>();     // Titel -> {Zeile, Nummer, Titel, Interpret, Laenge}
        String hlKey;
        UILabel trackBox;                                        // Behaelter der Titelliste
        final List<Integer> trackActions = new ArrayList<>();    // Klickziele darin
        final Map<String, UILabel> plBtns = new HashMap<>();     // Playlist -> Knopf
        final Map<UILabel, String> shown = new IdentityHashMap<>();
        int fillPx = -1, volPx = -1, modeShown = -1;
        Boolean playShown;
    }

    private void openPlayer(Player p, Station st) {
        Session s = openSession(p);
        s.stationId = st.id;
        Station src = playerStation(s);
        s.radioView = src != null && Radio.isRadio(src.trackKey);          // zeigt, was die Anlage gerade spielt
        showPlayer(s);
    }

    /**
     * Anlage, die das Player-Fenster bedient. Gekoppelte Discokugel: die Anlage, an die sie gekoppelt ist
     * (Knoepfe steuern dann diese) - aber nur, wenn man beide bedienen darf.
     */
    private Station playerStation(Session s) {
        Station st = stations.get(s.stationId);
        if (st == null || !canControl(s.player, st)) return null;
        Station src = discoSource(st);
        return src == st || canControl(s.player, src) ? src : null;
    }

    private void showPlayer(Session s) {
        Station st = playerStation(s);
        if (st == null) {
            closeSession(s);
            return;
        }
        leaveEditor(s);
        s.mode = Mode.PLAYER;
        Player p = s.player;
        PlayerView v = new PlayerView();
        s.view = v;
        v.builtPlaylist = st.playlist;
        v.listRef = tracksOf(st);
        v.builtLang = isEnglish(p) ? "en" : "de";
        Station self = stations.get(s.stationId);                 // die angeschaute Anlage (bei Kopplung die Kugel)
        boolean manage = isOwnerOrAdmin(p, self);
        v.builtManage = manage;
        v.builtRadio = s.radioView;
        lastPlayer.put(p.getDbID(), s.stationId);
        v.builtKey = st.trackKey;
        shell(s, s.radioView ? L(p, "Internetradio", "Internet radio") : L(p, "Musik (MP3)", "Music (MP3)"), s.radioView ? "radio" : "mp3", null);
        s.oy = 0;
        if (self != st) {
            UILabel sub = text(s, L(p, "Gekoppelt: Die Knöpfe steuern ", "Linked: the buttons control ") + modelLabel(p, st.model)
                    + " (" + Math.round(dist(self, st)) + " m)", CW - 560, 12, 480, 30, 12);
            sub.setTextAlign(TextAnchor.MiddleRight);
            sub.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        }

        if (s.radioView) {
            buildRadioList(s, st);
        } else {
            // Playlists
            UILabel ph = text(s, "PLAYLISTS", 18, 58, 190, 22, 12);
            ph.setFontColor(0.85f, 0.75f, 0.55f, 1f);
            List<String> names = new ArrayList<>();
            names.add("");
            names.addAll(lib.playlists.keySet());
            String cur = lib.playlists.containsKey(st.playlist) ? st.playlist : "";
            List<RowMaker> pl = new ArrayList<>();
            for (String n : names) {
                int cnt = lib.playlist(n).size();
                String label = n.isEmpty() ? L(p, "Alle Titel", "All tracks") : n;
                pl.add((parent, rx, ry, w) -> {
                    UILabel b = button(s, parent, "", rx, ry, w - 4, 30, () -> choosePlaylist(st, n));
                    UILabel t1 = child(s, b, shorten(label, 20), 10, 0, w - 60, 30, 13);
                    UILabel t2 = child(s, b, String.valueOf(cnt), w - 54, 0, 40, 30, 12);
                    t2.setTextAlign(TextAnchor.MiddleRight);
                    s.actions.put(t1.getID(), s.actions.get(b.getID()));
                    s.actions.put(t2.getID(), s.actions.get(b.getID()));
                    v.plBtns.put(n, b);
                    highlight(b, n.equals(cur));
                });
            }
            listBox(s, "pl", pl, 16, 84, 196, 270, 36);
            button(s, L(p, "Musik neu einlesen", "Rescan music"), 16, 366, 192, 32, () -> rescanFrom(s, () -> showPlayer(s)));
            buildTracks(s, st, v);
        }
        // Jetzt laeuft
        float by = BOX_Y;
        UILabel box = text(s, "", 16, by, CW - 32, 236, 1);
        box.setBackgroundColor(0.10f, 0.114f, 0.15f, 1f);
        box.setBorder(1);
        box.setBorderColor(0.24f, 0.25f, 0.28f, 1f);
        v.header = text(s, "", 30, by + 6, 400, 20, 12);
        v.header.setFontColor(0.85f, 0.75f, 0.55f, 1f);
        v.counter = text(s, "", CW - 330, by + 6, 300, 20, 12);
        v.counter.setTextAlign(TextAnchor.MiddleRight);
        v.counter.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        v.title = text(s, "", 30, by + 24, CW - 260, 36, 24);
        v.artist = text(s, "", 30, by + 60, CW - 260, 24, 15);
        v.artist.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        v.status = text(s, "", CW - 330, by + 60, 300, 24, 13);
        v.status.setTextAlign(TextAnchor.MiddleRight);
        v.status.setFontColor(1f, 0.7f, 0.3f, 1f);
        // Fortschritt: Ton und Balken haengen an derselben Uhr der Anlage (Nachzuegler werden nachgestellt).
        // Klick auf den Balken springt an diese Stelle im Titel (fuer alle Zuhoerer).
        v.time = text(s, "", 30, BAR_Y - 9, 60, 26, 14);
        v.time.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        v.time.setTextAlign(TextAnchor.MiddleRight);
        v.total = text(s, "", BAR_X + BAR_W + 8, BAR_Y - 9, 60, 26, 14);
        v.total.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        if (s.radioView) {
            UILabel rh = text(s, L(p, "Live-Stream: der Ton kommt direkt vom Sender zu jedem Zuhörer, der Sender sieht dabei deren IP-Adresse. "
                    + "Jeder kann Internetradio für sich mit /music aus abschalten (im normalen Chat).",
                    "Live stream: the sound goes directly from the station to every listener, the station sees their IP address. "
                    + "Everyone can turn internet radio off with /music off (in the normal chat)."), BAR_X, BAR_Y - 14, BAR_W, 36, 12);
            rh.setTextWrap(true);
            rh.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        }
        v.bar = text(s, "", BAR_X, BAR_Y, BAR_W, 8, 1);
        v.bar.setVisible(!s.radioView);
        v.bar.setBackgroundColor(0.2f, 0.21f, 0.24f, 1f);
        v.bar.setBorderEdgeRadius(4, false);
        v.fill = text(s, "", BAR_X, BAR_Y, 1, 8, 1);
        v.fill.setBackgroundColor(0.85f, 0.6f, 0.25f, 1f);
        v.fill.setBorderEdgeRadius(4, false);
        v.knob = text(s, "", BAR_X - 7, BAR_Y - 3, 14, 14, 1);
        v.knob.setBackgroundColor(0.95f, 0.85f, 0.65f, 1f);
        v.knob.setBorderEdgeRadius(7, false);
        if (s.radioView) {
            v.fill.setVisible(false);
            v.knob.setVisible(false);
        }
        UILabel hit = text(s, "", BAR_X - 6, BAR_Y - 12, BAR_W + 12, 32, 1);      // unsichtbare Klickflaeche ueber dem Balken
        hit.setBackgroundColor(0f, 0f, 0f, 0f);
        hit.setClickable(!s.radioView);
        s.evActions.put(hit.getID(), ev -> {
            Library.Track ct = currentTrack(st);
            if (ct == null || ct.url != null) return;
            float rx = ev.getRelativeMousePositionX();
            if (rx > 1.5f) rx /= 100f;                         // API liefert 0-100 Prozent
            float f = Math.max(0f, Math.min(1f, (rx * (BAR_W + 12) - 6) / BAR_W));
            seek(st, (long) (f * ct.durationMs));
            syncPlayers(st);
        });
        // Bedienung
        float ty = by + 136;
        v.prev = iconButton(s, "prev", "|<", 30, ty, 46, 38, () -> { advance(st, -1, false); syncPlayers(st); });
        v.play = iconButton(s, st.playing ? "pause" : "play", st.playing ? "||" : ">", 84, ty - 4, 56, 46, () -> {
            if (st.playing) {
                stopFading(st);
                pause(st);
            } else {
                play(st);
            }
            syncPlayers(st);
        });
        v.stop = iconButton(s, "stop", "[]", 148, ty, 46, 38, () -> { stopFading(st); stop(st); syncPlayers(st); });
        v.next = iconButton(s, "next", ">|", 202, ty, 46, 38, () -> { advance(st, 1, false); syncPlayers(st); });
        int[] order = s.radioView ? new int[0] : new int[] { Station.MODE_ALL_LOOP, Station.MODE_ONE_LOOP, Station.MODE_SONG_ONCE, Station.MODE_ONCE, Station.MODE_SHUFFLE };
        v.modeBtns = new UILabel[Station.MODES];
        float mx = 30, my = ty + 50;
        if (s.radioView && p.isAdmin()) {
            Station swS = serverWide();
            if (swS == st) {
                UILabel eb = button(s, L(p, "Serverweites Abspielen beenden", "Stop playing server-wide"), 30, my, 300, 32, () -> { endServerWide(); showPlayer(s); });
                danger(eb);
            } else {
                boolean can = st.playing && Radio.isRadio(st.trackKey);
                button(s, L(p, "Serverweit abspielen …", "Play server-wide …"), 30, my, 300, 32, can ? () -> { s.confirmSw = true; showRadio(s); } : null);
                if (!can) {
                    UILabel ch = text(s, L(p, "(erst einen Sender abspielen)", "(play a station first)"), 340, my, 260, 32, 12);
                    ch.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                }
            }
        }
        for (int m : order) {
            String n = modeName(p, m);
            float w = Math.max(80, n.length() * 8.6f + 26);
            UILabel b = button(s, n, mx, my, w, 32, () -> {
                st.mode = m;
                st.shuffleQueue.clear();
                saveStation(st);
                syncPlayers(st);
            });
            b.setFontSize(13);
            v.modeBtns[m] = b;
            mx += w + 8;
        }
        float vx = CW - 230;
        button(s, "−", vx, ty + 4, 30, 30, () -> {
            st.volume = Math.max(0.1f, Math.round((st.volume - 0.1f) * 10f) / 10f);
            applyVolumeRadius(st);
            syncPlayers(st);
        });
        UILabel vt = text(s, "", vx + 38, ty + 15, 100, 8, 1);
        vt.setBackgroundColor(0.2f, 0.21f, 0.24f, 1f);
        vt.setBorderEdgeRadius(4, false);
        v.volFill = text(s, "", vx + 38, ty + 15, 1, 8, 1);
        v.volFill.setBackgroundColor(0.8f, 0.8f, 0.84f, 1f);
        v.volFill.setBorderEdgeRadius(4, false);
        button(s, "+", vx + 146, ty + 4, 30, 30, () -> {
            st.volume = Math.min(1.5f, Math.round((st.volume + 0.1f) * 10f) / 10f);
            applyVolumeRadius(st);
            syncPlayers(st);
        });
        v.volText = text(s, "", vx + 14, ty + 26, 148, 18, 12);
        v.volText.setTextAlign(TextAnchor.MiddleCenter);
        v.volText.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        updatePlayer(s);
    }

    /**
     * Titelliste der gewaehlten Playlist. Liegt in einem eigenen Behaelter: beim Wechsel der Playlist wird nur er ersetzt,
     * das uebrige Fenster (und die Scrollposition der Playlists) bleibt stehen.
     */
    private void buildTracks(Session s, Station st, PlayerView v) {
        Player p = s.player;
        float lx = 222, lw = CW - 222 - 16;
        if (v.trackBox != null) s.panel.removeChild(v.trackBox);
        for (Integer id : v.trackActions) s.actions.remove(id);
        v.trackActions.clear();
        v.rows.clear();
        v.hlKey = null;
        v.listRef = tracksOf(st);
        v.builtPlaylist = st.playlist;
        String cur = lib.playlists.containsKey(st.playlist) ? st.playlist : "";
        for (Map.Entry<String, UILabel> e : v.plBtns.entrySet()) highlight(e.getValue(), e.getKey().equals(cur));
        UILabel box = text(s, "", lx, 58, lw, 340, 1);
        v.trackBox = box;
        UILabel panel = s.panel;
        float ox = s.ox, oy = s.oy;
        Set<Integer> before = new HashSet<>(s.actions.keySet());
        s.panel = box;                                                  // ab hier zaehlt die Ecke des Behaelters
        s.ox = -lx;
        s.oy = -58;
        try {
            UILabel area = text(s, "", lx, 58, lw, 340, 1);
            area.setBackgroundColor(0.055f, 0.063f, 0.086f, 1f);
            area.setBorder(1);
            area.setBorderColor(0.24f, 0.25f, 0.28f, 1f);
            List<Library.Track> l = v.listRef;
            long total = 0;
            for (Library.Track t : l) total += t.durationMs;
            UILabel lh = text(s, "<b>" + esc(shorten(playlistName(p, st), 40)) + "</b>", lx + 12, 62, 420, 26, 15);
            lh.setRichTextEnabled(true);
            UILabel lc = text(s, l.size() + L(p, " Titel  ·  ", " tracks  ·  ") + Mp3Info.format(total), lx + lw - 250, 62, 236, 26, 12);
            lc.setTextAlign(TextAnchor.MiddleRight);
            lc.setFontColor(0.63f, 0.65f, 0.69f, 1f);
            List<RowMaker> rows = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) {
                Library.Track t = l.get(i);
                int nr = i + 1;
                rows.add((parent, rx, ry, w) -> {
                    Runnable act = () -> {
                        stopFading(st);
                        selectTrack(st, t);
                        if (!st.playing) play(st);
                        syncPlayers(st);
                    };
                    UILabel row = button(s, parent, "", rx, ry, w - 6, 30, act);
                    row.setBackgroundColor(nr % 2 == 1 ? 0.086f : 0.055f, nr % 2 == 1 ? 0.098f : 0.063f, nr % 2 == 1 ? 0.13f : 0.086f, 1f);
                    row.setBorder(0);
                    float tw = w - 6;
                    UILabel c1 = child(s, row, String.valueOf(nr), 4, 0, 30, 30, 12);
                    c1.setTextAlign(TextAnchor.MiddleCenter);
                    UILabel c2 = child(s, row, shorten(t.title, 44), 40, 0, tw * 0.56f - 40, 30, 14);
                    UILabel c3 = child(s, row, shorten(t.artist, 26), tw * 0.58f, 0, tw * 0.30f, 30, 12);
                    UILabel c4 = child(s, row, Mp3Info.format(t.durationMs), tw - 70, 0, 60, 30, 12);
                    c4.setTextAlign(TextAnchor.MiddleRight);
                    for (UILabel c : new UILabel[] { c1, c3, c4 }) c.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                    for (UILabel c : new UILabel[] { c1, c2, c3, c4 }) s.actions.put(c.getID(), s.actions.get(row.getID()));
                    v.rows.put(t.key, new UILabel[] { row, c1, c2, c3, c4 });
                });
            }
            if (l.isEmpty()) {
                UILabel e = text(s, L(p, "Keine Titel. Der Admin legt MP3s in den Ordner Plugins/Musik/music (Unterordner = Playlists).",
                        "No tracks. The admin puts MP3s into Plugins/Musik/music (subfolders = playlists)."), lx + 12, 100, lw - 24, 60, 13);
                e.setTextWrap(true);
            }
            listBox(s, "tr", rows, lx + 6, 92, lw - 12, 300, 32);
        } finally {
            s.panel = panel;
            s.ox = ox;
            s.oy = oy;
        }
        for (Integer id : s.actions.keySet()) if (!before.contains(id)) v.trackActions.add(id);
    }

    /** Kleine Aktualisierung (jede Sekunde und nach jeder Aktion): nur was sich geaendert hat, wird gesendet. */
    private void updatePlayer(Session s) {
        PlayerView v = s.view;
        Station st = playerStation(s);
        if (st == null) {
            closeSession(s);
            return;
        }
        boolean listChanged = v != null && (!st.playlist.equals(v.builtPlaylist) || tracksOf(st) != v.listRef);
        if (v == null || (listChanged && (s.radioView || v.trackBox == null)) || v.builtRadio != s.radioView
                || (s.radioView && !java.util.Objects.equals(st.trackKey, v.builtKey))
                || !(isEnglish(s.player) ? "en" : "de").equals(v.builtLang) || isOwnerOrAdmin(s.player, stations.get(s.stationId)) != v.builtManage) {
            showPlayer(s);
            return;
        }
        if (listChanged) buildTracks(s, st, v);
        Player p = s.player;
        long now = System.currentTimeMillis();
        Library.Track t = currentTrack(st);
        List<Library.Track> l = v.listRef;
        int idx = t == null ? -1 : l.indexOf(t);
        boolean radio = t != null && t.url != null;
        Radio.Sender rs = radio ? radios.byKey(t.key) : null;
        setT(v, v.title, t == null ? L(p, "Keine Musik vorhanden", "No music available")
                : radio && rs != null && !rs.nowTitle.isEmpty() ? shorten(t.title + "  ·  " + rs.nowTitle, 64) : shorten(t.title, 60));
        setT(v, v.artist, t == null ? "" : radio && rs != null
                ? shorten(L(p, "Internetradio", "Internet radio") + (rs.format.isEmpty() ? "" : " · " + rs.format) + "  ·  "
                        + L(p, "Freigegeben von ", "Approved by ") + rs.approvedBy + L(p, " am ", " on ") + rs.date, 90)
                : shorten(t.artist, 70));
        setT(v, v.counter, radio ? (st.id == serverWideId && serverWide() == st ? L(p, "Internetradio · serverweit", "Internet radio · server-wide")
                : L(p, "Internetradio", "Internet radio"))
                : idx >= 0 ? L(p, "Titel " + (idx + 1) + " von " + l.size(), "Track " + (idx + 1) + " of " + l.size()) : "");
        boolean changing = st.playing && now < st.holdUntil;
        if (!java.util.Objects.equals(v.shown.get(v.header), changing ? "c" : "n")) {
            v.header.setText(changing ? "CHANGING RECORD …" : L(p, "JETZT LÄUFT", "NOW PLAYING"));
            v.header.setFontColor(changing ? 1f : 0.85f, changing ? 0.6f : 0.75f, changing ? 0.2f : 0.55f, 1f);
            v.shown.put(v.header, changing ? "c" : "n");
        }
        Station swSt = serverWide();
        String status = changing ? "Changing record …" : (!st.playing && t != null ? (st.elapsedMs > 0 ? L(p, "Pause", "Paused") : L(p, "Gestoppt", "Stopped")) : "");
        if (status.isEmpty() && t != null && !radio && !mp3Approved()) status = L(p, "Musik noch nicht vom Admin freigegeben", "Music not yet approved by an admin");
        if (status.isEmpty() && radio && radioOff.contains(p.getUID())) status = L(p, "Radio für dich aus (/music an)", "Radio off for you (/music on)");
        if (status.isEmpty() && swSt != null && swSt != st) status = L(p, "Stumm: serverweites Radio läuft", "Muted: server-wide radio is on");
        setT(v, v.status, status);
        long pos = t == null ? 0 : radio ? Math.max(0, st.position(now)) : Math.max(0, Math.min(st.position(now), t.durationMs));
        setT(v, v.time, t == null ? "" : Mp3Info.format(pos));
        setT(v, v.total, t == null ? "" : radio ? "LIVE" : Mp3Info.format(t.durationMs));
        int px = t == null || t.durationMs <= 0 ? 0 : Math.round(BAR_W * pos / (float) t.durationMs);
        if (px != v.fillPx) {
            v.fillPx = px;
            v.fill.setSize(Math.max(1, px), 8, false);
            v.knob.setPosition(BAR_X + px - 7 + s.ox, BAR_Y - 3 + s.oy, false);
            v.knob.setVisible(t != null && t.url == null && !s.radioView);
        }
        String hk = t == null ? null : t.key;
        if (!java.util.Objects.equals(hk, v.hlKey)) {
            UILabel[] old = v.hlKey == null ? null : v.rows.get(v.hlKey);
            if (old != null) {
                int nr = Integer.parseInt(old[1].getText().replaceAll("\\D", "").isEmpty() ? "1" : old[1].getText().replaceAll("\\D", ""));
                old[0].setBackgroundColor(nr % 2 == 1 ? 0.086f : 0.055f, nr % 2 == 1 ? 0.098f : 0.063f, nr % 2 == 1 ? 0.13f : 0.086f, 1f);
                old[0].setBorder(0);
                old[2].setFontColor(1f, 1f, 1f, 1f);
                old[1].setText(old[1].getText().replace("▶ ", ""));
            }
            UILabel[] neu = hk == null ? null : v.rows.get(hk);
            if (neu != null) {
                neu[0].setBackgroundColor(0.27f, 0.19f, 0.08f, 1f);
                neu[0].setBorder(1);
                neu[0].setBorderColor(0.75f, 0.45f, 0.12f, 1f);
                neu[2].setFontColor(1f, 0.86f, 0.67f, 1f);
                neu[1].setText("▶ " + neu[1].getText());
            }
            v.hlKey = hk;
        }
        if (v.playShown == null || v.playShown != st.playing) {
            setIcon(v.play, st.playing ? "pause" : "play", st.playing ? "||" : ">");
            highlight(v.play, true);
            v.playShown = st.playing;
        }
        if (v.modeShown != st.mode) {
            for (int i = 0; i < v.modeBtns.length; i++) if (v.modeBtns[i] != null) highlight(v.modeBtns[i], i == st.mode);
            v.modeShown = st.mode;
        }
        int vp = Math.round(100 * Math.min(1f, st.volume / 1.5f));
        if (vp != v.volPx) {
            v.volFill.setSize(Math.max(1, vp), 8, false);
            v.volPx = vp;
        }
        setT(v, v.volText, L(p, "Lautstärke ", "Volume ") + Math.round(st.volume * 100) + " %");
    }

    private static void setT(PlayerView v, UILabel l, String t) {
        if (t.equals(v.shown.get(l))) return;
        l.setText(t);
        v.shown.put(l, t);
    }

    /** Alle offenen Player-Fenster dieser Anlage sofort aktualisieren (andere Spieler sehen Aenderungen gleich). */
    private void syncPlayers(Station st) {
        for (Session x : new ArrayList<>(sessions.values())) {
            if (x.mode == Mode.PLAYER && x.stationId == st.id) updatePlayer(x);
            else if (x.miniTitle != null) updateMini(x);
        }
    }


    private void choosePlaylist(Station st, String name) {
        st.playlist = name;
        st.shuffleQueue.clear();
        if (!st.playing) {                               // angehalten: gleich den ersten Titel der Playlist bereitlegen
            List<Library.Track> l = tracksOf(st);
            if (!l.isEmpty() && !l.contains(lib.tracks.get(st.trackKey))) {
                st.trackKey = l.get(0).key;
                st.elapsedMs = 0;
                st.progressSent = -1;
            }
        }
        saveStation(st);
        syncPlayers(st);
    }

    // ---------------- Liste mit Scrollbalken (oder Blaettern, wenn scrollLists=false)

    private interface RowMaker {
        void make(UIElement parent, float x, float y, float w);
    }

    private void listBox(Session s, String id, List<RowMaker> rows, float x, float y, float w, float h, float rowH) {
        int fit = Math.max(1, (int) (h / rowH));
        if (rows.size() <= fit) {
            for (int i = 0; i < rows.size(); i++) rows.get(i).make(s.panel, x, y + i * rowH, w);
            return;
        }
        if (scrollLists) {
            UIScrollView sv = new UIScrollView(UIScrollView.ScrollViewMode.Vertical);
            sv.setPosition(x + s.ox, y + s.oy, false);
            sv.setSize(w, h, false);
            sv.setVerticalScrollerVisibility(UIScrollView.ScrollerVisibility.AlwaysVisible);
            sv.setHorizontalScrollerVisibility(UIScrollView.ScrollerVisibility.Hidden);
            sv.setMouseWheelScrollSize(scrollStep);
            s.panel.addChild(sv);
            for (RowMaker r : rows) {
                UIElement row = new UIElement();
                row.resetPosition();                                   // im Fluss: Zeilen untereinander
                row.setSize(w - 14, rowH, false);
                sv.addChild(row);
                r.make(row, 0, 0, w - 14);
            }
            return;
        }
        int pages = (rows.size() + fit - 1) / fit;
        int page = Math.max(0, Math.min(s.listPage.getOrDefault(id, 0), pages - 1));
        for (int i = page * fit; i < Math.min(rows.size(), page * fit + fit); i++) rows.get(i).make(s.panel, x, y + (i - page * fit) * rowH, w - 36);
        button(s, "▲", x + w - 30, y, 28, 28, page > 0 ? () -> { s.listPage.put(id, page - 1); refresh(s); } : null);
        UILabel pl = text(s, (page + 1) + "/" + pages, x + w - 34, y + h / 2 - 10, 36, 20, 10);
        pl.setTextAlign(TextAnchor.MiddleCenter);
        button(s, "▼", x + w - 30, y + h - 30, 28, 28, page < pages - 1 ? () -> { s.listPage.put(id, page + 1); refresh(s); } : null);
    }

    // ---------------- Seite "Anlage einstellen" (Besitzer und Admin)

    private void showManage(Session s) {
        Station st = stations.get(s.stationId);
        Player p = s.player;
        if (st == null || !isOwnerOrAdmin(p, st)) {
            closeSession(s);
            return;
        }
        leaveEditor(s);
        s.mode = Mode.MANAGE;
        s.backToManage = -1;
        shell(s, L(p, "Anlage einstellen", "Station settings"), "manage", null);
        float x = 18, w = 412, y = 52;
        columnLine(s);
        y = section(s, L(p, "KLANG", "SOUND"), x, y, w);
        y = stepper(s, L(p, "Hörradius", "Hearing radius"), Math.round(st.radius) + " m", x, y, w, () -> {
            st.radius = Math.max(minRadius, st.radius - (st.radius > 20 ? 5f : 2f));
            applyVolumeRadius(st);
            showManage(s);
        }, () -> {
            st.radius = Math.min(maxRadius, st.radius + (st.radius >= 20 ? 5f : 2f));
            applyVolumeRadius(st);
            showManage(s);
        });
        y = stepper(s, L(p, "Lautstärke", "Volume"), Math.round(st.volume * 100) + " %", x, y, w, () -> {
            st.volume = Math.max(0.1f, Math.round((st.volume - 0.1f) * 10f) / 10f);
            applyVolumeRadius(st);
            showManage(s);
        }, () -> {
            st.volume = Math.min(1.5f, Math.round((st.volume + 0.1f) * 10f) / 10f);
            applyVolumeRadius(st);
            showManage(s);
        });
        y = section(s, L(p, "WER DARF BEDIENEN?", "WHO MAY OPERATE IT?"), x, y + 14, w);
        UILabel r1 = button(s, L(p, "Nur ich + Admins", "Only me + admins"), x, y, 203, 34, () -> { st.shared = false; saveStation(st); showManage(s); });
        UILabel r2 = button(s, L(p, "Alle Spieler", "All players"), x + 209, y, 203, 34, () -> { st.shared = true; saveStation(st); showManage(s); });
        highlight(r1, !st.shared);
        highlight(r2, st.shared);
        y += 42;
        hint(s, L(p, "Aufstellen, verschieben und löschen dürfen immer nur der Besitzer und Admins.",
                "Only the owner and admins may place, move and delete it."), x, y, w, 36);

        x = 462;
        w = 428;
        y = section(s, L(p, "AUFSTELLUNG", "PLACEMENT"), x, 52, w);
        String[][] info = { { L(p, "Gerät", "Device"), modelLabel(p, st.model) }, { L(p, "Größe", "Size"), Math.round(st.scale * 100) + " %" },
                { L(p, "Platz", "Position"), "X " + Math.round(st.x) + "  ·  Y " + Math.round(st.y) + "  ·  Z " + Math.round(st.z) },
                { L(p, "Besitzer", "Owner"), st.ownerName } };
        for (String[] r : info) {
            text(s, r[0], x, y, 140, 28, 14);
            text(s, shorten(r[1], 34), x + 150, y, w - 150, 28, 14).setTextAlign(TextAnchor.MiddleRight);
            y += 30;
        }
        y += 8;
        UILabel eb = button(s, L(p, "Verschieben, drehen, Gerät, Größe …", "Move, rotate, device, size …"), x, y, w, 38, () -> {
            s.backToManage = st.id;
            editStation(s, st);
        });
        highlight(eb, true);
        y += 44;
        hint(s, L(p, "Öffnet den Editor mit Vorschau in der Welt.", "Opens the editor with a preview in the world."), x, y, w, 18);
        y = section(s, L(p, "ENTFERNEN", "REMOVE"), x, y + 36, w);
        boolean ask = ("st" + st.id).equals(s.confirmKey);
        UILabel del = button(s, ask ? L(p, "Wirklich löschen?", "Really delete?") : L(p, "Diese Anlage löschen", "Delete this station"), x, y, w, 36, () -> {
            if (!("st" + st.id).equals(s.confirmKey)) {
                s.confirmKey = "st" + st.id;
                showManage(s);
                return;
            }
            s.confirmKey = null;
            deleteStation(st);
            s.stationId = -1;
            if (canUse(p)) showMenu(s);
            else closeSession(s);
        });
        danger(del);
    }

    /** Editor fuer eine vorhandene Anlage, ausser jemand anderes hat ihn gerade offen. */
    private void editStation(Session s, Station st) {
        if (!isOwnerOrAdmin(s.player, st)) return;
        if (st.editingBy >= 0 && st.editingBy != s.player.getDbID()) {
            s.player.sendTextMessage(L(s, "Die Anlage wird gerade von jemand anderem bearbeitet.", "Someone else is editing this station."));
            return;
        }
        showEditor(s, st);
    }

    // ---- Bausteine der zweispaltigen Seiten (Spalten ab x = 18 und x = 462)

    private void columnLine(Session s) {
        text(s, "", 446, 60, 1, PH - 90, 1).setBackgroundColor(0.24f, 0.25f, 0.28f, 1f);
    }

    /** Ueberschrift eines Abschnitts; liefert die y-Position darunter. */
    private float section(Session s, String t, float x, float y, float w) {
        text(s, t, x, y, w, 22, 12).setFontColor(0.85f, 0.75f, 0.55f, 1f);
        return y + 28;
    }

    /** Grauer Hinweistext, umbrechend. */
    private void hint(Session s, String t, float x, float y, float w, float h) {
        UILabel l = text(s, t, x, y, w, Math.max(h, 20), 13);
        l.setTextWrap(true);
        l.setFontColor(0.63f, 0.65f, 0.69f, 1f);
    }

    /** Zeile "Text   − Wert +"; liefert die naechste y-Position. */
    private float stepper(Session s, String label, String value, float x, float y, float w, Runnable minus, Runnable plus) {
        text(s, label, x, y, w - 190, 32, 14);
        button(s, "−", x + w - 182, y, 46, 32, minus);
        text(s, value, x + w - 134, y, 86, 32, 15).setTextAlign(TextAnchor.MiddleCenter);
        button(s, "+", x + w - 46, y, 46, 32, plus);
        return y + 38;
    }

    /** Zeile "Text   an | aus"; liefert die naechste y-Position. */
    private float toggle(Session s, String label, float x, float y, float w, boolean on, java.util.function.Consumer<Boolean> set) {
        text(s, label, x, y, w - 170, 32, 14);
        UILabel a = button(s, L(s.player, "an", "on"), x + w - 160, y, 77, 32, () -> set.accept(true));
        UILabel b = button(s, L(s.player, "aus", "off"), x + w - 77, y, 77, 32, () -> set.accept(false));
        a.setFontSize(13);
        b.setFontSize(13);
        highlight(a, on);
        highlight(b, !on);
        return y + 38;
    }

    // ---------------- Seite "Meine Einstellungen": gilt nur fuer den Spieler selbst

    private void showMe(Session s) {
        leaveEditor(s);
        s.mode = Mode.ME;
        Player p = s.player;
        shell(s, L(p, "Meine Einstellungen", "My settings"), "me", null);
        float x = 18, w = 540, y = 52;
        hint(s, L(p, "Gilt nur für dich, auf allen Anlagen. Andere Spieler merken davon nichts.",
                "Applies only to you, on all stations. Other players do not notice."), x, y, w, 18);
        y = section(s, L(p, "LICHTSHOW FÜR MICH", "LIGHT SHOW FOR ME"), x, y + 30, w);
        int[] pref = lightPref(p);
        if (!p.isAdmin()) {                     // Admins stellen die Helligkeit an der Anlage selbst ein
            y = stepper(s, L(p, "Meine Lichtstärke", "My brightness"), pref[0] == 0 ? L(p, "aus", "off") : pref[0] + " %", x, y, w,
                    () -> { setPref(p, Math.max(0, pref[0] - 10), pref[1]); showMe(s); },
                    () -> { setPref(p, Math.min(100, pref[0] + 10), pref[1]); showMe(s); });
            hint(s, L(p, "100 % = so hell, wie der Besitzer es eingestellt hat. Gilt nicht für Anlagen, die du selbst bedienen darfst.",
                    "100 % = as bright as the owner set it. Does not apply to stations you may operate yourself."), x, y, w, 32);
            y += 42;
        }
        y = toggle(s, L(p, "Blitzeffekte", "Flash effects"), x, y, w, pref[1] == 0, v -> { setPref(p, pref[0], v ? 0 : 1); showMe(s); });
        hint(s, L(p, "Aus: nur sanfte Farbwechsel und langsame Bewegung statt Blitzen im Takt (bei Lichtempfindlichkeit).",
                "Off: only gentle colour changes and slow movement instead of flashes to the beat (if you are sensitive to light)."), x, y, w, 32);
        y = section(s, L(p, "INTERNETRADIO FÜR MICH", "INTERNET RADIO FOR ME"), x, y + 48, w);
        y = toggle(s, L(p, "Internetradio hören", "Listen to internet radio"), x, y, w, !radioOff.contains(p.getUID()), v -> {
            if (v) {
                radioOff.remove(p.getUID());
                radioSeen.add(p.getUID());                     // der Hinweis zur IP-Adresse steht direkt darunter
            } else {
                radioOff.add(p.getUID());
            }
            saveRadioPlayers();
            showMe(s);
        });
        hint(s, L(p, "Der Ton kommt direkt vom Sender, der dabei deine IP-Adresse sieht. Geht auch im normalen Chat: /music aus und /music an.",
                "The sound comes directly from the station, which sees your IP address. Also works in the normal chat: /music off and /music on."), x, y, w, 32);
        y = section(s, L(p, "SPRACHE", "LANGUAGE"), x, y + 48, w);
        UILabel de = button(s, "Deutsch", x, y, 160, 34, () -> { langs.put(p.getUID(), "de"); saveSettings(); showMe(s); });
        UILabel en = button(s, "English", x + 166, y, 160, 34, () -> { langs.put(p.getUID(), "en"); saveSettings(); showMe(s); });
        highlight(de, !isEnglish(p));
        highlight(en, isEnglish(p));
    }


    // ------------------------------------------------------------------ Discokugel: Licht und Kopplung

    boolean isDisco(Station st) {
        ModelRuntime.Def d = st == null ? null : models.def(st.model);
        return d != null && (d.data.disco || d.data.spotlight);
    }

    boolean isSpot(Station st) {
        ModelRuntime.Def d = st == null ? null : models.def(st.model);
        return d != null && d.data.spotlight;
    }

    static final int MAX_SPOTS = 10;

    /** Strahler, die dieser Anlage folgen (und die Anlage selbst, wenn sie ein Strahler ist), nach Nummer sortiert. */
    List<Station> spotGroup(Station src) {
        List<Station> g = new ArrayList<>();
        for (Station o : stations.values()) {
            if ((o == src || o.linkedTo == src.id) && isSpot(o)) g.add(o);
        }
        g.sort(Comparator.comparingInt(o -> o.id));
        return g;
    }

    int linkedSpots(Station src) {
        int n = 0;
        for (Station o : stations.values()) if (o.linkedTo == src.id && isSpot(o)) n++;
        return n;
    }

    /** Darf der Besitzer von a die Anlage b mitnutzen (eigene oder freigegebene)? Fuer automatisches Koppeln. */
    private static boolean ownerMayUse(Station a, Station b) {
        return b.shared || (a.ownerUid != null && a.ownerUid.equals(b.ownerUid));
    }

    /** Strahler ohne eigene Musik koppeln sich an die naechste spielende Anlage in der Naehe (abschaltbar). */
    private void autoLinkSpots() {
        for (Station st : stations.values()) {
            if (!st.autoLink || st.linkedTo >= 0 || st.playing || !isSpot(st)) continue;
            Station best = null;
            float bd = Float.MAX_VALUE;
            for (Station o : stations.values()) {
                if (o == st || o.linkedTo >= 0 || !o.playing || !ownerMayUse(st, o)) continue;
                float d = dist(st, o);
                if (d > linkRadius || d >= bd || linkedSpots(o) >= MAX_SPOTS) continue;
                best = o;
                bd = d;
            }
            if (best != null) {
                adoptShow(st, best);
                st.linkedTo = best.id;
                saveStation(st);
                log("Strahler #" + st.id + " automatisch mit Anlage #" + best.id + " (" + best.model + ") gekoppelt.");
            }
        }
    }

    /** Sichtbarkeit des Lichtkegels (Volumetrie): kraeftig und mit der Lichtstaerke der Anlage. */
    static float beamFog(Station st) {
        return Math.max(1f, 8.0f * st.lightLevel / 100f);
    }

    /**
     * Alle Einstellungen eines Strahlers uebernehmen. Einzige Ausnahme: die Neigung nur bei gleicher Aufstellung
     * (Boden / Wand / Decke), sonst wuerde z. B. ein Deckenstrahler mit "20 Grad nach oben" in die Decke leuchten.
     */
    static void copyShow(Station from, Station to) {
        to.lightLevel = from.lightLevel;
        to.lightMode = from.lightMode;
        to.lightEvery = from.lightEvery;
        to.lightShift = from.lightShift;
        to.colorMode = from.colorMode;
        to.chase = from.chase;
        to.beamVisible = from.beamVisible;
        to.swingMode = from.swingMode;
        to.swingDeg = from.swingDeg;
        to.beamAngle = from.beamAngle;
        if (to.model.equals(from.model)) to.tilt = from.tilt;
    }

    /** Alle Einstellungen eines Strahlers als Text (erkennt, ob auf der Lichtshow-Seite etwas geaendert wurde). */
    private static String showSig(Station st) {
        return st.id + ":" + st.lightLevel + "," + st.lightMode + "," + st.lightEvery + "," + st.lightShift + "," + st.colorMode + ","
                + st.chase + "," + st.beamVisible + "," + st.swingMode + "," + st.swingDeg + "," + st.beamAngle + "," + st.tilt;
    }

    /** Aenderung an einem gekoppelten Strahler auf alle anderen der Gruppe uebertragen (ausser "Gemeinsam einstellen" ist aus). */
    private void shareShow(Player p, Station st) {
        if (!st.groupEdit) return;
        for (Station o : spotGroup(discoSource(st))) {
            if (o == st || !o.groupEdit || !canControl(p, o)) continue;
            float tilt = o.tilt;
            int sm = o.swingMode, sd = o.swingDeg;
            copyShow(st, o);
            if (o.tilt != tilt) applySpot(o);
            else applyBeam(o);
            if (o.swingMode != sm || o.swingDeg != sd) swingReset(o);
        }
    }

    /** Neu gekoppelter Strahler: Einstellungen der Strahler uebernehmen, die schon an dieser Anlage haengen. */
    private void adoptShow(Station st, Station src) {
        if (!st.groupEdit) return;
        for (Station o : spotGroup(src)) {
            if (o == st || !o.groupEdit) continue;
            copyShow(o, st);
            applySpot(st);
            swingReset(st);
            return;
        }
    }

    /** Neigung geaendert: Kopf stellen und Kegel senden. */
    private void applySpot(Station st) {
        ModelRuntime.Def def = models.def(st.model);
        if (def == null) return;
        for (ModelRuntime.Parts pr : st.parts.values()) models.pose(st, def, pr);
        applyBeam(st);
    }

    /** Breite und Sichtbarkeit des Lichtkegels sofort an alle Zuschauer senden (Kopf bleibt in Bewegung). */
    private void applyBeam(Station st) {
        for (ModelRuntime.Parts pr : st.parts.values()) {
            for (net.risingworld.api.worldelements.Light li : pr.lights) {
                li.setSpotAngle(st.beamAngle);
                li.setSpotInnerAngle(st.beamAngle * 0.55f);
                li.setVolumetrics(st.beamVisible);
                if (st.beamVisible) li.setVolumetricsIntensity(beamFog(st));
            }
        }
        saveStation(st);
    }

    static float dist(Station a, Station b) {
        float dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Licht-Seite der Discokugel: "Fuer die Anlage" (wer sie bedienen darf) und "Fuer mich" (jeder). */
    private void showLight(Session s) {
        Station st = stations.get(s.stationId);
        Player p = s.player;
        if (st == null || !isDisco(st)) {
            closeSession(s);
            return;
        }
        leaveEditor(s);
        if (!canControl(p, st)) {                                    // Besucher: nur die eigenen Einstellungen
            showMe(s);
            return;
        }
        s.mode = Mode.LIGHT;
        boolean spot = isSpot(st);
        float rg = spot ? 40 : 42;
        if (spot) {                                                  // etwas geaendert: gilt fuer alle gekoppelten Strahler
            String sig = showSig(st);
            if (s.lightSig != null && s.lightSig.startsWith(st.id + ":") && !s.lightSig.equals(sig)) shareShow(p, st);
            s.lightSig = sig;
        }
        float W = 560;
        shell(s, L(p, "Lichtshow", "Light show"), "light", null);
        float y = 52;
        {
            UILabel h1 = text(s, L(p, "FÜR DIE ANLAGE  (gilt für alle Zuschauer)", "FOR THE STATION  (applies to all viewers)"), 18, y, W - 36, 24, 13);
            h1.setFontColor(0.85f, 0.75f, 0.55f, 1f);
            y += 32;
            text(s, L(p, "Lichtstärke", "Brightness"), 18, y, 200, 32, 14);
            button(s, "−", 300, y, 50, 32, () -> { st.lightLevel = Math.max(10, st.lightLevel - 10); if (spot) applyBeam(st); saveStation(st); showLight(s); });
            UILabel lv = text(s, st.lightLevel + " %", 354, y, 120, 32, 15);
            lv.setTextAlign(TextAnchor.MiddleCenter);
            button(s, "+", 478, y, 50, 32, () -> { st.lightLevel = Math.min(500, st.lightLevel + 10); if (spot) applyBeam(st); saveStation(st); showLight(s); });
            y += rg;
            text(s, L(p, "Lichtmodus", "Light mode"), 18, y, 200, 32, 14);
            String[] mn = { L(p, "Automatisch", "Automatic"), L(p, "Im Takt", "To the beat"), L(p, "Lautstärke", "By volume") };
            float bx = 190;
            for (int m = 0; m < 3; m++) {
                final int mm = m;
                UILabel b = button(s, mn[m], bx, y, 110, 32, () -> { st.lightMode = mm; saveStation(st); showLight(s); });
                b.setFontSize(13);
                highlight(b, st.lightMode == m);
                bx += 114;
            }
            y += rg;
            text(s, L(p, "Wechsel", "Change"), 18, y, 170, 32, 14);
            int[] ev = { 1, 2, 4, 8, 16 };
            String[] en = { L(p, "jeder Schlag", "every beat"), L(p, "jeder 2.", "every 2nd"), L(p, "jeder 4.", "every 4th"),
                    L(p, "jeder 8.", "every 8th"), L(p, "jeder 16.", "every 16th") };
            bx = 130;
            for (int k = 0; k < ev.length; k++) {
                final int e = ev[k];
                UILabel b = button(s, en[k], bx, y, k == 0 ? 102 : 70, 32, () -> { st.lightEvery = e; saveStation(st); showLight(s); });
                b.setFontSize(12);
                highlight(b, st.lightEvery == e);
                bx += (k == 0 ? 102 : 70) + 4;
            }
            y += rg;
            text(s, L(p, "Versatz (½ Schlag)", "Offset (½ beat)"), 18, y, 200, 32, 14);
            onOff(s, y, st.lightShift, v -> { st.lightShift = v; saveStation(st); showLight(s); });
            y += rg;
            if (spot) {
                text(s, L(p, "Lichtkegel", "Beam width"), 18, y, 200, 32, 14);
                button(s, "−", 300, y, 50, 30, () -> { st.beamAngle = Math.max(10, st.beamAngle - 5); applyBeam(st); showLight(s); });
                UILabel bv = text(s, st.beamAngle + "°", 354, y, 120, 30, 15);
                bv.setTextAlign(TextAnchor.MiddleCenter);
                button(s, "+", 478, y, 50, 30, () -> { st.beamAngle = Math.min(90, st.beamAngle + 5); applyBeam(st); showLight(s); });
                y += rg;
                text(s, L(p, "Neigung", "Tilt"), 18, y, 200, 32, 14);
                button(s, "−", 300, y, 50, 30, () -> { st.tilt = Math.max(-90f, st.tilt - 10f); applySpot(st); showLight(s); });
                UILabel tv = text(s, Math.round(st.tilt) + "°", 354, y, 120, 30, 15);
                tv.setTextAlign(TextAnchor.MiddleCenter);
                button(s, "+", 478, y, 50, 30, () -> { st.tilt = Math.min(90f, st.tilt + 10f); applySpot(st); showLight(s); });
                y += rg;
                text(s, L(p, "Farben", "Colours"), 18, y, 200, 32, 14);
                UILabel c0 = button(s, L(p, "alle gleich", "all the same"), 300, y, 112, 30, () -> { st.colorMode = 0; saveStation(st); showLight(s); });
                UILabel c1 = button(s, L(p, "wechselnd", "alternating"), 416, y, 112, 30, () -> { st.colorMode = 1; saveStation(st); showLight(s); });
                c0.setFontSize(13);
                c1.setFontSize(13);
                highlight(c0, st.colorMode == 0);
                highlight(c1, st.colorMode == 1);
                y += rg;
                text(s, L(p, "Lauflicht", "Chaser"), 18, y, 200, 32, 14);
                onOff(s, y, st.chase, v -> { st.chase = v; saveStation(st); showLight(s); });
                y += rg;
                text(s, L(p, "Lichtkegel sichtbar", "Visible beam"), 18, y, 200, 32, 14);
                onOff(s, y, st.beamVisible, v -> { st.beamVisible = v; applyBeam(st); showLight(s); });
                y += 30;
                UILabel vh = text(s, L(p, "Sichtbare Lichtkegel kosten Leistung, besonders bei mehreren Strahlern.",
                        "Visible beams cost performance, especially with several spotlights."), 18, y, W - 36, 16, 12);
                vh.setFontColor(0.9f, 0.7f, 0.4f, 1f);
                y += 24;
                text(s, L(p, "Automatisch koppeln", "Link automatically"), 18, y, 200, 32, 14);
                onOff(s, y, st.autoLink, v -> { st.autoLink = v; saveStation(st); showLight(s); });
                y += rg;
            } else {
                text(s, L(p, "Qualität", "Quality"), 18, y, 200, 32, 14);
                String[] qn = { L(p, "Niedrig", "Low"), L(p, "Mittel", "Medium"), L(p, "Hoch", "High") };
                bx = 190;
                for (int q = 0; q < 3; q++) {
                    final int qq = q;
                    UILabel b = button(s, qn[q], bx, y, 110, 32, () -> {
                        if (st.lightQuality == qq) return;
                        st.lightQuality = qq;
                        saveStation(st);
                        removeAllObjects(st);                    // Lichter neu aufbauen (Anzahl je Stufe), beim naechsten Takt wieder da
                        showLight(s);
                    });
                    b.setFontSize(13);
                    highlight(b, st.lightQuality == q);
                    bx += 114;
                }
                y += 34;
                UILabel qi = text(s, L(p, "Hoch: 3 Farben, Lichtpunkte · Mittel: 1 Farbe, Lichtpunkte · Niedrig: nur farbiges Raumlicht",
                        "High: 3 colours, light spots · Medium: 1 colour, light spots · Low: coloured room light only"), 18, y, 860, 18, 12);
                qi.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                y += 28;
            }
            ModelData.MatAnim ga = glowAnim(models.def(st.model));
            if (ga != null && !spot) y = glowRows(s, st, ga, y);
            Station src = st.linkedTo >= 0 ? stations.get(st.linkedTo) : null;
            if (src != null) {
                text(s, "🔗 " + L(p, "Gekoppelt mit ", "Linked to ") + modelLabel(p, src.model) + " (" + Math.round(dist(st, src)) + " m)",
                        18, y, 330, 32, 14);
                button(s, L(p, "Entkoppeln", "Unlink"), 360, y, 168, 32, () -> {
                    st.linkedTo = -1;
                    st.autoLink = false;                     // nicht gleich wieder automatisch koppeln
                    st.playing = false;
                    st.runningSince = -1;
                    saveStation(st);
                    showLight(s);
                });
            } else {
                button(s, "🔗 " + L(p, "Mit Anlage koppeln …", "Link to a station …"), 18, y, W - 36, 32, () -> showLink(s));
            }
            y += 50;
        }
        if (spot) spotColumn(s, st);                                 // rechte Spalte: Bewegung im Takt
        else {
            section(s, L(p, "FÜR MICH", "FOR ME"), 590, 52, 300);
            hint(s, L(p, "Blitzeffekte stellt jeder Spieler für sich unter „Meine Einstellungen“ ein.",
                    "Every player sets flash effects for themselves under \"My settings\"."), 590, 80, 300, 36);
        }
    }

    /** Strahler, rechte Spalte der Lichtshow-Seite: Bewegung im Takt und Gruppe. */
    private void spotColumn(Session s, Station st) {
        Player p = s.player;
        float x = 576, w = 314, y = 52, h = (w - 6) / 2;
        UILabel sep = text(s, "", 561, 60, 1, PH - 90, 1);
        sep.setBackgroundColor(0.24f, 0.25f, 0.28f, 1f);
        UILabel h1 = text(s, L(p, "BEWEGUNG IM TAKT", "MOVEMENT TO THE BEAT"), x, y, w, 24, 13);
        h1.setFontColor(0.85f, 0.75f, 0.55f, 1f);
        y += 32;
        String[] mn = { L(p, "aus", "off"), L(p, "gemeinsam", "together"), L(p, "gegenläufig", "opposite"), L(p, "Welle", "wave") };
        for (int k = 0; k < 4; k++) {
            final int m = k;
            UILabel b = button(s, mn[k], x + (k % 2) * (h + 6), y + (k / 2) * 36, h, 30, () -> { st.swingMode = m; saveStation(st); swingReset(st); showLight(s); });
            b.setFontSize(13);
            highlight(b, st.swingMode == m);
        }
        y += 82;
        text(s, L(p, "Schwenk auf / ab", "Swing up / down"), x, y, 140, 30, 14);
        button(s, "−", x + 144, y, 44, 30, () -> { st.swingDeg = Math.max(5, st.swingDeg - 5); saveStation(st); swingReset(st); showLight(s); });
        UILabel dv = text(s, "± " + st.swingDeg + "°", x + 190, y, 78, 30, 15);
        dv.setTextAlign(TextAnchor.MiddleCenter);
        button(s, "+", x + 270, y, 44, 30, () -> { st.swingDeg = Math.min(60, st.swingDeg + 5); saveStation(st); swingReset(st); showLight(s); });
        y += 38;
        String[] hint = {
                L(p, "Der Kopf hebt und senkt sich um die", "The head moves up and down around the"),
                L(p, "eingestellte Neigung. Tempo: „Wechsel“.", "tilt you set. Speed: \"Change\"."),
                L(p, "Gegenläufig und Welle: gekoppelte Strahler", "Opposite and wave: linked spotlights"),
                L(p, "bewegen sich versetzt, wie beim Lauflicht.", "move staggered, like the chaser.") };
        for (String l : hint) {
            UILabel t = text(s, l, x, y, w, 17, 12);
            t.setFontColor(0.63f, 0.65f, 0.69f, 1f);
            y += 17;
        }
        y += 14;
        int linked = spotGroup(discoSource(st)).size();
        if (linked > 1) {
            text(s, L(p, "Gemeinsam einstellen", "Set up together"), x, y, 168, 30, 14);
            UILabel g1 = button(s, L(p, "an", "on"), x + 174, y, 67, 30, () -> { st.groupEdit = true; saveStation(st); showLight(s); });
            UILabel g2 = button(s, L(p, "aus", "off"), x + 247, y, 67, 30, () -> { st.groupEdit = false; saveStation(st); showLight(s); });
            g1.setFontSize(13);
            g2.setFontSize(13);
            highlight(g1, st.groupEdit);
            highlight(g2, !st.groupEdit);
            y += 34;
            for (String l : new String[] { L(p, "An: Jede Änderung hier gilt für alle " + linked + " Strahler.", "On: every change here applies to all " + linked + " spotlights."),
                    L(p, "Neigung nur bei gleicher Aufstellung.", "Tilt only for the same kind of mounting.") }) {
                UILabel ah = text(s, l, x, y, w, 17, 12);
                ah.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                y += 17;
            }
        }
        y = section(s, L(p, "FÜR MICH", "FOR ME"), x, y + 20, w);
        hint(s, L(p, "Blitzeffekte stellt jeder Spieler für sich unter „Meine Einstellungen“ ein.",
                "Every player sets flash effects for themselves under \"My settings\"."), x, y - 4, w, 36);
    }

    /** Geaenderte Bewegung sofort zeigen (nicht erst beim naechsten Schlag). */
    private void swingReset(Station st) {
        for (ModelRuntime.Parts pr : st.parts.values()) {
            if (pr.swingStep != Long.MIN_VALUE) pr.swingStep = Long.MIN_VALUE + 1;
        }
    }

    private static final int[] GLOW_PRESETS = { -1, 0xFFFFFF, 0xFF2020, 0xFF8C00, 0xFFE000, 0x20FF40, 0x20E8FF, 0x3060FF, 0xFF30E0 };

    /** Leuchtkugel: Farbe der Leuchtpunkte (Vorgaben + R/G/B) und Farbwechsel mit den Lichtern. */
    private float glowRows(Session s, Station st, ModelData.MatAnim ga, float y) {
        Player p = s.player;
        float[] cur = glowRGB(st, ga, models.def(st.model));
        int curRGB = (Math.round(cur[0] * 255) << 16) | (Math.round(cur[1] * 255) << 8) | Math.round(cur[2] * 255);
        Runnable changed = () -> { st.glowKeys.clear(); saveStation(st); showLight(s); };
        text(s, L(p, "Leuchtfarbe", "Glow colour"), 18, y, 130, 30, 14);
        float bx = 150;
        for (int k = 0; k < GLOW_PRESETS.length; k++) {
            final int pc = GLOW_PRESETS[k];
            float[] c = pc < 0 ? ga.colors[0] : new float[] { ((pc >> 16) & 255) / 255f, ((pc >> 8) & 255) / 255f, (pc & 255) / 255f };
            boolean sel = pc < 0 ? st.glowColor < 0 : st.glowColor == pc;
            UILabel b = button(s, sel ? "✓" : "", bx, y, 38, 30, () -> { st.glowColor = pc; changed.run(); });
            b.setBackgroundColor(c[0], c[1], c[2], 1f);
            b.setFontColor(0f, 0f, 0f, 1f);
            b.setFontSize(16);
            if (sel) b.setBorderColor(1f, 1f, 1f, 1f);
            bx += 42;
        }
        y += 38;
        text(s, "R / G / B", 18, y, 130, 30, 14);
        String[] nm = { "R", "G", "B" };
        for (int ch = 0; ch < 3; ch++) {
            final int sh = 16 - 8 * ch;
            float gx = 150 + ch * 128;
            int val = (curRGB >> sh) & 255;
            button(s, "−", gx, y, 30, 30, () -> { int v = Math.max(0, val - 15); st.glowColor = (curRGB & ~(255 << sh)) | (v << sh); changed.run(); });
            UILabel vl = text(s, nm[ch] + " " + val, gx + 32, y, 56, 30, 13);
            vl.setTextAlign(TextAnchor.MiddleCenter);
            button(s, "+", gx + 90, y, 30, 30, () -> { int v = Math.min(255, val + 15); st.glowColor = (curRGB & ~(255 << sh)) | (v << sh); changed.run(); });
        }
        y += 38;
        text(s, L(p, "Farbe wechselt mit Licht", "Colour follows lights"), 18, y, 270, 30, 14);
        onOff(s, y, st.glowSync, v -> { st.glowSync = v; st.sparkBeat = -2; st.sparkAt = 0; changed.run(); });
        y += 32;
        UILabel gh = text(s, L(p, "Gilt für die Leuchtpunkte auf der Kugel. Mit Farbwechsel höchstens 1× pro Sekunde (je eine Zeile im Server-Log).",
                "Applies to the glowing dots on the ball. With colour change at most once per second (one server log line each)."), 18, y, 860, 18, 12);
        gh.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        return y + 26;
    }

    /** Schalter als zwei Knoepfe "an" / "aus": der aktive ist orange (wie bei allen Auswahlen). */
    private void onOff(Session s, float y, boolean on, java.util.function.Consumer<Boolean> set) {
        UILabel a = button(s, L(s.player, "an", "on"), 300, y, 112, 30, () -> set.accept(true));
        UILabel b = button(s, L(s.player, "aus", "off"), 416, y, 112, 30, () -> set.accept(false));
        a.setFontSize(13);
        b.setFontSize(13);
        highlight(a, on);
        highlight(b, !on);
    }

    private void setPref(Player p, int level, int flashOff) {
        lightPrefs.put(p.getUID(), new int[] { level, flashOff });
        saveLightPrefs();
        for (Station st : stations.values()) {                        // sofort neu senden
            for (ModelRuntime.Parts pr : st.parts.values()) {
                pr.discoBeat = -2;
                pr.discoNext = 0;
            }
        }
    }

    /** Liste der Anlagen im Umkreis, an die die Kugel gekoppelt werden kann. */
    private void showLink(Session s) {
        Station st = stations.get(s.stationId);
        Player p = s.player;
        if (st == null || !canControl(p, st)) {
            closeSession(s);
            return;
        }
        s.mode = Mode.LINK;
        float W = 640;
        shell(s, L(p, "Mit Anlage koppeln", "Link to a station"), "light", () -> showLight(s));
        List<Station> cand = new ArrayList<>();
        for (Station o : stations.values()) {
            if (o == st || o.linkedTo >= 0 || !canControl(p, o)) continue;
            if (dist(st, o) <= linkRadius) cand.add(o);
        }
        cand.sort(Comparator.comparingDouble(o -> dist(st, o)));
        UILabel info = text(s, L(p, "Anlagen bis " + Math.round(linkRadius) + " m, die du bedienen darfst. Die Kugel folgt dann Titel und Takt.",
                "Stations within " + Math.round(linkRadius) + " m that you may operate. The ball then follows track and beat."), 18, 60, W - 36, 22, 12);
        info.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        float y = 92;
        if (cand.isEmpty()) {
            text(s, L(p, "Keine passende Anlage in der Nähe.", "No suitable station nearby."), 18, y, W - 36, 32, 14);
            return;
        }
        List<RowMaker> rows = new ArrayList<>();
        for (Station o : cand) {
            float d = dist(st, o);
            Library.Track t = o.playing ? currentTrack(o) : null;
            String state = t != null ? L(p, "läuft: ", "playing: ") + shorten(t.title, 28) : L(p, "gestoppt", "stopped");
            String hear = d > fadeEnd(o) ? "  ·  " + L(p, "Ton hier nicht hörbar", "sound not audible here") : "";
            boolean full = isSpot(st) && linkedSpots(o) >= MAX_SPOTS;
            if (full) hear += "  ·  " + L(p, "voll (" + MAX_SPOTS + " Strahler)", "full (" + MAX_SPOTS + " spotlights)");
            String line = modelLabel(p, o.model) + "  –  " + Math.round(d) + " m  –  " + state + hear;
            rows.add((parent, rx, ry, rw) -> button(s, parent, line, rx, ry, rw - 6, 34, full ? null : () -> {
                Station tgt = stations.get(o.id);
                if (tgt == null || !canControl(p, tgt) || dist(st, tgt) > linkRadius) return;
                if (isSpot(st) && linkedSpots(tgt) >= MAX_SPOTS) return;
                if (isSpot(st)) adoptShow(st, tgt);
                st.linkedTo = tgt.id;
                stopAllSounds(st);
                saveStation(st);
                log(p.getName() + ": Discokugel #" + st.id + " mit Anlage #" + tgt.id + " (" + tgt.model + ") gekoppelt.");
                showLight(s);
            }).setFontSize(13));
        }
        listBox(s, "link", rows, 18, y, 700, PH - 110 - y, 40);
    }

    // ------------------------------------------------------------------ Oberflaeche (/music)

    private enum Mode { MENU, EDIT, ME, CONSENT, PLAYER, MANAGE, LIGHT, LINK, RADIO, ADMIN, RADIO_ADD, MP3_OK, RADIO_ACK }

    private static final class Session {
        boolean escBlocked;                                   // ESC fuer das Spiel gesperrt, solange ein Fenster offen ist
        float ox, oy;                                         // Versatz des Inhalts im einheitlichen Fenster
        boolean keepEscBlocked;                               // per ESC geschlossen: Freigabe erst nach dem Loslassen
        final Player player;
        Mode mode = Mode.MENU;
        UILabel panel;
        final Map<Integer, Runnable> actions = new HashMap<>();
        final Map<Integer, java.util.function.Consumer<PlayerUIElementClickEvent>> evActions = new HashMap<>();
        int stationId = -1;       // Player-Fenster: welche Anlage
        PlayerView view;
        final Map<String, Integer> listPage = new HashMap<>();
        UILabel miniTitle, miniPlay;        // kleiner Player links im Menue (alle Seiten ausser Musik / Internetradio)
        String miniShown;
        String confirmKey;
        // Editor
        Station draft;
        Station original;     // null = neue Anlage
        ModelRuntime.Parts preview;
        int stepIdx = 1;
        final Set<Key> held = new HashSet<>();
        final Map<Key, Long> pressedAt = new HashMap<>();
        boolean keysActive;
        UILabel posLabel;
        Runnable afterConsent;   // was nach der Bestaetigung geoeffnet wird
        int backToManage = -1;   // aus "Verwaltung der Anlage" geoeffnet: Zurueck/Abbrechen fuehrt dorthin
        // Internetradio / Admin
        boolean ticked;                     // Haekchen der Bestaetigung gesetzt
        boolean confirmSw;                  // Rueckfrage "serverweit abspielen" offen
        String lightSig;                    // Lichtshow-Seite: zuletzt gezeigte Einstellungen des Strahlers
        boolean radioView;                  // Player-Fenster zeigt die Senderliste statt Playlists/Titel
        Runnable afterRadioAck;             // nach dem Radio-Hinweis zurueck (z. B. ins Player-Fenster)
        net.risingworld.api.ui.UITextField nameField, urlField;
        String radioName = "", radioUrl = "";
        Radio.Check check;                  // Ergebnis des Sendertests
        boolean testing;
        Runnable afterApprove;              // nach der MP3-Freigabe

        Session(Player p) {
            player = p;
        }
    }

    private UILabel newPanel(float w, float h) {
        UILabel panel = new UILabel();
        panel.setSize(w, h, false);
        panel.setPosition(1, 5, true);
        panel.setBackgroundColor(0.08f, 0.09f, 0.12f, 0.92f);
        panel.setBorder(2);
        panel.setBorderColor(0.85f, 0.55f, 0.2f, 1f);
        return panel;
    }

    private void swapPanel(Session s, UILabel panel) {
        if (s.panel != null) {
            try { s.player.removeUIElement(s.panel); } catch (Exception e) { /* ignorieren */ }
        }
        s.ox = 0;
        s.oy = 0;
        s.actions.clear();
        s.evActions.clear();
        s.miniTitle = null;
        s.miniPlay = null;
        s.miniShown = null;
        s.panel = panel;
        s.player.addUIElement(panel);
        if (!s.escBlocked) {
            // ESC soll nur unser Fenster schliessen und nicht zusaetzlich das Spielmenue oeffnen. Das Plugin
            // bekommt die Taste trotzdem (registerKeys), das Spiel verarbeitet sie solange nicht.
            try {
                s.player.disableClientsideInput("Menu");   // nur die Menue-Aktion, ESC bleibt fuer Konsole/Chat nutzbar
                s.escBlocked = true;
            } catch (Throwable e) {
                // aeltere Spielversion: dann eben mit Spielmenue
            }
        }
    }

    /** Rueckfrage-Fenster ohne Menue (Bestaetigungen): Titel, "X", Inhalt (cw breit) mittig, Fusszeile. */
    private void frame(Session s, String title, float cw, Runnable close) {
        frame(s, title, cw, DH, close);
    }

    private void frame(Session s, String title, float cw, float h, Runnable close) {
        swapPanel(s, newPanel(DW, h));
        UILabel head = text(s, "<color=#D9BF8C><size=20><b>" + esc(title) + "</b></size></color>", 18, 10, 700, 32, 13);
        head.setRichTextEnabled(true);
        UILabel x = button(s, "X", DW - 60, 12, 42, 30, close != null ? close : () -> closeSession(s));
        danger(x);
        text(s, "", 14, 50, DW - 28, 1, 1).setBackgroundColor(0.24f, 0.25f, 0.28f, 1f);
        decorate(s, DW, h);
        s.ox = Math.max(0, (DW - cw) / 2);
        s.oy = 10;
    }

    /**
     * Das Hauptfenster: links das feste Menue, rechts der Inhalt der Seite. Danach gelten alle Koordinaten ab der
     * linken oberen Ecke des Inhalts (CW breit). back: nur bei Unterseiten ein Knopf "Zurueck".
     */
    private void shell(Session s, String title, String active, Runnable back) {
        swapPanel(s, newPanel(PW, PH));
        buildNav(s, active);
        s.ox = NAV;
        UILabel head = text(s, "<color=#D9BF8C><size=20><b>" + esc(title) + "</b></size></color>", 18, 10, 560, 32, 13);
        head.setRichTextEnabled(true);
        UILabel x = button(s, "X", CW - 60, 12, 42, 30, () -> closeSession(s));
        danger(x);
        if (back != null) button(s, L(s, "Zurück", "Back"), CW - 170, 12, 100, 30, back);
        text(s, "", 14, 50, CW - 28, 1, 1).setBackgroundColor(0.24f, 0.25f, 0.28f, 1f);
        s.oy = 10;
    }

    /** Die Anlage, fuer die das Menue gilt: die gewaehlte, sonst die zuletzt bediente, sonst die naechste. */
    private Station navStation(Session s) {
        Player p = s.player;
        Station st = stations.get(s.stationId);
        if (st != null && (canControl(p, st) || isDisco(st))) return st;
        Integer lp = lastPlayer.get(p.getDbID());
        st = lp == null ? null : stations.get(lp);
        if (st == null || !canControl(p, st)) {
            st = null;
            for (Station o : byDistance(p)) if (canControl(p, o)) { st = o; break; }
        }
        s.stationId = st == null ? -1 : st.id;
        return st;
    }

    private static float distTo(float[] pos, Station st) {
        float dx = st.x - pos[0], dy = st.y - pos[1], dz = st.z - pos[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Alle Anlagen, naechste zuerst. */
    private List<Station> byDistance(Player p) {
        Vector3f v = p.getPosition();
        float[] pos = { v.x, v.y, v.z };
        List<Station> l = new ArrayList<>(stations.values());
        l.sort(Comparator.comparingDouble(o -> distTo(pos, o)));
        return l;
    }

    private void buildNav(Session s, String active) {
        Player p = s.player;
        Station st = navStation(s);
        text(s, "", 2, 2, NAV - 3, PH - 4, 1).setBackgroundColor(0.055f, 0.063f, 0.086f, 1f);
        text(s, "", NAV - 1, 2, 1, PH - 4, 1).setBackgroundColor(0.24f, 0.25f, 0.28f, 1f);
        UILabel name = text(s, "<b>" + esc(st == null ? L(p, "Keine Anlage", "No station") : shorten(modelLabel(p, st.model), 21)) + "</b>", 14, 8, NAV - 26, 26, 16);
        name.setRichTextEnabled(true);
        name.setFontColor(0.85f, 0.75f, 0.55f, 1f);
        text(s, st == null ? L(p, "Stelle zuerst eine auf.", "Place one first.") : shorten(st.ownerName, 14) + "  ·  Radius " + Math.round(st.radius) + " m",
                14, 34, NAV - 26, 18, 12).setFontColor(0.63f, 0.65f, 0.69f, 1f);
        boolean ctl = st != null && canControl(p, st);
        float y = 62;
        text(s, L(p, "DIESE ANLAGE", "THIS STATION"), 14, y, NAV - 26, 18, 12).setFontColor(0.63f, 0.65f, 0.69f, 1f);
        y += 22;
        y = navItem(s, L(p, "Musik (MP3)", "Music (MP3)"), y, active.equals("mp3"), !ctl ? null : x -> { x.radioView = false; showPlayer(x); });
        y = navItem(s, L(p, "Internetradio", "Internet radio"), y, active.equals("radio"), !ctl ? null : x -> { x.radioView = true; showPlayer(x); });
        y = navItem(s, L(p, "Lichtshow", "Light show"), y, active.equals("light"), !ctl || !isDisco(st) ? null : this::showLight);
        if (canUse(p) || (st != null && isOwnerOrAdmin(p, st))) {
            y = navItem(s, L(p, "Anlage einstellen", "Station settings"), y, active.equals("manage"),
                    st == null || !isOwnerOrAdmin(p, st) ? null : this::showManage);
        }
        y += 10;
        text(s, L(p, "ALLGEMEIN", "GENERAL"), 14, y, NAV - 26, 18, 12).setFontColor(0.63f, 0.65f, 0.69f, 1f);
        y += 22;
        if (canUse(p)) {
            y = navItem(s, p.isAdmin() ? L(p, "Alle Anlagen", "All stations") : L(p, "Meine Anlagen", "My stations"), y, active.equals("menu"), this::showMenu);
            y = navItem(s, L(p, "Neue Anlage", "New station"), y, false,
                    !p.isAdmin() && countOwned(p.getUID()) >= maxPerPlayer ? null : x -> { x.backToManage = -1; showEditor(x, null); });
        }
        y = navItem(s, L(p, "Meine Einstellungen", "My settings"), y, active.equals("me"), this::showMe);
        if (p.isAdmin()) navItem(s, "Admin", y, active.equals("admin"), this::showAdmin);
        Station ps = ctl ? playerStation(s) : null;
        if (ps != null && !active.equals("mp3") && !active.equals("radio")) buildMini(s, ps);
        addFlag(s, false, 14, PH - 30);
        addFlag(s, true, 50, PH - 30);
        UILabel c = text(s, "by SUF ツ  v" + VERSION, NAV - 126, PH - 28, 114, 16, 11);
        c.setTextAlign(TextAnchor.MiddleRight);
        c.setFontColor(0.55f, 0.58f, 0.65f, 0.85f);
    }

    /** Menuepunkt links; action == null: ausgegraut. */
    private float navItem(Session s, String label, float y, boolean on, java.util.function.Consumer<Session> action) {
        Player p = s.player;
        int sid = s.stationId;
        Runnable run = action == null ? null : () -> {
            s.confirmKey = null;
            s.confirmSw = false;
            if (!hasConsent(p)) {                                    // Spieler-Bestaetigung eingeschaltet und noch offen
                askConsent(p, () -> { Session n = openSession(p); n.stationId = sid; action.accept(n); });
                return;
            }
            action.accept(s);
        };
        UILabel b = button(s, "", 12, y, NAV - 25, 36, run);
        UILabel l = child(s, b, label, 12, 0, NAV - 40, 36, 14);
        if (run == null) {
            b.setBackgroundColor(0.1f, 0.1f, 0.115f, 1f);
            b.setBorderColor(0.2f, 0.19f, 0.18f, 1f);
            l.setFontColor(0.42f, 0.43f, 0.46f, 1f);
            l.setClickable(false);
        } else {
            s.actions.put(l.getID(), s.actions.get(b.getID()));
            highlight(b, on);
        }
        return y + 41;
    }

    private void buildMini(Session s, Station ps) {
        Player p = s.player;
        float y = PH - 164;
        UILabel box = text(s, "", 12, y, NAV - 25, 124, 1);
        box.setBackgroundColor(0.10f, 0.114f, 0.15f, 1f);
        box.setBorder(1);
        box.setBorderColor(0.24f, 0.25f, 0.28f, 1f);
        text(s, L(p, "JETZT LÄUFT", "NOW PLAYING"), 22, y + 6, NAV - 46, 16, 12).setFontColor(0.85f, 0.75f, 0.55f, 1f);
        s.miniTitle = text(s, "", 22, y + 25, NAV - 46, 50, 12);
        s.miniTitle.setTextWrap(true);
        float bw = 53;
        iconButton(s, "prev", "|<", 20, y + 82, bw, 34, () -> { advance(ps, -1, false); syncPlayers(ps); updateMini(s); });
        s.miniPlay = iconButton(s, "play", ">", 20 + bw + 6, y + 82, bw, 34, () -> {
            if (ps.playing) {
                stopFading(ps);
                pause(ps);
            } else {
                play(ps);
            }
            syncPlayers(ps);
            updateMini(s);
        });
        iconButton(s, "next", ">|", 20 + 2 * (bw + 6), y + 82, bw, 34, () -> { advance(ps, 1, false); syncPlayers(ps); updateMini(s); });
        updateMini(s);
    }

    private void updateMini(Session s) {
        if (s.miniTitle == null) return;
        Station ps = playerStation(s);
        if (ps == null) return;
        Library.Track t = currentTrack(ps);
        Radio.Sender rs = t != null && t.url != null ? radios.byKey(t.key) : null;
        String title = t == null ? "–" : shorten(rs != null && !rs.nowTitle.isEmpty() ? t.title + " · " + rs.nowTitle : full(t), 44);
        String sig = ps.playing + "|" + title;
        if (sig.equals(s.miniShown)) return;
        s.miniShown = sig;
        s.miniTitle.setText(title);
        setIcon(s.miniPlay, ps.playing ? "pause" : "play", ps.playing ? "||" : ">");
        highlight(s.miniPlay, ps.playing);
    }

    private UILabel text(Session s, String t, float x, float y, float w, float h, float size) {
        UILabel l = new UILabel(t);
        l.setPosition(x + s.ox, y + s.oy, false);
        l.setSize(w, h, false);
        l.setFontSize(size);
        l.setFontColor(1f, 1f, 1f, 1f);
        l.setTextAlign(TextAnchor.MiddleLeft);
        s.panel.addChild(l);
        return l;
    }

    private static long clickGuardNanos = 250_000_000L;

    private static Runnable once(Runnable r) {
        final long[] last = { 0L };
        return () -> {
            long now = System.nanoTime();
            if (last[0] != 0L && now - last[0] < clickGuardNanos) return;     // doppelt gemeldete Klicks
            last[0] = now;
            r.run();
        };
    }

    private UILabel button(Session s, String t, float x, float y, float w, float h, Runnable action) {
        UILabel l = new UILabel(t);
        l.setPosition(x + s.ox, y + s.oy, false);
        l.setSize(w, h, false);
        l.setFontSize(14);
        l.setFontColor(1f, 1f, 1f, 1f);
        l.setTextAlign(TextAnchor.MiddleCenter);
        l.setBackgroundColor(0.22f, 0.2f, 0.18f, 1f);
        l.setBorder(1);
        l.setBorderColor(0.6f, 0.45f, 0.3f, 1f);
        if (action != null) {
            l.setClickable(true);
            s.actions.put(l.getID(), once(action));
        } else {
            l.setFontColor(0.5f, 0.5f, 0.5f, 1f);
        }
        s.panel.addChild(l);
        return l;
    }

    /** Knopf in einem beliebigen Element (z. B. Zeile einer Scroll-Liste). */
    private UILabel button(Session s, UIElement parent, String t, float x, float y, float w, float h, Runnable action) {
        UILabel l = button(s, t, x, y, w, h, action);
        if (parent != s.panel) {
            s.panel.removeChild(l);
            parent.addChild(l);
            l.setPosition(x, y, false);                     // im Unterelement ohne Fenster-Versatz
        }
        return l;
    }

    /** Text in einem Element (Position relativ zum Element), klickt mit dem Element. */
    private UILabel child(Session s, UIElement parent, String t, float x, float y, float w, float h, float size) {
        UILabel l = new UILabel(t);
        l.setPosition(x, y, false);
        l.setSize(w, h, false);
        l.setFontSize(size);
        l.setFontColor(1f, 1f, 1f, 1f);
        l.setTextAlign(TextAnchor.MiddleLeft);
        l.setClickable(true);
        parent.addChild(l);
        return l;
    }

    /** Knopf mit Symbol (Bild aus icons/); ohne Bild steht der Ersatztext darauf. */
    private UILabel iconButton(Session s, String icon, String fallback, float x, float y, float w, float h, Runnable action) {
        UILabel l = button(s, "", x, y, w, h, action);
        setIcon(l, icon, fallback);
        return l;
    }

    private void setIcon(UILabel l, String icon, String fallback) {
        TextureAsset tex = icons.get(icon);
        if (tex != null) {
            l.setText("");
            l.style.backgroundImage.set(tex);
            l.style.backgroundImageScaleMode.set(ScaleMode.ScaleToFit);
            l.updateStyle();
        } else {
            l.setText(fallback);
        }
    }

    /** Text fuer Rich-Text-Labels: spitze Klammern unschaedlich machen. */
    private static String esc(String t) {
        return t == null ? "" : t.replace("<", "‹").replace(">", "›");
    }

    private void highlight(UILabel l, boolean on) {
        l.setBackgroundColor(on ? 0.75f : 0.22f, on ? 0.45f : 0.2f, on ? 0.12f : 0.18f, 1f);
    }

    private void danger(UILabel l) {
        l.setBackgroundColor(0.7f, 0.15f, 0.15f, 1f);
    }

    private static String shorten(String t, int max) {
        return t.length() <= max ? t : t.substring(0, Math.max(0, max - 1)) + "…";
    }

    private void decorate(Session s, float w, float h) {
        addFlag(s, false, 10, h - 26);
        addFlag(s, true, 46, h - 26);
        UILabel c = text(s, "by SUF ツ  v" + VERSION, w - 140, h - 22, 130, 16, 11);
        c.setTextAlign(TextAnchor.MiddleRight);
        c.setFontColor(0.55f, 0.58f, 0.65f, 0.85f);
    }

    private void addFlag(Session s, boolean uk, float x, float y) {
        TextureAsset tex = uk ? flagEn : flagDe;
        UILabel l = button(s, tex == null ? (uk ? "EN" : "DE") : "", x, y, 30, 20, () -> {
            langs.put(s.player.getUID(), uk ? "en" : "de");
            saveSettings();
            refresh(s);
        });
        l.setFontSize(10);
        if (tex != null) {
            l.style.backgroundImage.set(tex);
            l.style.backgroundImageScaleMode.set(ScaleMode.StretchToFill);
        }
        boolean active = isEnglish(s.player) == uk;
        l.setBorder(active ? 3 : 1);
        l.setBorderColor(active ? 1f : 0.3f, active ? 1f : 0.3f, active ? 1f : 0.3f, 1f);
        l.updateStyle();
    }

    private void refresh(Session s) {
        switch (s.mode) {
            case EDIT: buildEditorUI(s); break;
            case ME: showMe(s); break;
            case CONSENT: showConsent(s); break;
            case PLAYER: showPlayer(s); break;
            case MANAGE: showManage(s); break;
            case LIGHT: showLight(s); break;
            case LINK: showLink(s); break;
            case RADIO: showRadio(s); break;
            case ADMIN: showAdmin(s); break;
            case RADIO_ADD: showRadioAdd(s); break;
            case MP3_OK: showMp3Approve(s, s.afterApprove); break;
            case RADIO_ACK: showRadioAck(s); break;
            default: showMenu(s); break;
        }
    }

    /**
     * Stiller 2D-Dauerton mit setGameMusicFade(1), solange der Spieler eine laufende Anlage hoert. Haelt die
     * Spielmusik auch dann stumm, wenn gerade kein Titel klingt (4-s-Ausblenden, Pause zwischen Titeln,
     * Plattenwechsel der Jukebox). Ohne ihn war die Spielmusik in diesen Luecken kurz zu hoeren.
     */
    private void musicGuard(Player p, int id, boolean want) {
        Sound g = guards.get(id);
        if (want && g == null && silence != null) {
            try {
                Sound s = p.playSound(silence, true, 1f, 1f, null);
                if (s != null) {
                    s.setGameMusicFade(1f);
                    guards.put(id, s);
                }
            } catch (Throwable e) {
                // ohne Platzhalter weiter
            }
        } else if (!want && g != null) {
            guards.remove(id);
            try {
                g.stop(true);
            } catch (Throwable e) {
                // Spieler evtl. getrennt
            }
        }
    }

    private void closeSession(Session s) {
        if (sessions.get(s.player.getDbID()) == s) sessions.remove(s.player.getDbID());
        s.view = null;
        leaveEditor(s);
        try {
            if (s.panel != null) s.player.removeUIElement(s.panel);
            s.panel = null;
            if (s.escBlocked && !s.keepEscBlocked) {
                s.escBlocked = false;
                s.player.enableClientsideInput("Menu");          // ESC wieder ans Spiel geben
            }
            s.player.setMouseCursorVisible(false);
        } catch (Exception e) {
            // ignorieren
        }
    }

    /** Zurueck: zur Seite "Verwaltung der Anlage", wenn das Fenster von dort kam, sonst zur Uebersicht. */
    private void back(Session s) {
        Station st = s.backToManage >= 0 ? stations.get(s.backToManage) : null;
        if (st == null) {
            s.backToManage = -1;
            showMenu(s);
            return;
        }
        s.stationId = st.id;
        showManage(s);
    }

    // ---------------- Uebersicht

    private void showMenu(Session s) {
        leaveEditor(s);
        Player p = s.player;
        if (!canUse(p)) {
            closeSession(s);
            return;
        }
        s.mode = Mode.MENU;
        s.backToManage = -1;
        boolean admin = p.isAdmin();
        Station cur = navStation(s);
        shell(s, admin ? L(s, "Alle Anlagen", "All stations") : L(s, "Meine Anlagen", "My stations"), "menu", null);
        List<Station> list = byDistance(p);
        list.removeIf(st -> !isOwnerOrAdmin(p, st));
        boolean canCreate = admin || countOwned(p.getUID()) < maxPerPlayer;
        text(s, admin ? L(s, list.size() + " Anlagen, nächste zuerst", list.size() + " stations, nearest first")
                : L(s, "Deine Anlagen: " + list.size() + " von " + maxPerPlayer + (canCreate ? "" : "  ·  Limit erreicht"),
                        "Your stations: " + list.size() + " of " + maxPerPlayer + (canCreate ? "" : "  ·  limit reached")), 18, 50, 560, 30, 13)
                .setFontColor(0.63f, 0.65f, 0.69f, 1f);
        if (list.isEmpty()) {
            text(s, L(s, "Noch keine Anlage aufgestellt.", "No station placed yet."), 18, 92, 500, 26, 14);
            UILabel nb = button(s, L(s, "Jetzt eine aufstellen", "Place one now"), 18, 128, 240, 36, canCreate ? () -> showEditor(s, null) : null);
            highlight(nb, canCreate);
            return;
        }
        Vector3f v = p.getPosition();
        float[] pos = { v.x, v.y, v.z };
        List<RowMaker> rows = new ArrayList<>();
        for (Station st : list) {
            rows.add((parent, rx, ry, w) -> {
                UILabel row = listRow(s, parent, rx, ry, w - 6, 50);
                boolean sel = st == cur;
                row.setBackgroundColor(sel ? 0.27f : 0.086f, sel ? 0.19f : 0.098f, sel ? 0.08f : 0.13f, 1f);
                Station src = st.linkedTo >= 0 ? stations.get(st.linkedTo) : null;
                Library.Track t = src == null && st.playing ? currentTrack(st) : null;
                String state = src != null ? L(p, "gekoppelt mit #", "linked to #") + src.id + " " + modelLabel(p, src.model)
                        : t != null ? L(p, "spielt: ", "playing: ") + shorten(t.title, 30) : L(p, "aus", "off");
                child(s, row, "#" + st.id + "  " + modelLabel(p, st.model) + (st.shared ? L(p, "  (für alle)", "  (shared)") : ""), 12, 3, w - 380, 24, 14).setClickable(false);
                UILabel l2 = child(s, row, Math.round(distTo(pos, st)) + " m  ·  " + shorten(st.ownerName, 14) + "  ·  " + state, 12, 26, w - 380, 18, 12);
                l2.setClickable(false);
                l2.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                float bx = w - 352;
                button(s, row, L(p, "Bedienen", "Operate"), bx, 9, 108, 32, () -> {
                    if (!stations.containsKey(st.id)) return;
                    s.stationId = st.id;
                    Station o = playerStation(s);
                    s.radioView = o != null && Radio.isRadio(o.trackKey);
                    showPlayer(s);
                }).setFontSize(13);
                button(s, row, L(p, "Verschieben", "Move"), bx + 113, 9, 112, 32, () -> {
                    if (!stations.containsKey(st.id)) return;
                    s.stationId = st.id;
                    editStation(s, st);
                }).setFontSize(13);
                UILabel[] del = new UILabel[1];
                boolean[] asked = new boolean[1];
                del[0] = button(s, row, L(p, "Löschen", "Delete"), bx + 230, 9, 108, 32, () -> {
                    if (!asked[0]) {                                  // Rueckfrage im Knopf selbst: die Liste behaelt ihre Scrollposition
                        asked[0] = true;
                        del[0].setText(L(p, "Sicher?", "Sure?"));
                        danger(del[0]);
                        return;
                    }
                    if (stations.get(st.id) == st) deleteStation(st);
                    showMenu(s);
                });
                del[0].setFontSize(13);
            });
        }
        listBox(s, "stations", rows, 16, 86, CW - 32, PH - 118, 54);
    }


    private void deleteStation(Station st) {
        stopFading(st);
        stopAllSounds(st);
        removeAllObjects(st);
        for (MaterialAsset m : st.ownMats.values()) disposeLater(m);
        st.ownMats.clear();
        stations.remove(st.id);
        new File(stationsDir(), "station_" + st.id + ".properties").delete();
        log("Anlage #" + st.id + " geloescht.");
    }

    // ---------------- Editor (Aufstellen / Verschieben)

    private void showEditor(Session s, Station existing) {
        leaveEditor(s);
        Player p = s.player;
        if (existing == null && !canUse(p)) {
            closeSession(s);
            return;
        }
        s.mode = Mode.EDIT;
        List<String> names = models.names();
        if (names.isEmpty()) {
            p.sendTextMessage(L(s, "Keine Modelle im Ordner models gefunden.", "No models found in the models folder."));
            showMenu(s);
            return;
        }
        Station d;
        if (existing == null) {
            d = new Station();
            d.model = names.contains("Stereoanlage") ? "Stereoanlage" : names.get(0);
            d.ownerUid = p.getUID();
            d.ownerName = p.getName();
            d.radius = Math.min(maxRadius, defaultRadius);
            d.scale = scaleFor(d.model);
            ModelRuntime.Def nd = models.def(d.model);
            if (nd != null) d.tilt = nd.data.defaultTilt;
            d.volume = defaultVolume;
            placeInFront(p, d);
        } else {
            d = existing.copy();
            existing.editingBy = p.getDbID();
            ModelRuntime.Parts pr = existing.parts.remove(p.getDbID());   // echte Anlage fuer den Bearbeiter ausblenden
            if (pr != null) {
                removeObjects(p, pr);
                forget(pr);
            }
            existing.viewers.remove(p.getDbID());
            existing.animNear.remove(p.getDbID());
        }
        d.id = existing == null ? -1 : existing.id;
        s.draft = d;
        s.original = existing;
        p.registerKeys(Key.UpArrow, Key.DownArrow, Key.LeftArrow, Key.RightArrow, Key.PageUp, Key.PageDown);
        p.setListenForKeyInput(true);
        s.keysActive = true;
        buildPreview(s);
        buildEditorUI(s);
        if (existing == null) placeAtCrosshair(s);       // neu: dort hinstellen, wo der Spieler hinschaut (Boden/Bauteil)
    }

    /** Setzt die Anlage auf den Punkt, auf den der Spieler schaut (Boden, Gebaeude). Ohne Treffer bleibt sie vor ihm. */
    private void placeAtCrosshair(Session s) {
        final Station d = s.draft;
        if (d == null) return;
        try {
            int mask = Layer.getBitmask(Layer.TERRAIN, Layer.CONSTRUCTION, Layer.OBJECT, Layer.WORLD);
            s.player.raycast(30f, mask, false, res -> {
                if (res == null || !res.hasCollision()) return;
                Vector3f hit = res.getCollisionPoint();
                if (hit == null) return;
                Vector3f nrm = null;
                try {
                    nrm = res.getCollisionNormal();
                } catch (Throwable t) {
                    // ohne Normale: wie Boden
                }
                final float hx = hit.x, hy = hit.y, hz = hit.z;
                final float nx = nrm == null ? 0f : nrm.x, ny = nrm == null ? 1f : nrm.y, nz = nrm == null ? 0f : nrm.z;
                mainQueue.add(() -> {
                    if (s.draft != d) return;
                    Vector3f pp = s.player.getPosition();
                    ModelRuntime.Def def = models.def(d.model);
                    boolean wall = def != null && def.data.wall;
                    float hl = (float) Math.sqrt(nx * nx + nz * nz);
                    if (wall && hl > 0.7f) {                        // an die Wand haengen: Rueckseite auf die Wand
                        d.yaw = (float) Math.toDegrees(Math.atan2(nx / hl, nz / hl));
                        d.x = hx + nx / hl * 0.01f;
                        d.y = hy;
                        d.z = hz + nz / hl * 0.01f;
                        updatePreview(s);
                        return;
                    }
                    float dx = hx - pp.x, dz = hz - pp.z;
                    boolean ceil = def != null && (def.data.ceiling || def.data.ceilingVariant != null) && ny < -0.5f;   // Decke direkt ueber einem ist erlaubt
                    if (!ceil && dx * dx + dz * dz < 1f) return;   // zu nah (schaut auf die eigenen Fuesse)
                    d.x = hx;
                    d.y = hy + (wall ? -def.data.min[1] * d.scale : 0f);   // Wandgeraet auf dem Boden: aufrecht hinstellen
                    // Strahler: an der Decke automatisch die haengende Variante, auf dem Boden die stehende
                    ModelRuntime.Def vdef = def;
                    ModelRuntime.Def baseDef = def != null && def.data.floorVariant != null ? models.def(def.data.floorVariant) : def;
                    if (baseDef != null && (baseDef.data.ceilingVariant != null || baseDef.data.wallVariant != null)) {
                        float hl0 = (float) Math.sqrt(nx * nx + nz * nz);
                        String want = ny < -0.5f ? baseDef.data.ceilingVariant           // Decke
                                : hl0 > 0.7f ? baseDef.data.wallVariant                    // Wand
                                : baseDef.name;                                            // Boden
                        ModelRuntime.Def wd = want == null ? null : models.def(want);
                        if (wd != null) vdef = wd;
                    }
                    if (vdef != def) {
                        d.model = vdef.name;
                        d.tilt = vdef.data.defaultTilt;
                        d.y = hy;
                        d.x = hx;
                        d.z = hz;
                        buildPreview(s);
                        updatePreview(s);
                        buildEditorUI(s);
                        placeAtCrosshair(s);                 // mit der neuen Bauform richtig ansetzen (Wand: Rueckseite an die Wand)
                        return;
                    }
                    if (def != null && def.data.ceiling) {
                        // Deckengeraet: an der Decke haengen; auf dem Boden/einer Flaeche aufrecht hinstellen (haengt nach unten)
                        d.y = ny < -0.5f ? hy : hy - def.data.min[1] * d.scale;
                    }
                    d.z = hz;
                    d.yaw = (float) Math.toDegrees(Math.atan2(pp.x - d.x, pp.z - d.z));
                    updatePreview(s);
                });
            });
        } catch (Throwable t) {
            log("Raycast nicht moeglich: " + t);
        }
    }

    private float scaleFor(String model) {
        Float f = defaultScale.get(model);
        return f == null ? 1f : f;
    }

    private void placeInFront(Player p, Station d) {
        Vector3f v = p.getViewDirection();
        float fx = v.x, fz = v.z;
        float l = (float) Math.sqrt(fx * fx + fz * fz);
        if (l < 1e-4f) { fx = 0; fz = 1; l = 1; }
        fx /= l;
        fz /= l;
        ModelRuntime.Def def = models.def(d.model);
        float depth = def == null ? 1f : (def.data.max[2] - def.data.min[2]) * d.scale;
        float width = def == null ? 1f : (def.data.max[0] - def.data.min[0]) * d.scale;
        float height = def == null ? 1f : (def.data.max[1] - def.data.min[1]) * d.scale;
        float dist = 3f + Math.max(depth, Math.max(width * 0.6f, height * 0.8f));   // weit genug, damit das ganze Geraet im Blick ist
        Vector3f pos = p.getPosition();
        d.x = pos.x + fx * dist;
        d.y = pos.y + (def != null && def.data.wall ? 1.4f : 0f);     // Wandgeraete auf Augenhoehe
        d.z = pos.z + fz * dist;
        d.yaw = (float) Math.toDegrees(Math.atan2(-fx, -fz));     // Vorderseite zum Spieler
    }

    private void buildPreview(Session s) {
        removePreview(s);
        ModelRuntime.Def def = models.def(s.draft.model);
        if (def == null) return;
        s.preview = models.build(s.draft, def);
        for (GameObject go : s.preview.roots()) s.player.addGameObject(go);
    }

    private void removePreview(Session s) {
        if (s.preview != null) {
            removeObjects(s.player, s.preview);
            s.preview = null;
        }
        if (s.draft != null) {
            for (MaterialAsset m : s.draft.ownMats.values()) disposeLater(m);
            s.draft.ownMats.clear();
        }
    }

    private void updatePreview(Session s) {
        ModelRuntime.Def def = models.def(s.draft.model);
        if (def != null && s.preview != null) models.pose(s.draft, def, s.preview);
        if (s.posLabel != null) {
            s.posLabel.setText(posText(s));
        }
    }

    private String posText(Session s) {
        Station d = s.draft;
        return String.format(java.util.Locale.ROOT, "X %.2f   Y %.2f   Z %.2f   |   %s %.0f°", d.x, d.y, d.z, L(s, "Drehung", "Rotation"), d.yaw);
    }

    private void buildEditorUI(Session s) {
        Station d = s.draft;
        Player p = s.player;
        float W = 440, H = 526;
        UILabel ep = newPanel(W, H);
        ep.setBackgroundColor(0.08f, 0.09f, 0.12f, 0.65f);           // durchsichtiger: dahinter liegt die Vorschau in der Welt
        swapPanel(s, ep);
        text(s, s.original == null ? L(s, "Neue Anlage aufstellen", "Place new station") : L(s, "Anlage #" + d.id + " bearbeiten", "Edit station #" + d.id),
                10, 8, 400, 26, 17);
        float y = 44;
        text(s, L(s, "Modell", "Model"), 10, y, 90, 30, 14);
        button(s, "<", 100, y, 36, 30, () -> changeModel(s, -1));
        UILabel ml = text(s, modelLabel(p, d.model), 140, y, 240, 30, 14);
        ml.setTextAlign(TextAnchor.MiddleCenter);
        button(s, ">", 394, y, 36, 30, () -> changeModel(s, 1));
        y += 40;
        text(s, L(s, "Schritt", "Step"), 10, y, 90, 28, 14);
        String[] st = { "1 m", "0,1 m", "0,01 m" };
        for (int i = 0; i < 3; i++) {
            final int k = i;
            UILabel b = button(s, isEnglish(p) ? st[i].replace(',', '.') : st[i], 100 + i * 112, y, 106, 28, () -> { s.stepIdx = k; buildEditorUI(s); });
            highlight(b, s.stepIdx == i);
        }
        y += 34;
        UILabel h1 = text(s, L(s, "Pfeiltasten: verschieben (in Blickrichtung)   Bild ↑/↓: Höhe", "Arrow keys: move (view direction)   Page up/down: height"),
                10, y, 420, 20, 12);
        h1.setFontColor(0.85f, 0.75f, 0.55f, 1f);
        y += 26;
        text(s, L(s, "Drehung", "Rotation"), 10, y, 90, 30, 14);
        float[] rot = { -15, -1, 1, 15 };
        String[] rl = { "-15°", "-1°", "+1°", "+15°" };
        for (int i = 0; i < 4; i++) {
            final float r = rot[i];
            button(s, rl[i], 100 + i * 58, y, 54, 30, () -> { d.yaw = normYaw(d.yaw + r); updatePreview(s); });
        }
        button(s, L(s, "Zu mir", "Face me"), 334, y, 96, 30, () -> {
            Vector3f pp = p.getPosition();
            d.yaw = (float) Math.toDegrees(Math.atan2(pp.x - d.x, pp.z - d.z));
            updatePreview(s);
        });
        y += 38;
        button(s, L(s, "Vor mich stellen", "Place in front of me"), 100, y, 160, 28, () -> { placeInFront(p, d); updatePreview(s); });
        button(s, L(s, "Ans Fadenkreuz", "To crosshair"), 270, y, 160, 28, () -> placeAtCrosshair(s));
        y += 38;
        y = row(s, y, L(s, "Größe", "Size"), Math.round(d.scale * 100) + " %",
                () -> { d.scale = Math.max(0.3f, Math.round((d.scale - 0.1f) * 10f) / 10f); updatePreview(s); buildEditorUI(s); },
                () -> { d.scale = Math.min(5f, Math.round((d.scale + 0.1f) * 10f) / 10f); updatePreview(s); buildEditorUI(s); });
        y = row(s, y, L(s, "Hörradius", "Hearing radius"), Math.round(d.radius) + " m",
                () -> { d.radius = Math.max(minRadius, d.radius - (d.radius > 20 ? 5f : 1f)); buildEditorUI(s); },
                () -> { d.radius = Math.min(maxRadius, d.radius + (d.radius >= 20 ? 5f : 1f)); buildEditorUI(s); });
        y = row(s, y, L(s, "Lautstärke", "Volume"), Math.round(d.volume * 100) + " %",
                () -> { d.volume = Math.max(0.1f, Math.round((d.volume - 0.1f) * 10f) / 10f); buildEditorUI(s); },
                () -> { d.volume = Math.min(1.5f, Math.round((d.volume + 0.1f) * 10f) / 10f); buildEditorUI(s); });
        UILabel sh = button(s, d.shared ? L(s, "Bedienen: alle Spieler (freigegeben)", "Operation: all players (shared)")
                : L(s, "Bedienen: nur ich und Admins", "Operation: only me and admins"), 10, y, 420, 30, () -> { d.shared = !d.shared; buildEditorUI(s); });
        highlight(sh, d.shared);
        y += 40;
        s.posLabel = text(s, posText(s), 10, y, 420, 22, 12);
        y += 30;
        UILabel h2 = text(s, L(s, "Musik, Modus und Wiedergabe stellst du später an der Anlage mit F ein.",
                "Music, mode and playback are set later at the station with F."), 10, y, 420, 36, 12);
        h2.setTextWrap(true);
        y += 46;
        button(s, L(s, "Speichern", "Save"), 10, y, 205, 34, () -> saveEditor(s));
        button(s, L(s, "Abbrechen", "Cancel"), 225, y, 205, 34, () -> back(s));
        decorate(s, W, H);
    }

    private float row(Session s, float y, String label, String value, Runnable minus, Runnable plus) {
        text(s, label, 10, y, 150, 30, 14);
        button(s, "−", 200, y, 50, 30, minus);
        UILabel v = text(s, value, 254, y, 110, 30, 14);
        v.setTextAlign(TextAnchor.MiddleCenter);
        button(s, "+", 380, y, 50, 30, plus);
        return y + 38;
    }

    private static float normYaw(float y) {
        y %= 360f;
        if (y > 180f) y -= 360f;
        if (y <= -180f) y += 360f;
        return y;
    }

    private void changeModel(Session s, int dir) {
        List<String> names = models.selectable();
        ModelRuntime.Def cur = models.def(s.draft.model);
        String curName = cur != null && cur.data.hidden && cur.data.floorVariant != null ? cur.data.floorVariant : s.draft.model;
        int i = Math.max(0, names.indexOf(curName));
        for (int k = 0; k < names.size(); k++) {
            i = (i + dir + names.size()) % names.size();
            if (models.def(names.get(i)) != null) break;
        }
        ModelRuntime.Def before = models.def(s.draft.model);
        s.draft.model = names.get(i);
        s.draft.scale = scaleFor(s.draft.model);
        ModelRuntime.Def after = models.def(s.draft.model);
        if (after != null) s.draft.tilt = after.data.defaultTilt;
        buildPreview(s);
        buildEditorUI(s);
        // Wand <-> Boden; Strahler: aus beiden Richtungen gleich ans Fadenkreuz (waehlt dort Boden, Wand oder Decke)
        boolean mounts = after != null && (after.data.wallVariant != null || after.data.ceilingVariant != null);
        if (before != null && after != null && (before.data.wall != after.data.wall || before.data.hidden || mounts)) placeAtCrosshair(s);
    }

    private static boolean isMoveKey(Key k) {
        return k == Key.UpArrow || k == Key.DownArrow || k == Key.LeftArrow || k == Key.RightArrow || k == Key.PageUp || k == Key.PageDown;
    }

    private void holdTick(Session s, long now) {
        for (Key k : new ArrayList<>(s.held)) {
            Long t = s.pressedAt.get(k);
            if (t != null && now - t >= 300) move(s, k);
        }
    }

    private void move(Session s, Key key) {
        Station d = s.draft;
        float step = STEPS[s.stepIdx];
        Vector3f v = s.player.getViewDirection();
        float fx = v.x, fz = v.z;
        float l = (float) Math.sqrt(fx * fx + fz * fz);
        if (l < 1e-4f) return;
        fx /= l;
        fz /= l;
        float rx = fz, rz = -fx;               // rechts von der Blickrichtung (Unity: linkshaendig, Y oben)
        if (key == Key.UpArrow) { d.x += fx * step; d.z += fz * step; }
        else if (key == Key.DownArrow) { d.x -= fx * step; d.z -= fz * step; }
        else if (key == Key.RightArrow) { d.x += rx * step; d.z += rz * step; }
        else if (key == Key.LeftArrow) { d.x -= rx * step; d.z -= rz * step; }
        else if (key == Key.PageUp) d.y += step;
        else if (key == Key.PageDown) d.y -= step;
        updatePreview(s);
    }

    private void saveEditor(Session s) {
        Station d = s.draft;
        Player p = s.player;
        if (s.original == null) {
            if (!p.isAdmin() && countOwned(p.getUID()) >= maxPerPlayer) {
                p.sendTextMessage(L(s, "Limit erreicht.", "Limit reached."));
                return;
            }
            Station st = d.copy();
            st.id = nextId++;
            stations.put(st.id, st);
            s.stationId = st.id;                                    // das Menue links gilt jetzt fuer die neue Anlage
            saveStation(st);
            saveSettings();
            log(p.getName() + " hat Anlage #" + st.id + " (" + st.model + ") aufgestellt.");
            p.sendTextMessage(L(s, "Anlage aufgestellt. Anschauen und F drücken, um Musik abzuspielen.",
                    "Station placed. Look at it and press F to play music."));
        } else {
            Station st = s.original;
            boolean modelChanged = !st.model.equals(d.model);
            removeAllObjects(st);
            if (modelChanged) {
                stopAllSounds(st);
                for (MaterialAsset m : st.ownMats.values()) disposeLater(m);
                st.ownMats.clear();
                st.barLevel.clear();
            }
            stopAllSounds(st);             // Klangquelle wandert mit
            st.model = d.model;
            st.x = d.x; st.y = d.y; st.z = d.z; st.yaw = d.yaw; st.scale = d.scale;
            st.radius = d.radius; st.volume = d.volume; st.shared = d.shared;
            saveStation(st);
            p.sendTextMessage(L(s, "Anlage gespeichert.", "Station saved."));
        }
        back(s);
    }

    private void leaveEditor(Session s) {
        removePreview(s);
        if (s.original != null) {
            s.original.editingBy = -1;
            s.original = null;
        }
        if (s.keysActive) {
            try {
                s.player.unregisterKeys(Key.UpArrow, Key.DownArrow, Key.LeftArrow, Key.RightArrow, Key.PageUp, Key.PageDown);
                if (!keyFallback) s.player.setListenForKeyInput(false);   // F bleibt sonst registriert
            } catch (Exception e) {
                // ignorieren
            }
        }
        s.keysActive = false;
        s.held.clear();
        s.pressedAt.clear();
        s.draft = null;
        s.posLabel = null;
    }

    // ---------------- Musik neu einlesen (der Admin legt MP3s von Hand in den Ordner)

    /** Ordner music neu einlesen (Admin). Anlagen mit entferntem Titel springen auf den naechsten. */
    private long lastRescan;

    /** Knopf "Musik neu einlesen": danach muss der Admin nur neue Titel bestaetigen. */
    private void rescanFrom(Session s, Runnable back) {
        rescanMusic(s.player);
        for (Session x : new ArrayList<>(sessions.values())) if (x != s && x.mode == Mode.PLAYER) showPlayer(x);
        if (s.player.isAdmin() && mp3Approved() && !lib.held.isEmpty()) {
            heldAsked.add(s.player.getDbID());
            s.ticked = false;
            showMp3Approve(s, back);
        } else {
            back.run();
        }
    }

    private void rescanMusic(Player p) {
        long now = System.currentTimeMillis();
        if (now - lastRescan < 10_000L) {
            p.sendTextMessage(L(p, "Die Musik wurde gerade erst eingelesen (" + lib.tracks.size() + " Titel).",
                    "The music was just rescanned (" + lib.tracks.size() + " tracks)."));
            return;
        }
        lastRescan = now;
        Set<String> before = new HashSet<>(lib.tracks.keySet());
        for (Library.Track t : lib.held) before.add(t.key);
        lib.scan();
        Set<String> after = new HashSet<>(lib.tracks.keySet());
        for (Library.Track t : lib.held) after.add(t.key);
        for (Station st : stations.values()) {
            if (!st.trackKey.isEmpty() && !Radio.isRadio(st.trackKey) && !lib.tracks.containsKey(st.trackKey)) {   // Radio bleibt
                stopAllSounds(st);
                st.trackKey = "";
                st.elapsedMs = 0;
                if (lib.tracks.isEmpty()) stop(st);
            }
        }
        int added = 0;
        for (String k : after) if (!before.contains(k)) added++;
        if (added > 0) heldAsked.clear();
        int removed = 0;
        for (String k : before) if (!after.contains(k)) removed++;
        p.sendTextMessage(L(p, "Musik neu eingelesen: " + lib.tracks.size() + " Titel (" + added + " neu, " + removed + " entfernt).",
                "Music rescanned: " + lib.tracks.size() + " tracks (" + added + " new, " + removed + " removed)."));
        if (!lib.held.isEmpty() && !p.isAdmin()) p.sendTextMessage(L(p, lib.held.size() + " neue(r) Titel warten noch auf die Freigabe durch einen Admin.",
                lib.held.size() + " new track(s) are waiting for approval by an admin."));
        log(p.getName() + " hat die Musik neu eingelesen: " + lib.tracks.size() + " Titel.");
    }

    // ---------------- Admin

    private float setRow(Session s, float y, String label, String value, Runnable minus, Runnable plus) {
        return stepper(s, label, value, 18, y, 412, () -> { minus.run(); saveSettings(); showAdmin(s); }, () -> { plus.run(); saveSettings(); showAdmin(s); });
    }


    private List<String[]> permissionEntries() {
        Map<String, String[]> map = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : allowed.entrySet()) {
            map.put(e.getKey(), new String[] { e.getKey(), e.getValue(), "0", "1" });
        }
        for (Player p : Server.getAllPlayers()) {
            if (p.isAdmin()) continue;
            String[] e = map.get(p.getUID());
            if (e == null) {
                e = new String[] { p.getUID(), p.getName(), "1", "0" };
                map.put(p.getUID(), e);
            }
            e[1] = p.getName();
            e[2] = "1";
        }
        List<String[]> l = new ArrayList<>(map.values());
        l.sort(Comparator.comparing(e -> e[1].toLowerCase()));
        return l;
    }

    // ---------------- Internetradio

    /** Die serverweit spielende Anlage, oder null. Endet von selbst, wenn sie kein Radio mehr spielt. */
    private Station serverWide() {
        if (serverWideId < 0) return null;
        Station st = stations.get(serverWideId);
        if (st == null || !st.playing || !Radio.isRadio(st.trackKey) || radios.byKey(st.trackKey) == null) {
            if (st == null || !st.playing || !Radio.isRadio(st.trackKey)) {
                log("Serverweites Radio beendet" + (st == null ? " (Anlage entfernt)." : "."));
                serverWideId = -1;
                saveSettings();
                if (st != null) syncPlayers(st);
            }
            return null;
        }
        return st;
    }

    private void startServerWide(Player admin, Station st) {
        Station old = serverWideId >= 0 ? stations.get(serverWideId) : null;
        serverWideId = st.id;
        saveSettings();
        swNotified.clear();
        log(admin.getName() + " spielt Internetradio serverweit (Anlage #" + st.id + ").");
        for (Player p : Server.getAllPlayers()) notifyServerWide(p, st);
        for (Station o : stations.values()) {
            if (o != st) stopAllSounds(o);
        }
        stopAllSounds(st);                    // neu starten: jetzt ueberall hoerbar (ohne Entfernung)
        if (old != null && old != st) syncPlayers(old);
        tickNow(st, System.currentTimeMillis());
    }

    private void endServerWide() {
        Station st = serverWideId >= 0 ? stations.get(serverWideId) : null;
        serverWideId = -1;
        saveSettings();
        log("Serverweites Radio beendet.");
        if (st != null) {
            stopAllSounds(st);                // wieder normal: nur in der Naehe hoerbar
            tickNow(st, System.currentTimeMillis());
        }
    }

    /** Hinweis im Chat, nur solange serverweit etwas laeuft: beim Betreten / beim Einschalten, hoechstens einmal pro Sitzung. */
    private void notifyServerWide(Player p, Station st) {
        if (!swNotified.add(p.getDbID())) return;
        Radio.Sender rs = radios.byKey(st.trackKey);
        String name = rs == null ? "Radio" : rs.name;
        p.sendTextMessage(L(p, "[Musik] Auf diesem Server läuft gerade Internetradio für alle: „" + name + "“. "
                + "Für dich abschalten: /music aus  (im normalen Chat eingeben, nicht in der Konsole). Wieder an: /music an",
                "[Music] Internet radio is playing for everyone on this server: \"" + name + "\". "
                + "Turn it off for you: /music off  (type it in the normal chat, not in the console). Back on: /music on"));
    }

    /** Laufende Titel der gerade gehoerten Sender abfragen (alle 20 s je Sender, im Hintergrund). */
    private void pollRadioTitles(long now) {
        Set<Radio.Sender> used = new HashSet<>();
        for (Station st : stations.values()) {
            if (!st.playing || !Radio.isRadio(st.trackKey) || st.sounds.isEmpty()) continue;
            Radio.Sender rs = radios.byKey(st.trackKey);
            if (rs != null) used.add(rs);
        }
        for (Radio.Sender rs : used) {
            Long nx = metaNext.get(rs.id);
            if ((nx != null && now < nx) || !metaPending.add(rs.id)) continue;
            metaNext.put(rs.id, now + 20000);
            final String url = rs.url;
            metaExec.submit(() -> {
                String title = Radio.fetchTitle(url);
                mainQueue.add(() -> {
                    synchronized (lock) {
                        metaPending.remove(rs.id);
                        String nt = title == null ? "" : title;
                        if (nt.equals(rs.nowTitle)) return;
                        rs.nowTitle = nt;
                        radios.track(rs).artist = nt;              // erscheint auch auf Displays / TV
                        for (Station st : stations.values()) if (rs.key().equals(st.trackKey)) syncPlayers(st);
                    }
                });
            });
        }
    }

    /** Hinweis-Fenster vor dem ersten Radio: der Ton kommt direkt vom Sender, der die IP-Adresse sieht. */
    private void askRadio(Player p, Library.Track t) {
        if (radioAsked.contains(p.getDbID())) return;
        Session old = sessions.get(p.getDbID());
        if (old != null && old.mode == Mode.RADIO_ACK) return;
        Runnable back = null;
        if (old != null) {
            if (old.mode != Mode.PLAYER && old.mode != Mode.RADIO) return;          // anderes Fenster offen: spaeter fragen
            int sid = old.stationId;
            boolean rv = old.radioView;
            back = () -> {
                Station bs = stations.get(sid);
                if (bs != null) {
                    Session ns = openSession(p);
                    ns.stationId = sid;
                    ns.radioView = rv;
                    showPlayer(ns);
                }
            };
        }
        Session s = openSession(p);
        s.afterRadioAck = back;
        s.radioName = t.title;
        showRadioAck(s);
    }

    private void showRadioAck(Session s) {
        s.mode = Mode.RADIO_ACK;
        Player p = s.player;
        float W = 640;
        frame(s, L(p, "Internetradio", "Internet radio"), W, () -> { radioAsked.add(p.getDbID()); radioAckDone(s); });
        String[] lines = isEnglish(p) ? new String[] {
                "Internet radio is playing near you: \"" + s.radioName + "\".",
                "",
                "Your game loads the sound directly from the radio station.",
                "The station can see your IP address while you listen.",
                "",
                "You can turn internet radio off for yourself at any time:",
                "/music off  (type it in the normal chat, not in the console)" }
            : new String[] {
                "In deiner Nähe läuft Internetradio: „" + s.radioName + "“.",
                "",
                "Dein Spiel lädt den Ton direkt vom Radiosender.",
                "Der Sender sieht dabei deine IP-Adresse, solange du zuhörst.",
                "",
                "Du kannst Internetradio für dich jederzeit abschalten:",
                "/music aus  (im normalen Chat eingeben, nicht in der Konsole)" };
        float y = 62;
        for (String l : lines) {
            if (!l.isEmpty()) text(s, l, 18, y, W - 36, 24, 14);
            y += 26;
        }
        y += 20;
        UILabel ok = button(s, L(p, "Radio anhören", "Listen to the radio"), 18, y, 290, 38, () -> {
            radioSeen.add(p.getUID());
            radioOff.remove(p.getUID());
            saveRadioPlayers();
            radioAckDone(s);
        });
        highlight(ok, true);
        button(s, L(p, "Nicht anhören", "Don't listen"), W - 308, y, 290, 38, () -> {
            radioOff.add(p.getUID());
            saveRadioPlayers();
            p.sendTextMessage(L(p, "Internetradio bleibt für dich aus. Einschalten: /music an", "Internet radio stays off for you. Turn on: /music on"));
            radioAckDone(s);
        });
    }

    private void radioAckDone(Session s) {
        Runnable back = s.afterRadioAck;
        s.afterRadioAck = null;
        closeSession(s);
        if (back != null) back.run();
    }

    private File radioPlayersFile() {
        return new File(getPath(), "radio_spieler.properties");
    }

    private void loadRadioPlayers() {
        File f = radioPlayersFile();
        if (!f.exists()) return;
        Properties p;
        try {
            p = read(f);
        } catch (Exception e) {
            log("radio_spieler.properties nicht lesbar: " + e);
            return;
        }
        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("off.")) radioOff.add(k.substring(4));
            if (k.startsWith("seen.")) radioSeen.add(k.substring(5));
        }
    }

    private void saveRadioPlayers() {
        Properties p = new Properties();
        for (String u : radioOff) p.setProperty("off." + u, "1");
        for (String u : radioSeen) p.setProperty("seen." + u, "1");
        store(p, radioPlayersFile(), "Musik: Internetradio je Spieler (off = abgeschaltet mit /music aus, seen = IP-Hinweis erhalten)");
    }

    /** Seite "Internetradio": die freigegebenen Sender (scrollbar). */
    private void buildRadioList(Session s, Station st) {
        Player p = s.player;
        float lx = 16, lw = CW - 32;
        UILabel area = text(s, "", lx, 58, lw, 340, 1);
        area.setBackgroundColor(0.055f, 0.063f, 0.086f, 1f);
        area.setBorder(1);
        area.setBorderColor(0.24f, 0.25f, 0.28f, 1f);
        List<Radio.Sender> list = radios.list();
        UILabel lh = text(s, "<b>" + L(p, "Freigegebene Sender", "Approved stations") + "</b>", lx + 12, 62, 420, 26, 15);
        lh.setRichTextEnabled(true);
        UILabel lc = text(s, list.size() + L(p, " Sender", " stations"), lx + lw - (p.isAdmin() ? 470 : 250), 64, 236, 28, 12);
        lc.setTextAlign(TextAnchor.MiddleRight);
        lc.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        if (p.isAdmin()) button(s, L(p, "Neuen Sender hinzufügen", "Add new station"), lx + lw - 224, 64, 214, 28, () -> newRadio(s)).setFontSize(13);
        if (list.isEmpty()) {
            UILabel e = text(s, p.isAdmin() ? L(p, "Noch keine Sender. Mit „Neuen Sender hinzufügen“ oben rechts einen Sender eintragen.",
                    "No stations yet. Add one with \"Add new station\" at the top right.")
                    : L(p, "Noch keine Sender freigegeben. Ein Admin kann Sender eintragen.", "No stations approved yet. An admin can add stations."),
                    lx + 12, 100, lw - 24, 60, 13);
            e.setTextWrap(true);
        }
        List<RowMaker> rows = new ArrayList<>();
        int nr = 0;
        for (Radio.Sender rs : list) {
            int k = ++nr;
            rows.add((parent, rx, ry, w) -> {
                Runnable act = () -> {
                    stopFading(st);
                    selectTrack(st, radios.track(rs));
                    if (!st.playing) play(st);
                    syncPlayers(st);
                };
                UILabel row = button(s, parent, "", rx, ry, w - 6, 42, act);
                boolean curS = rs.key().equals(st.trackKey);
                if (curS) {
                    row.setBackgroundColor(0.27f, 0.19f, 0.08f, 1f);
                    row.setBorderColor(0.75f, 0.45f, 0.12f, 1f);
                } else {
                    row.setBackgroundColor(k % 2 == 1 ? 0.086f : 0.055f, k % 2 == 1 ? 0.098f : 0.063f, k % 2 == 1 ? 0.13f : 0.086f, 1f);
                    row.setBorder(0);
                }
                UILabel n1 = child(s, row, (curS ? "▶ " : "") + shorten(rs.name, 44), 12, 1, w - 200, 22, 14);
                if (curS) n1.setFontColor(1f, 0.86f, 0.67f, 1f);
                UILabel n2 = child(s, row, L(p, "Freigegeben von ", "Approved by ") + rs.approvedBy + L(p, " am ", " on ") + rs.date, 12, 21, w - 200, 18, 12);
                n2.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                UILabel n3 = child(s, row, rs.format, w - 180, 0, 160, 42, 12);
                n3.setTextAlign(TextAnchor.MiddleRight);
                n3.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                for (UILabel c : new UILabel[] { n1, n2, n3 }) s.actions.put(c.getID(), s.actions.get(row.getID()));
            });
        }
        listBox(s, "radio", rows, lx + 6, 98, lw - 12, 294, 46);
    }

    /** Admin: Rueckfrage vor dem serverweiten Abspielen (die Senderliste steht auf der Seite "Internetradio"). */
    private void showRadio(Session s) {
        Station st = playerStation(s);
        if (st == null) {
            closeSession(s);
            return;
        }
        leaveEditor(s);
        s.mode = Mode.RADIO;
        Player p = s.player;
        float W = 640;
        frame(s, L(p, "Internetradio – serverweit", "Internet radio – server-wide"), W, null);
        float y = 62;
        if (!(s.confirmSw && p.isAdmin())) {                      // Senderliste steht im Player-Fenster
            s.confirmSw = false;
            s.radioView = true;
            showPlayer(s);
            return;
        }
        if (s.confirmSw && p.isAdmin()) {
            Radio.Sender rs = radios.byKey(st.trackKey);
            String[] lines = isEnglish(p) ? new String[] {
                    "The station \"" + (rs == null ? "?" : rs.name) + "\" will be played for ALL players on the server –",
                    "everywhere in the world, without distance.",
                    "",
                    "All other music stations go silent while this is running.",
                    "Players can turn it off for themselves with /music off (in the chat).",
                    "",
                    "Do you really want to play it server-wide?" }
                : new String[] {
                    "Der Sender „" + (rs == null ? "?" : rs.name) + "“ wird für ALLE Spieler auf dem Server abgespielt –",
                    "überall in der Welt, ohne Entfernung.",
                    "",
                    "Alle anderen Musikanlagen verstummen, solange das läuft.",
                    "Spieler können es für sich mit /music aus abschalten (im Chat).",
                    "",
                    "Soll das wirklich serverweit abgespielt werden?" };
            for (String l : lines) {
                if (!l.isEmpty()) text(s, l, 18, y, W - 36, 24, 14);
                y += 26;
            }
            y += 20;
            UILabel yes = button(s, L(p, "Ja, serverweit abspielen", "Yes, play server-wide"), 18, y, 290, 38, () -> {
                s.confirmSw = false;
                if (rs != null && st.playing && Radio.isRadio(st.trackKey)) startServerWide(p, st);
                s.radioView = true;
                showPlayer(s);
            });
            highlight(yes, true);
            button(s, L(p, "Abbrechen", "Cancel"), W - 308, y, 290, 38, () -> { s.confirmSw = false; showPlayer(s); });
        }
    }

    /** Haekchen-Knopf: links ein Kaestchen, rechts der Text (umbrechend). */
    private void checkbox(Session s, float x, float y, float w, String label, boolean on, Runnable toggle) {
        UILabel box = button(s, on ? "✔" : "", x, y, 30, 30, toggle);
        box.setFontSize(18);
        if (on) highlight(box, true);
        UILabel l = text(s, label, x + 40, y - 4, w - 40, 40, 13);
        l.setTextWrap(true);
        l.setClickable(true);
        s.actions.put(l.getID(), s.actions.get(box.getID()));
    }

    private net.risingworld.api.ui.UITextField field(Session s, String initial, float x, float y, float w, float h, int max) {
        net.risingworld.api.ui.UITextField f = new net.risingworld.api.ui.UITextField(initial);
        f.setPosition(x + s.ox, y + s.oy, false);
        f.setSize(w, h, false);
        f.setFontSize(14);
        f.setMaxCharacters(max);
        f.setBackgroundColor(0.05f, 0.06f, 0.08f, 1f);
        f.setBorder(1);
        f.setBorderColor(0.6f, 0.45f, 0.3f, 1f);
        s.panel.addChild(f);
        return f;
    }

    /** Admin: alles auf einer Seite. Links Musik, Anlagen, Wiedergabe; rechts Radiosender und wer aufstellen darf. */
    private void showAdmin(Session s) {
        leaveEditor(s);
        Player p = s.player;
        if (!p.isAdmin()) {
            closeSession(s);
            return;
        }
        s.mode = Mode.ADMIN;
        shell(s, "Admin", "admin", null);
        columnLine(s);
        float x = 18, w = 412, y = section(s, L(p, "MUSIK (MP3)", "MUSIC (MP3)"), 18, 48, 412);
        String ap = consent.getProperty(MP3_KEY);
        if (ap != null) {
            String[] a = ap.split("\\|", 3);
            UILabel ok = text(s, "✔ " + L(p, "Freigegeben von ", "Approved by ") + (a.length > 1 ? shorten(a[1], 20) : "?") + L(p, " am ", " on ") + a[0], x, y - 4, w, 24, 13);
            ok.setFontColor(0.62f, 0.86f, 0.62f, 1f);
            y += 24;
            if (!lib.held.isEmpty()) {
                int n = lib.held.size();
                text(s, L(p, n == 1 ? "1 neuer Titel wartet" : n + " neue Titel warten", n == 1 ? "1 new track waiting" : n + " new tracks waiting"), x, y, 230, 32, 14)
                        .setFontColor(1f, 0.7f, 0.3f, 1f);
                highlight(button(s, L(p, "Jetzt prüfen …", "Check now …"), x + w - 172, y, 172, 32, () -> { s.ticked = false; showMp3Approve(s, () -> showAdmin(s)); }), true);
                y += 38;
            }
        } else {
            text(s, L(p, "Noch nicht freigegeben: Musik ist aus.", "Not approved yet: music is off."), x, y, 240, 32, 13).setFontColor(1f, 0.7f, 0.3f, 1f);
            highlight(button(s, L(p, "Musik freigeben …", "Approve music …"), x + w - 172, y, 172, 32, () -> { s.ticked = false; showMp3Approve(s, () -> showAdmin(s)); }), true);
            y += 38;
        }
        int pl = lib.playlists.size();
        text(s, L(p, lib.all.size() + " Titel, " + pl + (pl == 1 ? " Playlist" : " Playlists"), lib.all.size() + " tracks, " + pl + (pl == 1 ? " playlist" : " playlists")),
                x, y, 230, 32, 14);
        button(s, L(p, "Musik neu einlesen", "Rescan music"), x + w - 172, y, 172, 32, () -> rescanFrom(s, () -> showAdmin(s))).setFontSize(13);
        y += 38;
        y = toggle(s, L(p, "Jeder Spieler muss bestätigen", "Every player must confirm"), x, y, w, playerConsent, v -> { playerConsent = v; saveSettings(); showAdmin(s); });
        y = section(s, L(p, "ANLAGEN", "STATIONS"), x, y + 10, w);
        y = setRow(s, y, L(p, "Anlagen pro Spieler", "Stations per player"), String.valueOf(maxPerPlayer),
                () -> maxPerPlayer = Math.max(1, maxPerPlayer - 1), () -> maxPerPlayer = Math.min(MAX_PER_PLAYER_LIMIT, maxPerPlayer + 1));
        y = setRow(s, y, L(p, "Größter Hörradius", "Largest hearing radius"), Math.round(maxRadius) + " m",
                () -> maxRadius = Math.max(10f, maxRadius - 10f), () -> maxRadius = Math.min(300f, maxRadius + 10f));
        y = setRow(s, y, L(p, "Lichter koppeln bis", "Link lights up to"), Math.round(linkRadius) + " m",
                () -> linkRadius = Math.max(10f, linkRadius - 10f), () -> linkRadius = Math.min(500f, linkRadius + 10f));
        y = section(s, L(p, "WIEDERGABE", "PLAYBACK"), x, y + 10, w);
        y = toggle(s, L(p, "Spielmusik beim Zuhören", "Game music while listening"), x, y, w, !stopGameMusic, v -> { stopGameMusic = !v; saveSettings(); showAdmin(s); });
        toggle(s, L(p, "Animationen", "Animations"), x, y, w, animations, v -> { animations = v; saveSettings(); showAdmin(s); });

        // rechte Spalte
        float rx0 = 462, rw = 428;
        List<Radio.Sender> list = radios.list();
        y = section(s, L(p, "INTERNETRADIO: FREIGEGEBENE SENDER", "INTERNET RADIO: APPROVED STATIONS"), rx0, 48, rw);
        if (list.isEmpty()) {
            hint(s, L(p, "Noch keine Sender. Das Plugin liefert keine mit.", "No stations yet. The plugin does not include any."), rx0, y, rw, 24);
            y += 32;
        }
        List<RowMaker> rows = new ArrayList<>();
        for (Radio.Sender rs : list) {
            rows.add((parent, rx, ry, w2) -> {
                UILabel bg = listRow(s, parent, rx, ry, w2 - 6, 44);
                child(s, bg, shorten(rs.name, 30), 10, 2, w2 - 150, 22, 14).setClickable(false);
                UILabel u = child(s, bg, shorten((rs.format.isEmpty() ? "" : rs.format + "  ·  ") + rs.approvedBy + ", " + rs.date, 46), 10, 23, w2 - 150, 18, 12);
                u.setClickable(false);
                u.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                UILabel[] del = new UILabel[1];
                boolean[] asked = new boolean[1];
                del[0] = button(s, bg, L(p, "Entfernen", "Remove"), w2 - 124, 6, 110, 32, () -> {
                    if (!asked[0]) {
                        asked[0] = true;
                        del[0].setText(L(p, "Sicher?", "Sure?"));
                        danger(del[0]);
                        return;
                    }
                    for (Station o : stations.values()) {
                        if (rs.key().equals(o.trackKey)) {
                            stopFading(o);
                            stop(o);
                            o.trackKey = "";
                            saveStation(o);
                        }
                    }
                    radios.remove(rs.id);
                    log(p.getName() + " hat den Radiosender \"" + rs.name + "\" entfernt.");
                    showAdmin(s);
                });
                del[0].setFontSize(12);
            });
        }
        if (!list.isEmpty()) {
            float h = Math.min(4, list.size()) * 48;
            listBox(s, "senders", rows, rx0, y, rw, h, 48);
            y += h + 4;
        }
        button(s, L(p, "Neuen Sender hinzufügen", "Add new station"), rx0, y, rw - 6, 34, () -> newRadio(s));
        y = section(s, L(p, "WER DARF ANLAGEN AUFSTELLEN?", "WHO MAY PLACE STATIONS?"), rx0, y + 46, rw);
        UILabel w1 = button(s, L(p, "Alle Spieler", "All players"), rx0, y, 208, 34, () -> { allowAll = true; saveSettings(); showAdmin(s); });
        UILabel w2 = button(s, L(p, "Nur erlaubte Spieler", "Allowed players only"), rx0 + 214, y, 208, 34, () -> { allowAll = false; saveSettings(); showAdmin(s); });
        highlight(w1, allowAll);
        highlight(w2, !allowAll);
        y += 40;
        if (allowAll) {
            hint(s, L(p, "Zum Auswählen einzelner Spieler auf „Nur erlaubte Spieler“ stellen.", "Choose \"Allowed players only\" to pick individual players."), rx0, y, rw, 36);
            return;
        }
        List<String[]> entries = permissionEntries();
        if (entries.isEmpty()) {
            hint(s, L(p, "Gerade ist kein anderer Spieler online. Admins dürfen immer aufstellen.", "No other player is online right now. Admins may always place stations."), rx0, y, rw, 36);
            return;
        }
        List<RowMaker> prow = new ArrayList<>();
        for (String[] e : entries) {                                  // uid, name, online, erlaubt
            prow.add((parent, rx, ry, w3) -> {
                UILabel bg = listRow(s, parent, rx, ry, w3 - 6, 40);
                child(s, bg, shorten(e[1], 22), 10, 1, w3 - 190, 21, 14).setClickable(false);
                UILabel on = child(s, bg, "1".equals(e[2]) ? "online" : "offline", 10, 20, w3 - 190, 17, 12);
                on.setClickable(false);
                on.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                UILabel[] b = new UILabel[2];
                b[0] = button(s, bg, L(p, "erlaubt", "allowed"), w3 - 172, 5, 78, 30, () -> {      // Farben direkt aendern: Scrollposition bleibt
                    allowed.put(e[0], e[1]);
                    saveSettings();
                    highlight(b[0], true);
                    highlight(b[1], false);
                });
                b[1] = button(s, bg, L(p, "gesperrt", "blocked"), w3 - 91, 5, 78, 30, () -> {
                    allowed.remove(e[0]);
                    saveSettings();
                    highlight(b[0], false);
                    highlight(b[1], true);
                });
                for (UILabel l : b) l.setFontSize(12);
                highlight(b[0], "1".equals(e[3]));
                highlight(b[1], !"1".equals(e[3]));
            });
        }
        listBox(s, "players", prow, rx0, y, rw, PH - 28 - y, 44);
    }

    /** Hintergrund einer Listenzeile (nicht klickbar), auch in Scroll-Listen. */
    private UILabel listRow(Session s, UIElement parent, float x, float y, float w, float h) {
        UILabel l = new UILabel("");
        boolean top = parent == s.panel;
        l.setPosition(top ? x + s.ox : x, top ? y + s.oy : y, false);
        l.setSize(w, h, false);
        l.setBackgroundColor(0.086f, 0.098f, 0.13f, 1f);
        parent.addChild(l);
        return l;
    }

    private void newRadio(Session s) {
        s.radioName = "";
        s.radioUrl = "";
        s.check = null;
        s.ticked = false;
        showRadioAdd(s);
    }


    /** Admin: neuen Sender eintragen, pruefen und mit Haekchen freigeben. */
    private void showRadioAdd(Session s) {
        leaveEditor(s);
        s.mode = Mode.RADIO_ADD;
        Player p = s.player;
        float W = 760;
        shell(s, L(p, "Neuen Sender hinzufügen", "Add new station"), "admin", () -> showAdmin(s));
        float y = 60;
        text(s, L(p, "Name", "Name"), 18, y, 120, 32, 14);
        s.nameField = field(s, s.radioName, 140, y, W - 158, 32, 60);
        y += 40;
        text(s, L(p, "Stream-Adresse", "Stream address"), 18, y, 120, 32, 14);
        s.urlField = field(s, s.radioUrl, 140, y, W - 158, 32, 400);
        y += 38;
        UILabel h = text(s, L(p, "Direkte MP3- oder OGG-Stream-Adresse (http:// oder https://). Playlists (.m3u/.pls) werden aufgelöst.",
                "Direct MP3 or OGG stream address (http:// or https://). Playlists (.m3u/.pls) are resolved."), 140, y, W - 158, 18, 12);
        h.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        y += 28;
        UILabel tb = button(s, s.testing ? L(p, "Prüfe …", "Checking …") : L(p, "Sender prüfen", "Check station"), 140, y, 220, 32,
                s.testing ? null : () -> readFieldsThen(s, () -> startRadioTest(s)));
        if (!s.testing) highlight(tb, true);
        y += 46;
        Radio.Check c = s.check;
        if (c != null) {
            if (c.ok) {
                UILabel ok = text(s, "✔ " + L(p, "Erreichbar, Format ", "Reachable, format ") + c.format
                        + (c.stationName.isEmpty() ? "" : "  ·  " + L(p, "Sender meldet: ", "Station says: ") + shorten(c.stationName, 40)), 18, y, W - 36, 26, 14);
                ok.setFontColor(0.55f, 0.9f, 0.55f, 1f);
            } else {
                UILabel er = text(s, "✘ " + c.error, 18, y, W - 36, 40, 13);
                er.setTextWrap(true);
                er.setFontColor(1f, 0.45f, 0.4f, 1f);
                y += 14;
            }
            y += 28;
            for (String w : c.warnings) {
                UILabel wl = text(s, w, 18, y, W - 36, 20, 12);
                wl.setFontColor(1f, 0.75f, 0.35f, 1f);
                y += 22;
            }
            y += 8;
        }
        if (c != null && c.ok) {
            String who = p.getName() + " (Steam-ID " + p.getUID() + ")";
            checkbox(s, 18, y, W - 36, L(p, "Ich bin berechtigt, diesen Sender auf meinem Server für andere Spieler abzuspielen (Lizenz, z. B. GEMA), "
                    + "und weiß, dass der Sender die IP-Adressen der Zuhörer sieht. Freigabe durch: " + who,
                    "I am entitled to play this station to other players on my server (licence) and I know that the station "
                    + "sees the listeners' IP addresses. Approved by: " + who), s.ticked, () -> readFieldsThen(s, () -> { s.ticked = !s.ticked; showRadioAdd(s); }));
            y += 56;
            boolean can = s.ticked;
            UILabel save = button(s, L(p, "Sender freigeben und speichern", "Approve and save station"), 18, y, 320, 36, can ? () -> readFieldsThen(s, () -> {
                String nm = s.radioName.trim().isEmpty() ? (c.stationName.isEmpty() ? "Radio" : c.stationName) : s.radioName.trim();
                Radio.Sender rs = radios.add(shorten(nm, 60), c.url, c.format, p.getName(), p.getUID());
                log(p.getName() + " (" + p.getUID() + ") hat den Radiosender \"" + rs.name + "\" freigegeben: " + rs.url);
                s.check = null;
                s.ticked = false;
                showAdmin(s);
            }) : null);
            if (can) highlight(save, true);
            else text(s, L(p, "(erst das Häkchen setzen)", "(tick the box first)"), 350, y, 300, 36, 12);
        }
    }

    /** Inhalt der beiden Textfelder holen (kommt vom Spieler), danach then im Haupttakt ausfuehren. */
    private void readFieldsThen(Session s, Runnable then) {
        net.risingworld.api.ui.UITextField nf = s.nameField, uf = s.urlField;
        if (nf == null || uf == null) {
            then.run();
            return;
        }
        Player p = s.player;
        nf.getCurrentText(p, nameText -> uf.getCurrentText(p, urlText -> {
            Runnable r = () -> {
                synchronized (lock) {
                    if (sessions.get(p.getDbID()) != s || s.mode != Mode.RADIO_ADD) return;
                    String nu = urlText == null ? "" : urlText.trim();
                    if (!nu.equals(s.radioUrl.trim())) {                 // andere Adresse: neu pruefen
                        s.check = null;
                        s.ticked = false;
                    }
                    s.radioName = nameText == null ? "" : nameText;
                    s.radioUrl = nu;
                    then.run();
                }
            };
            mainQueue.add(r);
        }));
    }

    private void startRadioTest(Session s) {
        if (s.testing) return;
        s.check = null;
        s.ticked = false;
        s.testing = true;
        Player p = s.player;
        final String url = s.radioUrl;
        final boolean en = isEnglish(p);
        showRadioAdd(s);
        Thread th = new Thread(() -> {
            Radio.Check c = Radio.test(url, en);
            mainQueue.add(() -> {
                synchronized (lock) {
                    s.testing = false;
                    s.check = c;
                    if (sessions.get(p.getDbID()) == s && s.mode == Mode.RADIO_ADD) showRadioAdd(s);
                }
            });
        }, "Musik-Sendertest");
        th.setDaemon(true);
        th.start();
    }

    /** Admin: MP3-Musik freigeben. Erstmals fuer alles, danach nur fuer neu hinzugekommene Titel (die alten laufen weiter). */
    private void showMp3Approve(Session s, Runnable then) {
        leaveEditor(s);
        s.mode = Mode.MP3_OK;
        s.afterApprove = then;
        Player p = s.player;
        boolean first = !mp3Approved();
        int n = lib.held.size();
        float W = 700, y = 54, rowsH = first ? 0 : Math.min(8, n) * 29;
        String title = first ? L(p, "Musik freigeben (Admin, einmalig)", "Approve music (admin, once)")
                : L(p, "Neue Musik: " + n + " Titel", "New music: " + n + (n == 1 ? " track" : " tracks"));
        frame(s, title, W, 340 + rowsH, () -> closeSession(s));
        if (first) {
            text(s, L(p, "Bis zur Freigabe bleibt die MP3-Musik auf diesem Server aus. Später bestätigst du nur neue Titel.",
                    "Until you approve, the MP3 music on this server stays off. Later you only confirm new tracks."), 18, y, W - 36, 24, 14);
            y += 36;
        } else {
            List<RowMaker> rows = new ArrayList<>();
            for (Library.Track t : lib.held) {
                rows.add((parent, rx, ry, w) -> {
                    UILabel bg = listRow(s, parent, rx, ry, w - 6, 26);
                    child(s, bg, shorten(full(t), 54), 10, 0, w * 0.62f, 26, 13).setClickable(false);
                    UILabel f = child(s, bg, shorten(t.key, 32), w * 0.64f, 0, w * 0.35f - 10, 26, 12);
                    f.setClickable(false);
                    f.setFontColor(0.63f, 0.65f, 0.69f, 1f);
                });
            }
            listBox(s, "held", rows, 18, y, W - 36, rowsH, 29);
            y += rowsH + 14;
        }
        String text = first
                ? L(p, "Ich bestätige, dass ich die nötigen Nutzungsrechte an den eingelesenen Titeln habe. Für den Mehrspielerbetrieb habe ich geprüft, dass die Lizenz auch die öffentliche Wiedergabe erlaubt.",
                    "I confirm that I have the necessary rights to use the tracks. For multiplayer use, I have checked that the licence also permits public playback.")
                : L(p, "Ich bestätige, dass ich die nötigen Nutzungsrechte an den neu eingelesenen Titeln habe. Für den Mehrspielerbetrieb habe ich geprüft, dass die Lizenz auch die öffentliche Wiedergabe erlaubt.",
                    "I confirm that I have the necessary rights to use the newly added tracks. For multiplayer use, I have checked that the licence also permits public playback.");
        if (first) {
            checkbox(s, 18, y + 8, W - 36, text, s.ticked, () -> { s.ticked = !s.ticked; showMp3Approve(s, then); });
        } else {
            UILabel q = text(s, text, 18, y, W - 36, 44, 15);
            q.setTextWrap(true);
        }
        y += 60;
        boolean ready = !first || s.ticked;
        UILabel ok = button(s, L(p, "Bestätigen", "Confirm"), 18, y, 270, 38, ready ? () -> {
            String day = new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm").format(new java.util.Date());
            if (first) {
                consent.setProperty(MP3_KEY, day + "|" + p.getName() + "|" + p.getUID());
                saveConsent();
                markKnown(new ArrayList<>(lib.tracks.values()), day + "|" + p.getName());
                log("Admin " + p.getName() + " (" + p.getUID() + ") hat die MP3-Musik freigegeben.");
            } else {
                log("Admin " + p.getName() + " (" + p.getUID() + ") hat " + lib.held.size() + " neue(n) Titel freigegeben.");
                markKnown(new ArrayList<>(lib.held), day + "|" + p.getName());
                lib.scan();
                for (Session x : new ArrayList<>(sessions.values())) if (x != s && x.mode == Mode.PLAYER) showPlayer(x);
            }
            approveDone(s);
        } : null);
        if (ready) highlight(ok, true);
        button(s, L(p, "Später", "Later"), 300, y, 160, 38, () -> approveDone(s));
        UILabel by = text(s, L(p, "Freigabe durch: ", "Approved by: ") + shorten(p.getName(), 24), 474, y, W - 492, 38, 12);
        by.setTextAlign(TextAnchor.MiddleRight);
        by.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        y += 56;
        UILabel note = text(s, "", 18, y, W - 36, 46, 1);                // Haftungshinweis: nur Information, klein auf grauem Grund
        note.setBackgroundColor(0.15f, 0.16f, 0.19f, 1f);
        UILabel nt = text(s, L(p, "Dieses Plugin ist nur ein Abspieler und enthält keine Musik. Der Autor übernimmt keine Haftung für die abgespielten Inhalte.",
                "This plugin is only a player and contains no music. The author accepts no liability for the content played."), 30, y + 3, W - 60, 40, 12);
        nt.setTextWrap(true);
        nt.setFontColor(0.7f, 0.72f, 0.76f, 1f);
    }

    private void approveDone(Session s) {
        s.ticked = false;
        Runnable then = s.afterApprove;
        s.afterApprove = null;
        if (then != null) then.run();
        else closeSession(s);
    }



    // ------------------------------------------------------------------ verzoegertes Freigeben

    private void disposeLater(Asset a) {
        if (a != null) latePending.put(a, System.currentTimeMillis() + 60_000L);
    }

    private void purgeLate(boolean all) {
        long now = System.currentTimeMillis();
        for (Map.Entry<Asset, Long> e : new ArrayList<>(latePending.entrySet())) {
            if (all || e.getValue() <= now) {
                latePending.remove(e.getKey());
                ModelRuntime.quiet(e.getKey());
            }
        }
    }

    // ------------------------------------------------------------------ Flaggen

    private static TextureAsset makeFlag(boolean uk) {
        try {
            int w = 60, h = 40;
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            try {
                if (uk) {
                    g.setColor(new Color(1, 33, 105));
                    g.fillRect(0, 0, w, h);
                    g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(8f));
                    g.drawLine(0, 0, w, h);
                    g.drawLine(0, h, w, 0);
                    g.setColor(new Color(200, 16, 46));
                    g.setStroke(new BasicStroke(3f));
                    g.drawLine(0, 0, w, h);
                    g.drawLine(0, h, w, 0);
                    g.setColor(Color.WHITE);
                    g.fillRect(0, h / 2 - 7, w, 14);
                    g.fillRect(w / 2 - 7, 0, 14, h);
                    g.setColor(new Color(200, 16, 46));
                    g.fillRect(0, h / 2 - 4, w, 8);
                    g.fillRect(w / 2 - 4, 0, 8, h);
                } else {
                    g.setColor(Color.BLACK);
                    g.fillRect(0, 0, w, h / 3);
                    g.setColor(new Color(221, 0, 0));
                    g.fillRect(0, h / 3, w, h / 3);
                    g.setColor(new Color(255, 206, 0));
                    g.fillRect(0, 2 * h / 3, w, h - 2 * h / 3);
                }
            } finally {
                g.dispose();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return TextureAsset.load(out.toByteArray());
        } catch (Throwable t) {
            log("Flagge konnte nicht erzeugt werden: " + t);
            return null;
        }
    }

    // ------------------------------------------------------------------ Speichern / Laden

    private File stationsDir() {
        return new File(getPath(), "stations");
    }

    private File settingsFile() {
        return new File(getPath(), "settings.properties");
    }

    private static void store(Properties p, File f, String comment) {
        f.getParentFile().mkdirs();
        try (OutputStream out = new FileOutputStream(f)) {
            p.store(out, comment);
        } catch (IOException e) {
            log("Speichern fehlgeschlagen (" + f.getName() + "): " + e);
        }
    }

    private static Properties read(File f) throws IOException {
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(f)) {
            p.load(in);
        }
        return p;
    }

    private void saveSettings() {
        Properties p = new Properties();
        p.setProperty("maxPerPlayer", String.valueOf(maxPerPlayer));
        p.setProperty("allowAll", String.valueOf(allowAll));
        p.setProperty("defaultRadius", String.valueOf(defaultRadius));
        p.setProperty("minRadius", String.valueOf(minRadius));
        p.setProperty("maxRadius", String.valueOf(maxRadius));
        p.setProperty("linkRadius", String.valueOf(linkRadius));
        p.setProperty("defaultVolume", String.valueOf(defaultVolume));
        p.setProperty("stopGameMusic", String.valueOf(stopGameMusic));
        p.setProperty("animations", String.valueOf(animations));
        p.setProperty("animRange", String.valueOf(animRange));
        p.setProperty("animInterval", String.valueOf(animInterval));
        p.setProperty("matAnimInterval", String.valueOf(matAnimInterval));
        p.setProperty("rotLead", String.valueOf(rotLead));
        p.setProperty("rotSpeedScale", String.valueOf(rotSpeedFactor));
        p.setProperty("viewRange", String.valueOf(viewRange));
        p.setProperty("keyFallback", String.valueOf(keyFallback));
        p.setProperty("interactDistance", String.valueOf(interactDistance));
        p.setProperty("mirrorX", String.valueOf(mirrorX));
        p.setProperty("streamMusic", String.valueOf(streamMusic));
        p.setProperty("crosshairIcon", String.valueOf(crosshairIcon));
        p.setProperty("colliderLayer", String.valueOf(colliderLayer));
        p.setProperty("scrollLists", String.valueOf(scrollLists));
        p.setProperty("scrollStep", String.valueOf(scrollStep));
        p.setProperty("scalesMigrated", String.valueOf(scalesMigrated));
        p.setProperty("jukeboxScaled", String.valueOf(jukeboxScaled));
        p.setProperty("speakerScaled", String.valueOf(speakerScaled));
        p.setProperty("scaled102", String.valueOf(scaled102));
        p.setProperty("tvScaled", String.valueOf(tvScaled));
        p.setProperty("keepRange", String.valueOf(keepRange));
        p.setProperty("lightIntensity", String.valueOf(lightIntensity));
        p.setProperty("seekDelay", String.valueOf(seekDelay));
        p.setProperty("playerConsent", String.valueOf(playerConsent));
        p.setProperty("serverWide", String.valueOf(serverWideId));
        for (Map.Entry<String, Float> e : defaultScale.entrySet()) p.setProperty("scale." + e.getKey(), String.valueOf(e.getValue()));
        p.setProperty("nextId", String.valueOf(nextId));
        int i = 0;
        for (Map.Entry<String, String> e : allowed.entrySet()) {
            p.setProperty("allowed." + i + ".uid", e.getKey());
            p.setProperty("allowed." + i + ".name", e.getValue());
            i++;
        }
        p.setProperty("allowed.count", String.valueOf(i));
        int li = 0;
        for (Map.Entry<String, String> e : langs.entrySet()) {
            p.setProperty("lang." + li + ".uid", e.getKey());
            p.setProperty("lang." + li + ".code", e.getValue());
            li++;
        }
        p.setProperty("lang.count", String.valueOf(li));
        store(p, settingsFile(), "Musik-Plugin Einstellungen (nur bei gestopptem Server aendern)");
    }

    private void loadSettings() {
        File f = settingsFile();
        if (!f.exists()) {
            saveSettings();
            return;
        }
        try {
            Properties p = read(f);
            maxPerPlayer = clampI(gi(p, "maxPerPlayer", maxPerPlayer), 1, MAX_PER_PLAYER_LIMIT);
            allowAll = gb(p, "allowAll", allowAll);
            minRadius = clampF(gf(p, "minRadius", minRadius), 1f, 50f);
            maxRadius = clampF(gf(p, "maxRadius", maxRadius), minRadius, 500f);
            linkRadius = clampF(gf(p, "linkRadius", linkRadius), 10f, 500f);
            defaultRadius = clampF(gf(p, "defaultRadius", defaultRadius), minRadius, maxRadius);
            defaultVolume = clampF(gf(p, "defaultVolume", defaultVolume), 0.1f, 1.5f);
            stopGameMusic = gb(p, "stopGameMusic", stopGameMusic);
            animations = gb(p, "animations", animations);
            animRange = clampF(gf(p, "animRange", animRange), 5f, 200f);
            animInterval = clampF(gf(p, "animInterval", animInterval), 0.1f, 2f);
            rotLead = clampF(gf(p, "rotLead", rotLead), 0.2f, 3f);
            rotSpeedFactor = clampF(gf(p, "rotSpeedScale", rotSpeedFactor), 0.001f, 4f);   // alter Schluessel rotSpeedFactor wird bewusst ignoriert
            matAnimInterval = clampF(gf(p, "matAnimInterval", matAnimInterval), 0.2f, 5f);
            viewRange = clampF(gf(p, "viewRange", viewRange), 20f, 500f);
            keyFallback = gb(p, "keyFallback", keyFallback);
            interactDistance = clampF(gf(p, "interactDistance", interactDistance), 1f, 20f);
            mirrorX = gb(p, "mirrorX", mirrorX);
            streamMusic = gb(p, "streamMusic", streamMusic);
            crosshairIcon = gb(p, "crosshairIcon", crosshairIcon);
            colliderLayer = gi(p, "colliderLayer", colliderLayer);
            scrollLists = gb(p, "scrollLists", scrollLists);
            scrollStep = clampF(gf(p, "scrollStep", scrollStep), 0.5f, 200f);
            scalesMigrated = gb(p, "scalesMigrated", false);
            jukeboxScaled = gb(p, "jukeboxScaled", false);
            speakerScaled = gb(p, "speakerScaled", false);
            scaled102 = gb(p, "scaled102", false);
            tvScaled = gb(p, "tvScaled", false);
            keepRange = clampF(gf(p, "keepRange", keepRange), 0f, 200f);
            lightIntensity = clampF(gf(p, "lightIntensity", lightIntensity), 0f, 20f);
            seekDelay = clampF(gf(p, "seekDelay", seekDelay), 0f, 10f);
            playerConsent = gb(p, "playerConsent", false);
            serverWideId = gi(p, "serverWide", -1);
            for (String k : p.stringPropertyNames()) {
                if (k.startsWith("scale.")) defaultScale.put(k.substring(6), clampF(gf(p, k, 1f), 0.3f, 5f));
            }
            nextId = Math.max(1, gi(p, "nextId", 1));
            allowed.clear();
            int n = gi(p, "allowed.count", 0);
            for (int i = 0; i < n; i++) {
                String uid = p.getProperty("allowed." + i + ".uid");
                if (uid != null && !uid.isEmpty()) allowed.put(uid, p.getProperty("allowed." + i + ".name", uid));
            }
            langs.clear();
            int ln = gi(p, "lang.count", 0);
            for (int i = 0; i < ln; i++) {
                String uid = p.getProperty("lang." + i + ".uid");
                String code = p.getProperty("lang." + i + ".code", "de");
                if (uid != null && !uid.isEmpty()) langs.put(uid, "en".equals(code) ? "en" : "de");
            }
        } catch (Exception e) {
            log("Einstellungen konnten nicht gelesen werden: " + e);
        }
        saveSettings();     // neue Schluessel ergaenzen
    }

    private void saveStation(Station st) {
        Properties p = new Properties();
        p.setProperty("id", String.valueOf(st.id));
        p.setProperty("ownerUid", st.ownerUid);
        p.setProperty("ownerName", st.ownerName);
        p.setProperty("model", st.model);
        p.setProperty("x", String.valueOf(st.x));
        p.setProperty("y", String.valueOf(st.y));
        p.setProperty("z", String.valueOf(st.z));
        p.setProperty("yaw", String.valueOf(st.yaw));
        p.setProperty("scale", String.valueOf(st.scale));
        p.setProperty("radius", String.valueOf(st.radius));
        p.setProperty("volume", String.valueOf(st.volume));
        p.setProperty("mode", String.valueOf(st.mode));
        p.setProperty("shared", String.valueOf(st.shared));
        p.setProperty("playing", String.valueOf(st.playing));
        p.setProperty("track", st.trackKey == null ? "" : st.trackKey);
        p.setProperty("playlist", st.playlist == null ? "" : st.playlist);
        p.setProperty("position", String.valueOf(st.position(System.currentTimeMillis())));
        p.setProperty("lightLevel", String.valueOf(st.lightLevel));
        p.setProperty("lightMode", String.valueOf(st.lightMode));
        p.setProperty("lightShift", String.valueOf(st.lightShift));
        p.setProperty("lightEvery", String.valueOf(st.lightEvery));
        p.setProperty("lightQuality", String.valueOf(st.lightQuality));
        p.setProperty("linkedTo", String.valueOf(st.linkedTo));
        p.setProperty("tilt", String.valueOf(st.tilt));
        p.setProperty("beamAngle", String.valueOf(st.beamAngle));
        p.setProperty("beamVisible", String.valueOf(st.beamVisible));
        p.setProperty("colorMode", String.valueOf(st.colorMode));
        p.setProperty("chase", String.valueOf(st.chase));
        p.setProperty("swingMode", String.valueOf(st.swingMode));
        p.setProperty("swingDeg", String.valueOf(st.swingDeg));
        p.setProperty("groupEdit", String.valueOf(st.groupEdit));
        p.setProperty("autoLink", String.valueOf(st.autoLink));
        p.setProperty("glowColor", String.valueOf(st.glowColor));
        p.setProperty("glowSync", String.valueOf(st.glowSync));
        store(p, new File(stationsDir(), "station_" + st.id + ".properties"), "Musikanlage");
    }

    private void loadStations() {
        File[] fs = stationsDir().listFiles((d, n) -> n.startsWith("station_") && n.endsWith(".properties"));
        if (fs == null) return;
        Arrays.sort(fs);
        for (File f : fs) {
            try {
                Properties p = read(f);
                Station st = new Station();
                st.id = gi(p, "id", 0);
                if (st.id <= 0) continue;
                st.ownerUid = p.getProperty("ownerUid", "");
                st.ownerName = p.getProperty("ownerName", "?");
                st.model = p.getProperty("model", "");
                if ("Discokugel Test".equals(st.model)) st.model = "Discokugel";      // Prototyp aus der Testphase
                if (st.model.startsWith("Leuchtkugel ")) st.model = "Leuchtkugel";     // Varianten aus der Testphase
                st.x = gf(p, "x", 0);
                st.y = gf(p, "y", 0);
                st.z = gf(p, "z", 0);
                st.yaw = gf(p, "yaw", 0);
                st.scale = clampF(gf(p, "scale", 1f), 0.3f, 5f);
                st.radius = clampF(gf(p, "radius", defaultRadius), minRadius, maxRadius);
                st.volume = clampF(gf(p, "volume", defaultVolume), 0.1f, 1.5f);
                st.mode = clampI(gi(p, "mode", 0), 0, Station.MODES - 1);
                st.playlist = p.getProperty("playlist", "");
                st.shared = gb(p, "shared", false);
                st.playing = gb(p, "playing", false);
                st.trackKey = p.getProperty("track", "");
                if (st.trackKey.startsWith("server/")) st.trackKey = st.trackKey.substring(7);   // alte Ablage (bis 1.0-c)
                st.elapsedMs = Math.max(0, Long.parseLong(p.getProperty("position", "0")));
                st.lightLevel = clampI(gi(p, "lightLevel", 100), 10, 500);
                st.lightMode = clampI(gi(p, "lightMode", Station.LIGHT_AUTO), 0, 2);
                st.lightShift = gb(p, "lightShift", false);
                st.lightEvery = clampI(gi(p, "lightEvery", 1), 1, 16);
                st.lightQuality = clampI(gi(p, "lightQuality", 2), 0, 2);
                st.linkedTo = gi(p, "linkedTo", -1);
                st.tilt = clampF(gf(p, "tilt", 0f), -90f, 90f);
                st.beamAngle = clampI(gi(p, "beamAngle", 30), 10, 90);
                st.beamVisible = gb(p, "beamVisible", false);
                st.colorMode = clampI(gi(p, "colorMode", 0), 0, 1);
                st.chase = gb(p, "chase", false);
                st.swingMode = clampI(gi(p, "swingMode", 0), 0, 3);
                st.swingDeg = clampI(gi(p, "swingDeg", 15), 5, 60);
                st.groupEdit = gb(p, "groupEdit", true);
                st.autoLink = gb(p, "autoLink", true);
                st.glowColor = clampI(gi(p, "glowColor", -1), -1, 0xFFFFFF);
                st.glowSync = gb(p, "glowSync", false);
                st.armOut = false;
                stations.put(st.id, st);
                nextId = Math.max(nextId, st.id + 1);
                if (st.playing) st.armOut = true;
            } catch (Exception e) {
                log("Anlage nicht lesbar (" + f.getName() + "): " + e);
            }
        }
    }

    private static int gi(Properties p, String k, int d) {
        try { return Integer.parseInt(p.getProperty(k, String.valueOf(d)).trim()); } catch (Exception e) { return d; }
    }

    private static float gf(Properties p, String k, float d) {
        try { return Float.parseFloat(p.getProperty(k, String.valueOf(d)).trim()); } catch (Exception e) { return d; }
    }

    private static boolean gb(Properties p, String k, boolean d) {
        String v = p.getProperty(k);
        return v == null ? d : Boolean.parseBoolean(v.trim());
    }

    private static int clampI(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float clampF(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
