package com.ast.re4decomp;

import java.util.Arrays;

/** Scratch: print the links touching a room set for one DoorShuffle.generate seed. */
public class LinkDump {
  static boolean in(int[] set, int r) {
    for (int x : set) if (x == r) return true;
    return false;
  }
  public static void main(String[] args) {
    int seed = args.length > 0 ? Integer.parseInt(args[0]) : 18;
    int[] rooms = {0x306, 0x307, 0x308, 0x30B, 0x305, 0x309, 0x30C};
    DoorShuffle.Options o = new DoorShuffle.Options();
    o.enabled = true;
    DoorShuffle.Deal d = DoorShuffle.generate(seed, o);
    System.out.println("seed " + seed + " proven=" + d.proven + " target=" + d.pathBudget
        + " mainRooms=" + d.selectedRoomCount);
    for (DoorShuffle.Link l : d.links) {
      if (in(rooms, l.a.room) || in(rooms, l.b.room))
        System.out.printf("  link %s r%03x:%d <-> r%03x:%d%n", l.changed ? "changed" : "kept   ",
            l.a.room, l.a.area, l.b.room, l.b.area);
    }
    for (DoorShuffle.VanillaEdge e : d.vanillaEdges)
      if (in(rooms, e.from.room) || in(rooms, e.to.room))
        System.out.printf("  vanilla r%03x:%d -> r%03x:%d%n", e.from.room, e.from.area, e.to.room, e.to.area);
    for (DoorShuffle.Mirror m : d.mirrors)
      System.out.printf("  mirror r%03x:%d -> r%03x:%d%n", m.from.room, m.from.area, m.to.room, m.to.area);
    System.out.println("  beforeGate(0x306,4) contains 0x307=" + d.beforeGate(0x306, 4).contains(0x307)
        + " 0x305=" + d.beforeGate(0x306, 4).contains(0x305)
        + " 0x306=" + d.beforeGate(0x306, 4).contains(0x306));
    System.out.println("  beforeGate(0x306,5) size=" + d.beforeGate(0x306, 5).size()
        + " contains 0x306=" + d.beforeGate(0x306, 5).contains(0x306)
        + " 0x307=" + d.beforeGate(0x306, 5).contains(0x307));
  }
}
