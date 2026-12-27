// Der Stand auf diesem Gerät. Änderungen an Artikeln sind sofort sichtbar und warten in einer
// Warteschlange, bis der Server sie hat: Einkaufen geht auch ohne Empfang.
import { applyOp, emptySnapshot, view, withItem, withList, withoutGroup, withoutItem, withoutList } from './logik.js';

const read = (key, fallback) => {
  try {
    return JSON.parse(localStorage.getItem(key)) ?? fallback;
  } catch {
    return fallback;
  }
};
const write = (key, value) => localStorage.setItem(key, JSON.stringify(value));

export const settings = read('poschte.settings', { kacheln: true, kompakt: false, vibration: true, list: null });
/** List view: 'kacheln' (default), 'liste' or 'zettel'. Older installs only stored kacheln: false for the note. */
export const viewMode = () => settings.ansicht ?? (settings.kacheln === false ? 'zettel' : 'kacheln');
export function setSetting(key, value) {
  settings[key] = value;
  write('poschte.settings', settings);
  notify();
}

export const state = {
  session: read('poschte.session', null),
  cache: read('poschte.cache', { server: emptySnapshot(), pending: [] }),
  online: false,
  message: null,
};

const listeners = new Set();
export const subscribe = (listener) => listeners.add(listener);
const notify = () => listeners.forEach((l) => l());

export const data = () => view(state.cache);

export function say(message) {
  state.message = message;
  notify();
}

function save(cache) {
  state.cache = cache;
  write('poschte.cache', cache);
  notify();
}
const server = (change) => save({ ...state.cache, server: change(state.cache.server) });

class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

