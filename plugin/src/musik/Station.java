package musik;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.risingworld.api.assets.MaterialAsset;
import net.risingworld.api.sounds.Sound;

/** Eine aufgestellte Musikanlage: gespeicherte Einstellungen und Laufzeitzustand. */
final class Station {

    // Wiedergabe-Modi
    static final int MODE_ALL_LOOP = 0;    // alle Titel endlos
    static final int MODE_ONE_LOOP = 1;    // ein Titel endlos
    static final int MODE_ONCE = 2;        // Playlist einmal durch
    static final int MODE_SONG_ONCE = 3;   // ein Titel einmal, dann Stopp
    static final int MODE_SHUFFLE = 4;     // Zufall (endlos)
    static final int MODES = 5;

    // ---------------- gespeichert
    int id;
    String ownerUid = "";
    String ownerName = "";
    String model = "";
    float x, y, z;
    float yaw;                 // Grad; das Modell zeigt mit der Vorderseite in diese Richtung
    float scale = 1f;
    float radius = 20f;
    float volume = 0.8f;
    int mode = MODE_ALL_LOOP;
    boolean shared;            // fuer alle Spieler (auch Besucher) bedienbar
    boolean playing;
    String playlist = "";      // Playlist (Unterordner von music), "" = alle Titel
    String trackKey = "";      // aktueller Titel
    String failedTrack;        // Titel, der beim Client nicht abspielbar war (nur einmal ueberspringen)
    long elapsedMs;            // Position im aktuellen Titel (beim Anhalten/Speichern)
    // Discokugel
    static final int LIGHT_AUTO = 0, LIGHT_BEAT = 1, LIGHT_LOUD = 2;
    int lightLevel = 100;      // Lichtstaerke in % (10-500)
    int lightMode = LIGHT_AUTO;
    int lightEvery = 1;        // Lichtwechsel nur bei jedem n-ten Schlag (1, 2, 4, 8, 16)
    boolean lightShift;        // Lichtwechsel um einen halben Schlag versetzt
    int lightQuality = 2;      // 2 = hoch (3 Farben mit Schatten), 1 = mittel (1 Licht), 0 = niedrig (keine Lichtpunkte)
    int linkedTo = -1;
    // Strahler
    float tilt;                // Neigung des Kopfes (Grad, + = nach oben)
    int beamAngle = 30;        // Oeffnungswinkel des Lichtkegels (Grad)
    boolean beamVisible;       // Lichtkegel in der Luft sichtbar (kostet Leistung)
    int colorMode;             // 0 = alle gleiche Farbe, 1 = wechselnd (jeder Strahler eine andere)
    static final int SWING_OFF = 0, SWING_SAME = 1, SWING_COUNTER = 2, SWING_WAVE = 3;
    int swingMode = SWING_OFF; // Strahler: Kopf hebt und senkt sich im Takt (aus / gemeinsam / gegenlaeufig / Welle)
    int swingDeg = 15;         // Schwenk nach oben und unten, Grad um die eingestellte Neigung
    boolean groupEdit = true;  // Strahler: Einstellungen gelten fuer alle gekoppelten Strahler gemeinsam
    boolean chase;             // Lauflicht: die gekoppelten Strahler leuchten nacheinander
    int glowColor = -1;        // Leuchtkugel: Farbe der Leuchtpunkte 0xRRGGBB (-1 = Werkseinstellung des Modells)
    boolean glowSync;          // Leuchtpunkte wechseln mit den Lichtern die Farbe
    final java.util.Map<String, String> glowKeys = new java.util.HashMap<>();   // Laufzeit: zuletzt gesendete Leuchtfarbe je Material
    boolean autoLink = true;   // koppelt sich selbst an eine spielende Anlage in der Naehe
    int sparkBeat = -2;        // Laufzeit: zuletzt gezeigter Schlag der funkelnden Plaettchen
    long sparkAt;         // gekoppelt an diese Anlage (folgt Titel und Takt, eigener Ton aus)

    Station copy() {
        Station s = new Station();
        s.id = id; s.ownerUid = ownerUid; s.ownerName = ownerName; s.model = model;
        s.x = x; s.y = y; s.z = z; s.yaw = yaw; s.scale = scale;
        s.radius = radius; s.volume = volume; s.mode = mode; s.shared = shared;
        s.playing = playing; s.trackKey = trackKey; s.playlist = playlist; s.elapsedMs = elapsedMs;
        s.lightLevel = lightLevel; s.lightMode = lightMode; s.lightShift = lightShift; s.lightEvery = lightEvery;
        s.tilt = tilt; s.beamAngle = beamAngle; s.beamVisible = beamVisible; s.colorMode = colorMode; s.chase = chase; s.swingMode = swingMode; s.swingDeg = swingDeg; s.groupEdit = groupEdit; s.autoLink = autoLink; s.glowColor = glowColor; s.glowSync = glowSync; s.lightQuality = lightQuality; s.linkedTo = linkedTo;
        return s;
    }

