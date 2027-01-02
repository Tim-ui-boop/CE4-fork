package com.ast.re4decomp;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/** G4BE08 campaign planner. Build B room roles constrain each entrance and exit.
 * Graph checks cover the generated connections, not physical geometry or scripted jumps.
 */
final class DoorShuffle {
  static final class Options {
    boolean enabled = false;
    boolean sameStageOnly = false;
    int minimumRooms;
    int straightPaths;
  }

  /** One side of a bidirectional door: where it sits and how another door arrives AT it. */
  static final class Socket {
    final int room, area, arrPart;
    final float arrX, arrY, arrZ, arrAng;
    Socket(int room, int area, int arrPart, float arrX, float arrY, float arrZ, float arrAng) {
      this.room = room; this.area = area; this.arrPart = arrPart;
      this.arrX = arrX; this.arrY = arrY; this.arrZ = arrZ; this.arrAng = arrAng;
    }
    String key() { return room + ":" + area; }
  }

  static final class Link {
    final Socket a, b;
    final boolean changed;
    Link(Socket a, Socket b, boolean changed) {
      this.a = a; this.b = b; this.changed = changed;
    }
  }

  /** One direction of a vanilla door pair whose other end the planner rewired.
   * PC Build B marks that partner end blocked: it stays on disc, keeps its vanilla
   * destination, and is never written to doors.txt. */
  static final class VanillaEdge {
    final Socket from, to;
    VanillaEdge(Socket from, Socket to) { this.from = from; this.to = to; }
  }

  /** One extra row for a socket that shares its physical doorway with a linked socket: the
   * r10e quarry door (day socket r10e:0, night socket r10e:1). The row points at the same
   * destination as the linked socket and is followed one-way by the reachability graph; it
   * is not a second link end. */
  static final class Mirror {
    final Socket from, to;
    Mirror(Socket from, Socket to) { this.from = from; this.to = to; }
  }

  static final class Deal {
    final List<Link> links = new ArrayList<>();
    final List<VanillaEdge> vanillaEdges = new ArrayList<>();
    final List<Mirror> mirrors = new ArrayList<>();
    final List<String> roomSwaps = new ArrayList<>();
    /** CE4 filtered US pool deal (the stage-4 bridge sets this for its filtered state): the
     * DoorParity filtered rows apply (r112 and r10e draw as ordinary rooms and every US
     * socket of theirs is a legal link end). */
    boolean filteredPool;
    /** PC Build B pipeline deal (PcDoorRoute.toDeal): the fixed DoorParity.TRANSITIONS script
     * jumps and one-way door records (landing on transitionLandings[i] when non-null, else
     * vanilla) belong to the room graph used by beforeGate, beforePuzzle, pathTo, pathFrom
     * and canReachRewards. The legacy Campaign deal already wires every room through its own
     * links, so it keeps the plain link graph. */
    boolean pcRoute;
    /** Route-driven landings for DoorParity.TRANSITIONS (normal PC route only; null keeps
     * all 15 vanilla in Same-Stage Doors Only). Entry i holds the arrival Socket on the
     * destination room chosen for transition i; indices 10 and 11 (r30A <-> r316) stay null
     * (vanilla) for now. */
    Socket[] transitionLandings;
    /** Count of doors.txt rows emitted for route-driven transitions (at most 14: 11 door
     * records + r221 jump + r225 jump + r30B jump). */
    int transitionRowCount() {
      if (transitionLandings == null) return 0;
      int n = 0;
      for (int i = 0; i < transitionLandings.length; i++) {
        Socket landing = transitionLandings[i];
        if (landing == null || landing.room == DoorAnchors.ALL[i].dstRoom) continue;
        DoorAnchors.Anchor src = DoorAnchors.ALL[i];
        if (src.hasDoor()) n++;
        if (src.hasJump()) n++;
      }
      return n;
    }
    /** Fixed transition edges of a PC-route deal: one edge per DoorParity.TRANSITIONS row, to
     * its route-driven landing or vanilla destination. */
    private void addTransitions(Map<Integer, Set<Integer>> adj) {
      if (!pcRoute) return;
      for (int i = 0; i < DoorParity.TRANSITIONS.length; i++) {
        Socket landing = transitionLandings == null ? null : transitionLandings[i];
        int to = landing == null ? DoorParity.TRANSITIONS[i][1] : landing.room;
        addEdge(adj, DoorParity.TRANSITIONS[i][0], to);
      }
    }

    /** Directed v1 key-room rule (stage 6): rooms reachable from r100 with the locked
     * crossing closed, AND from which that locked crossing's room is still reachable before
     * opening it (so a key cannot sit behind a one-way drop that prevents returning to the
     * lock). On legacy same-stage deals the old gate-room guard applies instead. */
    private Set<Integer> filterReachableBeforeLock(Map<Integer, Set<Integer>> adj,
        Set<Integer> seen, Set<Integer> lockRooms) {
      if (!pcRoute) return seen;
      Map<Integer, Set<Integer>> reverse = new LinkedHashMap<>();
      for (Map.Entry<Integer, Set<Integer>> e : adj.entrySet()) {
        for (int to : e.getValue()) addEdge(reverse, to, e.getKey());
      }
      Set<Integer> canReturnToLock = new HashSet<>();
      for (int lockRoom : lockRooms) {
        if (seen.contains(lockRoom)) {
          canReturnToLock.addAll(reachableFrom(reverse, lockRoom));
        }
      }
      Set<Integer> allowed = new HashSet<>();
      for (int r : seen) {
        if (canReturnToLock.contains(r)) allowed.add(r);
      }
      return allowed;
    }

    // Keep both directions of the locked crossing closed during this search.
    Set<Integer> beforeGate(int room, int area) {
      List<Link> open = new ArrayList<>();
      List<VanillaEdge> edges = new ArrayList<>();
      List<Mirror> mirrorOpen = new ArrayList<>();
      Set<Integer> lockRooms = new HashSet<>();
      boolean found = false;
      for (Link link : links) {
        if ((link.a.room == room && link.a.area == area)
            || (link.b.room == room && link.b.area == area)) {
          found = true;
          lockRooms.add(link.a.room == room && link.a.area == area ? link.a.room : link.b.room);
        } else open.add(link);
      }
      for (VanillaEdge e : vanillaEdges) {
        if ((e.from.room == room && e.from.area == area)
            || (e.to.room == room && e.to.area == area)) {
          found = true;
          lockRooms.add(e.from.room == room && e.from.area == area ? e.from.room : e.to.room);
        } else edges.add(e);
      }
      for (Mirror m : mirrors) {
        if ((m.from.room == room && m.from.area == area)
            || (m.to.room == room && m.to.area == area)) {
          found = true;
          lockRooms.add(m.from.room == room && m.from.area == area ? m.from.room : m.to.room);
        } else mirrorOpen.add(m);
      }
      if (!found) return java.util.Collections.emptySet();
      Map<Integer, Set<Integer>> adj = buildDirected(open, edges, mirrorOpen);
      addTransitions(adj);
      Set<Integer> seen = reachableFrom(adj, 0x100);
      if (!pcRoute) {
        return seen.contains(room) ? seen : java.util.Collections.emptySet();
      }
      return filterReachableBeforeLock(adj, seen, lockRooms);
    }

    // Interior puzzles have no matching exit number. Stop expansion at the puzzle
    // room; do not infer that its far side is accessible from the entrance.
    Set<Integer> beforePuzzle(int room) {
      Map<Integer, Set<Integer>> adj = buildDirected(links, vanillaEdges, mirrors);
      addTransitions(adj);
      adj.remove(room);
      Set<Integer> seen = reachableFrom(adj, 0x100);
      if (!seen.contains(room)) return java.util.Collections.emptySet();
      if (!pcRoute) return seen;
      return filterReachableBeforeLock(adj, seen, java.util.Collections.singleton(room));
    }

    // Check the combined inventory, not each lock with all other keys assumed held.
    private static final List<Integer> CAMPAIGN_REWARDS = java.util.Arrays.asList(
        0x3B,0x3C,0x8B,0xA7,0xA3,0x6F,0x6E,0x7B,0x82,0x8D,0x83,0x74,
        0xA4,0xA5,0x69,0x3A,0x84,0xC3,0x1E,0x1F,0x85,0x86,0x87,0x8C,0x3D,
        0x1D,0x0F,0x39);

    boolean canCollect(Map<Integer, Integer> locations) {
      if (!locations.keySet().containsAll(CAMPAIGN_REWARDS)) return false;
      // Script-bound halves and Ashley's puzzle cannot be collected later as Leon.
      if (!Integer.valueOf(0x104).equals(locations.get(0xA4))
          || !Integer.valueOf(0x104).equals(locations.get(0xA5))
          || !Integer.valueOf(0x20B).equals(locations.get(0x69))
          || !Integer.valueOf(0x20B).equals(locations.get(0x3A))
          || !Integer.valueOf(0x20D).equals(locations.get(0x1D))
          || !Integer.valueOf(0x20E).equals(locations.get(0x0F))
          || !Integer.valueOf(0x20E).equals(locations.get(0x39))) return false;
      return canReachRewards(locations);
    }

    /** Lock-model fixpoint: which items of {@code locations} the player can collect from r100
     * and the final reachable room set. A door lock lives on the keyed socket's own room event
     * (e.g. r306:4, r101:25), so only the direction leaving that socket waits for its key; the
     * other end of the same physical link stays walkable (PC Build B rewires destinations, the
     * scripts' lock events never move). Vanilla partner directions and the r10e mirror are one
     * way; PC-route deals add the fixed transitions. */
    static final class Closure {
      final Set<Integer> held = new HashSet<>();
      final Set<Integer> seen = new HashSet<>();
      boolean complete;
    }

