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
import java.util.TreeMap;
import java.util.TreeSet;

/** Scratch: PC pipeline on the full catalog state with CE4-style socket filtering.
 * Usage: PcFilterExp [seeds] [straight] [mainLen] [verbose] */
public class PcFilterExp {
  static String names(Iterable<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }

  static Map<Integer, List<Integer>> doorAreas() {
    Map<Integer, List<Integer>> m = new LinkedHashMap<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      m.computeIfAbsent(p.roomA, k -> new ArrayList<>()).add(p.areaA);
      m.computeIfAbsent(p.roomB, k -> new ArrayList<>()).add(p.areaB);
    }
    return m;
  }

  static void block(DoorState state, int room, int area) {
    DoorState.Room r = state.room(room);
    if (r == null) return;
    for (DoorState.Door d : new ArrayList<>(r.available))
      if (d.area == area) {
        r.available.remove(d);
        if (!r.blocked.contains(d)) r.blocked.add(d);
      }
  }

  static void holdPair(DoorState state, int room, int area) {
    DoorState.Room r = state.room(room);
    if (r == null) return;
    for (DoorState.Door d : new ArrayList<>(r.available)) {
      if (d.area != area) continue;
      DoorState.Door van = state.vanilla(d);
      r.available.remove(d);
      if (!r.blocked.contains(d)) r.blocked.add(d);
      if (van != null && van != d) {
        DoorState.Room v = state.room(van.room);
        v.available.remove(van);
        if (!v.blocked.contains(van)) v.blocked.add(van);
      }
    }
  }

  static DoorState build(boolean blockIgnored, boolean deg1, List<int[]> holds) {
    DoorState state = DoorState.fromCatalog();
    Map<Integer, List<Integer>> doors = doorAreas();
    if (deg1)
      for (Map.Entry<Integer, List<Integer>> e : doors.entrySet())
        if (e.getValue().size() <= 1) state.room(e.getKey()).singleDoor = true;
    if (blockIgnored) {
      for (Map.Entry<Integer, List<Integer>> e : doors.entrySet()) {
        int room = e.getKey();
        for (int area : e.getValue()) {
          if (DoorParity.ignoredSource(room, area)) holdPair(state, room, area);
          else if (DoorParity.noReturn(room, area)) holdPair(state, room, area);
        }
      }
    }
    if (holds != null)
      for (int[] h : holds) holdPair(state, h[0], h[1]);
    return state;
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 20;
    int straight = args.length > 1 ? Integer.parseInt(args[1]) : 4;
    int mainLen = args.length > 2 ? Integer.parseInt(args[2]) : -1;
    boolean verbose = args.length > 3 && args[3].equals("v");
    Map<String, Integer> reasons = new TreeMap<>();
    Map<String, Integer> lostTally = new TreeMap<>();
    int ok = 0, refused = 0, toDealFail = 0;
    long changedSum = 0, pathSum = 0; int minPath = Integer.MAX_VALUE, maxPath = 0;
    for (int s = 0; s < seeds; s++) {
      DoorState state = PcDoorRoute.filteredState();
      Random random = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = mainLen;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
      sec.mainPathLength = mainLen;
      sec.maxStraightPaths = straight;
      DoorState.SecondaryResult secr = state.createSecondaryPaths(sec);
      DoorShuffle.Deal deal;
      try {
        deal = PcDoorRoute.toDeal(state);
      } catch (DoorShuffle.InvalidRoute e) {
        toDealFail++;
        reasons.merge("toDeal: " + e.getMessage().replaceAll("r[0-9a-f]+", "rX"), 1, Integer::sum);
        continue;
      }
      pathSum += sr.pathRoomIds.size();
      minPath = Math.min(minPath, sr.pathRoomIds.size()); maxPath = Math.max(maxPath, sr.pathRoomIds.size());
      changedSum += deal.swappedPairs;
      try {
        PcDoorRoute.validate(deal);
        ok++;
      } catch (DoorShuffle.InvalidRoute e) {
        refused++;
        reasons.merge(e.getMessage().replaceAll("r[0-9a-f]{1,3}(:[0-9a-f]+)?", "rX"), 1, Integer::sum);
        if (e.getMessage().startsWith("Not a PC"))
          System.out.println("seed " + s + " pair: " + e.getMessage() + " | anchorRecovery="
              + sr.anchorRecoveryLinks + " requiredLinks=" + sr.requiredLinks + " branches="
              + secr.branchesCompleted + " single=" + secr.cleanupSingleDoorLinks + " orphans="
              + secr.orphanLinks + "/" + secr.orphanUnresolved);
        if (e.getMessage().startsWith("Lost room")) {
          Set<Integer> lost = lostRooms(deal);
          for (int r : lost) lostTally.merge(String.format("r%03x", r), 1, Integer::sum);
        }
        if (verbose && refused <= 6) {
          System.out.println(String.format("seed %d: path=%d end=r%03x changed=%d branches=%d cleanup=%d/%d/%d -> %s",
              s, sr.pathRoomIds.size(), sr.selectedEndRoom, deal.swappedPairs,
              secr.branchesCompleted, secr.cleanupSingleDoorLinks, secr.cleanupPairLinks,
              secr.cleanupSelfLinks, e.getMessage()));
          System.out.println("  path: " + names(sr.pathRoomIds));
          detail(deal, state);
        }
      }
    }
    System.out.println("seeds=" + seeds + " straight=" + straight + " mainLen=" + mainLen
        + " -> ok=" + ok + " refused=" + refused + " toDealFail=" + toDealFail
        + " avgPath=" + String.format("%.1f", pathSum / (double) (ok + refused)) + " minPath=" + minPath + " maxPath=" + maxPath
        + " avgChanged=" + String.format("%.1f", changedSum / (double) (ok + refused)));
    for (Map.Entry<String, Integer> e : reasons.entrySet())
      System.out.println("   " + e.getValue() + " x " + e.getKey());
    System.out.println("  lost-room tally: " + lostTally);
  }

  static Set<Integer> lostRooms(DoorShuffle.Deal deal) {
    Set<Integer> all = new TreeSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    Map<Integer, Set<Integer>> act = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges, deal.mirrors);
    for (int[] t : DoorParity.TRANSITIONS)
      act.computeIfAbsent(t[0], k -> new HashSet<>()).add(t[1]);
    Set<Integer> fwd = DoorShuffle.reachableFrom(act, 0x100);
    Map<Integer, Set<Integer>> rev = new HashMap<>();
    for (Map.Entry<Integer, Set<Integer>> e : act.entrySet())
      for (int to : e.getValue()) rev.computeIfAbsent(to, k -> new HashSet<>()).add(e.getKey());
    Set<Integer> back = DoorShuffle.reachableFrom(rev, 0x100);
    Set<Integer> lost = new TreeSet<>();
    for (int r : all) if (!fwd.contains(r) || !back.contains(r)) lost.add(r);
    return lost;
  }

  static void detail(DoorShuffle.Deal deal, DoorState state) {
    Set<Integer> all = new TreeSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    Map<Integer, Set<Integer>> act = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges, deal.mirrors);
    for (int[] t : DoorParity.TRANSITIONS)
      act.computeIfAbsent(t[0], k -> new HashSet<>()).add(t[1]);
    Set<Integer> reach = new HashSet<>();
    java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
    reach.add(0x100);
    q.add(0x100);
    while (!q.isEmpty()) {
      int here = q.remove();
      for (int next : act.getOrDefault(here, java.util.Collections.emptySet()))
        if (reach.add(next)) q.add(next);
    }
    Set<Integer> lost = new TreeSet<>(all);
    lost.removeAll(reach);
    System.out.println("  not reachable: " + names(lost));
    StringBuilder b = new StringBuilder();
    for (DoorShuffle.VanillaEdge e : deal.vanillaEdges)
      if (lost.contains(e.from.room) || lost.contains(e.to.room))
        b.append(String.format(" r%03x:%d->r%03x", e.from.room, e.from.area, e.to.room));
    System.out.println("  boundary vanillaEdges:" + b);
  }
}
