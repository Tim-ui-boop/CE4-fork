# Resume: PC route-generator replacement — stage 4 done, stage 5 blocked on a pool decision

> Superseded by `docs/superpowers/handoffs/2026-12-25-anchor-shuffle-handoff.md` (after commit `599ea6852`). This page records the stage-4 work and the follow-up that landed the same day.

Date: 2026-12-24. Branch `true-randomizer`. Code state: **`305c11da1`** (stage 4 bridge,
gate, segment export; docs-only commits may be ahead). Last built APK code is still
**`4dbede3a0`** (CI run 51388179018); nothing in stages 1-4 changes the active generator.

## Read first

- `port/docs/pc-route-generator-replacement.md` — stage list; stage 4 now records what
  landed and the measurement that stopped the wiring.
- `port/docs/unified-campaign.md` — stage 4 status and observed check results.
- `port/docs/pc-build-b-shuffled-sample-evidence.md` — why PC output cannot pass the CE4
  gate unchanged (PC loses 24 rooms and never checks reachability).
- `port/tests/PcRouteHarness.java`, `port/tests/test_pc_route_sources.py`.

## What stage 4 delivered (`305c11da1`)

All in `CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/PcDoorRoute.java`
plus `DoorState.fromCatalogPool` and package-private graph helpers in `DoorShuffle`.

- `poolRooms()` — 82 US catalog rooms that carry a PC Build B restriction row
  (24 Regular + 17 Single + 41 OneWay). `poolState()` = `DoorState.fromCatalogPool(pool)`:
  144 inside sockets, 36 outside-pool seam sockets quarantined (blocked, destination self).
- `toDeal(state)` — destination map to `DoorShuffle.Deal`: changed two-way doors become
  `Link(a, b, true)` (the only `doors.txt` lines); the untouched partner of a half-drawn
  vanilla pair becomes a one-way `VanillaEdge(partner -> moved)`; untouched catalog pairs
  stay `Link(a, b, false)`; a leftover self-link becomes `Link(a, a, true)`; a one-way
  change (`r332:0` bypass) is refused because `Deal`/`doors.txt` only write two-way ends.
- `validate(deal)` — the stage-4 CE4 gate: socket coverage and `swappedPairs` range; PC link
  rule (path draw `pcCleanupSource` -> `pcDestination`, or source<->source cleanup pairing;
  reserved key doors legal; ignored-source and no-return sockets refused);
  `DoorParity.TRANSITIONS` as fixed edges; the legacy lost-room proof; r100 reachability;
  `keysReachableBeforeLockedDoors`; sets `deal.proven`.
- `segmentTargets()` — PC 182 targets = `DoorParity.KEY_LOCKED` rooms + r112/r40e/r20e minus
  r30d/r31b/r31c = the 11 shipped `PathSegments` files. `segmentTo`/`exportSegments` gave the
  r100 first-discovery BFS that skips r332 and returns an empty list when unreachable
  (r40e and r316 do export empty on a legacy seed).
- `attempt(seed, straightPaths)` — one full 174 -> 176 pipeline run, converted and
  validated, for measuring; not called by the app.

## Why the generator is NOT switched

Raw US pool, 174 with `mainPathLength = -1`, 176 with four straight paths:

- a 20-seed probe lost on average **85.5 of 103** rooms; changed pairs ranged 2-52
  (seed 9: 17-room path, 52 changed doors, 31 reachable);
- under `PcDoorRoute.validate` **8 of 10** seeds are refused; the 2 accepted deals were
  near-no-op (1 changed pair, path died at 2 rooms);
- PC's own shipped sample loses 24 rooms, and PC never checks reachability, so a faithful
  PC layout is refused by design (`pc-build-b-shuffled-sample-evidence.md`).

The US pool lacks PC's story-safe template guarantees (sewer pin r229:2<->r221:0, r31a/b
wing, r215 pit, key-door rooms, scripted transitions, mandatory story sequence). A switch
needs a US pool/hold design first; the legacy `Campaign`, `DoorParity.checkLinks` and the
32-attempt retry loop are untouched and `test_pc_route_sources.py` guards that `DoorShuffle`
does not reference `PcDoorRoute` yet.

## Stage 5 (item side) — next, but blocked on the same decision

- `ItemShuffle` should consume `PcDoorRoute.exportSegments` and PC 260/269/282 accessible
  sets, and doors-off target lists should follow the PC lists.
- Do not start until the door side has an accepted US pool design (either a filtered pool
  that keeps the CE4 holds, or a hybrid that keeps `Campaign`'s required segments and uses
  `DoorState` for the corridor draws). That decision is the real next step and belongs to
  the owner.
- Stage 6 (test rewrite, 13-check set, CI build, phone test) follows stage 5.

## Commands that worked for stage 4

Run from the workspace root unless noted:

