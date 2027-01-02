**Doors, items, enemy-held keys or PC parity:** read `CE4-fork/port/docs/unified-campaign.md` first. Preserve local route/key edits. Older interrupted status is historical. Owner wants one integrated campaign pass, not room-by-room updates.

- Added **mechanism #6 (progression flags `Rsf`/`Scf`, `room_id_prev`, and dual door+jump desync)** to `CE4-fork/port/docs/native-sdk-vs-engine-limits.md` based on the `838e11851` phone test at `r221` ↔ `r220`.

## Stage-6 completed & CI built (2027-01-02)

Code/test commit `838e11851` is pushed to `true-randomizer` and `ci/true-randomizer`, and GitHub Actions run `53352157103` succeeded (`CubeEvil4-core-debug-apk`, artifact id `18488441012`, `26,246,792` bytes, expires `2027-01-09T20:24:33Z`). Not yet phone-tested.

- Stage 6 changes included in `838e11851`:
  - Removed anchor permutation everywhere (`DoorAnchors.draw`/`shuffle`/`selfLanding`, `Deal.anchorDest`); 13 of 15 fixed transitions are route-driven (`r312` exits stay distinct, `r30A<->r316` stays vanilla, Same-Stage Doors Only keeps all 15 vanilla; patch 0320 hooks remain).
  - Dropped `closeOrphans`/strong connectivity for directed trap check (every room reachable from `r100` can reach `r332` with all locks open).
  - Held `r331`/`r332` out of 174/176 (`holdArenaTail`) and attached `r331:0` last on a vanilla-scale Auto route (`52..68` main path, `minHops=24`, up to 12 Auto hop-floor attempts).
  - Added `PcDoorRoute.REQUIRED_CAMPAIGN_ROOMS` + `attachRequiredRooms` (29 required rooms, checks all available legal entry sockets), `closeShortcutVanillaEdges` + `DoorState.setOneWayDestination`, directed v1 `filterReachableBeforeLock`.
  - `ItemShuffle.generateOnce`: converted empty Freezer Card (`r307`/`r305`) and empty key pickup room sets into `KeyDeadlock` so `EnemyShuffle.dealRooms` redraws the route cleanly instead of throwing `IllegalStateException`.
  - Updated `PcRouteHarness.java`, `RouteHarness.java`, `test_pc_route_sources.py`, `.harness/analysis/check_true_fixes.py`, and `port/docs/unified-campaign.md`.
- Next: phone playtest `838e11851` (Auto route length, loops, key placement, transitions, and Saddler tail timing).

## Stage-6 progress (2027-01-02, superseded by `838e11851` above)

5 core Java files updated in `CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/` (not committed, tests/harnesses not yet updated or run, no CI build yet). `python3 .harness/analysis/check_ui_java.py` passes (0 warnings, 0 errors):
- `DoorAnchors.java`: removed `draw`/`shuffle`/`selfLanding`, kept `ALL` + `JUMP_AREA`, added `fixedVanilla(int)` (`r30A <-> r316`).
- `DoorState.java`: added `holdArenaTail` (holds `r331`/`r332` out of 174/176), removed `closeOrphans` / `safeRooms` / `OrphanResult` / `orphanSockets`, exposed `dealtGraph(int[])`, `legalFilteredLink`, `reachableIn`.
- `DoorProof.java`: removed anchor permutation & strong-connectivity check; added `transitionLandings` validation, directed trap check (every room reachable from `r100` can reach `r332` with all locks open), `kMaxDoors = 256` cap including transition & mirror rows.
- `DoorShuffle.java`: replaced `Deal.anchorDest` with `Deal.transitionLandings` (`Socket[]`) + `transitionRowCount()`; added `filterReachableBeforeLock` for directed v1 key-room rule in `beforeGate`/`beforePuzzle` on `pcRoute` deals; removed anchor draw loops from `Campaign.build` and `generatePc`; updated `formatDoorsFile`/`appendSeedLog`.
- `PcDoorRoute.java`: `filteredState(true)` holds `r331:0` and `r332:0`; added `AUTO_MIN_ARENA_HOPS = 24`, `assignTransitionLandings` (13 route-driven landings, `r312` exits distinct, `r226`/`r22b` fallback, `r30A <-> r316` vanilla), `attachArenaTailLast` (`r331:0` linked last to a deep room), Auto `mainPathLength` in `[52, 68]`.

