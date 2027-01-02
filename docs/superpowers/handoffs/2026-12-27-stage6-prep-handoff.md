# Handoff: stage-6 door rework — anchor correction, PC cross-check, vanilla scale

Date: 2026-12-27. Extends
[2026-12-27-stage5-phone-feedback-handoff.md](2026-12-27-stage5-phone-feedback-handoff.md)
(v2 model corrected at docs commit `1c54f2378`). No project source files were edited in this
session; last verified code/build commit is still **`475f34bae`** (CI run `52100989664`,
artifact `CubeEvil4-core-debug-apk` id `17972926959`, 26,244,929 bytes, expires 2027-01-03).

**Status: stage 6 committed, pushed, and CI APK build succeeded (`838e11851`).** GitHub Actions run `53352157103` uploaded `CubeEvil4-core-debug-apk` (id `18488441012`, `26,246,792` bytes, expires `2027-01-09T20:24:33Z`). Not yet phone-tested.

## Locked owner decisions (2026-12-27)

### 1. Anchor permutation dropped everywhere (supersedes "keep anchor shuffle as it is")

- The 15 fixed one-way transitions (`DoorParity.TRANSITIONS` / `DoorAnchors.ALL`) keep their
  source room, their door/script jump and their chapter trigger (`SceSetChapterEnd` stays on
  the source room).
- Their **landing permutation is removed completely**: no `DoorAnchors.draw`, no
  `Deal.anchorDest`, no permuted anchor rows in `doors.txt`, no anchor-permutation edges in
  `DoorProof.validate`.
- Why: permuting landings among the 15 anchors lets an early anchor teleport straight to a
  far-away anchor landing and skip progression (owner's example: anchor at room 2 landing at
  room 9, skipping rooms 3–8). Variety comes from rooms being shuffled around the transition,
  not from the jump point moving.

### 2. Route-driven landings for 13 transitions (normal PC route only)

On the normal PC route (`sameStageOnly == false`), **13** of the 15 transitions land in the
room the shuffle puts after their source — one-way, at that destination room's own arrival
point (not another anchor's coordinates):

- The 11 US one-way door records: `r106:3`, `r108:0`, `r10B:6`, `r215:2`, `r225:1`,
  `r226:1`, `r22A:1`, `r22B:0`, `r30F:0`, `r312:0`, `r312:1`.
- The 2 standalone script jumps: `r221 -> r22B` (`SceAtExecRoomJump(0x22B)`),
  `r30B -> r310` (`SceAtExecRoomJump(0x310)`).
- `r225` stays one source: its chapter-end door `r225:1` and its later-ride elevator
  `SceAtExecRoomJump(0x226)` share the same route-chosen destination.
- **`r312`'s two exits (`r312:0`, `r312:1`) each get their own route-chosen room** (owner
  confirmed 1/3), matching vanilla where they leave to two different rooms (`r311`, `r30F`).

### 3. `r30A <-> r316` stay vanilla for now (owner confirmed 2/3)

- Note from the US disc room scripts (verified directly in `src/st3/r30a.cpp:254` and
  `src/st3/r316.cpp:262`): these two jumps are **not** r30A's internal tower lift cutscene
  (`elv` / `Ele2F`, stays inside r30A). After r30A's `r30as00` cutscene, `R30aEventS00` calls
  `SceAtExecRoomJump(0x316, (12717, 2000, 7351), rot.y=1.466)`; r316's door area 2 triggers
  `R316EventSXX`, which calls `SceAtExecRoomJump(0x30A, (0, 0, 0))`.
- Both stay vanilla for now. Adding an optional launcher toggle to randomize the `r30A <-> r316`
  pair is a **later follow-up** after the stage-6 rework is done.

### 4. Same-Stage Doors Only keeps all 15 vanilla (owner confirmed 3/3)

- The legacy fallback planner (`generateLegacy` / `Campaign`) stops calling `DoorAnchors.draw`
  and leaves all 15 transitions on their vanilla landings. Route-driven landings apply only to
  the normal PC route.

### 5. Patch 0320 runtime hooks stay

