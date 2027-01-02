package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/** Scratch: decompose the short route to the final arena — link-only BFS vs. with the
 * anchor-shuffled transitions, and which transitions appear on the shortest paths. */
public class RouteLengthProbe2 {
  static Map<Integer, List<Integer>> adj(DoorShuffle.Deal d, boolean transitions) {
    Map<Integer, List<Integer>> exits = new LinkedHashMap<>();
    for (DoorShuffle.Link l : d.links) {
      exits.computeIfAbsent(l.a.room, k -> new ArrayList<>()).add(l.b.room);
      exits.computeIfAbsent(l.b.room, k -> new ArrayList<>()).add(l.a.room);
    }
    for (DoorShuffle.VanillaEdge e : d.vanillaEdges)
      exits.computeIfAbsent(e.from.room, k -> new ArrayList<>()).add(e.to.room);
    for (DoorShuffle.Mirror m : d.mirrors)
      exits.computeIfAbsent(m.from.room, k -> new ArrayList<>()).add(m.to.room);
    if (transitions) {
      for (int i = 0; i < DoorParity.TRANSITIONS.length; i++) {
        int to = d.anchorDest == null ? DoorParity.TRANSITIONS[i][1]
            : DoorAnchors.ALL[d.anchorDest[i]].dstRoom;
        exits.computeIfAbsent(DoorParity.TRANSITIONS[i][0], k -> new ArrayList<>()).add(to);
      }
    }
    return exits;
  }
  static List<Integer> bfs(Map<Integer, List<Integer>> exits, int from, int to) {
    Map<Integer, Integer> prev = new HashMap<>();
    List<Integer> q = new ArrayList<>();
    prev.put(from, -1);
    q.add(from);
    for (int qi = 0; qi < q.size(); qi++) {
      int here = q.get(qi);
      if (here == to) break;
      for (int next : exits.getOrDefault(here, java.util.Collections.emptyList())) {
        if (!prev.containsKey(next)) { prev.put(next, here); q.add(next); }
      }
    }
    if (!prev.containsKey(to)) return java.util.Collections.emptyList();
    List<Integer> path = new ArrayList<>();
    for (Integer r = to; r != null && r != -1; r = prev.get(r)) path.add(r);
    java.util.Collections.reverse(path);
    return path;
  }
  static boolean isTransition(int a, int b, DoorShuffle.Deal d) {
    for (int i = 0; i < DoorParity.TRANSITIONS.length; i++) {
      int to = d.anchorDest == null ? DoorParity.TRANSITIONS[i][1]
          : DoorAnchors.ALL[d.anchorDest[i]].dstRoom;
      if (DoorParity.TRANSITIONS[i][0] == a && to == b) return true;
    }
    return false;
  }
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 200;
    int roomTarget = args.length > 1 ? Integer.parseInt(args[1]) : 0;
    int[] linkOnly = new int[6], withAnchors = new int[6];
    int hopSeeds = 0, hopSum = 0, under15WithLinksOnly = 0;
    Map<String, Integer> hops = new LinkedHashMap<>();
    int multiLinks = 0;
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      o.minimumRooms = roomTarget;
      DoorShuffle.Deal d = DoorShuffle.generate(s, o);
      if (!d.proven) continue;
      List<Integer> p0 = bfs(adj(d, false), 0x100, 0x332);
      List<Integer> p1 = bfs(adj(d, true), 0x100, 0x332);
      int d0 = p0.isEmpty() ? -1 : p0.size() - 1;
      int d1 = p1.isEmpty() ? -1 : p1.size() - 1;
      if (d0 >= 0) { linkOnly[bucket(d0)]++; if (d0 <= 15) under15WithLinksOnly++; }
      if (d1 >= 0) withAnchors[bucket(d1)]++;
      if (d1 < d0) {
        hopSeeds++;
        hopSum += d0 - d1;
        for (int i = 1; i < p1.size(); i++)
          if (isTransition(p1.get(i - 1), p1.get(i), d))
            hops.merge(String.format("r%03x->r%03x", p1.get(i - 1), p1.get(i)), 1, Integer::sum);
      }
      // count room pairs with more than one link between them (visible loops)
      Map<String, Integer> pair = new HashMap<>();
      for (DoorShuffle.Link l : d.links) {
        int a = Math.min(l.a.room, l.b.room), b = Math.max(l.a.room, l.b.room);
        pair.merge(a + ":" + b, 1, Integer::sum);
      }
      for (int v : pair.values()) if (v > 1) multiLinks++;
    }
    System.out.println("seeds=" + seeds + " roomTarget=" + roomTarget);
    System.out.println("  link-only distance r100->r332: " + java.util.Arrays.toString(linkOnly)
        + " (<=15 rooms: " + under15WithLinksOnly + "/" + seeds + ")");
    System.out.println("  with anchor transitions:      " + java.util.Arrays.toString(withAnchors));
    System.out.println("  seeds where an anchor hop shortens the path: " + hopSeeds
        + " (avg saved " + (hopSeeds == 0 ? 0 : hopSum / hopSeeds) + " rooms)");
    System.out.println("  anchor hops used: " + hops);
    System.out.println("  room pairs with more than one door between them: " + multiLinks);
  }
  static int bucket(int d) {
    if (d <= 5) return 0;
    if (d <= 10) return 1;
    if (d <= 15) return 2;
    if (d <= 20) return 3;
    if (d <= 30) return 4;
    return 5;
  }
}
