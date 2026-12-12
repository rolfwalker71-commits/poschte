import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { request } from 'node:http';
import type { AddressInfo } from 'node:net';
import { after, before, describe, it } from 'node:test';
import { WebSocket } from 'ws';
import { createInvite } from '../src/core.ts';
import { openDatabase } from '../src/db.ts';
import { createApp } from '../src/server.ts';
import { build, TARGET } from '../tools/katalog.ts';
// @ts-ignore Reines JavaScript für den Browser, ohne Typen.
import * as L from '../web/js/logik.js';

const db = openDatabase(':memory:');
const app = createApp({ db, publicUrl: 'https://example.test', trustProxy: false });
let port = 0;

before(async () => {
  await new Promise<void>((resolve) => app.server.listen(0, '127.0.0.1', resolve));
  port = (app.server.address() as AddressInfo).port;
});
after(async () => {
  await app.close();
  db.close();
});

/** Ohne fetch, damit der Pfad unverändert ankommt (auch «..»). */
const get = (path: string, headers: Record<string, string> = {}) =>
  new Promise<{ status: number; headers: Record<string, any>; body: string }>((resolve, reject) => {
    request({ host: '127.0.0.1', port, path, headers }, (response) => {
      let body = '';
      response.on('data', (chunk) => (body += chunk));
      response.on('end', () => resolve({ status: response.statusCode!, headers: response.headers, body }));
    }).on('error', reject).end();
  });

const post = async (path: string, body: object, token?: string) =>
  (await fetch(`http://127.0.0.1:${port}${path}`, {
    method: 'POST',
    headers: token ? { authorization: `Bearer ${token}` } : {},
    body: JSON.stringify(body),
  })).json() as Promise<any>;

