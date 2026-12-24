// Bausteine der Oberfläche. Texte von Menschen landen nur als Textknoten in der Seite, nie als HTML.
import { aisle, aisles, exact } from './logik.js';

/** h('div.klasse', { onclick }, kind, 'Text') */
export function h(selector, props = {}, ...children) {
  const [tag, ...classes] = selector.split('.');
  const element = document.createElement(tag || 'div');
  if (classes.length) element.className = classes.join(' ');
  for (const [key, value] of Object.entries(props ?? {})) {
    if (value === undefined || value === null || value === false) continue;
    if (key === 'style') Object.assign(element.style, value);
    else if (key in element && !key.startsWith('aria')) element[key] = value;
    else element.setAttribute(key, value === true ? '' : value);
  }
  element.append(...children.flat(Infinity).filter((c) => c !== null && c !== undefined && c !== false));
  return element;
}

function svg(tag, attributes, ...children) {
  const element = document.createElementNS('http://www.w3.org/2000/svg', tag);
  for (const [key, value] of Object.entries(attributes)) element.setAttribute(key, value);
  element.append(...children);
  return element;
}

const ICONS = {
  back: 'M15 5l-7 7 7 7M8 12h12',
  plus: 'M12 5v14M5 12h14',
  basket: 'M3 10h18l-2 9H5zM8 10l4-6 4 6',
  gear: 'M19.2 10.2L21.9 10.4L21.9 13.6L19.2 13.8L18.3 15.8L20.1 17.9L17.9 20.1L15.8 18.3L13.8 19.2L13.6 21.9L10.4 21.9L10.2 19.2L8.2 18.3L6.1 20.1L3.9 17.9L5.7 15.8L4.8 13.8L2.1 13.6L2.1 10.4L4.8 10.2L5.7 8.2L3.9 6.1L6.1 3.9L8.2 5.7L10.2 4.8L10.4 2.1L13.6 2.1L13.8 4.8L15.8 5.7L17.9 3.9L20.1 6.1L18.3 8.2zM12 8.8a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4z',
  history: 'M4 12a8 8 0 1 0 2.5-5.8M4 4v4h4M12 8v4.500l3 2',
  shop: 'M4 9l1.500-5h13L20 9M4 9a2.670 2.670 0 0 0 5.330 0 2.670 2.670 0 0 0 5.340 0 2.670 2.670 0 0 0 5.330 0M5.500 12v8h13v-8M10 20v-4h4v4',
  share: 'M12 15V3M8 6.500L12 2.500l4 4M7 10H5v11h14V10h-2',
};
export const icon = (name, size = 24) => svg('svg', {
  viewBox: '0 0 24 24', width: size, height: size, fill: 'none', stroke: 'currentColor', 'stroke-width': 2,
  'stroke-linecap': 'round', 'stroke-linejoin': 'round', 'aria-hidden': 'true',
}, svg('path', { d: ICONS[name] }));

export function qrImage({ size, path }) {
  return svg('svg', {
    viewBox: `-3 -3 ${size + 6} ${size + 6}`, class: 'qr', role: 'img', 'aria-label': 'QR-Code der Einladung',
    'shape-rendering': 'crispEdges',
  }, svg('rect', { x: -3, y: -3, width: size + 6, height: size + 6, fill: '#fff' }), svg('path', { d: path, fill: '#000' }));
}

/** Farbe einer Abteilung für hell und dunkel; das Stylesheet wählt. */
export function aisleStyle(element, category) {
  const colours = aisle(category);
  element.style.setProperty('--hell', colours.light);
  element.style.setProperty('--dunkel', colours.dark);
  element.classList.add('gang');
  // Die drei Tonfarben der Palette reihum, je Gang eine; Android macht es genauso.
  const index = aisles.findIndex((a) => a.category === category);
  element.classList.add(index < 0 ? 'tonx' : `ton${index % 3}`);
  return element;
}

