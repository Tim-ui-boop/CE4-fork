# Handoff: item-source audit for key placement + stage-5 / story-hold measurements

Date: 2026-12-27. Branch `true-randomizer`, HEAD `99353fe28` (item-side implementation;
previous verified build `29d43fe5a` / code `f7fbf35b2`, CI run 51986945756 green, artifact
`CubeEvil4-core-debug-apk` id 17927586818, 26,239,126 bytes). The item-side change was built
by CI run `52075663571` (artifact `CubeEvil4-core-debug-apk` id `17962467082`, 26,241,820
bytes, expires 2027-01-03). The working tree is clean; nothing needs restore. The new owner
requirement below was
implemented in the same-day follow-up (see "Implementation status" at the end); the paused
stage-5 wiring is the remaining work.

## Owner's new item-side requirement (2026-12-27, verbatim intent)

With **Doors & Rooms on**, a key item should be placeable in **ANY obtainable item source
inside an allowed room** (a room reachable before the room/door that key unlocks, or before
its puzzle for puzzle keys). Not only fixed floor/ITA pickups — also:

- breakable crates/barrels,
- enemy-held items in that room (**when enemy key drops are allowed**, i.e. the
  `enemiesDropKeyItems` option),
- shootable/sparkling item objects if the room has one,
- paired reward pieces **as today** (fixed placements, not randomized).

The **per-key vetted room lists stay as room restrictions**; inside those rooms any pickup
type is fair game. Keep the `canCollect` proof and the door-route dependency intact.
Cross-reference `Rnd_April_11_B` and the USA discs as usual, no subagents. Report what
changed, the PC comparison, checks run, and what still needs phone testing.

## Research findings: what is covered today vs missing

`ItemShuffle.java` key loop is lines ~427–611; fixed paired placements ~613–712.

Today with `route != null` (Doors & Rooms on):
- `avail` starts from the per-key `KEY_SPECS.safeSpots` (fixed floor/crate slot lists,
  ~8–16 slots per key) minus `usedIta`.
- Route-specific room rules then filter `avail` and usually set a `branch` room list:
  - 0x3B Insignia: `avail` room 0x100; `branch` = `route.villagePath` +
    (`route.mainCorridors` ∩ `pathTo(0x101)`).
  - 0x3C Round Insignia: `avail` ∩ `pathTo(0x118)`; `branch` = that path; adds 0x100:0x81.
  - 0xA7 Castle Gate Key: room 0x203 only; 0x7B Mine Key: room 0x21A only;
    0x8D Dynamite: room 0x223 only; 0xA3 Gallery Key: room 0x209 only;
    0x83 Storage Card: room 0x30C only.
  - 0x82 Stone of Sacrifice: `avail` ∩ `pathFrom(0x220,0x225,0x22C)` (mine path), branch.
  - 0x74 Emergency Card: `avail` ∩ `pathTo(0x327)` minus r326, branch = approach from r326.
  - 0x6E/0x6F Grails: `branch` = `pathTo(0x211)` from r219; then `avail` ∩ that path;
    adds 0x219:0x84.
  - 0x8B Old Key: no room rule; `accessible` = `beforeGate(0x11E,1)` ∩ {0x11E} → r11E only.
- `branch` rooms add only `floorSupplies(room)` and `crateSupplies(room)` (19 rooms /
  53 rooms tables respectively).
- `accessible` (`beforeGate`/`beforePuzzle` sets, lines 435–460) then filters `avail` by
  room. Build B 270-style order: pick a room from `avail`, then a spot in that room.
- Enemy key drop (before floor): only when `enemiesDropKeyItems` is on and a 1/3 roll
  passes; only from small per-key `gateCarriers` / `kernel` room lists
  ({0x101,0x103,0x107,0x10A} for 3B, {0x218,0x207,0x20F} for 7B, {0x305,0x30B} for 83,
  6 rooms for 3C, 6 for A7, small `ks.enemyRooms` otherwise), and only rooms in
  `scanLiveByRoom` (CANDIDATE_ROOMS + 0x11A, 0x305, 0x30B = 13 rooms). Uses `DROP`
  override entries (ESL `emset_no`), not ITA records.