- Do **not** rip out `port/whole/patches/0320-anchor-shuffle.patch` or the hooks in
  `port/whole/runtime/randomizer_doors.cpp` (`re4_randomizer_jump_override` + chapter-end
  payload read in `SceChapterEnd`). They are still what carry the route-derived rows (both the
  11 door records and the `area ff` script-jump rows) into the game. Only their data source
  changes from the permutation to the route's own output.

### 6. Rest of the v2 model still stands unchanged

- Every key obtainable and usable on its locked door, **in any order** (no vanilla key-order
  requirement, no legacy story-order pins).
- Map scale like vanilla main route + side branches (long playthrough, big map).
- **`r331` / `r332` arena tail attached last**, after the randomized map is complete (held
  vanilla pair `r331:1 <-> r332:0`, never in the shuffled middle).
- No forced return points / no strong connectivity / no `DoorState.closeOrphans`.
- Trap check instead of strong connectivity: from every room reachable from `r100` (with all
  locks open) the endgame goal stays reachable.
- v1 key-room rule: key for lock `L` only in a room reachable from `r100` with `L` shut **and**
  reachable from every room `v` that can still reach `L`'s door with `L` shut; fixed chains
  (`0x84`, `0x85/0x86/0x87`, `0x74`, `0x92`) obey the same rule in the directed model.

## PC randomizer cross-check (`Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData/`)

Verified directly against the PC data files (not just the docs):

- `AllUsedRoomList.txt` (76-room pool) **includes `r331`** (`TwoDoorOneWayRooms/r331_015.txt`,
  entered via event 0, leaving via event 1).
- **`r332` is NOT in the PC pool** — it appears only in `ReturnBypassIdentifiers` as `r332:0`.
  The arena is reached via the reserved endgame template
  `AllFiles/Extra/r112/r112_015_to_Saddler.txt` (event 0 -> `0x32` = `r332`). Holding `r332:0`
  in CE4 turned `r331` into a single-door terminus attachable anywhere, which is why the final
  arena was 3–14 rooms away.
- `MainPathRooms.txt` has 26 rooms; PC Auto main-path length is `Next(3, N/2)`.
- PC never checks reachability, never adds return links, and never moves any of the 15 fixed
  one-way transitions (`r106:3`, `r10B:6`, `r225:1`, `r312:0/1`, `r331:2`, `r220:0`,
  `r21D:11/24` excluded by allowlists; `r108`, `r226`, `r22A`, `r22B`, `r30A`, `r30F` out of
  pool). Route-driven landings for the 13 transitions are a deliberate CE4 extension; nothing in
  the PC data contradicts them.
- `r226` and `r22B` are **not** in `DoorCatalog.PAIRS` (they only exist via `TRANSITIONS`);
  `r227`, `r228`, `r22A`, `r221`, `r222` are in `DoorCatalog.PAIRS`.

## Vanilla scale measurements (scratch probes, not committed)

Run against `DoorCatalog.PAIRS` + `DoorParity.TRANSITIONS`:

- **Total US rooms (catalog + transitions):** `105` (stage 1: `28`, stage 2: `42`, stage 3: `35`).
- **Two-way catalog degree:** 1-door = `25`, 2-door = `52`, 3+-door = `26`.
- **Shortest `r100 -> r332` chain (vanilla):** `31` rooms
  (`r100 r101 r102 r108 r117 r118 r112 r111 r113 r11c r11d r10f r200 r202 r207 r203 r201 r208 r204 r22c r31d r31c r320 r321 r325 r326 r327 r329 r330 r331 r332`),
  `74` reachable off-chain rooms.
- **Vanilla story walk** (shortest path between all 18 `SceSetChapterEnd` sites in `src/st1..3`
  order, ending `r330 -> r331 -> r332`): **`82` door steps, `66` distinct rooms of `105`**,
  `39` off-walk rooms.
