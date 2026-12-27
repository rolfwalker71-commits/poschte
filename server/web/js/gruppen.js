// Gruppen, Listen, Einladungen und Einstellungen.
import { forget, prepare, section as notifications } from './meldungen.js';
import * as L from './logik.js';
import * as store from './store.js';
import { currentList } from './liste.js';
import { squarePhoto } from './foto.js';
import { askName, avatar, chip, confirmAction, dialog, h, header, icon, pickAvatar, qrImage, snackbar } from './ui.js';

const STRIPES = ['#0E7C7B', '#1F7A50', '#6D4A9A', '#2F6F9F'];

function showInvite(invite, title) {
  if (!invite?.link) return;
  dialog((close) => {
    const copy = h('button.text', {
      type: 'button',
      onclick: async () => {
        await navigator.clipboard.writeText(invite.link);
        copy.textContent = 'Kopiert ✓';
      },
    }, 'Link kopieren');
    return [
      h('h2', {}, title), qrImage(invite.qr),
      h('p', {}, `Gültig bis ${L.dateTime(invite.expiresAt)}, einmal einlösbar`),
      h('div.knoepfe', {},
        h('button.text', { type: 'button', onclick: close }, 'Fertig'), copy,
        navigator.share && h('button.text', {
          type: 'button', onclick: () => navigator.share({ url: invite.link }).catch(() => {}),
        }, 'Teilen')),
    ];
  });
}

const message = () => store.state.message && h('p.fehler', { onclick: () => store.say(null) }, store.state.message);

/** Dialog to change name, picture or photo of any member of a shared group (everyone may do this for everyone). */
function personDialog(person, own) {
  const id = encodeURIComponent(person.id);
  // store.request already stored the server's message (shown on the page); an offline failure only sets the offline flag.
  const fail = (text) => snackbar(store.state.message ?? text);
  dialog((close) => {
    const picker = h('input', { type: 'file', accept: 'image/*', hidden: true, 'aria-label': 'Foto aus Galerie wählen' });
    const status = h('p.leise', { role: 'status' });
    const name = h('input', { value: person.name, maxLength: 40, required: true, 'aria-label': 'Name', autocomplete: 'off' });
    const buttons = [];
    const busy = (text) => { status.textContent = text ?? ''; buttons.forEach((b) => { b.disabled = Boolean(text); }); };
    const run = async (text, action, error) => {
      busy(text);
      store.say(null);
      const done = await action();
      if (done) close();
      else { busy(null); fail(error); }
    };
    picker.addEventListener('change', async () => {
      const file = picker.files?.[0];
      picker.value = '';
      if (!file) return;
      busy('Foto wird vorbereitet …');
      let data;
      try {
        data = await squarePhoto(file);
      } catch (error) {
        busy(null);
        fail(error?.message || 'Das Bild lässt sich nicht lesen.');
        return;
      }
      await run('Foto wird hochgeladen …', () => store.request('PUT', `/api/users/${id}/photo`, { data }),
        'Das Foto konnte nicht gespeichert werden. Bist du online?');
    });
    const button = (label, onclick, cls = '') => {
      const b = h(`button.text${cls}`, { type: 'button', onclick }, label);
      buttons.push(b);
      return b;
    };
    const hasPhoto = person.avatar?.[0] === 'p';
    return h('form', {
      onsubmit: (e) => {
        e.preventDefault();
        const value = name.value.trim();
        if (!value || value === person.name) { close(); return; }
        run('Wird gespeichert …', () => store.request('PATCH', `/api/users/${id}`, { name: value }),
          'Der Name konnte nicht gespeichert werden. Bist du online?');
      },
    },
    h('h2', {}, own ? 'Dein Profil' : person.name),
    h('div.profilbild', {}, avatar(person.name, person.avatar, 96)),
    picker,
    h('div.knoepfe.mitte', {},
      button('Foto aus Galerie wählen', () => picker.click()),
      button('Avatar aus der Auswahl', () => {
        close();
        pickAvatar(person.name, person.avatar, (key) => store.request('PATCH', `/api/users/${id}`, { avatar: key })
          .then((ok) => { if (!ok) fail('Das Bild konnte nicht gespeichert werden. Bist du online?'); }));
      }),
      hasPhoto && button('Foto entfernen', () => run('Foto wird entfernt …',
        () => store.request('DELETE', `/api/users/${id}/photo`), 'Das Foto konnte nicht entfernt werden. Bist du online?'), '.rot')),
    h('label.feld', {}, h('b.etikett', {}, 'Name'), name),
    status,
    h('p.leise', {}, 'Alle in der Gruppe dürfen Namen und Bild ändern.'),
    h('div.knoepfe', {}, h('button.text', { type: 'button', onclick: close }, 'Abbrechen'), (buttons[buttons.length] = h('button.text', {}, 'Speichern'))));
  });
}

