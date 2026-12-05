// Wann wer benachrichtigt wird. Über eigene Aktionen wird niemand benachrichtigt.
import type { DatabaseSync } from 'node:sqlite';
import type { Message, Push } from './push.ts';

export const KINDS = ['shopping', 'urgent', 'added', 'done', 'missing'] as const;
export type Kind = (typeof KINDS)[number];

/** Neue Artikel werden gesammelt: nach dieser Pause, spätestens nach der Höchstdauer. */
const QUIET_MS = 2 * 60_000;
const LONGEST_MS = 5 * 60_000;
/** «Ist am Poschte» höchstens so oft je Person und Liste, auch wenn jemand aus- und einschaltet. */
const REPEAT_MS = 30 * 60_000;
/** Uhrzeiten in Meldungen: der Server schreibt den Text, also braucht er eine Zeitzone. */
const ZONE = 'Europe/Zurich';
const day = new Intl.DateTimeFormat('de-CH', { timeZone: ZONE, day: '2-digit', month: '2-digit', year: 'numeric' });
const clock = new Intl.DateTimeFormat('de-CH', { timeZone: ZONE, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });

/** «um 17:30», am nächsten Tag «morgen um 08:00». */
export function when(iso: string, now = new Date()): string {
  const at = new Date(iso);
  return `${day.format(at) === day.format(now) ? '' : 'morgen '}um ${clock.format(at)}`;
}

type Row = Record<string, any>;

export interface Notifier {
  push: Push;
  shopping(userId: string, list: Row): void;
  done(userId: string, list: Row, since: string): void;
  urgent(userId: string, list: Row, itemId: string): void;
  added(userId: string, list: Row, itemId: string): void;
  missing(userId: string, list: Row, itemId: string): void;
  plan(userId: string, list: Row, at: string): void;
  /** Wartet auf alles, was gerade unterwegs ist. Gesammeltes geht vorher raus. */
  flush(): Promise<void>;
  close(): void;
}

