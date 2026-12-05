# Poschte! Übergabe

Stand: 05.12.2026 15:51

## Ziel
Eigene Einkaufslisten-App (Android, später iOS) statt Bring!, mit eigenem Server.
Repo https://github.com/rolfwalker71-commits/poschte (öffentlich). Entscheide: ENTSCHEIDE.md, Entwürfe: mockups/.

## Erledigter Stand (Server 0.1.0)
- **Server** (`server/`): Einladungen, Geräteschlüssel, Gruppen, private Listen, Artikel, Echtzeit, «im Laden».
  **Geprüft:** 16 Tests, Typecheck, lokaler Start nur mit Laufzeitabhängigkeiten, CLI Einladung und Sicherung.
- **Docker, Compose, Workflow:** geschrieben, **nicht geprüft** (kein Docker auf dem Mac, noch nie gepusht).
- Mockups abgenommen; vierte Tafel (Artikelwahl, KI-Bild) noch ohne Rückmeldung.

## Offene Punkte
- Noch kein git-Repo lokal, nichts gepusht.
- Server fehlt noch: eigene Artikel mit Bild, KI-Bilder (OpenAI), Vorlagen, Gang-Reihenfolge, Kundenkarten,
  Push (Firebase), `/.well-known/assetlinks.json`.
- Wer in einer Gruppe ist, kann eigene Gruppen anlegen und dorthin einladen. Rückfrage bei Rolf offen.
- Nur Rolf: DNS und Reverse-Proxy, `.env` auf Proxmox, Firebase-Projekt, OpenAI-Schlüssel, GHCR-Paket auf öffentlich.

## Nächste Schritte
1. Nach Rolfs Ja: `git init`, pushen, Actions-Lauf prüfen.
2. Auf Proxmox starten (README.md), `docker compose exec poschte poschte einladung`.
3. Android-App (Kotlin, Compose, Room): QR-Anmeldung, Liste mit Echtzeit, Artikelkatalog mit Suche und Kategorien.
   Updater nach Vorlage AndroidTravelbuddy.
4. Extras, danach iOS.
