# Handoff: first phone feedback on the stage-5 PC route (loops + short route)

Date: 2026-12-27, after build `475f34bae` (CI 52100989664, artifact `CubeEvil4-core-debug-apk` id
17972926959). Owner tested two seeds with Items + Key Items + Enemies can drop key items + Doors &
Rooms all ON. No crash; feedback was about route shape, not a refusal:

- **Loops**: "some rooms loops".
- **Short route**: "the whole map is much shorter like I can reach final boss in like less than
  fifteen rooms? sometimes even less than 10 rooms".
- **Owner's read / steering** (2026-12-27): "I have a feeling the door and items loop/make sure
  player isn't softlocked algorithm is a mess. As in the normal game, there ARE some rooms where
  you can't go back previously and I think PC version randomizer doesn't mess with
  looping/creating return points outside of whats already in the vanilla game."
  Owner wants to move to a new chat before any rework; do NOT start a big change without agreeing
  the model first.

## Measurements (scratch `.harness/analysis/RouteLengthProbe.java`, `RouteLengthProbe2.java`,
`FinalPathDump.java`; not committed)

`DoorShuffle.generate`, PC route (Same-Stage off), 200 seeds per option set:

- Auto Room target (0): rooms on the main path min/avg/max = 5/19.1/38; **shortest room chain
  r100 -> r332 (final arena) min/avg/max = 3/14.0/32**; buckets <=5: 11, 6-10: 45, 11-15: 74,
  16-20: 47, 21-30: 21, >30: 2 => **<=10 rooms in 28 %, <=15 rooms in 65 % of seeds.**
- Room target 25 / Path limit 10: final arena still 3/12.5/27 rooms — the main-path length does
  not control the distance to r332.
- Without the anchor-shuffled transitions in the BFS (link graph only): r100 -> r332 <=15 rooms in
  107/200 seeds; anchor hops made the path shorter in 34/200 seeds (avg 3 rooms saved), sometimes
  chaining several anchors (e.g. r215->r220, r312->r316, r316->r30a, r30a->r104 in one path).
- Why r332 can be close: r332:0 is held vanilla with r331:1; r331 is a single-door room whose only
  drawable socket (r331:0) is attached by the 176 single-door terminus/cleanup pass to any source
  door. Example seed 1 (main target 3): r100 -> r203 -> r301 -> r306 -> r225 -> r20c -> r331 ->
  r332 = 7 hops. **Worst case in 200 seeds: seed 63 = 3 hops — r100:0 <-> r204:3 (changed),
  r204:0 <-> r331:0 (changed), r331:1 <-> r332:0 (kept vanilla pair) => r100 -> r204 -> r331 ->
  r332 (4 rooms from the start house to the Saddler arena).** r100's only door is always the first
  main-path link, so r331 can be the second room but not the first. Entering r332 runs R332Init ->
  the Saddler boss event (`SCF_R332_BOSS_DIE` check, `R332EventS00`); how early entry behaves
  (fight/ending/cutscene) is a script question, not phone-tested. r329/r330/r331/r332's other
  sockets are rewired like any other room. Next chat: keep r331 / the r329-r331 chain off the
  start (end of the main route or a minimum-distance rule), not only drop the closure/anchor hops.
- Loops: every Link is two-way; 176 pairs leftover sockets two-way and self-links a final leftover
  (Link(a,a,true) - self-loop; 1 occurrence in 200 Auto deals = 0.5 %); room pairs joined by two
  separate doors: 210 in 200 Auto seeds (~1/seed), 51 in 200 seeds at Room target 25. The CE4
  gate's strong-connectivity requirement plus `DoorState.closeOrphans` adds two-way links to
  every room PC leaves out of the r100 component (~6 links/seed), and the anchor shuffle
  permutes the 15 one-way transition landings across chapters/stages.

## What the gate / proof actually demands vs. vanilla and PC

