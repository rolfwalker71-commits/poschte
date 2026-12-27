// Damit die App ohne Empfang startet. Programm: zuerst vom Server (so ist es nach einem Update
// sofort neu), sonst aus dem Speicher. Bilder und Schrift: aus dem Speicher, im Hintergrund erneuert.
const CACHE = 'poschte-18';
const SHELL = [
  '/', '/app.css', '/manifest.webmanifest',
  '/js/app.js', '/js/anmelden.js', '/js/artikel.js', '/js/foto.js', '/js/gruppen.js', '/js/katalog.js', '/js/liste.js',
  '/js/logik.js', '/js/meldungen.js', '/js/store.js', '/js/ui.js', '/js/verlauf.js',
  '/schrift/varela_round.ttf', '/bilder/logo.png', '/bilder/wagen.png', '/bilder/nacht/wagen.png',
  '/bilder/art_laden.jpg', '/bilder/art_willkommen.jpg',
];

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(SHELL.map((url) => new Request(url, { cache: 'reload' })))).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  event.waitUntil(caches.keys()
    .then((names) => Promise.all(names.filter((n) => n !== CACHE).map((n) => caches.delete(n))))
    .then(() => self.clients.claim()));
});

async function fetchAndKeep(request, key) {
  const response = await fetch(request);
  if (response.ok) await (await caches.open(CACHE)).put(key, response.clone());
  return response;
}

self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url);
  // Die Schnittstelle nie zwischenspeichern; die Einladungsseite braucht ohnehin Netz.
  if (event.request.method !== 'GET' || url.origin !== location.origin) return;
  if (url.pathname.startsWith('/api/') || url.pathname === '/join') return;
  const key = url.pathname;
  if (/^\/(bilder|schrift|icons|foto)\//.test(key)) {
    const fresh = fetchAndKeep(event.request, key);
    event.respondWith(caches.match(key).then((hit) => hit ?? fresh));
    event.waitUntil(fresh.catch(() => {}));
  } else {
    event.respondWith(fetchAndKeep(event.request, key).catch(async () => (await caches.match(key)) ?? Response.error()));
  }
});

// ---------- Benachrichtigungen ----------

self.addEventListener('push', (event) => {
  const message = event.data?.json() ?? {};
  // Safari verlangt zu jeder Nachricht eine sichtbare Meldung.
  event.waitUntil(self.registration.showNotification(message.title ?? 'Poschte!', {
    body: message.body ?? '',
    tag: message.tag,
    icon: '/icons/icon-192.png',
    data: { listId: message.listId ?? '' },
  }));
});

/** Antippen öffnet die betreffende Liste. */
self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const listId = event.notification.data?.listId ?? '';
  event.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((windows) => {
    const open = windows.find((w) => new URL(w.url).pathname === '/');
    if (!open) return self.clients.openWindow(listId ? `/#liste=${listId}` : '/');
    open.postMessage({ listId });
    return open.focus();
  }));
});
