# Unified Campaign Generation — current handoff

Owner decision: tackle doors, items and actual randomized enemies together. Randomize enemy-held progression keys as well as floor pickups. Work directly without subagents, in English, on the US normal campaign. Batch changes into one substantial milestone, not room-by-room updates. Explain results with in-game terms for the owner.

## Current verified state

The latest verified code/build commit is **`29d43fe5a`** (code `f7fbf35b2` `Close the filtered US door pool: r112/r10e rows, r10e quarry mirror, orphan closure` + the docs commit; code-only, the active door planner is unchanged). Its build is [GitHub Actions run 51986945756](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51986945756) with artifact **`CubeEvil4-core-debug-apk`** (id `17927586818`, 26,239,126 bytes, expires 2027-01-02). It ships the anchor shuffle from `3e2f3259d` (patch 0320) inside the active `DoorShuffle.Campaign` planner — the 15 fixed one-way transitions, including the 4 script jumps, permute their landing among themselves — so it changes door play when Doors & Rooms is on, plus the seed log settings lines (HP range, HP multipliers, Egg Surprise, Bouncy fuse, Experimental Motion, door options, enemy pool + ratios, enemy-key flag), the filtered US pool first cut and the filtered pool closure (code-only, 98 % gate acceptance). Not phone-tested. Previous build: `98bde6966` [run 51850382002](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51850382002), artifact `CubeEvil4-core-debug-apk` (id `17873644978`, 26,235,358 bytes); before that `3e2f3259d` [run 51796163332](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51796163332) (id `17852493718`, 26,234,735 bytes); before that `599ea6852`, run 51651771415 (26,230,784 bytes). (Artifacts expire; re-run the workflow if GitHub reports it missing.)

Code-only work in `29d43fe5a` (2026-12-27): the filtered US pool closure (r112/r10e rows, the
r10e quarry mirror, `DoorState.closeOrphans`, regression tests). The active planner is still
the legacy `Campaign` (with the anchor shuffle), so the shipped APK's door play is unchanged
from `98bde6966`.

- **Latest update (stage 6, 2027-01-02):** removed anchor permutation completely; 13 of 15 fixed transitions are now route-driven (`r312` exits stay distinct, `r30A<->r316` stays vanilla, Same-Stage Doors Only keeps all 15 vanilla; patch 0320 hooks remain). Dropped `closeOrphans`/strong connectivity in favor of a directed trap check (every room reachable from `r100` can reach `r332` with all locks open). Held the `r331`/`r332` Saddler arena tail out of PC 174/176 and attached `r331:0` last on a vanilla-scale Auto route (`52..68` main path, `minHops=24`, up to 12 Auto hop-floor attempts). Added `PcDoorRoute.REQUIRED_CAMPAIGN_ROOMS` + `attachRequiredRooms` (29 required campaign rooms), `closeShortcutVanillaEdges` + `DoorState.setOneWayDestination`, directed v1 `filterReachableBeforeLock` in `beforeGate`/`beforePuzzle`, and `ItemShuffle.KeyDeadlock` conversion when `r307`/`r305` Freezer Card or key pickup pools are empty so `EnemyShuffle.dealRooms` redraws the route cleanly. All checks green: `DoorStateHarness`, `PcRouteHarness`, `RouteHarness` (57/60 manual deals; 3 extreme `[25,1]`/`[10,2]` cap refusals, 0 Auto refusals, 24/25 single-draw item deals + 1 redraw), `CampaignStress` 150 seeds/mode (0 refusals), `test_pc_route_sources` (12/12), `test_door_returns` (9/9), `test_door_state` (10/10), `test_key_sources` (4/4), `test_weapon_motion_sources` (3/3), `check_path_case` (4,826 paths), `whole_prepare`, `check_ui_java`, `check_reliability_ui`, `check_reliability_native`, `check_loot_options`, `check_briefcase_pools`, `check_merchant_parity`, `check_true_fixes` (99/106 rooms, all 32 required + `r332`), `check_current_mode_audit`, `check_enemy_sound_native`, `check_experimental_motion`, `check_weapon_motion_randomizer`, `check_merchant_save_signal`, `check_enemy_java`. Not yet phone-tested.

