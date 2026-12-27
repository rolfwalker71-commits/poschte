// Die Liste: was zu holen ist, wer im Laden ist, was gerade gekauft wurde.
import * as L from './logik.js';
import * as store from './store.js';
import { aisleStyle, avatar, chip, dialog, familyOf, FAMILIES, h, icon, itemImage, press, SHOPS, shopMark, snackbar, swipeable, tile } from './ui.js';

const { details } = L;

export function currentList(data) {
  return data.lists.find((l) => l.id === store.settings.list) ?? data.lists[0];
}

/** The one place that vibrates; switched by the «Vibration» setting. */
function haptic(ms = 20) {
  if (store.settings.vibration) navigator.vibrate?.(ms);
}

function buy(item, bought) {
  haptic();
  store.setBought(item, bought);
}

const reducedMotion = () => matchMedia('(prefers-reduced-motion: reduce)').matches;

/** Bought by tap or double tap: tick, shrink and slide for 600 ms, then really mark it (no animation if motion is reduced). */
function complete(element, item) {
  if (element.dataset.busy) return;
  element.dataset.busy = '1';
  haptic();
  const finish = () => {
    store.setBought(item, true);
    snackbar(`${item.name} gekauft`, () => buy(item, false));
  };
  if (reducedMotion()) return finish();
  element.append(h('em.haken', { 'aria-hidden': 'true' }, '✓'));
  element.classList.add('erledigt');
  setTimeout(finish, 600);
}

/** Swipe results: the drag itself is the animation, so mark at once and offer undo. */
function swipedBought(item) {
  haptic();
  store.setBought(item, true);
  snackbar(`${item.name} gekauft`, () => buy(item, false));
}
function swipedDeleted(item) {
  haptic(30);
  store.remove(item);
  snackbar(`${item.name} gelöscht`, () => { haptic(); store.change(item); });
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
      !showBought && L.expiringOffers(open).map((item) => h('button.banner.aktion', {
        type: 'button', onclick: () => edit(item),
      }, h('span', {}, L.expiryNotice(item)))),
      showBought ? boughtList(data, bought)
        : open.length ? [progress(open, bought, others.length ? `${L.personName(data, others[0].userId)} ist im Laden` : ''), items(L.sortOpen(open).filter((i) => !shopFilter || !i.shop || i.shop === shopFilter), bought, data)]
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

  /** The big card on top: «12 von 20 erledigt», the estimated total and a bar split by colour family. */
  function progress(open, bought, hint) {
    const total = open.length + bought.length;
    const cents = L.priceSum(open).cents;
    // Items per colour family (open and bought), in the fixed family order; the done share is filled from the left.
    const counts = new Map();
    for (const item of [...open, ...bought]) counts.set(familyOf(item.category), (counts.get(familyOf(item.category)) ?? 0) + 1);
    let start = 0;
    const segments = [...FAMILIES, 'x'].filter((f) => counts.has(f)).map((family) => {
      const count = counts.get(family);
      const filled = Math.max(0, Math.min(1, (bought.length - start) / count));
      start += count;
      return h(`i.seg.fam-${family}`, { style: { flex: `${count} 1 0` } }, h('b', { style: { width: `${Math.round(filled * 100)}%` } }));
    });
    return h('div.held', {},
      h('div.was', {}, h('b', {}, `${bought.length} von ${total} erledigt`),
        h('span', {}, hint || (bought.length > 0 ? `${bought.length} im Wägeli` : 'Noch nichts im Wägeli'))),
      cents > 0 && h('div.summe', {}, h('small', {}, 'geschätzt'), h('b', {}, L.chf(cents))),
      h('div.segmente', { 'aria-hidden': 'true' }, segments));
  }

  function items(sorted, bought, data) {
    const mode = store.viewMode();
    if (mode === 'liste') return rows(sorted, bought);
    if (mode === 'kacheln') {
      const compact = !!store.settings.kompakt;
      return h(`div.raster.mix${compact ? '.kompakt' : ''}`, {}, sorted.map((item) => {
        const element = tile({
          name: item.name, category: item.category, image: item.catalogKey, urgent: item.urgent, shop: item.shop,
          // Compact tiles are too narrow for a price in the corner: it stays in the info line there.
          info: details(compact ? item : { ...item, price: 0 }, false), price: compact ? 0 : item.price,
          missing: !!item.missingAt,
          label: 'Gekauft', onTap: () => {}, onDouble: () => complete(element, item), onLong: () => edit(item),
        });
        return swipeable(element, { onRight: () => swipedBought(item), onLeft: () => swipedDeleted(item) });
      }));
    }
    return note(sorted);
  }

  /** The list view: rows grouped by category, bought ones greyed at the bottom under «Im Wägeli». */
  function rows(sorted, bought) {
    const groups = sorted.reduce((map, i) => map.set(i.category || 'Andere', [...(map.get(i.category || 'Andere') ?? []), i]), new Map());
    const section = (title, count, category) => aisleStyle(h('div.sektion', {}, h('i.punkt'), h('b', {}, title), h('small', {}, String(count))), category);
    return h('div.reihen', {},
      [...groups].map(([category, entries]) => [section(category, entries.length, category), entries.map((item) => row(item, false))]),
      bought.length > 0 && [section('Im Wägeli', bought.length, ''), bought.map((item) => row(item, true))]);
  }

  function row(item, isBought) {
    const info = details({ ...item, quantity: item.quantity, price: 0 }, false);
    const check = h('button.haken2', {
      type: 'button', 'aria-label': isBought ? `${item.name} zurück auf die Liste` : `${item.name} gekauft`,
      onpointerdown: (e) => e.stopPropagation(),
      onclick: (e) => { e.stopPropagation(); if (isBought) buy(item, false); else complete(element, item); },
    }, isBought ? '✓' : '');
    const element = aisleStyle(h(`div.reihe${isBought ? '.gekauft' : ''}`, {},
      h('span.rund', {}, itemImage(item.name, item.catalogKey, 40)),
      h('span.was', {}, h('b', {}, item.name), item.missingAt && h('small.weg', {}, 'nicht gefunden'), info && h('small', {}, info)),
      item.urgent && h('b.dringend', { 'aria-hidden': 'true' }, '!'),
      item.shop && shopMark(item.shop, 20),
      item.price > 0 && h('span.preis', {}, L.francs(item.price)),
      check), isBought ? '' : item.category);
    if (isBought) return element;
    press(element, () => edit(item), () => edit(item));
    return swipeable(element, { onRight: () => swipedBought(item), onLeft: () => swipedDeleted(item) });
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
