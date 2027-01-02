package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Read-only probe: run the stage-3 PC door pipeline on the US pool and measure the result.
 * Prints changed pairs, rooms reachable from r100 and how many catalog rooms are lost. */
public class PcPipelineProbe {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 20;
    Set<Integer> pool = new LinkedHashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      for (int room : new int[]{p.roomA, p.roomB}) {
        if (DoorParity.isRegular(room) || DoorParity.isSingle(room) || DoorParity.isOneWay(room))
          pool.add(room);
      }
    }
    System.out.println("PC-row pool rooms: " + pool.size());

    int accepted = 0;
    long changedTotal = 0;
    long reachTotal = 0;
    long lostTotal = 0;
    for (int seed = 1; seed <= seeds; seed++) {
      DoorState s = DoorState.fromCatalogPool(pool);
      Random rnd = new Random(seed * 0x9E3779B1L);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(rnd);
      so.enableKeyItemRequired = true;
      so.mainPathLength = -1;
      DoorState.ShuffledResult sr = s.createShuffledPath(so);
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(rnd);
      sec.enableKeyItemRequired = true;
      sec.mainPathLength = -1;
      sec.maxStraightPaths = 4;
      DoorState.SecondaryResult secr = s.createSecondaryPaths(sec);

      int changed = s.changedDoors().size();
      // directed graph over every catalog room from the state's destination map
      Map<Integer, Set<Integer>> adj = new HashMap<>();
      Set<Integer> rooms = new LinkedHashSet<>();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        rooms.add(p.roomA);
        rooms.add(p.roomB);
        adj.computeIfAbsent(p.roomA, k -> new HashSet<>()).add(p.roomB);
        adj.computeIfAbsent(p.roomB, k -> new HashSet<>()).add(p.roomA);
      }
      // rebuild from final destinations: every door points at its destination
      Map<Integer, Set<Integer>> finalAdj = new HashMap<>();
      for (int room : rooms) finalAdj.put(room, new HashSet<>());
      for (DoorState.Door d : s.doors()) {
        DoorState.Door t = s.destination(d);
        int target = t == null ? d.vanilla.room : t.room;
        finalAdj.get(d.room).add(target);
      }
      // doors outside the state keep their catalog partner
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        boolean inA = s.find(p.roomA, p.areaA) != null;
        boolean inB = s.find(p.roomB, p.areaB) != null;
        if (!inA) finalAdj.get(p.roomA).add(p.roomB);
        if (!inB) finalAdj.get(p.roomB).add(p.roomA);
      }
      for (int[] t : DoorParity.TRANSITIONS)
        finalAdj.computeIfAbsent(t[0], k -> new HashSet<>()).add(t[1]);
      Set<Integer> reach = bfs(finalAdj, 0x100);
      int lost = 0;
      for (int room : rooms) if (!reach.contains(room)) lost++;
      boolean ok = lost == 0 && sr.failedFinalRoomDoor == 0 && sr.failedEndRoomDoor == 0
          && secr.branchesCompleted >= 0;
      if (ok) accepted++;
      changedTotal += changed;
      reachTotal += reach.size();
      lostTotal += lost;
      if (seed <= 3) {
        StringBuilder pb = new StringBuilder();
        for (int r : sr.pathRoomIds) pb.append(String.format(" r%03x", r));
        System.out.println("  path:" + pb);
        System.out.println(String.format(
            "  eligible=%d target=%d protected=%d anchors=%d skipMiss=%d skipNoDoor=%d anchorLinks=%d failedNoDoor=%d lastRemain=%d quarantineDeps=%d requiredLinks=%d failedFinal=%d failedEnd=%d",
            sr.eligibleRoomCount, sr.targetPathLength, sr.protectedCriticalRooms, sr.forcedAnchors,
            sr.destinationSkippedMissingDoor, sr.destinationSkippedNoDoor, sr.anchorRecoveryLinks,
            sr.failedNoAvailableDoor, sr.lastRemainingRoom, sr.quarantinedDependents,
            sr.requiredLinks, sr.failedFinalRoomDoor, sr.failedEndRoomDoor));
        System.out.println("  cleanup=" + (sr.cleanup == null ? "null" : ("deps=" + sr.cleanup.dependencyDoorsRemoved + " pruned=" + sr.cleanup.prunedRooms)));
      }
      if (seed <= 5 || !ok) {
        System.out.println(String.format(
            "seed %d: path=%d links=%d changed=%d reach=%d/%d lost=%d end=r%03x"
                + " secBranches=%d cleanup=%d/%d self=%d failedFinal=%d failedEnd=%d",
            seed, sr.pathRoomIds.size(), sr.mainPathLinks, changed, reach.size(), rooms.size(), lost,
            sr.selectedEndRoom, secr.branchesCompleted, secr.cleanupPairLinks,
            secr.cleanupSingleDoorLinks, secr.cleanupSelfLinks, sr.failedFinalRoomDoor,
            sr.failedEndRoomDoor));
      }
    }
    System.out.println("seeds=" + seeds + " accepted=" + accepted
        + " avgChanged=" + (changedTotal / (double) seeds)
        + " avgReach=" + (reachTotal / (double) seeds) + " avgLost=" + (lostTotal / (double) seeds));
  }

  private static Set<Integer> bfs(Map<Integer, Set<Integer>> adj, int start) {
    Set<Integer> seen = new HashSet<>();
    List<Integer> q = new ArrayList<>();
    if (!adj.containsKey(start)) return seen;
    seen.add(start);
    q.add(start);
    for (int i = 0; i < q.size(); i++) {
      for (int v : adj.get(q.get(i))) if (seen.add(v)) q.add(v);
    }
    return seen;
  }
}
