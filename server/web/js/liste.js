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
    const plans = list ? L.plans(data, list.id) : [];
    const mine = plans.find((p) => p.userId === me);

    const top = header({
      title: group?.name ?? (list ? 'Privat' : 'Poschte!'),
      onTitle: () => go('gruppen'),
      trailing: [
        !group && h('button.nackt', { type: 'button', onclick: () => go('gruppen') }, 'Gruppen'),
        list && h('button.nackt', { type: 'button', onclick: () => go('verlauf'), 'aria-label': 'Verlauf' }, icon('history')),
        h('button.nackt', { type: 'button', onclick: () => go('einstellungen'), 'aria-label': 'Einstellungen' }, icon('gear')),
      ],
      beside: list?.groupId && h(`button.imladen${there ? '.an' : ''}`, {
        type: 'button',
        onclick: () => (there ? store.request('DELETE', '/api/shopping') : store.request('PUT', '/api/shopping', { listId: list.id })),
      }, there ? 'Ich bin im Laden ✓' : 'Ich bin im Laden'),
      below: group && h('div.leiste', {},
        h('button.pillen', { type: 'button', onclick: () => go('gruppen'), 'aria-label': 'Gruppen' },
          group.members.map((m) => personPill(m.name, m.avatar))),
        // Vorher sagen, wann man geht, damit die anderen noch etwas ergänzen können.
        list && !there && h(`button.imladen${mine ? '.an' : ''}`, { type: 'button', onclick: () => announce(list.id, mine?.at) },
          mine ? `Ich gehe ${L.planned(mine.at)} ✓` : 'Ich gehe um …')),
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
      plans.filter((p) => p.userId !== me).map((p) => h('div.banner', {},
        avatar(L.personName(data, p.userId), L.person(data, p.userId)?.avatar, 28),
        `${L.personName(data, p.userId)} geht ${L.planWords(p.at)} poschte`)),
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
    if (store.settings.kacheln) {
      return h('div.raster', {}, sorted.map((item) => tile({
        name: item.name, category: item.category, image: item.catalogKey, info: details(item, false), urgent: item.urgent,
        missing: !!item.missingAt,
        label: 'Gekauft', onTap: () => buy(item, true), onLong: () => edit(item),
      })));
    }
    return note(sorted);
  }

  /** Der Einkaufszettel: Gang für Gang, ein Kreis zum Abhaken und unten eine freie Zeile. */
  function note(sorted) {
    const aisles = sorted.reduce((map, i) => map.set(i.category || 'Andere', [...(map.get(i.category || 'Andere') ?? []), i]), new Map());
    return h('div.zettel', {}, h('div.blattpapier', {},
      [...aisles].map(([category, entries]) => [
        h('h3.zeile-gang', {}, aisleStyle(h('span'), category), category),
        entries.map((item) => {
          const info = details({ ...item, quantity: '' }, false);
          return press(h('button.posten', {
            type: 'button',
            'aria-label': ['Gekauft', item.name, item.quantity, item.urgent ? 'dringend' : '', item.missingAt ? 'nicht gefunden' : '', info]
              .filter(Boolean).join(', '),
          },
          h('i.kreis', { 'aria-hidden': 'true' }),
          h('span.was', {}, h('b', {}, item.name), item.missingAt && h('small.weg', {}, 'nicht gefunden'),
            info && h('small', {}, info)),
          item.urgent && h('b.dringend', { 'aria-hidden': 'true' }, '!'),
          item.quantity && h('em', {}, item.quantity),
          itemImage(item.name, item.catalogKey, 34)),
          () => buy(item, true), () => edit(item));
        }),
      ]),
      h('button.posten.neu', { type: 'button', onclick: () => go('schreiben') },
        h('i.stift', { 'aria-hidden': 'true' }, '✎'), h('span.was', {}, 'Dazuschreiben …'))));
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

  /** Wann gehst du? Eine Zeit, die heute vorbei ist, meint morgen. */
  function announce(listId, current) {
    const start = current ? new Date(current) : new Date(Math.ceil((Date.now() + 20 * 60_000) / 1_800_000) * 1_800_000);
    dialog((close) => {
      const input = h('input', { type: 'time', required: true, value: L.time(start.toISOString()), 'aria-label': 'Uhrzeit' });
      const words = h('p', {});
      const describe = () => {
        const text = input.value ? L.planWords(L.nextTime(input.value).toISOString()) : '';
        words.textContent = `${text.slice(0, 1).toUpperCase()}${text.slice(1)}. Die anderen bekommen Bescheid und können noch etwas ergänzen.`;
      };
      input.addEventListener('input', describe);
      describe();
      return [
        h('h2', {}, 'Wann gehst du poschte?'), input, words,
        current && h('button.text.rot', {
          type: 'button', onclick: () => { close(); store.request('DELETE', '/api/plan'); },
        }, 'Ankündigung zurücknehmen'),
        h('div.knoepfe', {},
          h('button.text', { type: 'button', onclick: close }, 'Abbrechen'),
          h('button.text', {
            type: 'button',
            onclick: () => {
              if (!input.value) return;
              close();
              store.request('PUT', '/api/plan', { listId, at: L.nextTime(input.value).toISOString() });
            },
          }, 'Ankündigen')),
      ];
    });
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
      const edited = () => ({ ...item, ...flags, quantity: quantity.value.trim(), note: note.value.trim() });
      const changed = () => ['quantity', 'note', 'urgent', 'offer', 'optional'].some((key) => edited()[key] !== item[key]);
      return [
        // Der Fokus liegt auf dem Kopf, damit auf dem iPhone nicht sofort die Tastatur aufgeht.
        h('div.artikelkopf', { tabIndex: -1, autofocus: true }, itemImage(item.name, item.catalogKey, 40), h('h2', {}, item.name),
          // Für die Person vor dem leeren Regal.
          h('button.chip', {
            type: 'button',
            onclick: () => {
              close();
              if (changed()) store.change(edited());
              store.setMissing(item, !item.missingAt);
            },
          }, item.missingAt ? 'Doch da' : 'Nicht gefunden')),
        item.missingAt && h('p.fehler', {},
          `${L.personName(store.data(), item.missingBy)} hat das nicht gefunden, ${L.moment(item.missingAt)}`),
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
              store.change(edited());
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
