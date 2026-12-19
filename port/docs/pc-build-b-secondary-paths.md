# Build B: secondary branches, loop closure and cleanup links

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). Build B findings below are reference evidence.

Evidence: `CreateSecondaryPaths`, MethodDef 176, embedded executable from the fingerprinted package. Reproduce with `python3 .harness/analysis/build_b_reference.py 176` from workspace root. Coordinates below are hex IL offsets in that method. Random bounds are C#/.NET `Next` bounds: inclusive lower, exclusive upper. These are static rules, not observed seed paths. Read after [main-path construction](pc-build-b-door-selection.md) and [mandatory paths](pc-build-b-route-keys.md).

## The branch budget is not the requested straight-path count

Before filtering, room `r201` is added to `GuaranteedEndRoomIds` when it has fewer than 15 used doors; `r210` and `r221` are added when each has fewer than 15 used doors (0A5B–0AB6). This is independent of the later exclusive terminus selection. Method 176 reserves each `KeyItemRequiredSourceDoors` event by adding it to the corresponding room's reserved-event set (0944–0A12); missing room objects are logged and skipped.

The configured secondary-branch budget is `min(MaxStraightPaths - (enableAssignmentLeon ? 2 : 1), min(AvailableSourceDoors.Count, AvailableTermini.Count))`. At 0B75–0B88, `min(AvailableSourceDoors.Count, AvailableTermini.Count)` is stored in local 0F. At 0BF9–0C02, the boolean parameter `enableAssignmentLeon` — not the `_allowMoreLoops` field, which method 176 reads only later at 1BD1 — selects the literal **2** when true and **1** when false. At 0C04–0C14, the IL computes `MaxStraightPaths - that constant` and passes it with local 0F to `System.Math.Min`, storing local 11. There is no division: the literal **1** or **2** is subtracted from `MaxStraightPaths` before the `Min`, so the counts are not reduced first. A zero result logs that there are no more paths; a negative result is nonzero, so it skips that message and the `i < budget` loop runs zero times. Example with `MaxStraightPaths=3` and both counts at 5: parameter false gives `min(2,5)=2`, true gives `min(1,5)=1`. With both counts at 2: false gives `min(2,2)=2`, true gives `min(1,2)=1`. The earlier initializer adds r201 to guaranteed termini if its used-door count is below 15, and similarly r210 and r221; those candidates can affect the count before the budget.

## Restriction passes change the live pools

For each `SecondaryShuffleRestrictions` entry, the method walks that room's `AvailableDoors`, compares each event number against the restriction list, and moves illegal door objects from AvailableDoors to UsedDoors. This is in-place; later candidate pools do not see those events. Missing room objects are skipped (0491–05F1). Then it iterates `OneWayRoomRestrictions`, forms a union of source and destination allowed events, and moves disallowed door objects from AvailableDoors to UsedDoors (05F2–079E). The mandatory one-way rooms r101 and r118 skip this pass (063C–0669), preserving their special path role. Empty allowed-event union means all current doors in an affected one-way room are quarantined, not unrestricted.

**Important difference from `SelectEligibleDoor`:** these passes quarantine doors, they do not delete the room or original trigger. Future restricted candidates must use the mutated `AvailableDoors` list. Do not run them against a copy and expect PC parity.

## A high-priority exclusive terminus can override the ordinary choice

If `GuaranteedEndRoomIds` is nonempty, the method draws one room and removes it from that pool, logs it as the single high-priority terminus, and replaces the ordinary terminus pool with only that room (0AE6–0B6E). A one-entry pool still consumes a `Next(1)`. The ordinary `MaxStraightPaths` cap is then applied. Do not conflate “guaranteed terminus candidate” with proof that it is reachable or that it will successfully link.

At branch start, a source door is drawn and removed from the available source pool. The candidate room list is built by concatenating regular rooms and single-door terminus rooms, then selecting a room. Subsequent source/room picks are from shrinking pools. The number of source links is budgeted separately from whether each chosen destination can supply an eligible trigger.

