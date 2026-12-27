# Handoff: stage 5 — PC route generator wired into DoorShuffle.generate

Date: 2026-12-27. Branch `true-randomizer`. Code + docs commit `475f34bae` on top of
`d8a85384e` (item-side rule correction). Built by [GitHub Actions run 52100989664](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/52100989664):
path cases, ARM32 + ARM64 native builds, core APK assembly and artifact upload succeeded;
artifact `CubeEvil4-core-debug-apk` id `17972926959`, 26,244,929 bytes, expires 2027-01-03.
Not phone-tested yet.

## What changed

- **`DoorShuffle.generate` dispatches the planner.** `Options.sameStageOnly` keeps the legacy
  segment `Campaign` (`generateLegacy`, unchanged incl. its story-order checks); every other
  doors-enabled deal runs `generatePc`: `PcDoorRoute.attemptFiltered(attemptSeed,
  o.minimumRooms, o.straightPaths)` (filtered US pool, PC 174 -> 176), then the anchor shuffle
  (`DoorAnchors.draw`, own salt 804) with up to 32 redraws until `DoorProof.validate`
  accepts, and the outer 32-attempt salted retry (`seed + attempt*0x9E3779B1`, `refusedLinks`
  / `failure` on refusal like before). A successful deal has `pcRoute`, `filteredPool`,
  `anchorDest`, `pathBudget` (main-path target length), `eligibleRoomCount`,
  `selectedRoomCount`, `mandatorySegmentCount`, `secondaryBranchCount`, `routePoolSize`.
- **`PcDoorRoute.attemptFiltered` (PC 360 option mapping).** `eligible =
  DoorState.eligiblePathRoomCount()` (new helper, 76 in the filtered state); Room target 0 =
  Auto draws `3 + randBound(seed, 801, max(1, eligible/2 - 3))` (PC `Next(3, N/2)`), else
  `min(roomTarget, eligible)`; Path limit 0 = Auto uses `length/3 + 1`, else the value;
  branches `min(length, cap)`, at least 1 (`SetMaxStraightPaths`); door RNG seed
  `randBound(seed, 802, 1e8)` (legacy salts). `PcDoorRoute.toDeal` sets `deal.pcRoute = true`.