Full details and next-chat checklist: `CE4-fork/docs/superpowers/handoffs/2026-12-27-stage6-prep-handoff.md`.

## Latest verified randomizer state (2026-12-27)

- Latest verified code/build commit is `475f34bae` (docs `fbb6b02e8` on true-randomizer only; STAGE 5 WIRED: `DoorShuffle.generate` runs the PC Build B route on the filtered US pool unless Same-Stage Doors Only keeps the legacy `Campaign`; anchor shuffle + `DoorProof` gate + 32-attempt retry; `Deal.closure` per-socket lock model; ItemShuffle.RouteDeadlock route redraw in EnemyShuffle; RouteHarness rewritten). CI run `52100989664` green, artifact `CubeEvil4-core-debug-apk` id `17972926959`, 26,244,929 bytes, expires 2027-01-03. Previous verified build before stage 5: `29d43fe5a` (code `f7fbf35b2` filtered US door pool closure; CI 51986945756). Handoff `CE4-fork/docs/superpowers/handoffs/2026-12-27-stage5-wiring-handoff.md`. Not phone-tested.
- **Item-side requirement DONE then corrected (2026-12-27):** first cut `99353fe28` (CI run `52075663571` green, artifact id `17962467082`) kept per-key room lists/use-room pins; owner corrected: with Doors & Rooms on the ONLY room rule is the key's `beforeGate`/`beforePuzzle` accessible set (any room reachable before the key's own door/puzzle), any obtainable item source there — commit `c13a186e0` (docs `d8a85384e`, CI run `52080441879` green, artifact `CubeEvil4-core-debug-apk` id `17964607866`, 26,241,048 bytes, expires 2027-01-03). `ItemShuffle.allowedKeyRooms` and the 0x8B/0x7B/0x83 retainAll use-room restrictions were removed; `ItemShuffle` no longer reads `villagePath`/`mainCorridors`. `keyPickups` (102 rooms)/`keyContainers` (73 rooms) from `.harness/analysis/gen_key_sources.py` + vetted `safeSpots` + specials 0x100:0x81 / 0x219:0x84 + enemy keys from any accessible room with an `EnemyRooms`-eligible ESL slot when `enemiesDropKeyItems` on (scanLiveByRoom scans every room; bonus pass keeps 13 via `BONUS_ROOMS`). r308 id 0x92 added to exclusions. Deadlocked draws retry with salted seed up to 32 attempts until `route.canCollect` accepts (2–4/1000 single-draw deadlocks; 0/2400 after retry). Checks green: check_ui_java, test_key_sources, test_crate_key_placement, RouteHarness (real lists), CampaignStress 30/mode, check_true_fixes, check_current_mode_audit, check_loot_options, check_reliability_ui, check_enemy_java, path case, door python tests. 60-seed stats: 477 ITA keys = 344 pickups (9 shoot-down), 133 containers + 243 enemy keys (all 12 keys can be enemy-held); 92 rooms. Not phone-tested.
- Stage-5 measurement (scratch `.harness/analysis/PcStoryProbe.java`): filtered PC pipeline gate 98/100 at straight=4; ALL legacy Campaign story-order checks fail on the PC deals (98/98), so retire those checks for the PC route (rely on `DoorProof` + PC 175 required rooms + 182/183 segments); anchor shuffle accepted 98/98 on filtered PC deals; `ItemShuffle`'s `villagePath`/`mainCorridors` are legacy-only (empty on PC deals) and the 0x3B branch needs route-based definitions. Handoff: `CE4-fork/docs/superpowers/handoffs/2026-12-27-item-sources-and-stage5-handoff.md` (research + implementation status).
- Older history: `4fedfd7a5` fixed the starting-house opening door; `4d8aaa2df` launcher reorg; `d0273ac62` integrated campaign milestone. No complete randomized phone playthrough has proven every room/script; offline checks are not proof of playability.

