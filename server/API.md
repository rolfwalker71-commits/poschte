# Schnittstelle

JSON über HTTPS. Anmeldung: `Authorization: Bearer <token>`.
Fehler: `{ "error": { "code", "message" } }`. Zeiten sind ISO 8601 (UTC); die Apps zeigen `dd.mm.yyyy hh:mm`.

| Methode und Pfad | Body | Zweck |
|---|---|---|
| `GET /api/health` | | Zustand (ohne Anmeldung) |
| `POST /api/invites/preview` | `code` | Art und Gruppe der Einladung (ohne Anmeldung) |
| `POST /api/invites/redeem` | `code`, `name`, `deviceName`, `groupName` | Einlösen; liefert `token`. Mit Anmeldung nur Gruppenbeitritt (`token: null`) |
| `GET /api/sync` | | Alles Sichtbare: `me`, `groups`, `lists`, `items`, `shopping`, `plans` |
| `PATCH /api/me` | `name`, `avatar` | Eigener Name und Avatar (`m1`–`m5`, `f1`–`f5`, `b1`–`b5`, `g1`–`g5` oder leer); beides einzeln möglich |
| `PATCH /api/users/:id` | `name`, `avatar` | Wie `/api/me`, aber für jede Person, mit der man eine Gruppe teilt (jeder für jeden); sonst 404. Ein Avatar aus dem Set oder leer löscht ein vorhandenes Foto |
| `PUT /api/users/:id/photo` | `data` (Base64 eines kleinen JPEG/PNG/WebP, höchstens 120 KB) | Foto setzen (gleiche Regel wie oben); `avatar` wird `p` + 22 Zeichen Token. Antwort `{id, name, avatar}`, Gruppe bekommt ein `group`-Ereignis |
| `DELETE /api/users/:id/photo` | – | Foto entfernen, Avatar leer |
| `GET /foto/:token` | – | Foto ohne Anmeldung; das zufällige Token (neu bei jedem Foto) ist das einzige Zugriffsrecht und steht nur im `avatar` der Gruppenmitglieder. Unveränderlich, `Cache-Control: immutable` |
| `GET /api/devices`, `DELETE /api/devices/:id` | | Eigene Geräte |
| `POST /api/devices/invite` | | Einladung für ein weiteres Gerät |
| `POST /api/groups` | `name` | Gruppe anlegen |
| `PATCH`, `DELETE /api/groups/:id` | `name` | Umbenennen; Löschen nur Ersteller |
| `DELETE /api/groups/:id/members/:userId` | | Austreten oder (Ersteller) entfernen |
| `POST /api/groups/:id/invites` | | Einladung in die Gruppe |
| `POST /api/lists` | `name`, `groupId` | Liste; ohne `groupId` privat |
| `PATCH`, `DELETE /api/lists/:id` | `name` | |
| `PUT /api/lists/:id/items/:itemId` | `name`, `category`, `catalogKey`, `quantity`, `note`, `urgent`, `offer`, `optional`, `price` (Rappen, 0 = unbekannt), `repeatDays` (0–365, 0 = nie), `offerShop`, `offerUntil` (`yyyy-mm-dd` oder leer), `shop` (Laden, in dem der Artikel gekauft werden soll, max. 40 Zeichen, leer = egal) | Anlegen oder ändern; `itemId` ist eine UUID vom Gerät; fehlende Felder bleiben, wie sie sind |
| (Server-Aufgabe) | | Gekaufte Artikel mit `repeatDays > 0` kommen nach dieser Frist als neuer Artikel zurück auf die Liste (Prüfung alle 10 Minuten); der Einkauf bleibt im Verlauf |
| `POST /api/items/:id/bought` | `bought` | Abhaken oder zurücksetzen |
| `POST /api/items/:id/missing` | `missing` | «Nicht gefunden»: bleibt offen mit `missingBy`/`missingAt`; Abhaken hebt es auf |
| `DELETE /api/items/:id` | | |
| `GET /api/lists/:id/history` | | Verlauf: Gekauftes dieser Liste, neustes zuerst, höchstens 1000 (`items`) |
| `PUT /api/plan`, `DELETE /api/plan` | `listId`, `at` | «Ich gehe um …»: eine je Person, nur Gruppenlisten, höchstens 36 Stunden voraus; gilt bis 1 Stunde danach und endet mit «Ich bin im Laden» |
| `PUT /api/shopping`, `DELETE /api/shopping` | `listId` | «Ich bin im Laden» |
| `GET /api/push` | | `vapidKey`, `firebase` (öffentliche Angaben oder `null`), `kinds` dieses Geräts |
| `PUT /api/push` | `kind: "fcm"`, `token` oder `kind: "web"`, `endpoint`, `p256dh`, `auth`; dazu `shopping`, `urgent`, `added`, `done`, `missing` | Gerät für Meldungen anmelden oder Auswahl ändern |
| `DELETE /api/push` | | Meldungen für dieses Gerät abstellen |

Beide Einladungs-Routen liefern neben `code`, `expiresAt` und `link` den QR-Code als `qr: { size, path }`
(SVG-Pfad in Modul-Koordinaten).

## Benachrichtigungen

Niemand wird über eigene Aktionen benachrichtigt, private Listen melden nie.

| Art | Wann | Voreinstellung |
|---|---|---|
| `shopping` | Jemand schaltet «Ich bin im Laden» ein; höchstens alle 30 Minuten je Person und Liste. Auch «Ich gehe um …» (jede neue Zeit) | ein |
| `urgent` | Ein Artikel wird neu dringend | ein |
| `added` | Neue Artikel, gesammelt: 2 Minuten Ruhe, spätestens nach 5 Minuten | aus |
| `done` | Einkauf beendet und mindestens ein Artikel gekauft | aus |
| `missing` | Ein Artikel wird als «nicht gefunden» markiert | ein |

Android erhält reine Datennachrichten (`type`, `title`, `body`, `group`, `listId`, `avatar`, `actor`, `tag`) über
FCM HTTP v1, die Web-App dieselben Felder als verschlüsselten Web Push. Als Web-Push-Ziel sind nur die bekannten
Dienste von Apple, Google, Mozilla und Microsoft zulässig.

## Echtzeit

WebSocket `GET /api/ws` mit demselben `Authorization`-Header. Browser können keinen Header setzen: sie nennen
die Unterprotokolle `poschte` und `bearer.<token>`, der Server antwortet nur mit `poschte`. Ereignisse:
`ready`, `group`, `group_removed`, `list`, `list_removed`, `item`, `item_removed`,
`shopping` (`since: null` heisst fertig),
`plan` (`at: null` heisst abgesagt). Schliesscode `4001`: Gerät gesperrt.

Nach jedem Verbindungsaufbau `GET /api/sync` laden und den lokalen Stand ersetzen.
Listen und Artikel einer entfernten Gruppe oder Liste lokal mitlöschen.

## Web-App

Derselbe Server liefert `/` (Web-App), `/join` (Einladungsseite) und ihre Dateien aus einer festen Liste
(`src/static.ts`).
