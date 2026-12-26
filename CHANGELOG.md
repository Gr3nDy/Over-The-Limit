# Changelog

## v0.12.10

- The observer "Player Stats" head name is now bold red (`&c&lPlayer Stats`) instead of only red.

## v0.12.9

- Observer "Player Stats" player head now sits in hotbar slot 5 and has the red name "Player Stats", with the same skin, lore, clicks and client-side moving and dropping.
- Fixed the observer Player Stats head sometimes leaving a second copy behind when moved: copies made by vanilla inventory swaps or shift-clicks are now cleaned up, so only one head exists.

## v0.12.8

- New observer "Stats" player head in hotbar slot 8 while observing: gold bold name, the player's own skin and the lore "Click to open player's stats". Left-click or right-click opens `/stats`. It behaves like a normal item client-side: you can pick it up, move it around the inventory and hotbar, swap it with hotbar keys and quick-move it; dropping it removes it until you leave and re-enter observer mode or rejoin. Moving the head always keeps exactly one copy, so it no longer duplicates in hotbar slot 8.
- Match details header now shows only the match id, without the map name. Hovering the match id or the map name smoothly grows the text and shows an "Open match in browser" tooltip.
- Hovering a username in the match details player table smoothly grows it while staying inside its column.
- The match link confirmation dialog now has three buttons: Open, Copy Link and Cancel.

## v0.12.7

- Pressing Esc on the `/stats` and match details screens now closes the screen instead of going back to the previous page. The Back button still returns to the previous page.

## v0.12.6

- New client-side ignore list: `/ignore <player>`, `/unignore <player>` and `/ignores` (alias `/ignorelist`). Chat lines and team chat bubbles from ignored players are hidden, nothing is sent to the server, and the list is shared across profiles. Ignoring a player seen online also follows them if they rename, and an offline name is looked up by UUID in the background.
- Observers now always unvote after autovoting, even when "Unvote after voting" is off, so no map is held.
- `/stats` now loads up to 100 recent matches and shows them one at a time in a tinted win/loss/tie card: map thumbnail, Victory/Defeat/Tie with the score underneath, map name and relative time ("10 mins ago"), with previous/next arrows.
- A small list icon button next to the match card opens the new Match History page with 5 matches per page, Prev/Next paging, thumbnails, scores and relative times. Clicking a match opens its details, and the match card syncs to it.
- New match details page: map banner, series/format/service, played time in UTC, duration, winner and team scores (or FFA winner), a Details card with the top kills, deaths, damage dealt, damage received and arrows shot players, and a Damage Dealt bar chart of the top 10 with team-coloured bars.
- Match details stats table: Username, Kills, Deaths, Killstreak, Damage Dealt, Damage Received and Arrow Accuracy, with player head skins. Click any column header to sort, click again to reverse; the active header shows a chevron.
- Player heads and names are clickable: hovering a chart head shows the player's name and grows the head; clicking a chart head, a table username or a Details row opens that player's `/stats`.
- Clicking the match title or map name on a match page opens a confirmation to open `oc.tc/matches/<id>` in the browser, with **Open**, **Copy Link** and **Cancel**.
- `/stats` pages opened from another screen now show a Back button (Esc also goes back) and return to the previous page, including chains like stats -> match -> player stats -> match -> stats.
- `/stats` profile polish: Active Rank card with website rank art and an Active Rank overlay, Trophies card with website icons and a full Trophies overlay, clickable name showing the Crafty name history (8 per page), friends overlay paging (12 per page) with real heads, stat groups with site icons and 4px breathing room, and selectors with a chevron plus hover/open highlight.
- `/stats` labels shrink to fit instead of clipping, slim skins are detected from the skin file, and skin history also includes Crafty's observed skins.

## v0.12.5

- Autovote works in observer again. While observing, 10 minutes without moving pauses autovote until you move again; after moving, the next vote book can autovote normally.
- Autovote now sends client-only chat notices when observer AFK pauses it and when moving enables it again. New **AFK messages** toggle in Autovote settings (on by default).
- `/stats` skin history now includes archived past skins from mcprofiles.me, merged with locally saved skins in newest-first order with duplicates removed. Hovering the skin heads and the black remaining-count head highlights them; the black head opens the full skin history.
- `/stats` Download Skin is now a small download icon at the top-left of the model, with hover/click hitbox and a brief Saved!/Failed colour cue.
- Dragging the `/stats` player model now rotates it around its own centre so it stays in the same spot.
- The `/stats` player model no longer renders in front of the friends or skin history overlays. Both overlays now use an opaque background, and the front-page friends row is centred and capped at 5 friends plus the remaining count.
- **View Profile** in the tab list, team bar and player head menu now opens the `/stats` screen in-game instead of asking to open the website in a browser.

## v0.12.4

