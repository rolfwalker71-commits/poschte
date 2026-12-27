import { randomBytes, randomUUID } from 'node:crypto';
import type { DatabaseSync } from 'node:sqlite';
import { transaction } from './db.ts';
import { ApiError, createInvite, hashSecret, inviteLink, newId, newSecret, nowIso, qrPath } from './core.ts';
import { KINDS, type Notifier } from './notify.ts';
import { allowedEndpoint } from './push.ts';
import type { Hub } from './realtime.ts';

const MAX_GROUPS_PER_USER = 20;
const MAX_MEMBERS_PER_GROUP = 30;
const MAX_LISTS = 30;
const MAX_ITEMS_PER_LIST = 500;
const BOUGHT_HISTORY = 50;
const HISTORY_LIMIT = 1000;
/** Eine Ankündigung gilt bis eine Stunde nach der genannten Zeit. */
const PLAN_OVER_MS = 60 * 60_000;
const PLAN_AHEAD_MS = 36 * 60 * 60_000;

export interface Session { userId: string; deviceId: string }
export interface Context { db: DatabaseSync; hub: Hub; publicUrl: string; notify: Notifier }
type Body = Record<string, unknown>;
type Row = Record<string, any>;

interface Route {
  method: string;
  pattern: RegExp;
  public?: boolean;
  /** Larger request body than the default (photos). */
  maxBody?: number;
  handle: (ctx: Context, args: { params: string[]; body: Body; session: Session | null }) => unknown;
}

// ---------- Eingaben prüfen ----------

function text(body: Body, key: string, max: number, fallback?: string): string {
  const value = body[key];
  if (value === undefined && fallback !== undefined) return fallback;
  if (typeof value !== 'string') throw new ApiError(400, 'invalid', `Feld «${key}» fehlt.`);
  const trimmed = value.trim();
  if ((!trimmed && fallback === undefined) || trimmed.length > max) {
    throw new ApiError(400, 'invalid', `Feld «${key}» braucht 1 bis ${max} Zeichen.`);
  }
  return trimmed;
}

function whole(body: Body, key: string, max: number, fallback: number): number {
  const value = body[key] ?? fallback;
  if (typeof value !== 'number' || !Number.isInteger(value) || value < 0 || value > max) {
    throw new ApiError(400, 'invalid', `Feld «${key}» braucht eine ganze Zahl von 0 bis ${max}.`);
  }
  return value;
}

/** «2026-12-24» oder leer. */
function day(body: Body, key: string, fallback: string): string {
  const value = body[key] ?? fallback;
  if (value === '') return '';
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value) || new Date(`${value}T00:00:00Z`).toISOString().slice(0, 10) !== value) {
    throw new ApiError(400, 'invalid', `Feld «${key}» braucht ein Datum wie 2026-12-24.`);
  }
  return value;
}

