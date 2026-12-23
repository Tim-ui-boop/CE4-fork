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
- **Eligibility**: `DoorParity.pcSource` / `pcDestination` (already PC's
  `EligibleSourceEvents` / `EligibleDestinationEvents`, including `KEY_LOCKED` and
  `IGNORED_SOURCE`), with the unlisted US seam rooms kept open as today.
- **Return gate**: a door event is only linkable when `Return/rXXX_N_return.txt` exists for
  it (16 of 203 PC pool events have none; see the
  [sample evidence](pc-build-b-shuffled-sample-evidence.md)). The US counterpart is the
  existing pin/transition list plus an explicit no-return socket table.
- **Reserved sources** (`KEY_LOCKED`): excluded from random source draws, but linkable as
  destinations and in cleanup - the shipped sample links 6 of its 11 events.
- **Cleanup pairing**: 176 pairs leftover *source* doors with each other without a
  destination allowlist (2 of 70 sample pairs are source↔source). Link eligibility
  therefore has three cases: path draw (source→destination), reserved exclusion, cleanup.
- **Polish**: pool rooms may stay unused (13 of 80 sample rooms had no rewired door); the
  generator must not force every drawable room into a deal, matching `AllUsedRoomList`.
- **Fixed edges**: `DoorParity.TRANSITIONS` (script jumps and one-way door records) are
  never rewritten and are added to the validator graph only.
- **Quarantine** (`MainPathOnlyRooms`, dependency cleanup) moves doors from `available`
  to `blocked`; it does not delete the door or write a link.

## What happens to each existing gate

| Gate today | Decision |
| --- | --- |
| `DoorParity` tables, `checkLinks` pair rule, `KEY_LOCKED`, `PINNED` | Tables and `PINNED` stay. `checkLinks` is replaced by the three-case link rule above (the sample shows reserved key doors and source↔source cleanup pairs are legal, which today's blanket `KEY_LOCKED` refusal forbids). |
| `Campaign.eligible` (source/destination filter in `pick`) | Keep, folded into `SelectEligibleDoor` (165) semantics. |
| Deal proof: vanilla component vs dealt graph over `links` + `vanillaEdges` | Rewrite on the destination map (used links + untouched vanilla destinations + transitions). Keep strict: every room in the r100 component must still reach it (PC checks nothing; CE4 keeps this for phone playability). |
| Blocked-partner `VanillaEdge` model | Mostly retired: 176 cleanup relinks leftovers two-way (and self-links a lone leftover). A door still "blocked" by quarantine keeps its vanilla destination. The proof must handle a self-link without trapping the player. |
| `hasMandatorySegments`, `pathTo(...).contains(...)`, `beforeGate`, `beforePuzzle` | Retire for routing. Re-derive required stops from 175's required-room list and from the 183 segment exporter (BFS from r100 over used doors, excluding r332). |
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
   and `DoorState.pathLinkAllowed` / `cleanupLinkAllowed` carry the three-case rule.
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
3. **Main path (174) and secondary paths + cleanup (176).** Pool rolls, anchor recovery,
   `GuaranteedEndRoomIds` (r201/r210/r221 when used doors < 15), branch budget
   `min(MaxStraightPaths - (2 or 1), min(sources, termini))`, restriction passes that
   mutate the live pools, single-door fallback, leftover pairing and the self-link.
   Exit: fixtures for budget counts, empty terminus list, four-door pair + final leftover
   pair/self-link, one-door remainder.
4. **New validator.** Destination-map reachability, key walk, transitions, 183 segment
   export. Deals that break CE4 safety are refused and retried (same refusal contract as
   today); PC's own "do not roll back earlier links" semantics stay inside one attempt.
5. **Item side switch.** `ItemShuffle` consumes exported segments and PC 260/269/282
   accessible sets; doors-off target lists follow the PC lists.
6. **Test rewrite, 13-check set, CI build, phone test.**

## Non-goals

- Seed-for-seed parity with the PC randomizer: US GameCube room data differs (area
  numbering, missing doors, the `r215` template), so only the algorithm is ported.
- PC's silence on reachability: CE4 keeps its refusal proof as an extra gate.