export function createNotifier(db: DatabaseSync, push: Push, quietMs = QUIET_MS): Notifier {
  const running = new Set<Promise<void>>();
  const batches = new Map<string, { items: Set<string>; since: number; timer: NodeJS.Timeout; fire: () => void }>();
  const recent = new Map<string, number>();

  const user = (id: string) => db.prepare('SELECT name, avatar FROM users WHERE id = ?').get(id) as Row | undefined;
  const groupName = (list: Row) =>
    String(db.prepare('SELECT name FROM groups WHERE id = ?').get(list.group_id)?.name ?? '');

  /** Geräte der anderen in der Gruppe, die diese Art haben wollen. Private Listen melden nie. */
  const targets = (list: Row, actor: string, kind: Kind) => db.prepare(
    `SELECT p.device_id, p.kind, p.target, p.shopping, p.urgent, p.added, p.done, p.missing FROM push p
     JOIN devices d ON d.id = p.device_id JOIN memberships m ON m.user_id = d.user_id
     WHERE m.group_id = ? AND d.user_id != ? AND p.${kind} = 1`,
  ).all(list.group_id, actor) as Row[];

  function deliver(to: Row, message: Message) {
    const job = push.send({ kind: to.kind, target: to.target }, message)
      .then((result) => {
        if (result === 'gone') db.prepare('DELETE FROM push WHERE device_id = ?').run(to.device_id);
      })
      .catch((error) => console.error(`Meldung nicht zugestellt: ${error.message}`))
      .finally(() => running.delete(job));
    running.add(job);
  }

  function emit(kind: Kind, actor: string, list: Row, title: string, body: string, tag: string) {
    const who = user(actor);
    if (!who) return;
    const message: Message = {
      type: kind, title, body, tag, listId: String(list.id), group: groupName(list),
      actor: String(who.name), avatar: String(who.avatar),
    };
    for (const to of targets(list, actor, kind)) deliver(to, message);
  }

  const label = (item: Row) => (item.quantity ? `${item.name}, ${item.quantity}` : String(item.name));
  const openItem = (id: string) => db.prepare('SELECT * FROM items WHERE id = ? AND bought_at IS NULL').get(id) as Row | undefined;

  function sendBatch(actor: string, listId: string, ids: Set<string>) {
    const list = db.prepare('SELECT * FROM lists WHERE id = ?').get(listId) as Row | undefined;
    const who = user(actor);
    if (!list?.group_id || !who) return;
    // Inzwischen Gelöschtes oder Gekauftes ist keine Meldung mehr wert.
    const items = [...ids].map(openItem).filter((i): i is Row => !!i);
    const group = groupName(list);
    for (const to of targets(list, actor, 'added')) {
      // Dringendes kam schon einzeln.
      const news = to.urgent ? items.filter((i) => !i.urgent) : items;
      if (!news.length) continue;
      const names = news.slice(0, 5).map((i) => i.name).join(', ') + (news.length > 5 ? ' …' : '');
      deliver(to, {
        type: 'added', listId, group, actor: String(who.name), avatar: String(who.avatar),
        title: news.length === 1 ? `Neuer Artikel auf «${list.name}»` : `${news.length} neue Artikel auf «${list.name}»`,
        body: `${who.name}: ${names}`,
        tag: `added-${listId}-${actor}`,
      });
    }
  }

  return {
    push,
    shopping(userId, list) {
      if (!list.group_id) return;
      const key = `${userId} ${list.id}`;
      if ((recent.get(key) ?? 0) > Date.now() - REPEAT_MS) return;
      recent.set(key, Date.now());
      const name = user(userId)?.name;
      emit('shopping', userId, list, `${name} ist am Poschte`, `${list.name}. Fehlt noch etwas?`, `shopping-${userId}`);
    },
    done(userId, list, since) {
      if (!list.group_id) return;
      const { bought } = db.prepare('SELECT COUNT(*) AS bought FROM items WHERE list_id = ? AND bought_by = ? AND bought_at >= ?')
        .get(list.id, userId, since) as Row;
      if (!bought) return;
      const { open } = db.prepare('SELECT COUNT(*) AS open FROM items WHERE list_id = ? AND bought_at IS NULL').get(list.id) as Row;
      const rest = open ? `${open} noch offen` : 'alles erledigt';
      emit('done', userId, list, 'Einkauf erledigt', `${user(userId)?.name}: ${bought} gekauft, ${rest}`, `done-${userId}`);
    },
    urgent(userId, list, itemId) {
      const item = openItem(itemId);
      if (!list.group_id || !item) return;
      emit('urgent', userId, list, `Dringend: ${label(item)}`,
        `Von ${user(userId)?.name} auf «${list.name}» gesetzt`, `urgent-${itemId}`);
    },
    missing(userId, list, itemId) {
      const item = openItem(itemId);
      if (!list.group_id || !item) return;
      emit('missing', userId, list, `Nicht gefunden: ${label(item)}`,
        `${user(userId)?.name} hat das nicht bekommen («${list.name}»)`, `missing-${itemId}`);
    },
    // Dieselbe Auswahl wie «ist am Poschte», damit es dafür nur einen Schalter gibt.
    plan(userId, list, at) {
      if (!list.group_id) return;
      emit('shopping', userId, list, `${user(userId)?.name} geht ${when(at)} poschte`,
        `${list.name}. Fehlt noch etwas?`, `shopping-${userId}`);
    },
    added(userId, list, itemId) {
      if (!list.group_id) return;
      const key = `${userId} ${list.id}`;
      const old = batches.get(key);
      clearTimeout(old?.timer);
      const items = old?.items ?? new Set<string>();
      items.add(itemId);
      const since = old?.since ?? Date.now();
      const fire = () => {
        clearTimeout(batches.get(key)?.timer);
        batches.delete(key);
        sendBatch(userId, String(list.id), items);
      };
      const timer = setTimeout(fire, Math.max(0, Math.min(quietMs, since + LONGEST_MS - Date.now())));
      timer.unref();
      batches.set(key, { items, since, timer, fire });
    },
    async flush() {
      for (const batch of [...batches.values()]) batch.fire();
      await Promise.all(running);
    },
    close() {
      for (const batch of batches.values()) clearTimeout(batch.timer);
      batches.clear();
    },
  };
}
