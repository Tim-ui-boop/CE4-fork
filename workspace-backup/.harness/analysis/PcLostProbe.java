package com.ast.re4decomp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/** Scratch: run the PC pipeline on the raw pool and detail which rooms the graph loses. */
public class PcLostProbe {
  static String names(Set<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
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

  static Set<Integer> reverseReach(Map<Integer, Set<Integer>> adj, int target, Set<Integer> nodes) {
    Map<Integer, Set<Integer>> rev = new HashMap<>();
    for (Map.Entry<Integer, Set<Integer>> e : adj.entrySet())
      for (int v : e.getValue()) rev.computeIfAbsent(v, k -> new HashSet<>()).add(e.getKey());
    return reach(rev, target);
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 5;
    Set<Integer> pool = new LinkedHashSet<>(PcDoorRoute.poolRooms());
    int start = 1;
    if (args.length > 1 && args[1].equals("all")) {
      pool.clear();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { pool.add(p.roomA); pool.add(p.roomB); }
      start = 2;
    }
    for (int i = start; i < args.length; i++) {
      int r = Integer.parseInt(args[i].replace("r", ""), 16);
      pool.remove(r);
    }
    System.out.println("pool=" + pool.size());
    Set<Integer> allRooms = new TreeSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { allRooms.add(p.roomA); allRooms.add(p.roomB); }
    Map<Integer, Integer> failures = new HashMap<>();
    for (int s = 0; s < seeds; s++) {
      DoorState state = DoorState.fromCatalogPool(pool);
      Random random = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = -1;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
      sec.mainPathLength = -1;
      sec.maxStraightPaths = 4;
      state.createSecondaryPaths(sec);
      DoorShuffle.Deal deal = PcDoorRoute.toDeal(state);
      Map<Integer, Set<Integer>> old = DoorShuffle.buildAdj(new java.util.ArrayList<>(deal.links));
      // old must be built from the catalog, not the deal
      Map<Integer, Set<Integer>> oldAdj = new HashMap<>();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        oldAdj.computeIfAbsent(p.roomA, k -> new HashSet<>()).add(p.roomB);
        oldAdj.computeIfAbsent(p.roomB, k -> new HashSet<>()).add(p.roomA);
      }
      for (int[] t : DoorParity.TRANSITIONS) {
        oldAdj.computeIfAbsent(t[0], k -> new HashSet<>()).add(t[1]);
        oldAdj.computeIfAbsent(t[1], k -> new HashSet<>()).add(t[0]);
      }
      Map<Integer, Set<Integer>> act = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges);
      for (int[] t : DoorParity.TRANSITIONS)
        act.computeIfAbsent(t[0], k -> new HashSet<>()).add(t[1]);
      Set<Integer> fromStart = reach(act, 0x100);
      Set<Integer> toStart = reverseReach(act, 0x100, allRooms);
      Set<Integer> notReached = new TreeSet<>(allRooms);
      notReached.removeAll(fromStart);
      Set<Integer> notBack = new TreeSet<>(allRooms);
      notBack.removeAll(toStart);
      boolean ok;
      try {
        PcDoorRoute.validate(deal);
        ok = true;
      } catch (DoorShuffle.InvalidRoute e) {
        ok = false;
      }
      System.out.println(String.format("seed=%d path=%d end=r%03x changed=%d proved=%s", s,
          sr.pathRoomIds.size(), sr.selectedEndRoom, deal.swappedPairs, ok));
      System.out.println(String.format(
          "  sr: eligible=%d target=%d prot=%d anchors=%d skipMiss=%d skipNoDoor=%d anchorRec=%d"
              + " failedNoDoor=%d lastRemain=%d quarantineDeps=%d required=%d failedFinal=%d failedEnd=%d",
          sr.eligibleRoomCount, sr.targetPathLength, sr.protectedCriticalRooms, sr.forcedAnchors,
          sr.destinationSkippedMissingDoor, sr.destinationSkippedNoDoor, sr.anchorRecoveryLinks,
          sr.failedNoAvailableDoor, sr.lastRemainingRoom, sr.quarantinedDependents,
          sr.requiredLinks, sr.failedFinalRoomDoor, sr.failedEndRoomDoor));
      System.out.println("  path: " + names(new TreeSet<>(sr.pathRoomIds)));
      if (!ok && s < seeds) {
        System.out.println("  not reachable from r100: " + names(notReached));
        System.out.println("  cannot reach r100:     " + names(notBack));
        // which untouched doors point into a drawn room?
        StringBuilder b = new StringBuilder();
        for (DoorShuffle.VanillaEdge e : deal.vanillaEdges) {
          if (notReached.contains(e.from.room) || notBack.contains(e.from.room))
            b.append(String.format(" r%03x:%d->r%03x", e.from.room, e.from.area, e.to.room));
        }
        System.out.println("  boundary vanillaEdge from lost rooms:" + b);
      }
    }
  }
}