**2026-12-27 stage-5 door-generator wiring (commit `475f34bae`, built green by
[GitHub Actions run 52100989664](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/52100989664),
artifact `CubeEvil4-core-debug-apk` id `17972926959`, 26,244,929 bytes, expires 2027-01-03;
see `docs/superpowers/handoffs/2026-12-27-stage5-wiring-handoff.md`).** `DoorShuffle.generate`
now runs the PC Build B route generator on the filtered US pool (PC 174 -> 176 + anchor
shuffle + shared `DoorProof` gate, 32-attempt salted retry) whenever Same-Stage Doors Only is
off; Same-Stage keeps the legacy segment `Campaign`. Launcher Room target maps to PC
`mainPathLength` (Auto = `Next(3, N/2)`, 7..25 = `min(value, N)`), Path limit to
`maxStraightPaths` (Auto = `length/3 + 1`, explicit capped at length, min 1). The legacy
fixed-spine story checks are retired for the PC route (replaced by DoorProof + PC 175
required rooms + the 182/183 segments). `Deal.closure` now models locks per socket (the
keyed room's own door event): only the direction leaving the keyed socket waits for its key,
and PC-route deals include the fixed transitions (with the shuffled anchors) in
`beforeGate`/`beforePuzzle`/`pathTo`/`canReachRewards`. `beforeGate` on a PC deal returns the
r100-reachable set with the gate shut; the Village event block only needs r11D/r10F
reachable. A route whose key placement cannot be proven after 32 salted key draws raises
`ItemShuffle.RouteDeadlock`; `EnemyShuffle.dealRooms` redraws the door+item deal with the
next salted seed (32 attempts, deterministic from the user seed); with items off the deal
must pass `ItemShuffle.vanillaSolvable`. `RouteHarness` was rewritten (PC-route section +
legacy same-stage section; mirror rows and the 256-row native cap checked) and
`test_pc_route_sources.py` asserts the wiring and option mapping. Measured: 2,200 PC deals
across option sets with 0 refusals; PC doors.txt max 216 rows (< 256 native cap);
`CampaignStress` 150 seeds per mode 0 refusals; `RouteHarness`/`PcRouteHarness`/
`DoorStateHarness` pass; the 13-check set passes except `check_merchant_resale_once` (needs a
prepared audit tree) and the pre-existing `check_enemy_sound_plan` OFF-baseline failures.
Not phone-tested.

**2026-12-27 item-side change (first cut `99353fe28`, CI run `52075663571` green, artifact
`CubeEvil4-core-debug-apk` id `17962467082`, 26,241,820 bytes, expires 2027-01-03).** The
owner then corrected the room rule: with Doors & Rooms on a key may go in ANY room reachable
BEFORE the door/puzzle that key opens (the `beforeGate`/`beforePuzzle` accessible set), in
any obtainable item source — there are no per-key room lists and no PC 269 use-room pins
(the corrected rule is commit `c13a186e0`, CI run `52080441879` green, artifact
`CubeEvil4-core-debug-apk` id `17964607866`, 26,241,048 bytes, expires 2027-01-03). Stage 5
wiring is done and built as `475f34bae` (CI run 52100989664, artifact `CubeEvil4-core-debug-apk`
id `17972926959`, 26,244,929 bytes, expires 2027-01-03); next is the phone test of the door
generator.

### What is implemented now

- **Any obtainable item source for route keys (2026-12-27, room rule corrected).** With
  Doors & Rooms on the only room restriction is the key's accessible set: every room reachable
  from r100 while that key's own door or puzzle is still closed (`beforeGate`/`beforePuzzle`:
  Insignia r101:25, Round Insignia r118:4, Old Key r11E:1, Castle Gate r203:1, Gallery puzzle
  r209, Mine puzzle r21A, Stone r225, Dynamite r223, Storage r30C, Emergency card r327, grail
  pair r211:0). Every obtainable record in those rooms may carry the key: loose floor,
  script-triggered, shoot-down and dropped pickups (`keyPickups`), breakable dynamic and
  fixed-item containers (`keyContainers`), the vetted `safeSpots` and the two fixed special
  slots (0x100:0x81, 0x219:0x84). Enemy-held keys use any accessible room with an
  `EnemyRooms`-eligible ESL slot when **Enemies drop key items** is on (`scanLiveByRoom`
  scans every room; the post-key bonus weapon pass still iterates its original 13 rooms via
  `BONUS_ROOMS`). Tables are generated from `.harness/analysis/gc_survey.json` plus decomp
  `SceAtItemModelPtr` literals by `.harness/analysis/gen_key_sources.py`; reserved areas,
  script-referenced areas, empty records, progression ids, the script-owned r308 record
  (id 0x92) and the script-checked treasures 0x89/0x8A/0xA2 are excluded. A random draw can
  occasionally put two keys behind each other's locks; `ItemShuffle.generate` then re-draws
  with a salted seed (32 attempts, same contract as the door retry loop) until
  `route.canCollect` accepts (single-draw deadlock rate measured at 2–4 per 1,000; 0 refusals
  in 2,400 generations after the retry). Doors-off deals keep the old safe-spot pools
  unchanged. Measured over 60 legacy-route seeds with real ESLs and enemy keys on: 477 ITA
  key placements = 344 pickups (9 shoot-down items), 133 containers, plus 243 enemy-held keys
  (all 12 keys appear, ~1/3 roll each); 92 rooms were used for keys (vs 33 before). PC
  comparison: PC Build B method 270 picks a room and then any free ITA entry there, merges
  `EnemyKeyItemEntries` only when `enemiesDropKeyItems` is on, and method 269 actually
  narrows some keys (KeyUsedAtRoom pins such as r203/r209/r11E/r21A/r223/r30C and main-path
  prefix lists for the rest); CE4 now uses the owner's simpler rule "any room reachable
  before the key's own door", keeping only the `canCollect` proof. Checks after the rework:
  `RouteHarness` (real ESL lists), `CampaignStress` 30 seeds per mode, `check_true_fixes`,
  `check_current_mode_audit`, `check_loot_options`, `check_reliability_ui`, `check_enemy_java`,
  `check_ui_java`, `test_key_sources`, `test_crate_key_placement`, `check_path_case` pass. The
  first cut is built in CI run `52075663571`; the corrected rule is built by CI run
  `52080441879` (artifact id `17964607866`, 26,241,048 bytes, expires 2027-01-03); not
  phone-tested.
- **Room Capture v2 (patch 0292, updated 2026-12-21).** The read-only test journal
  (`<data>/randomizer-capture.txt`, packed into the error report) now covers the features
  added since it was written. The header copies every line of `randomizer/config.txt` as
  `CFG` lines (so new options are always visible) and lists the sidecars (`SIDE ... size
  mtime`, plus the `enemies/active` seed). Each room visit adds a `PLAYER` line
  (`pl_type`, story `stand_in`, `leon_costume`, `weapon_no`). Items record the disc value
  and the dealt value after `re4_randomizer_item_override` (`ITEM-FIN`, crate/barrel keys,
  PC loot, crest rewards, bonus ammo). Doors record the vanilla destination beside the
  dealt one (`DOOR ... vanilla ... actual ... [override]`). Egg Surprise logs roll and
  outcome (`EGG hatch`) and dynamite spawns (`EGG dynamite`); bouncy grenades log throw
  setup, contact impact and fuse expiry (`GRENADE ...`). Still observe-only: every hook
  reads state only, and with `capture=0` each returns at once.
  **Link constraint:** `enemy_sound.cpp` and `randomizer_weapons.cpp` live in
  `libre4_platform`, which is linked *below* `libre4_main` (which owns the recorder), so
  they cannot call a capture hook — CI run 51076049879 failed with undefined
  `re4_capture_sound` / `re4_capture_weapon` symbols. Those two additions were reverted;
  the weapon and sound values still reach the journal through the dealt items and the
  copied `config.txt`.
- **Directed blocked-door model.** PC Build B selects individual door events and leaves the
  unused partner end *blocked*: it keeps its vanilla destination, so the passage becomes
  one-way, and it is never written to `doors.txt`. `DoorShuffle.Deal` now carries those
  blocked directions (`VanillaEdge`) beside the reciprocal `Link` pairs, and the reachability
  helpers (`beforeGate`, `beforePuzzle`, `canReachRewards`, `pathTo`) follow them as directed
  edges. The final proof requires every room to reach its whole vanilla component from either
  side, so a one-way edge that strands or isolates a room refuses the deal instead of reaching
  play. No room in the current pool produces a blocked edge yet, so existing seeds are
  unchanged by the model itself; `RouteHarness` has a synthetic directed-edge case and rejects
  any blocked partner that appears in `doors.txt`.
- **Key items in breakable crates and barrels.** With Doors & Rooms and Items & Keys on,
  progression keys may be placed in dynamic breakable-container records
  (`waiting_type 2`, item IDs `0x1001..0x1005`), not only free-standing floor supplies.
  The table was generated from the USA disc survey by `.harness/analysis/gen_crate_supplies.py`;
  rooms whose scripts read `SceAtItemModelPtr` directly stay excluded, matching
  `randomizer_items.cpp`. 710 of 2,400 key placements across 200 seeds landed in crates.
  Commit `ab6c77eec`. Regression: `port/tests/test_crate_key_placement.py`.