- Paired rewards: fixed placements after the key loop (emblem halves 0x104:0x8F/0x90,
  moonstones 0x20B:0x80/0x81, tablet 0x20D:{0x80,0x82,0x8B} + 0x20E:0x89, statue
  0x20E:{0x80,0x85}, prison key 0x201:0x80, freezer/terminal 0x307:0x80 (+0x305:0x84/0x85),
  crests 0x31C:0x80/0x81, Camp Key r11D:0x80 → 0x11D slots, False Eye r11F:0x80 → 0x10F
  slots, ornaments 0x209:0x82 / 0x222:0x80).

**Missing today** (the new requirement):
1. Floor pickups beyond `safeSpots`/`floorSupplies(room)` (most allowed rooms have no
   floor table entry at all; `floorSupplies` covers only 19 rooms and omits treasures).
2. Breakable containers beyond dynamic-only `crateSupplies` (only item ids 0x1001–0x1005 in
   non-scripted rooms; fixed-item crates and containers in scripted rooms are absent).
3. Shootable/sparkling item objects (`ctrl_flag & 0x10` shoot-down) and the one dropped
   item (`ctrl_flag & 0x40`, r316:0x83) — never candidates.
4. Enemy-held items only in the 13 scanned rooms and only via the tiny per-key room lists;
   `scanLiveByRoom` discards every other room.

## USA disc survey facts (`.harness/analysis/gc_survey.json`, gc_rooms.py)

Fields per ITA record: `no` (disc u8 0x36; runtime `w->no` = `0x80 | no`), `id` (u16),
`n`, `held` (waiting_type 0x46: 1 enemy list, 2 etc model/container), `ctrl` (ctrl_flag
0x84: bit0 handed to enemy, bit1 no auto area, bit2 no hit check, bit3 save work,
bit4 shoot-down, bit5 disappear timer, bit6 dropped, bit7 no button).

Main campaign rooms 0x100–0x33F: 113 rooms, 1607 item records:
- `held==0` (loose pickups): 872 areas — 799 ctrl 0, 3 ctrl 1, 30 ctrl 2, 10 ctrl 4,
  6 ctrl 6, 19 ctrl 0x10, 3 ctrl 0x14, 1 ctrl 0x16, 1 ctrl 0x40.
- `held==2` (breakable containers): 398 areas — 226 ctrl 0, 145 ctrl 1, 3 ctrl 3,
  4 ctrl 0x11, 18 ctrl 0x40, 2 ctrl 0x41. (Dynamic 0x1001–0x1005 containers: existing
  `crateSupplies` = 147 areas, 53 rooms.)
- `held==1` (enemy-attached ITA records): 102 records in main rooms.
- Live ESL candidate enemy slots (`.harness/alllists/disc/files/etc/emleon0*.esl`,
  `be_flg & 1`, enemy id 0x10–0x17 / 0x1B–0x1F): 41 rooms with slots (r101 r103 r106 r107
  r108 r10a r10c r10f r111 r113 r11a r11d r200 r201 r202 r204 r207 r20c r20d r20f r211
  r212 r218 r21a r222 r223 r225 r301 r303 r304 r305 r30b r30c r30e r311 r315 r316 r31d
  r327 r328 r330); `EnemyRooms.keep/driven` and the per-room already-carried exclusion in
  `dropEligibleEnemy` still apply afterwards.
- Existing tables: `floorSupplies` (19 rooms, consumable ids only incl. treasure boxes
  0x78/0x79; excludes gems/weapons/pesetas) and `crateSupplies` (dynamic containers,
  non-scripted rooms; exact-match test `port/tests/test_crate_key_placement.py`).
  `floorSupplies` also feeds `freePickupCount` (RouteHarness) and yellow-herb placement
  (`check_true_fixes.py` asserts every route room has ≥1 free pickup) — keep its meaning.

