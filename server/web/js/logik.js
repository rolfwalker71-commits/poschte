// Daten und Regeln ohne Oberfläche, dieselben wie in der Android-App (core/). Läuft auch in Node (Tests).
import { aisles, basics, groups, other, pictures } from './katalog.js';

// ---------- Katalog ----------

/** Dateiname des Bildes, dieselbe Regel wie in Catalog.kt. */
const picture = (name) => pictures[name] ?? name.toLowerCase()
  .replaceAll('ä', 'ae').replaceAll('ö', 'oe').replaceAll('ü', 'ue')
  .replaceAll('é', 'e').replaceAll('è', 'e').replaceAll('î', 'i')
  .replace(/[^a-z0-9]+/g, '_').replace(/^_+|_+$/g, '');

export const categories = [...groups.map(([category]) => category), 'Andere'];
export const entries = groups.flatMap(([category, names]) => names.map((name) => ({ name, category, image: picture(name) })));
export { aisles };
export const aisle = (category) => aisles.find((a) => a.category === category) ?? other;

const fold = (text) => text.trim().toLowerCase()
  .replaceAll('ä', 'a').replaceAll('ö', 'o').replaceAll('ü', 'u').replaceAll('é', 'e').replaceAll('è', 'e');
const loose = (text) => fold(text).replaceAll('ue', 'u').replaceAll('ae', 'a').replaceAll('oe', 'o');

/** Treffer am Wortanfang zuerst; «ruebli» findet «Rüebli». */
export function search(query) {
  const q = loose(query);
  if (!q) return entries;
  return entries.filter((e) => loose(e.name).includes(q))
    .sort((a, b) => Number(loose(b.name).startsWith(q)) - Number(loose(a.name).startsWith(q)));
}

export const exact = (name) => entries.find((e) => fold(e.name) === fold(name));

// ---------- Stand ----------

export const emptySnapshot = () => ({ me: null, groups: [], lists: [], items: [], shopping: [], plans: [] });

const upsert = (all, one) =>
  all.some((x) => x.id === one.id) ? all.map((x) => (x.id === one.id ? one : x)) : [...all, one];

export const withItem = (s, item) => ({ ...s, items: upsert(s.items, item) });
export const withoutItem = (s, id) => ({ ...s, items: s.items.filter((i) => i.id !== id) });
export const withList = (s, list) => ({ ...s, lists: upsert(s.lists, list) });
export const withoutList = (s, id) => ({
  ...s,
  lists: s.lists.filter((l) => l.id !== id),
  items: s.items.filter((i) => i.listId !== id),
  shopping: s.shopping.filter((x) => x.listId !== id),
  plans: (s.plans ?? []).filter((x) => x.listId !== id),
});
export const withoutGroup = (s, id) => s.lists.filter((l) => l.groupId === id)
  .reduce((next, l) => withoutList(next, l.id), { ...s, groups: s.groups.filter((g) => g.id !== id) });

/** Eine Änderung, die der Server noch nicht hat. */
export function applyOp(s, op) {
  if (op.type === 'delete') return withoutItem(s, op.itemId);
  if (op.type === 'put') {
    if (!s.lists.some((l) => l.id === op.item.listId)) return s;
    const old = s.items.find((i) => i.id === op.item.id);
    // Ob etwas gekauft ist oder nicht gefunden wurde, gehört nicht zum Anlegen oder Ändern.
    return withItem(s, {
      ...op.item, boughtBy: old?.boughtBy ?? null, boughtAt: old?.boughtAt ?? null,
      missingBy: old?.missingBy ?? null, missingAt: old?.missingAt ?? null,
    });
  }
  const item = s.items.find((i) => i.id === op.itemId);
  if (op.type === 'missing') {
    if (!item || item.boughtAt || op.missing === !!item.missingAt) return s;
    return withItem(s, { ...item, missingBy: op.missing ? op.by : null, missingAt: op.missing ? op.at : null });
  }
  if (!item || op.bought === !!item.boughtAt) return s;
  return withItem(s, {
    ...item, boughtBy: op.bought ? op.by : null, boughtAt: op.bought ? op.at : null, missingBy: null, missingAt: null,
  });
}

export const view = (cache) => cache.pending.reduce(applyOp, cache.server);

export const person = (s, userId) =>
  s.groups.flatMap((g) => g.members).find((m) => m.id === userId) ?? (s.me?.id === userId ? s.me : null);
export const personName = (s, userId) => person(s, userId)?.name ?? 'Jemand';

export const openItems = (s, listId) => s.items.filter((i) => i.listId === listId && !i.boughtAt);
export const boughtItems = (s, listId) => s.items.filter((i) => i.listId === listId && i.boughtAt)
  .sort((a, b) => b.boughtAt.localeCompare(a.boughtAt));

