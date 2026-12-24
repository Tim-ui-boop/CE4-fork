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

/** Route-generator stage 4: bridge between the PC Build B door state model (DoorState) and
 * the campaign Deal written to doors.txt.
 *
 * The PC pipeline (174/175/176) lives in DoorState; this class builds the US pool state,
 * converts a finished destination map into a Deal, runs the CE4 gate and exposes the PC
 * 182/183 route-segment export. It is not the active generator yet: DoorShuffle.generate
 * still runs the legacy Campaign planner. See port/docs/pc-route-generator-replacement.md.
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

  /** PC 182 export targets: the KeyItemRequiredSourceDoors rooms plus r112, r40e and r20e,
   * with r30d, r31b and r31c removed. Matches the 11 shipped PathSegments files. */
  static List<Integer> segmentTargets() {
    Set<Integer> targets = new LinkedHashSet<>();
    for (int[] row : DoorParity.KEY_LOCKED) targets.add(row[0]);
    targets.add(0x112);
    targets.add(0x40E);
    targets.add(0x20E);
    targets.remove(0x30D);
    targets.remove(0x31B);
    targets.remove(0x31C);
    return new ArrayList<>(targets);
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

  private static int key(int room, int area) { return room << 8 | (area & 0xFF); }

  private static String name(int key) {
    return String.format("r%03x:%d", key >> 8, key & 0xFF);
  }

  private static Map<Integer, DoorShuffle.Socket> sockets() {
    Map<Integer, DoorShuffle.Socket> out = new LinkedHashMap<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      out.put(key(p.roomA, p.areaA), new DoorShuffle.Socket(p.roomA, p.areaA, p.partToA,
          p.xToA, p.yToA, p.zToA, p.angToA));
      out.put(key(p.roomB, p.areaB), new DoorShuffle.Socket(p.roomB, p.areaB, p.partToB,
          p.xToB, p.yToB, p.zToB, p.angToB));
    }
    return out;
  }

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
    Set<Integer> linked = new HashSet<>();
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
    deal.successfulLinks = deal.links.size();
    deal.blockedDoors = deal.vanillaEdges.size();
    return deal;
  }

  /** PC link eligibility: path draw source-allowlisted -> destination-allowlisted, or the
   * 176 leftover cleanup pairing of two source-allowlisted doors. Reserved key doors are
   * legal (174/176 draw them); ignored source events and no-return sockets never are. */
  private static void checkLink(DoorShuffle.Socket a, DoorShuffle.Socket b) {
    if (DoorParity.ignoredSource(a.room, a.area) || DoorParity.ignoredSource(b.room, b.area))
      throw new DoorShuffle.InvalidRoute("Ignored source event " + a.key() + " - " + b.key());
    if (DoorParity.noReturn(a.room, a.area) || DoorParity.noReturn(b.room, b.area))
      throw new DoorShuffle.InvalidRoute("No-return socket " + a.key() + " - " + b.key());
    boolean srcA = DoorParity.pcCleanupSource(a.room, a.area);
    boolean srcB = DoorParity.pcCleanupSource(b.room, b.area);
    boolean dstA = DoorParity.pcDestination(a.room, a.area);
    boolean dstB = DoorParity.pcDestination(b.room, b.area);
    boolean path = (srcA && dstB) || (srcB && dstA);
    boolean cleanup = srcA && srcB;
    if (!path && !cleanup)
      throw new DoorShuffle.InvalidRoute("Not a PC door pair " + a.key() + " - " + b.key());
  }

  /** CE4 gate for a deal (stage 4 replacement for the legacy link check):
   * socket coverage, PC link eligibility, and the reachability proof the legacy campaign
   * already enforces - every room keeps its vanilla component, r100 reaches the graph, and
   * every key-locked door owner is reachable. Sets {@code deal.proven}. */
  static void validate(DoorShuffle.Deal deal) {
    if (deal == null || deal.links.isEmpty())
      throw new DoorShuffle.InvalidRoute("Empty door deal");
    Map<Integer, DoorShuffle.Socket> sockets = sockets();
    Set<DoorShuffle.Socket> ends = new HashSet<>();
    for (DoorShuffle.Link l : deal.links) {
      if (!ends.add(l.a) || !ends.add(l.b))
        throw new DoorShuffle.InvalidRoute("Duplicate destination");
    }
    for (DoorShuffle.VanillaEdge e : deal.vanillaEdges)
      if (!ends.add(e.from)) throw new DoorShuffle.InvalidRoute("Duplicate blocked destination");
    if (ends.size() != sockets.size() || deal.swappedPairs == 0 || deal.swappedPairs * 2 > 256)
      throw new DoorShuffle.InvalidRoute("Door table size");
    for (DoorShuffle.Link l : deal.links) if (l.changed) checkLink(l.a, l.b);

    List<DoorShuffle.Link> base = new ArrayList<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      base.add(new DoorShuffle.Link(sockets.get(key(p.roomA, p.areaA)),
          sockets.get(key(p.roomB, p.areaB)), false));
    }
    Map<Integer, Set<Integer>> old = DoorShuffle.buildAdj(base);
    Map<Integer, Set<Integer>> actual = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges);
    for (int[] t : DoorParity.TRANSITIONS) {
      DoorShuffle.addEdge(old, t[0], t[1]);
      DoorShuffle.addEdge(old, t[1], t[0]);
      DoorShuffle.addEdge(actual, t[0], t[1]);
    }
    Set<Integer> rooms = new HashSet<>();
    for (DoorShuffle.Socket s : sockets.values()) rooms.add(s.room);
    Set<Integer> checked = new HashSet<>();
    for (int room : rooms) {
      if (checked.contains(room)) continue;
      Set<Integer> component = DoorShuffle.reachableFrom(old, room);
      for (int member : component) {
        if (!component.equals(DoorShuffle.reachableFrom(actual, member)))
          throw new DoorShuffle.InvalidRoute("Lost room r" + Integer.toHexString(member));
      }
      checked.addAll(component);
    }
    Set<Integer> fromStart = DoorShuffle.reachableFrom(actual, 0x100);
    deal.totalRooms = rooms.size();
    deal.r100Reachable = fromStart.size();
    if (!DoorShuffle.keysReachableBeforeLockedDoors(fromStart))
      throw new DoorShuffle.InvalidRoute("Key inventory walk");
    deal.proven = true;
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

  /** One full PC pipeline attempt (174 -> 176) from a seed, converted and validated.
   * Not wired into DoorShuffle.generate; used by harnesses to measure the replacement. */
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
