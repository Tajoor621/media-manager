import { z } from "zod";
import type { PeerRow, RtcPollResponse, SignalRow } from "./p2p.ts";

const ID = z.string().regex(/^[a-zA-Z0-9_-]{1,64}$/);
const signalSchema = z.object({
  op: z.literal("signal"),
  room: ID,
  from: ID,
  to: ID,
  kind: z.enum(["offer", "answer", "ice"]),
  payload: z.string().min(40).max(49152).base64(),
});
const leaveSchema = z.object({ op: z.literal("leave"), room: ID, peer: ID });
const postSchema = z.discriminatedUnion("op", [
  signalSchema,
  leaveSchema,
  z.object({ op: z.literal("join"), room: ID, name: z.string().max(64) }).strict(),
]);
const windows = new Map<string, { count: number; end: number }>();
function allow(key: string, max: number) {
  const now = Date.now();
  let w = windows.get(key);
  if (!w || now >= w.end) {
    if (windows.size >= 4096) for (const [k, v] of windows) if (v.end <= now) windows.delete(k);
    if (windows.size >= 4096) return false;
    w = { count: 0, end: now + 60000 };
    windows.set(key, w);
  }
  return ++w.count <= max;
}
function authenticated(request: Request, room: string, id: string) {
  const peer = mem().peers.get(peerKey(room, id));
  return peer && request.headers.get("authorization") === "Bearer " + peer.token ? peer : null;
}

const PEER_TTL_MS = 30_000;
const SIGNAL_TTL_MS = 60_000;

type PeerRec = { token: string; id: string; name: string; lastSeen: number };
type SigRec = {
  id: number;
  room: string;
  to: string;
  from: string;
  kind: SignalRow["kind"];
  payload: unknown;
  createdAt: number;
};

type Memory = {
  nextId: number;
  peers: Map<string, PeerRec>;
  signals: SigRec[];
};

const g = globalThis as typeof globalThis & { __mmRtcMemory__?: Memory };
function mem(): Memory {
  g.__mmRtcMemory__ ??= { nextId: 1, peers: new Map(), signals: [] };
  return g.__mmRtcMemory__;
}

function peerKey(room: string, peer: string) {
  return `${room}\0${peer}`;
}

function prune(now = Date.now()) {
  const m = mem();
  for (const [k, p] of m.peers) {
    if (now - p.lastSeen > PEER_TTL_MS) m.peers.delete(k);
  }
  m.signals = m.signals.filter((s) => now - s.createdAt <= SIGNAL_TTL_MS);
}

function roster(room: string): PeerRow[] {
  const now = Date.now();
  const out: PeerRow[] = [];
  for (const [k, p] of mem().peers) {
    if (!k.startsWith(`${room}\0`)) continue;
    if (now - p.lastSeen > PEER_TTL_MS) continue;
    out.push({ id: p.id, name: p.name });
  }
  return out.sort((a, b) => a.id.localeCompare(b.id)).slice(0, 32);
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json", "cache-control": "no-store" },
  });
}

async function handleGet(url: URL, request: Request): Promise<Response> {
  const parsed = z
    .object({
      room: ID,
      peer: ID,
      name: z.string().max(64).default(""),
      since: z.coerce.number().int().min(0).default(0),
    })
    .safeParse({
      room: url.searchParams.get("room"),
      peer: url.searchParams.get("peer"),
      name: url.searchParams.get("name") ?? "",
      since: url.searchParams.get("since") ?? 0,
    });
  if (!parsed.success) return json({ error: "invalid query" }, 400);
  const { room, peer, since } = parsed.data;
  prune();
  if (!allow("room" + room, 1800)) return json({ error: "rate limit" }, 429);
  const session = authenticated(request, room, peer);
  if (!session) return json({ error: "invalid session" }, 401);
  session.lastSeen = Date.now();
  const signals = mem()
    .signals.filter((s) => s.room === room && s.to === peer && s.id > since)
    .slice(0, 200)
    .map((s) => ({ id: s.id, from: s.from, kind: s.kind, payload: s.payload }));
  const body: RtcPollResponse = { peers: roster(room), signals };
  return json(body);
}

async function handlePost(request: Request): Promise<Response> {
  let body: unknown;
  try {
    body = await request.json();
  } catch {
    return json({ error: "invalid JSON" }, 400);
  }
  const parsed = postSchema.safeParse(body);
  if (!parsed.success) return json({ error: "invalid request" }, 400);
  const msg = parsed.data;
  prune();
  if (!allow("room" + msg.room, 1800)) return json({ error: "rate limit" }, 429);
  if (msg.op === "join") {
    if (roster(msg.room).length >= 8) return json({ error: "room full" }, 409);
    const id = crypto.randomUUID(),
      token = crypto.randomUUID();
    mem().peers.set(peerKey(msg.room, id), { id, token, name: msg.name, lastSeen: Date.now() });
    return json({ id, token });
  }
  const peer = authenticated(request, msg.room, msg.op === "signal" ? msg.from : msg.peer);
  if (!peer) return json({ error: "invalid session" }, 401);
  if (msg.op === "signal") {
    if (!mem().peers.has(peerKey(msg.room, msg.to))) return json({ error: "unknown peer" }, 404);
    const m = mem();
    m.signals.push({
      id: m.nextId++,
      room: msg.room,
      to: msg.to,
      from: peer.id,
      kind: msg.kind,
      payload: msg.payload,
      createdAt: Date.now(),
    });
  } else {
    mem().peers.delete(peerKey(msg.room, msg.peer));
  }
  return json({ ok: true });
}

export async function handleSignaling(request: Request, ip = "shared"): Promise<Response> {
  try {
    if (!allow("ip" + ip, 600)) return json({ error: "rate limit" }, 429);
    if (request.method === "GET") return await handleGet(new URL(request.url), request);
    if (request.method === "POST") return await handlePost(request);
    return json({ error: "method not allowed" }, 405);
  } catch (error) {
    console.error("[rtc] signaling error:", error);
    return json({ error: "signaling store unavailable" }, 503);
  }
}
