# Replacing CE4's door planner with the PC Build B route generator

Status: design note, 2026-12-23 (started); stage 1 implemented 2026-12-24. Supersedes the
"hand-written segments" approach described in [unified-campaign.md](unified-campaign.md)
once the stages below are complete. Reference evidence: [door selection](pc-build-b-door-selection.md) (165,
174, 164), [route keys](pc-build-b-route-keys.md) (175, 182-184, 260, 282),
[secondary paths](pc-build-b-secondary-paths.md) (176), [port map](pc-build-b-port-map.md) and
[the shipped ShuffledRooms sample](pc-build-b-shuffled-sample-evidence.md) (real PC output:
70 link pairs, 16 unlinkable events without `Return/` files, 13 untouched pool rooms,
24 lost rooms).

## Why

Today `DoorShuffle.Campaign` is a hand-written route: fixed segments (`opening`,
`approach`, `church`, `farm`, `valley`, `gate`, `innerGate`, `grails`, `trials`, `mine`,
`card`, `recovery`, `coast`, `passage`, `lower`, `disposal`, `storage`, `bridge`,
`approachCard`, `crest`, side branches) with a pool of drawable corridor rooms sprinkled
into them. PC Build B instead builds everything from one door state machine:

- every room owns lists of door objects: `AvailableDoors`, `UsedDoors`, blocked;
- every door has one **destination** (room, event, arrival transform);
- 174 `CreateShuffledPath` rolls the main route room-by-room from `availablePathRooms`;
- 175 `CreateMandatoryStraightPaths` attaches required rooms, and may skip or abandon a
  segment without aborting the seed;
- 176 `CreateSecondaryPaths` builds the side branches with a budget formula, an optional
  exclusive terminus, single-door fallbacks, then **relinks leftover doors in pairs and
  self-links a final single leftover**;
- 164 `ApplyDependencyCleanup` and `MainPathOnlyRooms` quarantine doors
  (`AvailableDoors.Clear()` for rooms neither on the main path nor reserved).

Grafting those rules onto the segment planner is what has kept progress slow; the two
models disagree about what a door is.

## The new model

`DoorState` (working name), built once per deal from `DoorCatalog.PAIRS`:

- **Door object** = `(room, area)` plus the arrival payload already used by
  `DoorShuffle.Socket` (part, x, y, z, angle). The catalog pair gives the vanilla
  destination of each door.
- **Per room**: ordered `available`, `used`, `blocked` lists of door objects.
- **Destination map**: every door -> destination door (or "vanilla", or "self" for the
  176 self-link). Rewriting a link sets both ends (`CreateTwoWayLink`); a leftover door
  keeps its vanilla destination only until 176's cleanup consumes it.
- **Eligibility**: 174 and 176 filter with the PC restriction dictionaries directly
  (`RegularRoomRestrictions` / `SecondaryShuffleRestrictions`, `OneWayRoomRestrictions`,
  `SingleDoorRestrictions`), exactly as the IL reads them. The stage-1
  `DoorParity.pcSource` / `pcDestination` helpers stay for the legacy model, but 174/176
  do not use them: IL shows `KeyItemRequiredSourceDoors` only in 163, 176's reserved-pool
  block and 182, and `IgnoredSourceEvents` only in 171 (`CreateReturnFiles`, no caller).
  The unlisted US seam rooms keep all available doors as today.
- **Return gate**: a door event is only linkable when `Return/rXXX_N_return.txt` exists for
  it (16 of 203 PC pool events have none; see the
  [sample evidence](pc-build-b-shuffled-sample-evidence.md)). The US counterpart is the
  existing pin/transition list plus an explicit no-return socket table.
- **US return records (2026-12-25)**: the GameCube door record itself stores the destination
  payload (`next_pos`, `next_ang_y`, stage/room/part, flags). All 265 US door records were
  read from the discs and checked in as `port/tests/gc_door_returns.json`
  (`test_door_returns_sources.py`): every `DoorCatalog` arrival payload equals the vanilla
  partner's disc record (r117:0b part, r21a:1 and r330:1 point were corrected from the
  disc), the 45 disc sockets outside the catalog are recorded (19 extra-mode r4xx doors,
  16 one-way doors, 9 scripted self-teleports, 1 zero payload), and
  `DoorParity.TRANSITIONS` matches the disc one-way doors plus the four scripted room
  jumps that have no door record.
