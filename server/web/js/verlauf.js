// Verlauf: was auf dieser Liste wann und von wem gekauft wurde. Antippen setzt es wieder auf die Liste.
import * as L from './logik.js';
import * as store from './store.js';
import { currentList } from './liste.js';
import { aisleStyle, avatar, h, header, icon, itemImage } from './ui.js';

export function historyView(root, go) {
  let query = '';
  let loaded = null;
  let failed = false;
  const list = currentList(store.data());

  // Das Suchfeld bleibt stehen, damit beim Tippen die Tastatur offen bleibt.
  const input = h('input.suche', {
    type: 'search', placeholder: 'Wann haben wir … gekauft?', maxLength: 80, autocomplete: 'off', enterKeyHint: 'search',
    'aria-label': 'Im Verlauf suchen', oninput: () => { query = input.value; render(); },
  });
  const body = h('main.rollt');
  root.replaceChildren(header({ title: 'Verlauf', onBack: () => go(''), below: input }), body);

  function render() {
    const data = store.data();
    // Ohne Antwort kennt das Gerät immerhin die letzten Einkäufe.
    const items = loaded ?? (list ? L.boughtItems(data, list.id) : []);
    const onList = new Set(list ? L.openItems(data, list.id).map((i) => i.name.toLowerCase()) : []);
    const days = L.historyDays(items, query);
    body.replaceChildren(...[
      list && h('p.leise', {}, `Liste «${list.name}»`),
      failed && h('p.fehler', {}, 'Keine Verbindung: hier stehen nur die letzten Einkäufe.'),
      !days.length && (loaded || failed) && h('p.mitte', {}, query ? 'Dazu steht nichts im Verlauf.' : 'Noch nichts gekauft.'),
      ...days.flatMap(([day, entries]) => [h('h3.abteilung', {}, day), h('div.zeilen', {}, entries.map((item) => {
        const there = onList.has(item.name.toLowerCase());
        const buyer = L.personName(data, item.boughtBy);
        const title = item.quantity ? `${item.name}, ${item.quantity}` : item.name;
        return aisleStyle(h('button.eintrag.vergangen', {
          type: 'button', disabled: there,
          'aria-label': `${title}, ${buyer}, ${L.time(item.boughtAt)}, ${there ? 'steht auf der Liste' : 'wieder auf die Liste'}`,
          onclick: () => store.add(list.id, { name: item.name, category: item.category, image: item.catalogKey }),
        },
        itemImage(item.name, item.catalogKey, 40),
        h('span', {}, h('b', {}, title),
          h('small', {}, avatar(buyer, L.person(data, item.boughtBy)?.avatar, 20), `${buyer}, ${L.time(item.boughtAt)}`)),
        there ? h('i', { 'aria-hidden': 'true' }, '✓') : icon('plus')), item.category);
      }))]),
    ].filter(Boolean));
  }

  render();
  if (list) {
    store.api('GET', `/api/lists/${list.id}/history`)
      .then((answer) => { loaded = answer.items; })
      .catch(() => { failed = true; })
      .finally(render);
  }
  return render;
}
