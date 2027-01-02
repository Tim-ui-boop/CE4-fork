package com.ast.re4decomp;

import java.util.Set;
import java.util.TreeSet;

/** Scratch: list the catalog rooms outside the 82-room PC pool with their vanilla pairs. */
public class OutsideDump {
  public static void main(String[] args) {
    Set<Integer> pool = PcDoorRoute.poolRooms();
    Set<Integer> all = new TreeSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    System.out.println("catalog rooms=" + all.size() + " pool=" + pool.size());
    for (int room : all) {
      if (pool.contains(room)) continue;
      StringBuilder b = new StringBuilder();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        if (p.roomA == room)
          b.append(String.format(" %d<->r%03x:%d", p.areaA, p.roomB, p.areaB));
        if (p.roomB == room)
          b.append(String.format(" %d<->r%03x:%d", p.areaB, p.roomA, p.areaA));
      }
      System.out.println(String.format("OUTSIDE r%03x:%s", room, b));
    }
  }
}
