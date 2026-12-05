# Poschte! Übergabe

Stand: 05.12.2026 16:55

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

## Ideen für Widgets (Android 0.1.2, Vorschlag, noch nicht bestätigt)
1. **Liste** (Grösse wählbar): offene Artikel einer gewählten Liste, Antippen = gekauft, Plus-Knopf zur Artikelwahl.
2. **Häufig gebraucht:** 4 bis 8 Kacheln mit Bild, ein Tipp setzt den Artikel auf die Liste («Milch ist leer»).
3. **Schnell erfassen** (klein): Suche oder Mikrofon direkt öffnen.
4. **Aussenbildschirm Flip:** kompakte Liste; ob das mit Samsungs Vorgaben geht, zuerst auf dem Gerät klären.
- Grenze ohne Push: Änderungen anderer erscheinen im Widget verzögert (Abgleich frühestens alle 15 Minuten oder beim
  Öffnen der App). Eigene Tipps wirken sofort und laufen offline über die vorhandene Warteschlange.
- Empfehlung für 0.1.2: 1 und 2.

## Nächste Schritte
0. Neues App-Icon: das heutige ist zu nah an Bring! (Vorschläge in Arbeit).
1. Proxmox und die Handys auf 0.1.1 bringen, Update-Mechanismus dabei prüfen.
2. Android 0.1.2: Widgets.
3. PWA (je nach Entscheid), danach Extras: eigene Artikelbilder, Vorlagen, Gang-Reihenfolge je Laden, Kundenkarten, Push.
