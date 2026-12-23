# Build B: door selection and post-main-path cleanup

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). Build B findings below are reference evidence.

Read with the [Build B port map](pc-build-b-port-map.md). Evidence: static instructions from the fingerprinted release. Reproduce from workspace root: `python3 .harness/analysis/build_b_reference.py 164 165 595 597 599`. Numbers below are hexadecimal IL offsets inside each method. The examples are predictions, not observed seed logs.

## Picking a door (165, SelectEligibleDoor)

1. Start with this room's current `AvailableDoors`, not all original triggers. Exclude the passed door **object**, not all entries sharing its event number (0022–003E; predicate 597 compares references). Preserve list order.
2. Apply an event allowlist only if **both** `IsOneWayRoom` and a non-null `OneWayRoomRestrictions[RoomId]` record are present (003F–004A). False direction argument selects `EligibleSourceEvents`; true selects `EligibleDestinationEvents` (0050–0062). For this case, a null or empty selected list means **no eligible door**, not unrestricted access. Otherwise keep only candidates whose `EventNumber` is in that list (predicate 599). A one-way room with no restriction record takes the unfiltered path.
3. Empty candidate list: return null without calling `_random.Next`. Nonempty: return `candidates[_random.Next(candidates.Count)]` (0096–00B7). Even with just one candidate, the program calls `Next(1)`. This helper chooses a door; it does not remove it, retry, or write a reciprocal link.

**Discriminating case:** let `AvailableDoors` contain distinct objects A(event 2), B(event 2), C(event 7), in that order. Exclude A. With no applicable restriction the candidates are B,C; source allowlist `[2]` leaves B; an empty destination allowlist returns null without drawing. An implementation that excludes by event number or treats an empty allowlist as a wildcard fails this case.

## Cleanup after building the main path (164, ApplyDependencyCleanup)

The method constructs membership sets from two separate inputs: main-route rooms M and reserved rooms R. Do not combine them into a single visited set. For each dependency `(required, dependent, doorIdToBlock)` the gate at 004B–007A is:

```
required in (M union R) AND dependent not in M
```

The dependent being reserved is **not** sufficient to keep the door. When the gate passes, the room lookup uses `required`. The identifier must split at `:` into exactly two parts and its second part must parse as an integer (009A–00D5); a malformed identifier is logged and skipped. The prefix is not used for the lookup. Predicate 595 compares `EventNumber`; if a matching candidate exists the code removes one match from the required room's available list (00D7–0108). It does not erase the underlying room trigger or remove every door with that number.

A separate pass iterates `MainPathOnlyRooms` (017B–01ED). A main-path member is kept. An unknown room is skipped. A room present only in R is explicitly spared with a warning. For a known room in neither set, `AvailableDoors.Clear()` leaves no exits available to later construction. Do not implement this as deleting the room from disc or removing a previously written connection.

**Discriminating case:** required A is reserved but off the main route; dependent B is also reserved but off the main route. The dependency can remove A's designated door; the later whole-room pass nevertheless spares A. Moving B onto the main route prevents that dependency removal.

## What CE4 must represent separately

`Tools/DoorRandomizerData/Return/r101_25_return.txt` describes r101 event 25 → r102 event 0. Each direction has its own destination coordinates, angle, stage and room. A room ID, a door event number, and an arrival transform are therefore not interchangeable. The file accompanying Build B is format evidence, not evidence of a new shuffled seed. CE4's `DoorShuffle.java` instead permutes safe degree-two/degree-three groups. Preserve its reciprocal writes; implementing these two PC helpers alone does not implement PC route construction or prove Ashley, key or geometry safety.

**Next trace:** follow `CreateSecondaryPaths`, then the item generator’s consumption of the exported segments, before declaring door/key parity.

## Main-path recovery and quarantine

`CreateShuffledPath` (174) treats source and destination failure differently even when it prints the same error. At 0F8B–0FB9, zero eligible **source** doors logs the error and returns from the method. At 11B6–11F2, zero eligible **destination** doors after regular-room restrictions logs the same text, removes a room by index and jumps back toward the loop. The integer used for `availablePathRooms.RemoveAt` was drawn against `selectablePathRooms.Count` (0FD5–0FFE); the lists must not be assumed identical. The selected room was already added to `_mainPathRoomsUsed` before the destination check (1003–101A). This is not proof a link was completed or that the add was rolled back.