- **Reserved key doors** (`KEY_LOCKED`): declared from the room `AvailableDoors` list
  through `IsTriggerEventAllowedByRestrictions` like any other door; Build B's 174 and 176
  do not remove them from random draws. Protected rooms' key doors feed 175's reserved
  door pool, and 174 protects up to two key-source rooms from the main pool. The shipped
  sample links 6 of its 11 events, including a reserved one-way door used as a branch
  source (`r30d:1 <-> r203:0`).
- **Cleanup pairing**: 176 pairs leftover *source* doors with each other without a
  destination allowlist (2 of 70 sample pairs are source↔source).
- **Polish**: pool rooms may stay unused (13 of 80 sample rooms had no rewired door); the
  generator must not force every drawable room into a deal, matching `AllUsedRoomList`.
- **Fixed edges**: `DoorParity.TRANSITIONS` (script jumps and one-way door records) are
  never rewritten and are added to the validator graph only.
- **Quarantine** (`MainPathOnlyRooms`, dependency cleanup) moves doors from `available`
  to `blocked`; it does not delete the door or write a link.

## What happens to each existing gate

| Gate today | Decision |
| --- | --- |
| `DoorParity` tables, `checkLinks` pair rule, `KEY_LOCKED`, `PINNED` | Tables and `PINNED` stay. `checkLinks` is replaced by the stage-4 destination-map validator (the sample shows reserved key doors and source↔source cleanup pairs are legal, which today's blanket `KEY_LOCKED` refusal forbids). |
| `Campaign.eligible` (source/destination filter in `pick`) | Keep, folded into `SelectEligibleDoor` (165) semantics. |
| Deal proof: vanilla component vs dealt graph over `links` + `vanillaEdges` | Rewritten on the destination map and shared: `DoorProof.validate` (socket coverage, PC link rule, lost-room proof, r100 walk, key inventory walk, PC 182 segment anchors) is called by both the legacy `Campaign` and `PcDoorRoute.validate`; the legacy copy of the graph proof is gone. Keep strict: every room in the r100 component must still reach it (PC checks nothing; CE4 keeps this for phone playability). |
| Blocked-partner `VanillaEdge` model | Mostly retired: 176 cleanup relinks leftovers two-way (and self-links a lone leftover). A door still "blocked" by quarantine keeps its vanilla destination. The proof must handle a self-link without trapping the player. |
| `hasMandatorySegments`, `pathTo(...).contains(...)`, `beforeGate`, `beforePuzzle` | Retired for the shared proof; the legacy `Campaign` still runs its own story-order checks until the PC generator replaces it. Re-derive required stops from 175's required-room list and from the 183 segment exporter (BFS from r100 over used doors, excluding r332). |
| `keysReachableBeforeLockedDoors` | Keep as a validator, re-expressed on the destination map and the 183 segments. |
| `ItemShuffle` route sets (`beforeGate`, `pathTo`, `beforePuzzle`) | Replace with the exported segment lists and PC's 260/282 accessible-room rules. With doors on the only room rule is the `beforeGate`/`beforePuzzle` accessible set (2026-12-27, no per-key room lists); every obtainable source in those rooms is a candidate. `villagePath`/`mainCorridors` are no longer used by `ItemShuffle`. |
| `sameStageOnly` | CE4-only option, kept as a generator constraint (room picks restricted by stage). |
| `RouteHarness` | Rewrite around the new invariants: the PC fixtures below, the shipped-sample facts (16 unlinkable events, 13 untouched rooms, 70 two-way pairs) and the CE4 safety checks. |

## Staged plan and exit criteria

1. **State model + PC primitives. Done 2026-12-24.** `DoorState.java` builds one door
   object per `DoorCatalog.PAIRS` socket with per-room ordered available/used/blocked
   lists and a vanilla-initialised destination map. `selectEligibleDoor` is PC 165
   (exclude by door object, one-way allowlist only when one-way + record present, empty
   list = no door and **no RNG draw**, one candidate still calls `Next(1)`);
   `createTwoWayLink` is PC 173 (both Return gates, `r332:0` source-only bypass, no
   availability mutation). `DoorParity.NO_RETURN` holds the nine US sockets derived from
   the PC 16-event evidence; `pcSource` excludes reserved key draws while `pcCleanupSource`
   and `DoorState.pathLinkAllowed` / `cleanupLinkAllowed` carry the three-case rule (stage 3
   later found that PC 174/176 call the restriction dictionaries directly and do not exclude
   reserved key doors from their draws; these helpers stay for the legacy model only).
   Verified by `port/tests/DoorStateHarness.java` (doc A/B/C fixture; empty source vs empty
   destination; one-element `Next(1)`; reserved-key/source-source sample pairs; Return gate
   and bypass; bookkeeping) and `port/tests/test_door_state_sources.py`.
2. **Required pass + dependent cleanup. Done 2026-12-24.** `DoorState.applyDependencyCleanup`
   is PC 164 (`required in M∪R AND dependent not in M`, exact two-part identifier parse with
   the prefix ignored, remove one matching available door, then `MainPathOnlyRooms` keep main /
   skip unknown / spare reserved / `AvailableDoors.Clear()` otherwise, no link or disc edit).
   `DoorState.createMandatoryStraightPaths` is PC 175: leading-room draw, Key Item Required
   guard, destination skip without branch increment, reserved-door draw, empty segment pool
   direct link (destination first available door, no random draw), segment branch range
   `Next(max(1,max/5), max(maxLow,max/4)+1)`, eligible start filter, one-way restriction
   entry/exit draws, auxiliary door `SelectEligibleDoor(destination=true, exclude final door)`,
   final link to the destination's first available door, and the non-rolling-back abandon
   branches (no start / no auxiliary / no final door). Verified by stage-2 fixtures in
   `port/tests/DoorStateHarness.java` (including the 164 reserved A / reserved B versus
   B-on-main discriminating case) and `port/tests/test_door_state_sources.py`.
3. **Main path (174) and secondary paths + cleanup (176). Done 2026-12-24.**
   `DoorState.createShuffledPath` is PC 174: eligible pool roll (`min(MainPathLength, count)`),
   up to two critical key-source rooms protected, multi-door anchor swap (r204/r306/r211),
   end room from {r11f,r212} or {r210} when r201 is protected, per-room restriction filters,
   `availablePathRooms.RemoveAt(destIndex)` on a rejected destination while the selectable
   copy is never mutated, anchor recovery, the non-rolling-back break/return branches,
   dependency pool quarantine, required-room append (random order, no source candidate
   returns from the method), final link to the chosen end room with remaining terminus doors
   moved to used, the inert hardcoded-path branches and `ApplyDependencyCleanup`.
   `DoorState.createSecondaryPaths` is PC 176: static `_roomDependencies` and
   `GuaranteedEndRoomIds` tables (187), dependency door blocking, single-door terminus pool,
   the SecondaryShuffleRestrictions and OneWayRoomRestrictions passes on the live lists,
   protected-room reserved pool, the 175 call with by-reference lists copied back, the actual
   187 initializer (`GuaranteedEndRoomIds={r10d}`; `r210` added when `r201` has zero used
   doors, `r221` when `r220` does), branch budget `min(MaxStraightPaths - (2 or 1),
   min(sources, termini))`, the always-single-door terminus pick (the 0CEB–0F27 closing-loop
   block is unreachable because its flag is initialised to zero and never written), segment
   intermediates, priority cleanup link, `allowMoreLoops` single-door cleanup count, and
   the final pair loop with the single-leftover self-link. Exit fixtures in
   `port/tests/DoorStateHarness.java` cover the 174 path roll + final link, branch budget
   counts (`false`/`true` assignment and terminus cap), empty terminus list, four-door
   pair + one leftover pair/self-link, one-door remainder, and the source↔source reserved
   key cleanup pair; `port/tests/test_door_state_sources.py` guards the tables and source
   contracts.
4. **Bridge, CE4 gate and segment export. Partly done 2026-12-24; generator not switched.**
   `PcDoorRoute.java` converts a finished `DoorState` destination map into the campaign
   `Deal` (changed two-way links; the untouched partner of a half-drawn vanilla pair as a
   one-way `VanillaEdge`; untouched catalog pairs; a leftover self-link; a one-way `r332:0`
   bypass is refused because Deal and `doors.txt` only write two-way ends). `validate` is the
   CE4 gate: socket coverage, the PC link rule (reserved key doors legal, ignored-source and
   no-return sockets refused, path draw or source↔source cleanup pairing),
   `DoorParity.TRANSITIONS` as fixed edges, the lost-room proof, r100 reachability, the key
   inventory walk, then `deal.proven = true`. `segmentTargets()` reproduces PC 182
   (KeyItemRequiredSourceDoors rooms + r112/r40e/r20e minus r30d/r31b/r31c = the 11 shipped
   `PathSegments` files); `segmentTo`/`exportSegments` give the r100 first-discovery BFS that
   skips r332 and an empty list for an unreachable target. `DoorState.fromCatalogPool` builds
   the 82-room PC-row working state with the 36 outside-pool seam sockets quarantined.
   `DoorShuffle.buildAdj/addEdge/buildDirected/reachableFrom/keysReachableBeforeLockedDoors`
   are package-private so both gates share one proof.
   **Not wired, with the measurement that stopped the switch:** over the raw US pool (174
   `mainPathLength = -1`, 176 four straight paths) 20 seeds lost on average 85.5 of 103 rooms;
   the gate refused 8 of 10 seeds and the 2 accepted deals were near-no-op (1 changed pair).
   PC's own sample loses 24 rooms and PC never checks reachability, so a faithful switch needs
   a US-specific pool/hold design (sewer pin, r31a/b wing, key-door rooms, transitions) before
   it can replace the legacy Campaign. Legacy `Campaign`, `DoorParity.checkLinks` and the
   32-attempt retry loop stay; `port/tests/test_pc_route_sources.py` guards that
   `DoorShuffle` does not reference `PcDoorRoute` yet. Resume notes:
   `docs/superpowers/handoffs/2026-12-24-route-generator-stage5-handoff.md`.

   **Shared safety inspector and disc return records (2026-12-25).** The stage-4 gate moved
   into `DoorProof.java`, and it is now the one inspector both planners call:
   `PcDoorRoute.validate` delegates to it and the legacy `Campaign` calls
   `DoorProof.validate(deal)` instead of its own copy of the graph proof (lost-room loop, r100
   walk, key inventory walk). `DoorProof` holds the PC link rule, the socket coverage
   (a 176 self-link counts once), the `DoorParity.TRANSITIONS` fixed edges, the segment
   anchors (`segmentTargets`, which `PcDoorRoute.segmentTargets` now delegates back to), and
   only requires segment targets that actually have a US door socket (r40e has none). The
   legacy planner keeps only its route-specific story-order checks. The US disc door records
   were extracted (`.harness/analysis/gc_door_returns.py`, 265 records from 115 rooms) and
   checked in as `port/tests/gc_door_returns.json` with `test_door_returns_sources.py`;
   three `DoorCatalog` arrival payloads were corrected from the disc (see the return-record
   note above). Behaviour unchanged: `PcRouteHarness`, `DoorStateHarness`, `RouteHarness`,
   `CampaignStress` 120 seeds per mode (100 distinct tables), `check_true_fixes` 106/106 rooms
   and the focused 13-set checks pass. Still not wired and not CI-built.
5. **Item side switch.** Done 2026-12-27 for the any-source half: with doors on the only
   room rule is the key's `beforeGate`/`beforePuzzle` accessible set (no per-key room lists
   or use-room pins) and every obtainable record in those rooms is a candidate
   (`keyPickups`/`keyContainers` from `.harness/analysis/gen_key_sources.py`, plus vetted
   safe slots and enemy slots from any accessible room when the enemy-key option is on; a
   deadlocked draw is re-drawn with a salted seed until `canCollect` accepts). `ItemShuffle`
   no longer reads `villagePath`/`mainCorridors`. See "Stage 5 wired" below for the PC-route
   lock model and the route redraw. Still open: consume PC 260/269/282 main-path prefix sets
   instead of CE4's `beforeGate`/`pathTo`/`beforePuzzle` sets; doors-off target lists follow
   the PC lists.
