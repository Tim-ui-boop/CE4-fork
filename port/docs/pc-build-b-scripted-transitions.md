# Build B: non-door transitions, arrival points and the US disc audit

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). This page records the
> 2026-12-22 audit of every US main-campaign room transition that is not a reciprocal two-way
> door pair, how the PC randomizer handles those rooms, and the consequences for CE4.

Sources: `.harness/analysis/gc_survey.json` (US disc AEV records read by `gc_rooms.py`),
`DoorCatalog.java` (110 reciprocal pairs over 103 rooms), the decompiled room scripts in
`src/st1`, `src/st2`, `src/st3` and `src/game/sce_at.cpp` / `src/game/sce_com.cpp`, and the PC
randomizer data under `Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData/`.
GameCube room codes and areas are used unless marked PC. This is static evidence, not a
captured run.

## 1. One-way door records (AEV kind 1, no matching door back)

| From | To | Meaning |
| --- | --- | --- |
| `r106:03` | `r104` | end of chapter 1-1 (`SceSetChapterEnd(CHAPTER_1_1, 3)`) |
| `r108:00` | `r117` | locked one-way (`key_id=1`, `key_flg=7`): day church → church interior |
| `r10B:06` | `r11B` | end of chapter 1-3 (`SceSetChapterEnd(CHAPTER_1_3, 6)`) |
| `r215:02` | `r229` | Salazar pit drop into the sewer; lands at `(-2290, -15833, 15297)` near the merchant/typewriter, trigger `x -5303..-3803, z 482..1982` |
| `r225:01` | `r226` | end of chapter 4-3 (`SceSetChapterEnd(CHAPTER_4_3, 1)`) |
| `r226:01` | `r227` | giant-statue chase → cargo lift room |
| `r22A:01` | `r300` | end of chapter 4-4 (`SceSetChapterEnd(CHAPTER_4_4, 1)`), fade 2 |
| `r22B:00` | `r220` | end of chapter 4-1 (`SceSetChapterEnd(CHAPTER_4_1, 0)`), fade 2 |
| `r30F:00` | `r315` | bulldozer ride → first-entry cut room |
| `r312:00` | `r311` | small island treasure room (its reciprocal door is `r312:28 ↔ r30D:28`) |
| `r312:01` | `r30F` | small island treasure room |
| `r331:02` | `r333` | final area → jet ski escape |

Two chapter-end doors are ordinary catalog pairs, not one-way: `r21D:12 ↔ r225:00`
(`SceSetChapterEnd(CHAPTER_4_2, 0xC)`) and `r31C:00 ↔ r320:00`
(`SceSetChapterEnd(CHAPTER_5_3, 0)`).

Chapter ends without any door (`door_at_no = -1`; the chapter screen closes and play continues
in the same room): `r105` (1-2), `r117` (2-1), `r11C` (2-2), `r204` (3-1), `r206` (3-3, 3-4),
`r20B` (3-2), `r30C` (5-1), `r316` (5-2), `r330` (5-4).

## 2. Scripted room jumps (`SceAtExecRoomJump` in room code; no door record)

| From → To | Call site | Meaning |
| --- | --- | --- |
| `r120 → r100` | `st1/r120.cpp:99` | new-game intro room |
| `r221 → r22B` | `st2/r221.cpp:528` | after the insect boss elevator, once (`Room_flg[10]`) |
| `r30B → r310` | `st3/r30b.cpp:908` | crane escape drop, pos `(-6200, 0, -26100)`; only way into the truck block |
| `r30A → r316` | `st3/r30a.cpp:254` | lift room, pos `(12717, 2000, 7351)`, ang 1.466 |
| `r316 → r30A` | `st3/r316.cpp:262` | the door area 2 path back to the lift |
| `r331 → r332` | `st3/r331.cpp:90` | mine cart start, pos `(-42000, 15800, 46900)` |
| `r331 → r333` | `st3/r331.cpp:115` | countdown end, pos `(-646166, -12718, -588290)` |

Data-driven jump (`d->roomNo / jumpPos / jumpAng` from the room record):
`src/game/sce_com.cpp:1310` (the `Ele2F` lift) and `src/st2/r225.cpp:579`.

