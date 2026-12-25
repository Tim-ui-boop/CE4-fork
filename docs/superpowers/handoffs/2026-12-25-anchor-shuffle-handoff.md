# Resume: door anchors and the next generator step after `599ea6852`

Date: 2026-12-25. Branch `true-randomizer`. Code state: **`599ea6852`** (US return records,
shared `DoorProof`); docs may be ahead. Verified build: [run 51651771415](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/51651771415),
artifact `CubeEvil4-core-debug-apk` (26,230,784 bytes, expires 2026-12-31). That build's only
runtime change over `4dbede3a0` is three corrected door arrival payloads; the door planner
still runs the legacy `DoorShuffle.Campaign`. Stages 1-4 of the PC route generator stay
code-only and not wired.

## Read first

- `port/docs/pc-route-generator-replacement.md` — stage list, the shared inspector and the
  disc return records (sections "Deployment plan", stage 4).
- `port/docs/unified-campaign.md` — current verified state and the door sections.
- `port/docs/pc-build-b-scripted-transitions.md` — every non-reciprocal US transition:
  the one-way door records, the `SceAtExecRoomJump` script jumps, and the chapter-end data.
- `port/docs/pc-build-b-gc-return-crosswalk.md` — PC return records versus US door areas.
- `port/tests/gc_door_returns.json` + `port/tests/test_door_returns_sources.py` — the disc
  return table and its checks.

## What `599ea6852` delivered (already verified; do not redo)

- **US disc door return records**: `SCE_AT` door events carry their own arrival payload
  (`next_pos` 0x5C, `next_ang_y` 0x68, stage/room/part, `key_id`/`key_flg`, `fade_eff`).
  `.harness/analysis/gc_door_returns.py` reads all 265 records from 115 rooms on both discs
  into `.harness/analysis/gc_door_returns.json`; the record set is checked in at
  `port/tests/gc_door_returns.json`. `.harness/analysis/gc_return_check.py` compares the
  Java tables against it in about a second.
