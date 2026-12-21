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

## Add your number-call recordings

Put the numbered OGG files in these exact folders:

- British 90-ball: `src/main/resources/assets/partygames/sounds/bingo/british/1.ogg` through `90.ogg`.
- American 75-ball: `src/main/resources/assets/partygames/sounds/bingo/american/1.ogg` through `75.ogg`.
- Image Bingo (Ducks): `src/main/resources/assets/partygames/sounds/bingo/image/ducks/1.ogg` through `25.ogg`.

The game automatically chooses the British or American set based on the selected mode. Keep the two voice sets separate. Each file should clearly speak the matching number.

All 190 sound events are registered in `src/main/resources/assets/partygames/sounds.json`. Do not rename the numbered files unless the registrations and code are changed too.

Minecraft requires sound files under the resource `sounds` directory. Image textures must be stored separately under a texture resource directory; Minecraft cannot load both types from one shared physical resource folder.

## Development
- Minecraft: 26.2
- Fabric Loader: 0.19.5
- Fabric API: 0.161.0+26.2
- Java: 25
- Gradle: 9.7.1
