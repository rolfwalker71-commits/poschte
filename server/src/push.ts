// Zustellung der Benachrichtigungen: Firebase (Android) und Web Push (Web-App), ohne Zusatzpakete.
import {
  createCipheriv, createECDH, createPrivateKey, generateKeyPairSync, hkdfSync, randomBytes, sign, type KeyObject,
} from 'node:crypto';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { DatabaseSync } from 'node:sqlite';

export interface Message {
  type: 'shopping' | 'urgent' | 'added' | 'done' | 'missing';
  title: string;
  body: string;
  /** Name der Gruppe, Liste und auslösende Person, damit die App Bild und Ziel kennt. */
  group: string;
  listId: string;
  avatar: string;
  actor: string;
  /** Eine neue Meldung mit gleichem Kennzeichen ersetzt die alte. */
  tag: string;
}

export interface Target { kind: 'fcm' | 'web'; target: string }
/** 'gone': Die Adresse gilt nicht mehr und wird gelöscht. */
export type Send = (to: Target, message: Message) => Promise<'ok' | 'gone'>;

/** Was die Android-App braucht, um sich bei Firebase anzumelden. Nichts davon ist geheim. */
export interface FirebaseClient { projectId: string; appId: string; apiKey: string; senderId: string }

export interface Push {
  firebase: FirebaseClient | null;
  /** Öffentlicher Schlüssel, mit dem sich Browser für Web Push anmelden. */
  vapidKey: string;
  send: Send;
}

const ANDROID_PACKAGE = 'ch.rolfwalker.poschte';
const b64 = (data: Buffer | string) => Buffer.from(data).toString('base64url');

function jwt(header: object, claims: object, key: KeyObject, ec: boolean) {
  const data = `${b64(JSON.stringify(header))}.${b64(JSON.stringify(claims))}`;
  const signature = sign('sha256', Buffer.from(data), ec ? { key, dsaEncoding: 'ieee-p1363' } : key);
  return `${data}.${b64(signature)}`;
}

// ---------- Web Push (RFC 8030, 8291, 8292) ----------

/** Nur die bekannten Push-Dienste: die Adresse kommt vom Gerät und der Server ruft sie auf. */
export function allowedEndpoint(endpoint: string): boolean {
  try {
    const url = new URL(endpoint);
    return url.protocol === 'https:' && !url.username && !url.password && !url.port
      && /(^|\.)(push\.apple\.com|fcm\.googleapis\.com|push\.services\.mozilla\.com|notify\.windows\.com)$/.test(url.hostname);
  } catch {
    return false;
  }
}

/** Verschlüsselt für genau diesen Browser (aes128gcm). */
export function encrypt(payload: Buffer, p256dh: string, auth: string): Buffer {
  const receiver = Buffer.from(p256dh, 'base64url');
  const ecdh = createECDH('prime256v1');
  const sender = ecdh.generateKeys();
  const keyInfo = Buffer.concat([Buffer.from('WebPush: info\0'), receiver, sender]);
  const ikm = Buffer.from(hkdfSync('sha256', ecdh.computeSecret(receiver), Buffer.from(auth, 'base64url'), keyInfo, 32));
  const salt = randomBytes(16);
  const key = Buffer.from(hkdfSync('sha256', ikm, salt, 'Content-Encoding: aes128gcm\0', 16));
  const nonce = Buffer.from(hkdfSync('sha256', ikm, salt, 'Content-Encoding: nonce\0', 12));
  const cipher = createCipheriv('aes-128-gcm', key, nonce);
  // 2 kennzeichnet den letzten (hier einzigen) Datensatz.
  const sealed = Buffer.concat([cipher.update(Buffer.concat([payload, Buffer.from([2])])), cipher.final(), cipher.getAuthTag()]);
  const header = Buffer.alloc(21);
  salt.copy(header);
  header.writeUInt32BE(4096, 16);
  header.writeUInt8(sender.length, 20);
  return Buffer.concat([header, sender, sealed]);
}

/** Der Schlüssel des Servers für Web Push entsteht beim ersten Start und bleibt in der Datenbank. */
function vapid(db: DatabaseSync) {
  const read = () => db.prepare("SELECT value FROM settings WHERE key = 'vapid'").get()?.value as string | undefined;
  let stored = read();
  if (!stored) {
    const { privateKey } = generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
    db.prepare("INSERT OR IGNORE INTO settings (key, value) VALUES ('vapid', ?)")
      .run(privateKey.export({ type: 'pkcs8', format: 'pem' }) as string);
    stored = read()!;
  }
  const key = createPrivateKey(stored);
  const jwk = key.export({ format: 'jwk' });
  const point = Buffer.concat([Buffer.from([4]), Buffer.from(jwk.x!, 'base64url'), Buffer.from(jwk.y!, 'base64url')]);
  return { key, publicKey: b64(point) };
}

// ---------- Firebase ----------

interface ServiceAccount { project_id: string; client_email: string; private_key: string; token_uri?: string }

