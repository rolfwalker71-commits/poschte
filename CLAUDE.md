# Poschte!

Einkaufslisten-App. Entscheide: ENTSCHEIDE.md, Entwürfe: mockups/, Stand: HANDOVER.md.

## Befehle (in server/)
`npm run dev` (Port 5211), `npm test`, `npm run typecheck`, `npm run cli -- einladung`, `npm run katalog`

## Architektur
- Node 22 ohne Framework, `node:sqlite`, `ws`. TypeScript läuft ohne Build (nur löschbare Syntax).
- `src/api.ts` Routen und Zugriffsregeln, `src/db.ts` Migrationen (nur anhängen), `src/realtime.ts` Verteilung.
- Jeder Zugriff geht über `requireMember`/`requireList`/`requireItem`; Fremdes ergibt 404. Neue Routen mit Test dafür.

## Benachrichtigungen
- `src/notify.ts` entscheidet wann und an wen, `src/push.ts` stellt zu (FCM HTTP v1 und Web Push, ohne Zusatzpakete); Arten und Regeln in `server/API.md`.
- Firebase-Dateien liegen nur im Datenverzeichnis des Servers (`FIREBASE_DIR`), Anleitung in README.md. Kein google-services-Plugin.
- Android: `push/` (Anmeldung, Anzeige, Dienst), `ui/Notifications.kt`. Web: `web/js/meldungen.js`, `web/sw.js`.

## Web-App fürs iPhone (in server/web/)
- Reine ES-Module ohne Build; strenge CSP (`src/static.ts`), Oberfläche nur über Textknoten (`js/ui.js`, kein innerHTML).
- `js/logik.js` spiegelt die Regeln aus Android `core/`; nach Änderungen an Catalog/Aisle/Frequent `npm run katalog` (Test prüft es).
- Bilder und Schrift liegen nur in `android/app/src/main/`; Docker holt sie über den Build-Kontext `app`.
- Neue Dateien der Oberfläche in `sw.js` (SHELL) eintragen. Ansichten bei Änderungen in Android und Web nachziehen.
- Test: `PUBLIC_URL=http://localhost:5297` (nur localhost darf http), Installation im iPhone-Simulator über Safari.

## Android (in android/, Vorbild: Circle)
`./gradlew testDebugUnitTest assembleDebug` (Java 21), `sh scripts/build-apk.sh`, `sh scripts/release.sh`.
- Ansichten: Kacheln (`ui/Tiles.kt`, Standard), Liste (`ui/ListView.kt`), Zettel (`ui/Note.kt`); Wahl in den Einstellungen, Schlüssel `ansicht` (Rückfall auf alten `kacheln`). Web: `.zettel` in `liste.js`/`app.css`. Wischen `ui/Swipe.kt`.
- Profilbilder: Server `photos` (Token-URL `/foto/<token>`, `avatar` = `p`+Token), jeder für jeden in der Gruppe; Android `ui/PersonSheet.kt`/`core/Photos.kt`, Web `personDialog`/`js/foto.js`.
- Kategorie-Farben: sechs feste Familien in `core/Families.kt` (Web `FAMILIES` in `js/ui.js`), Zuordnung der 16 Kategorien muss auf beiden Seiten gleich bleiben.
- `core/` Daten und Logik (`Store`: letzter Serverstand plus Warteschlange, `Catalog` Artikel), `ui/` Oberflächen, `update/` GitHub-Updater.
- Artikelbilder: `assets/artikel/*.webp`, erzeugt mit `scripts/artikel-bilder.py` (Higgsfield, kostet Credits: vorher fragen). Ein Test verlangt für jeden Katalogartikel ein Bild.
- Code-Kommentare und Commits für Android auf Englisch, Oberfläche Deutsch.
- Test: Debug-Build erlaubt http nur zu `10.0.2.2` (lokaler Server mit `PUBLIC_URL=http://10.0.2.2:5299`). Keine Testkonten auf dem Produktivserver.
- Vor einem Release den verkleinerten Release-Build im Emulator prüfen. Vorhandene AVDs nur mit `-read-only` starten.
- App-Icon (Poschtiwägeli, bewusst keine Einkaufstasche: zu nah an Bring!): `python3 scripts/app-icon.py`, nicht von Hand ändern.
- Gestaltung «Material You» (Vorlage `mockups/11-variante-a.png`): ab Android 12 dynamische Farben aus dem Hintergrundbild (`ui/Theme.kt`), darunter und in den Widgets die Petrol-Palette (`Brand`, `light`/`dark`). Die Gangfarben kommen aus den Kategorie-Familien (`aisleColor`/`aisleOn` in `ui/Header.kt`, `core/Families.kt`), nicht mehr aus dem Hintergrundbild. schmale Titelleiste `ListTop` (Titel, Avatar-Stapel, Zahnrad; bleibt oben), flache Fortschrittszeile `Progress`, Listen-Chips/Banner/Hinweise als erste Zeile des Rasters (scrollen weg), schwebende Leiste `FloatingBar` (Offen / Im Wägeli / Verlauf / Laden-Menü / Plus) in `ui/ListScreen.kt`; Kacheln `ui/Tiles.kt` (alle gleich hoch: `large` = Karten der Liste mit festem Platz für Name und zwei Infozeilen, 142 dp; `compact` = Einstellung «Kompakte Ansicht», vier Spalten). Gekauft wird per Doppeltippen. Web: gleiche Struktur in `liste.js`/`app.css`. Neben jedem Avatar steht der Name (`PersonPill`). Titelschrift Varela Round (`res/font/`, Lizenz in `assets/lizenzen/`); sie hat nur einen Schnitt, deshalb `FontSynthesis.None`.
- `without_grid` im Bildskript malt nur dünne Linien; Bögen ohne Gitter in `NO_GRID` eintragen. Eingeschlossene weisse Reste (Henkel, Löcher) werden nicht automatisch entfernt: nach `artikel-freistellen.py` die Prüfblätter ansehen.
- Artikelbilder sind freigestellt (WebP mit Alpha, kein weisser Grund): nach jedem `scripts/artikel-bilder.py` `python3 scripts/artikel-freistellen.py` laufen lassen (überspringt fertige, dauert rund 7 Minuten für alle). Web-App (`server/web/app.css`, Block «Material You», Tonklassen `ton0–2`) und Widgets (`widget/Widgets.kt`: `aisle`/`aisleOn`, dynamische Farben ab Android 12) folgen demselben Stil; auf dem iPhone feste Töne zur Petrol-Palette.
- `widget/` Glance-Widgets; Schreiben läuft über die Warteschlange im `Store`. R8: Keep-Regel für `ActionCallback` nicht entfernen.

## Grenzen
- Repo ist **öffentlich**: keine Schlüssel, Keystores, Firebase-Dateien.
- Push auf `main` baut das Image (ghcr.io/rolfwalker71-commits/poschte): nur nach Rückfrage pushen.
- Schweizer Schreibweise, Datum dd.mm.yyyy hh:mm.