Why the three detached catalog components stay vanilla: `{r30d,r30f,r310,r311,r312}` touches
the map only through `r30B → r310` (jump) and `r30F:00 → r315` (one-way door);
`{r315,r316,r317,r318}` only through `r30F → r315` and the lift jumps `r30A ↔ r316`;
`{r227,r228,r22a}` only through `r225:01 → r226`, `r226:01 → r227` and `r22A:01 → r300`.

## 3. Self-destination door records (same room; position teleports)

- `r10E:04`, `r10E:05` → `r10E` (Part 1 / 2)
- `r200:09` → `r200` (chapter 2-3 end teleport, fade 2)
- `r210:03`, `r210:04` → `r210` (Part 2 / 1)
- `r219:02`, `r219:03` → `r219` (Part 1 / 2)
- `r22A:04`, `r22A:05` → `r22A` (mine-shaft rope up/down)

## 4. Locked door records (`key_id` / `key_flg`, `sce_at.cpp` `sceInLock`)

`key_id` 1 = locked; 2 = locked until the "unlocked with the key" path sets the
`pG->Key_flg[key_flg]` bit.

| Door | To | id / bit |
| --- | --- | --- |
| `r108:00` | `r117` | 1 / 7 |
| `r117:11` | `r118` | 2 / 7 |
| `r118:00` | `r117` | 1 / 7 |
| `r201:25` | `r210` | 1 / 17 |
| `r210:02` | `r201` | 2 / 17 |
| `r206:06` | `r20D` | 1 / 10 |
| `r20D:16` | `r206` | 2 / 10 |
| `r303:02` | `r306` | 1 / 20 |
| `r306:00` | `r303` | 2 / 20 |

These are a different list from the PC randomizer's `KeyItemRequiredSourceDoors`
(see [door restriction data](pc-build-b-door-restriction-data.md)).

## 5. Door exit hooks (`SceAtSetDoorFunc`)

- `r205:00` `r205_RoomExitFunc` — BGM table change
- `r305:01` `r305_RoomExitFunc` — `RsfSet(G_ROOM_ID, 0)`
- `r310:04` `r310_onFlag` — `R310_SAVE_FLAGS |= 0x20000000`
- `r316:01` `r316_exitDoorTo317` — `RsfSet(G_ROOM_ID, 2)` and re-arms the enemy lists
- `r40D:01` (extra modes)

## 6. Arrival `Part`

`pG->Part` in the destination room comes from the taken door record's `next_part_no`
(`sce_at.cpp` stores it to `pG->Part_next`, `game.cpp` assigns it on room load).

Catalogued arrival parts (`DoorCatalog` parts; three pairs only):

- `r205:00` → arrives in `r204` with Part 1 (`r204` checks `room_id_prev == 0x205 && Part == 1`)
- `r209:01` → arrives in `r204` with Part 1
- `r217:01` → arrives in `r214` with Part 1

Further non-zero `next_part_no` values sit on non-catalog ("extra") door records and are read
by the scripts:

- `r217:07` → `r214` Part 2, `r214:08` → `r217` Part 2
- self teleports: `r10E:04/05` (1/2), `r210:04/03` (1/2), `r219:02/03` (1/2)
- `r210:02` (→ `r201`) also carries the key lock `2 / 17`

Scripts reading `pG->Part`: `r10E`, `r117`, `r204`, `r210`, `r214`, `r219`.

## 7. Duplicate door events to the same destination

- `r206`: `0`, `1`, `2` all → `r20D`; plus `5 → r20F` and `7 → r210`
- `r214`: `2`, `3`, `8` → `r217` (`8` carries Part 2)
- `r217`: `0`, `1`, `7` → `r214` (`1` carries Part 1, `7` Part 2)

The PC randomizer ignores `r206 [0,1,2]`, `r214 [8]`, `r217 [7]` as source events.

## 8. Arrival-dependent room scripts (`room_id_prev` / `Part`)

`r102`, `r108`, `r10E`, `r117`, `r118`, `r11B`, `r201`, `r204`, `r206`, `r208`, `r210`, `r214`,
`r219`, `r21D`, `r220`, `r221`, `r225`, `r226`, `r227`, `r22C`, `r300`, `r304`, `r306`, `r30D`,
`r30F`, `r315`, `r318`, `r31A`, `r333` (st4 extras omitted).