6. **Test rewrite, 13-check set, CI build, phone test.** Harnesses and source tests are
   rewritten; CI build and phone test are tracked in the stage-5 handoff.

## Anchor shuffle implemented (`3e2f3259d`, 2026-12-25)

The owner chose the third anchor definition — **all 15 fixed one-way transitions shuffle their
landing among themselves, the `SceAtExecRoomJump` script jumps included**, and each source keeps
its own chapter trigger. Implemented in the active `Campaign` planner (not the PC pipeline):

- **`DoorAnchors.java`** is the anchor table, in `DoorParity.TRANSITIONS` order (test-enforced).
  Each row holds the source room, source door area (`-1` = script-jump-only anchor), the vanilla
  `SceAtExecRoomJump` target (`jumpTarget`, 0 = none), the destination room, arrival part, point
  and angle. The 11 door anchors use the US disc door records; the 4 jump anchors use the room
  code constants (`r221 -> r22B` (0,0,0), `r30B -> r310` (-6200,0,-26100), `r30A -> r316`
  (12717,2000,7351, ang 1.466), `r316 -> r30A` (0,0,0)). `r225 -> r226` is both a chapter-end
  door (`r225:1`) and the `SceElevator_r225` jump to `d->roomNo = 0x226`; both follow the anchor.
