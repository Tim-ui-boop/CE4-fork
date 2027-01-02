package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Scratch: compare the legacy Campaign deal with the PC pipeline deal. */
public class DealProbe {
  static Set<Integer> reach(Map<Integer, Set<Integer>> adj, int start) {
    Set<Integer> seen = new HashSet<>();
    java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
    seen.add(start);
    q.add(start);
    while (!q.isEmpty()) {
      int here = q.remove();
      for (int next : adj.getOrDefault(here, java.util.Collections.emptySet()))
        if (seen.add(next)) q.add(next);
    }
    return seen;
  }

  static void report(String label, DoorShuffle.Deal deal) {
    int changed = 0, unchanged = 0;
    for (DoorShuffle.Link l : deal.links) {
      if (l.changed) changed++; else unchanged++;
    }
    Map<Integer, Integer> deg = new TreeMap<>();
    for (DoorShuffle.VanillaEdge e : deal.vanillaEdges) {
      deg.merge(e.from.room, 1, Integer::sum);
    }
    Map<Integer, Set<Integer>> adj = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges);
    Set<Integer> fromStart = reach(adj, 0x100);
    // sockets of rooms not in the deal
    Set<Integer> dealRooms = new java.util.TreeSet<>();
    for (DoorShuffle.Link l : deal.links) { dealRooms.add(l.a.room); dealRooms.add(l.b.room); }
    for (DoorShuffle.VanillaEdge e : deal.vanillaEdges) { dealRooms.add(e.from.room); dealRooms.add(e.to.room); }
    System.out.println(label + ": links=" + deal.links.size() + " changed=" + changed + " unchanged=" + unchanged
        + " vanillaEdges=" + deal.vanillaEdges.size() + " rooms=" + dealRooms.size()
        + " reachFromR100=" + fromStart.size() + " proved=" + deal.proven
        + " swappedPairs=" + deal.swappedPairs);
    if (!deg.isEmpty()) {
      StringBuilder b = new StringBuilder("  vanillaEdge from-rooms (room:count): ");
      for (Map.Entry<Integer, Integer> e : deg.entrySet())
        b.append(String.format("r%03x:%d ", e.getKey(), e.getValue()));
      System.out.println(b);
    }
    Set<Integer> missing = new java.util.TreeSet<>(dealRooms);
    missing.removeAll(fromStart);
    if (!missing.isEmpty()) {
      StringBuilder b = new StringBuilder("  NOT reachable from r100: ");
      for (int r : missing) b.append(String.format("r%03x ", r));
      System.out.println(b);
    }
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 3;
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      DoorShuffle.Deal legacy = DoorShuffle.generate(s, o);
      report("legacy seed " + s, legacy);
    }
    for (int s = 0; s < seeds; s++) {
      DoorState state = PcDoorRoute.poolState();
      java.util.Random random = new java.util.Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = -1;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
      sec.mainPathLength = -1;
      sec.maxStraightPaths = 4;
      state.createSecondaryPaths(sec);
      DoorShuffle.Deal pc = PcDoorRoute.toDeal(state);
      report("pc seed " + s, pc);
    }
  }
}
