# Poschte! Übergabe

Stand: 05.12.2026 16:19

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

## Offene Punkte
- Signierschlüssel `android/poschte-release.jks` und `android/keystore.properties` liegen nur lokal. **Rolf muss beide sichern.**
- Rückfrage offen: **PWA statt nativer iOS-App** (Empfehlung: ja, nach Android). ENTSCHEIDE.md erst nach Zusage ändern.
- Rückfrage offen: Dürfen Eingeladene selbst Gruppen anlegen und einladen (heute: ja)?
- Rückfrage offen: Gilt Circles Regel «jeder Push bekommt ein Release» auch hier?
- Bilder gibt es für 17 von rund 300 Artikeln, sonst Buchstabenkachel. Vor dem Generieren Kosten nennen (ca. 40 bis 60 Higgsfield-Credits).
- Server/App fehlen: eigene Artikel mit Bild, KI-Bilder (OpenAI), Vorlagen, Gang-Reihenfolge je Laden, Kundenkarten, Widget, Push.
- Mac hatte am 05.12.2026 nur 11 GB frei: kein eigener Emulator, `travelbuddy_phone -read-only` benutzt.

## Nächste Schritte
1. Auf Proxmox `docker compose pull && docker compose up -d`.
2. APK auf den Galaxy installieren und echten Haushalt anmelden: `docker compose exec poschte poschte einladung`.
3. PWA (je nach Entscheid), danach Extras.
