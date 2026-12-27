import { mkdirSync } from 'node:fs';
import { dirname } from 'node:path';
import { DatabaseSync } from 'node:sqlite';

/** Migrationen werden nur angehängt, nie geändert. Stand in PRAGMA user_version. */
const MIGRATIONS: string[] = [
  `
  CREATE TABLE users (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    created_at TEXT NOT NULL
  );
  CREATE TABLE devices (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    token_hash TEXT NOT NULL UNIQUE,
    created_at TEXT NOT NULL,
    last_seen_at TEXT NOT NULL
  );
  CREATE TABLE groups (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    owner_id TEXT NOT NULL REFERENCES users(id),
    created_at TEXT NOT NULL
  );
  CREATE TABLE memberships (
    group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
    user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    joined_at TEXT NOT NULL,
    PRIMARY KEY (group_id, user_id)
  );
  CREATE TABLE invites (
    code_hash TEXT PRIMARY KEY,
    type TEXT NOT NULL CHECK (type IN ('new', 'group', 'device')),
    group_id TEXT REFERENCES groups(id) ON DELETE CASCADE,
    user_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    created_by TEXT REFERENCES users(id) ON DELETE CASCADE,
    expires_at TEXT NOT NULL,
    used_at TEXT
  );
  -- Genau eines von beiden: Gruppenliste (group_id) oder private Liste (owner_id).
  CREATE TABLE lists (
    id TEXT PRIMARY KEY,
    group_id TEXT REFERENCES groups(id) ON DELETE CASCADE,
    owner_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    created_at TEXT NOT NULL,
    CHECK ((group_id IS NULL) != (owner_id IS NULL))
  );
  CREATE TABLE items (
    id TEXT PRIMARY KEY,
    list_id TEXT NOT NULL REFERENCES lists(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT '',
    catalog_key TEXT NOT NULL DEFAULT '',
    quantity TEXT NOT NULL DEFAULT '',
    note TEXT NOT NULL DEFAULT '',
    urgent INTEGER NOT NULL DEFAULT 0,
    offer INTEGER NOT NULL DEFAULT 0,
    optional INTEGER NOT NULL DEFAULT 0,
    added_by TEXT REFERENCES users(id) ON DELETE SET NULL,
    added_at TEXT NOT NULL,
    bought_by TEXT REFERENCES users(id) ON DELETE SET NULL,
    bought_at TEXT,
    updated_at TEXT NOT NULL
  );
  CREATE INDEX items_list ON items(list_id);
  CREATE INDEX memberships_user ON memberships(user_id);
  -- «Ich bin im Laden»: höchstens ein Eintrag pro Person.
  CREATE TABLE shopping (
    user_id TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    list_id TEXT NOT NULL REFERENCES lists(id) ON DELETE CASCADE,
    since TEXT NOT NULL
  );
  `,
  // Gewähltes Avatarbild; leer = Anfangsbuchstabe.
  `ALTER TABLE users ADD COLUMN avatar TEXT NOT NULL DEFAULT '';`,
  // Benachrichtigungen: je Gerät eine Adresse (Firebase oder Web Push) und die gewählten Arten.
  `
  CREATE TABLE push (
    device_id TEXT PRIMARY KEY REFERENCES devices(id) ON DELETE CASCADE,
    kind TEXT NOT NULL CHECK (kind IN ('fcm', 'web')),
    target TEXT NOT NULL UNIQUE,
    shopping INTEGER NOT NULL DEFAULT 1,
    urgent INTEGER NOT NULL DEFAULT 1,
    added INTEGER NOT NULL DEFAULT 0,
    done INTEGER NOT NULL DEFAULT 0,
    updated_at TEXT NOT NULL
  );
  CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL);
  `,
  // «Nicht gefunden» am Artikel, angekündigter Einkauf («Ich gehe um …») und die Meldung dazu.
  `
  ALTER TABLE items ADD COLUMN missing_by TEXT REFERENCES users(id) ON DELETE SET NULL;
  ALTER TABLE items ADD COLUMN missing_at TEXT;
  ALTER TABLE push ADD COLUMN missing INTEGER NOT NULL DEFAULT 1;
  CREATE TABLE plans (
    user_id TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    list_id TEXT NOT NULL REFERENCES lists(id) ON DELETE CASCADE,
    at TEXT NOT NULL
  );
  `,
  // Preis (in Rappen, 0 = unbekannt), Wiederholung nach n Tagen, Laden und Ende einer Aktion.
  `
  ALTER TABLE items ADD COLUMN price INTEGER NOT NULL DEFAULT 0;
  ALTER TABLE items ADD COLUMN repeat_days INTEGER NOT NULL DEFAULT 0;
  ALTER TABLE items ADD COLUMN offer_shop TEXT NOT NULL DEFAULT '';
  ALTER TABLE items ADD COLUMN offer_until TEXT NOT NULL DEFAULT '';
  `,
  // The shop an item is meant to be bought at (empty = any); not the shop of an offer.
  `
  ALTER TABLE items ADD COLUMN shop TEXT NOT NULL DEFAULT '';
  `,
  // A person's own photo (small JPEG/PNG/WebP). The token in the URL is the only access right, so it is
  // random and new for every photo; users.avatar then holds 'p' + token.
  `
  CREATE TABLE photos (
    user_id TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    token TEXT NOT NULL UNIQUE,
    mime TEXT NOT NULL,
    data BLOB NOT NULL,
    updated_at TEXT NOT NULL
  );
  `,
];

export function openDatabase(path: string): DatabaseSync {
  if (path !== ':memory:') mkdirSync(dirname(path), { recursive: true });
  const db = new DatabaseSync(path);
  db.exec('PRAGMA journal_mode = WAL; PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000;');
  let version = Number(db.prepare('PRAGMA user_version').get()!.user_version);
  while (version < MIGRATIONS.length) {
    transaction(db, () => {
      db.exec(MIGRATIONS[version]!);
      db.exec(`PRAGMA user_version = ${version + 1}`);
    });
    version++;
  }
  return db;
}

export function transaction<T>(db: DatabaseSync, work: () => T): T {
  db.exec('BEGIN IMMEDIATE');
  try {
    const result = work();
    db.exec('COMMIT');
    return result;
  } catch (error) {
    db.exec('ROLLBACK');
    throw error;
  }
}
