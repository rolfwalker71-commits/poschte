import assert from 'node:assert/strict';
import { createDecipheriv, createECDH, hkdfSync, randomBytes, randomUUID } from 'node:crypto';
import type { AddressInfo } from 'node:net';
import { after, before, beforeEach, describe, it } from 'node:test';
import { createInvite } from '../src/core.ts';
import { openDatabase } from '../src/db.ts';
import { when } from '../src/notify.ts';
import { allowedEndpoint, createPush, encrypt, type Message, type Push, type Target } from '../src/push.ts';
import { createApp } from '../src/server.ts';

const sent: { to: Target; message: Message }[] = [];
const gone = new Set<string>();
const push: Push = {
  firebase: { projectId: 'p', appId: 'a', apiKey: 'k', senderId: '1' },
  vapidKey: 'v',
  send: async (to, message) => {
    if (gone.has(to.target)) return 'gone';
    sent.push({ to, message });
    return 'ok';
  },
};
const db = openDatabase(':memory:');
const app = createApp({ db, publicUrl: 'https://example.test', trustProxy: true, push, quietMs: 60_000 });
let base = '';
let ip = 0;

before(async () => {
  await new Promise<void>((resolve) => app.server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${(app.server.address() as AddressInfo).port}`;
});
after(async () => {
  await app.close();
  db.close();
});
beforeEach(async () => {
  await app.notify.flush();
  sent.length = 0;
});

async function call(method: string, path: string, token?: string | null, body?: object) {
  const response = await fetch(base + path, {
    method,
    headers: { ...(token ? { authorization: `Bearer ${token}` } : {}), 'x-forwarded-for': `10.1.0.${++ip % 250}` },
    body: body ? JSON.stringify(body) : undefined,
  });
  const raw = await response.text();
  return { status: response.status, data: raw ? JSON.parse(raw) : null };
}

const redeem = async (code: string, name: string) =>
  (await call('POST', '/api/invites/redeem', null, { code, name, deviceName: 'Testgerät' })).data;

/** Eine Gruppe mit zwei Personen, die beide ihr Handy angemeldet haben. */
async function pair(kinds: object = {}) {
  const anna = await redeem(createInvite(db, 'new').code, 'Anna');
  const invite = (await call('POST', `/api/groups/${anna.groupId}/invites`, anna.token)).data;
  const ben = await redeem(invite.code, 'Ben');
  const listId = (await call('GET', '/api/sync', anna.token)).data.lists[0].id as string;
  for (const [who, token] of [[anna, `anna-${listId}`], [ben, `ben-${listId}`]] as const) {
    assert.equal((await call('PUT', '/api/push', who.token, { kind: 'fcm', token, ...kinds })).status, 204);
  }
  const put = (who: { token: string }, name: string, more: object = {}, id = randomUUID()) =>
    call('PUT', `/api/lists/${listId}/items/${id}`, who.token, { name, ...more }).then(() => id);
  return { anna, ben, listId, put, ben_: `ben-${listId}`, anna_: `anna-${listId}` };
}

async function delivered() {
  await app.notify.flush();
  return sent.map((s) => [s.to.target, s.message.title, s.message.body]);
}

describe('Benachrichtigungen', () => {
  it('meldet «am Poschte» nur den anderen und nicht mehrmals nacheinander', async () => {
    const p = await pair();
    await call('PUT', '/api/shopping', p.anna.token, { listId: p.listId });
    await call('DELETE', '/api/shopping', p.anna.token);
    await call('PUT', '/api/shopping', p.anna.token, { listId: p.listId });
    assert.deepEqual(await delivered(), [[p.ben_, 'Anna ist am Poschte', 'Einkauf. Fehlt noch etwas?']]);
    assert.equal(sent[0]!.message.group, 'Familie');
  });

  it('meldet Dringendes sofort und nur, wenn es neu dringend wird', async () => {
    const p = await pair();
    const id = await p.put(p.ben, 'Milch', { quantity: '2 l', urgent: true });
    await p.put(p.ben, 'Milch', { quantity: '3 l', urgent: true }, id);
    assert.deepEqual(await delivered(), [[p.anna_, 'Dringend: Milch, 2 l', 'Von Ben auf «Einkauf» gesetzt']]);
  });

  it('sammelt neue Artikel zu einer Meldung und lässt Erledigtes und Dringendes weg', async () => {
    const p = await pair({ added: true });
    await p.put(p.anna, 'Brot');
    await p.put(p.anna, 'Zopf');
    const done = await p.put(p.anna, 'Butter');
    await call('POST', `/api/items/${done}/bought`, p.anna.token, { bought: true });
    await p.put(p.anna, 'Hefe', { urgent: true });
    assert.deepEqual(await delivered(), [
      [p.ben_, 'Dringend: Hefe', 'Von Anna auf «Einkauf» gesetzt'],
      [p.ben_, '2 neue Artikel auf «Einkauf»', 'Anna: Brot, Zopf'],
    ]);
  });

  it('meldet den erledigten Einkauf mit Zahlen, ohne Kauf aber nichts', async () => {
    const p = await pair({ shopping: false, done: true });
    await call('PUT', '/api/shopping', p.anna.token, { listId: p.listId });
    await call('DELETE', '/api/shopping', p.anna.token);
    assert.deepEqual(await delivered(), []);
    const a = await p.put(p.anna, 'Brot');
    await p.put(p.anna, 'Zopf');
    await call('PUT', '/api/shopping', p.anna.token, { listId: p.listId });
    await call('POST', `/api/items/${a}/bought`, p.anna.token, { bought: true });
    await call('DELETE', '/api/shopping', p.anna.token);
    assert.deepEqual(await delivered(), [[p.ben_, 'Einkauf erledigt', 'Anna: 1 gekauft, 1 noch offen']]);
  });

  it('meldet «nicht gefunden» einmal und lässt den Artikel offen, bis er gekauft ist', async () => {
    const p = await pair();
    const id = await p.put(p.anna, 'Milch', { quantity: '2 l' });
    const marked = await call('POST', `/api/items/${id}/missing`, p.ben.token, { missing: true });
    await call('POST', `/api/items/${id}/missing`, p.ben.token, { missing: true });
    assert.equal(marked.data.missingBy, p.ben.userId);
    assert.equal(marked.data.boughtAt, null);
    assert.deepEqual(await delivered(), [[p.anna_, 'Nicht gefunden: Milch, 2 l', 'Ben hat das nicht bekommen («Einkauf»)']]);
    const bought = (await call('POST', `/api/items/${id}/bought`, p.anna.token, { bought: true })).data;
    assert.equal(bought.missingAt, null);
    assert.equal((await call('POST', `/api/items/${id}/missing`, p.ben.token, { missing: true })).data.missingAt, null);

    const stranger = await redeem(createInvite(db, 'new').code, 'Fremd');
    assert.equal((await call('POST', `/api/items/${id}/missing`, stranger.token, { missing: true })).status, 404);
    assert.equal((await call('GET', `/api/lists/${p.listId}/history`, stranger.token)).status, 404);
    const history = (await call('GET', `/api/lists/${p.listId}/history`, p.ben.token)).data.items;
    assert.deepEqual(history.map((i: any) => [i.name, i.boughtBy]), [['Milch', p.anna.userId]]);
    assert.equal((await call('PUT', '/api/plan', stranger.token, { listId: p.listId, at: new Date().toISOString() })).status, 404);
  });

  it('kündigt den Einkauf an, merkt ihn sich und vergisst ihn beim Ankommen', async () => {
    const p = await pair();
    const at = new Date(Date.now() + 60_000).toISOString();
    assert.equal((await call('PUT', '/api/plan', p.anna.token, { listId: p.listId, at })).status, 204);
    await call('PUT', '/api/plan', p.anna.token, { listId: p.listId, at });
    const [first, ...more] = await delivered();
    assert.deepEqual(more, []);
    assert.equal(first![0], p.ben_);
    assert.match(String(first![1]), /^Anna geht (morgen )?um \d\d:\d\d poschte$/);
    const plans = async () => (await call('GET', '/api/sync', p.ben.token)).data.plans;
    assert.deepEqual(await plans(), [{ userId: p.anna.userId, listId: p.listId, at }]);
    await call('PUT', '/api/shopping', p.anna.token, { listId: p.listId });
    assert.deepEqual(await plans(), []);

    for (const bad of ['gestern', new Date(Date.now() - 3_600_000).toISOString(), new Date(Date.now() + 48 * 3_600_000).toISOString()]) {
      assert.equal((await call('PUT', '/api/plan', p.anna.token, { listId: p.listId, at: bad })).status, 400, bad);
    }
    const own = (await call('POST', '/api/lists', p.anna.token, { name: 'Geschenk' })).data;
    assert.equal((await call('PUT', '/api/plan', p.anna.token, { listId: own.id, at })).status, 400);

    await call('PUT', '/api/plan', p.ben.token, { listId: p.listId, at });
    await call('DELETE', `/api/groups/${p.anna.groupId}/members/${p.ben.userId}`, p.anna.token);
    assert.deepEqual((await call('GET', '/api/sync', p.anna.token)).data.plans, []);
  });

  it('nennt Zeiten in Meldungen in Schweizer Zeit', () => {
    const now = new Date('2026-12-05T10:00:00Z');
    assert.equal(when('2026-12-05T16:30:00Z', now), 'um 17:30');
    assert.equal(when('2026-12-06T07:00:00Z', now), 'morgen um 08:00');
  });

  it('hält sich an die Auswahl und meldet Ausgetretenen und Privates nichts', async () => {
    const p = await pair({ urgent: false });
    await p.put(p.anna, 'Milch', { urgent: true });
    assert.deepEqual(await delivered(), []);

    await call('PUT', '/api/push', p.ben.token, { kind: 'fcm', token: p.ben_ });
    const own = (await call('POST', '/api/lists', p.anna.token, { name: 'Geschenk' })).data;
    await call('PUT', `/api/lists/${own.id}/items/${randomUUID()}`, p.anna.token, { name: 'Ring', urgent: true });
    await call('DELETE', `/api/groups/${p.anna.groupId}/members/${p.ben.userId}`, p.anna.token);
    await p.put(p.anna, 'Mehl', { urgent: true });
    assert.deepEqual(await delivered(), []);
  });

  it('vergisst Adressen, die nicht mehr gelten, und die abgemeldeter Geräte', async () => {
    const p = await pair();
    const rows = () => db.prepare('SELECT COUNT(*) AS n FROM push WHERE target IN (?, ?)').get(p.anna_, p.ben_)!.n;
    gone.add(p.ben_);
    await p.put(p.anna, 'Milch', { urgent: true });
    await app.notify.flush();
    assert.equal(rows(), 1);
    await call('DELETE', '/api/push', p.anna.token);
    assert.equal(rows(), 0);
  });

  it('nimmt Anmeldungen nur angemeldet und nur für bekannte Push-Dienste an', async () => {
    assert.equal((await call('GET', '/api/push')).status, 401);
    assert.equal((await call('PUT', '/api/push', null, { kind: 'fcm', token: 'x' })).status, 401);
    const p = await pair();
    const web = { kind: 'web', p256dh: `B${'a'.repeat(86)}`, auth: 'a'.repeat(22) };
    assert.equal((await call('PUT', '/api/push', p.anna.token, { ...web, endpoint: 'https://192.168.1.1/x' })).status, 400);
    assert.equal((await call('PUT', '/api/push', p.anna.token, { ...web, endpoint: 'https://web.push.apple.com/x' })).status, 204);
    const state = (await call('GET', '/api/push', p.anna.token)).data;
    assert.deepEqual(state.kinds, { shopping: true, urgent: true, added: false, done: false, missing: true });
    assert.equal(state.firebase.projectId, 'p');
    for (const bad of ['http://web.push.apple.com/x', 'https://push.apple.com.evil.example/x', 'https://a@fcm.googleapis.com/x']) {
      assert.equal(allowedEndpoint(bad), false, bad);
    }
  });

  it('verschlüsselt Web Push so, dass der Empfänger es lesen kann', () => {
    const receiver = createECDH('prime256v1');
    const publicKey = receiver.generateKeys();
    const auth = randomBytes(16);
    const body = encrypt(Buffer.from('Grüezi'), publicKey.toString('base64url'), auth.toString('base64url'));
    const salt = body.subarray(0, 16);
    const sender = body.subarray(21, 21 + body[20]!);
    const info = Buffer.concat([Buffer.from('WebPush: info\0'), publicKey, sender]);
    const ikm = Buffer.from(hkdfSync('sha256', receiver.computeSecret(sender), auth, info, 32));
    const key = Buffer.from(hkdfSync('sha256', ikm, salt, 'Content-Encoding: aes128gcm\0', 16));
    const nonce = Buffer.from(hkdfSync('sha256', ikm, salt, 'Content-Encoding: nonce\0', 12));
    const sealed = body.subarray(21 + sender.length);
    const decipher = createDecipheriv('aes-128-gcm', key, nonce);
    decipher.setAuthTag(sealed.subarray(-16));
    const plain = Buffer.concat([decipher.update(sealed.subarray(0, -16)), decipher.final()]);
    assert.equal(plain.subarray(0, -1).toString(), 'Grüezi');
    assert.equal(plain.at(-1), 2);
  });

  it('behält den Web-Push-Schlüssel und braucht kein Firebase', () => {
    const own = openDatabase(':memory:');
    const first = createPush(own, 'https://example.test', '/gibt/es/nicht');
    assert.equal(first.firebase, null);
    assert.equal(createPush(own, 'https://example.test', null).vapidKey, first.vapidKey);
    assert.match(first.vapidKey, /^B[A-Za-z0-9_-]{86}$/);
    own.close();
  });
});