Examples: `r225` picks its enemy set from `r21B` / `r21D` / `r226`; `r220` checks for `r221` or
`r22B`; `r221` checks for `r220`; `r10E` re-selects enemies by Part and previous room;
`r204` ↔ `r205` pendulum uses Part 1 / 0.

## 9. How the PC randomizer handles all of this

It is data-driven and never models the room graph. At load (`Room.Parse` 148, `LoadFiles` 166)
a room's door candidates are only the "Door Way (Room Change)" triggers whose event number is
in the room's category allowlist; rooms absent from the four category folders are not loaded
at all. Linking (`CreateTwoWayLink` 173) copies the six `Destination*` values from the shipped
`Return/<room>_<event>_return.txt` files; every other line of the trigger block (lock fields,
exit hooks, identifiers) is preserved. Leftover doors are paired randomly; a lone leftover is
self-linked (same room/event on both ends).

| What | PC handling |
| --- | --- |
| Out-of-pool rooms: `r108`, `r117`, `r200`, `r206`, `r226`, `r227`, `r228`, `r22A`, `r22B`, `r22C`, `r30A`, `r30F`, `r310`, `r31C`, `r320`, `r329`, `r332`, `r333` | not loaded → fully vanilla (single-door staging for `r30a`/`r222`/`r332` is deleted by 358) |
| `r215` (SingleDoorRooms, allow `[0]`) | drop event 2 untouched. The PC room data sends event 2 back into `r215` `(36000, 3000, 3000)`, not to `r229` |
| `r229` (SingleDoorRooms, allow `[2]`) | shuffled as a single-door terminus (possible on PC only because of the `r215` difference above) |
| Chapter / one-way exits | excluded by the allowlists: `r106 [0]` (exit 3 vanilla), `r10B [0,8]` (exit 6 vanilla), `r21D [11,24]`, `r225 [0,6,18]` (exit 1 vanilla), `r220 [1,4]` (event 0 vanilla), `r312 [26]` (events 0 and 1 vanilla), `r331 [0,1]` (exit 2 vanilla) |
| Self-teleports | `IgnoredSourceEvents`: `r10e [4,5]`, `r210 [3,4]`, `r219 [2,3]`, `r206 [0,1,2]`, `r214 [8]`, `r217 [7]`; also absent from the allowlists |
| Key-required doors | `KeyItemRequiredSourceDoors`: `r101:25`, `r118:4`, `r201:33`, `r211:0`, `r306:4`, `r306:5`, `r208:1`, `r20d:16`, `r31b:1`, `r31c:0`, `r30d:1`, `r316:1` — reserved, never drawn or linked |
| Built-in lock bits (§4) | preserved; only `Destination*` lines are rewritten |
| Ambiguous reciprocals | `GuaranteedReciprocalPairings`: `r204:1→1`, `r204:3→0`, `r117:0→4`, `r117:11→0`, `r206:6→16`, `r20d:16→6`, `r210:3→4`, `r214:2→0`, `r214:3→1`, `r219:2→3`, `r219:4→5`, `r329:1→0`, `r329:2→1` |
| Directional rooms | `IsOneWayRoom` + `OneWayRoomRestrictions`: leaving uses `EligibleSourceEvents`, arriving uses `EligibleDestinationEvents`; an empty list means no eligible door (skip, no RNG draw) |
| Ashley / special flag | PC bumps `Offset[52]` to `0x9` when the linked destination is `r113`/`r208`/`r30d`, `0x7` when source or destination is `r11c`/`r11f`/`r203`/`r212`/`r311` or an Ashley room (game meaning not decoded) |
| Missing return file | link refused, except `ReturnBypassIdentifiers` `r332:0` (source updated, destination skipped) |
| Leftovers | random pairs; a single leftover self-links (room/event at both ends) |

PC pool size: ShuffledRooms ≈ 72 room files; categories SingleDoorRooms 16, RegularRooms 24,
TwoDoorOneWayRooms 33, SecondaryOnlyOneWayRooms 4 (`r208`, `r214`, `r316`, `r327`), plus
option-staged files (`r106` message variants, `r101` no-Mendez, `r221` copy,
`r219`/`r317`/`r320`/`r324`/`r326`/`r31b` by option).

