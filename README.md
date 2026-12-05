# Poschte!

Gemeinsame Einkaufsliste ohne Werbung: eigener Server, Android-App (GitHub-Releases) und Web-App fürs iPhone.

## Auf dem iPhone installieren

1. Einladungslink in Safari öffnen und «Einladung kopieren» antippen.
2. «Teilen» (je nach iPhone im Menü neben der Adresse) → «Mehr anzeigen» → «Zum Home-Bildschirm».
3. Poschte! über das neue Symbol öffnen → «Einladung einfügen».

## Server installieren (Proxmox, Docker)

```bash
curl -O https://raw.githubusercontent.com/rolfwalker71-commits/poschte/main/docker-compose.yml
echo "PUBLIC_URL=https://poschte.rolfwalker.ch" > .env
docker compose up -d
```

Im Reverse-Proxy `poschte.rolfwalker.ch` auf Port **5211** weiterleiten, mit HTTPS und
**aktivierter WebSocket-Unterstützung**. Der Port selbst gehört nicht ins Internet.

| Variable | Bedeutung |
|---|---|
| `PUBLIC_URL` | Öffentliche Adresse, steht in den Einladungslinks (Pflicht) |
| `TRUST_PROXY` | `1`, wenn ein Reverse-Proxy davor steht (in der Compose-Datei gesetzt) |
| `PORT`, `DB_PATH` | Voreingestellt auf `5211` und `/data/poschte.db` |
| `FIREBASE_DIR` | Ordner der beiden Firebase-Dateien; voreingestellt der Ordner der Datenbank |

## Benachrichtigungen

Die Web-App (iPhone) braucht nichts Zusätzliches: Der Server erzeugt seinen Web-Push-Schlüssel selbst.
Android läuft über Firebase Cloud Messaging und braucht einmalig ein eigenes, kostenloses Firebase-Projekt:

1. Auf https://console.firebase.google.com ein Projekt anlegen (Google Analytics ist nicht nötig).
2. Eine Android-App mit dem Paketnamen `ch.rolfwalker.poschte` hinzufügen und `google-services.json` herunterladen.
3. Projekteinstellungen → «Dienstkonten» → «Neuen privaten Schlüssel generieren»; die Datei in
   `firebase-service-account.json` umbenennen.
4. Beide Dateien auf den Server neben die `docker-compose.yml` kopieren und ins Datenverzeichnis legen:

```bash
chmod 644 google-services.json firebase-service-account.json
```

```bash
docker compose cp google-services.json poschte:/data/google-services.json
```

```bash
docker compose cp firebase-service-account.json poschte:/data/firebase-service-account.json
```

```bash
docker compose restart
```

```bash
docker compose logs --tail 5 poschte
```

Im Protokoll muss «Firebase eingerichtet» stehen. Danach die Kopien neben der Compose-Datei löschen.
Der private Schlüssel gehört weder ins Repo noch in einen Chat. `docker-compose.yml` und `.env` bleiben unverändert;
die App erhält die öffentlichen Firebase-Angaben vom Server.

## Verwaltung

```bash
docker compose exec poschte poschte einladung
```

| Befehl | Wirkung |
|---|---|
| `einladung` | QR-Code und Link für einen neuen Haushalt |
| `personen` | Personen, Gruppen und Geräte anzeigen |
| `geraet <personen-id>` | Neue Anmeldung bei verlorenem Handy |
| `sperren <geraete-id>` | Gerät sperren |
| `fehlende` | Selbst erfasste Artikel ohne Bild (aus Gruppenlisten), häufigste zuerst |
| `sicherung /data/sicherung.db` | Konsistente Kopie der Datenbank (Ziel darf noch nicht existieren) |

Aktualisieren: `docker compose pull && docker compose up -d`

## Entwickeln

```bash
cd server && npm install && npm run dev
```

```bash
cd server && npm test && npm run typecheck
```

Schnittstelle: [server/API.md](server/API.md)

Image lokal bauen: `docker compose -f docker-compose.build.yml up --build`

## Android-App

Quellcode in `android/` (Kotlin, Jetpack Compose). Installation und Updates laufen über die GitHub-Releases.

```bash
cd android && ./gradlew testDebugUnitTest assembleDebug
```

Release (braucht den Signierschlüssel in `android/keystore.properties`, nicht im Repo):

```bash
sh android/scripts/release.sh
```
