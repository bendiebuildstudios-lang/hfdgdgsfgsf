# Rhythm Ride song library (no new JAR required)

These are user-managed gameplay charts, not a music downloader.

## Local additions

- Place a valid `<id>.json` chart in your Minecraft config folder at `partygames-ride/`.
- Existing local Beat Saber import continues to work: place an authorized map in `partygames-ride/imports/`; use `/ride import <filename>` (chart only) or `/ride importaudio <filename>` with an explicitly supplied, authorized local Vorbis recording.
- Run `/ride rescan` or reopen the Rhythm Ride menu to load new charts without updating the mod. Existing bundled songs and locally edited charts remain; local files take precedence over the shared cache.
- No copyrighted song audio is fetched by this feature. Local authorized audio may be added via the existing import workflow.

## Optional shared chart-only catalog

The owner can publish **only** charts they own or have explicit authorization to distribute to the public repository. Use `ride-library/charts/<id>.json`, then add an entry to `ride-library/catalog.json`. No audio, lyrics, videos, links or arbitrary downloads in the shared catalog.

A catalog entry has an `id` (lowercase letters, digits, underscore or hyphen, max 40), `authorized: true`, a lowercase SHA-256 `chartSha256`, and optionally `localAudioSha256` (SHA-256 of an exact authorized local Ogg; the file itself is never downloaded). Use PowerShell `(Get-FileHash -Algorithm SHA256 path-to-file).Hash.ToLower()` to get the hash. The catalog starts empty.

For authorized shared chart playback with sound, each player individually places their own authorized exact matching `<id>.ogg` recording in their config `partygames-ride/` folder. The shared chart is silent if no valid hash-matching local file is present. No audio is sent to peers.

Sample original test chart (synthetic gameplay exercise, not music):
```json
{"id":"test_practice","title":"Practice","artist":"","durationMs":5000,"charts":{"normal":[{"ms":1000,"side":0},{"ms":2000,"side":1},{"ms":3000,"side":0}]}}
```
Metadata and chart timestamps must be validated. No embedded music or lyrics.

Run `/ride library sync` explicitly to fetch the latest public chart catalog. It downloads only fixed-path chart JSON, verifies hashes and declared permission, and commits its isolated cache after all chart validations pass. The previous catalog remains available on failure. Locally edited charts are never overwritten. Catalog limit 40 charts, 2 MB each, 12 MB combined. Run `/ride rescan` to reload the downloaded cache and locally supplied audio without any network operation.

Optional `shopPrice`: a positive Bingold price for new authorized shared charts. Missing or zero means free. Bundled and locally supplied charts are never locked behind the shop.
