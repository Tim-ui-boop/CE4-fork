package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Route-generator stage 4 bridge: converts the PC Build B door state model (DoorState) into
 * the campaign Deal written to doors.txt.
 *
 * The PC pipeline (174/175/176) lives in DoorState; this class builds the filtered US pool
 * state, converts a finished destination map into a Deal, runs the CE4 gate and exposes the
 * PC 182/183 route-segment export. Since stage 5 it is the active door generator (through
 * DoorShuffle.generate, which adds the anchor shuffle and the 32-attempt retry loop); the
 * legacy segment Campaign stays reachable through the same-stage option. See
 * port/docs/pc-route-generator-replacement.md.
 *
 * Conversion rules (PC marks the unused partner end of a half-drawn vanilla pair blocked):
 * - changed two-way doors become Link(a, b, true) and are the only lines written to
 *   doors.txt;
 * - the untouched partner of a changed door keeps its vanilla destination as a VanillaEdge
 *   (never written, followed one-way by the reachability graph);
 * - untouched catalog pairs become Link(a, b, false);
 * - a changed self-link (176 leftover) becomes Link(a, a, true);
 * - a one-way change (r332:0 bypass) is refused: Deal and doors.txt only write two-way ends.
 */
final class PcDoorRoute {
  private PcDoorRoute() {}

  /** PC 182 export targets; the list lives in DoorProof because the shared safety gate
   * checks the same anchors. */
  static List<Integer> segmentTargets() {
    return DoorProof.segmentTargets();
  }

