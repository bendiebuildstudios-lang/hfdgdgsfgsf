export interface Env {
  BINGO_LOBBIES: DurableObjectNamespace;
}

const json = (value: unknown, status = 200) =>
  new Response(JSON.stringify(value), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });

function validCode(code: string): boolean {
  return /^[A-HJ-NP-Z2-9]{6}$/.test(code);
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, service: "minecraft-party-games-relay", protocol: 1 });
    }

    if (request.method === "POST" && url.pathname === "/api/lobbies") {
      const code = Array.from(crypto.getRandomValues(new Uint8Array(6)))
        .map((n) => "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[n % 32]).join("");
      const id = env.BINGO_LOBBIES.idFromName(code);
      const stub = env.BINGO_LOBBIES.get(id);
      const response = await stub.fetch("https://lobby.internal/create", { method: "POST" });
      if (!response.ok) return json({ error: "Could not create lobby" }, 503);
      return json({ code, websocket: `/api/lobbies/${code}/ws` }, 201);
    }

    const match = url.pathname.match(/^\/api\/lobbies\/([A-HJ-NP-Z2-9]{6})\/ws$/);
    if (match && request.headers.get("Upgrade")?.toLowerCase() === "websocket") {
      const code = match[1];
      if (!validCode(code)) return json({ error: "Invalid invite code" }, 400);
      const id = env.BINGO_LOBBIES.idFromName(code);
      return env.BINGO_LOBBIES.get(id).fetch("https://lobby.internal/websocket", request);
    }

    return json({ error: "Not found" }, 404);
  },
};

type ClientMessage =
  | { type: "hello"; name: string; uuid?: string }
  | { type: "state"; state: Record<string, unknown> }
  | { type: "event"; event: string; data?: unknown }
  | { type: "ping" };

export class BingoLobby {
  private state: DurableObjectState;
  private sessions = new Map<WebSocket, { id: string; name: string; host: boolean; uuid: string }>();

  constructor(state: DurableObjectState) {
    this.state = state;
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname === "/create" && request.method === "POST") {
      const exists = await this.state.storage.get<boolean>("created");
      if (exists) return new Response("exists", { status: 409 });
      await this.state.storage.put("created", true);
      await this.state.storage.put("createdAt", Date.now());
      return new Response("created");
    }

    if (url.pathname !== "/websocket" || request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
      return new Response("Not found", { status: 404 });
    }
    if (!(await this.state.storage.get<boolean>("created"))) return new Response("Lobby not found", { status: 404 });

    const pair = new WebSocketPair();
    const client = pair[0];
    const server = pair[1];
    const id = crypto.randomUUID();
    const name = "Player";
    const host = this.sessions.size === 0;
    server.accept();
    this.sessions.set(server, { id, name, host, uuid: "" });
    server.send(JSON.stringify({ type: "connected", playerId: id, host, players: this.playerList() }));
    const savedGameState = await this.state.storage.get<Record<string, unknown>>("gameState");
    if (savedGameState) server.send(JSON.stringify({ type: "state", state: savedGameState }));
    this.broadcast({ type: "players", players: this.playerList() }, server);
    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage(socket: WebSocket, raw: string | ArrayBuffer): Promise<void> {
    const session = this.sessions.get(socket);
    if (!session || typeof raw !== "string" || raw.length > 65536) return;
    let message: ClientMessage;
    try { message = JSON.parse(raw) as ClientMessage; } catch { return; }

    if (message.type === "hello" && typeof message.name === "string") {
      session.name = message.name.replace(/[\u0000-\u001f]/g, "").slice(0, 24) || "Player";
      session.uuid = typeof message.uuid === "string" && /^[0-9a-f-]{36}$/i.test(message.uuid) ? message.uuid : "";
      this.broadcast({ type: "players", players: this.playerList() });
      return;
    }
    if (message.type === "ping") {
      socket.send(JSON.stringify({ type: "pong" }));
      return;
    }
    if (message.type === "state" && session.host && message.state && typeof message.state === "object") {
      await this.state.storage.put("gameState", message.state);
      this.broadcast({ type: "state", state: message.state }, socket);
      return;
    }
    if (message.type === "event" && typeof message.event === "string" && message.event.length <= 40) {
      this.broadcast({ type: "event", event: message.event, data: message.data ?? null, from: session.id }, socket);
    }
  }

  webSocketClose(socket: WebSocket): void {
    this.sessions.delete(socket);
    this.promoteHostIfNeeded();
    this.broadcast({ type: "players", players: this.playerList() });
  }

  webSocketError(socket: WebSocket): void {
    this.sessions.delete(socket);
    this.promoteHostIfNeeded();
    this.broadcast({ type: "players", players: this.playerList() });
  }

  private promoteHostIfNeeded(): void {
    if ([...this.sessions.values()].some((player) => player.host)) return;
    const first = this.sessions.entries().next();
    if (!first.done) first.value[1].host = true;
  }

  private playerList() {
    return [...this.sessions.values()].map((p) => ({ id: p.id, name: p.name, host: p.host, uuid: p.uuid }));
  }

  private broadcast(message: unknown, except?: WebSocket) {
    const payload = JSON.stringify(message);
    for (const socket of this.sessions.keys()) {
      if (socket !== except) {
        try { socket.send(payload); } catch { this.sessions.delete(socket); }
      }
    }
  }
}