## 10. Consequences for CE4 (sewer bug fixed 2026-12-23)

- **Owner-reported sewer bug — fixed.** The door planner used to keep `r229` in its
  single-door side pool (`endsPool` = `r106`, `r10D`, `r229`; `sideSources` = `r101:2`,
  `r11B:2`, `r221:0`). Only a `r229:2 ↔ r221:0` pairing keeps the vanilla sewer; in the other
  two thirds the sewer's only door was wired to the Village farm or dock exit and the Verdugo
  door onto `r106`/`r10D`: walking in landed at the room's door arrival point
  `(19242, -8270, -61845)` (the Verdugo-side door), far from the merchant, and the only way out
  was the way you came. The `r215:02 → r229` drop is not in `DoorCatalog`, so nothing caught
  it. `DoorShuffle` now pins `r229:2 ↔ r221:0` unchanged (it is still claimed and never
  rewritten) and draws only `r101:2`/`r11B:2` against `r106`/`r10D`; `r221:0` is no longer a
  side source, so the annex priority branch is gone and `priority` picks `hall` or `shortcut`.
  `RouteHarness` asserts the pinned unchanged pair on every deal, removes `r229`/`r221` from
  the ends-pool and priority expectations and searches further seeds for the deep Gallery Key
  case (that count is seed luck; the 4×250 door sample no longer hits it).
- **`r106` hidden exit reviewed and kept as-is.** `r106:03 → r104` is the chapter-1-1 exit
  (`SceSetChapterEnd(CHAPTER_1_1, 3)`); the chapter-end task re-executes that door event after
  the chapter screen (`sce_com.cpp:791`). Its trigger zone is far from event 0 (PC corners
  ≈ 162369..163869 / 36158..37658 vs 7025..12916 / -1034..4535), the PC allowlist keeps only
  event 0, and the planner never writes `r106` area 3 (not a catalog socket), so it stays
  vanilla exactly like the PC.
- `r10D` (empty room, no script) is safe.
- The 11 shuffled corridor candidates (`r103`, `r107`, `r10A`, `r11A`, `r30E`, `r325`, `r20F`,
  `r111`, `r213`, `r218`, `r301`) have no scripted or one-way entry.
- Faithful-port checklist: per-room allowed-event lists, ignored source events, reserved key
  doors, pinned reciprocal pairs, PC categories, and leaving out-of-pool rooms vanilla.
- **Parity tables now drive every role (2026-12-23).** `DoorParity.java` holds the full
  `RegularRoomRestrictions`, `OneWayRoomRestrictions` and `SingleDoorRestrictions` tables in
  US areas (remapped rows marked), plus a `SEAM` table for sockets the PC data does not list
  (r102:1, r108:1/3, r11B:0/2, r206:5/7, r300:0, r30C:0/1, r31A:1, r329:0) and a
  `DEVIATIONS` table for reviewed sockets the symmetric two-way model uses although PC's
  source/destination split would not. Every `Campaign` role is now built from those rows;
  `DRAWN_REGULAR`/`DRAWN_DIRECTIONAL` keep the PC draw order. `r31C` now carries the PC
  direction (destination 1, source 0), `r31D` is a Regular room [4,5,8], `r10B`/`r225`/`r306`/
  `r31B`/`r320`/`r305`/`r329` match their PC rows.
- **Deviations reconciled.** `r211:0` is no longer rewritten: it is pinned to its vanilla
  `r213:0` pair and the required passage now leaves `r213` at its PC-eligible source `r213:1`
  (r213 leaves the drawable pool because both its sockets are claimed). `r101:1` is no longer
  treated as a source: the farm return is `r105:1 -> r101:1` (PC source r105:1) and `r101:1`
  stays a listed US seam/deviation. `r214:0` stays the passage arrival as a listed deviation
  because the PC destination event 3 is a forced source pair with `r217:1`. `r118:1`/`r118:3`,
  `r211:1`/`r211:2` and `r112:0` keep their US seam meaning and are listed in `DEVIATIONS`.
  Every deal still refuses a changed link on an ignored, reserved or guaranteed-pair socket
  (`KEY_LOCKED_DEVIATIONS` is now empty).
