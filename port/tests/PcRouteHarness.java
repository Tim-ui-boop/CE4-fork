package com.ast.re4decomp;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Stage-4 fixtures: the DoorState -> Deal bridge, the CE4 gate and the PC 183 segment export.
 * Run after check_ui_java.py compiles the deal classes:
 *   javac -cp .harness/uijavac/classes -d .harness/uijavac/classes \
 *       CE4-fork/port/tests/PcRouteHarness.java
 *   java -cp .harness/uijavac/classes com.ast.re4decomp.PcRouteHarness
 */
public class PcRouteHarness {
  private static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
  }

  private static int catalogSockets() {
    return DoorCatalog.PAIRS.length * 2;
  }

  private static void testPoolState() {
    Set<Integer> pool = PcDoorRoute.poolRooms();
    check(pool.size() == 82, "US PC-row pool is 82 rooms, was " + pool.size());
    DoorState state = PcDoorRoute.poolState();
    check(state.rooms().size() == pool.size(), "pool state holds only pool rooms");
    int inside = 0, outside = 0;
    for (DoorState.Door door : state.doors()) {
      DoorState.Room room = state.room(door.room);
      boolean ownerInPool = pool.contains(door.room);
      check(ownerInPool, "door outside the pool leaked: " + door.key());
      DoorState.Door vanilla = state.vanilla(door);
      DoorState.Door dest = state.destination(door);
      if (dest == door) {
        check(room.blocked.contains(door) && !room.available.contains(door),
            "dangling seam must be quarantined: " + door.key());
        outside++;
      } else {
        check(vanilla != null && vanilla != door, "inside pair keeps its vanilla partner");
        check(dest == vanilla, "inside pair starts vanilla: " + door.key());
        inside++;
      }
    }
    int expectedDoors = 0;
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      if (pool.contains(p.roomA)) expectedDoors++;
      if (pool.contains(p.roomB)) expectedDoors++;
    }
    check(state.doors().size() == expectedDoors,
        "every pool-room socket exists in the state: " + state.doors().size() + "/" + expectedDoors);
    check(inside + outside == expectedDoors, "all doors classified");
    check(inside > 0 && outside > 0, "pool has inside pairs and quarantined seams");
    System.out.println("  (pool state: " + inside + " inside sockets, " + outside + " quarantined)");
  }

  private static void testUntouchedConversion() {
    DoorState state = PcDoorRoute.poolState();
    DoorShuffle.Deal deal = PcDoorRoute.toDeal(state);
    check(deal.links.size() == DoorCatalog.PAIRS.length, "untouched state keeps every catalog pair");
    check(deal.swappedPairs == 0 && deal.vanillaEdges.isEmpty(), "untouched state changes nothing");
    boolean refused = false;
    try {
      PcDoorRoute.validate(deal);
    } catch (DoorShuffle.InvalidRoute ex) {
      refused = "Door table size".equals(ex.getMessage());
    }
    check(refused, "an untouched deal must be refused as an empty rewrite");
  }

  private static DoorState.Door pick(DoorState state, int room, int area) {
    DoorState.Door door = state.find(room, area);
    check(door != null, "missing door r" + Integer.toHexString(room) + ":" + area);
    return door;
  }

  private static void testConversionAndWriter() {
    DoorState state = PcDoorRoute.poolState();
    // 0x10A:0 <-> 0x11A:1 and 0x30B:1 <-> 0x309:0 are both regular catalog pairs; rewire
    // two source doors across pairs so both changes are PC-legal two-way links.
    DoorState.Door a = pick(state, 0x10A, 0);
    DoorState.Door b = pick(state, 0x11A, 0);
    // Vanilla: r10a:0<->r109:1 and r11a:0<->r119:1. Rewire the two source doors together.
    state.createTwoWayLink(a, b);
    state.createTwoWayLink(b, a);

    DoorShuffle.Deal deal = PcDoorRoute.toDeal(state);
    check(deal.swappedPairs == 1, "one changed link, got " + deal.swappedPairs);
    check(deal.vanillaEdges.size() == 2, "two blocked partners, got " + deal.vanillaEdges.size());
    check(deal.links.size() == DoorCatalog.PAIRS.length - 1,
        "one pair replaced by one changed link: " + deal.links.size());
    byte[] bytes = DoorShuffle.formatDoorsFile(deal);
    String text = new String(bytes, StandardCharsets.UTF_8);
    int lines = 0;
    for (String line : text.split("\n")) {
      if (line.isEmpty() || line.startsWith("#")) continue;
      lines++;
      String[] f = line.trim().split("\\s+");
      check(f.length == 9, "nine columns in doors.txt: " + line);
      int src = Integer.parseInt(f[0], 16) << 8 | Integer.parseInt(f[1], 16);
      // doors.txt carries the destination room only: the reader supplies the arrival socket.
      int dstRoom = Integer.parseInt(f[2], 16) << 8 | Integer.parseInt(f[3], 16);
      if (src == 0x10A00) check(dstRoom == 0x11A, "r10a:0 arrives at room r11a");
      else if (src == 0x11A00) check(dstRoom == 0x10A, "r11a:0 arrives at room r10a");
      else check(false, "unexpected src line " + line);
    }
    check(lines == 2, "one changed pair writes two lines, got " + lines);
    PcDoorRoute.validate(deal);
    check(deal.proven, "a legal two-way corridor swap passes the gate");
  }

  private static void testValidatorRefusesLostRoom() {
    DoorState state = PcDoorRoute.poolState();
    // Rewiring r103:1 away from the single-door r106 leaves r106 -> r103:1 one-way only,
    // wait: use r331:0 -> r100:0? No, create a one-way trap: rewire r103:1 away from r106
    // doesn't trap r106 if r106 isn't reachable; instead make a required room (r307) unreachable
    // by rewiring r306:3 -> r109:1!
    DoorState.Door a = pick(state, 0x306, 3);
    DoorState.Door b = pick(state, 0x109, 1);
    state.createTwoWayLink(a, b);
    state.createTwoWayLink(b, a);
    DoorShuffle.Deal deal = PcDoorRoute.toDeal(state);
    String message = null;
    try {
      PcDoorRoute.validate(deal);
    } catch (DoorShuffle.InvalidRoute ex) {
      message = ex.getMessage();
    }
    check(message != null && (message.contains("unreachable") || message.contains("Trap room")),
        "an unreachable required room is refused, got " + message);
    check(!deal.proven, "a refused deal is never marked proven");
  }

  private static void testValidatorRefusesBadPair() {
    DoorShuffle.Deal deal = DoorShuffle.generate(3, new DoorShuffle.Options());
    check(deal.proven, "seed 3 is proven");
    // Forged changed link onto an ignored source event is not a PC pair.
    DoorShuffle.Link original = null;
    for (DoorShuffle.Link l : deal.links) {
      if (l.changed) { original = l; break; }
    }
    check(original != null, "a proven deal has changed links");
    DoorShuffle.Socket other = null;
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      if (p.roomA == 0x206 && p.areaA == 0) other = new DoorShuffle.Socket(
          p.roomA, p.areaA, p.partToA, p.xToA, p.yToA, p.zToA, p.angToA);
      if (p.roomB == 0x206 && p.areaB == 0) other = new DoorShuffle.Socket(
          p.roomB, p.areaB, p.partToB, p.xToB, p.yToB, p.zToB, p.angToB);
    }
    check(other != null, "r206:0 is a catalog socket");
    check(DoorParity.ignoredSource(0x206, 0), "r206:0 is an ignored source event");
    DoorShuffle.Deal forged = new DoorShuffle.Deal();
    for (DoorShuffle.Link l : deal.links) {
      if (l == original)
        forged.links.add(new DoorShuffle.Link(original.b, other, true));
      else
        forged.links.add(l);
    }
    forged.vanillaEdges.addAll(deal.vanillaEdges);
    forged.swappedPairs = deal.swappedPairs;
    String message = null;
    try {
      PcDoorRoute.validate(forged);
    } catch (DoorShuffle.InvalidRoute ex) {
      message = ex.getMessage();
    }
    check(message != null && message.contains("Ignored source"),
        "a forged ignored-source link is refused, got " + message);
  }

  private static void testLegacyDealsPassGate() {
    int proven = 0;
    for (int seed = 1; seed <= 25; seed++) {
      DoorShuffle.Deal deal = DoorShuffle.generate(seed, new DoorShuffle.Options());
      if (!deal.proven) continue;
      PcDoorRoute.validate(deal);
      check(deal.proven, "gate keeps the legacy deal proven");
      proven++;
    }
    check(proven > 0, "at least one legacy deal validated");
  }

  private static void testSegmentExport() {
    DoorShuffle.Deal deal = DoorShuffle.generate(7, new DoorShuffle.Options());
    check(deal.proven, "seed 7 is a proven legacy deal");
    Map<Integer, List<Integer>> segments = PcDoorRoute.exportSegments(deal);
    check(segments.size() == 11, "PC 182 exports eleven targets");
    Set<Integer> expected = new HashSet<>(java.util.Arrays.asList(
        0x101, 0x112, 0x118, 0x201, 0x208, 0x20D, 0x20E, 0x211, 0x306, 0x316, 0x40E));
    check(segments.keySet().equals(expected), "PC 182 target rooms match PathSegments: "
        + segments.keySet());
    int emptyTargets = 0;
    for (Map.Entry<Integer, List<Integer>> e : segments.entrySet()) {
      List<Integer> path = e.getValue();
      if (path.isEmpty()) { emptyTargets++; continue; }
      check(path.get(0) == 0x100, "segment starts at r100");
      check(path.get(path.size() - 1).intValue() == e.getKey().intValue(),
          "segment ends at the target");
      check(!path.contains(0x332), "segment skips the Saddler arena");
    }
    check(!segments.get(0x101).isEmpty(), "r101 is always reachable");
    // Assignment Leon (r40e) and the lift room (r316) sit behind script transitions, which
    // the PC 183 door-only BFS never follows: they may export empty, nothing else may.
    for (Map.Entry<Integer, List<Integer>> en : segments.entrySet()) {
      if (!en.getValue().isEmpty()) continue;
      int target = en.getKey();
      check(target == 0x40E || target == 0x316,
          "unexpected empty segment r" + Integer.toHexString(target));
    }
    check(PcDoorRoute.segmentTo(deal, 0x999).isEmpty(), "unknown target exports empty");
    check(PcDoorRoute.segmentTo(deal, 0x101).equals(deal.pathTo(0x101)),
        "export matches the deal BFS");
    // An unreachable target keeps an empty segment: no stale path is reused.
    DoorShuffle.Deal broken = new DoorShuffle.Deal();
    broken.links.addAll(deal.links);
    List<DoorShuffle.Link> cut = new java.util.ArrayList<>();
    for (DoorShuffle.Link l : broken.links) {
      if (l.a.room == 0x101 || l.b.room == 0x101) continue;
      cut.add(l);
    }
    broken.links.clear();
    broken.links.addAll(cut);
    check(PcDoorRoute.segmentTo(broken, 0x101).isEmpty(), "isolated target exports empty");
  }

  private static void testPipelineRefuses() {
    int accepted = 0, refused = 0;
    StringBuilder detail = new StringBuilder();
    for (int seed = 1; seed <= 10; seed++) {
      try {
        DoorShuffle.Deal deal = PcDoorRoute.attempt(seed, 4);
        accepted++;
        detail.append(" s").append(seed).append(":acc(").append(deal.swappedPairs)
            .append(" change, ").append(deal.r100Reachable).append(" reach)");
      } catch (DoorShuffle.InvalidRoute ex) {
        refused++;
        check(ex.getMessage() != null && !ex.getMessage().isEmpty(), "refusal names a cause");
      }
    }
    check(accepted + refused == 10, "each attempt ends accepted or refused");
    System.out.println("  (PC pipeline over the raw US pool: accepted " + accepted
        + ", refused " + refused + " of 10;" + detail + ")");
  }

  /** CE4 filtered-pool state: full catalog, no quarantined seams, US leaf rows, held sockets.
   * Guards the r21A crosswalk fix that lets the 174 walk cover the map instead of dying at
   * r21a after a few rooms. */
  private static void testFilteredPool() {
    DoorState state = PcDoorRoute.filteredState();
    Set<Integer> rooms = new HashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { rooms.add(p.roomA); rooms.add(p.roomB); }
    check(state.rooms().size() == rooms.size(), "filtered state holds every catalog room: "
        + state.rooms().size() + "/" + rooms.size());
    int doors = 0;
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) doors += 2;
    check(state.doors().size() == doors, "filtered state holds every catalog socket");
    for (DoorState.Door door : state.doors()) {
      DoorState.Room room = state.room(door.room);
      if (DoorParity.ignoredSource(door.room, door.area)
          || DoorParity.noReturn(door.room, door.area)) {
        check(room.blocked.contains(door) && !room.available.contains(door),
            "ignored/no-return socket is held: " + door.key());
        DoorState.Door vanilla = state.vanilla(door);
        if (vanilla != null && vanilla != door) {
          DoorState.Room other = state.room(vanilla.room);
          check(other.blocked.contains(vanilla) && !other.available.contains(vanilla),
              "held pair blocks both ends: " + door.key());
        }
      }
    }
    check(state.room(0x332).blocked.contains(state.find(0x332, 0))
        && !state.room(0x332).available.contains(state.find(0x332, 0))
        && state.room(0x331).blocked.contains(state.find(0x331, 1))
        && state.holdArenaTail
        && state.room(0x331).blocked.contains(state.find(0x331, 0))
        && state.room(0x330).blocked.contains(state.find(0x330, 2)),
        "Saddler arena tail (r331/r332 and r330:2) is held out of 174/176 in stage 6");
    for (int[] row : DoorParity.US_SINGLE) {
      DoorState.Room room = state.room(row[0]);
      check(room != null && room.singleDoor, "US_SINGLE room is single-door: r"
          + Integer.toHexString(row[0]));
      check(DoorParity.singleArea(row[0]) < 0 && DoorParity.usSingleArea(row[0]) == row[1],
          "US_SINGLE row is not a PC SingleDoorRooms row: r" + Integer.toHexString(row[0]));
      if (row[0] == 0x331) {
        check(room.available.isEmpty(),
            "r331 arena tail holds its sockets out of 174/176 in stage 6");
      } else {
        check(room.available.size() == 1 && room.available.get(0).area == row[1],
            "US_SINGLE room keeps its single usable socket: r" + Integer.toHexString(row[0]));
      }
    }
    // r214 and r327 (PC SecondaryOnlyOneWayRooms) draw as ordinary one-way rooms here.
    check(state.room(0x214).available.size() == 4 && !state.room(0x214).singleDoor,
        "r214 draws as a one-way room in the filtered pool");
    check(state.room(0x327).available.size() == 2 && !state.room(0x327).singleDoor,
        "r327 draws as a one-way room in the filtered pool");
    // r112 is an ordinary two-door corridor and r10e its two real doorways (quarry + lake):
    // the PC single-door rows for those two do not describe the US disc.
    check(!DoorParity.isFilteredSingle(0x112) && !DoorParity.isFilteredSingle(0x10E)
        && DoorParity.usSingleArea(0x112) == 1 && DoorParity.usSingleArea(0x10E) == 0,
        "r112/r10e keep the PC rows but are not filtered-pool single doors");
    DoorState.Room r112 = state.room(0x112), r10e = state.room(0x10E);
    check(r112 != null && !r112.singleDoor && r112.available.size() == 2,
        "r112 draws as a two-door corridor in the filtered pool");
    check(r10e != null && !r10e.singleDoor && r10e.available.size() == 2
        && r10e.blocked.contains(state.find(0x10E, 1)),
        "r10e draws its two real doorways (r10e:0 quarry, r10e:2 lake)");

    int accepted = 0;
    int minPath = Integer.MAX_VALUE;
    int deadEnds = 0;
    for (int seed = 0; seed < 6; seed++) {
      DoorState run = PcDoorRoute.filteredState(false);
      java.util.Random random = new java.util.Random(seed);
      DoorState.ShuffledOptions shuffled = new DoorState.ShuffledOptions(random);
      shuffled.mainPathLength = -1;
      DoorState.ShuffledResult shuffledResult = run.createShuffledPath(shuffled);
      DoorState.SecondaryOptions secondary = new DoorState.SecondaryOptions(random);
      secondary.mainPathLength = -1;
      secondary.maxStraightPaths = 4;
      run.createSecondaryPaths(secondary);
      PcDoorRoute.attachRequiredRooms(run, random);
      deadEnds += shuffledResult.failedNoAvailableDoor;
      minPath = Math.min(minPath, shuffledResult.pathRoomIds.size());
      DoorShuffle.Deal deal = PcDoorRoute.toDeal(run);
      check(deal.swappedPairs > 20, "filtered pipeline shuffles the map: seed " + seed
          + " changed " + deal.swappedPairs);
      check(deal.filteredPool, "filtered deal carries the filtered-pool flag");
      try {
        PcDoorRoute.validate(deal);
        accepted++;
      } catch (DoorShuffle.InvalidRoute trap) {
        // Without the stage-6 route-driven transitions + retry loop, an arbitrary single draw
        // can leave a room stranded behind a one-way vanilla transition.
        check(trap.getMessage().startsWith("Trap room r"),
            "unexpected filtered refusal on seed " + seed + ": " + trap.getMessage());
      }
      int quarryDay = -1;
      for (DoorShuffle.Link l : deal.links) {
        if (!l.changed) continue;
        if (l.a.room == 0x10E && l.a.area == 0) quarryDay = l.b.room;
        if (l.b.room == 0x10E && l.b.area == 0) quarryDay = l.a.room;
      }
      if (quarryDay >= 0) {
        check(deal.mirrors.size() == 1, "moved r10e:0 mirrors one row onto r10e:1: seed " + seed);
        DoorShuffle.Mirror m = deal.mirrors.get(0);
        check(m.from.room == 0x10E && m.from.area == 1 && m.to.room == quarryDay,
            "mirror row r10e:1 points at the r10e:0 destination: seed " + seed);
      } else {
        check(deal.mirrors.isEmpty(), "vanilla r10e:0 writes no mirror row: seed " + seed);
      }
    }
    check(accepted > 0, "filtered single-draw produces accepted routes: " + accepted + "/6");
    check(deadEnds == 0, "filtered 174 walk has no dead end: " + deadEnds);
    check(minPath >= 60, "filtered 174 walk covers the map, shortest " + minPath);
    System.out.println("  (filtered pool: " + state.rooms().size() + " rooms, "
        + DoorParity.US_SINGLE.length + " US leaf rows, 174 walk >= " + minPath
        + " rooms, no dead end, gate accepts " + accepted + "/6 single draws)");
  }

  public static void main(String[] args) {
    testPoolState();
    testUntouchedConversion();
    testConversionAndWriter();
    testValidatorRefusesLostRoom();
    testValidatorRefusesBadPair();
    testLegacyDealsPassGate();
    testSegmentExport();
    testPipelineRefuses();
    testFilteredPool();
    System.out.println("PcRouteHarness: all stage-4 fixtures passed");
  }
}
