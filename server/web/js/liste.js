// Die Liste: was zu holen ist, wer im Laden ist, was gerade gekauft wurde.
import * as L from './logik.js';
import * as store from './store.js';
import { aisleStyle, avatar, chip, dialog, h, header, icon, itemImage, personPill, press, tile } from './ui.js';

const { details } = L;

export function currentList(data) {
  return data.lists.find((l) => l.id === store.settings.list) ?? data.lists[0];
}

function buy(item, bought) {
  if (store.settings.vibration) navigator.vibrate?.(20);
  store.setBought(item, bought);
}

export function listView(root, go) {
  function render() {
    const scroll = root.querySelector('.rollt')?.scrollTop ?? 0;
    const data = store.data();
    const me = data.me?.id ?? store.state.session.userId;
    const list = currentList(data);
    const group = data.groups.find((g) => g.id === list?.groupId);
    const there = data.shopping.some((s) => s.listId === list?.id && s.userId === me);

    const top = header({
      title: group?.name ?? (list ? 'Privat' : 'Poschte!'),
      onTitle: () => go('gruppen'),
      trailing: [
        !group && h('button.nackt', { type: 'button', onclick: () => go('gruppen') }, 'Gruppen'),
        h('button.nackt', { type: 'button', onclick: () => go('einstellungen'), 'aria-label': 'Einstellungen' }, icon('gear')),
      ],
      beside: list?.groupId && h(`button.imladen${there ? '.an' : ''}`, {
        type: 'button',
        onclick: () => (there ? store.request('DELETE', '/api/shopping') : store.request('PUT', '/api/shopping', { listId: list.id })),
      }, there ? 'Ich bin im Laden ✓' : 'Ich bin im Laden'),
      below: group && h('button.pillen', { type: 'button', onclick: () => go('gruppen'), 'aria-label': 'Gruppen' },
        group.members.map((m) => personPill(m.name, m.avatar))),
    });

    const chips = h('div.chips', {}, data.lists.map((entry) => {
      const owner = data.groups.find((g) => g.id === entry.groupId)?.name ?? 'privat';
      const ambiguous = data.groups.length > 1 || !entry.groupId;
      return chip(entry.id === list?.id, ambiguous ? `${entry.name} (${owner})` : entry.name,
        () => store.setSetting('list', entry.id));
    }));

    const waiting = store.state.cache.pending.length;
    const notices = [
      !store.state.online && h('p.hinweis', {}, 'Keine Verbindung. ',
        waiting === 0 ? 'Du siehst den letzten Stand.' : waiting === 1 ? '1 Änderung wartet.' : `${waiting} Änderungen warten.`),
      store.state.message && h('p.fehler', { onclick: () => store.say(null) }, store.state.message),
    ];

    if (!list) {
      root.replaceChildren(top, h('main.rollt', {}, notices,
        h('p.mitte', {}, 'Noch keine Liste. Lege eine Gruppe an oder tritt mit einer Einladung bei.'),
        h('button.gross', { type: 'button', onclick: () => go('gruppen') }, 'Gruppen')));
      return;
    }

    const open = L.openItems(data, list.id);
    const bought = L.boughtItems(data, list.id).filter((i) => L.recent(i.boughtAt, 12));
    const others = data.shopping.filter((s) => s.listId === list.id && s.userId !== me);
    const body = h('main.rollt', {},
      chips, notices,
      others.map((s) => h('div.banner', {},
        avatar(L.personName(data, s.userId), L.person(data, s.userId)?.avatar, 28),
        `${L.personName(data, s.userId)} ist seit ${L.moment(s.since)} im Laden`)),
      open.length ? [progress(open.length, bought.length), items(L.sortOpen(open))] : done(data, list.id, bought.length > 0));

    root.replaceChildren(...[
      top, body, bought.length && receipt(data, bought),
      h('div.unten', {}, h('button.gross', { type: 'button', onclick: () => go('artikel') }, icon('plus'), 'Artikel hinzufügen')),
    ].filter(Boolean));
    body.scrollTop = scroll;
  }

  /** Das Wägeli rückt vor, je mehr darin liegt. */
  function progress(open, bought) {
    const share = bought / (open + bought);
    return h('div.fortschritt', {},
      h('div.zeile', {}, h('b', {}, `${open} noch zu holen`), bought > 0 && h('span', {}, `${bought} von ${open + bought} im Wägeli`)),
      h('div.balken', { 'aria-hidden': 'true' },
        h('div.spur', {}, h('div.voll', { style: { width: `${share * 100}%` } })),
        h('picture', {},
          h('source', { srcset: '/bilder/nacht/wagen.png', media: '(prefers-color-scheme: dark)' }),
          h('img', { src: '/bilder/wagen.png', alt: '', style: { left: `calc((100% - 32px) * ${share})` } }))));
  }

  function items(sorted) {
    if (store.settings.tiles) {
      return h('div.raster', {}, sorted.map((item) => tile({
        name: item.name, category: item.category, image: item.catalogKey, info: details(item, false), urgent: item.urgent,
        label: 'Gekauft', onTap: () => buy(item, true), onLong: () => edit(item),
      })));
    }
    const groups = Map.groupBy
      ? Map.groupBy(sorted, (i) => i.category || 'Andere')
      : sorted.reduce((map, i) => map.set(i.category || 'Andere', [...(map.get(i.category || 'Andere') ?? []), i]), new Map());
    return h('div.zeilen', {}, [...groups].map(([category, entries]) => [
      aisleHeading(category),
      entries.map((item) => aisleStyle(press(h('button.eintrag', { type: 'button' },
        itemImage(item.name, item.catalogKey, 46),
        h('span', {}, h('b', {}, item.name), details(item) && h('small', {}, details(item)))),
      () => buy(item, true), () => edit(item)), item.category)),
    ]));
  }

  /** Nichts mehr zu holen: ein Bild statt einer leeren Seite, das Übliche zum Antippen. */
  function done(data, listId, shopped) {
    return h('div.fertig', {},
      h('img', { src: '/bilder/art_laden.jpg', alt: '' }),
      h('h2', {}, shopped ? 'Alles im Wägeli!' : 'Noch ist die Liste leer'),
      h('p', {}, 'Was fehlt als Nächstes?'),
      h('b', {}, 'Oft gebraucht'),
      h('div.raster', {}, L.frequent(data, listId, 4).map(({ entry }) => tile({
        ...entry, label: 'Auf die Liste', onTap: () => store.add(listId, entry),
      }))));
  }

  /** Gerade gekauft, von wem und wann. Antippen setzt es zurück auf die Liste. */
  function receipt(data, bought) {
    return h('section.beleg', {}, h('b', {}, 'Gerade gekauft'), bought.map((item) => {
      const buyer = L.personName(data, item.boughtBy);
      return h('button', { type: 'button', onclick: () => buy(item, false), 'aria-label': `${item.name} zurück auf die Liste` },
        h('s', {}, item.name), avatar(buyer, L.person(data, item.boughtBy)?.avatar, 24),
        h('span', {}, `${buyer}, ${L.moment(item.boughtAt)}`));
    }));
  }

  function edit(item) {
    dialog((close) => {
      const quantity = h('input', { value: item.quantity, maxLength: 40, autocomplete: 'off' });
      const note = h('input', { value: item.note, maxLength: 300, autocomplete: 'off' });
      const flags = { urgent: item.urgent, offer: item.offer, optional: item.optional };
      const flag = (key, label) => {
        const button = chip(flags[key], label, () => {
          flags[key] = !flags[key];
          button.classList.toggle('an', flags[key]);
          button.setAttribute('aria-pressed', String(flags[key]));
        });
        return button;
      };
      return [
        // Der Fokus liegt auf dem Kopf, damit auf dem iPhone nicht sofort die Tastatur aufgeht.
        h('div.artikelkopf', { tabIndex: -1, autofocus: true }, itemImage(item.name, item.catalogKey, 40), h('h2', {}, item.name)),
        h('label', {}, 'Menge', quantity),
        h('div.chips', {}, ['1', '2', '4', '500 g', '1 kg', '1 l'].map((value) =>
          chip(false, value, () => { quantity.value = value; }))),
        h('label', {}, 'Beschreibung', note),
        h('div.chips', {}, flag('urgent', 'Dringend'), flag('offer', 'Aktion'), flag('optional', 'Wenn’s passt')),
        h('div.abschluss', {},
          h('button.text.rot', { type: 'button', onclick: () => { close(); store.remove(item); } }, 'Entfernen'),
          h('button.gross', {
            type: 'button',
            onclick: () => {
              close();
              store.change({ ...item, ...flags, quantity: quantity.value.trim(), note: note.value.trim() });
            },
          }, 'Speichern')),
      ];
    }, { sheet: true });
  }

  render();
  return render;
}

export function aisleHeading(category) {
  return h('h3.abteilung', {}, aisleStyle(h('span'), category), category);
}