## Regular, one-way and single-door destination rules

Each branch selects a start room and event, then processes a path segment containing zero or more intermediate rooms and an endpoint. For an ordinary regular destination with a `SecondaryShuffleRestrictions` record, a permitted event is drawn from that list and the corresponding trigger is obtained by event number. Missing/empty eligible events skip that path. `CreateTwoWayLink` runs only after both endpoint doors have been found. Once linked, both endpoints enter the used-door pools and are removed from their room-local AvailableDoors (1313–1624).

Single-door destinations draw from `SingleDoorRestrictions[room].EligibleSourceEvents`. If the selected room has no restriction record, use its available door directly. If it has a restriction entry but no eligible event, log and skip the path; do not silently fall back to all doors (1C89–1D26). Selected single-door rooms are removed from the terminus pool when consumed.

One-way intermediate rooms choose from the event list appropriate to the travel direction, while preserving the incoming event for the reciprocal side of the route. The original restrictions are direction-sensitive: source and destination lists can differ. Do not create a reverse door trigger where the PC model only records an arrival/return mapping.

## Closing a branch and the single-door fallback

When ordinary branch closure onto established rooms fails for all candidates, the code tries a single-door terminus fallback. If no single-door terminus exists, it breaks this closure loop, not necessarily the entire mode (0F00–0F46). It draws a single-door room; if its eligible event list is empty, the room is removed from the terminus pool and the attempt is skipped (0F4B–1013). If the incoming door object is absent from the global source pool, it is removed from the branch source pool; the current branch path is abandoned (1031–115A). A surviving source is linked only if its destination is still an eligible entry. Segment intermediates are processed in order; each accepted edge is immediately added to `usedDoors`, removed from the room-local AvailableDoors and added to room-local UsedDoors (1313–161F). The final edge then links to the selected terminus (1625–1642). A path with an unavailable intermediate or a missing `SecondaryShuffleRestrictions` source is not a successful completed segment.

A priority terminus left unused after branch generation can receive a forced cleanup link (19CE–1B7F). If the exclusive room has no available endpoint, or no regular source remains, the forced link is skipped; there is no invented unrestricted endpoint. This cleanup link uses the same two-way writer and updates global plus room-local used/available state. It is not constrained by the configured branch-count cap. Its regular source must itself have at least one currently available door; otherwise the forced link is skipped (19CE–1BA8).

## Cleanup and leftover self-pairings

After single-door cleanup, method 176 repeatedly draws two doors from the remaining source pool, removes them from it, finds their owning rooms, calls `CreateTwoWayLink`, adds them to UsedDoors, and removes them from both room-local AvailableDoors (1EC8–20E4). It then walks remaining doors individually and calls `CreateTwoWayLink` with the same room/event at both ends. The IL confirms this self-link behavior (20EB–21F2); preserve it in a faithful model rather than pairing leftovers arbitrarily or deleting them. A one-element remainder is not paired: the second `Next(0,count)` is guarded by a count test, so that final element reaches the single-door cleanup phase below.

**Discriminating fixture:** give the remaining pool four doors across two rooms plus one final leftover. The first cleanup phase should draw pairs, link reciprocally and remove them; the remaining door should follow the explicit same-room/same-event self-link path. Re-run with a pool of one to cover the separate short-pool branch. These are predictions from the method, not evidence that such a self-link is physically traversable in G4BE08.

## Port boundary

Build B's model distinguishes AvailableDoors, UsedDoors, blocked/quarantined doors, reserved events, regular source doors and single-door termini. CE4's `DoorShuffle` is a small room permutation and does not implement this path generator. A graph passing reciprocity checks does not prove arrival coordinates, Ashley behavior, chapter-state transitions, key order or physical playability. Keep those as separate port and phone-test criteria.
