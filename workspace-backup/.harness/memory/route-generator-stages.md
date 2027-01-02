# Route-generator replacement status

Plan: `CE4-fork/port/docs/pc-route-generator-replacement.md` (stages 1-6). Branch `true-randomizer`.

- Stage 1 (`2e538052a`): DoorState model, 165 selector, 173 link writer, Return gate, sample facts.
- Stage 2 (`75e1f49a9`): 164 dependency cleanup, 175 mandatory straight paths.
- Stage 3 (`12fb417c5`, pushed): 174 main path + 176 secondary paths/cleanup in `DoorState.java`.
- Stage 4 (`305c11da1`, docs `25c6f8c74`): bridge, gate, segment export. Not wired.
- Follow-up (`599ea6852`, pushed; built by CI run 51651771415, artifact 17795031875,
  26,230,784 bytes, expires 2026-12-31): US disc door return records + shared `DoorProof`.

## Current state (2026-12-25)

Latest verified build: `599ea6852` (CI 51651771415). Runtime change over `4dbede3a0` is only
three corrected door arrival payloads; the active planner is still legacy `DoorShuffle.Campaign`.
Route-generator stages 1-4 remain not wired. `test_pc_route_sources.py` guards that
`DoorShuffle` does not reference `PcDoorRoute`.

New handoff: `CE4-fork/docs/superpowers/handoffs/2026-12-25-anchor-shuffle-handoff.md`.
Read it with `port/docs/unified-campaign.md`, `port/docs/pc-route-generator-replacement.md`,
`port/docs/pc-build-b-scripted-transitions.md`.

## Disc return records (done, do not redo)

- `SCE_AT` door record stores its own arrival payload: `next_pos` 0x5C, `next_ang_y` 0x68.
- `.harness/analysis/gc_door_returns.py` -> `.harness/analysis/gc_door_returns.json`
  (265 records, 115 rooms, both discs); checked in as `port/tests/gc_door_returns.json`.
- `.harness/analysis/gc_return_check.py` compares Java tables with the disc in ~1 s.
- `DoorCatalog`: 3 payloads fixed from disc (r117:0b part 1; r21a:1 point; r330:1 point).
  All 220 catalog sockets now equal the vanilla partner's disc record.
- 45 disc sockets outside the catalog: 19 extra-mode r4xx, 16 one-way, 9 self-teleports,
  1 zero payload (r217:7).
- `DoorParity.TRANSITIONS`: 11 real one-way door rows + 4 script jumps (`r221->r22b`,
  `r30a<->r316`, `r30b->r310`) with no door record.

## Shared inspector (done)

`DoorProof.java` is the one gate: `PcDoorRoute.validate` and legacy `DoorShuffle.Campaign`
both call `DoorProof.validate(deal)`. It owns the PC link rule, socket coverage (176
self-link counts once), TRANSITIONS edges, lost-room proof, r100 walk, key inventory walk,
segment anchors (`segmentTargets` moved here; only anchors with a US door socket checked).

## Next (owner decision pending)

Owner asked to randomize the anchors among themselves. Options to confirm:
(a) same-chapter anchor groups (door records only; island truck-block is the pilot),
(b) all door anchors free (risky: chapter state), (c) also script jumps (needs native hook).
Also pending: hybrid corridor pool vs filtered pool for wiring the PC pipeline (stage 5),
then item side (stage 6).


## Stage 5 wired (2026-12-27, commit 475f34bae on true-randomizer, mirrored to ci/true-randomizer)

- `DoorShuffle.generate`: `sameStageOnly` -> legacy `Campaign` (unchanged); otherwise
  `generatePc`: `PcDoorRoute.attemptFiltered(attemptSeed, o.minimumRooms, o.straightPaths)`
  (filtered US pool, PC 174->176), anchor shuffle (salt 804, 32 redraws) + `DoorProof.validate`,
  outer 32-attempt salted retry (`seed + attempt*0x9E3779B1`).
- Option mapping (PC 360): `DoorState.eligiblePathRoomCount()` (76 filtered); Room target 0 =
  Auto `3 + randBound(seed,801,eligible/2-3)`, else min(value, eligible); Path limit 0 = Auto
  `length/3+1`, else min(length, value); branches >= 1; door RNG salt 802. Launcher cycles
  Room target 0, 7..25; Path limit 0..10.
- Story hold: legacy fixed-spine checks stay only in legacy Campaign; PC route relies on
  DoorProof + PC 175 + 182/183 segments (RouteHarness asserts exportSegments and pathTo every
  catalog room except r332).
- `Deal.closure`: per-socket lock gating (only the keyed socket's own outbound direction waits
  for its key; vanilla partner ends + r10e mirror one-way; PC deals add TRANSITIONS with
  anchor destinations). `canReachRewards` delegates to closure. `beforeGate` on PC deals =
  r100 reachable set with the gate shut (no gate-room guard); Village event block needs
  r11D/r10F reachable only on PC route.
- Item proof retry: `ItemShuffle.RouteDeadlock` after 32 salted key draws; `EnemyShuffle.dealRooms`
  redraws door+item with next salted seed (32 attempts; logged seed stays the user seed).
  Items off -> `ItemShuffle.vanillaSolvable(route)` gate. Other IllegalStateException keeps
  "Key placement refused".
- doors.txt: mirror rows counted; native kMaxDoors=256, absolute max 237 rows, measured max
  216 over 2,200 deals.
- Tests: RouteHarness rewritten (`testPcRoute` section; legacy loops same-stage only;
  testOpeningDoor/testCampaignVariety mode-aware; checkSavedDoors mirrors + cap);
  test_pc_route_sources.py 12 tests; 6 analysis scripts add DoorState.java + PcDoorRoute.java
  to javac lists.
- Checks green: RouteHarness, PcRouteHarness, DoorStateHarness, CampaignStress 150 seeds/mode
  (0 refusals), 12 of 13 official checks (check_merchant_resale_once needs prepared audit
  tree), extra source tests, path case 4823, whole_prepare fresh tree. Pre-existing failures:
  check_enemy_sound_plan OFF baseline (emleon01/03/06/07), test_runtime_sources (game.cpp
  fingerprint).
- Remaining: CI artifact + phone test; PC 260/269/282 prefix sets; enemy-key pipeline;
  doors-off 260 lists.
