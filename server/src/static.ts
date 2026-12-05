/**
 * Liefert die Web-App (PWA) aus. Bilder und Schrift kommen aus der Android-App, damit es sie nur
 * einmal gibt: im Repo aus android/app/src/main, im Image aus der Kopie unter app-src/.
 * Ausgeliefert wird nur, was beim Start in dieser Liste steht; ein Pfad aus der Anfrage wird nie
 * zu einem Dateipfad zusammengesetzt.
 */
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs';
import type { IncomingMessage, ServerResponse } from 'node:http';
import { extname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const TYPES: Record<string, string> = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.webmanifest': 'application/manifest+json',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.webp': 'image/webp',
  '.ttf': 'font/ttf',
  '.txt': 'text/plain; charset=utf-8',
};

const here = (path: string) => fileURLToPath(new URL(path, import.meta.url));

function appSources(): string {
  const copied = here('../app-src/');
  return existsSync(copied) ? copied : here('../../android/app/src/main/');
}

function collect(files: Map<string, string>, folder: string, url: string, deep = false) {
  if (!existsSync(folder)) return;
  for (const entry of readdirSync(folder, { withFileTypes: true })) {
    if (entry.name.startsWith('.')) continue;
    if (entry.isDirectory()) {
      if (deep) collect(files, join(folder, entry.name), `${url}${entry.name}/`, true);
    } else if (TYPES[extname(entry.name)]) {
      files.set(url + entry.name, join(folder, entry.name));
    }
  }
}

function fileList(): Map<string, string> {
  const files = new Map<string, string>();
  const app = appSources();
  collect(files, here('../web/'), '/', true);
  collect(files, join(app, 'assets/artikel'), '/bilder/artikel/');
  collect(files, join(app, 'assets/avatare'), '/bilder/avatare/');
  collect(files, join(app, 'assets/lizenzen'), '/lizenzen/');
  collect(files, join(app, 'res/drawable-nodpi'), '/bilder/');
  collect(files, join(app, 'res/drawable-night-nodpi'), '/bilder/nacht/');
  collect(files, join(app, 'res/font'), '/schrift/');
  files.set('/js/jsqr.js', here('../node_modules/jsqr/dist/jsQR.js'));
  files.set('/', files.get('/index.html')!);
  files.set('/join', files.get('/join.html')!);
  return files;
}

const HEADERS = {
  'x-content-type-options': 'nosniff',
  'referrer-policy': 'no-referrer',
  'content-security-policy':
    "default-src 'self'; img-src 'self' data:; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'",
};

export function createStatic() {
  const files = fileList();

  /** true, wenn die Anfrage eine Datei der Web-App war und beantwortet ist. */
  return (request: IncomingMessage, response: ServerResponse, path: string): boolean => {
    if (request.method !== 'GET' && request.method !== 'HEAD') return false;
    const file = files.get(path);
    if (!file) return false;
    const info = statSync(file);
    const tag = `"${info.size.toString(36)}-${Math.floor(info.mtimeMs).toString(36)}"`;
    const picture = path.startsWith('/bilder/') || path.startsWith('/schrift/') || path.startsWith('/icons/');
    const headers = { ...HEADERS, etag: tag, 'cache-control': picture ? 'public, max-age=3600' : 'no-cache' };
    if (request.headers['if-none-match'] === tag) {
      response.writeHead(304, headers);
      response.end();
      return true;
    }
    const type = TYPES[path === '/' || path === '/join' ? '.html' : extname(path)]!;
    response.writeHead(200, { ...headers, 'content-type': type, 'content-length': info.size });
    response.end(request.method === 'HEAD' ? undefined : readFileSync(file));
    return true;
  };
}