function flag(body: Body, key: string, fallback: boolean): number {
  const value = body[key] ?? fallback;
  if (typeof value !== 'boolean') throw new ApiError(400, 'invalid', `Feld «${key}» muss true oder false sein.`);
  return value ? 1 : 0;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

// ---------- Zugriffsregeln ----------
// Fremde Daten werden mit 404 beantwortet, damit sich nicht prüfen lässt, ob es sie gibt.

const notFound = () => new ApiError(404, 'not_found', 'Nicht gefunden.');

function requireMember(db: DatabaseSync, groupId: string, userId: string): Row {
  const group = db.prepare(
    'SELECT g.* FROM groups g JOIN memberships m ON m.group_id = g.id WHERE g.id = ? AND m.user_id = ?',
  ).get(groupId, userId);
  if (!group) throw notFound();
  return group;
}

function requireList(db: DatabaseSync, listId: string, userId: string): Row {
  const list = db.prepare(
    `SELECT l.* FROM lists l WHERE l.id = ? AND (l.owner_id = ? OR EXISTS
       (SELECT 1 FROM memberships m WHERE m.group_id = l.group_id AND m.user_id = ?))`,
  ).get(listId, userId, userId);
  if (!list) throw notFound();
  return list;
}

function requireItem(db: DatabaseSync, itemId: string, userId: string): { item: Row; list: Row } {
  const item = db.prepare('SELECT * FROM items WHERE id = ?').get(itemId);
  if (!item) throw notFound();
  return { item, list: requireList(db, String(item.list_id), userId) };
}

const memberIds = (db: DatabaseSync, groupId: string): string[] =>
  db.prepare('SELECT user_id FROM memberships WHERE group_id = ?').all(groupId).map((r) => String(r.user_id));

const audience = (db: DatabaseSync, list: Row): string[] =>
  list.group_id ? memberIds(db, String(list.group_id)) : [String(list.owner_id)];

// ---------- Darstellung ----------

function groupView(db: DatabaseSync, group: Row) {
  return {
    id: group.id,
    name: group.name,
    ownerId: group.owner_id,
    members: db.prepare(
      `SELECT u.id, u.name, u.avatar, m.joined_at AS joinedAt FROM memberships m JOIN users u ON u.id = m.user_id
       WHERE m.group_id = ? ORDER BY m.joined_at, u.id`,
    ).all(group.id),
  };
}

const listView = (list: Row) => ({ id: list.id, name: list.name, groupId: list.group_id, private: !list.group_id });

const itemView = (item: Row) => ({
  id: item.id,
  listId: item.list_id,
  name: item.name,
  category: item.category,
  catalogKey: item.catalog_key,
  quantity: item.quantity,
  note: item.note,
  urgent: !!item.urgent,
  offer: !!item.offer,
  optional: !!item.optional,
  price: item.price,
  repeatDays: item.repeat_days,
  offerShop: item.offer_shop,
  shop: item.shop,
  offerUntil: item.offer_until,
  addedBy: item.added_by,
  addedAt: item.added_at,
  boughtBy: item.bought_by,
  boughtAt: item.bought_at,
  missingBy: item.missing_by,
  missingAt: item.missing_at,
  updatedAt: item.updated_at,
});

/** Alles, was die Person sehen darf. Clients laden das nach jedem Verbindungsaufbau neu. */
function snapshot(db: DatabaseSync, userId: string) {
  const groups = db.prepare(
    'SELECT g.* FROM groups g JOIN memberships m ON m.group_id = g.id WHERE m.user_id = ? ORDER BY g.created_at',
  ).all(userId);
  const lists = db.prepare(
    `SELECT l.* FROM lists l WHERE l.owner_id = ? OR l.group_id IN
       (SELECT group_id FROM memberships WHERE user_id = ?) ORDER BY l.created_at, l.rowid`,
  ).all(userId, userId);
  const open = db.prepare('SELECT * FROM items WHERE list_id = ? AND bought_at IS NULL ORDER BY added_at, rowid');
  const bought = db.prepare(
    'SELECT * FROM items WHERE list_id = ? AND bought_at IS NOT NULL ORDER BY bought_at DESC LIMIT ?',
  );
  return {
    me: db.prepare('SELECT id, name, avatar FROM users WHERE id = ?').get(userId),
    groups: groups.map((g) => groupView(db, g)),
    lists: lists.map(listView),
    items: lists.flatMap((l) => [...open.all(l.id), ...bought.all(l.id, BOUGHT_HISTORY)].map(itemView)),
    shopping: lists.flatMap((l) =>
      db.prepare('SELECT user_id AS userId, list_id AS listId, since FROM shopping WHERE list_id = ?').all(l.id)),
    plans: lists.flatMap((l) => db.prepare('SELECT user_id AS userId, list_id AS listId, at FROM plans WHERE list_id = ? AND at > ?')
      .all(l.id, new Date(Date.now() - PLAN_OVER_MS).toISOString())),
    serverTime: nowIso(),
  };
}

// ---------- Konten, Geräte, Gruppen ----------

function addDevice(db: DatabaseSync, userId: string, name: string) {
  const token = newSecret(32);
  const id = newId();
  db.prepare('INSERT INTO devices (id, user_id, name, token_hash, created_at, last_seen_at) VALUES (?, ?, ?, ?, ?, ?)')
    .run(id, userId, name, hashSecret(token), nowIso(), nowIso());
  return { token, deviceId: id };
}

export function authenticate(db: DatabaseSync, header: string | undefined): Session | null {
  const token = header?.match(/^Bearer ([A-Za-z0-9_-]{20,100})$/)?.[1];
  if (!token) return null;
  const device = db.prepare('SELECT id, user_id FROM devices WHERE token_hash = ?').get(hashSecret(token));
  if (!device) return null;
  db.prepare('UPDATE devices SET last_seen_at = ? WHERE id = ?').run(nowIso(), device.id);
  return { userId: String(device.user_id), deviceId: String(device.id) };
}

function openInvite(db: DatabaseSync, code: string): Row {
  const invite = db.prepare('SELECT * FROM invites WHERE code_hash = ? AND used_at IS NULL AND expires_at > ?')
    .get(hashSecret(code), nowIso());
  if (!invite) throw new ApiError(410, 'invite_invalid', 'Diese Einladung ist abgelaufen oder schon benutzt.');
  return invite;
}

function assertGroupLimit(db: DatabaseSync, userId: string) {
  const { n } = db.prepare('SELECT COUNT(*) AS n FROM memberships WHERE user_id = ?').get(userId) as Row;
  if (n >= MAX_GROUPS_PER_USER) throw new ApiError(409, 'limit', `Höchstens ${MAX_GROUPS_PER_USER} Gruppen pro Person.`);
}

function join(db: DatabaseSync, groupId: string, userId: string) {
  if (memberIds(db, groupId).includes(userId)) return;
  assertGroupLimit(db, userId);
  if (memberIds(db, groupId).length >= MAX_MEMBERS_PER_GROUP) {
    throw new ApiError(409, 'limit', `Höchstens ${MAX_MEMBERS_PER_GROUP} Mitglieder pro Gruppe.`);
  }
  db.prepare('INSERT INTO memberships (group_id, user_id, joined_at) VALUES (?, ?, ?)').run(groupId, userId, nowIso());
}

function addList(db: DatabaseSync, name: string, groupId: string | null, ownerId: string | null): Row {
  const { n } = db.prepare('SELECT COUNT(*) AS n FROM lists WHERE group_id IS ? AND owner_id IS ?')
    .get(groupId, ownerId) as Row;
  if (n >= MAX_LISTS) throw new ApiError(409, 'limit', `Höchstens ${MAX_LISTS} Listen.`);
  const id = newId();
  db.prepare('INSERT INTO lists (id, group_id, owner_id, name, created_at) VALUES (?, ?, ?, ?, ?)')
    .run(id, groupId, ownerId, name, nowIso());
  return db.prepare('SELECT * FROM lists WHERE id = ?').get(id)!;
}

function createGroup(db: DatabaseSync, name: string, userId: string): string {
  assertGroupLimit(db, userId);
  const id = newId();
  db.prepare('INSERT INTO groups (id, name, owner_id, created_at) VALUES (?, ?, ?, ?)').run(id, name, userId, nowIso());
  join(db, id, userId);
  addList(db, 'Einkauf', id, null);
  return id;
}

function publishGroup(ctx: Context, groupId: string) {
  const group = ctx.db.prepare('SELECT * FROM groups WHERE id = ?').get(groupId);
  if (group) ctx.hub.send(memberIds(ctx.db, groupId), { type: 'group', group: groupView(ctx.db, group) });
}

/** Entfernt ein Mitglied; geht die letzte Person, verschwindet die Gruppe. */
function removeMember(ctx: Context, group: Row, userId: string) {
  const { db, hub } = ctx;
  // Vor dem Entfernen melden, damit die Gruppe das «im Laden» sicher verliert.
  const shoppingHere = db.prepare(
    'SELECT 1 FROM shopping s JOIN lists l ON l.id = s.list_id WHERE s.user_id = ? AND l.group_id = ?',
  ).get(userId, group.id);
  if (shoppingHere) stopShopping(ctx, userId);
  const plannedHere = db.prepare(
    'SELECT 1 FROM plans p JOIN lists l ON l.id = p.list_id WHERE p.user_id = ? AND l.group_id = ?',
  ).get(userId, group.id);
  if (plannedHere) dropPlan(ctx, userId);
  transaction(db, () => {
    db.prepare('DELETE FROM memberships WHERE group_id = ? AND user_id = ?').run(group.id, userId);
    // Offene Einladungen der entfernten Person dürfen nicht weiter gelten.
    db.prepare('DELETE FROM invites WHERE group_id = ? AND created_by = ?').run(group.id, userId);
    const rest = memberIds(db, String(group.id));
    if (rest.length === 0) db.prepare('DELETE FROM groups WHERE id = ?').run(group.id);
    else if (group.owner_id === userId) {
      const next = db.prepare('SELECT user_id FROM memberships WHERE group_id = ? ORDER BY joined_at, user_id LIMIT 1')
        .get(group.id)!;
      db.prepare('UPDATE groups SET owner_id = ? WHERE id = ?').run(next.user_id, group.id);
    }
  });
  hub.send([userId], { type: 'group_removed', groupId: group.id });
  publishGroup(ctx, String(group.id));
}

/** Antwort auf eine neue Einladung: Link und derselbe Link als QR-Code. */
function inviteView(publicUrl: string, invite: { code: string; expiresAt: string }) {
  const link = inviteLink(publicUrl, invite.code);
  return { ...invite, link, qr: qrPath(link) };
}

// ---------- Artikel ----------

function itemFields(body: Body, current?: Row) {
  return {
    name: text(body, 'name', 80, current?.name),
    category: text(body, 'category', 40, current?.category ?? ''),
    catalog_key: text(body, 'catalogKey', 60, current?.catalog_key ?? ''),
    quantity: text(body, 'quantity', 40, current?.quantity ?? ''),
    note: text(body, 'note', 300, current?.note ?? ''),
    urgent: flag(body, 'urgent', !!current?.urgent),
    offer: flag(body, 'offer', !!current?.offer),
    optional: flag(body, 'optional', !!current?.optional),
    price: whole(body, 'price', 1_000_000, Number(current?.price ?? 0)),
    repeat_days: whole(body, 'repeatDays', 365, Number(current?.repeat_days ?? 0)),
    offer_shop: text(body, 'offerShop', 40, current?.offer_shop ?? ''),
    offer_until: day(body, 'offerUntil', String(current?.offer_until ?? '')),
    shop: text(body, 'shop', 40, current?.shop ?? ''),
  };
}

function publishItem(ctx: Context, list: Row, itemId: string) {
  const item = itemView(ctx.db.prepare('SELECT * FROM items WHERE id = ?').get(itemId)!);
  ctx.hub.send(audience(ctx.db, list), { type: 'item', item });
  return item;
}

function stopShopping(ctx: Context, userId: string) {
  const current = ctx.db.prepare('SELECT list_id FROM shopping WHERE user_id = ?').get(userId);
  if (!current) return;
  const list = ctx.db.prepare('SELECT * FROM lists WHERE id = ?').get(current.list_id)!;
  ctx.db.prepare('DELETE FROM shopping WHERE user_id = ?').run(userId);
  ctx.hub.send(audience(ctx.db, list), { type: 'shopping', userId, listId: list.id, since: null });
}

function dropPlan(ctx: Context, userId: string) {
  const current = ctx.db.prepare('SELECT list_id FROM plans WHERE user_id = ?').get(userId);
  if (!current) return;
  const list = ctx.db.prepare('SELECT * FROM lists WHERE id = ?').get(current.list_id)!;
  ctx.db.prepare('DELETE FROM plans WHERE user_id = ?').run(userId);
  ctx.hub.send(audience(ctx.db, list), { type: 'plan', userId, listId: list.id, at: null });
}

/** Die Zeit einer Ankündigung: weder vorbei noch weiter als anderthalb Tage weg. */
function planTime(body: Body): string {
  const at = Date.parse(text(body, 'at', 40));
  if (Number.isNaN(at) || at < Date.now() - 5 * 60_000 || at > Date.now() + PLAN_AHEAD_MS) {
    throw new ApiError(400, 'invalid', 'Bitte eine Zeit in den nächsten 36 Stunden wählen.');
  }
  return new Date(at).toISOString();
}

/**
 * Gekaufte Artikel mit «Wiederholen nach n Tagen» kommen von selbst zurück auf die Liste: als neuer Artikel,
 * damit der Einkauf im Verlauf stehen bleibt. Der alte gibt die Wiederholung ab. Gibt es den Namen schon offen,
 * entsteht kein Doppel.
 */
export function reopenDue(ctx: Context, now = new Date()) {
  const { db } = ctx;
  const due = (db.prepare('SELECT * FROM items WHERE bought_at IS NOT NULL AND repeat_days > 0').all() as Row[])
    .filter((i) => Date.parse(String(i.bought_at)) + Number(i.repeat_days) * 86_400_000 <= now.getTime());
  for (const old of due) {
    const list = db.prepare('SELECT * FROM lists WHERE id = ?').get(old.list_id);
    if (!list) continue;
    const newId = randomUUID();
    const created = transaction(db, () => {
      db.prepare('UPDATE items SET repeat_days = 0, updated_at = ? WHERE id = ?').run(nowIso(), old.id);
      const twin = db.prepare(
        'SELECT 1 FROM items WHERE list_id = ? AND bought_at IS NULL AND lower(name) = lower(?)',
      ).get(old.list_id, old.name);
      const { n } = db.prepare('SELECT COUNT(*) AS n FROM items WHERE list_id = ? AND bought_at IS NULL').get(old.list_id) as Row;
      if (twin || n >= MAX_ITEMS_PER_LIST) return false;
      db.prepare(
        `INSERT INTO items (id, list_id, name, category, catalog_key, quantity, note, urgent, offer, optional,
         price, repeat_days, offer_shop, offer_until, shop, added_by, added_at, updated_at)
         VALUES (?,?,?,?,?,?,?,0,?,?,?,?,?,?,?,?,?,?)`,
      ).run(newId, old.list_id, old.name, old.category, old.catalog_key, old.quantity, old.note, old.offer, old.optional,
        old.price, old.repeat_days, old.offer_shop, old.offer_until, old.shop, old.added_by, nowIso(), nowIso());
      return true;
    });
    publishItem(ctx, list, String(old.id));
    if (created) publishItem(ctx, list, newId);
  }
}

// ---------- Routen ----------

const ID = '([0-9a-fA-F-]{36})';
const route = (method: string, path: string, handle: Route['handle'], isPublic = false, maxBody?: number): Route =>
  ({ method, pattern: new RegExp(`^${path.replaceAll(':id', ID)}$`), handle, public: isPublic, maxBody });

// ---------- Personen und Fotos ----------

const MAX_PHOTO_BYTES = 120 * 1024;
export const PHOTO_TOKEN = /^[A-Za-z0-9_-]{22}$/;
const ASSET_AVATAR = /^([mfbg][1-5])?$/;

/** The target must be the caller or share a group with the caller; anything else looks like it does not exist. */
function requirePerson(db: DatabaseSync, callerId: string, personId: string): Row {
  const person = db.prepare('SELECT id, name, avatar FROM users WHERE id = ?').get(personId);
  if (!person) throw notFound();
  if (personId !== callerId && !db.prepare(
    'SELECT 1 FROM memberships a JOIN memberships b ON a.group_id = b.group_id WHERE a.user_id = ? AND b.user_id = ?',
  ).get(callerId, personId)) throw notFound();
  return person;
}

function publishPerson(ctx: Context, personId: string) {
  ctx.db.prepare('SELECT group_id FROM memberships WHERE user_id = ?').all(personId)
    .forEach((m) => publishGroup(ctx, String(m.group_id)));
}

/** JPEG, PNG or WebP by its first bytes; the client's claim about the type is not trusted. */
function sniffImage(bytes: Buffer): string | null {
  if (bytes.length > 12 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff) return 'image/jpeg';
  if (bytes.length > 12 && bytes.subarray(0, 8).equals(Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]))) return 'image/png';
  if (bytes.length > 12 && bytes.subarray(0, 4).toString('latin1') === 'RIFF' && bytes.subarray(8, 12).toString('latin1') === 'WEBP') return 'image/webp';
  return null;
}

