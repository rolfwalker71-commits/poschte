// Artikel suchen oder nach Abteilung stöbern. Jedes Antippen schreibt den Artikel sofort auf die Liste und
// die Ansicht bleibt, damit mehrere nacheinander gehen; nochmals Antippen nimmt ihn wieder weg.
import * as L from './logik.js';
import * as store from './store.js';
import { aisleHeading, currentList } from './liste.js';
import { aisleStyle, chip, h, header, icon, itemImage, tile } from './ui.js';

export function addView(root, go, { write: writing = false } = {}) {
  let query = '';
  let category = null;
  let ownCategory = 'Andere';
  const added = new Map(); // in diesem Besuch geschrieben: Name klein → { id, entry }
  let write = () => {};

  // Suchfeld und Gerüst bleiben stehen, damit beim Tippen die Tastatur offen bleibt.
  const input = h('input.suche', {
    type: 'search', placeholder: 'Artikel suchen', maxLength: 80, autocomplete: 'off', enterKeyHint: 'send',
    'aria-label': 'Artikel suchen', oninput: () => { query = input.value; render(); },
    onkeydown: (e) => { if (e.key === 'Enter') { e.preventDefault(); write(); } },
  });
  const buttons = h('div.gaenge');
  const results = h('div.treffer');
  const body = h('main.rollt', {}, buttons, results);
  const footer = h('div.unten');
  root.replaceChildren(header({ onBack: () => go(''), below: input }), body, footer);

  function aisleButton(label, image, colourOf, value) {
    const picture = image ? itemImage(label, image, 42) : icon('basket', 28);
    const box = h('span', {}, picture);
    return h(`button.gangknopf${category === value ? '.an' : ''}`, {
      type: 'button', 'aria-pressed': String(category === value),
      onclick: () => { category = value; render(); body.scrollTop = 0; },
    }, colourOf ? aisleStyle(box, colourOf) : box, label);
  }

  function render() {
    const data = store.data();
    const list = currentList(data);
    const onList = new Set(list ? L.openItems(data, list.id).map((i) => i.name.toLowerCase()) : []);
    // Was die Gruppe schon gekauft hat, auch Eigenes.
    const seen = new Set();
    const recent = (list ? L.boughtItems(data, list.id) : [])
      .filter((i) => !seen.has(i.name.toLowerCase()) && seen.add(i.name.toLowerCase()))
      .map((i) => ({ name: i.name, category: i.category, image: i.catalogKey }));
    const text = query.trim();
    const own = text ? (text[0].toUpperCase() + text.slice(1)).slice(0, 80) : '';
    const isNew = own && !L.exact(own) && !recent.some((e) => e.name.toLowerCase() === own.toLowerCase());

    const toggle = (entry) => {
      if (!list) return;
      const key = entry.name.toLowerCase();
      const mine = added.get(key);
      if (mine) {
        added.delete(key);
        store.remove({ id: mine.id });
      } else if (!onList.has(key)) {
        // Zuerst merken: das Hinzufügen zeichnet die Ansicht sofort neu.
        const written = { id: null, entry };
        added.set(key, written);
        written.id = store.add(list.id, entry);
      }
      // Bereit für das nächste Wort.
      query = input.value = '';
      render();
    };
    // Die Eingabetaste schreibt auf, was getippt wurde.
    write = () => {
      if (!text) return;
      const entry = L.exact(text) ?? recent.find((e) => e.name.toLowerCase() === text.toLowerCase())
        ?? { name: own, category: ownCategory, image: '' };
      if (added.has(entry.name.toLowerCase())) {
        query = input.value = '';
        render();
      } else toggle(entry);
    };
    const tiles = (entries) => h('div.raster', {}, entries.map((entry) => {
      const mine = added.has(entry.name.toLowerCase());
      const here = !mine && onList.has(entry.name.toLowerCase());
      return tile({
        ...entry, info: here || mine ? '✓ dabei' : '', chosen: mine, disabled: here,
        onTap: () => toggle(entry),
      });
    }));

    const scrolled = buttons.scrollLeft;
    buttons.hidden = !!text;
    buttons.replaceChildren(aisleButton('Alle', '', null, null),
      ...L.aisles.map((a) => aisleButton(a.label, a.image, a.category, a.category)));
    buttons.scrollLeft = scrolled;

    const found = L.search(text).filter((e) => text || !category || e.category === category);
    const ownRecent = recent.filter((e) => !L.exact(e.name) && (!text || e.name.toLowerCase().includes(text.toLowerCase())));
    const parts = [];
    const ownItem = () => parts.push(h('div.eigener', {}, h('b', {}, 'Eigener Artikel'),
        h('div.chips', {}, L.categories.map((c) => chip(ownCategory === c, c, () => { ownCategory = c; render(); }))),
        h('button.gross', {
          type: 'button',
          onclick: () => toggle({ name: own, category: ownCategory, image: '' }),
        }, `«${own}» dazuschreiben`)));
    // Treffer zuerst: neben der Tastatur ist wenig Platz.
    if (isNew && !found.length) ownItem();
    // Eben geschriebenes Eigenes bleibt sichtbar, auch wenn die Suche wieder leer ist.
    const ownAdded = [...added.values()].map((a) => a.entry)
      .filter((e) => !L.exact(e.name) && !recent.some((r) => r.name === e.name));
    if (!text && ownAdded.length) parts.push(h('h3.abteilung', {}, 'Neu'), tiles(ownAdded));
    if (!text && !category && recent.length) parts.push(h('h3.abteilung', {}, 'Zuletzt gekauft'), tiles(recent.slice(0, 8)));
    else if (text && ownRecent.length) parts.push(h('h3.abteilung', {}, 'Eure Artikel'), tiles(ownRecent));
    for (const name of L.categories) {
      const entries = found.filter((e) => e.category === name);
      if (entries.length) parts.push(aisleHeading(name), tiles(entries));
    }
    if (isNew && found.length) ownItem();
    results.replaceChildren(...parts);

    footer.hidden = !added.size;
    footer.replaceChildren(h('button.gross', { type: 'button', onclick: () => go('') },
      `Fertig, ${added.size} dazugeschrieben`));
  }

  render();
  // Noch im selben Antippen, sonst öffnet das iPhone keine Tastatur.
  if (writing) input.focus();
  return render;
}