- Reliable Chat: names with stacked rank flairs (up to 8 decoration characters, e.g. `*+✰*❖Name`) and names with a spaced nickname after the account (`❖Flamiix Focus Beanes`) are now recognised in team, party, PM, group and welcome lines and in chat bubbles, so those messages land in the right tab and their bubbles show again.
- Reliable Chat: the Team or Party tab you picked now stays selected after sending a message or closing chat - the Y key no longer bounces back to the tab you were on before.
- Reliable Chat: typing `/g`, `/t`, `/team` or `/party chat` with a message sets the channel for the messages that follow, and "Unknown command" / "Changed your chat setting..." replies stay in All as local notices instead of landing in a channel tab.
- Reliable Chat: while the welcome gate is shut (lobby, or before a server's welcome heading is seen), the screen behaves as All and keeps your saved tab for when channels go live.
- Fixed the `/stats` filter race where a slow response for an earlier Service/Series/Format choice could overwrite the newer one.
- `/stats` now shows the player's friends as their real player heads; hover for a name and click a head (or the overflow count) to open their stats.
- `/stats` player model can now be dragged to rotate, has a **Download Skin** button, and keeps a per-player skin history: up to 3 past-skin heads under the level plus a black head with the remaining count. Click a skin head to preview it on the 3D model.
- The skateboard no longer changes your nametag while riding.
- DTM monument outlines no longer appear on CTW maps such as Prisma CTW when a CTW region happens to be named "monument".
- New master **OTL on/off** switch in the HUD editor. Turning it off unregisters every OTL feature (overlays, chat handling, sounds, extra keybinds, background links) and leaves only the P menu and `/otl`; the switch is global and is kept across profile switches.
- `/otl` now checks for updates in the background and only reprints the version line when the answer changes, so it no longer freezes the game while contacting GitHub.
- The updater reads release digests with the JSON parser, so `sha256:` entries are verified reliably.
- Smaller download: bundled map previews are recompressed to 170px palette PNGs (OTL.jar 125 MB → 31.5 MB), and `OTL-source.jar` no longer carries duplicate entries (260 MB → 31 MB).

## v0.12.3

- New **Event Subtitles** module (replaces CTW): PGM's pickup and capture broadcasts — wools in CTW, flags in CTF/KOTF/Touchdown, footballs in Touchdown — are redrawn as small action-bar subtitles above the hotbar, colours copied 1:1, movable in the HUD editor, with separate toggles for pickups, captures and hiding the broadcasts in chat. Matching is anchored to the real broadcast formats, so ordinary chat, player replies, party/PM lines and map tips can never turn into a subtitle or get hidden. Existing CTW choices carry over automatically.
- CTF and Touchdown flag-carrier sky beams now run from the carrier all the way up to the world height limit (256) instead of stopping 32 blocks up.
- Autoupdater fixes: the release jar now carries `version.txt` so `/otl update` verification passes, and the swap waits for the game to exit, renames the old jar to `OTL-old.jar.bak` (never picked up by Forge as a duplicate mod), moves the new jar in, rolls back if that fails, then deletes the backup and any legacy `OTL-old.jar` once done - no large pre-copy and nothing left behind in your mods folder.
- Fixed the baked **Event Subtitles** menu label (the Modules card and settings header showed a missing-texture label after the rename from CTW); all 19 modules now have card art and label guards in the tests.

## v0.12.2

- New **`/stats [player]`** screen: shows the player's full-body skin model (real skin, outer layer, lit) next to their oc.tc overall stats — matches, wins, win rate, kills, deaths, K/D, assists, killstreak, winstreak, wools, flags, cores, monuments, arrows, damage, raindrops, battlepass level and ranked placements. `/stats` opens your own; `/stats <player>` or the search bar opens anyone's.
- The stats screen has a search bar with a magnifier and "Search Player..." hint. Click it to get up to three online player suggestions (proper player head plus name, fake `|` players excluded); type any name and press Enter for offline players too. Service, Series and Format are real dropdown menus (click to open, wheel to scroll, Esc or clicking outside closes) that filter the stats through the site's own stats API.
- The header shows the player's head next to their name, with a green-ringed online dot when they are online, and rank pills from their profile (Moderator, Supporter, Sponsor, etc.) in the site's colours. The footer shows First join and Last seen, and Last seen always stays readable. Skins are fetched for any player, online or offline, with a fallback source; HD skins are handled.
- Reliable Chat: flaired names (`*`, `+`, `**` and similar prefix/suffix decorations, up to 4 characters) are now recognised in PM, group, team, party and authored-by lines, so those messages land in the right tab again.
- DTM monument snapshots are scoped to one world, so a sealed capture in a lobby can no longer hide a monument outline on the next map.
- Auto GG and Autovote no longer fire for observers; the observer Auto GG setting is gone.

## v0.12.1

- DTM outline now traces the monument blocks' real silhouette: only outer edges and corner creases are drawn, so there is no grid line between individual blocks or across a flat face. The original-block snapshot is keyed to the map folder and waits for every chunk of the monument to load, so blocks placed after the map loads never join the outline.
- CTF/KOTF sky beam marks only a flag actually worn on the carrier's head (not a flag lying on the ground), and its colour follows that carrier's nametag colour. The bobbing arrow markers are unchanged.
- Reliable Chat: typing a channel command now switches the active channel tab to match it — `/g` or `/global` to All, `/t` or `/team` to Team, `/party chat` to Party, and `/msg`, `/tell` or `/w <player>` to that player's PM tab.
- Touchdown gained its own **Flag carrier beam** toggle in Touchdown settings (Football page), separate from the CTF beam.

## v0.12.0

- **Autoupdater:** type `/otl update` in chat to update in place. It checks for a newer release, downloads the jar, verifies it (sha256 against GitHub's published digest, plus jar contents and embedded version), backs up your current jar as `OTL-old.jar`, and swaps the new one in when you quit — then tells you in chat to restart the game to finish. Nothing downloads until you run the command.
- Auto GG now triggers **only** on the match-end sound. Chat lines (alerts like “Last bed standing wins!”, player messages ending in “wins!”) can no longer fire it.
- DTM outlines are one box per contiguous cluster of monument blocks (air gaps excluded), fade out as you approach like the arrow, and take the monument's team colour from its owner in the XML (picked colour is the fallback). The same markers cover DTC core maps.
- CTF/KOTF gained the sky beam over the carrier and a dropped flag, and the carrier marker now detects the flag worn on the head slot, which is how PGM actually carries it.
- Reliable Chat: your own team/party lines are shown in their tab even when the echo arrives unprefixed; sends interrupted by a welcome/transfer keep your typed text instead of eating it; your channel survives reconnects; the channel key always opens chat; PM tabs scroll horizontally instead of capping at three. The tab-list selection offset (header/footer read in swapped order on remapped clients) and the colour picker's culled saturation square are fixed.
- The skin overlay layer (jacket/hat/sleeves) renders again whenever no board pose is active; it only hides while a ride pose bends the limbs. Hazard deck wheels are black.

## v0.11.2

- DTM markers polish: an outline size slider (−50% to +200%), arrows that fade out as you approach the monument, and team colours — each monument's arrow and outline now take its owning team's colour (picked colour is the fallback). The same markers cover DTC core maps. Arrows and beams everywhere are depth-tested now, so terrain hides them.
- CTF/KOTF: the carrier marker now also detects the flag worn on the head slot (how PGM actually carries it), and both modules gained an optional sky beam over the carrier and a dropped flag, fading on approach.
- Reliable Chat fixes: your own team/party lines are attributed back to their tab even when the echo arrives without the channel prefix; sends interrupted by a welcome/transfer no longer eat your typed text; your channel survives reconnects instead of resetting to All; and the channel key opens chat even when tabs are off. The tab-list selection offset (header/footer fields read in swapped order on remapped clients) and the hint painting over the server footer are fixed. The colour picker's saturation square was being culled and is visible again.

## v0.11.1

- DTM outline reworked: one depth-tested box around the monument blocks as a group (walls hide it, no more per-block edges), filtered to the monument's declared material so blocks you place inside the region are not outlined. The bobbing arrow still shows through walls over the blocks.

## v0.11.0

- DTM markers now outline the monument blocks themselves instead of the whole region box, with the arrow centred over the blocks; maps whose monuments are sized with `size=` cuboids (Diramu Valley) and mixed-gamemode maps like Depths (dtcm, no gamemode element) are marked too. The outline colour defaults to white and module reset restores it.
- The Sunburst deck is replaced by **Hazard**: diagonal black-and-yellow stripes with worn scratches, under its new name (`/skateboard hazard`). Saved loadouts keep the slot, just with the new art.
- Scooter, cart and dolly no longer render upside down in the Locker preview.
- The Boat HUD icon can be resized in the HUD editor by dragging its corner (and from its page's size slider); the northwest arrow scales with it.

## v0.10.25

- New **CTF** module, a home for capture-the-flag helpers. First features: a **carrier marker** — a small arrow bobbing over the head of whoever is carrying a flag — and a **loose flag marker** over a flag dropped on the ground, so a returner can find it. Both use the flag's own colour and draw through walls. OFF by default.
- New **CTW** module, the capture-the-wool counterpart: PGM's picked-up and captured wool broadcasts are redrawn as small action-bar subtitles above the hotbar, copying the broadcast's message and colours exactly, movable in the HUD editor, with an option to hide those chat lines entirely. OFF by default.
- New **Boat HUD** module: a movable boat icon that is full strength only while you face northwest - the way placed boats always leave facing in 1.8.9 - and rests at a dim opacity you set everywhere else. A gold arrow on the icon always points northwest and hides while you already face that way, and the icon can be limited to while holding a boat or while riding one. Drag it in the HUD editor like the other widgets. OFF by default.
- The **B** emotes (wave, dance, cheer) are gone, with their keybinding, clips and camera setting. Player Animation is the skateboard now, on **N**.
- Reliable Chat fixes: a team/party line (or picking a channel tab) now reopens the channel gate even when a map's welcome heading went unrecognized, so team messages no longer vanish from the Team tab for a whole match; and explicitly clicked channels stick instead of snapping back after sending.
- The HUD editor now only shows frames for widgets whose module is enabled.
- Auto GG no longer leaks into private chat: when the last channel command (/msg, /r, /t, party) left the server in a non-global channel it says "!gg" instead of plain "gg", and player PM/team/global lines ending in "wins!" no longer count as a match ending.
- New **DTM** module: a bobbing arrow centred over each monument block that still has to come down (toggleable), plus an outline box around it in a colour picked with a proper HSV colour picker — the picker also serves the bow arrow-trail colours now, hex fields gone. Blocks already destroyed stop being marked. OFF by default.
- The scooter was redesigned simpler and meaner (one deck slab, gunmetal and black with teal grips), and scooter/dolly arms now tuck in so sleeves hug the body and hands reach the bars.

## v0.10.24

- Two more rides, picked the same way as the cart: a **luggage dolly** and a **kick scooter**. Both are new meshes on the existing ride slot, so they share the loadout, `/skateboard dolly` / `/skateboard scooter`, and the sync field — other OTL players see them too. Baked by `mockups/render-rides.py`, which now generates the cart as well.
- The scooter and the dolly get their own standing stance: feet pointing along the deck with both hands out on the bar, instead of the deck's side-on balance. The scooter's back foot kicks on a push. The cart keeps the deck stance, since it is stood on like one.
- The previews and Locker cards frame each ride separately, so a metre-tall scooter is not cropped like a 13 cm deck.
- Auto vote favorites and Auto vote random moved out of Map Preview into their own **Autovote** module, with a new **auto unvote**: the picks are voted as usual, then the same clicks are sent again after a settable gap, so the vote pays out the raindrops without holding a map. The screen is a normal module settings page and has its own card art. Old profiles with either pick mode on keep working.

## v0.10.23

- The "360 SHOVE IT" lettering had a hairline outline: it was baked with a 4 px stroke while the rest of the trick art uses about 15 px, so at the HUD's downscale the black all but disappeared. It is now baked at the same weight as the other tricks.
- The shove-it pops the nose while it spins. Since it became a full 360 it turned exactly like the tre flip, with only the extra roll to tell them apart; the nose lift now makes it read as a pop shove-it at a glance.

## v0.10.22

- The shove-it is a 360 now, in the animation and in the lettering. The board was only turning half a turn while the trick was named a shove-it; it now spins a full rotation and the popup reads "360 SHOVE IT". The treflip is unchanged: a kickflip plus a full shove-it.
- The combo trick art is baked by `mockups/render-combo.py`, so a rename is a text change instead of a redraw.
- New ride: a shopping cart. Pick it like a deck (last card in the Locker, `/skateboard cart`, or from a loadout slot) and the deck mesh becomes a wire basket on four castors, with the rider standing on the basket floor. It reuses the deck's tricks, sounds and sync field, so other OTL players see the cart too. The mesh and card are baked by `mockups/render-cart.py`.
- The Locker's deck header now reads RIDEABLES, since the list is not only skateboards.
- Jump and landing sounds are back, this time from recordings: a jump on take-off, a hard landing, and a grass landing when the block underfoot is grass. The files are trimmed, peak-normalised and re-encoded from the source recordings by `mockups/prepare-skate-sfx.py`. Rolling stays silent.
- Those sounds play from the rider, with the game's usual distance falloff (silent about 16 blocks away), so other players hear someone else's jump and landing instead of only their own.

## v0.10.21

- The Map Gallery sidebar can be scrolled with the mouse now. The thin bar was drawn but never wired to the pointer, so the only way past the first screenful was the wheel. Drag the thumb, or click the bare track to jump there.
- Fixed maps whose picture lives in their own `default` world folder showing up as a card called "default". The base folder ships only `map.xml` and its `default` world ships the picture, so the card now takes the base map's name — Shifty Sands, not default — and the pictureless duplicate is gone. The same rule names seasonal worlds that were only recognised when the folder was one of the known seasonal words: Water Drop: Directrix's `ranch` world reads as Water Drop: King Ranch.
- Fixed the gallery order for downloaded maps. Bundled names are known before the first sort, but a repository map's name arrives later and the list never re-sorted, so its card stayed wherever the folder name happened to fall — which is why numbered maps could look out of order. A late name now re-sorts the list.
- Fixed the skateboard going permanently invisible after a single failed draw. A mesh that had failed to load once was latched as failed for the rest of the session; it now retries and only gives up after twenty consecutive failures, and the latch is cleared on a resource reload and when leaving the world.
- Removed the rolling, jump and landing skateboard sounds for now.

## v0.10.19

- A grind now counts as a combo step again: starting one adds to the chain and keeps the window open, so it can be chained into the next trick. It still pays no points of its own, and the HUD keeps showing the live grind count beside the name while the rail lasts.
- Fixed OTL service showing Offline on some installs while it worked for everyone else. The certificate was being checked against the raw IP instead of the hostname on older Java 8 runtimes, which failed with "No subject alternative names matching IP address ...". TLS is now layered over an already connected socket with the hostname named explicitly, so the check is on the real name on every JRE. Certificate validation stays on.
- The Offline status now says why, under the light: `Reason: server not found (DNS)`, `TLS rejected`, `connection refused` or `timed out`, instead of a bare "disconnected".
- Fixed the skateboard picker preview drawing black. The silhouette pass is an enlarged black shell; with the depth test off so the board cannot be clipped by the GUI, drawing it after the deck painted over every triangle. The shell is drawn first now, leaving only its rim as the outline.
- Removed the separate Skate Combo module card. The combo popup still toggles from Player Animation settings or by clicking it in the HUD editor, and the card was the reason two textures showed the missing-texture checker in the Modules list.

## v0.10.18

- Fixed the grind chime and popup re-firing every time rail contact flickered. It now sounds once per rail, so walking along a fence row or a line of iron bars no longer machine-guns the sound; the count keeps climbing across the gaps instead of starting over.
- The combo ladder wraps now: past the eighth hit it goes back to the first, so a long chain keeps climbing instead of holding on the flourish.
- Decks have a failsafe: if a deck's texture is missing (an older install, a resource pack overriding it), the board draws the default deck instead of the magenta missing-texture checker.
- An unknown deck sent by another player, or by a newer build, now falls back to the default deck rather than keeping whatever that rider had before.
- The deck count is no longer hardcoded on the network side, so adding a deck later cannot silently downgrade everyone to grip.

## v0.10.17

- Re-release of the 0.10.16 build, bumped so existing installs actually see it as news. The only change is the version number.
- Reminder for deck sharing: a deck picked with `/skateboard` or the picker shows for other OTL players on the same build. Older builds draw everyone on the grip deck.

## v0.10.16

- Skateboard tricks now pop a Takeover-style combo: baked art for ollie, kickflip, shove-it and tre flip with a teal `Combo xN` beside it. The chain is uncapped and each trick pops in.
- The popup is a HUD element in the editor, so it can be moved, turned off with Combo popup, and scaled with the new Combo size slider.
- Grinds no longer extend the chain: they keep it alive and count up beside the GRIND art instead.
- Eight combo sounds cut from the reference clip replace the old single chime: a rising ladder, then two runs, with the long flourish held as the max-combo sound.
- Fixed the trick art being cut off at the left and right edges: the ink is centred in its canvas, and the pop animation is pulled back inside the screen instead of pushing a right-anchored popup off it.
- The deck is textured now: grip top, ply rim and flat truck and wheel patches sampled from a 256x256 skin, with an inverted-hull silhouette.
- Four decks: Grip, Black, White and Red. `/skateboard` opens the picker, `/skateboard red` picks one by name, and other OTL players see the deck you ride.
- New Skateboard screen (Player Animation, then Skateboard deck) with a live 3D preview of the deck; hovering the card turns it.
- Tre flip is the fourth trick: the rider flicks and the deck spins on both axes at once.
- Grind sparks can be turned off from Player Animation settings, which now holds only the module toggle and the skateboard options.

## v0.10.15

- Fixed map previews that went permanently blank after one failed image decode; they now retry, and a real failure is logged with the map's folder.
- Fixed the book hover preview for map names long enough to wrap onto a second row.
- Gallery sorts numbers before letters, then alphabetically.
- Gallery filters now use MCResourcePile's own taxonomy: its 14 game tags instead of the 27 folder names, its team buckets (free for all, 2, 3, 4, 5-7, 8+), and an Editions group whose "Variants" entry matches maps that declare variant worlds. The sidebar is one scrolling column with a visible scrollbar, so no filter is hidden below the fold.
- The online count now counts OTL users anywhere on the server (the tab list), not only players standing in your current match.
- Fixed the skateboard deck sitting inside the boots for the whole jump: the deck now drops with feet that leave it and pops back up under them during an ollie.

## v0.10.10

- Made the bow charge indicator an unobtrusive 8-pixel line below the crosshair.
- Added brighter arrow trails and color pickers with nametag-color defaults.
- Improved hiding arrow crit particles, including fast arrows between tick samples.

## v0.10.9

- Shrunk the bow charge bar and styled it like Minecraft's item durability bar.
- Arrow trails use the shooter's nametag color by default, with separate custom hex colors for your arrows and other players' arrows.
- Auto GG now matches the wither sound names used by AutoGG 1.3 without filtering by distance.

## v0.10.8

- Added `/raindrops`: PGM's own reply is shown first, then OTL prints current and last session raindrops, matches played and average. It counts every PGM `+N raindrops | reason` line and stamps the last session with its date and time.
- Removed the Sit module and its custom seated poses.
- Fixed a render crash when an arrow is stuck in a player using the animated player model.
- Added a bow charge bar to Bow Optimizer settings.
- Update checks now read the beta-branch `version.txt` with a short timeout; `/otl` rechecks on demand and still opens the exact release page.

## v0.10.7

- `/otl` no longer reports a stale startup check as "Up to date": answers older than a minute show "checking..." and the command re-queries GitHub, posting a clickable line when a newer release is found.

## v0.10.6

- The update notice on join and the `/otl` reply now link to the exact release they name; clicking either opens that release's notes.
- Added `OTL: sending here/board` log lines so a missing peer can be traced to one side of the connection.

## v0.10.5

- `/otl` now also reports update status: the newest release tag and download page when an update exists, "Up to date" otherwise, or a short note while the background check is pending/unavailable.
- The GitHub check starts once at launch on a daemon thread, so the command stays instant and works even with "Update notice on join" turned off.

## v0.10.4

- Typing a `/` command while the Team, Party or a PM tab is selected now switches back to the All tab and keeps the text you typed.

## v0.10.3

- Auto vote now casts exactly once per match. Reopening the vote book, a changed vote list and the chat vote header can no longer reset the guard; only PGM's match-end line starts the next vote phase.
- Added a one-line log entry showing how many maps the auto vote cast, so the count is visible in-game.

## v0.10.2

- Fixed random auto vote casting on every vote-book reopen, which could vote for the whole list. It now votes once per vote phase, and still starts a new vote when the next match begins.
- Added a one-line game-log notice for the first presence and board event in each session, so online sharing can be diagnosed.

## v0.10.1

- Random auto vote adds exactly one map and never votes the whole vote list.
- Favorites auto vote is unchanged: every favorite in the current vote is still voted.
- Pinned the Online status light to the top of the module screen header.
- Added `/otl` to show the installed Over The Limit version in chat.
- Fixed Bow Accuracy resetting on `/map` replies, which could turn a live 33% into a fresh 100%.

## v0.10.0

- Moved the Map Gallery filters into a vertical sidebar on the right, grouped under Repository, Games and Saved.
- Game filters are now a scrollable list instead of a single cycling chip; all filter choices still persist with the profile.

## v0.9.9

- Random auto vote is now independent: with both switches on, OTL votes every favorite in the current vote and one additional random map.

## v0.9.8

- Added Map Preview auto voting: vote every favorited map in the current vote, or one random map when no favorite is available. Both switches are off by default.
- Added gallery filter chips for repository, gamemode, favorites and bundled maps. Filter choices persist with the profile.
- Fixed variant names showing the wrong map preview by resolving aliases to their parent `map.xml`.
- Fixed Bow Accuracy missing custom PGM crossbow shots and not resetting on a new world.
- Fixed `/map` replies re-arming Auto GG.
- Shipped the new settings keys; existing saved settings and profiles are left untouched.

## v0.9.7

- Updated the shipped Default profile to the new HUD layout, module switches and PGM setting choices.
- Existing profiles and saved settings are left untouched.

## v0.9.6

- Fixed the crash when holding Tab on a Touchdown map: the Touchdown card now yields to the player list.
- Hardened the clickable player list against zero-sized displays, unbound keys, missing objective scores and bad HUD frames.

## v0.9.5

- Queued Supabase presence and skateboard broadcasts until the channel finishes joining.
- Preserved the original skateboard model and animation presentation.

## v0.9.4

- Replaced the skateboard mesh with the upgraded combined model.
- Added the upgraded board materials and textures.
- Hardened Supabase broadcast handling and accepted both supported broadcast payload shapes.

## v0.9.3

- Fixed a render crash when arrows are stuck in a player using the animated skate model.
- Kept hidden skin-layer model boxes available for Minecraft's arrow renderer while preventing duplicate layers.

## v0.9.2

- Added client-side skate poses for board deployment, riding, pushing, and tricks without changing the hitbox.
- Improved alignment of skin layers, vanilla armor, and head-slot items while skating.
- Moved the OTL service light clear of Search.
- Reduced false match-end triggers from map wither sounds.

## v0.9.1-beta.1 - OTL menu redesign

- Added the PNG-backed module grid, profile rail, and hosted settings layout.
- Restored the OTL online status and player presence display.
- Fixed module-menu scrollbar dragging and profile editing flow.

## v0.9.0 - 23/11/2026

### Added
- **Other OTL players can see your skateboard** — press **N** and everyone else running OTL sees the board under you, including your ollies. Nothing is sent to the game server: OTL clients talk to each other directly. Only your name and whether a board is out are shared.
- **Who else uses OTL** — the module menu header now shows the OTL service status and how many other OTL users are in your world, e.g. `Online · 3`. Hover it for their names. A name only counts when the server also lists that player in the world, so nobody can fake a presence.
- **Online features switch** — Player Animation has one switch for everything that uses the OTL service. Off means no connection at all.

### Changed
- **Teleport to player is now the first option** on every player menu, ahead of View Profile. This covers Team Bar heads, the expanded roster and the Tab-list player menu.
- **Team roster screen** — opened by clicking a team card in chat. Rows are taller, and the player you are on has a bigger head. It no longer lets the HUD behind it react to hover, and the whole roster is reachable, not a truncated list.

### Fixed
- **Skateboard never appeared** — the board's mesh was baked into a buffer far too small for it, so loading failed on the first frame and **N** did nothing at all. The buffer is now sized from the real vertex count.
- **Hovering through the roster** — the Team Bar drew and answered hovers on every screen, so cards behind an open roster still reacted. It now only runs in chat, the one screen its cards are clicked from.

## v0.8.0 - 2026-11-21

### Added
- **Skateboard** — press **N** to take out or put away your board. You can rebind the key in Controls. The board is client-side: only you see it.

### Fixed
- English kill feed messages such as `Alex was slain by Player's Iron Sword` now show the attacker and weapon instead of treating the whole phrase as a mob.
- Team cards sit side by side with heads level with the clock, scores on their own cards, aligned objectives, and separate background and outline opacity.
- Improved translated kill-feed messages and tooltip layout, and enlarged the client-side skateboard.
- **Team Bar clock sat left of centre** - the bar's default anchor was a hand-tuned fraction that only landed on the screen centre at the width of the editor's preview bar. Every real bar sat a pixel or three left, and a wide one drifted far enough to see. It is now a true centre anchor, exact at every bar and screen width.

## v0.7.2 - <PII type="DATE" id="20"/>

### Changed
- **Reliable Chat no longer takes over the client's chat** - OTL used to replace the game's chat object and swallow every incoming chat message before the client saw it. Other chat mods saw nothing, and the HUD's own drawing could leave a tinted GL colour behind for whatever was drawn next. The client's chat now receives every message untouched and draws the **All** tab itself, exactly as shipped. OTL only replaces the chat *draw* while a filtered tab is selected, and those tabs now use the same backdrop, fade and position as the All tab. Scrolling, page keys, link hover and clicking all act on whichever tab is on screen.
- **Channel tabs switch** - Reliable Chat's General page now opens with a **Channel tabs (All / Team / Party)** switch. Turning it off hides the strip both on the HUD and while typing, leaving the client's own chat, and the selected channel returns to All so nothing is left stranded on a hidden tab. With the tabs off the Team and Party chat keys do nothing, since there is no channel to send to, and "Message player" falls back to a plain `/msg`.
- **Tabs only while typing** - a second switch keeps the channel strip off the HUD and shows it only when the chat is open. An empty input line now also names the channel the message will go to, so the strip is never the only clue.
- **Private messages read as a conversation** - in a private tab the other player's name is drawn light purple and your own name plain white, so which end of the message is which is clear without reading the prefix. Only the name in the prefix is recoloured; the message itself keeps the server's colours.
- **One chat background slider** - Appearance used to have two sliders for the channel strip, one for each of its two states. They are now a single **Chat background** slider for the whole chat: the backdrop behind every line, on every channel including All, and the channel strip on the HUD and while typing. 100% is the client's normal look; it now also drives the game's own Chat Opacity, so the All tab matches the rest.

### Fixed
- **Kill feed cause on every language** - PGM writes death messages in each player's own language, so outside English the feed could only read the names and drew the plain skull for every kill. The translations PGM ships are now matched too, so the bow, explosion, melee, fall, fire, magic, cactus, anvil and drown icons come back in all 25 supported languages. German, French, Japanese, Thai and Chinese resolve every template, Korean 98% and Russian 97%, with no line left as a bare skull in either. English is untouched and still uses the hand-written templates.
- **Kill feed on translated clients** - German, Dutch, Swedish, Danish and Afrikaans glue a possessive onto the killer's name (`{1}s` renders as `Bobs`), so a line read as words found no killer and the death was dropped. A name is now matched as the longest known account name starting where the previous one ended, which also covers Japanese, where PGM writes both names with nothing between them. Affected 49 of 83 German killer lines and every Korean one.
- **Kill feed hover box** - a long translated death line could draw off the left or top of the screen. The box is now measured and clamped inside the screen on all four edges.

### Added
- **Team counts instead of heads** - a Team Bar switch replaces every team's row of heads with the number of players online, with that team's colour as a bar underneath. Each team keeps its own number, so it reads the same on a two-team map as on an eight-team one, and maps with eight teams count automatically because that many rows of heads no longer fit under the clock. Hovering a number lists everyone in that team. The team's score and objectives sit under its count, never beside the clock.
- **Update notice** - the first time you join a server in a session, OTL asks GitHub for the latest release and prints one chat line with a download link when yours is older. The check runs on its own thread, says nothing when it fails or is up to date, and can be turned off under PGM settings, CLIENT, "Update notice on join".

### Fixed
- **FFA objectives** - on a free-for-all map every player is their own team, so a control point or a flag had no side of its own and was dropped: Item Sumo showed the score with no point beside it. Those objectives now sit under the player grid, below the heads they score, centred on the bar.
- **Team Bar with heads hidden** - the team name and its objectives hung below an empty head row. With heads off there is no row to fill, so the name now sits level with the clock and everything under it moves up with it.
- **Chat looked doubled on Team and Party** - the client's own chat kept its lines and painted them behind the filtered tab, so the All tab showed through. A filtered tab now blanks the client's own display list and All rebuilds it from history, which the mod never touches.
- **Team Bar disappeared with Team or Party selected** - hiding the doubled chat cancelled Forge's chat event, and that also skipped the frame's own chat stage, which is where the bar is drawn. The bar kept running behind the scenes but never appeared. The event is no longer cancelled; the client's own lines are blanked instead, so the bar and the channel strip stay on screen.
- **The whole HUD could vanish with it** - the Team Bar, kill feed, minimap, bow accuracy, kill confirm, region borders, touchdown card and channel strip all drew on that same chat stage, so anything that cancelled it took every one of them at once, while their clocks and tracking kept running. They now draw on the hotbar stage whenever the chat stage has not been seen for a frame, so a chat mod cannot hide the HUD again.
- **Player list middle-click froze you** - opening the clickable list stopped the player dead, killed the sprint and dropped a jump. It now keeps whatever you were doing when you middle-clicked: speed, sprint and the jump arc all carry on, and only keys pressed while the list is up are ignored. Closing the list re-reads the keyboard, so a held W keeps walking without a re-press.
- **Team Bar heads looked too rounded** - the rounding cut two of the eight face texels from every corner, a quarter of the side, so a head read as a circle. It now clips one texel per corner: the edge is just taken off and the face stays intact.
- **Kill feed drew a bone for ordinary player kills** - PGM writes most player kills as "X was killed by Y", which names no weapon and was read as an unknown cause, so the feed showed the bone icon for the commonest kill line on the server. A line that names an attacker now counts as a melee kill in every language, including PGM's own translated wording where the same key covers both. Two other lines PGM writes were dropped outright: a spleef or a fire death owned by a block rather than a player.
- **Kill feed kept the skull for deaths that do have a cause** - falling into lava, drowning, a cactus or a plain fall has no killer, so the feed drew a skull over a cause it already knew. The skull is now only for a death with nothing to read.
- **The two sides of the clock did not mirror** - with the compact bar, a team's score and its flag share one line. The left line is right-aligned against the clock, so the flag was what touched the time; the right line kept the sidebar's own order, so its score sat against the clock and the flag was pushed out to the outer edge. Both sides now put the same marker nearest the time, and a row of several state markers runs back toward the clock on the right too.

## v0.7.1 - Nov 20 2026

### Changed
- **Team Bar shared flags stay centred** - a flag both teams can capture is printed in one shared section, so it now sits under the clock in every state. Following the carrier made the row jump from the centre to a team's side each time the flag changed hands; the arrow still takes the carrier's team colour.

### Fixed
- **Delete profile confirmation** - clicking Yes deleted the profile but left the confirmation on screen. The menu was refreshed in place without being made the current screen again, so the dialog had nothing behind it and never went away.

## v0.7.0 - Nov 20 2026

### Added
- **Team Bar hide vanilla scoreboard** - an option to hide the sidebar while the bar is up, so the clock and objectives are not drawn twice.
- **Non-English servers** - PGM translates its own chat per player, so an English-only matcher saw nothing on a German or Japanese client. Three language-free signals replace it: a death line is read from the two account names it carries (the victim first, the killer second) rather than the words between them; the end of a match is read from the wither sound PGM plays to every participant; and the welcome block's map name comes from its heading, which is wrapped in a rule of dashes rather than words, so the block ends on that rule instead of on the translated author line. A death with only one name in it - a fall, a starve - is deliberately not guessed at, because a join message has the same shape.
- **Menu header** - the module browser now opens with `MODS` and `SETTINGS` sections in the header, like the launcher's own strip. `SETTINGS` holds PGM's `CLIENT` tab and `SERVER` tab, so the profile rail no longer needs a separate PGM button.
- **Clickable player list** - middle-clicking while the player list is up frees the cursor and keeps the real list on screen, so clicking a name lands on the row you can see. The menu offers View Profile, Teleport to player, Add Friend and Message player; middle-click again closes it. The CLIENT tab of the `SETTINGS` page holds the single on/off switch for it.
- **Team Bar rounded heads** - an option to draw each head as a rounded tile instead of a square one.
- **Reliable Chat global channel** — the All tab sends plain chat, the same text vanilla would send, instead of prefixing `/g`. Team, Party and private tabs keep their command prefixes.
- **PGM settings page** — the `SETTINGS` header section opens PGM's own server settings (chat, death messages, picker, join, DMs, observers, sounds, vote book, stats, effects, time). CLIENT/SERVER tabs match the `/settings` menu; picking a value sends the same `/toggle` the server expects, so the server stays the source of truth. The server page is disabled until a PGM server is detected.
- **Redesigned interface** - every OTL menu now shares one dark surface (`#12141B`) and a blue accent (`#3B82F6`), green/red switches, blue slider fills, rounded panels with 1px outlines, filter chips, and module cards with an icon slot, OPTIONS button and a coloured ENABLED/DISABLED/LOCKED pill. The module grid drops to two columns when three would truncate names; the map gallery cards, map card, vote book cards and Face Rig panes use the same 1px `#2A2E38` frame with recessed thumbnails and a blue hover ring.
- **Vanilla boss health bar** — optionally hide the vanilla health bar while keeping its name visible.
- **Team Bar hide player heads** - optionally remove the heads and reclaim their space while keeping the clock and objectives; the team-colour line stays on its own.
- **Team Bar colour line** - hovering it names the team it belongs to, so the line is usable without heads.
- **Team Bar stacked text** — an optional score display with the current value over the target and a divider between them.
- **Custom Vote Book** — sponsored maps have a gold border; hover to see who sponsored them when the server supplies that information.
- **FFA Team Bar** — player heads are centred beneath the clock, with a horizontal player-colour line and the player's live numeric score beneath each head.

### Fixed
- **Command warnings stay in the tab that sent them** - a `⚠` line from the server now lands in the channel you typed in, not in All. A tab that turns plain text into `/t` or `/party chat` had not recorded itself as the speaker, so its warning fell through to All.
- **Your own messages no longer count as unread** - a rank or guild tag on either side of your name (`(Blue) Alex [VIP]: hi`, `[VIP] <Alex> hi`) hid the fact that the line was yours, so All showed an unread badge for it. Those lines also route to Team instead of All now.
- **Reliable Chat tab and channel stay together** - sending a message never moves the visible tab. A typed `/t` used to switch the strip to Team as a side effect, so the next message went to team while the strip still said All; the tab is now the only thing that decides a channel.
- **Player list stops the player** - middle-clicking the list while walking no longer lets the player run on under the cursor: the list releases the movement keys and holds them released until it closes.
- **Ranked names in the player list** - a rank or guild tag around a name no longer hides the player: the click resolves the account name inside the row instead of requiring the whole row to be a bare name, and a row like `0/75 Red` still cannot pass itself off as a player.
- **Player list rows under a client that subclasses the tab overlay** - the header is now read from the overlay's real class, so its height is counted and rows are no longer hit-tested one row high. Ordering comes from PGM's own `TabView` slot numbers when the server provides them, and a click within one row of a name opens that name instead of doing nothing.
- **Clickable player list on PGM** - PGM draws its tab list from fake entries whose visible text is the real name, and pads it with score rows. The click now resolves the name the row is actually showing, so View Profile and Teleport work in a match instead of opening nothing or the wrong player. Blank rows keep their place but never open a menu, and the hover highlight covers the whole name cell instead of a name-width sliver. Rows are ordered and named by the client's own tab overlay rather than a copy of its sort, and the popup is drawn after the list instead of underneath it.
- **Clickable player list exit** — leaving the list hands the mouse back: a list held open by the key closes when the key is let go, and a toggled one closes on the next press of the same key.
- **Team Bar on three- and four-team maps** — a team's objectives now find their own block of heads by team name instead of the order PGM printed them. The sidebar sorts teams by score while the bar sorts by the map's team order, so a shuffled sidebar used to drop goals under another team's row or pile them at the bottom. Compact markers are also grouped per team, so one team's icons never sit on the line that belongs to the block above it.
- **Team Bar reconnect** — the bar can reappear when a welcome returns to the same map after leaving a match.
- **Team Bar shared flags** — a carried flag sits on its carrier's side of the clock like any other objective, so its arrow hugs the time instead of drifting to the outer edge. Several flags on one team each repeat that, and compact mode keeps only their markers on that side.
- **Team Bar control points** — match ownership colours against live team score labels when available, including four-team KOTH maps such as Toca.
- **Team Bar** — selecting Teleport to player closes chat after sending the command.
- **Team Bar hide on player list** — also detects player-list render events for toggle-style clients, with the held key as a fallback.
- **Team Bar objective progress** — percentage-based objectives, including cores and control points, use the selected text or bar style; hover a bar for its name and exact progress.
- **Team Bar score bars** — right-side horizontal bars fill from right to left, mirroring left-side bars; both styles have rounded pixel corners and quarter markers.
- **Team Bar with empty teams** — reserve distinct team columns and ignore synthetic sidebar row teams, so a single populated team cannot absorb other teams' objectives.
- **Team Bar clock** — the time-limit countdown turns dark red at five seconds remaining.
- **Team Bar** — automatically hide only the duplicate `Time Remaining` boss bar while Team Bar is visible; other boss bars are unaffected.
- **Kill Feed** — temporarily disabled unreliable assist attribution; kill/death entries and Kill Confirm assist rewards remain available. Lava and fire use Minecraft's lava-bucket and fire textures.
- **Team Bar score display** — the optional horizontal and vertical bars also work for numeric team scores with an explicit target, such as `100/200`; hover a bar for the team name and exact score. Scores without a target remain text.
- **Team Bar respawning players** — recognize PGM's synthetic tab-list entries when checking whether a player is still online, so their head can remain faded during long respawn waits.
- **Team Bar shared flag objectives** — show PGM's shared flag state and numeric countdown in compact and named layouts, independently of control point tracking. A flag with no confirmed carrier stays centred beneath the clock.

## v0.6.2 - 2026-11-17

### Known issues
- Score display has been reported not to work in some situations; the cause is not yet confirmed.

### Added
- **Team Bar header above the clock** (default None) — a three-way choice of None, map name or gamemode, drawn bold in the server's own colour. Hovering it shows the other one plus the map's author. The map name and author come from the server's welcome block and its `Playing <map> by <author>` line; the gamemode is the sidebar title, which PGM renders as the map's mode.

### Fixed
- **Team Bar clock colour** — the live/count-up clock is gold instead of green, matching the pre-match clock. A time limit stays yellow and turns red in its last 25 seconds.
- **Team Bar objectives on 3+ team maps** — each team's block is now followed by that team's own objectives, so on a four-team bar a score can never sit under another team's row. Teams with nobody online still print theirs below the stack.

## v0.6.1 - 2026-11-17

### Added
- **Team Bar head actions** — with chat open, click a player's head for View Profile (`https://oc.tc/PlayerName`, after a link-confirmation warning), Teleport to player (`/tp PlayerName`), Add Friend (`/friend add PlayerName`), or Message player, which opens that player's private chat tab. Menus follow the head, stay on screen, close when chat closes, and leave teleport/friend permissions to the server.
- **Team Bar symbolic scores** — read PGM's circle, square, heart and pipe score displays as live numeric team scores, including Tom Brady-style Touchdown maps. Match each row's team-coloured arrow to its actual team; unknown/ambiguous teams are not guessed. Works with control point tracking disabled too.
- **Two-row compact objectives** — one to three markers keep their existing layout; four or more form two balanced horizontal rows aligned vertically with the player's heads and clock.
- **Team Bar: Control point tracking** (ON by default) — neutral control points and their capture progress are centred below the clock. Captured points appear below their controlling team's side and stay there during enemy capture attempts until PGM changes the point label's owner colour. Supports multiple points, retains live text colours/icons, and can be disabled per profile.
- **Score display option** — a symbolic score can show as text (`2/5`), a horizontal bar, or a vertical bar. A bar fills with the team's colour toward the confirmed target and shows the number on hover; maps with no confirmed target keep the `2 pts` text.

### Fixed
- **Symbolic score targets** — show current/target when unfilled scoreboard slots confirm a target, retain that confirmed target through the final point, and clear it on a new match. Without a confirmed target, show points beside the normal clock instead of inventing a first-to score; supports zero-point time-based rows too.
- **Pre-match Team Bar clock** — gold while waiting for the match and during its start countdown; live-match timer colours are unchanged.
- **Hide arrow particles only worked on other players' arrows** — three separate gaps: the critical-hit flag was cleared at tick *end* (a tick after your own bow's sparkle had already been rendered), the particle filter was installed once and lost when Minecraft rebuilds its effect renderer on a world change, and server-broadcast sparkle packets were never filtered. The flag now clears at tick start, the filter reinstalls with each renderer, and matching crit-sparkle packets are dropped as well.
- **Owned control-point layout** — site names fill horizontally beneath their team's heads before wrapping onto another row; neutral-point height is unchanged.
- **Neutral point progress ordering** — the percentage leans toward the side of the team capturing the point (percentage first for a left-column team, name first for a right-column team), so the live progress sits on that team's own side of the clock.
- **Team Bar scoreboard text colours** — preserve colour changes inside score fractions, progress and objective names in both modes, including PGM's white current score, dark-grey slash and grey target score.
- **Custom Votebook missing player skins** — use player-list profiles for stats portraits when players are outside world-render distance. Keep previews while the GUI is open, allow pending skins/slim models to update, and match full account names instead of partial names. Loaded players still supply their available equipment.
- **Team Bar objective layout** — compact markers stay beside the clock; named objectives stay below their team name, mirrored as `Name [icon]` on the left and `[icon] Name` on the right.
- **Missing icons and cut-off names** — both modes keep the scoreboard's live state icon and colour. Non-compact names are kept in full and wrap when necessary instead of being shortened or dropped.
- **Part-destroyed monuments were dropped entirely** — PGM's touch glyph (`✳`) was not a recognised state, so a DTM monument someone had started breaking disappeared from the strip until it was finished. That state now shows like PGM's ✔/✕, and a destroyable's precise breaks (`55% 11/20`) stay with the state instead of being read as part of the monument's name.
- **Objective team grouping** — always follow the live scoreboard's team blocks, including multiple objectives and opposing-colour wool names. Objective names, colours and map XML no longer override the scoreboard grouping. Rows outside any team block are not guessed onto the left.
- **Objectives disappearing on PGM** — normalize formatting prefixes in live team display names before matching scoreboard headers, keeping every objective in the matching team block.
- **Normal Team Bar clock** — green instead of white; countdown and warning colours are unchanged.

## v0.6.0 - 2026-11-16

### Added
- **Team Bar objectives** (ON by default) - PGM's own sidebar objectives sit beside the clock, one line per sidebar row: Capture the Wool wools as coloured squares that change with their state (hollow untouched, half picked up, filled placed, each in the wool's colour), destroyables and other goals as their label and progress, and team scores as `12 Red` / `3/10 Blue`. Each team's objectives sit on that team's own side, to the left or the right of the time, in the same order the sidebar prints them. Everything is read from the sidebar PGM already draws, so a mode with no goals simply has no strip, and a line is capped at a third of the room beside the clock so it can never push the bar off screen. The clock stays on the exact centre.
- **Compact objectives** (OFF by default) - drop the objective names and keep only the markers, one line per side. Open chat and hover a marker to see which objective it is.
### Fixed
- **Objectives order** - a goal now reads `[icon] Name`, the same order PGM's own sidebar prints, so the icons always end up nearest the clock instead of trailing the name.
- **Objectives on the wrong side** - a team's goals printed above its name in the sidebar were left with no team and every one of them landed on the left side of the clock; each row now takes the nearest team name in either direction.

## v0.5.0 - 2026-11-16

### Added
- **Touchdown player card**: a short celebration card after each touchdown, with the scorer's and the confirmed passer's half-body portraits wearing their own armor, the team, the estimated pass distance and the score. Five animation styles, movable in the HUD editor. It only appears on confirmed PGM touchdown events and never invents a score or a pass distance.
- **Team Bar head names**: open chat and move the pointer over a head - it grows slightly and the player's name appears, clamped to the screen.
- **Team Bar: hide while the player list is open** (OFF by default) - the bar disappears only while you hold the player-list key, then returns.
- **Team Bar dead-head opacity** - dead players fade instead of vanishing, and now stay through long respawns; 25-100%, default 50%.
- **Minimap fades out unavailable maps** (OFF by default) - a map with no minimap no longer leaves an empty frame behind, and the minimap fades back in on the next map that has one.
- **Arrow trails** - a flying arrow draws the same fading contrail as the football, so a shot is easier to follow.
- **Arrow sparkles off** - the Bow Optimizer can hide the vanilla critical-hit sparkle an arrow leaves behind.
- **Football trail off** - Touchdown can hide PGM's redstone particle trail around a football you can see.

### Changed
- **New factory defaults**: Team Bar 10 heads at 150%, Kill Feed 96% with deaths hidden from chat, Kill Confirm without its background panel, Bow Optimizer on with the hit marker and the accuracy HUD off, Face Rig on, team bubbles on, unlimited chat history, and Auto GG on with a 5-second random delay. HUD defaults moved: the touchdown card to the right edge, region text to the right, bow accuracy to the left, and the Team Bar slightly below the top edge. Existing settings are untouched.
- **Bigger held football**: drawn at 0.85 of the item space instead of 0.7.
- **Removed the Height Limit Overlay and Server Notices modules**, along with their settings.

### Fixed
- **Player card lost the passer's armor** when that player was not loaded at the instant of the throw; the card now uses equipment it saw in the last ten seconds and shows no armor rather than guessing.
- **Winning touchdown showed no score**: PGM omits its usual score line on the winning point, so the card now reads the final score from PGM's symbolic sidebar, viewer's team first.
- **Normal snowballs** are no longer drawn at the football's scale; only actual Touchdown footballs change.

## v0.4.0 - 2026-11-15

### Added
- **Ball trail**: the thrown Football draws a fading white contrail behind it - one thin line, its newest end brightest, about a second and a half of flight - so a long pass is easy to follow across the map. A line strip drawn straight in the world, not particles. Toggle it under Touchdown → Ball trail.

### Fixed
- **The flag mostly stayed a banner**: PGM's touchdown flag is not a banner block - it is a floating banner **item** spinning at the post. Only banner blocks were converted, so on most maps the flag never turned into the football. The floating flag entity now becomes the ball, keeping the flag's own hover and spin, while a banner worn on the carrier's head stays a flag so you can always see who has it. No refresh is needed - the swap is live, per frame, and switches the moment PGM announces the map.

### Changed
- **Works on any PGM server**: the mod only switched on for a handful of known addresses (`play.oc.tc` and friends), so on any other server - a private test server included - every module stayed inert even though the server was running PGM. The mod now recognises PGM from its own chat lines (`The match has started!`, `Time Remaining: 5:00`, `Playing <map> by <author>`, `has ended the match.`) and switches on for that server, then forgets it again when you leave or join somewhere else. A server that is not PGM is still left alone.
- **Football looks like a football**: the ball is dark maroon leather instead of flat brown, with a white stripe near each tip and seven laces down the middle, and it is drawn at 0.7 of the item space instead of 1.25 - it was bigger than the block-sized slot it sat in, so it filled your hand and your inventory slot.

## v0.3.9 - 2026-11-14

### Changed
- **Team Bar layout**: teams are listed in a fixed order by team name, so a team keeps its column for the whole match and the bar never reshuffles when players join or leave. Left rows are flush against the clock and grow leftward, right rows are flush against the clock and grow rightward, so no empty space sits next to the clock. Ten heads fill a row and a bigger team wraps onto the rows below at full size instead of shrinking its heads.
- **Team Bar clock** is locked to one source for the whole match, so the boss bar, sidebar and tab footer can no longer fight over the display and make the number jump.

### Fixed
- **Touchdown flags sometimes stayed banners**: an older map lookup could overwrite the current map's detection. New map announcements now invalidate earlier lookups, and an unknown map can also be identified by a Touchdown gamemode in the sidebar.
- **Touchdown crashed when you took the flag**: a banner *item* (the flag on a carrier's head, or any banner in a slot) has no world, and the banner renderer called `getBlockType()` on it, which threw a `NullPointerException` every frame. Each throw also skipped the item renderer's matrix pop, so the GL matrix stack filled up and the client died with `1283: Stack overflow`. Banner items now go straight to the vanilla renderer.
- **Touchdown flags that were still banners**: PGM places a flag from a block face, so on some posts it is a wall banner rather than a standing one, and only standing banners were converted. Both kinds are now replaced.
- **Touchdown stayed on after its map ended**: once a Football had been seen, every later map kept drawing footballs, because nothing but a world reload cleared the flag. The Football signal is now re-read per match and a map we can name always overrides it, so a leftover Football in the inventory cannot make the next map a Touchdown map.
- **Touchdown only worked on some maps**: the map name was read only when the server's message began with `Playing`, but PGM wraps that line in a strikethrough rule and sends it inside the join welcome block, so on a real server it was never recognised and the flags stayed flags. The line is now found anywhere in the message, so every PGM server is detected.
- **Team Bar clock stays centred** when no teams exist yet or you are watching from the observer team. The bar was placed using the HUD editor's preview width (which invents placeholder heads), so a clock-only bar landed up to ~90px off centre. The clock also no longer disappears when no team is on the scoreboard.
- **Team Bar clock colours**: a time limit turns **red** in its last 25 seconds as well as at the count-in, and stays **yellow** above that.
- **Team Bar heads no longer flicker to Steve**: a head is only re-sampled when the player's skin actually changes, and the fallback skin is never cached.
- **Votebook `(You: 12)`**: PGM's value inside the tag now moves to the `(You)` line instead of being glued onto the end of your name as `: 12)`.
- **Votebook name colours**: a name that changes colour part-way (rank tag, then the name) now keeps every colour code instead of being drawn in one colour.
- **Reliable Chat scrollbar** is a slim rounded pill instead of a boxed bar with `^`/`v` arrows, and can be turned off under Reliable Chat → Appearance.
- Reliable Chat no longer leaves the history scrolled up: closing the chat returns it to the newest message, and the floating `New messages` indicator is gone.
- **Settings-screen scrollbar** can now be clicked and dragged; before it was drawn but ignored the mouse, so long pages could only be scrolled with the wheel.
- **Team Bar clock showed the wrong time**: the source lock trusted whichever clock line it saw first, even one that never counts. PGM's sidebar can carry the map's configured limit while the live time sits elsewhere, so the bar sat on a number that was simply not the match time. It now follows the source whose value actually moves, re-syncs within a couple of seconds of joining a match in progress, and keeps its lock while that source is still counting so two live sources cannot make the number jump.
- **Team Bar clock showed no time limit at all**: PGM sends its time limit as a **chat** message - `Time Remaining: 5:00`, once a minute - and puts it in no boss bar, sidebar or tab footer. Chat was not one of the bar's sources, so on those servers it never saw a clock and counted up from the kickoff, which is why a timed match looked untimed and the number sometimes jumped to a plain count. The chat line is now read like any other source, so the limit shows and keeps counting down between announcements. Sudden death (`Sudden Death Ends In: 4:00`) counts down too.
- **Team Bar in FFA**: FFA gives every player their own one-member team (and their own colour), which the bar treated as a team per player - a row block and a colour line each. Those sides are now recognised as FFA: the players are pooled into shared rows and no team-colour line is drawn, since the colour belongs to the player, not a side. The pool is dealt out alternately - left, right, left - so the two columns hold the same number of heads instead of ten on one side and two on the other.
- **Team Bar in FFA with a party**: a party keeps its players on one team, so not every side was a single and the whole FFA match fell back to team-map drawing - team-colour line included. FFA is now recognised from the match shape (mostly one-player sides) rather than from every side being one player.
- **Team Bar drew the same head on both sides**: a team packet that moves a player leaves a moment where two teams list them, and the dead-player memory put a second head for them on the old row. A player is now drawn on exactly one row.
- **Team Bar in the lobby**: the hub has a clock and scoreboard teams of its own, so the bar was drawn there too, with heads that mean nothing outside a match. It now waits for PGM's `Playing <map>` line and disappears again when that match ends.
- **Team Bar clock counted the wrong way on a time-limit map**: Overcast sends the live clock as a bare `Time: 4:32` with no "remaining" in it, so the bar guessed and counted **up** from the map's limit. The direction now comes from the label or from watching the number move, so a time limit counts down and a no-limit match counts up.
- **Team Bar clock kept running when its source went away**: PGM swapping the boss bar's text, or clearing the tab footer, used to leave the bar frozen or hand it to a line that never moves (the map's `Time Limit`). The clock now counts on from its last value and only switches to a source that is actually ticking.
- **Server timer follows the observer option**: with **Show in observer** off, the boss-bar clock is hidden too, so the server's own timer is not left on screen as the only clock.
- **Team Bar Size slider looked dead**: the bar was shrunk back to fit the screen whenever a row of ten came out too wide, so a bigger Size could draw *smaller* heads than a smaller one. Head size now comes only from the Size option, and a row that will not fit wraps onto another row instead - one to ten players a row always get exactly the size you picked.
### Added
- **Touchdown** (ON by default, Touchdown maps only): the snowball becomes a 3D American football - in the hotbar and inventory, in your hand, and while it is in the air, spinning about its long axis so the white laces flash. Every flag banner becomes the same football, floating above the post and bobbing as it turns. It works on any PGM server: the map name comes from PGM's own `Playing <map>` line, and on a server whose maps we do not have, the Football in your inventory or PGM's own "threw the Football" message turns it on. Nothing changes on any other gamemode.- **Auto GG options page**: **Say gg in observer** (on by default), a **Delay** slider from 0 to 5000 ms, and **Randomise delay**, which picks any wait up to that value so every client on the server does not say gg on the same tick. A new match cancels a gg that is still waiting.
- **Your settings can no longer be lost on the first run after updating**: the old `config/overcast_util` folder was deleted before the copy was moved into place, so a failed move left no complete copy. The copy is moved first now, and only then is the old folder removed.
- **Team Bar heads draw in one pass** instead of 64 rectangles per head, and the dead/grey state is cached for a quarter second. A full match no longer spends thousands of draw calls per frame on the bar.
- **Map previews no longer keep every decoded image** for the session; the cache is capped and evicts the oldest.
- **Map lookups no longer wait for the gallery**: a catalog refresh used to hold a lock across two GitHub downloads, so `/map` and the minimap could freeze for up to half a minute behind it.
- **Heads refresh after a resource-pack change** (`F3+T`), instead of keeping the old pack's faces until you rejoin.
- The HUD editor no longer lists the disabled Server Notices element.

## v0.3.8 - 2026-11-14

### Added
- **Team Bar** (ON by default): one row of player heads per team at the top centre, stacked, with the match clock locked to the exact middle.
  - Left-column teams read left-to-right, right-column teams right-to-left, so every row hugs the bar's outer edge; your own team always takes the left column and your own head always leads it.
  - The clock reads PGM's live time (boss bar, then sidebar, then tab footer), ticks locally between server updates, turns **yellow** for a time limit and **white** for a count-up, shows the match-start countdown in **red**, freezes at match end and resumes next match. A map change resets it to `0:00`.
  - Dead players' heads fade to grey and clear on respawn; a head never disappears on death (a player who drops out of the team for the respawn delay is held for 10 seconds).
  - Players who leave, move to the observers or change team are moved or removed instead of being left behind.
  - Heads only appear in a real match, never in the hub.
  - Options: **Hide bossbar**, **Show in observer**, **Team colour line**, **Players shown** (1–75, default 5) and **Size** (50–150%).
- **Team colour line**: a thin vertical bar in the team's own PGM colour beside each team row, on the bar's outer edge, one per team. Toggle in Team Bar settings.
- **Custom Votebook**: replaces the written book with a compact panel — map cards with previews and vote counts, Supervote, a Match Stats row of player heads, a match link and map favorites.
- **spectrum.oc.tc** is recognised as an Overcast host.

### Changed
- **Team Bar stacks any number of teams** instead of two: rows alternate left/right, grow downward, and the heads shrink until the whole stack fits the screen. Stacked rows are separated by a small gap so two teams never read as one block.
- **Settings screens**: the reset button now sits in the module body (top right) instead of the screen header, and every screen fits one compact 470×272 panel at every GUI scale.

### Fixed
- **`(You)` in the votebook** now appears on its own last line under `Most X: N` / `and N more...`, and is drawn for your own row in every column.
- Votebook stat rows keep your whole chat-styled name (rank symbol and its own colours) instead of flattening or clipping it.
- PGM's own `(You)` tag inside a stats name is stripped instead of being cut mid-word, and no longer stops the row being recognised as yours.
- **Chat HUD crash on team join**: team data is snapshotted before use and the overlay draw is guarded, so a team packet arriving mid-frame can no longer take the game down.
- Auto GG says `gg` once per match, at the end only, never on map start.

### Removed
- **Chat background** slider under Reliable Chat. Chat lines no longer draw a background box; the tab opacity sliders are unchanged.

## v0.3.7 - 2026-11-11

### Changed
- License files reorganized into `license/`; the release jar now bundles `license/LICENSE`, `license/LICENSE-CC-BY-SA-4.0.txt` and `license/NOTICE.md` under `META-INF/`.
- The redundant `COMMUNITY_MAPS_LICENSE.txt` is no longer bundled in the jar.
- No gameplay or settings changes; at runtime this release is identical to v0.3.6.

## v0.3.6 - 2026-11-11

### Changed
- **Minimap meshes are downloaded on demand** instead of being bundled in the jar (jar is ~77 MB of previews + code; meshes fetch per current map with 3 silent retries).
- **Minimap zoom**: 1-5 snap levels with a hidden **Alt Zoom level** slider on its own `;` hotkey; the player marker scales with the zoom; border ON by default.
- **Chat background** is a snap slider under Reliable Chat (0-100%, default 25%), matching the tab background sliders.
- **Configuration renamed** to `config/Over The Limit`; the legacy `config/overcast_util` is auto-migrated. Face Rig preferences and painted face marks moved from `config/otl` into the same folder, auto-migrated.
- **Module reset buttons** reset only the module they belong to: Kill Feed no longer resets the chat tab HUD scale, Face Rig resets its face options too, Reliable Chat also restores the tab HUD position.

### Fixed
- **World renderer is isolated from the HUD**: GL state is hard-reset after every minimap draw (the head marker no longer leaks `GL_ALWAYS` depth compare; write-mask/depth-func restored unconditionally).
- Minimap: one malformed `minimap-index.json` entry no longer disables the whole minimap; corrupt/truncated downloads report `Map broken; try again later` instead of silent retry loops; mesh downloads tolerate map directories with spaces and non-ASCII names (path segments are URL-encoded).
- Minimap status text no longer overflows the panel (`Preview unavailable` trimmed with an ellipsis and centered).
- Modules screen: last-row cards are drawn at the position they are clickable at; the HUD editor no longer opens off a stale key press made behind a GUI; module scan survives an unreadable module package listing.
- Chat: party chat with a mixed-case `(Party)` prefix lands in Party instead of All; Reliable Chat sessions are capped at 24 hosts; Kill Confirm per-player stats are capped at 256 names.
- Face Rig: skin readback retry loop terminates after 3 failures instead of re-reading GL every frame; marks files with one corrupt line no longer wipe the whole file; face data now lives next to the rest of the config.
- Config migration can no longer strand a partial config: files are staged and moved atomically; the legacy folder is deleted only after every file is copied.
- Kill Feed: lava deaths are no longer labelled FALL damage; right-click no longer swallows the scroll-drag; a zero `kill_feed_size` no longer divides by zero.

### Removed
- 74 MB `Over The Limit.rar` binary artifact removed from the repository.

## v0.3.5 - 2026-11-09

### Added
- **Bow Optimizer** (module OFF by default): immediate local bow-release sound and reduced same-slot bow durability equip dips. Optimization, accuracy, hit sound and hit marker have independent controls under the module master switch; no changes to aiming, charge speed, damage or outgoing packets.
- **Bow Accuracy HUD**: server-confirmed player arrow hits divided by valid released shots, movable/resizable in the HUD editor, adjustable background opacity and 0–2 decimal places (default: 2). **Prefix** is ON by default; OFF hides `Bow Accuracy:` and shrinks the HUD background. Counts are session-only and reset on match endings/starts, map/world changes and reconnects.
- Optional **Bow Hit Sound** and **Hit Marker**, both OFF by default. The original hit tick uses vanilla audio; markers are white on hits and red on bow kills, with adjustable size from 50% to 200%.
- Expanded **Kill Confirm** streak tiers from RAMPAGE at 5 to THE LIMIT BREAKER at 100+, with exact streak counts. Three-second rapid chains now run through DOUBLE–NONA KILL, then MULTI KILL with exact counts at 10+.
- New Kill Confirm tags: **POINT BLANK** (reported bow distance ≤3 blocks), **EXTREME RANGE** (60+, replacing LONG SHOT), **DOMINATION**, **REDEMPTION**, **CLEAN SWEEP**, **DEMOLITION** and **BRAWLER**. The three-bonus-tag limit remains.
- Optional Kill Confirm victim heads and post-respawn total EXP/kill recap; Kill Feed player-head modes, feed filters and configurable assist outlines.
- Saved map favorites, a Favorites gallery filter and vote-book stars; book previews can show gamemode and server-provided vote tags. Optional team-colored global-chat bubbles alongside explicit team chat.

### Fixed / Changed
- Improved player-head caching and fallback behavior; Kill Confirm no longer flashes a skull while waiting for the victim name.
- Corrected Kill Confirm first-blood tracking, death/respawn state and rolling-row layout; improved death parsing and HUD sizing/settings behavior.
- Bounded map-preview texture caching, moved uncached map-name work off the render path and cached map-card text layout. Improved map XML handling and malformed-setting isolation.
- Fixed the Kill Feed slide-animation crash caused by an undersized OpenGL query buffer.
- **Height Limit Overlay is locked OFF**: the P menu shows **DISABLED**, toggle/settings controls are unavailable, and the HUD editor and runtime handlers cannot enable it.
- Added unit and focused Forge smoke coverage for combat tags, bow feedback/accuracy, Prefix persistence and bounds, and the disabled Height Limit menu.

### Notes
- Accuracy requires vanilla server player-hit notifications; mobs and servers omitting that signal are not counted. English PGM match messages are used for match resets.
- Bow sound suppression is conservative and can leave duplicate sounds. Live OC/Lunar compatibility and current server-rule approval have not been verified.

## v0.3.4 — 2026-11-08

- Kill and assist rewards now add to the same gold EXP total until death; assists still do not advance the kill streak or receive bonus tags.
- Kill Confirm's gold EXP now pulses outward more visibly and settles back with the `+` anchored on the crosshair. White rows align with EXP, and KILL/BOW KILL rows have a pixel skull prefix.
- Added **JUMPSHOT** for bow kills while off the ground. **AIRBORNE** now requires two blocks of clearance beneath the player; bow kills can earn both tags. **UNDERDOG** requires the victim to have at least 10 more observed kills than you.
- Added separate built-in kill and assist sounds behind one **OFF-by-default** Kill Confirm setting.
- Expanded Kill Confirm tests and focused Forge smoke coverage. Live Lunar/OCC behavior has not been verified.

## v0.3.3 — 2026-11-08

- Added **Kill Feed** with weapon/cause icons, colored outlines, independent background/outline opacity, 1–5 visible rows, adjustable lifetime, 1,000-message session history, hover originals and an optional slide animation (OFF by default).
- Added **Kill Confirm** (OFF by default): crosshair-centered `+N EXP`, immediate streak EXP, prioritized bonus tags, a three-line rolling white stack, and queued rows that wait for earlier kills. Assists award their own popup without changing streak or EXP. Eased pop/reveal/slide animations and a four-kill burst visual fixture are included.
- Added standalone **Server Notices** (OFF by default) with all/join-leave/exclude-join-leave modes; regular player messages stay in chat.
- Rebuilt the **HUD editor** with accurate previews and bounds, attached settings/enable controls, corner resizing and snapping; **P** opens the editor.
- Improved **Reliable Chat** with a draggable scrollbar, retained original chat components and separate typing/gameplay tab opacity; explicit team chat can display up to three stacked speech bubbles.
- Improved **Map Preview** with searchable CommunityMaps/PublicMaps galleries, on-demand PublicMaps assets, safe XML parsing, `/map` cards and book/chat hover previews. Added **Prefered Hand** settings for configurable first-person hand rendering.
- Added per-feature in-game smoke scopes. Unit tests and full Forge fixture smoke pass; live Lunar/OCC compatibility is not yet verified.

No client installation is performed by the build. The source branch does not track release jars.

## v0.3.2

### Modified
- **Team bubbles**: simplified to trigger only from server-delivered `(Team Name) Player: message` lines, including the local player's own messages. No join detection, team-color comparison, or scoreboard membership checks. Global, party, private, system and hub messages remain excluded. The 2-second per-sender cooldown remains.

### Fixed
- Team chat detection now uses explicit `(Team Name) Playername:` format exclusively.
- Join messages and name-color matching removed from bubble eligibility.
- Own team-chat messages now produce visible bubbles in third-person view.

## v0.3.1

### Added
- Map Preview module with book hover previews and searchable gallery.
- `/map` Forge client command with queued GUI opening.
- Gold map-name link previews in Reliable Chat and vanilla chat.
- Book hover previews with small/large toggles, no caption, tooltip-aligned.
- Prefered Hand module with Main Hand/Type settings and six type options.
- Team bubbles with observer default on matches, confirmed joins, hub exclusion, 2-second cooldown.
- PublicMaps (`main`) and CommunityMaps (`master`) catalog support.
- On-demand Public preview caching, not bundling all assets in jar.
- Secure JDK XML metadata parsing with default-variant selection and shared includes.
- Release build `build/libs/OTL.jar`; development/smoke jars in `build/dev-libs/`.

### Fixed
- Various bug fixes and stability improvements.
