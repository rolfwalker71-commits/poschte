# Poschte! Entscheide

Stand: 05.12.2026. Grundlage: [FRAGEBOGEN.md](FRAGEBOGEN.md). Wo keine Antwort kam, gilt der Vorschlag mit ★.

## Rahmen
- Name: **Poschte!**
- Repo: https://github.com/rolfwalker71-commits/poschte (öffentlich, Stand heute leer)
- Server: https://poschte.rolfwalker.ch, Docker auf Proxmox, **Port 5211**, Image wird über GitHub Actions gebaut
- Plattformen: **Android und iOS**
- Testgeräte: Samsung Galaxy Ultra und Flip, Android 17
- Nutzer: mehrere Haushalte, **strikt voneinander getrennt**

## Funktionen
- Gruppen, mehrere pro Person, mehrere Listen pro Gruppe, private Listen
- Echtzeit: was fehlt, was gerade gekauft wurde (mit Name und Uhrzeit), «bin im Laden»
- Alle Mitglieder dürfen fast alles und dürfen einladen
- Widget, Vorlagen, eigene Artikel mit eigenem Bild, Kacheln und Liste umschaltbar
- Ca. 300 Artikel, Deutsch mit Schweizer Begriffen (Rüebli)
- Gang-Reihenfolge pro Laden, Kundenkarten, Mikrofon in der App, Vibration (abschaltbar)
- Onboarding und Infokarten mit Higgsfield-Bildern
- Läden: Migros, Coop, Aldi, Lidl, Manor und weitere (selbst erfassbar)
- Artikelwahl mit Suche und Kategorien, mehrere Artikel auf einmal
- Fehlende Artikel: Bild per KI im gleichen Stil
- Nicht dabei: Rezepte, Preise, Home Assistant, Bring!-Import, Werbung
- Später: Wear OS, wiederkehrende Artikel

## Anmeldung (Vorschlag)
Der Code ist öffentlich, der Zugang zum Server nicht.
1. Ohne Einladung kann niemand ein Konto anlegen.
2. Du erstellst als Server-Admin eine Einladung für einen **neuen Haushalt**.
3. Mitglieder erstellen Einladungen in **ihre Gruppe** (QR-Code oder Link).
4. Jeder Code gilt einmal und läuft nach 24 Stunden ab.
5. Beim Einlösen erhält das Gerät einen eigenen Schlüssel; kein Passwort. Geräte lassen sich einzeln sperren.
6. Handywechsel: «Weiteres Gerät» zeigt einen QR-Code auf dem alten Gerät. Ist es verloren, lädt ein Mitglied neu ein.

Ins Repo gehören keine Geheimnisse: Signierschlüssel und Firebase-Dienstkonto liegen in GitHub-Secrets bzw. auf dem Server.

## Push (Frage 10)
| Weg | Android | iOS | Bemerkung |
|---|---|---|---|
| **Firebase (FCM)** ★ | ja | ja (über Apple) | kostenlos, ein Weg für beide |
| ntfy / UnifiedPush selbst gehostet | ja, mit Zusatz-App | nur über Apple, mit Umwegen | ohne Google |
| Apple Push direkt + FCM | ja | ja | zwei Wege zu pflegen |
| Nur WebSocket | nur bei offener App | nur bei offener App | keine echten Mitteilungen |

## Technik (Vorschlag)
- Android: Kotlin und Jetpack Compose. iOS: SwiftUI. Zwei native Apps, ein Server und eine Schnittstelle.
- Server: ein Container, SQLite, REST und WebSocket; Datentrennung nach Haushalt/Gruppe auf dem Server erzwungen.
- Updates: Android über GitHub-Releases, iOS über TestFlight.

## KI-Artikelbilder (Vorschlag)
- Nur der Server ruft den Bilddienst auf; der Schlüssel liegt nie in App oder Repo.
- Stilvorlage ist ein **einzelnes** Artikelbild (mit dem ganzen Bogen wurden Fremdartikel mitkopiert).
- Vorschau mit «Übernehmen» oder «Neues Bild»; Rückfall: Foto oder Buchstaben-Kachel.
- Bild wird gespeichert und nur innerhalb des Haushalts geteilt.
- Tageslimit pro Haushalt (z. B. 10), abschaltbar. An den Dienst geht nur der Artikelname samt Kategorie.
- Anbieter: **OpenAI API** (Schlüssel vorhanden, als `OPENAI_API_KEY` in der `.env` auf Proxmox). Modell im Server einstellbar.
- Verworfen: Gemini API (ca. US$ 0.03 bis 0.13 pro Bild laut Drittquellen) oder Higgsfield API (Guthaben separat vom Abo, laut Drittquellen). Das CLI-Login gehört nicht auf den Server.

## Offen
- Zwei native Apps in Ordnung? iOS-Verteilung an andere Haushalte über TestFlight?
- Push mit Firebase bestätigen.
- Look and Feel ist abgenommen (05.12.2026).
- Repo bleibt vorerst **öffentlich** (05.12.2026); Releases direkt in `poschte`, keine Lizenzdatei, keine Geheimnisse im Repo.