**Area format:** always `0x80 | disc no` (runtime adds 0x80 for ITA records; items.txt ITA
rows use that number).

### Runtime override behaviour (patch 0286, `port/whole/runtime/randomizer_items.cpp`)

`re4_randomizer_item_override(room, pl_type, omake, area_no=w->no, waiting_type, ctrl_flag,
mark, item_id, item_num, eff_type)` is called for every ITA item setup:
1. skips `omake != 0` (Extra modes); special-cases rooms 0x20D/0x20E (Ashley segment);
2. skips an already-marked record (`pad2[0] & 0x40`);
3. **step 1 — explicit `ITA` override by (room, area_no)**: sets `item_id`/`item_num`
   (`clampDrop`), `eff_type = 6`; returns. This runs **before** the protections for
   `waiting_type == 0 && (ctrl_flag & 0xD0) != 0` and `hasItemModelPtrScript(room)`
   (step 3), so an explicit key placement works on shoot-down, dropped, scripted-room and
   container records. Enemy DROP entries go through `re4_randomizer_enemy_drop(room, em_id,
   em_type, emset_no)` separately (`emset_no` index).
4. `hasItemModelPtrScript` rooms (from randomizer_items.cpp): 0x101 0x104 0x108 0x118
   0x201 0x207 0x209 0x20B 0x20D 0x20E 0x222 0x307 0x308 0x316 0x31C 0x326.

### Script-referenced item areas (per-area, `src/st*/r*.cpp` SceAtItemModelPtr calls)

Exclude these areas from key candidate tables (scripts dereference their item model):
r101:0xA3; r104:0x97; r108:0x82; r118:0x80; r201:0x80/0x94/0x95/0x96; r207:0x80/0x87
(plus a dynamic `at` = 0x80 or 0x87); r209:0x82/0x8F; r20b:0x8C; r20d:0x80/0x83/0x85/0x86;
r20e:0x80/0x85/0x89; r222:0x80; r307:0x80; r308:0x80; r316:0x83; r31c:0x80/0x81;
r326:0x80; r40b:0x81; r40d:0x81 (last two extra-mode). `sce_com.cpp` also calls
`SceAtItemModelPtr` with event-supplied area numbers (generic item-event reveal).

### Reserved / progression areas (never key sources; fixed placements own them)

Key originals: 0x105:0x8E, 0x10C:0x80, 0x11E:0x8F, 0x203:0x8A, 0x206:0x82, 0x212:0x81,
0x216:0x80, 0x21A:0x80, 0x21B:0x80, 0x223:0x80, 0x309:0x80, 0x327:0x8E.
Alternate replacements: 0x209:0x8B (0xA3), 0x309:0x83 (0x83).
Paired/fixed placements: 0x104:0x8F,0x90; 0x20B:0x80,0x81; 0x20D:0x80,0x82,0x8B;
0x20E:0x89,0x80,0x85; 0x201:0x80; 0x307:0x80; 0x305:0x84,0x85; 0x31C:0x80,0x81;
0x11D:0x80; 0x11F:0x80; 0x10F:0x81,0x84,0x89; 0x209:0x82; 0x222:0x80; 0x219:0x84;
0x100:0x81.
Progression item ids (exclude even if an area is not reserved): 0x3B 0x3C 0x8B 0xA7 0xA3
0x6F 0x6E 0x7B 0x82 0x8D 0x83 0x74; 0xA4 0xA5 0x69 0x3A; 0x1D; 0x0F; 0x39; 0x1E 0x1F;
0xC3; 0x84; 0x85 0x86 0x87; 0x88; 0x8C; 0x3D; 0xC4; 0x80. Also exclude the script-checked
treasure ids 0x89 0x8A 0xA2 (comment in randomizer_items.cpp; seen at r103:0x9E, r105:0x9B,
r113:0x9F).

## PC randomizer comparison (cross-reference done)