- **Starting-house loading door.** The opening route is fixed `r100 -> r101`. Previously that opening segment could have no corridor rooms, leaving the first loading door on the vanilla Village Square. The planner now reserves one compatible room for the opening before other segments consume it and randomly selects among eligible rooms. The door therefore changes on every tested standard seed instead of staying vanilla. This changes the first **loading transition**, not non-loading doors inside the house. Commit `4fedfd7a5`.
- **Launcher organization.** `4d8aaa2df` moved **Randomize Now**, the seed and **Turn Off** to the top, added a **Next New Game** summary and a **settings changed / match active randomization** notice, grouped sections as Enemies, Items & Keys, Doors & Rooms, Starting Case, Merchant and Weapons, and moved **Extra Rules** (Bouncy Grenades, Egg Surprise) and **Tools & Help** (Room Capture, Guide, Seed Log) out of the main grid. PC presets remain at the bottom. Duplicate **Enable … Randomizer** switches inside detail pages were replaced with one section status button using the same setting as the launcher. This is compile/check verified but still needs phone layout testing.
- **Sewer door pinned (owner report fix).** The planner no longer uses `r229` or `r221:0` as a
  side destination/source: `r229:2 <-> r221:0` stays unchanged in every deal, and the two side
  branches draw only `r101:2`/`r11B:2` against `r106`/`r10D`. This restores the vanilla pit-drop
  path (`r215:02 -> r229 -> r221` Verdugo arena) that the earlier side pool broke in two thirds
  of deals. `r106`'s hidden chapter-1-1 exit (`r106:03 -> r104`) was reviewed and stays vanilla,
  matching the PC allowlist. `RouteHarness`, `CampaignStress`, `check_true_fixes` (106/106 rooms,
  66 rewired door ends) and `check_current_mode_audit` passed after the change; no APK was built.
- **PC door parity tables drive every room role.** `DoorParity.java` carries the full PC
  restriction data in US areas (`RegularRoomRestrictions`, `OneWayRoomRestrictions`,
  `SingleDoorRestrictions`, `IgnoredSourceEvents`, `KeyItemRequiredSourceDoors`,
  `GuaranteedReciprocalPairings`) plus a `SEAM` table for sockets the PC data does not list
  and a `DEVIATIONS` table for reviewed symmetric-model choices. All `DoorShuffle` roles are
  built from those rows; the corridor pool keeps the PC draw order.
- **Deviations reconciled.** `r211:0` is pinned to its vanilla `r213:0` pair and the passage
  leaves `r213` at its PC-eligible source `r213:1`; `r213` leaves the drawable pool. The farm
  return is now `r105:1 -> r101:1` (PC source r105:1), with `r101:1` a listed seam. `r31C`
  takes the PC direction (destination 1, source 0) and `r31D` is a Regular [4,5,8] room. The
  remaining symmetric-model seams (`r214:0`, `r118:1/3`, `r211:1/2`, `r112:0`) are listed in
  `DoorParity.DEVIATIONS`. Checks after the change: `RouteHarness`, `CampaignStress` (200 per
  mode), `check_true_fixes` (106/106 rooms, 64 rewired ends), `check_current_mode_audit`.
- **r31c/r31d/r31b/r31a wing batch.** The crest-locked `r31c:0 <-> r320:0` stays vanilla,
  `r31a:1 <-> r31b:0` and `r31b:1 <-> r31d:4` are pinned, and a required `crest` segment links
  the PC source `r305:0` to the PC destination `r31c:1`, giving the endgame chain a second
  two-way attachment. First real use of the blocked-partner model (`r304:1 -> r305:0`,
  `r31d:5 -> r31c:1` stay vanilla one-way). `r31d` is not yet drawable as a random corridor:
  that breaks the RouteHarness chain walks and ItemShuffle's mine-approach path check and is
  the remaining follow-up.
- **PC door pair rule and remaining deviations (2026-12-23).** `DoorParity.checkLinks` now
  enforces the real PC link rule: a changed pair must join an eligible source event of one
  room to an eligible destination event of the other (`EligibleSourceEvents` /
  `EligibleDestinationEvents`, regular and single-door rooms use their one list, unlisted
  US seam rooms are exempt). Ignored source events and reserved key doors may not be linked.
  `GuaranteedReciprocalPairings` is no longer treated as a link restriction (PC only uses it
  when rebuilding Return files). The `DEVIATIONS` table is empty: the passage arrives at the
  PC destination event `r214:3`, the church leaves through `r118:1` while the lake exit
  arrives at `r118:3`, the grails arrive at `r211:1` and the trials leave through `r211:2/3`,
  the farm link uses `r111:2 <-> r113:0` (r112 stays a single door), the farm return is gone
  (r101:1 stays vanilla) and r104/r119/r112 socket handling follows the tables. Two pins
  remain, both connectivity holds stated in `PINNED`: `r31d:4` with `r31b:1` (so the
  r31a/r31b wing stays reachable) and `r211:0` with `r213:0` (reserved key door).
- **Corridor pool and side branches widened.** `r31d` is now drawable through its free
  sockets 5/8 (`r31d:4` stays pinned), `r111` became the fixed storm-village bridge, and a
  third side branch exists outside same-stage mode: source `r11d:1` (PC source) and terminus
  `r20e` join `r101:2`/`r11b:2` and `r106`/`r10d`. A 2,400-deal parity scan (1,200 seeds per
  mode) produced zero refused deals and zero non-PC pairs across 80k+ changed links. Rooms
  tested and kept anchored, with reasons in `DoorParity`: r204 (Gallery branch source), r205
  (r204 return parts), r208 (reserved source), r225/r21D (Stone of Sacrifice mine approach),
  r220 (mine cluster entry), r10C (lake shortcut), r330/r331 (Saddler tail behind the single
  r332 door), and the three detached components.
- **Truck-block component drawn and non-door transitions modelled (2026-12-23).**
  `DoorParity.TRANSITIONS` lists the 15 non-door campaign edges that connect rooms the
  `DoorCatalog` keeps apart: the chapter-end and one-way door records plus the
  `SceAtExecRoomJump` jumps (`r30B -> r310` crane escape, `r30A <-> r316` lift,
  `r30F -> r315`, `r312 -> r311/r30F`, `r225 -> r226 -> r227`, `r22A -> r300`, ...).
  The proof adds them to both the vanilla (both ways) and the dealt (real direction)
  graph, so the three detached catalog components join the r100 component, and every
  room must still reach the whole component — no deal may strand or isolate a room.
  The PC-vetted truck-block rooms `r30d` (PC TwoDoorOneWayRooms/NeedAshley, arrival 0,
  source 28) and `r311` (Special, arrival 8, source 0) are now drawable; the socket
  chooser applies PC's eligible source/destination filter, so the reserved key doors
  `r30d:1`/`r316:1` are never picked. Because drawing `r30d` moves the only entrance
  of `r312` (PC SingleDoorRooms, the small island merchant room), `r312` joins the
  single-door side-terminus pool with `r219:0` (the Grail room's return door, whose
  vanilla partner `r201:33` is a reserved key door) as its PC source; `r105:1` could
  not be used because it is the two-way attachment of the `r104`/`r105` valley pair.
  No free stage-3 PC source exists (`r305:1` is the locked-door-room approach,
  `r309:1`, `r30B:0` are load-bearing), so same-stage mode keeps `r30d`/`r311`/`r312`
  vanilla exactly as before. `ItemShuffle.floorSupplies` gained `r311`'s two floor
  slots from the US survey. Checks after the change: `RouteHarness`, `CampaignStress`
  (200 per mode), `check_true_fixes` (106/106 rooms, 78 rewired ends), the full 13-check
  set, `test_door_pool_vet`, `test_crate_key_placement`, `check_path_case`.
