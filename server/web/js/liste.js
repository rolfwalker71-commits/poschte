// Die Liste: was zu holen ist, wer im Laden ist, was gerade gekauft wurde.
import * as L from './logik.js';
import * as store from './store.js';
import { aisleStyle, avatar, chip, dialog, h, icon, itemImage, press, SHOPS, shopMark, tile } from './ui.js';

const { details } = L;

export function currentList(data) {
  return data.lists.find((l) => l.id === store.settings.list) ?? data.lists[0];
}

function buy(item, bought) {
  if (store.settings.vibration) navigator.vibrate?.(20);
  store.setBought(item, bought);
}

let escape = null;

export function listView(root, go) {
  // «Im Wägeli» zeigt statt der offenen Artikel, was gerade gekauft wurde.
  let showBought = false;
  let menuOpen = false;
  let shopFilter = '';
  let watcher = null;
  // Escape schliesst das Menü; beim erneuten Aufbau der Ansicht den alten Zuhörer ersetzen.
  if (escape) document.removeEventListener('keydown', escape);
  escape = (e) => { if (e.key === 'Escape' && menuOpen && root.isConnected) { menuOpen = false; render(); } };
  document.addEventListener('keydown', escape);

  function render() {
    const scroll = root.querySelector('.rollt')?.scrollTop ?? 0;
    const data = store.data();
    const me = data.me?.id ?? store.state.session.userId;
    const list = currentList(data);
    const group = data.groups.find((g) => g.id === list?.groupId);
    const there = data.shopping.some((s) => s.listId === list?.id && s.userId === me);
    const plans = list ? L.plans(data, list.id) : [];
    const mine = plans.find((p) => p.userId === me);

    const offen = h('span.offen', { hidden: true });
    const top = h('header', {}, h('div.kopf.liste', {}, h('div.titelzeile', {},
      h('h1', { onclick: () => go('gruppen') }, group?.name ?? (list ? 'Privat' : 'Poschte!')),
      group && h('button.stapel', {
        type: 'button', onclick: () => go('gruppen'), 'aria-label': `Gruppen: ${group.members.map((m) => m.name).join(', ')}`,
      }, group.members.slice(0, 5).map((m) => avatar(m.name, m.avatar, 28)),
      group.members.length > 5 && h('span.mehr', { 'aria-hidden': 'true' }, `+${group.members.length - 5}`)),
      offen,
      !group && h('button.nackt.gruppenknopf', { type: 'button', onclick: () => go('gruppen') }, 'Gruppen'),
      h('button.nackt.zahnrad', { type: 'button', onclick: () => go('einstellungen'), 'aria-label': 'Einstellungen' }, icon('gear')))));

    const chips = data.lists.length > 1 && h('div.chips', {}, data.lists.map((entry) => {
      const owner = data.groups.find((g) => g.id === entry.groupId)?.name ?? 'privat';
      const ambiguous = data.groups.length > 1 || !entry.groupId;
      return chip(entry.id === list?.id, ambiguous ? `${entry.name} (${owner})` : entry.name,
        () => store.setSetting('list', entry.id));
    }));

    // Wer in einem Laden steht, sieht, was dort hingehört (und was egal wo gekauft werden darf).
    const shopsOnList = list ? [...new Set(L.openItems(data, list.id).map((i) => i.shop).filter(Boolean))] : [];
    if (!shopsOnList.includes(shopFilter)) shopFilter = '';
    const shopChips = shopsOnList.length > 0 && h('div.chips', {}, chip(shopFilter === '', 'Alle', () => { shopFilter = ''; render(); }),
      shopsOnList.map((name) => {
        const button = chip(shopFilter === name, name, () => { shopFilter = shopFilter === name ? '' : name; render(); });
        button.prepend(shopMark(name, 18));
        return button;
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
    const body = h('main.rollt.mitleiste', {},
      chips, shopChips, notices,
      others.map((s) => h('div.banner', {},
        avatar(L.personName(data, s.userId), L.person(data, s.userId)?.avatar, 28),
        `${L.personName(data, s.userId)} ist seit ${L.moment(s.since)} im Laden`)),
      plans.filter((p) => p.userId !== me).map((p) => h('div.banner', {},
        avatar(L.personName(data, p.userId), L.person(data, p.userId)?.avatar, 28),
        `${L.personName(data, p.userId)} geht ${L.planWords(p.at)} poschte`)),
      // Aktionen, die bald enden: antippen öffnet den Artikel.
      !showBought && L.expiringOffers(open).map((item) => h('button.banner.ton1.aktion', {
        type: 'button', onclick: () => edit(item),
      }, h('span', {}, L.expiryNotice(item)))),
      showBought ? boughtList(data, bought)
        : open.length ? [progress(open.length, bought.length, others.length ? `${L.personName(data, others[0].userId)} ist im Laden` : '', L.priceLine(open)), items(L.sortOpen(open).filter((i) => !shopFilter || !i.shop || i.shop === shopFilter))]
          : done(data, list.id, bought.length > 0));

    root.replaceChildren(...[
      top, body, bar(bought.length, !!list.groupId, there || !!mine), ...(menuOpen && list.groupId ? shopMenu(list, there, mine) : []),
    ].filter(Boolean));
    body.scrollTop = scroll;
    watchProgress(body, offen, open.length);
  }

  /** Sobald die Fortschrittszeile aus dem Bild gerollt ist, zeigt die Titelzeile die Zahl der offenen Artikel. */
  function watchProgress(body, offen, count) {
    watcher?.disconnect();
    watcher = null;
    const target = body.querySelector('.held');
    if (!target || showBought || !('IntersectionObserver' in window)) return;
    offen.textContent = `${count} offen`;
    watcher = new IntersectionObserver(([entry]) => { offen.hidden = entry.isIntersecting; }, { root: body, threshold: 0 });
    watcher.observe(target);
  }

  /** «Ich bin im Laden» und «Ich gehe um …» wohnen in einem kleinen Menü über der schwebenden Leiste. */
  function shopMenu(list, there, mine) {
    const close = () => { menuOpen = false; render(); };
    return [
      h('button.schleier', { type: 'button', tabIndex: -1, 'aria-label': 'Menü schliessen', onclick: close }),
      h('div.laden-menu', { role: 'menu' },
        h('button.menueintrag', {
          type: 'button', role: 'menuitem',
          onclick: () => { menuOpen = false; (there ? store.request('DELETE', '/api/shopping') : store.request('PUT', '/api/shopping', { listId: list.id })); render(); },
        }, there ? 'Ich bin im Laden ✓' : 'Ich bin im Laden'),
        // Vorher sagen, wann man geht, damit die anderen noch etwas ergänzen können.
        !there && h('button.menueintrag', {
          type: 'button', role: 'menuitem', onclick: () => { menuOpen = false; render(); announce(list.id, mine?.at); },
        }, mine ? `Ich gehe ${L.planned(mine.at)} ✓` : 'Ich gehe um …')),
    ];
  }

  /** Die grosse Karte oben: was noch zu holen ist, dazu ein Ring, der sich mit jedem Artikel im Wägeli füllt. */
  function progress(open, bought, hint, price) {
    const share = bought / (open + bought);
    const ring = h('div.ring', { 'aria-hidden': 'true' });
    ring.style.setProperty('--anteil', String(Math.round(share * 100)));
    return h('div.held', {},
      h('div.was', {}, h('b', {}, `${open} noch zu holen`), h('span', {}, [hint || (bought > 0 ? `${bought} im Wägeli` : 'Noch nichts im Wägeli'), price].filter(Boolean).join(' · '))),
      h('div.ringbox', { 'aria-hidden': 'true' }, ring, `${bought}/${open + bought}`));
  }

  function items(sorted) {
    if (store.settings.kacheln !== false) {
      return h(`div.raster.mix${store.settings.kompakt ? '.kompakt' : ''}`, {}, sorted.map((item) => tile({
        name: item.name, category: item.category, image: item.catalogKey, info: details(item, false), urgent: item.urgent, shop: item.shop,
        missing: !!item.missingAt,
        label: 'Gekauft', onTap: () => {}, onDouble: () => buy(item, true), onLong: () => edit(item),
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
          () => {}, () => edit(item), () => buy(item, true));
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
  function boughtList(data, bought) {
    if (!bought.length) return h('p.hinweis', {}, 'Noch nichts im Wägeli.');
    return h('div.gekauftliste', {}, bought.map((item) => {
      const buyer = L.personName(data, item.boughtBy);
      return h('button.eintrag', { type: 'button', onclick: () => buy(item, false), 'aria-label': `${item.name} zurück auf die Liste` },
        itemImage(item.name, item.catalogKey, 40), h('s', {}, item.name), avatar(buyer, L.person(data, item.boughtBy)?.avatar, 24),
        h('span', {}, `${buyer}, ${L.moment(item.boughtAt)}`));
    }));
  }

  /** Die Leiste, die über der Liste schwebt: Ansicht, Verlauf und der runde Knopf zum Hinzufügen. */
  function bar(count, grouped, active) {
    const segment = (label, on, value) => h(`button.segment${on ? '.an' : ''}`, {
      type: 'button', 'aria-pressed': String(on), onclick: () => { showBought = value; render(); },
    }, label);
    return h('nav.schweber', { 'aria-label': 'Ansicht' },
      segment('Offen', !showBought, false),
      segment(count > 0 ? `Im Wägeli · ${count}` : 'Im Wägeli', showBought, true),
      h('button.nackt', { type: 'button', onclick: () => go('verlauf'), 'aria-label': 'Verlauf' }, icon('history')),
      grouped && h(`button.nackt.ladenknopf${active ? '.an' : ''}`, {
        type: 'button', 'aria-label': 'Laden', 'aria-haspopup': 'menu', 'aria-expanded': String(menuOpen),
        onclick: () => { menuOpen = !menuOpen; render(); },
      }, icon('shop')),
      h('button.plusrund', { type: 'button', onclick: () => go('artikel'), 'aria-label': 'Artikel hinzufügen' }, icon('plus', 26)));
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
      const price = h('input', {
        value: item.price > 0 ? L.francs(item.price) : '', inputMode: 'decimal', maxLength: 10, autocomplete: 'off', placeholder: '0.00',
      });
      price.addEventListener('input', () => price.removeAttribute('aria-invalid'));
      const repeat = { days: item.repeatDays ?? 0 };
      const repeatChips = h('div.chips.umbruch', {}, [['Nie', 0], ['Jede Woche', 7], ['Alle 2 Wochen', 14], ['Jeden Monat', 28]].map(([label, days]) => {
        const button = chip(repeat.days === days, label, () => {
          repeat.days = days;
          for (const other of repeatChips.children) {
            const on = other === button;
            other.classList.toggle('an', on);
            other.setAttribute('aria-pressed', String(on));
          }
        });
        return button;
      }));
      const buyAt = { value: item.shop ?? '' };
      const buyChips = h('div.chips', {}, [chip(false, 'Egal', () => pick('')), ...SHOPS.map((s) => chip(false, s.name, () => pick(s.name)))]);
      const pick = (name) => {
        buyAt.value = name;
        [...buyChips.children].forEach((button, index) => {
          const on = (index === 0 ? '' : SHOPS[index - 1].name) === name;
          button.classList.toggle('an', on);
          button.setAttribute('aria-pressed', String(on));
        });
      };
      pick(buyAt.value);
      const shop = h('input', { value: item.offerShop ?? '', maxLength: 40, autocomplete: 'off' });
      const until = h('input', { type: 'date', value: item.offerUntil ?? '', 'aria-label': 'Gültig bis' });
      const offerFields = h('div.aktionsfelder', { hidden: !flags.offer },
        h('label', {}, 'Laden', shop),
        h('div.chips.umbruch', {}, ['Migros', 'Coop', 'Denner', 'Aldi', 'Lidl', 'Volg'].map((name) =>
          chip(false, name, () => { shop.value = name; }))),
        h('label', {}, 'Gültig bis', h('span.datum', {}, until,
          h('button.chip', { type: 'button', onclick: () => { until.value = ''; } }, 'Löschen'))));
      const flag = (key, label) => {
        const button = chip(flags[key], label, () => {
          flags[key] = !flags[key];
          if (key === 'offer') offerFields.hidden = !flags.offer;
          button.classList.toggle('an', flags[key]);
          button.setAttribute('aria-pressed', String(flags[key]));
        });
        return button;
      };
      // Ein unlesbarer Preis bleibt, wie er war; gespeichert wird dann nicht.
      const edited = () => ({
        ...item, ...flags, quantity: quantity.value.trim(), note: note.value.trim(),
        price: L.parsePrice(price.value) ?? item.price ?? 0, repeatDays: repeat.days,
        offerShop: shop.value.trim(), offerUntil: until.value, shop: buyAt.value,
      });
      const empty = { quantity: '', note: '', urgent: false, offer: false, optional: false, price: 0, repeatDays: 0, offerShop: '', offerUntil: '', shop: '' };
      const changed = () => Object.entries(empty).some(([key, fallback]) => edited()[key] !== (item[key] ?? fallback));
      return [
        // Der Fokus liegt auf dem Kopf, damit auf dem iPhone nicht sofort die Tastatur aufgeht.
        aisleStyle(h('div.artikelkopf', { tabIndex: -1, autofocus: true }, itemImage(item.name, item.catalogKey, 64), h('h2', {}, item.name),
          // Für die Person vor dem leeren Regal.
          h('button.chip', {
            type: 'button',
            onclick: () => {
              close();
              if (changed()) store.change(edited());
              store.setMissing(item, !item.missingAt);
            },
          }, item.missingAt ? 'Doch da' : 'Nicht gefunden')), item.category),
        item.missingAt && h('p.fehler', {},
          `${L.personName(store.data(), item.missingBy)} hat das nicht gefunden, ${L.moment(item.missingAt)}`),
        h('label', {}, 'Menge', quantity),
        h('div.chips', {}, ['1', '2', '4', '500 g', '1 kg', '1 l'].map((value) =>
          chip(false, value, () => { quantity.value = value; }))),
        h('label', {}, 'Beschreibung', note),
        h('b.etikett', {}, 'Kaufen bei'), buyChips,
        h('label', {}, 'Preis (CHF)', price),
        h('div.chips', {}, flag('urgent', 'Dringend'), flag('offer', 'Aktion'), flag('optional', 'Wenn’s passt')),
        offerFields,
        h('b.etikett', {}, 'Wiederholen'), repeatChips,
        h('div.abschluss', {},
          h('button.text.rot', { type: 'button', onclick: () => { close(); store.remove(item); } }, 'Entfernen'),
          h('button.gross', {
            type: 'button',
            onclick: () => {
              if (L.parsePrice(price.value) === null) {
                price.setAttribute('aria-invalid', 'true');
                price.focus();
                return;
              }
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
