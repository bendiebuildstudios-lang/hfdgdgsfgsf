# Minecraft Party Games

Standalone client-side Fabric mod for Minecraft 26.2. This project is separate from IF-Bridge.

## Version
- Mod version: 1.0.0
- Variant: 6

## Bingo
- `/bingo` opens the Party Games menu.
- British 90-ball Bingo with three 3×9 tickets.
- American 75-ball Bingo with a free centre square.
- Image Bingo 5×5 (Ducks theme audio event names are prepared).
- Automatic number calls every 10 seconds.
- Number calls use prerecorded OGG Vorbis files. Minecraft's narrator does not need to be enabled.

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
