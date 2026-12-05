import { config } from './config.ts';
import { formatDateTime, nowIso } from './core.ts';
import { openDatabase } from './db.ts';
import { createApp } from './server.ts';

const db = openDatabase(config.dbPath);
const app = createApp({
  db, publicUrl: config.publicUrl, trustProxy: config.trustProxy, firebaseFolder: config.firebaseFolder,
});

app.server.listen(config.port, () => {
  console.log(`${formatDateTime(nowIso())} Poschte!-Server läuft auf Port ${config.port} (${config.publicUrl})`);
  console.log(`Meldungen an Android: ${app.notify.push.firebase ? 'Firebase eingerichtet' : 'Firebase nicht eingerichtet (siehe README)'}`);
});

for (const signal of ['SIGTERM', 'SIGINT'] as const) {
  process.on(signal, async () => {
    await app.close();
    db.close();
    process.exit(0);
  });
}
