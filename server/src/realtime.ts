import type { Server } from 'node:http';
import type { Duplex } from 'node:stream';
import { WebSocket, WebSocketServer } from 'ws';
import type { Session } from './api.ts';

export interface Hub {
  send(userIds: string[], event: object): void;
  disconnectDevice(deviceId: string): void;
  close(): void;
}

const PING_MS = 30_000;

/** Verteilt Änderungen an alle verbundenen Geräte der betroffenen Personen. */
export function createHub(server: Server, authenticate: (header: string | undefined) => Session | null): Hub {
  const wss = new WebSocketServer({ noServer: true, maxPayload: 1024 });
  const clients = new Map<WebSocket, Session & { alive: boolean }>();

  server.on('upgrade', (request, socket: Duplex, head) => {
    const session = request.url === '/api/ws' ? authenticate(request.headers.authorization) : null;
    if (!session) {
      socket.end('HTTP/1.1 401 Unauthorized\r\nConnection: close\r\n\r\n');
      return;
    }
    wss.handleUpgrade(request, socket, head, (ws) => {
      const client = { ...session, alive: true };
      clients.set(ws, client);
      ws.on('pong', () => (client.alive = true));
      ws.on('error', () => ws.terminate());
      ws.on('close', () => clients.delete(ws));
      ws.send(JSON.stringify({ type: 'ready' }));
    });
  });

  const timer = setInterval(() => {
    for (const [ws, client] of clients) {
      if (!client.alive) ws.terminate();
      else {
        client.alive = false;
        ws.ping();
      }
    }
  }, PING_MS);
  timer.unref();

  return {
    send(userIds, event) {
      const targets = new Set(userIds);
      const message = JSON.stringify(event);
      for (const [ws, client] of clients) {
        if (targets.has(client.userId) && ws.readyState === WebSocket.OPEN) ws.send(message);
      }
    },
    disconnectDevice(deviceId) {
      for (const [ws, client] of clients) {
        if (client.deviceId === deviceId) {
          clients.delete(ws);
          ws.close(4001, 'revoked');
        }
      }
    },
    close() {
      clearInterval(timer);
      for (const ws of clients.keys()) ws.terminate();
      wss.close();
    },
  };
}