- PC key placement (methods 260/269/270, docs `pc-build-b-conditional-keys.md`):
  269 picks the target rooms from the caller list (doors-on uses `MainPathRooms` /
  path-segment-restricted lists); **270 picks a room, then ANY unoccupied ITA entry from
  that room's `ItaEntriesList`** — no floor/container/ctrl filtering. So PC places keys on
  floor pickups, crate/container entries (`Category` 1 and 2 alike; note PC `Category` is
  not waiting_type — DefinitiveItaFiles has both categories for floor and containers) and
  shoot-down items.
- `EnemyKeyItemEntries/rXXX.txt` (ESL byte offsets) are merged into the room ITA entry list
  **before** key placement by 278 `MergePreKeyRandoEntries` only when
  `enemiesDropKeyItems` is on (doors-on room whitelist + `Exclusions.txt` room whitelist;
  PC's shipped whitelist is r100 r103 r107 r105 r109 r11a r111 r113 r201 r20f r216 r218
  r225 r21a r303 r326 r330). 279 `MergePostKeyRandoEntries` merges `EnemyRegularItemEntries`
  after keys. So PC's enemy-held keys use a verified ESL slot list, like CE4's `DROP` path.
- PC ITA files: 107 rooms, 1673 Category-2 + 699 Category-1 blocks, 1005 synthetic
  "linked to enemy offset" blocks. `DataBlockIndex` == GC `no`; PC `ItemNumber` matches the
  US item id except a few crosswalk differences (e.g. r201 block 7 0xC9 vs US 0xC7).
- Conclusion: CE4's extension matches PC's model (any ITA entry in the allowed rooms;
  enemy entries only when the option is on through verified ESL slots); CE4 keeps its
  stricter per-key room restrictions and the `canCollect` proof PC lacks.

## Proposed implementation design (not yet coded)

1. **New generated tables in `ItemShuffle.java`** (generator script
   `.harness/analysis/gen_key_sources.py` to write, reads `gc_survey.json`):
   - `keyPickups(room)` — every `held==0` area in that room (loose pickups: normal floor,
     script-triggered ctrl 2/4/6, shoot-down 0x10/0x14/0x16, dropped 0x40), excluding
     reserved areas, script-referenced areas above, and progression/scripted-treasure ids.
   - `keyContainers(room)` — every `held==2` area (breakable crates/barrels, dynamic and
     fixed-item), excluding the same.
   Keep `floorSupplies` and `crateSupplies` unchanged (yellow herbs, `freePickupCount`,
   `test_crate_key_placement.py`); route deals use the new tables. Add
   `port/tests/test_key_sources.py` to rebuild both tables from the survey (skip when
   `gc_survey.json` absent, like `test_crate_key_placement.py`).
2. **Allowed rooms**: keep today's per-key room logic (safeSpots rooms after the route
   `removeIf` filters ∪ `branch` rooms, then ∩ `accessible`), express it as a room set, and
   collect all `keyPickups`/`keyContainers` areas in those rooms (plus safeSpots entries).
   Keep the Build B 270 room-first pick; keep the grail r219:0x84 / r100:0x81 specials
   (they are in the tables anyway once the room is allowed).
3. **Enemy-held**: expand `scanLiveByRoom` to record eligible slots for every room (do not
   pre-seed only the 13); with `route != null` and `enemiesDropKeyItems` on, allow enemy
   placement from any allowed room with free eligible slots (same 1/3 roll and `usedDrop`
   logic). Doors-off (`route == null`) behaviour stays exactly as today (gateCarriers +
   the 13-room map).
4. **Proof**: `canCollect` and the route dependency stay unchanged; candidate rooms are
   already inside `accessible`, so the proof should keep passing.
5. Update `docs/pc-route-generator-replacement.md` / `unified-campaign.md` and add tests.