- **Comparison (5-seed snapshot from `RouteShapeProbe`):**
  - Legacy `Campaign` (same-stage): `selected=66/62`, `links=108`, `toArena=34–37` hops.
  - Current stage-5 PC route: `selected=6–23/76`, `links=90–103`, `toArena=7–26` hops (earlier
    200-seed probe: min/avg/max `3/14.0/32`, `<=10` in 28 %, `<=15` in 65 %).

Scratch probes created this session (workspace-local under `.harness/analysis/`, untracked):
`VanillaScaleProbe.java`, `VanillaChapterWalk.java`, `RouteShapeProbe.java`,
`TransitionRoomDump.java`.

## Stage-6 implementation checklist (start here next chat)

1. **Door side — transitions & anchor removal**
   - Remove `DoorAnchors.draw` calls, `Deal.anchorDest`, and the permuted anchor writer/log
     blocks from `DoorShuffle.java` (both `generatePc` and `generateLegacy`).
   - Add route-driven landing storage for the 13 PC-route transitions (separate slots for
     `r312:0` and `r312:1`; `r225` door + jump share one landing; `r30A <-> r316` stay vanilla).
     Emit their rows into `doors.txt` using the destination room's own arrival point (door rows
     with their `srcArea`, jump rows with `DoorAnchors.JUMP_AREA` = `0xFF`). Check total rows
     against `kMaxDoors = 256` (`port/whole/runtime/randomizer_doors.cpp`).
   - Note: `r226` and `r22B` have no `DoorCatalog` sockets; decide their source/arrival handling
     explicitly (keep vanilla arrival payload lookup or `DoorAnchors.ALL` coordinates when
     needed; never drop them silently).
2. **Door side — route shape & no forced returns**
   - Stop calling `DoorState.closeOrphans` on the PC route.
   - Hold `r331` / `r332` out of the shuffle (`r331:1 <-> r332:0` stays paired) and attach
     `r331:0` **last**, after the randomized map is complete (target: vanilla-scale route length
     — story walk is 66 distinct rooms / 82 steps, shortest chain 31 rooms — rather than 3–14).
   - `DoorProof.validate`: drop strong connectivity and drop anchor-permutation edges; use the
     13 route-driven one-way edges + vanilla `r30A <-> r316` on PC routes (all 15 vanilla on
     same-stage legacy). Keep PC link legality, socket coverage, key inventory walk, PC 182
     segment targets, and add the directed trap check (goal `r332` reachable from every room
     reachable from `r100` with all locks open).
   - Update `Deal.addTransitions` to match the exact same edge set as `DoorProof`.
3. **Item side — directed v1 key-room proof**
   - Re-express `Deal.closure` / `canCollect` / `beforeGate` / `beforePuzzle` over the directed
     graph with no strong-connectivity assumption.
   - Intersect each key's allowed rooms with rule B (`beforeGate(L)` intersected with forward
     reachability from every `v` that can reach `L`'s door with `L` shut).
   - Apply the same rule to fixed chains (`0x84`, `0x85/0x86/0x87`, `0x74`, `0x92`); keep the
     32-attempt `ItemShuffle.RouteDeadlock` redraw in `EnemyShuffle`.
4. **Verify & ship**
   - Re-measure `r100 -> r332` distance and confirm no anchor edge lands outside its route
     destination.
   - Update `RouteHarness`, `PcRouteHarness`, `DoorStateHarness`, `CampaignStress`,
     `test_pc_route_sources.py` (and `doors.txt` row count < 256).
   - Run the 13-check set, `check_path_case.py`, `whole_prepare.py` (if native touched).
   - Commit clean on `true-randomizer`, mirror exact commit to `ci/true-randomizer`, verify
     `CubeEvil4-core-debug-apk` artifact, hand off for phone test.
5. **Deferred follow-up (do NOT mix into stage 6)**
   - Optional launcher toggle to randomize the `r30A <-> r316` script-jump pair.
   - PC 260/269/282 prefix sets, PC enemy-key entry pipeline, doors-off 260 lists.
   - Native/engine-limit & engine-freedom roadmap (decoupled script/cutscene/wave/motion safety seams, >4 enemy kinds via `EmReadModule`, ARAM/MRAM enemy sound budgets, MEM1 headroom; loading optimization deferred): see `port/docs/native-sdk-vs-engine-limits.md`.