    // ---------------- Laufzeit
    final java.util.ArrayList<String> shuffleQueue = new java.util.ArrayList<>();   // Zufall: die naechsten Titel
    /** Ausblendende Sounds am Liedende: {Sound, Startlautstaerke, Startzeit, zuletzt gesendete Lautstaerke}. */
    final java.util.ArrayList<Object[]> fading = new java.util.ArrayList<>();
    long gapUntil;             // Pause zwischen zwei Titeln (bis das alte Lied ausgeblendet ist)
    final java.util.ArrayDeque<String> history = new java.util.ArrayDeque<>();       // zuletzt gespielte Titel (Zurueck)
    long runningSince = -1;    // Zeitpunkt, seit dem der Titel laeuft (-1 = angehalten, weil niemand zuhoert)
    final Set<Integer> viewers = new HashSet<>();          // Spieler, denen die Objekte gezeigt werden
    final Set<Integer> listeners = new HashSet<>();        // Spieler im Hoerradius
    final Map<Integer, ModelRuntime.Parts> parts = new HashMap<>();
    final Map<Integer, Sound> sounds = new HashMap<>();
    final Map<Integer, Long> radioRetry = new HashMap<>();   // Internetradio abgebrochen: erst ab dann neu starten (je Spieler)
    final Map<Integer, String> soundTrack = new HashMap<>();
    final Map<String, MaterialAsset> ownMats = new HashMap<>();   // eigene Kopien animierter Materialien
    int editingBy = -1;
    final Set<Integer> animNear = new HashSet<>();        // Spieler in Animationsreichweite
    boolean errorLogged, addErrorLogged, soundErrorLogged, animErrorLogged;        // Spieler, der die Anlage gerade im Editor verschiebt (sieht stattdessen die Vorschau)

    // Animationen
    float platterAngle;
    double rotTime;            // Sekunden, die sich die drehenden Teile schon gedreht haben (Winkel = rotTime * Grad/s)
    final Map<String, Boolean> partOn = new HashMap<>();
    long onSince;              // seit wann die Animationen laufen (0 = aus); fuer verzoegertes Hochfahren   // Orgeltasten gedrueckt / Kerzenflammen sichtbar
    boolean armOut;            // Tonarm auf der Platte
    boolean antennaOut;        // Antenne ausgefahren
    long antennaUntil;         // nach "F" bleibt die Antenne mindestens bis hier draussen
    final Map<String, Float> barLevel = new HashMap<>();
    boolean pumpOut;
    boolean matIdle = true;    // Materialien stehen auf "aus"
    long lastMoveAnim, lastMatAnim;
    final Map<String, Float> matVal = new HashMap<>();       // zuletzt gesetzte Helligkeit (nur bei Aenderung senden)
    final Map<String, Long> matSent = new HashMap<>();       // Material -> zuletzt gesendet (Animation)
    final Map<String, float[]> matCol = new HashMap<>();     // Material -> zuletzt gesendete Farbe
    final Map<String, Long> needleNext = new HashMap<>();    // Zeiger -> naechster Ausschlag
    // Anzeigen
    final Map<String, String> dispKey = new HashMap<>();     // Material -> gezeigtes Bild (Titel/aus)
    final Map<String, Integer> dispStep = new HashMap<>();   // Laufschrift: Schritt
    long dispNext;                                           // naechster Laufschrift-Schritt
    float progress;                                          // 0..1 Fortschritt des Titels
    long progressSent;                                       // zuletzt an die Spieler geschickt
    boolean progressRunning;
    // Plattenwechsel (Jukebox)
    long holdUntil;                                          // Ton startet erst danach
    long seqStart = -1;                                      // Beginn des Wechsel-Ablaufs (-1 = keiner)
    final Map<String, Integer> seqDone = new HashMap<>();    // Gruppe -> ausgefuehrte Schritte
    final Map<String, Float> seqOffset = new HashMap<>();    // Gruppe -> Verschiebung entlang seqAxis
    final Map<String, Float> seqAngle = new HashMap<>();     // Gruppe -> Winkel (ueberschreibt Tonarm-Stellung)
    final Map<String, Float> stepAngle = new HashMap<>();    // Gruppe -> aufsummierter Winkel (Magazin)
    // Plattenwechsler mit Regal (Jukebox)
    final Map<String, float[]> chOffset = new HashMap<>();   // Gruppe -> Verschiebung
    final Map<String, Float> chFlip = new HashMap<>();       // Gruppe -> Kippwinkel (flach/hochkant)
    int chSlot = -1;                                         // Regalfach, aus dem die aufgelegte Platte stammt
    final java.util.List<float[]> chSteps = new java.util.ArrayList<>();   // {t, gruppe(idx), dx, dy, dz, flip|NaN, dauer}
    final java.util.List<String> chGroups = new java.util.ArrayList<>();   // Gruppennamen zu den Schritten
    int chDone;

    /** Position im aktuellen Titel in ms. */
    long position(long now) {
        return elapsedMs + (runningSince >= 0 ? now - runningSince : 0);
    }

    void freeze(long now) {
        if (runningSince >= 0) {
            elapsedMs += now - runningSince;
            runningSince = -1;
        }
    }
}
