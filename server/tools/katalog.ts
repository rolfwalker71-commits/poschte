/**
 * Erzeugt web/js/katalog.js aus den Kotlin-Dateien der Android-App, damit Katalog, Gangfarben und
 * «Oft gebraucht» nur dort gepflegt werden. Nach Änderungen: npm run katalog (ein Test prüft es).
 */
import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const here = (path: string) => fileURLToPath(new URL(path, import.meta.url));
const kotlin = (name: string) =>
  readFileSync(here(`../../android/app/src/main/java/ch/rolfwalker/poschte/core/${name}.kt`), 'utf8');

export const TARGET = here('../web/js/katalog.js');

export function build(): string {
  const catalog = kotlin('Catalog');
  const special = catalog.slice(catalog.indexOf('val pictures'), catalog.indexOf('private fun picture'));
  const pictures = Object.fromEntries([...special.matchAll(/"([^"]+)" to "([a-z0-9_]+)"/g)].map((m) => [m[1], m[2]]));
  const raw = catalog.slice(catalog.indexOf('val raw'), catalog.indexOf('val categories'));
  const groups = [...raw.matchAll(/^\s*"([^"]+)" to "([^"]+)",$/gm)].map((m) => [m[1], m[2]!.split(',')]);
  const aisles = [...kotlin('Aisle').matchAll(
    /Aisle\("([^"]*)", "([^"]*)", "([^"]*)", 0xFF([0-9A-F]{6}), 0xFF([0-9A-F]{6})\)/g,
  )].map(([, category, label, image, light, dark]) => ({ category, label, image, light: `#${light}`, dark: `#${dark}` }));
  const basics = [...kotlin('Frequent').match(/val basics = listOf\(([^)]*)\)/)![1]!.matchAll(/"([^"]+)"/g)].map((m) => m[1]);
  const other = aisles.pop()!;
  if (groups.length !== aisles.length || other.category !== 'Andere') {
    throw new Error('Catalog.kt oder Aisle.kt haben eine andere Form als erwartet.');
  }
  const json = (value: unknown) => JSON.stringify(value);
  return [
    '// Erzeugt von tools/katalog.ts aus der Android-App. Nicht von Hand ändern.',
    `export const pictures = ${json(pictures)};`,
    `export const groups = ${json(groups)};`,
    `export const aisles = ${json(aisles)};`,
    `export const other = ${json(other)};`,
    `export const basics = ${json(basics)};`,
    '',
  ].join('\n');
}

if (process.argv[1] === fileURLToPath(import.meta.url)) writeFileSync(TARGET, build());
