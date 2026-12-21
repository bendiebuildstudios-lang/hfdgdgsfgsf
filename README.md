# Minecraft Party Games

A standalone client-side Fabric mod for Minecraft 26.2. This repository is separate from IF-Bridge.

## Versioning
- Mod version: **1.0.0**
- Variant: **2**
- Keep the release version at 1.0.0 while incrementing `mod_variant` for each subsequent change.

## Current Bingo features
- `/bingo` opens the Party Games menu.
- British 90-ball Bingo with three 3×9 tickets at once.
- American 75-ball Bingo with a blank centre square.
- Image Bingo 5×5 mode with numbered theme slots.
- Automatic number calls every five seconds.
- Spoken calls use Minecraft's built-in narrator. Enable a narrator in **Options → Accessibility Settings → Narrator** to hear calls.
- Players manually mark called numbers by clicking their cells. Uncalled numbers cannot be marked.
- Claim Bingo button checks the marked ticket(s).
- Large centred **BINGO!** win announcement and progress boss bar.

## Asset layout
Keep British and American call audio separate:
- `assets/partygames/audio/british/`
- `assets/partygames/audio/american/`

Image Bingo themes live in:
- `assets/partygames/images/5x5/themes/<Theme>/`

Use matching numbered files for each tile/call, e.g. `1.png` and `1.mp3`.

## Development
- Minecraft: 26.2
- Fabric Loader: 0.19.5
- Fabric API: 0.161.0+26.2
- Java: 25
- Gradle: 9.7.1
