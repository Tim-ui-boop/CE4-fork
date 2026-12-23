# Resume: PC route-generator replacement — stage 4 handoff

Date: 2026-12-24. Branch `true-randomizer`. Code state: **`12fb417c5`** (stages 1–3,
pushed to `origin/true-randomizer`). Last built APK code is still **`4dbede3a0`**
(CI run 51388179018); stages 1–3 are **not wired** into the active campaign, so no APK
was built for them. Docs-only commits after `12fb417c5` may be ahead.

## Read first

- `port/docs/unified-campaign.md` — current status, stage 1–3 notes and observed checks.
- `port/docs/pc-route-generator-replacement.md` — stage overview, invariants and non-goals.
- `port/docs/pc-build-b-secondary-paths.md` — **corrected** 176 evidence (see below).
- `port/docs/pc-build-b-door-selection.md` — 165/164/174 evidence, including the new
  174 state-machine overview.
- `port/docs/pc-build-b-route-keys.md` — 175 and **182/183/184 segment export**, 260 item
  consumers for stage 5.
- `port/docs/pc-build-b-shuffled-sample-evidence.md` — shipped PC sample facts.
- `port/docs/pc-build-b-gc-return-crosswalk.md` — Return vs US areas; do not confuse
  PC event numbers with US door areas.
- `.harness/memory/route-generator-stages.md` — condensed stage 1–3 notes.
- `.harness/analysis/` helpers added for this work: `ilview.py` (branch-resolved IL,
  resolves MethodSpec), `methodspec.py`, `findfield.py`, `pc_sample_destinations.py`,
  `pc_shuffled_sample.py`.

## What stages 1–3 delivered

All in `CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/DoorState.java`
and `DoorParity.java`, with fixtures in `port/tests/DoorStateHarness.java` and source
guards in `port/tests/test_door_state_sources.py`.

- **Stage 1:** door state model (`available`/`used`/`blocked`, destination map),
  PC 165 `selectEligibleDoor`, PC 173 `createTwoWayLink` (Return gate + `r332:0`
  source-only bypass), `DoorParity.NO_RETURN` and the legacy `pcSource` /
  `pcCleanupSource` helpers.
- **Stage 2:** PC 164 `applyDependencyCleanup` (dependency gate, `MainPathOnlyRooms`
  clear) and PC 175 `createMandatoryStraightPaths`.
- **Stage 3 (`12fb417c5`):** PC 174 `createShuffledPath` and PC 176
  `createSecondaryPaths` (secondary branches + cleanup).
  - `DoorState` now holds the shared PC instance state:
    `usedDoors`, `mainPathRoomsUsed`, `protectedSecondaryPathRooms`,
    `guaranteedEndRoomIds`, `mainPathFinalRoomId` (package-private).
  - `DoorParity` now holds `ROOM_DEPENDENCIES`, `GUARANTEED_END_ROOMS` and helpers
    `regularAreas`, `singleArea`, `hasKeyLocked`.
  - `ShuffledOptions` / `ShuffledResult` and `SecondaryOptions` / `SecondaryResult`
    hold inputs and counts; 176 calls the stage-2 175 implementation with copied lists
    and copies the mutated lists back (PC passes refs).
  - `DoorState.changedDoors()` and `destination(Door)` expose the resulting map for the
    stage-4 validator. `ShuffledResult.pathRoomIds` is the 174 chronological path list
    (r100 + rolled rooms + required + end room).
  - **Watchers:** 174 is not the export of `ShuffledResult.cleanup` on early failure
    returns (it can be `null`); handle null if a stage-4 caller inspects it.
  - **RNG:** model uses `java.util.Random`; only algorithm behavior is ported, no
    seed-for-seed parity is claimed. `pcOrderByRandom` consumes one unbounded draw per
    element; `Next(1, 1)` for segment length is treated as returning 1 without a draw.

## Important IL corrections (do not revert to older notes)

1. **Reserved key doors are not excluded from 174/176 random draws.** IL reads
   `KeyItemRequiredSourceDoors` only in 163, 176's protected-room reserved-pool block and
   182; `IgnoredSourceEvents` only in 171 `CreateReturnFiles` (no caller). The shipped
   sample links a reserved one-way door as a branch source (`r30d:1 <-> r203:0`).
   `DoorParity.pcSource` / `pcCleanupSource` remain only for the legacy model.