    Closure closure(Map<Integer, Integer> locations) {
      Closure out = new Closure();
      Set<Integer> held = out.held;
      // Track permanent unlocks separately: the encoder consumes 0x84 and
      // the waste door consumes 0x92, but both crossings remain open.
      if (locations.containsKey(0x92)) return out;
      boolean freezerOpen = false, encoded = false, wasteOpen = false;
      while (true) {
        Map<Integer, Set<Integer>> adj = new LinkedHashMap<>();
        for (Link link : links) {
          if (unlocked(link.a, held, freezerOpen, wasteOpen))
            addEdge(adj, link.a.room, link.b.room);
          if (unlocked(link.b, held, freezerOpen, wasteOpen))
            addEdge(adj, link.b.room, link.a.room);
        }
        for (VanillaEdge e : vanillaEdges) {
          if (unlocked(e.from, held, freezerOpen, wasteOpen))
            addEdge(adj, e.from.room, e.to.room);
        }
        for (Mirror m : mirrors) {
          if (unlocked(m.from, held, freezerOpen, wasteOpen))
            addEdge(adj, m.from.room, m.to.room);
        }
        addTransitions(adj);
        Set<Integer> seen = reachableFrom(adj, 0x100);
        seen.add(0x100);
        out.seen.clear();
        out.seen.addAll(seen);
        int previous = held.size();
        for (Map.Entry<Integer, Integer> key : locations.entrySet()) {
          if (seen.contains(key.getValue())) held.add(key.getKey());
        }
        if (!freezerOpen && seen.contains(0x306) && held.contains(0x84)) {
          freezerOpen = true;
          continue;
        }
        if (freezerOpen && !encoded && seen.contains(0x308)) {
          encoded = true;
          continue;
        }
        if (encoded && !wasteOpen && seen.contains(0x306)) {
          wasteOpen = true;
          continue;
        }
        if (held.size() == locations.size()) {
          if (locations.containsKey(0x84) && (!wasteOpen || !seen.contains(0x30B))) return out;
          // Walk again with the final pickup. Never bypass other locks.
          if (previous < held.size()) continue;
          if (!locations.containsKey(0x74) || (seen.contains(0x327) && seen.contains(0x329)))
            out.complete = true;
          return out;
        }
        if (previous == held.size()) return out;
      }
    }

    boolean canReachRewards(Map<Integer, Integer> locations) {
      return closure(locations).complete;
    }

    private boolean unlocked(Socket end, Set<Integer> held, boolean freezerOpen, boolean wasteOpen) {
      switch ((end.room << 8) | end.area) {
        case 0x30604: return freezerOpen;
        case 0x30605: return wasteOpen;
        case 0x32701: return held.contains(0x74);
        case 0x31C00: return held.contains(0x85) && held.contains(0x86) && held.contains(0x87);
        case 0x10119: return held.contains(0x3B);
        case 0x11804: return held.contains(0x3C);
        case 0x11E01: return held.contains(0x8B);
        case 0x20301: return held.contains(0xA7);
        case 0x21100: return held.contains(0x6E) && held.contains(0x6F);
        default: return true;
      }
    }

    // Build B 183/184: use final connections only, keeping first discovery order.
    List<Integer> pathTo(int target) {
      return pathFrom(0x100, target, 0x332);
    }

    // Shortest room path between two rooms, skipping one room (the Saddler arena for
    // pathTo, the shooting-range shortcut for the mine approach).
    List<Integer> pathFrom(int start, int target, int avoid) {
      Map<Integer, List<Integer>> exits = new LinkedHashMap<>();
      for (Link l : links) {
        exits.computeIfAbsent(l.a.room, k -> new ArrayList<>()).add(l.b.room);
        exits.computeIfAbsent(l.b.room, k -> new ArrayList<>()).add(l.a.room);
      }
      for (VanillaEdge e : vanillaEdges) {
        exits.computeIfAbsent(e.from.room, k -> new ArrayList<>()).add(e.to.room);
      }
      for (Mirror m : mirrors) {
        exits.computeIfAbsent(m.from.room, k -> new ArrayList<>()).add(m.to.room);
      }
      if (pcRoute) {
        for (int i = 0; i < DoorParity.TRANSITIONS.length; i++) {
          Socket landing = transitionLandings == null ? null : transitionLandings[i];
          int to = landing == null ? DoorParity.TRANSITIONS[i][1] : landing.room;
          exits.computeIfAbsent(DoorParity.TRANSITIONS[i][0], k -> new ArrayList<>()).add(to);
        }
      }
      Map<Integer, Integer> previous = new HashMap<>();
      Queue<Integer> queue = new ArrayDeque<>();
      previous.put(start, null);
      queue.add(start);
      while (!queue.isEmpty()) {
        int here = queue.remove();
        if (here == target) {
          List<Integer> path = new ArrayList<>();
          for (Integer r = here; r != null; r = previous.get(r)) path.add(r);
          java.util.Collections.reverse(path);
          return path;
        }
        if (!exits.containsKey(here)) continue;
        for (int next : exits.get(here)) {
          if (next == avoid || previous.containsKey(next)) continue;
          previous.put(next, here);
          queue.add(next);
        }
      }
      return java.util.Collections.emptyList();
    }

    boolean hasMandatorySegments() {
      return visitsInOrder(pathTo(0x11F), 0x100, 0x101, 0x118, 0x112, 0x10F, 0x11F)
          && visitsInOrder(pathTo(0x203), 0x200, 0x202, 0x207, 0x203);
    }

    private static boolean visitsInOrder(List<Integer> path, int... stops) {
      int next = 0;
      for (int room : path) {
        if (room == stops[next] && ++next == stops.length) return true;
      }
      return false;
    }

    String failure;
    int routePoolSize;
    int pathBudget;
    final List<Integer> mandatoryRooms = new ArrayList<>();
    int eligibleRoomCount;
    int selectedRoomCount;
    int successfulLinks;
    int refusedLinks;
    int mandatorySegmentCount;
    int secondaryBranchCount;
    final List<Integer> mainCorridors = new ArrayList<>();
    final List<Integer> castlePath = new ArrayList<>();
    final List<Integer> islandPath = new ArrayList<>();
    final List<Integer> villagePath = new ArrayList<>();
    int swappedPairs;
    int blockedDoors;
    int totalRooms;
    int r100Reachable;
    boolean proven;
  }

  // Vetted against the PC Build B door pool (.harness/analysis/door_pool_vet.py): a room is
  // eligible only when the PC category/restriction gate would load it, every door is a mutual
  // pair present in DoorCatalog, the room has no key door and no script uses, its PC event types
  // are ones the already-shipped rooms contain, and it is not a key-item destination room.
  //
  // Rooms a full-game CE4 door shuffle must never permute.
  // Locked doors recovered from the room scripts and cross-checked against PC Build B
  // KeyItemRequiredSourceDoors: room -> the door areas that wait for a key item.
  // A relocated key must always be picked up before this room is entered.
  static final int[][] KEYED_DOOR_ROOMS = {
    {0x101, 25}, {0x104, 0}, {0x118, 4}, {0x11E, 1},
    {0x201, 33}, {0x203, 1}, {0x20D, 16}, {0x211, 0},
    {0x306, 4}, {0x306, 5}, {0x31C, 0},
  };

  // Connectivity only. ItemShuffle separately closes the relevant crossing for each key.
  static boolean keysReachableBeforeLockedDoors(Set<Integer> roomsReached) {
    for (int[] entry : KEYED_DOOR_ROOMS) {
      if (!roomsReached.contains(entry[0])) return false;
    }
    return true;
  }

  // Verified 2-door open RegularRooms (tot_doors==2, 0 keys, 0 uses, 0 cross-room SCF flags/cutscene traps).
  private static final int[] SAFE_DEG2_ROOMS = {
    0x103, 0x107, 0x10A, 0x20F, 0x30E,
    // PC pool RegularRooms / TwoDoorOneWayRooms, vetted 2026-12-18.
    0x213, 0x301, 0x30B, 0x311, 0x31B,
    // Unlocked once DoorCatalog gained its missing sockets from the PC templates.
    0x11A, 0x325,
  };

  // Verified 3-door open RegularRoom hubs (tot_doors==3, 0 keys, 0 uses, 0 script jumps/door-funcs/room_id_prev).
  private static final int[] SAFE_DEG3_ROOMS = {
    0x109, 0x119, 0x20C, 0x31D,
    // PC pool TwoDoorOneWayRooms (r11c), vetted 2026-12-18.
    0x11C,
    // Unlocked once DoorCatalog gained its missing sockets from the PC templates.
    0x20A, 0x30D,
  };

  static File doorsFile(File dataRoot) {
    return new File(new File(dataRoot, "randomizer"), "doors.txt");
  }

  private static long mix(long x) {
    x ^= x >>> 33;
    x *= 0xFF51AFD7ED558CCDL;
    x ^= x >>> 33;
    x *= 0xC4CEB9FE1A85EC53L;
    x ^= x >>> 33;
    return x;
  }

  static int randBound(long seed, int salt, int bound) {
    return (int) Math.floorMod(mix(seed * 0x9E3779B1L + salt * 0x85EBCA6BL), bound);
  }

