# Eigene Einkaufs-App: Analyse und Fragen

Stand: 05.12.2026

## 1. Was Bring! heute macht

Quelle: [Play-Store-Eintrag](https://play.google.com/store/apps/details?id=ch.publisheria.bring&hl=de&gl=CH) (Version 4.96.1, aktualisiert am 18.11.2026, 4,3 Sterne, 10 Mio.+ Downloads, «Enthält Werbung», In-App-Käufe). Die App selbst habe ich nicht auf einem Gerät getestet.

| Bereich | Bring! | Mein Vorschlag |
|---|---|---|
| Mehrere Listen, Teilen in Echtzeit | ja | Kern, Version 1 |
| Kacheln mit Artikelbildern, Listenansicht | ja | Kern, Version 1 |
| Suche mit Vorschlägen, «zuletzt verwendet» | ja | Kern, Version 1 |
| Menge, Beschreibung, Foto, Dringlichkeit | ja | Kern, Version 1 |
| Sortierung nach Kategorien / Ladengängen | ja | Kern, Version 1 |
| Eigene Artikel | ja | Version 1, nie automatisch löschen |
| Mitteilungen bei Änderungen | ja | Version 2 |
| Spracheingabe | ja | Version 2 |
| Rezepte, Rezept-Import von Websites | ja | nach Bedarf |
| Kundenkarten | ja | nach Bedarf |
| Hell/Dunkel | ja | Version 1 |
| Prospekte, Angebote, Werbung | ja | weglassen |

Hinweis: Einzelne (ältere) Play-Store-Rezensionen bemängeln den wachsenden Ballast und verschwundene eigene Artikel.

## 2. Fragen

Antworten reichen kurz, z. B. «1b, 2a». Ohne Antwort gilt der Vorschlag mit ★.

### Bereits entschieden
- Man kann **Gruppen** anlegen, mehrere Personen teilen sich eine Gruppe.
- Alle sehen **in Echtzeit**, was eingekauft werden muss und was gerade eingekauft wurde.
- Damit braucht es den Server: Frage 5 ist mit a) beantwortet (sofern du nicht Firebase vorziehst), Frage 9 mit a).

### Gruppen
- G1. Kann eine Person in mehreren Gruppen sein (Familie, Verein, Ferien)? a) ja ★ b) nein
- G2. Listen pro Gruppe? a) mehrere (z. B. Migros, Baumarkt) ★ b) genau eine
- G3. Rechte? a) alle dürfen alles, nur der Ersteller löscht die Gruppe oder entfernt Mitglieder ★ b) Rollen (Admin, Mitglied, nur lesen)
- G4. Wer darf einladen? a) jedes Mitglied ★ b) nur der Ersteller
- G5. Anzeige «gerade eingekauft»: a) mit Name und Uhrzeit («Anna, 18:30») ★ b) ohne Namen
- G6. Wie lange bleibt Gekauftes sichtbar? a) bis zum Ende des Einkaufs, danach unter «zuletzt verwendet» ★ b) 24 Stunden c) bis man es wegräumt
- G7. «Ich bin jetzt im Laden» für die Gruppe anzeigen? a) ja ★ b) nein
- G8. Private Listen, die niemand sonst sieht? a) ja ★ b) nein

### A. Nutzer und Geräte
1. Wer nutzt die App? a) nur ich b) Haushalt mit 2–5 Personen ★ c) auch Freunde/andere Haushalte
2. Welche Geräte? a) nur Android ★ b) auch iPhone c) zusätzlich Web-Ansicht
3. Wear OS (Liste an der Uhr)? a) nein b) später ★ c) von Anfang an
4. Homescreen-Widget? a) ja ★ b) nein

### B. Server
5. Wie synchronisieren? a) eigener kleiner Docker-Server ★ b) Firebase c) gar nicht, nur lokal
6. Wo läuft Docker? a) Synology mit Portainer und Nginx Proxy Manager ★ b) Proxmox c) anderes
7. Erreichbar von unterwegs? a) öffentliche Subdomain mit HTTPS ★ (welche?) b) nur VPN
8. Anmeldung? a) Einladungscode / QR, ohne Passwort ★ b) Benutzername und Passwort
9. Müssen Änderungen sofort erscheinen? a) ja, live ★ b) Abgleich beim Öffnen genügt
10. Mitteilungen aufs Handy («Anna hat Milch ergänzt», «Ich gehe einkaufen»)? a) ja, über Firebase Cloud Messaging ★ b) nein

