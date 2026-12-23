# Build B: secondary branches, loop closure and cleanup links

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). Build B findings below are reference evidence.

Evidence: `CreateSecondaryPaths`, MethodDef 176, embedded executable from the fingerprinted package. Reproduce with `python3 .harness/analysis/build_b_reference.py 176 187` from workspace root. Coordinates below are hex IL offsets in that method. Random bounds are C#/.NET `Next` bounds: inclusive lower, exclusive upper. These are static rules, not observed seed paths. Read after [main-path construction](pc-build-b-door-selection.md) and [mandatory paths](pc-build-b-route-keys.md).

## Static inputs (187 `.cctor`)

The `DoorSwapper` static constructor initializes:

- `GuaranteedEndRoomIds` = `{r10d}`;
- `_roomDependencies` = `{r210 -> r201, r306 -> r303, r221 -> r220, r214 -> r217}` (dependent room to required room);
- `PostMainPathDependencies` and `MainPathOnlyRooms` are empty lists in this build;
- `HardcodedPaths` and `ForcedMirrorLinks` are empty maps with no later writer.

The `DoorSwapper` instance constructor sets `MainPathLength = -1`, `MaxStraightPaths = 1`, `_allowMoreLoops = true`, `CandidateRoomsLeadingToSaddler = {r112}`, `MainPathFinalRoomId = r11f`, `StartingRoom = r100` and empty `usedDoors`, `_mainPathRoomsUsed`, `_protectedSecondaryPathRooms`.

## Initial pools and dependency blocking

- **Max segment length (000D–001F):** `MainPathLength <= 14 ? 4 : int.MaxValue` (local 1).
- **Main-path room ids (0020–0066):** rooms whose `Triggers` contain any door in `usedDoors` (a `HashSet<string>` of room ids). 174 leaves required-room and hardcoded links out of `usedDoors`, so only anchor, normal and final links feed this set.
- **Eligible source rooms (006B–0101):** regular `SecondaryShuffleRestrictions` rooms with `AvailableDoors.Count + UsedDoors.Count > 2`, not one-way, not single-door, present in `mainPathRoomIds`; plus one-way rooms (not `SecondaryOnlyOneWayRooms`) present in `mainPathRoomIds`; distinct and concatenated in that order.
- **Secondary destination rooms (0102–0123):** rooms that are not one-way and not single-door, not in `mainPathRoomIds`, with at least two available doors.
- **Dependency blocking (0125–02AA):** for every `_roomDependencies` pair `(dependent, required)`: skip when `mainPathRoomIds` contains `required`; skip when the dependent room does not exist; when the required room is missing (log warning) or is not in `_protectedSecondaryPathRooms`, call `BlockAllDoors(dependent)` (all `AvailableDoors` move to `BlockedDoors`). A protected required room keeps the dependent room intact.
- **Termini pool (02C6–039D):** single-door rooms with exactly one available door, minus `r100` and minus `MainPathFinalRoomId` (each removed when present).
- **Available source doors (03F2–0425):** for each eligible source room, its `AvailableDoors` filtered by `SecondaryShuffleRestrictions[room]` when that room has a record; a one-way room without a `OneWayRoomRestrictions` record logs and contributes `Empty`. Regular rooms without a record contribute all available doors. This list is a snapshot of door objects taken before the restriction passes; it is not refreshed when rooms are mutated.

## Restriction passes change the live pools

For each `SecondaryShuffleRestrictions` entry, the method walks that room's `AvailableDoors`, compares each event number against the restriction list, and moves illegal door objects from AvailableDoors to UsedDoors. This is in-place; later candidate pools do not see those events. Missing room objects are skipped (0491–05F1). Then it iterates `OneWayRoomRestrictions`, forms a union of source and destination allowed events, and moves disallowed door objects from AvailableDoors to UsedDoors (05F2–079E). The mandatory one-way rooms r101 and r118 skip this pass (063C–0669), preserving their special path role. Empty allowed-event union means all current doors in an affected one-way room are quarantined, not unrestricted.

After those passes the method builds the one-way intermediate pool: all one-way rooms that are not `SecondaryOnlyOneWayRooms` (0909–093D).

**Important difference from `SelectEligibleDoor`:** these passes quarantine doors, they do not delete the room or original trigger. Future restricted candidates must use the mutated `AvailableDoors` list. Do not run them against a copy and expect PC parity.

## Reserved doors and the mandatory 175 call

