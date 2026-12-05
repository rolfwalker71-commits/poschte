// Benachrichtigungen der Web-App (Web Push). Auf dem iPhone nur in der installierten App.
import * as store from './store.js';
import { h } from './ui.js';

const KINDS = [
  ['shopping', 'Jemand geht oder ist am Poschte'],
  ['urgent', 'Dringende Artikel'],
  ['missing', 'Etwas nicht gefunden'],
  ['added', 'Neue Artikel (gesammelt)'],
  ['done', 'Einkauf erledigt'],
];

const supported = 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;
const chosen = () => ({ shopping: true, urgent: true, added: false, done: false, missing: true, ...store.settings.notify });

let vapidKey = null;
let subscription = null;

const bytes = (base64url) =>
  Uint8Array.from(atob(base64url.replaceAll('-', '+').replaceAll('_', '/')), (c) => c.charCodeAt(0));

async function tellServer() {
  const { endpoint, keys } = subscription.toJSON();
  await store.api('PUT', '/api/push', { kind: 'web', endpoint, p256dh: keys.p256dh, auth: keys.auth, ...chosen() });
}

/** Holt Schlüssel und bestehende Anmeldung; meldet sie dem Server erneut, falls er sie verloren hat. */
export async function prepare() {
  if (!supported || !store.state.session) return;
  try {
    vapidKey = (await store.api('GET', '/api/push')).vapidKey;
    const registration = await navigator.serviceWorker.ready;
    subscription = await registration.pushManager.getSubscription();
    if (subscription && Notification.permission === 'granted') await tellServer();
  } catch {
    // Ohne Netz oder mit älterem Server: beim nächsten Mal.
  }
}

async function switchOn() {
  // Safari verlangt, dass die Frage direkt auf das Antippen folgt.
  if (await Notification.requestPermission() !== 'granted') {
    return store.say('Das Gerät lässt Meldungen von Poschte! nicht zu. Erlaube sie in den Einstellungen des Geräts.');
  }
  const registration = await navigator.serviceWorker.ready;
  // Erreicht das Gerät den Push-Dienst nicht, meldet sich der Browser unter Umständen nie zurück.
  let timer;
  subscription = await Promise.race([
    registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: bytes(vapidKey) }),
    new Promise((_, reject) => { timer = setTimeout(reject, 20_000, new Error('Zeitüberschreitung')); }),
  ]).finally(() => clearTimeout(timer));
  await tellServer();
}

/** Beim Abmelden: Adresse beim Browser kündigen, damit nichts mehr ankommt. */
export async function forget() {
  const old = subscription;
  subscription = null;
  await old?.unsubscribe().catch(() => {});
}

async function switchOff() {
  await forget();
  await store.api('DELETE', '/api/push');
}

/** Abschnitt in den Einstellungen; redraw zeichnet die Ansicht neu. */
export function section(redraw) {
  const title = h('h2', {}, 'Benachrichtigungen');
  if (!supported) {
    return [title, h('p.leise', {}, 'Meldungen gibt es nur in der installierten App (auf dem iPhone ab iOS 16.4 über das Symbol auf dem Home-Bildschirm).')];
  }
  const run = (action) => async () => {
    try {
      await action();
    } catch {
      store.say('Das hat nicht geklappt. Bitte Verbindung prüfen und nochmals versuchen.');
    }
    redraw();
  };
  const toggle = (label, checked, change) => h('label.schalter', {}, label,
    h('input', { type: 'checkbox', role: 'switch', checked, onchange: (e) => change(e.target.checked) }));
  const on = !!subscription && Notification.permission === 'granted';
  return [
    title,
    toggle('Meldungen erhalten', on, (value) => {
      if (value && !vapidKey) return prepare().then(redraw);
      run(value ? switchOn : switchOff)();
    }),
    on && KINDS.map(([key, label]) => toggle(label, chosen()[key], (value) => run(async () => {
      store.setSetting('notify', { ...chosen(), [key]: value });
      await tellServer();
    })())),
    on && h('p.leise', {}, 'Ton und Vibration stellst du in den Einstellungen des Geräts ein.'),
  ];
}