- **Item key groups follow PC 269's use-room rule.** With doors active, the keys whose PC
  `KeyUsedAtRoom` is set are placed in that room, as PC does when the door randomizer is on:
  Castle Gate Key in r203, Prison Key at r201's picture slot, Gallery (salon) Key in r209,
  Key to the Mine in r21a and Storage Room Card Key in r30c (new verified r209/r30c floor
  slots from the US survey). Old Key (r11e), Dynamite (r223), Old/Camp/False Eye, emblem
  pair, moonstones, tablet, Salazar rewards, crests and cards were already on their PC use
  rooms. The items-only (doors off) mode keeps the legacy pre-gate safe-spot pools. (The
  doors-on use-room pins were superseded on 2026-12-27: a key may now be in any room
  reachable before its own door/puzzle — see the top section.)
- **PC route generator replacement, stage 1 (2026-12-24, not wired into Campaign yet).**
  `DoorState.java` implements the PC Build B per-room door model (ordered
  `available`/`used`/`blocked`, vanilla-initialised destination map), `SelectEligibleDoor`
  (165) and `CreateTwoWayLink` (173), including the `Return/` gate (`DoorParity.NO_RETURN`,
  nine US sockets from the 16 PC events), the `r332:0` source-only bypass, and the
  three-case link rule (path allowlist / reserved-source draw exclusion / source↔source
  cleanup). Reserved key doors remain linkable outside random source draws; pool rooms may
  stay untouched. `DoorStateHarness.java` passes the doc fixtures (A/B/C event identity,
  empty source vs empty destination, one-element `Next(1)`, reserved-key and source-source
  sample links, bypass, Return refusal, bookkeeping). The legacy `DoorShuffle.Campaign` is
  unchanged and still produces the current deals; stages 2-6 follow in
  [pc-route-generator-replacement.md](pc-route-generator-replacement.md).
- **PC route generator replacement, stage 2 (2026-12-24, not wired into Campaign yet).**
  `DoorState.applyDependencyCleanup` implements PC 164 (required in main∪reserved and
  dependent not in main gate; `doorIdToBlock` split with prefix ignored; remove one matching
  available door; `MainPathOnlyRooms` keeps main, skips unknown, spares reserved-only and
  clears the remaining known rooms without writing a link). `DoorState.createMandatoryStraightPaths`
  implements PC 175's leading-room draw, Key Item Required guard, destination skip without
  branch increment, reserved-door consumption, empty-segment-pool direct link, segment
  branch-budget draws, one-way entry/exit draws, auxiliary door selection, final terminus
  link, and the non-rolling-back abandon branches (no start, no auxiliary, no final door).
  Stage-2 fixtures pass the 164 discriminating case and every 175 branch; the old
  `DoorShuffle.Campaign` still produces the current deals.
- **PC route generator replacement, stage 3 (2026-12-24, not wired into Campaign yet).**
  `DoorState.createShuffledPath` implements PC 174 (eligible pool roll, up to two critical
  key-source room protections, r204/r306/r211 anchor swap, {r11f,r212}/{r210} end-room
  draw, restriction-filtered source/destination draws, `availablePathRooms.RemoveAt(index)`
  on rejected destinations, anchor recovery, non-rolling-back break/return branches,
  dependency pool quarantine, required-room append in random order, final link and end-room
  quarantine, inert hardcoded-path branches, 164 cleanup call). `DoorState.createSecondaryPaths`
  implements PC 176 (187 `_roomDependencies`/`GuaranteedEndRoomIds` tables, dependency door
  blocking, terminus pool, live-list SecondaryShuffleRestrictions/OneWayRoomRestrictions
  passes, protected-room reserved pool, the 175 call with by-reference list copy-back,
  r210/r221 guaranteed-end additions on zero used doors, budget
  `min(MaxStraightPaths - (enableAssignmentLeon ? 2 : 1), min(sources, termini))`, the
  always-single-door terminus pick — the 0CEB–0F27 closing block is unreachable because
  its flag is never set — intermediate segment links, priority cleanup link, allowMoreLoops
  /3 single-door cleanup, pair loop and leftover self-link). IL cross-check corrected two
  earlier doc claims: Build B 174/176 do **not** exclude reserved key doors from random
  source draws, and the guaranteed-end additions depend on r201/r220 having zero used
  doors (not 15). Stage-3 fixtures in `DoorStateHarness.java` and
  `test_door_state_sources.py` cover the 174 path roll + final link, budget counts, empty
  termini, four-door pair + leftover pair/self-link, one-door remainder and the reserved
  key cleanup pair; the old `DoorShuffle.Campaign` still produces the current deals.
  **Stage-4 resume handoff:** `docs/superpowers/handoffs/2026-12-24-route-generator-stage4-handoff.md`
  (validator, Deal/doors.txt mapping, PC 183 segment export, wiring and test list).
- **Route-generator stage 4 (partly done 2026-12-24; generator not switched).** New
  `PcDoorRoute.java` bridges the PC `DoorState` destination map to the campaign `Deal`:
  changed two-way doors become the only `doors.txt` lines, the untouched partner of a
  half-drawn vanilla pair becomes a one-way `VanillaEdge`, untouched catalog pairs stay
  unchanged links and a leftover self-link is written once; a one-way `r332:0` bypass is
  refused because `Deal`/`doors.txt` only write two-way ends. `PcDoorRoute.validate` is the
  CE4 gate: socket coverage, PC link rule that **allows reserved key doors** and refuses
  ignored-source/no-return sockets (path draw or source↔source cleanup pairing),
  `DoorParity.TRANSITIONS` as fixed edges, the lost-room proof, r100 reachability, the key
  inventory walk, then `deal.proven = true`. `segmentTargets()` reproduces PC 182
  (KeyItemRequiredSourceDoors rooms + r112/r40e/r20e minus r30d/r31b/r31c = the 11 shipped
  `PathSegments` files) and `segmentTo`/`exportSegments` return the r100 first-discovery
  BFS that skips r332 and an empty list for an unreachable target. `DoorState.fromCatalogPool`
  builds the 82-room PC-row working state (144 inside sockets, 36 outside-pool seams
  quarantined). **Not wired:** over the raw US pool the PC pipeline (174 `mainPathLength=-1`,
  176 four straight paths) lost on average 85.5 of 103 rooms in a 20-seed probe, and the
  CE4 gate refused 8 of 10 seeds — the 2 accepted deals were near-no-op (1 changed pair).
  A faithful switch needs a US-specific pool/hold design first; the legacy `Campaign`,
  `DoorParity.checkLinks` and the 32-attempt retry loop are unchanged.
  **Stage-5 resume handoff:** `docs/superpowers/handoffs/2026-12-24-route-generator-stage5-handoff.md`.
  The item-side prerequisite (any-source route key placement) is done as of 2026-12-27; stage
  5 is the next step.
