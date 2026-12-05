# Poschte! Übergabe

Stand: 05.12.2026 17:32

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

## Offene Punkte
- **Proxmox aktualisieren** (`docker compose pull && docker compose up -d`), sonst lehnt der alte Server die Avatarwahl ab.
  Keine neuen Einträge in docker-compose.yml oder .env.
- Signierschlüssel `android/poschte-release.jks` und `android/keystore.properties` liegen nur lokal. **Rolf muss beide sichern.**
- Auf echten Handys ungeprüft: QR-Scan, Spracheingabe, Vibration, Update-Installation (0.1.0 → 0.1.1 ist der erste Test),
  Anmeldung per https. Ebenfalls ungeprüft: Listenansicht, Umbenennen/Löschen/Entfernen.
- Rückfrage offen: **PWA statt nativer iOS-App** (Empfehlung: ja, nach Android). ENTSCHEIDE.md erst nach Zusage ändern.
- Rückfrage offen: Dürfen Eingeladene selbst Gruppen anlegen und einladen (heute: ja)?
- Rückfrage offen: Gilt Circles Regel «jeder Push bekommt ein Release» auch hier?
- Ohne Bild bzw. nicht im Katalog: Rosé, Champagner, Aperitif/Spritz, Grappa, Kirsch, Tequila, Cognac, Tonic, Panaché.
- Mac hatte am 05.12.2026 nur 11 GB frei: kein eigener Emulator, `travelbuddy_phone -read-only` benutzt.

## Nächste Schritte
1. Proxmox (Stand 0.1.1) und die Handys (0.1.2) aktualisieren, Update-Mechanismus dabei prüfen.
2. PWA (je nach Entscheid), danach: Widget für den Flip-Aussenbildschirm (zuerst auf dem Gerät klären, ob Samsung das
   zulässt), eigene Artikelbilder, Vorlagen, Gang-Reihenfolge je Laden, Kundenkarten, Push, Wear OS.
