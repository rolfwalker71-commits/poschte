// Anmelden mit einer Einladung: einfügen, scannen oder als Link. Auch zum Beitritt in eine weitere Gruppe.
import { parseJoinLink } from './logik.js';
import * as store from './store.js';
import { dialog, h, header, icon } from './ui.js';

// Das iPad gibt sich als Mac aus, hat aber einen Berührbildschirm.
export const isIos = /iPhone|iPad|iPod/.test(navigator.userAgent)
  || (!/Android/.test(navigator.userAgent) && navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
export const isInstalled = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;

function deviceName() {
  const ua = navigator.userAgent;
  const device = /iPad/.test(ua) || (isIos && !/iPhone/.test(ua)) ? 'iPad' : /iPhone/.test(ua) ? 'iPhone'
    : /Android/.test(ua) ? 'Android' : /Mac/.test(ua) ? 'Mac' : /Windows/.test(ua) ? 'Windows' : 'Browser';
  return `${device} (Web-App)`;
}

/** Prüft die Einladung, ohne sie zu verbrauchen, und fragt dann nach dem Namen. */
export async function offer(text, onError, onJoined) {
  const link = parseJoinLink(text);
  if (!link) return onError('Das ist keine gültige Poschte!-Einladung.');
  if (link.server !== location.origin) return onError(`Diese Einladung gehört zu einem anderen Server (${new URL(link.server).host}).`);
  const signedIn = !!store.state.session;
  let preview;
  try {
    preview = await store.api('POST', '/api/invites/preview', { code: link.code });
  } catch (error) {
    return onError(error.status ? error.message : 'Keine Verbindung zum Server.');
  }
  if (signedIn && preview.type !== 'group') return onError('Du bist schon angemeldet.');

  dialog((close) => {
    const needsName = !signedIn && preview.type !== 'device';
    const name = h('input', { maxLength: 40, autocomplete: 'given-name', required: needsName });
    const group = h('input', { maxLength: 40, value: 'Familie' });
    const problem = h('p.fehler');
    const submit = h('button.text', {}, 'Beitreten');
    return h('form', {
      onsubmit: async (e) => {
        e.preventDefault();
        if (needsName && !name.value.trim()) return;
        submit.disabled = true;
        try {
          const joined = await store.api('POST', '/api/invites/redeem', {
            code: link.code, name: name.value.trim(), groupName: group.value.trim(), deviceName: deviceName(),
          });
          close();
          if (joined.token) await store.signIn({ token: joined.token, userId: joined.userId });
          else await store.refresh();
          // Ohne Nachfrage darf Safari den Speicher einer Web-App nach längerer Pause leeren.
          navigator.storage?.persist?.();
          onJoined();
        } catch (error) {
          submit.disabled = false;
          problem.textContent = error.status ? error.message : 'Keine Verbindung zum Server.';
        }
      },
    },
    h('h2', {}, preview.type === 'group' ? `Gruppe «${preview.groupName}» beitreten`
      : preview.type === 'device' ? 'Dieses Gerät anmelden' : 'Neuer Haushalt'),
    needsName && h('label', {}, 'Dein Name', name),
    preview.type === 'new' && h('label', {}, 'Name der Gruppe', group),
    problem,
    h('div.knoepfe', {}, h('button.text', { type: 'button', onclick: close }, 'Abbrechen'), submit));
  });
}

let reader;
const loadReader = () => (reader ??= new Promise((resolve, reject) => {
  document.head.append(h('script', {
    src: '/js/jsqr.js', onload: () => resolve(window.jsQR),
    onerror: () => { reader = undefined; reject(new Error('jsQR fehlt')); },
  }));
}));

/** Kamera mit QR-Erkennung. found bekommt den gelesenen Text. */
function scan(found, onError) {
  let stream = null;
  let running = true;
  const video = h('video', { muted: true, playsInline: true, autoplay: true });
  const close = dialog((done) => [
    h('h2', {}, 'QR-Code scannen'), video,
    h('div.knoepfe', {}, h('button.text', { type: 'button', onclick: done }, 'Abbrechen')),
  ], { onClose: () => { running = false; stream?.getTracks().forEach((t) => t.stop()); } });

  (async () => {
    const jsQR = await loadReader();
    stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' }, audio: false });
    if (!running) return stream.getTracks().forEach((t) => t.stop());
    video.srcObject = stream;
    await video.play();
    const canvas = h('canvas');
    const context = canvas.getContext('2d', { willReadFrequently: true });
    const look = () => {
      if (!running) return;
      if (video.videoWidth) {
        // 640 px reichen zum Erkennen und schonen den Akku.
        const factor = Math.min(1, 640 / video.videoWidth);
        canvas.width = video.videoWidth * factor;
        canvas.height = video.videoHeight * factor;
        context.drawImage(video, 0, 0, canvas.width, canvas.height);
        const code = jsQR(context.getImageData(0, 0, canvas.width, canvas.height).data, canvas.width, canvas.height);
        if (code?.data && parseJoinLink(code.data)) {
          close();
          return found(code.data);
        }
      }
      setTimeout(look, 200);
    };
    look();
  })().catch(() => {
    close();
    onError('Die Kamera ist nicht verfügbar. Erlaube den Zugriff oder füge den Link ein.');
  });
}

export function joinView(root, { onCancel, onJoined }) {
  let problem = null;
  let inBrowser = false;
  const fail = (text) => { problem = text; render(); };
  const take = (text) => { problem = null; render(); offer(text, fail, onJoined); };

  async function paste() {
    try {
      take(await navigator.clipboard.readText());
    } catch {
      fail('Einfügen nicht erlaubt. Halte das Feld unten gedrückt und wähle «Einsetzen».');
    }
  }

  function render() {
    // Auf dem iPhone zuerst auf den Home-Bildschirm: Safari und das Symbol teilen die Anmeldung nicht.
    if (isIos && !isInstalled && !store.state.session && !inBrowser) {
      root.replaceChildren(header({ title: 'Zuerst installieren' }), h('main.rollt.mitte', {},
        h('img.willkommen', { src: '/bilder/art_willkommen.jpg', alt: '' }),
        h('p', {}, 'Tippe in Safari auf ', h('b', {}, 'Teilen'), ' ', icon('share', 20), ' und dann auf ',
          h('b', {}, 'Zum Home-Bildschirm'), '. Öffne Poschte! danach über das neue Symbol.'),
        h('p.leise', {}, '«Teilen» steckt je nach iPhone im Menü neben der Adresse; «Zum Home-Bildschirm» erscheint unter «Mehr anzeigen».'),
        h('button.text', { type: 'button', onclick: () => { inBrowser = true; render(); } }, 'Trotzdem hier in Safari anmelden')));
      return;
    }
    const field = h('input', {
      type: 'url', placeholder: 'oder Einladungslink hier einsetzen', 'aria-label': 'Einladungslink', autocomplete: 'off',
      oninput: () => { if (parseJoinLink(field.value)) take(field.value); },
    });
    root.replaceChildren(header({ onBack: onCancel }),
      h('main.rollt.mitte', {},
        h('img.willkommen', { src: `/bilder/${onCancel ? 'art_qr' : 'art_willkommen'}.jpg`, alt: '' }),
        h('h2', {}, onCancel ? 'Einer Gruppe beitreten' : 'Fast geschafft'),
        h('p', {}, 'Füge die kopierte Einladung ein oder scanne den QR-Code. Das iPhone fragt kurz nach, ob du das erlaubst.'),
        problem && h('p.fehler', {}, problem),
        !problem && store.state.message && h('p.fehler', {}, store.state.message),
        field),
      h('div.unten', {},
        h('button.gross', { type: 'button', onclick: paste }, 'Einladung einfügen'),
        h('button.gross.zweit', { type: 'button', onclick: () => scan(take, fail) }, 'QR-Code scannen')));
  }
  render();
  // Während jemand tippt, nicht neu aufbauen.
  return () => {};
}