export async function api(method, path, body, token = state.session?.token) {
  const response = await fetch(path, {
    method,
    headers: {
      ...(token ? { authorization: `Bearer ${token}` } : {}),
      ...(body ? { 'content-type': 'application/json' } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await response.text();
  let answer = null;
  try {
    answer = text ? JSON.parse(text) : null;
  } catch { /* unten als Fehler gemeldet */ }
  if (!response.ok) throw new ApiError(response.status, answer?.error?.message ?? 'Der Server antwortet nicht richtig.');
  return answer;
}

async function attempt(block) {
  try {
    return await block();
  } catch (error) {
    if (error instanceof ApiError) {
      if (error.status === 401) logout('Dieses Gerät wurde abgemeldet.');
      else say(error.message);
    } else if (error instanceof TypeError && !navigator.onLine || error?.message === 'Failed to fetch' || error?.message === 'Load failed') {
      state.online = false;
      notify();
    } else {
      console.error(error);
      say('Unerwarteter Fehler.');
    }
    return undefined;
  }
}

// ---------- Artikel: gehen auch ohne Netz ----------

function enqueue(op) {
  save({ ...state.cache, pending: [...state.cache.pending, op] });
  attempt(flush);
}

/** Schreibt einen Artikel auf die Liste und gibt seine ID zurück. */
export function add(listId, entry) {
  if (!state.session) return;
  const id = crypto.randomUUID();
  enqueue({
    type: 'put',
    item: {
      id, listId, name: entry.name.slice(0, 80), category: entry.category,
      catalogKey: entry.image, quantity: '', note: '', urgent: false, offer: false, optional: false,
      price: 0, repeatDays: 0, offerShop: '', offerUntil: '',
      addedBy: state.session.userId, addedAt: new Date().toISOString(),
    },
  });
  return id;
}
export const change = (item) => enqueue({ type: 'put', item });
export const remove = (item) => enqueue({ type: 'delete', itemId: item.id });
export const setMissing = (item, missing) =>
  enqueue({ type: 'missing', itemId: item.id, missing, by: state.session.userId, at: new Date().toISOString() });
export const setBought = (item, bought) =>
  enqueue({ type: 'bought', itemId: item.id, bought, by: state.session.userId, at: new Date().toISOString() });

function send(op) {
  if (op.type === 'bought') return api('POST', `/api/items/${op.itemId}/bought`, { bought: op.bought });
  if (op.type === 'missing') return api('POST', `/api/items/${op.itemId}/missing`, { missing: op.missing });
  if (op.type === 'delete') return api('DELETE', `/api/items/${op.itemId}`);
  const { id, listId, name, category, catalogKey, quantity, note, urgent, offer, optional, price, repeatDays, offerShop, offerUntil, shop } = op.item;
  return api('PUT', `/api/lists/${listId}/items/${id}`,
    { name, category, catalogKey, quantity, note, urgent, offer, optional, price, repeatDays, offerShop, offerUntil, shop });
}

let sending = null;
/** Schickt die Warteschlange der Reihe nach; läuft nie doppelt. */
function flush() {
  sending ??= (async () => {
    while (state.session && state.cache.pending.length) {
      const op = state.cache.pending[0];
      let confirmed = null;
      try {
        confirmed = await send(op);
      } catch (error) {
        // 401 und Serverprobleme behalten die Schlange; eine abgelehnte Änderung würde sie ewig sperren.
        if (!(error instanceof ApiError) || error.status === 401 || error.status === 429 || error.status >= 500) throw error;
        if (error.status !== 404) say(error.message);
      }
      const { server: known, pending } = state.cache;
      const next = confirmed ? withItem(known, confirmed) : op.type === 'delete' ? applyOp(known, op) : known;
      save({ server: next, pending: pending.slice(1) });
    }
  })().finally(() => { sending = null; });
  return sending;
}

// ---------- Alles andere braucht eine Verbindung ----------

async function load() {
  const session = state.session;
  if (!session) return;
  await flush();
  const snapshot = await api('GET', '/api/sync');
  if (state.session === session) server(() => snapshot);
}
export const refresh = () => attempt(load);

/** Führt eine Aktion aus und lädt neu. Gibt die Antwort zurück oder undefined (Fehler wird angezeigt). */
export const request = (method, path, body) => attempt(async () => {
  const answer = await api(method, path, body);
  await load();
  return answer ?? true;
});

export function signIn(session) {
  state.session = session;
  state.message = null;
  write('poschte.session', session);
  start();
  return refresh();
}

export function logout(reason = null) {
  stop();
  state.session = null;
  localStorage.removeItem('poschte.session');
  localStorage.removeItem('poschte.cache');
  state.cache = { server: emptySnapshot(), pending: [] };
  say(reason);
}

// ---------- Echtzeit, solange die App sichtbar ist ----------

let socket = null;
let timer = null;
let wait = 1000;

export function start() {
  if (!state.session || socket || document.visibilityState === 'hidden') return;
  clearTimeout(timer);
  const url = `${location.origin.replace(/^http/, 'ws')}/api/ws`;
  const current = new WebSocket(url, ['poschte', `bearer.${state.session.token}`]);
  socket = current;
  current.onmessage = (message) => attempt(() => receive(JSON.parse(message.data)));
  current.onclose = () => {
    if (socket !== current) return;
    socket = null;
    const connected = state.online;
    state.online = false;
    notify();
    // Der Browser verrät nicht, warum der Aufbau scheiterte; ein 401 zeigt sich beim Laden.
    refresh();
    wait = connected ? 1000 : Math.min(wait * 2, 30_000);
    timer = setTimeout(start, wait);
  };
}

export function stop() {
  clearTimeout(timer);
  const current = socket;
  socket = null;
  current?.close();
  state.online = false;
}

async function receive(event) {
  switch (event.type) {
    // Erst nach dem Verbindungsaufbau laden, damit nichts dazwischen verloren geht.
    case 'ready':
      state.online = true;
      wait = 1000;
      notify();
      return load();
    case 'item': return server((s) => withItem(s, event.item));
    case 'item_removed': return server((s) => withoutItem(s, event.itemId));
    case 'list': return server((s) => withList(s, event.list));
    case 'list_removed': return server((s) => withoutList(s, event.listId));
    case 'group_removed': return server((s) => withoutGroup(s, event.groupId));
    // Neue Mitglieder oder eine neue Gruppe bringen Listen und Artikel mit.
    case 'group': return load();
    case 'plan': return server((s) => ({
      ...s,
      plans: [
        ...(s.plans ?? []).filter((x) => x.userId !== event.userId),
        ...(event.at ? [{ userId: event.userId, listId: event.listId, at: event.at }] : []),
      ],
    }));
    case 'shopping': return server((s) => ({
      ...s,
      shopping: [
        ...s.shopping.filter((x) => x.userId !== event.userId),
        ...(event.since ? [{ userId: event.userId, listId: event.listId, since: event.since }] : []),
      ],
    }));
  }
}

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') stop();
  else {
    wait = 1000;
    refresh();
    start();
  }
});
window.addEventListener('online', () => { stop(); refresh(); start(); });
window.addEventListener('offline', () => { stop(); notify(); });
