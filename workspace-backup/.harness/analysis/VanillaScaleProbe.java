package com.ast.re4decomp;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Scratch: vanilla US route scale from the catalog door pairs plus the 15 fixed one-way
 * transitions. Reports the directed r100 -> r332 chain (shortest and a DFS story walk),
 * the room count on it and the rooms hanging off it as side branches. */
public class VanillaScaleProbe {
  public static void main(String[] args) {
    Map<Integer, Set<Integer>> out = new HashMap<>();
    Set<Integer> rooms = new HashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      rooms.add(p.roomA);
      rooms.add(p.roomB);
      out.computeIfAbsent(p.roomA, k -> new HashSet<>()).add(p.roomB);
      out.computeIfAbsent(p.roomB, k -> new HashSet<>()).add(p.roomA);
    }
    for (int[] t : DoorParity.TRANSITIONS) {
      rooms.add(t[0]);
      rooms.add(t[1]);
      out.computeIfAbsent(t[0], k -> new HashSet<>()).add(t[1]);
    }
    List<Integer> bfs = path(out, 0x100, 0x332);
    System.out.println("catalog+transition rooms: " + rooms.size());
    System.out.println("shortest r100 -> r332 rooms: " + bfs.size());
    StringBuilder sb = new StringBuilder();
    for (int r : bfs) sb.append(String.format("r%03x ", r));
    System.out.println("  " + sb);
    // Reachable count from r100.
    Set<Integer> seen = reach(out, 0x100);
    System.out.println("reachable from r100: " + seen.size());
    // Rooms not on the shortest chain (side branch candidates).
    Set<Integer> onPath = new HashSet<>(bfs);
    List<Integer> off = new ArrayList<>();
    for (int r : rooms) if (!onPath.contains(r) && seen.contains(r)) off.add(r);
    java.util.Collections.sort(off);
    System.out.println("off-chain reachable rooms: " + off.size());
    sb = new StringBuilder();
    for (int r : off) sb.append(String.format("r%03x ", r));
    System.out.println("  " + sb);
    // Degree view: rooms whose catalog degree (two-way pairs only) is 1 or 2.
    int deg1 = 0, deg2 = 0, deg3 = 0;
    for (int r : rooms) {
      int twoWayDeg = 0;
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS)
        if (p.roomA == r || p.roomB == r) twoWayDeg++;
      if (twoWayDeg == 1) deg1++;
      else if (twoWayDeg == 2) deg2++;
      else if (twoWayDeg >= 3) deg3++;
    }
    System.out.println("two-way degree: 1-door=" + deg1 + " 2-door=" + deg2 + " 3+door=" + deg3);
  }

  static List<Integer> path(Map<Integer, Set<Integer>> out, int from, int to) {
    Map<Integer, Integer> prev = new HashMap<>();
    ArrayDeque<Integer> q = new ArrayDeque<>();
    q.add(from);
    prev.put(from, -1);
    while (!q.isEmpty()) {
      int r = q.poll();
      if (r == to) break;
      for (int n : out.getOrDefault(r, java.util.Collections.emptySet())) {
        if (prev.containsKey(n)) continue;
        prev.put(n, r);
        q.add(n);
      }
    }
    List<Integer> path = new ArrayList<>();
    if (!prev.containsKey(to)) return path;
    for (int r = to; r != -1; r = prev.get(r)) path.add(0, r);
    return path;
  }

  static Set<Integer> reach(Map<Integer, Set<Integer>> out, int from) {
    Set<Integer> seen = new HashSet<>();
    ArrayDeque<Integer> q = new ArrayDeque<>();
    q.add(from);
    seen.add(from);
    while (!q.isEmpty()) {
      int r = q.poll();
      for (int n : out.getOrDefault(r, java.util.Collections.emptySet()))
        if (seen.add(n)) q.add(n);
    }
    return seen;
  }
}