- **Filtered US pool, first cut (2026-12-26, code-only, not wired; owner's FILTERED choice).**
  The raw 82-room PC-row pool could not be switched on because the 174 walk died after a
  few rooms. Two causes were found and fixed: (1) `DoorParity.ONEWAY` listed PC event 14
  for `r21A` instead of the US socket area 1 (`r21a:1 -> r21b:0`; PC's event 14 is a
  duplicate Return of the same door), which made every walk entering `r21a` dead-end —
  56 of 60 seeds stopped there; (2) the pool state quarantined every socket paired with a
  room outside the 82-room list, turning `r10f`, `r11b`, `r30c` … holes into dead ends.
  `PcDoorRoute.filteredState()` is the filtered pool: the full 103-room catalog state (no
  quarantined seams), `DoorParity.US_SINGLE` (12 US single-door rows: catalog leaves PC's
  `SingleDoorRooms` does not list, plus `r331`), every ignored-source/no-return socket and
  the Saddler bypass pair `r332:0`/`r331:1` held vanilla (`holdPair` blocks both ends), and
  in filtered mode the `SecondaryOnlyOneWayRooms` `r214`/`r327` draw as ordinary one-way
  rooms so the walk can cover them. Measured over 30 seeds (174 `mainPathLength=-1`, 176
  four straight paths): the walk covers 68-73 rooms and changes 87 pairs on average; the
  CE4 gate still refused all 30: rooms with no drawn door stay unreachable — most often
  `r10e` and `r112` (PC's `SingleDoorRestrictions` lists both; the US disc does not match,
  see below), about five single-door termini each seed (the cleanup single-door budget is
  `min(cleanupPool, termini)` and covers only ~14 of ~20), and the occasional room 174
  swapped out or skipped. **Why r10e/r112 are not really single-door (2026-12-26 follow-up):**
  `r10e` (lake shack) has three US sockets but only **two real access points** — `r10e:0`
  to `r109:3` (Quarry day) and `r10e:1` to `r119:6` (Quarry night) are the same quarry
  doorway in the day/night versions of the quarry room, plus `r10e:2` to `r10c:2` (lake/boat
  side); PC's room file has the same three events and only its restriction row narrows r10e
  to event 0. `r112` (night tunnel) is a **normal two-way corridor** on the US disc
  (`r112:0 <-> r111:25` night village, `r112:1 <-> r118:3` church); PC's entry `{r112: 1}`
  matches the staged `AllFiles/Extra/r112/r112_015_single_door.txt` template (Assignment
  Leon on + Saddler off; also the shipped sample), which rewrites event 0 into a self-loop
  back into r112 so only the church door stays usable (`r112_015_to_Saddler.txt` sends
  event 0 to r332 instead). The US fix is to drop the single-door class for `r112` and model
  `r10e` as its two real doorways — not "add sockets". The legacy `Campaign` remains the
  active planner; a regression
  `test_door_parity_areas.py` (7 tests) pins the US area crosswalk and `US_SINGLE`, and
  `PcRouteHarness.testFilteredPool` guards the filtered state and walk coverage.
  `DoorShuffle` still does not reference `PcDoorRoute` (wiring is the next step once the
  gate accepts the filtered deals).
- **Filtered US pool closure (2026-12-27, code-only `f7fbf35b2`, not wired).** The filtered
  pool now passes the shared gate: **196 of 200 seeds** (98 %) at 176 four straight paths,
  and 98/100 at one, two or ten straight paths (before: 0/30). Three changes:
  1. `DoorParity.filteredSingleArea` drops the PC single-door class for `r112` (ordinary
     two-door corridor) and `r10e` (two real doorways); `listedFor(room, filtered)` treats
     both as unlisted, so every US socket of theirs is a legal source/destination (the
     filtered overloads `pcSource`/`pcCleanupSource`/`pcDestination(room, area, filtered)`;
     two-arg methods keep legacy/PC-pool behaviour).
  2. `r10e` quarry doorway: `PcDoorRoute.filteredState()` holds `r10e:1` (night) out of the
     draw, so the generator links `r10e:0` (quarry) and `r10e:2` (lake). When `r10e:0` moves,
     `toDeal` adds a `DoorShuffle.Mirror` row writing `r10e:1` to the same destination
     (same physical door day and night; no second link end). `DoorProof` validates mirror
     rows; `formatDoorsFile`/`appendSeedLog` write them; `Deal.mirrors`/`Deal.filteredPool`.
  3. `DoorState.closeOrphans` (filtered mode only, after PC 174/175/176): finds every room
     not in the strongly connected r100 component and links one of its still-available
     sockets (destination area first, then source area) to a still-available socket of a
     connected room, using only PC-legal pairs (source↔destination or source↔source;
     ignored-source/no-return never). Each candidate is simulated and kept only when no
     connected room loses its connection and the component grows. It only spends leftover
     doors — PC's draws are unchanged — and covers leaf termini, skipped one-way rooms
     (`r101`, `r118`, `r214`), the two protected key-source rooms and anchor swap-outs.
  The 174 walk covers 65-75 rooms (72.4 average of 76 eligible), ~94 changed pairs, ~6
  closure links per seed. The four refusals in 200 are PC's own unfiltered source draws
  (174 anchor recovery and the 174 final-link source from a one-way final room, e.g.
  `r101:1`, `r220:0`); the gate keeps rejecting those pairs and the planned 32-attempt
  retry loop redraws. Tests: `PcRouteHarness.testFilteredPool` (r112/r10e state, 6/6 gate
  acceptance, mirror row), `test_door_parity_areas.py` (8 tests). The legacy `Campaign`
  stays active; `DoorShuffle` still does not reference `PcDoorRoute`.
- **US door return records and one shared safety inspector (2026-12-25, code-only).** The
  GameCube `SCE_AT` door event stores its own destination payload (`next_pos`, `next_ang_y`,
  stage/room/part, flags), so all 265 US door records were read from the discs
  (`.harness/analysis/gc_door_returns.py`) and checked in as
  `port/tests/gc_door_returns.json` with `test_door_returns_sources.py`. Every `DoorCatalog`
  arrival payload now equals its vanilla partner's disc record; three PC-template values were
  wrong and were corrected from the disc (`r117:0b` part, `r21a:1` and `r330:1` point). The
  45 disc sockets outside the catalog are recorded (19 extra-mode `r4xx` doors, 16 one-way
  doors, 9 scripted self-teleports, 1 zero payload) and `DoorParity.TRANSITIONS` matches the
  disc one-way doors plus four scripted room jumps that have no door record (the arena exit
  `r331:2 -> r333` is a one-way door outside the campaign catalog). The stage-4 gate moved
  into `DoorProof.java` as the single inspector both planners call: `PcDoorRoute.validate`
  delegates to it and the legacy `Campaign` calls `DoorProof.validate(deal)`, dropping its
  own copy of the graph proof (the legacy story-order checks stay until the PC generator
  replaces the planner). Checked: `check_ui_java`, `PcRouteHarness`, `DoorStateHarness`,
  `RouteHarness`, `CampaignStress` 120 seeds per mode (100 distinct tables, 0 refusals),
  `check_true_fixes` (106/106 rooms), the focused randomizer checks and `check_path_case`
  (4811 paths). Behaviour unchanged; not CI-built or phone-tested.
- **Anchor shuffle (2026-12-25, `3e2f3259d`, patch 0320; live in the active planner).** The 15 fixed one-way
  transitions the campaign graph relied on as fixed edges now shuffle their landing among
  themselves: 11 US disc one-way door records (`r106:3`, `r108:0`, `r10b:6`, `r215:2`,
  `r225:1`, `r226:1`, `r22a:1`, `r22b:0`, `r30f:0`, `r312:0`, `r312:1`) and the 4
  `SceAtExecRoomJump` script jumps (`r221 -> r22B`, `r30B -> r310`, `r30A <-> r316`); the
  r225 lift jump (`SceElevator_r225`, `d->roomNo = 0x226`) follows the same anchor as its
  chapter-end door. `DoorAnchors.java` is the table (same order as `DoorParity.TRANSITIONS`):
  source room, door area (`ff` in `doors.txt` = script jump), vanilla jump target, destination
  room/part/arrival point+angle (disc door records for the door anchors, room-code constants
  for the jumps). Each deal draws a destination permutation (own RNG salt 804, redraw up to
  32 until `DoorProof.validate` accepts the graph, never a self-room landing); same-stage mode
  permutes only inside the vanilla destination stage (village 3 / castle 5 / island 7
  anchors). The source room and its `SceSetChapterEnd` trigger never move, so the chapter
  screen/number and room flags stay the source's own - only the landing changes. Native patch
  0320 adds `re4_randomizer_jump_override` in `SceAtExecRoomJump` and routes `SceChapterEnd`'s
  direct door payload read (chapter save snapshot, player position) through
  `re4_randomizer_door_override`; `sceAtFunc_door` already uses that override (patch 0287).
  Changed anchors write rows to `doors.txt` (`src_room area ...`; `ff` area for script jumps);
  unchanged anchors write nothing. Checks at `3e2f3259d`: full 13-set, `RouteHarness` (with
  `testAnchorShuffle`), `CampaignStress` 200 seeds/mode 0 refusals, `check_true_fixes` 106/106
  rooms, `test_door_returns_sources` 9 tests, `test_pc_route_sources` 10,
  `test_door_state_sources` 10, full `whole_prepare.py` patch chain. Not phone-tested; CI run
  `51796163332` green. The shuffle runs inside the active `DoorShuffle.Campaign` planner
  (`EnemyShuffle.java` calls `DoorShuffle.generate` when Doors & Rooms is on), so it ships in
  this build; the PC pipeline stages 1-4 stay code-only.
- **Seed log settings completeness (2026-12-26, code-only).** The seed log now records the
  settings that were only in `room-debug.txt` or the launcher preferences, so a seed can be
  reproduced from the log alone: HP range (Normal 70-135% / Low 50-100% / High 100-200%),
  Plaga/Shield HP multipliers, Egg Surprise, Bouncy Grenades + fuse seconds, Experimental
  Motion + knife multiplier, the weapon deal switches, "Enemies drop key items", the door
  options (on/off, same-stage only, room target, path limit) and the enemy pool line (each
  enabled member with its 1-in-N ratio plus the count switched off). `EnemyShuffle.
  writeConfigAndSeedLog` now receives the dealt ratios array.
- **Integrated campaign milestone** (`d0273ac62`):
  - live secondary-door pairing for the reviewed Village, dock and annex single-door termini;
  - Grail and Gallery branches compete for reversible corridors, including longer Grail routes and reversible Castle corridors;
  - Garden cleanup can reuse multiple corridors across stages;
  - mandatory campaign validation requires all 28 modeled progression rewards and checks the script/room restrictions for Valley halves, Moonstones and Ashley;
  - enemy-held key items can be assigned independently of ordinary randomized enemy drops;
  - the seed-1 prepared native death/pickup fixture exercised the randomized Storage Card carrier (`1C/07`) with ordinary drops off.

## Checks actually observed

At **2026-12-26, filtered US pool first cut + seed log settings (code-only, planner not switched)**:

- `python3 CE4-fork/port/tests/test_door_parity_areas.py` — 7 tests OK (US area crosswalk
  of REGULAR/SINGLE/ONEWAY/US_SINGLE against the DoorCatalog sockets, the r21A fix, leaf
  coverage).
- `python3 .harness/analysis/check_ui_java.py` — clean compile.
- `java com.ast.re4decomp.PcRouteHarness` — all stage-4 fixtures passed, including
  `testFilteredPool` (103 rooms, 12 US single rows, held ignored/no-return + r332 pair,
  174 walk >= 68 rooms, no dead end).
- `java com.ast.re4decomp.DoorStateHarness` — stages 1-3 fixtures passed.
- `python3 CE4-fork/port/tests/test_pc_route_sources.py` (10 OK),
  `test_door_state_sources.py` (10 OK, marker updated to `singleAreaFor`),
  `test_door_returns_sources.py` (9 OK).
- `java com.ast.re4decomp.RouteHarness .harness/alllists/disc/files` — passed.
- `java com.ast.re4decomp.CampaignStress "$HARNESS_SCRATCH" <fresh etc copy> 12` — 12 seeds
  per mode, 0 refusals; the written seed log contains the new settings lines.
- `python3 .harness/analysis/check_reliability_ui.py` — all passed.
  `check_current_mode_audit.py` — all regressions passed.
  `CE4-fork/port/tests/test_weapon_motion_sources.py` — 3 tests OK.
  `python3 CE4-fork/port/tools/check_path_case.py` — 4817 paths, no case clashes.
- Filtered-pool measurement (scratch `.harness/analysis/PcFilterExp.java`, 30 seeds,
  174 `mainPathLength=-1`, 176 four straight paths): walk 68-73 rooms, 87 changed pairs on
  average, gate ok=0/30 (`Lost room`), not wired.

At **2026-12-24, route-generator stage 4 (bridge/gate/segments, generator not switched)**:

- `python3 .harness/analysis/check_ui_java.py` — compiled `PcDoorRoute.java` and the deal
  classes cleanly.
- `javac` + `java com.ast.re4decomp.PcRouteHarness` — all stage-4 fixtures passed: pool
  state (82 rooms, 144 inside sockets, 36 quarantined seams), untouched conversion refused as
  an empty rewrite, a legal corridor swap passes the gate, rewiring r103:1 away is refused
  as a lost room, a forged ignored-source link is refused, 25 legacy seeds pass the gate,
  the 11 segment targets round-trip (r40e/r316 empty behind script transitions), and the raw
  PC pipeline accepted 2 (near-no-op) of 10 seeds.
- `python3 CE4-fork/port/tests/test_pc_route_sources.py` — 9 tests OK.
- `javac` + `java com.ast.re4decomp.DoorStateHarness` — stage-1/2/3 fixtures still pass.
- `python3 CE4-fork/port/tests/test_door_state_sources.py` — 10 tests OK.
- `java com.ast.re4decomp.RouteHarness .harness/alllists/disc/files` — passed.
- `java com.ast.re4decomp.CampaignStress <scratch> <fresh etc copy> 30` — 30 deals per mode,
  no refusals, refused deal preserved the 12 active files.
- `python3 .harness/analysis/check_reliability_ui.py` — ALL RELIABILITY UI CHECKS PASSED.
- `python3 CE4-fork/port/tests/test_weapon_motion_sources.py` — OK.
- `python3 CE4-fork/port/tools/check_path_case.py` — 4807 tracked paths, no case clashes.
- No APK build or phone test: the active generator and app behavior are unchanged.

At **2026-12-24, route-generator stage 3 (code/docs ahead of the last APK build)**:

- `python3 .harness/analysis/check_ui_java.py` — compiled the deal classes including
  `DoorState.java` cleanly.
- `javac` + `java com.ast.re4decomp.DoorStateHarness` — all stage-1, stage-2 and stage-3
  fixtures passed (stage 3: 174 path roll + final link, budget counts for false/true
  assignment and terminus cap, empty terminus list, four-door pair + leftover pair/self-link,
  one-door remainder, reserved key source↔source cleanup pair).
- `python3 CE4-fork/port/tests/test_door_state_sources.py` — 10 tests OK, including the
  187 dependency/guaranteed-end tables and the stage-3 source contracts.
- `python3 .harness/analysis/check_reliability_ui.py` — ALL RELIABILITY UI CHECKS PASSED.
- `python3 CE4-fork/port/tests/test_weapon_motion_sources.py` — OK.
- `python3 CE4-fork/port/tools/check_path_case.py` — 4806 tracked paths, no case clashes.
- No APK build or phone test has been run since these stages are not wired into the active
  campaign yet.

At **2026-12-24, route-generator stage 2 (code/docs ahead of the last APK build)**:

- `python3 .harness/analysis/check_ui_java.py` — compiled the deal classes including
  `DoorState.java` cleanly.
- `port/tests/DoorStateHarness.java` — all stage-1 and stage-2 fixtures passed (stage 2:
  164 discriminating case, malformed/duplicate identifiers, 175 direct link, no-start /
  no-auxiliary / no-final abandons, full success, destination skip, empty reserved pool,
  Key Item Required off).
- `port/tests/test_door_state_sources.py` — 7 tests OK, including the PC Return/ package
  evidence check.
- `python3 port/tools/check_path_case.py` — 4806 tracked paths, no case clashes.
- No APK build or phone test has been run since these stages are not wired into the active
  campaign yet.

At **2026-12-24, route-generator stage 1 (code/docs ahead of the last APK build)**:

- `python3 .harness/analysis/check_ui_java.py` compiled the deal classes including
  `DoorState.java` cleanly; `port/tests/DoorStateHarness.java` passed all stage-1 fixtures;
  `port/tests/test_door_state_sources.py` passed 5 tests against the PC Return/ package;
  `RouteHarness .harness/alllists/disc/files` passed in both modes;
  `python3 port/tools/check_path_case.py` reported 4803 tracked paths with no case clashes.
  No APK build or phone test has been run for this model yet (it is not yet used by
  `DoorShuffle.Campaign`).

At **2026-12-23, commit `4dbede3a0`** (latest verified build):

- GitHub Actions run **51388179018** succeeded: path cases, ARM32 and ARM64 native builds,
  core APK assembly and artifact upload. Artifact **`CubeEvil4-core-debug-apk`** id
  **17686657508** (26,210,049 bytes, expires 2026-12-30). This build contains the modelled
  non-door transitions, the drawn truck-block rooms `r30d`/`r311` and the `r312` single-door
  terminus. Not phone-tested yet.
- Local checks on the same tree: the full 13-check set (see the 2026-12-21 list below), plus
  `RouteHarness` (both modes), `CampaignStress` (200 seeds per mode, 0 refusals),
  `test_door_pool_vet`, `test_crate_key_placement`, `check_path_case` (4801 tracked paths).
  `check_true_fixes` reports 106/106 rooms reachable with 78 rewired door ends.

At **2026-12-22, commit `4b4ef82f9`**:

- GitHub Actions run **51091207877** succeeded: the core APK job built ARM32 and ARM64
  natives, assembled the APK and uploaded artifact **`CubeEvil4-core-debug-apk`** id
  **17560159202** (26,205,891 bytes, not expired). This is the build that contains the
  crate/barrel keys, the launcher reorganization, the opening-door change, the directed
  blocked-door model and Room Capture v2. Earlier run 51076049879 failed on the two
  platform-library capture hooks and was superseded by the fix. No phone testing yet.

At **2026-12-21, on top of `19b58d3b1`** (directed blocked-door model):

- Full 13-check set passed: `check_ui_java`, `check_reliability_ui`, `check_reliability_native`,
  `check_loot_options`, `check_briefcase_pools`, `check_merchant_parity`,
  `check_merchant_save_signal`, `check_true_fixes`, `check_experimental_motion`,
  `check_weapon_motion_randomizer`, `check_current_mode_audit`,
  `test_weapon_motion_sources`, and `check_merchant_resale_once` (the last one needs
  `RE4_AUDIT_TREE` pointed at a prepared tree, e.g. `.harness/current-mode-audit/prepared/tree`,
  which `check_current_mode_audit.py` recreates on each run).
- Regressions also passed: `test_door_pool_vet` (16 tests), `test_crate_key_placement`,
  `test_egg_surprise_sources`, `test_room_capture_sources` (now 10 tests, including the
  v2 config dump, item-final, vanilla-door, weapon, egg, grenade and sound hooks),
  `test_weapon_progression_sources`, `test_weapon_motion_sources`, `check_path_case`.
- `RouteHarness` against `.harness/alllists/disc/files` — passed, now including the synthetic
  directed blocked-partner case (a blocked edge is followed forward, closed at a gate on its
  arrival or its source socket, and never written to `doors.txt`).
- `CampaignStress` — 400 combined deals in each mode after the directed model: zero refusals,
  400 distinct door tables per mode; cross-stage 502 `DROP` rows / 322 distinct carrier
  assignments, local 533 / 346; a deliberately refused deal preserved all 12 active files.

At **`4fedfd7a5`**:

- `python3 .harness/analysis/check_ui_java.py` — launcher and 8 deal classes compile cleanly.
- `RouteHarness` against `.harness/alllists/disc/files` — passed, including the new starting-house loading-door regression: 160 seeds in each of cross-stage and local mode must leave the vanilla `r100 -> r101` destination, with variety; the full existing campaign route, key placement, Grail and puzzle checks also passed.
- `CampaignStress` — 1,000 combined deals in each mode (doors, items, enemy-held keys on, ordinary enemy drops off) with zero refusals; committed active files remained intact on a deliberately refused deal. Latest counts: cross-stage 1,264 `DROP` rows / 641 distinct carrier assignments, local 1,347 / 705. These are offline generation counts, not proof of gameplay.
- `check_reliability_ui.py`, `check_deal_and_show.py`, `check_true_fixes.py`, `check_path_case.py`, `git diff --check` — passed.
- GitHub Actions run `50659693214` — case-path check, ARM32/ARM64 native builds, core APK assembly and `CubeEvil4-core-debug-apk` upload all succeeded.

The 13-check set also ran green at `d0273ac62` and again on the directed blocked-door tree above. Run the complete set again before the next major milestone and after touching shared generation/native behavior.

## Remaining gaps and next priorities

The generator is still more constrained than the April 11 Build B PC randomizer. Do not present the current build as complete PC parity or as proving a full phone campaign.

1. **Wider adventure randomization.** The corridor pool grew (r31d drawable, r111 became the
   fixed storm-village bridge, three side branches, and now the truck-block rooms `r30d`/`r311`
   plus the `r312` terminus) and every changed pair follows the PC source/destination tables,
   but the Campaign still keeps many story anchors and fixed connections; it does not yet
   reproduce Build B's full dynamic main-route selection (methods 174/175/176). The staged
   replacement, including what happens to each existing proof/story gate, is designed in
   [pc-route-generator-replacement.md](pc-route-generator-replacement.md); its assumptions were
   re-checked against the PC package's own shipped output in
   [pc-build-b-shuffled-sample-evidence.md](pc-build-b-shuffled-sample-evidence.md) (70 real
   two-way link pairs, the `Return/` file gate, reserved key doors PC does link, source↔source
   cleanup pairs, pool rooms PC leaves untouched, and 24 rooms that sample leaves unreachable).
   The remaining
   anchors and their reasons are listed in `DoorParity`'s drawable-pool comment.
   **Stage 5 wired 2026-12-27:** `DoorShuffle.generate` runs `PcDoorRoute` on the filtered US
   pool (+ anchor shuffle + `DoorProof` gate + 32-attempt retry) unless Same-Stage Doors Only
   is on, which keeps the legacy `Campaign`; see
   [pc-route-generator-replacement.md](pc-route-generator-replacement.md) "Stage 5 wired".
   **Detached components 2026-12-23.** `DoorParity.TRANSITIONS` now models the script jumps
   and one-way doors, so `{r30d,r30f,r310,r311,r312}` joins the campaign (r30d/r311 drawn,
   r312 kept reachable as a single-door terminus). Two clusters still stay anchored because
   their rooms have no free PC source to keep a drawn neighbour reachable: `{r315..r318}`
   (`r316`'s only source is a reserved key door, `r317` is the Krauser knife arena, `r318`
   has one door and no free same-stage source) and `{r227,r228,r22a}` (out of the PC pool).
   Of the 20 rooms the vetting gate accepts (`door_pool_vet.py`), `r30d` and `r311` are the
   two new drawn corridors; `r31b` stays pinned on the `r31a` wing pair, and `r318` (single
   door) has no free PC source to pair with. `r205` (Ashley pendulum, arrival parts 1/0) and
   `r330` (emergency-lock exit chain) are rejected by real script locks; every other PC-pool
   room fails the vetting gate itself. `gen_pc_door_pool.py` and `pc_pool_report.py` derive
   the mapped pool (PC template `Index` is the GC door area).
2. **Non-door transitions and the sewer pool bug (2026-12-22 audit).** [Scripted transitions](pc-build-b-scripted-transitions.md) now inventories every US main-campaign transition that is not a reciprocal two-way door pair: 12 one-way door records (including the `r215:02 -> r229` pit drop and the chapter-end doors), 7 `SceAtExecRoomJump` script jumps, 5 self-destination door records, 9 locked door records, 4 door exit hooks, non-zero arrival `Part` doors, duplicate door events and 29 arrival-dependent room scripts — plus how the PC randomizer handles each (category allowlists, `IgnoredSourceEvents`, `KeyItemRequiredSourceDoors`, `GuaranteedReciprocalPairings`, out-of-pool rooms left vanilla).
   **Sewer bug (owner report) — fixed 2026-12-23.** `r229:2 <-> r221:0` is pinned unchanged in `DoorShuffle` and `r221:0`/`r229` left the side pool, so the pit-drop sewer path is vanilla again; `r106`'s hidden chapter-1-1 exit was reviewed and stays vanilla like the PC. Remaining next step from this audit: bring the PC parity tables (per-room allowed events, `IgnoredSourceEvents`, reserved key doors, `GuaranteedReciprocalPairings`, categories) into the campaign model to replace hand-written anchors.
3. **More key placement and carrier freedom.** The current build models 28 mandatory rewards
   and (since 2026-12-27) with doors active allows a key in ANY room reachable before its own
   door/puzzle, in any obtainable item source, including enemy-held keys wherever an
   `EnemyRooms`-eligible ESL slot exists in those rooms (30 US rooms have slots; all 12 keys
   can be enemy-held). Doors off keeps the legacy pre-gate safe-spot pools. The owner's rule
   is broader than PC Build B, whose method 269 still pins `KeyUsedAtRoom` keys to their use
   room and uses main-path prefix lists for the rest. Still open: PC's enemy-key entry
   pipeline (its pre-generated `EnemyKeyItemEntries` positions), the doors-off caller target
   lists of method 260, the remaining conditional-key group details (Salazar/tablet path
   files, ornament/grail path lists), and PC 260/269/282 main-path prefix sets instead of
   CE4's `beforeGate`/`beforePuzzle` sets on the PC route (stage-5 lock model and route
   redraw are done).