/** The photo behind a /foto/<token> URL, or null. */
export function photoByToken(db: DatabaseSync, token: string): { mime: string; data: Buffer } | null {
  if (!PHOTO_TOKEN.test(token)) return null;
  const row = db.prepare('SELECT mime, data FROM photos WHERE token = ?').get(token);
  return row ? { mime: String(row.mime), data: Buffer.from(row.data as Uint8Array) } : null;
}

function changePerson(ctx: Context, callerId: string, personId: string, body: Body) {
  const person = requirePerson(ctx.db, callerId, personId);
  const name = text(body, 'name', 40, String(person.name)) || String(person.name);
  // The pictures of the avatar set live in the apps; empty = initial. A photo only comes in through PUT .../photo.
  // Only checked when sent: a rename must not touch (or reject) the current avatar, which may be a photo.
  const avatar = body.avatar === undefined ? String(person.avatar) : text(body, 'avatar', 2, '');
  if (body.avatar !== undefined && !ASSET_AVATAR.test(avatar)) throw new ApiError(400, 'invalid', 'Unbekannter Avatar.');
  const changed = avatar !== String(person.avatar);
  ctx.db.prepare('UPDATE users SET name = ?, avatar = ? WHERE id = ?').run(name, avatar, personId);
  if (changed) ctx.db.prepare('DELETE FROM photos WHERE user_id = ?').run(personId);
  publishPerson(ctx, personId);
  return { id: personId, name, avatar };
}

