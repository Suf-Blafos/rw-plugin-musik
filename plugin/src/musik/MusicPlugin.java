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

    static final String VERSION = "1.04";

    // ------------------------------------------------------------------ Einstellungen (settings.properties)
    private int maxPerPlayer = 3;
    private boolean allowAll = false;
    private float defaultRadius = 20f;
    private float minRadius = 3f;
    private float maxRadius = 60f;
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
    private static final int PAGE = 6;
    private static final int SET_PAGE = 6;
    private static final float HYST = 3f;
    static final String PIXABAY = "https://pixabay.com/music";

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
    private Timer tickTimer, fastTimer;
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
        lib.streamed = streamMusic;
        int moved = lib.migrateOldLayout();
        if (moved > 0) log(moved + " Datei(en) aus music/server direkt nach music verschoben (neue Ablage).");
        lib.scan();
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
        log("Version " + VERSION + " gestartet. " + stations.size() + " Anlage(n), " + lib.tracks.size() + " Musiktitel (Ordner "
                + lib.serverDir().getAbsolutePath() + "), Modelle: " + models.names());
    }

    @Override
    public void onDisable() {
        synchronized (lock) {
            for (Session s : new ArrayList<>(sessions.values())) closeSession(s);
            if (tickTimer != null) tickTimer.kill();
            if (fastTimer != null) fastTimer.kill();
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
            if (!canUse(p)) {
                p.sendTextMessage(L(p, "Du darfst keine Musikanlagen verwalten. Frage einen Admin. (Freigegebene Anlagen kannst du mit F bedienen.)",
                        "You are not allowed to manage music stations. Ask an admin. (You can operate shared stations with F.)"));
                return;
            }
            if (!hasConsent(p)) {
                askConsent(p, () -> showMenu(openSession(p)));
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
            if (s.mode == Mode.PLAYER) {                          // Player-Fenster: wer die Anlage bedienen darf (auch Besucher)
                if (playerStation(s) == null) {
                    closeSession(s);
                    return;
                }
            } else if (s.mode == Mode.MANAGE) {                   // Verwaltung: Besitzer und Admins
                Station ms = stations.get(s.stationId);
                if (ms == null || !isOwnerOrAdmin(s.player, ms)) {
                    closeSession(s);
                    return;
                }
            } else if (s.mode != Mode.CONSENT && !canUse(s.player)) {   // Bestaetigen duerfen alle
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
                if (x.mode == Mode.PLAYER) {
                    try {
                        updatePlayer(x);
                    } catch (Throwable t) {
                        log("Player-Fenster: " + t);
                    }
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
                    for (GameObject go : pr.all()) p.addGameObject(go);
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

        // Zeitachse: laeuft nur, wenn jemand zuhoert
        st.listeners.clear();
        st.listeners.addAll(wantKeep);       // Sound laeuft (ausserhalb des Radius unhoerbar) weiter, solange man nicht weit weg ist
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
                if (st.position(now) >= t.durationMs - 150) {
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
        for (Integer id : new ArrayList<>(st.sounds.keySet())) {
            if (t == null || !st.listeners.contains(id) || !t.key.equals(st.soundTrack.get(id))) {
                stopSound(st, id);
            }
        }
        if (t != null) {
            for (Integer id : st.listeners) {
                Player p = byId.get(id);
                if (p != null && !st.sounds.containsKey(id)) startSound(st, p, t, now);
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
        for (GameObject go : pr.all()) {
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
            Sound s = p.playSound(a, false, st.volume, 1f, fullUntil(st), fadeEnd(st), pos);
            if (s == null) return;
            long ms = st.position(now);
            if (ms > 500) {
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
        if (t == null) return;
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

    /** Innenbeleuchtung an, solange die Anlage spielt (nur bei Aenderung senden). */
    private void updateLights(Station st) {
        ModelRuntime.Def def = models.def(st.model);
        if (def == null || def.data.lamps.isEmpty()) return;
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
        Session open = sessions.get(p.getDbID());
        if (open != null && open.mode == Mode.PLAYER && open.stationId == st.id) {   // erneut F: Fenster schliessen
            closeSession(open);
            return;
        }
        openPlayer(p, st);
    }

    // ------------------------------------------------------------------ Bestaetigung (Verantwortung fuer die Musik)

    private final java.util.Properties consent = new java.util.Properties();
    /** Bestaetigung beim ersten Verwenden ist immer Pflicht (bewusst keine Einstellung). */
    private final boolean requireConsent = true;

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
        return !requireConsent || consent.containsKey(p.getUID());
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
        frame(s, L(s, "Musik-Plugin – bitte einmalig bestätigen", "Music plugin – please confirm once"), w, null, () -> declineConsent(s));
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

    private static final float PW = 920, PH = 624;
    private static final float BAR_X = 96, BAR_Y = 444, BAR_W = PW - 192;

    /** Verweise auf die Elemente des Player-Fensters (fuer kleine Aktualisierungen ohne Neuaufbau). */
    private static final class PlayerView {
        String builtPlaylist, builtLang;
        List<Library.Track> listRef;
        boolean builtManage;
        UILabel header, title, artist, counter, status, bar, fill, knob, time, total, prev, play, stop, next, volFill, volText;
        UILabel[] modeBtns;
        final Map<String, UILabel[]> rows = new HashMap<>();     // Titel -> {Zeile, Nummer, Titel, Interpret, Laenge}
        String hlKey;
        final Map<UILabel, String> shown = new IdentityHashMap<>();
        int fillPx = -1, volPx = -1, modeShown = -1;
        Boolean playShown;
    }

    private void openPlayer(Player p, Station st) {
        Session s = openSession(p);
        s.stationId = st.id;
        showPlayer(s);
    }

    private Station playerStation(Session s) {
        Station st = stations.get(s.stationId);
        return st != null && canControl(s.player, st) ? st : null;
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
        boolean manage = isOwnerOrAdmin(p, st);
        v.builtManage = manage;
        swapPanel(s, newPanel(PW, PH));
        // Kopfzeile
        UILabel head = text(s, "<color=#D9BF8C><size=20><b>" + esc(modelLabel(p, st.model)) + "</b></size></color>   <color=#A0A5AF>·  "
                + esc(L(p, "Besitzer: ", "Owner: ") + st.ownerName) + "  ·  " + L(p, "Radius ", "Radius ") + Math.round(st.radius) + " m</color>",
                18, 10, 560, 32, 13);
        head.setRichTextEnabled(true);
        if (manage) {
            button(s, "⚙  " + L(p, "Verwaltung der Anlage", "Station management"), PW - 330, 12, 250, 30, () -> showManage(s));
        }
        UILabel x = button(s, "X", PW - 60, 12, 42, 30, () -> closeSession(s));
        danger(x);
        UILabel line = text(s, "", 14, 50, PW - 28, 1, 1);
        line.setBackgroundColor(0.24f, 0.25f, 0.28f, 1f);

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
                highlight(b, n.equals(cur));
            });
        }
        listBox(s, "pl", pl, 16, 84, 196, 204, 36);
        button(s, L(p, "Musik neu einlesen", "Rescan music"), 16, 296, 192, 28, () -> {
            rescanMusic(p);
            rebuildPlayers(null);
        });

        // Titelliste
        float lx = 222, lw = PW - 222 - 16;
        UILabel area = text(s, "", lx, 58, lw, 272, 1);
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
        listBox(s, "tr", rows, lx + 6, 92, lw - 12, 232, 32);

        // Jetzt laeuft
        float by = 342;
        UILabel box = text(s, "", 16, by, PW - 32, 236, 1);
        box.setBackgroundColor(0.10f, 0.114f, 0.15f, 1f);
        box.setBorder(1);
        box.setBorderColor(0.24f, 0.25f, 0.28f, 1f);
        v.header = text(s, "", 30, by + 6, 400, 20, 11);
        v.header.setFontColor(0.85f, 0.75f, 0.55f, 1f);
        v.counter = text(s, "", PW - 330, by + 6, 300, 20, 12);
        v.counter.setTextAlign(TextAnchor.MiddleRight);
        v.counter.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        v.title = text(s, "", 30, by + 24, PW - 260, 36, 24);
        v.artist = text(s, "", 30, by + 60, PW - 260, 24, 15);
        v.artist.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        v.status = text(s, "", PW - 330, by + 60, 300, 24, 13);
        v.status.setTextAlign(TextAnchor.MiddleRight);
        v.status.setFontColor(1f, 0.7f, 0.3f, 1f);
        // Fortschritt: Ton und Balken haengen an derselben Uhr der Anlage (Nachzuegler werden nachgestellt).
        // Klick auf den Balken springt an diese Stelle im Titel (fuer alle Zuhoerer).
        v.time = text(s, "", 30, BAR_Y - 9, 60, 26, 14);
        v.time.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        v.time.setTextAlign(TextAnchor.MiddleRight);
        v.total = text(s, "", BAR_X + BAR_W + 8, BAR_Y - 9, 60, 26, 14);
        v.total.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        v.bar = text(s, "", BAR_X, BAR_Y, BAR_W, 8, 1);
        v.bar.setBackgroundColor(0.2f, 0.21f, 0.24f, 1f);
        v.bar.setBorderEdgeRadius(4, false);
        v.fill = text(s, "", BAR_X, BAR_Y, 1, 8, 1);
        v.fill.setBackgroundColor(0.85f, 0.6f, 0.25f, 1f);
        v.fill.setBorderEdgeRadius(4, false);
        v.knob = text(s, "", BAR_X - 7, BAR_Y - 3, 14, 14, 1);
        v.knob.setBackgroundColor(0.95f, 0.85f, 0.65f, 1f);
        v.knob.setBorderEdgeRadius(7, false);
        UILabel hit = text(s, "", BAR_X - 6, BAR_Y - 12, BAR_W + 12, 32, 1);      // unsichtbare Klickflaeche ueber dem Balken
        hit.setBackgroundColor(0f, 0f, 0f, 0f);
        hit.setClickable(true);
        s.evActions.put(hit.getID(), ev -> {
            Library.Track ct = currentTrack(st);
            if (ct == null) return;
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
        int[] order = { Station.MODE_ALL_LOOP, Station.MODE_ONE_LOOP, Station.MODE_SONG_ONCE, Station.MODE_ONCE, Station.MODE_SHUFFLE };
        v.modeBtns = new UILabel[Station.MODES];
        float mx = 30, my = ty + 50;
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
        float vx = PW - 230;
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
        v.volText = text(s, "", vx + 20, ty + 26, 136, 16, 10);
        v.volText.setTextAlign(TextAnchor.MiddleCenter);
        v.volText.setFontColor(0.63f, 0.65f, 0.69f, 1f);
        decorate(s, PW, PH);
        updatePlayer(s);
    }

    /** Kleine Aktualisierung (jede Sekunde und nach jeder Aktion): nur was sich geaendert hat, wird gesendet. */
    private void updatePlayer(Session s) {
        PlayerView v = s.view;
        Station st = playerStation(s);
        if (st == null) {
            closeSession(s);
            return;
        }
        if (v == null || !st.playlist.equals(v.builtPlaylist) || tracksOf(st) != v.listRef
                || !(isEnglish(s.player) ? "en" : "de").equals(v.builtLang) || isOwnerOrAdmin(s.player, st) != v.builtManage) {
            showPlayer(s);
            return;
        }
        Player p = s.player;
        long now = System.currentTimeMillis();
        Library.Track t = currentTrack(st);
        List<Library.Track> l = v.listRef;
        int idx = t == null ? -1 : l.indexOf(t);
        setT(v, v.title, t == null ? L(p, "Keine Musik vorhanden", "No music available") : shorten(t.title, 60));
        setT(v, v.artist, t == null ? "" : shorten(t.artist, 70));
        setT(v, v.counter, idx >= 0 ? L(p, "Titel " + (idx + 1) + " von " + l.size(), "Track " + (idx + 1) + " of " + l.size()) : "");
        boolean changing = st.playing && now < st.holdUntil;
        if (!java.util.Objects.equals(v.shown.get(v.header), changing ? "c" : "n")) {
            v.header.setText(changing ? "CHANGING RECORD …" : L(p, "JETZT LÄUFT", "NOW PLAYING"));
            v.header.setFontColor(changing ? 1f : 0.85f, changing ? 0.6f : 0.75f, changing ? 0.2f : 0.55f, 1f);
            v.shown.put(v.header, changing ? "c" : "n");
        }
        setT(v, v.status, changing ? "Changing record …" : (!st.playing && t != null ? (st.elapsedMs > 0 ? L(p, "Pause", "Paused") : L(p, "Gestoppt", "Stopped")) : ""));
        long pos = t == null ? 0 : Math.max(0, Math.min(st.position(now), t.durationMs));
        setT(v, v.time, t == null ? "" : Mp3Info.format(pos));
        setT(v, v.total, t == null ? "" : Mp3Info.format(t.durationMs));
        int px = t == null || t.durationMs <= 0 ? 0 : Math.round(BAR_W * pos / (float) t.durationMs);
        if (px != v.fillPx) {
            v.fillPx = px;
            v.fill.setSize(Math.max(1, px), 8, false);
            v.knob.setPosition(BAR_X + px - 7 + s.ox, BAR_Y - 3 + s.oy, false);
            v.knob.setVisible(t != null);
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
        }
    }

    /** Fenster neu aufbauen (z. B. nach "Musik neu einlesen"); st == null: alle. */
    private void rebuildPlayers(Station st) {
        for (Session x : new ArrayList<>(sessions.values())) {
            if (x.mode == Mode.PLAYER && (st == null || x.stationId == st.id)) showPlayer(x);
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
        rebuildPlayers(st);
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
            sv.setPosition(x, y, false);
            sv.setSize(w, h, false);
            sv.setVerticalScrollerVisibility(UIScrollView.ScrollerVisibility.AlwaysVisible);
            sv.setHorizontalScrollerVisibility(UIScrollView.ScrollerVisibility.Hidden);
            sv.setMouseWheelScrollSize(rowH * 2);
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
        button(s, "▲", x + w - 30, y, 28, 28, page > 0 ? () -> { s.listPage.put(id, page - 1); showPlayer(s); } : null);
        UILabel pl = text(s, (page + 1) + "/" + pages, x + w - 34, y + h / 2 - 10, 36, 20, 10);
        pl.setTextAlign(TextAnchor.MiddleCenter);
        button(s, "▼", x + w - 30, y + h - 30, 28, 28, page < pages - 1 ? () -> { s.listPage.put(id, page + 1); showPlayer(s); } : null);
    }

    // ---------------- Seite "Verwaltung der Anlage" (Besitzer und Admin), im selben Fenster wie der Player
    // (frueher ein Radialmenue: der Wechsel zwischen Fenster und Radialmenue war hart, Texte wurden abgeschnitten)

    private void openManage(Player p, Station st) {
        if (!isOwnerOrAdmin(p, st)) {
            openPlayer(p, st);
            return;
        }
        Session s = openSession(p);
        s.stationId = st.id;
        showManage(s);
    }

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
        float W = 520;
        frame(s, L(p, "Verwaltung: ", "Management: ") + modelLabel(p, st.model), W, () -> showPlayer(s), null);
        float y = 64;
        // Hoerradius
        text(s, L(p, "Hörradius", "Hearing radius"), 18, y, 230, 32, 14);
        button(s, "−", 270, y, 50, 32, () -> {
            st.radius = Math.max(minRadius, st.radius - (st.radius > 20 ? 5f : 2f));
            applyVolumeRadius(st);
            showManage(s);
        });
        UILabel rv = text(s, Math.round(st.radius) + " m", 324, y, 120, 32, 15);
        rv.setTextAlign(TextAnchor.MiddleCenter);
        button(s, "+", 448, y, 50, 32, () -> {
            st.radius = Math.min(maxRadius, st.radius + (st.radius >= 20 ? 5f : 2f));
            applyVolumeRadius(st);
            showManage(s);
        });
        y += 44;
        // Nutzungsrechte
        text(s, L(p, "Bedienen dürfen", "Who may operate it"), 18, y, 200, 32, 14);
        UILabel r1 = button(s, L(p, "Nur ich + Admins", "Only me + admins"), 228, y, 154, 32, () -> { st.shared = false; saveStation(st); showManage(s); });
        UILabel r2 = button(s, L(p, "Alle Spieler", "All players"), 386, y, 112, 32, () -> { st.shared = true; saveStation(st); showManage(s); });
        highlight(r1, !st.shared);
        highlight(r2, st.shared);
        y += 56;
        // Weitere Seiten
        button(s, "✎  " + L(p, "Anlage bearbeiten (verschieben, drehen, Gerät, Größe, Lautstärke)",
                "Edit station (move, rotate, device, size, volume)"), 18, y, W - 36, 34, () -> {
                    if (st.editingBy >= 0 && st.editingBy != p.getDbID()) {
                        p.sendTextMessage(L(p, "Die Anlage wird gerade von jemand anderem bearbeitet.", "Someone else is editing this station."));
                        return;
                    }
                    s.backToManage = st.id;
                    showEditor(s, st);
                    s.backToManage = st.id;
                });
        y += 42;
        if (canUse(p)) {
            button(s, L(p, "Übersicht der Anlagen (wie /music)", "Station overview (like /music)"), 18, y, W - 36, 34, () -> {
                s.backToManage = st.id;
                showMenu(s);
            });
            y += 42;
        }
        if (p.isAdmin()) {
            button(s, "⚙  " + L(p, "Plugin-Einstellungen (Admin)", "Plugin settings (admin)"), 18, y, W - 36, 34, () -> {
                s.backToManage = st.id;
                showSettings(s);
            });
        }
    }

    // ------------------------------------------------------------------ Oberflaeche (/music)

    private enum Mode { MENU, EDIT, MUSIC, SETTINGS, CONSENT, PLAYER, MANAGE }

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
        int page, setPage, musicPage;
        int confirm = -1;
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

    /**
     * Einheitliches Fenster in der Groesse des Player-Fensters: Titel links oben, "Zurueck" (optional) und "X"
     * immer an derselben Stelle, Fusszeile. Der Inhalt (cw breit) wird mittig darunter gesetzt.
     */
    private void frame(Session s, String title, float cw, Runnable back, Runnable close) {
        swapPanel(s, newPanel(PW, PH));
        UILabel head = text(s, "<color=#D9BF8C><size=20><b>" + esc(title) + "</b></size></color>", 18, 10, 560, 32, 13);
        head.setRichTextEnabled(true);
        if (back != null) button(s, L(s, "Zurück", "Back"), PW - 170, 12, 100, 30, back);
        UILabel x = button(s, "X", PW - 60, 12, 42, 30, close != null ? close : () -> closeSession(s));
        danger(x);
        UILabel line = text(s, "", 14, 50, PW - 28, 1, 1);
        line.setBackgroundColor(0.24f, 0.25f, 0.28f, 1f);
        decorate(s, PW, PH);
        s.ox = Math.max(0, (PW - cw) / 2);
        s.oy = 10;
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
        UILabel c = text(s, "by SUF ツ  v" + VERSION, w - 140, h - 22, 130, 16, 9);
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
            case MUSIC: showMusic(s); break;
            case SETTINGS: showSettings(s); break;
            case CONSENT: showConsent(s); break;
            case PLAYER: showPlayer(s); break;
            case MANAGE: showManage(s); break;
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
        s.mode = Mode.MENU;
        Player p = s.player;
        boolean admin = p.isAdmin();
        List<Station> list = new ArrayList<>();
        for (Station st : stations.values()) if (isOwnerOrAdmin(p, st)) list.add(st);
        list.sort(Comparator.comparingInt(st -> st.id));
        int pages = Math.max(1, (list.size() + PAGE - 1) / PAGE);
        s.page = Math.max(0, Math.min(s.page, pages - 1));
        frame(s, L(s, "Musikanlagen", "Music stations"), 520, s.backToManage >= 0 ? () -> back(s) : null, null);
        text(s, admin ? L(s, "Admin-Ansicht: alle Anlagen (" + stations.size() + ")", "Admin view: all stations (" + stations.size() + ")")
                : L(s, "Deine Anlagen: " + countOwned(p.getUID()) + " von " + maxPerPlayer, "Your stations: " + countOwned(p.getUID()) + " of " + maxPerPlayer),
                10, 40, 500, 22, 13);
        boolean canCreate = admin || countOwned(p.getUID()) < maxPerPlayer;
        button(s, canCreate ? L(s, "Neue Anlage", "New station") : L(s, "Limit erreicht", "Limit reached"), 10, 68, 160, 30,
                canCreate ? () -> showEditor(s, null) : null);
        button(s, L(s, "Musik", "Music"), 180, 68, 160, 30, () -> { s.confirm = -1; showMusic(s); });
        if (admin) button(s, L(s, "Einstellungen", "Settings"), 350, 68, 160, 30, () -> { s.confirm = -1; showSettings(s); });
        if (list.isEmpty()) text(s, L(s, "Noch keine Anlage aufgestellt.", "No station placed yet."), 10, 112, 500, 26, 14);
        for (int i = s.page * PAGE; i < Math.min(list.size(), s.page * PAGE + PAGE); i++) {
            Station st = list.get(i);
            float y = 110 + (i - s.page * PAGE) * 54;
            Library.Track t = st.playing ? currentTrack(st) : null;
            text(s, "#" + st.id + "  " + modelLabel(p, st.model) + (st.shared ? L(s, "  (freigegeben)", "  (shared)") : ""), 10, y, 330, 22, 14);
            text(s, shorten(st.ownerName, 14) + "  |  X " + Math.round(st.x) + " Y " + Math.round(st.y) + " Z " + Math.round(st.z)
                    + "  |  " + (t != null ? "♪ " + shorten(t.title, 18) : L(s, "aus", "off")), 10, y + 22, 340, 20, 11);
            button(s, L(s, "Bearbeiten", "Edit"), 356, y + 6, 80, 34, () -> showEditor(s, st));
            boolean c = s.confirm == st.id;
            UILabel del = button(s, c ? L(s, "Sicher?", "Sure?") : L(s, "Löschen", "Delete"), 440, y + 6, 70, 34, () -> {
                if (s.confirm == st.id) {
                    deleteStation(st);
                    s.confirm = -1;
                } else {
                    s.confirm = st.id;
                }
                showMenu(s);
            });
            if (c) danger(del);
        }
        if (pages > 1) {
            button(s, "<", 10, 440, 60, 28, s.page > 0 ? () -> { s.page--; showMenu(s); } : null);
            UILabel pl = text(s, L(s, "Seite ", "Page ") + (s.page + 1) + " / " + pages, 80, 440, 360, 28, 13);
            pl.setTextAlign(TextAnchor.MiddleCenter);
            button(s, ">", 450, 440, 60, 28, s.page < pages - 1 ? () -> { s.page++; showMenu(s); } : null);
        }
        UILabel hint = text(s, L(s, "Bedienen: Anlage anschauen und F drücken.", "Operate: look at a station and press F."), 10, 472, 500, 20, 12);
        hint.setFontColor(0.85f, 0.75f, 0.55f, 1f);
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
        s.mode = Mode.EDIT;
        Player p = s.player;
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
                    if (dx * dx + dz * dz < 1f) return;            // zu nah (schaut auf die eigenen Fuesse)
                    d.x = hx;
                    d.y = hy + (wall ? -def.data.min[1] * d.scale : 0f);   // Wandgeraet auf dem Boden: aufrecht hinstellen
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
        for (GameObject go : s.preview.all()) s.player.addGameObject(go);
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
        float W = 440, H = 600;
        swapPanel(s, newPanel(W, H));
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
        List<String> names = models.names();
        int i = Math.max(0, names.indexOf(s.draft.model));
        for (int k = 0; k < names.size(); k++) {
            i = (i + dir + names.size()) % names.size();
            if (models.def(names.get(i)) != null) break;
        }
        ModelRuntime.Def before = models.def(s.draft.model);
        s.draft.model = names.get(i);
        s.draft.scale = scaleFor(s.draft.model);
        ModelRuntime.Def after = models.def(s.draft.model);
        buildPreview(s);
        buildEditorUI(s);
        if (before != null && after != null && before.data.wall != after.data.wall) placeAtCrosshair(s);   // Wand <-> Boden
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

    // ---------------- Meine Musik


    // ---------------- Musik (Titelliste; der Admin legt MP3s von Hand in den Ordner)

    private void showMusic(Session s) {
        leaveEditor(s);
        s.mode = Mode.MUSIC;
        Player p = s.player;
        List<Library.Track> all = lib.all;
        float W = 520, H = 600;
        frame(s, L(s, "Musik", "Music"), W, () -> showMenu(s), null);
        text(s, L(s, all.size() + " Titel, auf allen Anlagen verfügbar", all.size() + " tracks, available on all stations"), 10, 40, 500, 22, 13);
        UILabel info = text(s, p.isAdmin()
                ? L(s, "Neue Musik: MP3-Dateien (mit Lizenz!) in den Ordner Plugins/Musik/music legen und dann \"Neu einlesen\" drücken. Freie Musik z. B.: " + PIXABAY,
                    "New music: put MP3 files (with licence!) into Plugins/Musik/music and press \"Rescan\". Free music e.g.: " + PIXABAY)
                : L(s, "Die Musik wird vom Admin bereitgestellt. Hat er neue Titel abgelegt, drücke \"Neu einlesen\".",
                    "The music is provided by the admin. If he added new tracks, press \"Rescan\"."), 10, 64, 500, 44, 12);
        info.setTextWrap(true);
        info.setFontColor(1f, 0.82f, 0.45f, 1f);
        float y0 = 114;
        button(s, L(s, "Neu einlesen", "Rescan"), 10, 114, 500, 30, () -> { rescanMusic(p); showMusic(s); });
        y0 = 154;
        int per = 8;
        int pages = Math.max(1, (all.size() + per - 1) / per);
        s.musicPage = Math.max(0, Math.min(s.musicPage, pages - 1));
        if (all.isEmpty()) text(s, L(s, "Keine Musik vorhanden.", "No music available."), 10, y0, 500, 26, 14);
        for (int i = s.musicPage * per; i < Math.min(all.size(), s.musicPage * per + per); i++) {
            Library.Track t = all.get(i);
            float y = y0 + (i - s.musicPage * per) * 40;
            text(s, shorten(full(t), 56), 10, y, 500, 22, 14);
            UILabel d = text(s, Mp3Info.format(t.durationMs) + "   " + t.file.getName(), 10, y + 20, 500, 16, 10);
            d.setFontColor(0.7f, 0.7f, 0.75f, 1f);
        }
        if (pages > 1) {
            button(s, "<", 10, H - 70, 60, 28, s.musicPage > 0 ? () -> { s.musicPage--; showMusic(s); } : null);
            UILabel pl = text(s, (s.musicPage + 1) + " / " + pages, 80, H - 70, 360, 28, 13);
            pl.setTextAlign(TextAnchor.MiddleCenter);
            button(s, ">", 450, H - 70, 60, 28, s.musicPage < pages - 1 ? () -> { s.musicPage++; showMusic(s); } : null);
        }
    }

    /** Ordner music neu einlesen (Admin). Anlagen mit entferntem Titel springen auf den naechsten. */
    private long lastRescan;

    private void rescanMusic(Player p) {
        long now = System.currentTimeMillis();
        if (now - lastRescan < 10_000L) {
            p.sendTextMessage(L(p, "Die Musik wurde gerade erst eingelesen (" + lib.tracks.size() + " Titel).",
                    "The music was just rescanned (" + lib.tracks.size() + " tracks)."));
            return;
        }
        lastRescan = now;
        Set<String> before = new HashSet<>(lib.tracks.keySet());
        lib.scan();
        for (Station st : stations.values()) {
            if (!st.trackKey.isEmpty() && !lib.tracks.containsKey(st.trackKey)) {
                stopAllSounds(st);
                st.trackKey = "";
                st.elapsedMs = 0;
                if (lib.tracks.isEmpty()) stop(st);
            }
        }
        int added = 0;
        for (String k : lib.tracks.keySet()) if (!before.contains(k)) added++;
        int removed = 0;
        for (String k : before) if (!lib.tracks.containsKey(k)) removed++;
        p.sendTextMessage(L(p, "Musik neu eingelesen: " + lib.tracks.size() + " Titel (" + added + " neu, " + removed + " entfernt).",
                "Music rescanned: " + lib.tracks.size() + " tracks (" + added + " new, " + removed + " removed)."));
        log(p.getName() + " hat die Musik neu eingelesen: " + lib.tracks.size() + " Titel.");
    }

    // ---------------- Admin: Einstellungen

    private void showSettings(Session s) {
        leaveEditor(s);
        s.mode = Mode.SETTINGS;
        if (!s.player.isAdmin()) {
            showMenu(s);
            return;
        }
        float W = 480, H = 620;
        frame(s, L(s, "Einstellungen (Admin)", "Settings (admin)"), W, () -> back(s), null);
        float y = 44;
        y = setRow(s, y, L(s, "Max. Anlagen pro Spieler", "Max. stations per player"), String.valueOf(maxPerPlayer),
                () -> maxPerPlayer = Math.max(1, maxPerPlayer - 1), () -> maxPerPlayer = Math.min(MAX_PER_PLAYER_LIMIT, maxPerPlayer + 1));
        y = setRow(s, y, L(s, "Max. Hörradius (m)", "Max. hearing radius (m)"), String.valueOf(Math.round(maxRadius)),
                () -> maxRadius = Math.max(10f, maxRadius - 10f), () -> maxRadius = Math.min(300f, maxRadius + 10f));
        UILabel b1 = button(s, allowAll ? L(s, "Wer darf Anlagen aufstellen: ALLE Spieler", "Who may place stations: ALL players")
                : L(s, "Wer darf Anlagen aufstellen: nur erlaubte Spieler", "Who may place stations: allowed players only"), 10, y, 460, 30,
                () -> { allowAll = !allowAll; saveSettings(); showSettings(s); });
        highlight(b1, allowAll);
        y += 36;
        UILabel b2 = button(s, stopGameMusic ? L(s, "Spielmusik beim Zuhören: aus", "Game music while listening: off")
                : L(s, "Spielmusik beim Zuhören: an", "Game music while listening: on"), 10, y, 225, 30,
                () -> { stopGameMusic = !stopGameMusic; saveSettings(); showSettings(s); });
        highlight(b2, stopGameMusic);
        UILabel b3 = button(s, animations ? L(s, "Animationen: an", "Animations: on") : L(s, "Animationen: aus", "Animations: off"), 245, y, 225, 30,
                () -> { animations = !animations; saveSettings(); showSettings(s); });
        highlight(b3, animations);
        y += 36;
        button(s, L(s, "Musik neu einlesen (" + lib.tracks.size() + " Titel)", "Rescan music (" + lib.tracks.size() + " tracks)"),
                10, y, 460, 30, () -> { rescanMusic(s.player); showSettings(s); });
        y += 40;
        text(s, allowAll ? L(s, "Spielerliste (inaktiv, solange ALLE erlaubt sind)", "Player list (inactive while ALL are allowed)")
                : L(s, "Spieler (online oder bereits erlaubt)", "Players (online or already allowed)"), 10, y, 460, 22, 13);
        y += 26;
        List<String[]> entries = permissionEntries();
        int pages = Math.max(1, (entries.size() + SET_PAGE - 1) / SET_PAGE);
        s.setPage = Math.max(0, Math.min(s.setPage, pages - 1));
        if (entries.isEmpty()) text(s, L(s, "Keine Spieler online.", "No players online."), 10, y, 460, 26, 13);
        for (int i = s.setPage * SET_PAGE; i < Math.min(entries.size(), s.setPage * SET_PAGE + SET_PAGE); i++) {
            String[] e = entries.get(i);   // uid, name, online, allowed
            boolean ok = "1".equals(e[3]);
            float yy = y + (i - s.setPage * SET_PAGE) * 40;
            text(s, e[1] + ("1".equals(e[2]) ? "  (online)" : "  (offline)"), 10, yy, 290, 20, 13);
            text(s, ok ? L(s, "erlaubt", "allowed") : L(s, "nicht erlaubt", "not allowed"), 10, yy + 18, 290, 18, 11);
            UILabel b = button(s, ok ? L(s, "Entziehen", "Revoke") : L(s, "Erlauben", "Allow"), 320, yy + 2, 150, 32, () -> {
                if (ok) allowed.remove(e[0]);
                else allowed.put(e[0], e[1]);
                saveSettings();
                showSettings(s);
            });
            highlight(b, !ok);
        }
        if (pages > 1) {
            button(s, "<", 10, H - 70, 60, 28, s.setPage > 0 ? () -> { s.setPage--; showSettings(s); } : null);
            UILabel pl = text(s, (s.setPage + 1) + " / " + pages, 80, H - 70, 320, 28, 13);
            pl.setTextAlign(TextAnchor.MiddleCenter);
            button(s, ">", 410, H - 70, 60, 28, s.setPage < pages - 1 ? () -> { s.setPage++; showSettings(s); } : null);
        }
    }

    private float setRow(Session s, float y, String label, String value, Runnable minus, Runnable plus) {
        text(s, label, 10, y, 270, 30, 13);
        button(s, "−", 290, y, 44, 30, () -> { minus.run(); saveSettings(); showSettings(s); });
        UILabel v = text(s, value, 338, y, 84, 30, 14);
        v.setTextAlign(TextAnchor.MiddleCenter);
        button(s, "+", 426, y, 44, 30, () -> { plus.run(); saveSettings(); showSettings(s); });
        return y + 36;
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

    // ---------------- Admin: hochgeladene Musik pruefen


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
        p.setProperty("scalesMigrated", String.valueOf(scalesMigrated));
        p.setProperty("jukeboxScaled", String.valueOf(jukeboxScaled));
        p.setProperty("speakerScaled", String.valueOf(speakerScaled));
        p.setProperty("scaled102", String.valueOf(scaled102));
        p.setProperty("tvScaled", String.valueOf(tvScaled));
        p.setProperty("keepRange", String.valueOf(keepRange));
        p.setProperty("lightIntensity", String.valueOf(lightIntensity));
        p.setProperty("seekDelay", String.valueOf(seekDelay));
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
            scalesMigrated = gb(p, "scalesMigrated", false);
            jukeboxScaled = gb(p, "jukeboxScaled", false);
            speakerScaled = gb(p, "speakerScaled", false);
            scaled102 = gb(p, "scaled102", false);
            tvScaled = gb(p, "tvScaled", false);
            keepRange = clampF(gf(p, "keepRange", keepRange), 0f, 200f);
            lightIntensity = clampF(gf(p, "lightIntensity", lightIntensity), 0f, 20f);
            seekDelay = clampF(gf(p, "seekDelay", seekDelay), 0f, 10f);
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