The anchor-recovery branch is distinct: no available source at 0B08–0B36 jumps to IL 13D0, **past** the anchor's source/event draws. With a source, it draws the outgoing door and then an allowed incoming event at 0B4A and 0B80. Do not consume those rolls on failure. For required rooms appended at the end, no eligible door from the previous room logs the failure and leaves to the final return (1746–17AF → 1F52). Do not confuse this with the mandatory straight-segment helper, which can abandon a segment yet continue enumerating other destinations.

Only the successful final-link branch calls `CreateTwoWayLink` (1A2F). Both endpoints are registered globally and moved from available to used in their room lists (1ACA–1B23). The terminus's remaining doors are moved locally to **used**, without creating additional links in that loop (1B28–1BF0). For hardcoded links, the quarantine check tests the **dictionary key/source** against `_mainPathRoomsUsed` (1C20–1C57), not the destination. If the source was unused, a found destination is removed from the secondary room pool if present, its available doors move to **blocked**, and a matching source door, if found, is also moved to blocked (1CAD–1E13). Neither marking a door used nor blocking one writes a new reciprocal transition by itself.

**Regression fixture:** run one case with an empty eligible source and another with an empty eligible destination. Check method return versus candidate removal, RNG draw count and whether a two-way link was written; matching log text alone cannot distinguish them.

## Main-route state machine (174) overview

- **Pool (006B–00E1):** all rooms except single-door rooms and `SecondaryOnlyOneWayRooms`, then `min(MainPathLength, Count)` random rooms moved into the path pool; the rest stay in the eligible pool. `MainPathLength <= -1` keeps all eligible rooms.
- **Critical rooms (00E3–01F0):** when `_enableKeyItemRequired`, take the `KeyItemRequiredSourceDoors` keys that exist in `Rooms` and are not `r100`, draw up to two at random without replacement, remove them from the path pool, and add them to `_protectedSecondaryPathRooms`.
- **Multi-door anchors (01F1–03B8):** anchor id list `{r204}` plus `r306`/`r211` unless those ids are protected. When the target path length exceeds one, filter to existing anchors that are in the path or eligible pool and not protected; if none is already in the path, draw one and swap out the first path-pool room whose id is not in the anchor list (the chosen anchor must be in the eligible pool). The swap logs a warning when the path pool contains only anchors.
- **End room (03BA–0496):** candidates are `{r210}` when `r201` is protected, otherwise `{r11f, r212}`; draw with `Next(Count)`; the chosen room is stored as `MainPathFinalRoomId` and is the final link's destination.
- **Main loop (0715–13CF):** while the path pool is non-empty, a hardcoded entry for the current room (inert in Build B) forces its destination and continues; otherwise build the selectable list by copying the path pool, dropping the first hardcoded destination and dropping rooms whose `_roomDependencies` required room is absent from that copy, then:
  - if selectable is empty: anchor recovery (first anchor room still in the path pool → link to its first eligible destination event; empty source pool ends the loop), otherwise stop the loop; a single remaining room is recorded;
  - otherwise filter the current room's available doors by `RegularRoomRestrictions` or `OneWayRoomRestrictions` source events (none → log and return immediately), draw the source door, draw the destination index from the selectable copy, add the destination room id to `_mainPathRoomsUsed` **before** checking its doors, resolve the destination door (one-way: first door matching `EligibleDestinationEvents.FirstOrDefault()`; regular: available doors filtered by `RegularRoomRestrictions` when present, then random pick), and link both doors two-way while moving them to room-local used and into `usedDoors`.
- **After the loop (13D0–1969):** dependency keys whose dependent room exists, is not in `_mainPathRoomsUsed` and is not protected are removed from the path pool; then for every dependency whose dependent room is in main or protected and whose required room is not in main, the required room is appended (missing room, empty available list, single-door or `SecondaryOnlyOneWayRooms` is rejected). Required rooms are visited in random order (one unbounded `Next()` key per room), linking the previous room's `RegularRoomRestrictions`-filtered door to the required room's first available door matching its one-way destination list when it has one, otherwise its first available door; no source candidate returns from the method, a missing destination door skips just that room.
- **Final link and quarantine (1969–1E8A):** the final room's first `RegularRoomRestrictions`-filtered available door links to the end room's first available door; remaining end-room doors move to room-local used without links; the end room id is appended to the path list; unused hardcoded entries block their destination's available doors and source exit door; then `ApplyDependencyCleanup` runs with the main room set and protected room set using this build's empty dependency/MainPathOnly lists.
- **Not wired yet:** the explicit activation/refusal gate and export (183) are stage 4; a successful 174 return is not proof of reachable geometry.
