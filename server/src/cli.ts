/** Verwaltung direkt im Container; es gibt bewusst keine Admin-Schnittstelle im Netz. */
import QRCode from 'qrcode';
import { config } from './config.ts';
import { createInvite, formatDateTime, inviteLink, itemsWithoutPicture } from './core.ts';
import { openDatabase } from './db.ts';

const [command, argument] = process.argv.slice(2);
const db = openDatabase(config.dbPath);

async function showInvite(invite: { code: string; expiresAt: string }, title: string) {
  const link = inviteLink(config.publicUrl, invite.code);
  console.log(`\n${title}\n`);
  console.log(await QRCode.toString(link, { type: 'terminal', small: true }));
  console.log(link);
  console.log(`Einmal einlösbar bis ${formatDateTime(invite.expiresAt)}.\n`);
}

switch (command) {
  case 'einladung':
    await showInvite(createInvite(db, 'new'), 'Einladung für einen neuen Haushalt');
    break;

  case 'personen':
    for (const user of db.prepare('SELECT id, name FROM users ORDER BY created_at').all()) {
      const groups = db.prepare(
        'SELECT g.name FROM memberships m JOIN groups g ON g.id = m.group_id WHERE m.user_id = ?',
      ).all(user.id).map((g) => g.name);
      console.log(`${user.id}  ${user.name}  [${groups.join(', ')}]`);
      for (const d of db.prepare('SELECT id, name, last_seen_at FROM devices WHERE user_id = ?').all(user.id)) {
        console.log(`    Gerät ${d.id}  ${d.name}  zuletzt ${formatDateTime(String(d.last_seen_at))}`);
      }
    }
    break;

  /** Für verlorene Handys, wenn niemand sonst neu einladen kann. */
  case 'geraet': {
    const user = db.prepare('SELECT id, name FROM users WHERE id = ?').get(argument ?? '');
    if (!user) throw new Error('Unbekannte Personen-ID, siehe «personen».');
    await showInvite(createInvite(db, 'device', { userId: String(user.id) }), `Neues Gerät für ${user.name}`);
    break;
  }

  case 'sperren': {
    // Der Server prüft den Schlüssel bei jeder Anfrage; eine offene Echtzeit-Verbindung endet erst beim Neustart.
    const { changes } = db.prepare('DELETE FROM devices WHERE id = ?').run(argument ?? '');
    console.log(changes ? 'Gerät gesperrt. Container neu starten, um die Verbindung sofort zu trennen.' : 'Gerät nicht gefunden.');
    break;
  }

  case 'fehlende': {
    const items = itemsWithoutPicture(db);
    if (!items.length) console.log('Keine selbst erfassten Artikel ohne Bild.');
    for (const item of items) console.log(`${item.count}x\t${item.name}\t${item.category}`);
    break;
  }

  case 'sicherung': {
    const target = argument ?? `${config.dbPath}.sicherung`;
    db.prepare('VACUUM INTO ?').run(target);
    console.log(`Sicherung geschrieben: ${target}`);
    break;
  }

  default:
    console.log('Befehle: einladung | personen | geraet <personen-id> | sperren <geraete-id> | fehlende | sicherung [datei]');
}
db.close();
