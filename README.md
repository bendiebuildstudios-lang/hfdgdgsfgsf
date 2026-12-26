# Minecraft Party Games

Standalone client-side Fabric mod for Minecraft 26.2. This project is separate from IF-Bridge.

## Version
- Mod version: 1.0.0
- Variant: 7

## Bingo
- `/bingo` opens the Party Games menu.
- British 90-ball Bingo with three 3×9 tickets.
- American 75-ball Bingo with a free centre square.
- Image Bingo 5×5 (Ducks theme audio event names are prepared).
- Automatic number calls every 10 seconds.
- Number calls use prerecorded OGG Vorbis files. Minecraft's narrator does not need to be enabled.

## Multiplayer relay

The external relay service foundation is in `relay/`. It uses a Cloudflare Worker and Durable Objects so Minecraft servers do not need a plugin or server-side mod. All players still need the client mod.

The relay deployment requires a Cloudflare account and the GitHub Actions secrets `CLOUDFLARE_API_TOKEN` and `CLOUDFLARE_ACCOUNT_ID`. See [relay/README.md](relay/README.md). The relay backend is staged separately from the in-game multiplayer client integration; multiplayer is not ready to use until that client connection and lobby UI are completed and tested.

## Add your Bingo audio recordings

Audio is organised into per-event folders so multiple recordings can be used for variety.

- British number calls: `sounds/bingo/british/<number>/<variant>.ogg` (1-90).
- American number calls: `sounds/bingo/american/<number>/<variant>.ogg` (1-75).
- Voice announcements use folders such as `first-a-line`, `then-a-pattern`,
  `eyes-down`, `here-we-go`, `full-house`, `we-have-a-bingo`,
  `anyone-else-have-a-bingo`, `you-have-a-bingo` and `next-game-soon`.
- Image Bingo audio is theme-specific under `sounds/bingo/image/<theme>/`,
  with numbered folders 1-25 and announcement folders.

Each event currently registers up to 10 variants named `1.ogg` through `10.ogg`.
Minecraft randomly selects among available variants for a registered sound event.
Missing audio files are not included in the repository; add your own recordings.

Image textures must be stored separately from sounds:
`textures/partygames/bingo/<theme>/<number>.png` (1-25).
Themes prepared: Ducks, Pokemon, BBQ, Fortnite and Disney.

See the README files in the British, American, image-audio and theme folders
for the exact folder examples.

## Development
- Minecraft: 26.2
- Fabric Loader: 0.19.5
- Fabric API: 0.161.0+26.2
- Java: 25
- Gradle: 9.7.1


## Bingo hall setup

Bingo venues and Bingo caller settings use `/bmap`. Among Us and Hide & Seek map editing remains under `/amap`.

Run `/bmap guide` for the in-game step-by-step setup walkthrough. Common commands:

- `/bmap hall create <name>`, `/bmap hall use <name>`, `/bmap hall edit <name>`, `/bmap hall list`
- `/bmap hall waypoint` and `/bmap hall track`
- `/bmap setupnpc`, `/bmap recordwalk`, `/bmap stopwalk`, `/bmap recordtalk`, `/bmap stoptalk`, `/bmap preview`

For Disney Image Bingo only, the optional snow-woman assembly uses seven saved ingredient blocks:

```text
/bmap disney snowwoman wool1
/bmap disney snowwoman wool2
/bmap disney snowwoman stick1
/bmap disney snowwoman stick2
/bmap disney snowwoman carrot
/bmap disney snowwoman button1
/bmap disney snowwoman button2
/bmap disney snowwoman set
/bmap disney snowwoman status
```

Look directly at each ingredient block when saving it. Stand at the final assembly position and face the direction the snow-woman should face before running `set`. When Disney Image Bingo starts, the ingredients fly together; other Bingo themes are unchanged.


## Hunger Games / Battle Royale arena setup

`/hg` and `/br` start the same Hunger Games mode. The arena editor is shared too:
`/hgmap` and `/brmap` are aliases and always edit the same saved arenas.

Run `/hgmap guide` for the in-game walkthrough. Setup commands:

- `/hgmap create <name>` — create and select an arena.
- `/hgmap use <name>` — select an existing arena.
- `/hgmap spawn` — save a player spawn point at your current block.
- `/hgmap chest` — register a chest block at your current position.
- `/hgmap pos1` and `/hgmap pos2` — save opposite arena-boundary corners.
- `/hgmap podium` — save the podium location.
- `/hgmap info` and `/hgmap list` — inspect saved setup.
- `/hgmap clear <spawns|chests|podium|bounds|all>` — clear a setup section.

Arena definitions are stored locally in `config/partygames-hg-maps.json`. Registered chest blocks can be right-clicked during Hunger Games to request a one-time random loot reward; the host validates that the player is close to the registered chest. The saved spawn points, boundary corners and podium are currently map-editor data; automatic player teleportation, boundary enforcement and a 1st/2nd/3rd podium ceremony are not yet implemented.
