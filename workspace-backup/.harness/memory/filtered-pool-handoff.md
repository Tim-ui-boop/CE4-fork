# Filtered US pool closure (2026-12-27, code f7fbf35b2, docs 29d43fe5a, docs f85526520)

Read `CE4-fork/docs/superpowers/handoffs/2026-12-27-filtered-pool-closure-handoff.md` first,
then `port/docs/pc-route-generator-replacement.md` ("The filtered pool") and
`port/docs/unified-campaign.md`.

- Code `f7fbf35b2` + docs `29d43fe5a` on `true-randomizer`, mirrored to `ci/true-randomizer`.
  CI run 51986945756 green (8m16s), artifact `CubeEvil4-core-debug-apk` id 17927586818,
  26,239,126 B, expires 2027-01-02. Documentation-only `f85526520` is ahead on
  `true-randomizer` only. Not phone-tested.
- Gate now accepts the filtered pool: **196/200 seeds (98 %)** at 174 mainPathLength=-1 + 176
  four straight paths; 98/100 at one, two and ten straight paths. Before this work: 0/30.
- `DoorParity.filteredSingleArea`: PC SINGLE + US_SINGLE except r112 and r10e (-1).
  `DoorParity.listedFor(room, filtered)` treats r112/r10e as unlisted; filtered overloads
  `pcSource`/`pcCleanupSource`/`pcDestination(room, area, filtered)`; two-arg methods keep
  legacy/PC-pool behaviour. `DoorState` uses filteredSingleArea for singleDoor/singleAreaFor.
- r112 = ordinary two-door corridor (r112:0 <-> r111:25, r112:1 <-> r118:3).
  r10e = two real doorways: `PcDoorRoute.filteredState()` blocks r10e:1 (night quarry) so the
  generator links r10e:0 (quarry) + r10e:2 (lake); `toDeal` adds `DoorShuffle.Mirror(r10e:1 ->
  r10e:0's destination)` when r10e:0 moved (same physical door day/night; no second link end).
  `Deal.mirrors` + `Deal.filteredPool`; `buildDirected(links, edges, mirrors)`;
  `formatDoorsFile`/`appendSeedLog` write mirrors; `DoorProof.checkLink(a,b,filtered)`.
- `DoorState.closeOrphans` (usSingles only, end of createSecondaryPaths): after PC 174/175/176
  links every room outside the strongly connected r100 component using only still-available
  doors and PC-legal pairs (source<->destination or source<->source); each candidate is
  simulated (keeps every connected room connected + component grows) else reverted. Covers
  leaf termini, skipped one-way rooms (r101, r118, r214), protected key-source rooms and
  anchor swap-outs. ~6 links/seed. PC's own draws unchanged.
- 174 walk 65-75 rooms (72.4 avg of 76 eligible), ~94 changed pairs.
- Remaining 2 % refusals: PC's own unfiltered source draws (174 anchor recovery IL 0B08/0B3B
  and 174 final link IL 1976/1A2F with only Regular filtering) pair a socket outside its
  room's allowlist (r101:1, r220:0, r306:1); DoorProof.checkLink rejects them -> retry loop.
- Tests updated: PcRouteHarness.testFilteredPool (r112/r10e state, 6/6 gate, mirror row,
  closure links), test_door_parity_areas.py (8), test_door_state_sources.py,
  test_pc_route_sources.py. Scratch drivers: .harness/analysis/PcFilterExp.java (acceptance),
  PcFilterDiag.java, PcFilterClosure.java, PcFilterMirror.java.
- WIRED 2026-12-27 (`475f34bae`, CI 52100989664, artifact 17972926959): `DoorShuffle.generate` runs the PC route
  (filtered pool + anchor shuffle + DoorProof gate + 32-attempt retry) unless Same-Stage keeps the legacy Campaign.
  See `.harness/memory/route-generator-stages.md`.
- Next: story-sequence hold + stage-5 item side (ItemShuffle beforeGate/pathTo/beforePuzzle
  vs PC 182/183 route segments) -> wire PcDoorRoute + anchor shuffle with the 32-attempt retry
  loop (map Path limit/Room target to maxStraightPaths/mainPathLength) -> rewrite
  RouteHarness/CampaignStress -> full 13-check set -> CI -> phone test.