### Weapon speed display — `f6a09f30`

`WeaponId2ShotFrame` previously used an unrelated firing-frame roll. It now
uses the same rate as gameplay: vanilla when Experimental Motion or fire
speed is off, and the rolled 75–150% rate when both are on. Fire/reload
animation changes still require deliberate Experimental Motion opt-in,
regeneration, and a New Game.

### Stand-in enemy sound archives — `ea4b3350`

Logical enemies `em16`, `em1c`, `em1d`, `em1f`, and `em20` load alternate
archives for stand-in characters:

- Ada: `em46`, `em4c`, `em4d`, `em4f`, `em50`
- HUNK/Wesker: `em56`, `em5c`, `em5d`, `em5f`, `em60`
- Krauser: `em66`, `em6c`, `em6d`, `em6f`, `em70`

The appended sound banks are identical on the checked US disc, but the old
filename-based lookup missed the alternate names. The DVD reader now maps
them to the logical module before the global mute, per-room sound plan, and
live budget guard. Regression coverage is
`port/tests/test_enemy_sound_archives.py`.

### Egg Surprise — patch 0291 (`fc51ff61`)

A thrown white egg that breaks on the ground rolls 40% enemies / 40% loot /
20% lit dynamite: 1–3 enemies hatch at the splat spot (facing the player),
one short-lived loot drop (~3 s expiry, save record cleared) appears there,
or a lit dynamite drops a little way in front of the player (~1–2 second
randomized fuse measured against the live frame rate, Timer3-marked
9000-unit blast vs a Ganado dynamite's 5000; PlBombHitCk grants the wider
reach), with the Ganado ignition flame/smoke/sound and ticking. While it is
on, eggs/grenades also throw twice as fast (wep19 motion at double speed).
Enemies are picked loaded-first (the room's own not-live enemy-list entries
for the current stage/room, revived through the room-script respawn path;
partner/parasite back-spawns, Ashley, stand-in player archives 0x2E–0x31,
scripted/object kinds and the egg-layer bird 0x24 excluded). Picks are
module-aware: only kinds already loaded (or fitting a free one of the four
EmReadModule slots) are ever rolled, since a fifth kind's spawn fails
silently. Only an enemy-free room pulls a fresh type — basic families,
elites, plus Krauser human (0x39 types 0/1), Krauser mutated (0x39 type 2)
and Verdugo (0x2C) — and at most one fresh module per egg (only four load at
once). A hatch that places nothing falls back to loot. Gold/brown eggs and
eaten eggs never hatch; never in Ashley's segment or extra modes. The
briefcase deal adds ten separate 1×1 white eggs when on (native read cap
25); eggs that cannot fit are simply not dealt. Regression:
`port/tests/test_egg_surprise_sources.py` (14 tests).

### Room Capture — patch 0292 (`d0fb8a33`, fixes `1ca6fa14`, stub `f8e3314b`)

Default-OFF read-only recorder: launcher checkbox "Room Capture (test)"
(pref `capture`, persisted in `randomizer/capture.txt`, mirrored into
`config.txt` as `capture=1`). The frame poll records room enter/exit, ESL
rows, RSF words, ITA areas, module slots, enemy alive/dead, pesetas; patch
hooks record script spawns, count gates (`matched` vs `counted`), item
setup before the item override, door destinations after the door override
(+Ashley-blocked), all three enemy-drop paths, merchant stock/level
snapshots on every `MerchantRoomInit` return, sell prices in
`Merchant::buyup`, and buy/tune transactions in ss_shop. Journal:
`<data>/randomizer-capture.txt`, 64 MB rotation (`.1`/`.2`), sequence
numbered; packed by `CoreLog.writeReport` as `capture/...`. Hooks only read
state; with capture off each returns immediately. Regression:
`port/tests/test_room_capture_sources.py` (6 tests). **Pending:** the
vanilla full-run capture on the phone (all randomizers OFF, Infinite
Health/Ammo, Leon speed 2x, New Game); results come back via the error
report zip in the next chat.

