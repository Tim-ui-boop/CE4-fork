package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Scratch: print the dealt path r100 -> r332 and the links around r329/r330/r331/r332. */
public class FinalPathDump {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 5;
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Deal d = DoorShuffle.generate(s, new DoorShuffle.Options());
      System.out.println("== seed " + s + " mainTarget=" + d.pathBudget
          + " mainRooms=" + d.selectedRoomCount + " proven=" + d.proven);
      List<Integer> path = d.pathFrom(0x100, 0x332, -1);
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < path.size(); i++) {
        if (i > 0) b.append(" -> ");
        b.append(String.format("r%03x", path.get(i)));
      }
      System.out.println("  path (" + (path.size() - 1) + " hops): " + b);
      for (int i = 1; i < path.size(); i++) {
        int a = path.get(i - 1), c = path.get(i);
        String how = "";
        for (DoorShuffle.Link l : d.links)
          if ((l.a.room == a && l.b.room == c) || (l.b.room == a && l.a.room == c))
            how = String.format("link %s r%03x:%d <-> r%03x:%d (%s)", l.changed ? "CHANGED" : "kept",
                l.a.room, l.a.area, l.b.room, l.b.area, "two-way");
        for (DoorShuffle.VanillaEdge e : d.vanillaEdges)
          if (e.from.room == a && e.to.room == c)
            how = String.format("vanilla one-way r%03x:%d -> r%03x:%d", e.from.room, e.from.area, e.to.room, e.to.area);
        for (int i2 = 0; i2 < DoorParity.TRANSITIONS.length; i2++) {
          int to = d.anchorDest == null ? DoorParity.TRANSITIONS[i2][1]
              : DoorAnchors.ALL[d.anchorDest[i2]].dstRoom;
          if (DoorParity.TRANSITIONS[i2][0] == a && to == c)
            how = String.format("anchor transition r%03x -> r%03x (vanilla landing r%03x)",
                a, c, DoorParity.TRANSITIONS[i2][1]);
        }
        System.out.println("    r" + String.format("%03x", a) + " -> r" + String.format("%03x", c) + ": " + how);
      }
    }
  }
}
