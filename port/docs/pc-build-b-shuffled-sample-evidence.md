# Build B: evidence from the shipped ShuffledRooms sample

The April 11 Build B package in `Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData/`
is not just data: it also ships one **real PC door-randomizer output**:

- `ShuffledRooms/rXXX_015/rXXX_015.txt` (plus `.AEV` copies) for all 80 pool rooms,
- `AllUsedRoomList.txt` (67 rooms) and `MainPathRooms.txt` (26 rooms),
- `PathSegments/r101|r112|r118|r201|r208|r20d|r20e|r211|r306|r316|r40e.txt`.

Everything here was read from those files (the 360 pipeline deletes old `ShuffledRooms`
output at start, so this is the author's last run, packaged by accident or as an example).
Reproduce with `python3 .harness/analysis/pc_shuffled_sample.py` (read-only) and the
comparison scripts noted below. PC event numbers are the PC template `# Event` indexes,
not US door areas; see [the return crosswalk](pc-build-b-gc-return-crosswalk.md).

## What the sample shows

1. **The pairs are exact two-way links resolved through `Return/` sections.**
   140 door events differ from their pool templates; 139 of them resolve to exactly one
   `Return/rXXX_N_return.txt` *Return* section by destination stage, room and x/y/z
   (one event, `r20d:16`, matches two duplicate return files). Those 139 entries form
   **70 pairs and all 70 are reciprocal** (each end's destination data is the other
   end's Return section). So `CreateTwoWayLink` behaves as a strict two-way writer in
   real output; there is no half-linked door.
2. **`Return/` files decide what PC can link at all.** 16 of the 203 pool door events have
   no `Return` file, and every one of them is unchanged in the sample:
   `r10b:6 r10e:4 r10e:5 r214:8 r215:2 r217:7 r21d:12 r221:0 r311:14 r312:0 r312:1
   r318:1 r324:2 r324:3 r326:0 r331:2`. `CreateTwoWayLink` refuses a link whose source or
   destination return file is missing (only `r332:0` is bypassed), so these doors can never
   be rewired on PC. This is the mechanical reason PC leaves its stale event `r221:0`, the
   `r215:2` pit drop and the two `r312` one-way exits vanilla.
   **US area crosswalk:** the 16 events are PC template event numbers, not US areas. Three
   are stale duplicate triggers whose destinations are also served by linkable PC events
   with Return files: PC `r21d:12` (same destination as PC 24 / US area 12), PC `r221:0`
   (same as PC 27 / US area 0) and PC `r326:0` (same as PC 7 / US area 0). `r311:14`,
   `r318:1`, `r324:2` and `r324:3` have no US door socket. The **nine US sockets** that
   cannot be rewired are therefore `DoorParity.NO_RETURN`: `r10b:6 r10e:4 r10e:5 r214:8
   r215:2 r217:7 r312:0 r312:1 r331:2`. The linkable US r221:0 is PC event 27; our
   `r229:2<->r221:0` pin and r312 transition edges keep the same practical behaviour.
3. **Reserved key source doors do get linked.** `KeyItemRequiredSourceDoors` is a
   *reservation from random source draws*, not "never linked": in the sample,
   `r101:25` (paired with `r20a:0`), `r201:33` (with `r40e:0`), `r211:0` (with `r212:0`),
   `r30d:1` (with `r203:0`), `r316:1` (with `r112:1`) and `r31b:1` (with `r321:0`) all had
   their destination rewritten; only `r118:4`, `r208:1`, `r306:4`, `r306:5` stayed vanilla
   and `r31c:0` is not in the sample at all.
4. **Cleanup can pair two source doors without a destination allowlist.**
   68 of the 70 pairs are a legal PC `EligibleSourceEvents` -> `EligibleDestinationEvents`
   match. The two exceptions are source↔source pairs: `r101:25 <-> r20a:0` and
   `r20d:16 <-> r225:18` (both ends are source-eligible, neither destination-eligible).
   That is the 176 leftover-cleanup phase, and it ignores the destination list.
5. **PC does not consume every pool room.** 13 of the 80 pool rooms had no rewired door:
   `r118 r11f r208 r20c r20e r214 r215 r216 r219 r306 r308 r312 r327`. The shipped
   `AllUsedRoomList.txt` (67 rooms) is exactly the set of rooms with at least one changed
   door, and `MainPathRooms.txt` (26 rooms) is the run's main path
   (`r100 r103 r107 r10b r113 r11a r11c r203 r204 r205 r207 r209 r20b r210 r21d r220 r223
   r224 r305 r30d r311 r31b r31d r321 r324 r326`). Our current planner instead refuses a
   deal unless every drawable candidate is placed.
6. **The sample leaves rooms unreachable, and PC's own exporter agrees.**
   Against the pool/AllFiles templates the vanilla graph reaches 106 rooms from `r100`;
   the sample reaches 84. Lost: `r102 r108 r10f r117 r118 r11f r200 r206 r208 r20c r20e
   r215 r216 r219 r22c r30c r30f r312 r315 r31a r31c r320 r327 r329`. The shipped
   `PathSegments/r118.txt`, `r208.txt`, `r20e.txt` and `r306.txt` are **empty** — PC's own
   `FindPathToTarget` (183) found no path, so the run really shipped that state. The cut is
   attributable to rewiring entries like `r101:25` (the tunnel's only entrance) and
   `r30d:26` (r312's only entrance). The one-way escape room `r333` is the only room in
   the reachable set that cannot get back.
   Note `PathSegments/r101.txt` is the used-door BFS path `r100 r11a r224 r11c r220 r10b
   r209 r205 r223 r113 r31d r204 r10c r101` — i.e. the run's main path runs the long way
   round, which is what a fully dynamic main route looks like.

## Consequences for CE4 (see the replacement plan)

- The `DoorParity.checkLinks` rule "one end a PC source and the other a PC destination"
  matches 68/70 real pairs but is **too strict for cleanup leftovers** (source↔source) and
  **wrong for reserved key doors**, which PC links while merely keeping them out of random
  source draws. The new generator needs a link-eligibility rule with three cases:
  path draw (source→destination allowlists), reserved-source draw exclusion, and cleanup
  pairing (no destination filter, any remaining available source).
- Model the `Return/` file gate: a PC event without a return file is unlinkable. For the
  US port, that is expressed by the existing pins/transition edges plus an explicit
  "no-return" socket list from the `Return/` directory.
- Pool rooms may stay untouched; do not force every drawable room into a deal. Keep
  `AllUsedRoomList` (rooms that actually changed) and `MainPathRooms`-style lists for item
  placement, the way PC does.
- The sample proves PC does **not** check reachability (24 rooms lost, four empty key
  path exports). CE4's refusal proof stays as an extra gate; a PC-faithful generator will
  therefore refuse some layouts PC would ship (including this one). That is deliberate:
  CE4 is played on a phone and cannot rely on a human noticing a dead tunnel.
- Reserved key doors that CE4 currently refuses to link entirely (`r30d:1`, `r316:1`,
  `r101:25`, …) are the largest expected difference between our current deals and a
  faithful PC generator.
