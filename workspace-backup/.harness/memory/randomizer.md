> **2026-12-09 historical-file notice:** this topic file is early project
> history, including a superseded door-spine design. Do not use it as current
> status or revive its removed designs. Read `.harness/memory.md` and
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` first.

as a free item area (`spineKeyHost`). Target 24 rooms,
  minimum 14.
- Branches: every room still free (up to 6 parents per room) is hung on the path, so nothing is abandoned.
- `spineLink()` writes **both ends** and tries every door combination (up to 4x4) before giving up; a link is
  kept only when `reach(graph)` still contains the whole 97-room vanilla set.
- `spineArrival(returnDoor)` = `returnDoor.pair.orig` (position+part of the partner that pointed into the room),
  with stage/room replaced by the target room. This is the "arrival payload belongs to the target room" rule.
- 12 attempts per seed from the vanilla snapshot, then a readable refusal (`doors.txt`) instead of a broken map.
- `settle()` (shared by both modes): placeKeys, reachability, unproven gates, log, one-room-at-a-time writes,
  marker 0240, snapshot. Log adds `spine (N rooms): r100 -> ...` and the branch count.

### Offline proof (analysis/spine_check.py, run on `.harness/analysis/gc_survey.json`)
- Classification: 127 rooms, 97 vanilla reachable; regular 45, gated 17, reserved 14, scripted 31,
  single 13, oneway 5, locked 2.
- 20/20 seeds: reach **97/97**, 0 chapter doors moved, 0 pinned links moved, every gate room has a host before
  it. Spines came out **14-21 rooms** with **34-77 links** (spine + branches). Not the PC's 26, because a
  strict 97/97 rule forbids cutting the sole entrance of a room; a 24-room chain exists but wedges.
- Timing: Python ~2 s/seed for 12 attempts; Java will be faster per check but this is the slowest button now.

### Known limits / watch on device
- r226 and r333 have **no re-pointable door** (one-way/locked), so they can never be branches.
- The spine keeps unused doors vanilla, so old shortcuts still exist next to the new path — that is deliberate.
- Device test order: `Restore original rooms` -> `Collect rooms for the randomizer` -> **Shuffle with a spine
  (recommended)** -> read `randomizer/doors.txt` (verdict, spine line, unproven gates) -> play.
- If a seed refuses ("no main path of 14 rooms keeps every room reachable"), that is a retry, not a crash:
  press the button again or change the seed.


### 22.11.2026 — second device test: every seed rejected, fixed in aae83e82

**Symptom** (logcat, seeds 05:44-05:45Z): every press of "Shuffle with a spine" was refused with
`only 2|5|90..96 of 97 rooms stay reachable`; the attached doors.txt showed a 24-room spine, 79 links, reach
**5/97** and 30 "unproven" gates (they were simply unreachable). Pair shuffle unaffected.

**Cause**: `r100` has exactly one door and that door is the only way into the whole first chapter. The spine
keeps the opening link `r100 -> r101` vanilla, but its door was left in the `free` list, so the branch phase
attached `r10c` to `r100` and consumed it (`r100 area 0: r101 -> r10c`). Result: the first chapter is gone from
the walk, and every later check still "passed" because the map was already cut at the root.

Second, smaller flaw: the per-link proof only looks at the map at that moment. A later link can undo an earlier
one, and the runtime reported those as rejected seeds.

**Fix** (aae83e82, CI run 44833042188 green):
- `spineAttempt` removes the opening link's two doors from the pool before any link is built
  (`free.get(START)` and `free.get(first)`, dropping doors whose dest is r100 or r101).
- `shuffleWithSpine` proved the finished map once more (`universe ⊆ reach(graph)`) and retries instead of
  writing/logging a broken one.
- Offline replay `.harness/analysis/spine_check.py` re-tuned to the same rules: **20/20 seeds**, reach 97/97,
  spines 16-23 rooms, 25-77 links, 0 chapter/pin moved. Per-link proof restored after testing an
  unvalidated variant (it collapsed 19/20 under the scored ordering — do not drop it).

**Lesson**: a "free door" pool must reserve every link the generator relies on, not just the ones it writes.
`r100`'s single door is the canonical trap; check the same for any future entry point (chapter spawns, r120).


### 22.11.2026 — third test: the coverage test was inverted (1d41e467)

**Symptom**: after installing aae83e82 (confirmed: installed base.apk 24,699,517 bytes, byte-identical to that
run's artifact), every seed still ended in the `settle()` rejection `only 90 of 97 rooms stay reachable`, and the
log's door table was a real map with 7 rooms cut off.

**Cause**: the guard was written the wrong way round, twice:
`universe.containsAll(reach(...))` asks only "does the walk reach any room the disc never reaches?" A map that
loses rooms is a **subset** of the universe, so the test can never fail. 90 ⊂ 97 -> always true.
The correct test is `reach(...).containsAll(universe)`.

**Where fixed (1d41e467)**:
- `spineLink()` per-link proof;
- the whole-map proof before `settle()` is called;
- `shuffleAll()`'s swap acceptance (line ~598), which had carried the same inverted guard since the pair
  shuffles were written. It only ever rejected walks reaching rooms *outside* the vanilla set; pair swaps
  happened to keep reach intact, which is why the device never showed it there.
- `SPINE_TRIES` 12 -> 20 (strict proof now refuses more links; offline first success took up to 10 attempts).

**Rule for the future**: this check is the single most important line in the randomizer. Always write it as
`reach(...).containsAll(universe)` and cover it with a test that builds a map with one lost room and expects a
refusal. `.harness/analysis/spine_check.py` uses `universe <= after` (same meaning) and passes 20/20 with
spines 16-23, reach 97/97.


### 22.11.2026 — playable run, two new findings (boat + room_id_prev class)

**Boat (fixed in 6ebb2716, CI run 44843300464 green)**: `R11bInit` places the boat at pier 0 only when
`room_id_prev == 0x10D && !SYS_LOAD_GAME`, updates `room_id_prev = 0x11B` afterwards, and dereferences
`r11b_work->boat` straight after `EmSetFromList2(0x3C, 0)`. A shuffled door into the lake comes from a room the
script never expects, so the boat lands on the other pier / is not created, and patch 0241 turns that into "no
boat" (no crash). Seed 1837503677565814021 had r11b -> r10f/r205/r332 instead of vanilla r10c/r10d/r11a.
Fix: `KEEP_VANILLA_ROOMS = {"r11b"}` joins `roomPinned()`; its three doors and every link touching them stay
vanilla. Log line now says "the shooting range, its merchant rooms and the lake boat".

**The general class**: 28 room files read `pG->room_id_prev` (r102 r108 r10e r118 r11b r201 r204 r206 r208 r210
r219 r21d r220 r221 r225 r226 r227 r22c r300 r304 r306 r30d r30f r315 r318 r31a r333 r405 r40a). Any room in
that list whose behaviour depends on the room it is entered from is a candidate for the same breakage — that is
the plausible cause of "props/enemies not showing up", not the door bytes themselves.

**How the PC randomizer handles it** (workspace `Rnd_April_11_B/RE4_PC_Randomizer`): per room it edits four
tables — AEV (doors), ITA (items, floor + enemy-held), **ESL** (enemy spawn list, via `StrictEslOutputs/*.txt`
offsets) and ITM/MDT (item models, `Tools/MDT/r100_he|r100_its|r100_she|r106_cabinet/0000.MDT`,
`Tools/RandoITM_Full.ITM`). It randomizes enemy *types* (profile: randomizeEnemies, extra-enemy toggles) and
enemy drops, never moves room geometry, and ships room-specific fixes (`NewEnemyBlocks/r207_block.bin`,
`EmUdasFiles/em32|em3f.udas`, `StFiles/r324/r324.udas`, `Exclusions.txt` for immortal/no-drop enemies such as
0x18 merchant, 0x00 none, 0x2A traps). Lesson: rooms that break get a targeted exception, not a general rewrite.

**Next**: decide per room_id_prev room whether to pin it, or to allow only its vanilla predecessor to reach it.


### 22.11.2026 — model-merge spike (r102)

Question from the user: can model loading be fixed the way the PC randomizer does it (merged model pack)? Answer so far:

- `ItemShuffle.buildPack` already implements a merged ITM pack (copy BIN+TPL spans, rebuild the id/bin/tpl tables,
  32-byte aligned). It is off because a rebuilt pack crashed `cModel::modelInit` in r103 on 20.11.
- `analysis/model_extent.py <iso> <stN/rNNN.das>` prints per-model spans and flags `DATA PAST THE SPAN`.
  Measured today: **st1/r102 (16 models), st1/r100, st1/r103, st1/r105 — no flags**. So for these rooms the blobs
  are self-contained and copying them is structurally sound; the old crash was probably pack layout or r103's
  script asking for item 0x89, not the model data.
- Scope: ITM is the **pickup item model pack** only (`cItmSys`, 0x100 entries, `ItemGetBinTplAddr`). Enemies and
  props (boat, cabinets) load through the room's character/prop model tables — the PC randomizer's per-room
  `MDT/` folders (`r100_he`, `r100_its`, `r100_she`, `r106_cabinet`) exist for exactly that. Merging ITM does not
  fix enemies or the boat; the boat was a `room_id_prev` script issue and is handled by pinning r11b.
- Next: wire a test mode that rebuilds **r102's** pack with one foreign item model and check in-game that the
  item appears; if it does, the same builder can serve all rooms (per room or one global pack + a load hook).


### 22.11.2026 — the missing enemies/props cause: the enemy list only reloads forwards (patch 0242)

`src/game/stage.cpp readEmList()` reads `pG->Em_list` from one of **eleven** files
`etc/emleon00..07.esl`, `etc/omake00..02.esl`, each shared by a group of rooms (`checkEmListNo`):
st1 early = 0, st1 late = 1, village = 2/3 (2 until the church bell), castle = 4/5 (4 from r211 on),
island = 6/7, Ada/others = 8..10.

The guard was `if (no > g->em_list_no || new game || save kind 3 || debug) { re-read }` — it only reloads when
the room is in a HIGHER group, because vanilla only walks forward. A shuffled door into an earlier group
therefore keeps the other group's entries in `pG->Em_list`; `EmSetFromList` filters every entry by
`d->room == stage_no/room_no` and finds none, so the room spawns no enemies and no Em_list prop. The lake boat
(`R11bInit` -> `EmSetFromList2(0x3C, 0)`) is exactly one of those props, so pinning r11b alone could not
guarantee the boat: entering it from a stage-2 group never reloaded list 1.

**Fix**: `port/whole/patches/0242-em-list-backwards.patch` (applied by the glob in `port/whole/CMakeLists.txt`,
`patch -p1 --forward`) changes `no > g->em_list_no` to `no != g->em_list_no`. Same group still skips the read;
rooms with `checkEmListNo == -1` untouched; cost is one small DVD read when a room change crosses a group
boundary backwards; killed list enemies reset when their group is re-read (they already did on a forward
change into a new group). One-token change, no lines added, so the prepare step's recorded sites stay put.

**Consequence for the design**: this is the general cause behind "enemies/items look empty" on a shuffled map,
not the door bytes and not the models. Watch after the build: rooms entered "backwards" must repopulate, and
the boat must exist when the lake is entered from anywhere (still with vanilla lake doors).


### 22.11.2026 — r10f (cable car) pinned; two fixes in one build (run 44955300355)

**r10f is not fixed by 0242** (the enemy-list reload). Its gondola is scripted, not an Em_list prop:
`R10fInit` creates ten `cObjGondola` objects from the room archive (`ROOM_ARC_PTR(pG->pRoom, 0x23/0x24)`), binds
`SceAtDataSet_exec(7/8, r10f_GondolaGetOn)` and `9, r10f_GondolaGetOff` (the get-off area only while
`RsfCheck(G_ROOM_ID, 0) == 0`, i.e. ride not done), and its door handlers carry the neighbour they belong to
(`r10f_DoorClose(0x11D)` / `(0x11E)`). Seat positions and sides (`posA[side]`) come from the get-on area (7 =
side 0, 8 = side 1). A shuffled arrival leaves the ride half-done — the phone showed the gondola needing two
rides before the Mendez-eye gate (area 19, item 0x3D) and the castle door (area 2 -> r200) answered.
Fix: `KEEP_VANILLA_ROOMS = {"r11b", "r10f"}` — its four doors (r11d/r11f/r200/r11e) and every link touching
them stay as the disc has them. The eye gate itself was never moved (gates are not shuffled).

**Test plan for run 44955300355** (ESL reload + r10f pin):
1. Restore original rooms -> Collect -> Shuffle with a spine; doors.txt should say PLAYABLE, 97/97.
2. Walk BACKWARDS across a group boundary (castle -> village, or island -> castle): the room entered must have
   enemies again, and crates/barrels must be breakable and drop their item (before 0242 these rooms were empty).
3. Lake: cross and come back; the boat must be at the pier.
4. Cable car: one ride must be enough; then the Mendez-eye door opens the way to the castle.
5. Anything still empty: note the room name from the doors.txt table and tell the developer - that room then
   joins KEEP_VANILLA_ROOMS the same way.

Note: crossing a list boundary backwards re-reads the ESL, so killed list enemies of that group respawn (they
already did when moving forward into a new group). Rooms with `checkEmListNo == -1` keep the old behaviour.


### 22.11.2026 — player-facing room pins (commit d5ed0267, CI run 44957422518 green)

The user asked for check boxes to keep rooms vanilla themselves, for doors now and for items/enemies later.

- New class `RoomPins.java`: reads/writes `<data>/randomizer/pins.txt`, one line per pin `"<kind> <room>"`,
  kinds `doors`, `items`, `enemies`. `rooms(root)` lists the collected sidecars (r10f.das.raw -> r10f).
  `save()` rewrites one kind and keeps the others.
- Launcher: buttons **"Rooms kept vanilla: doors"** and **": items"** open an AlertDialog with
  `setMultiChoiceItems` over the collected rooms, plus Save / Clear all / Cancel. A background thread reads the
  lists first; pins are stored at Save.
- `DoorShuffle`: `userPinned` is loaded at the start of both shuffle entry points; `roomPinned()` also returns
  true for user pins, so a pinned room keeps its doors, no link touches it, it is never a spine step, and
  `placeKeys` will not put a progression item into it. Both logs name the pinned rooms.
- `ItemShuffle`: slots of pinned rooms are removed from `movable`, so their items stay on the disc's spots and
  nothing new lands there.
- `analysis/check_java.py` now compiles DoorShuffle **and** ItemShuffle **and** RoomPins (one `serial` warning
  from `Sources` is expected).
- The built-in pins (r11b, r10f, range rooms, chapter rooms) are separate and always apply; user pins are extra.


### 22.11.2026 — r208 water hall, r30a lift; why the map looks like a chain

**r208 (water hall)**: the script only runs the crank/moat/bridge sequence for Ashley when
`pG->room_id_prev == 0xFFF` (i.e. entered from a chapter, not through a door) and Ashley is with the player
(src/st2/r208.cpp:276). A shuffled arrival puts the player at the far end and skips the whole sequence (reported
on the phone: "spawns you at the exit"). Added to KEEP_VANILLA_ROOMS.

**r30a (CORRECTED 22.11.2026)**: the earlier note that it teleports Leon to the sewer in normal play was
WRONG. `SceAtExecRoomJump(0x316, ...)` sits in `R30aEventS00`, which `R30aInit` only schedules when
`SCF_R316_TO_R30A_CUTBACK_EVENT` is set (coming back from r316 in the escape phase) and `RsfCheck(G_ROOM_ID,0)
== 0`; an ordinary visit runs `r30a_initElevator()` and area 3 = `r30a_execEvent10` instead (areas 1/2 drive
`r30a_moveElevator`). r30a is the island **lift/elevator room**; it was pinned for the lift and then unpinned
with r309 by the player's decision (below). The player's "one way door" was r309, and its cause is still
unexplained (no script jump on a normal visit; likely the physical drop/direction of that connection).

KEEP_VANILLA_ROOMS is now `{r11b, r10f, r208}` (lake boat, cable car, water hall). r30a and r309 were **unpinned
by the player on 22.11.2026**: one-way/sequence-prone rooms are not solved by a growing vanilla list, the item+door
deal is supposed to handle them.
`analysis/spine_check.py` RESERVED mirrors it.

**Map shape** (why so few branches): usable doors per reachable non-reserved room = 0 doors: 2, 1 door: 18,
**2 doors: 41**, 3 doors: 13, 4: 3, 5: 2. A spine step uses one door to enter (return) and one to leave, so the
41 two-door rooms cannot host a branch at all - branches can only hang from the 18 rooms with 3+ doors. That is
the disc's own shape, not a bug: seed -5058498438280937792 produced 60 links, 47 of them branches, 62 of 97
rooms used, but most branches are one-room stubs. To get longer side paths the branch phase should chain 2-door
rooms as pass-throughs instead of preferring single-door tips (future tuning, `spineAttempt` branch loop).


## SESSION SUMMARY — 22.11.2026 (read this first in the next chat)

### State
- Repo `Tim-ui-boop/CE4-fork`, branch **feature/offline-randomizer**, CI mirror `ci/randomizer-sidecar`
  (workflow builds `master` + `ci/**`). Clone `CE4-fork`. `gh` needs `--repo Tim-ui-boop/CE4-fork`.
- **Tip `95738e24`, CI run `44961952769` green.** Artifact `CubeEvil4-core-debug-apk` (~24.7 MB).
- Pair swap still available as the second door button; spine is the recommended one.
- `analysis/check_java.py` now compiles DoorShuffle + ItemShuffle + RoomPins against a Log stub.
  `.harness/analysis/spine_check.py` replays the spine rules offline on `gc_survey.json` (20/20 seeds, 97/97 rooms).

### Door spine (works, played on device)
Ordered main path from `r100`, branches hung on it, then doors written. Every link proved against the whole map
(`reach(...).containsAll(universe)` — the correct direction!), 20 attempts per seed, final map proved again
before writing. The pair-swap guard had the same inverted test since it was written and was fixed too.

Lessons paid for on the phone:
1. `r100` has ONE door (the opening link). It must be reserved or the branch phase steals it and the first
   chapter is unreachable (seen: 5/97).
2. The coverage test was `universe.containsAll(reach)` — never fails, because a lossy map is a subset.
   The right test is `reach.containsAll(universe)`. **Never invert it again.**
3. `readEmList` only reloaded the ESL when the room's list number was HIGHER. Eleven shared lists
   (`etc/emleon00..07.esl`, `etc/omake00..02.esl`), numbered by story order. Walking backwards kept the other
   group's `pG->Em_list`, `EmSetFromList` filtered every entry out by room → **no enemies, no crates, no
   Em_list props**. Patch `0242-em-list-backwards.patch` changes `>` to `!=`; cost is one small DVD read when a
   room change crosses a group boundary backwards; killed list enemies of that group respawn (as they already
   did when entering a new group forward).

### Rooms that must stay vanilla (built-in `KEEP_VANILLA_ROOMS`)
- `r11b` lake boat — `R11bInit` picks the pier by `room_id_prev == 0x10D` and dereferences the boat; guard 0241
  turns a miss into "no boat".
- `r10f` cable car — scripted gondola (get-on areas 7/8, get-off 9 only while `Room_flg` bit 0 clear), door
  handlers carry expected neighbours `0x11D/0x11E`; needed two rides before the Mendez-eye door answered.
- `r208` water hall — runs the crank/moat/bridge sequence only when `room_id_prev == 0xFFF` and Ashley is
  present (`src/st2/r208.cpp:276`); a shuffled arrival drops the player at the far end and skips it.
- `r30a` and `r309` are **not pinned** any more (player's decision): keep their doors shuffled. The lift and the
  one-way feel are left to the item+door deal rather than to room exceptions.
Plus the older built-ins: range `r22c`, merchants `r207 r211 r223 r303 r31d`, chapter rooms `r106 r10b r200
r21d r225 r22a r22b r31c`, `r120`.
**Scripted room jumps** (`SceAtExecRoomJump`): `r120 r221 r225 r30a r30b r316 r331` — seven files contain one,
but each is gated by a story flag or event (r30a's only on the r316 cutback), so they are NOT normal-play
one-way edges. Our reachability graph still does not model them; do not treat a grep hit as proof of a jump.

### Player-facing room pins (shipped in d5ed0267)
Launcher buttons **"Rooms kept vanilla: doors"** and **": items"** → check-box list of the collected rooms →
`<data>/randomizer/pins.txt` lines `"<kind> <room>"`, kinds `doors`, `items`, `enemies` (enemies reserved for a
future enemy randomizer). Door pins: room keeps its doors, no link touches it, never a spine step, never takes a
progression item. Item pins: those rooms leave the item pool entirely.

### Known limits measured
- Usable doors per reachable non-reserved room: 0 doors 2, 1 door 18, **2 doors 41**, 3 doors 13, 4 doors 3,
  5 doors 2. Spine steps need 2 doors (enter+leave), so 2-door rooms cannot host branches → maps read as a chain
  with one-room stubs (seed example: 60 links, 47 branches, 62 of 97 rooms used).
- ~30 gates report "unproven": the key stays in the room it opens. `placeKeys` only moves a key when its vanilla
  room is not reachable at that moment, and the loop stops when a full round places nothing.
- Item models: `ItemShuffle.buildPack` (merged ITM pack) exists but `MERGE_MODELS = false` (crashed
  `cModel::modelInit` in r103). `model_extent.py` measured **no "data past the span"** for r100, r102, r103, r105 —
  so the blobs are self-contained and the old crash was probably pack layout / r103's script asking for 0x89.
  PC does it with one global `RandoITM_Full.ITM` (12 MB) plus a loader hook.
- ITM covers **pickup items only**; enemies/props use the room's character/prop model tables (the PC's per-room
  `MDT/` folders exist for that).

### PC randomizer reference (workspace `Rnd_April_11_B/RE4_PC_Randomizer`)
Per room it touches four tables: AEV (doors), ITA (items, floor + enemy-held), **ESL** (enemy spawn list, edited
by offsets in `StrictEslOutputs/*.txt`), ITM/MDT (models, `RandoITM_Full.ITM`, `MDT/r100_he|r100_its|r100_she|
r106_cabinet`). Per-room fixes: `NewEnemyBlocks/r207_block.bin`, `EmUdasFiles/em32|em3f.udas`,
`StFiles/r324/r324.udas`, `Exclusions.txt` (immortal/no-drop enemies: 0x18 merchant, 0x00 none, 0x2A traps).
It randomizes enemy types and enemy drops, never moves room geometry. Lesson: broken rooms get targeted
exceptions, not a global rewrite.

### NEXT TASK (user's decision, 22.11.2026) — rewritten at handoff

**Randomize items and doors together** — the full item pool (floor + enemy-held + the plot/key items), not just
gate keys, dealt in the same pass as the doors, with an ordering proof so a run is never unsolvable. That is what
lifts the current "30 unproven gates" limit (the PC author says the same: door randomization is capped without
item randomization).

**And it replaces room pinning as the answer to sequence trouble**: the player explicitly unpinned r30a and r309
and asked that one-way/sequence-prone rooms stop growing `KEEP_VANILLA_ROOMS`. `KEEP_VANILLA_ROOMS` is now only
`{r11b (boat pier by room_id_prev), r10f (cable car), r208 (water hall/Ashley)}`; the player's own ticks in
`randomizer/pins.txt` remain the escape hatch for anything else.

Steps to plan:
1. Model scripted room jumps honestly in the check: seven files contain `SceAtExecRoomJump` (r120 r221 r225 r30a
   r30b r316 r331) but each is flag/event-gated — do not assume a jump; treat a room's *geometry* one-way
   (r309 -> r30a drop) as unmodelled and say so in the log instead of pretending 97/97 means walkable.
2. One pass: choose the door map, then deal items (including keys) into rooms **reachable before** what they
   unlock, reusing `ItemShuffle`'s model-aware slot rules and `placeKeys`'s held-set idea.
3. Prove solvability offline (seed replay: every gate key obtainable before its gate; no item behind its own gate).
4. Keep the room pins (doors/items) as a player option, not as a fix.

Open questions for the user: whether quest items may cross chapters at all, and whether the shuffle should keep
the disc's item count per room (as now) or allow more/fewer items per room.


## 22.11.2026 — the combined deal (one pass, proven by walking)

Player decisions (final, do not re-litigate):
- **Plot/key items move freely across chapters** — "key item" means plot-important item, not a key shape.
  Everything crosses; that is how the PC combo randomizer behaves.
- **Maximum variety**: a real pool deal (rooms may gain/lose items), the total count of each item id unchanged.

### The bug that caused the softlocks (found and fixed)
`DoorShuffle.spineAttempt` wired doors **one socket at a time**. Repointing A's door to B left the door
that used to lead back to A still pointing at A, so A no longer had a door to it: every leftover is a
one-way link (~30 new per map). `graph(rooms)` then *bridged* those one-way links (added the reverse
edge) and the guard `reach(...).containsAll(universe)` tested that fictional graph. Measured: an accepted
spine seed could be forward-walkable in **10 of 96 rooms**. That is what trapped the player in r309/r30a and
the water hall. The "97/97 reachable" claim in old logs meant "reachable if you pretend one-way doors work
both ways".

Vanilla really is 96/96 forwards (r22b needs one of the disc's own 12 one-way doors walked backwards).

### The shipped design (`DoorShuffle.dealAll`, button "Deal items and doors in one pass")
1. **Whole pair swaps**: A<->B and C<->D become A<->D and C<->B (payload Dest objects exchanged), so every
   link stays two-way. Partner doors are found by *where they point now* (`leadsBack`), never by the stale
   `door.pair` pointer — that is what broke an earlier hand-rolled swap test (107 one-way links).
2. **Guard is strictly forward**: a swap is kept only when `reach(directed(rooms), allGates).equals(forward)`
   — nothing lost, nothing opened that the disc keeps closed. `adj` must be rebuilt inside the loop because
   the swap mutates dests.
3. **Full pool deal**: pieces = every item area in the forward rooms (floor and enemy-held), permuted;
   gate items pulled in front of their gate, preferring empty areas, else trading places.
4. **Gate item must lie on the floor to count** (`holder == null && !piece.hidden()`); if it rides an enemy or
   sits behind a flag it is *moved* to a floor area instead of being called obtainable.
5. **Model merging on** (`ItemShuffle.writeDeal` → `write(..., merge=true, clearEff=true)`), per room, so an
   item the disc never put in a room appears there. Aura/glow is `eff_type 0x80 = 0` → the engine calls
   `sceAtCheckItemEffectCol` itself (verified in src/game/sce_at.cpp:3275/3493/4107).
6. **Proof by re-reading the files**: after writing, `scan` + `link` again and walk-with-collection to a
   fixpoint. Verdict in `randomizer/doors.txt`: PROVEN / NOT PROVEN. Log names what is not modelled: locked
   doors (key_id 1/2 = lock kind, key_flg = script flag — NOT an item), one-way geometry, SceAtExecRoomJump,
   Ashley (patch 0240).

### Verification
`.harness/analysis/deal_check.py` (new, mirrors the Java): strict guard, 6/6 seeds **96/96 rooms, 30 gates
satisfied**, ~1700–1900 swaps kept, one-way links 12→13. `javac` (check_java.py) clean on the three classes.
CI run **44971376158** on `ci/randomizer-sidecar`, commit **49501500**.

### Still open
- Playtest the rooms that broke: r309, r30a, water hall, lake, gondola.
- Watch merged ITM pack sizes (room bytes grow; MODEL_CAP 512 KB per model).
- Enemy-carried items are in the pool now; a gate item is never *placed* on a holder.
- `shuffleWithSpine` + `shuffleAll` (pair swap) buttons kept as comparison; spine is labelled "can leave
  one-way traps".


## 22.11.2026 (2) — PC-style spine shipped

Studied the PC tool's own data instead of guessing. `RE4RND_v2/Tools/DoorRandomizerData` contains the whole
door model: `MainPathRooms.txt` (ordered 25-room path), `PathSegments/`, `RegularRooms/`, `SingleDoorRooms/`,
`TwoDoorOneWayRooms/{NeedKey,NeedAshley,Special,Reserved}`, `SecondaryOnlyOneWayRooms/{NeedAshley,BreakPath,
ForSaddlerPathOnly}`, and `Return/` = the arrival payload precomputed for every (room, area, target) pair.

**How PC really works:** it permutes *arrival payloads* (dest position/stage/room/part as one unit), and writes
the return end itself — that is what `Return/` is for. Measured on our survey: naive payload permutation with a
forward-only guard keeps 96/96 reach but produces 238 one-way links, because each door needs its target's return
door repointed. Pair swaps keep it at 12–13. **We cannot inject return triggers (their DLL/aev trick), so both
ends must be real doors here — that is the one unavoidable divergence.**

**Shipped:** `DoorShuffle.dealSpine` (button "Deal items and doors, PC-style main path (proven walk)").
- classes from the disc: reserved / need key / need item / single / regular / hub
- main path grown from r100 by spending one socket at the current room + one at the next; prefers the disc's
  neighbours, otherwise hops anywhere (PC list hops between areas); a one-socket room may only end the path
- branches: grow from the host with the most spare sockets to the unwired room with the most of its own
- each wired socket gets an arrival payload that already arrives in its target room (our `Return/`), reserved
  rooms keep theirs; leftover sockets duplicate an existing link (no new shortcut)
- guard: `reach(directed(rooms), allGates).equals(forward)` — exact equality, forwards only
- then the same item deal as `dealAll`, then re-read + walk proof; verdict in `randomizer/doors.txt`

Bugs caught by the model first: a "reserved" class that also *excluded* rooms from wiring stranded 17 rooms;
r22b (one-way drop) has no arrival payload, so it is arrived into at its own door position.

**Verification:** `.harness/analysis/spine_deal.py` 10/10 seeds, 96/96 rooms, 30 gates, main paths 14–22 rooms.
`deal_check.py` (pair-swap deal) 6/6 seeds. `javac` clean. CI run **44973787514**, commit **26711b5d**.

**Buttons now:** deal-spine (new, PC shape) · deal (pair swaps) · spine (old, one-way traps) · pair shuffle ·
item shuffle · room pins.


## 22.11.2026 (3) — the "refused every seed" bug, found and fixed

Player ran the new PC-style spine (build 26711b5d) and got "refused seeds" with an empty logcat. Two bugs,
both mine:

1. **Kept rooms were cut off.** `roomPinned()` also covers `KEEP_VANILLA_ROOMS` (r11b r10f r208) and the
   player's own pins, so `kindOf` classified them `KIND_RESERVED`, and `applySpine` **skipped** reserved rooms
   entirely. But the plan still routed *through* them: their own doors stayed vanilla while neighbours were
   re-pointed away from them, so they dropped out of the walk and the strict forward guard (exact equality)
   rejected every attempt. Offline: 89/96 reachable, 0/30 seeds pass.
   **Fix:** a kept room is now a **leaf** (`KIND_KEEP`): one entrance is wired in, its own doors are never
   written. "Reserved" is back to the PC meaning (chapter spawns + pinned puzzle rooms: payloads kept but
   still wired in). `socketsOf` returns 1 for KIND_KEEP.
2. **Main path too short:** the "long enough" test used `size()+1` against `PATH_MIN`, so it stepped onto a
   one-socket dead end at the penultimate step and stopped at 5 rooms. Now `size()`.
3. **Refusals were unlogged.** `dealSpine` returned refusal strings to the toast with no `Log.i`, so an empty
   logcat hid the reason. Now every refusal goes through `refuse(String)` → `Log.i(TAG, why)` then returns.

Verified offline (`.harness/analysis/spine_deal.py`, 8 seeds): 96/96 reachable, 30 gates, main paths 13–18,
kept rooms as leaves. `javac` clean. **Build 44976140144**, commit **6b63d42d**, green.


## 22.11.2026 (4) — why the phone still refused every seed (fixed, commit 8f0ab7b2)

Player reported the latest build (installed `6b63d42`) still refuses all seeds. Reproduced offline with `.harness/analysis/why_refused.py`: the Java rule **0/6 seeds**, the model rule 6/6.

**Cause.** `DoorShuffle.applySpine` skipped reserved rooms (`if (reserved || keep) continue;`) so their chapter door records survived — correct — but `buildSpine` still spent their full socket budget via `socketsOf`. A reserved room kept the disc's own doors while its neighbours were repointed away, so it silently fell out of the forward walk; the strict guard (`forward.size()` exact equality) then rejected every attempt. 13 of 96 rooms are affected (r106, r10b, r200, r207, r211, r21d, r223, r225, r22a, r22c, r303, r31c, r31d).

**Fix.** A reserved room is now a **leaf**, same shape as a kept room: `socketsOf` returns 1 (one entrance wired in), its own door records are never written, and `leaf(kind)` also covers `KIND_RESERVED` so it cannot become a mid-path hop. Its chapter records stay untouched. Rule comparison in `.harness/analysis/reserved_rules.py` (16 seeds): old rule 0/16, new rule 16/16, main paths 12–21 rooms; writing reserved rooms (the old Python model) also passes but would corrupt chapter handovers, so it was rejected.

Checked: `javac` exit 0, `spine_deal.py` 8/8, `deal_check.py` 6/6. Commit `8f0ab7b2`, pushed to `feature/offline-randomizer` and `ci/randomizer-sidecar`; CI run `45019060809` (green status to confirm).

Note: `dealAll` (the pair-swap button) does not share this bug — it swaps whole door pairs and passed 6/6 offline. If the player still gets refusals after installing the new build, ask which button and the exact toast text; the reason is now in logcat under `DoorShuffle`.


## 22.11.2026 (5) — the repeated "NOT proven: 2 of 96 rooms" (fixed, commit 8aeb620e)

Player installed `8f0ab7b2`: first two seeds refused normally, then every accepted seed reported `NOT proven: 2 of 96 rooms`, with exactly the same count each time. Installed version confirmed `...-8f0ab7b-core`.

**Cause.** `DoorShuffle.scan(root)` calls `applySnapshot(root, rooms)`, which restores BOTH `door.orig` and `door.dest` from `randomizer/doors.orig.txt`. Restoring `dest` is right when a NEW deal starts (it must start from the disc's own map, not the last shuffle), but the same scan was used for the FINAL PROOF after writing. The proof therefore walked the vanilla snapshot with the newly dealt items; gate items had been placed where the *shuffled* doors lead, so the snapshot doors could only reach the first rooms. That is why the number never changed.

**Fix.** `scan(root, boolean resetDest)` and `applySnapshot(..., resetDest)`: `door.orig` always comes from the snapshot, but `door.dest` only when starting a new deal. Both proof re-reads (`dealAll` and `dealSpine`) now call `scan(root, false)`.

Reproduced offline in `.harness/analysis/proof_reset.py`: old proof 0/8 seeds, 20–27/96 rooms every seed; new proof 8/8 seeds, 96/96 on all. `javac` clean. Commit `8aeb620e`, pushed to `feature/offline-randomizer` and `ci/randomizer-sidecar`; CI run `45021250716` (green status to confirm).

Note: the occasional "Seed refused: no main path of 12 rooms" is still a normal random refusal after 40 attempts, not a bug — the player should just press the button again.


## 2026-11-23 — launcher reachable, benchmark off, permanent signing (branch enemy-randomizer)

Commit `3d3cd4b2`, pushed to `enemy-randomizer` and `ci/enemy-randomizer`. CI run **45271539062 green** (all 8 steps incl. "Signing key").

### 1. Launcher unreachable after disc import (fixed)
`MainActivity.changed()` line ~581 self-started the game whenever discs were ready. With both discs imported, every cold start dove into the game, so the launcher could never be reached and no other disc could be imported over the discs.
Fix: new `MainActivity.AUTO_START` intent extra; self-start now requires `autoStart==true`. Only `LauncherRestartActivity` sets it (`.putExtra(AUTO_START, toGame)`), i.e. only the menu's BACK_TO_GAME path. Every other start stays on the launcher.

### 2. Benchmark popup at title screen (disabled)
`PerfProfile.OFF = true` gates three trigger points:
- `BenchmarkFlow.firstDue()` — the first start's welcome popup
- `PerfProfile.scheduleRedo()` — the post-update redo
- `CoreMenu` HOME page — the "measure now?" question after an update
Manual benchmark stays reachable in the ingame menu's "Performance profile" row. Set `OFF = false` to restore.

### 3. APK signing / package conflicts (fixed)
**Root cause:** `enemy-randomizer` had NO `signingConfigs` block — commit `b9332d77` (present on `feature/offline-randomizer` and `ci/randomizer-sidecar`) was never merged into this branch. So CI signed each APK with a throwaway debug key → `INSTALL_FAILED_UPDATE_INCOMPATIBLE` / package conflict.

Fix = ported `b9332d77`:
- `app/build.gradle`: `signingConfigs { re4 { ... } }` reading `RE4_KEYSTORE_FILE/_PASSWORD/KEY_ALIAS/KEY_PASSWORD`; `debug { if (re4Keystore) signingConfig signingConfigs.re4 }`. Falls back to debug signing when unset.
- workflow: `fetch-depth: 0`; "Signing key" step decodes `RE4_KEYSTORE_BASE64` into `$RUNNER_TEMP/re4-release.jks`; versionCode from commit count (`2000 + git rev-list --count HEAD`).
- "Signing key" step MUST come after "Set up JDK 17" (keytool needs the JDK).

**Secrets:** only the pre-existing four are used — `RE4_KEYSTORE_BASE64`, `RE4_KEYSTORE_PASSWORD`, `RE4_KEY_ALIAS`, `RE4_KEY_PASSWORD` (created 2026-11-16). I briefly created `CE4_*` duplicates and deleted them; do not recreate.

**Verified:** built APK's v2 signer cert SHA-256 = `BF08A2A0C8177140AE7A052F7E2B39C86691F41B696AE74BCBBAD85B95AE3160`, identical to the keystore the workflow loaded. Run 44976140144 (the installed build, commit `6b63d42d`) used the same `RE4_KEYSTORE_BASE64` secret → same key → new APK installs OVER the existing app, no uninstall. versionCode 4264 (installed 124).

**Caveat:** `OfficialBuild.RELEASE_CERTS` contains the upstream author's key only, so a fork build warns as unofficial — expected, unrelated.

**Note:** the repo is PUBLIC, so the key must stay in GitHub secrets, never committed.


## 2026-12-02 — case-insensitive path clash fixed at the root (f8ab7924)

**Problem**: Git tracked BOTH `src/Tools/` (Tools REL module, 17 files) and `src/tools/`
(shared tool sources, 14 files). Android shared storage and Windows fold case, so on this
phone they were the SAME directory (same inode): the three stubs `t_prim.cpp`,
`t_util.cpp`, `tools.cpp` from `src/Tools` overwrote the real shared bodies, and
`whole_prepare.py` failed with "module plan and sources disagree". Good checkouts needed a
case-sensitive copy (`$HARNESS_SCRATCH/ce4case`) plus exact Git blobs.

**Fix** (commit `f8ab7924` on `true-randomizer` and `ci/true-randomizer`):
- `git mv src/Tools/* src/tools_rel/` — file bytes unchanged (verified per-file blob hash).
- Unit labels renamed to `src/tools_rel/...` in `config/G4BE08/modules.py` (24),
  `config/G4BE08/modules/Tools/{splits.txt,sym_map.tsv}`, `port/whole/byte_views.json`,
  `port/whole/patches/0014-cross-unit-visibility.patch`. The module is still called `Tools`
  and `config/G4BE08/modules/Tools/` keeps its name.
- New `port/tools/check_path_case.py`: fails if any tracked file OR directory collides
  ignoring case (4600 paths checked). `generate_build()` in `tools/project.py` runs it before
  compiling, and `.github/workflows/android.yml` runs it as its own step.
- `README.md`, `docs/overview.md`, `docs/research/*` and the two specs updated; the old
  `ce4case` workaround is documented as obsolete.

**Verified on the phone in the normal workspace** (no case-sensitive copy):
- `check_path_case` → 4600 paths, no clashes (was 4 clashes, exit 1, before the rename).
- `whole_prepare.py` → exit 0, 79 byte views / 55 fixed-form / 132 LP64 / 143 casts /
  42 acosf; prepared tree has both `tools` (14) and `tools_rel` (17); Tools plan = 20 units.
- `.harness/analysis/check_parts_patch.py` now runs prepare from the normal clone → PASS.
- GitHub Actions run **46928736688** green; new step 3 "Check for case-only path clashes"
  success; native ARM32+ARM64 success; APK artifact `CubeEvil4-core-debug-apk` 23.6 MB
  (id 15633951519).

**Trap**: `edit_file`/`multi_edit` changes to tracked files in the clone were silently
rolled back once by the shared-storage sync during a long shell run. Shell `python3 -c`
edits survived. Always re-grep tracked-file edits immediately before committing.

**Rule for the future**: no two repository paths may differ only in letter case. Run
`python3 port/tools/check_path_case.py` before any push that adds or renames folders.