## Pre-coding inspection notes (verified 2026-12-27, no source files modified)

This section captures exact current measurements, code locations, and two design gaps found
during the stage-6 pre-flight inspection so the next chat can start editing immediately without
re-scanning the codebase.

### Code & test touch-point map

- **Anchor removal (`DoorAnchors.draw`, `Deal.anchorDest`, `selfLanding`):**
  - `DoorShuffle.java`: `Deal.anchorDest` (L81), `addTransitions` (L84–91), `pathFrom` (L260–266),
    `Campaign.build` anchor block (L961–972), `generatePc` anchor block (L1035–1048),
    `formatDoorsFile` / `appendAnchor` (L1418–1438), `appendSeedLog` (L1481–1491).
  - `DoorProof.java`: anchor permutation validation + strong-connectivity loop (L128–161).
    Replace strong connectivity with the directed trap check (`r332` reachable from every room
    reachable from `r100` with all locks open).
  - `DoorAnchors.java`: `draw`, `shuffle`, `selfLanding` (L91–130). Keep `ALL` / `JUMP_AREA` if
    still referenced by `test_door_returns_sources.py` (tests `ALL` order, 11 disc payloads, 4
    script-jump constants) and the 7 `.harness/analysis/check_*.py` scripts that include
    `DoorAnchors.java` in their `javac` file lists.
- **Route / `closeOrphans` / `r331`–`r332` tail:**
  - `DoorState.java`: `closeOrphans` call (L1651–1656) and implementation (L1677–1755).
  - `PcDoorRoute.java`: `filteredState()` (L67–78) holds `r332:0` (which leaves `r331:0` in the
    pool as `oneWay=true, single=true`); `toDeal` (L124–196); `attemptFiltered` (L229–259).
- **Item side (directed v1 key-room proof):**
  - `DoorShuffle.java`: `beforeGate` (L94–123), `beforePuzzle` (L127–133), `canCollect`
    (L141–152), `closure` (L166–220).
  - `ItemShuffle.java`: `KEY_SPECS` (L124–161), key accessible switch (L696–713), enemy-room
    loop (L714–753), `placePair` / fixed chains (`0x84`, `0x85/0x86/0x87`, `0x74`, `0x92`)
    (L807–929).
  - `EnemyShuffle.java`: 32-attempt `ItemShuffle.RouteDeadlock` redraw (L763–781) and
    `ItemShuffle.vanillaSolvable(candidate)` (L772).
- **Tests / checks to update:**
  - `port/tests/RouteHarness.java` (currently asserts `deal.anchorDest != null` at L54 and checks
    permuted anchor rows at L53–69).
  - `port/tests/PcRouteHarness.java` (currently asserts `orphanUnresolved == 0` /
    `orphanLinks > 0` at L317, L340).
  - `port/tests/test_pc_route_sources.py` (currently asserts `DoorAnchors.draw` / `selfLanding`
    at L124 and `anchorDest` / `buildDirected` markers).
  - `port/tests/test_door_returns_sources.py` (checks `DoorAnchors.ALL` — do not delete `ALL`
    without updating this test).
  - `port/tests/test_key_sources.py` (checks `route.beforeGate(0x101, 25)` etc. at L126–142).
  - `.harness/analysis/check_true_fixes.py` (L226–243 checks `doors.txt` `area 0xFF` jump rows;
    L304–332 runs `campaign_walk` where `jump_map[r]` replaces `exec_jumps[r]`).
  - `javac` file lists in 7 `.harness/analysis/check_*.py` scripts: `check_current_mode_audit.py`,
    `check_dealt_muted.py`, `check_enemy_java.py`, `check_enemy_sound_plan.py`,
    `check_loot_options.py`, `check_true_fixes.py`, `check_ui_java.py`.

### Verified pool & graph measurements (scratch probes, not committed)

- `DoorCatalog.PAIRS`: **110 pairs, 103 rooms** (stage 1: 28, stage 2: 40, stage 3: 35).
- `DoorParity.TRANSITIONS`: **15 rows**; **`r226` and `r22B` have 0 catalog pairs** (they exist
  only via `TRANSITIONS`).
