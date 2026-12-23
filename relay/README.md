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