2. **`GuaranteedEndRoomIds`:** 187 initialises it to `{r10d}`; 176 adds `r210` when `r201`
   has zero used doors and `r221` when `r220` has zero used doors (comparison is to 0,
   not 15). It filters the termini pool to that set, draws one exclusive terminus and
   keeps the rest of the pool.
3. **176 closing-loop block is dead.** Local flag `0x3d` is set to 0 and never written;
   the branch at `0CE6` (`brfalse`) goes to `0F6B`. The established-map closing block at
   `0CEB–0F27` and warning block at `0F00–0F69` are unreachable in this binary. Every
   branch ends at a single-door terminus. Do not "restore" the closing loop from the old
   doc.
4. **176 intermediate pool:** one-way non-secondary rooms + secondary destination rooms;
   segment length `min(max(1, Next(1, pool.Count/2)), MainPathLength<=14 ? 4 : Int.MAX)`.
5. **174 details:** destination index is drawn against the filtered `selectable` copy
   but `availablePathRooms.RemoveAt(destIndex)` removes by that index from the unfiltered
   list; destination room id is added to `_mainPathRoomsUsed` before door checks; empty
   source doors return immediately; required-room no-source leaves the method; end-room
   remaining doors move to used without links; `HardcodedPaths` is empty in Build B but the
   model keeps the input and both inert branches.
6. **187 static tables:** `_roomDependencies = {r210→r201, r306→r303, r221→r220,
   r214→r217}`; `PostMainPathDependencies` and `MainPathOnlyRooms` are empty;
   `HardcodedPaths` / `ForcedMirrorLinks` are empty with no writers.

## Immediate next work: stage 4 (validator + segment export + wiring)

Goal from `pc-route-generator-replacement.md`: build the new validator and 183 segment
export, then wire the new generator behind the same refusal/retry contract.

Suggested order:

1. **Decide how the new destination map becomes a `DoorShuffle.Deal`.** Read
   `DoorShuffle.java` `Deal`, `Link`, `VanillaEdge`, `formatDoorsFile`, `appendConfig`,
   `DoorShuffle.generate` (the 32-attempt `InvalidRoute` retry loop), and the native
   `doors.txt` reader. Check how a PC destination-map link (including source↔source
   cleanup pairs, the single-leftover self-link and the `r332:0` source-only bypass) maps
   onto current `Link`/`VanillaEdge` and `doors.txt`; add representation if needed rather
   than silently dropping self-links or bypasses. Preserve unchanged/blocked vanilla ends
   according to current `Deal` semantics and `MainPathRooms.txt`/`AllUsedRoomList.txt`
   needs (`usedDoors`, `mainPathRoomsUsed`, `pathRoomIds`, rooms with changed doors).
2. **Validator.** Build a destination-map reachability proof at least as strong as the
   current checks in `DoorShuffle` (`beforeGate`, `beforePuzzle`, `canReachRewards` /
   `canCollect`, `keysReachableBeforeLockedDoors`, mandatory segment order, approach
   checks, `mainCorridor`, `mandatoryRooms`, `TRANSITIONS` fixed edges, no lost room in a
   vanilla component, and `r333`/detached-cluster handling). Keep `DoorParity.TRANSITIONS`
   as validator-only fixed edges and never rewrite them. Do not claim graph proof equals
   geometry/Ashley/story/full-game solvability. Keep CE4's refusal proof as an extra gate;
   PC's "do not roll back earlier links" only inside one attempt. On failure throw
   `DoorShuffle.InvalidRoute` so `generate` retries a fresh attempt as today.
3. **Segment export (PC 182–184, 183).** Read `pc-build-b-route-keys.md` and reproduce the
   BFS/visited/predecessor walk for the targets the item side needs
   (`r101, r112, r118, r201, r208, r20d, r20e, r211, r306, r316, r40e`; verify against
   the shipped `PathSegments/` sample and 260 consumers). Unreachable target writes an
   **empty** segment, not a stale segment; 182 deletes existing files first. Model the
   segments in memory first (e.g., returned maps/lists from the new generator) and decide
   the production file format with the native reader before changing item code.
