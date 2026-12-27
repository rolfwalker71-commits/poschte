import { createServer, type IncomingMessage, type ServerResponse } from 'node:http';
import type { DatabaseSync } from 'node:sqlite';
import { authenticate, photoByToken, reopenDue, routes, type Context } from './api.ts';
import { ApiError } from './core.ts';
import { createNotifier } from './notify.ts';
import { createPush, type Push } from './push.ts';
import { createHub } from './realtime.ts';
import { createStatic } from './static.ts';

const MAX_BODY = 16 * 1024;
const PUBLIC_PER_MINUTE = 30;

async function readJson(request: IncomingMessage, limit = MAX_BODY): Promise<Record<string, unknown>> {
  const chunks: Buffer[] = [];
  let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size > limit) throw new ApiError(413, 'too_large', 'Anfrage zu gross.');
    chunks.push(chunk);
  }
  if (!size) return {};
  try {
    const value = JSON.parse(Buffer.concat(chunks).toString('utf8'));
    if (value && typeof value === 'object' && !Array.isArray(value)) return value;
  } catch { /* unten gemeldet */ }
  throw new ApiError(400, 'invalid', 'Ungültiges JSON.');
}

function reply(response: ServerResponse, status: number, body?: unknown) {
  response.writeHead(status, {
    'content-type': 'application/json; charset=utf-8',
    'cache-control': 'no-store',
    'x-content-type-options': 'nosniff',
  });
  response.end(body === undefined ? undefined : JSON.stringify(body));
}

export function createApp(options: {
  db: DatabaseSync; publicUrl: string; trustProxy: boolean;
  /** Ordner mit den Firebase-Dateien; ohne ihn gibt es nur Web Push. */
  firebaseFolder?: string;
  /** Für Tests: eigene Zustellung und kürzeres Sammeln. */
  push?: Push; quietMs?: number;
}) {
  const { db } = options;
  const server = createServer();
  const hub = createHub(server, (header) => authenticate(db, header));
  const push = options.push ?? createPush(db, options.publicUrl, options.firebaseFolder ?? null);
  const notify = createNotifier(db, push, options.quietMs);
  const context: Context = { db, hub, publicUrl: options.publicUrl, notify };
  const webApp = createStatic();

  // Wiederkehrende Artikel zurück auf die Liste: beim Start und danach alle zehn Minuten.
  const again = () => { try { reopenDue(context); } catch (error) { console.error(error); } };
  again();
  const repeat = setInterval(again, 10 * 60_000);
  repeat.unref();

  // Bremse für die Routen ohne Anmeldung, pro IP und Minute.
  const hits = new Map<string, number>();
  const reset = setInterval(() => hits.clear(), 60_000);
  reset.unref();
  const clientIp = (request: IncomingMessage) => {
    const forwarded = options.trustProxy ? request.headers['x-forwarded-for'] : undefined;
    // Der letzte Eintrag stammt vom eigenen Proxy; frühere kann der Client erfinden.
    return String(forwarded ?? '').split(',').pop()!.trim() || request.socket.remoteAddress || '?';
  };

  server.on('request', async (request, response) => {
    // A client that drops the connection mid-request must not take the process down.
    request.on('error', () => {});
    response.on('error', () => {});
    const path = (request.url ?? '/').split('?')[0]!;
    try {
      if (webApp(request, response, path)) return;
      // A photo is fetched with its random token as the only access right (an <img> cannot send a header).
      const photo = request.method === 'GET' ? path.match(/^\/foto\/([A-Za-z0-9_-]{22})$/) : null;
      if (photo) {
        const found = photoByToken(db, photo[1]!);
        if (!found) throw new ApiError(404, 'not_found', 'Nicht gefunden.');
        response.writeHead(200, {
          'content-type': found.mime, 'content-length': found.data.length, 'x-content-type-options': 'nosniff',
          'cache-control': 'public, max-age=31536000, immutable', 'content-security-policy': "default-src 'none'",
          'referrer-policy': 'no-referrer',
        });
        response.end(found.data);
        return;
      }
      let params: string[] = [];
      const match = routes.find((r) => {
        const found = r.method === request.method ? path.match(r.pattern) : null;
        if (found) params = found.slice(1);
        return !!found;
      });
      if (!match) throw new ApiError(404, 'not_found', 'Nicht gefunden.');
      const session = authenticate(db, request.headers.authorization);
      if (!match.public && !session) throw new ApiError(401, 'unauthorized', 'Bitte neu anmelden.');
      if (match.public && path !== '/api/health') {
        const ip = clientIp(request);
        const count = (hits.get(ip) ?? 0) + 1;
        hits.set(ip, count);
        if (count > PUBLIC_PER_MINUTE) throw new ApiError(429, 'slow_down', 'Zu viele Versuche, bitte kurz warten.');
      }
      const body = request.method === 'GET' || request.method === 'DELETE' ? {} : await readJson(request, match.maxBody);
      const result = match.handle(context, { params, body, session });
      reply(response, result === undefined ? 204 : 200, result);
    } catch (error) {
      if (error instanceof ApiError) {
        reply(response, error.status, { error: { code: error.code, message: error.message } });
      } else {
        console.error(error);
        reply(response, 500, { error: { code: 'internal', message: 'Da ging etwas schief.' } });
      }
    }
  });

  return {
    server,
    notify,
    close: () => new Promise<void>((resolve) => {
      clearInterval(reset);
      clearInterval(repeat);
      notify.close();
      hub.close();
      server.close(() => resolve());
      server.closeAllConnections();
    }),
  };
}
