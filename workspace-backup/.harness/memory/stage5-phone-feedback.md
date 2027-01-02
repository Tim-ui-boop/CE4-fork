# Stage-5 phone feedback: loops + short route (2026-12-27) — OWNER MODEL v2 (current)

Owner tested build `475f34bae` (two seeds, Items + Key Items + Enemies drop key items + Doors & Rooms ON):
"some rooms loops", "whole map is much shorter, I can reach final boss in less than fifteen rooms,
sometimes even less than 10". Owner steering: the door/items loop & softlock-prevention algorithm feels
like a mess; vanilla has real one-way/no-return rooms; PC doesn't create return points.

## OWNER MODEL v2 (2026-12-27, the model to build; extends v1)
"the whole door and items randomizer logic needs another working: the randomizer must follow how the
vanilla game key items progression works to make the randomized map as close to the amount of rooms the
player can go to in the vanilla game's main route and side branches as possible... the randomizer must
make sure the player obtain every single key items (in vanilla progression order of course not placement
since we're randomizing item placement). As for r331 and r332, those paired room must only be attached
after the randomized map is complete. ... full vanilla game key items progression order and long
playthrough with big map BUT with different items placement and of course door randomizer."
Rules: (1) progression-ordered route = vanilla key order (placement rooms shuffled); (2) map scale like
vanilla main route + side branches (long playthrough); (3) r331/r332 arena pair attached LAST (final
tail only); (4) no forced return points / strong connectivity; vanilla one-way transitions stay vanilla
(anchor shuffle off); (5) v1 key-room rule: key in any obtainable source of a room reachable before its
lock AND not lost behind an irreversible point before the lock is still ahead.

## OWNER MODEL v1 (still applies)
No return points / no strong-connectivity forcing; keep vanilla one-way structure; key for lock L in any
room reachable from r100 with L shut AND reachable from every room v that can reach L's door with L shut
(formal rule in handoff; example: rooms 1-10, cut after room 4 -> room-4 key in 1-4 OK, room-7 key only
5-7). Fixed chain items (0x84 freezer r307/r305, crests r31C, 0x74 r327, waste 0x92 r308) follow the
same rule; fixed chains in Deal.closure/canCollect must be re-expressed in this directed model.

## Facts / measurements
- Auto Room target: main path 5/19/38 rooms; r100 -> r332 = 3/14/32 hops; <=10 hops 28 %, <=15 hops
  65 % (200 seeds). Room target 25 does not fix it (avg 12.5). r331:0 is a single-door terminus attached
  anywhere; r331:1<->r332:0 is a held vanilla pair -> arena always one door behind r331.
  Concrete: seed 63 r100:0<->r204:3, r204:0<->r331:0, r331:1<->r332:0 = 3 doors to Saddler arena.
- Link-only BFS (no anchor hops): <=10 hops 25 %, <=15 hops 53 %. Anchor hops shorten 17-25 % of seeds.
- Loops: every Link two-way; ~1 double-door room pair per Auto seed; 176 self-link ~1/200; closeOrphans
  adds ~6 return links/seed. DoorProof requires strong connectivity (not vanilla, not PC).
- PC Build B: no reachability check, sample loses 24 rooms, keeps one-way transitions vanilla, 176
  pairs leftovers two-way / self-links last leftover.
- Legacy Campaign planner = closest existing CE4 design (fixed segment order + shuffled corridors +
  story-order checks: hasMandatorySegments, gallery/grail/bridge/emergency/card/locked-room approaches).

Handoff (full spec, vanilla key/lock/transition tables, next-chat checklist):
`CE4-fork/docs/superpowers/handoffs/2026-12-27-stage5-phone-feedback-handoff.md` (docs commits
7915d2441, 9d07adbc8, 71a1ac683 on true-randomizer). Last verified build: 475f34bae / CI 52100989664 /
artifact 17972926959. Do NOT start the rework without agreeing the model in the new chat.

## Owner's model v2 — CORRECTED 2026-12-27 (the model to build; extends v1)

Owner removed the "following the vanilla key-item progression order" part (that was not what they
meant; it would make the map less varied). What v2 requires:
- The logic must GUARANTEE that in a randomized run the player can obtain every single key item
  and use each on its respective locked door, in ANY order (key/lock order is randomized too; do
  NOT force the vanilla order and do NOT reuse the legacy Campaign story-order pins).
- Map scale like vanilla: player goes through roughly the vanilla main route + side branches room
  count — a long playthrough with a big map, like the vanilla game but randomized (not the current
  PC free global shuffle that reaches r332 in 3-15 rooms).
- r331 + r332 (paired final-boss arena; held vanilla pair r331:1<->r332:0, r331:0 only drawable
  socket) must only be attached AFTER the randomized map is complete — the final tail.
- Still a door randomizer within that structure; the legacy Campaign had the right length but a
  fixed story order (not wanted); the PC route had freedom but was short/loopy.
- v1 still applies: no return-point forcing (drop strong connectivity/closeOrphans), vanilla
  one-way transitions fixed (anchor shuffle off), key-room rule (key only in rooms reachable
  before its lock and not behind an irreversible point before that lock).

Handoff file (full spec, reference map, checklist): `CE4-fork/docs/superpowers/handoffs/
2026-12-27-stage5-phone-feedback-handoff.md` — "Owner's model v2" section; docs commits
71a1ac683, 1ada843e1, 1c54f2378 on true-randomizer (not pushed to ci; last code build is still
475f34bae, CI 52100989664, artifact 17972926959). Next chat: measure the vanilla main-route +
side-branch room counts, then design the randomized long route (arena last) + the v1 key-room
rule/proof, harness, 13-check set, CI, phone test.


## Stage-6 prep COMPLETE (2026-12-27) — ready to code next chat

Full handoff: `CE4-fork/docs/superpowers/handoffs/2026-12-27-stage6-prep-handoff.md`. No source
code changed yet; last verified build is still `475f34bae` (CI 52100989664, artifact
`17972926959`).

- **Anchor permutation dropped everywhere** (supersedes "keep anchor shuffle as it is"): no
  `DoorAnchors.draw`, no `Deal.anchorDest`, no permuted anchor rows in `doors.txt`, no
  permutation edges in `DoorProof`.
- **13 route-driven transitions (PC route only):** the 11 US one-way door records + `r221->r22B`
  and `r30B->r310` script jumps land in the room the shuffle puts after their source (one-way,
  destination room's own arrival point). `r225` door + elevator jump stay one source. `r312`'s
  two exits (`r312:0`, `r312:1`) each get their own route-chosen room.
- **`r30A<->r316` stay vanilla for now** (not r30A's internal lift cutscene; verified in
  `src/st3/r30a.cpp:254` and `src/st3/r316.cpp:262`). Optional launcher toggle to randomize
  both later.
- **Same-Stage Doors Only:** stop permuting, all 15 transitions stay vanilla.
- **Patch 0320 runtime hooks stay** and carry the route-derived rows (`area ff` for jumps).
- **PC cross-check (`Rnd_April_11_B/.../DoorRandomizerData/`):** `r331` is in `AllUsedRoomList.txt`
  (76 rooms); `r332` is NOT (only `ReturnBypassIdentifiers` `r332:0`, reached via
  `r112_015_to_Saddler.txt`). `r226` and `r22B` have no `DoorCatalog` pairs. PC never checks
  reachability, never adds return links, and leaves all 15 transitions vanilla.
- **Vanilla scale measured (scratch probes in `.harness/analysis/`):** 105 US rooms (st1=28,
  st2=42, st3=35); shortest `r100->r332` = 31 rooms (74 off-chain); chapter-end story walk
  (18 `SceSetChapterEnd` sites) = 82 door steps / 66 distinct rooms (39 off-walk).
  Legacy Campaign: `selected=66/62`, `toArena=34-37`. Stage-5 PC: `selected=6-23/76`, `toArena=7-26`
  (200-seed avg 14.0).
- **Scratch probes (untracked):** `VanillaScaleProbe.java`, `VanillaChapterWalk.java`,
  `RouteShapeProbe.java`, `TransitionRoomDump.java`.
- **Next chat starts coding stage 6 directly:** (1) remove anchor permutation + add 13
  route-driven landings, (2) drop `closeOrphans`/strong connectivity + add directed trap check +
  vanilla-scale route + `r331`/`r332` tail last, (3) directed v1 key-room proof in
  `Deal`/`ItemShuffle`, (4) harnesses + 13-check set + CI + phone test.
