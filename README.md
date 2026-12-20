# Over The Limit

![OVER THE LIMIT](docs/assets/otl-banner.svg)

![beta](https://img.shields.io/badge/branch-beta-orange) ![release](https://img.shields.io/github/v/release/Gr3nDy/Over-The-Limit) ![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-green)

**Over The Limit (OTL)** is a client-side Forge 1.8.9 mod for the Overcast Community server. Press **P** for the HUD editor and modules (rebind or unbind Mod Menu in Controls); Face Rig is available from Mods. [Download the latest release](https://github.com/Gr3nDy/Over-The-Limit/releases/latest) · [Wiki](docs/WIKI.md) · [What's new](CHANGELOG.md)

## Modules

| Module | What it does |
| --- | --- |
| **Face Rig** | Animates skin-based eyes and expressions; includes an in-game editor. |
| **Player Animation** | Nothing changes until you use it. **N** pulls out a skateboard: one kick, then a balancing stance, with an ollie on crouch-and-jump. Other OTL players see your board and tricks. |
| **Skate Combo** | Trick names and a `Combo xN` chain pop while you ride, with chimes; grinds count their own ticks beside the name. Movable and resizable in the HUD editor. |
| **Reliable Chat** | Adds channel/PM tabs, drafts, scrollable history and optional team speech bubbles. |
| **Map Preview** | Shows book/chat map previews, a searchable gallery and `/map` info cards. |
| **Custom Votebook** | Replaces the vote book with map cards, Supervote, match stats and a match link. |
| **Autovote** | Votes for all your favorite maps and/or one random map as soon as the book opens, then takes the votes back after a set gap so the raindrops stay and no map is held. |
| **Team Bar** | Team heads around a centred match clock. Named objectives sit below the same team name as in the live scoreboard; compact markers sit on that team's side beside the clock. Icons and progress stay live. Hover a head or marker for its name. |
| **Prefered Hand** | Visually chooses the first-person hand for items, blocks, tools or weapons. |
| **Kill Feed** | Displays deaths, causes and weapons with a configurable HUD and history. |
| **Kill Confirm** | Shows queued kill tags, streaks and immediate EXP feedback. |
| **Bow Optimizer** | Separately toggleable optimization, movable live accuracy HUD, optional hit sound and crosshair hit marker. |
| **Touchdown** | Draws the thrown Football and map flags as a 3D football, with a short player card for each touchdown. |
| **Boat HUD** | A movable boat icon at full strength only while you face northwest (the way placed boats always leave in 1.8.9), resting at a dim opacity you set everywhere else, with a gold arrow on it always pointing northwest. Can be limited to holding a boat or riding one. |
| **CTF** | Capture the flag helpers; starts with a bobbing arrow in the flag's colour over whoever carries one and over a flag dropped on the ground, both drawn through walls. |
| **DTM** | Destroy the monument helpers: a bobbing arrow centred over each monument block, plus an outline box in a colour you pick with an RGB picker, both through walls and gone once the block is destroyed. |
| **Event Subtitles** | PGM's pickup and capture broadcasts (wools, flags, footballs — any gamemode) become small action-bar subtitles copying the broadcast's colours 1:1, movable in the HUD editor, with an option to hide those broadcasts in chat. Player chat and replies never trigger it. |
| **Region Borders** | Wireframes of the current map's regions, plus the region name you are standing in; OFF by default. |
| **Minimap** | Per-map terrain meshes downloaded on demand in a square, player-centered isometric viewport; OFF by default. |
| **Auto GG** | Says `gg` once per match, at the end only. |

## Download

Download `OTL.jar` from the [latest release](https://github.com/Gr3nDy/Over-The-Limit/releases/latest) or [browse all releases](https://github.com/Gr3nDy/Over-The-Limit/releases).

Place `OTL.jar` in your Forge 1.8.9 client's `mods` folder manually.

The source branch is `beta`. It does not contain compiled JAR files.

## Build

Use JDK 8 and run:

```text
gradlew.bat clean build --offline --no-daemon
```

The verified, reobfuscated, smoke-free `OTL.jar` is created in `build/libs/`.
Copy it to your client manually. No build task installs anything into Lunar or another client.
Development and smoke jars stay in `build/dev-libs/`, so `runClient` cannot overwrite the manual-copy release.

Tests only: `gradlew.bat test --offline --no-daemon`.
In-game fixtures: `gradlew.bat runClient -PotlSmoke --offline --no-daemon`.
For a focused run, add `-PotlSmokeScope=teambar` (or `killconfirm`, `bow`, `hand`, or another module name); use the full run for shared-code changes.
Add `-PotlSmokeRemote` to require live lookups from **both** map repositories. Without it, remote checks are explicitly disabled, not reported as passed.

### Sync the bundled map gallery

`python tools/sync_public_maps.py` copies new maps from `Warzone/PublicMaps` (the dataset the mcresourcepile site renders) into `src/main/resources/assets/otl/maps`, with a 170px preview and the map XML, so the gallery ships every map in the jar and needs no request. Re-runs only fetch blobs whose SHA changed; `--dry-run` lists what would be added and `--limit N` stops early. A trailing `christmas`/`halloween`/... folder is a variant of the map above it and keeps the name its map declares for that variant (e.g. "Christmas Country"), never the folder name. The gallery filters by repository, gamemode, seasonal variant and team count; the team count comes from each map's `map.xml` (`<teams>` count, or free-for-all when it declares `<players>`), and jar paths are matched without case so a repository row for a bundled map shows the bundled picture.

### Generate minimap models

The one-off Python converter needs `tools/requirements-minimap.txt` (no new Java/runtime dependency). Run `python tools/generate_minimap_models.py --self-test`, then `python tools/generate_minimap_models.py`. It downloads terrain to the local OpenCode temporary cache and writes `minimap.mesh.gz` alongside each map's assets, plus `assets/otl/maps/minimap-index.json`. Meshes are committed to the repo for on-demand download (they are not bundled in the jar). Completed models are reused on reruns; models and the index are atomically replaced. `build/minimap-generation.json` lists generated sizes, failures and missing terrain. Nether/End-only worlds are supported when there is one unambiguous terrain source. Large sparse maps use section-sized conversion rather than allocating their empty bounding volume. Wait for conversion to finish before making a release build; incomplete `.part` files are excluded from resources.

## License

The mod's source code and binaries are licensed under the **GNU General Public License v3.0**. See `LICENSE`.

Bundled map previews and the terrain meshes downloaded per map are derived from Overcast Community's PGM map repositories and are licensed under **CC BY-SA 4.0** by their respective map authors (see `LICENSE-CC-BY-SA-4.0.txt` and `NOTICE.md`, including `Maps/ATTRIBUTION.txt`). The mod is therefore distributed as a combined work: code (GPL-3.0) and map data (CC BY-SA 4.0).
