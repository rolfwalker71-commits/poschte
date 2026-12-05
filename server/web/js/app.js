// Start und Wechsel zwischen den Ansichten. Die Adresse nach «#» bestimmt die Ansicht,
// damit «Zurück» und die Wischgeste des iPhones funktionieren.
import { joinView, offer } from './anmelden.js';
import { addView } from './artikel.js';
import { groupView, settingsView } from './gruppen.js';
import { listView } from './liste.js';
import { prepare } from './meldungen.js';
import * as store from './store.js';
import { historyView } from './verlauf.js';

const root = document.getElementById('app');
let update = () => {};
let shown = null;
let depth = 0;

function go(name) {
  if (!name && depth > 0) return history.back();
  if (!name) history.replaceState(null, '', '/');
  else {
    depth++;
    history.pushState(null, '', `/#${name}`);
  }
  show();
}

function show() {
  const name = location.hash.slice(1);
  const signedIn = !!store.state.session;
  const next = !signedIn ? 'anmelden' : name || 'liste';
  if (next === shown) return;
  shown = next;
  const views = {
    anmelden: () => joinView(root, { onJoined: () => go(''), onCancel: signedIn ? () => go('') : undefined }),
    beitreten: () => joinView(root, { onJoined: () => go(''), onCancel: () => go('') }),
    artikel: () => addView(root, go),
    schreiben: () => addView(root, go, { write: true }),
    gruppen: () => groupView(root, go, { join: () => go('beitreten') }),
    einstellungen: () => settingsView(root, go),
    verlauf: () => historyView(root, go),
    liste: () => listView(root, go),
  };
  update = (views[next] ?? views.liste)();
}

window.addEventListener('popstate', () => {
  depth = Math.max(0, depth - 1);
  show();
});

store.subscribe(() => {
  // Anmelden und Abmelden wechseln die Ansicht, alles andere frischt sie nur auf.
  if (!!store.state.session === (shown === 'anmelden')) {
    shown = null;
    show();
  } else update();
});

/** Eine angetippte Meldung nennt ihre Liste. */
function openList(id) {
  if (!id || !store.state.session) return;
  store.setSetting('list', id);
  if (shown !== 'liste') {
    history.replaceState(null, '', '/');
    depth = 0;
    show();
  }
}
const wanted = location.hash.match(/^#liste=([0-9a-f-]{36})$/i)?.[1];
if (wanted) {
  history.replaceState(null, '', '/');
  if (store.state.session) store.setSetting('list', wanted);
}
navigator.serviceWorker?.addEventListener('message', (event) => openList(event.data?.listId));

// Ein Link «/#join=<code>» (von der Einladungsseite am Computer) löst die Einladung hier ein.
const incoming = location.hash.match(/^#join=([A-Za-z0-9_-]{10,100})$/)?.[1];
if (incoming) history.replaceState(null, '', '/');
show();
if (incoming) {
  offer(`${location.origin}/join#${incoming}`, store.say, () => go(''));
}
store.refresh();
store.start();

if ('serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js');
prepare();