Watch-outs: `check_true_fixes.py` requires no duplicate ITA slot override and exactly 12
moved keys per doors-off deal; `usedIta` must not collide with fixed placements (reserved
areas excluded above); `route.villagePath`/`route.mainCorridors` are legacy-only fields
(see stage-5 below).

## Stage-5 / story-hold measurements (scratch `.harness/analysis/PcStoryProbe.java`)

Run: `javac -cp .harness/uijavac/classes -d .harness/uijavac/classes .harness/analysis/PcStoryProbe.java && java -cp .harness/uijavac/classes com.ast.re4decomp.PcStoryProbe 100 4 v`

Measured on the filtered PC pipeline (`PcDoorRoute.filteredState()` → 174 → 176 with
straightPaths=4, `toDeal`, `PcDoorRoute.validate`):
- **Gate: 98/100 seeds accepted** (2 refused: `Not a PC door pair`), matching the previous
  200-seed 98% figure.
- **Legacy story-order checks fail on the PC-style route** (98/98 accepted deals):
  `hasMandatorySegments` village visit order 98/98 fail, castle order 98/98 fail; gallery
  approach 73, grail approach 89, island bridge 82, holy beast gate 90, waste-disposal
  approach 86, emergency-lock approach 81, emergency lock 88, card-lock approach 90,
  locked-door-room approach 81. The PC route is a full room-order shuffle (e.g. seed 0:
  r100→r316→r306→r218→…), so the legacy Campaign's fixed-spine checks (`DoorShuffle.java`
  lines 920–935) are **incompatible** with it. They only protect the hand-written Campaign,
  not a PC-style deal.
- **Anchor shuffle on filtered PC deals: 98/98 accepted** (32-redraw loop; zero anchor
  refusals) — wiring `DoorAnchors.draw` onto PC deals is safe.
- **Item side on PC deals**: `Deal.villagePath`, `mainCorridors`, `castlePath`,
  `islandPath`, `mandatoryRooms` are filled only by the legacy `Campaign` (empty on PC
  deals). `ItemShuffle` uses only `villagePath`/`mainCorridors` today (0x3B Insignia branch,
  lines 520–527) — with a PC deal the branch is empty and 0x3B only sees r100 safeSpots.
  The other `ItemShuffle` route uses (`beforeGate`, `beforePuzzle`, `pathTo`, `pathFrom`,
  `canCollect`) are generic `Deal` graph methods and already work on any proven Deal.

Decision to settle when wiring: retire the legacy story-order checks for the PC route and
rely on `DoorProof` + PC 175's required-room list + the 182/183 segments (`DoorProof`
already requires all 182 segment targets with a US socket to be reachable); and give
`ItemShuffle`'s 0x3B branch a route-based room set from the PC 174 path / `pathTo(0x101)`
(when the allowed-room model above lands, the branch rooms are only used to widen 0x3B's
room list — with the PC route, define them from `pathTo(0x101)` / the access path).

## Implementation status (2026-12-27 follow-up)

**Note:** the per-key room lists / PC 269 use-room pins described in the first three bullets
were removed in the "Rule correction" section below; the tables, enemy extension and tests
remain.

Implemented as designed above:

- `.harness/analysis/gen_key_sources.py` builds `keyPickups` (waiting_type 0: floor,
  script-triggered, shoot-down, dropped) and `keyContainers` (waiting_type 2: dynamic and
  fixed-item breakable containers) from `gc_survey.json` + literal `SceAtItemModelPtr` calls
  in `CE4-fork/src/st*/r*.cpp`; reserved areas, script-referenced areas, empty (id 0)
  records, progression ids and the script-checked treasures are excluded. 102 pickup rooms /
  73 container rooms.
- `ItemShuffle.allowedKeyRooms(route, ks, accessible)` expresses each key's route room rule
  once (including the PC 269 use rooms and the `beforeGate`/`beforePuzzle` accessible set).
  The route key loop now collects `keyPickups`/`keyContainers` for those rooms plus the
  vetted `safeSpots` and the 0x100:0x81 / 0x219:0x84 special slots, keeping the Build B 270
  room-first pick. Doors-off deals keep the old safe-spot path.
