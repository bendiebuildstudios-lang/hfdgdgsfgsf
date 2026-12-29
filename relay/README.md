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
The updated relay supports generated or selected five-digit codes, once per Minecraft account, and a persistent gift inbox. Existing static codes and their redeemed-account history are retained. New rewards use verified Minecraft session proofs; the access token goes only to Mojang's session service. The mod never contains the admin secret.

Set a long random Worker secret using `npx wrangler secret put ADMIN_TOKEN` from this directory, or configure the repository Actions secret `REWARD_ADMIN_TOKEN` in addition to the two Cloudflare credentials. On the developer's own Minecraft install only, place the identical value in `config/partygames-admin-token.txt`. Never commit or share this file.

- `/bingocodecreate "bingold:500"` generates a code.
- `/bingocodecreate "crate:crate_rare" 12345` selects a code, if unused.
- `/bingogift PlayerName "bingold:500"` delivers a gift to an online player; a recipient's Minecraft UUID works for offline delivery.
- The developer-only Send Gift button on the Party screen opens the same service.
- Gifts are queued until the recipient uses their regular save. Plunder blocks creating codes and gifting.

The mod's local cosmetic file remains client-side by design, not a server-authoritative economy. Old static code clients use the preexisting UUID-only redemption route for compatibility. The verified route provides idempotent receipt processing for new clients.