- **Launcher (`RandomizerUi`).** Room target cycles 0 (Auto), 7..25 (PC's numeric range);
  helper text and guide describe the PC Build B route generator, the option mapping and that
  Same-Stage keeps the older segment planner.
- **Story-sequence hold.** The legacy fixed-spine story checks stay only in the legacy
  `Campaign` (same-stage). PC-route deals are proven by `DoorProof.validate` (link rule,
  socket coverage, strong connectivity with blocked vanilla ends, the r10e mirror and the
  anchor-shuffled transitions, r100 walk, key inventory walk, PC 182 segment targets), PC
  175 required-room links and 176 branch/cleanup/closure passes. Harness coverage: PC 182/183
  segment export and `pathTo` over every catalog room (r332 avoided) in `RouteHarness`.
- **`Deal.closure` lock model (accurate per-socket gating).** The lock lives on the keyed
  socket's own room event, so only the direction leaving that socket waits for its key; the
  other end of the link stays walkable; vanilla partner ends and the r10e mirror are one-way;
  PC-route deals add the fixed `TRANSITIONS` edges landing on the shuffled anchors.
  `canReachRewards` delegates to `closure`. `beforeGate` on a PC deal returns the r100
  reachable set with the gate link shut (legacy keeps its gate-room guard); the Village
  event block requires only r11D/r10F reachable on a PC route instead of the legacy
  r10F-before-r11F spine.
- **Route-level redraw for the item proof.** `ItemShuffle.generate` raises
  `ItemShuffle.RouteDeadlock` after 32 salted key draws still fail `canCollect`.
  `EnemyShuffle.dealRooms` wraps door + item generation in up to 32 salted attempts
  (`attemptSeed = seed + attempt*0x9E3779B1`; the user seed is still what is logged) and
  retries on `RouteDeadlock`. With the item randomizer off the deal must pass
  `ItemShuffle.vanillaSolvable(route)` (closure over the 12 vanilla key rooms + the 16 fixed
  reward rooms). Other `IllegalStateException`s keep the old "Key placement refused" message.
- **doors.txt capacity.** Mirrors + anchor rows included in `RouteHarness.checkSavedDoors`;
  native reader cap is 256 (`randomizer_doors.cpp kMaxDoors`), absolute max rows 237
  (220 sockets + 1 mirror + 16 anchor rows); measured max 216 over 2,200 deals.
- **Tests/harness.** `RouteHarness` has a new `testPcRoute` section (6 option sets x 10
  seeds: flags, anchor table, `secondaryBranchCount == 0` at Path limit 1, saved doors, PC 182
  segments, `pathTo` every room, 12-key accessible-set placement with enemy keys, route
  redraw recovery) and the legacy campaign checks run for Same-Stage only; `testOpeningDoor`
  and `testCampaignVariety` are mode-aware (PC route may leave the opening door vanilla like
  PC Build B); a few legacy same-stage branch-length assertions were relaxed (gallery/trial
  length spread) because same-stage no longer mixes stages. `test_pc_route_sources.py` now
  asserts the wiring, option mapping and lock model. Six analysis scripts compile
  `DoorState.java`/`PcDoorRoute.java` in their explicit javac lists.

## Measurements (scratch drivers, not committed)

- `.harness/analysis/DoorRowProbe.java`: 2,200 `DoorShuffle.generate` deals across option
  sets (auto/auto, 7/3, 0/1, 25/10, 3/10, 25/1, 10/10, 7/10): 0 refusals; max rows 216
  (25/10), max pairs 100, mirrors 1, anchor rows 16.
- `.harness/analysis/Stage5Probe.java` (100 seeds, auto options): 100 proven, attempts
  histogram {1=63, 2=26, 3=6, 4=3, 5=2}; ItemShuffle on the first route: 97/100 accepted,
  3/100 RouteDeadlock (seeds 18, 27, 51 - recovered by the EnemyShuffle route redraw).
- `CampaignStress` (doors+items+enemy keys): 150 seeds per mode, 0 refusals, 100 distinct
  tables at seed 100, refused-deal preservation intact (local=false = PC route, local=true =
  legacy same-stage).
- `RouteHarness .harness/alllists/disc/files`: PC route 60 deals / 6 option sets, max rows
  200, max redraws 1, 24 item deals, 1 route redraw; legacy same-stage checks pass; opening
  door PC route moved 159/160 (67 destinations), legacy 160/160.
- `PcRouteHarness`, `DoorStateHarness`: pass unchanged. `check_true_fixes` runs 100
  cross-stage (PC route) + 100 same-stage deals proven graph-isomorphic, 106/106 rooms.
- 13-check set: all pass except `check_merchant_resale_once` (needs a prepared merchant
  audit tree; environment) - `check_ui_java`, `check_reliability_ui`,
  `check_reliability_native`, `check_loot_options`, `check_briefcase_pools`,
  `check_merchant_parity`, `check_merchant_save_signal`, `check_true_fixes`,
  `check_experimental_motion`, `check_weapon_motion_randomizer`, `check_current_mode_audit`,
  `port/tests/test_weapon_motion_sources.py`. Extra source tests pass:
  `test_pc_route_sources` (12), `test_door_state_sources` (10), `test_door_parity_areas` (8),
  `test_door_returns_sources` (9), `test_key_sources` (4), `test_crate_key_placement` (3),
  `test_pc_regular_loot`, `test_door_pool_vet` (16), `test_egg_surprise_sources` (14),
  `test_room_capture_sources`, `test_weapon_progression_sources` (3), `check_enemy_java`
  (exit 0), `check_path_case.py` (4,822 paths), `whole_prepare.py` fresh tree OK,
  `check_merchant_save_signal` (whole prepare OK). Pre-existing failures confirmed on a
  stashed baseline: `check_enemy_sound_plan` OFF-baseline emleon01/03/06/07 and
  `test_runtime_sources` (original runtime fingerprint mismatch src/game/game.cpp).
- `check_dealt_muted.py`: dealt enemies muted (seeds 42/777/2355/31337).

## Next steps

1. Phone test of Doors & Rooms with the PC route (seed, options, room, new-game/save state
   and exact symptom on reports). Especially: chapter transitions (anchor shuffle), the
   island lab/freezer/waste chain, and whether Same-Stage Doors Only still behaves.
2. Still open for PC parity: PC 260/269/282 main-path prefix accessible sets instead of
   CE4's `beforeGate`/`beforePuzzle` sets, PC enemy-key entry pipeline, doors-off method 260
   target lists.

## Read first next time

- `port/docs/unified-campaign.md`, `port/docs/pc-route-generator-replacement.md` ("Stage 5
  wired").
- `DoorShuffle.java` (`closure`, `generatePc`, `appendSeedLog`), `PcDoorRoute.java`
  (`attemptFiltered`), `ItemShuffle.java` (`RouteDeadlock`, `vanillaSolvable`),
  `EnemyShuffle.dealRooms` (route attempt loop), `RouteHarness.testPcRoute`.
- Scratch drivers: `.harness/analysis/DoorRowProbe.java`, `Stage5Probe.java`,
  `ItemDebugProbe.java`, `LinkDump.java`, `R311Probe.java`.