```sh
python3 .harness/analysis/check_ui_java.py
javac -cp .harness/uijavac/classes -d .harness/uijavac/classes \
    CE4-fork/port/tests/PcRouteHarness.java CE4-fork/port/tests/DoorStateHarness.java
java -cp .harness/uijavac/classes com.ast.re4decomp.PcRouteHarness
java -cp .harness/uijavac/classes com.ast.re4decomp.DoorStateHarness
python3 CE4-fork/port/tests/test_pc_route_sources.py
python3 CE4-fork/port/tests/test_door_state_sources.py
java -Xmx384m -cp .harness/uijavac/classes com.ast.re4decomp.RouteHarness .harness/alllists/disc/files
java -Xmx384m -cp .harness/uijavac/classes com.ast.re4decomp.CampaignStress "$HARNESS_SCRATCH" <fresh etc copy> 30
python3 .harness/analysis/check_reliability_ui.py
python3 CE4-fork/port/tests/test_weapon_motion_sources.py
cd CE4-fork && python3 port/tools/check_path_case.py
```

Observed: check_ui_java clean; PcRouteHarness all fixtures; DoorStateHarness stages 1-3;
test_pc_route_sources 9 OK; test_door_state_sources 10 OK; RouteHarness passed; CampaignStress
30 per mode, no refusals, refused deal preserved the 12 active files; reliability UI passed;
weapon motion OK; path case 4807 paths, no clashes. CampaignStress needs a disc directory
that contains `etc/emleon0*.esl` (copy `.harness/alllists/disc/files/etc` into a scratch dir).

## Follow-up landed the same day: disc return records + shared safety inspector

Nothing in this follow-up is wired into the generator either; behaviour is unchanged and no
APK was built.

- **US return records from the disc.** Every `SCE_AT` door record carries its own arrival
  payload (`next_pos` 0x5C, `next_ang_y` 0x68) next to the destination stage/room/part and
  key/fade flags. `.harness/analysis/gc_door_returns.py` reads all 265 door records from the
  115 rooms on both discs into `.harness/analysis/gc_door_returns.json`; the record set is
  checked in as `port/tests/gc_door_returns.json`. `.harness/analysis/gc_return_check.py`
  compares it with the Java tables.
- **Three `DoorCatalog` payloads corrected from the disc**: arrival at `r117:0b` uses part 1,
  arrival at `r21a:1` is `(-23501.85, -5469.78, -44652.97, -1.82288)`, arrival at `r330:1`
  is `(-1327.29, -4639.51, -10152.25, -0.10440)` (it had duplicated `r329:3`). The other
  217 catalog sockets equal the disc exactly.
- **45 disc sockets stay outside the catalog**: 19 extra-mode `r4xx` doors, 16 one-way
  records (`r106:3`, `r108:0`, `r10b:6`, `r215:2`, `r225:1`, `r226:1`, `r22a:1`, `r22b:0`,
  `r30f:0`, `r312:0`, `r312:1`, `r331:2` plus `r214:8`, `r206:1/2/6`), 9 self-teleports and
  the zero-payload `r217:7`. `DoorParity.TRANSITIONS` matches the eleven campaign one-way
  doors; its four remaining rows (`r221->r22b`, `r30a<->r316`, `r30b->r310`) are scripted
  jumps with no door record. `r331:2 -> r333` is the arena exit, outside the catalog.
- **Shared inspector `DoorProof.java`**: `PcDoorRoute.validate` delegates to
  `DoorProof.validate`, and the legacy `DoorShuffle.Campaign` calls it too, dropping its own
  copy of the duplicate-destination, lost-room and key-walk proof. `DoorProof` owns the PC
  link rule, socket coverage (a 176 self-link counts once), `DoorParity.TRANSITIONS`, the
  `segmentTargets` anchors (`PcDoorRoute.segmentTargets` delegates back) and only checks
  segment anchors that have a US door socket (`r40e` has none). Legacy `Campaign` keeps only
  its story-order checks. Analysis scripts that compile an explicit Java list now include
  `DoorProof.java` (`check_ui_java.py`, `check_current_mode_audit.py`, `check_loot_options.py`,
  `check_true_fixes.py`, `check_dealt_muted.py`, `check_enemy_java.py`,
  `check_enemy_sound_plan.py`).
- **Checks observed after the follow-up**: `test_door_returns_sources.py` 6 OK;
  `test_pc_route_sources.py` 10 OK; `test_door_state_sources.py` 10 OK; `check_ui_java`
  clean; `PcRouteHarness` all fixtures; `DoorStateHarness` passed; `RouteHarness` passed;
  `CampaignStress` 120 seeds per mode (100 distinct tables, 0 refusals, refused deal kept the
  12 files); `check_reliability_ui`, `check_loot_options`, `check_true_fixes` (106/106 rooms,
  78 rewired ends), `check_current_mode_audit`, `check_merchant_parity`,
  `check_merchant_save_signal`, `check_experimental_motion`, `check_weapon_motion_randomizer`,
  `test_weapon_motion_sources` and `check_path_case` (4811 paths) all passed.
  `check_merchant_resale_once` could not run (needs a freshly prepared `RE4_AUDIT_TREE`).
  `check_enemy_sound_plan` fails its saved OFF-baseline hash for `emleon06/07`; the OFF deal
  runs with doors disabled and no changed file is on that path, so this is a pre-existing
  stale baseline, not caused by this work.
