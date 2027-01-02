package com.ast.re4decomp;

import java.util.List;

/** Scratch: find the seeds with the shortest r100 -> r332 chain and print the links. */
public class ShortestArenaProbe {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 200;
    int best = 999, bestSeed = -1;
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Deal d = DoorShuffle.generate(s, new DoorShuffle.Options());
      if (!d.proven) continue;
      List<Integer> p = d.pathFrom(0x100, 0x332, -1);
      if (!p.isEmpty() && p.size() - 1 < best) { best = p.size() - 1; bestSeed = s; }
    }
    DoorShuffle.Deal d = DoorShuffle.generate(bestSeed, new DoorShuffle.Options());
    List<Integer> p = d.pathFrom(0x100, 0x332, -1);
    System.out.println("shortest seed " + bestSeed + ": " + (p.size() - 1) + " hops");
    for (int i = 0; i < p.size(); i++) {
      if (i == 0) { System.out.print(String.format("r%03x", p.get(i))); continue; }
      int a = p.get(i - 1), c = p.get(i);
      String how = "";
      for (DoorShuffle.Link l : d.links)
        if ((l.a.room == a && l.b.room == c) || (l.b.room == a && l.a.room == c))
          how = String.format("link %s r%03x:%d <-> r%03x:%d", l.changed ? "CHANGED" : "kept",
              l.a.room, l.a.area, l.b.room, l.b.area);
      for (DoorShuffle.VanillaEdge e : d.vanillaEdges)
        if (e.from.room == a && e.to.room == c)
          how = String.format("vanilla one-way r%03x:%d -> r%03x:%d", e.from.room, e.from.area, e.to.room, e.to.area);
      System.out.println(String.format("  r%03x -> r%03x: %s", a, c, how));
    }
    // How is r331 attached? Find its link and the vanilla r331:1<->r332:0 pair.
    for (DoorShuffle.Link l : d.links)
      if (l.a.room == 0x331 || l.b.room == 0x331 || l.a.room == 0x332 || l.b.room == 0x332)
        System.out.printf("  r331/r332 link %s r%03x:%d <-> r%03x:%d%n", l.changed ? "CHANGED" : "kept",
            l.a.room, l.a.area, l.b.room, l.b.area);
  }
}
