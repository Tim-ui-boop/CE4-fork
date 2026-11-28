package com.ast.re4decomp;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Door & Room Randomizer (True Randomizer Stage 4).
 *
 * <p>Performs connectivity-preserving 2-way pair swaps on the 89 retail-verified
 * bidirectional GameCube door pairs in DoorCatalog. Every swap preserves strict 2-way
 * symmetry (zero new one-way traps) and is verified by a BFS reachability proof before
 * writing randomizer/doors.txt for runtime/randomizer_doors.cpp (patch 0264).
 */
final class DoorShuffle {
  static final class Options {
    boolean enabled = false; // opt-in by default; user toggles Doors on in the True Randomizer hub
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
  }

  static final class Link {
    Socket a, b;
    Link(Socket a, Socket b) { this.a = a; this.b = b; }
  }

  static final class Deal {
    final List<Link> links = new ArrayList<>();
    int swappedPairs;
    int totalRooms;
    int r100Reachable;
    boolean proven;
  }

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

  private static Map<Integer, List<Integer>> buildAdj(List<Link> links) {
    Map<Integer, List<Integer>> adj = new HashMap<>();
    for (Link l : links) {
      adj.computeIfAbsent(l.a.room, k -> new ArrayList<>()).add(l.b.room);
      adj.computeIfAbsent(l.b.room, k -> new ArrayList<>()).add(l.a.room);
    }
    return adj;
  }

  private static Set<Integer> reachableFrom(Map<Integer, List<Integer>> adj, int start) {
    Set<Integer> vis = new HashSet<>();
    if (!adj.containsKey(start)) return vis;
    Queue<Integer> q = new ArrayDeque<>();
    vis.add(start);
    q.add(start);
    while (!q.isEmpty()) {
      int cur = q.poll();
      List<Integer> nxt = adj.get(cur);
      if (nxt == null) continue;
      for (int nb : nxt) {
        if (vis.add(nb)) q.add(nb);
      }
    }
    return vis;
  }

  private static int componentCount(Map<Integer, List<Integer>> adj, Set<Integer> allRooms) {
    Set<Integer> vis = new HashSet<>();
    int comps = 0;
    for (int r : allRooms) {
      if (vis.contains(r)) continue;
      comps++;
      vis.addAll(reachableFrom(adj, r));
    }
    return comps;
  }

  static Deal generate(long seed, Options opts) {
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();
    Set<Integer> allRooms = new LinkedHashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      // Socket A sits in roomA: another door arrives AT A using (partToA, xToA, yToA, zToA, angToA).
      Socket sa = new Socket(p.roomA, p.areaA, p.partToA, p.xToA, p.yToA, p.zToA, p.angToA);
      // Socket B sits in roomB: another door arrives AT B using (partToB, xToB, yToB, zToB, angToB).
      Socket sb = new Socket(p.roomB, p.areaB, p.partToB, p.xToB, p.yToB, p.zToB, p.angToB);
      d.links.add(new Link(sa, sb));
      allRooms.add(p.roomA);
      allRooms.add(p.roomB);
    }
    d.totalRooms = allRooms.size();
    Map<Integer, List<Integer>> baseAdj = buildAdj(d.links);
    int baseComps = componentCount(baseAdj, allRooms);
    Set<Integer> baseR100 = reachableFrom(baseAdj, 0x100);

    int n = d.links.size();
    int attempts = n * 4;
    for (int step = 0; step < attempts && n >= 2; step++) {
      int i = Math.floorMod(mix(seed * 0x9E3779B1L + step * 0x85EBCA6BL + 11L), n);
      int j = Math.floorMod(mix(seed * 0x9E3779B1L + step * 0xC2B2AE35L + 29L), n);
      if (i == j) continue;
      Link li = d.links.get(i);
      Link lj = d.links.get(j);
      if (o.sameStageOnly) {
        int stI = (li.a.room >> 8) & 0xFF;
        int stJ = (lj.a.room >> 8) & 0xFF;
        if (stI != stJ || ((li.b.room >> 8) & 0xFF) != stI || ((lj.b.room >> 8) & 0xFF) != stJ) {
          continue;
        }
      }
      // Candidate 2-way swap: (li.a <-> lj.b) and (lj.a <-> li.b)
      if (li.a.room == lj.b.room || lj.a.room == li.b.room) continue;
      Socket oldIb = li.b, oldJb = lj.b;
      li.b = oldJb;
      lj.b = oldIb;
      Map<Integer, List<Integer>> curAdj = buildAdj(d.links);
      int curComps = componentCount(curAdj, allRooms);
      if (curComps <= baseComps && reachableFrom(curAdj, 0x100).size() >= baseR100.size()) {
        d.swappedPairs++;
      } else {
        // Revert disconnecting swap
        li.b = oldIb;
        lj.b = oldJb;
      }
    }

    Map<Integer, List<Integer>> finalAdj = buildAdj(d.links);
    Set<Integer> finalR100 = reachableFrom(finalAdj, 0x100);
    d.r100Reachable = finalR100.size();
    d.proven = componentCount(finalAdj, allRooms) <= baseComps
        && finalR100.size() >= baseR100.size();
    return d;
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("doors=").append(d.proven ? 1 : 0).append('\n');
  }

  static byte[] formatDoorsFile(Deal d) {
    StringBuilder b = new StringBuilder();
    b.append("# True Randomizer Stage 4 door overrides (proven 2-way pairs)\n");
    b.append("# Format: src_room area dst_stage dst_room part x y z ang_y\n");
    for (Link l : d.links) {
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
    sl.append("Proof: ").append(d.proven ? "PROVEN" : "REFUSED")
        .append(" | Bidirectional pairs: ").append(d.links.size())
        .append(" | Swaps: ").append(d.swappedPairs)
        .append(" | r100 reachable rooms: ").append(d.r100Reachable)
        .append(" / ").append(d.totalRooms).append(" (0 one-way traps)\n");
    for (Link l : d.links) {
      sl.append(String.format(Locale.ROOT, "  - r%03x (area 0x%02x) <-> r%03x (area 0x%02x)\n",
          l.a.room, l.a.area, l.b.room, l.b.area));
    }
    sl.append('\n');
  }
}