- **`DoorShuffle.Campaign.build()`** draws a destination permutation per deal (own RNG salt 804)
  and redraws it (max 32) until `DoorProof.validate` accepts the graph; a source may never land
  back in its own room (`DoorAnchors.selfLanding`). Same-stage mode permutes only within each
  vanilla destination stage (village 3 / castle 5 / island 7 anchors). `Deal.anchorDest` carries
  the permutation (`null` = vanilla transitions, as PC-pipeline deals).
- **`DoorProof.validate`** adds the dealt edge `source -> DoorAnchors.ALL[anchorDest[i]].dstRoom`
  to the directed graph (the vanilla reference graph keeps `TRANSITIONS` both ways) and rejects a
  broken permutation or table order.
- **Chapter trigger stays on the source.** `SceSetChapterEnd(chapter, door_at_no)` stays in the
  source room script, so the chapter screen, `pG->chapter` and the room flags stay the source's
  own: the chapter number never moves, only the landing does.
- **`doors.txt` anchor rows.** Changed door-record anchors write ordinary rows
  (`src_room area dst_stage dst_room part x y z ang_y`); changed script-jump anchors write a row
  with area `ff` (disc door areas reach 0x21). Unchanged anchors write nothing.
- **Native patch 0320** (`src/game/sce_at.cpp`, `src/game/sce_com.cpp`,
  `port/whole/runtime/randomizer_doors.cpp`): `SceAtExecRoomJump` consults
  `re4_randomizer_jump_override()` (source room + `ff` row) before building the door record;
  `SceChapterEnd`'s direct door payload read (chapter save snapshot and player position before
  the prompt) goes through `re4_randomizer_door_override()` so the chapter save records the dealt
  landing; `sceAtFunc_door` already goes through the same override (patch 0287).
