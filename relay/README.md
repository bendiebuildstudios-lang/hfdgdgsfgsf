# Bingo multiplayer relay

This Worker is the external, client-only multiplayer relay for Minecraft Party Games. The Minecraft server does **not** install this Worker or a plugin. Every player runs the client mod and connects to the same relay.

## Endpoints

- `GET /health` — service health.
- `POST /api/lobbies` — creates a private six-character invite code.
- `GET /api/lobbies/{code}/ws` — joins that lobby over WebSocket.

Protocol messages are JSON. Clients send `hello`, `ping`, host-authored `state`, and player `event` messages. The relay broadcasts player lists, game state and events. Only the lobby host may publish authoritative game state.

## Deploy

1. Create a free Cloudflare account and a Cloudflare API token with Workers Scripts:Edit and Account Settings:Read permissions.
2. Add GitHub repository Actions secrets named `CLOUDFLARE_API_TOKEN` and `CLOUDFLARE_ACCOUNT_ID`.
3. Run the **Deploy Bingo Relay** workflow from GitHub Actions, or push a change under `relay/`.
4. Copy the deployed Worker URL into the mod's multiplayer connection settings once client relay support is enabled.

The repository workflow cannot create or authorise a Cloudflare account on your behalf. Do not put the API token in source code or commit it.

## Developer codes and gifts
The updated relay supports generated or selected five-digit codes, once per Minecraft account, and a persistent gift inbox. Existing static codes and their redeemed-account history are retained. New rewards use verified Minecraft session proofs; the access token goes only to Mojang's session service. The mod never contains a shared administrative secret.

The authenticated Minecraft username **CodeBendie** is authorized to create codes and send gifts. The relay verifies a fresh Mojang session proof for the developer, rather than trusting the username asserted by the client. No extra token needs to be set up. An optional Worker `ADMIN_TOKEN` is retained for external administrative integrations; never commit a secret.

- `/bingocodecreate "bingold:500"` generates a code.
- `/bingocodecreate "crate:crate_rare" 12345` selects a code, if unused.
- `/bingogift PlayerName "bingold:500"` delivers a gift to an online player; a recipient's Minecraft UUID works for offline delivery.
- The developer-only Send Gift button in the Shop (and Party screen) opens the player and cosmetic picker; shop gift actions can preselect a cosmetic.
- Verified gift receipts include the sender name. Custom hats use the versioned gift route so the receiver can import their held-model definition. Legacy receipts without a sender show Party Games.
- The recipient receives the reward exactly once, then opens its persistent presentation inbox in the Shop or with `/bingo gifts`.
- Gifts are queued until the recipient uses their regular save. Plunder blocks creating codes and gifting.

The mod's local cosmetic file remains client-side by design, not a server-authoritative economy. Old static code clients use the preexisting UUID-only redemption route for compatibility. The verified route provides idempotent receipt processing for new clients.

## Live shop and Battle Pass catalogues
A new public `GET /api/catalog?rev=<revision>` endpoint serves only versioned cosmetic metadata. The developer's `POST /api/admin/catalog` publication uses verified Minecraft session authentication and optimistic revision checks in a durable object. Wallet balances, owned items, player profiles and claim receipts are never published.

Updated clients poll every 30 seconds and keep their last saved catalogue if the relay is unavailable. Developer edits auto-publish from the active authorized client; conflicts do not silently overwrite a newer published revision. `/bmap cosmetics catalog status`, `publish` and `pull` provide explicit recovery controls.

`/bmap cosmetics setpassreward <tier> <reward-id>` replaces a primary reward. `/bmap cosmetics reclaimpass <tier> [slot] [reward-id]` creates a new claim revision for that exact reward; eligible players may claim it once more. Existing receipts, wallet, and earned tiers stay intact. Initial installation of the updated mod and deployment of the updated relay are required. Held-item model references still require the matching server resource pack.

## Developer roles
The owner is pinned to the verified Mojang UUID of the existing developer account. Owners can use `/bmap developers list`, `grant <username>` and `revoke <username>` (or `kick <username>`). The relay checks a fresh Minecraft session proof and immutable owner UUID for role changes; an authenticated delegated developer may publish the cosmetic catalogue only while listed. Redeem-code creation requires a verified listed developer account; gifts remain owner-only. Party badges come from a developer challenge on the actual WebSocket, not a client-asserted profile setting. Other clients refresh the role list; revoked roles lose editor access and the relay immediately rejects new publications. Local client mods can be tampered with, but they cannot assign themselves a verified role.

Use `/bmap redeem create "bingold:500" [five-digit code]` (legacy `/bingocodecreate` alias also works); every code creation request checks the live developer role, while players may redeem with the existing verified account flow.
