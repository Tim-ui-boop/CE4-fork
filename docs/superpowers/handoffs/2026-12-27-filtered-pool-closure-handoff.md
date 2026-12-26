# Handoff: filtered US pool closure — the gate accepts (code only, planner not switched)

Date: 2026-12-27. Branch `true-randomizer`. Code commit `f7fbf35b2` + docs `29d43fe5a`,
built by [CI run 51986945756](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51986945756),
artifact `CubeEvil4-core-debug-apk` (id `17927586818`, 26,239,126 bytes, expires 2027-01-02).
The commits are code-only: the active planner is still the legacy `Campaign` (with the anchor
shuffle from `3e2f3259d`), `PcDoorRoute` is still unwired, and the build is not phone-tested.

## What landed

1. **r112 / r10e filtered rows** (`DoorParity.java`). `filteredSingleArea(room)` is the
   filtered-pool single-door area: PC `SINGLE` + `US_SINGLE` except r112 and r10e (-1).
   `isFilteredSingle`. `listedFor(room, filtered)` treats r112 and r10e as unlisted there,
   so every US socket of theirs is a legal source and destination; the filtered overloads
   `pcSource`/`pcCleanupSource`/`pcDestination(room, area, filtered)` carry the flag and the
   two-arg methods keep the unfiltered (legacy + PC-faithful pool) behaviour.
   `DoorState` uses `filteredSingleArea` for `singleDoor`, `singleAreaFor` and the termini.
2. **r10e quarry doorway mirror** (`PcDoorRoute.java`, `DoorShuffle.java`, `DoorProof.java`).
   `filteredState()` holds the night quarry socket `r10e:1` out of the draw (`markBlocked`),
   so r10e draws its two real doorways: `r10e:0` (quarry) and `r10e:2` (lake). When
   `r10e:0` moved and `r10e:1` is still vanilla, `toDeal` adds a `DoorShuffle.Mirror` row
   that writes `r10e:1` to the same destination as `r10e:0` (same physical door day and
   night; not a second link end). A vanilla `r10e:0` writes no mirror row.
   New: `DoorShuffle.Mirror(from, to)`, `Deal.mirrors`, `Deal.filteredPool`,
   `buildDirected(links, edges, mirrors)`; `beforeGate`/`beforePuzzle`/`canReachRewards`/
   `pathFrom` follow mirrors; `formatDoorsFile` and `appendSeedLog` write them;
   `DoorProof.checkLink(a, b, filtered)` validates links and mirrors and covers the mirror
   source socket in the socket-coverage check.
3. **Filtered-pool closure** (`DoorState.closeOrphans`, `usSingles` only, end of
   `createSecondaryPaths`). After the PC 174/175/176 passes it finds every room outside the
   strongly connected r100 component (links, intact vanilla pairs, blocked partner ends,
   the r10e mirror and the scripted transitions) and links one of its still-available
   sockets (destination area first, then source area) to a still-available socket of a
   connected room, using only the PC link rule (source <-> destination, or source <->
   source; ignored-source and no-return sockets never). Each candidate is simulated and
   kept only when no connected room loses its connection and the component grows
   (otherwise the destination map is restored). It only spends leftover doors: PC's own
   draws are unchanged. Covers leaf termini, skipped one-way rooms (`r101`, `r118`,
   `r214`), the two protected key-source rooms and anchor swap-outs.
   `SecondaryResult.orphanRooms/orphanLinks/orphanUnresolved`.
4. **Tests**: `PcRouteHarness.testFilteredPool` (r112/r10e state, 6/6 gate acceptance, the
   mirror row, closure links), `test_door_parity_areas.py` (8 tests; new
   `test_filtered_pool_drops_r112_r10e_single_rows`), `test_door_state_sources.py` and
   `test_pc_route_sources.py` updated for the filtered overloads, the stage-3 slice and the
   mirror-aware `buildDirected`.

## Measurements (`.harness/analysis/PcFilterExp.java`)

- 200 seeds, 174 `mainPathLength=-1`, 176 four straight paths: **196/200 accepted (98 %)**.
- 100 seeds each: 176 one straight path → 98, two → 98, ten → 98.
- 174 path: 65-75 rooms (72.4 average of 76 eligible); ~94 changed pairs; the closure adds
  ~6 links per seed; no seed leaves an unresolved orphan at straight=4.
- Before this work: 0/30; lost rooms were `r10e`/`r112` (29/30 each), ~5 leaf termini and
  one-way rooms per seed.
- The four refusals in 200 are PC's own unfiltered source draws: 174 anchor recovery
  (IL 0B08/0B3B draws from the current room's full available list) and the 174 final-link
  source (IL 1976/1A2F filters only by `RegularRoomRestrictions`), so a one-way room can
  hand out an excluded socket (`r101:1`, `r220:0`, `r306:1`). `DoorProof.checkLink` keeps
  rejecting those pairs ("Not a PC door pair"); the planned 32-attempt retry loop redraws.

## Next steps

1. **Story-sequence hold and stage-5 item side.** A PC-style route has no legacy spine;
   decide how `ItemShuffle`'s `beforeGate`/`pathTo`/`beforePuzzle`/`canCollect` sets and
   the legacy story order map onto the PC 182/183 route segments
   (`PcDoorRoute.exportSegments`), including `hasMandatorySegments`-style checks.
2. **Wire `PcDoorRoute` + anchor shuffle into `DoorShuffle.generate`** with the 32-attempt
   retry loop; set `deal.filteredPool`; decide how the launcher "Path limit"/"Room target"
   map onto `maxStraightPaths`/`mainPathLength` (acceptance is ~98 % for one to ten straight
   paths); keep the legacy `Campaign` reachable until the phone test passes.
3. Rewrite `RouteHarness`/`CampaignStress` expectations, run the full 13-check set, CI
   build, phone test.

## Read first next time

- `port/docs/pc-route-generator-replacement.md` — "The filtered pool" and "What remains
  before wiring".
- `port/docs/unified-campaign.md` — current state.
- `port/tests/PcRouteHarness.java` (`testFilteredPool`), `port/tests/test_door_parity_areas.py`.
- Scratch drivers: `.harness/analysis/PcFilterExp.java` (acceptance over N seeds),
  `PcFilterDiag.java` (lost-room classes), `PcFilterClosure.java` (one seed's closure
  state), `PcFilterMirror.java` (doors.txt r10e rows).

## Checks that ran for this commit

- [GitHub Actions run 51986945756](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51986945756)
  (`ci/true-randomizer` at `29d43fe5a`, commit `f7fbf35b2` + docs): path cases, ARM32 +
  ARM64 native builds, core APK assembly and artifact upload all succeeded; artifact
  `CubeEvil4-core-debug-apk` id `17927586818`, 26,239,126 bytes, expires 2027-01-02.
- `python3 .harness/analysis/check_ui_java.py` — clean compile.
- `DoorStateHarness` — all stage-1/2/3 fixtures passed.
- `PcRouteHarness` — all stage-4 fixtures passed (filtered pool: gate accepts 6/6, closure
  links 28).
- `RouteHarness .harness/alllists/disc/files` — passed (legacy planner unchanged).
- `CampaignStress .harness/tmp .harness/alllists/disc/files 30` — passed.
- `test_door_parity_areas.py` (8), `test_door_state_sources.py` (10),
  `test_pc_route_sources.py` (10), `test_door_returns_sources.py` (9) — OK.
- `check_true_fixes.py` (106/106 rooms), `check_current_mode_audit.py`,
  `port/tools/check_path_case.py` — passed.
