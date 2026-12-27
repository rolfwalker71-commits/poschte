# Poschte! Übergabe

Stand: 05.12.2026 22:02

## Ziel
Eigene Einkaufslisten-App statt Bring!, mit eigenem Server (https://poschte.rolfwalker.ch).
Repo https://github.com/rolfwalker71-commits/poschte (öffentlich). Entscheide: ENTSCHEIDE.md, Entwürfe: mockups/.

## Erledigter Stand
- **Server 0.1.0** (`server/`): in Betrieb (Rolf bestätigt am 05.12.2026). 16 Tests und Typecheck grün.
- **Server:** Einladungsseite mit Knopf «In der App öffnen» und Download-Link. Tests grün, auf Proxmox noch zu aktualisieren, Knopf **nicht** auf einem Gerät geprüft.
- **Android 0.1.0 (2026120501)** (`android/`, Vorbild Circle), GitHub-Release `app-0.1.0-2026120501`: Onboarding, Anmeldung per Einladung, Liste (Kacheln/Liste),
  Artikelwahl mit Suche, Kategorien, Mikrofon, Gruppen und Einladungs-QR, Einstellungen, Updater.
  **Geprüft** im Emulator (Android 16) gegen lokalen Server: Onboarding, Anmeldung über `poschte://`-Link, Hinzufügen, Abhaken,
  Echtzeit mit zweiter Person, zweite Gruppe, Offline-Abhaken mit Nachsenden, Dunkelmodus; im verkleinerten Release-Build
  Synchronisation und Start des QR-Scanners. 5 Unit-Tests.
  **Nicht geprüft:** echtes Handy (Ultra, Flip, Android 17), tatsächliches Scannen eines QR-Codes, Spracheingabe, Vibration,
  Listenansicht, eigener Artikel, Umbenennen/Löschen/Entfernen, Update-Installation, Anmeldung per https im Release-Build.

- **Neu am 05.12.2026, Android 0.1.1 (2026120502):** rund 560 Katalogartikel, alle mit Bild (neu u. a. Geschirr und Küche,
  Elektronik und Technik, Werkzeug und Garten, Büro und Hobby; Bilder per `scripts/artikel-bilder.py`), Platzhalterbild für eigene
  Artikel, 20 wählbare Avatare (Einstellungen oder Gruppe → eigenes Bild). Server: `users.avatar` (Migration 2),
  `poschte fehlende` listet selbst erfasste Artikel ohne Bild.
  **Geprüft:** Server- und Android-Tests; im verkleinerten Release-Build im Emulator Beitritt, neue Bilder, Suche, eigener Artikel
  mit Platzhalter, Avatarwahl; `fehlende` gegen lokalen Server.
  **Veröffentlicht** am 05.12.2026 als `app-0.1.1-2026120502` (APK + icon.png, Commit 696af88, Server-Image gebaut).

- **Android 0.1.2 (2026120503):** veröffentlicht am 05.12.2026 als `app-0.1.2-2026120503` (APK + icon.png, Commit ebf82bf). Kein Server-Update nötig.
  - Neues App-Icon «Poschtiwägeli» (`scripts/app-icon.py`; das alte war zu nah an Bring!), Logo im App-Kopf.
  - Mehr Farbe nach `mockups/05-farbe.png`: Kopf mit Markise (`ui/Header.kt`), Farben je Gang (`core/Aisle.kt`),
    Fortschrittskarte, Leerzustand, vier Kacheln nebeneinander, Name neben jedem Avatar, Schrift Fredoka (SIL OFL).
  - Widgets «Liste» und «Häufig gebraucht» (`widget/`, Glance, Abgleich alle 15 Minuten per WorkManager).
  - **Geprüft:** Unit-Tests; im verkleinerten Release-Build im Emulator Liste, Artikelwahl, Gruppen, Einstellungen,
    Leerzustand, Dunkelmodus, Schrift, beide Widgets (platzieren, abhaken, zurücksetzen, Plus-Knopf, hinzufügen; Stand
    auf dem lokalen Server nachgesehen). Danach noch der Widget-Hintergrund im Dunkelmodus korrigiert (nur im
    Debug-Build angesehen).
  - Fertiger Release-Build: Start und erste Onboarding-Seite mit neuem Kopf angesehen.
  - **Nicht geprüft:** Listenauswahl beim Widget mit mehreren Listen, Offline-Nachsenden aus dem Widget, neuer Kopf bei
    der Anmeldung, Listenansicht (ohne Kacheln), echte Handys.

- **Android 0.1.3 (2026120504)**, veröffentlicht am 05.12.2026 als `app-0.1.3-2026120504` (APK + icon.png)
  - Titelschrift Varela Round statt Fredoka (von Rolf gewählt); Fortschrittsbalken dünner, Wägeli freigestellt
    (`wagen.png`, hell und dunkel, aus `scripts/app-icon.py`).
  - Detailblatt eines Artikels (`ui/ListScreen.kt`, `EditSheet`) kompakt und gleich ganz offen, «Entfernen» neben «Speichern».
  - **Geprüft:** Unit-Tests; Debug-Build im Emulator (Liste hell und dunkel, Detailblatt mit und ohne Tastatur).
    Verkleinerter Release-Build (zum Testen mit lokalem http gebaut): Beitritt, Artikel, Detailblatt, Menge speichern.
- **Neu am 05.12.2026: Web-App (PWA) fürs iPhone, Server 0.2.0, gepusht** (`server/web/`, `server/src/static.ts`)
  - Gleiche Ansichten wie Android, Offline-Warteschlange, Echtzeit, Anmeldung durch Einfügen oder QR-Scan (jsQR),
    neue Einladungsseite je Gerät.
  - **Geprüft:** 31 Server-Tests und Typecheck; im Browser Anmeldung, Liste, Abhaken, Detailblatt, Artikelwahl,
    Gruppen, Einladungs-QR, Einstellungen, Echtzeit, Dunkelmodus, Abhaken ohne Server mit Nachsenden.
    Im iPhone-17-Simulator Einladung kopieren, «Zum Home-Bildschirm», Einfügen, Beitritt, Artikel, Detailblatt,
    Start ohne Server (letzter Stand sichtbar).
  - **Nicht geprüft:** echtes iPhone, QR-Scan mit Kamera, Teilen-Knopf, Anmeldung über https, Docker-Image-Bau
    (kein Docker auf dem Mac), Web-App am Android-Handy.
  - Beobachtet: Beim allerersten Start nach der Installation sass die Seite im Simulator einmal um die Höhe der
    Statusleiste zu tief; die Höhenregel in `app.css` wurde danach angepasst, der Erststart **nicht** erneut geprüft.

- **Neu am 05.12.2026:** Benachrichtigungen und neue Gestaltung (Server 0.3.0, Android 0.2.0 (2026120505)),
  gepusht (Commit 673b0ce, Image gebaut) und als `app-0.2.0-2026120505` veröffentlicht (APK + icon.png, gleiche Signatur wie 0.1.3)
  - Benachrichtigungen (Firebase und Web Push), einstellbar in den Einstellungen; `mockups/07-meldungen.png`.
  - Gestaltung «Hell und Petrol» ohne Markise und Orange, App-Symbol und Widgetfarben angepasst.
  - Service Worker lädt beim Update am HTTP-Zwischenspeicher vorbei; Web-Push-Anmeldung bricht nach 20 s mit Meldung ab.
  - **Geprüft:** 40 Server-Tests, Typecheck, Android-Unit-Tests; im Emulator Aussehen der Meldung, «Artikel ergänzen»,
    Antippen, Einstellungen, neue Gestaltung hell und dunkel, verkleinerter Release-Build (Beitritt, Erlaubnisfrage,
    Einstellungen; vor dem Release erneut: Beitritt, Artikel, Einstellungen ohne Firebase, kein Absturz). Im iPhone-17-Simulator Liste, Einstellungen, Statusleiste (hell), Erlaubnisfrage; im Browser dunkel.
  - **Live am 05.12.2026:** Server auf Proxmox aktualisiert, Firebase eingerichtet (Projekt `multiple-c08d8`, auch für
    Circle und Wetter; Dateien nur im Volume `/data`). Rolf bestätigt: Android-Meldungen kommen an, Schalter sichtbar.
  - **Nicht geprüft:** welche Meldungsarten und Geräte, Antippen und «Artikel ergänzen» auf echtem Handy, Web Push (im Simulator
    antwortet Apples Dienst nicht), Widgets in den neuen Farben.
  - Die Illustrationen (`art_*.jpg`) enthalten noch Orange; neu zeichnen kostet Higgsfield-Credits (vorher fragen).
  - iPhone: Das Symbol auf dem Home-Bildschirm bleibt alt, bis man die Web-App neu hinzufügt (danach neue Einladung nötig).

- **05.12.2026: Server 0.4.0, Android 0.3.0 (2026120506)**, veröffentlicht als `app-0.3.0-2026120506`
    (APK + icon.png, Commit 376b795, Server-Image gebaut)
  - «Nicht gefunden» (Detailblatt, Meldung an die anderen), «Ich gehe um …» (Knopf neben den Namen), Verlauf (Uhr-Symbol oben).
  - Offene Artikel als Einkaufszettel (`ui/Note.kt`, `.zettel` im Web); Kacheln nur noch per Einstellung `kacheln`.
  - Artikelwahl bleibt offen: Antippen und Eingabetaste schreiben sofort; «Dazuschreiben …» auf dem Zettel.
  - Neun Getränke im Katalog (573 Artikel).
  - **Geprüft:** 44 Server-Tests, Typecheck, Android-Unit-Tests; im Emulator Zettel hell und dunkel, mehrere Artikel
    nacheinander, «Nicht gefunden», Ankündigen, Verlauf, verkleinerter Release-Build (Beitritt, Zettel, Verlauf,
    Einstellungen); im Browser Zettel, Erfassen, Verlauf, «Nicht gefunden», Ankündigen.
  - **Nicht geprüft:** die neuen Meldungen auf echten Geräten (Server-Tests nur mit Ersatz-Push), echtes iPhone
    (Tastatur bei «Dazuschreiben …»), Widgets nach dem Update.
  - **Live:** Rolf hat den Server auf Proxmox aktualisiert; von aussen geprüft (neue Web-Dateien und Bilder werden ausgeliefert).
  - Rückfrage zum Artikel: nur erklärt, nicht gebaut.

## Offene Punkte
- iPhone-Grenzen der Web-App: keine Widgets, keine Vibration, kein Mikrofonknopf (Diktat der Tastatur).
- Signierschlüssel `android/poschte-release.jks` und `android/keystore.properties` liegen nur lokal. **Rolf muss beide sichern.**
- Auf echten Handys ungeprüft: QR-Scan, Spracheingabe, Vibration, Update-Installation (0.1.0 → 0.1.1 ist der erste Test),
  Anmeldung per https. Ebenfalls ungeprüft: Umbenennen/Löschen/Entfernen.
- Rückfrage offen: Gilt Circles Regel «jeder Push bekommt ein Release» auch hier?
- Mac hatte am 05.12.2026 nur 11 GB frei: kein eigener Emulator, `travelbuddy_phone -read-only` benutzt.

## Nächste Schritte
1. Restliche Meldungsarten, Web-App an echten Geräten testen (Ultra, Flip, iPhone), Update-Mechanismus dabei prüfen.
2. Danach: Widget für den Flip-Aussenbildschirm (zuerst auf dem Gerät klären, ob Samsung das zulässt),
   eigene Artikelbilder, Vorlagen, Kundenkarten, Wear OS.

## 12.12.2026: Material-You-Umbau (Variante A), Android 0.4.0 (2026121201), veröffentlicht als `app-0.4.0-2026121201`
- Alle 573 Artikelbilder freigestellt (`scripts/artikel-freistellen.py`, Originale nur in der Git-Historie). Stichprobe und Ausreisser angesehen; im Dunkelmodus scheint bei weissen Produkten (Zuckersack) etwas Hintergrund durch.
- Android: dynamische Farben, Kacheln auf Tonfarben ohne weisse Platte, Kopf, Ring-Karte, schwebende Leiste, Detailblatt in Gangfarbe. Standard sind jetzt die Kacheln. Entwürfe: `mockups/09` bis `11`.
- Server unverändert (keine API-Änderung); der Push baut nur das Image mit den transparenten Bildern neu.
- Hinweis: Der Emulator wird von mehreren Sessions gleichzeitig benutzt; vor jedem Tippen prüfen, dass Poschte im Vordergrund ist.
- **Geprüft:** Unit-Tests, Debug-Build im Emulator (Android 16, dynamische Farben): Beitritt, Liste hell/dunkel, Artikelwahl, Abhaken mit Ring, «Im Wägeli», Detailblatt.
- **Nicht geprüft:** Android 11 (Petrol-Ausweichpalette), Widgets mit den neuen Bildern, verkleinerter Release-Build, Listenansicht (Zettel), Verlauf und Gruppen im neuen Stil, echtes Handy. Web-App unverändert (Bilder sind aber auch dort jetzt transparent).

## 12.12.2026: Web-App und Widgets im Material-You-Stil, Android 0.5.0 (2026121202), Server 0.5.0
- Web-App: Tonfarben je Gang (drei Töne reihum, hell/dunkel), Kacheln ohne weisse Platte (jede fünfte gross), grosse Karte mit Ring (conic-gradient), schwebende Leiste (Offen / Im Wägeli / Verlauf / Plus), Detailblatt in Gangfarbe, Kacheln als Standard. Service-Worker-Cache `poschte-5`.
- Widgets: Gangfarben aus dem Theme (`aisle`/`aisleOn`), ab Android 12 dynamische Farben, Bilder ohne weisse Platte.
- **Geprüft:** Server-Tests, Typecheck, Web im Browser (390 px, hell und dunkel, Liste, Im Wägeli, Detailblatt), Widgets kompilieren.
- **Nicht geprüft:** Widgets auf dem Emulator/Handy, iPhone-Safari (`mask`/`color-mix`), Verlauf/Artikelwahl/Gruppen im Web im neuen Stil. Der Proxmox-Server muss das neue Image ziehen.

## 12.12.2026: Preis, Wiederholen, Aktion (veröffentlicht als 0.7.0)
- Server: neue Artikelfelder `price` (Rappen), `repeatDays`, `offerShop`, `offerUntil` (Migration, API.md); `reopenDue` setzt gekaufte Artikel mit Wiederholung nach der Frist als neuen Artikel zurück auf die Liste (alle 10 Minuten, kein Doppel, Verlauf bleibt).
- Android und Web: Preis, «Wiederholen» (Nie / 7 / 14 / 28 Tage), Aktion mit Laden und «Gültig bis»; Summe «ca. CHF …» in der grossen Karte; Hinweiskarte, wenn eine Aktion heute oder morgen endet. Kachel-Mindesthöhe 148, Info zweizeilig, Laden nur im Blatt und im Hinweis.
- Keine Push-Erinnerung vor Ablauf (bräuchte neue Meldungsart in allen Clients).
- **Geprüft:** Server-Tests (Migration, Felder, Wiederholung), Android-Unit-Tests, Android auf dem Emulator (Karte, Kacheln, Hinweis, Detailblatt), Web im Browser. **Nicht geprüft:** Wiederholung im echten Betrieb über Tage, Widgets mit den neuen Feldern, iPhone-Safari (Datumsfeld), Offline-Warteschlange mit den neuen Feldern.

## 13.12.2026: 0.7.1 (2026121301)
- Bilder auf den Karten der Liste rund 50% grösser (87 statt 58). Auswahl zum Hinzufügen und «Oft gebraucht» unverändert.

## 13.12.2026: 0.7.2 (2026121302)
- Listenkarten 162 hoch (Web 168). Unter dem Bild höchstens drei Zeilen: einzeiliger Name mit zwei Infozeilen, zweizeiliger Name mit einer.
- Geprüft: Emulator (Android) und Browser (Web); nicht auf echten Geräten.

## 24.12.2026: 0.7.3 (2026122401)
- 28 neue Artikel mit Bild: Teigwaren (Nudeln, Fusilli, Farfalle, Rigatoni, Makkaroni, Tortellini, Cannelloni), Brot (Dinkel-, Roggen-, Körnerbrot, Ciabatta, Focaccia), Fleisch (Kotelett, Schnitzel, Entrecôte, Rindsfilet, Schweinsfilet, Siedfleisch, Ragout, Rippli), Cornflakes-Sorten, Pomelo, Raffaello, Kondensmilch, Hafermilch.
- Bilder per `scripts/artikel-bilder.py` (Bögen 39 und 40, Higgsfield) und `scripts/artikel-freistellen.py`; Web-Katalog neu erzeugt.
- Geprüft: Server- und Android-Unit-Tests, Prüfblatt der Bilder; nicht auf einem Gerät angesehen.

## 24.12.2026: 0.7.4 (2026122402)
- Karten der Einkaufsliste (Android und Web, auch Zettel-Ansicht): «Gekauft» jetzt per Doppeltippen statt Einfachtippen, damit ein versehentlicher Druck beim Wischen nichts ins Wägeli legt. Langer Druck öffnet weiter die Bearbeitung. TalkBack/Enter lösen direkt aus (`Tiles.kt` `onDouble`, Web `press(..., onDouble)`).
- Geprüft: Server- und Android-Unit-Tests, Debug-Build; Doppeltippen selbst nicht auf Gerät/Browser ausprobiert. Kein Hinweis in der App für das neue Verhalten.

## 24.12.2026: 0.8.0 (2026122403)
- Hauptseite verdichtet (Android und Web): schmale Titelzeile mit Avatar-Stapel statt Namen, «Ich bin im Laden»/«Ich gehe um …» als Laden-Menü in der schwebenden Leiste, Listen-Chips nur bei mehreren Listen, flache Fortschrittszeile, Kopf scrollt weg (oben bleibt nur die Titelzeile mit «n offen»). Artikel beginnen bei rund 20 % statt 45 % der Höhe.
- Neue Einstellung «Kompakte Ansicht» (vier Spalten, `kompakt`, Standard aus).
- Listenkarten 142 dp (Web 146 px) mit fest reserviertem Platz für Name und Infozeilen.
- Geprüft: Tests, Emulator (Kopf, Scrollen, Menü, Einstellung, kompakt, Kartenhöhe mit einem Namen); Web im Desktop-Browser bei 390 px (durch Hilfs-Agent). Nicht geprüft: Karten mit Infozeilen/zwei Namenszeilen/«nicht gefunden» nach der Höhenänderung, Zettel-Ansicht, Dunkelmodus, iPhone, zweite Person im Laden.

## 24.12.2026: 0.8.1 (2026122404)
- Android: Der Listenname in der Titelleiste wurde abgeschnitten («Zuhau…»), obwohl rechts Platz war (Titel und Leerraum teilten sich den Platz je zur Hälfte). Der Titel nimmt jetzt den ganzen freien Platz. Web unverändert (dort war es nie betroffen).
- Nicht im Emulator angeschaut, nur gebaut und getestet.

## 24.12.2026: 0.9.0 (2026122405)
- Neues Feld `shop` am Artikel (Migration, API.md): wo der Artikel gekauft werden soll, leer = egal. Getrennt von `offerShop` (Laden einer Aktion).
- Karte: Ladenzeichen oben rechts (eigene Zeichen in Markenfarbe, keine Originallogos: `ui/Shops.kt`, Web `SHOPS`/`shopMark` in `js/ui.js`), «!» für dringend wandert nach oben links. Alles liegt frei über der Karte, Höhe und Raster bleiben.
- Bearbeiten-Fenster: Zeile «Kaufen bei» (Egal, Migros, Coop, Aldi, Lidl, Denner, Volg, Landi). Liste: Filter-Chips «Alle · Laden …» nur wenn Artikel mit Laden offen sind; Artikel ohne Laden bleiben immer sichtbar.
- Geprüft: Server-Tests 50/50, Android im Emulator (Zuweisen, Zeichen, Filter). Web nur gebaut/getestet, nicht im Browser angeschaut.

## 24.12.2026: 0.9.1 (2026122406)
- 384 neue Katalogartikel (Katalog jetzt 985) nach dem Schweizer Migros/Coop-Sortiment, alle mit Bild: Gemüse und Früchte, Brot, Milch und Käse, Fleisch und Fisch, TK, Vorrat, Gewürze, Getränke, Süsses, Haushalt, Hygiene, Baby und Tier, Küche, Technik, Werkzeug, Büro. Sortiment aus eigenem Wissen zusammengestellt, nicht gegen Ladenlisten geprüft. Bilder per `scripts/artikel-bilder.py` (Runde `SIXTH`, Bögen 41–64) und `artikel-freistellen.py`; Web-Katalog neu erzeugt.
- Platzhalter für Artikel ohne Bild: Einkaufskorb mit Fragezeichen (`assets/artikel/unbekannt.webp`, kein Katalogartikel) statt Material-Icon; Android, Widget und Web.
- Geprüft: Server-Tests 50/50, Android-Unit-Tests und Debug-Build, Prüfblätter der Bilder. Nicht im Emulator/Browser angeschaut.

## 27.12.2026: 0.10.0 (2026122701)
- Oberfläche nach `mockups/12-ui-vorschlaege.png` (Android und Web): feste Kategorie-Farben in sechs Familien (Android `core/Families.kt`, Web `FAMILIES`/`familyOf` in `js/ui.js`; Zuordnung der 16 Kategorien auf beiden Seiten gleich), neuer Kopf («n von m erledigt», geschätzter Preis nur wenn Preise da sind, Balken nach Kategorie), dritte Ansicht «Liste» (Zeilen nach Kategorie, `ui/ListView.kt`), Wahl Kacheln/Liste/Zettel in den Einstellungen (neuer Schlüssel `ansicht`, der alte `kacheln` bleibt als Rückfall), Wischen auf Kachel und Zeile (rechts gekauft, links löschen, Rückgängig; `ui/Swipe.kt`, Web `swipeable()`), Erledigt-Animation (600 ms), Haptik über den zentralen Schalter «Vibration».
- Die Kategorie-Farben sind fest und folgen nicht mehr dem Hintergrundbild (vorher Material-You-Töne); Widgets nutzen dieselben Familien.
- Web: `store.js` `send()` hat das Feld `shop` nie gesendet (Fehler seit 0.9.0), jetzt behoben. Zettel-Ansicht ohne Wischen.
- Bilder: `without_grid` in `scripts/artikel-bilder.py` hat weisse Streifen über helle Motive gemalt (Brie, Quark, Reis, Nudeln, Käse); die 11 Bilder neu gezeichnet (Bogen 65, `REDONE_SEAM`, `NO_GRID`), Funktion malt nur noch dünne Linien. In 64 Bildern eingeschlossene weisse Hintergrundreste entfernt (reines Weiss, nur Flächen ab 60 px; Produktweiss wie Gesichtsmaske, Puderzucker, Windeln, Zimtsterne, Backpulver, Kräutersalz bewusst ausgenommen).
- Geprüft: Server-Tests 50/50, Android-Unit-Tests und Debug-Build, Emulator (Kacheln, Liste, Wischen, Rückgängig, Kopf; hell und dunkel), Web im Browser mit synthetischen Zeigerereignissen. Nicht geprüft: echtes Wischen im Web, Vibration, Mitte der Animation, Widgets, Zettel, Release-Build (R8) auf Gerät, weitere Bilder mit weissen Resten.

## 27.12.2026: 0.11.0 (2026122702)
- Profilbilder aus der Galerie und eine kleine Personenverwaltung: jede Person einer Gruppe darf Name, Avatar und Foto jeder anderen Person derselben Gruppe ändern (Absicht, «jeder für jeden»). Android `ui/PersonSheet.kt` (System-Photo-Picker, ohne Berechtigung), `core/Photos.kt` (Zuschnitt 256 px, JPEG 85, Cache), Web `personDialog` in `js/gruppen.js`, `js/foto.js`.
- Server: Tabelle `photos` (Migration), `PATCH /api/users/:id`, `PUT`/`DELETE /api/users/:id/photo`, `GET /foto/:token` (öffentlich; das zufällige Token, neu bei jedem Foto, ist das einzige Zugriffsrecht und steht nur im `avatar` der Gruppenmitglieder, Format `p` + 22 Zeichen). Foto höchstens 120 KB, Typ nach den ersten Bytes geprüft. Ein Avatar aus dem Set oder leer löscht das Foto; ein Umbenennen lässt es stehen (Fehler beim ersten Entwurf, behoben und getestet). Server fängt abgebrochene Verbindungen ab (vorher konnte ein ECONNRESET den Prozess beenden).
- Benachrichtigungen (Android) zeigen das Foto, wenn es erreichbar ist (3 s Zeitlimit), sonst den Anfangsbuchstaben; Web-Push-Symbol unverändert.
- Geprüft: Server-Tests 52/52, Android-Unit-Tests und Debug-Build, Emulator mit lokalem Server (echter Picker, Upload, Anzeige, Neustart aus dem Cache, Umbenennen, Entfernen), Web im Browser (Upload mit gesetzten Dateien per Skript, Umbenennen, Entfernen). Nicht geprüft: fremde Person im Emulator bearbeiten, Push mit Foto, EXIF-Drehung echter Kamerafotos, PNG/WebP-Quellen, nativer Dateidialog und iPhone-Fotoarchiv im Web, Release-Build (R8) auf Gerät.
