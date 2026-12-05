# Schnittstelle

JSON über HTTPS. Anmeldung: `Authorization: Bearer <token>`.
Fehler: `{ "error": { "code", "message" } }`. Zeiten sind ISO 8601 (UTC); die Apps zeigen `dd.mm.yyyy hh:mm`.

| Methode und Pfad | Body | Zweck |
|---|---|---|
| `GET /api/health` | | Zustand (ohne Anmeldung) |
| `POST /api/invites/preview` | `code` | Art und Gruppe der Einladung (ohne Anmeldung) |
| `POST /api/invites/redeem` | `code`, `name`, `deviceName`, `groupName` | Einlösen; liefert `token`. Mit Anmeldung nur Gruppenbeitritt (`token: null`) |
| `GET /api/sync` | | Alles Sichtbare: `me`, `groups`, `lists`, `items`, `shopping` |
| `PATCH /api/me` | `name`, `avatar` | Eigener Name und Avatar (`m1`–`m5`, `f1`–`f5`, `b1`–`b5`, `g1`–`g5` oder leer); beides einzeln möglich |
| `GET /api/devices`, `DELETE /api/devices/:id` | | Eigene Geräte |
| `POST /api/devices/invite` | | Einladung für ein weiteres Gerät |
| `POST /api/groups` | `name` | Gruppe anlegen |
| `PATCH`, `DELETE /api/groups/:id` | `name` | Umbenennen; Löschen nur Ersteller |
| `DELETE /api/groups/:id/members/:userId` | | Austreten oder (Ersteller) entfernen |
| `POST /api/groups/:id/invites` | | Einladung in die Gruppe |
| `POST /api/lists` | `name`, `groupId` | Liste; ohne `groupId` privat |
| `PATCH`, `DELETE /api/lists/:id` | `name` | |
| `PUT /api/lists/:id/items/:itemId` | `name`, `category`, `catalogKey`, `quantity`, `note`, `urgent`, `offer`, `optional` | Anlegen oder ändern; `itemId` ist eine UUID vom Gerät |
| `POST /api/items/:id/bought` | `bought` | Abhaken oder zurücksetzen |
| `DELETE /api/items/:id` | | |
| `PUT /api/shopping`, `DELETE /api/shopping` | `listId` | «Ich bin im Laden» |

Beide Einladungs-Routen liefern neben `code`, `expiresAt` und `link` den QR-Code als `qr: { size, path }`
(SVG-Pfad in Modul-Koordinaten).

## Echtzeit

WebSocket `GET /api/ws` mit demselben `Authorization`-Header. Browser können keinen Header setzen: sie nennen
die Unterprotokolle `poschte` und `bearer.<token>`, der Server antwortet nur mit `poschte`. Ereignisse:
`ready`, `group`, `group_removed`, `list`, `list_removed`, `item`, `item_removed`,
`shopping` (`since: null` heisst fertig). Schliesscode `4001`: Gerät gesperrt.

Nach jedem Verbindungsaufbau `GET /api/sync` laden und den lokalen Stand ersetzen.
Listen und Artikel einer entfernten Gruppe oder Liste lokal mitlöschen.

## Web-App

Derselbe Server liefert `/` (Web-App), `/join` (Einladungsseite) und ihre Dateien aus einer festen Liste
(`src/static.ts`).