  /** US catalog rooms that carry a PC Build B restriction row (Regular/Single/OneWay). */
  static Set<Integer> poolRooms() {
    Set<Integer> pool = new LinkedHashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      for (int room : new int[]{p.roomA, p.roomB}) {
        if (DoorParity.isRegular(room) || DoorParity.isSingle(room) || DoorParity.isOneWay(room))
          pool.add(room);
      }
    }
    return pool;
  }

  /** Fresh PC working state: only the pool rooms, seams outside the pool quarantined. */
  static DoorState poolState() {
    return DoorState.fromCatalogPool(poolRooms());
  }

  /** CE4 filtered-pool working state: the full US catalog (no quarantined seams, so the
   * 174 walk cannot dead-end on a hole), US_SINGLE leaf rows, and every PC ignored-source
   * or no-return socket held vanilla (blocked) so the path draw never links one. The
   * Saddler arena socket r332:0 is held too: PC's CreateTwoWayLink return bypass writes
   * only the source side there, which the two-way Deal and doors.txt writer cannot express.
   * r10e's quarry doorway is one physical door with two US sockets (r10e:0 day, r10e:1
   * night): r10e:1 stays out of the draw and the conversion mirrors r10e:0's destination
   * onto it, so the shack draws as its two real doorways (quarry + lake). r112 draws as an
   * ordinary two-door corridor (DoorParity.filteredSingleArea). */
  static DoorState filteredState() {
    DoorState state = DoorState.fromCatalog(true);
    for (DoorState.Door door : state.doors()) {
      if (DoorParity.ignoredSource(door.room, door.area)
          || DoorParity.noReturn(door.room, door.area))
        holdPair(state, door.room, door.area);
    }
    holdPair(state, 0x332, 0);
    DoorState.Door nightQuarry = state.find(0x10E, 1);
    if (nightQuarry != null) state.markBlocked(nightQuarry);
    return state;
  }

  /** Block one vanilla pair on both ends: the held socket and its partner stay on disc. */
  static void holdPair(DoorState state, int room, int area) {
    DoorState.Room r = state.room(room);
    if (r == null) return;
    for (DoorState.Door door : new ArrayList<>(r.available)) {
      if (door.area != area) continue;
      DoorState.Door vanilla = state.vanilla(door);
      r.available.remove(door);
      if (!r.blocked.contains(door)) r.blocked.add(door);
      if (vanilla != null && vanilla != door) {
        DoorState.Room other = state.room(vanilla.room);
        if (other != null) {
          other.available.remove(vanilla);
          if (!other.blocked.contains(vanilla)) other.blocked.add(vanilla);
        }
      }
    }
  }

  private static int key(int room, int area) { return DoorProof.key(room, area); }

  private static String name(int key) { return DoorProof.name(key); }

  private static Map<Integer, DoorShuffle.Socket> sockets() { return DoorProof.sockets(); }

  /** Final destination of every catalog socket: the state's map, vanilla outside the pool. */
  private static Map<Integer, Integer> destinations(DoorState state) {
    Map<Integer, Integer> dest = new LinkedHashMap<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      int ka = key(p.roomA, p.areaA), kb = key(p.roomB, p.areaB);
      dest.put(ka, kb);
      dest.put(kb, ka);
    }
    for (DoorState.Door door : state.doors()) {
      int from = key(door.room, door.area);
      DoorState.Door target = state.destination(door);
      // destination == self means "never linked" (quarantined seam): keep the catalog pair.
      if (target == null || target == door) continue;
      dest.put(from, key(target.room, target.area));
    }
    return dest;
  }

  /** Convert a finished PC destination map into the campaign Deal. */
  static DoorShuffle.Deal toDeal(DoorState state) {
    Map<Integer, DoorShuffle.Socket> sockets = sockets();
    Map<Integer, Integer> dest = destinations(state);
    Map<Integer, Integer> moved = new LinkedHashMap<>();
    for (Map.Entry<Integer, Integer> e : dest.entrySet()) {
      Integer from = e.getKey();
      Integer vanilla = null;
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        int ka = key(p.roomA, p.areaA), kb = key(p.roomB, p.areaB);
        if (ka == from) { vanilla = kb; break; }
        if (kb == from) { vanilla = ka; break; }
      }
      if (vanilla == null) throw new DoorShuffle.InvalidRoute("Unknown socket " + name(from));
      if (!vanilla.equals(e.getValue())) moved.put(from, e.getValue());
    }

    DoorShuffle.Deal deal = new DoorShuffle.Deal();
    deal.filteredPool = state.usSingles;
    deal.pcRoute = true;
    // r10e quarry doorway mirror (filtered pool only): r10e:1 (Quarry night) is the same
    // physical door as the linked r10e:0 (Quarry day). It is not a link end; when the day
    // socket moved, the night socket is rewritten to the same destination.
    int mirrorFrom = -1, mirrorTo = -1;
    if (state.usSingles) {
      Integer day = dest.get(key(0x10E, 0));
      Integer night = dest.get(key(0x10E, 1));
      if (day != null && !day.equals(key(0x109, 3)) && day != key(0x10E, 1)
          && night != null && night.equals(key(0x119, 6))) {
        mirrorFrom = key(0x10E, 1);
        mirrorTo = day;
      }
    }
    Set<Integer> linked = new HashSet<>();
    if (mirrorFrom >= 0) linked.add(mirrorFrom);
    for (Map.Entry<Integer, Integer> e : moved.entrySet()) {
      int from = e.getKey(), to = e.getValue();
      if (linked.contains(from)) continue;
      DoorShuffle.Socket a = sockets.get(from), b = sockets.get(to);
      if (a == null || b == null)
        throw new DoorShuffle.InvalidRoute("Link leaves the catalog " + name(from) + " - " + name(to));
      if (from == to) {
        deal.links.add(new DoorShuffle.Link(a, a, true));
        linked.add(from);
        continue;
      }
      Integer back = moved.get(to);
      if (back == null || back.intValue() != from)
        throw new DoorShuffle.InvalidRoute("One-way PC link " + name(from) + " - " + name(to));
      deal.links.add(new DoorShuffle.Link(a, b, true));
      linked.add(from);
      linked.add(to);
    }
    for (DoorShuffle.Link l : deal.links) if (l.changed) deal.swappedPairs++;

    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      int ka = key(p.roomA, p.areaA), kb = key(p.roomB, p.areaB);
      boolean la = linked.contains(ka), lb = linked.contains(kb);
      if (la && lb) continue;
      if (la || lb) {
        // Half-drawn vanilla pair: the untouched end stays on disc and keeps its vanilla
        // destination, which is now one-way toward the rewired partner.
        int from = la ? kb : ka, to = la ? ka : kb;
        deal.vanillaEdges.add(new DoorShuffle.VanillaEdge(sockets.get(from), sockets.get(to)));
        continue;
      }
      deal.links.add(new DoorShuffle.Link(sockets.get(ka), sockets.get(kb), false));
    }
    if (mirrorFrom >= 0)
      deal.mirrors.add(new DoorShuffle.Mirror(sockets.get(mirrorFrom), sockets.get(mirrorTo)));
    deal.successfulLinks = deal.links.size();
    deal.blockedDoors = deal.vanillaEdges.size();
    return deal;
  }

  /** CE4 gate: one call into the shared proof (DoorProof) used by both door planners. */
  static void validate(DoorShuffle.Deal deal) {
    if (deal == null || deal.links.isEmpty())
      throw new DoorShuffle.InvalidRoute("Empty door deal");
    DoorProof.validate(deal);
  }

  /** PC 183/184 export: BFS room list from r100 over the dealt connections, first discovery
   * order, skipping the Saddler arena r332. Empty when the target is unreachable; never a
   * previous path. */
  static List<Integer> segmentTo(DoorShuffle.Deal deal, int target) {
    if (deal == null || deal.links.isEmpty()) return java.util.Collections.emptyList();
    return deal.pathTo(target);
  }

  /** Every PC 182 segment target; an unreachable room keeps an empty list (182/184 never
   * hands a previous path to an unreachable target). */
  static Map<Integer, List<Integer>> exportSegments(DoorShuffle.Deal deal) {
    Map<Integer, List<Integer>> out = new LinkedHashMap<>();
    for (int target : segmentTargets()) out.put(target, segmentTo(deal, target));
    return out;
  }

  /** One PC Build B pipeline attempt (PC 174 -> 176) on the CE4 filtered US pool for the
   * active door generator, from one attempt seed and the launcher's Room target / Path limit.
   *
   * PC 360 option mapping: Room target 0 = Auto draws Next(3, N/2) with N = the eligible
   * main-path room count (DoorState.eligiblePathRoomCount), otherwise min(roomTarget, N);
   * Path limit 0 = Auto uses the PC default length/3 + 1, otherwise the given limit. The
   * branch cap is min(length, cap) and at least 1 (PC SetMaxStraightPaths). The anchor
   * permutation and the final gate run in DoorShuffle.generate. */
  static DoorShuffle.Deal attemptFiltered(long seed, int roomTarget, int pathLimit) {
    DoorState state = filteredState();
    int eligible = state.eligiblePathRoomCount();
    int length;
    if (roomTarget > 0) length = Math.min(roomTarget, eligible);
    else length = 3 + DoorShuffle.randBound(seed, 801, Math.max(1, eligible / 2 - 3));
    int branches;
    if (pathLimit > 0) branches = Math.min(length, pathLimit);
    else branches = Math.min(length, length / 3 + 1);
    branches = Math.max(1, branches);
    Random random = new Random(DoorShuffle.randBound(seed, 802, 100000000));
    DoorState.ShuffledOptions shuffled = new DoorState.ShuffledOptions(random);
    shuffled.enableKeyItemRequired = true;
    shuffled.mainPathLength = length;
    DoorState.ShuffledResult main = state.createShuffledPath(shuffled);
    DoorState.SecondaryOptions secondary = new DoorState.SecondaryOptions(random);
    secondary.enableKeyItemRequired = true;
    secondary.mainPathLength = length;
    secondary.maxStraightPaths = branches;
    DoorState.SecondaryResult branchResult = state.createSecondaryPaths(secondary);
    DoorShuffle.Deal deal = toDeal(state);
    deal.pathBudget = length;
    deal.eligibleRoomCount = main.eligibleRoomCount;
    deal.selectedRoomCount = main.pathRoomIds.size();
    deal.mandatorySegmentCount = branchResult.mandatory == null ? 0
        : branchResult.mandatory.completedBranches;
    deal.secondaryBranchCount = branchResult.branchesCompleted;
    deal.routePoolSize = branchResult.reservedDoorPoolSize;
    validate(deal);
    return deal;
  }

  /** One full PC pipeline attempt (174 -> 176) from a seed, converted and validated.
   * Harness helper for the raw US pool state; the active generator uses attemptFiltered. */
  static DoorShuffle.Deal attempt(long seed, int straightPaths) {
    DoorState state = poolState();
    Random random = new Random(seed);
    DoorState.ShuffledOptions shuffled = new DoorState.ShuffledOptions(random);
    shuffled.enableKeyItemRequired = true;
    shuffled.mainPathLength = -1;
    state.createShuffledPath(shuffled);
    DoorState.SecondaryOptions secondary = new DoorState.SecondaryOptions(random);
    secondary.enableKeyItemRequired = true;
    secondary.mainPathLength = -1;
    secondary.maxStraightPaths = straightPaths;
    state.createSecondaryPaths(secondary);
    DoorShuffle.Deal deal = toDeal(state);
    validate(deal);
    return deal;
  }
}