- `PcDoorRoute.filteredState()`: `rooms=103, doors=220, avail=215, blocked=5` (`r10e:1`,
  `r206:0`, `r20d:16`, `r331:1`, `r332:0`), `eligiblePath=76` (`single=27, reg=23, ow=39, none=14`).
- Vanilla graph (`DoorCatalog` + `TRANSITIONS`): all **105/105** rooms reachable from `r100`
  and all **105/105** can reach `r332`.
- `r331` leakage in stage 5: with only `r332:0` held, `r331:0` gets randomly rewired in
  **99/100** seeds at `mainPathLength=75`.
- Current 100-seed sweep (WITH `closeOrphans`, `DoorCatalog` + vanilla `TRANSITIONS`):
  - `len=0` (Auto): `avgMain=21.5`, `avgReach=103.7`, `r100->r332` hops min/avg/max = `3 / 12.8 / 26`.
  - `len=45`: `avgMain=44.2`, `avgReach=104.6`, hops `4 / 12.7 / 27`.
  - `len=65`: `avgMain=62.5`, `avgReach=104.8`, hops `6 / 12.7 / 22`.
  - `len=75`: `avgChanged=95.8`, `avgUntouched=6.7`, `avgVanillaEdges=14.1`;
    with `VanillaEdge`: `avgReach=105.0`, `avgDistToR332=13.2`;
    without `VanillaEdge`: `avgReach=104.6`, `avgDistToR332=16.6`.
  - `len=90` (clamped to 76): `avgMain=72.3`, `avgReach=105.0`, hops `3 / 12.3 / 28`.

### Two design findings to settle right when coding starts

1. **Setting `mainPathLength = 75` alone does NOT yield a vanilla-scale shortest route.**
   - Example (`seed=3`, `len=75`, `mainLen=71`): `r100 -> r11f` is only **4 hops**
     (`r100 -> r11b -> r301 -> r10f -> r11f`) because `r10f`'s untouched partner door
     (`VANILLA_EDGE r10f:1 -> r11f:0`) jumps straight to the end room.
   - Across 10 seeds after 174 (`len=75`): `bfsWithVE` = **4–13 hops** (`avg ~8.6`),
     `bfsLinkOnly` = **6–70 hops** (`avg ~33.3`). After 176 adds secondary/cleanup links,
     even `no VE` drops to **16.6 hops avg** (vs vanilla shortest chain **31 rooms** / story
     walk **66 rooms, 82 steps**).
   - Stage 6 needs a real distance guard when attaching `r331:0` (and keeping `r331:0` held
     during 174 & 176) and/or controlling `VanillaEdge` & 176 cross-links so random shortcuts
     do not collapse `r100 -> r332` back to 10–15 hops.
2. **Exact mapping rule for the 13 route-driven transitions needs to be specified in code:**
   - Catalog sockets of the 13 transition sources:
     `r106:0 <-> r103:1`, `r108:{1,3}`, `r10b:0 <-> r10a:1`, `r215:0 <-> r218:1`,
     `r221:{0,15}`, `r225:{0,6,8}`, `r226:(none)`, `r22a:0 <-> r228:4`, `r22b:(none)`,
     `r30b:{0,1}`, `r30f:1 <-> r30d:1`, `r312:28 <-> r30d:28`.
   - `r226` and `r22b` have **no catalog pairs**, so they never appear in 174/176's link table
     unless explicitly given a route-chosen destination room and arrival socket payload.
   - Pick a deterministic rule for (a) which route room follows each of the 13 sources (and
     both exits of `r312`), and (b) which arrival socket/payload on that destination room to emit
     in `doors.txt` (and check the `kMaxDoors = 256` cap: max changed links + mirror + up to 14
     transition rows).

### Live environment note

- Local `javac 17.0.21.1` and `Python 3.14.10` work inside the shell.
- The scratch probe files live in `$HARNESS_SCRATCH/stage6_probe/` (not in the repo).
- `CE4-fork` working tree is clean on `true-randomizer` (HEAD `f35125583`).

