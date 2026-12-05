# Poschte! Entscheide

Stand: 05.12.2026. Grundlage: [FRAGEBOGEN.md](FRAGEBOGEN.md). Wo keine Antwort kam, gilt der Vorschlag mit ★.

## Rahmen
- Name: **Poschte!**
- Repo: https://github.com/rolfwalker71-commits/poschte (öffentlich, Stand heute leer)
- Server: https://poschte.rolfwalker.ch, Docker auf Proxmox, **Port 5211**, Image wird über GitHub Actions gebaut
- Plattformen: **Android (nativ) und iOS als PWA** (Web-App vom selben Server, entschieden am 05.12.2026)
- Testgeräte: Samsung Galaxy Ultra und Flip, Android 17
- Nutzer: mehrere Haushalte, **strikt voneinander getrennt**

## Funktionen
- Gruppen, mehrere pro Person, mehrere Listen pro Gruppe, private Listen
- Echtzeit: was fehlt, was gerade gekauft wurde (mit Name und Uhrzeit), «bin im Laden»
- Alle Mitglieder dürfen fast alles und dürfen einladen
- Eingeladene dürfen selbst Gruppen anlegen und weitere einladen (bestätigt am 05.12.2026)
- Widget, Vorlagen, eigene Artikel mit eigenem Bild, Kacheln und Liste umschaltbar
- Ca. 300 Artikel, Deutsch mit Schweizer Begriffen (Rüebli)
- Keine Gang-Reihenfolge je Laden (am 05.12.2026 von Rolf gestrichen)
- Offene Artikel erscheinen als **Einkaufszettel** (liniert, abgerissener Rand); Kacheln sind in den Einstellungen wählbar (05.12.2026)
- Artikel erfassen: jedes Antippen oder Eingabetaste schreibt sofort auf die Liste, die Ansicht bleibt offen (05.12.2026)
- «Nicht gefunden», «Ich gehe um …» und Verlauf gebaut; Rückfrage zum Artikel nur besprochen (05.12.2026)
- Kundenkarten, Mikrofon in der App, Vibration (abschaltbar)
- Onboarding und Infokarten mit Higgsfield-Bildern
- Läden: Migros, Coop, Aldi, Lidl, Manor und weitere (selbst erfassbar)
- Artikelwahl mit Suche und Kategorien, mehrere Artikel auf einmal
- Fehlende Artikel: Platzhalterbild, Bilder später gesammelt nachzeichnen (keine KI in der App)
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

Entschieden am 05.12.2026: **Firebase** für Android. Die Web-App nutzt Web Push direkt vom Server (VAPID),
ohne Firebase. Die Firebase-Dateien liegen nur auf dem Server; die App holt die öffentlichen Angaben zur Laufzeit,
im Repo und im APK steht nichts davon.

## Gestaltung (entschieden am 05.12.2026)
Konzept B «Hell und Petrol» (`mockups/08-konzepte.png`): kein Farbblock oben, **keine Markise** und **kein Orange**
(wirkte zu sehr nach Migros). Ruhiger Kopf mit kleinem Logo und grossem Titel, Petrol als Aktionsfarbe.
Die Gangfarben der Kacheln bleiben.

## Technik (Vorschlag)
- Android: Kotlin und Jetpack Compose. iPhone: PWA. Ein Server und eine Schnittstelle.
- Server: ein Container, SQLite, REST und WebSocket; Datentrennung nach Haushalt/Gruppe auf dem Server erzwungen.
- Updates: Android über GitHub-Releases, PWA mit jedem Server-Update.
- PWA-Anmeldung: Die Einladung wird erst in der App vom Home-Bildschirm eingelöst, nicht in Safari (getrennter Speicher).

## Artikelbilder (entschieden am 05.12.2026)
- **Keine KI in der App**, kein Schlüssel auf dem Server.
- Selbst erfasste Artikel zeigen ein neutrales Platzhalterbild.
- Über die Zeit sammeln: `docker compose exec poschte poschte fehlende`. Danach in einem Rutsch zeichnen
  (`scripts/artikel-bilder.py`, Higgsfield) und in den Katalog aufnehmen; bestehende Artikel gleichen Namens erhalten das Bild von selbst.

## Offen
- Look and Feel ist abgenommen (05.12.2026).
- Repo bleibt vorerst **öffentlich** (05.12.2026); Releases direkt in `poschte`, keine Lizenzdatei, keine Geheimnisse im Repo.
