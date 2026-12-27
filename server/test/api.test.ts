import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import type { AddressInfo } from 'node:net';
import { after, before, describe, it } from 'node:test';
import { WebSocket } from 'ws';
import { createInvite, formatDateTime, itemsWithoutPicture } from '../src/core.ts';
import { openDatabase } from '../src/db.ts';
import { reopenDue } from '../src/api.ts';
import { createApp } from '../src/server.ts';

const db = openDatabase(':memory:');
const app = createApp({ db, publicUrl: 'https://example.test', trustProxy: true });
let base = '';
let ip = 0;

before(async () => {
  await new Promise<void>((resolve) => app.server.listen(0, '127.0.0.1', resolve));
  base = `127.0.0.1:${(app.server.address() as AddressInfo).port}`;
});
after(async () => {
  await app.close();
  db.close();
});

async function call(method: string, path: string, token?: string | null, body?: object, from?: string) {
  const response = await fetch(`http://${base}${path}`, {
    method,
    headers: {
      ...(token ? { authorization: `Bearer ${token}` } : {}),
      // Jede Anfrage von einer eigenen Adresse, damit die Bremse die Tests nicht stört.
      'x-forwarded-for': from ?? `10.0.${Math.floor(++ip / 250)}.${ip % 250}`,
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const raw = await response.text();
  return { status: response.status, data: raw && raw.startsWith('{') ? JSON.parse(raw) : raw };
}

const redeem = (code: string, name: string, token?: string) =>
  call('POST', '/api/invites/redeem', token, { code, name, deviceName: 'Testgerät' });

async function household(name: string) {
  const { data } = await redeem(createInvite(db, 'new').code, name);
  const sync = (await call('GET', '/api/sync', data.token)).data;
  return { ...data, listId: sync.lists[0].id as string };
}

async function member(owner: { token: string; groupId: string }, name: string) {
  const invite = (await call('POST', `/api/groups/${owner.groupId}/invites`, owner.token)).data;
  return (await redeem(invite.code, name)).data;
}

/** Sammelt Echtzeit-Ereignisse eines Geräts. */
async function listen(token: string) {
  const events: any[] = [];
  const ws = new WebSocket(`ws://${base}/api/ws`, { headers: { authorization: `Bearer ${token}` } });
  ws.on('message', (data) => events.push(JSON.parse(String(data))));
  const closed = new Promise<number>((resolve) => ws.on('close', resolve));
  await until(() => events.some((e) => e.type === 'ready'));
  return { events, ws, closed };
}

async function until(condition: () => boolean) {
  for (let i = 0; i < 200; i++) {
    if (condition()) return;
    await new Promise((resolve) => setTimeout(resolve, 10));
  }
  assert.fail('Ereignis blieb aus');
}

describe('Anmeldung', () => {
  it('verlangt eine Anmeldung und kennt Fantasie-Adressen nicht', async () => {
    assert.equal((await call('GET', '/api/health')).status, 200);
    assert.equal((await call('GET', '/api/sync')).status, 401);
    assert.equal((await call('GET', '/api/sync', 'x'.repeat(43))).status, 401);
    assert.equal((await call('GET', '/gibt-es-nicht')).status, 404);
    assert.equal((await call('GET', '/join')).status, 200);
  });

  it('löst jede Einladung nur einmal ein', async () => {
    const { code } = createInvite(db, 'new');
    const preview = await call('POST', '/api/invites/preview', null, { code });
    assert.equal(preview.data.type, 'new');
    assert.equal((await redeem(code, 'Anna')).status, 200);
    assert.equal((await redeem(code, 'Eve')).status, 410);
  });

  it('lehnt abgelaufene und erfundene Codes ab', async () => {
    const { code } = createInvite(db, 'new');
    db.prepare("UPDATE invites SET expires_at = '2000-01-01T00:00:00.000Z' WHERE used_at IS NULL").run();
    assert.equal((await redeem(code, 'Anna')).status, 410);
    assert.equal((await redeem('erfunden', 'Anna')).status, 410);
  });

  it('verbraucht die Einladung nicht, wenn der Name fehlt', async () => {
    const { code } = createInvite(db, 'new');
    assert.equal((await redeem(code, '  ')).status, 400);
    assert.equal((await redeem(code, 'Anna')).status, 200);
  });

  it('bremst viele Versuche von derselben Adresse', async () => {
    const statuses = [];
    for (let i = 0; i < 31; i++) {
      statuses.push((await call('POST', '/api/invites/preview', null, { code: 'x' }, '192.0.2.1')).status);
    }
    assert.equal(statuses[29], 410);
    assert.equal(statuses[30], 429);
  });

  it('meldet ein zweites Gerät derselben Person an und sperrt es wieder', async () => {
    const anna = await household('Anna');
    const invite = (await call('POST', '/api/devices/invite', anna.token)).data;
    assert.match(invite.link, /^https:\/\/example\.test\/join#/);
    const second = (await redeem(invite.code, 'egal')).data;
    assert.equal(second.userId, anna.userId);
    const socket = await listen(second.token);
    assert.equal((await call('DELETE', `/api/devices/${second.deviceId}`, anna.token)).status, 204);
    assert.equal(await socket.closed, 4001);
    assert.equal((await call('GET', '/api/sync', second.token)).status, 401);
  });
});

describe('Profil', () => {
  it('speichert den Avatar, zeigt ihn der Gruppe und lehnt Unbekanntes ab', async () => {
    const anna = await household('Anna');
    const ben = await member(anna, 'Ben');
    const socket = await listen(ben.token);

    const changed = await call('PATCH', '/api/me', anna.token, { avatar: 'f3' });
    assert.deepEqual(changed.data, { id: anna.userId, name: 'Anna', avatar: 'f3' });
    await until(() => socket.events.some((e) => e.type === 'group'
      && e.group.members.some((m: any) => m.id === anna.userId && m.avatar === 'f3')));

    // Ein neuer Name lässt den Avatar stehen.
    assert.equal((await call('PATCH', '/api/me', anna.token, { name: 'Anne' })).data.avatar, 'f3');
    assert.equal((await call('PATCH', '/api/me', anna.token, { avatar: 'x9' })).status, 400);
    assert.equal((await call('PATCH', '/api/me', anna.token, { avatar: '' })).data.avatar, '');
    socket.ws.close();
  });
});

describe('Artikel ohne Bild', () => {
  it('listet selbst erfasste aus Gruppenlisten, ohne private', async () => {
    const anna = await household('Anna');
    const hidden = (await call('POST', '/api/lists', anna.token, { name: 'Geheim' })).data;
    const put = (list: string, body: object) => call('PUT', `/api/lists/${list}/items/${randomUUID()}`, anna.token, body);
    await put(anna.listId, { name: 'Sauerteigstarter', category: 'Andere' });
    await put(anna.listId, { name: 'sauerteigstarter', category: 'Andere' });
    await put(anna.listId, { name: 'Milch', catalogKey: 'milch' });
    await put(hidden.id, { name: 'Überraschung' });

    const found = itemsWithoutPicture(db);
    assert.deepEqual(found.find((i) => i.name === 'Sauerteigstarter'), { name: 'Sauerteigstarter', category: 'Andere', count: 2 });
    assert.ok(!found.some((i) => i.name === 'Milch' || i.name === 'Überraschung'));
  });
});

describe('Trennung der Haushalte', () => {
  it('zeigt und ändert nichts Fremdes', async () => {
    const anna = await household('Anna');
    const eve = await household('Eve');
    const itemId = randomUUID();
    await call('PUT', `/api/lists/${anna.listId}/items/${itemId}`, anna.token, { name: 'Rüebli' });

    const seen = JSON.stringify((await call('GET', '/api/sync', eve.token)).data);
    assert.ok(!seen.includes(anna.listId) && !seen.includes(itemId) && !seen.includes('Anna'));

    const attempts: [string, string, object?][] = [
      ['PUT', `/api/lists/${anna.listId}/items/${randomUUID()}`, { name: 'Spam' }],
      ['PUT', `/api/lists/${eve.listId}/items/${itemId}`, { name: 'Kapern' }],
      ['POST', `/api/items/${itemId}/bought`, { bought: true }],
      ['DELETE', `/api/items/${itemId}`],
      ['PATCH', `/api/lists/${anna.listId}`, { name: 'x' }],
      ['DELETE', `/api/lists/${anna.listId}`],
      ['POST', '/api/lists', { name: 'x', groupId: anna.groupId }],
      ['PUT', '/api/shopping', { listId: anna.listId }],
      ['PATCH', `/api/groups/${anna.groupId}`, { name: 'x' }],
      ['DELETE', `/api/groups/${anna.groupId}`],
      ['POST', `/api/groups/${anna.groupId}/invites`],
      ['DELETE', `/api/groups/${anna.groupId}/members/${anna.userId}`],
      ['DELETE', `/api/devices/${anna.deviceId}`],
    ];
    for (const [method, path, body] of attempts) {
      assert.equal((await call(method, path, eve.token, body)).status, 404, `${method} ${path}`);
    }
  });

  it('hält private Listen auch vor der eigenen Gruppe verborgen', async () => {
    const anna = await household('Anna');
    const ben = await member(anna, 'Ben');
    const secret = (await call('POST', '/api/lists', anna.token, { name: 'Geschenke' })).data;
    assert.equal(secret.private, true);
    const seen = (await call('GET', '/api/sync', ben.token)).data;
    assert.ok(!seen.lists.some((l: any) => l.id === secret.id));
    assert.equal((await call('DELETE', `/api/lists/${secret.id}`, ben.token)).status, 404);
  });
});

describe('Gruppen', () => {
  it('lässt eine angemeldete Person einer zweiten Gruppe beitreten', async () => {
    const anna = await household('Anna');
    const ben = await household('Ben');
    const invite = (await call('POST', `/api/groups/${anna.groupId}/invites`, anna.token)).data;
    const joined = await redeem(invite.code, 'egal', ben.token);
    assert.equal(joined.data.userId, ben.userId);
    assert.equal(joined.data.token, null);
    assert.equal((await call('GET', '/api/sync', ben.token)).data.groups.length, 2);
  });

  it('beschränkt Entfernen und Löschen auf die erstellende Person', async () => {
    const anna = await household('Anna');
    const ben = await member(anna, 'Ben');
    assert.equal((await call('DELETE', `/api/groups/${anna.groupId}`, ben.token)).status, 403);
    assert.equal((await call('DELETE', `/api/groups/${anna.groupId}/members/${anna.userId}`, ben.token)).status, 403);

    const bensInvite = (await call('POST', `/api/groups/${anna.groupId}/invites`, ben.token)).data;
    assert.equal((await call('DELETE', `/api/groups/${anna.groupId}/members/${ben.userId}`, anna.token)).status, 204);
    assert.equal((await redeem(bensInvite.code, 'Freund')).status, 410, 'Einladung der entfernten Person gilt nicht mehr');
    assert.equal((await call('GET', '/api/sync', ben.token)).data.groups.length, 0);
    assert.equal((await call('GET', '/api/sync', ben.token)).data.lists.length, 0);
  });

  it('gibt die Gruppe weiter, wenn die erstellende Person austritt', async () => {
    const anna = await household('Anna');
    const ben = await member(anna, 'Ben');
    await call('DELETE', `/api/groups/${anna.groupId}/members/${anna.userId}`, anna.token);
    const [group] = (await call('GET', '/api/sync', ben.token)).data.groups;
    assert.equal(group.ownerId, ben.userId);
  });
});

describe('Liste in Echtzeit', () => {
  it('meldet Ergänzen, Abhaken und «im Laden» nur an die Gruppe', async () => {
    const anna = await household('Anna');
    const ben = await member(anna, 'Ben');
    const eve = await household('Eve');
    const [atBen, atEve] = [await listen(ben.token), await listen(eve.token)];
    const itemId = randomUUID();

    await call('PUT', `/api/lists/${anna.listId}/items/${itemId}`, anna.token, { name: 'Milch', quantity: '2 l' });
    await until(() => atBen.events.some((e) => e.type === 'item' && e.item.name === 'Milch'));

    await call('PUT', '/api/shopping', anna.token, { listId: anna.listId });
    await until(() => atBen.events.some((e) => e.type === 'shopping' && e.userId === anna.userId && e.since));

    await call('POST', `/api/items/${itemId}/bought`, anna.token, { bought: true });
    await until(() => atBen.events.some((e) => e.type === 'item' && e.item.boughtBy === anna.userId));

    assert.deepEqual(atEve.events.map((e) => e.type), ['ready']);
    atBen.ws.close();
    atEve.ws.close();
  });

  it('verträgt Wiederholungen von einem Gerät, das ohne Netz war', async () => {
    const anna = await household('Anna');
    const ben = await member(anna, 'Ben');
    const itemId = randomUUID();
    const path = `/api/lists/${anna.listId}/items/${itemId}`;
    await call('PUT', path, anna.token, { name: 'Brot', note: 'dunkel' });
    await call('PUT', path, anna.token, { name: 'Brot', note: 'dunkel' });
    const changed = (await call('PUT', path, ben.token, { urgent: true })).data;
    assert.equal(changed.note, 'dunkel', 'nicht gesendete Felder bleiben');
    assert.equal(changed.addedBy, anna.userId);

    const first = (await call('POST', `/api/items/${itemId}/bought`, ben.token, { bought: true })).data;
    const again = (await call('POST', `/api/items/${itemId}/bought`, anna.token, { bought: true })).data;
    assert.equal(again.boughtBy, ben.userId);
    assert.equal(again.boughtAt, first.boughtAt);

    const items = (await call('GET', '/api/sync', anna.token)).data.items;
    assert.equal(items.length, 1);
  });

  it('weist unbrauchbare Eingaben ab', async () => {
    const anna = await household('Anna');
    const path = `/api/lists/${anna.listId}/items/${randomUUID()}`;
    assert.equal((await call('PUT', path, anna.token, {})).status, 400);
    assert.equal((await call('PUT', path, anna.token, { name: 'x'.repeat(81) })).status, 400);
    assert.equal((await call('PUT', path, anna.token, { name: 'ok', urgent: 'ja' })).status, 400);
    assert.equal((await call('PUT', path, anna.token, { name: 'x'.repeat(20_000) })).status, 413);
  });

  it('verweigert die Echtzeit ohne Anmeldung', async () => {
    const ws = new WebSocket(`ws://${base}/api/ws`);
    const status = await new Promise((resolve) => {
      ws.on('unexpected-response', (_, response) => resolve(response.statusCode));
      ws.on('error', () => resolve('error'));
    });
    assert.equal(status, 401);
  });
});

describe('Format', () => {
  it('schreibt Datum und Zeit schweizerisch', () => {
    assert.equal(formatDateTime('2026-12-05T17:30:00.000Z'), '05.12.2026 18:30');
  });
});

describe('Preis, Wiederholung und Aktion', () => {
  it('speichert die neuen Felder, behält sie bei alten Clients und prüft sie', async () => {
    const a = await household('Preis');
    const id = randomUUID();
    const put = (body: object) => call('PUT', `/api/lists/${a.listId}/items/${id}`, a.token, body);
    const made = await put({ name: 'Butter', price: 349, repeatDays: 14, offer: true, offerShop: 'Migros', offerUntil: '2026-12-24' });
    assert.equal(made.status, 200);
    assert.deepEqual(
      [made.data.price, made.data.repeatDays, made.data.offerShop, made.data.offerUntil], [349, 14, 'Migros', '2026-12-24']);
    // Ein älterer Client kennt die Felder nicht und darf sie nicht löschen.
    const old = await put({ name: 'Butter', quantity: '2' });
    assert.deepEqual([old.data.price, old.data.repeatDays, old.data.offerShop], [349, 14, 'Migros']);
    // Der Laden (wo gekauft wird) ist ein eigenes Feld und bleibt bei alten Clients erhalten.
    assert.equal(old.data.shop, '');
    assert.equal((await put({ name: 'Butter', shop: 'Coop' })).data.shop, 'Coop');
    assert.equal((await put({ name: 'Butter', quantity: '3' })).data.shop, 'Coop');
    assert.equal((await put({ name: 'Butter', shop: '' })).data.shop, '');
    assert.equal((await put({ name: 'Butter', price: -1 })).status, 400);
    assert.equal((await put({ name: 'Butter', repeatDays: 1.5 })).status, 400);
    assert.equal((await put({ name: 'Butter', offerUntil: '2026-02-30' })).status, 400);
    const cleared = await put({ name: 'Butter', offerUntil: '' });
    assert.equal(cleared.data.offerUntil, '');
  });

  it('setzt gekaufte Artikel nach der Frist neu auf die Liste, ohne Doppel', async () => {
    const a = await household('Wieder');
    const put = (id: string, body: object) => call('PUT', `/api/lists/${a.listId}/items/${id}`, a.token, body);
    const milk = randomUUID();
    const bread = randomUUID();
    await put(milk, { name: 'Milch', price: 190, repeatDays: 7 });
    await put(bread, { name: 'Brot', repeatDays: 7 });
    await call('POST', `/api/items/${milk}/bought`, a.token, { bought: true });
    await call('POST', `/api/items/${bread}/bought`, a.token, { bought: true });
    // Brot steht schon wieder offen: kein zweites.
    await put(randomUUID(), { name: 'brot' });
    const context = { db, hub: { send() {} } as any, publicUrl: '', notify: app.notify };
    reopenDue(context, new Date(Date.now() + 6 * 86_400_000));
    assert.equal((await call('GET', '/api/sync', a.token)).data.items.filter((i: any) => !i.boughtAt).length, 1);
    reopenDue(context, new Date(Date.now() + 8 * 86_400_000));
    const items = (await call('GET', '/api/sync', a.token)).data.items;
    const open = items.filter((i: any) => !i.boughtAt);
    assert.deepEqual(open.map((i: any) => i.name).sort(), ['Milch', 'brot']);
    assert.equal(open.find((i: any) => i.name === 'Milch').repeatDays, 7);
    // Der Einkauf bleibt im Verlauf, und seine Wiederholung ging an den neuen Artikel.
    assert.equal(items.find((i: any) => i.id === milk).repeatDays, 0);
    assert.equal(items.filter((i: any) => i.name === 'Milch').length, 2);
    reopenDue(context, new Date(Date.now() + 30 * 86_400_000));
    assert.equal((await call('GET', '/api/sync', a.token)).data.items.length, items.length);
  });
});

describe('Personen und Fotos', () => {
  // A 1x1 JPEG header is enough: the server only checks the first bytes and the size.
  const jpeg = Buffer.concat([Buffer.from([0xff, 0xd8, 0xff, 0xe0]), Buffer.alloc(200, 1)]).toString('base64');

  it('lässt jede Person in der Gruppe Name, Avatar und Foto der anderen ändern', async () => {
    const anna = await household('Anna');
    const ben = await member(anna, 'Ben');
    const socket = await listen(anna.token);

    const renamed = await call('PATCH', `/api/users/${ben.userId}`, anna.token, { name: 'Benjamin', avatar: 'm2' });
    assert.deepEqual(renamed.data, { id: ben.userId, name: 'Benjamin', avatar: 'm2' });
    await until(() => socket.events.some((e) => e.type === 'group' && e.group.members.some((m: any) => m.id === ben.userId && m.name === 'Benjamin')));

    const put = await call('PUT', `/api/users/${ben.userId}/photo`, anna.token, { data: jpeg });
    assert.equal(put.status, 200);
    assert.match(put.data.avatar, /^p[A-Za-z0-9_-]{22}$/);
    const picture = await fetch(`http://${base}/foto/${put.data.avatar.slice(1)}`);
    assert.equal(picture.status, 200);
    assert.equal(picture.headers.get('content-type'), 'image/jpeg');
    assert.equal(picture.headers.get('x-content-type-options'), 'nosniff');
    assert.equal((await picture.arrayBuffer()).byteLength, Buffer.from(jpeg, 'base64').length);

    // A new photo gets a new token; the old link stops working.
    const again = await call('PUT', `/api/users/${ben.userId}/photo`, ben.token, { data: jpeg });
    assert.notEqual(again.data.avatar, put.data.avatar);
    assert.equal((await fetch(`http://${base}/foto/${put.data.avatar.slice(1)}`)).status, 404);

    // A rename keeps the photo.
    const keep = await call('PATCH', `/api/users/${ben.userId}`, anna.token, { name: 'Ben M.' });
    assert.equal(keep.status, 200);
    assert.equal(keep.data.avatar, again.data.avatar);
    assert.equal((await call('PATCH', '/api/me', ben.token, { name: 'Ben' })).data.avatar, again.data.avatar);

    // Choosing a picture of the set, or removing, drops the photo.
    assert.equal((await call('PATCH', `/api/users/${ben.userId}`, anna.token, { avatar: 'm3' })).data.avatar, 'm3');
    assert.equal((await fetch(`http://${base}/foto/${again.data.avatar.slice(1)}`)).status, 404);
    await call('PUT', `/api/users/${ben.userId}/photo`, anna.token, { data: jpeg });
    assert.equal((await call('DELETE', `/api/users/${ben.userId}/photo`, anna.token)).data.avatar, '');
    socket.ws.close();
  });

  it('lehnt Fremde, falsche Bilder und zu grosse Bilder ab', async () => {
    const anna = await household('Anna');
    const fremd = await household('Fremd');
    assert.equal((await call('PATCH', `/api/users/${fremd.userId}`, anna.token, { name: 'X' })).status, 404);
    assert.equal((await call('PUT', `/api/users/${fremd.userId}/photo`, anna.token, { data: jpeg })).status, 404);
    assert.equal((await call('PUT', `/api/users/${anna.userId}/photo`, null, { data: jpeg })).status, 401);
    assert.equal((await call('PUT', `/api/users/${anna.userId}/photo`, anna.token, { data: Buffer.from('<svg onload=x>').toString('base64') })).status, 400);
    assert.equal((await call('PUT', `/api/users/${anna.userId}/photo`, anna.token, { data: 'kein base64!' })).status, 400);
    const big = Buffer.concat([Buffer.from([0xff, 0xd8, 0xff]), Buffer.alloc(130 * 1024)]).toString('base64');
    assert.equal((await call('PUT', `/api/users/${anna.userId}/photo`, anna.token, { data: big })).status, 413);
    // The photo link cannot be guessed from a bad token, and a photo avatar cannot be set by hand.
    assert.equal((await fetch(`http://${base}/foto/AAAAAAAAAAAAAAAAAAAAAA`)).status, 404);
    assert.equal((await call('PATCH', '/api/me', anna.token, { avatar: 'pAAAAAAAAAAAAAAAAAAAAAA' })).status, 400);
  });
});
