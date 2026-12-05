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
