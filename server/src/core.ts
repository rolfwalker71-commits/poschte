import { createHash, randomBytes, randomUUID } from 'node:crypto';
import type { DatabaseSync } from 'node:sqlite';
import QRCode from 'qrcode';

export const INVITE_HOURS = 24;
export type InviteType = 'new' | 'group' | 'device';

export class ApiError extends Error {
  status: number;
  code: string;
  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export const newId = (): string => randomUUID();
export const newSecret = (bytes: number): string => randomBytes(bytes).toString('base64url');
export const hashSecret = (secret: string): string => createHash('sha256').update(secret).digest('hex');
export const nowIso = (): string => new Date().toISOString();

/** Der Code steht nur als Hash in der Datenbank. */
export function createInvite(
  db: DatabaseSync,
  type: InviteType,
  refs: { groupId?: string; userId?: string; createdBy?: string } = {},
): { code: string; expiresAt: string } {
  const code = newSecret(16);
  const expiresAt = new Date(Date.now() + INVITE_HOURS * 3_600_000).toISOString();
  db.prepare(
    'INSERT INTO invites (code_hash, type, group_id, user_id, created_by, expires_at) VALUES (?, ?, ?, ?, ?, ?)',
  ).run(hashSecret(code), type, refs.groupId ?? null, refs.userId ?? null, refs.createdBy ?? null, expiresAt);
  return { code, expiresAt };
}

/** Der Code steht hinter «#», damit er nie in Server- oder Proxy-Logs landet. */
export const inviteLink = (publicUrl: string, code: string): string => `${publicUrl}/join#${code}`;

/** Der QR-Code als SVG-Pfad (ein Quadrat je Modul), damit die Web-App keinen Erzeuger braucht. */
export function qrPath(text: string): { size: number; path: string } {
  const { size, data } = QRCode.create(text, { errorCorrectionLevel: 'M' }).modules;
  let path = '';
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) if (data[y * size + x]) path += `M${x} ${y}h1v1h-1z`;
  }
  return { size, path };
}

/**
 * Selbst erfasste Artikel (ohne Katalogbild), häufigste zuerst, damit man dafür Bilder zeichnen kann.
 * Private Listen bleiben aussen vor.
 */
export function itemsWithoutPicture(db: DatabaseSync): { name: string; category: string; count: number }[] {
  const found = new Map<string, { name: string; category: string; count: number }>();
  const rows = db.prepare(
    `SELECT i.name, i.category FROM items i JOIN lists l ON l.id = i.list_id
     WHERE i.catalog_key = '' AND l.group_id IS NOT NULL ORDER BY i.added_at`,
  ).all();
  for (const row of rows) {
    const key = String(row.name).toLocaleLowerCase('de-CH');
    const entry = found.get(key) ?? { name: String(row.name), category: String(row.category), count: 0 };
    entry.count++;
    found.set(key, entry);
  }
  return [...found.values()].sort((a, b) => b.count - a.count || a.name.localeCompare(b.name, 'de-CH'));
}

/** dd.mm.yyyy hh:mm in Schweizer Zeit. */
export function formatDateTime(iso: string): string {
  return new Intl.DateTimeFormat('de-CH', {
    timeZone: 'Europe/Zurich',
    day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
  }).format(new Date(iso)).replace(',', '');
}