### C. Artikel und Bilder
11. Darstellung? a) Kacheln ★ b) Liste c) beides umschaltbar
12. Bildstil? a) fertiger freier Icon-Satz b) eigener, einheitlich generierter Satz ★ c) Emojis d) eigene Fotos
13. Wie viele Standardartikel? a) ca. 150 b) ca. 300 ★ c) 500+
14. Sprache der Artikel? a) nur Deutsch (Schweizer Begriffe: Rüebli oder Karotten?) b) Deutsch und Englisch c) weitere
15. Eigene Artikel mit eigenem Bild (Foto oder Icon wählen)? a) ja ★ b) nein
16. Vorlagen, d. h. ganze Artikelsets auf einmal hinzufügen («Grillabend», «Wocheneinkauf», «Raclette»)? a) ja, selbst erstellbar ★ b) nein

### D. Einkaufen
17. In welchen Läden kaufst du ein (Migros, Coop, Aldi, Lidl …)?
18. Kategorien-Reihenfolge pro Laden einstellbar? a) ja ★ b) eine Reihenfolge für alles
19. Preise erfassen und Einkaufssumme schätzen? a) nein ★ b) ja
20. Verlauf und Statistik (wer, was, wann)? a) nur «zuletzt verwendet» ★ b) mit Statistik
21. Wiederkehrende Artikel automatisch vorschlagen («Milch jede Woche»)? a) ja b) später ★ c) nein

### E. Extras
22. Rezepte? a) nein b) eigene Rezepte c) zusätzlich Import per Link ★
23. Kundenkarten (Cumulus, Supercard) als Barcode? a) ja ★ b) nein, Google Wallet genügt
24. Spracheingabe? a) Mikrofon in der App ★ b) auch Google Assistant / Alexa c) nein
25. Anbindung an Home Assistant oder ähnliches? a) nein ★ b) ja
26. Bestehende Bring!-Listen übernehmen? a) ja (läuft nur über eine inoffizielle Schnittstelle) b) nein, neu anfangen ★
27. Töne oder Vibration beim Abhaken? (in den Einstellungen abschaltbar) a) Vibration ★ b) Ton und Vibration c) nichts

### F. Wunschliste
28. Was nervt dich an Bring! ausser der Werbung?
29. Was fehlt dir, das du dir schon lange wünschst?
30. Name und Farbwelt der App?

## 3. Vorgeschlagene Technik

- **App:** Kotlin und Jetpack Compose, lokale Datenbank (Room). Funktioniert ohne Netz im Laden und gleicht später ab.
- **Server:** ein Docker-Container mit SQLite, REST-Schnittstelle und WebSocket für Live-Änderungen. Image über GitHub Actions nach GHCR, Betrieb mit docker compose, Backup ist eine Datei.
- **Updates:** über GitHub-Releases wie bei Travelbuddy. Dafür müssen die Releases öffentlich lesbar sein.

## 4. Artikelbilder

Die Bilder von Bring! dürfen wir nicht übernehmen, sie sind deren Eigentum.

| Variante | Vorteil | Nachteil |
|---|---|---|
| Freie Emoji-Sätze (OpenMoji, Noto, Fluent) | sofort da, kostenlos | viele Lebensmittel fehlen, Lizenzbedingungen je Satz beachten |
| Eigener generierter Satz | einheitlicher Stil, vollständig | Aufwand, eventuell Kosten für die Generierung, Nacharbeit |
| Buchstaben-Kachel als Rückfall | funktioniert immer | schlicht |

Vorschlag: eigener Satz, zuerst 10 Muster in zwei bis drei Stilen zur Auswahl, Buchstaben-Kachel als Rückfall.

## 5. Was ich sonst noch brauche

- Ein paar Screenshots aus deinem Bring!: Hauptliste, Artikel hinzufügen, Artikeldetails. Dazu, was dir daran gefällt.
- Android-Version deines Handys und der anderen Geräte.
- GitHub-Repo: Name, öffentlich oder privat mit öffentlichem Release-Repo.
- Für den Server: Subdomain und ob der Docker-Host schon bereit ist.
- Für Mitteilungen: ein Firebase-Projekt (neu oder bestehend).

## Alternative ohne Eigenbau

[KitchenOwl](https://github.com/TomBursch/kitchenowl) ist eine freie, selbst gehostete Einkaufs- und Rezept-App (AGPL-3.0). Lohnt sich zum Vergleichen, wenn dir eigene Features weniger wichtig sind.