When `_enableKeyItemRequired` is on (0946–0A48), the method walks `_protectedSecondaryPathRooms` restricted to `KeyItemRequiredSourceDoors` keys and appends that room's available doors whose event is in the room's reserved event list to the reserved door pool (local 0xB); missing room objects log a warning and are skipped. It never removes those doors from `AvailableDoors` here: reserved key doors remain in the ordinary pools and can still be drawn as a 176 source door or cleanup door (the shipped sample's `r30d:1 <-> r203:0` branch link uses a reserved key door as a branch source). `IgnoredSourceEvents` is read only by `CreateReturnFiles` (171), which has no caller in Build B.

At 0A48–0A56 the method calls `CreateMandatoryStraightPaths(175)` with the assignment-Leon boolean, the eligible source room list, and by-reference access to the available source doors, reserved door pool and termini pool. 175 mutates those three lists in place; 176 continues with the mutated lists.

## Guaranteed terminus and the branch budget

First (0A60–0AB6): when the room `r201` has zero used doors, `r210` is added to `GuaranteedEndRoomIds`; when `r220` has zero used doors, `r221` is added. (The comparison is against 0, not 15.) Then the termini pool is filtered to `GuaranteedEndRoomIds`; when the result is non-empty one room is drawn with `Next(Count)`, removed from the termini pool and logged as the single high-priority exclusive terminus (0AE6–0B6E). The rest of the termini pool is kept; only the first branch of the mode can use the exclusive room.

The configured secondary-branch budget is `min(MaxStraightPaths - (enableAssignmentLeon ? 2 : 1), min(AvailableSourceDoors.Count, AvailableTermini.Count))` using the pools after the exclusive terminus was removed. At 0B75–0B88 `min(AvailableSourceDoors.Count, AvailableTermini.Count)` is local 0F. At 0BF9–0C02 the boolean parameter `enableAssignmentLeon` selects the literal **2** when true and **1** when false. At 0C04–0C14 the IL computes `MaxStraightPaths - that constant` and passes it with local 0F to `System.Math.Min`, storing local 0x11. There is no division: the literal 1 or 2 is subtracted before the `Min`. A zero result logs that there are no more paths; a negative result is nonzero and the `i < budget` loop runs zero times. Example with `MaxStraightPaths=3` and both counts at 5: false gives `min(2,5)=2`, true gives `min(1,5)=1`; with both counts at 2: false gives 2, true gives 1.

## Branch loop

At each iteration of `for (int i = 0; i < budget; i++)` (loop head 0C59, increment 1880, test 1886):

1. A local flag (0x3D) is set to zero and never written again in the method.
2. Break when `AvailableSourceDoors` is empty; break when the termini pool is empty and no exclusive terminus remains.
3. Draw a source door with `Next(Count)` from the global source door list. The door is **not** removed from that list here.
4. When `i == 0` and the exclusive terminus exists, it becomes this branch's terminus and the exclusive flag clears. Otherwise, because the local flag is always zero, the branch at 0CE6 (`brfalse -> 0F6B`) jumps straight to the single-door terminus pick: draw a random terminus room from the termini pool with `Next(Count)` and mark it as taken. **The established-map closing block at 0CEB–0F27 is unreachable in this binary**, and the warning/fallback block at 0F00–0F69 is unreachable with it. Every Build B secondary branch ends at a single-door terminus.
5. Resolve the terminus door from `SingleDoorRestrictions[room].EligibleSourceEvents`: when the room has no record or the eligible list is empty, log the error, remove the room from the termini pool if it is not the exclusive room, decrement the budget and skip this iteration (0F99–0FEE). Otherwise take `First()` and `FindTriggerByEventNumber` on the terminus room (0FF0–0FFE). A non-exclusive terminus room is removed from the termini pool at 1000–1013.
6. Find the owning room through `Triggers.Contains(sourceDoor)`. If its `AvailableDoors` no longer contains the source door (it was quarantined after the snapshot), log a warning, remove the source door from the global source list, decrement the loop index and retry (1031–1141). Otherwise remove the source door from room-local `AvailableDoors` and add it to local `UsedDoors` (1144–115D).

## Segment selection and intermediate rules

The intermediate pool is the concatenation of the one-way non-secondary rooms (local 0xA) and the secondary destination rooms (local 4), without a distinct pass (1150–1180). When the pool has more than one room, the segment length is `min(max(1, Next(1, pool.Count / 2)), maxSegment)`; `Next(1,1)` returns 1 without a draw. Rooms are drawn without replacement until the segment length is reached or the pool is empty (11B8–1200).

Each intermediate is processed in draw order (131F–1624):

- **Regular intermediate** (not one-way, not single-door): take its available doors not in `usedDoors`, filter by `SecondaryShuffleRestrictions[room]` when present, and require at least two remaining doors (fewer skips just this intermediate). Draw the entry door with `Next(Count)` and remove it from that local list, then draw the exit door from the remaining list with `Next(Count)`.
- **One-way or single-door intermediate:** read `OneWayRoomRestrictions.GetValueOrDefault(room)`. Null skips the intermediate. Otherwise the entry door is the first available unused door whose event is in `EligibleDestinationEvents`, and the exit door is the first other available unused door whose event is in `EligibleSourceEvents`. A missing entry or exit skips the intermediate.
- **Accepted edge:** `CreateTwoWayLink(previousRoom, previousDoor, intermediate, entryDoor)`; both the entry and exit doors are added to `usedDoors` and moved from the intermediate's `AvailableDoors` to its room-local `UsedDoors`; the exit door becomes the next previous door and the intermediate the next previous room. A rejected intermediate leaves the previous door and room unchanged.

The final edge (1625–1642) calls `CreateTwoWayLink(previousRoom, previousDoor, terminusRoom, terminusDoor)`; both doors enter `usedDoors` and move from room-local available to used. A single-door terminus is removed from the termini pool (17F2–1816). The two log texts differ only by whether the terminus is a single-door room.

## Cleanup pools and priority link

After the branch loop the cleanup source pool is built from rooms with at least one trigger in `usedDoors` (1899–19B4): for regular restricted rooms, available doors not in `usedDoors` whose event is in the room's `SecondaryShuffleRestrictions` list; for one-way restricted rooms, available doors not in `usedDoors` whose event is in `EligibleSourceEvents`; the concatenation is de-duplicated. Reserved key doors are not filtered out of this pool.

A high-priority exclusive terminus left unused can receive a forced cleanup link (19B6–1BA8): when it still has an available door and the cleanup pool is non-empty, draw one source with `Next(Count)`, link it to the terminus's first available door with `CreateTwoWayLink`, consume both doors, call `usedDoors.Add` on both, remove the source from the pool and the exclusive room from the termini pool. If the terminus has no available door or the pool is empty the forced link is skipped with a warning; no unrestricted endpoint is invented. This link is not constrained by the branch budget.

## Single-door cleanup, leftover pairing and self-link

For the single-door cleanup stage (1BAD–1E85) the count is `min(cleanupPool.Count, terminiPool.Count)`, divided by three when `_allowMoreLoops` is false. Each iteration draws and removes a source door from the pool with `Next(Count)`, draws and removes a single-door room from the termini pool with `Next(Count)`, reads `SingleDoorRestrictions[room].EligibleSourceEvents` (a missing record, null or empty list logs and skips), resolves the trigger via `FindTriggerByEventNumber(First())`, calls `CreateTwoWayLink`, adds both doors to `usedDoors`, moves the source door from room-local available to used, removes it from the global source list, and moves the terminus door from available to used.

After single-door cleanup, method 176 repeatedly draws two doors from the remaining source pool, removes them from it, finds their owning rooms, calls `CreateTwoWayLink`, adds them to `usedDoors`, and removes them from both room-local `AvailableDoors` (1EC8–20E4). There is no destination allowlist filter in this pairing. When the pool's count is exactly one, the last door walks the separate self-link branch and calls `CreateTwoWayLink` with the same room/event at both ends (20EB–21F2); preserve it in a faithful model rather than pairing leftovers arbitrarily or deleting them. A one-element remainder is not paired: the second `Next(0,count)` is guarded by a count test, so the final element reaches the separate self-link branch below.

**Discriminating fixture:** give the remaining pool four doors across two rooms plus one final leftover. The first cleanup phase should draw pairs, link reciprocally and remove them; the remaining door should follow the explicit same-room/same-event self-link path. Re-run with a pool of one to cover the separate short-pool branch. These are predictions from the method, not evidence that such a self-link is physically traversable in G4BE08.

The tail of 176 (2258–238E) only reads used-door counts for the room ids r11f/r212 and r203/r11c and calls the logging helpers; it does not change any room, door or link.

## Port boundary

Build B's model distinguishes AvailableDoors, UsedDoors, blocked/quarantined doors, regular source doors and single-door termini. CE4's `DoorShuffle` is a small room permutation and does not implement this path generator. A graph passing reciprocity checks does not prove arrival coordinates, Ashley behavior, chapter-state transitions, key order or physical playability. Keep those as separate port and phone-test criteria.
