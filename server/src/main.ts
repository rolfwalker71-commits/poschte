import { config } from './config.ts';
import { formatDateTime, nowIso } from './core.ts';
import { openDatabase } from './db.ts';
import { createApp } from './server.ts';

const db = openDatabase(config.dbPath);
const app = createApp({ db, publicUrl: config.publicUrl, trustProxy: config.trustProxy });

app.server.listen(config.port, () => {
  console.log(`${formatDateTime(nowIso())} Poschte!-Server läuft auf Port ${config.port} (${config.publicUrl})`);
});

for (const signal of ['SIGTERM', 'SIGINT'] as const) {
  process.on(signal, async () => {
    await app.close();
    db.close();
    process.exit(0);
  });
}