- **Tests**: `test_door_returns_sources.py` (anchor table order, disc payloads, jump constants;
  9 tests), `RouteHarness.checkSavedDoors` (anchor rows) and `testAnchorShuffle` (permutation,
  no self-landing, same-stage buckets, variety, determinism), `check_true_fixes.py` (106/106
  rooms with jump overrides).

Checks run at `3e2f3259d` (2026-12-25): `check_ui_java`, `RouteHarness` (both modes),
`CampaignStress` 200 seeds per mode (0 refusals), `DoorStateHarness`, `PcRouteHarness`,
`test_door_returns_sources` (9), `test_pc_route_sources` (10), `test_door_state_sources` (10),
`check_true_fixes` (106/106 rooms), `check_current_mode_audit`, `check_reliability_ui`,
`check_reliability_native`, `check_loot_options`, `check_briefcase_pools`,
`check_merchant_parity`, `check_merchant_save_signal`, `check_merchant_resale_once`,
`check_experimental_motion`, `check_weapon_motion_randomizer`, `test_weapon_motion_sources`,
`check_path_case` (4817 paths) and the full `whole_prepare.py` patch chain. Not phone-tested.
CI run `51796163332` green (path case, ARM32+ARM64 native, APK assembly, upload).

## Filtered US pool first cut (2026-12-26, code only, planner still not switched)

Owner decision (2026-12-25): use the PC 174/175/176 pipeline with a **CE4-filtered US room
pool** that keeps the CE4 holds, then wire it, then update the seed/spoiler log. This first
cut builds the pool side.

**Two blockers found and fixed before any filtering:**

