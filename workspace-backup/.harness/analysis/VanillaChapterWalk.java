package com.ast.re4decomp;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Scratch: vanilla US story walk along the chapter-end rooms (SceSetChapterEnd call sites in
 * src/st1, src/st2, src/st3) over the catalog + transition graph. Gives a vanilla playthrough
 * room count to use as the stage-6 route-length target. */
public class VanillaChapterWalk {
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
    int[] order = {
      0x100, // start
      0x106, // 1-1 end
      0x105, // 1-2 end
      0x10B, // 1-3 end
      0x117, // 2-1 end
      0x11C, // 2-2 end
      0x200, // 2-3 end
      0x204, // 3-1 end
      0x20B, // 3-2 end
      0x206, // 3-3 / 3-4 end
      0x22B, // 4-1 end
      0x21D, // 4-2 end
      0x225, // 4-3 end
      0x22A, // 4-4 end
      0x30C, // 5-1 end
      0x316, // 5-2 end
      0x31C, // 5-3 end
      0x330, // 5-4 end
      0x331, // final merchant
      0x332, // Saddler arena
    };
    Set<Integer> union = new LinkedHashSet<>();
    int steps = 0;
    for (int i = 0; i + 1 < order.length; i++) {
      List<Integer> seg = path(out, order[i], order[i + 1]);
      if (seg.isEmpty()) { System.out.println(String.format("no path r%03x -> r%03x", order[i], order[i+1])); continue; }
      System.out.println(String.format("r%03x -> r%03x: %d rooms: %s", order[i], order[i + 1],
          seg.size() - 1, names(seg)));
      for (int r : seg) union.add(r);
      steps += seg.size() - 1;
    }
    System.out.println("vanilla story walk: " + steps + " door steps, " + union.size()
        + " distinct rooms of " + rooms.size());
    List<Integer> rest = new ArrayList<>();
    for (int r : rooms) if (!union.contains(r)) rest.add(r);
    java.util.Collections.sort(rest);
    System.out.println("off-walk rooms: " + rest.size() + " " + names(rest));
  }

  static String names(List<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) b.append(String.format("r%03x ", r));
    return b.toString();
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
}