4. **Progression completeness.** The current model checks pickups, enemy rewards, selected transformations/locks and script-bound puzzle locations. It does not establish physical geometry, all scripts, Ashley chapters, chapter transitions, save/revisit behavior or full-game playability.
5. **Phone testing.** The latest launcher layout, the PC route door generator and the new
   opening-door behavior have not been tested on the owner's phone. Ask for seed, enabled
   options, room, new-game/save state and exact symptom on gameplay reports. The owner's
   sewer report above is the only 2026-12-22 gameplay feedback on record.

## References and reproduction

Read `AGENTS.md`, `CE4-fork/README.md`, `CE4-fork/CLAUDE.md`, then the PC Build B pages under `port/docs/` (`pc-build-b-port-map.md`, `pc-build-b-door-selection.md`, `pc-build-b-secondary-paths.md`, `pc-build-b-route-keys.md`, `pc-build-b-complete-items.md`, `pc-build-b-conditional-keys.md`, `pc-build-b-scripted-transitions.md`), and `port/docs/native-sdk-vs-engine-limits.md` for why removing the Dolphin SDK layer isn't the bottleneck and the scoped roadmap for engine-freedom seams (scripts/cutscenes/waves/motions/`EmSetEvent`), >4 enemy kinds, enemy sound budgets, and MEM1 headroom (loading optimization deferred). PC references and both US discs are read-only. Keep game data, APKs, generated native libraries and prepared copies out of commits.

From the workspace root, the focused launcher/route reproducer is:

```sh
set -e
python3 .harness/analysis/check_ui_java.py
c=.harness/uijavac/classes
javac -cp "$c" -d "$c" CE4-fork/port/tests/DoorStateHarness.java CE4-fork/port/tests/RouteHarness.java CE4-fork/port/tests/CampaignStress.java
java -Xmx384m -cp "$c" com.ast.re4decomp.DoorStateHarness
python3 CE4-fork/port/tests/test_door_state_sources.py
java -Xmx384m -cp "$c" com.ast.re4decomp.RouteHarness .harness/alllists/disc/files
```

Use a fresh isolated `etc/emleon0*.esl` copy for `CampaignStress`; do not let checks share mutable fixtures. `check_true_fixes.py` includes a legacy 106-room walk, not proof of the latest full campaign. Keep both USA discs and `Rnd_April_11_B/` read-only. For APK work mirror the exact clean commit to `ci/true-randomizer`, verify the run/artifact, and leave installation/playtesting to the owner.
