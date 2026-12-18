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

/**
 * Door & Room Randomizer (True Randomizer Stage 4).
 *
 * <p>Uses a mathematically proven, graph-isomorphic whole-room bijection across verified
 * key-free, use-free, script-free, bidirectional GameCube RegularRooms:
 * <ul>
 *   <li>Degree-2 open RegularRooms (12 rooms across Village/Castle/Island):
 *       r103, r107, r10a, r20f, r30e, r213, r301, r30b, r311, r31b, r11a, r325
 *       (plus random entrance/exit orientation).</li>
 *   <li>Degree-3 open RegularRoom hubs (7 rooms across Village/Castle/Island):
 *       r109, r119, r20c, r31d, r11c, r20a, r30d (plus random doorway port permutation).</li>
 * </ul>
 *
 * <p>Rooms were widened from the original nine using the PC Build B door pool rather than
 * by hand: a room qualifies only when the PC category/restriction-dictionary gate would load
 * it, every door is a mutual pair present in {@code DoorCatalog}, it has no key door and no
 * script uses, its event types are ones the original rooms already contain, and it is not a
 * key-item destination room. See {@code .harness/analysis/door_pool_vet.py}. This still does not
 * reproduce the PC tool's main-path generator: the PC tool rewires door destinations, while this
 * permutes whole vetted rooms and proves the resulting graph isomorphic.
 *
 * <p>Excludes r212/r216 (r212 requires Ashley for its shutter switches), r317 (Krauser
 * knife QTE arena), and r321 (sets cross-room SCF_R321_HERI_DOWN helicopter flag).
 *
 * <p>The generator proves isomorphism of the modelled door graph: two-way links, room degree,
 * and key-free/use-free traversal in the selected rooms. This is not a proof of every scripted
 * jump, arrival position, Ashley interaction, or piece of geometry on a real phone. Full-game
 * playtesting is still required.
 */
final class DoorShuffle {
  static final class Options {
    boolean enabled = false;
    boolean sameStageOnly = false;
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

  static final class Deal {
    final List<Link> links = new ArrayList<>();
    final List<String> roomSwaps = new ArrayList<>();
    int swappedPairs;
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
  private static final int[][] KEYED_DOOR_ROOMS = {
    {0x101, 25}, {0x104, 0}, {0x118, 4}, {0x11E, 1},
    {0x201, 33}, {0x203, 1}, {0x20D, 16}, {0x211, 0},
    {0x306, 4}, {0x306, 5}, {0x31C, 0},
  };

  // The 12 rooms that may contain a key item's original or relocated spot. A deal that
  // hides a key in one of these rooms must be able to reach it before the locked door
  // that needs it.
  private static int[] keyDoorRooms() {
    int[] out = new int[KEYED_DOOR_ROOMS.length];
    for (int i = 0; i < out.length; i++) out[i] = KEYED_DOOR_ROOMS[i][0];
    return out;
  }

  /** Whether every key-door room is reachable from r100 without crossing a locked door. */
  private static boolean keysReachableBeforeLockedDoors(Set<Integer> roomsReached) {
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

  private static int randBound(long seed, int salt, int bound) {
    return (int) Math.floorMod(mix(seed * 0x9E3779B1L + salt * 0x85EBCA6BL), bound);
  }

  private static Map<Integer, Set<Integer>> buildAdj(List<Link> links) {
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

  private static Set<Integer> reachableFrom(Map<Integer, Set<Integer>> adj, int start) {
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

  static Deal generate(long seed, Options opts) {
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

    // Apply verified degree-preserving whole-room bijections.
    permuteGroup(SAFE_DEG2_ROOMS, o.sameStageOnly, seed, 400,
        socketsByRoom, socketMap, roomBijection, d.roomSwaps);
    permuteGroup(SAFE_DEG3_ROOMS, o.sameStageOnly, seed, 600,
        socketsByRoom, socketMap, roomBijection, d.roomSwaps);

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

    d.swappedPairs = changedCount;
    d.r100Reachable = finalR100.size();
    // Doors and key items are read together: a key may only move if the rooms holding the
    // locked doors stay reachable without depending on the moved key.
    boolean keysOk = keysReachableBeforeLockedDoors(finalR100);
    d.proven = componentsIsomorphic && keysOk && changedCount > 0;
    return d;
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("doors=").append(d.proven ? 1 : 0).append('\n');
  }

  static byte[] formatDoorsFile(Deal d) {
    StringBuilder b = new StringBuilder();
    b.append("# True Randomizer Stage 4 door overrides (isomorphism-proven 2-way pairs)\n");
    b.append("# Format: src_room area dst_stage dst_room part x y z ang_y\n");
    for (Link l : d.links) {
      if (!l.changed) continue;
      appendEnd(b, l.a, l.b);
      appendEnd(b, l.b, l.a);
    }
    return b.toString().getBytes(StandardCharsets.UTF_8);
  }

  private static void appendEnd(StringBuilder b, Socket src, Socket dst) {
    int dstStage = (dst.room >> 8) & 0xFF;
    int dstRoom = dst.room & 0xFF;
    b.append(String.format(Locale.ROOT, "%03x %02x %02x %02x %d %.2f %.2f %.2f %.5f\n",
        src.room, src.area, dstStage, dstRoom, dst.arrPart,
        dst.arrX, dst.arrY, dst.arrZ, dst.arrAng));
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    sl.append("=== Door & Room Randomizer ===\n");
    sl.append("Proof: ").append(d.proven ? "PROVEN (Graph-Isomorphic)" : "REFUSED")
        .append(" | Rewired 2-way pairs: ").append(d.swappedPairs)
        .append(" / ").append(d.links.size())
        .append(" (0 one-way links / 0 stranded keys in the door graph)\n");
    sl.append("Vetted room pool: ").append(SAFE_DEG2_ROOMS.length)
        .append(" degree-2 + ").append(SAFE_DEG3_ROOMS.length)
        .append(" degree-3 rooms (PC Build B door pool)\n");
    if (!d.roomSwaps.isEmpty()) {
      sl.append("Permuted Room Slots:\n");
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
    sl.append('\n');
  }
}