export function itemImage(name, catalogKey, size) {
  const key = catalogKey || exact(name)?.image;
  const box = h('span.bild', { style: { width: `${size}px`, height: `${size}px` } });
  // Eigene Artikel und unbekannte Bilder: Korb mit Fragezeichen.
  const unknown = () => { if (!box.querySelector('img[data-u]')) box.replaceChildren(h('img', { src: '/bilder/artikel/unbekannt.webp', alt: '', draggable: false, 'data-u': '1' })); };
  if (key) box.append(h('img', { src: `/bilder/artikel/${key}.webp`, alt: '', draggable: false, onerror: unknown }));
  else unknown();
  return box;
}

const LETTERS = ['#0E7C7B', '#C0476B', '#6D4A9A', '#2F6F9F', '#B0413E'];

export function avatar(name, key, size = 36) {
  const style = { width: `${size}px`, height: `${size}px` };
  if (key) return h('img.avatar', { src: `/bilder/avatare/${key}.webp`, alt: '', style, draggable: false });
  const sum = [...name].reduce((n, c) => n + c.codePointAt(0), 0);
  return h('span.avatar.buchstabe', {
    style: { ...style, background: LETTERS[sum % LETTERS.length], fontSize: `${size * 0.4}px` }, 'aria-hidden': 'true',
  }, name.slice(0, 1).toUpperCase());
}

/** Kurzer Druck wählt, langer Druck bearbeitet; mit onDouble zählt erst das Doppeltippen (ein einzelnes Tippen tut nichts). */
export function press(element, onTap, onLong, onDouble) {
  let last = 0;
  let timer = null;
  let long = false;
  let from = null;
  const cancel = () => clearTimeout(timer);
  element.addEventListener('pointerdown', (e) => {
    long = false;
    from = [e.clientX, e.clientY];
    if (onLong) timer = setTimeout(() => { long = true; onLong(); }, 500);
  });
  element.addEventListener('pointermove', (e) => {
    if (from && Math.hypot(e.clientX - from[0], e.clientY - from[1]) > 10) cancel();
  });
  for (const type of ['pointerup', 'pointercancel', 'pointerleave']) element.addEventListener(type, cancel);
  element.addEventListener('contextmenu', (e) => {
    e.preventDefault();
    cancel();
    if (onLong && !long) { long = true; onLong(); }
  });
  element.addEventListener('click', (e) => {
    if (!long) {
      if (!onDouble) onTap();
      else if (e.detail === 0 || Date.now() - last < 400) { last = 0; onDouble(); } else last = Date.now();
    }
    long = false;
  });
  return element;
}

/** Läden, bei denen ein Artikel gekauft werden soll: Name, Zeichen (Buchstaben) und Farbe der Marke. */
export const SHOPS = [
  { name: 'Migros', label: 'M', color: '#FF6600' }, { name: 'Coop', label: 'coop', color: '#E3000F' },
  { name: 'Aldi', label: 'ALDI', color: '#00005F' }, { name: 'Lidl', label: 'Lidl', color: '#0050AA', round: true },
  { name: 'Denner', label: 'D', color: '#E30613' }, { name: 'Volg', label: 'V', color: '#00843D' },
  { name: 'Landi', label: 'L', color: '#00A650' },
];

/** Das kleine Zeichen eines Ladens; ein eigener Laden zeigt seinen ersten Buchstaben. */
export function shopMark(name, size = 24) {
  const brand = SHOPS.find((s) => s.name.toLowerCase() === name.trim().toLowerCase())
    ?? { label: name.trim().slice(0, 1).toUpperCase(), color: '#5E5E5E' };
  const mark = h(`span.ladenzeichen${brand.round ? '.rund' : ''}${brand.label.length > 2 ? '.lang' : ''}`, { role: 'img', 'aria-label': name }, brand.label);
  mark.style.setProperty('--z', `${size}px`);
  mark.style.background = brand.color;
  return mark;
}

