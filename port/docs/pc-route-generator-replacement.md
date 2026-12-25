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
| `ItemShuffle` route sets (`beforeGate`, `pathTo`, `beforePuzzle`, `mainCorridors`) | Replace with the exported segment lists and PC's 260/282 accessible-room rules. |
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
5. **Item side switch.** `ItemShuffle` consumes exported segments
   (`PcDoorRoute.exportSegments`) and PC 260/269/282 accessible sets; doors-off target lists
   follow the PC lists.
6. **Test rewrite, 13-check set, CI build, phone test.**

## Open owner decision after `599ea6852` (2026-12-25): shuffle the anchors too

The owner asked to randomize the fixed anchors among themselves, not only the corridor
stretches between them. Of the 15 `DoorParity.TRANSITIONS` rows, **11 are real one-way door
records** with disc-verified arrival payloads (`r106:3`, `r108:0`, `r10b:6`, `r215:2`,
`r225:1`, `r226:1`, `r22a:1`, `r22b:0`, `r30f:0`, `r312:0`, `r312:1`) and **4 are
`SceAtExecRoomJump` script jumps** with no door record (`r221->r22b`, `r30b->r310`,
`r30a<->r316`) that need a native hook to redirect. A chapter end carries
`SceSetChapterEnd(chapter, door_at_no)` and writes `pG->chapter` from `m_chapter_no` in
`SceChapterEnd()` (sce_com.cpp ~700), so swapping chapter exits across chapters is unsafe;
same-chapter / same-component groups are the safe class to try first (the island truck-block
group is the obvious pilot). Nothing is wired or scheduled until the owner picks the anchor
definition (same-chapter groups, all door anchors, or also script jumps). Resume notes:
`docs/superpowers/handoffs/2026-12-25-anchor-shuffle-handoff.md`.

## Non-goals

- Seed-for-seed parity with the PC randomizer: US GameCube room data differs (area
  numbering, missing doors, the `r215` template), so only the algorithm is ported.
- PC's silence on reachability: CE4 keeps its refusal proof as an extra gate.
