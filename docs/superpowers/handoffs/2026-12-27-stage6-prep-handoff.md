# Handoff: stage-6 door rework — anchor correction, PC cross-check, vanilla scale

Date: 2026-12-27. Extends
[2026-12-27-stage5-phone-feedback-handoff.md](2026-12-27-stage5-phone-feedback-handoff.md)
(v2 model corrected at docs commit `1c54f2378`). No project source files were edited in this
session; last verified code/build commit is still **`475f34bae`** (CI run `52100989664`,
artifact `CubeEvil4-core-debug-apk` id `17972926959`, 26,244,929 bytes, expires 2027-01-03).

**Status: ready to code stage 6.** All owner decisions on the anchor rework and transitions
are locked in and the vanilla-scale target is measured. Next chat can begin implementing
immediately without re-asking these questions.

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
