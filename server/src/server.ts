import { createServer, type IncomingMessage, type ServerResponse } from 'node:http';
import type { DatabaseSync } from 'node:sqlite';
import { authenticate, routes, type Context } from './api.ts';
import { ApiError } from './core.ts';
import { createHub } from './realtime.ts';

const MAX_BODY = 16 * 1024;
const PUBLIC_PER_MINUTE = 30;

const JOIN_PAGE = `<!doctype html><html lang="de-CH"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><meta name="referrer" content="no-referrer">
<title>Poschte! Einladung</title>
<style>body{font:17px/1.5 system-ui;background:#E6F5E9;color:#2E1A47;max-width:28rem;margin:3rem auto;padding:0 1rem}</style>
<h1>Du bist eingeladen</h1>
<p>Installiere zuerst die App «Poschte!» und öffne dann die Einladung:</p>
<p><a id="open" hidden style="display:inline-block;background:#2E1A47;color:#fff;padding:.8rem 1.4rem;border-radius:2rem;text-decoration:none">In der App öffnen</a></p>
<p><a href="https://github.com/rolfwalker71-commits/poschte/releases/latest">App für Android herunterladen</a></p>
<p>Klappt der Knopf nicht, füge diesen Link beim Start der App unter «Einladungslink einfügen» ein.
Er gilt einmal und läuft nach 24 Stunden ab.</p>
<script>if(location.hash.length>1){const a=document.getElementById('open');
a.href='poschte://join?server='+location.origin+location.hash;a.hidden=false}</script></html>`;

async function readJson(request: IncomingMessage): Promise<Record<string, unknown>> {
  const chunks: Buffer[] = [];
  let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size > MAX_BODY) throw new ApiError(413, 'too_large', 'Anfrage zu gross.');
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

export function createApp(options: { db: DatabaseSync; publicUrl: string; trustProxy: boolean }) {
  const { db } = options;
  const server = createServer();
  const hub = createHub(server, (header) => authenticate(db, header));
  const context: Context = { db, hub, publicUrl: options.publicUrl };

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
    const path = (request.url ?? '/').split('?')[0]!;
    try {
      if (request.method === 'GET' && path === '/join') {
        response.writeHead(200, { 'content-type': 'text/html; charset=utf-8', 'referrer-policy': 'no-referrer' });
        response.end(JOIN_PAGE);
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
      const body = request.method === 'GET' || request.method === 'DELETE' ? {} : await readJson(request);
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
    close: () => new Promise<void>((resolve) => {
      clearInterval(reset);
      hub.close();
      server.close(() => resolve());
      server.closeAllConnections();
    }),
  };
}
