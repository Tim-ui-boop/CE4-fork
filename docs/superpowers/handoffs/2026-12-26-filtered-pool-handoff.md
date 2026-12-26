# Handoff: filtered US pool first cut + seed log settings (code only, planner not switched)

Date: 2026-12-26. Branch `true-randomizer`. Code commit `6f59af027` (+ docs `98bde6966`),
built by [CI run 51850382002](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51850382002),
artifact `CubeEvil4-core-debug-apk` (id `17873644978`, 26,235,358 bytes, expires 2027-01-01).
The commits are code-only: the active planner is still the legacy `Campaign` (with the anchor
shuffle from `3e2f3259d`), and the build is not phone-tested.

## What landed

1. **`r21A` area crosswalk fix** (`DoorParity.ONEWAY`): PC event 14 replaced by US area 1.
   `Return/r21a_14_return.txt` is a duplicate of `r21a:1 -> r21b:0`, the US room only has
   areas 0 and 1, and the 174 walk filtered `r21a`'s exits through `[14]` so every walk
   entering `r21a` dead-ended (56 of 60 seeds; main path 2-8 rooms). After the fix the walk
   covers 68-73 rooms.
2. **`DoorParity.US_SINGLE`** (12 rows) + `DoorParity.usSingleArea` / `isUsSingle`:
   catalog leaf rooms missing from PC `SingleDoorRooms` plus `r331`.
3. **`DoorState` filtered mode** (`usSingles`): `fromCatalog(boolean)`, US single-door rows
   become termini, `SecondaryOnlyOneWayRooms` (`r214`, `r327`) draw as ordinary one-way
   rooms, `singleAreaFor` chooses PC vs US single rows.
4. **`PcDoorRoute.filteredState()` / `holdPair()`**: full 103-room catalog state, no
   quarantined seams, ignored-source/no-return pairs and the Saddler bypass pair
   `r332:0`/`r331:1` held vanilla on both ends.
5. **Tests**: `port/tests/test_door_parity_areas.py` (7 tests: US area crosswalk of
   REGULAR/SINGLE/ONEWAY/US_SINGLE against DoorCatalog, the r21A fix, leaf coverage) and
   `PcRouteHarness.testFilteredPool` (state invariants, held sockets, US rows, 174 walk
   >= 68 rooms, no dead end, `toDeal` works). `test_door_state_sources.py` marker updated.
6. **Seed log settings completeness** (`EnemyShuffle.writeConfigAndSeedLog` now gets the
   dealt `ratios`): HP range, Plaga/Shield HP multipliers, Egg Surprise, Bouncy Grenades +
   fuse, Experimental Motion + knife, weapon deal switches, "Enemies drop key items", door
   options (on/off, same-stage, room target, path limit), enemy pool with 1-in-N ratios and
   the off count.

## Measurements (30 seeds, 174 mainPathLength=-1, 176 four straight paths)

- Walk 68-73 rooms, 87 changed pairs on average, `toDeal` succeeds.
- CE4 gate: ok=0/30, all `Lost room`. Uncovered rooms: `r10e`/`r112` (29/30 each),
  ~5 leaf termini per seed (176 single-door cleanup budget `min(cleanupPool, termini)`
  covers ~14 of ~20), occasional 174 swap-out (`r101`), anchor-recovery/skipped rooms.

## r10e / r112: the PC single-door rows do not match the US disc (owner-confirmed)

- **r10e (lake save/merchant shack)**: US sockets `r10e:0 <-> r109:3` (Quarry day),
  `r10e:1 <-> r119:6` (Quarry night) and `r10e:2 <-> r10c:2` (lake / post-Del-Lago side).
  r109/r119 are the day/night versions of the same quarry room, so 0 and 1 are the same
  physical quarry doorway seen twice: **two real access points** (quarry door any time,
  lake/boat door), not three. PC's room file has the same three door events; its
  `SingleDoorRestrictions` row `r10e:[0]` is only a rule restricting the generator to event
  0.
- **r112 (Underground Tunnel, night)**: US sockets `r112:0 <-> r111:25` (night village) and
  `r112:1 <-> r118:3` (church) — a normal two-way corridor (same as PC's default
  `AllFiles/r112_015.txt`). PC's `SingleDoorRestrictions` entry `{r112:1}` matches the
  staged `AllFiles/Extra/r112/r112_015_single_door.txt` (Assignment Leon on + Saddler off;
  the template in PC's shipped sample), which rewrites event 0 into a self-loop to r112
  (stage 1 room 0x12) so only the church door stays usable; `r112_015_to_Saddler.txt` sends
  event 0 to r332 instead.
- Consequence: drop the single-door class for `r112` (draw it as a normal through-room) and
  model `r10e` as its two real doorways — do not "add sockets".

## Next steps

1. Fix the `r112` single-door row (normal two-door corridor) and the `r10e` class (two real
   doorways: quarry day/night sockets + lake socket) in the filtered pool; cover all leaf
   termini (176 cleanup budget); re-attach the 174 `multiDoorAnchors` swap-out room;
   re-measure gate acceptance over 30+ seeds (target: acceptance high enough for the
   32-attempt retry loop).
2. Decide the story-sequence hold and the stage-5 item side (`ItemShuffle` `beforeGate`/
   `pathTo`/`beforePuzzle` sets vs PC route segments) — a PC-style route has no legacy spine.
3. Wire `PcDoorRoute` (+ anchor shuffle) into `DoorShuffle.generate`, then rewrite
   `RouteHarness`/`CampaignStress` expectations, full 13-check set, CI build, phone test.

## Read first next time

- `port/docs/pc-route-generator-replacement.md` — "Filtered US pool first cut" section.
- `port/docs/unified-campaign.md` — current state and observed checks.
- `port/tests/test_door_parity_areas.py`, `PcRouteHarness.testFilteredPool`.
- Scratch measurement driver: `.harness/analysis/PcFilterExp.java` (not committed).