- Enemy-held keys draw from the same allowed room set when `enemiesDropKeyItems` is on;
  `scanLiveByRoom` scans every room (30 US rooms have `EnemyRooms`-eligible slots after
  `dropEligibleEnemy`; the PC 269 use rooms r203/r21a/r30c have none, so those keys never
  become enemy drops). The post-key bonus weapon pass keeps its original 13-room order via
  `BONUS_ROOMS`.
- `port/tests/test_key_sources.py` rebuilds both tables from the survey; `RouteHarness`
  assertions were updated to the new contract (use-room equality, Dynamite via
  `ItemShuffle.isKeySource`, allowed-room enemy carriers, no mine/storage/castle carrier
  requirement).
- Measurements (60 legacy-route seeds, real ESLs): 629 ITA key placements = 407 pickups
  (25 shoot-down items), 211 containers, 11 safe-slot specials + 91 enemy-held keys
  (0x3B 21, 0x3C 16, 0x82 25, 0x6E 3, 0x6F 4, 0x74 22).
- Checks run and passed: `check_ui_java.py`, `test_key_sources.py`,
  `test_crate_key_placement.py`, `RouteHarness` (real lists), `CampaignStress` 40 seeds per
  mode, `check_true_fixes.py`, `check_current_mode_audit.py`, `check_loot_options.py`,
  `check_reliability_ui.py`, `check_reliability_native.py`, `check_enemy_java.py`,
  `check_path_case.py` (CE4-fork tool), `test_pc_route_sources.py`,
  `test_door_state_sources.py`, `test_door_parity_areas.py`, `test_pc_regular_loot.py`,
  `test_door_pool_vet.py`. CI run `52075663571` built commit `99353fe28` green (artifact
  `CubeEvil4-core-debug-apk` id `17962467082`, 26,241,820 bytes, expires 2027-01-03); not
  phone-tested.
- Next: the paused stage-5 work from "Next steps" item 2 (story-sequence hold, `PcDoorRoute`
  + anchor shuffle wiring with the 32-attempt retry loop, route-based 0x3B room sets,
  `RouteHarness`/`CampaignStress` rewrite, full 13-check set, CI build, phone test).

## Rule correction (2026-12-27, after the first cut)

The owner clarified that the per-key room lists above were NOT the requirement:
"a key item can be in any room within any item sources as long as it's placed BEFORE the
door the key used". The first cut (`99353fe28`) had kept the old per-key room rules and PC 269
use-room pins; that was wrong for CE4.

What changed in the rework (same-day follow-up commit):

- `ItemShuffle.allowedKeyRooms` and every per-key room rule were removed. The only room
  restriction for doors-enabled key placement is the accessible set already computed from
  the route: rooms reachable from r100 while that key's own door or puzzle is still closed
  (`beforeGate(0x101,25)`, `beforeGate(0x118,4)`, `beforeGate(0x11E,1)`, `beforeGate(0x203,1)`,
  `beforePuzzle(0x209)`, `beforePuzzle(0x21A)`, `beforePuzzle(0x225)`, `beforePuzzle(0x223)`,
  `beforePuzzle(0x30C)`, `beforePuzzle(0x327)`, `beforeGate(0x211,0)`). The extra `retainAll`
  use-room restrictions for the Old Key, Key to the Mine and Storage Card Key are gone;
  `ItemShuffle` no longer reads `villagePath` or `mainCorridors`.
- Inside those rooms every obtainable source is a candidate as before (`keyPickups`,
  `keyContainers`, vetted `safeSpots`, the 0x100:0x81 / 0x219:0x84 specials, enemy DROP
  slots from any accessible room when `enemiesDropKeyItems` is on).
- The script-owned r308 record (item id 0x92, the Waste Disposal / Encoder slot) was added
  to the key-source exclusions; with whole-game accessible sets a key could otherwise land
  on it (`RouteHarness` caught it: "Encoder overwritten").