  static Map<Integer, Set<Integer>> buildAdj(List<Link> links) {
    Map<Integer, Set<Integer>> adj = new HashMap<>();
    for (Link l : links) {
      Set<Integer> sa = adj.get(l.a.room);
      if (sa == null) { sa = new HashSet<>(); adj.put(l.a.room, sa); }
      sa.add(l.b.room);
      Set<Integer> sb = adj.get(l.b.room);
      if (sb == null) { sb = new HashSet<>(); adj.put(l.b.room, sb); }
      sb.add(l.a.room);
    }
    return adj;
  }

  static void addEdge(Map<Integer, Set<Integer>> adj, int from, int to) {
    Set<Integer> s = adj.get(from);
    if (s == null) { s = new HashSet<>(); adj.put(from, s); }
    s.add(to);
    if (!adj.containsKey(to)) adj.put(to, new HashSet<Integer>());
  }

  /** Reciprocal links plus PC-style blocked vanilla directions (one way only). */
  static Map<Integer, Set<Integer>> buildDirected(List<Link> links,
      List<VanillaEdge> edges) {
    return buildDirected(links, edges, java.util.Collections.<Mirror>emptyList());
  }

  /** As above plus the shared-doorway mirror rows (r10e quarry door, one way only). */
  static Map<Integer, Set<Integer>> buildDirected(List<Link> links,
      List<VanillaEdge> edges, List<Mirror> mirrors) {
    Map<Integer, Set<Integer>> adj = buildAdj(links);
    for (VanillaEdge e : edges) {
      Set<Integer> s = adj.get(e.from.room);
      if (s == null) { s = new HashSet<>(); adj.put(e.from.room, s); }
      s.add(e.to.room);
      if (!adj.containsKey(e.to.room)) adj.put(e.to.room, new HashSet<Integer>());
    }
    for (Mirror m : mirrors) {
      Set<Integer> s = adj.get(m.from.room);
      if (s == null) { s = new HashSet<>(); adj.put(m.from.room, s); }
      s.add(m.to.room);
      if (!adj.containsKey(m.to.room)) adj.put(m.to.room, new HashSet<Integer>());
    }
    return adj;
  }

  static Set<Integer> reachableFrom(Map<Integer, Set<Integer>> adj, int start) {
    Set<Integer> seen = new HashSet<>();
    if (!adj.containsKey(start)) return seen;
    Queue<Integer> q = new ArrayDeque<>();
    seen.add(start);
    q.add(start);
    while (!q.isEmpty()) {
      int u = q.poll();
      Set<Integer> nbrs = adj.get(u);
      if (nbrs == null) continue;
      for (int v : nbrs) {
        if (seen.add(v)) q.add(v);
      }
    }
    return seen;
  }

  private static int componentCount(Map<Integer, Set<Integer>> adj, Set<Integer> allRooms) {
    Set<Integer> visited = new HashSet<>();
    int comps = 0;
    for (int r : allRooms) {
      if (visited.contains(r)) continue;
      comps++;
      visited.addAll(reachableFrom(adj, r));
    }
    return comps;
  }

  /* PC 148/165: a room owns entrances and exits, not interchangeable room IDs.
   * These are US area numbers. Only mapped, reciprocal ports may enter a deal.
   * An omitted port (sequence, map transition or ambiguous return) stays on disc. */
  private enum Role { REGULAR, DIRECTIONAL, SECONDARY, SINGLE, STORY }

  private static final class Room {
    final int id;
    final Role role;
    final int[] in, out;
    Room(int id, Role role, int[] in, int[] out) {
      this.id = id;
      this.role = role;
      this.in = in;
      this.out = out;
    }
  }

  private enum Phase { MAIN, REQUIRED, BRANCH, RETURN }

  private static final class Segment {
    final Socket source, destination;
    final Phase phase;
    final List<Room> rooms = new ArrayList<>();
    Segment(Phase phase, Socket source, Socket destination) {
      this.phase = phase;
      this.source = source;
      this.destination = destination;
    }
  }

  static final class InvalidRoute extends RuntimeException {
    private static final long serialVersionUID = 1L;
    InvalidRoute(String message) { super(message); }
  }

  /** Build the route before materializing any door overrides. The catalog provides
   * landing points and unchanged story pairs, never the starting shuffled graph. */
  private static final class Campaign {
    final Deal deal = new Deal();
    final Map<Integer, Socket> ports = new LinkedHashMap<>();
    final Map<Socket, Socket> original = new LinkedHashMap<>();
    final Map<Integer, Room> roles = new LinkedHashMap<>();
    final Set<Socket> used = new HashSet<>();
    final Set<Integer> selected = new LinkedHashSet<>();
    final List<Room> candidates = new ArrayList<>();
    final List<Segment> segments = new ArrayList<>();
    final java.util.Random random;
    final java.util.Random entranceRoll;
    final java.util.Random anchorRoll;
    final boolean local;
    final int requestedPaths;

    Campaign(long seed, Options o) {
      local = o.sameStageOnly;
      random = new java.util.Random(randBound(seed, 802, 100000000));
      entranceRoll = new java.util.Random(randBound(seed, 803, 100000000));
      anchorRoll = new java.util.Random(randBound(seed, 804, 100000000));
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        Socket a = new Socket(p.roomA,p.areaA,p.partToA,p.xToA,p.yToA,p.zToA,p.angToA);
        Socket b = new Socket(p.roomB,p.areaB,p.partToB,p.xToB,p.yToB,p.zToB,p.angToB);
        register(a,b);
        register(b,a);
      }
      // Build B door roles come from DoorParity (PC restriction tables in US areas).
      // The drawable corridor pool keeps the PC draw order because the draw index
      // depends on it. Do not infer an entrance from the order of a catalog pair.
      for (int id : DoorParity.DRAWN_REGULAR) candidates.add(tableRoom(id));
      for (int id : DoorParity.DRAWN_DIRECTIONAL) {
        Room r = tableRoom(id);
        // Same-stage mode leaves the truck block vanilla: r30d and r311 are stage-3
        // rooms whose companion r312 would lose its only entrance, and r312 has no
        // same-stage side source (see the single-door terminus pool below).
        if (o.sameStageOnly && (id == 0x30D || id == 0x311)) continue;
        candidates.add(r);
      }
      for (int id : DoorParity.DRAWN_SECONDARY) candidates.add(tableRoom(id));
      deal.routePoolSize = candidates.size();
      for (int id : DoorParity.ROLE_ORDER) tableRoom(id);
      // Count unique campaign roles before adding fixed US-only seams.
      deal.eligibleRoomCount = roles.size();
      // US-only seam endpoints. These aren't PC candidates. No script is
      // replaced: the adapter supplies exactly the reviewed door at each seam.
      for (int id : DoorParity.SEAM_ROOMS) tableRoom(id);
      int rolled = 3 + randBound(seed,801,deal.eligibleRoomCount / 2 - 3);
      deal.pathBudget = o.minimumRooms > 0 ? Math.min(o.minimumRooms,deal.eligibleRoomCount) : rolled;
      // The UI limit counts the main route; Build B's configured path count also reserves
      // one path for the main route before its endpoint cap is applied.
      requestedPaths = Math.min(deal.pathBudget,
          o.straightPaths > 0 ? o.straightPaths : deal.pathBudget / 3 + 1);
    }

    private static int key(int room, int area) { return room << 8 | area; }

    void register(Socket a, Socket b) {
      if (a.room == b.room || ports.put(key(a.room,a.area),a) != null)
        throw new InvalidRoute("Duplicate or self-linked return " + a.key());
      original.put(a,b);
    }

    Room define(int id, Role role, int[] in, int[] out) {
      Room r = new Room(id,role,in,out);
      if (roles.put(id,r) != null) throw new InvalidRoute("Conflicting room category r" + Integer.toHexString(id));
      return r;
    }
    Room regular(int id,int... areas) { return define(id,Role.REGULAR,areas,areas); }
    Room forward(int id,int in,int... out) { return define(id,Role.DIRECTIONAL,new int[]{in},out); }
    void secondary(int id,int in,int... out) { define(id,Role.SECONDARY,new int[]{in},out); }
    void single(int id,int area) { define(id,Role.SINGLE,new int[]{area},new int[]{area}); }
    void story(int id,int... areas) { define(id,Role.STORY,areas,areas); }

    // Define a room's eligible door areas straight from the PC restriction tables.
    Room tableRoom(int id) {
      int[] in = DoorParity.inAreas(id), out = DoorParity.outAreas(id);
      if (in.length == 0 && out.length == 0)
        throw new InvalidRoute("Missing door parity row r" + Integer.toHexString(id));
      if (DoorParity.isSingle(id)) return define(id, Role.SINGLE, in, out);
      if (DoorParity.isRegular(id)) return define(id, Role.REGULAR, in, out);
      if (DoorParity.isSecondary(id)) return define(id, Role.SECONDARY, in, out);
      return define(id, Role.DIRECTIONAL, in, out);
    }

    Socket claim(Socket s) {
      if (s == null || !used.add(s)) throw new InvalidRoute("Missing or reused endpoint");
      selected.add(s.room);
      return s;
    }

    // Locked crossings can be explicitly reserved for required branches. They
    // never enter random exit selection. Empty lists never mean unrestricted.
    Socket fixed(int id, int area) {
      Room r = roles.get(id);
      if (r != null) {
        for (int n : r.in) if (area==n) return claim(ports.get(key(id,n)));
        for (int n : r.out) if (area==n) return claim(ports.get(key(id,n)));
      }
      throw new InvalidRoute("Unmapped event " + id + ":" + area);
    }