export const routes: Route[] = [
  route('GET', '/api/health', ({ db }) => {
    db.prepare('SELECT 1').get();
    return { ok: true };
  }, true),

  /** Zeigt, wozu eine Einladung führt, ohne sie zu verbrauchen. */
  route('POST', '/api/invites/preview', ({ db }, { body }) => {
    const invite = openInvite(db, text(body, 'code', 100));
    const group = invite.group_id ? db.prepare('SELECT name FROM groups WHERE id = ?').get(invite.group_id) : null;
    return { type: invite.type, groupName: group?.name ?? null, expiresAt: invite.expires_at };
  }, true),

  route('POST', '/api/invites/redeem', (ctx, { body, session }) => {
    const { db } = ctx;
    const code = text(body, 'code', 100);
    const result = transaction(db, () => {
      const invite = openInvite(db, code);
      let userId: string;
      let groupId: string | null = invite.group_id ? String(invite.group_id) : null;
      // Wer schon angemeldet ist, tritt nur der Gruppe bei und behält sein Gerät.
      const existing = session && invite.type === 'group' ? session : null;
      if (existing) userId = existing.userId;
      else if (invite.type === 'device') userId = String(invite.user_id);
      else {
        userId = newId();
        db.prepare('INSERT INTO users (id, name, created_at) VALUES (?, ?, ?)')
          .run(userId, text(body, 'name', 40), nowIso());
      }
      if (invite.type === 'new') groupId = createGroup(db, text(body, 'groupName', 40, '') || 'Familie', userId);
      else if (invite.type === 'group') join(db, groupId!, userId);
      db.prepare('UPDATE invites SET used_at = ? WHERE code_hash = ?').run(nowIso(), invite.code_hash);
      const device = existing ? null : addDevice(db, userId, text(body, 'deviceName', 60, '') || 'Gerät');
      return { userId, groupId, token: device?.token ?? null, deviceId: device?.deviceId ?? existing!.deviceId };
    });
    if (result.groupId) publishGroup(ctx, result.groupId);
    return result;
  }, true),

  route('GET', '/api/sync', ({ db }, { session }) => snapshot(db, session!.userId)),

  /** Name und Avatar, einzeln oder zusammen. */
  route('PATCH', '/api/me', (ctx, { body, session }) => changePerson(ctx, session!.userId, session!.userId, body)),

  /** Anyone can change name and avatar of anyone they share a group with. */
  route('PATCH', '/api/users/:id', (ctx, { params, body, session }) => changePerson(ctx, session!.userId, params[0]!, body)),

  /** Set a photo: {data: base64 of a small JPEG/PNG/WebP}. */
  route('PUT', '/api/users/:id/photo', (ctx, { params, body, session }) => {
    const person = requirePerson(ctx.db, session!.userId, params[0]!);
    const encoded = body.data;
    if (typeof encoded !== 'string' || !/^[A-Za-z0-9+/]+=*$/.test(encoded)) throw new ApiError(400, 'invalid', 'Feld «data» braucht ein Bild als Base64.');
    const bytes = Buffer.from(encoded, 'base64');
    if (bytes.length > MAX_PHOTO_BYTES) throw new ApiError(413, 'too_large', 'Das Bild ist zu gross.');
    const mime = sniffImage(bytes);
    if (!mime) throw new ApiError(400, 'invalid', 'Nur JPEG, PNG oder WebP.');
    const token = randomBytes(16).toString('base64url');
    transaction(ctx.db, () => {
      ctx.db.prepare(
        `INSERT INTO photos (user_id, token, mime, data, updated_at) VALUES (?, ?, ?, ?, ?)
         ON CONFLICT(user_id) DO UPDATE SET token = excluded.token, mime = excluded.mime, data = excluded.data, updated_at = excluded.updated_at`,
      ).run(person.id, token, mime, bytes, nowIso());
      ctx.db.prepare('UPDATE users SET avatar = ? WHERE id = ?').run(`p${token}`, person.id);
    });
    publishPerson(ctx, String(person.id));
    return { id: person.id, name: person.name, avatar: `p${token}` };
  }, false, 192 * 1024),

  /** Remove the photo: back to the initial letter. */
  route('DELETE', '/api/users/:id/photo', (ctx, { params, session }) => {
    const person = requirePerson(ctx.db, session!.userId, params[0]!);
    transaction(ctx.db, () => {
      ctx.db.prepare('DELETE FROM photos WHERE user_id = ?').run(person.id);
      if (String(person.avatar).startsWith('p')) ctx.db.prepare("UPDATE users SET avatar = '' WHERE id = ?").run(person.id);
    });
    publishPerson(ctx, String(person.id));
    return { id: person.id, name: person.name, avatar: String(person.avatar).startsWith('p') ? '' : person.avatar };
  }),

  route('GET', '/api/devices', ({ db }, { session }) => ({
    devices: db.prepare(
      'SELECT id, name, created_at AS createdAt, last_seen_at AS lastSeenAt FROM devices WHERE user_id = ? ORDER BY created_at',
    ).all(session!.userId).map((d) => ({ ...d, current: d.id === session!.deviceId })),
  })),

  route('DELETE', '/api/devices/:id', ({ db, hub }, { params, session }) => {
    const { changes } = db.prepare('DELETE FROM devices WHERE id = ? AND user_id = ?').run(params[0]!, session!.userId);
    if (!changes) throw notFound();
    hub.disconnectDevice(params[0]!);
  }),

  /** QR-Code für ein weiteres Gerät derselben Person. */
  route('POST', '/api/devices/invite', ({ db, publicUrl }, { session }) => {
    const invite = createInvite(db, 'device', { userId: session!.userId, createdBy: session!.userId });
    return inviteView(publicUrl, invite);
  }),

  route('POST', '/api/groups', (ctx, { body, session }) => {
    const id = transaction(ctx.db, () => createGroup(ctx.db, text(body, 'name', 40), session!.userId));
    publishGroup(ctx, id);
    return groupView(ctx.db, requireMember(ctx.db, id, session!.userId));
  }),

  route('PATCH', '/api/groups/:id', (ctx, { params, body, session }) => {
    const group = requireMember(ctx.db, params[0]!, session!.userId);
    ctx.db.prepare('UPDATE groups SET name = ? WHERE id = ?').run(text(body, 'name', 40), group.id);
    publishGroup(ctx, String(group.id));
  }),

  route('DELETE', '/api/groups/:id', ({ db, hub }, { params, session }) => {
    const group = requireMember(db, params[0]!, session!.userId);
    if (group.owner_id !== session!.userId) {
      throw new ApiError(403, 'owner_only', 'Nur wer die Gruppe erstellt hat, kann sie löschen.');
    }
    const members = memberIds(db, String(group.id));
    db.prepare('DELETE FROM groups WHERE id = ?').run(group.id);
    hub.send(members, { type: 'group_removed', groupId: group.id });
  }),

  /** Austreten darf jede Person selbst, andere entfernen nur wer die Gruppe erstellt hat. */
  route('DELETE', '/api/groups/:id/members/:id', (ctx, { params, session }) => {
    const group = requireMember(ctx.db, params[0]!, session!.userId);
    const target = params[1]!;
    if (target !== session!.userId && group.owner_id !== session!.userId) {
      throw new ApiError(403, 'owner_only', 'Nur wer die Gruppe erstellt hat, kann Mitglieder entfernen.');
    }
    if (!memberIds(ctx.db, String(group.id)).includes(target)) throw notFound();
    removeMember(ctx, group, target);
  }),

  route('POST', '/api/groups/:id/invites', ({ db, publicUrl }, { params, session }) => {
    const group = requireMember(db, params[0]!, session!.userId);
    const invite = createInvite(db, 'group', { groupId: String(group.id), createdBy: session!.userId });
    return inviteView(publicUrl, invite);
  }),

  /** Ohne groupId entsteht eine private Liste. */
  route('POST', '/api/lists', ({ db, hub }, { body, session }) => {
    const groupId = body.groupId == null ? null : text(body, 'groupId', 36);
    if (groupId) requireMember(db, groupId, session!.userId);
    const list = addList(db, text(body, 'name', 40), groupId, groupId ? null : session!.userId);
    hub.send(audience(db, list), { type: 'list', list: listView(list) });
    return listView(list);
  }),

  route('PATCH', '/api/lists/:id', ({ db, hub }, { params, body, session }) => {
    const list = requireList(db, params[0]!, session!.userId);
    const name = text(body, 'name', 40);
    db.prepare('UPDATE lists SET name = ? WHERE id = ?').run(name, list.id);
    hub.send(audience(db, list), { type: 'list', list: listView({ ...list, name }) });
  }),

  route('DELETE', '/api/lists/:id', ({ db, hub }, { params, session }) => {
    const list = requireList(db, params[0]!, session!.userId);
    const to = audience(db, list);
    db.prepare('DELETE FROM lists WHERE id = ?').run(list.id);
    hub.send(to, { type: 'list_removed', listId: list.id });
  }),

  /**
   * Anlegen oder ändern mit einer vom Gerät erzeugten ID. Dadurch kann die App ohne Netz
   * arbeiten und Aufträge gefahrlos wiederholen.
   */
  route('PUT', '/api/lists/:id/items/:id', (ctx, { params, body, session }) => {
    const { db } = ctx;
    const list = requireList(db, params[0]!, session!.userId);
    const itemId = params[1]!.toLowerCase();
    if (!UUID.test(itemId)) throw new ApiError(400, 'invalid', 'Ungültige Artikel-ID.');
    const news = transaction(db, () => {
      const current = db.prepare('SELECT * FROM items WHERE id = ?').get(itemId);
      if (current && current.list_id !== list.id) throw notFound();
      const f = itemFields(body, current);
      const values = [f.name, f.category, f.catalog_key, f.quantity, f.note, f.urgent, f.offer, f.optional,
        f.price, f.repeat_days, f.offer_shop, f.offer_until, f.shop, nowIso()];
      if (current) {
        db.prepare(
          `UPDATE items SET name=?, category=?, catalog_key=?, quantity=?, note=?, urgent=?, offer=?, optional=?,
           price=?, repeat_days=?, offer_shop=?, offer_until=?, shop=?, updated_at=? WHERE id=?`,
        ).run(...values, itemId);
      } else {
        const { n } = db.prepare('SELECT COUNT(*) AS n FROM items WHERE list_id = ? AND bought_at IS NULL')
          .get(list.id) as Row;
        if (n >= MAX_ITEMS_PER_LIST) throw new ApiError(409, 'limit', 'Die Liste ist voll.');
        db.prepare(
          `INSERT INTO items (name, category, catalog_key, quantity, note, urgent, offer, optional,
           price, repeat_days, offer_shop, offer_until, shop, updated_at,
           id, list_id, added_by, added_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)`,
        ).run(...values, itemId, list.id, session!.userId, nowIso());
      }
      return { added: !current, urgent: !!f.urgent && !current?.urgent };
    });
    const item = publishItem(ctx, list, itemId);
    if (news.added) ctx.notify.added(session!.userId, list, itemId);
    if (news.urgent) ctx.notify.urgent(session!.userId, list, itemId);
    return item;
  }),

  /** Abhaken (bought=true) oder zurück auf die Liste (bought=false). */
  route('POST', '/api/items/:id/bought', (ctx, { params, body, session }) => {
    const { item, list } = requireItem(ctx.db, params[0]!.toLowerCase(), session!.userId);
    const bought = !!flag(body, 'bought', true);
    // Wer zuerst abhakt, bleibt stehen, auch wenn ein zweites Gerät später dasselbe meldet.
    if (bought !== !!item.bought_at) {
      const at = nowIso();
      // Abhaken oder zurücksetzen hebt auch «nicht gefunden» auf.
      ctx.db.prepare(
        `UPDATE items SET bought_by = ?, bought_at = ?, added_at = ?, updated_at = ?, missing_by = NULL, missing_at = NULL
         WHERE id = ?`,
      ).run(bought ? session!.userId : null, bought ? at : null, bought ? item.added_at : at, at, item.id);
    }
    return publishItem(ctx, list, String(item.id));
  }),

  /** «Nicht gefunden»: der Artikel bleibt offen, die anderen erfahren davon. */
  route('POST', '/api/items/:id/missing', (ctx, { params, body, session }) => {
    const { item, list } = requireItem(ctx.db, params[0]!.toLowerCase(), session!.userId);
    const missing = !!flag(body, 'missing', true);
    const changed = !item.bought_at && missing !== !!item.missing_at;
    if (changed) {
      const at = nowIso();
      ctx.db.prepare('UPDATE items SET missing_by = ?, missing_at = ?, updated_at = ? WHERE id = ?')
        .run(missing ? session!.userId : null, missing ? at : null, at, item.id);
    }
    const view = publishItem(ctx, list, String(item.id));
    if (changed && missing) ctx.notify.missing(session!.userId, list, String(item.id));
    return view;
  }),

  /** Was auf dieser Liste gekauft wurde, das Neuste zuerst. */
  route('GET', '/api/lists/:id/history', ({ db }, { params, session }) => {
    const list = requireList(db, params[0]!, session!.userId);
    return {
      items: db.prepare('SELECT * FROM items WHERE list_id = ? AND bought_at IS NOT NULL ORDER BY bought_at DESC LIMIT ?')
        .all(list.id, HISTORY_LIMIT).map(itemView),
    };
  }),

  /** «Ich gehe um …»: höchstens eine Ankündigung pro Person. */
  route('PUT', '/api/plan', (ctx, { body, session }) => {
    const list = requireList(ctx.db, text(body, 'listId', 36), session!.userId);
    if (!list.group_id) throw new ApiError(400, 'invalid', 'Ankündigen geht nur bei Listen einer Gruppe.');
    const at = planTime(body);
    const current = ctx.db.prepare('SELECT list_id, at FROM plans WHERE user_id = ?').get(session!.userId);
    if (current && current.list_id === list.id && current.at === at) return;
    dropPlan(ctx, session!.userId);
    ctx.db.prepare('INSERT INTO plans (user_id, list_id, at) VALUES (?, ?, ?)').run(session!.userId, list.id, at);
    ctx.hub.send(audience(ctx.db, list), { type: 'plan', userId: session!.userId, listId: list.id, at });
    ctx.notify.plan(session!.userId, list, at);
  }),

  route('DELETE', '/api/plan', (ctx, { session }) => dropPlan(ctx, session!.userId)),

  route('DELETE', '/api/items/:id', ({ db, hub }, { params, session }) => {
    const { item, list } = requireItem(db, params[0]!.toLowerCase(), session!.userId);
    db.prepare('DELETE FROM items WHERE id = ?').run(item.id);
    hub.send(audience(db, list), { type: 'item_removed', itemId: item.id, listId: list.id });
  }),

  route('PUT', '/api/shopping', (ctx, { body, session }) => {
    const list = requireList(ctx.db, text(body, 'listId', 36), session!.userId);
    stopShopping(ctx, session!.userId);
    // Wer da ist, geht nicht mehr erst.
    dropPlan(ctx, session!.userId);
    const since = nowIso();
    ctx.db.prepare('INSERT INTO shopping (user_id, list_id, since) VALUES (?, ?, ?)').run(session!.userId, list.id, since);
    ctx.hub.send(audience(ctx.db, list), { type: 'shopping', userId: session!.userId, listId: list.id, since });
    ctx.notify.shopping(session!.userId, list);
  }),

  route('DELETE', '/api/shopping', (ctx, { session }) => {
    const current = ctx.db.prepare(
      'SELECT l.*, s.since FROM shopping s JOIN lists l ON l.id = s.list_id WHERE s.user_id = ?',
    ).get(session!.userId);
    stopShopping(ctx, session!.userId);
    if (current) ctx.notify.done(session!.userId, current, String(current.since));
  }),

  /** Was dieses Gerät für Benachrichtigungen braucht und was es gewählt hat. */
  route('GET', '/api/push', ({ db, notify }, { session }) => {
    const row = db.prepare('SELECT * FROM push WHERE device_id = ?').get(session!.deviceId);
    return {
      firebase: notify.push.firebase,
      vapidKey: notify.push.vapidKey,
      kinds: row ? Object.fromEntries(KINDS.map((k) => [k, !!row[k]])) : null,
    };
  }),

  /** Anmelden oder Auswahl ändern: kind «fcm» mit token, «web» mit endpoint, p256dh und auth. */
  route('PUT', '/api/push', ({ db }, { body, session }) => {
    const kind = text(body, 'kind', 3);
    let target: string;
    if (kind === 'fcm') target = text(body, 'token', 4096);
    else if (kind === 'web') {
      const sub = { endpoint: text(body, 'endpoint', 1000), p256dh: text(body, 'p256dh', 100), auth: text(body, 'auth', 50) };
      if (!allowedEndpoint(sub.endpoint)) throw new ApiError(400, 'invalid', 'Unbekannter Push-Dienst.');
      if (!/^B[A-Za-z0-9_-]{86}$/.test(sub.p256dh) || !/^[A-Za-z0-9_-]{22}$/.test(sub.auth)) {
        throw new ApiError(400, 'invalid', 'Ungültiger Schlüssel.');
      }
      target = JSON.stringify(sub);
    } else throw new ApiError(400, 'invalid', 'Unbekannte Art.');
    const defaults: Record<string, boolean> = { shopping: true, urgent: true, added: false, done: false, missing: true };
    const values = KINDS.map((k) => flag(body, k, defaults[k]!));
    transaction(db, () => {
      // Dieselbe Adresse gehört nur dem Gerät, das sie zuletzt gemeldet hat.
      db.prepare('DELETE FROM push WHERE device_id = ? OR target = ?').run(session!.deviceId, target);
      db.prepare(
        `INSERT INTO push (device_id, kind, target, ${KINDS.join(', ')}, updated_at)
         VALUES (?, ?, ?, ${KINDS.map(() => '?').join(', ')}, ?)`,
      ).run(session!.deviceId, kind, target, ...values, nowIso());
    });
  }),

  route('DELETE', '/api/push', ({ db }, { session }) => {
    db.prepare('DELETE FROM push WHERE device_id = ?').run(session!.deviceId);
  }),
];