- **PC pair rule enforced (2026-12-23).** `DoorParity.checkLinks` now applies PC's real
  link rule to every changed pair: one end must be an eligible source event of its room and
  the other an eligible destination event. Ignored source events and reserved key doors are
  refused outright; `GuaranteedReciprocalPairings` no longer blocks linking because PC uses
  it only when rebuilding Return files. All rows listed as `DEVIATIONS` were reconciled:
  r214 arrivals use event 3, r118 arrives at 3 and leaves through 1, r211 arrives at 1 with
  trials on 2/3, r101:1 and r112:0 stay vanilla, and the r214:3/r217:1 relation follows the
  tables. `PINNED` holds only r31d:4 (r31a/r31b wing connectivity) and r211:0 (reserved key
  door).
- **Wing batch (r31c/r31d/r31b/r31a).** `r31c:0 <-> r320:0` stays the crest-locked exit,
  `r31a:1 <-> r31b:0` and `r31b:1 <-> r31d:4` are pinned unchanged, and the endgame chain gets
  its PC-eligible entry: a required `crest` segment links the PC source `r305:0` to the PC
  destination `r31c:1` (both stage 3, so same-stage mode accepts it). This is the first deal
  change that uses the blocked-partner model: `r304:1 -> r305:0` and `r31d:5 -> r31c:1` stay
  vanilla one-way edges. `r31d` is **not** yet in the drawable corridor pool: putting it in
  random segments breaks two assumptions of the current route model (the corridor-chain walks
  in `RouteHarness` and `ItemShuffle`'s mine-approach `pathTo(0x225)` check when r31d lands in
  the mine segment). That is the remaining follow-up for full `r31d` parity.
- **Transitions modelled and the truck block drawn (2026-12-24).** `DoorParity.TRANSITIONS`
  transcribes the non-door campaign edges of §1 and §2 for every room that owns a
  `DoorCatalog` port (15 edges: chapter-end and one-way door records `r106:03 -> r104`,
  `r108:00 -> r117`, `r10B:06 -> r11B`, `r215:02 -> r229`, `r225:01 -> r226`,
  `r226:01 -> r227`, `r22A:01 -> r300`, `r22B:00 -> r220`, `r30F:00 -> r315`,
  `r312:00 -> r311`, `r312:01 -> r30F`, and the jumps `r221 -> r22B`, `r30B -> r310`,
  `r30A <-> r316`; the jumps into `r120`/`r333` stay outside the catalogue graph). The deal's
  reachability proof adds them to the vanilla component (both ways, so the three detached
  clusters merge into the 103-room r100 component) and to the dealt graph in their real
  direction. The proof is still strict: every room must reach the whole component from
  either side, so no deal may leave a room without an entrance — PC's own generator skips
  that check, CE4 keeps it.
  With the truck block attached, the PC-vetted `r30d` (TwoDoorOneWayRooms/NeedAshley,
  arrival 0, source 28) and `r311` (Special, arrival 8, source 0) join the drawable pool and
  the socket chooser now applies PC's eligible source/destination filter (`r30d:1`, the
  reserved key door, is never picked). Drawing `r30d` rewrites its socket 28 and thereby
  removes the only entrance of `r312` (Small Merchant Room, PC SingleDoorRooms), so `r312`
  joins the single-door side-terminus pool with `r219:0` (the Grail room's return door) as
  its PC source; `r105:1` is rejected because it is the two-way attachment of the
  `r104`/`r105` valley pair, and `r305:1`, `r309:1`, `r30B:0` are the locked-door-room
  approach, the lift-room return and the waste lock crossing. No free stage-3 PC source
  exists, so same-stage mode keeps `r30d`/`r311`/`r312` vanilla.
  Still anchored: `{r315..r318}` (`r316`'s source 1 is a reserved key door, `r317` is the
  Krauser knife arena, `r318`'s single door has no free PC source) and `{r227,r228,r22a}`
  (out of the PC pool). `ItemShuffle.floorSupplies` gained `r311`'s survey floor slots
  (0x80, 0x82, 0x83). Verified 2026-12-24: `RouteHarness`, `CampaignStress` (200 seeds per
  mode, 0 refusals), `check_true_fixes` (106/106 rooms reachable, 78 rewired door ends) and
  the full 13-check set.
