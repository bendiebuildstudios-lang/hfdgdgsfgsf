# Custom albums
The album sleeves use original geometric cover art; no music is included. The in-game registry lists song titles and clip slots only.
* /album equip deadpool3 (or pixar, nickelodeon), while standing outside a minigame. It binds to your selected real hotbar slot, gives a local-only album sleeve in your hand and intercepts right-click only while that slot and its underlying item remain unchanged. Changing slots or items unequips it. /album unequip restores the held view.
* /album list and /album info <id> list available and missing slots; /album stop stops playback. Each click selects one independently random installed clip; repeats are allowed. No auto-next or random cut. /album length <id> <seconds> sets one fixed cutoff for every clip in that album (default 20); shorter supplied files naturally end without padding.
* /album create <id> <title>, /album track <id> <slot> <title>, /album bind <id> (while holding an item whose full appearance you want to capture) and /album cover <id> (restore the original sleeve) configure local albums.
* /album party on is optional opt-in with the existing modded party, near the sender, on the same world/dimension and with matching files installed. /album party off opts out; no audio is sent or downloaded and unmodded clients cannot hear these custom sounds. No server inventory or server resource pack is changed.
* To add a supplied clip, use its exact pre-cut equal-length Ogg Vorbis audio file at the path shown in /album info; include its matching event in assets/party_album/sounds.json, in a local resource pack or in a future JAR. Music must be supplied by the user; the registry contains titles only. Example for one installed clip:

```json
{"albums/deadpool3/1":{"sounds":[{"name":"party_album:albums/deadpool3/1","stream":true}]}}
```

Only add sound event entries for media that actually exists; no missing sound entries are registered by this silent framework. See assets/party_album/album_manifest.json. The user supplies the pre-cut source files, ideally all the same duration for their album.
