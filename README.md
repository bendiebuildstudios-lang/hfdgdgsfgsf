# Minecraft Party Games

A standalone client-side Fabric mod for Minecraft 26.2. This repository is separate from IF-Bridge.

## Versioning
- Mod version: **1.0.0**
- Variant: **1**
- Keep the release version at 1.0.0 while incrementing `mod_variant` for each subsequent change. The variant is included in the displayed mod version and build artifact version metadata.

## Current playable features
- `/bingo` opens the Party Games menu.
- British 90-ball Bingo cards (3 × 9, 15 numbers).
- American 75-ball Bingo cards (5 × 5, free centre).
- Image Bingo 5 × 5 mode with numbered theme slots, ready for user-provided images.
- Draw-number controls, called-number tracking, automatic card marking, and win checking.
- Large centred **BINGO!** win announcement.
- Minecraft-style boss bar showing progress through the number pool.

## Asset layout
Keep British and American call audio separate:
- `assets/partygames/audio/british/`
- `assets/partygames/audio/american/`

Image Bingo themes live in:
- `assets/partygames/images/5x5/themes/<Theme>/`

Use matching numbered files for each tile/call, e.g. `1.png` and `1.mp3`. Add the audio files to the corresponding British/American audio folder; image themes can keep their numbered image files together with their matching audio subfolder.

## Development
- Minecraft: 26.2
- Fabric Loader: 0.19.5
- Fabric API: 0.161.0+26.2
- Java: 25
- Gradle: 9.7.1
