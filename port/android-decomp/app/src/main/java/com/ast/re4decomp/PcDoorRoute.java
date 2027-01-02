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
  /** Stage-6 filtered-pool state: holds ignored-source, no-return, r332:0 and the r10e night
   * quarry socket, and sets {@code holdArenaTail} so r331/r332 stay out of 174/176 and are
   * attached last after the rest of the map is complete. */
  static DoorState filteredState() {
    return filteredState(true);
  }

  static DoorState filteredState(boolean holdArenaTail) {
    DoorState state = DoorState.fromCatalog(true);
    state.holdArenaTail = holdArenaTail;
    for (DoorState.Door door : state.doors()) {
      if (DoorParity.ignoredSource(door.room, door.area)
          || DoorParity.noReturn(door.room, door.area))
        holdPair(state, door.room, door.area);
    }
    holdPair(state, 0x332, 0);
    if (holdArenaTail) holdPair(state, 0x331, 0);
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

  /** Campaign rooms that carry a fixed progression item, puzzle, or story-event trigger
   * required by ItemShuffle. Because stage 6 dropped closeOrphans, 174/176 can leave a
   * single-door room (r307 Freezer, r308 Waste Card, r11f False Eye trigger) or an unpicked
   * corridor room unreachable; attachRequiredRooms links only those missing rooms via one
   * legal two-way door pair without imposing strong connectivity on the whole graph. */
  static final int[] REQUIRED_CAMPAIGN_ROOMS = {
    0x101, 0x104, 0x10F, 0x112, 0x118, 0x11D, 0x11E, 0x11F,
    0x201, 0x203, 0x208, 0x209, 0x20B, 0x20D, 0x20E, 0x211, 0x21A, 0x222, 0x223, 0x225,
    0x305, 0x306, 0x307, 0x308, 0x30C, 0x316, 0x31C, 0x327, 0x329
  };

  /** Ensure every campaign-required room (except the held r331/r332 arena tail) is reachable
   * from r100 via one legal two-way link if 174/176 left it disconnected. Does not enforce
   * strong connectivity or attach non-required orphan rooms. */
  static void attachRequiredRooms(DoorState state, Random random) {
    for (int targetId : REQUIRED_CAMPAIGN_ROOMS) {
      Set<Integer> reach = DoorState.reachableIn(state.dealtGraph(), 0x100);
      if (reach.contains(targetId)) continue;
      DoorState.Room room = state.room(targetId);
      if (room == null) continue;
      // Pick the first free legal entry socket on targetId, matching the donor filter.
      List<DoorState.Door> entries = new ArrayList<>();
      for (DoorState.Door d : room.available) {
        if (!DoorState.returnable(d) || DoorParity.ignoredSource(d.room, d.area)) continue;
        if (DoorParity.pcDestination(d.room, d.area, true)
            || DoorParity.pcCleanupSource(d.room, d.area, true)) {
          entries.add(d);
        }
      }
      if (entries.isEmpty()) continue;
      DoorState.Door chosenEntry = null;
      List<DoorState.Door> donors = new ArrayList<>();
      for (DoorState.Door entry : entries) {
        for (DoorState.Room other : state.rooms()) {
          if (!reach.contains(other.id) || other.id == targetId
              || other.id == 0x331 || other.id == 0x332) continue;
          for (DoorState.Door d : other.available) {
            if (DoorState.legalFilteredLink(d, entry)) donors.add(d);
          }
        }
        if (!donors.isEmpty()) {
          chosenEntry = entry;
          break;
        }
      }
      if (chosenEntry == null || donors.isEmpty()) continue;
      DoorState.Door donor = donors.get(random.nextInt(donors.size()));
      state.createTwoWayLink(donor, chosenEntry);
      state.markUsed(donor);
      state.markUsed(chosenEntry);
    }
  }

  /** Close leftover half-drawn VanillaEdge doors that are legal to self-link (and not blocked
   * or reserved for the r331/r332 tail). These untouched partner ends otherwise stay on disc as
   * accidental one-way teleports into whichever part of the shuffled map their old partner moved
   * to, collapsing a 52-68 room main path to ~12 hops. Keeps any edge whose removal would
   * disconnect a required room or reduce r100 reachability of any currently reachable room. */
  static void closeShortcutVanillaEdges(DoorState state, DoorShuffle.Socket[] landings) {
    int[] tDest = new int[DoorParity.TRANSITIONS.length];
    for (int i = 0; i < tDest.length; i++) {
      tDest[i] = landings != null && landings[i] != null ? landings[i].room : -1;
    }
    Set<Integer> baseline = DoorState.reachableIn(state.dealtGraph(tDest), 0x100);
    for (DoorState.Door d : new ArrayList<>(state.doors())) {
      if (d.room == 0x330 && d.area == 2) continue;
      if (d.room == 0x331 || d.room == 0x332) continue;
      DoorState.Door dst = state.destination(d);
      DoorState.Door vanilla = state.vanilla(d);
      if (dst == null || dst != vanilla || dst == d) continue;
      if (state.destination(dst) == d) continue; // intact two-way vanilla pair
      DoorState.Room owner = state.room(d.room);
      if (owner == null || owner.blocked.contains(d)) continue;
      if (!DoorState.legalFilteredLink(d, d)) continue;
      // Tentatively self-link; revert if it cuts off any room that was reachable before.
      state.createTwoWayLink(d, d);
      Set<Integer> after = DoorState.reachableIn(state.dealtGraph(tDest), 0x100);
      if (!after.containsAll(baseline)) {
        state.setOneWayDestination(d, vanilla);
        continue;
      }
      state.markUsed(d);
    }
  }

  /** Minimum shortest-path hop count from r100 to r332 when Auto room target is used.
   * Vanilla shortest chain is 31 rooms (30 hops); 24 keeps the ending deep in the route
   * while allowing room-shuffling variance without collapsing to 3-14 hops. */
  static final int AUTO_MIN_ARENA_HOPS = 24;

  /** Compute shortest directed hop distances from {@code start} in {@code adj}. */
  private static Map<Integer, Integer> distancesFrom(Map<Integer, Set<Integer>> adj, int start) {
    Map<Integer, Integer> dist = new LinkedHashMap<>();
    java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
    dist.put(start, 0);
    q.add(start);
    while (!q.isEmpty()) {
      int u = q.remove();
      int d = dist.get(u);
      Set<Integer> nbrs = adj.get(u);
      if (nbrs == null) continue;
      for (int v : nbrs) {
        if (!dist.containsKey(v)) {
          dist.put(v, d + 1);
          q.add(v);
        }
      }
    }
    return dist;
  }

  /** Pick a deterministic arrival Socket in {@code destRoom} from the catalog (preferring a
   * destination-allowlisted socket for that room). For r226/r22b (no catalog pairs), falls
   * back to their DoorAnchors vanilla arrival payload. */
  private static DoorShuffle.Socket arrivalSocketFor(int destRoom, Map<Integer, DoorShuffle.Socket> sockets,
      Random random) {
    List<DoorShuffle.Socket> preferred = new ArrayList<>();
    List<DoorShuffle.Socket> all = new ArrayList<>();
    for (DoorShuffle.Socket s : sockets.values()) {
      if (s.room != destRoom) continue;
      all.add(s);
      if (DoorParity.pcDestination(s.room, s.area, true)) preferred.add(s);
    }
    List<DoorShuffle.Socket> pool = preferred.isEmpty() ? all : preferred;
    if (!pool.isEmpty()) return pool.get(random.nextInt(pool.size()));
    for (DoorAnchors.Anchor a : DoorAnchors.ALL) {
      if (a.dstRoom == destRoom) {
        return new DoorShuffle.Socket(a.dstRoom, 0, a.dstPart, a.x, a.y, a.z, a.ang);
      }
    }
    return null;
  }

  /** Stage-6 route-driven landings for the 13 movable one-way transitions (all except
   * r30A <-> r316, which stay vanilla for now).
   *
   * Each transition picks a room that follows its source in the shuffled route — preferring a
   * room linked directly from the source (so the one-way transition stays coherent with the
   * room graph); r312's two exits (indices 13 and 14) pick distinct rooms; r226 and r22b
   * (no catalog pairs) pick a reachable route room from the deal. Every chosen room keeps
   * its own arrival point (never another anchor's coordinates), never lands on its own
   * source room, and never bypasses straight into the r331/r332 arena tail. */
  private static DoorShuffle.Socket[] assignTransitionLandings(DoorState state,
      Map<Integer, DoorShuffle.Socket> sockets, List<Integer> mainPath, Random random) {
    DoorShuffle.Socket[] landings = new DoorShuffle.Socket[DoorParity.TRANSITIONS.length];
    Map<Integer, Set<Integer>> baseAdj = state.dealtGraph();
    Set<Integer> fromStart = DoorState.reachableIn(baseAdj, 0x100);
    // Candidate pool of reachable non-arena rooms for transitions whose source has no
    // catalog links (r226, r22b) or needs a distinct second room (r312:1).
    List<Integer> routeCandidates = new ArrayList<>();
    for (int r : mainPath) {
      if (r == 0x100 || r == 0x331 || r == 0x332) continue;
      if (fromStart.contains(r) && !routeCandidates.contains(r)) routeCandidates.add(r);
    }
    for (int r : fromStart) {
      if (r == 0x100 || r == 0x331 || r == 0x332) continue;
      if (!routeCandidates.contains(r)) routeCandidates.add(r);
    }
    // Distance from r100 without r331/r332 to avoid creating a huge forward skip right into
    // late rooms from early transitions (e.g. r106/r108).
    Map<Integer, Integer> dist = distancesFrom(baseAdj, 0x100);
    Set<Integer> r312Used = new HashSet<>();
    for (int i = 0; i < DoorAnchors.ALL.length; i++) {
      if (DoorAnchors.fixedVanilla(i)) continue;
      DoorAnchors.Anchor a = DoorAnchors.ALL[i];
      int src = a.srcRoom;
      int srcDist = dist.containsKey(src) ? dist.get(src) : -1;
      List<Integer> choices = new ArrayList<>();
      // First prefer a room directly linked from src in the shuffled route (not r331/r332).
      DoorState.Room sr = state.room(src);
      if (sr != null) {
        for (DoorState.Door d : sr.used) {
          DoorState.Door dst = state.destination(d);
          if (dst == null || dst.room == src || dst.room == 0x331 || dst.room == 0x332) continue;
          if (src == 0x312 && r312Used.contains(dst.room)) continue;
          if (!choices.contains(dst.room)) choices.add(dst.room);
        }
      }
      // Next prefer a room right after src on the main path.
      if (choices.isEmpty()) {
        int idx = mainPath.indexOf(src);
        if (idx >= 0) {
          for (int k = idx + 1; k < Math.min(mainPath.size(), idx + 4); k++) {
            int r = mainPath.get(k);
            if (r == src || r == 0x331 || r == 0x332) continue;
            if (src == 0x312 && r312Used.contains(r)) continue;
            if (!choices.contains(r)) choices.add(r);
          }
        }
      }
      // Fallback (notably r226 and r22b, which have no catalog sockets, and r312's 2nd exit):
      // pick a reachable non-arena room whose distance does not bypass the ending chain.
      if (choices.isEmpty()) {
        for (int r : routeCandidates) {
          if (r == src || r == 0x331 || r == 0x332) continue;
          if (src == 0x312 && r312Used.contains(r)) continue;
          if (srcDist >= 0 && dist.containsKey(r) && dist.get(r) > srcDist + 6) continue;
          choices.add(r);
        }
      }
      if (choices.isEmpty()) {
        for (int r : routeCandidates) {
          if (r == src || r == 0x331 || r == 0x332) continue;
          if (src == 0x312 && r312Used.contains(r)) continue;
          choices.add(r);
        }
      }
      if (choices.isEmpty()) continue;
      int dstRoom = choices.get(random.nextInt(choices.size()));
      if (src == 0x312) r312Used.add(dstRoom);
      landings[i] = arrivalSocketFor(dstRoom, sockets, random);
    }
    return landings;
  }

  /** Stage-6 final attachment: attach r331:0 (and thus the vanilla r331:1 <-> r332:0 arena
   * pair) LAST, after 174, 175, 176 and the route-driven transitions are built.
   *
   * Picks an available legal donor socket on the room furthest from r100 (or at least
   * {@code minHops} away when possible) so Saddler's arena sits at the end of the map rather
   * than 3-14 rooms in. Re-opens r331:0 from its temporary hold before linking. */
  private static void attachArenaTailLast(DoorState state, DoorShuffle.Socket[] landings,
      int minHops, Random random) {
    DoorState.Door r331Entry = state.find(0x331, 0);
    DoorState.Door r330Exit = state.find(0x330, 2);
    if (r331Entry == null || r330Exit == null) return;
    // Release the temporary stage-6 hold on r331:0 <-> r330:2 so we can rewire it cleanly.
    DoorState.Room r331 = state.room(0x331);
    DoorState.Room r330 = state.room(0x330);
    if (r331 != null) {
      r331.blocked.remove(r331Entry);
      if (!r331.available.contains(r331Entry)) r331.available.add(r331Entry);
    }
    if (r330 != null) {
      r330.blocked.remove(r330Exit);
      if (!r330.available.contains(r330Exit)) r330.available.add(r330Exit);
    }
    int[] tDest = new int[DoorParity.TRANSITIONS.length];
    for (int i = 0; i < tDest.length; i++) {
      tDest[i] = landings != null && landings[i] != null ? landings[i].room : -1;
    }
    Map<Integer, Set<Integer>> adj = state.dealtGraph(tDest);
    // Exclude r331/r332 from donor distance computation.
    adj.remove(0x331);
    adj.remove(0x332);
    Map<Integer, Integer> dist = distancesFrom(adj, 0x100);
    List<DoorState.Door> far = new ArrayList<>();
    List<DoorState.Door> any = new ArrayList<>();
    int bestDist = -1;
    for (DoorState.Room room : state.rooms()) {
      if (room.id == 0x331 || room.id == 0x332 || room.id == 0x100) continue;
      Integer d = dist.get(room.id);
      if (d == null) continue;
      for (DoorState.Door door : room.available) {
        if (!DoorState.legalFilteredLink(door, r331Entry)) continue;
        any.add(door);
        if (d >= minHops) far.add(door);
        if (d > bestDist) bestDist = d;
      }
    }
    DoorState.Door donor = null;
    if (!far.isEmpty()) {
      // Pick among the deepest third of qualifying rooms for variety without putting Saddler early.
      far.sort((x, y) -> Integer.compare(dist.get(y.room), dist.get(x.room)));
      int top = Math.max(1, Math.min(far.size(), 6));
      donor = far.get(random.nextInt(top));
    } else if (!any.isEmpty()) {
      int cutoff = Math.max(0, bestDist - 2);
      List<DoorState.Door> deepest = new ArrayList<>();
      for (DoorState.Door door : any) {
        if (dist.get(door.room) >= cutoff) deepest.add(door);
      }
      donor = deepest.get(random.nextInt(deepest.size()));
    }
    if (donor == null) {
      // If no other donor socket remained free, keep the vanilla r330:2 <-> r331:0 link.
      state.markUsed(r331Entry);
      state.markUsed(r330Exit);
      return;
    }
    state.createTwoWayLink(donor, r331Entry);
    state.markUsed(donor);
    state.markUsed(r331Entry);
  }

  /** One stage-6 PC Build B pipeline attempt (PC 174 -> 176) on the CE4 filtered US pool
   * with r331/r332 held out and attached last, 13 route-driven one-way transitions (r30A <->
   * r316 stay vanilla), and the shared directed trap-check gate.
   *
   * PC 360 option mapping: Room target 0 = Auto targets a vanilla-scale long map (52..68
   * rooms, matching the 66-room vanilla story walk); explicit 7..25 uses min(roomTarget, N);
   * Path limit 0 = Auto uses the PC default length/3 + 1, otherwise min(length, cap). */
  static DoorShuffle.Deal attemptFiltered(long seed, int roomTarget, int pathLimit) {
    DoorState state = filteredState(true);
    int eligible = state.eligiblePathRoomCount();
    int length;
    if (roomTarget > 0) length = Math.min(roomTarget, eligible);
    else {
      int lo = Math.min(eligible, 52);
      int hi = Math.min(eligible, 68);
      length = lo + DoorShuffle.randBound(seed, 801, Math.max(1, hi - lo + 1));
    }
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
    // Ensure r307 (Freezer), r308 (Waste Card), r11f (False Eye trigger) and other campaign
    // rooms aren't stranded after dropping closeOrphans.
    attachRequiredRooms(state, new Random(DoorShuffle.randBound(seed, 803, 100000000)));
    Map<Integer, DoorShuffle.Socket> sockets = sockets();
    DoorShuffle.Socket[] landings = assignTransitionLandings(state, sockets, main.pathRoomIds,
        new Random(DoorShuffle.randBound(seed, 804, 100000000)));
    int minHops = roomTarget > 0 ? Math.max(6, Math.min(AUTO_MIN_ARENA_HOPS, roomTarget))
        : AUTO_MIN_ARENA_HOPS;
    attachArenaTailLast(state, landings, minHops,
        new Random(DoorShuffle.randBound(seed, 805, 100000000)));
    closeShortcutVanillaEdges(state, landings);
    DoorShuffle.Deal deal = toDeal(state);
    deal.transitionLandings = landings;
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

  /** Harness helper for the raw US pool state; the active generator uses attemptFiltered. */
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
