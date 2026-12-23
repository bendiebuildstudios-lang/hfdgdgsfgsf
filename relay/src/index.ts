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

const REDEEM_REWARDS: Record<string, number> = {
  "30106": 50,
  "32353": 50,
  "31756": 50,
  "99435": 50,
  "25294": 50,
  "21653": 50,
  "92288": 50,
  "79535": 50,
  "59810": 50,
  "62665": 50,
  "14068": 75,
  "39731": 75,
  "28406": 75,
  "25789": 75,
  "64856": 75,
  "81655": 75,
  "93610": 75,
  "15105": 75,
  "96028": 100,
  "96203": 100,
  "82158": 100,
  "56165": 100,
  "93376": 100,
  "50271": 100,
  "96578": 100,
  "70393": 100,
  "75892": 100,
  "30835": 100,
  "42166": 150,
  "82765": 150,
  "69656": 150,
  "93319": 150,
  "50906": 150,
  "28609": 150,
  "91436": 150,
  "16795": 150,
  "44638": 200,
  "73925": 200,
  "61184": 200,
  "86607": 200,
  "53746": 200,
  "38969": 200,
  "75716": 250,
  "69795": 250,
  "55686": 250,
  "66669": 250,
  "69112": 350,
  "68375": 350,
  "29498": 500,
  "92225": 500,
};

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, service: "minecraft-party-games-relay", protocol: 1 });
    }

    if (request.method === "POST" && url.pathname === "/api/redeem") {
      const id = env.BINGO_LOBBIES.idFromName("GLOBAL_REDEEM_CODES");
      return env.BINGO_LOBBIES.get(id).fetch("https://lobby.internal/redeem", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: await request.text(),
      });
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

  /**
   * Durable Object hibernation clears ordinary in-memory fields. Rehydrate
   * connected players from WebSocket attachments before handling any request.
   */
  private restoreSessions(): void {
    for (const socket of this.state.getWebSockets()) {
      if (this.sessions.has(socket)) continue;
      try {
        const saved = socket.deserializeAttachment() as
          | { id?: unknown; name?: unknown; host?: unknown; uuid?: unknown }
          | null;
        if (!saved || typeof saved.id !== "string") continue;
        this.sessions.set(socket, {
          id: saved.id,
          name: typeof saved.name === "string" ? saved.name : "Player",
          host: saved.host === true,
          uuid: typeof saved.uuid === "string" ? saved.uuid : "",
        });
      } catch {
        // Ignore malformed attachments; a fresh hello can establish identity.
      }
    }
  }

  private saveSession(socket: WebSocket): void {
    const session = this.sessions.get(socket);
    if (session) socket.serializeAttachment(session);
  }

  constructor(state: DurableObjectState) {
    this.state = state;
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname === "/redeem" && request.method === "POST") {
      let payload: { code?: unknown; uuid?: unknown };
      try { payload = await request.json() as { code?: unknown; uuid?: unknown }; }
      catch { return json({ error: "Invalid request" }, 400); }
      const code = typeof payload.code === "string" ? payload.code.trim() : "";
      const uuid = typeof payload.uuid === "string" ? payload.uuid.toLowerCase() : "";
      const amount = REDEEM_REWARDS[code];
      if (!amount || !/^[0-9a-f-]{36}$/.test(uuid)) return json({ error: "Invalid code" }, 400);
      const storageKey = "redeemed:" + code;
      const redeemed = await this.state.storage.get<string[]>(storageKey) ?? [];
      if (redeemed.includes(uuid)) return json({ error: "Already redeemed" }, 409);
      redeemed.push(uuid);
      await this.state.storage.put(storageKey, redeemed);
      return json({ ok: true, amount });
    }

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

    this.restoreSessions();

    const pair = new WebSocketPair();
    const client = pair[0];
    const server = pair[1];
    const id = crypto.randomUUID();
    const name = "Player";
    const persistedHostId = await this.state.storage.get<string>("hostPlayerId");
    const host = !persistedHostId || ![...this.sessions.values()].some((player) => player.id === persistedHostId);
    server.accept();
    this.sessions.set(server, { id, name, host, uuid: "" });
    if (host) await this.state.storage.put("hostPlayerId", id);
    this.saveSession(server);
    server.send(JSON.stringify({ type: "connected", playerId: id, host, players: this.playerList() }));
    const savedGameState = await this.state.storage.get<Record<string, unknown>>("gameState");
    if (savedGameState) server.send(JSON.stringify({ type: "state", state: savedGameState }));
    this.broadcast({ type: "players", players: this.playerList() }, server);
    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage(socket: WebSocket, raw: string | ArrayBuffer): Promise<void> {
    this.restoreSessions();
    const session = this.sessions.get(socket);
    if (!session || typeof raw !== "string" || raw.length > 65536) return;
    let message: ClientMessage;
    try { message = JSON.parse(raw) as ClientMessage; } catch { return; }

    if (message.type === "hello" && typeof message.name === "string") {
      session.name = message.name.replace(/[\u0000-\u001f]/g, "").slice(0, 24) || "Player";
      session.uuid = typeof message.uuid === "string" && /^[0-9a-f-]{36}$/i.test(message.uuid) ? message.uuid : "";
      this.saveSession(socket);
      this.broadcast({ type: "players", players: this.playerList() });
      return;
    }
    if (message.type === "ping") {
      socket.send(JSON.stringify({ type: "pong" }));
      return;
    }
    if (message.type === "state" && session.host && message.state && typeof message.state === "object") {
      // Bound persisted state size so a malformed client cannot exhaust DO storage.
      let encoded: string;
      try { encoded = JSON.stringify(message.state); } catch { return; }
      if (encoded.length > 512_000) return;
      await this.state.storage.put("gameState", message.state);
      this.broadcast({ type: "state", state: message.state }, socket);
      return;
    }
    if (message.type === "event" && typeof message.event === "string" && message.event.length <= 40) {
      this.broadcast({ type: "event", event: message.event, data: message.data ?? null, from: session.id }, socket);
    }
  }

  async webSocketClose(socket: WebSocket): Promise<void> {
    this.restoreSessions();
    const wasHost = this.sessions.get(socket)?.host === true;
    this.sessions.delete(socket);
    if (wasHost) await this.promoteHostIfNeeded();
    this.broadcast({ type: "players", players: this.playerList() });
  }

  async webSocketError(socket: WebSocket): Promise<void> {
    this.restoreSessions();
    const wasHost = this.sessions.get(socket)?.host === true;
    this.sessions.delete(socket);
    if (wasHost) await this.promoteHostIfNeeded();
    this.broadcast({ type: "players", players: this.playerList() });
  }

  private async promoteHostIfNeeded(): Promise<void> {
    this.restoreSessions();
    const currentHostId = await this.state.storage.get<string>("hostPlayerId");
    if (currentHostId && [...this.sessions.values()].some((player) => player.id === currentHostId)) return;
    const first = this.sessions.entries().next();
    if (first.done) {
      await this.state.storage.delete("hostPlayerId");
      return;
    }
    for (const player of this.sessions.values()) player.host = false;
    first.value[1].host = true;
    this.saveSession(first.value[0]);
    await this.state.storage.put("hostPlayerId", first.value[1].id);
    this.broadcast({ type: "players", players: this.playerList() });
  }

  private playerList() {
    this.restoreSessions();
    return [...this.sessions.values()].map((p) => ({ id: p.id, name: p.name, host: p.host, uuid: p.uuid }));
  }

  private broadcast(message: unknown, except?: WebSocket) {
    this.restoreSessions();
    const payload = JSON.stringify(message);
    for (const socket of this.sessions.keys()) {
      if (socket !== except) {
        try { socket.send(payload); } catch { this.sessions.delete(socket); }
      }
    }
  }
}