- **CE4 `DoorProof.validate`**: PC link rule, socket coverage, **every catalog room strongly
  connected** (reachable from r100 and back, through two-way links, blocked vanilla partner ends,
  the r10e mirror, the fixed transitions landing on their vanilla or anchor-shuffled destination),
  r100 walk, key inventory walk, PC 182 segment targets reachable. Vanilla is NOT strongly
  connected: `DoorParity.TRANSITIONS` are 15 one-way script jumps / one-way door records and the
  vanilla game has no-return points. CE4's closure and cleanup therefore create extra return
  links the vanilla game (and, per the owner, the PC randomizer) does not create.
- **PC Build B**: never checks reachability at all; its shipped sample loses 24 rooms; 176 pairs
  leftover doors two-way and self-links the last leftovers; the 15 script jumps / one-way door
  records stay vanilla (CE4's anchor shuffle moves their landings among themselves; the owner
  chose that earlier, but it lets e.g. the chapter 1-1 end land on the island).
- Item proof (`Deal.closure` / `canCollect` / `ItemShuffle`): lock model per socket (only the
  keyed socket's outbound direction waits for the key), but it still requires every reward and
  the freezer/waste/crest/emergency chains to resolve on the strongly connected graph.

## Owner's model (2026-12-27, the agreed direction)

Owner's words: "make the door and items randomizer abandon about making return points/making sure
every rooms is returnable for the player, just keep it vanilla, BUT key items must still be in any
room before the door it unlocks." Example: rooms 1-10; room 4 has a locked door that means you
cannot return to rooms 1-4; room 7 has a locked door too. The room-4 key may be in rooms 1-4, but
the room-7 key must NOT be in rooms 1-4 (the player could cross room 4's door first, lose rooms
1-4, and softlock). This is the model to implement; do not keep the current strong-connectivity
design.

### A. Door side

- Remove the "every room returnable" requirement from `DoorProof.validate` (the lost-room /
  strong-connectivity loop and the vanilla-component comparison). Keep only: PC link rule, socket
  coverage, no duplicate destination, the key inventory check, and PC 182 target reachability.
- Stop creating return links: do not run `DoorState.closeOrphans` (or anything else that adds
  links to reconnect orphan rooms) on the PC route. Keep PC 174/175/176 output as PC produces it
  (176 leftover two-way pairs and the final leftover self-link are PC behaviour; confirm with the
  owner whether a self-loop door should be refused).
- Keep the vanilla one-way structure: the 15 `DoorParity.TRANSITIONS` (chapter ends, script jumps,
  one-way door records) stay one-way and on their vanilla landings -> the anchor shuffle
  (`DoorAnchors` landings, `Deal.anchorDest`, `doors.txt` anchor rows, patch 0320 runtime hooks)
  should be turned off / left inert for the new route (assumed; flag to the owner if the same-
  stage/any-anchor option should stay).
- Keep a trap check instead of strong connectivity: from every room reachable from r100 (with all
  locks open) the endgame goal must still be reachable, so no one-way edge can strand the run.
  (PC never checks this; CE4 keeps it as the "no softlock" gate.)

### B. Item side — the key-room rule (formal)

Model: directed graph `G` of the deal = both directions of every `Link`; one-way `VanillaEdge`
(blocked vanilla partner end) and `Mirror` (r10e quarry) from -> to; one-way `TRANSITIONS`
(vanilla landings) source -> destination. Locks: `Deal.unlocked()` per socket (only the keyed
socket's outbound direction waits for its key; other locks assumed open for room sets, as
`beforeGate` does today).

For key `K` of lock `L` (gate direction leaves the keyed socket, room `u_L` = the room where the
key is used; `beforeGate(L)` = rooms reachable from r100 with L's gate shut):

- `A_L` = { `v` : `v` is reachable from r100 in `G` with L shut, and `u_L` is reachable from `v`
  in `G` with L shut } (every room the player can stand in while still able to reach L's door).
- **Allowed rooms for K** = `{ X in beforeGate(L) : for every v in A_L, X is reachable from v in
  G with L shut }` = `beforeGate(L)` intersected over all `v in A_L` of the forward-reachable
  set of `v`. (Equivalently: a room is forbidden when some route from the start to L's door can
  cross an edge after which the room is unreachable while L's door is still reachable.)

Check against the owner's example: L4 (door in room 4, no return after it): `A_L4` = {1,2,3,4};
allowed = 1-4. L7: `A_L7` = {1..7}; rooms 1-4 are not reachable from v=5 (after the room-4 one-way
door) so the intersection drops them; allowed = {5,6,7}. Exactly the owner's rule.

Notes / edge cases to keep:
- Applies to ANY irreversible edge, not only locked ones: an unlocked one-way drop before a lock
  also forbids placing that lock's key before the drop.
- The lock's own gate is handled naturally: crossing L's gate usually leaves `u_L` behind, so
  the key's own pre-lock region stays allowed.
- Fixed-chain items must obey the same rule for their locks: `0x84` Freezer Card (lock r306:4,
  rooms r307/r305 candidates), crests `0x85/0x86/0x87` (lock r31C:0, room r31C), `0x74` (lock
  r327:1), and the freezer/waste (`0x92` at r308) chain; re-express `Deal.closure` /
  `canCollect` in this directed model instead of the strong-connectivity closure.
- The existing re-draw contract stays: if a route admits no safe placement after 32 salted key
  draws, `ItemShuffle.RouteDeadlock` makes `EnemyShuffle` redraw the door route.

### C. Next chat implementation order

1. `DoorProof`: drop strong connectivity; add the "goal reachable from every reachable room"
   trap check; stop calling `closeOrphans`; disable the anchor-shuffle landings (keep vanilla
   transitions) unless the owner says otherwise.
2. `Deal`: replace the strong-connectivity `closure`/`canCollect` proof with the directed safety
   model (key-room rule B, trap condition A, fixed chains); keep per-socket `unlocked()`.
3. `ItemShuffle`: intersect each key's `accessible` set with the rule-B safe set; handle fixed
   chains the same way; keep the RouteDeadlock redraw.
4. Update `RouteHarness`/`CampaignStress`/source tests for the new contract; re-run the 13-check
   set, `whole_prepare`, CI, phone test.
5. Length feel (still open): the short route to the final arena comes from where r331's single
   door lands (measured avg 14 rooms, <=10 in 28 %); with returnability dropped the map will
   already feel different — re-measure r100 -> r332 and decide with the owner whether the
   endgame chain needs to sit at the end of the main route / a longer Auto room target.

## Open questions for the next chat

1. Confirm that "keep it vanilla" also turns OFF the anchor shuffle (the 15 one-way transition
   landings stay vanilla, so chapter ends can no longer teleport across stages); leave patch 0320
   runtime code in place (inert with no anchor rows in `doors.txt`).
2. PC Build B cross-check (`Rnd_April_11_B`) before changing `DoorState`: 176 cleanup pairs,
   leftover self-link (a door returning to its own room - keep or refuse?), and PC's reachability
   assumptions.
3. Length feel: `Room target` Auto draws PC `Next(3, N/2)` with N=76 (3..37 rooms); the distance
   to the final arena is driven by where r331's single door lands, not by the main path length.
   Re-measure r100 -> r332 under the new model and decide with the owner whether the endgame
   chain needs to sit at the end of the main route / a longer Auto room target.
4. Re-run `RouteHarness`, `CampaignStress`, the 13-check set, CI and a phone test after the
   rework; the current build `475f34bae` is the last verified stage-5 build.

## Read first next time

- `port/docs/unified-campaign.md`, `port/docs/pc-route-generator-replacement.md`, this file and
  `docs/superpowers/handoffs/2026-12-27-stage5-wiring-handoff.md`.
- `DoorProof.java` (reject/strong-connectivity rules), `DoorState.java` `createShuffledPath` /
  `createMandatoryStraightPaths` / `createSecondaryPaths` / `closeOrphans`, `PcDoorRoute.toDeal`,
  `DoorShuffle.generatePc` / `Deal.closure`, `ItemShuffle` (`RouteDeadlock`, `vanillaSolvable`),
  `DoorParity.TRANSITIONS`, `DoorAnchors`.
- Scratch: `.harness/analysis/RouteLengthProbe*.java`, `FinalPathDump.java`, `DoorRowProbe.java`,
  `Stage5Probe.java`.
