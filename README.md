# Musik – Musikanlagen für Rising World / Music stations for Rising World

Plugin für [Rising World](https://www.rising-world.net) (aktuelle Unity-Version; Plugins werden über die Java-Plugin-API geschrieben): 14 animierte Musikanlagen, Lichtshow (Discokugel, Leuchtkugel, Strahler), Internetradio, Player-Fenster, Playlists, Hörradius. **Keine Musik enthalten.**
Plugin for Rising World (current Unity version; plugins are written with the Java Plugin API): 14 animated music stations, light show (disco ball, glow ball, spotlight), internet radio, player window, playlists, hearing radius. **No music included.**

**Download:** [https://github.com/Suf-Blafos/rw-plugin-musik/releases/latest](https://github.com/Suf-Blafos/rw-plugin-musik/releases/latest) → `Musik.zip`

[Deutsch](#musik-105--musikanlagen-für-rising-world) · [English](#musik-105--music-stations-for-rising-world) · [Quellcode / Source code](#quellcode--source-code)

---

## Musik 1.05 – Musikanlagen für Rising World

Mit diesem Plugin stellst du echte Musikanlagen in deine Welt. Anlage anschauen, F drücken und im Menü bedienen. Die Musik hört nur, wer in der Nähe ist. Solange man eine laufende Anlage hört, schweigt die Spielmusik – Schritte, Wind und Tiere bleiben hörbar.

Das Plugin läuft im Einzelspieler und auf Multiplayer-Servern.

### Neu in Version 1.05

**Benötigt Rising World ab 0.9.4.5.**

- **Neues Menü:** ein großes Fenster mit festem Menü links, nur der Inhalt rechts wechselt. F öffnet MP3 oder Internetradio, je nachdem, was gerade läuft, `/music` öffnet „Alle Anlagen“.
- **Lichtshow** mit drei neuen Geräten, deren Licht im Takt der Musik wechselt (der Takt jedes Titels wird beim ersten Abspielen einmal bestimmt):
  - **Discokugel:** Spiegelkugel an der Decke, drei farbige Lichter mit Schatten werfen viele Lichtpunkte in den Raum.
  - **Leuchtkugel:** silberne Kugel mit warm leuchtenden, runden Punkten – Farbe einstellbar, auf Wunsch wechselnd mit den Lichtern.
  - **Strahler:** Bühnenstrahler für Boden, Wand oder Decke (automatisch), Lichtkegel 10–90°, neigbar, Lauflicht, sichtbarer Lichtkegel; koppelt sich automatisch an eine spielende Anlage in der Nähe (bis 10 je Anlage). Der Kopf bewegt sich auf Wunsch im Takt – gemeinsam, gegenläufig oder als Welle; „Gemeinsam einstellen“ gilt für alle gekoppelten Strahler.
- Alle drei spielen selbst Musik oder werden mit einer Anlage im Umkreis gekoppelt (ab Werk bis 100 m).
- Seite „Lichtshow“: Lichtstärke bis 500 %, Modus (Automatisch / Im Takt / Lautstärke), Wechsel jeden 1.–16. Schlag. „Meine Einstellungen“: eigene Lichtstärke, Blitzeffekte aus (bei Lichtempfindlichkeit), Internetradio und Sprache – nur für einen selbst.
- **Internetradio:** Der Admin trägt Sender ein, das Plugin prüft sie (nur http/https, Weiterleitungen geprüft, Playlists aufgelöst, MP3/OGG), der Admin gibt jeden Sender mit Häkchen frei. Laufender Titel wird angezeigt, sofern der Sender ihn mitschickt. Spieler bestätigen vor dem ersten Hören einmal, dass der Sender ihre IP-Adresse sieht; `/music aus` / `/music an` schaltet das Radio für sich ab und an.
- **Serverweit abspielen** (nur Admin, nur Radio): ein Sender für alle Spieler auf dem Server, alle anderen Anlagen verstummen solange.
- **MP3-Freigabe durch den Admin** (einmalig, mit Häkchen, Name und Steam-ID automatisch); später bestätigt er beim Einlesen nur neue Titel; die Bestätigung durch jeden Spieler ist jetzt optional (ab Werk aus).
- **Admin-Seite** mit allen Einstellungen, **Alle Anlagen** (nächste zuerst) mit Bedienen, Verschieben und Löschen.
- Modelle überarbeitet: Orgel ohne Lücken, weniger Flimmern an Radio und Stereoanlage.

### Neu in Version 1.04

- Fortschrittsbalken im Player-Fenster mit gespielter Zeit und Gesamtlänge; ein Klick auf den Balken springt an diese Stelle (für alle Zuhörer).
- Nachzügler steigen synchron ein: Sobald der Titel beim Spieler wirklich läuft, wird der Ton an die Uhr der Anlage angeglichen.
- Exakte Liedlängen vom Spiel (auch bei MP3s mit variabler Bitrate), dadurch kürzere Übergänge zwischen den Titeln.
- Nicht abspielbare Titel werden übersprungen und im Log genannt.

### Neu in Version 1.03

- „Verwaltung der Anlage“ ist jetzt eine eigene Seite statt eines Radialmenüs. Alle Fenster sind gleich groß, „Zurück“ und „X“ stehen immer an derselben Stelle.
- ESC schließt das Plugin-Fenster, ohne dass das Spielmenü aufgeht.
- Die Spielmusik bleibt jetzt auch in den Pausen zwischen zwei Titeln und während des Plattenwechsels der Jukebox aus.
- Größe im Editor jetzt bis 500 %.
- Lautsprecher-Membranen schwingen wie echte (Ring und Sicke stehen fest) und erst, wenn der Ton wirklich läuft.
- PA-Anlage mit neuem Mischpult (Display mit Lauftitel, VU-Meter, beleuchtete Tasten), verschraubtem Ständer und schwingenden Membranen; Jukebox mit drei Lautsprechern statt Stoff; viele Flacker-Korrekturen an den Modellen.

### Neu in Version 1.02

- Zwei neue Geräte: Spieluhr (Kästchen aus dunklem Edelholz mit Gold und rotem Samt, die Ballerina fährt beim Abspielen hoch und dreht sich) und Orgel (barocke Kabinettorgel in Schwarz/Gold oder als „Orgel Holz“ ganz in Mahagoni, mit sich bewegenden Tasten und Notenleuchte).
- Hörweite: Der eingestellte Radius stimmt jetzt mit dem überein, was man hört. Bis 60 % des Radius ist die Musik voll laut, danach klingt sie bis zum 1,5-fachen Radius aus.
- Kein abruptes Liedende mehr: Am Ende eines Titels wird der Ton über ca. 4 Sekunden ausgeblendet, erst dann startet der nächste Titel.
- Drehende Teile laufen jetzt flüssig ohne Ruckeln (Jukebox-Teller, Plattenteller, Ballerina).
- Viel echtere Optik: Holz, Gold und Metall bestehen jetzt aus Foto-Texturen (ambientCG, CC0), dazu viele kleine Verbesserungen und Flacker-Korrekturen an den Modellen.
- TV wird jetzt mit 150 % aufgestellt.
- Update von 1.0 oder 1.01: Musik.jar, models und icons ersetzen, die Musik bleibt einfach liegen (siehe „Update“ weiter unten).

### Die 17 Geräte

Jedes Gerät hat eigene Animationen, die nur laufen, solange Musik spielt:

- Stereoanlage: blaue Spektrum-Anzeige, leuchtender Ring am Drehknopf
- PA-Anlage: Mischpult mit LEDs, das Lichtband wechselt alle 10 s die Farbe, die Boxen zeigen zum Publikum
- Lautsprecher: schwarze Standbox aus gemaserter Esche, pumpende Membranen, blaue LED-Leiste
- Lautsprecher klein: die Membranen pumpen im Takt
- Trichterlautsprecher: alter, rostiger Blechtrichter für Wand oder Mast, leicht nach unten geneigt, rotes Kontrolllicht
- Stereoanlage alt: der Tonarm schwenkt auf die Platte, der Teller dreht sich, die VU-Zeiger schwingen
- Radio alt: die Antenne fährt aus, Glasskala und magisches Auge leuchten
- Wanddisplay: zeigt Titel, Interpret und Liedlänge
- Schalttafel: zweizeiliges LCD mit Lauftext, leuchtende Knöpfe, schwingende VU-Zeiger
- TV: großer Wandbildschirm mit Playlist, laufendem Titel und den nächsten 5 Titeln
- Jukebox: Regal mit 16 Singles und einem Greifarm. Bei jedem Titelwechsel hebt der Tonarm ab, der Arm stellt die Platte ins Regal zurück, holt eine neue und legt sie auf – erst dann startet das Lied. Dazu ein Farbbogen mit weichen Übergängen und eine warme Innenbeleuchtung.
- Spieluhr (neu): Der Deckel klappt auf, die Ballerina fährt aus einer Öffnung im Boden hoch und dreht sich, Spielwalze und Aufziehschlüssel drehen sich mit, innen leuchtet ein dezentes Licht.
- Discokugel (neu): Spiegelkugel an der Decke, dreht sich, Lichtpunkte im Takt
- Leuchtkugel (neu): silberne Kugel mit warm leuchtenden Punkten, runde Lichtpunkte im Takt
- Strahler (neu): Bühnenstrahler für Boden, Wand oder Decke, Lichtkegel im Takt
- Orgel / Orgel Holz: barocke Kabinettorgel mit Pfeifenprospekt, zwei Manualen und Pedal. Die Tasten bewegen sich, als würde jemand spielen, eine Messing-Notenleuchte beleuchtet Noten und Tasten. Eine Bank gibt es bewusst nicht, die kann man passend selbst bauen.

### Bedienung

- F auf eine Anlage öffnet das Menü: links stehen immer alle Seiten, rechts der Inhalt. „Musik (MP3)“ zeigt Playlists, Titelliste (Klick spielt den Titel) und „Jetzt läuft“ mit Fortschrittsbalken, Lautstärke und Wiedergabe-Modi. Nochmal F, X oder ESC schließt das Fenster.
- Haben mehrere Spieler das Fenster derselben Anlage offen, sehen alle jede Änderung sofort.
- Anlage einstellen (nur Besitzer und Admin): Hörradius, Lautstärke, wer bedienen darf, verschieben, drehen, Gerät und Größe ändern, löschen.
- /music öffnet „Alle Anlagen“ (Spieler: „Meine Anlagen“). „Neue Anlage“ links stellt eine weitere auf.
- Im Editor setzt du die Anlage per Pfeiltasten. Du kannst sie drehen, die Größe einstellen (30–500 %) und Hörradius sowie Lautstärke festlegen. Wandgeräte setzt du direkt ans Fadenkreuz.

### Rechte

- Admins dürfen alles und beliebig viele Anlagen aufstellen.
- Erlaubte Spieler dürfen bis zu 3 Anlagen aufstellen (einstellbar).
- Bedienen dürfen der Besitzer und Admins. Ist eine Anlage für alle freigegeben, darf es jeder.

### Musik und Playlists

- Das Plugin enthält keine Musik. Der Admin legt MP3-Dateien in den Ordner Plugins\Musik\music. Danach reicht im Spiel „Musik neu einlesen“, ein Neustart ist nicht nötig.
- Playlists: Jeder Unterordner wird eine Playlist, z. B. music\Party-Abend. Wer keine Playlists will, legt einfach alles direkt in music.
- Empfohlene Dateinamen: Titel (Interpret).mp3, für eine feste Reihenfolge 01 - Titel (Interpret).mp3
- Keine Obergrenze für die Anzahl der Titel. Lieder werden erst geladen, wenn sie gespielt werden.
- Wer später in Hörweite kommt, steigt an der aktuellen Stelle ins Lied ein.
- Optional für den Trichterlautsprecher: eine bearbeitete Kopie Titel (Interpret) [Trichter].mp3 klingt blechern und wird nur von ihm gespielt.
- Legal verwendbare Musik gibt es zum Beispiel auf [pixabay.com/music](https://pixabay.com/music). (Weitere Infos dazu findest du in einem neuen [Beitrag](https://forum.rising-world.net/thread/15753-musikbox-musicplayer-jukebox-plugin/?postID=116438#post116438) weiter unten)

### Einstellungen

Admins ändern die Einstellungen im Spiel (Menü > Admin) oder in settings.properties:

- maxPerPlayer (3): Anlagen pro erlaubtem Spieler
- allowAll (false): jeder Spieler darf Anlagen aufstellen
- minRadius / maxRadius / defaultRadius (3 / 60 / 20): Hörradius in Metern
- defaultVolume (0.8): Startlautstärke
- stopGameMusic (true): Spielmusik aus, solange eine Anlage zu hören ist
- animations (true): Animationen an/aus
- animRange (30): Entfernung in Metern, bis zu der Animationen gezeigt werden
- viewRange (100): Sichtweite der Anlagen in Metern
- keepRange (25): so weit außerhalb des Radius läuft die Musik unhörbar weiter, damit sie nahtlos weiterspielt
- lightIntensity (1.0): Innenlicht der Jukebox (0 = aus)
- scale.<Modell>: Grundgröße je Gerät, z. B. scale.TV=1.5
- scrollLists (true): Listen im Player-Fenster mit Scrollbalken, false = Blättern
- linkRadius (100): Kugeln und Strahler koppeln bis zu dieser Entfernung (m)
- playerConsent (false): jeder Spieler muss beim ersten Verwenden selbst bestätigen

### Installation

- Den Ordner Musik aus dem Zip nach RisingWorld\Plugins\ kopieren, sodass Plugins\Musik\Musik.jar entsteht. Für Server gilt dasselbe im Plugins-Ordner des Servers.
- MP3-Dateien in Plugins\Musik\music legen (Unterordner = Playlists).
- Spiel bzw. Server starten und /music eingeben.

Eine ausführliche Anleitung liegt bei (ANLEITUNG.txt / INSTRUCTIONS.txt).

### Update

Die Musik muss dafür nicht neu hochgeladen werden:

- Spiel bzw. Server stoppen.
- Aus dem Zip nur Musik.jar sowie die Ordner models, icons und sounds nach Plugins\Musik kopieren und die vorhandenen Dateien überschreiben.
- Den Ordner music sowie settings.properties, zustimmungen.properties, musik_geprueft.properties, radio_sender.properties und die Ordner stations und takt nicht anfassen. Darin liegen deine Musik, die Einstellungen, die Freigaben, die Radiosender und die aufgestellten Anlagen.
- Mit OZ Tools (Plugin Manager) geht das Update automatisch; der Ordner music bleibt dabei unangetastet.
- Nach dem Update auf 1.05 fragt das Plugin den Admin beim ersten F bzw. /music einmal nach der MP3-Freigabe.
- Spiel bzw. Server starten. Alle Anlagen sind wieder da und spielen wie vorher.

### Texturen

Die Holz- und Metalltexturen stammen von [ambientCG](https://ambientcg.com) und sind gemeinfrei (CC0): [Wood027](https://ambientcg.com/a/Wood027), [Wood007](https://ambientcg.com/a/Wood007), [Metal048C](https://ambientcg.com/a/Metal048C) und [Metal061B](https://ambientcg.com/a/Metal061B). Alle übrigen Texturen (Stoffe, Lack, Displays, Intarsien, Ballerina, Noten usw.) hat Claude für das Plugin selbst generiert.

### Rechtlicher Hinweis

Dieses Plugin ist ein reiner Abspieler und enthält keine Musik. Welche Musik abgespielt wird, entscheidet allein der Administrator. Er trägt dafür die volle Verantwortung und haftet selbst.

Auf Multiplayer-Servern darf nur lizenzierte Musik abgespielt werden, deren Lizenz die Wiedergabe für andere Spieler erlaubt.

Der Administrator gibt die MP3-Musik einmalig im Spiel frei (mit Häkchen; Name, Steam-ID und Datum werden lokal gespeichert). Optional kann er verlangen, dass auch jeder Spieler beim ersten Verwenden bestätigt. Internetradio-Sender gibt der Admin einzeln frei; es werden keine Sender mitgeliefert, und nichts wird online gespeichert.

Ich stelle nur den Player zur Verfügung und übernehme, soweit gesetzlich zulässig, keine Haftung für die Nutzung. Das Plugin wird ohne Gewähr bereitgestellt.

Dieses Plugin wurde mit Hilfe von AI (Claude) erstellt. Es wurde im Einzelspieler und auf einem Multiplayer-Server getestet, der Code wurde aber nicht von einem professionellen Entwickler geprüft. Der Quellcode liegt bei, Rückmeldungen sind willkommen. Nutzung auf eigene Verantwortung.
Trotz der AI-Unterstützung wurden ca 15 Stunden Arbeit in das Plugin investiert, vorsichtig geschätzt ;-)

Viel Spaß beim Musikhören!

SUF

---

## Musik 1.05 – Music stations for Rising World

This plugin adds real music stations to your world. Look at a station, press F and control it in the menu. Only players nearby hear the music. While you hear a running station, the game music is muted – footsteps, wind and animals stay audible.

The plugin works in singleplayer and on multiplayer servers.

### New in version 1.05

**Requires Rising World 0.9.4.5 or newer.**

- **New menu:** one large window with a fixed menu on the left, only the content on the right changes. F opens MP3 or internet radio, depending on what is playing, `/music` opens "All stations".
- **Light show** with three new devices whose light changes to the beat of the music (the beat of every track is analysed once on first play):
  - **Disco ball:** mirror ball on the ceiling, three coloured lights with shadows cast many light spots into the room.
  - **Glow ball:** silver ball with warmly glowing round dots – colour adjustable, optionally changing with the lights.
  - **Spotlight:** stage spotlight for floor, wall or ceiling (automatic), beam 10–90°, tiltable, chaser, visible beam; links itself to a playing station nearby (up to 10 per station). Optionally the head moves to the beat – together, opposite or as a wave; "Set up together" applies to all linked spotlights.
- All three play music themselves or are linked to a station in range (up to 100 m by default).
- "Light show" page: brightness up to 500 %, mode (automatic / to the beat / by volume), change every 1st–16th beat. "My settings": own brightness, flash effects off (for light sensitivity), internet radio and language – only for yourself.
- **Internet radio:** the admin adds stations, the plugin checks them (http/https only, redirects checked, playlists resolved, MP3/OGG), the admin approves each station with a tick box. The current title is shown if the station sends it. Players confirm once before listening that the station sees their IP address; `/music off` / `/music on` turns the radio off and on for themselves.
- **Play server-wide** (admin only, radio only): one station for all players on the server, all other stations go silent meanwhile.
- **MP3 approval by the admin** (once, with a tick box, name and Steam ID filled in automatically); later only new tracks are confirmed when rescanning; confirmation by every player is now optional (off by default).
- **Admin page** with all settings, **All stations** (nearest first) with Operate, Move and Delete.
- Models improved: organ without gaps, less flicker on the vintage radio and stereo.

### New in version 1.04

- Progress bar in the player window with elapsed time and total length; clicking the bar jumps to that point (for all listeners).
- Latecomers join in sync: as soon as the track is really playing on their side, the audio is aligned with the station's clock.
- Exact track lengths from the game (also for variable bitrate MP3s), which means shorter transitions between tracks.
- Tracks that cannot be played are skipped and named in the log.

### New in version 1.03

- "Station management" is now a page of its own instead of a radial menu. All windows have the same size, "Back" and "X" are always in the same place.
- ESC closes the plugin window without opening the game menu.
- Game music now also stays off in the gaps between tracks and while the jukebox changes records.
- Size in the editor now up to 500 %.
- Speaker cones move like real ones (ring and surround stay fixed) and only once the sound is really playing.
- PA system with a new mixer (display with scrolling title, VU meters, lit buttons), bolted stand and moving cones; jukebox with three speakers instead of fabric; many flicker fixes on the models.

### New in version 1.02

- Two new devices: music box (dark fine-wood box with gold and red velvet; the ballerina rises and spins while music plays) and organ (baroque cabinet organ in black and gold, or as "Organ (wood)" entirely in mahogany, with moving keys and a music-desk lamp).
- Hearing range: the radius you set now matches what you hear. Up to 60 % of the radius the music is at full volume, then it fades out up to 1.5 times the radius.
- No more abrupt song endings: at the end of a track the sound fades out over about 4 seconds before the next track starts.
- Rotating parts now turn smoothly without stuttering (jukebox platter, turntable, ballerina).
- Much more realistic look: wood, gold and metal now use photo textures (ambientCG, CC0), plus many small improvements and flicker fixes on the models.
- The TV is now placed at 150 %.
- Update from 1.0 or 1.01: replace Musik.jar, models and icons, your music simply stays in place (see "Updating" further below).

### The 17 devices

Each device has its own animations, which only run while music is playing:

- Stereo: blue spectrum display, glowing ring on the knob
- PA system: mixer with LEDs, the light strip changes colour every 10 s, the speakers face the audience
- Speaker: black floor-standing box in grained ash, pumping cones, blue LED strip
- Small speakers: the cones pump to the music
- Horn speaker: old, rusty sheet-metal horn for a wall or mast, tilted slightly down, red pilot light
- Vintage stereo: the tonearm swings onto the record, the platter spins, the VU needles move
- Vintage radio: the antenna extends, the glass dial and magic eye glow
- Wall display: shows title, artist and duration
- Control panel: two-line LCD with scrolling text, glowing buttons, moving VU needles
- TV: large wall screen with playlist, current title and the next 5 tracks
- Jukebox: rack with 16 singles and a robot arm. On every track change the tonearm lifts, the arm puts the record back in the rack, fetches a new one and places it on the platter – only then does the song start. It also has a colour arch with smooth fades and warm interior lighting.
- Music box (new): the lid opens, the ballerina rises from an opening in the floor and spins, the cylinder and winding key turn along, and a soft light glows inside.
- Disco ball (new): mirror ball on the ceiling, rotates, light spots to the beat
- Glow ball (new): silver ball with warmly glowing dots, round light spots to the beat
- Spotlight (new): stage spotlight for floor, wall or ceiling, beam to the beat
- Organ / Organ (wood): baroque cabinet organ with a pipe front, two manuals and pedals. The keys move as if someone were playing, and a brass lamp lights up the music and keys. There is deliberately no bench, so you can build a matching one yourself.

### Usage

- F on a station opens the menu: all pages are always listed on the left, the content is on the right. "Music (MP3)" shows playlists, the track list (click to play) and "Now playing" with a progress bar, volume and play modes. F again, X or ESC closes the window.
- If several players have the window of the same station open, everyone sees every change immediately.
- Station settings (owner and admin only): hearing radius, volume, who may operate it, move, rotate, change device and size, delete.
- /music opens "All stations" (players: "My stations"). "New station" on the left places another one.
- In the editor you position the station with the arrow keys. You can rotate it, set the size (30–500 %) and adjust hearing radius and volume. Wall devices snap to the crosshair.

### Permissions

- Admins can do everything and place any number of stations.
- Allowed players can place up to 3 stations (configurable).
- Operating a station is allowed for the owner and admins. Once a station is shared with everyone, everyone can operate it.

### Music and playlists

- The plugin contains no music. The admin puts MP3 files into Plugins\Musik\music. After that, "Rescan music" in game is enough; no restart is needed.
- Playlists: every subfolder becomes a playlist, e.g. music\Party Night. If you don't want playlists, just put everything directly into music.
- Recommended file names: Title (Artist).mp3, for a fixed order 01 - Title (Artist).mp3
- No limit on the number of tracks. Songs are only loaded when they are played.
- Players who come into range later join the song at the current position.
- Optional for the horn speaker: an edited copy Title (Artist) [Trichter].mp3 sounds tinny and is only played by the horn speaker.
- Legally usable music is available, for example, at [pixabay.com/music](https://pixabay.com/music). (More information can be found in a new [post](https://forum.rising-world.net/thread/15753-musikbox-musicplayer-jukebox-plugin/?postID=116438#post116438) further below)

### Settings

Admins change the settings in game (menu > Admin) or in settings.properties:

- maxPerPlayer (3): stations per allowed player
- allowAll (false): every player may place stations
- minRadius / maxRadius / defaultRadius (3 / 60 / 20): hearing radius in metres
- defaultVolume (0.8): starting volume
- stopGameMusic (true): mute the game music while a station is audible
- animations (true): animations on/off
- animRange (30): distance in metres up to which animations are shown
- viewRange (100): view distance of stations in metres
- keepRange (25): how far outside the radius the music keeps playing silently, so it resumes seamlessly
- lightIntensity (1.0): jukebox interior light (0 = off)
- scale.<Model>: default size per device, e.g. scale.TV=1.5
- scrollLists (true): lists in the player window with scroll bars, false = pages
- linkRadius (100): balls and spotlights link up to this distance (m)
- playerConsent (false): every player has to confirm on first use themselves

### Installation

- Copy the Musik folder from the zip into RisingWorld\Plugins\, so that Plugins\Musik\Musik.jar exists. On a server, do the same in the server's plugins folder.
- Put MP3 files into Plugins\Musik\music (subfolders = playlists).
- Start the game or server and type /music.

A detailed manual is included (INSTRUCTIONS.txt / ANLEITUNG.txt).

### Updating

You do not need to upload your music again:

- Stop the game or server.
- From the zip, copy only Musik.jar and the folders models, icons and sounds into Plugins\Musik and overwrite the existing files.
- Leave the music folder, settings.properties, zustimmungen.properties, musik_geprueft.properties, radio_sender.properties and the stations and takt folders untouched. They contain your music, settings, approvals, radio stations and placed stations.
- With OZ Tools (Plugin Manager) the update is automatic; the music folder is left untouched.
- After updating to 1.05 the plugin asks the admin once for the MP3 approval on the first F or /music.
- Start the game or server. All stations are back and play as before.

### Textures

The wood and metal textures are from [ambientCG](https://ambientcg.com) and are in the public domain (CC0): [Wood027](https://ambientcg.com/a/Wood027), [Wood007](https://ambientcg.com/a/Wood007), [Metal048C](https://ambientcg.com/a/Metal048C) and [Metal061B](https://ambientcg.com/a/Metal061B). All other textures (fabrics, lacquer, displays, inlays, ballerina, sheet music etc.) were generated by Claude itself for the plugin.

### Legal notice

This plugin is a player only and contains no music. The administrator alone decides what music is played. They are fully responsible for it and are liable themselves.

On multiplayer servers, only licensed music may be played whose licence allows playback to other players.

The administrator approves the MP3 music once in game (with a tick box; name, Steam ID and date are stored locally). Optionally they can require every player to confirm on first use as well. Internet radio stations are approved by the admin one by one; no stations are included, and nothing is stored online.

I only provide the player and accept no liability for its use, to the extent permitted by law. The plugin is provided as is, without warranty.

This plugin was created with the help of AI (Claude). It has been tested in singleplayer and on a multiplayer server, but the code has not been reviewed by a professional developer. The source code is included, and feedback is welcome. Use at your own risk.
Despite the AI support, about 15 hours of work went into the plugin - a conservative estimate ;-)

Have fun listening!

SUF

Danke an Lautern und Diodor für den Testlauf auf dem Multiplayer Server und die Rückmeldungen, die ich schon von anderen Spielern bekommen habe.
Thanks to Lautern and Diodor for the test run on the multiplayer server and for the feedback I've already received from other players.

---

## Quellcode / Source code

| Ordner / Folder | Inhalt / Contents |
|---|---|
| `plugin/src/musik` | Java-Quellcode des Plugins / plugin source code |
| `plugin/resources/plugin.yml` | Plugin-Beschreibung / plugin descriptor |
| `plugin/icons` | Symbole für das Radialmenü / radial menu icons |
| `modell-generator` | Python-Generator für alle 3D-Modelle und Texturen (numpy, Pillow) / generator for all 3D models and textures |
| `simulator` | Ersatzklassen der Plugin-API und automatischer Test / API stubs and automated test |
| `docs` | ANLEITUNG.txt (Deutsch), INSTRUCTIONS.txt (English) |

**Bauen / Build** (Java 21, `PluginAPI.jar` aus der Rising-World-Installation `RisingWorld/Data/SDK`, ab Spielversion 0.9.4.5, nicht enthalten / from your Rising World installation `RisingWorld/Data/SDK`, game version 0.9.4.5 or newer, not included):

```
javac --release 21 -cp PluginAPI.jar -d build plugin/src/musik/*.java
mkdir -p build/resources && cp plugin/resources/plugin.yml build/resources/
jar cf Musik.jar -C build .
```

Die Modelle entstehen mit `modell-generator/build.py` (Python 3, numpy, Pillow). Die Skripte enthalten teils noch Pfade der Entwicklungsumgebung und müssen ggf. angepasst werden.
The models are generated with `modell-generator/build.py`. Some scripts still contain paths from the development environment and may need adjusting.


### OZ Tools

Server mit [OZ Tools](https://github.com/Devidian/rw-plugin-oz-tools) (ab 0.35.0) können Musik im Plugin Manager (`/ozt config`) auf Updates prüfen und aktualisieren. Das Release-Paket `Musik.zip` enthält genau den Ordner `Musik` mit einer einzigen `Musik.jar`; die Version in `plugin.yml` entspricht dem Release-Tag (`v1.04` → `1.04`). Der Ordner `music` enthält eine leere `.ozkeep`, damit Updates die Musik nicht anfassen.
Servers running OZ Tools (0.35.0+) can check for and install updates in the Plugin Manager. `Musik.zip` contains exactly the `Musik` folder with a single `Musik.jar`; the `plugin.yml` version matches the release tag. The `music` folder ships an empty `.ozkeep` so updates leave the music untouched.

Katalog-Eintrag / catalog entry (`externalPlugins`):

```json
{
  "name": "Musik",
  "repository": "Suf-Blafos/rw-plugin-musik",
  "directory": "Musik",
  "archive": "Musik.zip",
  "jar": "Musik.jar"
}
```

## Lizenz / License

Code, Modelle und selbst erzeugte Texturen: [MIT](LICENSE). Foto-Texturen von [ambientCG](https://ambientcg.com) (Wood027, Wood007, Metal048C, Metal061B): CC0 / gemeinfrei.
Code, models and generated textures: MIT. Photo textures from ambientCG: CC0 / public domain.

Der Programmcode wurde mit Hilfe von Claude (KI von Anthropic) erstellt. / The code was created with the help of Claude (AI by Anthropic).
