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

## Owner's model v2 (2026-12-27) — progression-ordered long route (extends v1; the model to build)

**Confirmed by the owner again on 2026-12-27 (same wording):** "the randomizer must guarantee
that the player can get every single key items and able to use those key items on their
respective doors to make the randomized map as close to the amount of rooms the player can go to
in the vanilla game's main route and side branches as possible... the randomizer *must* make sure
the player obtain every single key items and able to use it on their respective locked doors.
As for r331 and r332, those paired room must only be attached after the randomized map is
complete. because it's the final boss arena after all. Again, the point here is the long
playthrough with big map, like the vanilla game, but randomized." No coding in this chat; v1 +
v2 together are the model to implement next chat.

Owner's words: "the whole door and items randomizer logic needs another working: I think, the
randomizer must follow how the vanilla game key items progression works to make the randomized
map as close to the amount of rooms the player can go to in the vanilla game's main route and
side branches as possible. What I mean by this is that the randomizer *must* make sure the player
obtain every single key items. (in vanilla progression order of course not placement since we're
randomizing item placement). As for r331 and r332, those paired room must only be attached after
the randomized map is complete. Again, the point here is the full vanilla game key items
progression order and long playthrough with big map BUT with different items placement and of
course door randomizer."

v2 requirements (on top of v1 below):

1. **Progression-ordered route.** The randomized map must follow the vanilla game's key-item
   progression order: the player must be able to obtain every key item, and the order in which
   keys/locks are passed must match the vanilla order (placement rooms are still randomized;
   the *order* is vanilla). Build the map from a vanilla progression blueprint: start r100 ->
   the vanilla stage/lock sequence (village: Insignia Key -> Round Insignia -> ... -> Old Key /
   Camp Key / False Eye -> castle: Castle Gate Key -> Gallery Key -> King's/Queen's Grail ->
   Mine Key -> Stone of Sacrifice -> Dynamite -> island: Storage Room Card -> Freezer/Waste ->
   Emergency Lock Card -> crests -> ... -> Saddler), with each stage's key obtainable before its
   lock and the lock order matching vanilla.
2. **Map scale like vanilla.** The randomized map should put the player through roughly the same
   number of rooms as the vanilla main route + side branches ("long playthrough with big map"),
   not a free global shuffle skippable in 3-15 rooms. Measure the vanilla main-route and
   side-branch room counts from the US disc map and use them as the target shape (main route
   length, number of side branches and their lengths).
3. **r331/r332 attached last.** The arena pair (r331 -> r332, the held vanilla pair
   r331:1 <-> r332:0 with r331:0 as its only drawable socket) must only be attached after the
   rest of the randomized map is complete: it is the final tail/endpoint of the route, never part
   of the shuffled middle.
4. **Still a door randomizer**: rooms/doors are still shuffled within that progression-ordered
   structure (the legacy `Campaign` planner was the closest CE4 design: fixed segment order +
   shuffled corridor rooms + story-order checks); the v1 key-room rule replaces the old fixed
   safe-spot limits.

Implication: this is no longer PC Build B's free shuffle (the stage-5 PC route's global shuffle
is what produced the 3-15 room route to r332). Next chat: either rebuild the route planner on the
vanilla progression blueprint (legacy `Campaign` segments/order extended with the wider key
sources and the v1 rule) or constrain the PC pipeline with the progression order — agree which
before coding.

Vanilla key/progression reference (from `KEY_SPECS`/`KEY_LOCKED`/`DoorParity.TRANSITIONS` + the
legacy Campaign segments; verify the exact order against the US discs):
- 12 randomized keys (item -> lock -> vanilla room): 0x3B -> r101:25 (r105), 0x3C -> r118:4
  (r10C), 0x8B -> r11E:1 (r11E), 0xA7 -> r203:1 (r203), 0xA3 -> r209 puzzle (r206),
  0x6E+0x6F -> r211:0 (r216, r212), 0x7B -> r21A puzzle (r21A), 0x82 -> r225 puzzle (r21B),
  0x8D -> r223 puzzle (r223), 0x83 -> r30C puzzle (r309), 0x74 -> r327:1 (r327).
- Fixed chain: emblem 0xA4+0xA5 (r104) -> r107 valley; moonstone 0x69+0x3A (r20B); tablet 0x1D
  (r20D) -> r20E; statues 0x0F/0x39 (r20E); ornaments 0x1E/0x1F (r209/r222); prison key 0xC3
  (r201); freezer card 0x84 (r307) -> r306:4 -> r308 (0x92) -> r306:5; crests 0x85/0x86/0x87
  (r31C) -> r31C:0; camp key 0x8C (r11D); false eye 0x3D (r10F).
- One-way order (DoorParity.TRANSITIONS with vanilla landings, which stay vanilla): r106->r104
  (1-1 end), r108->r117, r10B->r11B (1-3 end), r215->r229, r221->r22B, r225->r226 (4-3 end),
  r226->r227, r22A->r300 (4-4 end), r22B->r220, r30B->r310, r30A<->r316, r30F->r315,
  r312->r311/r30F.
- Legacy story-order checks that encode the vanilla order (in `Campaign.build`):
  `hasMandatorySegments` (pathTo r11F visits 0x100,0x101,0x118,0x112,0x10F,0x11F; pathTo r203
  visits 0x200,0x202,0x207,0x203), gallery approach (0x204 before 0x209), grail approach (0x219
  before 0x211), island bridge (0x320 before 0x321), holy beast gate (`beforeGate(0x31C,0)`),
  waste disposal approach (0x30B before 0x30C), emergency lock approach (0x327 before 0x329),
  emergency lock (`beforeGate(0x327,1)`), card lock approach (0x326 before 0x327), locked door
  room approach (0x305 before 0x306).

Next-chat checklist for v2:
1. Write down the vanilla progression blueprint table (ordered stages/locks/rooms) and measure
   vanilla main-route and side-branch room counts from the US disc map.
2. Route planner: progression-ordered route with vanilla-like shape; r331/r332 attached last;
   no return-point forcing; vanilla transitions fixed; anchor shuffle off.
3. Item placement: v1 rule (any obtainable source in rooms reachable before the lock and not lost
   behind an irreversible point), keys obtained in vanilla progression order.
4. Replace the strong-connectivity gate with a progression-order proof (lock order = vanilla
   order, every key obtainable before its lock, route/branch shape within target, arena last).
5. Harness, source tests, 13-check set, CI, phone test.

## Owner's model v1 (2026-12-27) — no return points + key-room rule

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
