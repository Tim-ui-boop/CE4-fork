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
  r332 = 7 hops. r329/r330/r331/r332's other sockets are rewired like any other room.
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

## Next chat (agreed direction, to refine with the owner first)

1. Decide the progression/loop model from first principles: the game's real one-way structure
   (chapter ends, script jumps, one-way drops) vs. the generated two-way links; stop forcing
   "every room returnable"; only prevent genuine softlocks (key locked behind its own door, a
   one-way drop that strands a required item/room, etc.).
2. Cross-reference PC Build B (`Rnd_April_11_B`): confirm which links it creates (176 cleanup,
   self-link leftovers), whether it ever adds closure links (it does not), and what its
   reachability assumptions are; stop any CE4-only link creation that invents return points.
3. Decide the anchor shuffle scope: vanilla one-way landings, same-chapter/same-stage only, or
   global (current). Explain the effect on chapter order and route length.
4. Length feel: `Room target` Auto draws PC `Next(3, N/2)` with N=76 (3..37 rooms); the distance
   to the final arena is driven by where r331's single door lands, not by the main path length.
   Options to agree: force the r329/r330/r331 endgame chain onto the end of the main path, keep
   the arena behind a fixed end-game tail, and/or re-check the Auto default.
5. Re-run `RouteHarness`, `CampaignStress`, the 13-check set, CI and a phone test after the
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