    Socket pick(Room r, boolean incoming, Socket exclude) {
      return pick(r,incoming,exclude,random);
    }

    // Junction orientation should not reshuffle the later corridor and branch draws.
    Socket pick(Room r, boolean incoming, Socket exclude, java.util.Random roll) {
      List<Socket> allowed = new ArrayList<>();
      for (int area : incoming ? r.in : r.out) {
        if (!eligible(r,area,incoming)) continue;
        Socket s = ports.get(key(r.id,area));
        if (s != exclude && !used.contains(s)) allowed.add(s);
      }
      if (allowed.isEmpty()) throw new InvalidRoute("No eligible door for " + r.id);
      return claim(allowed.get(roll.nextInt(allowed.size())));
    }

    Segment plan(Phase phase, Socket a, Socket b) {
      Segment leg = new Segment(phase,a,b);
      segments.add(leg);
      return leg;
    }
    Segment plan(Phase phase, int a, int ax, int b, int bx) {
      return plan(phase,fixed(a,ax),fixed(b,bx));
    }

    // PC SelectEligibleDoor: only an eligible source event may leave a room and only an
    // eligible destination event may take an arrival. Unlisted US seam rooms stay open.
    boolean eligible(Room r, int area, boolean incoming) {
      if (ports.get(key(r.id,area)) == null) return false;
      return incoming ? DoorParity.pcDestination(r.id,area) : DoorParity.pcSource(r.id,area);
    }

    // Main, mandatory, side and cleanup draws share the same live socket check.
    // Never allocate a body that cannot supply both ends of a through route.
    boolean canJoin(Segment leg, Room room, boolean reversibleOnly) {
      if (room.id == leg.source.room || room.id == leg.destination.room) return false;
      if (local && ((room.id >> 8) != (leg.source.room >> 8)
          || (room.id >> 8) != (leg.destination.room >> 8))) return false;
      if (reversibleOnly && room.role != Role.REGULAR) return false;
      for (int in : room.in) {
        if (!eligible(room,in,true)) continue;
        Socket entry = ports.get(key(room.id,in));
        if (used.contains(entry)) continue;
        for (int out : room.out) {
          if (!eligible(room,out,false)) continue;
          Socket exit = ports.get(key(room.id,out));
          if (exit != entry && !used.contains(exit)) return true;
        }
      }
      return false;
    }

    boolean add(Segment leg, boolean reversibleOnly) {
      List<Room> choices = new ArrayList<>();
      for (Room r : candidates) if (canJoin(leg,r,reversibleOnly)) choices.add(r);
      if (choices.isEmpty()) return false;
      Room r = choices.get(random.nextInt(choices.size()));
      leg.rooms.add(r);
      candidates.remove(r);
      return true;
    }

    boolean extend(List<Segment> pool, Set<Segment> reversible) {
      List<Segment> eligible = new ArrayList<>();
      for (Segment leg : pool) {
        for (Room r : candidates) {
          if (canJoin(leg,r,reversible.contains(leg))) {
            eligible.add(leg);
            break;
          }
        }
      }
      if (eligible.isEmpty()) return false;
      Segment chosen = eligible.get(random.nextInt(eligible.size()));
      return add(chosen,reversible.contains(chosen));
    }

    void link(Socket a, Socket b) {
      boolean changed = original.get(a) != b;
      if (a.room == b.room || (changed && local && (a.room >> 8) != (b.room >> 8)))
        throw new InvalidRoute("Illegal crossing: " + a.key() + " to " + b.key());
      deal.links.add(new Link(a,b,changed));
      if (changed) deal.swappedPairs++;
      deal.successfulLinks++;
    }

    void emit(Segment leg) {
      Socket last = leg.source;
      for (Room r : leg.rooms) {
        Socket entry = pick(r,true,null);
        Socket exit = pick(r,false,entry);
        link(last,entry);
        last = exit;
      }
      link(last,leg.destination);
      if (leg.phase == Phase.REQUIRED) deal.mandatorySegmentCount++;
    }

    Segment drawEnd(Phase phase, Socket source, List<Room> pool) {
      List<Room> eligible = new ArrayList<>();
      for (Room r : pool) {
        if (local && (source.room >> 8) != (r.id >> 8)) continue;
        if (r.role != Role.SINGLE || r.id == source.room) continue;
        Socket target = ports.get(key(r.id,r.in[0]));
        if (target != null && !used.contains(target)) eligible.add(r);
      }
      if (eligible.isEmpty()) throw new InvalidRoute("No compatible side destination");
      Room end = eligible.get(entranceRoll.nextInt(eligible.size()));
      pool.remove(end);
      return plan(phase,source,pick(end,true,null,entranceRoll));
    }

