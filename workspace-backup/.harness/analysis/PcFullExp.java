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

/** Scratch: run the PC pipeline over a full-catalog state with catalog-degree-1 rooms marked
 * single-door (or extra holds) and report gate results. */
public class PcFullExp {
  static String names(Iterable<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }

  static Map<Integer, List<Integer>> doorCount() {
    Map<Integer, List<Integer>> m = new LinkedHashMap<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      m.computeIfAbsent(p.roomA, k -> new ArrayList<>()).add(p.areaA);
      m.computeIfAbsent(p.roomB, k -> new ArrayList<>()).add(p.areaB);
    }
    return m;
  }

  static Set<Integer> reach(Map<Integer, Set<Integer>> adj, int start) {
    Set<Integer> seen = new HashSet<>();
    java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
    if (!adj.containsKey(start)) return seen;
    seen.add(start);
    q.add(start);
    while (!q.isEmpty()) {
      int here = q.remove();
      for (int next : adj.getOrDefault(here, java.util.Collections.emptySet()))
        if (seen.add(next)) q.add(next);
    }
    return seen;
  }

  static DoorState build(String mode) {
    DoorState state = DoorState.fromCatalog();
    Map<Integer, List<Integer>> doors = doorCount();
    if (mode.contains("deg1")) {
      for (Map.Entry<Integer, List<Integer>> e : doors.entrySet())
        if (e.getValue().size() <= 1) state.room(e.getKey()).singleDoor = true;
    }
    return state;
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 20;
    String mode = args.length > 1 ? args[1] : "deg1";
    int straight = args.length > 2 ? Integer.parseInt(args[2]) : 4;
    int mainLen = args.length > 3 ? Integer.parseInt(args[3]) : -1;
    Map<String, Integer> reasons = new TreeMap<>();
    int ok = 0, refused = 0, toDealFail = 0;
    long changedSum = 0, pathSum = 0;
    for (int s = 0; s < seeds; s++) {
      DoorState state = build(mode);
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
      changedSum += deal.swappedPairs;
      try {
        PcDoorRoute.validate(deal);
        ok++;
      } catch (DoorShuffle.InvalidRoute e) {
        refused++;
        reasons.merge(e.getMessage().replaceAll("r[0-9a-f]{1,3}(:[0-9a-f]+)?", "rX"), 1, Integer::sum);
        if (refused <= 3) {
          System.out.println(String.format("seed %d: path=%d end=r%03x changed=%d branches=%d cleanup=%d/%d/%d -> %s",
              s, sr.pathRoomIds.size(), sr.selectedEndRoom, deal.swappedPairs,
              secr.branchesCompleted, secr.cleanupSingleDoorLinks, secr.cleanupPairLinks,
              secr.cleanupSelfLinks, e.getMessage()));
          System.out.println("  path: " + names(sr.pathRoomIds));
        }
      }
    }
    System.out.println("mode=" + mode + " seeds=" + seeds + " straight=" + straight + " mainLen=" + mainLen
        + " -> ok=" + ok + " refused=" + refused + " toDealFail=" + toDealFail
        + " avgPath=" + String.format("%.1f", pathSum / (double) (ok + refused))
        + " avgChanged=" + String.format("%.1f", changedSum / (double) (ok + refused)));
    for (Map.Entry<String, Integer> e : reasons.entrySet())
      System.out.println("   " + e.getValue() + " x " + e.getKey());
  }
}
