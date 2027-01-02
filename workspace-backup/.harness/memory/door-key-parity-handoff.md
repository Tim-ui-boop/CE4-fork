# Door & key PC-parity handoff (updated 2026-12-24, after chat12)

## Start here next chat
Read `CE4-fork/port/docs/pc-route-generator-replacement.md` (stages 1-2 are marked done).
Both stages live in `DoorState.java` and are NOT wired into `DoorShuffle.Campaign` yet.
Implement **stage 3**: main path `CreateShuffledPath` (174) and secondary paths +
cleanup `CreateSecondaryPaths` (176): pool rolls, anchor recovery, `GuaranteedEndRoomIds`
(r201/r210/r221 when used doors < 15), branch budget
`min(MaxStraightPaths - (enableAssignmentLeon ? 2 : 1), min(sourceCount, terminusCount))`,
restriction passes that mutate live pools, exclusive terminus draw/forced cleanup, single-
door fallback, leftover pairing and the final self-link. Exit fixtures from the plan:
budget counts, empty terminus list, four-door pair + final leftover pair/self-link, one-door
remainder. Read `pc-build-b-door-selection.md` and `pc-build-b-secondary-paths.md` first.
The sample numbers are reproducible with `python3 .harness/analysis/pc_shuffled_sample.py`.

## State
- Active branch `true-randomizer`, pushed to origin, tree clean at `75e1f49a9`
  ("Add the PC mandatory path and dependency cleanup stages"). Previous new commit:
  `2e538052a` (stage 1 state model + primitives).
- Built code commit remains `4dbede3a0`; `ci/true-randomizer` stays on `4dbede3a0` until a
  new build is wanted. CI run `51388179018` succeeded with artifact
  `CubeEvil4-core-debug-apk` id `17686657508` (26,210,049 bytes, expires 2026-12-30).
  Not phone-tested yet. Earlier build: run 51091207877 / artifact 17560159202 (code `4b4ef82f9`).

## Stage 2 delivered (`75e1f49a9`)
- `DoorState.applyDependencyCleanup` = PC 164: gate
  `required in (main ∪ reserved) AND dependent not in main`; reserved dependent off-main
  does not keep the door; `doorIdToBlock` must split into exactly two `:` parts and the
  second part must parse as int (prefix ignored); removes one matching door from the
  required room's available list (not used/blocked, not all same-event doors); then walks
  `MainPathOnlyRooms` in order: main kept, unknown skipped, reserved-only spared, any other
  known room has `available.clear()` (pruned count). Returns `CleanupResult` counters.
- `DoorState.createMandatoryStraightPaths` = PC 175:
  - Options: `random`, `enableKeyItemRequired`, `assignmentLeon`, `mainPathLength`,
    `candidateRoomsLeadingToSaddler`, `eligibleSourceRooms` (arg2 from 176),
    `protectedSecondaryPathRooms`, `pathDoorPool` (arg3), `reservedSourceDoors` (arg4),
    `singleDoorRooms` (arg5), and `singleDoor` room flag (initialized from
    `DoorParity.isSingle(id)`; fixture may override).
  - Draws leading room first; guard skips if Key Item Required off or reserved pool empty.
  - Destinations: leading room plus r40e when assignmentLeon; otherwise r40e removed from
    single-door pool.
  - Reserved room ids = protectedSecondaryPathRooms + `{r113,r228,r30d,r31b,r31c,r316}`;
    local segment pool = rooms with >=2 available, 0 used, not single-door, not reserved.
  - Per destination: reserved empty stops all; destination missing/available empty skips
    without branch increment; draws one reserved final door and moves it to used; empty
    segment pool (min(pool, cap) < 1) takes destination's first available door and links
    direct (no candidate draw); otherwise branch count
    `lo=max(1,max/5), hi=max(lo,max/4)`, `lo + nextInt(hi+1-lo)`, start door selected from
    pathDoorPool whose owner is in `eligibleSourceRooms` and not protected; segment rooms
    pick entry/exit (one-way restricted by destination/source allowlists, entry excluded
    from exit), links previous->entry, moves room to used and removes it from segment pool;
    then `selectEligibleDoor(finalRoom, finalLinkDoor, destination=true)`, previous->aux
    link, destination first available final door -> final link; removes destination from
    single-door pool. Failure branches (no start / no aux / no final) increment
    `nextBranchNumber` and do not roll back earlier links. Result counters:
    `nextBranchNumber`, `destinationsSkipped`, `directLinks`, `completedBranches`,
    `abandonedNoStart`, `abandonedNoSegmentDoor`, `abandonedNoAuxDoor`,
    `abandonedNoFinalDoor`, `skippedOneWayWithoutRecord`, `segmentLinks`,
    `stoppedForNoReservedDoors`, `stoppedForKeyItemRequiredOff`.
- Legacy `DoorShuffle.Campaign` intentionally unchanged; current deals still use the old
  segment planner.

## Verified this chat (2026-12-24, commit `75e1f49a9`)
- `python3 .harness/analysis/check_ui_java.py` — clean compile including `DoorState.java`
- `javac ... DoorStateHarness.java && java ... DoorStateHarness` — all stage-1 and stage-2
  fixtures passed (164 discriminating case: reserved A + reserved dependent B removes A's
  door while MainPathOnly spares A; B on main prevents removal; malformed/duplicate
  identifiers; 175 direct link, no-start, no-aux, no-final, full success, destination skip,
  empty reserved pool, Key Item Required off)
- `python3 CE4-fork/port/tests/test_door_state_sources.py -v` — 7 tests OK
- `python3 CE4-fork/port/tools/check_path_case.py` — 4806 paths, no case clashes
- Not built into APK yet; no phone test for stages 1-2.

## Stage 1 recap (`2e538052a`)
- `DoorState` catalog-built state (available/used/blocked per room, vanilla destination map),
  `selectEligibleDoor` (165), `createTwoWayLink` (173), `noReturn` gate + r332:0 bypass,
  `drawSource` / `pathLinkAllowed` / `cleanupLinkAllowed` three-case rule.
- `DoorParity.NO_RETURN` = 9 US sockets from the 16 PC no-return events; reserved key doors
  excluded from random draw sources but cleanup-linkable.

## Remaining after stage 3
- Stage 4: destination-map validator (reachability, key walk, transitions, 183 segment
  export); keep CE4 refusal proof.
- Stage 5: item switch to exported segments and PC 260/269/282 accessible sets; doors-off lists.
- Stage 6: test rewrite, 13-check set, CI build, phone test.
- Phone test of current APK build (door/r312/truck block) still outstanding; ask for seed,
  enabled options, room, new-game/save state and exact symptom.

## Useful commands
- `python3 .harness/analysis/check_ui_java.py`; then
  `c=.harness/uijavac/classes && javac -cp "$c" -d "$c" CE4-fork/port/tests/DoorStateHarness.java CE4-fork/port/tests/RouteHarness.java CE4-fork/port/tests/CampaignStress.java`
  `java -Xmx384m -cp "$c" com.ast.re4decomp.DoorStateHarness`
  `python3 CE4-fork/port/tests/test_door_state_sources.py`
  `java -Xmx384m -cp "$c" com.ast.re4decomp.RouteHarness .harness/alllists/disc/files`
- CampaignStress: fresh `etc/emleon0*.esl` copy in `<run>/disc/etc`, args `<run>/results <run>/disc 200`.
- `check_merchant_resale_once.py` needs `RE4_AUDIT_TREE=.harness/current-mode-audit/prepared/tree`,
  recreated by `python3 .harness/analysis/check_current_mode_audit.py` (~3 min).