- A broad draw can occasionally put two keys behind each other's locks. `ItemShuffle.generate`
  now catches a `KeyDeadlock` from the `route.canCollect` proof and re-draws the deal
  deterministically with a salted seed (`seed + attempt * 0x9E3779B1L`, 32 attempts, the
  same retry contract as `DoorShuffle.generate`). Measured single-draw deadlock rate: 2–4 per
  1,000 generations (local cross-stage and same-stage, enemy keys on/off); 0 refusals in
  2,400 generations after the retry.
- PC cross-check: PC Build B method 270 does pick any free ITA entry after choosing a room
  and merges `EnemyKeyItemEntries` only when `enemiesDropKeyItems` is on, but method 269
  actually narrows keys when the door randomizer is enabled (KeyUsedAtRoom pins such as
  r203/r209/r11E/r21A/r223/r30C and main-path prefix lists for the rest). The owner chose the
  simpler "any room reachable before the key's own door" rule for CE4; this is broader than
  PC Build B for the pinned keys.
- Measurements (60 legacy-route seeds, real ESLs, enemy keys on): 477 ITA key placements =
  344 pickups (9 shoot-down items), 133 containers, plus 243 enemy-held keys — all 12 keys
  can now be enemy-held (~1/3 roll each); 92 rooms used for keys (vs 33 before).
- Tests: `test_key_sources.py` now asserts the accessible-set-only rule (no `allowedKeyRooms`,
  no use-room pins); `RouteHarness` checks every placement against the matching
  `beforeGate`/`beforePuzzle` set and drops the old use-room equality and single-carrier-room
  assertions.
- Checks after the rework: `check_ui_java.py`, `test_key_sources.py`,
  `test_crate_key_placement.py`, `RouteHarness` (real lists), `CampaignStress` 30 seeds per
  mode, `check_true_fixes.py`, `check_current_mode_audit.py`, `check_loot_options.py`,
  `check_reliability_ui.py`, `check_enemy_java.py`, `check_path_case.py` (CE4-fork tool),
  `test_pc_route_sources.py`, `test_door_state_sources.py`, `test_door_parity_areas.py`,
  `test_door_pool_vet.py`. The corrected rule is commit `c13a186e0`; CI run
  `52080441879` built it green (artifact `CubeEvil4-core-debug-apk` id `17964607866`,
  26,241,048 bytes, expires 2027-01-03); not phone-tested.

## Next steps (in order)

1. ~~Implement the item-side requirement (tables + allowed-room candidate collection + enemy
   extension + tests)~~ — done 2026-12-27, see "Implementation status" above.
2. Then resume the paused stage-5 wiring: decide the story-sequence hold (retire legacy
   checks on the PC route; document the replacement), wire `PcDoorRoute` + anchor shuffle
   into `DoorShuffle.generate` with the 32-attempt retry loop (filtered pool), map "Room
   target"/"Path limit" to `mainPathLength`/`maxStraightPaths`, keep legacy `Campaign`
   reachable, rewrite `RouteHarness`/`CampaignStress`, run the full 13-check set, CI build,
   phone test.

## Read first next time

- `port/docs/unified-campaign.md`, `port/docs/pc-route-generator-replacement.md`.
- `port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java` (key loop
  427–611, fixed placements 613–712, tables around 272–360).
- `port/whole/runtime/randomizer_items.cpp` (override precedence + protections).
- `port/tests/test_crate_key_placement.py`, `.harness/analysis/gc_rooms.py`,
  `.harness/analysis/gc_survey.json`.
- Scratch: `.harness/analysis/PcStoryProbe.java` (not committed; measurement above).

## Checks actually run this session

- `python3 .harness/analysis/check_ui_java.py` — clean compile (baseline, no code change).
- `java -cp .harness/uijavac/classes com.ast.re4decomp.PcStoryProbe 40 4` and `100 4 v` —
  results above.
- No APK build, no phone test, no source modification.