1. **`r21A` crosswalk bug.** `DoorParity.ONEWAY` carried PC event 14 (`EligibleSourceEvents`)
   as a US area; the US room has only `r21a:0` and `r21a:1` (`r21a:1 -> r21b:0`), and PC's
   event 14 is a duplicate `Return/r21a_14_return.txt` of the same door. The 174 walk filters
   a room's exit sockets through `oneWaySourceAreas`, so every walk entering `r21a` found no
   exit and dead-ended: **56 of 60 seeds stopped there** (main path 2-8 rooms). The row is
   now `{0x21A, 0, -1, 1}`. `port/tests/test_door_parity_areas.py` pins the whole US area
   crosswalk (REGULAR/SINGLE/ONEWAY/US_SINGLE against the `DoorCatalog` sockets, with the
   known PC-only events listed).
2. **Quarantined seams.** `DoorState.fromCatalogPool` blocks every socket whose partner room
   is outside the pool, so the 21 catalog rooms outside the 82-room PC-row list (`r10f`,
   `r117`, `r11b`, `r30c` …) turned into one-door dead ends. The filtered state is built from
   the full 103-room catalog instead (`DoorState.fromCatalog(true)`), with no quarantined
   seams; holds are applied explicitly.

**The filtered pool (`PcDoorRoute.filteredState()`, `holdPair`)**

- Full catalog state (103 rooms, 206 sockets), `DoorState.usSingles` mode.
- `DoorParity.US_SINGLE` (12 rows): catalog leaf rooms missing from PC `SingleDoorRooms`
  (`r10b`, `r222`, `r227`, `r22a`, `r300`, `r30a`, `r30f`, `r310`, `r315`, `r318`, `r31a`) plus
  `r331`, which has one usable socket once the Saddler bypass pair is held. Only the filtered
  state reads these rows (`singleAreaFor`), the legacy Campaign roles never do.
- Held vanilla pairs (both ends blocked): every PC ignored-source and no-return socket that
  exists as a US socket, and the Saddler bypass pair `r332:0` / `r331:1` (PC's
  `CreateTwoWayLink` return bypass writes only the source side there, which the two-way Deal
  and `doors.txt` writer cannot express yet).
- In filtered mode `DoorParity.isSecondary` is ignored so `r214` and `r327`
  (`SecondaryOnlyOneWayRooms`) draw as ordinary one-way rooms — otherwise the model never
  covers them.
- **r112 and r10e are not single-door in the filtered pool** (`DoorParity.filteredSingleArea`,
  owner-confirmed 2026-12-26, see below). `r112` draws as an ordinary two-door corridor
  (`r112:0 <-> r111:25`, `r112:1 <-> r118:3`). `r10e` draws its two real doorways: the state
  holds the night quarry socket `r10e:1` out of the draw (`markBlocked`), so the generator
  links only `r10e:0` (quarry) and `r10e:2` (lake). When `r10e:0` moves, `PcDoorRoute.toDeal`
  adds a `DoorShuffle.Mirror` row that writes `r10e:1` to the same destination (the same
  physical quarry door day and night, no second link end); a vanilla `r10e:0` leaves both
  quarry sockets on disc. `DoorParity.listedFor(room, filtered)` treats both rooms as
  unlisted, so every US socket of theirs is a legal source and destination (the filtered
  overloads `pcSource`/`pcCleanupSource`/`pcDestination(room, area, filtered)`; the two-arg
  methods keep the unfiltered PC/legacy behaviour).
- **CE4 filtered-pool closure (`DoorState.closeOrphans`, `usSingles` only).** PC 176 leaves
  rooms unattached whenever its branch and cleanup draws run out (PC's shipped sample loses
  24 rooms), and `DoorProof` needs every US room on one strongly connected door graph (all
  103 rooms reachable from r100 and able to reach it, through links, intact vanilla pairs,
  blocked partner ends, mirror rows and the scripted transitions). After the PC 174/175/176
  passes, the closure finds every room not in that component and links one of its still
  available sockets (destination area first, then source area) two-way to a still available
  socket of a connected room, using only the PC link rule (source <-> destination, or
  source <-> source for 176's leftover pairing; ignored-source and no-return sockets never
  used). Each candidate is simulated: it is kept only when no connected room loses its
  connection and the component grows (otherwise the destination map is restored). It only
  spends leftover doors — PC's own draws are unchanged — and covers leaf termini, one-way
  rooms the 174/176 passes skipped (e.g. `r101`, `r118`, `r214`), the two protected
  key-source rooms and any anchor swap-out.