/** Die Kategorien geben die Reihenfolge der Gänge, Dringendes steht darin zuerst. */
export function sortOpen(items) {
  const place = (i) => { const n = categories.indexOf(i.category); return n < 0 ? 99 : n; };
  return [...items].sort((a, b) => place(a) - place(b) || Number(!!b.urgent) - Number(!!a.urgent)
    || String(a.addedAt).localeCompare(String(b.addedAt)));
}

// ---------- Preis und Aktion ----------

/** «3.49»; ab 1000 Franken mit Tausenderapostroph («1’234.50»). */
export function francs(cents) {
  const whole = Math.floor(Math.abs(cents) / 100);
  const text = String(whole).replace(/\B(?=(\d{3})+$)/g, '’');
  return `${cents < 0 ? '-' : ''}${text}.${two(Math.abs(cents) % 100)}`;
}
export const chf = (cents) => `CHF ${francs(cents)}`;

/** «3.49» oder «3,49» ergibt Rappen, leer ergibt 0, alles andere null. */
export function parsePrice(text) {
  const t = String(text ?? '').trim().replace(/^CHF\s*/i, '').replace(',', '.');
  if (!t) return 0;
  const m = /^(\d{1,6})(?:\.(\d{1,2}))?$/.exec(t);
  return m ? Number(m[1]) * 100 + Number((m[2] ?? '').padEnd(2, '0') || 0) : null;
}

/** Der Tag als «yyyy-mm-dd», wie ihn der Server für offerUntil speichert. */
export const isoDay = (d = new Date()) => `${d.getFullYear()}-${two(d.getMonth() + 1)}-${two(d.getDate())}`;

/** Tage von heute bis zum Ende der Aktion (negativ: abgelaufen); null ohne gültiges Datum. */
export function offerDays(item, today = new Date()) {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(item.offerUntil ?? '');
  if (!item.offer || !m) return null;
  const end = Date.UTC(Number(m[1]), Number(m[2]) - 1, Number(m[3]));
  return Math.round((end - Date.UTC(today.getFullYear(), today.getMonth(), today.getDate())) / 86_400_000);
}

/** «Aktion», «Aktion Migros bis 24.12.», «Aktion endet morgen», «Aktion abgelaufen». */
export function offerText(item, today = new Date()) {
  if (!item.offer) return '';
  const shop = item.offerShop ? ` ${item.offerShop}` : '';
  const days = offerDays(item, today);
  if (days === null) return `Aktion${shop}`;
  if (days < 0) return 'Aktion abgelaufen';
  if (days <= 1) return `Aktion${shop} endet ${days === 0 ? 'heute' : 'morgen'}`;
  const [, month, dayOfMonth] = item.offerUntil.split('-');
  return `Aktion${shop} bis ${dayOfMonth}.${month}.`;
}

export const details = (item, urgent = true, today = new Date()) => [
  item.quantity, item.note, urgent && item.urgent ? 'dringend' : '', item.price > 0 ? chf(item.price) : '',
  offerText(item, today), item.optional ? 'wenn’s passt' : '',
].filter(Boolean).join(', ');

/** Summe der Preise offener Artikel und wie viele keinen haben. */
export function priceSum(items) {
  return items.reduce((sum, i) => (i.price > 0 ? { ...sum, cents: sum.cents + i.price } : { ...sum, without: sum.without + 1 }),
    { cents: 0, without: 0 });
}

/** «ca. CHF 23.40» oder «ca. CHF 23.40 · 2 ohne Preis»; leer, wenn kein Artikel einen Preis hat. */
export function priceLine(items) {
  const { cents, without } = priceSum(items);
  if (cents === 0) return '';
  return `ca. ${chf(cents)}${without > 0 ? ` · ${without} ohne Preis` : ''}`;
}

/** Offene Artikel, deren Aktion heute oder morgen endet, höchstens `max`, die früheste zuerst. */
export const expiringOffers = (items, today = new Date(), max = 3) => items
  .filter((i) => { const d = offerDays(i, today); return d === 0 || d === 1; })
  .sort((a, b) => a.offerUntil.localeCompare(b.offerUntil)).slice(0, max);

export const expiryNotice = (item, today = new Date()) =>
  `Aktion endet ${offerDays(item, today) === 0 ? 'heute' : 'morgen'}: ${item.name}${item.offerShop ? ` (${item.offerShop})` : ''}`;