## Verification

For Egg Surprise at `fc51ff61` (2026-12-10), these actually passed:

- `python3 port/tools/check_path_case.py`
- Full `port/tools/whole_prepare.py` patch chain (twice, fresh trees)
- `port/tests/test_egg_surprise_sources.py` — 14 tests OK
- `port/tests/test_weapon_motion_sources.py` — OK
- GitHub Actions run `48596411523`: path cases, ARM32 and ARM64 native
  builds, APK assembly, and artifact upload (26,071,969 bytes).

For Room Capture at `f8e3314b` (2026-12-10), these actually passed:

- Full `whole_prepare.py` patch chain (patch 0292 clean)
- `port/tests/test_room_capture_sources.py` — 6 tests OK
- `port/tests/test_weapon_motion_sources.py` — OK; `check_path_case.py` OK
- `.harness/analysis/check_ui_java.py` — clean compile
- GitHub Actions run `48628714099`: all green, artifact 16448945578
  (26,087,205 bytes). Earlier runs failed on compile errors (48624447856)
  and the unexpected `__open_real` stub (48626814731); both fixed.
- Two `eggSurprise` failures in `check_reliability_ui.py` reproduce on the
  clean tree (pre-existing, unrelated).

## Known open limitations

- No complete randomized phone playthrough has yet proven every room/script.
- Experimental enemy sounds still need broader phone testing.
- Door verification is a graph check, not proof of geometry, script jumps,
  Ashley segments, or full-game solvability.
- No independent enemy master switch yet.
- Plaga/Shield options are host-HP multipliers, not true PC mechanics.
- No PC seed-for-seed parity is claimed.
- Extra modes and non-US discs are less verified.

## Historical local files

These remain useful research/history but must not override the current spec:

- `randomizer-handoff.md`: long chronological record, now superseded as a
  current-status source.
- `randomizer-feature-handoff.md`: originally saved when merchant/briefcase/
  motion work was uncommitted; that work has long since landed.
- `randomizer-pool-handoff.md`: historical pool research.
- `randomizer.md`: detailed early history.
- `manual-melee-handoff.md`: still the detailed manual-melee record, but its
  "latest commit" line is old; the current tip is `ed8e9501` (documentation only over code commit `ea4b3350`).
- `re4rnd-exe-anatomy.md`: PC executable research pointer; the corresponding
  repository research document now carries a current-scope note.

- **Phone feedback on the stage-5 PC route (2026-12-27):** loops and short route — owner can reach the final arena in <15 rooms (measured over 200 Auto seeds: <=10 rooms in 28 %, <=15 in 65 %, min 3; r331's single door is attached anywhere, not by main-path length) and sees room loops (~1 double-door room pair per seed; 176 self-link ~1/200). Owner's steering: the softlock/loop algorithm feels wrong; vanilla has real one-way/no-return rooms and PC does not invent return points. `DoorProof` requires all rooms strongly connected and `closeOrphans` adds return links; anchor shuffle permutes the 15 one-way landings globally. OWNER MODEL v2 (2026-12-27): progression-ordered route following vanilla key-item order, map scale like vanilla main route + side branches (long playthrough), r331/r332 attached LAST, plus v1 no-return-points + key-room rule (see `.harness/memory/stage5-phone-feedback.md`). New chat first: agree the blueprint; handoff `CE4-fork/docs/superpowers/handoffs/2026-12-27-stage5-phone-feedback-handoff.md` (`0fb8843b4`).