- **Measured** (`.harness/analysis/PcFilterExp.java`, 174 `mainPathLength=-1`, 176 four
  straight paths): 30 seeds before the fix: gate **0/30**; after: **30/30** accepted,
  **196/200** over 200 seeds (**98 %**). Same rate at 176 one, two and ten straight paths
  (98/100, 98/100, 98/100). The 174 walk covers **65-75 rooms** on the path (72.4 average of
  76 eligible rooms), changes **~94 pairs** on average, and the closure adds **~6 links** per
  seed.
  The only remaining refusals (4 of 200) are PC's own unfiltered source draws — 174 anchor
  recovery (`local 0x28 = current room's available doors`) and the 174 final-link source
  (`RegularRoomRestrictions` only, so a one-way final room can hand out an excluded socket
  such as `r101:1`, `r220:0`). The CE4 gate keeps rejecting those pairs ("Not a PC door
  pair"); the 32-attempt retry loop simply draws another attempt. Acceptance is high enough
  for that loop.

**Why r10e and r112 are not really single-door (2026-12-26 follow-up, owner-confirmed)**

- **r10e (lake save/merchant shack).** US sockets: `r10e:0 <-> r109:3` (Quarry day),
  `r10e:1 <-> r119:6` (Quarry night), `r10e:2 <-> r10c:2` (lake / post-Del-Lago side).
  r109 and r119 are the day and night versions of the same quarry room, so sockets 0 and 1
  are the same physical quarry doorway seen twice: the room has **two real access points**
  (quarry door any time + lake/boat door), not three. PC's room file has the same three door
  events; PC's `SingleDoorRestrictions` row `r10e:[0]` only restricts its generator to event
  0 (turning the room into a leaf off the quarry side). The row is a PC rule, not a US room
  fact.
- **r112 (Underground Tunnel, night).** US sockets: `r112:0 <-> r111:25` (night village) and
  `r112:1 <-> r118:3` (church) — a normal two-way corridor, same as PC's default template
  `AllFiles/r112_015.txt`. The `SingleDoorRestrictions` entry `r112:[1]` matches the staged
  `AllFiles/Extra/r112/r112_015_single_door.txt` template (Assignment Leon on + Saddler off;
  also the template PC's shipped ShuffledRooms sample uses): its event 0 destination is stage
  1 room 0x12 = r112 itself (arrival point is r102's), i.e. the night-village door is
  rewritten into a self-loop, leaving only event 1 (church) usable. The other staged template
  `AllFiles/Extra/r112/r112_015_to_Saddler.txt` sends event 0 to r332 (Saddler arena)
  instead. So "single door" is a PC template choice, not the US disc layout.
- Consequence for the US filtered pool: **drop the single-door class for r112** (it should
  draw as an ordinary two-door corridor: church <-> night village) and **model r10e as its
  two real doorways** (quarry day/night sockets + lake socket) instead of copying the PC
  restriction row. Do not "add sockets": the US catalog already has them.
- **Done 2026-12-27** (code-only, not wired): `filteredSingleArea`/`listedFor` in
  `DoorParity`, the `r10e:1` shadow hold plus the quarry mirror row in `PcDoorRoute`,
  `DoorShuffle.Mirror` + `Deal.filteredPool`, `DoorProof` mirror coverage, and the
  `DoorState.closeOrphans` closure. See "The filtered pool" above.

**Stage 5 wired (2026-12-27, commit `475f34bae`; CI run 52100989664 green, artifact
`CubeEvil4-core-debug-apk` id 17972926959, 26,244,929 bytes; not phone-tested):**

- **`DoorShuffle.generate` now runs the PC Build B route generator** unless Same-Stage Doors
  Only is on: `generatePc` calls `PcDoorRoute.attemptFiltered(attemptSeed, minimumRooms,
  straightPaths)` (filtered US pool, PC 174 -> 176), draws the anchor permutation
  (`DoorAnchors.draw`, own salt 804) and redraws it up to 32 times until `DoorProof.validate`
  accepts; `DoorShuffle.generate` keeps a 32-attempt outer loop with the salted attempt seed
  `seed + attempt*0x9E3779B1` and returns the same refused `Deal` (proven=false, `failure`)
  after 32 refusals. The `sameStageOnly` option keeps the legacy `Campaign` planner (the PC
  pipeline has no stage restriction of its own); the legacy planner's story-order checks only
  run there.
- **Option mapping (PC 360).** `PcDoorRoute.attemptFiltered`: eligible count
  `DoorState.eligiblePathRoomCount()` (the 174 pool size, 76 in the filtered state); Room
  target 0 = Auto draws `3 + randBound(seed, 801, eligible/2 - 3)` (`Next(3, N/2)`), otherwise
  `min(roomTarget, eligible)`; Path limit 0 = Auto is `length/3 + 1`, otherwise the given
  limit; branches are `min(length, cap)` and at least 1 (`SetMaxStraightPaths`); the door RNG
  seed is `randBound(seed, 802, 1e8)` (the legacy Campaign salts). The launcher cycles Room
  target 0, 7..25 (PC's numeric range) and Path limit 0..10; 1 skips side branches.
- **Story-sequence hold.** The legacy fixed-spine checks (`hasMandatorySegments`, village/
  castle visit order, gallery/grail/bridge/emergency/card/locked-room approaches, main
  corridor and mandatory room order) are retired for the PC route: they failed on 98/98
  filtered PC deals by design. The PC route is proven by `DoorProof.validate` (PC link rule,
  socket coverage, every room strongly connected through links, blocked vanilla ends, the
  r10e mirror and the anchor-shuffled transitions, the r100 walk, the key inventory walk and
  the PC 182 segment targets), PC 175's required-room links and the 176 branch/cleanup/
  closure passes. `RouteHarness` asserts the PC 182/183 segment export reaches every target
  that has a US socket and `pathTo` reaches every catalog room except the avoided r332.
- **Item-side lock model (`Deal.closure`).** A door lock lives on the keyed socket's own room
  event, so only the direction leaving that socket waits for its key; the other end of the
  same physical link stays walkable. `canReachRewards` uses that per-socket model and, for
  PC-route deals, the fixed transitions (landing on the shuffled anchors). `beforeGate` on a
  PC deal returns every room reachable from r100 with the gate link shut (the legacy planner
  keeps its gate-room guard), and the Village event block only requires the use rooms
  (r11D/r10F) to be reachable on a PC route instead of the legacy r10F-before-r11F spine.
- **Route-level redraw for the item proof.** After 32 salted key draws a route whose key
  placement still cannot pass `canCollect` raises `ItemShuffle.RouteDeadlock` instead of
  refusing the seed; `EnemyShuffle.dealRooms` redraws the door + item deal with the next
  salted attempt seed (32 attempts, deterministic from the user seed). With the item
  randomizer off, the deal must pass `ItemShuffle.vanillaSolvable(route)` (the closure over
  the 12 vanilla key rooms and the 16 fixed reward rooms). Measured on the first route draw:
  ~95 % of PC deals accept a key placement on the first item draw; ~3-5 % are placement-trapped
  or fixed-chain deadlocked and are recovered by the route redraw; 0 refusals in 150 full
  deals per mode (`CampaignStress`).
- **doors.txt size.** PC deals rewrite ~35-100 pairs -> up to 220 rows + 1 mirror + 16 anchor
  rows; measured maximum 216 rows over 2,200 deals, absolute bound 237 < the native reader's
  `kMaxDoors = 256` (`randomizer_doors.cpp`), asserted in `RouteHarness.checkSavedDoors`
  together with the row/mirror/anchor counts.
- **Test rewrite.** `RouteHarness.checkSavedDoors` counts mirror rows and the native cap;
  `RouteHarness` has a PC-route section (6 option sets x 10 seeds, flags, anchor table,
  `secondaryBranchCount == 0` at Path limit 1, saved doors, PC 182 segments, `pathTo` over
  every room, 12-key accessible-set placement, `RouteDeadlock` redraw recovery) and the
  legacy campaign checks now run for Same-Stage only; `testCampaignVariety`, `testOpeningDoor`
  and a few legacy branch-length assertions were brought in line with the two planners.
  `test_pc_route_sources.py` asserts the wiring, the option mapping and the lock model instead
  of "not wired yet".

**Still open:** phone test of the new planner; CE4's item placement still uses the
`beforeGate`/`beforePuzzle` sets instead of PC 260/269/282 main-path prefix lists; PC's
enemy-key entry pipeline; doors-off method 260 target lists; the same-stage legacy planner
remains the old `Campaign`.

## Non-goals

- Seed-for-seed parity with the PC randomizer: US GameCube room data differs (area
  numbering, missing doors, the `r215` template), so only the algorithm is ported.
- PC's silence on reachability: CE4 keeps its refusal proof as an extra gate.