## Stage-6 implementation progress (uncommitted on `true-randomizer` over `8d19568de`)

6 core Java files + 2 test harnesses are edited in `CE4-fork` (uncommitted). `python3 .harness/analysis/check_ui_java.py` passes (0 warnings, 0 errors), and `DoorStateHarness` passes all stage-1..3 fixtures. **Not yet done:** fix the one remaining assertion in `PcRouteHarness.testFilteredPool` (line 286: `r331` intentionally has 0 available sockets when `holdArenaTail=true`), run `RouteHarness` and `CampaignStress`, update `test_pc_route_sources.py`, run the full check suite, commit/push, and trigger the CI APK build.

### Files modified (9 files, `738 insertions, 413 deletions`)

1. **`DoorAnchors.java`** — removed `draw`, `shuffle`, `selfLanding`; kept `ALL` (15 rows in `DoorParity.TRANSITIONS` order) and `JUMP_AREA`; added `fixedVanilla(int)` (`r30A <-> r316`, indices 10 and 11).
2. **`DoorState.java`** — added `holdArenaTail` (keeps `r331`/`r332` out of 174/176); removed `OrphanResult`, `closeOrphans`, `safeRooms`, `orphanSockets`, and `orphan*` fields from `SecondaryResult`; added `setOneWayDestination(Door, Door)` (used when reverting a tentative self-link on a half-drawn vanilla partner); exposed `dealtGraph()`, `dealtGraph(int[])`, `legalFilteredLink`, `reachableIn`.
3. **`DoorProof.java`** — removed anchor permutation & strong-connectivity checks; added `transitionLandings` validation (length + no self-landing); added **directed trap check** (`r332` reachable from `r100` with all locks open, every room in `fromStart` reaches `r332` in the reverse graph); added **required campaign room reachability check** for `pcRoute` deals (`PcDoorRoute.REQUIRED_CAMPAIGN_ROOMS`); enforced native `kMaxDoors = 256` cap including mirrors and transitions; added transition rooms (`t[0]`, `t[1]`) to `rooms`.
4. **`DoorShuffle.java`** — replaced `Deal.anchorDest` with `Deal.transitionLandings` (`Socket[]`) + `transitionRowCount()`; updated `addTransitions`/`pathFrom`/`formatDoorsFile`/`appendSeedLog`; added `filterReachableBeforeLock` for the directed v1 key-room rule in `beforeGate`/`beforePuzzle` on `pcRoute` deals; removed anchor shuffle loops from `Campaign.build` (Same-Stage keeps all 15 transitions vanilla) and `generatePc`; **`generatePc` Auto hop floor**: on Auto (`minimumRooms <= 0`) tries up to 12 attempts looking for `r100 -> r332 >= AUTO_MIN_ARENA_HOPS (24)` and falls back to the deepest valid deal found (up to 32 attempts if none valid yet).
5. **`PcDoorRoute.java`** — `filteredState()` defaults to `filteredState(true)` (`holdArenaTail=true`, holds `r331:0 <-> r330:2` and `r332:0 <-> r331:1`); added:
   - `REQUIRED_CAMPAIGN_ROOMS` (29 fixed progression/key/puzzle/event rooms) + `attachRequiredRooms(state, random)`: attaches any required room left disconnected after 174/176 (since `closeOrphans` was removed) via one legal two-way link, without imposing strong connectivity on the whole graph.
   - `closeShortcutVanillaEdges(state, landings)`: tentatively self-links leftover legal half-drawn `VanillaEdge` doors (never touching `r330:2`, `r331`, `r332`) to stop old vanilla partners from collapsing the map into random one-way teleports; reverts with `setOneWayDestination` if removing the edge would disconnect any room reachable from `r100` (with transitions).
   - `AUTO_MIN_ARENA_HOPS = 24`, `distancesFrom`, `arrivalSocketFor`, `assignTransitionLandings` (13 route-driven landings, `r312` exits distinct, `r226`/`r22b` fallback, `r30A <-> r316` vanilla), `attachArenaTailLast` (`r331:0` linked last to a deep room).
   - `attemptFiltered`: Auto `mainPathLength` in `[52, 68]`, order: `createShuffledPath` -> `createSecondaryPaths` -> `attachRequiredRooms` -> `assignTransitionLandings` -> `attachArenaTailLast` -> `closeShortcutVanillaEdges` -> `toDeal` -> `validate`.
