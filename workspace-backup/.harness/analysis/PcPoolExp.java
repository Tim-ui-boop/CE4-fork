package com.ast.re4decomp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/** Scratch experiment: run the PC 174/176 pipeline over candidate pools and report gate results. */
public class PcPoolExp {
  static String names(Iterable<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }

  static Set<Integer> allCatalogRooms() {
    Set<Integer> all = new LinkedHashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    return all;
  }

  static Set<Integer> seamRooms() {
    Set<Integer> s = new LinkedHashSet<>();
    for (int r : DoorParity.SEAM_ROOMS) s.add(r);
    return s;
  }

  static Set<Integer> poolByName(String name) {
    Set<Integer> raw = PcDoorRoute.poolRooms();
    Set<Integer> all = allCatalogRooms();
    if (name.equals("raw")) return raw;
    if (name.equals("all")) return all;
    if (name.equals("raw+seam")) {
      Set<Integer> p = new LinkedHashSet<>(raw);
      p.addAll(seamRooms());
      p.retainAll(all);
      return p;
    }
    if (name.equals("corridor")) {
      // The legacy drawable corridor pool plus the pipeline start/end rooms.
      Set<Integer> p = new LinkedHashSet<>();
      for (int r : DoorParity.DRAWN_REGULAR) p.add(r);
      for (int r : DoorParity.DRAWN_DIRECTIONAL) p.add(r);
      p.add(0x100); p.add(0x11F); p.add(0x212);
      return p;
    }
    throw new IllegalArgumentException(name);
  }

  static void run(String name, int seeds, int straight, int mainPathLength) {
    Set<Integer> pool = poolByName(name);
    int ok = 0, refused = 0, proofFail = 0;
    Map<String, Integer> reasons = new TreeMap<>();
    double changedSum = 0;
    for (int s = 0; s < seeds; s++) {
      DoorState state = DoorState.fromCatalogPool(pool);
      Random random = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = mainPathLength;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
      sec.mainPathLength = mainPathLength;
      sec.maxStraightPaths = straight;
      state.createSecondaryPaths(sec);
      DoorShuffle.Deal deal;
      int changed = 0;
      try {
        deal = PcDoorRoute.toDeal(state);
      } catch (DoorShuffle.InvalidRoute e) {
        proofFail++;
        reasons.merge("toDeal: " + e.getMessage(), 1, Integer::sum);
        continue;
      }
      for (DoorShuffle.Link l : deal.links) if (l.changed) changed++;
      changedSum += changed;
      try {
        PcDoorRoute.validate(deal);
        ok++;
      } catch (DoorShuffle.InvalidRoute e) {
        refused++;
        String msg = e.getMessage().replaceAll("r[0-9a-f]{1,3}", "rX");
        reasons.merge(msg, 1, Integer::sum);
      }
    }
    System.out.println("=== pool=" + name + " (" + pool.size() + " rooms) seeds=" + seeds
        + " straight=" + straight + " mainPathLength=" + mainPathLength
        + " -> ok=" + ok + " refused=" + refused + " toDealFail=" + proofFail
        + " avgChanged=" + String.format("%.1f", changedSum / Math.max(1, ok + refused)));
    for (Map.Entry<String, Integer> e : reasons.entrySet())
      System.out.println("   " + e.getValue() + " x " + e.getKey());
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 20;
    for (String name : new String[]{"corridor", "raw", "raw+seam", "all"}) {
      run(name, seeds, 4, -1);
    }
  }
}
