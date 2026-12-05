# Poschte!

Einkaufslisten-App. Entscheide: ENTSCHEIDE.md, Entwürfe: mockups/, Stand: HANDOVER.md.

## Befehle (in server/)
`npm run dev` (Port 5211), `npm test`, `npm run typecheck`, `npm run cli -- einladung`

## Architektur
- Node 22 ohne Framework, `node:sqlite`, `ws`. TypeScript läuft ohne Build (nur löschbare Syntax).
- `src/api.ts` Routen und Zugriffsregeln, `src/db.ts` Migrationen (nur anhängen), `src/realtime.ts` Verteilung.
- Jeder Zugriff geht über `requireMember`/`requireList`/`requireItem`; Fremdes ergibt 404. Neue Routen mit Test dafür.

## Grenzen
- Repo ist **öffentlich**: keine Schlüssel, Keystores, Firebase-Dateien.
- Push auf `main` baut das Image (ghcr.io/rolfwalker71-commits/poschte): nur nach Rückfrage pushen.
- Schweizer Schreibweise, Datum dd.mm.yyyy hh:mm.
