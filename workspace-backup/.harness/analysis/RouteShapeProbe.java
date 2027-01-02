package com.ast.re4decomp;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Scratch: route-shape numbers for the vanilla-scale stage-6 target. Compares the legacy
 * Campaign route, the current PC route, and the US catalog room counts per stage. */
public class RouteShapeProbe {
  public static void main(String[] args) {
    // Stage counts from the catalog+transitions room set.
    Set<Integer> all = new HashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    for (int[] t : DoorParity.TRANSITIONS) { all.add(t[0]); all.add(t[1]); }
    int[] perStage = new int[4];
    for (int r : all) perStage[Math.min(3, r >> 8)]++;
    System.out.println("US rooms total=" + all.size() + " stage1=" + perStage[1]
        + " stage2=" + perStage[2] + " stage3=" + perStage[3]);

    int legacySeeds = args.length > 0 ? Integer.parseInt(args[0]) : 10;
    System.out.println("\nlegacy Campaign (same-stage) per seed:");
    for (int s = 0; s < legacySeeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      o.enabled = true;
      o.sameStageOnly = true;
      DoorShuffle.Deal d = DoorShuffle.generate(s, o);
      if (!d.proven) { System.out.println("  seed " + s + " REFUSED"); continue; }
      Set<Integer> route = new HashSet<>();
      route.addAll(d.mainCorridors); route.addAll(d.villagePath);
      route.addAll(d.castlePath); route.addAll(d.islandPath);
      System.out.println("  seed " + s + " selected=" + d.selectedRoomCount + "/" + d.eligibleRoomCount
          + " budget=" + d.pathBudget
          + " mainCorridors=" + d.mainCorridors.size()
          + " village=" + d.villagePath.size() + " castle=" + d.castlePath.size()
          + " island=" + d.islandPath.size() + " union=" + route.size()
          + " mandatory=" + d.mandatoryRooms.size()
          + " links=" + d.links.size()
          + " toArena=" + (d.pathFrom(0x100, 0x332, -1).size() - 1) + " hops");
    }

    System.out.println("\nPC route (stage 5) per seed:");
    int pcSeeds = args.length > 1 ? Integer.parseInt(args[1]) : 10;
    for (int s = 0; s < pcSeeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      o.enabled = true;
      o.sameStageOnly = false;
      DoorShuffle.Deal d = DoorShuffle.generate(s, o);
      if (!d.proven) { System.out.println("  seed " + s + " REFUSED"); continue; }
      System.out.println("  seed " + s + " selected=" + d.selectedRoomCount + "/" + d.eligibleRoomCount
          + " budget=" + d.pathBudget + " pool=" + d.routePoolSize
          + " links=" + d.links.size() + " branches=" + d.secondaryBranchCount
          + " mandatory=" + d.mandatorySegmentCount
          + " toArena=" + (d.pathFrom(0x100, 0x332, -1).size() - 1) + " hops");
    }
  }
}
