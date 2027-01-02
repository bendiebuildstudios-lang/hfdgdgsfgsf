export interface Env {
  BINGO_LOBBIES: DurableObjectNamespace;
  ADMIN_TOKEN?: string;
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

type GiftHat = { id: string; name: string; item: string; model: string };
type RewardReceipt = { receipt: string; reward: string; gift: boolean; sender?: string; hat?: GiftHat };
function giftHat(value: unknown, reward: string): GiftHat | undefined {
  if (!value || typeof value !== "object") return undefined;
  const raw = value as Record<string, unknown>;
  if (typeof raw.id !== "string" || raw.id !== reward || !/^custom_pet_hat(?:_[a-z0-9_]+)?$/.test(raw.id) ||
      typeof raw.name !== "string" || !raw.name.trim() || raw.name.length > 48 ||
      typeof raw.item !== "string" || raw.item.length > 160 || !/^[a-z0-9_.-]+:[a-z0-9_/.-]+$/.test(raw.item) ||
      typeof raw.model !== "string" || raw.model.length > 32768) return undefined;
  if (raw.model) {
    try { const model = JSON.parse(raw.model); if (!model || typeof model !== "object" || Array.isArray(model)) return undefined; }
    catch { return undefined; }
  }
  return { id: raw.id, name: raw.name, item: raw.item, model: raw.model };
}
const validUuid = (uuid: string) => /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(uuid);
const validReward = (reward: string) => /^(?:bingold:[1-9][0-9]{0,5}|bingold:1000000|crate:crate_(?:companion|rare|mythic)|[a-z0-9_]{1,64})$/.test(reward);


// Global cosmetics are public presentation/pricing metadata only. No per-player
// profile, currency, ownership or receipts can be included in this namespace.
function validCatalogKey(key: string): boolean {
  if (key.length > 150) return false;
  if (["petHatItem","petHatName","petHatModel","petHatAvailability","petHatValue","legacyHatRemoved"].includes(key)) return true;
  if (/^(?:cosmeticPrice|cosmeticTier|cosmeticCrate|cosmeticCrateWeight|menuIcon|crateModel)\.[a-z0-9_]{1,64}$/.test(key)) return true;
  if (/^hat\.custom_pet_hat(?:_[a-z0-9_]+)?\.(?:name|item|model|availability|price|tier|deleted)$/.test(key)) return true;
  if (/^(?:adjust|hatFit)\.[a-z0-9_]{1,64}\.[a-z0-9_]{1,64}$/.test(key)) return true;
  if (/^npc\.[a-z0-9_]{1,48}$/.test(key) && !key.startsWith("npc.launcher_")) return true;
  if (/^passReward\.(?:[1-9]|[1-5][0-9]|60)$/.test(key)) return true;
  const m = /^passRevision\.(?:[1-9]|[1-5][0-9]|60)\.[01]\.(.+)$/.exec(key);
  return !!m && validReward(m[1]);
}
function validCatalogValue(key: string, value: string): boolean {
  if (value.length > 65536) return false;
  const integer = (lo:number, hi:number) => /^\d+$/.test(value) && Number(value)>=lo && Number(value)<=hi;
  if (key.startsWith("passReward.")) return validReward(value);
  if (key.startsWith("passRevision.")) return integer(1,1_000_000);
  if (key.startsWith("cosmeticTier.") || key.endsWith(".tier")) return integer(0,60);
  if (key.startsWith("cosmeticPrice.") || key.endsWith(".price")) return integer(0,1_000_000);
  if (key.startsWith("cosmeticCrateWeight.")) return integer(1,100_000);
  if (key.startsWith("cosmeticCrate.")) return ["none","crate_companion","crate_rare","crate_mythic"].includes(value);
  if (key.startsWith("npc.")) {try {return value.length<=2048 && new URL(value).protocol==="https:";} catch {return false;}}
  if (key.endsWith(".availability") || key==="petHatAvailability") return ["shop","battlepass"].includes(value);
  if (key.endsWith(".deleted") || key==="legacyHatRemoved") return value==="true"||value==="false";
  return true;
}
function catalogEntries(raw: unknown): Record<string,string> | undefined {
  if (!raw || typeof raw!=="object" || Array.isArray(raw)) return undefined;
  const pairs = Object.entries(raw as Record<string,unknown>);
  if (pairs.length>1500) return undefined;
  const result: Record<string,string> = Object.create(null);
  for(const [key,value] of pairs.sort(([a],[b])=>a.localeCompare(b))){
    if(typeof value!=="string" || !validCatalogKey(key) || !validCatalogValue(key,value))return undefined;
    result[key]=value;
  }
  if(new TextEncoder().encode(JSON.stringify(result)).length>1_000_000)return undefined;
  return result;
}

// Only the verified developer account (or an optionally configured administrative secret) may create codes or send gifts. Player session
// verification uses Mojang's session service, not an access token sent here.
async function authenticatePlayer(payload: Record<string, unknown>): Promise<boolean> {
  const uuid = String(payload.uuid ?? "").toLowerCase();
  const username = String(payload.username ?? "");
  const proof = String(payload.proof ?? "");
  if (!validUuid(uuid) || !/^[A-Za-z0-9_]{3,16}$/.test(username) || !/^[a-f0-9]{40}$/.test(proof)) return false;
  try {
    const res = await fetch("https://sessionserver.mojang.com/session/minecraft/hasJoined?username=" + encodeURIComponent(username) + "&serverId=" + proof);
    if (!res.ok) return false;
    const profile = await res.json() as { id?: string; name?: string };
    return profile.id?.toLowerCase() === uuid.replace(/-/g, "") && profile.name?.toLowerCase() === username.toLowerCase();
  } catch { return false; }
}


const OWNER_UUID="fc07f665-4187-42de-bcc9-fa13eef49145";
const OWNER_NAME="CodeBendie";
type DeveloperEntry={uuid:string;username:string;owner:boolean};
const DEVELOPER_ROLE_KEY="developers.roles.v1";
const DEVELOPER_REV_KEY="developers.revision.v1";
const developerOwner=(uuid:unknown)=>String(uuid??"").toLowerCase()===OWNER_UUID;
const ownerEntry:DeveloperEntry={uuid:OWNER_UUID,username:OWNER_NAME,owner:true};
function allDevelopers(roles:DeveloperEntry[]|undefined):DeveloperEntry[]{
  return [ownerEntry,...(roles??[]).filter(r=>r.uuid!==OWNER_UUID)];
}
async function resolveMinecraftUsername(name:string):Promise<DeveloperEntry|undefined>{
  if(!/^[A-Za-z0-9_]{3,16}$/.test(name))return undefined;
  try{
    const res=await fetch("https://api.mojang.com/users/profiles/minecraft/"+encodeURIComponent(name));
    if(!res.ok)return undefined;
    const p=await res.json() as {id?:string;name?:string};
    if(!p.id||!/^[0-9a-f]{32}$/i.test(p.id)||!p.name||p.name.toLowerCase()!==name.toLowerCase())return undefined;
    const uuid=p.id.toLowerCase().replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/,"$1-$2-$3-$4-$5");
    return {uuid,username:p.name,owner:uuid===OWNER_UUID};
  }catch{return undefined;}
}
function globalCatalogStub(env:Env){
  return env.BINGO_LOBBIES.get(env.BINGO_LOBBIES.idFromName("GLOBAL_COSMETIC_CATALOG_V1"));
}
async function isVerifiedRole(env:Env,uuid:string):Promise<boolean>{
  if(developerOwner(uuid))return true;
  try{
    const res=await globalCatalogStub(env).fetch("https://lobby.internal/developers/allowed?uuid="+encodeURIComponent(uuid));
    if(!res.ok)return false;
    return (await res.json() as {allowed?:boolean}).allowed===true;
  }catch{return false;}
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, service: "minecraft-party-games-relay", protocol: 1 });
    }

    if(request.method==="GET"&&url.pathname==="/api/developers"){
      return globalCatalogStub(env).fetch("https://lobby.internal/developers");
    }
    if(request.method==="POST"&&url.pathname==="/api/admin/developers"){
      let payload:Record<string,unknown>;
      try{payload=await request.json() as Record<string,unknown>;}catch{return json({error:"Invalid request"},400);}
      if(!payload||typeof payload!=="object"||!developerOwner(payload.uuid)||!await authenticatePlayer(payload))
        return json({error:"Verified owner account required"},403);
      const action=String(payload.action??""),target=String(payload.target??"").trim();
      if(!["grant","revoke"].includes(action)||(!/^[A-Za-z0-9_]{3,16}$/.test(target)&&!validUuid(target.toLowerCase())))
        return json({error:"Use a Minecraft username"},400);
      const resolved=await resolveMinecraftUsername(target);
      if(action==="grant"&&!resolved)return json({error:"Minecraft account lookup failed"},404);
      return globalCatalogStub(env).fetch("https://lobby.internal/developers",{
        method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({action,target,resolved})
      });
    }
    if (request.method==="GET" && url.pathname==="/api/catalog") {
      const id=env.BINGO_LOBBIES.idFromName("GLOBAL_COSMETIC_CATALOG_V1");
      return env.BINGO_LOBBIES.get(id).fetch("https://lobby.internal/catalog?rev="+encodeURIComponent(url.searchParams.get("rev")??"-1"));
    }
    if (request.method==="POST" && url.pathname==="/api/admin/catalog") {
      const length=Number(request.headers.get("content-length")??"0");
      if(length>1_100_000)return json({error:"Catalogue exceeds size limit"},413);
      let payload:Record<string,unknown>;
      try { const body=await request.text(); if(body.length>1_100_000)return json({error:"Catalogue exceeds size limit"},413); payload=JSON.parse(body); }
      catch {return json({error:"Invalid catalogue"},400);}
      if(!payload || typeof payload!=="object" || Array.isArray(payload))return json({error:"Invalid catalogue"},400);
      if(!await authenticatePlayer(payload))
        return json({error:"Verified developer account required"},403);
      const entries=catalogEntries(payload.entries);
      if(!entries||typeof payload.baseRevision!=="number"||!Number.isSafeInteger(payload.baseRevision)||payload.baseRevision<0)
        return json({error:"Invalid catalogue or revision"},400);
      const id=env.BINGO_LOBBIES.idFromName("GLOBAL_COSMETIC_CATALOG_V1");
      return env.BINGO_LOBBIES.get(id).fetch("https://lobby.internal/catalog",{
        method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({baseRevision:payload.baseRevision,entries,publisherUuid:String(payload.uuid).toLowerCase()})
      });
    }

    const rewardRoutes: Record<string, string> = {
      "/api/redeem": "/redeem", "/api/rewards": "/rewards",
      "/api/rewards/ack": "/rewards/ack", "/api/admin/code": "/admin/code", "/api/admin/gift": "/admin/gift", "/api/admin/gift-v2": "/admin/gift"
    };
    if (request.method === "POST" && rewardRoutes[url.pathname]) {
      let payload: Record<string, unknown>;
      try { payload = await request.json() as Record<string, unknown>; } catch { return json({ error: "Invalid request" }, 400); }
      if (!payload || typeof payload !== "object") return json({ error: "Invalid request" }, 400);
      const admin = url.pathname.startsWith("/api/admin/");
      const verified = await authenticatePlayer(payload);
      const developerAccount = verified && (developerOwner(payload.uuid) || (url.pathname === "/api/admin/code" && await isVerifiedRole(env,String(payload.uuid).toLowerCase())));
      const tokenFallback = !!env.ADMIN_TOKEN && request.headers.get("Authorization") === "Bearer " + env.ADMIN_TOKEN;
      if (admin && !developerAccount && (!tokenFallback || url.pathname==="/api/admin/code"))
        return json({ error: url.pathname==="/api/admin/code"?"Verified developer role required":"Verified owner account required" }, 403);
      // Keep legacy static codes usable from old clients, but never expose
      // dynamic rewards/gifts to an unverified player.
      if (!admin && !verified && (url.pathname !== "/api/redeem" || !REDEEM_REWARDS[String(payload.code)]))
        return json({ error: "Minecraft session verification required" }, 403);
      payload.verified = verified;
      // Sender is derived from the verified account, never an arbitrary sender field.
      if (url.pathname === "/api/admin/gift" || url.pathname === "/api/admin/gift-v2") {
        payload.sender = verified ? String(payload.username) : "Party Games";
        if (url.pathname === "/api/admin/gift-v2" && !giftHat(payload.hat, String(payload.reward ?? "")))
          return json({ error: "Invalid or missing custom hat model" }, 400);
      }
      const id = env.BINGO_LOBBIES.idFromName("GLOBAL_REDEEM_CODES");
      return env.BINGO_LOBBIES.get(id).fetch("https://lobby.internal" + rewardRoutes[url.pathname], {
        method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(payload)
      });
    }

    // Cosmetic-only room shared by clients who explicitly opened a server party
    // list. The room is a SHA-256 digest of the server and sorted roster.
    // It confers no authority over gameplay, rewards, or party membership.
    if (request.method === "POST" && url.pathname === "/api/party/presence") {
      let payload: Record<string, unknown>;
      try {
        const body = await request.text();
        if (body.length > 4096) return json({ error: "Request too large" }, 413);
        payload = JSON.parse(body) as Record<string, unknown>;
      } catch { return json({ error: "Invalid request" }, 400); }
      if (!payload || typeof payload !== "object" || typeof payload.room !== "string" ||
          !/^[a-f0-9]{64}$/.test(payload.room) || typeof payload.pet !== "string" ||
          !/^[a-z0-9_]{0,80}$/.test(payload.pet) || typeof payload.dye !== "number" ||
          !Number.isInteger(payload.dye) || payload.dye < 0 || payload.dye > 9)
        return json({ error: "Invalid companion presence" }, 400);
      const uuid = String(payload.uuid ?? "").toLowerCase();
      if (!validUuid(uuid)) return json({ error: "Invalid player UUID" }, 400);
      const ticket = typeof payload.ticket === "string" ? payload.ticket : "";
      if (ticket && !validUuid(ticket)) return json({ error: "Invalid session" }, 403);
      // New clients authenticate once and receive a short-lived, room-scoped
      // ticket for frequent cosmetic polling. Existing clients still authenticate each request.
      const verified = !ticket && await authenticatePlayer(payload);
      if (!ticket && !verified) return json({ error: "Minecraft account verification required" }, 403);
      const room = env.BINGO_LOBBIES.idFromName("SERVER_PARTY_PRESENCE:" + payload.room);
      return env.BINGO_LOBBIES.get(room).fetch("https://lobby.internal/party-presence", {
        method: "POST", headers: { "content-type": "application/json" },
        body: JSON.stringify({ uuid, pet: payload.pet, dye: payload.dye, verified, ticket,
          session: payload.session === true, live: payload.live === true,
          emote: validPartyAction(payload.emote, ["wave", "dance", "celebrate"]),
          particle: validPartyAction(payload.particle, ["particle_hearts", "particle_sparkles", "particle_stars", "particle_notes", "particle_fireflies"]) })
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

    if(url.pathname==="/api/experiences/ws"&&request.headers.get("Upgrade")?.toLowerCase()==="websocket"){
      const id=env.BINGO_LOBBIES.idFromName("GLOBAL_DIRECT_EXPERIENCE_PRESENCE_V1");
      return env.BINGO_LOBBIES.get(id).fetch("https://lobby.internal/direct-experiences",request);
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

type LobbyAction = { id: string; kind: string; at: number };
type CompanionPresence = { pet: string; dye: number; expires: number; live?: boolean;
  ticket?: string; ticketUntil?: number; emote?: LobbyAction; particle?: LobbyAction };
type ActionInput = { id: string; kind: string };
function validPartyAction(value: unknown, kinds: string[]): ActionInput | undefined {
  if (!value || typeof value !== "object") return undefined;
  const v = value as Record<string, unknown>;
  if (typeof v.id !== "string" || !validUuid(v.id) || typeof v.kind !== "string" || !kinds.includes(v.kind)) return undefined;
  return { id: v.id, kind: v.kind };
}

type ClientMessage =
  | { type: "hello"; name: string; uuid?: string }
  | { type: "developer_verify"; username: string; uuid: string; proof: string }
  | { type: "state"; state: Record<string, unknown> }
  | { type: "event"; event: string; data?: unknown }
  | { type: "ping" };

export class BingoLobby {
  private state: DurableObjectState;
  private sessions = new Map<WebSocket, { id: string; name: string; host: boolean; uuid: string; developerVerified?: boolean; direct?: boolean; authenticated?: boolean; busy?: boolean; lastInvite?: number; hgCount?: number; hgRoom?:string; hgPublic?:boolean; hgLocked?:boolean; hgInvite?:string; hgInviteUntil?:number }>();
  private env?:Env;

  /**
   * Durable Object hibernation clears ordinary in-memory fields. Rehydrate
   * connected players from WebSocket attachments before handling any request.
   */
  private restoreSessions(): void {
    for (const socket of this.state.getWebSockets()) {
      if (this.sessions.has(socket)) continue;
      try {
        const saved = socket.deserializeAttachment() as
          | { id?: unknown; name?: unknown; host?: unknown; uuid?: unknown; developerVerified?: unknown; direct?:unknown; authenticated?:unknown; busy?:unknown; lastInvite?:unknown; hgCount?:unknown; hgRoom?:unknown; hgPublic?:unknown; hgLocked?:unknown; hgInvite?:unknown; hgInviteUntil?:unknown }
          | null;
        if (!saved || typeof saved.id !== "string") continue;
        this.sessions.set(socket, {
          id: saved.id,
          name: typeof saved.name === "string" ? saved.name : "Player",
          host: saved.host === true,
          uuid: typeof saved.uuid === "string" ? saved.uuid : "",
          developerVerified:saved.developerVerified===true,
          direct:saved.direct===true,authenticated:saved.authenticated===true,busy:saved.busy===true,lastInvite:typeof saved.lastInvite==="number"?saved.lastInvite:0,hgCount:typeof saved.hgCount==="number"?Math.max(0,Math.min(64,saved.hgCount)):0,
          hgRoom:typeof saved.hgRoom==="string"?saved.hgRoom:"",hgPublic:saved.hgPublic===true,hgLocked:saved.hgLocked===true,hgInvite:typeof saved.hgInvite==="string"?saved.hgInvite:"",hgInviteUntil:typeof saved.hgInviteUntil==="number"?saved.hgInviteUntil:0,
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

  constructor(state: DurableObjectState,env?:Env) {
    this.state = state;this.env=env;
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    if(url.pathname==="/developers/allowed"&&request.method==="GET"){
      const uuid=String(url.searchParams.get("uuid")??"").toLowerCase();
      const roles=await this.state.storage.get<DeveloperEntry[]>(DEVELOPER_ROLE_KEY);
      return json({allowed:allDevelopers(roles).some(role=>role.uuid===uuid)});
    }
    if(url.pathname==="/developers"&&(request.method==="GET"||request.method==="POST")){
      if(request.method==="GET")return json({developers:allDevelopers(await this.state.storage.get<DeveloperEntry[]>(DEVELOPER_ROLE_KEY)),revision:await this.state.storage.get<number>(DEVELOPER_REV_KEY)??0});
      let body:{action?:string;target?:string;resolved?:DeveloperEntry};
      try{body=await request.json() as typeof body;}catch{return json({error:"Invalid developer operation"},400);}
      return this.state.storage.transaction(async txn=>{
        const roles=await txn.get<DeveloperEntry[]>(DEVELOPER_ROLE_KEY)??[];
        const revision=await txn.get<number>(DEVELOPER_REV_KEY)??0;
        if(body.action==="grant"){
          const player=body.resolved;
          if(!player||!validUuid(player.uuid)||player.owner||developerOwner(player.uuid))return json({error:"Owner role cannot be duplicated"},400);
          if(roles.some(role=>role.uuid===player.uuid))return json({developers:allDevelopers(roles),revision});
          if(roles.length>=50)return json({error:"Developer list is full"},409);
          roles.push({uuid:player.uuid,username:player.username,owner:false});
        }else if(body.action==="revoke"){
          const target=String(body.target??"").toLowerCase(),uuid=body.resolved?.uuid;
          if(developerOwner(target)||developerOwner(uuid)||target===OWNER_NAME.toLowerCase())return json({error:"The owner cannot be revoked"},403);
          const index=roles.findIndex(role=>role.uuid===target||role.uuid===uuid||role.username.toLowerCase()===target);
          if(index<0)return json({error:"Developer not found"},404);
          roles.splice(index,1);
        }else return json({error:"Unknown developer operation"},400);
        await txn.put(DEVELOPER_ROLE_KEY,roles);
        await txn.put(DEVELOPER_REV_KEY,revision+1);
        return json({developers:allDevelopers(roles),revision:revision+1});
      });
    }
    if(url.pathname==="/catalog"&&(request.method==="GET"||request.method==="POST")){
      let submitted:Record<string,string>|undefined,base=-1,publisher="";
      if(request.method==="POST"){
        try {const body=await request.json() as {baseRevision?:number;entries?:unknown;publisherUuid?:string};
          base=Number(body.baseRevision);submitted=catalogEntries(body.entries);publisher=String(body.publisherUuid??"").toLowerCase();
          if(!submitted||!Number.isSafeInteger(base)||base<0)return json({error:"Invalid catalogue"},400);
        }catch{return json({error:"Invalid catalogue"},400);}
      }
      return this.state.storage.transaction(async txn=>{
        const revision=await txn.get<number>("catalog.revision")??0;
        if(!submitted&&Number(url.searchParams.get("rev"))===revision&&url.searchParams.has("rev"))
          return json({revision,unchanged:true});
        const count=await txn.get<number>("catalog.chunks")??0;
        const oldParts:string[]=[];
        for(let i=0;i<count;i++)oldParts.push(await txn.get<string>("catalog.part."+i)??"");
        const old=oldParts.join("")||"{}";
        if(!submitted)return json({revision,entries:JSON.parse(old)});
        if(!allDevelopers(await txn.get<DeveloperEntry[]>(DEVELOPER_ROLE_KEY)).some(role=>role.uuid===publisher))return json({error:"Developer access revoked or not granted"},403);
        if(base!==revision)return json({error:"Catalogue revision conflict",revision},409);
        const encoded=JSON.stringify(submitted);
        if(encoded===old)return json({revision,unchanged:true});
        // Each durable-object value stays below the platform's per-value limit.
        const parts=encoded.match(/[\s\S]{1,24000}/gu)??[];
        for(let i=0;i<parts.length;i++)await txn.put("catalog.part."+i,parts[i]);
        for(let i=parts.length;i<count;i++)await txn.delete("catalog.part."+i);
        await txn.put("catalog.chunks",parts.length);
        await txn.put("catalog.revision",revision+1);
        return json({revision:revision+1});
      });
    }
    if (request.method === "POST" && ["/redeem", "/rewards", "/rewards/ack", "/admin/code", "/admin/gift"].includes(url.pathname)) {
      let payload: Record<string, unknown>;
      try { payload = await request.json() as Record<string, unknown>; }
      catch { return json({ error: "Invalid request" }, 400); }
      const uuid = String(url.pathname === "/admin/gift" ? (payload.recipientUuid ?? payload.uuid ?? "") : (payload.uuid ?? "")).toLowerCase();
      const reward = String(payload.reward ?? "").trim();
      const code = String(payload.code ?? "").trim();
      if (url.pathname === "/admin/code") {
        if (!validReward(reward) || (code && !/^[0-9]{5}$/.test(code))) return json({ error: "Invalid reward or code" }, 400);
        return this.state.storage.transaction(async txn => {
          let proposed = code;
          for (let i = 0; i < 100; i++) {
            if (!proposed) proposed = String(crypto.getRandomValues(new Uint32Array(1))[0] % 100000).padStart(5, "0");
            if (!REDEEM_REWARDS[proposed] && !(await txn.get("code:" + proposed))) {
              await txn.put("code:" + proposed, reward);
              return json({ ok: true, code: proposed, reward }, 201);
            }
            if (code) return json({ error: "Code already exists" }, 409);
            proposed = "";
          }
          return json({ error: "Could not allocate a code" }, 503);
        });
      }
      if (!validUuid(uuid)) return json({ error: "Invalid player UUID" }, 400);
      const pendingKey = "pending:" + uuid;
      if (url.pathname === "/admin/gift") {
        if (!validReward(reward)) return json({ error: "Invalid reward" }, 400);
        const hat = giftHat(payload.hat, reward);
        if (payload.hat !== undefined && !hat) return json({ error: "Invalid custom hat model" }, 400);
        const sender = typeof payload.sender === "string" && /^[A-Za-z0-9_]{3,16}$/.test(payload.sender) ? payload.sender : "Party Games";
        const receipt = crypto.randomUUID();
        return this.state.storage.transaction(async txn => {
          const pending = await txn.get<RewardReceipt[]>(pendingKey) ?? [];
          if (pending.length >= 100) return json({ error: "Recipient gift inbox full" }, 409);
          pending.push({ receipt, reward, gift: true, sender, ...(hat ? { hat } : {}) });
          if (new TextEncoder().encode(JSON.stringify(pending)).length > 100000)
            return json({ error: "Recipient gift inbox is too large; wait for delivery" }, 409);
          await txn.put(pendingKey, pending);
          return json({ ok: true, receipt }, 201);
        });
      }
      if (url.pathname === "/rewards" || url.pathname === "/rewards/ack") {
        if (payload.verified !== true) return json({ error: "Verification required" }, 403);
        if (url.pathname === "/rewards") return json({ rewards: await this.state.storage.get<RewardReceipt[]>(pendingKey) ?? [] });
        const receipt = String(payload.receipt ?? "");
        return this.state.storage.transaction(async txn => {
          const pending = await txn.get<RewardReceipt[]>(pendingKey) ?? [];
          await txn.put(pendingKey, pending.filter(item => item.receipt !== receipt));
          return json({ ok: true });
        });
      }
      if (!/^[0-9]{5}$/.test(code)) return json({ error: "Invalid code" }, 400);
      return this.state.storage.transaction(async txn => {
        const oldAmount = REDEEM_REWARDS[code];
        const codeReward = oldAmount ? "bingold:" + oldAmount : await txn.get<string>("code:" + code);
        if (!codeReward) return json({ error: "Invalid code" }, 400);
        if (!oldAmount && payload.verified !== true) return json({ error: "Verification required" }, 403);
        const marker = "redeemed:" + code + ":" + uuid;
        const legacy = await txn.get<string[]>("redeemed:" + code) ?? [];
        if (legacy.includes(uuid) || await txn.get(marker)) return json({ error: "Already redeemed" }, 409);
        const receipt = "code-" + code;
        if (payload.verified === true) {
          const pending = await txn.get<RewardReceipt[]>(pendingKey) ?? [];
          if (pending.length >= 100) return json({ error: "Reward inbox full" }, 409);
          pending.push({ receipt, reward: codeReward, gift: false });
          await txn.put(pendingKey, pending);
        }
        await txn.put(marker, true);
        return json({ ok: true, amount: oldAmount ?? 0, reward: codeReward, receipt: payload.verified === true ? receipt : undefined });
      });
    }

    if (url.pathname === "/party-presence" && request.method === "POST") {
      const input = await request.json() as { uuid: string; pet: string; dye: number; verified: boolean;
        ticket: string; session: boolean; live: boolean; emote?: ActionInput; particle?: ActionInput };
      const now = Date.now();
      const result = await this.state.storage.transaction(async txn => {
        const saved = await txn.get<Record<string, CompanionPresence>>("companionPresence") ?? {};
        let dirty = false;
        for (const [id, record] of Object.entries(saved)) {
          if (record.expires <= now) { delete saved[id]; dirty = true; }
        }
        const prev = saved[input.uuid];
        if (!input.verified && (!prev || !input.ticket || prev.ticket !== input.ticket || (prev.ticketUntil ?? 0) <= now))
          return { status: 403, body: { error: "Party session expired" }, dirty: false };
        if (!prev && Object.keys(saved).length >= 80)
          return { status: 429, body: { error: "Party presence room full" }, dirty: false };
        const current: CompanionPresence = prev ? { ...prev } : { pet: input.pet, dye: input.dye, expires: now + 45_000 };
        if (!prev || current.pet !== input.pet || current.dye !== input.dye || current.live !== input.live || current.expires < now + 35_000) {
          current.pet = input.pet; current.dye = input.dye; current.live = input.live;
          current.expires = now + 45_000; dirty = true;
        }
        if (input.verified && input.session && (!current.ticket || (current.ticketUntil ?? 0) <= now)) {
          current.ticket = crypto.randomUUID(); current.ticketUntil = now + 300_000; dirty = true;
        }
        for (const type of ["emote", "particle"] as const) {
          const action = input[type], old = current[type];
          if (input.live && action && action.id !== old?.id && (!old || now - old.at >= 650)) {
            current[type] = { ...action, at: now }; dirty = true;
          }
        }
        if (!input.live && (current.emote || current.particle)) {
          delete current.emote; delete current.particle; dirty = true;
        }
        saved[input.uuid] = current;
        if (dirty) await txn.put("companionPresence", saved);
        // The room ticket is returned only to its authenticated owner.
        // Peers receive only companion cosmetics and recent action ages, never credentials.
        const companions: Record<string, unknown> = {};
        for (const [uuid, record] of Object.entries(saved)) {
          const timed = (action?: LobbyAction) => action && now-action.at < 6500
            ? { id: action.id, kind: action.kind, age: Math.max(0, now-action.at) } : undefined;
          companions[uuid] = { pet: record.pet, dye: record.dye, expires: record.expires,
            ...(record.live ? { emote: timed(record.emote), particle: timed(record.particle) } : {}) };
        }
        return { status: 200, body: { companions, ...(input.session ? { ticket: current.ticket } : {}) }, dirty };
      });
      if (result.dirty) await this.state.storage.setAlarm(now + 46_000);
      return json(result.body, result.status);
    }

    if (url.pathname === "/create" && request.method === "POST") {
      const exists = await this.state.storage.get<boolean>("created");
      if (exists) return new Response("exists", { status: 409 });
      await this.state.storage.put("created", true);
      await this.state.storage.put("createdAt", Date.now());
      return new Response("created");
    }

    if(url.pathname==="/direct-experiences"&&request.headers.get("Upgrade")?.toLowerCase()==="websocket"){
      this.restoreSessions();
      if(this.sessions.size>=256)return new Response("Experience service full",{status:429});
      const pair=new WebSocketPair(),client=pair[0],server=pair[1];
      this.state.acceptWebSocket(server);
      this.sessions.set(server,{id:crypto.randomUUID(),name:"Player",host:false,uuid:"",direct:true,authenticated:false,busy:true});
      this.saveSession(server);return new Response(null,{status:101,webSocket:client});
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

  async alarm(): Promise<void> {
    const now = Date.now();
    const next = await this.state.storage.transaction(async txn => {
      const saved = await txn.get<Record<string, CompanionPresence>>("companionPresence") ?? {};
      for (const [id, record] of Object.entries(saved)) {
        if (record.expires <= now) delete saved[id];
      }
      if (Object.keys(saved).length === 0) {
        await txn.delete("companionPresence");
        return 0;
      }
      await txn.put("companionPresence", saved);
      return Math.max(...Object.values(saved).map(record => record.expires));
    });
    if (next > now) await this.state.storage.setAlarm(next + 1000);
  }

  async webSocketMessage(socket: WebSocket, raw: string | ArrayBuffer): Promise<void> {
    this.restoreSessions();
    const session = this.sessions.get(socket);
    if (!session || typeof raw !== "string" || raw.length > 65536) return;
    let message: ClientMessage;
    try { message = JSON.parse(raw) as ClientMessage; } catch { return; }

    if(session.direct){
      if(!session.authenticated){
        const hello=message as unknown as Record<string,unknown>;
        if(message.type!=="hello"||!await authenticatePlayer(hello)){socket.close(1008,"Authentication required");return;}
        if(this.sessions.get(socket)!==session)return;
        const uuid=String(hello.uuid).toLowerCase(),name=String(hello.username);
        // One authenticated presence per Minecraft account. No party details or position data.
        for(const [other,p] of this.sessions)if(other!==socket&&p.authenticated&&p.uuid===uuid){this.leaveHg(other);this.sessions.delete(other);try{other.close(1000,"Reconnected");}catch{}}
        session.uuid=uuid;session.name=name;session.authenticated=true;session.busy=false;
        this.saveSession(socket);
        socket.send(JSON.stringify({type:"connected",playerId:session.id,players:this.directRoster()}));
        const tower=await this.state.storage.get<Record<string,{owner:string;expires:number;actor:string}&Record<string,unknown>>>("towerPublicSchedules")??{};
        for(const entry of Object.values(tower))if(entry.expires>Date.now()&&[...this.sessions.values()].some(p=>p.direct&&p.authenticated&&p.id===entry.actor)){
          const {owner,expires,...safe}=entry;try{socket.send(JSON.stringify({type:"tower_schedule_public",...safe}));}catch{}
        }
        this.broadcastDirectRoster();return;
      }
      const msg=message as unknown as Record<string,unknown>;
      if(typeof msg.type==="string"&&msg.type.startsWith("hg_room_")){this.handleHg(socket,msg);return;}
      if(msg.type==="hg_public"&&typeof msg.count==="number"&&Number.isInteger(msg.count)&&msg.count>=0&&msg.count<=64){
        session.hgCount=msg.count;this.saveSession(socket);this.broadcastDirectRoster();return;
      }
      if(msg.type==="availability"&&typeof msg.busy==="boolean"){
        if(session.busy!==msg.busy){session.busy=msg.busy;this.saveSession(socket);this.broadcastDirectRoster();}return;
      }
      // Dedicated authenticated developer-only global Tower lifecycle.
      // No stage geometry, file names, paths, commands or other user data are relayed.
      if(msg.type==="tower_schedule_public"){
        if(!this.env||!await isVerifiedRole(this.env,session.uuid))return;
        const phase=String(msg.phase),id=String(msg.id),scope=String(msg.scope),name=String(msg.name),warp=String(msg.warp);
        if(!["announce","starting","playback","cancel","finish"].includes(phase)||!validUuid(id)||!/^[0-9a-f]{64}$/.test(scope)||!/^[A-Za-z0-9_-]{1,80}$/.test(name)||!/^[A-Za-z0-9_-]{1,80}$/.test(warp))return;
        const now=Date.now(),due=Number(msg.due);
        if(phase==="announce"&&(!Number.isInteger(due)||due<now-5000||due>now+120*60_000+5000))return;
        const started=Number(msg.started),showSession=String(msg.showSession??"");
        if(phase==="playback"&&(!Number.isInteger(started)||started<now-10_000||started>now+20_000||!validUuid(showSession)))return;
        if(this.sessions.get(socket)!==session)return;
        type PublicTower={id:string;scope:string;name:string;warp:string;due:number;phase:string;owner:string;actor:string;expires:number;started?:number;showSession?:string};
        const packet=await this.state.storage.transaction(async txn=>{
          const records=await txn.get<Record<string,PublicTower>>("towerPublicSchedules")??{};
          for(const [k,r] of Object.entries(records))if(r.expires<=now||![...this.sessions.values()].some(p=>p.authenticated&&p.direct&&p.id===r.actor))delete records[k];
          const old=records[scope];
          if(phase==="announce"){
            if(old||Object.keys(records).length>=8)return null;
            const fresh:PublicTower={id,scope,name,warp,due,phase,owner:session.uuid,actor:session.id,expires:due+30_000};
            records[scope]=fresh;await txn.put("towerPublicSchedules",records);return fresh;
          }
          if(!old||old.id!==id||old.owner!==session.uuid||old.actor!==session.id||old.name!==name||old.warp!==warp)return null;
          if(phase==="cancel"||phase==="finish"){delete records[scope];await txn.put("towerPublicSchedules",records);return {...old,phase};}
          if(phase==="starting"&&old.phase!=="announce"||phase==="playback"&&!["announce","starting"].includes(old.phase))return null;
          const next:PublicTower={...old,phase,expires:now+12*60_000,...(phase==="playback"?{started,showSession}:{})};
          records[scope]=next;await txn.put("towerPublicSchedules",records);return next;
        });
        if(packet)for(const [other,p] of this.sessions)if(other!==socket&&p.direct&&p.authenticated)try{
          const {owner,expires,...safe}=packet;other.send(JSON.stringify({type:"tower_schedule_public",...safe}));
        }catch{}
        return;
      }
      if(message.type!=="event"||!message.data||typeof message.data!=="object"||Array.isArray(message.data))return;
      const event=message.event,d=message.data as Record<string,unknown>;
      const field=event==="checkers_action"?"move":event==="checkers_snapshot"?"board":event==="quick_duel_action"?"action":event==="quick_duel_view"?"view":event==="hg_public_join"?"request":event==="hg_public_ticket"?"ticket":event==="ride_invite"?"payload":"";
      if(!field||typeof d.to!=="string"||!validUuid(d.to)||typeof d[field]!=="string"||String(d[field]).length>2048)return;
      const recipient=[...this.sessions.entries()].find(([other,p])=>other!==socket&&p.authenticated&&p.direct&&p.id===d.to);
      if(!recipient)return;
      const payload=String(d[field]);
      if(event==="hg_public_join"&&(!(recipient[1].hgCount??0)||!validUuid(payload)))return;
      if(event==="hg_public_ticket"&&(!(session.hgCount??0)||!/^([a-f0-9-]{36}):[A-HJ-NP-Z2-9]{6}$/.test(payload)))return;
      if(event==="ride_invite"){
        const split=payload.indexOf(":");if(split<1)return;const kind=payload.slice(0,split);
        if(!["invite","accept","decline","busy","cancel","start","score","stop","leave"].includes(kind))return;
        let ride:Record<string,unknown>;try{ride=JSON.parse(payload.slice(split+1)) as Record<string,unknown>;}catch{return;}
        if(!ride||typeof ride!=="object"||Array.isArray(ride)||typeof ride.session!=="string"||!validUuid(ride.session))return;
        if(["invite","accept","decline","busy","cancel","start"].includes(kind)&&(typeof ride.ticket!=="string"||!validUuid(ride.ticket)))return;
        if(kind==="invite"&&(typeof ride.song!=="string"||!/^[A-Za-z0-9_-]{1,40}$/.test(ride.song)||typeof ride.title!=="string"||ride.title.length>180||!["EASY","NORMAL","HARD","EXPERT","EXPERTPLUS"].includes(String(ride.difficulty))||typeof ride.signature!=="number"||!Number.isInteger(ride.signature)))return;
        if(kind==="start"&&(typeof ride.start!=="number"||!Number.isInteger(ride.start)||ride.start<=Date.now()||ride.start>Date.now()+20000||!Array.isArray(ride.members)||ride.members.length<2||ride.members.length>8||ride.members.some(id=>typeof id!=="string"||!validUuid(id))||new Set(ride.members).size!==ride.members.length||!ride.members.includes(session.id)||!ride.members.includes(d.to)))return;
        if(kind==="score"&&(typeof ride.score!=="number"||!Number.isInteger(ride.score)||ride.score<0||ride.score>5500000||typeof ride.combo!=="number"||!Number.isInteger(ride.combo)||ride.combo<0||ride.combo>5000||typeof ride.accuracy!=="number"||!Number.isFinite(ride.accuracy)||ride.accuracy<0||ride.accuracy>100))return;
      }
      if(payload.startsWith("invite:")||event==="hg_public_join"){
        const now=Date.now();if(now-(session.lastInvite??0)<2000)return;session.lastInvite=now;this.saveSession(socket);
      }
      try{recipient[0].send(JSON.stringify({type:"event",event,from:session.id,data:{to:d.to,[field]:payload}}));}catch{}
      return;
    }
    if (message.type === "hello" && typeof message.name === "string") {
      session.name = message.name.replace(/[\u0000-\u001f]/g, "").slice(0, 24) || "Player";
      const nextUuid=typeof message.uuid==="string"&&validUuid(message.uuid.toLowerCase())?message.uuid.toLowerCase():"";
      if(nextUuid!==session.uuid)session.developerVerified=false;
      session.uuid=nextUuid;
      this.saveSession(socket);
      this.broadcast({ type: "players", players: this.playerList() });
      return;
    }
    if(message.type==="developer_verify"){
      const payload={uuid:message.uuid,username:message.username,proof:message.proof};
      const uuid=String(payload.uuid??"").toLowerCase();
      // Proof is bound to this exact WebSocket session. Profile events cannot set this flag.
      const verified=!!this.env&&session.uuid===uuid&&await authenticatePlayer(payload)&&await isVerifiedRole(this.env,uuid);
      session.developerVerified=verified&&session.uuid===uuid&&this.sessions.get(socket)===session;
      this.saveSession(socket);
      this.broadcast({type:"players",players:this.playerList()});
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
      const event = message.event;
      // Party-wide table reservation; the relay alone grants a lease, avoiding simultaneous claims.
      // These are virtual game locations, not server blocks; expiry protects disconnects.
      if(event === "party_board_claim_result") return;
      if(event === "party_board_claim"){
        if(!message.data||typeof message.data!=="object"||Array.isArray(message.data))return;
        const d=message.data as Record<string,unknown>;
        const action=d.action,game=d.game,match=d.match,scope=d.scope,x=d.x,y=d.y,z=d.z;
        if((action!=="claim"&&action!=="release")||typeof game!=="string"||!["checkers","connectfour","memorymatch","tictactoe"].includes(game)||
          typeof match!=="string"||match.length<1||match.length>128||typeof scope!=="string"||scope.length<1||scope.length>256||
          typeof x!=="number"||!Number.isInteger(x)||Math.abs(x)>30000000||typeof z!=="number"||!Number.isInteger(z)||Math.abs(z)>30000000||
          typeof y!=="number"||!Number.isInteger(y)||Math.abs(y)>2048)return;
        const key=JSON.stringify([scope,x,y,z]); const now=Date.now();
        type Lease={owner:string;game:string;match:string;expires:number};
        const granted=await this.state.storage.transaction(async txn=>{
          const leases=(await txn.get<Record<string,Lease>>("boardTableLeases"))??{};
          for(const k of Object.keys(leases))if(!leases[k]||leases[k].expires<=now)delete leases[k];
          const current=leases[key],own=current?.owner===session.id&&current.game===game&&current.match===match;
          if(action==="release"){if(own)delete leases[key];await txn.put("boardTableLeases",leases);return false;}
          if(current&&!own){await txn.put("boardTableLeases",leases);return false;}
          if(!current&&Object.keys(leases).length>=128)return false;
          leases[key]={owner:session.id,game,match,expires:now+9000};await txn.put("boardTableLeases",leases);return true;
        });
        if(action==="claim"){try{socket.send(JSON.stringify({type:"event",event:"party_board_claim_result",from:"relay",data:{game,match,scope,x,y,z,granted}}));}catch{}}
        return;
      }
      const packet = { type: "event", event, data: message.data ?? null, from: session.id };
      // Secret prompts, answer hands and private duel views must not be sent to
      // unrelated party members, even if they inspect their own WebSocket stream.
      const directedDuel = event === "quick_duel_action" || event === "quick_duel_view" || event === "party_board_table" || event === "memory_four_event" || event === "rhythm_event";
      const hostView = event === "drawing_view" || event === "family_cards_view" || event === "build_guess_prompt" || event === "build_battle_snapshot";
      const toHost = event === "drawing_action" || event === "family_cards_action" || event === "hangman_action" || event === "build_guess_action" || event === "hg_lobby_action" || event === "build_battle_action";
      const publicHostView = event === "hangman_snapshot" || event === "build_guess_snapshot" || event === "hangman_display" || event === "parade_view" || event === "nightshow_view" || event === "stageshow_view" || event === "hg_lobby_state";
      if ((hostView || publicHostView) && !session.host) return;
      if(event==="build_battle_action"){if(!message.data||typeof message.data!=="object"||Array.isArray(message.data))return;const b=message.data as Record<string,unknown>;if(!["leave","theme","vote","position","floor","block"].includes(String(b.kind))||typeof b.session!=="string"||!validUuid(b.session))return;}
      if(event==="build_battle_snapshot"){if(!message.data||typeof message.data!=="object"||Array.isArray(message.data))return;const b=message.data as Record<string,unknown>;if(typeof b.session!=="string"||!validUuid(b.session)||!["IDLE","THEME","BUILD","TRAVEL","REVIEW","RESULT","FINISHED"].includes(String(b.phase)))return;}
      if(event === "memory_four_event" && message.data && typeof message.data === "object") { const kind=(message.data as Record<string,unknown>).kind; if((kind==="invite"||kind==="state"||kind==="stop")&&!session.host)return; }
      if((event === "ride_event") && message.data && typeof message.data === "object") { const kind=(message.data as Record<string,unknown>).kind; if((kind==="start"||kind==="stop")&&!session.host)return; }
      if(event === "lava_event"){ if(!message.data||typeof message.data!=="object"||Array.isArray(message.data))return; const kind=(message.data as Record<string,unknown>).kind; if(!["start","stop","snapshot","report"].includes(String(kind))||((kind==="start"||kind==="stop"||kind==="snapshot")&&!session.host))return; }
      if (directedDuel || hostView || toHost) {
        if (!message.data || typeof message.data !== "object" || Array.isArray(message.data)) return;
        const to = (event === "party_board_table" || event === "memory_four_event" || event === "rhythm_event") ? (message.data as Record<string, unknown>).target : (message.data as Record<string, unknown>).to;
        if (!toHost && (typeof to !== "string" || !validUuid(to))) return;
        if (toHost && to !== undefined && (typeof to !== "string" || !validUuid(to))) return;
        const recipient = [...this.sessions.entries()].find(([candidate, player]) =>
          candidate !== socket && (toHost ? player.host && (to === undefined || player.id === to) : player.id === to));
        if (recipient) {
          try { recipient[0].send(JSON.stringify(packet)); } catch { this.sessions.delete(recipient[0]); }
        }
        return;
      }
      this.broadcast(packet, socket);
    }
  }

  private hgMembers(room:string){return [...this.sessions.entries()].filter(([,p])=>p.direct&&p.authenticated&&p.hgRoom===room);}
  private hgHost(room:string){return this.hgMembers(room).find(([,p])=>p.id===room);}
  private sendHg(socket:WebSocket,value:unknown){try{socket.send(JSON.stringify(value));}catch{}}
  private broadcastHg(room:string){
    const host=this.hgHost(room);if(!host)return;
    const players=this.hgMembers(room).map(([,p])=>({id:p.id,name:p.name,uuid:p.uuid,host:p.id===room}));
    for(const [socket] of this.hgMembers(room))this.sendHg(socket,{type:"hg_room_roster",room,locked:host[1].hgLocked===true,public:host[1].hgPublic===true,players});
    this.broadcastDirectRoster();
  }
  private leaveHg(socket:WebSocket){
    const p=this.sessions.get(socket),room=p?.hgRoom;if(!p||!room)return;
    if(p.id===room){for(const [member,s] of this.hgMembers(room)){s.hgRoom="";s.hgPublic=false;s.hgLocked=false;this.saveSession(member);this.sendHg(member,{type:"hg_room_roster",room:"",players:[]});}}
    else{p.hgRoom="";this.saveSession(socket);this.sendHg(socket,{type:"hg_room_roster",room:"",players:[]});this.broadcastHg(room);}
    this.broadcastDirectRoster();
  }
  private handleHg(socket:WebSocket,msg:Record<string,unknown>){
    const p=this.sessions.get(socket)!;const room=p.hgRoom??"",host=this.hgHost(room),type=msg.type;
    if(type==="hg_room_create"){if(p.busy||room)return; p.hgRoom=p.id;p.hgPublic=false;p.hgLocked=false;this.saveSession(socket);this.broadcastHg(p.id);return;}
    if(type==="hg_room_leave"){this.leaveHg(socket);return;}
    if(type==="hg_room_public"){if(room!==p.id||p.hgLocked||typeof msg.open!=="boolean")return;p.hgPublic=msg.open;this.saveSession(socket);this.broadcastHg(room);return;}
    if(type==="hg_room_lock"){if(room!==p.id||p.hgLocked)return;const members=this.hgMembers(room);if(!Array.isArray(msg.members)||msg.members.length!==members.length||members.some(([,q])=>!(msg.members as unknown[]).includes(q.id))){this.broadcastHg(room);return;}p.hgLocked=true;p.hgPublic=false;this.saveSession(socket);this.broadcastHg(room);return;}
    if(type==="hg_room_invite"){
      if(room!==p.id||p.hgLocked||typeof msg.target!=="string")return;
      const target=[...this.sessions.entries()].find(([,q])=>q.direct&&q.authenticated&&q.id===msg.target&&!q.hgRoom&&!q.busy);
      const now=Date.now();if(!target||now-(p.lastInvite??0)<1000)return;
      p.lastInvite=now;this.saveSession(socket);target[1].hgInvite=p.id;target[1].hgInviteUntil=now+60000;this.saveSession(target[0]);
      this.sendHg(target[0],{type:"hg_room_invitation",host:p.id,name:p.name});return;
    }
    if(type==="hg_room_join"){
      if(p.busy||room||typeof msg.host!=="string")return;
      const dest=this.hgHost(msg.host);if(!dest||dest[1].hgLocked||this.hgMembers(msg.host).length>=64)return;
      if(!dest[1].hgPublic&&(p.hgInvite!==msg.host||(p.hgInviteUntil??0)<Date.now()))return;
      p.hgRoom=msg.host;p.hgInvite="";p.hgInviteUntil=0;this.saveSession(socket);this.broadcastHg(msg.host);return;
    }
    if(type!=="hg_room_event"||!room||!host||!msg.data||typeof msg.data!=="object"||Array.isArray(msg.data))return;
    const event=String(msg.event),isHost=p.id===room;
    if(!["lobby_state","lobby_action","snapshot","action"].includes(event))return;
    const hostOnly=event==="lobby_state"||event==="snapshot";
    if(hostOnly!==isHost)return;
    if((event==="snapshot"||event==="action")&&!host[1].hgLocked)return;
    if((event==="lobby_state"||event==="lobby_action")&&host[1].hgLocked)return;
    const packet={type:"hg_room_event",event,room,from:p.id,data:msg.data};
    if(hostOnly){for(const [target,q] of this.hgMembers(room))if(q.id!==p.id)this.sendHg(target,packet);}
    else this.sendHg(host[0],packet);
  }
  private directRoster(){return [...this.sessions.values()].filter(p=>p.direct&&p.authenticated).map(p=>({id:p.id,name:p.name,uuid:p.uuid,busy:p.busy===true||Boolean(p.hgRoom),hgCount:p.hgRoom===p.id&&p.hgPublic&&!p.hgLocked?this.hgMembers(p.id).length:0}));}
  private broadcastDirectRoster(){const data=JSON.stringify({type:"players",players:this.directRoster()});for(const [socket,p] of this.sessions)if(p.direct&&p.authenticated)try{socket.send(data);}catch{}}
  async webSocketClose(socket: WebSocket): Promise<void> {
    this.restoreSessions();
    const direct=this.sessions.get(socket)?.direct===true;
    const wasHost = this.sessions.get(socket)?.host === true;
    if(direct)this.leaveHg(socket);
    this.sessions.delete(socket);
    if(direct){this.broadcastDirectRoster();return;}
    if (wasHost) await this.promoteHostIfNeeded();
    this.broadcast({ type: "players", players: this.playerList() });
  }

  async webSocketError(socket: WebSocket): Promise<void> {
    this.restoreSessions();
    const direct=this.sessions.get(socket)?.direct===true;
    const wasHost = this.sessions.get(socket)?.host === true;
    if(direct)this.leaveHg(socket);
    this.sessions.delete(socket);
    if(direct){this.broadcastDirectRoster();return;}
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
    return [...this.sessions.values()].map((p) => ({ id: p.id, name: p.name, host: p.host, uuid: p.uuid, developerVerified:p.developerVerified===true }));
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


