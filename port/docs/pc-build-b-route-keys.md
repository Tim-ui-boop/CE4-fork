# Build B: from a failed branch to a key-placement candidate

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). Build B findings below are reference evidence.

Source: the fingerprinted PC executable in the [port map](pc-build-b-port-map.md). Reproduce with `python3 .harness/analysis/build_b_reference.py 175 182 183 184 260 266 272 282` from the workspace root. Offsets below are hexadecimal IL offsets, not GameCube addresses.

**Failure is not synonymous with a full reroll.** In `CreateMandatoryStraightPaths` (175:0AC4–0B4C), the auxiliary destination must exclude the already designated final link door. A null result logs “Path compromised”, increments a local counter and branches forward past `CreateTwoWayLink` and the associated used-door bookkeeping. The word “FATAL” in this message is not a throw, an abort of the seed, or a rollback of earlier links. Do not fill this gap with an unrestricted door. Conversely, that behavior is evidence for this call site, not a universal PC error policy.

**The exporter can produce an empty file.** Row 182 first deletes existing files in `PathSegments`. Row 183 uses a queue, tracks visited rooms, and records predecessors. Row 184 checks the predecessor map: null or no target entry writes empty text; success walks backwards from the target, reverses the list and writes one room ID per line. A file's existence therefore does not establish reachability. The shipped `PathSegments/r101.txt`, for instance, starts at r100 and ends at r101; it is a format sample, not a captured result for a known seed.

**How the item generator uses the route.** Row 260 loads segment files for r101, r118, r112, r20d, r20e, r201, r211, r306 and r40e at different sites. These lists are not interchangeable. The caller groups keys and then applies separate eligibility, existing-key exclusions, door-used-room filtering and main-path constraints before `RandomizeKeyItems`; see [Conditional key-group placement](pc-build-b-conditional-keys.md). Two helpers have different inclusion rules:

- `FindRoomsAfterDivergence` (272) compares the paths from the beginning until the first mismatch. No shared prefix returns an empty list. Otherwise the candidate set is the **last shared room plus both remaining suffixes**, with duplicates removed, not just rooms found exclusively on one branch. `[A,B,C,D]` versus `[A,B,E,D]` yields membership `{B,C,D,E}`; identical paths yield only the last room. Do not assume hash-set enumeration order is a portable RNG ordering contract.
- `GetPathRestrictedTargetRooms` (282) returns empty immediately if the target is outside the accessible-room set. Otherwise it walks the ordered main path, adds each accessible room, and stops **after including** the first target. If the target is accessible but absent from the main path, it discards the accumulated prefix and returns **only the target**. Example with accessible `{A,C,T}` and path `[A,B,C,T,Z]`: result `[A,C,T]`. With path `[A,B,C]`: `[T]`. Neither fallback authorizes unrestricted placement.

**Choosing a room does not guarantee writing an item.** `SafelyPlaceItem` (266) logs and skips an uninitialized occupancy tracker or a previously occupied entry. Distinguish room eligibility, actual slot availability, and successful write in a port's regression logs. Even a successful modeled write does not establish the player can collect the key before its lock.

## Room selection and exhausted slots

In `RandomizeKeyItems` (270:0046–00F3) the PC algorithm first picks a room index from the current target-room list, then an entry index from that room’s `ItaEntriesList`. It is not one uniform draw from all slots across all rooms: with two eligible rooms containing one and nine slots respectively, each room initially receives half the probability, not 10% and 90%. An exhausted selected room is logged and removed by index. Empty target-room lists produce the explicit critical-failure message “All target rooms are exhausted”; this is not evidence a required item was successfully placed. The method checks the ITA entry text and calls `SafelyPlaceItem` at 0267. The successful and occupied-entry paths both remove the attempted slot from the room list (0394,03F8), preventing it from being treated as fresh on subsequent attempts. Keep the [regular/key entry declarations](pc-build-b-ita-room-data.md) separate from this choice of list: a key item can consume a *regular* candidate entry.

## Which doors count when exporting a key path?

Method 183:00F3–0118 calls `Concat(AvailableDoors, UsedDoors)` but **discards its return value**. The list it actually enumerates is `UsedDoors.Distinct().ToList()`. Do not build the key-placement reachability graph from every physical or available door. A connection left available but never used by the shuffle cannot supply a shortcut in this search. `Distinct` applies to the door elements; it is not a room-ID deduplication rule. Room visitation is tracked separately.

The start is marked visited and queued with null predecessor. A target is accepted upon dequeue. During expansion the destination exclusion list contains `r332`; an empty destination, an unknown room, or an already visited room is skipped. For a newly discovered room the method records the predecessor **before** enqueueing it, so a later door to the same room does not replace that predecessor. Exhausting the queue returns null; the exporter can therefore legitimately write an empty segment. Source: 183:000C–0051, 00A5–00EE, 0301–0434, 04FC–04FD.

**Discriminating fixture (prediction):** start A has an unused physical door directly to C and a used door to B; B has a used door to C. Expect the exported list `[A,B,C]`, not `[A,C]`. Remove B’s used link and expect no path despite A’s unused door. This tests the PC route *model*, not whether the player can walk through a particular GameCube exit.

## Export targets and the three different missing-path cases

Method 182 clears the previous segment files, prepares targets from the key-required source rooms plus r112, r40e and r20e, and explicitly removes r30d, r31b and r31c from the target collection (0021–00A1). For a target absent from the used-room list it logs a skip and does not call either search or export. For a used target, both calls receive **r100** as the start (00ED–0103). These cases have different artifacts: a skipped target has no fresh file; a searched but unreachable target has an empty file; a successful search has a file of ordered rooms. Do not silently use a previous seed’s file for the first two cases. The rule describes what the PC exporter produces, not a guarantee that the later item consumer handles missing and empty identically.

## Mandatory branches: direct link, skip, or abandon this segment

`CreateMandatoryStraightPaths` (175) does not handle every failure by restarting the seed. Four branches jump to IL 0E0D, which advances the outer enumerator. Their effects before that jump differ:

| Condition | PC action | Evidence (hex IL) |
|---|---|---|
| Mandatory destination unavailable or already linked | Log and skip; no increment of local 4 on this branch. | 0360–0380 |
| Segment pool empty | Attempt the direct-link path instead of skipping. Take the first available door on the destination side (generic call at 043A); pass its event number and the reserved final-link event to `CreateTwoWayLink`. No random candidate-index draw at this selection site. | 0413–0463 |
| No eligible start door | Log, increment local 4, advance outer enumeration. No unrestricted-door fallback here. | 061B–0641 |
| No auxiliary door on the reserved room | Log, increment local 4, advance outer enumeration. | 0ADA–0AFB |
| Terminus has no final door | Log, increment local 4, advance outer enumeration. No final two-way link is made on this branch. | 0C27–0C4D |

**Porting fixture:** distinguish an empty *segment pool* with a usable destination door from an empty *eligible start-door list*. The former follows the direct-link path; the latter abandons that segment. Neither a warning nor the word “FATAL” proves that the whole PC generator rejected the seed. The branch jumps also do not establish that earlier mutations were rolled back. Keep CE4’s activation check separate from these PC failure semantics.