/** Was diese Liste am häufigsten kauft, aufgefüllt mit dem Üblichen. */
export function frequent(s, listId, count) {
  const byName = new Map();
  for (const item of boughtItems(s, listId)) {
    const key = item.name.toLowerCase();
    const found = byName.get(key) ?? { times: 0, entry: { name: item.name, category: item.category, image: item.catalogKey } };
    found.times++;
    byName.set(key, found);
  }
  const often = [...byName.entries()].sort((a, b) => b[1].times - a[1].times || a[0].localeCompare(b[0]))
    .map(([, v]) => v.entry);
  const seen = new Set();
  const open = new Set(openItems(s, listId).map((i) => i.name.toLowerCase()));
  return [...often, ...basics.map(exact).filter(Boolean)]
    .filter((e) => !seen.has(e.name.toLowerCase()) && seen.add(e.name.toLowerCase()))
    .slice(0, count)
    .map((entry) => ({ entry, onList: open.has(entry.name.toLowerCase()) }));
}

// ---------- Datum und Zeit ----------

const two = (n) => String(n).padStart(2, '0');
const parse = (iso) => { const d = new Date(iso ?? ''); return Number.isNaN(d.getTime()) ? null : d; };
const day = (d) => `${two(d.getDate())}.${two(d.getMonth() + 1)}.${d.getFullYear()}`;
const clock = (d) => `${two(d.getHours())}:${two(d.getMinutes())}`;

export const date = (iso) => { const d = parse(iso); return d ? day(d) : ''; };
export const dateTime = (iso) => { const d = parse(iso); return d ? `${day(d)} ${clock(d)}` : ''; };
/** «18:30» für heute, sonst «05.12.2026 18:30». */
export function moment(iso, now = new Date()) {
  const d = parse(iso);
  if (!d) return '';
  return day(d) === day(now) ? clock(d) : `${day(d)} ${clock(d)}`;
}
export function recent(iso, hours, now = new Date()) {
  const d = parse(iso);
  return !!d && d.getTime() > now.getTime() - hours * 3_600_000;
}

// ---------- Ankündigungen und Verlauf ----------

/** Eine Ankündigung zählt bis eine Stunde nach der genannten Zeit. */
export const plans = (s, listId, now = new Date()) => (s.plans ?? [])
  .filter((p) => p.listId === listId && recent(p.at, 1, now)).sort((a, b) => a.at.localeCompare(b.at));

/** «17:30» heute, «morgen 08:00» am Tag darauf, sonst mit Datum. */
export function planned(iso, now = new Date()) {
  const d = parse(iso);
  if (!d) return '';
  const tomorrow = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1);
  if (day(d) === day(now)) return clock(d);
  return day(d) === day(tomorrow) ? `morgen ${clock(d)}` : `${day(d)} ${clock(d)}`;
}
export const planWords = (iso, now = new Date()) => planned(iso, now).replace(/^(morgen )?/, '$1um ');

/** Wann die Uhr das nächste Mal «HH:MM» zeigt: heute, oder morgen, wenn es vorbei ist. */
export function nextTime(text, now = new Date()) {
  const [hours, minutes] = text.split(':').map(Number);
  const at = new Date(now.getFullYear(), now.getMonth(), now.getDate(), hours, minutes);
  // Eine Minute Spielraum: die jetzige Zeit wählen heisst «jetzt».
  if (at.getTime() < now.getTime() - 60_000) at.setDate(at.getDate() + 1);
  return at;
}

export const time = (iso) => { const d = parse(iso); return d ? clock(d) : ''; };

/** Gekauftes nach Tagen, das Neuste zuerst; «ruebli» findet «Rüebli». */
export function historyDays(items, query) {
  const wanted = loose(query);
  const days = new Map();
  for (const item of items.filter((i) => i.boughtAt && loose(i.name).includes(wanted))
    .sort((a, b) => b.boughtAt.localeCompare(a.boughtAt))) {
    const key = date(item.boughtAt);
    days.set(key, [...(days.get(key) ?? []), item]);
  }
  return [...days];
}

// ---------- Einladung ----------

/** https://<server>/join#<code>. Gibt { server, code } zurück oder null. */
export function parseJoinLink(text) {
  try {
    const url = new URL(String(text).trim());
    const code = url.hash.slice(1);
    const local = url.hostname === 'localhost' || url.hostname === '127.0.0.1';
    if (url.protocol !== 'https:' && !(url.protocol === 'http:' && local)) return null;
    // Keine Benutzerangaben: «https://poschte.example.ch@boese.example» darf nicht vertraut wirken.
    if (url.username || url.password || url.pathname !== '/join') return null;
    return /^[A-Za-z0-9_-]{10,100}$/.test(code) ? { server: url.origin, code } : null;
  } catch {
    return null;
  }
}