6. **`EnemyShuffle.java`** — in the 32-attempt `dealRooms` retry loop, also retries on `IllegalStateException` for `pcRoute` deals (so rare `Missing lab approach` / `No pickup for ...` cases redraw the door route instead of failing immediately).
7. **`port/tests/RouteHarness.java`** — updated `checkSavedDoors` (`checkTransitionRow` instead of `checkAnchorRow`, `transitionLandings`, `kMaxDoors = 256`), `testAnchorShuffle` (verifies 13 route-driven transitions, `r312` distinct exits, `r30A <-> r316` vanilla, Same-Stage all 15 vanilla, determinism), `testPcRoute` (required campaign rooms + directed trap check). **Not yet executed** (blocked right before running it in the shell batch).
8. **`port/tests/PcRouteHarness.java`** — updated `testValidatorRefusesLostRoom`, `testFilteredPool` (`holdArenaTail` assertion, removed `orphanLinks`/`orphanUnresolved`, passes `filteredState(false)` + `attachRequiredRooms` for the 6-seed loop). **Stopped at line 286** (`US_SINGLE room keeps its single usable socket: r331` — needs `if (row[0] == 0x331) continue;` or checking `filteredState(false)` for that loop).

### Verified measurements (200 Auto seeds, `$HARNESS_SCRATCH/stage6_measure/Stage6Measure.java`)

**Before fixes (initial 5-file stage 6):**
- `DoorShuffle.generate`: `200/200` ok (`single attemptFiltered`: `98/200`), retries avg `1.1`, max `8`.
- `r100 -> r332` hops (links+VE+tr): min `3`, p10 `6`, p50 `12`, p90 `17`, max `28`, avg `11.8` (`<=10: 81`, `<=15: 163`).
- `ItemShuffle` (`enemiesDropKeyItems=true`): **`58/200` ok, `142` failed!** Root causes: `Missing lab approach=68` (`r307` unreachable in `61/200`), `RouteDeadlock=48`, `Missing Village key approach=19` (`r11f` unreachable in `31/200`), `No pickup for ...=7` (`r308` unreachable in `77/200`).
- `vanillaSolvable`: `26/200` (single draw).
- Manual options (`[7,3]`, `[10,2]`, `[15,4]`, `[25,1]`, `[3,10]`, `[0,1]`, `[0,4]`): high failure rates because short paths left `KEYED_DOOR_ROOMS` unattached.
- Unreachable rooms: avg `9.4/105` (`r22b: 199/200`, `r226: 197/200` lose their only vanilla transition entrance when `assignTransitionLandings` moves `r221`/`r225`, plus `r308: 77`, `r307: 61`, `r11f: 31`).
- Why `r100 -> r332` collapsed: `maxDist` across the whole graph (excluding `r331`/`r332`) was only p50 `17`, `>=24` only `16/200`! On the same seeds, `linksOnly` was avg `47.8` hops and `noVE` was `27–33` hops (vanilla is `30`), while half-drawn `VanillaEdge` shortcuts (`r225:8->r21b:1`, `r204:1->r205:1`, `r214:0/2`, `r118:0`, `r101:1`, `r210:0`, plus ~17 legal src VE doors) collapsed it to `17` hops.