export function groupView(root, go, { join }) {
  function render() {
    const scroll = root.querySelector('.rollt')?.scrollTop ?? 0;
    const data = store.data();
    const me = store.state.session.userId;
    const list = currentList(data);
    const select = (id) => store.setSetting('list', id);

    const lists = (entries, groupId) => h('div.chips', {},
      entries.map((l) => chip(l.id === list?.id, l.name, () => select(l.id))),
      h('button.text', {
        type: 'button',
        onclick: () => askName('Neue Liste', '', 'Anlegen', async (name) => {
          const created = await store.request('POST', '/api/lists', { name, ...(groupId ? { groupId } : {}) });
          if (created?.id) select(created.id);
        }),
      }, '+ Liste'));

    const member = (group, m) => {
      const own = m.id === me;
      const shopping = data.shopping.some((s) => s.userId === m.id);
      const since = L.date(m.joinedAt);
      const info = [
        own && 'du', m.id === group.ownerId && 'Gruppe erstellt', shopping && 'ist gerade im Laden',
        since && m.id !== group.ownerId && !shopping && `dabei seit ${since}`,
      ].filter(Boolean).join(', ');
      return h('div.mitglied', {},
        h('button.nackt', { type: 'button', 'aria-label': `${m.name}: Profil bearbeiten`, onclick: () => personDialog(m, own) },
          avatar(m.name, m.avatar, 46)),
        h('span', { onclick: () => personDialog(m, own) }, h('b', {}, m.name), info && h('small', {}, info)),
        (own || group.ownerId === me) && h('button.text', {
          type: 'button',
          onclick: () => confirmAction(own ? 'Gruppe verlassen?' : `${m.name} entfernen?`,
            'Zum Wiederbeitreten braucht es eine neue Einladung. Verlässt die letzte Person die Gruppe, wird sie gelöscht.',
            own ? 'Austreten' : 'Entfernen',
            () => store.request('DELETE', `/api/groups/${group.id}/members/${m.id}`)),
        }, own ? 'Austreten' : 'Entfernen'));
    };

    const body = h('main.rollt', {},
      message(),
      h('img.titelbild', { src: '/bilder/art_gruppe.jpg', alt: '' }),
      data.groups.map((group, index) => h('section.karte', { style: { borderTopColor: STRIPES[index % STRIPES.length] } },
        h('div.zeile', {}, h('h2', {}, group.name),
          h('small', {}, group.members.length === 1 ? '1 Person' : `${group.members.length} Personen`)),
        group.members.map((m) => member(group, m)),
        lists(data.lists.filter((l) => l.groupId === group.id), group.id),
        h('button.gross', {
          type: 'button',
          onclick: async () => showInvite(await store.request('POST', `/api/groups/${group.id}/invites`), 'Jemanden einladen'),
        }, 'Jemanden einladen (QR-Code)'))),
      h('h2', {}, 'Private Listen'), h('p.leise', {}, 'Nur du siehst sie.'),
      lists(data.lists.filter((l) => !l.groupId), null),
      list && [
        h('p', {}, h('b', {}, `Ausgewählte Liste: ${list.name}`)),
        h('div.knoepfe.links', {},
          h('button.text', {
            type: 'button',
            onclick: () => askName('Liste umbenennen', list.name, 'Speichern',
              (name) => store.request('PATCH', `/api/lists/${list.id}`, { name })),
          }, 'Umbenennen'),
          h('button.text.rot', {
            type: 'button',
            onclick: () => confirmAction(`Liste «${list.name}» löschen?`, 'Alle Artikel darauf gehen verloren.', 'Löschen',
              () => store.request('DELETE', `/api/lists/${list.id}`)),
          }, 'Löschen')),
      ],
      h('button.rand', {
        type: 'button',
        onclick: () => askName('Neue Gruppe', '', 'Anlegen', (name) => store.request('POST', '/api/groups', { name })),
      }, 'Neue Gruppe'),
      h('button.rand', { type: 'button', onclick: join }, 'Mit Einladung beitreten'));

    root.replaceChildren(header({ title: 'Gruppen und Listen', onBack: () => go('') }), body);
    body.scrollTop = scroll;
  }
  render();
  return render;
}