describe('Web-App ausliefern', () => {
  it('liefert Start- und Einladungsseite mit Schutz-Headern', async () => {
    for (const path of ['/', '/join']) {
      const page = await get(path);
      assert.equal(page.status, 200);
      assert.match(page.headers['content-type'], /text\/html/);
      assert.match(page.headers['content-security-policy'], /default-src 'self'/);
    }
  });

  it('hat jede Datei, die der Service Worker vorab lädt, und alle Seitenverweise', async () => {
    const worker = (await get('/sw.js')).body;
    const shell = [...worker.slice(worker.indexOf('SHELL'), worker.indexOf('];')).matchAll(/'([^']+)'/g)].map((m) => m[1]!);
    const linked = ['index.html', 'join.html'].flatMap((name) =>
      [...readFileSync(new URL(`../web/${name}`, import.meta.url), 'utf8').matchAll(/(?:src|href)="(\/[^"#]+)"/g)].map((m) => m[1]!));
    assert.ok(shell.length > 10);
    for (const path of [...shell, ...linked, '/js/jsqr.js', '/icons/icon-512.png']) {
      assert.equal((await get(path)).status, 200, path);
    }
  });

  it('hat ein Bild für jeden Katalogartikel', async () => {
    for (const entry of L.entries) assert.equal((await get(`/bilder/artikel/${entry.image}.webp`)).status, 200, entry.name);
  });

  it('gibt nichts ausserhalb der Liste heraus', async () => {
    for (const path of ['/../package.json', '/js/../../src/db.ts', '/%2e%2e/package.json', '/src/api.ts', '/bilder/artikel/']) {
      assert.equal((await get(path)).status, 404, path);
    }
  });

  it('antwortet 304, wenn sich nichts geändert hat', async () => {
    const first = await get('/js/app.js');
    assert.equal((await get('/js/app.js', { 'if-none-match': first.headers.etag })).status, 304);
  });

  it('hat einen Katalog auf dem Stand der Android-App (sonst: npm run katalog)', () => {
    assert.ok(existsSync(TARGET));
    assert.equal(readFileSync(TARGET, 'utf8'), build());
  });
});

describe('Browser-Zugang', () => {
  const open = (protocols: string[]) => new Promise<string>((resolve) => {
    const socket = new WebSocket(`ws://127.0.0.1:${port}/api/ws`, protocols);
    socket.on('message', () => {
      resolve(`offen:${socket.protocol}`);
      socket.close();
    });
    socket.on('error', () => resolve('abgelehnt'));
  });

  it('öffnet den WebSocket mit dem Schlüssel als Unterprotokoll, ohne ihn zurückzumelden', async () => {
    const { token } = await post('/api/invites/redeem', { code: createInvite(db, 'new').code, name: 'Ada' });
    assert.equal(await open(['poschte', `bearer.${token}`]), 'offen:poschte');
    assert.equal(await open(['poschte', 'bearer.falsch-falsch-falsch-falsch']), 'abgelehnt');
    assert.equal(await open(['poschte']), 'abgelehnt');
  });

  it('liefert zur Einladung den QR-Code mit', async () => {
    const { token, groupId } = await post('/api/invites/redeem', { code: createInvite(db, 'new').code, name: 'Bo' });
    const invite = await post(`/api/groups/${groupId}/invites`, {}, token);
    assert.ok(invite.qr.size >= 21);
    assert.match(invite.qr.path, /^M0 0h1v1h-1z/);
  });
});

describe('Regeln der Web-App', () => {
  const base = { ...L.emptySnapshot(), lists: [{ id: 'l', name: 'Einkauf' }] };
  const item = (name: string, more: object = {}) =>
    ({ id: name, listId: 'l', name, category: '', addedAt: '', boughtAt: null, ...more });

  it('legt die Warteschlange über den Stand des Servers', () => {
    const view = L.view({
      server: base,
      pending: [
        { type: 'put', item: item('Milch') },
        { type: 'bought', itemId: 'Milch', bought: true, by: 'u', at: '2026-12-05T10:00:00Z' },
        { type: 'put', item: item('Milch', { quantity: '2 l' }) },
        { type: 'put', item: item('fremd', { listId: 'weg' }) },
      ],
    });
    assert.equal(view.items.length, 1);
    assert.equal(view.items[0].quantity, '2 l');
    // Ändern hebt «gekauft» nicht auf.
    assert.equal(view.items[0].boughtBy, 'u');
  });

  it('findet ohne Umlaute und ordnet nach Gang und Dringlichkeit', () => {
    assert.equal(L.search('ruebli')[0].name, 'Rüebli');
    assert.equal(L.exact('rüebli').image, 'ruebli');
    const sorted = L.sortOpen([
      item('Milch', { category: 'Milchprodukte und Eier' }),
      item('Apfel', { category: 'Früchte und Gemüse' }),
      item('Birne', { category: 'Früchte und Gemüse', urgent: true }),
    ]);
    assert.deepEqual(sorted.map((i: any) => i.name), ['Birne', 'Apfel', 'Milch']);
  });

  it('schlägt Häufiges zuerst vor und füllt mit Üblichem auf', () => {
    const bought = (id: string, name: string) => item(name, { id, boughtAt: '2026-12-01T10:00:00Z' });
    const often = L.frequent({ ...base, items: [bought('1', 'Zopf'), bought('2', 'Zopf'), item('Milch')] }, 'l', 3);
    assert.deepEqual(often.map((o: any) => o.entry.name), ['Zopf', 'Milch', 'Brot']);
    assert.equal(often[1].onList, true);
  });

  it('nimmt nur echte Einladungslinks an', () => {
    assert.equal(L.parseJoinLink(' https://poschte.example.ch/join#abcdefghij_-1234 ').code, 'abcdefghij_-1234');
    for (const bad of [
      'http://poschte.example.ch/join#abcdefghij', 'https://poschte.example.ch@evil.example/join#abcdefghij',
      'https://poschte.example.ch/andere#abcdefghij', 'https://poschte.example.ch/join#kurz', 'Hallo',
    ]) assert.equal(L.parseJoinLink(bad), null, bad);
  });

  it('schreibt Datum und Zeit schweizerisch', () => {
    const at = new Date(2026, 11, 5, 18, 5);
    assert.equal(L.dateTime(at.toISOString()), '05.12.2026 18:05');
    assert.equal(L.moment(at.toISOString(), at), '18:05');
  });

  it('merkt «nicht gefunden» bis zum Kauf und kennt Ankündigungen und Verlauf', () => {
    const base = { ...L.emptySnapshot(), lists: [{ id: 'l', name: 'Einkauf' }], items: [{ id: 'i', listId: 'l', name: 'Rüebli' }] };
    const missing = L.applyOp(base, { type: 'missing', itemId: 'i', missing: true, by: 'anna', at: '2026-12-05T10:00:00Z' });
    assert.equal(missing.items[0].missingBy, 'anna');
    const edited = L.applyOp(missing, { type: 'put', item: { id: 'i', listId: 'l', name: 'Rüebli', quantity: '1 kg' } });
    assert.equal(edited.items[0].missingBy, 'anna');
    const bought = L.applyOp(edited, { type: 'bought', itemId: 'i', bought: true, by: 'ben', at: '2026-12-05T10:05:00Z' });
    assert.equal(bought.items[0].missingAt, null);
    assert.deepEqual(L.historyDays(bought.items, 'ruebli').map(([day]: any) => day), ['05.12.2026']);

    const planned = { plans: [{ userId: 'anna', listId: 'l', at: '2026-12-05T16:30:00Z' }] };
    assert.equal(L.plans(planned, 'l', new Date('2026-12-05T17:29:00Z')).length, 1);
    assert.equal(L.plans(planned, 'l', new Date('2026-12-05T17:31:00Z')).length, 0);
    const now = new Date(2026, 11, 5, 18, 0);
    assert.equal(L.planWords(L.nextTime('19:15', now).toISOString(), now), 'um 19:15');
    assert.equal(L.planWords(L.nextTime('08:00', now).toISOString(), now), 'morgen um 08:00');
  });

  it('schreibt und liest Preise schweizerisch', () => {
    assert.equal(L.chf(349), 'CHF 3.49');
    assert.equal(L.chf(300), 'CHF 3.00');
    assert.equal(L.chf(5), 'CHF 0.05');
    assert.equal(L.francs(123450), '1’234.50');
    assert.equal(L.parsePrice('3.49'), 349);
    assert.equal(L.parsePrice('3,49'), 349);
    assert.equal(L.parsePrice(' CHF 3,5 '), 350);
    assert.equal(L.parsePrice('4'), 400);
    assert.equal(L.parsePrice(''), 0);
    for (const bad of ['abc', '3.499', '-1', '1,2,3', '3.']) assert.equal(L.parsePrice(bad), null, bad);
  });

  it('zeigt Preis und Aktion in den Angaben', () => {
    const today = new Date(2026, 11, 12);
    const base = { quantity: '2', note: '', urgent: false, offer: false, optional: false };
    assert.equal(L.details({ ...base, price: 349 }, true, today), '2, CHF 3.49');
    assert.equal(L.details({ ...base, offer: true }, true, today), '2, Aktion');
    assert.equal(L.details({ ...base, offer: true, offerUntil: '2026-12-24' }, true, today), '2, Aktion bis 24.12.');
    assert.equal(L.details({ ...base, offer: true, offerUntil: '2026-12-24', offerShop: 'Migros' }, true, today), '2, Aktion Migros bis 24.12.');
    assert.equal(L.details({ ...base, offer: true, offerUntil: '2026-12-13' }, true, today), '2, Aktion endet morgen');
    assert.equal(L.details({ ...base, offer: true, offerUntil: '2026-12-12', offerShop: 'Coop' }, true, today), '2, Aktion Coop endet heute');
    assert.equal(L.details({ ...base, offer: true, offerUntil: '2026-12-11' }, true, today), '2, Aktion abgelaufen');
    // Ohne Aktion zählt ein altes Datum nicht; Felder älterer Artikel dürfen fehlen.
    assert.equal(L.details({ ...base, offerUntil: '2026-12-11' }, true, today), '2');
  });

  it('rechnet die Fristen von Aktionen mit dem übergebenen Tag', () => {
    const today = new Date(2026, 11, 31, 23, 30);
    const offer = (name: string, until: string, more: object = {}) => ({ name, offer: true, offerUntil: until, ...more });
    assert.equal(L.isoDay(today), '2026-12-31');
    assert.equal(L.offerDays(offer('a', '2027-01-01'), today), 1);
    assert.equal(L.offerDays(offer('a', '2026-12-30'), today), -1);
    assert.equal(L.offerDays(offer('a', ''), today), null);
    assert.equal(L.offerDays({ offer: false, offerUntil: '2027-01-01' }, today), null);
    const soon = L.expiringOffers([
      offer('Spät', '2027-01-05'), offer('Morgen', '2027-01-01', { offerShop: 'Coop' }), offer('Heute', '2026-12-31'),
      offer('Vorbei', '2026-12-30'), offer('Eins', '2027-01-01'), offer('Zwei', '2027-01-01'),
    ], today);
    assert.deepEqual(soon.map((i: any) => i.name), ['Heute', 'Morgen', 'Eins']);
    assert.equal(L.expiryNotice(soon[1], today), 'Aktion endet morgen: Morgen (Coop)');
    assert.equal(L.expiryNotice(soon[0], today), 'Aktion endet heute: Heute');
  });

  it('summiert die Preise offener Artikel', () => {
    assert.equal(L.priceLine([{ price: 0 }, {}]), '');
    assert.equal(L.priceLine([{ price: 1200 }, { price: 1140 }]), 'ca. CHF 23.40');
    assert.equal(L.priceLine([{ price: 1200 }, { price: 1140 }, { price: 0 }, {}]), 'ca. CHF 23.40 · 2 ohne Preis');
  });
});