/** Liest die beiden Dateien aus der Firebase-Konsole; fehlt eine, bleibt Android ohne Meldungen. */
export function loadFirebase(folder: string): { account: ServiceAccount; client: FirebaseClient } | null {
  const accountFile = join(folder, 'firebase-service-account.json');
  const appFile = join(folder, 'google-services.json');
  if (!existsSync(accountFile) && !existsSync(appFile)) return null;
  try {
    const account = JSON.parse(readFileSync(accountFile, 'utf8')) as ServiceAccount;
    const app = JSON.parse(readFileSync(appFile, 'utf8'));
    const client = app.client.find((c: any) => c.client_info.android_client_info?.package_name === ANDROID_PACKAGE);
    if (!client) throw new Error(`google-services.json kennt die App ${ANDROID_PACKAGE} nicht`);
    if (app.project_info.project_id !== account.project_id) throw new Error('die Dateien gehören zu verschiedenen Projekten');
    if (!account.private_key || !account.client_email) throw new Error('im Dienstkonto fehlt der Schlüssel');
    return {
      account,
      client: {
        projectId: account.project_id,
        appId: client.client_info.mobilesdk_app_id,
        apiKey: client.api_key[0].current_key,
        senderId: app.project_info.project_number,
      },
    };
  } catch (error) {
    console.error(`Firebase nicht eingerichtet: ${(error as Error).message}`);
    return null;
  }
}

function firebaseSender(account: ServiceAccount) {
  const key = createPrivateKey(account.private_key);
  const tokenUri = account.token_uri ?? 'https://oauth2.googleapis.com/token';
  let access: { token: string; until: number } | null = null;

  async function accessToken() {
    if (access && access.until > Date.now()) return access.token;
    const now = Math.floor(Date.now() / 1000);
    const assertion = jwt({ alg: 'RS256', typ: 'JWT' }, {
      iss: account.client_email, aud: tokenUri, iat: now, exp: now + 3600,
      scope: 'https://www.googleapis.com/auth/firebase.messaging',
    }, key, false);
    const response = await fetch(tokenUri, {
      method: 'POST',
      body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion }),
      signal: AbortSignal.timeout(10_000),
    });
    if (!response.ok) throw new Error(`Firebase-Anmeldung abgelehnt (${response.status})`);
    const data = await response.json() as { access_token: string; expires_in: number };
    access = { token: data.access_token, until: Date.now() + (data.expires_in - 60) * 1000 };
    return access.token;
  }

  return async (token: string, message: Message): Promise<'ok' | 'gone'> => {
    const response = await fetch(`https://fcm.googleapis.com/v1/projects/${account.project_id}/messages:send`, {
      method: 'POST',
      headers: { authorization: `Bearer ${await accessToken()}`, 'content-type': 'application/json' },
      // Nur Daten: so zeichnet die App die Meldung selbst, auch wenn sie geschlossen ist.
      body: JSON.stringify({ message: { token, data: { ...message }, android: { priority: 'HIGH', ttl: '3600s' } } }),
      signal: AbortSignal.timeout(10_000),
    });
    if (response.ok) return 'ok';
    const reason = await response.text();
    if (response.status === 404 || reason.includes('UNREGISTERED')) return 'gone';
    throw new Error(`Firebase ${response.status}`);
  };
}

export function createPush(db: DatabaseSync, publicUrl: string, firebaseFolder: string | null): Push {
  const keys = vapid(db);
  const firebase = firebaseFolder ? loadFirebase(firebaseFolder) : null;
  const toFirebase = firebase ? firebaseSender(firebase.account) : null;

  async function toBrowser(subscription: string, message: Message): Promise<'ok' | 'gone'> {
    const { endpoint, p256dh, auth } = JSON.parse(subscription);
    if (!allowedEndpoint(endpoint)) return 'gone';
    const token = jwt({ typ: 'JWT', alg: 'ES256' }, {
      aud: new URL(endpoint).origin,
      exp: Math.floor(Date.now() / 1000) + 12 * 3600,
      sub: publicUrl,
    }, keys.key, true);
    const response = await fetch(endpoint, {
      method: 'POST',
      headers: {
        authorization: `vapid t=${token}, k=${keys.publicKey}`,
        'content-encoding': 'aes128gcm',
        'content-type': 'application/octet-stream',
        ttl: '3600',
        urgency: 'high',
      },
      body: new Uint8Array(encrypt(Buffer.from(JSON.stringify(message)), p256dh, auth)),
      redirect: 'error',
      signal: AbortSignal.timeout(10_000),
    });
    if (response.ok) return 'ok';
    if (response.status === 404 || response.status === 410) return 'gone';
    throw new Error(`Web Push ${response.status}`);
  }

  return {
    firebase: firebase?.client ?? null,
    vapidKey: keys.publicKey,
    send: async (to, message) => {
      if (to.kind === 'web') return toBrowser(to.target, message);
      return toFirebase ? toFirebase(to.target, message) : 'ok';
    },
  };
}
