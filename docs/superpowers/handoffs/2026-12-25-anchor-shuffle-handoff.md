# Handoff: anchor shuffle shipped (`3e2f3259d`) — next step is the corridor-pool decision

Date: 2026-12-25. Branch `true-randomizer`. Code state: **`3e2f3259d`** (patch 0320, anchor
shuffle); both `true-randomizer` and `ci/true-randomizer` point here. Verified build:
[run 51796163332](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51796163332),
artifact `CubeEvil4-core-debug-apk` (id `17852493718`, 26,234,735 bytes, expires 2027-01-01).
**Not phone-tested yet.**

## What changed in `3e2f3259d`

- **Owner's choice**: the 3rd anchor definition — all 15 fixed one-way transitions shuffle
  their destination payload among themselves, including the 4 `SceAtExecRoomJump` script
  jumps (`r221 -> r22B`, `r30B -> r310`, `r30A <-> r316`, plus the `r225` lift jump that
  follows the same anchor as the chapter-end door `r225:1`).
- **Active planner**: the shuffle runs inside `DoorShuffle.Campaign.build()`
  (`EnemyShuffle.java:754` calls `DoorShuffle.generate`), not the code-only PC pipeline.
  A generation with **Doors & Rooms** on and a New Game will use it.
- **`DoorAnchors.java`**: the table in `DoorParity.TRANSITIONS` order (test-enforced).
  11 rows are US disc door records (`port/tests/gc_door_returns.json`); 4 jump rows use the
  room-code constants. Each row = source room, source door area (`-1` = jump only), vanilla
  `jumpTarget`, destination room/part, arrival point + angle.
- **`DoorShuffle.Campaign`**: draws a permutation per deal (RNG salt 804), redraws up to 32
  times until `DoorProof.validate` accepts; a source never lands in its own room. Same-stage
  mode permutes only inside each vanilla destination stage (village 3 / castle 5 / island 7).
  `Deal.anchorDest` carries it (`null` for PC-pipeline deals).
- **Chapter trigger stays on the source**: `SceSetChapterEnd(chapter, door_at_no)` never
  moves, so `pG->chapter`, the chapter screen and room flags stay the source's own; only the
  landing changes. That is why cross-chapter swaps are allowed at all.
- **`doors.txt`**: changed door anchors write an ordinary row; changed script jumps write a
  row with area `ff` (disc door areas reach 0x21). Unchanged anchors write nothing.
- **Native patch 0320**: `SceAtExecRoomJump` checks `re4_randomizer_jump_override()`;
  `SceChapterEnd`'s direct door payload read goes through `re4_randomizer_door_override()`
  (`sceAtFunc_door` already did, patch 0287).
- **PC cross-reference**: PC Build B does **not** shuffle these one-way records; its 174/176
  draw only `RegularRooms`/`OneWayRoomRestrictions` lists and keeps one-way/chapter exits
  vanilla. Anchor shuffle is therefore a CE4-only design; the PC data remains the reference
  for everything else.

## Verified at `3e2f3259d` (this handoff run)

- `check_ui_java.py` — clean compile of RandomizerUi + the 8 deal classes.
- `RouteHarness` (disc fixtures) — passed; `Anchor shuffle: 240 deals, 3078 moved anchors,
  per-anchor variety 14+ (same-stage 2+)`.
- `check_true_fixes.py` — 106/106 rooms, all keys reachable, `doors.txt: 89 door rows,
  5 anchor jump rows`.
- `test_door_returns_sources.py` (9 OK), `test_pc_route_sources.py` (10 OK),
  `test_door_state_sources.py` (10 OK), `check_path_case.py` (4817 tracked paths).
- CI run `51796163332`: path case, ARM32+ARM64 native build, APK assembly, upload all
  success (checked through the GitHub API).

Chat4 also reported `CampaignStress` 200 seeds/mode and `check_current_mode_audit`,
`check_reliability_ui`, `check_loot_options`, `check_briefcase_pools`,
`check_merchant_parity`, `test_weapon_motion_sources` and the full `whole_prepare.py` patch
chain green; those were not re-run in this handoff run.

## Still open

1. **Phone test of `3e2f3259d`** — not done. The anchor shuffle is live when Doors & Rooms
   is enabled on a New Game. Report the seed, enabled options, room, new-game/save state and
   any stuck door, wrong room, missing chapter screen or softlock. Pay attention to the four
   jump anchors (insect boss lift `r221`, crane drop `r30B`, lift pair `r30A`/`r316`) and the
   chapter ends (`r106`, `r10b`, `r225`, `r22a`, `r22b`), because some destinations are now
   chapters/stages other than the source's own; the chapter number and flags stay the
   source's, but a destination room may expect different script state.
2. **Owner decision (2026-12-25): FILTERED pool, then wire, then seed/spoiler log update.**
   Use the PC route generator (174/175/176) with a CE4-filtered US room pool (keeps the CE4
   holds: sewer pin, r31a/b wing, r215 pit, key-door rooms, scripted transitions, mandatory
   story sequence). Order: (a) build the filtered US pool, (b) wire `PcDoorRoute` into
   `DoorShuffle.generate` in place of the legacy `Campaign`, (c) update the seed/spoiler log.
   Stage 5 (item side) follows after the door generator is wired. Plan notes:
   `port/docs/pc-route-generator-replacement.md`. Stages 1-4 are code-only and
   `test_pc_route_sources.py` still guards that `DoorShuffle` does not reference
   `PcDoorRoute`. The active planner is still the legacy `Campaign` (now with anchors).
3. If anchor shuffle proves unstable on the phone, the redraw cap (32) and the same-stage
   (local) mode are the two safety knobs already in place; a per-chapter restriction could
   be added as a fallback without touching the native patch.

## Read first next time

- `port/docs/unified-campaign.md` — current verified state, anchor shuffle section.
- `port/docs/pc-route-generator-replacement.md` — stage list and the pool question.
- `port/docs/pc-build-b-scripted-transitions.md` — the one-way records, script jumps,
  chapter-end data.
- `port/tests/gc_door_returns.json`, `port/tests/test_door_returns_sources.py`.