export function tile({ name, category, image, info = '', urgent = false, shop = '', missing = false, chosen = false, disabled = false, label, onTap, onLong, onDouble }) {
  const element = h(`button.kachel${chosen ? '.gewaehlt' : ''}${missing ? '.fehlt' : ''}`, {
    type: 'button', disabled, 'aria-label': [label, name, missing ? 'nicht gefunden' : '', info, urgent ? 'dringend' : '', shop ? `bei ${shop}` : ''].filter(Boolean).join(', '),
    'aria-pressed': chosen ? 'true' : undefined,
  }, itemImage(name, image, 58),
  h('span.kacheltext', {}, h('span.name', {}, name), missing && h('small.weg', {}, 'nicht gefunden'), info && h('small', {}, info)),
  urgent && h('b.dringend', { 'aria-hidden': 'true' }, '!'), shop && shopMark(shop, 24));
  if (onTap) press(element, onTap, onLong, onDouble);
  return aisleStyle(element, category);
}

/** Logo und Schriftzug, darunter der grosse Titel. Auf jeder Ansicht gleich. */
export function header({ title, onBack, onTitle, trailing = [], beside, below, klasse = '' } = {}) {
  return h('header', {},
    h(`div.kopf${klasse ? `.${klasse}` : ''}`, {},
      h('div.marke', {},
        onBack && h('button.nackt', { type: 'button', onclick: onBack, 'aria-label': 'Zurück' }, icon('back')),
        h('img.logo', { src: '/bilder/logo.png', alt: '' }),
        h('span.wort', {}, 'Poschte', h('i', {}, '!')),
        h('span.rechts', {}, trailing)),
      title && h('div.titelzeile', {},
        h('h1', { onclick: onTitle }, title), beside),
      below));
}

export const personPill = (name, key) => h('span.pille', {}, avatar(name, key, 26), name);

export const chip = (selected, label, onclick) =>
  h(`button.chip${selected ? '.an' : ''}`, { type: 'button', onclick, 'aria-pressed': String(selected) }, label);

// ---------- Dialoge ----------

/** Zeigt einen Dialog; build bekommt die Funktion zum Schliessen. */
export function dialog(build, { sheet = false, onClose } = {}) {
  const element = h(`dialog${sheet ? '.blatt' : ''}`);
  const close = () => element.close();
  element.addEventListener('close', () => { element.remove(); onClose?.(); });
  element.addEventListener('click', (e) => { if (e.target === element) close(); });
  element.append(h('div.inhalt', {}, build(close)));
  document.body.append(element);
  element.showModal();
  return close;
}

export function askName(title, initial, confirm, done) {
  dialog((close) => {
    const input = h('input', { value: initial, maxLength: 40, required: true, 'aria-label': title, autocomplete: 'off' });
    return h('form', {
      onsubmit: (e) => {
        e.preventDefault();
        if (!input.value.trim()) return;
        close();
        done(input.value.trim());
      },
    }, h('h2', {}, title), input, h('div.knoepfe', {},
      h('button.text', { type: 'button', onclick: close }, 'Abbrechen'), h('button.text', {}, confirm)));
  });
}

export function confirmAction(title, text, confirm, done) {
  dialog((close) => [
    h('h2', {}, title), h('p', {}, text),
    h('div.knoepfe', {},
      h('button.text', { type: 'button', onclick: close }, 'Abbrechen'),
      h('button.text.rot', { type: 'button', onclick: () => { close(); done(); } }, confirm)),
  ]);
}

const AVATARS = ['m', 'f', 'b', 'g'].flatMap((group) => [1, 2, 3, 4, 5].map((n) => `${group}${n}`));

export function pickAvatar(name, selected, done) {
  dialog((close) => [
    h('h2', {}, 'Dein Bild'),
    h('div.avatare', {}, [...AVATARS, ''].map((key) => h(`button.nackt${key === selected ? '.an' : ''}`, {
      type: 'button', 'aria-label': key ? `Avatar ${key}` : 'Anfangsbuchstabe',
      onclick: () => { close(); done(key); },
    }, avatar(name, key, 56)))),
    h('div.knoepfe', {}, h('button.text', { type: 'button', onclick: close }, 'Abbrechen')),
  ]);
}