4. **Wire the new generator** into `DoorShuffle.generate` (or a parallel entry point used
   by it) only after the validator and deal conversion are tested. Keep the legacy
   `Campaign` code until the replacement is proven in local harnesses; then remove or
   leave unused with a clear comment. Update `RouteHarness.java`, `CampaignStress.java`
   and the focused checks that inspect `DoorShuffle.Campaign`/`Deal` (see the 13-check
   list in the deep audit spec) before calling stage 4 done.
5. **Tests for stage 4:** reachable/unreachable segment export (empty file/list),
   refusal/retry behavior with an intentionally broken link map, key-walk and
   `TRANSITIONS` fixed-edge cases, self-link and source↔source sample pairs through the
   stage-4 validator, and `doors.txt` round-trip with the native reader if changed.

## Constraints and preferences

- User is not a programmer: explain outcomes in plain language; perform edits/git/CI
  directly; do not assign Android Studio/Gradle/PowerShell chores.
- Build APKs only through GitHub Actions; never install APKs on the phone. Mirror the
  exact reviewed commit to `origin/ci/true-randomizer` only when an APK is wanted.
- Never modify the USA ISOs, imported disc data, saves, PC package, or unrelated app
  data. Preserve local route/key edits.
- Keep `com.ast.re4decomp` package-private model style; Java two-space indentation;
  no generated splits/manifests; `CE4-fork` is the only authoritative repo checkout.
- Git in this workspace: the built-in Git tools cannot see `CE4-fork` because it is not
  the workspace root; use shell with `cwd CE4-fork` (`git add/commit/push origin
  true-randomizer`). Local `true-randomizer` has no upstream tracking.
- Commit messages: short factual English, one line. Report only observed checks.
- Do not run `build_b_reference.py` with zero rows casually (it regenerates atlases).
  Use `python3 .harness/analysis/ilview.py <MethodDef> [start] [end]` from workspace root.

## Commands that worked for stage 3

Run from workspace root unless noted:

```sh
python3 .harness/analysis/check_ui_java.py
javac -cp .harness/uijavac/classes -d .harness/uijavac/classes CE4-fork/port/tests/DoorStateHarness.java
java -cp .harness/uijavac/classes com.ast.re4decomp.DoorStateHarness
python3 CE4-fork/port/tests/test_door_state_sources.py
python3 .harness/analysis/check_reliability_ui.py
python3 CE4-fork/port/tests/test_weapon_motion_sources.py
cd CE4-fork && python3 port/tools/check_path_case.py
```

Observed stage-3 results: compile clean; harness all stage-1/2/3 fixtures passed;
`test_door_state_sources` 10 tests OK; `check_reliability_ui` all passed;
`test_weapon_motion_sources` OK; `check_path_case` 4806 tracked paths no clashes.
`check_current_mode_audit.py` timed out after 120 s in stage 3 (not counted as a
failure; run it with more time when touching the legacy campaign).

## Known limits / open risks

- Stages 1–3 are not wired into the campaign; current APK behavior is unchanged.
- Stage 3 is a faithful-in-memory model, not seed-for-seed PC parity; Room/dictionary
  iteration order comes from `LinkedHashMap`/insertion order. Do not add claims of
  seed parity.
- `DoorState.fromCatalog()` populates all catalog doors as available; PC's parser
  initially filters `AvailableDoors` through `IsTriggerEventAllowedByRestrictions`
  (Single/OneWay/Regular). 174/176 re-apply the filters; a stage-4 validator or a
  future load path should decide whether to filter the initial catalog list too so
  unused US seam sockets do not leak into pools.
- The stage-3 `HardcodedPaths` and dependency tables are modelled; the repository's
  `DoorParity` helper `checkLinks` still refuses reserved key doors and belongs to the
  legacy path. Stage 4's validator must not call legacy `checkLinks` unchanged.
- `DoorState` early returns can leave `ShuffledResult.cleanup == null`; handle nulls.
- No phone playtest of any randomized route generator replacement yet; stage 6 does
  the CI build and phone validation.