- **Three `DoorCatalog` payloads corrected from the disc** (all 220 catalog sockets now equal
  their vanilla partner's disc record): arrival at `r117:0b` uses part 1; `r21a:1` arrival is
  `(-23501.85, -5469.78, -44652.97, -1.82288)`; `r330:1` arrival is
  `(-1327.29, -4639.51, -10152.25, -0.10440)` (it had duplicated `r329:3`).
- **45 disc sockets outside the catalog, recorded**: 19 extra-mode `r4xx` doors, 16 one-way
  records (`r106:3`, `r108:0`, `r10b:6`, `r215:2`, `r225:1`, `r226:1`, `r22a:1`, `r22b:0`,
  `r30f:0`, `r312:0`, `r312:1`, `r331:2`, plus `r214:8`, `r206:1/2/6`), 9 self-teleports
  (`r10e:4/5`, `r200:9`, `r210:3/4`, `r219:2/3`, `r22a:4/5`) and the zero-payload `r217:7`.
- **`DoorProof.java` is the single safety inspector**: `PcDoorRoute.validate` delegates to
  it and the legacy `DoorShuffle.Campaign` calls it too (its duplicated duplicate-destination,
  lost-room and key-walk proof was deleted; the legacy story-order checks stay). It own the
  PC link rule, socket coverage (176 self-link counts once), `DoorParity.TRANSITIONS`,
  the `segmentTargets` anchors (`PcDoorRoute.segmentTargets` delegates), the lost-room proof,
  r100 walk and key inventory walk. Segment anchors are only required when the room has a US
  door socket (`r40e` has none).
- **Checks that passed at `599ea6852`**: `check_ui_java`; `PcRouteHarness`; `DoorStateHarness`;
  `RouteHarness`; `CampaignStress` 120 seeds per mode (100 distinct tables, 0 refusals,
  refused deal preserved the 12 active files); `test_door_returns_sources.py` (6);
  `test_pc_route_sources.py` (10); `test_door_state_sources.py` (10); `check_reliability_ui`;
  `check_loot_options`; `check_true_fixes` (106/106 rooms, 78 rewired ends);
  `check_current_mode_audit`; `check_merchant_parity`; `check_merchant_save_signal`;
  `check_experimental_motion`; `check_weapon_motion_randomizer`; `test_weapon_motion_sources`;
  `check_path_case` (4811 paths). CI run 51651771415 green (path case, ARM32+ARM64 native,
  APK assembly, upload). Notes: `check_merchant_resale_once` needs a prepared
  `RE4_AUDIT_TREE`; `check_enemy_sound_plan` fails its saved OFF-baseline for emleon06/07
  (pre-existing stale baseline, doors are off on that path).

## The owner's latest direction: shuffle the anchors themselves

The owner explicitly asked (2026-12-25) to **randomize the anchors among each other**, not
just the corridor stretches between them. Two different kinds of anchor exist on the US disc:

1. **Door-record anchors (11 campaign one-way doors)**: `r106:3 -> r104` (end 1-1),
   `r108:0 -> r117` (locked church entry), `r10b:6 -> r11b` (end 1-3), `r215:2 -> r229`
   (Salazar pit), `r225:1 -> r226` (end 4-3), `r226:1 -> r227` (statue chase), `r22a:1 -> r300`
   (end 4-4), `r22b:0 -> r220` (end 4-1), `r30f:0 -> r315` (bulldozer), `r312:0 -> r311`,
   `r312:1 -> r30f` (small treasure room). These are real door records with a full arrival
   payload, so a new `doors.txt` row can redirect them. They are currently fixed
   (`DoorParity.TRANSITIONS`, one-way only).
2. **Script jumps (4 rooms, no door record)**: `r221 -> r22b` (after the insect boss
   elevator, `r221.cpp`), `r30b -> r310` (crane escape, `r30b.cpp`), `r30a <-> r316` (lift,
   `r30a.cpp`/`r316.cpp`). `doors.txt` cannot touch these: `SceAtExecRoomJump` is called with
   hard-coded positions from room code (`src/game/sce_com.cpp` Ele2F and the room jumps);
   redirecting them needs a new runtime hook (a separate work item).
   `r331 -> r332` / `r331 -> r333` and `r120 -> r100` are outside the campaign graph.

### Constraints that decide what "shuffle the anchors" can mean

- **Chapter state**: `SceSetChapterEnd(chapter, door_at_no)` sets `SceSys.m_chapter_no` and
  the door area to return through; `SceChapterEnd()` (sce_com.cpp ~700) writes `pG->chapter =
  m_chapter_no + 1`, picks `chapXX.dat`, then after the save prompt executes that door with
  its own payload. Rooms opened right after a chapter end have events, flags and item sets
  written for that chapter. So swapping a chapter-exit door across chapters is unsafe unless
  the target room tolerates the wrong chapter number. Same-chapter swaps are the safe class
  to build first.
- **Stage travel**: `r22b:0`, `r22a:1` are real stage boundaries (castle -> island); they
  already cross stages in the legacy planner, but the arrival room set of the next stage is
  `r300`-family. Keep the stage transition intact.
- **Arrival data**: every one of the 11 has disc-verified `next_pos`/`next_ang_y` in
  `gc_door_returns.json`. A shuffled target is written as a `Link(a, b, true)` to the target
  room's entry door with the target's arrival payload; the one-way door becomes a two-way
  pair only if the target room's entry door is reciprocal.
- **PC Build B precedent**: PC does not shuffle these one-way records (its 174/176 draw only
  `RegularRooms`/`OneWayRoomRestrictions` lists; one-way doors are allowed only through the
  one-way allowlist and `Return` files). So anchor shuffle is a CE4 design, needing a
  dedicated table and tests rather than a PC port.

### Suggested first implementation (owner has not confirmed the scope yet)

- Create a small table of anchor groups (same chapter / same chapter-state contract), e.g.
  the island truck-block group `{r30b -> r310, r30f -> r315, r30a <-> r316, r312 -> r311,
  r312 -> r30f}` as the pilot because it is a detached component and its rooms share one
  chapter. Decide whether chapter-end exits of the same chapter can swap (e.g. r22a vs r22b
  are different chapters: not swappable).
- Shuffle only the target rooms among the group, keep the source rooms; write the
  group's destination changes into `doors.txt` and extend `DoorProof` to prove the swapped
  group is still a valid component and every room reaches its vanilla component.
- Keep `TRANSITIONS` populated for proof edges; add a `SHUFFLE_ANCHORS` table and a
  regression in `port/tests/test_door_returns_sources.py`.
- Before wiring, ask the owner to confirm the definition: (a) anchors swapped only within
  same-chapter groups (door records only), (b) all door anchors free (risky), or
  (c) also script jumps (needs a native hook and a phone playtest per chapter).

## Open question to answer next

Ask the owner which of those three anchor definitions they want, then implement it as the
next milestone alongside the existing stage-5 decision (hybrid corridor pool vs. filtered
pool). Do not wire the PC pipeline into `DoorShuffle.generate` before that decision; the
active planner is still the legacy `Campaign`, and `test_pc_route_sources.py` guards that
`DoorShuffle` does not reference `PcDoorRoute` yet.