export function settingsView(root, go) {
  function toggle(label, key) {
    return h('label.schalter', {}, label, h('input', {
      type: 'checkbox', role: 'switch', checked: store.settings[key],
      onchange: (e) => store.setSetting(key, e.target.checked),
    }));
  }

  function render() {
    const me = store.data().me;
    const name = me?.name ?? '';
    root.replaceChildren(header({ title: 'Einstellungen', onBack: () => go('') }), h('main.rollt', {},
      message(),
      h('button.ich', { type: 'button', onclick: () => me && personDialog(me, true) },
        avatar(name, me?.avatar, 64), h('b', {}, name), h('span', {}, 'Profil bearbeiten')),
      h('div.zeile', {}, 'Dein Name', h('button.text', {
        type: 'button',
        onclick: () => askName('Dein Name', name, 'Speichern', (value) => store.request('PATCH', '/api/me', { name: value })),
      }, 'Ändern')),
      h('div.ansichtwahl', { role: 'group', 'aria-label': 'Ansicht der Liste' }, h('b.etikett', {}, 'Ansicht der Liste'),
        h('div.chips', {}, [['kacheln', 'Kacheln'], ['liste', 'Liste'], ['zettel', 'Zettel']].map(([value, label]) =>
          chip(store.viewMode() === value, label, () => store.setSetting('ansicht', value))))),
      toggle('Kompakte Ansicht (vier Spalten, kleinere Karten)', 'kompakt'),
      // Das iPhone lässt Web-Apps nicht vibrieren; dann fehlt der Schalter.
      'vibrate' in navigator && toggle('Vibration (Abhaken, Wischen)', 'vibration'),
      notifications(render),
      h('button.rand', {
        type: 'button',
        onclick: async () => showInvite(await store.request('POST', '/api/devices/invite'), 'Weiteres Gerät'),
      }, 'Weiteres Gerät anmelden'),
      h('p.leise', {}, `Server: ${location.host}. Die Web-App aktualisiert sich selbst.`),
      h('button.text.rot', {
        type: 'button',
        onclick: () => confirmAction('Wirklich abmelden?',
          'Nicht übertragene Änderungen gehen verloren. Zum Wiederanmelden braucht es eine neue Einladung.', 'Abmelden',
          () => { go(''); forget(); store.logout(); }),
      }, 'Abmelden'),
      h('p.leise', {}, h('a', { href: '/lizenzen/VarelaRound-OFL.txt' }, 'Schrift Varela Round (SIL OFL)'), ', ',
        h('span', {}, 'QR-Leser jsQR (Apache 2.0)'))));
  }
  render();
  prepare().then(() => root.isConnected && location.hash === '#einstellungen' && render());
  return render;
}