    void build() {
      // 174. The first house and both sides of the insignia crossing are
      // anchors. Choose rooms along the spine instead of editing existing links.
      Segment opening = plan(Phase.MAIN,0x100,0,0x101,0);
      // The r215:02 pit drop lands in r229 whose only door leads to the Verdugo
      // arena (r221). Keep that sewer pair vanilla; PC Build B can shuffle r229
      // only because its own r215 template differs. See
      // port/docs/pc-build-b-scripted-transitions.md.
      link(fixed(0x229,2), fixed(0x221,0));
      // Only reviewed single-door rooms (PC SingleDoorRooms). Keep the Valley halves and
      // Grail trials separate. Three termini outside same-stage mode (r106, r10D, r20E);
      // same-stage keeps the two stage-1 termini and sources because r20E is stage 2.
      List<Room> endsPool = new ArrayList<>(java.util.Arrays.asList(
          roles.get(0x106),roles.get(0x10D)));
      // Build B 176: draw a remaining source, then a compatible single-door room.
      // Keep the pre-lock branch distinct from the two return paths.
      List<Socket> sideSources = new ArrayList<>(java.util.Arrays.asList(
          fixed(0x101,2), fixed(0x11B,2)));
      if (!local) {
        endsPool.add(roles.get(0x20E));
        sideSources.add(fixed(0x11D,1));
        // r312 (PC SingleDoorRooms) is the small island merchant room behind r30d:28.
        // Drawing the truck-block corridor r30d moves that entrance, so the room has to
        // stay in the terminus pool the way PC keeps it. Its free PC source is r219:0,
        // the Grail room's return door (r201:33 is a reserved key door that stays
        // vanilla); r305:1 is the island approach door and r30A/r30B are not free, so
        // there is no same-stage source and local mode keeps the block vanilla.
        endsPool.add(roles.get(0x312));
        sideSources.add(fixed(0x219,0));
      }
      Map<Integer,Segment> branches = new HashMap<>();
      while (!sideSources.isEmpty()) {
        Socket source = sideSources.remove(entranceRoll.nextInt(sideSources.size()));
        Phase phase = source.room == 0x101 ? Phase.BRANCH : Phase.RETURN;
        branches.put(source.room,drawEnd(phase,source,endsPool));
      }
      if (!endsPool.isEmpty()) throw new InvalidRoute("Unpaired side destination");
      Segment village = branches.get(0x101);
      Segment dockExit = branches.get(0x11B);
      Segment approach = plan(Phase.MAIN,0x102,1,0x108,3);
      boolean reverse = random.nextBoolean();
      int near = reverse ? 0x119 : 0x109, far = reverse ? 0x109 : 0x119;
      // The original boat pair remains outside the draw. Both regular land
      // events compete for the main path; only the unused one can start a side trip.
      Room nearLand = new Room(near,Role.REGULAR,new int[]{0,1},new int[]{0,1});
      Room farLand = new Room(far,Role.REGULAR,new int[]{0,1},new int[]{0,1});
      Segment preLake = plan(Phase.MAIN,fixed(0x108,1),pick(nearLand,true,null));
      // PC arrival event in r118 is 3 and its sources are 1 and 4: the lake exit
      // enters at r118:3 and the church link leaves through r118:1.
      Segment lakeExit = plan(Phase.MAIN,pick(farLand,false,null),fixed(0x118,3));
      // Keep both central lake connections; changing them would redirect
      // the boat or change the part selected by the arrival at r10e.
      Segment church = plan(Phase.REQUIRED,0x118,1,0x112,1);
      boolean fork = random.nextBoolean();
      plan(Phase.REQUIRED,0x11C,1,fork ? 0x11E : 0x11D,0);
      plan(Phase.REQUIRED,0x11C,2,fork ? 0x11D : 0x11E,0);
      // 175. Keep locked sources and Ashley's chapter transitions distinct
      // from regular doors. Empty segments connect directly, never to a wildcard.
      // Keep the square lock at area 25. r101:1 and r105:1 are not both PC-eligible
      // events (r101 sources are 2 and 25), so their vanilla pair stays on disc.
      // r111 is the storm-village bridge: its PC source r111:2 links to the r113
      // destination event 0, and r111:25 <-> r112:0 stays vanilla (r112 is a single door).
      Segment farm = plan(Phase.REQUIRED,0x111,2,0x113,0);
      Segment valley = plan(Phase.REQUIRED,0x105,0,0x104,0);
      Segment gate = plan(Phase.REQUIRED,fixed(0x202,1),pick(roles.get(0x207),true,null,entranceRoll));
      Segment innerGate = plan(Phase.REQUIRED,pick(roles.get(0x207),false,null,entranceRoll),fixed(0x203,0));
      // PC r211: destination event 1, source events 2, 3 and 11 (0 is reserved).
      Segment grails = plan(Phase.REQUIRED,0x219,1,0x211,1);
      List<Room> trialPool = new ArrayList<>(java.util.Arrays.asList(roles.get(0x212),roles.get(0x216)));
      if (random.nextBoolean()) java.util.Collections.reverse(trialPool);
      Segment leftTrial = drawEnd(Phase.RETURN,fixed(0x211,2),trialPool);
      Segment rightTrial = drawEnd(Phase.RETURN,fixed(0x211,3),trialPool);
      Segment mine = plan(Phase.REQUIRED,0x223,15,0x224,0);
      Segment card = plan(Phase.REQUIRED,0x326,1,0x327,0);
      // Extend only the exit beyond the emergency lock. Preserve the paired
      // doors to r330 and the scripted mine-cart and escape jumps.
      Segment recovery = plan(Phase.REQUIRED,0x327,1,0x329,0);
      Segment coast = plan(Phase.REQUIRED,fixed(0x300,0),pick(roles.get(0x303),true,null,entranceRoll));

      // PC reserves r211:0 (KeyItemRequiredSourceDoors): keep its vanilla pair with
      // r213:0 untouched and start the passage at r213's eligible source r213:1.
      link(fixed(0x211,0),fixed(0x213,0));
      Segment passage = plan(Phase.REQUIRED,0x213,1,0x214,3);
      Segment lower = plan(Phase.REQUIRED,0x214,1,0x215,0);
      // Preserve the locked r306:5 crossing. Only extend the far side of waste disposal.
      Segment disposal = plan(Phase.REQUIRED,0x30B,1,0x30C,0);
      Segment storage = plan(Phase.REQUIRED,0x30C,1,0x309,0);
      // Leave the crest-controlled r31c:0 to r320:0 crossing intact.
      Segment bridge = plan(Phase.REQUIRED,0x320,1,0x321,0);
      Segment approachCard = plan(Phase.REQUIRED,0x321,1,0x326,0);
      // PC pools r31c:1 as an arrival while r31c:0 stays the crest-locked exit to
      // r320. Link r305:0 (a PC source on the same stage) to it: the endgame chain
      // then has a second two-way attachment and r31d can join the corridor pool.
      Segment crest = plan(Phase.REQUIRED,fixed(0x305,0),fixed(0x31C,1));
      // r31a/r31b are outside the PC pool. Pin their vanilla pairs (and r31d:4 with
      // r31b:1) so no segment can claim the wing.
      link(fixed(0x31A,1),fixed(0x31B,0));
      link(fixed(0x31B,1),fixed(0x31D,4));
      // 176. Claim side entrances before allocating corridors. Do not enqueue
      // the r205 pendulum returns: r204 uses the previous room and arrival part.
      Segment gallery = plan(Phase.BRANCH,0x204,4,0x209,1);
      // Preserve the Castle Gate Key check at r203:1 and the locked r201:25 shortcut.
      Segment hall = plan(Phase.RETURN,0x203,1,0x201,6);
      Segment shortcut = plan(Phase.RETURN,0x206,7,0x210,1);
      Segment laboratory = plan(Phase.BRANCH,pick(roles.get(0x303),false,null,entranceRoll),fixed(0x304,0));
      List<Room> sources = new ArrayList<>(java.util.Arrays.asList(nearLand,farLand));
      Segment trail = plan(Phase.RETURN,pick(sources.remove(random.nextInt(sources.size())),false,null),fixed(0x10B,0));
      Segment dock = plan(Phase.RETURN,pick(sources.remove(0),false,null),fixed(0x11B,0));
      Room junction = roles.get(0x20C);
      Segment garden = plan(Phase.RETURN,pick(junction,false,null),fixed(0x20A,1));
      plan(Phase.RETURN,fixed(0x20B,0),pick(junction,true,null));
      Segment loop = plan(Phase.RETURN,pick(junction,false,null),fixed(0x206,5));
      // Reserve a pre-lock supply regardless of which terminal won the draw.
      if (!add(village,true)) throw new InvalidRoute("Missing village branch");
      // Reserve a reversible corridor before the main path consumes the pool.
      if (random.nextBoolean()) add(trail,true);
      // Keep regular return corridors available for optional side trips. A branch
      // cannot claim a second body for a source already extended by the early draw.
      List<Segment> sides = new ArrayList<>(java.util.Arrays.asList(village,gallery,laboratory));
      if (trail.rooms.isEmpty()) sides.add(trail);
      sides.add(dock);
      sides.add(loop);
      sides.add(leftTrial);
      sides.add(rightTrial);
      int limit = Math.min(requestedPaths-1,sides.size());
      java.util.Collections.shuffle(sides,random);
      // Method 176 draws one priority terminus. Emit direct pairs when no
      // path budget or compatible reversible room remains.
      Segment priority = java.util.Arrays.asList(hall,shortcut).get(random.nextInt(2));
      if (limit > 0 && add(priority,true)) deal.secondaryBranchCount++;
      List<Segment> required = new ArrayList<>(java.util.Arrays.asList(
          church,farm,gate,innerGate,grails,mine,card,coast,disposal,bridge,recovery));
      java.util.Collections.shuffle(required,random);
      // Allow the PC length to govern the draw, while reserving at least
      // one mandatory choice and keeping secondary sources usable.
      // A successful priority draw already removed its corridor from candidates.
      int pendingBranches = limit - deal.secondaryBranchCount;
      // Allocate a longer Castle branch before the spine exhausts reversible corridors.
      if (!local && pendingBranches > 0 && candidates.size() > pendingBranches + 2
          && entranceRoll.nextInt(5) == 0) {
        Segment trial = java.util.Arrays.asList(gallery,leftTrial,rightTrial).get(entranceRoll.nextInt(3));
        if (add(trial,true)) {
          add(trial,true);
          sides.remove(trial);
          deal.secondaryBranchCount++;
          pendingBranches--;
        }
      }
      int main = Math.min(Math.max(0,deal.pathBudget-3),candidates.size()-pendingBranches-1);
      // The opening segment is fixed r100 -> r101. If it remains empty, the
      // starting-house loading door keeps the vanilla Village Square. Reserve
      // one compatible room for the spine before the other segments can take it.
      int openingPreReserved = 0;
      if (opening.rooms.isEmpty()) {
        List<Room> eligible = new ArrayList<>();
        for (Room r : candidates) {
          if (canJoin(opening,r,false)) eligible.add(r);
        }
        if (!eligible.isEmpty()) {
          Room r = eligible.get(entranceRoll.nextInt(eligible.size()));
          opening.rooms.add(r);
          candidates.remove(r);
          openingPreReserved = 1;
        }
      }
      Set<Segment> reversible = new HashSet<>(java.util.Arrays.asList(preLake,lakeExit,valley,storage));
      List<Segment> spine = new ArrayList<>();
      for (Segment leg : segments) {
        if (leg.phase == Phase.MAIN) spine.add(leg);
        if (leg.phase == Phase.RETURN) reversible.add(leg);
      }
      for (int i=openingPreReserved;i<main;i++) if (!extend(spine,reversible)) break;
      int count = 1 + random.nextInt(Math.max(1,candidates.size()-pendingBranches));
      for (int i=0;i<count;i++) {
        if (!grails.rooms.isEmpty()) required.remove(grails);
        if (!extend(required,reversible)) break;
      }
      for (Segment leg : sides) {
        if (deal.secondaryBranchCount >= limit) break;
        if (!add(leg,true)) continue;
        deal.secondaryBranchCount++;
        // Extend an existing side trip without consuming another source or terminus.
        // Reserve one body per pending branch and cap the trial returns at three bodies.
        if (leg==gallery || leg==laboratory || leg==loop || leg==leftTrial || leg==rightTrial) {
          int spare = candidates.size() - (limit - deal.secondaryBranchCount);
          int extra = spare > 0 ? random.nextInt(spare+1) : 0;
          if (leg==leftTrial || leg==rightTrial) extra = Math.min(extra,2);
          while (extra-- > 0 && add(leg,true)) { /* remove each corridor once */ }
        }
      }
      // Sometimes all remaining bodies are directional. Use a forward branch
      // for those rather than entering one backwards on a return loop.
      if (limit > 0 && deal.secondaryBranchCount == 0) {
        if (!add(village,false) && !add(laboratory,false) && !add(gallery,false))
          throw new InvalidRoute("No secondary destination");
        deal.secondaryBranchCount++;
      }
      while (!candidates.isEmpty()) {
        List<Segment> cleanup = new ArrayList<>(java.util.Arrays.asList(trail,dock,valley,passage,
            lower,storage,approachCard,loop,coast,church,gate,innerGate,mine,card,crest));
        // Pair a spare regular corridor with the dock side exit at most once.
        // Keep its assigned terminal and never consume the adjacent r10c crossing.
        if (dockExit.rooms.isEmpty()) cleanup.add(dockExit);
        // Only splice reversible leftovers into the garden loop. Leave the
        // Moonstone crossing and the opposite return in their original roles.
        if (garden.rooms.size()<4 && entranceRoll.nextBoolean() && add(garden,true)) continue;
        // Extend only already allocated trial branches with spare reversible rooms.
        for (Segment trial : java.util.Arrays.asList(leftTrial,rightTrial)) {
          if (!trial.rooms.isEmpty() && trial.rooms.size()<3 && entranceRoll.nextBoolean()
              && add(trial,true)) break;
        }
        if (candidates.isEmpty()) break;
        // Pair unused regular room ends into the reviewed return before emitting
        // either direction. No partial pair or one-way room can enter this chain.
        if (!extend(cleanup,reversible)) throw new InvalidRoute("Unpaired campaign room");
      }
      for (Phase phase : Phase.values()) {
        for (Segment leg : segments) if (leg.phase == phase) emit(leg);
      }
      for (Segment segment : segments) {
        if (segment.phase==Phase.MAIN) for (Room r : segment.rooms) deal.mainCorridors.add(r.id);
      }
      for (Room r : village.rooms) deal.villagePath.add(r.id);
      for (Room r : gallery.rooms) deal.castlePath.add(r.id);
      for (Room r : laboratory.rooms) deal.islandPath.add(r.id);
      deal.mandatoryRooms.addAll(java.util.Arrays.asList(0x101,0x118,0x112,0x10F,0x11F));
      for (Room r : church.rooms) deal.mandatoryRooms.add(r.id);
      deal.selectedRoomCount = selected.size();
      // No orphan reverse links: either both ends were consumed, or the
      // entire original pair stays intact. PC Build B marks the unused partner end of a
      // half-drawn pair as blocked: it keeps its vanilla destination (one-way now, never
      // written to doors.txt) and the reachability graph still follows that vanilla edge.
      Set<Socket> seen = new HashSet<>();
      for (Socket a : ports.values()) {
        if (!seen.add(a)) continue;
        Socket b = original.get(a);
        seen.add(b);
        Link pair = new Link(a,b,false);
        boolean ua = used.contains(a), ub = used.contains(b);
        if (!ua && !ub) {
          deal.links.add(pair);
        } else if (ua != ub) {
          Socket from = ua ? b : a;
          Socket to = ua ? a : b;
          deal.vanillaEdges.add(new VanillaEdge(from, to));
        }
      }
      // PC parity tables: ignored source events, reserved key doors and guaranteed
      // reciprocal pairs may never be rewritten (r211:0 is the documented exception).
      DoorParity.checkLinks(deal.links);
      deal.blockedDoors = deal.vanillaEdges.size();
      // Stage 6: Same-Stage Doors Only keeps all 15 fixed transitions vanilla (no anchor
      // permutation). Validate with the shared DoorProof gate.
      DoorProof.validate(deal);
      // Legacy route-only story ordering (the hand-written Campaign's own contract; the
      // PC pipeline attaches required rooms in 175 instead).
      String bypass = null;
      if (!deal.hasMandatorySegments()) bypass = "mandatory segment order";
      else if (!deal.pathTo(0x209).contains(0x204)) bypass = "gallery approach";
      else if (!deal.pathTo(0x211).contains(0x219)) bypass = "grail approach";
      else if (!deal.pathTo(0x321).contains(0x320)) bypass = "island bridge";
      else if (deal.beforeGate(0x31C,0).contains(0x321)) bypass = "holy beast gate";
      else if (!deal.pathTo(0x30C).contains(0x30B)) bypass = "waste disposal approach";
      else if (!deal.pathTo(0x329).contains(0x327)) bypass = "emergency lock approach";
      else if (deal.beforeGate(0x327,1).contains(0x329)) bypass = "emergency lock";
      else if (!deal.pathTo(0x327).contains(0x326)) bypass = "card lock approach";
      else if (!deal.pathTo(0x306).contains(0x305)) bypass = "locked door room approach";
      else if (!deal.pathTo(0x118).containsAll(deal.mainCorridors)) bypass = "main corridor";
      else if (!deal.pathTo(0x11F).containsAll(deal.mandatoryRooms)) bypass = "mandatory rooms";
      if (bypass != null) throw new InvalidRoute("Required story segment bypassed: " + bypass);
    }
  }

  static Deal generate(long seed, Options opts) {
    Options o = opts == null ? new Options() : opts;
    // Same-Stage Doors Only keeps the legacy segment planner: the PC Build B route
    // generator has no stage restriction of its own. Every other doors-enabled deal uses
    // the PC route generator on the CE4 filtered US pool (PC 174 -> 175 -> 176), with the
    // anchor shuffle and the shared DoorProof gate.
    if (o.sameStageOnly) return generateLegacy(seed, o);
    return generatePc(seed, o);
  }

  /** Legacy segment Campaign planner (same-stage mode). Redraws up to 32 times. */
  private static Deal generateLegacy(long seed, Options o) {
    for (int attempt=0; attempt<32; attempt++) {
      try {
        Campaign plan = new Campaign(seed + attempt*0x9E3779B1L,o);
        plan.build();
        plan.deal.refusedLinks = attempt;
        return plan.deal;
      } catch (InvalidRoute ex) {
        // Discard the whole attempt, including all reserved ports and key paths.
        if (attempt==31) {
          Deal failed = new Deal();
          failed.refusedLinks = attempt+1;
          failed.failure = ex.getMessage();
          return failed;
        }
      }
    }
    throw new AssertionError();
  }

  /** PC Build B route generator (PC 174 -> 175 -> 176 on the filtered US pool, with r331/r332
   * held out and attached last, 13 route-driven one-way transitions, and the shared directed
   * trap-check gate). Each attempt uses its own salted seed; a refused attempt discards the
   * whole state and redraws. No anchor landing permutation runs here. */
  private static Deal generatePc(long seed, Options o) {
    Deal bestShallow = null;
    int bestHops = -1;
    int minHops = o.minimumRooms <= 0 ? PcDoorRoute.AUTO_MIN_ARENA_HOPS : 0;
    int maxAttempts = minHops > 0 ? 12 : 32;
    int totalAttempts = 0;
    for (int attempt=0; attempt<32; attempt++) {
      totalAttempts = attempt + 1;
      long attemptSeed = seed + attempt*0x9E3779B1L;
      try {
        Deal deal = PcDoorRoute.attemptFiltered(attemptSeed, o.minimumRooms, o.straightPaths);
        if (minHops > 0) {
          int hops = deal.pathFrom(0x100, 0x332, -1).size() - 1;
          if (hops >= minHops) {
            deal.refusedLinks = attempt;
            return deal;
          }
          if (hops > bestHops) {
            bestHops = hops;
            bestShallow = deal;
          }
          if (attempt + 1 >= maxAttempts && bestShallow != null) {
            bestShallow.refusedLinks = totalAttempts;
            return bestShallow;
          }
          continue;
        }
        deal.refusedLinks = attempt;
        return deal;
      } catch (InvalidRoute ex) {
        if (attempt==31) {
          if (bestShallow != null) {
            bestShallow.refusedLinks = totalAttempts;
            return bestShallow;
          }
          Deal failed = new Deal();
          failed.refusedLinks = attempt+1;
          failed.failure = ex.getMessage();
          return failed;
        }
      }
    }
    if (bestShallow != null) {
      bestShallow.refusedLinks = totalAttempts;
      return bestShallow;
    }
    throw new AssertionError();
  }


  private static void permuteGroup(int[] groupRooms, boolean sameStageOnly, long seed, int saltBase,
      Map<Integer, List<Socket>> socketsByRoom, Map<String, Socket> socketMap,
      Map<Integer, Integer> roomBijection, List<String> roomSwapLog) {
    List<List<Integer>> buckets = new ArrayList<>();
    if (sameStageOnly) {
      Map<Integer, List<Integer>> byStage = new LinkedHashMap<>();
      for (int r : groupRooms) {
        int st = (r >> 8) & 0xFF;
        List<Integer> b = byStage.get(st);
        if (b == null) { b = new ArrayList<>(); byStage.put(st, b); }
        b.add(r);
      }
      buckets.addAll(byStage.values());
    } else {
      List<Integer> all = new ArrayList<>();
      for (int r : groupRooms) all.add(r);
      buckets.add(all);
    }

    int salt = saltBase;
    for (List<Integer> srcRooms : buckets) {
      int n = srcRooms.size();
      if (n == 0) continue;
      List<Integer> dstRooms = new ArrayList<>(srcRooms);
      // Fisher-Yates shuffle; when n >= 2 nudge off pure identity if every room stayed put.
      for (int i = n - 1; i > 0; i--) {
        int j = randBound(seed, salt++, i + 1);
        int tmp = dstRooms.get(i);
        dstRooms.set(i, dstRooms.get(j));
        dstRooms.set(j, tmp);
      }
      if (n >= 2) {
        boolean allSame = true;
        for (int i = 0; i < n; i++) {
          if (!srcRooms.get(i).equals(dstRooms.get(i))) { allSame = false; break; }
        }
        if (allSame) {
          int rot = 1 + randBound(seed, salt++, n - 1);
          List<Integer> rotated = new ArrayList<>(n);
          for (int i = 0; i < n; i++) rotated.add(dstRooms.get((i + rot) % n));
          dstRooms = rotated;
        }
      }

      for (int i = 0; i < n; i++) {
        int rSrc = srcRooms.get(i);
        int rDst = dstRooms.get(i);
        List<Socket> sSrc = socketsByRoom.get(rSrc);
        List<Socket> sDst = socketsByRoom.get(rDst);
        if (sSrc == null || sDst == null || sSrc.size() != sDst.size()) continue;
        int deg = sSrc.size();
        List<Socket> permDst = new ArrayList<>(sDst);
        for (int k = deg - 1; k > 0; k--) {
          int m = randBound(seed, salt++, k + 1);
          Socket t = permDst.get(k);
          permDst.set(k, permDst.get(m));
          permDst.set(m, t);
        }
        // Build B directional rooms must receive the incoming path at their entrance.
        // The other sockets can still be shuffled among outgoing branches.
        int entrance = -1;
        switch (rDst) {
          case 0x213: case 0x301: case 0x31B: case 0x11C: case 0x30D: entrance = 0; break;
          case 0x311: entrance = 8; break;
          case 0x20A: entrance = 1; break;
        }
        if (entrance >= 0) {
          int incoming = 0;
          switch (rSrc) {
            case 0x311: incoming = 8; break;
            case 0x20A: case 0x30E: case 0x107: incoming = 1; break;
            case 0x20F: incoming = 2; break;
            case 0x119: incoming = 6; break;
            case 0x31D: incoming = 4; break;
          }
          int from = -1, to = -1;
          for (int k = 0; k < deg; k++) {
            if (sSrc.get(k).area == incoming) from = k;
            if (permDst.get(k).area == entrance) to = k;
          }
          if (from < 0 || to < 0) throw new IllegalStateException("Missing route entrance");
          java.util.Collections.swap(permDst, from, to);
        }
        roomBijection.put(rSrc, rDst);
        for (int k = 0; k < deg; k++) {
          socketMap.put(sSrc.get(k).key(), permDst.get(k));
        }
        if (rSrc != rDst || (deg >= 2 && !sSrc.get(0).key().equals(permDst.get(0).key()))) {
          roomSwapLog.add(String.format(Locale.ROOT, "slot r%03x <= room r%03x (%d-door)", rSrc, rDst, deg));
        }
      }
    }
  }

  private static Deal obsoleteGenerator(long seed, Options opts) {
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();

    List<Link> baseLinks = new ArrayList<>();
    Set<Integer> allRooms = new LinkedHashSet<>();
    Map<Integer, List<Socket>> socketsByRoom = new LinkedHashMap<>();
    Map<String, Socket> socketMap = new LinkedHashMap<>();
    Map<Integer, Integer> roomBijection = new HashMap<>();

    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      Socket sa = new Socket(p.roomA, p.areaA, p.partToA, p.xToA, p.yToA, p.zToA, p.angToA);
      Socket sb = new Socket(p.roomB, p.areaB, p.partToB, p.xToB, p.yToB, p.zToB, p.angToB);
      baseLinks.add(new Link(sa, sb, false));
      allRooms.add(p.roomA);
      allRooms.add(p.roomB);
      roomBijection.put(p.roomA, p.roomA);
      roomBijection.put(p.roomB, p.roomB);
      socketMap.put(sa.key(), sa);
      socketMap.put(sb.key(), sb);
      List<Socket> la = socketsByRoom.get(p.roomA);
      if (la == null) { la = new ArrayList<>(); socketsByRoom.put(p.roomA, la); }
      la.add(sa);
      List<Socket> lb = socketsByRoom.get(p.roomB);
      if (lb == null) { lb = new ArrayList<>(); socketsByRoom.put(p.roomB, lb); }
      lb.add(sb);
    }
    d.totalRooms = allRooms.size();

    Map<Integer, Set<Integer>> baseAdj = buildAdj(baseLinks);
    int baseComps = componentCount(baseAdj, allRooms);
    Set<Integer> baseR100 = reachableFrom(baseAdj, 0x100);

    // Start from disc links. Only the path builder below may change destinations;
    // keep scripted hubs and their directional entrances at their original sites.

    Set<String> usedSockets = new HashSet<>();
    boolean bijectionValid = true;
    int changedCount = 0;
    for (Link bl : baseLinks) {
      Socket na = socketMap.get(bl.a.key());
      Socket nb = socketMap.get(bl.b.key());
      if (na == null || nb == null || na.room == nb.room) {
        bijectionValid = false;
        break;
      }
      if (!usedSockets.add(na.key()) || !usedSockets.add(nb.key())) {
        bijectionValid = false;
        break;
      }
      boolean sameDirect = na.key().equals(bl.a.key()) && nb.key().equals(bl.b.key());
      boolean sameFlipped = na.key().equals(bl.b.key()) && nb.key().equals(bl.a.key());
      boolean changed = !(sameDirect || sameFlipped);
      if (changed) changedCount++;
      d.links.add(new Link(na, nb, changed));
    }

    Map<Integer, Set<Integer>> finalAdj = buildAdj(d.links);
    Set<Integer> finalR100 = reachableFrom(finalAdj, 0x100);

    // Strict isomorphism proof: every vanilla connected component maps onto an exact bijected room set.
    boolean componentsIsomorphic = bijectionValid
        && usedSockets.size() == baseLinks.size() * 2
        && componentCount(finalAdj, allRooms) == baseComps
        && finalR100.size() == baseR100.size();
    if (componentsIsomorphic) {
      for (int r : allRooms) {
        Set<Integer> baseComp = reachableFrom(baseAdj, r);
        Set<Integer> expectedFinalComp = new HashSet<>();
        for (int br : baseComp) {
          Integer mapped = roomBijection.get(br);
          expectedFinalComp.add(mapped != null ? mapped : br);
        }
        Set<Integer> actualFinalComp = reachableFrom(finalAdj, roomBijection.get(r));
        if (!expectedFinalComp.equals(actualFinalComp)) {
          componentsIsomorphic = false;
          break;
        }
      }
    }

    // Transfer a corridor between branches without moving either branch endpoint.
    // Only unrestricted Build B rooms may be removed from their original path.
    d.villagePath.add(roomBijection.get(0x103));
    // Keep the first Village corridor in place and reserve the scripted
    // jump from r30b. Select the other regular rooms by identity, not slot.
    // Build B 360: Next(3, N/2), then a separate door seed. N counts only
    // supported campaign rooms. Mandatory story links remain outside this draw.
    int eligible = SAFE_DEG2_ROOMS.length + SAFE_DEG3_ROOMS.length + 1;
    d.pathBudget = 3 + randBound(seed, 801, eligible / 2 - 3);
    java.util.Random rng = new java.util.Random(randBound(seed, 802, 100000000));
    int straight = Math.min(d.pathBudget, d.pathBudget / 3 + 1);
    List<Integer> available = new ArrayList<>();
    for (int candidate : SAFE_DEG2_ROOMS) {
      boolean directional = candidate == 0x213 || candidate == 0x301;
      if ((regular(candidate) || directional) && candidate != 0x30B && !d.villagePath.contains(candidate))
        available.add(candidate);
    }
    available.add(0x218); // Directional, with possible Mine Key drops; never a free room swap.
    d.routePoolSize = available.size();
    java.util.Collections.shuffle(available, rng);
    // The start, village square and terminus are fixed. Allocate the main
    // corridors first, then reserve distinct side destinations (176).
    List<Integer> branches = new ArrayList<>();
    for (int candidate : available) {
      int region = candidate >> 8;
      if (!branches.contains(region)) branches.add(region);
    }
    if (!o.sameStageOnly) branches = new ArrayList<>(java.util.Arrays.asList(1, 2, 3));
    java.util.Collections.shuffle(branches, rng);
    int branchCount = Math.min(straight - 1, Math.min(available.size(), branches.size()));
    int mainCount = Math.min(d.pathBudget - 3, Math.max(0, available.size() - branchCount));
    int mandatoryCount = mainCount == 0 ? 0 : rng.nextInt(mainCount + 1);
    int allocated = 0;
    // Pick the Castle loop entrance once per deal so all rooms form one branch.
    int castleEntrance = rng.nextInt(2);
    int nextBranch = 0;
    for (int room : available) {
      // A disconnected story segment cannot donate a room to the starting component.
      if (!finalR100.contains(room)) continue;
      boolean main = allocated < mainCount && (!o.sameStageOnly || room >> 8 == 1);
      boolean mandatory = main && allocated >= mainCount - mandatoryCount;
      // Build B directional rooms enter at event 0 and leave at event 1.
      // Keep them out of secondary loops where either end can be approached first.
      boolean directional = room == 0x213 || room == 0x301 || room == 0x218;
      if (directional && !main) continue;
      if (!main && branchCount == 0) continue;
      int stage = main ? 1 : o.sameStageOnly ? room >> 8 : branches.get(nextBranch % branchCount);
      if (!main && !branches.subList(0, branchCount).contains(stage)) continue;
      // Preserve the church door and the onward exit of r112. An empty
      // mandatory segment retains the direct r118:3 to r112:1 link.
      int segment = mandatory && !o.sameStageOnly ? rng.nextInt(6) : 0;
      int target = segment == 5 ? 0x211 : segment == 4 ? 0x209 : segment == 3 ? 0x327 : segment == 2 ? 0x224 : segment == 1 ? 0x207 : mandatory ? 0x112
          : main ? 0x108 : stage == 1 ? 0x106 : stage == 2 ? 0x205 : 0x304;
      int area = segment == 5 ? 2 : segment == 4 ? 1 : segment != 0 ? 0 : mandatory ? 1 : main ? 3 : stage == 2 ? castleEntrance : 0;
      Socket exit = null;
      for (Socket end : socketsByRoom.get(target)) if (end.area == area) exit = end;
      if (exit == null) return d;
      List<Socket> ends = socketsByRoom.get(room);
      Socket x = ends.get(0), y = ends.get(1);
      if (directional && x.area != 0) {
        Socket swap = x;
        x = y;
        y = swap;
      }
      if (directional && (x.area != 0 || y.area != 1)) return d;
      Link left = find(d.links, x), right = find(d.links, y);
      Socket a = other(left, x), b = other(right, y);
      Link tail = find(d.links, exit);
      Socket prev = other(tail, exit);
      if (a.room == b.room || left == tail || right == tail
          || buildAdj(d.links).get(a.room).contains(b.room)) continue;
      d.links.remove(left);
      d.links.remove(right);
      d.links.remove(tail);
      d.links.add(new Link(a, b, true));
      d.links.add(new Link(prev, x, true));
      d.links.add(new Link(y, exit, true));
      // The other Gallery entrance can become the shortest route via r20c.
      // Roll back only the proposed segment if it bypasses the intended approach.
      if (!d.pathTo(0x209).contains(0x204) || !d.pathTo(0x211).contains(0x219)) {
        for (int n = 0; n < 3; n++) d.links.remove(d.links.size() - 1);
        d.links.add(left);
        d.links.add(right);
        d.links.add(tail);
        continue;
      }
      if (main) allocated++;
      else nextBranch++;
      if (mandatory) continue;
      if (main) d.mainCorridors.add(room);
      else if (stage == 1) d.villagePath.add(room);
      else if (stage == 2) d.castlePath.add(room);
      else d.islandPath.add(room);
    }
    // Choose the first junction independently of the two side paths. Both
    // junctions keep their connection to the central passage through r10e.
    if (rng.nextBoolean()) {
      Socket early = null, late = null;
      for (Socket s : socketsByRoom.get(0x109)) if (s.area == 0) early = s;
      for (Socket s : socketsByRoom.get(0x119)) if (s.area == 0) late = s;
      if (early == null || late == null) return d;
      Link entry = find(d.links, early), onward = find(d.links, late);
      Socket approach = other(entry, early), church = other(onward, late);
      if (approach.room != 0x108 || church.room != 0x118) return d;
      d.links.remove(entry);
      d.links.remove(onward);
      d.links.add(new Link(approach, late, true));
      d.links.add(new Link(early, church, true));
    }
    // The cabin lever selects a source, not a destination. Keep both key
    // encounters facing forward and leave their locked exits untouched.
    if (rng.nextBoolean()) {
      Socket camp = null, giant = null;
      for (Socket s : socketsByRoom.get(0x11D)) if (s.area == 0) camp = s;
      for (Socket s : socketsByRoom.get(0x11E)) if (s.area == 0) giant = s;
      if (camp == null || giant == null) return d;
      Link left = find(d.links, camp), right = find(d.links, giant);
      Socket a = other(left, camp), b = other(right, giant);
      if (a.room != 0x11C || a.area != 1 || b.room != 0x11C || b.area != 2) return d;
      d.links.remove(left);
      d.links.remove(right);
      d.links.add(new Link(a, giant, true));
      d.links.add(new Link(b, camp, true));
    }
    // Build B single-door termini. Keep both return points and never move a
    // story gate or the final boss entrance when pairing secondary paths.
    if (!o.sameStageOnly && rng.nextBoolean()) {
      Socket village = socketsByRoom.get(0x10D).get(0);
      Socket castle = socketsByRoom.get(0x229).get(0);
      if (village.area != 0 || castle.area != 2) return d;
      Link first = find(d.links, village), second = find(d.links, castle);
      Socket a = other(first, village), b = other(second, castle);
      if (a.room != 0x11B || b.room != 0x221) return d;
      d.links.remove(first);
      d.links.remove(second);
      d.links.add(new Link(a, castle, true));
      d.links.add(new Link(b, village, true));
    }
    Map<Integer, Set<Integer>> routed = buildAdj(d.links);
    Set<String> checked = new HashSet<>();
    for (Link l : d.links) {
      if (l.a.room == l.b.room || !checked.add(l.a.key()) || !checked.add(l.b.key())) return d;
      if (l.changed) d.swappedPairs++;
    }
    d.r100Reachable = reachableFrom(routed, 0x100).size();
    d.proven = componentsIsomorphic && checked.equals(usedSockets) && d.swappedPairs > 0
        && componentCount(routed, allRooms) == baseComps
        && reachableFrom(routed, 0x100).equals(finalR100)
        && keysReachableBeforeLockedDoors(finalR100) && d.hasMandatorySegments();
    return d;
  }

  private static boolean regular(int r) {
    return r == 0x103 || r == 0x107 || r == 0x10A || r == 0x11A || r == 0x20F
        || r == 0x30B || r == 0x30E || r == 0x325;
  }

  private static Link find(List<Link> links, Socket socket) {
    for (Link l : links) if (l.a == socket || l.b == socket) return l;
    throw new IllegalStateException("Missing return door");
  }

  private static Socket other(Link l, Socket s) { return l.a == s ? l.b : l.a; }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("doors=").append(d.proven ? 1 : 0).append('\n');
  }

  static byte[] formatDoorsFile(Deal d) {
    StringBuilder b = new StringBuilder();
    b.append("# True Randomizer Stage 6 door overrides (2-way pairs + route-driven transitions)\n");
    b.append("# Format: src_room area dst_stage dst_room part x y z ang_y\n");
    b.append("# area ff: script-jump transition (SceAtExecRoomJump inside src_room lands at this point)\n");
    for (Link l : d.links) {
      if (!l.changed) continue;
      appendEnd(b, l.a, l.b);
      appendEnd(b, l.b, l.a);
    }
    for (Mirror m : d.mirrors) appendEnd(b, m.from, m.to);
    if (d.transitionLandings != null) {
      for (int i = 0; i < d.transitionLandings.length; i++) {
        Socket dst = d.transitionLandings[i];
        DoorAnchors.Anchor src = DoorAnchors.ALL[i];
        if (dst == null || dst.room == src.dstRoom) continue;
        if (src.hasDoor()) appendTransition(b, src.srcRoom, src.srcArea, dst);
        if (src.hasJump()) appendTransition(b, src.srcRoom, DoorAnchors.JUMP_AREA, dst);
      }
    }
    return b.toString().getBytes(StandardCharsets.UTF_8);
  }

  private static void appendEnd(StringBuilder b, Socket src, Socket dst) {
    appendRow(b, src.room, src.area, dst.room >> 8, dst.room, dst.arrPart,
        dst.arrX, dst.arrY, dst.arrZ, dst.arrAng);
  }

  private static void appendTransition(StringBuilder b, int srcRoom, int srcArea, Socket dst) {
    appendRow(b, srcRoom, srcArea, dst.room >> 8, dst.room, dst.arrPart,
        dst.arrX, dst.arrY, dst.arrZ, dst.arrAng);
  }

  private static void appendRow(StringBuilder b, int srcRoom, int srcArea, int dstStage,
      int dstRoom, int dstPart, float x, float y, float z, float ang) {
    b.append(String.format(Locale.ROOT, "%03x %02x %02x %02x %d %.2f %.2f %.2f %.5f\n",
        srcRoom, srcArea, dstStage & 0xFF, dstRoom & 0xFF, dstPart, x, y, z, ang));
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    sl.append("=== Door & Room Randomizer ===\n");
    if (d.pcRoute) {
      sl.append("Planner: PC Build B route generator (174 main path, 175 required rooms, 176 side branches, r331/r332 attached last) on the CE4 filtered US pool\n");
      sl.append("Main path target: ").append(d.pathBudget).append(" | Rooms on main path: ")
          .append(d.selectedRoomCount).append(" of ").append(d.eligibleRoomCount)
          .append(" eligible | Required-room links: ").append(d.mandatorySegmentCount)
          .append(" | Side branches: ").append(d.secondaryBranchCount).append('\n');
    } else {
      sl.append("Planner: legacy segment Campaign (all 15 fixed transitions vanilla)\n");
      sl.append("Vetted room pool: ").append(SAFE_DEG2_ROOMS.length)
          .append(" degree-2 + ").append(SAFE_DEG3_ROOMS.length)
          .append(" degree-3 rooms (PC Build B door pool)\n");
    }
    sl.append("Proof: ").append(d.proven ? (d.pcRoute ? "Directed trap-checked" : "Checked") : "REFUSED")
        .append(" | Rewired 2-way pairs: ").append(d.swappedPairs)
        .append(" / ").append(d.links.size())
        .append(" (story events not simulated)\n");
    if (!d.roomSwaps.isEmpty()) {
      sl.append("Initial room swaps before route changes:\n");
      for (String rs : d.roomSwaps) {
        sl.append("  * ").append(rs).append('\n');
      }
    }
    sl.append("Rewired Door Links:\n");
    for (Link l : d.links) {
      if (!l.changed) continue;
      sl.append(String.format(Locale.ROOT, "  - r%03x (area 0x%02x) <-> r%03x (area 0x%02x)\n",
          l.a.room, l.a.area, l.b.room, l.b.area));
    }
    for (Mirror m : d.mirrors) {
      sl.append(String.format(Locale.ROOT, "  - r%03x (area 0x%02x) same doorway -> r%03x (area 0x%02x)\n",
          m.from.room, m.from.area, m.to.room, m.to.area));
    }
    if (d.transitionLandings != null) {
      sl.append("Route-driven one-way transitions (source keeps its chapter trigger; r30a<->r316 vanilla):\n");
      for (int i = 0; i < d.transitionLandings.length; i++) {
        Socket dst = d.transitionLandings[i];
        if (dst == null || dst.room == DoorAnchors.ALL[i].dstRoom) continue;
        DoorAnchors.Anchor s = DoorAnchors.ALL[i];
        sl.append(String.format(Locale.ROOT, "  - %s -> r%03x (area %d, vanilla r%03x)\n",
            s.hasDoor() ? String.format(Locale.ROOT, "r%03x area %d", s.srcRoom, s.srcArea)
                : String.format(Locale.ROOT, "r%03x jump", s.srcRoom),
            dst.room, dst.area, s.dstRoom));
      }
    }
    sl.append('\n');
  }
}