**After fixes (`attachRequiredRooms` + `closeShortcutVanillaEdges` + `generatePc` 12-attempt Auto hop floor + `DoorProof` required-room check + `EnemyShuffle` `IllegalStateException` retry):**
- `DoorShuffle.generate`: **`200/200` ok**, `0` fail (`single attemptFiltered`: `99/200`), retries avg `12.3`, max `19` (due to 12-attempt hop search).
- `r100 -> r332` hops (links+VE+tr): min `9`, p10 `14`, p50 `18`, p90 `23`, max `29`, avg `18.2` (`<=10: 6/200`, `<=15: 54/200`). (`links only` p50 `24`, p90 `38`, max `56`.)
- `doors.txt` rows: min `181`, p10 `193`, p50 `197`, p90 `202`, max `208`, avg `197.4` (well under `kMaxDoors = 256`).
- `r100Reachable`: min `92`, p50 `97`, max `101` (avg `96.5`).
- `r331:0`: `22` distinct parents, `32/200` vanilla fallback.
- `ItemShuffle` (single door deal, no route retry, `enemiesDropKeyItems=true`): **`178/200` ok, `22` failed** (up from `58/200`! Remaining `22`: `Missing lab approach=9`, `RouteDeadlock=9`, `No pickup=4` — handled by `EnemyShuffle`'s 32-attempt retry loop).
- Manual options (`[7,3]`, `[10,2]`, `[15,4]`, `[25,1]`, `[3,10]`, `[0,1]`, `[0,4]` x 20 seeds): **`135/140` ok** (5 fails in `[10,2]`/`[25,1]`).
- Note: `Stage6Measure`'s `EnemyShuffle.dealRooms` test failed only because it passed the raw ISO folder `Resident Evil 4 (USA) (Disc 1)` instead of an imported `etc/emleon00.esl` tree.

### Source test status (last run)

- `test_door_returns_sources.py`: **9/9 OK**
- `test_door_state_sources.py`: **10/10 OK**
- `test_key_sources.py`: **4/4 OK**
- `test_pc_route_sources.py`: **4/12 FAILED** (old assertions checking `DoorShuffle.buildAdj(base)`, `DoorAnchors.draw`, `selfLanding`, `"Lost room"` — needs updating for stage-6 markers)
- `DoorStateHarness`: **PASS** (all stage-1..3 fixtures)
- `PcRouteHarness`: **stopped at line 286** (`r331` held in `filteredState(true)`)
- `RouteHarness`: **compiles cleanly, not yet run**

### Exact next-chat checklist (resume directly here)

1. **Fix `PcRouteHarness.java:286`** (skip `0x331` in the `US_SINGLE` available-socket check since `holdArenaTail=true` holds `r331:0` and `r331:1`), then compile & run `PcRouteHarness`, `RouteHarness`, and `CampaignStress` (e.g. 150 seeds/mode using the real imported/prepared disc fixture; note `$HARNESS_SCRATCH` needs `etc/emleon00.esl` extracted or find the existing extracted disc fixture in `.harness/`).
2. **Update `CE4-fork/port/tests/test_pc_route_sources.py`** for stage-6 markers (`transitionLandings`, `attachArenaTailLast`, `holdArenaTail`, `attachRequiredRooms`, `closeShortcutVanillaEdges`, `Trap room r`, `filterReachableBeforeLock`, `REQUIRED_CAMPAIGN_ROOMS`).
3. **Optional polish check:** inspect the 5/140 manual failures (`[10,2]`/`[25,1]`) and note whether `r331` vanilla fallback (`32/200`) or `attachRequiredRooms` picking `r330` as a donor happens often (it can be tested in `Stage6Measure`).
4. **Run full verification suite:** `DoorStateHarness`, `PcRouteHarness`, `RouteHarness`, `CampaignStress`, `test_pc_route_sources.py`, `test_door_returns_sources.py`, `test_door_state_sources.py`, `test_key_sources.py`, `check_path_case.py`, `whole_prepare.py`, and the `.harness/analysis/check_*.py` suite (known pre-existing failures: `check_enemy_sound_plan` OFF baseline and `test_runtime_sources`).
5. **Commit, push, CI build:** commit stage-6 code + updated tests on `true-randomizer`, mirror exact commit to `ci/true-randomizer`, wait for `Android core APK` workflow (`CubeEvil4-core-debug-apk`), update `AGENTS.md` and `CE4-fork/port/docs/unified-campaign.md`, and report run ID/artifact/link + unverified phone-test status.
