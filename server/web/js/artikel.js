// Artikel suchen oder nach Abteilung stöbern, mehrere antippen, zusammen hinzufügen.
import * as L from './logik.js';
import * as store from './store.js';
import { aisleHeading, currentList } from './liste.js';
import { aisleStyle, chip, h, header, icon, itemImage, tile } from './ui.js';

export function addView(root, go) {
  let query = '';
  let category = null;
  let ownCategory = 'Andere';
  const chosen = new Map(); // Name klein → Eintrag

  // Suchfeld und Gerüst bleiben stehen, damit beim Tippen die Tastatur offen bleibt.
  const input = h('input.suche', {
    type: 'search', placeholder: 'Artikel suchen', maxLength: 80, autocomplete: 'off', enterKeyHint: 'search',
    'aria-label': 'Artikel suchen', oninput: () => { query = input.value; render(); },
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
      const key = entry.name.toLowerCase();
      if (!chosen.delete(key) && !onList.has(key)) chosen.set(key, entry);
      render();
    };
    const tiles = (entries) => h('div.raster', {}, entries.map((entry) => {
      const here = onList.has(entry.name.toLowerCase());
      return tile({
        ...entry, info: here ? '✓ dabei' : '', chosen: chosen.has(entry.name.toLowerCase()), disabled: here,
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
    if (isNew) {
      parts.push(h('div.eigener', {}, h('b', {}, 'Eigener Artikel'),
        h('div.chips', {}, L.categories.map((c) => chip(ownCategory === c, c, () => { ownCategory = c; render(); }))),
        h('button.gross', {
          type: 'button',
          onclick: () => {
            chosen.set(own.toLowerCase(), { name: own, category: ownCategory, image: '' });
            query = input.value = '';
            render();
          },
        }, `«${own}» auswählen`)));
    }
    // Ausgewähltes Eigenes bleibt sichtbar, auch wenn die Suche wieder leer ist.
    const ownChosen = [...chosen.values()].filter((e) => !L.exact(e.name) && !recent.some((r) => r.name === e.name));
    if (!text && ownChosen.length) parts.push(h('h3.abteilung', {}, 'Neu'), tiles(ownChosen));
    if (!text && !category && recent.length) parts.push(h('h3.abteilung', {}, 'Zuletzt gekauft'), tiles(recent.slice(0, 8)));
    else if (text && ownRecent.length) parts.push(h('h3.abteilung', {}, 'Eure Artikel'), tiles(ownRecent));
    for (const name of L.categories) {
      const entries = found.filter((e) => e.category === name);
      if (entries.length) parts.push(aisleHeading(name), tiles(entries));
    }
    results.replaceChildren(...parts);

    footer.hidden = !chosen.size || !list;
    footer.replaceChildren(h('button.gross', {
      type: 'button',
      onclick: () => {
        const picked = [...chosen.values()];
        go('');
        for (const entry of picked) store.add(list.id, entry);
      },
    }, chosen.size === 1 ? '1 Artikel hinzufügen' : `${chosen.size} Artikel hinzufügen`));
  }

  render();
  return render;
}
